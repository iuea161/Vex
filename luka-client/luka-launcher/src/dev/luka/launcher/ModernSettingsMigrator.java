package dev.luka.launcher;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Migrates the player's 1.8.9 settings (<root>/game/options.txt, servers.dat, and luka HUD config) into a
 * freshly installed modern Minecraft version (1.21.11 / 26.4) so keybinds, sensitivity, FOV, render distance,
 * audio levels, and server list carry over automatically. Never overwrites existing modern files.
 */
final class ModernSettingsMigrator {
  private ModernSettingsMigrator() {}

  private static final Map<Integer, String> LWJGL2_KEYS = buildKeyMap();

  /** Migrates options.txt, servers.dat, and (on 1.21.11) luka HUD & SubFrame configs if absent in {@code home}. */
  static void migrateIfNeeded(File root, File home, GameVersion v) throws IOException {
    if (!v.modern) return;
    File legacyGame = new File(root, "game");
    File modernGame = new File(home, "game");
    modernGame.mkdirs();

    // 1. Copy servers.dat if modern version has none yet
    File legacyServers = new File(legacyGame, "servers.dat");
    File modernServers = new File(modernGame, "servers.dat");
    if (legacyServers.isFile() && !modernServers.exists()) {
      Files.copy(legacyServers.toPath(), modernServers.toPath(), StandardCopyOption.REPLACE_EXISTING);
    }

    // 2. On 1.21.11, carry over luka HUD layout & SubFrame config from 1.8.9 if absent
    if (v == GameVersion.V1_21_11) {
      File modernCfg = new File(modernGame, "config");
      modernCfg.mkdirs();
      File legacyCbui = new File(legacyGame, "config/cbui.json");
      File modernLuka = new File(modernCfg, "luka.json");
      if (legacyCbui.isFile() && !modernLuka.exists()) {
        Files.copy(legacyCbui.toPath(), modernLuka.toPath(), StandardCopyOption.REPLACE_EXISTING);
      }
      File legacySub = new File(legacyGame, "config/subframe.properties");
      File modernSub = new File(modernCfg, "subframe.properties");
      if (legacySub.isFile() && !modernSub.exists()) {
        Files.copy(legacySub.toPath(), modernSub.toPath(), StandardCopyOption.REPLACE_EXISTING);
      }
    }

    // 3. Migrate 1.8.9 options.txt -> modern options.txt (only when options.txt doesn't exist yet)
    File modernOptions = new File(modernGame, "options.txt");
    if (modernOptions.exists()) {
      ensureDebugKeybinds(modernOptions);
      return;
    }

    Map<String, String> src = readOptions(new File(legacyGame, "options.txt"));
    Map<String, String> dst = new LinkedHashMap<>();

    String world = Installer.launchProperties(home).getProperty("worldVersion", "");
    if (!world.isEmpty()) dst.put("version", world);

    // Core gameplay & feel settings
    copyIfPresent(src, dst, "invertYMouse", "invertYMouse");
    copyIfPresent(src, dst, "mouseSensitivity", "mouseSensitivity");
    dst.put("rawMouseInput", "true");
    dst.put("autoJump", "false");

    // Both 1.8.9 and modern Minecraft (1.21.11 / 26.4) store fov in options.txt on the 0.0..1.0 scale
    // (where degrees = 70 + fov * 40, e.g. 0.425 -> 87°). Copy verbatim (clamped to valid range).
    String rawFov = src.get("fov");
    if (rawFov != null) {
      try {
        double fv = Double.parseDouble(rawFov.trim());
        if (fv > 2.0) fv = (fv - 70.0) / 40.0;
        fv = Math.max(-1.0, Math.min(1.0, fv));
        dst.put("fov", Double.toString(fv));
      } catch (NumberFormatException ignored) {}
    }

    copyIfPresent(src, dst, "gamma", "gamma");
    String rd = src.get("renderDistance");
    if (rd != null) {
      dst.put("renderDistance", rd);
      try {
        int rdi = Integer.parseInt(rd.trim());
        dst.put("simulationDistance", Integer.toString(Math.max(5, Math.min(6, rdi))));
      } catch (NumberFormatException ignored) {
        dst.put("simulationDistance", "5");
      }
    } else {
      dst.put("renderDistance", "12");
      dst.put("simulationDistance", "5");
    }

    copyIfPresent(src, dst, "guiScale", "guiScale");
    copyIfPresent(src, dst, "particles", "particles");
    copyIfPresent(src, dst, "bobView", "bobView");
    copyIfPresent(src, dst, "fullscreen", "fullscreen");

    // Always start uncapped & low-latency (matching 1.8.9 maxFps:260, enableVsync:false)
    dst.put("maxFps", src.containsKey("maxFps") ? src.get("maxFps") : "260");
    dst.put("enableVsync", src.containsKey("enableVsync") ? src.get("enableVsync") : "false");

    // Use "custom" preset so modern Minecraft does not overwrite renderDistance/particles/ao/clouds with preset defaults.
    dst.put("graphicsPreset", "\"custom\"");
    String fancy = src.get("fancyGraphics");
    if ("false".equalsIgnoreCase(fancy)) {
      dst.put("graphicsMode", "0");
    } else if ("true".equalsIgnoreCase(fancy)) {
      dst.put("graphicsMode", "1");
    }
    String ao = src.get("ao");
    if ("0".equals(ao)) dst.put("ao", "false");
    else if (ao != null) dst.put("ao", "true");

    String clouds = src.get("renderClouds");
    if (clouds != null) {
      String cl = clouds.trim().replace("\"", "");
      if ("false".equalsIgnoreCase(cl) || "0".equals(cl)) dst.put("renderClouds", "\"false\"");
      else if ("fast".equalsIgnoreCase(cl) || "1".equals(cl)) dst.put("renderClouds", "\"fast\"");
      else dst.put("renderClouds", "\"true\"");
    }
    copyIfPresent(src, dst, "mipmapLevels", "mipmapLevels");
    copyIfPresent(src, dst, "entityShadows", "entityShadows");
    dst.put("biomeBlendRadius", "0");
    dst.put("entityDistanceScaling", "0.75");
    dst.put("prioritizeChunkUpdates", "0");
    dst.put("weatherRadius", "4");
    dst.put("damageTiltStrength", "0.25");
    dst.put("fovEffectScale", "0.0");
    dst.put("screenEffectScale", "0.0");
    dst.put("darknessEffectScale", "0.0");
    dst.put("glintStrength", "0.5");
    dst.put("hideLightningFlash", "true");

    // Language, chat, UI preferences
    copyIfPresent(src, dst, "lang", "lang");
    copyIfPresent(src, dst, "chatVisibility", "chatVisibility");
    copyIfPresent(src, dst, "chatColors", "chatColors");
    copyIfPresent(src, dst, "chatLinks", "chatLinks");
    copyIfPresent(src, dst, "chatLinksPrompt", "chatLinksPrompt");
    copyIfPresent(src, dst, "chatOpacity", "chatOpacity");
    copyIfPresent(src, dst, "chatHeightFocused", "chatHeightFocused");
    copyIfPresent(src, dst, "chatHeightUnfocused", "chatHeightUnfocused");
    copyIfPresent(src, dst, "chatScale", "chatScale");
    copyIfPresent(src, dst, "chatWidth", "chatWidth");
    copyIfPresent(src, dst, "pauseOnLostFocus", "pauseOnLostFocus");
    copyIfPresent(src, dst, "heldItemTooltips", "heldItemTooltips");
    copyIfPresent(src, dst, "advancedItemTooltips", "advancedItemTooltips");
    copyIfPresent(src, dst, "forceUnicodeFont", "forceUnicodeFont");
    copyIfPresent(src, dst, "reducedDebugInfo", "reducedDebugInfo");
    copyIfPresent(src, dst, "realmsNotifications", "realmsNotifications");
    copyIfPresent(src, dst, "hideServerAddress", "hideServerAddress");
    copyIfPresent(src, dst, "directionalAudio", "directionalAudio");
    copyIfPresent(src, dst, "showSubtitles", "showSubtitles");

    // Skip onboarding & tutorial hints
    dst.put("onboardAccessibility", "false");
    dst.put("tutorialStep", "none");

    // Sound categories & skin model parts
    for (Map.Entry<String, String> e : src.entrySet()) {
      String k = e.getKey();
      if (k.startsWith("soundCategory_") || k.startsWith("modelPart_")) {
        dst.put(k, e.getValue());
      }
    }

    // Keybinds: translate LWJGL2 integer codes to modern key.keyboard.* / key.mouse.*, and keep existing modern strings
    for (Map.Entry<String, String> e : src.entrySet()) {
      String k = e.getKey();
      if (!k.startsWith("key_")) continue;
      if (isLegacyOnlyKey(k)) continue;
      String val = e.getValue().trim();
      if (val.startsWith("key.")) {
        if ((k.equals("key_key.debug.overlay") || k.equals("key_key.debug.modifier")) && val.equals("key.keyboard.unknown")) {
          dst.put(k, "key.keyboard.f3");
        } else {
          dst.put(k, val);
        }
      } else {
        try {
          int code = Integer.parseInt(val);
          String mapped = translateLwjgl2Key(code);
          if ((k.equals("key_key.debug.overlay") || k.equals("key_key.debug.modifier")) && mapped.equals("key.keyboard.unknown")) {
            mapped = "key.keyboard.f3";
          }
          dst.put(k, mapped);
        } catch (NumberFormatException ignored) {}
      }
    }
    dst.putIfAbsent("key_key.debug.overlay", "key.keyboard.f3");
    dst.putIfAbsent("key_key.debug.modifier", "key.keyboard.f3");

    List<String> lines = new ArrayList<>(dst.size() + 1);
    for (Map.Entry<String, String> e : dst.entrySet()) {
      lines.add(e.getKey() + ":" + e.getValue());
    }
    lines.add("");
    byte[] bytes = String.join(System.lineSeparator(), lines).getBytes(StandardCharsets.UTF_8);
    File part = new File(modernOptions.getPath() + ".part");
    Files.write(part.toPath(), bytes);
    Files.move(part.toPath(), modernOptions.toPath(), StandardCopyOption.REPLACE_EXISTING);
  }

  private static boolean isLegacyOnlyKey(String k) {
    String lower = k.toLowerCase(Locale.ROOT);
    return lower.startsWith("key_key.stream")
        || lower.startsWith("key_iris.")
        || lower.startsWith("key_key.dynamic_fps.")
        || lower.contains("pvp coach");
  }

  /** Repairs F3 debug overlay/modifier keybinds if an earlier 1.8.9 migration bound them to unknown. */
  private static void ensureDebugKeybinds(File optionsFile) {
    try {
      List<String> lines = Files.readAllLines(optionsFile.toPath(), StandardCharsets.UTF_8);
      boolean changed = false;
      for (int i = 0; i < lines.size(); i++) {
        String l = lines.get(i);
        if (l.equals("key_key.debug.overlay:key.keyboard.unknown")) {
          lines.set(i, "key_key.debug.overlay:key.keyboard.f3");
          changed = true;
        } else if (l.equals("key_key.debug.modifier:key.keyboard.unknown")) {
          lines.set(i, "key_key.debug.modifier:key.keyboard.f3");
          changed = true;
        }
      }
      if (changed) {
        Files.write(optionsFile.toPath(), lines, StandardCharsets.UTF_8);
      }
    } catch (IOException ignored) {}
  }

  private static void copyIfPresent(Map<String, String> src, Map<String, String> dst, String from, String to) {
    String val = src.get(from);
    if (val != null) dst.put(to, val);
  }

  private static Map<String, String> readOptions(File file) {
    Map<String, String> out = new LinkedHashMap<>();
    if (!file.isFile()) return out;
    try {
      for (String line : Files.readAllLines(file.toPath(), StandardCharsets.UTF_8)) {
        int colon = line.indexOf(':');
        if (colon <= 0) continue;
        String k = line.substring(0, colon);
        String v = line.substring(colon + 1);
        out.put(k, v);
      }
    } catch (IOException ignored) {}
    return out;
  }

  /** Converts a Minecraft 1.8.9 LWJGL 2 key/mouse code into a modern LWJGL 3 / MC 1.13+ InputConstants key string. */
  static String translateLwjgl2Key(int code) {
    if (code == 0) return "key.keyboard.unknown";
    if (code < 0) {
      int btn = code + 100; // -100 -> 0 (left), -99 -> 1 (right), -98 -> 2 (middle), -97 -> 3 (mouse.4), ...
      if (btn == 0) return "key.mouse.left";
      if (btn == 1) return "key.mouse.right";
      if (btn == 2) return "key.mouse.middle";
      if (btn >= 3 && btn <= 7) return "key.mouse." + (btn + 1);
      return "key.keyboard.unknown";
    }
    return LWJGL2_KEYS.getOrDefault(code, "key.keyboard.unknown");
  }

  private static Map<Integer, String> buildKeyMap() {
    Map<Integer, String> m = new HashMap<>();
    m.put(1, "key.keyboard.escape");
    m.put(2, "key.keyboard.1");
    m.put(3, "key.keyboard.2");
    m.put(4, "key.keyboard.3");
    m.put(5, "key.keyboard.4");
    m.put(6, "key.keyboard.5");
    m.put(7, "key.keyboard.6");
    m.put(8, "key.keyboard.7");
    m.put(9, "key.keyboard.8");
    m.put(10, "key.keyboard.9");
    m.put(11, "key.keyboard.0");
    m.put(12, "key.keyboard.minus");
    m.put(13, "key.keyboard.equal");
    m.put(14, "key.keyboard.backspace");
    m.put(15, "key.keyboard.tab");
    m.put(16, "key.keyboard.q");
    m.put(17, "key.keyboard.w");
    m.put(18, "key.keyboard.e");
    m.put(19, "key.keyboard.r");
    m.put(20, "key.keyboard.t");
    m.put(21, "key.keyboard.y");
    m.put(22, "key.keyboard.u");
    m.put(23, "key.keyboard.i");
    m.put(24, "key.keyboard.o");
    m.put(25, "key.keyboard.p");
    m.put(26, "key.keyboard.left.bracket");
    m.put(27, "key.keyboard.right.bracket");
    m.put(28, "key.keyboard.enter");
    m.put(29, "key.keyboard.left.control");
    m.put(30, "key.keyboard.a");
    m.put(31, "key.keyboard.s");
    m.put(32, "key.keyboard.d");
    m.put(33, "key.keyboard.f");
    m.put(34, "key.keyboard.g");
    m.put(35, "key.keyboard.h");
    m.put(36, "key.keyboard.j");
    m.put(37, "key.keyboard.k");
    m.put(38, "key.keyboard.l");
    m.put(39, "key.keyboard.semicolon");
    m.put(40, "key.keyboard.apostrophe");
    m.put(41, "key.keyboard.grave.accent");
    m.put(42, "key.keyboard.left.shift");
    m.put(43, "key.keyboard.backslash");
    m.put(44, "key.keyboard.z");
    m.put(45, "key.keyboard.x");
    m.put(46, "key.keyboard.c");
    m.put(47, "key.keyboard.v");
    m.put(48, "key.keyboard.b");
    m.put(49, "key.keyboard.n");
    m.put(50, "key.keyboard.m");
    m.put(51, "key.keyboard.comma");
    m.put(52, "key.keyboard.period");
    m.put(53, "key.keyboard.slash");
    m.put(54, "key.keyboard.right.shift");
    m.put(55, "key.keyboard.keypad.multiply");
    m.put(56, "key.keyboard.left.alt");
    m.put(57, "key.keyboard.space");
    m.put(58, "key.keyboard.caps.lock");
    m.put(59, "key.keyboard.f1");
    m.put(60, "key.keyboard.f2");
    m.put(61, "key.keyboard.f3");
    m.put(62, "key.keyboard.f4");
    m.put(63, "key.keyboard.f5");
    m.put(64, "key.keyboard.f6");
    m.put(65, "key.keyboard.f7");
    m.put(66, "key.keyboard.f8");
    m.put(67, "key.keyboard.f9");
    m.put(68, "key.keyboard.f10");
    m.put(69, "key.keyboard.num.lock");
    m.put(70, "key.keyboard.scroll.lock");
    m.put(71, "key.keyboard.keypad.7");
    m.put(72, "key.keyboard.keypad.8");
    m.put(73, "key.keyboard.keypad.9");
    m.put(74, "key.keyboard.keypad.subtract");
    m.put(75, "key.keyboard.keypad.4");
    m.put(76, "key.keyboard.keypad.5");
    m.put(77, "key.keyboard.keypad.6");
    m.put(78, "key.keyboard.keypad.add");
    m.put(79, "key.keyboard.keypad.1");
    m.put(80, "key.keyboard.keypad.2");
    m.put(81, "key.keyboard.keypad.3");
    m.put(82, "key.keyboard.keypad.0");
    m.put(83, "key.keyboard.keypad.decimal");
    m.put(87, "key.keyboard.f11");
    m.put(88, "key.keyboard.f12");
    m.put(100, "key.keyboard.f13");
    m.put(101, "key.keyboard.f14");
    m.put(102, "key.keyboard.f15");
    m.put(156, "key.keyboard.keypad.enter");
    m.put(157, "key.keyboard.right.control");
    m.put(181, "key.keyboard.keypad.divide");
    m.put(183, "key.keyboard.print.screen");
    m.put(184, "key.keyboard.right.alt");
    m.put(197, "key.keyboard.pause");
    m.put(199, "key.keyboard.home");
    m.put(200, "key.keyboard.up");
    m.put(201, "key.keyboard.page.up");
    m.put(203, "key.keyboard.left");
    m.put(205, "key.keyboard.right");
    m.put(207, "key.keyboard.end");
    m.put(208, "key.keyboard.down");
    m.put(209, "key.keyboard.page.down");
    m.put(210, "key.keyboard.insert");
    m.put(211, "key.keyboard.delete");
    m.put(219, "key.keyboard.left.win");
    m.put(220, "key.keyboard.right.win");
    return m;
  }
}
