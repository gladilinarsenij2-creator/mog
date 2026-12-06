package dev.mog.client.mixin;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.input.MouseButtonEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Открыт чат — можно двигать плашки и меч мышкой. */
@Mixin(value = ChatScreen.class, remap = false)
public class ChatEditMixin {
    @Inject(method = "extractRenderState", at = @At("TAIL"), require = 0)
    private void mog$draw(GuiGraphicsExtractor g, int mx, int my, float d, CallbackInfo ci) { try { dev.mog.client.core.HudEditor.chatRender(new dev.mog.client.core.Gx(g), mx, my); } catch (Throwable ignored) {} }
    @Inject(method = "mouseClicked", at = @At("RETURN"), cancellable = true, require = 0)
    private void mog$click(MouseButtonEvent e, boolean dbl, CallbackInfoReturnable<Boolean> cir) {
        // сначала чат: ссылки, кнопки, поле ввода. Только если чат клик не взял — двигаем плашки и меч
        if (Boolean.TRUE.equals(cir.getReturnValue())) return;
        if (dev.mog.client.core.HudEditor.chatClick(e.x(), e.y(), e.button(), dev.mog.client.core.Mc.guiW(), dev.mog.client.core.Mc.guiH())) cir.setReturnValue(true);
    }
    @Inject(method = "mouseScrolled", at = @At("HEAD"), cancellable = true, require = 0)
    private void mog$scroll(double x, double y, double h, double v, CallbackInfoReturnable<Boolean> cir) {
        if (dev.mog.client.core.HudEditor.chatScroll(x, y, v, dev.mog.client.core.Mc.guiW(), dev.mog.client.core.Mc.guiH())) cir.setReturnValue(true);
    }
}
