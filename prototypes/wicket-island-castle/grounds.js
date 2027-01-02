// What lies round the castle and between its houses: one path all round the island with places worth walking to, wooden galleries
// where the rock falls away, bridges to three of the small islands, the gardens in the courts, crystals under the rock, and the sea
// of clouds. `walk.js` proves that all of it is reached on foot without a jump.
'use strict';
const { noise, hash, hash3, clamp, smooth, mix, WIDE } = require('./grid.js');
const { PART, stairs, slab, patches, LAMP } = require('./palette.js');
const { RAIL, OUT, BACK, ALL } = require('./kit.js');
const { LEAF } = require('./green.js');
const { tree } = require('./land.js');
const { bed, strand, free, table } = require('./pieces.js');
const { BOAT } = require('./shore.js');

const G = 100, LB = 'createdeco:long_blue_bricks', GRASS = 'grass_block[snowy=false]', KEEPS = '[distance=1,persistent=true,waterlogged=false]';
const LANTERN = (hanging) => `lantern[hanging=${hanging},waterlogged=false]`, CHAIN = 'chain[axis=y,waterlogged=false]';
const FENCE = (w) => `${w}_fence[north=false,south=false,east=false,west=false,waterlogged=false]`;
const PATH = patches([['create:cut_andesite_bricks', 3], ['stone_bricks', 3], ['mossy_stone_bricks', 2], ['mossy_cobblestone', 1.5], ['create:small_andesite_bricks', 2]], 401, 3);
const key = (x, z) => x + ',' + z;
const BUILT = /brick|calcite|glass|deepslate|planks|_log|chalk|cincinnasite|obsidian/;

/** A curve through points, in steps of a quarter of a block. */
function curve(points, loop = false) {
  const out = [], n = points.length, p = (i) => loop ? points[(i + n) % n] : points[Math.max(0, Math.min(n - 1, i))];
  for (let s = 0; s < (loop ? n : n - 1); s++) {
    const [a, b, c, d] = [p(s - 1), p(s), p(s + 1), p(s + 2)], m = Math.ceil(Math.hypot(c[0] - b[0], c[1] - b[1]) * 4);
    for (let i = 0; i < m; i++) {
      const t = i / m, at = (k) => 0.5 * (2 * b[k] + (c[k] - a[k]) * t + (2 * a[k] - 5 * b[k] + 4 * c[k] - d[k]) * t * t + (3 * b[k] - a[k] - 3 * c[k] + d[k]) * t * t * t);
      out.push({ x: at(0), z: at(1) });
    }
  }
  return out;
}

/**
 * A path along a curve. It follows the land in steps of half a block, cuts into it and fills it up where it has to, and becomes a
 * wooden gallery with a rail where there is no land. `y` keeps it level, `y0` and `y1` are its heights at the ends.
 */
function trail(kit, points, { wide = 3, loop = false, lamps = 11, y, y0, y1, of = PATH, deck = 'spruce_planks', bank = 4 } = {}) {
  const way = curve(points, loop), n = way.length, h = wide / 2, top = (x, z) => kit.tops.get(key(Math.round(x), Math.round(z)))?.top;
  for (const p of way) {
    let s = 0, c = 0;
    for (let b = -2; b <= 2; b++) for (let a = -2; a <= 2; a++) { const t = top(p.x + a, p.z + b); if (t !== undefined) { s += t; c++; } }
    p.y = y ?? (c > 8 ? s / c : undefined);
  }
  // over the void: straight from one side to the other
  const at = (i) => loop ? (i % n + n) % n : clamp(i, 0, n - 1);
  const first = way.findIndex((p) => p.y !== undefined);
  for (let i = first; i < first + n; i++) {
    if (way[at(i)].y !== undefined || !loop && i >= n) continue;
    let e = i;
    while (way[at(e)].y === undefined && e < i + n && (loop || e < n - 1)) e++;
    const a = way[at(i - 1)].y, b = way[at(e)].y ?? a;
    for (let k = i; k < e || !loop && k === n - 1 && e === n - 1; k++) way[at(k)].y = a + (b - a) * (k - i + 1) / (e - i + 1);
    i = e;
  }
  for (const p of way) if (p.y === undefined) p.y = y1 ?? y0 ?? G;
  for (let pass = 0; pass < 2 && y === undefined; pass++) {
    const old = way.map((p) => p.y);
    way.forEach((p, i) => { let s = 0; for (let k = -20; k <= 20; k++) s += old[at(i + k)]; p.y = s / 41; });
  }
  way.forEach((p, i) => {
    if (y0 !== undefined) p.y = mix(y0, p.y, smooth(clamp(i / 48)));
    if (y1 !== undefined) p.y = mix(y1, p.y, smooth(clamp((n - 1 - i) / 48)));
  });
  const near = new Map(), R = h + bank;
  way.forEach((p, i) => {
    for (let z = Math.floor(p.z - R); z <= p.z + R; z++) for (let x = Math.floor(p.x - R); x <= p.x + R; x++) {
      const d = Math.hypot(x - p.x, z - p.z), k = key(x, z), o = near.get(k);
      if (d <= R && (!o || d < o.d)) near.set(k, { d, i, x, z });
    }
  });
  const built = (x, z, Y) => [1, 2, 3].some((j) => BUILT.test(kit.g.get(x, Y + j, z)));
  for (const c of near.values()) {
    const { x, z, d } = c, l = kit.tops.get(key(x, z)), Y = way[c.i].y, court = Math.abs(x) <= 62 && z > -76 && z < 40;
    if (d > h) {
      // the banks: no steeper than one block to a block
      if (!l || court || built(x, z, Math.round(Y)) || kit.isLane(x, l.top + 1, z)) continue;
      const to = Math.round(clamp(l.top, Y - (d - h), Y + (d - h)));
      if (to === l.top) continue;
      for (let j = l.top + 1; j <= to; j++) kit.set(x, j, z, 'dirt');
      for (let j = to + 1; j <= l.top; j++) kit.g.set(x, j, z, 'air');
      kit.set(x, to, z, GRASS);
      l.top = to;
      continue;
    }
    const level = Math.round((Y + 1) * 2) / 2, low = Math.floor(level);
    if (court && built(x, z, G)) continue;
    c.level = level;
    if (l || court) {
      const ground = l ? l.top : G;
      for (let j = ground; j < low; j++) kit.set(x, j, z, PART.foot);
      for (let j = low; j <= Math.max(ground, low + 4); j++) kit.set(x, j, z, 'air');
      if (low === level) kit.set(x, low - 1, z, of); else { kit.set(x, low - 1, z, of); kit.set(x, low, z, slab(hash(x, z, 402) < 0.3 ? 'mossy_stone_bricks' : 'create:cut_andesite_bricks')); }
      kit.keep(x, low, z, low === level ? 3 : 4);
      if (l) l.top = low - 1;
    } else {
      kit.step(x, z, level, deck, 4);
      c.deck = true;
      if (c.i % 20 < 4) kit.set(x, low - 2, z, 'dark_oak_log[axis=x]');
    }
  }
  // the rail stands outside the gallery's own width, on a plank of its own
  for (const c of near.values()) {
    if (c.d <= h || c.d > h + 1.3 || kit.tops.has(key(c.x, c.z)) || !loop && (c.i < 3 || c.i > n - 4)) continue;
    const o = ALL.map((s) => near.get(key(c.x + OUT[s][0], c.z + OUT[s][1]))).find((q) => q && q.deck);
    if (!o || kit.isLane(c.x, Math.ceil(o.level), c.z) || !kit.g.empty(c.x, Math.ceil(o.level), c.z)) continue;
    const Y = Math.ceil(o.level);
    kit.g.set(c.x, Y - 1, c.z, deck);
    kit.g.set(c.x, Y, c.z, FENCE('spruce'));
    if (c.i % 44 < 3) kit.g.set(c.x, Y + 1, c.z, LANTERN(false));
  }
  // lamps along the way, now on this side and now on that
  if (lamps) for (let i = lamps * 2, s = 1; i < n - 8; i += lamps * 4, s = -s) {
    const p = way[i], q = way[at(i + 2)], m = Math.hypot(q.x - p.x, q.z - p.z) || 1, x = Math.round(p.x - (q.z - p.z) / m * s * (h + 1.2)), z = Math.round(p.z + (q.x - p.x) / m * s * (h + 1.2)), t = kit.tops.get(key(x, z))?.top ?? (y === undefined ? undefined : y);
    if (t === undefined || !kit.g.empty(x, t + 1, z) || kit.isLane(x, t + 1, z) || kit.g.empty(x, t, z)) continue;
    lamp(kit, x, t, z);
  }
  return way;
}

function lamp(kit, x, y, z) {
  kit.set(x, y + 1, z, RAIL);
  kit.set(x, y + 2, z, FENCE('dark_oak'));
  kit.set(x, y + 3, z, FENCE('dark_oak'));
  kit.set(x, y + 4, z, LANTERN(false));
}

/** Levels a round place to the height `y`, with soft banks, and paves it. */
function level(kit, cx, cz, r, y, floor, bank = 4) {
  for (let z = Math.floor(cz - r - bank); z <= cz + r + bank; z++) for (let x = Math.floor(cx - r - bank); x <= cx + r + bank; x++) {
    const d = Math.hypot(x - cx, z - cz), l = kit.tops.get(key(x, z));
    if (!l || d > r + bank || BUILT.test(kit.g.get(x, y + 2, z))) continue;
    const to = d <= r + 0.35 ? y : Math.round(clamp(l.top, y - (d - r), y + (d - r)));
    for (let j = l.top + 1; j <= to; j++) kit.set(x, j, z, 'dirt');
    for (let j = to + 1; j <= Math.max(l.top, to + 5); j++) if (j <= l.top || d <= r) kit.g.set(x, j, z, 'air');
    if (to !== l.top) kit.set(x, to, z, GRASS);
    if (d <= r + 0.35 && floor) { const b = floor(x - cx, z - cz, d); if (b) kit.set(x, to, z, b); }
    l.top = to;
  }
}
const topAt = (kit, x, z) => kit.tops.get(key(Math.round(x), Math.round(z)))?.top ?? G;

const place = (kit, name, use, x, z, r, y = topAt(kit, x, z)) => kit.places.push({ name, use, x: Math.round(x), y, z: Math.round(z), r });
const bench = (kit, x, y, z, back, long = 3) => { for (let i = 0; i < long; i++) { const X = x + (back === 'n' || back === 's' ? i : 0), Z = z + (back === 'e' || back === 'w' ? i : 0); if (free(kit, X, y + 1, Z)) kit.set(X, y + 1, Z, `spruce_stairs[facing=${{ n: 'north', s: 'south', e: 'east', w: 'west' }[back]},half=bottom,shape=straight,waterlogged=false]`); } };

/** The way round the whole island, and the way out on to its two horns. */
function around(kit) {
  trail(kit, [[0, 53], [-24, 51], [-44, 50], [-55, 53], [-64, 56.5], [-74, 53], [-82, 45], [-83, 32], [-77, 18], [-75, 4], [-76.5, -18], [-76, -34], [-75, -50], [-77, -66], [-80, -80], [-73, -91], [-58, -92], [-38, -90], [-16, -89], [0, -89], [24, -89], [46, -90], [60, -92], [74, -91], [81, -82], [78, -67], [75, -50], [75.5, -34], [76.5, -18], [75, 2],
    [76, 18], [80, 31], [83, 42], [76, 51], [66, 56.5], [55, 53], [44, 50], [24, 51]], { loop: true, wide: 3.4 });
  trail(kit, [[-83, 42], [-90, 52], [-92, 66], [-88, 78], [-80, 89], [-70, 97], [-59, 101]], { wide: 2.8 });
  trail(kit, [[83, 40], [88, 52], [87, 66], [82, 77], [76, 85], [68, 92], [59, 96]], { wide: 2.8 });
  trail(kit, [[-91, 68], [-95, 75], [-101, 78.5], [-107, 78.5]], { wide: 2.8, y1: BOAT.y, lamps: 0 });
}

/** The places along the way. */
function places(kit) {
  // before the gate: a half round of pale stone, a balustrade over the clouds, two basins
  level(kit, 0, 52, 11, G, (a, b, d) => b < -5 ? undefined : d > 10 ? PART.trim() : Math.abs(a) < 2 ? 'create:polished_cut_calcite' : Math.round(d) === 6 ? 'create:polished_cut_asurine' : (a + b) & 1 ? 'create:polished_cut_andesite' : 'create:polished_cut_calcite', 3);
  for (let x = -12; x <= 12; x++) {
    let z = 70;
    while (z > 50 && !kit.tops.has(key(x, z))) z--;
    if (kit.g.empty(x, G, z)) { kit.fill(x, G - 2, z, x, G, z, PART.trim); }
    kit.set(x, G, z, PART.trim);
    kit.set(x, G + 1, z, x && x % 4 === 0 ? PART.pale : RAIL);
    if (x && x % 4 === 0) kit.set(x, G + 2, z, x % 8 ? LANTERN(false) : LEAF.moon(x, G + 2, z) + KEEPS);
  }
  for (const s of [-1, 1]) {
    const x = s * 8, z = 55;
    kit.round(x, z, 2, (a, b, dx, dz, edge) => { kit.set(a, G, b, PART.pale); kit.set(a, G + 1, b, edge ? PART.pale : 'water[level=0]'); });
    kit.set(x, G + 1, z, PART.pale); kit.set(x, G + 2, z, 'sea_lantern'); kit.set(x, G + 3, z, slab(LB));
    for (const d of ALL) if (d !== 's') bed(kit, x + OUT[d][0] * 3, G, z + OUT[d][1] * 3 + (d === 'n' ? 0 : 0), 3);
  }
  place(kit, 'Forecourt', 'who comes by boat is greeted here; fairs, a stage under the rose window', 0, 52, 11, G);
  // the western horn: a crescent that stands as the ring does
  {
    const x = -59, z = 101, y = Math.round(topAt(kit, x, z));
    level(kit, x, z, 5, y, (a, b, d) => d > 4 ? PART.trim() : (a + b) & 1 ? 'create:polished_cut_asurine' : 'create:polished_cut_calcite');
    for (let b = -4; b <= 4; b++) for (let a = -4; a <= 4; a++) {
      const d = Math.hypot(a, b), e = Math.hypot(a - 1.7, b - 1.2);
      if (d > 4.3 || e < 3.1) continue;
      for (const c of [3, 4]) kit.set(x + a, y + 5 + b, z + c, PART.pale);
    }
    kit.set(x + 1, y + 6, z + 3, LAMP.pale); kit.set(x + 1, y + 7, z + 3, CHAIN); kit.set(x + 1, y + 8, z + 3, PART.pale);
    bench(kit, x - 4, y, z - 1, 'w');
    place(kit, 'Shrine of the crescent', 'the whole castle across the bay: the best view of all', x, z, 5, y);
  }
  // the eastern horn: arches that lead nowhere
  {
    const x = 59, z = 96, y = Math.round(topAt(kit, x, z));
    level(kit, x, z, 5, y, (a, b, d) => hash(a + 9, b + 9, 403) < 0.35 ? 'moss_block' : PATH(a, y, b));
    for (const [i, hole] of [[-4, 0], [0, 1], [4, 0]]) for (let j = 1; j <= 7; j++) for (let a = -3; a <= 3; a++) {
      const r = Math.hypot(a, Math.max(0, j - 4));
      if (r < 2.2 || r > 3.4 || hole && j > 5 && a > 0) continue;
      if (free(kit, x + i, y + j, z + a)) kit.set(x + i, y + j, z + a, j > 5 && hash3(i, j, a, 404) < 0.3 ? LEAF.deep(x, j, z) + KEEPS : PART.pale(x + i, y + j, z + a));
    }
    bench(kit, x - 1, y, z + 4, 's');
    place(kit, 'Broken arches', 'a quiet corner at the end of the eastern horn', x, z, 5, y);
  }
  // north: a ring of old stones, and the hill with its seat
  {
    const x = 12, z = -102, y = Math.round(topAt(kit, x, z));
    level(kit, x, z, 8, y, (a, b, d) => d < 1.5 ? 'create:polished_cut_asurine' : Math.abs(d - 4) < 0.6 ? PART.pale(a, y, b) : undefined);
    for (let i = 0; i < 9; i++) {
      const t = i * Math.PI * 2 / 9 + 0.2, a = Math.round(x + Math.cos(t) * 7), b = Math.round(z + Math.sin(t) * 7), high = 3 + Math.floor(3.5 * hash(i, 5, 405));
      if (i === 7) continue;
      for (let j = 1; j <= high; j++) for (const k of [0, 1]) if (free(kit, a + k, y + j, b) && (k === 0 || j < high)) kit.set(a + k, y + j, b, j === high - 1 && k === 0 ? 'chiseled_stone_bricks' : 'biomeswevegone:mossy_stone');
    }
    kit.set(x, y, z, LAMP.pale);
    place(kit, 'Ring of stones', 'older than the castle; rites, a portal, a storyteller', x, z, 7, y);
    trail(kit, [[12, -90], [12, -95]], { wide: 2.4, lamps: 0 });
    trail(kit, [[-10, -90], [-17, -93], [-25, -96], [-32, -101]], { wide: 2.4, lamps: 0 });
    const hy = Math.round(topAt(kit, -32, -101));
    level(kit, -34, -101, 3, hy, (a, b, d) => (a + b) & 1 ? 'mossy_stone_bricks' : 'create:polished_cut_andesite', 2);
    bench(kit, -35, hy, -103, 'n');
    lamp(kit, -37, hy, -101);
    place(kit, 'Seat on the hill', 'the back of the castle, and the wild islands', -34, -101, 3, hy);
  }
  // east: a pool that runs over the edge
  {
    const x = 85, z = -28;
    let y = 200;
    for (let b = -6; b <= 6; b++) for (let a = -6; a <= 6; a++) if (Math.hypot(a, b) < 6) y = Math.min(y, kit.tops.get(key(x + a, z + b))?.top ?? 200);
    level(kit, x, z, 6, y, undefined, 5);
    for (const [k, l] of kit.tops) {
      const [X, Z] = k.split(',').map(Number), d = Math.hypot(X - x, (Z - z) * 1.1) + (noise(X + 90, Z + 90, 3, 406) - 0.5) * 2, run = X > x && Math.abs(Z - z) < 2;
      if (d > 4.5 && !run) { if (d < 5.6 && X < x + 5) kit.set(X, l.top, Z, hash(X, Z, 407) < 0.5 ? PART.pale : 'moss_block'); continue; }
      for (let j = y + 1; j <= l.top; j++) kit.g.set(X, j, Z, 'air');
      kit.set(X, y, Z, 'water[level=0]');
      kit.set(X, y - 1, Z, d < 3 && hash(X, Z, 408) < 0.2 ? 'sea_lantern' : PART.rock);
      if (d < 4 && hash(X, Z, 409) < 0.2) kit.set(X, y + 1, Z, hash(X, Z, 410) < 0.5 ? 'biomesoplenty:waterlily' : 'lily_pad');
      l.top = y;
      if (run && !kit.tops.has(key(X + 1, Z))) for (let j = y; j >= 34; j--) kit.set(X + 1, j, Z, 'water[level=8]');
    }
    bench(kit, x - 7, y, z - 1, 'w');
    place(kit, 'Mirror pool', 'water lilies, and the moon twice', x - 6, z, 4, y);
  }
  // west: an orchard with hives
  for (const [i, [x, z]] of [[-83, 2], [-88, -6], [-83, -12], [-89, -31], [-83, -36], [-88, -42]].entries()) {
    const y = topAt(kit, x, z);
    tree(kit, x, y + 1, z, { high: 5, wide: 2.6, log: 'stripped_dark_oak_log[axis=y]', leaf: i % 2 ? 'biomeswevegone:flowering_orchard_leaves' : 'biomeswevegone:orchard_leaves', seed: 40 + i });
  }
  for (const [x, z] of [[-82, -26], [-82, -28]]) { const y = topAt(kit, x, z); kit.set(x, y + 1, z, FENCE('spruce')); kit.set(x, y + 2, z, 'beehive[facing=east,honey_level=3]'); }
  place(kit, 'Orchard', 'fruit, hives, a gardener', -85, -22, 6);
}

/** Rope bridges to three small islands, each with a reward. */
function islets(kit) {
  const rope = { deck: 'spruce_planks', rail: FENCE('spruce'), wide: 3.6, sag: 2 };
  const on = (x, z) => kit.tops.has(key(x, z));
  const spur = (pts, o) => trail(kit, pts, { wide: 2.8, lamps: 0, ...o });
  // west: the lantern tree
  spur([[-77, -24], [-84, -23], [-90, -23]], {});
  let y = Math.round(topAt(kit, -90, -23));
  kit.bridge({ ...rope, points: [[-90, -23], [-102, -21], [-116, -20]], y0: y + 1, y1: 105, skip: (x, z) => on(x, z) && x > -90 });
  for (let i = 0; i < 26; i++) {
    const x = -124 + Math.round(12 * (hash(i, 1, 411) - 0.5)), z = -20 + Math.round(12 * (hash(i, 2, 411) - 0.5));
    let t = 122;
    while (t > 107 && !/leaves/.test(kit.g.get(x, t, z))) t--;
    while (t > 107 && /leaves/.test(kit.g.get(x, t, z))) t--;
    if (t <= 108 || !kit.g.empty(x, t, z)) continue;
    const long = 1 + Math.floor(hash(i, 3, 411) * 2);
    if (t - long < 107) continue;
    for (let j = 0; j < long; j++) kit.set(x, t - j, z, CHAIN);
    kit.set(x, t - long, z, LANTERN(true));
  }
  bench(kit, -121, 104, -26, 'n');
  place(kit, 'Lantern tree', 'a hundred lights in one crown; wishes hang here', -119, -20, 5, 104);
  // east: the watch's ruin, and what it guarded
  spur([[77, -8], [82, -7], [87, -6]], {});
  y = Math.round(topAt(kit, 87, -6));
  kit.bridge({ ...rope, points: [[87, -6], [103, 1], [118, 9]], y0: y + 1, y1: 95, skip: (x, z) => on(x, z) && x < 87 });
  for (let x = 124; x <= 126; x++) for (let j = 95; j < 98; j++) kit.set(x, j, 9, 'air');
  for (const [a, b] of [[0, 0], [1, 0], [0, 1], [-1, 0], [0, -1]]) kit.set(128 + a, 95, 10 + b, a || b ? 'amethyst_cluster[facing=up,waterlogged=false]' : 'amethyst_block');
  kit.set(128, 96, 10, 'amethyst_cluster[facing=up,waterlogged=false]');
  for (const [a, b] of [[1, 1], [-1, 1], [1, -1], [-1, -1]]) kit.set(128 + a, 94, 10 + b, LAMP.pale);
  place(kit, 'Ruin of the watch', 'a heart of amethyst in a broken tower', 121, 9, 4, 94);
  // north: the hermit
  spur([[26, -90], [31, -98], [35, -106]], {});
  y = Math.round(topAt(kit, 35, -106));
  kit.bridge({ ...rope, points: [[35, -106], [46, -122], [57, -142]], y0: y + 1, y1: 109, sag: 1, skip: (x, z) => on(x, z) && z > -106 });
  hut(kit, 62, 108, -152);
  place(kit, 'Hermit\'s island', 'a hut, a fire, and somebody who knows more than they say', 57, -145, 4, 108);
}

/** A small house of wood with a turf roof. */
function hut(kit, x, y, z) {
  for (let b = -3; b <= 3; b++) for (let a = -2; a <= 2; a++) {
    kit.set(x + a, y, z + b, 'spruce_planks');
    const side = Math.abs(a) === 2 || Math.abs(b) === 3, post = Math.abs(a) === 2 && Math.abs(b) === 3;
    for (let j = 1; j <= 3; j++) kit.set(x + a, y + j, z + b, post ? 'dark_oak_log[axis=y]' : side ? j === 1 ? 'cobblestone' : 'spruce_planks' : 'air');
    for (let j = 4; j <= 6 - Math.abs(a); j++) kit.set(x + a, y + j, z + b, side && Math.abs(b) === 3 ? 'spruce_planks' : 'air');
  }
  for (let b = -4; b <= 4; b++) for (let a = -3; a <= 3; a++) kit.set(x + a, y + 7 - Math.abs(a), z + b, a ? stairs('mossy_cobblestone', a < 0 ? 'e' : 'w') : 'moss_block');
  for (const b of [0]) for (let j = 1; j <= 2; j++) kit.set(x - 2, y + j, z + b, 'air');
  kit.keep(x - 3, y + 1, z, 2); kit.keep(x - 2, y + 1, z, 2); kit.keep(x - 1, y + 1, z, 2);
  for (const b of [-2, 2]) { kit.set(x - 2, y + 2, z + b, 'betternether:quartz_glass_framed_yellow'); kit.set(x + 2, y + 2, z + b, 'betternether:quartz_glass_framed_yellow'); }
  kit.set(x + 1, y + 1, z - 2, 'twilightforest:canopy_bookshelf'); kit.set(x + 1, y + 2, z - 2, 'twilightforest:canopy_bookshelf');
  kit.set(x + 1, y + 1, z + 2, 'light_blue_wool'); kit.set(x + 1, y + 1, z + 1, 'blue_wool');
  kit.set(x, y + 5, z, LANTERN(true));
  kit.set(x - 5, y + 1, z + 4, 'campfire[facing=north,lit=true,signal_fire=false,waterlogged=false]');
  bench(kit, x - 6, y, z + 6, 's', 2);
}

/** Paths, fountains and beds between the houses. */
function courts(kit) {
  const o = { y: G, wide: 2.9, lamps: 9, bank: 0 }, go = (...pts) => trail(kit, pts, o);
  // doors from the hall's aisles into both courts
  for (const s of [-1, 1]) {
    kit.arch({ x: s * 18, z: 19, y: G + 1, dir: s < 0 ? 'w' : 'e', wide: 3, high: 4, deep: 4 });
    for (let x = 14; x <= 19; x++) for (const z of [18, 19, 20]) { kit.set(s * x, G, z, PART.floor); for (let j = 1; j < 4; j++) kit.set(s * x, G + j, z, 'air'); kit.keep(s * x, G + 1, z, 3); }
  }
  go([-53, 31], [-42, 29], [-30, 27], [-23, 20], [-19, 19]);
  go([-23, 20], [-22, 8], [-24, -1], [-24, -8]);
  go([-35, 14], [-29, 16], [-23, 20]);
  go([53, 31], [43, 29], [30, 30], [21, 26], [19, 19]);
  go([19, 19], [21, 8], [24, -2], [24, -8]);
  go([34, 11], [30, 9], [27, 7]);
  go([43, 27], [43, 29]);
  // the great court in the north
  go([0, -38], [0, -43]); go([-18, -59], [-12, -54], [-5, -51]); go([6, -59], [5, -56], [3, -54]); go([18, -59], [12, -54], [5, -51]);
  go([-24, -26], [-18, -36], [-5, -46]); go([24, -26], [18, -35], [5, -46]); go([5, -49], [12, -48], [19, -48]); go([32, -39], [30, -33], [25, -28]);
  go([-52, -18], [-44, -24], [-34, -32], [-18, -36]); go([52, -18], [45, -25], [37, -31], [30, -33]);
  go([-53, -66], [-44, -58], [-30, -56], [-14, -55]); go([53, -66], [47, -60], [34, -58], [18, -57]);
  go([-45, -7], [-45, -14], [-47, -21]); go([52, -21], [49, -8], [47, 0], [54, 8], [54, 28]);
  basin(kit, 0, -49, 5, (x, z, y) => {
    for (let b = -3; b <= 3; b++) for (let a = -3; a <= 3; a++) { const d = Math.hypot(a, b), e = Math.hypot(a - 1.3, b - 0.9); if (d <= 3.3 && e > 2.35) kit.set(x + a, y + 6 + b, z, d > 2.5 || (a + b) & 1 ? PART.pale : LAMP.pale); }
    for (let j = 1; j < 4; j++) kit.set(x, y + j, z, PART.pale);
  });
  place(kit, 'Moon fountain', 'the great court: markets, feasts, the way to every house', 0, -42, 5, G);
  basin(kit, 26, 4, 3, (x, z, y) => { for (let j = 1; j < 4; j++) kit.set(x, y + j, z, j === 3 ? 'sea_lantern' : PART.trim); kit.set(x, y + 4, z, slab(LB)); });
  place(kit, 'Chapel court', 'a small fountain, white flowers', 22, 12, 4, G);
  // a seat all round the western tree
  kit.round(-28, 7, 3, (x, z, dx, dz, edge) => { if (edge && free(kit, x, G + 1, z)) kit.set(x, G + 1, z, stairs('spruce_planks', Math.abs(dx) > Math.abs(dz) ? dx > 0 ? 'w' : 'e' : dz > 0 ? 'n' : 's')); else if (!edge) kit.set(x, G, z, 'moss_block'); });
  place(kit, 'Readers\' court', 'a bench round the old tree, next to the books', -22, 12, 4, G);
  // the kitchen's garden
  for (let x = -40; x <= -22; x++) for (let z = -52; z <= -44; z++) {
    if (kit.isLane(x, G + 1, z) || !kit.g.empty(x, G + 1, z)) continue;
    const row = (z + 52) % 3, bedHere = (x + 40) % 7 < 5;
    if (!bedHere || Math.hypot(x + 44, z + 40) < 6) continue;
    kit.set(x, G, z, row === 2 ? 'moss_block' : 'farmland[moisture=7]');
    if (row < 2) kit.set(x, G + 1, z, ['wheat[age=7]', 'carrots[age=7]', 'beetroots[age=3]', 'potatoes[age=7]'][(Math.floor((x + 40) / 7) + Math.floor((z + 52) / 3) * 2) % 4]);
  }
  place(kit, 'Kitchen garden', 'rows for Farmer\'s Delight and Trellis', -26, -42, 4, G);
  for (const [x, z, back] of [[-32, 28, 's'], [30, 33, 's'], [-4, -41, 's'], [9, -56, 'n'], [-50, -28, 'w']]) bench(kit, x, G, z, back);
}

/** A round basin with something in its middle. */
function basin(kit, x, z, r, middle) {
  kit.round(x, z, r + 1, (a, b) => { if (kit.g.empty(a, G + 1, b) || !BUILT.test(kit.g.get(a, G + 1, b))) { kit.set(a, G, b, 'create:polished_cut_calcite'); } });
  kit.round(x, z, r, (a, b, dx, dz, edge) => {
    kit.set(a, G - 1, b, PART.foot);
    kit.set(a, G, b, edge ? PART.pale : 'water[level=0]');
    kit.g.set(a, G + 1, b, edge ? PART.pale(a, G + 1, b) : 'water[level=0]');
  });
  middle(x, z, G);
}

/** Flowers and grass, in patches of one colour each, wherever there is grass and nobody walks. */
function meadow(kit) {
  const all = [...kit.tops.entries()].map(([k, l]) => [...k.split(',').map(Number), l.top]);
  const put = (x, y, z, b) => kit.g.set(x, y + 1, z, b), tall = (x, y, z, b) => { put(x, y, z, `${b}[half=lower]`); put(x, y + 1, z, `${b}[half=upper]`); };
  for (const [x, z, y] of all) {
    if (!/grass_block|moss_block/.test(kit.g.get(x, y, z)) || !kit.g.empty(x, y + 1, z) || kit.isLane(x, y + 1, z) || kit.isLane(x, y, z)) continue;
    const h = hash(x + 400, z + 400, 420), n = noise(x + 400, z + 400, 7, 421), c = noise(x + 400, z + 400, 15, 422), high = kit.g.empty(x, y + 2, z);
    if (n > 0.6 && h < 0.5) {
      // a patch of one flower
      const k = Math.floor(clamp(c * 1.6 - 0.3, 0, 0.999) * 7);
      if (k === 0 && high && h < 0.3) tall(x, y, z, 'biomesoplenty:blue_hydrangea');
      else put(x, y, z, ['cornflower', 'biomesoplenty:lavender', 'blue_orchid', 'biomeswevegone:alpine_bellflower', 'azure_bluet', 'allium', 'biomesoplenty:glowflower'][k]);
    } else if (n > 0.5 && h < 0.1) put(x, y, z, h < 0.03 ? 'flowering_azalea' : h < 0.06 ? 'biomeswevegone:hydrangea_bush' : 'azalea');
    else if (h < 0.3 + 0.2 * c) put(x, y, z, h < 0.06 ? 'fern' : h < 0.075 ? 'biomesoplenty:glowshroom' : 'short_grass');
    else if (h > 0.985 && high) tall(x, y, z, 'large_fern');
  }
  // along the walls: hedges of leaves and flowers
  for (const [x, z, y] of all) {
    if (!/grass_block/.test(kit.g.get(x, y, z)) || kit.isLane(x, y + 1, z) || BUILT.test(kit.g.get(x, y + 1, z))) continue;
    if (!ALL.some((d) => BUILT.test(kit.g.get(x + OUT[d][0], y + 1, z + OUT[d][1])) && BUILT.test(kit.g.get(x + OUT[d][0], y + 3, z + OUT[d][1])))) continue;
    const n = noise(x + 500, z + 500, 4, 423), h = hash(x + 500, z + 500, 424);
    if (n > 0.52) kit.g.set(x, y + 1, z, h < 0.3 ? 'biomeswevegone:hydrangea_hedge' : (n > 0.66 ? LEAF.moon : LEAF.deep)(x, y + 1, z) + KEEPS);
    if (n > 0.64 && h > 0.4 && !kit.isLane(x, y + 2, z)) kit.g.set(x, y + 2, z, LEAF.deep(x, y + 2, z) + KEEPS);
  }
}

/** Under the rock: crystals that shine into the clouds, roots, and strands of light. */
function below(kit) {
  const list = [...kit.tops.entries()];
  for (let i = 0; i < 26; i++) {
    const t = i * 2.4, far = 14 + 62 * hash(i, 3, 430), x = Math.round(Math.cos(t) * far), z = Math.round(-22 + Math.sin(t) * far), l = kit.tops.get(key(x, z));
    if (!l) continue;
    for (const [a, b, long] of [[0, 0, 9], [2, 1, 6], [-2, 1, 5], [1, -2, 6], [-1, -2, 4], [3, -1, 3]]) {
      const o = kit.tops.get(key(x + a, z + b));
      if (!o) continue;
      const n = Math.round(long * (0.7 + 0.6 * hash(i, a + 5, 431)));
      for (let j = -2; j < n; j++) for (const [p, q] of j < n * 0.5 ? [[0, 0], [1, 0], [0, 1]] : [[0, 0]]) kit.set(x + a + p, o.under - 1 - j, z + b + q, hash3(a, j, i, 432) < 0.16 ? LAMP.pale : i % 3 ? 'amethyst_block' : 'blue_ice');
    }
  }
  for (const [k, l] of list) {
    const [x, z] = k.split(',').map(Number), h = hash(x + 600, z + 600, 433);
    if (h < 0.02 && l.under > 40) for (let j = 1; j < 3 + h * 300; j++) kit.add(x, l.under - j, z, 'hanging_roots');
    else if (h > 0.993 && l.top - l.under > 4) strand(kit, x, l.under - 1, z, 3 + Math.floor(hash(x, z, 434) * 6), true);
  }
}

/** The sea of clouds, far below. */
function clouds(kit) {
  const H = WIDE / 2, { g } = kit, soft = g.number('twilightforest:fluffy_cloud'), thin = g.number('twilightforest:wispy_cloud'), N = WIDE * WIDE, up = new Float32Array(N).fill(-99), down = new Float32Array(N).fill(99);
  const thick = (x, z) => {
    const n = 0.62 * noise(x + 900, z + 900, 52, 440) + 0.38 * noise(x + 900, z + 900, 21, 441), far = Math.hypot(x, z + 20) / H;
    return n - 0.5 + 0.1 * smooth(far * 1.5 - 0.5) - 0.12 * smooth((z - 50) / 60) * (1 - smooth((Math.abs(x) - 70) / 50));
  };
  // no cloud lies in the island's shadow: without the sky's light it would be black
  const shaded = (x, z, r) => [[0, 0], [1, 0], [-1, 0], [0, 1], [0, -1]].some(([a, b]) => kit.tops.has(key(Math.round(x + a * r), Math.round(z + b * r))));
  const bowl = (x, z) => { const far = Math.hypot(x, Math.min(z, 60) * 1.05) / H; return 20 + 46 * smooth((far - 0.62) / 0.5) + 6 * noise(x + 900, z + 900, 70, 443); };
  const puff = (cx, cz, y, r, flat) => {
    for (let z = Math.max(-H, Math.floor(cz - r)); z <= Math.min(H - 1, cz + r); z++) for (let x = Math.max(-H, Math.floor(cx - r)); x <= Math.min(H - 1, cx + r); x++) {
      const d = ((x - cx) ** 2 + (z - cz) ** 2) / (r * r);
      if (d >= 1) continue;
      const h = Math.sqrt(1 - d) * r, i = (z + H) * WIDE + x + H;
      up[i] = Math.max(up[i], y + h * flat);
      down[i] = Math.min(down[i], y - h * 0.3);
    }
  };
  for (const [step, r0, r1, seed, lift] of [[13, 7, 19, 444, 0], [7, 4, 8, 447, 7]]) for (let j = -H; j < H; j += step) for (let i = -H; i < H; i += step) {
    const x = i + hash(i, j, seed) * step, z = j + hash(i, j, seed + 1) * step, k = thick(x, z);
    if (k > 0 && !shaded(x, z, 14)) puff(x, z, bowl(x, z) + Math.min(1, k * 7) * lift * (0.4 + hash(i, j, seed + 2)), mix(r0, r1, clamp(k * 5) * (0.5 + 0.5 * hash(i, j, seed + 3))), 0.72);
  }
  // where the waters fall, the spray heaps up
  for (const [x, z] of [[-48, 66], [43, 66], [0, 62]]) for (let n = 0; n < 7; n++) puff(x + (hash(x, n, 461) - 0.5) * 22, z + 6 + hash(x, n, 462) * 14, 26 + 4 * hash(x, n, 463), 6 + 5 * hash(x, n, 464), 0.7);
  for (let z = -H; z < H; z++) for (let x = -H; x < H; x++) {
    const i = (z + H) * WIDE + x + H;
    if (up[i] < 0) continue;
    const a = Math.round(down[i]), b = Math.round(up[i]);
    for (let y = a; y <= b; y++) if (g.empty(x, y, z)) g.cells[(y + 32) * N + i] = b - a < 3 ? thin : soft;
  }
}

/** A giant mushroom with a glowing cap; it grows only where there is room. */
function shroom(kit, x, y, z, high, r, { stem = true } = {}) {
  if (stem) for (let j = 0; j < high; j++) if (free(kit, x, y + j, z)) kit.set(x, y + j, z, 'regions_unexplored:stripped_yellow_bioshroom_stem[axis=y]');
  const top = y + high, cap = 'regions_unexplored:glowing_yellow_bioshroom_block';
  for (let b = -r; b <= r; b++) for (let a = -r; a <= r; a++) {
    const d = Math.hypot(a, b);
    if (d > r + 0.3) continue;
    if (d > r - 0.8 && free(kit, x + a, top - 1, z + b)) kit.set(x + a, top - 1, z + b, cap);
    if (free(kit, x + a, top, z + b)) kit.set(x + a, top, z + b, d < r - 0.8 ? LAMP.warm : cap);
    if (d <= r - 0.7 && free(kit, x + a, top + 1, z + b)) kit.set(x + a, top + 1, z + b, cap);
  }
}

/** The grotto of the spring, the golden heart of the island: giant mushrooms that shed their spores over a pond, moss, a little bridge. */
function grotto(kit) {
  const { g } = kit, wet = (x, z) => /water/.test(g.get(x, 78, z));
  for (let z = 44; z <= 57; z++) for (let x = -11; x <= 11; x++) {
    if (g.empty(x, 77, z) || !g.empty(x, 79, z)) continue;
    if (Math.hypot(x / 3.7, (z - 49) / 3.7) < 1) { g.set(x, 76, z, PART.rock(x, 76, z)); g.set(x, 77, z, hash(x, z, 451) < 0.3 ? 'sea_lantern' : 'mossy_cobblestone'); g.set(x, 78, z, 'water[level=0]'); continue; }
    if (wet(x, z)) continue;
    const n = hash(x, z, 452);
    g.set(x, 78, z, n < 0.55 ? 'moss_block' : n < 0.66 ? 'biomesoplenty:glowing_moss_block' : PART.rock(x, 78, z));
  }
  // over the stream
  for (let x = -3; x <= 3; x++) for (const z of [53, 54]) if (g.empty(x, 79, z)) g.set(x, Math.abs(x) < 3 ? 79 : 79, z, slab('mossy_stone_bricks', Math.abs(x) < 2));
  for (const [x, z, high, r] of [[5, 47, 6, 3], [-4, 46, 8, 3], [5, 51, 3, 2], [-5, 51, 4, 2]]) shroom(kit, x, 79, z, high, r);
  for (const [x, y, z, r] of [[-8, 84, 51, 2], [8, 88, 50, 2], [-7, 89, 53, 2], [8, 83, 53, 2], [3, 91, 47, 2]]) shroom(kit, x, y, z, 0, r, { stem: false });
  // the undercroft's balcony over the pond
  for (let z = 44; z <= 47; z++) for (let x = -3; x <= 3; x++) {
    const d = Math.hypot(x, z - 43);
    if (d > 4.2) continue;
    for (let y = 89; y <= 91; y++) if (!/_wall\[/.test(g.get(x, y, z))) g.set(x, y, z, 'air');
    g.set(x, 88, z, d > 3.1 ? PART.trim(x, 88, z) : PART.floor(x, 88, z));
    if (d < 2.9) g.set(x, 87, z, PART.main(x, 87, z));
    if (d > 3.1) g.set(x, 89, z, RAIL);
  }
  for (let z = 44; z <= 58; z++) for (let x = -11; x <= 11; x++) {
    // small things on the banks
    const n = hash(x, z, 453), y = 79;
    if (free(kit, x, y, z) && !wet(x, z) && !g.empty(x, 78, z)) {
      if (n < 0.12) g.set(x, y, z, 'regions_unexplored:yellow_bioshroom');
      else if (n < 0.2 && g.empty(x, y + 1, z)) { g.set(x, y, z, 'regions_unexplored:tall_yellow_bioshroom[half=lower]'); g.set(x, y + 1, z, 'regions_unexplored:tall_yellow_bioshroom[half=upper]'); }
      else if (n < 0.36) g.set(x, y, z, 'fern');
      else if (n < 0.6) g.set(x, y, z, 'moss_carpet');
    } else if (wet(x, z) && g.empty(x, y, z) && n < 0.16 && z < 53) g.set(x, y, z, 'biomesoplenty:waterlily');
    // and strands from the roof
    let r = 93;
    while (r > 82 && !g.empty(x, r, z)) r--;
    if (r > 83 && !g.empty(x, r + 1, z) && hash(x, z, 454) < (z > 53 ? 0.3 : 0.16) && Math.hypot(x, z - 43) > 4.5) strand(kit, x, r, z, 2 + Math.floor(hash(x, z, 455) * 5), true);
  }
}

/** One can step from the quay into the boat. */
function gangway(kit) {
  const { x, y, z } = BOAT;
  for (const i of [2, 3, 4]) {
    kit.set(x + i, y, z - 3, 'spruce_planks');
    for (let j = 1; j < 4; j++) kit.set(x + i, y + j, z - 3, 'air');
    kit.set(x + i, y, z - 2, slab('spruce_planks'));
    kit.set(x + i, y + 1, z - 2, 'air');
  }
  place(kit, 'Quay', 'the airship: whoever steps in goes back to their desktop', x + 4, z - 5, 3, y);
}

function grounds(kit) {
  around(kit);
  places(kit);
  islets(kit);
  courts(kit);
}

module.exports = { grounds, grotto, meadow, below, clouds, gangway, trail, level, table, BACK };
