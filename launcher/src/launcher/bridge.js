// Связь с модом в игре по 127.0.0.1 (только этот компьютер): музыка и голосовой чат.
// Мод раз в 200 мс шлёт POST /sync со своим состоянием, в ответ получает команды.
const http = require('http');
const crypto = require('crypto');
const media = require('./media');

let server = null, port = 0;
let token = crypto.randomBytes(12).toString('hex');
const modQ = []; const aiQ = []; // ответы помощника для игры
function aiOut(r) { if (r && typeof r.t === 'string') { aiQ.push({ t: r.t.slice(0, 1500), a: Array.isArray(r.a) ? r.a.slice(0, 6) : [] }); while (aiQ.length > 20) aiQ.shift(); } } // изменения модулей для игры: [id, ключ, значение]
let state = { music: { playing: false, title: '' }, speaking: [], voiceReady: false };
const outQ = [];
let onSync = () => {};

function start(cb) {
  onSync = cb || onSync;
  if (server) return Promise.resolve(port);
  return new Promise((resolve,reject) => {
    server = http.createServer((req, res) => {
      if (req.method !== 'POST' || req.url !== '/sync' || req.headers['x-mog'] !== token) { res.writeHead(403); res.end(); return; }
      let body = '';
      req.on('data', (c) => { body += c; if (body.length > 2e6) req.destroy(); });
      req.on('end', () => {
        if(req.headers['x-mog']!==token){res.writeHead(403);res.end();return;}
        let g = null;
        try { g = JSON.parse(body); } catch {}
        const music = pickMusic();
        // кнопки ⏮ ⏯ ⏭ из игры: если сейчас показана музыка компьютера (Яндекс Музыка и т.д.) — управляем ею
        if (g && Array.isArray(g.cmd) && music.system) {
          g.cmd = g.cmd.filter((c) => !media.command(c === 'pause' || c === 'play' ? 'toggle' : c));
        }
        if (g) { try { onSync(g); } catch {} }
        const out = outQ.splice(0, 20);
        const mods = modQ.splice(0, 50);
        const ai = aiQ.splice(0, 5);
        res.writeHead(200, { 'Content-Type': 'application/json' });
        res.end(JSON.stringify({ ...state, music, out, mods, ai }));
      });
    });
    server.on('error',e=>{server=null;port=0;reject(e);});
    server.listen(0, '127.0.0.1', () => { port = server.address().port; resolve(port); });
  });
}
// Музыка лаунчера важнее, если она играет; иначе — то, что играет на компьютере.
function pickMusic() {
  const own = state.music || {};
  const sys = media.get();
  if (own.has && (own.playing || !sys.has || !sys.playing)) return own;
  if (sys.has) return { has: true, playing: !!sys.playing, title: sys.title, artist: sys.artist, pos: sys.pos || 0, dur: sys.dur || 0, source: sys.source, art: sys.art || '', system: true };
  return own.art ? { ...own, art: artFile(own.art) } : own;
}
// Обложка трека лаунчера: скачиваем картинку один раз во временную папку, мод читает файл.
const fs = require('fs'), os = require('os'), path = require('path');
const arts = new Map();
function artFile(url) {
  if (!/^https:\/\//.test(url)) return '';
  if (arts.has(url)) return arts.get(url);
  arts.set(url, '');
  const f = path.join(os.tmpdir(), 'hit-art-' + crypto.createHash('md5').update(url).digest('hex').slice(0, 10) + '.img');
  if (fs.existsSync(f)) { arts.set(url, f); return f; }
  const get = (u, n) => require('https').get(u, { timeout: 8000 }, (r) => {
    if (r.statusCode >= 300 && r.statusCode < 400 && r.headers.location && n < 3) { r.resume(); return get(r.headers.location, n + 1); }
    if (r.statusCode !== 200) { r.resume(); return; }
    const chunks = []; let size = 0;
    r.on('data', (c) => { size += c.length; if (size < 3e6) chunks.push(c); });
    r.on('end', () => { try { fs.writeFileSync(f, Buffer.concat(chunks)); arts.set(url, f); } catch {} });
  }).on('error', () => {});
  get(url, 0);
  if (arts.size > 200) arts.delete(arts.keys().next().value);
  return '';
}
const fileText = () => `${port} ${token}`;
function modSet(id, key, val) { modQ.push([String(id), String(key), String(val)]); while (modQ.length > 200) modQ.shift(); }
function setState(s) { state = { ...state, ...s }; }
function queue(to, body) { outQ.push([to, body]); if (outQ.length > 300) outQ.splice(0, outQ.length - 300); }
function reset(){
  token=crypto.randomBytes(12).toString('hex');
  outQ.length=modQ.length=aiQ.length=0;
  state={music:{playing:false,title:''},speaking:[],voiceReady:false};
}
module.exports = { pickMusic, start, reset, fileText, setState, queue, modSet, aiOut };
