package dev.mog.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(net.minecraft.class_1297.class)
public class FreeLookTurnMixin {
    @Inject(method = "method_5872", at = @At("HEAD"), cancellable = true, require = 0)
    private void mog$turn(double dy, double dx, CallbackInfo ci) {
        if (dev.mog.client.core.FreeLook.turn(this, dy, dx)) ci.cancel();
    }
}
