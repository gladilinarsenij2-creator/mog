package dev.mog.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class Ui {
    private Ui() {}
    public static void round(GuiGraphicsExtractor g, int x, int y, int w, int h, int color) {
        int sc = Math.max(1, (int) net.minecraft.client.Minecraft.getInstance().getWindow().getGuiScale());
        int W = w * sc, H = h * sc;
        int r = Math.min(dev.mog.client.core.RoundRect.radius * sc, Math.min(W, H) / 2);
        r = Math.max(2, Math.min(32, r & ~1));
        if (W < 4 || H < 4) { g.fill(x, y, x + w, y + h, color); return; }
        // быстро: 4 гладких угла-текстуры + 3 прямоугольника (раньше было ~200 мелких заливок на плашку)
        var m = g.pose(); m.pushMatrix(); m.translate(x, y); m.scale(1f / sc, 1f / sc);
        var id = net.minecraft.resources.Identifier.fromNamespaceAndPath("moglauncher", "textures/gui/round/r" + r + ".png");
        var P = net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED;
        int t = 2 * r;
        g.fill(r, 0, W - r, H, color); g.fill(0, r, r, H - r, color); g.fill(W - r, r, W, H - r, color);
        g.blit(P, id, 0, 0, 0, 0, r, r, r, r, t, t, color);
        g.blit(P, id, W - r, 0, r, 0, r, r, r, r, t, t, color);
        g.blit(P, id, 0, H - r, 0, r, r, r, r, r, t, t, color);
        g.blit(P, id, W - r, H - r, r, r, r, r, r, r, t, t, color);
        m.popMatrix();
    }
    private static final String[] CROWN = { "...w...", "..wpw..", "w.pPp.w", "pwPPPwp", "pPPPPPp", "ppypypp", "ddddddd" };
    public static void crown(GuiGraphicsExtractor g, int x, int y, int s) {
        g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, net.minecraft.resources.Identifier.fromNamespaceAndPath("moglauncher", "textures/gui/logo.png"), x, y, 0, 0, 7 * s, 7 * s, 64, 64, 64, 64); if (true) return;
        for (int r = 0; r < CROWN.length; r++) for (int c = 0; c < CROWN[r].length(); c++) {
            int col;
            switch (CROWN[r].charAt(c)) {
                case 'w': col = 0xFFF3E8FF; break; case 'p': col = 0xFFA855F7; break; case 'P': col = 0xFFC084FC; break;
                case 'y': col = 0xFFFDE047; break; case 'd': col = 0xFF6D28D9; break; default: continue;
            }
            g.fill(x + c * s, y + r * s, x + c * s + s, y + r * s + s, col);
        }
    }
}
