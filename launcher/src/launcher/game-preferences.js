const fs = require('fs');
const path = require('path');

function applyGamePreferences(gameDir, { fpsLimit, vsync }) {
  const values = new Map();
  if (Number.isInteger(fpsLimit) && fpsLimit >= 30 && fpsLimit <= 260) {
    values.set('maxFps', String(fpsLimit));
  }
  if (vsync === 'on' || vsync === 'off') values.set('enableVsync', String(vsync === 'on'));
  if (!values.size) return;

  const file = path.join(gameDir, 'options.txt');
  const current = fs.readFileSync(file, 'utf8');
  const overrides = [...values].map(([key, value]) => `${key}:${value}`);
  const lines = current.split(/\r?\n/).filter((line) => !values.has(line.split(':', 1)[0]));
  const next = [...lines.filter((line, i) => line || i < lines.length - 1), ...overrides, ''].join('\n');
  if (next !== current) fs.writeFileSync(file, next);
}

module.exports = { applyGamePreferences };
