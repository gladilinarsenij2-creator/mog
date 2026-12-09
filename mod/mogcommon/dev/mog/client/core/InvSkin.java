package dev.mog.client.core;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Свой фон инвентаря (любая картинка вместо серого окна) и красивое наведение на предмет:
 * свечение в цвет клиента и плавное увеличение предмета под курсором.
 */
public final class InvSkin {
    private InvSkin() {}
    public static Path file() { return FabricLoader.getInstance().getConfigDir().resolve("moglauncher-inventory.png"); }
    public static boolean hasImage() { return Files.exists(file()); }

    /** Рисовать ли свой фон: playerInv — обычный инвентарь (E), иначе сундук/печь и т.п. */
    public static boolean on(boolean playerInv) {
        try { tick(); } catch (Throwable ignored) {}
        if (PvpVisuals.winter("inv")) return true;
        try { Module m = Modules.get("inventory_skin"); return m.on() && hasImage() && (playerInv || m.s("where").mode == 1); } catch (Throwable e) { return false; }
    }

    /** Картинка на месте окна инвентаря и тёмные ячейки под слотами. slots — {x, y} относительно (x, y). */
    public static void panel(Gx g, int x, int y, int w, int h, List<int[]> slots) {
        if (PvpVisuals.winter("inv")) { PvpVisuals.winterPanel(g, x, y, w, h, slots); return; }
        Module m = Modules.get("inventory_skin");
        if (m.s("frame").bool) { g.round(x - 2, y - 2, w + 4, h + 4, (0xC0 << 24) | (Plates.ACC & 0xFFFFFF)); }
        if (!g.fileImage(file(), x, y, w, h, 0xFFFFFFFF)) return;
        int dim = (int) Math.round(m.s("dim").num * 2.55);
        if (dim > 0) g.fill(x, y, x + w, y + h, Math.min(255, dim) << 24);
        int sa = (int) Math.round(m.s("slots").num * 2.55);
        if (sa > 0) for (int[] s : slots) {
            g.round(x + s[0] - 1, y + s[1] - 1, 18, 18, (Math.min(255, sa) << 24) | 0x0E0D13);
            g.fill(x + s[0] - 1, y + s[1] + 16, x + s[0] + 17, y + s[1] + 17, (Math.min(255, sa / 2) << 24) | 0xFFFFFF);
        }
    }

    // ---------- наведение на предмет ----------
    public static Object hovered; private static Object last; private static long since;
    public static boolean hoverOn() { try { return Modules.on("slot_hover"); } catch (Throwable e) { return false; } }
    public static boolean hideVanilla() { try { return hoverOn() && Modules.get("slot_hover").s("hide_vanilla").bool; } catch (Throwable e) { return false; } }
    private static float t() { if (hovered != last) { last = hovered; since = System.currentTimeMillis(); } return Math.min(1f, (System.currentTimeMillis() - since) / 140f); }
    /** Увеличение предмета под курсором (плавно). */
    public static float scale(Object slot) {
        if (!hoverOn() || slot == null || slot != hovered) return 1f;
        float k = (float) (Modules.get("slot_hover").s("scale").num / 100.0), e = t(); e = 1 - (1 - e) * (1 - e);
        return 1f + (k - 1f) * e;
    }
    /** Свечение под предметом под курсором (координаты слота). */
    public static void back(Gx g, int sx, int sy) {
        if (!hoverOn() || hovered == null) return;
        float e = t(); int acc = Plates.ACC & 0xFFFFFF;
        switch (Modules.get("slot_hover").s("style").mode) {
            case 1 -> { // рамка
                int a = (int) (0xE0 * e) << 24;
                g.fill(sx - 1, sy - 1, sx + 17, sy, a | acc); g.fill(sx - 1, sy + 16, sx + 17, sy + 17, a | acc);
                g.fill(sx - 1, sy, sx, sy + 16, a | acc); g.fill(sx + 16, sy, sx + 17, sy + 16, a | acc);
                g.fill(sx, sy, sx + 16, sy + 16, ((int) (0x30 * e) << 24) | acc);
            }
            case 2 -> { // неон: пульсирует
                double p = 0.6 + 0.4 * Math.sin(System.currentTimeMillis() / 160.0);
                for (int i = 4; i >= 1; i--) g.round(sx - i, sy - i, 16 + i * 2, 16 + i * 2, ((int) (0x26 * e * p) << 24) | acc);
                g.round(sx, sy, 16, 16, ((int) (0x70 * e) << 24) | acc);
            }
            default -> { // свечение
                for (int i = 3; i >= 1; i--) g.round(sx - i, sy - i, 16 + i * 2, 16 + i * 2, ((int) (0x22 * e) << 24) | acc);
                g.round(sx, sy, 16, 16, ((int) (0x55 * e) << 24) | acc);
            }
        }
    }

    // ---------- выбор картинки ----------
    /** Папка, куда кладут картинки: самая новая становится фоном инвентаря. */
    public static Path folder() { Path d = FabricLoader.getInstance().getConfigDir().resolve("Hit-картинки-инвентаря"); try { Files.createDirectories(d); } catch (Exception ignored) {} return d; }
    /** Открыть папку в проводнике — без системных окон выбора (они могли ронять игру). */
    public static void pick() {
        Path d = folder();
        try {
            String os = System.getProperty("os.name", "").toLowerCase();
            if (os.contains("win")) new ProcessBuilder("explorer.exe", d.toAbsolutePath().toString()).start();
            else if (os.contains("mac")) new ProcessBuilder("open", d.toAbsolutePath().toString()).start();
            else new ProcessBuilder("xdg-open", d.toAbsolutePath().toString()).start();
        } catch (Throwable ignored) {}
        Mc.notify("Положи картинку (PNG/JPG) в открывшуюся папку — она сразу станет фоном инвентаря");
        try { Modules.get("inventory_skin").set(true); Modules.save(); } catch (Throwable ignored) {}
    }
    private static long lastScan, lastImported;
    /** Раз в 2 секунды: появилась новая картинка в папке — делаем её фоном. */
    public static void tick() {
        long now = System.currentTimeMillis(); if (now - lastScan < 2000) return; lastScan = now;
        try (var st = Files.list(folder())) {
            Path best = null; long bt = 0;
            for (Path p : (Iterable<Path>) st::iterator) {
                String n = p.getFileName().toString().toLowerCase();
                if (!(n.endsWith(".png") || n.endsWith(".jpg") || n.endsWith(".jpeg") || n.endsWith(".bmp") || n.endsWith(".gif"))) continue;
                long t = Files.getLastModifiedTime(p).toMillis(); if (t > bt) { bt = t; best = p; }
            }
            if (best != null && bt > lastImported && (!hasImage() || bt > Files.getLastModifiedTime(file()).toMillis())) { lastImported = bt; save(best); }
            else if (best != null) lastImported = Math.max(lastImported, bt);
        } catch (Throwable ignored) {}
    }
    /** Перевести любую картинку в PNG (до 1024 px по большей стороне) и положить на место фона. */
    public static void save(Path src) {
        try {
            java.awt.image.BufferedImage img = javax.imageio.ImageIO.read(src.toFile());
            if (img == null) { Mc.notify("Не получилось прочитать картинку (нужен PNG или JPG)"); return; }
            int w = img.getWidth(), h = img.getHeight(); double k = Math.min(1.0, 1024.0 / Math.max(w, h));
            int nw = Math.max(1, (int) (w * k)), nh = Math.max(1, (int) (h * k));
            java.awt.image.BufferedImage out = new java.awt.image.BufferedImage(nw, nh, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            var g2 = out.createGraphics();
            g2.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, java.awt.RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g2.drawImage(img, 0, 0, nw, nh, null); g2.dispose();
            Path tmp = file().resolveSibling("moglauncher-inventory.tmp.png");
            javax.imageio.ImageIO.write(out, "png", tmp.toFile());
            Files.move(tmp, file(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            try { Modules.get("inventory_skin").set(true); Modules.save(); } catch (Throwable ignored) {}
            Mc.notify("Фон инвентаря обновлён — открой инвентарь (E)");
        } catch (Throwable e) { Mc.notify("Не получилось сохранить картинку: " + e.getMessage()); }
    }
    public static void clear() { try { Files.deleteIfExists(file()); Mc.notify("Фон инвентаря убран — снова обычный"); } catch (Throwable ignored) {} }
}
