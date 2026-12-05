package dev.mog.client.mixin;

import net.minecraft.client.gui.components.BossHealthOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** «Чистый экран»: без боссбара и анимации тотема. */
@Mixin(BossHealthOverlay.class)
public class BossMixin {
    @Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true, require = 0)
    private void mog$noBoss(net.minecraft.client.gui.GuiGraphicsExtractor g, CallbackInfo ci) {
        if (dev.mog.client.core.Modules.on("render_tweaks") && dev.mog.client.core.Modules.get("render_tweaks").s("bossbar").bool) ci.cancel();
    }
}
