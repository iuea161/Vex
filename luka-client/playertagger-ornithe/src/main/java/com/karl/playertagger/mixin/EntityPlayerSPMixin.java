package com.karl.playertagger.mixin;

import com.karl.playertagger.PlayerTaggerMod;
import net.minecraft.client.entity.EntityPlayerSP;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityPlayerSP.class)
public abstract class EntityPlayerSPMixin {
    @Inject(method = "sendChatMessage", at = @At("HEAD"), cancellable = true)
    private void playertagger$onSendChatMessage(String message, CallbackInfo ci) {
        if (PlayerTaggerMod.tagCommand != null && PlayerTaggerMod.tagCommand.tryExecute(message)) {
            ci.cancel();
        }
    }
}
