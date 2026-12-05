package dev.mog.client.mixin;

import net.minecraft.world.attribute.EnvironmentAttribute;
import net.minecraft.world.attribute.EnvironmentAttributeProbe;
import net.minecraft.world.attribute.EnvironmentAttributes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** «Красивое небо»: свой цвет неба, тумана, облаков и заката. */
@Mixin(EnvironmentAttributeProbe.class)
public class SkyMixin {
    @SuppressWarnings("unchecked")
    @Inject(method = "getValue", at = @At("RETURN"), cancellable = true, require = 0)
    private <V> void mog$sky(EnvironmentAttribute<V> a, float pt, CallbackInfoReturnable<V> cir) {
        int k = a == EnvironmentAttributes.SKY_COLOR ? 1 : a == EnvironmentAttributes.FOG_COLOR ? 2 : a == EnvironmentAttributes.CLOUD_COLOR ? 3 : a == EnvironmentAttributes.SUNRISE_SUNSET_COLOR ? 4 : 0;
        if (k == 0) return;
        Object r = dev.mog.client.core.Sky.tint(k, cir.getReturnValue());
        if (r != null) cir.setReturnValue((V) r);
    }
}
