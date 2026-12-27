package com.karl.playertagger.gui;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.network.NetworkPlayerInfo;
import org.lwjgl.input.Keyboard;

public class GuiAddPlayerStep1 extends GuiScreen {
    private final GuiScreen parentScreen;
    private GuiTextField nameField;
    private GuiButton btnNext;
    private GuiButton btnCancel;
    private String prefilledName = "";
    private final List<String> onlinePlayers = new ArrayList<String>();

    public GuiAddPlayerStep1(GuiScreen parentScreen) {
        this.parentScreen = parentScreen;
    }

    public GuiAddPlayerStep1(GuiScreen parentScreen, String prefill) {
        this.parentScreen = parentScreen;
        this.prefilledName = prefill == null ? "" : prefill;
    }

    @Override
    public void initGui() {
        Keyboard.enableRepeatEvents(true);
        this.buttonList.clear();
        this.onlinePlayers.clear();
        int centerX = this.width / 2;
        int centerY = this.height / 2;
        this.nameField = new GuiTextField(0, this.fontRendererObj, centerX - 120, centerY - 25, 240, 20);
        this.nameField.setMaxStringLength(24);
        this.nameField.setFocused(true);
        if (!this.prefilledName.isEmpty()) {
            this.nameField.setText(this.prefilledName);
        }
        this.btnCancel = new GuiButton(1, centerX - 120, centerY + 65, 115, 20, "\u00a7cAbbrechen");
        this.btnNext = new GuiButton(2, centerX + 5, centerY + 65, 115, 20, "Weiter zu Schritt 2 >");
        this.buttonList.add(this.btnCancel);
        this.buttonList.add(this.btnNext);
        try {
            if (this.mc.getNetHandler() != null && this.mc.getNetHandler().getPlayerInfoMap() != null) {
                for (NetworkPlayerInfo info : this.mc.getNetHandler().getPlayerInfoMap()) {
                    String pName;
                    if (info.getGameProfile() == null || info.getGameProfile().getName() == null) continue;
                    pName = info.getGameProfile().getName();
                    if (this.mc.thePlayer != null && pName.equalsIgnoreCase(this.mc.thePlayer.getName())) continue;
                    if (this.onlinePlayers.contains(pName)) continue;
                    this.onlinePlayers.add(pName);
                }
            }
        } catch (Exception ignored) {
        }
        int suggestionY = centerY + 5;
        int count = 0;
        for (String onlineName : this.onlinePlayers) {
            if (count >= 4) break;
            int btnX = centerX - 120 + count % 2 * 125;
            int btnY = suggestionY + count / 2 * 22;
            this.buttonList.add(new GuiButton(100 + count, btnX, btnY, 115, 18, "\u00a77" + onlineName));
            ++count;
        }
        this.updateNextButton();
    }

    private void updateNextButton() {
        String text = this.nameField.getText().trim();
        this.btnNext.enabled = !text.isEmpty();
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) {
        if (keyCode == 1) {
            this.mc.displayGuiScreen(this.parentScreen);
            return;
        }
        if (this.nameField.textboxKeyTyped(typedChar, keyCode)) {
            this.updateNextButton();
            if (keyCode == 28 && this.btnNext.enabled) {
                this.actionPerformed(this.btnNext);
            }
            return;
        }
        super.keyTyped(typedChar, keyCode);
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        super.mouseClicked(mouseX, mouseY, mouseButton);
        this.nameField.mouseClicked(mouseX, mouseY, mouseButton);
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        if (button.id == 1) {
            this.mc.displayGuiScreen(this.parentScreen);
        } else if (button.id == 2) {
            String name = this.nameField.getText().trim();
            if (!name.isEmpty()) {
                this.mc.displayGuiScreen(new GuiAddPlayerStep2(this.parentScreen, name));
            }
        } else if (button.id >= 100 && button.id < 100 + this.onlinePlayers.size()) {
            int index = button.id - 100;
            this.nameField.setText(this.onlinePlayers.get(index));
            this.updateNextButton();
        }
    }

    @Override
    public void updateScreen() {
        super.updateScreen();
        this.nameField.updateCursorCounter();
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
        this.drawCenteredString(this.fontRendererObj, "\u00a76\u00a7l[PlayerTagger] Spieler hinzuf\u00fcgen", centerX, centerY - 80, 0xFFFFFF);
        this.drawCenteredString(this.fontRendererObj, "\u00a7e\u00a7nSchritt 1 von 4\u00a7r\u00a77: Wie hei\u00dft der Spieler?", centerX, centerY - 62, 0xAAAAAA);
        this.drawString(this.fontRendererObj, "\u00a7fSpielername eingeben (Pflichtfeld):", centerX - 120, centerY - 38, 0xFFFFFF);
        this.nameField.drawTextBox();
        if (!this.onlinePlayers.isEmpty()) {
            this.drawString(this.fontRendererObj, "\u00a78Schnell-Auswahl (Spieler in deiner Runde):", centerX - 120, centerY - 2, 0x888888);
        }
        super.drawScreen(mouseX, mouseY, partialTicks);
    }
}
