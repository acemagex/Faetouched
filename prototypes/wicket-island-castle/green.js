// What grows and flows: trees, ivy on walls, curtains of leaves over the cliffs, waterfalls.
'use strict';
const { noise, noise3, hash, hash3, clamp, smooth, WIDE } = require('./grid.js');
const { PART, among, wildness } = require('./palette.js');
const { tree, beyond } = require('./land.js');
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
 * The grotto under the gate: a wide mouth in the rock, lit from within, out of which the island's spring runs into the lake.
 */
function springs(kit) {
  for (let z = 44; z <= 68; z++) for (let y = 78; y <= 93; y++) for (let x = -11; x <= 11; x++) {
    const d = Math.hypot(x / (8.5 + Math.max(0, z - 54) * 0.12), Math.max((y - 84) / 7.5, 0), z < 50 ? (z - 50) / 7 : 0) + (noise3(x, y, z, 4, 102) - 0.5) * 0.3;
    if (d < 1) { if (!/water/.test(kit.g.get(x, y, z))) kit.set(x, y, z, 'air'); } else if (d < 1.35 && !kit.g.empty(x, y, z)) kit.set(x, y, z, PART.rock);
  }
  for (let z = 46; z <= 66; z++) for (let x = -9; x <= 9; x++) {
    const open = kit.g.empty(x, 79, z) || /water/.test(kit.g.get(x, 79, z)), lake = z > 57;
    if (!open || !lake && Math.abs(x) > 2 || /water/.test(kit.g.get(x, 78, z))) continue;
    const low = lake ? 75 : 77;
    kit.set(x, low - 1, z, PART.rock);
    for (let y = low; y <= 78; y++) kit.set(x, y, z, 'water[level=0]');
    for (let y = 79; y < 84; y++) kit.set(x, y, z, 'air');
  }
}

/** Green over the island's rim: leaves and vines that hang down its cliffs. */
function rim(kit) {
  for (const [key, l] of kit.tops) {
    const [x, z] = key.split(',').map(Number);
    if (l.wet !== undefined || kit.over.some((o) => Math.abs(o.x - x) + Math.abs(o.z - z) < 3)) continue;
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
  // the great ones: a blue one behind the crag, a dark one between the western ponds, and those that frame the lake
  put(97, 7, { high: 30, wide: 15, log: 'biomeswevegone:blue_enchanted_log[axis=y]', leaf: LEAF.moon, seed: 3, lean: 7, hang: 0.16 });
  put(-85, 37, { high: 20, wide: 10, leaf: LEAF.deep, seed: 4, lean: 5, hang: 0.1, vine: moss });
  put(-109, 62, { high: 16, wide: 8.5, leaf: LEAF.violet, seed: 6, lean: 4, hang: 0.08 });
  for (const [x, z, high, wide, leaf] of [[-45, 86, 11, 6.5, 'deep'], [-31, 60, 8, 4, 'moon'], [33, 60, 9, 4.5, 'violet'], [36, 82, 8, 4.5, 'deep'], [104, 64, 12, 6.5, 'moon'], [86, 82, 11, 6, 'deep'], [-90, 88, 9, 5, 'moon'], [60, 82, 7, 4, 'violet'], [-62, 92, 8, 4.5, 'violet']]) put(x, z, { high, wide, leaf: LEAF[leaf], seed: Math.abs(x * 3 + z), lean: 2, hang: 0.1, vine: leaf === 'deep' ? moss : undefined });
  woods(kit, put);
  // in the courts
  for (const [x, z, high, wide, leaf] of [[-27, 8, 12, 5, 'deep'], [27, 24, 11, 5, 'moon'], [-44, -40, 17, 7, 'violet'], [52, -36, 13, 6, 'deep'], [-22, -50, 9, 4, 'moon']]) put(x, z, { high, wide, leaf: LEAF[leaf], seed: Math.abs(x * 5 + z), lean: 1.5, hang: 0.05 });
}

/** Woods round the castle: dense and dark in the north, loose on the meadows. No tree stands on a way, in water or before a place. */
function woods(kit, put) {
  const zone = (x, z) => z < -90 ? { much: 0.85, high: 9, more: 8, kinds: ['deep', 'deep', 'deep', 'moon'] } : x < -78 && z < -44 ? { much: 0.6, high: 8, more: 6, kinds: ['deep', 'violet', 'deep'] } : x > 78 && z < -40 ? { much: 0.6, high: 8, more: 7, kinds: ['deep', 'moon', 'moon'] }
    : z > 56 ? { much: 0.26, high: 6, more: 4, kinds: ['violet', 'deep', 'moon'] } : { much: 0.28, high: 7, more: 4, kinds: ['deep', 'moon', 'violet'] };
  const near = (x, z, r, f) => { for (let b = -r; b <= r; b++) for (let a = -r; a <= r; a++) if (Math.hypot(a, b) <= r + 0.5 && f(x + a, z + b)) return true; return false; };
  for (let j = -20; j < 18; j++) for (let i = -20; i < 20; i++) {
    const x = Math.round(i * 7.5 + 6 * hash(i, j, 511)), z = Math.round(j * 7.5 + 6 * hash(i, j, 512)), l = kit.tops.get(x + ',' + z), o = zone(x, z);
    if (!l || l.wet !== undefined || l.inn < 3.5 || hash(i, j, 513) > o.much || beyond(x, z) < 7) continue;
    const high = Math.round(o.high + o.more * hash(i, j, 514)), wide = high * (0.38 + 0.14 * hash(i, j, 515));
    if (near(x, z, 2, (a, b) => { const k = kit.tops.get(a + ',' + b); return !k || k.wet !== undefined || kit.isLane(a, k.top + 1, b) || kit.isLane(a, k.top, b) || !kit.g.empty(a, k.top + 1, b); })) continue;
    if (kit.places.some((p) => Math.hypot(p.x - x, p.z - z) < p.r + wide * 0.8) || near(x, z, 5, (a, b) => /log|planks/.test(kit.g.get(a, l.top + 3, b)))) continue;
    put(x, z, { high, wide, leaf: LEAF[o.kinds[Math.floor(hash(i, j, 516) * o.kinds.length)]], seed: 100 + i * 41 + j, lean: 2.5 * hash(i, j, 517), hang: 0.07 });
  }
}

/** Green at the water: reeds on the shores, leaves on still water. */
function wetland(kit) {
  for (const [k, l] of kit.tops) {
    const [x, z] = k.split(',').map(Number), n = noise(x + 300, z + 300, 5, 521), h = hash(x, z, 522);
    if (l.wet !== undefined) {
      if (l.drop || !kit.g.empty(x, l.wet + 1, z) || !/water/.test(kit.g.get(x, l.wet, z)) || kit.over.some((o) => Math.abs(o.x - x) < 5 && Math.abs(o.z - z) < 14)) continue;
      const still = ALL.every((d) => { const o = kit.tops.get((x + 2 * OUT[d][0]) + ',' + (z + 2 * OUT[d][1])); return o && o.wet === l.wet; });
      if (still && n > 0.55 && h < 0.34) kit.g.set(x, l.wet + 1, z, h < 0.07 ? 'biomesoplenty:waterlily' : h < 0.24 ? 'lily_pad' : 'regions_unexplored:duckweed');
      else if (!still && n > 0.5 && h > 0.72 && l.wet - l.top <= 2) kit.g.set(x, l.wet + 1, z, 'lily_pad');
    } else if (kit.g.empty(x, l.top + 1, z) && kit.g.empty(x, l.top + 2, z) && !kit.isLane(x, l.top + 1, z) && /grass_block/.test(kit.g.get(x, l.top, z)) && ALL.some((d) => kit.tops.get((x + OUT[d][0]) + ',' + (z + OUT[d][1]))?.wet === l.top) && n > 0.42 && h < 0.5) {
      kit.g.set(x, l.top + 1, z, 'biomesoplenty:cattail[half=lower]');
      kit.g.set(x, l.top + 2, z, 'biomesoplenty:cattail[half=upper]');
    }
  }
}

/** The faces of the rock: stones that stand out in layers, moss on them, roots and leaves that hang from them, a few glowing tufts. */
function face(kit) {
  const { g } = kit, puts = [];
  for (const [k, l] of kit.tops) {
    const [x, z] = k.split(',').map(Number);
    for (const d of ALL) {
      const [dx, dz] = OUT[d], X = x + dx, Z = z + dz, o = kit.tops.get(X + ',' + Z), low = o ? (o.wet ?? o.top) + 1 : l.under;
      if (l.top - low < 3) continue;
      for (let y = Math.max(low, l.under); y < l.top - 1; y++) {
        if (!g.empty(X, y, Z) || g.empty(x, y, z) || kit.isLane(X, y, Z) || kit.isInner(X, y, Z) || /water|plank|brick|glass|froglight/.test(g.get(x, y, z))) continue;
        const n = noise3(x + 300, y * 2.3, z + 300, 9, 531), h = hash3(X, y, Z, 532);
        if (n > 0.6) puts.push([X, y, Z, 0]);
        else if (n > 0.53 && h < 0.5) puts.push([X, y, Z, 1]);
        else if (h > 0.9965) puts.push([X, y, Z, 2]);
      }
    }
  }
  // from above, so that moss grows only on what has air over it
  puts.sort((a, b) => b[1] - a[1]);
  for (const [x, y, z, what] of puts) {
    if (!g.empty(x, y, z)) continue;
    if (what === 0) {
      g.set(x, y, z, g.empty(x, y + 1, z) && hash(x, z, 533) < 0.6 ? 'moss_block' : PART.rock(x, y, z));
      const long = hash3(x, y, z, 534);
      if (g.empty(x, y - 1, z) && long < 0.3) for (let j = 1; j < 2 + long * 20; j++) { if (!g.empty(x, y - j, z) || kit.isLane(x, y - j, z)) break; g.set(x, y - j, z, LEAF[long < 0.05 ? 'moon' : 'deep'](x, y - j, z) + keeps); }
    } else if (what === 1) g.set(x, y, z, LEAF.deep(x, y, z) + keeps);
    else g.set(x, y, z, hash3(x, y, z, 535) < 0.5 ? 'biomesoplenty:glowing_moss_block' : 'shroomlight');
  }
}

/** On the fallen crown of the wild tower. */
function crownTree(kit, { x, z, top }) {
  tree(kit, x - 1, top - 6, z, { high: 13, wide: 7.5, leaf: LEAF.deep, seed: 21, lean: 3, hang: 0.3 });
}

module.exports = { springs, ivy, rim, trees, wetland, face, crownTree, fall, LEAF, curtainOf, smooth, hash3, PART };
