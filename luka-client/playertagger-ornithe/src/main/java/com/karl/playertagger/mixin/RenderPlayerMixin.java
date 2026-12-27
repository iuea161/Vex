package com.karl.playertagger.mixin;

import com.karl.playertagger.PlayerTaggerMod;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.RenderPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RenderPlayer.class)
public abstract class RenderPlayerMixin {
    @Inject(method = "doRender(Lnet/minecraft/client/entity/AbstractClientPlayer;DDDFF)V", at = @At("HEAD"))
    private void playertagger$onRenderPlayerPre(AbstractClientPlayer entity, double x, double y, double z, float entityYaw, float partialTicks, CallbackInfo ci) {
        if (PlayerTaggerMod.nametagRenderer != null) {
            PlayerTaggerMod.nametagRenderer.onRenderPlayerPre(entity);
        }
    }

    @Inject(method = "doRender(Lnet/minecraft/client/entity/AbstractClientPlayer;DDDFF)V", at = @At("RETURN"))
    private void playertagger$onRenderPlayerPost(AbstractClientPlayer entity, double x, double y, double z, float entityYaw, float partialTicks, CallbackInfo ci) {
        if (PlayerTaggerMod.nametagRenderer != null) {
            PlayerTaggerMod.nametagRenderer.onRenderPlayerPost(entity, x, y, z);
        }
    }
}
