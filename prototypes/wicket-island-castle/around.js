// Where one can go outside the walls: a way round the whole castle, ways down to the lake, along the streams, up the crag and out on
// the headlands, bridges to three small islands, and what each of them leads to.
'use strict';
const { noise, hash, hash3 } = require('./grid.js');
const { PART, stairs, slab, LAMP } = require('./palette.js');
const { RAIL, OUT, ALL } = require('./kit.js');
const { LEAF } = require('./green.js');
const { tree, FORE, POOLS, LAKE } = require('./land.js');
const { bed, free } = require('./pieces.js');
const { trail, level, lamp, topAt, place, bench, key, PATH } = require('./grounds.js');

const G = 100, LB = 'createdeco:long_blue_bricks', KEEPS = '[distance=1,persistent=true,waterlogged=false]', CHAIN = 'chain[axis=y,waterlogged=false]';
const LANTERN = (hanging) => `lantern[hanging=${hanging},waterlogged=false]`, FENCE = (w) => `${w}_fence[north=false,south=false,east=false,west=false,waterlogged=false]`;
const pool = (name) => POOLS.find((p) => p.name === name);

function ways(kit) {
  // round the castle, close to its walls
  trail(kit, [[0, 53], [-24, 52], [-44, 52], [-56, 53.5], [-66, 54.5], [-76, 51], [-81, 43], [-81, 33], [-79, 23], [-77, 10], [-77, -6], [-77, -20], [-78, -36], [-80, -52], [-84, -68], [-82, -84], [-73, -93], [-58, -94], [-40, -92], [-20, -91], [0, -91], [22, -92], [44, -94], [62, -95],
    [76, -93], [85, -84], [83, -68], [79, -50], [77.5, -36], [77.5, -18], [79, -4], [78, 10], [77, 24], [77, 38], [75, 50], [65, 54.5], [55, 53.5], [44, 52], [24, 52]], { loop: true, wide: 3.4 });
  // down to the lake in the west, and round it: over the two streams and, high enough for a boat, over the water that leaves
  trail(kit, [[-25, 52], [-34, 54], [-45, 57], [-55, 61], [-58, 67], [-51, 72], [-42, 71], [-34, 67], [-27, 65.5]], { wide: 2.8, y0: G, y1: LAKE.y });
  trail(kit, [[75, 50], [74, 57], [72, 64], [68, 71], [60, 76], [50, 77], [40, 76.5], [31, 78], [22, 81], [13, 81], [3, 80.5], [-7, 81.5], [-18, 82], [-29, 80], [-33, 74], [-36, 69]], { wide: 2.8, y0: G, arches: [[3, 80.5, 3.6, LAKE.y + 3]] });
  // past the mill, over its stream, and round the meadows of the south-west
  trail(kit, [[-69, 54], [-66, 59], [-65.5, 65], [-67, 71], [-71, 77], [-80, 80], [-90, 81], [-99, 76], [-104, 67], [-106, 55], [-104, 42], [-102, 30], [-100, 18], [-92, 11], [-84, 7], [-78, 5]], { wide: 2.8, y0: G, y1: G });
  trail(kit, [[-67.5, 72], [-63, 75], [-57, 74], [-53, 71]], { wide: 2.6, lamps: 0 });
  trail(kit, [[-65.5, 62], [-69, 62]], { wide: 2.8, lamps: 0, y1: 96, steep: 0.5 });
  // up the crag from behind, and into it from the front
  trail(kit, [[79, -2], [87, 3], [96, 8], [105, 12], [111, 18], [111, 24]], { wide: 2.8, y0: G, y1: 114 });
  trail(kit, [[77, 32], [78.5, 39], [80.5, 45], [84, 49]], { wide: 2.8, y0: G, y1: 95, lamps: 0 });
  // the cape in the south-east
  trail(kit, [[68, 71], [71, 79], [76, 86], [78, 91]], { wide: 2.6 });
  // the wild north
  trail(kit, [[12, -91], [18, -99], [23, -108], [24, -113]], { wide: 2.6, lamps: 9 });
  trail(kit, [[-8, -91], [-7, -99], [-13, -106], [-22, -110], [-31, -111], [-37, -108]], { wide: 2.6, lamps: 9, y1: Math.round(topAt(kit, -38, -108)) });
  trail(kit, [[-86, -74], [-96, -74], [-106, -68], [-110, -57]], { wide: 2.6, lamps: 9, y1: Math.round(topAt(kit, -110, -56)) });
}

/** The places along the ways. */
function places(kit) {
  forecourt(kit);
  // a bench where the land ends, with the whole castle behind the lake
  {
    const x = 78, z = 91, y = topAt(kit, x, z);
    level(kit, x, z, 2.6, y, PATH, 2);
    bench(kit, x - 1, y, z + 2, 's');
    lamp(kit, x - 3, y, z);
    place(kit, 'Cape', 'the edge of everything: clouds below, the falls to the left', x, z, 2, y);
  }
  {
    const x = -103, z = 70, y = topAt(kit, x, z);
    level(kit, x - 2, z, 2.6, y, (a, b) => (a + b) & 1 ? 'mossy_stone_bricks' : 'create:polished_cut_andesite', 2);
    bench(kit, x - 4, y, z - 1, 'w');
    place(kit, 'Headland', 'evening seat over the meadows, the mill and its ponds', x - 2, z, 2, y);
  }
  // north: a ring of old stones
  {
    const x = 25, z = -119, y = Math.round(topAt(kit, x, z));
    level(kit, x, z, 8, y, (a, b, d) => d < 1.5 ? 'create:polished_cut_asurine' : Math.abs(d - 4) < 0.6 ? PART.pale(a, y, b) : undefined);
    for (let i = 0; i < 9; i++) {
      const t = i * Math.PI * 2 / 9 + 0.2, a = Math.round(x + Math.cos(t) * 7), b = Math.round(z + Math.sin(t) * 7), high = 3 + Math.floor(3.5 * hash(i, 5, 405));
      if (i === 7) continue;
      for (let j = 1; j <= high; j++) for (const k of [0, 1]) if (free(kit, a + k, y + j, b) && (k === 0 || j < high)) kit.set(a + k, y + j, b, j === high - 1 && k === 0 ? 'chiseled_stone_bricks' : 'biomeswevegone:mossy_stone');
    }
    kit.set(x, y, z, LAMP.pale);
    place(kit, 'Ring of stones', 'older than the castle; rites, a portal, a storyteller', x, z, 7, y);
  }
  // the hill's head, and the tarn at its foot
  {
    const x = -38, z = -108, y = Math.round(topAt(kit, x, z));
    level(kit, x, z, 3, y, (a, b) => (a + b) & 1 ? 'mossy_stone_bricks' : 'create:polished_cut_andesite', 2);
    bench(kit, x - 1, y, z - 2, 'n');
    lamp(kit, x - 3, y, z);
    place(kit, 'Seat on the hill', 'the back of the castle, and the wild islands', x, z, 3, y);
    const t = pool('tarn');
    bench(kit, t.x + 8, topAt(kit, t.x + 9, t.z + 9), t.z + 9, 's', 2);
    place(kit, 'Tarn', 'still, dark water under the hill; something old lives in it', -66, -95, 3, Math.round(topAt(kit, -66, -95)));
  }
  {
    const x = -110, z = -56, y = Math.round(topAt(kit, x, z));
    level(kit, x, z, 3, y, PATH, 2);
    bench(kit, x - 2, y, z - 1, 'w');
    place(kit, 'West hill', 'a clearing over the deep: kites, a telescope, a picnic', x, z, 3, y);
  }
  // east: a pool that runs over the edge
  {
    const o = pool('mirror');
    for (let b = -5; b <= 5; b++) for (let a = -5; a <= 5; a++) if (hash(o.x + a, o.z + b, 409) < 0.14 && kit.tops.get(key(o.x + a, o.z + b))?.wet === o.y && kit.g.empty(o.x + a, o.y + 1, o.z + b)) kit.set(o.x + a, o.y + 1, o.z + b, hash(a, b, 410) < 0.5 ? 'biomesoplenty:waterlily' : 'lily_pad');
    bench(kit, o.x - 9, Math.round(topAt(kit, o.x - 9, o.z)), o.z - 1, 'w');
    place(kit, 'Mirror pool', 'water lilies, and the moon twice', o.x - 11, o.z, 4, Math.round(topAt(kit, o.x - 11, o.z)));
  }
  // west: an orchard with hives
  for (const [i, [x, z]] of [[-84, -4], [-90, -9], [-84, -16], [-91, -30], [-85, -36], [-90, -42]].entries()) {
    const y = topAt(kit, x, z);
    tree(kit, x, y + 1, z, { high: 5, wide: 2.6, log: 'stripped_dark_oak_log[axis=y]', leaf: i % 2 ? 'biomeswevegone:flowering_orchard_leaves' : 'biomeswevegone:orchard_leaves', seed: 40 + i });
  }
  for (const [x, z] of [[-84, -26], [-84, -28]]) { const y = topAt(kit, x, z); kit.set(x, y + 1, z, FENCE('spruce')); kit.set(x, y + 2, z, 'beehive[facing=east,honey_level=3]'); }
  place(kit, 'Orchard', 'fruit, hives, a gardener', -82, -24, 6, Math.round(topAt(kit, -82, -24)));
}

/** Before the gate: a half round of pale stone over the grotto, with a balustrade towards the lake and two basins. */
function forecourt(kit) {
  level(kit, 0, 52, 11, G, (a, b, d) => b < -5 ? undefined : d > 10 ? PART.trim() : Math.abs(a) < 2 ? 'create:polished_cut_calcite' : Math.round(d) === 6 ? 'create:polished_cut_asurine' : (a + b) & 1 ? 'create:polished_cut_andesite' : 'create:polished_cut_calcite', 0);
  for (let x = -12; x <= 12; x++) {
    let z = 68;
    while (z > 50 && kit.tops.get(key(x, z))?.ground !== G) z--;
    if (z <= 54) continue;
    kit.set(x, G, z, PART.trim);
    // a stone is missing here and there, and something green has taken its place
    const gone = hash(x, 7, 471) < 0.16;
    kit.set(x, G + 1, z, x && x % 4 === 0 ? PART.pale : gone ? LEAF.deep(x, G, z) + KEEPS : RAIL);
    if (x && x % 4 === 0) kit.set(x, G + 2, z, x % 8 ? LANTERN(false) : LEAF.moon(x, G + 2, z) + KEEPS);
  }
  for (const s of [-1, 1]) {
    const x = s * 8, z = 55;
    kit.round(x, z, 2, (a, b, dx, dz, edge) => { kit.set(a, G, b, PART.pale); kit.set(a, G + 1, b, edge ? PART.pale : 'water[level=0]'); });
    kit.set(x, G + 1, z, PART.pale); kit.set(x, G + 2, z, 'sea_lantern'); kit.set(x, G + 3, z, slab(LB));
    for (const d of ALL) if (d !== 's') bed(kit, x + OUT[d][0] * 3, G, z + OUT[d][1] * 3, 3);
  }
  place(kit, 'Forecourt', 'who walks out of the gate stands here over the lake; fairs, a stage under the rose window', FORE.x, 52, 10, G);
}

/** Rope bridges to three small islands, each with a reward. */
function islets(kit) {
  const rope = { deck: 'spruce_planks', rail: FENCE('spruce'), wide: 3.6, sag: 2 }, on = (x, z) => kit.tops.has(key(x, z));
  const spur = (pts) => trail(kit, pts, { wide: 2.8, lamps: 0 });
  // west: the lantern tree
  spur([[-77, -20], [-86, -21], [-93, -21]]);
  let y = Math.round(topAt(kit, -93, -21));
  kit.bridge({ ...rope, points: [[-93, -21], [-106, -19], [-120, -20]], y0: y + 1, y1: 105, skip: (x, z) => on(x, z) && x > -93 });
  for (let i = 0; i < 26; i++) {
    const x = -128 + Math.round(12 * (hash(i, 1, 411) - 0.5)), z = -20 + Math.round(12 * (hash(i, 2, 411) - 0.5));
    let t = 122;
    while (t > 107 && !/leaves/.test(kit.g.get(x, t, z))) t--;
    while (t > 107 && /leaves/.test(kit.g.get(x, t, z))) t--;
    if (t <= 108 || !kit.g.empty(x, t, z)) continue;
    const long = 1 + Math.floor(hash(i, 3, 411) * 2);
    if (t - long < 107) continue;
    for (let j = 0; j < long; j++) kit.set(x, t - j, z, CHAIN);
    kit.set(x, t - long, z, LANTERN(true));
  }
  bench(kit, -125, 104, -26, 'n');
  place(kit, 'Lantern tree', 'a hundred lights in one crown; wishes hang here', -123, -20, 5, 104);
  // east: the watch's ruin, and what it guarded
  spur([[79, -8], [90, -9], [100, -6], [106, -4]]);
  y = Math.round(topAt(kit, 106, -4));
  kit.bridge({ ...rope, points: [[106, -4], [121, -1], [138, 1]], y0: y + 1, y1: 95, skip: (x, z) => on(x, z) && x < 106 });
  for (let x = 144; x <= 146; x++) for (let j = 95; j < 98; j++) kit.set(x, j, 1, 'air');
  for (const [a, b] of [[0, 0], [1, 0], [0, 1], [-1, 0], [0, -1]]) kit.set(148 + a, 95, 2 + b, a || b ? 'amethyst_cluster[facing=up,waterlogged=false]' : 'amethyst_block');
  kit.set(148, 96, 2, 'amethyst_cluster[facing=up,waterlogged=false]');
  for (const [a, b] of [[1, 1], [-1, 1], [1, -1], [-1, -1]]) kit.set(148 + a, 94, 2 + b, LAMP.pale);
  place(kit, 'Ruin of the watch', 'a heart of amethyst in a broken tower', 141, 1, 4, 94);
  // north: the hermit
  spur([[32, -93], [38, -103], [43, -114], [45, -123]]);
  y = Math.round(topAt(kit, 45, -123));
  kit.bridge({ ...rope, points: [[45, -123], [51, -136], [59, -149]], y0: y + 1, y1: 109, sag: 1, skip: (x, z) => on(x, z) && z > -123 });
  hut(kit, 64, 108, -160);
  place(kit, 'Hermit\'s island', 'a hut, a fire, and somebody who knows more than they say', 59, -153, 4, 108);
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
  for (let j = 1; j <= 2; j++) kit.set(x - 2, y + j, z, 'air');
  kit.keep(x - 3, y + 1, z, 2); kit.keep(x - 2, y + 1, z, 2); kit.keep(x - 1, y + 1, z, 2);
  for (const b of [-2, 2]) { kit.set(x - 2, y + 2, z + b, 'betternether:quartz_glass_framed_yellow'); kit.set(x + 2, y + 2, z + b, 'betternether:quartz_glass_framed_yellow'); }
  kit.set(x + 1, y + 1, z - 2, 'twilightforest:canopy_bookshelf'); kit.set(x + 1, y + 2, z - 2, 'twilightforest:canopy_bookshelf');
  kit.set(x + 1, y + 1, z + 2, 'light_blue_wool'); kit.set(x + 1, y + 1, z + 1, 'blue_wool');
  kit.set(x, y + 5, z, LANTERN(true));
  kit.set(x - 5, y + 1, z + 4, 'campfire[facing=north,lit=true,signal_fire=false,waterlogged=false]');
  bench(kit, x - 6, y, z + 6, 's', 2);
}

/** Boulders, old and mossy, where nobody walks. */
function boulders(kit) {
  for (const [k, l] of kit.tops) {
    const [x, z] = k.split(',').map(Number);
    if (l.wet !== undefined || l.inn < 3 || hash(x, z, 472) > 0.0045 || Math.abs(x) < 76 && z > -89 && z < 55) continue;
    const r = 1 + 1.3 * hash(x, z, 473);
    let clear = true;
    for (let b = -3; b <= 3 && clear; b++) for (let a = -3; a <= 3; a++) if (kit.isLane(x + a, topAt(kit, x + a, z + b) + 1, z + b) || kit.tops.get(key(x + a, z + b))?.wet !== undefined) { clear = false; break; }
    if (!clear) continue;
    for (let c = -2; c <= 2; c++) for (let b = -2; b <= 2; b++) for (let a = -2; a <= 2; a++) if (Math.hypot(a, c * 1.25, b) + (hash3(x + a, c, z + b, 474) - 0.5) * 0.7 <= r) kit.add(x + a, l.top + 1 + c, z + b, noise(x + a + 300, z + b + 300, 2, 475) > 0.5 && c > 0 ? 'moss_block' : hash3(a, c, b, 476) < 0.5 ? 'biomeswevegone:mossy_stone' : 'mossy_cobblestone');
  }
}

function around(kit) {
  require('./houses.js').sites(kit);
  ways(kit);
  places(kit);
  islets(kit);
  require('./houses.js').houses(kit);
  boulders(kit);
}

module.exports = { around };
