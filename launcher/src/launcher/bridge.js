// Связь с модом в игре по 127.0.0.1 (только этот компьютер): музыка и голосовой чат.
// Мод раз в 200 мс шлёт POST /sync со своим состоянием, в ответ получает команды.
const http = require('http');
const crypto = require('crypto');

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
        try { onSync(JSON.parse(body)); } catch {}
        const out = outQ.splice(0, 20);
        res.writeHead(200, { 'Content-Type': 'application/json' });
        res.end(JSON.stringify({ ...state, out }));
      });
    });
    server.listen(0, '127.0.0.1', () => { port = server.address().port; resolve(port); });
  });
}
const fileText = () => `${port} ${token}`;
function setState(s) { state = { ...state, ...s }; }
function queue(to, body) { outQ.push([to, body]); if (outQ.length > 300) outQ.splice(0, outQ.length - 300); }
module.exports = { start, fileText, setState, queue };
