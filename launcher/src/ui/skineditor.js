// Редактор скинов MogLauncher: рисуешь прямо на 3D-персонаже (или на развёртке), сразу видишь результат.
// В игре скин видят игроки с MogLauncher (передаётся как косметика). Политики и 18+ — запрещены.
(function () {
  let viewer, map, mg, img, g;
  let color = '#8b5cf6', tool = 'pen', size = 1, mirror = false, layer = 'base', down = false, last = null;
  const undo = [], redo = [], recent = [];
  const $ = (s) => document.querySelector(s);

  // ---------- модерация ----------
  const BAN = [
    'путин', 'putin', 'зеленск', 'zelensk', 'трамп', 'trump', 'байден', 'biden', 'обама', 'obama', 'лукашенк', 'lukashenk',
    'навальн', 'navaln', 'медведев', 'medvedev', 'шойгу', 'лавров', 'кадыров', 'kadyrov', 'пригожин', 'prigozhin', 'макрон', 'macron',
    'си цзинь', 'xi jinping', 'ким чен', 'kim jong', 'эрдоган', 'erdogan', 'нетаньяху', 'netanyahu', 'харрис', 'kamala', 'сталин', 'stalin',
    'ленин', 'lenin', 'гитлер', 'hitler', 'муссолини', 'mussolini', 'бандер', 'bandera', 'мао', 'чегевар', 'политик', 'politic', 'президент', 'president',
    'нацист', 'nazi', 'свастик', 'swastika', 'ss-', 'zov', 'зов ', 'игил', 'isis', 'хамас', 'hamas', 'талибан', 'taliban',
    'секс', 'sex', 'порн', 'porn', 'голая', 'голый', 'голые', 'naked', 'nude', 'нюд', 'xxx', 'хентай', 'hentai', 'эротик', 'erotic', 'сиськ',
    'boob', 'tits', 'член', 'penis', 'dick', 'вагин', 'vagina', 'pussy', 'бикини', 'bikini', 'стриптиз', 'strip', 'onlyfans', 'nsfw', 'r34', '18+', 'fetish', 'фетиш'
  ];
  const norm = (s) => String(s || '').toLowerCase().replace(/ё/g, 'е').replace(/[0]/g, 'о').replace(/[3]/g, 'з').replace(/[1!|]/g, 'и');
  function badText(s) { const t = norm(s); return BAN.find((w) => t.includes(w)); }
  function isSkinTone(r, gg, b) { return r > 95 && gg > 40 && b > 20 && r > gg && r > b && r - Math.min(gg, b) > 15 && Math.abs(r - gg) > 12; }
  function nudeCheck(data) {
    const px = (x, y) => { const i = (y * 64 + x) * 4; return [data[i], data[i + 1], data[i + 2], data[i + 3]]; };
    const regions = [[20, 20, 8, 12], [4, 20, 4, 12], [20, 52, 4, 12], [32, 20, 8, 12]];
    let skin = 0, total = 0;
    for (const [x0, y0, w, h] of regions) for (let y = y0; y < y0 + h; y++) for (let x = x0; x < x0 + w; x++) {
      const [r, gg, b, a] = px(x, y); if (a < 128) continue;
      const [, , , oa] = px(x, y + 16 <= 63 ? y + 16 : y);
      total++; if (isSkinTone(r, gg, b) && oa < 128) skin++;
    }
    return total > 0 && skin / total > 0.8;
  }

  // ---------- шаблоны (без дыр: базовый слой всегда закрашен) ----------
  // развёртка коробки: u,v — левый верх, w,h,d — ширина/высота/глубина части
  function box(c, u, v, w, h, d, side, top, bottom) {
    c.fillStyle = top || side; c.fillRect(u + d, v, w, d);
    c.fillStyle = bottom || side; c.fillRect(u + d + w, v, w, d);
    c.fillStyle = side; c.fillRect(u, v + d, d * 2 + w * 2, h);
  }
  function rows(c, u, v, w, h, d, y0, n, col) { c.fillStyle = col; c.fillRect(u, v + d + y0, d * 2 + w * 2, n); }
  function makeTemplate(t) {
    const c = document.createElement('canvas'); c.width = c.height = 64; const x = c.getContext('2d');
    const P = {
      mog: { skin: '#c8956d', hair: '#2b1a10', eye: '#7c3aed', shirt: '#6d28d9', shirt2: '#8b5cf6', pants: '#1e1b4b', shoes: '#111827' },
      hoodie: { skin: '#e0ac69', hair: '#4a2c17', eye: '#2563eb', shirt: '#111827', shirt2: '#374151', pants: '#3f3f46', shoes: '#f4f4f5' },
      red: { skin: '#f1c27d', hair: '#7c2d12', eye: '#16a34a', shirt: '#b91c1c', shirt2: '#ef4444', pants: '#1f2937', shoes: '#78350f' },
      blank: { skin: '#c8956d', hair: '#c8956d', eye: '#c8956d', shirt: '#9ca3af', shirt2: '#9ca3af', pants: '#6b7280', shoes: '#6b7280' },
      ninja: { skin: '#e0ac69', hair: '#111111', eye: '#dc2626', shirt: '#18181b', shirt2: '#dc2626', pants: '#18181b', shoes: '#0a0a0a' },
      knight: { skin: '#c8956d', hair: '#3b2416', eye: '#1d4ed8', shirt: '#9ca3af', shirt2: '#facc15', pants: '#6b7280', shoes: '#374151' },
      robot: { skin: '#94a3b8', hair: '#64748b', eye: '#22d3ee', shirt: '#475569', shirt2: '#22d3ee', pants: '#334155', shoes: '#1e293b' },
      astro: { skin: '#f1c27d', hair: '#e5e7eb', eye: '#0ea5e9', shirt: '#f8fafc', shirt2: '#f97316', pants: '#e2e8f0', shoes: '#94a3b8' },
      pirate: { skin: '#d6a77a', hair: '#1f2937', eye: '#111827', shirt: '#f5f5f4', shirt2: '#b91c1c', pants: '#1e3a8a', shoes: '#451a03' },
      gamer: { skin: '#e0ac69', hair: '#7c3aed', eye: '#10b981', shirt: '#0f172a', shirt2: '#22c55e', pants: '#1e293b', shoes: '#e11d48' },
      zombie: { skin: '#4d7c0f', hair: '#365314', eye: '#111111', shirt: '#0e7490', shirt2: '#155e75', pants: '#3730a3', shoes: '#1e1b4b' },
      king: { skin: '#c8956d', hair: '#78350f', eye: '#7c3aed', shirt: '#7e22ce', shirt2: '#fde047', pants: '#3b0764', shoes: '#1e1b4b' }
    }[t] || {};
    // голова
    box(x, 0, 0, 8, 8, 8, P.skin, P.hair, P.skin);
    rows(x, 0, 0, 8, 8, 8, 0, 2, P.hair);
    x.fillStyle = P.hair; x.fillRect(24, 8, 8, 6); // затылок
    if (t !== 'blank') {
      x.fillStyle = '#ffffff'; x.fillRect(9, 12, 2, 1); x.fillRect(13, 12, 2, 1);
      x.fillStyle = P.eye; x.fillRect(10, 12, 1, 1); x.fillRect(13, 12, 1, 1);
      x.fillStyle = '#7a4a2e'; x.fillRect(11, 14, 2, 1);
    }
    // тело и руки
    box(x, 16, 16, 8, 12, 4, P.shirt);
    x.fillStyle = P.shirt2; x.fillRect(20, 20, 8, 1); x.fillRect(23, 21, 2, 4);
    box(x, 40, 16, 4, 12, 4, P.skin); rows(x, 40, 16, 4, 12, 4, 0, 5, P.shirt); x.fillStyle = P.shirt; x.fillRect(44, 16, 4, 4);
    box(x, 32, 48, 4, 12, 4, P.skin); rows(x, 32, 48, 4, 12, 4, 0, 5, P.shirt); x.fillStyle = P.shirt; x.fillRect(36, 48, 4, 4);
    // ноги
    box(x, 0, 16, 4, 12, 4, P.pants, P.pants, P.shoes); rows(x, 0, 16, 4, 12, 4, 9, 3, P.shoes);
    box(x, 16, 48, 4, 12, 4, P.pants, P.pants, P.shoes); rows(x, 16, 48, 4, 12, 4, 9, 3, P.shoes);
    // детали второго слоя для готовых скинов
    const hat = (col) => { x.fillStyle = col; x.fillRect(40, 0, 16, 8); x.fillRect(32, 8, 32, 3); };
    if (t === 'ninja') { x.fillStyle = '#18181b'; x.fillRect(32, 8, 32, 8); x.fillRect(40, 0, 16, 8); x.clearRect(41, 11, 6, 2); x.fillStyle = '#dc2626'; x.fillRect(32, 9, 32, 1); }
    if (t === 'knight') { x.fillStyle = '#9ca3af'; x.fillRect(32, 8, 32, 8); x.fillRect(40, 0, 16, 8); x.clearRect(41, 12, 6, 1); x.fillStyle = '#facc15'; x.fillRect(43, 8, 2, 8); x.fillStyle = '#d1d5db'; x.fillRect(20, 36, 8, 12); x.fillStyle = '#facc15'; x.fillRect(23, 38, 2, 8); x.fillRect(21, 40, 6, 2); }
    if (t === 'robot') { x.fillStyle = '#22d3ee'; x.fillRect(9, 11, 6, 2); x.fillStyle = '#0f172a'; x.fillRect(10, 14, 4, 1); x.fillStyle = '#64748b'; x.fillRect(19, 21, 10, 1); x.fillRect(22, 24, 4, 4); x.fillStyle = '#22d3ee'; x.fillRect(23, 25, 2, 2); }
    if (t === 'astro') { x.fillStyle = '#f8fafc'; x.fillRect(32, 8, 32, 8); x.fillRect(40, 0, 16, 8); x.fillStyle = 'rgba(14,165,233,.55)'; x.fillRect(41, 9, 6, 5); x.fillStyle = '#f97316'; x.fillRect(20, 36, 3, 3); }
    if (t === 'pirate') { hat('#111827'); x.fillStyle = '#facc15'; x.fillRect(43, 8, 2, 2); x.fillStyle = '#111827'; x.fillRect(9, 11, 3, 3); x.fillStyle = '#b91c1c'; x.fillRect(20, 20, 8, 2); }
    if (t === 'gamer') { x.fillStyle = '#111827'; x.fillRect(32, 10, 8, 4); x.fillRect(48, 10, 8, 4); x.fillRect(40, 0, 8, 2); x.fillStyle = '#22c55e'; x.fillRect(33, 11, 2, 2); x.fillRect(53, 11, 2, 2); x.fillStyle = '#22c55e'; x.fillRect(21, 22, 6, 3); }
    if (t === 'zombie') { x.fillStyle = '#365314'; x.fillRect(9, 15, 2, 1); x.fillRect(13, 9, 2, 1); x.fillStyle = '#7f1d1d'; x.fillRect(11, 14, 3, 1); }
    if (t === 'king') { x.fillStyle = '#fde047'; x.fillRect(40, 0, 8, 8); x.fillRect(32, 8, 32, 2); x.fillRect(40, 6, 1, 1); for (let i = 0; i < 32; i += 3) x.fillRect(32 + i, 7, 1, 1); x.fillStyle = '#ef4444'; x.fillRect(43, 8, 2, 1); x.fillStyle = '#fde047'; x.fillRect(16, 32, 24, 1); }
    if (t === 'hoodie') { // капюшон и шнурки — во втором слое
      x.fillStyle = '#111827'; x.fillRect(40, 0, 8, 8); x.fillRect(32, 8, 8, 8); x.fillRect(48, 8, 8, 8); x.fillRect(56, 8, 8, 8);
      x.fillRect(40, 8, 8, 1); x.fillRect(40, 9, 1, 7); x.fillRect(47, 9, 1, 7);
      x.fillStyle = '#e5e7eb'; x.fillRect(22, 21, 1, 3); x.fillRect(25, 21, 1, 3);
    }
    return c;
  }

  // ---------- части (для заливки и скрытия) ----------
  const BASE = [[0, 0, 32, 16], [16, 16, 24, 16], [40, 16, 16, 16], [0, 16, 16, 16], [32, 48, 16, 16], [16, 48, 16, 16]];
  const OVER = [[32, 0, 32, 16], [16, 32, 24, 16], [40, 32, 16, 16], [0, 32, 16, 16], [48, 48, 16, 16], [0, 48, 16, 16]];
  const inRects = (x, y, R) => R.some(([a, b, w, h]) => x >= a && y >= b && x < a + w && y < b + h);

  // ---------- рисование ----------
  function snapshot() { undo.push(g.getImageData(0, 0, 64, 64)); if (undo.length > 80) undo.shift(); redo.length = 0; }
  function rgba(h) { const n = parseInt(h.slice(1), 16); return [(n >> 16) & 255, (n >> 8) & 255, n & 255]; }
  function hex(r, gg, b) { return '#' + [r, gg, b].map((v) => Math.max(0, Math.min(255, Math.round(v))).toString(16).padStart(2, '0')).join(''); }
  function setPx(x, y, faceRect) {
    if (x < 0 || y < 0 || x > 63 || y > 63) return;
    if (faceRect && !(x >= faceRect[0] && y >= faceRect[1] && x < faceRect[0] + faceRect[2] && y < faceRect[1] + faceRect[3])) return;
    const d = g.getImageData(x, y, 1, 1).data;
    if (tool === 'eraser') { if (inRects(x, y, OVER)) g.clearRect(x, y, 1, 1); else { g.fillStyle = '#c8956d'; g.fillRect(x, y, 1, 1); } return; }
    if (tool === 'dark' || tool === 'light') { if (!d[3]) return; const k = tool === 'dark' ? 0.86 : 1.14; g.fillStyle = hex(d[0] * k, d[1] * k, d[2] * k); g.fillRect(x, y, 1, 1); return; }
    if (tool === 'noise') { const [r, gg, b] = rgba(color), k = 0.88 + Math.random() * 0.24; g.fillStyle = hex(r * k, gg * k, b * k); g.fillRect(x, y, 1, 1); return; }
    g.fillStyle = color; g.fillRect(x, y, 1, 1);
  }
  function stamp(x, y, rect) { const o = Math.floor((size - 1) / 2); for (let j = 0; j < size; j++) for (let i = 0; i < size; i++) setPx(x - o + i, y - o + j, rect); }
  function fill(x, y, rect) {
    const id = g.getImageData(0, 0, 64, 64), d = id.data, i0 = (y * 64 + x) * 4;
    const t = [d[i0], d[i0 + 1], d[i0 + 2], d[i0 + 3]], c = rgba(color);
    if (t[0] === c[0] && t[1] === c[1] && t[2] === c[2] && t[3] === 255) return;
    const [rx, ry, rw, rh] = rect || [0, 0, 64, 64], st = [[x, y]];
    while (st.length) {
      const [px, py] = st.pop(); if (px < rx || py < ry || px >= rx + rw || py >= ry + rh) continue;
      const i = (py * 64 + px) * 4; if (d[i] !== t[0] || d[i + 1] !== t[1] || d[i + 2] !== t[2] || d[i + 3] !== t[3]) continue;
      d[i] = c[0]; d[i + 1] = c[1]; d[i + 2] = c[2]; d[i + 3] = 255;
      st.push([px + 1, py], [px - 1, py], [px, py + 1], [px, py - 1]);
    }
    g.putImageData(id, 0, 0);
  }
  function apply(hit, first) {
    if (!hit) return;
    const { x, y, rect } = hit;
    if (tool === 'pick') {
      const d = g.getImageData(x, y, 1, 1).data;
      if (d[3]) { setColor(hex(d[0], d[1], d[2])); setTool('pen'); }
      return;
    }
    if (tool === 'fill') { if (first) fill(x, y, rect); }
    else stamp(x, y, rect);
  }
  function setColor(c) {
    color = c; $('#seColor').value = c;
    const i = recent.indexOf(c); if (i >= 0) recent.splice(i, 1); recent.unshift(c); if (recent.length > 10) recent.pop();
    $('#seRecent').innerHTML = recent.map((r) => `<button data-secol="${r}" style="background:${r}"></button>`).join('');
    $('#seRecent').querySelectorAll('button').forEach((b) => (b.onclick = () => { setColor(b.dataset.secol); if (tool === 'pick' || tool === 'eraser') setTool('pen'); }));
  }
  function setTool(t) { tool = t; document.querySelectorAll('[data-setool]').forEach((b) => b.classList.toggle('on', b.dataset.setool === t)); }

  // ---------- показ ----------
  let hover = null;
  function refresh() {
    // 3D: рисуем прямо в текстуру персонажа — без пересоздания, быстро
    if (viewer && viewer.skinCanvas) {
      const c = viewer.skinCanvas.getContext('2d');
      c.clearRect(0, 0, 64, 64); c.drawImage(img, 0, 0);
      if (hover) { c.fillStyle = 'rgba(255,255,255,.55)'; for (const h of hover) c.fillRect(h.x - Math.floor((size - 1) / 2), h.y - Math.floor((size - 1) / 2), size, size); }
      if (viewer.skinTexture) viewer.skinTexture.needsUpdate = true;
    }
    // 2D развёртка
    const S = map.width / 64;
    mg.imageSmoothingEnabled = false;
    mg.fillStyle = '#1b1826'; mg.fillRect(0, 0, map.width, map.height);
    for (let y = 0; y < 64; y += 2) for (let x = (y / 2) % 2 * 2; x < 64; x += 4) { mg.fillStyle = '#211d2e'; mg.fillRect(x * S, y * S, 2 * S, 2 * S); }
    mg.drawImage(img, 0, 0, map.width, map.height);
    mg.strokeStyle = 'rgba(167,139,250,.35)'; mg.lineWidth = 1;
    for (const [x, y, w, h] of (layer === 'base' ? BASE : OVER)) mg.strokeRect(x * S + 0.5, y * S + 0.5, w * S - 1, h * S - 1);
    if (hover) { mg.strokeStyle = '#fff'; for (const h of hover) mg.strokeRect((h.x - Math.floor((size - 1) / 2)) * S + 0.5, (h.y - Math.floor((size - 1) / 2)) * S + 0.5, size * S - 1, size * S - 1); }
  }

  // ---------- попадание мышкой по 3D-модели (свой raycast — без three.js снаружи) ----------
  function mul4(m, x, y, z, w) { return [m[0] * x + m[4] * y + m[8] * z + m[12] * w, m[1] * x + m[5] * y + m[9] * z + m[13] * w, m[2] * x + m[6] * y + m[10] * z + m[14] * w, m[3] * x + m[7] * y + m[11] * z + m[15] * w]; }
  function rayFrom(e) {
    const cv = viewer.canvas, r = cv.getBoundingClientRect();
    const nx = ((e.clientX - r.left) / r.width) * 2 - 1, ny = -(((e.clientY - r.top) / r.height) * 2 - 1);
    const cam = viewer.camera; cam.updateMatrixWorld();
    const inv = cam.projectionMatrixInverse.elements, w = cam.matrixWorld.elements;
    let p = mul4(inv, nx, ny, 0.5, 1); p = [p[0] / p[3], p[1] / p[3], p[2] / p[3]];
    const q = mul4(w, p[0], p[1], p[2], 1);
    const o = [w[12], w[13], w[14]], d = [q[0] - o[0], q[1] - o[1], q[2] - o[2]], l = Math.hypot(...d);
    return { o, d: [d[0] / l, d[1] / l, d[2] / l] };
  }
  const sub = (a, b) => [a[0] - b[0], a[1] - b[1], a[2] - b[2]];
  const cross = (a, b) => [a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]];
  const dot = (a, b) => a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
  function meshes() {
    const out = [];
    for (const part of viewer.playerObject.skin.getBodyParts()) {
      if (!part.visible) continue;
      const lay = layer === 'base' ? part.innerLayer : part.outerLayer;
      lay.traverse((m) => { if (m.isMesh && m.geometry && m.geometry.attributes.uv) out.push(m); });
    }
    return out;
  }
  function hitTest(ray) {
    viewer.playerObject.updateMatrixWorld(true);
    let best = null;
    for (const m of meshes()) {
      const pos = m.geometry.attributes.position.array, uv = m.geometry.attributes.uv.array, idx = m.geometry.index ? m.geometry.index.array : null;
      const W = m.matrixWorld.elements, n = idx ? idx.length : pos.length / 3;
      const V = (i) => { const v = mul4(W, pos[i * 3], pos[i * 3 + 1], pos[i * 3 + 2], 1); return [v[0], v[1], v[2]]; };
      for (let t = 0; t < n; t += 3) {
        const i0 = idx ? idx[t] : t, i1 = idx ? idx[t + 1] : t + 1, i2 = idx ? idx[t + 2] : t + 2;
        const a = V(i0), b = V(i1), c = V(i2), e1 = sub(b, a), e2 = sub(c, a), h = cross(ray.d, e2), det = dot(e1, h);
        if (det < 1e-9) continue; // только лицевые стороны
        const f = 1 / det, s = sub(ray.o, a), u = f * dot(s, h); if (u < 0 || u > 1) continue;
        const q = cross(s, e1), v = f * dot(ray.d, q); if (v < 0 || u + v > 1) continue;
        const dist = f * dot(e2, q); if (dist <= 0 || (best && dist >= best.dist)) continue;
        const U = (1 - u - v) * uv[i0 * 2] + u * uv[i1 * 2] + v * uv[i2 * 2];
        const Vv = (1 - u - v) * uv[i0 * 2 + 1] + u * uv[i1 * 2 + 1] + v * uv[i2 * 2 + 1];
        // прямоугольник грани — чтобы заливка не вылезала на соседние стороны
        const q0 = Math.floor(t / 6) * 6, us = [], vs = [];
        for (let k = q0; k < q0 + 6 && k < n; k++) { const ii = idx ? idx[k] : k; us.push(uv[ii * 2]); vs.push(uv[ii * 2 + 1]); }
        const rx = Math.round(Math.min(...us) * 64), rx2 = Math.round(Math.max(...us) * 64), ry = Math.round((1 - Math.max(...vs)) * 64), ry2 = Math.round((1 - Math.min(...vs)) * 64);
        best = { dist, x: Math.min(63, Math.floor(U * 64)), y: Math.min(63, Math.floor((1 - Vv) * 64)), rect: [rx, ry, rx2 - rx, ry2 - ry] };
      }
    }
    return best;
  }
  function hits(e) {
    const ray = rayFrom(e), h = hitTest(ray);
    if (!h) return null;
    const out = [h];
    if (mirror) { // зеркально: отражаем луч относительно середины персонажа
      const m = hitTest({ o: [-ray.o[0], ray.o[1], ray.o[2]], d: [-ray.d[0], ray.d[1], ray.d[2]] });
      if (m && (m.x !== h.x || m.y !== h.y)) out.push(m);
    }
    return out;
  }

  function loadFrom(src) {
    return new Promise((res) => {
      const im = new Image();
      im.onload = () => { g.clearRect(0, 0, 64, 64); g.drawImage(im, 0, 0, 64, im.height === 32 ? 32 : 64); res(true); refresh(); };
      im.onerror = () => res(false);
      im.src = src;
    });
  }
  function fromTemplate(t) { snapshot(); g.clearRect(0, 0, 64, 64); g.drawImage(makeTemplate(t), 0, 0); refresh(); }
  function pushUndo() { const h = undo.pop(); if (h) { redo.push(g.getImageData(0, 0, 64, 64)); g.putImageData(h, 0, 0); refresh(); } }
  function pushRedo() { const h = redo.pop(); if (h) { undo.push(g.getImageData(0, 0, 64, 64)); g.putImageData(h, 0, 0); refresh(); } }

  // превью спереди для галереи
  function front(c) {
    const o = document.createElement('canvas'); o.width = 16; o.height = 32; const x = o.getContext('2d');
    const cp = (sx, sy, w, h, dx, dy) => x.drawImage(c, sx, sy, w, h, dx, dy, w, h);
    cp(8, 8, 8, 8, 4, 0); cp(40, 8, 8, 8, 4, 0); cp(20, 20, 8, 12, 4, 8); cp(20, 36, 8, 12, 4, 8);
    cp(44, 20, 4, 12, 0, 8); cp(36, 52, 4, 12, 12, 8); cp(4, 20, 4, 12, 4, 20); cp(20, 52, 4, 12, 8, 20);
    return o.toDataURL();
  }
  const GALLERY = [['mog', 'Мог'], ['king', 'Король'], ['ninja', 'Ниндзя'], ['knight', 'Рыцарь'], ['robot', 'Робот'], ['astro', 'Космонавт'], ['pirate', 'Пират'], ['gamer', 'Геймер'], ['zombie', 'Зомби'], ['hoodie', 'Худи'], ['red', 'Красный'], ['blank', 'Чистый']];

  window.initSkinEditor = async function () {
    if (viewer) { viewer.renderPaused = false; return; }
    map = $('#seCanvas'); map.width = map.height = 384; mg = map.getContext('2d');
    img = document.createElement('canvas'); img.width = img.height = 64;
    g = img.getContext('2d', { willReadFrequently: true });
    const cv3 = $('#se3d'), box3 = cv3.parentElement;
    viewer = new skinview3d.SkinViewer({ canvas: cv3, width: box3.clientWidth || 520, height: box3.clientHeight || 560 });
    viewer.fov = 40; viewer.zoom = 0.7; viewer.animation = null;
    const angle = () => { const p = viewer.camera.position, r = Math.hypot(p.x, p.z); p.x = r * Math.sin(0.45); p.z = r * Math.cos(0.45); p.y += 6; viewer.controls.update(); viewer.controls.saveState(); };
    angle();
    viewer.controls.mouseButtons = { LEFT: null, MIDDLE: 1, RIGHT: 0 }; // ЛКМ рисует, ПКМ крутит, колесо — зум
    viewer.controls.enablePan = false; viewer.controls.enableZoom = true;
    window.addEventListener('resize', () => { if (box3.clientWidth) viewer.setSize(box3.clientWidth, box3.clientHeight); });
    // первая загрузка создаёт текстуру; дальше рисуем прямо в неё
    await viewer.loadSkin(makeTemplate('mog'));
    const saved = await api.skinGet().catch(() => null);
    if (saved && saved.png) { await loadFrom(saved.png); $('#seName').value = saved.name || ''; }
    else { g.drawImage(makeTemplate('mog'), 0, 0); refresh(); }

    cv3.addEventListener('contextmenu', (e) => e.preventDefault());
    cv3.addEventListener('pointerdown', (e) => { if (e.button !== 0) return; const h = hits(e); if (!h) return; down = true; snapshot(); h.forEach((x, i) => apply(x, true)); last = h; refresh(); });
    cv3.addEventListener('pointermove', (e) => {
      const h = hits(e); hover = h && tool !== 'fill' && tool !== 'pick' ? h : null;
      if (down && h && (tool === 'pen' || tool === 'eraser' || tool === 'dark' || tool === 'light' || tool === 'noise')) {
        if (!last || last[0].x !== h[0].x || last[0].y !== h[0].y) { h.forEach((x) => apply(x, false)); last = h; }
      }
      refresh();
    });
    cv3.addEventListener('pointerleave', () => { hover = null; refresh(); });
    window.addEventListener('pointerup', () => { down = false; last = null; });
    // развёртка тоже рисуемая
    const at2 = (e) => { const r = map.getBoundingClientRect(); const x = Math.floor((e.clientX - r.left) / (r.width / 64)), y = Math.floor((e.clientY - r.top) / (r.height / 64)); return { x, y, rect: null }; };
    map.onpointerdown = (e) => { down = true; snapshot(); apply(at2(e), true); refresh(); };
    map.onpointermove = (e) => { const h = at2(e); hover = [h]; if (down && tool !== 'fill' && tool !== 'pick') apply(h, false); refresh(); };
    map.onpointerleave = () => { hover = null; refresh(); };

    document.querySelectorAll('[data-setool]').forEach((b) => (b.onclick = () => setTool(b.dataset.setool)));
    document.querySelectorAll('[data-sesize]').forEach((b) => (b.onclick = () => { size = +b.dataset.sesize; document.querySelectorAll('[data-sesize]').forEach((x) => x.classList.toggle('on', x === b)); }));
    document.querySelectorAll('[data-selayer]').forEach((b) => (b.onclick = () => {
      layer = b.dataset.selayer; document.querySelectorAll('[data-selayer]').forEach((x) => x.classList.toggle('on', x === b));
      viewer.playerObject.skin.setOuterLayerVisible(layer === 'over' || $('#seShowOver').checked); refresh();
    }));
    $('#seShowOver').onchange = (e) => { viewer.playerObject.skin.setOuterLayerVisible(e.target.checked || layer === 'over'); };
    document.querySelectorAll('[data-separt]').forEach((b) => (b.onclick = () => {
      b.classList.toggle('off'); const on = !b.classList.contains('off'), s = viewer.playerObject.skin;
      ({ head: [s.head], body: [s.body], arms: [s.leftArm, s.rightArm], legs: [s.leftLeg, s.rightLeg] })[b.dataset.separt].forEach((p) => (p.visible = on));
    }));
    $('#seMirror').onclick = (e) => { mirror = !mirror; e.currentTarget.classList.toggle('on', mirror); };
    $('#seColor').oninput = (e) => (color = e.target.value);
    $('#seColor').onchange = (e) => setColor(e.target.value);
    document.querySelectorAll('.se-pal [data-secol]').forEach((b) => (b.onclick = () => { setColor(b.dataset.secol); if (tool === 'pick' || tool === 'eraser') setTool('pen'); }));
    $('#seGallery').innerHTML = GALLERY.map(([id, n]) => `<button data-setpl="${id}" title="${n}"><img src="${front(makeTemplate(id))}" alt=""><span>${n}</span></button>`).join('');
    document.querySelectorAll('[data-setpl]').forEach((b) => (b.onclick = () => fromTemplate(b.dataset.setpl)));
    $('#seUndo').onclick = pushUndo; $('#seRedo').onclick = pushRedo;
    $('#seView').onclick = () => { viewer.controls.reset(); };
    window.addEventListener('keydown', (e) => {
      if (!document.getElementById('page-skineditor').classList.contains('active') || e.target.tagName === 'INPUT') return;
      if (e.ctrlKey && e.code === 'KeyZ') { e.preventDefault(); pushUndo(); }
      else if (e.ctrlKey && e.code === 'KeyY') { e.preventDefault(); pushRedo(); }
      else if (!e.ctrlKey) { const k = { KeyB: 'pen', KeyE: 'eraser', KeyG: 'fill', KeyI: 'pick', KeyD: 'dark', KeyL: 'light', KeyN: 'noise' }[e.code]; if (k) setTool(k); }
    });
    $('#seImport').onchange = async (e) => {
      const f = e.target.files[0]; if (!f) return;
      if (badText(f.name)) { toast('Этот файл нельзя: политики и 18+ запрещены', true); e.target.value = ''; return; }
      snapshot(); const ok = await loadFrom(URL.createObjectURL(f));
      if (!ok) toast('Нужен PNG-скин 64×64', true);
      else if (nudeCheck(g.getImageData(0, 0, 64, 64).data)) { pushUndo(); toast('Скин без одежды запрещён (18+)', true); }
      e.target.value = '';
    };
    $('#seExport').onclick = () => { const a = document.createElement('a'); a.href = img.toDataURL('image/png'); a.download = ($('#seName').value || 'mog-skin') + '.png'; a.click(); };
    $('#seSave').onclick = async () => {
      const name = $('#seName').value.trim();
      if (badText(name)) return toast('Название запрещено: политики, нацистская символика и 18+ нельзя.', true);
      // базовый слой без дыр — иначе в игре будут прозрачные места
      const d = g.getImageData(0, 0, 64, 64).data; let holes = 0;
      for (let y = 0; y < 64; y++) for (let x = 0; x < 64; x++) if (inRects(x, y, BASE) && d[(y * 64 + x) * 4 + 3] < 255) holes++;
      if (holes > 64) return toast('На теле есть пустые (прозрачные) места — закрась их или выбери шаблон', true);
      if (nudeCheck(d)) return toast('Скин без одежды запрещён (18+). Нарисуй одежду на туловище и ногах.', true);
      try {
        const r = await api.skinSave({ name, png: img.toDataURL('image/png'), rgba: Array.from(d) });
        toast(r && r.blocked ? r.blocked : 'Скин надет ✅ Перезайди на сервер — увидишь его в F5', !!(r && r.blocked));
        if (!(r && r.blocked) && window.skinViewer) window.skinViewer.loadSkin(img.toDataURL('image/png'));
      } catch (er) { toast('Не сохранилось: ' + er.message, true); }
    };
    $('#seOff').onclick = async () => { await api.skinSave(null); toast('Свой скин снят — будет обычный'); };
    setTool('pen'); setColor(color);
  };
  window.pauseSkinEditor = (p) => { if (viewer) viewer.renderPaused = p; };
  window.skinModeration = { badText, nudeCheck };
})();
