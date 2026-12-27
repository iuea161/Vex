package dev.luka.mc26.mixin;

import dev.luka.mc26.LukaClient26;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
public abstract class MouseHandlerMixin {
  @Inject(method = "onButton", at = @At("HEAD"))
  private void luka$trackClick(long window, MouseButtonInfo buttonInfo, int action, CallbackInfo ci) {
    if (action == 1 || action == 0) {
      LukaClient26.recordMouseButton(buttonInfo.button(), action == 1);
    }
  }
}
