package com.christmasraid.client;

import com.christmasraid.Raid;
import com.christmasraid.game.GiftBomb;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.MovingSoundInstance;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.MathHelper;

import java.util.IdentityHashMap;
import java.util.Map;

final class GiftWhistles {
    private static final int MAX_VOICES=10;
    private static final Map<GiftBomb,Whistle> VOICES=new IdentityHashMap<>();

    static void tick(MinecraftClient mc){
        var pos=mc.gameRenderer.getCamera().getPos();
        VOICES.entrySet().removeIf(entry->{
            var gift=entry.getKey();var voice=entry.getValue();
            if(voice.isDone())return true;
            if(gift.isRemoved()||gift.getWorld()!=mc.world||gift.fuse()>=0||gift.squaredDistanceTo(pos)>52*52){
                voice.stop();return true;
            }
            return false;
        });
        if(mc.world==null||VOICES.size()>=MAX_VOICES)return;
        for(var entity:mc.world.getEntities()){
            if(entity instanceof GiftBomb gift&&gift.fuse()<0&&!gift.isRemoved()&&!VOICES.containsKey(gift)&&gift.squaredDistanceTo(pos)<44*44){
                var voice=new Whistle(gift);
                VOICES.put(gift,voice);mc.getSoundManager().play(voice);
                if(VOICES.size()>=MAX_VOICES)break;
            }
        }
    }
    static void clear(){VOICES.values().forEach(Whistle::stop);VOICES.clear();}

    private static final class Whistle extends MovingSoundInstance {
        private final GiftBomb gift;
        private double lastY,speed;
        private int age;
        Whistle(GiftBomb gift){
            super(Raid.sound("gift_fall_whistle").value(),SoundCategory.NEUTRAL,SoundInstance.createRandom());
            this.gift=gift;repeat=true;repeatDelay=0;pitch=.88f;
            // Keep the direction of the gift without the default 16-block fadeout.
            attenuationType=AttenuationType.NONE;
            move();lastY=y;volume=.28f*distanceGain();
        }
        private void move(){x=gift.getX();y=gift.getY();z=gift.getZ();}
        private float distanceGain(){
            var ear=MinecraftClient.getInstance().gameRenderer.getCamera().getPos();
            double distance=Math.sqrt(ear.squaredDistanceTo(x,y,z));
            return (float)MathHelper.clamp((55-distance)/43,.06,1);
        }
        void stop(){setDone();}
        @Override public void tick(){
            if(gift.isRemoved()||gift.fuse()>=0||gift.getWorld()!=MinecraftClient.getInstance().world){stop();return;}
            move();speed=MathHelper.lerp(.25,speed,Math.max(0,lastY-y));lastY=y;
            float descent=(float)MathHelper.clamp(speed/1.8,0,1);
            pitch=.88f+.37f*descent;
            float mix=(float)Math.sqrt(Math.min(3,Math.max(1,VOICES.size())));
            volume=(.43f+.52f*descent)*distanceGain()*Math.min(1,++age/3f)/mix;
        }
    }
}
