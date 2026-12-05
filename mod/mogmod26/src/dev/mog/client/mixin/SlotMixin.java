package dev.mog.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** «Подсветка предметов» в инвентаре и сундуках. */
@Mixin(net.minecraft.client.gui.screens.inventory.AbstractContainerScreen.class)
public class SlotMixin {
    @Inject(method = "extractSlot", at = @At("HEAD"), require = 0)
    private void mog$hl(net.minecraft.client.gui.GuiGraphicsExtractor g, net.minecraft.world.inventory.Slot slot, int mx, int my, CallbackInfo ci) {
        int c = dev.mog.client.core.Features.slotHighlight(slot.getItem());
        if (c != 0) g.fill(slot.x, slot.y, slot.x + 16, slot.y + 16, c);
    }
}
