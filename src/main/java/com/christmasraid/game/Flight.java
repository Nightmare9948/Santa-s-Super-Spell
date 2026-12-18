package com.christmasraid.game;

import com.christmasraid.config.RaidConfig;
import com.christmasraid.network.RaidNet;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.*;
import net.minecraft.world.Heightmap;
import java.util.*;

final class Flight {
    static final int THROW_DELAY = 10, MIN_TICKS = 40;
    private static final int LEAD_BLOCKS = 50, MULTI_LEAD_BLOCKS = 32, MAX_TICKS = 240;
    private static final double MAX_OFFSET = 24, MAX_SLOPE = Math.tan(Math.toRadians(15));
    private record Projection(Vec3d mark,double s,double w) {}
    private record Curve(double b,double c) {
        double offset(double s) { return (b+c*s)*s; }
        double slope(double s) { return b+2*c*s; }
    }
    static int duration(double length,RaidConfig.Server rules) {
        return Math.clamp((int)Math.ceil(length / (rules.flight_speed * rules.speed_multiplier)),MIN_TICKS,Math.min(MAX_TICKS,(int)(rules.max_show_seconds*20)));
    }
    static RaidNet.Route plan(ServerWorld world,Vec3d player,List<Vec3d> targets,RaidConfig.Server rules,int delay) {
        Vec3d origin = flat(player), axis = principalAxis(targets,origin);
        double sum = 0;
        for (Vec3d mark : targets) sum += flat(mark).subtract(origin).dotProduct(axis);
        if (sum<0) axis=axis.negate();
        Vec3d across = new Vec3d(-axis.z,0,axis.x);
        List<Projection> projections = new ArrayList<>(targets.size());
        for (Vec3d mark : targets) {
            Vec3d relative = flat(mark).subtract(origin);
            projections.add(new Projection(mark,relative.dotProduct(axis),relative.dotProduct(across)));
        }
        projections.sort(Comparator.comparingDouble(Projection::s));
        int lead = targets.size()>1 ? MULTI_LEAD_BLOCKS : LEAD_BLOCKS;
        double s0 = Math.min(0,projections.getFirst().s())-lead, s1 = Math.max(0,projections.getLast().s())+lead;
        Curve curve = fitCurve(projections,s0,s1);

        int steps = (int)Math.ceil((s1-s0)*2);
        List<Vec3d> dense = new ArrayList<>(steps+1);
        double[] lengths = new double[steps+1];
        int top = world.getBottomY();
        Map<Long,Boolean> loadedChunks = new HashMap<>();
        Set<Long> visited = new HashSet<>();
        for (int i=0;i<=steps;i++) {
            double s = MathHelper.lerp((double)i/steps,s0,s1);
            Vec3d p = origin.add(axis.multiply(s)).add(across.multiply(curve.offset(s)));
            if (i>0) lengths[i] = lengths[i-1]+dense.getLast().distanceTo(p);
            dense.add(p);
            int x=MathHelper.floor(p.x),z=MathHelper.floor(p.z);
            if (visited.add(ChunkPos.toLong(x,z)) && loadedChunks.computeIfAbsent(ChunkPos.toLong(x>>4,z>>4),key->Strikes.loaded(world,x,z)))
                top = Math.max(top,world.getTopY(Heightmap.Type.WORLD_SURFACE,x,z));
        }
        double length = lengths[steps];
        double y = Math.max(top+rules.flight_altitude_above_surface,player.y+rules.flight_min_above_player);
        int ticks = duration(length,rules);
        List<Vec3d> samples = new ArrayList<>(ticks+1);
        int cursor = 1;
        for (int t=0;t<=ticks;t++) {
            double at = length*t/ticks;
            while (cursor<steps && lengths[cursor]<at) cursor++;
            double f = (at-lengths[cursor-1])/(lengths[cursor]-lengths[cursor-1]);
            Vec3d p = dense.get(cursor-1).lerp(dense.get(cursor),f);
            samples.add(new Vec3d(p.x,y,p.z));
        }
        List<Vec3d> ordered = new ArrayList<>(projections.size());
        List<Integer> drops = new ArrayList<>(projections.size());
        for (Projection projection : projections) {
            double index = (projection.s()-s0)/(s1-s0)*steps;
            int left = Math.min(steps-1,(int)index);
            double at = MathHelper.lerp(index-left,lengths[left],lengths[left+1]);
            ordered.add(projection.mark());
            drops.add(Math.clamp((int)Math.round(at/length*ticks),1,ticks-1));
        }
        return new RaidNet.Route(RaidNet.PROTOCOL,List.copyOf(samples),List.copyOf(ordered),List.copyOf(drops),delay,rules.speed_multiplier,world.random.nextLong());
    }
    private static Vec3d principalAxis(List<Vec3d> targets,Vec3d origin) {
        Vec3d fallback = new Vec3d(0,0,-1);
        if (targets.size()==1) {
            Vec3d delta = flat(targets.getFirst()).subtract(origin);
            return delta.lengthSquared()>1e-8 ? delta.multiply(1/delta.length()) : fallback;
        }
        double x=0,z=0;
        for (Vec3d mark : targets) { x+=mark.x; z+=mark.z; }
        x/=targets.size(); z/=targets.size();
        double xx=0,zz=0,xz=0;
        for (Vec3d mark : targets) {
            double dx=mark.x-x,dz=mark.z-z;
            xx+=dx*dx; zz+=dz*dz; xz+=dx*dz;
        }
        if (xx+zz<1e-8) return fallback;
        double theta = .5*Math.atan2(2*xz,xx-zz);
        return new Vec3d(Math.cos(theta),0,Math.sin(theta));
    }
    private static Curve fitCurve(List<Projection> projections,double s0,double s1) {
        if (projections.size()<3) return new Curve(0,0);
        double ss=1e-6,ss2=0,s2s2=1e-6,sw=0,s2w=0;
        for (Projection p : projections) {
            double s=p.s(),s2=s*s;
            ss+=s2; ss2+=s*s2; s2s2+=s2*s2; sw+=s*p.w(); s2w+=s2*p.w();
        }
        double det=ss*s2s2-ss2*ss2;
        if (!(det>0)) return new Curve(0,0);
        Curve curve = new Curve((s2s2*sw-ss2*s2w)/det,(ss*s2w-ss2*sw)/det);
        // A quadratic's extrema are at the endpoints and its vertex; its slope is linear.
        double offset = Math.max(Math.abs(curve.offset(s0)),Math.abs(curve.offset(s1)));
        if (curve.c()!=0) {
            double vertex = -curve.b()/(2*curve.c());
            if (vertex>s0 && vertex<s1) offset = Math.max(offset,Math.abs(curve.offset(vertex)));
        }
        double slope = Math.max(Math.abs(curve.slope(s0)),Math.abs(curve.slope(s1)));
        double scale = 1/Math.max(1,Math.max(offset/MAX_OFFSET,slope/MAX_SLOPE));
        return Double.isFinite(scale) && scale>0 ? new Curve(curve.b()*scale,curve.c()*scale) : new Curve(0,0);
    }
    private static Vec3d flat(Vec3d p) { return new Vec3d(p.x,0,p.z); }
}
