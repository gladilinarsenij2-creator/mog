package dev.mog.client.core;

import java.util.HashMap;
import java.util.Map;

/** Плавное раскрытие крыльев у каждого игрока: стоит — сложены, бежит/прыгает/летит — раскрыты. */
public final class WingState {
    private static final Map<Integer, double[]> S = new HashMap<>();
    private static long lastClean;
    private WingState() {}

    public static boolean wears(String[] cs) { return cs != null && cs.length > 2 && cs[2] != null && cs[2].contains("wings"); }

    /** 0 — сложены, 1 — раскрыты. */
    public static double open(int id, boolean want) {
        long now = System.currentTimeMillis();
        double[] s = S.computeIfAbsent(id, k -> new double[] { want ? 1 : 0, now });
        double dt = Math.min(0.25, (now - s[1]) / 1000.0); s[1] = now;
        double target = want ? 1 : 0;
        s[0] += (target - s[0]) * (1 - Math.exp(-dt * (want ? 7.0 : 3.5)));
        if (now - lastClean > 30000) { lastClean = now; S.values().removeIf(v -> now - v[1] > 30000); }
        return s[0];
    }
}
