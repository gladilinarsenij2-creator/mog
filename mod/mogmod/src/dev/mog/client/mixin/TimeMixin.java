package dev.mog.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(net.minecraft.class_1937.class)
public class TimeMixin {
    @Inject(method = "method_8532", at = @At("RETURN"), cancellable = true, require = 0)
    private void mog$time(CallbackInfoReturnable<Long> cir) {
        if (!(((Object) this) instanceof net.minecraft.class_638)) return;
        long o = cir.getReturnValue(), n = dev.mog.client.core.Sky.time(o);
        if (n != o) cir.setReturnValue(n);
    }
}
