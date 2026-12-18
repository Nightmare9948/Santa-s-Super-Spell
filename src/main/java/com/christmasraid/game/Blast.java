package com.christmasraid.game;

import com.christmasraid.Raid;
import com.christmasraid.network.RaidNet;
import net.minecraft.block.*;
import net.minecraft.entity.*;
import net.minecraft.entity.damage.*;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.*;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.*;
import net.minecraft.world.GameRules;
import net.minecraft.world.Heightmap;
import net.minecraft.world.explosion.Explosion;
import java.util.*;

final class Blast {
    static final int SNOW_RADIUS = 3;
    private static final int SNOW_DELAY = 32;
    private static final RegistryKey<DamageType> TYPE = RegistryKey.of(RegistryKeys.DAMAGE_TYPE,Raid.id("christmas_strike"));
    static void explode(ServerWorld w,GiftBomb bomb,Strikes.Strike cast) {
        var c=cast.rules; Vec3d p=bomb.getPos().add(0,.15,0);
        var attacker=w.getServer().getPlayerManager().getPlayer(cast.owner);
        var type=w.getRegistryManager().get(RegistryKeys.DAMAGE_TYPE).entryOf(TYPE);
        DamageSource source=new DamageSource(type,bomb,attacker);
        DamageSource selfSource=new DamageSource(type,p);
        Explosion push=new Explosion(w,bomb,p.x,p.y,p.z,(float)c.gift_explosion_power,false,Explosion.DestructionType.KEEP);
        double radius=c.gift_damage_radius;
        for(Entity e:w.getOtherEntities(bomb,new Box(p,p).expand(Math.max(radius,c.gift_explosion_power*2)),e->!e.isSpectator() && !(e instanceof GiftBomb))) {
            boolean self=e.getUuid().equals(cast.owner);
            if(e instanceof PlayerEntity player && !self && (!w.getServer().isPvpEnabled() || (attacker!=null && !attacker.shouldDamagePlayer(player)))) continue;
            if (self && c.self_damage_scale==0) continue;
            double distance=e.getPos().distanceTo(p), exposure=Explosion.getExposure(p,e);
            if (distance<radius && exposure>0) {
                double damage=c.gift_damage_max*Math.pow(1-distance/radius,c.gift_falloff_exponent)*exposure*(self?c.self_damage_scale:1);
                double done=cast.damage.getOrDefault(e.getUuid(),0.0); damage=Math.min(damage,c.cast_damage_cap-done);
                if(damage>0 && e.damage(self ? selfSource : source,(float)damage)) cast.damage.put(e.getUuid(),done+damage);
            }
            double pushRadius=c.gift_explosion_power*2;
            if(pushRadius>0 && distance<pushRadius && !e.isImmuneToExplosion(push)) {
                double strength=(1-distance/pushRadius)*exposure;
                if(e instanceof LivingEntity l) strength*=1-l.getAttributeValue(net.minecraft.entity.attribute.EntityAttributes.GENERIC_EXPLOSION_KNOCKBACK_RESISTANCE);
                e.addVelocity(new Vec3d(e.getX(),e.getEyeY(),e.getZ()).subtract(p).normalize().multiply(strength));
                e.velocityModified=true;
            }
        }
        if(w.getGameRules().getBoolean(GameRules.DO_MOB_GRIEFING) && c.gift_block_radius>0 && c.gift_explosion_power>0 && cast.broken<c.cast_block_limit_total && c.gift_block_limit_per_bomb>0) cast.pending.add(new Work(p,cast));
        w.playSound(null,BlockPos.ofFloored(p),Raid.sound("gift_explode").value(),SoundCategory.NEUTRAL,1.1f,.86f+w.random.nextFloat()*.15f);
        long seed=w.random.nextLong();
        var burst=new RaidNet.GiftBurst(RaidNet.PROTOCOL,p,seed);
        for(var watcher:w.getPlayers()) if(watcher.squaredDistanceTo(p)<=80*80) RaidNet.send(watcher,burst);
        // Keep blanket placement server-side, and never modify terrain with mob griefing off.
        if(w.getGameRules().getBoolean(GameRules.DO_MOB_GRIEFING)&&!w.getDimension().ultrawarm())
            cast.snow.add(new Snowfall(BlockPos.ofFloored(p),w.getTime()+SNOW_DELAY,seed));
    }
    record Snowfall(BlockPos center,long due,long seed) {
        void place(ServerWorld world){
            if(!world.getGameRules().getBoolean(GameRules.DO_MOB_GRIEFING))return;
            Random rng=new Random(seed);
            BlockState snow=Blocks.SNOW.getDefaultState();
            for(int dz=-SNOW_RADIUS;dz<=SNOW_RADIUS;dz++) for(int dx=-SNOW_RADIUS;dx<=SNOW_RADIUS;dx++){
                int distance=dx*dx+dz*dz;
                if(distance>SNOW_RADIUS*SNOW_RADIUS||rng.nextDouble()>.56-distance*.038)continue;
                int x=center.getX()+dx,z=center.getZ()+dz;
                if(!Strikes.loaded(world,x,z))continue;
                int surface=world.getTopY(Heightmap.Type.MOTION_BLOCKING,x,z);
                // Start near the impact to allow indoor floors; don't snow onto distant roofs or pits.
                int top=Math.min(surface,center.getY()+2);
                for(int y=top;y>=center.getY()-4;y--){
                    BlockPos pos=new BlockPos(x,y,z);
                    if(world.isOutOfHeightLimit(pos)||!world.getWorldBorder().contains(pos))continue;
                    BlockState state=world.getBlockState(pos);
                    if(state.isOf(Blocks.SNOW))break;
                    if(state.isAir()&&snow.canPlaceAt(world,pos)){
                        world.setBlockState(pos,snow,Block.NOTIFY_ALL);
                        break;
                    }
                    if(!state.getFluidState().isEmpty()||state.isSolidBlock(world,pos))break;
                }
            }
        }
    }
    static final class Work {
        final StrikeCenter center; final Strikes.Strike cast; final List<BlockPos> offsets;
        int cursor,broken;
        Work(Vec3d p,Strikes.Strike cast) {
            this.cast=cast; this.center=new StrikeCenter(p,BlockPos.ofFloored(p));
            int radius=(int)Math.ceil(cast.rules.gift_block_radius); offsets=new ArrayList<>();
            for(int x=-radius;x<=radius;x++) for(int y=-radius;y<=radius;y++) for(int z=-radius;z<=radius;z++) {
                BlockPos q=center.block.add(x,y,z);
                if(q.toCenterPos().squaredDistanceTo(p)<=cast.rules.gift_block_radius*cast.rules.gift_block_radius) offsets.add(q);
            }
            offsets.sort(Comparator.comparingDouble(q->q.toCenterPos().squaredDistanceTo(p)));
        }
        boolean tick(ServerWorld w) {
            if(!w.getGameRules().getBoolean(GameRules.DO_MOB_GRIEFING)) return true;
            var c=cast.rules;
            for(int budget=32;budget>0 && cursor<offsets.size() && broken<c.gift_block_limit_per_bomb && cast.broken<c.cast_block_limit_total;budget--) {
                BlockPos q=offsets.get(cursor++);
                if(!Strikes.loaded(w,q.getX(),q.getZ()) || !w.getWorldBorder().contains(q) || w.isOutOfHeightLimit(q)) continue;
                BlockState state=w.getBlockState(q);
                double resistance=state.getBlock().getBlastResistance();
                double strength=c.gift_explosion_power*1.3-.75*q.toCenterPos().distanceTo(center.pos)-.3*resistance;
                if(state.isAir() || !state.getFluidState().isEmpty() || state.getHardness(w,q)<0 || resistance>c.gift_block_resistance_max || strength<=0 || !cast.processed.add(q.asLong())) continue;
                if(w.breakBlock(q,c.drop_items)) {
                    broken++; cast.broken++;
                    if(c.fire && w.random.nextInt(3)==0 && w.getBlockState(q).isAir() && w.getBlockState(q.down()).isSolidBlock(w,q.down())) w.setBlockState(q,AbstractFireBlock.getState(w,q));
                }
            }
            return cursor==offsets.size() || broken>=c.gift_block_limit_per_bomb || cast.broken>=c.cast_block_limit_total;
        }
    }
    private record StrikeCenter(Vec3d pos,BlockPos block) {}
}
