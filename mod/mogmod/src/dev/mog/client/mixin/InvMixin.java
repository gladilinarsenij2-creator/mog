package dev.mog.client.mixin;

import dev.mog.client.core.Gx;
import dev.mog.client.core.InvSkin;
import java.util.ArrayList;
import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Свой фон у сундуков/печей и наведение на предмет (1.21.11). */
@Mixin(net.minecraft.class_465.class)
public abstract class InvMixin {
    private static List<int[]> mog$slots(net.minecraft.class_1703 m) { List<int[]> l = new ArrayList<>(); for (net.minecraft.class_1735 s : m.field_7761) if (s.method_7682()) l.add(new int[] { s.field_7873, s.field_7872 }); return l; }

    @Inject(method = "method_71085", at = @At("HEAD"), require = 0, remap = false)
    private void mog$hover(net.minecraft.class_332 g, int mx, int my, float d, CallbackInfo ci) {
        try { InvSkin.hovered = ((ContainerAcc) (Object) this).mog$hovered(); } catch (Throwable ignored) {}
    }
    @Inject(method = "method_71085", at = @At(value = "INVOKE", target = "Lnet/minecraft/class_465;method_2388(Lnet/minecraft/class_332;II)V"), require = 0, remap = false)
    private void mog$bg(net.minecraft.class_332 g, int mx, int my, float d, CallbackInfo ci) {
        try {
            Object self = this;
            if (self instanceof net.minecraft.class_490 || self instanceof net.minecraft.class_481 || !InvSkin.on(false)) return;
            ContainerAcc a = (ContainerAcc) self;
            InvSkin.panel(new Gx(g), 0, 0, a.mog$w(), a.mog$h(), mog$slots(a.mog$menu()));
        } catch (Throwable ignored) {}
    }
    @Inject(method = "method_64241", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private void mog$back(net.minecraft.class_332 g, CallbackInfo ci) {
        try {
            net.minecraft.class_1735 s = ((ContainerAcc) (Object) this).mog$hovered();
            if (s != null && InvSkin.hoverOn()) InvSkin.back(new Gx(g), s.field_7873, s.field_7872);
            if (InvSkin.hideVanilla()) ci.cancel();
        } catch (Throwable ignored) {}
    }
    @Inject(method = "method_64242", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private void mog$front(net.minecraft.class_332 g, CallbackInfo ci) { if (InvSkin.hideVanilla()) ci.cancel(); }
}
