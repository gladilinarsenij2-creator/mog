package dev.mog.client.core;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * PvP Visuals: табличка над игроком, статус PvP-режима, зимний хотбар и подсветка игроков.
 * Подсветка — только тех, кого видно глазами (проверка прямой видимости), сквозь стены — нет.
 */
public final class PvpVisuals {
    private PvpVisuals() {}
    private static final float PK = 0.72f;

    private static int a(int c, float f) { int al = (c >>> 24) & 0xFF; return ((int) Math.max(0, Math.min(255, al * f)) << 24) | (c & 0xFFFFFF); }

    // =================== Табличка над игроком ===================
    private static Object plateOf; private static float plateA, plateHp = -1; private static long plateSeen;
    private static final int[] BORDERS = { 0, 0xFFAEE3FF, 0xFFFFFFFF, 0xFFFF5C6C, 0xFF4ADE80, 0xFFFACC15 };

    public static void headPlate(Gx g) {
        Module m = Modules.get("target_plate");
        long now = System.currentTimeMillis();
        double dist = m.s("dist").num;
        Object t = Mc.lookedAt();
        if (t != null && (Mc.isMe(t) || (!Mc.isPlayer(t) && !m.s("mobs").bool) || Mc.distTo(t) > dist || !Mc.alive(t))) t = null;
        if (t != null) { if (t != plateOf) { plateOf = t; plateHp = Mc.entityHp(t); } plateSeen = now; }
        Object e = plateOf;
        boolean want = e != null && Mc.alive(e) && Mc.distTo(e) <= dist && now - plateSeen <= m.s("hold").num * 1000 + 30;
        plateA += ((want ? 1f : 0f) - plateA) * 0.2f;
        if (e == null || (!want && plateA < 0.03f)) { if (!want) plateOf = null; return; }
        float hp = Mc.entityHp(e), max = Math.max(1, Mc.entityMaxHp(e));
        plateHp += (hp - plateHp) * 0.15f;
        double[] p = Mc.lerpPos(e);
        double[] s = Mc.project(p[0], p[1] + Mc.entityHeight(e) + 0.62, p[2]);
        if (s == null) return;
        float K = HudLayout.K, sz = (float) m.s("size").num;
        // чуть меньше вдали, чтобы не закрывала полэкрана
        float d = (float) Mc.distTo(e), k = sz * Math.max(0.62f, Math.min(1f, 6f / Math.max(1f, d) + 0.45f));
        g.push(1f / K);
        try {
            String name = Mc.entityName(e);
            boolean player = Mc.isPlayer(e), friend = player && (Squad.isMember(name) || SkinShare.isFriend(name));
            int bord = m.s("border").mode == 0 ? Plates.ACC : BORDERS[Math.max(0, Math.min(BORDERS.length - 1, m.s("border").mode))];
            int bgA = (int) Math.round(m.s("alpha").num * 2.55);
            // раскладка
            int H = 16, x = 4;
            boolean showNick = m.s("nick").bool, showHp = m.s("hp").bool, showPing = m.s("ping").bool && player, showItem = m.s("item").bool;
            Object held = showItem ? Mc.entityHand(e) : null; if (held != null && Mc.empty(held)) held = null;
            String badge = !player ? "MOB" : friend ? "FRIEND" : "PLAYER";
            String hps = Math.round(hp) + "";
            int ping = showPing ? Mc.ping(e) : -1;
            String ps = ping >= 0 ? "" + ping : "";
            int w = 4 + 12 + 4 + 6 + 4 + (held != null ? 14 : 0) + g.width(badge) + 8 + 5;
            if (showNick) w += g.widthB(name) + 6;
            if (showHp) w += 10 + g.width(hps) + 6;
            if (showPing && !ps.isEmpty()) w += 10 + g.width(ps) + 4;
            w += 2;
            float px = (float) s[0], py = (float) s[1];
            g.pushAt(px, py, k);
            int bx = Math.round(px - w / 2f), by = Math.round(py - H);
            float al = Math.min(1f, plateA);
            g.round(bx - 1, by - 1, w + 2, H + 2, a((0xC0 << 24) | (bord & 0xFFFFFF), al));
            g.round(bx, by, w, H, a((bgA << 24) | 0x0C0D14, al));
            g.fill(bx + 4, by + 1, bx + w - 4, by + 2, a(0x18FFFFFF, al));
            int cx = bx + x;
            // голова
            g.round(cx - 1, by + 1, 14, 14, a(0xFF000000 | (friend ? 0x4ADE80 : bord & 0xFFFFFF), al));
            if (player) g.face(e, cx, by + 2, 12);
            else { g.round(cx, by + 2, 12, 12, a(0xFF2A2140, al)); String L = name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase(Locale.ROOT); g.text(L, cx + 6 - g.width(L) / 2, by + 4, a(0xFFFFFFFF, al)); }
            cx += 12 + 5;
            // статус
            boolean fight = e == Features.lastTargetObj() && now - Features.lastHit() < 8000;
            int dot = friend ? 0xFF4ADE80 : fight ? 0xFFFF3B4E : 0xFFFF6B6B;
            g.round(cx, by + 5, 6, 6, a(dot, al));
            if (fight) { float pulse = (float) (0.5 + 0.5 * Math.sin(now / 150.0)); g.round(cx - 1, by + 4, 8, 8, a((int) (0x50 * pulse) << 24 | (dot & 0xFFFFFF), al)); }
            cx += 6 + 4;
            // предмет в руке
            if (held != null) { g.pushAt(cx + 6, by + 8, 0.75f); g.item(held, cx - 2, by); g.pop(); cx += 14; }
            // плашка ранга
            int bw = g.width(badge) + 8;
            g.round(cx, by + 3, bw, 10, a(0xFFDADCE6, al)); g.round(cx + 1, by + 4, bw - 2, 8, a(0xFF3A3D4A, al));
            g.text(badge, cx + 4, by + 4, a(0xFFF2F2F6, al));
            cx += bw + 5;
            if (showNick) { g.textB(name, cx, by + 4, a(0xFFF2F0F7, al)); cx += g.widthB(name) + 6; }
            if (showHp) {
                heart(g, cx, by + 4, a(0xFFF4F4F8, al));
                int hc = hp / max > 0.5 ? 0xFFF2F0F7 : hp / max > 0.25 ? 0xFFFACC15 : 0xFFFF5C6C;
                if (plateHp > hp + 0.3f) hc = 0xFFFF8A8A; // только что потерял здоровье
                g.text(hps, cx + 10, by + 4, a(hc, al)); cx += 10 + g.width(hps) + 6;
            }
            if (showPing && !ps.isEmpty()) {
                int pc = ping < 80 ? 0xFF4ADE80 : ping < 160 ? 0xFFFACC15 : 0xFFFF5C6C;
                for (int i = 0; i < 4; i++) { int bh = 2 + i * 2; g.fill(cx + i * 2, by + 11 - bh, cx + i * 2 + 1, by + 11, a(i < (ping < 80 ? 4 : ping < 160 ? 3 : ping < 300 ? 2 : 1) ? 0xFFF4F4F8 : 0x50FFFFFF, al)); }
                g.text(ps, cx + 10, by + 4, a(pc, al));
            }
            // полоска здоровья снизу таблички (с плавным «следом»)
            int lw = w - 8; double f = Math.min(1, hp / max), tf = Math.min(1, plateHp / max);
            g.fill(bx + 4, by + H - 2, bx + 4 + lw, by + H - 1, a(0x30FFFFFF, al));
            if (tf > f) g.fill(bx + 4, by + H - 2, bx + 4 + (int) (lw * tf), by + H - 1, a(0xA0FF8A8A, al));
            g.fill(bx + 4, by + H - 2, bx + 4 + (int) (lw * f), by + H - 1, a(0xFF000000 | (friend ? 0x4ADE80 : bord & 0xFFFFFF), al));
            g.pop();
        } finally { g.pop(); }
    }
    private static void heart(Gx g, int x, int y, int c) {
        String[] r = { ".##.##.", "#######", "#######", ".#####.", "..###..", "...#..." };
        for (int j = 0; j < r.length; j++) for (int i = 0; i < 7; i++) if (r[j].charAt(i) == '#') g.fill(x + i, y + j + 1, x + i + 1, y + j + 2, c);
    }

    // =================== Статус PvP ===================
    private static final Pattern PVP = Pattern.compile("(?iu)pvp|пвп|режим[а-я]* бо|в бою|combat");
    private static final Pattern MMSS = Pattern.compile("(\\d{1,2}):(\\d{2})");
    private static final Pattern SECS = Pattern.compile("(?iu)(\\d+)\\s*(сек|с\\b|s\\b|sec)");
    private static final Pattern ANYN = Pattern.compile("(\\d+)");
    private static final java.util.Map<String, Integer> maxSeen = new java.util.HashMap<>();
    private static float statusA; private static String lastText = ""; private static int lastSecs; private static float lastF;

    /** Таймер PvP из боссбаров сервера: {текст, секунды} или null. */
    static Object[] serverPvp() {
        java.util.List<String> bars; try { bars = Mc.bossBars(); } catch (Throwable e) { return null; }
        for (String raw : bars) {
            String b = raw.replaceAll("§.", "").trim();
            if (!PVP.matcher(b).find()) continue;
            int secs = -1;
            Matcher mm = MMSS.matcher(b);
            if (mm.find()) secs = Integer.parseInt(mm.group(1)) * 60 + Integer.parseInt(mm.group(2));
            else { Matcher ms = SECS.matcher(b); if (ms.find()) secs = Integer.parseInt(ms.group(1)); else { Matcher mn = ANYN.matcher(b); int last = -1; while (mn.find()) last = Integer.parseInt(mn.group(1)); secs = last; } }
            return new Object[] { b, secs };
        }
        return null;
    }

    /** Секунды КД (PvP режима) для плашки Hit Launcher, -1 — КД нет или показывать не надо. */
    public static int kdInIsland() {
        try {
            if (!Modules.on("pvp_status") || Modules.get("pvp_status").s("where").mode != 0 || !Mc.inGame()) return -1;
            return kdSeconds(Modules.get("pvp_status").s("own").bool);
        } catch (Throwable e) { return -1; }
    }
    static int kdSeconds(boolean own) {
        Object[] sv = serverPvp();
        if (sv != null) return Math.max(0, (Integer) sv[1]);
        if (own) {
            long last = Math.max(Features.lastHit(), Features.lastHurt()), left = 20000 - (System.currentTimeMillis() - last);
            if (last > 0 && left > 0) return (int) Math.ceil(left / 1000.0);
        }
        return -1;
    }

    public static void pvpStatus(Gx g) {
        Module m = Modules.get("pvp_status");
        long now = System.currentTimeMillis();
        String text = null; int secs = -1; float f = 0;
        Object[] sv = serverPvp();
        if (sv != null) {
            text = (String) sv[0]; secs = (Integer) sv[1];
            String key = text.replaceAll("\\d", "");
            int mx = Math.max(secs, maxSeen.getOrDefault(key, 0)); maxSeen.put(key, mx);
            f = mx > 0 && secs >= 0 ? secs / (float) mx : 1f;
        } else if (m.s("own").bool) {
            long last = Math.max(Features.lastHit(), Features.lastHurt());
            long left = 20000 - (now - last);
            if (last > 0 && left > 0) { secs = (int) Math.ceil(left / 1000.0); text = "До окончания PvP режима " + secs + " сек."; f = left / 20000f; }
        }
        boolean editing = HudLayout.editing;
        if (text == null && editing) { text = "До окончания PvP режима 27 сек."; secs = 27; f = 0.9f; }
        statusA += ((text != null ? 1f : 0f) - statusA) * 0.18f;
        if (text != null) { lastText = text; lastSecs = secs; lastF = f; }
        if (statusA < 0.03f) return;
        text = lastText; secs = lastSecs; f = lastF;
        int w = Math.max(170, g.width(text) + 40), h = 26;
        int[] p = HudLayout.pos("pvp_status", Math.round(w * PK), Math.round(h * PK));
        g.push(PK);
        try {
            int x = Math.round(p[0] / PK), y = Math.round(p[1] / PK) + Math.round((1 - statusA) * 6);
            float al = statusA * (float) (m.s("alpha").num / 100.0);
            int col = switch (m.s("color").mode) { case 1 -> Plates.ACC; case 2 -> 0xFF8FD8FF; default -> 0xFFFF3B4E; };
            boolean hot = secs >= 0 && secs <= 5;
            g.round(x - 1, y - 1, w + 2, h + 2, a((0x90 << 24) | (col & 0xFFFFFF), al));
            g.round(x, y, w, h, a(0xF00C0D13, al));
            // значок: скрещённые мечи
            int ix = x + 7, iy = y + 5;
            g.round(ix, iy, 14, 14, a(0x30000000 | (col & 0xFFFFFF), al));
            for (int i = 0; i < 8; i++) { g.fill(ix + 3 + i, iy + 3 + i, ix + 4 + i, iy + 4 + i, a(0xFFFFFFFF, al)); g.fill(ix + 10 - i, iy + 3 + i, ix + 11 - i, iy + 4 + i, a(0xFFFFFFFF, al)); }
            String sec = secs >= 0 ? secs + " сек" : "";
            String title = text.replaceAll("(?iu)\\s*\\d+[:\\d]*\\s*(сек\\.?|с\\.?|sec|s)?\\s*$", "").trim();
            if (title.isEmpty()) title = "PvP режим";
            int tx = ix + 19;
            g.text(Plates.fit(g, title, w - 30 - g.width(sec) - 10), tx, y + 5, a(0xFFF2F0F7, al));
            if (!sec.isEmpty()) {
                float pulse = hot ? (float) (0.6 + 0.4 * Math.sin(now / 110.0)) : 1f;
                g.textB(sec, x + w - 8 - g.widthB(sec), y + 5, a(hot ? 0xFFFFE066 : col | 0xFF000000, al * pulse));
            }
            int bx = tx, bw = x + w - 8 - tx, by = y + 17;
            g.round(bx, by, bw, 4, a(0x26FFFFFF, al));
            if (f > 0) g.round(bx, by, Math.max(4, (int) (bw * Math.min(1f, f))), 4, a(col | 0xFF000000, al));
        } finally { g.pop(); }
    }

    // =================== Зимний хотбар ===================
    public static boolean winter(String part) { try { Module m = Modules.get("winter_ui"); return m.on() && m.s(part).bool; } catch (Throwable e) { return false; } }
    private static float ice() { try { return (float) (Modules.get("winter_ui").s("ice").num / 100.0); } catch (Throwable e) { return 0.6f; } }

    public static void winterHotbar(Gx g) {
        if (!winter("hotbar")) return;
        float K = HudLayout.K;
        g.push(1f / K);
        try {
            int GW = Math.round(g.w() * K), GH = Math.round(g.h() * K);
            int x0 = GW / 2 - 91, y0 = GH - 22;
            float ic = ice();
            java.util.List<Object> hb = Mc.hotbar();
            for (int i = 0; i < 9; i++) {
                int sx = x0 + 1 + i * 20, sy = y0 + 1;
                boolean empty = i >= hb.size() || hb.get(i) == null || Mc.empty(hb.get(i));
                g.fill(sx + 1, sy + 1, sx + 19, sy + 19, ((int) ((empty ? 0x70 : 0x26) * ic) << 24) | 0x7FC4F0);
                g.fill(sx + 1, sy + 1, sx + 19, sy + 2, (int) (0x70 * ic) << 24 | 0xFFFFFF);
            }
            int sel = Mc.selectedSlot();
            int fx = x0 + sel * 20 - 1, fy = y0 - 1;
            int glow = 0xFFE8F7FF;
            g.fill(fx, fy, fx + 24, fy + 1, glow); g.fill(fx, fy + 23, fx + 24, fy + 24, glow);
            g.fill(fx, fy, fx + 1, fy + 24, glow); g.fill(fx + 23, fy, fx + 24, fy + 24, glow);
            g.fill(fx + 1, fy + 1, fx + 23, fy + 2, 0x80BDEBFF);
            if (winter("snow")) snowCap(g, x0 - 1, y0, 184, 1f);
        } finally { g.pop(); }
    }

    /** Снежная шапка по верхнему краю: сугроб из бугорков и пара сосулек. */
    public static void snowCap(Gx g, int x, int y, int w, float al) {
        int white = a(0xFFF6FBFF, al), shade = a(0xFFD3E6F5, al);
        g.fill(x, y - 1, x + w, y + 2, white);
        g.fill(x, y + 2, x + w, y + 3, shade);
        for (int i = 0, n = 0; i < w - 4; n++) {
            int bw = 7 + (int) (hash(x + n * 31) % 6), bh = 2 + (int) (hash(n * 17 + y) % 3);
            bw = Math.min(bw, w - i);
            g.round(x + i, y - 1 - bh, bw, bh + 3, white);
            i += bw - 2;
        }
        for (int i = 9; i < w - 6; i += 23 + (int) (hash(i) % 9)) {
            int len = 2 + (int) (hash(i * 7) % 4);
            g.fill(x + i, y + 3, x + i + 2, y + 3 + len, white);
            g.fill(x + i, y + 3 + len, x + i + 1, y + 4 + len, shade);
        }
    }
    private static long hash(int v) { long h = v * 0x9E3779B1L; h ^= h >>> 15; return Math.abs(h); }

    /** Ледяное окно инвентаря/сундука. slots — {x, y} относительно (x, y). */
    public static void winterPanel(Gx g, int x, int y, int w, int h, java.util.List<int[]> slots) {
        float ic = ice();
        g.round(x - 2, y - 2, w + 4, h + 4, 0xF0A8D4F0);
        g.round(x - 1, y - 1, w + 2, h + 2, 0xFFEAF5FD);
        g.grad(x + 2, y + 2, x + w - 2, y + h - 2, 0xFFE6F3FC, Plates.mix(0xFFE6F3FC, 0xFF9CCBEA, ic));
        g.fill(x + 4, y + 3, x + w - 4, y + 4, 0xA0FFFFFF);
        // лёгкий иней в углах
        for (int[] c : new int[][] { { x + 5, y + h - 9 }, { x + w - 12, y + h - 9 } }) flake(g, c[0], c[1], 0x9068A8D6);
        for (int[] s : slots) {
            int sx = x + s[0] - 1, sy = y + s[1] - 1;
            g.fill(sx, sy, sx + 18, sy + 18, ((int) (0x60 + 0x50 * ic) << 24) | 0x3C6E96);
            g.fill(sx, sy, sx + 18, sy + 1, 0x90284E70); g.fill(sx, sy, sx + 1, sy + 18, 0x90284E70);
            g.fill(sx, sy + 17, sx + 18, sy + 18, 0xB0FFFFFF); g.fill(sx + 17, sy, sx + 18, sy + 18, 0xB0FFFFFF);
        }
        if (winter("snow")) snowCap(g, x - 2, y - 1, w + 4, 1f);
    }
    private static void flake(Gx g, int x, int y, int c) {
        g.fill(x + 3, y, x + 4, y + 7, c); g.fill(x, y + 3, x + 7, y + 4, c);
        g.fill(x + 1, y + 1, x + 2, y + 2, c); g.fill(x + 5, y + 1, x + 6, y + 2, c); g.fill(x + 1, y + 5, x + 2, y + 6, c); g.fill(x + 5, y + 5, x + 6, y + 6, c);
    }

    // =================== Подсветка игроков ===================
    private static final java.util.Map<Object, long[]> seeCache = new java.util.WeakHashMap<>();
    /** Цвет контура для игрока (0 — не подсвечивать). Только если игрока видно напрямую. */
    public static int glowColor(Object e) {
        try {
            if (!Modules.on("player_glow") || !Mc.isPlayer(e) || Mc.isMe(e) || !Mc.alive(e)) return 0;
            Module m = Modules.get("player_glow");
            if (Mc.distTo(e) > m.s("dist").num) return 0;
            if (m.s("who").mode == 0) {
                boolean target = e == Mc.lookedAt() || (e == Features.lastTargetObj() && System.currentTimeMillis() - Features.lastHit() < 4000);
                if (!target) return 0;
            }
            if (!visible(e)) return 0;
            String n = Mc.entityName(e);
            boolean friend = Squad.isMember(n) || SkinShare.isFriend(n);
            return Features.hitCol(friend ? m.s("friend").mode : m.s("color").mode);
        } catch (Throwable t) { return 0; }
    }
    private static boolean visible(Object e) {
        long now = System.currentTimeMillis();
        long[] c = seeCache.get(e);
        if (c != null && now - c[0] < 120) return c[1] == 1;
        boolean v = Mc.canSee(e);
        seeCache.put(e, new long[] { now, v ? 1 : 0 });
        return v;
    }
}
