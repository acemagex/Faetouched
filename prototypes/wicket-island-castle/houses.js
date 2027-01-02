// The two small buildings away from the castle that are worth the walk: an old mill at the stream in the south-west, and a broken
// rotunda on the crag in the south-east, whose stair leads down into a cave of crystals behind the waterfall.
'use strict';
const { noise, noise3, hash, hash3 } = require('./grid.js');
const { PART, stairs, slab, LAMP, patches } = require('./palette.js');
const { OUT, ALL } = require('./kit.js');
const { LEAF } = require('./green.js');
const { free, table, shelves } = require('./pieces.js');
const { level, place, key } = require('./grounds.js');

const KEEPS = '[distance=1,persistent=true,waterlogged=false]', CHAIN = 'chain[axis=y,waterlogged=false]', HUNG = 'lantern[hanging=true,waterlogged=false]';
const FENCE = (w) => `${w}_fence[north=false,south=false,east=false,west=false,waterlogged=false]`;
/** The mill: its box, the floor one enters on, the loft's floor, and the line of its eaves. */
const MILL = { x0: -80, x1: -70, z0: 58, z1: 66, y: 96, loft: 102, eaves: 107 };
/** The rotunda's middle and floor, and the cave's. */
const ROTUNDA = { x: 111, z: 29, y: 114 }, CAVE = { x: 100, z: 41, y: 95 };

/** Level ground for both, before any way is laid. */
function sites(kit) {
  level(kit, -73, 59, 8, MILL.y, undefined, 5);
  level(kit, ROTUNDA.x, ROTUNDA.z, 6, ROTUNDA.y, undefined, 3);
}

/** A wall of old stone with more moss the lower it is. */
const OLD = (x, y, z) => noise3(x + 300, y, z + 300, 3, 481) + (MILL.loft - y) * 0.035 > 0.62 ? PART.moss(x, y, z) : PART.main(x, y, z);
const PANEL = patches([['regions_unexplored:chalk_bricks', 3], ['create:cut_calcite_bricks', 3], ['mossy_stone_bricks', 1.6], ['createdeco:long_blue_bricks', 1]], 482, 3);
const THATCH = (x, y, z) => noise3(x + 300, y, z + 300, 3.5, 483) > 0.63 ? 'moss_block' : 'biomeswevegone:cattail_thatch';

function mill(kit) {
  const { x0, x1, z0, z1, y, loft, eaves } = MILL, post = 'dark_oak_log[axis=y]';
  for (let x = x0; x <= x1; x++) for (let z = z0; z <= z1; z++) {
    const side = x === x0 || x === x1 || z === z0 || z === z1, corner = (x === x0 || x === x1) && (z === z0 || z === z1), stud = side && ((x - x0) % 5 === 0 && (z === z0 || z === z1) || (z - z0) % 4 === 0 && (x === x0 || x === x1));
    for (let j = y - 10; j < y; j++) if (kit.g.empty(x, j, z) || side) kit.set(x, j, z, PART.foot);
    kit.set(x, y, z, hash(x, z, 484) < 0.25 ? 'mossy_stone_bricks' : (x + z) & 1 ? 'create:polished_cut_andesite' : 'stone_bricks');
    for (let j = y + 1; j < loft; j++) kit.set(x, j, z, corner ? post : side ? OLD : 'air');
    kit.set(x, loft, z, side ? 'stripped_dark_oak_log[axis=' + (z === z0 || z === z1 ? 'x' : 'z') + ']' : 'spruce_planks');
    for (let j = loft + 1; j < eaves; j++) kit.set(x, j, z, side ? stud ? 'stripped_dark_oak_log[axis=y]' : PANEL : 'air');
  }
  const top = kit.gable(x0, z0, x1, z1, eaves, { axis: 'x', steep: 1.3, over: 1, wall: PANEL, b: THATCH, ridge: false });
  for (let x = x0 - 1; x <= x1 + 1; x++) kit.set(x, top + 1, 62, hash(x, 3, 485) < 0.3 ? LEAF.deep(x, top, 62) + KEEPS : slab('mossy_cobblestone'));
  kit.stair({ x: x0 + 2, z: z0 + 1, dir: 'e', wide: 2, y0: y, y1: loft, of: 'spruce_planks', fill: false });
  for (let x = x0 + 2; x <= x0 + 6; x++) if (kit.g.empty(x, loft + 1, z0 + 3)) kit.set(x, loft + 1, z0 + 3, FENCE('spruce'));
  kit.arch({ x: x1, z: 62, y: y + 1, dir: 'e', wide: 3, high: 4, deep: 1, frame: 'dark_oak_log[axis=y]', of: 'dark_oak_planks' });
  for (let x = x1 - 1; x <= x1 + 4; x++) for (const z of [61, 62, 63]) kit.keep(x, y + 1, z, 3);
  const w = { deep: 2, frame: 'dark_oak_planks', sill: 'dark_oak_planks', name: 'mill' };
  for (const x of [-77, -73]) kit.window({ ...w, x, z: z1, y: y + 2, dir: 's', wide: 1, high: 3 });
  for (const x of [-78, -75, -72]) kit.window({ ...w, x, z: z1, y: loft + 1, dir: 's', wide: 1, high: 3 });
  for (const [x, dir] of [[x0, 'w'], [x1, 'e']]) kit.window({ ...w, x, z: 62, y: loft + 2, dir, wide: 3, high: 4 });
  // the hearth and its chimney, out of which a small tree grows
  for (let j = y + 1; j <= top + 3; j++) for (const a of [0, 1]) for (const b of [0, 1]) kit.set(x1 - 1 - a, j, z0 + b, OLD);
  kit.set(x1 - 2, y + 1, z0 + 2, 'campfire[facing=south,lit=true,signal_fire=false,waterlogged=false]');
  for (const [a, b, c] of [[0, 4, 0], [1, 4, 0], [0, 4, 1], [1, 5, 1], [0, 5, 0], [-1, 4, 0], [2, 4, 1], [0, 3, -1]]) kit.add(x1 - 2 + a, top + b, z0 + c, LEAF.moon(a, b, c) + KEEPS);
  // the stones, their shaft up to the loft, sacks
  for (const [a, b] of [[0, 0], [1, 0], [-1, 0], [0, 1], [0, -1]]) { kit.set(-76 + a, y + 1, 64 + b, 'smooth_stone'); kit.set(-76 + a, y + 2, 64 + b, a || b ? 'smooth_stone_slab[type=bottom,waterlogged=false]' : 'stripped_dark_oak_log[axis=y]'); }
  for (let j = y + 3; j < loft; j++) kit.set(-76, j, 64, 'stripped_dark_oak_log[axis=y]');
  for (const [x, j, z, b] of [[-79, 1, 65, 'hay_block[axis=y]'], [-79, 1, 64, 'hay_block[axis=x]'], [-79, 2, 65, 'hay_block[axis=z]'], [-79, 1, 63, 'farmersdelight:rice_bale'], [-72, 1, 65, 'spruce_planks'], [-71, 1, 65, 'spruce_planks'], [-71, 2, 65, 'farmersdelight:straw_bale'], [-73, 1, 65, 'farmersdelight:straw_bale']]) if (free(kit, x, y + j, z)) kit.set(x, y + j, z, b);
  kit.set(-74, loft - 1, 62, HUNG);
  table(kit, -75, loft, 64, 3, 'x', 'spruce');
  shelves(kit, -79, loft, 61, 2, 'z', 2);
  for (const [x, z, b] of [[-79, 64, 'blue_wool'], [-79, 65, 'light_blue_wool'], [-72, 65, 'hay_block[axis=y]']]) if (free(kit, x, loft + 1, z)) kit.set(x, loft + 1, z, b);
  for (let z = 61; z <= 64; z++) for (let x = -78; x <= -76; x++) if (free(kit, x, loft + 1, z)) kit.set(x, loft + 1, z, 'blue_carpet');
  for (const x of [-77, -73]) { kit.set(x, eaves + 3, 62, CHAIN); kit.set(x, eaves + 2, 62, HUNG); kit.set(x, eaves + 4, 62, CHAIN); kit.set(x, eaves + 5, 62, 'dark_oak_planks'); }
  wheel(kit, WHEEL);
  place(kit, 'Old mill', 'a miller, a baker; whatever turns and grinds', -74, 62, 3, y);
  place(kit, 'Mill loft', 'a small home under the thatch', -75, 62, 3, loft);
}

const WHEEL = { x: -75, y: 94, z: 67, r: 5 };

/** The water wheel in its race: two round rims with four spokes each, and eight boards between them, one of which is gone. */
function wheel(kit, { x: cx, y: cy, z: z0, r }) {
  for (let x = cx - 7; x <= cx + 7; x++) for (let z = z0; z <= z0 + 2; z++) {
    const l = kit.tops.get(key(x, z));
    for (let y = 90; y <= cy + 7; y++) kit.g.set(x, y, z, 'air');
    for (let y = 87; y <= 89; y++) kit.g.set(x, y, z, 'water[level=0]');
    if (l) Object.assign(l, { top: 86, wet: 89 });
  }
  // every block as four quarters, and a stair or a slab where the rim cuts through it: so it is round
  const inRim = (a, b, u, v) => Math.abs(Math.hypot(a + u / 4, b + v / 4) - r) < 0.56;
  const wood = (of, tl, tr, bl, br) => {
    const n = tl + tr + bl + br;
    if (n === 4 || n === 2 && tl === bl || n === 2 && tl === br) return of;
    if (n === 3) return stairs(of, tl && bl ? 'w' : 'e', tl && tr);
    return n === 2 ? slab(of, !!tl) : undefined;
  };
  const put = (a, b, z, what) => { if (what) kit.g.set(cx + a, cy + b, z, cy + b <= 89 ? what.replace('waterlogged=false', 'waterlogged=true') : what); };
  for (let b = -6; b <= 6; b++) for (let a = -6; a <= 6; a++) {
    const d = Math.hypot(a, b), slant = Math.abs(a) === Math.abs(b), turn = Math.round(Math.atan2(b, a) * 4 / Math.PI);
    if (d < 1.1) { for (let z = z0 - 1; z <= z0 + 3; z++) if (!d || z >= z0 && z <= z0 + 2) put(a, b, z, 'dark_oak_log[axis=z]'); continue; }
    const rim = wood('spruce_planks', inRim(a, b, -1, 1), inRim(a, b, 1, 1), inRim(a, b, -1, -1), inRim(a, b, 1, -1));
    const spoke = d < r - 0.4 && (!a || !b) ? 'stripped_spruce_log[axis=' + (b ? 'y' : 'x') + ']' : d < r - 0.4 && slant ? stairs('spruce_planks', a > 0 ? 'e' : 'w', b < 0) : undefined;
    for (const z of [z0, z0 + 2]) put(a, b, z, rim || spoke);
    if (d > r - 1.6 && d < r + 1.1 && (!a || !b || slant) && turn !== 1) put(a, b, z0 + 1, !b ? slab('dark_oak_planks', true) : 'dark_oak_planks');
  }
  // what carries the axle on the water's side
  for (let y = 86; y < cy; y++) kit.g.set(cx, y, z0 + 3, y > 89 ? FENCE('dark_oak') : 'dark_oak_log[axis=y]');
}

function rotunda(kit) {
  const { x: X, z: Z, y } = ROTUNDA, r = 5;
  kit.round(X, Z, 6, (x, z, dx, dz, edge) => {
    for (let j = y - 2; j < y; j++) kit.set(x, j, z, PART.foot);
    const d = Math.hypot(dx, dz);
    kit.set(x, y, z, edge ? hash(x, z, 487) < 0.3 ? 'moss_block' : PART.trim : Math.round(d) === 4 ? 'create:polished_cut_asurine' : hash(x, z, 488) < 0.22 ? 'mossy_stone_bricks' : (x + z) & 1 ? 'create:polished_cut_calcite' : 'create:polished_cut_andesite');
    for (let j = 1; j < 7; j++) kit.set(x, y + j, z, 'air');
  });
  const gone = (dx, j, dz) => dx * 0.62 - dz * 0.5 + j * 0.34 + (noise3(dx + 300, j, dz + 300, 2.4, 489) - 0.5) * 4.6 > 2.5;
  for (let i = 0; i < 8; i++) {
    const t = (i + 0.5) * Math.PI / 4, dx = Math.round(Math.cos(t) * r), dz = Math.round(Math.sin(t) * r), high = gone(dx, 5, dz) ? 2 + Math.floor(3 * hash(i, 4, 490)) : 6;
    for (let j = 1; j <= high; j++) kit.set(X + dx, y + j, Z + dz, j === 1 || j === 6 ? PART.trim : PART.pale);
  }
  kit.round(X, Z, r, (x, z, dx, dz) => {
    const d = Math.hypot(dx, dz);
    if (d > r - 1 && !gone(dx, 6, dz)) { kit.set(x, y + 7, z, PART.trim); if (d > r - 0.4) kit.set(x, y + 8, z, slab('create:cut_calcite_bricks')); }
    for (let j = 0; j <= 6; j++) {
      const e = Math.hypot(dx, j * 0.95, dz);
      if (e > r - 0.55 && e <= r + 0.4 && !gone(dx, 7 + j, dz)) kit.set(x, y + 8 + j, z, hash3(x, j, z, 491) < 0.12 ? LEAF.deep(x, j, z) + KEEPS : j === 2 ? 'create:cut_asurine_bricks' : PART.pale);
    }
  });
  // a moon of its own, which nobody hung up
  for (const [a, b, c] of [[0, 0, 0], [1, 0, 0], [-1, 0, 0], [0, 1, 0], [0, -1, 0], [0, 0, 1], [0, 0, -1]]) kit.set(X + a, y + 7 + b, Z + c, LAMP.pale);
  kit.spiral({ x: X, z: Z, rin: 0.5, rout: 2, core: PART.pale, stops: [{ y: CAVE.y, at: 135, flat: 40 }, { y, at: 270, flat: 40 }] });
  // blocks of the fallen half lie about
  for (const [a, c] of [[5, -4], [6, -2], [7, -3], [4, -6], [6, 1]]) if (free(kit, X + a, y + 1, Z + c) && !kit.g.empty(X + a, y, Z + c)) kit.set(X + a, y + 1, Z + c, a & 1 ? PART.pale : slab('create:cut_calcite_bricks'));
  place(kit, 'Rotunda', 'a small moon under a broken dome: oaths, songs, duels; its stair goes down', X, Z - 4, 2, y);
}

/** The cave behind the fall: one comes to it along the rock or down the rotunda's stair. */
function cave(kit) {
  const { x: X, z: Z, y } = CAVE, wet = (x, j, z) => /water/.test(kit.g.get(x, j, z));
  for (let z = Z - 7; z <= Z + 7; z++) for (let x = X - 8; x <= X + 8; x++) for (let j = 1; j <= 9; j++) {
    const d = Math.hypot((x - X) / 7.2, (z - Z) / 6, Math.max(0, j - 3) / 5.6) + (noise3(x + 300, j, z + 300, 4, 492) - 0.5) * 0.36;
    if (d >= 1 || wet(x, y + j, z)) continue;
    kit.set(x, y + j, z, 'air');
    if (j === 1) kit.set(x, y, z, hash(x, z, 493) < 0.4 ? 'moss_block' : hash(x, z, 494) < 0.25 ? 'biomesoplenty:glowing_moss_block' : PART.rock);
  }
  // the window: a hole whose glass is the fall
  for (let i = 0; i <= 16; i++) {
    const x = X - 3.5 - i * 0.16, z = Z + 3.5 + i * 0.22;
    for (let j = 1; j <= 6; j++) for (let b = -2; b <= 2; b++) for (let a = -2; a <= 2; a++) if (Math.hypot(a, b) < (j > 4 ? 1.4 : 2.1)) { const p = [Math.round(x + a), y + j, Math.round(z + b)]; if (!wet(...p)) kit.set(...p, 'air'); }
  }
  const floor = (x, j, z) => hash(x, z, 495) < 0.4 ? 'moss_block' : PART.rock(x, j, z);
  kit.way(84, 49, 94, 41, y, { wide: 3, high: 4, floor });
  kit.way(94, 41, X, Z, y, { wide: 3, high: 4, floor });
  kit.way(X, Z, 110, 30, y, { wide: 3, high: 4, floor });
  // crystals out of the walls, and light in their roots
  for (const [a, b, long, lean] of [[-4, -5, 5, 1], [1, -6, 4, -1], [6, 3, 5, -1], [3, 5, 4, -1], [-6, -2, 3, 1]]) for (let j = 1; j <= long; j++) for (const [p, q] of j < long - 1 ? [[0, 0], [1, 0], [0, 1]] : [[0, 0]]) {
    const x = X + a + p + Math.round(j * 0.35 * lean), z = Z + b + q;
    if (!kit.isLane(x, y + j, z)) kit.set(x, y + j, z, j === 1 || hash3(a, j, b, 496) < 0.2 ? LAMP.pale : hash(a, b, 497) < 0.4 ? 'blue_ice' : 'amethyst_block');
  }
  for (let z = Z - 7; z <= Z + 7; z++) for (let x = X - 8; x <= X + 8; x++) {
    if (free(kit, x, y + 1, z) && !kit.g.empty(x, y, z) && hash(x, z, 498) < 0.16) kit.set(x, y + 1, z, hash(x, z, 499) < 0.5 ? 'amethyst_cluster[facing=up,waterlogged=false]' : 'biomesoplenty:glowshroom');
    let j = 9;
    while (j > 3 && !kit.g.empty(x, y + j, z)) j--;
    if (j > 4 && !kit.g.empty(x, y + j + 1, z) && hash(x, z, 500) < 0.14) for (let k = 0; k < 1 + 3 * hash(x, z, 501); k++) if (kit.g.empty(x, y + j - k, z) && !kit.isLane(x, y + j - k, z)) kit.set(x, y + j - k, z, k ? 'hanging_roots[waterlogged=false]' : LEAF.moon(x, j, z) + KEEPS);
  }
  place(kit, 'Cave behind the fall', 'crystals, and the world through falling water; a treasure, a secret trader', X, Z, 4, y);
}

/** Green that has taken walls, roofs and wheel. */
function green(kit) {
  const { x0, x1, z0, z1, y, eaves } = MILL;
  for (let j = y + 1; j <= eaves + 7; j++) for (let z = z0 - 2; z <= z1 + 1; z++) for (let x = x0 - 2; x <= x1 + 2; x++) {
    if (!kit.g.empty(x, j, z) || kit.isInner(x, j, z) || kit.isLane(x, j, z) || z > z1 + 1 || z >= WHEEL.z && Math.hypot(x - WHEEL.x, j - WHEEL.y) < WHEEL.r + 1.5) continue;
    const d = ALL.find((s) => !kit.g.empty(x - OUT[s][0], j, z - OUT[s][1]) && !/leaves|vine|water|glass|froglight|shroomlight/.test(kit.g.get(x - OUT[s][0], j, z - OUT[s][1])));
    if (d && noise3(x + 300, j * 0.6, z + 300, 4, 502) > 0.6) kit.set(x, j, z, LEAF.deep(x, j, z) + KEEPS);
  }
  const { x: X, z: Z, y: Y } = ROTUNDA;
  for (let j = 1; j <= 8; j++) for (let b = -7; b <= 7; b++) for (let a = -7; a <= 7; a++) {
    if (Math.hypot(a, b) < 4.6 || !kit.g.empty(X + a, Y + j, Z + b) || kit.isLane(X + a, Y + j, Z + b)) continue;
    if (ALL.some((s) => /brick|calcite|chalk/.test(kit.g.get(X + a - OUT[s][0], Y + j, Z + b - OUT[s][1]))) && noise(a * 2 + 300, b * 2 + j + 300, 3, 503) > 0.58) kit.set(X + a, Y + j, Z + b, LEAF.moon(a, j, b) + KEEPS);
  }
}

function houses(kit) {
  cave(kit);
  rotunda(kit);
  mill(kit);
  green(kit);
}

module.exports = { sites, houses };
