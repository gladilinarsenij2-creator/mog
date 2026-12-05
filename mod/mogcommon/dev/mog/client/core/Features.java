package dev.mog.client.core;

import dev.mog.client.MogBinds;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

/** Новые функции в стиле Pulse: HUD-модули и эффекты. Общий код для 26.2 и 1.21.11. */
public final class Features {
    private Features() {}

    static final int TEXT = 0xFFE9E7F2, DIM = 0xFF8C88A0, ACC = 0xFF8B5CF6, BG = 0xB0101016, RED = 0xFFF43F5E, GREEN = 0xFF4ADE80, YELLOW = 0xFFFACC15;

    // ---------------- состояние ----------------
    private static Object lastTarget; private static long lastHitAt; private static double[] lastTargetPos;
    private static int combo; private static long comboAt;
    private static final ArrayDeque<Long> lClicks = new ArrayDeque<>(), rClicks = new ArrayDeque<>();
    private static boolean lWas, rWas, groundWas = true, zooming; private static int savedFov = -1;
    private static final List<double[]> circles = new ArrayList<>(); // x,y,z,startMs
    private static final Set<String> warned = new HashSet<>();
    private static String toast; private static long toastUntil;

    public static void notify(String text) { toast = text; toastUntil = System.currentTimeMillis() + 2200; }

    /** Удар по сущности (вызывается из события атаки). */
    private static boolean chatSet; private static double chatLast = -1;
    /** Маленький чат: держим размер чата из настройки; выключили модуль — возвращаем обычный. */
    private static void chatSize() {
        try {
            if (Modules.on("small_chat")) {
                Setting st = Modules.get("small_chat").s("scale");
                double cur = Mc.chatScale();
                // поменяли размер в обычных настройках чата — берём его, а не возвращаем свой
                if (chatSet && Math.abs(cur - chatLast) > 0.001 && Math.abs(st.num - chatLast) < 0.001) st.num = Math.max(0.3, Math.min(1, cur));
                if (Math.abs(cur - st.num) > 0.001) Mc.setChatScale(st.num);
                chatLast = st.num; chatSet = true;
            } else if (chatSet) { Mc.setChatScale(1.0); chatSet = false; }
        } catch (Throwable ignored) {}
    }
    public static Object lastTargetObj() { return lastTarget; }
    public static void onAttack(Object entity) {
        long now = System.currentTimeMillis();
        WorldFx.onHit();
        lastTarget = entity; lastHitAt = now; lastTargetPos = Mc.entityPos(entity);
        combo = now - comboAt < 2500 ? combo + 1 : 1; comboAt = now;
        if (Modules.on("particles")) {
            Module m = Modules.get("particles");
            String kind = new String[] { "crit", "heart", "magic", "flame" }[m.s("type").mode];
            double[] p = Mc.entityPos(entity); double h = Mc.entityHeight(entity);
            for (int i = 0; i < (int) m.s("count").num; i++)
                Mc.particle(kind, p[0] + (Math.random() - .5) * .8, p[1] + Math.random() * h, p[2] + (Math.random() - .5) * .8, (Math.random() - .5) * .3, Math.random() * .25, (Math.random() - .5) * .3);
        }
    }

    private static final boolean[] armorWarned = new boolean[4];
    private static final String[] ARMOR_RU = { "Шлем", "Нагрудник", "Поножи", "Ботинки" };
    private static void armorNotifier() {
        double lim = Modules.get("armor_notifier").s("percent").num / 100.0;
        for (int i = 0; i < 4; i++) {
            Object st = Mc.entityArmor(Mc.player(), i);
            float d = st == null ? -1 : Mc.durability(st);
            if (d >= 0 && d <= lim) { if (!armorWarned[i]) { armorWarned[i] = true; notify(ARMOR_RU[i] + " почти сломан: " + Math.round(d * 100) + "%"); } }
            else armorWarned[i] = false;
        }
    }

    private static double savedMusic = -1, savedHostile = -1, savedNeutral = -1;
    private static boolean pauseWas, prevWas, nextWas;
    /** Музыка Minecraft и звуки мобов (меню правого Shift → Утилиты → Звуки игры). */
    private static void sounds() {
        Module m = Modules.get("sounds");
        boolean on = m != null && m.on();
        boolean muteMusic = on && (!m.s("mc_music").bool || (m.s("auto").bool && Bridge.musicPlaying));
        boolean muteMobs = on && !m.s("mobs").bool;
        if (muteMusic) { if (savedMusic < 0) savedMusic = Math.max(0.01, Mc.volume("music")); Mc.setVolume("music", 0); }
        else if (savedMusic >= 0) { Mc.setVolume("music", savedMusic); savedMusic = -1; }
        if (muteMobs) {
            if (savedHostile < 0) { savedHostile = Math.max(0.01, Mc.volume("hostile")); savedNeutral = Math.max(0.01, Mc.volume("neutral")); }
            Mc.setVolume("hostile", 0); Mc.setVolume("neutral", 0);
        } else if (savedHostile >= 0) { Mc.setVolume("hostile", savedHostile); Mc.setVolume("neutral", savedNeutral); savedHostile = savedNeutral = -1; }
        // управление музыкой лаунчера из игры
        if (Modules.on("launcher_music") && Bridge.connected) {
            boolean p = Mc.keyDown(284), n = Mc.keyDown(267), b = Mc.keyDown(266); // Pause, Page Down, Page Up
            if (Mc.screenFree()) {
                if (p && !pauseWas) Bridge.command("toggle");
                if (n && !nextWas) Bridge.command("next");
                if (b && !prevWas) Bridge.command("prev");
            }
            pauseWas = p; nextWas = n; prevWas = b;
        }
    }

    public static void tick() {
        if (Mc.inGame() && Modules.on("armor_notifier")) armorNotifier();
        if (!Mc.inGame()) return;
        sounds();
        fleeTick();
        chatSize();
        Emotes.tick();
        long now = System.currentTimeMillis();
        killCheck();
        // круги при прыжке
        boolean ground = Mc.onGround();
        if (groundWas && !ground && Mc.yVel() > 0.2 && Modules.on("jump_circles")) { double[] p = Mc.myPos(); WorldFx.onJump(p[0], p[1], p[2]); }
        groundWas = ground;
        // следы
        if (Modules.on("trails") && Mc.moving()) {
            double[] p = Mc.myPos();
            String k = new String[] { "end_rod", "flame", "cloud", "heart" }[Modules.get("trails").s("type").mode];
            Mc.particle(k, p[0] + (Math.random() - .5) * .3, p[1] + .1, p[2] + (Math.random() - .5) * .3, 0, 0.01, 0);
        }
        // светлячки
        if (Modules.on("world_particles")) {
            double[] p = Mc.myPos(); int n = (int) Modules.get("world_particles").s("amount").num;
            for (int i = 0; i < n; i++) if (Math.random() < 0.35)
                Mc.particle("firefly", p[0] + (Math.random() - .5) * 16, p[1] + Math.random() * 5, p[2] + (Math.random() - .5) * 16, 0, 0, 0);
        }
        if (Modules.on("weather")) Mc.noRain();
        if (Modules.on("sprint")) Mc.sprint();
        if (Modules.on("auto_respawn")) Mc.autoRespawn();
        // зум, пока держишь клавишу
        boolean z = Modules.on("zoom") && Mc.screenFree() && Mc.keyDown(Modules.zoomKey);
        if (z && !zooming) { savedFov = Mc.fov(); Mc.setFov((int) Modules.get("zoom").s("fov").num); }
        if (!z && zooming && savedFov > 0) Mc.setFov(savedFov);
        zooming = z;
        // эффект заканчивается
        if (Modules.on("effect_notify")) {
            for (Mc.Fx f : Mc.effects()) {
                String key = f.name() + f.amp();
                if (f.ticks() > 0 && f.ticks() <= 100 && !warned.contains(key)) { warned.add(key); notify(f.name() + " заканчивается"); }
                if (f.ticks() > 140) warned.remove(key);
            }
        }
        // клики для CPS
        boolean l = Mc.mouseDown(0), r = Mc.mouseDown(1);
        if (l && !lWas) lClicks.add(now); if (r && !rWas) rClicks.add(now);
        lWas = l; rWas = r;
        while (!lClicks.isEmpty() && now - lClicks.peek() > 1000) lClicks.poll();
        while (!rClicks.isEmpty() && now - rClicks.peek() > 1000) rClicks.poll();
        if (now - comboAt > 2500) combo = 0;
    }

    /** Цель умерла после удара — запускаем эффект. Вызывается и каждый кадр, чтобы смерть не успела мелькнуть. */
    public static void killCheck() {
        if (!Mc.inGame()) return;
        long now = System.currentTimeMillis();
        if (lastTarget != null) {
            if (!Mc.alive(lastTarget) && !Mc.dead(lastTarget)) { lastTarget = null; return; } // просто пропал из вида (телепорт, ушёл) — это не убийство
            if (Mc.dead(lastTarget) && now - lastHitAt < 3000) {
                System.out.println("[MOG] убийство: " + Mc.entityName(lastTarget));
                Module ke = Modules.get("kill_effect");
                boolean who = Mc.isPlayer(lastTarget) ? ke.s("players").bool : Mc.isEnemy(lastTarget) ? ke.s("mobs").bool : ke.s("animals").bool;
                if (ke.on() && who) {
                    double[] pos = lastTargetPos != null ? lastTargetPos : Mc.entityPos(lastTarget);
                    if (ke.s("type").mode == 0 && ke.s("flee").bool) flee(lastTarget, pos); else killEffect(pos);
                }
                lastTarget = null;
            } else if (now - lastHitAt > 8000) lastTarget = null;
            else lastTargetPos = Mc.entityPos(lastTarget);
        }
    }

    // убитый «вскакивает» и бежит от тебя, шахед догоняет его
    private static final double WALK = 0.9, WALK_SPEED = 2.2; // моб «как ни в чём не бывало» уходит, потом прилетает шахед
    private static final java.util.List<Object[]> fleeing = new java.util.ArrayList<>(); // ghost, start, x,y,z, dx,dz, yaw
    private static void flee(Object victim, double[] p) {
        Object g = Mc.ghost(victim);
        double[] me = Mc.myPos(); double dx = p[0] - me[0], dz = p[2] - me[2], l = Math.max(0.01, Math.hypot(dx, dz)); dx /= l; dz /= l;
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        double run = WALK_SPEED * (WALK + WorldFx.DIVE); // столько пройдёт до удара
        double ex = p[0] + dx * run, ez = p[2] + dz * run;
        WorldFx.onKill(ex, p[1], ez, (long) (WALK * 1000), Math.atan2(-dz, -dx)); // шахед заходит сзади-сверху по ходу движения
        if (g != null) fleeing.add(new Object[] { g, System.currentTimeMillis(), p[0], p[1], p[2], dx, dz, yaw });
    }
    static void fleeTick() {
        long now = System.currentTimeMillis();
        for (java.util.Iterator<Object[]> it = fleeing.iterator(); it.hasNext(); ) {
            Object[] f = it.next(); double t = (now - (Long) f[1]) / 1000.0;
            if (t >= WALK + WorldFx.DIVE) { Mc.ghostRemove(f[0]); it.remove(); continue; }
            double d = WALK_SPEED * t;
            Mc.ghostMove(f[0], (Double) f[2] + (Double) f[5] * d, (Double) f[3], (Double) f[4] + (Double) f[6] * d, (Float) f[7], 0.6f);
        }
    }

    private static void killEffect(double[] p) {
        int t = Modules.get("kill_effect").s("type").mode;
        if (t == 0) { WorldFx.onKill(p[0], p[1], p[2]); return; }
        String k = t == 1 ? "soul" : t == 2 ? "totem" : "heart";
        for (int i = 0; i < 40; i++) {
            double a = Math.random() * Math.PI * 2, s = .1 + Math.random() * .25;
            Mc.particle(k, p[0], p[1] + 1, p[2], Math.cos(a) * s, Math.random() * .4, Math.sin(a) * s);
        }
    }

    // ---------------- отрисовка HUD ----------------
    public static void render(Gx g) {
        if (!Mc.inGame() || Mc.hudHidden()) return;
        int w = g.w(), h = g.h(), cx = w / 2, cy = h / 2;
        Rec.render(g);
        if (Modules.on("low_hp")) lowHp(g, w, h);
        if (Modules.on("tnt_timer")) tnt(g); HudLayout.flush();
        if (Modules.on("potions")) potions(g); HudLayout.flush();
        if (Modules.on("target_hud")) targetHud(g); HudLayout.flush();
        if (Modules.on("use_progress")) useProgress(g, cx, cy + 14);
        int below = cy + 22;
        if (Modules.on("fall_damage")) below = fallDamage(g, cx, below);
        if (Modules.on("hits") && combo > 1) { String s = combo + " удара"; g.textS(s, cx - g.width(s) / 2, below, YELLOW); below += 11; }
        if (Modules.on("totem_bar")) totemBar(g); HudLayout.flush();
        if (Modules.on("saturation_hud")) saturation(g); HudLayout.flush();
        if (Modules.on("cooldowns_hud")) cooldowns(g); HudLayout.flush();
        if (Modules.on("keystrokes")) keystrokes(g); HudLayout.flush();
        if (Modules.on("players_near")) playersNear(g); HudLayout.flush();
        if (Modules.on("hotkeys")) hotkeys(g); HudLayout.flush();
        Module lm = Modules.get("launcher_music");
        if (lm.s("hud").bool && lm.s("style").mode == 0) {
            int[] cs = MusicIsland.cardSize();
            if (cs != null) {
                int[] p = HudLayout.pos("music_card", Math.round(cs[0] * PK), Math.round(cs[1] * PK));
                g.push(PK); MusicIsland.card(g, Math.round(p[0] / PK), Math.round(p[1] / PK), g.k * PK * HudLayout.ALL.get("music_card").s); g.pop(); HudLayout.flush();
            }
        } else if (lm.s("hud").bool) {
            // островок музыки — справа от водяного знака (или сверху по центру, если знак выключен)
            int ih = HudLayout.wmX >= 0 ? Math.max(14, Math.round(HudLayout.wmH)) : 22;
            int ix = HudLayout.wmX >= 0 ? Math.round(HudLayout.wmX + HudLayout.wmW + 3) : w / 2 - 90, iy = HudLayout.wmX >= 0 ? Math.round(HudLayout.wmY) : 4;
            MusicIsland.draw(g, ix, iy, ih, g.k);
        }
        HudLayout.wmX = -1;
        voiceHud(g, w, h);
        if (toast != null && System.currentTimeMillis() < toastUntil) {
            int tw = g.width(toast) + 16; g.round(cx - tw / 2, 34, tw, 16, 0xE0121218); g.fill(cx - tw / 2 + 4, 49, cx + tw / 2 - 4, 50, ACC);
            g.text(toast, cx - tw / 2 + 8, 38, TEXT);
        }
    }

    /** Кто сейчас говорит в голосовом чате. */
    private static void voiceHud(Gx g, int w, int h) {
        Module v = Modules.get("voice");
        if (v == null || !v.on()) return;
        int y = 40;
        if (!Bridge.connected) { String s = "Голос: открой лаунчер MogLauncher"; g.textS(s, 6, y, 0xFFF87171); return; }
        boolean me = !v.s("ptt").bool || (Mc.keyDown(Modules.pttKey()) && Mc.screenFree());
        if (me) { String s = "🎤 Ты говоришь"; int tw = g.width(s) + 10; g.round(4, y, tw, 13, 0xE0166534); g.text(s, 9, y + 3, TEXT); y += 15; }
        for (String n : Bridge.speaking) { String s = "🔊 " + n; int tw = g.width(s) + 10; g.round(4, y, tw, 13, BG); g.text(s, 9, y + 3, TEXT); y += 15; if (y > 120) break; }
    }

    private static void box(Gx g, int x, int y, int w, int h, String title) {
        Plates.card(g, x, y, w, h);
        if (title != null) { g.round(x + 5, y + 5, 2, 8, ACC); g.text(title, x + 11, y + 5, TEXT); g.fill(x + 5, y + 16, x + w - 5, y + 17, 0x12FFFFFF); g.fill(x + 5, y + 16, x + 25, y + 17, ACC); }
    }

    private static void lowHp(Gx g, int w, int h) {
        float hp = Mc.hp() + Mc.absorb();
        if (hp > Modules.get("low_hp").s("hp").num * 2) return;
        double t = (System.currentTimeMillis() % 1000) / 1000.0;
        int a = (int) (90 + 60 * Math.sin(t * Math.PI * 2));
        int c = (a << 24) | 0xE11D48, z = 0x00E11D48;
        g.grad(0, 0, w, 40, c, z); g.grad(0, h - 40, w, h, z, c);
        for (int i = 0; i < 40; i += 2) { int al = (int) (a * (1 - i / 40.0)); g.fill(i, 0, i + 2, h, (al << 24) | 0xE11D48); g.fill(w - i - 2, 0, w - i, h, (al << 24) | 0xE11D48); }
    }

    // ---- плашки как в Pulse: тёмная скруглённая, сверху значок + заголовок, строки с цветной чертой слева ----
    private static final float PK = 0.72f; // плашки мельче шрифта игры
    private static final int PBG = 0xD0242329, PTXT = 0xFFF2F1F6, PDIM = 0xFFA9A6B6;
    private static int plateH(int rows) { return 17 + rows * 12 + 3; }
    /** Рисует плашку в своих (уменьшенных) единицах. x,y — уже поделены на PK. */
    private static void plate(Gx g, int x, int y, int w, int rows, String icon, String title) {
        g.round(x, y, w, plateH(rows), PBG);
        g.icon(icon, x + 6, y + 5, ACC);
        g.text(title, x + 18, y + 6, PTXT);
    }
    private static void row(Gx g, int x, int y, int w, int bar, Object item, String name, String right, int rightCol) {
        g.fill(x + 6, y + 1, x + 7, y + 10, bar);
        int tx = x + 10;
        if (item != null) { g.push(0.5f); g.item(item, (tx) * 2, (y + 1) * 2); g.pop(); tx += 11; }
        int rw = g.width(right);
        while (g.width(name) > w - (tx - x) - rw - 10 && name.length() > 3) name = name.substring(0, name.length() - 2) + "…";
        g.text(name, tx, y + 2, PDIM);
        g.text(right, x + w - 6 - rw, y + 2, rightCol);
    }

    private static final java.util.Map<String, Integer> fxMax = new java.util.HashMap<>();
    private static void potions(Gx g) {
        List<Mc.Fx> fx = new java.util.ArrayList<>(Mc.effects());
        fx.removeIf(f -> f.ticks() < 0 && dev.mog.client.MogSettings.fullbright);
        if (fx.isEmpty()) { fxMax.clear(); return; }
        int w = 176, h = Plates.HEAD + 1 + fx.size() * Plates.ROW + 2;
        int[] p = HudLayout.pos("potions", Math.round(w * PK), Math.round(h * PK));
        g.push(PK);
        int x = Math.round(p[0] / PK), y = Math.round(p[1] / PK);
        Plates.card(g, x, y, w, h);
        Plates.head(g, x, y, w, "flask", "Зелья", String.valueOf(fx.size()));
        int yy = y + Plates.HEAD + 1;
        boolean blink = (System.currentTimeMillis() / 350) % 2 == 0;
        java.util.Set<String> keep = new java.util.HashSet<>();
        for (int i = 0; i < fx.size(); i++) {
            Mc.Fx f = fx.get(i);
            keep.add(f.name());
            int col = f.color() | 0xFF000000;
            int mx = fxMax.merge(f.name(), Math.max(1, f.ticks()), Math::max);
            Plates.tile(g, x + 6, yy + 3, 18, false);
            if (f.sprite() != null) g.sprite(f.sprite(), x + 8, yy + 5, 14, 14); else Plates.bottle(g, x + 10, yy + 7, col);
            boolean low = f.ticks() >= 0 && f.ticks() < 200;
            String t = f.ticks() < 0 ? "∞" : time(f.ticks() / 20);
            int cw = g.width(t) + 10;
            String name = Plates.fit(g, f.name() + (f.amp() > 0 ? " " + roman(f.amp() + 1) : ""), w - 30 - cw - 12);
            g.text(name, x + 30, yy + 4, f.bad() ? 0xFFFCA5A5 : Plates.TXT);
            Plates.capsule(g, t, x + w - 7, yy + 5, low ? (blink ? 1 : 0) : 0);
            int barCol = low ? Plates.RED : f.bad() ? 0xFFF87171 : Plates.mix(col, 0xFFA78BFA, 0.55);
            if (f.ticks() >= 0) Plates.bar(g, x + 30, yy + 15, w - 30 - cw - 14, 3, f.ticks() / (double) mx, barCol);
            else Plates.bar(g, x + 30, yy + 15, w - 30 - cw - 14, 3, 1, barCol);
            if (i < fx.size() - 1) g.fill(x + 6, yy + Plates.ROW, x + w - 6, yy + Plates.ROW + 1, Plates.LINE);
            yy += Plates.ROW;
        }
        fxMax.keySet().retainAll(keep);
        g.pop();
    }
    private static String timeMs(int s) { return s >= 60 ? s / 60 + "m" + (s % 60 < 10 ? "0" : "") + s % 60 + "s" : s + "s"; }

    private static String roman(int n) { return n <= 10 ? new String[] { "", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X" }[n] : "" + n; }
    private static String time(int s) { return s / 60 + ":" + (s % 60 < 10 ? "0" : "") + s % 60; }

    private static float trailHp = -1; private static Object trailOf;
    private static void targetHud(Gx g) {
        Object t = Mc.lookedAt();
        if (t == null || !Mc.alive(t)) { t = lastTarget; if (t == null || !Mc.alive(t) || System.currentTimeMillis() - lastHitAt > 5000) return; }
        float hp = Mc.entityHp(t), max = Math.max(1, Mc.entityMaxHp(t));
        if (trailOf != t || trailHp < hp) { trailOf = t; trailHp = hp; } else trailHp += (hp - trailHp) * 0.06f;
        int w = 196, h = 52;
        Object hand = Mc.heldItem(t);
        int full = w + (hand != null ? 34 : 0);
        int[] p = HudLayout.pos("target_hud", Math.round(full * PK), Math.round(h * PK));
        g.push(PK);
        int x = Math.round(p[0] / PK), y = Math.round(p[1] / PK);
        Plates.card(g, x, y, w, h);
        // голова в фиолетовой рамке
        g.round(x + 6, y + 6, 40, 40, 0xFFB794FF);
        g.round(x + 7, y + 7, 38, 38, 0xFF1C1929);
        if (Mc.isPlayer(t)) g.face(t, x + 8, y + 8, 36);
        else { g.grad(x + 8, y + 8, x + 44, y + 44, 0xFF6D4AE0, 0xFF2A1B5C); String L = Mc.entityName(t).isEmpty() ? "?" : Mc.entityName(t).substring(0, 1).toUpperCase(); g.textBig(L, x + 26 - g.width(L) * 3 / 2, y + 15, 0xFFFFFFFF, 3f); }
        // броня справа сверху
        int ax = x + w - 6;
        for (int i = 0; i < 4; i++) { Object a = Mc.entityArmor(t, i); if (a == null || Mc.empty(a)) continue; ax -= 11; g.push(0.625f); g.item(a, Math.round(ax / 0.625f), Math.round((y + 6) / 0.625f)); g.pop(); }
        String n = Plates.fitB(g, Mc.entityName(t), ax - (x + 52) - 4);
        g.textB(n, x + 52, y + 9, Plates.TXT);
        String hs = (hp == Math.floor(hp) ? String.valueOf((int) hp) : String.format(java.util.Locale.ROOT, "%.1f", hp)) + " HP";
        g.textB(hs, x + 52, y + 22, Plates.TXT);
        int dx = x + 52 + g.widthB(hs) + 5;
        g.round(dx, y + 25, 2, 2, Plates.DIM);
        g.text(Plates.fit(g, String.format(java.util.Locale.ROOT, "Дистанция: %.1f м", Mc.distTo(t)), x + w - 6 - dx - 6), dx + 6, y + 22, Plates.DIM);
        // полоска здоровья со следом урона
        int bx = x + 52, by = y + 36, bw = w - 58;
        double f = Math.min(1, hp / max), tf = Math.min(1, trailHp / max);
        g.round(bx, by, bw, 7, 0x26FFFFFF);
        if (tf > f) g.round(bx, by, Math.max(7, (int) (bw * tf)), 7, 0x90FFFFFF);
        int col = f > 0.35 ? 0xFFA472FF : Plates.mix(Plates.RED, 0xFFA472FF, f / 0.35);
        if (bw * f >= 2) { g.round(bx, by, Math.max(7, (int) (bw * f)), 7, col); g.fill(bx + 3, by + 1, bx + Math.max(4, (int) (bw * f)) - 3, by + 3, 0x40FFFFFF); }
        if (hand != null) {
            int cx = x + w + 5;
            g.round(cx, y + 11, 30, 30, 0xFFB794FF); g.round(cx + 1, y + 12, 28, 28, 0xFF1C1929);
            g.item(hand, cx + 7, y + 18);
        }
        g.pop();
    }

    private static void useProgress(Gx g, int cx, int y) {
        float p = Mc.useProgress();
        if (p < 0) return;
        g.round(cx - 25, y, 50, 4, 0x90000000);
        g.fill(cx - 24, y + 1, cx - 24 + Math.round(48 * Math.min(1, p)), y + 3, p >= 1 ? GREEN : ACC);
    }

    private static int fallDamage(Gx g, int cx, int y) {
        double fd = Mc.fallDistance();
        if (Mc.onGround() || fd < 3.5) return y;
        int dmg = (int) Math.ceil(fd - 3);
        String s = "Падение: −" + (dmg / 2.0) + "❤";
        g.textS(s, cx - g.width(s) / 2, y, dmg >= Mc.hp() ? RED : YELLOW);
        return y + 11;
    }

    private static void totemBar(Gx g) {
        int n = Mc.totems();
        if (n <= 0) return;
        Object st = Mc.totemStack();
        int[] p = HudLayout.pos("totem_bar", 38, 18); int x = p[0], y = p[1];
        g.round(x, y, 38, 18, BG); g.item(st, x + 1, y + 1); g.text("×" + n, x + 19, y + 5, n > 1 ? TEXT : RED);
    }

    private static void saturation(Gx g) {
        String s = String.format("Насыщение %.1f", Mc.saturation());
        int w = g.width(s) + 10; int[] p = HudLayout.pos("saturation_hud", w, 14); int x = p[0], y = p[1];
        g.round(x, y, w, 14, BG); g.text(s, x + 5, y + 3, 0xFFFDBA74);
    }

    private static final java.util.Map<String, long[]> cdStart = new java.util.HashMap<>(); // имя -> [время начала, начальный %*1000]
    private static void cooldowns(Gx g) {
        List<Object[]> rows = new java.util.ArrayList<>(); java.util.Set<String> seen = new java.util.HashSet<>();
        for (Object st : Mc.hotbar()) {
            float c = Mc.cooldown(st); if (c <= 0) continue;
            String n = Mc.itemName(st); if (!seen.add(n)) continue;
            long now = System.currentTimeMillis();
            long[] s0 = cdStart.computeIfAbsent(n, k -> new long[] { now, (long) (c * 1000) });
            double el = (now - s0[0]) / 1000.0, done = s0[1] / 1000.0 - c;
            int left = done > 0.02 ? (int) Math.ceil(el * c / done) : -1;
            rows.add(new Object[] { st, n, left });
        }
        cdStart.keySet().retainAll(seen);
        if (rows.isEmpty()) return;
        int w = 176, h = Plates.HEAD + 1 + rows.size() * Plates.ROW + 2;
        int[] p = HudLayout.pos("cooldowns_hud", Math.round(w * PK), Math.round(h * PK));
        g.push(PK);
        int x = Math.round(p[0] / PK), y = Math.round(p[1] / PK);
        Plates.card(g, x, y, w, h);
        Plates.head(g, x, y, w, "watch", "Откаты", null);
        int yy = y + Plates.HEAD + 1;
        for (int i = 0; i < rows.size(); i++) {
            Object[] r = rows.get(i); int left = (Integer) r[2];
            Plates.tile(g, x + 6, yy + 3, 18, false);
            g.item(r[0], x + 7, yy + 4);
            String tt = left < 0 ? "…" : time(left);
            int cw = g.width(tt) + 10;
            g.text(Plates.fit(g, (String) r[1], w - 30 - cw - 12), x + 30, yy + 8, Plates.TXT);
            Plates.capsule(g, tt, x + w - 7, yy + 6, 2);
            if (i < rows.size() - 1) g.fill(x + 6, yy + Plates.ROW, x + w - 6, yy + Plates.ROW + 1, Plates.LINE);
            yy += Plates.ROW;
        }
        g.pop();
    }

    private static void key(Gx g, int x, int y, int w, int h, String s, boolean down) {
        g.round(x, y, w, h, down ? 0xFFB794FF : 0x2EFFFFFF);
        g.round(x + 1, y + 1, w - 2, h - 2, down ? 0xFF5B3BC4 : 0xFF1C1929);
        g.textB(s, x + w / 2 - g.widthB(s) / 2, y + h / 2 - 4, 0xFFFFFFFF);
    }

    private static void keystrokes(Gx g) {
        int s = 20, gp = 3, kw = 3 * s + 2 * gp, w = 8 + kw + 12 + 78, h = 8 + 2 * s + gp + 8;
        int[] p = HudLayout.pos("keystrokes", Math.round(w * PK), Math.round(h * PK));
        g.push(PK);
        int x = Math.round(p[0] / PK), y = Math.round(p[1] / PK);
        Plates.card(g, x, y, w, h);
        int kx = x + 8, ky = y + 8;
        key(g, kx + s + gp, ky, s, s, "W", Mc.keyDown(87));
        key(g, kx, ky + s + gp, s, s, "A", Mc.keyDown(65));
        key(g, kx + s + gp, ky + s + gp, s, s, "S", Mc.keyDown(83));
        key(g, kx + 2 * (s + gp), ky + s + gp, s, s, "D", Mc.keyDown(68));
        int dx = kx + kw + 6;
        g.fill(dx, y + 8, dx + 1, y + h - 8, Plates.LINE);
        int tx = dx + 7;
        g.iconS("mouse", tx, y + 10, 10, Mc.mouseDown(0) ? Plates.ACC2 : Plates.DIM);
        g.text("ЛКМ:", tx + 13, y + 11, Plates.DIM); g.textB(lClicks.size() + " CPS", tx + 13 + g.width("ЛКМ: "), y + 11, Plates.ACC2);
        g.iconS("mouse", tx, y + h - 20, 10, Mc.mouseDown(1) ? Plates.ACC2 : Plates.DIM);
        g.text("ПКМ:", tx + 13, y + h - 19, Plates.DIM); g.textB(rClicks.size() + " CPS", tx + 13 + g.width("ПКМ: "), y + h - 19, Plates.ACC2);
        g.pop();
    }

    /** Плашка «Прочность брони» (свои вещи). */
    public static void armorPlate(Gx g) {
        Object me = Mc.player(); if (me == null) return;
        String[] names = { "Шлем", "Нагрудник", "Поножи", "Ботинки" };
        List<Object[]> rows = new ArrayList<>();
        for (int i = 0; i < 4; i++) { Object a = Mc.entityArmor(me, i); if (a != null && !Mc.empty(a)) rows.add(new Object[] { a, names[i] }); }
        if (rows.isEmpty()) return;
        int w = 176, h = Plates.HEAD + 1 + rows.size() * Plates.ROW + 2;
        int[] p = HudLayout.pos("armor", Math.round(w * PK), Math.round(h * PK));
        g.push(PK);
        int x = Math.round(p[0] / PK), y = Math.round(p[1] / PK);
        Plates.card(g, x, y, w, h);
        Plates.head(g, x, y, w, "shield", "Прочность брони", null);
        int yy = y + Plates.HEAD + 1;
        for (int i = 0; i < rows.size(); i++) {
            Object a = rows.get(i)[0];
            Plates.tile(g, x + 6, yy + 3, 18, false);
            g.item(a, x + 7, yy + 4);
            float d = Mc.durability(a);
            String pc = d < 0 ? "∞" : Math.round(d * 100) + "%";
            int cw = Plates.capsule(g, pc, x + w - 7, yy + 6, d >= 0 && d < 0.2f ? 1 : 0);
            g.text((String) rows.get(i)[1], x + 30, yy + 4, Plates.TXT);
            int bw = w - 30 - cw - 14;
            int col = d < 0 ? 0xFFA472FF : d < 0.2f ? Plates.RED : d < 0.5f ? 0xFFFACC15 : 0xFFA472FF;
            Plates.bar(g, x + 30, yy + 15, bw, 3, d < 0 ? 1 : d, col);
            if (i < rows.size() - 1) g.fill(x + 6, yy + Plates.ROW, x + w - 6, yy + Plates.ROW + 1, Plates.LINE);
            yy += Plates.ROW;
        }
        g.pop();
    }

    private static void playersNear(Gx g) {
        List<Mc.Near> ps = Mc.nearPlayers(Modules.get("players_near").s("radius").num);
        if (ps.isEmpty()) return;
        int n = Math.min((int) Modules.get("players_near").s("max").num, ps.size()), w = 130;
        int[] pos = HudLayout.pos("players_near", w, 22 + n * 12); int x = pos[0], y = pos[1];
        box(g, x, y, w, 22 + n * 12, "Игроки рядом");
        int yy = y + 21;
        for (int i = 0; i < n; i++) {
            Mc.Near p = ps.get(i);
            g.face(p.player(), x + 6, yy - 1, 9);
            String name = p.name(); if (g.width(name) > 70) name = name.substring(0, 11) + "…";
            g.text(name, x + 18, yy, TEXT);
            String d = (int) p.dist() + "м";
            g.text(d, x + w - 6 - g.width(d), yy, p.dist() < 8 ? RED : DIM);
            yy += 12;
        }
    }

    private static void hotkeys(Gx g) {
        List<String[]> rows = new ArrayList<>();
        for (Module m : Modules.ALL) if (m.key >= 0) rows.add(new String[] { m.name, Keys.name(m.key) });
        rows.add(new String[] { "Меню", "Прав. Shift" });
        rows.add(new String[] { "Зум", Keys.name(Modules.zoomKey) });
        for (String[] b : MogBinds.list()) rows.add(b);
        int w = 140;
        int[] p = HudLayout.pos("hotkeys", w, 22 + rows.size() * 11); int x = p[0], y = p[1];
        box(g, x, y, w, 22 + rows.size() * 11, "Клавиши");
        int yy = y + 21;
        for (String[] r : rows) {
            String a = r[0]; if (g.width(a) > 90) a = a.substring(0, 14) + "…";
            g.text(a, x + 6, yy, TEXT); g.text(r[1], x + w - 6 - g.width(r[1]), yy, ACC); yy += 11;
        }
    }

    private static void tnt(Gx g) {
        for (double[] t : Mc.tnts()) {
            double[] s = Mc.project(t[0], t[1] + 1.2, t[2]);
            if (s == null) continue;
            s = new double[] { s[0] / HudLayout.K, s[1] / HudLayout.K };
            String txt = String.format("%.1fс", t[3] / 20.0);
            int tw = g.width(txt) + 8, x = (int) s[0] - tw / 2, y = (int) s[1];
            g.round(x, y, tw, 12, BG);
            g.text(txt, x + 4, y + 2, t[3] < 20 ? RED : t[3] < 40 ? YELLOW : TEXT);
        }
    }

    private static void jumpCircles(Gx g) {
        long now = System.currentTimeMillis();
        int mode = Modules.get("jump_circles").s("color").mode;
        for (Iterator<double[]> it = circles.iterator(); it.hasNext(); ) {
            double[] c = it.next();
            double age = (now - c[3]) / 900.0;
            if (age >= 1) { it.remove(); continue; }
            double r = 0.3 + age * 1.2; int alpha = (int) (255 * (1 - age));
            for (int i = 0; i < 48; i++) {
                double a = i * Math.PI * 2 / 48;
                double[] s = Mc.project(c[0] + Math.cos(a) * r, c[1] + 0.02, c[2] + Math.sin(a) * r);
                if (s == null) continue;
                int col = mode == 0 ? 0xA855F7 : mode == 1 ? 0x22D3EE : mode == 2 ? 0xFFFFFF : java.awt.Color.HSBtoRGB((float) (i / 48.0 + age), .7f, 1f) & 0xFFFFFF;
                g.fill((int) s[0] - 1, (int) s[1] - 1, (int) s[0] + 1, (int) s[1] + 1, (alpha << 24) | col);
            }
        }
    }
    public static void notifyMark(boolean placed) { notify(placed ? "Метка поставлена — друзья её видят" : "Метка убрана"); }
}
