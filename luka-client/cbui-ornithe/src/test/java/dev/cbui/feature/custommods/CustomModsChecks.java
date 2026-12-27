package dev.cbui.feature.custommods;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

public final class CustomModsChecks {
  private CustomModsChecks() {}

  public static void run() throws Exception {
    File root = Files.createTempDirectory("cbui-custom-mods").toFile();
    File modsDir = new File(root, "game/mods");
    File managedFile = new File(root, "managed-mods.txt");
    File staging = new File(root, "staging");
    modsDir.mkdirs();
    staging.mkdirs();

    // Seed built-in/managed mods
    writeJar(new File(modsDir, "cbui-ornithe-0.1.0.jar"), "fabric.mod.json", "{\"id\":\"cbui\",\"name\":\"CBUI\",\"version\":\"0.1.0\"}");
    writeJar(new File(modsDir, "some-dep-1.0.jar"), "fabric.mod.json", "{\"id\":\"somedep\",\"name\":\"SomeDep\",\"version\":\"1.0\"}");
    Files.write(managedFile.toPath(), "cbui-ornithe-0.1.0.jar\nsome-dep-1.0.jar\n".getBytes(StandardCharsets.UTF_8));

    truth(CustomModsManager.listUserMods(modsDir, managedFile).isEmpty(), "managed mods excluded from user list");
    truth(CustomModsManager.countBuiltInMods(modsDir, managedFile) == 2, "built-in mod count matches");

    // 1. Add valid Fabric/Ornithe mod
    File validSrc = new File(staging, "cool-mod-1.2.jar");
    writeJar(validSrc, "fabric.mod.json", "{\"id\":\"coolmod\",\"name\":\"Cool Mod\",\"version\":\"1.2.0\",\"description\":\"Nice\"}");
    CustomModsManager.AddResult added = CustomModsManager.addModFile(validSrc, modsDir, managedFile);
    truth(added.ok && added.fabricMod, "valid fabric mod adds cleanly");
    truth("Cool Mod".equals(added.entry.displayName) && "1.2.0".equals(added.entry.version), "fabric.mod.json parsed");

    // 2. Add Forge mod (accepted with non-fabric flag)
    File forgeSrc = new File(staging, "forge-mod.jar");
    writeJar(forgeSrc, "mcmod.info", "[{\"modid\":\"forgemod\"}]");
    CustomModsManager.AddResult forgeRes = CustomModsManager.addModFile(forgeSrc, modsDir, managedFile);
    truth(forgeRes.ok && !forgeRes.fabricMod && forgeRes.entry.forgeMod, "forge mod flagged properly");

    // 3. Reject corrupt jar and non-jar
    File badJar = new File(staging, "corrupt.jar");
    Files.write(badJar.toPath(), "not a zip".getBytes(StandardCharsets.UTF_8));
    truth(!CustomModsManager.addModFile(badJar, modsDir, managedFile).ok, "corrupt jar rejected");
    truth(!new File(modsDir, "corrupt.jar").exists() && !new File(modsDir, "corrupt.jar.tmp").exists(), "no leftovers from corrupt jar");

    File txt = new File(staging, "readme.txt");
    Files.write(txt.toPath(), "hello".getBytes(StandardCharsets.UTF_8));
    truth(!CustomModsManager.addModFile(txt, modsDir, managedFile).ok, "non-jar rejected");

    // 4. Reject overwriting protected built-in Luka mod
    File collision = new File(staging, "cbui-ornithe-0.1.0.jar");
    writeJar(collision, "fabric.mod.json", "{\"id\":\"evil\"}");
    truth(!CustomModsManager.addModFile(collision, modsDir, managedFile).ok, "protected Luka mod cannot be overwritten");

    // 5. Toggle disable & enable
    List<CustomModsManager.ModEntry> listed = CustomModsManager.listUserMods(modsDir, managedFile);
    truth(listed.size() == 2, "two user mods listed");
    CustomModsManager.ModEntry cool = listed.get(0);
    truth("Cool Mod".equals(cool.displayName) && cool.enabled, "alphabetical sort puts Cool Mod first");

    File disabledFile = CustomModsManager.setEnabled(cool, false, managedFile);
    truth(disabledFile.getName().equals("cool-mod-1.2.jar.disabled") && disabledFile.isFile(), "disable renames to .jar.disabled");
    listed = CustomModsManager.listUserMods(modsDir, managedFile);
    truth(listed.size() == 2 && !listed.get(0).enabled, "disabled mod stays listed as disabled");

    // Re-adding replaces and removes .disabled twin
    CustomModsManager.AddResult readded = CustomModsManager.addModFile(validSrc, modsDir, managedFile);
    truth(readded.ok && !disabledFile.exists() && new File(modsDir, "cool-mod-1.2.jar").isFile(), "re-adding clears disabled twin");

    // 6. Remove user mod
    listed = CustomModsManager.listUserMods(modsDir, managedFile);
    CustomModsManager.remove(listed.get(0), managedFile);
    listed = CustomModsManager.listUserMods(modsDir, managedFile);
    truth(listed.size() == 1 && "forge-mod".equals(listed.get(0).displayName), "removed mod disappears cleanly");
  }

  private static void writeJar(File target, String entryName, String content) throws IOException {
    try (ZipOutputStream zos = new ZipOutputStream(new FileOutputStream(target))) {
      zos.putNextEntry(new ZipEntry(entryName));
      zos.write(content.getBytes(StandardCharsets.UTF_8));
      zos.closeEntry();
    }
  }

  private static void truth(boolean condition, String msg) {
    if (!condition) throw new AssertionError("CustomModsChecks failed: " + msg);
  }
}
