package dev.mog.client.core;

import dev.mog.client.Ui;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.item.ItemStack;

/** Рисование для общего кода (версия 26.2). */
public final class Gx {
    public final GuiGraphicsExtractor g; private final Font f;
    public Gx(GuiGraphicsExtractor g) { this.g = g; this.f = Minecraft.getInstance().font; }
    public float k = 1f;
    public int w() { return (int) (g.guiWidth() / k); }
    public int h() { return (int) (g.guiHeight() / k); }
    public void fill(int x1, int y1, int x2, int y2, int c) { g.fill(x1, y1, x2, y2, c); }
    public void grad(int x1, int y1, int x2, int y2, int top, int bottom) { g.fillGradient(x1, y1, x2, y2, top, bottom); }
    public void round(int x, int y, int w, int h, int c) { Ui.round(g, x, y, w, h, c); }
    /** Гладкий шрифт Inter (как в Pulse). */
    public static final net.minecraft.network.chat.Style UI = net.minecraft.network.chat.Style.EMPTY.withFont(new net.minecraft.network.chat.FontDescription.Resource(net.minecraft.resources.Identifier.fromNamespaceAndPath("moglauncher", "ui")));
    /** Огонёк Hit Launcher перед ником (в табе и над головой). */
    public static net.minecraft.network.chat.MutableComponent badge() { return net.minecraft.network.chat.Component.empty().append(net.minecraft.network.chat.Component.literal("\uE001").withStyle(net.minecraft.network.chat.Style.EMPTY.withFont(new net.minecraft.network.chat.FontDescription.Resource(net.minecraft.resources.Identifier.fromNamespaceAndPath("moglauncher", "icons"))).withColor(0x9B6CFF))).append(net.minecraft.network.chat.Component.literal(" ")); }
    public static net.minecraft.network.chat.Component c(String s) { return net.minecraft.network.chat.Component.literal(s).withStyle(UI); }
    /** Пиксельный шрифт Minecraft (без сглаживания). */
    public void textPixel(String s, int x, int y, int c) { g.text(f, c(s), x, y, c, false); }
    public int widthPixel(String s) { return f.width(c(s)); }
    public void text(String s, int x, int y, int c) { if (!SmoothText.draw(this, s, x, y, c, false, false)) g.text(f, c(s), x, y, c, false); }
    public void textS(String s, int x, int y, int c) { if (!SmoothText.draw(this, s, x, y, c, false, true)) g.text(f, c(s), x, y, c, true); }
    public void center(String s, int cx, int y, int c) { text(s, cx - width(s) / 2, y, c); }
    public int width(String s) { Float w = SmoothText.width(s, false); return w != null ? (int) Math.ceil(w) : f.width(c(s)); }
    public void textBig(String s, int x, int y, int c, float k) { var m = g.pose(); m.pushMatrix(); m.translate(x, y); m.scale(k, k); text(s, 0, 0, c); m.popMatrix(); }
    public void push(float k) { var m = g.pose(); m.pushMatrix(); m.scale(k, k); }
    public void pushAt(float x, float y, float k) { var m = g.pose(); m.pushMatrix(); m.translate(x, y); m.scale(k, k); m.translate(-x, -y); }
    public void pop() { g.pose().popMatrix(); }
    public void icon(String id, int x, int y, int c) { g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, net.minecraft.resources.Identifier.fromNamespaceAndPath("moglauncher", "textures/gui/icons/" + id + ".png"), x, y, 0, 0, 9, 9, 64, 64, 64, 64, c); }
    public static final net.minecraft.network.chat.Style UIB = net.minecraft.network.chat.Style.EMPTY.withFont(new net.minecraft.network.chat.FontDescription.Resource(net.minecraft.resources.Identifier.fromNamespaceAndPath("moglauncher", "ui_bold")));
    public void textB(String s, int x, int y, int c) { if (!SmoothText.draw(this, s, x, y, c, true, false)) g.text(f, net.minecraft.network.chat.Component.literal(s).withStyle(UIB), x, y, c, false); }
    public int widthB(String s) { Float w = SmoothText.width(s, true); return w != null ? (int) Math.ceil(w) : f.width(net.minecraft.network.chat.Component.literal(s).withStyle(UIB)); }
    /** Значок из atlas GUI (например, значок эффекта). */
    public void sprite(Object id, int x, int y, int w, int h) { if (id instanceof net.minecraft.resources.Identifier i) g.blitSprite(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, i, x, y, w, h); }
    /** Свой значок нужного размера. */
    public void iconS(String id, int x, int y, int s, int c) { g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, net.minecraft.resources.Identifier.fromNamespaceAndPath("moglauncher", "textures/gui/icons/" + id + ".png"), x, y, 0, 0, s, s, 64, 64, 64, 64, c); }
    private static Object WP; private static boolean wpFail; private static int wpW = 1, wpH = 1;
    /** Картинка-фон Hit (textures/gui/bg.png) на весь прямоугольник «cover», px — сдвиг -1..1. false — не получилось. */
    public boolean wallpaper(int x, int y, int w, int h, float px, int color) {
        if (WP == null && !wpFail) {
            try (var in = Gx.class.getResourceAsStream("/assets/moglauncher/textures/gui/bg.png")) {
                var img = com.mojang.blaze3d.platform.NativeImage.read(in); wpW = img.getWidth(); wpH = img.getHeight();
                var t = new net.minecraft.client.renderer.texture.DynamicTexture(() -> "hit_bg", img) {{ this.sampler = com.mojang.blaze3d.systems.RenderSystem.getSamplerCache().getClampToEdge(com.mojang.blaze3d.textures.FilterMode.LINEAR); }};
                var id = net.minecraft.resources.Identifier.fromNamespaceAndPath("moglauncher", "dyn/hit_bg");
                net.minecraft.client.Minecraft.getInstance().getTextureManager().register(id, t); WP = id;
            } catch (Throwable e) { wpFail = true; }
        }
        if (!(WP instanceof net.minecraft.resources.Identifier id)) return false;
        float sc = Math.max(w / (float) wpW, h / (float) wpH) * 1.05f;
        int uw = Math.round(w / sc), vh = Math.round(h / sc);
        int u = Math.round((wpW - uw) / 2f * (1 + px)), v = (wpH - vh) / 2;
        g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, id, x, y, u, v, w, h, uw, vh, wpW, wpH, color);
        return true;
    }
    // ---------- Motion Blur: прошлый кадр поверх текущего ----------
    private static com.mojang.blaze3d.textures.GpuTexture[] MB = new com.mojang.blaze3d.textures.GpuTexture[2];
    private static Object[] MBID = new Object[2]; private static int mbI; private static boolean mbFail, mbHas;
    public static void motionBlurCapture() {
        if (mbFail || !mbOn) { mbN = 0; return; }
        try {
            var mc = net.minecraft.client.Minecraft.getInstance();
            var src = mc.gameRenderer.mainRenderTarget().getColorTexture(); if (src == null) return;
            int W = src.getWidth(0), H = src.getHeight(0);
            var dev = com.mojang.blaze3d.systems.RenderSystem.getDevice();
            for (int i = 0; i < 2; i++) if (MB[i] == null || MB[i].isClosed() || MB[i].getWidth(0) != W || MB[i].getHeight(0) != H) {
                if (MB[i] != null) try { MB[i].close(); } catch (Throwable ignored) {}
                final var tex = dev.createTexture("hit_mb" + i, com.mojang.blaze3d.textures.GpuTexture.USAGE_COPY_DST | com.mojang.blaze3d.textures.GpuTexture.USAGE_TEXTURE_BINDING, src.getFormat(), W, H, 1, 1);
                final var view = dev.createTextureView(tex);
                var holder = new net.minecraft.client.renderer.texture.AbstractTexture() {{ this.texture = tex; this.textureView = view; this.sampler = com.mojang.blaze3d.systems.RenderSystem.getSamplerCache().getClampToEdge(com.mojang.blaze3d.textures.FilterMode.LINEAR); }};
                var id = net.minecraft.resources.Identifier.fromNamespaceAndPath("moglauncher", "dyn/hit_mb" + i);
                mc.getTextureManager().register(id, holder); MB[i] = tex; MBID[i] = id; mbN = 0;
            }
            int cur = 1 - mbI; mbI = cur;
            dev.createCommandEncoder().copyTextureToTexture(src, MB[cur], 0, 0, 0, 0, 0, W, H);
            mbN++; mbOn = false;
        } catch (Throwable e) { mbFail = true; e.printStackTrace(); }
    }
    private static boolean mbOn; private static int mbN;
    public void motionBlur(float alpha) {
        mbOn = true;
        if (mbFail || mbN < 2 || alpha <= 0.01f || MBID[0] == null) return;
        int idx = mbI, W = MB[idx].getWidth(0), H = MB[idx].getHeight(0);
        int a = Math.max(0, Math.min(255, (int) (alpha * 255)));
        try { g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, (net.minecraft.resources.Identifier) MBID[idx], 0, 0, 0, MBFLIP ? H : 0, w(), h(), W, MBFLIP ? -H : H, W, H, (a << 24) | 0xFFFFFF); } catch (Throwable e) { mbFail = true; }
    }
    public static boolean MBFLIP = true;
    public static void motionBlurReset() { mbOn = false; mbN = 0; }
    public void scissor(int x1, int y1, int x2, int y2) { g.enableScissor(x1, y1, x2, y2); }
    public void unscissor() { g.disableScissor(); }
    public void itemCount(Object st, int x, int y) { g.itemDecorations(f, (ItemStack) st, x, y); }
    public void item(Object st, int x, int y) { g.item((ItemStack) st, x, y); }
    public void face(Object player, int x, int y, int size) { if (player instanceof AbstractClientPlayer p) PlayerFaceExtractor.extractRenderState(g, p.getSkin(), x, y, size); }
    /** Картинка из assets/moglauncher/… (path без префикса), кусок u,v,rw,rh текстуры tw×th растянуть в w×h. */
    public void image(String path, int x, int y, int w, int h, float u, float v, int rw, int rh, int tw, int th) {
        g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, net.minecraft.resources.Identifier.fromNamespaceAndPath("moglauncher", path), x, y, u, v, w, h, rw, rh, tw, th);
    }
    public void crosshairPreview(int cx, int cy) {
        var m = g.pose(); m.pushMatrix(); m.translate(cx, cy); m.scale(0.5f, 0.5f);
        for (int[] r : Cross.rects(0, 0, 1080)) g.fill(r[0], r[1], r[2], r[3], r[4]);
        m.popMatrix();
    }
    // ---------- картинка с диска (фон инвентаря и т.п.) ----------
    private static final java.util.Map<String, Object[]> FILES = new java.util.HashMap<>(); // путь -> {id, w, h, mtime}
    /** Нарисовать картинку из файла PNG «cover» в прямоугольник. Перезагружается, если файл изменился. false — нет файла. */
    public boolean fileImage(java.nio.file.Path p, int x, int y, int w, int h, int color) {
        try {
            if (!java.nio.file.Files.exists(p)) return false;
            long mt = java.nio.file.Files.getLastModifiedTime(p).toMillis();
            Object[] c = FILES.get(p.toString());
            if (c == null || (Long) c[3] != mt) {
                try (var in = java.nio.file.Files.newInputStream(p)) {
                    var img = com.mojang.blaze3d.platform.NativeImage.read(in);
                    var id = net.minecraft.resources.Identifier.fromNamespaceAndPath("moglauncher", "dyn/file_" + Integer.toHexString(p.toString().hashCode()) + "_" + Long.toHexString(mt));
                    var t = new net.minecraft.client.renderer.texture.DynamicTexture(id::toString, img) {{ this.sampler = com.mojang.blaze3d.systems.RenderSystem.getSamplerCache().getClampToEdge(com.mojang.blaze3d.textures.FilterMode.LINEAR); }}; net.minecraft.client.Minecraft.getInstance().getTextureManager().register(id, t);
                    c = new Object[] { id, img.getWidth(), img.getHeight(), mt }; FILES.put(p.toString(), c);
                }
            }
            int iw = (Integer) c[1], ih = (Integer) c[2];
            float sc = Math.max(w / (float) iw, h / (float) ih);
            int uw = Math.max(1, Math.round(w / sc)), vh = Math.max(1, Math.round(h / sc)), u = (iw - uw) / 2, v = (ih - vh) / 2;
            g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, (net.minecraft.resources.Identifier) c[0], x, y, u, v, w, h, uw, vh, iw, ih, color);
            return true;
        } catch (Throwable e) { return false; }
    }
    // ---------- гладкий текст (SmoothText) ----------
    public float pxScale() { var m = g.pose(); float sx = (float) Math.sqrt(m.m00() * m.m00() + m.m01() * m.m01()); return (float) net.minecraft.client.Minecraft.getInstance().getWindow().getGuiScale() * sx; }
    public Object texPng(String key, byte[] png) throws Exception {
        var img = com.mojang.blaze3d.platform.NativeImage.read(new java.io.ByteArrayInputStream(png));
        var id = net.minecraft.resources.Identifier.fromNamespaceAndPath("moglauncher", "dyn/" + key);
        net.minecraft.client.Minecraft.getInstance().getTextureManager().register(id, new net.minecraft.client.renderer.texture.DynamicTexture(id::toString, img) {{ this.sampler = com.mojang.blaze3d.systems.RenderSystem.getSamplerCache().getClampToEdge(com.mojang.blaze3d.textures.FilterMode.LINEAR); }});
        return id;
    }
    public void texRelease(Object id) { net.minecraft.client.Minecraft.getInstance().getTextureManager().release((net.minecraft.resources.Identifier) id); }
    public void texBlit(Object id, float x, float y, int wpx, int hpx, float px, int color) {
        var m = g.pose(); m.pushMatrix(); m.translate(x, y); m.scale(1f / px, 1f / px);
        g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, (net.minecraft.resources.Identifier) id, 0, 0, 0, 0, wpx, hpx, wpx, hpx, wpx, hpx, color);
        m.popMatrix();
    }
}
