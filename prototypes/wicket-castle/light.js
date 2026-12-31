// The game's own light, worked out for the whole piece of land: the light of blocks and the light of the sky. A chunk that brings
// its light is not lit again when it loads, and lighting is much of the work of loading one.
'use strict';
const { WIDE, HIGH, parse } = require('./grid.js');

const SHINING = {
  ochre_froglight: 15, pearlescent_froglight: 15, verdant_froglight: 15, shroomlight: 15, glowstone: 15, sea_lantern: 15, lantern: 15,
  soul_lantern: 10, end_rod: 14, glow_lichen: 7, crying_obsidian: 10, amethyst_cluster: 5, large_amethyst_bud: 4,
};
const CLEAR = /glass|^(soul_)?lantern$|_bars$|chain$|end_rod|vine|lichen|carpet|fence|_wall$|candle$|banner|short_grass|fern|lily_pad|roots|blossom|cluster$|_bud$|trapdoor|_door$|button|^(flowering_)?azalea$|lectern|bush|allium|bluet|tulip|dripleaf|cobweb|chest/;
/** The six ways out of a block. A side's opposite is its number with the last bit turned. */
const SIDES = [[0, -1, 0, 'down'], [0, 1, 0, 'up'], [0, 0, -1, 'north'], [0, 0, 1, 'south'], [-1, 0, 0, 'west'], [1, 0, 0, 'east']];

/** What a kind of block does to light: what it gives, what it takes away (15: all), and which of its sides are shut. */
function nature(name) {
  const { id, p } = parse(name);
  if (id === 'air') return { gives: 0, takes: 0, shut: 0 };
  if (id === 'light') return { gives: Number(p.level), takes: 0, shut: 0 };
  let gives = SHINING[id] || 0;
  if (id === 'cave_vines' || id === 'cave_vines_plant') gives = p.berries === 'true' ? 14 : 0;
  if (id.endsWith('candle')) gives = p.lit === 'true' ? 3 * Number(p.candles || 1) : 0;
  if (id === 'water' || p.waterlogged === 'true' || id.endsWith('_leaves')) return { gives, takes: 1, shut: 0 };
  if (id.endsWith('_slab')) return p.type === 'double' ? { gives, takes: 15, shut: 63 } : { gives, takes: 0, shut: p.type === 'top' ? 2 : 1 };
  if (id.endsWith('_stairs')) return { gives, takes: 0, shut: (p.half === 'top' ? 2 : 1) | 1 << SIDES.findIndex((s) => s[3] === p.facing) };
  if (CLEAR.test(id)) return { gives, takes: 0, shut: 0 };
  return { gives, takes: 15, shut: 63 };
}

function light(grid) {
  const n = grid.cells.length, layer = WIDE * WIDE, cells = grid.cells, kinds = grid.names.map(nature);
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

  const block = new Uint8Array(n), sky = new Uint8Array(n), lamps = [];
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
  const edge = [];
  for (let i = 0; i < n; i++) {
    if (sky[i] !== 15) continue;
    const x = i % WIDE, z = Math.floor(i / WIDE) % WIDE;
    if (i >= layer && sky[i - layer] !== 15 || x > 0 && sky[i - 1] !== 15 || x < WIDE - 1 && sky[i + 1] !== 15 || z > 0 && sky[i - WIDE] !== 15 || z < WIDE - 1 && sky[i + WIDE] !== 15) edge.push(i);
  }
  spread(sky, edge);
  return { block, sky };
}

module.exports = { light, nature, SIDES };
