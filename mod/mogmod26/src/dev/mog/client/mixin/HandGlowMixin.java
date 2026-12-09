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
                int col = dev.mog.client.core.Features.handGlowColor(ctx.contains("right") ? 0 : 1);
                if (col != 0 && mog$flat(qs)) try {
                    List<BakedQuad> ring = mog$ring(qs, tl.length);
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

    private static net.minecraft.client.renderer.texture.TextureAtlasSprite mogWhite;
    /** Клетки контура берём прямо из боковых граней предмета: за каждой гранью — пустая клетка снаружи формы. */
    private static boolean[] mog$edges(List<?> qs) {
        boolean[] ring = new boolean[18 * 18], solid = new boolean[18 * 18]; // с запасом в 1 клетку по краям
        for (Object o : qs) {
            BakedQuad q = (BakedQuad) o; var dir = q.direction();
            if (dir == net.minecraft.core.Direction.NORTH || dir == net.minecraft.core.Direction.SOUTH) continue;
            float x0 = 9, x1 = -9, y0 = 9, y1 = -9;
            for (int i = 0; i < 4; i++) { var v = q.position(i); x0 = Math.min(x0, v.x()); x1 = Math.max(x1, v.x()); y0 = Math.min(y0, v.y()); y1 = Math.max(y1, v.y()); }
            int cx0 = Math.round(x0 * 16), cx1 = Math.round(x1 * 16), cy0 = Math.round(y0 * 16), cy1 = Math.round(y1 * 16);
            switch (dir) {
                case UP -> { for (int c = cx0; c < Math.max(cx1, cx0 + 1); c++) { mog$set(ring, c, cy0); mog$set(solid, c, cy0 - 1); } }
                case DOWN -> { for (int c = cx0; c < Math.max(cx1, cx0 + 1); c++) { mog$set(ring, c, cy0 - 1); mog$set(solid, c, cy0); } }
                case EAST -> { for (int r = cy0; r < Math.max(cy1, cy0 + 1); r++) { mog$set(ring, cx0, r); mog$set(solid, cx0 - 1, r); } }
                case WEST -> { for (int r = cy0; r < Math.max(cy1, cy0 + 1); r++) { mog$set(ring, cx0 - 1, r); mog$set(solid, cx0, r); } }
                default -> {}
            }
        }
        // уголки: на лесенках (диагональ клинка) клетки контура касаются только углами — заполняем угол, чтобы линия была сплошной и ровной
        boolean[] add = new boolean[18 * 18];
        for (int r = 0; r < 18; r++) for (int c = 0; c < 18; c++) {
            int i = r * 18 + c; if (ring[i] || solid[i]) continue;
            boolean L = c > 0 && ring[i - 1], R = c < 17 && ring[i + 1], D = r > 0 && ring[i - 18], U = r < 17 && ring[i + 18];
            if ((L || R) && (U || D)) add[i] = true;
        }
        for (int i = 0; i < add.length; i++) if (add[i]) ring[i] = true;
        for (int i = 0; i < ring.length; i++) if (solid[i]) ring[i] = false;
        return ring;
    }
    private static void mog$set(boolean[] r, int c, int row) { if (c >= -1 && c <= 16 && row >= -1 && row <= 16) r[(row + 1) * 18 + c + 1] = true; }

    private static List<BakedQuad> mog$ring(List<?> qs, int tint) throws Exception {
        boolean[] ring = mog$edges(qs);
        BakedQuad q = (BakedQuad) qs.get(0);
        List<BakedQuad> out = new ArrayList<>();
        if (mogWhite == null)
            mogWhite = net.minecraft.client.Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(net.minecraft.data.AtlasIds.ITEMS).getSprite(net.minecraft.resources.Identifier.fromNamespaceAndPath("moglauncher", "item/mog_white"));
        var w = mogWhite;
        if (w == null || w.contents().name().getPath().contains("missing")) return out;
        var mi0 = q.materialInfo();
        var mi = new BakedQuad.MaterialInfo(w, mi0.layer(), mi0.itemRenderType(), tint, false, 15);
        long uv = net.minecraft.client.model.geom.builders.UVPair.pack((w.getU0() + w.getU1()) / 2, (w.getV0() + w.getV1()) / 2);
        float zf = 8.6f / 16, zb = 7.4f / 16;
        for (int row = -1; row <= 16; row++) for (int x = -1; x <= 16; x++) {
            if (!ring[(row + 1) * 18 + x + 1]) continue;
            float x0 = x / 16f, x1 = (x + 1) / 16f, y0 = row / 16f, y1 = (row + 1) / 16f;
            var a = new org.joml.Vector3f(x0, y1, zf); var b = new org.joml.Vector3f(x0, y0, zf); var c = new org.joml.Vector3f(x1, y0, zf); var d = new org.joml.Vector3f(x1, y1, zf);
            out.add(new BakedQuad(a, b, c, d, uv, uv, uv, uv, net.minecraft.core.Direction.SOUTH, mi));
            var a2 = new org.joml.Vector3f(x1, y1, zb); var b2 = new org.joml.Vector3f(x1, y0, zb); var c2 = new org.joml.Vector3f(x0, y0, zb); var d2 = new org.joml.Vector3f(x0, y1, zb);
            out.add(new BakedQuad(a2, b2, c2, d2, uv, uv, uv, uv, net.minecraft.core.Direction.NORTH, mi));
        }
        return out;
    }
}
