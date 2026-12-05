package dev.mog.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** «Без тумана в лаве». */
@Mixin(net.minecraft.client.renderer.fog.environment.LavaFogEnvironment.class)
public class LavaFogMixin {
    @Inject(method = "setupFog", at = @At("TAIL"), require = 0)
    private void mog$lava(net.minecraft.client.renderer.fog.FogData d, net.minecraft.client.Camera cam, net.minecraft.client.multiplayer.ClientLevel lvl, float rd, net.minecraft.client.DeltaTracker dt, CallbackInfo ci) {
        if (dev.mog.client.core.Modules.on("clear_water")) { d.environmentalStart = 0f; d.environmentalEnd = 64f; }
    }
}
