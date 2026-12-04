package dev.mog.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.mog.client.core.Models;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/** 3D-косметика из Blender как слой модели игрока: двигается вместе с головой и телом. */
public class MogCosmeticLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    private static final Identifier WHITE = Identifier.fromNamespaceAndPath("moglauncher", "textures/misc/white.png");
    public MogCosmeticLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) { super(parent); }

    @Override
    public void submit(PoseStack ps, SubmitNodeCollector out, int light, AvatarRenderState st, float yRot, float xRot) {
        if (st.isInvisible) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        Entity e = mc.level.getEntity(st.id);
        if (!(e instanceof Player p)) return;
        String[] cs = MogCosmetics.of(p.getScoreboardName());
        if (cs == null) return;
        double t = st.ageInTicks / 20.0;
        boolean moving = st.walkAnimationSpeed > 0.1f;
        String hat = cs.length > 1 ? cs[1] : "none", back = cs.length > 2 ? cs[2] : "none";
        if (!hat.equals("none")) draw(ps, out, light, hat, t, moving, true);
        if (!back.equals("none")) {
            boolean glide = p.isFallFlying();
            if (back.contains("wings")) {
                double open = dev.mog.client.core.WingState.open(st.id, glide || moving || !p.onGround());
                drawWings(ps, out, light, back, t, moving, open, glide);
            } else if (!glide) draw(ps, out, light, back, t, moving, false);
        }
        String neck = cs.length > 3 ? cs[3] : "none", pet = cs.length > 4 ? cs[4] : "none";
        if (!neck.equals("none")) draw(ps, out, light, neck, t, moving, false);
        if (!pet.equals("none")) draw(ps, out, light, pet, t, false, false);
    }

    private void drawWings(PoseStack ps, SubmitNodeCollector out, int light, String id, double t, boolean moving, double open, boolean glide) {
        ps.pushPose();
        getParentModel().body.translateAndRotate(ps);
        out.submitCustomGeometry(ps, RenderTypes.entityCutout(WHITE, true), (pose, v) ->
            Models.local(id, t, moving, open, glide, (q, col) -> {
                for (int k = 0; k < 4; k++)
                    v.addVertex(pose, q[k * 3], q[k * 3 + 1], q[k * 3 + 2]).setColor(col[k]).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, -1, 0);
            }));
        ps.popPose();
    }

    private void draw(PoseStack ps, SubmitNodeCollector out, int light, String id, double t, boolean moving, boolean head) {
        ps.pushPose();
        (head ? getParentModel().head : getParentModel().body).translateAndRotate(ps);
        out.submitCustomGeometry(ps, RenderTypes.entityCutout(WHITE, true), (pose, v) ->
            Models.local(id, t, moving, (q, col) -> {
                for (int k = 0; k < 4; k++)
                    v.addVertex(pose, q[k * 3], q[k * 3 + 1], q[k * 3 + 2]).setColor(col[k]).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, -1, 0);
            }));
        ps.popPose();
    }
}
