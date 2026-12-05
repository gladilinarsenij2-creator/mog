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
    @Inject(remap = false, method = "method_3189", at = @At("HEAD"), cancellable = true, require = 0)
    private void mog$noTotem(net.minecraft.class_1799 st, CallbackInfo ci) {
        boolean hide = false;
        try { if (dev.mog.client.core.Mc.itemKey(st).contains("totem")) hide = dev.mog.client.core.Features.onTotem(); } catch (Throwable ignored) {}
        if (hide || Modules.on("render_tweaks") && Modules.get("render_tweaks").s("totem").bool) ci.cancel();
    }
}
