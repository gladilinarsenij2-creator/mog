package dev.mog.client.core;

import java.awt.Font;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Чёткий гладкий текст: строка рисуется шрифтом Inter прямо в экранных пикселях (как в Figma),
 * а не растягивается из шрифта Minecraft. Готовые строки кэшируются текстурами.
 */
public final class SmoothText {
    private SmoothText() {}
    private static Font regular, bold;
    private static float emRatio = 1f, ascRatio = 0.8f; // em = SIZE / emRatio; базовая линия = asc * em
    private static final float SIZE = 8.5f;              // как в шрифте ui.json
    private static boolean broken;
    private record Key(String s, boolean b, int px100) {}
    private static final class Tex { Object id; int w, h; float adv; }
    private static final Map<Key, Tex> CACHE = new LinkedHashMap<>(256, 0.75f, true);
    private static final Map<Key, Float> WIDTHS = new LinkedHashMap<>(512, 0.75f, true);
    private static final BufferedImage SCRATCH = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
    private static int frameNew; private static long frameAt;

    public static boolean on() { return !broken && Modules.on("smooth_text"); }

    private static boolean init() {
        if (regular != null) return true;
        if (broken) return false;
        try {
            regular = load("/assets/moglauncher/font/inter-medium.ttf");
            bold = load("/assets/moglauncher/font/inter-semibold.ttf");
            var g = SCRATCH.createGraphics();
            var lm = regular.deriveFont(100f).getLineMetrics("Ag", g.getFontRenderContext());
            emRatio = (lm.getAscent() + lm.getDescent()) / 100f; ascRatio = lm.getAscent() / 100f;
            g.dispose();
            return true;
        } catch (Throwable e) { broken = true; System.out.println("[MOG] smooth text off: " + e); return false; }
    }
    private static Font load(String res) throws Exception {
        try (var in = SmoothText.class.getResourceAsStream(res)) { return Font.createFont(Font.TRUETYPE_FONT, in); }
    }
    /** Можно ли нарисовать строку своим шрифтом (без кодов §, и все символы есть в Inter). */
    private static boolean fits(String s, boolean b) {
        if (s == null || s.isEmpty() || s.indexOf('§') >= 0 || !init()) return false;
        return (b ? bold : regular).canDisplayUpTo(s) == -1;
    }
    public static float em() { init(); return SIZE / emRatio; }

    /** Ширина строки в единицах интерфейса (null — не умеем, рисует Minecraft). */
    public static Float width(String s, boolean b) {
        if (!on() || !fits(s, b)) return null;
        Key k = new Key(s, b, 0);
        Float w = WIDTHS.get(k);
        if (w == null) {
            var g = SCRATCH.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
            w = (float) (b ? bold : regular).deriveFont(em() * 8f).getStringBounds(s, g.getFontRenderContext()).getWidth() / 8f;
            g.dispose();
            WIDTHS.put(k, w);
            if (WIDTHS.size() > 3000) { var it = WIDTHS.keySet().iterator(); for (int i = 0; i < 500 && it.hasNext(); i++) { it.next(); it.remove(); } }
        }
        return w;
    }

    /** Нарисовать строку. false — не получилось, пусть рисует Minecraft. */
    public static boolean draw(Gx g, String s, float x, float y, int color, boolean b, boolean shadow) {
        if (!on() || !fits(s, b)) return false;
        if ((color >>> 24) == 0) color |= 0xFF000000;
        try {
            float px = g.pxScale(); if (px <= 0.1f || px > 16f) return false;
            int p100 = Math.round(px * 4) * 25; px = p100 / 100f;
            // мелкий текст рисуем в двойном размере и плавно уменьшаем — буквы стоят ровно, без «дырок» между ними
            if (px < 2f) { px *= 2f; p100 *= 2; }
            Key k = new Key(s, b, p100);
            Tex t = CACHE.get(k);
            if (t == null) {
                long now = System.nanoTime();
                if (now - frameAt > 8_000_000L) { frameAt = now; frameNew = 0; }
                if (frameNew > 40) return false; // слишком много новых строк за кадр — дорисуем дальше
                frameNew++;
                t = render(g, s, b, px, k);
                if (t == null) return false;
                CACHE.put(k, t);
                if (CACHE.size() > 700) {
                    var it = CACHE.entrySet().iterator();
                    for (int i = 0; i < 150 && it.hasNext(); i++) { var e = it.next(); try { g.texRelease(e.getValue().id); } catch (Throwable ignored) {} it.remove(); }
                }
            }
            float pad = 2f / px;
            if (shadow) g.texBlit(t.id, x - pad + 0.6f, y - pad + 0.6f, t.w, t.h, px, ((int) ((color >>> 24) * 0.55f) << 24));
            g.texBlit(t.id, x - pad, y - pad, t.w, t.h, px, color);
            return true;
        } catch (Throwable e) { broken = true; System.out.println("[MOG] smooth text off: " + e); return false; }
    }

    private static int seq;
    private static Tex render(Gx gx, String s, boolean b, float px, Key k) throws Exception {
        Font f = (b ? bold : regular).deriveFont(em() * px);
        var g0 = SCRATCH.createGraphics();
        g0.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        double adv = f.getStringBounds(s, g0.getFontRenderContext()).getWidth();
        g0.dispose();
        int pad = 2;
        int w = (int) Math.ceil(adv) + pad * 2 + 1, h = (int) Math.ceil(9 * px) + pad * 2 + 1;
        if (w > 4096) return null;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        var g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setFont(f); g.setColor(java.awt.Color.WHITE);
        float base = pad + (0.5f + ascRatio * em()) * px;
        g.drawString(s, (float) pad, base);
        g.dispose();
        var bo = new java.io.ByteArrayOutputStream(w * h / 4 + 64);
        javax.imageio.ImageIO.write(img, "png", bo);
        Tex t = new Tex();
        t.id = gx.texPng("txt" + Integer.toHexString(++seq), bo.toByteArray());
        if (t.id == null) return null;
        t.w = w; t.h = h; t.adv = (float) adv / px;
        return t;
    }
}
