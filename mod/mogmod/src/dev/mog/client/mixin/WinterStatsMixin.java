package dev.mog.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Зимний HUD: свои сердца, еда, броня и воздух вместо стандартных (1.21.11). */
@Mixin(net.minecraft.class_329.class)
public abstract class WinterStatsMixin {
    @Inject(method = "method_1760", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private void mog$stats(net.minecraft.class_332 g, CallbackInfo ci) {
        try { if (dev.mog.client.core.PvpVisuals.winterStats()) ci.cancel(); } catch (Throwable ignored) {}
    }
}
