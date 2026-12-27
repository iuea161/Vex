package dev.luka.mc26.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.luka.mc26.LukaConfig;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Crystal PvP Low Fire & No Totem Pop Animation overlay hooks (MC 26.4). */
@Mixin(ScreenEffectRenderer.class)
public abstract class ScreenEffectRendererMixin {
  @Inject(method = "submitFire", at = @At("HEAD"))
  private static void luka$lowFire(PoseStack poseStack, SubmitNodeCollector collector, TextureAtlasSprite sprite, CallbackInfo ci) {
    LukaConfig cfg = LukaConfig.INSTANCE;
    if (cfg.crystalPvp && cfg.cpvpLowFire) {
      poseStack.translate(0.0f, -0.34f, 0.0f);
    }
  }

  @Inject(method = "renderItemActivationAnimation", at = @At("HEAD"), cancellable = true)
  private void luka$noTotemAnim(PlayerRenderState state, PoseStack poseStack, float partialTick, SubmitNodeCollector collector, CallbackInfo ci) {
    LukaConfig cfg = LukaConfig.INSTANCE;
    if (cfg.crystalPvp && cfg.cpvpNoTotemAnim) {
      ci.cancel();
    }
  }
}
