package dev.mog.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** «Время суток»: своё время только у тебя. */
@Mixin(net.minecraft.client.ClientClockManager.class)
public class TimeMixin {
    @Inject(method = "getTotalTicks", at = @At("RETURN"), cancellable = true, require = 0)
    private void mog$time(net.minecraft.core.Holder<?> clock, CallbackInfoReturnable<Long> cir) {
        long o = cir.getReturnValue(), n = dev.mog.client.core.Sky.time(o);
        if (n != o) cir.setReturnValue(n);
    }
}
