#!/usr/bin/env node
// Tests the factories' guide pages (minecraft/kubejs/client_scripts/faetouched_factory_guide.js) with stand-ins for KubeJS, on
// the pack's real data, words and schematics: every factory has its pages, every line its words, and every number is the data
// file's. What it can't show is how EMI draws them.
'use strict';
const assert = require('assert');
const fs = require('fs');
const path = require('path');
const vm = require('vm');
const gen = require('./mbd2-gen.js');

const root = path.join(__dirname, '..');
const kube = path.join(root, 'minecraft/kubejs');
const read = (file) => fs.readFileSync(path.join(kube, file), 'utf8');
const words = JSON.parse(read('assets/faetouched/lang/en_us.json'));
const data = JSON.parse(read('data/faetouched/factories.json'));
const factories = Object.keys(data).filter((name) => data[name].yield);

let failed = 0;
function test(name, fn) {
  try { fn(); console.log('ok   ' + name); } catch (e) { failed++; console.error('FAIL ' + name + ': ' + e.message); }
}

// A factory's schematic as KubeJS reads it, from the bytes tools/mbd2-gen.js writes.
function schematic(name) {
  const spec = JSON.parse(fs.readFileSync(path.join(root, `mbd2/machines/${name}.json`), 'utf8'));
  const file = gen.outputFiles(spec).find((f) => f.rel === `minecraft/schematics/${name}.nbt`);
  const nbt = gen.toPlain(gen.decode(file.build()).node);
  return { getList: (key) => ({ size: () => nbt[key].length, getInt: (i) => Number(nbt[key][i]) }) };
}

// Runs the script and gives what it hands to the recipe viewer: [{ blocks, lines }].
function pages(file, { there = () => true, nbt = schematic } = {}) {
  const added = [];
  vm.runInNewContext(read('client_scripts/faetouched_factory_guide.js'), {
    console: { warn() {} },
    JsonIO: { readString: () => JSON.stringify(file) },
    NBTIO: { read: (at) => nbt(path.basename(at, '.nbt')) },
    Item: { exists: there, of: (id) => ({ getHoverName: () => ({ getString: () => `<${id}>` }) }) },
    Text: {
      translate(key, ...args) {
        assert.ok(words[key], 'no words for ' + key);
        const used = new Set();
        const text = words[key].replace(/%(\d)\$s/g, (all, n) => { used.add(n); assert.ok(args[n - 1] !== undefined, `${key} asks for ${all}`); return args[n - 1]; });
        assert.ok(!/undefined|NaN/.test(text), text);
        assert.strictEqual(used.size, args.length, `${key} leaves out a part`);
        return text;
      },
    },
    RecipeViewerEvents: { addInformation: (kind, fn) => { assert.strictEqual(kind, 'item'); fn({ add: (blocks, lines) => added.push({ blocks: [...blocks], lines: [...lines] }) }); } },
  });
  return added;
}

test('every factory of the data file has three pages on its controller and ports', () => {
  assert.ok(factories.includes('bone_works'));
  const all = pages(data);
  assert.strictEqual(all.length, 3 * factories.length);
  for (const name of factories) {
    const own = all.filter((p) => p.blocks[0] === 'faetouched:' + name);
    assert.strictEqual(own.length, 3, name);
    assert.ok(words[`recipe_type.faetouched.${name}_run`], `the recipe page of ${name} has no title`);
    for (const p of own) assert.deepStrictEqual(p.blocks, ['', '_intake', '_outlet'].map((s) => `faetouched:${name}${s}`));
  }
});

test('the numbers and goods are the data file\'s, one line for each full set', () => {
  const changed = JSON.parse(JSON.stringify(data));
  Object.assign(changed.bone_works, { raw_per_charge: 7, yield: { plain: 41, brass: 53 } });
  changed.ghosts.reach = 23;
  const [makes, build] = pages(changed);
  assert.ok(makes.lines.includes('Full set of <minecraft:bricks>: 7 <minecraft:bone> give 41 <minecraft:bone_meal>.'), makes.lines.join('\n'));
  assert.ok(makes.lines.includes('Full set of <create:brass_block>: 7 <minecraft:bone> give 53 <minecraft:bone_meal>.'));
  assert.ok(makes.lines.some((l) => l.includes(' 8 open places')), 'the Bone Works has 8 open places: ' + makes.lines.join('\n'));
  assert.ok(build.lines.some((l) => l.includes('23 blocks away')));
});

test('without its blocks a factory has no pages, and without its schematic they still come', () => {
  assert.deepStrictEqual(pages(data, { there: () => false }), []);
  for (const nbt of [() => null, () => { throw new Error('no file'); }]) {
    const [makes] = pages(data, { nbt });
    assert.ok(makes.lines.some((l) => l.startsWith('Its open places')));
  }
});

test('a factory without a line of its own is found', () => {
  const more = { ...data, no_words_yet: data.bone_works };
  assert.throws(() => pages(more, { nbt: () => null }), /no words for info\.faetouched\.factories\.no_words_yet/);
});

if (failed) process.exitCode = 1;
