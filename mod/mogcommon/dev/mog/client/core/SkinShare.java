package dev.mog.client.core;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.zip.Inflater;

/**
 * Свой скин из редактора MogLauncher.
 * Своего сервера нет: как и косметика, скин уходит игрокам с MogLauncher через /msg
 * короткими кусками «[MOG]K хэш i/n данные» и собирается у них в игре. Остальные игроки видят обычный скин.
 * Данные: base64url(deflate([число цветов][цвета RGBA][4096 индексов])) — 64×64.
 */
public final class SkinShare {
    private SkinShare() {}

    /** Что умеет конкретная версия игры. */
    public interface Host {
        void sendMsg(String to, String text);
        List<String> online();
        String me();
        Object texture(String key, int[] argb); // зарегистрировать текстуру 64×64, вернуть её id
    }
    public static Host host;

    private static String mine;          // мой закодированный скин
    private static String myHash = "";
    private static final Map<String, Object> textures = new HashMap<>();   // ник → текстура
    private static final Map<String, String[]> parts = new HashMap<>();    // ник|хэш → куски
    private static final Set<String> sentTo = new HashSet<>();
    private static final ArrayDeque<String[]> queue = new ArrayDeque<>(); // {кому, текст}
    private static long nextSend, nextScan;
    private static final int CHUNK = 200;

    /** Загрузить свой скин (пишет лаунчер в config/moglauncher-skin.txt). */
    public static void load(Path configDir) {
        try {
            Path f = configDir.resolve("moglauncher-skin.txt");
            if (!Files.exists(f)) { mine = null; return; }
            String s = Files.readString(f, StandardCharsets.UTF_8).trim();
            if (s.isEmpty() || s.length() > 6000) { mine = null; return; }
            mine = s; myHash = Integer.toHexString(s.hashCode() & 0xFFFFFF);
        } catch (Exception e) { mine = null; }
    }

    public static boolean hasOwn() { return mine != null; }

    /** Текстура скина игрока (или null — тогда обычный скин). */
    public static Object textureFor(String name) {
        if (name == null || host == null) return null;
        String n = name.toLowerCase(Locale.ROOT);
        if (n.equalsIgnoreCase(host.me()) && mine != null && !textures.containsKey(n)) {
            int[] px = decode(mine);
            if (px != null) textures.put(n, host.texture("self", px));
        }
        return textures.get(n);
    }

    public static void reset() { sentTo.clear(); queue.clear(); parts.clear(); textures.keySet().removeIf(k -> host == null || !k.equalsIgnoreCase(host.me())); }

    /** Пришёл кусок скина от игрока. */
    public static void receive(String who, String hash, int i, int n, String data) {
        if (n <= 0 || n > 40 || i < 1 || i > n) return;
        String key = who.toLowerCase(Locale.ROOT) + "|" + hash;
        String[] arr = parts.computeIfAbsent(key, k -> new String[n]);
        if (arr.length != n) return;
        arr[i - 1] = data;
        for (String s : arr) if (s == null) return;
        parts.remove(key);
        int[] px = decode(String.join("", arr));
        if (px != null && host != null) textures.put(who.toLowerCase(Locale.ROOT), host.texture("p_" + who.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_]", "_"), px));
        // ответим своим скином, если ещё не отправляли
        if (!sentTo.contains(who.toLowerCase(Locale.ROOT))) sendTo(who);
    }

    /** Общая очередь служебных /msg (скин, команда, голос) — одна на всё, чтобы сервер не посчитал спамом. */
    /** Служебные /msg только если игрок сам включил «Обмен с друзьями через ЛС». */
    public static boolean allowed() { return Modules.on("msg_share"); }
    /** Служебные коды уходят ТОЛЬКО тем, кого ты сам добавил в друзья в лаунчере — никогда случайным игрокам. */
    private static volatile Set<String> friendsRef = Set.of();
    public static boolean okTo(String who) { return allowed() && who != null && friendsRef.contains(who.toLowerCase(Locale.ROOT)); }
    public static boolean isFriend(String who) { return who != null && friendsRef.contains(who.toLowerCase(Locale.ROOT)); }
    public static void send(String to, String text, boolean urgent) {
        if (!okTo(to)) return;
        String[] m = { to, text };
        if (urgent) queue.addFirst(m); else queue.add(m);
        while (queue.size() > 120) queue.pollLast();
    }
    public static int queued() { return queue.size(); }

    /** Поставить в очередь отправку своего скина игроку. */
    public static void sendTo(String who) {
        if (mine == null || !okTo(who)) return;
        sentTo.add(who.toLowerCase(Locale.ROOT));
        int n = (mine.length() + CHUNK - 1) / CHUNK;
        for (int i = 0; i < n; i++) {
            String part = mine.substring(i * CHUNK, Math.min(mine.length(), (i + 1) * CHUNK));
            queue.add(new String[] { who, "[MOG]K " + myHash + " " + (i + 1) + "/" + n + " " + part });
        }
    }

    /** Каждый тик: по одному сообщению раз в 1,2 с (чтобы сервер не посчитал спамом). */
    public static void tick(Set<String> mogUsers, Set<String> friends) {
        if (friends != null) friendsRef = friends;
        if (host == null) return;
        if (!allowed()) { queue.clear(); return; }
        long now = System.currentTimeMillis();
        if (!queue.isEmpty() && now >= nextSend) {
            String[] m = queue.poll();
            if (okTo(m[0])) try { host.sendMsg(m[0], m[1]); } catch (Throwable ignored) {}
            nextSend = now + (queue.size() > 6 ? 900 : 700);
        }
        if (mine != null && queue.isEmpty() && now >= nextScan) {
            nextScan = now + 3000;
            String me = host.me();
            for (String nm : host.online()) {
                String l = nm.toLowerCase(Locale.ROOT);
                if (l.equalsIgnoreCase(me) || sentTo.contains(l)) continue;
                if (mogUsers.contains(l)) { sendTo(nm); break; } // только тем, у кого точно MogLauncher — остальным коды не шлём
            }
        }
    }

    /** Разобрать закодированный скин в 4096 пикселей ARGB. */
    public static int[] decode(String s) {
        try {
            byte[] z = Base64.getUrlDecoder().decode(s.trim());
            Inflater inf = new Inflater();
            inf.setInput(z);
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            while (!inf.finished()) { int k = inf.inflate(buf); if (k == 0 && (inf.needsInput() || inf.needsDictionary())) break; bo.write(buf, 0, k); if (bo.size() > 20000) return null; }
            inf.end();
            byte[] d = bo.toByteArray();
            int nc = d[0] & 255; if (nc == 0) nc = 256;
            if (d.length != 1 + nc * 4 + 4096) return null;
            int[] pal = new int[nc];
            for (int i = 0; i < nc; i++) { int o = 1 + i * 4; pal[i] = ((d[o + 3] & 255) << 24) | ((d[o] & 255) << 16) | ((d[o + 1] & 255) << 8) | (d[o + 2] & 255); }
            int[] px = new int[4096];
            for (int i = 0; i < 4096; i++) { int idx = d[1 + nc * 4 + i] & 255; px[i] = idx < nc ? pal[idx] : 0; }
            return px;
        } catch (Exception e) { return null; }
    }
}
