package com.christmasraid.mixin;

import com.christmasraid.client.Show;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(InGameHud.class)
abstract class CutsceneHudMixin {
    @Inject(method={"renderMainHud","renderCrosshair","renderMiscOverlays","renderStatusEffectOverlay"},at=@At("HEAD"),cancellable=true)
    private void raid$hidePlayerOverlays(DrawContext context,RenderTickCounter counter,CallbackInfo ci){
        if(Show.takingOver())ci.cancel();
    }
}
