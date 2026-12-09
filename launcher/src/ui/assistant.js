// Помощник Hit Launcher: понимает просьбы на русском, настраивает лаунчер и собирает сборки.
// Работает целиком в лаунчере (правила, без серверов). Читы не ставит.
(() => {
  const log = () => $('#aiLog');
  const norm = (t) => t.toLowerCase().replace(/ё/g, 'е');
  let busy = false;

  function say(html, who = 'bot') {
    const d = document.createElement('div');
    d.className = 'ai-msg ' + who;
    d.innerHTML = html;
    if (capture) { capture.push(d); return d; }
    log().appendChild(d); log().scrollTop = 1e9;
    return d;
  }
  // Помощник из игры (правый Shift): вопрос приходит через мост, ответ уходит обратно в игру
  let capture = null;
  async function askFromGame(text) {
    capture = [];
    try { await handle(text); } catch {}
    const out = capture; capture = null;
    const lines = [], acts = [];
    for (const d of out) {
      d.querySelectorAll('[data-ai]').forEach((b) => acts.push([b.textContent.trim(), b.dataset.ai]));
      d.querySelectorAll('button').forEach((b) => b.remove());
      d.querySelectorAll('br').forEach((b) => b.replaceWith('\n'));
      const t = d.textContent.trim(); if (t) lines.push(t);
    }
    return { t: lines.join('\n') || 'Готово.', a: acts.slice(0, 6) };
  }
  api.onBridge?.(async (g) => {
    if (!g || !Array.isArray(g.cmd)) return;
    for (const c of g.cmd) if (typeof c === 'string' && c.startsWith('ai:')) { const r = await askFromGame(c.slice(3)); api.bridgeAi?.(r); }
  });
  function typing() { return say('<span class="ai-typing"><span></span><span></span><span></span></span>'); }
  const wait = (ms) => new Promise((r) => setTimeout(r, ms));

  const COLORS = { красн: '#EF4444', зелен: '#22C55E', салатов: '#84CC16', голуб: '#38BDF8', син: '#3B82F6', бел: '#FFFFFF', черн: '#000000', желт: '#FACC15', оранж: '#F97316', розов: '#F472B6', фиолет: '#B56CFF', сирен: '#B56CFF' };
  const KEYS = { колесик: 1002, колесо: 1002, 'мышь назад': 1003, 'боковая 1': 1003, 'мышь вперед': 1004, 'боковая 2': 1004, пробел: 32 };
  const CHEATS = /чит|кил+[ао]?у?р|kill ?aura|x-?ray|икс ?рей|аим|aim ?bot|автоклик|autoclick|вх\b|wallhack|баритон|baritone|reach|ричи|антибот|fly ?hack|флай ?хак|nuker|esp\b|триггер ?бот|trigger ?bot|meteor|wurst|impact|aristois/;

  const PACK_WORDS = [
    ['pvp', /пвп|pvp|бедвар|bedwars|скай ?вар|skywars|дуэл|duel|кристал|анарх|фанти|holyworld|холи|рилли|reallyworld|funtime|сражен|драк/],
    ['fps', /fps|фпс|оптимиз|слаб|лаг|тормоз|производит/],
    ['beauty', /красив|шейдер|анимац|граф|атмосфер|эстет/],
    ['survival', /выжив|survival|рецепт|ванил|строит/]
  ];

  function baseFrom(t) {
    if (/26[.,]?2|26\b|новая/.test(t)) return 'fabric-26.2';
    if (/1[.,]21|121|1\.21\.11/.test(t)) return 'fabric-1.21.11';
    const sel = state.versions.find((v) => v.id === state.selected);
    if (sel && sel.base) return sel.base;
    return sel && /^fabric-(26\.2|1\.21\.11)$/.test(sel.id) ? sel.id : 'fabric-1.21.11';
  }

  async function refreshVersions() { const s = await api.getState(); state.versions = s.versions; state.selected = s.selected; renderVersions(); renderPacks(); }

  function syncSettingsUI() {
    try {
      $('#ram').value = state.settings.ram; $('#ramVal').textContent = state.settings.ram + ' ГБ';
      $('#deathMarks').checked = state.settings.deathMarks !== false;
      $('#visualsToggle').checked = state.settings.visuals; $('#shadersToggle').checked = state.settings.shaders === true;
      const on = (id, v) => $$('#' + id + ' button').forEach((b) => b.classList.toggle('on', b.dataset.val === v));
      on('afterLaunch', state.settings.afterLaunch || 'stay'); on('fpsBoost', state.settings.fpsBoost || 'auto'); on('winMode', state.settings.fullscreen ? 'full' : 'window');
    } catch {}
  }
  const saveSettings = () => { api.setState({ settings: state.settings }); syncSettingsUI(); };

  async function buildPack(kind, base, extra = []) {
    const names = { pvp: 'PvP', fps: 'FPS', beauty: 'красивую', survival: 'для выживания' };
    const mc = base.replace('fabric-', '');
    const list = (await api.packList()).find((p) => p.kind === kind);
    say(`Собираю <b>${names[kind]} сборку</b> на <b>${mc}</b>. Только честные моды — никаких читов.\nВ сборке: ${list.mods.map(esc).join(', ')}${extra.length ? ', ' + extra.map(esc).join(', ') : ''}.\nПлюс то, что лаунчер ставит всегда: Sodium, Iris, мини-карта и меню MogLauncher.`);
    const prog = say('Начинаю…');
    const off = (d) => { if (d && d.text && d.text.startsWith('Помощник')) prog.textContent = d.text.replace('Помощник собирает: ', '⏳ '); };
    api.onStatus(off);
    try {
      const r = await api.packBuild(kind, base, extra);
      prog.innerHTML = `✅ Готово: <b>${esc(r.title)}</b> — поставил ${r.ok.length} модов.` + (r.skipped.length ? `\nПропустил (нет под ${mc}): ${r.skipped.map(esc).join(', ')}.` : '');
      await refreshVersions();
      say(`Сборка уже выбрана как версия. Жми «Играть» — или напиши «запусти».`).insertAdjacentHTML('beforeend', '<br><button class="ai-act" data-ai="запусти">▶ Запустить</button>');
    } catch (e) { prog.textContent = '❌ Не получилось: ' + errText(e); }
  }

  // ---------- разбор просьбы ----------
  async function handle(raw) {
    const t = norm(raw.trim());
    // кнопки помощника: «мод: id ключ значение» — меняет модуль прямо в запущенной игре
    { const lines = raw.split(/\n|;|(?=мод:)/i).map((x) => x.trim()).filter((x) => /^мод:/i.test(x));
      if (lines.length > 1) { let n = 0; for (const ln of lines) { const q = ln.match(/^мод:\s*([a-z0-9_]+)\s+([a-z0-9_]+)\s+(\S+)/i); if (q) { api.gameSet(q[1], q[2], q[3]); n++; } }
        return say('✅ Применил конфиг: <b>' + n + '</b> настроек. В игре всё поменяется через секунду.'); } }
    { const mm = raw.trim().match(/^мод:\s*([a-z0-9_]+)\s+([a-z0-9_]+)\s+(.+)$/i);
      if (mm) { api.gameSet(mm[1], mm[2], mm[3].trim()); return say('✅ Готово — применится в игре через секунду. Если игра не запущена, изменение применится при следующем входе в мир.'); } }
    const done = [];

    if (CHEATS.test(t)) return say('Читы я не ставлю: за них банят, а в архивах «читов» часто вирусы. Могу собрать <b>честную PvP сборку</b> — зум, насыщение, частицы ударов, анимации и много FPS.').insertAdjacentHTML('beforeend', '<br><button class="ai-act" data-ai="собери пвп сборку">⚔ Собрать PvP сборку</button>');

    if (/^(привет|здаров|хай|ку|hello|hi)\b/.test(t)) return say('Привет! Я помощник MogLauncher. Могу собрать сборку (PvP, FPS, красивую), поставить мод, настроить память, прицел, косметику, бинды. Просто напиши, что нужно.');
    if (/что (ты )?умеешь|помощь|help|команды/.test(t)) return say('Примеры:\n• <b>собери сборку для пвп на 1.21.11</b>\n• <b>сборка для слабого пк</b>\n• <b>поставь мод appleskin</b>\n• <b>поставь 6 гб памяти</b>\n• <b>прицел красный точка</b>\n• <b>надень корону и крылья дракона</b>\n• <b>бинд колесико /home</b>\n• <b>ник Steve123</b>, <b>выбери 26.2</b>, <b>запусти</b>');

    // сборка
    const kind = (PACK_WORDS.find(([, re]) => re.test(t)) || [])[0];
    if (kind && /сборк|модпак|собер|собрать|сделай|пак\b|моды для|подбери|найди/.test(t)) {
      const extra = [...t.matchAll(/\+\s*([a-z0-9-]{3,40})/g)].map((m) => m[1]);
      return buildPack(kind, baseFrom(t), extra);
    }
    // один мод
    let m = t.match(/(?:постав|установ|скача|добав)\w*\s+мод\w*\s+([a-z0-9 _.-]{2,40})/);
    if (m) {
      const q = m[1].trim();
      const p = say(`Ищу мод «${esc(q)}» на Modrinth…`);
      try {
        const r = await api.modsSearch(q, 0);
        const hit = r.hits[0];
        if (!hit) { p.textContent = 'Не нашёл такой мод под эту версию.'; return; }
        if (CHEATS.test(norm(hit.title + ' ' + hit.desc))) { p.textContent = `«${hit.title}» похож на чит — не ставлю.`; return; }
        const added = await api.installSlug(hit.slug);
        p.innerHTML = `✅ Поставил <b>${esc(hit.title)}</b>${added.length > 1 ? ' + ' + added.slice(1).map(esc).join(', ') : ''}. Появится при следующем запуске.`;
      } catch (e) { p.textContent = '❌ ' + errText(e); }
      return;
    }

    // память
    if ((m = t.match(/(\d{1,2})\s*(гб|gb|гиг|г\b)/)) && /памят|озу|ram|оператив|выдел|гб|gb/.test(t)) {
      const v = Math.max(2, Math.min(16, +m[1])); state.settings.ram = v; done.push(`память: ${v} ГБ`);
    }
    // экран
    if (/полн\w* экран|фулл?скрин|fullscreen/.test(t)) { state.settings.fullscreen = !/не |выкл|убер/.test(t); done.push(state.settings.fullscreen ? 'игра в полный экран' : 'игра в окне'); }
    else if (/в окне|оконн/.test(t)) { state.settings.fullscreen = false; done.push('игра в окне'); }
    // визуалы
    if (/шейдер|реалист/.test(t)) { state.settings.shaders = !/выкл|убер|отключ|не надо/.test(t); done.push(state.settings.shaders ? 'шейдеры включены' : 'шейдеры выключены'); }
    else if (/визуал/.test(t) && /выкл|убер|отключ|не надо/.test(t)) { state.settings.visuals = false; done.push('визуалы выключены'); }
    else if (/визуал/.test(t) && /вкл|верни|включ/.test(t)) { state.settings.visuals = true; done.push('визуалы включены'); }
    // метки смерти
    if (/метк\w* смерт/.test(t)) { state.settings.deathMarks = !/убер|выкл|не |отключ|удал/.test(t); done.push(state.settings.deathMarks ? 'метки смерти показываются' : 'метки смерти убраны'); }
    // после запуска
    if (/закрыва|закрой лаунчер/.test(t)) { state.settings.afterLaunch = 'close'; done.push('лаунчер закроется после запуска'); }
    else if (/сворачива|сверн/.test(t)) { state.settings.afterLaunch = 'minimize'; done.push('лаунчер свернётся после запуска'); }
    // fps
    if (/(макс|много|больше)\w* fps|(макс|много|больше)\w* фпс/.test(t)) { state.settings.fpsBoost = 'on'; done.push('FPS Boost включён'); }
    // мини-карта
    if (/мини-?карт/.test(t) && /выкл|убер|отключ|не надо|спрячь/.test(t)) { state.settings.minimap = false; done.push('мини-карта выключена (со следующего запуска)'); }
    else if (/мини-?карт/.test(t) && /вкл|верни|включ|покажи/.test(t)) { state.settings.minimap = true; done.push('мини-карта включена'); }
    if (done.length) saveSettings();
    // открыть раздел
    const pages = [['верси', 'versions'], ['мод', 'mods'], ['прицел', 'crosshair'], ['косметик', 'cosmetics'], ['настрой', 'settings'], ['бинд', 'binds'], ['новост', 'news']];
    if (/^(открой|покажи|перейди)/.test(t)) { const pg = pages.find(([w]) => t.includes(w)); if (pg) { try { go(pg[1]); } catch {} return say('Открыл ✅'); } }
    // скачать версию из каталога
    if ((m = t.match(/(?:скача|установ|постав|добав)\w*\s+(?:верси\w*\s+)?(?:майн\w*\s+)?(\d\.\d{1,2}(?:\.\d{1,2})?|2\d\.\d(?:\.\d)?)/))) {
      const ver = m[1], loader = /ванил|vanilla/.test(t) ? 'vanilla' : 'fabric';
      const p = say(`Скачиваю ${esc(ver)} (${loader === 'fabric' ? 'Fabric' : 'Vanilla'})… это пара минут, прогресс на кнопке «Играть».`);
      try { await api.catalogInstall(ver, loader); Object.assign(state, await api.getState()); renderVersions(); p.innerHTML = `✅ Версия <b>${esc(ver)}</b> скачана и выбрана — жми «Играть».`; }
      catch (e) { p.textContent = '❌ ' + errText(e); }
      return;
    }

    // прицел
    if (/прицел/.test(t)) {
      await loadCrosshair();
      const col = Object.keys(COLORS).find((k) => t.includes(k));
      if (col) { const h = COLORS[col]; ch.red = parseInt(h.slice(1, 3), 16); ch.green = parseInt(h.slice(3, 5), 16); ch.blue = parseInt(h.slice(5, 7), 16); done.push('цвет прицела'); }
      if (/крест/.test(t) && /точк/.test(t)) { ch.style = 0; ch.dot = true; done.push('крест с точкой'); }
      else if (/точк/.test(t)) { ch.style = 1; done.push('точка'); }
      else if (/круг/.test(t)) { ch.style = 2; done.push('круг'); }
      else if (/квадрат/.test(t)) { ch.style = 3; done.push('квадрат'); }
      else if (/крест/.test(t)) { ch.style = 0; done.push('крест'); }
      if (/csgo-/.test(t)) { const m2 = raw.match(/CSGO(-[A-Za-z0-9]{5}){5}/); if (m2 && importCs2(m2[0])) done.push('код CS2'); }
      if ((m = t.match(/(размер|длин)\w*\s*(\d+(?:[.,]\d)?)/))) { ch.length = Math.min(10, +m[2].replace(',', '.')); done.push('длина ' + ch.length); }
      if (/тонк/.test(t)) { ch.thickness = 0.5; done.push('тонкий'); } if (/толст|жирн/.test(t)) { ch.thickness = 1.5; done.push('толстый'); }
      if (/выкл|убер|отключ/.test(t)) { ch.enabled = false; done.push('свой прицел выключен'); } else ch.enabled = true;
      saveCrosshair();
    }
    // косметика
    const wantsCos = /надень|надеть|косметик|плащ|корон|нимб|рожк|рога|ушк|крыл|сними/.test(t);
    if (wantsCos) {
      await loadCosmetics();
      const off = /сними|убер/.test(t);
      if (/корон/.test(t)) { cos.hat = off ? 'none' : 'crown3d'; done.push(off ? 'корона снята' : 'корона'); }
      else if (/нимб/.test(t)) { cos.hat = off ? 'none' : 'halo3d'; done.push('нимб'); }
      else if (/рожк|рога/.test(t)) { cos.hat = off ? 'none' : 'horns'; done.push('рожки'); }
      else if (/ушк|ушки/.test(t)) { cos.hat = off ? 'none' : 'cat_ears'; done.push('кошачьи ушки'); }
      else if (/шляп|china|чайна/.test(t)) { cos.hat = off ? 'none' : 'china_hat'; done.push('китайская шляпа'); }
      if (/крыл/.test(t)) { cos.back = off ? 'none' : /дракон|демон|темн/.test(t) ? 'dragon_wings' : 'angel_wings'; done.push(off ? 'крылья сняты' : cos.back === 'dragon_wings' ? 'крылья дракона' : 'крылья ангела'); }
      const capes = [['галакт', 'galaxy'], ['плам', 'flame'], ['огн', 'flame'], ['лед', 'ice'], ['изумруд', 'emerald'], ['закат', 'sunset'], ['moglauncher', 'moglauncher'], ['мог', 'moglauncher']];
      if (/плащ/.test(t)) { const c = capes.find(([w]) => t.includes(w)); cos.cape = off ? 'none' : c ? c[1] : cos.cape; done.push('плащ'); }
      api.setCosmetic(cos); renderCosmetics();
    }
    // бинд
    if ((m = raw.match(/бинд\w*\s+(.+?)\s+(\/\S.*)$/i))) {
      const k = norm(m[1]); let code = KEYS[k], label = k;
      if (code == null && /^[a-zа-я]$/i.test(k) && /[a-z]/i.test(k)) { code = k.toUpperCase().charCodeAt(0); label = k.toUpperCase(); }
      if (code == null && /^f(\d{1,2})$/.test(k)) { code = 289 + +k.slice(1); label = k.toUpperCase(); }
      if (code == null && /^\d$/.test(k)) { code = 48 + +k; label = k; }
      if (code == null) say(`Не понял клавишу «${esc(m[1])}». Можно: буква (R), цифра, F1–F12, колесико, мышь назад/вперед.`);
      else { state.binds = state.binds || []; state.binds.push({ code, key: codeLabel(code) || label, text: m[2].trim() }); saveBinds(); renderBinds(); done.push(`бинд ${codeLabel(code)} → ${m[2].trim()}`); }
    }
    // ник
    if ((m = raw.match(/ник\w*\s+(?:на\s+)?([A-Za-z0-9_]{3,16})\b/))) { await useNick(m[1]); done.push('ник ' + m[1]); }
    // версия
    if (/(выбер|постав|смени|включ)\w*\s+(верси\w*\s*)?(26|1\.?21|1\.?16)/.test(t) && !/мод|сборк/.test(t)) {
      const id = /26/.test(t) ? 'fabric-26.2' : /1\.?21/.test(t) ? 'fabric-1.21.11' : /ванил/.test(t) ? 'vanilla-1.16.5' : 'fabric-1.16.5';
      await selectVersion(id); done.push('версия ' + state.versions.find((v) => v.id === id).title);
    }
    // запуск
    if (/^(запусти|играть|запуск|погнали|старт)/.test(t) || /запусти (игру|майн)/.test(t)) {
      if (done.length) say('Сделал: ' + done.map(esc).join(', ') + '.');
      say('Запускаю игру ▶'); go('home'); launch(); return;
    }

    if (done.length) return say('✅ Сделал: <b>' + done.map(esc).join('</b>, <b>') + '</b>.');
    // база знаний: ищем самый подходящий ответ
    const kb = (window.MOG_KB || []).concat(window.MOG_KB_EXTRA || [], window.MOG_KB_ACT || [], window.MOG_KB_CFG || []);
    let best = null, bestScore = 0;
    const doIt = /(убер|сдела|постав|включ|выключ|верн|смени|измени|увелич|уменьш|скрой|покаж)/.test(t);
    for (const e of kb) { const sc = e.k.reduce((n, w) => n + (t.includes(w) ? w.length : 0), 0) + (doIt && e.act && e.k.some((w) => t.includes(w)) ? 6 : 0); if (sc > bestScore) { bestScore = sc; best = e; } }
    if (best && bestScore >= 3) {
      const el = say(best.a);
      if (best.act) el.insertAdjacentHTML('beforeend', '<br>' + best.act.map(([l, c]) => `<button class="ai-act" data-ai="${esc(c)}">${esc(l)}</button>`).join(' '));
      return;
    }
    if (raw.trim().length > 3) {
      const el = say('Точного ответа у меня нет 🤔 Могу поискать в интернете или попробуй сказать по-другому.');
      el.insertAdjacentHTML('beforeend', `<br><button class="ai-act" data-web="${esc(raw.trim())}">🔎 Найти в интернете</button>`);
      el.querySelector('[data-web]').onclick = (ev) => api.openUrl('https://yandex.ru/search/?text=' + encodeURIComponent('Minecraft ' + ev.currentTarget.dataset.web));
      return;
    }
    say('Не совсем понял 🤔 Попробуй так: «собери сборку для пвп», «поставь мод appleskin», «6 гб памяти», «прицел красная точка», «надень крылья дракона». Напиши «что умеешь» — покажу всё.');
  }

  async function send(text, label) {
    if (busy || !text.trim()) return;
    busy = true;
    say(esc(label || text), 'me');
    const ty = typing(); await wait(350); ty.remove();
    try { await handle(text); } catch (e) { say('❌ ' + errText(e)); }
    busy = false;
  }

  function renderPacks() {
    const packs = state.versions.filter((v) => v.pack);
    $('#aiPacks').innerHTML = packs.length ? packs.map((p) => `<div class="ai-pack ${p.id === state.selected ? 'sel' : ''}"><div class="grow"><b>${esc(p.title)}</b><small>${esc(p.subtitle)}</small></div>
      <button data-pplay="${p.id}">${p.id === state.selected ? '✔' : 'Выбрать'}</button><button data-pdel="${p.id}" title="Убрать из списка">✕</button></div>`).join('')
      : '<p class="hint">Пока нет. Попроси: «собери сборку для пвп».</p>';
    $$('[data-pplay]').forEach((b) => (b.onclick = async () => { await selectVersion(b.dataset.pplay); renderPacks(); }));
    $$('[data-pdel]').forEach((b) => (b.onclick = async () => { await api.packRemove(b.dataset.pdel); await refreshVersions(); }));
  }

  let inited = false;
  window.initAssistant = function () {
    if (inited) return; inited = true;
    const chips = ['Собери PvP сборку', 'Сборка для слабого ПК', 'Красивая сборка на 26.2', 'Поставь 6 ГБ памяти', 'Прицел красная точка', 'Надень корону и крылья', 'Что умеешь?'];
    $('#aiChips').innerHTML = chips.map((c) => `<button data-ai="${esc(c)}">${esc(c)}</button>`).join('');
    $('#aiForm').onsubmit = (e) => { e.preventDefault(); const v = $('#aiText').value; $('#aiText').value = ''; send(v); };
    document.addEventListener('click', (e) => { const b = e.target.closest('[data-ai]'); if (b) send(b.dataset.ai, b.textContent); });
    say(`Привет${state.account ? ', <b>' + esc(state.account.name) + '</b>' : ''}! Я помощник Hit Launcher 🤖\nМогу собрать сборку под PvP (только честные моды), поставить мод, настроить память, прицел, косметику и бинды. Напиши, что нужно, или нажми подсказку снизу.`);
    renderPacks();
  };
  if (state) window.initAssistant();
})();
