package com.karl.playertagger.mixin;

import com.karl.playertagger.PlayerTaggerMod;
import java.util.List;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiTextField;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GuiChat.class)
public abstract class GuiChatMixin {
    @Shadow protected GuiTextField inputField;
    @Shadow private boolean playerNamesFound;
    @Shadow private List<String> foundPlayerNames;
    @Shadow private int autocompleteIndex;

    @Inject(method = "autocompletePlayerNames", at = @At("HEAD"), cancellable = true)
    private void playertagger$autocomplete(CallbackInfo ci) {
        if (PlayerTaggerMod.tagCommand == null || this.inputField == null) {
            return;
        }
        String text = this.inputField.getText();
        if (text == null || !text.startsWith("/")) {
            return;
        }
        if (this.playerNamesFound && !this.foundPlayerNames.isEmpty()) {
            return;
        }
        List<String> matches = PlayerTaggerMod.tagCommand.getTabCompletions(text);
        if (matches == null || matches.isEmpty()) {
            return;
        }
        this.foundPlayerNames.clear();
        this.foundPlayerNames.addAll(matches);
        this.playerNamesFound = true;
        this.autocompleteIndex = 0;
        String replacement = matches.get(0);
        int lastSpace = text.lastIndexOf(' ');
        if (lastSpace >= 0) {
            this.inputField.setText(text.substring(0, lastSpace + 1) + replacement);
        } else {
            this.inputField.setText(replacement);
        }
        this.inputField.setCursorPositionEnd();
        ci.cancel();
    }
}
