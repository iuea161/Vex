package dev.luka.mc26.mixin;

import dev.luka.mc26.LukaConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Zero-overhead Gamma Boost (>100% vanilla brightness, up to 1500%) for both OpenGL and Native Vulkan. */
@Mixin(OptionInstance.class)
public abstract class OptionInstanceMixin<T> {
  @SuppressWarnings("unchecked")
  @Inject(method = "get", at = @At("HEAD"), cancellable = true)
  private void luka$boostGamma(CallbackInfoReturnable<T> cir) {
    if (!LukaConfig.INSTANCE.fullbright) return;
    Minecraft mc = Minecraft.getInstance();
    if (mc != null && mc.options != null && (Object) this == mc.options.gamma()) {
      cir.setReturnValue((T) Double.valueOf(LukaConfig.INSTANCE.brightnessLevel));
    }
  }
}
