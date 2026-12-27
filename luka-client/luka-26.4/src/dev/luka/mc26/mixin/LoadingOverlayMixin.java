package dev.luka.mc26.mixin;

import dev.luka.mc26.LukaText;
import dev.luka.mc26.VexMenuScene;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.LoadingOverlay;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Cinematic 60fps Vex Intro Splash (inspired by Reimagined Intro):
 * - Deep obsidian canvas with cubic-bezier eased entrance of the metallic winged VEX emblem (logo.png),
 *   soft ambient glow bloom, razor-thin center-expanding progress line, and silky fade-out.
 */
@Mixin(LoadingOverlay.class)
public abstract class LoadingOverlayMixin {
  @Shadow @Final private Minecraft minecraft;
  @Shadow private float currentProgress;
  @Shadow private long fadeOutStart;
  @Unique private final long vex$startMs = System.currentTimeMillis();

  @Inject(method = "extractRenderState", at = @At("TAIL"))
  private void vex$drawSplash(GuiGraphicsExtractor g, CallbackInfo ci) {
    int w = g.guiWidth(), h = g.guiHeight();
    float alpha = 1.0f;
    if (fadeOutStart > -1L) {
      float f = (float) (System.currentTimeMillis() - fadeOutStart) / 1000.0f;
      alpha = Math.max(0.0f, 1.0f - Math.min(1.0f, f));
    }
    if (alpha <= 0.02f) return;

    int aFull = (int) (alpha * 255) << 24;
    double elapsed = (System.currentTimeMillis() - vex$startMs) / 1000.0;
    // Smooth cubic-bezier ease-out entrance over first 0.9s
    float enter = (float) Math.min(1.0, elapsed / 0.9);
    float ease = 1.0f - (1.0f - enter) * (1.0f - enter) * (1.0f - enter);

    // Clean deep obsidian canvas
    g.fill(0, 0, w, h, aFull | 0x07090F);

    int cx = w / 2;
    int cy = h / 2 - 14 + (int) ((1.0f - ease) * 18.0f);

    // Subtle breathing metallic glow behind logo
    int glowR = 46 + (int) (Math.sin(elapsed * 2.2) * 4.0);
    int accent = VexMenuScene.INSTANCE.season().accent & 0x00FFFFFF;
    VexMenuScene.drawCircle(g, cx, cy, glowR, ((int) (alpha * ease * 28) << 24) | accent);
    VexMenuScene.drawCircle(g, cx, cy, glowR / 2, ((int) (alpha * ease * 42) << 24) | 0xDCE8FF);

    // Real metallic winged VEX logo scaling smoothly into place!
    int logoSize = (int) (54 + ease * 26);
    int half = logoSize / 2;
    g.blit(VexMenuScene.LOGO_TEX, cx - half, cx + half, cy - half, cy + half, 0f, 1f, 0f, 1f);

    // Clean tracked V E X wordmark
    if (ease > 0.35f) {
      float ta = alpha * Math.min(1.0f, (ease - 0.35f) / 0.65f);
      Component title = LukaText.bold("V  E  X");
      g.text(minecraft.font, title, cx - minecraft.font.width(title) / 2, cy + half + 6, ((int) (ta * 245) << 24) | 0xF8FAFC, false);
    }

    // Razor-thin center-expanding luminous progress line (2px tall)
    int maxBarW = Math.min(200, w / 3);
    int barY = cy + half + 24;
    g.fill(cx - maxBarW / 2, barY, cx + maxBarW / 2, barY + 2, ((int) (alpha * 70) << 24) | 0x94A3B8);
    int halfFill = Math.max(4, Math.round((maxBarW / 2f) * Math.max(0.0f, Math.min(1.0f, currentProgress))));
    g.fill(cx - halfFill, barY, cx + halfFill, barY + 2, aFull | 0xF8FAFC);
  }
}
