// Finds open edges: places where somebody who walks one step to the side would fall nine blocks or more. A shorter fall is the side
// of a winding stair, and nothing hurts anybody in the castle. Rooms, walls and bridges must have none.
// The rims of the island and of its islets are open on purpose, and are only counted.
//   node prototypes/wicket-island-castle/edges.js      ends with 1 if a room has an open edge
'use strict';
const { Grid } = require('./grid.js');
const { Walker } = require('./walk.js');

const HALF = 0.3, TALL = 1.8, DEEP = 8.9;

/** How far somebody falls who steps to (x, z) from the height h: undefined if something stands in the way, 0 in water. */
function drop(w, x, z, h) {
  for (let Y = Math.floor(h + TALL); Y > -32; Y--) {
    let top = -99;
    for (let Z = Math.floor(z - HALF); Z <= Math.floor(z + HALF); Z++) for (let X = Math.floor(x - HALF); X <= Math.floor(x + HALF); X++) {
      const k = w.kind(X, Y, Z);
      if (k === 'wet') return 0;
      for (const b of k === undefined ? [[0, 0, 0, 1, 1, 1]] : k) if (X + b[0] < x + HALF && X + b[3] > x - HALF && Z + b[2] < z + HALF && Z + b[5] > z - HALF && Y + b[1] < h + TALL) top = Math.max(top, Y + b[4]);
    }
    if (top > h + 0.6) return undefined;
    if (top > -99) return Math.max(0, h - top);
  }
  return Infinity;
}

/** Beyond the walls and their towers all is island, islet or bridge between them, and its rims are meant to be open. */
const ground = (x, z) => Math.abs(x) > 73 || z > 50 || z < -88;

/** Every step to the side that ends deep below: from where (x, h, z), which way, and how deep. */
function* open(w) {
  for (const [key, heights] of w.seen) {
    const i = Math.floor(key / 4096) - 1000, j = key % 4096 - 1000;
    if (!(i & 1) || !(j & 1)) continue;
    for (const h of heights) for (const [a, b] of [[1, 0], [-1, 0], [0, 1], [0, -1]]) {
      const half = drop(w, (i + a) / 2, (j + b) / 2, h), one = half === undefined ? undefined : drop(w, i / 2 + a, j / 2 + b, h);
      if (one !== undefined && one >= DEEP) yield { x: i / 2, h, z: j / 2, a, b, deep: one };
    }
  }
}

function main() {
  const { grid, kit } = require('./see.js').make(), w = new Walker(grid).walk(0.5, 101, 6.5), by = new Map();
  const at = (x, y, z) => {
    let best;
    for (const r of kit.rooms) {
      const a = r.r ?? r.a, b = r.r ?? r.b;
      if (Math.abs(x - r.x) > a + 1.5 || Math.abs(z - r.z) > b + 1.5 || y < r.y || y > r.y + 7) continue;
      if (!best || y - r.y < y - best.y) best = r;
    }
    return best ? best.name : ground(x, z) ? 'the island' : 'the way at y ' + 8 * Math.round(y / 8);
  };
  for (const { x, h, z, a, b, deep } of open(w)) {
    const n = at(x, h, z);
    if (!by.has(n)) by.set(n, []);
    by.get(n).push([Math.floor(x) + a, Math.round(h), Math.floor(z) + b, deep]);
  }
  let bad = 0;
  for (const [n, l] of [...by].sort((p, q) => q[1].length - p[1].length)) {
    if (n !== 'the island') bad += l.length;
    console.log(`${String(l.length).padStart(5)}  ${n}: ${l.filter((_, i) => i % Math.ceil(l.length / 6) === 0).map(([x, y, z, d]) => `${x} ${y} ${z} (${d === Infinity ? 'for ever' : Math.round(d)})`).join(', ')}`);
  }
  console.log(`${bad} open edges in rooms and on walls`);
  process.exitCode = bad ? 1 : 0;
}

module.exports = { drop, open, ground, Grid };
if (require.main === module) main();
