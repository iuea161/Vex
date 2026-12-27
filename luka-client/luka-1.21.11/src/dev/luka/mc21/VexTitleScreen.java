package dev.luka.mc21;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.class_10799;
import net.minecraft.class_11909;
import net.minecraft.class_2561;
import net.minecraft.class_332;
import net.minecraft.class_429;
import net.minecraft.class_437;
import net.minecraft.class_500;
import net.minecraft.class_526;

/**
 * Unified Apple Liquid Glass Vex Title Screen for Minecraft 1.21.11 (matches 1.8.9 1:1).
 */
public final class VexTitleScreen extends class_437 {
  private final List<Zone> zones = new ArrayList<>();
  private boolean seasonMenuOpen;

  private record Zone(int x, int y, int w, int h, Runnable action) {
    boolean contains(double mx, double my) { return mx >= x && mx <= x + w && my >= y && my <= y + h; }
  }

  public VexTitleScreen() {
    super(class_2561.method_43470("Vex"));
    VexMenuScene.INSTANCE.reloadFromDisk();
  }

  @Override
  public boolean method_25422() { return false; }

  @Override
  public void method_25394(class_332 g, int mouseX, int mouseY, float delta) {
    zones.clear();
    VexMenuScene scene = VexMenuScene.INSTANCE;
    VexMenuScene.Season s = scene.season();
    scene.render(g, field_22787, field_22789, field_22790, true, false);

    // Subtle translucent top bar
    g.method_25294(0, 0, field_22789, 32, 0x420A0E18);
    g.method_25294(0, 32, field_22789, 33, 0x33FFFFFF);

    // Top-left: minimalist V logo + VEX
    g.method_25290(class_10799.field_56883, VexMenuScene.LOGO_TEX, 8, 5, 0f, 0f, 22, 22, 22, 22);
    g.method_51439(field_22793, LukaText.bold("VEX"), 35, 12, 0xFFFFFFFF, true);

    // Top bar text buttons: OPTIONS | MODS
    int tx = 80;
    tx = drawTopTab(g, mouseX, mouseY, tx, "OPTIONS",
        () -> field_22787.method_1507(new class_429(this, field_22787.field_1690)));
    drawTopTab(g, mouseX, mouseY, tx, "MODS",
        () -> field_22787.method_1507(new LukaMenuScreen()));

    // Top-right: Liquid Glass Quit button
    int qx = field_22789 - 28, qy = 6, qw = 20, qh = 20;
    boolean overQuit = inRect(mouseX, mouseY, qx, qy, qw, qh);
    drawLiquidGlass(g, qx, qy, qw, qh, overQuit, overQuit ? 0x88EF4444 : 0x2EFFFFFF);
    class_2561 qTxt = LukaText.bold("X");
    g.method_51439(field_22793, qTxt, qx + (qw - field_22793.method_27525(qTxt)) / 2, qy + 6, 0xFFFFFFFF, true);
    zones.add(new Zone(qx, qy, qw, qh, () -> field_22787.method_1592()));

    // Top-right: Liquid Glass 4-Season switcher pill
    String sLbl = s.label + "  \u25BE";
    int sw = Math.max(72, field_22793.method_27525(LukaText.bold(sLbl)) + 24);
    int sx = qx - 8 - sw, sy = 6, sh = 20;
    boolean sHover = inRect(mouseX, mouseY, sx, sy, sw, sh);
    drawLiquidGlass(g, sx, sy, sw, sh, sHover || seasonMenuOpen, 0x32FFFFFF);
    g.method_25294(sx + 7, sy + 7, sx + 13, sy + 13, s.accent);
    g.method_51439(field_22793, LukaText.bold(sLbl), sx + 18, sy + 6, 0xFFFFFFFF, true);
    zones.add(new Zone(sx, sy, sw, sh, () -> seasonMenuOpen = !seasonMenuOpen));

    // Top-right: Username
    if (field_22787 != null && field_22787.method_1548() != null) {
      String user = field_22787.method_1548().method_1676();
      class_2561 uc = LukaText.ui(user);
      int uw = field_22793.method_27525(uc);
      if (tx + 60 < sx - 12 - uw) {
        g.method_51439(field_22793, uc, sx - 12 - uw, 12, 0xE8FFFFFF, true);
      }
    }

    // Centered Apple Liquid Glass card (matches 1.8.9 1:1)
    int bw = Math.min(184, Math.max(136, field_22789 - 80));
    int bx = field_22789 / 2 - bw / 2;
    int btn1Y = field_22790 / 2 + 8;
    int btn2Y = field_22790 / 2 + 40;
    int btnH = 24;
    int cardX0 = bx - 18, cardX1 = bx + bw + 18;
    int cardY0 = field_22790 / 2 - 80, cardY1 = btn2Y + btnH + 18;
    drawLiquidGlass(g, cardX0, cardY0, cardX1 - cardX0, cardY1 - cardY0, false, 0x26FFFFFF);

    // Centered minimalist V logo inside the card
    int logoSz = 56;
    g.method_25290(class_10799.field_56883, VexMenuScene.LOGO_TEX,
        field_22789 / 2 - logoSz / 2, field_22790 / 2 - logoSz / 2 - 38, 0f, 0f, logoSz, logoSz, logoSz, logoSz);

    // Stacked Liquid Glass SINGLEPLAYER & MULTIPLAYER buttons
    drawGlassBtn(g, mouseX, mouseY, bx, btn1Y, bw, btnH, "SINGLEPLAYER",
        () -> field_22787.method_1507(new class_526(this)));
    drawGlassBtn(g, mouseX, mouseY, bx, btn2Y, bw, btnH, "MULTIPLAYER",
        () -> field_22787.method_1507(new class_500(this)));

    // Clean bottom footer
    String leftFoot = "Vex 1.21.11  \u2022  " + s.label;
    g.method_51439(field_22793, LukaText.ui(leftFoot), 6, field_22790 - 14, 0xD8FFFFFF, true);
    String legal = "Not affiliated with Mojang or Microsoft.";
    class_2561 lc = LukaText.ui(legal);
    g.method_51439(field_22793, lc, field_22789 - field_22793.method_27525(lc) - 6, field_22790 - 14, 0xC8FFFFFF, true);

    // Liquid Glass 4-Season dropdown popover
    if (seasonMenuOpen) {
      int dw = 96, dh = 10 + VexMenuScene.Season.values().length * 20;
      int dx = sx + sw - dw, dy = sy + sh + 5;
      drawLiquidGlass(g, dx, dy, dw, dh, false, 0x48141A28);
      int ry = dy + 5;
      for (VexMenuScene.Season opt : VexMenuScene.Season.values()) {
        boolean sel = opt == s;
        boolean ov = inRect(mouseX, mouseY, dx + 4, ry, dw - 8, 18);
        if (sel || ov) {
          drawLiquidGlass(g, dx + 4, ry, dw - 8, 18, sel, 0x38FFFFFF);
        }
        g.method_25294(dx + 10, ry + 6, dx + 16, ry + 12, opt.accent);
        g.method_51439(field_22793, sel ? LukaText.bold(opt.label) : LukaText.ui(opt.label), dx + 22, ry + 5, 0xFFFFFFFF, true);
        zones.add(new Zone(dx + 4, ry, dw - 8, 18, () -> { scene.setSeason(opt); seasonMenuOpen = false; }));
        ry += 20;
      }
    }
  }

  /** Apple Liquid Glass surface: soft outer drop shadow + luminous translucent fill + upper sheen + crisp specular top rim. */
  private static void drawLiquidGlass(class_332 g, int x, int y, int w, int h, boolean hover, int baseFill) {
    // 1. Soft diffused drop shadow
    g.method_25294(x - 1, y + 2, x + w + 1, y + h + 3, 0x24000000);
    g.method_25294(x, y + 1, x + w, y + h + 2, 0x18000000);
    // 2. Luminous translucent glass fill
    g.method_25294(x, y, x + w, y + h, hover ? 0x48FFFFFF : baseFill);
    // 3. Upper specular light sheen
    int sheenH = Math.max(4, h / 2);
    g.method_25294(x + 1, y + 1, x + w - 1, y + sheenH, hover ? 0x30FFFFFF : 0x1EFFFFFF);
    // 4. Crisp 1px luminous outer hairline
    g.method_73198(x, y, w, h, hover ? 0xCCFFFFFF : 0x70FFFFFF);
    // 5. Bright Apple Liquid Glass specular top rim + subtle dark bottom inner rim
    g.method_25294(x + 2, y + 1, x + w - 2, y + 2, hover ? 0xF0FFFFFF : 0xB8FFFFFF);
    g.method_25294(x + 2, y + h - 2, x + w - 2, y + h - 1, 0x22000000);
  }

  private int drawTopTab(class_332 g, int mx, int my, int x, String label, Runnable action) {
    class_2561 c = LukaText.bold(label);
    int w = field_22793.method_27525(c) + 14;
    boolean over = inRect(mx, my, x, 6, w, 20);
    if (over) drawLiquidGlass(g, x, 6, w, 20, true, 0x2EFFFFFF);
    g.method_51439(field_22793, c, x + 7, 12, 0xFFFFFFFF, true);
    zones.add(new Zone(x, 6, w, 20, action));
    return x + w + 4;
  }

  private void drawGlassBtn(class_332 g, int mx, int my, int x, int y, int w, int h, String label, Runnable action) {
    boolean over = inRect(mx, my, x, y, w, h);
    drawLiquidGlass(g, x, y, w, h, over, 0x30FFFFFF);
    class_2561 c = LukaText.bold(label);
    g.method_51439(field_22793, c, x + (w - field_22793.method_27525(c)) / 2, y + (h - 8) / 2, 0xFFFFFFFF, true);
    zones.add(new Zone(x, y, w, h, action));
  }

  private static boolean inRect(double mx, double my, int x, int y, int w, int h) {
    return mx >= x && mx <= x + w && my >= y && my <= y + h;
  }

  @Override
  public boolean method_25402(class_11909 click, boolean doubleClick) {
    if (click.method_74245() == 0) {
      double mx = click.comp_4798(), my = click.comp_4799();
      for (int i = zones.size() - 1; i >= 0; i--) {
        if (zones.get(i).contains(mx, my)) {
          zones.get(i).action.run();
          return true;
        }
      }
      seasonMenuOpen = false;
      VexMenuScene.INSTANCE.startDrag(mx, my);
      return true;
    }
    return super.method_25402(click, doubleClick);
  }

  @Override
  public boolean method_25403(class_11909 click, double dx, double dy) {
    if (VexMenuScene.INSTANCE.isDragging()) {
      VexMenuScene.INSTANCE.updateDrag(click.comp_4798(), click.comp_4799());
      return true;
    }
    return super.method_25403(click, dx, dy);
  }

  @Override
  public boolean method_25406(class_11909 click) {
    if (VexMenuScene.INSTANCE.isDragging()) {
      VexMenuScene.INSTANCE.endDrag(click.comp_4798());
      return true;
    }
    return super.method_25406(click);
  }
}
