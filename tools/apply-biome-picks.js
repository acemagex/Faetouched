// Applies the author's biome picks (decision 0012). It wrote both rounds (2026-11-04 and 11-18);
// since the 2026-11-20 retarget it only checks (see the guard below).
//
//   node tools/apply-biome-picks.js          refused since the retarget
//   node tools/apply-biome-picks.js --check  validate and report, write nothing
//
// A biome marked "disable" goes one of two ways:
//   - listed in biome-replacements.json: a Lithostitched replace_fully injector
//     rewrites it. Every vanilla biome goes this way (vanilla has no toggle), and any
//     mod biome that should skip the fall-through to vanilla. A mod biome here keeps
//     its toggle on, or it would fall through before the injector could catch it.
//   - otherwise: its mod's toggle goes off.
// A biome with a kept pick has its toggle turned back on. Biomes with no pick are left alone.
// Nothing is written unless every check passes and every edit hits exactly one place.
const fs = require('fs');
const path = require('path');

const ROOT = path.resolve(__dirname, '..');
const at = (p) => path.join(ROOT, p);
const checkOnly = process.argv.includes('--check');

// Check-only since the 2026-11-20 retarget and balancer (B-031 steps 3-4): the injector folder now
// holds files this tool doesn't know (retarget_*, balance_*, rare_borealis_*, and the pool, cave_zone
// and twilight folders), and the 56 replacement files carry `priority: 900` and the retarget's changes.
// A write would rewrite those 56 files without the priority, bring back the 13 originals the retarget
// recycled and list the balancer's files as stale (found by the B-063 audit, 2026-11-25). Until the tool
// learns the new files, `--check` still validates the picks against the replacements table, and its
// report of changes is measured against the pre-retarget design.
if (!checkOnly) {
  console.error('apply-biome-picks: refused. Since the 2026-11-20 retarget a write would undo it (the 56 replacement'
    + ' injectors lose priority 900, 13 recycled originals come back, the balancer\'s files look stale).'
    + ' Edit minecraft/kubejs/data/faetouched/lithostitched/biome_injector/ by hand (see knowledge/world/worldgen/biomes-and-injectors.md)'
    + ' and use --check to validate the picks.');
  process.exit(1);
}

const picks = JSON.parse(fs.readFileSync(at('visualizer/biome-picks.json'), 'utf8'));
const map = JSON.parse(fs.readFileSync(at('tools/biome-replacements.json'), 'utf8'));
const dims = Object.fromEntries(JSON.parse(fs.readFileSync(at('visualizer/public/data/biomes.json'), 'utf8')).biomes.map((b) => [b.id, b.dims]));
const known = new Set(Object.keys(dims));
const TOGGLED = ['biomesoplenty', 'biomeswevegone', 'regions_unexplored'];
const OVERWORLD = 'minecraft:overworld';
// A biome already removed has empty dims, so this only rejects other dimensions.
const elsewhere = (id) => (dims[id] || []).some((d) => d !== OVERWORLD);

const disabled = Object.keys(picks).filter((k) => picks[k] === 'disable');
const kept = Object.keys(picks).filter((k) => picks[k] !== 'disable');
const off = new Set(disabled);

const problems = [];
for (const id of disabled) {
  if (!known.has(id)) problems.push(`unknown biome in the picks: ${id}`);
  if (id.startsWith('minecraft:') && !map[id]) problems.push(`vanilla biome has no replacement: ${id}`);
  else if (!map[id] && !TOGGLED.includes(id.split(':')[0])) problems.push(`no toggle for this mod, so it needs a replacement: ${id}`);
}
for (const [target, replacement] of Object.entries(map)) {
  if (!off.has(target)) problems.push(`target is not disabled: ${target}`);
  if (off.has(replacement)) problems.push(`replacement is disabled: ${target} -> ${replacement}`);
  if (map[replacement]) problems.push(`replacement is also a target (one pass, no chains): ${target} -> ${replacement}`);
  if (!known.has(replacement)) problems.push(`unknown replacement: ${replacement}`);
  // The injectors are written for the overworld only.
  for (const id of [target, replacement]) if (elsewhere(id)) problems.push(`not an overworld biome: ${id}`);
}
const fileOf = (id) => id.split(':')[1] + '.json';
const byFile = {};
for (const [target, replacement] of Object.entries(map)) {
  const f = fileOf(replacement);
  const e = (byFile[f] = byFile[f] || { replacement, targets: [] });
  if (e.replacement !== replacement) problems.push(`two replacements share a file name: ${f}`);
  e.targets.push(target);
}

const occurrences = (text, s) => text.split(s).length - 1;
// Sets `key` to `value`; returns the text, and notes the change only if there was one.
function setToggle(text, key, value, file, id) {
  const n = occurrences(text, key);
  if (n !== 1) {
    problems.push(`${file}: ${n} matches for ${key}`);
    return text;
  }
  if (occurrences(text, key + value) === 1) return text;
  note(file, id, value);
  return text.replace(key + !value, () => key + value);
}

// wanted: id -> toggle state, for one namespace
function wanted(ns) {
  const w = {};
  for (const id of kept) if (id.startsWith(ns + ':')) w[id] = true;
  for (const id of disabled) if (id.startsWith(ns + ':')) w[id] = !!map[id];
  return w;
}
const changes = {};
function note(file, id, value) { (changes[file] = changes[file] || []).push(`${id} ${value ? 'on' : 'off'}`); }

// Biomes O' Plenty: "<path>_enabled": bool
const BOP = 'minecraft/config/biomesoplenty/biome_toggles.json';
let bop = fs.readFileSync(at(BOP), 'utf8');
for (const [id, value] of Object.entries(wanted('biomesoplenty'))) {
  bop = setToggle(bop, `"${id.split(':')[1]}_enabled": `, value, BOP, id);
}

// Oh The Biomes We've Gone: "biomeswevegone:<path>": bool
const BWG = 'minecraft/config/biomeswevegone/world_generation.json';
let bwg = fs.readFileSync(at(BWG), 'utf8');
for (const [id, value] of Object.entries(wanted('biomeswevegone'))) {
  bwg = setToggle(bwg, `"${id}": `, value, BWG, id);
}

// Regions Unexplored: "enabled": bool inside each placement. The file has comments, so it's edited as text.
const RU = 'minecraft/config/regions_unexplored/common.json';
let ru = fs.readFileSync(at(RU), 'utf8');
for (const [id, value] of Object.entries(wanted('regions_unexplored'))) {
  const head = `"${id}": {`;
  const start = ru.indexOf(head);
  if (start < 0 || ru.indexOf(head, start + 1) >= 0) {
    // Biomes with no placement of their own have no toggle; only a disable needs one.
    if (!value) problems.push(`${RU}: no single placement for ${id}`);
    continue;
  }
  const next = ru.indexOf('\n      "regions_unexplored:', start + 1);
  const end = next < 0 ? ru.indexOf('\n    }', start) : next;
  const entry = ru.slice(start, end);
  const hits = entry.match(/(?<!special_)"enabled": (true|false)/g) || [];
  if (hits.length !== 1) {
    if (!value) problems.push(`${RU}: ${hits.length} "enabled" keys in ${id}`);
    continue;
  }
  if (hits[0].endsWith(String(value))) continue;
  ru = ru.slice(0, start) + entry.replace(hits[0], `"enabled": ${value}`) + ru.slice(end);
  note(RU, id, value);
}

// Injectors: one file per replacement. Stale files are reported, never deleted here.
const DIR = 'minecraft/kubejs/data/faetouched/lithostitched/biome_injector';
const existing = fs.existsSync(at(DIR)) ? fs.readdirSync(at(DIR)) : [];
// Only this folder's own .json files: subfolders such as twilight/ hold hand-written injectors (B-035).
const stale = existing.filter((f) => f.endsWith('.json') && !byFile[f]);
const injector = (e) => JSON.stringify({ type: 'lithostitched:replace_fully', dimension: OVERWORLD, targets: [...e.targets].sort(), replacement: e.replacement }, null, 2) + '\n';
for (const [f, e] of Object.entries(byFile)) {
  const p = at(path.join(DIR, f));
  if (!fs.existsSync(p) || fs.readFileSync(p, 'utf8') !== injector(e)) (changes[DIR] = changes[DIR] || []).push(f);
}

if (problems.length) {
  console.error(problems.length + ' problem(s), nothing written:\n  ' + problems.join('\n  '));
  process.exit(1);
}

const count = (ns) => disabled.filter((k) => k.startsWith(ns + ':')).length;
// Every namespace with a disabled biome, so the counts always add up to the total.
const namespaces = [...new Set(disabled.map((k) => k.split(':')[0]))].sort();
console.log(`${disabled.length} disabled: ${namespaces.map((n) => n + ' ' + count(n)).join(', ')}`);
console.log(`${Object.keys(map).length} targets in ${Object.keys(byFile).length} injector files; ${disabled.length - Object.keys(map).length} by toggle`);
for (const [f, l] of Object.entries(changes)) console.log(`${f}: ${l.length} change(s)`);
if (stale.length) console.log('Stale injector files to remove with tools\\recycle.ps1: ' + stale.join(', '));
if (checkOnly) process.exit(0);

fs.writeFileSync(at(BOP), bop);
fs.writeFileSync(at(BWG), bwg);
fs.writeFileSync(at(RU), ru);
fs.mkdirSync(at(DIR), { recursive: true });
for (const [f, e] of Object.entries(byFile)) fs.writeFileSync(at(path.join(DIR, f)), injector(e));
console.log('Applied. Restart the game and make a new world: the toggles are read at startup.');
