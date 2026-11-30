package dev.mog.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.mog.client.core.SkinShare;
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

/** Свой скин из редактора: модель игрока рисуется ещё раз с нашим скином, чуть больше — поверх обычного. */
public class MogSkinLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    public MogSkinLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) { super(parent); }

    @Override
    public void submit(PoseStack ps, SubmitNodeCollector out, int light, AvatarRenderState st, float yRot, float xRot) {
        if (st.isInvisible) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        Entity e = mc.level.getEntity(st.id);
        if (!(e instanceof Player p)) return;
        Object tex = SkinShare.textureFor(p.getScoreboardName());
        if (!(tex instanceof Identifier id)) return;
        ps.pushPose();
        ps.translate(0, 0.75f, 0); ps.scale(1.006f, 1.006f, 1.006f); ps.translate(0, -0.75f, 0);
        out.submitModel(getParentModel(), st, ps, RenderTypes.entityTranslucent(id), light, OverlayTexture.NO_OVERLAY, -1, null);
        ps.popPose();
    }
}
