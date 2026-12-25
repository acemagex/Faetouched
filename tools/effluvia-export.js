#!/usr/bin/env node
// Writes Effluvia's data files from the tables of the live gas scripts, which stay the one source until the switch:
//   node tools/effluvia-export.js          write minecraft/kubejs/data/faetouched/effluvia/; a file no table entry has is named, never deleted (exit 1)
//   node tools/effluvia-export.js --check  change nothing; exit 1 and name every file that differs
// Run it after any change to the tables in minecraft/kubejs/startup_scripts/faetouched_gases.js. The tables are read in the
// stub world of the gas tests (prototypes/gases/traces/harness.js). A field this script does not know stops it, so
// nothing the live engine reads is lost on the way. A gas's name, tint, light and temperature stay in the startup script:
// they belong to blocks and fluids, which are registered before any data file is read.
'use strict';
const fs = require('fs');
const path = require('path');

const ROOT = path.resolve(__dirname, '..');
const OUT = path.join(ROOT, 'minecraft', 'kubejs', 'data', 'faetouched', 'effluvia');
const NS = 'faetouched:';
const COUNTS = { gas: 17, reaction: 40 };

// Takes the fields out of an object one by one and complains about what is left.
function fields(what, object) {
  const left = new Set(Object.keys(object));
  return {
    take(key, otherwise) { left.delete(key); return object[key] === undefined ? otherwise : object[key]; },
    done() { if (left.size) throw new Error(`${what} has fields the exporter does not know: ${[...left].join(', ')}`); },
  };
}

const list = (v) => (v === undefined ? [] : Array.isArray(v) ? v : [v]);
// Drops what is undefined, so an absent field stays absent in the file.
const tidy = (o) => Object.fromEntries(Object.entries(o).filter(([, v]) => v !== undefined));
const gasId = (key) => NS + key;

function gas(t) {
  const f = fields(`gas ${t.key}`, t);
  const key = f.take('key');
  for (const registered of ['name', 'tint', 'light', 'temperature']) f.take(registered);
  const density = f.take('density');
  if (f.take('dir') !== (density < 0 ? 1 : -1)) throw new Error(`gas ${key}: dir does not follow density's sign`);
  const settles = f.take('settles');
  const out = tidy({
    format: 1, cloud: `${NS}${key}_cloud`, fluid: gasId(key), density, interval: f.take('interval'), drift: f.take('drift'),
    ceiling: f.take('ceiling'), ceilings: f.take('ceilings'),
    settles: settles && { into: only(`gas ${key} settles.into`, settles.into, 'fluid'), after: settles.after },
    effects: nonEmpty(f.take('effects', []).map((e) => effect(key, e))),
  });
  if (settles) only(`gas ${key} settles`, settles, 'into', 'after');
  f.done();
  return [key, out];
}

function only(what, object, ...keys) {
  const f = fields(what, object);
  const first = f.take(keys[0]);
  keys.slice(1).forEach((k) => f.take(k));
  f.done();
  return first;
}

const nonEmpty = (a) => (a.length ? a : undefined);

function effect(key, e) {
  const f = fields(`gas ${key} effect`, e);
  const out = e.damage !== undefined
    ? { damage: f.take('damage'), amount: f.take('amount'), every: f.take('every') }
    : { effect: f.take('id'), seconds: f.take('seconds'), amplifier: f.take('amplifier') };
  f.done();
  return tidy(out);
}

// How the live test rig shows a rule: its partner table and the lines its signs say, both in the server script.
function rig(id, live) {
  const partner = live.partners[id];
  const says = live.expect[id];
  if (partner === undefined && says === undefined) return undefined;
  const f = fields(`rig partner of ${id}`, partner || {});
  const key = f.take('gas');
  const note = f.take('note');
  const out = tidy({
    gas: key && gasId(key), block: f.take('block'), fluid: f.take('fluid'), state: f.take('state'), floor: f.take('floor'),
    layers: f.take('layers'), cells: f.take('gasCells'), expect: says || note,
  });
  f.done();
  return out;
}

function reaction(r, index, live) {
  const f = fields(`reaction ${r.id}`, r);
  const id = f.take('id');
  const partners = list(f.take('with'));
  const burst = f.take('effect');
  const bleach = f.take('bleach');
  const result = f.take('result');
  const out = tidy({
    format: 1, order: (index + 1) * 10, gas: gasId(f.take('gas')),
    with: nonEmpty(partners.filter((p) => p.condition === undefined).map((p) => partner(id, p))),
    when: nonEmpty(partners.filter((p) => p.condition !== undefined).map((p) => only(`reaction ${id} condition`, p, 'condition'))),
    min_layers: f.take('minLayers'), chance: f.take('chance'), consume: f.take('consume', 1), consume_other: f.take('consumeOther'),
    result: result && product(id, result), burst: burst && blast(id, burst), skip_ultrawarm: f.take('skipUltraWarm'),
    vibration: f.take('vibration'), bleach_radius: bleach && only(`reaction ${id} bleach`, bleach, 'radius'),
    rig: rig(id, live),
  });
  f.done();
  return [id, out];
}

function partner(id, p) {
  const f = fields(`reaction ${id} partner`, p);
  const key = f.take('gas');
  const out = tidy({ gas: key && gasId(key), block: f.take('block'), fluid: f.take('fluid'), state: f.take('state'), growing: f.take('growing'), source: f.take('source') });
  f.done();
  return out;
}

function product(id, r) {
  const f = fields(`reaction ${id} result`, r);
  const at = f.take('at');
  const key = f.take('gas');
  const changesPartner = r.state !== undefined || r.tick !== undefined;
  if (changesPartner && at !== 'partner') throw new Error(`reaction ${id}: a state or tick result must be at the partner`);
  const out = tidy({
    gas: key && gasId(key), layers: f.take('layers'), ratio: f.take('ratio'), block: f.take('block'), fluid: f.take('fluid'),
    state: f.take('state'), tick: f.take('tick'), at: changesPartner ? undefined : at !== undefined || key ? at : 'self', when_full: f.take('whenFull'),
  });
  f.done();
  return out;
}

function blast(id, e) {
  const f = fields(`reaction ${id} effect`, e);
  const type = f.take('type');
  let out;
  if (type === 'particles') out = { particle: f.take('particle'), count: f.take('count') };
  else if (type === 'explode') {
    const mode = f.take('mode');
    if (mode !== 'tnt' && mode !== 'none') throw new Error(`reaction ${id}: explosion mode ${mode} has no place in the files`);
    out = { power_per_layer: f.take('powerPerLayer'), max_power: f.take('maxPower'), fire: f.take('fire'), breaks_blocks: mode === 'tnt' };
  } else throw new Error(`reaction ${id}: effect type ${type} has no place in the files`);
  f.done();
  return tidy(out);
}

function intake(t) {
  const f = fields(`intake ${t.id}`, t);
  const id = f.take('id');
  const out = tidy({ format: 1, gas: gasId(f.take('gas')), block: f.take('block'), every: f.take('every'), when: nonEmpty(f.take('conditions', [])) });
  f.done();
  return [id, out];
}

function sensor(t) {
  const f = fields(`sensor ${t.id}`, t);
  const id = f.take('id');
  const out = tidy({
    format: 1, block: f.take('block'), gases: list(f.take('gas')).map(gasId), faces: f.take('faces'), min_layers: f.take('minLayers'),
    min_faces: f.take('minFaces'), spend: f.take('spend'), every: f.take('every'), property: f.take('property'),
  });
  f.done();
  return [id, out];
}

function bleachEntry(t, index) {
  const f = fields(`bleach ${t.from}`, t);
  const from = f.take('from');
  const out = tidy({ format: 1, order: (index + 1) * 10, from, to: f.take('to'), except: f.take('except') });
  f.done();
  return [from.replace(/^#/, '').split(':')[1], out];
}

const itemName = (item) => item.split(':')[1];

// Every file: its path under OUT, with / between folders, to its text.
// live: the live rig's tables, { partners, expect }, by reaction.
function files(tables, live) {
  const out = {};
  const put = (kind, [name, json]) => {
    const file = `${kind}/${name}.json`;
    if (out[file]) throw new Error(`two entries want ${file}`);
    out[file] = JSON.stringify(json, null, 2) + '\n';
  };
  tables.faetouchedGases.forEach((t) => put('gas', gas(t)));
  tables.faetouchedGasReactions.forEach((t, i) => put('reaction', reaction(t, i, live)));
  for (const id of [...Object.keys(live.partners), ...Object.keys(live.expect)]) {
    if (!out[`reaction/${id}.json`]) throw new Error(`the live rig has a partner or a line for ${id}, which is no reaction`);
  }
  tables.faetouchedGasIntakes.forEach((t) => put('intake', intake(t)));
  tables.faetouchedGasSensors.forEach((t) => put('sensor', sensor(t)));
  tables.faetouchedGasBleach.forEach((t, i) => put('bleach', bleachEntry(t, i)));
  for (const [item, keys] of Object.entries(tables.faetouchedGasMasks)) put('mask', [itemName(item), { format: 1, item, gases: keys.map(gasId) }]);
  for (const [item, signals] of Object.entries(tables.faetouchedGasDetectors)) {
    put('detector', [itemName(item), { format: 1, item, signals: Object.fromEntries(Object.entries(signals).map(([k, v]) => [gasId(k), v])) }]);
  }
  for (const [kind, n] of Object.entries(COUNTS)) {
    const got = Object.keys(out).filter((f) => f.startsWith(kind + '/')).length;
    if (got !== n) throw new Error(`${got} ${kind} files, not ${n}: if the tables really changed, change COUNTS here`);
  }
  return out;
}

function present() {
  if (!fs.existsSync(OUT)) return [];
  return fs.readdirSync(OUT, { recursive: true }).map((f) => f.split(path.sep).join('/')).filter((f) => f.endsWith('.json'));
}

function main() {
  const { load } = require('../prototypes/gases/traces/harness.js');
  const { startup, ctx } = load();
  const want = files(startup, { partners: ctx.GAS_DEBUG_TEST_PARTNERS, expect: ctx.GAS_DEBUG_EXPECT });
  const have = present();
  const read = (f) => fs.readFileSync(path.join(OUT, f), 'utf8').replace(/\r\n/g, '\n');
  const wrong = [
    ...Object.keys(want).filter((f) => !have.includes(f)).map((f) => `${f} is missing`),
    ...Object.keys(want).filter((f) => have.includes(f) && read(f) !== want[f]).map((f) => `${f} differs`),
    ...have.filter((f) => !want[f]).map((f) => `${f} has no entry in the tables`),
  ];
  if (process.argv.includes('--check')) {
    wrong.forEach((w) => console.log(w));
    console.log(wrong.length ? `effluvia-export: ${wrong.length} file(s) do not match the live tables: node tools/effluvia-export.js` : `effluvia-export: ${have.length} files match the live tables`);
    return wrong.length ? 1 : 0;
  }
  for (const [f, text] of Object.entries(want)) {
    if (have.includes(f) && read(f) === text) continue;
    fs.mkdirSync(path.dirname(path.join(OUT, f)), { recursive: true });
    fs.writeFileSync(path.join(OUT, f), text);
  }
  const stray = have.filter((f) => !want[f]);
  console.log(`effluvia-export: ${Object.keys(want).length} files, ${wrong.length - stray.length} changed`);
  stray.forEach((f) => console.log(`${f} has no entry in the tables: delete it if the entry was taken out`));
  return stray.length ? 1 : 0;
}

module.exports = { files };
if (require.main === module) process.exit(main());
