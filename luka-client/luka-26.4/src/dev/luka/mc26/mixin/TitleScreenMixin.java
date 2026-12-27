package dev.luka.mc26.mixin;

import dev.luka.mc26.VexTitleScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Seamlessly opens the Van Gogh seasonal VexTitleScreen whenever Minecraft opens the vanilla TitleScreen. */
@Mixin(TitleScreen.class)
public abstract class TitleScreenMixin {
  @Inject(method = "init", at = @At("HEAD"), cancellable = true)
  private void vex$openCustomTitle(CallbackInfo ci) {
    Minecraft mc = Minecraft.getInstance();
    if (mc != null && mc.gui != null) {
      mc.gui.setScreen(new VexTitleScreen());
      ci.cancel();
    }
  }
}
