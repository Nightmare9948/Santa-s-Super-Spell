package com.christmasraid.client;

import com.christmasraid.Raid;
import com.christmasraid.config.RaidConfig;
import net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.particle.*;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.particle.SimpleParticleType;
import net.minecraft.util.math.Vec3d;
import java.util.function.Supplier;

/** Both sprites share local styling. No particle parameters cross the network. */
final class SleighSpark extends SpriteBillboardParticle {
    private float initialSize=.12f, endSize=.048f, fadeStart=.55f, drag, gravity;
    private float initialAlpha=1f;
    private Supplier<Vec3d> anchor;
    private static int generation;
    private final int born=generation;
    static void clear(){generation++;}
    static void register(){
        var registry=ParticleFactoryRegistry.getInstance();
        registry.register(Raid.SLEIGH_SPARK, sprites ->
                (type,world,x,y,z,vx,vy,vz)->new SleighSpark(world,sprites,x,y,z,vx,vy,vz));
        registry.register(Raid.FESTIVE_SPARK, sprites ->
                (type,world,x,y,z,vx,vy,vz)->new SleighSpark(world,sprites,x,y,z,vx,vy,vz));
    }
    private SleighSpark(ClientWorld world,SpriteProvider sprites,double x,double y,double z,double vx,double vy,double vz){
        super(world,x,y,z);
        collidesWithWorld=false;
        setSprite(sprites);setVelocity(vx,vy,vz);maxAge=56;scale=initialSize;
    }
    static void emit(MinecraftClient mc,Vec3d p,Vec3d velocity,int rgb,float size,int life,float fade,float drag,float gravity,Supplier<Vec3d> anchor){
        emit(Raid.SLEIGH_SPARK,mc,p,velocity,rgb,1f,size,life,fade,drag,gravity,anchor);
    }
    static void emit(SimpleParticleType type,MinecraftClient mc,Vec3d p,Vec3d velocity,
                     int rgb,float baseAlpha,float size,int life,float fade,float drag,float gravity,Supplier<Vec3d> anchor){
        var particle=mc.particleManager.addParticle(type,p.x,p.y,p.z,velocity.x,velocity.y,velocity.z);
        if(particle instanceof SleighSpark spark){
            spark.setColor((rgb>>16&255)/255f,(rgb>>8&255)/255f,(rgb&255)/255f);
            spark.initialAlpha=spark.alpha=baseAlpha;
            spark.initialSize=spark.scale=size;spark.endSize=size*.4f;
            spark.maxAge=life;spark.fadeStart=fade;spark.drag=drag;spark.gravity=gravity;
            spark.anchor=anchor;
        }
    }
    @Override public ParticleTextureSheet getType(){return ParticleTextureSheet.PARTICLE_SHEET_TRANSLUCENT;}
    @Override protected int getBrightness(float delta){return 0xf000f0;}
    @Override public void tick(){
        if(born!=generation||RaidConfig.client.client_fidelity==RaidConfig.Fidelity.OFF||++age>=maxAge){markDead();return;}
        prevPosX=x;prevPosY=y;prevPosZ=z;
        if(anchor!=null){
            Vec3d pos=anchor.get();
            if(pos==null){markDead();return;}
            setPos(pos.x,pos.y,pos.z);
        }else{
            setPos(x+velocityX,y+velocityY,z+velocityZ);
            velocityX*=1-drag;velocityZ*=1-drag;velocityY=velocityY*(1-drag)-gravity;
        }
        float t=Math.clamp((age/(float)maxAge-fadeStart)/(1-fadeStart),0,1);
        float fade=1-t*t*(3-2*t);
        alpha=initialAlpha*fade;
        scale=endSize+(initialSize-endSize)*fade;
    }
}
