package com.christmasraid.mixin;

import com.christmasraid.Raid;
import com.christmasraid.client.RaidClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClientPlayerInteractionManager.class)
abstract class UseItemMixin {
    @Inject(method="interactItem",at=@At("HEAD"),cancellable=true)
    private void raid$coolingDown(PlayerEntity player,Hand hand,CallbackInfoReturnable<ActionResult> cir) {
        if(player.getStackInHand(hand).isOf(Raid.SPELL) && player.getItemCooldownManager().isCoolingDown(Raid.SPELL)) {
            RaidClient.notice(MinecraftClient.getInstance(),"cooldown");
            cir.setReturnValue(ActionResult.FAIL);
        }
    }
}
