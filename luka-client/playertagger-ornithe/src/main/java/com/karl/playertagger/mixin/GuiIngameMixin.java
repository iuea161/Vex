package com.karl.playertagger.mixin;

import com.karl.playertagger.PlayerTaggerMod;
import net.minecraft.client.gui.GuiIngame;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GuiIngame.class)
public abstract class GuiIngameMixin {
    @Inject(method = "renderGameOverlay", at = @At("TAIL"))
    private void playertagger$onRenderGameOverlay(float partialTicks, CallbackInfo ci) {
        if (PlayerTaggerMod.alertManager != null) {
            PlayerTaggerMod.alertManager.onRenderOverlay();
        }
    }
}
