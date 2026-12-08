package dev.mog.client.mixin;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * «Подсветка меча и тотема»: контур по форме предмета в руке выбранным цветом.
 * Контур — это часть самого предмета (те же квадраты, что и у меча), поэтому он всегда точно на месте и поворачивается вместе с рукой.
 */
@Mixin(value = ItemInHandRenderer.class, remap = false)
public class HandGlowMixin {
    private static final Map<String, byte[]> MOG_RINGS = new HashMap<>();
    private static int mogVer = -1;

    @ModifyVariable(method = "renderItem", at = @At("HEAD"), argsOnly = true, require = 0)
    private SubmitNodeCollector mog$glow(SubmitNodeCollector c) {
        if (!dev.mog.client.core.Modules.on("hand_glow") || c == null) return c;
        final SubmitNodeCollector real = c;
        return (SubmitNodeCollector) java.lang.reflect.Proxy.newProxyInstance(SubmitNodeCollector.class.getClassLoader(), new Class<?>[] { SubmitNodeCollector.class }, (p, m, a) -> {
            if (m.getName().equals("submitItem") && a != null && a.length == 8 && a[1] != null && a[5] instanceof int[] tl && a[6] instanceof List<?> qs && !qs.isEmpty()) {
                String ctx = a[1].toString().toLowerCase();
                try { var ps = (com.mojang.blaze3d.vertex.PoseStack) a[0]; var mm = ps.last().pose(); dev.mog.client.core.Features.dbg = (dev.mog.client.core.Features.dbg.length() > 600 ? "" : dev.mog.client.core.Features.dbg) + ctx + " n=" + qs.size() + " t=" + String.format("%.2f,%.2f,%.2f s=%.2f", mm.m30(), mm.m31(), mm.m32(), mm.m00()) + " | "; } catch (Throwable ignored) {}
                int col = dev.mog.client.core.Features.handGlowColor(ctx.contains("right") ? 0 : 1);
                if (col != 0 && mog$flat(qs)) try {
                    List<BakedQuad> ring = mog$ring((BakedQuad) qs.get(0), tl.length);
                    if (!ring.isEmpty()) {
                        int[] nt = java.util.Arrays.copyOf(tl, tl.length + 1); nt[tl.length] = col;
                        List<BakedQuad> all = new ArrayList<>(qs.size() + ring.size());
                        for (Object o : qs) all.add((BakedQuad) o);
                        all.addAll(ring);
                        a[5] = nt; a[6] = all;
                    }
                } catch (Throwable ignored) {}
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

    /** Контур: пустые клетки 16×16, которые касаются формы предмета (1 — контур). */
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
            boolean near = false;
            for (int dy = -1; dy <= 1 && !near; dy++) for (int dx = -1; dx <= 1; dx++) {
                int xx = x + dx, yy = y + dy; if (xx < 0 || yy < 0 || xx > 15 || yy > 15) continue;
                if (solid[yy * 16 + xx]) { near = true; break; }
            }
            r[y * 16 + x] = (byte) (near ? 1 : 0);
        }
        MOG_RINGS.put(name, r); return r;
    }

    private static net.minecraft.client.renderer.texture.TextureAtlasSprite mogWhite;
    private static List<BakedQuad> mog$ring(BakedQuad q, int tint) throws Exception {
        byte[] mask = mog$mask(q);
        List<BakedQuad> out = new ArrayList<>();
        if (mogWhite == null || mogVer != dev.mog.client.core.Skins.version)
            mogWhite = net.minecraft.client.Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(net.minecraft.data.AtlasIds.ITEMS).getSprite(net.minecraft.resources.Identifier.fromNamespaceAndPath("moglauncher", "item/mog_white"));
        var w = mogWhite;
        if (w == null || w.contents().name().getPath().contains("missing")) return out;
        var mi0 = q.materialInfo();
        var mi = new BakedQuad.MaterialInfo(w, mi0.layer(), mi0.itemRenderType(), tint, false, 15);
        long uv = net.minecraft.client.model.geom.builders.UVPair.pack((w.getU0() + w.getU1()) / 2, (w.getV0() + w.getV1()) / 2);
        float zf = 8.6f / 16, zb = 7.4f / 16;
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            if (mask[y * 16 + x] == 0) continue;
            float x0 = x / 16f, x1 = (x + 1) / 16f, y0 = 1 - (y + 1) / 16f, y1 = 1 - y / 16f;
            var a = new org.joml.Vector3f(x0, y1, zf); var b = new org.joml.Vector3f(x0, y0, zf); var c = new org.joml.Vector3f(x1, y0, zf); var d = new org.joml.Vector3f(x1, y1, zf);
            out.add(new BakedQuad(a, b, c, d, uv, uv, uv, uv, net.minecraft.core.Direction.SOUTH, mi));
            var a2 = new org.joml.Vector3f(x1, y1, zb); var b2 = new org.joml.Vector3f(x1, y0, zb); var c2 = new org.joml.Vector3f(x0, y0, zb); var d2 = new org.joml.Vector3f(x0, y1, zb);
            out.add(new BakedQuad(a2, b2, c2, d2, uv, uv, uv, uv, net.minecraft.core.Direction.NORTH, mi));
        }
        return out;
    }
}
