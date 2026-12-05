package dev.mog.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(net.minecraft.class_465.class)
public class ShulkerMixin {
    @Inject(method = "method_2380", at = @At("HEAD"), cancellable = true, require = 0)
    private void mog$sh(net.minecraft.class_332 g, int mx, int my, CallbackInfo ci) {
        try {
            for (Class<?> c = getClass(); c != null; c = c.getSuperclass()) for (var f : c.getDeclaredFields()) if (f.getType() == net.minecraft.class_1735.class && f.getName().equals("field_2787")) {
                f.setAccessible(true); var s = (net.minecraft.class_1735) f.get(this);
                if (s != null && s.method_7681() && dev.mog.client.core.Features.shulkerPreview(new dev.mog.client.core.Gx(g), s.method_7677(), mx, my)) ci.cancel();
                return;
            }
        } catch (Throwable ignored) {}
    }
}
