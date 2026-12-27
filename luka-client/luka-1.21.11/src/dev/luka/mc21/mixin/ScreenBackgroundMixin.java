package dev.luka.mc21.mixin;

import dev.luka.mc21.VexMenuScene;
import net.minecraft.class_310;
import net.minecraft.class_332;
import net.minecraft.class_437;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Renders the Van Gogh 4-season backdrop behind Singleplayer, Multiplayer & Options menus (ZERO in-game cost). */
@Mixin(class_437.class)
public abstract class ScreenBackgroundMixin {
  @Shadow protected class_310 field_22787;
  @Shadow public int field_22789;
  @Shadow public int field_22790;

  @Inject(method = "method_57734", at = @At("HEAD"), cancellable = true)
  private void vex$drawSeasonalPanorama(class_332 g, CallbackInfo ci) {
    if (field_22787 != null && field_22787.field_1687 != null) return;
    VexMenuScene.INSTANCE.render(g, field_22787, field_22789, field_22790, false, true);
    ci.cancel();
  }
}
