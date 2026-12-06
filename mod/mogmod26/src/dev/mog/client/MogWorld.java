package dev.mog.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.BlockOutlineRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;

public final class MogWorld {
    public static Entity target;
    private MogWorld() {}

    private static int pulse(int alpha) {
        double t = (System.currentTimeMillis() % 2000L) / 2000.0 * Math.PI * 2;
        float k = (float) (0.5 + 0.5 * Math.sin(t));
        int r = (int) (139 + 97 * k), g = (int) (63 + 9 * k), b = (int) (240 - 87 * k);
        return (alpha << 24) | (r << 16) | (g << 8) | b;
    }

    private static Vec3 cam(LevelRenderContext ctx) { return ctx.levelState().cameraRenderState.pos; }
    private static float lw() { return Minecraft.getInstance().getWindow().getAppropriateLineWidth(); }

    /** Заливка коробки (координаты относительно текущей позы). */
    static void fill(LevelRenderContext ctx, AABB b, int c) {
        ctx.submitNodeCollector().submitCustomGeometry(ctx.poseStack(), RenderTypes.debugQuads(), (pose, v) -> {
            float x1 = (float) b.minX, y1 = (float) b.minY, z1 = (float) b.minZ, x2 = (float) b.maxX, y2 = (float) b.maxY, z2 = (float) b.maxZ;
            float[][] q = {
                {x1,y1,z1, x2,y1,z1, x2,y1,z2, x1,y1,z2}, {x1,y2,z1, x1,y2,z2, x2,y2,z2, x2,y2,z1},
                {x1,y1,z1, x1,y2,z1, x2,y2,z1, x2,y1,z1}, {x1,y1,z2, x2,y1,z2, x2,y2,z2, x1,y2,z2},
                {x1,y1,z1, x1,y1,z2, x1,y2,z2, x1,y2,z1}, {x2,y1,z1, x2,y2,z1, x2,y2,z2, x2,y1,z2}
            };
            for (float[] f : q) for (int i = 0; i < 12; i += 3) v.addVertex(pose, f[i], f[i + 1], f[i + 2]).setColor(c);
        });
    }

    private static void outline(LevelRenderContext ctx, AABB b, int color, float w) {
        ctx.submitNodeCollector().submitShapeOutline(ctx.poseStack(), Shapes.create(b), RenderTypes.lines(), color, w, false);
    }

    public static boolean blockOutline(LevelRenderContext ctx, BlockOutlineRenderState state) {
        if (!MogSettings.blockOutline || state.shape().isEmpty()) return true;
        Vec3 c = cam(ctx);
        BlockPos p = state.pos();
        PoseStack ps = ctx.poseStack();
        ps.pushPose();
        ps.translate(p.getX() - c.x, p.getY() - c.y, p.getZ() - c.z);
        AABB box = state.shape().bounds().inflate(0.002);
        fill(ctx, box, dev.mog.client.core.WorldFx.outlineColor(dev.mog.client.core.WorldFx.outlineFill()));
        float w = lw() * 2.5f;
        for (int i = 0; i < 4; i++) outline(ctx, box.inflate(0.004 * i), dev.mog.client.core.WorldFx.outlineColor(0xFF), w);
        for (int i = 1; i <= 3; i++) outline(ctx, box.inflate(0.016 + 0.012 * i), dev.mog.client.core.WorldFx.outlineColor(0x90 - i * 0x25), w);
        ps.popPose();
        return false;
    }

    public static void targetBox(LevelRenderContext ctx) {
        Minecraft mc = Minecraft.getInstance();
        if (!MogSettings.targetBox || target == null || mc.player == null) return;
        if (!target.isAlive() || target.distanceTo(mc.player) > 3.0f) { target = null; return; }
        Vec3 c = cam(ctx);
        AABB hb = target.getBoundingBox();
        double cx = (hb.minX + hb.maxX) / 2, cy = (hb.minY + hb.maxY) / 2, cz = (hb.minZ + hb.maxZ) / 2, s = 0.32;
        PoseStack ps = ctx.poseStack();
        ps.pushPose();
        ps.translate(-c.x, -c.y, -c.z);
        AABB sq = new AABB(cx - s, cy - s, cz - s, cx + s, cy + s, cz + s);
        float w = lw() * 3.0f;
        fill(ctx, sq, dev.mog.client.core.WorldFx.outlineColor(0x90));
        for (int i = 0; i < 7; i++) outline(ctx, sq.inflate(0.006 * i), dev.mog.client.core.WorldFx.outlineColor(0xFF), w);
        for (int i = 1; i <= 3; i++) outline(ctx, sq.inflate(0.04 + 0.02 * i), dev.mog.client.core.WorldFx.outlineColor(0xA0 - i * 0x28), w);
        outline(ctx, hb, dev.mog.client.core.WorldFx.outlineColor(0x90), w * 0.6f);
        ps.popPose();
    }

    /** 0 — после твёрдых, 1 — после полупрозрачного ландшафта (вода, лёд), 2 — после полупрозрачных фич. */
    private static net.minecraft.client.renderer.rendertype.RenderType solid;
    /** Как debugQuads, но пишет глубину: вода и лёд, которые рисуются позже, не закрашивают машину. */
    static net.minecraft.client.renderer.rendertype.RenderType solidQuads() {
        if (solid != null) return solid;
        try {
            var f = net.minecraft.client.renderer.RenderPipelines.class.getDeclaredField("DEBUG_FILLED_SNIPPET"); f.setAccessible(true);
            var pipe = com.mojang.blaze3d.pipeline.RenderPipeline.builder((com.mojang.blaze3d.pipeline.RenderPipeline.Snippet) f.get(null))
                .withLocation("moglauncher:pipeline/solid_quads").withDepthStencilState(com.mojang.blaze3d.pipeline.DepthStencilState.DEFAULT).withCull(false).build();
            var m = net.minecraft.client.renderer.rendertype.RenderType.class.getDeclaredMethod("create", String.class, net.minecraft.client.renderer.rendertype.RenderSetup.class); m.setAccessible(true);
            solid = (net.minecraft.client.renderer.rendertype.RenderType) m.invoke(null, "mog_solid_quads", net.minecraft.client.renderer.rendertype.RenderSetup.builder(pipe).createRenderSetup());
            System.out.println("[MOG] solid quads ok");
        } catch (Throwable t) { System.out.println("[MOG] solid quads: " + t); solid = RenderTypes.debugQuads(); }
        return solid;
    }
    public static void fxLate(LevelRenderContext ctx) {
        Vec3 c = cam(ctx);
        var qs = dev.mog.client.core.WorldFx.buildLate(c.x, c.y, c.z);
        if (qs.isEmpty()) return;
        ctx.submitNodeCollector().submitCustomGeometry(ctx.poseStack(), solidQuads(), (pose, v) -> {
            for (var q : qs) for (int i = 0; i < 4; i++) v.addVertex(pose, q.p[i * 3], q.p[i * 3 + 1], q.p[i * 3 + 2]).setColor(q.c[i]);
        });
    }
    /** Круг на цели, метка и круги прыжка (геометрия из WorldFx). */
    public static void fx(LevelRenderContext ctx) {
        Vec3 c = cam(ctx);
        var qs = dev.mog.client.core.WorldFx.build(c.x, c.y, c.z);
        if (qs.isEmpty()) return;
        ctx.submitNodeCollector().submitCustomGeometry(ctx.poseStack(), RenderTypes.debugQuads(), (pose, v) -> {
            for (var q : qs) for (int i = 0; i < 4; i++) v.addVertex(pose, q.p[i * 3], q.p[i * 3 + 1], q.p[i * 3 + 2]).setColor(q.c[i]);
        });
    }
}
