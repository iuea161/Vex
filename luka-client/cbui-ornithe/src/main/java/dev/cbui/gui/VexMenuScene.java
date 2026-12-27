package dev.cbui.gui;

import dev.cbui.render.Draw;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.Properties;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.Display;

/**
 * Painterly multi-layer seasonal backdrop for Vex Client 1.8.9 menus:
 * - Real ardia.dev-style Day, Sunset, and Starry Night paintings per season.
 * - Real painted soft-impasto Sun (sun.png) and Moon (moon.png).
 * - Tap & drag the Sun or Moon left/right to orbit it smoothly around the sky and switch Day <-> Night!
 * - ZERO in-game FPS cost (never called when a world is loaded; pauses when unfocused).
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
        public final ResourceLocation dayTex;
        public final ResourceLocation sunsetTex;
        public final ResourceLocation nightTex;

        Season(String label, String key, int accent, int accentLight, int glassTint) {
            this.label = label;
            this.key = key;
            this.accent = accent;
            this.accentLight = accentLight;
            this.glassTint = glassTint;
            this.dayTex = new ResourceLocation("cbui", "vex/" + key + ".png");
            this.sunsetTex = new ResourceLocation("cbui", "vex/" + key + "_sunset.png");
            this.nightTex = new ResourceLocation("cbui", "vex/" + key + "_night.png");
        }

        public static Season fromKey(String k) {
            if (k == null) return WINTER;
            for (Season s : values()) if (s.key.equalsIgnoreCase(k.trim())) return s;
            return WINTER;
        }
    }

    private static final float PI = (float) Math.PI;
    private static final float BASE_ANGLE = 0.52f;

    public static final ResourceLocation LOGO_TEX = new ResourceLocation("cbui", "vex/logo.png");
    public static final ResourceLocation SUN_TEX = new ResourceLocation("cbui", "vex/sun.png");
    public static final ResourceLocation MOON_TEX = new ResourceLocation("cbui", "vex/moon.png");
    public static final VexMenuScene INSTANCE = new VexMenuScene();

    private Season season = Season.WINTER;
    private float orbit = 0f;
    private float targetOrbit = 0f;
    private float dragStartOrbit = 0f;
    private int dragStartX = 0;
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

    public boolean isCharging() { return draggingOrb; }

    public void startCharge(int mx, int my) {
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

    public void dragCharge(int mx, int my) {
        if (!draggingOrb) return;
        float dx = mx - dragStartX;
        float deltaAngle = (dx / Math.max(160f, lastW * 0.34f)) * PI;
        deltaAngle = Math.max(-PI * 1.15f, Math.min(PI * 1.15f, deltaAngle));
        targetOrbit = dragStartOrbit + deltaAngle;
    }

    public void releaseCharge(int mx, int my) {
        if (!draggingOrb) return;
        draggingOrb = false;
        float dx = mx - dragStartX;
        if (Math.abs(dx) >= 22f) {
            targetOrbit = dragStartOrbit + (dx > 0 ? PI : -PI);
        } else {
            targetOrbit = dragStartOrbit;
        }
        saveToDisk();
    }

    public void render(int w, int h, boolean interactive, boolean dimForSubScreen) {
        if (w <= 0 || h <= 0) return;
        lastW = w;
        lastH = h;
        if (Display.isActive()) {
            float diff = targetOrbit - orbit;
            if (Math.abs(diff) > 0.0008f) {
                orbit += diff * (draggingOrb ? 0.25f : 0.09f);
            } else {
                orbit = targetOrbit;
            }
        }

        float scale = Math.max(w / 1280f, h / 720f);
        float dw = 1280f * scale;
        float dh = 720f * scale;
        float dx = (w - dw) / 2f;
        float dy = (h - dh) / 2f;

        float nf = nightFactor();
        float sf = sunsetFactor();

        GlStateManager.color(1f, 1f, 1f, 1f);
        if (nf < 0.99f) Draw.texture(season.dayTex, dx, dy, dw, dh, 1f);
        if (sf > 0.005f) Draw.texture(season.sunsetTex, dx, dy, dw, dh, sf);
        if (nf > 0.005f) Draw.texture(season.nightTex, dx, dy, dw, dh, nf);

        // Painted Sun on orbital arc
        float sx = orbX(0f), sy = orbY(0f);
        float sunAlpha = 1f - smoothstep((sy / h - 0.44f) / 0.16f);
        if (sunAlpha > 0.01f) {
            float sz = Math.max(46f, Math.min(112f, h * 0.21f));
            Draw.texture(SUN_TEX, sx - sz / 2f, sy - sz / 2f, sz, sz, sunAlpha);
        }

        // Painted Moon on opposite side of orbital arc
        float mx = orbX(PI), my = orbY(PI);
        float moonAlpha = 1f - smoothstep((my / h - 0.44f) / 0.16f);
        if (moonAlpha > 0.01f) {
            float msz = Math.max(38f, Math.min(92f, h * 0.175f));
            Draw.texture(MOON_TEX, mx - msz / 2f, my - msz / 2f, msz, msz, moonAlpha);
        }

        if (dimForSubScreen) {
            Draw.rect(0, 0, w, h, 0x620B101C);
        }
    }
}
