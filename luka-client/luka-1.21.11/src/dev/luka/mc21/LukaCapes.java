package dev.luka.mc21;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.class_1011;
import net.minecraft.class_1043;
import net.minecraft.class_12079;
import net.minecraft.class_2960;
import net.minecraft.class_310;

/** Zero-FPS-loss cape manager for Luka Client 1.21.11 (6 built-in presets + custom .png files from config/luka-capes/). */
public final class LukaCapes {
  public static final class CapeEntry {
    public final String id;
    public final String name;
    public final String desc;
    public final int swatchA;
    public final int swatchB;
    public final boolean custom;
    public final File customFile;

    public CapeEntry(String id, String name, String desc, int swatchA, int swatchB, boolean custom, File customFile) {
      this.id = id;
      this.name = name;
      this.desc = desc;
      this.swatchA = swatchA;
      this.swatchB = swatchB;
      this.custom = custom;
      this.customFile = customFile;
    }
  }

  private static final List<CapeEntry> CAPES = new ArrayList<>();
  private static final Map<String, class_12079.class_10726> ASSET_CACHE = new HashMap<>();
  private static String lastCachedId = null;
  private static class_12079.class_10726 lastCachedAsset = null;

  private LukaCapes() {}

  public static File getCapesDir() {
    File dir = new File(FabricLoader.getInstance().getConfigDir().toFile(), "luka-capes");
    if (!dir.exists()) dir.mkdirs();
    return dir;
  }

  public static void refresh() {
    CAPES.clear();
    ASSET_CACHE.clear();
    lastCachedId = null;
    lastCachedAsset = null;

    CAPES.add(new CapeEntry("none", "No Cape", "Use default Minecraft / Mojang cape", 0xFF2B243A, 0xFF1A1526, false, null));
    CAPES.add(new CapeEntry("luka_violet", "Luka Violet", "Signature Luka Client violet gradient", 0xFF9D4EDD, 0xFF240046, false, null));
    CAPES.add(new CapeEntry("obsidian_gold", "Obsidian Gold", "Dark obsidian with crisp gold emblem", 0xFFD4AF37, 0xFF14111A, false, null));
    CAPES.add(new CapeEntry("cyber_cyan", "Cyber Cyan", "Neon cyan energy wave on deep slate", 0xFF00E5FF, 0xFF0B1C2C, false, null));
    CAPES.add(new CapeEntry("crimson_pvp", "Crimson PvP", "Aggressive crimson blade crest", 0xFFFF2A55, 0xFF1C0910, false, null));
    CAPES.add(new CapeEntry("arctic_frost", "Arctic Frost", "Clean icy white & glacier blue", 0xFF90E0EF, 0xFF1B3A4B, false, null));
    CAPES.add(new CapeEntry("emerald_matrix", "Emerald Matrix", "Deep emerald digital stripe cape", 0xFF00E676, 0xFF091F14, false, null));

    File dir = getCapesDir();
    File[] files = dir.listFiles((d, name) -> name.toLowerCase(Locale.ROOT).endsWith(".png"));
    if (files != null) {
      Arrays.sort(files);
      for (File f : files) {
        String base = f.getName().substring(0, f.getName().length() - 4);
        String id = "custom:" + base.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_\\-]", "_");
        CAPES.add(new CapeEntry(id, base, "Custom PNG (" + f.getName() + ")", 0xFFC77DFF, 0xFF2C1E4A, true, f));
      }
    }
  }

  public static List<CapeEntry> all() {
    if (CAPES.isEmpty()) refresh();
    return CAPES;
  }

  public static void select(String id) {
    LukaConfig.INSTANCE.activeCape = id == null ? "none" : id;
    lastCachedId = null;
    lastCachedAsset = null;
    LukaConfig.save();
  }

  public static class_12079.class_10726 getActiveCapeAsset() {
    String id = LukaConfig.INSTANCE.activeCape;
    if (id == null || id.isEmpty() || "none".equals(id)) return null;
    if (id.equals(lastCachedId)) return lastCachedAsset;
    lastCachedId = id;
    lastCachedAsset = resolveAsset(id);
    return lastCachedAsset;
  }

  private static class_12079.class_10726 resolveAsset(String id) {
    if (ASSET_CACHE.containsKey(id)) return ASSET_CACHE.get(id);
    if (!id.startsWith("custom:")) {
      class_2960 texPath = class_2960.method_60655("luka21", "textures/capes/" + id + ".png");
      class_12079.class_10726 asset = new class_12079.class_10726(
          class_2960.method_60655("luka21", "capes/" + id), texPath);
      ASSET_CACHE.put(id, asset);
      return asset;
    }
    for (CapeEntry e : all()) {
      if (e.id.equals(id) && e.customFile != null && e.customFile.isFile()) {
        class_310 mc = class_310.method_1551();
        if (mc == null) return null;
        try (InputStream in = new FileInputStream(e.customFile)) {
          class_1011 img = class_1011.method_4309(in);
          String slug = id.substring("custom:".length());
          class_2960 texId = class_2960.method_60655("luka21", "custom_cape_" + slug);
          mc.method_1531().method_4616(texId, new class_1043(() -> "luka_cape_" + slug, img));
          class_12079.class_10726 asset = new class_12079.class_10726(texId, texId);
          ASSET_CACHE.put(id, asset);
          return asset;
        } catch (Exception ignored) {
          ASSET_CACHE.put(id, null);
          return null;
        }
      }
    }
    ASSET_CACHE.put(id, null);
    return null;
  }

  public static void openCapesFolder() {
    try {
      File dir = getCapesDir();
      String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
      if (os.contains("mac")) {
        new ProcessBuilder("open", dir.getAbsolutePath()).start();
      } else if (os.contains("win")) {
        new ProcessBuilder("explorer", dir.getAbsolutePath()).start();
      } else {
        new ProcessBuilder("xdg-open", dir.getAbsolutePath()).start();
      }
    } catch (Exception ignored) {}
  }
}
