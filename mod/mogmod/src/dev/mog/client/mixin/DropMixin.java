package dev.mog.client.mixin;

import net.minecraft.class_746;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** «Защита от выброса»: Q не выбрасывает оружие и тотемы. */
@Mixin(class_746.class)
public class DropMixin {
    @Inject(method = "method_7290(Z)Z", at = @At("HEAD"), cancellable = true, require = 0)
    private void mog$drop(boolean all, CallbackInfoReturnable<Boolean> cir) {
        if (dev.mog.client.core.Features.blockDrop()) cir.setReturnValue(false);
    }
}
