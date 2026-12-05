package dev.mog.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(net.minecraft.class_465.class)
public class SlotMixin {
    @Inject(method = "method_2385", at = @At("HEAD"), require = 0)
    private void mog$hl(net.minecraft.class_332 g, net.minecraft.class_1735 slot, int mx, int my, CallbackInfo ci) {
        int c = dev.mog.client.core.Features.slotHighlight(slot.method_7677());
        if (c != 0) g.method_25294(slot.field_7873, slot.field_7872, slot.field_7873 + 16, slot.field_7872 + 16, c);
    }
}
