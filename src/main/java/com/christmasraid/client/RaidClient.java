package com.christmasraid.client;

import com.christmasraid.Raid;
import com.christmasraid.config.RaidConfig;
import com.christmasraid.game.Strikes;
import com.christmasraid.network.RaidNet;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.*;
import net.fabricmc.fabric.api.client.rendering.v1.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.render.entity.FlyingItemEntityRenderer;
import net.minecraft.client.sound.*;
import net.minecraft.client.util.InputUtil;
import com.christmasraid.game.GiftBomb;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;

public final class RaidClient implements ClientModInitializer {
    static RaidConfig.Server synced=new RaidConfig.Server();
    private static long requested;
    private static int bursts;
    static void reachSound(String name,Vec3d p,float volume,float pitch,int range){
        var mc=MinecraftClient.getInstance();
        double distance=mc.gameRenderer.getCamera().getPos().distanceTo(p);
        float gain=(float)Math.max(0,1-distance/range);
        if(gain>0)mc.getSoundManager().play(new PositionedSoundInstance(Raid.id(name),SoundCategory.NEUTRAL,
                volume*gain*gain,pitch,SoundInstance.createRandom(),false,0,SoundInstance.AttenuationType.NONE,p.x,p.y,p.z,false));
    }
    @Override public void onInitializeClient(){
        RaidConfig.client=RaidConfig.load("client",new RaidConfig.Client());
        HolidayItemModels.register();
        SleighSpark.register();
        WorldRenderEvents.AFTER_ENTITIES.register(TargetRingRenderer::render);
        EntityRendererRegistry.register(Raid.SHOT,FlyingItemEntityRenderer::new);
        EntityRendererRegistry.register(Raid.GIFT,GiftRenderer::new);
        WorldRenderEvents.AFTER_ENTITIES.register(Show::render);
        WorldRenderEvents.AFTER_ENTITIES.register(VoidMapRenderer::render);
        ClientPlayNetworking.registerGlobalReceiver(RaidNet.Focus.ID,(v,c)->{
            if(check(v.version(),c.client()))VoidMapRenderer.set(v.player(),v.active());
        });
        KeyBinding map=key("map",GLFW.GLFW_KEY_M),skip=key("skip",GLFW.GLFW_KEY_J);
        KeyBinding settings=key("settings",GLFW.GLFW_KEY_K);
        ClientPlayConnectionEvents.DISCONNECT.register((handler,mc)->{VoidMapRenderer.clear();Show.clear();HolidayParticles.clear();GiftWhistles.clear();synced=new RaidConfig.Server();requested=0;});
        ClientPlayNetworking.registerGlobalReceiver(RaidNet.Config.ID,(v,c)->{
            if(!check(v.version(),c.client()))return;
            if(!RaidNet.release().equals(v.release())) {
                c.client().getNetworkHandler().getConnection().disconnect(Text.translatable("christmas_raid.network.version"));
                return;
            }
            if(ClientPlayNetworking.canSend(RaidNet.Hello.ID)) ClientPlayNetworking.send(new RaidNet.Hello(RaidNet.PROTOCOL,RaidNet.release()));
            synced=RaidConfig.decode(v.json(),new RaidConfig.Server());
        });
        ClientPlayNetworking.registerGlobalReceiver(RaidNet.Sync.ID,(v,c)->{
            if(!check(v.version(),c.client()))return;
            var mc=c.client();if(requested==0 || System.nanoTime()-requested>3_000_000_000L || mc.world==null || mc.currentScreen!=null){
                if(!(mc.currentScreen instanceof RadarScreen)&&ClientPlayNetworking.canSend(RaidNet.Close.ID))
                    ClientPlayNetworking.send(new RaidNet.Close(RaidNet.PROTOCOL));
                return;
            }
            requested=0;mc.setScreen(new RadarScreen(v,mc.world));
        });
        ClientPlayNetworking.registerGlobalReceiver(RaidNet.Route.ID,(v,c)->{if(check(v.version(),c.client()))Show.start(v,c.client().world);});
        ClientPlayNetworking.registerGlobalReceiver(RaidNet.Shatter.ID,(v,c)->{
            if(!check(v.version(),c.client())||c.client().world==null)return;
            HolidayParticles.burst(c.client(),v.pos(),v.seed(),false);
            var rng=new java.util.Random(v.seed());
            worldSound("throw_shatter_dingdang",v.pos(),1.9f*(float)RaidConfig.client.sound_throw_volume,(float)(1.01+rng.nextDouble()*.04));
        });
        ClientPlayNetworking.registerGlobalReceiver(RaidNet.GiftBurst.ID,(v,c)->{
            var mc=c.client();
            if(!check(v.version(),mc)||mc.world==null)return;
            HolidayParticles.burst(mc,v.pos(),v.seed(),true);
            TargetRing.onBurst(mc.world,v.pos());
            if(bursts<3){
                float pitch=.9f+new java.util.Random(v.seed()).nextFloat()*.22f;
                reachSound("gift_explode",v.pos(),2.2f/(1+bursts++),pitch,80);
            }
        });
        ClientTickEvents.END_CLIENT_TICK.register(mc->{
            bursts=0;
            while(skip.wasPressed())Show.skip();
            while(settings.wasPressed()){
                if(mc.currentScreen!=null||mc.player==null||Show.locked())continue;
                mc.setScreen(new RaidSettings(null));
            }
            while(map.wasPressed()){
                if(mc.currentScreen!=null||mc.player==null||Show.locked())continue;
                if(!Strikes.holds(mc.player)){notice(mc,"hold");continue;}
                if(mc.player.getItemCooldownManager().isCoolingDown(Raid.SPELL)){notice(mc,"cooldown");continue;}
                if(ClientPlayNetworking.canSend(RaidNet.Open.ID)){requested=System.nanoTime();ClientPlayNetworking.send(new RaidNet.Open(RaidNet.PROTOCOL));}
            }
            if(!mc.isPaused()) {
                Show.tick(mc);
                HolidayParticles.tick(mc);
                GiftWhistles.tick(mc);
                if(mc.world!=null && RaidConfig.client.client_fidelity!=RaidConfig.Fidelity.OFF)
                    for(var entity:mc.world.getEntities()) if(entity instanceof GiftBomb gift&&gift.fuse()<0&&gift.age%3==0){
                        double d=gift.squaredDistanceTo(mc.gameRenderer.getCamera().getPos());
                        if(d>=48*48)continue;
                        int step=RaidConfig.client.client_fidelity==RaidConfig.Fidelity.FULL&&d<36*36?1:2;
                        step*=switch(mc.options.getParticles().getValue()){case ALL->1;case DECREASED->2;case MINIMAL->4;};
                        if((gift.age/3+gift.getId())%step==0)GiftRenderer.trail(gift);
                    }
            }
        });
    }
    private static KeyBinding key(String n,int k){return KeyBindingHelper.registerKeyBinding(new KeyBinding("key.christmas_raid."+n,InputUtil.Type.KEYSYM,k,"key.categories.christmas_raid"));}
    private static boolean check(int v,MinecraftClient mc){
        if(v==RaidNet.PROTOCOL)return true;
        if(mc.getNetworkHandler()!=null)mc.getNetworkHandler().getConnection().disconnect(Text.translatable("christmas_raid.network.version"));
        return false;
    }
    public static void notice(MinecraftClient mc,String key){if(mc.player!=null)Strikes.message(mc.player,key);uiSound(key.equals("cooldown")?"cooldown_deny":"map_deny",.12f,.85f);}
    static void uiSound(String name,float volume,float pitch){
        if(volume>0)MinecraftClient.getInstance().getSoundManager().play(PositionedSoundInstance.master(Raid.sound(name).value(),pitch,volume));
    }
    static void worldSound(String name,Vec3d p,float volume,float pitch){
        if(volume>0)MinecraftClient.getInstance().getSoundManager().play(new PositionedSoundInstance(Raid.sound(name).value(),SoundCategory.NEUTRAL,volume,pitch,SoundInstance.createRandom(),p.x,p.y,p.z));
    }
}
