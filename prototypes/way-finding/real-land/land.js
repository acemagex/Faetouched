'use strict';
// The land of land.txt, for a program that looks for ways: const land = require('./land.js').load()
//   land.at(x, y, z)      one letter (KEY), or null outside it
//   land.tops(x, z, high, low), free(x, y, z, height, grow), harm(x, y, z), open(x, y, z, dx, dz, most)
//                         the four questions leshyLeap asks (kubejs/server_scripts/faetouched_leshy_leap.js), for a box 1.9 wide
// Run by itself it prints what is stored, as a check: node prototypes/way-finding/real-land/land.js
const fs = require('fs');
const path = require('path');

const KEY = {
  '#': 'a whole solid block', '.': 'nothing that stops a creature: air, grass, flowers', '~': 'water',
  '!': 'a solid block that burns whoever stands on it (magma)', t: 'a thin post that stops a box: bamboo, a thin branch, an icicle', l: 'leaves, taken as solid',
};
const WIDE = 0.95;

// A column is its letters from the bottom up, each with how many in a row: "#30.26". Columns are parted by spaces, "=n" repeats
// the one before n more times; a line is one z, from the least x.
function load(file = path.join(__dirname, 'land.txt')) {
  const [head, ...lines] = fs.readFileSync(file, 'utf8').trim().split('\n'), [x0, x1, y0, y1, z0] = head.split(' ').map(Number);
  const rows = lines.map((l) => l.split(' ').flatMap((c, i, all) => (c[0] === '=' ? Array(Number(c.slice(1))).fill(all[i - 1]) : [c])).map((c) => c.replace(/(\D)(\d+)/g, (_, k, n) => k.repeat(Number(n)))));
  if (rows.some((r) => r.length !== x1 - x0 + 1 || r.some((c) => c.length !== y1 - y0 + 1))) throw new Error('land.txt is damaged');
  const at = (x, y, z) => { const r = rows[z - z0]; return !r || x < x0 || x > x1 || y < y0 || y > y1 ? null : r[x - x0][y - y0]; };
  const stops = (x, y, z) => { const c = at(x, y, z); return c === null ? y < y0 : '#!tl'.includes(c); };
  const free = (x, y, z, height, grow = 0) => {
    const w = WIDE + grow;
    for (let bx = Math.floor(x - w + 1e-6); bx <= Math.floor(x + w - 1e-6); bx++) for (let bz = Math.floor(z - w + 1e-6); bz <= Math.floor(z + w - 1e-6); bz++) {
      for (let by = Math.floor(y + 0.01); by <= Math.floor(y + height - 1e-6); by++) if (stops(bx, by, bz) || at(bx, by, bz) === '~') return false;
    }
    return true;
  };
  const stands = (x, y, z) => { for (const i of [-0.94, 0.94]) for (const k of [-0.94, 0.94]) if (stops(Math.floor(x + i), Math.floor(y - 0.5), Math.floor(z + k))) return true; return false; };
  return {
    x0, x1, y0, y1, z0, z1: z0 + rows.length - 1, at, free,
    tops(x, z, high, low) {
      const list = [];
      for (let y = Math.floor(high) + 4, air = 0; y >= Math.floor(low) - 1; y--) {
        if (!stops(Math.floor(x), y, Math.floor(z))) { air++; continue; }
        if (air >= 4 && y + 1 <= high + 0.01 && y + 1 >= low - 0.01) list.push(y + 1);
        air = 0;
      }
      return list;
    },
    harm(x, y, z) {
      for (let i = -1; i <= 1; i++) for (let k = -1; k <= 1; k++) if (at(Math.floor(x) + i, Math.floor(y - 0.5), Math.floor(z) + k) === '!') return true;
      return at(Math.floor(x), Math.floor(y + 0.01), Math.floor(z)) === '~';
    },
    open(x, y, z, dx, dz, most) { // up and down steps of one block
      let far = 0;
      while (far < most) {
        const step = Math.min(1, most - far), px = x + dx * (far + step), pz = z + dz * (far + step);
        if (free(px, y, pz, 4.95)) { if (!stands(px, y, pz)) { if (!free(px, y - 1, pz, 4.95) || !stands(px, y - 1, pz)) break; y -= 1; } } else if (free(px, y + 1, pz, 4.95)) y += 1; else break;
        far += step;
      }
      return far;
    },
  };
}

if (require.main === module) {
  const l = load(), n = {};
  for (let x = l.x0; x <= l.x1; x++) for (let z = l.z0; z <= l.z1; z++) for (let y = l.y0; y <= l.y1; y++) n[l.at(x, y, z)] = (n[l.at(x, y, z)] || 0) + 1;
  console.log(`x ${l.x0} to ${l.x1}, y ${l.y0} to ${l.y1}, z ${l.z0} to ${l.z1}`);
  for (const [k, v] of Object.entries(KEY)) console.log(`  ${k} ${n[k] || 0}  ${v}`);
}
module.exports = { load, KEY };
