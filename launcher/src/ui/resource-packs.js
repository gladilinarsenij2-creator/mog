'use strict';

const packSelection = new Map();

async function renderResourcePacks(studio) {
  const panel = studio.node('div', studio.box);
  panel.className = 'rp-panel';
  panel.setAttribute('aria-busy', 'true');
  const status = studio.node('p', panel, 'Читаем локальную библиотеку…');
  status.setAttribute('role', 'status');
  try {
    const data = await api.resourcePacks('list');
    if (!panel.isConnected) return;
    panel.replaceChildren();
    panel.setAttribute('aria-busy', 'false');

    const heading = studio.node('div', panel);
    heading.className = 'rp-heading';
    studio.node('h2', heading, 'Ресурс-паки');
    studio.node('p', heading, 'Minecraft ' + data.version + ' · ' + data.title);
    const toolbar = studio.node('div', heading);
    toolbar.className = 'rp-tools';
    const current = {
      style: data.records.find(record => record.kind === 'style' && record.active)?.id || null,
      talisman: data.records.find(record => record.kind === 'talisman' && record.active)?.id || null
    };
    const key = data.profile;
    const draft = packSelection.get(key) || { ...current };
    const cards = [];
    let busy = false;

    const alert = studio.node('div', panel);
    alert.className = 'rp-status';
    alert.setAttribute('role', 'status');
    const storageText = 'Импортируются текстуры предметов, брони, HUD и модели талисманов.';
    const note = data.running ? 'Закрой Minecraft, чтобы применить выбор.' :
      data.supported ? storageText : 'Выбери 1.21.11, 26.2 или 26.3 для применения.';
    alert.textContent = note;

    async function importFiles(action) {
      if (busy) return;
      busy = true;
      alert.textContent = 'Импортируем…';
      try {
        const result = await api.resourcePacks(action);
        if (!result) {
          alert.textContent = note;
          return;
        }
        if (result.errors.length) hitToasts.show(result.errors[0], 'warning');
        if (result.imported) {
          hitToasts.show('Паков найдено и обработано — ' + result.imported, 'success');
          studio.render();
        } else {
          alert.textContent = result.errors[0] || 'В «Загрузках» исходные архивы не найдены. Укажи ZIP вручную.';
        }
      } catch (error) {
        alert.textContent = error.message;
      } finally {
        busy = false;
      }
    }

    studio.btn('Импорт ZIP', () => importFiles('import'), true, toolbar);
    studio.btn('Добавить 5 из Загрузок', () => importFiles('downloads'), false, toolbar);

    const footer = studio.node('div', panel);
    footer.className = 'rp-footer';
    const info = studio.node('span', footer);
    const apply = studio.btn('Применить', async () => {
      if (busy) return;
      busy = true;
      apply.disabled = true;
      try {
        await api.resourcePacks('apply', draft);
        packSelection.delete(key);
        hitToasts.show('Паки применены к Minecraft ' + data.version, 'success');
        if (panel.isConnected) studio.render();
      } catch (error) {
        alert.textContent = error.message;
        busy = false;
        refresh();
      }
    }, true, footer);

    function refresh() {
      const changed = draft.style !== current.style || draft.talisman !== current.talisman;
      apply.disabled = busy || !data.supported || data.running || !changed;
      info.textContent = [draft.style, draft.talisman].map((id, i) =>
        data.records.find(pack => pack.id === id)?.title || (i === 0 ? 'Текущие текстуры игры' : 'Без слоя Hit'))
        .join('  ·  ');
      for (const { button, kind, id } of cards) {
        button.setAttribute('aria-pressed', String(draft[kind] === id));
      }
    }

    function section(kind, title, caption) {
      const category = studio.node('section', panel);
      category.className = 'rp-section';
      panel.insertBefore(category, footer);
      studio.node('h3', category, title);
      studio.node('p', category, caption);
      const grid = studio.node('div', category);
      grid.className = 'rp-grid';
      const choose = id => {
        if (busy) return;
        draft[kind] = id;
        packSelection.set(key, draft);
        refresh();
      };
      for (const pack of data.records.filter(record => record.kind === kind)) {
        const button = studio.btn('', () => choose(pack.id), false, grid);
        button.className = 'rp-card';
        button.style.setProperty('--pack-accent', /^#[\da-f]{6}$/i.test(pack.color) ? pack.color : '#b2a1ff');
        cards.push({ button, kind, id: pack.id });
        const preview = studio.node('span', button);
        preview.className = 'rp-items';
        for (const src of pack.images) {
          const image = studio.node('img', preview);
          image.alt = '';
          image.src = src;
        }
        if (!pack.images.length) studio.node('span', preview, '◇');
        const text = studio.node('span', button);
        text.className = 'rp-card-text';
        studio.node('b', text, pack.title);
        const count = pack.kind === 'talisman' ? 'Моделей ' + pack.models : 'Текстур ' + pack.textures;
        studio.node('small', text, [pack.author, count].filter(Boolean).join(' · '));
        if (pack.active) studio.node('small', text, 'Включён в этом профиле').className = 'rp-active';
      }
      const clear = studio.btn(kind === 'style' ? 'Отключить набор Hit' : 'Без талисманов Hit', () => choose(null), false, category);
      cards.push({ button: clear, kind, id: null });
    }

    section('style', 'Основной набор', 'Мечи, броня и панель предметов. Выбери один набор.');
    section('talisman', 'Талисманы', 'Отдельный слой. Модель меняется у тотема с соответствующими данными сервера.');
    const atmos = studio.node('button', footer, 'Настроить небо и эффекты');
    atmos.onclick = () => { studio.tab = 'PvP · CFG'; studio.render(); };
    refresh();
  } catch (error) {
    status.textContent = error.message;
    panel.setAttribute('aria-busy', 'false');
  }
}

