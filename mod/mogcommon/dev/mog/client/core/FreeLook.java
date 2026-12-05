package dev.mog.client.core;

/** «Free Look»: держишь клавишу — крутишь камерой вокруг себя, тело не поворачивается. */
public final class FreeLook {
    private FreeLook() {}
    public static volatile boolean active; public static float yaw, pitch; private static int prevCam;
    private static final int[] KEYS = { 342, 90, 88, 86, 1003, 1004 };
    public static void tick() {
        try {
            boolean want = Modules.on("free_look") && Mc.inGame() && Mc.screenFree() && Mc.keyDown(KEYS[Modules.get("free_look").s("key").mode]);
            if (want && !active) { double[] e = Mc.eye(); yaw = (float) e[3]; pitch = (float) e[4]; prevCam = Mc.camMode(); if (prevCam == 0) Mc.setCamMode(1); active = true; }
            else if (!want && active) { active = false; if (prevCam == 0) Mc.setCamMode(0); }
        } catch (Throwable ignored) {}
    }
    /** Повернуть мышью: true — поворот съели (тело не крутится). */
    public static boolean turn(Object entity, double dy, double dx) {
        if (!active || !Mc.isMe(entity)) return false;
        yaw += (float) (dy * 0.15); pitch = Math.max(-90, Math.min(90, pitch + (float) (dx * 0.15)));
        return true;
    }
}
