package dev.mog.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** «Растяг экрана»: своё соотношение сторон для мира. */
@Mixin(net.minecraft.client.renderer.Projection.class)
public class AspectMixin {
    @Inject(method = "setupPerspective", at = @At("RETURN"), require = 0)
    private void mog$aspect(float zNear, float zFar, float fov, float w, float h, CallbackInfo ci) {
        float r = dev.mog.client.core.Sky.aspect();
        if (r > 0 && h > 0) ((net.minecraft.client.renderer.Projection) (Object) this).setSize(h * r, h);
    }
}
