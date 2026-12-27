package com.karl.playertagger.gui;

import com.karl.playertagger.config.PlayerTaggerConfig;
import com.karl.playertagger.data.TagManager;
import com.karl.playertagger.data.TaggedPlayer;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import org.lwjgl.input.Keyboard;

public class GuiTagList extends GuiScreen {
    private final GuiScreen parentScreen;
    private GuiTextField searchField;
    private int page = 0;
    private final int itemsPerPage = 6;
    private List<TaggedPlayer> filteredList = new ArrayList<TaggedPlayer>();

    public GuiTagList(GuiScreen parentScreen) {
        this.parentScreen = parentScreen;
    }

    @Override
    public void initGui() {
        Keyboard.enableRepeatEvents(true);
        this.buttonList.clear();
        int centerX = this.width / 2;
        this.searchField = new GuiTextField(0, this.fontRendererObj, centerX - 180, 32, 160, 18);
        this.searchField.setMaxStringLength(20);
        this.buttonList.add(new GuiButton(1, centerX - 10, 31, 110, 20, "\u00a7a\u00a7l+ Hinzuf\u00fcgen"));
        this.buttonList.add(new GuiButton(2, centerX + 105, 31, 80, 20, "\ud83d\udd25 Sync"));
        int bottomY = this.height - 28;
        this.buttonList.add(new GuiButton(3, centerX - 180, bottomY, 80, 20, "< Vorherige"));
        this.buttonList.add(new GuiButton(4, centerX - 90, bottomY, 80, 20, "N\u00e4chste >"));
        this.buttonList.add(new GuiButton(5, centerX + 10, bottomY, 90, 20, "\u2699 Config"));
        this.buttonList.add(new GuiButton(6, centerX + 105, bottomY, 80, 20, "Schlie\u00dfen"));
        this.updateFilteredList();
        this.refreshItemButtons();
    }

    private void updateFilteredList() {
        String query = (this.searchField == null ? "" : this.searchField.getText()).trim().toLowerCase();
        List<TaggedPlayer> all = TagManager.getInstance().getAllPlayers();
        this.filteredList.clear();
        for (TaggedPlayer p : all) {
            if (!query.isEmpty()
                    && !p.getName().toLowerCase().contains(query)
                    && !p.getCustomInfo().toLowerCase().contains(query)
                    && !p.getGameMode().toLowerCase().contains(query)
                    && !p.getCategory().toLowerCase().contains(query)) continue;
            this.filteredList.add(p);
        }
    }

    private void refreshItemButtons() {
        Iterator<GuiButton> iter = this.buttonList.iterator();
        while (iter.hasNext()) {
            if (iter.next().id < 100) continue;
            iter.remove();
        }
        int centerX = this.width / 2;
        int startY = 56;
        int startIndex = this.page * itemsPerPage;
        for (int i = 0; i < itemsPerPage && (startIndex + i) < this.filteredList.size(); ++i) {
            int index = startIndex + i;
            int rowY = startY + i * 26;
            this.buttonList.add(new GuiButton(100 + index, centerX + 140, rowY + 2, 46, 18, "\u00a7c\u2715 L\u00f6schen"));
        }
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) {
        if (keyCode == 1) {
            this.mc.displayGuiScreen(this.parentScreen);
            return;
        }
        if (this.searchField.textboxKeyTyped(typedChar, keyCode)) {
            this.page = 0;
            this.updateFilteredList();
            this.refreshItemButtons();
            return;
        }
        super.keyTyped(typedChar, keyCode);
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        super.mouseClicked(mouseX, mouseY, mouseButton);
        this.searchField.mouseClicked(mouseX, mouseY, mouseButton);
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        if (button.id == 1) {
            this.mc.displayGuiScreen(new GuiAddPlayerStep1(this));
        } else if (button.id == 2) {
            TagManager.getInstance().syncFromFirebase(true);
            this.updateFilteredList();
            this.refreshItemButtons();
        } else if (button.id == 3) {
            if (this.page > 0) {
                --this.page;
                this.refreshItemButtons();
            }
        } else if (button.id == 4) {
            if ((this.page + 1) * itemsPerPage < this.filteredList.size()) {
                ++this.page;
                this.refreshItemButtons();
            }
        } else if (button.id == 5) {
            PlayerTaggerConfig.openConfigScreen(this);
        } else if (button.id == 6) {
            this.mc.displayGuiScreen(this.parentScreen);
        } else if (button.id >= 100 && (button.id - 100) < this.filteredList.size()) {
            int index = button.id - 100;
            TaggedPlayer tp = this.filteredList.get(index);
            TagManager.getInstance().removePlayer(tp.getName());
            this.updateFilteredList();
            this.refreshItemButtons();
        }
    }

    @Override
    public void updateScreen() {
        super.updateScreen();
        this.searchField.updateCursorCounter();
    }

    @Override
    public void onGuiClosed() {
        Keyboard.enableRepeatEvents(false);
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        this.drawDefaultBackground();
        int centerX = this.width / 2;
        this.drawCenteredString(this.fontRendererObj, "\u00a76\u00a7l[PlayerTagger] Markierte Spieler (" + this.filteredList.size() + ")", centerX, 12, 0xFFFFFF);
        this.searchField.drawTextBox();
        if (this.searchField.getText().isEmpty() && !this.searchField.isFocused()) {
            this.drawString(this.fontRendererObj, "\u00a78Suchen...", centerX - 176, 37, 0x777777);
        }
        int startY = 56;
        int startIndex = this.page * itemsPerPage;
        if (this.filteredList.isEmpty()) {
            this.drawCenteredString(this.fontRendererObj, "\u00a77Keine markierten Spieler gefunden. Klicke auf '\u00a7a+ Hinzuf\u00fcgen\u00a77'!", centerX, startY + 40, 0x888888);
        }
        for (int i = 0; i < itemsPerPage && (startIndex + i) < this.filteredList.size(); ++i) {
            int index = startIndex + i;
            TaggedPlayer tp = this.filteredList.get(index);
            int rowY = startY + i * 26;
            int bgColor = i % 2 == 0 ? 0x661A1A1A : 0x662A2A2A;
            Gui.drawRect(centerX - 185, rowY, centerX + 190, rowY + 23, bgColor);
            String nameText = tp.getColorCode() + (tp.getIcon().isEmpty() ? "" : tp.getIcon() + " ") + tp.getName() + "\u00a7r";
            this.drawString(this.fontRendererObj, nameText, centerX - 180, rowY + 4, 0xFFFFFF);
            String badgeText = tp.getFormattedBadge();
            if (badgeText.isEmpty()) {
                badgeText = "\u00a77(" + tp.getCategory() + ")";
            }
            this.drawString(this.fontRendererObj, badgeText, centerX - 65, rowY + 4, 0xCCCCCC);
            String sourceLabel = tp.isShared() ? "\u00a76\ud83d\udd25 Firebase" : "\u00a7a\u2605 Lokal";
            this.drawString(this.fontRendererObj, sourceLabel, centerX + 90, rowY + 7, 0xAAAAAA);
        }
        int maxPages = Math.max(1, (int) Math.ceil((double) this.filteredList.size() / 6.0));
        this.drawCenteredString(this.fontRendererObj, "\u00a77Seite " + (this.page + 1) + " / " + maxPages, centerX - 135, this.height - 40, 0xAAAAAA);
        super.drawScreen(mouseX, mouseY, partialTicks);
    }
}
