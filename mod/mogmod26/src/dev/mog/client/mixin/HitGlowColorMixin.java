package dev.mog.client.mixin;

import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Цвет контура при ударе — из настроек «Подсветка при ударе». */
@Mixin(value = Entity.class, remap = false)
public class HitGlowColorMixin {
    @Inject(method = "getTeamColor", at = @At("HEAD"), cancellable = true, require = 0)
    private void mog$color(CallbackInfoReturnable<Integer> cir) {
        try { int c = dev.mog.client.core.Features.hitGlowColor(this); if (c != 0) cir.setReturnValue(c); } catch (Throwable ignored) {}
    }
}
