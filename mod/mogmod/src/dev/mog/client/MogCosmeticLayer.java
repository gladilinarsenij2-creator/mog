package dev.mog.client;

import dev.mog.client.core.Models;
import net.minecraft.class_10055;
import net.minecraft.class_11659;
import net.minecraft.class_12249;
import net.minecraft.class_1297;
import net.minecraft.class_1657;
import net.minecraft.class_2960;
import net.minecraft.class_310;
import net.minecraft.class_3883;
import net.minecraft.class_3887;
import net.minecraft.class_4587;
import net.minecraft.class_4608;
import net.minecraft.class_591;

/** 3D-косметика из Blender как слой модели игрока (1.21.11). */
public class MogCosmeticLayer extends class_3887<class_10055, class_591> {
    private static final class_2960 WHITE = class_2960.method_60655("moglauncher", "textures/misc/white.png");
    public MogCosmeticLayer(class_3883<class_10055, class_591> parent) { super(parent); }

    @Override
    public void method_4199(class_4587 ps, class_11659 out, int light, class_10055 st, float a, float b) {
        class_310 mc = class_310.method_1551();
        if (mc.field_1687 == null) return;
        class_1297 e = mc.field_1687.method_8469(st.field_53528);
        if (!(e instanceof class_1657 p) || p.method_5767()) return;
        String[] cs = MogCosmetics.of(p.method_5820());
        if (cs == null) return;
        double t = (System.currentTimeMillis() % 600000L) / 1000.0;
        boolean moving = st.field_53451 > 0.1f;
        String hat = cs.length > 1 ? cs[1] : "none", back = cs.length > 2 ? cs[2] : "none";
        if (!hat.equals("none")) draw(ps, out, light, hat, t, moving, true);
        if (!back.equals("none")) {
            boolean glide = p.method_6128();
            if (back.contains("wings")) {
                double open = dev.mog.client.core.WingState.open(st.field_53528, glide || moving || !p.method_24828());
                drawWings(ps, out, light, back, t, moving, open, glide);
            } else if (!glide) draw(ps, out, light, back, t, moving, false);
        }
        String neck = cs.length > 3 ? cs[3] : "none", pet = cs.length > 4 ? cs[4] : "none";
        if (!neck.equals("none")) draw(ps, out, light, neck, t, moving, false);
        if (!pet.equals("none")) draw(ps, out, light, pet, t, false, false);
    }

    private void drawWings(class_4587 ps, class_11659 out, int light, String id, double t, boolean moving, double open, boolean glide) {
        ps.method_22903();
        method_17165().field_3391.method_22703(ps);
        out.method_73483(ps, class_12249.method_75969(WHITE, true), (pose, v) ->
            Models.local(id, t, moving, open, glide, (q, col) -> {
                for (int k = 0; k < 4; k++)
                    v.method_56824(pose, q[k * 3], q[k * 3 + 1], q[k * 3 + 2]).method_39415(col[k]).method_22913(0.5f, 0.5f).method_22922(class_4608.field_21444).method_60803(light).method_60831(pose, 0, -1, 0);
            }));
        ps.method_22909();
    }

    private void draw(class_4587 ps, class_11659 out, int light, String id, double t, boolean moving, boolean head) {
        ps.method_22903();
        (head ? method_17165().field_3398 : method_17165().field_3391).method_22703(ps);
        out.method_73483(ps, class_12249.method_75969(WHITE, true), (pose, v) ->
            Models.local(id, t, moving, (q, col) -> {
                for (int k = 0; k < 4; k++)
                    v.method_56824(pose, q[k * 3], q[k * 3 + 1], q[k * 3 + 2]).method_39415(col[k]).method_22913(0.5f, 0.5f).method_22922(class_4608.field_21444).method_60803(light).method_60831(pose, 0, -1, 0);
            }));
        ps.method_22909();
    }
}
