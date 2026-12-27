package dev.luka.mc21;

import java.util.ArrayDeque;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.class_2960;
import net.minecraft.class_304;
import net.minecraft.class_310;
import net.minecraft.class_3675;
import net.minecraft.class_418;

/** Entry point for unified, zero-overhead Luka Client 1.21.11 (Right-Shift PvP, HUD, QoL, Survival & Capes Menu). */
public final class LukaClient21 implements ClientModInitializer {
  public static final class_304.class_11900 CATEGORY =
      class_304.class_11900.method_74698(class_2960.method_60655("luka21", "general"));

  public static class_304 menuKey;
  public static class_304 zoomKey;
  public static class_304 fullbrightKey;

  private static final ArrayDeque<Long> leftClicks = new ArrayDeque<>(64);
  private static final ArrayDeque<Long> rightClicks = new ArrayDeque<>(64);
  public static volatile boolean leftDown;
  public static volatile boolean rightDown;

  private static boolean sneakToggled = false;
  private static boolean prevSneakKey = false;
  private static float zoomProgress = 0.0f;
  private static boolean appliedInitialOptions = false;
  private static double savedGamma = 1.0;
  private static boolean gammaWasForced = false;

  @Override
  public void onInitializeClient() {
    LukaConfig.load();
    LukaCapes.refresh();

    // GLFW_KEY_RIGHT_SHIFT = 344, GLFW_KEY_V = 86, GLFW_KEY_G = 71
    menuKey = KeyBindingHelper.registerKeyBinding(new class_304("key.luka21.menu", 344, CATEGORY));
    zoomKey = KeyBindingHelper.registerKeyBinding(new class_304("key.luka21.zoom", 86, CATEGORY));
    fullbrightKey = KeyBindingHelper.registerKeyBinding(new class_304("key.luka21.fullbright", 71, CATEGORY));

    HudElementRegistry.addLast(class_2960.method_60655("luka21", "hud"), LukaHudRenderer::render);
    ClientTickEvents.END_CLIENT_TICK.register(LukaClient21::onClientTick);
  }

  public static void recordMouseButton(int button, boolean pressed) {
    long now = System.currentTimeMillis();
    if (button == 0) {
      leftDown = pressed;
      if (pressed) synchronized (leftClicks) { leftClicks.addLast(now); }
    } else if (button == 1) {
      rightDown = pressed;
      if (pressed) synchronized (rightClicks) { rightClicks.addLast(now); }
    }
  }

  public static int leftCps() { return countRecent(leftClicks); }
  public static int rightCps() { return countRecent(rightClicks); }

  private static int countRecent(ArrayDeque<Long> q) {
    long cutoff = System.currentTimeMillis() - 1000L;
    synchronized (q) {
      while (!q.isEmpty() && q.peekFirst() < cutoff) q.removeFirst();
      return q.size();
    }
  }

  public static float applyZoomFov(float baseFov) {
    LukaConfig cfg = LukaConfig.INSTANCE;
    class_310 mc = class_310.method_1551();
    boolean wantZoom = cfg.zoom && zoomKey != null && zoomKey.method_1434()
        && mc != null && mc.field_1755 == null;
    float target = wantZoom ? 1.0f : 0.0f;
    zoomProgress += (target - zoomProgress) * 0.25f;
    if (zoomProgress < 0.002f) {
      zoomProgress = 0.0f;
      return baseFov;
    }
    return baseFov * (1.0f - 0.76f * zoomProgress);
  }

  public static void applyOptionModules(class_310 mc) {
    if (mc == null || mc.field_1690 == null) return;
    LukaConfig cfg = LukaConfig.INSTANCE;
    mc.field_1690.method_48974().method_41748(cfg.noHurtCam ? 0.0 : 0.5);
    mc.field_1690.method_42454().method_41748(cfg.staticFov ? 0.0 : 1.0);
    mc.field_1690.method_48581().method_41748(cfg.noGlint ? 0.0 : 0.75);
    mc.field_1690.method_42448().method_41748(!cfg.noBobbing);
    mc.field_1690.method_42453().method_41748(cfg.lowScreenFx ? 0.0 : 1.0);
    mc.field_1690.method_42472().method_41748(cfg.lowScreenFx ? 0.0 : 1.0);
    mc.field_1690.method_41784().method_41748(cfg.lowScreenFx);

    if (cfg.fullbright) {
      if (!gammaWasForced) {
        savedGamma = mc.field_1690.method_42473().method_41753();
        gammaWasForced = true;
      }
      try { mc.field_1690.method_42473().method_41748(1.0); } catch (Exception ignored) {}
    } else if (gammaWasForced) {
      try { mc.field_1690.method_42473().method_41748(savedGamma); } catch (Exception ignored) {}
      gammaWasForced = false;
    }
  }

  private static void onClientTick(class_310 mc) {
    if (mc == null) return;
    if (!appliedInitialOptions && mc.field_1690 != null) {
      appliedInitialOptions = true;
      applyOptionModules(mc);
    }

    while (menuKey != null && menuKey.method_1436()) {
      if (mc.field_1755 == null) {
        mc.method_1507(new LukaMenuScreen());
      } else if (mc.field_1755 instanceof LukaMenuScreen) {
        mc.method_1507(null);
      }
    }

    while (fullbrightKey != null && fullbrightKey.method_1436()) {
      LukaConfig.INSTANCE.fullbright = !LukaConfig.INSTANCE.fullbright;
      LukaConfig.save();
      applyOptionModules(mc);
    }

    if (LukaConfig.INSTANCE.autoRespawn && mc.field_1755 instanceof class_418 && mc.field_1724 != null) {
      mc.field_1724.method_7331();
      mc.method_1507(null);
      return;
    }

    if (mc.field_1724 == null || mc.field_1755 != null) return;
    LukaConfig cfg = LukaConfig.INSTANCE;

    if (cfg.toggleSprint) {
      if (mc.field_1690.field_1894.method_1434() && !mc.field_1724.method_5715()) {
        mc.field_1690.field_1867.method_23481(true);
      }
    }

    if (cfg.toggleSneak) {
      int code = KeyBindingHelper.getBoundKeyOf(mc.field_1690.field_1832).method_1444();
      boolean down = class_3675.method_15987(mc.method_22683(), code);
      if (down && !prevSneakKey) sneakToggled = !sneakToggled;
      prevSneakKey = down;
      mc.field_1690.field_1832.method_23481(sneakToggled);
    } else {
      sneakToggled = false;
      prevSneakKey = false;
    }
  }
}
