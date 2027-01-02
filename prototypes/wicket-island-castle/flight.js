// The way in from the painted picture to the player's eyes, and what else `castle.json` tells Wicket of this castle. The keys and the
// curve are those of `suite/wicket/docs/castle.md`; the gate comes from `gate.js`, the eye from `eye.js`.
'use strict';
const { Grid } = require('./grid.js');
const { EYE } = require('./eye.js');
const { MOON } = require('./castle.js');
const { BOX, OF, RESTS } = require('./gate.js');

/** The feet of whoever arrives: where they stand in today's castle too, so that the door, its words and the orbs keep their place. */
const ARRIVES = [0.5, 101, 6], PLAYER = { x: ARRIVES[0], y: ARRIVES[1] + 1.62, z: ARRIVES[2], yaw: 180, pitch: 0 };

const DEEP = 48, MIST = 30;

/** [second, x, y, z, yaw, pitch]. Down from the clouds in a wide, soft bow, so that the ring and the moon move against the towers; then straight in. */
const LONG = {
  keys: [
    [0, EYE.x, EYE.y, EYE.z, 180, EYE.pitch],
    [2, 7, 124, 176, 177, -1],
    [3.8, 11, 114, 130, 174.5, -7],
    [5.2, 6, 106, 92, 176, -11],
    [6.4, 0.5, 103.8, 66, 180, -9],
    [7.5, 0.5, 103.6, 44, 180, -5],
    [8.6, 0.5, 104.4, 24, 180, -8],
    [10],
  ],
  melts: 1.4,
  opens: [1.2, 6],
};
/** After a world: from the forecourt, where the gatehouse hides whatever lies beyond it. */
const SHORT = {
  keys: [
    [0, 0.5, 103.8, 57, 180, -6],
    [0.9, 0.5, 103.9, 36, 180, -5],
    [1.6, 0.5, 103.4, 15, 180, -5],
    [2.3],
  ],
  melts: 0.6,
  opens: [-0.6, 0.7],
  needs: 5,
};

const PLAN = {
  about: 'What Wicket needs to know of this castle. The blocks lie in region/, its loading picture in picture/. See suite/wicket/docs/castle.md',
  reach: 13,
  arrives: ARRIVES,
  // one may go as far as there is land: nothing but air lies beyond it, and whoever falls is led back
  roam: 0,
  // the clouds lead back from this height on, and they grow thick over the 30 blocks above it (`Outside.java`)
  deep: DEEP,
  moon: { at: [MOON.x + 0.5, MOON.y + 0.5, MOON.z + 0.5], radius: MOON.r + 0.5, shines: [[86, '93A2EC', 0.3], [40, '93A2EC', 0.42], [27, 'FFFFFF', 0.24]] },
  // the picture's own sky stands all around. A shader pack makes its haze of `colour`, and its flat clouds lie so deep that nobody sees them
  sky: { clouds: -300, colour: '0A1868', light: 0.35, mist: '26438F' },
  gate: { from: BOX.from, to: BOX.to, of: OF, rests: Object.fromEntries(Object.entries(RESTS).map(([a, b]) => ['minecraft:' + a, b.includes(':') ? b : 'minecraft:' + b])) },
  long: LONG,
  short: SHORT,
};

/** Where the eye is at a second: a cubic curve through the keys that begins and ends at rest, as in `Way.java`. */
function at(way, t) {
  const k = [...way.keys.slice(0, -1), [way.keys.at(-1)[0], PLAYER.x, PLAYER.y, PLAYER.z, PLAYER.yaw, PLAYER.pitch]], n = k.length;
  if (t <= k[0][0]) return k[0].slice(1);
  if (t >= k[n - 1][0]) return k[n - 1].slice(1);
  let i = 0;
  while (t > k[i + 1][0]) i++;
  const long = k[i + 1][0] - k[i][0], s = (t - k[i][0]) / long;
  const speed = (j, c) => j === 0 || j === n - 1 ? 0 : (k[j + 1][c] - k[j - 1][c]) / (k[j + 1][0] - k[j - 1][0]);
  return [1, 2, 3, 4, 5].map((c) => (1 + 2 * s) * (1 - s) ** 2 * k[i][c] + s * (1 - s) ** 2 * long * speed(i, c) + s * s * (3 - 2 * s) * k[i + 1][c] + s * s * (s - 1) * long * speed(i + 1, c));
}

/** Throws if anything but the gate stands within reach of the eye on its way, or if it ever goes back. Gives the greatest speed of each way. */
function check(grid) {
  const room = 0.6, fastest = {};
  for (const [name, way] of [['long', LONG], ['short', SHORT]]) {
    let before = Infinity;
    fastest[name] = 0;
    for (let t = 0; t <= way.keys.at(-1)[0]; t += 0.01) {
      const [x, y, z] = at(way, t);
      if (z > before + 1e-9) throw new Error(`the ${name} way goes back at second ${t.toFixed(2)}`);
      if (before !== Infinity) fastest[name] = Math.max(fastest[name], (before - z) / 0.01);
      before = z;
      for (let j = Math.floor(y - room); j <= Math.floor(y + room); j++) for (let k = Math.floor(z - room); k <= Math.floor(z + room); k++) for (let i = Math.floor(x - room); i <= Math.floor(x + room); i++) {
        const gate = i >= BOX.from[0] && i <= BOX.to[0] && j >= BOX.from[1] && j <= BOX.to[1] && k >= BOX.from[2] && k <= BOX.to[2];
        if (!gate && !grid.empty(i, j, k) && !/^minecraft:light\b/.test(grid.get(i, j, k))) throw new Error(`the ${name} way meets ${grid.get(i, j, k)} at ${i} ${j} ${k}, second ${t.toFixed(2)}`);
      }
    }
  }
  return fastest;
}

/**
 * Throws if the clouds' mist reaches a place where one walks, or if whoever jumps could come to stand on a cloud above it and would
 * never be led back. `w` has walked everywhere, and `clouds` says how high they lie (`clouds` in `grounds.js`).
 */
function falls(clouds, w) {
  if (!clouds.size) throw new Error('there is no cloud');
  const near = new Set(), FAR = 24;
  let lowest = Infinity;
  for (const [k, heights] of w.seen) {
    const x = Math.floor((Math.floor(k / 4096) - 1000) / 2), z = Math.floor((k % 4096 - 1000) / 2);
    lowest = Math.min(lowest, ...heights);
    near.add(Math.round(x / 4) + ',' + Math.round(z / 4));
  }
  if (lowest < DEEP + MIST) throw new Error(`the mist begins at ${DEEP + MIST}, and one walks as low as ${lowest}`);
  const reach = new Set(), r = FAR / 4;
  for (const k of near) { const [x, z] = k.split(',').map(Number); for (let a = -r; a <= r; a++) for (let b = -r; b <= r; b++) if (Math.hypot(a, b) <= r) reach.add((x + a) + ',' + (z + b)); }
  let top = 0;
  for (const [k, y] of clouds) {
    const [x, z] = k.split(',').map(Number);
    if (reach.has(Math.round(x / 4) + ',' + Math.round(z / 4))) top = Math.max(top, y);
  }
  if (top >= DEEP) throw new Error(`a cloud lies as high as ${top}, and one is led back from ${DEEP} on`);
  return { lowest, top };
}

module.exports = { PLAN, LONG, SHORT, PLAYER, at, check, falls };
