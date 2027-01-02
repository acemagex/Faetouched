// What a drawing can't judge, to be looked at in the game and never for keeps: `build.js --trial` puts it in. Other colours for a shader
// pack's haze before the castle's own sky (`sky` in `flight.js`). And light in the crowns of the pale and violet trees, in the western
// half alone: the painted ones shine, but the light of lamps is warm and might take the blue from them.
'use strict';
const { WIDE, LOW, FLOOR, hash3 } = require('./grid.js');

/**
 * Since the castle's own sky lies over a shader pack's, `colour` only colours that pack's haze before the land. These look for the one
 * that goes over into the painted sky without an edge. From where each is looked at says UNDER. `only`: nothing to see without a pack.
 */
const SKIES = [
  { name: 'painted', clouds: -300, colour: '223454', light: 0.35, mist: '26438F', only: 'shaders' },
  { name: 'mist', clouds: -300, colour: '26438F', light: 0.35, mist: '26438F', only: 'shaders' },
  { name: 'low', clouds: -300, colour: '10204A', light: 0.35, mist: '26438F', only: 'shaders' },
];
const UNDER = ['outside front', 'outside lake', 'outside under', 'outside below'];

/** In the air at the crowns in the west. */
function crowns(kit) {
  const { g } = kit, N = WIDE * WIDE, leaf = new Set(g.names.map((n, i) => /blue_enchanted_leaves|magic_leaves|jacaranda_leaves/.test(n) ? i : -1)), light = g.number('light[level=11,waterlogged=false]'), put = [];
  for (let i = N; i < g.cells.length - N; i++) {
    if (!leaf.has(g.cells[i])) continue;
    const x = i % WIDE + LOW, z = Math.floor(i / WIDE) % WIDE + LOW, y = Math.floor(i / N) + FLOOR;
    if (x >= 0 || hash3(x, y, z, 480) > 0.05 || kit.isInner(x, y, z)) continue;
    const s = [N, WIDE, -1, 1, -WIDE].find((d) => g.cells[i + d] === 0);
    if (s) put.push(i + s);
  }
  for (const i of put) g.cells[i] = light;
  return put.length;
}

module.exports = { crowns, SKIES, UNDER };
