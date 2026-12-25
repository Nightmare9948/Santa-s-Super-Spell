package com.christmasraid.game;

import com.christmasraid.Raid;
import com.christmasraid.config.RaidConfig;
import com.christmasraid.network.RaidNet;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.*;
import net.minecraft.text.Text;
import net.minecraft.util.math.*;
import net.minecraft.world.Heightmap;
import java.util.*;

public final class Strikes {
    private static final double RELEASE_BELOW=.8, UNDERBELLY_SPACING=.22;
    private static final Map<ServerWorld,List<Strike>> ACTIVE = new WeakHashMap<>();
    private static final Map<ServerPlayerEntity,Gate> GATES = new WeakHashMap<>();
    static final ChunkTicketType<Long> TICKET = ChunkTicketType.create("christmas_raid",Comparator.<Long>naturalOrder(),400);
    private static final class Gate {
        boolean mapFocus, freeAtOpen;
        long mapFocusSince;
        ServerWorld focusWorld;
        int lastOpen=-100,lastCast=-100,lastAccepted=-100,mapAllowance;
        Set<Long> mapChunks=Set.of();
        net.minecraft.registry.RegistryKey<net.minecraft.world.World> mapWorld;
    }
    private static Gate gate(ServerPlayerEntity p) { return GATES.computeIfAbsent(p,k->new Gate()); }
    public static void message(PlayerEntity p,String reason) { p.sendMessage(Text.translatable("christmas_raid.notice."+reason),true); }
    public static boolean holds(PlayerEntity p) { return p.getMainHandStack().isOf(Raid.SPELL) || p.getOffHandStack().isOf(Raid.SPELL); }
    private static boolean eligible(ServerPlayerEntity p) {
        if (!p.isAlive() || p.isSpectator() || !holds(p)) { message(p,"hold"); return false; }
        if (p.getItemCooldownManager().isCoolingDown(Raid.SPELL)) { message(p,"cooldown"); return false; }
        return true;
    }
    static boolean creativeFree(PlayerEntity p) { return RaidConfig.server.creative_no_consume && p.isCreative(); }
    public static int bottles(PlayerEntity p) {
        int count=0; for (int i=0;i<p.getInventory().size();i++) {
            ItemStack s=p.getInventory().getStack(i); if (s.isOf(Raid.SPELL)) count+=s.getCount();
        }
        return count;
    }
    private static void consume(ServerPlayerEntity p,int count) {
        for (int i=0;i<p.getInventory().size() && count>0;i++) {
            ItemStack s=p.getInventory().getStack(i);
            if (s.isOf(Raid.SPELL)) { int n=Math.min(count,s.getCount()); s.decrement(n); count-=n; }
        }
        p.getInventory().markDirty();
    }
    static boolean loaded(ServerWorld world,int x,int z) { return world.getChunkManager().isChunkLoaded(x>>4,z>>4); }
    static int height(ServerWorld world,int x,int z) { return world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,x,z); }
    private static int markHeight(ServerWorld world,int x,int z) {
        BlockPos.Mutable pos = new BlockPos.Mutable(x,world.getTopY(Heightmap.Type.MOTION_BLOCKING,x,z)-1,z);
        while (pos.getY() >= world.getBottomY()) {
            var state = world.getBlockState(pos);
            if (!state.isAir() && !state.getCollisionShape(world,pos).isEmpty()) return pos.getY()+1;
            pos.move(0,-1,0);
        }
        return world.getBottomY()+1;
    }
    public static void open(ServerPlayerEntity p) {
        int now=p.getServer().getTicks(); Gate g=gate(p);
        if (now-g.lastOpen<5) return;
        g.lastOpen=now;
        if (!eligible(p)){closeFocus(p);return;}
        var r=RaidConfig.server; ServerWorld w=p.getServerWorld();
        int rad=r.map_range_blocks, x=p.getBlockX(),z=p.getBlockZ(); List<Long> chunks=new ArrayList<>();
        for(int cx=(x-rad)>>4;cx<=(x+rad)>>4;cx++) for(int cz=(z-rad)>>4;cz<=(z+rad)>>4;cz++)
            if(w.getChunkManager().isChunkLoaded(cx,cz)) chunks.add(ChunkPos.toLong(cx,cz));
        g.mapWorld=w.getRegistryKey(); g.mapChunks=Set.copyOf(chunks);
        int count=bottles(p);
        g.freeAtOpen=creativeFree(p);
        g.mapAllowance=g.freeAtOpen?r.max_marks:Math.min(count,r.max_marks);
        RaidNet.send(p,new RaidNet.Sync(RaidNet.PROTOCOL,p.getX(),p.getZ(),p.getYaw(),count,rad,r.max_marks,chunks));
        g.mapFocus=true;g.mapFocusSince=now;g.focusWorld=w;
        RaidNet.broadcastFocus(w,p.getUuid(),true);
    }
    public static void closeFocus(ServerPlayerEntity p){
        Gate g=GATES.get(p);
        if(g==null||!g.mapFocus)return;
        g.mapFocus=false;
        RaidNet.broadcastFocus(g.focusWorld,p.getUuid(),false);
        g.focusWorld=null;
    }
    public static void syncFocus(ServerPlayerEntity viewer){
        for(var p:viewer.getServerWorld().getPlayers()){
            Gate g=GATES.get(p);
            if(p!=viewer&&g!=null&&g.mapFocus&&g.focusWorld==viewer.getServerWorld())
                RaidNet.send(viewer,new RaidNet.Focus(RaidNet.PROTOCOL,p.getUuid(),true));
        }
    }
    public static void cast(ServerPlayerEntity p,List<RaidNet.Mark> marks) {
        int now=p.getServer().getTicks(); Gate g=gate(p);
        if (now-g.lastCast<4 || g.lastAccepted==now) return;
        g.lastCast=now;
        if (!eligible(p)) return;
        var r=RaidConfig.server; ServerWorld w=p.getServerWorld();
        boolean free=creativeFree(p);
        if (free!=g.freeAtOpen || marks.isEmpty() || marks.size()>Math.min(g.mapAllowance,r.max_marks)) { message(p,"used_up"); return; }
        if (!w.getRegistryKey().equals(g.mapWorld)) { message(p,"location"); return; }
        List<Vec3d> targets=new ArrayList<>(); Set<Long> distinct=new HashSet<>();
        for (var m:marks) {
            double dx=m.x()+.5-p.getX(), dz=m.z()+.5-p.getZ();
            if(dx*dx+dz*dz>r.map_range_blocks*r.map_range_blocks || !g.mapChunks.contains(ChunkPos.toLong(m.x()>>4,m.z()>>4)) || !loaded(w,m.x(),m.z()) || !w.getWorldBorder().contains(new BlockPos(m.x(),p.getBlockY(),m.z())) || !distinct.add(ChunkPos.toLong(m.x(),m.z()))) { message(p,"location"); return; }
            targets.add(new Vec3d(m.x()+.5,markHeight(w,m.x(),m.z()),m.z()+.5));
        }
        int count=free?targets.size():Math.min(bottles(p),targets.size());
        if (count==0) { message(p,"used_up"); return; }
        var route=Flight.plan(w,p.getPos(),targets.subList(0,count),r,0);
        closeFocus(p);
        g.lastAccepted=now;
        if(!free) consume(p,count);
        cooldown(p,r,count);
        start(w,p.getUuid(),route,r);
    }
    public static RaidConfig.Server beginThrow(ServerPlayerEntity p) {
        int now=p.getServer().getTicks(); Gate g=gate(p);
        if (g.lastAccepted==now || !eligible(p)) return null;
        var r=RaidConfig.server; g.lastAccepted=now;
        cooldown(p,r,1); return r;
    }
    private static void cooldown(ServerPlayerEntity p,RaidConfig.Server r,int count) {
        int ticks=RaidConfig.cooldownTicks(r,count);
        if(ticks>0) p.getItemCooldownManager().set(Raid.SPELL,ticks);
    }
    public static void shatter(ServerWorld w,Vec3d hit,UUID owner,Vec3d origin,RaidConfig.Server r) {
        long seed=w.random.nextLong();
        if(owner==null || origin==null || r==null) return;
        for (var p:w.getPlayers()) if (p.squaredDistanceTo(hit)<64*64) RaidNet.send(p,new RaidNet.Shatter(RaidNet.PROTOCOL,hit,seed));
        if(!loaded(w,MathHelper.floor(hit.x),MathHelper.floor(hit.z))) return;
        var route=Flight.plan(w,origin,List.of(hit),r,Flight.THROW_DELAY);
        start(w,owner,route,r);
    }
    private static void start(ServerWorld w,UUID player,RaidNet.Route route,RaidConfig.Server r) {
        Strike strike=new Strike(player,route,r,w.getTime()+route.delay());
        ACTIVE.computeIfAbsent(w,k->new ArrayList<>()).add(strike);
        double dist=r.cutscene_radius_blocks*(double)r.cutscene_radius_blocks;
        for(var p:w.getPlayers()) {
            if(p.getUuid().equals(player) || route.samples().stream().anyMatch(q->q.squaredDistanceTo(p.getPos())<=dist)) RaidNet.send(p,route);
        }
        int radius=(int)Math.ceil(r.gift_spawn_radius+Math.max(r.gift_block_radius,Blast.SNOW_RADIUS))+2;
        for (Vec3d mark : route.marks()) {
            int x=MathHelper.floor(mark.x),z=MathHelper.floor(mark.z);
            for(int cx=(x-radius)>>4;cx<=(x+radius)>>4;cx++) for(int cz=(z-radius)>>4;cz<=(z+radius)>>4;cz++) {
                if(w.getChunkManager().isChunkLoaded(cx,cz)) strike.keepChunk(w,new ChunkPos(cx,cz));
            }
        }
        // Prime the loaded chunks under the release fan before the first gift can arrive.
        for (int tick : route.drops()) {
            Vec3d cart=route.samples().get(tick);
            for(int cx=MathHelper.floor(cart.x-1)>>4;cx<=MathHelper.floor(cart.x+1)>>4;cx++)
                for(int cz=MathHelper.floor(cart.z-1)>>4;cz<=MathHelper.floor(cart.z+1)>>4;cz++)
                    if(w.getChunkManager().isChunkLoaded(cx,cz)) strike.keepChunk(w,new ChunkPos(cx,cz));
        }
    }
    public static void tick(ServerWorld world) {
        for(var p:world.getPlayers()){
            Gate g=GATES.get(p);
            if(g!=null&&g.mapFocus&&(!p.isAlive()||g.focusWorld!=world||!world.getRegistryKey().equals(g.mapWorld)
                    ||world.getServer().getTicks()-g.mapFocusSince>=1200))closeFocus(p);
        }
        List<Strike> strikes=ACTIVE.get(world);
        if(strikes==null) return;
        strikes.removeIf(s->s.tick(world));
        if(strikes.isEmpty()) ACTIVE.remove(world);
    }
    static final class Strike {
        final UUID owner; final RaidNet.Route route; final RaidConfig.Server rules; final long start;
        final Set<ChunkPos> tickets=new HashSet<>();
        final Set<Long> processed=new HashSet<>(); final Map<UUID,Double> damage=new HashMap<>();
        final List<GiftBomb> bombs=new ArrayList<>(); final List<Blast.Work> pending=new ArrayList<>();
        final List<Blast.Snowfall> snow=new ArrayList<>();
        final Random random; int next,broken;
        Strike(UUID owner,RaidNet.Route route,RaidConfig.Server rules,long start) {
            this.owner=owner; this.route=route; this.rules=rules; this.start=start; random=new Random(route.seed());
        }
        long seed(){return route.seed();}
        boolean tick(ServerWorld w) {
            pending.removeIf(job->job.tick(w));
            long t=w.getTime()-start;
            while(next<route.drops().size() && t>=route.drops().get(next)) {
                int index=next++;
                drop(w,route.marks().get(index),RaidConfig.giftsAtMark(rules,route.marks().size(),index),(int)Math.clamp(t,0,route.ticks()));
            }
            bombs.removeIf(Entity::isRemoved);
            // Close or simultaneous impacts settle before snowfall; never place during block breaking.
            if(pending.isEmpty()) snow.removeIf(patch->{
                if(w.getTime()<patch.due())return false;
                patch.place(w);
                return true;
            });
            if(next<route.drops().size() || !bombs.isEmpty() || !pending.isEmpty() || !snow.isEmpty()) {
                for(ChunkPos p:tickets) w.getChunkManager().addTicket(TICKET,p,2,seed());
                return false;
            }
            for(ChunkPos p:tickets) w.getChunkManager().removeTicket(TICKET,p,2,seed());
            return true;
        }
        private void keepChunk(ServerWorld w,ChunkPos chunk) {
            if(tickets.add(chunk)) w.getChunkManager().addTicket(TICKET,chunk,2,seed());
        }
        private static boolean canTickAt(ServerWorld w,BlockPos pos) {
            return loaded(w,pos.getX(),pos.getZ()) && w.shouldTickEntity(pos);
        }
        private boolean keepGlideLoaded(ServerWorld w,Vec3d release,Vec3d target) {
            BlockPos pos=BlockPos.ofFloored(release);
            if(!w.getWorldBorder().contains(pos) || !canTickAt(w,pos)) return false;
            Set<ChunkPos> corridor=new HashSet<>();
            int steps=Math.max(1,(int)Math.ceil(target.subtract(release).horizontalLength()/8));
            Vec3d from=release;
            for(int i=1;i<=steps;i++) {
                Vec3d to=release.lerp(target,(double)i/steps);
                // Cover the whole short segment, including diagonal chunk-corner crossings.
                for(int cx=MathHelper.floor(Math.min(from.x,to.x))>>4;cx<=MathHelper.floor(Math.max(from.x,to.x))>>4;cx++)
                    for(int cz=MathHelper.floor(Math.min(from.z,to.z))>>4;cz<=MathHelper.floor(Math.max(from.z,to.z))>>4;cz++) {
                        ChunkPos chunk=new ChunkPos(cx,cz);
                        if(corridor.add(chunk) && !canTickAt(w,new BlockPos(cx<<4,pos.getY(),cz<<4))) return false;
                    }
                from=to;
            }
            for(ChunkPos chunk:corridor) keepChunk(w,chunk);
            return true;
        }
        void drop(ServerWorld w,Vec3d mark,int count,int tick) {
            Vec3d cart=route.samples().get(tick);
            Vec3d delta=route.samples().get(Math.min(tick+1,route.ticks())).subtract(route.samples().get(Math.max(tick-1,0)));
            double length=delta.horizontalLength();
            if(length<1e-6) {
                delta=route.samples().getLast().subtract(route.samples().getFirst());
                length=delta.horizontalLength();
            }
            Vec3d across=length>=1e-6 ? new Vec3d(delta.z/length,0,-delta.x/length) : new Vec3d(-1,0,0);
            for(int i=0;i<count;i++) {
                double x=mark.x,z=mark.z;
                for(int retry=0;retry<8;retry++) {
                    double a=random.nextDouble()*Math.TAU,rad=Math.sqrt(random.nextDouble())*rules.gift_spawn_radius;
                    double xx=mark.x+Math.cos(a)*rad,zz=mark.z+Math.sin(a)*rad;
                    if(loaded(w,MathHelper.floor(xx),MathHelper.floor(zz)) && w.getWorldBorder().contains(BlockPos.ofFloored(xx,mark.y,zz))) { x=xx;z=zz;break; }
                }
                Vec3d target=new Vec3d(x,mark.y,z);
                float turn=random.nextFloat(); // Reuse the yaw draw so the seeded scatter is unchanged.
                double spacing=Math.min(UNDERBELLY_SPACING,1.84/Math.max(1,count-1));
                double offset=(i-(count-1)*.5)*spacing+(turn-.5)*.16;
                Vec3d release=cart.add(across.multiply(offset)).add(0,-RELEASE_BELOW,0);
                boolean glide=keepGlideLoaded(w,release,target);
                if(!glide) {
                    release=new Vec3d(x,cart.y,z);
                    if(!canTickAt(w,BlockPos.ofFloored(release))) release=new Vec3d(mark.x,cart.y,mark.z);
                    if(!canTickAt(w,BlockPos.ofFloored(release))) continue;
                }
                GiftBomb bomb=new GiftBomb(Raid.GIFT,w); bomb.strike=this;
                bomb.setPosition(release);
                bomb.setYaw(turn*360);
                if(glide) bomb.beginGlide(target);
                if(w.spawnEntity(bomb)) bombs.add(bomb);
            }
            w.playSound(null,BlockPos.ofFloored(cart),Raid.sound("gift_drop").value(),net.minecraft.sound.SoundCategory.NEUTRAL,.35f,1);
        }
    }
}
