package dev.mog.client.mixin;

import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** «Цвет урона»: перекрашиваем красную подсветку при ударе. */
@Mixin(OverlayTexture.class)
public class OverlayMixin {
    @Inject(method = "<init>", at = @At("TAIL"), require = 0)
    private void mog$hook(CallbackInfo ci) {
        DynamicTexture t = null;
        try { for (var f : getClass().getDeclaredFields()) if (DynamicTexture.class.isAssignableFrom(f.getType())) { f.setAccessible(true); t = (DynamicTexture) f.get(this); } } catch (Throwable e) { return; }
        if (t == null) return;
        final DynamicTexture tt = t;
        dev.mog.client.core.Features.overlayHook = argb -> {
            var px = tt.getPixels(); if (px == null) return;
            for (int y = 0; y < 8; y++) for (int x = 0; x < 16; x++) px.setPixel(x, y, argb);
            tt.upload();
        };
    }
}
