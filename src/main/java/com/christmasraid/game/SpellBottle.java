package com.christmasraid.game;

import com.christmasraid.Raid;
import net.minecraft.item.*;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.*;
import net.minecraft.world.World;

public final class SpellBottle extends Item {
    public SpellBottle(Settings settings) { super(settings); }
    @Override public TypedActionResult<ItemStack> use(World world,PlayerEntity player,Hand hand) {
        ItemStack stack = player.getStackInHand(hand);
        if (player.getItemCooldownManager().isCoolingDown(this)) {
            Strikes.message(player,"cooldown");
            return TypedActionResult.fail(stack);
        }
        if (world instanceof ServerWorld sw && player instanceof ServerPlayerEntity sp) {
            var rules = Strikes.beginThrow(sp);
            if (rules == null) return TypedActionResult.fail(stack);
            SpellShot shot = new SpellShot(Raid.SHOT,sw);
            shot.rules = rules;
            shot.origin = sp.getPos();
            shot.caster = sp.getUuid();
            shot.setPosition(sp.getX(),sp.getEyeY()-.1,sp.getZ());
            shot.setOwner(sp);
            shot.setVelocity(sp,sp.getPitch(),sp.getYaw(),-20,.5f,1);
            if (!sw.spawnEntity(shot)) { sp.getItemCooldownManager().remove(this); return TypedActionResult.fail(stack); }
            if (!Strikes.creativeFree(player)) stack.decrement(1);
        }
        return TypedActionResult.success(stack,world.isClient());
    }
}
