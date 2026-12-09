package dev.mog.client.mixin;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** «Подсветка при ударе»: того, кого только что ударил, игра обводит контуром на долю секунды. */
@Mixin(value = Minecraft.class, remap = false)
public class HitGlowMixin {
    @Inject(method = "shouldEntityAppearGlowing", at = @At("HEAD"), cancellable = true, require = 0)
    private void mog$glow(net.minecraft.world.entity.Entity e, CallbackInfoReturnable<Boolean> cir) {
        try { if (dev.mog.client.core.Features.hitGlowColor(e) != 0) cir.setReturnValue(true); } catch (Throwable ignored) {}
    }
}
