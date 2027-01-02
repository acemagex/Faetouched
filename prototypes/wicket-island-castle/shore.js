// The landing in the grotto's mouth: planks along the foot of the rock, a jetty into the lake, and the rowing boat at its end. Whoever
// sits down in it drifts over the lake, under the bridge, and over the edge into the clouds.
'use strict';
const { PART } = require('./palette.js');
const { LAKE, BOAT } = require('./land.js');
const { trail, place } = require('./grounds.js');

/** Where the boat floats: on the lake, its bow towards the place where the water leaves. */
const BOATS = [{ x: BOAT.x, y: LAKE.y + 0.6, z: BOAT.z, yaw: 0, wood: 'dark_oak' }];
const FENCE = 'dark_oak_fence[north=false,south=false,east=false,west=false,waterlogged=false]', LAMP = 'lantern[hanging=false,waterlogged=false]';

/** The boat as a figure of blocks, for the drawings alone: in the game it is a thing that floats. */
function figure(kit, b) {
  const x = Math.floor(b.x), z = Math.floor(b.z), y = LAKE.y + 1;
  for (const k of [-1, 0, 1]) kit.set(x, y, z + k, k === 1 ? 'dark_oak_stairs[facing=north,half=top,shape=straight,waterlogged=false]' : 'dark_oak_slab[type=bottom,waterlogged=false]');
}

function shore(kit, { boat }) {
  const o = { y: LAKE.y, wide: 2.9, lamps: 0, bank: 1, rail: false };
  trail(kit, [[-7, 55], [-10, 59.5], [-14, 64], [-21, 66.5], [-28, 66]], o);
  trail(kit, [[-13, 64], [-7, 68.5], [-0.4, 71.5]], o);
  // posts with a light, the last one right beside the boat, and something that somebody left
  for (const [x, z] of [[-12, 57], [-17, 67], [-9, 70], [-4, 67], [-1, 74], [1, 69]]) {
    if (!/water|air/.test(kit.g.get(x, LAKE.y, z))) continue;
    for (let y = LAKE.y - 3; y <= LAKE.y + 1; y++) kit.g.set(x, y, z, 'dark_oak_log[axis=y]');
    kit.g.set(x, LAKE.y + 2, z, FENCE);
    kit.g.set(x, LAKE.y + 3, z, LAMP);
  }
  for (const [x, z, b] of [[-18, 65, 'spruce_planks'], [-19, 65, 'hay_block[axis=y]'], [-18, 64, 'farmersdelight:rice_bale']]) if (kit.g.empty(x, LAKE.y + 1, z) && !kit.g.empty(x, LAKE.y, z) && !/water/.test(kit.g.get(x, LAKE.y, z))) kit.g.set(x, LAKE.y + 1, z, b);
  place(kit, 'Landing', 'the rowing boat: whoever sits down in it drifts over the edge, back to their desktop', -2, 71, 3, LAKE.y);
  if (boat) for (const b of BOATS) figure(kit, b);
}

/**
 * Throws if anything stands in the boat's way, or over the heads of those in it, before the game has ended. Gives how far the water goes.
 * Whoever sits in it reaches two blocks over the water's own, so the bridge's planks may lie right above that.
 */
function check(grid) {
  let far = 0;
  for (let n = -1; n <= BOAT.free + 1; n++) {
    const z = Math.floor(BOAT.z) + n, row = [-1, 0, 1].map((a) => Math.floor(BOAT.x) + a);
    for (const x of row) for (let y = LAKE.y + 1; y <= LAKE.y + 2; y++) if (!grid.empty(x, y, z)) throw new Error(`the boat meets ${grid.get(x, y, z)} at ${x} ${y} ${z}`);
    for (const x of row) if (!grid.empty(x, LAKE.y, z) && !/water/.test(grid.get(x, LAKE.y, z))) throw new Error(`the boat runs aground on ${grid.get(x, LAKE.y, z)} at ${x} ${LAKE.y} ${z}`);
    if (far === n - 1 && row.every((x) => /water/.test(grid.get(x, LAKE.y, z)))) far = n;
  }
  return far;
}

module.exports = { shore, check, BOATS, PART };
