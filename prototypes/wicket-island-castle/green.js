// What grows and flows: trees, ivy on walls, curtains of leaves over the cliffs, waterfalls.
'use strict';
const { noise, noise3, hash, hash3, clamp, smooth, WIDE } = require('./grid.js');
const { PART, among, wildness } = require('./palette.js');
const { tree } = require('./land.js');
const { OUT, ALL } = require('./kit.js');

const keeps = '[distance=1,persistent=true,waterlogged=false]';
const LEAF = {
  deep: (x, y, z) => among([['dark_oak_leaves', 4], ['spruce_leaves', 2], ['biomesoplenty:willow_leaves', 3]], clamp(noise3(x, y, z, 4, 90) * 1.4 - 0.2, 0, 0.999)),
  moon: (x, y, z) => among([['biomeswevegone:blue_enchanted_leaves', 5], ['biomesoplenty:magic_leaves', 2]], clamp(noise3(x, y, z, 4, 91) * 1.4 - 0.2, 0, 0.999)),
  violet: (x, y, z) => among([['biomesoplenty:jacaranda_leaves', 4], ['biomeswevegone:indigo_jacaranda_leaves', 3]], clamp(noise3(x, y, z, 4, 92) * 1.4 - 0.2, 0, 0.999)),
};

/** Curtains of leaves that hang down a wall or a cliff from (x, y, z), standing out to `dir`. */
function curtainOf(kit, x, y, z, dir, long, leaf = LEAF.deep) {
  const [dx, dz] = OUT[dir];
  for (let j = 0; j < long; j++) {
    if (!kit.g.empty(x + dx, y - j, z + dz)) continue;
    kit.set(x + dx, y - j, z + dz, leaf(x, y - j, z) + keeps);
  }
}

/** Ivy on every wall that looks out, thick where the castle is wild, and never over a window. */
function ivy(kit) {
  const { g } = kit, glass = g.names.map((n) => /glass|froglight|shroomlight|lantern/.test(n)), stone = g.names.map((n) => /brick|stone|deepslate|andesite|calcite|cobble|chalk|dacite/.test(n) && !/stairs|slab|wall\[|sand/.test(n));
  const puts = [];
  for (let y = 101; y <= 182; y++) for (let z = -90; z <= 52; z++) for (let x = -84; x <= 84; x++) {
    if (!g.empty(x, y, z) || kit.inner[((y + 32) * WIDE + z + 208) * WIDE + x + 208]) continue;
    for (const d of ALL) {
      const [dx, dz] = OUT[d], k = g.cells[((y + 32) * WIDE + z - dz + 208) * WIDE + x - dx + 208];
      if (!stone[k]) continue;
      // it climbs from the ground and hangs from ledges
      const w = wildness(x, y, z), high = 101 + 34 * w * (0.4 + noise(x + z, 3, 6, 95)) + 7 * noise(x, z, 5, 96);
      const n = noise3(x, y * 0.55, z, 5, 97);
      if (n < 0.34 + w * 0.5 - clamp((y - high) / 14) * 0.6) {
        let near = false;
        for (let a = -1; a <= 1 && !near; a++) for (let b = -1; b <= 1; b++) if (glass[g.cells[((y + b + 32) * WIDE + z - dz + (dx ? a : 0) + 208) * WIDE + x - dx + (dz ? a : 0) + 208]]) near = true;
        if (!near) puts.push([x, y, z, d, n]);
      }
      break;
    }
  }
  for (const [x, y, z, d, n] of puts) {
    if (n < 0.27) kit.set(x, y, z, LEAF.deep(x, y, z) + keeps);
    else kit.set(x, y, z, `vine[north=${d === 's'},south=${d === 'n'},east=${d === 'w'},west=${d === 'e'},up=false]`);
  }
}

/** Water that falls from (x, y, z) down to `low`, `wide` blocks along x. */
function fall(kit, x, y, z, wide, low) {
  for (let i = 0; i < wide; i++) for (let j = y; j >= low + Math.round(6 * noise(x + i, z, 2, 99)); j--) kit.set(x + i, j, z, 'water[level=8]');
}

/**
 * The grotto under the gate: a wide mouth in the front cliff, lit from within, out of which the island's spring falls into the clouds.
 * Two thinner falls leave the meadow on both sides.
 */
function springs(kit) {
  for (let z = 44; z <= 72; z++) for (let y = 78; y <= 93; y++) for (let x = -11; x <= 11; x++) {
    const d = Math.hypot(x / (8.5 + Math.max(0, z - 54) * 0.12), (y - 84) / 7.5, z < 50 ? (z - 50) / 7 : 0) + (noise3(x, y, z, 4, 102) - 0.5) * 0.3;
    if (d < 1) kit.set(x, y, z, 'air');
    else if (d < 1.35 && !kit.g.empty(x, y, z)) kit.set(x, y, z, PART.rock);
  }
  const edge = (x) => { let z = 80; while (z > 40 && kit.g.empty(x, 77, z)) z--; return z; };
  for (let x = -2; x <= 2; x++) {
    const e = edge(x);
    for (let z = 46; z <= e + 1; z++) { if (z <= e) kit.set(x, 77, z, PART.rock); kit.set(x, 78, z, 'water[level=0]'); for (let y = 79; y < 84; y++) kit.set(x, y, z, 'air'); }
    for (let y = 78; y >= 30; y--) kit.set(x, y, e + 1, 'water[level=8]');
  }
  for (const [x, y, z] of [[-6, 82, 52], [6, 83, 51], [-4, 88, 49], [4, 87, 50], [0, 89, 48]]) kit.set(x, y, z, 'shroomlight');
  // from the meadow's edge, left and right of the gate
  for (const [x0, wide] of [[-49, 3], [41, 4]]) for (let x = x0; x < x0 + wide; x++) {
    let z = 110;
    while (z > 40 && !(kit.tops.get(x + ',' + z)?.top >= 96)) z--;
    const y = kit.tops.get(x + ',' + z).top;
    for (let k = z - 7; k <= z; k++) { kit.set(x, kit.tops.get(x + ',' + k)?.top ?? y, k, 'water[level=0]'); }
    for (let j = y; j >= 34; j--) kit.set(x, j, z + 1, 'water[level=8]');
  }
}

/** Green over the island's rim: leaves and vines that hang down its cliffs. */
function rim(kit) {
  for (const [key, l] of kit.tops) {
    const [x, z] = key.split(',').map(Number);
    if (z > 40 && (Math.abs(x) < 9 || x > -52 && x < -44 || x > 38 && x < 47)) continue;
    for (const d of ALL) {
      const [dx, dz] = OUT[d];
      if (kit.tops.has((x + dx) + ',' + (z + dz))) continue;
      const n = noise(x + 300, z + 300, 5, 100), long = Math.round((n - 0.42) * 26 * (0.5 + hash(x, z, 101)));
      if (long > 0) curtainOf(kit, x, l.top, z, d, Math.min(long, l.top - l.under + 3), n > 0.74 && Math.abs(x) > 40 ? LEAF.moon : LEAF.deep);
    }
  }
}

function trees(kit) {
  const top = (x, z) => (kit.tops.get(Math.round(x) + ',' + Math.round(z)) || { top: 100 }).top + 1;
  const put = (x, z, o) => tree(kit, x, top(x, z), z, o);
  const moss = (end) => `biomesoplenty:spanish_moss${end ? '[age=25]' : '_plant'}`;
  // the two great ones, outside the walls on both sides
  put(86, 8, { high: 30, wide: 15, log: 'biomeswevegone:blue_enchanted_log[axis=y]', leaf: LEAF.moon, seed: 3, lean: 7, hang: 0.16 });
  put(-87, 20, { high: 19, wide: 10, leaf: LEAF.deep, seed: 4, lean: 5, hang: 0.1, vine: moss });
  // round the walls
  for (const [x, z, high, wide, leaf] of [[-84, -18, 13, 6.5, 'violet'], [-84, -54, 15, 7, 'deep'], [84, -46, 14, 7, 'deep'], [83, -62, 11, 5, 'moon'], [-60, -98, 15, 7.5, 'deep'], [-20, -100, 12, 6, 'moon'], [22, -98, 14, 7, 'deep'], [56, -96, 12, 6, 'violet'],
    [-31, 58, 8, 4, 'deep'], [33, 58, 9, 4.5, 'violet'], [-100, 52, 9, 5, 'moon'], [-89, 86, 8, 4.5, 'deep'], [96, 54, 9, 5, 'violet'], [85, 82, 8, 4.5, 'deep']]) put(x, z, { high, wide, leaf: LEAF[leaf], seed: Math.abs(x * 3 + z), lean: 2, hang: 0.06 });
  // in the courts
  for (const [x, z, high, wide, leaf] of [[-27, 8, 12, 5, 'deep'], [27, 24, 11, 5, 'moon'], [-44, -40, 17, 7, 'violet'], [52, -36, 13, 6, 'deep'], [-22, -50, 9, 4, 'moon']]) put(x, z, { high, wide, leaf: LEAF[leaf], seed: Math.abs(x * 5 + z), lean: 1.5, hang: 0.05 });
}

/** On the fallen crown of the wild tower. */
function crownTree(kit, { x, z, top }) {
  tree(kit, x - 1, top - 6, z, { high: 13, wide: 7.5, leaf: LEAF.deep, seed: 21, lean: 3, hang: 0.3 });
}

module.exports = { springs, ivy, rim, trees, crownTree, fall, LEAF, curtainOf, smooth, hash3, PART };
