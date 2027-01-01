package dev.mog.client.core;

/** В 26.3 игра перешла на SDL3: коды клавиш другие. Настройки MogLauncher хранят коды GLFW — переводим туда-обратно. */
public final class SdlKeys {
    private SdlKeys() {}
    // пары: код GLFW, код в 26.3 (SDL scancode)
    private static final int[] P = { 32,44,39,52,44,54,45,45,46,55,47,56,48,39,49,30,50,31,51,32,52,33,53,34,54,35,55,36,56,37,57,38,59,51,61,46,65,4,66,5,67,6,68,7,69,8,70,9,71,10,72,11,73,12,74,13,75,14,76,15,77,16,78,17,79,18,80,19,81,20,82,21,83,22,84,23,85,24,86,25,87,26,88,27,89,28,90,29,91,47,92,49,93,48,96,53,256,41,257,40,258,43,259,42,260,73,261,76,262,79,263,80,264,81,265,82,266,75,267,78,268,74,269,77,280,57,281,71,282,83,283,70,284,72,290,58,291,59,292,60,293,61,294,62,295,63,296,64,297,65,298,66,299,67,300,68,301,69,302,104,303,105,304,106,305,107,306,108,307,109,308,110,309,111,310,112,311,113,312,114,313,115,320,98,321,89,322,90,323,91,324,92,325,93,326,94,327,95,328,96,329,97,330,220,332,85,334,87,335,88,336,103,340,225,341,224,342,226,344,229,345,228,346,230, 343, 227, 347, 231 };
    private static final java.util.Map<Integer, Integer> TO = new java.util.HashMap<>(), FROM = new java.util.HashMap<>();
    static { for (int i = 0; i < P.length; i += 2) { TO.put(P[i], P[i + 1]); FROM.putIfAbsent(P[i + 1], P[i]); } }
    /** GLFW → код игры 26.3. */
    public static int toNative(int glfw) { Integer v = TO.get(glfw); return v == null ? -1 : v; }
    /** код игры 26.3 → GLFW (для настроек). */
    public static int toGlfw(int nat) { Integer v = FROM.get(nat); return v == null ? -1 : v; }
    /** Кнопка мыши 26.3 (1 лев, 2 сред, 3 прав, 4/5 боковые) → GLFW (0 лев, 1 прав, 2 сред, 3/4). */
    public static int mouseToGlfw(int b) { return switch (b) { case 1 -> 0; case 3 -> 1; case 2 -> 2; default -> b - 1; }; }
    public static int mouseToNative(int g) { return switch (g) { case 0 -> 1; case 1 -> 3; case 2 -> 2; default -> g + 1; }; }
}
