package dev.cbui.feature.crosshair;

/** Pure pixel work for the crosshair: built-in shapes on a cell grid, the low-health overlay and the outline. */
final class CrosshairShapes {
  static final int CROSS = 0;
  static final int T_SHAPE = 1;
  static final int DIAGONAL = 2;
  static final int DOT = 3;
  static final int CIRCLE = 4;
  static final int BOX = 5;
  static final int IMPORTED = 6;

  private CrosshairShapes() {}

  /** The built-in shape of a profile as ARGB cells; 0 is an empty cell. Imported art falls back to a cross. */
  static int[] grid(CrosshairSet p, int cells) {
    int baseColour = p.invert.get() ? 0xFFFFFFFF : p.colour.get();
    return grid(p.shapeIndex(), cells, Math.round(p.reach.get()), Math.round(p.lineWidth.get()),
        Math.round(p.gap.get()), p.keepMiddle.get(), baseColour);
  }

  static int[] grid(int shape, int cells, int reachSetting, int widthSetting, int gap, boolean keepMiddle, int colour) {
    int[] grid = new int[cells * cells];
    // Continuous centre coordinate supports both odd and even line thicknesses cleanly without losing symmetry.
    double centre = (cells - 1) * 0.5;
    int width = Math.max(1, widthSetting);
    double halfW = width * 0.5;
    double maxExtent = centre + 0.5;
    double innerHole = gap > 0 ? halfW + gap - 0.5 : -1.0;
    double outerReach = gap > 0 ? Math.min(maxExtent, halfW + gap + reachSetting - 0.5)
        : Math.min(maxExtent, reachSetting + halfW - 0.5);
    boolean isCross = shape == CROSS || shape == T_SHAPE || shape == IMPORTED;
    boolean isT = shape == T_SHAPE;
    for (int y = 0; y < cells; y++) {
      for (int x = 0; x < cells; x++) {
        double dx = x - centre, dy = y - centre;
        double ax = Math.abs(dx), ay = Math.abs(dy);
        double ring = Math.max(ax, ay);
        boolean on;
        if (isCross || shape == DIAGONAL) {
          if (isCross) {
            on = (ay < halfW && ax <= outerReach) || (ax < halfW && ay <= outerReach);
            if (isT && dy < -halfW) on = false;
          } else {
            on = (Math.abs(dx - dy) < halfW || Math.abs(dx + dy) < halfW) && ring <= outerReach;
          }
          if (on && ring <= innerHole) on = false;
          if (keepMiddle && ax < halfW && ay < halfW) on = true;
        } else if (shape == DOT) {
          double radius = Math.max(halfW, reachSetting * 0.5);
          on = dx * dx + dy * dy <= radius * radius + 1e-6;
        } else if (shape == CIRCLE) {
          double dist = Math.sqrt(dx * dx + dy * dy);
          on = Math.abs(dist - Math.min(centre, reachSetting)) <= halfW;
        } else {
          on = Math.abs(ring - Math.min(centre, reachSetting)) < halfW;
        }
        if (on) grid[y * cells + x] = colour;
      }
    }
    return grid;
  }

  /** Lays a colour over every filled cell; its alpha says how strongly. The cell's own alpha stays. */
  static void overlay(int[] grid, int colour) {
    float k = (colour >>> 24) / 255F;
    int r = colour >> 16 & 255, g = colour >> 8 & 255, b = colour & 255;
    for (int i = 0; i < grid.length; i++) {
      int c = grid[i];
      if ((c >>> 24) == 0) continue;
      int cr = Math.round((c >> 16 & 255) + (r - (c >> 16 & 255)) * k);
      int cg = Math.round((c >> 8 & 255) + (g - (c >> 8 & 255)) * k);
      int cb = Math.round((c & 255) + (b - (c & 255)) * k);
      grid[i] = c & 0xFF000000 | cr << 16 | cg << 8 | cb;
    }
  }

  /**
   * An outline {@code radius} pixels wide around the covered pixels, never on top of them: each pixel takes the
   * strongest cover within the radius, less its own cover.
   */
  static int[] outline(float[] cover, int side, int radius, int colour) {
    float[] rows = new float[cover.length];
    for (int y = 0; y < side; y++) {
      for (int x = 0; x < side; x++) {
        float best = 0F;
        int from = Math.max(0, x - radius), to = Math.min(side - 1, x + radius);
        for (int i = from; i <= to; i++) best = Math.max(best, cover[y * side + i]);
        rows[y * side + x] = best;
      }
    }
    int[] out = new int[cover.length];
    float alpha = (colour >>> 24) / 255F;
    int rgb = colour & 0xFFFFFF;
    for (int y = 0; y < side; y++) {
      for (int x = 0; x < side; x++) {
        float best = 0F;
        int from = Math.max(0, y - radius), to = Math.min(side - 1, y + radius);
        for (int j = from; j <= to; j++) best = Math.max(best, rows[j * side + x]);
        int i = y * side + x;
        float a = alpha * best * (1F - cover[i]);
        if (a > 0F) out[i] = Math.round(a * 255F) << 24 | rgb;
      }
    }
    return out;
  }
}
