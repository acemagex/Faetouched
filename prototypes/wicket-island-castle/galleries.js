// The five long galleries in the walls, each with a thread that leads along it: pictures, cloths, a winter garden, lamps, and the moon
// from new to full and back again. A wall is four blocks wide inside, and its ceiling seven high, so all hangs over people's heads.
'use strict';
const { hash } = require('./grid.js');
const { LAMP } = require('./palette.js');
const { LEAF } = require('./green.js');
const { Space, gallery, lamps, PICTURES } = require('./signs.js');
const piece = require('./pieces.js');

const KEEPS = '[distance=1,persistent=true,waterlogged=false]', STAR = 'end_rod[facing=down]', BLUE = 'create:polished_cut_asurine', GOLD = 'betternether:cincinnasite_block';

/** Calls `f(a, b, o)` for each place, `a` along the gallery from its middle and `b` across it from 0. */
function along(o, f) {
  const long = o.r.a > o.r.b, across = [...new Set([...o.cells.values()].map((c) => long ? c.z : c.x))].sort((p, q) => p - q);
  for (const c of o.cells.values()) f(long ? c.x - o.x : c.z - o.z, across.indexOf(long ? c.z : c.x), c.x - o.x, c.z - o.z, across.length);
}

const WHAT = {
  'Front gallery, west': (kit, o, { list, whole }) => gallery(kit, o.r, list, whole, PICTURES, 2),
  // cloths right across, blue and gold by turns with white and pale blue
  'Front gallery, east': (kit, o) => along(o, (a, b, dx, dz, wide) => {
    const k = ((a % 8) + 8) % 8, edge = b === 0 || b === wide - 1;
    if (k !== 2 && k !== 6) return;
    o.put(dx, 6, dz, k === 2 ? 'blue_wool' : 'white_wool');
    o.put(dx, 5, dz, k === 2 ? edge ? 'yellow_wool' : 'blue_wool' : edge ? 'light_blue_wool' : 'white_wool');
  }),
  // leaves under the ceiling, berries that hang out of them, moss between the flags
  'West gallery': (kit, o, { list }) => {
    along(o, (a, b, dx, dz, wide) => {
      const k = ((a % 6) + 6) % 6, n = hash(dx + 60, dz + 60, 390);
      if (k < 3 && b > 0 && b < wide - 1 || n < 0.3) { o.put(dx, 6, dz, (x, y, z) => LEAF[a % 12 < 6 && a >= 0 || a < -6 ? 'deep' : 'violet'](x, y, z) + KEEPS); if (n < 0.22) piece.strand(kit, o.x + dx, o.y + 5, o.z + dz, 1 + (n < 0.1), n < 0.16); }
    });
    for (const s of list) { const n = hash(s.x + 70, s.z + 70, 391); if (n < 0.5 && piece.free(kit, s.x, o.y + 1, s.z)) { s.taken = true; kit.set(s.x, o.y + 1, s.z, n < 0.34 ? (x, y, z) => LEAF[n < 0.15 ? 'moon' : 'deep'](x, y, z) + KEEPS : 'flowering_azalea'); } }
    piece.meadow(kit, [o.x - 3, o.z - 16, o.x + 3, o.z + 16], o.y, 0.5, 392);
  },
  'East gallery': (kit, o) => lamps(undefined, 0.34, 5)(o),
  // eight phases in the floor, of light; stars over them
  'Back gallery': (kit, o) => along(o, (a, b, dx, dz, wide) => {
    if (hash(dx + 120, dz + 120, 393) < 0.12) o.put(dx, 6, dz, STAR);
    const i = Math.round((a + 42) / 12), c = a + 42 - i * 12 + 2;
    if (i < 0 || i > 7 || c < -1 || c > 4 || wide !== 4) return;
    const corner = (c === 0 || c === 3) && (b === 0 || b === 3), lit = i < 4 ? c > 3 - i : c < 8 - i;
    kit.set(o.x + dx, o.y, o.z + dz, c < 0 || c > 3 ? GOLD : corner ? BLUE : i && lit ? LAMP.pale : 'create:cut_asurine');
  }),
};

function galleries(kit, { floorOf, slots, whole }) {
  for (const [name, f] of Object.entries(WHAT)) {
    const r = kit.rooms.find((q) => q.name === name);
    if (!r) throw new Error('no gallery of that name: ' + name);
    const cells = floorOf(kit, r);
    f(kit, new Space(kit, r, cells), { list: slots(kit, r, cells), whole });
  }
}

module.exports = { galleries };
