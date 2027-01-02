// What the hidden trial of Wicket looks at in this castle (`prototypes/wicket-title`, `run.js pack named`): a view of every room and of
// every place outside, and a way through free air from the gate to the boat and from there over the edge. `build.js` writes it beside the
// castle's file.
'use strict';
const { VIEWS } = require('./eye.js');
const { place } = require('./sheet.js');
const { LAKE, BOAT } = require('./land.js');
const shore = require('./shore.js');

/** Views from outside that say how the whole looks. The others of `eye.js` stand in rooms, which come by themselves. */
const WHOLE = ['front', 'moon', 'above', 'east', 'west', 'back', 'under', 'gate', 'forecourt', 'grotto', 'lake', 'landing', 'mill', 'crag', 'north', 'north_court', 'pool', 'stones', 'islet', 'below', 'west_court'];

/** What is looked at once more without a shader pack. */
const PLAIN = ['outside front', 'outside moon', 'outside mill', 'outside lake', 'outside below', 'outside west'];

/** Whether somebody fits there: 0.6 wide, 1.8 high. Water is no hindrance. */
const fits = (w, [x, y, z]) => [[-0.3, -0.3], [0.3, -0.3], [-0.3, 0.3], [0.3, 0.3]].every(([a, b]) => [0.02, 0.9, 1.78].every((h) => { const k = w.kind(Math.floor(x + a), Math.floor(y + h), Math.floor(z + b)); return k !== undefined && (k === 'wet' || !k.length); }));

function free(w, name, points) {
  for (let i = 1; i < points.length; i++) {
    const a = points[i - 1], b = points[i], n = Math.ceil(Math.hypot(...a.map((v, k) => b[k] - v)) * 4);
    for (let k = 0; k <= n; k++) { const p = a.map((v, j) => v + (b[j] - v) * k / n); if (!fits(w, p)) throw new Error(`${name}: no room at ${p.map((v) => v.toFixed(1))}`); }
  }
  return points;
}

/** @param w a walker that has been everywhere, in the castle with its gate open and without the boat's stand-in; @param more further views, seen without a shader pack too */
function tour(kit, w, more = []) {
  const views = [...WHOLE.map((n) => ({ name: 'outside ' + n, ...VIEWS[n] })), ...more, ...kit.rooms.map((r) => ({ name: r.name, ...place(w, r) }))].map((v) => Object.fromEntries(['name', 'x', 'y', 'z', 'yaw', 'pitch', 'fov'].map((k) => [k, typeof v[k] === 'number' ? Math.round(v[k] * 100) / 100 : v[k]])));
  const boat = shore.BOATS[0];
  // as near to the boat as one comes on foot: a hand reaches three blocks
  const near = [];
  for (const [k, heights] of w.seen) {
    const x = (Math.floor(k / 4096) - 1000) / 2, z = (k % 4096 - 1000) / 2, h = heights.find((v) => Math.abs(v - LAKE.y - 1) < 1.1), far = Math.hypot(x - boat.x, z - boat.z);
    if (h !== undefined && far < 6) near.push([far, [x, h, z]]);
  }
  near.sort((a, b) => a[0] - b[0]);
  if (!near.length || near[0][0] > 3.2) throw new Error(`nobody reaches the boat on foot: ${near.length ? near[0][0].toFixed(1) + ' blocks are left' : 'no way leads there'}`);
  const [far, stand] = near[0], y = stand[1];
  return {
    views, plain: [...PLAIN, ...more.map((m) => m.name)], boat: [boat.x, boat.y, boat.z], far,
    way: free(w, 'the way to the boat', [[0.5, 102, 51], [0.5, 106, 54], [0.5, 106, 67], [stand[0], y + 4, stand[2]], [stand[0], y + 0.1, stand[2]]]),
    over: free(w, 'the way over the edge', [[BOAT.x, LAKE.y + 1.1, BOAT.z + 9], [BOAT.x, LAKE.y + 1.1, 112]]),
  };
}

module.exports = { tour };
