package dev.mog.client.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Плавное открытие окон игры. */
@Mixin(Screen.class)
public abstract class ScreenAnimMixin {
    @Unique private boolean mog$pushed;

    @Inject(method = "extractRenderStateWithTooltipAndSubtitles", at = @At("HEAD"), require = 0)
    private void mog$open(GuiGraphicsExtractor g, int mx, int my, float d, CallbackInfo ci) {
        mog$pushed = false;
        try {
            Object s = this;
            if (s instanceof ChatScreen || s.getClass().getName().startsWith("dev.mog")) return;
            Minecraft mc = Minecraft.getInstance();
            float w = mc.getWindow().getGuiScaledWidth(), h = mc.getWindow().getGuiScaledHeight();
            float[] f = dev.mog.client.core.ScreenAnim.frame(s, h);
            if (f == null) return;
            var p = g.pose();
            p.pushMatrix(); p.translate(w / 2f, h / 2f + f[1]); p.scale(f[0], f[0]); p.translate(-w / 2f, -h / 2f);
            mog$pushed = true;
        } catch (Throwable ignored) {}
    }

    @Inject(method = "extractRenderStateWithTooltipAndSubtitles", at = @At("RETURN"), require = 0)
    private void mog$close(GuiGraphicsExtractor g, int mx, int my, float d, CallbackInfo ci) {
        if (mog$pushed) { mog$pushed = false; try { g.pose().popMatrix(); } catch (Throwable ignored) {} }
    }
}
