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
        try { if (Modules.on("hit_sound")) { Module hs = Modules.get("hit_sound"); String[] ids = { "block.note_block.bell", "entity.experience_orb.pickup", "block.amethyst_block.hit", "ui.button.click", "block.glass.break", "block.anvil.land" }; Mc.uiSound(ids[hs.s("sound").mode], 1f + (float) (Math.random() * 0.15), (float) hs.s("volume").num); } } catch (Throwable ignored) {}
        try { if (lastTargetPos != null) WorldFx.onHitAt(lastTargetPos[0], lastTargetPos[1] + Mc.entityHeight(entity) * 0.6, lastTargetPos[2]); } catch (Throwable ignored) {}
        combo = now - comboAt < 2500 ? combo + 1 : 1; comboAt = now;
        if (Modules.on("particles")) {
            Module m = Modules.get("particles");
            String kind = new String[] { "crit", "heart", "magic", "flame", "happy", "end_rod", "note", "snow", "glow", "cherry" }[m.s("type").mode];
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
        Streamer.tick();
        FreeLook.tick();
        Skins.tick();
        winterTick();
        Presets.tick();
        ModList.tick();
        if (Mc.inGame() && Modules.on("armor_notifier")) armorNotifier();
        if (!Mc.inGame()) { invPrev = null; return; }
        try { deathMarker(); float hpn = Mc.hp(); if (hpWas >= 0 && hpn < hpWas) hurtAt = System.currentTimeMillis(); hpWas = hpn; } catch (Throwable ignored) {}
        try { pickupTick(); } catch (Throwable ignored) {}
        try { hitColorTick(); } catch (Throwable ignored) {}
        try { effectTick(); } catch (Throwable ignored) {}
        try { consumeTick(); } catch (Throwable ignored) {}
        try { clientColorTick(); } catch (Throwable ignored) {}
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
        if (Modules.on("trails") && Mc.moving() && Modules.get("trails").s("type").mode < 4) {
            double[] p = Mc.myPos();
            String k = new String[] { "end_rod", "flame", "cloud", "heart" }[Modules.get("trails").s("type").mode];
            Mc.particle(k, p[0] + (Math.random() - .5) * .3, p[1] + .1, p[2] + (Math.random() - .5) * .3, 0, 0.01, 0);
        }
        // светлячки
        if (Modules.on("world_particles")) {
            double[] p = Mc.myPos(); int n = (int) Modules.get("world_particles").s("amount").num;
            for (int i = 0; i < n; i++) if (Math.random() < 0.35)
                switch (Modules.get("world_particles").s("type").mode) {
                    case 1 -> {} // снег рисует Snow — гладкие снежинки
                    case 2 -> Mc.particle("cherry", p[0] + (Math.random() - .5) * 16, p[1] + 3 + Math.random() * 5, p[2] + (Math.random() - .5) * 16, 0, 0, 0);
                    case 3 -> Mc.particle("end_rod", p[0] + (Math.random() - .5) * 16, p[1] + Math.random() * 5, p[2] + (Math.random() - .5) * 16, 0, 0.002, 0);
                    case 4 -> Mc.particle("happy", p[0] + (Math.random() - .5) * 16, p[1] + Math.random() * 5, p[2] + (Math.random() - .5) * 16, 0, 0, 0);
                    case 5 -> Mc.particle("note", p[0] + (Math.random() - .5) * 16, p[1] + Math.random() * 5, p[2] + (Math.random() - .5) * 16, Math.random(), 0, 0);
                    default -> Mc.particle("firefly", p[0] + (Math.random() - .5) * 16, p[1] + Math.random() * 5, p[2] + (Math.random() - .5) * 16, 0, 0, 0);
                }
        }
        if (Modules.on("weather")) {
            int wm = Modules.get("weather").s("mode").mode; double[] wp = Mc.myPos();
            switch (wm) {
                case 1 -> Mc.setWeather(1f, 0f);
                case 2 -> Mc.setWeather(1f, 1f);
                case 6 -> { Mc.setWeather(0f, 0f); for (int i = 0; i < 9; i++) Mc.particle("leaf", wp[0] + (Math.random() - .5) * 22, wp[1] + 3 + Math.random() * 9, wp[2] + (Math.random() - .5) * 22, 0.02, -0.03, 0.01); }
                case 3, 4, 5 -> Mc.setWeather(0f, 0f); // снежинки рисует Snow (гладкие, не пиксельные)
                default -> Mc.noRain();
            }
        }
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
                System.out.println("[MOG] убийство: " + Mc.entityName(lastTarget)); sessKills++;
                Module ke = Modules.get("kill_effect");
                boolean who = Mc.isPlayer(lastTarget) ? ke.s("players").bool : Mc.isEnemy(lastTarget) ? ke.s("mobs").bool : ke.s("animals").bool;
                if (ke.on() && who) {
                    double[] pos = lastTargetPos != null ? lastTargetPos : Mc.entityPos(lastTarget);
                    int kt = ke.s("type").mode, da = ke.s("death").mode;
                    if (kt == 11) bukhanka(lastTarget, pos);
                    else if (kt == 0 && ke.s("flee").bool) flee(lastTarget, pos);
                    else { if (da > 0) deathAnim(lastTarget, pos, da); killEffect(pos); }
                }
                lastTarget = null;
            } else if (now - lastHitAt > 8000) lastTarget = null;
            else lastTargetPos = Mc.entityPos(lastTarget);
        }
    }

    /** «Буханка»: убитый идёт дальше от тебя, за ним приезжает УАЗ. */
    private static void bukhanka(Object victim, double[] p) {
        Object g = Mc.ghost(victim);
        // идёт поперёк взгляда: машина подъезжает сбоку, дверь со стороны игрока — всё видно
        double[] me = Mc.myPos(); double dx = p[0] - me[0], dz = p[2] - me[2];
        Bukhanka.start(p[0], p[1], p[2], -dz, dx, g);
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
    // ---------- анимации смерти: отброс, телекинез, на колени, растворение ----------
    private static final java.util.List<Object[]> dying = new java.util.ArrayList<>(); // ghost, start, x,y,z, dx,dz, yaw, mode
    private static void deathAnim(Object victim, double[] p, int mode) {
        Object g = Mc.ghost(victim); if (g == null) return;
        double[] me = Mc.myPos(); double dx = p[0] - me[0], dz = p[2] - me[2], l = Math.max(0.01, Math.hypot(dx, dz)); dx /= l; dz /= l;
        dying.add(new Object[] { g, System.currentTimeMillis(), p[0], p[1], p[2], dx, dz, (float) Math.toDegrees(Math.atan2(dx, -dz)), mode });
    }
    public static void deathTest(Object v, int mode) { deathAnim(v, Mc.entityPos(v), mode); }
    static void dyingTick() {
        long now = System.currentTimeMillis();
        for (java.util.Iterator<Object[]> it = dying.iterator(); it.hasNext(); ) {
            Object[] d = it.next(); double t = (now - (Long) d[1]) / 1000.0; int mode = (Integer) d[8];
            double x = (Double) d[2], y = (Double) d[3], z = (Double) d[4], dx = (Double) d[5], dz = (Double) d[6]; float yaw = (Float) d[7];
            double dur = mode == 1 ? 1.1 : mode == 2 ? 1.8 : mode == 3 ? 1.6 : 1.6;
            if (t >= dur) {
                for (int i = 0; i < 25; i++) try { Mc.particle(mode == 2 ? "soul" : "cloud", x + (Math.random() - .5), y + Math.random() * 1.5, z + (Math.random() - .5), 0, 0.05, 0); } catch (Throwable ignored) {}
                Mc.ghostRemove(d[0]); it.remove(); continue;
            }
            double k = t / dur;
            switch (mode) {
                case 1 -> { // отброс: улетает от тебя по дуге и кувыркается
                    double fly = 1 - Math.pow(1 - k, 2);
                    Mc.ghostMove(d[0], x + dx * 5 * fly, y + 1.6 * Math.sin(Math.PI * Math.min(1, k * 1.1)), z + dz * 5 * fly, yaw + (float) (720 * k), 0f);
                }
                case 2 -> { // телекинез: поднимается и крутится, из него летят души
                    double up = 2.8 * (k * k * (3 - 2 * k));
                    Mc.ghostMove(d[0], x + Math.sin(t * 9) * 0.05, y + up, z + Math.cos(t * 9) * 0.05, yaw + (float) (540 * k * k), 0f);
                    if (Math.random() < 0.6) try { Mc.particle("soul", x + (Math.random() - .5) * .6, y + up + Math.random() * 1.6, z + (Math.random() - .5) * .6, 0, 0.04, 0); } catch (Throwable ignored) {}
                }
                case 3 -> { // падает на колени и опускается
                    double down = Math.min(1, k * 2.2) * 0.55 + Math.max(0, k - 0.6) * 1.8;
                    Mc.ghostMove(d[0], x, y - down, z, yaw, 0f);
                }
                default -> { // растворение: уходит в землю, поднимаются искры
                    Mc.ghostMove(d[0], x, y - 1.9 * k * k, z, yaw, 0f);
                    if (Math.random() < 0.8) try { Mc.particle(Math.random() < .5 ? "end_rod" : "magic", x + (Math.random() - .5) * .7, y + Math.random() * 1.8 * (1 - k), z + (Math.random() - .5) * .7, 0, 0.06, 0); } catch (Throwable ignored) {}
                }
            }
        }
    }
    static void fleeTick() {
        try { dyingTick(); } catch (Throwable ignored) {}
        long now = System.currentTimeMillis();
        for (java.util.Iterator<Object[]> it = fleeing.iterator(); it.hasNext(); ) {
            Object[] f = it.next(); double t = (now - (Long) f[1]) / 1000.0;
            if (t >= WALK + WorldFx.DIVE) { Mc.ghostRemove(f[0]); it.remove(); continue; }
            double d = WALK_SPEED * t;
            Mc.ghostMove(f[0], (Double) f[2] + (Double) f[5] * d, (Double) f[3], (Double) f[4] + (Double) f[6] * d, (Float) f[7], 0.6f);
        }
    }

    /** Новые эффекты убийства (частицы). */
    private static void killFx2(int t, double[] p) {
        double x = p[0], y = p[1], z = p[2];
        switch (t) {
            case 4 -> { // заморозка: ледяной взрыв
                for (int i = 0; i < 70; i++) { double a = Math.random() * Math.PI * 2, s = .05 + Math.random() * .35; Mc.particle(i % 3 == 0 ? "snow" : i % 3 == 1 ? "cloud" : "end_rod", x, y + Math.random() * 1.9, z, Math.cos(a) * s, Math.random() * .25, Math.sin(a) * s); }
                Mc.uiSound("block.glass.break", 0.8f, 0.9f);
            }
            case 5 -> { // сингулярность: частицы стягиваются в точку
                for (int i = 0; i < 90; i++) { double a = Math.random() * Math.PI * 2, r = 1.5 + Math.random() * 1.5, yy = (Math.random() - .5) * 2; Mc.particle(i % 2 == 0 ? "glow" : "magic", x + Math.cos(a) * r, y + 1 + yy, z + Math.sin(a) * r, -Math.cos(a) * r * .12, -yy * .12, -Math.sin(a) * r * .12); }
                Mc.particle("explosion", x, y + 1, z, 0, 0, 0);
            }
            case 6 -> { // феникс: огненная спираль вверх
                for (int i = 0; i < 80; i++) { double a = i * 0.45, r = 0.6 + i * 0.006; Mc.particle(i % 4 == 0 ? "lava" : "flame", x + Math.cos(a) * r, y + i * 0.035, z + Math.sin(a) * r, 0, 0.05, 0); }
            }
            case 7 -> { for (int i = 0; i < 60; i++) { double a = Math.random() * Math.PI * 2, s = .05 + Math.random() * .3; Mc.particle(i % 2 == 0 ? "lava" : "heart", x, y + 1, z, Math.cos(a) * s, Math.random() * .3, Math.sin(a) * s); } }
            case 10 -> { // дух: привидение поднимается вверх
                for (int i = 0; i < 50; i++) Mc.particle(i % 3 == 0 ? "soul" : "cloud", x + (Math.random() - .5) * .5, y + Math.random() * 1.8, z + (Math.random() - .5) * .5, 0, .08 + Math.random() * .08, 0);
                Mc.particle("end_rod", x, y + 1, z, 0, .1, 0);
            }
            case 9 -> { // ударная волна: два расходящихся кольца
                for (int k = 0; k < 2; k++) for (int i = 0; i < 48; i++) { double a = i * Math.PI * 2 / 48, s = k == 0 ? .45 : .28; Mc.particle(k == 0 ? "end_rod" : "cloud", x, y + .15 + k * .5, z, Math.cos(a) * s, 0, Math.sin(a) * s); }
                Mc.particle("explosion", x, y + 1, z, 0, 0, 0);
            }
            default -> { for (int i = 0; i < 60; i++) { double a = Math.random() * Math.PI * 2, s = .05 + Math.random() * .3; Mc.particle("end_rod", x, y + 1, z, Math.cos(a) * s, Math.random() * .3, Math.sin(a) * s); } }
        }
    }

    private static final int[] GLOW = { 0, 0xFFFFFF, 0xFF3B3B, 0xFF8A1F, 0xFFE03B, 0x3BFF6A, 0x3BD8FF, 0x3B6BFF, 0xA855F7, 0xFF6FD8, -1 };
    /** Цвет контура предмета в руке (0 — без контура). hand: 0 — правая, 1 — левая. */
    public static volatile String dbg = "";
    public static int handGlowColor(int hand) {
        try {
            Module m = Modules.get("hand_glow");
            if (!m.on() || !m.s(hand == 0 ? "main" : "off").bool) return 0;
            int mode = m.s("color").mode;
            if (hand == 1 && m.s("color2").mode > 0) mode = m.s("color2").mode - 1;
            int c = mode == 0 ? Plates.ACC & 0xFFFFFF : GLOW[mode] == -1 ? java.awt.Color.HSBtoRGB((System.currentTimeMillis() % 3000) / 3000f, 0.8f, 1f) & 0xFFFFFF : GLOW[mode];
            return 0xFF000000 | c;
        } catch (Throwable e) { return 0; }
    }

    private static int winterKey = -1;
    /** «Зимний мир»: 0 — выкл, иначе сила снега (0..1), для цвета травы и листвы. */
    public static float winter() {
        try { if (Modules.on("weather") && Modules.get("weather").s("mode").mode == 5) return (float) (Modules.get("weather").s("frost").num / 100.0); } catch (Throwable ignored) {}
        return 0;
    }
    /** Подкрасить цвет травы/листвы/воды под зиму. kind: 0 — трава и листья, 1 — вода. */
    public static int winterColor(int orig, int kind) {
        float f = winter(); if (f <= 0) return orig;
        int target = kind == 1 ? 0x8FC3E6 : 0xEEF4F8;
        if (kind == 1) f *= 0.6f;
        int r = (int) ((orig >> 16 & 255) + ((target >> 16 & 255) - (orig >> 16 & 255)) * f), g = (int) ((orig >> 8 & 255) + ((target >> 8 & 255) - (orig >> 8 & 255)) * f), b = (int) ((orig & 255) + ((target & 255) - (orig & 255)) * f);
        return (orig & 0xFF000000) | r << 16 | g << 8 | b;
    }
    private static void winterTick() {
        int k = Math.round(winter() * 100);
        if (k != winterKey) { if (winterKey != -1) Mc.reloadChunks(); winterKey = k; }
    }

    /** «Рука и меч»: двигать этот предмет? (по умолчанию — только оружие, остальное стоит стандартно) */
    public static boolean handApplies(Object stack) {
        try {
            if (Modules.get("custom_hand").s("apply").mode == 1) return true;
            if (ViewModel.has(ViewModel.cat(stack), "")) return true;
            String k = Mc.itemKey(stack);
            return k.endsWith("_sword") || k.endsWith("_axe") || k.equals("mace") || k.equals("trident");
        } catch (Throwable e) { return true; }
    }

    /** «Эффект тотема»: вызывает мод, когда у тебя сработал тотем. true — спрятать ванильный тотем на экране. */
    public static boolean onTotem() {
        if (!Modules.on("totem_effect")) return false;
        try {
            Module m = Modules.get("totem_effect"); double[] p = Mc.myPos();
            totemFx(p[0], p[1], p[2]);
            return m.s("hide_vanilla").bool;
        } catch (Throwable e) { return false; }
    }
    /** Эффект тотема в точке (у себя или у другого игрока). */
    static void totemFx(double x, double y, double z) {
        try {
            Module m = Modules.get("totem_effect");
            switch (m.s("type").mode) {
                case 0 -> { for (int i = 0; i < 120; i++) { double a = i * 0.35, r = 0.9 - i * 0.004; Mc.particle(i % 3 == 0 ? "lava" : "flame", x + Math.cos(a) * r, y + i * 0.022, z + Math.sin(a) * r, Math.cos(a) * 0.05, 0.08, Math.sin(a) * 0.05); } }
                case 1 -> { for (int k = 0; k < 4; k++) for (int i = 0; i < 18; i++) { double a = k * Math.PI / 2 + i * 0.1; Mc.particle("magic", x + Math.cos(a) * (1.4 - i * 0.07), y + 0.2 + i * 0.09, z + Math.sin(a) * (1.4 - i * 0.07), 0, 0, 0); } for (int i = 0; i < 40; i++) { double a = i * Math.PI * 2 / 40; Mc.particle("glow", x + Math.cos(a) * 1.2, y + 0.1, z + Math.sin(a) * 1.2, 0, 0, 0); } }
                case 2 -> { for (int i = 0; i < 80; i++) Mc.particle(i % 2 == 0 ? "end_rod" : "magic", x + (Math.random() - .5) * 1.4, y + Math.random() * 2, z + (Math.random() - .5) * 1.4, (Math.random() - .5) * .6, 0, (Math.random() - .5) * .6); }
                case 3 -> { for (int i = 0; i < 70; i++) { double a = Math.random() * Math.PI * 2; Mc.particle("soul", x + Math.cos(a) * .5, y + Math.random() * 1.8, z + Math.sin(a) * .5, Math.cos(a) * .08, .12, Math.sin(a) * .08); } }
                default -> {}
            }
        } catch (Throwable ignored) {}
    }

    private static void killEffect(double[] p) {
        int t = Modules.get("kill_effect").s("type").mode;
        if (t == 0) { WorldFx.onKill(p[0], p[1], p[2]); return; }
        if (t >= 4) { killFx2(t, p); return; }
        String k = t == 1 ? "soul" : t == 2 ? "totem" : "heart";
        for (int i = 0; i < 40; i++) {
            double a = Math.random() * Math.PI * 2, s = .1 + Math.random() * .25;
            Mc.particle(k, p[0], p[1] + 1, p[2], Math.cos(a) * s, Math.random() * .4, Math.sin(a) * s);
        }
    }

    // ---------------- отрисовка HUD ----------------
    // ---------- цвет клиента ----------
    private static int ccMode = -1;
    private static void clientColorTick() {
        int[][] c = { { 0xFF8B5CF6, 0xFFB79CFF }, { 0xFFEC4899, 0xFFF9A8D4 }, { 0xFF22D3EE, 0xFFA5F3FC }, { 0xFFEF4444, 0xFFFCA5A5 }, { 0xFF22C55E, 0xFF86EFAC }, { 0xFFF97316, 0xFFFDBA74 }, { 0xFFE5E7EB, 0xFFFFFFFF } };
        int m = Modules.on("client_color") ? Modules.get("client_color").s("color").mode : 0;
        if (m == ccMode) return; ccMode = m;
        Plates.ACC = c[m][0]; Plates.ACC2 = c[m][1];
    }

    // ---------- применение эффектов ----------
    private static final java.util.Map<String, Integer> fxLast = new java.util.HashMap<>();
    private static final List<Object[]> fxPops = new ArrayList<>(); // Fx, start
    private static void effectTick() {
        java.util.Map<String, Integer> now = new java.util.HashMap<>();
        for (Mc.Fx f : Mc.effects()) {
            now.put(f.name(), f.amp());
            Integer was = fxLast.get(f.name());
            if (!fxFirst && (was == null || f.amp() > was) && Modules.on("effect_apply")) {
                fxPops.add(new Object[] { f, System.currentTimeMillis() }); if (fxPops.size() > 4) fxPops.remove(0);
                if (Modules.get("effect_apply").s("sound").bool) Mc.uiSound("block.amethyst_block.chime", 1.4f, 0.6f);
            }
        }
        fxFirst = false;
        fxLast.clear(); fxLast.putAll(now);
    }
    private static boolean fxFirst = true;
    private static void effectPops(Gx g) {
        long now = System.currentTimeMillis();
        double life = Modules.get("effect_apply").s("time").num * 1000;
        fxPops.removeIf(p -> now - (Long) p[1] > life);
        int y = g.h() / 2 - 60;
        for (Object[] p : fxPops) {
            Mc.Fx f = (Mc.Fx) p[0]; double t = (now - (Long) p[1]) / life;
            double in = Math.min(1, t * 6), out = t > 0.8 ? (1 - t) / 0.2 : 1;
            double e = 1 - Math.pow(1 - in, 3);
            float a = (float) Math.max(0, Math.min(1, out));
            String name = f.name() + (f.amp() > 0 ? " " + roman(f.amp() + 1) : "");
            String tm = f.ticks() < 0 ? "∞" : time(f.ticks() / 20);
            int w = 26 + g.widthB(name) + 10 + g.width(tm) + 10, h = 20;
            int x = (int) (g.w() / 2 + 18 + (1 - e) * 30);
            g.push(1f);
            g.round(x, y, w, h, ((int) (0x2C * a) << 24) | 0xFFFFFF);
            g.round(x + 1, y + 1, w - 2, h - 2, ((int) (0xEC * a) << 24) | 0x0D0C12);
            double pulse = 1 + 0.25 * Math.max(0, 1 - in * 1.2);
            int s = (int) (12 * pulse);
            if (f.sprite() != null && a > 0.3) g.sprite(f.sprite(), x + 6 + (12 - s) / 2, y + 4 + (12 - s) / 2, s, s);
            g.textB(name, x + 22, y + 6, ((int) (255 * a) << 24) | 0xFFFFFF);
            g.text(tm, x + w - 8 - g.width(tm), y + 6, ((int) (255 * a) << 24) | (Plates.ACC2 & 0xFFFFFF));
            g.fill(x + 22, y + h - 3, x + 22 + (int) ((w - 30) * (1 - t)), y + h - 2, ((int) (200 * a) << 24) | (Plates.ACC & 0xFFFFFF));
            g.pop();
            y += h + 3;
        }
    }

    // ---------- кто что ест ----------
    private static final java.util.Map<String, Long> eatSeen = new java.util.HashMap<>();
    private static void consumeTick() {
        if (!Modules.on("consume_notifier")) return;
        double r = Modules.get("consume_notifier").s("radius").num;
        long now = System.currentTimeMillis();
        for (Mc.Near n : Mc.nearPlayers(r)) {
            Object st = Mc.usingItem(n.player());
            if (st == null || Mc.empty(st)) continue;
            String k = Mc.itemKey(st);
            if (!(k.contains("golden_apple") || k.contains("potion") || k.equals("chorus_fruit") || k.contains("totem"))) continue;
            String key = n.name() + "|" + k;
            if (now - eatSeen.getOrDefault(key, 0L) < 4000) continue;
            eatSeen.put(key, now);
            notify(n.name() + (k.contains("potion") ? " пьёт " : " ест ") + Mc.itemName(st));
        }
    }

    // ---------- цвет урона ----------
    /** Перекрасить текстуру урона: ставит мод при создании OverlayTexture. */
    public static java.util.function.IntConsumer overlayHook; private static int overlayCur = 0xB2FF0000;
    private static final int[] HIT_COLS = { 0x8B5CF6, 0xF472B6, 0x22D3EE, 0xFFFFFF, 0x4ADE80, 0xFACC15, 0xEF4444, 0xF97316 };
    /** Контур вокруг того, кого только что ударил (цвет из «Подсветка при ударе»), 0 — нет. Только на миг после удара по нему. */
    public static int hitGlowColor(Object entity) {
        if (entity == null) return 0;
        if (entity == lastTarget && Modules.on("hit_color")) {
            Module hm = Modules.get("hit_color");
            if (hm.s("outline").bool && System.currentTimeMillis() - lastHitAt <= hm.s("time").num) return HIT_COLS[hm.s("color").mode];
        }
        return PvpVisuals.glowColor(entity);
    }
    static int hitCol(int i) { return HIT_COLS[Math.max(0, Math.min(HIT_COLS.length - 1, i))]; }
    static long lastHit() { return lastHitAt; }
    static long lastHurt() { return hurtAt; }
    private static void hitColorTick() {
        if (overlayHook == null) return;
        Module hm = Modules.get("hit_color");
        int want = Modules.on("hit_color") && hm.s("tint").bool ? 0xB2000000 | HIT_COLS[hm.s("color").mode] : 0xB2FF0000;
        if (want != overlayCur) { overlayCur = want; overlayHook.accept(want); }
    }

    // ---------- защита от выхода в ПвП ----------
    private static long hurtAt, guardAt; private static float hpWas = -1;
    /** true — выход отменён (идёт бой), нужно нажать ещё раз. */
    public static boolean pvpGuard() {
        if (!Modules.on("pvp_save") || !Mc.inGame()) return false;
        long now = System.currentTimeMillis();
        boolean fight = now - lastHitAt < 20000 || now - hurtAt < 20000;
        if (!fight || now - guardAt < 5000) return false;
        guardAt = now;
        PauseGui.warn = "Ты в ПвП! Нажми «Выйти» ещё раз, если точно хочешь выйти"; PauseGui.warnUntil = now + 5000;
        return true;
    }

    // ---------- клавиши меток ----------
    private static boolean raltWas, quickWas;
    /** 1 — открыть меню меток, 0 — ничего. Ставит быструю метку сам. */
    public static int markKeys() {
        if (!Mc.inGame() || !Modules.on("marks_keys") || !Mc.screenFree()) { raltWas = Mc.keyDown(346); return 0; }
        Module m = Modules.get("marks_keys");
        boolean ra = Mc.keyDown(346); int res = 0;
        if (ra && !raltWas && m.s("ralt").bool) res = 1;
        raltWas = ra;
        int[] keys = { -1, 80, 78, 74, 75, 71 }; int k = keys[m.s("quick").mode];
        boolean q = k > 0 && Mc.keyDown(k);
        if (q && !quickWas) { Waypoints.Wp w = Waypoints.create(); notify("Метка «" + w.name + "» поставлена: " + (int) w.x + " " + (int) w.y + " " + (int) w.z); }
        quickWas = q;
        return res;
    }

    // ---------- метка смерти ----------
    private static boolean deadWas;
    private static void deathMarker() {
        boolean dead = Mc.hp() <= 0;
        if (dead && !deadWas && Modules.on("death_marker")) {
            Waypoints.Wp w = Waypoints.create();
            w.name = "Смерть " + java.time.LocalTime.now().withNano(0).toString().substring(0, 5); w.color = 0xFFF43F5E;
            int n = 0; for (int i = Waypoints.all.size() - 1; i >= 0; i--) if (Waypoints.all.get(i).name.startsWith("Смерть ") && ++n > 3) Waypoints.all.remove(i);
            Waypoints.save();
            notify("Метка смерти поставлена: " + (int) w.x + " " + (int) w.y + " " + (int) w.z);
        }
        deadWas = dead;
    }

    // ---------- подобранные предметы ----------
    private static java.util.Map<String, Integer> invPrev; private static final java.util.Map<String, Object> invIcon = new java.util.HashMap<>();
    private static final List<Object[]> pickups = new ArrayList<>(); // name, count, icon, time
    private static boolean valuable(String key) { return key.contains("netherite") || key.contains("diamond") || key.contains("totem") || key.contains("golden_apple") || key.contains("elytra") || key.contains("shulker") || key.contains("emerald") || key.contains("ancient_debris"); }
    private static void pickupTick() {
        java.util.Map<String, Integer> now = new java.util.HashMap<>();
        for (Object st : Mc.inventory()) { if (st == null || Mc.empty(st)) continue; String n = Mc.itemName(st); now.merge(n, Mc.count(st), Integer::sum); invIcon.put(n, st); }
        if (invPrev != null && Modules.on("pickup_log") && Mc.screenFree()) {
            boolean only = Modules.get("pickup_log").s("donate").bool;
            for (var e : now.entrySet()) {
                int d = e.getValue() - invPrev.getOrDefault(e.getKey(), 0);
                if (d <= 0) continue;
                Object icon = invIcon.get(e.getKey());
                if (only && !valuable(Mc.itemKey(icon))) continue;
                Object[] last = pickups.isEmpty() ? null : pickups.get(pickups.size() - 1);
                if (last != null && last[0].equals(e.getKey()) && System.currentTimeMillis() - (Long) last[3] < 2000) { last[1] = (Integer) last[1] + d; last[3] = System.currentTimeMillis(); }
                else { pickups.add(new Object[] { e.getKey(), d, icon, System.currentTimeMillis() }); if (pickups.size() > 5) pickups.remove(0); }
            }
        }
        invPrev = now;
    }
    private static void pickupLog(Gx g) {
        long now = System.currentTimeMillis();
        pickups.removeIf(p -> now - (Long) p[3] > 3500);
        if (pickups.isEmpty()) return;
        int w = 124, rh = 13, h = pickups.size() * rh + 6;
        int[] p = HudLayout.pos("pickup_log", Math.round(w * PK), Math.round(h * PK));
        g.push(PK);
        int x = Math.round(p[0] / PK), y = Math.round(p[1] / PK) + 3;
        for (Object[] r : pickups) {
            float a = Math.min(1f, (3500 - (now - (Long) r[3])) / 600f);
            int al = (int) (0xEC * a) << 24;
            g.round(x, y, w, rh - 1, al | 0x0D0C12);
            g.push(0.5625f); g.item(r[2], Math.round((x + 4) / 0.5625f), Math.round((y + 1) / 0.5625f)); g.pop();
            g.text("+" + r[1], x + 16, y + 2, ((int) (255 * a) << 24) | 0xB794FF);
            g.text(Plates.fit(g, (String) r[0], w - 22 - g.width("+" + r[1]) - 4), x + 20 + g.width("+" + r[1]), y + 2, ((int) (255 * a) << 24) | 0xF2F0F7);
            y += rh;
        }
        g.pop();
    }

    /** «Просмотр шалкера»: рисует сетку вместо подсказки. true — нарисовали. */
    public static boolean shulkerPreview(Gx g, Object st, int mx, int my) {
        try {
            if (st == null || Mc.empty(st) || !Modules.on("shulker_preview") || !Mc.itemKey(st).contains("shulker_box")) return false;
            List<Object> items = Mc.containerItems(st);
            if (items == null) return false;
            int cols = 9, rows = Math.max(1, (items.size() + 8) / 9), cw = 18, w = cols * cw + 10, h = rows * cw + 22;
            int x = mx + 10, y = my - h - 4;
            if (x + w > g.w()) x = mx - w - 10;
            if (y < 2) y = my + 12;
            g.round(x, y, w, h, 0x2CFFFFFF); g.round(x + 1, y + 1, w - 2, h - 2, 0xF20D0C12);
            g.textB(Plates.fitB(g, Mc.itemName(st), w - 12), x + 6, y + 5, 0xFFFFFFFF);
            for (int i = 0; i < Math.max(items.size(), 27); i++) {
                int cx = x + 5 + (i % 9) * cw, cy = y + 17 + (i / 9) * cw;
                if (i / 9 >= rows) break;
                g.fill(cx, cy, cx + 16, cy + 16, 0x14FFFFFF);
                if (i < items.size() && !Mc.empty(items.get(i))) { g.item(items.get(i), cx, cy); g.itemCount(items.get(i), cx, cy); }
            }
            return true;
        } catch (Throwable e) { return false; }
    }

    /** «Подсветка предметов»: цвет подсветки ячейки или 0. */
    public static int slotHighlight(Object st) {
        try {
            if (st == null || Mc.empty(st) || !Modules.on("item_highlight")) return 0;
            Module m = Modules.get("item_highlight"); String k = Mc.itemKey(st);
            if (m.s("totem").bool && k.contains("totem")) return 0x70FACC15;
            if (m.s("apple").bool && k.contains("golden_apple")) return 0x70F59E0B;
            if (m.s("pearl").bool && k.equals("ender_pearl")) return 0x7022D3EE;
            if (m.s("potion").bool && (k.equals("splash_potion") || k.equals("lingering_potion"))) return 0x70F472B6;
            if (m.s("netherite").bool && (k.startsWith("netherite_") || k.startsWith("diamond_"))) return 0x708B5CF6;
            if (m.s("shulker").bool && k.contains("shulker_box")) return 0x70A78BFA;
        } catch (Throwable ignored) {}
        return 0;
    }

    /** Защита от выброса: можно ли выбросить предмет в руке. */
    public static boolean blockDrop() {
        if (!Modules.on("drop_protect")) return false;
        try {
            Object st = Mc.mainHandItem(); if (st == null || Mc.empty(st)) return false;
            String k = Mc.itemKey(st); Module m = Modules.get("drop_protect");
            boolean weapon = (k.startsWith("netherite_") || k.startsWith("diamond_")) && (k.endsWith("_sword") || k.endsWith("_axe") || k.endsWith("_pickaxe")) || k.equals("mace") || k.equals("trident");
            boolean prec = k.contains("totem") || k.equals("enchanted_golden_apple");
            if (weapon && m.s("weapons").bool || prec && m.s("totems").bool) { notify("Защита: " + Mc.itemName(st) + " не выброшен"); return true; }
        } catch (Throwable ignored) {}
        return false;
    }

    public static void render(Gx g) {
        if (!Mc.inGame() || Mc.hudHidden()) return;
        int w = g.w(), h = g.h(), cx = w / 2, cy = h / 2;
        try { Snow.render(g); } catch (Throwable ignored) {}
        try { if (Modules.on("debuff_notify")) debuff(g); } catch (Throwable ignored) {} HudLayout.flush();
        Rec.render(g);
        if (Modules.on("low_hp")) lowHp(g, w, h);
        if (Modules.on("tnt_timer")) tnt(g); HudLayout.flush();
        if (Modules.on("potions")) potions(g); HudLayout.flush();
        if (Modules.on("pickup_log")) pickupLog(g); HudLayout.flush();
        if (Modules.on("effect_apply")) effectPops(g);
        try { hotbarAnim(g); } catch (Throwable ignored) {}
        try { PvpVisuals.winterHotbar(g); } catch (Throwable ignored) {}
        try { PvpVisuals.winterStatsDraw(g); } catch (Throwable ignored) {}
        try { hotbarOverlay(g); } catch (Throwable ignored) {}
        try { if (Modules.on("target_plate")) PvpVisuals.headPlate(g); } catch (Throwable ignored) {}
        try { if (Modules.on("pvp_status") && Modules.get("pvp_status").s("where").mode == 1) PvpVisuals.pvpStatus(g); } catch (Throwable ignored) {} HudLayout.flush();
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
        if (Modules.on("coords_hud")) scaled(g, () -> coordsHud(g));
        if (Modules.on("module_list")) scaled(g, () -> moduleList(g));
        if (Modules.on("session_stats")) scaled(g, () -> sessionStats(g));
        scaled(g, () -> totemTracker(g));
        if (Modules.on("hotkeys")) hotkeys(g); HudLayout.flush();
        Module lm = Modules.get("launcher_music");
        if (lm.s("hud").bool && (lm.s("style").mode == 0 || FigmaUi.plate("hud/music") != null)) {
            int[] cs = MusicIsland.cardSize();
            if (cs != null) {
                float K = FigmaUi.plate("hud/music") != null ? FK : PK;
                int[] p = HudLayout.pos("music_card", Math.round(cs[0] * K), Math.round(cs[1] * K));
                g.push(K); MusicIsland.card(g, Math.round(p[0] / K), Math.round(p[1] / K), g.k * K * HudLayout.ALL.get("music_card").s); g.pop(); HudLayout.flush();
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
        if (!Bridge.connected) { String s = "Голос: открой лаунчер Hit Launcher"; g.textS(s, 6, y, 0xFFF87171); return; }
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
    private static final float FK = 0.85f; // плашки из Figma: размеры как в макете, чуть мельче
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
    // ---------- «Дебафф»: карточка, когда наложили плохой эффект ----------
    private static final java.util.Set<String> badSeen = new java.util.HashSet<>();
    private static String debuffName; private static long debuffAt; private static int debuffColor;
    private static String debuffHint(String n) {
        String l = n.toLowerCase(java.util.Locale.ROOT);
        if (l.contains("замедлен") || l.contains("slowness")) return "Сними молоком или выпей зелье скорости";
        if (l.contains("слабост") || l.contains("weakness")) return "Сними молоком или съешь золотое яблоко";
        if (l.contains("отравл") || l.contains("яд") || l.contains("poison")) return "Сними молоком, лечись едой";
        if (l.contains("иссуш") || l.contains("wither")) return "Сними молоком — оно убирает все эффекты";
        if (l.contains("слепот") || l.contains("тьма") || l.contains("blind") || l.contains("dark")) return "Сними молоком или подожди";
        if (l.contains("утомл") || l.contains("fatigue")) return "Сними молоком";
        if (l.contains("голод") || l.contains("hunger")) return "Поешь или сними молоком";
        if (l.contains("тошнот") || l.contains("nausea")) return "Сними молоком";
        if (l.contains("левитац") || l.contains("levitation")) return "Сними молоком или жди";
        return "Молоко снимает все эффекты";
    }
    private static void debuff(Gx g) {
        java.util.Set<String> now = new java.util.HashSet<>();
        for (Mc.Fx f : Mc.effects()) if (f.bad()) { now.add(f.name()); if (!badSeen.contains(f.name())) { debuffName = f.name(); debuffAt = System.currentTimeMillis(); debuffColor = f.color(); } }
        badSeen.retainAll(now); badSeen.addAll(now);
        if (debuffName == null) return;
        long age = System.currentTimeMillis() - debuffAt; if (age > 3600) { debuffName = null; return; }
        float a = age < 200 ? age / 200f : age > 3200 ? (3600 - age) / 400f : 1f;
        String t1 = "Дебафф: " + debuffName.toLowerCase(java.util.Locale.ROOT), t2 = debuffHint(debuffName);
        int[] fs = FigmaUi.size("hud/debuff");
        if (fs != null) {
            int[] p = HudLayout.pos("debuff_notify", Math.round(fs[0] * FK), Math.round(fs[1] * FK));
            java.util.Map<String, Object> v = new java.util.HashMap<>();
            v.put("effect", t1); v.put("hint", t2); v.put("timer", Math.max(0f, 1 - age / 3600f));
            g.push(FK);
            boolean ok = FigmaUi.draw(g, "hud/debuff", p[0] / FK, (p[1] - (1 - a) * 6) / FK, a, v);
            g.pop();
            if (ok) return;
        }
        int w = Math.max(g.widthB(t1), g.width(t2)) + 34, h = 28;
        int[] p = HudLayout.pos("debuff_notify", w, h); int x = p[0], y = p[1] - Math.round((1 - a) * 6);
        Plates.card(g, x, y, w, h);
        int ac = 0xF59E0B;
        g.round(x + 7, y + 8, 12, 12, ((int) (a * 255) << 24) | ac); g.center("!", x + 13, y + 10, ((int) (a * 255) << 24) | 0x111116);
        g.textB(t1, x + 25, y + 5, ((int) (a * 255) << 24) | 0xF2F0F7);
        g.text(t2, x + 25, y + 16, ((int) (a * 235) << 24) | 0xC9C4D8);
        int bw = (int) ((w - 14) * Math.max(0, 1 - age / 3600f)); g.fill(x + 7, y + h - 2, x + 7 + bw, y + h - 1, ((int) (a * 160) << 24) | ac);
    }
    private static void potions(Gx g) {
        Module m = Modules.get("potions");
        List<Mc.Fx> fx = new java.util.ArrayList<>(Mc.effects());
        fx.removeIf(f -> f.ticks() < 0 && (dev.mog.client.MogSettings.fullbright || !m.s("inf").bool));
        if (fx.isEmpty()) return;
        switch (m.s("sort").mode) {
            case 1 -> fx.sort(java.util.Comparator.comparingInt(f -> f.ticks() < 0 ? Integer.MAX_VALUE : f.ticks()));
            case 2 -> fx.sort(java.util.Comparator.comparing(Mc.Fx::name));
            default -> {}
        }
        boolean head = m.s("head").bool, icons = m.s("icons").bool;
        int w = (int) m.s("width").num, rh = 13, top = head ? Plates.HEAD + 3 : 4, h = top + fx.size() * rh + 3;
        int[] p = HudLayout.pos("potions", Math.round(w * PK), Math.round(h * PK));
        g.push(PK);
        int x = Math.round(p[0] / PK), y = Math.round(p[1] / PK);
        Plates.card(g, x, y, w, h);
        if (head) Plates.head(g, x, y, w, "flask", "Зелья", null);
        int yy = y + top, lowT = (int) m.s("low").num * 20;
        boolean blinkOn = (System.currentTimeMillis() / 300) % 2 == 0;
        for (Mc.Fx f : fx) {
            int tx = x + 8;
            if (icons) { if (f.sprite() != null) g.sprite(f.sprite(), x + 7, yy, 9, 9); else Plates.bottle(g, x + 7, yy, f.color()); tx = x + 20; }
            boolean low = f.ticks() >= 0 && f.ticks() < lowT;
            String t = f.ticks() < 0 ? "∞" : time(f.ticks() / 20);
            int tw = g.width(t);
            int nameCol = m.s("color").bool ? Plates.mix(0xFF000000 | f.color(), 0xFFFFFFFF, 0.35) : Plates.TXT;
            g.text(Plates.fit(g, f.name() + (m.s("level").bool && f.amp() > 0 ? " " + roman(f.amp() + 1) : ""), x + w - 8 - tw - 6 - tx), tx, yy + 1, nameCol);
            int tc = low ? (m.s("blink").bool && !blinkOn ? 0x60F0A3B5 : 0xFFF0A3B5) : Plates.TXT;
            g.text(t, x + w - 8 - tw, yy + 1, tc);
            yy += rh;
        }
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
        if (Modules.get("target_hud").s("style").mode == 0) { targetHudNew(g, t, hp, max); return; }
        int w = 136, h = 40;
        int[] p = HudLayout.pos("target_hud", Math.round(w * PK), Math.round(h * PK));
        g.push(PK);
        int x = Math.round(p[0] / PK), y = Math.round(p[1] / PK);
        Plates.card(g, x, y, w, h);
        if (Mc.isPlayer(t)) g.face(t, x + 7, y + 6, 21);
        else { g.round(x + 7, y + 6, 21, 21, 0xFF2A2140); String L = Mc.entityName(t).isEmpty() ? "?" : Mc.entityName(t).substring(0, 1).toUpperCase(); g.textB(L, x + 17 - g.widthB(L) / 2, y + 13, Plates.ACC2); }
        g.textB(Plates.fitB(g, Mc.entityName(t), w - 40), x + 33, y + 7, Plates.TXT);
        g.text("HP / " + String.format(java.util.Locale.ROOT, "%.1f", hp).replace('.', ','), x + 33, y + 18, Plates.DIM);
        int bx = x + 7, by = y + 31, bw = w - 14;
        double f = Math.min(1, hp / max), tf = Math.min(1, trailHp / max);
        g.round(bx, by, bw, 4, 0x1CFFFFFF);
        if (tf > f) g.round(bx, by, Math.max(4, (int) (bw * tf)), 4, 0x60A78BFA);
        if (bw * f >= 1) g.round(bx, by, Math.max(4, (int) (bw * f)), 4, Plates.ACC);
        g.pop();
    }

    /** Карточка цели как в новом Pulse: голова, ник, «17hp», полоска; справа кружок с предметом в руке; снизу броня. */
    private static void targetHudNew(Gx g, Object t, float hp, float max) {
        int w = 126, h = 30, cs = 30, tw = w + 4 + cs, th = h + 4 + 20;
        int[] p = HudLayout.pos("target_hud", Math.round(tw * PK), Math.round(th * PK));
        g.push(PK);
        int x = Math.round(p[0] / PK), y = Math.round(p[1] / PK);
        Plates.card(g, x, y, w, h);
        if (Mc.isPlayer(t)) g.face(t, x + 6, y + 6, 18);
        else { g.round(x + 6, y + 6, 18, 18, 0xFF2A2140); String L = Mc.entityName(t).isEmpty() ? "?" : Mc.entityName(t).substring(0, 1).toUpperCase(); g.textB(L, x + 15 - g.widthB(L) / 2, y + 11, Plates.ACC2); }
        String hs = Math.round(hp) + "hp"; int hw = g.width(hs);
        g.textB(Plates.fitB(g, Mc.entityName(t), w - 40 - hw), x + 29, y + 6, Plates.TXT);
        g.text(hs, x + w - 7 - hw, y + 7, Plates.ACC2);
        int bx = x + 29, by = y + 20, bw = w - 36;
        double f = Math.min(1, hp / max), tf = Math.min(1, trailHp / max);
        g.round(bx, by, bw, 4, 0x1CFFFFFF);
        if (tf > f) g.round(bx, by, Math.max(4, (int) (bw * tf)), 4, 0x60A78BFA);
        if (bw * f >= 1) g.round(bx, by, Math.max(4, (int) (bw * f)), 4, Plates.ACC);
        // кружок с предметом в руке
        int cx = x + w + 4;
        g.round(cx, y, cs, cs, Plates.ACC | 0xFF000000); g.round(cx + 2, y + 2, cs - 4, cs - 4, Plates.bg() | 0xFF000000);
        Object held = Mc.entityHand(t);
        if (held != null && !Mc.itemKey(held).endsWith("air")) g.item(held, cx + cs / 2 - 8, y + cs / 2 - 8);
        // броня
        int n = 0; Object[] it = new Object[4];
        for (int i = 0; i < 4; i++) { Object a = Mc.entityArmor(t, i); if (a != null && !Mc.itemKey(a).endsWith("air")) it[n++] = a; }
        if (n > 0) {
            int aw = n * 17 + 6, ax = x + w / 2 - aw / 2 + 14, ay = y + h + 4;
            Plates.card(g, ax, ay, aw, 20);
            for (int i = 0; i < n; i++) g.item(it[i], ax + 3 + i * 17, ay + 2);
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
        String s = "Падение: -" + (dmg / 2.0) + " серд.";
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
    private static double hbX = -1; private static long hbAt;
    /** «Анимации»: плавно скользящая рамка выбранного слота. */
    private static void hotbarAnim(Gx g) {
        if (!Modules.on("animations") || !Modules.get("animations").s("hotbar").bool) { hbX = -1; return; }
        float K = HudLayout.K; g.push(1f / K);
        int GW = Math.round(g.w() * K), GH = Math.round(g.h() * K);
        double target = GW / 2.0 - 91 + Mc.selectedSlot() * 20;
        long now = System.currentTimeMillis(); double dt = Math.min(0.1, (now - hbAt) / 1000.0); hbAt = now;
        double sp = Modules.get("animations").s("hotbar_speed").num * 60;
        if (hbX < 0 || Math.abs(hbX - target) > 400) hbX = target; else hbX += (target - hbX) * Math.min(1, dt * sp);
        int x = (int) Math.round(hbX), y = GH - 22;
        g.round(x - 1, y - 1, 24, 24, (0x50 << 24) | (Plates.ACC & 0xFFFFFF));
        g.round(x, y, 22, 22, 0x00000000);
        g.fill(x + 1, y + 21, x + 21, y + 22, Plates.ACC);
        g.pop();
    }

    private static final java.util.Map<String, Double> cdLeft = new java.util.HashMap<>();
    /** Над хотбаром: секунды отката над предметом и подсветка «что съесть». */
    private static void hotbarOverlay(Gx g) {
        boolean cd = Modules.on("cooldowns_hud") && Modules.get("cooldowns_hud").s("hotbar").bool, heal = Modules.on("heal_helper");
        if (!cd && !heal) return;
        float K = HudLayout.K;
        g.push(1f / K);
        int GW = Math.round(g.w() * K), GH = Math.round(g.h() * K);
        List<Object> hb = Mc.hotbar();
        boolean low = heal && Mc.hp() <= Modules.get("heal_helper").s("hp").num * 2;
        double pulse = 0.5 + 0.5 * Math.sin(System.currentTimeMillis() / 160.0);
        for (int i = 0; i < 9 && i < hb.size(); i++) {
            Object st = hb.get(i); if (st == null || Mc.empty(st)) continue;
            int sx = GW / 2 - 91 + i * 20 + 3, sy = GH - 19;
            float c = Mc.cooldown(st);
            if (cd && c > 0) {
                Double left = cdLeft.get(Mc.itemName(st));
                String t = left == null || left < 0 ? "" : String.format(java.util.Locale.ROOT, "%.1f", left).replace('.', ',');
                if (!t.isEmpty()) { int tw = g.width(t); g.round(sx + 8 - tw / 2 - 3, sy - 12, tw + 6, 10, 0xD00D0C12); g.text(t, sx + 8 - tw / 2, sy - 11, 0xFFFFFFFF); }
            }
            if (low && c <= 0) {
                String k = Mc.itemKey(st);
                if (k.contains("golden_apple") || k.equals("potion") || k.equals("splash_potion")) {
                    int a = (int) (90 + 120 * pulse);
                    g.round(sx - 2, sy - 2, 20, 20, (a << 24) | (Plates.ACC & 0xFFFFFF));
                    g.round(sx - 1, sy - 1, 18, 18, 0x50000000);
                }
            }
        }
        g.pop();
    }

    private static void cooldowns(Gx g) {
        List<Object[]> rows = new java.util.ArrayList<>(); java.util.Set<String> seen = new java.util.HashSet<>();
        for (Object st : Mc.hotbar()) {
            float c = Mc.cooldown(st); if (c <= 0) continue;
            String n = Mc.itemName(st); if (!seen.add(n)) continue;
            long now = System.currentTimeMillis();
            long[] s0 = cdStart.computeIfAbsent(n, k -> new long[] { now, (long) (c * 1000) });
            double el = (now - s0[0]) / 1000.0, done = s0[1] / 1000.0 - c;
            double left = done > 0.02 ? el * c / done : -1;
            cdLeft.put(n, left);
            rows.add(new Object[] { st, n, left });
        }
        cdStart.keySet().retainAll(seen);
        if (rows.isEmpty()) return;
        int w = 124, rh = 13, h = Plates.HEAD + 3 + rows.size() * rh + 3;
        int[] p = HudLayout.pos("cooldowns_hud", Math.round(w * PK), Math.round(h * PK));
        g.push(PK);
        int x = Math.round(p[0] / PK), y = Math.round(p[1] / PK);
        Plates.card(g, x, y, w, h);
        Plates.head(g, x, y, w, "watch", "Перезарядка", null);
        int yy = y + Plates.HEAD + 3;
        for (Object[] r : rows) {
            double left = (Double) r[2];
            g.push(0.5625f); g.item(r[0], Math.round((x + 7) / 0.5625f), Math.round(yy / 0.5625f)); g.pop();
            String tt = left < 0 ? "…" : String.format(java.util.Locale.ROOT, "%.1fs", left).replace('.', ',');
            int tw = g.width(tt);
            g.text(Plates.fit(g, (String) r[1], w - 24 - tw - 8), x + 20, yy + 1, Plates.TXT);
            g.text(tt, x + w - 8 - tw, yy + 1, Plates.TXT);
            yy += rh;
        }
        g.pop();
    }

    private static void key(Gx g, int x, int y, int w, int h, String s, boolean down) {
        g.round(x, y, w, h, down ? Plates.ACC : Plates.BG);
        g.text(s, x + w / 2 - g.width(s) / 2, y + h / 2 - 4, down ? 0xFFFFFFFF : Plates.TXT);
    }

    private static void keystrokes(Gx g) {
        int s = 16, gp = 2, kw = 3 * s + 2 * gp, w = kw, h = 2 * s + gp + gp + 12;
        int[] p = HudLayout.pos("keystrokes", Math.round(w * PK), Math.round(h * PK));
        g.push(PK);
        int x = Math.round(p[0] / PK), y = Math.round(p[1] / PK);
        key(g, x + s + gp, y, s, s, "W", Mc.keyDown(87));
        key(g, x, y + s + gp, s, s, "A", Mc.keyDown(65));
        key(g, x + s + gp, y + s + gp, s, s, "S", Mc.keyDown(83));
        key(g, x + 2 * (s + gp), y + s + gp, s, s, "D", Mc.keyDown(68));
        int bw = (kw - gp) / 2, by = y + 2 * (s + gp);
        key(g, x, by, bw, 12, lClicks.size() + " CPS", Mc.mouseDown(0));
        key(g, x + bw + gp, by, bw, 12, rClicks.size() + " CPS", Mc.mouseDown(1));
        g.pop();
    }

    /** Броня как в Pulse: прозрачно, вещи в ряд над хотбаром и проценты под ними. */
    public static void armorPlate(Gx g) {
        Object me = Mc.player(); if (me == null) return;
        List<Object> items = new ArrayList<>();
        for (int i = 0; i < 4; i++) { Object a = Mc.entityArmor(me, i); if (a != null && !Mc.empty(a)) items.add(a); }
        if (items.isEmpty()) return;
        int cell = 18, w = items.size() * cell, h = 24;
        int[] p = HudLayout.pos("armor", w, h);
        int x = p[0], y = p[1];
        for (Object a : items) {
            g.item(a, x + 1, y);
            float d = Mc.durability(a);
            if (d >= 0) {
                String pc = Math.round(d * 100) + "%";
                g.push(0.6f); g.textS(pc, Math.round((x + 9) / 0.6f) - g.width(pc) / 2, Math.round((y + 17) / 0.6f), d < 0.2f ? Plates.ACC2 : Plates.TXT); g.pop();
            }
            x += cell;
        }
    }

    /** Новые плашки рисуются в том же размере, что и остальные (PK). */
    private static boolean scaledOn;
    private static void scaled(Gx g, Runnable r) {
        g.push(PK); scaledOn = true;
        try { r.run(); } catch (Throwable ignored) {} finally { scaledOn = false; g.pop(); HudLayout.flush(); }
    }
    /** Место плашки с учётом масштаба PK: возвращает x,y уже в масштабе. */
    private static int[] at(String id, int w, int h) {
        int[] p = HudLayout.pos(id, Math.round(w * PK), Math.round(h * PK));
        return new int[] { Math.round(p[0] / PK), Math.round(p[1] / PK) };
    }
    // ---------- координаты ----------
    private static void coordsHud(Gx g) {
        Module m = Modules.get("coords_hud"); double[] p = Mc.myPos();
        List<String[]> rows = new ArrayList<>();
        rows.add(new String[] { "XYZ", (int) Math.floor(p[0]) + "  " + (int) Math.floor(p[1]) + "  " + (int) Math.floor(p[2]) });
        boolean nether = false; try { nether = Mc.serverId().endsWith("the_nether"); } catch (Throwable ignored) {}
        if (m.s("nether").bool) {
            double k = nether ? 8 : 1 / 8.0;
            rows.add(new String[] { nether ? "Верх" : "Ад", (int) Math.floor(p[0] * k) + "  " + (int) Math.floor(p[2] * k) });
        }
        if (m.s("facing").bool) {
            float yaw = ((Mc.myYaw() % 360) + 360) % 360;
            String[] dirs = { "Юг (+Z)", "Юго-запад", "Запад (-X)", "Северо-запад", "Север (-Z)", "Северо-восток", "Восток (+X)", "Юго-восток" };
            rows.add(new String[] { "Вид", dirs[(int) Math.round(yaw / 45.0) % 8] });
        }
        int w = 30; for (String[] r : rows) w = Math.max(w, g.width(r[1]) + 44);
        int h = 8 + rows.size() * 11;
        int[] pos = at("coords_hud", w, h); int x = pos[0], y = pos[1];
        g.round(x, y, w, h, BG); g.round(x, y + 3, 2, h - 6, ACC);
        int yy = y + 5;
        for (String[] r : rows) { g.text(r[0], x + 7, yy, DIM); g.text(r[1], x + 38, yy, TEXT); yy += 11; }
    }

    // ---------- список включённых модулей ----------
    private static void moduleList(Gx g) {
        Module m = Modules.get("module_list");
        List<String> names = new ArrayList<>();
        for (Module x : Modules.ALL) if (x.on() && x.action == null && !x.id.equals("module_list") && !x.id.equals("hud_editor")) names.add(x.name);
        if (names.isEmpty()) return;
        if (m.s("sort").mode == 0) names.sort((a, b) -> g.width(b) - g.width(a)); else names.sort(String::compareTo);
        int n = Math.min(names.size(), (int) m.s("max").num), w = 0;
        for (int i = 0; i < n; i++) w = Math.max(w, g.width(names.get(i)) + 12);
        int[] pos = at("module_list", w, n * 12); int x = pos[0], y = pos[1];
        double t = System.currentTimeMillis() / 1000.0;
        for (int i = 0; i < n; i++) {
            String s = names.get(i); int lw = g.width(s) + 12, lx = x + w - lw;
            int col = WorldFx.mix(0xA855F7, 0x22D3EE, 0.5 + 0.5 * Math.sin(t * 2 + i * 0.45));
            g.fill(lx, y + i * 12, x + w, y + i * 12 + 12, 0x9C0E0E14);
            g.fill(x + w - 2, y + i * 12, x + w, y + i * 12 + 12, 0xFF000000 | col);
            g.text(s, lx + 4, y + i * 12 + 2, 0xFF000000 | WorldFx.mix(col, 0xFFFFFF, 0.55));
        }
    }

    // ---------- статистика сессии ----------
    static int sessKills, sessDeaths; private static long sessStart = System.currentTimeMillis(); private static boolean wasDead;
    private static void sessionStats(Gx g) {
        boolean dead = Mc.hp() <= 0; if (dead && !wasDead) sessDeaths++; wasDead = dead;
        long min = (System.currentTimeMillis() - sessStart) / 60000;
        String time = min >= 60 ? (min / 60) + " ч " + (min % 60) + " мин" : min + " мин";
        String kd = sessDeaths == 0 ? String.valueOf(sessKills) : String.format("%.2f", sessKills / (double) sessDeaths);
        String[][] rows = { { "Убийства", String.valueOf(sessKills) }, { "Смерти", String.valueOf(sessDeaths) }, { "У/С", kd }, { "В игре", time } };
        int w = 120, h = 22 + rows.length * 11;
        int[] pos = at("session_stats", w, h); int x = pos[0], y = pos[1];
        box(g, x, y, w, h, "Сессия");
        int yy = y + 21;
        for (String[] r : rows) { g.text(r[0], x + 7, yy, DIM); g.text(r[1], x + w - 7 - g.width(r[1]), yy, TEXT); yy += 11; }
    }

    // ---------- снос тотемов у других игроков ----------
    private static final java.util.Map<String, Boolean> hadTotem = new java.util.HashMap<>();
    private static final java.util.Map<String, Integer> pops = new java.util.LinkedHashMap<>();
    private static final java.util.Map<String, Long> popAt = new java.util.HashMap<>();
    private static boolean isTotem(Object st) { try { return st != null && Mc.itemKey(st).equals("totem_of_undying"); } catch (Throwable e) { return false; } }
    private static void totemTracker(Gx g) {
        Module m = Modules.get("totem_tracker"); Module te = Modules.get("totem_effect");
        boolean fxOthers = te.on() && te.s("others").bool;
        if (!m.on() && !fxOthers) { hadTotem.clear(); return; }
        long now = System.currentTimeMillis();
        for (Mc.Near p : Mc.nearPlayers(m.on() ? m.s("radius").num : 24)) {
            boolean has = isTotem(Mc.entityOffhand(p.player())) || isTotem(Mc.entityHand(p.player()));
            Boolean before = hadTotem.put(p.name(), has);
            // тотем был в руке и пропал, а игрок жив — тотем снесли
            if (before != null && before && !has && Mc.alive(p.player())) {
                int c = pops.merge(p.name(), 1, Integer::sum); popAt.put(p.name(), now);
                if (fxOthers) { double[] ep = Mc.entityPos(p.player()); totemFx(ep[0], ep[1], ep[2]); }
                if (m.on()) notify(p.name() + " снёс тотем" + (c > 1 ? " ×" + c : ""));
            }
        }
        if (!m.on() || !m.s("hud").bool) return;
        List<String> live = new ArrayList<>(); for (var e : pops.entrySet()) if (now - popAt.getOrDefault(e.getKey(), 0L) < 120_000) live.add(e.getKey());
        if (live.isEmpty()) return;
        int n = Math.min(6, live.size()), w = 130, h = 22 + n * 12;
        int[] pos = at("totem_tracker", w, h); int x = pos[0], y = pos[1];
        box(g, x, y, w, h, "Снос тотемов");
        int yy = y + 21;
        for (int i = live.size() - n; i < live.size(); i++) {
            String name = live.get(i), c = "×" + pops.get(name); if (g.width(name) > 90) name = name.substring(0, 13) + "…";
            g.text(name, x + 7, yy, TEXT); g.text(c, x + w - 7 - g.width(c), yy, YELLOW); yy += 12;
        }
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
