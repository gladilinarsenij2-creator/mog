package dev.mog.client.mixin;

import dev.mog.client.core.Modules;
import net.minecraft.class_4587;
import net.minecraft.class_757;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = class_757.class, remap = false)
public class VisualsMixin {
    @Inject(method = "method_3198", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private void mog$noHurtCam(class_4587 ps, float t, CallbackInfo ci) {
        if (Modules.on("render_tweaks") && Modules.get("render_tweaks").s("hurtcam").bool) ci.cancel();
    }
}
