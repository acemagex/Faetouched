// The game's own light, worked out for the whole piece of land: the light of blocks and the light of the sky. What a block does to
// light comes from its looks (`Models.solid`), what it gives from the list below. The castle's file holds this light, and the
// game believes it: a slip here is seen there.
'use strict';
const { WIDE, FLOOR, HIGH, parse } = require('./grid.js');

/** How bright a block shines, by its whole name. Read in the mods' own code; the trial in the game compares it. */
const SHINING = {
  'minecraft:ochre_froglight': 15, 'minecraft:pearlescent_froglight': 15, 'minecraft:verdant_froglight': 15, 'minecraft:shroomlight': 15, 'minecraft:glowstone': 15,
  'minecraft:sea_lantern': 15, 'minecraft:lantern': 15, 'minecraft:soul_lantern': 10, 'minecraft:end_rod': 14, 'minecraft:glow_lichen': 7, 'minecraft:crying_obsidian': 10,
  'minecraft:amethyst_cluster': 5, 'minecraft:large_amethyst_bud': 4, 'minecraft:torch': 14, 'minecraft:wall_torch': 14, 'minecraft:jack_o_lantern': 15,
  'regions_unexplored:glowing_yellow_bioshroom_block': 10, 'regions_unexplored:glowing_blue_bioshroom_block': 10, 'biomesoplenty:glowing_moss_block': 10, 'biomesoplenty:glowing_moss_carpet': 10,
  'betterend:gold_chandelier': 15, 'betternether:cincinnasite_lantern': 15, 'betternether:cincinnasite_lantern_small': 15,
};
/** Blocks that shine only in some of their states: a function of their properties. */
const SOMETIMES = {
  'minecraft:cave_vines': (p) => p.berries === 'true' ? 14 : 0, 'minecraft:cave_vines_plant': (p) => p.berries === 'true' ? 14 : 0,
  'minecraft:light': (p) => Number(p.level), 'minecraft:redstone_lamp': (p) => p.lit === 'true' ? 15 : 0, 'minecraft:campfire': (p) => p.lit === 'false' ? 0 : 15,
  'minecraft:sea_pickle': (p) => p.waterlogged === 'true' ? 3 + 3 * Number(p.pickles || 1) : 0,
};
SOMETIMES['suppsquared:gold_candle_holder'] = (p) => p.lit === 'true' ? 6 + 2 * Number(p.candles) : 0;
const candle = (p) => p.lit === 'true' ? 3 * Number(p.candles || 1) : 0;

/** The six ways out of a block. A side's opposite is its number with the last bit turned. */
const SIDES = [[0, -1, 0, 'down'], [0, 1, 0, 'up'], [0, 0, -1, 'north'], [0, 0, 1, 'south'], [-1, 0, 0, 'west'], [1, 0, 0, 'east']];

function shines(state) {
  const { name, p } = parse(state);
  if (SOMETIMES[name]) return SOMETIMES[name](p);
  if (name.startsWith('minecraft:') && name.endsWith('candle')) return candle(p);
  const v = SHINING[name];
  return typeof v === 'function' ? v(p) : v || 0;
}

/** What a kind of block does to light: what it gives, what it takes away (15: all), and which of its sides are shut. */
function nature(state, solid) {
  const { name, id, p } = parse(state), gives = shines(state);
  if (id === 'air' || id === 'light') return { gives, takes: 0, shut: 0 };
  if (id === 'water' || p.waterlogged === 'true' || /leaves/.test(id)) return { gives, takes: 1, shut: 0 };
  if (/_slab$/.test(id)) return p.type === 'double' ? { gives, takes: 15, shut: 63 } : { gives, takes: 0, shut: p.type === 'top' ? 2 : 1 };
  if (/_stairs$/.test(id) && p.half) return { gives, takes: 0, shut: (p.half === 'top' ? 2 : 1) | 1 << SIDES.findIndex((s) => s[3] === p.facing) };
  return solid && !/glass|ice$|cloud/.test(id) || name === 'minecraft:tinted_glass' ? { gives, takes: 15, shut: 63 } : { gives, takes: 0, shut: 0 };
}

/** So much of the sky's light the mist under the island throws back. */
const MIRRORED = 11;
/**
 * @param solid for each kind of block whether it is a whole, opaque one
 * @param mist  up to this height every open place has the sky's light, which a mist throws back from below: else the island's underside
 *              and the clouds under its islets are black. The game believes the light in the file as long as nobody builds there. 0: none
 */
function light(grid, solid, mist = 0) {
  const n = grid.cells.length, layer = WIDE * WIDE, cells = grid.cells, kinds = grid.names.map((name, i) => nature(name, solid[i]));
  const takes = Uint8Array.from(kinds, (k) => k.takes), shut = Uint8Array.from(kinds, (k) => k.shut), gives = Uint8Array.from(kinds, (k) => k.gives);
  const steps = [-layer, layer, -WIDE, WIDE, -1, 1];

  const spread = (out, starts) => {
    // the brightest first, so that nearly every place is reached once only
    const by = Array.from({ length: 16 }, () => []);
    for (const i of starts) by[out[i]].push(i);
    for (let l = 15; l > 1; l--) {
      const now = by[l];
      for (let q = 0; q < now.length; q++) {
        const i = now[q];
        if (out[i] !== l) continue;
        const x = i % WIDE, z = Math.floor(i / WIDE) % WIDE, y = Math.floor(i / layer), here = cells[i];
        for (let s = 0; s < 6; s++) {
          if (s === 0 && y === 0 || s === 1 && y === HIGH - 1 || s === 2 && z === 0 || s === 3 && z === WIDE - 1 || s === 4 && x === 0 || s === 5 && x === WIDE - 1) continue;
          const j = i + steps[s], k = cells[j];
          if (takes[k] === 15 || takes[here] !== 15 && shut[here] >> s & 1 || shut[k] >> (s ^ 1) & 1) continue;
          const v = l - Math.max(1, takes[k]);
          if (v > out[j]) {
            out[j] = v;
            by[v].push(j);
          }
        }
      }
      by[l] = [];
    }
  };

  const block = new Uint8Array(new SharedArrayBuffer(n)), sky = new Uint8Array(new SharedArrayBuffer(n)), lamps = [];
  for (let i = 0; i < n; i++) {
    if (gives[cells[i]]) {
      block[i] = gives[cells[i]];
      lamps.push(i);
    }
  }
  spread(block, lamps);

  // the sky's light falls straight down until something is in its way
  for (let c = 0; c < layer; c++) {
    let above = 0;
    for (let y = HIGH - 1; y >= 0; y--) {
      const i = y * layer + c, k = cells[i];
      if (takes[k] > 0 || shut[k] & 2 || shut[above] & 1) break;
      sky[i] = 15;
      above = k;
    }
  }
  const low = mist ? (mist - FLOOR + 1) * layer : 0, edge = [];
  for (let i = 0; i < low; i++) if (sky[i] < MIRRORED && takes[cells[i]] < 15) { sky[i] = MIRRORED; edge.push(i); }
  for (let i = 0; i < n; i++) {
    if (sky[i] !== 15) continue;
    const x = i % WIDE, z = Math.floor(i / WIDE) % WIDE;
    if (i >= layer && sky[i - layer] !== 15 || x > 0 && sky[i - 1] !== 15 || x < WIDE - 1 && sky[i + 1] !== 15 || z > 0 && sky[i - WIDE] !== 15 || z < WIDE - 1 && sky[i + WIDE] !== 15) edge.push(i);
  }
  spread(sky, edge);
  return { block, sky };
}

module.exports = { light, nature, shines, SIDES, SHINING, SOMETIMES };
