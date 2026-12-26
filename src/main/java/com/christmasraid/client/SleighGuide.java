package com.christmasraid.client;

import com.christmasraid.config.RaidConfig;
import com.christmasraid.config.RaidConfig.Fidelity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.Vec3d;
import java.util.*;

/** Fixed world-space dashes, independent of the sleigh's yaw and camera mode. */
final class SleighGuide {
    private static final Map<Show.Run,SleighGuide> ACTIVE=new IdentityHashMap<>();
    private static final int RANGE_SQ=96*96, FADE=12;
    private record Slot(int fromEnd,double tick,Vec3d pos,double tailTick,Vec3d tail) {}
    private final List<Slot> pending=new ArrayList<>();
    private final int buildTicks, count, lengthLimit;
    private boolean active=true, paired;
    private int stride=1;

    private SleighGuide(Show.Run run,Fidelity quality,int divisor){
        int ticks=run.route.ticks();
        buildTicks=Math.clamp(Math.round(RaidConfig.client.trail_guide_seconds*20),1,Math.max(1,ticks-1));
        double[] arc=new double[ticks+1];
        Vec3d prev=run.point(0);
        for(int i=1;i<=ticks;i++){
            Vec3d p=run.point(i);
            arc[i]=arc[i-1]+prev.distanceTo(p);
            prev=p;
        }
        double length=arc[ticks];
        lengthLimit=Math.max(1,(int)Math.floor(length/1.2));
        count=slots(quality,divisor);
        if(length<=0)return;
        for(int i=1;i<=count;i++){
            double end=length*i/count;
            double tick=i==count?ticks:timeAt(arc,end);
            double tailTick=timeAt(arc,Math.max(0,end-.33));
            pending.add(new Slot(count-i,tick,run.point(tick),tailTick,run.point(tailTick)));
        }
    }
    private int slots(Fidelity quality,int divisor){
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
        for(var run:runs){
            int elapsed=run.tick-1;
            if(run.world!=mc.world||!run.onStage()||elapsed<0)continue;
            if(elapsed==0)ACTIVE.computeIfAbsent(run,r->new SleighGuide(r,quality,divisor));
            SleighGuide guide=ACTIVE.get(run);
            if(guide==null)continue;
            guide.paired=quality==Fidelity.FULL;
            guide.stride=Math.ceilDiv(guide.count,guide.slots(quality,divisor));
            int ticks=run.route.ticks();
            double headTick=Math.min(ticks,elapsed*(double)ticks/guide.buildTicks);
            guide.advance(mc,camera,elapsed,headTick);
        }
    }
    private void advance(MinecraftClient mc,Vec3d camera,int elapsed,double headTick){
        // Keep distant, unvisited dashes pending until they enter view or the sleigh passes.
        for(var it=pending.iterator();it.hasNext();){
            Slot s=it.next();
            if(s.tick>headTick)break;
            if(s.tick<elapsed){it.remove();continue;}
            if(s.pos.squaredDistanceTo(camera)>RANGE_SQ)continue;
            it.remove();
            if(s.fromEnd%stride!=0)continue;
            emit(mc,s.fromEnd,s.pos,s.tick-elapsed,false);
            if(paired&&s.tailTick>=elapsed&&s.tail.squaredDistanceTo(camera)<=RANGE_SQ)
                emit(mc,s.fromEnd,s.tail,s.tailTick-elapsed,true);
        }
    }
    private void emit(MinecraftClient mc,int index,Vec3d pos,double remaining,boolean tail){
        int life=(int)Math.ceil(remaining)+FADE;
        float fade=Math.clamp(1-FADE/(float)life,0f,.95f);
        SleighSpark.emit(mc,pos,Vec3d.ZERO,tail?0xa9e8ff:0xd6f4ff,tail?.11f:.12f,life,fade,0,0,
                ()->active&&index%stride==0&&(!tail||paired)
                        &&pos.squaredDistanceTo(mc.gameRenderer.getCamera().getPos())<=RANGE_SQ?pos:null);
    }
}
