package dev.mog.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** «Зимний мир»: трава, листья и вода — в снежных тонах (только у тебя). */
@Mixin(net.minecraft.client.renderer.BiomeColors.class)
public class WinterMixin {
    @Inject(remap = false, method = "getAverageGrassColor", at = @At("RETURN"), cancellable = true, require = 0)
    private static void mog$grass(net.minecraft.client.renderer.block.BlockAndTintGetter g, net.minecraft.core.BlockPos p, CallbackInfoReturnable<Integer> cir) { cir.setReturnValue(dev.mog.client.core.Features.winterColor(cir.getReturnValue(), 0)); }
    @Inject(remap = false, method = "getAverageFoliageColor", at = @At("RETURN"), cancellable = true, require = 0)
    private static void mog$leaf(net.minecraft.client.renderer.block.BlockAndTintGetter g, net.minecraft.core.BlockPos p, CallbackInfoReturnable<Integer> cir) { cir.setReturnValue(dev.mog.client.core.Features.winterColor(cir.getReturnValue(), 0)); }
    @Inject(remap = false, method = "getAverageWaterColor", at = @At("RETURN"), cancellable = true, require = 0)
    private static void mog$water(net.minecraft.client.renderer.block.BlockAndTintGetter g, net.minecraft.core.BlockPos p, CallbackInfoReturnable<Integer> cir) { cir.setReturnValue(dev.mog.client.core.Features.winterColor(cir.getReturnValue(), 1)); }
}
