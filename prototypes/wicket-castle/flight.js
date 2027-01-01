// The way in from the painted picture to the player's eyes, and what else `castle.json` in the castle's file tells Wicket.
'use strict';
const { EYE, UP, GATE, MOON } = require('./eye.js');

/**
 * Where the player's feet are when they arrive, and their eyes. From there the whole frame of the door is in view in the game's own
 * field of view, and the words over it hang free of its gold. Farther back the words beside the door would only get smaller.
 */
const ARRIVES = [0.5, 101, 6], PLAYER = { x: ARRIVES[0], y: ARRIVES[1] + 1.62, z: ARRIVES[2], yaw: 180, pitch: 0 };

/**
 * A key: the second, the place, and where the eye looks (yaw 180 is north, a pitch below 0 is up). The first key of `long` is the
 * eye of the painted picture; Wicket works its pitch out anew for the shape of the window. A last key with nothing but its second
 * is the player's own eyes. The gate opens from one second to the other; the picture melts away before second 0.
 */
const LONG = {
  keys: [
    [0, EYE.x, EYE.y, EYE.z, 180, +(-UP * 180 / Math.PI).toFixed(3)],
    [2, 2, 98.2, 170, 180, -7],
    [4, 1.2, 97.6, 110, 180, -7],
    [5.6, 0.6, 98.6, 60, 180, -6],
    [6.8, 0.5, 103, 34, 180, -3],
    [7.8, 0.5, 104.2, 20, 180, -8],
    [8.8, 0.5, 103.8, 11, 180, -12],
    [10],
  ],
  melts: 1.4,
  opens: [0.6, 5.4],
};

/** After a world: from the steps before the gate, so near that the castle hides whatever lies beyond it. That land comes later. */
const SHORT = {
  keys: [
    [0, 0.5, 103.8, 35, 180, -5],
    [0.9, 0.5, 104, 21, 180, -6],
    [1.5, 0.5, 103.4, 10.5, 180, -6],
    [2.2],
  ],
  melts: 0.6,
  opens: [-0.6, 0.8],
  // so many chunks round the player show all that this way sees (3 do in a window of 16 to 9); without it all of the land is waited for
  needs: 4,
};

/** The light around the painted moon, by the same numbers as `Night.java`, and one more on the ball itself, whose blocks are a little grey. */
const shine = (half, colour, strength) => [+(half * MOON.size).toFixed(1), colour, strength];

const PLAN = {
  about: 'What Wicket needs to know of this castle. The blocks lie in region/. See suite/wicket/docs/castle.md',
  // how many chunks from the player the land goes
  reach: 13,
  arrives: ARRIVES,
  // so many blocks from the place of arrival the mist on the lake leads back: before the far shore, which is built to be seen from
  // afar, and before z 96, or a server wouldn't send the moon any more
  roam: 88,
  moon: { at: [MOON.x + 0.5, MOON.y + 0.5, MOON.z + 0.5], radius: +MOON.radius.toFixed(1), shines: [shine(150, '93A2EC', 0.34), shine(52, '93A2EC', 0.5), shine(36, 'FFFFFF', 0.3)] },
  // the box the gate stands in, and which of the blocks in it belong to its leaves
  gate: { from: [-4, 101, GATE - 4], to: [4, 113, GATE - 2], of: ['minecraft:dark_oak_fence', 'minecraft:ochre_froglight', 'minecraft:shroomlight'],
    // open, its light is out: it would outshine the door, which the player is meant to see
    rests: { 'minecraft:ochre_froglight[axis=z]': 'minecraft:yellow_stained_glass', 'minecraft:shroomlight': 'minecraft:orange_stained_glass' } },
  long: LONG,
  short: SHORT,
};

/** Where the eye is at a second: a cubic curve through the keys that begins and ends at rest. The same as `Way.java`. */
function at(way, t) {
  const last = [way.keys.at(-1)[0], PLAYER.x, PLAYER.y, PLAYER.z, PLAYER.yaw, PLAYER.pitch], k = [...way.keys.slice(0, -1), last], n = k.length;
  if (t <= k[0][0]) return k[0].slice(1);
  if (t >= last[0]) return last.slice(1);
  let i = 0;
  while (t > k[i + 1][0]) i++;
  const long = k[i + 1][0] - k[i][0], s = (t - k[i][0]) / long;
  const speed = (j, c) => j === 0 || j === n - 1 ? 0 : (k[j + 1][c] - k[j - 1][c]) / (k[j + 1][0] - k[j - 1][0]);
  return [1, 2, 3, 4, 5].map((c) => (1 + 2 * s) * (1 - s) ** 2 * k[i][c] + s * (1 - s) ** 2 * long * speed(i, c) + s * s * (3 - 2 * s) * k[i + 1][c] + s * s * (s - 1) * long * speed(i + 1, c));
}

/** Throws if anything but the gate stands within reach of the eye on its way, or if it ever goes back. */
function check(grid) {
  const { from, to, of } = PLAN.gate, room = 0.6;
  for (const [name, way] of [['long', LONG], ['short', SHORT]]) {
    let before = Infinity, fastest = 0;
    for (let t = 0; t <= way.keys.at(-1)[0]; t += 0.01) {
      const [x, y, z] = at(way, t);
      if (z > before + 1e-9) throw new Error(`the ${name} way goes back at second ${t.toFixed(2)}`);
      if (before !== Infinity) fastest = Math.max(fastest, (before - z) / 0.01);
      before = z;
      for (let j = Math.floor(y - room); j <= Math.floor(y + room); j++) {
        for (let k = Math.floor(z - room); k <= Math.floor(z + room); k++) {
          for (let i = Math.floor(x - room); i <= Math.floor(x + room); i++) {
            const gate = i >= from[0] && i <= to[0] && j >= from[1] && j <= to[1] && k >= from[2] && k <= to[2] && of.includes(grid.get(i, j, k).split('[')[0]);
            if (!gate && !grid.empty(i, j, k)) throw new Error(`the ${name} way runs into ${grid.get(i, j, k)} at ${i} ${j} ${k}, second ${t.toFixed(2)}`);
          }
        }
      }
    }
    console.log(`the ${name} way is free; fastest ${fastest.toFixed(0)} blocks a second`);
  }
  // each leaf turns by half a circle about its inner edge, until it lies flat against the wall inside (`Leaf.java`)
  const wide = to[0] - from[0] + 1, far = Math.hypot(wide / 2, to[2] + 1 - from[2]);
  for (let x = from[0] - wide; x <= to[0] + wide; x++) {
    for (let z = Math.floor(from[2] - far); z < from[2]; z++) {
      const side = Math.min(Math.hypot(x + 0.5 - from[0], z + 0.5 - from[2]), Math.hypot(x + 0.5 - to[0] - 1, z + 0.5 - from[2]));
      if (side > far) continue;
      for (let y = from[1]; y <= to[1]; y++) if (!grid.empty(x, y, z)) throw new Error(`the gate runs into ${grid.get(x, y, z)} at ${x} ${y} ${z}`);
    }
  }
}

module.exports = { PLAN, LONG, SHORT, PLAYER, at, check };
