package dev.mog.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.mog.client.core.Modules;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Чистый экран: без тряски камеры при уроне. */
@Mixin(value = GameRenderer.class, remap = false)
public class VisualsMixin {
    @Inject(remap = false, method = "bobHurt", at = @At("HEAD"), cancellable = true, require = 0)
    private void mog$noHurtCam(CameraRenderState cam, PoseStack ps, CallbackInfo ci) {
        if (Modules.on("render_tweaks") && Modules.get("render_tweaks").s("hurtcam").bool) ci.cancel();
    }
    @Inject(remap = false, method = "displayItemActivation", at = @At("HEAD"), cancellable = true, require = 0)
    private void mog$noTotem(net.minecraft.world.item.ItemStack st, CallbackInfo ci) {
        boolean hide = false;
        try { if (dev.mog.client.core.Mc.itemKey(st).contains("totem")) hide = dev.mog.client.core.Features.onTotem(); } catch (Throwable ignored) {}
        if (hide || Modules.on("render_tweaks") && Modules.get("render_tweaks").s("totem").bool) ci.cancel();
    }
}
