package dev.mog.client;

import net.minecraft.class_332;

/** Небольшие помощники для рисования: скруглённые плашки и пиксельная корона. */
public final class Ui {
    public static final int PURPLE = 0xFF8B3FF0;
    public static final int PURPLE_LIGHT = 0xFFB56CFF;

    private Ui() {}

    /** Прямоугольник со скруглёнными углами (радиус 2 пикселя). */
    public static void round(class_332 g, int x, int y, int w, int h, int color) {
        int sc = Math.max(1, (int) net.minecraft.class_310.method_1551().method_22683().method_4495());
        int W = w * sc, H = h * sc;
        int r = Math.min(dev.mog.client.core.RoundRect.radius * sc, Math.min(W, H) / 2);
        r = Math.max(2, Math.min(32, r & ~1));
        if (W < 4 || H < 4) { g.method_25294(x, y, x + w, y + h, color); return; }
        // быстро: 4 гладких угла-текстуры + 3 прямоугольника
        var m = g.method_51448(); m.pushMatrix(); m.translate(x, y); m.scale(1f / sc, 1f / sc);
        var id = net.minecraft.class_2960.method_60655("moglauncher", "textures/gui/round/r" + r + ".png");
        var P = net.minecraft.class_10799.field_56883;
        int t = 2 * r;
        g.method_25294(r, 0, W - r, H, color); g.method_25294(0, r, r, H - r, color); g.method_25294(W - r, r, W, H - r, color);
        g.method_25293(P, id, 0, 0, 0, 0, r, r, r, r, t, t, color);
        g.method_25293(P, id, W - r, 0, r, 0, r, r, r, r, t, t, color);
        g.method_25293(P, id, 0, H - r, 0, r, r, r, r, r, t, t, color);
        g.method_25293(P, id, W - r, H - r, r, r, r, r, r, r, t, t, color);
        m.popMatrix();
    }
    private static final String[] CROWN = {
        "...w...",
        "..wpw..",
        "w.pPp.w",
        "pwPPPwp",
        "pPPPPPp",
        "ppypypp",
        "ddddddd"
    };

    /** Корона MogLauncher. s — размер одного «пикселя». */
    public static void crown(class_332 g, int x, int y, int s) {
        g.method_25302(net.minecraft.class_10799.field_56883, net.minecraft.class_2960.method_60655("moglauncher", "textures/gui/logo.png"), x, y, 0, 0, 7 * s, 7 * s, 64, 64, 64, 64); if (true) return;
        for (int r = 0; r < CROWN.length; r++) {
            for (int c = 0; c < CROWN[r].length(); c++) {
                int col;
                switch (CROWN[r].charAt(c)) {
                    case 'w': col = 0xFFF3E8FF; break;
                    case 'p': col = 0xFFA855F7; break;
                    case 'P': col = 0xFFC084FC; break;
                    case 'y': col = 0xFFFDE047; break;
                    case 'd': col = 0xFF6D28D9; break;
                    default: continue;
                }
                g.method_25294(x + c * s, y + r * s, x + c * s + s, y + r * s + s, col);
            }
        }
    }
}
