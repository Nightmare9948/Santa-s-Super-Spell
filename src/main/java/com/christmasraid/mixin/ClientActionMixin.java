package com.christmasraid.mixin;

import com.christmasraid.client.Show;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(MinecraftClient.class)
abstract class ClientActionMixin {
    @Inject(method="handleInputEvents",at=@At("HEAD"))
    private void raid$holdPerspective(CallbackInfo ci){
        if(Show.takingOver()){
            KeyBinding key=((MinecraftClient)(Object)this).options.togglePerspectiveKey;
            while(key.wasPressed()){}
        }
    }
    @Inject(method="doItemUse",at=@At("HEAD"),cancellable=true)
    private void raid$use(CallbackInfo ci){if(Show.locked())ci.cancel();}
    @Inject(method="doAttack",at=@At("HEAD"),cancellable=true)
    private void raid$attack(CallbackInfoReturnable<Boolean> cir){if(Show.locked())cir.setReturnValue(false);}
    @ModifyVariable(method="handleBlockBreaking",at=@At("HEAD"),argsOnly=true)
    private boolean raid$mine(boolean enabled){return enabled&&!Show.locked();}
}
