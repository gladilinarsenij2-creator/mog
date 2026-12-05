package dev.mog.client.core;

import java.util.regex.Pattern;

/** «Стример-режим»: прячет твой ник и номер анархии во всём тексте игры. */
public final class Streamer {
    private Streamer() {}
    private static final Pattern ANARCHY = Pattern.compile("(?iu)(анархи[яиюей]|anarchy|гриф|survival)([ \\-_#№]*)(\\d+)");
    private static String name; private static volatile boolean on;
    /** Обновляется раз в тик. */
    public static void tick() { try { on = Modules.on("streamer"); if (name == null) name = Mc.userName(); } catch (Throwable ignored) {} }
    private static boolean hasDigit(String s) { for (int i = 0; i < s.length(); i++) { char c = s.charAt(i); if (c >= '0' && c <= '9') return true; } return false; }
    public static String filter(String s) {
        if (!on || s == null || s.isEmpty()) return s;
        try {
            Module m = Modules.get("streamer");
            if (m.s("nick").bool && name != null && name.length() > 2 && s.contains(name)) s = s.replace(name, "Hit Player");
            if (m.s("server").bool && hasDigit(s) && ANARCHY.matcher(s).find()) s = ANARCHY.matcher(s).replaceAll("$1$2***");
            if (m.s("coords").bool && (s.startsWith("XYZ") || s.startsWith("Block:") || s.startsWith("Chunk") || s.startsWith("Facing"))) s = s.replaceAll("-?\\d+(\\.\\d+)?", "***");
        } catch (Throwable ignored) {}
        return s;
    }
}
