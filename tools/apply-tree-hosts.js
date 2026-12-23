// B-029 step 5: write the Dynamic Trees populator that gives lost species a home in kept biomes,
// from the approved rows in tools/tree-hosts.json (knowledge/archive/proposals/tree-hosts.md, "The adopted rule").
//
//   node tools/apply-tree-hosts.js            check everything, then write the populator
//   node tools/apply-tree-hosts.js --check    check only; write nothing
//   node tools/apply-tree-hosts.js --only <host>   check everything, write that host's section alone
//                                             (the one-host test in a new world before the rest)
//   node tools/apply-tree-hosts.js --help     print this header; any other argument is refused
//
// Writes minecraft/trees/dynamictrees/world_gen/default.json: Dynamic Trees' own namespace, so it is read
// in the "tree packs" pass after every addon's populator. One section per host, splicing the added species
// before the host's own selection ("..."), so the host's own trees keep their share; plus a section for every
// biome that pack_wide or drops (below) changes. pack_wide changes chance, so it does change how many trees grow.
//
// Weights must be whole numbers (RandomSpeciesSelector.add(Species, int), Dynamic Trees 1.7.2). With keep
// a/b in lowest terms and n added species: "...": a*n, each added species b-a, so the host keeps exactly a/b
// (keep 0.5: n and 1 each; keep 0.15: 3n and 17 each). settings[host].weights scales single added species
// (0.2 cuts one by 80%), and everything is scaled back to the smallest whole numbers.
//
// Also from tools/tree-hosts.json:
//   pack_wide  chance_scale for the biomes in scope ("hosts": those given added species; "all", the
//              default when scope is missing: every overworld biome with a Dynamic Trees chance), except those listed (a host's own settings
//              chance wins); the biome's mix is kept.
//   drops      native species taken out of a biome: its whole selection is rewritten (method replace)
//              from the inventory's shares without them, since splicing can only add.
//
// Writes nothing unless every check passes. It refuses:
//   - a lost species with no row and no skip;
//   - a species with no species file in a Dynamic Trees jar (the game drops unknown names silently);
//   - a host marked disable in visualizer/biome-picks.json (even before a new export), or that is disabled,
//     doesn't generate in the overworld, or isn't host-shaped (no chance of its
//     own, a selection that isn't all real species, or a cave, ocean, river or beach);
//   - a species whose soils or whose host's ground differ from what the row recorded, or that can't
//     grow on that ground.
const fs = require('fs');
const path = require('path');
const root = path.resolve(__dirname, '..');
// Any flag it doesn't know stops it before anything is read or written: a reviewer's `--help` once rewrote
// the populator, since every run without --check writes (2026-11-19). --help prints this file's header.
const args = process.argv.slice(2);
if (args.includes('--help') || args.includes('-h')) {
  const lines = fs.readFileSync(__filename, 'utf8').split('\n');
  const end = lines.findIndex((l) => !l.startsWith('//'));
  console.log(lines.slice(0, end < 0 ? lines.length : end).map((l) => l.replace(/^\/\/ ?/, '')).join('\n'));
  process.exit(0);
}
const onlyAt = args.indexOf('--only');
const only = onlyAt >= 0 ? args[onlyAt + 1] : null;
if (onlyAt >= 0 && (!only || only.startsWith('-'))) { console.error('--only needs a biome id; nothing written'); process.exit(1); }
const unknown = args.filter((a, i) => a !== '--check' && a !== '--only' && !(onlyAt >= 0 && i === onlyAt + 1));
if (unknown.length) { console.error(`unknown argument(s) ${unknown.join(' ')}: use --check, --only <biome> or --help; nothing written`); process.exit(1); }
const check = args.includes('--check');
const lib = require('./tree-lib.js').load(root);
const cfg = JSON.parse(fs.readFileSync(path.join(root, 'tools/tree-hosts.json'), 'utf8'));
const target = path.join(root, 'minecraft/trees/dynamictrees/world_gen/default.json');
// The picks, read directly: a host marked disable since the last export must fail now, not after a re-export.
const picks = JSON.parse(fs.readFileSync(path.join(root, 'visualizer/biome-picks.json'), 'utf8'));

const problems = [];
const same = (a, b) => JSON.stringify([...a].sort()) === JSON.stringify([...b].sort());

// Every lost species has a row (or its wood a skip).
const rowed = new Set(cfg.rows.flatMap((r) => r.species));
for (const id of lib.lostIds()) if (!rowed.has(id) && !(cfg.skip || {})[id]) problems.push(`${id}: lost, but no row and no skip`);

const perHost = {}; // host -> species[]
cfg.rows.forEach((r, i) => {
  const name = `row ${i + 1} (${r.family})`;
  for (const s of r.species) {
    if (!lib.speciesFiles[s]) { problems.push(`${name}: ${s} has no species file in any Dynamic Trees jar`); continue; }
    const soils = lib.soilsOf(lib.readSpecies(s));
    if (!r.soils || !r.soils[s] || !same(soils, r.soils[s])) problems.push(`${name}: ${s} accepts ${soils.join(', ')} now, the row recorded ${(r.soils && r.soils[s] || ['nothing']).join(', ')}`);
    for (const h of r.hosts) if (!lib.fits(soils, h.id)) problems.push(`${name}: ${s} can't grow on ${h.id}'s ${lib.groundOf(h.id).join(', ')}`);
  }
  if (!r.hosts.length) problems.push(`${name}: no hosts`);
  for (const h of r.hosts) {
    const b = lib.B[h.id];
    if (picks[h.id] === 'disable') problems.push(`${name}: ${h.id} is marked disable in visualizer/biome-picks.json`);
    if (!b) problems.push(`${name}: ${h.id} isn't in the inventory`);
    else if (!b.live || !b.dims.includes('minecraft:overworld')) problems.push(`${name}: ${h.id} is disabled or doesn't generate in the overworld`);
    else if (!lib.hostShaped(b)) problems.push(`${name}: ${h.id} can't be a host (no chance of its own, a selection that isn't all real species, or water or caves)`);
    if (!same(lib.groundOf(h.id), h.ground || [])) problems.push(`${name}: ${h.id}'s ground is ${lib.groundOf(h.id).join(', ')} now, the row recorded ${(h.ground || ['nothing']).join(', ')}`);
    for (const s of r.species) { const l = (perHost[h.id] = perHost[h.id] || []); if (!l.includes(s)) l.push(s); }
  }
});

// keep as a fraction a/b in lowest terms.
const fraction = (x) => {
  for (let b = 1; b <= 1000; b++) { const a = Math.round(x * b); if (Math.abs(a / b - x) < 1e-9) return [a, b]; }
  return null;
};
const gcd = (a, b) => (b ? gcd(b, a % b) : a);
const lcm = (a, b) => (a / gcd(a, b)) * b;
// Scale positive rational weights to the smallest whole numbers with the same ratios.
const whole = (w) => {
  let d = 1;
  for (const v of Object.values(w)) { const f = fraction(v); if (!f || f[0] <= 0) return null; d = lcm(d, f[1]); }
  const out = {};
  for (const [k, v] of Object.entries(w)) out[k] = Math.round(v * d);
  const g = Object.values(out).reduce(gcd);
  for (const k of Object.keys(out)) out[k] /= g;
  return out;
};

// A host's added species: keep a/b, n species: "...": a*n, each b-a, then any per-species factor
// (settings[host].weights, e.g. 0.2 to cut one species by 80%), scaled back to whole numbers.
const hostSpecies = (host) => {
  const set = (cfg.settings || {})[host] || {};
  const keep = set.keep === undefined ? 0.5 : set.keep;
  const f = keep > 0 && keep < 1 ? fraction(keep) : null;
  if (!f) { problems.push(`${host}: keep ${keep} isn't a fraction between 0 and 1 with a denominator up to 1000`); return null; }
  const [a, b] = f, n = perHost[host].length;
  const factors = set.weights || {};
  for (const s of Object.keys(factors)) if (!perHost[host].includes(s)) problems.push(`${host}: weights names ${s}, which isn't added there`);
  const w = { '...': a * n };
  for (const s of perHost[host].slice().sort()) w[s] = (b - a) * (factors[s] === undefined ? 1 : factors[s]);
  const random = whole(w);
  if (!random) problems.push(`${host}: weights ${JSON.stringify(factors)} can't be written as whole numbers`);
  return random && { method: 'splice_before', random };
};

// A biome losing native species (drops): its whole selection rewritten from the inventory's shares
// without them. Splicing can only add, so this replaces the biome's selection.
const drops = cfg.drops || {};
const dropSpecies = (id) => {
  const b = lib.B[id];
  if (!b || !b.live || !b.dims.includes('minecraft:overworld')) { problems.push(`drops: ${id} is disabled or doesn't generate in the overworld`); return null; }
  if (perHost[id]) { problems.push(`drops: ${id} is also a host; drops and added species in one biome aren't supported`); return null; }
  const own = Object.fromEntries((b.species || []).map((s) => [s.species, s.share]));
  for (const s of drops[id].species) if (!own[s]) problems.push(`drops: ${s} doesn't grow in ${id}`);
  const rest = Object.fromEntries(Object.entries(own).filter(([s]) => !drops[id].species.includes(s)));
  if (!Object.keys(rest).length) { problems.push(`drops: nothing would be left in ${id}`); return null; }
  const random = whole(rest);
  if (!random) { problems.push(`drops: ${id}'s shares can't be written as whole numbers`); return null; }
  return { method: 'replace', random };
};

// Chance cut (the author's calls, 2026-11-19): biomes in scope get chance x chance_scale, keeping their mix,
// except those listed; a host's own chance setting wins. scope "hosts" (the biomes given added species) or
// "all" (every overworld biome with a Dynamic Trees chance).
const pw = cfg.pack_wide || {};
const scale = pw.chance_scale === undefined ? 1 : pw.chance_scale;
if (!(scale > 0 && scale <= 1)) problems.push(`pack_wide: chance_scale ${scale} isn't between 0 and 1`);
const scope = pw.scope === undefined ? 'all' : pw.scope;
if (!['hosts', 'all'].includes(scope)) problems.push(`pack_wide: scope ${scope} isn't "hosts" or "all"`);
const except = new Set(pw.except || []);
for (const id of except) if (!lib.B[id]) problems.push(`pack_wide: except names ${id}, which isn't in the inventory`);
const inScope = (id) => scope === 'all' || !!perHost[id];
const chanceFor = (id) => {
  const set = (cfg.settings || {})[id] || {};
  if (set.chance !== undefined) {
    if (!(set.chance > 0 && set.chance <= 1)) problems.push(`${id}: chance ${set.chance} isn't between 0 and 1`);
    return set.chance;
  }
  const b = lib.B[id];
  if (scale === 1 || !inScope(id) || except.has(id) || !b || b.chance == null || isNaN(Number(b.chance))) return undefined;
  return +(Number(b.chance) * scale).toFixed(4);
};
const scaled = scale === 1 ? [] : lib.live.filter((b) => inScope(b.id) && b.chance != null && !isNaN(Number(b.chance))).map((b) => b.id);

for (const id of Object.keys(drops)) if (perHost[id]) problems.push(`drops: ${id} is also a host; drops and added species in one biome aren't supported`);
const sections = [];
let nHosts = 0, nChance = 0, nDrops = 0;
for (const id of [...new Set([...Object.keys(perHost), ...Object.keys(drops), ...scaled])].sort()) {
  const apply = {};
  if (perHost[id]) { const sp = hostSpecies(id); if (sp) apply.species = sp; nHosts++; }
  else if (drops[id]) { const sp = dropSpecies(id); if (sp) apply.species = sp; nDrops++; }
  const c = chanceFor(id);
  if (c !== undefined) { apply.chance = c; if (!perHost[id] && !drops[id]) nChance++; }
  if (Object.keys(apply).length) sections.push({ select: { name: id }, apply });
}
// A settings entry for a biome that gets no section would be dropped silently: refuse it.
for (const id of Object.keys(cfg.settings || {})) if (!sections.some((s) => s.select.name === id)) problems.push(`settings: ${id} gets no section (not a host, no drops, outside the chance cut's scope)`);

if (onlyAt >= 0 && !sections.some((s) => s.select.name === only)) problems.push(`--only ${only}: no section for that biome`);
if (only) sections.splice(0, sections.length, ...sections.filter((s) => s.select.name === only));
if (problems.length) {
  console.error(`${problems.length} problem(s); nothing written:\n  ` + problems.join('\n  '));
  process.exit(1);
}
const text = JSON.stringify(sections, null, 2) + '\n';
const species = new Set(only ? perHost[only] || [] : Object.values(perHost).flat()).size;
const current = fs.existsSync(target) ? fs.readFileSync(target, 'utf8') : null;
const summary = only ? `only ${only}, ${species} added species (a test; rerun without --only for everything)`
  : `${nHosts} hosts, ${species} species, ${cfg.rows.length} rows; ${nDrops} biome(s) with drops; ${nChance} more biomes with chance x${scale}`;
if (check) console.log(`check passed: ${summary}; ${current === text ? 'the populator is up to date' : 'the populator would change'}`);
else {
  fs.mkdirSync(path.dirname(target), { recursive: true });
  fs.writeFileSync(target, text);
  console.log(`wrote ${path.relative(root, target)}: ${summary}${current === text ? ' (unchanged)' : ''}`);
}
