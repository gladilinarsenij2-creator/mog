package dev.mog.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "net.minecraft.class_1297", remap = false)
public class HitGlowColorMixin {
    @Inject(method = "method_22861", at = @At("HEAD"), cancellable = true, require = 0)
    private void mog$color(CallbackInfoReturnable<Integer> cir) {
        try { int c = dev.mog.client.core.Features.hitGlowColor(this); if (c != 0) cir.setReturnValue(c); } catch (Throwable ignored) {}
    }
}
