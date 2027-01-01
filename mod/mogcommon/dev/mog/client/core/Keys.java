package dev.mog.client.core;

/** Названия клавиш GLFW для меню. */
public final class Keys {
    private Keys() {}
    public static String name(int k) {
        if (k < 0) return "—";
        if (k >= 1000) return new String[] { "ЛКМ", "ПКМ", "Колёсико", "Мышь 4", "Мышь 5", "Мышь 6", "Мышь 7", "Мышь 8" }[Math.min(7, k - 1000)];
        if (k >= 65 && k <= 90) return "" + (char) k;
        if (k >= 48 && k <= 57) return "" + (char) k;
        if (k >= 290 && k <= 301) return "F" + (k - 289);
        if (k >= 320 && k <= 329) return "Num " + (k - 320);
        switch (k) {
            case 32: return "Пробел"; case 258: return "Tab"; case 280: return "Caps";
            case 340: return "Л.Shift"; case 344: return "П.Shift"; case 341: return "Л.Ctrl"; case 345: return "П.Ctrl";
            case 342: return "Л.Alt"; case 346: return "П.Alt"; case 96: return "`"; case 45: return "-"; case 61: return "=";
            case 91: return "["; case 93: return "]"; case 59: return ";"; case 39: return "'"; case 44: return ","; case 46: return "."; case 47: return "/";
            case 260: return "Insert"; case 261: return "Delete"; case 268: return "Home"; case 269: return "End"; case 266: return "PgUp"; case 267: return "PgDn";
            case 262: return "→"; case 263: return "←"; case 264: return "↓"; case 265: return "↑";
            default: return "#" + k;
        }
    }
}
