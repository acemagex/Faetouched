// The island in the sky: a piece of land as it might have broken off, with bays and headlands, hills, a lake before the gate, pools,
// streams and falls. In the west the meadows step down to the lake, in the east stands a crag with a fall, in the north a wild hill.
// Its underside hangs over the clouds of the painted sky.
'use strict';
const { noise, hash, hash3, clamp, smooth, mix, FLOOR } = require('./grid.js');
const { PART } = require('./palette.js');

const GROUND = 100; // the castle's ground: the block that one walks on
const MIDDLE = { x: 0, z: -14 };
/** How far the land reaches from its middle, by the angle: 0 east, 90 south (towards who arrives), 180 west, 270 north. */
const REACH = [[0, 106], [16, 126], [32, 143], [46, 138], [60, 113], [74, 100], [86, 96], [98, 97], [110, 108], [122, 128], [136, 147], [150, 139], [163, 112], [177, 98], [190, 104], [204, 134], [219, 146], [233, 130], [249, 114], [264, 131], [281, 138], [297, 117], [313, 127], [329, 131], [345, 101]];
/** What the sky has bitten out of it. */
const BAYS = [{ x: -114, z: -4, r: 18 }, { x: 124, z: -50, r: 22 }, { x: 40, z: -150, r: 17 }, { x: -66, z: -140, r: 14 }, { x: 50, z: 102, r: 17 }, { x: -40, z: 108, r: 14 }, { x: -140, z: 40, r: 15 }, { x: 3, z: 93, r: 9 }, { x: 132, z: 66, r: 12 }];
/** Hills: their middle, half width along x and z, height. */
const HILLS = [{ x: -40, z: -108, w: 42, l: 24, up: 11 }, { x: 88, z: -88, w: 30, l: 30, up: 6 }, { x: -106, z: -56, w: 24, l: 34, up: 7 }, { x: 104, z: 2, w: 20, l: 26, up: 4 }];
/** The crag in the south-east: a flat head with steep sides. */
const CRAG = { x: 104, z: 37, w: 21, l: 19, up: 14 };
/** The water before the gate. The spring comes to it out of the rock, and it leaves over the edge. */
const LAKE = { x: -2, z: 70, w: 25, l: 12, y: 78 };
/** Where the rowing boat lies, its bow to the south, and the water it needs before it until the game has ended (`Ferry.java`). */
const BOAT = { x: 3.5, z: 71.5, free: 12 }, fairway = (x, z) => Math.abs(x + 0.5 - BOAT.x) < 2.6 && z > BOAT.z - 3 && z < BOAT.z + 18;
/** Still water: middle, half width, half length, the height of its surface. */
const POOLS = [
  { name: 'spring', x: -91, z: 22, w: 7, l: 6, y: 98 }, { name: 'mill', x: -92, z: 51, w: 9, l: 7, y: 93 }, { name: 'low', x: -54, z: 80, w: 9, l: 6, y: 85 },
  { name: 'crag', x: 100, z: 39, w: 6, l: 5, y: 113 }, { name: 'plunge', x: 88, z: 59, w: 8, l: 6, y: 95 }, { name: 'tarn', x: -72, z: -106, w: 11, l: 8, y: 103 }, { name: 'mirror', x: 90, z: -28, w: 7, l: 7, y: 99 },
];
/**
 * Running water from a pool to the next, or over the edge: points [x, z, the height of the water from there on], and its width. Where the
 * height changes it falls. `over`: it runs on until the land ends. `leap`: it springs free of the rock, and its banks stay as they are.
 */
const STREAMS = [
  { points: [[-91, 22, 98], [-95, 32, 98], [-92, 42, 93], [-92, 51, 93]], wide: 3 },
  { points: [[-92, 51, 93], [-90, 62, 93], [-82, 69.5, 89], [-73, 70.5, 89], [-63, 74, 85], [-54, 80, 85]], wide: 3.6 },
  { points: [[-54, 80, 85], [-43, 80, 85], [-36, 76, 81], [-24, 71, 78], [-20, 70, 78]], wide: 3.8 },
  { points: [[100, 39, 113], [94, 48, 95], [88, 59, 95]], wide: 4, leap: true },
  { points: [[88, 59, 95], [78, 66, 95], [68, 64, 91], [54, 70, 87], [41, 69, 82], [26, 70, 78], [20, 70, 78]], wide: 3.6 },
  { points: [[-72, -106, 103], [-82, -115, 103], [-87, -122, 98], [-98, -148, 98]], wide: 3, over: true },
  { points: [[90, -28, 99], [99, -30, 99], [107, -27, 95], [126, -28, 95]], wide: 3.4, over: true },
  { points: [[-2, 70, 78], [2, 78, 78], [3, 85, 78], [3, 100, 78]], wide: 9, over: true },
  { points: [[-15, 76, 78], [-18, 84, 78], [-19, 102, 78]], wide: 3.2, over: true },
];
/** The paved place before the gate: a bastion of rock over the grotto. */
const FORE = { x: 0, z: 51, r: 12.5 };
const key = (x, z) => x + ',' + z;

/** How far the coast is from the middle, at an angle in degrees: a soft curve through REACH. */
function reach(deg) {
  const n = REACH.length, d = ((deg % 360) + 360) % 360;
  let i = 0;
  while (i < n - 1 && REACH[i + 1][0] <= d) i++;
  const p = (k) => REACH[((i + k) % n + n) % n][1], a = REACH[i][0], b = i === n - 1 ? 360 : REACH[i + 1][0], t = (d - a) / (b - a);
  return 0.5 * (2 * p(0) + (p(1) - p(-1)) * t + (2 * p(-1) - 5 * p(0) + 4 * p(1) - p(2)) * t * t + (3 * p(0) - p(-1) - 3 * p(1) + p(2)) * t * t * t);
}

/** Blocks outside the castle's own ground, which is level. */
const beyond = (x, z) => Math.hypot(Math.max(0, Math.abs(x) - 73), Math.max(0, z - 52, -86 - z));

/** How many blocks inside the coast a place lies, below 0 where there is none. */
function inside(x, z) {
  const u = x + 300, v = z + 300;
  const X = x + 17 * (noise(u, v, 25, 41) - 0.5) + 9 * (noise(u, v, 9, 42) - 0.5), Z = z + 17 * (noise(u, v, 25, 43) - 0.5) + 9 * (noise(u, v, 9, 44) - 0.5);
  let far = reach(Math.atan2(Z - MIDDLE.z, X - MIDDLE.x) * 180 / Math.PI) - Math.hypot(X - MIDDLE.x, Z - MIDDLE.z);
  for (const b of BAYS) far = Math.min(far, Math.hypot(X - b.x, Z - b.z) - b.r);
  // the castle stands on rock everywhere
  return Math.max(far, 6.5 - beyond(x, z));
}

/** Blocks outside the lake's shore, below 0 on the water. */
function shore(x, z) {
  const u = x + 300, v = z + 300, o = LAKE, d = Math.hypot((x - o.x) / o.w, (z - o.z) / o.l) + (noise(u, v, 9, 45) - 0.5) * 0.34;
  return (d - 1) * (Math.abs(x - o.x) / o.w > Math.abs(z - o.z) / o.l ? o.w : o.l + 2);
}

/** Level steps with steep faces between them, as layers of rock weather. */
function ledges(h, high, x, z) {
  const t = h / high + (noise(x + 300, z + 300, 21, 46) - 0.5) * 0.7, f = Math.floor(t), k = t - f;
  return h + (f + smooth(clamp((k - 0.5) / 0.28 + 0.5)) - t) * high;
}

/** The height of the ground, before the waters cut into it. */
function height(x, z, inn) {
  const u = x + 300, v = z + 300, out = beyond(x, z), k = smooth((out - 3) / 12);
  if (k <= 0 || Math.hypot(x - FORE.x, z - FORE.z) < FORE.r + (noise(u, v, 4, 60) - 0.5) * 1.6) return GROUND;
  let h = (noise(u, v, 19, 47) - 0.45) * 6 + (noise(u, v, 7, 48) - 0.5) * 1.6;
  for (const o of HILLS) h += o.up * smooth(1.25 - Math.hypot((x - o.x) / o.w, (z - o.z) / o.l));
  // the meadows in the south-west step down towards who arrives
  h -= 14 * smooth((z - 32) / 46) * smooth((-x - 6) / 44);
  h = GROUND + k * h;
  // the hollow of the lake: a gentle shore in the west, a steeper one in the east, rock under the gate
  if (z > 50) {
    const o = shore(x, z), rise = x < 0 ? mix(0.95, 0.36, smooth((-x - 16) / 22)) : mix(0.95, 0.6, smooth((x - 20) / 22));
    h = Math.min(h, mix(GROUND, LAKE.y + 1.4 + Math.max(0, o) * rise + (noise(u, v, 5, 49) - 0.5) * 1.5, smooth((out - 4) / 3.5)));
  }
  h = mix(h, ledges(h, 4.5, x, z), 0.75 * k * smooth((noise(u, v, 26, 50) - 0.25) / 0.3));
  const c = 1.16 - Math.hypot((x - CRAG.x) / CRAG.w, (z - CRAG.z) / CRAG.l) + (noise(u, v, 8, 51) - 0.5) * 0.36;
  if (c > 0) h = Math.max(h, mix(h, GROUND + CRAG.up + (noise(u, v, 6, 52) - 0.5), clamp(c * 2.6) ** 0.7));
  // the rim leans over the deep, here more and there less
  return h - 3.2 * (1 - clamp(inn / 7)) ** 2 * (0.3 + 1.2 * noise(u, v, 12, 53));
}

/** Points of rock that hang down: middle, width, length. */
const SPIKES = Array.from({ length: 30 }, (_, i) => {
  const t = i * 2.39996, far = 14 + 88 * Math.sqrt((i + 0.5) / 30);
  return { x: MIDDLE.x + Math.cos(t) * far, z: MIDDLE.z + 8 + Math.sin(t) * far * 0.86, r: 8 + 9 * hash(i, 1, 54), long: 7 + 15 * hash(i, 2, 54) };
});

/** The rock's underside, by what lies on top of it. */
function under(x, z, top, inn) {
  const u = x + 300, v = z + 300, deep = mix(58, 27, smooth((z - 20) / 46));
  let y = Math.min(97, top) - 3.5 - 3 * noise(u, v, 6, 55) - deep * (1 - Math.exp(-Math.max(0, inn) / 25)) * (0.72 + 0.55 * noise(u, v, 21, 56));
  y -= 10 * (1 - Math.abs(noise(u, v, 15, 57) - 0.5) * 2) * smooth(inn / 16);
  for (const s of SPIKES) y -= s.long * Math.pow(Math.max(0, 1 - Math.hypot(x - s.x, z - s.z) / s.r), 1.4) * smooth(inn / 12);
  y = mix(y, Math.round(y / 5) * 5, 0.55);
  return Math.max(-12, Math.min(y, top - 4 - Math.min(4, inn * 0.4)));
}

/** A curve through points, in steps of a quarter of a block. */
function curve(points, loop = false) {
  const out = [], n = points.length, p = (i) => loop ? points[(i + n) % n] : points[Math.max(0, Math.min(n - 1, i))];
  for (let s = 0; s < (loop ? n : n - 1); s++) {
    const [a, b, c, d] = [p(s - 1), p(s), p(s + 1), p(s + 2)], m = Math.ceil(Math.hypot(c[0] - b[0], c[1] - b[1]) * 4);
    for (let i = 0; i < m; i++) {
      const t = i / m, at = (k) => 0.5 * (2 * b[k] + (c[k] - a[k]) * t + (2 * a[k] - 5 * b[k] + 4 * c[k] - d[k]) * t * t + (3 * b[k] - a[k] - 3 * c[k] + d[k]) * t * t * t);
      out.push({ x: at(0), z: at(1) });
    }
  }
  return out;
}

/**
 * Cuts the waters into the land. Every place they cover gets `wet`, the height of their surface, and `bed`; where they drop, `drop` says
 * from which height they fall on to it. A place beyond the edge that they fall past is in the list this returns: { x, z, y }.
 */
function waters(tops) {
  const over = [], u = (x) => x + 300, pool = (x, z, o) => Math.hypot((x - o.x) / o.w, (z - o.z) / o.l) + (noise(u(x), u(z), 5, 58) - 0.5) * 0.34;
  const fore = (x, z) => z < 66 && Math.abs(x) < 15 && tops.get(key(x, z))?.ground === GROUND;
  const wet = (l, y, deep) => {
    if (l.wet !== undefined && l.wet <= y) return;
    l.wet = y;
    l.top = Math.round(y - Math.max(1, deep));
  };
  const bank = (l, y, far, steep = 0.7) => { if (l.wet === undefined) l.top = Math.round(clamp(l.top, y + (far < 1.6 ? 0 : -far), y + 1 + Math.max(0, far - 1) * steep)); };
  for (const o of [...POOLS, { ...LAKE, lake: true }]) for (const [k, l] of tops) {
    const [x, z] = k.split(',').map(Number), far = o.lake ? shore(x, z) : (pool(x, z, o) - 1) * Math.min(o.w, o.l);
    if (far > 7 || o.lake && (z < 56 || fore(x, z))) continue;
    // a rim of a block or two stays between still water and the deep
    if (far <= 0 && l.inn > 1.8) wet(l, o.y, 1 + Math.min(o.lake ? 5 : 3, -far * 0.6)); else if (!o.lake) bank(l, o.y, far);
    else if (far < 3) bank(l, o.y, far, 2);
  }
  for (const s of STREAMS) {
    const way = curve(s.points);
    let at = 0;
    way.forEach((p, i) => {
      // each point of the list in its turn
      while (at + 1 < s.points.length && Math.hypot(p.x - s.points[at + 1][0], p.z - s.points[at + 1][1]) < 0.3) at++;
      p.y = s.points[at][2];
      p.leap = s.leap && at === 0;
      p.i = i;
    });
    const near = new Map();
    way.forEach((p, i) => {
      const R = s.wide / 2 + 5;
      for (let z = Math.floor(p.z - R); z <= p.z + R; z++) for (let x = Math.floor(p.x - R); x <= p.x + R; x++) {
        const d = Math.hypot(x - p.x, z - p.z) + (noise(u(x), u(z), 4, 59) - 0.5) * 0.9, k = key(x, z), o = near.get(k);
        if (d <= R && (!o || d < o.d)) near.set(k, { x, z, d, y: p.y, leap: p.leap });
      }
    });
    for (const c of near.values()) {
      const l = tops.get(key(c.x, c.z)), far = c.d - s.wide / 2;
      if (!l) {
        if (s.over && far <= 0 && [[1, 0], [-1, 0], [0, 1], [0, -1]].some(([a, b]) => { const o = near.get(key(c.x + a, c.z + b)); return o && o.d <= s.wide / 2 && tops.has(key(c.x + a, c.z + b)); })) over.push({ x: c.x, z: c.z, y: c.y });
        continue;
      }
      if (fore(c.x, c.z)) continue;
      if (far <= 0) wet(l, c.y, 1 + Math.min(1, -far)); else if (!s.leap) bank(l, c.y, far, 0.8); else if (!c.leap) bank(l, c.y, far, 4);
    }
  }
  for (const [k, l] of tops) {
    if (l.wet === undefined) continue;
    const [x, z] = k.split(',').map(Number);
    for (const [a, b] of [[1, 0], [-1, 0], [0, 1], [0, -1]]) { const o = tops.get(key(x + a, z + b)); if (o?.wet > l.wet) l.drop = Math.max(l.drop ?? 0, o.wet); }
  }
  return over;
}

/** The land as numbers: for each place { top, under, inn, wet, drop }, and where water falls over the edge. */
function shape() {
  const tops = new Map();
  for (let z = -165; z <= 135; z++) for (let x = -150; x <= 150; x++) {
    const inn = inside(x, z);
    if (inn <= 0) continue;
    const top = Math.round(height(x, z, inn));
    tops.set(key(x, z), { top, ground: top, inn });
  }
  const over = waters(tops);
  for (const [k, l] of tops) {
    const [x, z] = k.split(',').map(Number);
    l.under = Math.round(under(x, z, l.top, l.inn));
  }
  return { tops, over };
}

/** A tree of blocks: a bent trunk, and a crown of a few round clouds of leaves. */
function tree(kit, x, y, z, { high = 9, wide = 4, log = 'dark_oak_log[axis=y]', leaf = 'dark_oak_leaves', seed = 1, lean = 0, hang = 0, vine } = {}) {
  const leaves = (X, Y, Z) => `${typeof leaf === 'function' ? leaf(X, Y, Z) : leaf}[distance=1,persistent=true,waterlogged=false]`;
  let px = x, pz = z;
  const turn = hash(x, z, seed) * 6.28;
  for (let j = 0; j < high; j++) {
    px = Math.round(x + Math.cos(turn) * lean * (j / high) ** 1.6);
    pz = Math.round(z + Math.sin(turn) * lean * (j / high) ** 1.6);
    kit.set(px, y + j, pz, log);
    if (wide >= 5 && j < high * 0.7) for (const [a, b] of [[1, 0], [0, 1], [1, 1]]) kit.set(px + a, y + j, pz + b, log);
  }
  const balls = [[px, y + high - 1, pz, wide * 0.8]];
  const n = 3 + Math.round(wide / 1.6);
  for (let i = 0; i < n; i++) {
    const t = turn + i * 6.28 / n + hash(i, seed, x) * 0.7, far = wide * (0.5 + 0.35 * hash(i, z, seed));
    balls.push([px + Math.cos(t) * far, y + high - 2.2 + (hash(i, x + z, seed) - 0.6) * wide * 0.7, pz + Math.sin(t) * far, wide * (0.5 + 0.25 * hash(x, i, seed + 3))]);
  }
  for (const [bx, by, bz, r] of balls) {
    for (let j = -Math.ceil(r); j <= Math.ceil(r); j++) for (let k = -Math.ceil(r); k <= Math.ceil(r); k++) for (let i = -Math.ceil(r); i <= Math.ceil(r); i++) {
      const X = Math.round(bx + i), Y = Math.round(by + j), Z = Math.round(bz + k), d = Math.hypot(X - bx, (Y - by) * 1.35, Z - bz) / r + (hash3(X, Y, Z, seed + 7) - 0.5) * 0.3;
      if (d < 1 && !kit.isInner(X, Y, Z)) kit.add(X, Y, Z, leaves(X, Y, Z));
      if (d < 1 && hang && j < 0 && hash(X, Z, seed + 11) < hang) {
        const long = 1 + Math.floor(hash(X, Z, seed + 12) * 5);
        for (let l = 1; l <= long; l++) if (kit.g.empty(X, Y - l, Z)) kit.set(X, Y - l, Z, vine ? vine(l === long, X, Y - l, Z) : leaves(X, Y, Z));
      }
    }
  }
}

/** The small islands round the great one: middle, height, radius, and what stands on them. Close to the coast lie crumbs of it. */
const ISLETS = [
  { x: -128, y: 104, z: -20, r: 10, has: 'tree' }, { x: 148, y: 94, z: 2, r: 12, has: 'ruin' }, { x: -158, y: 158, z: -76, r: 9, has: 'tree' }, { x: 132, y: 142, z: -84, r: 7, has: 'tree' },
  { x: 180, y: 150, z: -96, r: 13, has: 'tower' }, { x: -150, y: 84, z: 92, r: 9, has: 'tree' }, { x: -190, y: 116, z: -40, r: 13, has: 'tower' }, { x: 152, y: 118, z: 78, r: 6, has: 'tree' },
  { x: -134, y: 126, z: 30, r: 4, has: 'stone' }, { x: 192, y: 112, z: -40, r: 9, has: 'arch' }, { x: -74, y: 176, z: -120, r: 5, has: 'stone' }, { x: 62, y: 108, z: -158, r: 9, has: 'tree' },
  { x: 49, y: 83, z: 97, r: 4, has: 'stone' }, { x: 58, y: 76, z: 107, r: 3, has: 'stone' }, { x: -36, y: 74, z: 104, r: 4, has: 'stone' }, { x: -28, y: 66, z: 110, r: 2, has: 'stone' }, { x: 122, y: 88, z: -58, r: 5, has: 'stone' }, { x: -116, y: 90, z: 2, r: 4, has: 'stone' },
];

function islet(kit, o, n) {
  const deep = o.r * 1.5;
  for (let z = -o.r - 1; z <= o.r + 1; z++) for (let x = -o.r - 1; x <= o.r + 1; x++) {
    const d = Math.hypot(x, z * 1.15) / o.r + (noise(o.x + x + 300, o.z + z + 300, 4, 60 + n) - 0.5) * 0.35;
    if (d > 1) continue;
    const k = 1 - d, low = Math.round(o.y - 2 - deep * Math.pow(k, 0.75) * (0.7 + 0.6 * noise(o.x + x + 300, o.z + z + 300, 3.5, 80 + n)));
    for (let y = low; y <= o.y; y++) kit.set(o.x + x, y, o.z + z, y === o.y ? 'grass_block[snowy=false]' : y > o.y - 2 ? 'dirt' : PART.rock);
  }
  if (o.has === 'tree') tree(kit, o.x, o.y + 1, o.z, { high: Math.round(o.r * 0.8) + 2, wide: o.r * 0.62, leaf: n % 2 ? 'biomeswevegone:blue_enchanted_leaves' : 'dark_oak_leaves', seed: n });
  if (o.has === 'ruin' || o.has === 'tower') {
    const r = o.has === 'tower' ? 4 : 3, high = o.has === 'tower' ? 17 : 8;
    kit.round(o.x, o.z, r, (x, z, dx, dz) => {
      if (Math.hypot(dx, dz) <= r - 1) return;
      const top = high - Math.round(4 * noise(x + 350, z + 300, 2.5, n) + (dx > 0 ? 3 : 0));
      for (let j = 1; j <= top; j++) if (!(j > 3 && j < 7 && dz > r - 1 && Math.abs(dx) < 2)) kit.set(x, o.y + j, z, PART.wall(x, 112, z));
    });
    // a light that nobody lit
    if (o.has === 'tower') kit.window({ x: o.x, z: o.z + r, y: o.y + 4, dir: 's', wide: 1, high: 3, deep: 2, name: 'far' });
  }
  if (o.has === 'arch') for (let i = -5; i <= 5; i++) {
    const h = Math.round(Math.sqrt(36 - i * i));
    for (let j = Math.max(1, h - 1); j <= h; j++) for (const k of [0, 1]) kit.set(o.x + i, o.y + j, o.z + k, PART.pale);
    if (Math.abs(i) > 4) for (let j = 1; j < h; j++) for (const k of [0, 1]) kit.set(o.x + i, o.y + j, o.z + k, PART.pale);
  }
}

/**
 * How far down each strand of a fall over the edge goes, as `low`: those in its middle furthest, and no two alike. So it frays out far below
 * and needs nothing to fall into. Above 36 none may end, for down to there the picture shows the falls under the gate.
 */
function fray(over) {
  for (const o of over) {
    const near = over.filter((p) => Math.hypot(p.x - o.x, p.z - o.z) < 12), mean = (k) => near.reduce((s, p) => s + p[k], 0) / near.length, x = mean('x'), z = mean('z');
    const out = Math.hypot(o.x - x, o.z - z) / (0.5 + Math.max(...near.map((p) => Math.hypot(p.x - x, p.z - z))));
    o.low = Math.round(clamp(mix(-22, 30, out) + 24 * (hash(o.x, o.z, 440) - 0.5), FLOOR + 2, 36));
  }
}

const GRASS = 'grass_block[snowy=false]', WATER = 'water[level=0]', FALLS = 'water[level=8]';

/** The bare land, without what grows on it. */
function island(kit) {
  const { tops, over } = shape();
  for (const [k, l] of tops) {
    const [x, z] = k.split(',').map(Number), low = Math.min(...[[1, 0], [-1, 0], [0, 1], [0, -1]].map(([a, b]) => tops.get(key(x + a, z + b))?.top ?? l.top));
    // bare rock on the rim and where the ground is steep
    const drop = l.top - low, h1 = hash(x, z, 54), bare = l.wet === undefined && (l.inn < 1.5 && hash(x, z, 53) < 0.6 || drop > 2 && h1 < 0.8), soil = bare || drop > 2 ? 0 : 2 + Math.round(noise(x + 300, z + 300, 5, 52));
    // on a step, moss hides the bare earth
    const mossy = !bare && drop > 0 && h1 < (drop > 1 ? 0.7 : 0.3 + 0.4 * noise(x + 300, z + 300, 9, 56));
    for (let y = l.under; y <= l.top; y++) kit.set(x, y, z, y > l.top - soil ? 'dirt' : drop > 2 && y > l.top - 4 && hash3(x, y, z, 57) < 0.5 ? PART.moss : PART.rock);
    if (l.wet !== undefined) {
      const h = hash(x, z, 61), deep = l.wet - l.top;
      // a shader pack's water is clear: what lies under it gives a lake its colour
      kit.set(x, l.top, z, deep < 2 ? h < 0.35 ? 'gravel' : h < 0.6 ? 'mossy_cobblestone' : h < 0.8 ? 'moss_block' : 'prismarine'
        : noise(x + 300, z + 300, 5, 64) > 0.7 ? 'moss_block' : deep > 3 && noise(x + 300, z + 300, 7, 65) > 0.55 ? 'dark_prismarine' : 'prismarine');
      for (let y = l.top + 1; y <= l.wet; y++) kit.set(x, y, z, WATER);
      if (deep > 1 && hash(x, z, 62) < 0.12) kit.set(x, l.top + 1, z, `sea_pickle[pickles=${1 + Math.floor(hash(x, z, 63) * 4)},waterlogged=true]`);
      for (let y = l.wet + 1; y <= (l.drop ?? 0); y++) kit.set(x, y, z, FALLS);
    } else kit.set(x, l.top, z, mossy ? 'moss_block' : bare ? hash(x, z, 55) < 0.5 ? 'biomeswevegone:mossy_stone' : PART.rock : GRASS);
  }
  fray(over);
  for (const o of over) for (let y = o.y; y >= o.low; y--) kit.add(o.x, y, o.z, FALLS);
  kit.over = over;
  ISLETS.forEach((o, n) => islet(kit, o, n + 1));
  return tops;
}

module.exports = { GROUND, island, shape, tree, curve, beyond, shore, ISLETS, POOLS, STREAMS, LAKE, BOAT, fairway, CRAG, FORE };
