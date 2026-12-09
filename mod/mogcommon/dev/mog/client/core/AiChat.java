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
}
