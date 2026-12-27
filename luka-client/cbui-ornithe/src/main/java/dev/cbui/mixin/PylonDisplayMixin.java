package dev.cbui.mixin;

import dev.cbui.config.Resolution;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The Resolution setting in borderless fullscreen: pylon's window reports the chosen size to the game. pylon maps the mouse
 * from the real window onto that size, so menus line up, and the Vulkan renderer stretches the picture over the real window
 * (its swapchain takes the real size from SDL, not from here). Exclusive fullscreen and a normal window are left alone.
 *
 * <p>On macOS, also paces {@code DisplaySdl.processMessages()} (Cocoa {@code SDL_PollEvent}) to 2,000 Hz in-world
 * (sub-0.5 ms input polling for 1,000-2,000 Hz gaming mice) and 1,000 Hz in GUIs/menus: pumping AppKit/WindowServer
 * 3,000-4,000 times per second causes 4-12 ms main-thread stalls inside inventories/chests and wastes CPU.
 */
@Pseudo
@Mixin(targets = "pl.tomgirl.pylon.window.DisplaySdl", remap = false)
public abstract class PylonDisplayMixin {
  @Unique private static final boolean CBUI$IS_MACOS =
      System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT).contains("mac");
  @Unique private static final long CBUI$WORLD_POLL_INTERVAL_NS = 1_000_000L; // 1,000 Hz in-world (matches 1,000 Hz mice, avoids AppKit stalls)
  @Unique private static final long CBUI$GUI_POLL_INTERVAL_NS = 2_000_000L; // 500 Hz inside GUIs/menus
  @Unique private long cbui$lastPollNs;

  @Shadow(remap = false) public abstract boolean isFullscreen();
  @Shadow(remap = false) public abstract boolean isExclusiveFullscreen();

  private boolean cbui$scaled() {
    return Resolution.borderlessWidth > 0 && isFullscreen() && !isExclusiveFullscreen();
  }

  @Inject(method = "processMessages", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
  private void cbui$paceMacosEventPump(CallbackInfo ci) {
    if (!CBUI$IS_MACOS) return;
    Minecraft mc = Minecraft.getMinecraft();
    if (mc == null) {
      cbui$lastPollNs = 0L;
      return;
    }
    long interval = (mc.theWorld != null && mc.currentScreen == null)
        ? CBUI$WORLD_POLL_INTERVAL_NS
        : CBUI$GUI_POLL_INTERVAL_NS;
    long now = System.nanoTime();
    if (now - cbui$lastPollNs < interval) {
      ci.cancel();
      return;
    }
    cbui$lastPollNs = now;
  }

  @Inject(method = "getWidth", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
  private void cbui$width(CallbackInfoReturnable<Integer> cir) {
    if (cbui$scaled()) cir.setReturnValue(Resolution.borderlessWidth);
  }

  @Inject(method = "getHeight", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
  private void cbui$height(CallbackInfoReturnable<Integer> cir) {
    if (cbui$scaled()) cir.setReturnValue(Resolution.borderlessHeight);
  }

  @Inject(method = "getDisplayMode", at = @At("RETURN"), cancellable = true, require = 0, remap = false)
  private void cbui$mode(CallbackInfoReturnable<org.lwjgl.opengl.DisplayMode> cir) {
    // the game reads only the size from it (entering fullscreen)
    if (cbui$scaled()) cir.setReturnValue(new org.lwjgl.opengl.DisplayMode(Resolution.borderlessWidth, Resolution.borderlessHeight));
  }
}
