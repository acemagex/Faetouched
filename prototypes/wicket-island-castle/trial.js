// What a drawing can't judge, to be looked at in the game and never for keeps: `build.js --trial` puts it in. Light in the crowns of the
// pale and violet trees, in the western half alone: the painted ones shine, but the light of lamps is warm and might take the blue from
// them. And brighter light on the clouds of the eastern half.
'use strict';
const { WIDE, LOW, FLOOR, hash3 } = require('./grid.js');
const { CLOUD_LIGHT } = require('./grounds.js');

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

/** Light 10 on the clouds in the east in place of 7. */
function clouds(kit) {
  const { g } = kit, N = WIDE * WIDE, was = g.number(CLOUD_LIGHT), is = g.number('light[level=10,waterlogged=false]');
  let n = 0;
  for (let i = 0; i < (60 - FLOOR) * N; i++) if (g.cells[i] === was && i % WIDE + LOW >= 0) { g.cells[i] = is; n++; }
  return n;
}

module.exports = { crowns, clouds };
