package dev.mog.client.mixin;

import dev.mog.client.core.Modules;
import net.minecraft.class_1058;
import net.minecraft.class_4587;
import net.minecraft.class_4597;
import net.minecraft.class_4603;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = class_4603.class, remap = false)
public class FireMixin {
    @Inject(method = "method_23070", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private static void mog$noFire(class_4587 ps, class_4597 c, class_1058 s, CallbackInfo ci) {
        if (Modules.on("render_tweaks") && Modules.get("render_tweaks").s("fire").bool) ci.cancel();
    }
}
