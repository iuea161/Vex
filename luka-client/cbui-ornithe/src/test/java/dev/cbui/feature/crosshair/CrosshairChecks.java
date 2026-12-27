package dev.cbui.feature.crosshair;

public final class CrosshairChecks {
  private CrosshairChecks() {}

  public static void run() {
    // Odd width 1 cross on 9x9 grid: centre pixel (4,4) must be filled, corners empty
    int[] oddCross = CrosshairShapes.grid(CrosshairShapes.CROSS, 9, 3, 1, 0, false, 0xFFFFFFFF);
    check(oddCross[4 * 9 + 4] == 0xFFFFFFFF, "odd cross centre filled");
    check(oddCross[0] == 0, "odd cross corner empty");

    // Even width 2 cross on 10x10 grid: 2x2 centre block (4..5, 4..5) must be symmetric and filled
    int[] evenCross = CrosshairShapes.grid(CrosshairShapes.CROSS, 10, 3, 2, 0, false, 0xFFFFFFFF);
    check(evenCross[4 * 10 + 4] == 0xFFFFFFFF && evenCross[4 * 10 + 5] == 0xFFFFFFFF
        && evenCross[5 * 10 + 4] == 0xFFFFFFFF && evenCross[5 * 10 + 5] == 0xFFFFFFFF,
        "even cross 2x2 centre symmetric");
    check(evenCross[3 * 10 + 3] == 0 && evenCross[6 * 10 + 6] == 0, "even cross thickness stays 2px");

    // Width 2 and width 3 must produce distinct pixel counts (fixes old even-width bug)
    int[] w2 = CrosshairShapes.grid(CrosshairShapes.CROSS, 16, 4, 2, 0, false, 0xFFFFFFFF);
    int[] w3 = CrosshairShapes.grid(CrosshairShapes.CROSS, 15, 4, 3, 0, false, 0xFFFFFFFF);
    check(count(w2) != count(w3), "width 2 and width 3 differ");

    // Gap removes centre, keepMiddle restores centre dot
    int[] gapped = CrosshairShapes.grid(CrosshairShapes.CROSS, 15, 4, 1, 2, false, 0xFFFFFFFF);
    check(gapped[7 * 15 + 7] == 0, "gap leaves centre empty");
    int[] withDot = CrosshairShapes.grid(CrosshairShapes.CROSS, 15, 4, 1, 2, true, 0xFFFFFFFF);
    check(withDot[7 * 15 + 7] == 0xFFFFFFFF, "keepMiddle fills centre dot");

    // T-Shape removes top arm (y < centre) while keeping left, right and bottom arms
    int[] tShape = CrosshairShapes.grid(CrosshairShapes.T_SHAPE, 15, 4, 1, 0, false, 0xFFFFFFFF);
    check(tShape[4 * 15 + 7] == 0, "T-shape has no top arm");
    check(tShape[10 * 15 + 7] == 0xFFFFFFFF, "T-shape has bottom arm");
    check(tShape[7 * 15 + 4] == 0xFFFFFFFF && tShape[7 * 15 + 10] == 0xFFFFFFFF, "T-shape has horizontal arms");
  }

  private static int count(int[] grid) {
    int n = 0;
    for (int px : grid) if (px != 0) n++;
    return n;
  }

  private static void check(boolean ok, String msg) {
    if (!ok) throw new AssertionError("CrosshairChecks failed: " + msg);
  }
}
