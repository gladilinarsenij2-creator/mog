package dev.mog.client.core;

/** Настройка модуля: галочка, выбор из списка или число. */
public final class Setting {
    public enum Type { BOOL, MODE, NUM }
    public final String id, name; public final Type type;
    public boolean bool; public int mode; public String[] modes; public double num, min, max, step;
    public java.util.function.Consumer<Setting> onChange;

    private Setting(String id, String name, Type t) { this.id = id; this.name = name; this.type = t; }
    public static Setting bool(String id, String name, boolean v) { Setting s = new Setting(id, name, Type.BOOL); s.bool = v; return s; }
    public static Setting mode(String id, String name, int v, String... modes) { Setting s = new Setting(id, name, Type.MODE); s.mode = v; s.modes = modes; return s; }
    public static Setting num(String id, String name, double v, double min, double max, double step) {
        Setting s = new Setting(id, name, Type.NUM); s.num = v; s.min = min; s.max = max; s.step = step; return s;
    }
    public Setting onChange(java.util.function.Consumer<Setting> c) { onChange = c; return this; }
    public void changed() { if (onChange != null) onChange.accept(this); }
    public String modeName() { return modes[Math.max(0, Math.min(modes.length - 1, mode))]; }
    public String value() { return type == Type.BOOL ? "" + bool : type == Type.MODE ? "" + mode : "" + num; }
    public void parse(String v) {
        try {
            if (type == Type.BOOL) bool = Boolean.parseBoolean(v);
            else if (type == Type.MODE) mode = Math.max(0, Math.min(modes.length - 1, Integer.parseInt(v)));
            else num = Math.max(min, Math.min(max, Double.parseDouble(v)));
        } catch (Exception ignored) {}
    }
}
