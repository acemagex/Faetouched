// Which trees grow where, and which ones the disabled biomes take away (B-029).
// Read-only: it changes no pack file. Re-run it after the biome picks change, after a mod
// change, or after a fresh visualizer export, so the answer follows the disabled list.
//
//   node tools/tree-inventory.js          write the reports in reference/research/
//   node tools/tree-inventory.js --check  print the summary, write nothing
//
// Two sources, because trees reach the world two ways:
//   - Dynamic Trees: the world_gen/default.json populators inside the mod jars, evaluated the
//     way BiomePopulatorsResourceLoader does it (see the proposal, "How trees reach the world").
//   - Everything else: generation.features in minecraft/local/visualizer/biomes/*.json. That
//     list is read after biome modifiers, so whatever a canceller removed is already gone.
// A biome "generates" if the raw export gives it a dimension.
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');
const { exportFiles } = require('./export-files'); // skips files of mods the latest export no longer wrote

const ROOT = path.resolve(__dirname, '..');
const at = (...p) => path.join(ROOT, ...p);
const readJson = (p) => JSON.parse(fs.readFileSync(p, 'utf8'));
const checkOnly = process.argv.includes('--check');

// ---- Jars -----------------------------------------------------------------------------------

// Lists a jar's entries from its central directory, with no dependency on an unzip tool.
function openZip(file) {
  const buf = fs.readFileSync(file);
  let eocd = buf.length - 22;
  while (eocd >= 0 && buf.readUInt32LE(eocd) !== 0x06054b50) eocd--;
  if (eocd < 0) throw new Error(`not a zip: ${file}`);
  const count = buf.readUInt16LE(eocd + 10);
  let p = buf.readUInt32LE(eocd + 16);
  const entries = new Map();
  for (let i = 0; i < count; i++) {
    const nameLen = buf.readUInt16LE(p + 28), extra = buf.readUInt16LE(p + 30), comment = buf.readUInt16LE(p + 32);
    entries.set(buf.toString('utf8', p + 46, p + 46 + nameLen), {
      method: buf.readUInt16LE(p + 10), size: buf.readUInt32LE(p + 20), offset: buf.readUInt32LE(p + 42),
    });
    p += 46 + nameLen + extra + comment;
  }
  const read = (name) => {
    const e = entries.get(name);
    const start = e.offset + 30 + buf.readUInt16LE(e.offset + 26) + buf.readUInt16LE(e.offset + 28);
    const raw = buf.subarray(start, start + e.size);
    return (e.method === 0 ? raw : zlib.inflateRawSync(raw)).toString('utf8');
  };
  return { names: [...entries.keys()], read };
}

// Gson reads these files leniently, and a few have trailing commas.
const parseLoose = (text) => JSON.parse((text.charCodeAt(0) === 0xFEFF ? text.slice(1) : text).replace(/,(\s*[}\]])/g, '$1'));

const modsDir = at('minecraft/mods');
const treeJars = fs.readdirSync(modsDir).filter((f) => f.endsWith('.jar'))
  .map((f) => ({ file: f, zip: openZip(path.join(modsDir, f)) }))
  .filter((j) => j.zip.names.some((n) => /^trees\/[^/]+\/world_gen\/default\.json$/.test(n)));
const loaded = new Set(fs.readFileSync(at('reference/modlist.csv'), 'utf8').split('\n').slice(1)
  .filter((l) => /,"True",/.test(l)).flatMap((l) => (l.match(/^"[^"]*","([^"]*)"/) || [, ''])[1].split(/[;, ]+/)));

const species = new Map(); // id -> { family, json }
const families = new Map(); // id -> json
const populators = []; // { source, section }
for (const { file, zip } of treeJars) {
  for (const name of zip.names) {
    const m = name.match(/^trees\/([^/]+)\/(species|families|world_gen)\/(.+)\.json$/);
    if (!m) continue;
    const [, ns, kind, rest] = m;
    const json = parseLoose(zip.read(name));
    if (kind === 'species') {
      // The file may only tweak a species another pack owns, so keep the first family found.
      const id = `${ns}:${rest}`;
      const prev = species.get(id);
      species.set(id, { family: json.family || (prev && prev.family) || null, type: json.type || (prev && prev.type) || null, file });
    } else if (kind === 'families') {
      families.set(`${ns}:${rest}`, { ...(families.get(`${ns}:${rest}`) || {}), ...json });
    } else if (rest === 'default') {
      for (const section of json) populators.push({ source: ns, section });
    }
  }
}
// Dynamic Trees reads the mods in load order; only sections naming the same biome could care.
const order = (ns) => (ns === 'dynamictrees' ? 0 : ns === 'dynamictreesplus' ? 1 : 2);
populators.sort((a, b) => order(a.source) - order(b.source));

function resolveSpecies(key) {
  // After Species.findSpeciesSloppy: a name that isn't registered falls back to its path alone.
  if (species.has(key)) return key;
  const name = key.split(':').pop();
  if (species.has(`dynamictrees:${name}`)) return `dynamictrees:${name}`;
  return [...species.keys()].find((id) => id.split(':')[1] === name) || null;
}
function familyOf(id) {
  const s = species.get(id);
  const ns = id.split(':')[0];
  const raw = s.family || id.split(':')[1];
  const candidates = raw.includes(':') ? [raw] : [`${ns}:${raw}`, `dynamictrees:${raw}`, `dynamictreesplus:${raw}`];
  return candidates.find((c) => families.has(c)) || [...families.keys()].find((f) => f.split(':')[1] === raw.split(':').pop()) || null;
}
const logOf = (familyId) => {
  const f = familyId && families.get(familyId);
  if (!f) return null;
  if (f.primitive_log) return f.primitive_log.includes(':') ? f.primitive_log : `minecraft:${f.primitive_log}`;
  // Vanilla families name their log by convention rather than in the file.
  return familyId.startsWith('dynamictrees:') ? `minecraft:${familyId.split(':')[1]}_log` : null;
};

// ---- Biomes ---------------------------------------------------------------------------------

const picks = readJson(at('visualizer/biome-picks.json'));
const exportDir = at('minecraft/local/visualizer');
const biomeDump = {};
for (const f of exportFiles(exportDir, 'biomes').files) Object.assign(biomeDump, readJson(f));
// The raw export, not visualizer/public/data: that copy waits for a visualizer rebuild, and
// missed all of Terralith's biomes when it did.
const biomes = Object.entries(biomeDump).map(([id, d]) => ({
  id, name: id, dims: d.dimensions || [], tags: d.tags || [],
  climate: { temperature: d.biome.temperature, downfall: d.biome.downfall },
}));
const shareFile = readJson(path.join(exportDir, 'biome-share.json'));
const shareOf = (id) => (shareFile.biomes.find((s) => s.biome === id) || { percent: 0 }).percent;

// ---- DT selectors, after BiomeListDeserializer ----------------------------------------------

const asList = (v) => (Array.isArray(v) ? v : [v]);
const nameMatch = (b, pat) => {
  const neg = pat[0] === '!';
  const hit = new RegExp(`^(?:${(neg ? pat.slice(1) : pat).toLowerCase()})$`).test(b.id);
  return neg ? !hit : hit;
};
const tagMatch = (b, pat) => {
  const neg = pat[0] === '!';
  const hit = b.tags.includes((neg ? pat.slice(1) : pat).replace(/#/g, '').toLowerCase());
  return neg ? !hit : hit;
};
function selects(b, sel) {
  if (typeof sel === 'string') return nameMatch(b, sel);
  return Object.entries(sel).every(([k, v]) => {
    switch (k) {
      case 'name': case 'names': return asList(v).every((p) => nameMatch(b, p));
      case 'names_or': return asList(v).some((p) => nameMatch(b, p));
      case 'tag': case 'tags': return asList(v).every((p) => tagMatch(b, p));
      // tags_or alone takes regexes, over the biome's tag IDs.
      case 'tags_or': return asList(v).some((p) => {
        const neg = p[0] === '!';
        const re = new RegExp(`^(?:${(neg ? p.slice(1) : p).replace(/#/g, '').toLowerCase()})$`);
        const hit = b.tags.some((t) => re.test(t));
        return neg ? !hit : hit;
      });
      case 'AND': return selects(b, v);
      case 'OR': return v.some((s) => selects(b, s));
      case 'NOT': return !selects(b, v);
      default: return true; // Dynamic Trees warns about an unknown key and ignores it.
    }
  });
}

const UNKNOWN = Symbol('unknown species');
// A selector as a distribution: species shares, plus "rest", the share left unhandled ("...").
function selectorOf(spec, unknown) {
  if (spec === undefined) return null;
  const one = (key) => {
    if (key === '...') return null;
    if (key === 'null') return 'null';
    const id = resolveSpecies(key);
    if (!id) unknown.add(key);
    return id || UNKNOWN;
  };
  if (typeof spec === 'string') { const s = one(spec); return s === UNKNOWN ? null : s ? { dist: { [s]: 1 }, rest: 0 } : { dist: {}, rest: 1 }; }
  if (spec.static !== undefined) return selectorOf(spec.static, unknown);
  // The game drops an unknown species from the table, so its weight leaves the total too.
  const entries = Object.entries(spec.random).map(([k, w]) => [one(k), w]).filter(([s]) => s !== UNKNOWN);
  const total = entries.reduce((a, [, w]) => a + w, 0);
  const out = { dist: {}, rest: 0 };
  for (const [s, w] of entries) {
    if (s) out.dist[s] = (out.dist[s] || 0) + w / total; else out.rest += w / total;
  }
  return out;
}
function splice(first, second) {
  const dist = { ...first.dist };
  for (const [s, p] of Object.entries(second.dist)) dist[s] = (dist[s] || 0) + first.rest * p;
  return { dist, rest: first.rest * second.rest };
}

const unknownSpecies = new Set();
const entry = {}; // biome id -> { sel, density, chance, sources }
for (const b of biomes) entry[b.id] = { sel: { dist: {}, rest: 1 }, density: null, chance: null, sources: new Set() };
for (const { source, section } of populators) {
  if (section.only_if_loaded && !loaded.has(section.only_if_loaded)) continue;
  if (!section.select || !section.apply) continue;
  const a = section.apply;
  const sel = selectorOf(a.species, unknownSpecies);
  const method = (a.species && a.species.method) || 'replace';
  for (const b of biomes) {
    if (!selects(b, section.select)) continue;
    const e = entry[b.id];
    e.sources.add(source);
    if (sel) e.sel = method === 'splice_before' ? splice(sel, e.sel) : method === 'splice_after' ? splice(e.sel, sel) : sel;
    if (a.density !== undefined) e.density = JSON.stringify(a.density).replace(/"/g, '');
    if (a.chance !== undefined) e.chance = JSON.stringify(a.chance).replace(/"/g, '');
  }
}

// ---- Trees that aren't Dynamic Trees --------------------------------------------------------

const placed = {}, configured = {};
for (const [dir, into] of [['placed_features', placed], ['configured_features', configured]]) {
  for (const f of exportFiles(exportDir, dir).files) Object.assign(into, readJson(f));
}
// Logs and big-mushroom or fungus stems. Bark blocks and stripped logs repeat a log already
// counted, and the other *_stem blocks are crops and dripleaf.
const WOOD = /^(?!.*stripped_).*(_log|crimson_stem|warped_stem|mushroom_stem)$/;
const TREE_KEY = new Set(['trunk_provider', 'log_provider', 'trunk_placer', 'stem_provider']);
const TREE_TYPE = /(^|[:_/])(tree|trees|fungus|huge_)/;
const walkCache = new Map();
// Follows a placed or configured feature down, collecting wood blocks and whether it is a tree.
function walk(node, seen, out) {
  if (typeof node === 'string') {
    if (seen.has(node)) return;
    if (placed[node] || configured[node]) seen.add(node);
    if (placed[node]) walk(placed[node], seen, out);
    if (configured[node]) walk(configured[node], seen, out);
    if (WOOD.test(node) && !placed[node] && !configured[node]) out.wood.add(node);
    return;
  }
  if (Array.isArray(node)) { node.forEach((n) => walk(n, seen, out)); return; }
  if (node && typeof node === 'object') {
    for (const [k, v] of Object.entries(node)) {
      if (TREE_KEY.has(k)) out.tree = true;
      if (k === 'type' && typeof v === 'string' && TREE_TYPE.test(v) && !v.startsWith('minecraft:tree_')) out.tree = true;
      walk(v, seen, out);
    }
  }
}
function featureWood(id) {
  if (!walkCache.has(id)) {
    const out = { wood: new Set(), tree: false };
    walk(id, new Set(), out);
    walkCache.set(id, out);
  }
  return walkCache.get(id);
}

// ---- Per biome ------------------------------------------------------------------------------

const rows = biomes.map((b) => {
  const e = entry[b.id];
  const dump = biomeDump[b.id];
  const features = dump ? dump.generation.features.flat() : [];
  const staticTrees = {}, fallen = new Set();
  for (const f of features) {
    if (f.startsWith('dynamictrees:')) continue;
    const r = featureWood(f);
    if (!r.wood.size) continue;
    if (r.tree) for (const w of r.wood) (staticTrees[w] = staticTrees[w] || []).push(f);
    else for (const w of r.wood) fallen.add(w);
  }
  const dt = Object.entries(e.sel.dist).filter(([s]) => s !== 'null').map(([s, p]) => {
    const family = familyOf(s);
    return { species: s, share: p, family, log: logOf(family) };
  });
  return {
    id: b.id, name: b.name, dims: b.dims, pick: picks[b.id] === 'disable' ? 'disable' : (picks[b.id] ? 'keep' : 'none'),
    live: b.dims.length > 0, climate: b.climate, tags: b.tags, share: shareOf(b.id),
    dt, density: e.density, chance: e.chance, sources: [...e.sources], staticTrees, fallen: [...fallen],
  };
});

// ---- Per wood -------------------------------------------------------------------------------

const wood = new Map(); // log id or species key -> { dtSpecies, liveDt, deadDt, liveStatic, deadStatic }
const slot = (id) => {
  if (!wood.has(id)) wood.set(id, { id, liveDt: new Map(), deadDt: new Map(), liveStatic: new Map(), deadStatic: new Map(), family: null });
  return wood.get(id);
};
const speciesLive = new Map(), speciesDead = new Map();
const add = (m, k, v) => { if (!m.has(k)) m.set(k, []); m.get(k).push(v); };
for (const r of rows) {
  for (const d of r.dt) {
    const w = slot(d.log || d.family || d.species);
    w.family = d.family || w.family;
    add(r.live ? w.liveDt : w.deadDt, d.species, r.id);
    add(r.live ? speciesLive : speciesDead, d.species, r.id);
  }
  for (const log of Object.keys(r.staticTrees)) add(r.live ? slot(log).liveStatic : slot(log).deadStatic, 'static', r.id);
}
const biomeById = Object.fromEntries(rows.map((r) => [r.id, r]));
const landShare = (ids) => ids.reduce((t, id) => t + (biomeById[id].share || 0), 0);
const list = [...wood.values()].map((w) => {
  const liveIds = [...new Set([...[...w.liveDt.values()].flat(), ...[...w.liveStatic.values()].flat()])];
  const deadIds = [...new Set([...[...w.deadDt.values()].flat(), ...[...w.deadStatic.values()].flat()])];
  const overworldLive = liveIds.filter((id) => biomeById[id].dims.includes('minecraft:overworld'));
  return { ...w, liveIds, deadIds, overworldLive, overworldShare: landShare(overworldLive) };
});
const hitByDisable = (w) => w.deadIds.some((id) => biomeById[id].pick === 'disable');
const lost = list.filter((w) => !w.liveIds.length && hitByDisable(w)).sort((a, b) => a.id.localeCompare(b.id));
// Nothing in the picks touched these: they had already stopped growing before decision 0012.
const lostBefore = list.filter((w) => !w.liveIds.length && w.deadIds.length && !hitByDisable(w)).sort((a, b) => a.id.localeCompare(b.id));
const THIN = 0.5; // percent of the /biome share sample
const thin = list.filter((w) => w.overworldLive.length && w.overworldShare < THIN && hitByDisable(w)).sort((a, b) => a.overworldShare - b.overworldShare);
const elsewhere = list.filter((w) => w.liveIds.length && !w.overworldLive.length && hitByDisable(w));
const staticOnly = list.filter((w) => !w.liveDt.size && w.liveStatic.size);
const speciesLost = [...speciesDead.keys()].filter((s) => !speciesLive.has(s)).sort();

const summary = {
  disabled: rows.filter((r) => r.pick === 'disable').length,
  liveBiomes: rows.filter((r) => r.live).length,
  woods: list.length,
  lostWoods: lost.map((w) => w.id),
  lostBefore0012: lostBefore.map((w) => w.id),
  thin: thin.map((w) => `${w.id} ${w.overworldShare.toFixed(2)}%`),
  onlyOutsideOverworld: elsewhere.map((w) => w.id),
  speciesLost: speciesLost.length,
  unknownSpecies: [...unknownSpecies],
};
console.log(JSON.stringify(summary, null, 1));
if (checkOnly) process.exit(0);

// ---- Reports --------------------------------------------------------------------------------

const pct = (p) => `${Math.round(p * 100)}%`;
const code = (s) => `\`${s}\``;
const out = [];
const stamp = readJson(path.join(exportDir, 'meta.json')).exported_at;
// /biome share rewrites its file on its own, so the sample needs a date of its own.
const sampled = fs.statSync(path.join(exportDir, 'biome-share.json')).mtime.toISOString().replace(/\.\d+Z/, 'Z');
out.push('# Tree inventory', '');
out.push(`Generated by \`tools/tree-inventory.js\` (B-029) from the jars in \`minecraft/mods\`, the visualizer export of ${stamp} and the \`/biome share\` sample of ${sampled}. Do not edit: re-run the script. The argument is in the [proposal](../../knowledge/archive/proposals/tree-hosts.md).`, '');
out.push(`${summary.disabled} biomes are marked disable; ${summary.liveBiomes} biomes generate. Dynamic Trees shares are of the biome's species selection, before density and soil checks.`, '');
out.push('## Wood types that no longer grow anywhere', '');
out.push('| Wood | Family | Species lost | Last grew in |', '|---|---|---|---|');
for (const w of lost) out.push(`| ${code(w.id)} | ${w.family ? code(w.family) : 'none'} | ${[...w.deadDt.keys()].map(code).join(', ') || 'static tree'} | ${w.deadIds.map(code).join(', ')} |`);
out.push('', '## Wood types already gone before decision 0012', '');
out.push('Every biome that grew these was off already, none of them by a pick.', '');
out.push('| Wood | Family | Last grew in |', '|---|---|---|');
for (const w of lostBefore) out.push(`| ${code(w.id)} | ${w.family ? code(w.family) : 'none'} | ${w.deadIds.map(code).join(', ')} |`);
out.push('', `## Wood types that decision 0012 left thin (under ${THIN}% of the sample)`, '');
out.push('| Wood | Overworld share | Still grows in |', '|---|---|---|');
for (const w of thin) out.push(`| ${code(w.id)} | ${w.overworldShare.toFixed(2)}% | ${w.overworldLive.map(code).join(', ')} |`);
out.push('', '## Wood types that survive only outside the overworld', '');
out.push('| Wood | Grows in |', '|---|---|');
for (const w of elsewhere) out.push(`| ${code(w.id)} | ${w.liveIds.map(code).join(', ')} |`);
out.push('', '## Species lost whose wood survives', '');
out.push('The wood stays obtainable, but this growth form of it is gone.', '');
out.push('| Species | Wood | Last grew in |', '|---|---|---|');
const lostLogs = new Set([...lost, ...lostBefore].map((w) => w.id));
for (const s of speciesLost) {
  const fam = familyOf(s), log = logOf(fam) || fam || s;
  if (lostLogs.has(log)) continue;
  out.push(`| ${code(s)} | ${code(log)} | ${speciesDead.get(s).map(code).join(', ')} |`);
}
out.push('', '## Every wood type', '');
out.push('Share adds up the percentages of the overworld biomes in the `/biome share` sample, oceans included. Static means ordinary tree features, not Dynamic Trees.', '');
out.push('| Wood | Dynamic biomes live | Static biomes live | Biomes off | Sample share |', '|---|---|---|---|---|');
for (const w of [...list].sort((a, b) => a.id.localeCompare(b.id))) {
  const liveDt = new Set([...w.liveDt.values()].flat()).size, liveSt = new Set([...w.liveStatic.values()].flat()).size;
  out.push(`| ${code(w.id)} | ${liveDt} | ${liveSt} | ${w.deadIds.length} | ${w.overworldShare.toFixed(2)}% |`);
}
out.push('', '## Every disabled biome', '');
out.push('| Biome | Dynamic Trees species | Static trees left after cancellers |', '|---|---|---|');
for (const r of rows.filter((x) => x.pick === 'disable').sort((a, b) => a.id.localeCompare(b.id))) {
  out.push(`| ${code(r.id)} | ${r.dt.map((d) => `${code(d.species)} ${pct(d.share)}`).join(', ') || 'none'} | ${Object.keys(r.staticTrees).map(code).join(', ') || 'none'} |`);
}
out.push('', '## Every biome that generates', '');
out.push('| Biome | Temp | Rain | Dynamic Trees species | Density | Static trees |', '|---|---|---|---|---|---|');
for (const r of rows.filter((x) => x.live).sort((a, b) => a.id.localeCompare(b.id))) {
  out.push(`| ${code(r.id)} | ${r.climate ? r.climate.temperature : ''} | ${r.climate ? r.climate.downfall : ''} | ${r.dt.map((d) => `${code(d.species)} ${pct(d.share)}`).join(', ') || 'none'} | ${r.density ? code(r.density) : ''} | ${Object.keys(r.staticTrees).map(code).join(', ') || 'none'} |`);
}
fs.mkdirSync(at('reference/research'), { recursive: true });
fs.writeFileSync(at('reference/research/tree-inventory.md'), out.join('\n') + '\n');
fs.writeFileSync(at('reference/research/tree-inventory.json'), JSON.stringify({
  exported_at: stamp, summary,
  lost: lost.map((w) => ({ wood: w.id, family: w.family, species: [...w.deadDt.keys()], biomes: w.deadIds })),
  lostBefore0012: lostBefore.map((w) => ({ wood: w.id, family: w.family, species: [...w.deadDt.keys()], biomes: w.deadIds })),
  woods: list.map((w) => ({ wood: w.id, overworldShare: w.overworldShare, live: w.overworldLive, dead: w.deadIds })),
  biomes: rows.map((r) => ({ id: r.id, pick: r.pick, live: r.live, dims: r.dims, climate: r.climate, share: r.share, species: r.dt, density: r.density, chance: r.chance, staticTrees: Object.keys(r.staticTrees) })),
}, null, 1) + '\n');
console.log('wrote reference/research/tree-inventory.md and .json');
