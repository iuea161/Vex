package dev.luka.mc21.mixin;

import dev.luka.mc21.LukaConfig;
import net.minecraft.class_1058;
import net.minecraft.class_11659;
import net.minecraft.class_4587;
import net.minecraft.class_4597;
import net.minecraft.class_4603;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Crystal PvP Low Fire & No Totem Pop Animation overlay hooks (1.21.11 Intermediary). */
@Mixin(class_4603.class)
public abstract class ScreenEffectRendererMixin {
  @Inject(method = "method_23070", at = @At("HEAD"))
  private static void luka$lowFire(class_4587 matrices, class_4597 vertexConsumers, class_1058 sprite, CallbackInfo ci) {
    LukaConfig cfg = LukaConfig.INSTANCE;
    if (cfg.crystalPvp && cfg.cpvpLowFire) {
      matrices.method_46416(0.0f, -0.34f, 0.0f);
    }
  }

  @Inject(method = "method_70939", at = @At("HEAD"), cancellable = true)
  private void luka$noTotemAnim(class_4587 matrices, float tickProgress, class_11659 renderState, CallbackInfo ci) {
    LukaConfig cfg = LukaConfig.INSTANCE;
    if (cfg.crystalPvp && cfg.cpvpNoTotemAnim) {
      ci.cancel();
    }
  }
}
