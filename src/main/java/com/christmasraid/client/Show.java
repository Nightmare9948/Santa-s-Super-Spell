package com.christmasraid.client;

import com.christmasraid.Raid;
import com.christmasraid.config.RaidConfig;
import com.christmasraid.network.RaidNet;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.*;
import net.minecraft.client.sound.MovingSoundInstance;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.particle.*;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.*;
import org.joml.Vector3f;
import java.util.*;

public final class Show {
    private static final DustParticleEffect ICE=new DustParticleEffect(new Vector3f(.49f,.79f,1),1.2f);
    private static final int TRANSITION=8;
    private static final List<Run> RUNS=new ArrayList<>();
    private static final SleighModel MODEL=new SleighModel();
    private static final RenderLayer SLEIGH=RenderLayer.getEntityCutoutNoCull(Raid.id("textures/entity/sleigh_material.png"));
    private static final RenderLayer GLOW=RenderLayer.getEntityTranslucentEmissive(Raid.id("textures/entity/sleigh_glow.png"));
    private static Run focus;
    private static Melody song;

    private static final class Run {
        private static final double MAX_YAW_STEP=10, YAW_RESPONSE=.5;
        final RaidNet.Route route;
        final ClientWorld world;
        final double[] yaw;
        int tick;
        boolean started,skipped;
        int lastDrop=-100;
        float orbitYaw,orbitPitch;
        Vec3d side;
        Run(RaidNet.Route route,ClientWorld world){
            this.route=route;this.world=world;tick=-route.delay();
            yaw=buildYaw(route.samples());
        }
        private static double[] buildYaw(List<Vec3d> samples){
            int last=samples.size()-1;
            double[] result=new double[samples.size()];
            double angle=180;
            int first=0;
            for(int i=0;i<=last;i++){
                Vec3d d=samples.get(Math.min(last,i+2)).subtract(samples.get(Math.max(0,i-2)));
                if(d.horizontalLengthSquared()>1e-12){
                    angle=Math.toDegrees(Math.atan2(-d.x,d.z));
                    first=i;
                    break;
                }
            }
            Arrays.fill(result,0,first+1,angle);
            for(int i=first+1;i<=last;i++){
                Vec3d d=samples.get(Math.min(last,i+2)).subtract(samples.get(Math.max(0,i-2)));
                if(d.horizontalLengthSquared()>1e-12){
                    double raw=Math.toDegrees(Math.atan2(-d.x,d.z));
                    double turn=MathHelper.wrapDegrees(raw-angle);
                    angle+=Math.clamp(turn*YAW_RESPONSE,-MAX_YAW_STEP,MAX_YAW_STEP);
                }
                result[i]=angle;
            }
            return result;
        }
        boolean onStage(){return started&&tick<=route.ticks()+1;}
        Vec3d point(double t){double q=Math.clamp(t,0,route.ticks());return route.samples().get((int)q).lerp(route.samples().get(Math.min(route.ticks(),(int)q+1)),q%1);}
        Vec3d direction(double t){
            double q=Math.clamp(t,0,route.ticks());
            int i=(int)q;
            double angle=Math.toRadians(MathHelper.lerp(q-i,yaw[i],yaw[Math.min(route.ticks(),i+1)]));
            return new Vec3d(-Math.sin(angle),0,Math.cos(angle));
        }
    }

    public record View(Vec3d pos,float yaw,float pitch,float weight){}
    public static void start(RaidNet.Route route,ClientWorld world){if(world!=null&&route.ticks()>=1){
        RUNS.add(new Run(route,world));
        TargetRing.start(world,route,RaidClient.synced);
    }}
    public static void clear(){
        RUNS.clear();TargetRing.clear();focus=null;
        if(song!=null){song.stopNow();song=null;}
    }
    public static void skip(){
        if(!RaidConfig.client.allow_skip)return;
        // Only release the camera. The sleigh and its music keep going.
        for(Run r:RUNS)r.skipped=true;
        focus=null;
    }

    public static boolean takingOver(){
        if(focus==null||focus.skipped||RaidConfig.client.client_fidelity==RaidConfig.Fidelity.OFF||RaidConfig.client.camera_mode==RaidConfig.Camera.WORLD)return false;
        MinecraftClient mc=MinecraftClient.getInstance();
        return mc.world==focus.world&&mc.player!=null&&mc.player.isAlive()&&mc.getCameraEntity()==mc.player;
    }
    public static boolean locked(){return takingOver()&&RaidConfig.client.lock_input_during_cutscene;}
    public static boolean orbit(double dx,double dy){
        if(!takingOver())return false;
        boolean side=RaidConfig.client.camera_mode==RaidConfig.Camera.SIDE;
        float yaw=focus.orbitYaw+(float)dx*.15f;
        focus.orbitYaw=side?MathHelper.clamp(yaw,-35,35):MathHelper.wrapDegrees(yaw);
        focus.orbitPitch=MathHelper.clamp(focus.orbitPitch+(float)dy*.15f,side?-25:-45,side?25:60);
        return true;
    }
    public static void tick(MinecraftClient mc){
        if(mc.world==null){clear();return;}
        if(song!=null&&song.isDone())song=null;
        if(focus!=null&&!takingOver())focus=null;
        TargetRing.tick(mc);
        int chimes=0;
        for(Run r:RUNS){
            if(r.world!=mc.world)continue;
            if(r.tick<0){r.tick++;continue;}
            if(!r.started){
                r.started=true;
                if(!r.skipped&&focus==null&&mc.player!=null&&mc.player.isAlive()&&mc.getCameraEntity()==mc.player
                        &&RaidConfig.client.client_fidelity!=RaidConfig.Fidelity.OFF&&RaidConfig.client.camera_mode!=RaidConfig.Camera.WORLD){
                    focus=r;
                }
            }
            if(r.tick>r.route.ticks()){r.tick++;continue;}
            Vec3d p=r.point(r.tick);
            if(r.route.drops().contains(r.tick))r.lastDrop=r.tick;
            snowTrail(mc,r,p);
            for(int i=0;i<r.route.drops().size()&&chimes<3;i++){
                if(r.route.drops().get(i)!=r.tick)continue;
                float pitch=.94f+new Random(r.route.seed()+i).nextFloat()*.12f;
                RaidClient.reachSound("gift_spawn_chime",p,.85f*duck()/(1+chimes++*.6f),pitch,80);
            }
            if(r.tick%16==0)RaidClient.worldSound("sleigh_jingle",p,.20f*duck(),1);
            if(r.tick%9==0)RaidClient.worldSound("reindeer_run",p,.13f*duck(),.95f);
            r.tick++;
        }
        if(focus!=null&&focus.tick>focus.route.ticks())focus=null;
        RUNS.removeIf(r->r.world!=mc.world||r.tick>r.route.ticks()+1);
        updateSong(mc);
    }
    private static void updateSong(MinecraftClient mc){
        if(song!=null&&song.world!=mc.world){song.stopNow();song=null;}
        boolean play=RaidConfig.client.sound_melody_enabled&&RaidConfig.client.sound_melody_volume>0
                &&RUNS.stream().anyMatch(Run::onStage);
        if(play&&song==null){song=new Melody(mc.world);mc.getSoundManager().play(song);}
        if(song!=null){
            if(play)song.fade=0;
            else if(song.fade==0)song.fade=1;
        }
    }
    private static void snowTrail(MinecraftClient mc,Run run,Vec3d pos){
        var fidelity=RaidConfig.client.client_fidelity;
        double distance=mc.gameRenderer.getCamera().getPos().squaredDistanceTo(pos);
        if(fidelity==RaidConfig.Fidelity.OFF||distance>128*128)return;
        int count=fidelity==RaidConfig.Fidelity.FULL?(distance<36*36?14:7):4;
        count=switch(mc.options.getParticles().getValue()){
            case ALL->count;
            case DECREASED->Math.max(2,count/2);
            case MINIMAL->2;
        };
        var rng=run.world.random;
        Vec3d before=run.point(run.tick-1);
        Vec3d forward=run.direction(run.tick);
        Vec3d across=new Vec3d(forward.z,0,-forward.x);
        int step=fidelity==RaidConfig.Fidelity.FULL&&distance<36*36?1:2;
        step*=switch(mc.options.getParticles().getValue()){case ALL->1;case DECREASED->2;case MINIMAL->4;};
        var colors=HolidayParticles.COLORS;
        double phase=run.tick*.35;
        if(run.tick%step==0){
            for(int side=-1;side<=1;side+=2){
                Vec3d star=pos.add(forward.multiply(-1.25)).add(across.multiply(side*.9*Math.cos(phase))).add(0,.6*side*Math.sin(phase),0);
                mc.particleManager.addParticle(colors[(run.tick+(side+1)/2)%3],star.x,star.y,star.z,-forward.x*.05,0,-forward.z*.05);
            }
        }
        if(run.tick%(3*step)==0){
            Vec3d cloud=pos.add(across.multiply(run.tick%2==0?.62:-.62)).add(0,-.42,0);
            mc.particleManager.addParticle(ParticleTypes.CLOUD,cloud.x,cloud.y,cloud.z,-forward.x*.08,0,-forward.z*.08);
        }
        if(run.lastDrop==run.tick){
            int n=24/step;
            for(int i=0;i<n;i++){
                double a=i*Math.TAU/n,x=Math.cos(a),z=Math.sin(a);
                mc.particleManager.addParticle(colors[i%3==0?i/3%3:2],pos.x+x*.55,pos.y-.72,pos.z+z*.55,x*.12,-.04,z*.12);
            }
        }
        for(int i=0;i<count;i++){
            double along=(i+rng.nextDouble())/count;
            boolean sled=i%3!=0;
            double sideways=(i%2==0?-1:1)*(sled?.60:.82)+(rng.nextDouble()-.5)*.52;
            Vec3d spawn=before.lerp(pos,along).add(forward.multiply(sled?-1.22:2.55))
                    .add(across.multiply(sideways)).add(0,(sled?.04:.38)+rng.nextDouble()*(sled?.65:1.0),0);
            Vec3d drift=forward.multiply(-.038).add(across.multiply((rng.nextDouble()-.5)*.045));
            boolean flake=i%4!=2;
            var particle=mc.particleManager.addParticle(flake?ParticleTypes.SNOWFLAKE:ICE,spawn.x,spawn.y,spawn.z,drift.x,-.012,drift.z);
            if(particle!=null)particle.setMaxAge(48+rng.nextInt(25));
        }
    }
    public static float duck(){return song!=null&&!song.isDone()&&song.fade==0?.64f:1;}
    public static float weight(float delta){
        if(!takingOver())return 0;
        double elapsed=Math.max(0,focus.tick-1+delta);
        float f=(float)Math.clamp(Math.min(elapsed,focus.route.ticks()-elapsed)/TRANSITION,0,1);
        return f*f*(3-2*f);
    }
    public static View view(float delta){
        float w=weight(delta);if(w<=0)return null;
        double time=focus.tick-1+delta;
        Vec3d p=focus.point(time),dir=focus.direction(time),camera,target;
        boolean side=RaidConfig.client.camera_mode==RaidConfig.Camera.SIDE;
        if(side){
            if(focus.side==null){Vec3d mid=focus.point(focus.route.ticks()/2.0),d=focus.direction(focus.route.ticks()/2.0);focus.side=mid.add(-d.z*21,7,d.x*21);}
            camera=focus.side;target=p.add(dir.multiply(1.8));
        }else{
            // Mouse movement orbits the sleigh, not the player; leave the player's heading untouched.
            target=p.add(dir.multiply(2)).add(0,-1,0);
            double azimuth=Math.atan2(-dir.x,dir.z)+Math.toRadians(12+focus.orbitYaw);
            double elevation=Math.toRadians(23+focus.orbitPitch),radius=14;
            double horizontal=Math.cos(elevation)*radius;
            camera=target.add(Math.sin(azimuth)*horizontal,Math.sin(elevation)*radius,-Math.cos(azimuth)*horizontal);
        }
        Vec3d look=target.subtract(camera);
        float yaw=(float)Math.toDegrees(Math.atan2(-look.x,look.z));
        float pitch=(float)-Math.toDegrees(Math.atan2(look.y,look.horizontalLength()));
        if(side){
            // Pan from the fixed tripod without turning or moving the player.
            yaw+=focus.orbitYaw;
            pitch=MathHelper.clamp(pitch+focus.orbitPitch,-90,90);
        }
        return new View(camera,yaw,pitch,w);
    }
    public static void render(WorldRenderContext ctx){
        if(ctx.matrixStack()==null||ctx.consumers()==null||RaidConfig.client.client_fidelity==RaidConfig.Fidelity.OFF)return;
        var matrices=ctx.matrixStack();var camera=ctx.camera();
        float delta=ctx.tickCounter().getTickDelta(false);
        for(Run r:RUNS){
            if(r.world!=ctx.world()||!r.started||r.tick>r.route.ticks()+1)continue;
            double t=r.tick-1+delta;Vec3d p=r.point(t),rel=p.subtract(camera.getPos()),dir=r.direction(t);
            if(rel.lengthSquared()>128*128)continue;
            matrices.push();matrices.translate(rel.x,rel.y+Math.sin(t*.18)*.12,rel.z);
            matrices.multiply(RotationAxis.POSITIVE_Y.rotation((float)Math.atan2(dir.x,dir.z)+MathHelper.PI));
            float scale=(float)Math.clamp(Math.min(t,r.route.ticks()-t)/6,0,1);
            if(scale<=0){matrices.pop();continue;}
            matrices.scale(-scale,-scale,scale);
            double age=Math.max(0,t-r.lastDrop);
            float pulse=(float)(-.32*Math.cos(age*.92)*Math.exp(-age*.32));
            MODEL.render(matrices,ctx.consumers().getBuffer(SLEIGH), (float)t,pulse);
            matrices.pop();
            if(rel.lengthSquared()<96*96){
                matrices.push();
                matrices.translate(rel.x,rel.y+Math.sin(t*.18)*.12-.42,rel.z);
                matrices.multiply(camera.getRotation());
                float size=scale*(1.45f+.18f*MathHelper.sin((float)t*.18f));
                VoidMapRenderer.quad(matrices.peek(),ctx.consumers().getBuffer(GLOW),size,size*.64f,0,1,0x86ffce60);
                matrices.pop();
            }
        }
    }
    private static final class Melody extends MovingSoundInstance {
        final ClientWorld world;
        int fade;
        Melody(ClientWorld world){
            super(Raid.sound("sleigh_melody_christmas").value(),SoundCategory.NEUTRAL,SoundInstance.createRandom());
            this.world=world;relative=true;attenuationType=AttenuationType.NONE;
            repeat=true;repeatDelay=0;volume=(float)RaidConfig.client.sound_melody_volume;
        }
        void stopNow(){setDone();}
        @Override public void tick(){
            if(fade>0)fade++;
            volume=RaidConfig.client.sound_melody_enabled?(float)RaidConfig.client.sound_melody_volume*(fade==0?1:Math.max(0,1-fade/9f)):0;
            if(fade>=9)setDone();
        }
    }
}
