package dev.mog.client.core;

import com.google.gson.*;
import java.net.URI;
import java.net.http.*;
import java.nio.file.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * Связь игры с лаунчером MogLauncher на этом же компьютере (127.0.0.1): музыка, голосовой чат.
 * Лаунчер пишет порт в config/moglauncher-bridge.txt. Ничего не уходит в интернет.
 */
public final class Bridge {
    private Bridge() {}
    private static HttpClient http;
    private static String url, token;
    private static volatile String payload;
    private static volatile boolean busy;
    private static long next, nextFile;
    public static volatile boolean connected, musicPlaying;
    public static volatile String musicTitle = "";
    /** Музыка лаунчера: есть ли трек (не остановлен), пауза, артист, позиция, громкость, результаты поиска. */
    public static volatile boolean musicHas, musicLoading;
    public static volatile String musicArtist = "", resultsTitle = "", musicSource = "";
    public static volatile double musicPos, musicDur, musicVol = 0.7;
    public static volatile java.util.List<String[]> results = java.util.List.of();
    public static volatile int musicIndex = -1;
    public static volatile Set<String> speaking = Set.of();
    public static volatile boolean voiceReady;
    private static final ConcurrentLinkedQueue<String[]> inbox = new ConcurrentLinkedQueue<>();
    private static final ConcurrentLinkedQueue<String> cmds = new ConcurrentLinkedQueue<>();
    private static final ConcurrentLinkedQueue<String[]> outbox = new ConcurrentLinkedQueue<>();
    private static final ConcurrentLinkedQueue<String[]> modIn = new ConcurrentLinkedQueue<>();
    public static Path configDir;

    /** Голосовое служебное сообщение от игрока — передаём лаунчеру. */
    public static void voiceIn(String who, String body) { inbox.add(new String[] { who, body }); while (inbox.size() > 200) inbox.poll(); }
    public static void command(String c) { cmds.add(c); }

    /** Каждый тик игры. */
    public static void tick(Set<String> mogUsers) {
        long now = System.currentTimeMillis();
        applyMods();
        // отправка того, что попросил лаунчер (сигналы голоса)
        String[] o;
        while ((o = outbox.poll()) != null) SkinShare.send(o[0], "[MOG]V " + o[1], true);
        if (now >= nextFile) { nextFile = now + 5000; readFile(); }
        if (url == null || busy || now < next) return;
        next = now + 200;
        JsonObject j = new JsonObject();
        boolean in = Mc.inGame();
        j.addProperty("inGame", in);
        if (in) {
            j.addProperty("me", SkinShare.host != null ? SkinShare.host.me() : "");
            j.addProperty("server", Mc.serverId());
            double[] e = Mc.eye(); JsonArray p = new JsonArray(); for (double d : e) p.add(d); j.add("pos", p);
            JsonArray sq = new JsonArray(); for (String s : Squad.members) sq.add(s); j.add("squad", sq);
            JsonArray mu = new JsonArray(); for (String s : mogUsers) mu.add(s); j.add("mog", mu);
            JsonArray near = new JsonArray();
            for (Object[] pl : Mc.playersPos(96)) { JsonArray a = new JsonArray(); a.add((String) pl[0]); a.add((double) pl[1]); a.add((double) pl[2]); a.add((double) pl[3]); near.add(a); }
            j.add("near", near);
            if (SkinShare.host != null) { JsonArray on = new JsonArray(); for (String s : SkinShare.host.online()) on.add(s); j.add("online", on); }
        }
        Module v = Modules.get("voice");
        j.addProperty("voiceOn", v != null && v.on());
        if (v != null) {
            j.addProperty("voiceMode", v.s("mode").mode);          // 0 — рядом + команда, 1 — только команда
            j.addProperty("ptt", v.s("ptt").bool);
            j.addProperty("talk", !v.s("ptt").bool || (Mc.keyDown(Modules.pttKey()) && Mc.screenFree()));
            j.addProperty("radius", v.s("radius").num);
            j.addProperty("volume", v.s("volume").num);
        }
        JsonArray ib = new JsonArray(); String[] m; while ((m = inbox.poll()) != null) { JsonArray a = new JsonArray(); a.add(m[0]); a.add(m[1]); ib.add(a); }
        j.add("inbox", ib);
        JsonArray cm = new JsonArray(); String c; while ((c = cmds.poll()) != null) cm.add(c); j.add("cmd", cm);
        payload = j.toString();
        busy = true;
        Thread t = new Thread(Bridge::send, "mog-bridge"); t.setDaemon(true); t.start();
    }

    /** Изменения модулей от помощника лаунчера: [id, ключ, значение]; ключ «on» — включить/выключить. */
    private static void applyMods() {
        String[] m; boolean any = false; String last = null;
        while ((m = modIn.poll()) != null) {
            try {
                Module mod = Modules.get(m[0]); if (mod == null) continue;
                String v = m[2].trim().toLowerCase(java.util.Locale.ROOT);
                if (m[1].equals("on")) mod.set(v.equals("1") || v.equals("true") || v.equals("on") || v.equals("вкл"));
                else { Setting st = mod.s(m[1]); if (st == null) continue; if (st.type == Setting.Type.BOOL) st.bool = v.equals("1") || v.equals("true") || v.equals("on") || v.equals("вкл"); else st.parse(m[2].trim()); }
                any = true; last = mod.name;
            } catch (Throwable ignored) {}
        }
        if (any) { Modules.save(); try { Mc.notify("Помощник: изменено — " + last); } catch (Throwable ignored) {} }
    }
    private static String str(JsonObject o, String k) { return o.has(k) && !o.get(k).isJsonNull() ? o.get(k).getAsString() : ""; }
    private static double num(JsonObject o, String k) { try { return o.has(k) ? o.get(k).getAsDouble() : 0; } catch (Exception e) { return 0; } }

    private static void readFile() {
        try {
            if (configDir == null) return;
            Path f = configDir.resolve("moglauncher-bridge.txt");
            if (!Files.exists(f)) { url = null; connected = false; return; }
            String[] s = Files.readString(f).trim().split("\\s+");
            url = "http://127.0.0.1:" + Integer.parseInt(s[0]) + "/sync"; token = s.length > 1 ? s[1] : "";
            if (http == null) http = HttpClient.newBuilder().connectTimeout(Duration.ofMillis(600)).build();
        } catch (Exception e) { url = null; }
    }

    private static void send() {
        try {
            HttpRequest rq = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofMillis(900)).header("X-Mog", token)
                .POST(HttpRequest.BodyPublishers.ofString(payload)).build();
            HttpResponse<String> r = http.send(rq, HttpResponse.BodyHandlers.ofString());
            JsonObject j = JsonParser.parseString(r.body()).getAsJsonObject();
            connected = true;
            if (j.has("music")) {
                JsonObject mu = j.getAsJsonObject("music");
                musicPlaying = mu.get("playing").getAsBoolean();
                Cover.set(str(mu, "art")); musicTitle = str(mu, "title"); musicArtist = str(mu, "artist"); musicSource = str(mu, "source");
                musicHas = mu.has("has") && mu.get("has").getAsBoolean();
                musicPos = num(mu, "pos"); musicDur = num(mu, "dur"); if (mu.has("vol")) musicVol = num(mu, "vol");
                musicIndex = mu.has("index") ? mu.get("index").getAsInt() : -1;
                musicLoading = mu.has("loading") && mu.get("loading").getAsBoolean();
                resultsTitle = str(mu, "resultsTitle");
                if (mu.has("results")) { java.util.List<String[]> rl = new java.util.ArrayList<>(); for (JsonElement e : mu.getAsJsonArray("results")) { JsonArray a = e.getAsJsonArray(); rl.add(new String[] { a.get(0).getAsString(), a.get(1).getAsString(), a.size() > 2 ? a.get(2).getAsString() : "" }); } results = rl; }
            }
            if (j.has("ai")) for (JsonElement e : j.getAsJsonArray("ai")) { try { JsonObject o = e.getAsJsonObject(); java.util.List<String[]> acts = new java.util.ArrayList<>();
                if (o.has("a")) for (JsonElement x : o.getAsJsonArray("a")) { JsonArray a = x.getAsJsonArray(); if (a.size() >= 2) acts.add(new String[] { a.get(0).getAsString(), a.get(1).getAsString() }); }
                AiChat.reply(str(o, "t"), acts); } catch (Exception ignored) {} }
            if (j.has("mods")) for (JsonElement e : j.getAsJsonArray("mods")) { JsonArray a = e.getAsJsonArray(); if (a.size() >= 3) modIn.add(new String[] { a.get(0).getAsString(), a.get(1).getAsString(), a.get(2).getAsString() }); }
            if (j.has("out")) for (JsonElement e : j.getAsJsonArray("out")) { JsonArray a = e.getAsJsonArray(); outbox.add(new String[] { a.get(0).getAsString(), a.get(1).getAsString() }); }
            if (j.has("speaking")) { Set<String> s = new HashSet<>(); for (JsonElement e : j.getAsJsonArray("speaking")) s.add(e.getAsString().toLowerCase(Locale.ROOT)); speaking = s; }
            voiceReady = j.has("voiceReady") && j.get("voiceReady").getAsBoolean();
        } catch (Exception e) { connected = false; musicPlaying = false; }
        finally { busy = false; }
    }
}
