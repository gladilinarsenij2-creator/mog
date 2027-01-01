package dev.mog.client.mixin;

import net.minecraft.class_329;
import net.minecraft.class_332;
import net.minecraft.class_9779;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Ванильные иконки эффектов справа сверху прячем, когда включён наш список эффектов. */
@Mixin(class_329.class)
public class EffectsMixin {
    @Inject(method = "method_1765(Lnet/minecraft/class_332;Lnet/minecraft/class_9779;)V", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private void mog$effects(class_332 g, class_9779 d, CallbackInfo ci) {
        try { if (dev.mog.client.core.Modules.on("potions")) ci.cancel(); } catch (Throwable ignored) {}
    }
}
