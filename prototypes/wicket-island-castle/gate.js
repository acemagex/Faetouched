// The gate: two leaves of blue tiles in golden frames, with a moon that parts when they do. The castle's file has it shut, and so has
// the painted picture; the game turns each leaf by half a circle about its inner edge (`Leaf.java`), and there it rests against the
// wall of the porch. Here it can be built both ways, so that the walker and the pictures of the porch see what a player will see.
'use strict';
const { LAMP } = require('./palette.js');

const GOLD = 'betternether:cincinnasite_block', TILES = 'bits_n_bobs:asurine_tiles', WOOD = 'dark_oak_planks', BEAM = 'stripped_dark_oak_log[axis=y]';
/** The box it stands in while it is shut: the outer row is z 45, the inner one z 44. */
const BOX = { from: [-3, 101, 44], to: [3, 110, 45] };
const LOOK = { G: GOLD, N: TILES, M: LAMP.pale, s: LAMP.gold, W: WOOD, B: BEAM };
/** From the top down, as one sees it from outside. */
const FACE = ['...G...', '..GNG..', 'GNNsNNG', 'GNMMMNG', 'GMMNNsG', 'GMMNNNG', 'GMMNsNG', 'GNMMMNG', 'GGGGGGG', 'BWBGBWB'];
/** What of it is while it stands open: its lights are out then, so that the door at the hall's end is the brightest thing. */
const RESTS = { [LAMP.pale]: 'quartz_block', [LAMP.gold]: 'betternether:cincinnasite_carved' };
const OF = [GOLD, TILES, 'minecraft:pearlescent_froglight', 'minecraft:ochre_froglight', 'minecraft:dark_oak_planks', 'minecraft:stripped_dark_oak_log'];

/** Every block of the shut gate: [x, y, z, block]. */
function shut() {
  const all = [];
  FACE.forEach((row, n) => [...row].forEach((c, i) => {
    if (c === '.') return;
    const x = BOX.from[0] + i, y = BOX.to[1] - n, rim = c === 'G' && n !== 8;
    all.push([x, y, BOX.to[2], LOOK[c]], [x, y, BOX.from[2], rim ? GOLD : n === 9 || n === 5 ? BEAM : WOOD]);
  }));
  return all;
}

/** The places of a leaf's block once it stands open; the middle column belongs to both leaves. */
function opened([x, y, z]) {
  const mid = BOX.from[0] + BOX.to[0], to = [];
  if (2 * x <= mid) to.push([2 * BOX.from[0] - 1 - x, y, 2 * BOX.from[2] - 1 - z]);
  if (2 * x >= mid) to.push([2 * BOX.to[0] + 1 - x, y, 2 * BOX.from[2] - 1 - z]);
  return to;
}

/** Puts it in. Where it will rest only plants may grow, and they make room for it: anything else there would be a hole in the leaf. */
function gate(kit, how) {
  const { g } = kit, all = shut();
  for (const b of all) for (const [x, y, z] of opened(b)) {
    const is = g.get(x, y, z);
    if (!g.empty(x, y, z) && !/vine|leaves|moss|lantern|candle|fern|grass/.test(is)) throw new Error(`the open gate has no room at ${x} ${y} ${z}: ${is}`);
    g.set(x, y, z, how === 'shut' ? 'air' : RESTS[b[3]] || b[3]);
  }
  for (const [x, y, z, b] of all) g.set(x, y, z, how === 'shut' ? b : 'air');
}

/** What the painter takes a block of the shut gate for. */
const painted = (x, y, z) => {
  if (x < BOX.from[0] || x > BOX.to[0] || y < BOX.from[1] || y > BOX.to[1] || z < BOX.from[2] || z > BOX.to[2]) return undefined;
  const c = FACE[BOX.to[1] - y][x - BOX.from[0]];
  return { G: 'gold', N: 'cloth', M: 'seal', s: 'seal', W: 'wood', B: 'wood' }[c];
};

module.exports = { gate, painted, BOX, OF, RESTS };
