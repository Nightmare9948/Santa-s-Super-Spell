package com.christmasraid.client;

import com.christmasraid.config.RaidConfig;
import com.christmasraid.game.GiftBomb;
import com.christmasraid.network.RaidNet;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Uses the same route clock as the show, but can outlive the sleigh and its camera. */
final class TargetRing {
    private static final int LEAD=20, STOP_EMISSION=11, DIRECTIONS=32, BUDGET=256;
    private static final DustParticleEffect WHITE=new DustParticleEffect(new Vector3f(1,1,1),1.4f);
    private static final List<TargetRing> ACTIVE=new ArrayList<>();
    private static int first;
    private final ClientWorld world;
    private final Vec3d mark;
    private final double maxRadius;
    private final int start,drop,end;
    private final Random random;
    // Angle × radius. A row is sampled once, only when the expanding ring reaches it.
    private final double[][] heights;
    private final double[] columns;
    private final int span,originX,originZ;
    private int tick;
    private Vec3d flash;
    private boolean burst;

    private TargetRing(ClientWorld world,Vec3d mark,Vec3d cart,int delay,int drop,long seed,RaidConfig.Server rules){
        this.world=world;this.mark=mark;this.drop=drop;this.tick=-delay;this.random=new Random(seed);
        start=drop-LEAD;
        end=drop+GiftBomb.estimateGlideTicks(Math.max(0,cart.y-.8-mark.y))+rules.gift_fuse_ticks;
        maxRadius=rules.gift_spawn_radius;
        int reach=(int)Math.ceil(maxRadius)+1;
        heights=new double[reach][];
        span=2*reach+1;originX=MathHelper.floor(mark.x)-reach;originZ=MathHelper.floor(mark.z)-reach;
        columns=new double[span*span];
        java.util.Arrays.fill(columns,Double.NaN);
    }
    static void start(ClientWorld world,RaidNet.Route route,RaidConfig.Server rules){
        int size=Math.min(RaidConfig.MAX_MARKS,Math.min(route.marks().size(),route.drops().size()));
        for(int i=0;i<size;i++){
            int drop=route.drops().get(i);
            if(drop<0||drop>route.ticks())continue;
            ACTIVE.add(new TargetRing(world,route.marks().get(i),route.samples().get(drop),route.delay(),drop,route.seed()+i,rules));
        }
    }
    static void clear(){ACTIVE.clear();first=0;}
    static void tick(MinecraftClient mc){
        ACTIVE.removeIf(r->r.world!=mc.world||r.tick>r.end+20);
        int size=ACTIVE.size();
        if(size==0)return;
        int budget=BUDGET;
        var quality=RaidConfig.client.client_fidelity;
        var setting=mc.options.getParticles().getValue();
        Vec3d eye=mc.gameRenderer.getCamera().getPos();
        for(int i=0;i<size;i++){
            TargetRing r=ACTIVE.get((first+i)%size);
            double distance=r.mark.squaredDistanceTo(eye);
            if(quality!=RaidConfig.Fidelity.OFF&&distance<=96*96&&budget>0){
                int count=distance<36*36?56:24;
                if(quality==RaidConfig.Fidelity.SIMPLE)count/=2;
                count=switch(setting){case ALL->count;case DECREASED->count/2;case MINIMAL->count/4;};
                if(r.flash!=null){
                    int n=Math.min(budget,Math.min(8,count));
                    r.emit(mc,n,1,r.flash,true);
                    budget-=n;
                }
                if(!r.burst&&r.tick>=r.start&&r.tick<r.end-STOP_EMISSION&&budget>0){
                    double u=Math.clamp((r.tick-r.start)/(double)(r.end-r.start),0,1),e=1-u;
                    int n=Math.min(count,budget);
                    r.emit(mc,n,r.maxRadius*(1-e*e*e),r.mark,false);
                    budget-=n;
                }
            }
            r.flash=null;
            r.tick++;
        }
        first=(first+1)%size;
    }
    static void onBurst(ClientWorld world,Vec3d pos){
        TargetRing match=null;
        double best=Double.MAX_VALUE;
        for(TargetRing r:ACTIVE){
            if(r.world!=world||r.tick<r.drop||r.tick>r.end+20)continue;
            double dx=pos.x-r.mark.x,dz=pos.z-r.mark.z,d=dx*dx+dz*dz;
            if(d<best&&d<=(r.maxRadius+2)*(r.maxRadius+2)){best=d;match=r;}
        }
        if(match!=null&&!match.burst){match.burst=true;match.flash=pos;}
    }
    private void emit(MinecraftClient mc,int count,double radius,Vec3d center,boolean spark){
        int inner=(int)radius,outer=Math.min(inner+1,heights.length-1);
        double[] a=spark?null:row(inner),b=spark?null:row(outer);
        double offset=random.nextDouble();
        for(int i=0;i<count;i++){
            double turn=(i+offset)/count, angle=turn*Math.TAU,dx=Math.cos(angle),dz=Math.sin(angle);
            double x=center.x+radius*dx,z=center.z+radius*dz;
            if(!world.isChunkLoaded(MathHelper.floor(x)>>4,MathHelper.floor(z)>>4))continue;
            double y=center.y;
            if(!spark){
                double index=turn*DIRECTIONS;
                int j=(int)index,k=(j+1)%DIRECTIONS;
                if(!Double.isFinite(a[j]+a[k]+b[j]+b[k]))continue;
                // On abrupt steps, sample the containing block instead of drawing through the cliff.
                double lower=Math.min(Math.min(a[j],a[k]),Math.min(b[j],b[k]));
                double upper=Math.max(Math.max(a[j],a[k]),Math.max(b[j],b[k]));
                y=upper-lower>.55?surface(x,z):MathHelper.lerp(radius-inner,
                        MathHelper.lerp(index-j,a[j],a[k]),MathHelper.lerp(index-j,b[j],b[k]));
            }
            var p=mc.particleManager.addParticle(i%8==0?ParticleTypes.SNOWFLAKE:WHITE,x,y,z,dx*.02,.006,dz*.02);
            if(p!=null)p.setMaxAge(spark?9+random.nextInt(4):12+random.nextInt(8));
        }
    }
    private double[] row(int radius){
        if(heights[radius]!=null)return heights[radius];
        double[] row=new double[DIRECTIONS];
        for(int j=0;j<DIRECTIONS;j++){
            double a=j*Math.TAU/DIRECTIONS;
            row[j]=surface(mark.x+radius*Math.cos(a),mark.z+radius*Math.sin(a));
        }
        return heights[radius]=row;
    }
    private double surface(double x,double z){
        int bx=MathHelper.floor(x),bz=MathHelper.floor(z);
        if(!world.isChunkLoaded(bx>>4,bz>>4))return Double.NaN;
        int i=(bz-originZ)*span+bx-originX;
        if(Double.isNaN(columns[i]))columns[i]=world.getTopY(Heightmap.Type.MOTION_BLOCKING,bx,bz)+.10;
        return columns[i];
    }
}
