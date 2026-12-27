package dev.luka.mc26;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.nio.charset.StandardCharsets;
import net.fabricmc.loader.api.FabricLoader;

/** Persisted module toggles, per-HUD text customization, cape choice, and HUD coordinates (config/luka-26.4.json). */
public final class LukaConfig {
  private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
  private static final File FILE = new File(FabricLoader.getInstance().getConfigDir().toFile(), "luka-26.4.json");
  public static LukaConfig INSTANCE = new LukaConfig();

  // --- PvP modules ---
  public boolean toggleSprint = true;
  public boolean toggleSneak = false;
  public boolean noHurtCam = true;
  public boolean staticFov = true;
  public boolean noGlint = false;
  public boolean noBobbing = true;
  public boolean hitboxes = false;
  /** 0 = Reach-Dynamic (Green<=3b / Violet), 1 = Violet, 2 = White, 3 = Cyan, 4 = Red */
  public int hitboxColorMode = 0;
  public boolean hitboxPlayersOnly = false;
  public boolean hitboxHideSelf = true;
  public boolean hitboxFill = true;
  public boolean hitboxEyeLine = true;
  public boolean hitboxLookVector = false;
  public boolean zoom = true;
  public boolean lowScreenFx = true;
  public boolean autoRespawn = false;

  // --- Crystal PvP Module ---
  public boolean crystalPvp = true;
  public boolean cpvpLowFire = true;
  public boolean cpvpNoTotemParticles = true;
  public boolean cpvpNoExplosionParticles = true;
  public boolean cpvpNoTotemAnim = false;

  // --- HUD modules ---
  public boolean hudFps = true;
  public boolean hudCps = true;
  public boolean hudPing = true;
  public boolean hudCoords = true;
  public boolean hudAngle = true;
  public boolean hudArmor = true;
  public boolean hudPvpCounters = true;
  public boolean hudPotions = true;
  public boolean hudKeystrokes = false;
  public boolean hudSpeed = false;
  public boolean hudClock = false;
  public boolean hudServer = false;
  public boolean hudMemory = false;
  public boolean hudDay = false;
  public boolean hudSession = false;
  public boolean sessionShowLabel = true;
  public int sessionX = 8, sessionY = 300;
  public boolean hudTarget = true;
  public boolean hudReach = true;
  public boolean hudCrit = true;

  // --- Reach Indicator Customization ---
  public boolean reach3dLine = true;
  public boolean reachShowHudBox = false;
  public boolean reachShowLabel = true;
  public boolean reachPlayersOnly = false;
  public boolean reachShowDelta = true;
  public boolean reachCrosshairDot = false;

  // --- Crit Indicator Customization ---
  public boolean critNearCrosshair = true;
  public boolean critShowBox = true;
  public boolean critRequireCooldown = true;
  public boolean critOnlyOnTarget = false;

  // --- Target Info (Look-At) HUD Customization ---
  public boolean targetShowBlocks = true;
  public boolean targetShowMobs = true;
  public boolean targetShowHealth = true;
  public boolean targetShowIcon = true;
  public boolean targetShowMod = false;

  // --- Per-HUD Text / Label Customization ---
  public boolean fpsShowLabel = true;
  public boolean fpsSuffix = false;

  public boolean cpsShowLabel = true;
  public boolean cpsShowRmb = true;
  public boolean cpsSuffix = false;

  public boolean pingShowLabel = true;
  public boolean pingShowUnit = true;

  public boolean coordShowX = true;
  public boolean coordShowY = true;
  public boolean coordShowZ = true;
  public boolean coordShowLabels = true;
  public boolean coordShowDir = true;
  public boolean coordShowNether = true;
  public boolean coordCompact = false;

  public boolean angleShowLabel = true;
  public boolean angleShowYaw = true;
  public boolean angleShowPitch = true;
  public boolean angleShowCardinal = true;
  public boolean angleShowDecimals = true;

  public boolean armorShowPercent = true;
  public boolean armorShowIcons = true;

  public boolean countersShowTotems = true;
  public boolean countersShowPearls = true;
  public boolean countersShowGapples = true;
  public boolean countersShowArrows = false;

  public boolean potionsShowName = true;
  public boolean potionsShowDuration = true;
  public boolean potionsShowLevel = true;

  public boolean keystrokesShowMouse = true;
  public boolean keystrokesShowSpace = true;

  public boolean speedShowLabel = true;
  public boolean speedShowUnit = true;

  public boolean clockShowLabel = true;
  public boolean clockShowSeconds = false;

  public boolean serverShowLabel = true;

  public boolean memShowLabel = true;
  public boolean memShowMb = false;

  public boolean dayShowLabel = true;
  public boolean dayShowTime = true;

  // --- QoL & Survival modules ---
  public boolean fullbright = true;
  /** Brightness multiplier when Fullbright is ON (1.0 = 100% vanilla, 15.0 = 1500% full cave/night visibility). */
  public double brightnessLevel = 15.0;
  public boolean chunkBorders = false;
  /** 0 = Sleek Glass + Violet Accent, 1 = Minimal Borderless, 2 = Clean Text Only */
  public int hudStyle = 0;

  // --- Capes ---
  public String activeCape = "luka_violet";

  // --- Draggable HUD positions (screen pixels) ---
  public int fpsX = 8, fpsY = 8;
  public int cpsX = 8, cpsY = 26;
  public int pingX = 8, pingY = 44;
  public int coordsX = 8, coordsY = 66;
  public int angleX = 8, angleY = 122;
  public int speedX = 8, speedY = 142;
  public int clockX = 8, clockY = 162;
  public int serverX = 8, serverY = 182;
  public int memX = 8, memY = 202;
  public int dayX = 8, dayY = 222;
  public int countersX = 8, countersY = 244;
  public int potionsX = 8, potionsY = 272;
  public int armorX = -1, armorY = -1;
  public int keystrokesX = -1, keystrokesY = 8;
  public int targetX = -1, targetY = 8;
  public int reachX = -1, reachY = -1;
  public int critX = -1, critY = -1;

  public static void load() {
    if (!FILE.isFile()) {
      save();
      return;
    }
    try (FileReader r = new FileReader(FILE, StandardCharsets.UTF_8)) {
      LukaConfig loaded = GSON.fromJson(r, LukaConfig.class);
      if (loaded != null) INSTANCE = loaded;
    } catch (Exception ignored) {
      INSTANCE = new LukaConfig();
    }
  }

  public static void save() {
    try {
      FILE.getParentFile().mkdirs();
      try (FileWriter w = new FileWriter(FILE, StandardCharsets.UTF_8)) {
        GSON.toJson(INSTANCE, w);
      }
    } catch (Exception ignored) {}
  }

  public void resetPositions() {
    fpsX = 8; fpsY = 8;
    cpsX = 8; cpsY = 26;
    pingX = 8; pingY = 44;
    coordsX = 8; coordsY = 66;
    angleX = 8; angleY = 122;
    speedX = 8; speedY = 142;
    clockX = 8; clockY = 162;
    serverX = 8; serverY = 182;
    memX = 8; memY = 202;
    dayX = 8; dayY = 222;
    sessionX = 8; sessionY = 300;
    countersX = 8; countersY = 244;
    potionsX = 8; potionsY = 272;
    armorX = -1; armorY = -1;
    keystrokesX = -1; keystrokesY = 8;
    targetX = -1; targetY = 8;
    reachX = -1; reachY = -1;
    critX = -1; critY = -1;
    save();
  }
}
