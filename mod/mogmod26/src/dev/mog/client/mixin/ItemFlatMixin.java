package dev.mog.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.ItemEntityRenderer;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.RandomSource;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Выкинутые предметы лежат на земле плашмя и не крутятся/не прыгают. */
@Mixin(value = ItemEntityRenderer.class, remap = false)
public class ItemFlatMixin {
    private static final RandomSource MOG_RND = RandomSource.create();
    @Inject(remap = false, method = "submit(Lnet/minecraft/client/renderer/entity/state/ItemEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V", at = @At("HEAD"), cancellable = true, require = 0)
    private void mog$flat(ItemEntityRenderState s, PoseStack ps, SubmitNodeCollector c, CameraRenderState cam, CallbackInfo ci) {
        if (!dev.mog.client.core.Modules.on("flat_items")) return;
        try {
            if (s.item.isEmpty()) return;
            var bb = s.item.getModelBoundingBox();
            boolean flat = bb.maxZ - bb.minZ < 0.2;
            ps.pushPose();
            ps.mulPose(new Quaternionf().rotationY(s.bobOffset));
            if (flat) {
                ps.translate(0, (float) (bb.maxZ - bb.minZ) / 2 + 0.01f, 0);
                ps.mulPose(new Quaternionf().rotationX((float) (Math.PI / 2)));
            } else {
                ps.translate(0, (float) -bb.minY + 0.001f, 0);
            }
            ItemEntityRenderer.submitMultipleFromCount(ps, c, s.lightCoords, s, MOG_RND, bb);
            ps.popPose();
            ci.cancel();
        } catch (Throwable ignored) {}
    }
}
