package dev.luka.mc26;

import net.minecraft.client.Minecraft;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Low-overhead 3D PvP Hitbox & 3.00-block Reach Ring renderer (26.4, OpenGL & Native Vulkan safe).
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
  private static final GizmoStyle EYE_STYLE = GizmoStyle.stroke(0xFFFF4D6D, 1.5f);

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
    Minecraft mc = Minecraft.getInstance();
    if (mc == null || mc.level == null || mc.player == null) return;

    Vec3 eyePos = mc.player.getEyePosition(partialTick);
    double ex = eyePos.x, ey = eyePos.y, ez = eyePos.z;

    if (cfg.hitboxes) {
      for (Entity e : mc.level.entitiesForRendering()) {
        if (e == null || !e.isAlive() || e.isInvisible()) continue;
        if (cfg.hitboxHideSelf && e == mc.player) continue;
        if (cfg.hitboxPlayersOnly && !(e instanceof Player)) continue;
        if (!cfg.hitboxPlayersOnly && !(e instanceof LivingEntity)) continue;

        double dx = e.getX() - ex, dy = e.getY() - ey, dz = e.getZ() - ez;
        if (dx * dx + dy * dy + dz * dz > HITBOX_MAX_SQ) continue;

        Vec3 interp = e.getPosition(partialTick);
        AABB box = e.getBoundingBox().move(interp.x - e.getX(), interp.y - e.getY(), interp.z - e.getZ());

        int stroke = pickColor(cfg.hitboxColorMode, distanceSqToBox(ex, ey, ez, box) <= VANILLA_REACH * VANILLA_REACH);
        GizmoStyle style = cfg.hitboxFill
            ? GizmoStyle.strokeAndFill(stroke, 2.0f, (stroke & 0x00FFFFFF) | 0x22000000)
            : GizmoStyle.stroke(stroke, 2.0f);
        Gizmos.cuboid(box, style);

        if (cfg.hitboxEyeLine) {
          double eyeY = box.minY + e.getEyeHeight();
          Gizmos.cuboid(new AABB(box.minX, eyeY - 0.005, box.minZ, box.maxX, eyeY + 0.005, box.maxZ), EYE_STYLE);
        }

        if (cfg.hitboxLookVector) {
          Vec3 start = new Vec3(interp.x, box.minY + e.getEyeHeight(), interp.z);
          Gizmos.line(start, start.add(e.getViewVector(partialTick).scale(2.0)), 0xFF38BDF8, 1.5f);
        }
      }
    }

    if (cfg.hudReach && cfg.reach3dLine) {
      emitReachRing(mc, cfg, eyePos, ex, ey, ez, partialTick);
    }
  }

  private static void emitReachRing(Minecraft mc, LukaConfig cfg, Vec3 eyePos, double ex, double ey, double ez, float partialTick) {
    Vec3 look = mc.player.getViewVector(partialTick);
    Vec3 rayEnd = eyePos.add(look.scale(10.0));

    Entity target = null;
    Vec3 targetPos = null;
    double bestDistSq = Double.MAX_VALUE;

    for (Entity e : mc.level.entitiesForRendering()) {
      if (e == null || e == mc.player || !e.isAlive() || e.isInvisible()) continue;
      if (cfg.reachPlayersOnly && !(e instanceof Player)) continue;
      if (!cfg.reachPlayersOnly && !(e instanceof LivingEntity)) continue;

      double dx = e.getX() - ex, dy = e.getY() - ey, dz = e.getZ() - ez;
      if (dx * dx + dy * dy + dz * dz > REACH_MAX_SQ) continue;

      Vec3 interp = e.getPosition(partialTick);
      AABB box = e.getBoundingBox().move(interp.x - e.getX(), interp.y - e.getY(), interp.z - e.getZ());
      if (box.inflate(0.25).clip(eyePos, rayEnd).isPresent()) {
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
    double cy = targetPos.y + 0.08;
    double tx = targetPos.x, tz = targetPos.z;
    Vec3 prev = new Vec3(tx + RING_COS[0], cy, tz + RING_SIN[0]);
    for (int i = 1; i <= RING_SEGMENTS; i++) {
      Vec3 next = new Vec3(tx + RING_COS[i], cy, tz + RING_SIN[i]);
      Gizmos.line(prev, next, col, width);
      prev = next;
    }
  }

  public static double distanceToBox(Vec3 eye, AABB box) {
    return Math.sqrt(distanceSqToBox(eye.x, eye.y, eye.z, box));
  }

  private static double distanceSqToBox(double ex, double ey, double ez, AABB box) {
    double cx = Math.max(box.minX, Math.min(ex, box.maxX)) - ex;
    double cy = Math.max(box.minY, Math.min(ey, box.maxY)) - ey;
    double cz = Math.max(box.minZ, Math.min(ez, box.maxZ)) - ez;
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
