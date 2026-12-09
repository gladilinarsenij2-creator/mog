package dev.mog.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Плавное открытие окон игры (1.21.11). */
@Mixin(net.minecraft.class_437.class)
public abstract class ScreenAnimMixin {
    @Unique private boolean mog$pushed;

    @Inject(method = "method_47413", at = @At("HEAD"), require = 0, remap = false)
    private void mog$open(net.minecraft.class_332 g, int mx, int my, float d, CallbackInfo ci) {
        mog$pushed = false;
        try {
            Object s = this;
            if (s instanceof net.minecraft.class_408 || s.getClass().getName().startsWith("dev.mog")) return;
            var mc = net.minecraft.class_310.method_1551();
            float w = mc.method_22683().method_4486(), h = mc.method_22683().method_4502();
            float[] f = dev.mog.client.core.ScreenAnim.frame(s, h);
            if (f == null) return;
            var p = g.method_51448();
            p.pushMatrix(); p.translate(w / 2f, h / 2f + f[1]); p.scale(f[0], f[0]); p.translate(-w / 2f, -h / 2f);
            mog$pushed = true;
        } catch (Throwable ignored) {}
    }

    @Inject(method = "method_47413", at = @At("RETURN"), require = 0, remap = false)
    private void mog$close(net.minecraft.class_332 g, int mx, int my, float d, CallbackInfo ci) {
        if (mog$pushed) { mog$pushed = false; try { g.method_51448().popMatrix(); } catch (Throwable ignored) {} }
    }
}
