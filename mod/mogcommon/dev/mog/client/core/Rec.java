package dev.mog.client.core;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Запись игры: клавиша (по умолчанию F8) просит лаунчер нажать Win+Alt+R —
 * это запись Xbox Game Bar, встроенная в Windows. Видео: «Видео → Клипы».
 */
public final class Rec {
    private Rec() {}
    public static boolean on; public static long since;
    public static void toggle(boolean v) {
        if (v == on) return;
        on = v; since = System.currentTimeMillis();
        try {
            Path f = net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("moglauncher-record.req");
            Files.writeString(f, (v ? "start " : "stop ") + since);
        } catch (Exception ignored) {}
        Mc.notify(v ? "Запись началась (Xbox Game Bar) — F8 чтобы остановить" : "Запись сохранена: Видео → Клипы");
    }
    public static void render(Gx g) {
        if (!on) return;
        long s = (System.currentTimeMillis() - since) / 1000;
        String t = String.format("ЗАПИСЬ %d:%02d", s / 60, s % 60);
        int w = g.width(t) + 18, x = g.w() / 2 - w / 2, y = 4;
        g.round(x, y, w, 12, 0xC0111116);
        if ((System.currentTimeMillis() / 500) % 2 == 0) g.round(x + 4, y + 3, 6, 6, 0xFFFF3B4E);
        g.text(t, x + 13, y + 2, 0xFFFFFFFF);
    }
}
