// The wild tower from inside. The tree on its broken crown has sent its stem down through the whole shaft to the ground; the three
// nests sit round that stem, each with a character of its own, and the stairs wind round them all.
'use strict';
const { noise, hash, hash3 } = require('./grid.js');
const { LAMP } = require('./palette.js');
const { OUT, ALL } = require('./kit.js');
const { LEAF } = require('./green.js');
const piece = require('./pieces.js');

const KEEPS = '[distance=1,persistent=true,waterlogged=false]', LANTERN = 'lantern[hanging=true,waterlogged=false]', CHAIN = 'chain[axis=y,waterlogged=false]';
const CANDLES = (n) => `suppsquared:gold_candle_holder[face=floor,facing=north,candles=${n},lit=true,waterlogged=false]`;
const BARK = 'dark_oak_wood[axis=y]', STEM = 'dark_oak_log[axis=y]', SHELF = 'regions_unexplored:glowing_green_bioshroom_block';

/** What stands on the far side of each nest in place of its railing, three places side by side, and what kind of leaves hang over it. */
const NESTS = {
  'Lower nest': { leaf: 'deep', floor: 'moss_block', things: [['brown_mushroom_block', SHELF], [STEM, 'potted_red_mushroom'], ['moss_block', 'fern']] },
  'Middle nest': { leaf: 'moon', floor: 'biomesoplenty:umbran_planks', things: [['twilightforest:canopy_bookshelf', 'twilightforest:canopy_bookshelf', CANDLES(4)], ['blue_wool', 'light_blue_carpet'], ['dark_oak_planks', CANDLES(2)]] },
  'Upper nest': { leaf: 'violet', floor: 'moss_block', things: [['moss_block', 'allium'], ['moss_block', 'flowering_azalea'], ['moss_block', 'blue_orchid']] },
};

/** A cushion of leaves round the stem, with a light in it and strands that hang out. */
function cushion(kit, cx, y, cz, leaf, seed) {
  const under = [];
  for (let j = -2; j <= 1; j++) for (let b = -3; b <= 3; b++) for (let a = -3; a <= 3; a++) {
    const d = Math.hypot(a, b) / 2.7 + Math.abs(j + 0.4) * 0.22 + (hash3(a + 9, j + 9, b + 9, seed) - 0.5) * 0.5, x = cx + a, z = cz + b;
    if (d > 1 || !piece.free(kit, x, y + j, z)) continue;
    kit.set(x, y + j, z, Math.abs(a) + Math.abs(b) === 2 && j === -1 && a * b === 0 ? LAMP.green : LEAF[leaf](x, y + j, z) + KEEPS);
    under.push([x, y + j - 1, z]);
  }
  for (const [x, v, z] of under) if (piece.free(kit, x, v, z) && hash(x + 90, z + 90, seed + v) < 0.34) piece.strand(kit, x, v, z, 2 + Math.floor(5 * hash(x + 90, z + 90, seed + 1)), hash(x + 90, z + 90, seed + 2) < 0.6);
}

function shaft(kit, floorOf) {
  const room = (n) => kit.rooms.find((r) => r.name === n), { x, y: ground, z } = room('Green shaft'), crown = room('Crown garden').y, nests = Object.keys(NESTS).map(room);
  // the stem: thick at its foot, swaying below the nests, upright where it carries them
  for (let y = ground + 1; y < crown; y++) {
    const near = Math.min(...nests.map((n) => y < n.y - 1 ? n.y - 1 - y : y > n.y + 5 ? y - n.y - 5 : 0)), sway = Math.min(1, near / 5) * 1.1, a = Math.round(Math.cos(y / 6) * sway), b = Math.round(Math.sin(y / 6) * sway), thick = Math.max(y < nests[0].y - 6 ? 1 : 0, 2.3 - (y - ground - 1) * 0.5);
    for (let v = -2; v <= 2; v++) for (let u = -2; u <= 2; u++) if (Math.hypot(u, v) <= thick) kit.set(x + a + u, y, z + b + v, hash3(u + 5, y, v + 5, 380) < 0.3 ? STEM : BARK);
    if (near > 2 && hash(y, 3, 381) < 0.3) { const d = ALL[y % 4], far = Math.round(thick) + 1, [p, q] = OUT[d]; if (piece.free(kit, x + a + p * far, y, z + b + q * far)) kit.set(x + a + p * far, y, z + b + q * far, SHELF); }
  }
  for (const y of [108, 120, 131]) cushion(kit, x, y, z, y === 120 ? 'moon' : 'deep', 382 + y);
  for (const r of nests) {
    const own = NESTS[r.name];
    cushion(kit, x, r.y - 2, z, own.leaf, 383 + r.y);
    for (const c of floorOf(kit, r).values()) kit.set(c.x, r.y, c.z, own.floor);
    // the way in is at 153 degrees, so what stands here stands across from it
    own.things.forEach((pile, i) => {
      const t = (153 + 180 + (i - 1) * 48) * Math.PI / 180, a = Math.round(x + Math.cos(t) * 2), b = Math.round(z + Math.sin(t) * 2);
      if (!pile.every((_, j) => piece.free(kit, a, r.y + 1 + j, b) || j === 0 && /_wall\[/.test(kit.g.get(a, r.y + 1, b)))) throw new Error(`${r.name}: no room for ${pile[0]}`);
      pile.forEach((what, j) => kit.set(a, r.y + 1 + j, b, what));
    });
    for (const [a, b] of [[1, -1], [-1, -1], [1, 1]]) {
      let top = r.y + 5;
      while (top < r.y + 12 && kit.g.empty(x + a, top + 1, z + b)) top++;
      if (kit.g.empty(x + a, top + 1, z + b) || !piece.free(kit, x + a, r.y + 4, z + b)) continue;
      for (let j = top; j > r.y + 4; j--) kit.set(x + a, j, z + b, CHAIN);
      kit.set(x + a, r.y + 4, z + b, LANTERN);
    }
  }
}

/** Once the tree stands on the crown: lanterns in its boughs, and light among its leaves. */
function boughs(kit) {
  const r = kit.rooms.find((q) => q.name === 'Crown garden');
  for (let b = -8; b <= 8; b++) for (let a = -9; a <= 8; a++) {
    const x = r.x + a, z = r.z + b, h = hash(x + 90, z + 90, 384);
    if (h > 0.11) continue;
    let y = r.y + 4;
    while (y < r.y + 24 && !/leaves/.test(kit.g.get(x, y, z))) y++;
    if (y >= r.y + 24) continue;
    if (h < 0.035) { kit.g.set(x, y, z, LAMP.gold); continue; }
    const long = 1 + Math.floor(h * 30) % 3;
    if (![...Array(long + 1).keys()].every((j) => piece.free(kit, x, y - 1 - j, z)) || y - long - 1 < r.y + 3) continue;
    for (let j = 1; j <= long; j++) kit.set(x, y - j, z, CHAIN);
    kit.set(x, y - long - 1, z, LANTERN);
  }
  // flowers that glow where no one walks
  for (let b = -6; b <= 6; b++) for (let a = -6; a <= 6; a++) if (noise(r.x + a + 200, r.z + b + 200, 3, 385) > 0.52 && hash(a + 50, b + 50, 386) < 0.3 && kit.g.get(r.x + a, r.y, r.z + b) === kit.g.names[kit.g.number('moss_block')] && piece.free(kit, r.x + a, r.y + 1, r.z + b)) kit.set(r.x + a, r.y + 1, r.z + b, 'biomesoplenty:glowflower');
}

module.exports = { shaft, boughs };
