package dev.cbui.feature.dropstack;

import dev.cbui.Cbui;
import dev.cbui.feature.FeatureModule;
import dev.cbui.feature.Features;
import dev.cbui.hud.Setting;
import dev.cbui.mixin.DropStackGuiCreativeAccessor;
import dev.cbui.mixin.DropStackGuiRepairAccessor;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import net.minecraft.client.gui.GuiRepair;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.gui.inventory.GuiContainerCreative;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import org.lwjgl.input.Keyboard;

/**
 * Drops an entire item stack with a single key or mouse button press instead of a single item.
 * Works both for the held hotbar slot in-world and for the hovered slot inside inventories, chests and containers.
 * The keybind ("Drop Stack") is synced with Minecraft Controls under "luka" (options.txt) and editable on this card.
 */
public final class DropStackModule extends FeatureModule implements Features.Synced {
  private static final String KEY_NAME = "Drop Stack";
  private static final int DEFAULT_KEY = Keyboard.KEY_V;

  private final Setting.Key keyRow = grouped("Key", add(new Setting.Key("Drop stack key", DEFAULT_KEY,
      "Click, then press a key or extra mouse button; pressing it drops the full stack at once. Backspace/Delete clears it")));

  public final Setting.Toggle inWorld = grouped("Where it works", add(new Setting.Toggle("Drop held stack in world", true,
      "Drops the entire stack currently held in your hotbar when no menu is open")));
  public final Setting.Toggle inInventories = grouped("Where it works", add(new Setting.Toggle("Work in inventories & chests", true,
      "Drops the entire stack from the slot under your cursor in inventories, chests and other containers")));

  private int code;
  private KeyBinding key;
  private boolean keyFailed;

  public DropStackModule() {
    super("Drop Stack", true);
    code = loadCode();
    keyRow.bind(new Setting.Key.Binding() {
      @Override public int get() { return key != null ? key.getKeyCode() : code; }

      @Override public void set(int value) {
        if (get() == value) return;
        code = value;
        if (key != null) {
          key.setKeyCode(value);
          KeyBinding.resetKeyBindingArrayAndHash();
          if (mc.gameSettings != null) mc.gameSettings.saveOptions();
        }
        saveCode();
      }
    });
  }

  @Override public String category() { return "UTILITY"; }

  @Override public String searchWords() { return "drop stack throw full item keybind key inventory chest hotbar ctrl q"; }

  public static DropStackModule instance() {
    return Features.get(DropStackModule.class);
  }

  public int boundCode() {
    return key != null ? key.getKeyCode() : code;
  }

  @Override
  public void sync() {
    if (key == null && !listKey()) return;
    boolean pressed = false;
    while (key.isPressed()) pressed = true;
    if (!pressed || mc.thePlayer == null || mc.theWorld == null || mc.currentScreen != null) return;
    if (mc.thePlayer.isSpectator()) return;
    int bound = key.getKeyCode();
    if (bound == 0) return;

    if (enabled() && inWorld.get()) {
      ItemStack held = mc.thePlayer.inventory.getCurrentItem();
      if (held != null) mc.thePlayer.dropOneItem(true);
    } else if (mc.gameSettings != null && bound == mc.gameSettings.keyBindDrop.getKeyCode()) {
      // Preserve vanilla single/ctrl drop if the user bound Drop Stack to the vanilla drop key and turned the module off
      mc.thePlayer.dropOneItem(GuiScreen.isCtrlKeyDown());
    }
  }

  /**
   * Called from {@link dev.cbui.mixin.DropStackGuiContainerMixin} when a key or mouse button is pressed inside a container.
   * Returns true when the mixin should drop the full stack in {@code slot} and consume the input event.
   */
  public static boolean shouldDropInContainer(GuiContainer screen, int inputCode, boolean triggeredByMouse, Slot slot) {
    DropStackModule mod = instance();
    if (mod == null || !mod.enabled() || !mod.inInventories.get()) return false;
    if (mod.mc.thePlayer == null || mod.mc.theWorld == null || mod.mc.thePlayer.isSpectator()) return false;
    if (slot == null || !slot.getHasStack()) return false;

    int bound = mod.boundCode();
    if (bound == 0) return false;
    if (triggeredByMouse) {
      if (bound >= 0 || inputCode != bound + 100) return false;
    } else {
      if (bound <= 0 || inputCode != bound) return false;
      if (isTypingInContainer(screen)) return false;
    }
    return true;
  }

  private static boolean isTypingInContainer(GuiScreen screen) {
    if (screen instanceof GuiRepair) {
      GuiTextField nameField = ((DropStackGuiRepairAccessor) screen).cbui$getNameField();
      return nameField != null && nameField.isFocused();
    }
    if (screen instanceof GuiContainerCreative) {
      GuiContainerCreative creative = (GuiContainerCreative) screen;
      GuiTextField searchField = ((DropStackGuiCreativeAccessor) creative).cbui$getSearchField();
      if (searchField != null && searchField.isFocused()) return true;
      return creative.getSelectedTabIndex() == CreativeTabs.tabAllSearch.getTabIndex();
    }
    return false;
  }

  private boolean listKey() {
    if (keyFailed || mc.gameSettings == null) return false;
    try {
      KeyBinding made = new KeyBinding(KEY_NAME, DEFAULT_KEY, "luka");
      made.setKeyCode(code);
      File options = new File(mc.mcDataDir, "options.txt");
      if (options.isFile()) {
        Integer saved = dev.cbui.config.CardRenames.savedKeyCode(
            Files.readAllLines(options.toPath(), StandardCharsets.UTF_8), made.getKeyDescription());
        if (saved != null) made.setKeyCode(saved);
      }
      KeyBinding[] old = mc.gameSettings.keyBindings;
      KeyBinding[] all = Arrays.copyOf(old, old.length + 1);
      all[old.length] = made;
      mc.gameSettings.keyBindings = all;
      KeyBinding.resetKeyBindingArrayAndHash();
      key = made;
      return true;
    } catch (Throwable error) {
      keyFailed = true;
      Cbui.reportOnce("drop stack key", error);
      return false;
    }
  }

  private File codeFile() {
    return new File(mc.mcDataDir, "config/cbui/drop-stack-key.txt");
  }

  private int loadCode() {
    try {
      File file = codeFile();
      if (file.isFile()) return Integer.parseInt(new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8).trim());
    } catch (Throwable ignored) { }
    return DEFAULT_KEY;
  }

  private void saveCode() {
    try {
      File file = codeFile();
      if (!file.getParentFile().isDirectory()) file.getParentFile().mkdirs();
      Files.write(file.toPath(), Integer.toString(code).getBytes(StandardCharsets.UTF_8));
    } catch (Throwable error) {
      Cbui.reportOnce("drop stack key", error);
    }
  }
}
