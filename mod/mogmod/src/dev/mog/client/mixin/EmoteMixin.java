package dev.mog.client.mixin;

import net.minecraft.class_10034;
import net.minecraft.class_10055;
import net.minecraft.class_572;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Анимации (M): поза рук/ног своего персонажа. */
@Mixin(net.minecraft.class_591.class)
public class EmoteMixin {
    @Inject(method = "method_62110(Lnet/minecraft/class_10055;)V", at = @At("RETURN"), require = 0, remap = false)
    private void mog$emote(class_10055 st, CallbackInfo ci) {
        try {
            if (!(st instanceof class_10055 a) || a.field_53528 != dev.mog.client.core.Mc.playerId()) return;
            float[] p = dev.mog.client.core.Emotes.pose();
            if (p == null) return;
            class_572<?> m = (class_572<?>) (Object) this;
            m.field_3401.field_3654 = p[0]; m.field_3401.field_3674 = p[1]; m.field_3401.field_3675 = 0;
            m.field_27433.field_3654 = p[2]; m.field_27433.field_3674 = p[3]; m.field_27433.field_3675 = 0;
            m.field_3392.field_3654 = p[4]; m.field_3397.field_3654 = p[5];
            m.field_3398.field_3654 += p[7];
            if (p[6] != 0) { float d = p[6] * 16; m.field_3391.field_3656 += d; m.field_3398.field_3656 += d; m.field_3401.field_3656 += d; m.field_27433.field_3656 += d; }
        } catch (Throwable ignored) {}
    }
}
