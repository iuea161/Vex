package dev.luka.mc26;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.VideoSettingsScreen;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * Clean, spacious 2-column Luka Client 26.4 Right-Shift Menu:
 * - Zero text overlap (250x54 cards)
 * - Fixed EDIT button priority (never toggles the card!)
 * - Per-HUD EDIT modals for EVERY HUD module (Label ON/OFF, Prefix/Suffix, Axis, Cardinal, Units)
 * - Dedicated CAPES tab with 6 built-in capes + custom .png folder loader
 * - Keybind Search Bar (e.g. "F6", "F 6", "V", "M", "Mouse 4") across Luka + MC/Mod keybinds
 * - Reliable 350 ms Hover Tooltips
 */
public final class LukaMenuScreen extends Screen {
  private static final String[] TABS = { "ALL", "PVP", "HUD", "QOL", "SURVIVAL", "CAPES", "KEYBINDS" };
  private int selectedTab = 0;
  private String searchQuery = "";
  private int scrollOffset = 0;
  private int maxScroll = 0;
  private String configModal = null;

  private double lastMouseX = -1, lastMouseY = -1;
  private String hoveredId = null;
  private long hoverStartMs = 0L;
  private String pendingTooltipTitle = null;
  private String pendingTooltipBody = null;
  private String pendingTooltipHint = null;

  private final List<ModEntry> allMods = new ArrayList<>();
  private final List<ClickZone> zones = new ArrayList<>();

  private static final class ModEntry {
    final String id, name, shortDesc, fullDesc, category, configId;
    final Supplier<String> keyLabel;
    final BooleanSupplier getter;
    final Consumer<Boolean> setter;
    ModEntry(String id, String name, String shortDesc, String fullDesc, String category,
             Supplier<String> keyLabel, String configId, BooleanSupplier getter, Consumer<Boolean> setter) {
      this.id = id; this.name = name; this.shortDesc = shortDesc; this.fullDesc = fullDesc;
      this.category = category; this.keyLabel = keyLabel; this.configId = configId;
      this.getter = getter; this.setter = setter;
    }
  }

  private static final class ClickZone {
    final int x, y, w, h;
    final Runnable action;
    ClickZone(int x, int y, int w, int h, Runnable action) {
      this.x = x; this.y = y; this.w = w; this.h = h; this.action = action;
    }
    boolean contains(double mx, double my) { return mx >= x && mx <= x + w && my >= y && my <= y + h; }
  }

  public LukaMenuScreen() {
    super(Component.literal("Luka Client 26.4"));
    LukaConfig c = LukaConfig.INSTANCE;
    Supplier<String> none = () -> "";
    Supplier<String> zoomK = () -> LukaClient26.zoomKey != null ? LukaClient26.zoomKey.getTranslatedKeyMessage().getString() : "V";
    Supplier<String> fbK = () -> LukaClient26.fullbrightKey != null ? LukaClient26.fullbrightKey.getTranslatedKeyMessage().getString() : "G";
    Supplier<String> sprintK = () -> minecraft != null && minecraft.options != null
        ? minecraft.options.keySprint.getTranslatedKeyMessage().getString() : "F6";
    Supplier<String> sneakK = () -> minecraft != null && minecraft.options != null
        ? minecraft.options.keyShift.getTranslatedKeyMessage().getString() : "LShift";

    // --- PVP ---
    allMods.add(new ModEntry("toggle_sprint", "Toggle Sprint", "Auto-sprint while moving",
        "Haelt Sprint automatisch aktiv, sobald du vorwaerts laeufst. Perfekt fuer PvP-Combos und W-Tapping.",
        "PVP", sprintK, null, () -> c.toggleSprint, v -> c.toggleSprint = v));
    allMods.add(new ModEntry("toggle_sneak", "Toggle Sneak", "Tap Shift to stay crouched",
        "Einmal Shift tippen reicht zum Geduckt-Bleiben — ideal zum Speedbridgen und Bauen.",
        "PVP", sneakK, null, () -> c.toggleSneak, v -> c.toggleSneak = v));
    allMods.add(new ModEntry("no_hurtcam", "No HurtCam", "Removes hit camera shake",
        "Entfernt das Kamerawackeln bei Treffern, damit dein Aim in PvP-Fights immer ruhig bleibt.",
        "PVP", none, null, () -> c.noHurtCam, v -> c.noHurtCam = v));
    allMods.add(new ModEntry("static_fov", "Static FOV", "No sprint / speed FOV warp",
        "Verhindert, dass Speed-Traenke oder Sprinten dein Sichtfeld (FOV) staendig verzerren.",
        "PVP", none, null, () -> c.staticFov, v -> c.staticFov = v));
    allMods.add(new ModEntry("no_glint", "No Glint", "Hides enchant glint (+FPS)",
        "Schaltet den Verzauberungs-Glanz ab — sorgt fuer klarere Sicht und extra FPS in Fights.",
        "PVP", none, null, () -> c.noGlint, v -> c.noGlint = v));
    allMods.add(new ModEntry("no_bobbing", "No View Bobbing", "Removes walking bob",
        "Schaltet das Kamerawippen beim Laufen ab fuer ruhigeres PvP-Aim.",
        "PVP", none, null, () -> c.noBobbing, v -> c.noBobbing = v));
    allMods.add(new ModEntry("hitboxes", "Custom Hitboxes", "3D PvP boxes & reach color",
        "Ordentliche 3D-Hitbox-Mod mit waehlbarer Farbe (inkl. Reach-Dynamik: Gruen in 3.0b Reichweite!), Players-Only, Fuellung, Augenlinie & Blickstrahl.",
        "PVP", none, "HITBOX", () -> c.hitboxes, v -> c.hitboxes = v));
    allMods.add(new ModEntry("zoom", "Smooth Zoom", "Hold V for smooth 4x zoom",
        "Weicher 4x-OptiFine-Zoom per Tastendruck. Funktioniert mit OpenGL/Sodium und Native Vulkan.",
        "PVP", zoomK, null, () -> c.zoom, v -> c.zoom = v));
    allMods.add(new ModEntry("low_fx", "Low Screen FX", "No nausea, darkness or flash",
        "Deaktiviert Uebelkeit-, Portal-, Darkness-Verzerrungen und grelle Blitz-Flashes.",
        "PVP", none, null, () -> c.lowScreenFx, v -> c.lowScreenFx = v));
    allMods.add(new ModEntry("auto_respawn", "Auto Respawn", "Instant respawn on death",
        "Ueberspringt den Tod-Screen automatisch — praktisch fuer PvP-Practice & Duels.",
        "PVP", none, null, () -> c.autoRespawn, v -> c.autoRespawn = v));
    allMods.add(new ModEntry("crystal_pvp", "Crystal PvP", "Low Fire, No Totem/Crystal FX",
        "Komplettes Crystal-PvP-Paket: Low Fire, keine Totem-Partikel, keine Crystal-/Anchor-Explosionspartikel & optional keine Totem-Pop-Animation.",
        "PVP", none, "CPVP", () -> c.crystalPvp, v -> c.crystalPvp = v));

    // --- HUD (EVERY SINGLE ONE HAS EDIT!) ---
    allMods.add(new ModEntry("hud_fps", "FPS Counter", "Live framerate display",
        "Zeigt deine aktuellen FPS an. Ueber EDIT kannst du das 'FPS'-Label ein-/ausblenden oder hinten anstellen.",
        "HUD", none, "FPS", () -> c.hudFps, v -> c.hudFps = v));
    allMods.add(new ModEntry("hud_cps", "CPS Counter", "Live LMB | RMB clicks",
        "Misst deine exakten Klicks pro Sekunde. Ueber EDIT: Label ein/aus, RMB ein/aus, Prefix/Suffix.",
        "HUD", none, "CPS", () -> c.hudCps, v -> c.hudCps = v));
    allMods.add(new ModEntry("hud_ping", "Ping Display", "Live server latency",
        "Zeigt deinen aktuellen Server-Ping. Ueber EDIT kannst du 'PING'-Label und 'ms'-Einheit anpassen.",
        "HUD", none, "PING", () -> c.hudPing, v -> c.hudPing = v));
    allMods.add(new ModEntry("hud_coords", "Coordinates", "Custom X / Y / Z + Nether",
        "Komplett anpassbare Koordinaten: X, Y, Z, Achsen-Labels, Richtung, Nether und Kompakt-Modus.",
        "HUD", none, "COORDS", () -> c.hudCoords, v -> c.hudCoords = v));
    allMods.add(new ModEntry("hud_angle", "View Angle", "Exact Yaw & Pitch degrees",
        "Zeigt deinen genauen Blickwinkel (Yaw & Pitch). Ueber EDIT: Label, Yaw, Pitch, Himmelsrichtung (SE) & Dezimalstellen.",
        "HUD", none, "ANGLE", () -> c.hudAngle, v -> c.hudAngle = v));
    allMods.add(new ModEntry("hud_armor", "Armor HUD", "Armor & durability %",
        "Zeigt deine Ruestung mit farbcodierter Haltbarkeit. Ueber EDIT: Icons & Prozent an/aus.",
        "HUD", none, "ARMOR", () -> c.hudArmor, v -> c.hudArmor = v));
    allMods.add(new ModEntry("hud_counters", "PvP Counters", "Totems, Pearls, Gapples",
        "Zaehlt Totems, Enderperlen, Goldaepfel und Pfeile im Inventar. Jedes Item per EDIT waehlbar.",
        "HUD", none, "COUNTERS", () -> c.hudPvpCounters, v -> c.hudPvpCounters = v));
    allMods.add(new ModEntry("hud_potions", "Potion HUD", "Active effects & timers",
        "Zeigt deine aktiven Trank-Effekte. Ueber EDIT: Name, Stufe (II) und Restzeit einzeln waehlbar.",
        "HUD", none, "POTIONS", () -> c.hudPotions, v -> c.hudPotions = v));
    allMods.add(new ModEntry("hud_keys", "Keystrokes", "WASD + LMB/RMB + Space",
        "Zeigt deine gedrueckten Tasten live an. Ueber EDIT: Maustasten & Leertaste ein/aus.",
        "HUD", none, "KEYS", () -> c.hudKeystrokes, v -> c.hudKeystrokes = v));
    allMods.add(new ModEntry("hud_speed", "Speed HUD", "Movement speed (b/s)",
        "Zeigt deine Geschwindigkeit in Bloecken/Sekunde. Ueber EDIT: 'SPEED'-Label & 'b/s'-Einheit.",
        "HUD", none, "SPEED", () -> c.hudSpeed, v -> c.hudSpeed = v));
    allMods.add(new ModEntry("hud_clock", "Clock", "Real-world time HUD",
        "Zeigt die aktuelle Uhrzeit an. Ueber EDIT: 'TIME'-Label und Sekunden (HH:mm:ss) umschalten.",
        "HUD", none, "CLOCK", () -> c.hudClock, v -> c.hudClock = v));
    allMods.add(new ModEntry("hud_server", "Server IP", "Current server address",
        "Zeigt die Adresse des aktuellen Servers an. Ueber EDIT: 'SERVER'-Label ein/aus.",
        "HUD", none, "SERVER", () -> c.hudServer, v -> c.hudServer = v));
    allMods.add(new ModEntry("hud_mem", "Memory HUD", "Live JVM RAM usage",
        "Zeigt deinen aktuellen RAM-Verbrauch an. Ueber EDIT: 'RAM'-Label & MB-Anzeige umschalten.",
        "HUD", none, "MEM", () -> c.hudMemory, v -> c.hudMemory = v));
    allMods.add(new ModEntry("hud_session", "Session Timer", "Time played since start",
        "Zeigt, wie lange das Spiel schon laeuft (Stunden:Minuten). In EDIT: Label ein-/ausblendbar.",
        "HUD", none, "SESSION", () -> c.hudSession, v -> c.hudSession = v));
    allMods.add(new ModEntry("hud_day", "Day Counter", "Survival day & world time",
        "Zeigt den aktuellen Survival-Tag und die Ingame-Uhrzeit an. Ueber EDIT anpassbar.",
        "HUD", none, "DAY", () -> c.hudDay, v -> c.hudDay = v));
    allMods.add(new ModEntry("hud_target", "Target Info", "Look-at block / mob & HP",
        "Zeigt an, worauf du schaust (Bloecke & Mobs inkl. HP). Ueber EDIT kannst du Bloecke, Mobs, HP, Icon & Mod einzeln waehlen.",
        "HUD", none, "TARGET", () -> c.hudTarget, v -> c.hudTarget = v));
    allMods.add(new ModEntry("hud_reach", "Reach Indicator", "Distance until hit (3.00 b)",
        "Zeigt live, wie weit ein anvisierter Spieler weg ist und wie viele Bloecke du noch naeher musst bis du ihn hitten kannst (inkl. gruenem Crosshair-Punkt).",
        "HUD", none, "REACH", () -> c.hudReach, v -> c.hudReach = v));
    allMods.add(new ModEntry("hud_crit", "Crit Indicator", "Shows when a crit will hit",
        "Erkennt exakt nach Vanilla-Regeln (Fallen, kein Sprint, Cooldown >90%), wann dein Schlag ein Critical Hit wird — direkt unterm Fadenkreuz & als HUD.",
        "HUD", none, "CRIT", () -> c.hudCrit, v -> c.hudCrit = v));

    // --- QOL & SURVIVAL ---
    allMods.add(new ModEntry("fullbright", "Brightness Boost", "Super-gamma up to 1500%",
        "Erhoeht die Helligkeit weit ueber Vanilla (bis 1500% — taghelle Hoehlen & Nacht). Level ueber EDIT waehlbar!",
        "QOL", fbK, "BRIGHTNESS", () -> c.fullbright, v -> c.fullbright = v));
    allMods.add(new ModEntry("chunk_borders", "Chunk Borders", "Survival chunk grid",
        "Blendet Chunk-Grenzen per 1-Klick ein — ideal fuer Survival-Farmen, Basen und Slime-Chunks.",
        "SURVIVAL", () -> "F3+G", null, () -> c.chunkBorders, v -> c.chunkBorders = v));
  }

  @Override
  public boolean isPauseScreen() { return false; }

  @Override
  public boolean mouseScrolled(double mx, double my, double horiz, double vert) {
    if (configModal != null) return true;
    scrollOffset = Math.max(0, Math.min(maxScroll, scrollOffset - (int) (vert * 30)));
    return true;
  }

  @Override
  public void extractRenderState(GuiGraphicsExtractor g) {
    zones.clear();
    pendingTooltipTitle = null;
    pendingTooltipBody = null;
    pendingTooltipHint = null;
    String frameHoverId = null;

    if (minecraft != null && minecraft.mouseHandler != null && minecraft.getWindow() != null) {
      lastMouseX = minecraft.mouseHandler.getScaledXPos(minecraft.getWindow());
      lastMouseY = minecraft.mouseHandler.getScaledYPos(minecraft.getWindow());
    }

    int panelW = Math.min(width - 24, 668);
    int panelH = Math.min(height - 20, 404);
    int px = (width - panelW) / 2;
    int py = (height - panelH) / 2;
    int sideW = 132;
    int contentX = px + sideW;
    int contentW = panelW - sideW;

    g.fill(0, 0, width, height, 0x9906040A);
    g.fill(px - 3, py - 3, px + panelW + 3, py + panelH + 3, 0x55000000);
    g.fill(px, py, px + panelW, py + panelH, 0xF5110D1A);
    g.outline(px, py, panelW, panelH, 0x889D4EDD);

    // Sidebar
    g.fill(px + 1, py + 1, px + sideW, py + panelH - 1, 0xFF161022);
    g.fill(px + sideW, py + 1, px + sideW + 1, py + panelH - 1, 0x449D4EDD);

    g.fill(px + 12, py + 12, px + 34, py + 34, 0xFF8B3DFF);
    g.centeredText(font, LukaText.bold("V"), px + 23, py + 19, 0xFFFFFFFF);
    g.text(font, LukaText.bold("VEX"), px + 40, py + 14, 0xFFFFFFFF, true);
    g.text(font, LukaText.ui("26.4 Client"), px + 40, py + 24, 0xFFA495C4, false);

    int tabY = py + 48;
    for (int i = 0; i < TABS.length; i++) {
      final int idx = i;
      boolean active = (selectedTab == i);
      boolean over = configModal == null && inRect(lastMouseX, lastMouseY, px + 8, tabY, sideW - 16, 22);
      g.fill(px + 8, tabY, px + sideW - 8, tabY + 22, active ? 0xFF2B1B47 : (over ? 0xFF1F1630 : 0x00000000));
      if (active) g.fill(px + 8, tabY + 3, px + 10, tabY + 19, 0xFFC77DFF);
      g.text(font, active ? LukaText.bold(TABS[i]) : LukaText.ui(TABS[i]),
          px + 18, tabY + 7, active ? 0xFFFFFFFF : 0xFFA59AB8, active);
      if (configModal == null) {
        zones.add(new ClickZone(px + 8, tabY, sideW - 16, 22, () -> {
          selectedTab = idx;
          scrollOffset = 0;
          if (idx == 5) LukaCapes.refresh();
        }));
      }
      tabY += 25;
    }

    int bY = py + panelH - 84;
    String styleName = LukaConfig.INSTANCE.hudStyle == 0 ? "STYLE: GLASS"
        : (LukaConfig.INSTANCE.hudStyle == 1 ? "STYLE: MINIMAL" : "STYLE: TEXT");
    drawSideAction(g, px + 8, bY, sideW - 16, 20, styleName, false, () -> {
      LukaConfig.INSTANCE.hudStyle = (LukaConfig.INSTANCE.hudStyle + 1) % 3;
      LukaConfig.save();
    });
    drawSideAction(g, px + 8, bY + 24, sideW - 16, 22, "HUD EDITOR", true,
        () -> minecraft.gui.setScreen(new LukaHudEditorScreen(this)));
    drawSideAction(g, px + 8, bY + 50, sideW - 16, 20, "VIDEO / FPS", false,
        () -> minecraft.gui.setScreen(new VideoSettingsScreen(this, minecraft, minecraft.options)));

    // Search bar
    int barX = contentX + 14, barY = py + 12, barW = contentW - 28, barH = 24;
    g.fill(barX, barY, barX + barW, barY + barH, 0xFF191326);
    g.outline(barX, barY, barW, barH, searchQuery.isEmpty() ? 0x554E3A73 : 0xFF9D4EDD);
    String displaySearch = searchQuery.isEmpty()
        ? "Search modules or keybinds (e.g. F6, V, M, Mouse 4)..."
        : searchQuery + ((System.currentTimeMillis() / 500) % 2 == 0 ? "_" : "");
    g.text(font, LukaText.ui(displaySearch), barX + 10, barY + 8,
        searchQuery.isEmpty() ? 0xFF7B7091 : 0xFFFFFFFF, false);
    if (!searchQuery.isEmpty()) {
      int clrX = barX + barW - 22;
      g.centeredText(font, LukaText.bold("x"), clrX + 9, barY + 8, 0xFFC77DFF);
      if (configModal == null) zones.add(new ClickZone(clrX, barY, 22, barH, () -> { searchQuery = ""; scrollOffset = 0; }));
    }

    int bodyX = contentX + 14, bodyY = py + 44, bodyW = contentW - 28, bodyH = panelH - 72;

    if (selectedTab == 5 && searchQuery.trim().isEmpty()) {
      drawCapesTab(g, bodyX, bodyY, bodyW, bodyH);
    } else {
      frameHoverId = drawModulesAndKeybinds(g, bodyX, bodyY, bodyW, bodyH);
    }

    // Footer
    int fy = py + panelH - 22;
    g.fill(contentX + 1, fy, px + panelW - 1, py + panelH - 1, 0xFF151020);
    g.fill(contentX + 1, fy, px + panelW - 1, fy + 1, 0x449D4EDD);
    g.text(font, LukaText.ui("[M] World Map   [Y] Minimap   [U] Waypoints   [G] Fullbright   [V] Zoom   |   Scroll for more"),
        contentX + 14, fy + 7, 0xFF9E92B8, false);

    if (frameHoverId == null) { hoveredId = null; hoverStartMs = 0L; }
    else if (!frameHoverId.equals(hoveredId)) { hoveredId = frameHoverId; hoverStartMs = System.currentTimeMillis(); }

    if (configModal != null) drawConfigModal(g, px, py, panelW, panelH);
    else if (pendingTooltipTitle != null) drawTooltipBox(g, (int) lastMouseX + 12, (int) lastMouseY + 12, pendingTooltipTitle, pendingTooltipBody, pendingTooltipHint);
  }

  private void drawCapesTab(GuiGraphicsExtractor g, int bodyX, int bodyY, int bodyW, int bodyH) {
    // Top action strip for Custom Capes folder
    g.text(font, LukaText.bold("CAPES  —  0 FPS Overhead"), bodyX, bodyY + 4, 0xFFFFFFFF, true);
    int openW = 118, refW = 68;
    int rx = bodyX + bodyW - refW;
    int ox = rx - openW - 6;
    drawMiniBtn(g, ox, bodyY, openW, 18, "OPEN CAPES FOLDER", true, LukaCapes::openCapesFolder);
    drawMiniBtn(g, rx, bodyY, refW, 18, "REFRESH", false, () -> { LukaCapes.invalidateCache(); LukaCapes.refresh(); });

    List<LukaCapes.CapeEntry> capes = LukaCapes.all();
    int cols = 3, gap = 10;
    int cardW = (bodyW - gap * (cols - 1)) / cols;
    int cardH = 74;
    int gridY = bodyY + 26;
    int rows = (capes.size() + cols - 1) / cols;
    maxScroll = Math.max(0, rows * (cardH + 10) - (bodyH - 26));
    if (scrollOffset > maxScroll) scrollOffset = maxScroll;

    String active = LukaConfig.INSTANCE.activeCape;
    for (int i = 0; i < capes.size(); i++) {
      LukaCapes.CapeEntry ce = capes.get(i);
      int col = i % cols, row = i / cols;
      int cx = bodyX + col * (cardW + gap);
      int cy = gridY + row * (cardH + 10) - scrollOffset;
      if (cy + cardH < gridY || cy > bodyY + bodyH) continue;

      boolean equipped = ce.id.equals(active);
      boolean over = inRect(lastMouseX, lastMouseY, cx, cy, cardW, cardH);
      g.fill(cx, cy, cx + cardW, cy + cardH, equipped ? 0xFF2B1C4C : (over ? 0xFF211933 : 0xFF171224));
      g.outline(cx, cy, cardW, cardH, equipped ? 0xFFC77DFF : (over ? 0xFF564080 : 0xFF2D2342));

      // Mini visual cape swatch preview on left
      int swX = cx + 10, swY = cy + 10, swW = 28, swH = 44;
      g.fill(swX, swY, swX + swW, swY + swH / 2, ce.previewTop);
      g.fill(swX, swY + swH / 2, swX + swW, swY + swH, ce.previewBottom);
      g.outline(swX, swY, swW, swH, ce.previewAccent);

      g.text(font, LukaText.bold(trim(ce.name, cardW - 52)), cx + 46, cy + 14, 0xFFFFFFFF, true);
      g.text(font, LukaText.ui(ce.custom ? "Custom .png" : "Built-in Cape"), cx + 46, cy + 28, 0xFFA495C4, false);
      int badgeW = equipped ? 58 : 44;
      g.fill(cx + 46, cy + 44, cx + 46 + badgeW, cy + 58, equipped ? 0xFF9D4EDD : 0xFF2B223D);
      g.centeredText(font, LukaText.bold(equipped ? "EQUIPPED" : "EQUIP"), cx + 46 + badgeW / 2, cy + 47, 0xFFFFFFFF);

      zones.add(new ClickZone(cx, cy, cardW, cardH, () -> {
        LukaConfig.INSTANCE.activeCape = ce.id;
        LukaConfig.save();
        LukaCapes.invalidateCache();
      }));
    }
  }

  private String drawModulesAndKeybinds(GuiGraphicsExtractor g, int bodyX, int bodyY, int bodyW, int bodyH) {
    String frameHoverId = null;
    String normQuery = normalizeKey(searchQuery);
    boolean keybindTab = (selectedTab == 6);
    boolean searching = !searchQuery.trim().isEmpty();

    List<ModEntry> matchedMods = new ArrayList<>();
    if (!keybindTab) {
      String filterCat = TABS[selectedTab];
      for (ModEntry m : allMods) {
        if (!searching && selectedTab != 0 && !filterCat.equals(m.category)) continue;
        if (searching && !matchesMod(m, searchQuery, normQuery)) continue;
        matchedMods.add(m);
      }
    }

    List<KeyMapping> matchedKeys = new ArrayList<>();
    if ((keybindTab || searching) && minecraft != null && minecraft.options != null) {
      for (KeyMapping km : minecraft.options.keyMappings) {
        if (km.isUnbound()) continue;
        String keyStr = km.getTranslatedKeyMessage().getString();
        String nameStr = Component.translatable(km.getName()).getString();
        if (keybindTab && !searching) matchedKeys.add(km);
        else if (matchesKeyQuery(keyStr, nameStr, searchQuery, normQuery)) matchedKeys.add(km);
      }
    }

    // Spacious 2-column card layout — zero text overlap!
    int cols = 2, gap = 10;
    int cardW = (bodyW - gap) / cols;
    int cardH = 54;
    int modRows = (matchedMods.size() + cols - 1) / cols;
    int modSectionH = modRows > 0 ? (modRows * (cardH + 8) + 4) : 0;
    int keyRowH = 24;
    int keyHeaderH = !matchedKeys.isEmpty() ? 20 : 0;
    int totalContentH = modSectionH + keyHeaderH + matchedKeys.size() * (keyRowH + 4);
    maxScroll = Math.max(0, totalContentH - bodyH);
    if (scrollOffset > maxScroll) scrollOffset = maxScroll;

    for (int i = 0; i < matchedMods.size(); i++) {
      ModEntry m = matchedMods.get(i);
      int col = i % cols, row = i / cols;
      int cx = bodyX + col * (cardW + gap);
      int cy = bodyY + row * (cardH + 8) - scrollOffset;
      if (cy + cardH < bodyY || cy > bodyY + bodyH) continue;

      boolean on = m.getter.getAsBoolean();
      boolean over = configModal == null && inRect(lastMouseX, lastMouseY, cx, cy, cardW, cardH);
      if (over) {
        frameHoverId = m.id;
        if (m.id.equals(hoveredId) && System.currentTimeMillis() - hoverStartMs >= 350L) {
          pendingTooltipTitle = m.name;
          pendingTooltipBody = m.fullDesc;
          String kl = m.keyLabel.get();
          pendingTooltipHint = (kl != null && !kl.isEmpty() ? ("Keybind: [" + kl + "]  |  ") : "") + m.category;
        }
      }

      int bgCol = on ? (over ? 0xFF312054 : 0xFF24183E) : (over ? 0xFF201830 : 0xFF171224);
      int brCol = on ? 0xFFA855F7 : (over ? 0xFF564080 : 0xFF2D2342);
      g.fill(cx, cy, cx + cardW, cy + cardH, bgCol);
      g.outline(cx, cy, cardW, cardH, brCol);
      if (on) g.fill(cx, cy, cx + 2, cy + cardH, 0xFFC77DFF);

      // Row 1: Title + ON/OFF pill
      g.text(font, LukaText.bold(trim(m.name, cardW - 56)), cx + 10, cy + 8, 0xFFFFFFFF, true);
      int pillW = 30;
      g.fill(cx + cardW - pillW - 8, cy + 7, cx + cardW - 8, cy + 19, on ? 0xFF9D4EDD : 0xFF2B223D);
      g.centeredText(font, LukaText.bold(on ? "ON" : "OFF"), cx + cardW - pillW / 2 - 8, cy + 9, on ? 0xFFFFFFFF : 0xFF8C82A0);

      // Row 2: Subtitle
      g.text(font, LukaText.ui(trim(m.shortDesc, cardW - 20)), cx + 10, cy + 23, 0xFFA99EC2, false);

      // Row 3: Keybind badge (left) + EDIT button (right)
      String kl = m.keyLabel.get();
      if (kl != null && !kl.isEmpty()) {
        g.text(font, LukaText.ui("Key: " + kl), cx + 10, cy + 38, 0xFFC77DFF, false);
      } else {
        g.text(font, LukaText.ui(m.category), cx + 10, cy + 38, 0xFF72688A, false);
      }

      // IMPORTANT: Add CARD toggle zone FIRST, then EDIT button zone LAST so EDIT takes click priority!
      if (configModal == null) {
        zones.add(new ClickZone(cx, cy, cardW, cardH, () -> {
          m.setter.accept(!m.getter.getAsBoolean());
          LukaConfig.save();
          LukaClient26.applyOptionModules(minecraft);
        }));
      }

      if (m.configId != null) {
        int gx = cx + cardW - 50, gy = cy + 35, gw = 42, gh = 14;
        boolean overEdit = configModal == null && inRect(lastMouseX, lastMouseY, gx, gy, gw, gh);
        g.fill(gx, gy, gx + gw, gy + gh, overEdit ? 0xFF7B2CBF : 0xFF352359);
        g.outline(gx, gy, gw, gh, overEdit ? 0xFFFFFFFF : 0xFF8B5CF6);
        g.centeredText(font, LukaText.bold("EDIT"), gx + gw / 2, gy + 3, 0xFFFFFFFF);
        if (configModal == null) {
          zones.add(new ClickZone(gx, gy, gw, gh, () -> configModal = m.configId));
        }
      }
    }

    if (!matchedKeys.isEmpty()) {
      int ky = bodyY + modSectionH - scrollOffset;
      if (ky >= bodyY - 4 && ky <= bodyY + bodyH - 12) {
        g.text(font, LukaText.bold("KEYBINDS (" + matchedKeys.size() + ")  —  click to open Controls"),
            bodyX, ky + 4, 0xFFC77DFF, true);
      }
      ky += keyHeaderH;
      for (KeyMapping km : matchedKeys) {
        if (ky + keyRowH >= bodyY && ky <= bodyY + bodyH) {
          String label = Component.translatable(km.getName()).getString();
          String keyBadge = km.getTranslatedKeyMessage().getString();
          boolean over = configModal == null && inRect(lastMouseX, lastMouseY, bodyX, ky, bodyW, keyRowH);
          g.fill(bodyX, ky, bodyX + bodyW, ky + keyRowH, over ? 0xFF241A3B : 0xFF171224);
          g.outline(bodyX, ky, bodyW, keyRowH, over ? 0xFF9D4EDD : 0xFF2B2240);
          g.text(font, LukaText.ui(trim(label, bodyW - 105)), bodyX + 8, ky + 8, 0xFFEDE7FA, false);
          int kw = Math.max(40, font.width(LukaText.bold(keyBadge)) + 14);
          g.fill(bodyX + bodyW - kw - 6, ky + 4, bodyX + bodyW - 6, ky + keyRowH - 4, 0xFF392363);
          g.centeredText(font, LukaText.bold(keyBadge), bodyX + bodyW - kw / 2 - 6, ky + 8, 0xFFFFFFFF);
          if (configModal == null) {
            zones.add(new ClickZone(bodyX, ky, bodyW, keyRowH,
                () -> minecraft.gui.setScreen(new KeyBindsScreen(this, minecraft.options))));
          }
        }
        ky += keyRowH + 4;
      }
    } else if (matchedMods.isEmpty()) {
      g.centeredText(font, LukaText.ui("No modules or keybinds match \"" + searchQuery + "\""),
          bodyX + bodyW / 2, bodyY + 40, 0xFF8C82A0);
    }

    // Subtle scrollbar track on right edge when scrollable
    if (maxScroll > 0) {
      int sbX = bodyX + bodyW + 4;
      int thumbH = Math.max(24, bodyH * bodyH / (bodyH + maxScroll));
      int thumbY = bodyY + (bodyH - thumbH) * scrollOffset / maxScroll;
      g.fill(sbX, bodyY, sbX + 3, bodyY + bodyH, 0x33FFFFFF);
      g.fill(sbX, thumbY, sbX + 3, thumbY + thumbH, 0xAA9D4EDD);
    }
    return frameHoverId;
  }

  private void drawConfigModal(GuiGraphicsExtractor g, int px, int py, int panelW, int panelH) {
    g.fill(px, py, px + panelW, py + panelH, 0xBB08060F);
    LukaConfig c = LukaConfig.INSTANCE;
    List<Object[]> rows = new ArrayList<>();
    String title = configModal + " SETTINGS";
    switch (configModal) {
      case "FPS" -> {
        title = "FPS COUNTER SETTINGS";
        rows.add(new Object[] { "Show \"FPS\" Label", c.fpsShowLabel, (Runnable) () -> c.fpsShowLabel = !c.fpsShowLabel });
        rows.add(new Object[] { "Label After Number (1420 FPS)", c.fpsSuffix, (Runnable) () -> c.fpsSuffix = !c.fpsSuffix });
      }
      case "CPS" -> {
        title = "CPS COUNTER SETTINGS";
        rows.add(new Object[] { "Show \"CPS\" Label", c.cpsShowLabel, (Runnable) () -> c.cpsShowLabel = !c.cpsShowLabel });
        rows.add(new Object[] { "Show Right Click (LMB | RMB)", c.cpsShowRmb, (Runnable) () -> c.cpsShowRmb = !c.cpsShowRmb });
        rows.add(new Object[] { "Label After Number (12 CPS)", c.cpsSuffix, (Runnable) () -> c.cpsSuffix = !c.cpsSuffix });
      }
      case "PING" -> {
        title = "PING DISPLAY SETTINGS";
        rows.add(new Object[] { "Show \"PING\" Label", c.pingShowLabel, (Runnable) () -> c.pingShowLabel = !c.pingShowLabel });
        rows.add(new Object[] { "Show \"ms\" Unit", c.pingShowUnit, (Runnable) () -> c.pingShowUnit = !c.pingShowUnit });
      }
      case "COORDS" -> {
        title = "COORDINATES SETTINGS";
        rows.add(new Object[] { "Show X Coordinate", c.coordShowX, (Runnable) () -> c.coordShowX = !c.coordShowX });
        rows.add(new Object[] { "Show Y Coordinate", c.coordShowY, (Runnable) () -> c.coordShowY = !c.coordShowY });
        rows.add(new Object[] { "Show Z Coordinate", c.coordShowZ, (Runnable) () -> c.coordShowZ = !c.coordShowZ });
        rows.add(new Object[] { "Show Axis Labels (X: / Y: / Z:)", c.coordShowLabels, (Runnable) () -> c.coordShowLabels = !c.coordShowLabels });
        rows.add(new Object[] { "Show Direction [N/E/S/W]", c.coordShowDir, (Runnable) () -> c.coordShowDir = !c.coordShowDir });
        rows.add(new Object[] { "Show Nether / Overworld", c.coordShowNether, (Runnable) () -> c.coordShowNether = !c.coordShowNether });
        rows.add(new Object[] { "Compact Single-Line", c.coordCompact, (Runnable) () -> c.coordCompact = !c.coordCompact });
      }
      case "ANGLE" -> {
        title = "VIEW ANGLE SETTINGS";
        rows.add(new Object[] { "Show \"ANGLE\" Label", c.angleShowLabel, (Runnable) () -> c.angleShowLabel = !c.angleShowLabel });
        rows.add(new Object[] { "Show Yaw (Horizontal)", c.angleShowYaw, (Runnable) () -> c.angleShowYaw = !c.angleShowYaw });
        rows.add(new Object[] { "Show Pitch (Vertical)", c.angleShowPitch, (Runnable) () -> c.angleShowPitch = !c.angleShowPitch });
        rows.add(new Object[] { "Show Cardinal [N / SE / ...]", c.angleShowCardinal, (Runnable) () -> c.angleShowCardinal = !c.angleShowCardinal });
        rows.add(new Object[] { "Show Decimals (45.2°)", c.angleShowDecimals, (Runnable) () -> c.angleShowDecimals = !c.angleShowDecimals });
      }
      case "ARMOR" -> {
        title = "ARMOR HUD SETTINGS";
        rows.add(new Object[] { "Show Durability %", c.armorShowPercent, (Runnable) () -> c.armorShowPercent = !c.armorShowPercent });
        rows.add(new Object[] { "Show Armor Icons", c.armorShowIcons, (Runnable) () -> c.armorShowIcons = !c.armorShowIcons });
      }
      case "COUNTERS" -> {
        title = "PVP COUNTERS SETTINGS";
        rows.add(new Object[] { "Show Totems", c.countersShowTotems, (Runnable) () -> c.countersShowTotems = !c.countersShowTotems });
        rows.add(new Object[] { "Show Ender Pearls", c.countersShowPearls, (Runnable) () -> c.countersShowPearls = !c.countersShowPearls });
        rows.add(new Object[] { "Show Golden Apples", c.countersShowGapples, (Runnable) () -> c.countersShowGapples = !c.countersShowGapples });
        rows.add(new Object[] { "Show Arrows", c.countersShowArrows, (Runnable) () -> c.countersShowArrows = !c.countersShowArrows });
      }
      case "POTIONS" -> {
        title = "POTION HUD SETTINGS";
        rows.add(new Object[] { "Show Effect Name", c.potionsShowName, (Runnable) () -> c.potionsShowName = !c.potionsShowName });
        rows.add(new Object[] { "Show Effect Level (II)", c.potionsShowLevel, (Runnable) () -> c.potionsShowLevel = !c.potionsShowLevel });
        rows.add(new Object[] { "Show Remaining Duration", c.potionsShowDuration, (Runnable) () -> c.potionsShowDuration = !c.potionsShowDuration });
      }
      case "KEYS" -> {
        title = "KEYSTROKES SETTINGS";
        rows.add(new Object[] { "Show Mouse Buttons (LMB/RMB)", c.keystrokesShowMouse, (Runnable) () -> c.keystrokesShowMouse = !c.keystrokesShowMouse });
        rows.add(new Object[] { "Show Spacebar", c.keystrokesShowSpace, (Runnable) () -> c.keystrokesShowSpace = !c.keystrokesShowSpace });
      }
      case "SPEED" -> {
        title = "SPEED HUD SETTINGS";
        rows.add(new Object[] { "Show \"SPEED\" Label", c.speedShowLabel, (Runnable) () -> c.speedShowLabel = !c.speedShowLabel });
        rows.add(new Object[] { "Show \"b/s\" Unit", c.speedShowUnit, (Runnable) () -> c.speedShowUnit = !c.speedShowUnit });
      }
      case "CLOCK" -> {
        title = "CLOCK SETTINGS";
        rows.add(new Object[] { "Show \"TIME\" Label", c.clockShowLabel, (Runnable) () -> c.clockShowLabel = !c.clockShowLabel });
        rows.add(new Object[] { "Show Seconds (HH:mm:ss)", c.clockShowSeconds, (Runnable) () -> c.clockShowSeconds = !c.clockShowSeconds });
      }
      case "SERVER" -> {
        title = "SERVER IP SETTINGS";
        rows.add(new Object[] { "Show \"SERVER\" Label", c.serverShowLabel, (Runnable) () -> c.serverShowLabel = !c.serverShowLabel });
      }
      case "MEM" -> {
        title = "MEMORY HUD SETTINGS";
        rows.add(new Object[] { "Show \"RAM\" Label", c.memShowLabel, (Runnable) () -> c.memShowLabel = !c.memShowLabel });
        rows.add(new Object[] { "Show MB instead of %", c.memShowMb, (Runnable) () -> c.memShowMb = !c.memShowMb });
      }
      case "SESSION" -> {
        title = "SESSION TIMER TEXT";
        rows.add(new Object[] { "Show \"PLAYED\" Label", c.sessionShowLabel, (Runnable) () -> c.sessionShowLabel = !c.sessionShowLabel });
      }
      case "DAY" -> {
        title = "DAY COUNTER SETTINGS";
        rows.add(new Object[] { "Show \"DAY\" Label", c.dayShowLabel, (Runnable) () -> c.dayShowLabel = !c.dayShowLabel });
        rows.add(new Object[] { "Show In-Game Time (06:00)", c.dayShowTime, (Runnable) () -> c.dayShowTime = !c.dayShowTime });
      }
      case "TARGET" -> {
        title = "TARGET INFO (LOOK-AT)";
        rows.add(new Object[] { "Show Blocks", c.targetShowBlocks, (Runnable) () -> c.targetShowBlocks = !c.targetShowBlocks });
        rows.add(new Object[] { "Show Mobs / Entities", c.targetShowMobs, (Runnable) () -> c.targetShowMobs = !c.targetShowMobs });
        rows.add(new Object[] { "Show Mob Health (HP Bar)", c.targetShowHealth, (Runnable) () -> c.targetShowHealth = !c.targetShowHealth });
        rows.add(new Object[] { "Show Block Icon", c.targetShowIcon, (Runnable) () -> c.targetShowIcon = !c.targetShowIcon });
        rows.add(new Object[] { "Show Mod Name (Minecraft)", c.targetShowMod, (Runnable) () -> c.targetShowMod = !c.targetShowMod });
      }
      case "BRIGHTNESS" -> {
        title = "BRIGHTNESS BOOST LEVEL";
        rows.add(new Object[] { "200% (Soft Night Boost)", Math.abs(c.brightnessLevel - 2.0) < 0.1, (Runnable) () -> { c.brightnessLevel = 2.0; c.fullbright = true; } });
        rows.add(new Object[] { "500% (Bright Caves)", Math.abs(c.brightnessLevel - 5.0) < 0.1, (Runnable) () -> { c.brightnessLevel = 5.0; c.fullbright = true; } });
        rows.add(new Object[] { "1000% (Fullbright)", Math.abs(c.brightnessLevel - 10.0) < 0.1, (Runnable) () -> { c.brightnessLevel = 10.0; c.fullbright = true; } });
        rows.add(new Object[] { "1500% (Max Daylight)", Math.abs(c.brightnessLevel - 15.0) < 0.1, (Runnable) () -> { c.brightnessLevel = 15.0; c.fullbright = true; } });
      }
      case "REACH" -> {
        title = "REACH RING SETTINGS";
        rows.add(new Object[] { "Show 3.0-Block Reach Ring Around Target", c.reach3dLine, (Runnable) () -> c.reach3dLine = !c.reach3dLine });
        rows.add(new Object[] { "Players Only (Ignore Mobs)", c.reachPlayersOnly, (Runnable) () -> c.reachPlayersOnly = !c.reachPlayersOnly });
        rows.add(new Object[] { "Show HUD Distance Box", c.reachShowHudBox, (Runnable) () -> c.reachShowHudBox = !c.reachShowHudBox });
        rows.add(new Object[] { "Show \"REACH\" HUD Label", c.reachShowLabel, (Runnable) () -> c.reachShowLabel = !c.reachShowLabel });
        rows.add(new Object[] { "Show Needed Distance (-0.42 b / HIT!)", c.reachShowDelta, (Runnable) () -> c.reachShowDelta = !c.reachShowDelta });
      }
      case "CPVP" -> {
        title = "CRYSTAL PVP SETTINGS";
        rows.add(new Object[] { "Low Fire (Lower Fire Overlay)", c.cpvpLowFire, (Runnable) () -> c.cpvpLowFire = !c.cpvpLowFire });
        rows.add(new Object[] { "No Totem Pop Particles (+FPS)", c.cpvpNoTotemParticles, (Runnable) () -> c.cpvpNoTotemParticles = !c.cpvpNoTotemParticles });
        rows.add(new Object[] { "No Crystal / Anchor Explosions (+FPS)", c.cpvpNoExplosionParticles, (Runnable) () -> c.cpvpNoExplosionParticles = !c.cpvpNoExplosionParticles });
        rows.add(new Object[] { "Hide Totem Pop Screen Animation", c.cpvpNoTotemAnim, (Runnable) () -> c.cpvpNoTotemAnim = !c.cpvpNoTotemAnim });
      }
      case "CRIT" -> {
        title = "CRIT INDICATOR SETTINGS";
        rows.add(new Object[] { "Show \"★ CRIT\" Below Crosshair", c.critNearCrosshair, (Runnable) () -> c.critNearCrosshair = !c.critNearCrosshair });
        rows.add(new Object[] { "Show Draggable HUD Box", c.critShowBox, (Runnable) () -> c.critShowBox = !c.critShowBox });
        rows.add(new Object[] { "Require Full Cooldown (>90%)", c.critRequireCooldown, (Runnable) () -> c.critRequireCooldown = !c.critRequireCooldown });
        rows.add(new Object[] { "Only When Aiming at Target", c.critOnlyOnTarget, (Runnable) () -> c.critOnlyOnTarget = !c.critOnlyOnTarget });
      }
      case "HITBOX" -> {
        title = "CUSTOM HITBOXES";
        String colorName = switch (c.hitboxColorMode) {
          case 0 -> "Reach-Dynamic (Green <= 3b)";
          case 1 -> "Luka Violet";
          case 2 -> "Pure White";
          case 3 -> "Cyber Cyan";
          default -> "Crimson Red";
        };
        rows.add(new Object[] { "Color: " + colorName, true, (Runnable) () -> c.hitboxColorMode = (c.hitboxColorMode + 1) % 5 });
        rows.add(new Object[] { "Players Only (Hide Mobs)", c.hitboxPlayersOnly, (Runnable) () -> c.hitboxPlayersOnly = !c.hitboxPlayersOnly });
        rows.add(new Object[] { "Hide Own Hitbox (F5)", c.hitboxHideSelf, (Runnable) () -> c.hitboxHideSelf = !c.hitboxHideSelf });
        rows.add(new Object[] { "Subtle Translucent Fill", c.hitboxFill, (Runnable) () -> c.hitboxFill = !c.hitboxFill });
        rows.add(new Object[] { "Show Eye-Level Line", c.hitboxEyeLine, (Runnable) () -> c.hitboxEyeLine = !c.hitboxEyeLine });
        rows.add(new Object[] { "Show Look Direction Ray", c.hitboxLookVector, (Runnable) () -> c.hitboxLookVector = !c.hitboxLookVector });
      }
    }

    int mw = 290, mh = 68 + rows.size() * 24;
    int mx = px + (panelW - mw) / 2, my = py + (panelH - mh) / 2;
    g.fill(mx, my, mx + mw, my + mh, 0xFF161124);
    g.outline(mx, my, mw, mh, 0xFFC77DFF);
    g.text(font, LukaText.bold(title), mx + 12, my + 11, 0xFFFFFFFF, true);

    int ry = my + 32;
    for (Object[] r : rows) {
      ry = drawModalToggle(g, mx + 12, ry, mw - 24, (String) r[0], (Boolean) r[1], (Runnable) r[2]);
    }

    int dx = mx + mw / 2 - 44, dy = my + mh - 28;
    g.fill(dx, dy, dx + 88, dy + 18, 0xFF8B3DFF);
    drawCentered(g, LukaText.bold("DONE"), dx + 44, dy + 5, 0xFFFFFFFF);
    zones.add(new ClickZone(dx, dy, 88, 18, () -> { LukaConfig.save(); configModal = null; }));
  }

  private void drawCentered(GuiGraphicsExtractor g, Component comp, int cx, int y, int col) {
    g.text(font, comp, cx - font.width(comp) / 2, y, col, false);
  }

  private int drawModalToggle(GuiGraphicsExtractor g, int x, int y, int w, String label, boolean on, Runnable toggle) {
    g.fill(x, y, x + w, y + 20, on ? 0xFF271B44 : 0xFF1C162B);
    g.outline(x, y, w, 20, on ? 0xFF9D4EDD : 0xFF32274A);
    g.text(font, LukaText.ui(label), x + 8, y + 6, 0xFFEDE7FA, false);
    g.fill(x + w - 34, y + 4, x + w - 6, y + 16, on ? 0xFF9D4EDD : 0xFF2E2542);
    drawCentered(g, LukaText.bold(on ? "ON" : "OFF"), x + w - 20, y + 6, on ? 0xFFFFFFFF : 0xFF8C82A0);
    zones.add(new ClickZone(x, y, w, 20, () -> { toggle.run(); LukaConfig.save(); }));
    return y + 24;
  }

  private void drawMiniBtn(GuiGraphicsExtractor g, int x, int y, int w, int h, String label, boolean accent, Runnable action) {
    boolean over = inRect(lastMouseX, lastMouseY, x, y, w, h);
    g.fill(x, y, x + w, y + h, accent ? (over ? 0xFF9D4EDD : 0xFF7B2CBF) : (over ? 0xFF2A1E44 : 0xFF1F1730));
    g.outline(x, y, w, h, accent ? 0xFFC77DFF : 0xFF47376B);
    drawCentered(g, LukaText.bold(label), x + w / 2, y + (h - 8) / 2, 0xFFFFFFFF);
    zones.add(new ClickZone(x, y, w, h, action));
  }

  private void drawTooltipBox(GuiGraphicsExtractor g, int tx, int ty, String title, String body, String hint) {
    int maxW = 220;
    List<String> wrapped = wrapText(body, maxW - 16);
    int boxW = maxW, boxH = 22 + wrapped.size() * 11 + 14;
    if (tx + boxW > width - 8) tx = width - boxW - 8;
    if (ty + boxH > height - 8) ty = height - boxH - 8;
    g.fill(tx, ty, tx + boxW, ty + boxH, 0xF5150F24);
    g.outline(tx, ty, boxW, boxH, 0xFFC77DFF);
    g.text(font, LukaText.bold(title), tx + 8, ty + 6, 0xFFFFFFFF, true);
    int cy = ty + 19;
    for (String line : wrapped) { g.text(font, LukaText.ui(line), tx + 8, cy, 0xFFD2C7E8, false); cy += 11; }
    g.text(font, LukaText.ui(hint), tx + 8, cy + 3, 0xFFA58AD9, false);
  }

  private List<String> wrapText(String text, int maxW) {
    List<String> out = new ArrayList<>();
    StringBuilder line = new StringBuilder();
    for (String word : text.split(" ")) {
      String next = line.length() == 0 ? word : (line + " " + word);
      if (font.width(LukaText.ui(next)) > maxW && line.length() > 0) {
        out.add(line.toString()); line = new StringBuilder(word);
      } else line = new StringBuilder(next);
    }
    if (line.length() > 0) out.add(line.toString());
    return out;
  }

  private void drawSideAction(GuiGraphicsExtractor g, int x, int y, int w, int h, String label, boolean accent, Runnable action) {
    boolean over = configModal == null && inRect(lastMouseX, lastMouseY, x, y, w, h);
    g.fill(x, y, x + w, y + h, accent ? (over ? 0xFF9D4EDD : 0xFF7B2CBF) : (over ? 0xFF281E3E : 0xFF1F1730));
    g.outline(x, y, w, h, accent ? 0xFFC77DFF : 0xFF3E305C);
    drawCentered(g, LukaText.bold(label), x + w / 2, y + (h - 8) / 2, 0xFFFFFFFF);
    if (configModal == null) zones.add(new ClickZone(x, y, w, h, action));
  }

  private static boolean inRect(double mx, double my, int x, int y, int w, int h) {
    return mx >= x && mx <= x + w && my >= y && my <= y + h;
  }

  private static String normalizeKey(String s) {
    return s == null ? "" : s.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
  }

  private static boolean matchesMod(ModEntry m, String raw, String norm) {
    String q = raw.trim().toLowerCase(Locale.ROOT);
    if (m.name.toLowerCase(Locale.ROOT).contains(q)
        || m.shortDesc.toLowerCase(Locale.ROOT).contains(q)
        || m.fullDesc.toLowerCase(Locale.ROOT).contains(q)
        || m.category.toLowerCase(Locale.ROOT).contains(q)) return true;
    String kl = m.keyLabel.get();
    return kl != null && !kl.isEmpty() && !norm.isEmpty() && normalizeKey(kl).contains(norm);
  }

  private static boolean matchesKeyQuery(String keyStr, String nameStr, String raw, String norm) {
    String q = raw.trim().toLowerCase(Locale.ROOT);
    if (nameStr.toLowerCase(Locale.ROOT).contains(q)) return true;
    if (norm.isEmpty()) return false;
    String nk = normalizeKey(keyStr);
    return nk.equals(norm) || (norm.length() >= 2 && nk.contains(norm));
  }

  private String trim(String s, int maxW) {
    if (font.width(LukaText.ui(s)) <= maxW) return s;
    while (s.length() > 3 && font.width(LukaText.ui(s + "..")) > maxW) s = s.substring(0, s.length() - 1);
    return s + "..";
  }

  @Override
  public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
    if (event.isLeftMouse()) {
      for (int i = zones.size() - 1; i >= 0; i--) {
        ClickZone z = zones.get(i);
        if (z.contains(event.x(), event.y())) {
          z.action.run();
          return true;
        }
      }
    }
    return super.mouseClicked(event, doubleClick);
  }

  @Override
  public boolean charTyped(CharacterEvent event) {
    if (configModal != null) return true;
    if (event.isAllowedChatCharacter() && searchQuery.length() < 32) {
      searchQuery += event.codepointAsString();
      scrollOffset = 0;
      return true;
    }
    return super.charTyped(event);
  }

  @Override
  public boolean keyPressed(KeyEvent event) {
    int key = event.key();
    if (key == 256) {
      if (configModal != null) { configModal = null; return true; }
      if (!searchQuery.isEmpty()) { searchQuery = ""; scrollOffset = 0; return true; }
      onClose();
      return true;
    }
    if (key == 259 && configModal == null && !searchQuery.isEmpty()) {
      searchQuery = searchQuery.substring(0, searchQuery.length() - 1);
      scrollOffset = 0;
      return true;
    }
    if (LukaClient26.menuKey != null && LukaClient26.menuKey.matches(event) && searchQuery.isEmpty()) {
      onClose();
      return true;
    }
    return super.keyPressed(event);
  }
}
