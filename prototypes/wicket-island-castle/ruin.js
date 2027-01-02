// What the years have done to the castle: roofs torn open down to their rafters, walls that have lost stones, gaps in the battlements,
// trees on towers, roots down the walls and green over all of it. It stays a ruin one wants to live in: no way, no room and no window
// is ever covered, and every floor still stands. Wild at its foot and on its right side, whole and pale up where the moon hangs.
'use strict';
const { Grid, WIDE, noise, noise3, hash, hash3, clamp } = require('./grid.js');
const { PART, SHAPES, post } = require('./palette.js');
const { OUT, ALL } = require('./kit.js');
const { G, WALL, RING, WILD, TURRET } = require('./castle.js');
const { tree } = require('./land.js');
const { LEAF } = require('./green.js');

const KEEPS = '[distance=1,persistent=true,waterlogged=false]', RAFTER = 'dark_oak_log[axis=y]', ROOT = 'dark_oak_wood[axis=y]';
const GLASS = /glass|froglight|shroomlight|lantern|candle/, STONE = /brick|stone|deepslate|andesite|calcite|cobble|chalk|dacite/, THIN = /stairs|slab|_wall\[|sand|glow/, HANGS = /chain|lantern|chandelier|banner|rod|vine/;
const DEG = Math.PI / 180;

/** How wild a place is, 0 to 1: most on the right and at the back, least at the gate, and nothing at all high up. */
const wildness = (x, y, z) => {
  const right = clamp((x + 5) / 62) * 0.42, tower = Math.abs(x - WILD.x) < 10 && Math.abs(z - WILD.z) < 10 ? 0.5 : 0, gate = z > 36 && Math.abs(x) < 20 ? 0.26 : 0;
  return clamp(0.4 + right + tower - gate + (z < -40 ? 0.14 : 0) + (x < -50 ? 0.12 : 0)) * (1 - clamp((y - 176) / 30));
};

/**
 * Where roofs are open: the middle of what is gone and how far it reaches. `cone` is the middle of a spire, `ribs` the axis along which a
 * gable's rafters stand in a row; `whole` takes everything there, the gilded point too.
 */
const BREAKS = [
  { at: [66, 141, 45], r: [7.5, 8, 7.5], cone: [62, 40] }, { at: [57, 152, 36], r: [4, 4, 4], cone: [62, 40] },
  { at: [62, 167, -76], r: [13, 15, 13], cone: [62, -76], whole: true }, { at: [66, 146, -18], r: [15, 14, 15], cone: [66, -18], whole: true },
  { at: [6, 138, 19], r: [7, 9, 7], ribs: 'z' }, { at: [-6, 140, 7], r: [5, 6, 4.5], ribs: 'z' }, { at: [-40, 127, 15], r: [6.5, 8, 6], ribs: 'z' }, { at: [48, 129, 20], r: [6, 9, 6], ribs: 'z' },
  { at: [20, 128, -64], r: [8, 9, 7], ribs: 'x' }, { at: [-16, 130, -71], r: [5, 6, 5], ribs: 'x' }, { at: [25, 138, -10], r: [5, 6, 5], ribs: 'x' },
];

/** Trees that have rooted on the castle: where, how big, and of which leaves. */
const SPROUTS = [
  [69, 134, 47, 12, 7, 'violet'], [71, 131, -13, 9, 6.5, 'violet'], [68, 142, -82, 9, 6, 'deep'], [33, 117, 44, 7, 4, 'deep'], [51, 122, 19, 8, 4.5, 'moon'], [-37, 120, 17, 8, 4.5, 'moon'], [-13, 131, 39, 5, 3, 'moon'],
  [-47, 117, 44, 5, 3, 'violet'], [66, 117, 12, 7, 4.5, 'deep'], [-66, 117, -44, 6, 4, 'deep'], [30, 131, -72, 8, 5, 'deep'],
];

const at = (x, y, z) => Grid.at(x, y, z);

/** Where a parapet is gone and the fall behind it is deep, a stump of it stays: on its own stones, or beside a way that is no wider. */
function stumps(kit) {
  let w;
  const { Walker } = require('./walk.js'), { open, ground } = require('./edges.js'), { g } = kit;
  // a stump may move the edge one block inwards
  for (let n = 0; n < 3; n++) {
    w = new Walker(g).walk(0.5, 101, 6.5);
    const list = [...open(w)].filter((e) => !ground(e.x, e.z));
    if (!list.length) break;
    for (const { x, h, z, a, b } of list) {
      const X = Math.floor(x), Y = Math.ceil(h - 0.01), Z = Math.floor(z), own = !kit.isLane(X, Y, Z) && g.empty(X, Y, Z), [u, v] = own ? [X, Z] : [X + a, Z + b];
      if (!g.empty(u, Y, v)) continue;
      if (g.empty(u, Y - 1, v)) kit.set(u, Y - 1, v, PART.moss);
      g.set(u, Y, v, post(hash3(u, Y, v, 655) < 0.5 ? 'mossy_stone_bricks' : 'mossy_cobblestone'));
    }
  }
  return w;
}

/** Opens the roofs. What lies under a hole and hangs from it stays where it is. */
function breaks(kit) {
  const { g } = kit;
  for (const b of BREAKS) {
    const [X, Y, Z] = b.at, [A, B, C] = b.r, gone = [];
    for (let y = Math.floor(Y - B - 2); y <= Y + B + 2; y++) for (let z = Math.floor(Z - C - 2); z <= Z + C + 2; z++) for (let x = Math.floor(X - A - 2); x <= X + A + 2; x++) {
      if (!kit.isRoof(x, y, z) && !(b.whole && /cincinnasite|lightning/.test(g.get(x, y, z)))) continue;
      if (Math.hypot((x - X) / A, (y - Y) / B, (z - Z) / C) + (noise3(x + 300, y, z + 300, 3, 601) - 0.5) * 0.7 > 1) continue;
      if (HANGS.test(g.get(x, y - 1, z))) continue;
      const outer = !kit.isRoof(x, y + 1, z), turn = b.cone ? Math.round(((Math.atan2(z - b.cone[1], x - b.cone[0]) / DEG + 360) % 30) / 30 * Math.max(3, Math.hypot(x - b.cone[0], z - b.cone[1]) * 0.52)) : 0;
      const rib = b.cone ? turn === 0 : (b.ribs === 'z' ? z : x) % 4 === 0;
      gone.push([x, y, z, rib && outer && hash3(x, y >> 2, z, 602) < 0.8]);
    }
    for (const [x, y, z, rib] of gone) {
      kit.roofs[at(x, y, z)] = 0;
      g.set(x, y, z, rib ? RAFTER : 'air');
    }
    // no single tile is left hanging in the air
    for (const [x, y, z] of gone) for (const d of ALL) {
      const [u, w] = [x + OUT[d][0], z + OUT[d][1]];
      if (kit.isRoof(u, y, w) && g.empty(u, y - 1, w) && ALL.every((s) => g.empty(u + OUT[s][0], y, w + OUT[s][1]))) { kit.roofs[at(u, y, w)] = 0; g.set(u, y, w, 'air'); }
    }
  }
}

/** Trees on walls and towers; their roots run down the stones below them. */
function sprouts(kit) {
  SPROUTS.forEach(([x, y, z, high, wide, leaf], n) => {
    while (y > 102 && kit.g.empty(x, y - 1, z)) y--;
    tree(kit, x, y, z, { high, wide, leaf: LEAF[leaf], seed: 40 + n, lean: 2.5, hang: 0.16 });
    for (let i = 0; i < 4; i++) root(kit, x, y - 1, z, 5 + 3 * hash(n, i, 611) * wide, 620 + n * 5 + i);
  });
}

/** One root: it creeps down the outside of whatever it finds. */
function root(kit, x, y, z, long, seed) {
  let [u, w] = [x + Math.round(3 * (hash(seed, 1, 612) - 0.5)), z + Math.round(3 * (hash(seed, 2, 612) - 0.5))];
  for (let j = 0; j < long; j++) {
    const v = y - j, step = [[0, 0], ...ALL.map((d) => OUT[d])].map(([a, b]) => [u + a, w + b]).find(([a, b]) => kit.g.empty(a, v, b) && !kit.isInner(a, v, b) && !kit.isLane(a, v, b) && ALL.some((d) => STONE.test(kit.g.get(a + OUT[d][0], v, b + OUT[d][1]))));
    if (!step || ALL.some((d) => GLASS.test(kit.g.get(step[0] + OUT[d][0], v, step[1] + OUT[d][1])))) { if (j > 2) return; continue; }
    [u, w] = step;
    kit.set(u, v, w, ROOT);
  }
}

/** The great roots of the tree on the wild tower's crown, which hold the tower together. */
function tower(kit) {
  const { x, z, r, top } = WILD;
  for (let n = 0; n < 7; n++) {
    const from = (n * 51 + 20) * DEG, low = 101 + Math.floor(34 * hash(n, 3, 613)) * (n % 3 ? 1 : 0);
    for (let y = top - 2; y >= low; y--) {
      const t = from + (top - y) * 0.011 * (n % 2 ? 1 : -1) + (noise(n * 9 + 50, y, 9, 614) - 0.5) * 0.9, R = (y < 140 ? r + 1 : r) + 1.3, X = Math.round(x + Math.cos(t) * R), Z = Math.round(z + Math.sin(t) * R);
      for (const [a, b] of (top - y) < 30 + 20 * hash(n, 4, 613) ? [[0, 0], [1, 0]] : [[0, 0]]) {
        if (!kit.g.empty(X + a, y, Z + b) || kit.isInner(X + a, y, Z + b) || kit.isLane(X + a, y, Z + b) || ALL.some((d) => GLASS.test(kit.g.get(X + a + OUT[d][0], y, Z + b + OUT[d][1])))) continue;
        kit.set(X + a, y, Z + b, ROOT);
      }
    }
  }
}

/** Gaps in the battlements, closed again by a hedge of leaves. */
function battlements(kit) {
  const { x: X, back, outer } = WALL, line = [];
  for (let a = -56; a <= 56; a++) line.push([a, outer + 1, 's'], [a, back - 4, 'n']);
  for (let b = back + 6; b <= 34; b++) line.push([X + 4, b, 'e'], [-X - 4, b, 'w']);
  for (const [x, z, d] of line) {
    const n = noise(x + 300, z + 300, 6, 615);
    if (Math.abs(x) < 18 && z > 40 || n + wildness(x, 118, z) * 0.35 < 0.66) continue;
    for (const y of [118, 119]) if (!GLASS.test(kit.g.get(x, y, z))) kit.g.set(x, y, z, 'air');
    if (hash(x, z, 616) < 0.75) kit.set(x, 118, z, LEAF.deep(x, 118, z) + KEEPS);
    if (hash(x, z, 617) < 0.3) kit.set(x, 119, z, LEAF.deep(x, 119, z) + KEEPS);
    const [a, b] = OUT[d];
    for (let j = 0, long = 2 + 11 * hash(x, z, 618); j < long; j++) if (clearOf(kit, x + a, 118 - j, z + b)) kit.add(x + a, 118 - j, z + b, LEAF.deep(x, 118 - j, z) + KEEPS);
  }
}

/** Whether a leaf there would stand before no window and in nobody's way. */
function clearOf(kit, x, y, z) {
  if (kit.isLane(x, y, z) || kit.isInner(x, y, z)) return false;
  for (let c = -1; c <= 1; c++) for (let b = -1; b <= 1; b++) for (let a = -1; a <= 1; a++) if (GLASS.test(kit.g.get(x + a, y + b, z + c))) return false;
  return true;
}

/** Everything that grows on the walls: looked at first, set afterwards, so that no leaf climbs on a leaf. */
function overgrow(kit) {
  const { g } = kit, L = WIDE * WIDE, glass = g.names.map((n) => GLASS.test(n)), stone = g.names.map((n) => STONE.test(n) && !THIN.test(n)), some = g.names.map((n) => !/air$|water|leaves|vine|chain|lantern|banner|rod|light/.test(n));
  const leaves = [], vines = [], hang = [], worn = [], roofs = [];
  for (let y = 97; y <= 226; y++) for (let z = -94; z <= 56; z++) for (let x = -86; x <= 86; x++) {
    const i = at(x, y, z), k = g.cells[i];
    if (k !== 0 && !g.empty(x, y, z)) {
      if (kit.roofs[i] && g.empty(x, y + 1, z)) { const w = wildness(x, y, z), n = noise3(x + 300, y * 0.6, z + 300, 9, 621) * 0.9 + noise3(x + 300, y, z + 300, 3.5, 656) * 0.1; if (n > 0.77 - w * 0.2) roofs.push([x, y, z, n - 0.77 + w * 0.2]); }
      continue;
    }
    if (kit.inner[i] || kit.lane[i]) continue;
    const w = wildness(x, y, z);
    if (w <= 0) continue;
    const d = ALL.find((s) => stone[g.cells[i - OUT[s][1] * WIDE - OUT[s][0]]]);
    if (!d) {
      // under a ledge: what hangs from it
      if (some[g.cells[i + L]] && hash(x, z, 622) < 0.1 + 0.2 * w) hang.push([x, y, z, 2 + Math.floor((3 + 15 * w) * hash(x, z, 623) ** 1.6)]);
      continue;
    }
    const [dx, dz] = OUT[d], [sx, sz] = dx ? [0, 1] : [1, 0];
    let near = 9;
    for (let b = -3; b <= 3; b++) for (let a = -3; a <= 3; a++) if (glass[g.cells[i + b * L + (sz * a - dz) * WIDE + sx * a - dx]]) near = Math.min(near, Math.max(Math.abs(a), Math.abs(b)));
    const high = 106 + 84 * w * (0.35 + 0.9 * noise(x * 0.8 + 300, z * 0.8 + 300, 9, 624)), n = noise3(x + 300, y * 0.5, z + 300, 6, 625) + (hash3(x, y, z, 626) - 0.5) * 0.06, most = 0.29 + w * 0.34 - clamp((y - high) / 24) * 0.5;
    if (near > 1 && n < most) (n < most - 0.1 ? leaves : vines).push([x, y, z, d, most - n]);
    const wear = noise3(x + 500, y * 0.8, z + 500, 5, 627);
    if (near > 2 && y < 176 && wear > 0.76 - w * 0.2) worn.push([x - dx, y, z - dz, d, wear - 0.76 + w * 0.2]);
  }
  // stones that have gone to moss, cracked, or fallen out of the face
  for (const [x, y, z, d, much] of worn) {
    if (!/brick|andesite|cobble|stone/.test(g.get(x, y, z)) || /long_blue|calcite|chalk|asurine/.test(g.get(x, y, z)) || kit.isLane(x, y, z)) continue;
    const [dx, dz] = OUT[d], deep = stone[g.cells[at(x - dx, y, z - dz)]] && !kit.isInner(x - 2 * dx, y, z - 2 * dz) || y < G;
    if (much > 0.09 && deep && g.empty(x + dx, y, z + dz)) {
      g.set(x, y, z, 'air');
      g.set(x - dx, y, z - dz, hash3(x, y, z, 628) < 0.5 ? 'mossy_cobblestone' : 'biomeswevegone:mossy_stone');
      if (much < 0.13 || hash3(x, y, z, 629) < 0.35) g.set(x, y, z, LEAF.deep(x, y, z) + KEEPS);
    } else g.set(x, y, z, hash3(x, y, z, 630) < 0.34 ? 'cracked_stone_bricks' : PART.moss(x, y, z));
  }
  for (const [x, y, z, d, n] of leaves) {
    const kind = x > 24 && noise(x + 300, z + y + 300, 12, 631) > 0.62 ? 'moon' : 'deep';
    kit.add(x, y, z, LEAF[kind](x, y, z) + KEEPS);
    const [dx, dz] = OUT[d];
    // thick cushions, a second leaf deep
    if (n > 0.2 && hash3(x, y, z, 632) < 0.7 && clearOf(kit, x + dx, y, z + dz)) kit.add(x + dx, y, z + dz, LEAF[kind](x, y, z) + KEEPS);
  }
  for (const [x, y, z, d] of vines) kit.add(x, y, z, `vine[north=${d === 's'},south=${d === 'n'},east=${d === 'w'},west=${d === 'e'},up=false]`);
  for (const [x, y, z, long] of hang) strand(kit, x, y, z, long);
  for (const [x, y, z, much] of roofs) {
    if (!SHAPES[g.get(x, y, z)] && !/obsidian|umbralith/.test(g.get(x, y, z))) continue;
    g.set(x, y, z, 'moss_block');
    kit.roofs[at(x, y, z)] = 0;
    if (much > 0.06 && !kit.isLane(x, y + 1, z) && hash3(x, y, z, 633) < 0.3 + much * 3) kit.add(x, y + 1, z, LEAF.deep(x, y, z) + KEEPS);
  }
}

/** Leaves that hang free from under (x, y + 1, z), and stop before a window. */
function strand(kit, x, y, z, long, leaf = 'deep') {
  for (let j = 0; j < long; j++) {
    if (!kit.g.empty(x, y - j, z) || !clearOf(kit, x, y - j, z)) return;
    kit.g.set(x, y - j, z, LEAF[leaf](x, y - j, z) + KEEPS);
  }
}

/** Long strands from the lower bow of the ring, and the bridge of vines to the turret that hangs in the air. */
function air(kit) {
  const { g } = kit, { x: X, y: Y, z: Z, r } = RING;
  for (let a = -36; a <= 37; a++) for (let c = -3; c <= 3; c++) {
    const h = hash(a + 90, c + 90, 641);
    if (h > 0.24) continue;
    let y = Math.round(Y - Math.sqrt(Math.max(0, r * r - a * a))) - 3;
    while (y < Y - 8 && g.empty(X + a, y + 1, Z + c)) y++;
    if (y >= Y - 8 || !g.empty(X + a, y, Z + c)) continue;
    strand(kit, X + a, y, Z + c, 3 + Math.floor(70 * h * (0.5 + 0.5 * Math.abs(Math.sin(a * 0.35)))), h < 0.13 ? 'moon' : 'deep');
  }
  // the bridge: two ropes of leaves over its rails, and a thick beard under its planks
  const decks = [];
  for (let y = 172; y <= 188; y++) for (let z = -38; z <= -14; z++) for (let x = WILD.x + 5; x <= TURRET.x + 4; x++) if (/spruce_(planks|slab)/.test(g.get(x, y, z))) decks.push([x, y, z]);
  for (const [x, y, z] of decks) {
    const h = hash(x, z, 642), rim = ALL.some((d) => g.empty(x + OUT[d][0], y, z + OUT[d][1]) && g.empty(x + OUT[d][0], y + 1, z + OUT[d][1]));
    if (rim) for (const d of ALL) { const [u, w] = [x + OUT[d][0], z + OUT[d][1]]; if (g.empty(u, y, w) && !kit.isLane(u, y, w) && !kit.isInner(u, y, w)) { kit.add(u, y, w, LEAF.deep(u, y, w) + KEEPS); if (hash(u, w, 643) < 0.6) strand(kit, u, y - 1, w, 2 + Math.floor(9 * hash(u, w, 644)), hash(u, w, 645) < 0.3 ? 'violet' : 'deep'); if (hash(u, w, 646) < 0.35) kit.add(u, y + 1, w, LEAF.deep(u, y, w) + KEEPS); } }
    if (rim && hash(x, z, 657) < 0.16 && g.empty(x, y - 1, z) && g.empty(x, y - 2, z)) { g.set(x, y - 1, z, 'chain[axis=y,waterlogged=false]'); g.set(x, y - 2, z, 'lantern[hanging=true,waterlogged=false]'); continue; }
    strand(kit, x, y - 1, z, 1 + Math.floor(7 * h * h + (h > 0.8 ? 6 : 0)), h > 0.9 ? 'violet' : 'deep');
  }
  // three ropes of vines that hold it, from the crown of the wild tower
  for (const [p, q, sag] of [[[WILD.x + 6, 181, WILD.z + 3], [TURRET.x - 4, TURRET.floor + 9, TURRET.z + 2], 5], [[WILD.x + 6, 175, WILD.z + 5], [TURRET.x - 4, TURRET.floor - 1, TURRET.z + 3], 7], [[WILD.x + 5, 168, WILD.z + 5], [TURRET.x - 1, TURRET.floor - 8, TURRET.z + 1], 9]]) {
    for (let i = 0, n = 90; i <= n; i++) {
      const k = i / n, [x, y, z] = p.map((v, c) => Math.round(v + (q[c] - v) * k - (c === 1 ? sag * Math.sin(k * Math.PI) : 0)));
      for (const [b, c] of [[0, 0], [-1, 0], [0, 1]]) if (g.empty(x, y + b, z + c) && clearOf(kit, x, y + b, z + c)) g.set(x, y + b, z + c, b || c ? LEAF.deep(x, y + b, z) + KEEPS : ROOT);
      if (i % 3 === 0 && hash(x, i, 660) < 0.7) strand(kit, x, y - 2, z, 2 + Math.floor(8 * hash(x, i, 661)), hash(x, i, 662) < 0.25 ? 'violet' : 'deep');
      if (i % 22 === 11 && g.empty(x, y - 2, z + 1)) { g.set(x, y - 1, z + 1, 'chain[axis=y,waterlogged=false]'); g.set(x, y - 2, z + 1, 'lantern[hanging=true,waterlogged=false]'); }
    }
  }
  // and what the turret trails behind it
  for (let c = -5; c <= 5; c++) for (let a = -5; a <= 5; a++) {
    if (Math.hypot(a, c) > 5.4 || hash(a + 40, c + 40, 647) > 0.42) continue;
    let y = TURRET.floor - 14;
    while (y < TURRET.floor + 1 && g.empty(TURRET.x + a, y + 1, TURRET.z + c)) y++;
    if (y <= TURRET.floor) strand(kit, TURRET.x + a, y, TURRET.z + c, 2 + Math.floor(12 * hash(a + 40, c + 40, 648)), 'deep');
  }
}

/** Bushes and fallen stones along the foot of the walls, outside. */
function foot(kit) {
  for (const [k, l] of kit.tops) {
    const [x, z] = k.split(',').map(Number), { x: X, back, outer } = WALL, off = Math.max(z - outer, back - 3 - z, Math.abs(x) - X - 3);
    if (off < 1 || off > 6 || l.wet !== undefined || Math.abs(x) < 13 && z > 30) continue;
    const n = noise(x + 300, z + 300, 5, 651), high = Math.round((n - 0.42) * 22 * (1 - off / 8) * (0.6 + wildness(x, 105, z)));
    for (let j = 1; j <= high; j++) if (hash3(x, j, z, 652) < 0.86 && clearOf(kit, x, l.top + j, z)) kit.add(x, l.top + j, z, LEAF[noise(x + 300, z + 300, 14, 653) > 0.64 ? 'moon' : 'deep'](x, j, z) + KEEPS);
    if (high <= 0 && hash(x, z, 654) < 0.07 && !kit.isLane(x, l.top + 1, z)) kit.add(x, l.top + 1, z, hash(x, z, 655) < 0.5 ? 'mossy_cobblestone' : 'create:cut_andesite_bricks');
  }
}

/** Floors that lie open to the sky: moss and grass between their stones. */
function paving(kit) {
  const { g } = kit, L = WIDE * WIDE, floor = g.names.map((n) => /polished_cut_(andesite|calcite)$/.test(n));
  for (let y = G; y <= 176; y++) for (let z = -90; z <= 52; z++) for (let x = -80; x <= 80; x++) {
    const i = at(x, y, z);
    if (!floor[g.cells[i]]) continue;
    let open = true;
    for (let j = 1; j < 40 && open; j++) open = !g.cells[i + j * L] || g.empty(x, y + j, z) || /leaves|vine/.test(g.get(x, y + j, z));
    const n = noise(x + 300, z + 300, 4.5, 658), w = wildness(x, y, z);
    if (open && n > 0.72 - w * 0.34) g.set(x, y, z, n > 0.84 - w * 0.34 ? 'moss_block' : hash(x, z, 659) < 0.6 ? 'mossy_stone_bricks' : 'mossy_cobblestone');
  }
}

/** Lit windows in the rock under the front: somebody lives down there too. */
function cellars(kit) {
  const { g } = kit, rock = (x, y, z) => !g.empty(x, y, z) && /stone|andesite|tuff|deepslate|moss|dirt|grass_block/.test(g.get(x, y, z));
  for (const [x, y, wide] of [[-31, 91, 1], [-23, 88, 3], [-15, 93, 1], [15, 91, 3], [21, 86, 1], [27, 92, 1], [34, 88, 3], [43, 92, 1]]) {
    let z = 74;
    const face = (a, b) => { let c = 74; while (c > 46 && (g.empty(x + a, y + b, c) || /leaves|vine|water|roots|carpet/.test(g.get(x + a, y + b, c)))) c--; return c; }, all = [];
    for (let b = -1; b <= 5; b++) for (let a = -2; a <= 2; a++) all.push(face(a, b));
    z = Math.max(...all);
    if (z - Math.min(...all) > 5 || z < 48 || !rock(x, y, z - 4)) continue;
    // a frame of stone that stands in the rock, and free air before it
    for (let b = -1; b <= 5; b++) for (let a = -2; a <= 2; a++) { for (let c = z - 2; c <= z; c++) kit.set(x + a, y + b, c, b < 0 ? PART.foot : PART.wall); for (let c = z + 1; c <= z + 3; c++) if (/leaves|vine|roots/.test(g.get(x + a, y + b, c))) g.set(x + a, y + b, c, 'air'); }
    kit.window({ x, z, y, dir: 's', wide, high: wide > 1 ? 4 : 3, deep: 2, name: 'cellars' });
  }
}

/** Before the trees: what has fallen. */
function fallen(kit) {
  breaks(kit);
  sprouts(kit);
}

/** After the trees: what has grown. */
function grown(kit) {
  tower(kit);
  battlements(kit);
  overgrow(kit);
  air(kit);
  foot(kit);
  paving(kit);
}

module.exports = { fallen, grown, cellars, stumps, wildness, BREAKS, SPROUTS };
