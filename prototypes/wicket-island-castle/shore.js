// The quay on the outer side of the western arm, and the boat that lies there. It swims on air: who steps in sails home over the clouds.
'use strict';
const { PART, stairs, slab, post } = require('./palette.js');

/** Where the boat floats: its middle, on the line of its deck. */
const BOAT = { x: -118, y: 93, z: 84 };
const LAMP = 'lantern[hanging=false,waterlogged=false]', HUNG = 'lantern[hanging=true,waterlogged=false]';

/** A small ship, bow to the east: a deep round hull, a mast with a full sail, a lantern at the bow and one at the stern. */
function boat(kit, { x, y, z }) {
  const wood = 'dark_oak_planks', pale = 'spruce_planks', long = 7;
  for (let i = -long; i <= long; i++) {
    const k = i / long, half = Math.round(3.2 * Math.sqrt(Math.max(0, 1 - Math.pow(Math.abs(k), i > 0 ? 2.2 : 4)))), lift = Math.round(3 * Math.pow(Math.abs(k), 3)), low = -3 + Math.round(3.4 * Math.pow(Math.abs(k), 2.4));
    for (let j = low; j <= lift; j++) for (let a = -half; a <= half; a++) {
      const wide = half - Math.max(0, Math.round((lift - j) * 0.55) - (lift ? 1 : 0));
      if (Math.abs(a) > wide) continue;
      const hull = Math.abs(a) === wide || j === low || Math.abs(i) === long;
      if (j < 0 || hull) kit.set(x + i, y + j, z + a, j === lift ? pale : j === -1 ? 'create:cut_asurine_bricks' : wood);
    }
    for (const s of [-1, 1]) if (half > 0) kit.set(x + i, y + lift + 1, z + s * half, slab('spruce_planks'));
  }
  for (let i = -5; i <= 4; i++) for (let a = -2; a <= 2; a++) { kit.set(x + i, y - 1, z + a, pale); for (let j = 0; j < 3; j++) if (Math.abs(a) < 3 && j > 0) kit.set(x + i, y + j, z + a, 'air'); }
  for (let j = 0; j <= 14; j++) kit.set(x, y + j, z, 'dark_oak_fence[north=false,south=false,east=false,west=false,waterlogged=false]');
  kit.set(x, y + 15, z, 'betternether:cincinnasite_block');
  // the sail, set along the ship so that the castle's side sees it whole, blown a little full; a sickle moon is sewn into it
  for (let j = 3; j <= 14; j++) {
    const k = (j - 3) / 11, from = Math.round(-4 + 2.5 * k), to = Math.round(6 - 5 * k * k);
    for (let i = from; i <= to; i++) {
      if (i === 0) continue;
      const out = Math.round(1.6 * Math.sin(k * Math.PI) * Math.sin((i - from + 0.5) / (to - from + 1) * Math.PI));
      const moon = (j - 7) ** 2 + (i - 2) ** 2 <= 5 && (j - 7.6) ** 2 + (i - 3) ** 2 > 3.4;
      kit.set(x + i, y + j, z + out, moon ? 'yellow_wool' : j % 4 === 0 ? 'light_gray_wool' : 'white_wool');
    }
  }
  kit.set(x + long + 1, y + 3, z, 'dark_oak_fence[north=false,south=false,east=false,west=true,waterlogged=false]');
  kit.set(x + long + 1, y + 2, z, HUNG);
  kit.set(x - long, y + 5, z, LAMP);
  kit.set(x - long, y + 4, z, wood);
}

/** The planks from the arm out along the boat's far side, on posts that stand on nothing. */
function quay(kit, { x, y, z }) {
  const alone = 'dark_oak_fence[north=false,south=false,east=false,west=false,waterlogged=false]';
  for (let i = x - 6; i <= x + 26; i++) for (let a = -7; a <= -4; a++) {
    if (!kit.g.empty(i, y, z + a) && i > x + 12) continue;
    for (let j = 1; j < 5; j++) kit.set(i, y + j, z + a, 'air');
    kit.set(i, y, z + a, (i + a + 400) % 5 ? 'spruce_planks' : 'dark_oak_planks');
    if ((a === -7 || a === -4 && i > x + 7) && (i - x + 60) % 5 === 0) {
      kit.set(i, y + 1, z + a, alone);
      kit.set(i, y + 2, z + a, LAMP);
      for (let j = 1; j < 7; j++) kit.add(i, y - j, z + a, alone);
    }
  }
}

function shore(kit) {
  quay(kit, BOAT);
  boat(kit, BOAT);
}

module.exports = { shore, BOAT, PART, stairs, post };
