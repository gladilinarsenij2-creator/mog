package dev.mog.client.mixin;

import dev.mog.client.MogMarkers;
import net.minecraft.class_1657;
import net.minecraft.class_2561;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Огонёк Hit Launcher перед ником над головой. */
@Mixin(value = class_1657.class, remap = false)
public class NameBadgeMixin {
    @Inject(remap = false, method = "method_5476", at = @At("RETURN"), cancellable = true, require = 0)
    private void hit$badge(CallbackInfoReturnable<class_2561> cir) {
        try {
            class_1657 p = (class_1657) (Object) this;
            if (!"Render thread".equals(Thread.currentThread().getName()) || cir.getReturnValue() == null) return;
            if (!MogMarkers.isMogUser(p.method_7334().name())) return;
            cir.setReturnValue(dev.mog.client.core.Gx.badge().method_10852(cir.getReturnValue()));
        } catch (Throwable ignored) {}
    }
}
