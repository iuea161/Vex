package dev.luka.mc21.mixin;

import dev.luka.mc21.LukaConfig;
import net.minecraft.class_310;
import net.minecraft.class_7172;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Zero-overhead Gamma Boost (>100% vanilla brightness, up to 1500%) for both Sodium/OpenGL and VulkanMod. */
@Mixin(class_7172.class)
public abstract class OptionInstanceMixin<T> {
  @SuppressWarnings("unchecked")
  @Inject(method = "method_41753", at = @At("HEAD"), cancellable = true)
  private void luka$boostGamma(CallbackInfoReturnable<T> cir) {
    if (!LukaConfig.INSTANCE.fullbright) return;
    class_310 mc = class_310.method_1551();
    if (mc != null && mc.field_1690 != null && (Object) this == mc.field_1690.method_42473()) {
      cir.setReturnValue((T) Double.valueOf(LukaConfig.INSTANCE.brightnessLevel));
    }
  }
}
