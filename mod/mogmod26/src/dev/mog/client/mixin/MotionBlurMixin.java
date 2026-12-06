package dev.mog.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Motion Blur: снять кадр мира до руки и HUD — размывается только мир, меч не двоится. */
@Mixin(net.minecraft.client.renderer.GameRenderer.class)
public class MotionBlurMixin {
    @Inject(remap = false, method = "renderItemInHand", at = @At("HEAD"), require = 0)
    private void mog$cap(CallbackInfo ci) { dev.mog.client.core.Gx.motionBlurCapture(); }
}
