package dev.mog.client;

import java.lang.reflect.Field;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Supplier;
import dev.mog.client.core.SkinShare;
import net.minecraft.class_12079;
import net.minecraft.class_2960;
import net.minecraft.class_310;
import net.minecraft.class_640;
import net.minecraft.class_7920;
import net.minecraft.class_8685;

/** Свой скин из редактора: подменяем скин игрока прямо в игре, у игроков с MogLauncher. */
public final class MogSkinApply {
    private MogSkinApply() {}
    private static Field f;
    private static final Map<class_640, Supplier<class_8685>> orig = new WeakHashMap<>();
    private static final Map<class_640, class_2960> applied = new WeakHashMap<>();
    private static int tick;

    @SuppressWarnings("unchecked")
    public static void tick(class_310 mc) {
        if (mc.method_1562() == null || ++tick % 10 != 0) return;
        try {
            if (f == null) { for (Field x : class_640.class.getDeclaredFields()) if (Supplier.class.isAssignableFrom(x.getType())) { f = x; f.setAccessible(true); } }
            if (f == null) return;
            for (class_640 pi : mc.method_1562().method_2880()) {
                Object tex = SkinShare.textureFor(pi.method_2966().name());
                if (tex instanceof class_2960 id) {
                    if (id.equals(applied.get(pi))) continue;
                    Supplier<class_8685> o = orig.computeIfAbsent(pi, k -> { try { return (Supplier<class_8685>) f.get(k); } catch (Exception e) { return null; } });
                    if (o == null) continue;
                    class_12079.class_12081 body = new class_12079.class_10726(id, id);
                    f.set(pi, (Supplier<class_8685>) () -> { class_8685 s = o.get(); return new class_8685(body, s.comp_1627(), s.comp_1628(), class_7920.field_41123, false); });
                    applied.put(pi, id);
                } else if (applied.containsKey(pi)) {
                    f.set(pi, orig.remove(pi)); applied.remove(pi);
                }
            }
        } catch (Throwable ignored) {}
    }
}
