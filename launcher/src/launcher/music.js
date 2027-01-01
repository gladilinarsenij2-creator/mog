// Музыка: Audius (бесплатные полные треки от самих авторов) и интернет-радио (radio-browser.info).
// Всё легально и без ключей. Треки по названию — из Audius, «топы» — тренды Audius и топ-радиостанции.
const UA = { 'User-Agent': 'MogLauncher/2.9' };
let host = null;
async function j(url) { const r = await fetch(url, { headers: UA, signal: AbortSignal.timeout(12000) }); if (!r.ok) throw new Error('HTTP ' + r.status); return r.json(); }
async function audius() {
  if (host) return host;
  try { const d = await j('https://api.audius.co'); host = d.data[Math.floor(Math.random() * Math.min(3, d.data.length))]; }
  catch { host = 'https://discoveryprovider.audius.co'; }
  return host;
}
const trackOut = (h) => (t) => ({
  kind: 'track', id: t.id, title: t.title, artist: (t.user && t.user.name) || '', duration: t.duration || 0,
  art: (t.artwork && (t.artwork['150x150'] || t.artwork['480x480'])) || '', url: `${h}/v1/tracks/${t.id}/stream?app_name=MogLauncher`, genre: t.genre || ''
});
async function audiusSearch(q, limit = 60) {
  const h = await audius();
  const d = await j(`${h}/v1/tracks/search?query=${encodeURIComponent(q)}&limit=${limit}&app_name=MogLauncher`);
  return (d.data || []).filter((t) => t.is_streamable !== false).slice(0, limit).map(trackOut(h));
}
// iTunes Search API: официальные 30-секундные фрагменты почти любой песни (бесплатно, без ключа)
async function itunes(q, limit = 30) {
  const d = await j(`https://itunes.apple.com/search?term=${encodeURIComponent(q)}&media=music&entity=song&limit=${limit}&country=RU`);
  return (d.results || []).filter((t) => t.previewUrl).map((t) => ({
    kind: 'track', id: 'it' + t.trackId, title: t.trackName + ' · 30 сек', artist: t.artistName || '', duration: 30,
    art: (t.artworkUrl100 || '').replace('100x100', '150x150'), url: t.previewUrl, genre: t.primaryGenreName || ''
  }));
}
// общий поиск: полные треки (Audius) + фрагменты любых песен (iTunes)
async function search(q, limit = 60) {
  const [a, i] = await Promise.allSettled([audiusSearch(q, limit), itunes(q, 30)]);
  const full = a.value || [], prev = (i.value || []).filter((p) => !full.some((f) => f.title.toLowerCase() === p.title.replace(' · 30 сек', '').toLowerCase() && f.artist.toLowerCase() === p.artist.toLowerCase()));
  if (!full.length && !prev.length) throw (a.reason || i.reason || new Error('нет результатов'));
  return [...full, ...prev];
}
async function trending(genre, time = 'week') {
  const h = await audius();
  const d = await j(`${h}/v1/tracks/trending?time=${time}&limit=100&app_name=MogLauncher${genre ? '&genre=' + encodeURIComponent(genre) : ''}`);
  return (d.data || []).slice(0, 100).map(trackOut(h));
}
// несколько запросов сразу, без повторов — чтобы подборка была большой
async function many(queries, extra = []) {
  const all = await Promise.allSettled([...queries.map((q) => audiusSearch(q, 50)), ...extra]);
  const seen = new Set(), out = [];
  for (const r of all) for (const t of r.value || []) { const k = (t.title + '|' + t.artist).toLowerCase(); if (t.duration >= 75 && t.duration <= 480 && !seen.has(k) && !seen.has(t.id)) { seen.add(k); seen.add(t.id); out.push(t); } }
  return out;
}
const RB = ['https://de1.api.radio-browser.info', 'https://fi1.api.radio-browser.info', 'https://nl1.api.radio-browser.info'];
async function rb(path) {
  let err;
  for (const b of RB) { try { return await j(b + path); } catch (e) { err = e; } }
  throw err;
}
const radioOut = (s) => ({ kind: 'radio', id: s.stationuuid, title: s.name.trim(), artist: [s.country, (s.tags || '').split(',').slice(0, 2).join(', ')].filter(Boolean).join(' · '), art: s.favicon || '', url: s.url_resolved || s.url, duration: 0 });
async function radio({ q, tag, country }) {
  const p = new URLSearchParams({ limit: '40', hidebroken: 'true', order: 'clickcount', reverse: 'true' });
  if (q) p.set('name', q); if (tag) p.set('tag', tag); if (country) p.set('countrycode', country);
  const d = await rb('/json/stations/search?' + p);
  const seen = new Set();
  return d.filter((s) => s.url_resolved && !seen.has(s.name.trim().toLowerCase()) && seen.add(s.name.trim().toLowerCase())).map(radioOut);
}
// подборки на главной вкладки «Музыка»
async function chart(id) {
  const rad = async (o, n) => { try { return (await radio(o)).slice(0, n); } catch { return []; } };
  switch (id) {
    case 'ru': return many(['Отпусти меня SEREBRO','ЭКСПОНАТ MIA BOYKA','ТАКОЙ ЖЕ nkeeei','Феникс BEARWOLF','Я тебя бум бум бум','Miyagi Эндшпиль','Скриптонит','Макс Корж','Элджей','Jony','HammAli Navai','Люся Чеботина','Zivert','Баста','Мот','Artik Asti','Клава Кока','Монеточка','Макс Барских','Тима Белорусских','Niletto','Дора','Егор Крид','Мари Краймбрери','Лолита','Ленинград','Кино Цой','Эльбрус Джанмирзоев']);
    case 'world': { const [w, m] = await Promise.allSettled([trending('', 'week'), trending('', 'month')]); return dedupe([...(w.value || []), ...(m.value || [])]); }
    case 'phonk': return [...await rad({ tag: 'phonk' }, 5), ...await many(['phonk', 'phonk 2025', 'phonk remix', 'aggressive phonk', 'house phonk', 'phonk slowed'])];
    case 'drift': return many(['drift phonk', 'brazilian phonk', 'funk brasileiro', 'montagem', 'automotivo', 'drift']);
    case 'rurap': return many(['русский рэп', 'russian rap', 'russian trap', 'рэп', 'хип хоп', 'russian drill']);
    case 'rap': return dedupe([...await trending('Hip-Hop/Rap'), ...await many(['trap', 'drill', 'rap'])]);
    case 'gym': return many(['gym phonk', 'workout', 'hardstyle', 'gym motivation', 'pvp music', 'gaming music', 'nightcore']);
    case 'edm': return dedupe([...await trending('Electronic'), ...await many(['edm', 'dubstep', 'bass house', 'drum and bass'])]);
    case 'lofi': return [...await rad({ tag: 'lofi' }, 4), ...await many(['lofi', 'lofi hip hop', 'chill beats', 'study music'])];
    case 'rock': return dedupe([...await trending('Rock'), ...await many(['rock', 'metal', 'punk', 'alternative'])]);
    case 'pop': return dedupe([...await trending('Pop'), ...await many(['pop', 'dance pop', 'tiktok'])]);
    case 'hits': return many(['Blinding Lights','Shape of You','Stay Kid Laroi','As It Was','Flowers Miley','Believer','Heat Waves','Levitating','Unholy','Calm Down','Cupid','Espresso','Die With A Smile','Starboy','Lose Yourself','Sunflower','Industry Baby','Bad Habits','Dance Monkey','The Nights Avicii','In My Blood','Nothing Left Kygo','Without Me Eminem','Mockingbird','Numb Linkin Park','Smells Like Teen Spirit']);
    case 'radio': return [...await rad({ country: 'RU' }, 40), ...await rad({ tag: 'top 40' }, 20), ...await rad({ tag: 'hits' }, 20), ...await rad({ tag: 'phonk' }, 10)];
    default: return [];
  }
}
function dedupe(list) { const s = new Set(); return list.filter((t) => !s.has(t.id) && s.add(t.id)); }
module.exports = { search, trending, radio, chart };
