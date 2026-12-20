// Shared by tools/tree-hosts-draft.js and tools/apply-tree-hosts.js (B-029): the inventory and export,
// the Dynamic Trees species files, and the soil and host rules, so the draft and the generator can't
// drift apart.
//
// Soil, as Dynamic Trees 1.7.2 decides it at world-gen (read in the jar by a reviewer, 2026-11-18):
// a species accepts the union of acceptable_soils and world_gen_acceptable_soils; with no
// acceptable_soils it gets dirt_like (setStandardSoils); some species types accept any soil
// (DT+'s HugeMushroomSpecies, so RU's small_bioshroom) unless the file sets accept_any_soil false.
// Grass, podzol and mycelium are all dirt_like; sand is sand_like; a snow block is snow_like.
const fs = require('fs');
const path = require('path');
const { execFileSync } = require('child_process');
const { exportFiles } = require('./export-files'); // skips files of mods the latest export no longer wrote

function load(root) {
  const out = path.join(root, 'reference/research');
  const exportDir = path.join(root, 'minecraft/local/visualizer');
  const inv = JSON.parse(fs.readFileSync(path.join(out, 'tree-inventory.json'), 'utf8'));
  const exportedAt = JSON.parse(fs.readFileSync(path.join(exportDir, 'meta.json'), 'utf8')).exported_at;
  if (inv.exported_at !== exportedAt) throw new Error(`tree-inventory.json is from ${inv.exported_at}, the export from ${exportedAt}: rerun tools/tree-inventory.js first`);
  const raw = {};
  for (const f of exportFiles(exportDir, 'biomes').files) Object.assign(raw, JSON.parse(fs.readFileSync(f, 'utf8')));
  const tagsOf = (id) => new Set((raw[id] && raw[id].tags) || []);
  const B = Object.fromEntries(inv.biomes.map((b) => [b.id, b]));
  const live = inv.biomes.filter((b) => b.live && b.dims.includes('minecraft:overworld'));
  const liveAnywhere = new Set(); inv.biomes.filter((b) => b.live).forEach((b) => (b.species || []).forEach((s) => liveAnywhere.add(s.species)));
  const everUsed = new Set(); inv.biomes.forEach((b) => (b.species || []).forEach((s) => everUsed.add(s.species)));

  // ---- Species files --------------------------------------------------------------------------
  const jars = fs.readdirSync(path.join(root, 'minecraft/mods')).filter((f) => /^(dt|dynamictrees)/i.test(f) && f.endsWith('.jar'));
  const speciesFiles = {}; // id -> [jar, entry][]
  for (const j of jars) {
    const list = execFileSync('node', [path.join(root, 'tools/jar.js'), 'list', path.join('minecraft/mods', j)], { cwd: root, encoding: 'utf8', maxBuffer: 1 << 28 });
    for (const m of list.matchAll(/trees\/([a-z0-9_]+)\/species\/([a-z0-9_/]+)\.json/g)) (speciesFiles[`${m[1]}:${m[2]}`] = speciesFiles[`${m[1]}:${m[2]}`] || []).push([j, m[0]]);
  }
  // More than one jar can carry a species file; which copy wins in game wasn't traced, so the copy
  // in the jar named after the species' namespace is read, and the duplicates are listed.
  const jarFor = (id) => { const l = speciesFiles[id]; if (!l) return null; const ns = id.split(':')[0]; return l.find(([j]) => j.toLowerCase().startsWith(ns === 'dynamictrees' ? 'dynamictrees-' : ns)) || l[0]; };
  const cache = {};
  const readSpecies = (id) => {
    if (id in cache) return cache[id];
    const f = jarFor(id);
    if (!f) return (cache[id] = null);
    try { return (cache[id] = JSON.parse(execFileSync('node', [path.join(root, 'tools/jar.js'), 'read', path.join('minecraft/mods', f[0]), f[1]], { cwd: root, encoding: 'utf8' }))); } catch (e) { return (cache[id] = null); }
  };

  // ---- Hosts and ground -----------------------------------------------------------------------
  // The adopted rule: own chance, a selection of real species only (shares adding to 1), and no
  // caves, oceans, rivers or beaches.
  const WATER = ['c:is_cave', 'c:is_underground', 'c:is_ocean', 'c:is_deep_ocean', 'c:is_river', 'c:is_beach', 'minecraft:is_ocean', 'minecraft:is_river', 'minecraft:is_beach'];
  const hostShaped = (b) => !!(b && b.chance && (b.species || []).length && Math.abs(b.species.reduce((t, s) => t + s.share, 0) - 1) < 0.02
    && !/cave|underground/.test(b.id) && !WATER.some((x) => tagsOf(b.id).has(x)));
  // A host's ground, guessed from its tags: sand, or dirt (grass, podzol, mycelium), with snow on top where snowy.
  // Hosts whose surface rule says otherwise than their tags, each with its source.
  const GROUND = {
    // RU's surface rule turns its whole surface above water into snow blocks and powder snow, both
    // snow_like only in Dynamic Trees (regions-unexplored-0.6.3-neoforge-21.1.jar:
    // data/regions_unexplored/lithostitched/surface_rule/overworld/surface/frozen_pine_taiga.json).
    'regions_unexplored:frozen_pine_taiga': ['snow_like'],
  };
  const groundOf = (id) => {
    if (GROUND[id]) return GROUND[id];
    const t = tagsOf(id);
    if (['c:is_desert', 'c:is_sandy', 'c:is_badlands'].some((x) => t.has(x))) return ['sand_like'];
    return t.has('c:is_snowy') ? ['dirt_like', 'snow_like'] : ['dirt_like'];
  };
  // Swamps: tagged c:is_swamp, or Twilight's swamp and fire swamp, which carry no such tag.
  const isSwamp = (id) => tagsOf(id).has('c:is_swamp') || /^twilightforest:(fire_)?swamp$/.test(id);
  const fits = (soils, host) => soils.includes('any') || groundOf(host).some((g) => soils.includes(g));

  // ---- Lost species ---------------------------------------------------------------------------
  // Species that grow in no live biome in any dimension (alpha oak's wood excepted, it has no species),
  // plus those with a species file that no populator uses at all.
  const lostIds = () => {
    const s = new Set();
    for (const b of inv.biomes) if (!b.live) for (const x of b.species || []) if (!liveAnywhere.has(x.species) && x.log !== 'regions_unexplored:alpha_log') s.add(x.species);
    for (const id of Object.keys(speciesFiles)) if (!everUsed.has(id)) s.add(id);
    return s;
  };

  return { out, exportDir, inv, exportedAt, raw, tagsOf, B, live, liveAnywhere, everUsed, speciesFiles, jarFor, readSpecies, soilsOf, hostShaped, groundOf, isSwamp, fits, lostIds };
}

const ANY_SOIL_TYPES = new Set(['dtru:small_bioshroom']); // extend DT+'s HugeMushroomSpecies
// Species types whose standard soil (used when the file sets no acceptable_soils) isn't dirt:
// Dynamic Trees Plus's CactusSpecies.setStandardSoils adds only sand_like (DynamicTreesPlus-neoforge-1.21.1-1.3.2.jar).
const STANDARD_SOILS = { 'dynamictreesplus:cactus': ['sand_like'] };
function soilsOf(json) {
  if (!json) return ['dirt_like'];
  if ((json.accept_any_soil === true) || (ANY_SOIL_TYPES.has(json.type) && json.accept_any_soil !== false)) return ['any'];
  const acc = json.acceptable_soils && json.acceptable_soils.length ? json.acceptable_soils : (STANDARD_SOILS[json.type] || ['dirt_like']);
  // BWG's GenUnderwaterSpecies checks the ground itself against acceptable_soils alone, and uses the
  // world-gen list only for the floor under water (read by a reviewer, 2026-11-19): on land, acceptable_soils.
  if (json.type === 'dtbwg:generates_underwater') return acc;
  return [...new Set([...acc, ...(json.world_gen_acceptable_soils || [])])];
}

module.exports = { load, soilsOf };
