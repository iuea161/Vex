package dev.luka.mc21;

import net.minecraft.class_12179;
import net.minecraft.class_12180;
import net.minecraft.class_1297;
import net.minecraft.class_1309;
import net.minecraft.class_1657;
import net.minecraft.class_238;
import net.minecraft.class_243;
import net.minecraft.class_310;

/**
 * Low-overhead 3D PvP Hitbox & 3.00-block Reach Ring renderer (1.21.11, Sodium & VulkanMod safe).
 * Uses squared-distance pre-checks before any Vec3/AABB allocation and precomputed ring trig tables
 * so looking at crowds of players causes zero stutter or FPS drops.
 */
public final class LukaHitboxRenderer {
  public static final double VANILLA_REACH = 3.0;
  private static final double HITBOX_MAX_SQ = 40.0 * 40.0;
  private static final double REACH_MAX_SQ = 12.0 * 12.0;
  private static final int RING_SEGMENTS = 28;
  private static final double[] RING_COS = new double[RING_SEGMENTS + 1];
  private static final double[] RING_SIN = new double[RING_SEGMENTS + 1];
  private static final class_12179 EYE_STYLE = class_12179.method_75536(0xFFFF4D6D, 1.5f);

  static {
    double step = (Math.PI * 2.0) / RING_SEGMENTS;
    for (int i = 0; i <= RING_SEGMENTS; i++) {
      RING_COS[i] = Math.cos(i * step) * VANILLA_REACH;
      RING_SIN[i] = Math.sin(i * step) * VANILLA_REACH;
    }
  }

  private LukaHitboxRenderer() {}

  public static void emit(float partialTick) {
    LukaConfig cfg = LukaConfig.INSTANCE;
    if (!cfg.hitboxes && !(cfg.hudReach && cfg.reach3dLine)) return;
    class_310 mc = class_310.method_1551();
    if (mc == null || mc.field_1687 == null || mc.field_1724 == null) return;

    class_243 eyePos = mc.field_1724.method_5836(partialTick);
    double ex = eyePos.field_1352, ey = eyePos.field_1351, ez = eyePos.field_1350;

    if (cfg.hitboxes) {
      for (class_1297 e : mc.field_1687.method_18112()) {
        if (e == null || !e.method_5805() || e.method_5767()) continue;
        if (cfg.hitboxHideSelf && e == mc.field_1724) continue;
        if (cfg.hitboxPlayersOnly && !(e instanceof class_1657)) continue;
        if (!cfg.hitboxPlayersOnly && !(e instanceof class_1309)) continue;

        double dx = e.method_23317() - ex, dy = e.method_23318() - ey, dz = e.method_23321() - ez;
        if (dx * dx + dy * dy + dz * dz > HITBOX_MAX_SQ) continue;

        class_243 interp = e.method_30950(partialTick);
        class_238 box = e.method_5829().method_989(
            interp.field_1352 - e.method_23317(),
            interp.field_1351 - e.method_23318(),
            interp.field_1350 - e.method_23321());

        int stroke = pickColor(cfg.hitboxColorMode, distanceSqToBox(ex, ey, ez, box) <= VANILLA_REACH * VANILLA_REACH);
        class_12179 style = cfg.hitboxFill
            ? class_12179.method_75537(stroke, 2.0f, (stroke & 0x00FFFFFF) | 0x22000000)
            : class_12179.method_75536(stroke, 2.0f);
        class_12180.method_75541(box, style);

        if (cfg.hitboxEyeLine) {
          double eyeY = box.field_1322 + e.method_5751();
          class_12180.method_75541(
              new class_238(box.field_1323, eyeY - 0.005, box.field_1321, box.field_1320, eyeY + 0.005, box.field_1324),
              EYE_STYLE);
        }

        if (cfg.hitboxLookVector) {
          class_243 start = new class_243(interp.field_1352, box.field_1322 + e.method_5751(), interp.field_1350);
          class_12180.method_75546(start, start.method_1019(e.method_5828(partialTick).method_1021(2.0)), 0xFF38BDF8, 1.5f);
        }
      }
    }

    if (cfg.hudReach && cfg.reach3dLine) {
      emitReachRing(mc, cfg, eyePos, ex, ey, ez, partialTick);
    }
  }

  private static void emitReachRing(class_310 mc, LukaConfig cfg, class_243 eyePos, double ex, double ey, double ez, float partialTick) {
    class_243 look = mc.field_1724.method_5828(partialTick);
    class_243 rayEnd = eyePos.method_1019(look.method_1021(10.0));

    class_1297 target = null;
    class_243 targetPos = null;
    double bestDistSq = Double.MAX_VALUE;

    for (class_1297 e : mc.field_1687.method_18112()) {
      if (e == null || e == mc.field_1724 || !e.method_5805() || e.method_5767()) continue;
      if (cfg.reachPlayersOnly && !(e instanceof class_1657)) continue;
      if (!cfg.reachPlayersOnly && !(e instanceof class_1309)) continue;

      double dx = e.method_23317() - ex, dy = e.method_23318() - ey, dz = e.method_23321() - ez;
      if (dx * dx + dy * dy + dz * dz > REACH_MAX_SQ) continue;

      class_243 interp = e.method_30950(partialTick);
      class_238 box = e.method_5829().method_989(
          interp.field_1352 - e.method_23317(),
          interp.field_1351 - e.method_23318(),
          interp.field_1350 - e.method_23321());
      if (box.method_1014(0.25).method_992(eyePos, rayEnd).isPresent()) {
        double dSq = distanceSqToBox(ex, ey, ez, box);
        if (dSq < bestDistSq) {
          bestDistSq = dSq;
          target = e;
          targetPos = interp;
        }
      }
    }
    if (target == null) return;

    boolean inReach = bestDistSq <= VANILLA_REACH * VANILLA_REACH;
    int col = inReach ? 0xFF4ADE80 : 0xFFFFFFFF;
    float width = inReach ? 3.0f : 2.5f;
    double cy = targetPos.field_1351 + 0.08;
    double tx = targetPos.field_1352, tz = targetPos.field_1350;
    class_243 prev = new class_243(tx + RING_COS[0], cy, tz + RING_SIN[0]);
    for (int i = 1; i <= RING_SEGMENTS; i++) {
      class_243 next = new class_243(tx + RING_COS[i], cy, tz + RING_SIN[i]);
      class_12180.method_75546(prev, next, col, width);
      prev = next;
    }
  }

  public static double distanceToBox(class_243 eye, class_238 box) {
    return Math.sqrt(distanceSqToBox(eye.field_1352, eye.field_1351, eye.field_1350, box));
  }

  private static double distanceSqToBox(double ex, double ey, double ez, class_238 box) {
    double cx = Math.max(box.field_1323, Math.min(ex, box.field_1320)) - ex;
    double cy = Math.max(box.field_1322, Math.min(ey, box.field_1325)) - ey;
    double cz = Math.max(box.field_1321, Math.min(ez, box.field_1324)) - ez;
    return cx * cx + cy * cy + cz * cz;
  }

  private static int pickColor(int mode, boolean inReach) {
    return switch (mode) {
      case 0 -> inReach ? 0xFF4ADE80 : 0xFFC77DFF;
      case 1 -> 0xFFC77DFF;
      case 2 -> 0xFFFFFFFF;
      case 3 -> 0xFF00E5FF;
      default -> 0xFFFF4D6D;
    };
  }
}
