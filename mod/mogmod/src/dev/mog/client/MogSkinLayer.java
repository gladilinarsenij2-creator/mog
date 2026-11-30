package dev.mog.client;

import dev.mog.client.core.SkinShare;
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

/** Свой скин из редактора (1.21.11): модель рисуется ещё раз с нашим скином, чуть больше — поверх обычного. */
public class MogSkinLayer extends class_3887<class_10055, class_591> {
    public MogSkinLayer(class_3883<class_10055, class_591> parent) { super(parent); }

    @Override
    public void method_4199(class_4587 ps, class_11659 out, int light, class_10055 st, float a, float b) {
        class_310 mc = class_310.method_1551();
        if (mc.field_1687 == null) return;
        class_1297 e = mc.field_1687.method_8469(st.field_53528);
        if (!(e instanceof class_1657 p) || p.method_5767()) return;
        Object tex = SkinShare.textureFor(p.method_5820());
        if (!(tex instanceof class_2960 id)) return;
        ps.method_22903();
        ps.method_46416(0, 0.75f, 0); ps.method_22905(1.006f, 1.006f, 1.006f); ps.method_46416(0, -0.75f, 0);
        out.method_73489(method_17165(), st, ps, class_12249.method_75969(id, true), light, class_4608.field_21444, -1, null);
        ps.method_22909();
    }
}
