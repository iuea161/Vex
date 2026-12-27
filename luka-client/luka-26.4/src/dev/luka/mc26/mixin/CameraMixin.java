package dev.luka.mc26.mixin;

import dev.luka.mc26.LukaClient26;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Camera.class)
public abstract class CameraMixin {
  @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
  private void luka$applyZoom(CallbackInfoReturnable<Float> cir) {
    float base = cir.getReturnValueF();
    float zoomed = LukaClient26.applyZoomFov(base);
    if (zoomed != base) cir.setReturnValue(zoomed);
  }
}
