package dev.luka.mc26.mixin;

import dev.luka.mc26.LukaConfig;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.ParticleTypes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Crystal PvP particle suppression: disables Totem pop bursts and End Crystal / Anchor explosion clouds. */
@Mixin(ParticleEngine.class)
public abstract class ParticleEngineMixin {
  @Inject(method = "createParticle", at = @At("HEAD"), cancellable = true)
  private void luka$filterCrystalParticles(ParticleOptions opts, double x, double y, double z,
      double vx, double vy, double vz, CallbackInfoReturnable<Particle> cir) {
    LukaConfig cfg = LukaConfig.INSTANCE;
    if (!cfg.crystalPvp || opts == null) return;
    ParticleType<?> type = opts.getType();
    if (cfg.cpvpNoTotemParticles && type == ParticleTypes.TOTEM_OF_UNDYING) {
      cir.setReturnValue(null);
      return;
    }
    if (cfg.cpvpNoExplosionParticles && (type == ParticleTypes.EXPLOSION || type == ParticleTypes.EXPLOSION_EMITTER)) {
      cir.setReturnValue(null);
    }
  }
}
