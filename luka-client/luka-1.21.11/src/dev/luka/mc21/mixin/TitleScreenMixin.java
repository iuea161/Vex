package dev.luka.mc21.mixin;

import dev.luka.mc21.VexTitleScreen;
import net.minecraft.class_310;
import net.minecraft.class_442;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Seamlessly opens the Van Gogh seasonal VexTitleScreen whenever Minecraft opens the vanilla TitleScreen (1.21.11). */
@Mixin(class_442.class)
public abstract class TitleScreenMixin {
  @Inject(method = "method_25426", at = @At("HEAD"), cancellable = true)
  private void vex$openCustomTitle(CallbackInfo ci) {
    class_310 mc = class_310.method_1551();
    if (mc != null) {
      mc.method_1507(new VexTitleScreen());
      ci.cancel();
    }
  }
}
