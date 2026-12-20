// Summarises a cave measurement run (zz_cave_share.js output): node prototypes/caves/report.js <dir> [--json out.json]
// <dir> holds caves/cave-share.json and caves/cave-chunks.json (what tools/headless-test.js --collect-dir copied).
// Cave biomes: tagged c:is_cave or c:is_underground, or in the alexscaves namespace.
'use strict';
const fs = require('fs');
const path = require('path');

const dir = process.argv[2];
if (!dir) { console.error('usage: node prototypes/caves/report.js <dir> [--json out.json]'); process.exit(2); }
const jsonOut = process.argv.indexOf('--json') > 0 ? process.argv[process.argv.indexOf('--json') + 1] : null;
const read = (f) => { const p = path.join(dir, 'caves', f); return fs.existsSync(p) ? JSON.parse(fs.readFileSync(p, 'utf8')) : null; };
const share = read('cave-share.json');
const chunks = read('cave-chunks.json');
const pct = (a, b) => (b ? (100 * a) / b : 0);
const r1 = (v) => Math.round(v * 10) / 10;
const r2 = (v) => Math.round(v * 100) / 100;
const isCave = (b) => b.tags.includes('c:is_cave') || b.tags.includes('c:is_underground') || b.biome.startsWith('alexscaves:');
const bandName = (bands, i) => (i < bands.length - 1 ? `${bands[i]}..${bands[i + 1]}` : `${bands[i]}..surface`);
const out = {};

function bandTable(label, bands, rows) {
  console.log(`\n${label}`);
  console.log('band            cells    open%   air%  water%  lava%');
  let c = 0, o = 0, a = 0, w = 0, l = 0;
  rows.forEach((r, i) => {
    const open = r.air + r.water + r.lava;
    c += r.cells; o += open; a += r.air; w += r.water; l += r.lava;
    console.log(`${bandName(bands, i).padEnd(14)} ${String(r.cells).padStart(8)}  ${r1(pct(open, r.cells)).toFixed(1).padStart(6)} ${r1(pct(r.air, r.cells)).toFixed(1).padStart(6)} ${r1(pct(r.water, r.cells)).toFixed(1).padStart(6)} ${r1(pct(r.lava, r.cells)).toFixed(1).padStart(6)}`);
  });
  console.log(`${'all'.padEnd(14)} ${String(c).padStart(8)}  ${r1(pct(o, c)).toFixed(1).padStart(6)} ${r1(pct(a, c)).toFixed(1).padStart(6)} ${r1(pct(w, c)).toFixed(1).padStart(6)} ${r1(pct(l, c)).toFixed(1).padStart(6)}`);
  return { cells: c, open: r2(pct(o, c)), air: r2(pct(a, c)), water: r2(pct(w, c)), lava: r2(pct(l, c)), bands: rows.map((r) => r2(pct(r.air + r.water + r.lava, r.cells))) };
}

function biomeTable(label, data) {
  const total = data.biomes.reduce((s, b) => s + b.open, 0);
  const caves = data.biomes.filter(isCave);
  const caveTotal = caves.reduce((s, b) => s + b.open, 0);
  console.log(`\n${label}: ${data.biomes.length} biomes in open cells; cave biomes ${caves.length}, ${r1(pct(caveTotal, total))}% of open cells`);
  const nTiles = data.tiles ? data.tiles * data.tiles : 0;
  console.log('biome                                        %open  %ofCave  tilesPresent  tileSd(%ofTileOpen)');
  const rows = caves.map((b) => {
    let present = null, sd = null;
    if (nTiles && b.tiles) {
      const shares = b.tiles.map((c, n) => pct(c, data.tileOpen[n]));
      const mean = shares.reduce((s, v) => s + v, 0) / nTiles;
      sd = Math.sqrt(shares.reduce((s, v) => s + (v - mean) * (v - mean), 0) / nTiles);
      present = shares.filter((v) => v > 0).length;
    }
    return { biome: b.biome, open: r2(pct(b.open, total)), ofCave: r2(pct(b.open, caveTotal)), present, sd: sd === null ? null : r2(sd), bands: b.bands };
  });
  rows.forEach((r) => console.log(`${r.biome.padEnd(44)} ${r.open.toFixed(2).padStart(5)}  ${r.ofCave.toFixed(2).padStart(7)}  ${String(r.present ?? '').padStart(12)}  ${String(r.sd ?? '').padStart(8)}`));
  if (caves.length) {
    const sh = rows.map((r) => r.ofCave);
    const mean = sh.reduce((s, v) => s + v, 0) / sh.length;
    const cv = Math.sqrt(sh.reduce((s, v) => s + (v - mean) * (v - mean), 0) / sh.length) / mean;
    console.log(`even share would be ${r2(100 / caves.length)}% each; coefficient of variation of the shares ${r2(cv)}; max/min ${r1(Math.max(...sh) / Math.min(...sh))}`);
  }
  return { biomes: data.biomes.length, caveBiomes: caves.length, caveShareOfOpen: r2(pct(caveTotal, total)), rows };
}

if (share) {
  console.log(`# noise grid: radius ${share.radius}, step ${share.step}, ${share.columns} columns, ${share.seconds} s (no carvers)`);
  out.share = bandTable('open cells below the surface by Y band (noise only)', share.bands, share.byBand);
  out.share.biomes = biomeTable('cave biomes in open noise cells', share);
}
if (chunks) {
  console.log(`\n# real chunks: ${chunks.chunks} chunks in ${chunks.patches.length} patches, ${chunks.columns} columns, ${chunks.seconds} s (${chunks.genSeconds ?? '?'} s generating)`);
  if (chunks.openRuns) console.log(`open runs (sum len^2 / sum len): vertical ${chunks.openRuns.vertical}, horizontal ${chunks.openRuns.horizontal}`);
  out.openRuns = chunks.openRuns;
  if (chunks.floating) console.log(`floating pieces (solid runs of 1-6 with open above and below): ${chunks.floating.pieces} (${chunks.floating.perThousandColumns} per 1000 columns, ${chunks.floating.blocks} blocks)`);
  out.floating = chunks.floating;
  console.log('patch open%: ' + chunks.patches.map((p) => `${p.chunkX * 16},${p.chunkZ * 16}: ${p.open}`).join('; '));
  out.real = bandTable('real chunks, everything (noise, carvers, structures)', chunks.bands, chunks.real);
  out.noise = bandTable('same columns, noise only', chunks.bands, chunks.noise);
  out.real.biomes = biomeTable('cave biomes in open real cells (patches only: too few for shares)', chunks);
}
if (jsonOut) fs.writeFileSync(jsonOut, JSON.stringify(out, null, 2) + '\n');
