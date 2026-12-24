#!/usr/bin/env node
// Holds the plant editor's copy of Trellis's rules (visualizer/src/shared/garden/) to what the mod itself answered:
// the cases in suite/trellis/testing/twin-cases/ and their recordings, which only the mod's own tests write
// (TRELLIS_RECORD=1; suite/trellis/docs/testing.md). Trellis's tests compare the mod with the same recordings, so a
// change to either side alone fails one of the two.
//
//   node tools/test-garden-twin.js            check
//   node tools/test-garden-twin.js --write    write the plant the editor makes again, after a change to the editor's files
//
// Needs Node 24 or later, which reads TypeScript as it is, and nothing installed.
'use strict';

const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const os = require('node:os');
const { test } = require('node:test');
const { pathToFileURL } = require('node:url');

const ROOT = path.join(__dirname, '..');
const CASES = path.join(ROOT, 'suite/trellis/testing/twin-cases');
const STARTING = path.join(ROOT, 'suite/trellis/src/main/resources/data/trellis_test/trellis');

const json = (file) => JSON.parse(fs.readFileSync(file, 'utf8'));
const asked = (name) => json(path.join(CASES, `${name}.json`));
const recorded = (name) => json(path.join(CASES, 'recorded', `${name}.json`));
const shared = (name) => import(pathToFileURL(path.join(ROOT, 'visualizer/src/shared/garden', name)).href);

/** The starting data's files, read fresh, as TestData.files() has them. */
function startingFiles(emptyFiles) {
  const files = emptyFiles();
  for (const kind of Object.keys(files)) {
    for (const f of fs.readdirSync(path.join(STARTING, kind)).sort()) {
      files[kind].set(`trellis_test:${f.slice(0, -5)}`, json(path.join(STARTING, kind, f)));
    }
  }
  return files;
}

const boards = fs.readdirSync(CASES).filter((f) => f.startsWith('board-') && f.endsWith('.json')).map((f) => f.slice(0, -5));
assert.ok(boards.length >= 10, `only ${boards.length} boards in ${CASES}`);

for (const name of boards) {
  test(name, async () => {
    const { readGarden, emptyFiles } = await shared('defs.ts');
    const { play } = await shared('cases.ts');
    const { data } = readGarden(startingFiles(emptyFiles));
    const now = play(data, asked(name));
    const was = recorded(name);
    // frame by frame first: a difference then names its tick
    for (let k = 0; k < was.frames.length; k++) assert.deepStrictEqual(now.frames[k], was.frames[k], `${name}, look ${k} (tick ${was.frames[k].tick})`);
    assert.deepStrictEqual(now, was);
  });
}

test('what the reader says to a wrong file', async () => {
  const { readGarden, emptyFiles } = await shared('defs.ts');
  const was = recorded('readers');
  const { cases } = asked('readers');
  assert.deepStrictEqual(cases.map((c) => c.name), Object.keys(was));
  for (const c of cases) {
    const files = startingFiles(emptyFiles);
    for (const [kind, changed] of Object.entries(c.merge ?? {})) {
      for (const [id, fields] of Object.entries(changed)) {
        const file = files[kind].get(id);
        for (const [key, value] of Object.entries(fields)) {
          if (value === null) delete file[key];
          else file[key] = value;
        }
      }
    }
    for (const [kind, changed] of Object.entries(c.replace ?? {})) {
      for (const [id, file] of Object.entries(changed)) {
        if (file === null) files[kind].delete(id);
        else files[kind].set(id, file);
      }
    }
    const l = readGarden(files, c.items ? { isItem: (id) => c.items.includes(id) } : {});
    const now = { refused: l.refused, warnings: l.warnings, species: l.data.species.size, pairs: l.data.pairs.length, tiers: l.data.tiers.size };
    assert.deepStrictEqual(now, was[c.name], c.name);
    // what the editor shows at the fields holds every line the log would have
    for (const line of [...l.refused, ...l.warnings]) assert.ok(l.findings.some((f) => line.endsWith(f.message)), `${c.name}: no field for "${line}"`);
  }
});

test('names', async () => {
  const { nameKey, spelled } = await shared('names.ts');
  assert.deepStrictEqual({ names: asked('names').ids.map((id) => ({ id, key: nameKey('species', id), spelled: spelled(id) })) }, recorded('names'));
});

test('looks and the stand-ins\' colours', async () => {
  const { plantLooks, weedLook, leaf, head, alone, withered } = await shared('looks.ts');
  const c = asked('looks');
  const was = recorded('looks');
  c.looks.forEach((l, k) => {
    const has = (m) => l.has.includes(m);
    assert.deepStrictEqual(l.health ? [weedLook(has, l.id, l.model, l.place, l.health)] : plantLooks(has, l.id, l.model, l.place, l), was.looks[k], JSON.stringify(l));
  });
  assert.equal(was.looks.length, c.looks.length);
  const colours = [];
  for (let place = -1; place < c.places; place++) colours.push([leaf(place), head(place), alone(place), withered(head(place))]);
  assert.deepStrictEqual(colours, was.colours);
});

// ---- the editor's own files ----------------------------------------------------------------------------------------

/** A plant made with the functions the editor's page calls. Trellis's EditorMadeTest loads these very files. */
async function made() {
  const f = await shared('files.ts');
  const id = 'mypack:herbs/editor_example';
  let plant = f.write(f.NEW_SPECIES);
  for (const [field, value] of [['tier', 2], ['growth', 12.5], ['mana', 9], ['hardiness', 0.5], ['produce', 'minecraft:glow_berries'], ['model', 'example']]) plant = f.withField(plant, field, value);
  const pairs = f.withPair(undefined, 'new', { a: 'trellis_test:dewcap', b: 'trellis_test:thimbleroot', child: id });
  return { [f.dataPath('species', id)]: plant, [f.pairsFile({}, 'mypack')]: pairs, [f.languagePath(id)]: f.withName(undefined, id, 'Editor Example') };
}

test('a plant made in the editor is the one Trellis is tested with', async () => {
  const files = await made();
  for (const [name, text] of Object.entries(files)) {
    const file = path.join(ROOT, 'suite/trellis/testing/editor-made', name);
    if (process.argv.includes('--write')) {
      fs.mkdirSync(path.dirname(file), { recursive: true });
      fs.writeFileSync(file, text);
    }
    assert.equal(fs.readFileSync(file, 'utf8'), text, name);
  }
});

test('every garden file of the pack comes back as it was', async () => {
  const { write, placeOf, PACK } = await shared('files.ts');
  const { loadGarden } = await import(pathToFileURL(path.join(ROOT, 'visualizer/scripts/garden-server.ts')).href);
  const { texts } = loadGarden(ROOT);
  assert.ok(Object.keys(texts).filter((p) => placeOf(p).what === 'species').length >= 20);
  // (PonderJS writes a language file of its own into another namespace, which the editor never saves)
  const ours = Object.entries(texts).filter(([p]) => placeOf(p).what !== 'language' || placeOf(p).namespace === PACK);
  for (const [name, text] of ours) assert.equal(write(JSON.parse(text)), text, name);
});

test('fields, names and pairs go to their places', async () => {
  const f = await shared('files.ts');
  const one = f.write({ format: 1, tier: 1, model: 'a' });
  assert.deepStrictEqual(Object.keys(JSON.parse(f.withField(one, 'mana', 3))), ['format', 'tier', 'mana', 'model']);
  assert.deepStrictEqual(Object.keys(JSON.parse(f.withField(one, 'produce', 'minecraft:wheat'))), ['format', 'tier', 'model', 'produce']);
  assert.equal(f.withField(f.withField(one, 'mana', 3), 'mana', undefined), one);
  const lang = f.write({ a: '1', 'trellis.species.mypack.x': 'X', b: '2' });
  const more = f.withName(lang, 'mypack:y', 'Y');
  assert.deepStrictEqual(Object.keys(JSON.parse(more)), ['a', 'trellis.species.mypack.x', 'trellis.species.mypack.y', 'b']);
  assert.equal(f.withName(more, 'mypack:y', ''), lang);
  assert.ok(f.onlyNamesDiffer(lang, more));
  assert.ok(!f.onlyNamesDiffer(lang, f.write({ a: '9', b: '2' })));
  const pair = { a: 'x:a', b: 'x:b', child: 'x:c' };
  const pairs = f.withPair(undefined, 'new', pair);
  assert.equal(f.withPair(pairs, 0, null), null, 'a file with no pairs would be refused, so there is none');
  for (const bad of ['minecraft/kubejs/data/a/trellis/species/../../../../x.json', 'minecraft/kubejs/data/a/trellis/tier/tier1.json', 'minecraft/kubejs/config/web_server.json', 'x']) assert.ok(!f.mayWrite(bad), bad);
  assert.equal(f.idProblem('faetouched:herbs/dew_cap'), null);
  for (const bad of ['dewcap', ':a', 'faetouched:Dew', 'faetouched:', 'faetouched:../x', 'faetouched:a//b']) assert.notEqual(f.idProblem(bad), null, bad);
  assert.deepStrictEqual(f.compareLines('a\nb\nc\n', 'a\nx\nc\n').map((l) => l.mark + l.text), [' a', '-b', '+x', ' c']);
});

test('a save writes all or nothing, and never over what it did not know', async () => {
  const f = await shared('files.ts');
  const { saveGarden, loadGarden } = await import(pathToFileURL(path.join(ROOT, 'visualizer/scripts/garden-server.ts')).href);
  const root = fs.mkdtempSync(path.join(os.tmpdir(), 'garden-save-'));
  const at = (name) => path.join(root, name);
  try {
    const a = f.dataPath('species', 'mypack:a');
    const b = f.dataPath('species', 'mypack:b');
    const lang = f.languagePath('mypack:a');
    const plant = f.write(f.NEW_SPECIES);
    fs.mkdirSync(path.dirname(at(lang)), { recursive: true });
    fs.writeFileSync(at(lang), f.write({ 'item.mypack.x': 'X' }));
    assert.ok(saveGarden(root, [{ path: a, before: null, after: plant }, { path: b, before: null, after: plant }]).ok);
    assert.equal(fs.readFileSync(at(a), 'utf8'), plant);

    const refused = (changes, why) => {
      const was = JSON.stringify(loadGarden(root).texts);
      const r = saveGarden(root, changes);
      assert.equal(r.ok, false, String(why));
      assert.match(r.error, why);
      assert.equal(JSON.stringify(loadGarden(root).texts), was, 'nothing may be written');
    };
    const faster = f.withField(plant, 'growth', 5);
    refused([{ path: b, before: plant, after: faster }, { path: a, before: faster, after: plant }], /changed on disk/);
    refused([{ path: a, before: null, after: plant }], /changed on disk/);
    refused([{ path: b, before: plant, after: faster }, { path: a, before: plant, after: f.withField(plant, 'growth', 0) }], /growth must be above 0/);
    refused([{ path: a, before: plant, after: '{' }], /no JSON/);
    refused([{ path: 'package.json', before: null, after: '{}' }], /no file this editor may write/);
    refused([{ path: f.dataPath('tier', 'mypack:t'), before: null, after: '{}' }], /no file this editor may write/);
    refused([{ path: lang, before: f.write({ 'item.mypack.x': 'X' }), after: f.write({ 'item.mypack.x': 'Y' }) }], /nothing else/);
    refused([{ path: lang, before: f.write({ 'item.mypack.x': 'X' }), after: null }], /nothing else/);

    assert.ok(saveGarden(root, [{ path: a, before: plant, after: null }]).ok);
    assert.equal(fs.existsSync(at(a)), false);
    // a fault that was there before does not stop the mending of another file
    fs.writeFileSync(at(a), '{"format":1}');
    assert.ok(saveGarden(root, [{ path: b, before: plant, after: faster }]).ok);
  } finally {
    fs.rmSync(root, { recursive: true, force: true });
  }
});

// ---- the preview ---------------------------------------------------------------------------------------------------

test('the preview shows what the rules give, and nothing of its own', async () => {
  const { readGarden, emptyFiles } = await shared('defs.ts');
  const { play } = await shared('cases.ts');
  const { preview, asCase, longEnough, reasons, leftBehind } = await shared('preview.ts');
  const { data } = readGarden(startingFiles(emptyFiles));
  const id = (s) => `trellis_test:${s}`;
  const plan = {
    size: 7, tier: 1, seconds: 0, watered: true, wild: false, mana: 100, seed: 1,
    tiles: [
      { x: 2, z: 2, plant: { species: id('dewcap') } }, { x: 3, z: 2, plant: { species: id('dewcap') }, ring: true }, { x: 4, z: 2, plant: { species: id('glimmerbean') } },
      { x: 2, z: 4, plant: { species: id('hushmoss') } }, { x: 3, z: 4, weed: id('creepvine') }, { x: 5, z: 5, plant: { species: id('dewcap'), grown: 1 }, pest: id('nibbler') },
    ],
    breed: [{ a: [3, 2], b: [4, 2] }],
  };
  plan.seconds = longEnough(data, plan);
  const p = preview(data, plan);
  assert.ok(p.story.some((s) => s.what === 'eaten') && p.story.some((s) => s.what === 'bred' && s.id === id('moonbell')), 'the eaten one and the seed');
  // the plot as a case, played by the rules alone, passes through the same moments
  const again = play(data, { ...asCase(plan, p, data), look: p.moments.map((m) => m.frame.tick) });
  assert.deepStrictEqual(p.moments.map((m) => m.frame), again.frames);

  const at = (z, x) => z * plan.size + x;
  const say = (second, tile) => reasons(data, plan, p.moments[second], tile, (s) => s.split(':')[1], (s) => s.split(':')[1]).map((r) => `${r.how}: ${r.text}`);
  assert.ok(say(0, at(4, 2)).some((t) => t.startsWith('hinders: creepvine beside it drinks 1 ')), 'the weed');
  assert.ok(say(0, at(2, 3)).some((t) => t.includes('counts twice')), 'the ring');
  assert.ok(say(0, at(2, 3)).some((t) => t.includes('bred into moonbell: 30 mana and 42.5 s')), 'the pair');
  assert.ok(say(1, at(5, 5)).some((t) => t.startsWith('hinders: nibbler is eating it') && t.includes('15 s') && t.includes('whole meal takes 16 s')), JSON.stringify(say(1, at(5, 5))));
  assert.deepStrictEqual(leftBehind(data, p.moments[0]).map((l) => [l.species, l.seeds]), [[id('dewcap'), 4], [id('glimmerbean'), 1], [id('hushmoss'), 1]]);

  const alone = preview(data, { ...plan, watered: false, breed: [], tiles: [{ x: 3, z: 3, plant: { species: id('dewcap'), bred: true, grown: 0.5 } }] });
  assert.equal(alone.won, 30, 'a plant bred here wins when it is grown');
});

test('what a plant leaves', async () => {
  const { leaves } = await shared('session.ts');
  assert.deepStrictEqual({ stages: [0, 1, 2, 3].map((stage) => ({ stage, ...leaves(stage) })) }, recorded('leaves'));
});
