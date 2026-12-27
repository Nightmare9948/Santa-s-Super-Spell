package com.christmasraid;

import com.christmasraid.config.RaidConfig;
import com.christmasraid.game.*;
import com.christmasraid.network.RaidNet;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.entity.*;
import net.minecraft.item.*;
import net.minecraft.registry.*;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.CommandManager;
import net.minecraft.sound.SoundEvent;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import java.util.*;

public final class Raid implements ModInitializer {
    public static final String MOD_ID = "santas_super_spell";
    // Keep old registry and asset names so existing worlds retain their items.
    public static Identifier id(String path) { return Identifier.of("christmas_raid",path); }
    public static final Item BELL = Registry.register(Registries.ITEM,id("christmas_bell"),new Item(new Item.Settings()));
    public static final Item SPELL = Registry.register(Registries.ITEM,id("spell_bottle"),new SpellBottle(new Item.Settings().maxCount(16)));
    public static final Item SLEIGH_ICON = Registry.register(Registries.ITEM,id("sleigh_icon"),new Item(new Item.Settings().maxCount(1)));
    public static final Item GIFT_ICON = Registry.register(Registries.ITEM,id("gift_icon"),new Item(new Item.Settings()));
    public static final EntityType<SpellShot> SHOT = entity("spell_projectile",EntityType.Builder.<SpellShot>create(SpellShot::new,SpawnGroup.MISC).dimensions(.25f,.25f).maxTrackingRange(4).trackingTickInterval(5));
    public static final EntityType<GiftBomb> GIFT = entity("christmas_gift_bomb",EntityType.Builder.<GiftBomb>create(GiftBomb::new,SpawnGroup.MISC).dimensions(.4f,.4f).maxTrackingRange(6).trackingTickInterval(2));
    public static final net.minecraft.particle.SimpleParticleType SLEIGH_SPARK = Registry.register(
            Registries.PARTICLE_TYPE, id("sleigh_spark"), net.fabricmc.fabric.api.particle.v1.FabricParticleTypes.simple());
    public static final net.minecraft.particle.SimpleParticleType FESTIVE_SPARK = Registry.register(
            Registries.PARTICLE_TYPE, id("festive_spark"), net.fabricmc.fabric.api.particle.v1.FabricParticleTypes.simple());
    private static final Map<String,RegistryEntry.Reference<SoundEvent>> SOUNDS = new HashMap<>();
    private static <T extends Entity> EntityType<T> entity(String name, EntityType.Builder<T> builder) {
        return Registry.register(Registries.ENTITY_TYPE,id(name),builder.disableSummon().disableSaving().build(id(name).toString()));
    }
    public static RegistryEntry.Reference<SoundEvent> sound(String name) { return SOUNDS.get(name); }
    @Override public void onInitialize() {
        for (String name : List.of("sleigh_jingle","reindeer_run","sleigh_whoosh","gift_drop","gift_spawn_chime","gift_fall_whistle","gift_explode","map_mark_ding","throw_shatter_dingdang","sleigh_melody_christmas","map_deny","cooldown_deny")) {
            SOUNDS.put(name,Registry.registerReference(Registries.SOUND_EVENT,id(name),SoundEvent.of(id(name))));
        }
        RaidConfig.server = RaidConfig.load("server",new RaidConfig.Server());
        RaidNet.register();
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.INGREDIENTS).register(e->e.add(BELL));
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.COMBAT).register(e->e.add(SPELL));
        net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer,newPlayer,alive)->{
            Strikes.closeFocus(oldPlayer);Strikes.syncFocus(newPlayer);
        });
        ServerTickEvents.END_WORLD_TICK.register(Strikes::tick);
        ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((player,origin,destination)->{
            Strikes.closeFocus(player);
            for(var other:origin.getPlayers())
                RaidNet.send(player,new RaidNet.Focus(RaidNet.PROTOCOL,other.getUuid(),false));
            Strikes.syncFocus(player);
            if (RaidConfig.server.cooldown_reset_on_dimension_change) player.getItemCooldownManager().remove(SPELL);
        });
        CommandRegistrationCallback.EVENT.register((dispatcher,registries,environment)->dispatcher.register(CommandManager.literal("christmas_raid")
            .then(CommandManager.literal("reload").requires(s->s.hasPermissionLevel(2)).executes(ctx->{
                reload(ctx.getSource().getServer()); ctx.getSource().sendFeedback(()->Text.translatable("christmas_raid.command.reload"),true); return 1;
            }))));
    }
    public static void reload(MinecraftServer server) {
        RaidConfig.server = RaidConfig.load("server",new RaidConfig.Server());
        server.getPlayerManager().getPlayerList().forEach(RaidNet::config);
    }
}
