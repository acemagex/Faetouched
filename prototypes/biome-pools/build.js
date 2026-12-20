#!/usr/bin/env node
// B-031 step 5 prototype: biome pools. Writes a data overlay (for tools/headless-test.js --overlay), never the pack.
//
//   node prototypes/biome-pools/build.js --out <dir> [--grid 720] [--radius 85] [--share 1] [--jitter 0.4]
//                                        [--salt 7731] [--valley] [--no-depth] [--shape blob|round|splotch]
//                                        [--edge-amp 85] [--edge-octave -6] [--never]
//                                        [--mode keys|wrap|probe] [--run share-s4c] [--only <biome>]
// The defaults are the pack's setup (strong blobs, 2026-11-21). --never: the same files, no pool can match (a control).
//
// How it works (Lithostitched 1.8.1, read in the jar 2026-11-20): an injector's `parameters` may use a density function
// as a key, evaluated with compute() at the block position (outside C2ME's compiler). So a pool needs no router wrap:
//   faetouched:pool/cell   lithostitched:cellular, return_type cell_value: one random value in [0, 1) per cell
//   faetouched:pool/dist   the same cells (same grid, jitter and salt), return_type distance_1: blocks to the cell's point;
//                          for blob plus --edge-amp x the noise faetouched:pool_edge, so it can go below 0
//   faetouched:pool/pick   frac(cell x 997): picks the pool's biome and whether the cell has a pool
//   faetouched:pool/valley abs(minecraft:overworld/ridges), only with --valley: keeps pools off river valleys
// and one lithostitched:force_placement per pool biome, matching
//   dist <= radius (blob: a noise-edged blob; round: a disc; splotch: a disc with cellular lumps; see --shape)
//   pick in this biome's slice of [0, share)  (cells with pick >= share have no pool)
//   continentalness >= 0.03 (inland, the size field's protected coast line), depth <= 0.15 (the surface, not caves)
//   valley >= 0.06 (only with --valley; off by default, it cuts pools along every weirdness zero line)
// force_placement is tried before every other injector and ignores the biome underneath, so a pool replaces whatever
// is there, its own biome included (then nothing changes). Each biome gets an equal slice: pools draw any biome with
// equal odds, climate ignored (the author's call, 2026-11-19).
//
// Pool biomes: the 109 surface land biomes of step 3/4's measure (tags), less the five the author keeps rare
// (Terralith's three skylands, mirage_isles, minecraft:mushroom_fields), read from the step 4 run.
'use strict';
const fs = require('fs');
const path = require('path');

const root = path.resolve(__dirname, '..', '..');
const KEEP_RARE = ['terralith:skylands_winter', 'terralith:skylands_spring', 'terralith:skylands_summer', 'terralith:mirage_isles', 'minecraft:mushroom_fields'];
const OUT_TAGS = ['minecraft:is_ocean', 'minecraft:is_beach', 'c:is_ocean', 'c:is_beach', 'c:is_river', 'minecraft:is_river', 'c:is_cave', 'c:is_underground', 'minecraft:is_deep_ocean'];

// path.relative ignores case on Windows, so `Minecraft/` or a lowercase drive letter can't slip past (a reviewer,
// 2026-11-21); the same test as tools/headless-test.js's isInside.
function insideMinecraft(p) { const rel = path.relative(path.join(root, 'minecraft'), path.resolve(p)); return rel === '' || (!rel.startsWith('..') && !path.isAbsolute(rel)); }
function usage(msg) { if (msg) console.error(msg); console.error(fs.readFileSync(__filename, 'utf8').split('\n').slice(1, 27).join('\n')); process.exit(2); }
function parseArgs(argv) {
  // No valley check by default (it slices pools along every weirdness zero line). The round pools first applied used
  // --shape round --grid 480 --jitter 0.5 --radius 100 --share 0.5. The pack's setup since 2026-11-21 (the author chose the strong blobs): blob shape, cells 720 with jitter 0.4 (points at
  // least 432 apart), radius 85, edge noise from octave -6 pushing the edge up to about 85 blocks in or out.
  const o = { out: null, grid: 720, radius: 85, share: 1, jitter: 0.4, salt: 7731, valley: false, depth: true, shape: 'blob', run: 'share-s4c', mode: 'keys', edgeAmp: 85, edgeOctave: -6, never: false };
  for (let i = 0; i < argv.length; i++) {
    const a = argv[i]; const v = argv[i + 1];
    if (a === '--out') { o.out = v; i++; }
    else if (a === '--grid') { o.grid = Number(v); i++; }
    else if (a === '--radius') { o.radius = Number(v); i++; }
    else if (a === '--share') { o.share = Number(v); i++; }
    else if (a === '--jitter') { o.jitter = Number(v); i++; }
    else if (a === '--salt') { o.salt = Number(v); i++; }
    else if (a === '--shape') { o.shape = v; i++; }
    else if (a === '--run') { o.run = v; i++; }
    else if (a === '--mode') { o.mode = v; i++; }
    else if (a === '--only') { o.only = v; i++; } // every pool this one biome (a diagnostic: anything else that changes is not a pool)
    else if (a === '--no-valley') o.valley = false;
    else if (a === '--valley') o.valley = true;
    else if (a === '--no-depth') o.depth = false;
    else if (a === '--edge-amp') { o.edgeAmp = Number(v); i++; } // blob: how far (blocks) the noise pushes the edge in or out
    else if (a === '--edge-octave') { o.edgeOctave = Number(v); i++; } // blob: the noise's first octave (-7: lobes ~128 blocks)
    else if (a === '--never') o.never = true; // a control: the same files, but no pool rule can match (dist <= -1000)
    else if (a === '--help') usage();
    else usage('unknown argument: ' + a);
  }
  if (!o.out) usage('--out is required (this prototype never writes the pack)');
  if (!(o.grid >= 128 && o.grid <= 4096 && Number.isInteger(o.grid))) usage('--grid: an integer 128..4096');
  if (!(o.radius >= 50 && o.radius < o.grid / 2)) usage('--radius: at least 50 (the floor) and under half the grid');
  if (!(o.share > 0 && o.share <= 1)) usage('--share: 0 < share <= 1');
  if (!(o.jitter >= 0 && o.jitter <= 1)) usage('--jitter: 0..1');
  if (!['round', 'splotch', 'blob'].includes(o.shape)) usage('--shape: round, splotch or blob');
  if (o.shape === 'blob' && o.radius + o.edgeAmp >= o.grid * (1 - o.jitter) / 2) usage(`--shape blob: radius + edge-amp (${o.radius + o.edgeAmp}) must stay under half the closest cell spacing (${o.grid * (1 - o.jitter) / 2}), or blobs meet the cell border in a straight line`);
  if (!['keys', 'wrap', 'probe'].includes(o.mode)) usage('--mode: keys (density functions as injector keys), wrap (a ridges wrap marks pools, climate keys only) or probe (one never-matching injector with a density-function key)');
  if (insideMinecraft(o.out)) usage('--out must not be inside minecraft/ (prototype only)');
  return o;
}

function poolBiomes(run) {
  const V = path.join(root, 'minecraft/local/visualizer/biomes');
  const tags = {};
  for (const f of fs.readdirSync(V)) for (const [id, e] of Object.entries(JSON.parse(fs.readFileSync(path.join(V, f), 'utf8')))) tags[id] = new Set(e.tags || []);
  const share = JSON.parse(fs.readFileSync(path.join(root, 'minecraft/local/size-tests', run, 'biome-share.json'), 'utf8')).biomes;
  const inj = path.join(root, 'minecraft/kubejs/data/faetouched/lithostitched/biome_injector');
  const targets = new Set();
  for (const f of fs.readdirSync(inj)) { const p = path.join(inj, f); if (!fs.statSync(p).isFile()) continue; const j = JSON.parse(fs.readFileSync(p, 'utf8')); if (j.type === 'lithostitched:replace_fully') j.targets.forEach((t) => targets.add(t)); }
  const isLand = (b) => tags[b] && !b.startsWith('alexscaves:') && !OUT_TAGS.some((t) => tags[b].has(t)) && !(tags[b].has('c:is_stony_shores') && b !== 'regions_unexplored:chalk_cliffs');
  const list = share.map((b) => b.biome).filter((b) => isLand(b) && !targets.has(b) && !KEEP_RARE.includes(b)).sort();
  if (list.length < 90 || list.length > 110) throw new Error(`expected about 104 pool biomes, found ${list.length}`);
  return list;
}

function build(o) {
  const biomes = o.only ? [o.only] : poolBiomes(o.run);
  const files = new Map();
  const put = (rel, obj) => files.set(rel, JSON.stringify(obj, null, 2) + '\n');
  const DF = 'data/faetouched/worldgen/density_function/pool/';
  const cells = (rt, salt) => ({ type: 'lithostitched:cellular', grid_dimensions: { horizontal: o.grid }, jitter: o.jitter, return_type: rt, salt });
  put(DF + 'cell.json', cells('cell_value', o.salt));
  // pick = frac(cell x 997), a precaution: cell_value is the first nextFloat() after seeding a Java LCG from the cell's
  // coordinates. (The early runs' skew, willow_forest in 20 of 119 "pools", was injector tie order, not this.)
  const scaled = { type: 'minecraft:mul', argument1: 'faetouched:pool/cell', argument2: 997 };
  put(DF + 'pick.json', { type: 'minecraft:add', argument1: scaled, argument2: { type: 'minecraft:mul', argument1: { type: 'lithostitched:floor', argument: scaled }, argument2: -1 } });
  if (o.shape === 'round') put(DF + 'dist.json', cells('distance_1', o.salt));
  else if (o.shape === 'blob') {
    // Blob: the distance pushed in and out by a smooth noise (faetouched:pool_edge, octaves from --edge-octave), so the
    // edge wanders in lobes and bays instead of a circle. Vanilla types only; shifted_noise with no shift reads the noise
    // at the block position. The cell value (the biome) still comes from the cell, so a blob stays one biome.
    put('data/faetouched/worldgen/noise/pool_edge.json', { firstOctave: o.edgeOctave, amplitudes: [1, 0.6, 0.3] });
    const edge = { type: 'minecraft:shifted_noise', noise: 'faetouched:pool_edge', shift_x: 0, shift_y: 0, shift_z: 0, xz_scale: 1, y_scale: 0 };
    put(DF + 'dist.json', { type: 'minecraft:add', argument1: cells('distance_1', o.salt), argument2: { type: 'minecraft:mul', argument1: edge, argument2: o.edgeAmp } });
  }
  else {
    // Splotch: the pool's own distance plus a finer cellular's distance (cells of a quarter the size), scaled: lumps on
    // the edge. Still the same pool cells, so the cell value and the biome stay one per pool.
    const fine = { type: 'lithostitched:cellular', grid_dimensions: { horizontal: Math.max(64, Math.round(o.grid / 4)) }, jitter: 1, return_type: 'distance_1', salt: o.salt + 1 };
    put(DF + 'dist.json', { type: 'minecraft:add', argument1: cells('distance_1', o.salt), argument2: { type: 'minecraft:mul', argument1: fine, argument2: -0.6 } });
  }
  if (o.valley) put(DF + 'valley.json', { type: 'minecraft:abs', argument: 'minecraft:overworld/ridges' });
  // Splotch subtracts 0.6 x the fine distance (0 at a fine point, up to ~0.7 x its cell size between points), so the
  // edge bulges out near fine points and stays at the radius between them: the threshold stays the radius.
  const radius = o.radius;
  const n = biomes.length; const w = o.share / n;
  const INJ = 'data/faetouched/lithostitched/biome_injector/pool/';
  if (o.mode === 'probe') {
    // One injector with a density-function key that can never match: does the key alone change the world?
    put(INJ + 'probe.json', { type: 'lithostitched:force_placement', dimension: 'minecraft:overworld', biome: biomes[0], parameters: { 'faetouched:pool/dist': { max_inclusive: -1000 } } });
    return { files, biomes, radius };
  }
  if (o.mode === 'wrap') {
    // The router's ridges (weirdness) wrapped outside the size field (priority 1100 > 1000): inside a pool the value
    // becomes BASE + cell (BASE 2.5, above every slice's upper bound of 2), elsewhere the original. River valleys
    // (|weirdness| < 0.06) keep theirs. The injectors then use climate keys only: weirdness slices of [BASE, BASE+share).
    const BASE = 2.5; const M = { type: 'lithostitched:wrapped_marker' };
    const inPool = { type: 'minecraft:range_choice', input: 'faetouched:pool/cell', min_inclusive: 0, max_exclusive: o.share, when_in_range: { type: 'minecraft:add', argument1: BASE, argument2: 'faetouched:pool/cell' }, when_out_of_range: M };
    const inDisc = { type: 'minecraft:range_choice', input: 'faetouched:pool/dist', min_inclusive: -1000, max_exclusive: radius, when_in_range: inPool, when_out_of_range: M };
    const wrapper = o.valley ? { type: 'minecraft:range_choice', input: M, min_inclusive: -0.06, max_exclusive: 0.06, when_in_range: M, when_out_of_range: inDisc } : inDisc;
    put('data/faetouched/lithostitched/worldgen_modifier/pool_ridges.json', { type: 'lithostitched:wrap_noise_router', dimension: 'minecraft:overworld', target: 'ridges', priority: 1100, wrapper_function: wrapper });
    files.delete(DF + 'valley.json');
    biomes.forEach((b, k) => {
      const params = { weirdness: { min_inclusive: +(BASE + k * w).toFixed(5), max_inclusive: +(BASE + (k + 1) * w - 1e-5).toFixed(5) }, continentalness: { min_inclusive: 0.03 } };
      if (o.depth) params.depth = { max_inclusive: 0.15 };
      put(INJ + `pool_${String(k).padStart(3, '0')}.json`, { type: 'lithostitched:force_placement', dimension: 'minecraft:overworld', biome: b, parameters: params });
    });
    return { files, biomes, radius };
  }
  biomes.forEach((b, k) => {
    const params = {
      'faetouched:pool/dist': { max_inclusive: o.never ? -1000 : +radius.toFixed(2) },
      'faetouched:pool/pick': { min_inclusive: +(k * w).toFixed(6), max_inclusive: +((k + 1) * w - 1e-6).toFixed(6) },
      continentalness: { min_inclusive: 0.03 },
    };
    if (o.depth) params.depth = { max_inclusive: 0.15 };
    if (o.valley) params['faetouched:pool/valley'] = { min_inclusive: 0.06 };
    put(`data/faetouched/lithostitched/biome_injector/pool/pool_${String(k).padStart(3, '0')}.json`, { type: 'lithostitched:force_placement', dimension: 'minecraft:overworld', biome: b, parameters: params });
  });
  return { files, biomes, radius };
}

function main() {
  const o = parseArgs(process.argv.slice(2));
  const { files, biomes, radius } = build(o);
  const out = path.resolve(o.out);
  for (const [rel, text] of files) { const p = path.join(out, 'kubejs', rel); fs.mkdirSync(path.dirname(p), { recursive: true }); fs.writeFileSync(p, text); }
  const frac = o.share * Math.PI * radius * radius / (o.grid * o.grid);
  console.log(`${files.size} files in ${out}: ${biomes.length} pool biomes, grid ${o.grid}, radius ${radius.toFixed(0)}, share ${o.share}, shape ${o.shape}${o.valley ? '' : ', no valley check'}`);
  console.log(`expected: about ${(100 * frac).toFixed(1)}% of inland ground in pools, about one pool per ${(o.grid * o.grid / o.share / 1e6).toFixed(2)} km^2`);
}

if (require.main === module) main();
module.exports = { build, parseArgs, poolBiomes };
