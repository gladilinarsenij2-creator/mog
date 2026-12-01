package dev.mog.client;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import dev.mog.client.core.Features;
import net.minecraft.class_239;
import net.minecraft.class_243;
import net.minecraft.class_310;
import net.minecraft.class_332;
import net.minecraft.class_640;

/**
 * Метки MogLauncher:
 *  - ивенты: сервер пишет в чат событие с координатами — ставим метку, конец ивента — убираем;
 *  - колёсико: метка там, куда смотришь; друзья с MogLauncher получают её через /msg (без своего сервера).
 */
public final class MogMarkers {
    private MogMarkers() {}

    public static final class Marker {
        final String label; final double x, y, z; final int color; long expire; final boolean event;
        Marker(String label, double x, double y, double z, int color, long expire, boolean event) {
            this.label = label; this.x = x; this.y = y; this.z = z; this.color = color; this.expire = expire; this.event = event;
        }
    }

    public static final List<Marker> list = new ArrayList<>();
    /** Ники игроков с MogLauncher (буква M в Tab): ты, друзья из лаунчера и все, кто прислал метку. */
    public static final Set<String> mogUsers = java.util.concurrent.ConcurrentHashMap.newKeySet();
    public static final String TAG = "[MOG]";

    private static final long EVENT_MS = 15 * 60_000L, PING_MS = 40_000L;
    private static long lastPing;

    public static boolean isMogUser(String name) {
        if (name == null || name.isEmpty()) return false;
        class_310 mc = class_310.method_1551();
        String n = name.toLowerCase(Locale.ROOT);
        if (mc.field_1724 != null && mc.field_1724.method_5820().equalsIgnoreCase(name)) return true;
        return MogSettings.friends.contains(n) || mogUsers.contains(n);
    }

    public static void clear() { list.clear(); }

    /** Для раздела «Ивенты» в меню: [название, координаты, сколько прошло, расстояние]. */
    public static List<String[]> events() {
        List<String[]> out = new ArrayList<>();
        long now = System.currentTimeMillis();
        double[] me = dev.mog.client.core.Mc.inGame() ? dev.mog.client.core.Mc.myPos() : new double[3];
        for (int i = list.size() - 1; i >= 0; i--) {
            Marker m = list.get(i);
            if (!m.event) continue;
            long ago = (EVENT_MS - (m.expire - now)) / 60000;
            int dist = (int) Math.sqrt((m.x - me[0]) * (m.x - me[0]) + (m.z - me[2]) * (m.z - me[2]));
            out.add(new String[] { m.label, "X " + (int) m.x + "  Y " + (int) m.y + "  Z " + (int) m.z, ago < 1 ? "сейчас" : ago + " мин", "" + dist });
        }
        return out;
    }

    // ---------------- ивенты из чата ----------------
    private static final Pattern XYZ = Pattern.compile("(?iu)x\\s*[:=]?\\s*(-?\\d{1,8})[\\s,;|/]+y\\s*[:=]?\\s*(-?\\d{1,3})[\\s,;|/]+z\\s*[:=]?\\s*(-?\\d{1,8})");
    private static final Pattern XZ = Pattern.compile("(?iu)x\\s*[:=]?\\s*(-?\\d{1,8})[\\s,;|/]+z\\s*[:=]?\\s*(-?\\d{1,8})");
    private static final Pattern TRIPLE = Pattern.compile("(-?\\d{1,8})[\\s,;]+(-?\\d{1,3})[\\s,;]+(-?\\d{1,8})");
    private static final Pattern EVENT_WORD = Pattern.compile("(?iu)ивент|событи|event|аирдроп|airdrop|сундук|мистич|метеор|маяк|босс|boss|вулкан|шахт|клад|появил|спавн|координат");
    private static final Pattern IGNORE = Pattern.compile("(?iu)телепорт|teleport|\\brtp\\b|ртп|\\btp\\b|случайн|рандомн|random|перемещ|вы были|you were|ваш[аи]? (координат|позиц)|your (position|location)|точк\\w* (дома|возрожд)|\\bhome\\b|\\bдом\\b|варп|warp|спавн(е|у)? установ|умер|погиб|died|смерт");
    private static final Pattern END_WORD = Pattern.compile("(?iu)законч|окончен|заверш|ended|исчез|пропал|залутан|разграблен|открыт|забрал|захвач|побежд|убит|уничтож");

    /** Сообщение от сервера (не от игрока). */
    public static void onServerMessage(String text) {
        if (!MogSettings.eventMarks || text.contains(TAG)) return;
        class_310 mc = class_310.method_1551();
        if (mc.field_1724 == null) return;
        String plain = text.replaceAll("§.", "").trim();
        if (IGNORE.matcher(plain).find()) return; // /rtp, /home, телепорты, смерть — это не ивент
        if (END_WORD.matcher(plain).find() && !list.isEmpty()) {
            // конец ивента: убираем метку этого ивента (или последнюю, если не понятно какую)
            Marker hit = null;
            for (Marker m : list) if (m.event && sameEvent(m.label, plain)) hit = m;
            if (hit == null) for (Marker m : list) if (m.event) hit = m;
            if (hit != null && !hasCoords(plain)) { list.remove(hit); return; }
        }
        double x, y, z;
        Matcher m = XYZ.matcher(plain);
        if (m.find()) { x = d(m.group(1)); y = d(m.group(2)); z = d(m.group(3)); }
        else if ((m = XZ.matcher(plain)).find()) { x = d(m.group(1)); y = mc.field_1724.method_23318(); z = d(m.group(2)); }
        else if (EVENT_WORD.matcher(plain).find() && (m = TRIPLE.matcher(plain)).find()) { x = d(m.group(1)); y = d(m.group(2)); z = d(m.group(3)); }
        else return;
        if (Math.abs(x) > 30_000_000 || Math.abs(z) > 30_000_000) return;
        String label = plain.substring(0, Math.max(0, m.start())).replaceAll("[\\[\\]()»«>:|\\-–—,.!]+\\s*$", "").trim();
        // убираем хвосты «на координатах», «координаты:», «at» и т.п.
        for (int i = 0; i < 3; i++) label = label.replaceAll("(?iu)(^|[\\s:,.!]+)(на|по|в|at|on|координатах|координаты|коорд\\.?|coords?)[\\s:,.!]*$", "").trim();
        if (label.length() < 3) label = "Ивент";
        if (label.length() > 32) label = label.substring(0, 31) + "…";
        // повтор того же ивента — обновляем метку, а не плодим копии
        final double fx = x, fz = z;
        list.removeIf(o -> o.event && Math.abs(o.x - fx) < 3 && Math.abs(o.z - fz) < 3);
        list.add(new Marker(label, x + 0.5, y, z + 0.5, 0xFFFBBF24, System.currentTimeMillis() + EVENT_MS, true));
    }

    // ---------------- ивенты из боссбаров (аирдропы и т.п.) ----------------
    private static final java.util.Map<String, Marker> bossMarks = new java.util.HashMap<>();
    private static long nextBoss;
    /** Метка стоит, пока висит боссбар ивента; боссбар пропал — ивент закончился, метка убирается. */
    public static void scanBossBars() {
        long now = System.currentTimeMillis();
        if (now < nextBoss) return;
        nextBoss = now + 500;
        if (!MogSettings.eventMarks) { if (!bossMarks.isEmpty()) { list.removeAll(bossMarks.values()); bossMarks.clear(); } return; }
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (String raw : dev.mog.client.core.Mc.bossBars()) {
            String plain = raw.replaceAll("§.", "").trim();
            Matcher m = XYZ.matcher(plain);
            double x, y, z;
            if (m.find()) { x = d(m.group(1)); y = d(m.group(2)); z = d(m.group(3)); }
            else if ((m = XZ.matcher(plain)).find()) { x = d(m.group(1)); z = d(m.group(2)); y = dev.mog.client.core.Mc.inGame() ? dev.mog.client.core.Mc.myPos()[1] : 64; }
            else continue;
            String label = plain.split("\\|")[0].replaceAll("[\\[\\]()»«>:\\-–—,.!]+\\s*$", "").trim();
            if (label.length() < 3 || XZ.matcher(label).find()) label = "Ивент";
            if (label.length() > 32) label = label.substring(0, 31) + "…";
            String key = (int) x + "," + (int) z;
            seen.add(key);
            Marker mk = bossMarks.get(key);
            if (mk == null || !list.contains(mk)) {
                final double fx = x, fz = z;
                list.removeIf(o -> o.event && Math.abs(o.x - fx - 0.5) < 3 && Math.abs(o.z - fz - 0.5) < 3);
                mk = new Marker(label, x + 0.5, y, z + 0.5, 0xFFFBBF24, now + EVENT_MS, true);
                list.add(mk); bossMarks.put(key, mk);
            } else mk.expire = now + EVENT_MS;
        }
        for (var it = bossMarks.entrySet().iterator(); it.hasNext(); ) {
            var e = it.next();
            if (!seen.contains(e.getKey())) { list.remove(e.getValue()); it.remove(); }
        }
    }


    // ---------------- постройки: крепость в аду, бастион, корабли, монумент ----------------
    private static final String[] ST_NAME = { "Адская крепость", "Бастион", "Корабль", "Подводная крепость" };
    private static final int[] ST_MIN = { 25, 40, 8, 40 };
    private static final int[] ST_COL = { 0xFFEF4444, 0xFF9CA3AF, 0xFF38BDF8, 0xFF2DD4BF };
    private static final int[] ST_MERGE = { 96, 64, 40, 64 };
    private static final List<Marker> structs = new ArrayList<>();
    private static final Set<Long> scanned = new HashSet<>();
    private static String structWorld = "";
    private static int ring, ringPos;
    /** Каждый тик проверяем пару чанков вокруг (только то, что уже загружено у тебя). */
    public static void scanStructures() {
        var core = dev.mog.client.core.Modules.get("structure_markers");
        boolean on = core != null && core.on();
        if (!dev.mog.client.core.Mc.inGame()) return;
        String w = dev.mog.client.core.Mc.serverId();
        if (!w.equals(structWorld)) { list.removeAll(structs); structs.clear(); scanned.clear(); structWorld = w; ring = 0; ringPos = 0; }
        if (!on) { if (!structs.isEmpty() && list.contains(structs.get(0))) list.removeAll(structs); return; }
        boolean[] want = { core.s("fortress").bool, core.s("bastion").bool, core.s("ships").bool, core.s("monument").bool };
        for (Marker m : structs) {
            int t = typeOf(m); boolean show = t >= 0 && want[t];
            if (show && !list.contains(m)) list.add(m); else if (!show) list.remove(m);
        }
        boolean nether = dev.mog.client.core.Mc.inNether();
        double[] me = dev.mog.client.core.Mc.myPos();
        int pcx = (int) Math.floor(me[0]) >> 4, pcz = (int) Math.floor(me[2]) >> 4;
        for (int step = 0; step < 3; step++) {
            // обходим кольцами вокруг игрока до 16 чанков
            int side = ring * 2, per = Math.max(1, side * 4);
            if (ringPos >= per) { ring = ring >= 16 ? 0 : ring + 1; ringPos = 0; continue; }
            int k = ringPos++, dx, dz;
            if (ring == 0) { dx = 0; dz = 0; }
            else if (k < side) { dx = -ring + k; dz = -ring; }
            else if (k < side * 2) { dx = ring; dz = -ring + (k - side); }
            else if (k < side * 3) { dx = ring - (k - side * 2); dz = ring; }
            else { dx = -ring; dz = ring - (k - side * 3); }
            int cx = pcx + dx, cz = pcz + dz;
            long key = ((long) cx << 32) ^ (cz & 0xFFFFFFFFL);
            if (scanned.contains(key)) continue;
            int[] r = dev.mog.client.core.Mc.scanChunk(cx, cz);
            if (r == null) continue;
            scanned.add(key);
            for (int t = 0; t < 4; t++) {
                if (r[t] < ST_MIN[t]) continue;
                if ((t == 0 || t == 1) != nether) continue; // крепость и бастион — только в аду, корабли и монумент — только в обычном мире
                double x = cx * 16 + 8, z = cz * 16 + 8;
                boolean near = false;
                for (Marker m : structs) if (typeOf(m) == t && Math.hypot(m.x - x, m.z - z) < ST_MERGE[t]) { near = true; break; }
                if (near) continue;
                Marker m = new Marker(ST_NAME[t], x, r[4], z, ST_COL[t], Long.MAX_VALUE, false);
                structs.add(m);
                if (want[t]) list.add(m);
            }
        }
    }
    private static int typeOf(Marker m) { for (int i = 0; i < ST_NAME.length; i++) if (ST_NAME[i] == m.label) return i; return -1; }

    private static boolean hasCoords(String s) { return XYZ.matcher(s).find() || XZ.matcher(s).find(); }
    private static boolean sameEvent(String label, String msg) {
        String l = label.toLowerCase(Locale.ROOT), t = msg.toLowerCase(Locale.ROOT);
        for (String w : l.split("[^\\p{L}]+")) if (w.length() >= 5 && t.contains(w.substring(0, w.length() - 2))) return true;
        return false;
    }
    private static double d(String s) { return Double.parseDouble(s); }

    // ---------------- метка на колёсико ----------------
    public static void ping() {
        class_310 mc = class_310.method_1551();
        if (!MogSettings.pingMarks || mc.field_1724 == null || mc.method_1562() == null) return;
        long now = System.currentTimeMillis();
        if (now - lastPing < 250) return;
        class_239 hit = mc.field_1724.method_5745(256, 1f, false);
        if (hit.method_17783() == class_239.class_240.field_1333 && list.stream().noneMatch(o -> !o.event && o.label.equals(mc.field_1724.method_5820()))) return;
        lastPing = now;
        class_243 p = hit.method_17784();
        String me = mc.field_1724.method_5820();
        String msg;
        if (list.removeIf(o -> !o.event && o.label.equals(me))) { msg = TAG + "R"; Features.notifyMark(false); }
        else { addPing(me, p.field_1352, p.field_1351, p.field_1350); msg = String.format(Locale.ROOT, "%sP %.1f %.1f %.1f", TAG, p.field_1352, p.field_1351, p.field_1350); Features.notifyMark(true); }
        int sent = 0;
        for (class_640 info : mc.method_1562().method_2880()) {
            String n = info.method_2966().name();
            if (n.equalsIgnoreCase(me) || sent >= 6) continue;
            boolean mate = MogSettings.friends.contains(n.toLowerCase(Locale.ROOT));
            if (!mate) for (var pl : MogTeam.mates(mc, 8)) if (pl.method_5820().equalsIgnoreCase(n)) mate = true;
            if (mate) { mc.method_1562().method_45730("msg " + n + " " + msg); sent++; }
        }
    }

    private static void addPing(String who, double x, double y, double z) {
        list.removeIf(o -> !o.event && o.label.equals(who));
        list.add(new Marker(who, x, y, z, 0xFFB56CFF, System.currentTimeMillis() + PING_MS, false));
    }

    private static final Pattern PING = Pattern.compile("\\[MOG]P (-?[\\d.]+) (-?[\\d.]+) (-?[\\d.]+)");
    private static final Pattern SKIN = Pattern.compile("\\[MOG]K ([0-9a-f]{1,8}) (\\d+)/(\\d+) ([A-Za-z0-9_=-]+)");
    private static final Pattern COSM = Pattern.compile("\\[MOG]C ([a-z_0-9]+) ([a-z_0-9]+)(?: ([a-z_0-9]+))?");

    /** Любое сообщение с [MOG] — служебное: разбираем и прячем из чата. Возвращает true, если сообщение надо скрыть. */
    public static boolean onTagged(String text, String senderHint) {
        int tag = text.indexOf(TAG);
        if (tag < 0) return false;
        class_310 mc = class_310.method_1551();
        if (mc.field_1724 == null) return true;
        String before = text.substring(0, tag);
        String me = mc.field_1724.method_5820();
        String who = senderHint;
        if (who == null && mc.method_1562() != null) {
            int best = Integer.MAX_VALUE;
            for (class_640 info : mc.method_1562().method_2880()) {
                String n = info.method_2966().name();
                int at = before.indexOf(n);
                if (at >= 0 && !n.equalsIgnoreCase(me) && at < best) { best = at; who = n; }
            }
        }
        if (who == null || who.equalsIgnoreCase(me)) return true;
        // своё же эхо «[Я -> Друг] …» / «Вы шепчете Друг: …» — просто прячем
        boolean outgoing = senderHint == null && Pattern.compile("(?iu)(->|→)\\s*" + Pattern.quote(who) + "|whisper to|вы шепчете|ты шепчешь|to\\s+" + Pattern.quote(who)).matcher(before).find();
        if (outgoing) return true;
        mogUsers.add(who.toLowerCase(Locale.ROOT));
        Matcher m = PING.matcher(text);
        if (m.find()) addPing(who, d(m.group(1)), d(m.group(2)), d(m.group(3)));
        else if (text.contains(TAG + "R")) { final String w = who; list.removeIf(o -> !o.event && o.label.equals(w)); }
        m = COSM.matcher(text);
        if (m.find()) MogCosmetics.receive(who, m.group(1), m.group(2), m.group(3));
        int ti = text.indexOf(TAG + "T ");
        if (ti >= 0) dev.mog.client.core.Squad.receive(who, text.substring(ti + TAG.length() + 2).trim());
        int vi = text.indexOf(TAG + "V ");
        if (vi >= 0) dev.mog.client.core.Bridge.voiceIn(who, text.substring(vi + TAG.length() + 2).trim());
        m = SKIN.matcher(text);
        if (m.find()) dev.mog.client.core.SkinShare.receive(who, m.group(1), Integer.parseInt(m.group(2)), Integer.parseInt(m.group(3)), m.group(4));
        return true;
    }

    // ---------------- отрисовка поверх экрана ----------------
    public static void render(class_332 g) {
        class_310 mc = class_310.method_1551();
        if (mc.field_1724 == null || list.isEmpty()) return;
        long now = System.currentTimeMillis();
        list.removeIf(m -> m.expire < now);
        var cam = mc.field_1773.method_19418();
        class_243 c = cam.method_71156();
        double yaw = Math.toRadians(cam.method_19330()), pitch = Math.toRadians(cam.method_19329());
        // базис камеры
        double fx = -Math.sin(yaw) * Math.cos(pitch), fy = -Math.sin(pitch), fz = Math.cos(yaw) * Math.cos(pitch);
        double rx = -Math.cos(yaw), ry = 0, rz = -Math.sin(yaw);
        double ux = ry * fz - rz * fy, uy = rz * fx - rx * fz, uz = rx * fy - ry * fx;
        int w = g.method_51421(), h = g.method_51443();
        double k = (h / 2.0) / Math.tan(Math.toRadians(mc.field_1690.method_41808().method_41753()) / 2.0);
        var font = mc.field_1772;
        for (Marker m : list) {
            double dx = m.x - c.field_1352, dy = m.y + 1.0 - c.field_1351, dz = m.z - c.field_1350;
            double zc = dx * fx + dy * fy + dz * fz, xc = dx * rx + dy * ry + dz * rz, yc = dx * ux + dy * uy + dz * uz;
            double sx, sy;
            boolean off = false;
            if (zc > 0.1) { sx = w / 2.0 + xc / zc * k; sy = h / 2.0 - yc / zc * k; }
            else { double l = Math.max(1e-3, Math.hypot(xc, yc)); sx = w / 2.0 + xc / l * w; sy = h / 2.0 - yc / l * h; off = true; }
            if (sx < 12 || sx > w - 12 || sy < 20 || sy > h - 30) off = true;
            int px = (int) Math.max(12, Math.min(w - 12, sx)), py = (int) Math.max(20, Math.min(h - 30, sy));
            int dist = (int) Math.sqrt(dx * dx + dy * dy + dz * dz);
            // ромб
            for (int i = 0; i <= 5; i++) {
                g.method_25294(px - i - 1, py - 6 + i, px + i + 1, py - 5 + i, 0xA0000000);
                g.method_25294(px - i - 1, py + 6 - i, px + i + 1, py + 7 - i, 0xA0000000);
            }
            for (int i = 0; i <= 4; i++) {
                g.method_25294(px - i, py - 5 + i, px + i, py - 4 + i, m.color);
                g.method_25294(px - i, py + 5 - i, px + i, py + 6 - i, m.color);
            }
            if (!off || m.event) {
                String label = m.label, sub = dist + " м";
                int lw = font.method_27525(dev.mog.client.core.Gx.c(label)), sw = font.method_27525(dev.mog.client.core.Gx.c(sub));
                Ui.round(g, px - lw / 2 - 4, py - 20, lw + 8, 12, 0xB0100A1E);
                g.method_51439(font, dev.mog.client.core.Gx.c(label), px - lw / 2, py - 18, m.event ? 0xFFFDE68A : 0xFFE9DDFF, false);
                g.method_51439(font, dev.mog.client.core.Gx.c(sub), px - sw / 2, py + 9, 0xFFFFFFFF, true);
            }
        }
    }
}
