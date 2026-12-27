package com.christmasraid.client;

import com.christmasraid.config.RaidConfig;
import com.christmasraid.game.GiftBomb;
import com.christmasraid.network.RaidNet;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.particle.*;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;
import org.joml.Vector3f;
import java.util.*;

/** Uses the route clock but outlives both the sleigh and its camera. */
final class TargetRing {
    private static final int LEAD=28, GRACE=6, BUDGET=768;
    private static final DustParticleEffect WHITE=new DustParticleEffect(new Vector3f(1,1,1),2.2f);
    private static final DustParticleEffect ICE=new DustParticleEffect(new Vector3f(.76f,.90f,1),3.2f);
    private static final List<TargetRing> ACTIVE=new ArrayList<>(), VISIBLE=new ArrayList<>();
    static Iterable<TargetRing> active(){return ACTIVE;}
    final ClientWorld world;
    final Vec3d mark;
    final int start,expandEnd,burstEnd;
    private final double maxRadius;
    private final int drop,span,originX,originZ;
    private final Random random;
    private final double[] columns;
    private int tick,allocation,demand;
    private boolean burst;
    private double distance;
    private Vec3d flash;

    private TargetRing(ClientWorld world,Vec3d mark,Vec3d cart,int delay,int drop,long seed,RaidConfig.Server rules){
        this.world=world;this.mark=mark;this.drop=drop;tick=-delay;random=new Random(seed);
        start=drop-LEAD;
        expandEnd=drop+Math.max(1,GiftBomb.estimateGlideTicks(Math.max(0,cart.y-.8-mark.y)));
        burstEnd=expandEnd+rules.gift_fuse_ticks;
        maxRadius=rules.gift_spawn_radius;
        int reach=(int)Math.ceil(maxRadius)+1;
        span=2*reach+1;originX=MathHelper.floor(mark.x)-reach;originZ=MathHelper.floor(mark.z)-reach;
        columns=new double[span*span];Arrays.fill(columns,Double.NaN);
    }
    static void start(ClientWorld world,RaidNet.Route route,RaidConfig.Server rules){
        int size=Math.min(RaidConfig.MAX_MARKS,Math.min(route.marks().size(),route.drops().size()));
        for(int i=0;i<size;i++){
            int drop=route.drops().get(i);
            if(drop<0||drop>route.ticks())continue;
            ACTIVE.add(new TargetRing(world,route.marks().get(i),route.samples().get(drop),route.delay(),drop,route.seed()+i,rules));
        }
    }
    static void clear(){ACTIVE.clear();VISIBLE.clear();}
    double time(float delta){return tick-1+delta;}
    boolean visible(double t){return !burst&&t>=start&&t<burstEnd+GRACE;}
    private double remaining(double t){return Math.clamp((expandEnd-t)/(expandEnd-start),0,1);}
    double radius(double t){double e=remaining(t);return maxRadius*(1-e*e*e);}
    float strength(double t){
        double pulse=t<expandEnd?1:1+.06*Math.sin((t-expandEnd)*.7);
        return (float)(pulse*Math.clamp(Math.min((t-start)/4,(burstEnd+GRACE-t)/GRACE),0,1));
    }
    static void tick(MinecraftClient mc){
        VISIBLE.clear();
        ACTIVE.removeIf(r->r.world!=mc.world||r.tick>r.burstEnd+GRACE);
        if(ACTIVE.isEmpty())return;
        var quality=RaidConfig.client.client_fidelity;
        boolean show=RaidConfig.client.target_ring_enabled;
        var setting=mc.options.getParticles().getValue();
        int divisor=switch(setting){case ALL->1;case DECREASED->2;case MINIMAL->0;};
        Vec3d eye=mc.gameRenderer.getCamera().getPos();
        int budget=BUDGET;
        for(TargetRing r:ACTIVE){
            r.distance=r.mark.squaredDistanceTo(eye);
            if(show&&quality!=RaidConfig.Fidelity.OFF&&divisor>0&&r.distance<=96*96){
                if(r.flash!=null&&budget>=29){r.shock(mc);budget-=29;}
                if(r.visible(r.tick)&&r.tick<=r.burstEnd)VISIBLE.add(r);
            }
            r.flash=null;
        }
        VISIBLE.sort(Comparator.comparingDouble(r->r.distance));
        int floor=Math.min(16,budget/Math.max(1,VISIBLE.size()));
        for(TargetRing r:VISIBLE){
            int wanted=Math.clamp(Math.round(Math.TAU*r.radius(r.tick)/.36),16,128)/divisor;
            if(quality==RaidConfig.Fidelity.SIMPLE||r.distance>48*48)wanted/=2;
            r.demand=Math.max(floor,wanted);
            r.allocation=floor;budget-=floor;
        }
        // Top up in distance order, one small round at a time. Equidistant marks
        // get comparable densities even when all eight hit maximum radius together.
        while(budget>0){
            int before=budget;
            for(TargetRing r:VISIBLE){
                int add=Math.min(budget,Math.min(r.demand-r.allocation,r.distance>48*48?4:8));
                r.allocation+=add;budget-=add;
                if(budget==0)break;
            }
            if(budget==before)break;
        }
        for(TargetRing r:VISIBLE)r.emit(mc,r.allocation,r.radius(r.tick));
        for(TargetRing r:ACTIVE)r.tick++;
    }
    static void onBurst(ClientWorld world,Vec3d pos){
        // Burst packets have no mark id. Keep spent rings in the match set so
        // subsequent gifts at the same location don't consume neighbouring rings.
        TargetRing match=null;double best=Double.MAX_VALUE;
        for(TargetRing r:ACTIVE){
            if(r.world!=world||r.tick<r.drop||r.tick>r.burstEnd+GRACE)continue;
            double dx=pos.x-r.mark.x,dz=pos.z-r.mark.z,d=dx*dx+dz*dz;
            double dt=r.tick-r.burstEnd,score=d+dt*dt*.16;
            if(score<best&&d<=(r.maxRadius+2)*(r.maxRadius+2)){best=score;match=r;}
        }
        if(match!=null&&!match.burst){match.burst=true;match.flash=pos;}
    }
    private void shock(MinecraftClient mc){
        mc.particleManager.addParticle(ParticleTypes.FLASH,flash.x,flash.y+.2,flash.z,0,0,0);
        for(int i=0;i<28;i++){
            double a=i*Math.TAU/28,x=Math.cos(a),z=Math.sin(a);
            Vec3d p=flash.add(.35*x,.16,.35*z);
            SleighSpark.emit(mc,p,new Vec3d(.32*x,.024,.32*z),0xf4fcff,.24f,6+random.nextInt(3),.2f,.035f,0,null);
        }
    }
    private void emit(MinecraftClient mc,int count,double radius){
        double e=remaining(tick),speed=Math.min(.35,3*maxRadius*e*e/(expandEnd-start));
        double phase=tick*.61803398875,offset=phase-Math.floor(phase);
        for(int i=0;i<count;i++){
            double angle=(i+offset)*Math.TAU/count,dx=Math.cos(angle),dz=Math.sin(angle);
            double r=Math.max(0,radius+((i&1)==0?.07:-.07));
            double x=mark.x+r*dx,z=mark.z+r*dz,y=surface(x,z);
            if(!Double.isFinite(y))continue;
            int kind=Math.floorMod(i+tick,20);
            if(kind%7==0){
                SleighSpark.emit(mc,new Vec3d(x,y,z),new Vec3d(dx*speed,.015,dz*speed),0xe6faff,.16f,12+random.nextInt(7),.36f,.04f,0,null);
                continue;
            }
            boolean snow=kind==9,blue=kind%5==1;
            ParticleEffect effect=snow?ParticleTypes.SNOWFLAKE:blue?ICE:WHITE;
            var p=mc.particleManager.addParticle(effect,x,y,z,0,0,0);
            if(p!=null){
                p.setVelocity(dx*speed,.009,dz*speed);
                p.setMaxAge(snow?18+random.nextInt(11):(blue?10:8)+random.nextInt(5));
            }
        }
    }
    double surface(double x,double z){
        int bx=MathHelper.floor(x),bz=MathHelper.floor(z),i=bx-originX,j=bz-originZ;
        if(i<0||j<0||i>=span||j>=span)return Double.NaN;
        int column=j*span+i;
        // ClientWorld.isChunkLoaded is unconditional in 1.21.1. Ask for a real
        // client chunk without requesting a placeholder, even for cached heights.
        if(!world.getChunkManager().isChunkLoaded(bx>>4,bz>>4))return columns[column]=Double.NaN;
        if(Double.isNaN(columns[column]))columns[column]=world.getTopY(Heightmap.Type.MOTION_BLOCKING,bx,bz)+.18;
        return columns[column];
    }
}
