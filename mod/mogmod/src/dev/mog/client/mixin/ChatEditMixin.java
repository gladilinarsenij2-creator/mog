package dev.mog.client.mixin;

import net.minecraft.class_332;
import net.minecraft.class_408;
import net.minecraft.class_11909;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Открыт чат — можно двигать плашки и меч мышкой. */
@Mixin(value = class_408.class, remap = false)
public class ChatEditMixin {
    @Inject(method = "method_25394", at = @At("TAIL"), require = 0)
    private void mog$draw(class_332 g, int mx, int my, float d, CallbackInfo ci) { try { dev.mog.client.core.HudEditor.chatRender(new dev.mog.client.core.Gx(g), mx, my); } catch (Throwable ignored) {} }
    @Inject(method = "method_25402", at = @At("RETURN"), cancellable = true, require = 0)
    private void mog$click(class_11909 e, boolean dbl, CallbackInfoReturnable<Boolean> cir) {
        // сначала чат: ссылки, кнопки, поле ввода. Только если чат клик не взял — двигаем плашки и меч
        if (Boolean.TRUE.equals(cir.getReturnValue())) return;
        if (dev.mog.client.core.HudEditor.chatClick(e.comp_4798(), e.comp_4799(), e.method_74245(), dev.mog.client.core.Mc.guiW(), dev.mog.client.core.Mc.guiH())) cir.setReturnValue(true);
    }
    @Inject(method = "method_25401", at = @At("HEAD"), cancellable = true, require = 0)
    private void mog$scroll(double x, double y, double h, double v, CallbackInfoReturnable<Boolean> cir) {
        if (dev.mog.client.core.HudEditor.chatScroll(x, y, v, dev.mog.client.core.Mc.guiW(), dev.mog.client.core.Mc.guiH())) cir.setReturnValue(true);
    }
}
