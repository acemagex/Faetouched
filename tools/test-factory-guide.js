#!/usr/bin/env node
// Tests the factories' guide (minecraft/kubejs/client_scripts/faetouched_factory_guide.js) with stand-ins for KubeJS, on the
// pack's real data, words and schematics: every factory has its pages in the recipe viewer and its entry in the guide book,
// both say the same, every line has its words, and every number is the data file's. What it can't show is how EMI and
// Patchouli draw them. --script <file> tests another copy of the script, for a planted fault.
'use strict';
const assert = require('assert');
const fs = require('fs');
const path = require('path');
const vm = require('vm');
const gen = require('./mbd2-gen.js');

const root = path.join(__dirname, '..');
const kube = path.join(root, 'minecraft/kubejs');
const read = (file) => fs.readFileSync(path.join(kube, file), 'utf8');
const given = process.argv.indexOf('--script');
const script = given > 0 ? fs.readFileSync(process.argv[given + 1], 'utf8') : read('client_scripts/faetouched_factory_guide.js');
const words = JSON.parse(read('assets/faetouched/lang/en_us.json'));
const data = JSON.parse(read('data/faetouched/factories.json'));
const factories = Object.keys(data).filter((name) => data[name].yield);
const BOOK = 'faetouched:patchouli_books/guide/en_us/';

let failed = 0;
function test(name, fn) {
  try { fn(); console.log('ok   ' + name); } catch (e) { failed++; console.error('FAIL ' + name + ': ' + e.message); }
}

// A factory's schematic as KubeJS reads it, from the bytes tools/mbd2-gen.js writes.
const compound = (o = {}) => ({
  getList: (key) => ({ size: () => (o[key] || []).length, getInt: (i) => Number(o[key][i]), getCompound: (i) => compound(o[key][i]) }),
  getCompound: (key) => compound(o[key]),
  getString: (key) => String(o[key]),
  getInt: (key) => Number(o[key]),
  getAllKeys: () => Object.keys(o),
});
function plainSchematic(name) {
  const spec = JSON.parse(fs.readFileSync(path.join(root, `mbd2/machines/${name}.json`), 'utf8'));
  const file = gen.outputFiles(spec).find((f) => f.rel === `minecraft/schematics/${name}.nbt`);
  return gen.toPlain(gen.decode(file.build()).node);
}
const schematic = (name) => compound(plainSchematic(name));

// The words of a line with its arguments in them; each must be asked for, and none may be missing.
function fill(key, args) {
  assert.ok(words[key], 'no words for ' + key);
  const used = new Set();
  const text = words[key].replace(/%(\d)\$s/g, (all, n) => { used.add(n); assert.ok(args[n - 1] !== undefined, `${key} asks for ${all}`); return args[n - 1]; });
  assert.ok(!/undefined|NaN|\[object/.test(text), text);
  assert.strictEqual(used.size, args.length, `${key} leaves out a part`);
  return text;
}
// A text component as the game would show it. A thing's name is the key of its words, here its ID in brackets.
function shown(c) {
  if (typeof c === 'string') return c;
  assert.ok(!(c.text && c.extra), `Patchouli shows "${c.text}" and drops what is attached to it`);
  const own = c.translate === undefined ? c.text : c.translate.startsWith('<') ? c.translate : fill(c.translate, (c.with || []).map(shown));
  return own + (c.extra || []).map(shown).join('');
}

// Runs the script: what it hands to the recipe viewer, [{ blocks, lines }], and the book's files by their ID.
function run(file, { there = () => true, nbt = schematic } = {}) {
  const viewer = [];
  const book = {};
  vm.runInNewContext(script, {
    console: { warn() {} },
    JsonIO: { readString: () => JSON.stringify(file) },
    NBTIO: { read: (at) => nbt(path.basename(at, '.nbt')) },
    Item: { exists: there, of: (id) => ({ getHoverName: () => ({ getString: () => `<${id}>` }), getDescriptionId: () => `<${id}>` }) },
    Text: { translate: (key, ...args) => fill(key, args) },
    RecipeViewerEvents: { addInformation: (kind, fn) => { assert.strictEqual(kind, 'item'); fn({ add: (blocks, lines) => viewer.push({ blocks: [...blocks], lines: [...lines] }) }); } },
    ClientEvents: { generateAssets: (stage, fn) => { assert.strictEqual(stage, 'after_mods'); fn({ json: (id, json) => { book[id] = JSON.parse(JSON.stringify(json)); } }); } },
  });
  return { viewer, book };
}
const entryOf = (book, name) => book[`${BOOK}entries/factories/${name}`];
const linesOf = (entry) => entry.pages.flatMap((p) => shown(p.text).replace(/^\$\(br\)/, '').split('$(br2)'));

test('every factory of the data file has three pages on its controller and ports', () => {
  assert.ok(factories.includes('bone_works'));
  const all = run(data).viewer;
  assert.strictEqual(all.length, 3 * factories.length);
  for (const name of factories) {
    const own = all.filter((p) => p.blocks[0] === 'faetouched:' + name);
    assert.strictEqual(own.length, 3, name);
    assert.ok(words[`recipe_type.faetouched.${name}_run`], `the recipe page of ${name} has no title`);
    for (const p of own) assert.deepStrictEqual(p.blocks, ['', '_intake', '_outlet'].map((s) => `faetouched:${name}${s}`));
  }
});

const changed = JSON.parse(JSON.stringify(data));
Object.assign(changed.bone_works, { raw_per_charge: 7, yield: { plain: 41, brass: 53 } });
changed.ghosts.reach = 23;
changed.fillers[1].blocks.push('minecraft:gold_block');

test('the numbers and goods are the data file\'s, one line for each full set', () => {
  const [makes, build] = run(changed).viewer;
  assert.ok(makes.lines.includes('Full set of <minecraft:bricks>: 7 <minecraft:bone> give 41 <minecraft:bone_meal>.'), makes.lines.join('\n'));
  assert.ok(makes.lines.includes('Full set of <create:brass_block> / <minecraft:gold_block>: 7 <minecraft:bone> give 53 <minecraft:bone_meal>.'));
  assert.ok(makes.lines.some((l) => l.includes(' 8 open places')), 'the Bone Works has 8 open places: ' + makes.lines.join('\n'));
  assert.ok(build.lines.some((l) => l.includes('23 blocks away')));
});

test('the book says what the recipe viewer says, line for line, also after a number has changed', () => {
  for (const file of [data, changed]) {
    const { viewer, book } = run(file);
    for (const name of factories) {
      const said = viewer.filter((p) => p.blocks[0] === 'faetouched:' + name).flatMap((p) => p.lines);
      assert.deepStrictEqual(linesOf(entryOf(book, name)).sort(), said.sort(), name);
    }
  }
});

test('the book has a chapter with an entry for each factory, and words for its own parts', () => {
  const { book } = run(data);
  const chapter = book[`${BOOK}categories/factories`];
  assert.strictEqual(Object.keys(book).length, factories.length + 1);
  for (const key of ['name', 'subtitle', 'landing']) assert.ok(words['book.faetouched.guide.' + key], 'no words for the book\'s ' + key);
  for (const key of [chapter.name, chapter.description]) assert.ok(words[key], 'no words for ' + key);
  for (const name of factories) assert.strictEqual(entryOf(book, name).category, 'faetouched:factories');
});

test('the picture is the schematic, with the plainest part in each open place', () => {
  for (const name of factories) {
    const { mapping, sparse_pattern: places } = entryOf(run(data).book, name).pages[0].multiblock;
    const plain = plainSchematic(name);
    const at = {};
    for (const [key, list] of Object.entries(places)) {
      assert.strictEqual(key.length, 1);
      for (const pos of list) { assert.ok(!at[pos], 'two blocks at ' + pos); at[pos] = mapping[key]; }
    }
    assert.strictEqual(Object.keys(at).length, plain.size.reduce((a, b) => a * b));
    for (const { pos, state } of plain.blocks) {
      const { Name, Properties = {} } = plain.palette[state];
      const turned = Object.entries(Properties).map(([k, v]) => `${k}=${v}`).join();
      assert.strictEqual(at[pos], Name + (turned ? `[${turned}]` : ''));
      delete at[pos];
    }
    assert.deepStrictEqual([...new Set(Object.values(at))], [data.fillers[0].blocks[0]]);
  }
});

test('without its blocks a factory has no pages and the book no chapter, and without its schematic they still come', () => {
  assert.deepStrictEqual(run(data, { there: () => false }), { viewer: [], book: {} });
  for (const nbt of [() => null, () => { throw new Error('no file'); }]) {
    const { viewer, book } = run(data, { nbt });
    assert.ok(viewer[0].lines.some((l) => l.startsWith('Its open places')));
    assert.ok(entryOf(book, 'bone_works').pages.every((p) => p.type === 'patchouli:text'));
  }
});

test('a factory without a line of its own is found', () => {
  const more = { ...data, no_words_yet: data.bone_works };
  assert.throws(() => run(more, { nbt: () => null }), /no words for info\.faetouched\.factories\.no_words_yet/);
});

if (failed) process.exitCode = 1;
