package dev.mog.client.core;

/** Красивая метка в мире: табличка со скруглением, гладкий шрифт, точка-пин. Мельче при «Размер HUD». */
public final class MarkerDraw {
    private MarkerDraw() {}
    private static final int BG = 0xE6141220, SUB = 0xFFA79FBF;

    /** px,py — экранная точка; off — метка за краем экрана (рисуем компактно). */
    public static void draw(Gx g, int px, int py, String label, int dist, int color, boolean off, boolean event, String kind) {
        float k = (float) Math.max(0.6, Modules.hudScale());
        g.push(k);
        int x = Math.round(px / k), y = Math.round(py / k);
        String d = dist >= 1000 ? String.format("%.1f км", dist / 1000.0) : dist + " м";
        // пин: кольцо + точка
        g.round(x - 4, y - 4, 8, 8, 0xC0000000);
        g.round(x - 3, y - 3, 6, 6, color);
        g.round(x - 1, y - 1, 2, 2, 0xFFFFFFFF);
        if (event && !off && FigmaUi.plate("marker/event") != null) {
            // метка события из Figma: сундук, у которого то и дело приоткрывается крышка, и дышащее свечение
            String title = label, status = "";
            int bar = label.indexOf('|'); if (bar > 0) { title = label.substring(0, bar).trim(); status = label.substring(bar + 1).trim(); }
            java.util.Map<String, Object> v = new java.util.HashMap<>();
            v.put("title", title); v.put("status", status.isEmpty() ? "Событие" : status); v.put("dist", d);
            int[] sz = FigmaUi.size("marker/event");
            float bx = x - sz[0] / 2f, by = y - 10 - sz[1];
            g.fill(x, Math.round(by + sz[1]), x + 1, y - 3, 0x90FFFFFF);
            FigmaUi.draw(g, "marker/event", bx, by, 1f, v);
            g.pop();
            return;
        }
        if (off && !event) {
            int dw = g.width(d) + 8;
            g.round(x - dw / 2, y + 6, dw, 11, BG);
            g.text(d, x - dw / 2 + 4, y + 8, SUB);
        } else {
            String l = label.length() > 28 ? label.substring(0, 27) + "…" : label;
            int lw = g.width(l), dw = g.width(d), w = 10 + lw + 6 + dw + 6, h = 14;
            int bx = x - w / 2, by = y - 9 - h;
            g.round(bx, by, w, h, BG);
            g.round(bx + 3, by + 3, 3, h - 6, color);            // цветная полоска слева
            g.text(l, bx + 10, by + 3, event ? 0xFFFDE68A : 0xFFF3F0FA);
            g.text(d, bx + 10 + lw + 6, by + 3, SUB);
            g.fill(x, by + h, x + 1, y - 4, 0x90FFFFFF);          // ножка к пину
        }
        g.pop();
    }
}
