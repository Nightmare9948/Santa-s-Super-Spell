package com.christmasraid.client;

import com.christmasraid.Raid;
import com.christmasraid.config.RaidConfig;
import com.christmasraid.config.RaidConfig.Fidelity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.Vec3d;
import java.util.*;
import java.util.function.Supplier;

/** Fixed world-space ice feathers along the actual route. */
final class SleighGuide {
    private static final Map<Show.Run,SleighGuide> ACTIVE=new IdentityHashMap<>();
    private static final int RANGE_SQ=96*96, FADE=12;
    private static final double ARM_LEN=.55, ARM_HALF=.27, ARM_DROP=.11;
    private static final int CORE_NEAR=0x63c2ff, CORE_FAR=0xecfbff, ARM_NEAR=0x4aa7ef, ARM_FAR=0x9fd8ff;
    private final class Slot {
        final int fromEnd;
        final double grad, tick;
        final Vec3d apex, armL, armR;
        boolean ghosted, lit, popped;
        Slot(int fromEnd,double grad,double tick,Vec3d apex,Vec3d armL,Vec3d armR){
            this.fromEnd=fromEnd;this.grad=grad;this.tick=tick;this.apex=apex;this.armL=armL;this.armR=armR;
        }
    }
    private final Show.Run run;
    private final List<Slot> slots=new ArrayList<>();
    private final int buildTicks, count, lengthLimit, ticks;
    private boolean active=true;
    private int stride=1;
    private double lastHead=-1;

    private SleighGuide(Show.Run run,Fidelity quality,int divisor){
        this.run=run;
        int routeTicks=run.route.ticks();this.ticks=routeTicks;
        buildTicks=Math.clamp(Math.round(RaidConfig.client.trail_guide_seconds*20),1,Math.max(1,routeTicks-1));
        double[] arc=new double[routeTicks+1];
        Vec3d prev=run.point(0);
        for(int i=1;i<=routeTicks;i++){
            Vec3d p=run.point(i);
            arc[i]=arc[i-1]+prev.distanceTo(p);
            prev=p;
        }
        double length=arc[routeTicks];
        lengthLimit=Math.max(1,(int)Math.floor(length/1.2));
        count=slotCount(quality,divisor);
        if(length<=0)return;
        for(int i=1;i<=count;i++){
            double end=length*i/count;
            double t=i==count?routeTicks:timeAt(arc,end);
            double at=timeAt(arc,Math.max(0,end-ARM_LEN));
            double grad=count==1?1:(i-1.0)/(count-1);
            Vec3d apex=run.point(t), base=run.point(at), dir=run.direction(at);
            Vec3d side=new Vec3d(dir.z,0,-dir.x).multiply(ARM_HALF);
            slots.add(new Slot(count-i,grad,t,apex,
                    base.add(side).add(0,-ARM_DROP,0),base.subtract(side).add(0,-ARM_DROP,0)));
        }
    }
    private int slotCount(Fidelity quality,int divisor){
        return Math.max(1,Math.min(lengthLimit,quality==Fidelity.FULL?24:12)/divisor);
    }
    // Invert the piecewise-linear distance table, skipping stationary samples.
    private static double timeAt(double[] arc,double distance){
        if(distance<=0)return 0;
        int lo=0,hi=arc.length-1;
        while(hi-lo>1){
            int mid=(lo+hi)>>>1;
            if(arc[mid]<distance)lo=mid;else hi=mid;
        }
        return lo+(distance-arc[lo])/(arc[hi]-arc[lo]);
    }
    static void clear(){
        for(var guide:ACTIVE.values())guide.active=false;
        ACTIVE.clear();
    }
    static void tick(MinecraftClient mc,List<Show.Run> runs,Vec3d camera,Fidelity quality,int divisor){
        if(divisor==0){clear();return;}
        ACTIVE.entrySet().removeIf(e->{
            if(e.getKey().world==mc.world&&e.getKey().onStage())return false;
            e.getValue().active=false;
            return true;
        });
        boolean full=quality==Fidelity.FULL;
        for(var run:runs){
            int elapsed=run.tick-1;
            if(run.world!=mc.world||!run.onStage()||elapsed<0)continue;
            SleighGuide guide=ACTIVE.computeIfAbsent(run,r->new SleighGuide(r,quality,divisor));
            guide.stride=Math.ceilDiv(guide.count,guide.slotCount(quality,divisor));
            double headTick=Math.min(guide.ticks,elapsed*(double)guide.ticks/guide.buildTicks);
            guide.advance(mc,camera,elapsed,headTick,full);
        }
    }
    private void advance(MinecraftClient mc,Vec3d camera,int elapsed,double headTick,boolean full){
        for(Slot s:slots){
            if(s.fromEnd%stride!=0)continue;
            double dist=s.apex.squaredDistanceTo(camera);
            // Dark icy stars outline the remaining route.
            if(!s.ghosted&&s.tick>=elapsed&&dist<=RANGE_SQ){
                s.ghosted=true;
                int life=(int)Math.ceil(Math.max(1,s.tick-elapsed))+FADE;
                float fade=Math.clamp(1-FADE/(float)life,0f,.95f);
                SleighSpark.emit(Raid.FESTIVE_SPARK,mc,s.apex,Vec3d.ZERO,0x4f86c8,.32f,.075f,life,fade,0f,0f,anchor(s,s.apex));
            }
            // Light each feather as the build-up head passes it.
            if(!s.lit&&s.tick<=headTick&&s.tick>=elapsed&&dist<=RANGE_SQ){
                s.lit=true;
                emitLit(mc,s,s.tick-elapsed,full);
            }
            // Pop once when the sleigh itself passes the lit segment.
            if(s.lit&&!s.popped&&s.tick<=elapsed){
                s.popped=true;
                if(full&&stride==1)emitPop(mc,s);
            }
        }
        // Slide a bright star along the route while building.
        if(headTick>lastHead&&headTick<ticks){
            lastHead=headTick;
            Vec3d hp=run.point(headTick);
            if(hp.squaredDistanceTo(camera)<=RANGE_SQ){
                SleighSpark.emit(Raid.FESTIVE_SPARK,mc,hp,Vec3d.ZERO,0xf2ffff,1f,.24f,6,.05f,0f,0f,null);
                if(full&&stride==1)
                    SleighSpark.emit(Raid.FESTIVE_SPARK,mc,run.point(Math.max(0,headTick-.15)),Vec3d.ZERO,0xace8ff,1f,.09f,10,.45f,0f,0f,null);
            }
        }
    }
    private void emitLit(MinecraftClient mc,Slot s,double remaining,boolean full){
        int core=mix(CORE_NEAR,CORE_FAR,s.grad), arm=mix(ARM_NEAR,ARM_FAR,s.grad);
        int life=(int)Math.ceil(remaining)+FADE;
        float fade=Math.clamp(1-FADE/(float)life,0f,.95f);
        if(full){
            SleighSpark.emit(Raid.SLEIGH_SPARK,mc,s.apex,Vec3d.ZERO,0x2f7bd6,.33f,.40f,life+2,fade,0f,0f,anchor(s,s.apex));
            SleighSpark.emit(Raid.FESTIVE_SPARK,mc,s.apex,Vec3d.ZERO,core,1f,.155f,life,fade,0f,0f,anchor(s,s.apex));
            SleighSpark.emit(Raid.FESTIVE_SPARK,mc,s.armL,Vec3d.ZERO,arm,1f,.105f,life,fade,0f,0f,anchor(s,s.armL));
            SleighSpark.emit(Raid.FESTIVE_SPARK,mc,s.armR,Vec3d.ZERO,arm,1f,.105f,life,fade,0f,0f,anchor(s,s.armR));
        }else{
            SleighSpark.emit(Raid.FESTIVE_SPARK,mc,s.apex,Vec3d.ZERO,core,1f,.13f,life,fade,0f,0f,anchor(s,s.apex));
        }
    }
    private void emitPop(MinecraftClient mc,Slot s){
        SleighSpark.emit(Raid.FESTIVE_SPARK,mc,s.armL.add(0,.06,0),Vec3d.ZERO,0xf2ffff,1f,.075f,6,.05f,0f,0f,null);
        SleighSpark.emit(Raid.FESTIVE_SPARK,mc,s.armR.add(0,.06,0),Vec3d.ZERO,0xf2ffff,1f,.075f,6,.05f,0f,0f,null);
    }
    private Supplier<Vec3d> anchor(Slot s,Vec3d pos){
        return () -> active && s.fromEnd%stride==0
                && pos.squaredDistanceTo(MinecraftClient.getInstance().gameRenderer.getCamera().getPos())<=RANGE_SQ ? pos : null;
    }
    private static int mix(int a,int b,double t){
        t=Math.clamp(t,0,1);
        int r=(int)Math.round(((a>>16)&255)*(1-t)+((b>>16)&255)*t);
        int g=(int)Math.round(((a>>8)&255)*(1-t)+((b>>8)&255)*t);
        int bl=(int)Math.round((a&255)*(1-t)+(b&255)*t);
        return r<<16|g<<8|bl;
    }
}
