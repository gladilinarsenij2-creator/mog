package dev.mog.client.mixin;

import dev.mog.client.core.Module;
import dev.mog.client.core.Modules;
import net.minecraft.class_11659;
import net.minecraft.class_1268;
import net.minecraft.class_1799;
import net.minecraft.class_4587;
import net.minecraft.class_742;
import net.minecraft.class_759;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = class_759.class, remap = false)
public class HandMixin {
    @Inject(method = "method_3228", at = @At("HEAD"), require = 0, remap = false)
    private void mog$handIn(class_742 p, float a, float b, class_1268 hand, float c, class_1799 st, float d, class_4587 ps, class_11659 out, int light, CallbackInfo ci) {
        ps.method_22903();
        if (!Modules.on("custom_hand") || (hand == class_1268.field_5808 && !dev.mog.client.core.Features.handApplies(st))) return;
        Module m = Modules.get("custom_hand");
        float side = hand == class_1268.field_5808 ? 1 : -1;
        String pf = side > 0 ? "" : "o";
        ps.method_46416(side * (float) dev.mog.client.core.ViewModel.get(st, pf, "x"), (float) dev.mog.client.core.ViewModel.get(st, pf, "y"), Math.min(0f, (float) dev.mog.client.core.ViewModel.get(st, pf, "z")));
        float px = side * 0.56f, py = -0.52f, pz = -0.72f, k = (float) dev.mog.client.core.ViewModel.get(st, pf, "scale");
        float D = 0.8f, f = (0.72f + D) / 0.72f, s0x = px / 0.72f, s0y = py / 0.72f;
        ps.method_34425(new org.joml.Matrix4f().m00(k * f).m11(k * f).m20(-(1 - k) * s0x).m21(-(1 - k) * s0y));
        ps.method_46416(0f, 0f, -D);
        ps.method_46416(px, py, pz);
        ps.method_22907(new org.joml.Quaternionf().rotateX((float) Math.toRadians(dev.mog.client.core.ViewModel.get(st, pf, "rx"))).rotateY((float) Math.toRadians(dev.mog.client.core.ViewModel.get(st, pf, "ry")) * side).rotateZ((float) Math.toRadians(dev.mog.client.core.ViewModel.get(st, pf, "rz")) * side));
        ps.method_46416(-px, -py, -pz);
        float[] r = dev.mog.client.core.Sky.swing(hand == class_1268.field_5808 ? c : 0);
        if (r != null) { float rad = (float) Math.toRadians(r[1]) * side; var q = new org.joml.Quaternionf(); if (r[0] == 0) q.rotateX(rad); else if (r[0] == 1) q.rotateY(rad); else q.rotateZ(rad); ps.method_22907(q); }
    }
    @Inject(method = "method_3228", at = @At("RETURN"), require = 0, remap = false)
    private void mog$handOut(class_742 p, float a, float b, class_1268 hand, float c, class_1799 st, float d, class_4587 ps, class_11659 out, int light, CallbackInfo ci) {
        ps.method_22909();
    }
    @Inject(method = "method_22976", at = @At("HEAD"), require = 0, remap = false)
    private void mog$noLag(float pt, class_4587 ps, class_11659 out, net.minecraft.class_746 p, int light, CallbackInfo ci) {
        if (!Modules.on("motion_blur") || p == null) return;
        p.field_3916 = p.field_3914 = p.method_36455(); p.field_3932 = p.field_3931 = p.method_36454();
    }
}
