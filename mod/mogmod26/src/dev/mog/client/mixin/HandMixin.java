package dev.mog.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.mog.client.core.Module;
import dev.mog.client.core.Modules;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Своя рука: сдвиг и размер руки с предметом. */
@Mixin(value = ItemInHandRenderer.class, remap = false)
public class HandMixin {
    @Inject(remap = false, method = "submitArmWithItem", at = @At("HEAD"), require = 0)
    private void mog$handIn(AbstractClientPlayer p, float a, float b, InteractionHand hand, float c, ItemStack st, float d, PoseStack ps, SubmitNodeCollector out, int light, CallbackInfo ci) {
        ps.pushPose();
        if (!Modules.on("custom_hand") || !dev.mog.client.core.Features.handApplies(st)) return;
        Module m = Modules.get("custom_hand");
        float side = hand == InteractionHand.MAIN_HAND ? 1 : -1;
        String pf = side > 0 ? "" : "o";
        ps.translate(side * (float) m.s(pf + "x").num, (float) m.s(pf + "y").num, (float) m.s(pf + "z").num);
        // размер и наклон — вокруг самой руки, а не вокруг камеры (иначе меч уезжает и режется)
        float px = side * 0.56f, py = -0.52f, pz = -0.72f, k = (float) m.s(pf + "scale").num;
        // размер — только на экране (по X и Y), глубина та же: меч не подлезает к камере и не режется
        ps.translate(px, py, pz); ps.scale(k, k, 1f);
        ps.mulPose(new org.joml.Quaternionf().rotateX((float) Math.toRadians(m.s("rx").num)).rotateY((float) Math.toRadians(m.s("ry").num) * side).rotateZ((float) Math.toRadians(m.s("rz").num) * side));
        ps.translate(-px, -py, -pz);
        float[] r = dev.mog.client.core.Sky.swing(hand == InteractionHand.MAIN_HAND ? c : 0);
        if (r != null) { float rad = (float) Math.toRadians(r[1]) * side; var q = new org.joml.Quaternionf(); if (r[0] == 0) q.rotateX(rad); else if (r[0] == 1) q.rotateY(rad); else q.rotateZ(rad); ps.mulPose(q); }
    }
    @Inject(remap = false, method = "submitArmWithItem", at = @At("RETURN"), require = 0)
    private void mog$handOut(AbstractClientPlayer p, float a, float b, InteractionHand hand, float c, ItemStack st, float d, PoseStack ps, SubmitNodeCollector out, int light, CallbackInfo ci) {
        ps.popPose();
    }
    /** Motion Blur: рука не отстаёт от камеры при повороте — иначе прошлый кадр рисует второй меч рядом. */
    @Inject(remap = false, method = "submitHandsWithItems", at = @At("HEAD"), require = 0)
    private void mog$noLag(float pt, PoseStack ps, SubmitNodeCollector out, net.minecraft.client.player.LocalPlayer p, int light, CallbackInfo ci) {
        if (!Modules.on("motion_blur") || p == null) return;
        p.xBob = p.xBobO = p.getXRot(); p.yBob = p.yBobO = p.getYRot();
    }
}
