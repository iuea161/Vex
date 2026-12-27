package com.karl.playertagger.mixin;

import com.karl.playertagger.PlayerTaggerMod;
import com.karl.playertagger.gui.GuiUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.WorldClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
    @Shadow public WorldClient theWorld;

    @Inject(method = "runTick", at = @At("TAIL"))
    private void playertagger$onClientTickEnd(CallbackInfo ci) {
        GuiUtils.onClientTick();
        if (PlayerTaggerMod.tabListHandler != null) {
            PlayerTaggerMod.tabListHandler.onClientTick();
        }
        if (PlayerTaggerMod.alertManager != null) {
            PlayerTaggerMod.alertManager.onClientTick();
        }
    }

    @Inject(method = "loadWorld(Lnet/minecraft/client/multiplayer/WorldClient;Ljava/lang/String;)V", at = @At("HEAD"))
    private void playertagger$onLoadWorld(WorldClient worldClientIn, String loadingMessage, CallbackInfo ci) {
        if (this.theWorld != null) {
            if (PlayerTaggerMod.tabListHandler != null) {
                PlayerTaggerMod.tabListHandler.onWorldUnload();
            }
            if (PlayerTaggerMod.alertManager != null) {
                PlayerTaggerMod.alertManager.onWorldUnload();
            }
        }
        if (worldClientIn != null && PlayerTaggerMod.alertManager != null) {
            PlayerTaggerMod.alertManager.onWorldLoad();
        }
    }
}
