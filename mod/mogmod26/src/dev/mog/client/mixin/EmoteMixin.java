package dev.mog.client.mixin;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Анимации (M): поза рук/ног своего персонажа. */
@Mixin(value = net.minecraft.client.model.player.PlayerModel.class, remap = false)
public class EmoteMixin {
    private static boolean mog$logged; private static int mog$calls;
    @Inject(remap = false, method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V", at = @At("RETURN"), require = 0)
    private void mog$emote(AvatarRenderState st, CallbackInfo ci) {
        try {
            if (mog$calls++ < 3) System.out.println("[MOG] setupAnim id=" + st.id + " me=" + dev.mog.client.core.Mc.playerId() + " pose=" + (dev.mog.client.core.Emotes.pose() != null));
            if (!(st instanceof AvatarRenderState a) || a.id != dev.mog.client.core.Mc.playerId()) return;
            float[] p = dev.mog.client.core.Emotes.pose();
            if (p == null) return;
            HumanoidModel<?> m = (HumanoidModel<?>) (Object) this;
            if (!mog$logged) { mog$logged = true; System.out.println("[MOG] анимация применена"); }
            m.rightArm.xRot = p[0]; m.rightArm.zRot = p[1]; m.rightArm.yRot = 0;
            m.leftArm.xRot = p[2]; m.leftArm.zRot = p[3]; m.leftArm.yRot = 0;
            m.rightLeg.xRot = p[4]; m.leftLeg.xRot = p[5];
            m.head.xRot += p[7];
            if (p[6] != 0) { float d = p[6] * 16; m.body.y += d; m.head.y += d; m.rightArm.y += d; m.leftArm.y += d; }
        } catch (Throwable ignored) {}
    }
}
