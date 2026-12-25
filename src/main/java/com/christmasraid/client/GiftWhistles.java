package com.christmasraid.client;

import com.christmasraid.Raid;
import com.christmasraid.game.GiftBomb;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.MovingSoundInstance;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import java.util.*;

final class GiftWhistles {
    private static final int MAX_VOICES=24, FLIGHT_VOICES=20;
    private static final Map<GiftBomb,Whistle> VOICES=new IdentityHashMap<>();
    private static final List<Candidate> CANDIDATES=new ArrayList<>();
    private static final Set<GiftBomb> SELECTED=Collections.newSetFromMap(new IdentityHashMap<>());
    private record Candidate(GiftBomb gift,double distance){}
    private static float mix=1;

    static void tick(MinecraftClient mc){
        if(mc.world==null){clear();return;}
        var ear=mc.gameRenderer.getCamera().getPos();
        VOICES.values().removeIf(voice->{
            if(voice.gift.getWorld()!=mc.world)voice.stop();
            return voice.isDone();
        });
        CANDIDATES.clear();SELECTED.clear();
        for(var entity:mc.world.getEntities())if(entity instanceof GiftBomb gift&&!gift.isRemoved()&&gift.fuse()<0){
            double d=gift.squaredDistanceTo(ear);
            if(d<64*64)CANDIDATES.add(new Candidate(gift,d));
        }
        CANDIDATES.sort(Comparator.comparingDouble(Candidate::distance).thenComparingInt(c->c.gift.getId()));
        float total=0;
        int count=Math.min(FLIGHT_VOICES,CANDIDATES.size());
        for(int i=0;i<count;i++){
            var c=CANDIDATES.get(i);
            SELECTED.add(c.gift);
            Whistle v=VOICES.get(c.gift);
            total+=gain(Math.sqrt(c.distance))*(v==null?.38f:v.energy());
        }
        for(Whistle v:VOICES.values()){
            v.selected=SELECTED.contains(v.gift);
            if(!v.selected)total+=v.getVolume()*.55f;
        }
        mix=MathHelper.lerp(.35f,mix,Math.min(1,1.65f/Math.max(.1f,total)));
        for(int i=0;i<count&&VOICES.size()<MAX_VOICES;i++){
            GiftBomb gift=CANDIDATES.get(i).gift;
            if(!VOICES.containsKey(gift)){
                var voice=new Whistle(gift);
                VOICES.put(gift,voice);mc.getSoundManager().play(voice);
            }
        }
        CANDIDATES.clear();SELECTED.clear();
    }
    private static float gain(double distance){
        float a=(float)MathHelper.clamp((64-distance)/55,0,1);return a*a;
    }
    static void clear(){VOICES.values().forEach(Whistle::stop);VOICES.clear();CANDIDATES.clear();SELECTED.clear();mix=1;}

    private static final class Whistle extends MovingSoundInstance {
        private final GiftBomb gift;
        private final float offset;
        private double speed;
        private float descent,approach,fadeFrom;
        private int age,fade;
        private boolean selected=true;
        Whistle(GiftBomb gift){
            super(Raid.sound("gift_fall_whistle").value(),SoundCategory.NEUTRAL,SoundInstance.createRandom());
            this.gift=gift;
            offset=(new Random(gift.getId()*0x9e3779b97f4a7c15L).nextFloat()-.5f)*.16f;
            repeat=true;repeatDelay=0;pitch=.86f+offset;attenuationType=AttenuationType.NONE;
            move();volume=.08f*gain(distance(MinecraftClient.getInstance().gameRenderer.getCamera().getPos()));
        }
        private double distance(Vec3d ear){return Math.sqrt(ear.squaredDistanceTo(x,y,z));}
        private void move(){x=gift.getX();y=gift.getY();z=gift.getZ();}
        private float energy(){return .30f+.40f*descent+.16f*approach;}
        void stop(){setDone();}
        @Override public void tick(){
            var mc=MinecraftClient.getInstance();
            if(gift.getWorld()!=mc.world){stop();return;}
            if(gift.isRemoved()||gift.fuse()>=0||!selected){
                if(fade==0)fadeFrom=volume;
                volume=fadeFrom*(1-++fade/4f);
                if(fade>=4)stop();
                return;
            }
            fade=0;
            double px=x,py=y,pz=z;move();
            Vec3d ear=mc.gameRenderer.getCamera().getPos();
            double dist=distance(ear);
            speed=MathHelper.lerp(.25,speed,Math.max(0,py-y));
            descent=(float)MathHelper.clamp(speed/1.8,0,1);
            double closing=((ear.x-x)*(x-px)+(ear.y-y)*(y-py)+(ear.z-z)*(z-pz))/Math.max(dist,.5);
            approach=(float)MathHelper.clamp(closing/2,0,1);
            pitch=MathHelper.lerp(.15f,pitch,MathHelper.clamp(.86f+.38f*descent+.22f*approach+offset,.78f,1.55f));
            volume=MathHelper.lerp(.45f,volume,energy()*gain(dist)*mix*Math.min(1,++age/3f));
        }
    }
}
