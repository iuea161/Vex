package com.karl.playertagger.gui;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import org.lwjgl.input.Keyboard;

public class GuiAddPlayerStep3 extends GuiScreen {
    private final GuiScreen parentScreen;
    private final String playerName;
    private final String gameMode;
    private GuiTextField infoField;
    private GuiButton btnBack;
    private GuiButton btnSkip;
    private GuiButton btnNext;
    private static final String[] PRESETS = new String[]{"Cheater", "B-Hop / Killaura", "3.4 Reach", "Sweat", "Fireball Jumper", "Bow Spammer", "Rod God", "Block Clutch", "Fast Bridge"};

    public GuiAddPlayerStep3(GuiScreen parentScreen, String playerName, String gameMode) {
        this.parentScreen = parentScreen;
        this.playerName = playerName;
        this.gameMode = gameMode == null ? "" : gameMode.trim();
    }

    @Override
    public void initGui() {
        Keyboard.enableRepeatEvents(true);
        this.buttonList.clear();
        int centerX = this.width / 2;
        int centerY = this.height / 2;
        this.infoField = new GuiTextField(0, this.fontRendererObj, centerX - 130, centerY - 35, 260, 20);
        this.infoField.setMaxStringLength(40);
        this.infoField.setFocused(true);
        int presetStartY = centerY - 5;
        for (int i = 0; i < PRESETS.length; ++i) {
            int row = i / 3;
            int col = i % 3;
            int bx = centerX - 130 + col * 88;
            int by = presetStartY + row * 22;
            this.buttonList.add(new GuiButton(100 + i, bx, by, 84, 18, "\u00a7e" + PRESETS[i]));
        }
        this.btnBack = new GuiButton(1, centerX - 130, centerY + 70, 80, 20, "< Zur\u00fcck");
        this.btnSkip = new GuiButton(2, centerX - 45, centerY + 70, 85, 20, "\u00a77\u00dcberspringen \u00bb");
        this.btnNext = new GuiButton(3, centerX + 45, centerY + 70, 85, 20, "Weiter >");
        this.buttonList.add(this.btnBack);
        this.buttonList.add(this.btnSkip);
        this.buttonList.add(this.btnNext);
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) {
        if (keyCode == 1) {
            this.mc.displayGuiScreen(new GuiAddPlayerStep2(this.parentScreen, this.playerName));
            return;
        }
        if (this.infoField.textboxKeyTyped(typedChar, keyCode)) {
            if (keyCode == 28) {
                this.proceedNext();
            }
            return;
        }
        super.keyTyped(typedChar, keyCode);
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        super.mouseClicked(mouseX, mouseY, mouseButton);
        this.infoField.mouseClicked(mouseX, mouseY, mouseButton);
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        if (button.id == 1) {
            this.mc.displayGuiScreen(new GuiAddPlayerStep2(this.parentScreen, this.playerName));
        } else if (button.id == 2) {
            this.mc.displayGuiScreen(new GuiAddPlayerStep4(this.parentScreen, this.playerName, this.gameMode, ""));
        } else if (button.id == 3) {
            this.proceedNext();
        } else if (button.id >= 100 && button.id < 100 + PRESETS.length) {
            int index = button.id - 100;
            String current = this.infoField.getText().trim();
            String preset = PRESETS[index];
            if (current.isEmpty()) {
                this.infoField.setText(preset);
            } else if (!current.contains(preset)) {
                this.infoField.setText(current + " / " + preset);
            }
        }
    }

    private void proceedNext() {
        String info = this.infoField.getText().trim();
        this.mc.displayGuiScreen(new GuiAddPlayerStep4(this.parentScreen, this.playerName, this.gameMode, info));
    }

    @Override
    public void updateScreen() {
        super.updateScreen();
        this.infoField.updateCursorCounter();
    }

    @Override
    public void onGuiClosed() {
        Keyboard.enableRepeatEvents(false);
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        this.drawDefaultBackground();
        int centerX = this.width / 2;
        int centerY = this.height / 2;
        this.drawCenteredString(this.fontRendererObj, "\u00a76\u00a7l[PlayerTagger] Spieler: \u00a7f" + this.playerName + (this.gameMode.isEmpty() ? "" : " \u00a77(" + this.gameMode + ")"), centerX, centerY - 82, 0xFFFFFF);
        this.drawCenteredString(this.fontRendererObj, "\u00a7e\u00a7nSchritt 3 von 4\u00a7r\u00a77: Zusatz-Information / Cheats / Notiz (Optional)", centerX, centerY - 65, 0xAAAAAA);
        this.drawString(this.fontRendererObj, "\u00a7fBeschreibung (z.B. Cheater, Sweat, Fireball God - kann \u00fcbersprungen werden):", centerX - 130, centerY - 48, 0xFFFFFF);
        this.infoField.drawTextBox();
        this.drawString(this.fontRendererObj, "\u00a78Schnell-Vorlagen zum Anklicken:", centerX - 130, centerY - 14, 0x888888);
        super.drawScreen(mouseX, mouseY, partialTicks);
    }
}
