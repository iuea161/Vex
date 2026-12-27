package dev.cbui.mixin;

import dev.cbui.feature.dropstack.DropStackModule;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.inventory.Slot;
import org.lwjgl.input.Keyboard;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Handles the Drop Stack keybind (keyboard or extra mouse button) over hovered container slots. */
@Mixin(GuiContainer.class)
public abstract class DropStackGuiContainerMixin {
  @Shadow private Slot theSlot;

  @Shadow protected abstract void handleMouseClick(Slot slotIn, int slotId, int clickedButton, int clickType);

  @Shadow private Slot getSlotAtPosition(int x, int y) {
    return null;
  }

  @Inject(method = "keyTyped", at = @At("HEAD"), cancellable = true, require = 0)
  private void cbui$dropStackKey(char typedChar, int keyCode, CallbackInfo ci) {
    if (keyCode <= 0 || Keyboard.isRepeatEvent()) return;
    if (DropStackModule.shouldDropInContainer((GuiContainer) (Object) this, keyCode, false, this.theSlot)) {
      this.handleMouseClick(this.theSlot, this.theSlot.slotNumber, 1, 4);
      ci.cancel();
    }
  }

  @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true, require = 0)
  private void cbui$dropStackMouse(int mouseX, int mouseY, int mouseButton, CallbackInfo ci) {
    Slot slot = this.getSlotAtPosition(mouseX, mouseY);
    if (slot == null) slot = this.theSlot;
    if (DropStackModule.shouldDropInContainer((GuiContainer) (Object) this, mouseButton, true, slot)) {
      this.handleMouseClick(slot, slot.slotNumber, 1, 4);
      ci.cancel();
    }
  }
}
