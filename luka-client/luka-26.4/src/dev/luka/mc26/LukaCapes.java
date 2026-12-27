package dev.luka.mc26;

import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.Base64TextureProvider2d;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;

/**
 * Zero-FPS-overhead Cape manager for Luka Client 26.4.
 * Supports 6 crisp built-in preset capes plus unlimited custom .png capes dropped into config/luka-capes/.
 */
public final class LukaCapes {
  public static final class CapeEntry {
    public final String id;
    public final String name;
    public final int previewTop, previewBottom, previewAccent;
    public final boolean custom;
    public final File file;
    CapeEntry(String id, String name, int top, int bot, int acc, boolean custom, File file) {
      this.id = id; this.name = name; this.previewTop = top; this.previewBottom = bot;
      this.previewAccent = acc; this.custom = custom; this.file = file;
    }
  }

  private static final List<CapeEntry> entries = new ArrayList<>();
  private static final Map<String, ClientAsset.Texture> assetCache = new HashMap<>();
  private static final File CAPES_DIR = new File(FabricLoader.getInstance().getConfigDir().toFile(), "luka-capes");

  private LukaCapes() {}

  public static File capesDir() {
    CAPES_DIR.mkdirs();
    return CAPES_DIR;
  }

  public static void refresh() {
    entries.clear();
    entries.add(new CapeEntry("none", "No Cape", 0xFF1C1826, 0xFF14111C, 0xFF5A526B, false, null));
    entries.add(new CapeEntry("luka_violet", "Luka Violet", 0xFF180E30, 0xFF7C2DE2, 0xFFC77DFF, false, null));
    entries.add(new CapeEntry("obsidian_gold", "Obsidian Gold", 0xFF100F14, 0xFF2A2212, 0xFFF5C451, false, null));
    entries.add(new CapeEntry("cyber_cyan", "Cyber Cyan", 0xFF0A1424, 0xFF0C5C82, 0xFF38E8FF, false, null));
    entries.add(new CapeEntry("crimson_pvp", "Crimson PvP", 0xFF1A0A0E, 0xFF8A1226, 0xFFFF5268, false, null));
    entries.add(new CapeEntry("arctic_frost", "Arctic Frost", 0xFF162238, 0xFF568EC4, 0xFFBAE6FF, false, null));
    entries.add(new CapeEntry("emerald_matrix", "Emerald Matrix", 0xFF0A1A14, 0xFF10704A, 0xFF34EB9C, false, null));

    File dir = capesDir();
    File[] files = dir.listFiles((d, n) -> n.toLowerCase(Locale.ROOT).endsWith(".png"));
    if (files != null) {
      java.util.Arrays.sort(files, (a, b) -> a.getName().compareToIgnoreCase(b.getName()));
      for (File f : files) {
        String fname = f.getName();
        String nice = fname.substring(0, fname.length() - 4).replace('_', ' ').replace('-', ' ');
        entries.add(new CapeEntry("custom:" + fname, nice, 0xFF23193A, 0xFF472C7A, 0xFFC77DFF, true, f));
      }
    }
  }

  public static List<CapeEntry> all() {
    if (entries.isEmpty()) refresh();
    return entries;
  }

  public static void openCapesFolder() {
    File dir = capesDir();
    try {
      new ProcessBuilder("open", dir.getAbsolutePath()).start();
    } catch (Exception ignored) {}
  }

  public static ClientAsset.Texture activeCapeAsset() {
    String id = LukaConfig.INSTANCE.activeCape;
    if (id == null || id.isEmpty() || "none".equals(id)) return null;
    ClientAsset.Texture cached = assetCache.get(id);
    if (cached != null) return cached;

    if (!id.startsWith("custom:")) {
      Identifier loc = Identifier.fromNamespaceAndPath("luka26", "capes/" + id);
      ClientAsset.Texture tex = new ClientAsset.ResourceTexture(loc);
      assetCache.put(id, tex);
      return tex;
    }

    String fname = id.substring("custom:".length());
    File f = new File(capesDir(), fname);
    if (!f.isFile()) return null;
    try {
      byte[] bytes = Files.readAllBytes(f.toPath());
      String b64 = Base64.getEncoder().encodeToString(bytes);
      String safe = fname.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9._-]", "_");
      Identifier texId = Identifier.fromNamespaceAndPath("luka26", "custom_cape_" + safe);
      Minecraft mc = Minecraft.getInstance();
      if (mc != null && mc.getTextureManager() != null) {
        mc.getTextureManager().registerProvider(texId, new Base64TextureProvider2d(b64));
        ClientAsset.Texture tex = new ClientAsset.ResourceTexture(texId, texId);
        assetCache.put(id, tex);
        return tex;
      }
    } catch (Exception ignored) {}
    return null;
  }

  public static void invalidateCache() {
    assetCache.clear();
  }
}
