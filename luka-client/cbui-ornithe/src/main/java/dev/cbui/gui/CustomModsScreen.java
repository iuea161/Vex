package dev.cbui.gui;

import dev.cbui.Cbui;
import dev.cbui.feature.custommods.CustomModsManager;
import dev.cbui.feature.custommods.CustomModsModule;
import dev.cbui.font.Fonts;
import dev.cbui.render.Draw;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

/**
 * Luka's Custom Mods manager screen: lets players add 1.8.9 Fabric/Ornithe {@code .jar} mods,
 * enable/disable them, remove them, or open the mods folder directly from inside the client.
 */
public final class CustomModsScreen extends GuiScreen {
  private static final int ACCENT = 0xFFF4A8C7;
  private static final int MUTED = 0xFFA99DAA;
  private static final int WARN = 0xFFFFB27A;
  private static final int DANGER = 0xFFFF6B86;
  private static final int ROW_H = 38;
  private static final int ROW_GAP = 5;
  private static final long ARM_MS = 3000L;

  private final GuiScreen parent;
  private GuiTextField search;
  private List<CustomModsManager.ModEntry> allMods = new ArrayList<CustomModsManager.ModEntry>();
  private List<CustomModsManager.ModEntry> visibleMods = new ArrayList<CustomModsManager.ModEntry>();
  private int builtInCount;
  private float scroll, scrollTarget;
  private long lastRefresh;
  private volatile boolean needsRefresh = true;
  private String armedRemove;
  private long armedAt;

  private int px, py, pw, ph;
  private int backX, backY, backW, backH;
  private int addX, addY, addW, addH;
  private int folderX, folderY, folderW, folderH;
  private int listTop, listBottom;

  public CustomModsScreen(GuiScreen parent) {
    this.parent = parent;
  }

  @Override
  public void initGui() {
    Keyboard.enableRepeatEvents(true);
    computeLayout();
    String prev = search == null ? "" : search.getText();
    search = new GuiTextField(0, fontRendererObj, px + 16, py + 38, pw - 32, 14);
    search.setMaxStringLength(60);
    search.setEnableBackgroundDrawing(false);
    search.setTextColor(0xFFFFFFFF);
    search.setText(prev);
    refreshNow();
  }

  @Override
  public void onGuiClosed() {
    Keyboard.enableRepeatEvents(false);
  }

  private void refreshNow() {
    File dir = CustomModsModule.modsDir();
    File managed = CustomModsModule.managedListFile();
    allMods = CustomModsManager.listUserMods(dir, managed);
    builtInCount = CustomModsManager.countBuiltInMods(dir, managed);
    lastRefresh = System.currentTimeMillis();
    needsRefresh = false;
    refilter();
  }

  private void refilter() {
    String q = search == null ? "" : search.getText().trim().toLowerCase(Locale.ROOT);
    visibleMods = new ArrayList<CustomModsManager.ModEntry>();
    for (CustomModsManager.ModEntry e : allMods) {
      if (q.isEmpty()
          || e.displayName.toLowerCase(Locale.ROOT).contains(q)
          || e.fileName.toLowerCase(Locale.ROOT).contains(q)
          || e.modId.toLowerCase(Locale.ROOT).contains(q)) {
        visibleMods.add(e);
      }
    }
  }

  private void computeLayout() {
    pw = Math.min(Math.max(320, width - 32), 540);
    ph = Math.min(Math.max(200, height - 28), 380);
    px = (width - pw) / 2;
    py = (height - ph) / 2;

    backX = px + 10;
    backY = py + 10;
    backW = 22;
    backH = 18;

    folderW = Math.max(76, Fonts.bold().getStringWidth("OPEN FOLDER") + 16);
    folderH = 18;
    folderX = px + pw - 10 - folderW;
    folderY = py + 10;

    String addLabel = CustomModsModule.isPicking() ? "PICKING..." : "+ ADD MOD (.JAR)";
    addW = Math.max(98, Fonts.bold().getStringWidth(addLabel) + 16);
    addH = 18;
    addX = folderX - 6 - addW;
    addY = py + 10;

    int y = py + 34;
    // Search bar row
    if (search != null) {
      search.xPosition = px + 16;
      search.yPosition = y + 4;
    }
    y += 22;

    // Optional restart banner
    if (CustomModsManager.changedInSession()) y += 22;
    // Optional status line
    if (!CustomModsModule.lastStatus().isEmpty()) y += 16;

    listTop = y + 4;
    listBottom = py + ph - 20;
  }

  @Override
  public void drawScreen(int mouseX, int mouseY, float partialTicks) {
    try {
      long now = System.currentTimeMillis();
      if (needsRefresh || now - lastRefresh > 1500L) refreshNow();
      if (armedRemove != null && now - armedAt > ARM_MS) armedRemove = null;

      computeLayout();
      drawGradientRect(0, 0, width, height, 0xB80E0A14, 0xE6140F1B);
      UiWidgets.glass(px, py, px + pw, py + ph, 8, 0xEC100C16, 0x52F4A8C7);

      // Header bar
      UiWidgets.cbButton("<", backX, backY, backW, backH, Draw.inside(mouseX, mouseY, backX, backY, backW, backH), false);
      Fonts.bold().drawString("CUSTOM MODS", backX + backW + 8, py + 14, 0xFFFFFFFF);

      String addLabel = CustomModsModule.isPicking() ? "PICKING..." : "+ ADD MOD (.JAR)";
      UiWidgets.cbButton(addLabel, addX, addY, addW, addH,
          !CustomModsModule.isPicking() && Draw.inside(mouseX, mouseY, addX, addY, addW, addH),
          !CustomModsModule.isPicking());
      UiWidgets.cbButton("OPEN FOLDER", folderX, folderY, folderW, folderH,
          Draw.inside(mouseX, mouseY, folderX, folderY, folderW, folderH), false);

      // Search box
      int searchY = py + 34;
      Draw.rounded(px + 10, searchY, px + pw - 10, searchY + 17, 5, 0xB8181222);
      Draw.roundedOutline(px + 10, searchY, px + pw - 10, searchY + 17, 5, 1f,
          search.isFocused() ? 0x8CF4A8C7 : 0x26FFFFFF);
      search.drawTextBox();
      if (search.getText().isEmpty() && !search.isFocused()) {
        Fonts.regular().drawString("Search installed custom mods...", px + 16, searchY + 4, 0xFF7B7088);
      }

      int infoY = searchY + 22;
      if (CustomModsManager.changedInSession()) {
        Draw.rounded(px + 10, infoY, px + pw - 10, infoY + 17, 5, 0x38F4A8C7);
        Draw.roundedOutline(px + 10, infoY, px + pw - 10, infoY + 17, 5, 1f, 0x70F4A8C7);
        Fonts.bold().drawCentered("Restart Luka Client to apply added, toggled or removed mods.",
            px + pw / 2f, infoY + 4, 0xFFFAD4E5);
        infoY += 22;
      }

      String status = CustomModsModule.lastStatus();
      if (!status.isEmpty()) {
        int col = CustomModsModule.lastStatusWarn() ? WARN : 0xFFCDEAC0;
        Fonts.regular().drawString(trimToWidth(status, pw - 24), px + 12, infoY + 2, col);
      }

      // Scrollable mod list
      int viewport = Math.max(20, listBottom - listTop);
      int content = visibleMods.size() * (ROW_H + ROW_GAP);
      scrollTarget = Math.max(0f, Math.min(Math.max(0f, content - viewport), scrollTarget));
      scroll += (scrollTarget - scroll) * 0.38f;

      UiWidgets.beginClip(px + 6, listTop, pw - 12, viewport);
      if (visibleMods.isEmpty()) {
        float cy = listTop + Math.max(12, (viewport - 54) / 2f);
        Draw.rounded(px + 18, cy, px + pw - 18, cy + 54, 6, 0x78171220);
        Draw.roundedOutline(px + 18, cy, px + pw - 18, cy + 54, 6, 1f, 0x24FFFFFF);
        String headline = allMods.isEmpty()
            ? "No custom mods installed yet"
            : "No custom mods match \"" + search.getText().trim() + "\"";
        Fonts.bold().drawCentered(headline, px + pw / 2f, cy + 12, 0xFFFFFFFF);
        String sub = allMods.isEmpty()
            ? "Click \"+ ADD MOD (.JAR)\" or drop 1.8.9 Fabric / Ornithe .jar files into the mods folder."
            : "Clear the search box to see all installed custom mods.";
        Fonts.regular().drawCentered(trimToWidth(sub, pw - 52), px + pw / 2f, cy + 30, MUTED);
      } else {
        int rowX = px + 10;
        int rowW = pw - 20 - (content > viewport ? 6 : 0);
        for (int i = 0; i < visibleMods.size(); i++) {
          float ry = listTop + i * (ROW_H + ROW_GAP) - scroll;
          if (ry + ROW_H < listTop || ry > listBottom) continue;
          drawModRow(visibleMods.get(i), rowX, ry, rowW, mouseX, mouseY);
        }
      }
      UiWidgets.endClip();

      // Scrollbar
      if (content > viewport) {
        float frac = scroll / Math.max(1f, content - viewport);
        int barH = Math.max(20, (int) ((float) viewport * viewport / content));
        int barY = listTop + (int) ((viewport - barH) * frac);
        Draw.rounded(px + pw - 11, barY, px + pw - 8, barY + barH, 1.5f, 0x7CF4A8C7);
      }

      // Footer summary
      int enabledCount = 0;
      for (CustomModsManager.ModEntry e : allMods) if (e.enabled) enabledCount++;
      String footer = allMods.size() + " custom mod" + (allMods.size() == 1 ? "" : "s")
          + " (" + enabledCount + " enabled)  •  " + builtInCount + " built-in Luka mods protected  •  1.8.9 Fabric / Ornithe";
      Fonts.regular(8f).drawString(trimToWidth(footer, pw - 24), px + 12, py + ph - 13, 0xFF8B8098);
    } catch (Throwable error) {
      Cbui.reportOnce("custom mods screen", error);
      mc.displayGuiScreen(parent);
    }
  }

  private void drawModRow(CustomModsManager.ModEntry entry, int x, float y, int w, int mx, int my) {
    boolean inList = my >= listTop && my <= listBottom;
    boolean rowHover = inList && Draw.inside(mx, my, x, y, w, ROW_H);
    Draw.rounded(x, y, x + w, y + ROW_H, 6, rowHover ? 0xCC1E1729 : 0xA816111F);
    Draw.roundedOutline(x, y, x + w, y + ROW_H, 6, 1f, entry.enabled ? 0x38F4A8C7 : 0x20FFFFFF);

    int remW = 52;
    int togW = 58;
    int remX = x + w - 8 - remW;
    int togX = remX - 6 - togW;
    int btnY = (int) (y + (ROW_H - 18) / 2f);

    int textMaxW = Math.max(60, togX - (x + 12) - 8);
    String title = entry.displayName;
    if (!entry.version.isEmpty()) title += "  v" + entry.version;
    Fonts.bold().drawString(trimToWidth(title, textMaxW), x + 10, y + 7,
        entry.enabled ? 0xFFFFFFFF : 0xFF9E94A8);

    String meta = entry.fileName + "  •  " + CustomModsManager.formatSize(entry.sizeBytes);
    if (!entry.fabricMod) {
      meta += entry.forgeMod ? "  •  Forge JAR (needs Fabric/Ornithe)" : "  •  No fabric.mod.json";
    }
    Fonts.regular(8f).drawString(trimToWidth(meta, textMaxW), x + 10, y + 22,
        entry.fabricMod ? MUTED : WARN);

    boolean togHover = inList && Draw.inside(mx, my, togX, btnY, togW, 18);
    UiWidgets.stateButton(entry.enabled ? "ENABLED" : "DISABLED", togX, btnY, togW, 18, entry.enabled, togHover);

    boolean sure = entry.fileName.equals(armedRemove);
    boolean remHover = inList && Draw.inside(mx, my, remX, btnY, remW, 18);
    if (sure) {
      Draw.rounded(remX, btnY, remX + remW, btnY + 18, 4, remHover ? 0xD0FF5577 : 0x99E04868);
      Draw.roundedOutline(remX, btnY, remX + remW, btnY + 18, 4, 1f, 0xFFFFB0C0);
      Fonts.bold().drawCentered("SURE?", remX + remW / 2f, btnY + 4.5f, 0xFFFFFFFF);
    } else {
      Draw.rounded(remX, btnY, remX + remW, btnY + 18, 4, remHover ? 0x44FF6B86 : 0x16FFFFFF);
      Draw.roundedOutline(remX, btnY, remX + remW, btnY + 18, 4, 1f, remHover ? DANGER : 0x2CFFFFFF);
      Fonts.regular(8f).drawCentered("REMOVE", remX + remW / 2f, btnY + 5f, remHover ? 0xFFFFFFFF : 0xFFD9C7D0);
    }
  }

  @Override
  protected void mouseClicked(int mouseX, int mouseY, int mouseButton) {
    if (mouseButton != 0) return;
    computeLayout();
    boolean touchedArm = false;
    try {
      if (Draw.inside(mouseX, mouseY, backX, backY, backW, backH)) {
        mc.displayGuiScreen(parent);
        return;
      }
      if (!CustomModsModule.isPicking() && Draw.inside(mouseX, mouseY, addX, addY, addW, addH)) {
        CustomModsModule.pickAndAddMods((msg, warn) -> needsRefresh = true);
        return;
      }
      if (Draw.inside(mouseX, mouseY, folderX, folderY, folderW, folderH)) {
        CustomModsModule.openModsFolder();
        return;
      }

      int searchY = py + 34;
      if (Draw.inside(mouseX, mouseY, px + 10, searchY, pw - 20, 17)) {
        search.setFocused(true);
        search.mouseClicked(mouseX, mouseY, mouseButton);
        return;
      } else {
        search.setFocused(false);
      }

      if (mouseY >= listTop && mouseY <= listBottom) {
        int viewport = Math.max(20, listBottom - listTop);
        int content = visibleMods.size() * (ROW_H + ROW_GAP);
        int rowX = px + 10;
        int rowW = pw - 20 - (content > viewport ? 6 : 0);
        int remW = 52;
        int togW = 58;
        int remX = rowX + rowW - 8 - remW;
        int togX = remX - 6 - togW;

        for (int i = 0; i < visibleMods.size(); i++) {
          float ry = listTop + i * (ROW_H + ROW_GAP) - scroll;
          if (ry + ROW_H < listTop || ry > listBottom) continue;
          int btnY = (int) (ry + (ROW_H - 18) / 2f);
          CustomModsManager.ModEntry entry = visibleMods.get(i);
          if (Draw.inside(mouseX, mouseY, togX, btnY, togW, 18)) {
            try {
              CustomModsManager.setEnabled(entry, !entry.enabled, CustomModsModule.managedListFile());
              CustomModsModule.setStatus((entry.enabled ? "Disabled " : "Enabled ")
                  + entry.displayName + " — restart Luka to apply.", false);
              refreshNow();
            } catch (Throwable error) {
              CustomModsModule.setStatus("Could not toggle mod: " + error.getMessage(), true);
            }
            return;
          }
          if (Draw.inside(mouseX, mouseY, remX, btnY, remW, 18)) {
            if (entry.fileName.equals(armedRemove)) {
              armedRemove = null;
              try {
                CustomModsManager.remove(entry, CustomModsModule.managedListFile());
                CustomModsModule.setStatus("Removed " + entry.displayName + " — restart Luka to apply.", false);
                refreshNow();
              } catch (Throwable error) {
                CustomModsModule.setStatus("Could not remove mod: " + error.getMessage(), true);
              }
            } else {
              armedRemove = entry.fileName;
              armedAt = System.currentTimeMillis();
              touchedArm = true;
            }
            return;
          }
        }
      }
    } finally {
      if (!touchedArm) armedRemove = null;
    }
  }

  @Override
  public void handleMouseInput() {
    super.handleMouseInput();
    int wheel = Mouse.getEventDWheel();
    if (wheel != 0) scrollTarget -= wheel / 6f;
  }

  @Override
  protected void keyTyped(char typedChar, int keyCode) {
    if (keyCode == Keyboard.KEY_ESCAPE) {
      if (search != null && search.isFocused() && !search.getText().isEmpty()) {
        search.setText("");
        refilter();
        return;
      }
      mc.displayGuiScreen(parent);
      return;
    }
    if (search != null && search.isFocused()) {
      search.textboxKeyTyped(typedChar, keyCode);
      refilter();
    }
  }

  @Override
  public void updateScreen() {
    if (search != null) search.updateCursorCounter();
  }

  private static String trimToWidth(String text, float maxWidth) {
    if (text == null || text.isEmpty()) return "";
    if (Fonts.regular().getStringWidth(text) <= maxWidth) return text;
    String s = text;
    while (s.length() > 3 && Fonts.regular().getStringWidth(s + "...") > maxWidth) {
      s = s.substring(0, s.length() - 1);
    }
    return s + "...";
  }
}
