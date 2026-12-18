package com.christmasraid.mixin;

import com.christmasraid.client.Show;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
abstract class CutsceneRenderMixin {
    @Inject(method="renderHand",at=@At("HEAD"),cancellable=true)
    private void raid$hideHand(Camera camera,float delta,Matrix4f projection,CallbackInfo ci){
        if(Show.takingOver())ci.cancel();
    }
    @Inject(method="shouldRenderBlockOutline",at=@At("HEAD"),cancellable=true)
    private void raid$hidePlayerTarget(CallbackInfoReturnable<Boolean> cir){
        if(Show.takingOver())cir.setReturnValue(false);
    }
    @Inject(method={"bobView","tiltViewWhenHurt"},at=@At("HEAD"),cancellable=true)
    private void raid$steadyCamera(MatrixStack matrices,float delta,CallbackInfo ci){
        if(Show.takingOver())ci.cancel();
    }
}
