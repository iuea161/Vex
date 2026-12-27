package dev.cbui.feature.custommods;

import dev.cbui.Cbui;
import dev.cbui.feature.FeatureModule;
import dev.cbui.feature.shotchat.ShotDesktop;
import java.io.File;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BiConsumer;
import net.minecraft.client.Minecraft;

/**
 * Custom Mods manager card: lets players add 1.8.9 Fabric/Ornithe {@code .jar} mods, toggle them on/off,
 * remove them, or open the game's {@code mods} folder directly from Luka Client.
 */
public final class CustomModsModule extends FeatureModule {
  private static final AtomicBoolean PICKING = new AtomicBoolean(false);
  private static volatile String lastStatus = "";
  private static volatile boolean lastStatusWarn;

  public CustomModsModule() {
    super("Custom Mods", true);
  }

  @Override public String category() { return "MODS"; }

  @Override public String searchWords() {
    return "custom mods add mod jar loader install folder manager fabric ornithe plugin external";
  }

  public static File modsDir() {
    Minecraft mc = Minecraft.getMinecraft();
    return new File(mc.mcDataDir, "mods");
  }

  public static File managedListFile() {
    Minecraft mc = Minecraft.getMinecraft();
    File parent = mc.mcDataDir.getParentFile();
    if (parent != null) {
      File direct = new File(parent, "managed-mods.txt");
      if (direct.isFile()) return direct;
    }
    String home = System.getProperty("luka.home");
    if (home != null && !home.isEmpty()) {
      File fromProp = new File(home, "managed-mods.txt");
      if (fromProp.isFile()) return fromProp;
    }
    return parent == null ? new File("managed-mods.txt") : new File(parent, "managed-mods.txt");
  }

  public static boolean isPicking() {
    return PICKING.get();
  }

  public static String lastStatus() {
    return lastStatus;
  }

  public static boolean lastStatusWarn() {
    return lastStatusWarn;
  }

  public static void setStatus(String message, boolean warn) {
    lastStatus = message == null ? "" : message;
    lastStatusWarn = warn;
  }

  /** Opens the game's {@code mods} folder in Finder / Explorer / file manager on a background thread. */
  public static void openModsFolder() {
    File dir = modsDir();
    if (!dir.isDirectory()) dir.mkdirs();
    Thread t = new Thread(() -> {
      try {
        ShotDesktop.open(dir);
        setStatus("Opened mods folder: " + dir.getAbsolutePath(), false);
      } catch (Throwable error) {
        Cbui.reportOnce("open mods folder", error);
        setStatus("Could not open mods folder: " + error.getMessage(), true);
      }
    }, "luka-open-mods-folder");
    t.setDaemon(true);
    t.start();
  }

  /**
   * Launches the native OS file picker off the render thread and copies every selected {@code .jar} into {@code mods/}.
   * {@code onDone} is invoked on the worker thread with {@code (statusMessage, isWarning)} when finished.
   */
  public static void pickAndAddMods(BiConsumer<String, Boolean> onDone) {
    if (!PICKING.compareAndSet(false, true)) return;
    setStatus("Waiting for file selection...", false);
    File dir = modsDir();
    File managed = managedListFile();
    Thread t = new Thread(() -> {
      String msg = "";
      boolean warn = false;
      try {
        List<File> picked = CustomModsManager.pickJarFilesNative();
        if (picked.isEmpty()) {
          msg = "";
        } else {
          int added = 0;
          int nonFabric = 0;
          String firstError = null;
          String singleMsg = null;
          for (File src : picked) {
            CustomModsManager.AddResult res = CustomModsManager.addModFile(src, dir, managed);
            if (res.ok) {
              added++;
              if (!res.fabricMod) nonFabric++;
              singleMsg = res.message;
            } else if (firstError == null) {
              firstError = res.message;
            }
          }
          if (picked.size() == 1) {
            if (added == 1) {
              msg = singleMsg;
              warn = nonFabric > 0;
            } else {
              msg = firstError != null ? firstError : "Could not add mod.";
              warn = true;
            }
          } else {
            if (added > 0 && firstError == null) {
              msg = "Added " + added + " mod" + (added == 1 ? "" : "s")
                  + (nonFabric > 0 ? " (" + nonFabric + " without fabric.mod.json)" : " — restart Luka to load them.");
              warn = nonFabric > 0;
            } else if (added > 0) {
              msg = "Added " + added + " mod(s), some skipped: " + firstError;
              warn = true;
            } else {
              msg = firstError != null ? firstError : "No mods were added.";
              warn = true;
            }
          }
        }
      } catch (Throwable error) {
        Cbui.reportOnce("custom mod picker", error);
        msg = "File picker failed: " + error.getMessage();
        warn = true;
      } finally {
        PICKING.set(false);
        setStatus(msg, warn);
        if (onDone != null) onDone.accept(msg, warn);
      }
    }, "luka-pick-custom-mods");
    t.setDaemon(true);
    t.start();
  }
}
