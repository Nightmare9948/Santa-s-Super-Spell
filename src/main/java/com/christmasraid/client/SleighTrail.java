package com.christmasraid.client;

import com.christmasraid.config.RaidConfig;
import net.minecraft.client.MinecraftClient;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.math.Vec3d;
import java.util.*;

final class SleighTrail {
    private static final int BUDGET=64;
    private static final List<Frame> NEAR=new ArrayList<>();
    private record Frame(Show.Run run,int t,double distance,Vec3d velocity,int thinning) {}
    static void clear(){NEAR.clear();SleighGuide.clear();SleighSpark.clear();}
    static float scale(Show.Run run,double t){return (float)Math.clamp(Math.min(t,run.route.ticks()-t)/6,0,1);}
    private static Vec3d base(double t,int side,float scale,Vec3d p,Vec3d forward){
        Vec3d tip=SleighModel.runnerTip((float)t,side).multiply(scale/16.0);
        return p.add(forward.z*tip.x-forward.x*tip.z,.12*Math.sin(t*.18)-tip.y,-forward.x*tip.x-forward.z*tip.z);
    }
    private static Vec3d base(Show.Run run,double t,int side){return base(t,side,scale(run,t),run.point(t),run.direction(t));}

    static void tick(MinecraftClient mc,List<Show.Run> runs){
        NEAR.clear();
        var quality=RaidConfig.client.client_fidelity;
        if(quality==RaidConfig.Fidelity.OFF||runs.isEmpty()){
            SleighGuide.clear();
            return;
        }
        Vec3d camera=mc.gameRenderer.getCamera().getPos();
        int divisor=switch(mc.options.getParticles().getValue()){case ALL->1;case DECREASED->2;case MINIMAL->0;};
        SleighGuide.tick(mc,runs,camera,quality,divisor);
        for(var r:runs){
            int t=r.tick-1;
            if(!r.onStage()||t<=0||t>=r.route.ticks()||r.world!=mc.world)continue;
            Vec3d p=r.point(t);double d=p.squaredDistanceTo(camera);
            if(d>128*128)continue;
            int thinning=(quality==RaidConfig.Fidelity.SIMPLE?2:1)*Math.max(1,divisor)*(d>64*64?2:1);
            NEAR.add(new Frame(r,t,d,r.point(t+1).subtract(p),thinning));
        }
        NEAR.sort(Comparator.comparingDouble(Frame::distance));
        int budget=BUDGET;
        // Reserve the blue trail first, then snow and drop bursts.
        for(Frame f:NEAR){
            if(budget<2)break;
            boolean sparse=f.distance>96*96||divisor==0;
            int density=Math.clamp(Math.round(f.velocity.length()/.40),1,4);
            int n=sparse?(f.t%4==0?1:0):((f.t+1)*density/f.thinning-f.t*density/f.thinning);
            n=Math.min(n,budget/2);
            var rng=f.run.world.random;
            Vec3d forward=f.run.direction(f.t);
            for(int side=-1;side<=1;side+=2)for(int j=0;j<n;j++){
                Vec3d start=base(f.run,f.t-1+(j+1.0)/n,side);
                double offset=(rng.nextDouble()-.5)*.05;
                Vec3d at=start.add(forward.z*offset,0,-forward.x*offset);
                Vec3d drift=forward.multiply(-.02).add(offset*.09,-rng.nextDouble()*.003,offset*.09);
                SleighSpark.emit(mc,at,drift,rng.nextBoolean()?0x4ccaff:0x448cff,.1f+rng.nextFloat()*.04f,50+rng.nextInt(16),.55f,.012f,0,null);
                budget--;
            }
        }
        if(divisor==0)return;
        for(Frame f:NEAR){
            if(budget<=0||f.distance>96*96)break;
            if(f.t%(2*f.thinning)==0){
                Vec3d at=base(f.run,f.t,(f.t/(2*f.thinning))%2==0?1:-1);
                Vec3d v=f.velocity.multiply(.72).add(0,-.025,0);
                var flake=mc.particleManager.addParticle(ParticleTypes.SNOWFLAKE,at.x,at.y,at.z,0,0,0);
                if(flake!=null){flake.setVelocity(v.x,v.y,v.z);flake.setMaxAge(30+f.run.world.random.nextInt(16));}
                budget--;
            }
            int drop=f.t==f.run.lastDrop?Math.min(budget,24/f.thinning):0;
            int snow=Math.min(budget-drop,(f.distance<36*36?6:3)/f.thinning);
            budget-=Show.snowTrail(mc,f.run,f.t,snow,drop);
        }
    }
}
