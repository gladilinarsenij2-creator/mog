package dev.mog.client.core;

import java.util.ArrayList;
import java.util.List;

/** Помощник Hit Launcher внутри игры (правый Shift → значок помощника). Отвечает лаунчер через мост. */
public final class AiChat {
    private AiChat() {}
    public static final class Msg { public final boolean me; public final String text; public final List<String[]> acts; public final long at = System.currentTimeMillis();
        Msg(boolean me, String text, List<String[]> acts) { this.me = me; this.text = text; this.acts = acts; } }
    public static final List<Msg> log = new ArrayList<>();
    public static volatile boolean waiting;
    public static boolean open;
    public static String input = "";
    private static long sentAt;

    public static void ask(String text, String shown) {
        text = text.trim(); if (text.isEmpty()) return;
        synchronized (log) { log.add(new Msg(true, shown == null ? text : shown, List.of())); trim(); }
        if (!Bridge.connected) { synchronized (log) { log.add(new Msg(false, "Лаунчер Hit Launcher не запущен — помощник живёт в нём. Открой лаунчер и спроси снова.", List.of())); } return; }
        Bridge.command("ai:" + text);
        waiting = true; sentAt = System.currentTimeMillis();
    }
    /** Ответ от лаунчера. */
    public static void reply(String text, List<String[]> acts) {
        synchronized (log) { log.add(new Msg(false, text, acts)); trim(); }
        waiting = false;
    }
    public static boolean timedOut() { if (waiting && System.currentTimeMillis() - sentAt > 8000) { waiting = false; reply("Лаунчер не ответил. Проверь, что он открыт.", List.of()); return true; } return false; }
    private static void trim() { while (log.size() > 40) log.remove(0); }
    // ---------- помощник (свой значок-искра, не чужой логотип) ----------
    public static void icon(Gx g, int x, int y, boolean hot) { drawIcon(g, x, y, hot); aiRect = new int[] { x, y, 16, 16 }; }
    private static void drawIcon(Gx g, int x, int y, boolean hot) {
        g.round(x, y, 16, 16, hot ? 0xFF8E70FF : 0xFF2A2340);
        int c = 0xFFFFFFFF, cx = x + 8, cy = y + 8;
        long t = System.currentTimeMillis(); int p = (int) ((t / 300) % 2);
        g.fill(cx - 1, cy - 5, cx + 1, cy + 5, c); g.fill(cx - 5, cy - 1, cx + 5, cy + 1, c);
        g.fill(cx - 2, cy - 2, cx + 2, cy + 2, c);
        g.fill(x + 12, y + 3, x + 13 + p, y + 4 + p, 0xFFFDE68A);
    }
    private static int[] aiRect, aiBox, aiInput;
    private static final java.util.List<Object[]> aiBtns = new java.util.ArrayList<>();
    private static java.util.List<String> aiWrap(Gx g, String text, int w) {
        java.util.List<String> out = new java.util.ArrayList<>();
        for (String para : text.split("\n")) {
            StringBuilder line = new StringBuilder();
            for (String word : para.split(" ")) {
                String tryS = line.length() == 0 ? word : line + " " + word;
                if (g.width(tryS) > w && line.length() > 0) { out.add(line.toString()); line = new StringBuilder(word); } else { line = new StringBuilder(tryS); }
            }
            out.add(line.toString());
        }
        return out;
    }
    public static void panel(Gx g, int mx, int my, int x, int y, int W, int H, int TXT, int DIM, int ACC) {
        AiChat.timedOut();
        aiBox = new int[] { x, y, W, H };
        g.round(x - 1, y - 1, W + 2, H + 2, 0x507C5CFF);
        g.round(x, y, W, H, 0xF7121019);
        drawIcon(g, x + 8, y + 7, true);
        g.textB("Помощник", x + 30, y + 11, TXT);
        g.text("×", x + W - 14, y + 10, in(mx, my, x + W - 18, y + 6, 14, 14) ? TXT : DIM);
        // сообщения снизу вверх
        aiBtns.clear();
        int inY = y + H - 24, bottom = inY - 6, top = y + 28, cy = bottom;
        java.util.List<AiChat.Msg> msgs; synchronized (AiChat.log) { msgs = new java.util.ArrayList<>(AiChat.log); }
        if (msgs.isEmpty()) {
            String hint = "Привет! Спроси что угодно: «сделай неон», «убери тряску», «табличку больше», «как поднять фпс». Изменения применятся сразу в игре.";
            int hy = top + 6; for (String l : aiWrap(g, hint, W - 24)) { g.text(l, x + 12, hy, DIM); hy += 11; }
        }
        if (AiChat.waiting) { String d = ".".repeat(1 + (int) ((System.currentTimeMillis() / 300) % 3)); cy -= 16; g.round(x + 8, cy, 30, 14, 0xFF241F33); g.text(d, x + 15, cy + 3, TXT); cy -= 4; }
        for (int i = msgs.size() - 1; i >= 0 && cy > top; i--) {
            AiChat.Msg m = msgs.get(i);
            java.util.List<String> lines = aiWrap(g, m.text, W - 40);
            int bw = 0; for (String l : lines) bw = Math.max(bw, g.width(l)); bw += 14;
            int bh = lines.size() * 11 + 8 + (m.acts.isEmpty() ? 0 : 4 + ((m.acts.size() + 1) / 2) * 16);
            if (!m.acts.isEmpty()) bw = W - 24;
            cy -= bh;
            if (cy < top) break;
            int bx = m.me ? x + W - 8 - bw : x + 8;
            g.round(bx, cy, bw, bh, m.me ? 0xFF7C5CFF : 0xFF221E30);
            int ly = cy + 5; for (String l : lines) { g.text(l, bx + 7, ly, 0xFFF2F0F8); ly += 11; }
            if (!m.acts.isEmpty()) {
                int ax = bx + 6, ay = ly + 2, aw = (bw - 16) / 2;
                for (int k = 0; k < m.acts.size(); k++) {
                    String[] a = m.acts.get(k); int bxx = ax + (k % 2) * (aw + 4), byy = ay + (k / 2) * 16;
                    boolean h = in(mx, my, bxx, byy, aw, 14);
                    g.round(bxx, byy, aw, 14, h ? 0xFF8E70FF : 0xFF3A2F5C);
                    String lab = Plates.fit(g, a[0], aw - 8); g.text(lab, bxx + aw / 2 - g.width(lab) / 2, byy + 3, 0xFFFFFFFF);
                    aiBtns.add(new Object[] { new int[] { bxx, byy, aw, 14 }, a });
                }
            }
            cy -= 6;
        }
        // поле ввода
        aiInput = new int[] { x + 8, inY, W - 16, 18 };
        g.round(x + 8, inY, W - 16, 18, 0xFF1C1B23);
        String shown = AiChat.input.isEmpty() ? "Напиши помощнику…" : AiChat.input;
        String fit = shown; while (g.width(fit) > W - 40 && fit.length() > 1) fit = fit.substring(1);
        g.text(fit + (!AiChat.input.isEmpty() && (System.currentTimeMillis() / 500) % 2 == 0 ? "_" : ""), x + 14, inY + 5, AiChat.input.isEmpty() ? DIM : TXT);
        Icons.draw(g, "check", x + W - 22, inY + 4, AiChat.input.isEmpty() ? DIM : ACC);
    }
    public static boolean click(double mx, double my) {
        if (aiRect != null && in(mx, my, aiRect[0], aiRect[1], aiRect[2], aiRect[3]) && !(AiChat.open && aiBox != null && in(mx, my, aiBox[0], aiBox[1], aiBox[2], aiBox[3]))) { AiChat.open = !AiChat.open; return true; }
        if (!AiChat.open || aiBox == null) return false;
        if (!in(mx, my, aiBox[0], aiBox[1], aiBox[2], aiBox[3])) return false;
        if (in(mx, my, aiBox[0] + aiBox[2] - 18, aiBox[1] + 6, 14, 14)) { AiChat.open = false; return true; }
        for (Object[] b : aiBtns) { int[] r = (int[]) b[0]; String[] a = (String[]) b[1]; if (in(mx, my, r[0], r[1], r[2], r[3])) { AiChat.ask(a[1], a[0]); return true; } }
        if (aiInput != null && in(mx, my, aiInput[0] + aiInput[2] - 24, aiInput[1], 24, 18)) { AiChat.ask(AiChat.input, null); AiChat.input = ""; }
        return true;
    }
    private static boolean in(double mx, double my, int x, int y, int w, int h) { return mx >= x && mx < x + w && my >= y && my < y + h; }
    public static boolean key(int key) {
        if (key == 256) { open = false; return true; }
        if (key == 259) { if (!input.isEmpty()) input = input.substring(0, input.length() - 1); return true; }
        if (key == 257 || key == 335) { ask(input, null); input = ""; return true; }
        return true;
    }
    public static boolean chr(String s) { if (input.length() < 200) input += s; return true; }

}
