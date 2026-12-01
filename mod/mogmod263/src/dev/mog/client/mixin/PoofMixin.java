package dev.mog.client.mixin;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Не показываем белый дымок смерти у моба, которого «увёл» шахед. */
@Mixin(value = LivingEntity.class, remap = false)
public class PoofMixin {
    @Inject(remap = false, method = "makePoofParticles", at = @At("HEAD"), cancellable = true, require = 0)
    private void hit$poof(CallbackInfo ci) { if (dev.mog.client.core.Mc.hidden.contains(this)) ci.cancel(); }
}
