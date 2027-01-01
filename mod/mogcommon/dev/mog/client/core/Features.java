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
    private static boolean chatSet;
    /** Маленький чат: держим размер чата из настройки; выключили модуль — возвращаем обычный. */
    private static void chatSize() {
        try {
            if (Modules.on("small_chat")) {
                double v = Modules.get("small_chat").s("scale").num;
                if (Math.abs(Mc.chatScale() - v) > 0.001) Mc.setChatScale(v);
                chatSet = true;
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
    private static boolean pauseWas, nextWas;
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
            boolean p = Mc.keyDown(284), n = Mc.keyDown(267); // Pause, Page Down
            if (p && !pauseWas) Bridge.command("toggle");
            if (n && !nextWas) Bridge.command("next");
            pauseWas = p; nextWas = n;
        }
    }

    public static void tick() {
        if (Mc.inGame() && Modules.on("armor_notifier")) armorNotifier();
        if (!Mc.inGame()) return;
        sounds();
        chatSize();
        Emotes.tick();
        long now = System.currentTimeMillis();
        // цель умерла сразу после удара — эффект убийства
        if (lastTarget != null) {
            if (!Mc.alive(lastTarget) && now - lastHitAt < 1500) {
                if (Modules.on("kill_effect")) killEffect(lastTargetPos != null ? lastTargetPos : Mc.entityPos(lastTarget));
                lastTarget = null;
            } else if (now - lastHitAt > 8000) lastTarget = null;
            else lastTargetPos = Mc.entityPos(lastTarget);
        }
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
        if (Modules.on("tnt_timer")) tnt(g);
        if (Modules.on("potions")) potions(g);
        if (Modules.on("target_hud")) targetHud(g);
        if (Modules.on("use_progress")) useProgress(g, cx, cy + 14);
        int below = cy + 22;
        if (Modules.on("fall_damage")) below = fallDamage(g, cx, below);
        if (Modules.on("hits") && combo > 1) { String s = combo + " удара"; g.textS(s, cx - g.width(s) / 2, below, YELLOW); below += 11; }
        if (Modules.on("totem_bar")) totemBar(g);
        if (Modules.on("saturation_hud")) saturation(g);
        if (Modules.on("cooldowns_hud")) cooldowns(g);
        if (Modules.on("keystrokes")) keystrokes(g);
        if (Modules.on("players_near")) playersNear(g);
        if (Modules.on("hotkeys")) hotkeys(g);
        if (Modules.get("launcher_music").s("hud").bool) {
            // островок музыки — справа от водяного знака (или сверху по центру, если знак выключен)
            int ih = HudLayout.wmX >= 0 ? Math.max(14, Math.round(HudLayout.wmH)) : 16;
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
        g.round(x, y, w, h, BG);
        if (title != null) { g.round(x + 5, y + 5, 2, 8, ACC); g.text(title, x + 11, y + 5, TEXT); g.fill(x + 5, y + 16, x + w - 5, y + 17, 0x18FFFFFF); }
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

    private static void potions(Gx g) {
        List<Mc.Fx> fx = new java.util.ArrayList<>(Mc.effects());
        fx.removeIf(f -> f.ticks() < 0 && dev.mog.client.MogSettings.fullbright); // ночное зрение от «Яркости» не показываем
        if (fx.isEmpty()) return;
        int w = 120, hgt = 22 + fx.size() * 12;
        int[] p = HudLayout.pos("potions", w, hgt); int x = p[0], y = p[1];
        box(g, x, y, w, hgt, "Эффекты");
        int yy = y + 21;
        for (Mc.Fx f : fx) {
            g.fill(x + 6, yy + 2, x + 10, yy + 6, f.color() | 0xFF000000);
            String name = f.name() + (f.amp() > 0 ? " " + roman(f.amp() + 1) : "");
            if (g.width(name) > 74) name = name.substring(0, Math.min(name.length(), 12)) + "…";
            g.text(name, x + 14, yy, f.bad() ? 0xFFFCA5A5 : TEXT);
            String t = f.ticks() < 0 ? "∞" : time(f.ticks() / 20);
            g.text(t, x + w - 6 - g.width(t), yy, f.ticks() >= 0 && f.ticks() < 200 ? RED : DIM);
            yy += 12;
        }
    }

    private static String roman(int n) { return n <= 10 ? new String[] { "", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X" }[n] : "" + n; }
    private static String time(int s) { return s / 60 + ":" + (s % 60 < 10 ? "0" : "") + s % 60; }

    private static void targetHud(Gx g) {
        Object t = Mc.lookedAt();
        if (t == null || !Mc.alive(t)) { t = lastTarget; if (t == null || !Mc.alive(t) || System.currentTimeMillis() - lastHitAt > 5000) return; }
        float hp = Mc.entityHp(t), max = Math.max(1, Mc.entityMaxHp(t));
        // компактно, как в Pulse: голова, ник, ХП и тонкая полоска
        int w = 92, h = 20;
        int[] p = HudLayout.pos("target_hud", w, h); int x = p[0], y = p[1];
        g.round(x, y, w, h, BG);
        if (Mc.isPlayer(t)) g.face(t, x + 4, y + 4, 12); else g.round(x + 4, y + 4, 12, 12, 0xFF2A2140);
        int col = hp / max > .5f ? GREEN : hp / max > .25f ? YELLOW : RED;
        String hs = hp == Math.floor(hp) ? String.valueOf((int) hp) : String.format("%.1f", hp);
        int hw = g.width(hs);
        String n = Mc.entityName(t); while (g.width(n) > w - 30 - hw - 4 && n.length() > 3) n = n.substring(0, n.length() - 1);
        g.text(n, x + 20, y + 3, TEXT);
        g.text(hs, x + w - 5 - hw, y + 3, col);
        g.round(x + 20, y + 14, w - 25, 2, 0x30FFFFFF);
        g.round(x + 20, y + 14, Math.max(2, Math.round((w - 25) * Math.min(1, hp / max))), 2, col);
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

    private static void cooldowns(Gx g) {
        int cnt = 0; for (Object st : Mc.hotbar()) if (Mc.cooldown(st) > 0) cnt++;
        if (cnt == 0) return;
        int[] p = HudLayout.pos("cooldowns_hud", cnt * 20, 20);
        int xx = p[0] + cnt * 20, y = p[1];
        for (Object st : Mc.hotbar()) {
            float c = Mc.cooldown(st);
            if (c <= 0) continue;
            g.round(xx - 18, y, 18, 20, BG); g.item(st, xx - 17, y + 1);
            g.fill(xx - 17, y + 17, xx - 17 + Math.round(16 * (1 - c)), y + 19, ACC);
            xx -= 20;
        }
    }

    private static void key(Gx g, int x, int y, int w, int h, String s, boolean down) {
        g.round(x, y, w, h, down ? 0xD08B5CF6 : BG);
        g.text(s, x + w / 2 - g.width(s) / 2, y + h / 2 - 4, down ? 0xFFFFFFFF : TEXT);
    }

    private static void keystrokes(Gx g) {
        int s = 20, gp = 2;
        int[] p = HudLayout.pos("keystrokes", 3 * s + 2 * gp, 3 * (s + gp) + 10); int x = p[0], y = p[1];
        key(g, x + s + gp, y, s, s, "W", Mc.keyDown(87));
        key(g, x, y + s + gp, s, s, "A", Mc.keyDown(65));
        key(g, x + s + gp, y + s + gp, s, s, "S", Mc.keyDown(83));
        key(g, x + 2 * (s + gp), y + s + gp, s, s, "D", Mc.keyDown(68));
        int bw = (3 * s + 2 * gp - gp) / 2;
        key(g, x, y + 2 * (s + gp), bw, s, lClicks.size() + " CPS", Mc.mouseDown(0));
        key(g, x + bw + gp, y + 2 * (s + gp), bw, s, rClicks.size() + " CPS", Mc.mouseDown(1));
        key(g, x, y + 3 * (s + gp), 3 * s + 2 * gp, 10, "—", Mc.keyDown(32));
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
