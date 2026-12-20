// B-109 diagnosis: for every block type, how many of its positions two kept region files of the same land share
// (overlap = both / either). A feature placed with the same random seed in both launches gives overlap near 100% for
// its blocks; one placed with a different seed gives near 0%. Says which features repeat between launches and which
// do not.   node block-overlap.js <a.mca> <b.mca> [--min 200]   (types with fewer positions than --min are left out)
const { readRegion, decodeSection } = require('./mca.js');

const args = process.argv.slice(2);
const files = args.filter((a) => !a.startsWith('--') && !/^\d+$/.test(a));
const mi = args.indexOf('--min');
const min = mi >= 0 ? Number(args[mi + 1]) : 200;
const [A, B] = files.map(readRegion);
const tot = new Map();
const get = (k) => { let e = tot.get(k); if (!e) { e = { a: 0, b: 0, both: 0, ylo: 999, yhi: -999 }; tot.set(k, e); } return e; };
for (const [key, ca] of A) {
  const cb = B.get(key);
  if (!cb) continue;
  const secB = new Map(cb.sections.map((s) => [s.Y, s]));
  for (const sa of ca.sections) {
    const sb = secB.get(sa.Y);
    if (!sb) continue;
    const da = decodeSection(sa).blocks, db = decodeSection(sb).blocks;
    if (!da || !db) continue;
    for (let i = 0; i < 4096; i++) {
      const a = da[i], b = db[i];
      const y = sa.Y * 16 + (i >> 8);
      const ea = get(a);
      ea.a++;
      if (y < ea.ylo) ea.ylo = y;
      if (y > ea.yhi) ea.yhi = y;
      if (a === b) ea.both++;
      else { const eb = get(b); eb.b++; if (y < eb.ylo) eb.ylo = y; if (y > eb.yhi) eb.yhi = y; }
    }
  }
}
const rows = [];
for (const [k, e] of tot) {
  const a = e.a, b = e.both + e.b, either = a + b - e.both;
  if (Math.max(a, b) < min) continue;
  rows.push({ k, a, b, ov: either ? e.both / either : 1, y: `${e.ylo}..${e.yhi}` });
}
rows.sort((p, q) => p.ov - q.ov);
for (const r of rows) console.log(`${(100 * r.ov).toFixed(1).padStart(6)}%  ${String(r.a).padStart(9)} ${String(r.b).padStart(9)}  y ${r.y.padEnd(10)} ${r.k}`);
console.log(`== ${rows.length} block types with at least ${min} positions`);