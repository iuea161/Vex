package dev.cbui.mixin;

import dev.cbui.feature.labels.TagText;
import net.minecraft.client.renderer.GlStateManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Colour and texture in use while a name tag's text is being cached. */
@Mixin(GlStateManager.class)
public abstract class TagTextStateMixin {
  @Inject(method = "color(FFFF)V", at = @At("HEAD"), require = 0)
  private static void cbui$noteColour(float r, float g, float b, float a, CallbackInfo ci) {
    if (TagText.recording) TagText.colour(r, g, b, a);
  }

  @Inject(method = "bindTexture", at = @At("HEAD"), require = 0)
  private static void cbui$noteTexture(int id, CallbackInfo ci) {
    if (TagText.recording) TagText.texture(id);
  }
}
