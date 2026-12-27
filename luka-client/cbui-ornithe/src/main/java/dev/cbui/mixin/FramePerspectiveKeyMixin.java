package dev.cbui.mixin;

import dev.cbui.input.FramePerspective;
import net.minecraft.client.settings.KeyBinding;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The tick no longer acts on the perspective key: FramePerspective already did. */
@Mixin(KeyBinding.class)
public abstract class FramePerspectiveKeyMixin {
  @Shadow private int pressTime;

  @Inject(method = "isPressed", at = @At("HEAD"), cancellable = true, require = 0)
  private void cbui$perspectiveHandled(CallbackInfoReturnable<Boolean> cir) {
    if (FramePerspective.handles((KeyBinding) (Object) this)) {
      pressTime = 0;
      cir.setReturnValue(false);
    }
  }
}
