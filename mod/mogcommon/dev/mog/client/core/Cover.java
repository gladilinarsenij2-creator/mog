package dev.mog.client.core;

import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;

/** Обложка трека: лаунчер кладёт картинку во временный файл, мы делаем из неё гладкий квадрат PNG со скруглёнными углами. */
public final class Cover {
    private Cover() {}
    private static volatile String src = "";
    private static volatile Path ready;
    private static volatile boolean busy;

    public static Path get() { return Bridge.musicHas ? ready : null; }

    public static void setTest(String path) { set(path); }
    static void set(String path) {
        if (path == null) path = "";
        if (path.equals(src)) return;
        src = path;
        if (path.isEmpty()) { ready = null; return; }
        if (busy) return;
        busy = true;
        final String want = path;
        Thread t = new Thread(() -> {
            try {
                BufferedImage in = javax.imageio.ImageIO.read(new java.io.File(want));
                if (in == null) { ready = null; return; }
                int s = Math.min(in.getWidth(), in.getHeight()), N = 160;
                BufferedImage out = new BufferedImage(N, N, BufferedImage.TYPE_INT_ARGB);
                var g = out.createGraphics();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
                g.setClip(new RoundRectangle2D.Float(0, 0, N, N, 34, 34));
                g.drawImage(in, 0, 0, N, N, (in.getWidth() - s) / 2, (in.getHeight() - s) / 2, (in.getWidth() + s) / 2, (in.getHeight() + s) / 2, null);
                g.dispose();
                Path d = net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("moglauncher-cache");
                Files.createDirectories(d);
                Path f = d.resolve("cover-" + Integer.toHexString(want.hashCode()) + ".png");
                javax.imageio.ImageIO.write(out, "png", f.toFile());
                Path old = ready; ready = f;
                if (old != null && !old.equals(f)) try { Files.deleteIfExists(old); } catch (Exception ignored) {}
            } catch (Throwable e) { ready = null; }
            finally { busy = false; if (!want.equals(src)) { String again = src; src = ""; set(again); } }
        }, "hit-cover");
        t.setDaemon(true); t.start();
    }
}
