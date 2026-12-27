package dev.cbui.mixin;

import dev.cbui.gui.VexMenuScene;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Renders the Van Gogh 4-season backdrop behind 1.8.9 Singleplayer, Multiplayer & Options menus (ZERO in-game FPS cost). */
@Mixin(GuiScreen.class)
public abstract class VexScreenBackgroundMixin {
    @Shadow protected Minecraft mc;
    @Shadow public int width;
    @Shadow public int height;

    @Inject(method = "drawBackground", at = @At("HEAD"), cancellable = true)
    private void vex$drawSeasonalBackdrop(int tint, CallbackInfo ci) {
        if (mc != null && mc.theWorld != null) return;
        VexMenuScene.INSTANCE.render(width, height, false, true);
        ci.cancel();
    }
}
