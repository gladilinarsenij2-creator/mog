// Мини-NBT: чтение/запись servers.dat, чтобы серверы из лаунчера появлялись в «Сетевой игре».
function read(buf) {
  let o = 0;
  const u8 = () => buf.readInt8(o++);
  const i16 = () => { const v = buf.readInt16BE(o); o += 2; return v; };
  const i32 = () => { const v = buf.readInt32BE(o); o += 4; return v; };
  const str = () => { const n = buf.readUInt16BE(o); o += 2; const s = buf.toString('utf8', o, o + n); o += n; return s; };
  function payload(t) {
    switch (t) {
      case 1: return { t, v: u8() };
      case 2: return { t, v: i16() };
      case 3: return { t, v: i32() };
      case 4: { const v = buf.readBigInt64BE(o); o += 8; return { t, v }; }
      case 5: { const v = buf.readFloatBE(o); o += 4; return { t, v }; }
      case 6: { const v = buf.readDoubleBE(o); o += 8; return { t, v }; }
      case 7: { const n = i32(); const v = buf.subarray(o, o + n); o += n; return { t, v }; }
      case 8: return { t, v: str() };
      case 9: { const et = u8(); const n = i32(); const v = []; for (let i = 0; i < n; i++) v.push(payload(et)); return { t, et, v }; }
      case 10: { const v = {}; for (;;) { const ct = u8(); if (ct === 0) break; const name = str(); v[name] = payload(ct); } return { t, v }; }
      case 11: { const n = i32(); const v = []; for (let i = 0; i < n; i++) v.push(i32()); return { t, v }; }
      case 12: { const n = i32(); const v = []; for (let i = 0; i < n; i++) { v.push(buf.readBigInt64BE(o)); o += 8; } return { t, v }; }
      default: throw new Error('bad nbt tag ' + t);
    }
  }
  const t = u8(); str();
  return payload(t);
}

function write(tag) {
  const parts = [];
  const b = (n, f) => { const x = Buffer.alloc(n); f(x); parts.push(x); };
  const str = (s) => { const d = Buffer.from(s, 'utf8'); b(2, (x) => x.writeUInt16BE(d.length)); parts.push(d); };
  function payload(p) {
    switch (p.t) {
      case 1: return b(1, (x) => x.writeInt8(p.v));
      case 2: return b(2, (x) => x.writeInt16BE(p.v));
      case 3: return b(4, (x) => x.writeInt32BE(p.v));
      case 4: return b(8, (x) => x.writeBigInt64BE(p.v));
      case 5: return b(4, (x) => x.writeFloatBE(p.v));
      case 6: return b(8, (x) => x.writeDoubleBE(p.v));
      case 7: b(4, (x) => x.writeInt32BE(p.v.length)); return parts.push(Buffer.from(p.v));
      case 8: return str(p.v);
      case 9: b(1, (x) => x.writeInt8(p.v.length ? p.et : 0)); b(4, (x) => x.writeInt32BE(p.v.length)); return p.v.forEach(payload);
      case 10: for (const [k, c] of Object.entries(p.v)) { b(1, (x) => x.writeInt8(c.t)); str(k); payload(c); } return b(1, (x) => x.writeInt8(0));
      case 11: b(4, (x) => x.writeInt32BE(p.v.length)); return p.v.forEach((n) => b(4, (x) => x.writeInt32BE(n)));
      case 12: b(4, (x) => x.writeInt32BE(p.v.length)); return p.v.forEach((n) => b(8, (x) => x.writeBigInt64BE(n)));
    }
  }
  b(1, (x) => x.writeInt8(10)); str(''); payload(tag);
  return Buffer.concat(parts);
}

// Добавляет серверы лаунчера в servers.dat, не трогая серверы, которые игрок добавил в игре сам
function syncServers(file, servers) {
  const fs = require('fs');
  let root = { t: 10, v: {} };
  try { if (fs.existsSync(file)) root = read(fs.readFileSync(file)); } catch { root = { t: 10, v: {} }; }
  if (!root.v.servers) root.v.servers = { t: 9, et: 10, v: [] };
  const list = root.v.servers.v;
  root.v.servers.et = 10;
  for (const s of servers) {
    const ex = list.find((e) => e.v.ip && e.v.ip.v.toLowerCase() === s.ip.toLowerCase());
    if (ex) ex.v.name = { t: 8, v: s.name };
    else list.unshift({ t: 10, v: { name: { t: 8, v: s.name }, ip: { t: 8, v: s.ip }, acceptTextures: { t: 1, v: 1 } } });
  }
  fs.writeFileSync(file, write(root));
}

module.exports = { read, write, syncServers };
