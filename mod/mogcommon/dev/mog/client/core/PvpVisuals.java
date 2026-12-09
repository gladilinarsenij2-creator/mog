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
            // раскладка как в референсе: [аватар] ● [предмет] [PLAYER] Ник ♥ 20 ▂▄▆█ 96
            int H = 22;
            boolean showNick = m.s("nick").bool, showHp = m.s("hp").bool, showPing = m.s("ping").bool && player, showItem = m.s("item").bool;
            Object held = showItem ? Mc.entityHand(e) : null; if (held != null && Mc.empty(held)) held = null;
            String badge = !player ? "MOB" : friend ? "FRIEND" : "PLAYER";
            String hps = "" + Math.round(hp);
            int ping = showPing ? Mc.ping(e) : -1;
            String ps = ping >= 0 ? "" + ping : "";
            int bw = g.widthB(badge) + 12;
            int w = 5 + 18 + 6 + 8 + 5 + (held != null ? 18 + 5 : 0) + bw + 8;
            if (showNick) w += g.widthB(name) + 8;
            if (showHp) w += 11 + 3 + g.widthB(hps) + 8;
            if (ps.length() > 0) w += 12 + 3 + g.widthB(ps) + 2;
            w += 4;
            float px = (float) s[0], py = (float) s[1];
            g.pushAt(px, py, k * 0.9f);
            int bx = Math.round(px - w / 2f), by = Math.round(py - H);
            float al = Math.min(1f, plateA);
            int bgc = m.s("border").mode == 0 ? 0xA77FEE : bord & 0xFFFFFF;
            int W = 0xFFFFFFFF;
            // фон: светло-фиолетовая «таблетка» с мягкой тенью и бликом
            g.round(bx - 1, by + 1, w + 2, H + 2, a(0x40000000, al));
            g.round(bx, by, w, H, a((bgA << 24) | bgc, al));
            g.fill(bx + H / 2, by + 1, bx + w - H / 2, by + 2, a(0x40FFFFFF, al));
            int cx = bx + 5, mid = by + H / 2;
            // аватар в рамке (зелёная — игрок/друг, фиолетовая — моб)
            int fr = player ? 0xFF4CD137 : 0xFF6D4AFF;
            g.round(cx - 1, mid - 10, 20, 20, a(0xFF101014, al));
            g.round(cx, mid - 9, 18, 18, a(fr, al));
            if (player) g.face(e, cx + 2, mid - 7, 14);
            else { g.round(cx + 2, mid - 7, 14, 14, a(0xFF2A2140, al)); String L = name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase(Locale.ROOT); g.textB(L, cx + 9 - g.widthB(L) / 2, mid - 4, a(W, al)); }
            cx += 18 + 6;
            // статус
            boolean fight = e == Features.lastTargetObj() && now - Features.lastHit() < 8000;
            int dot = friend ? 0xFF22C55E : 0xFFFF2B3A;
            if (fight) { float pulse = (float) (0.5 + 0.5 * Math.sin(now / 150.0)); g.round(cx - 2, mid - 6, 12, 12, a((int) (0x60 * pulse) << 24 | (dot & 0xFFFFFF), al)); }
            g.round(cx, mid - 4, 8, 8, a(dot, al));
            cx += 8 + 5;
            // предмет в руке в светлой рамке
            if (held != null) {
                g.round(cx - 1, mid - 9, 18, 18, a(0xFF1B1B22, al));
                g.round(cx, mid - 8, 16, 16, a(0xFFE9E9EE, al));
                g.item(held, cx, mid - 8);
                cx += 18 + 5;
            }
            // бейдж PLAYER: серая плашка с белой обводкой
            g.round(cx, mid - 7, bw, 14, a(W, al));
            g.round(cx + 2, mid - 5, bw - 4, 10, a(0xFF8E8E96, al));
            g.textB(badge, cx + 6, mid - 4, a(0xFFF4F4F6, al));
            cx += bw + 8;
            if (showNick) { g.textB(name, cx, mid - 4, a(W, al)); cx += g.widthB(name) + 8; }
            if (showHp) {
                bigHeart(g, cx, mid - 5, plateHp > hp + 0.3f ? a(0xFFFFC2C2, al) : a(W, al));
                cx += 11 + 3;
                g.textB(hps, cx, mid - 4, a(W, al)); cx += g.widthB(hps) + 8;
            }
            if (ps.length() > 0) {
                int lvl = ping < 80 ? 4 : ping < 160 ? 3 : ping < 300 ? 2 : 1;
                for (int i = 0; i < 4; i++) { int bh = 3 + i * 2; g.round(cx + i * 3, mid + 5 - bh, 2, bh, a(i < lvl ? W : 0x66FFFFFF, al)); }
                cx += 12 + 3;
                g.textB(ps, cx, mid - 4, a(W, al));
            }
            // тонкая полоска здоровья под табличкой (с «следом» урона)
            int lw = w - H; double f = Math.min(1, hp / max), tf = Math.min(1, plateHp / max);
            int ly = by + H + 3;
            g.round(bx + H / 2, ly, lw, 2, a(0x50000000, al));
            if (tf > f) g.round(bx + H / 2, ly, (int) (lw * tf), 2, a(0xC0FFB4B4, al));
            g.round(bx + H / 2, ly, Math.max(2, (int) (lw * f)), 2, a(hp / max > 0.35 ? 0xFF4ADE80 : 0xFFFF4D5E, al));
            g.pop();
        } finally { g.pop(); }
    }
    private static void bigHeart(Gx g, int x, int y, int c) {
        String[] r = { ".###.###.", "#########", "#########", "#########", ".#######.", "..#####..", "...###...", "....#...." };
        for (int j = 0; j < r.length; j++) for (int i = 0; i < 9; i++) if (r[j].charAt(i) == '#') g.fill(x + i, y + j + 1, x + i + 1, y + j + 2, c);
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


    // =================== Зимние сердца, еда, броня, воздух ===================
    private static final String[] HEART = { ".###.###.", "#########", "#########", "#########", ".#######.", "..#####..", "...###...", "....#...." };
    private static final String[] FOOD = { ".....###.", "....#####", "...######", "...######", "..######.", ".#####...", ".W.##....", "WW.......", ".W......." };
    private static final String[] ARMOR = { "##.....##", "###...###", "#########", ".#######.", ".#######.", ".#######.", ".###.###.", ".##...##." };
    private static final String[] BUBBLE = { "..###..", ".#WW.#.", "#W....#", "#.....#", "#.....#", ".#...#.", "..###.." };
    private static float shownHp = -1, lostFrom = 0; private static long lostAt, healAt; private static float lastHp = -1;

    public static boolean winterStats() { return winter("stats"); }

    /** Пиксельная иконка с ледяной обводкой, объёмной заливкой и бликом. fill: 0..1 — какая часть залита (слева направо). */
    private static void icon(Gx g, String[] m, int x, int y, int top, int bot, int empty, float fill, int outline) {
        int h = m.length, w = m[0].length();
        for (int j = 0; j < h; j++) for (int i = 0; i < w; i++) {
            char ch = m[j].charAt(i); if (ch == '.') continue;
            boolean edge = j == 0 || i == 0 || j == h - 1 || i == w - 1 || m[j - 1].charAt(i) == '.' || m[j + 1].charAt(i) == '.' || m[j].charAt(i - 1) == '.' || m[j].charAt(i + 1) == '.';
            int c;
            if (ch == 'W') c = 0xFFF3F6FA;
            else if (edge) c = outline;
            else if ((i + 0.5f) / w <= fill) c = Plates.mix(top, bot, j / (float) (h - 1));
            else c = empty;
            g.fill(x + i, y + j, x + i + 1, y + j + 1, c);
        }
        if (fill > 0.3f) { g.fill(x + 2, y + 1, x + 3, y + 2, 0xD0FFFFFF); g.fill(x + 1, y + 2, x + 2, y + 3, 0x90FFFFFF); }
    }

    public static void winterStatsDraw(Gx g) {
        if (!winterStats()) return;
        int[] st = Mc.stats(); if (st == null || st[4] == 0) return;
        float K = HudLayout.K;
        long now = System.currentTimeMillis();
        g.push(1f / K);
        try {
            int GW = Math.round(g.w() * K), GH = Math.round(g.h() * K);
            float hp = Mc.hp(), abs = Mc.absorb(); int maxHp = Math.max(2, st[5]);
            if (lastHp < 0) { lastHp = hp; shownHp = hp; }
            if (hp < lastHp - 0.01f) { lostFrom = Math.max(shownHp, lastHp); lostAt = now; }
            if (hp > lastHp + 0.01f) healAt = now;
            lastHp = hp;
            shownHp += (hp - shownHp) * 0.08f;
            int hearts = (int) Math.ceil(maxHp / 2.0), absH = (int) Math.ceil(abs / 2.0), total = hearts + absH;
            int rows = (int) Math.ceil(total / 10.0), rowH = Math.max(10 - (rows - 2), 3);
            int x0 = GW / 2 - 91, y0 = GH - 39;
            boolean low = hp <= 4;
            float lostA = Math.max(0, 1 - (now - lostAt) / 700f), healA = Math.max(0, 1 - (now - healAt) / 500f);
            int ice = 0xFFBFE6FF;
            for (int i = total - 1; i >= 0; i--) {
                int row = i / 10, col = i % 10;
                int x = x0 + col * 8, y = y0 - row * rowH;
                if (low) y += (int) Math.round(Math.sin(now / 60.0 + i * 1.7) * 1);
                if (i < hearts) {
                    float v = Math.max(0, Math.min(1, (hp - i * 2) / 2f));
                    float lost = Math.max(0, Math.min(1, (lostFrom - i * 2) / 2f)) - v;
                    if (v > 0.99f && healA > 0) g.round(x - 2, y - 2, 13, 12, ((int) (0x70 * healA) << 24) | 0x7CF7C4);
                    else if (v > 0.99f) g.round(x - 1, y - 1, 11, 10, 0x18FF4A6A);
                    icon(g, HEART, x, y, 0xFFFF5C7A, 0xFFC0162E, 0xC0182235, v, ice);
                    if (lost > 0 && lostA > 0) for (int j = 0; j < HEART.length; j++) for (int k = 0; k < 9; k++)
                        if (HEART[j].charAt(k) == '#' && (k + 0.5f) / 9 > v && (k + 0.5f) / 9 <= v + lost) g.fill(x + k, y + j, x + k + 1, y + j + 1, ((int) (0xE0 * lostA) << 24) | 0xFFFFFF);
                } else {
                    float v = Math.max(0, Math.min(1, (abs - (i - hearts) * 2) / 2f));
                    icon(g, HEART, x, y, 0xFFFFE27A, 0xFFE0A21A, 0xC0182235, v, 0xFFFFF4C8);
                }
            }
            // броня — над сердцами
            if (st[1] > 0) {
                int ay = y0 - (rows - 1) * rowH - 10;
                for (int i = 0; i < 10; i++) {
                    float v = Math.max(0, Math.min(1, (st[1] - i * 2) / 2f));
                    icon(g, ARMOR, x0 + i * 8, ay, 0xFFE8F4FF, 0xFF8FB4D6, 0xA0182235, v, 0xFF6E93B8);
                }
            }
            // еда — справа налево
            int fx = GW / 2 + 91;
            for (int i = 0; i < 10; i++) {
                float v = Math.max(0, Math.min(1, (st[0] - i * 2) / 2f));
                int x = fx - i * 8 - 9, y = y0;
                if (st[0] <= 6) y += (int) Math.round(Math.sin(now / 70.0 + i * 2.1) * 1);
                icon(g, FOOD, x, y, 0xFFFFB26B, 0xFFB5531F, 0xC0182235, v > 0 ? 1f - (1 - v) * 0f : 0f, ice);
                if (v > 0 && v < 1) g.fill(x + 1, y + 1, x + 4, y + 6, 0xC0182235);
            }
            // воздух — над едой
            if (st[2] < st[3]) {
                int bubbles = (int) Math.ceil(st[2] * 10.0 / Math.max(1, st[3]));
                for (int i = 0; i < 10; i++) if (i < bubbles) icon(g, BUBBLE, fx - i * 8 - 8, y0 - 10, 0x00000000, 0x00000000, 0x00000000, 0f, 0xFFAEE3FF);
            }
        } finally { g.pop(); }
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
