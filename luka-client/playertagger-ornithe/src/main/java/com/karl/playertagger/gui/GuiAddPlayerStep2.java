package com.karl.playertagger.gui;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import org.lwjgl.input.Keyboard;

public class GuiAddPlayerStep2 extends GuiScreen {
    private final GuiScreen parentScreen;
    private final String playerName;
    private GuiTextField modeField;
    private GuiButton btnBack;
    private GuiButton btnSkip;
    private GuiButton btnNext;
    private static final String[] MODES = new String[]{"BedWars", "SkyWars", "Duels", "UHC", "The Bridge", "BuildUHC", "Survival Games", "All-Rounder", "Ranked"};

    public GuiAddPlayerStep2(GuiScreen parentScreen, String playerName) {
        this.parentScreen = parentScreen;
        this.playerName = playerName;
    }

    @Override
    public void initGui() {
        Keyboard.enableRepeatEvents(true);
        this.buttonList.clear();
        int centerX = this.width / 2;
        int centerY = this.height / 2;
        this.modeField = new GuiTextField(0, this.fontRendererObj, centerX - 130, centerY - 35, 260, 20);
        this.modeField.setMaxStringLength(30);
        this.modeField.setFocused(true);
        int presetStartY = centerY - 5;
        for (int i = 0; i < MODES.length; ++i) {
            int row = i / 3;
            int col = i % 3;
            int bx = centerX - 130 + col * 88;
            int by = presetStartY + row * 22;
            this.buttonList.add(new GuiButton(100 + i, bx, by, 84, 18, "\u00a7b" + MODES[i]));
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
            this.mc.displayGuiScreen(new GuiAddPlayerStep1(this.parentScreen, this.playerName));
            return;
        }
        if (this.modeField.textboxKeyTyped(typedChar, keyCode)) {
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
        this.modeField.mouseClicked(mouseX, mouseY, mouseButton);
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        if (button.id == 1) {
            this.mc.displayGuiScreen(new GuiAddPlayerStep1(this.parentScreen, this.playerName));
        } else if (button.id == 2) {
            this.mc.displayGuiScreen(new GuiAddPlayerStep3(this.parentScreen, this.playerName, ""));
        } else if (button.id == 3) {
            this.proceedNext();
        } else if (button.id >= 100 && button.id < 100 + MODES.length) {
            int index = button.id - 100;
            this.modeField.setText(MODES[index]);
        }
    }

    private void proceedNext() {
        String mode = this.modeField.getText().trim();
        this.mc.displayGuiScreen(new GuiAddPlayerStep3(this.parentScreen, this.playerName, mode));
    }

    @Override
    public void updateScreen() {
        super.updateScreen();
        this.modeField.updateCursorCounter();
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
        this.drawCenteredString(this.fontRendererObj, "\u00a76\u00a7l[PlayerTagger] Spieler: \u00a7f" + this.playerName, centerX, centerY - 82, 0xFFFFFF);
        this.drawCenteredString(this.fontRendererObj, "\u00a7e\u00a7nSchritt 2 von 4\u00a7r\u00a77: In welchem Spielmodus ist er aktiv/gut?", centerX, centerY - 65, 0xAAAAAA);
        this.drawString(this.fontRendererObj, "\u00a7fSpielmodus (kann \u00fcbersprungen werden):", centerX - 130, centerY - 48, 0xFFFFFF);
        this.modeField.drawTextBox();
        this.drawString(this.fontRendererObj, "\u00a78Beliebte Modi zum Anklicken:", centerX - 130, centerY - 14, 0x888888);
        super.drawScreen(mouseX, mouseY, partialTicks);
    }
}
