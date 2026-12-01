// Доступ по ключу. Ключ = данные (id + срок) + подпись Ed25519 админа. Сервер не нужен.
const crypto = require('crypto'), fs = require('fs'), path = require('path');
const PUB = crypto.createPublicKey({ key: Buffer.from('MCowBQYDK2VwAyEA4B9ph43JFRDLBsNEj9BaNews56VLa7+mAGF6lKl/YsU=', 'base64'), format: 'der', type: 'spki' });
const B32 = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
function enc(buf) { let bits = 0, v = 0, o = ''; for (const b of buf) { v = (v << 8) | b; bits += 8; while (bits >= 5) { o += B32[(v >>> (bits - 5)) & 31]; bits -= 5; } } if (bits) o += B32[(v << (5 - bits)) & 31]; return o; }
function dec(s) { let bits = 0, v = 0; const o = []; for (const ch of s) { const i = B32.indexOf(ch); if (i < 0) throw 0; v = ((v << 5) | i) & 0xffff; bits += 5; if (bits >= 8) { o.push((v >>> (bits - 8)) & 255); bits -= 8; } } return Buffer.from(o); }
const DAY = 86400000;
function parse(key) {
  try {
    const raw = dec(String(key).toUpperCase().replace(/^MOG/, '').replace(/[^A-Z0-9]/g, ''));
    const data = raw.subarray(0, 8), sig = raw.subarray(8, 72);
    if (sig.length !== 64 || !crypto.verify(null, data, PUB, sig)) return null;
    const exp = data.readUInt32BE(4);
    return { id: data.readUInt32BE(0), forever: exp === 0xffffffff, exp: exp === 0xffffffff ? 0 : exp * DAY };
  } catch { return null; }
}
module.exports = (dir) => {
  const file = path.join(dir, 'license.json'), admFile = path.join(dir, 'mog-admin.key');
  const admin = () => { try { return crypto.createPrivateKey(fs.readFileSync(admFile)); } catch { return null; } };
  function status() {
    if (admin()) return { ok: true, admin: true, forever: true };
    let k; try { k = JSON.parse(fs.readFileSync(file, 'utf8')).key; } catch { return { ok: false }; }
    const p = parse(k); if (!p) return { ok: false };
    if (!p.forever && Date.now() > p.exp) return { ok: false, expired: true };
    return { ok: true, forever: p.forever, exp: p.exp };
  }
  function activate(key) {
    const p = parse(key); if (!p) return { ok: false, err: 'Неверный ключ' };
    if (!p.forever && Date.now() > p.exp) return { ok: false, err: 'Срок ключа истёк' };
    fs.writeFileSync(file, JSON.stringify({ key: String(key).trim() })); return status();
  }
  function generate(days, count = 1) {
    const pk = admin(); if (!pk) throw new Error('нет админ-ключа');
    const out = [];
    for (let i = 0; i < Math.min(50, count); i++) {
      const d = Buffer.alloc(8); d.writeUInt32BE(crypto.randomBytes(4).readUInt32BE(0), 0);
      d.writeUInt32BE(days ? Math.floor((Date.now() + days * DAY) / DAY) + 1 : 0xffffffff, 4);
      const s = enc(Buffer.concat([d, crypto.sign(null, d, pk)]));
      out.push('MOG-' + s.match(/.{1,6}/g).join('-'));
    }
    return out;
  }
  return { status, activate, generate, logout: () => { try { fs.unlinkSync(file); } catch {} } };
};
