// The castle on its lake, block by block, from the numbers of the painting (`Painting.java` and `Lights.java` of Wicket). What is
// painted at a pixel is put where the eye of the picture sees it there, however far off it stands (`eye.js`).
'use strict';
const { hash, noise, smooth } = require('./grid.js');
const { place, painted, WATER, GATE, EYE, FOOT, MOON } = require('./eye.js');

/** The top of the ground on the island is the floor of the hall. */
const GROUND = 100;

// From dark to light, as they look under the night sky.
const STONE = ['deepslate_tiles', 'deepslate_bricks', 'tuff_bricks', 'stone_bricks', 'andesite', 'polished_andesite', 'polished_diorite', 'calcite'];
const ROOF = ['polished_blackstone_bricks', 'blue_terracotta', 'blue_terracotta', 'amethyst_block', 'light_blue_terracotta', 'purpur_block', 'purpur_pillar'];

const pick = (list, v, x, y, z) => list[Math.min(list.length - 1, Math.max(0, Math.floor(v * list.length + (hash(x * 31 + z, y, 5) - 0.5) * 0.9)))];

/** Masonry: rows of stone, weathered, with moss near the ground. `v` is how much moon falls on it. */
function masonry(x, y, z, v) {
  const h = hash(x * 57 + z, y, 11), low = y - GROUND;
  const b = pick(STONE, v + (noise(x + z, y, 7, 12) - 0.5) * 0.22, x, y, z);
  if (b === 'stone_bricks') {
    if (low < 14 && h < 0.34 - low * 0.02) return 'mossy_stone_bricks';
    if (h > 0.9) return 'cracked_stone_bricks';
  }
  if (b === 'deepslate_bricks' && h > 0.86) return 'cracked_deepslate_bricks';
  return b;
}

/** Light on something round, from its left edge (-1) to its right (1), as painted. */
const round = (across) => 0.2 + 0.4 * ((across + 1) / 2) ** 2 + (across > 0.72 ? 0.16 : 0);

function build(g) {
  const at = {};
  land(g);
  moon(g);
  at.behindRight = tower(g, { mid: 163, half: 8, top: 66, roof: 44, z: -2 });
  at.behindLeft = tower(g, { mid: 83, half: 9, top: 86, roof: 34, z: -8 });
  bridge(g, at);
  keep(g);
  tower(g, { mid: 124, half: 4, top: 50, roof: 21, z: 0, foot: 155 });
  wall(g, 56, 100, 14);
  wall(g, 148, 206, 12);
  tower(g, { mid: 180, half: 6, top: 131, roof: 17, z: 11 });
  tower(g, { mid: 206, half: 11, top: 106, roof: 32, z: 4 });
  tower(g, { mid: 47, half: 12, top: 118, roof: 34, z: 6 });
  gatehouse(g);
  tower(g, { mid: 105, half: 6, top: 130, roof: 20, z: 21 });
  tower(g, { mid: 143, half: 6, top: 130, roof: 20, z: 21 });
  hut(g, 20, 38, 172, 14);
  hut(g, 220, 238, 171, 12);
  windows(g);
  cloth(g, 110);
  cloth(g, 134);
  ivy(g);
  steps(g);
  trees(g);
  garden(g);
}

// ---- the land

/** How far out on the island a place is: 0 in its middle, 1 at the water. */
function island(x, z) {
  const a = Math.atan2(z + 3, x - EYE.x);
  return Math.hypot((x - EYE.x) / 67, (z + 3) / 43) * (1 + 0.05 * Math.sin(a * 5 + 1) + 0.03 * Math.sin(a * 11));
}

/** How many blocks beyond the lake's shore a place is; below 0 in the water. */
function beyond(x, z) {
  const e = Math.hypot(x / 142, z / (z < 0 ? 108 : 205));
  return Math.hypot(x, z) * (1 - 1 / Math.max(e, 0.05)) + (noise(x, z, 26, 41) - 0.5) * 16 + (noise(x, z, 9, 42) - 0.5) * 5;
}

// The painted skylines, in painted pixels over the shore. The sheets are 512 wide and begin 40 and 190 pixels to the left.
function hillLine(px) {
  const t = (px + 40) * 2 * Math.PI / 512;
  return 72 - (26 + 12 * Math.sin(2 * t + 0.6) + 8 * Math.sin(5 * t + 2) + 4 * Math.sin(11 * t) + 2 * Math.sin(23 * t + 1));
}

function woodLine(px) {
  const t = (px + 190) * 2 * Math.PI / 512;
  return 58 - (38 + 7 * Math.sin(3 * t + 1.2) + 4 * Math.sin(7 * t + 0.4));
}

function land(g) {
  const firs = [];
  for (let z = -208; z < 208; z++) {
    for (let x = -208; x < 208; x++) {
      const r = island(x, z), d = beyond(x, z);
      if (r < 1.25) {
        rock(g, x, z, r);
        continue;
      }
      if (d < 0) {
        lake(g, x, z, Math.min(94, Math.round(87 + Math.max(0, 8 + d) * 0.9 + 1.4 * noise(x, z, 8, 43))));
        continue;
      }
      // what the eye would see of it: the painted wood and hills, as high as they must be at this distance
      const far = EYE.z - z, seen = far > 60 ? painted(x, WATER, z).px : 128 + Math.sign(x || 1) * 420;
      const size = far > 60 ? place(seen, FOOT, z).size : 0.4;
      const wood = woodLine(seen) * size * 0.72, hill = (hillLine(seen) - 5) * size;
      const rough = (noise(x, z, 11, 44) - 0.5) * 9 + (noise(x, z, 5, 45) - 0.5) * 5;
      const up = 0.6 + Math.min(wood, 26) * smooth(d / 26) + Math.max(0, hill - wood) * smooth((d - 20) / 30) + rough * smooth((d - 4) / 24);
      const top = Math.max(94, Math.round(WATER - 1 + up));
      g.fill(x, 84, z, x, top - 1, z, 'stone');
      g.set(x, top, z, soil(x, top, z, d, up / Math.max(1, hill)));
      if (d > 1.5 && d < 40 && x % 4 === 0 && z % 4 === 0) {
        const i = x + Math.floor(hash(x, z, 46) * 4), k = z + Math.floor(hash(x, z, 47) * 4);
        if (hash(x, z, 48) < (d < 17 ? 0.9 : 0.42)) firs.push([i, k, (7 + 11 * hash(x, z, 49)) * Math.max(0.55, size)]);
      }
    }
  }
  for (const [x, z, high] of firs) {
    const y = topOf(g, x, z);
    if (y >= WATER - 1) fir(g, x, y + 1, z, Math.max(6, Math.round(high)), 0.24);
  }
}

function soil(x, y, z, d, part) {
  const h = hash(x, z, 51);
  if (d < 3) return h < 0.3 ? 'gravel' : h < 0.5 ? 'coarse_dirt' : h < 0.7 ? 'mossy_cobblestone' : 'moss_block';
  if (d < 24 + 8 * h) return h < 0.45 ? 'podzol' : h < 0.75 ? 'moss_block' : 'grass_block';
  // the hills are pale, and white where they meet the sky
  const v = part + (noise(x, z, 6, 52) - 0.5) * 0.5;
  return v > 0.86 ? 'snow_block' : v > 0.66 ? 'calcite' : v > 0.45 ? 'diorite' : v > 0.3 ? 'andesite' : 'stone';
}

function lake(g, x, z, floor) {
  g.fill(x, floor - 2, z, x, floor - 1, z, 'deepslate');
  g.set(x, floor, z, hash(x, z, 53) < 0.12 ? 'gravel' : floor > 91 && hash(x, z, 54) < 0.4 ? 'clay' : 'deepslate');
  g.fill(x, floor + 1, z, x, WATER - 1, z, 'water');
}

function rock(g, x, z, r) {
  // flat on top and steep at the water, as painted
  const h = hash(x, z, 55);
  const top = r < 1 ? WATER - 2 + Math.round((GROUND - WATER + 2.4) * (1 - r ** 6) ** 0.55 + (noise(x, z, 5, 56) - 0.5) * 2.2 * smooth((r - 0.55) / 0.25)) : Math.round(93 - (r - 1) * 28 - 2 * noise(x, z, 4, 57));
  g.fill(x, 84, z, x, top - 1, z, (i, j, k) => ['stone', 'andesite', 'cobblestone', 'mossy_cobblestone', 'tuff'][Math.floor(hash(i * 13 + k, j, 58) * 5)]);
  if (top < WATER) {
    g.set(x, top, z, h < 0.4 ? 'mossy_cobblestone' : h < 0.7 ? 'andesite' : 'stone');
    g.fill(x, top + 1, z, x, WATER - 1, z, 'water');
  } else g.set(x, top, z, top < WATER + 2 && h < 0.5 ? 'mossy_cobblestone' : h < 0.5 ? 'moss_block' : h < 0.86 ? 'grass_block' : 'podzol');
}

/** The highest block of a column, plants left out. */
function topOf(g, x, z) {
  for (let y = 230; y > 80; y--) if (!g.empty(x, y, z) && !/leaves|_log|fern|grass$|carpet/.test(g.get(x, y, z))) return y;
  return 0;
}

/** A fir with its boughs in layers. Its leaves never fall, though the crown is wider than the game allows. */
function fir(g, x, y, z, high, wide) {
  for (let i = 0; i < high; i++) {
    const down = high - i, bough = (down % 3) / 2; // out, in, in
    const r = i < 1 ? 0 : Math.min(5.2, down * wide * (0.62 + 0.42 * bough) + 0.35 + 0.5 * hash(x + i, z, 62));
    const n = Math.ceil(r);
    for (let a = -n; a <= n; a++) {
      for (let b = -n; b <= n; b++) {
        if (Math.hypot(a, b) > r + (hash(x + a, z + b, 63 + i) - 0.5) * 0.9) continue;
        if (a === 0 && b === 0 && i < high - 2) continue;
        if (g.empty(x + a, y + i, z + b)) g.set(x + a, y + i, z + b, 'spruce_leaves[distance=1,persistent=true,waterlogged=false]');
      }
    }
    if (i < high - 2) g.set(x, y + i, z, 'spruce_log[axis=y]');
  }
}

// ---- the moon

/**
 * A ball of light far behind the castle, exactly where the painted moon is, with the painted one's seas. All of it glows or is lit by
 * what glows beside it. Its last brightness comes from the light that Wicket draws around it (`moon` in `flight.js`).
 */
function moon(g) {
  const r = MOON.radius, n = Math.ceil(r);
  for (let a = -n; a <= n; a++) {
    for (let b = -n; b <= n; b++) {
      for (let c = -n; c <= n; c++) {
        const d = Math.hypot(a, b, c);
        if (d > r || d < r - 1.6) continue;
        const dx = a / r, dy = -b / r;
        let v = 1;
        for (const s of [[-0.35, -0.25, 0.26], [0.2, 0.3, 0.32], [0.42, -0.38, 0.16], [-0.2, 0.5, 0.17], [-0.62, 0.2, 0.12]]) {
          const e = Math.hypot(dx - s[0], dy - s[1]) / s[2];
          if (e < 1) v = Math.min(v, 0.42 + 0.4 * e * e);
        }
        v += (hash(a * 71 + c, b, 65) - 0.5) * 0.34;
        // the end of the log's grain looks to the castle: it is the palest that glows
        g.set(MOON.x + a, MOON.y + b, MOON.z + c, v > 0.62 ? 'pearlescent_froglight[axis=z]' : hash(a, b * 3 + c, 66) < 0.5 ? 'sea_lantern' : 'white_concrete');
      }
    }
  }
}

// ---- the castle

/** The wall of something round. `r` is its radius; what is deeper in than `thick` stays empty. */
function ring(g, cx, cz, y, r, thick, name) {
  const n = Math.ceil(r) + 1;
  for (let x = Math.floor(cx) - n; x <= cx + n; x++) {
    for (let z = Math.floor(cz) - n; z <= cz + n; z++) {
      const dx = x + 0.5 - cx, dz = z + 0.5 - cz, d = Math.hypot(dx, dz);
      if (d > r || d < r - thick) continue;
      const b = name(x, y, z, dx / r, dz, d);
      if (b) g.set(x, y, z, b);
    }
  }
}

/** Which way is in, seen from beside the middle: the direction a stair there faces. */
const inward = (dx, dz) => Math.abs(dx) > Math.abs(dz) ? dx > 0 ? 'west' : 'east' : dz > 0 ? 'north' : 'south';

/** A round tower with a hat. The numbers are the painting's; `z` is the middle of the tower. */
function tower(g, { mid, half, top, roof, z, foot = GROUND - 6 }) {
  const p = place(mid + 0.5, (top + 190) / 2, z), cx = Math.round(p.x * 2) / 2, cz = z + 0.5;
  const front = z + (half + 0.5) * p.size, s = place(mid + 0.5, top, front).size, r = (half + 0.5) * s;
  const head = Math.round(place(mid + 0.5, top, front).y), tip = place(mid + 0.5, top - roof, z).y;
  for (let y = foot; y < head; y++) ring(g, cx, cz, y, r, y === foot + 6 ? 99 : 1.9, (x, j, k, a) => masonry(x, j, k, round(a) + (y < GROUND + 3 ? -0.12 : 0)));
  // a wider crown on brackets, dark under the hat
  const wide = r + 1.05;
  ring(g, cx, cz, head - 3, wide, 1.3, (x, y, k, a, dz, d) => d > r ? `stone_brick_stairs[facing=${inward(x + 0.5 - cx, dz)},half=top,shape=straight,waterlogged=false]` : undefined);
  ring(g, cx, cz, head - 2, wide, 2.6, (x, y, k, a) => pick(STONE, round(a) + 0.1, x, y, k));
  ring(g, cx, cz, head - 1, wide, 2.6, (x, y, k, a, dz, d) => d > r && (x + k & 1) === 0 ? 'deepslate_brick_wall[up=true,north=none,south=none,east=none,west=none,waterlogged=false]' : pick(STONE, round(a) - 0.2, x, y, k));
  hat(g, cx, cz, head, tip, (half + 5) * s, r);
  return { cx, cz, r, head };
}

/** A pointed roof, hollow, wide at its brim and drawn in soon. */
function hat(g, cx, cz, from, tip, brim, inside) {
  const high = tip - from;
  for (let y = from; y < tip; y++) {
    const up = (y - from) / high, r = Math.max(0.72, brim * (1 - up) ** 1.45 + 0.2), next = brim * (1 - (y + 1 - from) / high) ** 1.45 + 0.2;
    ring(g, cx, cz, y, r, Math.max(1.9, r - next + 1.2), (x, j, k, a, dz, d) => {
      if (y === from && d > r - 1.1) return `purpur_stairs[facing=${inward(x + 0.5 - cx, dz)},half=bottom,shape=straight,waterlogged=false]`;
      return tile(x, j, k, a, y - from);
    });
  }
  const y = Math.ceil(tip), x = Math.floor(cx), z = Math.floor(cz);
  for (let i = 0; i < (inside > 3 ? 3 : 2); i++) g.set(x, y + i, z, 'end_rod[facing=up]');
}

/** The roofs' tiles, in rows. */
function tile(x, y, z, across, row) {
  const v = 0.16 + 0.5 * ((across + 1) / 2) ** 1.6 + (across > 0.7 ? 0.2 : 0) + (row % 2 === 0 ? -0.1 : 0.06) + (noise(x + z, y, 4, 21) - 0.5) * 0.2;
  return pick(ROOF, v, x, y, z) === 'purpur_pillar' ? 'purpur_pillar[axis=y]' : pick(ROOF, v, x, y, z);
}

const KEEP = { front: 14, back: -14 };

function keep(g) {
  const f = KEEP.front, left = Math.round(place(99, 120, f).x), right = Math.round(place(150, 120, f).x) - 1, top = Math.round(place(124.5, 90, f).y);
  const mid = (left + right + 1) / 2, wideAll = right - left + 1;
  for (let y = GROUND - 6; y < top; y++) {
    g.fill(left, y, KEEP.back, right, y, f - 1, (x, j, z) => {
      const deep = Math.min(x - left, right - x, z - KEEP.back, f - 1 - z);
      if (deep > 2) return j === GROUND ? 'polished_deepslate' : undefined;
      if (deep === 2 && j > GROUND) return pick(STONE, 0.3, x, j, z);
      const across = (x - left) / wideAll, rib = x === left || x === right || (x - left) % 8 === 0;
      return masonry(x, j, z, 0.24 + 0.24 * across + (x === right ? 0.24 : 0) + (rib ? 0.1 : 0));
    });
  }
  // three tall windows in its back, behind the tree in the hall
  for (const x of [-6, 0, 6]) {
    for (let y = GROUND + 16; y <= GROUND + 38; y++) {
      for (let i = -1; i <= 1; i++) {
        const end = y === GROUND + 38, row = y - GROUND;
        if (end && i !== 0) continue;
        const glass = (i === 0 ? row % 6 === 0 ? 'white' : 'light_blue' : row % 4 === 1 ? 'magenta' : 'purple') + '_stained_glass';
        g.set(x + i, y, KEEP.back, glass);
        g.set(x + i, y, KEEP.back + 1, row % 2 ? 'pearlescent_froglight[axis=z]' : 'sea_lantern');
        g.set(x + i, y, KEEP.back + 2, glass);
      }
    }
  }
  // its corners and two ribs stand out
  for (const x of [left - 1, right + 1]) g.fill(x, GROUND - 5, f - 3, x, top - 4, f - 1, (i, j, k) => masonry(i, j, k, x > 0 ? 0.62 : 0.3));
  g.fill(left - 1, top - 2, KEEP.back - 1, right + 1, top - 1, f, (x, y, z) => x === left - 1 || x === right + 1 || z === KEEP.back - 1 || z === f ? y === top - 2 ? 'stone_brick_slab[type=top,waterlogged=false]' : pick(STONE, 0.3 + 0.3 * (x - left) / wideAll, x, y, z) : undefined);

  // the great roof: a hipped one that is steeper in its middle and ends in a ridge
  const middle = (f + KEEP.back) / 2, deep = (f - KEEP.back) / 2 + 2, tip = place(124.5, 56, 4).y, high = tip - top;
  for (let y = top; y < tip; y++) {
    const i = (y - top) / high * 34, w = 29 - i * 0.62 - 3.2 * Math.sin(Math.PI * i / 34), a = w * place(124.5, 90 - i, f - 6 * i / 34).size, b = deep * (w / 29) ** 1.5;
    g.fill(Math.round(mid - a), y, Math.round(middle - b), Math.round(mid + a) - 1, y, Math.round(middle + b) - 1, (x, j, z) => {
      const edge = Math.min(x + 0.5 - (mid - a), mid + a - x - 0.5, z + 0.5 - (middle - b), middle + b - z - 0.5);
      if (edge > 2.6) return undefined;
      return tile(x, j, z, (x + 0.5 - mid) / a, y - top);
    });
    if (y + 1 >= tip) g.fill(Math.round(mid - a), y, Math.round(middle - b), Math.round(mid + a) - 1, y, Math.round(middle + b) - 1, (x, j, z) => tile(x, j, z, 0.2, 1));
  }
  // the two small roofs over the round windows
  for (const px of [114, 135]) {
    const front = 11, p = place(px, 79, front), x0 = Math.round(p.x - 2), y0 = Math.round(place(px, 83, front).y), y1 = Math.round(place(px, 75, front).y);
    g.fill(x0, y0 - 2, 2, x0 + 3, y1, front, (x, y, z) => masonry(x, y, z, 0.4 + (x - x0) * 0.05));
    for (let i = 0; i < 3; i++) {
      g.fill(x0 - 1 + i, y1 + i, 2, x0 - 1 + i, y1 + i, front + 1, 'purpur_stairs[facing=east,half=bottom,shape=straight,waterlogged=false]');
      g.fill(x0 + 4 - i, y1 + i, 2, x0 + 4 - i, y1 + i, front + 1, 'purpur_stairs[facing=west,half=bottom,shape=straight,waterlogged=false]');
      g.fill(x0 + i, y1 + i, 2, x0 + 3 - i, y1 + i, front, (x, y, z) => z === front ? masonry(x, y, z, 0.45) : 'blue_terracotta');
    }
  }
}

function wall(g, from, to, front) {
  const left = Math.round(place(from, 170, front).x), right = Math.round(place(to, 170, front).x), top = Math.round(place(124, 150, front).y);
  for (let x = left; x <= right; x++) {
    const v = 0.26 + 0.2 * (x - left) / (right - left), post = Math.floor(x / 2) % 2 === 0;
    g.fill(x, GROUND - 6, front - 3, x, top - 2, front - 1, (i, j, k) => masonry(i, j, k, v - (j >= top - 4 ? 0.1 : 0)));
    // a walk behind the battlements
    g.set(x, top - 1, front - 1, masonry(x, top - 1, front - 1, v + 0.1));
    g.set(x, top - 1, front - 3, 'stone_brick_wall[up=true,north=none,south=none,east=low,west=low,waterlogged=false]');
    if (post) g.fill(x, top, front - 1, x, top + 1, front - 1, (i, j, k) => masonry(i, j, k, v + 0.12));
  }
}

function bridge(g, at) {
  const z = 1, y = Math.round(place(183, 99, z + 2).y), a = Math.floor(at.behindRight.cx + at.behindRight.r - 1), b = Math.ceil(place(200, 99, z).x);
  for (let x = a; x <= b; x++) {
    const k = (x - a) / (b - a), arch = Math.round(y - 11 + 5 * Math.sin(Math.PI * k));
    g.fill(x, arch, z - 2, x, y, z + 1, (i, j, l) => (l === z - 2 || l === z + 1 || j <= arch + 1) ? masonry(i, j, l, 0.42) : undefined);
    // a roofed way: posts, and a ridge along it
    for (let i = 0; i < 3; i++) {
      g.fill(x, y + 1 + i, z - 3 + i, x, y + 1 + i, z - 3 + i, 'purpur_stairs[facing=south,half=bottom,shape=straight,waterlogged=false]');
      g.fill(x, y + 1 + i, z + 2 - i, x, y + 1 + i, z + 2 - i, 'purpur_stairs[facing=north,half=bottom,shape=straight,waterlogged=false]');
      if (i < 2) g.fill(x, y + 1 + i, z - 2 + i, x, y + 1 + i, z + 1 - i, 'blue_terracotta');
    }
  }
}

const GATEHOUSE = { left: -11, right: 11, back: 14 };

function gatehouse(g) {
  const { left, right, back } = GATEHOUSE, top = Math.round(place(124.5, 138, GATE).y);
  g.fill(left, GROUND - 6, back, right, top - 1, GATE - 1, (x, y, z) => {
    if (z < GATE - 4 && x > left + 1 && x < right - 1 && y > GROUND && y < top - 2) return 'air';
    return masonry(x, y, z, 0.3 + 0.16 * (x - left) / 22 - (y > top - 4 && y < top - 1 ? 0.1 : 0));
  });
  g.fill(left, top - 1, GATE, right, top - 1, GATE, (x) => `stone_brick_slab[type=${x % 2 ? 'top' : 'top'},waterlogged=false]`);
  for (let x = left; x <= right; x++) if (Math.abs(x) % 4 < 2) g.fill(x, top, GATE - 1, x, top + 1, GATE - 1, (i, j, k) => masonry(i, j, k, 0.5));
  // the great arch round the gate, of paler stones that stand out a little
  for (let y = GROUND + 1; y <= GROUND + 18; y++) {
    for (let x = -7; x <= 7; x++) {
      const d = arch(x, y, 4.5), e = arch(x, y, 6.6);
      if (d <= 0) g.fill(x, y, GATE - 4, x, y, GATE - 1, 'air');
      else if (e <= 0) g.set(x, y, GATE - 1, (Math.round(Math.atan2(y - SPRING, x) * 4) + (y < SPRING ? y : 0)) % 3 === 0 ? 'polished_andesite' : 'polished_diorite');
    }
  }
  gate(g);
}

/** Where the gate's round part begins. */
const SPRING = GROUND + 9;

/** Below 0 inside an arch of that half width about the gate's middle. */
function arch(x, y, half) {
  return y + 0.5 <= SPRING ? Math.abs(x) + 0.5 - half : Math.hypot(x, y - SPRING + 0.5) + 0.35 - half;
}

/** Two leaves, three blocks thick: panels of light between two dark wooden lattices, as painted. They meet in the middle column. */
function gate(g) {
  const post = (side) => `dark_oak_fence[north=false,south=false,east=${side},west=${side},waterlogged=false]`;
  for (let y = GROUND + 1; y <= GROUND + 13; y++) {
    for (let x = -4; x <= 4; x++) {
      if (arch(x, y, 4.5) > 0) continue;
      const row = y - GROUND, beam = row % 4 === 1, hot = Math.hypot(x / 4.5, (row - 4.5) / 7) + (hash(x, y, 81) - 0.5) * 0.3 < 0.75;
      for (const z of [GATE - 2, GATE - 4]) g.set(x, y, z, beam ? post(true) : (x & 1) !== 0 ? post(false) : 'air');
      g.set(x, y, GATE - 3, hot ? 'ochre_froglight[axis=z]' : 'shroomlight');
    }
  }
}

function hut(g, from, to, row, front) {
  const mid = (from + to) / 2, p = place(mid + 0.5, row, front), cx = Math.floor(p.x), half = 3, top = Math.round(p.y), cz = front - 1 - half;
  g.fill(cx - half, GROUND - 6, cz - half, cx + half, top - 1, cz + half, (x, y, z) => Math.max(Math.abs(x - cx), Math.abs(z - cz)) === half || y <= GROUND ? masonry(x, y, z, 0.3 + 0.05 * (x - cx + half)) : undefined);
  const high = Math.round(14 * p.size) + 1;
  for (let i = 0; i <= high; i++) {
    const r = Math.max(0, (half + 2) * (1 - i / high) ** 1.15);
    g.fill(cx - Math.round(r), top + i, cz - Math.round(r), cx + Math.round(r), top + i, cz + Math.round(r), (x, y, z) => tile(x, y, z, (x - cx) / Math.max(1, r), i));
  }
}

// ---- windows, in the order of `Lights.ORDER`

const arched = (x, y) => ({ x, y, wide: 5, high: 8, kind: 'arch' }), slit = (x, y) => ({ x, y, wide: 3, high: 7, kind: 'slit' }), small = (x, y) => ({ x, y, wide: 4, high: 4, kind: 'round' });
const WINDOWS = [
  arched(27, 176), arched(46, 164), arched(41, 146), slit(51, 128), slit(66, 160), slit(77, 164), slit(88, 160), arched(82, 130), slit(87, 112), slit(81, 95),
  slit(104, 139), arched(113, 122), arched(106, 97), small(112, 77), slit(123, 53), slit(163, 75), slit(166, 93), arched(160, 118), slit(178, 102), slit(186, 102),
  slit(205, 115), arched(200, 132), arched(206, 152), arched(227, 175), slit(192, 160), slit(180, 164), slit(168, 160), slit(177, 137), slit(142, 139),
  small(133, 77), arched(138, 97), arched(131, 122), arched(122, 124),
];

/** The first thing the eye meets at that height, coming from the south. */
function face(g, x, y) {
  for (let z = 60; z > -60; z--) if (!g.empty(x, y, z)) return z;
  return undefined;
}

function windows(g) {
  for (const w of WINDOWS) {
    const px = w.x + w.wide / 2, py = w.y + w.high / 2;
    // the depth is not known before the place is, nor the place before the depth: twice is enough
    let z, p;
    for (const guess of [14, 2, -4]) {
      z = guess;
      let found = true;
      for (let i = 0; i < 3 && found; i++) {
        p = place(px, py, z + 1);
        const f = face(g, Math.floor(p.x), Math.round(p.y));
        found = f !== undefined && Math.abs(f - z) < 25;
        if (found) z = f;
      }
      if (found) break;
    }
    const wide = w.kind === 'arch' ? 3 : 2, high = w.kind === 'round' ? 2 : 4;
    const x0 = Math.round(p.x - wide / 2), y0 = Math.round(p.y - high / 2);
    let deep = 60;
    for (let x = x0; x < x0 + wide; x++) deep = Math.min(deep, face(g, x, y0 + 1) ?? 60);
    for (let y = y0 - 1; y <= y0 + high; y++) {
      for (let x = x0 - 1; x <= x0 + wide; x++) {
        const side = x < x0 || x >= x0 + wide, end = y < y0 || y >= y0 + high;
        if (side && end) continue;
        if (side || end) {
          const f = Math.max(deep, Math.min(face(g, x, y) ?? deep, deep + 1));
          g.set(x, y, f, y < y0 ? 'polished_diorite' : 'polished_andesite');
          continue;
        }
        g.fill(x, y, deep + 1, x, y, deep + 3, 'air');
        const corner = wide === 3 && y === y0 + high - 1 && x !== x0 + 1;
        const middle = wide === 3 ? x === x0 + 1 : y > y0 && y < y0 + high - 1;
        if (corner) g.set(x, y, deep, `stone_brick_stairs[facing=${x === x0 ? 'west' : 'east'},half=top,shape=straight,waterlogged=false]`);
        else g.set(x, y, deep, middle ? 'yellow_stained_glass' : 'orange_stained_glass');
        g.set(x, y, deep - 1, middle ? 'ochre_froglight[axis=y]' : 'shroomlight');
      }
    }
  }
  rose(g);
}

/** The rose window over the gate: coloured by the part of the ring, and lit from inside its wall, so that the hall sees it too. */
function rose(g) {
  const p = place(124.5, 105.5, KEEP.front), y0 = Math.round(p.y - 0.5), z = KEEP.front - 1;
  for (let y = -5; y <= 5; y++) {
    for (let x = -5; x <= 5; x++) {
      const d = Math.hypot(x, y);
      if (d > 5.3) continue;
      if (d > 4.3) {
        g.fill(x, y0 + y, z - 2, x, y0 + y, z, 'polished_diorite');
        continue;
      }
      const part = Math.floor((Math.atan2(y, x) + Math.PI) / (Math.PI / 4) + 0.5) % 2, spoke = d > 1.5 && d < 3.7 && (x === 0 || y === 0 || Math.abs(x) === Math.abs(y));
      const glass = d < 1.5 ? 'yellow' : d < 2.9 ? spoke ? 'white' : 'orange' : part ? 'magenta' : 'lime';
      const lamp = d < 2.9 ? 'ochre_froglight[axis=z]' : part ? 'pearlescent_froglight[axis=z]' : 'verdant_froglight[axis=z]';
      g.set(x, y0 + y, z, glass + '_stained_glass');
      g.set(x, y0 + y, z - 1, lamp);
      g.set(x, y0 + y, z - 2, glass + '_stained_glass');
    }
  }
}

// ---- what hangs and grows on it

/** A long banner with the moon on it, that ends in two points. */
function cloth(g, px) {
  const p = place(px + 2.5, 141, GATE), x0 = Math.round(p.x - 1.5), top = Math.round(p.y), moonAt = ['.W.', 'W..', 'W..', '.W.'];
  for (let i = 0; i < 12; i++) {
    for (let x = 0; x < 3; x++) {
      if (i === 11 && x === 1) continue;
      const pale = i > 2 && i < 7 && moonAt[i - 3][x] === 'W';
      g.set(x0 + x, top - 1 - i, GATE, pale ? 'white_wool' : i === 0 ? 'pink_wool' : (x + i) % 5 === 0 ? 'purple_wool' : 'magenta_wool');
    }
  }
}

const HOLDS = /bricks|andesite|diorite|calcite|tiles|terracotta|purpur_block|amethyst_block|stone$/;

function ivy(g) {
  const places = [[37, 140, 13, 48], [58, 151, 22, 26], [100, 92, 7, 32], [197, 128, 9, 58], [150, 151, 14, 24], [216, 120, 5, 60], [70, 150, 14, 30], [168, 151, 20, 20]];
  places.forEach(([px, py, wide, long], i) => {
    const a = Math.floor(place(px, py + 10, 12).x), b = Math.ceil(place(px + wide, py + 10, 12).x), top = Math.round(place(px, py, 12).y);
    for (let x = a; x <= b; x++) {
      const n = Math.round(long / 2 * (0.3 + 0.8 * hash(x, i, 71)) * (1 - 0.4 * (x - a) / (b - a + 1)));
      for (let y = top; y > top - n && y > GROUND; y--) {
        const z = face(g, x, y);
        if (z === undefined || z < -12 || !HOLDS.test(g.get(x, y, z).split('[')[0])) continue;
        const h = hash(x, y, 72);
        if (h < 0.16) g.set(x, y, z + 1, 'azalea_leaves[distance=1,persistent=true,waterlogged=false]');
        else if (h < 0.78) g.set(x, y, z + 1, 'vine[north=true,south=false,east=false,west=false,up=false]');
        else if (h < 0.88) g.set(x, y, z + 1, 'glow_lichen[north=true,south=false,east=false,west=false,up=false,down=false,waterlogged=false]');
      }
    }
  });
}

// ---- the way up from the water

function steps(g) {
  for (let z = GATE; z <= GATE + 17; z++) {
    // two blocks of way for each block down
    const down = Math.max(0, (z - GATE - 3) / 2), y = GROUND - Math.ceil(down), half = 5 + Math.round(Math.max(0, z - GATE - 3) * 0.3), whole = Number.isInteger(down);
    if (y < WATER - 2) break;
    for (let x = -half - 1; x <= half + 1; x++) {
      g.fill(x, y + 1, z, x, y + 6, z, (i, j) => g.get(i, j, z).includes('water') && j < WATER ? undefined : 'air');
      g.fill(x, WATER - 5, z, x, y - 1, z, 'stone');
      const rail = Math.abs(x) === half + 1, worn = hash(x, z, 74);
      if (rail) {
        g.fill(x, y, z, x, y + 1, z, (i, j, k) => masonry(i, j, k, 0.5));
        g.set(x, y + 2, z, 'stone_brick_slab[type=bottom,waterlogged=false]');
      } else {
        const stone = worn < 0.2 ? 'mossy_stone_brick' : 'stone_brick';
        g.set(x, y, z, whole || y < WATER - 1 ? stone + 's' : `${stone}_slab[type=bottom,waterlogged=${y < WATER}]`);
        if (!whole && y >= WATER) g.set(x, y - 1, z, 'stone_bricks');
      }
    }
    // lamps on the walls beside it
    if ((z - GATE) % 6 === 4) for (const x of [-half - 1, half + 1]) {
      g.fill(x, y + 2, z, x, y + 3, z, 'polished_blackstone_wall[up=true,north=none,south=none,east=none,west=none,waterlogged=false]');
      g.set(x, y + 4, z, 'lantern[hanging=false,waterlogged=false]');
    }
  }
}

/** It floats over the last step, which is under water, between the walls beside the steps. */
const BOATS = [{ x: 5.5, y: 94.5, z: 41.6, yaw: 0, wood: 'dark_oak' }];

function trees(g) {
  const all = [[8, 22], [15, 31], [40, 17], [55, 24], [62, 34], [71, 21], [80, 15], [92, 19], [156, 16], [163, 25], [172, 19], [186, 14], [214, 23], [243, 33], [236, 18], [250, 20], [3, 14], [30, 13]];
  for (const [px, high] of all) {
    // as near to the water as the island goes there, but not before the steps
    let z = 31, p;
    do p = place(px + 0.5, 188, --z); while (island(Math.round(p.x), z) > 0.92 && z > -3);
    let x = Math.floor(p.x);
    while (island(x, z) > 0.94) x -= Math.sign(x);
    const y = topOf(g, x, z);
    fir(g, x, y + 1, z, Math.round(high * p.size) + 1, 0.27);
  }
  // and some behind the walls, that look over them
  for (let i = 0; i < 26; i++) {
    const a = hash(i, 1, 75) * Math.PI * 2, x = Math.round(EYE.x + Math.cos(a) * 67 * 0.84), z = Math.round(-3 + Math.sin(a) * 43 * 0.84);
    if (z > 6 || !/grass|moss|podzol/.test(g.get(x, topOf(g, x, z), z))) continue;
    fir(g, x, topOf(g, x, z) + 1, z, 9 + Math.round(6 * hash(i, 2, 75)), 0.27);
  }
}

/** Small plants on the island, and pads on the water beside it. */
function garden(g) {
  for (let z = -48; z < 44; z++) {
    for (let x = -68; x < 72; x++) {
      const y = topOf(g, x, z), h = hash(x, z, 76), on = g.get(x, y, z);
      if (on.includes('water')) {
        if (island(x, z) < 1.2 && Math.abs(x) > 12 && noise(x, z, 7, 77) > 0.62 && h < 0.3 && g.empty(x, WATER, z)) g.set(x, WATER, z, 'lily_pad');
        continue;
      }
      if (!g.empty(x, y + 1, z) || !/moss_block|grass_block|podzol/.test(on)) continue;
      if (h < 0.16) g.set(x, y + 1, z, 'fern');
      else if (h < 0.34) g.set(x, y + 1, z, 'short_grass');
      else if (h < 0.4) g.set(x, y + 1, z, 'moss_carpet');
      else if (h < 0.42) g.set(x, y + 1, z, h < 0.41 ? 'flowering_azalea' : 'azalea');
      else if (h < 0.45) g.set(x, y + 1, z, 'allium');
    }
  }
}

module.exports = { build, BOATS, masonry, pick, STONE, GROUND, KEEP, GATEHOUSE, SPRING, arch, island, WINDOWS };
