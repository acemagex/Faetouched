// The tools for what lies outside (paths that follow the land, cross water and hang over the deep; level places), the gardens in the
// courts, the grotto, flowers, crystals under the rock, and the sea of clouds. Where the paths go and what they lead to is in
// `around.js`. `walk.js` proves that all of it is reached on foot without a jump.
'use strict';
const { noise, hash, hash3, clamp, smooth, mix, WIDE } = require('./grid.js');
const { PART, stairs, slab, patches, LAMP } = require('./palette.js');
const { RAIL, OUT, BACK, ALL } = require('./kit.js');
const { LEAF } = require('./green.js');
const { curve, fairway } = require('./land.js');
const { bed, strand, free, table } = require('./pieces.js');

const G = 100, LB = 'createdeco:long_blue_bricks', GRASS = 'grass_block[snowy=false]', KEEPS = '[distance=1,persistent=true,waterlogged=false]';
const LANTERN = (hanging) => `lantern[hanging=${hanging},waterlogged=false]`, CHAIN = 'chain[axis=y,waterlogged=false]';
const FENCE = (w) => `${w}_fence[north=false,south=false,east=false,west=false,waterlogged=false]`;
const PATH = patches([['create:cut_andesite_bricks', 3], ['stone_bricks', 3], ['mossy_stone_bricks', 2], ['mossy_cobblestone', 1.5], ['create:small_andesite_bricks', 2]], 401, 3);
const key = (x, z) => x + ',' + z;
const BUILT = /brick|calcite|glass|deepslate|planks|_log|chalk|cincinnasite|obsidian/;

/** The same line with a point every quarter of a block: a curve's own points lie closer at its ends. */
function even(line) {
  const out = [{ ...line[0] }];
  let need = 0.25;
  for (let i = 1; i < line.length; i++) {
    let a = line[i - 1];
    const b = line[i];
    for (let d = Math.hypot(b.x - a.x, b.z - a.z); d >= need; d = Math.hypot(b.x - a.x, b.z - a.z)) {
      a = { x: a.x + (b.x - a.x) * need / d, z: a.z + (b.z - a.z) * need / d };
      out.push({ ...a });
      need = 0.25;
    }
    need -= Math.hypot(b.x - a.x, b.z - a.z);
  }
  return out;
}

/**
 * A path along a curve. It follows the land in steps of half a block, cuts into it and fills it up where it has to, and becomes a
 * wooden gallery with a rail where there is no land, and a bridge over water. `y` keeps it level, `y0` and `y1` are its heights at the
 * ends. It climbs no more than `steep` blocks in one; `arches` ([x, z, radius, height]) say where a bridge must leave room for a boat.
 */
function trail(kit, points, { wide = 3, loop = false, lamps = 11, y, y0, y1, of = PATH, deck = 'spruce_planks', bank = 4, steep = 0.34, arches = [], rail } = {}) {
  const way = even(curve(points, loop)), n = way.length, h = wide / 2, at4 = (x, z) => kit.tops.get(key(Math.round(x), Math.round(z))), top = (x, z) => { const l = at4(x, z); return l && (l.wet ?? l.top); };
  // where it leaves or meets a way that lies already, it does so at that way's height
  const laid = kit.laid || (kit.laid = new Map()), met = (p) => {
    let best, far = 2.3;
    for (let b = -2; b <= 2; b++) for (let a = -2; a <= 2; a++) {
      const x = Math.round(p.x) + a, z = Math.round(p.z) + b, d = Math.hypot(x - p.x, z - p.z), v = laid.get(key(x, z));
      if (v !== undefined && d < far) { far = d; best = v - 1; }
    }
    return best;
  };
  if (!loop && y === undefined) { y0 = y0 ?? met(way[0]); y1 = y1 ?? met(way[n - 1]); }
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
  if (y === undefined) {
    // no steeper than one can walk: between the nearest gentle line above the land and the nearest one below it
    const s = steep / 4, limit = (list, pick) => {
      const o = [...list];
      for (let pass = 0; pass < (loop ? 2 : 1); pass++) {
        for (let i = loop ? 0 : 1; i < n; i++) o[i] = pick(o[i], o[at(i - 1)], s);
        for (let i = loop ? n - 1 : n - 2; i >= 0; i--) o[i] = pick(o[i], o[at(i + 1)], s);
      }
      return o;
    }, up = (a, b, k) => Math.max(a, b - k), down = (a, b, k) => Math.min(a, b + k);
    const line = way.map((p) => p.y), high = limit(line, up), low = limit(line, down);
    way.forEach((p, i) => {
      p.y = (high[i] + low[i]) / 2;
      if (y0 !== undefined) p.y = clamp(p.y, y0 - s * i, y0 + s * i);
      if (y1 !== undefined) p.y = clamp(p.y, y1 - s * (n - 1 - i), y1 + s * (n - 1 - i));
    });
    // dry feet over water
    const need = limit(way.map((p) => {
      let m = -999;
      for (let b = -Math.ceil(h); b <= h; b++) for (let a = -Math.ceil(h); a <= h; a++) { const l = at4(p.x + a, p.z + b); if (l?.wet !== undefined) m = Math.max(m, l.wet + 1); }
      for (const [x, z, r, H] of arches) if (Math.hypot(p.x - x, p.z - z) <= r) m = Math.max(m, H);
      return m;
    }), up);
    way.forEach((p, i) => { p.y = Math.max(p.y, need[i]); });
  }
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
      if (!l || l.wet !== undefined || court || built(x, z, Math.round(Y)) || kit.isLane(x, l.top + 1, z)) continue;
      const to = Math.round(clamp(l.top, Y - (d - h), Y + (d - h)));
      if (to === l.top) continue;
      if (to - l.top > 4) continue;
      for (let j = l.top; j <= to; j++) kit.set(x, j, z, j < to - 1 ? hash(x, z + j, 403) < 0.4 ? PART.moss : PART.rock : 'dirt');
      for (let j = to + 1; j <= l.top; j++) kit.g.set(x, j, z, 'air');
      kit.set(x, to, z, GRASS);
      l.top = to;
      continue;
    }
    const level = Math.round((Y + 1) * 2) / 2, low = Math.floor(level);
    if (court && built(x, z, G)) continue;
    if (Math.abs(laid.get(key(x, z)) - level) < 2.1) continue;
    laid.set(key(x, z), level);
    c.level = level;
    if (l && l.wet === undefined || court && !l) {
      const ground = l ? l.top : G;
      for (let j = ground; j < low; j++) kit.set(x, j, z, PART.foot);
      for (let j = low; j <= Math.max(ground, low + 4); j++) kit.set(x, j, z, 'air');
      if (low === level) kit.set(x, low - 1, z, of); else { kit.set(x, low - 1, z, of); kit.set(x, low, z, slab(hash(x, z, 402) < 0.3 ? 'mossy_stone_bricks' : 'create:cut_andesite_bricks')); }
      kit.keep(x, low, z, low === level ? 3 : 4);
      if (l) l.top = low - 1;
    } else {
      kit.step(x, z, level, deck, 4);
      c.deck = true;
      if (l) { if (d > h - 0.9 && c.i % 20 < 4 && !fairway(x, z)) for (let j = low - 2; j > l.top; j--) kit.g.set(x, j, z, 'dark_oak_log[axis=y]'); } else if (c.i % 20 < 4) kit.set(x, low - 2, z, 'dark_oak_log[axis=x]');
    }
  }
  // the rail stands outside the gallery's own width, on a plank of its own
  for (const c of near.values()) {
    const own = kit.tops.get(key(c.x, c.z));
    if (c.d <= h || c.d > h + 1.3 || rail === false || own && own.wet === undefined || !loop && (c.i < 3 || c.i > n - 4)) continue;
    const o = ALL.map((s) => near.get(key(c.x + OUT[s][0], c.z + OUT[s][1]))).find((q) => q && q.deck);
    if (!o || kit.isLane(c.x, Math.ceil(o.level), c.z) || !kit.g.empty(c.x, Math.ceil(o.level), c.z)) continue;
    const Y = Math.ceil(o.level);
    kit.g.set(c.x, Y - 1, c.z, deck);
    kit.g.set(c.x, Y, c.z, FENCE('spruce'));
    if (c.i % 44 < 3) kit.g.set(c.x, Y + 1, c.z, LANTERN(false));
  }
  // lamps along the way, now on this side and now on that
  if (lamps) for (let i = lamps * 2, s = 1; i < n - 8; i += lamps * 4, s = -s) {
    const p = way[i], q = way[at(i + 2)], m = Math.hypot(q.x - p.x, q.z - p.z) || 1, x = Math.round(p.x - (q.z - p.z) / m * s * (h + 1.2)), z = Math.round(p.z + (q.x - p.x) / m * s * (h + 1.2)), l = kit.tops.get(key(x, z)), t = l?.top ?? (y === undefined ? undefined : y);
    if (t === undefined || l?.wet !== undefined || !kit.g.empty(x, t + 1, z) || kit.isLane(x, t + 1, z) || kit.g.empty(x, t, z)) continue;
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
    if (!l || l.wet !== undefined || d > r + bank || BUILT.test(kit.g.get(x, y + 2, z))) continue;
    const to = d <= r + 0.35 ? y : Math.round(clamp(l.top, y - (d - r), y + (d - r)));
    for (let j = l.top; j <= to; j++) kit.set(x, j, z, j < to - 1 ? hash(x, z + j, 403) < 0.4 ? PART.moss : PART.rock : 'dirt');
    for (let j = to + 1; j <= Math.max(l.top, to + 5); j++) if (j <= l.top || d <= r) kit.g.set(x, j, z, 'air');
    if (to !== l.top) kit.set(x, to, z, GRASS);
    if (d <= r + 0.35 && floor) { const b = floor(x - cx, z - cz, d); if (b) kit.set(x, to, z, b); }
    l.top = to;
  }
}
const topAt = (kit, x, z) => kit.tops.get(key(Math.round(x), Math.round(z)))?.top ?? G;

const place = (kit, name, use, x, z, r, y = topAt(kit, x, z)) => kit.places.push({ name, use, x: Math.round(x), y, z: Math.round(z), r });
const bench = (kit, x, y, z, back, long = 3) => { for (let i = 0; i < long; i++) { const X = x + (back === 'n' || back === 's' ? i : 0), Z = z + (back === 'e' || back === 'w' ? i : 0); if (free(kit, X, y + 1, Z)) kit.set(X, y + 1, Z, `spruce_stairs[facing=${{ n: 'north', s: 'south', e: 'east', w: 'west' }[back]},half=bottom,shape=straight,waterlogged=false]`); } };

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
  for (let i = 0; i < 40; i++) {
    const t = i * 2.4, far = 14 + 86 * hash(i, 3, 430), x = Math.round(Math.cos(t) * far), z = Math.round(-12 + Math.sin(t) * far * 0.9), l = kit.tops.get(key(x, z));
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

const CLOUD_LIGHT = 'light[level=7,waterlogged=false]';

/**
 * The sea of clouds, far below, and in `kit.clouds` how high it lies. `w` has walked everywhere. Of ice, for it is the colour that counts: a shader pack's night makes white
 * things brown, and behind these lie the blue clouds of the painted sky. Light on their heaps, faint, for what is bright at their tops.
 */
function clouds(kit, w) {
  const H = WIDE / 2, { g } = kit, deep = g.number('blue_ice'), pale = g.number('packed_ice'), light = g.number(CLOUD_LIGHT), N = WIDE * WIDE, up = new Float32Array(N).fill(-99), down = new Float32Array(N).fill(99);
  const thick = (x, z) => {
    const n = 0.62 * noise(x + 900, z + 900, 52, 440) + 0.38 * noise(x + 900, z + 900, 21, 441), far = Math.hypot(x, z + 20) / H;
    return n - 0.5 + 0.1 * smooth(far * 1.5 - 0.5) - 0.12 * smooth((z - 50) / 60) * (1 - smooth((Math.abs(x) - 70) / 50));
  };
  // no cloud lies in the island's shadow: without the sky's light it would be black
  const shaded = (x, z, r) => [[0, 0], [1, 0], [-1, 0], [0, 1], [0, -1]].some(([a, b]) => kit.tops.has(key(Math.round(x + a * r), Math.round(z + b * r))));
  const bowl = (x, z) => { const far = Math.hypot(x, Math.min(z, 60) * 1.05) / H; return 20 + 14 * smooth((far - 0.45) / 0.5) + 6 * noise(x + 900, z + 900, 70, 443); };
  // they end before the land does, in heaps that grow smaller and not all at one line: cut off they would show that they are blocks
  const brim = (x, z) => H - 4 - 46 * noise(x + 900, z + 900, 61, 445) - 22 * noise(x + 900, z + 900, 19, 446) - (Math.abs(x) ** 3 + Math.abs(z) ** 3) ** (1 / 3);
  // whoever jumps may land on those near a way, and is led back only from far below: they lie lower
  const ways = w.squares();
  const puff = (cx, cz, high, r, flat) => {
    const y = ways.some(([x, z]) => Math.hypot(x - cx, z - cz) < r + 38) ? Math.min(high, 45 - r * flat) : high;
    for (let z = Math.max(-H, Math.floor(cz - r)); z <= Math.min(H - 1, cz + r); z++) for (let x = Math.max(-H, Math.floor(cx - r)); x <= Math.min(H - 1, cx + r); x++) {
      const d = ((x - cx) ** 2 + (z - cz) ** 2) / (r * r);
      if (d >= 1) continue;
      const h = Math.sqrt(1 - d) * r, i = (z + H) * WIDE + x + H;
      up[i] = Math.max(up[i], y + h * flat);
      down[i] = Math.min(down[i], y - h * 0.3);
    }
  };
  for (const [step, r0, r1, seed, lift] of [[13, 7, 19, 444, 0], [7, 4, 8, 447, 7]]) for (let j = -H; j < H; j += step) for (let i = -H; i < H; i += step) {
    const x = i + hash(i, j, seed) * step, z = j + hash(i, j, seed + 1) * step, k = thick(x, z), left = brim(x, z), r = Math.min(left * 0.6, mix(r0, r1, clamp(k * 5) * (0.5 + 0.5 * hash(i, j, seed + 3))));
    if (k > 0 && r > 2.5 && !shaded(x, z, 14)) puff(x, z, bowl(x, z) + Math.min(1, k * 7) * lift * (0.4 + hash(i, j, seed + 2)), r, 0.72);
  }
  // where the waters fall, the spray heaps up
  const spray = [];
  for (const o of kit.over) if (!spray.some(([x, z]) => Math.hypot(x - o.x, z - o.z) < 12)) spray.push([o.x, o.z]);
  for (const [x, z] of spray) for (let n = 0; n < 7; n++) puff(x + (hash(x, n, 461) - 0.5) * 22 + Math.sign(x) * (Math.abs(x) > 60 ? 9 : 0), z + Math.sign(z + 14) * 8 + (hash(x, n, 462) - 0.3) * 14, 26 + 4 * hash(x, n, 463), 6 + 5 * hash(x, n, 464), 0.7);
  kit.clouds = new Map();
  for (let z = -H; z < H; z++) for (let x = -H; x < H; x++) {
    const i = (z + H) * WIDE + x + H;
    if (up[i] < 0) continue;
    const a = Math.round(down[i]), b = Math.round(up[i]);
    for (let y = a; y <= b; y++) if (g.empty(x, y, z)) g.cells[(y + 32) * N + i] = y === b ? pale : deep;
    kit.clouds.set(x + ',' + z, b);
    const [u, v] = [Math.floor(x / 6), Math.floor(z / 6)];
    if (x === u * 6 + Math.floor(hash(u, v, 465) * 6) && z === v * 6 + Math.floor(hash(u, v, 466) * 6) && g.empty(x, b + 1, z)) g.cells[(b + 33) * N + i] = light;
  }
}

/**
 * Where water falls it is white behind, towards the rock: clear water can't be seen, least of all at night and with a shader pack. In
 * streaks that run far down and change from block to block, as the painted falls have them. Of ice: in the warm light of lamps (`shine`)
 * that is white, and white cloud is yellow.
 */
function foam(kit) {
  const { g, tops } = kit, near = [[1, 0], [-1, 0], [0, 1], [0, -1]], white = (x, y, z) => noise(x + z + 900, (y + 900) / 6, 1.7, 470) > 0.47;
  const run = (x, z, high, low, behind) => {
    for (let y = high; y >= low; y--) for (const [a, b] of behind) {
      const n = g.get(x + a, y, z + b);
      if (white(x, y, z) && (g.empty(x + a, y, z + b) || /stone|dirt|moss|gravel|tuff|andesite|deepslate/.test(n) && !/brick|stairs|slab|wall/.test(n))) g.set(x + a, y, z + b, white(x + 40, y, z) ? 'blue_ice' : 'packed_ice');
    }
  };
  for (const o of kit.over) run(o.x, o.z, o.y - 1, 24, near.filter(([a, b]) => tops.has(key(o.x + a, o.z + b))));
  for (const [k, l] of tops) {
    if (!(l.drop - l.wet > 2)) continue;
    const [x, z] = k.split(',').map(Number);
    run(x, z, l.drop - 1, l.wet + 1, near.filter(([a, b]) => tops.get(key(x + a, z + b))?.top >= l.drop - 3));
  }
}

/** And light in the air before it, over the whole height but not at its upper edge, where the boat goes. */
function shine(kit) {
  const { cells } = kit.g, falls = kit.g.number('water[level=8]'), light = kit.g.number('light[level=12,waterlogged=false]'), N = WIDE * WIDE;
  for (let i = N; i < cells.length - N; i++) if (cells[i] === falls && cells[i + N] === falls && Math.floor(i / N) % 3 === 0) for (const s of [1, -1, WIDE, -WIDE]) if (cells[i + s] === 0) cells[i + s] = light;
}

/** A giant mushroom with a round glowing cap; it grows only where there is room. */
function shroom(kit, x, y, z, high, r, { stem = true } = {}) {
  if (stem) for (let j = 0; j < high; j++) if (free(kit, x, y + j, z)) kit.set(x, y + j, z, 'regions_unexplored:stripped_yellow_bioshroom_stem[axis=y]');
  const top = y + high, cap = 'regions_unexplored:glowing_yellow_bioshroom_block';
  for (let b = -r; b <= r; b++) for (let a = -r; a <= r; a++) {
    const d = Math.hypot(a, b);
    if (d > r + 0.3) continue;
    if (d > r - 0.8 && free(kit, x + a, top - 1, z + b)) kit.set(x + a, top - 1, z + b, cap);
    if (free(kit, x + a, top, z + b)) kit.set(x + a, top, z + b, cap);
    if (d <= r - 0.7 && free(kit, x + a, top + 1, z + b)) kit.set(x + a, top + 1, z + b, cap);
    if (r > 2 && d <= r - 1.7 && free(kit, x + a, top + 2, z + b)) kit.set(x + a, top + 2, z + b, cap);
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

function grounds(kit) {
  require('./around.js').around(kit);
  courts(kit);
}

module.exports = { CLOUD_LIGHT, grounds, grotto, meadow, below, clouds, foam, shine, trail, level, lamp, topAt, place, bench, key, PATH, BUILT };
