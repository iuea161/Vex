package com.karl.playertagger.mixin;

import com.karl.playertagger.PlayerTaggerMod;
import net.minecraft.client.renderer.entity.RendererLivingEntity;
import net.minecraft.entity.EntityLivingBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = RendererLivingEntity.class, priority = 900)
public abstract class RendererLivingEntityMixin {
    @Inject(method = "renderName(Lnet/minecraft/entity/EntityLivingBase;DDD)V", at = @At("HEAD"), cancellable = true)
    private void playertagger$onRenderName(EntityLivingBase entity, double x, double y, double z, CallbackInfo ci) {
        if (PlayerTaggerMod.nametagRenderer != null && PlayerTaggerMod.nametagRenderer.onRenderLivingName(entity, x, y, z)) {
            ci.cancel();
        }
    }
}
