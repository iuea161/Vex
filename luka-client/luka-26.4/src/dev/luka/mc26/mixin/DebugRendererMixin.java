package dev.luka.mc26.mixin;

import dev.luka.mc26.LukaHitboxRenderer;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.debug.DebugRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Emits Luka Client's custom 3D PvP hitboxes via Mojang's native Gizmos pipeline (works on OpenGL & Native Vulkan). */
@Mixin(DebugRenderer.class)
public abstract class DebugRendererMixin {
  @Inject(method = "emitGizmos", at = @At("TAIL"))
  private void luka$emitCustomHitboxes(Frustum frustum, double camX, double camY, double camZ, float partialTick, CallbackInfo ci) {
    LukaHitboxRenderer.emit(partialTick);
  }
}
