package dev.mog.client.mixin;

import dev.mog.client.core.Gx;
import dev.mog.client.core.InvSkin;
import java.util.ArrayList;
import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Инвентарь (E): своя картинка вместо серого окна (1.21.11). */
@Mixin(net.minecraft.class_490.class)
public abstract class InvBgMixin {
    @Inject(method = "method_2389", at = @At(value = "INVOKE", target = "Lnet/minecraft/class_490;method_2486(Lnet/minecraft/class_332;IIIIIFFFLnet/minecraft/class_1309;)V"), require = 0, remap = false)
    private void mog$bg(net.minecraft.class_332 g, float d, int mx, int my, CallbackInfo ci) {
        try {
            if (!InvSkin.on(true)) return;
            ContainerAcc a = (ContainerAcc) (Object) this;
            List<int[]> l = new ArrayList<>(); for (net.minecraft.class_1735 s : a.mog$menu().field_7761) if (s.method_7682()) l.add(new int[] { s.field_7873, s.field_7872 });
            InvSkin.panel(new Gx(g), a.mog$left(), a.mog$top(), a.mog$w(), a.mog$h(), l);
        } catch (Throwable ignored) {}
    }
}
