package dev.mog.client.core;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/** Сортировка сундука/шалкера: план кликов (как руками), выполняется по несколько кликов за тик. */
public final class Sort {
    private Sort() {}
    public static final ArrayDeque<Integer> queue = new ArrayDeque<>();
    public static int containerId = -1;

    /** keys[i] — ключ предмета в слоте i (null — пусто). Возвращает номера слотов для кликов ЛКМ. */
    public static List<Integer> plan(String[] keys) {
        List<Integer> clicks = new ArrayList<>();
        String[] k = keys.clone();
        int n = k.length;
        for (int i = 0; i < n; i++) {
            int best = -1;
            for (int j = i; j < n; j++) if (k[j] != null && (best < 0 || k[j].compareTo(k[best]) < 0)) best = j;
            if (best < 0) break;
            if (best == i) continue;
            if (k[i] == null) { clicks.add(best); clicks.add(i); }               // перенести в пустой
            else { clicks.add(best); clicks.add(i); clicks.add(best); }          // поменять местами
            String t = k[i]; k[i] = k[best]; k[best] = t;
        }
        return clicks;
    }
    public static void start(int container, String[] keys) {
        queue.clear(); containerId = container; queue.addAll(plan(keys));
        Mc.notify(queue.isEmpty() ? "Уже отсортировано" : "Сортирую…");
    }
}
