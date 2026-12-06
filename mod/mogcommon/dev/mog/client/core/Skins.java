package dev.mog.client.core;

/** «Скины предметов»: перекрашивает меч и тотем прямо в игре (свои цвета, без чужих текстур). */
public final class Skins {
    private Skins() {}
    public static final String[] NAMES = { "Обычный", "Огненный", "Ледяной", "Изумрудный", "Аметист", "Золотой", "Тёмный", "Розовый", "Цвет клиента", "Радужный" };
    private static final int[][] PAL = {
        null,
        { 0x5A0E00, 0xFF5A1F, 0xFFE08A }, { 0x0E2A5A, 0x4FC3F7, 0xE8FBFF }, { 0x053B1E, 0x22C55E, 0xBBF7D0 },
        { 0x2A0B4F, 0xA855F7, 0xF3E8FF }, { 0x4A2A00, 0xF5B301, 0xFFF4B8 }, { 0x050508, 0x3A3A48, 0x9A9AB0 },
        { 0x4A0A2A, 0xF472B6, 0xFFE4F1 }, null, null };
    private static final String[] SWORDS = { "wooden", "stone", "copper", "iron", "golden", "diamond", "netherite" };
    private static String applied = ""; private static int tick; private static boolean spWarned;

    public static void tick() {
        if (++tick % 10 != 0) return;
        try {
            boolean sp = Mc.serverPack();
            boolean on = Modules.on("item_skins") && !sp; // на сервере свой ресурспак — свои модели мечей, наши скины их ломают
            if (sp && Modules.on("item_skins") && !spWarned) { spWarned = true; Mc.notify("На сервере свой ресурспак — скины меча и тотема выключены, чтобы предметы не ломались"); }
            if (!sp) spWarned = false;
            Module m = Modules.get("item_skins");
            int sw = on ? m.s("sword").mode : 0, to = on ? m.s("totem").mode : 0, art = on ? m.s("sword_art").mode : 0, tart = on ? m.s("totem_art").mode : 0;
            String key = sw + ":" + art + ":" + to + ":" + tart + ":" + Mc.itemsAtlasStamp() + ":" + (sw == 8 || to == 8 ? Plates.ACC : 0);
            if (key.equals(applied)) return;
            boolean first = applied.isEmpty(); applied = key;
            if (first && sw == 0 && to == 0 && art == 0 && tart == 0) return;
            Mc.PixelMap swMap = art > 0 ? artMap(art) : sw == 0 ? null : map(sw, true);
            boolean skipped = false;
            for (String s : SWORDS) { boolean cu = Mc.customItem(s + "_sword"); skipped |= cu && swMap != null; Mc.recolorItemSprite("minecraft:item/" + s + "_sword", cu ? null : swMap); }
            boolean ct = Mc.customItem("totem_of_undying"); Mc.PixelMap tm = tart > 0 ? pxMap(TotemArt.PX[tart - 1]) : to == 0 ? null : map(to, false);
            skipped |= ct && tm != null;
            Mc.recolorItemSprite("minecraft:item/totem_of_undying", ct ? null : tm);
            if (skipped && !spWarned) { spWarned = true; Mc.notify("Меч или тотем изменён ресурспаком — наш скин на него не ставлю, чтобы не ломать модель"); }
            Mc.invalidateGuiItems();
            swordArt = art > 0 ? SwordArt.PX[art - 1] : null; totemArt = tart > 0 ? TotemArt.PX[tart - 1] : null; version++;
        } catch (Throwable e) { applied = "err"; }
    }

    /** Своя текстура меча (рисунок 16×16), растягивается под размер текстуры. */
    /** Рисунок, который сейчас стоит на текстуре (для формы подсветки), иначе null. */
    public static volatile int[] swordArt, totemArt; public static volatile int version;
    public static int[] artFor(String sprite) { return sprite.endsWith("_sword") ? swordArt : sprite.endsWith("totem_of_undying") ? totemArt : null; }

    private static Mc.PixelMap artMap(int art) { return pxMap(SwordArt.PX[art - 1]); }
    private static Mc.PixelMap pxMap(int[] px) {
        return (x, y, w, h, p) -> px[Math.min(15, y * 16 / h) * 16 + Math.min(15, x * 16 / w)];
    }

    private static Mc.PixelMap map(int skin, boolean sword) {
        return (x, y, w, h, p) -> {
            int a = p >>> 24; if (a == 0) return p;
            int r = p >> 16 & 255, g = p >> 8 & 255, b = p & 255;
            float[] hsv = java.awt.Color.RGBtoHSB(r, g, b, null);
            if (sword) { // рукоять (коричневая) не трогаем
                float hue = hsv[0] * 360;
                if (hue > 10 && hue < 45 && hsv[1] > 0.3f && hsv[2] < 0.7f) return p;
            }
            float l = (0.299f * r + 0.587f * g + 0.114f * b) / 255f;
            int[] pal;
            if (skin == 8) pal = new int[] { Plates.mix(0xFF000000 | Plates.ACC, 0xFF000000, 0.75f) & 0xFFFFFF, Plates.ACC & 0xFFFFFF, Plates.mix(0xFF000000 | Plates.ACC, 0xFFFFFFFF, 0.7f) & 0xFFFFFF };
            else if (skin == 9) { int c = java.awt.Color.HSBtoRGB((x + y) / (float) (w + h), 0.75f, 1f) & 0xFFFFFF; pal = new int[] { Plates.mix(0xFF000000 | c, 0xFF000000, 0.7f) & 0xFFFFFF, c, Plates.mix(0xFF000000 | c, 0xFFFFFFFF, 0.6f) & 0xFFFFFF }; }
            else pal = PAL[skin];
            int c = l < 0.5f ? lerp(pal[0], pal[1], l * 2) : lerp(pal[1], pal[2], (l - 0.5f) * 2);
            return a << 24 | c;
        };
    }
    private static int lerp(int a, int b, float t) {
        t = Math.max(0, Math.min(1, t));
        int r = (int) ((a >> 16 & 255) + ((b >> 16 & 255) - (a >> 16 & 255)) * t), g = (int) ((a >> 8 & 255) + ((b >> 8 & 255) - (a >> 8 & 255)) * t), bl = (int) ((a & 255) + ((b & 255) - (a & 255)) * t);
        return r << 16 | g << 8 | bl;
    }
}
