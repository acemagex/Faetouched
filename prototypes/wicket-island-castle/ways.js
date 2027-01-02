// How one gets about in the castle: doors, stairs, galleries and bridges, and the list of its rooms. `walk.js` proves that a player
// reaches each of them on foot without a jump. What the rooms look like is in `rooms.js`.
//
//   Storeys: 78 grotto, 88 undercroft and crypt, 100 courts and halls, 108 galleries behind the row of windows, 116 walk on the walls;
//   in the middle 114, 126, 136 and the terrace 146; then the cradle of the ring 160, the tall tower to 226, the keep 226 and 234.
'use strict';
const { PART, slab, stairs } = require('./palette.js');
const { Kit, RAIL, OUT, ALL } = require('./kit.js');
const { G, WALL, ROUND, RING, TALL, WILD, KEEP, TURRET, ringAt } = require('./castle.js');

const LB = 'createdeco:long_blue_bricks', deg = Math.PI / 180;
/** An angle on the west side, and its mirror on the east side. */
const turn = (s, a) => s < 0 ? a : 180 - a;
const towards = (x, z, u, v) => Math.atan2(v - z, u - x) / deg;

/** The gate towers are stairs from the spring's grotto up to the lookouts; between them lies the gallery under the rose window. */
function gate(kit) {
  for (const s of [-1, 1]) {
    const x = s * 16, z = 42;
    // the joint between aisle, gallery and tower
    kit.fill(s * 11, 90, 34, s * 17, 117, 37, (a, b, c) => kit.g.empty(a, b, c) ? PART.wall(a, b, c) : undefined);
    for (let a = 11; a <= 17; a++) for (let c = 34; c <= 37; c++) if (a > 12) kit.roof(s * a, 118, c);
    kit.round(x, z, 4, (a, c) => { for (let y = s < 0 ? 79 : 89; y < 132; y++) if (y !== G) kit.set(a, y, c, 'air'); });
    kit.disc(x, z, 4, s < 0 ? 78 : 88, PART.floor);
    const stops = [{ y: 88, at: turn(s, 285) }, { y: G, at: turn(s, 262), flat: 62 }, { y: 108, at: turn(s, 236), flat: 38 }, { y: 116, at: turn(s, 202) }, { y: 132, at: turn(s, 20) }];
    if (s < 0) stops.unshift({ y: 78, at: 27, flat: 35 });
    kit.spiral({ x, z, rin: 2.35, rout: 4, stops, way: s < 0 ? 1 : -1, string: true });
    kit.way(s * 12.5, 31, s * 15, 38.5, G);
    kit.way(s * 12.5, 31, s * 15, 38.5, 108);
    kit.arch({ x: s * 8, z: 39, y: G + 1, dir: s < 0 ? 'e' : 'w', wide: 3, high: 4, deep: 5 });
    // steps from the aisle's gallery up to the rose
    kit.clear(s * 9, 109, 34, s * 10, 116, 37);
    kit.fill(s * 9, 108, 34, s * 10, 108, 37, PART.floor);
    kit.way(s * 13, 34.5, s * 9.5, 35, 108, { wide: 2.4 });
    kit.stair({ x: s < 0 ? -9 : 10, z: 38, dir: 's', wide: 2, y0: 108, y1: 112 });
    for (let c = 34; c <= 41; c++) kit.set(s * 8, 113, c, RAIL);
    kit.room(s < 0 ? 'West lookout' : 'East lookout', 'a small room behind tall windows over the gate, for one who watches', x, 132, z, 4);
  }
  for (let x = -8; x <= 8; x++) kit.set(x, 113, 34, RAIL);
  kit.clear(-10, 130, 34, 10, 130, 44);
  kit.room('Porch', 'the gate hall: greeting, the gate\'s leaves rest here', 0, G, 38, [8, 4]);
  kit.room('Rose gallery', 'a stage for a great thing under the rose window, seen from the whole hall', 0, 112, 39, [10, 5]);
}

/** The hall's aisles lead north into the round house, below and above; over the door a great opening shows the room behind it. */
function hall(kit) {
  const inside = (x, z) => Math.hypot(x - ROUND.x, z - ROUND.z) <= 16.35;
  for (const s of [-1, 1]) {
    for (let x = 7; x <= 16; x++) for (let z = -11; z <= -3; z++) {
      if (inside(s * x, z)) continue;
      for (let y = 90; y <= 118; y++) if (kit.g.empty(s * x, y, z)) kit.set(s * x, y, z, PART.wall);
      kit.roof(s * x, 119, z);
    }
    for (const y of [G, 108]) {
      kit.way(s * 12, 1, s * 12, -11, y);
      kit.arch({ x: s * 12, z: -1, y: y + 1, dir: 's', wide: 3, high: 4, deep: 2 });
    }
    // the gallery's balustrade, standing out a little between the pillars
    for (let z = 2; z <= 30; z++) if (((z - 5 + 70) % 7 + 7) % 7 < 3 || ((z - 5 + 70) % 7 + 7) % 7 > 4) kit.set(s * 9, 109, z, RAIL);
    kit.room(s < 0 ? 'West aisle' : 'East aisle', 'stalls and niches along the great hall', s * 12.5, G, 16, [2, 16]);
    kit.room(s < 0 ? 'West hall gallery' : 'East hall gallery', 'pictures, trophies, a walk over the hall', s * 12.5, 108, 16, [2, 16]);
  }
  kit.arch({ x: 0, z: -1, y: 115, dir: 's', wide: 7, high: 9, deep: 3, frame: PART.pale });
  kit.fill(-3, 114, -3, 3, 114, -1, PART.floor);
  for (let x = -3; x <= 3; x++) kit.set(x, 115, -1, RAIL);
  kit.room('Great hall', 'arrival, the door of worlds, gatherings', 0, G, 17, [8, 16]);
}

/** Below the courts: a pillared undercroft, the crypt with the falling water, and the spring. */
function below(kit) {
  const { x, z } = ROUND;
  kit.clear(-12, 89, 3, 12, 96, 30);
  kit.fill(-12, 88, 3, 12, 88, 30, PART.floor);
  for (const s of [-1, 1]) kit.way(s * 10, 28, s * 14.5, 38.5, 88);
  kit.round(x, z, 12, (a, b) => { for (let y = 89; y <= 97; y++) kit.set(a, y, b, 'air'); kit.set(a, 88, b, PART.floor); });
  kit.way(0, 4, 0, -9, 88);
  kit.way(0, 29, 0, 46, 88);
  // the gate tower's foot opens on the bank of the spring
  kit.way(-13, 43.5, -6.5, 49.5, 78, { floor: PART.rock });
  kit.room('Undercroft', 'stores, casks, a market below ground', 0, 88, 16, [12, 13]);
  kit.room('Crypt of the well', 'a quiet place round the falling water, for secrets and old things', x, 88, z, 12);
  kit.room('Grotto of the spring', 'water, moss and fish under the gate', -5, 78, 52, 4);
}

/** The round house: one stair after the other along its wall, from the hall of the well up to the terrace under the ring. */
function round(kit) {
  const { x, z } = ROUND, o = { x, z, rin: 13.35, rout: 16, flat: [6, 6], free: 4 };
  kit.round(x, z, 16, (a, b, dx, dz) => {
    const d = Math.hypot(dx, dz), t = Math.atan2(dz, dx) / deg;
    if (b > -4 || d <= 12.35 || t < -12 && t > -174) return;
    kit.set(a, 108, b, PART.floor);
    if (d <= 13.35) kit.set(a, 109, b, RAIL);
  });
  kit.flight({ ...o, from: 262, to: 184, y0: G, y1: 108 });
  kit.flight({ ...o, from: 350, to: 288, y0: 108, y1: 114 });
  kit.flight({ ...o, from: 200, to: 310, y0: 114, y1: 126 });
  kit.flight({ ...o, from: 40, to: 134, y0: 126, y1: 136 });
  kit.flight({ ...o, from: 200, to: 294, y0: 136, y1: 146 });
  for (const s of [-1, 1]) for (const y of [G, 108]) kit.way(s * 12, -2, s * 12, -10, y);
  // the well: a basin, and the water that falls through the floor into the crypt
  kit.round(x, z, 4, (a, b, dx, dz) => {
    const d = Math.hypot(dx, dz);
    kit.set(a, G, b, d <= 3.35 ? 'water[level=0]' : PART.pale);
    kit.set(a, 99, b, d < 0.5 ? 'water[level=8]' : PART.pale);
    if (d > 3.35) kit.set(a, G + 1, b, PART.pale);
  });
  for (let y = 89; y <= 98; y++) kit.set(x, y, z, 'water[level=8]');
  kit.round(x, z, 3, (a, b, dx, dz) => { kit.set(a, 88, b, Math.hypot(dx, dz) <= 2.35 ? 'water[level=0]' : PART.pale); kit.set(a, 87, b, PART.dark); });
  kit.spiral({ x: -8, z: -12, core: PART.dark, stops: [{ y: 88, at: 315 }, { y: G, at: 45 }] });
  // to the garden in the north
  kit.arch({ x, z: z - 18, y: G + 1, dir: 'n', wide: 3, high: 3, deep: 3 });
  kit.room('Hall of the Moonwell', 'the heart of the castle: every way crosses here', x, G, z, 16);
  kit.room('Moonwell balcony', 'a gallery round the well', x, 108, z, 16);
  kit.room('Round table', 'council, maps, the modpack\'s guide; it looks down on the great hall', x, 114, z, 16);
  kit.room('Wheel archive', 'the wheel and its worlds, shelves round the wall', x, 126, z, 16);
  kit.room('Observatory', 'stars and moon, a great instrument', x, 136, z, 16);
  kit.room('Ring terrace', 'an open garden at the foot of the ring', x, 146, z, 17);
  // behind the ring a stair of stone climbs to its cradle
  for (let i = -15; i <= 13; i++) for (let c = z - 1; c <= z + 1; c++) {
    const level = 147 + Math.round((i + 15) / 28 * 28) / 2;
    for (let y = 147; y < level - 1; y++) kit.set(i, y, c, PART.main);
    kit.step(i, c, level, undefined, 4);
    if (c === z - 1) { kit.set(i, Math.floor(level) - 1, c - 1, PART.main); for (let y = 147; y < level - 1; y++) kit.set(i, y, c - 1, PART.main); kit.set(i, Math.floor(level), c - 1, RAIL); }
  }
  for (let i = -6; i <= 19; i++) for (let c = z - 1; c <= -10; c++) {
    const d = Math.hypot(i - RING.x, 160 - RING.y), t = Math.atan2(160 - RING.y, i - RING.x);
    if (c < -18 && i < 13) continue;
    if (c < -18 || d < 41.4 && d >= ringAt(t).near - 2.5) {
      kit.set(i, 160, c, PART.floor);
      for (let y = 161; y <= 165; y++) kit.set(i, y, c, 'air');
    }
  }
  kit.room('Cradle of the moon', 'the garden in the ring itself, the moon right overhead', 6, 160, -14, [12, 4]);
}

/** The two arms of the round house, with doors to both courts, and on to the towers that hold the ring. */
function arms(kit) {
  for (const s of [-1, 1]) {
    for (const y of [G, 114, 126]) {
      kit.way(s * 13, -17, s * 20, -17, y, { wide: 5, high: 5 });
      if (s < 0) kit.way(-27, -19.5, -34, -24.5, y); else kit.way(27, -19.5, 34, -22.5, y);
    }
    for (const dir of ['s', 'n']) kit.arch({ x: s * 24, z: dir === 's' ? -9 : -25, y: G + 1, dir, wide: 3, high: 5, deep: 2 });
    kit.room(s < 0 ? 'Armoury' : 'Potting hall', s < 0 ? 'racks, stands, a smith\'s corner' : 'plants in pots, seeds, a way to the glass house', s * 24, G, -17, [6, 6]);
    kit.room(s < 0 ? 'Gallery of portraits' : 'Music room', s < 0 ? 'pictures of who lives here' : 'a stage, seats, tall windows', s * 24, 114, -17, [6, 6]);
    kit.room(s < 0 ? 'West loft' : 'East loft', 'a warm room under the roof', s * 24, 126, -17, [6, 6]);
  }
}

/** The tall tower: a room on every storey, a stair turret beside it, doors into the ring, and the bridge to the keep. */
function tall(kit) {
  const { x, z } = TALL, tx = x - 9, tz = z + 3, a = towards(tx, tz, x, z), c = Math.cos(a * deg), s = Math.sin(a * deg);
  const names = {
    100: ['Foot of the tall tower', 'a cloakroom, a guide who knows the way up'], 114: ['Cartographer', 'maps and travels'], 126: ['Alchemist', 'brews and bottles'], 138: ['Clockwork room', 'gears, Create'],
    150: ['Aviary', 'birds and letters'], 161: ['Guest room', 'a bed with a view'], 171: ['Lower sickle door', 'the way into the ring'], 182: ['Middle sickle door', 'the way to the balcony'], 193: ['Upper sickle door', 'the turret\'s last stop'],
    204: ['Star reader', 'charts on the walls'],
  };
  const floors = [G, 114, 126, 138, 150, 161, 171, 182, 193];
  kit.spiral({ x: tx, z: tz, core: PART.dark, stops: floors.map((y) => ({ y, at: a })) });
  for (const y of floors) kit.way(tx + c * 3.4, tz + s * 3.4, x - c * 4.6, z - s * 4.6, y, { wide: 2, high: 3 });
  for (const [y, [n, use]] of Object.entries(names)) kit.room(n, use, x, Number(y), z, 5);
  // higher up the stairs run inside
  kit.round(x, z, 7, (p, q) => {
    for (let y = 215; y <= 231; y++) kit.set(p, y, q, y === 226 ? PART.floor : 'air');
    kit.set(p, 214, q, PART.floor);
  });
  kit.flight({ x, z, rin: 3.35, rout: 5, from: 200, to: 495, y0: 193, y1: 204, flat: [18, 20] });
  kit.flight({ x, z, rin: 3.35, rout: 5, from: 135, to: 407, y0: 204, y1: 214, flat: [20, 20] });
  kit.flight({ x, z, rin: 5.35, rout: 7, from: 60, to: 290, y0: 214, y1: 226, flat: [12, 14] });
  kit.room('Astronomer\'s hall', 'the highest great room, windows to all sides', x, 214, z, 7);
  kit.room('Bridge room', 'under the spire, the bridge to the keep begins here', x, 226, z, 7);
  // rooms in the thick of the ring, each behind a door of the tower
  for (const [y, n, use] of [[171, 'Lower sickle', 'a hidden room in the stone of the ring'], [182, 'Middle sickle', 'its balcony hangs before the moon'], [193, 'Upper sickle', 'a hidden room in the stone of the ring']]) {
    for (let j = y; j <= y + 5; j++) for (let i = -39; i <= -14; i++) {
      const d = Math.hypot(i - RING.x, j - RING.y), { near, far } = ringAt(Math.atan2(j - RING.y, i - RING.x));
      if (d < near + 2.2 || d > far - 2.2) continue;
      for (let k = -3; k <= 3; k++) kit.set(i, j, RING.z + k, j === y ? PART.floor : 'air');
    }
    kit.way(-35.5, -23.5, -33.5, -16.5, y);
    kit.room(n, use, -29, y, RING.z, [7, 3]);
  }
  kit.flare(-20, RING.z, 1, 3.4, 178, 182, PART.pale);
  kit.round(-20, RING.z, 3.4, (p, q, dx, dz, edge) => { if (edge && p > -23) kit.set(p, 183, q, RAIL); });
  kit.way(-28, RING.z, -20, RING.z, 182);
  kit.room('Moon balcony', 'the moon so near that one could touch it', -20, 182, RING.z, 3);
}

/** The wild tower: one green shaft, with three nests in it, up to the garden in its broken crown and over the vines to the turret. */
function wild(kit) {
  const { x, z, top } = WILD, crown = top - 7, door = 153, nests = [138, 149, 160];
  kit.round(x, z, 4.5, (a, b) => { for (let y = G + 1; y < crown; y++) kit.set(a, y, b, 'air'); });
  kit.spiral({ x, z, rin: 2.9, rout: 4.5, stops: [G, 114, 126, ...nests].map((y) => ({ y, at: door })).concat({ y: crown, at: 325 }), way: -1, string: true });
  for (const y of nests) kit.round(x, z, 2.9, (a, b, dx, dz) => {
    const t = Math.atan2(dz, dx) / deg, rim = Math.hypot(dx, dz) > 1.9;
    kit.set(a, y, b, PART.floor);
    kit.set(a, y + 1, b, rim && Math.abs(t - door) > 28 ? RAIL : 'air');
    for (let j = 2; j < 5; j++) kit.set(a, y + j, b, 'air');
  });
  const names = ['Lower nest', 'Middle nest', 'Upper nest'];
  nests.forEach((y, i) => kit.room(names[i], 'a round seat in the green shaft', x, y, z, 2.5));
  kit.room('Green shaft', 'a tower given over to plants', x, G, z, 4.5);
  kit.way(x + 3, z - 2.5, x + 6.5, z - 5.5, crown, { high: 5 });
  kit.room('Crown garden', 'an open garden where the tower\'s top fell, round its tree', x, crown, z, 5);
  const t = TURRET;
  kit.bridge({ points: [[x + 6, z - 5], [x + 10, z - 9], [54, -34], [61, -27], [t.x, t.z - 5]], y0: crown + 1, y1: t.floor + 1, wide: 4.6, deck: 'spruce_planks', rail: 'spruce_fence[north=false,south=false,east=false,west=false,waterlogged=false]', skip: (a, b) => Math.hypot(a - x, b - z) < 5 || Math.hypot(a - t.x, b - t.z) < 4 });
  kit.way(t.x, t.z - 4, t.x, t.z - 1, t.floor, { high: 3 });
  kit.room('Hanging turret', 'the castle\'s secret: a reward for whoever crosses the vines', t.x, t.floor, t.z, 3);
}

function keep(kit) {
  const { x0, x1, z0, z1, floor } = KEEP, mz = (z0 + z1) / 2;
  // the landing between tower and bridge, on a foot of its own
  kit.flare(-31, -18, 1, 3.6, floor - 6, floor, PART.main);
  kit.round(-31, -18, 3.6, (a, b, dx, dz, edge) => { kit.set(a, floor, b, PART.floor); if (edge && kit.g.empty(a, floor + 1, b)) kit.set(a, floor + 1, b, RAIL); });
  kit.way(-34, -22.5, -31, -18, floor);
  kit.way(-31, mz - 0.5, x0 + 3, mz, floor);
  kit.clear(x0 + 3, 240, z0 + 2, x1 - 3, 240, z1 - 2);
  for (const [cx, cz] of [[x0, z1], [x1, z1], [x0, z0], [x1, z0]]) for (const y of [floor, floor + 8]) {
    const sx = cx === x0 ? 1 : -1, sz = cz === z0 ? 1 : -1;
    kit.way(cx, cz, cx + 3.5 * sx, cz + 3.5 * sz, y, { wide: 1.9, high: 3 });
  }
  kit.stair({ x: x0 + 3, z: z0 + 2, dir: 'e', wide: 2, y0: floor, y1: floor + 8, fill: false });
  for (let x = x0 + 3; x <= x0 + 10; x++) kit.set(x, floor + 9, z0 + 4, RAIL);
  kit.room('Keep hall', 'who rules the castle sits here', -5, floor, mz, [8, 6]);
  kit.room('Star chamber', 'the highest room, open to its roof', -5, floor + 8, mz, [8, 6]);
}

/** Towers and walls round the courts: vaulted way, gallery and walk all go round without a break. */
function walls(kit) {
  const levels = [G, 108, 116], X = WALL.x;
  for (const s of [-1, 1]) for (const y of levels) {
    kit.way(s * 55, 40, s * 50, 40, y);
    kit.way(s * 19.5, 40, s * 25, 40, y);
    kit.way(s * X, 34, s * X, 28, y);
    kit.way(s * X, -12.5, s * X, -6, y);
    kit.way(s * X, -23.5, s * X, -30, y);
    kit.way(s * X, -70, s * X, -64, y);
    kit.way(s * 55, -76, s * 50, -76, y);
  }
  const corners = [
    { x: -X, z: 40, tx: -71, tz: 45, floors: [G, 108, 116, 124, 132, 140], names: [['Gardener\'s room', 'tools, seeds, a bench'], ['Weaver\'s room', 'looms, Heddle'], ['Mapmaker\'s shop', 'trade'], ['Lantern maker', 'light in all colours'], ['West watch', 'windows to three sides'], ['Southwest spire', 'a room in the roof']] },
    { x: X, z: 40, tx: 71, tz: 44, floors: [G, 108, 116, 124, 132], names: [['Healer\'s room', 'herbs, beds'], ['Painter\'s room', 'colours, glass'], ['Beekeeper', 'honey and wax'], ['East watch', 'windows to three sides'], ['Southeast spire', 'a room in the roof']] },
    { x: -X, z: -76, tx: -71, tz: -80, floors: [G, 108, 116, 124, 132, 140, 148], names: [['Mill', 'grain, stones'], ['Potter', 'clay, kilns'], ['Brewer', 'copper and barley'], ['Toy maker', 'small things'], ['Dream room', 'cushions, quiet'], ['North watch', 'the wild side of the island'], ['Northwest spire', 'a room in the roof']] },
    { x: X, z: -76, tx: 71, tz: -80, floors: [G, 108, 116, 124, 132, 140], names: [['Stone cutter', 'blocks of every kind'], ['Jeweller', 'gems'], ['Enchanter', 'books and light'], ['Collector', 'cases and shelves'], ['Storm watch', 'weather'], ['Northeast spire', 'a room in the roof']] },
  ];
  for (const c of corners) {
    const a = towards(c.tx, c.tz, c.x, c.z), cs = Math.cos(a * deg), sn = Math.sin(a * deg), top = c.floors[c.floors.length - 1];
    kit.round(c.x, c.z, 7, (x, z) => { kit.set(x, top, z, PART.floor); kit.set(x, top + 1, z, 'air'); });
    kit.spiral({ x: c.tx, z: c.tz, core: PART.dark, stops: c.floors.map((y) => ({ y, at: a })) });
    for (const y of c.floors) kit.way(c.tx + cs * 3.4, c.tz + sn * 3.4, c.tx + cs * 5, c.tz + sn * 5, y, { wide: 2, high: 3 });
    // into the court
    const ix = Math.sign(-c.x), iz = c.z > 0 ? -1 : 1;
    kit.way(c.x + ix * 4, c.z + iz * 4, c.x + ix * 10, c.z + iz * 10, G);
    c.names.forEach(([n, use], i) => kit.room(n, use, c.x, c.floors[i], c.z, 7));
  }
  for (const s of [-1, 1]) {
    const x = s * (X + 1), z = -18;
    for (const [y0, y1] of [[G, 108], [108, 116], [116, 124]]) kit.flight({ x, z, rin: 4.35, rout: 6, from: 270, to: s < 0 ? 90 : 450, y0, y1, flat: [13, 13] });
    kit.way(s * 59, z, s * 52, z, G);
    for (const [y, n] of [[G, 'guard room'], [108, 'guard\'s hall'], [116, 'bell room'], [124, 'pigeon loft']]) kit.room((s < 0 ? 'West ' : 'East ') + n, 'a room on the way along the walls', x, y, z, 6);
    // a postern to the meadow outside
    kit.way(s * 68, 6, s * 57, 6, G);
    kit.way(s * 40, -82, s * 40, -71, G);
    kit.room(s < 0 ? 'West gallery' : 'East gallery', 'a long walk behind lit windows', s * 61.5, 108, 11, [2, 15]);
    kit.room(s < 0 ? 'Front gallery, west' : 'Front gallery, east', 'a long walk behind lit windows', s * 37, 108, 39.5, [14, 2]);
  }
  kit.room('Back gallery', 'the longest walk of the castle', 0, 108, -76, [50, 2]);
  kit.room('Walk on the walls', 'round the whole castle under the sky', 37, 116, 40, [14, 3]);
}

function houses(kit) {
  // the house of books: an upper gallery round an open middle, and a covered bridge to the wall
  kit.clear(-48, 108, 3, -42, 108, 17);
  for (let z = 2; z <= 18; z++) for (const x of [-49, -41]) kit.set(x, 109, z, RAIL);
  for (let x = -48; x <= -42; x++) for (const z of [2, 18]) kit.set(x, 109, z, RAIL);
  kit.stair({ x: -52, z: 20, dir: 'n', wide: 2, y0: G, y1: 108 });
  for (let z = 13; z <= 20; z++) kit.set(-50, 109, z, RAIL);
  kit.arch({ x: -36, z: 14, y: G + 1, dir: 'e', wide: 3, high: 4, deep: 2 });
  kit.arch({ x: -45, z: -6, y: G + 1, dir: 'n', wide: 3, high: 4, deep: 2 });
  link(kit, -57, -55, 6);
  kit.way(-61, 6, -51.5, 6, 108);
  kit.room('Library', 'books to the roof, a reading table, the pack\'s lore', -45, G, 9, [7, 13]);
  kit.room('Library gallery', 'desks between shelves', -45, 108, 9, [7, 13]);
  // the chapel: one high room with a loft in the south
  kit.clear(37, 108, 4, 49, 108, 17);
  for (let x = 37; x <= 47; x++) kit.set(x, 109, 18, RAIL);
  kit.stair({ x: 49, z: 10, dir: 's', wide: 2, y0: G, y1: 108 });
  kit.arch({ x: 35, z: 11, y: G + 1, dir: 'w', wide: 3, high: 4, deep: 2 });
  kit.arch({ x: 43, z: 26, y: G + 1, dir: 's', wide: 3, high: 5, deep: 2 });
  link(kit, 52, 57, 22);
  kit.way(61, 22, 47, 22, 108);
  kit.room('Chapel of stars', 'a high quiet room, a showpiece at its end', 43, G, 13, [6, 10]);
  kit.room('Chapel loft', 'over the chapel, next to the wall\'s gallery', 42, 108, 21, [5, 3]);
  // the long house: kitchen, tavern and smithy, rooms over them, and one long loft
  for (const x of [-12, 12]) {
    kit.fill(x, G + 1, -72, x, 117, -62, PART.main);
    for (const y of [G, 108]) kit.way(x - 1, -67, x + 1, -67, y);
  }
  kit.fill(-32, 118, -72, 32, 118, -62, PART.beam);
  for (const x of [-18, 6, 18]) {
    kit.arch({ x, z: -60, y: G + 1, dir: 's', wide: 3, high: 4, deep: 2 });
    kit.arch({ x, z: -74, y: G + 1, dir: 'n', wide: 3, high: 4, deep: 2 });
    kit.arch({ x, z: -74, y: 109, dir: 'n', wide: 3, high: 4, deep: 2 });
  }
  kit.stair({ x: -11, z: -63, dir: 'n', wide: 2, y0: G, y1: 108, fill: false });
  for (let z = -70; z <= -63; z++) kit.set(-9, 109, z, RAIL);
  kit.stair({ x: 10, z: -63, dir: 'n', wide: 2, y0: 108, y1: 118, fill: false });
  for (let z = -70; z <= -63; z++) for (const x of [9, 12]) kit.set(x, 119, z, RAIL);
  for (const x of [10, 11]) kit.set(x, 119, -62, RAIL);
  for (const [n, use, x, y, a] of [['Kitchen', 'ovens, Farmer\'s Delight', -22, G, 9], ['Tavern', 'tables, a hearth, company', 0, G, 11], ['Smithy', 'forge, anvils, wheels', 22, G, 9], ['West chambers', 'beds for guests', -22, 108, 9], ['Common room', 'games, a fireplace', 0, 108, 11], ['Workshop', 'benches and machines', 22, 108, 9], ['Long loft', 'room for something very long', 0, 118, 31]]) kit.room(n, use, x, y, -67, [a, 5]);
}

/** A covered bridge at the gallery's height between a house and the wall. */
function link(kit, x0, x1, z) {
  for (let x = x0; x <= x1; x++) for (let c = z - 2; c <= z + 2; c++) {
    for (let y = 107; y <= 113; y++) kit.set(x, y, c, PART.main);
    kit.set(x, 106, c, Math.abs(c - z) === 2 ? stairs(LB, c < z ? 's' : 'n', true) : slab(LB, true));
    kit.roof(x, 114, c);
    if (Math.abs(c - z) < 2) kit.roof(x, 115, c);
  }
}

/** The glass house in the eastern back court: ribs of pale stone, blue panes. */
function glass(kit) {
  const x0 = 20, x1 = 44, z0 = -56, z1 = -40, rib = (x, z) => (x - x0) % 4 === 0 && (z === z0 || z === z1) || (z - z0) % 4 === 0 && (x === x0 || x === x1), pane = 'betternether:quartz_glass_framed_light_blue';
  for (let x = x0; x <= x1; x++) for (let z = z0; z <= z1; z++) {
    kit.set(x, G, z, x === x0 || x === x1 || z === z0 || z === z1 ? PART.trim : 'moss_block');
    for (let y = G + 1; y <= 125; y++) {
      const side = x === x0 || x === x1 || z === z0 || z === z1, roof = 108 + Math.round(Math.sqrt(Math.max(0, 1 - ((z + 48) / 8.6) ** 2)) * 8);
      if (y > roof) continue;
      const shell = side || y >= roof - (Math.abs(z + 48) > 5 ? 2 : 0);
      kit.set(x, y, z, !shell ? 'air' : y === G + 1 && side || rib(x, z) || (x - x0) % 4 === 0 && y > 107 || y === 108 && side || y === roof && z === -48 ? PART.trim : pane);
    }
  }
  kit.arch({ x: 32, z: z1, y: G + 1, dir: 's', wide: 3, high: 4, deep: 1 });
  kit.arch({ x: x0, z: -48, y: G + 1, dir: 'w', wide: 3, high: 4, deep: 1 });
  kit.room('Glass house', 'a garden under glass: Trellis, rare plants, moths', 32, G, -48, [11, 7]);
}

function ways(kit) {
  below(kit);
  gate(kit);
  hall(kit);
  round(kit);
  arms(kit);
  tall(kit);
  wild(kit);
  keep(kit);
  walls(kit);
  houses(kit);
  glass(kit);
}

module.exports = { ways, Kit, OUT, ALL };
