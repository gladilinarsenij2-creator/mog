package dev.mog.client.mixin;

import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** «Подсветка в руках»: контур вокруг меча и предмета в левой руке. */
@Mixin(value = ItemInHandRenderer.class, remap = false)
public class HandGlowMixin {
    @ModifyVariable(method = "renderItem", at = @At("HEAD"), argsOnly = true, require = 0)
    private SubmitNodeCollector mog$glow(SubmitNodeCollector c) {
        if (!dev.mog.client.core.Modules.on("hand_glow") || c == null) return c;
        final SubmitNodeCollector real = c;
        return (SubmitNodeCollector) java.lang.reflect.Proxy.newProxyInstance(SubmitNodeCollector.class.getClassLoader(), new Class<?>[] { SubmitNodeCollector.class }, (p, m, a) -> {
            if (m.getName().equals("submitItem") && a != null && a.length == 8 && a[1] != null) {
                String ctx = a[1].toString().toLowerCase();
                int col = dev.mog.client.core.Features.handGlowColor(ctx.contains("right") ? 0 : 1);
                if (col != 0) a[4] = col;
            }
            try { return m.invoke(real, a); } catch (java.lang.reflect.InvocationTargetException e) { throw e.getCause(); }
        });
    }
}
