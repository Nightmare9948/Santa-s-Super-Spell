package com.christmasraid.network;

import com.christmasraid.Raid;
import com.christmasraid.config.RaidConfig;
import com.christmasraid.game.Strikes;
import net.fabricmc.fabric.api.networking.v1.*;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.math.*;
import java.util.*;
import java.util.function.Function;

public final class RaidNet {
    public static final int PROTOCOL = 4;
    public record Focus(int version,UUID player,boolean active) implements CustomPayload {
        public static final Id<Focus> ID=new Id<>(Raid.id("map_focus"));
        public Id<Focus> getId(){return ID;}
    }
    public record Close(int version) implements CustomPayload {
        public static final Id<Close> ID=new Id<>(Raid.id("map_focus_close"));
        public Id<Close> getId(){return ID;}
    }
    public static void broadcastFocus(net.minecraft.server.world.ServerWorld world,UUID subject,boolean active){
        var msg=new Focus(PROTOCOL,subject,active);
        for(var p:world.getPlayers())if(!p.getUuid().equals(subject))send(p,msg);
    }
    public record Mark(int x,int z) {}
    public record Open(int version) implements CustomPayload {
        public static final Id<Open> ID = new Id<>(Raid.id("map_open"));
        public Id<Open> getId() { return ID; }
    }
    public record Cast(int version,List<Mark> marks) implements CustomPayload {
        public static final Id<Cast> ID = new Id<>(Raid.id("cast_map"));
        public Id<Cast> getId() { return ID; }
    }
    public record Sync(int version,double x,double z,float yaw,int count,int range,int max,List<Long> chunks) implements CustomPayload {
        public static final Id<Sync> ID = new Id<>(Raid.id("map_sync"));
        public Id<Sync> getId() { return ID; }
    }
    public static String release() {
        return net.fabricmc.loader.api.FabricLoader.getInstance().getModContainer(Raid.MOD_ID).orElseThrow().getMetadata().getVersion().getFriendlyString();
    }
    public record Hello(int version,String release) implements CustomPayload {
        public static final Id<Hello> ID = new Id<>(Raid.id("hello"));
        public Id<Hello> getId() { return ID; }
    }
    public record Config(int version,String release,String json) implements CustomPayload {
        public static final Id<Config> ID = new Id<>(Raid.id("config_sync"));
        public Id<Config> getId() { return ID; }
    }
    public record Route(int version,List<Vec3d> samples,List<Vec3d> marks,List<Integer> drops,int delay,double speed,long seed) implements CustomPayload {
        public static final Id<Route> ID = new Id<>(Raid.id("sleigh_route"));
        public Id<Route> getId() { return ID; }
        public int ticks() { return samples.size() - 1; }
    }
    public record Shatter(int version,Vec3d pos,long seed) implements CustomPayload {
        public static final Id<Shatter> ID = new Id<>(Raid.id("throw_shatter"));
        public Id<Shatter> getId() { return ID; }
    }
    public record GiftBurst(int version,Vec3d pos,long seed) implements CustomPayload {
        public static final Id<GiftBurst> ID = new Id<>(Raid.id("gift_burst"));
        public Id<GiftBurst> getId() { return ID; }
    }
    @FunctionalInterface private interface Writer<T> { void write(RegistryByteBuf b,T v); }
    private static <T extends CustomPayload> PacketCodec<RegistryByteBuf,T> codec(Writer<T> write,Function<RegistryByteBuf,T> read) {
        return new PacketCodec<>() {
            public T decode(RegistryByteBuf b) { return read.apply(b); }
            public void encode(RegistryByteBuf b,T v) { write.write(b,v); }
        };
    }
    private static <T> List<T> list(RegistryByteBuf b,int max,Function<RegistryByteBuf,T> read) {
        int n = b.readVarInt();
        if (n < 0 || n > max) throw new IllegalArgumentException("christmas_raid: invalid list length");
        List<T> result = new ArrayList<>(n);
        for (int i=0;i<n;i++) result.add(read.apply(b));
        return List.copyOf(result);
    }
    private static <T> void list(RegistryByteBuf b,List<T> values,Writer<T> write) {
        b.writeVarInt(values.size()); for (T v : values) write.write(b,v);
    }
    private static Vec3d vec(RegistryByteBuf b) { return new Vec3d(b.readDouble(),b.readDouble(),b.readDouble()); }
    private static void vec(RegistryByteBuf b,Vec3d v) { b.writeDouble(v.x); b.writeDouble(v.y); b.writeDouble(v.z); }
    public static void register() {
        PayloadTypeRegistry.playS2C().register(Focus.ID,codec((b,v)->{
            b.writeVarInt(v.version);b.writeUuid(v.player);b.writeBoolean(v.active);
        },b->new Focus(b.readVarInt(),b.readUuid(),b.readBoolean())));
        PayloadTypeRegistry.playC2S().register(Close.ID,codec((b,v)->b.writeVarInt(v.version),b->new Close(b.readVarInt())));
        ServerPlayNetworking.registerGlobalReceiver(Close.ID,(v,c)->{if(compatible(c.player(),v.version))Strikes.closeFocus(c.player());});
        ServerPlayConnectionEvents.DISCONNECT.register((h,s)->Strikes.closeFocus(h.player));
        PayloadTypeRegistry.playC2S().register(Open.ID,codec((b,v)->b.writeVarInt(v.version),b->new Open(b.readVarInt())));
        PayloadTypeRegistry.playC2S().register(Cast.ID,codec((b,v)->{
            b.writeVarInt(v.version); list(b,v.marks,(o,m)->{o.writeInt(m.x); o.writeInt(m.z);});
        },b->new Cast(b.readVarInt(),list(b,RaidConfig.MAX_MARKS,o->new Mark(o.readInt(),o.readInt())))));
        PayloadTypeRegistry.playS2C().register(Sync.ID,codec((b,v)->{
            b.writeVarInt(v.version); b.writeDouble(v.x); b.writeDouble(v.z); b.writeFloat(v.yaw); b.writeVarInt(v.count); b.writeVarInt(v.range); b.writeVarInt(v.max); list(b,v.chunks,(o,c)->o.writeLong(c));
        },b->new Sync(b.readVarInt(),b.readDouble(),b.readDouble(),b.readFloat(),b.readVarInt(),b.readVarInt(),b.readVarInt(),list(b,400,RegistryByteBuf::readLong))));
        PayloadTypeRegistry.playC2S().register(Hello.ID,codec((b,v)->{b.writeVarInt(v.version); b.writeString(v.release,64);},b->new Hello(b.readVarInt(),b.readString(64))));
        PayloadTypeRegistry.playS2C().register(Config.ID,codec((b,v)->{b.writeVarInt(v.version);b.writeString(v.release,64);b.writeString(v.json,8192);},b->new Config(b.readVarInt(),b.readString(64),b.readString(8192))));
        PayloadTypeRegistry.playS2C().register(Route.ID,codec((b,v)->{
            b.writeVarInt(v.version); list(b,v.samples,RaidNet::vec); list(b,v.marks,RaidNet::vec); list(b,v.drops,(o,t)->o.writeVarInt(t)); b.writeVarInt(v.delay); b.writeDouble(v.speed); b.writeLong(v.seed);
        },b->new Route(b.readVarInt(),list(b,241,RaidNet::vec),list(b,RaidConfig.MAX_MARKS,RaidNet::vec),list(b,RaidConfig.MAX_MARKS,RegistryByteBuf::readVarInt),b.readVarInt(),b.readDouble(),b.readLong())));
        PayloadTypeRegistry.playS2C().register(Shatter.ID,codec((b,v)->{b.writeVarInt(v.version);vec(b,v.pos);b.writeLong(v.seed);},b->new Shatter(b.readVarInt(),vec(b),b.readLong())));
        PayloadTypeRegistry.playS2C().register(GiftBurst.ID,codec((b,v)->{b.writeVarInt(v.version);vec(b,v.pos);b.writeLong(v.seed);},b->new GiftBurst(b.readVarInt(),vec(b),b.readLong())));
        ServerPlayNetworking.registerGlobalReceiver(Hello.ID,(v,c)->{
            if (compatible(c.player(),v.version) && !release().equals(v.release)) c.player().networkHandler.disconnect(Text.translatable("christmas_raid.network.version"));
        });
        ServerPlayNetworking.registerGlobalReceiver(Open.ID,(v,c)->{if (compatible(c.player(),v.version)) Strikes.open(c.player());});
        ServerPlayNetworking.registerGlobalReceiver(Cast.ID,(v,c)->{if (compatible(c.player(),v.version)) Strikes.cast(c.player(),v.marks);});
        ServerPlayConnectionEvents.JOIN.register((handler,sender,server)->{
            if (!ServerPlayNetworking.canSend(handler.player,Config.ID)) handler.disconnect(Text.translatable("christmas_raid.network.version"));
            else {config(handler.player);Strikes.syncFocus(handler.player);}
        });
    }
    private static boolean compatible(ServerPlayerEntity player,int v) {
        if (v == PROTOCOL) return true;
        player.networkHandler.disconnect(Text.translatable("christmas_raid.network.version")); return false;
    }
    public static void config(ServerPlayerEntity p) { send(p,new Config(PROTOCOL,release(),RaidConfig.encode(RaidConfig.server))); }
    public static void send(ServerPlayerEntity p,CustomPayload v) { if (ServerPlayNetworking.canSend(p,v.getId())) ServerPlayNetworking.send(p,v); }
}
