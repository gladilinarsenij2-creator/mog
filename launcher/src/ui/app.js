const $ = (s) => document.querySelector(s);
const $$ = (s) => [...document.querySelectorAll(s)];
const esc = (s) => String(s).replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
const head = (n, s = 64) => `https://mc-heads.net/avatar/${encodeURIComponent(n)}/${s}`;
const body = (n, s = 150) => `https://mc-heads.net/body/${encodeURIComponent(n)}/${s}`;
const errText = (e) => String(e.message || e).replace(/^Error invoking remote method '[^']+': (Error: )?/, '');

let state;
let serverInfo = Object.create(null);   // ip -> результат пинга
let busy = false;
const notices = [];    // уведомления для колокольчика

function toast(text, err = false) {
  hitToasts.show(text,err?'error':'success');
  notices.unshift({ text, err, time: new Date().toLocaleTimeString().slice(0, 5) });
  if (notices.length > 20) notices.pop();
  $('#bellBtn').classList.add('has');
}

// ---------- арт и иконки ----------
const ICONS = { grass: Pixel.blockIcon('grass'), chest: Pixel.blockIcon('chest'), crystal: Pixel.blockIcon('crystal'), obsidian: Pixel.blockIcon('obsidian') };
const versionIcon = (v) => (v.loader === 'fabric' ? ICONS.crystal : ICONS.grass);
function initArt() {
  $$('[data-ico]').forEach((el) => { if (ICO[el.dataset.ico]) el.innerHTML = ICO[el.dataset.ico]; });
  // фон из кубов скрыт в новом дизайне — не рисуем его (раньше он грузил процессор 60 раз в секунду)
  const crown = 'logo.png';
  ['#logoCrown', '#promoCrown', '#pillCrown', '#aboutCrown'].forEach((s) => ($(s).src = crown));
  $('#slotBlock').src = ICONS.crystal;
}

// ---------- навигация и выпадающие меню ----------
function go(page) {
  if(['voice','music','assistant','settings'].includes(page)&&!hasGame())return false;
  if(page==='settings')page='launch';
  if(page!=='friends')$('#wireToken').value='';
  if(page==='news'){localStorage.hitNews=NEWS.length;hitToasts.badge(document.querySelector('.ql[data-goto="news"]'),0);}
  $$('.nav').forEach((b) => b.classList.toggle('active', b.dataset.page === page));
  $$('.page').forEach((p) => p.classList.toggle('active', p.id === 'page-' + page));
  if(page==='friends')renderMe();
  if (page === 'play' || page === 'friends') refreshServers();
  if (page === 'mods') loadMods();
  if (page === 'account') renderAccount();
  if (page === 'launch') refreshMap();
  if (page === 'crosshair') loadCrosshair();
  if (page === 'cosmetics') loadCosmetics();
  if (page === 'skineditor' && window.initSkinEditor) initSkinEditor();
  if (page === 'music' && window.initMusic) initMusic();
  if (page === 'voice' && window.initVoice) initVoice();
  if (page === 'home') window.replayIntro();
  HitDeck.page(page);
  window.dispatchEvent(new CustomEvent('mog:page', { detail: page }));
  pause3d();
}
// 3D-персонажи рисуются только когда их видно — иначе лаунчер зря грузит видеокарту
let gameRunning = false;
function pause3d() {
  const hidden = document.hidden || gameRunning || !!document.querySelector('#licGate,#licAdm,#hit-studio:not([hidden]),.hg-launch'), cur = (document.querySelector('.page.active') || {}).id;
  try { if (skinViewer) skinViewer.renderPaused = hidden || cur !== 'page-home'; } catch {}
  try { if (window.skinUploadViewer) skinUploadViewer.renderPaused=hidden||cur!=='page-skin'; } catch {}
  try { if (window.accViewer) accViewer.renderPaused=hidden||cur!=='page-account'; } catch {}
  try { if (cosViewer) cosViewer.renderPaused = hidden || cur !== 'page-cosmetics'; } catch {}
  try { if (window.pauseSkinEditor) pauseSkinEditor(hidden || cur !== 'page-skineditor'); } catch {}
}
document.addEventListener('visibilitychange', pause3d);

function closeDrops(except) { $$('.drop.open').forEach((d) => d !== except && d.classList.remove('open')); }
function dropToggle(btn, fill) {
  btn.onclick = (e) => {
    e.stopPropagation();
    const d = btn.closest('.drop');
    closeDrops(d);
    if (!d.classList.contains('open')) fill();
    d.classList.toggle('open');
  };
}
document.addEventListener('click', (e) => { if (!e.target.closest('.menu')) closeDrops(); });

// ---------- версии ----------
function renderVersions() {
  const sel = state.versions.find((v) => v.id === state.selected);
  $('#vselName').textContent = sel ? (sel.loader==='fabric'&&!/^Fabric/i.test(sel.title)?'Fabric ':'')+sel.title : '—';
  $('#vselIcon').src = sel ? versionIcon(sel) : ICONS.grass;
  if(!busy)$('#page-home .launch-split [data-launch] span').textContent='Играть';
  $('#selVersion').textContent = sel ? sel.title : '—';
  const ago = (t) => { if (!t) return 'Ещё не запускали'; const m = Math.round((Date.now() - t) / 60000); return 'Играли ' + (m < 1 ? 'только что' : m < 60 ? m + ' мин назад' : m < 1440 ? Math.round(m / 60) + ' ч назад' : Math.round(m / 1440) + ' дн назад'); };
  const dur = (m) => (m >= 60 ? Math.floor(m / 60) + ' ч ' + (m % 60) + ' мин' : (m || 0) + ' мин');
  const vq = (($('#verSearch') || {}).value || '').toLowerCase(); const vl = state.versions.filter((v) => v.title.toLowerCase().includes(vq));
  if ($('#verCount')) $('#verCount').textContent = vl.length;
  $('#versionGrid').innerHTML = vl.map((v) => { const p = (state.play || {})[v.id] || {}; return `
    <div class="vcard pv ${v.id === state.selected ? 'sel' : ''}">
      <div class="pv-head"><img src="${v.visuals ? 'logo.png' : versionIcon(v)}" alt=""><div><h3>${esc(v.visuals ? 'Hit Launcher ' + v.mc : v.title)}</h3><span class="pv-tag">${v.loader === 'fabric' ? 'Fabric ' + v.mc : 'Vanilla ' + v.mc}</span>${v.visuals ? '<span class="pv-tag acc">Hit</span>' : ''}</div></div>
      <ul class="pv-info"><li><i data-ico="clock"></i>${ago(p.last)}</li><li><i data-ico="play"></i>Время в игре: ${dur(p.total)}</li><li><i data-ico="puzzle"></i>${(state.modCounts || {})[v.id] || 0} модов</li></ul>
      <button class="btn" data-v="${v.id}"><i data-ico="play"></i>Играть</button>${v.custom ? `<button class="btn ghost" data-vdel="${v.id}">Удалить</button>` : ''}
    </div>`; }).join('');
  $$('#versionGrid [data-ico]').forEach((el) => { el.innerHTML = ICO[el.dataset.ico] || ''; });
  $$('[data-v]').forEach((b) => (b.onclick = async () => { if (b.dataset.v !== state.selected) await selectVersion(b.dataset.v); go('home'); launch(); }));
  $$('[data-vdel]').forEach((b) => (b.onclick = async () => { await api.catalogRemove(b.dataset.vdel); Object.assign(state, await api.getState()); renderVersions(); loadCatalog(true); }));
}
// ---------- каталог версий ----------
const cat = { list: null, type: 'release', loader: 'fabric', q: '', busy: false };
async function loadCatalog(force) {
  if (!cat.list || force) { try { cat.list = await api.catalogList(); } catch (e) { $('#catList').innerHTML = `<div class="cat-empty">Нет связи с Mojang: ${esc(e.message)}</div>`; return; } }
  renderCatalog();
}
function renderCatalog() {
  if (!cat.list) return;
  const old = (t) => t === 'old_beta' || t === 'old_alpha';
  const rows = cat.list.filter((v) => (cat.type === 'old' ? old(v.type) : v.type === cat.type) && (cat.loader === 'vanilla' || v[cat.loader]) && v.id.includes(cat.q)).slice(0, 150);
  $('#catList').innerHTML = rows.length ? rows.map((v) => { const have = cat.loader === 'fabric' ? v.haveF : cat.loader==='quilt'?v.haveQ:v.haveV; return `
    <div class="cat-row"><img src="${ICONS.grass}" alt=""><div class="cat-name"><b>${esc(v.id)}</b><span>${({fabric:'Fabric',quilt:'Quilt',vanilla:'Vanilla'})[cat.loader]} · ${new Date(v.date).toLocaleDateString('ru-RU')}</span></div>
    <button class="btn ${have ? 'ghost' : ''}" data-cat="${esc(v.id)}" ${cat.busy ? 'disabled' : ''}>${have ? 'Установлена' : '⬇ Скачать'}</button></div>`; }).join('') : '<div class="cat-empty">Ничего не найдено</div>';
  $$('[data-cat]').forEach((b) => (b.onclick = async () => {
    const id = `${cat.loader}-${b.dataset.cat}`;
    if (state.versions.some((v) => v.id === id)) return selectVersion(id);
    cat.busy = true; cat.cur = b.dataset.cat; renderCatalog(); $$('[data-cat]').forEach((x) => { if (x.dataset.cat === cat.cur) x.textContent = 'Скачиваю…'; });
    try { await api.catalogInstall(b.dataset.cat, cat.loader); toast('Версия ' + b.dataset.cat + ' скачана и выбрана'); Object.assign(state, await api.getState()); renderVersions(); await loadCatalog(true); }
    catch (e) { toast('Не удалось скачать: ' + e.message, true); }
    cat.busy = false; renderCatalog();
  }));
}
function initBundle() {
  $('#bundleExport').onclick = async (e) => { const b = e.currentTarget; b.disabled = true; b.textContent = 'Упаковываю… (пару минут)';
    try { const r = await api.bundleExport(); toast(`Готово: ${(r.size / 1048576).toFixed(0)} МБ на рабочем столе — скинь другу`); } catch (er) { toast('Не получилось: ' + errText(er), true); }
    b.disabled = false; b.textContent = '💾 Сохранить готовую сборку'; };
  $('#bundleImport').onclick = async (e) => { const b = e.currentTarget; b.disabled = true; b.textContent = 'Распаковываю…';
    try { if (await api.bundleImport()) { toast('Сборка установлена — жми «Играть»'); Object.assign(state, await api.getState()); renderVersions(); } } catch (er) { toast('Не получилось: ' + errText(er), true); }
    b.disabled = false; b.textContent = '📦 Установить готовую сборку'; };
}
function initCatalog() {
  initBundle();
  $$('#catType button').forEach((b) => (b.onclick = () => { $$('#catType button').forEach((x) => x.classList.toggle('on', x === b)); cat.type = b.dataset.t; renderCatalog(); }));
  $$('#catLoader button').forEach((b) => (b.onclick = () => { $$('#catLoader button').forEach((x) => x.classList.toggle('on', x === b)); cat.loader = b.dataset.l; renderCatalog(); }));
  $('#catSearch').oninput = (e) => { cat.q = e.target.value.trim(); renderCatalog(); };
  loadCatalog();
}
async function selectVersion(id) {
  state.selected = id; await api.setState({ selected: id }); renderVersions();HitGlass.sync(); closeDrops();
  if ($('#page-mods').classList.contains('active')) loadMods();
  if ($('#page-crosshair').classList.contains('active')) loadCrosshair();
}
function fillVersionMenu() {
  $('#vselMenu').innerHTML = state.versions.map((v) => `<button class="mi ${v.id === state.selected ? 'sel' : ''}" data-vm="${v.id}">
    <img src="${versionIcon(v)}" alt=""><span><b>${esc(v.title)}</b><small>${esc(v.subtitle)}</small></span></button>`).join('');
  $$('[data-vm]').forEach((b) => (b.onclick = () => selectVersion(b.dataset.vm)));
}

// ---------- аккаунт ----------
function renderAccount() {
  const a = state.account;
  const name = a ? a.name : 'Player';
  HitDeck.avatar(name);
  $('#accName').textContent = name;
  if($('#accHead').getAttribute('src'))$('#slotHead').src=$('#accHead').src;
  if (document.activeElement !== $('#nickInput')) $('#nickInput').value = name; fitNickname();
  if($('#page-account.active'))$('#accBody').src=body(name,220);
  try {
    if ($('#page-account.active') && !window.accViewer && window.skinview3d) {
      window.accViewer = createViewer({ canvas: $('#accSkin'), width: 190, height: 240 });
      accViewer.zoom = 0.85; accViewer.fov = 40; accViewer.controls.enableZoom = false;
      if (!reducedMotion.matches) accViewer.animation = new skinview3d.IdleAnimation();
      accViewer.playerObject.rotation.y = 0.4; pause3d();
    }
    if ($('#page-account.active') && window.accViewer) api.skinGet().then((sk) => sk && sk.png ? accViewer.loadSkin(sk.png,{model:sk.slim?'slim':'default'}) : Promise.reject()).catch(() => accViewer.loadSkin(defaultSkin()));
  } catch {}
  $('#accTitle').textContent = a ? a.name : 'Не выполнен вход';
  $('#accType').textContent = a ? (a.type === 'microsoft' ? 'Аккаунт Microsoft' : a.type==='ely'?'Ely.by':a.type==='ygg'?'Yggdrasil':'Офлайн — одиночная игра и серверы без лицензии') : 'Войди, чтобы играть';
  $('#logout').style.display = a && a.type !== 'offline' ? '' : 'none';
  renderMyId();renderMe();
  const nicks = state.nicks || [];
  $('#nickList').innerHTML = nicks.map((n, i) => `<div class="nick-item ${a && a.name === n ? 'cur' : ''}">
      <img src="${head(n, 28)}" alt=""><b>${esc(n)}</b>
      ${a && a.name === n ? '<small>сейчас</small>' : `<button data-use-nick="${esc(n)}">Играть</button>`}
      <button class="x" data-del-nick="${i}" title="Удалить">✕</button></div>`).join('') || '<p class="hint">Здесь появятся ники, на которых ты играл.</p>';
  $$('[data-use-nick]').forEach((b) => (b.onclick = () => useNick(b.dataset.useNick)));
  $$('[data-del-nick]').forEach((b) => (b.onclick = async () => { state.nicks.splice(+b.dataset.delNick, 1); await api.setState({ nicks: state.nicks }); renderAccount(); }));
}
async function useNick(n) {
  try {
    state.account = await api.loginOffline(n);
    state.nicks = [n, ...(state.nicks || []).filter((x) => x !== n)];
    renderAccount(); toast('Ник: ' + n);
  } catch { toast('Ник: 3–16 символов, латиница, цифры и _', true); renderAccount(); }
  closeDrops();
}
function fillAccMenu() {
  const a = state.account;
  const nicks = (state.nicks || []).filter((n) => !a || n !== a.name).slice(0, 6);
  $('#accMenu').innerHTML = nicks.map((n) => `<button class="mi" data-am="${esc(n)}"><img src="${head(n, 26)}" alt=""><span><b>${esc(n)}</b><small>Сменить ник</small></span></button>`).join('')
    + '<button class="mi" data-goto2="account"><span><b>Аккаунт и ники…</b></span></button>';
  $$('[data-am]').forEach((b) => (b.onclick = () => useNick(b.dataset.am)));
  $$('[data-goto2]').forEach((b) => (b.onclick = () => { closeDrops(); go(b.dataset.goto2); }));
}
function fillBell() {
  $('#bellBtn').classList.remove('has');
  $('#bellMenu').innerHTML = notices.length
    ? notices.map((n) => `<div class="mi"><span><b style="font-weight:500;${n.err ? 'color:#fda4af' : ''}">${esc(n.text)}</b><small>${n.time}</small></span></div>`).join('')
    : '<div class="empty">Уведомлений пока нет</div>';
}

// ---------- 3D-скин: стандартный Steve ----------
let skinViewer = null;
const reducedMotion=matchMedia('(prefers-reduced-motion: reduce)');
function createViewer(options) {
  const viewer = new skinview3d.SkinViewer(options);
  // FXAA в комплектной Three.js запрашивает смещение mip-уровня за пределами ANGLE.
  const material = viewer.fxaaPass?.material;
  if (material?.fragmentShader?.includes('FxaaTexTop')) {
    material.fragmentShader = material.fragmentShader.replaceAll(',-100.0)', ',-16.0)');
  }
  return viewer;
}
function fitViewer(viewer) {
  const box=viewer.canvas.parentElement;
  let previous='',frame=0;
  function fit(){
    const w=box.clientWidth,h=box.clientHeight;
    if(!w || !h)return;
    const ratio=Math.min(window.devicePixelRatio || 1,2,Math.sqrt(770000/(w*h)));
    const size=w+'x'+h+'@'+ratio;
    if(size===previous)return;
    previous=size;
    if(viewer.pixelRatio!==ratio)viewer.pixelRatio=ratio;
    viewer.setSize(w,h);
  }
  function queueFit(){cancelAnimationFrame(frame);frame=requestAnimationFrame(fit);}
  new ResizeObserver(queueFit).observe(box);
  window.addEventListener('resize',queueFit);
  fit();
}
async function loadPlayer(viewer) {
  const skin=await api.skinGet().catch(()=>null);
  if(skin?.png){
    try {await viewer.loadSkin(skin.png,{model:skin.slim?'slim':'default'});return;}
    catch(e){console.warn('Превью скина',e);}
  }
  await viewer.loadSkin(defaultSkin(),{model:'default'});
}
function fallbackPlayer(){
  $('#skin3d').hidden=true;
  const portrait=$('#skinFallback');
  portrait.src='logo.png';
  portrait.hidden=false;
}
function defaultSkin() { return HitDeck.skin(); }
// Танец «Я тебя могну» — те же позы, что и в игре (анимация M). Поза: [п.рука x, z, л.рука x, z, п.нога x, л.нога x, присед, голова x]
const MOG_POSES = {
  idle: [0, 0.05, 0, -0.05, 0, 0, 0, 0], guns: [-0.55, 0.95, -0.55, -0.95, 0, 0, 0, -0.1],
  heart: [-1.55, -0.5, -1.55, 0.5, 0, 0, 0, 0.1], fists: [-1.35, -0.8, -1.35, 0.8, 0, 0, 0, 0],
  a: [-2.45, -1.0, -0.35, -0.15, -0.4, 0.1, 0.06, 0.15], b: [-0.35, 0.15, -2.45, 1.0, 0.1, -0.4, 0.06, 0.15]
};
const MOG_KEYS = (() => {
  const P = MOG_POSES, k = [[0, P.idle], [0.7, P.idle], [1.2, P.guns], [2.0, P.guns], [2.5, P.heart], [3.4, P.heart], [3.8, P.fists], [4.1, P.fists]];
  let t = 4.4, a = true; while (t < 10.2) { k.push([t, a ? P.a : P.b], [t + 0.22, a ? P.a : P.b]); t += 0.5; a = !a; }
  k.push([10.6, P.idle], [12.0, P.idle]); return k;
})();
function mogPose(t) {
  const K = MOG_KEYS, T = K[K.length - 1][0]; t = t % T;
  for (let i = 0; i < K.length - 1; i++) {
    const [t0, a] = K[i], [t1, b] = K[i + 1];
    if (t <= t1) { let f = (t - t0) / Math.max(0.001, t1 - t0); f = f < 0.5 ? 2 * f * f : 1 - Math.pow(-2 * f + 2, 2) / 2; return a.map((v, j) => v + (b[j] - v) * f); }
  }
  return K[0][1];
}
function mogDanceAnimation() {
  return new skinview3d.FunctionAnimation((player, progress) => {
    const p = mogPose(progress), s = player.skin;
    s.rightArm.rotation.set(p[0], 0, -p[1]); s.leftArm.rotation.set(p[2], 0, -p[3]);
    s.rightLeg.rotation.x = p[4]; s.leftLeg.rotation.x = p[5];
    s.head.rotation.x = p[7]; player.position.y = -p[6] * 16;
  });
}
//: персонаж влетает снизу с разворотом, приземляется и машет рукой, потом спокойно стоит
function hitIntroAnimation() {
  const ease = (x) => { const c = 1.70158, c3 = c + 1; return 1 + c3 * Math.pow(x - 1, 3) + c * Math.pow(x - 1, 2); };
  return new skinview3d.FunctionAnimation((player, t) => {
    const s = player.skin;
    s.rightArm.rotation.set(0, 0, 0); s.leftArm.rotation.set(0, 0, 0); s.rightLeg.rotation.x = 0; s.leftLeg.rotation.x = 0; s.head.rotation.set(0, 0, 0);
    player.position.set(0, 0, 0); player.rotation.set(0, 0.25, 0); player.scale.set(1, 1, 1);
    if (t < 0.9) { // вылет
      const f = ease(Math.min(1, t / 0.9));
      player.position.y = -38 * (1 - f); player.position.z = -30 * (1 - f);
      player.rotation.y = 0.25 - (1 - f) * Math.PI * 1.2;
      const k = 0.55 + 0.45 * Math.min(1, t / 0.9); player.scale.set(k, k, k);
      s.rightArm.rotation.z = 0.5 * (1 - f); s.leftArm.rotation.z = -0.5 * (1 - f);
      s.rightLeg.rotation.x = 0.3 * (1 - f); s.leftLeg.rotation.x = -0.3 * (1 - f);
    } else if (t < 2.8) { // машет рукой
      const w = t - 0.9, up = Math.min(1, w / 0.25) * Math.min(1, (1.9 - w) / 0.25 + 0.0001);
      s.rightArm.rotation.z = -(2.6 + Math.sin(w * 11) * 0.35) * Math.max(0, up);
      s.rightArm.rotation.x = 0;
      s.head.rotation.z = Math.sin(w * 5.5) * 0.06; s.head.rotation.y = 0.15;
      player.position.y = Math.max(0, Math.sin(Math.min(1, w / 0.3) * Math.PI)) * 1.2;
    } else { // стоит и дышит
      const i = t - 2.8;
      s.rightArm.rotation.z = 0.04 + Math.sin(i * 1.6) * 0.03; s.leftArm.rotation.z = -0.04 - Math.sin(i * 1.6) * 0.03;
      s.head.rotation.y = Math.sin(i * 0.5) * 0.18; s.head.rotation.x = Math.sin(i * 0.8) * 0.04;
    }
  });
}
window.replayIntro = () => { try { if (skinViewer) skinViewer.animation = HitDeck.intro(); } catch {} };
function initSkin() {
  if (!window.skinview3d) return fallbackPlayer();
  try {
    window.skinViewer=skinViewer = createViewer({ canvas: $('#skin3d'), width:300, height:400, pixelRatio:1, renderPaused:true });
    skinViewer.zoom = 0.88; skinViewer.fov = 38;
    fitViewer(skinViewer);
    pause3d();
    $('#skin3d').ondblclick=()=>{skinViewer.controls.reset();skinViewer.zoom=.88;window.replayIntro();};
    skinViewer.controls.enablePan = false;
    skinViewer.controls.enableZoom = false;
    HitDeck.dress();
    api.getCosmetic().then((c) => { cos = { ...cos, ...c }; applyCapeTo(skinViewer, cos.cape); }).catch(() => {});
  } catch (e) { console.warn('skin', e); fallbackPlayer(); }
}

// ---------- ID друга (без сервера: в ID закодирован ник) ----------
const NICK_ABC = '0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz_';
const ID_ABC = '0123456789ABCDEFGHJKMNPQRSTVWXYZ'; // без I, L, O, U — их легко спутать
function nickToId(nick) {
  let n = 1n; // ведущая 1, чтобы не терять первые символы
  for (const ch of nick) n = n * 64n + BigInt(NICK_ABC.indexOf(ch));
  let out = '';
  while (n > 0n) { out = ID_ABC[Number(n % 32n)] + out; n /= 32n; }
  const sum = [...out].reduce((a, c, i) => a + ID_ABC.indexOf(c) * (i + 1), 0) % 32;
  out += ID_ABC[sum];
  return 'MOG-' + out.match(/.{1,4}/g).join('-');
}
function idToNick(id) {
  let s = id.toUpperCase().replace(/^MOG/, '').replace(/[^0-9A-Z]/g, '').replace(/O/g, '0').replace(/[IL]/g, '1');
  if (s.length < 3) return null;
  const body = s.slice(0, -1), check = s.slice(-1);
  if ([...body].some((c) => ID_ABC.indexOf(c) < 0)) return null;
  const sum = [...body].reduce((a, c, i) => a + ID_ABC.indexOf(c) * (i + 1), 0) % 32;
  if (ID_ABC[sum] !== check) return null;
  let n = 0n;
  for (const c of body) n = n * 32n + BigInt(ID_ABC.indexOf(c));
  let nick = '';
  while (n > 1n) { nick = NICK_ABC[Number(n % 64n)] + nick; n /= 64n; }
  return n === 1n && /^[A-Za-z0-9_]{3,16}$/.test(nick) ? nick : null;
}
function renderMyId() {
  const id = state.account ? nickToId(state.account.name) : '—';
  ['#myId', '#myIdAcc', '#myIdPage'].forEach((s) => ($(s).textContent = id));
}
function copyMyId() { if (!state.account) return; api.copy(nickToId(state.account.name)); toast('Твой ID скопирован — отправь его другу'); }

// ---------- друзья и активная игра ----------
let syncInfo={},gamePhase='idle',lastSerial=0,live=null,seenRoster='',editingFriend=false;
let lastLocal='';
const hasGame=()=>gamePhase==='playing';
function reflectGame(s){
  if(!s||s.serial<lastSerial)return;
  lastSerial=s.serial;gamePhase=s.phase;
  const on=hasGame();
  document.body.classList.toggle('game-session',on);
  if(!on){
    live=null;lastLocal='';
    if($('#page-music.active,#page-assistant.active,#page-voice.active'))go('home');
    window.dispatchEvent(new Event('hit:end-session'));
  }else if(window.initAssistant)window.initAssistant();
  if(state){renderMe();renderFriends();}
}
function updateWire(s){
  if(!s)return;
  syncInfo=s;
  if(!state)return;
  const name=s.connected?'GitHub подключён':s.error?'Связь прервана':s.repo?'Подключение…':
    s.lan?s.lanReady?'Локальная сеть':state.friends.length?'Поиск сети…':'Локальная сеть':'Обмен отключён';
  const chip=$('#friendsWire');
  chip.dataset.health=s.error?'error':s.connected||s.lanReady?'ok':'idle';
  $('#wireLabel').textContent=name;
  $('#lanShare').checked=s.lan!==false;
  $('#wireStatus').textContent=s.error||s.repo||'Для разных сетей подключи закрытую группу GitHub.';
  $('#wireConnect').hidden=!!s.repo||!!s.locked;
  $('#wireDisconnect').hidden=!s.repo&&!s.locked;
  renderMe();
  renderFriends();
}
async function manageFriends(op,arg){
  const section=$('#wire');
  if(section.getAttribute('aria-busy')==='true')return;
  section.setAttribute('aria-busy','true');
  try{
    const s=await api.friendsManage(op,arg);
    updateWire(s);
    if(op==='connect'&&s.repo)$('#wireDetails').open=false;
  }catch(e){$('#wireStatus').textContent=errText(e);$('#lanShare').checked=syncInfo.lan!==false;}
  finally{section.removeAttribute('aria-busy');}
}
function connectFriends(){
  $('#wireConnect').onsubmit=e=>{
    e.preventDefault();
    const token=$('#wireToken').value.trim();$('#wireToken').value='';
    manageFriends('connect',{repo:$('#wireRepo').value.trim(),token});
  };
  $('#lanShare').onchange=e=>manageFriends('lan',{on:e.target.checked});
  $('#wireDisconnect').onclick=()=>manageFriends('disconnect');
  $('#friendsWire').onclick=()=>{go('friends');$('#wire').scrollIntoView({block:'nearest'});};
}
api.onFriends?.(updateWire);
api.onGamePhase?.(reflectGame);
api.onBridge?.(g=>{
  if(!hasGame()||!g)return;
  const now=Date.now();
  // Only rebuild the roster when a friend's membership or the location changes.
  if(!live||live.inGame!==!!g.inGame||live.server!==g.server||now-live.at>=800){
    live={inGame:!!g.inGame,me:g.me,server:g.server,online:new Set((g.online||[]).map(x=>String(x).toLowerCase())),at:now};
    const stamp=JSON.stringify([live.inGame,live.me,live.server,state.friends.map(f=>live.online.has(f.name.toLowerCase()))]);
    if(stamp!==lastLocal){lastLocal=stamp;renderFriends();renderMe();}
  }
});
function liveOn(){return hasGame()&&live?.inGame&&Date.now()-live.at<5000;}
function serverLabel(ip){
  const key=s=>String(s||'').toLowerCase().replace(/:25565$/,'');
  const s=state.servers.find(x=>key(x.ip)===key(ip));
  return s?.name||ip||'сервере';
}
function renderMe(){
  if(!state)return;
  const nick=syncInfo.me||state.account?.name||'Игрок';
  const st=liveOn()?live.server?'Играет на '+serverLabel(live.server):'Играет в одиночном мире':
    hasGame()?'Играет в Minecraft':gamePhase==='preparing'?'Запускает игру…':'В сети';
  const el=$('#meStatus'),key=JSON.stringify([nick,st]);
  if(el.dataset.me===key)return;
  el.dataset.me=key;
  el.innerHTML=`<span class="peer-head"><b>${esc(nick[0])}</b><img src="${head(nick,40)}" alt=""></span><span><b>${esc(nick)} <em>это ты</em></b><small class="on">${esc(st)}</small></span>`;
  loadFaces(el);
}
function loadFaces(parent){
  for(const pic of parent.querySelectorAll('img')){
    pic.onload=()=>pic.classList.add('loaded');
    if(pic.complete&&pic.naturalWidth)pic.onload();
  }
}
setInterval(()=>{
  if(!state)return;
  if(live&&Date.now()-live.at>=5000){live=null;lastLocal='';renderMe();}
  if(!document.hidden&&$('#page-friends.active,#page-home.active'))renderFriends();
},2000);
function renderFriends(){
  if(!state)return;
  const q=$('#friendSearch').value.trim().toLowerCase();
  const rows=HitFriends.index({friends:state.friends,servers:state.servers,local:live,net:syncInfo,info:serverInfo,now:Date.now()});
  const signature=JSON.stringify([q,state.ftab,rows]);
  if(signature===seenRoster)return;
  seenRoster=signature;
  const online=rows.filter(x=>x.on).length;
  $('#friendsOnline').textContent=online;$('#fCountOn').textContent=online;$('#fCountAll').textContent=rows.length;
  const card=({f,i,on,mode,text,ip},small)=>`<div class="${small?'fr':'fr2-row'} peer" data-mode="${mode}">
    <span class="peer-head"><b>${esc(f.name.charAt(0).toUpperCase())}</b><img src="${head(f.name,44)}" loading="lazy" alt=""></span>
    <span class="peer-copy"><b>${esc(f.name)}</b><small class="${on?'on':''}" title="${esc(text)}">${esc(text)}</small></span>
    ${ip?`<button class="${small?'join':'btn'}" data-join="${esc(ip)}">Зайти</button>`:''}
    <button class="x" data-del-friend="${i}" title="Удалить из друзей" aria-label="Удалить ${esc(f.name)}">×</button></div>`;
  const home=$('#friendList'),full=$('#friendRows');
  home.innerHTML=rows.filter(x=>x.f.name.toLowerCase().includes(q)).map(x=>card(x,true)).join('')||
    `<div class="friends-vacant">${ICO.users}<b>${q?'Никого не нашли':'Здесь будут друзья'}</b><span>${q?'Попробуй другой ник':'Добавь друга по нику или ID, чтобы играть вместе.'}</span></div>`;
  full.innerHTML=rows.filter(x=>state.ftab!=='on'||x.on).map(x=>card(x,false)).join('')||
    `<p class="hint">${state.ftab==='on'?'Сейчас никого нет в сети':'Пока нет друзей. Добавь первого справа.'}</p>`;
  loadFaces(home);loadFaces(full);
  $$('[data-del-friend]').forEach(b=>b.onclick=async()=>{
    if(editingFriend)return;
    const next=state.friends.filter((_,i)=>i!==Number(b.dataset.delFriend));
    await saveRoster(next);
  });
  bindJoin();
}
async function saveRoster(friends){
  if(editingFriend)return false;
  editingFriend=true;
  try{
    if(!await api.setState({friends}))throw Error('Не удалось сохранить список');
    state.friends=friends;renderFriends();return true;
  }catch(e){toast(errText(e),true);return false;}
  finally{editingFriend=false;}
}

// ---------- серверы ----------
function renderQuick() {
  const row = $('#quickRow'); if (!row) return;
  $('#quick-add-server').hidden=!state.servers.length;
  row.innerHTML = state.servers.slice(0, 6).map((s, i) => {
    const info = serverInfo[s.ip];
    return `<button class="qcard" data-qs="${i}"><span class="qico">${info?.favicon?'<img alt="" src="'+esc(info.favicon)+'">':esc(s.name.slice(0, 2).toUpperCase())}</span><span class="qtxt"><b>${esc(s.name)}</b><small>${!info ? '…' : info.online ? info.players.toLocaleString('ru-RU')+' онлайн' : 'Не в сети'}</small></span><i class="qplay" data-ico="play"></i></button>`;
  }).join('') || '<button type="button" class="quick-add">+ Добавить сервер</button>';
  if(row.querySelector('.quick-add'))row.querySelector('.quick-add').onclick=()=>go('play');
  row.querySelectorAll('[data-ico]').forEach((el) => { el.innerHTML = ICO[el.dataset.ico] || ''; });
  $$('[data-qs]').forEach((b) => (b.onclick = () => launch(state.servers[+b.dataset.qs].ip)));
}
function renderServers() {
  renderQuick();
  const friendsLower = state.friends.map((f) => f.name.toLowerCase());
  const watch=window.HitDeck?.selected()?.ip;
  $('#serverList').innerHTML = state.servers.map((s, i) => {
    const info = serverInfo[s.ip];
    const players = info && info.online ? info.sample.slice(0, 14).map((p) =>
      `<img class="${friendsLower.includes(p.toLowerCase()) ? 'fr' : ''}" src="${head(p, 22)}" title="${esc(p)}" alt="">`).join('') : '';
    return `<div class="srv">
      <img src="${info && info.favicon ? info.favicon : ICONS.obsidian}" alt="">
      <div class="info">
        <b>${esc(s.name)}</b>
        <small>${esc(s.ip)}${info && info.online ? ' · ' + esc(info.motd.replace(/\s+/g, ' ')) : ''}</small>
        <div class="players">${players}</div>
      </div>
      <div class="num ${info && !info.online ? 'off' : ''}">${!info ? '…' : info.online ? `${info.players}/${info.max}<br><small>${Number.isFinite(info.ping) ? info.ping+' мс' : '—'}</small>` : 'Оффлайн'}</div>
      <button type="button" class="watch-choice" data-watch="${i}" title="Показывать в игровом меню" aria-label="Показывать ${esc(s.name)} в игровом меню" aria-pressed="${s.ip===watch}">${s.ip===watch?'★':'☆'}</button>
      <button class="btn" data-join="${esc(s.ip)}">Играть</button>
      <button class="x" data-del-server="${i}" title="Удалить">✕</button>
    </div>`;
  }).join('') || '<p class="hint">Добавь сервер, чтобы видеть его онлайн.</p>';
  $$('[data-watch]').forEach(b=>b.onclick=()=>{
    localStorage.setItem('hit.monitor',state.servers[+b.dataset.watch].ip);
    renderServers();
  });
  $$('[data-del-server]').forEach((b) => (b.onclick = async () => {
    state.servers.splice(+b.dataset.delServer, 1); await api.setState({ servers: state.servers }); renderServers();
  }));
  const total = state.servers.reduce((n, s) => n + (serverInfo[s.ip] && serverInfo[s.ip].online ? serverInfo[s.ip].players : 0), 0);
  $('#onlineTotal').textContent = Object.keys(serverInfo).length ? total.toLocaleString('ru-RU') : '—';
  bindJoin();
}
function fillServerMenu() {
  $('#srvMenu').innerHTML = state.servers.map((s) => {
    const i = serverInfo[s.ip];
    return `<button class="mi" data-join="${esc(s.ip)}"><img src="${i && i.favicon ? i.favicon : ICONS.obsidian}" alt="">
      <span><b>${esc(s.name)}</b><small>${!i ? s.ip : i.online ? '● ' + i.players + ' онлайн' : 'Не в сети'}</small></span></button>`;
  }).join('') + '<button class="mi" id="cleanMenu"><span><b>Vanilla без модов</b><small>Отдельный запуск для FunTime</small></span></button><button class="mi" data-goto2="play"><span><b>Все серверы…</b></span></button>';
  $('#cleanMenu').onclick=()=>launch(null,true);
  $$('[data-goto2]').forEach((b) => (b.onclick = () => { closeDrops(); go(b.dataset.goto2); }));
  bindJoin();
}
async function refreshServers() {
  await HitDeck.probe(state.servers);
  renderServers(); renderFriends();
  hitToasts.badge(document.querySelector('.ql[data-goto="play"]'), state.servers.filter(s=>serverInfo[s.ip]?.online).length);
}

// ---------- новости ----------
const NEWS = [
  { title: 'Hit 2.88.0 · Друзья', text: 'Видно, кто открыл лаунчер и кто играет. Для обмена добавьте друг друга в «Друзьях». Музыка, голос, оформление и помощник теперь в Minecraft — правый Shift → В игре.' },
  { title: 'Hit 2.87.2 · Горизонт', text: 'В разделе «Сборки» → «Запуск» можно проверить состояние Xaero и назначить масштаб. В гардеробе доступны плащи «Ноктюрн», «Зефир» и «Искра». Для игры без модов нажми стрелку возле «Играть».', date: '31.12.2026' },
  { title: 'Hit 2.87 · Призма', text: 'Новый вид студии и главного окна. Выбери сцену внизу, настрой модули правым Shift или обратись к помощнику. Собственный скин в профиле сохранится.', date: '30.12.2026' },
  { title: 'Hit 2.86 · Помощник в игре', text: 'Открой правый Shift и нажми на значок помощника. Напиши «сделай мини-карту внизу слева и отключи след». Проверь предложенные изменения и нажми «Применить в игре».', date: '30.12.2026' },
  { title: 'Hit 2.85 · Зимняя мастерская', text: 'Открой мастерскую клавишей T в игре. Выбери клинок, подстрой положение и проверь взмах. В студии на правый Shift можно настроить стекло, подсветку и мини-карту. Нажми на спутника на главной странице, если нужна подсказка.', date: '30.12.2026' },
  { title: 'Hit Launcher 1.8 · модули', text: 'Новое меню на правый Shift: вкладки Visuals, HUD, Utilities, настройки по ПКМ, клавиши через «···», метки, ивенты и конфиги. Новые функции: Target HUD, эффекты, Keystrokes, тотемы, откаты, таймер TNT, круги при прыжке, частицы, эффект убийства и другие. Обновлено меню паузы.', date: '29.11.2026' },
  { title: 'Бесплатная косметика', text: 'Плащи и корона или нимб над головой — бесплатно. Выбирай во вкладке «Косметика» или в игре через правый Shift. Видят друзья с Hit Launcher на одном сервере.', date: '28.11.2026' },
  { title: 'Бинды и ровный прицел', text: 'Вкладка «Бинды»: клавиша или кнопка мыши сразу пишет команду — /home, /spawn, /tpaccept и любые свои. Прицел теперь рисуется в точных пикселях экрана — ровно по центру и симметрично.', date: '28.11.2026' },
  { title: 'Метки ивентов и метки для друзей', text: 'Сервер написал в чат ивент с координатами — в игре сама появится метка с подписью и исчезнет, когда ивент закончится. Колёсико мыши ставит метку, её видят друзья с Hit Launcher. В Tab у игроков с Hit Launcher буква M.', date: '28.11.2026' },
  { title: 'Друзья по ID', text: 'У каждого игрока есть свой ID (MOG-…). Скопируй его в блоке «Друзья», отправь другу и добавь его ID у себя — так вы появитесь друг у друга.', date: '28.11.2026' },
  { title: 'Каталог модов', text: 'Ищи и ставь моды с Modrinth в один клик — лаунчер сам докачает нужные библиотеки и уберёт неподходящие.', date: '28.11.2026' },
  { title: 'Добро пожаловать в Hit Launcher!', text: 'Свой лаунчер с Fabric, шейдерами и визуалами для PvP, офлайн-никами и друзьями.', date: '27.11.2026' }
];
function newsHtml(n, i) {
  return `<canvas data-news="${i}" width="200" height="110"></canvas>
    <div><b>${esc(n.title)}</b><p>${esc(n.text)}</p><small>📅 ${n.date}</small></div>`;
}
function renderNews() {
  hitToasts.badge(document.querySelector('.ql[data-goto="news"]'),Math.max(0,NEWS.length-Number(localStorage.hitNews||0)));
  $('#newsTop').innerHTML = newsHtml(NEWS[0], 0);
  $('#newsList').innerHTML = NEWS.map((n, i) => `<div class="news-item">${newsHtml(n, i)}</div>`).join('');
  $$('[data-news]').forEach((c) => Pixel.sunset(c));
}

// ---------- запуск ----------
function setReady(cls, text) {
  const h = $('#readyText');
  h.className = cls;
  h.querySelector('span').textContent = text;
  h.querySelector('.ok-ico').innerHTML = cls === 'err' ? ICO.plus.replace('<path', '<path transform="rotate(45 12 12)"') : ICO.check;
}
function setBusy(b, text) {
  busy = b;
  $$('[data-launch], [data-join], [data-clean], [data-qs]').forEach((x) => (x.disabled = b));
  if (!b) $$('[data-launch] span').forEach((x) => (x.textContent = 'Играть'));
  setReady(b ? 'busy' : 'ok', b ? (text || 'Запуск…') : 'Готов к запуску!');
}
async function launch(server, clean=false) {
  // пока игра запущена, 3D-персонаж в лаунчере не рисуется — вся видеокарта для игры
  if (busy) return;
  closeDrops();
  await saveNick();
  if (!state.account) { toast('Введи ник', true); $('#nickInput').focus(); return; }
  go('home');
  if(busy)return;
  gameRunning=true;HitDeck.pause();
  setBusy(true, 'Подготовка…');
  try { await HitGlass.sync();
  HitGlass.start(state.versions.find(v=>v.id===state.selected)?.mc||state.selected);
  await api.launch(clean?{clean:true}:{...(server?{server:typeof server==='string'?server:server.ip}:{}),watch:HitDeck.selected()?.ip}); }
  catch (e) {
    gameRunning=false;reflectGame({phase:'idle',serial:lastSerial});HitDeck.pause();hitToasts.close('launch');HitGlass.stop();
    const msg = errText(e);
    setBusy(false);
    setReady('err', 'Ошибка запуска');
    $('#statusText').textContent = msg;
    toast(msg, true);
  }
}
function bindJoin() { $$('[data-join]').forEach((b) => (b.onclick = () => launch(b.dataset.join))); }

api.onStatus(({ text, progress }) => {
  if(busy)HitGlass.progress(text,progress);
  if(busy&&!HitGlass.visible())hitToasts.show(text, text==='Игра запущена!'?'success':progress>0?'progress':'loading','launch',progress>0&&progress<1?progress:null);
  const pct = Math.round((progress ?? 0) * 100);
  $('#statusText').textContent = text + (progress != null ? ` — ${pct}%` : '');
  $('#bar').style.width = pct + '%';
  // прогресс прямо на кнопке «Играть» и в каталоге версий
  const short = (text.length > 26 ? text.slice(0, 25) + '…' : text) + (progress != null && progress > 0 && progress < 1 ? ` ${pct}%` : '');
  if (busy) $$('[data-launch] span').forEach((x) => (x.textContent = short));
  if (cat.busy) { $$('[data-cat]').forEach((x) => { if (x.dataset.cat === cat.cur) x.textContent = short; }); }
  if (busy) setReady('busy', text === 'Игра запущена!' ? 'Игра запущена!' : text.length > 34 ? text.slice(0, 33) + '…' : text);
});
api.onClosed(() => { reflectGame({phase:'idle',serial:lastSerial});HitGlass.stop();hitToasts.close('launch'); gameRunning = false; HitDeck.pause(); setBusy(false); $('#statusText').textContent = 'Загружено: 100%'; $('#bar').style.width = '100%'; });
api.onCrashed((info) => {
  reflectGame({phase:'idle',serial:lastSerial});
  HitGlass.stop();
  setTimeout(() => {
    setReady('err', 'Игра вылетела');
    $('#statusText').textContent = 'Подробности — Сборки → Запуск → Консоль. Код: ' + info.code;
  }, 50);
  toast('Игра вылетела: ' + (info.lines[info.lines.length - 1] || 'код ' + info.code), true);
});
api.onNotice?.((text) => toast(text));
api.onLog((line) => { const l = $('#log'); l.textContent += line + '\n'; if (l.textContent.length > 60000) l.textContent = l.textContent.slice(-40000); l.scrollTop = l.scrollHeight; });

// ---------- обновление ----------
let updateInfo=null,postponedVersion='';
function showUpdate(u){
  if(!u)return;
  updateInfo=u;
  const btn=$('#updBtn'),loading=u.phase==='downloading',installing=u.phase==='installing';
  $('#updBar').hidden=postponedVersion===u.version&&u.phase!=='error';
  $('#updVer').textContent=u.version;
  $('#updNotes').textContent=u.message||(u.notes||[]).join(' · ');
  $('#updNotes').title=$('#updNotes').textContent;
  btn.disabled=loading||installing;
  btn.textContent=loading?'Загрузка '+u.percent+'%':installing?'Установка…':u.phase==='error'?'Повторить':'Установить';
  $('.upd-bar').hidden=!loading;
  $('#updFill').style.width=u.percent+'%';
  $('#updState').textContent=u.message||(loading?'Скачивается версия ':installing?'Устанавливается версия ':'Готова к установке версия ')+u.version;
}
api.onUpdate(showUpdate);
api.onUpdateProgress(p=>{
  const pct=Math.round(p*100);
  $('#updFill').style.width=pct+'%';
  if(updateInfo?.phase==='downloading')$('#updBtn').textContent='Загрузка '+pct+'%';
});
async function manualCheck(){
  postponedVersion='';
  $('#checkUpd').disabled=true;
  $('#updState').textContent='Проверяю…';
  try{
    if(updateInfo?.phase==='ready')showUpdate(updateInfo);
    const u=await api.checkUpdate();
    if(u)showUpdate(u);else $('#updState').textContent='Установлена последняя версия';
  }catch(e){$('#updState').textContent=errText(e);}
  finally{$('#checkUpd').disabled=false;}
}

// ---------- моды ----------
let modTab = 'catalog', modOffset = 0, modQuery = '';
const fmt = (n) => (n >= 1e6 ? (n / 1e6).toFixed(1) + 'M' : n >= 1e3 ? Math.round(n / 1e3) + 'K' : String(n));
async function loadMods(more = false) {
  const sel = state.versions.find((v) => v.id === state.selected);
  $('#modsFor').textContent = sel ? '— для ' + sel.title : '';
  const list = $('#modList');
  if (sel && sel.loader !== 'fabric') { list.innerHTML = '<p class="hint">Моды работают только на Fabric-версиях. Выбери 26.3, 26.2, 1.21.11 или Fabric 1.16.5.</p>'; $('#modMore').hidden = true; return; }
  if (modTab === 'installed') {
    $('#modMore').hidden = true;
    const items = await api.modsList();
    list.innerHTML = items.map((m) => `<div class="mod ${m.enabled ? '' : 'off'}">
      <img src="${ICONS.crystal}" alt="">
      <span><b>${esc(m.name)}</b><small class="${m.broken ? 'warn' : ''}">${m.broken ? '⚠ ' + esc(m.broken) : esc(m.version) + ' · ' + esc(m.file)}</small></span>
      <label class="switch-row" style="padding:0"><input type="checkbox" data-mtoggle="${esc(m.file)}" ${m.enabled ? 'checked' : ''}><i class="switch"></i></label>
      ${m.core ? '<small class="meta">от лаунчера</small>' : `<button class="x" data-mdel="${esc(m.file)}" title="Удалить">✕</button>`}
    </div>`).join('') || '<p class="hint">Модов пока нет — запусти игру один раз или найди мод в каталоге.</p>';
    $$('[data-mtoggle]').forEach((c) => (c.onchange = async () => {
      try {
        await api.modsToggle(c.dataset.mtoggle, c.checked);
        if (items.some(m=>m.file===c.dataset.mtoggle && m.id==='xaerominimap')) {
          state.settings.minimap=c.checked;
          await api.setState({settings:state.settings});
        }
        loadMods();
      } catch (e) { toast(errText(e), true); loadMods(); }
    }));
    $$('[data-mdel]').forEach(b=>b.onclick=async()=>{
      try{
        await api.modsRemove(b.dataset.mdel);
        if(items.some(m=>m.file===b.dataset.mdel && m.id==='xaerominimap')){
          state.settings.minimap=false;
          await api.setState({settings:state.settings});
        }
        loadMods();toast('Мод удалён');
      }catch(e){toast(errText(e),true);}
    });
    return;
  }
  if (!more) { modOffset = 0; list.innerHTML = '<p class="hint">Загружаю каталог…</p>'; }
  try {
    const r = await api.modsSearch(modQuery, modOffset);
    const html = r.hits.map((h) => `<div class="mod">
      <img src="${h.icon ? esc(h.icon) : ICONS.crystal}" alt="">
      <span><b>${esc(h.title)}</b><small>${esc(h.desc)}</small></span>
      <div class="meta">⬇ ${fmt(h.downloads)}<br>♥ ${fmt(h.follows)}</div>
      <button class="btn" data-minst="${esc(h.id)}" data-map="${h.slug==='xaeros-minimap'}">Установить</button>
    </div>`).join('');
    list.innerHTML = (more ? list.innerHTML : '') + (html || '<p class="hint">Ничего не нашлось под эту версию.</p>');
    modOffset += r.hits.length;
    $('#modMore').hidden = modOffset >= r.total || !r.hits.length;
    $$('[data-minst]').forEach((b) => (b.onclick = async () => {
      b.disabled = true; b.textContent = 'Ставлю…';
      try {
        const added = await api.modsInstall(b.dataset.minst);
        if (b.dataset.map==='true') {
          state.settings.minimap=true;
          await api.setState({settings:state.settings});
        }
        b.textContent = '✔ Установлен'; toast('Установлено: ' + added.join(', '));
      }
      catch (e) { b.disabled = false; b.textContent = 'Установить'; toast(errText(e), true); }
    }));
  } catch (e) { list.innerHTML = `<p class="hint">Не удалось загрузить каталог: ${esc(errText(e))}</p>`; }
}

// ---------- прицел (как в CS2) ----------
const CH_STYLES = ['Классический', 'Точка', 'Круг', 'Квадрат'];
const CH_COLORS = [['Зелёный', 50, 250, 50], ['Жёлтый', 250, 250, 50], ['Голубой', 50, 250, 250], ['Красный', 250, 50, 50], ['Синий', 50, 50, 250], ['Белый', 255, 255, 255], ['Фиолетовый', 181, 108, 255], ['Розовый', 255, 0, 255]];
const CH_DEFAULT = { enabled: true, style: 0, length: 2.5, thickness: 0.5, gap: -1.5, outline: true, outlineThk: 1, dot: false, tStyle: false, red: 50, green: 250, blue: 50, alpha: 255 };
const CH_SLIDERS = [['length', 'Длина', 0, 10, 0.1], ['thickness', 'Толщина', 0, 6, 0.1], ['gap', 'Зазор', -5, 10, 0.1], ['outlineThk', 'Толщина обводки', 0.5, 3, 0.5], ['alpha', 'Прозрачность', 20, 255, 1]];
const CH_PROS = [['donk', 'CSGO-SjKEt-tcrfL-SxbjY-bBFQ4-C8XXC'], ['s1mple', 'CSGO-UseJt-3oTvn-47wPX-hEyER-WZfiK'], ['NiKo', 'CSGO-jZEM9-7LFM5-VEqXb-Gh73i-3oAQL'], ['m0NESY', 'CSGO-8nb3d-Et6WE-QsF6B-V3E7j-WphrM']];
let ch = { ...CH_DEFAULT }, chBg = 'sky';

// та же геометрия, что в моде (Cross.rects): размеры как в CS — единицы экрана 480p
function chRects(c, cx, cy, H) {
  const k = H / 480, out = [], sh = [];
  const T = Math.max(1, Math.round(c.thickness * k)), L = Math.round(c.length * k), G = 4 + Math.round(c.gap * k);
  const O = c.outline ? Math.max(1, Math.round(c.outlineThk)) : 0, p = T % 2, x0 = cx - Math.floor(T / 2), x1 = x0 + T, y0 = cy - Math.floor(T / 2), y1 = y0 + T;
  const col = `rgba(${c.red},${c.green},${c.blue},${c.alpha / 255})`, oc = `rgba(0,0,0,${Math.min(c.alpha, 220) / 255})`;
  if (c.style === 0) {
    if (L > 0) { sh.push([cx - G - L, y0, cx - G, y1], [cx + p + G, y0, cx + p + G + L, y1]); if (!c.tStyle) sh.push([x0, cy - G - L, x1, cy - G]); sh.push([x0, cy + p + G, x1, cy + p + G + L]); }
    if (c.dot) sh.push([x0, y0, x1, y1]);
  } else if (c.style === 1) { const d = Math.max(T, Math.round(Math.max(1, c.length) * k / 2)); sh.push([cx - (d >> 1), cy - (d >> 1), cx - (d >> 1) + d, cy - (d >> 1) + d]); }
  else if (c.style === 3) { const R = G + L, ax = cx - R, ay = cy - R, bx = cx + R + p, by = cy + R + p; sh.push([ax, ay, bx, ay + T], [ax, by - T, bx, by], [ax, ay + T, ax + T, by - T], [bx - T, ay + T, bx, by - T]); if (c.dot) sh.push([x0, y0, x1, y1]); }
  else {
    const ring = (r, t, cl) => { const ro = r + p / 2, ri = Math.max(0, r - t + p / 2), s2 = 0.5 - p / 2; for (let y = -r - 1; y <= r + 1; y++) for (let x = -r - 1; x <= r + 1; x++) { const d = Math.hypot(x + s2, y + s2); if (d <= ro && d >= ri) out.push([cx + x, cy + y, cx + x + 1, cy + y + 1, cl]); } };
    if (O) ring(G + L + O, T + 2 * O, oc); ring(G + L, T, col);
    if (c.dot) { if (O) out.push([x0 - O, y0 - O, x1 + O, y1 + O, oc]); out.push([x0, y0, x1, y1, col]); }
    return out;
  }
  if (O) for (const s of sh) out.push([s[0] - O, s[1] - O, s[2] + O, s[3] + O, oc]);
  for (const s of sh) out.push([...s, col]);
  return out;
}
function drawScene(g, w, h) {
  const k = 8, cols = Math.ceil(w / k), rows = Math.ceil(h / k);
  const rnd = (x, y) => ((Math.sin(x * 12.9898 + y * 78.233) * 43758.5453) % 1 + 1) % 1;
  for (let y = 0; y < rows; y++) for (let x = 0; x < cols; x++) {
    const n = rnd(x, y); let c;
    if (chBg === 'sky') c = y < rows * 0.62 ? `hsl(205,70%,${66 - y * 0.4}%)` : y < rows * 0.68 ? (n > 0.5 ? '#5fa33c' : '#4f8f2f') : (n > 0.6 ? '#8a5a35' : '#7a4e2d');
    else if (chBg === 'grass') c = n > 0.66 ? '#6cb043' : n > 0.33 ? '#5d9c38' : '#4f8a2f';
    else if (chBg === 'dark') c = n > 0.9 ? '#4a4a52' : n > 0.5 ? '#2b2b31' : '#222227';
    else c = n > 0.7 ? '#ffffff' : n > 0.35 ? '#eef3f8' : '#dde6ef';
    g.fillStyle = c; g.fillRect(x * k, y * k, k, k);
  }
}
function renderCrosshair() {
  const cv = $('#chCanvas'), g = cv.getContext('2d');
  g.imageSmoothingEnabled = false;
  drawScene(g, cv.width, cv.height);
  // рисуем 1:1 для 1080p и увеличиваем ×2
  const off = document.createElement('canvas'); off.width = 134; off.height = 100; const og = off.getContext('2d');
  if (ch.enabled) for (const r of chRects(ch, 67, 50, 1080)) { og.fillStyle = r[4]; og.fillRect(r[0], r[1], r[2] - r[0], r[3] - r[1]); }
  g.drawImage(off, 0, 0, 400, 300);
  $('#chEnabled').checked = ch.enabled; $('#chOutline').checked = ch.outline; $('#chDot').checked = ch.dot; $('#chT').checked = ch.tStyle;
  for (const [k] of CH_SLIDERS) { $('#chs-' + k).value = ch[k]; $('#chv-' + k).textContent = ch[k]; }
  const hex = '#' + [ch.red, ch.green, ch.blue].map((v) => (v | 0).toString(16).padStart(2, '0')).join('');
  $('#chColor').value = hex;
  $$('#chColors button').forEach((b) => b.classList.toggle('on', b.dataset.c === `${ch.red},${ch.green},${ch.blue}`));
  $$('#chStyles button').forEach((b) => b.classList.toggle('on', +b.dataset.s === ch.style));
}
let chSaveT = 0;
function saveCrosshair() { renderCrosshair(); clearTimeout(chSaveT); chSaveT = setTimeout(() => api.setCrosshair(ch), 250); }
async function loadCrosshair() { try { const c = await api.getCrosshair(); if (c && c.length != null) ch = { ...CH_DEFAULT, ...c }; } catch {} renderCrosshair(); }

// коды прицела CS2 (CSGO-xxxxx-…)
function decodeCs2(code) {
  const D = 'ABCDEFGHJKLMNOPQRSTUVWXYZabcdefhijkmnopqrstuvwxyz23456789';
  const s = code.trim().replace(/^CSGO/, '').replace(/-/g, '');
  if (s.length !== 25) return null;
  let n = 0n; for (let i = s.length - 1; i >= 0; i--) { const v = D.indexOf(s[i]); if (v < 0) return null; n = n * 57n + BigInt(v); }
  const hex = n.toString(16).padStart(36, '0').slice(-36), b = []; for (let i = 0; i < 36; i += 2) b.push(parseInt(hex.slice(i, i + 2), 16));
  if ((b.slice(1).reduce((a, x) => a + x, 0) & 255) !== b[0]) return null;
  const pal = [[250, 50, 50], [50, 250, 50], [250, 250, 50], [50, 50, 250], [50, 250, 250]], ci = b[10] & 7, fl = b[13] >> 4;
  const [r, g, bl] = ci < 5 ? pal[ci] : [b[4], b[5], b[6]];
  return { enabled: true, style: 0, gap: ((b[2] << 24) >> 24) / 10, outlineThk: Math.max(0.5, b[3] / 2), red: r, green: g, blue: bl, alpha: fl & 4 ? b[7] : 255,
    outline: (b[10] & 8) !== 0, thickness: b[12] / 10, dot: (fl & 1) !== 0, tStyle: (fl & 8) !== 0, length: (((b[15] & 0x1f) << 8) + b[14]) / 10 };
}
function importCs2(code) {
  const c = decodeCs2(code);
  if (!c) { toast('Не похоже на код CS2. Нужен вид CSGO-xxxxx-xxxxx-xxxxx-xxxxx-xxxxx'); return false; }
  ch = { ...CH_DEFAULT, ...c }; saveCrosshair(); toast('Прицел импортирован ✔'); return true;
}
function bindCrosshair() {
  $('#chStyles').innerHTML = CH_STYLES.map((n, i) => `<button data-s="${i}">${n}</button>`).join('');
  $$('#chStyles button').forEach((b) => (b.onclick = () => { ch.style = +b.dataset.s; saveCrosshair(); }));
  $('#chSliders').innerHTML = CH_SLIDERS.map(([k, n, a, b, st]) => `<div class="ch-row"><b>${n}</b><input type="range" id="chs-${k}" min="${a}" max="${b}" step="${st}" /><input class="ch-num" id="chv-${k}" /></div>`).join('');
  for (const [k, , a, b] of CH_SLIDERS) {
    $('#chs-' + k).oninput = (e) => { ch[k] = +e.target.value; saveCrosshair(); };
    const num = $('#chv-' + k); num.textContent = '';
    num.onchange = (e) => { const v = Math.min(b, Math.max(a, +e.target.value || 0)); ch[k] = v; saveCrosshair(); };
    Object.defineProperty(num, 'textContent', { set(v) { if (document.activeElement !== num) num.value = v; } });
  }
  $('#chColors').innerHTML = CH_COLORS.map(([n, r, g, b]) => `<button title="${n}" data-c="${r},${g},${b}" style="background:rgb(${r},${g},${b})"></button>`).join('');
  $$('#chColors button').forEach((b) => (b.onclick = () => { [ch.red, ch.green, ch.blue] = b.dataset.c.split(',').map(Number); saveCrosshair(); }));
  $('#chColor').oninput = (e) => { const v = e.target.value; ch.red = parseInt(v.slice(1, 3), 16); ch.green = parseInt(v.slice(3, 5), 16); ch.blue = parseInt(v.slice(5, 7), 16); saveCrosshair(); };
  $('#chEnabled').onchange = (e) => { ch.enabled = e.target.checked; saveCrosshair(); };
  $('#chOutline').onchange = (e) => { ch.outline = e.target.checked; saveCrosshair(); };
  $('#chDot').onchange = (e) => { ch.dot = e.target.checked; saveCrosshair(); };
  $('#chT').onchange = (e) => { ch.tStyle = e.target.checked; saveCrosshair(); };
  $('#chReset').onclick = () => { ch = { ...CH_DEFAULT }; saveCrosshair(); };
  $('#chCopy').onclick = () => { api.copy(`Длина ${ch.length}, толщина ${ch.thickness}, зазор ${ch.gap}, обводка ${ch.outline ? ch.outlineThk : 'нет'}, точка ${ch.dot ? 'да' : 'нет'}, цвет ${ch.red},${ch.green},${ch.blue}, альфа ${ch.alpha}`); toast('Скопировано'); };
  $('#chImport').onclick = () => { if (importCs2($('#chCode').value)) $('#chCode').value = ''; };
  $('#chCode').onkeydown = (e) => { if (e.key === 'Enter') $('#chImport').click(); };
  $('#chPros').innerHTML = CH_PROS.map(([n, c]) => `<button data-code="${c}">${n}</button>`).join('');
  $$('#chPros button').forEach((b) => (b.onclick = () => importCs2(b.dataset.code)));
  $$('[data-chbg]').forEach((b) => (b.onclick = () => { chBg = b.dataset.chbg; $$('[data-chbg]').forEach((x) => x.classList.toggle('on', x === b)); renderCrosshair(); }));
}

// ---------- косметика ----------
const CAPES = [['none', 'Нет'], ['moglauncher', 'Hit Launcher'], ['galaxy', 'Галактика'], ['flame', 'Пламя'], ['ice', 'Лёд'], ['emerald', 'Изумруд'], ['sunset', 'Закат']];
const HATS = [['none', 'Нет'], ['cap_black', 'Чёрная кепка'], ['cap_white', 'Белая кепка'], ['cap_grey', 'Серая кепка'], ['cap_red', 'Красная кепка'], ['cap_black_back', 'Чёрная назад'], ['cap_white_back', 'Белая назад'], ['cap_purple', 'Фиолетовая кепка'], ['crown_ruby', 'Корона с рубинами'], ['crown_sapphire', 'Корона с сапфирами'], ['crown_amethyst', 'Корона с аметистами'], ['crown_royal', 'Королевская корона'], ['crown_royal_violet', 'Фиолетовая королевская'], ['crown_dark', 'Тёмная корона'], ['crown_dark2', 'Корона ночи'], ['crown_silver', 'Серебряная корона'], ['crown_ice', 'Ледяная корона'], ['crown_fire', 'Огненная корона'], ['hp_neon', 'Наушники неон'], ['hp_white', 'Белые наушники'], ['hp_purple', 'Фиолетовые наушники'], ['hp_star', 'Наушники со звездой'], ['hp_star_white', 'Белые со звездой'], ['hp_gamer_red', 'Игровые красные'], ['hp_gamer_white', 'Игровые белые'], ['ears_black', 'Ушки чёрные'], ['ears_white', 'Ушки белые'], ['crown3d', 'Корона (гладкая)'], ['halo3d', 'Нимб'], ['horns', 'Рожки'], ['cat_ears', 'Ушки (гладкие)'], ['china_hat', 'Шляпа'], ['witch_hat', 'Ведьма'], ['cowboy_hat', 'Ковбой'], ['beanie', 'Бини'], ['mouse_ears', 'Мышь'], ['top_hat', 'Цилиндр']];
const BACKS = [['none', 'Нет'], ['wings_angel', 'Крылья ангела'], ['wings_black', 'Чёрные крылья'], ['wings_fire', 'Огненные крылья'], ['wings_mech', 'Мех-крылья'], ['wings_mech_white', 'Белые мех-крылья'], ['wings_bat', 'Крылья мыши'], ['wings_dragon', 'Крылья дракона'], ['wings_void', 'Крылья бездны'], ['wings_ice', 'Ледяные крылья'], ['cape_void', 'Плащ бездны'], ['bp_black', 'Чёрный рюкзак'], ['bp_white', 'Белый рюкзак'], ['bp_red', 'Красный рюкзак'], ['bp_purple', 'Рюкзак с короной'], ['bp_gold', 'Чёрно-золотой рюкзак'], ['bp_lava', 'Лавовый рюкзак'], ['bp_medic', 'Аптечка'], ['bp_slime', 'Слайм-рюкзак'], ['bp_panda', 'Рюкзак-панда'], ['tail_fox', 'Хвост лисы'], ['tail_wolf', 'Хвост волка'], ['angel_wings', 'Ангел (гладкие)'], ['dragon_wings', 'Дракон (гладкие)'], ['bat_wings', 'Летучая мышь (гладкие)'], ['demon_wings', 'Демон'], ['butterfly_wings', 'Бабочка'], ['katana', 'Катана'], ['backpack', 'Рюкзак (старый)']];
const NECKS = [['none', 'Нет'], ['scarf_red', 'Красный шарф'], ['scarf_black', 'Чёрный шарф'], ['scarf_long', 'Длинный шарф'], ['bandana_red', 'Бандана красная'], ['bandana_black', 'Бандана чёрная'], ['chain_gold', 'Золотая цепь'], ['chain_silver', 'Серебряная цепь'], ['chain_black', 'Чётки с крестом'], ['poncho_black', 'Чёрная накидка'], ['poncho_white', 'Белая накидка']];
const PETS = [['none', 'Нет'], ['pet_panda', 'Панда'], ['pet_bear', 'Мишка'], ['pet_penguin', 'Король-пингвин'], ['pet_duck', 'Утка с цепью'], ['pet_frog', 'Король-лягушка'], ['pet_cat', 'Белый котик'], ['pet_slime', 'Слайм'], ['pet_dragon', 'Дракончик'], ['pet_angel', 'Ангелочек'], ['pet_devil', 'Чертёнок']];
let cos = { cape: 'moglauncher', hat: 'none', back: 'none', neck: 'none', pet: 'none' }, cosViewer = null;
function capeUrl(id) { return id && id !== 'none' ? `capes/${id}.png` : null; }
const appliedCapes=new WeakMap();
function applyCapeTo(viewer,id) {
  if (!viewer || appliedCapes.get(viewer)===id) return;
  appliedCapes.set(viewer,id);
  const url=capeUrl(id);
  if (!url) {viewer.resetCape();return;}
  const img=new Image();
  img.onload=()=>{
    if(appliedCapes.get(viewer)!==id)return;
    viewer.loadCape(img);
    // В маленьком превью HD-текстуры сглаживаем, пиксельные плащи оставляем без фильтра.
    if(img.naturalWidth>64 && viewer.capeTexture){
      viewer.capeTexture.magFilter=1006; // THREE.LinearFilter
      viewer.capeTexture.minFilter=1008; // THREE.LinearMipmapLinearFilter
      viewer.capeTexture.needsUpdate=true;
    }
  };
  img.onerror=()=>{ if(appliedCapes.get(viewer)===id){viewer.resetCape();appliedCapes.delete(viewer);} };
  img.src=url;
}
function renderCosmetics() {
  const fresh=(state.capeCollection||[]).map(c=>[c.id,c.title,true]);
  const all=[CAPES[0],...fresh,...CAPES.slice(1)];
  $('#capeTitle').textContent=cos.cape==='none' ? 'Без плаща' : all.find(([id])=>cos.cape===id)?.[1] || 'Свой плащ';
  if (!$('#capeGrid').childElementCount){
    $('#capeGrid').innerHTML=all.map(([id,name,hd])=>`<button class="cos-item" data-cape="${esc(id)}">
      ${id==='none'?'<span class="none">✕</span>':`<canvas class="${hd?'hd':''}" data-capeimg="${esc(id)}"></canvas>`}<b>${esc(name)}</b><small>${hd?'Коллекция Hit':'Базовый'}</small></button>`).join('');
    $$('[data-capeimg]').forEach(c=>{
      const img=new Image();
      img.onload=()=>{
        const scale=img.naturalWidth/64;
        c.width=10*scale;c.height=16*scale;
        c.getContext('2d').drawImage(img,scale,scale,c.width,c.height,0,0,c.width,c.height);
      };
      img.src=capeUrl(c.dataset.capeimg);
    });
  }
  $$('[data-cape]').forEach(b=>{
    const active=b.dataset.cape===cos.cape;
    b.classList.toggle('on',active);b.setAttribute('aria-pressed',String(active));
  });
  if (cos.hat === 'crown') cos.hat = 'crown3d'; if (cos.hat === 'halo') cos.hat = 'halo3d';
  const item3d = (attr, cur) => ([id, name]) => `<button class="cos-item ${cur === id ? 'on' : ''}" data-${attr}="${id}">${id === 'none' ? '<span class="none">✕</span>' : `<img class="cos3d" src="cos/${id}.png" alt="">`}<b>${name}</b><small>${id === 'none' ? 'Бесплатно' : '3D'}</small></button>`;
  $('#hatGrid').innerHTML = HATS.map(item3d('hat', cos.hat)).join('');
  $('#backGrid').innerHTML = BACKS.map(item3d('back', cos.back)).join('');
  $('#neckGrid').innerHTML = NECKS.map(item3d('neck', cos.neck)).join('');
  $('#petGrid').innerHTML = PETS.map(item3d('pet', cos.pet)).join('');
  $$('[data-back]').forEach((b) => (b.onclick = () => { cos.back = b.dataset.back; saveCos(); }));
  $$('[data-neck]').forEach((b) => (b.onclick = () => { cos.neck = b.dataset.neck; saveCos(); }));
  $$('[data-pet]').forEach((b) => (b.onclick = () => { cos.pet = b.dataset.pet; saveCos(); }));
  $$('[data-cape]').forEach((b) => (b.onclick = () => { cos.cape = b.dataset.cape; saveCos(); }));
  $$('[data-hat]').forEach((b) => (b.onclick = () => { cos.hat = b.dataset.hat; saveCos(); }));
  applyCapeTo(cosViewer, cos.cape); applyCapeTo(skinViewer, cos.cape);
}
async function saveCos() {
  renderCosmetics();
  try {
    await api.setCosmetic({...cos});
    state.settings.cosmetic={...cos};
    hitToasts.show('Косметика сохранена для следующего запуска Hit','success','wardrobe');
  } catch(e) { toast(errText(e),true);await loadCosmetics(); }
}
async function loadCosmetics() {
  try { cos = { ...cos, ...(await api.getCosmetic()) }; } catch {}
  if (!cosViewer && window.skinview3d) {
    try {
      cosViewer = createViewer({ canvas: $('#cos3d'), width: 320, height: 420 });
      fitViewer(cosViewer);
      cosViewer.zoom = 0.87; cosViewer.fov = 40;
      if(!reducedMotion.matches){cosViewer.animation = new skinview3d.WalkingAnimation(); cosViewer.animation.speed = 0.45;}
      cosViewer.playerObject.rotation.y = Math.PI * 0.91;
      cosViewer.controls.enableZoom = false;
      cosViewer.controls.enablePan = false;
    } catch (e) { console.warn('cos', e); }
  }
  if(cosViewer)loadPlayer(cosViewer).catch(e=>console.warn('Превью',e));
  pause3d();
  renderCosmetics();
}

// ---------- бинды ----------
// код клавиши браузера → код GLFW (как в игре); кнопки мыши — 1000 + номер кнопки GLFW
function glfwCode(e) {
  const c = e.code;
  let m;
  if ((m = c.match(/^Key([A-Z])$/))) return m[1].charCodeAt(0);
  if ((m = c.match(/^Digit(\d)$/))) return 48 + +m[1];
  if ((m = c.match(/^F(\d{1,2})$/))) return 289 + +m[1];
  if ((m = c.match(/^Numpad(\d)$/))) return 320 + +m[1];
  const T = { Space: 32, Quote: 39, Comma: 44, Minus: 45, Period: 46, Slash: 47, Semicolon: 59, Equal: 61, BracketLeft: 91, Backslash: 92, BracketRight: 93, Backquote: 96,
    Enter: 257, Tab: 258, Backspace: 259, Insert: 260, Delete: 261, ArrowRight: 262, ArrowLeft: 263, ArrowDown: 264, ArrowUp: 265, PageUp: 266, PageDown: 267, Home: 268, End: 269,
    CapsLock: 280, NumpadDecimal: 330, NumpadDivide: 331, NumpadMultiply: 332, NumpadSubtract: 333, NumpadAdd: 334, NumpadEnter: 335,
    ShiftLeft: 340, ControlLeft: 341, AltLeft: 342, ShiftRight: 344, ControlRight: 345, AltRight: 346 };
  return T[c] ?? null;
}
function keyLabel(e) {
  const c = e.code;
  const R = { Space: 'Пробел', ShiftLeft: 'Лев. Shift', ShiftRight: 'Прав. Shift', ControlLeft: 'Лев. Ctrl', ControlRight: 'Прав. Ctrl', AltLeft: 'Лев. Alt', AltRight: 'Прав. Alt',
    ArrowUp: '↑', ArrowDown: '↓', ArrowLeft: '←', ArrowRight: '→', Backquote: '`', CapsLock: 'Caps Lock' };
  if (R[c]) return R[c];
  return c.replace(/^Key|^Digit/, '').replace(/^Numpad/, 'Num ');
}
const MOUSE_NAMES = { 2: 'Колёсико', 3: 'Мышь: назад', 4: 'Мышь: вперёд' };
const PRESETS = ['/home', '/spawn', '/sethome', '/tpaccept', '/kit start', '/ec', '/feed', '/heal', '/warp pvp', '/fix'];
let capturing = -1;
function codeLabel(code) { // для биндов, изменённых в игре
  if (code == null) return '';
  if (code >= 1000) return MOUSE_NAMES[code - 1000] || 'Мышь ' + (code - 999);
  if (code >= 65 && code <= 90) return String.fromCharCode(code);
  if (code >= 48 && code <= 57) return String(code - 48);
  if (code >= 290 && code <= 314) return 'F' + (code - 289);
  if (code >= 320 && code <= 329) return 'Num ' + (code - 320);
  return { 32: 'Пробел', 340: 'Лев. Shift', 344: 'Прав. Shift', 341: 'Лев. Ctrl', 345: 'Прав. Ctrl', 342: 'Лев. Alt', 346: 'Прав. Alt', 258: 'Tab', 280: 'Caps Lock', 96: '`' }[code] || 'Клавиша ' + code;
}
function saveBinds() { api.setState({ binds: state.binds }); }
function renderBinds() {
  state.binds = state.binds || [];
  $('#bindList').innerHTML = state.binds.map((b, i) => `<div class="bind">
      <button class="keycap ${capturing === i ? 'wait' : ''}" data-bkey="${i}">${capturing === i ? 'Нажми клавишу…' : esc(b.key || codeLabel(b.code) || 'Выбрать клавишу')}</button>
      <input data-btext="${i}" value="${esc(b.text || '')}" placeholder="/home или текст в чат" maxlength="256" />
      <button class="x" data-bdel="${i}" title="Удалить">✕</button>
    </div>`).join('') || '<p class="hint">Биндов пока нет — добавь первый.</p>';
  $$('[data-bkey]').forEach((b) => (b.onclick = (e) => { e.stopPropagation(); capturing = +b.dataset.bkey; renderBinds(); }));
  $$('[data-btext]').forEach((inp) => (inp.oninput = () => { state.binds[+inp.dataset.btext].text = inp.value; saveBinds(); }));
  $$('[data-bdel]').forEach((b) => (b.onclick = () => { state.binds.splice(+b.dataset.bdel, 1); capturing = -1; saveBinds(); renderBinds(); }));
}
function setBindKey(code, label) {
  if (capturing < 0) return;
  const clash = state.binds.findIndex((b, i) => i !== capturing && b.code === code);
  state.binds[capturing].code = code; state.binds[capturing].key = label;
  capturing = -1; saveBinds(); renderBinds();
  if (clash >= 0) toast('На этой клавише уже есть бинд — сработают оба');
  if ([87, 65, 83, 68, 32, 69, 81, 340, 341].includes(code)) toast('Эта клавиша занята в игре (ходьба, прыжок, инвентарь…) — лучше выбрать другую', true);
}
function bindBinds() {
  document.addEventListener('keydown', (e) => {
    if (capturing < 0) return;
    e.preventDefault();
    if (e.code === 'Escape') { capturing = -1; renderBinds(); return; }
    const code = glfwCode(e);
    if (code == null) return toast('Эту клавишу нельзя назначить', true);
    setBindKey(code, keyLabel(e));
  }, true);
  document.addEventListener('mousedown', (e) => {
    if (capturing < 0 || !e.target.closest('.keycap')) return;
    const glfw = { 1: 2, 3: 3, 4: 4 }[e.button];
    if (glfw == null) return; // левую и правую кнопку не назначаем — ими играют
    e.preventDefault(); e.stopPropagation();
    setBindKey(1000 + glfw, MOUSE_NAMES[glfw]);
  }, true);
  $('#bindAdd').onclick = () => { state.binds.push({ code: null, key: '', text: '' }); capturing = state.binds.length - 1; saveBinds(); renderBinds(); };
  $('#bindPresets').innerHTML = PRESETS.map((p) => `<button data-preset="${esc(p)}">${esc(p)}</button>`).join('');
  $$('[data-preset]').forEach((b) => (b.onclick = () => { state.binds.push({ code: null, key: '', text: b.dataset.preset }); capturing = state.binds.length - 1; saveBinds(); renderBinds(); }));
  renderBinds();
}

// ---------- ник ----------
async function saveNick() {
  const n = $('#nickInput').value.trim();
  if (state.account && n === state.account.name) return;
  await useNick(n);
}

async function refreshMap() {
  const control=$('#minimapOn'), info=$('#mapInfo'), button=$('#mapBind');
  try{
    const status=await api.mapInfo();
    control.disabled=!status.available;
    control.checked=!!status.enabled;
    info.textContent=status.text;
    button.hidden=!status.unbound;
    button.disabled=gameRunning;
  }catch(e){info.textContent=errText(e);control.disabled=true;button.hidden=true;}
}
// ---------- события ----------
function bind() {
  $$('[data-win]').forEach((b) => (b.onclick = () => api.win(b.dataset.win)));
  $$('.nav').forEach((b) => (b.onclick = () => go(b.dataset.page)));
  $$('[data-goto]').forEach((b) => (b.onclick = () => go(b.dataset.goto)));
  $$('[data-launch]').forEach((b) => (b.onclick = () => launch()));
  $$('[data-clean]').forEach(b=>b.onclick=()=>launch(null,true));
  $('#mapRules').onclick=()=>api.openUrl('https://forum.funtime.su/thread865396');
  $('#capeLicence').onclick=()=>api.openUrl('https://github.com/tabler/tabler-icons/tree/c85b1d2a4cb0ec82b50c72473d04876f6dcffe42');
  dropToggle($('#vselBtn'), fillVersionMenu);
  dropToggle($('#srvBtn'), fillServerMenu);
  dropToggle($('#accBtn'), fillAccMenu);
  dropToggle($('#bellBtn'), fillBell);
  $('#openGameBtn').onclick = () => api.openGame();
  $('#openFolder').onclick = () => api.openFolder();
  $('#openRoot').onclick = () => api.openFolder();

  $('#nickInput').onchange = saveNick;
  $('#nickInput').onkeydown = (e) => { if (e.key === 'Enter') e.target.blur(); };

  $('#quick-add-server').onclick=()=>{go('play');$('#serverIp').focus();};
  $('#friendSearch').oninput = renderFriends;
  $('#myIdBtn').onclick = copyMyId; $('#myIdCopy2').onclick = copyMyId; $('#myIdCopy3').onclick = copyMyId;
  $('#addFriend2').onsubmit = async (e) => { e.preventDefault(); if (await addFriendRaw($('#friendName2').value.trim())) $('#friendName2').value = ''; };
  $$('[data-ftab]').forEach((b) => (b.onclick = () => { $$('[data-ftab]').forEach((x) => x.classList.toggle('active', x === b)); state.ftab = b.dataset.ftab; renderFriends(); }));
  $('#addFriend').onsubmit = async (e) => {
    e.preventDefault();
    const form = $('#addFriend');
    if (!form.classList.contains('open')) { form.classList.add('open'); $('#friendName').focus(); return; }
    const raw = $('#friendName').value.trim();
    if (!raw) { form.classList.remove('open'); return; }
    if (await addFriendRaw(raw)) { $('#friendName').value = ''; form.classList.remove('open'); }
  };
  async function addFriendRaw(raw) {
    if (!raw) return false;
    // можно вставить ID друга (MOG-…) или просто ник
    const n = raw.includes('-') ? idToNick(raw) : raw;
    if (!n) { toast('Неверный код — проверь, что скопирован целиком', true); return false; }
    if (!/^[A-Za-z0-9_]{3,16}$/.test(n)) { toast('Ник: 3–16 символов, латиница, цифры и _', true); return false; }
    if (state.account && n.toLowerCase() === state.account.name.toLowerCase()) { toast('Это твой собственный код', true); return false; }
    if (state.friends.some((f) => f.name.toLowerCase() === n.toLowerCase())) { toast('Этот друг уже добавлен', true); return false; }
    if(!await saveRoster([...state.friends,{name:n}]))return false;
    toast(`${n} добавлен в друзья. Чтобы он видел тебя, пусть добавит твой код: ${state.account ? nickToId(state.account.name) : ''}`);
    return true;
  }
  $('#addServer').onsubmit = async (e) => {
    e.preventDefault();
    const name = $('#serverName').value.trim() || $('#serverIp').value.trim();
    const ip = $('#serverIp').value.trim();
    if (!/^[A-Za-z0-9.\-]+(:\d{1,5})?$/.test(ip)) return toast('Неверный IP сервера', true);
    state.servers.push({ name, ip }); await api.setState({ servers: state.servers });
    $('#serverName').value = $('#serverIp').value = ''; refreshServers();
  };

  $('#msLogin').onclick = async () => {
    try { state.account = await api.loginMicrosoft(); renderAccount(); toast('Вход выполнен!'); }
    catch { toast('Вход отменён или не удался', true); }
  };
  $('#offlineLogin').onsubmit = (e) => { e.preventDefault(); useNick($('#offlineName').value.trim()); };
  $('#logout').onclick = async () => { state.account = await api.logout(); renderAccount(); };

  const ram = $('#ram');
  ram.value = state.settings.ram; $('#ramVal').textContent = ram.value + ' ГБ';
  ram.oninput = () => ($('#ramVal').textContent = ram.value + ' ГБ');
  ram.onchange = () => { state.settings.ram = +ram.value; api.setState({ settings: state.settings }); };
  $('#minimapOn').onchange = async e => {
    const next={...state.settings,minimap:e.target.checked};
    try {await api.setState({settings:next});state.settings=next;hitToasts.show('Настройка карты применится при следующем запуске','success','map-toggle');}
    catch(error){toast(errText(error),true);}
    await refreshMap();
  };
  $('#mapBind').onclick=async()=>{
    try{const keys=await api.mapBind();toast('Масштаб карты · '+keys);await refreshMap();}
    catch(error){toast(errText(error),true);}
  };
  $('#deathMarks').checked = state.settings.deathMarks !== false;
  $('#deathMarks').onchange = (e) => { state.settings.deathMarks = e.target.checked; api.setState({ settings: state.settings }); toast(e.target.checked ? 'Метки смерти будут показываться' : 'Метки смерти уберутся при следующем запуске игры'); };
  $('#visualsToggle').checked = state.settings.visuals;
  $('#visualsToggle').onchange = (e) => { state.settings.visuals = e.target.checked; api.setState({ settings: state.settings }).then(refreshMap); };
  $('#shadersToggle').checked = state.settings.shaders === true;
  $('#shadersToggle').onchange = (e) => { state.settings.shaders = e.target.checked; api.setState({ settings: state.settings }); toast(e.target.checked ? 'Шейдеры включатся при запуске' : 'Шейдеры выключены — включатся обратно только тут'); };
  const seg = (id, get, set) => {
    const box = $('#' + id);
    const paint = () => box.querySelectorAll('button').forEach((b) => b.classList.toggle('on', b.dataset.val === get()));
    box.querySelectorAll('button').forEach((b) => (b.onclick = () => { set(b.dataset.val); api.setState({ settings: state.settings }); paint(); }));
    paint();
  };
  seg('afterLaunch', () => state.settings.afterLaunch || 'stay', (v) => { state.settings.afterLaunch = v; state.settings.closeOnLaunch = false; });
  seg('fpsBoost', () => state.settings.fpsBoost || 'auto', (v) => (state.settings.fpsBoost = v));
  seg('winMode', () => (state.settings.fullscreen ? 'full' : 'window'), (v) => (state.settings.fullscreen = v === 'full'));
  $('#resW').value = state.settings.width || 1280; $('#resH').value = state.settings.height || 720;
  const saveRes = () => {
    state.settings.width = Math.min(7680, Math.max(640, +$('#resW').value || 1280));
    state.settings.height = Math.min(4320, Math.max(480, +$('#resH').value || 720));
    api.setState({ settings: state.settings });
  };
  $('#resW').onchange = saveRes; $('#resH').onchange = saveRes;

  $('#appVer').textContent = state.appVersion;
  if (state.updatesOn) {
    $('#checkUpd').hidden=false;
    $('#updState').textContent='Обновления скачиваются автоматически. Установку подтверждаешь ты.';
    $('#checkUpd').onclick=manualCheck;
    window.addEventListener('online',()=>api.checkUpdate().catch(()=>{}));
    api.updateStatus?.().then(showUpdate).catch(()=>{});
  }
  $('#updLater').onclick=()=>{postponedVersion=updateInfo?.version;$('#updBar').hidden=true;};
  $('#updBtn').onclick=async()=>{
    if(updateInfo?.phase==='error')return manualCheck();
    if(updateInfo?.phase!=='ready')return;
    $('#updBtn').disabled=true;
    try{await api.installUpdate(updateInfo.version);}
    catch(e){$('#updBtn').disabled=false;$('#updNotes').textContent=errText(e);toast(errText(e),true);}
  };

  $$('[data-mtab]').forEach((t) => (t.onclick = () => {
    modTab = t.dataset.mtab; $$('[data-mtab]').forEach((x) => x.classList.toggle('active', x === t)); loadMods();
  }));
  $('#modSearch').onclick = () => { modQuery = $('#modQuery').value.trim(); modTab = 'catalog'; $$('[data-mtab]').forEach((x) => x.classList.toggle('active', x.dataset.mtab === 'catalog')); loadMods(); };
  $('#modQuery').onkeydown = (e) => { if (e.key === 'Enter') $('#modSearch').onclick(); };
  $('#modMore').onclick = () => loadMods(true);
  $('#openMods').onclick = () => api.openMods();
  bindCrosshair();
  bindBinds();
}

(async function init() {
  state = await api.getState();
  connectFriends();updateWire(state.friendSync||{lan:true});
  if(state.gameSession){gameRunning=state.gameSession.phase!=='idle';reflectGame(state.gameSession);}
  HitDeck.mount();initArt(); bind();
  renderVersions(); initCatalog(); renderAccount(); renderFriends(); renderServers(); renderNews();
  initSkin();HitDeck.pause();HitGlass.sync();
  $$('.nav').forEach((b) => (b.dataset.tip = b.textContent.trim()));
  try { $('#brandCrown').src = $('#logoCrown').src; $('#brandVer').textContent = state.appVersion || ''; } catch {}
  if (hasGame()&&window.initAssistant) try { initAssistant(); } catch (e) { console.warn('assistant', e); }
  refreshServers();
  setInterval(()=>{if(!document.hidden&&!gameRunning&&!$('#licGate,#licAdm,#hit-studio:not([hidden])'))refreshServers();},60000); // раз в минуту проверяем, где друзья
})();
// ширина поля ника по тексту
function fitNickname(){
 const i=$('#nickInput'),ctx=(fitNickname.ctx??=document.createElement('canvas').getContext('2d'));
 ctx.font='650 16px Inter, sans-serif';
 i.style.width=Math.ceil(Math.min(174,Math.max(47,ctx.measureText(i.value || 'Ник').width+6)))+'px';
}
$('#nickInput').addEventListener('input',fitNickname);
document.fonts.ready.then(fitNickname);

// панель «Сборки»
(() => {
  const q = document.getElementById('verSearch'); if (!q) return;
  q.addEventListener('input', () => renderVersions());
  document.getElementById('verFolder').onclick = () => api.openFolder();
  document.getElementById('verImport').onclick = () => document.getElementById('bundleImport').click();
  document.getElementById('verCreate').onclick = () => document.querySelector('#page-versions .catalog:not(.bundle)').scrollIntoView({ behavior: 'smooth' });
})();

// ---- загрузка скина: превью с эффектом появления ----
(() => {
  let v = null;
  const show = (src, slim) => { try {
    if (!v) { v = window.skinUploadViewer = createViewer({ canvas: $('#skUp3d'), width: 380, height: 440 }); v.zoom = 0.8; v.fov = 40; v.controls.enableZoom = false; }
    pause3d();v.loadSkin(src, { model: slim ? 'slim' : 'default' }).then(() => { v.animation = reducedMotion.matches?null:hitIntroAnimation(); }).catch(()=>toast('Не удалось показать скин',true));
  } catch {} };
  const refresh = () => api.skinGet().then((sk) => {$('#skUpSlim').checked=!!sk?.slim;show(sk?.png||defaultSkin(),sk?.slim)}).catch(() => show(defaultSkin()));
  window.addEventListener('mog:page', (e) => { if (e.detail === 'skin') refresh(); });
  $('#skUpBtn').onclick = () => $('#skUpFile').click();
  $('#skUpFile').onchange = () => {
    const f = $('#skUpFile').files[0]; if (!f) return;
    const r = new FileReader();
    r.onload = () => {
      const img = new Image();
      img.onload = async () => {
        if (img.width !== 64 || (img.height !== 64 && img.height !== 32)) return toast('Нужен скин 64×64 (как в Minecraft)', true);
        const c = document.createElement('canvas'); c.width = 64; c.height = 64; const g = c.getContext('2d'); g.drawImage(img, 0, 0);
        const d = g.getImageData(0, 0, 64, 64).data;
        try { const saved=await api.skinSave({ name: f.name.replace(/\.png$/i, ''), png: c.toDataURL('image/png'), rgba: Array.from(d), slim: $('#skUpSlim').checked }); if(saved?.blocked)return toast(saved.blocked,true);toast('Скин загружен');refresh();HitDeck.dress();HitDeck.avatar(); }
        catch (e) { toast('Не получилось: ' + (e.message || e), true); }
        $('#skUpFile').value = '';
      };
      img.src = r.result;
    };
    r.readAsDataURL(f);
  };
  $('#skUpOff').onclick = async () => { await api.skinSave(null); toast('Восстановлен стандартный облик');refresh();HitDeck.dress();HitDeck.avatar(); };
})();
api.onNav?.((p) => { if(hasGame()&&['voice','music','assistant'].includes(p))go(p); });
