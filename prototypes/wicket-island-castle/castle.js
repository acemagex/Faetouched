// The castle of the crescent: its masses, roofs and windows. What is in its rooms is in `rooms.js`, what grows on it in `green.js`.
//
//   seen from the south (the picture's side), west on the left:
//     a square of walls with four corner towers, the gatehouse with the rose window in the middle of the front
//     behind the gate the great hall, straight to the door; behind the door the round house
//     on the round house stands the ring: a crescent of pale stone, and in it hangs the moon
//     the tall tower holds the crescent on the left and carries one side of the keep on top of it; the wild tower holds its lower horn
'use strict';
const { noise, hash, hash3, clamp } = require('./grid.js');
const { PART, stairs, slab, post, SHAPES, GLASS, LAMP, overgrown } = require('./palette.js');
const { Kit, at } = require('./kit.js');
const { SEAS } = require('./play.js');

const G = 100;
const WALL = { x: 62, front: 40, back: -76, outer: 43, walk: 116, gallery: 108 };
const GATE = { z: 47, wide: 7, high: 10 };
const HALL = { x: 9, south: 33, spring: 117, wall: 15 };
const ROUND = { x: 0, z: -20, r: 18, top: 146 };
/** The ring: its outer circle, and the inner one whose middle lies towards the upper right, so that the stone thins to two horns there. */
const RING = { x: 0, y: 186, z: -14, r: 40, in: 30.5, off: 7.4, turn: 35 * Math.PI / 180, lower: -20, upper: 70 };
RING.ix = RING.x + Math.cos(RING.turn) * RING.off;
RING.iy = RING.y + Math.sin(RING.turn) * RING.off;
const MOON = { x: Math.round(RING.ix) + 1, y: Math.round(RING.iy), z: RING.z, r: 12 };
const TALL = { x: -37, z: -27, r: 7, top: 230 };
const WILD = { x: 37, z: -24, r: 6.5, top: 180 };
const KEEP = { x0: -15, x1: 5, z0: -25, z1: -9, floor: 226, top: 240 };
const TURRET = { x: 61, z: -12, r: 4.5, floor: 184, top: 197 };

const trim = PART.trim(), LB = 'createdeco:long_blue_bricks';

/** One side of the square: a wall with a vaulted way below, a gallery with the row of windows above it, and a walk on top. */
function curtain(kit, { dir, line, from, to, every = 8, skip = () => false, name }) {
  const put = (a, y, d, b) => {
    const [x, z] = dir === 's' || dir === 'n' ? [a, dir === 's' ? line - d : line + d] : [dir === 'e' ? line - d : line + d, a];
    kit.set(x, y, z, b);
  };
  const back = { s: 'n', n: 's', e: 'w', w: 'e' }[dir], mid = (from + to) / 2;
  for (let a = from; a <= to; a++) {
    for (let y = 92; y <= 117; y++) for (let d = 0; d <= 7; d++) {
      const shell = d < 2 || d > 5, floor = y <= G || y === WALL.gallery || y === WALL.walk;
      put(a, y, d, y === 117 ? d === 7 ? PART.main : 'air' : shell ? PART.wall : floor ? y === WALL.walk ? PART.floor : y < G ? PART.foot : PART.floor : 'air');
    }
    // a foot that stands out and leans back, a band under the gallery, and the walk carried out over the face
    for (let y = 90; y <= 102; y++) put(a, y, -1, PART.foot);
    put(a, 103, -1, stairs('create:cut_deepslate_bricks', back));
    put(a, WALL.gallery, -1, slab(LB, true));
    put(a, WALL.walk - 1, -1, stairs(LB, back, true));
    put(a, WALL.walk, -1, PART.trim);
    put(a, 117, -1, PART.main);
    put(a, 117, 7, post('create:cut_andesite_bricks', dir === 's' || dir === 'n' ? 'ew' : 'ns', (a - from) % 4 === 0));
    if ((((a - Math.round(mid)) % 4) + 4) % 4 < 2) {
      put(a, 118, -1, PART.main);
      put(a, 119, -1, slab(LB));
    }
  }
  for (let a = Math.round(mid) % 1; ; a++) break;
  const n = Math.floor((to - from) / 2 / every);
  for (let i = -n; i <= n; i++) {
    const a = Math.round(mid) + i * every, c = dir === 's' || dir === 'n' ? [a, line] : [line, a];
    if (skip(a)) continue;
    kit.window({ x: c[0], z: c[1], y: 110, dir, wide: 3, high: 4, name });
    // a pier between two windows, and a slit below it for the vaulted way
    const b = a + every / 2;
    if (b + 1 < to && !skip(b)) for (let y = 90; y <= 113; y++) for (const o of [0, 1]) for (let d = -2; d < 0; d++) {
      if (y > 106 && d === -2) continue;
      put(b + o - 1 + (every % 2), y, d, y === 113 ? stairs(LB, back) : y === 106 && d === -2 ? stairs(LB, back) : y < 104 ? PART.foot : PART.main);
    }
    kit.arch({ x: dir === 's' || dir === 'n' ? a : line + (dir === 'e' ? -7 : 7), z: dir === 's' ? line - 7 : dir === 'n' ? line + 7 : a, y: G + 1, dir: back, wide: 5, high: 6, deep: 2 });
  }
}

/** A round tower with its winding stair in a slimmer turret at its side: two spires of different height. */
function roundTower(kit, { x, z, r = 9, top = 138, spire = 30, floors = [108, 116, 124, 132], looks = ['s'], turret, name, wide = 3, sag = 1.25 }) {
  kit.tube(x, z, r, 2, 92, top, PART.wall);
  kit.disc(x, z, r - 2, G, PART.floor);
  for (let y = 88; y < G; y++) kit.disc(x, z, r, y, PART.foot);
  for (let y = 88; y <= 102; y++) kit.round(x, z, r + 1, (a, b, dx, dz) => { if (!Kit.within(dx, dz, r)) kit.set(a, y, b, PART.foot); });
  kit.round(x, z, r + 1, (a, b, dx, dz) => { if (!Kit.within(dx, dz, r)) kit.set(a, 103, b, stairs('create:cut_deepslate_bricks', Math.abs(dx) > Math.abs(dz) ? dx > 0 ? 'w' : 'e' : dz > 0 ? 'n' : 's')); });
  for (const y of floors) {
    kit.disc(x, z, r - 2, y, PART.floor);
    kit.round(x, z, r, (a, b, dx, dz) => { if (!Kit.within(dx, dz, r - 1)) kit.set(a, y, b, PART.trim); });
  }
  // the top storey stands out over the rest
  const last = floors[floors.length - 1];
  kit.corbels(x, z, r + 1, last - 1, LB);
  kit.round(x, z, r + 1, (a, b, dx, dz) => {
    if (Kit.within(dx, dz, r)) return;
    for (let y = last; y <= top; y++) kit.set(a, y, b, y === last || y === top ? PART.trim : PART.main);
  });
  for (const dir of looks) for (const y of [G, ...floors]) {
    const out = y === last ? r + 1 : r, [ex, ez] = at(dir, x, z, 0, -out);
    kit.window({ x: ex, z: ez, y: y + 2, dir, wide: y === last ? 3 : y === G ? 1 : wide, high: y === last ? 4 : 4, deep: y === last ? 3 : 2, name });
  }
  const tip = kit.spire(x, z, r + 1, top + 1, spire, { sag });
  if (turret) {
    const { dx, dz, high, spire: s } = turret, tx = x + dx, tz = z + dz;
    for (let y = 88; y <= 99; y++) kit.disc(tx, tz, 3.4, y, PART.foot);
    kit.tube(tx, tz, 3, 1, G, high, PART.wall);
    kit.tube(tx, tz, 3, 1, high - 5, high - 5, PART.trim, null);
    kit.corbels(tx, tz, 4, high - 4, LB);
    kit.tube(tx, tz, 4, 1, high - 3, high, PART.main, null);
    for (let y = 112; y < high - 6; y += 11) for (const dir of turret.looks) {
      const [ex, ez] = at(dir, tx, tz, 0, -3);
      kit.window({ x: ex, z: ez, y, dir, wide: 1, high: 3, deep: 1, frame: null, name });
    }
    for (const dir of turret.looks) {
      const [ex, ez] = at(dir, tx, tz, 0, -4);
      kit.window({ x: ex, z: ez, y: high - 3, dir, wide: 1, high: 3, deep: 2, frame: null, name });
    }
    kit.spire(tx, tz, 4, high + 1, s, { sag: 1.2 });
  }
  return tip;
}

/** The gatehouse: a deep pointed gate, the rose window over it, a gable with pinnacles, and two slim towers. */
function gatehouse(kit) {
  const Z = GATE.z, W = 12;
  kit.fill(-W, 90, 34, W, 130, Z, PART.wall);
  kit.clear(-W + 2, 113, 34, W - 2, 129, Z - 3);
  kit.fill(-W + 2, 112, 34, W - 2, 112, Z - 3, PART.floor);
  const ridge = kit.gable(-W, 34, W, Z, 131, { axis: 'z', steep: 1.25, over: 1, wall: PART.main });
  // the gate stands back in three steps, each framed
  for (let i = 0; i < 4; i++) kit.arch({ x: 0, z: Z + 1 - i, y: G + 1, dir: 's', wide: GATE.wide + 2 * Math.max(0, 2 - i), high: GATE.high + Math.max(0, 2 - i), deep: 1, frame: i === 1 ? () => 'create:cut_asurine_bricks' : PART.pale, of: LB });
  kit.arch({ x: 0, z: Z - 3, y: G + 1, dir: 's', wide: GATE.wide, high: GATE.high, deep: 1, frame: PART.trim });
  kit.clear(-8, G + 1, 34, 8, 111, Z - 4);
  kit.fill(-8, G, 34, 8, G, Z + 2, (x, y, z) => z > Z - 4 && Math.abs(x) > 3 ? undefined : PART.floor(x, y, z));
  // a small gable over the gate, gilded
  for (let i = 0; i <= 8; i++) for (const s of [-1, 1]) {
    const x = s * (8 - i), y = 110 + Math.round(i * 0.8);
    kit.set(x, y, Z + 1, i === 8 ? PART.gold() : PART.trim);
    kit.set(x, y + 1, Z + 1, stairs(LB, s > 0 ? 'w' : 'e'));
  }
  rose(kit, 0, 122, Z, 6);
  // two long cloths, blue with a golden hem
  for (const s of [-1, 1]) for (let y = 112; y <= 126; y++) for (let a = -1; a <= 1; a++) if (!(y === 112 && a)) kit.set(s * 9 + a, y, Z + 1, y === 126 ? 'betternether:cincinnasite_block' : a && y > 113 || y === 113 || y === 112 ? y < 114 ? 'yellow_wool' : 'blue_wool' : (y - 112) % 6 === 4 ? 'yellow_wool' : 'blue_wool');
  // an edge up the gable
  for (let i = -13; i <= 13; i++) {
    const h = 131 + Math.round((13 - Math.abs(i)) * 1.25);
    kit.set(i, h, Z + 1, PART.trim);
    kit.set(i, h + 1, Z + 1, Math.abs(i) === 0 ? PART.gold() : stairs(LB, i < 0 ? 'e' : 'w'));
  }
  kit.window({ x: 0, z: Z, y: 133, dir: 's', wide: 3, high: 5, name: 'gable' });
  kit.finial(0, ridge + 3, Z + 1, 2);
  for (const s of [-1, 1]) {
    const x = s * 16, z = 42;
    kit.tube(x, z, 5, 1, 90, 138, PART.wall);
    for (let y = 88; y < G; y++) kit.disc(x, z, 6, y, PART.foot);
    for (let y = G; y <= 103; y++) kit.tube(x, z, 6, 1, y, y, PART.foot, null);
    for (const y of [G, 108, 116, 124, 132]) kit.disc(x, z, 4, y, PART.floor);
    for (const y of [108, 116, 124]) kit.round(x, z, 5, (a, b, dx, dz, edge) => { if (edge) kit.set(a, y, b, PART.trim); });
    kit.corbels(x, z, 6, 131, LB);
    kit.tube(x, z, 6, 2, 132, 138, PART.main, null);
    kit.round(x, z, 6, (a, b, dx, dz, edge) => { if (edge) { kit.set(a, 132, b, PART.trim); kit.set(a, 138, b, PART.trim); } });
    for (const y of [103, 110, 118, 126]) kit.window({ x, z: z + 5, y, dir: 's', wide: 1, high: 4, deep: 1, name: 'gate towers' });
    kit.window({ x, z: z + 6, y: 133, dir: 's', wide: 3, high: 4, deep: 2, name: 'gate towers' });
    kit.window({ x: x + s * 6, z, y: 133, dir: s > 0 ? 'e' : 'w', wide: 1, high: 4, deep: 2, name: 'gate towers' });
    kit.spire(x, z, 6, 139, 25, { sag: 1.3 });
  }
}

/** The rose: a round window whose panes lie in rings, like the petals of a flower. */
function rose(kit, x, y, z, r) {
  const cells = [];
  for (let j = -r - 1; j <= r + 1; j++) for (let i = -r - 1; i <= r + 1; i++) {
    const d = Math.hypot(i, j), turn = Math.atan2(j, i);
    if (d > r + 1.4) continue;
    if (d > r + 0.45) {
      kit.set(x + i, y + j, z, PART.pale);
      kit.set(x + i, y + j, z + 1, d > r + 0.9 ? 'air' : PART.pale);
      continue;
    }
    const spoke = Math.abs(Math.sin(turn * 4)) < 0.26 && d > 1.6, ring = Math.abs(d - r * 0.55) < 0.5;
    const glass = d < 1.5 ? 'gold' : spoke ? undefined : ring ? 'pale' : d < r * 0.55 ? 'gold' : Math.floor((turn + Math.PI) / (Math.PI / 4)) % 2 ? 'blue' : 'gold';
    kit.set(x + i, y + j, z, glass ? GLASS[glass] : 'betternether:cincinnasite_block');
    kit.set(x + i, y + j, z - 1, glass === 'blue' ? LAMP.blue : glass === 'pale' ? LAMP.pale : LAMP.gold);
    kit.set(x + i, y + j, z - 2, glass ? GLASS[glass] : 'betternether:cincinnasite_block');
    cells.push([x + i, y + j, z]);
  }
  kit.windows.push({ name: 'rose', x, y: y - r, z, dir: 's', wide: 2 * r + 1, high: 2 * r + 1, glass: 'gold', cells });
}

/** The great hall from outside: a high nave between two low aisles, with props that lean on it. */
function hall(kit) {
  const S = 33, N = -2, A = HALL.wall + 1;
  kit.fill(-A, 90, N, A, 118, S, PART.wall);
  kit.clear(-HALL.wall + 1, G + 1, 0, HALL.wall - 1, 116, S);
  kit.fill(-HALL.wall + 1, G, 0, HALL.wall - 1, G, S, PART.floor);
  for (let s = -1; s <= 1; s += 2) {
    kit.fill(s * 9, G, 0, s * 10, 128, S, PART.main);
    for (let z = 4; z <= S - 2; z += 7) {
      kit.arch({ x: s * 9, z: z + 1, y: G + 1, dir: s > 0 ? 'w' : 'e', wide: 5, high: 6, deep: 2 });
      kit.arch({ x: s * 9, z: z + 1, y: G + 9, dir: s > 0 ? 'w' : 'e', wide: 5, high: 6, deep: 2 });
      kit.window({ x: s * A, z: z + 1, y: 103, dir: s > 0 ? 'e' : 'w', wide: 1, high: 4, name: 'hall' });
      kit.window({ x: s * A, z: z + 1, y: 110, dir: s > 0 ? 'e' : 'w', wide: 3, high: 5, name: 'hall' });
      kit.window({ x: s * 10, z: z + 1, y: 121, dir: s > 0 ? 'e' : 'w', wide: 3, high: 6, name: 'hall' });
      // a prop from the ground over the aisle to the nave's wall
      const p = z + 4;
      for (let y = 90; y <= 120; y++) for (let d = 0; d < 3; d++) if (y < 120 - d * 3) kit.set(s * (A + 1 + d), y, p, y > 117 - d * 3 ? PART.trim : PART.main);
      kit.finial(s * (A + 1), 121, p, 1);
      for (let d = 0; d <= 7; d++) for (let j = 0; j < 2; j++) kit.set(s * (A + 1 - d), 118 + Math.round(d * 0.9) + j, p, j ? stairs(LB, s > 0 ? 'w' : 'e') : PART.trim);
    }
    // the aisle's roof leans on the nave
    for (let z = N; z <= S; z++) for (let d = 0; d <= 6; d++) {
      const y = 117 + Math.round(d * 0.55);
      if (Math.abs(((z - 4) % 7) - 4) > 0.5 || z < 4) { kit.roof(s * (A - d), y, z); kit.roof(s * (A - d), y - 1, z); }
    }
    kit.fill(s * 10, G + 8, 0, s * (HALL.wall - 1), G + 8, S, PART.floor);
  }
  kit.clear(-8, 117, 0, 8, 128, S);
  kit.fill(-10, 117, N, 10, 128, N + 1, PART.wall);
  kit.gable(-10, N, 10, S, 129, { axis: 'z', steep: 1.35, over: 1, wall: PART.main });
}

/** The round house behind the door: what the ring stands on. */
function roundHouse(kit) {
  const { x, z, r, top } = ROUND;
  for (let y = 88; y < G; y++) kit.disc(x, z, r + 1, y, PART.foot);
  kit.round(x, z, r, (a, b, dx, dz) => {
    if (b > -3) return;
    const shell = !Kit.within(dx, dz, r - 2);
    for (let y = G; y <= top; y++) kit.set(a, y, b, shell ? PART.wall : [G, 114, 126, 136, top].includes(y) ? PART.floor : 'air');
  });
  for (const y of [114, 126, 136]) kit.round(x, z, r, (a, b, dx, dz) => { if (b < -3 && !Kit.within(dx, dz, r - 1)) kit.set(a, y, b, PART.trim); });
  // ribs up the wall, and a parapet that stands out
  for (let i = 0; i < 16; i++) {
    const t = (i + 0.5) * Math.PI / 8, a = Math.round(x + Math.cos(t) * (r + 1)), b = Math.round(z + Math.sin(t) * (r + 1));
    if (b > -3) { for (let y = 131; y <= top; y++) kit.set(a, y, b, PART.main); continue; }
    for (let y = 92; y <= top; y++) kit.set(a, y, b, PART.main);
  }
  kit.corbels(x, z, r + 2, top - 1, LB);
  kit.round(x, z, r + 2, (a, b, dx, dz) => { if (!Kit.within(dx, dz, r)) kit.set(a, top, b, PART.trim); });
  kit.crown(x, z, r + 2, top + 1, PART.main, LB);
  for (let y = top + 1; y <= top + 6; y++) kit.disc(x, z, r + 1, y, 'air');
  for (const [dir, ys] of [['n', [104, 117, 129, 138]], ['w', [129, 138]], ['e', [129, 138]]]) for (const y of ys) {
    const [a, b] = at(dir, x, z, 0, -r);
    kit.window({ x: a, z: b, y, dir, wide: 3, high: y === 138 ? 5 : 7, name: 'round house' });
  }
  // above the nave's roof the front is free
  for (const s of [-1, 1]) kit.window({ x: s * 9, z: z + 16, y: 138, dir: 's', wide: 1, high: 5, deep: 2, name: 'round house' });
  // two arms from the round house to the towers that hold the ring
  for (const s of [-1, 1]) {
    const [x0, x1] = s < 0 ? [-31, -17] : [17, 32], z0 = -25, z1 = -9;
    kit.fill(x0, 90, z0, x1, 130, z1, PART.wall);
    kit.clear(x0 + 1, G + 1, z0 + 2, x1 - 1, 129, z1 - 2);
    for (const y of [G, 114, 126]) kit.fill(x0 + 1, y, z0 + 2, x1 - 1, y, z1 - 2, PART.floor);
    kit.gable(x0, z0, x1, z1, 131, { axis: 'x', steep: 1.3, over: 1, ends: 'none' });
    for (const cx of [s * 21, s * 27]) {
      for (const dir of ['s', 'n']) for (const y of [117, 104]) kit.window({ x: cx, z: dir === 's' ? z1 : z0, y, dir, wide: 3, high: y === 117 ? 8 : 6, name: 'arms' });
    }
  }
}

/** How thick the ring is at an angle, and where it lies there. */
function ringAt(t) {
  const { x, y, r, in: inner, off, turn } = RING, c = Math.cos(t - turn), s = Math.sin(t - turn);
  // from the outer circle's middle: where the inner circle is met
  const near = off * c + Math.sqrt(Math.max(0, inner * inner - off * off * s * s));
  return { thick: r - near, near, far: r, x, y };
}

/** How many blocks the ring reaches to the front and to the back of its plane. */
const ringDeep = (thick) => Math.round(1.4 + thick * 0.2);

/** The ring itself: pale edges, a dark inlay with gold in it, and broken stones in the gap between its horns. */
function ring(kit) {
  const { x, y, z, r, lower, upper } = RING, low = lower * Math.PI / 180, high = upper * Math.PI / 180;
  for (let j = -r - 2; j <= r + 2; j++) for (let i = -r - 2; i <= r + 2; i++) {
    const d = Math.hypot(i, j), t = Math.atan2(j, i), { near, thick } = ringAt(t);
    if (d < near - 0.3 || d > r + 0.4) continue;
    if (t > low && t < high) continue;
    // the broken ends are ragged
    const end = Math.min(Math.abs(t - low), Math.abs(t - high)) * r;
    if (end < 5 && noise(i + 90, j + 90, 2.5, 70) > end / 5 + 0.15) continue;
    const from = d - near, to = r - d, edge = Math.min(from, to), deep = ringDeep(thick);
    for (let k = -deep; k <= deep; k++) {
      const face = Math.abs(k) === deep;
      if (face && edge < 0.9 && thick > 3) continue; // rounded
      let b = PART.pale;
      const rail = 1.9 + thick * 0.16;
      if (thick > 5 && edge >= rail) {
        if (face) continue; // the inlay lies a block deeper
        if (Math.abs(k) === deep - 1) b = edge < rail + 1 ? PART.band : PART.dark;
      }
      kit.set(x + i, y + j, z + k, b);
    }
  }
  // gilded marks in the inlay, one for each step of the moon's way
  for (let n = 0; n < 15; n++) {
    const t = (84 + n * 17.5) * Math.PI / 180, { near, thick } = ringAt(t);
    if (thick < 5.2) continue;
    const m = (near + r) / 2, deep = ringDeep(thick) - 1;
    for (const k of [-1, 1]) {
      const big = thick > 7 ? 1 : 0;
      for (let b = -big; b <= big; b++) for (let a = -big; a <= big; a++) if (Math.abs(a) + Math.abs(b) <= big) kit.set(Math.round(x + Math.cos(t) * m) + a, Math.round(y + Math.sin(t) * m) + b, z + k * deep, a || b ? 'betternether:cincinnasite_block' : LAMP.pale);
    }
  }
  // the stones that never fell
  for (const [deg, size] of [[63, 2.5], [56, 2.1], [49, 1.7], [42, 1.3], [35, 1], [28, 1.1], [21, 1.4], [14, 1.6], [6, 2], [-3, 2.3], [-12, 2.7]]) {
    const t = deg * Math.PI / 180, m = 36.5 + hash(deg + 90, 3, 71) * 3, a = Math.round(x + Math.cos(t) * m), b = Math.round(y + Math.sin(t) * m), c = z + Math.round((hash(deg + 90, 4, 71) - 0.5) * 5);
    for (let j = -3; j <= 3; j++) for (let i = -3; i <= 3; i++) for (let k = -2; k <= 2; k++) if (Math.hypot(i, j, k * 1.2) + hash(i + deg + 90, j * 7 + k, 72) * 0.9 <= size) kit.set(a + i, b + j, c + k, PART.pale);
  }
}

/**
 * Of what the moon is, from its bright land to the middle of its seas (the author's choice), and the air beside its land and beside its
 * seas. Lamps would burn out to a white grid with a shader pack; this stays smooth. In full light such a pack makes blue ice white too,
 * and in less the snow goes brown: so the land alone has full light, and the seas grow darker towards their middle.
 */
const MOONSTONE = ['snow_block', 'packed_ice', 'blue_ice'], MOONLIGHT = [15, 9].map((n) => `light[level=${n},waterlogged=false]`);
/** The moon's seas as directions from its middle, and how wide each is: in front those of the painted moon, behind them others. */
const DARK = SEAS.flatMap(([a, e, wide]) => { const s = Math.sqrt(1 - a * a - e * e); return [[a, -e, s, wide], [e, a, -s, wide * 1.1]]; });

/** A moon of blocks; the game draws its light round it. */
function moon(kit, { x, y, z, r } = MOON) {
  for (let j = -r - 2; j <= r + 2; j++) for (let k = -r - 2; k <= r + 2; k++) for (let i = -r - 2; i <= r + 2; i++) {
    const d = Math.hypot(i, j, k);
    if (d >= r + 1.5 || d < r - 1.8) continue;
    let sea = 0;
    for (const [a, b, c, wide] of DARK) sea = Math.max(sea, 1 - Math.hypot(i / d - a, j / d - b, k / d - c) / wide);
    if (d > r + 0.3) { kit.set(x + i, y + j, z + k, MOONLIGHT[sea * 2.2 > 0.3 ? 1 : 0]); continue; }
    const soft = sea * 2.2 + (hash3(x + i, y + j, z + k, 73) - 0.5) * 0.5;
    kit.set(x + i, y + j, z + k, MOONSTONE[soft > 0.95 ? 2 : soft > 0.3 ? 1 : 0]);
  }
}

/** The tall tower on the left: it holds the ring and, high up, one end of the bridge to the keep. */
function tallTower(kit) {
  const { x, z, r, top } = TALL, last = 214;
  for (let y = 88; y < G; y++) kit.disc(x, z, r + 2, y, PART.foot);
  kit.tube(x, z, r + 1, 3, G, 150, PART.wall);
  kit.tube(x, z, r, 2, 151, top, PART.main);
  kit.round(x, z, r + 1, (a, b, dx, dz) => { if (!Kit.within(dx, dz, r)) kit.set(a, 151, b, slab(LB)); });
  for (const y of [G, 114, 126, 138, 150, 161, 171, 182, 193, 204, last]) {
    kit.disc(x, z, r - 2, y, PART.floor);
    kit.round(x, z, y < 150 ? r + 1 : r, (a, b, dx, dz, edge) => { if (edge && y > G) kit.set(a, y, b, PART.trim); });
  }
  kit.corbels(x, z, r + 1, last - 1, LB);
  kit.corbels(x, z, r + 2, last, LB);
  kit.tube(x, z, r + 2, 2, last + 1, top + 2, PART.main, null);
  kit.round(x, z, r + 2, (a, b, dx, dz, edge) => { if (edge) { kit.set(a, last + 1, b, PART.trim); kit.set(a, top + 2, b, PART.trim); } });
  kit.disc(x, z, r, top + 2, PART.floor);
  let n = 0;
  for (const y of [133, 145, 156, 166, 176, 187, 198, 207]) {
    const out = y < 150 ? r + 1 : r;
    kit.window({ x: x + [0, 3, 0, -3][n++ % 4], z: z + out - (n % 2 ? 0 : y < 150 ? 1 : 1), y, dir: 's', wide: 1, high: 4, name: 'tall tower' });
    kit.window({ x: x - out, z, y: y + 2, dir: 'w', wide: 1, high: 4, name: 'tall tower' });
  }
  for (const dir of ['s', 'w', 'n', 'e']) {
    const [a, b] = at(dir, x, z, 0, -r - 2);
    kit.window({ x: a, z: b, y: last + 4, dir, wide: 3, high: 6, deep: 2, name: 'tall tower' });
    for (const o of [-4, 4]) {
      const [c, d] = at(dir, x, z, o, -r - 1);
      kit.window({ x: c, z: d, y: last + 5, dir, wide: 1, high: 4, deep: 2, name: 'tall tower' });
    }
  }
  kit.spire(x, z, r + 2, top + 3, 30, { sag: 1.35 });
  // its stair turret on the outer side
  const tx = x - 9, tz = z + 3;
  for (let y = 88; y < G; y++) kit.disc(tx, tz, 4, y, PART.foot);
  kit.tube(tx, tz, 3, 1, G, 194, PART.wall);
  kit.corbels(tx, tz, 4, 187, LB);
  kit.tube(tx, tz, 4, 1, 188, 194, PART.main, null);
  for (let y = 108; y < 180; y += 14) kit.window({ x: tx, z: tz + 3, y, dir: 's', wide: 1, high: 3, deep: 1, frame: null, name: 'tall tower' });
  kit.window({ x: tx, z: tz + 4, y: 189, dir: 's', wide: 1, high: 4, deep: 2, frame: null, name: 'tall tower' });
  kit.spire(tx, tz, 4, 195, 17, { sag: 1.2 });
}

/** The keep on top of the ring, a small castle of its own. */
function keep(kit) {
  const { x0, x1, z0, z1, floor, top } = KEEP, mx = (x0 + x1) / 2, mz = (z0 + z1) / 2;
  // what carries it: steps of stone that grow out of the ring
  for (let i = 0; i < 9; i++) kit.fill(x0 + Math.round(i * 1.0), floor - 1 - i, z0 + Math.round(i * 0.6), x1 - Math.round(i * 0.9), floor - 1 - i, z1 - Math.round(i * 0.6), i % 3 === 0 ? PART.trim : PART.main);
  kit.fill(x0, floor, z0, x1, top, z1, PART.main);
  kit.clear(x0 + 2, floor + 1, z0 + 2, x1 - 2, top - 1, z1 - 2);
  kit.fill(x0 + 2, floor + 8, z0 + 2, x1 - 2, floor + 8, z1 - 2, PART.floor);
  kit.fill(x0 + 2, floor, z0 + 2, x1 - 2, floor, z1 - 2, PART.floor);
  for (const y of [floor, floor + 8]) for (let x = x0; x <= x1; x++) for (let z = z0; z <= z1; z++) if (x === x0 || x === x1 || z === z0 || z === z1) kit.set(x, y, z, PART.trim);
  for (const x of [mx - 5, mx, mx + 5]) {
    kit.window({ x, z: z1, y: floor + 2, dir: 's', wide: x === mx ? 3 : 1, high: 5, name: 'keep' });
    kit.window({ x, z: z1, y: floor + 10, dir: 's', wide: x === mx ? 3 : 1, high: 4, name: 'keep' });
    kit.window({ x, z: z0, y: floor + 2, dir: 'n', wide: 1, high: 5, name: 'keep' });
  }
  kit.window({ x: x1, z: mz, y: floor + 2, dir: 'e', wide: 3, high: 5, name: 'keep' });
  kit.gable(x0 + 2, z0, x1 - 2, z1, top + 1, { axis: 'z', steep: 1.45, over: 1, wall: PART.main });
  kit.window({ x: mx, z: z1, y: top + 2, dir: 's', wide: 3, high: 4, name: 'keep' });
  for (const [cx, cz, h] of [[x0, z1, 242], [x1, z1, 239], [x0, z0, 239], [x1, z0, 242]]) {
    kit.flare(cx, cz, 0.5, 2.6, floor - 5, floor, PART.main);
    kit.tube(cx, cz, 2.6, 1, floor + 1, h, PART.main);
    kit.round(cx, cz, 3.4, (a, b, dx, dz) => { if (!Kit.within(dx, dz, 2.6)) kit.set(a, h, b, stairs(LB, Math.abs(dx) > Math.abs(dz) ? dx > 0 ? 'w' : 'e' : dz > 0 ? 'n' : 's', true)); });
    if (cz === z1) for (const y of [floor + 5, h - 5]) kit.window({ x: cx, z: cz + 3, y, dir: 's', wide: 1, high: 3, deep: 1, frame: null, name: 'keep' });
    kit.spire(cx, cz, 2.6, h + 1, h === 242 ? 16 : 13, { sag: 1.15 });
  }
  // the bridge to the tall tower
  for (let x = TALL.x + 8; x < x0; x++) {
    const k = (x - TALL.x - 8) / (x0 - TALL.x - 8), low = Math.round(5 * Math.abs(2 * k - 1) ** 2);
    for (let z = mz - 2; z <= mz + 2; z++) for (let y = floor - 1 - low; y <= floor; y++) kit.set(x, y, z, y === floor ? PART.floor : PART.main);
    for (const z of [mz - 2, mz + 2]) kit.set(x, floor + 1, z, post('createdeco:long_blue_bricks', 'ew', x % 4 === 0));
  }
}

/** The shorter tower on the right: its crown has fallen, and a tree has taken its place. */
function wildTower(kit) {
  const { x, z, r, top } = WILD;
  for (let y = 88; y < G; y++) kit.disc(x, z, r + 2, y, PART.foot);
  kit.tube(x, z, r + 1, 3, G, 138, PART.wall);
  kit.tube(x, z, r, 2, 139, top - 6, PART.wall);
  kit.round(x, z, r + 1, (a, b, dx, dz) => { if (!Kit.within(dx, dz, r)) kit.set(a, 139, b, slab(LB)); });
  for (const y of [G, 114, 126, 138, 149, 160, top - 7]) {
    kit.disc(x, z, r - 2, y, PART.floor);
    kit.round(x, z, y < 139 ? r + 1 : r, (a, b, dx, dz, edge) => { if (edge && y > G && noise(a + 90, b + y, 3, 74) > 0.3) kit.set(a, y, b, PART.trim); });
  }
  kit.round(x, z, r, (a, b, dx, dz) => {
    if (Kit.within(dx, dz, r - 2)) return;
    const h = top - 6 + Math.round(9 * clamp(noise(Math.atan2(dz, dx) * 4 + 60, 7, 3, 75) * 1.5 - 0.35));
    for (let y = top - 6; y <= h; y++) kit.set(a, y, b, PART.wall);
  });
  let n = 0;
  for (const y of [132, 143, 154, 164]) {
    const out = y < 139 ? r + 1 : r;
    kit.window({ x: x + [1, -2, 2, 0][n++ % 4], z: z + Math.floor(out), y, dir: 's', wide: 1, high: 4, name: 'wild tower' });
    kit.window({ x: x + Math.floor(out), z, y, dir: 'e', wide: 1, high: 4, name: 'wild tower' });
  }
}

/** The small turret that hangs in the air, with nothing but vines to hold it. */
function turret(kit) {
  const { x, z, r, floor, top } = TURRET;
  for (let i = 0; i < 11; i++) kit.disc(x, z, Math.max(0.3, r * Math.pow(1 - i / 11, 0.8)), floor - 1 - i, i < 2 ? PART.trim : i < 6 ? PART.main : PART.rock);
  kit.tube(x, z, r, 1, floor, top, PART.main);
  kit.disc(x, z, r - 1, floor, PART.floor);
  kit.corbels(x, z, r + 1, top - 1, LB);
  kit.round(x, z, r + 1, (a, b, dx, dz) => { if (!Kit.within(dx, dz, r - 1)) kit.set(a, top, b, PART.trim); });
  for (const dir of ['s', 'n', 'e']) {
    const [a, b] = at(dir, x, z, 0, -Math.floor(r + 0.35));
    kit.window({ x: a, z: b, y: floor + 4, dir, wide: 3, high: 5, deep: 1, name: 'turret' });
  }
  kit.spire(x, z, r + 1, top + 1, 19, { sag: 1.3 });
}

/** A house with a gabled roof in one of the courts. */
function house(kit, { x0, z0, x1, z1, high = 15, axis = 'z', steep = 1.6, floors = [G, 108], name, looks = {}, rows = [103, 110] }) {
  const top = G + high;
  kit.fill(x0, 92, z0, x1, top, z1, PART.wall);
  kit.clear(x0 + 2, G + 1, z0 + 2, x1 - 2, top, z1 - 2);
  for (const y of floors) kit.fill(x0 + 2, y, z0 + 2, x1 - 2, y, z1 - 2, PART.floor);
  for (let x = x0; x <= x1; x++) for (let z = z0; z <= z1; z++) if (x === x0 || x === x1 || z === z0 || z === z1) for (const y of [108, top]) if (y <= top) kit.set(x, y, z, PART.trim);
  const ridge = kit.gable(x0, z0, x1, z1, top + 1, { axis, steep, over: 1, wall: PART.main });
  const mx = (x0 + x1) / 2, mz = (z0 + z1) / 2, half = (axis === 'z' ? x1 - x0 : z1 - z0) / 2;
  for (const [dir, list] of Object.entries(looks)) for (const a of list) for (const y of rows) {
    const [x, z] = dir === 's' ? [a, z1] : dir === 'n' ? [a, z0] : dir === 'e' ? [x1, a] : [x0, a];
    kit.window({ x, z, y, dir, wide: y > 106 ? 3 : 1, high: y > 106 ? 4 : 3, name });
  }
  const big = { wide: half > 7 ? 5 : 3, high: half > 7 ? 7 : 5, y: top + 3, name };
  if (axis === 'z') for (const dir of ['s', 'n']) kit.window({ x: Math.round(mx), z: dir === 's' ? z1 : z0, dir, ...big });
  else for (const dir of ['e', 'w']) kit.window({ x: dir === 'e' ? x1 : x0, z: Math.round(mz), dir, ...big });
  return ridge;
}

function houses(kit) {
  // west: the house of books, with a small tower; east: the chapel with its bell turret, and behind it the glass house
  house(kit, { x0: -54, z0: -6, x1: -36, z1: 24, high: 18, name: 'house of books', looks: { e: [0, 9, 18] } });
  house(kit, { x0: 35, z0: 2, x1: 51, z1: 26, high: 20, steep: 1.7, name: 'chapel', looks: { w: [8, 14, 20] } });
  const bell = { x: 43, z: 12 };
  kit.tube(bell.x, bell.z, 2.6, 1, 136, 149, PART.main, null);
  kit.round(bell.x, bell.z, 3.5, (x, z, dx, dz) => { if (!Kit.within(dx, dz, 2.6)) kit.set(x, 149, z, stairs(LB, Math.abs(dx) > Math.abs(dz) ? dx > 0 ? 'w' : 'e' : dz > 0 ? 'n' : 's', true)); });
  kit.window({ x: bell.x, z: bell.z + 3, y: 142, dir: 's', wide: 1, high: 5, deep: 1, frame: null, name: 'chapel' });
  kit.spire(bell.x, bell.z, 2.6, 150, 15, { sag: 1.15 });
  house(kit, { x0: -34, z0: -74, x1: 34, z1: -60, high: 18, axis: 'x', name: 'long house', looks: { s: [-24, -12, 0, 12, 24], n: [-24, -12, 0, 12, 24] } });
}

function castle(kit) {
  overgrown((x, y, z) => clamp((x - 20) / 60) * 0.5 + (Math.abs(x - WILD.x) < 9 && Math.abs(z - WILD.z) < 9 ? 0.45 : 0) + (z < -40 ? 0.15 : 0));
  const { x: X, front, back, outer } = WALL;
  // the courts are level
  for (let z = back; z <= outer; z++) for (let x = -X; x <= X; x++) {
    kit.g.fill(x, G + 1, z, x, 130, z, 'air');
    kit.set(x, G, z, 'grass_block[snowy=false]');
    for (let y = 92; y < G; y++) if (kit.g.empty(x, y, z)) kit.set(x, y, z, PART.foot);
  }
  curtain(kit, { dir: 's', line: outer, from: -56, to: -18, name: 'front' });
  curtain(kit, { dir: 's', line: outer, from: 18, to: 56, name: 'front' });
  curtain(kit, { dir: 'n', line: back - 3, from: -56, to: 56, name: 'back' });
  curtain(kit, { dir: 'w', line: -X - 3, from: back + 6, to: front - 6, name: 'west' });
  curtain(kit, { dir: 'e', line: X + 3, from: back + 6, to: front - 6, name: 'east' });
  houses(kit);
  hall(kit);
  roundHouse(kit);
  gatehouse(kit);
  roundTower(kit, { x: -X, z: front, looks: ['s', 'w', 'e'], top: 140, floors: [108, 116, 124, 132], spire: 32, turret: { dx: -9, dz: 5, high: 148, spire: 17, looks: ['s', 'w'] }, name: 'southwest tower' });
  roundTower(kit, { x: X, z: front, looks: ['s', 'e', 'w'], top: 132, floors: [108, 116, 124], spire: 27, turret: { dx: 9, dz: 4, high: 137, spire: 14, looks: ['s', 'e'] }, name: 'southeast tower' });
  roundTower(kit, { x: -X, z: back, looks: ['n', 'w', 's'], top: 148, floors: [108, 116, 124, 132, 140], spire: 30, turret: { dx: -9, dz: -4, high: 155, spire: 15, looks: ['n', 'w', 's'] }, name: 'northwest tower' });
  roundTower(kit, { x: X, z: back, looks: ['n', 'e', 's'], top: 140, floors: [108, 116, 124, 132], spire: 28, turret: { dx: 9, dz: -4, high: 147, spire: 14, looks: ['n', 'e', 's'] }, name: 'northeast tower' });
  for (const s of [-1, 1]) roundTower(kit, { x: s * (X + 1), z: -18, r: 8, top: 130, floors: [108, 116, 124], spire: 18, looks: [s < 0 ? 'w' : 'e', 's'], wide: 1, name: 'side towers' });
  tallTower(kit);
  wildTower(kit);
  ring(kit);
  keep(kit);
  moon(kit);
  turret(kit);
}

module.exports = { castle, moon, G, WALL, GATE, HALL, ROUND, RING, MOON, TALL, WILD, KEEP, TURRET, ringAt, SHAPES };
