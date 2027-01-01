package dev.mog.client.mixin;

import dev.mog.client.core.Modules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Свой ник над головой в F5. */
@Mixin(value = LivingEntityRenderer.class, remap = false)
public class SelfNameMixin {
    @Inject(remap = false, method = "shouldShowName(Lnet/minecraft/world/entity/LivingEntity;D)Z", at = @At("RETURN"), cancellable = true, require = 0)
    private void mog$selfName(LivingEntity e, double d, CallbackInfoReturnable<Boolean> cir) {
        if (Modules.on("self_nametag") && e == Minecraft.getInstance().player && !Minecraft.getInstance().options.getCameraType().isFirstPerson()) cir.setReturnValue(true);
    }
}
