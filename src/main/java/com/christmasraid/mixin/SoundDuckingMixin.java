package com.christmasraid.mixin;

import com.christmasraid.client.Show;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.client.sound.SoundSystem;
import net.minecraft.sound.SoundCategory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SoundSystem.class)
abstract class SoundDuckingMixin {
    @Inject(method="getAdjustedVolume(Lnet/minecraft/client/sound/SoundInstance;)F",at=@At("RETURN"),cancellable=true)
    private void raid$duck(SoundInstance sound,CallbackInfoReturnable<Float> cir) {
        var id=sound.getId();
        if(sound.getCategory()==SoundCategory.AMBIENT || id.getPath().endsWith(".explode") || id.getPath().equals("gift_explode"))
            cir.setReturnValue(cir.getReturnValue()*Show.duck());
    }
}
