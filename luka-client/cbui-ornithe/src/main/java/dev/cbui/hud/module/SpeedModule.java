package dev.cbui.hud.module;

import dev.cbui.hud.Anchor;
import java.util.Locale;

/** Horizontal movement speed in blocks per second, measured per game tick. */
public final class SpeedModule extends ValueModule {
  private int lastTenths = -1;

  public SpeedModule() { super("Speed", false, Anchor.TOP_RIGHT, -5, 71, "b/s", "5.6", new Range(60, 1, 4, GREEN, 8, ORANGE)); }

  @Override public void tick() {
    if (mc.thePlayer == null) { noValue("--"); lastTenths = -1; return; }
    double dx = mc.thePlayer.posX - mc.thePlayer.prevPosX, dz = mc.thePlayer.posZ - mc.thePlayer.prevPosZ;
    int tenths = (int) Math.round(Math.sqrt(dx * dx + dz * dz) * 200.0);
    if (tenths == lastTenths) return;
    lastTenths = tenths;
    value(tenths / 10.0, String.format(Locale.ROOT, "%.1f", tenths / 10.0));
  }
}
