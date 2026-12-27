package dev.cbui.mixin;

import dev.cbui.feature.labels.TagText;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.WorldVertexBufferUploader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Notes what the font draws while a name tag's text is being cached. */
@Mixin(value = WorldVertexBufferUploader.class, priority = 1500)
public abstract class TagTextUploadMixin {
  @Inject(method = "draw", at = @At("HEAD"), require = 0)
  private void cbui$noteQuads(WorldRenderer buffer, CallbackInfo ci) {
    if (TagText.recording) TagText.quads(buffer);
  }
}
