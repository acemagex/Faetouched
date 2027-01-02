// A map of the bare land, in a second: heights by colour, water, the castle's square, a line every 20 blocks, and how high it stands
// over its own underside. Ways and houses are laid out on it before anything is built.
//   node prototypes/wicket-island-castle/map.js [x,z x,z ...]   -> local/temp/see/map.png, and the height at each place that was asked for
'use strict';
const fs = require('fs');
const path = require('path');
const { shape } = require('./land.js');
const { mix, clamp } = require('./grid.js');
const { writePng } = require('../../tools/png-rgba.js');

const S = 4, R = 165, W = R * 2 * S, blend = (a, b, k) => a.map((v, i) => mix(v, b[i], k));
/** Colours by height, from the lake's shore to the crag's head. */
const SCALE = [[76, [58, 70, 60]], [82, [70, 104, 66]], [92, [104, 138, 74]], [100, [158, 168, 96]], [106, [190, 160, 104]], [114, [232, 222, 210]]];
function colour(h) {
  if (h <= SCALE[0][0]) return SCALE[0][1];
  for (let i = 1; i < SCALE.length; i++) if (h <= SCALE[i][0]) return blend(SCALE[i - 1][1], SCALE[i][1], (h - SCALE[i - 1][0]) / (SCALE[i][0] - SCALE[i - 1][0]));
  return SCALE.at(-1)[1];
}

const { tops, over } = shape(), px = Buffer.alloc(W * W * 4), at = (x, z) => tops.get(x + ',' + z), falls = new Set(over.map((o) => o.x + ',' + o.z));
for (let j = 0; j < W; j++) for (let i = 0; i < W; i++) {
  const x = Math.floor(i / S) - R, z = Math.floor(j / S) - R, l = at(x, z);
  let c = falls.has(x + ',' + z) ? [150, 210, 255] : [22, 26, 48];
  if (l) {
    const w = at(x - 1, z - 1) ?? l;
    c = l.wet !== undefined ? l.drop ? [190, 225, 255] : blend([70, 130, 220], [30, 60, 150], clamp((l.wet - l.top) / 6)) : blend(colour(l.top), (l.top - w.top) > 0 ? [255, 255, 255] : [0, 0, 0], Math.min(0.5, Math.abs(l.top - w.top) * 0.13));
    if (Math.abs(x) === 71 && z >= -85 && z <= 49 || (z === -85 || z === 49) && Math.abs(x) <= 71) c = [200, 40, 60];
  }
  if (x % 20 === 0 && i % S === 0 || z % 20 === 0 && j % S === 0) c = blend(c, x === 0 && i % S === 0 || z === 0 && j % S === 0 ? [255, 90, 90] : [255, 255, 255], 0.28);
  px.set([...c.map(Math.round), 255], (j * W + i) * 4);
}
const to = path.join(__dirname, '../../local/temp/see');
fs.mkdirSync(to, { recursive: true });
fs.writeFileSync(path.join(to, 'map.png'), writePng({ w: W, h: W, px }));
const all = [...tops.values()], wet = all.filter((l) => l.wet !== undefined);
console.log(`${tops.size} places, ${wet.length} of them water; ground from ${Math.min(...all.map((l) => l.top))} to ${Math.max(...all.map((l) => l.top))}, underside down to ${Math.min(...all.map((l) => l.under))}; ${over.length} places where water leaves the island`);
for (const a of process.argv.slice(2)) { const l = at(...a.split(',').map(Number)); console.log(a, l ? `${l.wet ?? l.top}${l.wet !== undefined ? ' water' : ''}, under ${l.under}, ${l.inn.toFixed(1)} from the coast` : 'sky'); }
