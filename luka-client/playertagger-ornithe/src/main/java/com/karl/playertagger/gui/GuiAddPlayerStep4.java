package com.karl.playertagger.gui;

import com.karl.playertagger.data.TagManager;
import com.karl.playertagger.data.TaggedPlayer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;

public class GuiAddPlayerStep4 extends GuiScreen {
    private final GuiScreen parentScreen;
    private final String playerName;
    private final String gameMode;
    private final String customInfo;
    private String selectedColor = "\u00a7c";
    private String selectedIcon = "\u2620";
    private String selectedCategory = "Cheater";
    private int threatLevel = 5;
    private static final String[][] COLORS = new String[][]{
            {"\u00a7c", "Rot", "Cheater / Blatant Hacker", "\u2620"},
            {"\u00a76", "Gold", "Sweat / High-Star Tryhard", "\u26a1"},
            {"\u00a7d", "Lila", "BedWars God / Ranked Pro", "\u2694"},
            {"\u00a7b", "Cyan", "Fireball Jumper / Rusher", "\u2604"},
            {"\u00a7e", "Gelb", "Bow Spammer / Tactical", "\ud83c\udfaf"},
            {"\u00a7a", "Gr\u00fcn", "Friend / Trusted Player", "\ud83d\udee1"},
            {"\u00a73", "Dunkelt\u00fcrkis", "Sniper / Targeter", "\ud83d\udc41"},
            {"\u00a77", "Grau", "Neutral / Notiz", ""}
    };
    private static final String[] ICONS = new String[]{"\u2620", "\u26a1", "\u2604", "\u2694", "\ud83d\udee1", "\ud83c\udfaf", "\ud83d\udc41", "None"};

    public GuiAddPlayerStep4(GuiScreen parentScreen, String playerName, String gameMode, String customInfo) {
        this.parentScreen = parentScreen;
        this.playerName = playerName;
        this.gameMode = gameMode == null ? "" : gameMode.trim();
        this.customInfo = customInfo == null ? "" : customInfo.trim();
        String combined = (gameMode + " " + customInfo).toLowerCase();
        if (combined.contains("sweat") || combined.contains("tryhard")) {
            this.selectedColor = "\u00a76";
            this.selectedIcon = "\u26a1";
            this.selectedCategory = "Sweat";
            this.threatLevel = 4;
        } else if (combined.contains("bedwar") || combined.contains("god")) {
            this.selectedColor = "\u00a7d";
            this.selectedIcon = "\u2694";
            this.selectedCategory = "BedWars";
            this.threatLevel = 4;
        } else if (combined.contains("fireball") || combined.contains("skywar")) {
            this.selectedColor = "\u00a7b";
            this.selectedIcon = "\u2604";
            this.selectedCategory = "Fireball";
            this.threatLevel = 3;
        } else if (combined.contains("friend") || combined.contains("team")) {
            this.selectedColor = "\u00a7a";
            this.selectedIcon = "\ud83d\udee1";
            this.selectedCategory = "Friend";
            this.threatLevel = 1;
        }
    }

    @Override
    public void initGui() {
        this.buttonList.clear();
        int centerX = this.width / 2;
        int startY = 38;
        for (int i = 0; i < COLORS.length; ++i) {
            int col = i % 2;
            int row = i / 2;
            int btnX = centerX - 180 + col * 185;
            int btnY = startY + row * 22;
            String colorCode = COLORS[i][0];
            String name = COLORS[i][1];
            String desc = COLORS[i][2];
            String label = (this.selectedColor.equals(colorCode) ? "\u00a7l> " : "") + colorCode + name + " \u00a78(" + desc + ")";
            this.buttonList.add(new GuiButton(100 + i, btnX, btnY, 180, 20, label));
        }
        int iconStartY = startY + COLORS.length / 2 * 22 + 8;
        for (int i = 0; i < ICONS.length; ++i) {
            int bx = centerX - 180 + i * 46;
            String ic = ICONS[i].equals("None") ? "" : ICONS[i];
            String btnText = (this.selectedIcon.equals(ic) ? "\u00a7a\u00a7l" : "\u00a7f") + ICONS[i];
            this.buttonList.add(new GuiButton(200 + i, bx, iconStartY, 42, 18, btnText));
        }
        int bottomY = this.height - 30;
        this.buttonList.add(new GuiButton(1, centerX - 180, bottomY, 110, 20, "< Zur\u00fcck"));
        this.buttonList.add(new GuiButton(2, centerX - 60, bottomY, 240, 20, "\u00a7a\u00a7l\u2713 Fertigstellen & Speichern"));
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) {
        if (keyCode == 1) {
            this.mc.displayGuiScreen(new GuiAddPlayerStep3(this.parentScreen, this.playerName, this.gameMode));
            return;
        }
        super.keyTyped(typedChar, keyCode);
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        if (button.id == 1) {
            this.mc.displayGuiScreen(new GuiAddPlayerStep3(this.parentScreen, this.playerName, this.gameMode));
        } else if (button.id == 2) {
            TaggedPlayer tp = new TaggedPlayer(this.playerName, this.gameMode, this.customInfo, this.selectedColor, this.selectedIcon, this.selectedCategory, this.threatLevel, false);
            TagManager.getInstance().addPlayer(tp);
            this.mc.displayGuiScreen(new GuiTagList(null));
        } else if (button.id >= 100 && button.id < 100 + COLORS.length) {
            int index = button.id - 100;
            this.selectedColor = COLORS[index][0];
            this.selectedCategory = COLORS[index][1];
            if (!COLORS[index][3].isEmpty() && this.selectedIcon.isEmpty()) {
                this.selectedIcon = COLORS[index][3];
            }
            this.initGui();
        } else if (button.id >= 200 && button.id < 200 + ICONS.length) {
            int index = button.id - 200;
            this.selectedIcon = ICONS[index].equals("None") ? "" : ICONS[index];
            this.initGui();
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        this.drawDefaultBackground();
        int centerX = this.width / 2;
        this.drawCenteredString(this.fontRendererObj, "\u00a76\u00a7l[PlayerTagger] Farbauswahl & Legende", centerX, 10, 0xFFFFFF);
        this.drawCenteredString(this.fontRendererObj, "\u00a7e\u00a7nSchritt 4 von 4\u00a7r\u00a77: W\u00e4hle die Farbe & das Icon f\u00fcr den Nametag", centerX, 24, 0xAAAAAA);
        int iconStartY = 38 + COLORS.length / 2 * 22 + 8;
        this.drawString(this.fontRendererObj, "\u00a7fIcon ausw\u00e4hlen:", centerX - 180, iconStartY - 10, 0xFFFFFF);
        int previewBoxY = iconStartY + 26;
        int boxWidth = 365;
        int boxHeight = 52;
        int boxX = centerX - boxWidth / 2;
        Gui.drawRect(boxX, previewBoxY, boxX + boxWidth, previewBoxY + boxHeight, -586084079);
        Gui.drawRect(boxX, previewBoxY, boxX + boxWidth, previewBoxY + 1, -12303292);
        Gui.drawRect(boxX, previewBoxY + boxHeight - 1, boxX + boxWidth, previewBoxY + boxHeight, -12303292);
        Gui.drawRect(boxX, previewBoxY, boxX + 1, previewBoxY + boxHeight, -12303292);
        Gui.drawRect(boxX + boxWidth - 1, previewBoxY, boxX + boxWidth, previewBoxY + boxHeight, -12303292);
        this.drawCenteredString(this.fontRendererObj, "\u00a7e\u2726 Live-Vorschau (Overhead Nametag) \u2726", centerX, previewBoxY + 4, 0xFFFFAA);
        StringBuilder badgeContent = new StringBuilder();
        if (!this.gameMode.isEmpty()) {
            badgeContent.append(this.gameMode);
        }
        if (!this.customInfo.isEmpty()) {
            if (badgeContent.length() > 0) {
                badgeContent.append(" \u2022 ");
            }
            badgeContent.append(this.customInfo);
        }
        String badgeLine;
        if (badgeContent.length() > 0 || !this.selectedIcon.isEmpty()) {
            StringBuilder sb = new StringBuilder();
            sb.append(this.selectedColor).append("[");
            if (!this.selectedIcon.isEmpty()) {
                sb.append(this.selectedIcon).append(" ");
            }
            if (badgeContent.length() > 0) {
                sb.append(badgeContent.toString());
            } else {
                sb.append(this.selectedCategory);
            }
            sb.append("]\u00a7r");
            badgeLine = sb.toString();
        } else {
            badgeLine = "\u00a78(Kein Sub-Badge)";
        }
        this.drawCenteredString(this.fontRendererObj, badgeLine, centerX, previewBoxY + 19, 0xFFFFFF);
        String nameLine = this.selectedColor + this.playerName + "\u00a7r";
        this.drawCenteredString(this.fontRendererObj, nameLine, centerX, previewBoxY + 33, 0xFFFFFF);
        super.drawScreen(mouseX, mouseY, partialTicks);
    }
}
