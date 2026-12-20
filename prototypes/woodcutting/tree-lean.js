// How lopsided are the pack's Dynamic Trees? Reads a generated world's region files (read-only, no game needed) and,
// for every tree, weighs its branch blocks by cross-section (radius squared) and reports how far the centre of that
// weight sits from the base of the trunk. Asked by the author on 2026-12-18, before any woodcutting step is designed
// round a tree's lean.
//
//   node prototypes/woodcutting/tree-lean.js "<world folder>" [--regions N] [--json out.json]
//
// A tree is the branch blocks reached from a rooty soil block by steps along the six axes. Leaves are not weighed.
const fs = require('fs');
const path = require('path');
const { readRegion, decodeSection } = require('../unium-bench/diag/mca.js');

const args = process.argv.slice(2);
const world = args[0];
if (!world) { console.error('usage: node tree-lean.js "<world folder>" [--regions N] [--json out.json]'); process.exit(1); }
const opt = (name) => { const i = args.indexOf(name); return i < 0 ? null : args[i + 1]; };
const maxRegions = Number(opt('--regions') || 0);
const jsonOut = opt('--json');
const regionDir = path.join(world, 'region');
if (!fs.existsSync(regionDir)) { console.error('STOP: no region folder in ' + world); process.exit(1); }

const isDt = (ns) => ns === 'dynamictrees' || ns === 'dynamictreesplus' || /^dt[a-z]+$/.test(ns);
const SEP = '\u0001';
const branch = new Map(); // "x,y,z" -> { r, name }
const roots = [];
let files = fs.readdirSync(regionDir).filter((f) => /^r\.-?\d+\.-?\d+\.mca$/.test(f));
files.sort((a, b) => fs.statSync(path.join(regionDir, b)).size - fs.statSync(path.join(regionDir, a)).size);
if (maxRegions) files = files.slice(0, maxRegions);
let chunksRead = 0, skipped = 0;
for (const f of files) {
  let chunks;
  try { chunks = readRegion(path.join(regionDir, f)); } catch (e) { skipped++; console.error('skipped ' + f + ': ' + e.message); continue; }
  for (const c of chunks.values()) {
    if (!c.sections || c.xPos === undefined) continue;
    chunksRead++;
    for (const sec of c.sections) {
      const bs = sec.block_states;
      if (!bs || !bs.palette) continue;
      let any = false;
      const pal = bs.palette.map((e) => {
        const name = e.Name, ns = name.slice(0, name.indexOf(':'));
        if (!isDt(ns)) return { Name: '' };
        if (name.endsWith('_branch')) { any = true; return { Name: 'b' + SEP + name + SEP + ((e.Properties && e.Properties.radius) || '8') }; }
        if (name.includes(':rooty_')) { any = true; return { Name: 'r' + SEP + name }; }
        return { Name: '' };
      });
      if (!any) continue;
      const { blocks } = decodeSection({ block_states: { palette: pal, data: bs.data } });
      const y0 = sec.Y * 16, x0 = c.xPos * 16, z0 = c.zPos * 16;
      for (let i = 0; i < 4096; i++) {
        const v = blocks[i];
        if (!v) continue;
        const x = x0 + (i & 15), z = z0 + ((i >> 4) & 15), y = y0 + (i >> 8);
        const p = v.split(SEP);
        if (p[0] === 'b') branch.set(x + ',' + y + ',' + z, { r: Number(p[2]), name: p[1] });
        else roots.push([x, y, z]);
      }
    }
  }
}

const DIRS = [[1, 0, 0], [-1, 0, 0], [0, 1, 0], [0, -1, 0], [0, 0, 1], [0, 0, -1]];
const seen = new Set();
const trees = [];
let merged = 0, bare = 0;
for (const [rx, ry, rz] of roots) {
  const start = rx + ',' + (ry + 1) + ',' + rz;
  if (!branch.has(start)) { bare++; continue; }
  if (seen.has(start)) { merged++; continue; }
  const stack = [[rx, ry + 1, rz]];
  seen.add(start);
  let m = 0, sx = 0, sy = 0, sz = 0, n = 0, top = ry + 1, cm = 0, cx = 0, cz = 0;
  const names = {};
  while (stack.length) {
    const [x, y, z] = stack.pop();
    const b = branch.get(x + ',' + y + ',' + z);
    const w = b.r * b.r;
    m += w; sx += w * x; sy += w * y; sz += w * z; n++;
    if (x !== rx || z !== rz) { cm += w; cx += w * x; cz += w * z; } // the crown: everything off the trunk's own column
    if (y > top) top = y;
    names[b.name] = (names[b.name] || 0) + 1;
    for (const [dx, dy, dz] of DIRS) {
      const k = (x + dx) + ',' + (y + dy) + ',' + (z + dz);
      if (branch.has(k) && !seen.has(k)) { seen.add(k); stack.push([x + dx, y + dy, z + dz]); }
    }
  }
  const dx = sx / m - rx, dz = sz / m - rz, h = sy / m - ry;
  const off = Math.hypot(dx, dz);
  const species = Object.entries(names).sort((a, b) => b[1] - a[1])[0][0].replace(/_branch$/, '');
  const crown = cm ? Math.hypot(cx / cm - rx, cz / cm - rz) : 0, crownShare = cm / m;
  trees.push({ species, blocks: n, height: top - ry, off, h, crown, crownShare, angle: Math.atan2(off, Math.max(h, 0.5)) * 180 / Math.PI, dir: Math.atan2(dz, dx) });
}

const q = (a, p) => { if (!a.length) return 0; const s = [...a].sort((x, y) => x - y); return s[Math.min(s.length - 1, Math.floor(p * s.length))]; };
const share = (a, f) => (a.length ? Math.round(100 * a.filter(f).length / a.length) : 0);
function row(label, ts) {
  const off = ts.map((t) => t.off), ang = ts.map((t) => t.angle), hs = ts.map((t) => t.height);
  return [label, ts.length, q(hs, 0.5), q(off, 0.5).toFixed(2), q(off, 0.9).toFixed(2), share(off, (o) => o >= 0.5) + '%', share(off, (o) => o >= 1) + '%', share(off, (o) => o >= 2) + '%', q(ang, 0.5).toFixed(1), q(ang, 0.9).toFixed(1)];
}
const big = trees.filter((t) => t.blocks >= 6);
const by = {};
for (const t of big) (by[t.species] = by[t.species] || []).push(t);
const rows = [row('ALL TREES', big)];
for (const s of Object.keys(by).sort((a, b) => by[b].length - by[a].length)) if (by[s].length >= 15) rows.push(row(s, by[s]));

console.log(`world: ${world}`);
console.log(`regions read: ${files.length - skipped} of ${files.length}${maxRegions ? ' (largest ' + maxRegions + ')' : ''}; chunks: ${chunksRead}; branch blocks: ${branch.size}; rooty blocks: ${roots.length}`);
console.log(`trees: ${trees.length} (${big.length} with 6 or more branch blocks); roots with no branch above: ${bare}; roots reached from another tree's branches (grown together): ${merged}`);
console.log('');
console.log('| Species | Trees | Median height | Offset, median (blocks) | Offset, 90th pct | Off 0.5+ | Off 1+ | Off 2+ | Lean, median (deg) | Lean, 90th pct |');
console.log('|---|---|---|---|---|---|---|---|---|---|');
for (const r of rows) console.log('| ' + r.join(' | ') + ' |');
const cr = big.filter((t) => t.crownShare > 0).map((t) => t.crown), cs = big.map((t) => t.crownShare);
console.log('');
console.log(`the crown alone (branch blocks off the trunk's column): ${Math.round(100 * q(cs, 0.5))}% of a tree's weight at the median; its own centre sits ${q(cr, 0.5).toFixed(2)} blocks off the trunk at the median, ${q(cr, 0.9).toFixed(2)} at the 90th percentile; ${share(cr, (o) => o >= 1)}% of crowns are off by a block or more, ${share(cr, (o) => o >= 2)}% by two or more`);
// Is the direction even? Eight compass sectors over trees that lean at least half a block.
const sect = new Array(8).fill(0);
const leaners = big.filter((t) => t.off >= 0.5);
for (const t of leaners) sect[Math.floor(((t.dir + Math.PI) / (2 * Math.PI)) * 8) % 8]++;
console.log('');
console.log(`direction of the ${leaners.length} trees off by half a block or more, in eight sectors from west round by north: ${sect.join(', ')}`);
if (jsonOut) fs.writeFileSync(jsonOut, JSON.stringify({ world, regions: files.length - skipped, trees: big }, null, 0));
