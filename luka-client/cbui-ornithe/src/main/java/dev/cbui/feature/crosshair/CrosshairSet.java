package dev.cbui.feature.crosshair;

import dev.cbui.hud.Setting;

/** The settings of one crosshair profile (Default, Ally or Foe). The module creates the rows in menu order. */
final class CrosshairSet {
  static final String IMPORTED = "Imported art";
  static final String[] SHAPES = {"Cross", "T-Shape", "Diagonal cross", "Dot", "Circle", "Box", IMPORTED};
  static final String[] CANVASES = {"Auto", "Small", "Medium", "Large", "Huge"};

  /** 0 = Default, 1 = Ally, 2 = Foe; also the index of the imported art file. */
  final int slot;
  final String title;

  Setting.Toggle on;
  Setting.Choice shape;
  Setting.Color colour;
  Setting.Slider reach;
  Setting.Slider lineWidth;
  Setting.Slider gap;
  Setting.Toggle keepMiddle;
  Setting.Choice canvas;
  Setting.Slider turn;
  Setting.Toggle border;
  Setting.Slider borderWidth;
  Setting.Color borderColour;
  Setting.Toggle invert;
  Setting.Color invertTint;
  Setting.Toggle lowHealth;
  Setting.Slider lowHealthAt;
  Setting.Color lowHealthColour;
  Setting.Toggle bowSpread;
  Setting.Slider spread;
  Setting.Toggle ownSize;
  Setting.Slider size;
  Setting.Toggle exact;
  Setting.Toggle thirdPerson;
  /** Null on versions without spectator mode. */
  Setting.Toggle spectator;

  CrosshairSet(int slot, String title) {
    this.slot = slot;
    this.title = title;
  }

  /** Number of cells along one side of the drawing area of a built-in shape (always large enough for reach + width). */
  int canvasCells() {
    int needed = requiredCells();
    String c = canvas.get();
    if ("Auto".equals(c)) return needed;
    int chosen = "Small".equals(c) ? 7 : "Large".equals(c) ? 31 : "Huge".equals(c) ? 63 : 15;
    int parity = Math.max(1, Math.round(lineWidth.get())) & 1;
    int result = Math.max(chosen, needed);
    if ((result & 1) != parity) result++;
    return Math.min(96, result);
  }

  /** Minimum canvas side that fits the current reach, gap and line width without clipping. */
  int requiredCells() {
    int width = Math.max(1, Math.round(lineWidth.get()));
    int reachVal = Math.max(1, Math.round(reach.get()));
    int gapVal = Math.max(0, Math.round(gap.get()));
    int span = Math.max(reachVal * 2 + width, (gapVal + reachVal) * 2 + width);
    int minSide = Math.max(7, span + 2);
    if ((minSide & 1) != (width & 1)) minSide++;
    return Math.min(96, minSide);
  }

  boolean isCrossFamily() {
    int idx = shapeIndex();
    return idx == CrosshairShapes.CROSS || idx == CrosshairShapes.T_SHAPE || idx == CrosshairShapes.DIAGONAL;
  }

  int shapeIndex() {
    String s = shape.get();
    for (int i = 0; i < SHAPES.length; i++) if (SHAPES[i].equals(s)) return i;
    return 0;
  }
}
