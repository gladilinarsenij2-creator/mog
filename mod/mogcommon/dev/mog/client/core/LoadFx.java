package dev.mog.client.core;

/** Логика экрана загрузки: пока идёт загрузка — только наш экран; после — плавно гасим его. */
public final class LoadFx {
    private static final java.util.WeakHashMap<Object, Long> doneAt = new java.util.WeakHashMap<>();
    /** true — загрузка ещё идёт (ванильный экран не рисуем). */
    /** Сколько загружено (0..1), плавно. */
    public static volatile float progress, shown;
    private static void readProgress(Object overlay) {
        try {
            for (var f : overlay.getClass().getDeclaredFields())
                if (f.getType() == float.class && !java.lang.reflect.Modifier.isStatic(f.getModifiers())) { f.setAccessible(true); progress = Math.max(progress, f.getFloat(overlay)); break; }
        } catch (Throwable ignored) {}
    }
    public static boolean loading(Object overlay) {
        readProgress(overlay);
        try {
            for (Class<?> c = overlay.getClass(); c != null; c = c.getSuperclass())
                for (var f : c.getDeclaredFields()) {
                    Class<?> t = f.getType();
                    if (t.isInterface()) {
                        try { var m = t.getMethod("isDone"); f.setAccessible(true); Object v = f.get(overlay); if (v == null) continue; return !(Boolean) m.invoke(v); } catch (NoSuchMethodException ignored) {}
                        try { var m = t.getMethod("method_18787"); f.setAccessible(true); Object v = f.get(overlay); if (v == null) continue; return !(Boolean) m.invoke(v); } catch (NoSuchMethodException ignored) {}
                    }
                }
        } catch (Throwable ignored) {}
        return false;
    }
    /** Прозрачность нашего экрана после окончания загрузки (гаснет за 0.5 с). */
    public static float fade(Object overlay) {
        long now = System.currentTimeMillis();
        Long d = doneAt.computeIfAbsent(overlay, k -> now);
        return Math.max(0f, 1f - (now - d) / 500f);
    }
}
