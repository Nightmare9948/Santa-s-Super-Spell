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
    @Override public void onInitializeClient(){
        RaidConfig.client=RaidConfig.load("client",new RaidConfig.Client());
        HolidayItemModels.register();
        EntityRendererRegistry.register(Raid.SHOT,FlyingItemEntityRenderer::new);
        EntityRendererRegistry.register(Raid.GIFT,GiftRenderer::new);
        WorldRenderEvents.AFTER_ENTITIES.register(Show::render);
        KeyBinding map=key("map",GLFW.GLFW_KEY_M),skip=key("skip",GLFW.GLFW_KEY_J);
        ClientPlayConnectionEvents.DISCONNECT.register((handler,mc)->{Show.clear();HolidayParticles.clear();GiftWhistles.clear();synced=new RaidConfig.Server();requested=0;});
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
            var mc=c.client();if(requested==0 || System.nanoTime()-requested>3_000_000_000L || mc.world==null || mc.currentScreen!=null)return;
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
            if(check(v.version(),c.client()))HolidayParticles.burst(c.client(),v.pos(),v.seed(),true);
        });
        ClientTickEvents.END_CLIENT_TICK.register(mc->{
            while(skip.wasPressed())Show.skip();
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
                if(mc.world!=null && RaidConfig.client.client_fidelity==RaidConfig.Fidelity.FULL)
                    for(var entity:mc.world.getEntities()) if(entity instanceof GiftBomb gift && gift.squaredDistanceTo(mc.gameRenderer.getCamera().getPos())<48*48) GiftRenderer.trail(gift);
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
