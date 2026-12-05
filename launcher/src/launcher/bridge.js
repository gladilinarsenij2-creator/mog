// Связь с модом в игре по 127.0.0.1 (только этот компьютер): музыка и голосовой чат.
// Мод раз в 200 мс шлёт POST /sync со своим состоянием, в ответ получает команды.
const http = require('http');
const crypto = require('crypto');
const media = require('./media');

let server = null, port = 0;
const token = crypto.randomBytes(12).toString('hex');
let state = { music: { playing: false, title: '' }, speaking: [], voiceReady: false };
const outQ = [];
let onSync = () => {};

function start(cb) {
  onSync = cb || onSync;
  if (server) return Promise.resolve(port);
  return new Promise((resolve) => {
    server = http.createServer((req, res) => {
      if (req.method !== 'POST' || req.url !== '/sync' || req.headers['x-mog'] !== token) { res.writeHead(403); res.end(); return; }
      let body = '';
      req.on('data', (c) => { body += c; if (body.length > 2e6) req.destroy(); });
      req.on('end', () => {
        let g = null;
        try { g = JSON.parse(body); } catch {}
        const music = pickMusic();
        // кнопки ⏮ ⏯ ⏭ из игры: если сейчас показана музыка компьютера (Яндекс Музыка и т.д.) — управляем ею
        if (g && Array.isArray(g.cmd) && music.system) {
          g.cmd = g.cmd.filter((c) => !media.command(c === 'pause' || c === 'play' ? 'toggle' : c));
        }
        if (g) { try { onSync(g); } catch {} }
        const out = outQ.splice(0, 20);
        res.writeHead(200, { 'Content-Type': 'application/json' });
        res.end(JSON.stringify({ ...state, music, out }));
      });
    });
    server.listen(0, '127.0.0.1', () => { port = server.address().port; resolve(port); });
  });
}
// Музыка лаунчера важнее, если она играет; иначе — то, что играет на компьютере.
function pickMusic() {
  const own = state.music || {};
  const sys = media.get();
  if (own.has && (own.playing || !sys.has || !sys.playing)) return own;
  if (sys.has) return { has: true, playing: !!sys.playing, title: sys.title, artist: sys.artist, pos: sys.pos || 0, dur: sys.dur || 0, source: sys.source, system: true };
  return own;
}
const fileText = () => `${port} ${token}`;
function setState(s) { state = { ...state, ...s }; }
function queue(to, body) { outQ.push([to, body]); if (outQ.length > 300) outQ.splice(0, outQ.length - 300); }
module.exports = { pickMusic, start, fileText, setState, queue };
