// Музыка MogLauncher: поиск, подборки, радио, плеер внизу окна. Играет и во время игры.
(function () {
  const $ = (s) => document.querySelector(s);
  const audio = $('#audio');
  let list = [], idx = -1, src = 'track', lastChart = null;
  const store = (k, v) => { try { if (v === undefined) return JSON.parse(localStorage.getItem(k) || 'null'); localStorage.setItem(k, JSON.stringify(v)); } catch { return null; } };
  let fav = store('mog.fav') || [];
  audio.volume = (store('mog.vol') ?? 70) / 100;
  const esc = (s) => String(s || '').replace(/[&<>"]/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' }[c]));
  const time = (s) => (!isFinite(s) || s <= 0 ? '—' : Math.floor(s / 60) + ':' + String(Math.floor(s % 60)).padStart(2, '0'));

  function render(items, title) {
    list = items; viewTitle = title; $('#muTitle').textContent = title;
    const cur = idx >= 0 && window.MogMusic.current;
    $('#muList').innerHTML = items.length ? items.map((t, i) => `
      <div class="mu-row ${cur && cur.id === t.id ? 'on' : ''}" data-i="${i}">
        <span class="mu-n">${i + 1}</span>
        <img src="${esc(t.art)}" alt="" />
        <div class="mu-t"><b>${esc(t.title)}</b><small>${t.kind === 'radio' ? '📻 ' : ''}${esc(t.artist)}</small></div>
        <span class="mu-d">${t.kind === 'radio' ? 'эфир' : time(t.duration)}</span>
        <button class="mu-fav" data-fav="${i}">${fav.some((f) => f.id === t.id) ? '♥' : '♡'}</button>
      </div>`).join('') : '<p class="hint">Ничего не нашлось. Попробуй другое название или переключи «Треки / Радио».</p>';
    $('#muList').querySelectorAll('img').forEach((im) => (im.onerror = () => (im.style.visibility = 'hidden')));
    $('#muList').querySelectorAll('.mu-row').forEach((r) => (r.onclick = (e) => { if (e.target.dataset.fav === undefined) play(+r.dataset.i); }));
    $('#muList').querySelectorAll('[data-fav]').forEach((b) => (b.onclick = () => toggleFav(list[+b.dataset.fav], b)));
  }
  function loading(t) { $('#muTitle').textContent = t; $('#muList').innerHTML = '<div class="mu-load"><i></i><i></i><i></i></div>'; }
  async function run(fn, title) {
    loading('Загружаю…'); loadingNow = true;
    try { render(await fn(), title); } catch (e) { $('#muList').innerHTML = `<p class="hint">Не загрузилось (${esc(e.message)}). Проверь интернет и попробуй ещё раз.</p>`; $('#muTitle').textContent = title; }
    loadingNow = false;
  }
  function toggleFav(t, btn) {
    if (!t) return;
    const i = fav.findIndex((f) => f.id === t.id);
    if (i >= 0) fav.splice(i, 1); else fav.unshift(t);
    store('mog.fav', fav.slice(0, 300));
    if (btn) btn.textContent = i >= 0 ? '♡' : '♥';
    syncFavBtn();
  }
  function syncFavBtn() { const c = window.MogMusic.current; $('#plFav').textContent = c && fav.some((f) => f.id === c.id) ? '♥' : '♡'; }

  function play(i) {
    if(!hasGame())return;
    if (i < 0 || i >= list.length) return;
    idx = i; const t = list[i];
    window.MogMusic.current = t; window.MogMusic.queue = list;
    audio.src = t.url; audio.play().catch(() => toast('Этот трек не играет — попробуй другой', true));
    $('#player').hidden = false; document.body.classList.add('has-player');
    $('#plTitle').textContent = t.title; $('#plArtist').textContent = t.artist;
    $('#plArt').src = t.art || ''; $('#plArt').style.visibility = t.art ? 'visible' : 'hidden';
    $('#plSeek').disabled = t.kind === 'radio';
    document.querySelectorAll('.mu-row').forEach((r) => r.classList.toggle('on', +r.dataset.i === i && list === window.MogMusic.queue));
    syncFavBtn();
  }
  function next(d = 1) { const q = window.MogMusic.queue || list; if (!q.length) return; list = q; play((idx + d + q.length) % q.length); }
  function toggle() { if (!audio.src) return; if (audio.paused) audio.play().catch(() => {}); else audio.pause(); }
  function stop() { audio.pause(); audio.removeAttribute('src'); audio.load(); window.MogMusic.current = null; idx = -1; $('#player').hidden = true; document.body.classList.remove('has-player'); }
  let viewTitle = '', loadingNow = false;
  // команды из игры (меню правого Shift и островок)
  async function command(c) {
    const [k, ...rest] = c.split(':'); const v = rest.join(':');
    if (k === 'toggle') { if (!audio.src && list.length) play(0); else toggle(); }
    else if (k === 'next') next(1);
    else if (k === 'prev') (audio.currentTime > 4 ? (audio.currentTime = 0) : next(-1));
    else if (k === 'stop') stop();
    else if (k === 'vol') { audio.volume = Math.max(0, Math.min(1, +v || 0)); $('#plVol').value = Math.round(audio.volume * 100); store('mog.vol', Math.round(audio.volume * 100)); }
    else if (k === 'play') { window.MogMusic.queue = list; play(+v); }
    else if (k === 'search') { $('#muQuery').value = v; src = 'track'; await run(() => api.musicSearch(v), 'Поиск: ' + v); }
    else if (k === 'chart') { const b = document.querySelector(`#muChips [data-chart="${v}"]`); if (b) b.click(); }
  }

  audio.addEventListener('play', () => ($('#plPlay').textContent = '⏸'));
  audio.addEventListener('pause', () => ($('#plPlay').textContent = '▶'));
  audio.addEventListener('ended', () => next(1));
  let fails = 0;
  audio.addEventListener('playing', () => (fails = 0));
  audio.addEventListener('error', () => { if (window.MogMusic.current && ++fails < 4) setTimeout(() => { if(hasGame()&&window.MogMusic.current)next(1); }, 800); });
  audio.addEventListener('timeupdate', () => {
    $('#plCur').textContent = window.MogMusic.current && window.MogMusic.current.kind === 'radio' ? 'эфир' : time(audio.currentTime);
    $('#plDur').textContent = time(audio.duration);
    if (isFinite(audio.duration) && audio.duration > 0 && !seeking) $('#plSeek').value = Math.round((audio.currentTime / audio.duration) * 1000);
  });
  let seeking = false;
  $('#plSeek').oninput = () => (seeking = true);
  $('#plSeek').onchange = (e) => { seeking = false; if (isFinite(audio.duration)) audio.currentTime = (e.target.value / 1000) * audio.duration; };
  $('#plVol').value = Math.round(audio.volume * 100);
  $('#plVol').oninput = (e) => { audio.volume = e.target.value / 100; store('mog.vol', +e.target.value); };
  $('#plPlay').onclick = toggle; $('#plNext').onclick = () => next(1); $('#plPrev').onclick = () => (audio.currentTime > 4 ? (audio.currentTime = 0) : next(-1));
  $('#plFav').onclick = () => toggleFav(window.MogMusic.current);
  $('#plStop').onclick = () => stop();

  // поиск и подборки
  let timer;
  window.addEventListener('hit:end-session',()=>{
    clearTimeout(timer);
    if(window.MogMusic.current)stop();
  });
  const doSearch = () => { const q = $('#muQuery').value.trim(); if (q.length < 2) return; document.querySelectorAll('#muChips button').forEach((b) => b.classList.remove('on'));
    run(() => (src === 'radio' ? api.musicRadio(q) : api.musicSearch(q)), (src === 'radio' ? 'Радио: ' : 'Поиск: ') + q); };
  $('#muQuery').oninput = () => { clearTimeout(timer); timer = setTimeout(doSearch, 450); };
  $('#muQuery').onkeydown = (e) => { if (e.key === 'Enter') { clearTimeout(timer); doSearch(); } };
  document.querySelectorAll('#muSrc button').forEach((b) => (b.onclick = () => { src = b.dataset.src; document.querySelectorAll('#muSrc button').forEach((x) => x.classList.toggle('on', x === b)); doSearch(); }));
  const TITLES = { ru: 'Топ России — хиты и популярные артисты', world: 'Топ мира — тренды недели и месяца', phonk: 'Фонк', drift: 'Дрифт-фонк и бразильский фонк', rurap: 'Русский рэп', rap: 'Рэп — тренды', gym: 'Для катки: фонк, хардстайл, гейминг', pop: 'Поп — тренды', edm: 'Электроника', hits: 'Мировые хиты', radio: 'Интернет-радио', lofi: 'Lo-fi для игры', rock: 'Рок и метал', fav: 'Избранное' };
  document.querySelectorAll('#muChips button').forEach((b) => (b.onclick = () => {
    document.querySelectorAll('#muChips button').forEach((x) => x.classList.toggle('on', x === b));
    lastChart = b.dataset.chart;
    if (lastChart === 'fav') return render(fav, TITLES.fav + (fav.length ? '' : ' — нажми ♡ у трека'));
    run(() => api.musicChart(lastChart), TITLES[lastChart]);
  }));

  window.MogMusic = { current: null, queue: [], toggle, next, command, state: () => {
    const c = window.MogMusic.current;
    return { playing: !!audio.src && !audio.paused, has: !!c, title: c ? c.title : '', artist: c ? c.artist : '', art: c ? (c.art || '') : '',
      pos: audio.currentTime || 0, dur: isFinite(audio.duration) ? audio.duration : 0, vol: audio.volume,
      index: c ? list.findIndex((t) => t.id === c.id) : -1, loading: loadingNow, resultsTitle: viewTitle,
      results: list.slice(0, 150).map((t) => [t.title, t.artist, t.kind]) };
  } };
  window.initMusic = () => { if (!lastChart) document.querySelector('#muChips [data-chart="phonk"]').click(); };
})();
