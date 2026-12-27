package dev.luka.mc21;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import net.minecraft.class_11909;
import net.minecraft.class_2561;
import net.minecraft.class_332;
import net.minecraft.class_437;

/** Drag-and-drop HUD position editor with exact, dynamic per-widget hitboxes (1.21.11). */
public final class LukaHudEditorScreen extends class_437 {
  private final class_437 parent;
  private final List<Box> boxes = new ArrayList<>();
  private Box dragging;
  private int dragOffX, dragOffY;

  private static final class Box {
    final String id;
    final IntSupplier gx, gy;
    final IntConsumer sx, sy;
    final int w, h;
    Box(String id, IntSupplier gx, IntConsumer sx, IntSupplier gy, IntConsumer sy, int w, int h) {
      this.id = id; this.gx = gx; this.sx = sx; this.gy = gy; this.sy = sy; this.w = w; this.h = h;
    }
    boolean hit(double mx, double my) {
      int x = gx.getAsInt(), y = gy.getAsInt();
      return mx >= x && mx <= x + w && my >= y && my <= y + h;
    }
  }

  public LukaHudEditorScreen(class_437 parent) {
    super(class_2561.method_43470("Luka HUD Editor"));
    this.parent = parent;
  }

  @Override
  public boolean method_25421() { return false; }

  private void rebuildBoxes() {
    boxes.clear();
    LukaConfig c = LukaConfig.INSTANCE;
    addBox(c.hudFps, "fps", () -> c.fpsX, v -> c.fpsX = v, () -> c.fpsY, v -> c.fpsY = v, 40, 15);
    addBox(c.hudCps, "cps", () -> c.cpsX, v -> c.cpsX = v, () -> c.cpsY, v -> c.cpsY = v, 48, 15);
    addBox(c.hudPing, "ping", () -> c.pingX, v -> c.pingX = v, () -> c.pingY, v -> c.pingY = v, 38, 15);
    addBox(c.hudCoords, "coords", () -> c.coordsX, v -> c.coordsX = v, () -> c.coordsY, v -> c.coordsY = v, 86, 30);
    addBox(c.hudAngle, "angle", () -> c.angleX, v -> c.angleX = v, () -> c.angleY, v -> c.angleY = v, 76, 15);
    addBox(c.hudSpeed, "speed", () -> c.speedX, v -> c.speedX = v, () -> c.speedY, v -> c.speedY = v, 54, 15);
    addBox(c.hudClock, "clock", () -> c.clockX, v -> c.clockX = v, () -> c.clockY, v -> c.clockY = v, 44, 15);
    addBox(c.hudServer, "server", () -> c.serverX, v -> c.serverX = v, () -> c.serverY, v -> c.serverY = v, 72, 15);
    addBox(c.hudMemory, "mem", () -> c.memX, v -> c.memX = v, () -> c.memY, v -> c.memY = v, 48, 15);
    addBox(c.hudSession, "session", () -> c.sessionX, v -> c.sessionX = v, () -> c.sessionY, v -> c.sessionY = v, 70, 15);
    addBox(c.hudDay, "day", () -> c.dayX, v -> c.dayX = v, () -> c.dayY, v -> c.dayY = v, 64, 15);
    addBox(c.hudPvpCounters, "counters", () -> c.countersX, v -> c.countersX = v, () -> c.countersY, v -> c.countersY = v, 102, 22);
    addBox(c.hudPotions, "potions", () -> c.potionsX, v -> c.potionsX = v, () -> c.potionsY, v -> c.potionsY = v, 96, 28);
    addBox(c.hudArmor, "armor",
        () -> c.armorX >= 0 ? c.armorX : (field_22789 - LukaHudRenderer.boundW("armor", 56) - 2), v -> c.armorX = v,
        () -> c.armorY >= 0 ? c.armorY : (field_22790 / 2 - 40), v -> c.armorY = v, 56, 78);
    addBox(c.hudKeystrokes, "keystrokes",
        () -> c.keystrokesX >= 0 ? c.keystrokesX : (field_22789 - LukaHudRenderer.boundW("keystrokes", 70) - 8), v -> c.keystrokesX = v,
        () -> c.keystrokesY >= 0 ? c.keystrokesY : 8, v -> c.keystrokesY = v, 70, 82);
    addBox(c.hudTarget, "target",
        () -> c.targetX >= 0 ? c.targetX : ((field_22789 - LukaHudRenderer.boundW("target", 112)) / 2), v -> c.targetX = v,
        () -> c.targetY >= 0 ? c.targetY : 8, v -> c.targetY = v, 112, 26);
    addBox(c.hudReach && c.reachShowHudBox, "reach",
        () -> c.reachX >= 0 ? c.reachX : ((field_22789 - LukaHudRenderer.boundW("reach", 96)) / 2), v -> c.reachX = v,
        () -> c.reachY >= 0 ? c.reachY : (field_22790 / 2 + 18), v -> c.reachY = v, 96, 15);
    addBox(c.hudCrit && c.critShowBox, "crit",
        () -> c.critX >= 0 ? c.critX : ((field_22789 - LukaHudRenderer.boundW("crit", 72)) / 2), v -> c.critX = v,
        () -> c.critY >= 0 ? c.critY : (field_22790 / 2 + 36), v -> c.critY = v, 72, 15);
  }

  private void addBox(boolean enabled, String id, IntSupplier gx, IntConsumer sx, IntSupplier gy, IntConsumer sy, int defW, int defH) {
    if (!enabled) return;
    boxes.add(new Box(id, gx, sx, gy, sy, LukaHudRenderer.boundW(id, defW), LukaHudRenderer.boundH(id, defH)));
  }

  @Override
  public void method_25394(class_332 g, int mouseX, int mouseY, float delta) {
    g.method_25294(0, 0, field_22789, field_22790, 0x6608060D);
    LukaHudRenderer.renderAll(g, field_22787, true);
    rebuildBoxes();

    for (Box b : boxes) {
      int x = b.gx.getAsInt(), y = b.gy.getAsInt();
      boolean active = dragging != null && dragging.id.equals(b.id);
      g.method_73198(x - 1, y - 1, b.w + 2, b.h + 2, active ? 0xFFFFFFFF : 0xFFC77DFF);
    }

    int cx = field_22789 / 2, by = field_22790 - 34;
    g.method_25294(cx - 110, by, cx - 10, by + 22, 0xFF7B2CBF);
    g.method_73198(cx - 110, by, 100, 22, 0xFFC77DFF);
    drawCentered(g, LukaText.bold("DONE"), cx - 60, by + 7, 0xFFFFFFFF);

    g.method_25294(cx + 10, by, cx + 110, by + 22, 0xFF261C38);
    g.method_73198(cx + 10, by, 100, 22, 0xFF5A4482);
    drawCentered(g, LukaText.bold("RESET"), cx + 60, by + 7, 0xFFFFFFFF);
    drawCentered(g, LukaText.ui("Drag any HUD widget with left mouse button"), cx, by - 14, 0xFFE6D8FF);
  }

  private void drawCentered(class_332 g, class_2561 comp, int cx, int y, int col) {
    g.method_51439(field_22793, comp, cx - field_22793.method_27525(comp) / 2, y, col, false);
  }

  @Override
  public boolean method_25402(class_11909 click, boolean doubleClick) {
    double mx = click.comp_4798(), my = click.comp_4799();
    int cx = field_22789 / 2, by = field_22790 - 34;
    if (mx >= cx - 110 && mx <= cx - 10 && my >= by && my <= by + 22) {
      LukaConfig.save();
      field_22787.method_1507(parent);
      return true;
    }
    if (mx >= cx + 10 && mx <= cx + 110 && my >= by && my <= by + 22) {
      LukaConfig.INSTANCE.resetPositions();
      return true;
    }
    rebuildBoxes();
    for (Box b : boxes) {
      if (b.hit(mx, my)) {
        dragging = b;
        dragOffX = (int) mx - b.gx.getAsInt();
        dragOffY = (int) my - b.gy.getAsInt();
        return true;
      }
    }
    return super.method_25402(click, doubleClick);
  }

  @Override
  public boolean method_25403(class_11909 click, double dx, double dy) {
    if (dragging != null) {
      int nx = Math.max(0, Math.min(field_22789 - dragging.w, (int) click.comp_4798() - dragOffX));
      int ny = Math.max(0, Math.min(field_22790 - dragging.h, (int) click.comp_4799() - dragOffY));
      dragging.sx.accept(nx);
      dragging.sy.accept(ny);
      return true;
    }
    return super.method_25403(click, dx, dy);
  }

  @Override
  public boolean method_25406(class_11909 click) {
    if (dragging != null) {
      dragging = null;
      LukaConfig.save();
      return true;
    }
    return super.method_25406(click);
  }

  @Override
  public void method_25419() {
    LukaConfig.save();
    field_22787.method_1507(parent);
  }
}
