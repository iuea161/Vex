package dev.luka.mc21.mixin;

import dev.luka.mc21.LukaHitboxRenderer;
import net.minecraft.class_4604;
import net.minecraft.class_863;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Emits Luka Client's custom 3D PvP hitboxes via 1.21.11's native Gizmos pipeline (Sodium & VulkanMod safe). */
@Mixin(class_863.class)
public abstract class DebugRendererMixin {
  @Inject(method = "method_23099", at = @At("TAIL"))
  private void luka$emitCustomHitboxes(class_4604 frustum, double camX, double camY, double camZ, float partialTick, CallbackInfo ci) {
    LukaHitboxRenderer.emit(partialTick);
  }
}
