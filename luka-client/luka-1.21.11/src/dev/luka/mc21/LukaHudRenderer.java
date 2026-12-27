package dev.luka.mc21;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.class_1293;
import net.minecraft.class_1294;
import net.minecraft.class_1297;
import net.minecraft.class_1304;
import net.minecraft.class_1309;
import net.minecraft.class_1657;
import net.minecraft.class_1661;
import net.minecraft.class_1799;
import net.minecraft.class_1802;
import net.minecraft.class_2248;
import net.minecraft.class_2338;
import net.minecraft.class_238;
import net.minecraft.class_239;
import net.minecraft.class_243;
import net.minecraft.class_2561;
import net.minecraft.class_2680;
import net.minecraft.class_310;
import net.minecraft.class_327;
import net.minecraft.class_332;
import net.minecraft.class_3965;
import net.minecraft.class_3966;
import net.minecraft.class_640;
import net.minecraft.class_642;
import net.minecraft.class_7923;
import net.minecraft.class_9779;

/** Zero-allocation, fully customizable PvP & Survival HUD renderer for Minecraft 1.21.11. */
public final class LukaHudRenderer {
  private static final DateTimeFormatter CLOCK_FMT_HM = DateTimeFormatter.ofPattern("HH:mm");
  private static final DateTimeFormatter CLOCK_FMT_HMS = DateTimeFormatter.ofPattern("HH:mm:ss");
  private static final int BG_GLASS = 0xB80E0B16;
  private static final int BG_MINIMAL = 0x880E0B16;
  private static final int BORDER_GLASS = 0x44A855F7;
  private static final int ACCENT_BAR = 0xFF9D4EDD;
  private static final int TEXT_VALUE = 0xFFF7F4FF;
  private static final int TEXT_LABEL = 0xFFAFA4C8;
  private static final int TEXT_ACCENT = 0xFFC77DFF;
  private static final int KEY_OFF = 0xA8120E1C;
  private static final int KEY_ON = 0xDD9D4EDD;

  private static class_1799 iconTotem, iconPearl, iconGapple, iconArrow;
  private static final Map<String, int[]> LAST_BOUNDS = new HashMap<>();

  public static int boundW(String id, int fallback) {
    int[] b = LAST_BOUNDS.get(id);
    return b != null && b[0] > 0 ? b[0] : fallback;
  }

  public static int boundH(String id, int fallback) {
    int[] b = LAST_BOUNDS.get(id);
    return b != null && b[1] > 0 ? b[1] : fallback;
  }

  private static void recordBounds(String id, int w, int h) {
    int[] b = LAST_BOUNDS.get(id);
    if (b == null) LAST_BOUNDS.put(id, new int[] { w, h });
    else { b[0] = w; b[1] = h; }
  }

  private static long lastRefreshMs = 0L;
  private static int cachedFps = 0;
  private static int cachedLeftCps = 0, cachedRightCps = 0;
  private static int cachedPing = -1;
  private static String cachedClockHm = "00:00", cachedClockHms = "00:00:00";
  private static String cachedServer = "Singleplayer";
  private static double cachedBps = 0.0;
  private static double lastX, lastZ;
  private static long lastSpeedMs = 0L;
  private static int cachedMemPct = 0;
  private static long cachedMemUsedMb = 0, cachedMemMaxMb = 0;
  private static long cachedDayNum = 0;
  private static String cachedDayTime = "06:00";
  private static int cachedTotems = 0, cachedPearls = 0, cachedGapples = 0, cachedArrows = 0;
  private static final List<PotionRow> cachedPotions = new ArrayList<>();
  private static final class_1304[] ARMOR_SLOTS = {
      class_1304.field_6169, class_1304.field_6174, class_1304.field_6172, class_1304.field_6166
  };

  private record PotionRow(String name, String level, String dur) {}

  private static final long SESSION_START = System.currentTimeMillis();

  private LukaHudRenderer() {}

  public static void render(class_332 g, class_9779 tickCounter) {
    class_310 mc = class_310.method_1551();
    if (mc == null || mc.field_1724 == null || mc.field_1690.field_1842) return;
    if (mc.field_1755 instanceof LukaHudEditorScreen) return;
    renderAll(g, mc, false);
  }

  private static void refreshCacheIfNeeded(class_310 mc) {
    long now = System.currentTimeMillis();
    if (now - lastRefreshMs < 100L) return;
    lastRefreshMs = now;

    LukaConfig cfg = LukaConfig.INSTANCE;
    cachedFps = mc.method_47599();
    if (cfg.hudCps) {
      cachedLeftCps = LukaClient21.leftCps();
      cachedRightCps = LukaClient21.rightCps();
    }
    if (cfg.hudPing) cachedPing = getPing(mc);
    if (cfg.hudClock) {
      LocalTime t = LocalTime.now();
      cachedClockHm = t.format(CLOCK_FMT_HM);
      cachedClockHms = t.format(CLOCK_FMT_HMS);
    }
    if (cfg.hudServer) {
      class_642 sd = mc.method_1558();
      cachedServer = sd != null ? sd.field_3761 : "Singleplayer";
    }
    if (cfg.hudMemory) {
      Runtime rt = Runtime.getRuntime();
      long used = rt.totalMemory() - rt.freeMemory();
      long max = Math.max(1L, rt.maxMemory());
      cachedMemUsedMb = used / (1024L * 1024L);
      cachedMemMaxMb = max / (1024L * 1024L);
      cachedMemPct = (int) Math.min(100L, Math.round(used * 100.0 / max));
    }
    if (cfg.hudDay && mc.field_1687 != null) {
      long ticks = mc.field_1687.method_8532();
      cachedDayNum = Math.max(0L, ticks / 24000L);
      int dayTicks = (int) ((ticks + 6000L) % 24000L);
      int hours = dayTicks / 1000;
      int mins = (dayTicks % 1000) * 60 / 1000;
      cachedDayTime = String.format(Locale.ROOT, "%02d:%02d", hours, mins);
    }
    if (cfg.hudSpeed && mc.field_1724 != null) {
      double px = mc.field_1724.method_23317(), pz = mc.field_1724.method_23321();
      if (lastSpeedMs > 0 && now > lastSpeedMs) {
        double dt = (now - lastSpeedMs) / 1000.0;
        cachedBps = Math.min(99.9, Math.hypot(px - lastX, pz - lastZ) / dt);
      }
      lastX = px; lastZ = pz; lastSpeedMs = now;
    }
    if (cfg.hudPvpCounters && mc.field_1724 != null) {
      int t = 0, p = 0, ga = 0, ar = 0;
      class_1661 inv = mc.field_1724.method_31548();
      int size = inv.method_5439();
      for (int i = 0; i < size; i++) {
        class_1799 st = inv.method_5438(i);
        if (st.method_7960()) continue;
        if (st.method_7909() == class_1802.field_8288) t += st.method_7947();
        else if (st.method_7909() == class_1802.field_8634) p += st.method_7947();
        else if (st.method_7909() == class_1802.field_8463 || st.method_7909() == class_1802.field_8367) ga += st.method_7947();
        else if (st.method_7909() == class_1802.field_8107) ar += st.method_7947();
      }
      class_1799 off = mc.field_1724.method_6118(class_1304.field_6171);
      if (!off.method_7960() && off.method_7909() == class_1802.field_8288) t += off.method_7947();
      cachedTotems = t; cachedPearls = p; cachedGapples = ga; cachedArrows = ar;
    }
    if (cfg.hudPotions && mc.field_1724 != null) {
      cachedPotions.clear();
      Collection<class_1293> effects = mc.field_1724.method_6026();
      for (class_1293 eff : effects) {
        String name = eff.method_5579().comp_349().method_5560().getString();
        int amp = eff.method_5578();
        String lvl = amp > 0 ? toRoman(amp + 1) : "";
        int secs = Math.max(0, eff.method_5584() / 20);
        String dur = eff.method_48559() ? "\u221E" : String.format("%d:%02d", secs / 60, secs % 60);
        cachedPotions.add(new PotionRow(name, lvl, dur));
        if (cachedPotions.size() >= 6) break;
      }
    }
  }

  public static void renderAll(class_332 g, class_310 mc, boolean editorPreview) {
    refreshCacheIfNeeded(mc);
    LukaConfig cfg = LukaConfig.INSTANCE;
    class_327 font = mc.field_1772;
    int sw = g.method_51421(), sh = g.method_51443();
    int style = cfg.hudStyle;

    if (cfg.hudFps) {
      drawCustomizableKV("fps", g, font, cfg.fpsX, cfg.fpsY, "FPS", Integer.toString(cachedFps), cfg.fpsShowLabel, cfg.fpsSuffix, style);
    }
    if (cfg.hudCps) {
      String val = cfg.cpsShowRmb ? (cachedLeftCps + " | " + cachedRightCps) : Integer.toString(cachedLeftCps);
      drawCustomizableKV("cps", g, font, cfg.cpsX, cfg.cpsY, "CPS", val, cfg.cpsShowLabel, cfg.cpsSuffix, style);
    }
    if (cfg.hudPing) {
      String val = cachedPing >= 0 ? (cfg.pingShowUnit ? (cachedPing + " ms") : Integer.toString(cachedPing)) : "SP";
      drawCustomizableKV("ping", g, font, cfg.pingX, cfg.pingY, "PING", val, cfg.pingShowLabel, false, style);
    }
    if (cfg.hudCoords) drawCoords(g, font, mc, cfg, style);
    if (cfg.hudAngle) drawAngle(g, font, mc, cfg, style);
    if (cfg.hudSpeed) {
      String val = String.format(Locale.ROOT, cfg.speedShowUnit ? "%.1f b/s" : "%.1f", cachedBps);
      drawCustomizableKV("speed", g, font, cfg.speedX, cfg.speedY, "SPEED", val, cfg.speedShowLabel, false, style);
    }
    if (cfg.hudClock) {
      String val = cfg.clockShowSeconds ? cachedClockHms : cachedClockHm;
      drawCustomizableKV("clock", g, font, cfg.clockX, cfg.clockY, "TIME", val, cfg.clockShowLabel, false, style);
    }
    if (cfg.hudServer) {
      drawCustomizableKV("server", g, font, cfg.serverX, cfg.serverY, "SERVER", cachedServer, cfg.serverShowLabel, false, style);
    }
    if (cfg.hudMemory) {
      String val = cfg.memShowMb ? (cachedMemUsedMb + "/" + cachedMemMaxMb + " MB") : (cachedMemPct + "%");
      drawCustomizableKV("mem", g, font, cfg.memX, cfg.memY, "RAM", val, cfg.memShowLabel, false, style);
    }
    if (cfg.hudSession) {
      long minutes = (System.currentTimeMillis() - SESSION_START) / 60000L;
      String val = minutes / 60 + (minutes % 60 < 10 ? ":0" : ":") + minutes % 60;
      drawCustomizableKV("session", g, font, cfg.sessionX, cfg.sessionY, "PLAYED", val, cfg.sessionShowLabel, false, style);
    }
    if (cfg.hudDay) {
      String val = cfg.dayShowTime ? (cachedDayNum + "  " + cachedDayTime) : Long.toString(cachedDayNum);
      drawCustomizableKV("day", g, font, cfg.dayX, cfg.dayY, "DAY", val, cfg.dayShowLabel, false, style);
    }
    if (cfg.hudPvpCounters) drawPvpCounters(g, font, cfg, cfg.countersX, cfg.countersY, style, editorPreview);
    if (cfg.hudPotions) drawPotions(g, font, cfg, cfg.potionsX, cfg.potionsY, style, editorPreview);
    if (cfg.hudArmor) {
      int ax = cfg.armorX >= 0 ? cfg.armorX : (sw - boundW("armor", 56) - 2);
      int ay = cfg.armorY >= 0 ? cfg.armorY : (sh / 2 - 40);
      drawArmorHud(g, font, mc, cfg, ax, ay, style, editorPreview);
    }
    if (cfg.hudKeystrokes) {
      int kx = cfg.keystrokesX >= 0 ? cfg.keystrokesX : (sw - boundW("keystrokes", 70) - 8);
      int ky = cfg.keystrokesY >= 0 ? cfg.keystrokesY : 8;
      drawKeystrokes(g, font, mc, cfg, kx, ky);
    }
    if (cfg.hudTarget) drawTargetInfo(g, font, mc, cfg, sw, style, editorPreview);
    if (cfg.hudReach) drawReachIndicator(g, font, mc, cfg, sw, sh, style, editorPreview);
    if (cfg.hudCrit) drawCritIndicator(g, font, mc, cfg, sw, sh, style, editorPreview);
  }

  private static void drawCoords(class_332 g, class_327 font, class_310 mc, LukaConfig cfg, int style) {
    int px = mc.field_1724.method_31477(), py = mc.field_1724.method_31478(), pz = mc.field_1724.method_31479();
    List<String> lines = new ArrayList<>(5);
    if (cfg.coordCompact) {
      StringBuilder sb = new StringBuilder();
      if (cfg.coordShowX) sb.append(cfg.coordShowLabels ? "X " : "").append(px);
      if (cfg.coordShowY) { if (sb.length() > 0) sb.append(cfg.coordShowLabels ? "  " : ", "); sb.append(cfg.coordShowLabels ? "Y " : "").append(py); }
      if (cfg.coordShowZ) { if (sb.length() > 0) sb.append(cfg.coordShowLabels ? "  " : ", "); sb.append(cfg.coordShowLabels ? "Z " : "").append(pz); }
      if (cfg.coordShowDir) { if (sb.length() > 0) sb.append("  "); sb.append('[').append(cardinal(mc.field_1724.method_36454())).append(']'); }
      if (sb.length() == 0) sb.append(px).append(", ").append(py).append(", ").append(pz);
      lines.add(sb.toString());
    } else {
      if (cfg.coordShowX) lines.add((cfg.coordShowLabels ? "X: " : "") + px);
      if (cfg.coordShowY) lines.add((cfg.coordShowLabels ? "Y: " : "") + py);
      if (cfg.coordShowZ) lines.add((cfg.coordShowLabels ? "Z: " : "") + pz);
      if (cfg.coordShowDir) lines.add((cfg.coordShowLabels ? "Dir: " : "") + cardinal(mc.field_1724.method_36454()));
      if (lines.isEmpty()) lines.add(px + ", " + py + ", " + pz);
    }
    if (cfg.coordShowNether) {
      String dim = mc.field_1687 != null ? mc.field_1687.method_27983().method_29177().method_12832() : "overworld";
      lines.add("the_nether".equals(dim) ? ("Overworld: " + (px * 8) + ", " + (pz * 8)) : ("Nether: " + (px / 8) + ", " + (pz / 8)));
    }
    drawMultiCard("coords", g, font, cfg.coordsX, cfg.coordsY, lines, style);
  }

  private static void drawAngle(class_332 g, class_327 font, class_310 mc, LukaConfig cfg, int style) {
    float yaw = mc.field_1724.method_36454() % 360.0f;
    if (yaw > 180.0f) yaw -= 360.0f;
    if (yaw < -180.0f) yaw += 360.0f;
    float pitch = mc.field_1724.method_36455();
    String fmt = cfg.angleShowDecimals ? "%.1f\u00B0" : "%.0f\u00B0";
    StringBuilder sb = new StringBuilder();
    if (cfg.angleShowYaw) sb.append(String.format(Locale.ROOT, fmt, yaw));
    if (cfg.angleShowPitch) { if (sb.length() > 0) sb.append(" / "); sb.append(String.format(Locale.ROOT, fmt, pitch)); }
    if (cfg.angleShowCardinal) { if (sb.length() > 0) sb.append("  "); sb.append('[').append(cardinal(yaw)).append(']'); }
    if (sb.length() == 0) sb.append(String.format(Locale.ROOT, fmt, yaw));
    drawCustomizableKV("angle", g, font, cfg.angleX, cfg.angleY, "ANGLE", sb.toString(), cfg.angleShowLabel, false, style);
  }

  private static void drawCardBackdrop(class_332 g, int x, int y, int w, int h, int style) {
    if (style == 2) return;
    if (style == 1) { g.method_25294(x, y, x + w, y + h, BG_MINIMAL); return; }
    g.method_25294(x, y, x + w, y + h, BG_GLASS);
    g.method_73198(x, y, w, h, BORDER_GLASS);
    g.method_25294(x, y, x + 2, y + h, ACCENT_BAR);
  }

  private static void drawTargetInfo(class_332 g, class_327 font, class_310 mc, LukaConfig cfg, int sw, int style, boolean preview) {
    String title = null;
    String subtitle = null;
    class_1799 icon = class_1799.field_8037;
    float hp = -1f, maxHp = -1f;

    class_239 hit = mc.field_1765;
    if (hit instanceof class_3966 ehr && cfg.targetShowMobs) {
      class_1297 e = ehr.method_17782();
      if (e != null) {
        title = e.method_5476().getString();
        if (e instanceof class_1309 le && cfg.targetShowHealth) {
          hp = Math.max(0f, le.method_6032());
          maxHp = Math.max(1f, le.method_6063());
        }
        if (cfg.targetShowMod) {
          String ns = class_7923.field_41177.method_10221(e.method_5864()).method_12836();
          subtitle = capitalize(ns);
        }
      }
    } else if (hit instanceof class_3965 bhr && hit.method_17783() == class_239.class_240.field_1332 && cfg.targetShowBlocks && mc.field_1687 != null) {
      class_2338 pos = bhr.method_17777();
      class_2680 state = mc.field_1687.method_8320(pos);
      if (!state.method_26215()) {
        class_2248 block = state.method_26204();
        title = block.method_9518().getString();
        if (cfg.targetShowIcon) icon = new class_1799(block.method_8389());
        if (cfg.targetShowMod) {
          String ns = class_7923.field_41175.method_10221(block).method_12836();
          subtitle = capitalize(ns);
        }
      }
    } else if (preview) {
      title = cfg.targetShowMobs && !cfg.targetShowBlocks ? "Zombie" : "Grass Block";
      if (cfg.targetShowMobs && !cfg.targetShowBlocks && cfg.targetShowHealth) { hp = 16f; maxHp = 20f; }
      if (cfg.targetShowBlocks && cfg.targetShowIcon) icon = new class_1799(class_1802.field_8463);
      if (cfg.targetShowMod) subtitle = "Minecraft";
    }

    if (title == null) return;
    boolean hasIcon = cfg.targetShowIcon && !icon.method_7960();
    boolean hasHp = hp >= 0f && maxHp > 0f;
    class_2561 cTitle = LukaText.bold(title);
    class_2561 cHp = hasHp ? LukaText.ui(String.format(Locale.ROOT, "%.1f / %.0f HP", hp, maxHp)) : null;
    class_2561 cSub = subtitle != null ? LukaText.ui(subtitle) : null;

    int padL = (style == 0 ? 8 : 6) + (hasIcon ? 20 : 0);
    int textW = font.method_27525(cTitle);
    if (cHp != null) textW = Math.max(textW, Math.max(82, font.method_27525(cHp)));
    if (cSub != null) textW = Math.max(textW, font.method_27525(cSub));
    int w = padL + textW + 8;
    int h = 6 + font.field_2000 + (hasHp ? 17 : 0) + (cSub != null ? (font.field_2000 + 2) : 0);
    if (hasIcon) h = Math.max(h, 24);
    recordBounds("target", w, h);

    int x = cfg.targetX >= 0 ? cfg.targetX : (sw - w) / 2;
    int y = cfg.targetY >= 0 ? cfg.targetY : 8;
    drawCardBackdrop(g, x, y, w, h, style);
    if (hasIcon) g.method_51427(icon, x + (style == 0 ? 6 : 4), y + (h - 16) / 2);

    int ty = y + (hasHp || cSub != null ? 4 : (h - font.field_2000) / 2);
    g.method_51439(font, cTitle, x + padL, ty, TEXT_VALUE, true);
    ty += font.field_2000 + 2;
    if (hasHp) {
      int barW = Math.max(76, w - padL - 8);
      float frac = Math.max(0f, Math.min(1f, hp / maxHp));
      int col = frac > 0.5f ? 0xFF80ED99 : (frac > 0.25f ? 0xFFFFD166 : 0xFFFF595E);
      g.method_25294(x + padL, ty, x + padL + barW, ty + 4, 0xAA261D38);
      g.method_25294(x + padL, ty, x + padL + Math.round(barW * frac), ty + 4, col);
      g.method_51439(font, cHp, x + padL, ty + 6, col, true);
      ty += 16;
    }
    if (cSub != null) {
      g.method_51439(font, cSub, x + padL, ty, TEXT_ACCENT, false);
    }
  }

  private static void drawReachIndicator(class_332 g, class_327 font, class_310 mc, LukaConfig cfg,
      int sw, int sh, int style, boolean preview) {
    if (!preview && !cfg.reachShowHudBox && !cfg.reachCrosshairDot) return;
    double dist = -1.0;
    if (!preview && mc.field_1687 != null && mc.field_1724 != null) {
      dist = findLookedAtEntityDistance(mc, cfg.reachPlayersOnly, 8.0);
    } else if (preview) {
      dist = 3.42;
    }
    if (dist < 0.0) return;

    boolean inReach = dist <= LukaHitboxRenderer.VANILLA_REACH;
    int valCol = inReach ? 0xFF4ADE80 : (dist <= 4.2 ? 0xFFFFD166 : 0xFFE2D9F3);

    if (!preview && cfg.reachCrosshairDot && inReach) {
      int cx = sw / 2 + 8, cy = sh / 2 - 1;
      g.method_25294(cx - 1, cy - 1, cx + 4, cy + 4, 0xCC0D0A16);
      g.method_25294(cx, cy, cx + 3, cy + 3, 0xFFFF3B4E);
    }

    if (!cfg.reachShowHudBox) return;

    String val;
    if (cfg.reachShowDelta) {
      if (inReach) {
        val = String.format(Locale.ROOT, "%.2f b  HIT!", dist);
      } else {
        val = String.format(Locale.ROOT, "%.2f b  (-%.2f b)", dist, dist - LukaHitboxRenderer.VANILLA_REACH);
      }
    } else {
      val = String.format(Locale.ROOT, "%.2f b", dist);
    }

    class_2561 cLbl = cfg.reachShowLabel ? LukaText.bold("REACH ") : null;
    class_2561 cVal = LukaText.bold(val);
    int padL = style == 0 ? 7 : 5;
    int lw = cLbl != null ? font.method_27525(cLbl) : 0;
    int vw = font.method_27525(cVal);
    int w = padL + lw + vw + 6;
    int h = font.field_2000 + 6;
    recordBounds("reach", w, h);

    int x = cfg.reachX >= 0 ? cfg.reachX : (sw - w) / 2;
    int y = cfg.reachY >= 0 ? cfg.reachY : (sh / 2 + 18);
    drawCardBackdrop(g, x, y, w, h, style);
    if (cLbl != null) g.method_51439(font, cLbl, x + padL, y + 3, TEXT_LABEL, true);
    g.method_51439(font, cVal, x + padL + lw, y + 3, valCol, true);
  }

  private static void drawCritIndicator(class_332 g, class_327 font, class_310 mc, LukaConfig cfg,
      int sw, int sh, int style, boolean preview) {
    boolean canCrit = false;
    boolean sprintingBlock = false;
    if (preview) {
      canCrit = true;
    } else if (mc.field_1724 != null) {
      boolean falling = !mc.field_1724.method_24828()
          && (mc.field_1724.field_6017 > 0.0 || mc.field_1724.method_18798().field_1351 < -0.08);
      boolean envOk = !mc.field_1724.method_6101() && !mc.field_1724.method_5799()
          && !mc.field_1724.method_6059(class_1294.field_5919) && !mc.field_1724.method_5765();
      boolean cdOk = !cfg.critRequireCooldown || mc.field_1724.method_7261(0.5f) > 0.9f;
      boolean targetOk = !cfg.critOnlyOnTarget || findLookedAtEntityDistance(mc, false, 6.0) >= 0.0;
      if (falling && envOk && cdOk && targetOk) {
        if (mc.field_1724.method_5624()) sprintingBlock = true;
        else canCrit = true;
      }
    }

    if (!preview && cfg.critNearCrosshair && canCrit) {
      class_2561 c = LukaText.bold("\u2605 CRIT");
      int cw = font.method_27525(c);
      int cx = sw / 2 - cw / 2;
      int cy = sh / 2 + 10;
      g.method_25294(cx - 4, cy - 2, cx + cw + 4, cy + font.field_2000 + 2, 0xCC1A1205);
      g.method_73198(cx - 4, cy - 2, cw + 8, font.field_2000 + 4, 0xFFFFD166);
      g.method_51439(font, c, cx, cy, 0xFFFFD166, true);
    }

    if (!cfg.critShowBox) return;
    if (!preview && !canCrit && !sprintingBlock) return;

    String status = canCrit ? "READY" : "NO SPRINT";
    int col = canCrit ? 0xFFFFD166 : 0xFFFF595E;
    class_2561 cLbl = LukaText.bold("CRIT ");
    class_2561 cVal = LukaText.bold(status);
    int padL = style == 0 ? 7 : 5;
    int lw = font.method_27525(cLbl), vw = font.method_27525(cVal);
    int w = padL + lw + vw + 6;
    int h = font.field_2000 + 6;
    recordBounds("crit", w, h);

    int x = cfg.critX >= 0 ? cfg.critX : (sw - w) / 2;
    int y = cfg.critY >= 0 ? cfg.critY : (sh / 2 + 36);
    drawCardBackdrop(g, x, y, w, h, style);
    g.method_51439(font, cLbl, x + padL, y + 3, TEXT_LABEL, true);
    g.method_51439(font, cVal, x + padL + lw, y + 3, col, true);
  }

  private static double findLookedAtEntityDistance(class_310 mc, boolean playersOnly, double maxDist) {
    if (mc.field_1687 == null || mc.field_1724 == null) return -1.0;
    class_243 eye = mc.field_1724.method_5836(1.0f);
    class_243 look = mc.field_1724.method_5828(1.0f);
    class_243 end = eye.method_1019(look.method_1021(maxDist));
    double best = Double.MAX_VALUE;
    for (class_1297 e : mc.field_1687.method_18112()) {
      if (e == null || e == mc.field_1724 || !e.method_5805() || e.method_5767()) continue;
      if (playersOnly && !(e instanceof class_1657)) continue;
      if (!playersOnly && !(e instanceof class_1309)) continue;
      class_238 box = e.method_5829().method_1014(0.15);
      if (box.method_992(eye, end).isPresent()) {
        double d = LukaHitboxRenderer.distanceToBox(eye, e.method_5829());
        if (d < best) best = d;
      }
    }
    return best < Double.MAX_VALUE ? best : -1.0;
  }

  private static String capitalize(String s) {
    if (s == null || s.isEmpty()) return "";
    return Character.toUpperCase(s.charAt(0)) + s.substring(1);
  }

  private static void drawCustomizableKV(String id, class_332 g, class_327 font, int x, int y, String label, String value,
      boolean showLabel, boolean suffix, int style) {
    int padL = style == 0 ? 7 : 5;
    int h = font.field_2000 + 6;
    if (!showLabel) {
      class_2561 cVal = LukaText.ui(value);
      int vw = font.method_27525(cVal);
      int w = padL + vw + 6;
      recordBounds(id, w, h);
      drawCardBackdrop(g, x, y, w, h, style);
      g.method_51439(font, cVal, x + padL, y + 3, TEXT_VALUE, true);
      return;
    }
    if (suffix) {
      class_2561 cVal = LukaText.ui(value + " ");
      class_2561 cLabel = LukaText.bold(label);
      int vw = font.method_27525(cVal), lw = font.method_27525(cLabel);
      int w = padL + vw + lw + 6;
      recordBounds(id, w, h);
      drawCardBackdrop(g, x, y, w, h, style);
      g.method_51439(font, cVal, x + padL, y + 3, TEXT_VALUE, true);
      g.method_51439(font, cLabel, x + padL + vw, y + 3, TEXT_LABEL, true);
    } else {
      class_2561 cLabel = LukaText.bold(label + " ");
      class_2561 cVal = LukaText.ui(value);
      int lw = font.method_27525(cLabel), vw = font.method_27525(cVal);
      int w = padL + lw + vw + 6;
      recordBounds(id, w, h);
      drawCardBackdrop(g, x, y, w, h, style);
      g.method_51439(font, cLabel, x + padL, y + 3, TEXT_LABEL, true);
      g.method_51439(font, cVal, x + padL + lw, y + 3, TEXT_VALUE, true);
    }
  }

  private static void drawMultiCard(String id, class_332 g, class_327 font, int x, int y, List<String> lines, int style) {
    int maxW = 0;
    List<class_2561> comps = new ArrayList<>(lines.size());
    for (String l : lines) {
      class_2561 c = LukaText.ui(l);
      comps.add(c);
      maxW = Math.max(maxW, font.method_27525(c));
    }
    int padL = style == 0 ? 7 : 5;
    int w = padL + maxW + 6, h = lines.size() * (font.field_2000 + 2) + 6;
    recordBounds(id, w, h);
    drawCardBackdrop(g, x, y, w, h, style);
    int ty = y + 4;
    for (int i = 0; i < comps.size(); i++) {
      boolean sec = lines.get(i).startsWith("Nether:") || lines.get(i).startsWith("Overworld:");
      g.method_51439(font, comps.get(i), x + padL, ty, sec ? TEXT_ACCENT : TEXT_VALUE, true);
      ty += font.field_2000 + 2;
    }
  }

  private static void drawPotions(class_332 g, class_327 font, LukaConfig cfg, int x, int y, int style, boolean preview) {
    List<String> lines = new ArrayList<>();
    if (cachedPotions.isEmpty()) {
      if (!preview) return;
      lines.add(formatPotion(cfg, "Speed", "II", "2:45"));
      lines.add(formatPotion(cfg, "Strength", "II", "1:20"));
    } else {
      for (PotionRow r : cachedPotions) lines.add(formatPotion(cfg, r.name, r.level, r.dur));
    }
    drawMultiCard("potions", g, font, x, y, lines, style);
  }

  private static String formatPotion(LukaConfig cfg, String name, String lvl, String dur) {
    StringBuilder sb = new StringBuilder();
    if (cfg.potionsShowName) sb.append(name);
    if (cfg.potionsShowLevel && !lvl.isEmpty()) { if (sb.length() > 0) sb.append(' '); sb.append(lvl); }
    if (cfg.potionsShowDuration) { if (sb.length() > 0) sb.append("  "); sb.append(dur); }
    return sb.length() > 0 ? sb.toString() : dur;
  }

  private static void drawPvpCounters(class_332 g, class_327 font, LukaConfig cfg, int x, int y, int style, boolean preview) {
    int slots = (cfg.countersShowTotems ? 1 : 0) + (cfg.countersShowPearls ? 1 : 0)
        + (cfg.countersShowGapples ? 1 : 0) + (cfg.countersShowArrows ? 1 : 0);
    if (slots == 0) return;
    if (!preview && cachedTotems == 0 && cachedPearls == 0 && cachedGapples == 0 && (!cfg.countersShowArrows || cachedArrows == 0)) return;
    if (iconTotem == null) {
      iconTotem = new class_1799(class_1802.field_8288);
      iconPearl = new class_1799(class_1802.field_8634);
      iconGapple = new class_1799(class_1802.field_8463);
      iconArrow = new class_1799(class_1802.field_8107);
    }
    int w = slots * 32 + 8;
    recordBounds("counters", w, 22);
    drawCardBackdrop(g, x, y, w, 22, style);
    int cx = x + 6;
    if (cfg.countersShowTotems) {
      g.method_51427(iconTotem, cx, y + 3);
      g.method_51439(font, LukaText.bold(Integer.toString(cachedTotems)), cx + 17, y + 7, cachedTotems > 0 ? 0xFFFFD166 : 0xFF7B738A, true);
      cx += 32;
    }
    if (cfg.countersShowPearls) {
      g.method_51427(iconPearl, cx, y + 3);
      g.method_51439(font, LukaText.bold(Integer.toString(cachedPearls)), cx + 17, y + 7, cachedPearls > 0 ? 0xFF80ED99 : 0xFF7B738A, true);
      cx += 32;
    }
    if (cfg.countersShowGapples) {
      g.method_51427(iconGapple, cx, y + 3);
      g.method_51439(font, LukaText.bold(Integer.toString(cachedGapples)), cx + 17, y + 7, cachedGapples > 0 ? 0xFFFFE066 : 0xFF7B738A, true);
      cx += 32;
    }
    if (cfg.countersShowArrows) {
      g.method_51427(iconArrow, cx, y + 3);
      g.method_51439(font, LukaText.bold(Integer.toString(cachedArrows)), cx + 17, y + 7, cachedArrows > 0 ? 0xFF90E0EF : 0xFF7B738A, true);
    }
  }

  private static void drawArmorHud(class_332 g, class_327 font, class_310 mc, LukaConfig cfg, int x, int y, int style, boolean preview) {
    int shown = 0;
    for (class_1304 s : ARMOR_SLOTS) if (!mc.field_1724.method_6118(s).method_7960()) shown++;
    if (shown == 0 && !preview) return;
    int cardW = Math.max(26, (cfg.armorShowIcons ? 24 : 8) + (cfg.armorShowPercent ? 32 : 2));
    int cardH = Math.max(1, preview ? 4 : shown) * 18 + 6;
    recordBounds("armor", cardW, cardH);
    drawCardBackdrop(g, x, y, cardW, cardH, style);
    int ry = y + 3;
    for (class_1304 s : ARMOR_SLOTS) {
      class_1799 st = mc.field_1724.method_6118(s);
      if (st.method_7960()) {
        if (preview) { g.method_51439(font, LukaText.ui("--"), x + (cfg.armorShowIcons ? 24 : 8), ry + 4, 0xFF7B738A, true); ry += 18; }
        continue;
      }
      if (cfg.armorShowIcons) g.method_51427(st, x + 5, ry);
      if (cfg.armorShowPercent && st.method_7963() && st.method_7936() > 0) {
        int pct = Math.max(0, Math.round(100f * (st.method_7936() - st.method_7919()) / st.method_7936()));
        int col = pct > 50 ? 0xFF80ED99 : (pct > 20 ? 0xFFFFD166 : 0xFFFF595E);
        g.method_51439(font, LukaText.bold(pct + "%"), x + (cfg.armorShowIcons ? 24 : 8), ry + 4, col, true);
      }
      ry += 18;
    }
  }

  private static void drawKeystrokes(class_332 g, class_327 font, class_310 mc, LukaConfig cfg, int x, int y) {
    int s = 22, gap = 2;
    drawKey(g, font, x + s + gap, y, s, s, "W", mc.field_1690.field_1894.method_1434());
    drawKey(g, font, x, y + s + gap, s, s, "A", mc.field_1690.field_1913.method_1434());
    drawKey(g, font, x + s + gap, y + s + gap, s, s, "S", mc.field_1690.field_1881.method_1434());
    drawKey(g, font, x + 2 * (s + gap), y + s + gap, s, s, "D", mc.field_1690.field_1849.method_1434());
    int nextY = y + 2 * (s + gap);
    int fullW = 3 * s + 2 * gap;
    if (cfg.keystrokesShowMouse) {
      int mw = (fullW - gap) / 2;
      drawKey(g, font, x, nextY, mw, 18, "LMB", LukaClient21.leftDown);
      drawKey(g, font, x + mw + gap, nextY, fullW - mw - gap, 18, "RMB", LukaClient21.rightDown);
      nextY += 18 + gap;
    }
    if (cfg.keystrokesShowSpace) {
      drawKey(g, font, x, nextY, fullW, 14, "---", mc.field_1690.field_1903.method_1434());
      nextY += 14;
    }
    recordBounds("keystrokes", fullW, nextY - y);
  }

  private static void drawKey(class_332 g, class_327 font, int x, int y, int w, int h, String label, boolean active) {
    g.method_25294(x, y, x + w, y + h, active ? KEY_ON : KEY_OFF);
    g.method_73198(x, y, w, h, active ? 0xFFFFFFFF : BORDER_GLASS);
    class_2561 comp = LukaText.bold(label);
    g.method_51439(font, comp, x + (w - font.method_27525(comp)) / 2, y + (h - 8) / 2, active ? 0xFFFFFFFF : TEXT_VALUE, false);
  }

  public static String cardinal(float yawDeg) {
    float y = ((yawDeg % 360.0f) + 360.0f) % 360.0f;
    String[] dirs = { "S", "SW", "W", "NW", "N", "NE", "E", "SE" };
    return dirs[Math.round(y / 45.0f) % 8];
  }

  private static String toRoman(int n) {
    return switch (n) {
      case 1 -> "I"; case 2 -> "II"; case 3 -> "III"; case 4 -> "IV"; case 5 -> "V";
      default -> Integer.toString(n);
    };
  }

  private static int getPing(class_310 mc) {
    if (mc.method_1562() == null || mc.field_1724 == null) return -1;
    class_640 info = mc.method_1562().method_2871(mc.field_1724.method_5667());
    return info != null ? info.method_2959() : -1;
  }
}
