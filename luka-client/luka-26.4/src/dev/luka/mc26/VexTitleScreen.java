package dev.luka.mc26;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * Unified Apple Liquid Glass Vex Title Screen for Minecraft 26.4 (matches 1.8.9 1:1).
 */
public final class VexTitleScreen extends Screen {
  private final List<Zone> zones = new ArrayList<>();
  private boolean seasonMenuOpen;
  private double lastMouseX, lastMouseY;

  private record Zone(int x, int y, int w, int h, Runnable action) {
    boolean contains(double mx, double my) { return mx >= x && mx <= x + w && my >= y && my <= y + h; }
  }

  public VexTitleScreen() {
    super(Component.literal("Vex"));
    VexMenuScene.INSTANCE.reloadFromDisk();
  }

  @Override
  public boolean shouldCloseOnEsc() { return false; }

  @Override
  public void extractRenderState(GuiGraphicsExtractor g) {
    zones.clear();
    if (minecraft != null && minecraft.mouseHandler != null && minecraft.getWindow() != null) {
      lastMouseX = minecraft.mouseHandler.getScaledXPos(minecraft.getWindow());
      lastMouseY = minecraft.mouseHandler.getScaledYPos(minecraft.getWindow());
    }

    VexMenuScene scene = VexMenuScene.INSTANCE;
    VexMenuScene.Season s = scene.season();
    scene.render(g, minecraft, width, height, true, false);

    // Subtle translucent top bar
    g.fill(0, 0, width, 32, 0x420A0E18);
    g.fill(0, 32, width, 33, 0x33FFFFFF);

    // Top-left: minimalist V logo + VEX
    g.blit(VexMenuScene.LOGO_TEX, 8, 30, 5, 27, 0f, 1f, 0f, 1f);
    g.text(font, LukaText.bold("VEX"), 35, 12, 0xFFFFFFFF, true);

    // Top bar text buttons: OPTIONS | MODS
    int tx = 80;
    tx = drawTopTab(g, tx, "OPTIONS",
        () -> minecraft.gui.setScreen(new OptionsScreen(this, minecraft.options)));
    drawTopTab(g, tx, "MODS",
        () -> minecraft.gui.setScreen(new LukaMenuScreen()));

    // Top-right: Liquid Glass Quit button
    int qx = width - 28, qy = 6, qw = 20, qh = 20;
    boolean overQuit = inRect(lastMouseX, lastMouseY, qx, qy, qw, qh);
    drawLiquidGlass(g, qx, qy, qw, qh, overQuit, overQuit ? 0x88EF4444 : 0x2EFFFFFF);
    Component qTxt = LukaText.bold("X");
    g.text(font, qTxt, qx + (qw - font.width(qTxt)) / 2, qy + 6, 0xFFFFFFFF, true);
    zones.add(new Zone(qx, qy, qw, qh, () -> minecraft.stop()));

    // Top-right: Liquid Glass 4-Season switcher pill
    String sLbl = s.label + "  \u25BE";
    int sw = Math.max(72, font.width(LukaText.bold(sLbl)) + 24);
    int sx = qx - 8 - sw, sy = 6, sh = 20;
    boolean sHover = inRect(lastMouseX, lastMouseY, sx, sy, sw, sh);
    drawLiquidGlass(g, sx, sy, sw, sh, sHover || seasonMenuOpen, 0x32FFFFFF);
    g.fill(sx + 7, sy + 7, sx + 13, sy + 13, s.accent);
    g.text(font, LukaText.bold(sLbl), sx + 18, sy + 6, 0xFFFFFFFF, true);
    zones.add(new Zone(sx, sy, sw, sh, () -> seasonMenuOpen = !seasonMenuOpen));

    // Top-right: Username
    if (minecraft != null && minecraft.getUser() != null) {
      String user = minecraft.getUser().getName();
      Component uc = LukaText.ui(user);
      int uw = font.width(uc);
      if (tx + 60 < sx - 12 - uw) {
        g.text(font, uc, sx - 12 - uw, 12, 0xE8FFFFFF, true);
      }
    }

    // Centered Apple Liquid Glass card (matches 1.8.9 1:1)
    int bw = Math.min(184, Math.max(136, width - 80));
    int bx = width / 2 - bw / 2;
    int btn1Y = height / 2 + 8;
    int btn2Y = height / 2 + 40;
    int btnH = 24;
    int cardX0 = bx - 18, cardX1 = bx + bw + 18;
    int cardY0 = height / 2 - 80, cardY1 = btn2Y + btnH + 18;
    drawLiquidGlass(g, cardX0, cardY0, cardX1 - cardX0, cardY1 - cardY0, false, 0x26FFFFFF);

    // Centered minimalist V logo inside the card
    int logoSz = 56;
    int lx = width / 2 - logoSz / 2, ly = height / 2 - logoSz / 2 - 38;
    g.blit(VexMenuScene.LOGO_TEX, lx, lx + logoSz, ly, ly + logoSz, 0f, 1f, 0f, 1f);

    // Stacked Liquid Glass SINGLEPLAYER & MULTIPLAYER buttons
    drawGlassBtn(g, bx, btn1Y, bw, btnH, "SINGLEPLAYER",
        () -> minecraft.gui.setScreen(new SelectWorldScreen(this)));
    drawGlassBtn(g, bx, btn2Y, bw, btnH, "MULTIPLAYER",
        () -> minecraft.gui.setScreen(new JoinMultiplayerScreen(this)));

    // Clean bottom footer
    String leftFoot = "Vex 26.4  \u2022  " + s.label;
    g.text(font, LukaText.ui(leftFoot), 6, height - 14, 0xD8FFFFFF, true);
    String legal = "Not affiliated with Mojang or Microsoft.";
    Component lc = LukaText.ui(legal);
    g.text(font, lc, width - font.width(lc) - 6, height - 14, 0xC8FFFFFF, true);

    // Liquid Glass 4-Season dropdown popover
    if (seasonMenuOpen) {
      int dw = 96, dh = 10 + VexMenuScene.Season.values().length * 20;
      int dx = sx + sw - dw, dy = sy + sh + 5;
      drawLiquidGlass(g, dx, dy, dw, dh, false, 0x48141A28);
      int ry = dy + 5;
      for (VexMenuScene.Season opt : VexMenuScene.Season.values()) {
        boolean sel = opt == s;
        boolean ov = inRect(lastMouseX, lastMouseY, dx + 4, ry, dw - 8, 18);
        if (sel || ov) {
          drawLiquidGlass(g, dx + 4, ry, dw - 8, 18, sel, 0x38FFFFFF);
        }
        g.fill(dx + 10, ry + 6, dx + 16, ry + 12, opt.accent);
        g.text(font, sel ? LukaText.bold(opt.label) : LukaText.ui(opt.label), dx + 22, ry + 5, 0xFFFFFFFF, true);
        zones.add(new Zone(dx + 4, ry, dw - 8, 18, () -> { scene.setSeason(opt); seasonMenuOpen = false; }));
        ry += 20;
      }
    }
  }

  /** Apple Liquid Glass surface: soft outer drop shadow + luminous translucent fill + upper sheen + crisp specular top rim. */
  private static void drawLiquidGlass(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean hover, int baseFill) {
    g.fill(x - 1, y + 2, x + w + 1, y + h + 3, 0x24000000);
    g.fill(x, y + 1, x + w, y + h + 2, 0x18000000);
    g.fill(x, y, x + w, y + h, hover ? 0x48FFFFFF : baseFill);
    int sheenH = Math.max(4, h / 2);
    g.fill(x + 1, y + 1, x + w - 1, y + sheenH, hover ? 0x30FFFFFF : 0x1EFFFFFF);
    g.outline(x, y, w, h, hover ? 0xCCFFFFFF : 0x70FFFFFF);
    g.fill(x + 2, y + 1, x + w - 2, y + 2, hover ? 0xF0FFFFFF : 0xB8FFFFFF);
    g.fill(x + 2, y + h - 2, x + w - 2, y + h - 1, 0x22000000);
  }

  private int drawTopTab(GuiGraphicsExtractor g, int x, String label, Runnable action) {
    Component c = LukaText.bold(label);
    int w = font.width(c) + 14;
    boolean over = inRect(lastMouseX, lastMouseY, x, 6, w, 20);
    if (over) drawLiquidGlass(g, x, 6, w, 20, true, 0x2EFFFFFF);
    g.text(font, c, x + 7, 12, 0xFFFFFFFF, true);
    zones.add(new Zone(x, 6, w, 20, action));
    return x + w + 4;
  }

  private void drawGlassBtn(GuiGraphicsExtractor g, int x, int y, int w, int h, String label, Runnable action) {
    boolean over = inRect(lastMouseX, lastMouseY, x, y, w, h);
    drawLiquidGlass(g, x, y, w, h, over, 0x30FFFFFF);
    Component c = LukaText.bold(label);
    g.text(font, c, x + (w - font.width(c)) / 2, y + (h - 8) / 2, 0xFFFFFFFF, true);
    zones.add(new Zone(x, y, w, h, action));
  }

  private static boolean inRect(double mx, double my, int x, int y, int w, int h) {
    return mx >= x && mx <= x + w && my >= y && my <= y + h;
  }

  @Override
  public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
    if (event.button() == 0) {
      for (int i = zones.size() - 1; i >= 0; i--) {
        if (zones.get(i).contains(event.x(), event.y())) {
          zones.get(i).action.run();
          return true;
        }
      }
      seasonMenuOpen = false;
      VexMenuScene.INSTANCE.startDrag(event.x(), event.y());
      return true;
    }
    return super.mouseClicked(event, doubleClick);
  }

  @Override
  public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
    if (VexMenuScene.INSTANCE.isDragging()) {
      VexMenuScene.INSTANCE.updateDrag(event.x(), event.y());
      return true;
    }
    return super.mouseDragged(event, dx, dy);
  }

  @Override
  public boolean mouseReleased(MouseButtonEvent event) {
    if (VexMenuScene.INSTANCE.isDragging()) {
      VexMenuScene.INSTANCE.endDrag(event.x());
      return true;
    }
    return super.mouseReleased(event);
  }
}
