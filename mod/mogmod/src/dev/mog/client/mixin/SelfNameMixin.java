package dev.mog.client.mixin;

import dev.mog.client.core.Modules;
import net.minecraft.class_1309;
import net.minecraft.class_310;
import net.minecraft.class_922;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = class_922.class, remap = false)
public class SelfNameMixin {
    @Inject(method = "method_4055(Lnet/minecraft/class_1309;D)Z", at = @At("RETURN"), cancellable = true, require = 0, remap = false)
    private void mog$selfName(class_1309 e, double d, CallbackInfoReturnable<Boolean> cir) {
        class_310 mc = class_310.method_1551();
        if (Modules.on("self_nametag") && e == mc.field_1724 && !mc.field_1690.method_31044().method_31034()) cir.setReturnValue(true);
    }
}
