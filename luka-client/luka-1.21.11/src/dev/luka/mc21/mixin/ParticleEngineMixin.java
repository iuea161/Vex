package dev.luka.mc21.mixin;

import dev.luka.mc21.LukaConfig;
import net.minecraft.class_2394;
import net.minecraft.class_2396;
import net.minecraft.class_2398;
import net.minecraft.class_702;
import net.minecraft.class_703;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Crystal PvP particle suppression: disables Totem pop bursts and End Crystal / Anchor explosion clouds (1.21.11). */
@Mixin(class_702.class)
public abstract class ParticleEngineMixin {
  @Inject(method = "method_3056", at = @At("HEAD"), cancellable = true)
  private void luka$filterCrystalParticles(class_2394 params, double x, double y, double z,
      double vx, double vy, double vz, CallbackInfoReturnable<class_703> cir) {
    LukaConfig cfg = LukaConfig.INSTANCE;
    if (!cfg.crystalPvp || params == null) return;
    class_2396<?> type = params.method_10295();
    if (cfg.cpvpNoTotemParticles && type == class_2398.field_11220) {
      cir.setReturnValue(null);
      return;
    }
    if (cfg.cpvpNoExplosionParticles && (type == class_2398.field_11236 || type == class_2398.field_11221)) {
      cir.setReturnValue(null);
    }
  }
}
