'use strict';

const fs = require('node:fs');
const path = require('node:path');
const { createHash, randomUUID } = require('node:crypto');
const Zip = require('adm-zip');

const formats = {
  '1.21.11': [75, 0],
  '26.2': [88, 0],
  '26.3': [97, 1]
};
const downloads = [
  '!talismans  indication.zip', '!talismans.indication.zip',
  'RP by MISHAMBOO.zip', 'Рп флюгерка.zip', 'GoldenHero67.zip'
];
const catalog = [
  ['Талисманы · вариант 1', 'ycuhef', '#fb808a', 'balanced'],
  ['Талисманы · вариант 2', 'ycuhef', '#c4a0ff', 'balanced'],
  ['MISHAMBOO', 'MISHAMBOO', '#8bdcfe', 'balanced'],
  ['РП Флюгерка', 'spores · Fukkatsu', '#c9acff', 'beauty'],
  ['GoldenHero67', 'haronRP', '#f0ce84', 'low']
];

const prefix = 'assets/minecraft/';
const suitableTexture = /^assets\/minecraft\/textures\/(?:item\/(?:[a-z0-9_]+|funtime\/items\/talisman_[a-z0-9_]+)\.png|entity\/equipment\/(?:humanoid|humanoid_leggings)\/[a-z0-9_]+\.png|gui\/sprites\/hud\/(?:heart\/[a-z0-9_]+|hotbar(?:_selection|_offhand_(?:left|right))?|armor_(?:empty|half|full)|food_(?:empty|half|full)(?:_hunger)?|experience_bar_(?:background|progress))\.png)$/;
const maxFileSize = 64 * 1024 * 1024;
const packName = /^file\/Hit-(?:style|talisman)-[a-f0-9]{64}\.zip$/;
const hashPattern = /^[a-f0-9]{64}$/;
const pngMagic = Buffer.from('89504e470d0a1a0a', 'hex');

function readEntry(zip, name, limit) {
  const entry = zip.getEntry(name);
  if (!entry || entry.isDirectory || !entry.header.size || entry.header.size > limit)
    return null;
  const bytes = entry.getData();
  if (bytes.length !== entry.header.size || bytes.length > limit)
    throw Error('Размер файла внутри ZIP не совпадает');
  return bytes;
}

function readJson(zip, name) {
  const bytes = readEntry(zip, name, 65536);
  return bytes ? JSON.parse(bytes.toString('utf8').replace(/^\uFEFF/, '')) : null;
}

function isTexture(bytes) {
  if (!bytes || bytes.length < 33 || !bytes.subarray(0, 8).equals(pngMagic)) return false;
  const width = bytes.readUInt32BE(16);
  const height = bytes.readUInt32BE(20);
  return bytes.toString('ascii', 12, 16) === 'IHDR' &&
    width > 0 && height > 0 && width <= 2048 && height <= 2048 && width * height <= 2097152;
}

function validAnimation(animation, texture) {
  if (!animation || typeof animation !== 'object') return false;
  const width = texture.readUInt32BE(16);
  const height = texture.readUInt32BE(20);
  const cellWidth = animation.width ?? (animation.height ? width : Math.min(width, height));
  const cellHeight = animation.height ?? (animation.width ? height : Math.min(width, height));
  if (![cellWidth, cellHeight].every(n => Number.isInteger(n) && n > 0) ||
      width % cellWidth || height % cellHeight) return false;
  const frameCount = (width / cellWidth) * (height / cellHeight);
  if (frameCount < 2) return false;
  if (animation.frametime != null && (!Number.isInteger(animation.frametime) || animation.frametime < 1))
    return false;
  return animation.frames == null || (Array.isArray(animation.frames) &&
    animation.frames.every(frame => {
      const index = typeof frame === 'number' ? frame : frame?.index;
      return Number.isInteger(index) && index >= 0 && index < frameCount &&
        (frame?.time == null || (Number.isInteger(frame.time) && frame.time > 0));
    }));
}

function inspect(file) {
  const stat = fs.lstatSync(file);
  if (!stat.isFile() || stat.size > maxFileSize || !file.toLowerCase().endsWith('.zip'))
    throw Error('Нужен ZIP-пак размером до 64 МБ');
  const bytes = fs.readFileSync(file);
  if (bytes.length > maxFileSize) throw Error('ZIP больше 64 МБ');
  const zip = new Zip(bytes);
  const entries = zip.getEntries();
  if (entries.length > 5000 || new Set(entries.map(entry => entry.entryName)).size !== entries.length)
    throw Error('Слишком много файлов или есть повторяющиеся пути');
  const meta = readJson(zip, 'pack.mcmeta')?.pack;
  if (!meta || typeof meta !== 'object') throw Error('В корне ZIP нет pack.mcmeta');
  const name = path.basename(file);
  const known = catalog[downloads.indexOf(name)];
  const output = new Zip();
  let total = 0;
  let textures = 0;
  const previews = [];
  for (const entry of entries) {
    const asset = entry.entryName;
    if (!suitableTexture.test(asset)) continue;
    const texture = readEntry(zip, asset, 2 * 1024 * 1024);
    if (!isTexture(texture)) continue;
    total += texture.length;
    if (total > maxFileSize) throw Error('Слишком много текстур в паке');
    output.addFile(asset, texture);
    textures++;
    try {
      const animation = readJson(zip, asset + '.mcmeta')?.animation;
      if (validAnimation(animation, texture))
        output.addFile(asset + '.mcmeta', Buffer.from(JSON.stringify({ animation })));
    } catch { /* Отдельная сломанная анимация не мешает загрузить текстуру. */ }
  }

  const original = readJson(zip, 'overlay_1_21_6_plus/' + prefix + 'items/totem_of_undying.json')?.model;
  const talismans = [];
  if (original?.type === 'range_dispatch' && original?.property === 'custom_model_data' && Array.isArray(original.entries)) {
    for (const entry of original.entries.slice(0, 32)) {
      if (!Number.isInteger(entry.threshold) || entry.threshold < 0 || entry.threshold > 10000) continue;
      const match = /^(?:minecraft:)?funtime\/items\/(talisman_[a-z0-9_]+)$/.exec(entry.model?.model);
      if (!match) continue;
      const name = match[1];
      const texture = 'item/funtime/items/' + name;
      const asset = prefix + 'textures/' + texture + '.png';
      if (!output.getEntry(asset)) continue;
      const model = 'item/hit_talismans/' + name;
      output.addFile(prefix + 'models/' + model + '.json', Buffer.from(JSON.stringify({
        parent: 'minecraft:item/generated', textures: { layer0: 'minecraft:' + texture }
      })));
      talismans.push({ threshold: entry.threshold, model: { type: 'minecraft:model', model: 'minecraft:' + model } });
      if (previews.length < 3) previews.push(asset);
    }
    const fallback = { type: 'minecraft:model', model: 'minecraft:item/totem_of_undying' };
    if (talismans.length) {
      // Сохраняем пропуски порогов, чтобы отсутствующая текстура не меняла соседний талисман.
      const byThreshold = new Map(talismans.map(entry => [entry.threshold, entry.model]));
      const mapped = original.entries.slice(0, 32)
        .filter(entry => Number.isInteger(entry.threshold) && entry.threshold >= 0 && entry.threshold <= 10000)
        .map(entry => ({ threshold: entry.threshold, model: byThreshold.get(entry.threshold) || fallback }))
        .sort((a, b) => a.threshold - b.threshold);
      output.addFile(prefix + 'items/totem_of_undying.json', Buffer.from(JSON.stringify({
        model: { type: 'minecraft:range_dispatch', property: 'minecraft:custom_model_data', index: 0, entries: mapped, fallback }
      })));
    }
  }

  if (!textures) throw Error('Не найдены поддерживаемые текстуры предметов, брони или HUD');
  if (!talismans.length) {
    for (const asset of [
      'item/diamond_sword', 'item/netherite_sword', 'item/golden_apple',
      'item/totem_of_undying', 'item/ender_pearl', 'gui/sprites/hud/hotbar'
    ]) {
      const full = prefix + 'textures/' + asset + '.png';
      if (output.getEntry(full)) previews.push(full);
      if (previews.length === 4) break;
    }
  }
  const cover = readEntry(zip, 'pack.png', 512 * 1024);
  if (isTexture(cover)) {
    output.addFile('pack.png', cover);
    if (previews.length === 0) previews.push('pack.png');
  }
  const title = known?.[0] || name.slice(0, -4).slice(0, 70);
  const author = known?.[1] || '';
  const record = {
    id: createHash('sha256').update(bytes).digest('hex'),
    title, author, color: known?.[2] || '#b2a1ff', scene: known?.[3] || 'balanced',
    kind: talismans.length ? 'talisman' : 'style', textures, models: talismans.length, previews
  };
  return { record, output };
}

function atomicFile(file, content) {
  const temp = file + '.' + randomUUID() + '.tmp';
  try {
    fs.writeFileSync(temp, content, { flag: 'wx' });
    fs.renameSync(temp, file);
  } finally {
    fs.rmSync(temp, { force: true });
  }
}

function importPack(library, file) {
  const { record, output } = inspect(file);
  fs.mkdirSync(library, { recursive: true });
  const base = path.join(library, record.id);
  if (!fs.existsSync(base + '.json') && readLibrary(library).length >= 40)
    throw Error('Библиотека заполнена');
  atomicFile(base + '.zip', output.toBuffer());
  atomicFile(base + '.json', JSON.stringify(record));
  return record;
}

function readLibrary(library) {
  if (!fs.existsSync(library)) return [];
  const records = [];
  for (const file of fs.readdirSync(library).filter(file => /^[a-f0-9]{64}\.json$/.test(file)).slice(0, 40)) {
    try {
      const id = file.slice(0, -5);
      const entry = path.join(library, file);
      if (!fs.lstatSync(entry).isFile() || fs.statSync(entry).size > 8192) continue;
      const record = JSON.parse(fs.readFileSync(entry, 'utf8'));
      if (record.id === id && ['style', 'talisman'].includes(record.kind)) records.push(record);
    } catch { /* Пропускаем запись, если она повреждена. */ }
  }
  return records.sort((a, b) => a.kind.localeCompare(b.kind) || a.title.localeCompare(b.title, 'ru'));
}

function options(gameDir) {
  const file = path.join(gameDir, 'options.txt');
  const exists = fs.existsSync(file);
  const lines = exists ? fs.readFileSync(file, 'utf8').split(/\r?\n/) : [];
  function get(key) {
    const line = lines.find(line => line.startsWith(key + ':'));
    if (!line) return [];
    const value = JSON.parse(line.slice(key.length + 1));
    if (!Array.isArray(value) || !value.every(entry => typeof entry === 'string'))
      throw Error('Не удалось прочитать список паков в options.txt');
    return value;
  }
  return { file, exists, lines, ids: get('resourcePacks'), incompatible: get('incompatibleResourcePacks') };
}

function listed(library, gameDir) {
  const { ids } = options(gameDir);
  return readLibrary(library).map(({ previews, ...record }) => {
    const previewFile = path.join(library, record.id + '.zip');
    if (!Array.isArray(previews) || !fs.existsSync(previewFile)) return null;
    let zip;
    try { zip = new Zip(previewFile); } catch { return null; }
    const images = previews.slice(0, 4).map(p => {
      const data = readEntry(zip, p, 256 * 1024);
      return isTexture(data) ? 'data:image/png;base64,' + data.toString('base64') : null;
    }).filter(Boolean);
    return { ...record, images, active: ids.includes('file/Hit-' + record.kind + '-' + record.id + '.zip') };
  }).filter(Boolean);
}

function apply(library, gameDir, version, selection) {
  const format = formats[version];
  if (!format) throw Error('Выбери Minecraft 1.21.11, 26.2 или 26.3');
  if (!selection || Object.keys(selection).length !== 2)
    throw Error('Нужно выбрать набор и слой талисманов');
  const records = readLibrary(library);
  const enabled = [];
  for (const kind of ['style', 'talisman']) {
    const id = selection[kind];
    if (id === null) continue;
    const record = hashPattern.test(id) && records.find(item => item.id === id && item.kind === kind);
    if (!record) throw Error('Выбранный пак больше не найден');
    enabled.push(record);
  }
  const config = options(gameDir);
  const north = 'file/Hit-North-Totem.zip';
  const ids = config.ids.filter(id => !packName.test(id) && id !== north);
  if (!ids.includes('vanilla')) ids.unshift('vanilla');
  const packDir = path.join(gameDir, 'resourcepacks');
  if (enabled.length) fs.mkdirSync(packDir, { recursive: true });
  for (const record of enabled) {
    const zip = new Zip(path.join(library, record.id + '.zip'));
    zip.addFile('pack.mcmeta', Buffer.from(JSON.stringify({
      pack: { description: record.title + (record.author ? ' · ' + record.author : ''),
        pack_format: format[0], min_format: format, max_format: format }
    })));
    const name = 'Hit-' + record.kind + '-' + record.id + '.zip';
    atomicFile(path.join(packDir, name), zip.toBuffer());
    ids.push('file/' + name);
  }
  if (config.ids.includes(north)) ids.push(north);
  const updated = {
    resourcePacks: ids,
    incompatibleResourcePacks: config.incompatible.filter(id => !packName.test(id))
  };
  const lines = config.lines.filter(line => !Object.keys(updated).some(key => line.startsWith(key + ':')));
  while (lines.at(-1) === '') lines.pop();
  for (const [key, value] of Object.entries(updated)) lines.push(key + ':' + JSON.stringify(value));
  fs.mkdirSync(gameDir, { recursive: true });
  if (config.exists) atomicFile(config.file + '.hit-packs.bak', fs.readFileSync(config.file));
  atomicFile(config.file, lines.join('\n') + '\n');
}

function register({ ipcMain, dialog, root, downloadsDir, selVersion, instDir, running }) {
  const library = path.join(root, 'hit-resource-packs');
  ipcMain.handle('hit:packs', async (_event, action, data) => {
    const version = selVersion();
    const gameDir = instDir(version);
    const list = () => ({ records: listed(library, gameDir), title: version.title,
      version: version.mc, profile: path.basename(gameDir), supported: !!formats[version.mc], running: running() });
    if (action === 'list') return list();
    if (action === 'apply') {
      if (running()) throw Error('Закрой Minecraft, чтобы применить паки');
      apply(library, gameDir, version.mc, data);
      return list();
    }
    let files;
    if (action === 'downloads') {
      files = downloads.map(name => path.join(downloadsDir, name)).filter(file => fs.existsSync(file));
    } else if (action === 'import') {
      const result = await dialog.showOpenDialog({ defaultPath: downloadsDir,
        properties: ['openFile', 'multiSelections'], filters: [{ name: 'Ресурс-паки Minecraft', extensions: ['zip'] }] });
      if (result.canceled) return null;
      files = result.filePaths;
    } else {
      throw Error('Неизвестная операция');
    }
    const errors = [];
    let imported = 0;
    for (const file of files.slice(0, 12)) {
      try { importPack(library, file); imported++; }
      catch (error) { errors.push(path.basename(file) + ' — ' + error.message); }
    }
    return { imported, errors };
  });
}
module.exports = { options, formats, atomicFile, apply, importPack, listed, packName, register };

