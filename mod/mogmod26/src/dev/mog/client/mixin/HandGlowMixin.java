package dev.mog.client.mixin;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** «Подсветка в руках»: светящийся ободок по форме меча и предмета в левой руке. */
@Mixin(value = ItemInHandRenderer.class, remap = false)
public class HandGlowMixin {
    private static final Map<String, byte[]> MOG_RINGS = new HashMap<>();
    private static int mogVer = -1;

    @ModifyVariable(method = "renderItem", at = @At("HEAD"), argsOnly = true, require = 0)
    private SubmitNodeCollector mog$glow(SubmitNodeCollector c) {
        if (!dev.mog.client.core.Modules.on("hand_glow") || c == null) return c;
        final SubmitNodeCollector real = c;
        return (SubmitNodeCollector) java.lang.reflect.Proxy.newProxyInstance(SubmitNodeCollector.class.getClassLoader(), new Class<?>[] { SubmitNodeCollector.class }, (p, m, a) -> {
            if (m.getName().equals("submitItem") && a != null && a.length == 8 && a[1] != null && a[6] instanceof List<?> qs && !qs.isEmpty()) {
                String ctx = a[1].toString().toLowerCase();
                int col = dev.mog.client.core.Features.handGlowColor(ctx.contains("right") ? 0 : 1);
                if (col != 0 && mog$flat(qs)) try { mog$ring(real, (PoseStack) a[0], (BakedQuad) qs.get(0), col); } catch (Throwable ignored) {}
            }
            try { return m.invoke(real, a); } catch (java.lang.reflect.InvocationTargetException e) { throw e.getCause(); }
        });
    }

    /** Обычный плоский предмет (из картинки 16×16)? У серверных 3D-моделей подсветку не рисуем — иначе куски. */
    private static boolean mog$flat(List<?> qs) {
        try {
            if (qs.size() > 600) return false;
            for (Object o : qs) { BakedQuad q = (BakedQuad) o; for (int i = 0; i < 4; i++) { var v = q.position(i); if (v.z() < 7f / 16 - 0.01f || v.z() > 9f / 16 + 0.01f || v.x() < -0.01f || v.x() > 1.01f || v.y() < -0.01f || v.y() > 1.01f) return false; } }
            return true;
        } catch (Throwable e) { return false; }
    }

    /** Ободок: пиксели на расстоянии 1–2 от формы предмета (0 — пусто, 1 — ближний, 2 — дальний). */
    private static byte[] mog$mask(BakedQuad q) throws Exception {
        if (mogVer != dev.mog.client.core.Skins.version) { MOG_RINGS.clear(); mogVer = dev.mog.client.core.Skins.version; }
        var sp = q.materialInfo().sprite(); String name = sp.contents().name().toString();
        byte[] r = MOG_RINGS.get(name); if (r != null) return r;
        boolean[] solid = new boolean[256];
        int[] art = dev.mog.client.core.Skins.artFor(name);
        if (art != null) for (int i = 0; i < 256; i++) solid[i] = (art[i] >>> 24) > 40;
        else {
            var c = sp.contents(); NativeImage img = null;
            for (Class<?> k = c.getClass(); k != null && img == null; k = k.getSuperclass())
                for (var f : k.getDeclaredFields()) if (f.getType() == NativeImage.class) { f.setAccessible(true); img = (NativeImage) f.get(c); break; }
            if (img == null) return new byte[256];
            int w = c.width(), h = c.height();
            for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) solid[y * 16 + x] = (img.getPixel(x * w / 16, y * h / 16) >>> 24) > 40;
        }
        r = new byte[256];
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            if (solid[y * 16 + x]) continue;
            int best = 9;
            for (int dy = -2; dy <= 2; dy++) for (int dx = -2; dx <= 2; dx++) {
                int xx = x + dx, yy = y + dy; if (xx < 0 || yy < 0 || xx > 15 || yy > 15 || !solid[yy * 16 + xx]) continue;
                int d = Math.abs(dx) + Math.abs(dy) <= 1 ? 1 : Math.max(Math.abs(dx), Math.abs(dy)) <= 1 ? 2 : 3;
                best = Math.min(best, d);
            }
            r[y * 16 + x] = (byte) (best <= 3 ? best : 0);
        }
        MOG_RINGS.put(name, r); return r;
    }

    private static void mog$ring(SubmitNodeCollector out, PoseStack ps, BakedQuad q, int col) throws Exception {
        byte[] mask = mog$mask(q);
        int rgb = col & 0xFFFFFF;
        // снимок положения руки прямо сейчас: игра рисует позже, а стек к тому моменту уже сброшен (из-за этого ободок уезжал)
        PoseStack snap = new PoseStack(); snap.last().set(ps.last());
        out.submitCustomGeometry(snap, RenderTypes.lightning(), (pose, v) -> {
            float z = 0.5f;
            var m = dev.mog.client.core.Modules.get("hand_glow");
            int thick = m.s("width").mode; float br = (float) (m.s("bright").num / 100.0);
            for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
                int d = mask[y * 16 + x]; if (d == 0) continue;
                int a = d == 1 ? 235 : d == 2 ? (thick >= 1 ? 170 : 120) : (thick >= 1 ? 70 : 0);
                a = Math.round(a * br); if (a <= 0) continue;
                int c = a << 24 | rgb;
                float x0 = x / 16f, x1 = (x + 1) / 16f, y0 = 1 - (y + 1) / 16f, y1 = 1 - y / 16f;
                v.addVertex(pose, x0, y0, z).setColor(c); v.addVertex(pose, x1, y0, z).setColor(c); v.addVertex(pose, x1, y1, z).setColor(c); v.addVertex(pose, x0, y1, z).setColor(c);
                v.addVertex(pose, x0, y1, z).setColor(c); v.addVertex(pose, x1, y1, z).setColor(c); v.addVertex(pose, x1, y0, z).setColor(c); v.addVertex(pose, x0, y0, z).setColor(c);
            }
        });
    }
}
