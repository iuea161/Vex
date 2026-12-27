package dev.luka.mc21.mixin;

import dev.luka.mc21.LukaClient21;
import net.minecraft.class_11910;
import net.minecraft.class_312;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(class_312.class)
public abstract class MouseMixin {
  @Inject(method = "method_1601", at = @At("HEAD"))
  private void luka21$trackClick(long window, class_11910 input, int action, CallbackInfo ci) {
    if (action == 1 || action == 0) {
      LukaClient21.recordMouseButton(input.comp_4801(), action == 1);
    }
  }
}
