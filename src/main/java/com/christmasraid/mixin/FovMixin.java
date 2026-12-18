package com.christmasraid.mixin;
import com.christmasraid.client.Show;
import net.minecraft.client.render.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(GameRenderer.class)
abstract class FovMixin {
    @Inject(method="getFov",at=@At("RETURN"),cancellable=true)
    private void raid$fov(Camera camera,float delta,boolean apply,CallbackInfoReturnable<Double> cir){if(apply)cir.setReturnValue(cir.getReturnValue()+5*Show.weight(delta));}
}
