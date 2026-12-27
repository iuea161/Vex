package dev.cbui.hud.module;

import dev.cbui.hud.AbstractHudModule;
import dev.cbui.hud.Anchor;
import dev.cbui.hud.Setting;
import net.minecraft.util.MathHelper;

/**
 * Position readout. Horizontal is the one-line "(x, y, z)"; vertical stacks X / Y / Z, shows the compass facing, and marks
 * each axis with + or - for the way that coordinate changes when you walk (or look up/down for Y) the way you are facing.
 */
public final class CoordinatesModule extends AbstractHudModule {
  private static final String[] COMPASS = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};
  private static final int UP = 0xFF55FF55, DOWN = 0xFFFF6666;

  private final Setting.Choice layout = grouped("Display", add(Setting.tip(new Setting.Choice("Layout", "Horizontal", "Horizontal", "Vertical"), "One line (x, y, z) or stacked lines with a compass")));
  private final Setting.Toggle showX = grouped("Display", add(new Setting.Toggle("Show X", true, "Display the X coordinate")));
  private final Setting.Toggle showY = grouped("Display", add(new Setting.Toggle("Show Y", true, "Display the Y coordinate")));
  private final Setting.Toggle showZ = grouped("Display", add(new Setting.Toggle("Show Z", true, "Display the Z coordinate")));
  private final Setting.Toggle showPrefix = grouped("Text", add(new Setting.Toggle("Show prefix", true, "Show axis labels (\"X: \", \"Y: \", \"Z: \"). Off shows only the numbers (e.g. \"64\" instead of \"Y: 64\")")));
  private final Setting.Toggle facing = Setting.showWhen(grouped("Display", add(new Setting.Toggle("Show facing", true, "Compass letter under the coordinates (vertical layout)"))), this::vertical);
  private final Setting.Toggle trend = Setting.showWhen(grouped("Display", add(new Setting.Toggle("Show +/- trend", true, "A + or - after each axis: does that number go up or down if you walk the way you are facing"))), this::vertical);

  private int x, y, z;
  private int dirX, dirY, dirZ; // -1, 0, +1
  private int compass;
  private String line = "";
  private int lastConfigMask = -1;

  public CoordinatesModule() { super("Coordinates", false, Anchor.TOP_LEFT, 5, 27, 90, 11); }

  private boolean vertical() { return "Vertical".equals(layout.get()); }

  private int configMask() {
    return (vertical() ? 1 : 0) | (showX.get() ? 2 : 0) | (showY.get() ? 4 : 0) | (showZ.get() ? 8 : 0)
        | (showPrefix.get() ? 16 : 0) | (facing.get() ? 32 : 0) | (trend.get() ? 64 : 0);
  }

  private String formatHorizontal(int px, int py, int pz, boolean editor) {
    boolean sx = showX.get(), sy = showY.get(), sz = showZ.get(), prefix = showPrefix.get();
    if (!sx && !sy && !sz) return editor ? "Coords" : "";
    if (sx && sy && sz) return prefix ? "(" + px + ", " + py + ", " + pz + ")" : px + ", " + py + ", " + pz;
    StringBuilder sb = new StringBuilder(24);
    if (sx) {
      if (prefix) sb.append("X: ");
      sb.append(px);
    }
    if (sy) {
      if (sb.length() > 0) sb.append(", ");
      if (prefix) sb.append("Y: ");
      sb.append(py);
    }
    if (sz) {
      if (sb.length() > 0) sb.append(", ");
      if (prefix) sb.append("Z: ");
      sb.append(pz);
    }
    return sb.toString();
  }

  private String axisText(String name, int value) {
    return showPrefix.get() ? name + ": " + value : Integer.toString(value);
  }

  private int verticalRows() {
    return (showX.get() ? 1 : 0) + (showY.get() ? 1 : 0) + (showZ.get() ? 1 : 0) + (facing.get() ? 1 : 0);
  }

  private void updateLayout(boolean editor) {
    if (!vertical()) {
      String s = formatHorizontal(x, y, z, false);
      if (!s.equals(line)) line = s;
      String sample = editor || s.isEmpty() ? formatHorizontal(-1200, 64, 1200, true) : s;
      size(Math.max(12, textWidth(sample)), lineHeight());
      return;
    }
    int rows = verticalRows();
    int w = 0;
    int trendW = trend.get() ? textWidth(" +") : 0;
    if (showX.get()) w = Math.max(w, textWidth(axisText("X", editor ? -1200 : x)) + trendW);
    if (showY.get()) w = Math.max(w, textWidth(axisText("Y", editor ? 64 : y)) + trendW);
    if (showZ.get()) w = Math.max(w, textWidth(axisText("Z", editor ? 1200 : z)) + trendW);
    if (facing.get()) w = Math.max(w, textWidth("SW"));
    if (rows == 0) w = editor ? textWidth("Coords") : 0;
    size(rows == 0 && !editor ? 0 : Math.max(12, w), rows == 0 && !editor ? 0 : linesHeight(Math.max(1, rows)));
  }

  @Override protected boolean nothingToShow() {
    return vertical() ? verticalRows() == 0 : (!showX.get() && !showY.get() && !showZ.get());
  }

  @Override public void tick() {
    if (mc.thePlayer != null) {
      x = MathHelper.floor_double(mc.thePlayer.posX);
      y = MathHelper.floor_double(mc.thePlayer.getEntityBoundingBox().minY);
      z = MathHelper.floor_double(mc.thePlayer.posZ);
      double yaw = Math.toRadians(mc.thePlayer.rotationYaw), pitch = Math.toRadians(mc.thePlayer.rotationPitch);
      double fx = -Math.sin(yaw) * Math.cos(pitch), fz = Math.cos(yaw) * Math.cos(pitch), fy = -Math.sin(pitch);
      dirX = sign(fx);
      dirZ = sign(fz);
      dirY = sign(fy);
      double deg = (MathHelper.wrapAngleTo180_double(mc.thePlayer.rotationYaw) + 180 + 22.5) % 360;
      compass = (int) (deg / 45) % 8;
    }
    lastConfigMask = configMask();
    updateLayout(false);
  }

  private static int sign(double v) { return v > 0.35 ? 1 : v < -0.35 ? -1 : 0; }

  @Override protected void draw(float partialTicks, boolean editor) {
    int mask = configMask();
    if (mask != lastConfigMask || editor) {
      lastConfigMask = mask;
      updateLayout(editor);
    }
    if (!vertical()) {
      String text = editor ? formatHorizontal(-1200, 64, 1200, true) : line;
      if (!text.isEmpty()) text(text, 0, 0, textColor.get());
      return;
    }
    int step = lineStep();
    int row = 0;
    if (showX.get()) axis("X", editor ? -1200 : x, editor ? 1 : dirX, step * row++);
    if (showY.get()) axis("Y", editor ? 64 : y, editor ? 0 : dirY, step * row++);
    if (showZ.get()) axis("Z", editor ? 1200 : z, editor ? -1 : dirZ, step * row++);
    if (facing.get()) text(editor ? "N" : COMPASS[compass], 0, step * row++, textColor.get());
    if (row == 0 && editor) text("Coords", 0, 0, textColor.get());
  }

  private void axis(String name, int value, int dir, int yPos) {
    String s = axisText(name, value);
    text(s, 0, yPos, textColor.get());
    if (trend.get() && dir != 0) text(dir > 0 ? "+" : "-", textWidth(s) + textWidth(" "), yPos, dir > 0 ? UP : DOWN);
  }
}
