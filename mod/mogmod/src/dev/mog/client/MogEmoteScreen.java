package dev.mog.client;

import dev.mog.client.core.Emotes;
import dev.mog.client.core.Gx;
import net.minecraft.class_11909;
import net.minecraft.class_2561;
import net.minecraft.class_332;
import net.minecraft.class_437;

/** Меню анимаций (клавиша M), 1.21.11. */
public class MogEmoteScreen extends class_437 {
    public MogEmoteScreen() { super(class_2561.method_43470("Анимации")); }
    @Override public void method_25394(class_332 g, int mx, int my, float d) { Emotes.renderWheel(new Gx(g), mx, my); }
    @Override public void method_25420(class_332 g, int mx, int my, float d) {}
    @Override public boolean method_25402(class_11909 e, boolean dbl) { if (Emotes.clickWheel()) method_25419(); return true; }
    @Override public boolean method_25421() { return false; }
}
