// B-109 diagnosis: compares two kept region files of the same land (run.js --keep-region) block by block and biome
// by biome, to say what differs between two launches and where: biome cells (4x4x4) and blocks by height band, the
// commonest biome and block substitutions, how much of the block difference falls in biome cells that also differ,
// and differences by height (8-block steps) and by position in the chunk (border or interior).
//   node region-diff.js <a/r.390.390.mca> <b/r.390.390.mca> [--centre]   (--centre: only the 256 fingerprinted chunks)
const { readRegion, decodeSection } = require('./mca.js');

const [fa, fb, ...rest] = process.argv.slice(2);
if (!fa || !fb) { console.error('usage: node region-diff.js <a.mca> <b.mca> [--centre]'); process.exit(2); }
const centre = rest.includes('--centre');
const A = readRegion(fa), B = readRegion(fb);
const band = (y) => (y < 0 ? 'below 0' : y < 64 ? '0-63' : y < 128 ? '64-127' : '128 up');
const BANDS = ['below 0', '0-63', '64-127', '128 up'];
const z = () => Object.fromEntries(BANDS.map((b) => [b, { cells: 0, bdiff: 0, blocks: 0, xdiff: 0, xInSameBiome: 0, blocksInSameBiome: 0 }]));
const stat = z();
const biomePairs = new Map(), blockPairs = new Map();
const biomeTot = [new Map(), new Map()];
const blockTot = [new Map(), new Map()];
const byY = new Map();
const byLocal = new Array(16).fill(0).map(() => [0, 0]);
const add = (m, k, n = 1) => m.set(k, (m.get(k) || 0) + n);
let chunks = 0, sameHeight = 0;
for (const [key, ca] of A) {
  const cb = B.get(key);
  if (!cb) continue;
  const [cx, cz] = key.split(',').map(Number);
  if (centre && !(cx >= 12492 && cx <= 12507 && cz >= 12492 && cz <= 12507)) continue;
  chunks++;
  if (ca.Heightmaps && cb.Heightmaps && Buffer.compare(ca.Heightmaps.WORLD_SURFACE, cb.Heightmaps.WORLD_SURFACE) === 0) sameHeight++;
  const secB = new Map(cb.sections.map((s) => [s.Y, s]));
  for (const sa of ca.sections) {
    const sb = secB.get(sa.Y);
    if (!sb) continue;
    const da = decodeSection(sa), db = decodeSection(sb);
    if (!da.blocks || !db.blocks || !da.biomes || !db.biomes) continue;
    const y0 = sa.Y * 16;
    const st = stat[band(y0)];
    const cellSame = new Array(64);
    for (let i = 0; i < 64; i++) {
      st.cells++;
      add(biomeTot[0], `${band(y0)}|${da.biomes[i]}`);
      add(biomeTot[1], `${band(y0)}|${db.biomes[i]}`);
      cellSame[i] = da.biomes[i] === db.biomes[i];
      if (!cellSame[i]) { st.bdiff++; add(biomePairs, `${band(y0)}|${da.biomes[i]} -> ${db.biomes[i]}`); }
    }
    for (let i = 0; i < 4096; i++) {
      const x = i & 15, zz = (i >> 4) & 15, y = i >> 8;
      const cell = ((y >> 2) * 4 + (zz >> 2)) * 4 + (x >> 2);
      st.blocks++;
      if (cellSame[cell]) st.blocksInSameBiome++;
      const a = da.blocks[i], b = db.blocks[i];
      add(blockTot[0], `${band(y0)}|${a}`);
      add(blockTot[1], `${band(y0)}|${b}`);
      const yk = Math.floor((y0 + y) / 8) * 8;
      const e = byY.get(yk) || [0, 0];
      e[0]++;
      const edge = Math.min(x, 15 - x, zz, 15 - zz);
      byLocal[edge][0]++;
      if (a !== b) {
        st.xdiff++;
        if (cellSame[cell]) st.xInSameBiome++;
        add(blockPairs, `${band(y0)}|${a} -> ${b}`);
        e[1]++;
        byLocal[edge][1]++;
      }
      byY.set(yk, e);
    }
  }
}
const pct = (a, b) => (b ? (100 * a / b).toFixed(1) + '%' : '-');
console.log(`chunks compared: ${chunks}; identical WORLD_SURFACE heightmaps: ${sameHeight} (${pct(sameHeight, chunks)})`);
console.log('\nband      biome cells differ   blocks differ   blocks differ where the biome cell is the same');
for (const b of BANDS) { const s = stat[b]; console.log(`${b.padEnd(9)} ${pct(s.bdiff, s.cells).padStart(10)}           ${pct(s.xdiff, s.blocks).padStart(8)}        ${pct(s.xInSameBiome, s.blocksInSameBiome)} (of ${s.blocksInSameBiome} blocks in same-biome cells)`); }
const top = (m, n) => [...m.entries()].sort((p, q) => q[1] - p[1]).slice(0, n);
console.log('\ncommonest biome substitutions (a -> b, cells):');
for (const [k, v] of top(biomePairs, 25)) console.log(`  ${String(v).padStart(7)}  ${k}`);
console.log('\nbiome totals by band (cells, a / b), largest first:');
const keys = new Set([...biomeTot[0].keys(), ...biomeTot[1].keys()]);
const rows = [...keys].map((k) => [k, biomeTot[0].get(k) || 0, biomeTot[1].get(k) || 0]).sort((p, q) => (q[1] + q[2]) - (p[1] + p[2]));
for (const [k, a, b] of rows.slice(0, 40)) console.log(`  ${String(a).padStart(7)} ${String(b).padStart(7)}  ${k}`);
console.log('\ncommonest block substitutions (a -> b):');
for (const [k, v] of top(blockPairs, 40)) console.log(`  ${String(v).padStart(8)}  ${k}`);
console.log('\nblock totals that differ most between a and b (by band):');
const bk = new Set([...blockTot[0].keys(), ...blockTot[1].keys()]);
const brows = [...bk].map((k) => [k, blockTot[0].get(k) || 0, blockTot[1].get(k) || 0]).sort((p, q) => Math.abs(q[1] - q[2]) - Math.abs(p[1] - p[2]));
for (const [k, a, b] of brows.slice(0, 30)) console.log(`  ${String(a).padStart(9)} ${String(b).padStart(9)} ${String(b - a).padStart(8)}  ${k}`);
console.log('\nblocks differing by height (8-block steps):');
for (const [y, [n, d]] of [...byY.entries()].sort((p, q) => p[0] - q[0])) console.log(`  y ${String(y).padStart(4)}  ${pct(d, n).padStart(6)}`);
console.log('\nblocks differing by distance from the chunk border (0 = border column):');
for (let i = 0; i < 8; i++) console.log(`  ${i}  ${pct(byLocal[i][1], byLocal[i][0])}`);
console.log('== done');