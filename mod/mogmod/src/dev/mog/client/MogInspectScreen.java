package dev.mog.client;

import net.minecraft.class_1304;
import net.minecraft.class_1799;
import net.minecraft.class_2561;
import net.minecraft.class_332;
import net.minecraft.class_437;
import net.minecraft.class_7532;
import net.minecraft.class_742;

/** Снаряжение игрока, на которого смотришь (или ближайшего тиммейта): броня и предметы в руках. */
public class MogInspectScreen extends class_437 {
    private final class_742 target;
    public MogInspectScreen(class_742 target) { super(class_2561.method_43470("Снаряжение")); this.target = target; }

    private static final class_1304[] SLOTS = { class_1304.field_6169, class_1304.field_6174, class_1304.field_6172, class_1304.field_6166, class_1304.field_6173, class_1304.field_6171 };
    private static final String[] NAMES = { "Шлем", "Нагрудник", "Поножи", "Ботинки", "Правая рука", "Левая рука" };

    @Override
    protected void method_25426() {
        method_37063(new MogButton(this.field_22789 / 2 - 50, this.field_22790 / 2 + 92, 100, 20, "Закрыть", "✕", false, b -> method_25419()));
    }

    @Override
    public void method_25394(class_332 g, int mouseX, int mouseY, float delta) {
        super.method_25394(g, mouseX, mouseY, delta);
        var font = this.field_22793;
        int w = 260, h = 210, x = this.field_22789 / 2 - w / 2, y = this.field_22790 / 2 - 110;
        Ui.round(g, x, y, w, h, 0xE0100A1E);
        g.method_25294(x + 2, y, x + w - 2, y + 2, 0xFFA855F7);
        class_7532.method_52722(g, target.method_52814(), x + 10, y + 10, 24);
        g.method_51439(font, dev.mog.client.core.Gx.c(target.method_5820()), x + 42, y + 12, 0xFFFFFFFF, true);
        float hp = target.method_6032(), max = Math.max(1f, target.method_6063());
        g.method_51439(font, dev.mog.client.core.Gx.c(String.format("❤ %.1f / %.0f", hp + target.method_6067(), max)), x + 42, y + 24, 0xFFF87171, false);
        g.method_51439(font, dev.mog.client.core.Gx.c(String.format("%.1f бл.", target.method_5739(this.field_22787.field_1724))), x + w - 50, y + 12, 0xFF9C8FC0, false);
        int ry = y + 44;
        for (int i = 0; i < SLOTS.length; i++) {
            class_1799 st = target.method_6118(SLOTS[i]);
            int rx = x + 10 + (i % 2) * 124, row = ry + (i / 2) * 26;
            g.method_25294(rx, row, rx + 118, row + 22, 0x30FFFFFF);
            g.method_51427(st, rx + 3, row + 3);
            g.method_51431(font, st, rx + 3, row + 3);
            String label = st.method_7960() ? NAMES[i] + ": —" : st.method_7964().getString();
            if (font.method_27525(dev.mog.client.core.Gx.c(label)) > 90) label = font.method_27523(label, 86) + "…";
            g.method_51439(font, dev.mog.client.core.Gx.c(label), rx + 22, row + 4, st.method_7960() ? 0xFF7C6A9E : 0xFFE9DDFF, false);
            if (!st.method_7960() && st.method_7963() && st.method_7936() > 0) {
                int left = st.method_7936() - st.method_7919();
                float k = (float) left / st.method_7936();
                int col = k > 0.6f ? 0xFF4ADE80 : k > 0.3f ? 0xFFFACC15 : 0xFFF43F5E;
                g.method_51439(font, dev.mog.client.core.Gx.c(left + "/" + st.method_7936()), rx + 22, row + 13, col, false);
            }
        }
        g.method_25300(font, "Сервер передаёт только броню и предметы в руках", this.field_22789 / 2, y + h - 16, 0xFF7C6A9E);
    }

    @Override
    public boolean method_25421() { return false; }
}
