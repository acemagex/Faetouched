// What makes a room unlike all others: something that hangs from its ceiling, a floor, colours and things of its own. Everything here
// stays over people's heads or along the walls, so that the middle of each room is free for whoever moves in.
// The table `SIGNS` at the end is the place to change a room; what stands above it are the pieces the rooms are made of.
'use strict';
const { noise, hash, hash3 } = require('./grid.js');
const { PART, slab, LAMP, GLASS } = require('./palette.js');
const { OUT, ALL } = require('./kit.js');
const { LEAF } = require('./green.js');

const GOLD = 'betternether:cincinnasite_block', CHAIN = 'chain[axis=y,waterlogged=false]', KEEPS = '[distance=1,persistent=true,waterlogged=false]';
const LANTERN = 'lantern[hanging=true,waterlogged=false]', SOUL = 'soul_lantern[hanging=true,waterlogged=false]', CHANDELIER = 'betterend:gold_chandelier[facing=down]', STAR = 'end_rod[facing=down]';
const CANDLES = (n = 3) => `suppsquared:gold_candle_holder[face=floor,facing=north,candles=${n},lit=true,waterlogged=false]`;
const wool = (c) => c + '_wool', paint = (c) => c + '_concrete', pane = (c) => c + '_stained_glass';
const log = (w, axis) => `${w}[axis=${axis}]`;
const BLUE = 'create:polished_cut_asurine', PALE = 'create:polished_cut_calcite', NIGHT = 'create:cut_asurine', TILES = 'bits_n_bobs:asurine_tiles';
const RAINBOW = ['red', 'orange', 'yellow', 'lime', 'cyan', 'light_blue', 'blue', 'purple', 'magenta', 'pink'];
/** Every stone a mason of this castle can get. */
const STONES = ['andesite', 'calcite', 'asurine', 'deepslate', 'veridium', 'granite', 'limestone', 'ochrum', 'crimsite', 'dripstone', 'tuff', 'diorite', 'scoria', 'scorchia'].map((s) => 'create:polished_cut_' + s);

/** A room as its own small world: (dx, j, dz) counts from the middle of its floor, and nothing is put where something stands or walks. */
class Space {
  constructor(kit, r, cells) {
    Object.assign(this, { kit, r, cells, x: Math.round(r.x), y: r.y, z: Math.round(r.z), R: r.r ?? Math.min(r.a, r.b), seed: r.x * 7 + r.y * 3 + r.z });
  }
  inside(dx, dz) { return this.cells.has((this.x + dx) + ',' + (this.z + dz)); }
  free(dx, j, dz) { return this.inside(dx, dz) && this.kit.g.empty(this.x + dx, this.y + j, this.z + dz) && !this.kit.isLane(this.x + dx, this.y + j, this.z + dz); }
  put(dx, j, dz, b) {
    const what = typeof b === 'function' ? b(this.x + dx, this.y + j, this.z + dz) : b;
    if (what && this.free(dx, j, dz)) this.kit.set(this.x + dx, this.y + j, this.z + dz, what);
  }
  /** The highest free place over a spot of the floor. */
  top(dx, dz) { let j = 1; while (j < 40 && this.kit.g.empty(this.x + dx, this.y + j + 1, this.z + dz)) j++; return j; }
  each(f) { for (const c of this.cells.values()) f(c.x - this.x, c.z - this.z, Math.hypot(c.x - this.r.x, c.z - this.r.z)); }
  rnd(dx, dz, n) { return hash(dx + this.x + 400, dz + this.z + 400, n); }
  /** Lets something down on a chain; `low` is where it ends, counted from the floor. */
  hang(dx, dz, low, b, chain = CHAIN) {
    if (!this.inside(dx, dz)) return;
    for (let j = this.top(dx, dz); j > low; j--) this.put(dx, j, dz, chain);
    this.put(dx, low, dz, b);
  }
  ball(dx, j, dz, r, b) { const n = Math.ceil(r); for (let v = -n; v <= n; v++) for (let w = -n; w <= n; w++) for (let u = -n; u <= n; u++) if (Math.hypot(u, v, w) <= r + 0.2) this.put(dx + u, j + v, dz + w, typeof b === 'function' ? b(u, v, w) : b); }
  /** A flat ring, lying under the ceiling. */
  ring(dx, j, dz, r, b) { const n = Math.ceil(r); for (let w = -n; w <= n; w++) for (let u = -n; u <= n; u++) { const d = Math.hypot(u, w); if (Math.abs(d - r) < 0.55) this.put(dx + u, j, dz + w, typeof b === 'function' ? b(u, w) : b); } }
}

// ---- pieces ----

/** A cog, lying flat: a rim with teeth, four spokes, a hub. */
const gear = (dx, dz, j, r, rim, spoke, hub = GOLD) => (o) => {
  const n = Math.ceil(r + 1.4), teeth = Math.round(r * 2.2);
  for (let w = -n; w <= n; w++) for (let u = -n; u <= n; u++) {
    const d = Math.hypot(u, w), t = Math.atan2(w, u);
    const b = d < 0.6 ? hub : Math.abs(d - r) < 0.55 || d > r && d < r + 1.35 && Math.cos(t * teeth) > 0.45 ? rim : d < r && (!u || !w) ? spoke : undefined;
    if (b) o.put(dx + u, j, dz + w, b);
  }
};
/** Leaves under the ceiling, thick and thin, with strands that hang out of them. */
const canopy = (leaf, thick = 0.42, strand = 0.1) => (o) => o.each((dx, dz) => {
  const n = noise(dx + o.x + 500, dz + o.z + 500, 3.2, 501), deep = Math.round((n - thick) * 7), top = o.top(dx, dz);
  for (let k = 0; k < deep && top - k > 3; k++) o.put(dx, top - k, dz, (x, y, z) => leaf(x, y, z) + KEEPS);
  const from = top - Math.max(0, deep);
  if (from > 2 && o.rnd(dx, dz, 502) < strand) for (let k = 0, long = 1 + Math.floor(3 * o.rnd(dx, dz, 503)); k < long && from - k > 2; k++) o.put(dx, from - k, dz, k === long - 1 ? 'cave_vines[age=25,berries=true]' : `cave_vines_plant[berries=${k % 2 === 0}]`);
});
/** Cloth in broad stripes that sags from wall to wall. */
const drapes = (...colours) => (o) => o.each((dx, dz) => {
  const sag = Math.round(1.3 * Math.abs(Math.sin((dz + 0.5) / 4.6 * Math.PI))), top = o.top(dx, dz), c = wool(colours[((Math.floor((dx + 60) / 2)) % colours.length)]);
  if (top - sag > 3) o.put(dx, top - sag, dz, c);
});
const LIGHTS = [LANTERN, LANTERN, SOUL, 'betternether:cincinnasite_lantern_small', LAMP.gold, LAMP.green, LAMP.pale, LAMP.warm, LAMP.blue, 'regions_unexplored:glowing_pink_bioshroom_block'];
/** Lamps of every kind, each on a chain of its own length. */
const lamps = (kinds = LIGHTS, share = 0.3, low = 3) => (o) => o.each((dx, dz) => { if (((dx + dz) & 1) === 0 && o.rnd(dx, dz, 504) < share) o.hang(dx, dz, low + Math.floor((o.top(dx, dz) - low) * o.rnd(dx, dz, 505)), kinds[Math.floor(o.rnd(dx, dz, 506) * kinds.length)]); });
/** Herbs on strings. */
const herbs = (o) => o.each((dx, dz) => {
  if ((dz + 60) % 3 || o.rnd(dx, dz, 507) > 0.62) return;
  const top = o.top(dx, dz), n = o.rnd(dx, dz, 508);
  o.put(dx, top, dz, n < 0.16 ? 'spore_blossom' : n < 0.5 ? 'hanging_roots[waterlogged=false]' : n < 0.75 ? 'biomesoplenty:spanish_moss[age=25]' : (x, y, z) => LEAF.deep(x, y, z) + KEEPS);
});
/** A ceiling like a honeycomb: cells of wax, some full of light, some long. */
const comb = (o) => o.each((dx, dz) => {
  const row = Math.round(dz / 2), u = ((dx + (row & 1) * 2 + 80) % 4 + 4) % 4, v = dz - row * 2, rim = u === 0 || v !== 0 && u % 2 === 1, top = o.top(dx, dz), n = hash(Math.floor((dx + (row & 1) * 2 + 80) / 4), row + 50, 509);
  if (rim) { for (let k = 0; k < (n < 0.3 ? 2 : 1); k++) if (top - k > 3) o.put(dx, top - k, dz, 'honeycomb_block'); } else if (n > 0.55) o.put(dx, top, dz, LAMP.gold);
});
/** Glass in all colours in a ring round a white light. */
const prism = (o) => {
  const j = Math.min(4, o.top(0, 0));
  for (let i = 0; i < 20; i++) { const t = i * Math.PI / 10, dx = Math.round(Math.cos(t) * 3.4), dz = Math.round(Math.sin(t) * 3.4); o.hang(dx, dz, j + (i % 4 === 0 ? 0 : 0), pane(RAINBOW[i >> 1])); }
  o.hang(0, 0, j, LAMP.pale);
};
/** Balloons that have flown up and lie under the ceiling. */
const balloons = (o) => { for (const [i, [dx, dz]] of [[-3, -2], [0, 3], [3, -3], [4, 2], [-4, 2], [1, -1], [-1, -5], [-1, 1]].entries()) { const c = wool(['red', 'yellow', 'light_blue', 'lime', 'magenta', 'white', 'orange', 'blue'][i]), top = o.top(dx, dz); for (const [a, b] of [[0, 0], [1, 0], [0, 1], [1, 1]]) for (const k of [0, 1]) o.put(dx + a, top - k, dz + b, c); o.put(dx, top - 2, dz, CHAIN); } };
/** The bones of something that swam here when the clouds were a sea. */
const whale = (o) => {
  const j = Math.max(5, Math.min(7, o.top(0, 1)));
  for (let a = -5; a <= 5; a++) {
    o.put(a, j, 0, log('bone_block', 'x'));
    if (a % 2 === 0 && a > -4 && a < 4) for (const s of [-1, 1]) { o.put(a, j, s, log('bone_block', 'z')); o.put(a, j - 1, s * 2, log('bone_block', 'y')); o.put(a, j - 2, s * 2, log('bone_block', 'y')); }
  }
  for (const [a, k, b] of [[5, 0, 1], [5, 0, -1], [6, 0, 0], [6, -1, 1], [6, -1, -1], [5, -1, 0], [-6, 0, 1], [-6, 0, -1], [-6, 0, 2], [-6, 0, -2]]) o.put(a, j + k, b, log('bone_block', 'x'));
  for (const s of [-1, 1]) for (const a of [-4, 4]) o.hang(a, s * 4, 4, LANTERN);
};
/** A hollow in a great gem: crystals grow down from the ceiling. */
const geode = (o) => o.each((dx, dz, d) => {
  const top = o.top(dx, dz), n = noise(dx + o.x + 500, dz + o.z + 500, 2.4, 510), deep = Math.round((n - 0.3) * 5 * (0.4 + d / o.R));
  for (let k = 0; k < deep && top - k > 3; k++) o.put(dx, top - k, dz, d > o.R * 0.82 ? 'calcite' : hash3(dx + 50, k, dz + 50, 511) < 0.1 ? LAMP.pale : 'amethyst_block');
  const from = top - Math.max(0, deep);
  if (deep > 0 && from > 2 && o.rnd(dx, dz, 512) < 0.5) o.put(dx, from, dz, 'amethyst_cluster[facing=down,waterlogged=false]');
});
/** Books that hang in the air in a ring, and lights the colour of cold fire. */
const books = (o) => { for (let i = 0; i < 12; i++) { const t = i * Math.PI / 6, dx = Math.round(Math.cos(t) * 3.6), dz = Math.round(Math.sin(t) * 3.6), j = 3 + Math.round(1 + Math.sin(t * 3)); if (i % 3 === 0) o.hang(dx, dz, 4, SOUL); else o.put(dx, j, dz, ['biomeswevegone:ebony_bookshelf', 'twilightforest:canopy_bookshelf', 'bookshelf'][i % 3]); } o.hang(0, 0, 4, LAMP.blue); };
/** Copper on copper, from which lightning comes down. */
const coil = (o) => { const top = o.top(0, 1); for (let j = top; j >= 4; j--) o.put(0, j, 0, (top - j) % 2 ? 'waxed_cut_copper' : 'waxed_copper_block'); for (let j = top; j >= 4; j--) o.ring(0, j, 0, j === 4 ? 1 : 2, 'waxed_copper_grate[waterlogged=false]'); for (const d of ALL) o.put(OUT[d][0] * 3, 4, OUT[d][1] * 3, `lightning_rod[facing=${{ n: 'north', s: 'south', e: 'east', w: 'west' }[d]},powered=false,waterlogged=false]`); o.put(0, 3, 0, LAMP.pale); };
/** Worlds on chains round a small sun. */
const orrery = (o) => {
  o.hang(0, 0, 8, LAMP.gold); o.ball(0, 8, 0, 1.3, LAMP.gold);
  for (const [dx, dz, j, r, b] of [[4, 1, 7, 1.1, (u, v, w) => (u + v + w) & 1 ? 'create:polished_cut_ochrum' : 'create:cut_ochrum'], [-3, 3, 9, 1.6, (u, v, w) => v > 1 || v < -1 ? 'white_concrete' : noise(u + 30, w + v + 30, 1.6, 513) > 0.5 ? 'green_concrete' : 'blue_concrete'], [-3, -4, 6, 0.9, 'create:polished_cut_crimsite'], [2, -4, 10, 1.4, 'create:polished_cut_veridium']]) {
    for (let k = j + Math.ceil(r); k <= o.top(dx, dz); k++) o.put(dx, k, dz, CHAIN);
    o.ball(dx, j, dz, r, b);
  }
  o.ring(-3, 9, 3, 2.6, slab(GOLD));
};
/** One lantern as large as a hut, of paper and light. */
const giant = (o) => { const j = 9; for (let k = o.top(0, 0); k > j + 3; k--) o.put(0, k, 0, CHAIN); for (let v = -3; v <= 3; v++) { const r = Math.abs(v) === 3 ? 1.2 : Math.abs(v) === 2 ? 2 : 2.6; for (let w = -3; w <= 3; w++) for (let u = -3; u <= 3; u++) { const d = Math.hypot(u, w); if (d <= r + 0.2) o.put(u, j + v, w, Math.abs(v) === 3 ? GOLD : d > r - 0.75 ? (Math.atan2(w, u) * 4 / Math.PI + 8) % 2 < 0.5 ? GOLD : v & 1 ? GLASS.gold : 'yellow_stained_glass' : LAMP.gold); } } for (const d of ALL) { o.put(OUT[d][0], j - 4, OUT[d][1], CHAIN); o.put(OUT[d][0], j - 5, OUT[d][1], LANTERN); } };
/** Clouds in a room, and kites between them. */
const kites = (o) => { for (const [dx, j, dz, r] of [[-3, 9, 2, 2], [2, 11, -3, 2.4], [4, 8, 3, 1.5], [-2, 13, -2, 2]]) o.ball(dx, j, dz, r, (u, v, w) => v < -1 ? undefined : !u && !w && !v ? LAMP.pale : Math.hypot(u, v * 1.5, w) < r ? 'twilightforest:fluffy_cloud' : 'twilightforest:wispy_cloud'); for (const [dx, j, dz, c, e] of [[0, 7, 4, 'red', 'yellow'], [-4, 6, -2, 'light_blue', 'white'], [3, 6, -1, 'magenta', 'orange']]) { for (const [a, b] of [[0, 1], [-1, 0], [0, 0], [1, 0], [0, -1]]) o.put(dx + a, j + b, dz, wool(a ? e : c)); o.put(dx, j - 2, dz, CHAIN); o.put(dx, j - 3, dz, LANTERN); } };
/** A crown of crystals, light from within. */
const crystals = (o) => { const j = 9; for (let k = o.top(0, 0); k > j; k--) o.put(0, k, 0, CHAIN); o.ring(0, j, 0, 2.4, GOLD); for (let i = 0; i < 12; i++) { const t = i * Math.PI / 6, dx = Math.round(Math.cos(t) * 2.4), dz = Math.round(Math.sin(t) * 2.4), long = 2 + i % 3; for (let k = 1; k <= long; k++) o.put(dx, j - k, dz, k === long ? 'amethyst_cluster[facing=down,waterlogged=false]' : i % 2 ? 'amethyst_block' : LAMP.pale); } for (let k = 0; k < 5; k++) o.put(0, j - k, 0, k === 4 ? 'amethyst_cluster[facing=down,waterlogged=false]' : LAMP.pale); for (const d of ALL) for (let a = 1; a < 3; a++) o.put(OUT[d][0] * a, j, OUT[d][1] * a, GOLD); };
/** A bell for the whole island. */
const bell = (o) => { const top = o.top(0, 1), j = Math.max(4, top - 3); for (let k = top; k > j + 2; k--) o.put(0, k, 0, log('dark_oak_log', 'y')); o.put(0, j + 2, 0, GOLD); for (let w = -2; w <= 2; w++) for (let u = -2; u <= 2; u++) { const d = Math.hypot(u, w); if (d < 1.5) o.put(u, j + 1, w, 'create:brass_block'); if (d > 0.9 && d < 2.3) o.put(u, j, w, d < 1.5 ? undefined : slab(GOLD)); } o.put(0, j, 0, CHAIN); };
/** Sticks to sit on, and nests. */
const perches = (o) => { for (const [dz, j] of [[-3, 4], [0, 5], [3, 4]]) for (let dx = -5; dx <= 5; dx++) o.put(dx, Math.min(j, o.top(dx, dz)), dz, 'spruce_fence[east=true,west=true,north=false,south=false,waterlogged=false]'); for (const [dx, dz] of [[-3, -3], [2, -3], [0, 3], [4, 3]]) o.put(dx, 5, dz, 'hay_block[axis=y]'); o.hang(0, 1, 4, LANTERN); };
/** A wheel of dark wood on four chains, gold where they hold it, with candles on it, round a chandelier. */
const crown = (r = 2.5, low = 4) => (o) => {
  const j = Math.min(Math.max(low, o.top(0, 1) - 3), o.top(0, 1)), n = Math.round(r);
  for (const d of ALL) for (let k = o.top(OUT[d][0] * n, OUT[d][1] * n); k > j; k--) o.put(OUT[d][0] * n, k, OUT[d][1] * n, CHAIN);
  o.ring(0, j, 0, r, (u, w) => slab(u && w ? 'dark_oak_planks' : GOLD));
  for (let i = 0; i < 8; i++) { const t = (i + 0.5) * Math.PI / 4; o.put(Math.round(Math.cos(t) * r), j + 1, Math.round(Math.sin(t) * r), CANDLES(4)); }
  o.hang(0, 0, j, CHANDELIER);
};
/** A compass rose as wide as the room, lying under the ceiling; its red point shows north. */
const rose = (o) => {
  const long = Math.min(6, Math.floor(o.R) - 1), j = Math.max(4, o.top(0, 1));
  o.each((dx, dz, d) => {
    const a = Math.abs(dx), b = Math.abs(dz), far = Math.max(a, b), side = Math.min(a, b);
    const main = far <= long && side <= (long - far) * 0.34, slant = a + b <= long * 1.25 && Math.abs(a - b) <= 1 && d > 1.5;
    if (d < 0.6) o.put(dx, j, dz, GOLD);
    else if (main) o.put(dx, j, dz, dz < 0 && b > a ? 'red_concrete' : (dx > 0) === (dz > 0) || !dx || !dz ? PALE : BLUE);
    else if (slant) o.put(dx, j, dz, a > b ? GOLD : NIGHT);
    else if (Math.abs(d - long - 0.6) < 0.5) o.put(dx, j, dz, slab(GOLD, true));
  });
  for (const s of [-1, 1]) for (const t of [-1, 1]) o.hang(s * 4, t * 2, j - 1, LANTERN);
};
/** A piece of every stone, rough as it came out of the mountain, on chains at many heights. */
const samples = (o) => STONES.forEach((s, i) => {
  const t = i * 2.4, r = 1.1 + 0.34 * i, dx = Math.round(Math.cos(t) * r), dz = Math.round(Math.sin(t) * r), low = 4 + (i * 5) % 3;
  if (o.top(dx, dz) <= low) return;
  o.hang(dx, dz, low + 1, s);
  o.put(dx, low, dz, i % 3 ? s : LANTERN);
  for (const d of ALL) if (o.rnd(dx + OUT[d][0], dz + OUT[d][1], 530) < 0.45) o.put(dx + OUT[d][0], low + 1, dz + OUT[d][1], s);
});
/** Pictures in the stars, for the three who watch: a swan in the west, a crown in the east, a dipper in the north. */
const SKIES = {
  w: [[[-5, 1], [-2, 0], [1, 0], [4, -1]], [[-2, -4], [-2, 0], [-1, 4]]],
  e: [[[-5, -1], [-3, 2], [-1, 3], [2, 3], [4, 1], [5, -2]], [[-1, 3], [0, -3]]],
  n: [[[-5, -3], [-3, -2], [-1, -1], [1, 0], [1, 3], [4, 3], [4, 0], [1, 0]]],
};
const stars = (which) => (o) => {
  for (const way of SKIES[which]) for (let i = 0; i < way.length; i++) {
    const [x, z] = way[i], next = way[i + 1];
    o.put(x, o.top(x, z), z, LAMP.pale);
    if (!next) continue;
    const n = Math.max(Math.abs(next[0] - x), Math.abs(next[1] - z));
    for (let k = 1; k < n; k++) { const a = Math.round(x + (next[0] - x) * k / n), b = Math.round(z + (next[1] - z) * k / n); o.put(a, o.top(a, b), b, slab(GOLD, true)); }
  }
  o.each((dx, dz) => { if (o.rnd(dx, dz, 531) < 0.06) o.put(dx, o.top(dx, dz), dz, STAR); });
};
/** Long cloths from the beams, blue and gold in turn. */
const cloths = (a = 'blue', b = 'yellow') => (o) => { for (const dx of [-4, -2, 2, 4]) for (const dz of [-3, 0, 3]) { const top = o.top(dx, dz); for (let k = 0; k < Math.min(3, top - 3); k++) o.put(dx, top - k, dz, wool(k === Math.min(3, top - 3) - 1 ? b : a)); } o.hang(0, 0, Math.min(4, o.top(0, 0)), CHANDELIER); };
/** The world, as far as anyone has mapped it. */
const globe = (o) => { const j = Math.max(5, Math.min(7, o.top(0, 1) - 3)); for (let k = o.top(0, 0); k > j + 2; k--) o.put(0, k, 0, CHAIN); o.ball(0, j, 0, 2.2, (u, v, w) => Math.abs(v) === 2 ? 'white_concrete' : noise(Math.atan2(w, u) * 2.2 + 30, v + 30, 1.3, 514) > 0.5 ? (hash3(u + 9, v + 9, w + 9, 515) < 0.3 ? 'lime_concrete' : 'green_concrete') : 'blue_concrete'); o.ring(0, j, 0, 3.4, slab(GOLD)); for (const s of [-1, 1]) for (const t of [-1, 1]) o.hang(s * 3, t * 3, 4, LANTERN); };
/** Bottles of light, each with its own brew. */
const brews = lamps([LAMP.gold, LAMP.green, LAMP.pale, LAMP.blue, 'regions_unexplored:glowing_pink_bioshroom_block', 'regions_unexplored:glowing_green_bioshroom_block', 'purple_stained_glass', 'lime_stained_glass', 'orange_stained_glass'], 0.34, 4);
/** Cogs that bite into each other, and a pendulum. */
const clockwork = (o) => { const top = o.top(0, 1), j = Math.min(top, 7); gear(-2, -1, j, 2, GOLD, 'create:brass_block')(o); gear(3, 1, j, 1.6, 'waxed_cut_copper', 'waxed_copper_block', 'create:brass_block')(o); gear(0, 4, j, 1.2, 'create:industrial_iron_block', 'create:industrial_iron_block')(o); gear(-2, -1, Math.min(top, j + 2), 1.2, 'create:industrial_iron_block', 'create:industrial_iron_block')(o); for (let k = j - 1; k > 4; k--) o.put(-2, k, -1, CHAIN); for (const [a, b] of [[0, 0], [1, 0], [-1, 0], [0, 1], [0, -1]]) o.put(-2 + a, 4 + (a || b ? 0 : 0), -1 + b, GOLD); };
/** Branches through the room, and cages that stand open. */
const aviary = (o) => { for (let a = -5; a <= 5; a++) { o.put(a, 6 + Math.round(a / 4), Math.round(a / 2), log('dark_oak_log', 'x')); o.put(Math.round(-a / 2), 7, a, log('dark_oak_log', 'z')); } o.each((dx, dz) => { for (let j = 5; j < 9; j++) if (noise(dx + 70 + o.x, dz + 70 + o.z + j * 9, 2.2, 516) > 0.66) o.put(dx, j, dz, (x, y, z) => LEAF.deep(x, y, z) + KEEPS); }); for (const [dx, dz] of [[3, -3], [-3, 2]]) { for (const [a, b] of [[-1, -1], [1, -1], [-1, 1], [1, 1]]) for (const k of [3, 4]) o.put(dx + a, k, dz + b, 'betternether:cincinnasite_bars[north=false,south=false,east=false,west=false,waterlogged=false]'); for (let a = -1; a <= 1; a++) for (let b = -1; b <= 1; b++) o.put(dx + a, 5, dz + b, slab(GOLD)); } };
/** A heart of moonlight for whoever came this far. */
const heart = (o) => { o.hang(0, 0, 7, LAMP.pale); o.ball(0, 6, 0, 1, LAMP.pale); o.ring(0, 6, 0, 2, slab(GOLD)); o.each((dx, dz) => { if (o.rnd(dx, dz, 517) < 0.4) o.put(dx, o.top(dx, dz), dz, STAR); }); };
/** Lamps that climb in a spiral and show the way up. */
const helix = (o) => { const top = o.top(0, 1); for (let i = 0; i < 14; i++) { const t = i * 0.75, j = 4 + Math.round(i * (top - 5) / 14); o.put(Math.round(Math.cos(t) * 2.6), j, Math.round(Math.sin(t) * 2.6), LANTERN); for (let k = j + 1; k <= top; k++) o.put(Math.round(Math.cos(t) * 2.6), k, Math.round(Math.sin(t) * 2.6), CHAIN); } };
/** A night of one's own: stars, a sickle, two small clouds. */
const night = (o) => { o.each((dx, dz) => { if (o.rnd(dx, dz, 518) < 0.13) o.put(dx, o.top(dx, dz), dz, STAR); }); for (const [dx, dz] of [[2, -2], [1, -3], [0, -3], [-1, -2], [-1, -1], [0, 0], [1, 0]]) o.put(dx - 1, o.top(dx - 1, dz), dz, LAMP.pale); for (const [dx, dz] of [[3, 3], [4, 3], [3, 4], [-4, 2], [-5, 2], [-4, 3], [-4, 1]]) o.put(dx, o.top(dx, dz), dz, 'twilightforest:fluffy_cloud'); };
/** Pipes of copper under the ceiling, between two kettles. */
const pipes = (o) => { const top = o.top(1, 1); o.ring(0, Math.min(top, 5), 0, 4, 'waxed_cut_copper'); for (const [a, b] of [[3, 3], [-3, 3], [3, -3], [-3, -3]]) { o.put(a, 4, b, 'waxed_copper_grate[waterlogged=false]'); o.put(a, 3, b, LAMP.warm); } o.hang(0, 0, 4, CHANDELIER); };
/** Pots that hang at many heights. */
const planters = (o) => { for (let i = -3; i <= 3; i++) for (const s of [-1, 1]) { const long = o.r.a >= o.r.b, dx = long ? i * 2 : s * 2, dz = long ? s * 2 : i * 2, low = 4 + (i * 7 + s + 30) % 3; if (o.top(dx, dz) < low + 1) continue; o.hang(dx, dz, low + 1, (x, y, z) => LEAF[['deep', 'moon', 'violet'][(i + 9) % 3]](x, y, z) + KEEPS); o.put(dx, low, dz, i & 1 ? 'cave_vines[age=25,berries=true]' : 'hanging_roots[waterlogged=false]'); } };
/** Strings of onions and kettles over the hearth. */
const larder = (o) => { for (let i = -8; i <= 8; i++) { const long = o.r.a >= o.r.b, dx = long ? i : i % 3, dz = long ? i % 3 : i; if (i & 1 || !o.inside(dx, dz)) continue; o.hang(dx, dz, Math.max(4, o.top(dx, dz) - 1), i % 4 ? 'waxed_copper_grate[waterlogged=false]' : 'farmersdelight:onion_crate'); } };
/** A glass that looks at the sky, on three legs, near the window. */
const spyglass = (dir) => (o) => { const [a, b] = OUT[dir], [u, v] = [b, a], at = 4; o.put(a * at, 1, b * at, PART.trim); o.put(a * at, 2, b * at, 'betternether:cincinnasite_carved'); for (let k = -1; k <= 1; k++) o.put(a * (at + k), 3, b * (at + k), GOLD); o.put(a * (at - 2), 3, b * (at - 2), slab(GOLD)); o.put(a * (at + 2), 3, b * (at + 2), pane('light_blue')); for (const s of [-1, 1]) o.put(a * at + u * s, 1, b * at + v * s, slab('create:cut_calcite_bricks')); stars(dir)(o); };

// ---- walls ----

const INK = { n: 'blue', b: 'light_blue', w: 'white', y: 'yellow', o: 'orange', r: 'red', g: 'green', l: 'lime', d: 'black', p: 'purple', m: 'magenta', k: 'pink', t: 'brown', s: 'light_gray', c: 'cyan' };
/** Pictures of five by four: a moon over the sea, a morning, the castle, a tree, a ship, a rose, a cat, a mushroom. */
const PICTURES = [['nnnnn', 'nnwwn', 'nnwwn', 'cbcbc'], ['kooko', 'oyyyo', 'ooyoo', 'gglgg'], ['ndndn', 'ndddn', 'nydyn', 'ggggg'], ['bgggb', 'bgkgb', 'bbtbb', 'lltll'], ['bbwbb', 'bbwwb', 'btttb', 'ccccc'], ['ddrdd', 'drkrd', 'ddgdd', 'dgggd'], ['opppo', 'ooooo', 'ogogo', 'ookoo'], ['drrrd', 'rwrwr', 'ddwdd', 'ggwgg']];
const CREST = ['nnynn', 'nywyn', 'yw wy'.replace(' ', 'w'), 'nnynn'];

/** Runs of free wall in a room: places side by side with the same wall behind them. */
function runs(list) {
  const by = new Map(), out = [];
  for (const s of list) { const line = s.d === 'n' || s.d === 's' ? s.z : s.x, k = s.d + line; if (!by.has(k)) by.set(k, []); by.get(k).push(s); }
  for (const all of by.values()) {
    const along = (s) => s.d === 'n' || s.d === 's' ? s.x : s.z;
    all.sort((p, q) => along(p) - along(q));
    let run = [];
    for (const s of all) { if (run.length && along(s) !== along(run[run.length - 1]) + 1) { out.push(run); run = []; } run.push(s); }
    if (run.length) out.push(run);
  }
  return out;
}

/** Hangs pictures into the walls, in frames of gold; they take the places they hang over. */
function gallery(kit, r, list, whole, pictures, low = 3) {
  let n = Math.abs(r.x + r.y) % pictures.length;
  for (const run of runs(list)) for (let i = 0; i + 5 <= run.length; i += 7) {
    const pic = pictures[n++ % pictures.length], part = run.slice(i, i + 5), [ox, oz] = OUT[part[0].d];
    if (!part.every((s) => [0, 1, 2, 3, 4, 5].every((j) => whole(s.x + ox, r.y + low - 1 + j, s.z + oz)))) continue;
    for (let j = -1; j <= 4; j++) for (const [k, s] of part.entries()) kit.set(s.x + ox, r.y + low + j, s.z + oz, j < 0 || j > 3 ? GOLD : paint(INK[pic[3 - j][k]]));
    for (const s of part) s.taken = true;
  }
}

/** Pipes of gold up the wall, the longest in the middle, and keys before them. */
function organ(kit, r, list, height) {
  const run = runs(list).sort((p, q) => q.length - p.length)[0];
  if (!run || run.length < 5) return;
  const mid = (run.length - 1) / 2;
  for (const [i, s] of run.entries()) {
    const long = Math.round(Math.min(height - 2, 8) - Math.abs(i - mid) * 0.9);
    for (let j = 1; j <= Math.max(3, long); j++) if (kit.g.empty(s.x, r.y + j, s.z)) kit.set(s.x, r.y + j, s.z, j === 1 ? 'biomeswevegone:ebony_planks' : j === 2 ? PART.trim : i % 2 ? GOLD : 'waxed_cut_copper');
    s.taken = true;
  }
}

// ---- floors ----

const mosaic = (list) => (dx, dz, d, R) => d < 1.2 ? GOLD : d > R * 0.72 ? undefined : list[Math.floor((Math.atan2(dz, dx) + Math.PI) / (2 * Math.PI) * list.length) % list.length];
const world = (seed) => (dx, dz, d, R) => { const n = noise(dx + seed + 90, dz + seed + 90, 3.4, 520) - d / R * 0.16; return n > 0.56 ? 'bits_n_bobs:dripstone_tiles' : n > 0.46 ? 'bits_n_bobs:veridium_tiles' : n > 0.42 ? 'bits_n_bobs:limestone_tiles' : TILES; };
const splash = (base) => (dx, dz) => { const n = hash(dx + 70, dz + 70, 521); return n < 0.16 ? paint(RAINBOW[Math.floor(n / 0.16 * 10)]) : base; };
const circle = (dx, dz, d, R) => { const t = Math.atan2(dz, dx), r = R * 0.55; return d < 0.6 ? LAMP.blue : Math.abs(d - r) < 0.55 ? Math.abs(Math.sin(t * 4)) < 0.2 ? 'sea_lantern' : 'lapis_block' : Math.abs(d - r * 0.5) < 0.5 ? 'crying_obsidian' : d < r ? 'biomeswevegone:ebony_planks' : undefined; };
const checker = (a, b) => (dx, dz) => (dx + dz) & 1 ? a : b;
const meadow = (dx, dz, d) => noise(dx + 300, dz + 300, 3, 522) > 0.48 && d > 2 ? 'moss_block' : undefined;
const hexes = (dx, dz) => { const row = Math.round(dz / 2), u = ((dx + (row & 1) * 2 + 80) % 4 + 4) % 4; return u === 0 || dz - row * 2 && u % 2 === 1 ? 'create:polished_cut_ochrum' : 'honeycomb_block'; };
const carpet = (a, b) => (dx, dz, d, R) => d < R * 0.62 ? wool(Math.floor(d) % 2 ? a : b) : undefined;

// ---- the table ----

const pile = (...b) => () => b, seat = (s) => [`dark_oak_stairs[facing=${{ n: 'north', s: 'south', e: 'east', w: 'west' }[s.d]},half=bottom,shape=straight,waterlogged=false]`];
const cask = (s) => { const b = `barrel[facing=${{ n: 'south', s: 'north', e: 'west', w: 'east' }[s.d]},open=false]`; return [b, b]; };
const glazed = (c) => (dx, dz) => `${c}_glazed_terracotta[facing=${(dx & 1) ? (dz & 1) ? 'north' : 'west' : (dz & 1) ? 'east' : 'south'}]`;

/** A floor of short boards, two by two and crosswise, round whatever lies in its middle. */
const parquet = (dx, dz, d, R) => d < 5.5 || Math.abs(d - R * 0.55) < 0.6 ? undefined : `stripped_spruce_log[axis=${(dx >> 1) + (dz >> 1) & 1 ? 'x' : 'z'}]`;

/** By name: `hang` what hangs, `floor` and `top` what lies below and above, `wood` the boards of the floor, `line` the walls, `things` what stands along them. `beams: false` leaves the beams out. */
const SIGNS = [
  // large rooms of books: dark wood below and above would take the light of every candle
  [/^Library/, { wood: 'warm', top: () => 'spruce_planks' }], [/^Wheel archive/, { wood: 'warm', floor: parquet, top: () => 'spruce_planks' }],
  [/^Gardener/, { hang: canopy(LEAF.violet), floor: meadow, line: { low: 'mossy_stone_bricks', wall: 'create:small_calcite_bricks', post: 'stripped_spruce_log[axis=y]' } }],
  [/^Weaver/, { hang: drapes('blue', 'light_blue', 'white', 'purple'), beams: false, things: [pile('loom[facing=north]'), pile(wool('blue'), wool('light_blue'), wool('white')), pile(wool('purple'), wool('magenta')), pile(wool('yellow'), wool('orange')), seat] }],
  [/^Mapmaker/, { floor: world(7), hang: rose, beams: false, things: [pile('cartography_table'), pile('biomeswevegone:ebony_bookshelf', 'biomeswevegone:ebony_bookshelf'), pile('dark_oak_planks', CANDLES(3)), seat] }],
  [/^Lantern maker/, { hang: lamps(), beams: false, top: () => 'biomeswevegone:ebony_planks', floor: checker('bits_n_bobs:deepslate_tiles', 'biomeswevegone:ebony_planks'), things: [pile('spruce_planks', LAMP.gold), pile('spruce_planks', LAMP.green), pile('spruce_planks', LAMP.pale), pile('dark_oak_planks', CANDLES(4)), seat] }],
  ...[['West', 'w'], ['East', 'e'], ['North', 'n']].map(([name, d]) => [new RegExp(`^${name} watch`), { hang: spyglass(d), beams: false, top: () => NIGHT }]),
  [/^Healer/, { hang: herbs, beams: true, floor: (dx, dz, d, R) => d < R * 0.7 ? (dx === 0 || dz === 0) && d < 4 ? 'bits_n_bobs:veridium_tiles' : 'bits_n_bobs:calcite_tiles' : undefined, line: { low: 'bits_n_bobs:veridium_tiles', wall: 'create:small_calcite_bricks', post: 'create:cut_calcite_bricks' }, things: [pile(wool('white')), pile(PALE, 'potted_allium'), pile('water_cauldron[level=3]'), pile(wool('light_blue')), pile(PALE, 'potted_azure_bluet'), seat] }],
  [/^Painter/, { hang: prism, beams: false, floor: splash('create:polished_cut_diorite'), pictures: PICTURES, line: { low: 'white_concrete', wall: 'create:cut_calcite_bricks', post: 'stripped_spruce_log[axis=y]' }, things: RAINBOW.slice(0, 8).map((c, i) => pile(paint(c), paint(RAINBOW[(i + 4) % 10]))) }],
  [/^Beekeeper/, { hang: comb, beams: false, floor: hexes, line: { low: 'honeycomb_block', wall: 'create:cut_ochrum_bricks', post: 'stripped_spruce_log[axis=y]' }, things: [pile('honeycomb_block', 'honeycomb_block'), cask, pile('spruce_planks', CANDLES(4)), pile('hay_block[axis=y]'), seat] }],
  [/^Mill/, { hang: gear(0, 0, 5, 4, 'stripped_spruce_log[axis=y]', 'spruce_planks'), things: [pile('hay_block[axis=y]', 'hay_block[axis=x]'), cask, pile('farmersdelight:straw_bale[axis=y]'), pile('spruce_planks', CANDLES(2)), seat] }],
  [/^Potter/, { top: glazed('light_blue'), beams: false, hang: lamps([LANTERN], 0.14, 4), floor: checker('terracotta', 'white_terracotta'), line: { low: 'terracotta', wall: 'create:cut_calcite_bricks', post: 'bricks' }, things: [pile('bricks', 'flower_pot'), pile('terracotta', 'potted_fern'), pile('blue_terracotta', 'light_blue_terracotta'), pile('bricks', 'bricks'), pile('white_terracotta', 'potted_cornflower'), seat] }],
  [/^Brewer/, { hang: pipes, beams: false, floor: (dx, dz, d, R) => Math.abs(d - R * 0.55) < 0.6 ? 'waxed_cut_copper' : undefined, things: [cask, cask, pile('waxed_cut_copper', 'waxed_cut_copper', 'waxed_copper_grate[waterlogged=false]'), pile('hay_block[axis=y]'), pile('spruce_planks', CANDLES(3)), seat] }],
  [/^Toy maker/, { hang: balloons, beams: false, top: () => 'birch_planks', floor: (dx, dz, d, R) => d > R * 0.55 && d < R * 0.7 ? wool(['red', 'yellow', 'light_blue', 'lime'][(dx + dz + 80) % 4]) : undefined, things: [pile(wool('red'), wool('yellow'), wool('light_blue')), pile(wool('lime'), wool('orange')), pile('birch_planks', CANDLES(2)), pile(wool('white'), wool('magenta')), seat] }],
  [/^Dream room/, { hang: night, beams: false, top: () => NIGHT, floor: carpet('light_blue', 'white'), things: [pile(wool('blue')), pile(wool('light_blue'), 'white_carpet'), pile(wool('purple')), pile('dark_oak_planks', CANDLES(1)), pile(wool('white'))] }],
  [/^Stone cutter/, { floor: mosaic(STONES), hang: samples, beams: false, things: [...STONES.slice(0, 10).map((s, i) => pile(s, STONES[(i + 5) % 14], s)), pile('stonecutter[facing=north]')] }],
  [/^Jeweller/, { hang: geode, beams: false, top: () => 'calcite', floor: (dx, dz, d, R) => Math.abs(d - R * 0.5) < 0.6 ? 'amethyst_block' : undefined, things: [pile('amethyst_block', 'amethyst_cluster[facing=up,waterlogged=false]'), pile(PALE, 'emerald_block'), pile(PALE, 'lapis_block'), pile(PALE, 'diamond_block'), pile('dark_oak_planks', CANDLES(3)), seat] }],
  [/^Enchanter/, { hang: books, beams: false, top: () => 'biomeswevegone:ebony_planks', floor: circle, line: { low: 'biomeswevegone:ebony_planks', wall: 'create:cut_asurine_bricks', post: 'dark_oak_log[axis=y]' }, things: [pile('biomeswevegone:ebony_bookshelf', 'biomeswevegone:ebony_bookshelf', 'biomeswevegone:ebony_bookshelf'), pile('lapis_block', CANDLES(4)), pile('twilightforest:canopy_bookshelf', 'twilightforest:canopy_bookshelf'), pile('crying_obsidian', 'amethyst_cluster[facing=up,waterlogged=false]'), seat] }],
  [/^Collector/, { hang: whale, beams: false, floor: checker('biomeswevegone:ebony_planks', 'bits_n_bobs:deepslate_tiles'), things: ['emerald_block', 'bone_block[axis=y]', 'dark_prismarine', 'sculk', 'amethyst_block', 'gold_block', 'crying_obsidian', 'honeycomb_block', 'blue_ice', 'mossy_cobblestone'].map((b) => pile(PART.trim(), b)) }],
  [/^Storm watch/, { hang: coil, beams: false }],
  [/^Southwest spire/, { hang: orrery, bare: true }], [/^Southeast spire/, { hang: giant, bare: true }], [/^Northwest spire/, { hang: kites, bare: true }], [/^Northeast spire/, { hang: crystals, bare: true }],
  [/guard room$/, { hang: crown(2.5), pictures: [CREST] }], [/guard's hall$/, { hang: cloths('blue', 'yellow') }], [/bell room$/, { hang: bell, beams: false }], [/pigeon loft$/, { hang: perches, beams: false, things: [pile('hay_block[axis=y]'), pile('hay_block[axis=x]', 'hay_block[axis=y]'), pile('spruce_planks', 'potted_fern'), pile('spruce_planks', CANDLES(2)), seat] }],
  [/^Foot of the tall/, { hang: helix, bare: true }], [/^Cartographer/, { hang: globe, bare: true, floor: world(31) }], [/^Alchemist/, { hang: brews, bare: true, things: [pile('water_cauldron[level=3]'), pile('dark_oak_planks', 'lime_stained_glass'), pile('dark_oak_planks', 'purple_stained_glass'), pile('dark_oak_planks', 'orange_stained_glass'), pile('biomeswevegone:ebony_bookshelf', 'biomeswevegone:ebony_bookshelf'), pile('dark_oak_planks', CANDLES(2)), seat] }],
  [/^Clockwork/, { hang: clockwork, bare: true, things: [pile('create:brass_casing', 'create:brass_casing'), pile('create:andesite_casing'), pile('create:copper_casing', CANDLES(3)), pile('smithing_table'), seat] }], [/^Aviary/, { hang: aviary, bare: true }], [/^Guest room/, { hang: drapes('light_blue', 'white'), floor: carpet('blue', 'light_blue') }], [/^Star reader/, { hang: orrery, bare: true }],
  [/^Armoury/, { hang: cloths('blue', 'yellow'), pictures: [CREST] }], [/^Gallery of portraits/, { pictures: PICTURES }], [/^Potting hall/, { hang: planters }], [/^Music room/, { organ: true }],
  [/^Hanging turret/, { hang: heart, bare: true, floor: (dx, dz, d) => d < 1.2 ? 'sea_lantern' : d < 2.2 ? 'lapis_block' : undefined }],
  [/^Kitchen/, { hang: larder }], [/^Workshop/, { hang: (o) => { gear(-7, 0, 6, 2, GOLD, 'create:brass_block')(o); gear(-2, 1, 6, 2.6, 'waxed_cut_copper', 'waxed_copper_block')(o); gear(4, 0, 6, 2, 'create:industrial_iron_block', 'create:industrial_iron_block')(o); } }],
  [/^West chambers/, { pictures: PICTURES.slice(0, 5) }], [/^Common room/, { pictures: PICTURES.slice(3) }], [/^Bridge room/, { hang: cloths('blue', 'yellow'), pictures: PICTURES }],
];
const signOf = (r) => SIGNS.find(([re]) => re.test(r.name))?.[1];

module.exports = { signOf, Space, gallery, organ, lamps, PICTURES };
