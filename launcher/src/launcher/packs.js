// Сборки, которые собирает помощник. Только честные моды (никаких читов):
// интерфейс, звук, анимации, FPS. Ставятся с Modrinth в отдельную папку-сборку.
// Моды, которые лаунчер ставит сам (Sodium, Iris, мини-карта и т.д.), здесь не повторяем.
const fs = require('fs');
const path = require('path');
const mods = require('./mods');

const PACKS = {
  pvp: {
    title: 'PvP сборка',
    desc: 'Честные моды для PvP: еда и насыщение, зум, анимации, быстрый инвентарь, подсказки по шалкерам, меньше лагов.',
    mods: [
      ['appleskin', 'Видно насыщение и сколько восстановит еда'],
      ['zoomify', 'Плавный зум'],
      ['mouse-tweaks', 'Быстро перекладывать предметы мышкой'],
      ['shulkerboxtooltip', 'Содержимое шалкера при наведении'],
      ['betterf3', 'Удобный F3 (координаты, FPS)'],
      ['visuality', 'Частицы при ударе и крите'],
      ['not-enough-animations', 'Анимации рук и предметов'],
      ['3dskinlayers', 'Объёмные скины'],
      ['cull-leaves', 'Меньше лагов в лесу'],
      ['chat-heads', 'Головы игроков в чате'],
      ['better-ping-display-fabric', 'Пинг цифрами в Tab'],
      ['durability-viewer', 'Прочность брони и оружия'],
      ['sodium-extra', 'Больше настроек FPS'],
      ['reeses-sodium-options', 'Удобное меню графики']
    ]
  },
  fps: {
    title: 'FPS сборка',
    desc: 'Максимум FPS на слабом ПК: оптимизация памяти, отрисовки и сети.',
    mods: [
      ['modernfix', 'Быстрый запуск и меньше памяти'],
      ['sodium-extra', 'Выключить лишние эффекты'],
      ['reeses-sodium-options', 'Удобное меню графики'],
      ['cull-leaves', 'Меньше лагов в лесу'],
      ['krypton', 'Оптимизация сети'],
      ['badoptimizations', 'Мелкие оптимизации'],
      ['clumps', 'Опыт собирается в одну сферу'],
      ['enhancedblockentities', 'Быстрые сундуки и таблички']
    ]
  },
  beauty: {
    title: 'Красивая сборка',
    desc: 'Красота: анимации, листопад, объёмные скины, развевающиеся плащи, красивые частицы.',
    mods: [
      ['3dskinlayers', 'Объёмные скины'],
      ['not-enough-animations', 'Анимации от третьего лица'],
      ['falling-leaves', 'Падающие листья'],
      ['wavey-capes', 'Плащи развеваются'],
      ['visuality', 'Красивые частицы'],
      ['continuity', 'Соединённые текстуры стекла'],
      ['eating-animation', 'Анимация еды'],
      ['particle-rain', 'Красивый дождь и снег'],
      ['enhancedblockentities', 'Красивые сундуки и кровати']
    ]
  },
  survival: {
    title: 'Сборка для выживания',
    desc: 'Удобное выживание: рецепты, подсказки по блокам, сортировка, насыщение.',
    mods: [
      ['appleskin', 'Насыщение и еда'],
      ['jade', 'Подсказка, на какой блок смотришь'],
      ['emi', 'Рецепты всех предметов'],
      ['mouse-tweaks', 'Быстрое перекладывание'],
      ['shulkerboxtooltip', 'Содержимое шалкеров'],
      ['inventory-profiles-next', 'Сортировка инвентаря'],
      ['betterf3', 'Удобный F3']
    ]
  }
};

// эти ставит лаунчер сам (визуалы) или они ломают меню MogLauncher
const SKIP = /^(fabric-api|iris|sodium|lithium|entityculling|ferrite-core|immediatelyfast|moreculling|dynamic-fps|lambdynamiclights|xaeros-minimap|modmenu|fancymenu)$/;

/** Собрать сборку kind на базе версии base (запись из versions). log(text) — прогресс. */
async function build(kind, base, root, log, extra = []) {
  const p = PACKS[kind];
  if (!p) throw new Error('Не знаю такую сборку');
  const id = `pack-${kind}-${base.mc}`;
  const v = { ...base, id, title: `${p.title} ${base.mc}`, subtitle: `${base.mc} · собрал помощник`, desc: p.desc, pack: kind, base: base.id };
  const gameDir = path.join(root, 'instances', id);
  fs.mkdirSync(path.join(gameDir, 'mods'), { recursive: true });
  // настройки игры из основной версии — чтобы не настраивать заново
  try { fs.copyFileSync(path.join(root, 'instances', base.id, 'options.txt'), path.join(gameDir, 'options.txt')); } catch {}
  const list = [...p.mods, ...extra.map((s) => [s, 'по твоей просьбе'])];
  const ok = [], skipped = [];
  for (let i = 0; i < list.length; i++) {
    const [slug, why] = list[i];
    if (SKIP.test(slug)) continue;
    log(`(${i + 1}/${list.length}) ${slug} — ${why}`, i / list.length);
    try { await mods.install(gameDir, base.mc, slug); ok.push(slug); }
    catch (e) { skipped.push(slug); log(`  пропускаю ${slug}: ${e.message}`); }
  }
  return { version: v, ok, skipped };
}

module.exports = { PACKS, build };
