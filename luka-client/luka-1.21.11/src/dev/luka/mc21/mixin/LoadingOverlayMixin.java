package dev.luka.mc21.mixin;

import dev.luka.mc21.VexMenuScene;
import net.minecraft.class_10799;
import net.minecraft.class_332;
import net.minecraft.class_425;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Cinematic 60fps Vex Intro Splash (1.21.11, VulkanMod & Sodium safe!):
 * - Deep obsidian canvas with cubic-bezier eased entrance of the metallic winged VEX emblem (logo.png),
 *   soft metallic glow bloom, razor-thin center-expanding progress line, and silky fade-out.
 */
@Mixin(class_425.class)
public abstract class LoadingOverlayMixin {
  @Shadow private float field_17770;
  @Shadow private long field_17771;
  @Unique private final long vex$startMs = System.currentTimeMillis();

  @Inject(method = "method_25394", at = @At("TAIL"))
  private void vex$drawSplash(class_332 g, int mouseX, int mouseY, float delta, CallbackInfo ci) {
    int w = g.method_51421(), h = g.method_51443();
    float alpha = 1.0f;
    if (field_17771 > -1L) {
      float f = (float) (System.currentTimeMillis() - field_17771) / 1000.0f;
      alpha = Math.max(0.0f, 1.0f - Math.min(1.0f, f));
    }
    if (alpha <= 0.02f) return;

    int aFull = (int) (alpha * 255) << 24;
    double elapsed = (System.currentTimeMillis() - vex$startMs) / 1000.0;
    float enter = (float) Math.min(1.0, elapsed / 0.9);
    float ease = 1.0f - (1.0f - enter) * (1.0f - enter) * (1.0f - enter);

    g.method_25294(0, 0, w, h, aFull | 0x07090F);

    int cx = w / 2;
    int cy = h / 2 - 14 + (int) ((1.0f - ease) * 18.0f);

    int glowR = 46 + (int) (Math.sin(elapsed * 2.2) * 4.0);
    int accent = VexMenuScene.INSTANCE.season().accent & 0x00FFFFFF;
    VexMenuScene.drawCircle(g, cx, cy, glowR, ((int) (alpha * ease * 28) << 24) | accent);
    VexMenuScene.drawCircle(g, cx, cy, glowR / 2, ((int) (alpha * ease * 42) << 24) | 0xDCE8FF);

    int logoSize = (int) (54 + ease * 26);
    int half = logoSize / 2;
    // Only blit textured logo once resource reload has initialized GUI shaders (safe on VulkanMod!)
    if (field_17770 >= 0.35f) {
      g.method_25293(class_10799.field_56883, VexMenuScene.LOGO_TEX,
          cx - half, cy - half, 0f, 0f, logoSize, logoSize, logoSize, logoSize, logoSize, logoSize, aFull | 0xFFFFFF);
    }

    int maxBarW = Math.min(200, w / 3);
    int barY = cy + half + 20;
    g.method_25294(cx - maxBarW / 2, barY, cx + maxBarW / 2, barY + 2, ((int) (alpha * 70) << 24) | 0x94A3B8);
    int halfFill = Math.max(4, Math.round((maxBarW / 2f) * Math.max(0.0f, Math.min(1.0f, field_17770))));
    g.method_25294(cx - halfFill, barY, cx + halfFill, barY + 2, aFull | 0xF8FAFC);
  }
}
