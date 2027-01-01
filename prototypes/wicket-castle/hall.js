// The hall under the keep: a high nave, overgrown, with the door in its north wall and the gate at its south end. The door and the
// place where the player arrives are Wicket's (`Doorway.CASTLE`, `Room`): the sill's middle at 0.5, 101, -0.5, the player at z 4.5.
'use strict';
const { hash, noise } = require('./grid.js');
const { masonry, GROUND, arch } = require('./castle.js');

const SIDE = 10; // the hall's inner half width
const BACK = -11, FRONT = 10, PORCH = 20; // the nave from north to south, and where the gate's leaves begin
const LOFT = GROUND + 11; // the floor over the door
const TOP = 147;

/** The vault: how high its underside is, so far from the middle. */
const vault = (x) => TOP - Math.round((Math.abs(x) / (SIDE + 0.5)) ** 1.8 * 15);
const stairs = (kind, facing, half = 'bottom') => `${kind}_stairs[facing=${facing},half=${half},shape=straight,waterlogged=false]`;
const lantern = (hanging) => `lantern[hanging=${hanging},waterlogged=false]`;
const CHAIN = 'chain[axis=y,waterlogged=false]';
const leaf = (kind) => `${kind}_leaves[distance=1,persistent=true,waterlogged=false]`;

function build(g) {
  shell(g);
  floor(g);
  for (const z of [5, FRONT + 1]) for (const s of [-1, 1]) pier(g, s, z);
  windows(g);
  doorWall(g);
  porch(g);
  loft(g);
  lamps(g);
  corners(g);
  green(g);
}

function shell(g) {
  for (let x = -SIDE; x <= SIDE; x++) {
    const v = vault(x);
    g.fill(x, GROUND + 1, BACK, x, v, FRONT, 'air');
    for (let z = BACK; z <= FRONT; z++) {
      const rib = z === -5 || z === 0 || z === 5 || z === FRONT;
      for (let y = v + 1; y <= v + 3; y++) g.set(x, y, z, rib || x === 0 ? 'polished_andesite' : hash(x * 7, z, 201) < 0.2 ? 'light_blue_terracotta' : 'blue_terracotta');
      // the ribs stand out below it
      if (rib && v > 128) g.set(x, v, z, 'polished_andesite');
      if (rib && x !== 0) g.set(x, v - 1, z, stairs('polished_andesite', x < 0 ? 'west' : 'east', 'top'));
      // stars in the vault
      if (!rib && Math.abs(x) < 8 && hash(x, z, 202) < 0.12) g.set(x, v, z, 'end_rod[facing=down]');
    }
  }
}

function floor(g) {
  for (let z = -2; z < 24; z++) {
    const half = z > FRONT + 3 ? 9 : z > FRONT ? 6 : SIDE;
    for (let x = -half; x <= half; x++) {
      const way = Math.abs(x);
      let b;
      const lit = way === 0 && z > 0 && z % 4 === 2;
      if (lit) b = 'magenta_stained_glass';
      else if (way < 2 && z > 0) b = 'purple_wool';
      else if (way === 2 && z > 0) b = 'polished_blackstone';
      else {
        const worn = noise(x, z, 5, 203) * 0.6 + (way / half) * 0.55 + (hash(x, z, 204) - 0.5) * 0.3;
        b = worn > 0.86 ? 'moss_block' : worn > 0.74 ? 'mossy_cobblestone' : (x + z & 1) === 0 ? 'polished_deepslate' : 'deepslate_tiles';
      }
      g.set(x, GROUND, z, b);
      // small lights sunk into the way, from the gate to the door
      g.set(x, GROUND - 1, z, lit ? 'pearlescent_froglight[axis=y]' : 'deepslate');
    }
  }
}

/** A bundle of shafts from the floor to the vault. */
function pier(g, s, z) {
  const a = 8 * s, b = 9 * s;
  for (let y = GROUND + 1; y <= vault(9) + 1; y++) {
    const ring = y === GROUND + 1 || y === GROUND + 14 || y === GROUND + 26;
    for (const x of [a, b, 10 * s]) for (const k of [z, z + 1]) g.set(x, y, Math.min(k, FRONT + 1), ring ? 'polished_diorite' : x === a ? 'polished_andesite' : masonry(x, y, k, 0.5));
    if (ring && y > GROUND + 1) g.set(7 * s, y, z, stairs('polished_andesite', s > 0 ? 'east' : 'west', 'top'));
  }
}

/** Tall windows in the side walls, lit from inside the wall, so that they shine into the hall and out into the night. */
function windows(g) {
  for (const s of [-1, 1]) {
    for (const z of [-3, 2, 8]) {
      for (let y = GROUND + 13; y <= GROUND + 28; y++) {
        for (let k = -1; k <= 1; k++) {
          const end = y === GROUND + 28;
          if (end && k !== 0) continue;
          const row = y - GROUND - 13, colour = k === 0 ? row % 5 === 2 ? 'white' : 'light_blue' : (row + k) % 6 < 2 ? 'magenta' : row % 4 === 3 ? 'cyan' : 'purple';
          const lamp = (row + k) % 3 === 0 ? 'pearlescent_froglight[axis=x]' : row % 2 ? 'sea_lantern' : 'pearlescent_froglight[axis=x]';
          g.set((SIDE + 1) * s, y, z + k, colour + '_stained_glass');
          g.set((SIDE + 2) * s, y, z + k, lamp);
          for (let x = SIDE + 3; x < SIDE + 6; x++) if (!g.empty(x * s, y, z + k)) g.set(x * s, y, z + k, g.empty((x + 1) * s, y, z + k) ? colour + '_stained_glass' : lamp);
        }
      }
      for (let y = GROUND + 12; y <= GROUND + 28; y++) for (const k of [-2, 2]) g.set((SIDE + 1) * s, y, z + k, 'polished_andesite');
      for (let k = -1; k <= 1; k++) g.set((SIDE + 1) * s, GROUND + 12, z + k, 'polished_diorite');
    }
  }
}

/** The wall with the door: flat and free for six blocks to each side and seven up, since the orbs and their wheels hang there. */
function doorWall(g) {
  g.fill(-SIDE, GROUND + 1, BACK, SIDE, LOFT, -2, 'stone');
  g.fill(-SIDE, GROUND + 1, -1, SIDE, LOFT, -1, (x, y, z) => {
    const row = y - GROUND;
    if (row === 9) return 'polished_andesite';
    if (row === 10) return (x & 1) === 0 ? 'chiseled_stone_bricks' : 'stone_bricks';
    return masonry(x, y, z, 0.42 - 0.012 * Math.abs(x));
  });
  // the stones round the door, as Wicket's `Frame` has set them until now
  const y = GROUND + 1;
  g.fill(-2, y, -1, 2, y + 4, -1, 'polished_deepslate');
  g.fill(-1, y, -1, 1, y + 3, -1, 'air');
  g.fill(-2, y - 1, -2, 2, y + 4, -2, 'stone_bricks');
  g.fill(-1, y, -2, 1, y + 3, -2, 'black_concrete');
  g.fill(-1, y - 1, -1, 1, y - 1, -1, 'deepslate_tiles');
  g.set(-1, y + 3, -1, stairs('polished_deepslate', 'west', 'top'));
  g.set(1, y + 3, -1, stairs('polished_deepslate', 'east', 'top'));
}

/** From the nave to the gate: an arch through the keep's wall, and the vaulted space inside the gatehouse. */
function porch(g) {
  for (let z = FRONT + 1; z <= FRONT + 5; z++) {
    for (let y = GROUND + 1; y < GROUND + 20; y++) {
      for (let x = -9; x <= 9; x++) {
        const d = arch(x, y - 4, 6.5), e = arch(x, y - 4, 7.7);
        if (d <= 0) g.set(x, y, z, 'air');
        else if (e <= 0 && (z === FRONT + 1 || z === FRONT + 5)) g.set(x, y, z, 'polished_andesite');
      }
    }
  }
  for (let z = FRONT + 5; z < PORCH; z++) {
    for (let x = -9; x <= 9; x++) {
      const top = GROUND + 20 - Math.round((Math.abs(x) / 9.5) ** 2 * 6);
      g.fill(x, GROUND + 1, z, x, top, z, 'air');
      for (let y = top + 1; y <= GROUND + 22; y++) g.set(x, y, z, z % 3 === 0 ? 'polished_andesite' : 'blue_terracotta');
    }
  }
}

/** Over the door: a loft with an old tree in it. Its roots come down the wall on both sides, its berries hang over the hall. */
function loft(g) {
  const y = LOFT;
  g.fill(-SIDE, y, BACK, SIDE, y, -1, (x, j, z) => z === -1 ? 'polished_andesite' : hash(x, z, 211) < 0.6 ? 'moss_block' : 'rooted_dirt');
  for (let x = -SIDE; x <= SIDE; x++) if (Math.abs(x) > 3) g.set(x, y + 1, -1, `polished_blackstone_brick_wall[up=${x % 3 === 0},north=none,south=none,east=low,west=low,waterlogged=false]`);
  // the trunk leans a little and parts into boughs
  const bough = (from, to, thick) => {
    const n = Math.ceil(Math.hypot(to[0] - from[0], to[1] - from[1], to[2] - from[2]) * 2);
    for (let i = 0; i <= n; i++) {
      const p = from.map((v, a) => v + (to[a] - v) * i / n + (i > 0 && i < n ? 0.7 * Math.sin(i * 0.5 + a) : 0)), r = thick * (1 - 0.55 * i / n);
      for (let a = -2; a <= 2; a++) for (let b = -2; b <= 2; b++) for (let c = -2; c <= 2; c++) if (Math.hypot(a, b, c) <= r) g.set(Math.round(p[0]) + a, Math.round(p[1]) + b, Math.round(p[2]) + c, 'dark_oak_wood[axis=y]');
    }
  };
  bough([0, y, -7], [1, y + 10, -6], 2);
  const ends = [[-6, y + 16, -7], [6, y + 17, -6], [1, y + 21, -5], [-2, y + 15, -2], [4, y + 14, -2]];
  for (const e of ends) bough([1, y + 9, -6], e, 1.5);
  for (const [i, e] of ends.entries()) {
    const r = 4.6 + (i === 2 ? 1 : 0);
    for (let a = -7; a <= 7; a++) for (let b = -4; b <= 4; b++) for (let c = -7; c <= 7; c++) {
      if (Math.hypot(a, b * 1.6, c) > r + (hash(e[0] + a * 9 + c, e[1] + b, 212) - 0.5) * 2.2) continue;
      const X = e[0] + a, Y = e[1] + b, Z = e[2] + c;
      if (Math.abs(X) > SIDE || Z < BACK || Z > 3 || !g.empty(X, Y, Z)) continue;
      const h = hash(X * 31 + Z, Y, 213);
      g.set(X, Y, Z, h < 0.02 ? 'shroomlight' : leaf(h < 0.16 ? 'flowering_azalea' : 'cherry'));
    }
  }
  // what hangs from it
  for (let x = -SIDE; x <= SIDE; x++) {
    for (let z = BACK; z <= 3; z++) {
      if (hash(x, z, 214) > 0.2) continue;
      let top = y + 26;
      while (top > y + 6 && !(g.empty(x, top, z) && /leaves/.test(g.get(x, top + 1, z)))) top--;
      hang(g, x, top, z, 2 + Math.floor(9 * hash(x, z, 215)), y + 5);
    }
  }
  // roots down the wall, left and right of what must stay free
  for (const [x0, long, drift] of [[-9, 11, 0.12], [-7, 9, -0.1], [7, 9, 0.1], [9, 11, -0.08], [8, 6, 0.15], [-8, 6, 0]]) {
    for (let i = 0; i < long; i++) {
      const x = Math.max(-SIDE, Math.min(SIDE, x0 + Math.round(drift * i + 0.6 * Math.sin(i * 0.9 + x0))));
      if (Math.abs(x) < 7) continue;
      g.set(x, y - i, 0, 'dark_oak_wood[axis=y]');
      if (hash(x, i, 216) < 0.4) g.set(x + (x > 0 ? 1 : -1), y - i, 0, leaf('azalea'));
    }
  }
  for (let x = -SIDE; x <= SIDE; x++) if (hash(x, 1, 217) < 0.75) g.set(x, y, 0, x & 1 ? leaf('flowering_azalea') : leaf('azalea'));
}

/** A string of glowing berries. */
function hang(g, x, top, z, long, least) {
  if (!g.empty(x, top, z)) return;
  let n = 0;
  while (n < long && g.empty(x, top - n, z) && top - n > least) n++;
  for (let i = 0; i < n; i++) {
    const lit = hash(x + i * 5, z, 218) < 0.45;
    g.set(x, top - i, z, i === n - 1 ? `cave_vines[age=25,berries=${lit}]` : `cave_vines_plant[berries=${lit}]`);
  }
}

/** Lanterns at many heights on long chains out of the dark, and one on each pier a little over the head. */
function lamps(g) {
  const places = [[-4, 3, 9], [5, 2, 8], [-6, 8, 13], [4, 8, 10], [-2, 6, 15], [2, 9, 19], [6, 4, 17], [-5, 1, 21], [0, 3, 24], [-3, 9, 26], [3, 1, 29], [7, 9, 24], [-7, 3, 31]];
  for (const [x, z, up] of places) {
    const y = GROUND + up;
    let top = y + 1;
    while (top < TOP && g.empty(x, top, z)) top++;
    g.fill(x, y + 1, z, x, top - 1, z, CHAIN);
    g.set(x, y, z, lantern(true));
  }
  for (const [x, z, up] of [[-3, 17, 15], [3, 18, 16], [0, 16, 14], [-6, 18, 15], [6, 16, 15]]) {
    const top = GROUND + 20 - Math.round((Math.abs(x) / 9.5) ** 2 * 6);
    g.fill(x, GROUND + up + 1, z, x, top, z, CHAIN);
    g.set(x, GROUND + up, z, lantern(true));
  }
  for (const s of [-1, 1]) {
    g.set(7 * s, GROUND + 6, 5, stairs('polished_blackstone', s > 0 ? 'east' : 'west', 'top'));
    g.set(7 * s, GROUND + 5, 5, lantern(true));
    // the wall with the door is the first that is seen, and nothing may hang before it: a light without a lamp, over the orbs
    g.set(3 * s, GROUND + 6, 1, 'light[level=14,waterlogged=false]');
    g.set(9 * s, GROUND + 7, 15, stairs('polished_blackstone', s > 0 ? 'east' : 'west', 'top'));
    g.set(9 * s, GROUND + 6, 15, lantern(true));
  }
}

/** Two places kept free for things to come: one at the left with books behind it, one at the right. */
function corners(g) {
  for (const s of [-1, 1]) {
    g.fill(SIDE * s, GROUND + 1, 1, SIDE * s, GROUND + 5, 4, (x, y) => y === GROUND + 5 ? 'dark_oak_slab[type=bottom,waterlogged=false]' : 'bookshelf');
    g.fill(7 * s, GROUND + 1, 1, 9 * s, GROUND + 6, 4, 'air');
    g.fill(7 * s, GROUND, 1, 9 * s, GROUND, 4, 'dark_oak_planks');
  }
}

function green(g) {
  // the gate's leaves turn over the floor of the porch
  for (let z = 0; z < 14; z++) {
    for (let x = -SIDE; x <= SIDE; x++) {
      const y = GROUND + 1, h = hash(x, z, 221);
      if (g.get(x, GROUND, z) !== 'minecraft:moss_block' || !g.empty(x, y, z)) continue;
      if (h < 0.4) g.set(x, y, z, 'moss_carpet');
      else if (h < 0.55) g.set(x, y, z, 'fern');
      else if (h < 0.66) g.set(x, y, z, 'flowering_azalea');
      else if (h < 0.75) g.set(x, y, z, 'allium');
    }
  }
  // lichen and vines on the side walls and the piers
  for (const s of [-1, 1]) {
    for (let z = 0; z <= FRONT; z++) {
      for (let y = GROUND + 1; y < GROUND + 40; y++) {
        const h = hash(z * 3 + s, y, 222), grow = noise(z + 40 * s, y, 7, 223);
        if (grow < 0.52 || h > 0.7) continue;
        let x = 6 * s;
        while (Math.abs(x) <= SIDE && g.empty(x, y, z)) x += s;
        if (Math.abs(x) > SIDE + 1 || Math.abs(x) < 8 || /glass|book|lantern|stairs|slab|vine|lichen/.test(g.get(x, y, z))) continue;
        const side = s > 0 ? 'east' : 'west', faces = (d) => ['north', 'south', 'east', 'west', 'up'].map((n) => `${n}=${n === d}`).join(',');
        g.set(x - s, y, z, h < 0.12 ? `glow_lichen[${faces(side)},down=false,waterlogged=false]` : `vine[${faces(side)}]`);
      }
    }
  }
}

module.exports = { build };
