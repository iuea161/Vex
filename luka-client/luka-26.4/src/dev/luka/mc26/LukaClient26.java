package dev.luka.mc26;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayDeque;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.debug.DebugScreenEntries;
import net.minecraft.client.gui.components.debug.DebugScreenEntryStatus;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.resources.Identifier;

/** Entry point for Luka Client 26.4 (Right-Shift PvP, HUD, QoL, Survival & Capes). */
public final class LukaClient26 implements ClientModInitializer {
  public static final KeyMapping.Category CATEGORY =
      KeyMapping.Category.register(Identifier.fromNamespaceAndPath("luka26", "general"));

  public static KeyMapping menuKey;
  public static KeyMapping zoomKey;
  public static KeyMapping fullbrightKey;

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

    menuKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
        "key.luka26.menu", InputConstants.KEY_RSHIFT, CATEGORY));
    zoomKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
        "key.luka26.zoom", InputConstants.KEY_V, CATEGORY));
    fullbrightKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
        "key.luka26.fullbright", InputConstants.KEY_G, CATEGORY));

    HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("luka26", "hud"), LukaHudRenderer::render);
    ClientTickEvents.END_CLIENT_TICK.register(LukaClient26::onClientTick);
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
    boolean wantZoom = cfg.zoom && zoomKey != null && zoomKey.isDown()
        && Minecraft.getInstance().gui.screen() == null;
    float target = wantZoom ? 1.0f : 0.0f;
    zoomProgress += (target - zoomProgress) * 0.25f;
    if (zoomProgress < 0.002f) {
      zoomProgress = 0.0f;
      return baseFov;
    }
    return baseFov * (1.0f - 0.76f * zoomProgress);
  }

  public static void applyOptionModules(Minecraft mc) {
    if (mc == null || mc.options == null) return;
    LukaConfig cfg = LukaConfig.INSTANCE;
    mc.options.damageTiltStrength().set(cfg.noHurtCam ? 0.0 : 0.5);
    mc.options.fovEffectScale().set(cfg.staticFov ? 0.0 : 1.0);
    mc.options.glintStrength().set(cfg.noGlint ? 0.0 : 0.75);
    mc.options.bobView().set(!cfg.noBobbing);
    mc.options.screenEffectScale().set(cfg.lowScreenFx ? 0.0 : 1.0);
    mc.options.darknessEffectScale().set(cfg.lowScreenFx ? 0.0 : 1.0);
    mc.options.hideLightningFlash().set(cfg.lowScreenFx);

    if (cfg.fullbright) {
      if (!gammaWasForced) {
        savedGamma = mc.options.gamma().get();
        gammaWasForced = true;
      }
      try { mc.options.gamma().set(1.0); } catch (Exception ignored) {}
    } else if (gammaWasForced) {
      try { mc.options.gamma().set(savedGamma); } catch (Exception ignored) {}
      gammaWasForced = false;
    }

    if (mc.debugEntries != null) {
      mc.debugEntries.setStatus(DebugScreenEntries.CHUNK_BORDERS,
          cfg.chunkBorders ? DebugScreenEntryStatus.ALWAYS_ON : DebugScreenEntryStatus.NEVER);
    }
  }

  private static void onClientTick(Minecraft mc) {
    if (mc == null) return;
    if (!appliedInitialOptions && mc.options != null) {
      appliedInitialOptions = true;
      applyOptionModules(mc);
    }

    while (menuKey != null && menuKey.consumeClick()) {
      if (mc.gui.screen() == null) {
        mc.gui.setScreen(new LukaMenuScreen());
      } else if (mc.gui.screen() instanceof LukaMenuScreen) {
        mc.gui.setScreen(null);
      }
    }

    while (fullbrightKey != null && fullbrightKey.consumeClick()) {
      LukaConfig.INSTANCE.fullbright = !LukaConfig.INSTANCE.fullbright;
      LukaConfig.save();
      applyOptionModules(mc);
    }

    if (mc.player == null) return;
    LukaConfig cfg = LukaConfig.INSTANCE;

    if (cfg.autoRespawn && mc.gui.screen() instanceof DeathScreen) {
      mc.player.respawn();
      mc.gui.setScreen(null);
      return;
    }

    if (mc.gui.screen() != null) return;

    if (cfg.toggleSprint) {
      if (mc.options.keyUp.isDown() && !mc.player.isShiftKeyDown()) {
        mc.options.keySprint.setDown(true);
      }
    }

    if (cfg.toggleSneak) {
      boolean down = InputConstants.isKeyDown(
          KeyMappingHelper.getBoundKeyOf(mc.options.keyShift).getValue());
      if (down && !prevSneakKey) sneakToggled = !sneakToggled;
      prevSneakKey = down;
      mc.options.keyShift.setDown(sneakToggled);
    } else {
      sneakToggled = false;
      prevSneakKey = false;
    }
  }
}
