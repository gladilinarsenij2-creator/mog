package dev.mog.client.mixin;

import net.minecraft.class_12197;
import net.minecraft.class_12202;
import net.minecraft.class_12206;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** «Красивое небо»: свой цвет неба, тумана, облаков и заката. */
@Mixin(class_12202.class)
public class SkyMixin {
    @SuppressWarnings("unchecked")
    @Inject(method = "method_75689", at = @At("RETURN"), cancellable = true, require = 0)
    private <V> void mog$sky(class_12197<V> a, float pt, CallbackInfoReturnable<V> cir) {
        int k = a == class_12206.field_63746 ? 1 : a == class_12206.field_63742 ? 2 : a == class_12206.field_64126 ? 3 : a == class_12206.field_64339 ? 4 : 0;
        if (k == 0) return;
        Object r = dev.mog.client.core.Sky.tint(k, cir.getReturnValue());
        if (r != null) cir.setReturnValue((V) r);
    }
}
