package dev.cbui.mixin;

import dev.cbui.render.Draw;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiSlot;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Replaces the vanilla dirt background in 1.8.9 GuiSlot screens (Singleplayer world list,
 * Resource Packs, Controls, Language, etc.) with translucent dark glass so the Vex seasonal
 * painting shines cleanly through behind the list. Zero in-game FPS cost (gated by theWorld == null).
 */
@Mixin(GuiSlot.class)
public abstract class VexGuiSlotMixin {
    @Shadow @Final protected Minecraft mc;
    @Shadow public int left;
    @Shadow public int right;
    @Shadow public int top;
    @Shadow public int bottom;

    @Redirect(
        method = "drawScreen",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/Tessellator;draw()V", ordinal = 0),
        require = 0
    )
    private void vex$skipDirtListBackground(Tessellator tess) {
        if (mc != null && mc.theWorld == null) {
            tess.getWorldRenderer().finishDrawing();
            Draw.rect(left, top, right, bottom, 0x580A0F1C);
            GlStateManager.color(1f, 1f, 1f, 1f);
            return;
        }
        tess.draw();
    }

    @Inject(method = "overlayBackground", at = @At("HEAD"), cancellable = true, require = 0)
    private void vex$translucentHeaderFooter(int startY, int endY, int startAlpha, int endAlpha, CallbackInfo ci) {
        if (mc != null && mc.theWorld == null) {
            Draw.rect(left, startY, right, endY, 0x860A0F1C);
            GlStateManager.color(1f, 1f, 1f, 1f);
            ci.cancel();
        }
    }
}
