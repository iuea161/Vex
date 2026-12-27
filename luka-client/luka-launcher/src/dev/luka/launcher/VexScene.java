package dev.luka.launcher;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Composite;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.EnumMap;
import java.util.Map;
import java.util.Properties;
import javax.imageio.ImageIO;

/**
 * Painterly multi-layer seasonal scene for the Vex Launcher:
 * - Real ardia.dev-style Day, Sunset, and Starry Night paintings per season.
 * - Real painted soft-impasto Sun (sun.png) and Moon (moon.png).
 * - Tap & drag the Sun or Moon left/right to orbit it smoothly around the sky and switch Day <-> Night!
 */
final class VexScene {

  enum Season {
    WINTER("Winter", "winter", new Color(0x60A5FA), new Color(0x2563EB), new Color(0xE0F2FE), new Color(0x0E1626)),
    SPRING("Spring", "spring", new Color(0xF472B6), new Color(0xDB2777), new Color(0xFCE7F3), new Color(0x1E121B)),
    SUMMER("Summer", "summer", new Color(0x38BDF8), new Color(0x0284C7), new Color(0xE0F2FE), new Color(0x0C1B2A)),
    AUTUMN("Autumn", "autumn", new Color(0xF59E0B), new Color(0xB45309), new Color(0xFEF3C7), new Color(0x1E130B));

    final String label;
    final String key;
    final Color accent;
    final Color accentDark;
    final Color accentLight;
    final Color glassTint;

    Season(String label, String key, Color accent, Color accentDark, Color accentLight, Color glassTint) {
      this.label = label;
      this.key = key;
      this.accent = accent;
      this.accentDark = accentDark;
      this.accentLight = accentLight;
      this.glassTint = glassTint;
    }

    static Season fromKey(String k) {
      if (k == null) return WINTER;
      for (Season s : values()) if (s.key.equalsIgnoreCase(k.trim())) return s;
      return WINTER;
    }
  }

  private static final float PI = (float) Math.PI;
  private static final float BASE_ANGLE = 0.52f; // rests cleanly in upper-right open sky

  private final File configFile;
  private final Map<Season, BufferedImage> dayBg = new EnumMap<>(Season.class);
  private final Map<Season, BufferedImage> sunsetBg = new EnumMap<>(Season.class);
  private final Map<Season, BufferedImage> nightBg = new EnumMap<>(Season.class);
  private BufferedImage sunImage, moonImage, logoImage;
  private Season season = Season.WINTER;

  // Continuous orbital angle: even*PI = Day (Sun), odd*PI = Night (Moon)
  private float orbit = 0f;
  private float targetOrbit = 0f;
  private float dragStartOrbit = 0f;
  private int dragStartX = 0;
  private boolean draggingOrb;
  private int lastW = 1152, lastH = 648;

  VexScene(File lukaHome) {
    this.configFile = new File(lukaHome, "vex-theme.properties");
    loadSeason();
    loadAssets();
  }

  private void loadAssets() {
    for (Season s : Season.values()) {
      dayBg.put(s, readResource("/vex/" + s.key + ".png"));
      sunsetBg.put(s, readResource("/vex/" + s.key + "_sunset.png"));
      nightBg.put(s, readResource("/vex/" + s.key + "_night.png"));
    }
    sunImage = readResource("/vex/sun.png");
    moonImage = readResource("/vex/moon.png");
    logoImage = readResource("/vex/logo.png");
  }

  private static BufferedImage readResource(String path) {
    try (InputStream in = VexScene.class.getResourceAsStream(path)) {
      if (in != null) return ImageIO.read(in);
    } catch (Throwable ignored) {}
    return null;
  }

  BufferedImage logo() { return logoImage; }
  BufferedImage logoImage() { return logoImage; }
  Season season() { return season; }

  /** +1 = full Day, 0 = horizon Sunset, -1 = full Starry Night. */
  private float sunElevation() { return (float) Math.cos(orbit); }

  float sunsetFactor() {
    float e = sunElevation();
    return (float) Math.exp(-(e * e) / 0.14f);
  }

  float nightFactor() {
    float e = sunElevation();
    return smoothstep((0.18f - e) / 0.72f);
  }

  boolean isDarkScene() {
    return nightFactor() > 0.35f || season == Season.AUTUMN;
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

  void setSeason(Season s) {
    if (s == null || s == this.season) return;
    this.season = s;
    saveSeason();
  }

  void loadSeason() {
    if (!configFile.isFile()) return;
    Properties p = new Properties();
    try (FileInputStream in = new FileInputStream(configFile)) {
      p.load(in);
      this.season = Season.fromKey(p.getProperty("season", "winter"));
      boolean night = Boolean.parseBoolean(p.getProperty("night", "false"));
      this.orbit = this.targetOrbit = night ? PI : 0f;
    } catch (Throwable ignored) {}
  }

  private void saveSeason() {
    Properties p = new Properties();
    p.setProperty("season", season.key);
    boolean night = Math.cos(targetOrbit) < 0.0;
    p.setProperty("night", String.valueOf(night));
    try {
      File parent = configFile.getParentFile();
      if (parent != null) parent.mkdirs();
      try (FileOutputStream out = new FileOutputStream(configFile)) {
        p.store(out, "Vex Client Theme");
      }
    } catch (Throwable ignored) {}
  }

  void step(int w, int h) {
    lastW = Math.max(1, w);
    lastH = Math.max(1, h);
    float diff = targetOrbit - orbit;
    if (Math.abs(diff) > 0.0008f) {
      orbit += diff * (draggingOrb ? 0.28f : 0.11f);
    } else {
      orbit = targetOrbit;
    }
  }

  void tick(int w, int h, boolean active) {
    if (active) step(w, h);
  }

  void pauseClock() {}

  void cancelCharge() {
    draggingOrb = false;
  }

  boolean isCharging() {
    return draggingOrb;
  }

  void startCharge(int mx, int my) {
    float hitR = Math.max(62f, lastH * 0.13f);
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

  void dragCharge(int mx, int my) {
    if (!draggingOrb) return;
    float dx = mx - dragStartX;
    float deltaAngle = (dx / Math.max(240f, lastW * 0.34f)) * PI;
    deltaAngle = Math.max(-PI * 1.15f, Math.min(PI * 1.15f, deltaAngle));
    targetOrbit = dragStartOrbit + deltaAngle;
  }

  void releaseCharge(int mx, int my) {
    if (!draggingOrb) return;
    draggingOrb = false;
    float dx = mx - dragStartX;
    if (Math.abs(dx) >= 28f) {
      // Complete the full orbital sweep in the swipe direction!
      targetOrbit = dragStartOrbit + (dx > 0 ? PI : -PI);
    } else {
      targetOrbit = dragStartOrbit;
    }
    saveSeason();
  }

  private static void drawCover(Graphics2D g, BufferedImage img, int w, int h, float alpha) {
    if (img == null || alpha <= 0.005f) return;
    Composite prev = g.getComposite();
    if (alpha < 0.995f) {
      g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, Math.min(1f, alpha)));
    }
    double scale = Math.max((double) w / img.getWidth(), (double) h / img.getHeight());
    int dw = (int) Math.ceil(img.getWidth() * scale);
    int dh = (int) Math.ceil(img.getHeight() * scale);
    g.drawImage(img, (w - dw) / 2, (h - dh) / 2, dw, dh, null);
    g.setComposite(prev);
  }

  void paint(Graphics2D g, int w, int h) {
    if (w <= 0 || h <= 0) return;
    lastW = w;
    lastH = h;
    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);

    float nf = nightFactor();
    float sf = sunsetFactor();

    if (nf < 0.99f) drawCover(g, dayBg.get(season), w, h, 1f);
    if (sf > 0.005f) drawCover(g, sunsetBg.get(season), w, h, sf);
    if (nf > 0.005f) drawCover(g, nightBg.get(season), w, h, nf);

    // Painted Sun on its orbital arc (fades smoothly as it dips below the horizon)
    float sx = orbX(0f), sy = orbY(0f);
    float sunAlpha = 1f - smoothstep((sy / h - 0.44f) / 0.16f);
    if (sunImage != null && sunAlpha > 0.01f) {
      int sz = Math.max(78, Math.min(156, (int) (h * 0.21f)));
      Composite prev = g.getComposite();
      g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, Math.min(1f, sunAlpha)));
      g.drawImage(sunImage, Math.round(sx) - sz / 2, Math.round(sy) - sz / 2, sz, sz, null);
      g.setComposite(prev);
    }

    // Painted Moon on the opposite side of the orbital arc
    float mx = orbX(PI), my = orbY(PI);
    float moonAlpha = 1f - smoothstep((my / h - 0.44f) / 0.16f);
    if (moonImage != null && moonAlpha > 0.01f) {
      int msz = Math.max(66, Math.min(130, (int) (h * 0.175f)));
      Composite prev = g.getComposite();
      g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, Math.min(1f, moonAlpha)));
      g.drawImage(moonImage, Math.round(mx) - msz / 2, Math.round(my) - msz / 2, msz, msz, null);
      g.setComposite(prev);
    }

    // Subtle top bar legibility scrim
    g.setComposite(AlphaComposite.SrcOver);
    g.setPaint(new GradientPaint(0, 0, new Color(10, 14, 24, 95), 0, 80, new Color(10, 14, 24, 0)));
    g.fillRect(0, 0, w, 80);
  }
}
