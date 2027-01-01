'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const os = require('node:os');
const path = require('node:path');
const Zip = require('adm-zip');
const { apply, importPack, listed } = require('../src/launcher/resource-packs');

const png = Buffer.from('iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAACklEQVR4nGNgAAIAAAUAAen63NgAAAAASUVORK5CYII=', 'base64');
const asset = 'assets/minecraft/';

test('Resource packs preserve other packs and adapt cosmetic assets to the selected game', t => {
  const temp = fs.mkdtempSync(path.join(os.tmpdir(), 'hit-packs-'));
  t.after(() => fs.rmSync(temp, { recursive: true, force: true }));
  const library = path.join(temp, 'library');
  const game = path.join(temp, 'game');
  fs.mkdirSync(game);
  const external = 'fov:0.62\nresourcePacks:["vanilla","file/external.zip"]\nincompatibleResourcePacks:["file/external.zip"]\n';
  const options = path.join(game, 'options.txt');
  fs.writeFileSync(options, external);
  const zip = new Zip();
  zip.addFile('pack.mcmeta', Buffer.from('{"pack":{"pack_format":46}}'));
  zip.addFile(asset + 'textures/item/diamond_sword.png', png);
  zip.addFile(asset + 'textures/block/fire_0.png', png);
  zip.addFile(asset + 'shaders/core/entity.fsh', Buffer.from('not copied'));
  const base = path.join(temp, 'base.zip');
  zip.writeZip(base);
  const style = importPack(library, base);

  const talis = new Zip();
  talis.addFile('pack.mcmeta', Buffer.from('{"pack":{"pack_format":63}}'));
  talis.addFile(asset + 'textures/item/funtime/items/talisman_sample.png', png);
  const original = {
    type: 'range_dispatch', property: 'custom_model_data',
    entries: [ { threshold: 1, model: { model: 'funtime/items/talisman_sample' } },
      { threshold: 2, model: { model: 'funtime/items/talisman_with_no_texture' } } ]
  };
  talis.addFile('overlay_1_21_6_plus/' + asset + 'items/totem_of_undying.json',
    Buffer.from(JSON.stringify({ model: original })));
  const extra = path.join(temp, 'extra.zip');
  talis.writeZip(extra);
  const talisman = importPack(library, extra);
  assert.notEqual(style.id, talisman.id);
  apply(library, game, '26.3', { style: style.id, talisman: talisman.id });
  const result = fs.readFileSync(options, 'utf8');
  assert.match(result, /fov:0\.62/);
  assert.match(result, /file\/external\.zip","file\/Hit-style-[a-f0-9]+\.zip","file\/Hit-talisman-/);
  assert.equal(fs.readFileSync(options + '.hit-packs.bak', 'utf8'), external);
  const open = record => new Zip(path.join(game, 'resourcepacks', 'Hit-' + record.kind + '-' + record.id + '.zip'));
  const selected = open(style);
  assert.deepEqual(JSON.parse(selected.readAsText('pack.mcmeta')).pack.max_format, [97, 1]);
  assert.ok(selected.getEntry(asset + 'textures/item/diamond_sword.png'));
  assert.equal(selected.getEntry(asset + 'textures/block/fire_0.png'), null);
  const totem = JSON.parse(open(talisman).readAsText(asset + 'items/totem_of_undying.json'));
  assert.equal(totem.model.entries[1].model.model, 'minecraft:item/totem_of_undying');
  assert.ok(listed(library, game).every(record => record.active && record.images.length > 0));
  assert.throws(() => apply(library, game, '1.16.5', { style: style.id, talisman: null }));
  assert.throws(() => apply(library, game, '26.3', { style: talisman.id, talisman: null }));
  apply(library, game, '26.3', { style: null, talisman: null });
  assert.equal(fs.readFileSync(options, 'utf8'), external);
});

