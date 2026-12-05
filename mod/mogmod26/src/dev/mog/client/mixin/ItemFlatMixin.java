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
    private static final java.util.Map<Object, Boolean> MOG_GROUND = java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());
    @Inject(remap = false, method = "extractRenderState(Lnet/minecraft/world/entity/item/ItemEntity;Lnet/minecraft/client/renderer/entity/state/ItemEntityRenderState;F)V", at = @At("TAIL"), require = 0)
    private void mog$extract(net.minecraft.world.entity.item.ItemEntity e, ItemEntityRenderState s, float pt, CallbackInfo ci) { try { MOG_GROUND.put(s, ((net.minecraft.world.entity.item.ItemEntity) e).onGround()); } catch (Throwable ignored) {} }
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
            var mm = dev.mog.client.core.Modules.get("flat_items");
            boolean air = mm.s("mode").mode == 0 && !Boolean.TRUE.equals(MOG_GROUND.get(s));
            if (air) { // кувыркается в полёте
                float sp = (float) mm.s("spin").num, a = s.ageInTicks * 0.32f * sp;
                ps.translate(0, 0.12f, 0);
                ps.mulPose(new Quaternionf().rotationX(a).rotateZ(a * 0.6f));
            } else if (flat) {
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
