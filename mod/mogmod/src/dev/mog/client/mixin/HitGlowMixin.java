package dev.mog.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** «Подсветка при ударе» (1.21.11): контур вокруг того, кого только что ударил. */
@Mixin(targets = "net.minecraft.class_310", remap = false)
public class HitGlowMixin {
    @Inject(method = "method_27022", at = @At("HEAD"), cancellable = true, require = 0)
    private void mog$glow(net.minecraft.class_1297 e, CallbackInfoReturnable<Boolean> cir) {
        try { if (dev.mog.client.core.Features.hitGlowColor(e) != 0) cir.setReturnValue(true); } catch (Throwable ignored) {}
    }
}
