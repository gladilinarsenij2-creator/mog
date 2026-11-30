// Редактор скинов MogLauncher: рисуешь скин 64×64, видишь его в 3D, надеваешь.
// В игре его видят игроки с MogLauncher (передаётся как косметика). Политики и 18+ — запрещены.
(function () {
  const S = 9; // масштаб клетки
  let cv, g, viewer, color = '#8b5cf6', tool = 'pen', overlay = true, down = false, history = [], img = null;

  // ---------- модерация ----------
  const BAN = [
    // политики и одиозные фигуры
    'путин', 'putin', 'зеленск', 'zelensk', 'трамп', 'trump', 'байден', 'biden', 'обама', 'obama', 'лукашенк', 'lukashenk',
    'навальн', 'navaln', 'медведев', 'medvedev', 'шойгу', 'лавров', 'кадыров', 'kadyrov', 'пригожин', 'prigozhin', 'макрон', 'macron',
    'си цзинь', 'xi jinping', 'ким чен', 'kim jong', 'эрдоган', 'erdogan', 'нетаньяху', 'netanyahu', 'харрис', 'kamala', 'сталин', 'stalin',
    'ленин', 'lenin', 'гитлер', 'hitler', 'муссолини', 'mussolini', 'бандер', 'bandera', 'мао', 'чегевар', 'политик', 'politic', 'президент', 'president',
    'нацист', 'nazi', 'свастик', 'swastika', 'ss-', 'zov', 'зов ', 'игил', 'isis', 'хамас', 'hamas', 'талибан', 'taliban',
    // 18+
    'секс', 'sex', 'порн', 'porn', 'голая', 'голый', 'голые', 'naked', 'nude', 'нюд', 'xxx', 'хентай', 'hentai', 'эротик', 'erotic', 'сиськ',
    'boob', 'tits', 'член', 'penis', 'dick', 'вагин', 'vagina', 'pussy', 'бикини', 'bikini', 'стриптиз', 'strip', 'onlyfans', 'nsfw', 'r34', '18+', 'fetish', 'фетиш'
  ];
  const norm = (s) => String(s || '').toLowerCase().replace(/ё/g, 'е').replace(/[0]/g, 'о').replace(/[3]/g, 'з').replace(/[1!|]/g, 'и');
  function badText(s) { const t = norm(s); return BAN.find((w) => t.includes(w)); }
  // кожа без одежды на туловище и ногах = блок
  function isSkinTone(r, gg, b) { return r > 95 && gg > 40 && b > 20 && r > gg && r > b && r - Math.min(gg, b) > 15 && Math.abs(r - gg) > 12; }
  function nudeCheck(data) {
    const px = (x, y) => { const i = (y * 64 + x) * 4; return [data[i], data[i + 1], data[i + 2], data[i + 3]]; };
    const regions = [[20, 20, 8, 12], [4, 20, 4, 12], [20, 52, 4, 12], [32, 20, 8, 12]]; // грудь, правая нога, левая нога, спина
    let skin = 0, total = 0;
    for (const [x0, y0, w, h] of regions) for (let y = y0; y < y0 + h; y++) for (let x = x0; x < x0 + w; x++) {
      const [r, gg, b, a] = px(x, y); if (a < 128) continue;
      // если сверху одежда (второй слой) — не считаем
      const [, , , oa] = px(x, y + 16 <= 63 ? y + 16 : y); // слой одежды туловища/ног ниже на 16
      total++; if (isSkinTone(r, gg, b) && oa < 128) skin++;
    }
    return total > 0 && skin / total > 0.8;
  }
  function moderate(name) {
    const w = badText(name);
    if (w) return 'Название запрещено: политики, нацистская символика и 18+ нельзя.';
    const d = g.getImageData(0, 0, 64, 64).data;
    if (nudeCheck(d)) return 'Скин без одежды запрещён (18+). Нарисуй одежду на туловище и ногах.';
    return null;
  }

  // ---------- рисование ----------
  function snapshot() { history.push(g.getImageData(0, 0, 64, 64)); if (history.length > 50) history.shift(); }
  function redraw() {
    const ctx = cv.getContext('2d');
    ctx.clearRect(0, 0, cv.width, cv.height);
    // шахматка
    for (let y = 0; y < 64; y++) for (let x = 0; x < 64; x++) { ctx.fillStyle = (x + y) % 2 ? '#1d1a26' : '#24212f'; ctx.fillRect(x * S, y * S, S, S); }
    const src = document.createElement('canvas'); src.width = src.height = 64;
    const sg = src.getContext('2d'); sg.drawImage(img, 0, 0);
    if (!overlay) for (const [x, y, w, h] of OVERLAY) sg.clearRect(x, y, w, h);
    ctx.imageSmoothingEnabled = false; ctx.drawImage(src, 0, 0, 64 * S, 64 * S);
    // контуры частей
    ctx.strokeStyle = 'rgba(167,139,250,.35)'; ctx.lineWidth = 1;
    for (const [x, y, w, h, n] of PARTS) { ctx.strokeRect(x * S + 0.5, y * S + 0.5, w * S, h * S); }
    if (viewer) { try { viewer.loadSkin(img); } catch {} }
  }
  const PARTS = [[0, 0, 32, 16, 'Голова'], [16, 16, 24, 16, 'Тело'], [40, 16, 16, 16, 'Правая рука'], [0, 16, 16, 16, 'Правая нога'], [32, 48, 16, 16, 'Левая рука'], [16, 48, 16, 16, 'Левая нога'], [32, 0, 32, 16, 'Шапка']];
  const OVERLAY = [[32, 0, 32, 16], [16, 32, 24, 16], [40, 32, 16, 16], [0, 32, 16, 16], [48, 48, 16, 16], [0, 48, 16, 16]];
  function imgCanvas() { return img; }
  function at(e) { const r = cv.getBoundingClientRect(); return [Math.floor((e.clientX - r.left) / (r.width / 64)), Math.floor((e.clientY - r.top) / (r.height / 64))]; }
  function hexToRgba(h) { const n = parseInt(h.slice(1), 16); return [(n >> 16) & 255, (n >> 8) & 255, n & 255, 255]; }
  function paint(x, y) {
    if (x < 0 || y < 0 || x > 63 || y > 63) return;
    if (tool === 'pen') { g.fillStyle = color; g.fillRect(x, y, 1, 1); }
    else if (tool === 'eraser') g.clearRect(x, y, 1, 1);
    else if (tool === 'pick') { const d = g.getImageData(x, y, 1, 1).data; if (d[3]) { color = '#' + [d[0], d[1], d[2]].map((v) => v.toString(16).padStart(2, '0')).join(''); $('#seColor').value = color; tool = 'pen'; syncTools(); } }
    else if (tool === 'fill') fill(x, y);
    redraw();
  }
  function fill(x, y) {
    const id = g.getImageData(0, 0, 64, 64), d = id.data, i0 = (y * 64 + x) * 4;
    const t = [d[i0], d[i0 + 1], d[i0 + 2], d[i0 + 3]], c = hexToRgba(color);
    if (t.every((v, k) => v === c[k])) return;
    const st = [[x, y]];
    while (st.length) {
      const [px, py] = st.pop(); if (px < 0 || py < 0 || px > 63 || py > 63) continue;
      const i = (py * 64 + px) * 4; if (d[i] !== t[0] || d[i + 1] !== t[1] || d[i + 2] !== t[2] || d[i + 3] !== t[3]) continue;
      d[i] = c[0]; d[i + 1] = c[1]; d[i + 2] = c[2]; d[i + 3] = 255;
      st.push([px + 1, py], [px - 1, py], [px, py + 1], [px, py - 1]);
    }
    g.putImageData(id, 0, 0);
  }
  function syncTools() { document.querySelectorAll('[data-setool]').forEach((b) => b.classList.toggle('on', b.dataset.setool === tool)); }

  function loadFrom(src) {
    return new Promise((res) => {
      const im = new Image();
      im.onload = () => { g.clearRect(0, 0, 64, 64); g.drawImage(im, 0, 0, 64, im.height === 32 ? 32 : 64); res(true); redraw(); };
      im.onerror = () => res(false);
      im.src = src;
    });
  }

  window.initSkinEditor = async function () {
    if (cv) return;
    cv = document.getElementById('seCanvas');
    cv.width = cv.height = 64 * S;
    img = document.createElement('canvas'); img.width = img.height = 64;
    g = img.getContext('2d', { willReadFrequently: true });
    try {
      viewer = new skinview3d.SkinViewer({ canvas: document.getElementById('se3d'), width: 260, height: 360 });
      viewer.zoom = 0.8; viewer.autoRotate = true; viewer.autoRotateSpeed = 0.6; viewer.controls.enableZoom = false;
    } catch {}
    const saved = await api.skinGet().catch(() => null);
    if (saved && saved.png) { await loadFrom(saved.png); document.getElementById('seName').value = saved.name || ''; }
    else { g.drawImage(defaultSkin(), 0, 0); redraw(); }

    cv.onmousedown = (e) => { down = true; snapshot(); const [x, y] = at(e); paint(x, y); };
    cv.onmousemove = (e) => { if (down && (tool === 'pen' || tool === 'eraser')) { const [x, y] = at(e); paint(x, y); } };
    window.addEventListener('mouseup', () => (down = false));
    document.querySelectorAll('[data-setool]').forEach((b) => (b.onclick = () => { tool = b.dataset.setool; syncTools(); }));
    document.getElementById('seColor').oninput = (e) => (color = e.target.value);
    document.querySelectorAll('[data-secol]').forEach((b) => (b.onclick = () => { color = b.dataset.secol; document.getElementById('seColor').value = color; tool = 'pen'; syncTools(); }));
    document.getElementById('seUndo').onclick = () => { const h = history.pop(); if (h) { g.putImageData(h, 0, 0); redraw(); } };
    document.getElementById('seOverlay').onchange = (e) => { overlay = e.target.checked; redraw(); };
    document.getElementById('seReset').onclick = () => { snapshot(); g.clearRect(0, 0, 64, 64); g.drawImage(defaultSkin(), 0, 0); redraw(); };
    document.getElementById('seClear').onclick = () => { snapshot(); g.clearRect(0, 0, 64, 64); redraw(); };
    document.getElementById('seImport').onchange = async (e) => {
      const f = e.target.files[0]; if (!f) return;
      if (badText(f.name)) { toast('Этот файл нельзя: политики и 18+ запрещены', true); e.target.value = ''; return; }
      const url = URL.createObjectURL(f); snapshot();
      const ok = await loadFrom(url);
      if (!ok) toast('Нужен PNG-скин 64×64', true);
      else if (nudeCheck(g.getImageData(0, 0, 64, 64).data)) { const h = history.pop(); g.putImageData(h, 0, 0); redraw(); toast('Скин без одежды запрещён (18+)', true); }
      e.target.value = '';
    };
    document.getElementById('seExport').onclick = () => { const a = document.createElement('a'); a.href = img.toDataURL('image/png'); a.download = (document.getElementById('seName').value || 'mog-skin') + '.png'; a.click(); };
    document.getElementById('seSave').onclick = async () => {
      const name = document.getElementById('seName').value.trim();
      const why = moderate(name);
      if (why) { toast(why, true); return; }
      const px = Array.from(g.getImageData(0, 0, 64, 64).data);
      try {
        const r = await api.skinSave({ name, png: img.toDataURL('image/png'), rgba: px });
        toast(r && r.blocked ? r.blocked : 'Скин надет ✅ В игре его увидят игроки с MogLauncher', !!(r && r.blocked));
        if (!(r && r.blocked) && window.skinViewer) skinViewer.loadSkin(img.toDataURL('image/png'));
      } catch (er) { toast('Не сохранилось: ' + er.message, true); }
    };
    document.getElementById('seOff').onclick = async () => { await api.skinSave(null); toast('Свой скин снят — будет обычный'); };
    syncTools();
  };
  window.skinModeration = { badText, nudeCheck };
})();
