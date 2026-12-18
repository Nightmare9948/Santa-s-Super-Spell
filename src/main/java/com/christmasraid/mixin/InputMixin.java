package com.christmasraid.mixin;
import com.christmasraid.client.Show;
import net.minecraft.client.input.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardInput.class)
abstract class InputMixin extends Input {
    @Inject(method="tick",at=@At("TAIL"))
    private void raid$freeze(boolean slow,float factor,CallbackInfo ci){
        if(!Show.locked())return;
        movementForward=movementSideways=0;
        pressingForward=pressingBack=pressingLeft=pressingRight=jumping=sneaking=false;
    }
}
