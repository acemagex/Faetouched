// B-031's patch survey, the analysis half (knowledge/archive/proposals/biome-distribution.md, step 1).
// Reads the grid that /biome patches (minecraft/kubejs/server_scripts/zz_biome_patches.js) writes,
// joins neighbouring samples of one land biome into patches, and measures each one.
//
//   node tools/biome-patches.js [grid.json] [--floor 50] [--connect 8|4] [--baseline <report.json>] [--out <dir>]
//                               [--sbig 0.155] [--w 0.1]
//
// Defaults: the grid is minecraft/local/visualizer/biome-patches.json; the report goes to
// reference/research/biome-patches.{json,md}. Any other argument is refused, and --help prints this header.
//
// Measures, per patch (water, rivers, beaches and caves are not patches; they only bound them):
//   area           samples x step^2, in blocks^2
//   width          the diameter of a circle of the same area: the yardstick for "four times the width"
//   inscribed      the radius of the largest circle that fits (twice it is the widest point)
//   thin           the share of the patch narrower than twice the floor: what disappears when the
//                  patch is shrunk by the floor and grown back (a morphological opening); a patch
//                  whose whole body is thinner is a sliver
// Patches touching the edge of the square are cut off, so they're counted but left out of the sizes.
// Zones (B-031 step 2, when the grid has the size field `s` from a test variant): a sample is in the massive
// zone if S >= sbig + w/2 (the middle of the blend), medium otherwise; each patch goes to the zone holding
// more than half its samples (a tie goes to medium). Per zone: the share of land samples, the patches' share
// of land, their area-weighted width, thin share and how many clear the floor (inscribed radius >= floor).
// Distances use a chamfer transform (steps of 1 and sqrt 2), so they're good to about one step.
const fs = require('fs');
const path = require('path');
const root = path.resolve(__dirname, '..');

const args = process.argv.slice(2);
if (args.includes('--help') || args.includes('-h')) {
  const lines = fs.readFileSync(__filename, 'utf8').split('\n');
  const end = lines.findIndex((l) => !l.startsWith('//'));
  console.log(lines.slice(0, end).map((l) => l.replace(/^\/\/ ?/, '')).join('\n'));
  process.exit(0);
}
const opt = { floor: 50, baseline: null, out: path.join(root, 'reference/research'), connect: 8, sbig: 0.155, w: 0.1 };
const NUMERIC = ['--floor', '--connect', '--sbig', '--w'];
let grid = path.join(root, 'minecraft/local/visualizer/biome-patches.json');
let gridGiven = false;
for (let i = 0; i < args.length; i++) {
  const a = args[i];
  if (a === '--floor' || a === '--baseline' || a === '--out' || a === '--connect' || a === '--sbig' || a === '--w') {
    const v = args[++i];
    if (v === undefined || v.startsWith('--')) { console.error(`${a} needs a value`); process.exit(1); }
    opt[a.slice(2)] = NUMERIC.includes(a) ? Number(v) : v;
  } else if (a.startsWith('-')) { console.error(`unknown argument ${a}: see --help`); process.exit(1); }
  else if (gridGiven) { console.error(`one grid file only (got ${grid} and ${a})`); process.exit(1); }
  else { grid = a; gridGiven = true; }
}
if (!(opt.floor > 0)) { console.error('--floor must be a positive number of blocks'); process.exit(1); }
if (opt.connect !== 4 && opt.connect !== 8) { console.error('--connect must be 4 or 8'); process.exit(1); }
if (!Number.isFinite(opt.sbig) || !(opt.w > 0)) { console.error('--sbig must be a number and --w a positive number'); process.exit(1); }

const g = JSON.parse(fs.readFileSync(grid, 'utf8'));
const rows = g.rows.map((r) => r.split(',').map((c) => parseInt(c, 36)));
const H = rows.length, W = rows[0].length, step = g.step;
if (rows.some((r) => r.length !== W)) throw new Error('rows of different lengths');
const WATER = /ocean|river|beach|shore|stream|cave|underground|deep_dark/;
const isLand = g.palette.map((id) => !WATER.test(id));
const cell = new Int32Array(W * H);
rows.forEach((r, y) => r.forEach((v, x) => (cell[y * W + x] = v)));
// The size field, when the survey recorded it: 1 where the sample is in the massive zone.
let massive = null;
// Rounded: 0.155 + 0.05 is 0.20500000000000002 in floating point, and the grid stores S to 3 decimals,
// so an exact 0.205 would otherwise count as medium (the reviewer, 2026-11-19).
const zoneLine = Math.round((opt.sbig + opt.w / 2) * 1e6) / 1e6;
if (g.s) {
  if (g.s.length !== H) throw new Error(`s has ${g.s.length} rows, the grid ${H}`);
  massive = new Uint8Array(W * H);
  g.s.forEach((r, y) => {
    const vals = r.split(',').map(Number);
    if (vals.length !== W || vals.some((v) => !Number.isFinite(v))) throw new Error(`s row ${y}: expected ${W} numbers`);
    vals.forEach((v, x) => (massive[y * W + x] = v >= zoneLine ? 1 : 0));
  });
}

// ---- Patches: connected runs of one land biome (8-connected by default: a crumb touching its body
// only at a corner belongs to it; --connect 4 counts it apart) ------------------------------------------------
const label = new Int32Array(W * H).fill(-1);
const patches = [];
const queue = new Int32Array(W * H);
for (let s = 0; s < W * H; s++) {
  if (label[s] >= 0 || !isLand[cell[s]]) continue;
  const id = patches.length, b = cell[s];
  let head = 0, tail = 0, n = 0, edge = false;
  queue[tail++] = s; label[s] = id;
  while (head < tail) {
    const c = queue[head++]; n++;
    const x = c % W, y = (c - x) / W;
    if (x === 0 || y === 0 || x === W - 1 || y === H - 1) edge = true;
    const nb = [x > 0 ? c - 1 : -1, x < W - 1 ? c + 1 : -1, y > 0 ? c - W : -1, y < H - 1 ? c + W : -1];
    if (opt.connect === 8) nb.push(x > 0 && y > 0 ? c - W - 1 : -1, x < W - 1 && y > 0 ? c - W + 1 : -1, x > 0 && y < H - 1 ? c + W - 1 : -1, x < W - 1 && y < H - 1 ? c + W + 1 : -1);
    for (const d of nb) {
      if (d >= 0 && label[d] < 0 && cell[d] === b) { label[d] = id; queue[tail++] = d; }
    }
  }
  patches.push({ biome: g.palette[b], cells: n, edge });
}

// ---- Distance inside each patch to its boundary (two-pass chamfer, within one label) -----------
const SQ2 = Math.SQRT2;
const chamfer = (seed) => { // seed: Float64Array, 0 at sources, Infinity elsewhere; propagates within labels
  const d = seed;
  const fwd = [[-1, 0, 1], [0, -1, 1], [-1, -1, SQ2], [1, -1, SQ2]];
  const bwd = [[1, 0, 1], [0, 1, 1], [1, 1, SQ2], [-1, 1, SQ2]];
  for (const [pass, ys, ye, yi, xs, xe, xi] of [[fwd, 0, H, 1, 0, W, 1], [bwd, H - 1, -1, -1, W - 1, -1, -1]]) {
    for (let y = ys; y !== ye; y += yi) for (let x = xs; x !== xe; x += xi) {
      const c = y * W + x, l = label[c];
      if (l < 0) continue;
      for (const [dx, dy, w] of pass) {
        const nx = x + dx, ny = y + dy;
        if (nx < 0 || ny < 0 || nx >= W || ny >= H) continue;
        const nc = ny * W + nx;
        if (label[nc] === l && d[nc] + w < d[c]) d[c] = d[nc] + w;
      }
    }
  }
  return d;
};
// Boundary cells (a 4-neighbour in another patch, in water, or past the edge) start at 0.5 steps:
// the boundary lies between samples.
const bd = new Float64Array(W * H).fill(Infinity);
for (let c = 0; c < W * H; c++) {
  if (label[c] < 0) continue;
  const x = c % W, y = (c - x) / W, l = label[c];
  if (x === 0 || y === 0 || x === W - 1 || y === H - 1 || label[c - 1] !== l || label[c + 1] !== l || label[c - W] !== l || label[c + W] !== l) bd[c] = 0.5;
}
chamfer(bd);

// ---- Opening by the floor: shrink by r, grow back by r; what's left out is thinner than 2r ----
const r = opt.floor / step;
const core = new Float64Array(W * H).fill(Infinity);
for (let c = 0; c < W * H; c++) if (label[c] >= 0 && bd[c] >= r) core[c] = 0;
chamfer(core);
for (const p of patches) { p.inscribed = 0; p.thinCells = 0; p.massiveCells = 0; }
for (let c = 0; c < W * H; c++) {
  const l = label[c]; if (l < 0) continue;
  const p = patches[l];
  if (massive) p.massiveCells += massive[c];
  if (bd[c] > p.inscribed) p.inscribed = bd[c];
  // Grown back by r plus half a step: samples stand for cells, and a boundary cell's centre is half
  // a step inside the true edge (without it, a 10-block floor marked more as thin than a 50-block one).
  if (!(core[c] <= r + 0.5)) p.thinCells++;
}

// ---- Report -------------------------------------------------------------------------------------
const A = step * step;
const round = (v, k = 0) => Math.round(v * 10 ** k) / 10 ** k;
for (const p of patches) {
  p.area = p.cells * A;
  p.width = round(2 * Math.sqrt(p.area / Math.PI));
  p.inscribedBlocks = round(p.inscribed * step);
  p.thin = round(p.thinCells / p.cells, 3);
  p.sliver = p.inscribed * step < opt.floor;
}
const inner = patches.filter((p) => !p.edge);
const widths = inner.map((p) => p.width).sort((a, b) => a - b);
const pct = (q) => widths.length ? widths[Math.min(widths.length - 1, Math.floor(q * widths.length))] : null;
const landCells = patches.reduce((t, p) => t + p.cells, 0);
const innerCells = inner.reduce((t, p) => t + p.cells, 0);
const meanWidth = widths.reduce((t, w) => t + w, 0) / (widths.length || 1);
// The width of the patch a random point of land is in: big patches count by their area.
const areaWeightedWidth = inner.reduce((t, p) => t + p.width * p.cells, 0) / (innerCells || 1);
const BANDS = [0, 100, 200, 400, 800, 1600, 3200, 6400, Infinity];
const bands = BANDS.slice(0, -1).map((lo, i) => {
  const hi = BANDS[i + 1], ps = inner.filter((p) => p.width >= lo && p.width < hi);
  return { band: `${lo}-${hi === Infinity ? '' : hi}`, patches: ps.length, share: round(ps.length / (inner.length || 1), 3), landArea: round(ps.reduce((t, p) => t + p.cells, 0) / (innerCells || 1), 3) };
});
let baseline = null;
if (opt.baseline) {
  const b = JSON.parse(fs.readFileSync(opt.baseline, 'utf8'));
  // The yardstick is the area-weighted width (the typical biome), not the plain mean, which border
  // crumbs pull down: against the mean (86) "4x" meant 344 blocks, an ordinary medium patch (the analyst, 2026-11-19).
  const base = b.summary.areaWeightedWidth;
  baseline = { file: opt.baseline, areaWeightedWidth: base,
    atLeast4x: round(inner.filter((p) => p.width >= 4 * base).length / (inner.length || 1), 3),
    atLeast3x: round(inner.filter((p) => p.width >= 3 * base).length / (inner.length || 1), 3) };
}
const byBiome = {};
for (const p of inner) { const e = (byBiome[p.biome] = byBiome[p.biome] || { patches: 0, cells: 0 }); e.patches++; e.cells += p.cells; }
const summary = {
  grid: path.relative(root, grid).split(path.sep).join('/'), centre: g.centre, half: g.half, step, samples: g.samples, floor: opt.floor,
  landPatches: patches.length, edgePatches: patches.length - inner.length, interiorPatches: inner.length,
  meanWidth: round(meanWidth), medianWidth: pct(0.5), p10Width: pct(0.1), p90Width: pct(0.9), p98Width: pct(0.98), maxWidth: widths[widths.length - 1] || null,
  areaWeightedWidth: round(areaWeightedWidth),
  slivers: inner.filter((p) => p.sliver).length, sliverShare: round(inner.filter((p) => p.sliver).length / (inner.length || 1), 3),
  thinLandShare: round(inner.reduce((t, p) => t + p.thinCells, 0) / (innerCells || 1), 3),
  landShareOfSamples: round(landCells / (W * H), 3),
};
let zones = null;
if (massive) {
  for (const p of patches) p.zone = 2 * p.massiveCells > p.cells ? 'massive' : 'medium';
  const landMassive = patches.reduce((t, p) => t + p.massiveCells, 0);
  zones = { sbig: opt.sbig, w: opt.w, zoneLine: round(zoneLine, 4), list: ['massive', 'medium'].map((zone) => {
    const ps = inner.filter((p) => p.zone === zone);
    const cells = ps.reduce((t, p) => t + p.cells, 0);
    const ws = ps.map((p) => p.width).sort((a, b) => a - b);
    const clearing = ps.filter((p) => !p.sliver).length;
    const z = { zone,
      landShareOfSamples: round((zone === 'massive' ? landMassive : landCells - landMassive) / (landCells || 1), 3),
      patches: ps.length, landShare: round(cells / (innerCells || 1), 3),
      areaWeightedWidth: round(ps.reduce((t, p) => t + p.width * p.cells, 0) / (cells || 1)),
      medianWidth: ws.length ? ws[Math.floor(ws.length / 2)] : null,
      thinLandShare: round(ps.reduce((t, p) => t + p.thinCells, 0) / (cells || 1), 3),
      floorClearing: clearing, floorClearingShare: round(clearing / (ps.length || 1), 3) };
    if (baseline) {
      z.atLeast4x = round(ps.filter((p) => p.width >= 4 * baseline.areaWeightedWidth).length / (ps.length || 1), 3);
      z.atLeast3x = round(ps.filter((p) => p.width >= 3 * baseline.areaWeightedWidth).length / (ps.length || 1), 3);
    }
    return z;
  }) };
}
const report = { summary, bands, baseline, ...(zones ? { zones } : {}), biomes: Object.entries(byBiome).map(([biome, e]) => ({ biome, patches: e.patches, meanWidth: round(2 * Math.sqrt(e.cells * A / e.patches / Math.PI)) })).sort((a, b) => b.patches - a.patches),
  patches: inner.map((p) => ({ biome: p.biome, width: p.width, inscribed: p.inscribedBlocks, thin: p.thin, sliver: p.sliver, ...(zones ? { zone: p.zone } : {}) })) };
fs.mkdirSync(opt.out, { recursive: true });
fs.writeFileSync(path.join(opt.out, 'biome-patches.json'), JSON.stringify(report, null, 1));
const md = [
  '# Biome patch survey', '',
  `Generated by \`tools/biome-patches.js\` from \`${summary.grid}\`: ${g.samples} samples, a square of ${2 * g.half} blocks around ${g.centre.join(', ')}, every ${step} blocks, Y ${g.y}. Floor ${opt.floor} blocks (proposals/biome-distribution.md). Widths are equal-area diameters, good to about one step.`, '',
  '| Measure | Value |', '|---|---|',
  `| Land patches | ${patches.length} (${inner.length} inside the square, ${summary.edgePatches} cut by its edge and left out) |`,
  `| Mean width | ${summary.meanWidth} blocks |`,
  `| Width of the patch a random point of land is in | ${summary.areaWeightedWidth} blocks |`,
  `| Width percentiles | 10%: ${summary.p10Width}, median: ${summary.medianWidth}, 90%: ${summary.p90Width}, 98%: ${summary.p98Width}, largest: ${summary.maxWidth} |`,
  `| Slivers (no point ${opt.floor} blocks from the edge) | ${summary.slivers} (${round(100 * summary.sliverShare, 1)}% of patches) |`,
  `| Land in parts thinner than ${2 * opt.floor} blocks | ${round(100 * summary.thinLandShare, 1)}% |`,
  ...(baseline ? [`| Against the baseline (typical width ${baseline.areaWeightedWidth}) | ${round(100 * baseline.atLeast4x, 1)}% of patches at least 4x as wide, ${round(100 * baseline.atLeast3x, 1)}% at least 3x |`] : []),
  '', '| Width band (blocks) | Patches | Share of patches | Share of land |', '|---|---|---|---|',
  ...bands.map((b) => `| ${b.band} | ${b.patches} | ${round(100 * b.share, 1)}% | ${round(100 * b.landArea, 1)}% |`),
  '',
  ...(zones ? [
    `Zones by the size field: a sample is massive if S >= ${zones.zoneLine} (sbig ${zones.sbig} + w ${zones.w} / 2); a patch goes to the zone holding most of its samples.`, '',
    `| Zone | Land samples | Patches | Their share of land | Area-weighted width | Median width | Thin land | Clearing the floor${baseline ? ' | At least 3x / 4x the baseline' : ''} |`,
    `|---|---|---|---|---|---|---|---${baseline ? '|---' : ''}|`,
    ...zones.list.map((z) => `| ${z.zone} | ${round(100 * z.landShareOfSamples, 1)}% | ${z.patches} | ${round(100 * z.landShare, 1)}% | ${z.areaWeightedWidth} | ${z.medianWidth === null ? '-' : z.medianWidth} | ${round(100 * z.thinLandShare, 1)}% | ${z.floorClearing} (${round(100 * z.floorClearingShare, 1)}%)${baseline ? ` | ${round(100 * z.atLeast3x, 1)}% / ${round(100 * z.atLeast4x, 1)}%` : ''} |`),
    '',
  ] : []),
];
fs.writeFileSync(path.join(opt.out, 'biome-patches.md'), md.join('\n'));
console.log(`${inner.length} interior land patches; mean width ${summary.meanWidth}, median ${summary.medianWidth}, area-weighted ${summary.areaWeightedWidth}; slivers ${summary.slivers}; thin land ${round(100 * summary.thinLandShare, 1)}%; wrote ${path.relative(root, path.join(opt.out, 'biome-patches.md'))}`);
if (zones) for (const z of zones.list) console.log(`  ${z.zone}: ${round(100 * z.landShareOfSamples, 1)}% of land samples, ${z.patches} patches (${round(100 * z.landShare, 1)}% of land), area-weighted width ${z.areaWeightedWidth}, thin ${round(100 * z.thinLandShare, 1)}%, ${z.floorClearing} clear the floor`);
