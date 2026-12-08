package dev.mog.client.core;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/**
 * Плашки HUD, нарисованные в Figma. Figma — главный источник дизайна: из макета выгружается файл
 * figma/hud.json (положение, размеры, цвета, скругления, тени, шрифты и иконки каждого слоя),
 * а здесь он рисуется в игре один в один. Данные подставляются в слои по именам:
 * text:… с {ключами}, cover — обложка, progress/timer — полоса, btn:… — кнопки, icon:… — значки.
 * Свой макет можно положить в config/moglauncher-figma.json — он заменит встроенный без обновления мода.
 */
public final class FigmaUi {
    private FigmaUi() {}
    private static Map<String, JsonObject> plates;
    private static long userMt = -1;
    private static final Map<String, Object> ICONS = new HashMap<>();
    private static final Map<String, int[]> ICON_PX = new HashMap<>();
    public static final Map<String, float[]> HITS = new HashMap<>(); // «plate/btn:…» → {x, y, w, h} в пикселях интерфейса

    private static Path userFile() { return net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("moglauncher-figma.json"); }

    private static void load() {
        try {
            Path u = userFile();
            long mt = Files.exists(u) ? Files.getLastModifiedTime(u).toMillis() : 0;
            if (plates != null && mt == userMt) return;
            userMt = mt;
            String json;
            if (mt > 0) json = Files.readString(u);
            else try (var in = FigmaUi.class.getResourceAsStream("/assets/moglauncher/figma/hud.json")) { json = in == null ? "{}" : new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8); }
            Map<String, JsonObject> m = new HashMap<>();
            JsonObject root = JsonParser.parseString(json).getAsJsonObject();
            if (root.has("plates")) for (JsonElement e : root.getAsJsonArray("plates")) { JsonObject p = e.getAsJsonObject(); m.put(p.get("n").getAsString(), p); }
            plates = m; ICONS.clear();
        } catch (Throwable e) { if (plates == null) plates = new HashMap<>(); System.out.println("[MOG] figma hud: " + e); }
    }
    private static long checkAt;
    public static JsonObject plate(String name) {
        if (!Modules.on("figma_hud")) return null;
        // стеклянные плашки — только при «Вид плашек: Стекло»; при «Обычные» остаются классические
        if ((name.equals("hud/debuff") || name.equals("hud/music_mini")) && Modules.get("hud_style").s("look").mode == 0) return null;
        long now = System.currentTimeMillis();
        if (plates == null || now - checkAt > 2000) { checkAt = now; load(); }
        return plates.get(name);
    }
    public static int[] size(String name) { JsonObject p = plate(name); return p == null ? null : new int[] { (int) Math.ceil(f(p, "w")), (int) Math.ceil(f(p, "h")) }; }

    /** Нарисовать плашку name в x,y (единицы интерфейса). alpha — общая прозрачность, vals — данные. */
    public static boolean draw(Gx g, String name, float x, float y, float alpha, Map<String, Object> vals) {
        JsonObject p = plate(name);
        if (p == null) return false;
        try { node(g, name, p, x, y, alpha, vals, true); return true; }
        catch (Throwable e) { System.out.println("[MOG] figma draw " + name + ": " + e); return false; }
    }

    private static float f(JsonObject o, String k) { return o.has(k) ? o.get(k).getAsFloat() : 0f; }
    private static int col(JsonObject paint, float alpha) {
        if (paint == null) return 0;
        String c; float a;
        if (paint.has("c")) { c = paint.get("c").getAsString(); a = paint.get("a").getAsFloat(); }
        else if (paint.has("g")) { JsonObject s0 = paint.getAsJsonArray("g").get(0).getAsJsonObject(); c = s0.get("c").getAsString(); a = s0.get("a").getAsFloat() * (paint.has("a") ? paint.get("a").getAsFloat() : 1f); }
        else return 0;
        int rgb = Integer.parseInt(c.substring(1), 16);
        return (Math.round(Math.max(0, Math.min(1, a * alpha)) * 255) << 24) | rgb;
    }
    private static int withAlpha(int c, float k) { return (Math.round(((c >>> 24) & 255) * k) << 24) | (c & 0xFFFFFF); }

    private static void round(Gx g, float x, float y, float w, float h, float r, int c) {
        if ((c >>> 24) == 0 || w <= 0 || h <= 0) return;
        int old = RoundRect.radius;
        RoundRect.radius = Math.max(0, Math.round(r));
        try {
            if (r <= 0.01f) g.fill(Math.round(x), Math.round(y), Math.round(x + w), Math.round(y + h), c);
            else g.round(Math.round(x), Math.round(y), Math.max(1, Math.round(w)), Math.max(1, Math.round(h)), c);
        } finally { RoundRect.radius = old; }
    }

    private static void node(Gx g, String plate, JsonObject n, float ox, float oy, float alpha, Map<String, Object> vals, boolean root) {
        String name = n.get("n").getAsString(), type = n.get("t").getAsString();
        float x = ox + (root ? 0 : f(n, "x")), y = oy + (root ? 0 : f(n, "y")), w = f(n, "w"), h = f(n, "h"), r = f(n, "r");
        if (n.has("o")) alpha *= n.get("o").getAsFloat();
        // живые слои: anim:glow — дышит, anim:lid — крышка сундука приоткрывается
        double t = System.currentTimeMillis() / 1000.0;
        if (name.equals("anim:glow")) {
            float k = (float) (0.5 + 0.5 * Math.sin(t * 3.2));
            float grow = 2.5f * k; x -= grow; y -= grow; w += grow * 2; h += grow * 2; r += grow; alpha *= 0.55f + 0.45f * k;
        }
        float lidOpen = 0;
        if (name.equals("anim:lid")) {
            double ph = (t % 2.6) / 2.6; // раз в 2.6 с: открылась — подержалась — закрылась
            lidOpen = (float) (ph < 0.25 ? ease(ph / 0.25) : ph < 0.6 ? 1 : ph < 0.8 ? 1 - ease((ph - 0.6) / 0.2) : 0);
            y -= lidOpen * h * 0.28f; x += lidOpen * w * 0.06f;
            if (lidOpen > 0.3f) sparkles(g, x + w / 2, y + h * 0.55f, w, (float) t, alpha * (lidOpen - 0.3f) / 0.7f);
        }
        if (name.startsWith("btn:")) HITS.put(plate + "/" + name, new float[] { x, y, w, h });
        // тень
        if (n.has("sh")) {
            JsonObject sh = n.getAsJsonObject("sh");
            int sc = col(sh, alpha); float sr = f(sh, "r"), sx = f(sh, "x"), sy = f(sh, "y");
            int steps = 4;
            for (int i = steps; i >= 1; i--) {
                float k = i / (float) steps, grow = sr * 0.5f * k;
                round(g, x + sx - grow, y + sy - grow, w + grow * 2, h + grow * 2, r + grow, withAlpha(sc, 0.32f * (1 - k) + 0.06f));
            }
        }
        // заливка
        if (name.equals("cover")) {
            Path cov = vals.get("cover") instanceof Path pp ? pp : null;
            if (cov != null && g.fileImage(cov, Math.round(x), Math.round(y), Math.round(w), Math.round(h), withAlpha(0xFFFFFFFF, alpha))) return;
        }
        if (n.has("png") || n.has("paths")) { icon(g, plate, n, name, x, y, w, h, alpha, vals); return; }
        if (n.has("f") && !type.equals("TEXT")) {
            float fw = w;
            if (name.equals("progress") || name.equals("timer")) { Object v = vals.get(name); if (v instanceof Number num) fw = w * Math.max(0, Math.min(1, num.floatValue())); else if (name.equals("progress")) fw = 0; }
            round(g, x, y, fw, h, Math.min(r, Math.min(fw, h) / 2), col(n.getAsJsonObject("f"), alpha));
        }
        // обводка (тонкие края без углов — у полупрозрачной плашки так чище)
        if (n.has("s") && f(n, "sw") > 0) {
            int sc = col(n.getAsJsonObject("s"), alpha); float sw = Math.min(1f, f(n, "sw")); float rr = Math.max(r, 0);
            g.fill(Math.round(x + rr), Math.round(y), Math.round(x + w - rr), Math.round(y + sw), sc);
            g.fill(Math.round(x + rr), Math.round(y + h - sw), Math.round(x + w - rr), Math.round(y + h), sc);
            g.fill(Math.round(x), Math.round(y + rr), Math.round(x + sw), Math.round(y + h - rr), sc);
            g.fill(Math.round(x + w - sw), Math.round(y + rr), Math.round(x + w), Math.round(y + h - rr), sc);
        }
        if (type.equals("TEXT")) { text(g, n, x, y, w, alpha, vals); return; }
        if (n.has("ch")) {
            boolean clip = root;
            if (clip) g.scissor(Math.round(x), Math.round(y), Math.round(x + w), Math.round(y + h));
            for (JsonElement e : n.getAsJsonArray("ch")) node(g, plate, e.getAsJsonObject(), x, y, alpha, vals, false);
            if (clip) g.unscissor();
        }
    }

    private static void text(Gx g, JsonObject n, float x, float y, float w, float alpha, Map<String, Object> vals) {
        String s = n.get("txt").getAsString();
        for (var e : vals.entrySet()) if (e.getValue() instanceof String v) s = s.replace("{" + e.getKey() + "}", v);
        if (s.isEmpty()) return;
        boolean bold = n.has("fw") && n.get("fw").getAsString().toLowerCase().contains("bold");
        float k = f(n, "fs") / SmoothText.em();
        int c = col(n.getAsJsonObject("f"), alpha);
        if ((c >>> 24) < 4) return;
        int max = Math.round(w / k) + 1;
        s = bold ? Plates.fitB(g, s, max) : Plates.fit(g, s, max);
        float tw = (bold ? g.widthB(s) : g.width(s)) * k;
        String al = n.has("al") ? n.get("al").getAsString() : "LEFT";
        float tx = al.equals("CENTER") ? x + (w - tw) / 2 : al.equals("RIGHT") ? x + w - tw : x;
        g.pushAt(tx, y, k);
        if (bold) g.textB(s, Math.round(tx), Math.round(y), c); else g.text(s, Math.round(tx), Math.round(y), c);
        g.pop();
    }

    private static void icon(Gx g, String plate, JsonObject n, String name, float x, float y, float w, float h, float alpha, Map<String, Object> vals) {
        String key = plate + "/" + name;
        if (name.equals("icon:play") && Boolean.TRUE.equals(vals.get("playing"))) { // во время игры — пауза
            float cx = x + w / 2, cy = y + h / 2, bw = w * 0.22f, bh = h * 0.78f; int c = withAlpha(0xFFFFFFFF, alpha);
            round(g, cx - bw * 1.6f, cy - bh / 2, bw, bh, bw / 2, c); round(g, cx + bw * 0.6f, cy - bh / 2, bw, bh, bw / 2, c);
            return;
        }
        float pxs = g.pxScale(); int p100 = Math.round(pxs * 4) * 25; pxs = Math.max(1f, p100 / 100f);
        String ck = key + "@" + p100;
        Object id = ICONS.get(ck);
        if (id == null && !ICONS.containsKey(ck)) {
            try {
                java.awt.image.BufferedImage img;
                if (n.has("paths")) img = vector(n.getAsJsonArray("paths"), w, h, pxs);
                else img = javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(java.util.Base64.getDecoder().decode(n.get("png").getAsString())));
                var bo = new java.io.ByteArrayOutputStream(); javax.imageio.ImageIO.write(img, "png", bo);
                id = g.texPng("fig" + Integer.toHexString(ck.hashCode()) + Integer.toHexString((int) userMt), bo.toByteArray());
                ICON_PX.put(ck, new int[] { img.getWidth(), img.getHeight() });
            } catch (Throwable e) { id = null; System.out.println("[MOG] figma icon " + key + ": " + e); }
            ICONS.put(ck, id);
        }
        if (id == null) return;
        int[] px = ICON_PX.get(ck);
        g.texBlit(id, x, y, px[0], px[1], px[0] / w, withAlpha(0xFFFFFFFF, alpha));
    }

    private static double ease(double v) { v = Math.max(0, Math.min(1, v)); return 1 - Math.pow(1 - v, 3); }
    /** Искорки из открытого сундука. */
    private static void sparkles(Gx g, float cx, float cy, float w, float t, float a) {
        for (int i = 0; i < 6; i++) {
            float ph = (float) ((t * 0.9 + i / 6.0) % 1.0);
            float sx = cx + (float) Math.sin(i * 2.4 + t) * w * 0.35f, sy = cy - ph * w * 0.9f;
            int al = Math.round(255 * a * (1 - ph));
            if (al <= 4) continue;
            float s = 1.6f * (1 - ph * 0.5f);
            round(g, sx - s / 2, sy - s / 2, s, s, s / 2, (al << 24) | (i % 2 == 0 ? 0xFDE68A : 0xFFFFFF));
        }
    }
    /** Векторный значок из Figma (пути SVG) — рисуется в точном размере экрана, без пикселей. */
    private static java.awt.image.BufferedImage vector(JsonArray paths, float w, float h, float px) {
        int iw = Math.max(1, Math.round(w * px)), ih = Math.max(1, Math.round(h * px));
        var img = new java.awt.image.BufferedImage(iw, ih, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        var g = img.createGraphics();
        g.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(java.awt.RenderingHints.KEY_RENDERING, java.awt.RenderingHints.VALUE_RENDER_QUALITY);
        g.setRenderingHint(java.awt.RenderingHints.KEY_STROKE_CONTROL, java.awt.RenderingHints.VALUE_STROKE_PURE);
        g.scale(iw / w, ih / h);
        for (JsonElement e : paths) {
            JsonObject p = e.getAsJsonObject();
            g.setColor(new java.awt.Color(Integer.parseInt(p.get("c").getAsString().substring(1), 16)));
            float ox = f(p, "x"), oy = f(p, "y");
            if (p.has("rect")) { JsonArray r = p.getAsJsonArray("rect"); float rr = r.get(4).getAsFloat() * 2;
                g.fill(new java.awt.geom.RoundRectangle2D.Float(r.get(0).getAsFloat(), r.get(1).getAsFloat(), r.get(2).getAsFloat(), r.get(3).getAsFloat(), rr, rr)); continue; }
            java.awt.geom.Path2D.Float path = new java.awt.geom.Path2D.Float(p.has("w") && p.get("w").getAsInt() == 1 ? java.awt.geom.Path2D.WIND_EVEN_ODD : java.awt.geom.Path2D.WIND_NON_ZERO);
            String[] t = p.get("d").getAsString().trim().split("[\\s,]+");
            int i = 0; char cmd = 'M';
            while (i < t.length) {
                String tok = t[i];
                if (tok.length() == 1 && Character.isLetter(tok.charAt(0))) { cmd = tok.charAt(0); i++; if (cmd == 'Z' || cmd == 'z') { path.closePath(); continue; } }
                switch (cmd) {
                    case 'M' -> { path.moveTo(ox + Float.parseFloat(t[i]), oy + Float.parseFloat(t[i + 1])); i += 2; cmd = 'L'; }
                    case 'L' -> { path.lineTo(ox + Float.parseFloat(t[i]), oy + Float.parseFloat(t[i + 1])); i += 2; }
                    case 'Q' -> { path.quadTo(ox + Float.parseFloat(t[i]), oy + Float.parseFloat(t[i + 1]), ox + Float.parseFloat(t[i + 2]), oy + Float.parseFloat(t[i + 3])); i += 4; }
                    case 'C' -> { path.curveTo(ox + Float.parseFloat(t[i]), oy + Float.parseFloat(t[i + 1]), ox + Float.parseFloat(t[i + 2]), oy + Float.parseFloat(t[i + 3]), ox + Float.parseFloat(t[i + 4]), oy + Float.parseFloat(t[i + 5])); i += 6; }
                    default -> i++;
                }
            }
            g.fill(path);
        }
        g.dispose();
        return img;
    }

    /** Нажатие по кнопке плашки (координаты мыши в пикселях интерфейса, k — масштаб плашки). */
    public static String hit(String plate, double mx, double my, float k) {
        for (var e : HITS.entrySet()) {
            if (!e.getKey().startsWith(plate + "/")) continue;
            float[] r = e.getValue();
            if (mx >= r[0] * k && mx < (r[0] + r[2]) * k && my >= r[1] * k && my < (r[1] + r[3]) * k) return e.getKey().substring(plate.length() + 5);
        }
        return null;
    }
}
