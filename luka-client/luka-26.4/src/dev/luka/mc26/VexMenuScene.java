package dev.luka.mc26;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.Properties;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.resources.Identifier;

/**
 * Painterly multi-layer seasonal backdrop for Vex Client 26.4 menus:
 * - Real ardia.dev-style Day, Sunset, and Starry Night paintings per season.
 * - Real painted soft-impasto Sun (sun.png) and Moon (moon.png).
 * - Tap & drag the Sun or Moon left/right to orbit it smoothly around the sky and switch Day <-> Night!
 */
public final class VexMenuScene {

  public enum Season {
    WINTER("Winter", "winter", 0xFF60A5FA, 0xFFE0F2FE, 0xCC0E1626),
    SPRING("Spring", "spring", 0xFFF472B6, 0xFFFCE7F3, 0xCC1E121B),
    SUMMER("Summer", "summer", 0xFF38BDF8, 0xFFE0F2FE, 0xCC0C1B2A),
    AUTUMN("Autumn", "autumn", 0xFFF59E0B, 0xFFFEF3C7, 0xCC1E130B);

    public final String label;
    public final String key;
    public final int accent;
    public final int accentLight;
    public final int glassTint;
    public final Identifier dayTex;
    public final Identifier sunsetTex;
    public final Identifier nightTex;

    Season(String label, String key, int accent, int accentLight, int glassTint) {
      this.label = label;
      this.key = key;
      this.accent = accent;
      this.accentLight = accentLight;
      this.glassTint = glassTint;
      this.dayTex = Identifier.fromNamespaceAndPath("luka26", "textures/vex/" + key + ".png");
      this.sunsetTex = Identifier.fromNamespaceAndPath("luka26", "textures/vex/" + key + "_sunset.png");
      this.nightTex = Identifier.fromNamespaceAndPath("luka26", "textures/vex/" + key + "_night.png");
    }

    public static Season fromKey(String k) {
      if (k == null) return WINTER;
      for (Season s : values()) if (s.key.equalsIgnoreCase(k.trim())) return s;
      return WINTER;
    }
  }

  private static final float PI = (float) Math.PI;
  private static final float BASE_ANGLE = 0.52f;

  public static final Identifier LOGO_TEX = Identifier.fromNamespaceAndPath("luka26", "textures/vex/logo.png");
  public static final Identifier SUN_TEX = Identifier.fromNamespaceAndPath("luka26", "textures/vex/sun.png");
  public static final Identifier MOON_TEX = Identifier.fromNamespaceAndPath("luka26", "textures/vex/moon.png");
  public static final VexMenuScene INSTANCE = new VexMenuScene();

  private Season season = Season.WINTER;
  private float orbit = 0f;
  private float targetOrbit = 0f;
  private float dragStartOrbit = 0f;
  private double dragStartX = 0;
  private boolean draggingOrb;
  private int lastW = 854, lastH = 480;

  private VexMenuScene() {
    reloadFromDisk();
  }

  public Season season() { return season; }

  private float sunElevation() { return (float) Math.cos(orbit); }

  public float sunsetFactor() {
    float e = sunElevation();
    return (float) Math.exp(-(e * e) / 0.14f);
  }

  public float nightFactor() {
    float e = sunElevation();
    return smoothstep((0.18f - e) / 0.72f);
  }

  private static float smoothstep(float t) {
    t = Math.max(0f, Math.min(1f, t));
    return t * t * (3f - 2f * t);
  }

  private float orbX(float angleOffset) {
    return (0.50f + (float) Math.sin(orbit + angleOffset + BASE_ANGLE) * 0.37f) * lastW;
  }

  private float orbY(float angleOffset) {
    return (0.54f - (float) Math.cos(orbit + angleOffset + BASE_ANGLE) * 0.34f) * lastH;
  }

  public void setSeason(Season s) {
    if (s == null || s == this.season) return;
    this.season = s;
    saveToDisk();
  }

  public void reloadFromDisk() {
    File f = configFile();
    if (!f.isFile()) return;
    Properties p = new Properties();
    try (FileInputStream in = new FileInputStream(f)) {
      p.load(in);
      this.season = Season.fromKey(p.getProperty("season", "winter"));
      boolean night = Boolean.parseBoolean(p.getProperty("night", "false"));
      this.orbit = this.targetOrbit = night ? PI : 0f;
    } catch (Throwable ignored) {}
  }

  private void saveToDisk() {
    File f = configFile();
    Properties p = new Properties();
    p.setProperty("season", season.key);
    p.setProperty("night", String.valueOf(Math.cos(targetOrbit) < 0.0));
    try {
      File parent = f.getParentFile();
      if (parent != null) parent.mkdirs();
      try (FileOutputStream out = new FileOutputStream(f)) {
        p.store(out, "Vex Client Theme");
      }
    } catch (Throwable ignored) {}
  }

  private static File configFile() {
    String home = System.getProperty("luka.home");
    if (home != null && !home.isEmpty()) return new File(home, "vex-theme.properties");
    return new File(System.getProperty("user.home"), "Library/Application Support/luka/vex-theme.properties");
  }

  public boolean isDragging() { return draggingOrb; }

  public void startDrag(double mx, double my) {
    float hitR = Math.max(42f, lastH * 0.14f);
    float sx = orbX(0f), sy = orbY(0f);
    float mmx = orbX(PI), mmy = orbY(PI);
    boolean hitSun = Math.hypot(mx - sx, my - sy) <= hitR && sy < lastH * 0.62f;
    boolean hitMoon = Math.hypot(mx - mmx, my - mmy) <= hitR && mmy < lastH * 0.62f;
    if (hitSun || hitMoon) {
      draggingOrb = true;
      dragStartX = mx;
      dragStartOrbit = Math.round(targetOrbit / PI) * PI;
      targetOrbit = orbit;
    }
  }

  public void updateDrag(double mx, double my) {
    if (!draggingOrb) return;
    float dx = (float) (mx - dragStartX);
    float deltaAngle = (dx / Math.max(160f, lastW * 0.34f)) * PI;
    deltaAngle = Math.max(-PI * 1.15f, Math.min(PI * 1.15f, deltaAngle));
    targetOrbit = dragStartOrbit + deltaAngle;
  }

  public void endDrag(double mx) {
    if (!draggingOrb) return;
    draggingOrb = false;
    float dx = (float) (mx - dragStartX);
    if (Math.abs(dx) >= 22f) {
      targetOrbit = dragStartOrbit + (dx > 0 ? PI : -PI);
    } else {
      targetOrbit = dragStartOrbit;
    }
    saveToDisk();
  }

  private static int alphaWhite(float a) {
    int ia = Math.max(0, Math.min(255, Math.round(a * 255f)));
    return (ia << 24) | 0xFFFFFF;
  }

  public void render(GuiGraphicsExtractor g, Minecraft mc, int w, int h, boolean interactive, boolean dimForSubScreen) {
    if (w <= 0 || h <= 0) return;
    lastW = w;
    lastH = h;
    if (mc == null || mc.isWindowActive()) {
      float diff = targetOrbit - orbit;
      if (Math.abs(diff) > 0.0008f) {
        orbit += diff * (draggingOrb ? 0.25f : 0.09f);
      } else {
        orbit = targetOrbit;
      }
    }

    int texW = 1280, texH = 720;
    float scale = Math.max((float) w / texW, (float) h / texH);
    int dw = (int) Math.ceil(texW * scale);
    int dh = (int) Math.ceil(texH * scale);
    int dx = (w - dw) / 2;
    int dy = (h - dh) / 2;

    float nf = nightFactor();
    float sf = sunsetFactor();

    if (nf < 0.99f) g.blit(GuiPipeline.TEXTURED, season.dayTex, dx, dy, 0f, 0f, dw, dh, dw, dh);
    if (sf > 0.005f) g.blit(GuiPipeline.TEXTURED, season.sunsetTex, dx, dy, 0f, 0f, dw, dh, dw, dh, alphaWhite(sf));
    if (nf > 0.005f) g.blit(GuiPipeline.TEXTURED, season.nightTex, dx, dy, 0f, 0f, dw, dh, dw, dh, alphaWhite(nf));

    float sx = orbX(0f), sy = orbY(0f);
    float sunAlpha = 1f - smoothstep((sy / h - 0.44f) / 0.16f);
    if (sunAlpha > 0.01f) {
      int sz = Math.max(46, Math.min(112, (int) (h * 0.21f)));
      g.blit(GuiPipeline.TEXTURED, SUN_TEX, Math.round(sx) - sz / 2, Math.round(sy) - sz / 2, 0f, 0f, sz, sz, sz, sz, alphaWhite(sunAlpha));
    }

    float mx = orbX(PI), my = orbY(PI);
    float moonAlpha = 1f - smoothstep((my / h - 0.44f) / 0.16f);
    if (moonAlpha > 0.01f) {
      int msz = Math.max(38, Math.min(92, (int) (h * 0.175f)));
      g.blit(GuiPipeline.TEXTURED, MOON_TEX, Math.round(mx) - msz / 2, Math.round(my) - msz / 2, 0f, 0f, msz, msz, msz, msz, alphaWhite(moonAlpha));
    }

    if (dimForSubScreen) {
      g.fill(0, 0, w, h, 0x620B101C);
    }
  }

  public static void drawCircle(GuiGraphicsExtractor g, int cx, int cy, int r, int argb) {
    if (r <= 0 || ((argb >>> 24) & 0xFF) == 0) return;
    int r2 = r * r;
    for (int dy = -r; dy <= r; dy++) {
      int dx = (int) Math.sqrt(Math.max(0, r2 - dy * dy));
      g.fill(cx - dx, cy + dy, cx + dx + 1, cy + dy + 1, argb);
    }
  }
}
