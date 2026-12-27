package dev.luka.mc26.mixin;

import dev.luka.mc26.VexMenuScene;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Renders the Van Gogh 4-season backdrop behind Singleplayer, Multiplayer & Options menus (ZERO in-game cost). */
@Mixin(Screen.class)
public abstract class ScreenBackgroundMixin {
  @Shadow protected Minecraft minecraft;
  @Shadow public int width;
  @Shadow public int height;

  @Inject(method = "extractPanorama", at = @At("HEAD"), cancellable = true)
  private void vex$drawSeasonalPanorama(GuiGraphicsExtractor g, CallbackInfo ci) {
    if (minecraft != null && minecraft.level != null) return;
    VexMenuScene.INSTANCE.render(g, minecraft, width, height, false, true);
    ci.cancel();
  }
}
