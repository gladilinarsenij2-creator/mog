package dev.mog.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** «Free Look»: камера смотрит, куда крутишь, тело стоит. */
@Mixin(net.minecraft.client.Camera.class)
public class FreeLookCamMixin {
    @ModifyVariable(method = "setRotation", at = @At("HEAD"), argsOnly = true, index = 1, require = 0)
    private float mog$yaw(float v) { return dev.mog.client.core.FreeLook.active ? dev.mog.client.core.FreeLook.yaw : v; }
    @ModifyVariable(method = "setRotation", at = @At("HEAD"), argsOnly = true, index = 2, require = 0)
    private float mog$pitch(float v) { return dev.mog.client.core.FreeLook.active ? dev.mog.client.core.FreeLook.pitch : v; }
}
