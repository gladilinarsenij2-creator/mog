package dev.mog.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.mog.client.core.Modules;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Без огня на весь экран. */
@Mixin(value = ScreenEffectRenderer.class, remap = false)
public class FireMixin {
    @Inject(remap = false, method = "submitFire", at = @At("HEAD"), cancellable = true, require = 0)
    private static void mog$noFire(PoseStack ps, SubmitNodeCollector c, TextureAtlasSprite s, CallbackInfo ci) {
        if (Modules.on("render_tweaks") && Modules.get("render_tweaks").s("fire").bool) ci.cancel();
    }
}
