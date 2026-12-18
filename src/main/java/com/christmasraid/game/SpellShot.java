package com.christmasraid.game;

import com.christmasraid.Raid;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.projectile.thrown.ThrownItemEntity;
import net.minecraft.item.Item;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.hit.HitResult;
import net.minecraft.world.World;

public final class SpellShot extends ThrownItemEntity {
    static final int LIFETIME = 200;
    com.christmasraid.config.RaidConfig.Server rules;
    net.minecraft.util.math.Vec3d origin;
    java.util.UUID caster;
    public SpellShot(EntityType<? extends SpellShot> type,World world) { super(type,world); }
    @Override protected Item getDefaultItem() { return Raid.SPELL; }
    @Override protected double getGravity() { return .05; }
    @Override protected void onCollision(HitResult hit) {
        super.onCollision(hit);
        if (getWorld() instanceof ServerWorld world && !isRemoved()) {
            Strikes.shatter(world,hit.getPos(),caster,origin,rules);
            discard();
        }
    }
    @Override public void tick() { super.tick(); if (!getWorld().isClient && age >= LIFETIME) discard(); }
}
