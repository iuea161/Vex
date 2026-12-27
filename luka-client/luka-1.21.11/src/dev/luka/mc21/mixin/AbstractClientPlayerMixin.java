package dev.luka.mc21.mixin;

import dev.luka.mc21.LukaCapes;
import net.minecraft.class_12079;
import net.minecraft.class_310;
import net.minecraft.class_742;
import net.minecraft.class_8685;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Zero-overhead Cape & Elytra texture override for the local player (1.21.11 Intermediary). */
@Mixin(class_742.class)
public abstract class AbstractClientPlayerMixin {
  @Inject(method = "method_52814", at = @At("RETURN"), cancellable = true)
  private void luka$applyCape(CallbackInfoReturnable<class_8685> cir) {
    class_310 mc = class_310.method_1551();
    if (mc == null || (Object) this != mc.field_1724) return;
    class_12079.class_10726 cape = LukaCapes.getActiveCapeAsset();
    if (cape == null) return;
    class_8685 orig = cir.getReturnValue();
    if (orig == null) return;
    cir.setReturnValue(new class_8685(orig.comp_1626(), cape, cape, orig.comp_1629(), orig.comp_1630()));
  }
}
