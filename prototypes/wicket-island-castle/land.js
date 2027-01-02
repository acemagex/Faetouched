// The island in the sky: a rock with a meadow on its back and two curved arms of stone that reach out towards who arrives, like the
// horns of the moon in the ring above. Its underside hangs in a sea of clouds.
'use strict';
const { noise, noise3, hash, hash3, clamp, smooth, mix } = require('./grid.js');
const { PART } = require('./palette.js');

const GROUND = 100; // the castle's ground: the block that one walks on
const BODY = { x: 0, z: -22, wide: 95, long: 93 };
const BAY = { x: 0, z: 88, wide: 33, long: 27 };
/** The two arms, by the four points of a curve; the left one is mirrored and a little different. */
const ARMS = [
  { from: 14, to: 3.5, points: [[80, 14], [104, 66], [74, 108], [40, 96]] },
  { from: 15, to: 4, points: [[-80, 12], [-110, 62], [-84, 114], [-44, 102]] },
];
for (const a of ARMS) {
  a.way = Array.from({ length: 81 }, (_, i) => {
    const t = i / 80, u = 1 - t, [p, q, r, s] = a.points;
    return { t, x: u * u * u * p[0] + 3 * u * u * t * q[0] + 3 * u * t * t * r[0] + t * t * t * s[0], z: u * u * u * p[1] + 3 * u * u * t * q[1] + 3 * u * t * t * r[1] + t * t * t * s[1], wide: mix(a.from, a.to, smooth(t)) };
  });
}

/** How deep inside the island's body a place lies: below 0 outside, 1 in its middle. */
function body(x, z) {
  const dx = x - BODY.x, dz = z - BODY.z, turn = Math.atan2(dz, dx), far = Math.hypot(dx / BODY.wide, dz / BODY.long);
  const edge = 1 + 0.075 * (noise(Math.cos(turn) * 40 + 200, Math.sin(turn) * 40 + 200, 9, 41) - 0.5) + 0.1 * (noise(Math.cos(turn) * 40 + 200, Math.sin(turn) * 40 + 200, 22, 42) - 0.5);
  const bay = Math.hypot((x - BAY.x) / BAY.wide, (z - BAY.z) / BAY.long) + (noise(x, z, 6, 43) - 0.5) * 0.16;
  return Math.min(edge - far, (bay - 1) * 0.55);
}

/** The nearest place on an arm: { in: how far inside its width (1 in its middle, below 0 outside), t: how far along, off: to which side }. */
function arm(x, z) {
  let best = { in: -9, t: 0, arm: 0, off: 0 };
  ARMS.forEach((a, n) => {
    for (const p of a.way) {
      const d = Math.hypot(x - p.x, z - p.z), w = p.wide * (1 + 0.3 * (noise(x, z, 7, 44) - 0.5)), k = 1 - d / w;
      if (k > best.in) best = { in: k, t: p.t, arm: n, off: Math.hypot(x, z - 40) - Math.hypot(p.x, p.z - 40), wide: p.wide };
    }
  });
  return best;
}

/** The island at a place: { top, under } in blocks, or undefined where there is none. */
function land(x, z) {
  const b = body(x, z), a = arm(x, z);
  if (b <= 0 && a.in <= 0) return undefined;
  const castle = Math.max(Math.abs(x) - 73, Math.abs(z + 18) - 67, 0); // blocks outside the castle's own ground
  let top = GROUND;
  if (castle > 0) {
    const k = smooth(castle / 12), rim = clamp(b * 9);
    top += k * ((noise(x, z, 17, 45) - 0.42) * 7 - (1 - rim) * 2.2) * (z > 30 && Math.abs(x) < 42 ? 0.25 : 1);
    // the wild north rises to a low hill, and so does the west
    top += k * smooth((-z - 70) / 30) * 5 * noise(x, z, 24, 46);
  }
  let under = -99;
  if (b > 0) {
    const k = clamp(b / 0.92), ribs = Math.abs(noise(x, z, 13, 47) - 0.5) * 2;
    under = GROUND - 5 - 50 * Math.pow(k, 0.72) * (0.72 + 0.45 * noise(x, z, 19, 48)) - 9 * (1 - ribs) * smooth(k * 5);
    // long stalactites of rock, here and there
    under -= Math.max(0, noise(x, z, 6, 49) - 0.72) * 46 * smooth(k * 4);
  }
  if (a.in > 0) {
    // it sinks as it leaves the island, and its tip rises like a horn
    const k = smooth(a.in * 1.6), rise = smooth((a.t - 0.55) / 0.45), sink = Math.sin(clamp(a.t / 0.8) * Math.PI);
    const own = GROUND - 1 - 6 * sink + 9 * rise * rise + (noise(x, z, 8, 50) - 0.5) * 2 - (1 - k) * 2;
    top = b > 0.06 ? top : mix(own, top, smooth(b / 0.06));
    // arches under the arms: the rock is thick where they stand out from the island and thin towards their tips
    const thick = mix(26, 5, Math.pow(a.t, 0.7)) * Math.pow(k, 0.6) + 2 + 6 * noise(x, z, 5, 51), gap = Math.pow(Math.max(0, Math.sin(a.t * Math.PI * 4.2 - 0.5)), 0.6) * mix(17, 5, a.t);
    under = Math.min(under === -99 ? 999 : under, Math.round(own) - Math.max(3, thick - gap));
  }
  return { top: Math.round(top), under: Math.round(under), b, a };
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

/** The small islands round the great one: middle, height, radius, and what stands on them. */
const ISLETS = [
  { x: -124, y: 104, z: -20, r: 10, has: 'tree' }, { x: 128, y: 94, z: 10, r: 12, has: 'ruin' }, { x: -150, y: 158, z: -76, r: 9, has: 'tree' }, { x: 112, y: 142, z: -78, r: 7, has: 'tree' },
  { x: 176, y: 150, z: -96, r: 13, has: 'tower' }, { x: -104, y: 82, z: 88, r: 7, has: 'tree' }, { x: -186, y: 116, z: -40, r: 13, has: 'tower' }, { x: 96, y: 116, z: 66, r: 4, has: 'stone' },
  { x: -96, y: 136, z: 10, r: 3, has: 'stone' }, { x: 190, y: 112, z: -40, r: 9, has: 'arch' }, { x: -74, y: 176, z: -110, r: 5, has: 'stone' }, { x: 60, y: 108, z: -150, r: 9, has: 'tree' },
];

function islet(kit, o, n) {
  const deep = o.r * 1.5;
  for (let z = -o.r - 1; z <= o.r + 1; z++) for (let x = -o.r - 1; x <= o.r + 1; x++) {
    const d = Math.hypot(x, z * 1.15) / o.r + (noise(o.x + x, o.z + z, 4, 60 + n) - 0.5) * 0.35;
    if (d > 1) continue;
    const k = 1 - d, low = Math.round(o.y - 2 - deep * Math.pow(k, 0.75) * (0.7 + 0.6 * noise(o.x + x, o.z + z, 3.5, 80 + n)));
    for (let y = low; y <= o.y; y++) kit.set(o.x + x, y, o.z + z, y === o.y ? 'grass_block[snowy=false]' : y > o.y - 2 ? 'dirt' : PART.rock);
  }
  if (o.has === 'tree') tree(kit, o.x, o.y + 1, o.z, { high: Math.round(o.r * 0.8) + 2, wide: o.r * 0.62, leaf: n % 2 ? 'biomeswevegone:blue_enchanted_leaves' : 'dark_oak_leaves', seed: n });
  if (o.has === 'ruin' || o.has === 'tower') {
    const r = o.has === 'tower' ? 4 : 3, high = o.has === 'tower' ? 17 : 8;
    kit.round(o.x, o.z, r, (x, z, dx, dz) => {
      if (Math.hypot(dx, dz) <= r - 1) return;
      const top = high - Math.round(4 * noise(x + 50, z, 2.5, n) + (dx > 0 ? 3 : 0));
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

/** The bare land, without what grows on it. */
function island(kit) {
  const tops = new Map();
  for (let z = -130; z <= 125; z++) for (let x = -130; x <= 130; x++) {
    const l = land(x, z);
    if (!l) continue;
    tops.set(x + ',' + z, l);
    const bare = l.b < 0.02 && l.a.in < 0.3, soil = bare ? 0 : 2 + Math.round(2 * noise(x, z, 5, 52));
    for (let y = l.under; y <= l.top; y++) kit.set(x, y, z, y === l.top && !bare ? 'grass_block[snowy=false]' : y > l.top - soil ? 'dirt' : PART.rock);
    if (bare) kit.set(x, l.top, z, hash(x, z, 53) < 0.35 ? 'biomeswevegone:mossy_stone' : PART.rock);
  }
  ISLETS.forEach((o, n) => islet(kit, o, n + 1));
  return tops;
}

module.exports = { GROUND, island, land, tree, body, arm, ARMS, ISLETS, BODY };
