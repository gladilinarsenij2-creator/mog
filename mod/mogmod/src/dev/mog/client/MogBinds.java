package dev.mog.client;

import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.class_310;
import org.lwjgl.glfw.GLFW;

/**
 * Бинды MogLauncher: клавиша или кнопка мыши → команда (/home) или сообщение в чат.
 * Настраиваются в лаунчере, файл config/moglauncher-binds.txt: строки «код=текст».
 * Код < 1000 — клавиша (GLFW), 1000+N — кнопка мыши N (2 — колёсико, 3/4 — боковые).
 */
public final class MogBinds {
    private MogBinds() {}

    private static final class Bind { int code; String text; boolean down; long last; }
    private static final List<Bind> binds = new ArrayList<>();

    /** Для HUD «Hotkeys»: [команда, клавиша]. */
    public static List<String[]> list() {
        List<String[]> out = new ArrayList<>();
        for (Bind b : binds) out.add(new String[] { b.text, dev.mog.client.core.Keys.name(b.code) });
        return out;
    }

    public static void load() {
        binds.clear();
        try {
            for (String l : Files.readAllLines(FabricLoader.getInstance().getConfigDir().resolve("moglauncher-binds.txt"))) {
                int i = l.indexOf('=');
                if (i <= 0 || l.startsWith("#")) continue;
                Bind b = new Bind();
                b.code = Integer.parseInt(l.substring(0, i).trim());
                b.text = l.substring(i + 1).trim();
                if (!b.text.isEmpty()) binds.add(b);
            }
        } catch (Exception ignored) {}
    }

    public static void tick(class_310 mc) {
        if (binds.isEmpty() || mc.field_1724 == null || mc.method_1562() == null) return;
        long h = mc.method_22683().method_4490();
        boolean free = mc.field_1755 == null; // не срабатывать, пока открыт чат или меню
        long now = System.currentTimeMillis();
        for (Bind b : binds) {
            if (b.code < 0 || b.text.length() < 2) continue;
            boolean down = b.code >= 1000 ? GLFW.glfwGetMouseButton(h, b.code - 1000) == GLFW.GLFW_PRESS : GLFW.glfwGetKey(h, b.code) == GLFW.GLFW_PRESS;
            if (down && !b.down && free && now - b.last > 300) {
                b.last = now;
                if (b.text.startsWith("/")) mc.method_1562().method_45730(b.text.substring(1));
                else mc.method_1562().method_45729(b.text);
            }
            b.down = down;
        }
    }

    // ---------------- редактирование в игре (Кейбинд менеджер) ----------------
    public static int size() { return binds.size(); }
    public static int code(int i) { return binds.get(i).code; }
    public static String text(int i) { return binds.get(i).text; }
    public static void add() { Bind b = new Bind(); b.code = -1; b.text = "/"; binds.add(b); }
    public static void remove(int i) { binds.remove(i); save(); }
    public static void setCode(int i, int code) { binds.get(i).code = code; save(); }
    public static void setText(int i, String t) { binds.get(i).text = t; }
    public static void save() {
        StringBuilder sb = new StringBuilder("# бинды MogLauncher: код=команда (изменены в игре)\n");
        for (Bind b : binds) if (b.code >= 0 && !b.text.isBlank() && !b.text.equals("/")) sb.append(b.code).append('=').append(b.text).append('\n');
        try { java.nio.file.Files.writeString(FabricLoader.getInstance().getConfigDir().resolve("moglauncher-binds.txt"), sb.toString()); } catch (Exception ignored) {}
    }
}
