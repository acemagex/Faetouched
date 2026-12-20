'use strict';
// The figures in README.md, from cases.json: node prototypes/way-finding/real-land/count.js
const { cases } = require('./cases.json'), from = cases.filter((c) => c.from), n = (l, f) => l.filter(f).length, why = {};
for (const c of from) for (const r of [c.leapFromStanding, c.leapFromSprint]) if (typeof r === 'string') why[r] = (why[r] || 0) + 1;
console.log(`${cases.length} goals, ${from.length} with a start; cut within four blocks: ${n(from, (c) => c.straight <= 4 && c.straight < c.away - 0.1)}; no room to stand at the goal: ${n(cases, (c) => !c.room)}; open all the way: ${n(from, (c) => c.away > 0 && c.straight >= c.away - 0.1)}`);
for (const [w, k] of Object.entries(why).sort((a, b) => b[1] - a[1])) console.log(`  ${k}  ${w}`);

// what stands in the box where the straight way ends, a block on: over a step it could take (1 up), or nothing to stand on
const land = require('./land.js').load(), cut = {};
for (const c of from.filter((q) => q.straight < q.away - 0.1)) {
  const [gx, , gz] = c.goal, dx = gx + 0.5 - c.from[0], dz = gz + 0.5 - c.from[2], gap = Math.hypot(dx, dz);
  let [x, y, z] = c.from;
  for (let d = 1; d <= c.straight; d++) { const px = c.from[0] + dx / gap * d, pz = c.from[2] + dz / gap * d; if (!land.free(px, y, pz, 4.95)) y += 1; else if (land.open(px, y, pz, 0, 0, 1) === 0 && land.free(px, y - 1, pz, 4.95)) y -= 1; x = px; z = pz; }
  x += dx / gap; z += dz / gap;
  const seen = new Set();
  for (let bx = Math.floor(x - 0.95); bx <= Math.floor(x + 0.95); bx++) for (let bz = Math.floor(z - 0.95); bz <= Math.floor(z + 0.95); bz++) for (let by = y + 1; by < y + 6; by++) if ('#!tl~'.includes(land.at(bx, by, bz))) seen.add(land.at(bx, by, bz));
  const k = [...seen].sort().join('') || 'a drop of two or more';
  cut[k] = (cut[k] || 0) + 1;
}
console.log('the straight way is cut by (letters as in land.js):', Object.entries(cut).sort((a, b) => b[1] - a[1]).map(([k, v]) => `${k} ${v}`).join(', '));
