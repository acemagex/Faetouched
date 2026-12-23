// B-029 step 4: draft hosts for every lost Dynamic Trees species, under the adopted rule in
// knowledge/archive/proposals/tree-hosts.md. A draft only: the author approves rows, which then go in
// tools/tree-hosts.json (to build). Read-only on the pack.
//
//   node tools/tree-hosts-draft.js    rerun after tools/tree-inventory.js;
//                                     writes reference/research/tree-hosts-draft.{json,md}
//
// Reads: reference/research/tree-inventory.json (its export stamp must match the raw export),
// the raw export in minecraft/local/visualizer/biomes/ (tags), and the Dynamic Trees jars
// (species files, soil rules).
//
// The soil and host rules, the species files and the inventory loading live in tools/tree-lib.js,
// shared with tools/apply-tree-hosts.js.
const fs = require('fs');
const path = require('path');
const root = path.resolve(__dirname, '..');
const { out, inv, exportedAt, tagsOf, B, live, liveAnywhere, everUsed, speciesFiles, readSpecies, soilsOf, hostShaped, groundOf, isSwamp, fits } = require('./tree-lib.js').load(root);

// ---- The pool ---------------------------------------------------------------------------------
// Every species that grows in no biome now, in any dimension: lost to the picks, or already gone before
// decision 0012 (the verdict brings those woods back and keeps every variant). Alpha oak is left out.
const pool = {};
for (const b of inv.biomes) {
  if (b.live) continue;
  for (const s of b.species || []) {
    if (liveAnywhere.has(s.species) || s.log === 'regions_unexplored:alpha_log') continue;
    const e = (pool[s.species] = pool[s.species] || { species: s.species, family: s.family, log: s.log, from: [], why: new Set() });
    e.from.push(b.id);
    e.why.add(b.pick === 'disable' ? 'disabled' : 'before 0012');
  }
}
// Thin woods (under 0.5% of the sample, oceans included): their living species may gain hosts too,
// but not in the biomes they already grow in.
const thinLogs = new Set((inv.summary.thin || []).map((s) => s.split(' ')[0]));
for (const b of live) for (const s of b.species || []) if (thinLogs.has(s.log)) {
  const e = (pool[s.species] = pool[s.species] || { species: s.species, family: s.family, log: s.log, from: [], why: new Set() });
  if (!e.from.includes(b.id)) e.from.push(b.id);
  e.why.add('thin'); e.thin = true;
}

// ---- Species no populator uses (the author's call, 2026-11-19: all of them get hosts) ------------
// No biome ever grew them, so their "source" biomes come from hints: perfect_biomes names (a regex on
// the ID) or types/tags (coniferous, forest, hot...), then the biomes their mod family grows in, then
// for a vanilla family (spruce, oak) the biomes of the species' own mod where that family grows.
// Twilight's species go only to Twilight's biomes, its mushgloom to the mushroom forests.
const famNs = (fam) => (fam && !fam.includes(':') ? 'dynamictrees:' + fam : fam);
const famBiomes = {};
inv.biomes.forEach((b) => (b.species || []).forEach((s) => { if (s.family) (famBiomes[famNs(s.family)] = famBiomes[famNs(s.family)] || new Set()).add(b.id); }));
const MOD_BIOME_NS = { dtbop: 'biomesoplenty', dtbwg: 'biomeswevegone', dtru: 'regions_unexplored', dtterralith: 'terralith', dttwilightforest: 'twilightforest' };
// No biome here carries c:is_coniferous_tree, so "coniferous" maps to the taiga tag.
const TYPE_TAG = { coniferous: 'c:is_taiga', forest: 'c:is_forest', hot: 'c:is_hot', cold: 'c:is_cold', snowy: 'c:is_snowy', swamp: 'c:is_swamp' };
// Hint sources come from overworld land biomes only: not the Nether's or End's, nor caves.
const overworldish = (id) => !/^(betterend|betternether):/.test(id) && !/cave|underground/.test(id) && !((B[id] && B[id].dims || []).some((d) => d !== 'minecraft:overworld'));
const allIds = inv.biomes.map((b) => b.id).filter(overworldish);
// Generic words in species names that say nothing about where a tree grows.
const GENERIC = new Set(['mega', 'giga', 'big', 'small', 'tall', 'short', 'sparse', 'scruffy', 'twiglet', 'undergrowth', 'bushy', 'dead', 'dying', 'large', 'lush', 'oak', 'spruce', 'birch', 'pine', 'jungle', 'acacia', 'dark', 'red', 'orange', 'yellow', 'blue', 'brown', 'white', 'black']);
const hintBiomes = (id, json) => {
  const pb = (json && json.perfect_biomes) || null;
  const names = [];
  if (pb && !Array.isArray(pb)) for (const k of ['name', 'names_or', 'names']) if (pb[k]) names.push(...[].concat(pb[k]));
  let from = names.length ? allIds.filter((b) => names.some((n) => new RegExp('^' + n + '$').test(b))) : [];
  const types = Array.isArray(pb) ? pb : pb ? [].concat(pb.type || [], pb.types || [], pb.tags || []) : [];
  if (!from.length && types.length) from = live.map((b) => b.id).filter(overworldish).filter((b) => types.some((x) => tagsOf(b).has(TYPE_TAG[x] || x.replace(/^#/, ''))));
  const fam = famNs(json && json.family);
  if (!from.length && fam && !fam.startsWith('dynamictrees:') && famBiomes[fam]) from = [...famBiomes[fam]];
  // A vanilla family (oak, spruce...) says little: first try the rarest telling word in the name
  // ("swamp" in scruffy_swamp_oak, "larch" in mega_larch) against the species biomes grow.
  if (!from.length && fam && fam.startsWith('dynamictrees:')) {
    const words = id.split(':')[1].split('_').filter((w) => !GENERIC.has(w));
    const byWord = words.map((w) => allIds.filter((b) => (B[b].species || []).some((s) => s.species !== id && s.species.split(':')[1].split('_').includes(w)))).filter((l) => l.length);
    if (byWord.length) from = byWord.sort((a, b) => a.length - b.length)[0];
  }
  const ns = MOD_BIOME_NS[id.split(':')[0]];
  if (!from.length && fam && famBiomes[fam] && ns) from = [...famBiomes[fam]].filter((b) => b.startsWith(ns + ':'));
  if (!from.length && fam && famBiomes[fam]) from = [...famBiomes[fam]];
  return from.filter(overworldish);
};
const unusedIds = Object.keys(speciesFiles).filter((id) => !everUsed.has(id) && !pool[id]).sort();
for (const id of unusedIds) {
  const json = readSpecies(id);
  let from = hintBiomes(id, json);
  // Twilight's magic trees name only the type "forest", and the overworld's Twilight biomes lack the
  // forest tag, so their source is Twilight's forest biomes.
  if (id.startsWith('dttwilightforest:')) from = id === 'dttwilightforest:mushgloom' ? ['twilightforest:mushroom_forest', 'twilightforest:dense_mushroom_forest']
    : ['twilightforest:forest', 'twilightforest:firefly_forest', 'twilightforest:dense_forest', 'twilightforest:enchanted_forest', 'twilightforest:spooky_forest', 'twilightforest:dark_forest'];
  pool[id] = { species: id, family: famNs(json && json.family), log: null, from, why: new Set(['unused']), twilightOnly: id.startsWith('dttwilightforest:') };
}

// ---- Hosts ------------------------------------------------------------------------------------
// The adopted rule: own chance, a selection of real species only (shares adding to 1). The tool
// adds: at least 0.2% of the sample (oceans included; about a third of a percent of land), and no
// caves, oceans, rivers or beaches.
const MIN_SHARE = 0.2;
const hosts = live.filter((b) => hostShaped(b) && (b.share || 0) >= MIN_SHARE);
// Twilight's own species may go to any Twilight biome that can be a host, small ones included
// (the mushroom forests are under 0.2%): they are Twilight's trees in Twilight's biomes.
const twilightHosts = live.filter((b) => b.id.startsWith('twilightforest:') && hostShaped(b));
const TWILIGHT_FORESTS = ['twilightforest:forest', 'twilightforest:firefly_forest', 'twilightforest:dense_forest', 'twilightforest:enchanted_forest', 'twilightforest:spooky_forest', 'twilightforest:dark_forest'];
const LAND = /^c:is_(forest|plains|jungle|savanna|taiga|swamp|desert|badlands|mountain|snowy|cold|hot|dry|wet|birch_forest|dark_forest|coniferous_tree|mushroom|sparse_vegetation|dense_vegetation|flower_forest|floral)$/;
const land = (id) => new Set([...tagsOf(id)].filter((x) => LAND.test(x)));
const mean = (ids, k) => ids.reduce((t, id) => t + ((B[id] && B[id].climate && B[id].climate[k]) || 0), 0) / ids.length;

// Mod woods share hosts by family; vanilla-wood species are placed one by one, by where they grew.
const groups = {};
for (const e of Object.values(pool)) { const k = (e.log && !/^minecraft:/.test(e.log)) || (e.why.has('unused') && e.family && !e.family.startsWith('dynamictrees:')) ? (e.family || e.species) : e.species; (groups[k] = groups[k] || []).push(e); }
const load = {};
const rows = [];
for (const [fam, list] of Object.entries(groups).sort((a, b) => a[0].localeCompare(b[0]))) {
  const from = [...new Set(list.flatMap((e) => e.from))];
  const known = from.filter((id) => B[id] && B[id].climate);
  const t = mean(known, 'temperature'), d = mean(known, 'downfall');
  const srcLand = new Set(from.flatMap((id) => [...land(id)]));
  const spec = list.map((e) => ({ e, json: readSpecies(e.species) }));
  // A group can go only where every species in it fits.
  const soilLists = spec.map((s) => soilsOf(s.json));
  const perfect = new Set(spec.flatMap((s) => (s.json && s.json.perfect_biomes && s.json.perfect_biomes.tags) || []).map((x) => x.replace(/^#/, '')));
  const thin = list.some((e) => e.thin);
  const own = new Set(thin ? from : []);
  // Swamp trees go only to swamp hosts: a group counts as from swamps when most of its sources are.
  const fromSwamp = from.filter(isSwamp).length > from.length / 2;
  const twilightOnly = list.some((e) => e.twilightOnly);
  const candidates = // Two ways: swamp trees go only to swamps, and swamps take only swamp trees.
  (fromSwamp ? hosts.filter((h) => isSwamp(h.id)) : twilightOnly ? twilightHosts.filter((h) => !isSwamp(h.id)).filter((h) => (list.some((e) => e.species === 'dttwilightforest:mushgloom') ? /mushroom/.test(h.id) : TWILIGHT_FORESTS.includes(h.id))) : hosts.filter((h) => !isSwamp(h.id)))
    .filter((h) => !own.has(h.id) && soilLists.every((sl) => fits(sl, h.id)));
  const scored = candidates.map((h) => {
    const c = h.climate || {};
    const dist = Math.hypot((c.temperature - t) / 2, (c.downfall - d));
    const hl = land(h.id);
    const inter = [...hl].filter((x) => srcLand.has(x)).length, uni = new Set([...hl, ...srcLand]).size || 1;
    const perf = [...tagsOf(h.id)].some((x) => perfect.has(x) && x !== 'minecraft:is_overworld') ? 0.15 : 0;
    return { id: h.id, share: h.share, score: dist - 0.8 * (inter / uni) - perf + 0.2 * (load[h.id] || 0) - 0.05 * Math.min(h.share, 2) };
  }).sort((a, b) => a.score - b.score);
  const picked = scored.slice(0, 2);
  picked.forEach((p) => (load[p.id] = (load[p.id] || 0) + 1));
  rows.push({ family: fam, log: list[0].log, species: list.map((e) => e.species), why: [...new Set(list.flatMap((e) => [...e.why]))], from,
    climate: { t: +t.toFixed(2), d: +d.toFixed(2) }, soils: [...new Set(soilLists.flat())], hosts: picked.map((p) => ({ id: p.id, share: p.share })) });
}
// The author's calls (2026-11-19): swamp hosts keep 15% of their own trees (others keep half), and
// regions_unexplored:grassland's chance goes from 0.05 to 0.10.
const KEEP_DEFAULT = 0.5, KEEP_SWAMP = 0.15;
const settings = {};
for (const h of [...new Set([...hosts, ...twilightHosts])]) settings[h.id] = { keep: isSwamp(h.id) ? KEEP_SWAMP : KEEP_DEFAULT };
settings['regions_unexplored:grassland'] = { ...(settings['regions_unexplored:grassland'] || { keep: KEEP_DEFAULT }), chance: 0.1 };
const perHost = {};
for (const r of rows) for (const h of r.hosts) (perHost[h.id] = perHost[h.id] || []).push(...r.species);
// Species with a file that no populator uses at all (the verdict keeps every variant available).
const unused = unusedIds;
const dupes = Object.entries(speciesFiles).filter(([, l]) => l.length > 1).map(([id, l]) => `${id} (${l.map(([j]) => j).join(', ')})`);

fs.writeFileSync(path.join(out, 'tree-hosts-draft.json'), JSON.stringify({ exported_at: exportedAt, pool: Object.keys(pool).length, groups: rows.length, hosts: hosts.length, rows, perHost, settings, unused, dupes }, null, 1));
const md = [
  '# Tree hosts, draft',
  '',
  `Made by \`tools/tree-hosts-draft.js\` from the export of ${exportedAt} and \`tree-inventory.json\`; see [the proposal](../../knowledge/archive/proposals/tree-hosts.md), "Host table, rebuilt". Shares are percent of the whole \`/biome share\` sample, oceans included. A draft: rows are the author's to approve.`,
  '',
  `${Object.keys(pool).length} species in ${rows.length} rows, over ${Object.keys(perHost).length} hosts: ${hosts.length} eligible by the share rule, plus Twilight's smaller biomes for Twilight's own species.`,
  '',
  '| Wood | Species | Why | Grew in (climate) | World-gen soil | Host 1 | Host 2 |',
  '|---|---|---|---|---|---|---|',
  ...rows.map((r) => `| \`${(r.log || r.family).split(':')[1] || r.family}\` | ${r.species.map((s) => '`' + s + '`').join(', ')} | ${r.why.join(', ')} | ${r.from.length} (t ${r.climate.t}, d ${r.climate.d}) | ${r.soils.join(', ')} | ${r.hosts[0] ? '`' + r.hosts[0].id + '` ' + r.hosts[0].share + '%' : '**none**'} | ${r.hosts[1] ? '`' + r.hosts[1].id + '` ' + r.hosts[1].share + '%' : '-'} |`),
  '',
  '## Species per host',
  '',
  'Each host keeps a share of its own trees (half, or 15% for swamp hosts: the author\'s call, 2026-11-19), and the added species split the rest evenly.',
  '',
  ...Object.entries(perHost).sort((a, b) => b[1].length - a[1].length).map(([h, l]) => {
    const s = settings[h] || { keep: KEEP_DEFAULT };
    return `- \`${h}\` (${B[h].share}%): ${l.length} species, keeps ${Math.round(s.keep * 100)}%, each added ${((100 * (1 - s.keep)) / l.length).toFixed(1)}%${s.chance ? `, chance ${s.chance}` : ''}`;
  }),
  '',
  `## Species no populator uses (${unused.length})`,
  '',
  'They have a species file but grew in no biome, live or disabled. All get hosts (the author\'s call, 2026-11-19), placed by hints in their own files (perfect_biomes, then their family\'s biomes); they are in the table above, marked "unused".',
  '',
  unused.map((s) => '`' + s + '`').join(', '),
  '',
  '## Species files in more than one jar',
  '',
  'Read from the jar named after the namespace; which copy wins in game is not traced.',
  '',
  ...dupes.map((x) => '- ' + x),
  '',
];
fs.writeFileSync(path.join(out, 'tree-hosts-draft.md'), md.join('\n'));
const noHost = rows.filter((r) => !r.hosts.length).map((r) => r.species.join(','));
console.log(`pool ${Object.keys(pool).length} species in ${rows.length} rows; ${hosts.length} eligible hosts, ${Object.keys(perHost).length} used; busiest ${Math.max(...Object.values(perHost).map((l) => l.length))}; one host only: ${rows.filter((r) => r.hosts.length === 1).length}; no host: ${noHost.join(' ') || 'none'}; unused species ${unused.length}`);
