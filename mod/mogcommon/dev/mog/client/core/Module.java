package dev.mog.client.core;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Модуль (функция) в меню на правый Shift. */
public class Module {
    public enum Cat { VISUALS("Визуалы"), HUD("Интерфейс"), UTILITIES("Утилиты"); public final String title; Cat(String t) { title = t; } }

    public final String id, name, desc; public final Cat cat;
    public final List<Setting> settings = new ArrayList<>();
    public int key = -1; // клавиша-переключатель (GLFW), 1000+N — кнопка мыши
    private boolean on;
    private Supplier<Boolean> getter; private Consumer<Boolean> setter;
    public Runnable action; // для модулей-кнопок (открыть экран)

    public Module(String id, String name, Cat cat, boolean def, String desc) { this.id = id; this.name = name; this.cat = cat; this.on = def; this.desc = desc; }

    /** Модуль, который хранит состояние в уже существующем поле. */
    public Module bind(Supplier<Boolean> g, Consumer<Boolean> s) { getter = g; setter = s; return this; }
    public Module add(Setting s) { settings.add(s); return this; }

    public boolean on() { return getter != null ? getter.get() : on; }
    public void set(boolean v) { if (setter != null) setter.accept(v); else on = v; }
    public void toggle() { set(!on()); }

    public Setting s(String id) { for (Setting s : settings) if (s.id.equals(id)) return s; throw new IllegalArgumentException(id); }
}
