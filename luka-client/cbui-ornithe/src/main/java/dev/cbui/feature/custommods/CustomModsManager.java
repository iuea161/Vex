package dev.cbui.feature.custommods;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Pure-Java manager for user-added {@code .jar} mods inside Luka's {@code game/mods} directory.
 * Built-in Luka jars (listed in {@code managed-mods.txt} or matching {@link #LUKA_JAR}) are protected and never modified.
 */
public final class CustomModsManager {
  public static final String DISABLED_SUFFIX = ".disabled";

  /** Matches Luka's own bundled mod jars (same pattern as the launcher's Installer.LUKA_JAR). */
  private static final Pattern LUKA_JAR = Pattern.compile(
      "(?i)^((cbui|envoy|hcfopt|subframe|motionblur|fastpacks|fullbright|bakeplus|customsky|customcolors)-ornithe-[^/\\\\]*|astatine-[^/\\\\]*)\\.jar(\\.enc)?(\\.disabled)?$");

  private static final String WINDOWS_PICKER =
      "$ErrorActionPreference = 'Stop'\n"
          + "Add-Type -AssemblyName System.Windows.Forms\n"
          + "$dlg = New-Object System.Windows.Forms.OpenFileDialog\n"
          + "$dlg.Title = 'Select 1.8.9 Fabric / Ornithe Mod (.jar)'\n"
          + "$dlg.Filter = 'Mod JAR files (*.jar)|*.jar'\n"
          + "$dlg.Multiselect = $true\n"
          + "if ($dlg.ShowDialog() -eq [System.Windows.Forms.DialogResult]::OK) {\n"
          + "  foreach ($f in $dlg.FileNames) { [Console]::Out.WriteLine($f) }\n"
          + "}\n";

  private static volatile boolean changedInSession;

  private CustomModsManager() {}

  public static boolean changedInSession() {
    return changedInSession;
  }

  public static void markChanged() {
    changedInSession = true;
  }

  /** One custom mod jar (enabled or disabled) in the game's mods folder. */
  public static final class ModEntry {
    public final File file;
    public final String fileName;
    public final String baseJarName;
    public final String displayName;
    public final String modId;
    public final String version;
    public final String description;
    public final boolean enabled;
    public final boolean fabricMod;
    public final boolean forgeMod;
    public final long sizeBytes;

    public ModEntry(File file, String baseJarName, String displayName, String modId, String version,
        String description, boolean enabled, boolean fabricMod, boolean forgeMod, long sizeBytes) {
      this.file = file;
      this.fileName = file.getName();
      this.baseJarName = baseJarName;
      this.displayName = displayName;
      this.modId = modId;
      this.version = version;
      this.description = description;
      this.enabled = enabled;
      this.fabricMod = fabricMod;
      this.forgeMod = forgeMod;
      this.sizeBytes = sizeBytes;
    }
  }

  /** Result of adding a user mod jar into the mods directory. */
  public static final class AddResult {
    public final boolean ok;
    public final String message;
    public final boolean fabricMod;
    public final ModEntry entry;

    private AddResult(boolean ok, String message, boolean fabricMod, ModEntry entry) {
      this.ok = ok;
      this.message = message;
      this.fabricMod = fabricMod;
      this.entry = entry;
    }

    static AddResult ok(ModEntry entry, String message) {
      return new AddResult(true, message, entry.fabricMod, entry);
    }

    static AddResult fail(String message) {
      return new AddResult(false, message, false, null);
    }
  }

  /** Reads managed filenames (lower-cased) from the launcher's {@code managed-mods.txt}. */
  public static Set<String> readManagedNames(File managedListFile) {
    Set<String> managed = new HashSet<String>();
    if (managedListFile == null || !managedListFile.isFile()) return managed;
    try {
      List<String> lines = Files.readAllLines(managedListFile.toPath(), StandardCharsets.UTF_8);
      for (String line : lines) {
        String trimmed = line.trim();
        if (!trimmed.isEmpty()) managed.add(trimmed.toLowerCase(Locale.ROOT));
      }
    } catch (IOException ignored) {
    }
    return managed;
  }

  public static boolean isProtectedName(String fileName, Set<String> managedNames) {
    if (fileName == null || fileName.isEmpty()) return true;
    String lower = fileName.toLowerCase(Locale.ROOT);
    String base = lower.endsWith(DISABLED_SUFFIX)
        ? lower.substring(0, lower.length() - DISABLED_SUFFIX.length())
        : lower;
    if (managedNames != null && (managedNames.contains(lower) || managedNames.contains(base))) return true;
    return LUKA_JAR.matcher(fileName).matches();
  }

  /** Lists all user-added mods (enabled {@code .jar} and disabled {@code .jar.disabled}), sorted alphabetically. */
  public static List<ModEntry> listUserMods(File modsDir, File managedListFile) {
    if (modsDir == null || !modsDir.isDirectory()) return Collections.emptyList();
    File[] files = modsDir.listFiles();
    if (files == null || files.length == 0) return Collections.emptyList();

    Set<String> managed = readManagedNames(managedListFile);
    List<ModEntry> out = new ArrayList<ModEntry>();
    for (File file : files) {
      if (!file.isFile()) continue;
      String name = file.getName();
      String lower = name.toLowerCase(Locale.ROOT);
      if (lower.endsWith(".part") || lower.endsWith(".download") || lower.endsWith(".tmp")) continue;
      boolean enabled;
      String baseJar;
      if (lower.endsWith(".jar")) {
        enabled = true;
        baseJar = name;
      } else if (lower.endsWith(".jar" + DISABLED_SUFFIX)) {
        enabled = false;
        baseJar = name.substring(0, name.length() - DISABLED_SUFFIX.length());
      } else {
        continue;
      }
      if (isProtectedName(name, managed)) continue;
      out.add(inspectJar(file, baseJar, enabled));
    }
    Collections.sort(out, new Comparator<ModEntry>() {
      @Override public int compare(ModEntry a, ModEntry b) {
        int c = a.displayName.compareToIgnoreCase(b.displayName);
        return c != 0 ? c : a.baseJarName.compareToIgnoreCase(b.baseJarName);
      }
    });
    return out;
  }

  /** Counts how many built-in/managed mods live in {@code modsDir} (for the info bar). */
  public static int countBuiltInMods(File modsDir, File managedListFile) {
    if (modsDir == null || !modsDir.isDirectory()) return 0;
    File[] files = modsDir.listFiles();
    if (files == null) return 0;
    Set<String> managed = readManagedNames(managedListFile);
    int count = 0;
    for (File file : files) {
      if (!file.isFile()) continue;
      String lower = file.getName().toLowerCase(Locale.ROOT);
      if (lower.endsWith(".jar") && isProtectedName(file.getName(), managed)) count++;
    }
    return count;
  }

  /** Inspects a jar file for {@code fabric.mod.json} (or Forge metadata) without throwing on corrupt zips. */
  public static ModEntry inspectJar(File file, String baseJarName, boolean enabled) {
    String fallbackName = baseJarName.endsWith(".jar")
        ? baseJarName.substring(0, baseJarName.length() - 4)
        : baseJarName;
    String displayName = fallbackName;
    String modId = "";
    String version = "";
    String description = "";
    boolean fabricMod = false;
    boolean forgeMod = false;

    try (ZipFile zip = new ZipFile(file)) {
      ZipEntry fmj = zip.getEntry("fabric.mod.json");
      if (fmj != null) {
        fabricMod = true;
        try (InputStreamReader reader = new InputStreamReader(zip.getInputStream(fmj), StandardCharsets.UTF_8)) {
          JsonElement parsed = new JsonParser().parse(reader);
          if (parsed != null && parsed.isJsonObject()) {
            JsonObject obj = parsed.getAsJsonObject();
            String n = jsonString(obj, "name");
            modId = jsonString(obj, "id");
            version = jsonString(obj, "version");
            description = jsonString(obj, "description");
            if (!n.isEmpty()) displayName = n;
            else if (!modId.isEmpty()) displayName = modId;
          }
        } catch (Throwable ignored) {
          // keep fallback name
        }
      } else if (zip.getEntry("mcmod.info") != null || zip.getEntry("META-INF/mods.toml") != null) {
        forgeMod = true;
      }
    } catch (Throwable ignored) {
      // unreadable jar still appears so the user can disable or remove it
    }
    return new ModEntry(file, baseJarName, displayName, modId, version, description, enabled, fabricMod, forgeMod, file.length());
  }

  private static String jsonString(JsonObject obj, String key) {
    if (!obj.has(key)) return "";
    JsonElement el = obj.get(key);
    return el != null && el.isJsonPrimitive() ? el.getAsString().trim() : "";
  }

  /** Validates and copies a user-selected {@code .jar} into {@code modsDir}. */
  public static AddResult addModFile(File source, File modsDir, File managedListFile) {
    if (source == null || !source.isFile()) return AddResult.fail("File does not exist.");
    String name = source.getName();
    if (!name.toLowerCase(Locale.ROOT).endsWith(".jar")) {
      return AddResult.fail("Only .jar mod files can be added (" + name + ").");
    }
    Set<String> managed = readManagedNames(managedListFile);
    if (isProtectedName(name, managed)) {
      return AddResult.fail("Cannot overwrite built-in Luka mod: " + name);
    }
    // Verify the jar is a valid zip archive before copying it into the mods folder
    try (ZipFile zip = new ZipFile(source)) {
      if (zip.size() <= 0) return AddResult.fail("Empty JAR file: " + name);
    } catch (IOException badZip) {
      return AddResult.fail("Invalid or corrupt JAR file: " + name);
    }

    if (!modsDir.isDirectory() && !modsDir.mkdirs()) {
      return AddResult.fail("Could not create mods folder.");
    }

    File target = new File(modsDir, name);
    try {
      if (source.getCanonicalFile().equals(target.getCanonicalFile())) {
        ModEntry existing = inspectJar(target, name, true);
        return AddResult.ok(existing, existing.displayName + " is already in the mods folder.");
      }
    } catch (IOException ignored) {
    }

    File tmp = new File(modsDir, name + ".tmp");
    try {
      Files.copy(source.toPath(), tmp.toPath(), StandardCopyOption.REPLACE_EXISTING);
      Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING);
      File disabledTwin = new File(modsDir, name + DISABLED_SUFFIX);
      if (disabledTwin.isFile()) Files.deleteIfExists(disabledTwin.toPath());
    } catch (IOException error) {
      try { Files.deleteIfExists(tmp.toPath()); } catch (IOException ignored) {}
      return AddResult.fail("Could not copy " + name + ": " + error.getMessage());
    }

    markChanged();
    ModEntry entry = inspectJar(target, name, true);
    if (!entry.fabricMod) {
      String hint = entry.forgeMod
          ? "Added " + entry.displayName + " (Forge mod - Luka uses 1.8.9 Fabric/Ornithe mods)"
          : "Added " + entry.displayName + " (no fabric.mod.json found - verify compatibility)";
      return AddResult.ok(entry, hint);
    }
    return AddResult.ok(entry, "Added " + entry.displayName + " — restart Luka to load it.");
  }

  /** Enables or disables a user mod by renaming {@code .jar} ↔ {@code .jar.disabled}. */
  public static File setEnabled(ModEntry entry, boolean enable, File managedListFile) throws IOException {
    if (entry == null || entry.file == null) throw new IOException("No mod selected.");
    Set<String> managed = readManagedNames(managedListFile);
    if (isProtectedName(entry.fileName, managed)) throw new IOException("Built-in Luka mods cannot be toggled here.");
    if (entry.enabled == enable) return entry.file;
    File target = new File(entry.file.getParentFile(), enable ? entry.baseJarName : entry.baseJarName + DISABLED_SUFFIX);
    Files.move(entry.file.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING);
    markChanged();
    return target;
  }

  /** Permanently deletes a user mod file from the mods folder. */
  public static void remove(ModEntry entry, File managedListFile) throws IOException {
    if (entry == null || entry.file == null) throw new IOException("No mod selected.");
    Set<String> managed = readManagedNames(managedListFile);
    if (isProtectedName(entry.fileName, managed)) throw new IOException("Built-in Luka mods cannot be removed.");
    Files.deleteIfExists(entry.file.toPath());
    markChanged();
  }

  /** Formats a byte size cleanly for the mod list. */
  public static String formatSize(long bytes) {
    if (bytes < 1024) return bytes + " B";
    if (bytes < 1024 * 1024) return (bytes / 1024) + " KB";
    return String.format(Locale.ROOT, "%.1f MB", bytes / (1024.0 * 1024.0));
  }

  /**
   * Opens the operating system's native multi-file picker for {@code .jar} files without using AWT/Swing
   * (safe when the game JVM runs with {@code -Djava.awt.headless=true} on macOS). Blocking: call off the render thread.
   */
  public static List<File> pickJarFilesNative() throws IOException, InterruptedException {
    String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
    if (os.contains("mac")) return pickMac();
    if (os.contains("win")) return pickWindows();
    return pickLinux();
  }

  private static List<File> pickMac() throws IOException, InterruptedException {
    ProcessBuilder pb = new ProcessBuilder(
        "osascript",
        "-e", "try",
        "-e", "set chosen to choose file of type {\"jar\"} with prompt \"Select Minecraft 1.8.9 Fabric / Ornithe Mod (.jar)\" with multiple selections allowed",
        "-e", "set out to \"\"",
        "-e", "repeat with f in chosen",
        "-e", "set out to out & POSIX path of f & linefeed",
        "-e", "end repeat",
        "-e", "return out",
        "-e", "on error number -128",
        "-e", "return \"\"",
        "-e", "end try");
    pb.redirectErrorStream(true);
    return runPicker(pb, "osascript");
  }

  private static List<File> pickWindows() throws IOException, InterruptedException {
    String encoded = Base64.getEncoder().encodeToString(WINDOWS_PICKER.getBytes(StandardCharsets.UTF_16LE));
    ProcessBuilder pb = new ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive", "-STA",
        "-WindowStyle", "Hidden", "-ExecutionPolicy", "Bypass", "-EncodedCommand", encoded);
    pb.redirectErrorStream(true);
    return runPicker(pb, "PowerShell");
  }

  private static List<File> pickLinux() throws IOException, InterruptedException {
    ProcessBuilder pb = new ProcessBuilder(
        "zenity", "--file-selection", "--multiple", "--separator=\n",
        "--title=Select 1.8.9 Fabric / Ornithe Mod (.jar)",
        "--file-filter=Mod JAR files (*.jar) | *.jar");
    pb.redirectErrorStream(true);
    return runPicker(pb, "zenity");
  }

  private static List<File> runPicker(ProcessBuilder pb, String tool) throws IOException, InterruptedException {
    Process process = pb.start();
    process.getOutputStream().close();
    String output = readAll(process.getInputStream());
    if (!process.waitFor(5, TimeUnit.MINUTES)) {
      process.destroy();
      throw new IOException(tool + " file picker timed out.");
    }
    int code = process.exitValue();
    // zenity returns 1 on cancel; macOS script returns 0 with empty string on cancel
    if (code != 0) {
      if ("zenity".equals(tool) && code == 1) return Collections.emptyList();
      throw new IOException(output.trim().isEmpty() ? tool + " failed (exit " + code + ")" : output.trim());
    }
    List<File> files = new ArrayList<File>();
    for (String line : output.split("\\r?\\n")) {
      String trimmed = line.trim();
      if (!trimmed.isEmpty()) files.add(new File(trimmed));
    }
    return files;
  }

  private static String readAll(InputStream in) throws IOException {
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    byte[] buf = new byte[1024];
    for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
    return new String(out.toByteArray(), StandardCharsets.UTF_8);
  }
}
