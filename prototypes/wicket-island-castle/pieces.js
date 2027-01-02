// The showpieces and the groups of furniture that stand in single rooms: an armillary sphere, a moon over the well, tables, shelves,
// a high seat, and the green that has taken the great hall. Every piece is built of whole blocks, so that nothing has to tick.
'use strict';
const { noise, noise3, hash, hash3 } = require('./grid.js');
const { PART, stairs, slab, LAMP, GLASS } = require('./palette.js');
const { RAIL, OUT, BACK, ALL } = require('./kit.js');
const { LEAF } = require('./green.js');

const GOLD = 'betternether:cincinnasite_block', LB = 'createdeco:long_blue_bricks', BLUE = 'create:polished_cut_asurine', CHAIN = 'chain[axis=y,waterlogged=false]';
const KEEPS = '[distance=1,persistent=true,waterlogged=false]', CHANDELIER = 'betterend:gold_chandelier[facing=down]';
const CANDLES = (n = 3) => `suppsquared:gold_candle_holder[face=floor,facing=north,candles=${n},lit=true,waterlogged=false]`;
const FENCE = (w) => `${w}_fence[north=false,south=false,east=false,west=false,waterlogged=false]`;
const WOOD = (w, top) => `${w}_slab[type=${top ? 'top' : 'bottom'},waterlogged=false]`;
const SEAT = (w, back) => `${w}_stairs[facing=${{ n: 'north', s: 'south', e: 'east', w: 'west' }[back]},half=bottom,shape=straight,waterlogged=false]`;
const free = (kit, x, y, z) => kit.g.empty(x, y, z) && !kit.isLane(x, y, z);

/** Three rings round a small moon, on a foot of stone: the instrument of the observatory. */
function armillary(kit, x, y, z, r) {
  const cy = y + 2 + Math.ceil(r), n = Math.ceil(r), rings = [[[0, 0, 1], GOLD], [[0.55, 0.78, 0.3], BLUE], [[0.9, -0.42, 0.1], PART.pale]];
  kit.disc(x, z, 2.3, y, BLUE);
  for (const d of ALL) kit.set(x + OUT[d][0], y + 1, z + OUT[d][1], stairs(LB, BACK[d]));
  for (let j = 1; j < 3; j++) kit.set(x, y + j, z, PART.trim);
  for (let b = -n; b <= n; b++) for (let c = -n; c <= n; c++) for (let a = -n; a <= n; a++) {
    const d = Math.hypot(a, b, c);
    if (Math.abs(d - r) > 0.52) continue;
    const ring = rings.find(([m]) => Math.abs(a * m[0] + b * m[1] + c * m[2]) / Math.hypot(...m) < 0.56);
    if (ring && kit.g.empty(x + a, cy + b, z + c)) kit.set(x + a, cy + b, z + c, ring[1]);
  }
  kit.set(x, cy, z, LAMP.pale);
  for (const d of ALL) kit.set(x + OUT[d][0], cy, z + OUT[d][1], slab('create:cut_calcite_bricks'));
}

/** A crescent of light, hung on chains; it stands in the plane across z. */
function crescent(kit, x, y, z, r, top, { lamp = LAMP.pale, rim = PART.pale } = {}) {
  for (let b = -r; b <= r; b++) for (let a = -r; a <= r; a++) {
    const d = Math.hypot(a, b), e = Math.hypot(a - r * 0.42, b - r * 0.3);
    if (d > r + 0.3 || e < r * 0.78) continue;
    kit.set(x + a, y + b, z, d > r - 0.8 || (a + b) & 1 ? rim : lamp);
  }
  for (const a of [-r + 1, 0]) for (let j = 1; y + j < top; j++) if (kit.g.empty(x + a, y + j, z)) kit.set(x + a, y + j, z, CHAIN);
}

/** A table with seats on both sides; `axis` is the way it runs. */
function table(kit, x, y, z, long, axis = 'x', w = 'dark_oak', { seats = true, light = 3 } = {}) {
  const put = (a, b, j, what) => { const X = axis === 'x' ? x + a : x + b, Z = axis === 'x' ? z + b : z + a; if (free(kit, X, y + j, Z)) kit.set(X, y + j, Z, what); };
  for (let a = 0; a < long; a++) {
    put(a, 0, 1, a === 0 || a === long - 1 ? FENCE(w) : WOOD(w, true));
    if (a === 0 || a === long - 1) put(a, 0, 1, WOOD(w, true));
    if (light && a % 3 === (long > 2 ? 1 : 0)) put(a, 0, 2, CANDLES(light));
    if (seats) for (const s of [-1, 1]) put(a, s, 1, SEAT(w, axis === 'x' ? s < 0 ? 'n' : 's' : s < 0 ? 'w' : 'e'));
  }
}

/** A row of shelves that stands free, with a light on its end. */
function shelves(kit, x, y, z, long, axis, high = 3) {
  const books = ['biomeswevegone:ebony_bookshelf', 'twilightforest:canopy_bookshelf', 'bookshelf'];
  for (let a = 0; a < long; a++) {
    const X = axis === 'x' ? x + a : x, Z = axis === 'x' ? z : z + a;
    if (![1, 2, 3].every((j) => free(kit, X, y + j, Z))) continue;
    for (let j = 1; j <= high; j++) kit.set(X, y + j, Z, a === 0 || a === long - 1 ? 'dark_oak_log[axis=y]' : books[Math.floor(hash3(X, j, Z, 350) * 3)]);
    kit.set(X, y + high + 1, Z, a === 0 || a === long - 1 ? CANDLES(3) : WOOD('dark_oak'));
  }
}

/** A raised floor with a high seat under a canopy; `dir` is the way the seat looks. */
function throne(kit, x, y, z, dir) {
  const [ox, oz] = OUT[dir], side = [oz, ox];
  for (let a = -3; a <= 3; a++) for (let d = 0; d <= 3; d++) {
    const X = x + ox * d + side[0] * a, Z = z + oz * d + side[1] * a;
    if (kit.g.empty(X, y + 1, Z) && !kit.isLane(X, y + 1, Z)) kit.set(X, y + 1, Z, d === 3 || Math.abs(a) === 3 ? slab('create:cut_calcite_bricks') : BLUE);
  }
  for (let j = 2; j <= 6; j++) for (const a of [-1, 0, 1]) kit.set(x + side[0] * a, y + j, z + side[1] * a, j === 6 ? GOLD : a ? PART.trim : 'blue_wool');
  kit.set(x + ox, y + 2, z + oz, stairs('create:cut_calcite_bricks', BACK[dir]));
  for (const a of [-1, 1]) { kit.set(x + ox + side[0] * a, y + 2, z + oz + side[1] * a, PART.trim); kit.set(x + ox + side[0] * a, y + 3, z + oz + side[1] * a, CANDLES(4)); }
}

/** A moon and stars laid into a wall that looks to `dir`; (x, y, z) is its middle in the wall's face. */
function relief(kit, x, y, z, dir, r) {
  const side = [OUT[dir][1], OUT[dir][0]];
  for (let b = -r - 2; b <= r + 2; b++) for (let a = -r - 2; a <= r + 2; a++) {
    const d = Math.hypot(a, b), e = Math.hypot(a - r * 0.42, b - r * 0.3), X = x + side[0] * a, Z = z + side[1] * a;
    if (d > r + 2.3 || kit.g.empty(X, y + b, Z) || kit.g.empty(X - OUT[dir][0], y + b, Z - OUT[dir][1])) continue;
    kit.set(X, y + b, Z, d > r + 1.4 ? GOLD : d > r + 0.3 ? PART.trim : e < r * 0.78 ? (hash(a + 40, b + 40, 351) < 0.1 ? LAMP.pale : BLUE) : (a + b) & 1 ? PART.pale : LAMP.pale);
  }
}

/** A bed of earth in a pale kerb, with leaves and flowers. */
function bed(kit, x, y, z, seed = 0, leaf) {
  const h = hash(x, z, 352 + seed), set = leaf || (h < 0.4 ? LEAF.moon : h < 0.75 ? LEAF.deep : LEAF.violet);
  kit.set(x, y + 1, z, PART.pale);
  kit.set(x, y + 2, z, set(x, y + 2, z) + KEEPS);
  if (h * 10 % 1 > 0.55) kit.set(x, y + 3, z, set(x, y + 3, z) + KEEPS);
}

/** Strands that hang from (x, y, z): moss, or berries that glow. */
function strand(kit, x, y, z, long, glow) {
  for (let j = 0; j < long; j++) if (!kit.g.empty(x, y - j, z)) { long = j; break; }
  for (let j = 0; j < long; j++) {
    const end = j === long - 1, lit = hash3(x, j, z, 353) < 0.45;
    kit.set(x, y - j, z, glow ? end ? `cave_vines[age=25,berries=${lit}]` : `cave_vines_plant[berries=${lit}]` : `biomesoplenty:spanish_moss${end ? '[age=25]' : '_plant'}`);
  }
}

/**
 * Ivy that has come in: in the box it covers walls in patches, thicker towards the floor and under ledges, never over light.
 * `much` is its share of the walls.
 */
function indoorIvy(kit, [x0, y0, z0, x1, y1, z1], much, { clear = () => false, seed = 360, leaves = 0.35 } = {}) {
  const stone = (x, y, z) => /brick|stone|deepslate|andesite|calcite|asurine|chalk/.test(kit.g.get(x, y, z)) && !/_slab|_stairs|_wall\[/.test(kit.g.get(x, y, z)), light = (x, y, z) => /glass|froglight|shroomlight|candle|chandelier/.test(kit.g.get(x, y, z)), puts = [];
  for (let y = y0; y <= y1; y++) for (let z = z0; z <= z1; z++) for (let x = x0; x <= x1; x++) {
    if (!kit.g.empty(x, y, z) || clear(x, y, z)) continue;
    const d = ALL.find((s) => stone(x + OUT[s][0], y, z + OUT[s][1]));
    if (!d) continue;
    const n = noise3(x, y * 0.5, z, 5, seed) + (hash3(x, y, z, seed + 1) - 0.5) * 0.12;
    if (n > much || ALL.some((s) => light(x + OUT[s][0], y, z + OUT[s][1])) || light(x, y + 1, z) || light(x, y - 1, z)) continue;
    puts.push([x, y, z, d, n < much * leaves]);
  }
  for (const [x, y, z, d, thick] of puts) kit.set(x, y, z, thick && !kit.isLane(x, y, z) ? LEAF.deep(x, y, z) + KEEPS : `vine[north=${d === 'n'},south=${d === 's'},east=${d === 'e'},west=${d === 'w'},up=false]`);
}

/** Moss with flowers and ferns on the floor of a box, where the noise says so and nobody has to walk. */
function meadow(kit, [x0, z0, x1, z1], y, much, seed = 370, only = () => true) {
  for (let z = z0; z <= z1; z++) for (let x = x0; x <= x1; x++) {
    if (!kit.g.empty(x, y + 1, z) || kit.g.empty(x, y, z) || !only(x, z) || /slab|stairs|glass|water/.test(kit.g.get(x, y, z)) || noise(x + 200, z + 200, 4, seed) > much) continue;
    kit.set(x, y, z, 'moss_block');
    const h = hash(x + 200, z + 200, seed + 1);
    if (h < 0.5 && free(kit, x, y + 1, z)) kit.set(x, y + 1, z, h < 0.14 ? 'fern' : h < 0.24 ? 'moss_carpet' : h < 0.3 ? 'blue_orchid' : h < 0.35 ? 'allium' : h < 0.4 ? 'azure_bluet' : h < 0.44 ? 'flowering_azalea' : 'short_grass');
  }
}

/** A column of blue glass full of moonlight, in the eye of a winding stair: it fills the well, so that nobody falls into it. */
function newel(kit, x, z, y0, y1) {
  for (let y = y0; y <= y1; y++) for (let b = -2; b <= 2; b++) for (let a = -2; a <= 2; a++) {
    const d = Math.hypot(a, b), band = (y - y0) % 8 === 0;
    if (d > 2.3 || !free(kit, x + a, y, z + b)) continue;
    kit.set(x + a, y, z + b, d < 0.5 ? band ? PART.trim : (y - y0) % 4 === 2 ? LAMP.pale : CHAIN : band ? d > 1.2 ? GOLD : PART.trim : d > 1.2 && a * b ? PART.trim : d > 1.2 ? GLASS.blue : 'air');
  }
}

/** A balustrade along every brink of a floor at the height y: wherever the next step would be a long fall. */
function brink(kit, [x0, z0, x1, z1], y, deep = 8) {
  const open = (x, z) => { for (let j = 2; j > -deep; j--) if (!kit.g.empty(x, y + j, z)) return false; return true; };
  const rim = [];
  for (let z = z0; z <= z1; z++) for (let x = x0; x <= x1; x++) if (!kit.g.empty(x, y, z) && free(kit, x, y + 1, z) && kit.g.empty(x, y + 2, z) && ALL.some((d) => open(x + OUT[d][0], z + OUT[d][1]))) rim.push([x, z]);
  for (const [x, z] of rim) kit.set(x, y + 1, z, RAIL);
  return rim.length;
}

module.exports = { newel, brink, armillary, crescent, table, shelves, throne, relief, bed, strand, indoorIvy, meadow, free, RAIL, CHANDELIER };
