package com.christmasraid.config;

import com.google.gson.*;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.LoggerFactory;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.*;
import java.util.*;

public final class RaidConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    public static volatile Server server = new Server();
    public static volatile Client client = new Client();
    public enum Fidelity { FULL, SIMPLE, OFF }
    public enum Camera { FOLLOW, WORLD, SIDE }
    public static final class Client {
        public Fidelity client_fidelity = Fidelity.FULL;
        public double trail_guide_seconds = 3.0;
        public Camera camera_mode = Camera.FOLLOW;
        public boolean lock_input_during_cutscene = true, allow_skip = true;
        public boolean target_ring_enabled = true;
        public boolean item_motion_feedback = true;
        public boolean void_map_board=true;
        public boolean map_cloud_layer = true, map_cloud_drift = true;
        public double sound_mark_volume = .35, sound_throw_volume = .4, sound_melody_volume = .5;
        public boolean sound_melody_enabled = true;
    }
    public static final int MAX_MARKS = 12, MAX_GIFTS_PER_CAST = 40;
    public static final class Server {
        public int max_marks = 8, map_range_blocks = 96;
        public double cooldown_base_seconds = 10, cooldown_per_extra_mark_seconds = 2;
        public boolean cooldown_reset_on_dimension_change = false;
        public double flight_speed = .8;
        public int flight_altitude_above_surface = 30, flight_min_above_player = 20;
        public double max_show_seconds = 12, speed_multiplier = 1;
        public int cutscene_radius_blocks = 64, gifts_per_mark = 5;
        public double gift_spawn_radius = 10;
        public int gift_fuse_ticks = 20;
        public double gift_explosion_power = 2, gift_damage_max = 10, gift_damage_radius = 6,
                gift_falloff_exponent = 1.5, gift_block_radius = 3, gift_block_resistance_max = 1;
        public int gift_block_limit_per_bomb = 24, cast_block_limit_total = 600;
        public double cast_damage_cap = 40;
        public boolean drop_items = false, fire = false;
        public double self_damage_scale = 1;
        public boolean creative_no_consume = true;
    }
    public record Range(double min, double max, String unit) {}
    public static final Map<String,Range> NUMBERS = Map.ofEntries(
        n("trail_guide_seconds", 0.5, 12.0, "seconds"),
        n("sound_mark_volume",0,1,"ratio"),n("sound_throw_volume",0,1,"ratio"),n("sound_melody_volume",0,1,"ratio"),
        n("max_marks",1,MAX_MARKS,"count"),n("map_range_blocks",64,128,"blocks"),
        n("cooldown_base_seconds",0,120,"seconds"),n("cooldown_per_extra_mark_seconds",0,60,"seconds"),
        n("flight_speed",.1,8,"speed"),n("flight_altitude_above_surface",1,120,"blocks"),
        n("flight_min_above_player",1,120,"blocks"),n("max_show_seconds",2,12,"seconds"),
        n("speed_multiplier",.5,2,"ratio"),n("cutscene_radius_blocks",1,256,"blocks"),
        n("gifts_per_mark",1,40,"count"),n("gift_spawn_radius",0,24,"blocks"),n("gift_fuse_ticks",0,200,"ticks"),
        n("gift_explosion_power",0,8,"power"),n("gift_damage_max",0,100,"hp"),n("gift_damage_radius",.1,24,"blocks"),
        n("gift_falloff_exponent",.1,5,"ratio"),n("gift_block_radius",0,8,"blocks"),
        n("gift_block_resistance_max",0,30,"power"),n("gift_block_limit_per_bomb",0,128,"count"),
        n("cast_block_limit_total",0,600,"count"),n("cast_damage_cap",0,500,"hp"),n("self_damage_scale",0,4,"ratio"));
    private static Map.Entry<String,Range> n(String key,double min,double max,String unit) { return Map.entry(key,new Range(min,max,unit)); }
    public static int cooldownTicks(Server c,int totalMarks) {
        return (int)Math.round((c.cooldown_base_seconds+c.cooldown_per_extra_mark_seconds*Math.max(0,totalMarks-1))*20);
    }
    public static int giftsAtMark(Server c,int totalMarks,int index) {
        int budget=Math.min(totalMarks*c.gifts_per_mark,MAX_GIFTS_PER_CAST);
        return budget/totalMarks+(index<budget%totalMarks?1:0);
    }
    public static String encode(Object v) { return GSON.toJson(v); }
    public static <T> T decode(String raw, T defaults) {
        try {
            JsonObject json = JsonParser.parseString(raw).getAsJsonObject();
            for (Field f : defaults.getClass().getFields()) {
                if (!json.has(f.getName())) continue;
                try {
                    JsonPrimitive p = json.getAsJsonPrimitive(f.getName());
                    Class<?> t = f.getType();
                    if (t == boolean.class && p.isBoolean()) f.setBoolean(defaults,p.getAsBoolean());
                    else if (NUMBERS.containsKey(f.getName()) && p.isNumber()) setNumber(f,defaults,p.getAsDouble());
                    else if (t.isEnum() && p.isString()) {
                        Object value = Arrays.stream(t.getEnumConstants()).filter(x -> ((Enum<?>)x).name().equals(p.getAsString())).findFirst().orElseThrow();
                        f.set(defaults,value);
                    } else throw new IllegalArgumentException();
                } catch (RuntimeException | IllegalAccessException e) { warn(f.getName()); }
            }
        } catch (RuntimeException e) { warn("JSON"); }
        return defaults;
    }
    public static void setNumber(Field f,Object target,double d) throws IllegalAccessException {
        Range r = NUMBERS.get(f.getName());
        if (!Double.isFinite(d) || d < r.min || d > r.max) throw new IllegalArgumentException();
        if (f.getType() == int.class) {
            if (d != Math.rint(d)) throw new IllegalArgumentException();
            f.setInt(target,(int)d);
        } else f.setDouble(target,d);
    }
    private static void warn(String key) { LoggerFactory.getLogger("christmas_raid").warn("无效配置 {}，使用默认值",key); }
    private static Path path(String side) { return FabricLoader.getInstance().getConfigDir().resolve("christmas_raid-" + side + ".json"); }
    public static <T> T load(String side,T defaults) {
        try {
            Path p = path(side);
            if (!Files.exists(p)) { save(side,defaults); return defaults; }
            return decode(Files.readString(p),defaults);
        } catch (IOException e) { warn(side); return defaults; }
    }
    public static void save(String side,Object value) throws IOException {
        Path p = path(side);
        Files.createDirectories(p.getParent());
        Path temp = Files.createTempFile(p.getParent(),"christmas_raid-",".tmp");
        try {
            Files.writeString(temp,encode(value));
            try { Files.move(temp,p,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE); }
            catch (AtomicMoveNotSupportedException e) { Files.move(temp,p,StandardCopyOption.REPLACE_EXISTING); }
        } finally { Files.deleteIfExists(temp); }
    }
}
