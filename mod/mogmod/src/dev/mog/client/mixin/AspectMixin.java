package dev.mog.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(net.minecraft.class_757.class)
public class AspectMixin {
    @Inject(method = "method_22973", at = @At("RETURN"), require = 0)
    private void mog$aspect(float fov, CallbackInfoReturnable<org.joml.Matrix4f> cir) {
        float r = dev.mog.client.core.Sky.aspect();
        if (r <= 0) return;
        var win = net.minecraft.class_310.method_1551().method_22683();
        float cur = (float) win.method_4489() / Math.max(1, win.method_4506());
        cir.getReturnValue().m00(cir.getReturnValue().m00() * cur / r);
    }
}
