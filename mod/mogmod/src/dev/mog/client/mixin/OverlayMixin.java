package dev.mog.client.mixin;

import net.minecraft.class_1043;
import net.minecraft.class_4608;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(class_4608.class)
public class OverlayMixin {
    @Inject(method = "<init>", at = @At("TAIL"), require = 0)
    private void mog$hook(CallbackInfo ci) {
        class_1043 t = null;
        try { for (var f : getClass().getDeclaredFields()) if (class_1043.class.isAssignableFrom(f.getType())) { f.setAccessible(true); t = (class_1043) f.get(this); } } catch (Throwable e) { return; }
        if (t == null) return;
        final class_1043 tt = t;
        dev.mog.client.core.Features.overlayHook = argb -> {
            var px = tt.method_4525(); if (px == null) return;
            for (int y = 0; y < 8; y++) for (int x = 0; x < 16; x++) px.method_61941(x, y, argb);
            tt.method_4524();
        };
    }
}
