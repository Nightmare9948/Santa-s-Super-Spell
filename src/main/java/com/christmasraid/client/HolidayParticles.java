package com.christmasraid.client;

import com.christmasraid.config.RaidConfig;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.particle.*;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;

import java.util.ArrayDeque;
import java.util.Random;

/** The initial flash and the slower, drifting wreath use independent particle lifetimes. */
final class HolidayParticles {
    private static final DustParticleEffect RED=new DustParticleEffect(new Vector3f(.97f,.09f,.20f),1.65f);
    private static final DustParticleEffect GREEN=new DustParticleEffect(new Vector3f(.19f,.94f,.35f),1.55f);
    private static final DustParticleEffect GOLD=new DustParticleEffect(new Vector3f(1,.76f,.16f),1.55f);
    private static final ArrayDeque<Cloud> CLOUDS=new ArrayDeque<>();

    private HolidayParticles(){}
    static void clear(){CLOUDS.clear();}
    static void burst(MinecraftClient mc,Vec3d pos,long seed,boolean gift){
        if(mc.world==null||RaidConfig.client.client_fidelity==RaidConfig.Fidelity.OFF)return;
        double distance=mc.gameRenderer.getCamera().getPos().squaredDistanceTo(pos);
        if(distance>80*80)return;
        boolean full=RaidConfig.client.client_fidelity==RaidConfig.Fidelity.FULL&&distance<36*36;
        var cloud=new Cloud(mc.world,pos,seed);
        if(gift){confetti(mc,cloud,full,distance);return;}
        for(int i=0;i<(full?24:8);i++){
            double a=i*Math.TAU/(full?24:8),r=1.65*(.35+cloud.random.nextDouble()*.65);
            double dx=Math.cos(a),dz=Math.sin(a);
            Vec3d p=pos.add(dx*r,.2+cloud.random.nextDouble()*.75,dz*r);
            ParticleEffect effect=i%4==0?GOLD:RED;
            particle(cloud,effect,p,new Vec3d(dx*.035,.035,dz*.035));
        }
        if(CLOUDS.size()>=96)CLOUDS.removeFirst();
        CLOUDS.addLast(cloud);
    }
    static final DustParticleEffect[] COLORS={RED,GREEN,GOLD,new DustParticleEffect(new Vector3f(1,1,1),1)};
    private static final DustParticleEffect[] PAPER_COLORS={
        new DustParticleEffect(new Vector3f(1,.08f,.16f),.4f),new DustParticleEffect(new Vector3f(.13f,1,.32f),.48f),
        new DustParticleEffect(new Vector3f(1,.75f,.1f),.55f),new DustParticleEffect(new Vector3f(1,1,1),.45f)};
    private static final ItemStackParticleEffect PAPER=new ItemStackParticleEffect(ParticleTypes.ITEM,new net.minecraft.item.ItemStack(net.minecraft.item.Items.PAPER));
    private static void confetti(MinecraftClient mc,Cloud c,boolean full,double distance){
        int scale=full?1:distance<64*64?2:4;
        scale*=switch(mc.options.getParticles().getValue()){case ALL->1;case DECREASED->2;case MINIMAL->4;};
        var pos=c.pos.add(0,.16,0);
        particle(c,ParticleTypes.FLASH,pos,Vec3d.ZERO);
        if(scale<=2)particle(c,ParticleTypes.POOF,pos,Vec3d.ZERO);
        int paper=10/scale;
        for(int i=0;i<paper+36/scale;i++){
            double a=c.random.nextDouble()*Math.TAU,r=.1+c.random.nextDouble()*.16;
            var effect=i<paper?PAPER:PAPER_COLORS[c.random.nextInt(4)];
            var p=mc.particleManager.addParticle(effect,pos.x,pos.y,pos.z,Math.cos(a)*r,.1+c.random.nextDouble()*.24,Math.sin(a)*r);
            if(p!=null&&i>=paper)p.setMaxAge(30+c.random.nextInt(21));
        }
    }
    static void tick(MinecraftClient mc){
        if(mc.world==null||RaidConfig.client.client_fidelity==RaidConfig.Fidelity.OFF){clear();return;}
        Vec3d eye=mc.gameRenderer.getCamera().getPos();
        for(var it=CLOUDS.iterator();it.hasNext();){
            Cloud c=it.next();
            if(c.world!=mc.world||++c.age>28){it.remove();continue;}
            double distance=eye.squaredDistanceTo(c.pos);
            boolean full=distance<36*36&&RaidConfig.client.client_fidelity==RaidConfig.Fidelity.FULL;
            if(distance>64*64||c.age%(full?4:8)!=0)continue;
            for(int i=0;i<(full?3:1);i++){
                double a=c.random.nextDouble()*Math.TAU,r=Math.sqrt(c.random.nextDouble())*2.15;
                Vec3d p=c.pos.add(Math.cos(a)*r,.3+c.age*.025+c.random.nextDouble()*.9,Math.sin(a)*r);
                ParticleEffect effect=i==0?ParticleTypes.SNOWFLAKE:i==1?GOLD:i==2?RED:GREEN;
                particle(c,effect,p,new Vec3d((c.random.nextDouble()-.5)*.04,-.025,(c.random.nextDouble()-.5)*.04));
            }
        }
    }
    private static void particle(Cloud c,ParticleEffect effect,Vec3d p,Vec3d v){
        c.world.addParticle(effect,p.x,p.y,p.z,v.x,v.y,v.z);
    }
    private static final class Cloud {
        final ClientWorld world;
        final Vec3d pos;
        final Random random;
        int age;
        Cloud(ClientWorld world,Vec3d pos,long seed){this.world=world;this.pos=pos;random=new Random(seed);}
    }
}
