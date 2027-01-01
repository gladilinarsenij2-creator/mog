// Генератор пиксель-арта: блоки, корона, логотип, фон и сцена баннера. Всё рисуется кодом — без картинок.
const Pixel = (() => {
  // детерминированный рандом — картинка одинаковая при каждом запуске
  function rng(seed) { let s = seed >>> 0; return () => ((s = (s * 1664525 + 1013904223) >>> 0) / 4294967296); }
  const mk = (w, h) => { const c = document.createElement('canvas'); c.width = w; c.height = h; const x = c.getContext('2d'); x.imageSmoothingEnabled = false; return [c, x]; };
  const pick = (r, arr) => arr[Math.floor(r() * arr.length)];

  // ---------- текстуры 16x16 ----------
  function tex(fn, seed = 1) {
    const [c, x] = mk(16, 16); const r = rng(seed);
    for (let y = 0; y < 16; y++) for (let i = 0; i < 16; i++) { x.fillStyle = fn(i, y, r); x.fillRect(i, y, 1, 1); }
    return c;
  }
  const G = ['#5fb33a', '#6cc644', '#4e9a2d', '#79d24f', '#58a836'];
  const D = ['#8b5a2b', '#7a4e25', '#9b6a3a', '#6b4220', '#86562a'];
  const T = {
    grassTop: (s) => tex((i, y, r) => pick(r, G), s),
    grassSide: (s) => { const h = []; const r0 = rng(s + 9); for (let i = 0; i < 16; i++) h.push(2 + Math.floor(r0() * 3)); return tex((i, y, r) => (y < h[i] ? pick(r, G) : pick(r, D)), s); },
    dirt: (s) => tex((i, y, r) => pick(r, D), s),
    amethyst: (s) => tex((i, y, r) => pick(r, ['#9d5cf5', '#8b3ff0', '#b07cff', '#7a2fe0', '#c49bff']), s),
    obsidian: (s) => tex((i, y, r) => pick(r, ['#1b1030', '#24143f', '#140b26', '#2f1a52', '#3b2266']), s),
    leaves: (s) => tex((i, y, r) => pick(r, ['#6d28d9', '#7c3aed', '#5b21b6', '#8b5cf6', '#4c1d95']), s),
    log: (s) => tex((i, y, r) => (i % 4 === 0 ? '#3b2412' : pick(r, ['#5a3a1c', '#664222', '#4e3218'])), s),
    stone: (s) => tex((i, y, r) => pick(r, ['#3a2f55', '#463a66', '#2f2647', '#524477']), s),
    window: (s) => tex((i, y, r) => ((i > 4 && i < 11 && y > 3 && y < 12) ? pick(r, ['#ffcf4a', '#ffb627', '#ffe28a']) : pick(r, ['#2a1d45', '#33245a', '#241838'])), s),
    chestFront: () => tex((i, y, r) => {
      if (i === 0 || i === 15 || y === 0 || y === 15) return '#3d2410';
      if (y === 6) return '#3d2410';
      if (i >= 7 && i <= 8 && y >= 5 && y <= 8) return y === 5 ? '#e5e5e5' : '#bdbdbd';
      return pick(r, ['#c8862e', '#b97a25', '#d6953a', '#a86d1f']);
    }, 3),
    chestTop: () => tex((i, y, r) => (i === 0 || i === 15 || y === 0 || y === 15) ? '#3d2410' : pick(r, ['#c8862e', '#b97a25', '#d6953a']), 4)
  };

  // ---------- изометрический куб ----------
  function drawCube(ctx, cx, top, w, top16, left16, right16) {
    const s = w / 32;
    const face = (img, a, b, c, d, e, f, shade) => {
      ctx.save(); ctx.setTransform(a, b, c, d, e, f); ctx.imageSmoothingEnabled = false;
      ctx.drawImage(img, 0, 0);
      if (shade) { ctx.fillStyle = `rgba(10,0,30,${shade})`; ctx.fillRect(0, 0, 16, 16); }
      ctx.restore();
    };
    face(top16, s, s / 2, -s, s / 2, cx, top, 0);
    face(left16, s, s / 2, 0, s * 1.15, cx - 16 * s, top + 8 * s, 0.25);
    face(right16, s, -s / 2, 0, s * 1.15, cx, top + 16 * s, 0.45);
  }
  // гладкая иконка-кубик (без пикселей): три грани с градиентом и бликом
  function blockIcon(kind, size = 128) {
    const c = document.createElement('canvas'); c.width = c.height = size; const x = c.getContext('2d');
    const pal = {
      grass: ['#86efac', '#22c55e', '#a16207', '#78350f'],
      crystal: ['#d8b4fe', '#a855f7', '#7c3aed', '#4c1d95'],
      chest: ['#fcd34d', '#d97706', '#b45309', '#78350f'],
      obsidian: ['#6d28d9', '#3b0764', '#2e1065', '#1e0a3c']
    }[kind] || ['#d8b4fe', '#a855f7', '#7c3aed', '#4c1d95'];
    const s = size, cx = s / 2, t = s * 0.1, h = s * 0.24, w = s * 0.4, b = s * 0.9, m = t + h;
    const face = (pts, g1, g2, x1, y1, x2, y2) => { const g = x.createLinearGradient(x1, y1, x2, y2); g.addColorStop(0, g1); g.addColorStop(1, g2); x.fillStyle = g; x.beginPath(); pts.forEach(([a, bb], k) => (k ? x.lineTo(a, bb) : x.moveTo(a, bb))); x.closePath(); x.fill(); };
    x.lineJoin = 'round';
    face([[cx, t], [cx + w, t + h / 1], [cx, m + h], [cx - w, t + h]], pal[0], pal[1], cx, t, cx, m + h);           // верх
    face([[cx - w, t + h], [cx, m + h], [cx, b], [cx - w, b - h]], pal[2], pal[3], cx - w, m, cx, b);            // лево
    face([[cx + w, t + h], [cx, m + h], [cx, b], [cx + w, b - h]], pal[1], pal[2], cx + w, m, cx, b);            // право
    if (kind === 'grass') face([[cx - w, t + h], [cx, m + h], [cx, m + h + s * 0.09], [cx - w, t + h + s * 0.09]], '#4ade80', '#16a34a', 0, m, 0, m + 10),
      face([[cx + w, t + h], [cx, m + h], [cx, m + h + s * 0.09], [cx + w, t + h + s * 0.09]], '#22c55e', '#15803d', 0, m, 0, m + 10);
    x.globalAlpha = 0.35; face([[cx, t + s * 0.04], [cx + w * 0.55, t + h * 0.55], [cx, t + h * 1.1], [cx - w * 0.55, t + h * 0.55]], '#ffffff', 'rgba(255,255,255,0)', cx, t, cx, m); x.globalAlpha = 1;
    return c.toDataURL();
  }


  // ---------- пиксельные спрайты по маске ----------
  function sprite(rows, palette, scale = 8) {
    const h = rows.length, w = rows[0].length;
    const [c, x] = mk(w * scale, h * scale);
    rows.forEach((row, y) => [...row].forEach((ch, i) => {
      if (palette[ch]) { x.fillStyle = palette[ch]; x.fillRect(i * scale, y * scale, scale, scale); }
    }));
    return c.toDataURL();
  }
  const CROWN = [
    '.......w.......',
    '......wpw......',
    '.w...wpPpw...w.',
    'wpw..pPPPp..wpw',
    '.pPw.pPPPp.wPp.',
    '.pPPwpPPPpwPPp.',
    '.pPPPPPPPPPPPp.',
    '.pPPPPyPyPPPPp.',
    '.ddddddddddddd.',
    '.dDDDDDDDDDDDd.'
  ];
  const crown = (scale) => sprite(CROWN, { w: '#f3e8ff', p: '#a855f7', P: '#c084fc', y: '#fde047', d: '#6d28d9', D: '#7c3aed' }, scale);

  const M = [
    '......w.w.w......',
    '.....wpwpwpw.....',
    '.....pPPPPPp.....',
    '.................',
    'dPPPd.......dPPPd',
    'dPPPPd.....dPPPPd',
    'dPPPPPd...dPPPPPd',
    'dPPPPPPd.dPPPPPPd',
    'dPPPdPPPdPPPdPPPd',
    'dPPPd.dPPPd.dPPPd',
    'dPPPd..dPd..dPPPd',
    'dPPPd...d...dPPPd',
    'dPPPd.......dPPPd',
    'dDDDd.......dDDDd'
  ];
  const logo = (scale = 7) => sprite(M, { w: '#f3e8ff', p: '#a855f7', P: '#b56cff', d: '#5b1fb8', D: '#3b0f80' }, scale);

  // ---------- сцена баннера: небо, луна, острова, замок ----------
  function hero(canvas, t = 0) {
    const W = canvas.width, H = canvas.height, x = canvas.getContext('2d');
    x.imageSmoothingEnabled = false;
    const g = x.createLinearGradient(0, 0, 0, H);
    g.addColorStop(0, '#12062e'); g.addColorStop(0.5, '#3b0f80'); g.addColorStop(1, '#1a0840');
    x.fillStyle = g; x.fillRect(0, 0, W, H);

    // звёзды (мерцают)
    const r = rng(42);
    for (let i = 0; i < 140; i++) {
      const sx = r() * W, sy = r() * H * 0.7, ph = r() * 6.28, sz = r() < 0.15 ? 4 : 2;
      x.globalAlpha = 0.4 + 0.6 * Math.abs(Math.sin(t / 900 + ph));
      x.fillStyle = r() < 0.3 ? '#e9d5ff' : '#fff'; x.fillRect(Math.round(sx), Math.round(sy), sz, sz);
    }
    x.globalAlpha = 1;

    // квадратная луна
    const mx = W * 0.8, my = H * 0.1, ms = Math.max(48, H * 0.17);
    x.shadowColor = '#e9d5ff'; x.shadowBlur = 50; x.fillStyle = '#f5f0ff'; x.fillRect(mx, my, ms, ms); x.shadowBlur = 0;
    x.fillStyle = '#ddd2f5'; const u = ms / 8;
    [[1, 1], [5, 2], [2, 5], [6, 6], [4, 4]].forEach(([a, b]) => x.fillRect(mx + a * u, my + b * u, u, u));

    // пиксельные облака
    const cloud = (cx, cy, w) => { x.fillStyle = 'rgba(196,155,255,0.18)'; x.fillRect(cx, cy, w, 14); x.fillRect(cx + w * 0.2, cy - 10, w * 0.5, 10); };
    const drift = (t / 60) % (W + 400);
    cloud((W * 0.1 + drift) % (W + 300) - 200, H * 0.25, 220); cloud((W * 0.55 + drift * 0.6) % (W + 300) - 200, H * 0.18, 160);

    // дальние горы
    x.fillStyle = '#2a0f5e';
    for (let i = 0; i < W; i += 16) { const h = H * 0.18 + Math.sin(i / 90) * 30 + Math.sin(i / 37) * 14; x.fillRect(i, H - h - H * 0.12, 16, h + H * 0.12); }
    x.fillStyle = '#1d0a45';
    for (let i = 0; i < W; i += 16) { const h = H * 0.1 + Math.sin(i / 60 + 2) * 20; x.fillRect(i, H - h, 16, h); }

    const bw = Math.max(26, H * 0.085);
    const tx = { gt: T.grassTop(11), gs: T.grassSide(12), lv: T.leaves(13), lg: T.log(14), st: T.stone(15), wn: T.window(16), ob: T.obsidian(17), am: T.amethyst(18) };
    const at = (cx, by, gx, gy, gz) => [cx + (gx - gy) * bw / 2, by + (gx + gy) * bw / 4 - gz * bw * 0.575];

    // летающий остров слева
    const bob = Math.sin(t / 1200) * 6;
    const island = (cx, by, n) => {
      const list = [];
      for (let gx = 0; gx < n; gx++) for (let gy = 0; gy < n; gy++) list.push([gx, gy, 0]);
      for (let gx = 1; gx < n - 1; gx++) for (let gy = 1; gy < n - 1; gy++) list.push([gx, gy, -1, 'd']);
      list.sort((a, b) => (a[0] + a[1]) - (b[0] + b[1]) || a[2] - b[2]);
      list.forEach(([gx, gy, gz, k]) => { const [px, py] = at(cx, by, gx, gy, gz); drawCube(x, px, py, bw, k ? tx.gs : tx.gt, tx.gs, tx.gs); });
    };
    island(W * 0.14, H * 0.6 + bob, 3);
    // дерево на острове
    [[0, 1], [0, 2]].forEach(([, z]) => { const [px, py] = at(W * 0.14, H * 0.6 + bob, 1, 1, z); drawCube(x, px, py, bw, tx.lg, tx.lg, tx.lg); });
    [[0, 1], [1, 0], [1, 1], [2, 1], [1, 2]].forEach(([a, b]) => { const [px, py] = at(W * 0.14, H * 0.6 + bob, a, b, 3); drawCube(x, px, py, bw, tx.lv, tx.lv, tx.lv); });
    { const [px, py] = at(W * 0.14, H * 0.6 + bob, 1, 1, 4); drawCube(x, px, py, bw, tx.lv, tx.lv, tx.lv); }

    // замок справа
    const cx = W * 0.83, by = H * 0.6 - bob;
    island(cx, by, 4);
    const towers = [[0, 0, 5], [3, 0, 4], [0, 3, 4], [3, 3, 6], [1, 1, 3], [2, 2, 3]];
    const blocks = [];
    towers.forEach(([gx, gy, h]) => { for (let z = 1; z <= h; z++) blocks.push([gx, gy, z, z === h ? 'top' : (z % 2 ? 'win' : 'st')]); });
    blocks.sort((a, b) => (a[0] + a[1]) - (b[0] + b[1]) || a[2] - b[2]);
    blocks.forEach(([gx, gy, gz, k]) => {
      const [px, py] = at(cx, by, gx, gy, gz);
      if (k === 'top') drawCube(x, px, py, bw, tx.am, tx.ob, tx.ob);
      else if (k === 'win') drawCube(x, px, py, bw, tx.st, tx.wn, tx.wn);
      else drawCube(x, px, py, bw, tx.st, tx.st, tx.st);
    });

    // светящиеся частицы
    const pr = rng(7);
    for (let i = 0; i < 40; i++) {
      const px = pr() * W, base = pr() * H, sp = 0.02 + pr() * 0.04;
      const py = (base - t * sp) % H; x.globalAlpha = 0.5 + pr() * 0.5;
      x.fillStyle = pr() < 0.5 ? '#c084fc' : '#e879f9'; x.fillRect(px, py < 0 ? py + H : py, 3, 3);
    }
    x.globalAlpha = 1;
    // виньетка
    const v = x.createRadialGradient(W / 2, H / 2, H * 0.3, W / 2, H / 2, W * 0.7);
    v.addColorStop(0, 'rgba(0,0,0,0)'); v.addColorStop(1, 'rgba(8,2,24,0.65)');
    x.fillStyle = v; x.fillRect(0, 0, W, H);
  }

  // ---------- закат для новости ----------
  function sunset(canvas) {
    const W = canvas.width, H = canvas.height, x = canvas.getContext('2d');
    const g = x.createLinearGradient(0, 0, 0, H);
    g.addColorStop(0, '#4c1d95'); g.addColorStop(0.5, '#f97316'); g.addColorStop(0.75, '#fbbf24'); g.addColorStop(1, '#0e7490');
    x.fillStyle = g; x.fillRect(0, 0, W, H);
    x.fillStyle = '#fde68a'; x.fillRect(W / 2 - 14, H * 0.48, 28, 28);
    const r = rng(5);
    for (let i = 0; i < W; i += 8) {
      const h = 20 + r() * 40; x.fillStyle = r() < 0.5 ? '#14532d' : '#166534';
      x.fillRect(i, H * 0.62 - h * 0.5, 8, h);
    }
    x.fillStyle = '#0e7490'; x.fillRect(0, H * 0.75, W, H);
    x.fillStyle = 'rgba(253,230,138,0.6)'; for (let i = 0; i < 6; i++) x.fillRect(W / 2 - 20 + r() * 40, H * 0.78 + i * 4, 10, 2);
  }

  // ---------- фон окна: плавающие кубы ----------
  function background(canvas) {
    const x = canvas.getContext('2d'); x.imageSmoothingEnabled = false;
    const tops = [T.amethyst(21), T.obsidian(22), T.amethyst(23)];
    const r = rng(99);
    const cubes = Array.from({ length: 16 }, () => ({ fx: r() < 0.5 ? r() * 0.22 : 0.78 + r() * 0.22, fy: r(), w: 30 + r() * 60, ph: r() * 6.28, t: Math.floor(r() * 3) }));
    function frame(t) {
      if (canvas.width !== innerWidth || canvas.height !== innerHeight) { canvas.width = innerWidth; canvas.height = innerHeight; }
      const W = canvas.width, H = canvas.height;
      x.fillStyle = '#0b061c'; x.fillRect(0, 0, W, H);
      const glow = x.createRadialGradient(W * 0.5, H * 0.3, 50, W * 0.5, H * 0.3, W * 0.7);
      glow.addColorStop(0, 'rgba(91,33,182,0.25)'); glow.addColorStop(1, 'rgba(0,0,0,0)');
      x.fillStyle = glow; x.fillRect(0, 0, W, H);
      x.globalAlpha = 0.35;
      cubes.forEach((c) => drawCube(x, c.fx * W, c.fy * H + Math.sin(t / 1500 + c.ph) * 10, c.w, tops[c.t], tops[c.t], tops[c.t]));
      x.globalAlpha = 1;
      requestAnimationFrame(frame);
    }
    requestAnimationFrame(frame);
  }

  return { blockIcon, crown, logo, hero, sunset, background };
})();
