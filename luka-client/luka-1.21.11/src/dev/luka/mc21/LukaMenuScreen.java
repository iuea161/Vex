package dev.luka.mc21;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.class_11905;
import net.minecraft.class_11908;
import net.minecraft.class_11909;
import net.minecraft.class_2561;
import net.minecraft.class_304;
import net.minecraft.class_332;
import net.minecraft.class_437;
import net.minecraft.class_446;
import net.minecraft.class_6599;

/**
 * Unified, zero-overlap Luka Client 1.21.11 Right-Shift Menu:
 * - Spacious 2-column module cards (250x54) with crisp Retina typography & zero text overlap
 * - Fixed EDIT button click priority (clicking EDIT never toggles the module!)
 * - Full per-HUD text/label customization modal for EVERY HUD widget
 * - Dedicated CAPES tab (6 built-in presets + custom .png loader with 0 FPS loss)
 * - Live Keybind Search ("F6", "V", "G", "F3", etc.) & 350ms hover explanations
 */
public final class LukaMenuScreen extends class_437 {
  private static final String[] TABS = { "ALL", "PVP", "HUD", "QOL", "CAPES", "KEYBINDS" };
  private int selectedTab = 0;
  private String searchQuery = "";
  private int scrollOffset = 0;
  private int maxScroll = 0;
  private String configModal = null;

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
    boolean contains(double mx, double my) {
      return mx >= x && mx <= x + w && my >= y && my <= y + h;
    }
  }

  public LukaMenuScreen() {
    super(class_2561.method_43470("Luka Client 1.21.11"));
    LukaConfig c = LukaConfig.INSTANCE;
    Supplier<String> none = () -> "";
    Supplier<String> zoomK = () -> LukaClient21.zoomKey != null ? LukaClient21.zoomKey.method_16007().getString() : "V";
    Supplier<String> fbK = () -> LukaClient21.fullbrightKey != null ? LukaClient21.fullbrightKey.method_16007().getString() : "G";
    Supplier<String> sprintK = () -> field_22787 != null && field_22787.field_1690 != null
        ? field_22787.field_1690.field_1867.method_16007().getString() : "F6";
    Supplier<String> sneakK = () -> field_22787 != null && field_22787.field_1690 != null
        ? field_22787.field_1690.field_1832.method_16007().getString() : "LShift";

    // --- PVP ---
    allMods.add(new ModEntry("toggle_sprint", "Toggle Sprint", "Auto-sprint on W",
        "Haelt Sprint automatisch aktiv, sobald du vorwaerts laeufst. Perfekt fuer PvP-Combos und W-Tapping.",
        "PVP", sprintK, null, () -> c.toggleSprint, v -> c.toggleSprint = v));
    allMods.add(new ModEntry("toggle_sneak", "Toggle Sneak", "Tap Shift to crouch",
        "Einmal Shift tippen reicht zum Geduckt-Bleiben — ideal zum Speedbridgen und Bauen.",
        "PVP", sneakK, null, () -> c.toggleSneak, v -> c.toggleSneak = v));
    allMods.add(new ModEntry("no_hurtcam", "No HurtCam", "Removes hit camera shake",
        "Entfernt das Kamerawackeln bei Treffern, damit dein Aim in PvP-Fights immer ruhig bleibt.",
        "PVP", none, null, () -> c.noHurtCam, v -> c.noHurtCam = v));
    allMods.add(new ModEntry("no_bobbing", "No View Bobbing", "Steady crosshair while running",
        "Deaktiviert das Laufen-Wackeln der Hand/Kamera fuer ein absolut ruhiges Fadenkreuz.",
        "PVP", none, null, () -> c.noBobbing, v -> c.noBobbing = v));
    allMods.add(new ModEntry("hitboxes", "Custom Hitboxes", "3D PvP boxes & reach color",
        "Ordentliche 3D-Hitbox-Mod mit waehlbarer Farbe (inkl. Reach-Dynamik: Gruen in 3.0b Reichweite!), Players-Only, Fuellung, Augenlinie & Blickstrahl.",
        "PVP", none, "HITBOX", () -> c.hitboxes, v -> c.hitboxes = v));
    allMods.add(new ModEntry("static_fov", "Static FOV", "No sprint/speed FOV warp",
        "Verhindert, dass Speed-Traenke oder Sprinten dein Sichtfeld (FOV) staendig verzerren.",
        "PVP", none, null, () -> c.staticFov, v -> c.staticFov = v));
    allMods.add(new ModEntry("no_glint", "No Glint", "Hides enchant glint",
        "Schaltet den Verzauberungs-Glanz ab — sorgt fuer klarere Sicht und extra FPS in Fights.",
        "PVP", none, null, () -> c.noGlint, v -> c.noGlint = v));
    allMods.add(new ModEntry("zoom", "Smooth Zoom", "Hold V for 4x zoom",
        "Weicher 4x-OptiFine-Zoom per Tastendruck. Funktioniert mit Sodium und VulkanMod.",
        "PVP", zoomK, null, () -> c.zoom, v -> c.zoom = v));
    allMods.add(new ModEntry("low_fx", "Low Screen FX", "No nausea / portal warp",
        "Deaktiviert Uebelkeit-, Portal-, Darkness-Verzerrungen und grelle Blitz-Flashes.",
        "PVP", none, null, () -> c.lowScreenFx, v -> c.lowScreenFx = v));
    allMods.add(new ModEntry("auto_respawn", "Auto Respawn", "Skip death screen instantly",
        "Ueberspringt den Death-Screen automatisch fuer sofortigen Respawn auf PvP-/Practice-Servern.",
        "PVP", none, null, () -> c.autoRespawn, v -> c.autoRespawn = v));
    allMods.add(new ModEntry("crystal_pvp", "Crystal PvP", "Low Fire, No Totem/Crystal FX",
        "Komplettes Crystal-PvP-Paket: Low Fire, keine Totem-Partikel, keine Crystal-/Anchor-Explosionspartikel & optional keine Totem-Pop-Animation.",
        "PVP", none, "CPVP", () -> c.crystalPvp, v -> c.crystalPvp = v));

    // --- HUD (EVERY HUD widget has its own EDIT modal!) ---
    allMods.add(new ModEntry("hud_fps", "FPS Counter", "Live framerate",
        "Zeigt deine aktuellen FPS an. Ueber EDIT kannst du das 'FPS'-Label ein-/ausblenden oder als Suffix setzen.",
        "HUD", none, "FPS", () -> c.hudFps, v -> c.hudFps = v));
    allMods.add(new ModEntry("hud_cps", "CPS Counter", "Live LMB | RMB clicks",
        "Misst Klicks pro Sekunde fuer LMB & RMB. Ueber EDIT anpassbar: Label, RMB ausblenden, Suffix.",
        "HUD", none, "CPS", () -> c.hudCps, v -> c.hudCps = v));
    allMods.add(new ModEntry("hud_ping", "Ping Display", "Server latency ms",
        "Zeigt deinen aktuellen Server-Ping an. Ueber EDIT kannst du 'PING' und 'ms' separat an-/ausschalten.",
        "HUD", none, "PING", () -> c.hudPing, v -> c.hudPing = v));
    allMods.add(new ModEntry("hud_coords", "Coordinates", "Custom X / Y / Z / Nether",
        "Voll anpassbare Koordinaten: Waehle in EDIT X, Y, Z, Labels, Himmelsrichtung, Nether und Kompakt-Modus.",
        "HUD", none, "COORDS", () -> c.hudCoords, v -> c.hudCoords = v));
    allMods.add(new ModEntry("hud_angle", "View Angle", "Yaw / Pitch / Cardinal",
        "Zeigt Blickwinkel (Yaw/Pitch) & Himmelsrichtung (N/SE/...) an. Alles einzeln in EDIT waehlbar!",
        "HUD", none, "ANGLE", () -> c.hudAngle, v -> c.hudAngle = v));
    allMods.add(new ModEntry("hud_armor", "Armor HUD", "Equipped gear & durability",
        "Zeigt deine getragene Ruestung mit Haltbarkeit. Ueber EDIT: Icons und Prozent-Anzeige ein-/ausblenden.",
        "HUD", none, "ARMOR", () -> c.hudArmor, v -> c.hudArmor = v));
    allMods.add(new ModEntry("hud_counters", "PvP Counters", "Totem / Pearl / Gapple / Arrow",
        "Zaehlt Totems, Enderperlen, Goldaepfel und Pfeile im Inventar. Jedes Item einzeln in EDIT waehlbar.",
        "HUD", none, "COUNTERS", () -> c.hudPvpCounters, v -> c.hudPvpCounters = v));
    allMods.add(new ModEntry("hud_potions", "Potion HUD", "Active effects & timers",
        "Listet aktive Trankeffekte mit Stufe und Restzeit. In EDIT: Name, Stufe und Dauer anpassbar.",
        "HUD", none, "POTIONS", () -> c.hudPotions, v -> c.hudPotions = v));
    allMods.add(new ModEntry("hud_keystrokes", "Keystrokes", "WASD + LMB/RMB + Space",
        "Zeigt live gedrueckte Tasten. In EDIT: Maustasten und Leertaste separat ein-/ausblendbar.",
        "HUD", none, "KEYSTROKES", () -> c.hudKeystrokes, v -> c.hudKeystrokes = v));
    allMods.add(new ModEntry("hud_speed", "Speed HUD", "Movement speed (b/s)",
        "Zeigt deine Lauf-/Fluggeschwindigkeit in Bloecken pro Sekunde. In EDIT: 'SPEED' und 'b/s' togglebar.",
        "HUD", none, "SPEED", () -> c.hudSpeed, v -> c.hudSpeed = v));
    allMods.add(new ModEntry("hud_clock", "Clock HUD", "Real-time system clock",
        "Zeigt die aktuelle Uhrzeit. In EDIT: 'TIME'-Label und Sekunden-Anzeige ein-/ausblendbar.",
        "HUD", none, "CLOCK", () -> c.hudClock, v -> c.hudClock = v));
    allMods.add(new ModEntry("hud_server", "Server IP", "Current server / SP",
        "Zeigt die aktuelle Server-Adresse oder Singleplayer an. In EDIT: 'SERVER'-Label ein-/ausblendbar.",
        "HUD", none, "SERVER", () -> c.hudServer, v -> c.hudServer = v));
    allMods.add(new ModEntry("hud_memory", "Memory HUD", "Live JVM RAM usage",
        "Zeigt die aktuelle RAM-Auslastung von Minecraft. In EDIT: 'RAM'-Label und MB-Details ein-/ausblendbar.",
        "HUD", none, "MEMORY", () -> c.hudMemory, v -> c.hudMemory = v));
    allMods.add(new ModEntry("hud_session", "Session Timer", "Time played since start",
        "Zeigt, wie lange das Spiel schon laeuft (Stunden:Minuten). In EDIT: Label ein-/ausblendbar.",
        "HUD", none, "SESSION", () -> c.hudSession, v -> c.hudSession = v));
    allMods.add(new ModEntry("hud_day", "Day Counter", "World day & MC time",
        "Zeigt den aktuellen Ingame-Tag und die Minecraft-Uhrzeit an. In EDIT voll anpassbar.",
        "HUD", none, "DAY", () -> c.hudDay, v -> c.hudDay = v));
    allMods.add(new ModEntry("hud_target", "Target Info", "Look-at block / mob & HP",
        "Zeigt an, worauf du schaust (Bloecke & Mobs inkl. HP). In EDIT kannst du Bloecke, Mobs, HP, Icon & Mod einzeln waehlen.",
        "HUD", none, "TARGET", () -> c.hudTarget, v -> c.hudTarget = v));
    allMods.add(new ModEntry("hud_reach", "Reach Indicator", "Distance until hit (3.00 b)",
        "Zeigt live, wie weit ein anvisierter Spieler weg ist und wie viele Bloecke du noch naeher musst bis du ihn hitten kannst (inkl. gruenem Crosshair-Punkt).",
        "HUD", none, "REACH", () -> c.hudReach, v -> c.hudReach = v));
    allMods.add(new ModEntry("hud_crit", "Crit Indicator", "Shows when a crit will hit",
        "Erkennt exakt nach Vanilla-Regeln (Fallen, kein Sprint, Cooldown >90%), wann dein Schlag ein Critical Hit wird — direkt unterm Fadenkreuz & als HUD.",
        "HUD", none, "CRIT", () -> c.hudCrit, v -> c.hudCrit = v));

    // --- QOL ---
    allMods.add(new ModEntry("fullbright", "Brightness Boost", "Super-gamma up to 1500%",
        "Erhoeht die Helligkeit weit ueber Vanilla (bis 1500% — taghelle Hoehlen & Nacht). Level ueber EDIT waehlbar!",
        "QOL", fbK, "BRIGHTNESS", () -> c.fullbright, v -> c.fullbright = v));
  }

  @Override
  public boolean method_25421() { return false; }

  @Override
  public boolean method_25401(double mouseX, double mouseY, double hAmount, double vAmount) {
    if (configModal != null) return true;
    scrollOffset = Math.max(0, Math.min(maxScroll, scrollOffset - (int) (vAmount * 28)));
    return true;
  }

  @Override
  public void method_25394(class_332 g, int mouseX, int mouseY, float delta) {
    zones.clear();
    pendingTooltipTitle = null;
    pendingTooltipBody = null;
    pendingTooltipHint = null;
    String frameHoverId = null;

    g.method_25294(0, 0, field_22789, field_22790, 0x9907050D);

    int panelW = Math.min(668, field_22789 - 24);
    int panelH = Math.min(404, field_22790 - 24);
    int px = (field_22789 - panelW) / 2;
    int py = (field_22790 - panelH) / 2;
    int sideW = 128;

    // Main glass panel + soft outer border
    g.method_25294(px, py, px + panelW, py + panelH, 0xF4120E1D);
    g.method_73198(px, py, panelW, panelH, 0xFF5B3B96);
    g.method_25294(px + 1, py + 1, px + panelW - 1, py + 3, 0xFF9D4EDD);

    // Sidebar
    g.method_25294(px + 1, py + 3, px + sideW, py + panelH - 1, 0xFF0D0A16);
    g.method_25294(px + sideW, py + 3, px + sideW + 1, py + panelH - 1, 0x449D4EDD);

    // Brand header
    g.method_51439(field_22793, LukaText.bold("VEX CLIENT"), px + 14, py + 15, 0xFFFFFFFF, true);
    g.method_51439(field_22793, LukaText.ui("1.21.11  •  PvP & QoL"), px + 14, py + 27, 0xFFB084F5, false);
    g.method_25294(px + 14, py + 41, px + sideW - 14, py + 42, 0x33A855F7);

    // Sidebar tabs
    int tabY = py + 50;
    for (int i = 0; i < TABS.length; i++) {
      final int idx = i;
      boolean active = selectedTab == i;
      boolean hover = configModal == null && inRect(mouseX, mouseY, px + 8, tabY, sideW - 16, 22);
      if (active) {
        g.method_25294(px + 8, tabY, px + sideW - 8, tabY + 22, 0xFF281B45);
        g.method_25294(px + 8, tabY + 2, px + 10, tabY + 20, 0xFFC77DFF);
      } else if (hover) {
        g.method_25294(px + 8, tabY, px + sideW - 8, tabY + 22, 0xFF1A142C);
      }
      g.method_51439(field_22793, active ? LukaText.bold(TABS[i]) : LukaText.ui(TABS[i]),
          px + 18, tabY + 7, active ? 0xFFFFFFFF : 0xFFA498BD, false);
      if (configModal == null) {
        zones.add(new ClickZone(px + 8, tabY, sideW - 16, 22, () -> { selectedTab = idx; scrollOffset = 0; }));
      }
      tabY += 25;
    }

    // Sidebar bottom quick actions
    int actY = py + panelH - 86;
    drawSideAction(g, mouseX, mouseY, px + 10, actY, sideW - 20, 21, "EDIT HUD", true,
        () -> field_22787.method_1507(new LukaHudEditorScreen(this)));
    String styleName = switch (LukaConfig.INSTANCE.hudStyle) {
      case 0 -> "HUD: GLASS"; case 1 -> "HUD: MINIMAL"; default -> "HUD: CLEAN";
    };
    drawSideAction(g, mouseX, mouseY, px + 10, actY + 26, sideW - 20, 21, styleName, false, () -> {
      LukaConfig.INSTANCE.hudStyle = (LukaConfig.INSTANCE.hudStyle + 1) % 3;
      LukaConfig.save();
    });
    drawSideAction(g, mouseX, mouseY, px + 10, actY + 52, sideW - 20, 21, "VIDEO & KEYS", false,
        () -> field_22787.method_1507(new class_446(this, field_22787, field_22787.field_1690)));

    // Right content header: Search bar
    int contentX = px + sideW + 1;
    int contentW = panelW - sideW - 1;
    int searchX = contentX + 14, searchY = py + 12, searchW = contentW - 58, searchH = 22;
    g.method_25294(searchX, searchY, searchX + searchW, searchY + searchH, 0xFF1A1428);
    g.method_73198(searchX, searchY, searchW, searchH, searchQuery.isEmpty() ? 0xFF3A2D58 : 0xFFC77DFF);
    String searchDisp = searchQuery.isEmpty()
        ? "Search modules, capes or keybinds (e.g. 'F6', 'V', 'G', 'F3')..."
        : searchQuery + (((System.currentTimeMillis() / 500) % 2 == 0) ? "|" : "");
    g.method_51439(field_22793, LukaText.ui(trim(searchDisp, searchW - 26)),
        searchX + 9, searchY + 7, searchQuery.isEmpty() ? 0xFF7D7294 : 0xFFFFFFFF, false);
    if (!searchQuery.isEmpty() && configModal == null) {
      int clrX = searchX + searchW - 18;
      drawCentered(g, LukaText.bold("x"), clrX + 6, searchY + 7, 0xFFC77DFF);
      zones.add(new ClickZone(clrX, searchY, 16, searchH, () -> { searchQuery = ""; scrollOffset = 0; }));
    }

    // Close button
    int closeX = px + panelW - 34, closeY = py + 12;
    boolean closeHover = configModal == null && inRect(mouseX, mouseY, closeX, closeY, 22, 22);
    g.method_25294(closeX, closeY, closeX + 22, closeY + 22, closeHover ? 0xFF5A2540 : 0xFF1D162E);
    g.method_73198(closeX, closeY, 22, 22, closeHover ? 0xFFFF595E : 0xFF3A2D58);
    drawCentered(g, LukaText.bold("X"), closeX + 11, closeY + 7, 0xFFFFFFFF);
    if (configModal == null) zones.add(new ClickZone(closeX, closeY, 22, 22, this::method_25419));

    // Scrollable body viewport
    int bodyX = contentX + 14;
    int bodyY = py + 44;
    int bodyW = contentW - 32;
    int bodyH = panelH - 72;

    String tab = TABS[selectedTab];
    String normQ = normalizeKey(searchQuery);
    boolean hasSearch = !searchQuery.isBlank();

    if ("CAPES".equals(tab) && !hasSearch) {
      renderCapesTab(g, mouseX, mouseY, bodyX, bodyY, bodyW, bodyH);
    } else {
      frameHoverId = renderModulesAndKeybinds(g, mouseX, mouseY, bodyX, bodyY, bodyW, bodyH, tab, normQ, hasSearch);
    }

    // Scrollbar indicator if needed
    if (maxScroll > 0) {
      int sbX = px + panelW - 10;
      g.method_25294(sbX, bodyY, sbX + 4, bodyY + bodyH, 0xFF1A1428);
      int thumbH = Math.max(24, bodyH * bodyH / (bodyH + maxScroll));
      int thumbY = bodyY + (bodyH - thumbH) * scrollOffset / maxScroll;
      g.method_25294(sbX, thumbY, sbX + 4, thumbY + thumbH, 0xFF9D4EDD);
    }

    // Footer bar
    int fy = py + panelH - 22;
    g.method_25294(contentX + 1, fy, px + panelW - 1, py + panelH - 1, 0xFF140F21);
    g.method_25294(contentX + 1, fy, px + panelW - 1, fy + 1, 0x449D4EDD);
    g.method_51439(field_22793, LukaText.ui("[M] World Map   [Y] Minimap   [U] Waypoints   [G] Fullbright   [V] Zoom   |   Click EDIT on any HUD"),
        contentX + 14, fy + 7, 0xFF9E92B8, false);

    if (frameHoverId == null) { hoveredId = null; hoverStartMs = 0L; }
    else if (!frameHoverId.equals(hoveredId)) { hoveredId = frameHoverId; hoverStartMs = System.currentTimeMillis(); }

    if (configModal != null) drawConfigModal(g, px, py, panelW, panelH);
    else if (pendingTooltipTitle != null) drawTooltipBox(g, mouseX + 12, mouseY + 12, pendingTooltipTitle, pendingTooltipBody, pendingTooltipHint);
  }

  private void renderCapesTab(class_332 g, int mouseX, int mouseY, int bodyX, int bodyY, int bodyW, int bodyH) {
    // Top action strip for custom capes
    g.method_51439(field_22793, LukaText.bold("LUKA CAPES  •  0 FPS IMPACT"), bodyX, bodyY + 4, 0xFFFFFFFF, true);
    g.method_51439(field_22793, LukaText.ui("Drop any 64x32 PNG into config/luka-capes/ and click Refresh"), bodyX, bodyY + 16, 0xFF9B8FB8, false);

    int btnY = bodyY + 2;
    int refW = 68, openW = 114;
    int refX = bodyX + bodyW - refW;
    int openX = refX - openW - 6;

    boolean overOpen = configModal == null && inRect(mouseX, mouseY, openX, btnY, openW, 20);
    g.method_25294(openX, btnY, openX + openW, btnY + 20, overOpen ? 0xFF9D4EDD : 0xFF7B2CBF);
    g.method_73198(openX, btnY, openW, 20, 0xFFC77DFF);
    drawCentered(g, LukaText.bold("OPEN CAPES FOLDER"), openX + openW / 2, btnY + 6, 0xFFFFFFFF);
    if (configModal == null) zones.add(new ClickZone(openX, btnY, openW, 20, LukaCapes::openCapesFolder));

    boolean overRef = configModal == null && inRect(mouseX, mouseY, refX, btnY, refW, 20);
    g.method_25294(refX, btnY, refX + refW, btnY + 20, overRef ? 0xFF332652 : 0xFF221A36);
    g.method_73198(refX, btnY, refW, 20, 0xFF5A4482);
    drawCentered(g, LukaText.bold("REFRESH"), refX + refW / 2, btnY + 6, 0xFFFFFFFF);
    if (configModal == null) zones.add(new ClickZone(refX, btnY, refW, 20, LukaCapes::refresh));

    List<LukaCapes.CapeEntry> capes = LukaCapes.all();
    int cols = 2, gapX = 10, gapY = 10;
    int cardW = (bodyW - gapX) / cols;
    int cardH = 56;
    int listTop = bodyY + 32;
    int rows = (capes.size() + 1) / 2;
    int totalH = 32 + rows * (cardH + gapY);
    maxScroll = Math.max(0, totalH - bodyH);
    scrollOffset = Math.min(scrollOffset, maxScroll);

    String activeId = LukaConfig.INSTANCE.activeCape;
    g.method_44379(bodyX - 2, listTop - 2, bodyX + bodyW + 2, bodyY + bodyH + 2);
    for (int i = 0; i < capes.size(); i++) {
      LukaCapes.CapeEntry ce = capes.get(i);
      int cx = bodyX + (i % cols) * (cardW + gapX);
      int cy = listTop + (i / cols) * (cardH + gapY) - scrollOffset;
      if (cy + cardH < listTop || cy > bodyY + bodyH) continue;

      boolean equipped = ce.id.equals(activeId);
      boolean over = configModal == null && inRect(mouseX, mouseY, cx, cy, cardW, cardH)
          && mouseY >= listTop && mouseY <= bodyY + bodyH;

      g.method_25294(cx, cy, cx + cardW, cy + cardH, equipped ? 0xFF261942 : (over ? 0xFF1F1833 : 0xFF171224));
      g.method_73198(cx, cy, cardW, cardH, equipped ? 0xFFC77DFF : (over ? 0xFF6B4FA8 : 0xFF2B2240));

      // Mini cape swatch preview
      int swX = cx + 10, swY = cy + 9, swW = 24, swH = 38;
      g.method_25294(swX, swY, swX + swW, swY + swH, ce.swatchB);
      g.method_25294(swX, swY, swX + swW, swY + 14, ce.swatchA);
      g.method_25294(swX + 9, swY + 16, swX + 15, swY + 30, ce.swatchA);
      g.method_73198(swX, swY, swW, swH, equipped ? 0xFFFFFFFF : 0x88FFFFFF);

      g.method_51439(field_22793, LukaText.bold(trim(ce.name, cardW - 108)), cx + 44, cy + 12, 0xFFFFFFFF, false);
      g.method_51439(field_22793, LukaText.ui(trim(ce.desc, cardW - 56)), cx + 44, cy + 28, 0xFF9B8FB8, false);

      int pillW = equipped ? 58 : 44;
      int pillX = cx + cardW - pillW - 10;
      g.method_25294(pillX, cy + 10, pillX + pillW, cy + 24, equipped ? 0xFF9D4EDD : 0xFF2A213E);
      drawCentered(g, LukaText.bold(equipped ? "ACTIVE" : "EQUIP"), pillX + pillW / 2, cy + 13, 0xFFFFFFFF);

      if (configModal == null) {
        zones.add(new ClickZone(cx, cy, cardW, cardH, () -> LukaCapes.select(ce.id)));
      }
    }
    g.method_44380();
  }

  private String renderModulesAndKeybinds(class_332 g, int mouseX, int mouseY,
      int bodyX, int bodyY, int bodyW, int bodyH, String tab, String normQ, boolean hasSearch) {
    String frameHoverId = null;

    List<ModEntry> matchedMods = new ArrayList<>();
    if (!"KEYBINDS".equals(tab)) {
      for (ModEntry m : allMods) {
        if (!"ALL".equals(tab) && !m.category.equals(tab) && !hasSearch) continue;
        if (hasSearch && !matchesMod(m, searchQuery, normQ)) continue;
        matchedMods.add(m);
      }
    }

    List<class_304> matchedKeys = new ArrayList<>();
    if (("KEYBINDS".equals(tab) || hasSearch) && field_22787 != null && field_22787.field_1690 != null) {
      for (class_304 km : field_22787.field_1690.field_1839) {
        if (km.method_1427()) continue;
        String keyStr = km.method_16007().getString();
        String nameStr = class_2561.method_43471(km.method_1431()).getString();
        if ("KEYBINDS".equals(tab) && !hasSearch) {
          matchedKeys.add(km);
        } else if (matchesKeyQuery(keyStr, nameStr, searchQuery, normQ)) {
          matchedKeys.add(km);
        }
      }
    }

    // Spacious 2-column grid (zero text overlap!)
    int cols = 2, gapX = 10, gapY = 9;
    int cardW = (bodyW - gapX) / cols;
    int cardH = 54;
    int modRows = (matchedMods.size() + cols - 1) / cols;
    int modsTotalH = modRows > 0 ? modRows * (cardH + gapY) : 0;
    int keyHeaderH = matchedKeys.isEmpty() ? 0 : 20;
    int keyRowH = 24;
    int keysTotalH = matchedKeys.isEmpty() ? 0 : (keyHeaderH + matchedKeys.size() * (keyRowH + 4));
    maxScroll = Math.max(0, modsTotalH + keysTotalH - bodyH + 6);
    scrollOffset = Math.min(scrollOffset, maxScroll);

    g.method_44379(bodyX - 2, bodyY - 2, bodyX + bodyW + 2, bodyY + bodyH + 2);

    // Draw module cards
    for (int i = 0; i < matchedMods.size(); i++) {
      ModEntry m = matchedMods.get(i);
      int cx = bodyX + (i % cols) * (cardW + gapX);
      int cy = bodyY + (i / cols) * (cardH + gapY) - scrollOffset;
      if (cy + cardH < bodyY || cy > bodyY + bodyH) continue;

      boolean on = m.getter.getAsBoolean();
      boolean inBody = mouseY >= bodyY && mouseY <= bodyY + bodyH;
      boolean overCard = configModal == null && inBody && inRect(mouseX, mouseY, cx, cy, cardW, cardH);

      g.method_25294(cx, cy, cx + cardW, cy + cardH, on ? 0xFF23183B : (overCard ? 0xFF1D1730 : 0xFF161124));
      g.method_73198(cx, cy, cardW, cardH, on ? 0xFF9D4EDD : (overCard ? 0xFF5D4691 : 0xFF2B2240));
      if (on) g.method_25294(cx, cy + 1, cx + 3, cy + cardH - 1, 0xFFC77DFF);

      // Top row: Name (left) + Status toggle pill (right)
      int pillW = 34, pillX = cx + cardW - pillW - 10, pillY = cy + 9;
      int titleMaxW = pillX - (cx + 12) - 8;
      g.method_51439(field_22793, LukaText.bold(trim(m.name, titleMaxW)), cx + 12, cy + 10, 0xFFFFFFFF, false);

      g.method_25294(pillX, pillY, pillX + pillW, pillY + 14, on ? 0xFF9D4EDD : 0xFF2D2442);
      drawCentered(g, LukaText.bold(on ? "ON" : "OFF"), pillX + pillW / 2, pillY + 3, on ? 0xFFFFFFFF : 0xFF9589AD);

      // Bottom row: Short desc (left) + EDIT / Key badge (right)
      int rightReserve = 10;
      if (m.configId != null) rightReserve += 46;
      String kl = m.keyLabel.get();
      if (kl != null && !kl.isEmpty()) rightReserve += Math.min(44, field_22793.method_27525(LukaText.ui(kl)) + 12);

      g.method_51439(field_22793, LukaText.ui(trim(m.shortDesc, cardW - 16 - rightReserve)),
          cx + 12, cy + 31, 0xFF9D91B8, false);

      // IMPORTANT: Add card click zone FIRST, then EDIT button zone LAST so EDIT takes click priority!
      if (configModal == null && inBody) {
        zones.add(new ClickZone(cx, cy, cardW, cardH, () -> {
          m.setter.accept(!m.getter.getAsBoolean());
          LukaConfig.save();
          LukaClient21.applyOptionModules(field_22787);
        }));
      }

      if (m.configId != null) {
        int ex = cx + cardW - 46, ey = cy + 30, ew = 36, eh = 15;
        boolean overEdit = configModal == null && inBody && inRect(mouseX, mouseY, ex, ey, ew, eh);
        g.method_25294(ex, ey, ex + ew, ey + eh, overEdit ? 0xFF9D4EDD : 0xFF332357);
        g.method_73198(ex, ey, ew, eh, overEdit ? 0xFFFFFFFF : 0xFF8B5CF6);
        drawCentered(g, LukaText.bold("EDIT"), ex + ew / 2, ey + 4, 0xFFFFFFFF);
        if (configModal == null && inBody) {
          zones.add(new ClickZone(ex, ey, ew, eh, () -> configModal = m.configId));
        }
      } else if (kl != null && !kl.isEmpty()) {
        String badge = "[" + trim(kl, 36) + "]";
        int bw = field_22793.method_27525(LukaText.ui(badge)) + 8;
        int bx = cx + cardW - bw - 10;
        g.method_25294(bx, cy + 30, bx + bw, cy + 44, 0xFF281F3D);
        drawCentered(g, LukaText.ui(badge), bx + bw / 2, cy + 33, 0xFFC77DFF);
      }

      if (overCard) {
        frameHoverId = m.id;
        if (m.id.equals(hoveredId) && System.currentTimeMillis() - hoverStartMs >= 350L) {
          pendingTooltipTitle = m.name;
          pendingTooltipBody = m.fullDesc;
          pendingTooltipHint = m.configId != null
              ? "Click card to toggle  •  Click EDIT to customize HUD text"
              : (on ? "Status: ENABLED (click to disable)" : "Status: DISABLED (click to enable)");
        }
      }
    }

    // Draw matching Keybinds section
    if (!matchedKeys.isEmpty()) {
      int ky = bodyY + modsTotalH + (modsTotalH > 0 ? 4 : 0) - scrollOffset;
      if (ky + 14 >= bodyY && ky <= bodyY + bodyH) {
        String hdr = "KEYBINDS".equals(tab) && !hasSearch
            ? "ACTIVE KEYBINDS (Minecraft + Luka + Mods)  —  click any row to edit"
            : "MATCHING KEYBINDS (" + matchedKeys.size() + ")  —  click to edit";
        g.method_51439(field_22793, LukaText.bold(hdr), bodyX, ky + 3, 0xFFC77DFF, false);
      }
      ky += keyHeaderH;
      for (class_304 km : matchedKeys) {
        if (ky + keyRowH >= bodyY && ky <= bodyY + bodyH) {
          String label = class_2561.method_43471(km.method_1431()).getString();
          String keyBadge = km.method_16007().getString();
          boolean over = configModal == null && mouseY >= bodyY && mouseY <= bodyY + bodyH
              && inRect(mouseX, mouseY, bodyX, ky, bodyW, keyRowH);
          g.method_25294(bodyX, ky, bodyX + bodyW, ky + keyRowH, over ? 0xFF241A3B : 0xFF171224);
          g.method_73198(bodyX, ky, bodyW, keyRowH, over ? 0xFF9D4EDD : 0xFF2B2240);
          g.method_51439(field_22793, LukaText.ui(trim(label, bodyW - 104)), bodyX + 10, ky + 8, 0xFFEDE7FA, false);
          int kw = Math.max(40, field_22793.method_27525(LukaText.bold(keyBadge)) + 14);
          g.method_25294(bodyX + bodyW - kw - 6, ky + 4, bodyX + bodyW - 6, ky + keyRowH - 4, 0xFF392363);
          drawCentered(g, LukaText.bold(keyBadge), bodyX + bodyW - kw / 2 - 6, ky + 8, 0xFFFFFFFF);
          if (configModal == null) {
            zones.add(new ClickZone(bodyX, ky, bodyW, keyRowH,
                () -> field_22787.method_1507(new class_6599(this, field_22787.field_1690))));
          }
        }
        ky += keyRowH + 4;
      }
    } else if (matchedMods.isEmpty()) {
      drawCentered(g, LukaText.ui("No modules or keybinds match \"" + searchQuery + "\""),
          bodyX + bodyW / 2, bodyY + 40, 0xFF8C82A0);
    }

    g.method_44380();
    return frameHoverId;
  }

  private void drawConfigModal(class_332 g, int px, int py, int panelW, int panelH) {
    g.method_25294(px, py, px + panelW, py + panelH, 0xCC07050D);
    LukaConfig c = LukaConfig.INSTANCE;
    List<ToggleItem> items = new ArrayList<>();
    String title;
    switch (configModal) {
      case "FPS" -> {
        title = "FPS COUNTER TEXT";
        items.add(new ToggleItem("Show 'FPS' Label", c.fpsShowLabel, () -> c.fpsShowLabel = !c.fpsShowLabel));
        items.add(new ToggleItem("Place 'FPS' After Number (e.g. 1800 FPS)", c.fpsSuffix, () -> c.fpsSuffix = !c.fpsSuffix));
      }
      case "CPS" -> {
        title = "CPS COUNTER TEXT";
        items.add(new ToggleItem("Show 'CPS' Label", c.cpsShowLabel, () -> c.cpsShowLabel = !c.cpsShowLabel));
        items.add(new ToggleItem("Show Right-Click (RMB)", c.cpsShowRmb, () -> c.cpsShowRmb = !c.cpsShowRmb));
        items.add(new ToggleItem("Place 'CPS' After Number", c.cpsSuffix, () -> c.cpsSuffix = !c.cpsSuffix));
      }
      case "PING" -> {
        title = "PING DISPLAY TEXT";
        items.add(new ToggleItem("Show 'PING' Label", c.pingShowLabel, () -> c.pingShowLabel = !c.pingShowLabel));
        items.add(new ToggleItem("Show 'ms' Unit", c.pingShowUnit, () -> c.pingShowUnit = !c.pingShowUnit));
      }
      case "COORDS" -> {
        title = "COORDINATES TEXT";
        items.add(new ToggleItem("Show X Coordinate", c.coordShowX, () -> c.coordShowX = !c.coordShowX));
        items.add(new ToggleItem("Show Y Coordinate", c.coordShowY, () -> c.coordShowY = !c.coordShowY));
        items.add(new ToggleItem("Show Z Coordinate", c.coordShowZ, () -> c.coordShowZ = !c.coordShowZ));
        items.add(new ToggleItem("Show Axis Labels (X: / Y: / Z:)", c.coordShowLabels, () -> c.coordShowLabels = !c.coordShowLabels));
        items.add(new ToggleItem("Show Direction [N/SE/...]", c.coordShowDir, () -> c.coordShowDir = !c.coordShowDir));
        items.add(new ToggleItem("Show Nether / Overworld", c.coordShowNether, () -> c.coordShowNether = !c.coordShowNether));
        items.add(new ToggleItem("Compact Single-Line", c.coordCompact, () -> c.coordCompact = !c.coordCompact));
      }
      case "ANGLE" -> {
        title = "VIEW ANGLE TEXT";
        items.add(new ToggleItem("Show 'ANGLE' Label", c.angleShowLabel, () -> c.angleShowLabel = !c.angleShowLabel));
        items.add(new ToggleItem("Show Yaw (Horizontal)", c.angleShowYaw, () -> c.angleShowYaw = !c.angleShowYaw));
        items.add(new ToggleItem("Show Pitch (Vertical)", c.angleShowPitch, () -> c.angleShowPitch = !c.angleShowPitch));
        items.add(new ToggleItem("Show Cardinal [N/SE/...]", c.angleShowCardinal, () -> c.angleShowCardinal = !c.angleShowCardinal));
        items.add(new ToggleItem("Show Decimal (.1)", c.angleShowDecimals, () -> c.angleShowDecimals = !c.angleShowDecimals));
      }
      case "ARMOR" -> {
        title = "ARMOR HUD SETTINGS";
        items.add(new ToggleItem("Show Durability Percent (%)", c.armorShowPercent, () -> c.armorShowPercent = !c.armorShowPercent));
        items.add(new ToggleItem("Show Armor Item Icons", c.armorShowIcons, () -> c.armorShowIcons = !c.armorShowIcons));
      }
      case "COUNTERS" -> {
        title = "PVP COUNTERS ITEMS";
        items.add(new ToggleItem("Show Totems", c.countersShowTotems, () -> c.countersShowTotems = !c.countersShowTotems));
        items.add(new ToggleItem("Show Ender Pearls", c.countersShowPearls, () -> c.countersShowPearls = !c.countersShowPearls));
        items.add(new ToggleItem("Show Golden Apples", c.countersShowGapples, () -> c.countersShowGapples = !c.countersShowGapples));
        items.add(new ToggleItem("Show Arrows", c.countersShowArrows, () -> c.countersShowArrows = !c.countersShowArrows));
      }
      case "POTIONS" -> {
        title = "POTION HUD TEXT";
        items.add(new ToggleItem("Show Effect Name", c.potionsShowName, () -> c.potionsShowName = !c.potionsShowName));
        items.add(new ToggleItem("Show Level (II / III)", c.potionsShowLevel, () -> c.potionsShowLevel = !c.potionsShowLevel));
        items.add(new ToggleItem("Show Duration Timer", c.potionsShowDuration, () -> c.potionsShowDuration = !c.potionsShowDuration));
      }
      case "KEYSTROKES" -> {
        title = "KEYSTROKES LAYOUT";
        items.add(new ToggleItem("Show LMB / RMB Row", c.keystrokesShowMouse, () -> c.keystrokesShowMouse = !c.keystrokesShowMouse));
        items.add(new ToggleItem("Show Spacebar", c.keystrokesShowSpace, () -> c.keystrokesShowSpace = !c.keystrokesShowSpace));
      }
      case "SPEED" -> {
        title = "SPEED HUD TEXT";
        items.add(new ToggleItem("Show 'SPEED' Label", c.speedShowLabel, () -> c.speedShowLabel = !c.speedShowLabel));
        items.add(new ToggleItem("Show 'b/s' Unit", c.speedShowUnit, () -> c.speedShowUnit = !c.speedShowUnit));
      }
      case "CLOCK" -> {
        title = "CLOCK HUD TEXT";
        items.add(new ToggleItem("Show 'TIME' Label", c.clockShowLabel, () -> c.clockShowLabel = !c.clockShowLabel));
        items.add(new ToggleItem("Show Seconds (HH:mm:ss)", c.clockShowSeconds, () -> c.clockShowSeconds = !c.clockShowSeconds));
      }
      case "SERVER" -> {
        title = "SERVER HUD TEXT";
        items.add(new ToggleItem("Show 'SERVER' Label", c.serverShowLabel, () -> c.serverShowLabel = !c.serverShowLabel));
      }
      case "MEMORY" -> {
        title = "MEMORY HUD TEXT";
        items.add(new ToggleItem("Show 'RAM' Label", c.memShowLabel, () -> c.memShowLabel = !c.memShowLabel));
        items.add(new ToggleItem("Show Exact MB (used/max)", c.memShowMb, () -> c.memShowMb = !c.memShowMb));
      }
      case "SESSION" -> {
        title = "SESSION TIMER TEXT";
        items.add(new ToggleItem("Show 'PLAYED' Label", c.sessionShowLabel, () -> c.sessionShowLabel = !c.sessionShowLabel));
      }
      case "DAY" -> {
        title = "DAY COUNTER TEXT";
        items.add(new ToggleItem("Show 'DAY' Label", c.dayShowLabel, () -> c.dayShowLabel = !c.dayShowLabel));
        items.add(new ToggleItem("Show Ingame Time (HH:mm)", c.dayShowTime, () -> c.dayShowTime = !c.dayShowTime));
      }
      case "TARGET" -> {
        title = "TARGET INFO (LOOK-AT)";
        items.add(new ToggleItem("Show Blocks", c.targetShowBlocks, () -> c.targetShowBlocks = !c.targetShowBlocks));
        items.add(new ToggleItem("Show Mobs / Entities", c.targetShowMobs, () -> c.targetShowMobs = !c.targetShowMobs));
        items.add(new ToggleItem("Show Mob Health (HP Bar)", c.targetShowHealth, () -> c.targetShowHealth = !c.targetShowHealth));
        items.add(new ToggleItem("Show Block Icon", c.targetShowIcon, () -> c.targetShowIcon = !c.targetShowIcon));
        items.add(new ToggleItem("Show Mod Name (Minecraft)", c.targetShowMod, () -> c.targetShowMod = !c.targetShowMod));
      }
      case "BRIGHTNESS" -> {
        title = "BRIGHTNESS BOOST LEVEL";
        items.add(new ToggleItem("200% (Soft Night Boost)", Math.abs(c.brightnessLevel - 2.0) < 0.1, () -> { c.brightnessLevel = 2.0; c.fullbright = true; }));
        items.add(new ToggleItem("500% (Bright Caves)", Math.abs(c.brightnessLevel - 5.0) < 0.1, () -> { c.brightnessLevel = 5.0; c.fullbright = true; }));
        items.add(new ToggleItem("1000% (Fullbright)", Math.abs(c.brightnessLevel - 10.0) < 0.1, () -> { c.brightnessLevel = 10.0; c.fullbright = true; }));
        items.add(new ToggleItem("1500% (Max Daylight)", Math.abs(c.brightnessLevel - 15.0) < 0.1, () -> { c.brightnessLevel = 15.0; c.fullbright = true; }));
      }
      case "REACH" -> {
        title = "REACH RING SETTINGS";
        items.add(new ToggleItem("Show 3.0-Block Reach Ring Around Target", c.reach3dLine, () -> c.reach3dLine = !c.reach3dLine));
        items.add(new ToggleItem("Players Only (Ignore Mobs)", c.reachPlayersOnly, () -> c.reachPlayersOnly = !c.reachPlayersOnly));
        items.add(new ToggleItem("Show HUD Distance Box", c.reachShowHudBox, () -> c.reachShowHudBox = !c.reachShowHudBox));
        items.add(new ToggleItem("Show 'REACH' HUD Label", c.reachShowLabel, () -> c.reachShowLabel = !c.reachShowLabel));
        items.add(new ToggleItem("Show Needed Distance (-0.42 b / HIT!)", c.reachShowDelta, () -> c.reachShowDelta = !c.reachShowDelta));
      }
      case "CPVP" -> {
        title = "CRYSTAL PVP SETTINGS";
        items.add(new ToggleItem("Low Fire (Lower Fire Overlay)", c.cpvpLowFire, () -> c.cpvpLowFire = !c.cpvpLowFire));
        items.add(new ToggleItem("No Totem Pop Particles (+FPS)", c.cpvpNoTotemParticles, () -> c.cpvpNoTotemParticles = !c.cpvpNoTotemParticles));
        items.add(new ToggleItem("No Crystal / Anchor Explosions (+FPS)", c.cpvpNoExplosionParticles, () -> c.cpvpNoExplosionParticles = !c.cpvpNoExplosionParticles));
        items.add(new ToggleItem("Hide Totem Pop Screen Animation", c.cpvpNoTotemAnim, () -> c.cpvpNoTotemAnim = !c.cpvpNoTotemAnim));
      }
      case "CRIT" -> {
        title = "CRIT INDICATOR SETTINGS";
        items.add(new ToggleItem("Show '\u2605 CRIT' Below Crosshair", c.critNearCrosshair, () -> c.critNearCrosshair = !c.critNearCrosshair));
        items.add(new ToggleItem("Show Draggable HUD Box", c.critShowBox, () -> c.critShowBox = !c.critShowBox));
        items.add(new ToggleItem("Require Full Cooldown (>90%)", c.critRequireCooldown, () -> c.critRequireCooldown = !c.critRequireCooldown));
        items.add(new ToggleItem("Only When Aiming at Target", c.critOnlyOnTarget, () -> c.critOnlyOnTarget = !c.critOnlyOnTarget));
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
        items.add(new ToggleItem("Color: " + colorName, true, () -> c.hitboxColorMode = (c.hitboxColorMode + 1) % 5));
        items.add(new ToggleItem("Players Only (Hide Mobs)", c.hitboxPlayersOnly, () -> c.hitboxPlayersOnly = !c.hitboxPlayersOnly));
        items.add(new ToggleItem("Hide Own Hitbox (F5)", c.hitboxHideSelf, () -> c.hitboxHideSelf = !c.hitboxHideSelf));
        items.add(new ToggleItem("Subtle Translucent Fill", c.hitboxFill, () -> c.hitboxFill = !c.hitboxFill));
        items.add(new ToggleItem("Show Eye-Level Line", c.hitboxEyeLine, () -> c.hitboxEyeLine = !c.hitboxEyeLine));
        items.add(new ToggleItem("Show Look Direction Ray", c.hitboxLookVector, () -> c.hitboxLookVector = !c.hitboxLookVector));
      }
      default -> title = "HUD SETTINGS";
    }

    int mw = 304;
    int mh = 72 + items.size() * 25;
    int mx = px + (panelW - mw) / 2, my = py + (panelH - mh) / 2;
    g.method_25294(mx, my, mx + mw, my + mh, 0xFF161124);
    g.method_73198(mx, my, mw, mh, 0xFFC77DFF);
    g.method_51439(field_22793, LukaText.bold(title), mx + 14, my + 12, 0xFFFFFFFF, true);

    int ry = my + 32;
    for (ToggleItem it : items) {
      ry = drawModalToggle(g, mx + 14, ry, mw - 28, it.label, it.on, it.toggle);
    }

    int dx = mx + mw / 2 - 46, dy = my + mh - 28;
    g.method_25294(dx, dy, dx + 92, dy + 19, 0xFF8B3DFF);
    g.method_73198(dx, dy, 92, 19, 0xFFC77DFF);
    drawCentered(g, LukaText.bold("DONE"), dx + 46, dy + 5, 0xFFFFFFFF);
    zones.add(new ClickZone(dx, dy, 92, 19, () -> { LukaConfig.save(); configModal = null; }));
  }

  private void drawCentered(class_332 g, class_2561 comp, int cx, int y, int col) {
    g.method_51439(field_22793, comp, cx - field_22793.method_27525(comp) / 2, y, col, false);
  }

  private record ToggleItem(String label, boolean on, Runnable toggle) {}

  private int drawModalToggle(class_332 g, int x, int y, int w, String label, boolean on, Runnable toggle) {
    g.method_25294(x, y, x + w, y + 21, on ? 0xFF271B44 : 0xFF1C162B);
    g.method_73198(x, y, w, 21, on ? 0xFF9D4EDD : 0xFF32274A);
    g.method_51439(field_22793, LukaText.ui(trim(label, w - 46)), x + 8, y + 7, 0xFFEDE7FA, false);
    g.method_25294(x + w - 34, y + 4, x + w - 6, y + 17, on ? 0xFF9D4EDD : 0xFF2E2542);
    drawCentered(g, LukaText.bold(on ? "ON" : "OFF"), x + w - 20, y + 7, on ? 0xFFFFFFFF : 0xFF8C82A0);
    zones.add(new ClickZone(x, y, w, 21, () -> { toggle.run(); LukaConfig.save(); }));
    return y + 25;
  }

  private void drawTooltipBox(class_332 g, int tx, int ty, String title, String body, String hint) {
    int maxW = 224;
    List<String> wrapped = wrapText(body, maxW - 16);
    int boxW = maxW, boxH = 22 + wrapped.size() * 11 + 16;
    if (tx + boxW > field_22789 - 8) tx = field_22789 - boxW - 8;
    if (ty + boxH > field_22790 - 8) ty = field_22790 - boxH - 8;
    g.method_25294(tx, ty, tx + boxW, ty + boxH, 0xF5150F24);
    g.method_73198(tx, ty, boxW, boxH, 0xFFC77DFF);
    g.method_51439(field_22793, LukaText.bold(title), tx + 8, ty + 6, 0xFFFFFFFF, true);
    int cy = ty + 19;
    for (String line : wrapped) { g.method_51439(field_22793, LukaText.ui(line), tx + 8, cy, 0xFFD2C7E8, false); cy += 11; }
    g.method_51439(field_22793, LukaText.ui(hint), tx + 8, cy + 4, 0xFFA58AD9, false);
  }

  private List<String> wrapText(String text, int maxW) {
    List<String> out = new ArrayList<>();
    StringBuilder line = new StringBuilder();
    for (String word : text.split(" ")) {
      String next = line.length() == 0 ? word : (line + " " + word);
      if (field_22793.method_27525(LukaText.ui(next)) > maxW && line.length() > 0) {
        out.add(line.toString()); line = new StringBuilder(word);
      } else line = new StringBuilder(next);
    }
    if (line.length() > 0) out.add(line.toString());
    return out;
  }

  private void drawSideAction(class_332 g, int mx, int my, int x, int y, int w, int h, String label, boolean accent, Runnable action) {
    boolean over = configModal == null && inRect(mx, my, x, y, w, h);
    g.method_25294(x, y, x + w, y + h, accent ? (over ? 0xFF9D4EDD : 0xFF7B2CBF) : (over ? 0xFF281E3E : 0xFF1F1730));
    g.method_73198(x, y, w, h, accent ? 0xFFC77DFF : 0xFF3E305C);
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
    if (field_22793.method_27525(LukaText.ui(s)) <= maxW) return s;
    while (s.length() > 3 && field_22793.method_27525(LukaText.ui(s + "..")) > maxW) s = s.substring(0, s.length() - 1);
    return s + "..";
  }

  @Override
  public boolean method_25402(class_11909 click, boolean doubleClick) {
    if (click.method_74245() == 0) {
      for (int i = zones.size() - 1; i >= 0; i--) {
        ClickZone z = zones.get(i);
        if (z.contains(click.comp_4798(), click.comp_4799())) {
          z.action.run();
          return true;
        }
      }
    }
    return super.method_25402(click, doubleClick);
  }

  @Override
  public boolean method_25400(class_11905 chr) {
    if (configModal != null) return true;
    if (chr.method_74227() && searchQuery.length() < 32) {
      searchQuery += chr.method_74226();
      scrollOffset = 0;
      return true;
    }
    return super.method_25400(chr);
  }

  @Override
  public boolean method_25404(class_11908 key) {
    int code = key.comp_4795();
    if (code == 256) {
      if (configModal != null) { configModal = null; return true; }
      if (!searchQuery.isEmpty()) { searchQuery = ""; scrollOffset = 0; return true; }
      method_25419();
      return true;
    }
    if (code == 259 && configModal == null && !searchQuery.isEmpty()) {
      searchQuery = searchQuery.substring(0, searchQuery.length() - 1);
      scrollOffset = 0;
      return true;
    }
    if (LukaClient21.menuKey != null && LukaClient21.menuKey.method_1417(key) && searchQuery.isEmpty()) {
      method_25419();
      return true;
    }
    return super.method_25404(key);
  }
}
