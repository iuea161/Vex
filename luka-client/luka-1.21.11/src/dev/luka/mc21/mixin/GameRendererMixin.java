package dev.luka.mc21.mixin;

import dev.luka.mc21.LukaClient21;
import net.minecraft.class_4184;
import net.minecraft.class_757;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(class_757.class)
public abstract class GameRendererMixin {
  @Inject(method = "method_3196", at = @At("RETURN"), cancellable = true)
  private void luka21$applyZoom(class_4184 camera, float tickDelta, boolean changingFov, CallbackInfoReturnable<Float> cir) {
    float base = cir.getReturnValueF();
    float zoomed = LukaClient21.applyZoomFov(base);
    if (zoomed != base) cir.setReturnValue(zoomed);
  }
}
