package dev.luka.mc26.mixin;

import dev.luka.mc26.LukaCapes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.ClientAsset;
import net.minecraft.world.entity.player.PlayerSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractClientPlayer.class)
public abstract class AbstractClientPlayerMixin {
  @Inject(method = "getSkin", at = @At("RETURN"), cancellable = true)
  private void luka$applyCape(CallbackInfoReturnable<PlayerSkin> cir) {
    Minecraft mc = Minecraft.getInstance();
    if (mc == null || mc.player == null || (Object) this != mc.player) return;
    ClientAsset.Texture cape = LukaCapes.activeCapeAsset();
    if (cape == null) return;
    PlayerSkin orig = cir.getReturnValue();
    if (orig == null) return;
    cir.setReturnValue(new PlayerSkin(orig.body(), cape, cape, orig.model(), orig.secure()));
  }
}
