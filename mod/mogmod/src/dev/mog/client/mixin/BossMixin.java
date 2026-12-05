package dev.mog.client.mixin;

import net.minecraft.class_337;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(class_337.class)
public class BossMixin {
    @Inject(method = "method_1796", at = @At("HEAD"), cancellable = true, require = 0)
    private void mog$noBoss(net.minecraft.class_332 g, CallbackInfo ci) {
        if (dev.mog.client.core.Modules.on("render_tweaks") && dev.mog.client.core.Modules.get("render_tweaks").s("bossbar").bool) ci.cancel();
    }
}
