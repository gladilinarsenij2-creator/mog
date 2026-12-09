package dev.mog.client.core;

import dev.mog.client.MogSettings;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.stream.Stream;
import net.fabricmc.loader.api.FabricLoader;

/** Все модули MogLauncher (как в Pulse), их сохранение, конфиги и клавиши-переключатели. */
public final class Modules {
    private Modules() {}

    public static final List<Module> ALL = new ArrayList<>();
    private static Module m(String id, String name, Module.Cat c, boolean def, String desc) { Module x = new Module(id, name, c, def, desc); ALL.add(x); return x; }
    private static final java.util.Map<String, Module> BY_ID = new java.util.concurrent.ConcurrentHashMap<>();
    /** Быстрый поиск модуля (раньше перебирался весь список сотни раз за кадр — это ело FPS). */
    public static Module get(String id) {
        Module m = BY_ID.get(id); if (m != null) return m;
        if (BY_ID.size() != ALL.size()) { for (Module x : ALL) BY_ID.putIfAbsent(x.id, x); m = BY_ID.get(id); }
        return m;
    }
    public static boolean on(String id) { Module x = get(id); return x != null && x.on(); }

    static {
        Module.Cat V = Module.Cat.VISUALS, H = Module.Cat.HUD, U = Module.Cat.UTILITIES;
        // ---------- Visuals ----------
        m("render_tweaks", "Чистый экран", V, true, "Без тряски при уроне и без огня на весь экран")
            .add(Setting.bool("hurtcam", "Убрать тряску при уроне", true))
            .add(Setting.bool("fire", "Убрать огонь с экрана", true))
            .add(Setting.bool("totem", "Убрать анимацию тотема на весь экран", false))
            .add(Setting.bool("bossbar", "Убрать боссбар сверху", false));
        m("custom_hand", "Рука и меч", V, false, "Двигай меч мышкой прямо в чате (или в редакторе HUD): ЛКМ — двигать, колесо — размер, СКМ — сброс. Основная и вторая рука отдельно. Скины меча и тотема — в модуле «Скины меча и тотема» (вкладка Визуалы)")
            .add(Setting.mode("apply", "Двигать", 0, "Только оружие (мечи, топоры, булава)", "Все предметы"))
            .add(Setting.num("x", "Влево-вправо", 0, -1.5, 1.5, 0.05))
            .add(Setting.num("y", "Вверх-вниз", 0, -1.5, 1.5, 0.05))
            .add(Setting.num("z", "Дальше", 0, -1.5, 0, 0.05))
            .add(Setting.mode("pose", "Как держать меч", 0, "Своё", "Обычно", "Боком", "Плашмя", "Лезвием вперёд", "Вверх").onChange(Modules::handPose))
            .add(Setting.num("rx", "Наклон вперёд-назад", 0, -180, 180, 5))
            .add(Setting.num("ry", "Поворот", 0, -180, 180, 5))
            .add(Setting.num("rz", "Наклон вбок", 0, -180, 180, 5))
            .add(Setting.num("scale", "Размер меча", 1, 0.3, 2.0, 0.05))
            .add(Setting.num("ox", "Вторая рука: влево-вправо", 0, -1.5, 1.5, 0.05))
            .add(Setting.num("oy", "Вторая рука: вверх-вниз", 0, -1.5, 1.5, 0.05))
            .add(Setting.num("oz", "Вторая рука: дальше", 0, -1.5, 0, 0.05))
            .add(Setting.num("oscale", "Вторая рука: размер", 1, 0.3, 2.0, 0.05))
            .add(Setting.num("orx", "Вторая рука: наклон вперёд-назад", 0, -180, 180, 5))
            .add(Setting.num("ory", "Вторая рука: поворот", 0, -180, 180, 5))
            .add(Setting.num("orz", "Вторая рука: наклон вбок", 0, -180, 180, 5))
            .add(Setting.mode("anim", "Анимация удара", 0, "Обычная", "Рубящая", "Вращение", "Удар сверху", "Плавная", "Тычок"));
        m("self_nametag", "Свой ник", V, true, "Видно свой ник над головой при виде от третьего лица (F5)");
        m("body_glow", "Подсветка друзей", V, false, "Контур вокруг друзей и тиммейтов — не перепутаешь своих в замесе");
        m("open_anim", "Анимации открытия", V, true, "Инвентарь, сундуки, пауза, настройки и другие окна плавно появляются при открытии")
            .add(Setting.mode("style", "Стиль", 0, "Всплытие", "Выезд снизу", "Приближение"))
            .add(Setting.num("time", "Длительность (мс)", 260, 120, 600, 20));
        m("player_glow", "Подсветка игроков", V, false, "Цветной контур вокруг игроков: только цели или всех. Подсвечивает только тех, кого и так видно — сквозь стены не работает")
            .add(Setting.mode("who", "Кого подсвечивать", 0, "Только цель", "Всех игроков"))
            .add(Setting.mode("color", "Цвет", 6, "Фиолетовый", "Розовый", "Голубой", "Белый", "Зелёный", "Жёлтый", "Красный", "Оранжевый"))
            .add(Setting.mode("friend", "Цвет друзей", 4, "Фиолетовый", "Розовый", "Голубой", "Белый", "Зелёный", "Жёлтый", "Красный", "Оранжевый"))
            .add(Setting.num("dist", "Дальность (блоки)", 32, 4, 96, 4));
        m("target_plate", "Табличка над игроком", V, true, "Наведи прицел на игрока — над его головой появится табличка: голова, ник, предмет в руке, здоровье и пинг")
            .add(Setting.num("size", "Размер", 1, 0.6, 1.6, 0.05))
            .add(Setting.num("dist", "Дальность (блоки)", 24, 4, 64, 2))
            .add(Setting.mode("border", "Цвет таблички", 0, "Фиолетовый", "Лёд", "Белый", "Красный", "Зелёный", "Золотой"))
            .add(Setting.num("alpha", "Непрозрачность фона", 94, 20, 100, 2))
            .add(Setting.bool("nick", "Ник", true))
            .add(Setting.bool("hp", "Здоровье", true))
            .add(Setting.bool("ping", "Пинг", true))
            .add(Setting.bool("item", "Предмет в руке", true))
            .add(Setting.bool("mobs", "Показывать и над мобами", false))
            .add(Setting.num("hold", "Держать после наводки (сек)", 1.5, 0, 5, 0.5));
        m("winter_ui", "Зимний инвентарь", V, false, "Ледяной инвентарь и сундуки со снежной шапкой и заснеженный хотбар — как в новогодних паках")
            .add(Setting.bool("inv", "Инвентарь и сундуки", true))
            .add(Setting.bool("hotbar", "Хотбар", true))
            .add(Setting.bool("snow", "Снежные шапки", true))
            .add(Setting.bool("stats", "Зимние сердца, еда и броня", true))
            .add(Setting.num("ice", "Сила льда", 60, 10, 100, 5));
        m("block_overlay", "Обводка блока", V, true, "Красивая обводка блока под прицелом").bind(() -> MogSettings.blockOutline, v -> MogSettings.blockOutline = v)
            .add(Setting.mode("color", "Цвет", 0, "Переливается", "Белый", "Радуга", "Голубой", "Красный"))
            .add(Setting.num("fill", "Заливка", 22, 0, 60, 2));
        m("crosshair", "Прицел", V, true, "Прицел как в CS2. Код прицела CS2 можно вставить в лаунчере").bind(() -> Cross.enabled, v -> { Cross.enabled = v; Cross.save(); })
            .add(Setting.mode("style", "Стиль", 0, Cross.STYLES).onChange(s -> { Cross.style = s.mode; Cross.save(); }))
            .add(Setting.num("length", "Длина", 2.5, 0, 10, 0.5).onChange(s -> { Cross.length = s.num; Cross.save(); }))
            .add(Setting.num("thickness", "Толщина", 0.5, 0, 6, 0.5).onChange(s -> { Cross.thickness = s.num; Cross.save(); }))
            .add(Setting.num("gap", "Зазор", -1.5, -5, 10, 0.5).onChange(s -> { Cross.gap = s.num; Cross.save(); }))
            .add(Setting.bool("outline", "Обводка", true).onChange(s -> { Cross.outline = s.bool; Cross.save(); }))
            .add(Setting.num("outline_thk", "Толщина обводки", 1, 0.5, 3, 0.5).onChange(s -> { Cross.outlineThk = s.num; Cross.save(); }))
            .add(Setting.bool("dot", "Точка в центре", false).onChange(s -> { Cross.dot = s.bool; Cross.save(); }))
            .add(Setting.bool("t", "T-стиль", false).onChange(s -> { Cross.tStyle = s.bool; Cross.save(); }))
            .add(Setting.num("red", "Красный", 0, 0, 255, 5).onChange(s -> { Cross.red = (int) s.num; Cross.save(); }))
            .add(Setting.num("green", "Зелёный", 255, 0, 255, 5).onChange(s -> { Cross.green = (int) s.num; Cross.save(); }))
            .add(Setting.num("blue", "Синий", 0, 0, 255, 5).onChange(s -> { Cross.blue = (int) s.num; Cross.save(); }))
            .add(Setting.num("alpha", "Прозрачность", 255, 20, 255, 5).onChange(s -> { Cross.alpha = (int) s.num; Cross.save(); }));
        m("full_bright", "Яркость", V, true, "Светло в темноте").bind(() -> MogSettings.fullbright, v -> MogSettings.fullbright = v);
        m("target_ring", "Наводка на цели", V, true, "Круг вокруг соперника по центру тела, размером с хитбокс, как в Pulse. При ударе вспыхивает")
            .add(Setting.mode("style", "Режим", 2, "Уголки", "Круг", "Квадрат", "Призраки"))
            .add(Setting.mode("color", "Цвет", 0, "Белый", "Радуга", "Голубой", "Фиолетовый"))
            .add(Setting.num("width", "Жирность", 2, 1, 4, 1))
            .add(Setting.bool("marker", "Метка над головой", true))
            .add(Setting.bool("players", "Только игроки", true))
            .add(Setting.num("size", "Размер круга", 1, 0.6, 1.6, 0.1))
            .add(Setting.num("speed", "Скорость вращения", 1, 0, 3, 0.25))
            .add(Setting.num("hold", "Держать после удара (сек)", 3, 1, 8, 1));
        m("jump_circles", "Круги прыжка", V, true, "Плавный круг на земле при прыжке — каждый прыжок своим цветом, при ударе вспыхивает")
            .add(Setting.mode("style", "Стиль", 0, "Круг", "Иней", "Снежинка", "Лотос", "Частицы"))
            .add(Setting.num("size", "Размер", 1.0, 0.5, 2.0, 0.1))
            .add(Setting.mode("color", "Цвет", 0, "Меняется", "Голубой", "Белый", "Радуга"))
            .add(Setting.num("time", "Длительность (сек)", 0.9, 0.4, 2, 0.1));
        m("particles", "Частицы", V, true, "Больше частиц при ударе")
            .add(Setting.mode("type", "Частицы", 0, "Криты", "Сердечки", "Магия", "Огонь", "Доллары", "Звёзды", "Ноты", "Снежинки", "Сияние", "Лепестки"))
            .add(Setting.num("count", "Количество", 12, 2, 40, 1));
        m("kill_effect", "Эффект убийства", V, true, "Эффект, когда убиваешь цель")
            .add(Setting.mode("type", "Эффект", 0, "Дрон-камикадзе", "Взрыв душ", "Тотем", "Сердечки", "Заморозка", "Сингулярность", "Феникс", "Кровь", "Звёзды", "Ударная волна", "Дух", "Буханка"))
            .add(Setting.num("height", "Высота дрона", 9, 5, 20, 1))
            .add(Setting.num("plane_size", "Размер дрона", 1, 0.5, 2, 0.1))
            .add(Setting.bool("boom_particles", "Частицы взрыва", true))
            .add(Setting.bool("flee", "Убитый убегает от шахеда", true))
            .add(Setting.bool("players", "Для игроков", true))
            .add(Setting.bool("mobs", "Для мобов", true))
            .add(Setting.bool("animals", "Для животных", false))
            .add(Setting.bool("cam", "Камера смотрит на взрыв", false))
            .add(Setting.mode("death", "Анимация смерти", 0, "Нет", "Отброс", "Телекинез", "Падает на колени", "Растворение"));
        m("kill_test", "Показать эффект убийства", V, false, "Самолёт сбросит бомбу в 7 блоках перед тобой — посмотреть, как выглядит");
        get("kill_test").action = () -> { if (!Mc.inGame()) return; double[] p = Mc.myPos(); double a = Math.toRadians(Mc.myYaw()); WorldFx.onKill(p[0] - Math.sin(a) * 7, p[1], p[2] + Math.cos(a) * 7, 900); Mc.notify("Закрой меню — сейчас прилетит самолёт"); };
        m("kill_preview", "Показать эффект убийства", V, false, "Нажми — эффект убийства покажется перед тобой (для проверки)");
        get("kill_preview").action = () -> { Mc.closeScreen(); double[] p = Mc.myPos(), l = Mc.look(); double n = Math.max(0.01, Math.hypot(l[0], l[2]));
            if (get("kill_effect").s("type").mode == 11) { double lx = l[0] / n, lz = l[2] / n; Bukhanka.start(p[0] + lx * 6, p[1], p[2] + lz * 6, -lz, lx, null); return; }
            WorldFx.onKill(p[0] + l[0] / n * 7, p[1], p[2] + l[2] / n * 7); };
        m("clear_water", "Без тумана в воде и лаве", V, true, "Под водой и в лаве нет мутного тумана — видно далеко (No Fluid)");
        m("hit_color", "Подсветка при ударе", V, true, "Кого ударил — игрок или моб — на миг подсвечивается выбранным цветом: окрашивается и обводится контуром")
            .add(Setting.mode("color", "Цвет", 0, "Фиолетовый", "Розовый", "Голубой", "Белый", "Зелёный", "Жёлтый", "Красный", "Оранжевый"))
            .add(Setting.bool("tint", "Окрашивать (вместо красного)", true))
            .add(Setting.bool("outline", "Контур вокруг", true))
            .add(Setting.num("time", "Сколько держится, мс", 600, 200, 1500, 50));
        m("hit_sound", "Звук удара", V, false, "Свой звук при ударе по сопернику (слышишь только ты)")
            .add(Setting.mode("sound", "Звук", 0, "Колокольчик", "Опыт", "Аметист", "Клик", "Стекло", "Наковальня"))
            .add(Setting.num("volume", "Громкость", 0.7, 0.1, 1, 0.05));
        m("time_changer", "Время суток", V, false, "Своё время суток — только у тебя, без команд")
            .add(Setting.num("hour", "Час", 18, 0, 24, 0.5));
        m("hitboxes", "Хитбоксы (Entity Boxes)", V, false, "Красивые хитбоксы игроков: уголки или рамка, направление взгляда, заливка")
            .add(Setting.mode("style", "Вид", 0, "Уголки", "Рамка"))
            .add(Setting.mode("color", "Цвет", 0, "Фиолетовый", "Белый", "Голубой", "Розовый", "Радуга"))
            .add(Setting.bool("ray", "Направление взгляда", true))
            .add(Setting.num("ray_len", "Длина луча", 3, 1, 6, 0.5))
            .add(Setting.bool("fill", "Заливка", false))
            .add(Setting.num("fill_alpha", "Прозрачность заливки", 0.25, 0.05, 0.8, 0.05));
        m("client_color", "Цвет клиента", V, true, "Общий цвет всего клиента: плашки, полоски, значки")
            .add(Setting.mode("color", "Цвет", 0, "Фиолетовый", "Розовый", "Голубой", "Красный", "Зелёный", "Оранжевый", "Белый"));
        m("effect_apply", "Применение эффектов", V, true, "Красивая анимация, когда на тебя накладывается эффект (выпил зелье, съел яблоко)")
            .add(Setting.num("time", "Сколько показывать (сек)", 2.5, 1, 6, 0.5))
            .add(Setting.bool("sound", "Звук", true));
        m("animations", "Анимации", V, true, "Плавная рамка выбора в хотбаре, плавное появление плашек")
            .add(Setting.bool("hotbar", "Анимация хотбара", true))
            .add(Setting.num("hotbar_speed", "Скорость хотбара", 0.35, 0.1, 1, 0.05));
        m("aspect", "Растяг экрана", V, false, "Своё соотношение сторон прямо в игре (4:3, 5:4, 16:10 или своё)")
            .add(Setting.mode("ratio", "Соотношение", 0, "4:3", "5:4", "16:10", "Своё"))
            .add(Setting.num("custom", "Своё (ширина/высота)", 1.5, 1, 2.4, 0.05));
        m("hit_bubbles", "Hit Bubbles", V, true, "Красивая вспышка-пузырь в месте удара по сопернику")
            .add(Setting.mode("color", "Цвет", 0, "Фиолетовый", "Белый", "Красный", "Радуга"));
        m("trails", "След", V, false, "След за тобой при беге: частицы, лента, кристаллы, аврора или плазма. Лучше видно от третьего лица (F5)")
            .add(Setting.mode("type", "След", 4, "Звёздочки", "Огонь", "Облака", "Сердечки", "Лента", "Кристаллы", "Аврора", "Плазма"))
            .add(Setting.num("length", "Длина следа", 20, 6, 60, 1))
            .add(Setting.num("width", "Ширина следа", 0.30, 0.05, 0.80, 0.05))
            .add(Setting.bool("client_color", "Цвет клиента", true))
            .add(Setting.mode("color1", "Свой цвет", 5, "Фиолетовый", "Розовый", "Голубой", "Красный", "Зелёный", "Оранжевый", "Белый", "Жёлтый"))
            .add(Setting.bool("second", "Второй цвет (перелив)", true))
            .add(Setting.mode("color2", "Второй цвет", 2, "Фиолетовый", "Розовый", "Голубой", "Красный", "Зелёный", "Оранжевый", "Белый", "Жёлтый"))
            .add(Setting.num("speed", "Скорость перелива", 1.0, 0.1, 3.0, 0.1))
            .add(Setting.bool("first_person", "Показывать от первого лица", false));
        m("sky", "Красивое небо", V, true, "Небо, туман, облака и закат в своём цвете (только у тебя). День и ночь остаются")
            .add(Setting.mode("color", "Цвет", 0, "Фиолетовое", "Розовое", "Закат", "Ночное", "Бирюзовое", "Космос"));
        m("world_particles", "Атмосфера", V, false, "Летающие частицы вокруг: светлячки, снег, осенние листья, звёзды, доллары")
            .add(Setting.mode("type", "Частицы", 0, "Светлячки", "Снег", "Осень", "Звёзды", "Доллары", "Ноты"))
            .add(Setting.num("amount", "Плотность", 3, 1, 10, 1));
        m("weather", "Погода", V, false, "Своя погода только у тебя: ясно, дождь, гроза, снегопад, метель, «Зимний мир» и «Осень» — падают жёлтые и красные листья")
            .add(Setting.mode("mode", "Погода", 0, "Ясно", "Дождь", "Гроза", "Снегопад", "Метель", "Зимний мир", "Осень"))
            .add(Setting.num("frost", "Зимний мир: сколько снега на траве %", 75, 20, 100, 5));
        m("totem_effect", "Эффект тотема", V, true, "Красивый эффект, когда у тебя сработал тотем")
            .add(Setting.mode("type", "Эффект", 0, "Феникс", "Оковы", "Сбой", "Душа", "Обычный"))
            .add(Setting.bool("hide_vanilla", "Убрать тотем на весь экран", false))
            .add(Setting.bool("others", "И у других игроков рядом", true));
        m("tab_customizer", "Значок в Tab", V, true, "Буква M в Tab у игроков с Hit Launcher").bind(() -> MogSettings.tabBadge, v -> MogSettings.tabBadge = v);
        m("event_markers", "Метки ивентов", V, true, "Метки ивентов из чата").bind(() -> MogSettings.eventMarks, v -> MogSettings.eventMarks = v);
        m("structure_markers", "Метки построек", V, true, "Метки адских крепостей, бастионов, затонувших кораблей и подводных крепостей рядом (в прогруженных чанках)")
            .add(Setting.bool("fortress", "Адская крепость", true)).add(Setting.bool("bastion", "Бастион", true))
            .add(Setting.bool("ships", "Корабли в море", true)).add(Setting.bool("monument", "Подводная крепость", true));
        m("ping_markers", "Метки для друзей", V, true, "Метка на колёсико для друзей").bind(() -> MogSettings.pingMarks, v -> MogSettings.pingMarks = v);
        // ---------- HUD ----------
        m("hud_size", "Размер HUD", H, true, "Все плашки мельче или крупнее — чтобы не мешали PvP")
            .add(Setting.num("scale", "Размер", 0.75, 0.5, 1, 0.05));
        m("menu_glass", "Стеклянное меню", H, true, "Меню на правый Shift как стекло: полупрозрачные панели поверх размытой игры")
            .add(Setting.num("opacity", "Плотность стекла %", 60, 20, 100, 5));
        m("small_chat", "Маленький чат", H, true, "Чат в 2 раза меньше — не закрывает экран")
            .add(Setting.num("scale", "Размер чата", 0.5, 0.3, 1, 0.05));
        m("hud_editor", "Редактор HUD", H, false, "Расставь плашки HUD мышкой — ровно и без наложений");
        m("watermark", "Водяной знак", H, true, "Плашка Hit Launcher, пинг и FPS").bind(() -> MogSettings.watermark, v -> MogSettings.watermark = v)
            .add(Setting.bool("ping", "Пинг", true)).add(Setting.bool("fps", "FPS", true)).add(Setting.bool("time", "Время", false));
        m("armor_hud", "Броня", H, true, "Броня с прочностью").bind(() -> MogSettings.armor, v -> MogSettings.armor = v);
        m("inventory_hud", "Инвентарь", H, true, "Инвентарь у прицела").bind(() -> MogSettings.inventory, v -> MogSettings.inventory = v);
        m("teammates", "Тиммейты", H, true, "Здоровье и броня тиммейтов").bind(() -> MogSettings.teammates, v -> MogSettings.teammates = v);
        m("potions", "Зелья", H, true, "Плашка зелий: эффекты и сколько осталось. Двигать и менять размер — в «Редакторе HUD» (колёсико — размер)")
            .add(Setting.bool("head", "Заголовок «Зелья»", true))
            .add(Setting.bool("icons", "Иконки эффектов", true))
            .add(Setting.mode("sort", "Сортировка", 0, "Как есть", "Меньше времени выше", "По названию"))
            .add(Setting.bool("level", "Уровень (II, III)", true))
            .add(Setting.bool("color", "Название цветом эффекта", false))
            .add(Setting.bool("blink", "Мигать, когда кончается", true))
            .add(Setting.num("low", "«Кончается» за (сек)", 10, 3, 60, 1))
            .add(Setting.bool("inf", "Показывать бесконечные", true))
            .add(Setting.num("width", "Ширина плашки", 124, 90, 180, 2));
        m("figma_hud", "Плашки из Figma", H, true, "Музыка и «Дебафф» рисуются точно по макету из Figma: стекло, тень, обложка, кнопки");
        m("smooth_text", "Гладкий текст", H, true, "Все надписи клиента рисуются шрифтом Inter прямо в пикселях экрана — чётко, без пикселей, как в Figma");
        m("hud_style", "Вид плашек", H, true, "Прозрачность фона и рамка у всех плашек HUD (зелья, броня, музыка, цель…)")
            .add(Setting.mode("look", "Вид плашек", 0, "Обычные", "Стекло (Figma)", "Светлое стекло"))
            .add(Setting.num("alpha", "Непрозрачность фона %", 92, 0, 100, 2))
            .add(Setting.bool("border", "Тонкая рамка", true))
            .add(Setting.num("margin", "Отступ от края", 6, 0, 24, 1))
            .add(Setting.num("gap", "Интервал между плашками", 4, 0, 16, 1));
        m("target_hud", "Карточка цели", H, true, "Карточка цели: ник, здоровье, предмет в руке и броня соперника, как в новом Pulse")
            .add(Setting.mode("style", "Вид", 0, "Новый (с бронёй)", "Классический"))
            .add(Setting.bool("head", "Голова игрока", true))
            .add(Setting.bool("bar", "Полоска ХП", true))
            .add(Setting.num("hold", "Показывать после удара (сек)", 5, 1, 15, 1));
        m("pvp_status", "КД PvP режима", H, true, "Когда идёт PvP режим (КД), в плашке Hit Launcher пишется «КД 27 сек» — время до конца. Нет КД — нет и надписи. Таймер берётся у сервера из боссбара, а если сервер молчит — твой бой (20 сек после удара)")
            .add(Setting.mode("where", "Где показывать", 0, "В плашке Hit Launcher", "Отдельной плашкой"))
            .add(Setting.num("alpha", "Непрозрачность (плашка)", 88, 20, 100, 4))
            .add(Setting.mode("color", "Цвет полоски", 0, "Красный", "Цвет клиента", "Лёд"))
            .add(Setting.bool("own", "Свой таймер боя, если у сервера нет", true));
        m("keystrokes", "Клавиши и CPS", H, false, "Нажатые клавиши и CPS");
        m("players_near", "Игроки рядом", H, false, "Игроки рядом и расстояние до них")
            .add(Setting.num("radius", "Радиус (блоки)", 120, 10, 120, 10))
            .add(Setting.num("max", "Сколько показывать", 6, 3, 12, 1));
        m("low_hp", "Мало здоровья", H, true, "Красная рамка, когда мало здоровья")
            .add(Setting.num("hp", "Порог (сердца)", 4, 1, 10, 1));
        m("totem_bar", "Тотемы", H, true, "Сколько у тебя тотемов");
        m("saturation_hud", "Насыщение", H, false, "Насыщение (скрытая сытость)");
        m("coords_hud", "Координаты", H, false, "Где ты: X Y Z, куда смотришь и координаты для Ада/Верхнего мира")
            .add(Setting.bool("nether", "Пересчёт Ад ↔ Верхний мир", true))
            .add(Setting.bool("facing", "Сторона света", true));
        m("module_list", "Список модулей", H, false, "Список включённых функций в углу экрана, с цветной полоской")
            .add(Setting.mode("sort", "Порядок", 0, "По длине", "По алфавиту"))
            .add(Setting.num("max", "Сколько показывать", 12, 3, 30, 1));
        m("session_stats", "Статистика сессии", H, false, "Сколько ты убил, сколько раз умер и сколько уже играешь");
        m("scoreboard", "Скорборд сервера", H, true, "Таблица сервера справа (баланс, ранг, пинг): размер и место. Двигать мышкой и менять размер колёсиком — в «Редакторе HUD»")
            .add(Setting.bool("hide", "Скрыть совсем", false));
        m("totem_tracker", "Снос тотемов", H, false, "Пишет, когда у игрока рядом сносится тотем, и считает сколько раз")
            .add(Setting.bool("hud", "Плашка со счётом", true))
            .add(Setting.num("radius", "Радиус (блоки)", 24, 6, 64, 1));
        m("cooldowns_hud", "Откаты", H, true, "Откаты: жемчуг, щит, хорус…")
            .add(Setting.bool("hotbar", "Секунды прямо над предметом в хотбаре", true));
        m("heal_helper", "Помощник лечения", H, false, "Когда мало здоровья — подсвечивает в хотбаре, что съесть (яблоко, зелье)")
            .add(Setting.num("hp", "Порог (сердца)", 6, 2, 10, 1));
        m("debuff_notify", "Дебафф", H, true, "Карточка сверху, когда на тебя наложили плохой эффект (замедление, слабость, яд…), и подсказка, как его снять");
        m("effect_notify", "Конец эффекта", H, true, "Предупреждение, когда эффект заканчивается");
        m("fall_damage", "Урон от падения", H, true, "Сколько урона получишь при падении и круг, куда приземлишься")
            .add(Setting.bool("circle", "Круг приземления", true));
        m("hits", "Комбо", H, false, "Счётчик комбо ударов");
        m("tnt_timer", "Таймер ТНТ", H, true, "Время до взрыва над динамитом");
        m("use_progress", "Прогресс использования", H, true, "Прогресс еды, лука, зелья под прицелом");
        m("hotkeys", "Горячие клавиши", H, false, "Список назначенных клавиш");
        // ---------- Utilities ----------
        m("recorder", "Запись игры", U, false, "F8 — начать / остановить запись видео (Xbox Game Bar в Windows). Видео — в папке «Видео → Клипы»").bind(() -> Rec.on, Rec::toggle);
        get("recorder").key = 297;
        m("sounds", "Звуки игры", U, true, "Музыка Minecraft выключена (чтобы играла твоя музыка из лаунчера). Звуки мобов — включаешь и выключаешь тут. ПКМ — настройки")
            .add(Setting.bool("mc_music", "Музыка Minecraft", false))
            .add(Setting.bool("mobs", "Звуки мобов", true))
            .add(Setting.bool("auto", "Глушить музыку MC, когда играет лаунчер", true));
        m("launcher_music", "Что играет", U, true, "Плашка с музыкой: лаунчер или то, что играет на компьютере (Яндекс Музыка, браузер, Spotify). Лаунчер должен быть открыт. Пауза — Pause/Break, следующий — Page Down, предыдущий — Page Up")
            .add(Setting.bool("hud", "Название трека на экране", true))
            .add(Setting.mode("style", "Вид", 0, "Карточка", "Островок у знака"));
        m("voice", "Голосовой чат", U, false, "Голос между игроками с Hit Launcher (остальные не слышат). Лаунчер должен быть открыт. Говорить — зажать кнопку рации (по умолчанию B). ПКМ — настройки")
            .add(Setting.mode("mode", "Кого слышать", 0, "Рядом + команда", "Только команда"))
            .add(Setting.bool("ptt", "Говорить по кнопке (рация)", true))
            .add(Setting.mode("key", "Кнопка рации", 0, "B", "G", "Z", "X", "Left Alt", "Caps Lock", "Мышь 4", "Мышь 5"))
            .add(Setting.num("radius", "Слышно на (блоков)", 32, 8, 64, 4))
            .add(Setting.num("volume", "Громкость", 1, 0, 2, 0.1));
        m("emotes", "Анимации", U, true, "M — меню анимаций (танец «Я тебя могну» и другие). Движение — отмена")
            .add(Setting.bool("music", "Музыка", true))
            .add(Setting.num("volume", "Громкость", 0.8, 0.1, 1, 0.1))
            .add(Setting.bool("camera", "Камера спереди", true));
        m("flat_items", "Item Physics", V, true, "Физика предметов: выкинутые предметы кувыркаются в полёте и ложатся плашмя на землю")
            .add(Setting.mode("mode", "Режим", 0, "Физика", "Просто плашмя"))
            .add(Setting.num("spin", "Скорость вращения", 1, 0.2, 3, 0.1));
        m("sprint", "Авто-бег", U, false, "Всегда бежать при движении вперёд");
        m("pvp_save", "Защита выхода в ПвП", U, true, "Если ты дрался последние 20 секунд, «Выйти» нужно нажать два раза — чтобы не выйти случайно");
        m("streamer", "Стример-режим", U, false, "Прячет твой ник и номер анархии везде в игре — для стримов и видео")
            .add(Setting.bool("nick", "Скрыть свой ник на экране (только у тебя, сервер видит настоящий)", true))
            .add(Setting.bool("server", "Скрыть номер анархии", true))
            .add(Setting.bool("coords", "Скрыть координаты в F3", true));
        m("item_highlight", "Подсветка предметов", U, true, "Подсвечивает нужные вещи в инвентаре и сундуках")
            .add(Setting.bool("totem", "Тотемы", true))
            .add(Setting.bool("apple", "Золотые яблоки", true))
            .add(Setting.bool("pearl", "Эндер-жемчуг", true))
            .add(Setting.bool("potion", "Взрывные зелья", true))
            .add(Setting.bool("netherite", "Незерит и алмазы", false))
            .add(Setting.bool("shulker", "Шалкеры", false));
        m("shulker_preview", "Просмотр шалкера", U, true, "Наведи на шалкер в инвентаре — увидишь всё, что внутри, сеткой");
        m("consume_notifier", "Кто что ест", U, false, "Пишет, когда игрок рядом ест золотое яблоко или пьёт зелье")
            .add(Setting.num("radius", "Радиус (блоки)", 24, 6, 64, 2));
        m("marks_keys", "Метки на клавишах", U, true, "Правый Alt — открыть меню меток; своя клавиша — поставить метку там, где стоишь")
            .add(Setting.bool("ralt", "Правый Alt открывает метки", true))
            .add(Setting.mode("quick", "Быстрая метка", 2, "Нет", "P", "N", "J", "K", "G"));
        m("free_look", "Free Look", U, true, "Держи клавишу — осматривайся вокруг камерой, тело не поворачивается")
            .add(Setting.mode("key", "Клавиша (держать)", 0, "Левый Alt", "Z", "X", "V", "Мышь 4", "Мышь 5"));
        m("death_marker", "Метка смерти", U, true, "Ставит метку там, где ты умер — видно в мире и в списке меток");
        m("pickup_log", "Подобранные предметы", U, true, "Показывает на экране, что ты подобрал: «+16 Обсидиан»")
            .add(Setting.bool("donate", "Только ценное (незерит, алмазы, тотемы, яблоки)", false));
        m("drop_protect", "Защита от выброса", U, true, "Не даёт случайно выбросить на Q оружие, тотем и другие важные вещи")
            .add(Setting.bool("weapons", "Оружие и инструменты из незерита/алмаза", true))
            .add(Setting.bool("totems", "Тотемы и зачарованные яблоки", true));
        m("zoom", "Приближение", U, true, "Приближение, пока держишь клавишу")
            .add(Setting.num("fov", "Приближение (FOV)", 25, 10, 60, 5));
        m("armor_notifier", "Броня ломается", U, true, "Предупредит, когда броня почти сломалась")
            .add(Setting.num("percent", "Порог (%)", 15, 5, 50, 5));
        m("auto_respawn", "Авто-возрождение", U, false, "Сразу возрождаться после смерти");
        m("binds", "Бинды команд", U, true, "Клавиша → команда (настраивается в лаунчере)");
        m("msg_share", "Обмен с друзьями через ЛС", U, false, "Метки, косметика, скины и отряд для друзей с Hit Launcher передаются служебными /msg и только тем, кто у тебя в друзьях в лаунчере. На обычных серверах модераторы видят эти коды и могут вызвать на проверку — включай только на своём или приватном сервере");
        m("friends_inv", "Инвентарь друзей", U, false, "Броня и предметы в руках друзей на сервере");
        m("chat_editor", "Редактор в чате", H, true, "Открыл чат — можно двигать плашки и меч мышкой, колесом менять размер");
        m("style_presets", "Готовый стиль", V, false, "Ноль настроек: выбери стиль и включи — всё само включится и настроится (Зима, Космос, Неон, Огонь, Минимал)")
            .add(Setting.mode("style", "Стиль", 0, Presets.NAMES));
        m("hand_glow", "Подсветка меча и тотема", V, false, "Светящийся контур по форме меча в правой руке и тотема (или другого предмета) в левой — цвет выбираешь сам")
            .add(Setting.bool("main", "Правая рука (меч)", true))
            .add(Setting.bool("off", "Левая рука (тотем)", true))
            .add(Setting.mode("color", "Цвет", 0, "Цвет клиента", "Белый", "Красный", "Оранжевый", "Жёлтый", "Зелёный", "Голубой", "Синий", "Фиолетовый", "Розовый", "Радуга"))
            .add(Setting.mode("color2", "Цвет левой руки", 0, "Как у правой", "Цвет клиента", "Белый", "Красный", "Оранжевый", "Жёлтый", "Зелёный", "Голубой", "Синий", "Фиолетовый", "Розовый", "Радуга"))
            ;
        m("item_skins", "Скины меча и тотема", V, true, "Скин меча (готовые рисунки или цвет) и скин тотема — меняются в руке, в хотбаре и в инвентаре")
            .add(Setting.mode("sword_art", "Рисунок меча", 0, SwordArt.NAMES))
            .add(Setting.mode("sword", "Цвет меча (если рисунок «Обычная»)", 0, Skins.NAMES))
            .add(Setting.mode("totem_art", "Рисунок тотема", 0, TotemArt.NAMES))
            .add(Setting.mode("totem", "Цвет тотема (если рисунок «Обычный»)", 0, Skins.NAMES));
        m("motion_blur", "Motion Blur", V, false, "Размытие в движении: картинка плавно тянется за поворотом камеры")
            .add(Setting.num("strength", "Сила %", 35, 10, 60, 5));
        m("china_hat", "China Hat", V, false, "Китайская шапка или нимб над головой (видно в F5)")
            .add(Setting.mode("style", "Вид", 0, "Китайская шапка", "Нимб"))
            .add(Setting.num("size", "Размер", 0.6, 0.3, 1.2, 0.05))
            .add(Setting.num("alpha", "Прозрачность %", 55, 10, 100, 5));
        m("cosmetics", "Косметика", V, false, "Плащи, 3D-шапки и крылья из Blender");
        m("inventory_skin", "Фон инвентаря", V, false, "Любая твоя картинка вместо серого окна инвентаря. Картинку выбирает кнопка «Выбрать картинку для инвентаря»")
            .add(Setting.mode("where", "Где", 0, "Только инвентарь (E)", "Инвентарь и сундуки"))
            .add(Setting.num("dim", "Затемнение картинки %", 25, 0, 80, 5))
            .add(Setting.num("slots", "Непрозрачность ячеек %", 55, 0, 100, 5))
            .add(Setting.bool("frame", "Рамка в цвет клиента", true));
        m("inventory_pick", "Выбрать картинку для инвентаря", V, false, "Откроется папка — положи туда любую картинку (PNG/JPG), она сразу станет фоном инвентаря");
        m("inventory_clear", "Убрать картинку инвентаря", V, false, "Вернуть обычный фон инвентаря");
        m("slot_hover", "Наведение на предмет", V, true, "Когда наводишь на предмет в инвентаре: свечение в цвет клиента и предмет плавно увеличивается")
            .add(Setting.mode("style", "Вид", 0, "Свечение", "Рамка", "Неон"))
            .add(Setting.num("scale", "Увеличение предмета %", 118, 100, 140, 2))
            .add(Setting.bool("hide_vanilla", "Убрать белую ванильную подсветку", true));
        get("inventory_pick").action = InvSkin::pick;
        get("inventory_clear").action = InvSkin::clear;
    }

    // ---------------- сохранение ----------------
    private static Path dir() { return FabricLoader.getInstance().getConfigDir(); }
    private static Path file() { return dir().resolve("moglauncher-modules.properties"); }
    public static String activeConfig = "Default";

    /** «Как держать меч»: готовые повороты основной руки (потом можно подправить ползунками). */
    static void handPose(Setting s) {
        double[][] P = { null, { 0, 0, 0 }, { 0, 90, 0 }, { 0, 0, 90 }, { -60, 0, 0 }, { 45, 0, 0 } };
        double[] v = P[Math.max(0, Math.min(P.length - 1, s.mode))]; if (v == null) return;
        Module h = get("custom_hand"); h.s("rx").num = v[0]; h.s("ry").num = v[1]; h.s("rz").num = v[2];
    }
    /** Текущие настройки целиком (модули + раскладка HUD). */
    public static Properties snapshot() {
        Properties p = new Properties();
        for (HudLayout.El e : HudLayout.ALL.values()) p.setProperty("hud." + e.id, HudLayout.encode(e));
        for (Module x : ALL) {
            p.setProperty(x.id + ".on", "" + x.on());
            p.setProperty(x.id + ".key", "" + x.key);
            for (Setting s : x.settings) p.setProperty(x.id + "." + s.id, s.value());
        }
        p.setProperty("zoom.holdKey", "" + zoomKey);
        return p;
    }
    private static void apply(Properties p) {
        for (Module x : ALL) {
            String on = p.getProperty(x.id + ".on");
            if (on != null) x.set(Boolean.parseBoolean(on));
            try { x.key = Integer.parseInt(p.getProperty(x.id + ".key", "" + x.key)); } catch (Exception ignored) {}
            for (Setting s : x.settings) { String v = p.getProperty(x.id + "." + s.id); if (v != null) s.parse(v); }
        }
        try { zoomKey = Integer.parseInt(p.getProperty("zoom.holdKey", "" + zoomKey)); } catch (Exception ignored) {}
        boolean hud = false;
        for (HudLayout.El e : HudLayout.ALL.values()) { String v = p.getProperty("hud." + e.id); if (v != null) { HudLayout.decode(e, v); hud = true; } }
        if (hud) HudLayout.save();
        MogSettings.save();
    }
    /** Применить только перечисленные ключи (встроенный профиль поверх текущих настроек). */
    public static void applyPartial(Properties p) { apply(p); for (Setting s : get("crosshair").settings) s.changed(); save(); }
    /** Настройки сохранённого профиля без применения (для предпросмотра). */
    public static Properties readConfig(String name) {
        Properties p = new Properties();
        try (Reader r = Files.newBufferedReader(cfgDir().resolve(name + ".properties"))) { p.load(r); } catch (Exception ignored) {}
        return p;
    }
    public static boolean configExists(String name) { return Files.exists(cfgDir().resolve(name + ".properties")); }
    /** Свободное имя: «Имя», «Имя 2», «Имя 3»… */
    public static String uniqueName(String base) {
        base = base.replaceAll("[\\\\/:*?\"<>|]", "").trim(); if (base.isEmpty()) base = "Профиль";
        String n = base; int i = 2; while (configExists(n)) n = base + " " + i++; return n;
    }
    /** Переименовать. false — если имя занято или файла нет (ничего не перезаписываем). */
    public static boolean renameConfig(String from, String to) {
        to = to.replaceAll("[\\\\/:*?\"<>|]", "").trim();
        if (to.isEmpty() || configExists(to) || !configExists(from)) return false;
        try { Files.move(cfgDir().resolve(from + ".properties"), cfgDir().resolve(to + ".properties")); if (from.equals(activeConfig)) { activeConfig = to; save(); } return true; } catch (Exception e) { return false; }
    }
    /** Копия профиля под новым именем. Возвращает имя копии. */
    public static String duplicateConfig(String name) {
        String n = uniqueName(name + " копия");
        try { Files.copy(cfgDir().resolve(name + ".properties"), cfgDir().resolve(n + ".properties")); return n; } catch (Exception e) { return null; }
    }
    /** Отличаются ли текущие настройки от сохранённого включённого профиля. */
    /** Перед сменой профиля: несохранённые изменения не теряем и чужой профиль не перезаписываем — кладём в «Автосохранение». */
    public static void backupIfDirty() { if (dirty() && !"Автосохранение".equals(activeConfig)) saveConfig("Автосохранение"); }
    public static boolean dirty() {
        Properties a = snapshot(), b = readConfig(activeConfig);
        if (b.isEmpty()) return true;
        for (String k : a.stringPropertyNames()) { String v = b.getProperty(k); if (v != null && !v.equals(a.getProperty(k))) return true; }
        return false;
    }
    public static double hudScale() { Module m = get("hud_size"); return m != null && m.on() ? m.s("scale").num : 1.0; }
    private static int fixLevel = 2;
    public static void load() {
        // настройки прицела держим в одном месте
        try (Reader r = Files.newBufferedReader(file())) {
            Properties p = new Properties(); p.load(r);
            activeConfig = p.getProperty("config", "Default");
            apply(p);
            // разовая починка после профилей 2.59–2.66: стример-режим подменял ник на «Hit Player», «Квадрат» вместо уголков у наводки
            if (Integer.parseInt(p.getProperty("fix", "0")) < 1) {
                get("streamer").set(false);
                if (get("target_ring").s("style").mode == 2) get("target_ring").s("style").mode = 0;
            }
            // 2.72: наводка — квадрат (как просили), подсветка при ударе включена
            if (Integer.parseInt(p.getProperty("fix", "0")) < 2) {
                get("target_ring").s("style").mode = 2;
                get("hit_color").set(true);
                fixLevel = 2; save();
            }
        } catch (Exception ignored) {}
        // прицел берём только из его файла (его пишет лаунчер) — старые значения из модулей не перебивают
        syncCrosshair();
    }
    public static void syncCrosshair() {
        Module ch = get("crosshair");
        ch.s("style").mode = Cross.style; ch.s("length").num = Cross.length; ch.s("thickness").num = Cross.thickness; ch.s("gap").num = Cross.gap;
        ch.s("outline").bool = Cross.outline; ch.s("outline_thk").num = Cross.outlineThk; ch.s("dot").bool = Cross.dot; ch.s("t").bool = Cross.tStyle;
        ch.s("red").num = Cross.red; ch.s("green").num = Cross.green; ch.s("blue").num = Cross.blue; ch.s("alpha").num = Cross.alpha;
    }
    public static void save() {
        Properties p = snapshot(); p.setProperty("config", activeConfig); p.setProperty("fix", String.valueOf(fixLevel));
        try (Writer w = Files.newBufferedWriter(file())) { p.store(w, "MogLauncher modules"); } catch (Exception ignored) {}
        MogSettings.save();
    }

    // ---------------- конфиги ----------------
    private static Path cfgDir() { Path d = dir().resolve("moglauncher-configs"); try { Files.createDirectories(d); } catch (Exception ignored) {} return d; }
    public static List<String[]> configs() { // [имя, дата]
        List<String[]> out = new ArrayList<>();
        try (Stream<Path> s = Files.list(cfgDir())) {
            s.filter(f -> f.toString().endsWith(".properties")).sorted(Comparator.comparing(Path::toString)).forEach(f -> {
                String n = f.getFileName().toString().replace(".properties", "");
                String d = "";
                try { d = new java.text.SimpleDateFormat("dd.MM").format(new java.util.Date(Files.getLastModifiedTime(f).toMillis())); } catch (Exception ignored) {}
                out.add(new String[] { n, d });
            });
        } catch (Exception ignored) {}
        if (out.isEmpty()) { saveConfig("Default"); return configs(); }
        return out;
    }
    public static void saveConfig(String name) {
        try (Writer w = Files.newBufferedWriter(cfgDir().resolve(name + ".properties"))) { snapshot().store(w, "MogLauncher config " + name); } catch (Exception ignored) {}
    }
    public static void loadConfig(String name) {
        try (Reader r = Files.newBufferedReader(cfgDir().resolve(name + ".properties"))) {
            Properties p = new Properties(); p.load(r); apply(p); activeConfig = name; save();
            for (Setting s : get("crosshair").settings) s.changed();
        } catch (Exception ignored) {}
    }
    /** Код конфига для друга (весь конфиг в одной строке, без интернета). */
    public static String shareCode(String name) {
        try { byte[] b = Files.readAllBytes(cfgDir().resolve(name + ".properties")); return "HIT-" + name.replaceAll("[^\\p{L}\\p{N}_ -]", "") + ":" + java.util.Base64.getEncoder().encodeToString(java.util.zip.Deflater.class != null ? deflate(b) : b); } catch (Exception e) { return null; }
    }
    /** Вставить конфиг по коду. Возвращает имя или null. */
    public static String importCode(String code) {
        try {
            code = code.trim(); if (!code.startsWith("HIT-") || !code.contains(":")) return null;
            String name = code.substring(4, code.indexOf(':')); if (name.isBlank()) name = "Друг";
            byte[] b = inflate(java.util.Base64.getDecoder().decode(code.substring(code.indexOf(':') + 1)));
            String n = name; int i = 2; while (Files.exists(cfgDir().resolve(n + ".properties"))) n = name + " " + i++;
            Files.write(cfgDir().resolve(n + ".properties"), b); return n;
        } catch (Exception e) { return null; }
    }
    private static byte[] deflate(byte[] b) throws java.io.IOException { var o = new java.io.ByteArrayOutputStream(); try (var d = new java.util.zip.DeflaterOutputStream(o)) { d.write(b); } return o.toByteArray(); }
    private static byte[] inflate(byte[] b) throws java.io.IOException { try (var in = new java.util.zip.InflaterInputStream(new java.io.ByteArrayInputStream(b))) { return in.readAllBytes(); } }
    public static void deleteConfig(String name) { try { Files.deleteIfExists(cfgDir().resolve(name + ".properties")); } catch (Exception ignored) {} }

    // ---------------- клавиши ----------------
    public static int zoomKey = 67; // C
    private static final int[] PTT = { 66, 71, 90, 88, 342, 280, 1003, 1004 };
    /** Кнопка рации для голосового чата (код GLFW). */
    public static int pttKey() { Module v = get("voice"); return v == null ? 66 : PTT[Math.max(0, Math.min(PTT.length - 1, v.s("key").mode))]; }
    private static final Map<Integer, Boolean> was = new HashMap<>();
    /** Клавиши-переключатели модулей (только когда не открыт экран). */
    public static void tickKeys(boolean free) {
        for (Module x : ALL) {
            if (x.key < 0) continue;
            boolean d = Mc.keyDown(x.key);
            Boolean w = was.put(x.key * 100 + ALL.indexOf(x), d);
            if (d && (w == null || !w) && free) { x.toggle(); save(); Mc.notify(x.name + (x.on() ? " — вкл" : " — выкл")); }
        }
    }
}
