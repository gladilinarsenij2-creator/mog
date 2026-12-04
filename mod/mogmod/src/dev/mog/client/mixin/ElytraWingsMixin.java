package dev.mog.client.mixin;

import dev.mog.client.MogCosmetics;
import dev.mog.client.core.WingState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 1.21.11: class_979 — слой элитр. Если надеты крылья — элитры не рисуем. */
@Mixin(net.minecraft.class_979.class)
public class ElytraWingsMixin {
    @Inject(method = "method_17161(Lnet/minecraft/class_4587;Lnet/minecraft/class_11659;ILnet/minecraft/class_10034;FF)V", at = @At("HEAD"), cancellable = true, require = 0)
    private void mog$hideElytra(net.minecraft.class_4587 ps, net.minecraft.class_11659 out, int light, net.minecraft.class_10034 st, float a, float b, CallbackInfo ci) {
        if (!(st instanceof net.minecraft.class_10055 av)) return;
        net.minecraft.class_310 mc = net.minecraft.class_310.method_1551();
        if (mc.field_1687 == null) return;
        net.minecraft.class_1297 e = mc.field_1687.method_8469(av.field_53528);
        if (e instanceof net.minecraft.class_1657 p && WingState.wears(MogCosmetics.of(p.method_5820()))) ci.cancel();
    }
}
