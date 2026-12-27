package com.karl.playertagger.gui;

import com.karl.playertagger.config.PlayerTaggerConfig;
import com.karl.playertagger.data.TagManager;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import org.lwjgl.input.Keyboard;

/**
 * Native settings screen exposing every PlayerTaggerConfig option (replacing OneConfigGui on Ornithe/Luka).
 */
public class GuiPlayerTaggerConfig extends GuiScreen {
    private static final String[] STYLE_NAMES = new String[]{
            "Multi-Zeilen (Titel + Name)",
            "Nur Icon vor Name",
            "Nur Farbe"
    };

    private final GuiScreen parentScreen;
    private int tab = 0; // 0 = Allgemein/Nametag/Tab/Alerts, 1 = Google Firebase
    private GuiTextField urlField;
    private GuiTextField authField;

    public GuiPlayerTaggerConfig(GuiScreen parentScreen) {
        this.parentScreen = parentScreen;
    }

    @Override
    public void initGui() {
        Keyboard.enableRepeatEvents(true);
        this.buttonList.clear();
        int centerX = this.width / 2;

        // Category tabs
        this.buttonList.add(new GuiButton(1, centerX - 180, 28, 176, 18,
                (tab == 0 ? "\u00a7e\u00a7l" : "\u00a77") + "Allgemein & Anzeige"));
        this.buttonList.add(new GuiButton(2, centerX + 4, 28, 176, 18,
                (tab == 1 ? "\u00a7e\u00a7l" : "\u00a77") + "Google Firebase"));

        if (tab == 0) {
            int y = 56;
            this.buttonList.add(new GuiButton(10, centerX - 180, y, 176, 20, toggle("Mod Aktivieren", PlayerTaggerConfig.enabled)));
            this.buttonList.add(new GuiButton(11, centerX + 4, y, 176, 20, toggle("Nametag Markierung", PlayerTaggerConfig.nametagTagging)));
            y += 24;
            this.buttonList.add(new GuiButton(12, centerX - 180, y, 176, 20, toggle("Multi-Zeilen Sub-Badge", PlayerTaggerConfig.showSubBadge)));
            this.buttonList.add(new GuiButton(13, centerX + 4, y, 176, 20, toggle("Nametag in Farbe", PlayerTaggerConfig.colorNametag)));
            y += 24;
            int styleIdx = Math.max(0, Math.min(STYLE_NAMES.length - 1, PlayerTaggerConfig.nametagStyle));
            this.buttonList.add(new GuiButton(14, centerX - 180, y, 360, 20, "Nametag Render-Stil: \u00a7e" + STYLE_NAMES[styleIdx]));
            y += 24;
            this.buttonList.add(new GuiButton(15, centerX - 180, y, 176, 20, toggle("Tab-Liste Markierung", PlayerTaggerConfig.tabListTagging)));
            this.buttonList.add(new GuiButton(16, centerX + 4, y, 176, 20, toggle("Lobby/Runden Alert", PlayerTaggerConfig.alertsEnabled)));
            y += 24;
            this.buttonList.add(new GuiButton(17, centerX - 180, y, 176, 20, toggle("Warn-Sound", PlayerTaggerConfig.alertSound)));
            this.buttonList.add(new GuiButton(18, centerX + 4, y, 176, 20, "\u00a7a+ Spieler hinzuf\u00fcgen"));
            this.urlField = null;
            this.authField = null;
        } else {
            int y = 56;
            this.buttonList.add(new GuiButton(20, centerX - 180, y, 176, 20, toggle("Firebase Sync", PlayerTaggerConfig.firebaseEnabled)));
            this.buttonList.add(new GuiButton(21, centerX + 4, y, 176, 20, toggle("Auto-Upload", PlayerTaggerConfig.firebaseAutoUpload)));
            y += 24;
            int mins = Math.max(1, Math.min(60, Math.round(PlayerTaggerConfig.syncIntervalMinutes)));
            this.buttonList.add(new GuiButton(22, centerX - 180, y, 40, 20, "-"));
            this.buttonList.add(new GuiButton(23, centerX - 136, y, 272, 20, "Firebase Auto-Sync: \u00a7e" + mins + " Min."));
            this.buttonList.add(new GuiButton(24, centerX + 140, y, 40, 20, "+"));
            y += 34;
            this.urlField = new GuiTextField(30, this.fontRendererObj, centerX - 180, y, 360, 18);
            this.urlField.setMaxStringLength(256);
            this.urlField.setText(PlayerTaggerConfig.firebaseUrl == null ? "" : PlayerTaggerConfig.firebaseUrl);
            y += 32;
            this.authField = new GuiTextField(31, this.fontRendererObj, centerX - 180, y, 360, 18);
            this.authField.setMaxStringLength(256);
            this.authField.setText(PlayerTaggerConfig.firebaseAuth == null ? "" : PlayerTaggerConfig.firebaseAuth);
            y += 26;
            this.buttonList.add(new GuiButton(25, centerX - 180, y, 118, 20, "\ud83d\udd25 Download Sync"));
            this.buttonList.add(new GuiButton(26, centerX - 58, y, 118, 20, "\u2b06 Alle hochladen"));
            this.buttonList.add(new GuiButton(27, centerX + 64, y, 116, 20, "Ordner \u00f6ffnen"));
        }

        int bottomY = this.height - 28;
        this.buttonList.add(new GuiButton(3, centerX - 180, bottomY, 176, 20, "Spieler-Liste \u00f6ffnen"));
        this.buttonList.add(new GuiButton(4, centerX + 4, bottomY, 176, 20, "Speichern & Schlie\u00dfen"));
    }

    private static String toggle(String label, boolean value) {
        return label + ": " + (value ? "\u00a7aAN" : "\u00a7cAUS");
    }

    private void syncFieldsToConfig() {
        if (this.urlField != null) {
            PlayerTaggerConfig.firebaseUrl = this.urlField.getText().trim();
        }
        if (this.authField != null) {
            PlayerTaggerConfig.firebaseAuth = this.authField.getText().trim();
        }
        PlayerTaggerConfig.saveCustomSettings();
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        syncFieldsToConfig();
        switch (button.id) {
            case 1:
                tab = 0;
                initGui();
                break;
            case 2:
                tab = 1;
                initGui();
                break;
            case 3:
                this.mc.displayGuiScreen(new GuiTagList(this.parentScreen));
                break;
            case 4:
                this.mc.displayGuiScreen(this.parentScreen);
                break;
            case 10:
                PlayerTaggerConfig.enabled = !PlayerTaggerConfig.enabled;
                PlayerTaggerConfig.saveCustomSettings();
                initGui();
                break;
            case 11:
                PlayerTaggerConfig.nametagTagging = !PlayerTaggerConfig.nametagTagging;
                PlayerTaggerConfig.saveCustomSettings();
                initGui();
                break;
            case 12:
                PlayerTaggerConfig.showSubBadge = !PlayerTaggerConfig.showSubBadge;
                PlayerTaggerConfig.saveCustomSettings();
                initGui();
                break;
            case 13:
                PlayerTaggerConfig.colorNametag = !PlayerTaggerConfig.colorNametag;
                PlayerTaggerConfig.saveCustomSettings();
                initGui();
                break;
            case 14:
                PlayerTaggerConfig.nametagStyle = (PlayerTaggerConfig.nametagStyle + 1) % STYLE_NAMES.length;
                PlayerTaggerConfig.saveCustomSettings();
                initGui();
                break;
            case 15:
                PlayerTaggerConfig.tabListTagging = !PlayerTaggerConfig.tabListTagging;
                PlayerTaggerConfig.saveCustomSettings();
                initGui();
                break;
            case 16:
                PlayerTaggerConfig.alertsEnabled = !PlayerTaggerConfig.alertsEnabled;
                PlayerTaggerConfig.saveCustomSettings();
                initGui();
                break;
            case 17:
                PlayerTaggerConfig.alertSound = !PlayerTaggerConfig.alertSound;
                PlayerTaggerConfig.saveCustomSettings();
                initGui();
                break;
            case 18:
                this.mc.displayGuiScreen(new GuiAddPlayerStep1(this));
                break;
            case 20:
                PlayerTaggerConfig.firebaseEnabled = !PlayerTaggerConfig.firebaseEnabled;
                PlayerTaggerConfig.saveCustomSettings();
                initGui();
                break;
            case 21:
                PlayerTaggerConfig.firebaseAutoUpload = !PlayerTaggerConfig.firebaseAutoUpload;
                PlayerTaggerConfig.saveCustomSettings();
                initGui();
                break;
            case 22:
                PlayerTaggerConfig.syncIntervalMinutes = Math.max(1.0f, Math.round(PlayerTaggerConfig.syncIntervalMinutes) - 1.0f);
                PlayerTaggerConfig.saveCustomSettings();
                initGui();
                break;
            case 23:
                PlayerTaggerConfig.syncIntervalMinutes = Math.round(PlayerTaggerConfig.syncIntervalMinutes) >= 60 ? 1.0f : Math.round(PlayerTaggerConfig.syncIntervalMinutes) + 5.0f;
                if (PlayerTaggerConfig.syncIntervalMinutes > 60.0f) PlayerTaggerConfig.syncIntervalMinutes = 60.0f;
                PlayerTaggerConfig.saveCustomSettings();
                initGui();
                break;
            case 24:
                PlayerTaggerConfig.syncIntervalMinutes = Math.min(60.0f, Math.round(PlayerTaggerConfig.syncIntervalMinutes) + 1.0f);
                PlayerTaggerConfig.saveCustomSettings();
                initGui();
                break;
            case 25:
                TagManager.getInstance().syncFromFirebase(true);
                break;
            case 26:
                TagManager.getInstance().uploadAllToFirebase(true);
                break;
            case 27:
                PlayerTaggerConfig.openConfigFolder();
                break;
            default:
                break;
        }
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) {
        if (keyCode == 1) {
            syncFieldsToConfig();
            this.mc.displayGuiScreen(this.parentScreen);
            return;
        }
        if (this.urlField != null && this.urlField.textboxKeyTyped(typedChar, keyCode)) {
            return;
        }
        if (this.authField != null && this.authField.textboxKeyTyped(typedChar, keyCode)) {
            return;
        }
        super.keyTyped(typedChar, keyCode);
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        super.mouseClicked(mouseX, mouseY, mouseButton);
        if (this.urlField != null) {
            this.urlField.mouseClicked(mouseX, mouseY, mouseButton);
        }
        if (this.authField != null) {
            this.authField.mouseClicked(mouseX, mouseY, mouseButton);
        }
    }

    @Override
    public void updateScreen() {
        super.updateScreen();
        if (this.urlField != null) this.urlField.updateCursorCounter();
        if (this.authField != null) this.authField.updateCursorCounter();
    }

    @Override
    public void onGuiClosed() {
        syncFieldsToConfig();
        Keyboard.enableRepeatEvents(false);
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        this.drawDefaultBackground();
        int centerX = this.width / 2;
        this.drawCenteredString(this.fontRendererObj, "\u00a76\u00a7l[PlayerTagger] Einstellungen", centerX, 11, 0xFFFFFF);
        if (tab == 1 && this.urlField != null && this.authField != null) {
            this.drawString(this.fontRendererObj, "\u00a7fFirebase Realtime Database URL:", centerX - 180, 104, 0xFFFFFF);
            this.urlField.drawTextBox();
            this.drawString(this.fontRendererObj, "\u00a7fFirebase Auth Token (Optional):", centerX - 180, 136, 0xFFFFFF);
            this.authField.drawTextBox();
        }
        super.drawScreen(mouseX, mouseY, partialTicks);
    }
}
