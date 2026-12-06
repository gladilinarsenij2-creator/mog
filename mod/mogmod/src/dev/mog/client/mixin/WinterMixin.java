package dev.mog.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** «Зимний мир»: трава, листья и вода — в снежных тонах (только у тебя). */
@Mixin(net.minecraft.class_1163.class)
public class WinterMixin {
    @Inject(remap = false, method = "method_4962", at = @At("RETURN"), cancellable = true, require = 0)
    private static void mog$grass(net.minecraft.class_1920 g, net.minecraft.class_2338 p, CallbackInfoReturnable<Integer> cir) { cir.setReturnValue(dev.mog.client.core.Features.winterColor(cir.getReturnValue(), 0)); }
    @Inject(remap = false, method = "method_4966", at = @At("RETURN"), cancellable = true, require = 0)
    private static void mog$leaf(net.minecraft.class_1920 g, net.minecraft.class_2338 p, CallbackInfoReturnable<Integer> cir) { cir.setReturnValue(dev.mog.client.core.Features.winterColor(cir.getReturnValue(), 0)); }
    @Inject(remap = false, method = "method_4961", at = @At("RETURN"), cancellable = true, require = 0)
    private static void mog$water(net.minecraft.class_1920 g, net.minecraft.class_2338 p, CallbackInfoReturnable<Integer> cir) { cir.setReturnValue(dev.mog.client.core.Features.winterColor(cir.getReturnValue(), 1)); }
}
