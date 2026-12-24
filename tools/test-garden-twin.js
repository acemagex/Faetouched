#!/usr/bin/env node
// Holds the plant editor's copy of Trellis's rules (visualizer/src/shared/garden/) to what the mod itself answered:
// the cases in suite/trellis/testing/twin-cases/ and their recordings, which only the mod's own tests write
// (TRELLIS_RECORD=1; suite/trellis/docs/testing.md). Trellis's tests compare the mod with the same recordings, so a
// change to either side alone fails one of the two.
//
//   node tools/test-garden-twin.js
//
// Needs Node 24 or later, which reads TypeScript as it is, and nothing installed.
'use strict';

const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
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
  const { plantLooks, leaf, head, alone, withered } = await shared('looks.ts');
  const c = asked('looks');
  const was = recorded('looks');
  c.looks.forEach((l, k) => assert.deepStrictEqual(plantLooks((m) => l.has.includes(m), l.id, l.model, l.place, l), was.looks[k], JSON.stringify(l)));
  assert.equal(was.looks.length, c.looks.length);
  const colours = [];
  for (let place = -1; place < c.places; place++) colours.push([leaf(place), head(place), alone(place), withered(head(place))]);
  assert.deepStrictEqual(colours, was.colours);
});

test('what a plant leaves', async () => {
  const { leaves } = await shared('session.ts');
  assert.deepStrictEqual({ stages: [0, 1, 2, 3].map((stage) => ({ stage, ...leaves(stage) })) }, recorded('leaves'));
});
