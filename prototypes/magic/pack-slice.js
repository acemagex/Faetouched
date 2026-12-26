#!/usr/bin/env node
// The pack's copy of Cantrip's vertical slice (B-212, the first playable staff), written from the mod's own test slice
// (suite/cantrip/src/main/resources/cantrip_slice/), so the numbers the author plays with are the ones the mod is tested on.
//
//   node prototypes/magic/pack-slice.js           write the files
//   node prototypes/magic/pack-slice.js --check   compare; exit 1 if the slice has changed since they were written
//   node prototypes/magic/pack-slice.js --over <file>   write this one although it was changed or taken out by hand
//
// These files are also the author's to change (the visualizer's Magic editor, or by hand). pack-slice.json beside this script
// holds what it last wrote: a file that is no longer that is theirs, and is left as it is and named. Any other file in the
// same folders is none of this script's business.
//
// What is changed on the way: the namespace cantrip_test becomes faetouched; the vanilla creatures become the five test
// creatures of startup_scripts/faetouched_cantrip.js; each gem type's raw and cut gems and each curio are the pack's items (B-220);
// the slice's effects become the pack's, as faetouched:cantrip_<name>; C2 and C3, whose Species answer spells, are E4 and E1.
// Added: which Curios slot each test curio goes in, what shows on a creature (a
// labels quale and a number quale of Qualia's, for the five test creatures only), the entity types spells spare, and the damage
// that looks like a weapon's and is none. Every part is a placeholder with a plain name.

const fs = require('fs');
const path = require('path');

const ROOT = path.resolve(__dirname, '..', '..');
const WHOLE = path.join(ROOT, 'suite/cantrip/src/main/resources/cantrip_slice');
const SLICE = path.join(WHOLE, 'data/cantrip_test/cantrip');
const EFFECTS = path.join(WHOLE, 'assets/cantrip_test/heddle_effects');
const DATA = path.join(ROOT, 'minecraft/kubejs/data');
const ASSETS = path.join(ROOT, 'minecraft/kubejs/assets');

// Two statuses only the mod's own tests lay; a display that writes a test's note (Jade shows a creature's resistances in this pack); and a
// creature there for Instinct's word alone.
const SKIP = ['status/hushed.json', 'status/honed.json', 'resistance_display/fire.json', 'species/c4.json', 'tag/c4.json'];
// A Species is the whole answer for its creature, so each of these says again which Kind and Types E4 and E1 have without one.
// C3's first way to blink is a word for an Instinct tree, and no tree drives E1.
const SPECIES = {
  c2: (s) => ({ ...s, kind: 'faetouched:k1', types: ['faetouched:y4'] }),
  c3: (s) => ({ ...s, kind: 'faetouched:k1', behaviours: [{ behaviour: 'cantrip:blink_away', cooldown: 60, range: 5, least: 3 }] }),
};
// What shows over a creature: the others do their work unseen.
const SHOWN = ['chill', 'burning', 'rooted'];
// The Curios slots every player has in this pack (Artifacts gives them: data/artifacts/curios/entities/slots.json in its jar), so
// that each half of both effects can be worn with the other.
const SLOTS = { hands: ['o1'], necklace: ['r1', 'r3'], belt: ['r2', 'r4'], feet: ['o2'], head: ['o3'] };
const CREATURES = {
  'minecraft:zombie': 'faetouched:cantrip_e1',
  'minecraft:iron_golem': 'faetouched:cantrip_e2',
  'minecraft:silverfish': 'faetouched:cantrip_e3',
  'minecraft:ravager': 'faetouched:cantrip_e4',
  'minecraft:wolf': 'faetouched:cantrip_minion',
  'minecraft:polar_bear': 'faetouched:cantrip_e4',
  'minecraft:goat': 'faetouched:cantrip_e1',
};
const FIVE = ['faetouched:cantrip_e1', 'faetouched:cantrip_e2', 'faetouched:cantrip_e3', 'faetouched:cantrip_e4', 'faetouched:cantrip_minion'];
const STATUS = 'faetouched:cantrip_status';
const BREAK = 'faetouched:cantrip_break';

/** An outcome run only on the five test creatures: everything else in his worlds stays as it looks. */
const onTest = (then) => ({
  type: 'if',
  condition: { type: 'predicate', predicate: { condition: 'minecraft:entity_properties', entity: 'this', predicate: { type: '#faetouched:cantrip_test_creatures' } } },
  then,
});
const label = (mode, value) => onTest({ type: 'qualia:set_quale', quale: STATUS, carrier: 'entity', mode, value });
const shows = (value) => ({ on_start: label('add', value), on_end: label('remove', value) });
const step = (number) => onTest({ type: 'qualia:set_quale_from_number', quale: BREAK, carrier: 'entity', number });

const files = new Map();
const put = (file, value) => files.set(path.relative(ROOT, file).split(path.sep).join('/'), `${JSON.stringify(value, null, 2)}\n`);

function walk(dir, out = []) {
  for (const e of fs.readdirSync(dir, { withFileTypes: true })) {
    const p = path.join(dir, e.name);
    if (e.isDirectory()) walk(p, out);
    else out.push(p);
  }
  return out;
}

const effects = walk(EFFECTS).map((e) => path.basename(e, '.json'));
const inPack = (text) => effects.reduce((t, e) => t.split(`"cantrip_test:${e}"`).join(`"faetouched:cantrip_${e}"`), text).split('cantrip_test:').join('faetouched:');
for (const e of effects) put(path.join(ASSETS, `faetouched/heddle_effects/cantrip_${e}.json`), JSON.parse(inPack(fs.readFileSync(path.join(EFFECTS, `${e}.json`), 'utf8'))));

const seen = new Set();
for (const file of walk(SLICE)) {
  const rel = path.relative(SLICE, file).split(path.sep).join('/');
  if (SKIP.includes(rel)) continue;
  let text = inPack(fs.readFileSync(file, 'utf8'));
  for (const [from, to] of Object.entries(CREATURES)) {
    if (text.includes(`"${from}"`)) seen.add(from);
    text = text.split(`"${from}"`).join(`"${to}"`);
  }
  let json = JSON.parse(text);
  const [kind, name] = [rel.split('/')[0], path.basename(rel, '.json')];
  if (kind === 'species' && SPECIES[name]) json = SPECIES[name](json);
  // Every other creature in the author's worlds stays as it is.
  const outside = ['kind', 'type', 'species'].includes(kind) ? (json.entities || []).filter((x) => !FIVE.includes(x)) : [];
  if (outside.length) throw new Error(`pack-slice: ${rel} names ${outside.join(', ')}: give it one of the five test creatures, or skip it`);
  if (kind === 'gem') {
    json.raw = [`faetouched:cantrip_raw_${name}`];
    json.cut = `faetouched:cantrip_gem_${name}`;
  }
  if (kind === 'curio_source' || kind === 'curio_result') json.items = [`faetouched:cantrip_${name}`];
  if (kind === 'status' && SHOWN.includes(name)) json.show = shows(name);
  put(path.join(DATA, 'faetouched/cantrip', rel), json);
}
for (const c of Object.keys(CREATURES)) if (!seen.has(c)) throw new Error(`pack-slice: the slice no longer names ${c}: choose its creature again`);

// Cantrip's own clarity, with the word over the creature's head (the contract lets a pack write it anew).
const clear = JSON.parse(fs.readFileSync(path.join(ROOT, 'suite/cantrip/src/main/resources/data/cantrip/cantrip/status/clear_of_holds.json'), 'utf8'));
put(path.join(DATA, 'cantrip/cantrip/status/clear_of_holds.json'), { ...clear, show: shows('clear') });

// The look of the element Fire: what a spell of Fire shows where its own file says nothing. Only the test spells are of Fire.
put(path.join(DATA, 'cantrip/cantrip/element/fire.json'), JSON.parse(inPack(fs.readFileSync(path.join(WHOLE, 'data/cantrip/cantrip/element/fire.json'), 'utf8'))));

put(path.join(DATA, 'faetouched/cantrip/break_display/test.json'), {
  format: 1,
  steps: 4,
  on_fill: step({ type: 'cantrip:break_step' }),
  on_break: label('add', 'broken'),
  on_end: [label('remove', 'broken'), step(0)],
});
put(path.join(DATA, 'faetouched/tags/entity_type/cantrip_test_creatures.json'), { values: FIVE });

put(path.join(DATA, 'faetouched/qualia/quale/cantrip_status.json'), {
  format: 1,
  shape: { type: 'labels', labels: ['chill', 'burning', 'rooted', 'clear', 'broken'] },
  carriers: ['entity'],
  name: { text: 'Magic' },
  colour: '#B496F0',
});
put(path.join(DATA, 'faetouched/qualia/quale/cantrip_break.json'), {
  format: 1,
  shape: { type: 'number', min: 0, max: 4, decimals: 0 },
  default: 0,
  carriers: ['entity'],
  name: { text: 'Break step' }, // Cantrip calls its own meter "Break" in Jade
  colour: '#E8C040',
});
put(path.join(ASSETS, 'faetouched/qualia/look/cantrip_test.json'), {
  format: 1,
  quale: STATUS,
  on: { entities: FIVE },
  glow: [{ when: { has: 'broken' }, colour: '#FFC83C' }],
  particles: [
    { when: { has: 'chill' }, particle: { type: 'minecraft:snowflake' }, every: 6, count: 2 },
    { when: { has: 'burning' }, particle: { type: 'minecraft:flame' }, every: 8, count: 1 },
  ],
  name: [
    { when: { has: 'rooted' }, text: { text: 'rooted', color: 'green' }, show: 'always' },
    { when: { has: 'broken' }, text: { text: 'broken', color: 'gold' }, show: 'always' },
    { when: { has: 'clear' }, text: { text: 'clear', color: 'aqua' }, show: 'always' },
  ],
});

// Whom no spell touches (the author, 2026-12-12, 8.1 (c)): Keeper Wisps and the pack's people.
const types = fs.readFileSync(path.join(ROOT, 'reference/dumps/entity_type.txt'), 'utf8').split(/\r?\n/);
const spared = types.filter((t) => /^(keeper_wisps|easy_npc):/.test(t) && !/^easy_npc:npc_(bullet|item_projectile)$/.test(t));
if (spared.length < 50) throw new Error(`pack-slice: only ${spared.length} entity types to spare in reference/dumps/entity_type.txt`);
put(path.join(DATA, 'cantrip/tags/entity_type/spared.json'), { values: spared.map((id) => ({ id, required: false })) });

// What a player deals that looks like a weapon's hit and is none (the sketch of 0.4.0, section 7).
put(path.join(DATA, 'cantrip/tags/damage_type/not_weapon_hits.json'), {
  values: ['minecraft:thorns', 'minecraft:indirect_magic',
    ...['current_hp_damage', 'fire_damage', 'cold_damage', 'bleeding'].map((x) => ({ id: `apothic_attributes:${x}`, required: false }))],
});

for (const [slot, items] of Object.entries(SLOTS)) put(path.join(DATA, `curios/tags/item/${slot}.json`), { values: items.map((x) => `faetouched:cantrip_${x}`) });

// An axe breaks the workstation faster. Not required: without Cantrip the block is not registered.
// Other blocks of the pack stand in the same file, so theirs are kept.
const AXE = path.join(DATA, 'minecraft/tags/block/mineable/axe.json');
const station = 'faetouched:cantrip_workstation';
const others = fs.existsSync(AXE) ? JSON.parse(fs.readFileSync(AXE, 'utf8')).values.filter((v) => (v.id || v) !== station) : [];
put(AXE, { values: [{ id: station, required: false }, ...others] });

const RECORD = path.join(__dirname, 'pack-slice.json');
const sum = (text) => require('crypto').createHash('sha256').update(text).digest('hex').slice(0, 16);
const onDisk = (f) => (fs.existsSync(path.join(ROOT, f)) ? fs.readFileSync(path.join(ROOT, f), 'utf8').split('\r\n').join('\n') : null);
const wrote = fs.existsSync(RECORD) ? JSON.parse(fs.readFileSync(RECORD, 'utf8')).files : {};
const over = process.argv.flatMap((a, i, all) => (all[i - 1] === '--over' ? [a.split('\\').join('/')] : []));
for (const f of over) if (!files.has(f)) throw new Error(`pack-slice: the slice has no ${f}`);

/** Whether a file is someone's own by now: it was written once and is no longer that, or was there before it was ever written. */
function theirs(f, text) {
  const now = onDisk(f);
  if (over.includes(f) || now === text) return false;
  return now === null ? f in wrote : wrote[f] !== sum(now);
}
const kept = [...files].filter(([f, text]) => theirs(f, text)).map(([f]) => `${f}${onDisk(f) === null ? ' (taken out)' : ''}`);
const due = [...files].filter(([f, text]) => onDisk(f) !== text && !theirs(f, text)).map(([f]) => f);
// Written once, and the slice has it no longer. One changed since is no longer this script's to name.
const left = Object.keys(wrote).filter((f) => !files.has(f) && onDisk(f) !== null && sum(onDisk(f)) === wrote[f]);
const ofTheirs = kept.length ? `\n  changed by hand, left as they are:\n    ${kept.join('\n    ')}` : '';

if (process.argv.includes('--check')) {
  const wrong = [...due.map((f) => `to be written: ${f}`), ...left.map((f) => `not from the slice any more: ${f}`)];
  if (wrong.length) {
    console.log(`pack-slice: ${wrong.length} file(s) are not as the slice has them; run node prototypes/magic/pack-slice.js\n  ${wrong.join('\n  ')}${ofTheirs}`);
    process.exit(1);
  }
  console.log(`pack-slice: OK, ${files.size - kept.length} files as the slice has them${ofTheirs}`);
} else {
  for (const f of due) {
    fs.mkdirSync(path.dirname(path.join(ROOT, f)), { recursive: true });
    fs.writeFileSync(path.join(ROOT, f), files.get(f));
  }
  const now = {};
  for (const f of [...files.keys(), ...left].sort()) now[f] = theirs(f, files.get(f)) ? wrote[f] : sum(files.get(f) ?? onDisk(f));
  const about = 'What pack-slice.js last wrote, each file with the start of its SHA-256: a file that is no longer that was changed by hand.';
  fs.writeFileSync(RECORD, `${JSON.stringify({ about, files: now }, null, 2)}\n`);
  console.log(`pack-slice: wrote ${due.length} of ${files.size} files${left.length ? `; left over, recycle them: ${left.join(', ')}` : ''}${ofTheirs}`);
}
