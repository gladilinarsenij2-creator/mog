package dev.mog.client.core;

/** Совместимость с классами Aura, собранными до отключения дополнительных карточек игроков. */
final class TargetCard {
    private TargetCard() {}

    static void render(Gx graphics, Module module, Object entity) {}

    static void heart(Gx g, int x, int y, int color) {
        g.text("♥", x, y, color);
    }
}
