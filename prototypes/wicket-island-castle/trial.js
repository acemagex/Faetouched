// What a drawing can't judge, to be looked at in the game and never for keeps: `build.js --trial` puts it in. Light makes a tree shine, but
// it is warm, and too much of it takes the blue from a thing: strong light at the trees in the middle, faint light at those of the rim.
// The leaves of before in the eastern half. Brighter light on the clouds of that half.
'use strict';
const { WIDE, LOW, hash3, FLOOR } = require('./grid.js');
const { CLOUD_LIGHT } = require('./grounds.js');
const { CROWN_LIGHT } = require('./green.js');

const RIM = 88;

/** Another light in place of `was` wherever `there` says so of x. Gives back how many. */
function lights(kit, was, level, there) {
  const { g } = kit, old = g.number(was), now = g.number(`light[level=${level},waterlogged=false]`);
  let n = 0;
  for (let i = 0; i < g.cells.length; i++) if (g.cells[i] === old && there(i % WIDE + LOW)) { g.cells[i] = now; n++; }
  return n;
}

/** Those that were blue and violet by night alone. */
function leaves(kit) {
  const { g } = kit, to = new Map();
  g.names.slice().forEach((n, i) => {
    if (/:blue_spruce_leaves/.test(n)) to.set(i, [g.number(n.replace('blue_spruce', 'blue_enchanted')), 1]);
    if (/:indigo_jacaranda_leaves/.test(n)) to.set(i, [g.number(n.replace('biomeswevegone:indigo_', 'biomesoplenty:')), 0.5]);
  });
  let n = 0;
  for (let i = 0; i < g.cells.length; i++) {
    const t = to.get(g.cells[i]);
    if (!t || i % WIDE + LOW < 0) continue;
    const x = i % WIDE, z = Math.floor(i / WIDE) % WIDE, y = Math.floor(i / WIDE / WIDE) + FLOOR;
    if (hash3(x >> 1, y >> 1, z >> 1, 481) < t[1]) { g.cells[i] = t[0]; n++; }
  }
  return n;
}

module.exports = { leaves, crowns: (kit) => lights(kit, CROWN_LIGHT, 13, (x) => Math.abs(x) <= RIM), clouds: (kit) => lights(kit, CLOUD_LIGHT, 14, (x) => x >= 0) };
