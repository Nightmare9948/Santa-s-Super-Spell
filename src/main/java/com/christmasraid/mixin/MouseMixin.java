package com.christmasraid.mixin;

import com.christmasraid.client.Show;
import net.minecraft.client.Mouse;
import net.minecraft.client.network.ClientPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(Mouse.class)
abstract class MouseMixin {
    @Redirect(method="updateMouse",at=@At(value="INVOKE",target="Lnet/minecraft/client/network/ClientPlayerEntity;changeLookDirection(DD)V"))
    private void raid$orbit(ClientPlayerEntity player,double dx,double dy){
        if(!Show.orbit(dx,dy))player.changeLookDirection(dx,dy);
    }
}
