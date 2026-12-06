// Список версий лаунчера. Все версии получают меню MogLauncher в игре.
module.exports = [
  {
    id: 'fabric-26.2',
    title: '26.2',
    subtitle: 'Fabric · рекомендуем, всё работает',
    desc: 'Minecraft 26.2 на Fabric: шейдеры, мини-карта, своё меню MogLauncher, подсветка блока, хитбокс цели, светло в темноте.',
    mc: '26.2',
    loader: 'fabric',
    java: 25,
    visuals: true
  },
  {
    id: 'fabric-26.3',
    title: '26.3',
    subtitle: 'Fabric · бета, может вылетать',
    desc: 'Minecraft 26.3 «Wilderness Bound» на Fabric: всё меню MogLauncher, HUD, метки, эмоции, свой скин, шейдеры и мини-карта (когда моды выйдут под 26.3).',
    mc: '26.3',
    loader: 'fabric',
    java: 25,
    visuals: true
  },
  {
    id: 'fabric-1.21.11',
    title: '1.21.11',
    subtitle: 'Fabric · PvP + визуалы',
    desc: 'Клиент для Minecraft 1.21.11 на Fabric: шейдеры, подсветка блока, мини-карта, HUD брони и FPS, своё меню MogLauncher.',
    mc: '1.21.11',
    loader: 'fabric',
    java: 21,
    visuals: true
  },
  {
    id: 'fabric-1.16.5',
    title: 'Fabric 1.16.5',
    subtitle: 'PvP + визуалы',
    desc: 'Классическая PvP-версия 1.16.5 на Fabric: шейдеры, подсветка блока, мини-карта, HUD брони и много FPS.',
    mc: '1.16.5',
    loader: 'fabric',
    java: 17,
    visuals: true
  },
  {
    id: 'vanilla-1.16.5',
    title: '1.16.5',
    subtitle: 'Vanilla',
    desc: 'Чистый Minecraft 1.16.5 без модов, но с меню MogLauncher.',
    mc: '1.16.5',
    loader: 'vanilla',
    java: 17,
    visuals: false
  }
];
