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
        float k = dev.mog.client.core.InvSkin.scale(slot);
        if (k > 1.001f) { var m = g.method_51448(); m.pushMatrix(); m.translate(slot.field_7873 + 8, slot.field_7872 + 8); m.scale(k, k); m.translate(-slot.field_7873 - 8, -slot.field_7872 - 8); mog$scaled = true; }
    }
    @org.spongepowered.asm.mixin.Unique private boolean mog$scaled;
    @Inject(method = "method_2385", at = @At("RETURN"), require = 0)
    private void mog$hlOut(net.minecraft.class_332 g, net.minecraft.class_1735 slot, int mx, int my, CallbackInfo ci) {
        if (mog$scaled) { g.method_51448().popMatrix(); mog$scaled = false; }
    }
}
