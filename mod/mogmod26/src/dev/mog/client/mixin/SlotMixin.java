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
        float k = dev.mog.client.core.InvSkin.scale(slot);
        if (k > 1.001f) { var m = g.pose(); m.pushMatrix(); m.translate(slot.x + 8, slot.y + 8); m.scale(k, k); m.translate(-slot.x - 8, -slot.y - 8); mog$scaled = true; }
    }
    @org.spongepowered.asm.mixin.Unique private boolean mog$scaled;
    @Inject(method = "extractSlot", at = @At("RETURN"), require = 0)
    private void mog$hlOut(net.minecraft.client.gui.GuiGraphicsExtractor g, net.minecraft.world.inventory.Slot slot, int mx, int my, CallbackInfo ci) {
        if (mog$scaled) { g.pose().popMatrix(); mog$scaled = false; }
    }
}
