package dev.cbui.input;

import dev.cbui.Cbui;
import dev.cbui.feature.lookaround.LookAroundModule;
import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

/**
 * The perspective key, read every frame instead of once per game tick (up to 50 ms sooner).
 * Client-side camera only: nothing is sent to the server.
 */
public final class FramePerspective {
  private static boolean wasDown;
  private static boolean broken;

  private FramePerspective() {}

  /** True while this class handles the key, so the tick must not handle it a second time. */
  public static boolean handles(KeyBinding key) {
    Minecraft mc = Minecraft.getMinecraft();
    return !broken && mc != null && mc.gameSettings != null && key == mc.gameSettings.keyBindTogglePerspective;
  }

  public static void frame() {
    if (broken) return;
    try {
      Minecraft mc = Minecraft.getMinecraft();
      if (mc.gameSettings == null) return;
      int code = mc.gameSettings.keyBindTogglePerspective.getKeyCode();
      boolean down = code < 0 ? Mouse.isCreated() && Mouse.isButtonDown(code + 100)
          : code > 0 && code < Keyboard.KEYBOARD_SIZE && Keyboard.isCreated() && Keyboard.isKeyDown(code);
      boolean pressed = down && !wasDown;
      wasDown = down;
      if (!pressed || mc.currentScreen != null || mc.theWorld == null || mc.thePlayer == null) return;
      int next = mc.gameSettings.thirdPersonView + 1;
      LookAroundModule look = LookAroundModule.instance();
      if (look != null) next = look.viewKeyWrite(next);
      if (next < 0) return;
      if (next > 2) next = 0;
      mc.gameSettings.thirdPersonView = next;
      if (next == 0) mc.entityRenderer.loadEntityShader(mc.getRenderViewEntity());
      else if (next == 1) mc.entityRenderer.loadEntityShader(null);
      mc.renderGlobal.setDisplayListEntitiesDirty();
    } catch (Throwable error) {
      broken = true; // vanilla handling takes over again
      Cbui.reportOnce("per-frame perspective key", error);
    }
  }
}
