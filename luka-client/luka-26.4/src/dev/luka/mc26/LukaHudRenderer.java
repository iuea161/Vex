package dev.luka.mc26;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Zero-allocation, fully customizable unified HUD renderer for Minecraft 26.4.
 * Every HUD widget supports per-module label/unit/format toggles via the EDIT modal.
 */
public final class LukaHudRenderer {
  private static final DateTimeFormatter FMT_HM = DateTimeFormatter.ofPattern("HH:mm");
  private static final DateTimeFormatter FMT_HMS = DateTimeFormatter.ofPattern("HH:mm:ss");
  private static final int BG_GLASS = 0xB80E0B16;
  private static final int BG_MINIMAL = 0x880E0B16;
  private static final int BORDER_GLASS = 0x44A855F7;
  private static final int ACCENT_BAR = 0xFF9D4EDD;
  private static final int TEXT_VALUE = 0xFFF7F4FF;
  private static final int TEXT_LABEL = 0xFFAFA4C8;
  private static final int TEXT_ACCENT = 0xFFC77DFF;
  private static final int KEY_OFF = 0xA8120E1C;
  private static final int KEY_ON = 0xDD9D4EDD;

  private static ItemStack iconTotem, iconPearl, iconGapple, iconArrow, iconPreviewGrass;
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
  private static int cachedFps = 0, cachedLeftCps = 0, cachedRightCps = 0, cachedPing = -1;
  private static String cachedClock = "00:00", cachedServer = "Singleplayer";
  private static double cachedSpeedBps = 0.0, lastX, lastZ;
  private static long lastSpeedMs = 0L;
  private static int cachedTotems = 0, cachedPearls = 0, cachedGapples = 0, cachedArrows = 0;
  private static int cachedMemPct = 0;
  private static long cachedMemUsedMb = 0, cachedMemMaxMb = 0;
  private static long cachedDay = 0;
  private static String cachedWorldTime = "06:00";
  private static final List<String> cachedPotions = new ArrayList<>();
  private static final EquipmentSlot[] ARMOR_SLOTS = {
      EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
  };

  private static final long SESSION_START = System.currentTimeMillis();

  private LukaHudRenderer() {}

  public static void render(GuiGraphicsExtractor g) {
    Minecraft mc = Minecraft.getInstance();
    if (mc == null || mc.player == null) return;
    if (mc.gui.screen() instanceof LukaHudEditorScreen) return;
    renderAll(g, mc, false);
  }

  private static void refreshCacheIfNeeded(Minecraft mc) {
    long now = System.currentTimeMillis();
    if (now - lastRefreshMs < 100L) return;
    lastRefreshMs = now;

    LukaConfig cfg = LukaConfig.INSTANCE;
    cachedFps = mc.getFps();
    if (cfg.hudCps) { cachedLeftCps = LukaClient26.leftCps(); cachedRightCps = LukaClient26.rightCps(); }
    if (cfg.hudPing) cachedPing = getPing(mc);
    if (cfg.hudClock) cachedClock = LocalTime.now().format(cfg.clockShowSeconds ? FMT_HMS : FMT_HM);
    if (cfg.hudServer) {
      ServerData sd = mc.getCurrentServer();
      cachedServer = sd != null ? sd.ip : "Singleplayer";
    }
    if (cfg.hudMemory) {
      Runtime rt = Runtime.getRuntime();
      long max = rt.maxMemory(), used = rt.totalMemory() - rt.freeMemory();
      cachedMemUsedMb = used / (1024L * 1024L);
      cachedMemMaxMb = max / (1024L * 1024L);
      cachedMemPct = max > 0 ? (int) Math.round(100.0 * used / max) : 0;
    }
    if (cfg.hudDay && mc.level != null) {
      long ticks = mc.level.getOverworldClockTime();
      cachedDay = ticks / 24000L;
      long tod = (ticks + 6000L) % 24000L;
      int hh = (int) (tod / 1000L);
      int mm = (int) ((tod % 1000L) * 60L / 1000L);
      cachedWorldTime = String.format("%02d:%02d", hh, mm);
    }
    if (cfg.hudSpeed && mc.player != null) {
      double px = mc.player.getX(), pz = mc.player.getZ();
      if (lastSpeedMs > 0 && now > lastSpeedMs) {
        double dt = (now - lastSpeedMs) / 1000.0;
        cachedSpeedBps = Math.min(99.9, Math.hypot(px - lastX, pz - lastZ) / dt);
      }
      lastX = px; lastZ = pz; lastSpeedMs = now;
    }
    if (cfg.hudPvpCounters && mc.player != null) {
      int t = 0, p = 0, ga = 0, ar = 0;
      Inventory inv = mc.player.getInventory();
      int size = inv.getContainerSize();
      for (int i = 0; i < size; i++) {
        ItemStack st = inv.getItem(i);
        if (st.isEmpty()) continue;
        if (st.getItem() == Items.TOTEM_OF_UNDYING) t += st.getCount();
        else if (st.getItem() == Items.ENDER_PEARL) p += st.getCount();
        else if (st.getItem() == Items.GOLDEN_APPLE || st.getItem() == Items.ENCHANTED_GOLDEN_APPLE) ga += st.getCount();
        else if (st.getItem() == Items.ARROW || st.getItem() == Items.SPECTRAL_ARROW || st.getItem() == Items.TIPPED_ARROW) ar += st.getCount();
      }
      ItemStack off = mc.player.getItemBySlot(EquipmentSlot.OFFHAND);
      if (!off.isEmpty() && off.getItem() == Items.TOTEM_OF_UNDYING) t += off.getCount();
      cachedTotems = t; cachedPearls = p; cachedGapples = ga; cachedArrows = ar;
    }
    if (cfg.hudPotions && mc.player != null) {
      cachedPotions.clear();
      Collection<MobEffectInstance> effects = mc.player.getActiveEffects();
      for (MobEffectInstance eff : effects) {
        StringBuilder sb = new StringBuilder();
        if (cfg.potionsShowName) sb.append(eff.getEffect().value().getDisplayName().getString());
        if (cfg.potionsShowLevel && eff.getAmplifier() > 0) {
          if (sb.length() > 0) sb.append(' ');
          sb.append(toRoman(eff.getAmplifier() + 1));
        }
        if (cfg.potionsShowDuration) {
          int secs = Math.max(0, eff.getDuration() / 20);
          String dur = eff.isInfiniteDuration() ? "\u221E" : String.format("%d:%02d", secs / 60, secs % 60);
          if (sb.length() > 0) sb.append("  ");
          sb.append(dur);
        }
        if (sb.length() > 0) cachedPotions.add(sb.toString());
        if (cachedPotions.size() >= 6) break;
      }
    }
  }

  public static void renderAll(GuiGraphicsExtractor g, Minecraft mc, boolean editorPreview) {
    refreshCacheIfNeeded(mc);
    LukaConfig cfg = LukaConfig.INSTANCE;
    Font font = mc.font;
    int sw = g.guiWidth(), sh = g.guiHeight();
    int style = cfg.hudStyle;

    if (cfg.hudFps) {
      drawFlexibleKV("fps", g, font, cfg.fpsX, cfg.fpsY, "FPS", Integer.toString(cachedFps), cfg.fpsShowLabel, cfg.fpsSuffix, style);
    }
    if (cfg.hudCps) {
      String val = cfg.cpsShowRmb ? (cachedLeftCps + " | " + cachedRightCps) : Integer.toString(cachedLeftCps);
      drawFlexibleKV("cps", g, font, cfg.cpsX, cfg.cpsY, "CPS", val, cfg.cpsShowLabel, cfg.cpsSuffix, style);
    }
    if (cfg.hudPing) {
      String val = cachedPing >= 0 ? (cfg.pingShowUnit ? (cachedPing + " ms") : Integer.toString(cachedPing)) : "SP";
      drawFlexibleKV("ping", g, font, cfg.pingX, cfg.pingY, "PING", val, cfg.pingShowLabel, false, style);
    }
    if (cfg.hudCoords) drawCoords(g, font, mc, cfg, style);
    if (cfg.hudAngle) drawAngle(g, font, mc, cfg, style);
    if (cfg.hudSpeed) {
      String num = String.format(Locale.ROOT, "%.1f", cachedSpeedBps);
      drawFlexibleKV("speed", g, font, cfg.speedX, cfg.speedY, "SPEED", cfg.speedShowUnit ? (num + " b/s") : num, cfg.speedShowLabel, false, style);
    }
    if (cfg.hudClock) {
      drawFlexibleKV("clock", g, font, cfg.clockX, cfg.clockY, "TIME", cachedClock, cfg.clockShowLabel, false, style);
    }
    if (cfg.hudServer) {
      drawFlexibleKV("server", g, font, cfg.serverX, cfg.serverY, "SERVER", cachedServer, cfg.serverShowLabel, false, style);
    }
    if (cfg.hudMemory) {
      String val = cfg.memShowMb ? (cachedMemUsedMb + "/" + cachedMemMaxMb + " MB") : (cachedMemPct + "%");
      drawFlexibleKV("mem", g, font, cfg.memX, cfg.memY, "RAM", val, cfg.memShowLabel, false, style);
    }
    if (cfg.hudSession) {
      long minutes = (System.currentTimeMillis() - SESSION_START) / 60000L;
      String val = minutes / 60 + (minutes % 60 < 10 ? ":0" : ":") + minutes % 60;
      drawFlexibleKV("session", g, font, cfg.sessionX, cfg.sessionY, "PLAYED", val, cfg.sessionShowLabel, false, style);
    }
    if (cfg.hudDay) {
      String val = cfg.dayShowTime ? (cachedDay + " (" + cachedWorldTime + ")") : Long.toString(cachedDay);
      drawFlexibleKV("day", g, font, cfg.dayX, cfg.dayY, "DAY", val, cfg.dayShowLabel, false, style);
    }
    if (cfg.hudPvpCounters) drawPvpCounters(g, font, cfg, cfg.countersX, cfg.countersY, style, editorPreview);
    if (cfg.hudPotions) drawPotions(g, font, cfg.potionsX, cfg.potionsY, style, editorPreview);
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

  private static void drawCoords(GuiGraphicsExtractor g, Font font, Minecraft mc, LukaConfig cfg, int style) {
    int px = mc.player.getBlockX(), py = mc.player.getBlockY(), pz = mc.player.getBlockZ();
    List<String> lines = new ArrayList<>(5);
    if (cfg.coordCompact) {
      StringBuilder sb = new StringBuilder();
      if (cfg.coordShowX) sb.append(cfg.coordShowLabels ? "X " : "").append(px);
      if (cfg.coordShowY) { if (sb.length() > 0) sb.append("  "); sb.append(cfg.coordShowLabels ? "Y " : "").append(py); }
      if (cfg.coordShowZ) { if (sb.length() > 0) sb.append("  "); sb.append(cfg.coordShowLabels ? "Z " : "").append(pz); }
      if (cfg.coordShowDir) { if (sb.length() > 0) sb.append("  "); sb.append('[').append(cardinal(mc.player.getYRot())).append(']'); }
      if (sb.length() == 0) sb.append("--");
      lines.add(sb.toString());
    } else {
      if (cfg.coordShowX) lines.add((cfg.coordShowLabels ? "X: " : "") + px);
      if (cfg.coordShowY) lines.add((cfg.coordShowLabels ? "Y: " : "") + py);
      if (cfg.coordShowZ) lines.add((cfg.coordShowLabels ? "Z: " : "") + pz);
      if (cfg.coordShowDir) lines.add((cfg.coordShowLabels ? "Dir: " : "") + cardinal(mc.player.getYRot()));
      if (lines.isEmpty()) lines.add("--");
    }
    if (cfg.coordShowNether) {
      String dim = mc.level != null ? mc.level.dimension().identifier().getPath() : "overworld";
      lines.add("the_nether".equals(dim) ? ("Overworld: " + (px * 8) + ", " + (pz * 8)) : ("Nether: " + (px / 8) + ", " + (pz / 8)));
    }
    drawMultiCard("coords", g, font, cfg.coordsX, cfg.coordsY, lines, style);
  }

  private static void drawAngle(GuiGraphicsExtractor g, Font font, Minecraft mc, LukaConfig cfg, int style) {
    float yaw = mc.player.getYRot() % 360.0f;
    if (yaw > 180.0f) yaw -= 360.0f;
    if (yaw < -180.0f) yaw += 360.0f;
    float pitch = mc.player.getXRot();
    String fmt = cfg.angleShowDecimals ? "%.1f\u00B0" : "%.0f\u00B0";
    StringBuilder sb = new StringBuilder();
    if (cfg.angleShowYaw) sb.append(String.format(Locale.ROOT, fmt, yaw));
    if (cfg.angleShowPitch) { if (sb.length() > 0) sb.append(" / "); sb.append(String.format(Locale.ROOT, fmt, pitch)); }
    if (cfg.angleShowCardinal) { if (sb.length() > 0) sb.append(" "); sb.append('[').append(cardinal(yaw)).append(']'); }
    if (sb.length() == 0) sb.append("0\u00B0");
    drawFlexibleKV("angle", g, font, cfg.angleX, cfg.angleY, "ANGLE", sb.toString(), cfg.angleShowLabel, false, style);
  }

  private static void drawCardBackdrop(GuiGraphicsExtractor g, int x, int y, int w, int h, int style) {
    if (style == 2) return;
    if (style == 1) { g.fill(x, y, x + w, y + h, BG_MINIMAL); return; }
    g.fill(x, y, x + w, y + h, BG_GLASS);
    g.outline(x, y, w, h, BORDER_GLASS);
    g.fill(x, y, x + 2, y + h, ACCENT_BAR);
  }

  private static void drawTargetInfo(GuiGraphicsExtractor g, Font font, Minecraft mc, LukaConfig cfg, int sw, int style, boolean preview) {
    String title = null;
    String subtitle = null;
    ItemStack icon = ItemStack.EMPTY;
    float hp = -1f, maxHp = -1f;

    HitResult hit = mc.hitResult;
    if (hit instanceof EntityHitResult ehr && cfg.targetShowMobs) {
      Entity e = ehr.getEntity();
      if (e != null) {
        title = e.getDisplayName().getString();
        if (e instanceof LivingEntity le && cfg.targetShowHealth) {
          hp = Math.max(0f, le.getHealth());
          maxHp = Math.max(1f, le.getMaxHealth());
        }
        if (cfg.targetShowMod) {
          String ns = BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getNamespace();
          subtitle = capitalize(ns);
        }
      }
    } else if (hit instanceof BlockHitResult bhr && hit.getType() == HitResult.Type.BLOCK && cfg.targetShowBlocks && mc.level != null) {
      BlockPos pos = bhr.getBlockPos();
      BlockState state = mc.level.getBlockState(pos);
      if (!state.isAir()) {
        Block block = state.getBlock();
        title = block.getName().getString();
        if (cfg.targetShowIcon) icon = new ItemStack(block.asItem());
        if (cfg.targetShowMod) {
          String ns = BuiltInRegistries.BLOCK.getKey(block).getNamespace();
          subtitle = capitalize(ns);
        }
      }
    } else if (preview) {
      title = cfg.targetShowMobs && !cfg.targetShowBlocks ? "Zombie" : "Grass Block";
      if (cfg.targetShowMobs && !cfg.targetShowBlocks && cfg.targetShowHealth) { hp = 16f; maxHp = 20f; }
      if (cfg.targetShowBlocks && cfg.targetShowIcon) {
        if (iconPreviewGrass == null) iconPreviewGrass = new ItemStack(Items.GRASS_BLOCK);
        icon = iconPreviewGrass;
      }
      if (cfg.targetShowMod) subtitle = "Minecraft";
    }

    if (title == null) return;
    boolean hasIcon = cfg.targetShowIcon && !icon.isEmpty();
    boolean hasHp = hp >= 0f && maxHp > 0f;
    Component cTitle = LukaText.bold(title);
    Component cHp = hasHp ? LukaText.ui(String.format(Locale.ROOT, "%.1f / %.0f HP", hp, maxHp)) : null;
    Component cSub = subtitle != null ? LukaText.ui(subtitle) : null;

    int padL = (style == 0 ? 8 : 6) + (hasIcon ? 20 : 0);
    int textW = font.width(cTitle);
    if (cHp != null) textW = Math.max(textW, Math.max(82, font.width(cHp)));
    if (cSub != null) textW = Math.max(textW, font.width(cSub));
    int w = padL + textW + 8;
    int h = 6 + font.lineHeight + (hasHp ? 17 : 0) + (cSub != null ? (font.lineHeight + 2) : 0);
    if (hasIcon) h = Math.max(h, 24);
    recordBounds("target", w, h);

    int x = cfg.targetX >= 0 ? cfg.targetX : (sw - w) / 2;
    int y = cfg.targetY >= 0 ? cfg.targetY : 8;
    drawCardBackdrop(g, x, y, w, h, style);
    if (hasIcon) g.item(icon, x + (style == 0 ? 6 : 4), y + (h - 16) / 2);

    int ty = y + (hasHp || cSub != null ? 4 : (h - font.lineHeight) / 2);
    g.text(font, cTitle, x + padL, ty, TEXT_VALUE, true);
    ty += font.lineHeight + 2;
    if (hasHp) {
      int barW = Math.max(76, w - padL - 8);
      float frac = Math.max(0f, Math.min(1f, hp / maxHp));
      int col = frac > 0.5f ? 0xFF80ED99 : (frac > 0.25f ? 0xFFFFD166 : 0xFFFF595E);
      g.fill(x + padL, ty, x + padL + barW, ty + 4, 0xAA261D38);
      g.fill(x + padL, ty, x + padL + Math.round(barW * frac), ty + 4, col);
      g.text(font, cHp, x + padL, ty + 6, col, true);
      ty += 16;
    }
    if (cSub != null) {
      g.text(font, cSub, x + padL, ty, TEXT_ACCENT, false);
    }
  }

  private static void drawReachIndicator(GuiGraphicsExtractor g, Font font, Minecraft mc, LukaConfig cfg,
      int sw, int sh, int style, boolean preview) {
    if (!preview && !cfg.reachShowHudBox && !cfg.reachCrosshairDot) return;
    double dist = -1.0;
    if (!preview && mc.level != null && mc.player != null) {
      dist = findLookedAtEntityDistance(mc, cfg.reachPlayersOnly, 8.0);
    } else if (preview) {
      dist = 3.42;
    }
    if (dist < 0.0) return;

    boolean inReach = dist <= LukaHitboxRenderer.VANILLA_REACH;
    int valCol = inReach ? 0xFF4ADE80 : (dist <= 4.2 ? 0xFFFFD166 : 0xFFE2D9F3);

    if (!preview && cfg.reachCrosshairDot && inReach) {
      int cx = sw / 2 + 8, cy = sh / 2 - 1;
      g.fill(cx - 1, cy - 1, cx + 4, cy + 4, 0xCC0D0A16);
      g.fill(cx, cy, cx + 3, cy + 3, 0xFFFF3B4E);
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

    Component cLbl = cfg.reachShowLabel ? LukaText.bold("REACH ") : null;
    Component cVal = LukaText.bold(val);
    int padL = style == 0 ? 7 : 5;
    int lw = cLbl != null ? font.width(cLbl) : 0;
    int vw = font.width(cVal);
    int w = padL + lw + vw + 6;
    int h = font.lineHeight + 6;
    recordBounds("reach", w, h);

    int x = cfg.reachX >= 0 ? cfg.reachX : (sw - w) / 2;
    int y = cfg.reachY >= 0 ? cfg.reachY : (sh / 2 + 18);
    drawCardBackdrop(g, x, y, w, h, style);
    if (cLbl != null) g.text(font, cLbl, x + padL, y + 3, TEXT_LABEL, true);
    g.text(font, cVal, x + padL + lw, y + 3, valCol, true);
  }

  private static void drawCritIndicator(GuiGraphicsExtractor g, Font font, Minecraft mc, LukaConfig cfg,
      int sw, int sh, int style, boolean preview) {
    boolean canCrit = false;
    boolean sprintingBlock = false;
    if (preview) {
      canCrit = true;
    } else if (mc.player != null) {
      boolean falling = !mc.player.onGround() && (mc.player.fallDistance > 0.0f || mc.player.getDeltaMovement().y < -0.08);
      boolean envOk = !mc.player.onClimbable() && !mc.player.isInWater()
          && !mc.player.hasEffect(MobEffects.BLINDNESS) && !mc.player.isPassenger();
      boolean cdOk = !cfg.critRequireCooldown || mc.player.getAttackStrengthScale(0.5f) > 0.9f;
      boolean targetOk = !cfg.critOnlyOnTarget || findLookedAtEntityDistance(mc, false, 6.0) >= 0.0;
      if (falling && envOk && cdOk && targetOk) {
        if (mc.player.isSprinting()) sprintingBlock = true;
        else canCrit = true;
      }
    }

    // Crisp golden "★ CRIT" right below crosshair whenever a crit will land
    if (!preview && cfg.critNearCrosshair && canCrit) {
      Component c = LukaText.bold("\u2605 CRIT");
      int cw = font.width(c);
      int cx = sw / 2 - cw / 2;
      int cy = sh / 2 + 10;
      g.fill(cx - 4, cy - 2, cx + cw + 4, cy + font.lineHeight + 2, 0xCC1A1205);
      g.outline(cx - 4, cy - 2, cw + 8, font.lineHeight + 4, 0xFFFFD166);
      g.text(font, c, cx, cy, 0xFFFFD166, true);
    }

    if (!cfg.critShowBox) return;
    if (!preview && !canCrit && !sprintingBlock) return;

    String status = canCrit ? "READY" : "NO SPRINT";
    int col = canCrit ? 0xFFFFD166 : 0xFFFF595E;
    Component cLbl = LukaText.bold("CRIT ");
    Component cVal = LukaText.bold(status);
    int padL = style == 0 ? 7 : 5;
    int lw = font.width(cLbl), vw = font.width(cVal);
    int w = padL + lw + vw + 6;
    int h = font.lineHeight + 6;
    recordBounds("crit", w, h);

    int x = cfg.critX >= 0 ? cfg.critX : (sw - w) / 2;
    int y = cfg.critY >= 0 ? cfg.critY : (sh / 2 + 36);
    drawCardBackdrop(g, x, y, w, h, style);
    g.text(font, cLbl, x + padL, y + 3, TEXT_LABEL, true);
    g.text(font, cVal, x + padL + lw, y + 3, col, true);
  }

  private static double findLookedAtEntityDistance(Minecraft mc, boolean playersOnly, double maxDist) {
    if (mc.level == null || mc.player == null) return -1.0;
    Vec3 eye = mc.player.getEyePosition(1.0f);
    Vec3 look = mc.player.getViewVector(1.0f);
    Vec3 end = eye.add(look.scale(maxDist));
    double best = Double.MAX_VALUE;
    for (Entity e : mc.level.entitiesForRendering()) {
      if (e == null || e == mc.player || !e.isAlive() || e.isInvisible()) continue;
      if (playersOnly && !(e instanceof Player)) continue;
      if (!playersOnly && !(e instanceof LivingEntity)) continue;
      AABB box = e.getBoundingBox().inflate(0.15);
      if (box.clip(eye, end).isPresent()) {
        double d = LukaHitboxRenderer.distanceToBox(eye, e.getBoundingBox());
        if (d < best) best = d;
      }
    }
    return best < Double.MAX_VALUE ? best : -1.0;
  }

  private static String capitalize(String s) {
    if (s == null || s.isEmpty()) return "";
    return Character.toUpperCase(s.charAt(0)) + s.substring(1);
  }

  private static void drawFlexibleKV(String id, GuiGraphicsExtractor g, Font font, int x, int y, String label, String value,
                                     boolean showLabel, boolean suffix, int style) {
    int padL = style == 0 ? 7 : 5;
    int h = font.lineHeight + 6;
    if (!showLabel) {
      Component cVal = LukaText.bold(value);
      int w = padL + font.width(cVal) + 6;
      recordBounds(id, w, h);
      drawCardBackdrop(g, x, y, w, h, style);
      g.text(font, cVal, x + padL, y + 3, TEXT_VALUE, true);
      return;
    }
    if (suffix) {
      Component cVal = LukaText.bold(value + " ");
      Component cLbl = LukaText.ui(label);
      int vw = font.width(cVal), lw = font.width(cLbl);
      int w = padL + vw + lw + 6;
      recordBounds(id, w, h);
      drawCardBackdrop(g, x, y, w, h, style);
      g.text(font, cVal, x + padL, y + 3, TEXT_VALUE, true);
      g.text(font, cLbl, x + padL + vw, y + 3, TEXT_LABEL, true);
    } else {
      Component cLbl = LukaText.bold(label + " ");
      Component cVal = LukaText.ui(value);
      int lw = font.width(cLbl), vw = font.width(cVal);
      int w = padL + lw + vw + 6;
      recordBounds(id, w, h);
      drawCardBackdrop(g, x, y, w, h, style);
      g.text(font, cLbl, x + padL, y + 3, TEXT_LABEL, true);
      g.text(font, cVal, x + padL + lw, y + 3, TEXT_VALUE, true);
    }
  }

  private static void drawMultiCard(String id, GuiGraphicsExtractor g, Font font, int x, int y, List<String> lines, int style) {
    int maxW = 0;
    List<Component> comps = new ArrayList<>(lines.size());
    for (String l : lines) { Component c = LukaText.ui(l); comps.add(c); maxW = Math.max(maxW, font.width(c)); }
    int padL = style == 0 ? 7 : 5;
    int w = padL + maxW + 6, h = lines.size() * (font.lineHeight + 2) + 6;
    recordBounds(id, w, h);
    drawCardBackdrop(g, x, y, w, h, style);
    int ty = y + 4;
    for (int i = 0; i < comps.size(); i++) {
      boolean sec = lines.get(i).startsWith("Nether:") || lines.get(i).startsWith("Overworld:");
      g.text(font, comps.get(i), x + padL, ty, sec ? TEXT_ACCENT : TEXT_VALUE, true);
      ty += font.lineHeight + 2;
    }
  }

  private static void drawPotions(GuiGraphicsExtractor g, Font font, int x, int y, int style, boolean preview) {
    if (cachedPotions.isEmpty()) {
      if (!preview) return;
      drawMultiCard("potions", g, font, x, y, List.of("Speed II  2:45", "Strength II  1:20"), style);
      return;
    }
    drawMultiCard("potions", g, font, x, y, cachedPotions, style);
  }

  private static void drawPvpCounters(GuiGraphicsExtractor g, Font font, LukaConfig cfg, int x, int y, int style, boolean preview) {
    int slots = (cfg.countersShowTotems ? 1 : 0) + (cfg.countersShowPearls ? 1 : 0)
        + (cfg.countersShowGapples ? 1 : 0) + (cfg.countersShowArrows ? 1 : 0);
    if (slots == 0) return;
    if (!preview && cachedTotems == 0 && cachedPearls == 0 && cachedGapples == 0 && cachedArrows == 0) return;
    if (iconTotem == null) {
      iconTotem = new ItemStack(Items.TOTEM_OF_UNDYING);
      iconPearl = new ItemStack(Items.ENDER_PEARL);
      iconGapple = new ItemStack(Items.GOLDEN_APPLE);
      iconArrow = new ItemStack(Items.ARROW);
    }
    int w = slots * 32 + 8;
    recordBounds("counters", w, 22);
    drawCardBackdrop(g, x, y, w, 22, style);
    int cx = x + 6;
    if (cfg.countersShowTotems) {
      g.item(iconTotem, cx, y + 3);
      g.text(font, LukaText.bold(Integer.toString(cachedTotems)), cx + 17, y + 7, cachedTotems > 0 ? 0xFFFFD166 : 0xFF7B738A, true);
      cx += 32;
    }
    if (cfg.countersShowPearls) {
      g.item(iconPearl, cx, y + 3);
      g.text(font, LukaText.bold(Integer.toString(cachedPearls)), cx + 17, y + 7, cachedPearls > 0 ? 0xFF80ED99 : 0xFF7B738A, true);
      cx += 32;
    }
    if (cfg.countersShowGapples) {
      g.item(iconGapple, cx, y + 3);
      g.text(font, LukaText.bold(Integer.toString(cachedGapples)), cx + 17, y + 7, cachedGapples > 0 ? 0xFFFFE066 : 0xFF7B738A, true);
      cx += 32;
    }
    if (cfg.countersShowArrows) {
      g.item(iconArrow, cx, y + 3);
      g.text(font, LukaText.bold(Integer.toString(cachedArrows)), cx + 17, y + 7, cachedArrows > 0 ? 0xFFE6D8FF : 0xFF7B738A, true);
    }
  }

  private static void drawArmorHud(GuiGraphicsExtractor g, Font font, Minecraft mc, LukaConfig cfg, int x, int y, int style, boolean preview) {
    int shown = 0;
    for (EquipmentSlot s : ARMOR_SLOTS) if (!mc.player.getItemBySlot(s).isEmpty()) shown++;
    if (shown == 0 && !preview) return;
    int w = Math.max(26, (cfg.armorShowIcons ? 24 : 6) + (cfg.armorShowPercent ? 32 : 0));
    int h = Math.max(1, preview ? 4 : shown) * 18 + 6;
    recordBounds("armor", w, h);
    drawCardBackdrop(g, x, y, w, h, style);
    int ry = y + 3;
    for (EquipmentSlot s : ARMOR_SLOTS) {
      ItemStack st = mc.player.getItemBySlot(s);
      if (st.isEmpty()) {
        if (preview) { g.text(font, LukaText.ui("--"), x + (cfg.armorShowIcons ? 24 : 6), ry + 4, 0xFF7B738A, true); ry += 18; }
        continue;
      }
      if (cfg.armorShowIcons) g.item(st, x + 5, ry);
      if (cfg.armorShowPercent && st.isDamageableItem() && st.getMaxDamage() > 0) {
        int pct = Math.max(0, Math.round(100f * (st.getMaxDamage() - st.getDamageValue()) / st.getMaxDamage()));
        int col = pct > 50 ? 0xFF80ED99 : (pct > 20 ? 0xFFFFD166 : 0xFFFF595E);
        g.text(font, LukaText.bold(pct + "%"), x + (cfg.armorShowIcons ? 24 : 6), ry + 4, col, true);
      }
      ry += 18;
    }
  }

  private static void drawKeystrokes(GuiGraphicsExtractor g, Font font, Minecraft mc, LukaConfig cfg, int x, int y) {
    int s = 22, gap = 2;
    drawKey(g, font, x + s + gap, y, s, s, "W", mc.options.keyUp.isDown());
    drawKey(g, font, x, y + s + gap, s, s, "A", mc.options.keyLeft.isDown());
    drawKey(g, font, x + s + gap, y + s + gap, s, s, "S", mc.options.keyDown.isDown());
    drawKey(g, font, x + 2 * (s + gap), y + s + gap, s, s, "D", mc.options.keyRight.isDown());
    int cy = y + 2 * (s + gap);
    if (cfg.keystrokesShowMouse) {
      int mw = (3 * s + 2 * gap - gap) / 2;
      drawKey(g, font, x, cy, mw, 18, "LMB", LukaClient26.leftDown);
      drawKey(g, font, x + mw + gap, cy, 3 * s + 2 * gap - mw - gap, 18, "RMB", LukaClient26.rightDown);
      cy += 18 + gap;
    }
    if (cfg.keystrokesShowSpace) {
      drawKey(g, font, x, cy, 3 * s + 2 * gap, 14, "---", mc.options.keyJump.isDown());
      cy += 14;
    }
    recordBounds("keystrokes", 3 * s + 2 * gap, cy - y);
  }

  private static void drawKey(GuiGraphicsExtractor g, Font font, int x, int y, int w, int h, String label, boolean active) {
    g.fill(x, y, x + w, y + h, active ? KEY_ON : KEY_OFF);
    g.outline(x, y, w, h, active ? 0xFFFFFFFF : BORDER_GLASS);
    g.centeredText(font, LukaText.bold(label), x + w / 2, y + (h - font.lineHeight) / 2 + 1, active ? 0xFFFFFFFF : TEXT_VALUE);
  }

  public static String cardinal(float yawDeg) {
    float y = ((yawDeg % 360.0f) + 360.0f) % 360.0f;
    String[] dirs = { "S", "SW", "W", "NW", "N", "NE", "E", "SE" };
    return dirs[Math.round(y / 45.0f) % 8];
  }

  private static String toRoman(int n) {
    return switch (n) { case 1 -> "I"; case 2 -> "II"; case 3 -> "III"; case 4 -> "IV"; case 5 -> "V"; default -> Integer.toString(n); };
  }

  private static int getPing(Minecraft mc) {
    if (mc.getConnection() == null || mc.player == null) return -1;
    PlayerInfo info = mc.getConnection().getPlayerInfo(mc.player.getUUID());
    return info != null ? info.getLatency() : -1;
  }
}
