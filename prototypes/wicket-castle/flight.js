// The way in from the painted picture to the player's eyes, and what else `castle.json` in the castle's file tells Wicket.
'use strict';
const { EYE, UP, GATE } = require('./eye.js');

/** Where the player's eyes are when they arrive: `Room` puts them there, 1.62 above the floor. */
const PLAYER = { x: 0.5, y: 102.62, z: 4.5, yaw: 180, pitch: 0 };

/**
 * A key: the second, the place, and where the eye looks (yaw 180 is north, a pitch below 0 is up). The first key of `long` is the
 * eye of the painted picture; Wicket works its pitch out anew for the shape of the window. A last key with nothing but its second
 * is the player's own eyes. The gate opens and closes from one second to the other; the picture melts away before second 0.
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
  opens: [0.6, 5],
  closes: [8.2, 9.6],
};

/** After a world: from before the gate. */
const SHORT = {
  keys: [
    [0, 0.5, 104, 42, 180, -5],
    [1, 0.5, 104, 24, 180, -6],
    [1.7, 0.5, 103.4, 11, 180, -6],
    [2.4],
  ],
  melts: 0.6,
  opens: [-0.6, 0.7],
  closes: [1.4, 2.3],
};

const PLAN = {
  about: 'What Wicket needs to know of this castle. The blocks lie in region/. See suite/wicket/docs/castle.md',
  // how many chunks from the player the land goes
  reach: 13,
  // the box the gate stands in, and which of the blocks in it belong to its leaves
  gate: { from: [-4, 101, GATE - 4], to: [4, 113, GATE - 2], of: ['minecraft:dark_oak_fence', 'minecraft:ochre_froglight', 'minecraft:shroomlight'] },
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
}

module.exports = { PLAN, LONG, SHORT, PLAYER, at, check };
