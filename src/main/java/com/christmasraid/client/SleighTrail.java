package com.christmasraid.client;

import com.christmasraid.Raid;
import com.christmasraid.config.RaidConfig;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.*;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.math.Vec3d;
import java.util.*;

/** The rails belong to a route, not to the current camera. */
final class SleighTrail {
    private static final RenderLayer RAIL=RenderLayer.getEntityTranslucentEmissive(Raid.id("textures/entity/sleigh_trail.png"));
    private static final RenderLayer TIP=RenderLayer.getEntityTranslucentEmissive(Raid.id("textures/entity/sleigh_glow.png"));
    private static final double LINE_LENGTH=10,GROW_TICKS=12;
    private static final int BUDGET=64;
    private static final List<Frame> NEAR=new ArrayList<>();
    private static final Vec3d UP=new Vec3d(0,1,0);
    private record Frame(Show.Run run,int t,double distance,Vec3d velocity,int thinning) {}
    static void clear(){NEAR.clear();SleighSpark.clear();}
    static float scale(Show.Run run,double t){return (float)Math.clamp(Math.min(t,run.route.ticks()-t)/6,0,1);}
    private static double length(double t){double e=1-Math.clamp(t/GROW_TICKS,0,1);return LINE_LENGTH*(1-e*e*e);}
    private static Vec3d base(double t,int side,float scale,Vec3d p,Vec3d forward){
        Vec3d tip=SleighModel.runnerTip((float)t,side).multiply(scale/16.0);
        return p.add(forward.z*tip.x-forward.x*tip.z,.12*Math.sin(t*.18)-tip.y,-forward.x*tip.x-forward.z*tip.z);
    }
    private static Vec3d base(Show.Run run,double t,int side){return base(t,side,scale(run,t),run.point(t),run.direction(t));}

    static void render(WorldRenderContext ctx,Show.Run run,double t,float scale,Vec3d p,Vec3d dir){
        int parts=RaidConfig.client.client_fidelity==RaidConfig.Fidelity.FULL?24:12;
        double length=length(t);
        Vec3d across=new Vec3d(dir.z,0,-dir.x);
        var matrices=ctx.matrixStack();
        float scroll=(float)(t*.025);
        for(int side=-1;side<=1;side+=2){
            Vec3d root=base(t,side,scale,p,dir).subtract(ctx.camera().getPos());
            VertexConsumer out=ctx.consumers().getBuffer(RAIL);
            matrices.push();matrices.translate(root.x,root.y,root.z);
            for(int j=-1;j<parts;j++){
                double a=j<0?-1.2*scale:length*j/parts,b=length*(j+1)/parts;
                int color=(int)(scale*250)<<24|0xc5efff;
                int from=j<0?0x00b8ecff:color;
                int to=j==parts-1?(int)(scale*255)<<24|0xffffff:color;
                for(int axis=0;axis<2;axis++){
                    Vec3d width=axis==0?across:UP;
                    vertex(matrices.peek(),out,dir,width,a,-.065,scroll,from);
                    vertex(matrices.peek(),out,dir,width,b,-.065,scroll,to);
                    vertex(matrices.peek(),out,dir,width,b,.065,scroll,to);
                    vertex(matrices.peek(),out,dir,width,a,.065,scroll,from);
                }
            }
            matrices.translate(dir.x*length,0,dir.z*length);
            matrices.multiply(ctx.camera().getRotation());
            float size=scale*(float)((t<GROW_TICKS?.34:.19)+.033*Math.sin(t*.87));
            VoidMapRenderer.quad(matrices.peek(),ctx.consumers().getBuffer(TIP),size,size,0,1,0xe4bcfaff);
            matrices.pop();
        }
    }
    private static void vertex(MatrixStack.Entry m,VertexConsumer out,Vec3d dir,Vec3d width,double s,double w,float scroll,int tint){
        out.vertex(m,(float)(dir.x*s+width.x*w),(float)(width.y*w),(float)(dir.z*s+width.z*w))
                .color(tint).texture((float)s*.4f-scroll,w<0?0:1).overlay(OverlayTexture.DEFAULT_UV).light(0xf000f0).normal(m,0,1,0);
    }

    static void tick(MinecraftClient mc,List<Show.Run> runs){
        NEAR.clear();
        var quality=RaidConfig.client.client_fidelity;
        if(quality==RaidConfig.Fidelity.OFF||runs.isEmpty())return;
        Vec3d camera=mc.gameRenderer.getCamera().getPos();
        int divisor=switch(mc.options.getParticles().getValue()){case ALL->1;case DECREASED->2;case MINIMAL->0;};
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
        // Reserve stationary tracks first, then moving glints, helices and finally snow.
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
            if(budget<2||f.distance>96*96)break;
            if(f.t%f.thinning!=0)continue;
            for(int side=-1;side<=1;side+=2){
                for(int i=0;i<2&&budget>0;i++){
                    double u=((f.t*7+i*15)%31)/31.0;
                    moving(mc,f,side,u,-1);budget--;
                }
            }
        }
        if(quality==RaidConfig.Fidelity.FULL)for(Frame f:NEAR){
            if(budget<4||f.distance>48*48)break;
            if(f.t%divisor!=0)continue;
            for(int side=-1;side<=1;side+=2)for(int strand=0;strand<2;strand++){
                moving(mc,f,side,((f.t/divisor*7)%19)/19.0,strand);budget--;
            }
        }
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
    private static void moving(MinecraftClient mc,Frame frame,int side,double u,int strand){
        Show.Run r=frame.run;
        boolean white=strand>=0;
        Vec3d p=attached(r,frame.t,side,u,strand);
        SleighSpark.emit(mc,p,frame.velocity,white?0xffffff:0x88deff,white?.077f:.069f,
                white?16+r.world.random.nextInt(7):7,.58f,0,0,
                ()->r.tick>=r.route.ticks()?null:attached(r,r.tick,side,u,strand));
    }
    // Re-evaluate attached points each tick rather than extrapolating along an old tangent on a bend.
    private static Vec3d attached(Show.Run r,int tick,int side,double u,int strand){
        Vec3d dir=r.direction(tick);double s=length(tick)*u;
        Vec3d p=base(r,tick,side).add(dir.multiply(s));
        if(strand<0)return p;
        double theta=Math.TAU*s/2.3+tick*.6+strand*Math.PI,dx=.155*Math.cos(theta);
        return p.add(dir.z*dx,.155*Math.sin(theta),-dir.x*dx);
    }
}
