package dev.mog.client.mixin;

import dev.mog.client.core.Brand;
import dev.mog.client.core.Gx;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.LoadingOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Экран загрузки Hit Launcher поверх стандартного. */
@Mixin(value = LoadingOverlay.class, remap = false)
public class LoadMixin {
    @Inject(remap = false, method = "extractRenderState", at = @At("RETURN"), require = 0)
    private void hit$draw(GuiGraphicsExtractor g, int mx, int my, float pt, CallbackInfo ci) {
        try { Brand.loading(new Gx(g), 1f); } catch (Throwable ignored) {}
    }
}
