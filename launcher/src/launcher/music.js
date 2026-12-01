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
async function search(q) {
  const h = await audius();
  const d = await j(`${h}/v1/tracks/search?query=${encodeURIComponent(q)}&app_name=MogLauncher`);
  return (d.data || []).filter((t) => t.is_streamable !== false).slice(0, 40).map(trackOut(h));
}
async function trending(genre) {
  const h = await audius();
  const d = await j(`${h}/v1/tracks/trending?time=week&app_name=MogLauncher${genre ? '&genre=' + encodeURIComponent(genre) : ''}`);
  return (d.data || []).slice(0, 40).map(trackOut(h));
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
  switch (id) {
    case 'ru': return radio({ country: 'RU' });                       // самые популярные радиостанции России (хиты)
    case 'world': return trending('');                                // тренды недели
    case 'phonk': { const [a, b] = await Promise.allSettled([search('phonk'), radio({ tag: 'phonk' })]); return [...(b.value || []).slice(0, 6), ...(a.value || [])]; }
    case 'rap': return trending('Hip-Hop/Rap');
    case 'edm': return trending('Electronic');
    case 'lofi': { const [a, b] = await Promise.allSettled([search('lofi'), radio({ tag: 'lofi' })]); return [...(b.value || []).slice(0, 4), ...(a.value || [])]; }
    case 'rock': return trending('Rock');
    case 'pop': return trending('Pop');
    case 'hits': return radio({ tag: 'top 40' });
    default: return [];
  }
}
module.exports = { search, trending, radio, chart };
