// Paints the picture of the loading screen. The blocks say only what lies behind each painted pixel (a wall, a roof, a leaf, a window)
// and how it is turned; light, colour, sky, clouds and everything that moves are painted here. So the picture is a drawing of its own,
// and yet every edge in it lies where the real castle has it.
//
// It makes sheets, and `play.js` shows them: the castle under a dark moon, under a full one and with all its windows lit, a map of when
// each pixel wakes, the sky, and three strips of clouds.
//   node prototypes/wicket-island-castle/paint.js [--to local/temp/picture]
'use strict';
const fs = require('fs');
const path = require('path');
const { Grid, LOW, WIDE, FLOOR, HIGH, noise, hash, clamp, smooth, mix, parse } = require('./grid.js');
const { Models } = require('./models.js');
const { Drawer } = require('./draw.js');
const { ASSETS } = require('./swatches.js');
const { EYE, FOCAL, painted } = require('./eye.js');
const { GATE } = require('./castle.js');
const { OUT } = require('./kit.js');
const { painted: gateAt } = require('./gate.js');
const { writePng } = require('../../tools/png-rgba.js');

const W = 880, H = 480; // wide enough for the widest screens, and high enough for the tallest; the level line is its middle
const WORDS = 0.885; // where the words begin, as a part of the height of the window: on the clouds, under the falls
const FINE = 3; // looks to a pixel's side
const hex = (s) => [1, 3, 5].map((i) => parseInt(s.slice(i, i + 2), 16));
const ramp = (...list) => list.map(hex);

const RAMPS = {
  stone: ramp('#0a0f26', '#111938', '#1a254d', '#283663', '#3b4c7d', '#566899', '#7b8eba', '#a8b8da'),
  foot: ramp('#080c1f', '#0d132d', '#141d40', '#1e2a54', '#2d3c6a', '#435485', '#6274a3', '#8b9cc4'),
  pale: ramp('#131b3d', '#212d5a', '#374779', '#566a9d', '#8195c2', '#adbee0', '#d3dff4', '#f2f6ff'),
  roof: ramp('#050819', '#080e29', '#0c163c', '#122153', '#1a306d', '#274689', '#3f66ac', '#6c94d0'),
  rock: ramp('#0a1026', '#111938', '#1b264c', '#293762', '#3b4b79', '#536593', '#7486b1', '#9fb0d4'),
  green: ramp('#04101a', '#071a26', '#0c2933', '#133c40', '#1f544d', '#33725c', '#55966f', '#86bd8b'),
  moon: ramp('#111b42', '#1a2c62', '#27458c', '#3b66b4', '#5c8dd6', '#8ab6f0', '#bddafc', '#eaf4ff'),
  violet: ramp('#120d32', '#1e174e', '#312672', '#4a3b98', '#6c58be', '#957fdd', '#c0aff3', '#e6dcff'),
  grass: ramp('#06141d', '#0a202a', '#103136', '#184542', '#265e52', '#3c7c62', '#619f78', '#94c592'),
  dirt: ramp('#0a0c1c', '#12142a', '#1c1d38', '#292a48', '#3a3a58', '#50506c', '#6c6c86', '#8f8fa6'),
  gold: ramp('#1d1726', '#35252c', '#5a3c2e', '#8a5c30', '#bd8536', '#e4ae48', '#ffd772', '#fff3bd'),
  water: ramp('#101c44', '#1b3068', '#2b4d94', '#4573be', '#6d9fe0', '#a0c8f6', '#d2e8ff', '#f6fcff'),
  wood: ramp('#0b0a18', '#151224', '#211b30', '#30273d', '#43374b', '#5c4d5c', '#7c6b72', '#a08e8c'),
  cloth: ramp('#0a1236', '#0f1c55', '#162a7c', '#2140a8', '#3460d0', '#5a88ec', '#8fb4fb', '#c8dcff'),
  cloud: ramp('#0b1334', '#111d49', '#1a2c62', '#284180', '#3c5b9f', '#587bbd', '#80a2d8', '#b2cdf0', '#e0edff'),
};
const SKY = [[0, '#04081d'], [0.16, '#070d2c'], [0.3, '#0b1541'], [0.42, '#11205a'], [0.5, '#1a3074'], [0.56, '#26438f'], [0.62, '#33559f'], [1, '#1c3272']].map(([a, c]) => [a, hex(c)]);
const MIST = hex('#2b4790');
/** What the lamps behind the windows give, from the core of a window to the last of its shine. */
const GLOW = ramp('#fff6c8', '#ffe28a', '#ffc351', '#f79a35', '#cf6d2c', '#8e4330');

// Two neighbouring tones are mixed in a fixed pattern, as in old games: this is how far each pixel of four by four leans to the lighter one.
const BAYER = [0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5].map((v) => (v + 0.5) / 16);
const lean = (x, y) => BAYER[(y & 3) * 4 + (x & 3)];
/** A tone of a ramp for a brightness from 0 to 1. `soft` says how much of a step is mixed (1 all, 0 none). */
const tone = (r, v, x, y, soft = 0.55) => {
  const s = clamp(v) * (r.length - 1), i = Math.floor(s), f = s - i;
  return r[Math.min(r.length - 1, i + (f > 0.5 + (lean(x, y) - 0.5) * soft ? 1 : 0))];
};

/** Which ramp a block is painted with. */
function classOf(name) {
  const { id, mod } = parse(name);
  if (/water/.test(id)) return 'water';
  if (/cave_vines/.test(id) && /berries=true/.test(name)) return 'lantern';
  if (/quartz_glass|stained_glass/.test(id)) return 'glass';
  if (/glowing_yellow|yellow_bioshroom/.test(id)) return 'shroom';
  if (/froglight|sea_lantern|shroomlight/.test(id)) return 'lamp';
  if (/blue_(enchanted|spruce)_leaves|magic_leaves/.test(id)) return 'moon';
  if (/jacaranda|amethyst|lavender|allium|alpine_bell/.test(id)) return 'violet';
  if (/hydrangea_bush|blue_hydrangea|blue_ice|blue_orchid|cornflower|bluet/.test(id)) return 'moon';
  if (/fern$|short_grass|azalea|glowflower|glowshroom|roots$|hydrangea_hedge|lily|wheat|carrots|potatoes|beetroots/.test(id)) return 'green';
  if (/farmland/.test(id)) return 'dirt';
  if (/candle|chandelier|end_rod/.test(id)) return 'lantern';
  if (/leaves|vine|moss(_plant)?$|ivy/.test(id) && !/mossy/.test(id)) return 'green';
  if (/grass_block/.test(id)) return 'grass';
  if (/dirt|podzol/.test(id)) return 'dirt';
  if (/blue_obsidian|umbralith/.test(id)) return 'roof';
  if (/cincinnasite|gold|lightning_rod/.test(id)) return 'gold';
  if (/_log|planks|fence|dark_oak|spruce/.test(id)) return 'wood';
  if (/wool/.test(id)) return id === 'yellow_wool' ? 'gold' : id === 'blue_wool' ? 'cloth' : 'pale';
  if (/^lantern/.test(id)) return 'lantern';
  if (/calcite|chalk|long_blue_brick|asurine/.test(id)) return 'pale';
  if (/rocky_stone|^stone$|^andesite$|^tuff$|^deepslate$/.test(id)) return 'rock';
  if (/deepslate/.test(id)) return 'foot';
  return mod ? 'stone' : 'stone';
}

/** Whether a place lies in the grotto under the gate. */
const cave = (s) => s && Math.abs(s.X) < 11 && s.Y > 78.5 && s.Y < 93 && s.Z > 42 && s.Z < 60;

const NORMAL = [[0, -1, 0], [0, 1, 0], [0, 0, -1], [0, 0, 1], [-1, 0, 0], [1, 0, 0]];
const KEY = (() => { const v = [-0.5, 0.62, 0.6], l = Math.hypot(...v); return v.map((a) => a / l); })();

/** The castle and its island as painted pixels. */
async function castleSheets(grid, kit, moonAt) {
  const models = new Models(ASSETS), drawer = new Drawer(grid, models, 5);
  drawer.light();
  const view = { ...EYE, fov: 2 * Math.atan(H / 2 / FOCAL) * 180 / Math.PI }, deep = await drawer.draw(view, W * FINE, H * FINE, { how: 'game', sky: [[-1, [0, 0, 0]], [1, [0, 0, 0]]] }, { deep: true });
  drawer.close();
  const { cells } = grid, kinds = grid.names.map(classOf), solid = drawer.solid, tan = Math.tan(view.fov * Math.PI / 360);
  const full = (x, y, z) => x >= LOW && z >= LOW && x < LOW + WIDE && z < LOW + WIDE && y >= FLOOR && y < FLOOR + HIGH && solid[cells[Grid.at(x, y, z)]] === 1;
  // whether the way from a place to the moon (or along a direction) is free
  const free = (x, y, z, tx, ty, tz) => {
    const dx = tx - x, dy = ty - y, dz = tz - z, far = Math.hypot(dx, dy, dz), n = Math.ceil(far / 0.9);
    for (let i = 1; i < n; i++) {
      const k = i / n, X = Math.floor(x + dx * k), Y = Math.floor(y + dy * k), Z = Math.floor(z + dz * k);
      if ((X - moonAt.x) ** 2 + (Y - moonAt.y) ** 2 + (Z - moonAt.z) ** 2 < (moonAt.r + 1.5) ** 2) return 1;
      if (full(X, Y, Z)) return 0;
    }
    return 1;
  };
  // which window a block belongs to
  const windowOf = new Map();
  kit.windows.forEach((w, n) => w.shut || w.cells.forEach(([x, y, z]) => {
    for (let d = 0; d < 4; d++) {
      const X = x - OUT[w.dir][0] * d, Z = z - OUT[w.dir][1] * d;
      if (Grid.inside(X, y, Z) && (!d || /glass|froglight|shroomlight|sea_lantern|glowing_blue/.test(grid.get(X, y, Z))) && !windowOf.has(Grid.at(X, y, Z))) windowOf.set(Grid.at(X, y, Z), n);
    }
  }));

  const px = Array.from({ length: W * H }), w = W * FINE, h = H * FINE;
  for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) {
    const votes = {}, seen = [];
    for (let j = 0; j < FINE; j++) for (let i = 0; i < FINE; i++) {
      const u = x * FINE + i, v = y * FINE + j, at = v * w + u, k = deep.hit[at];
      if (k < 0) { votes.sky = (votes.sky || 0) + 1; continue; }
      const t = deep.far[at * 2], side = deep.far[at * 2 + 1] | 0;
      const sx = (u + 0.5 - w / 2) / (h / 2) * tan, sy = (h / 2 - v - 0.5) / (h / 2) * tan, len = Math.hypot(sx, sy, 1);
      const X = EYE.x + sx / len * t, Y = EYE.y + sy / len * t, Z = EYE.z - t / len, n = NORMAL[side];
      const bx = Math.floor(X - n[0] * 0.02), by = Math.floor(Y - n[1] * 0.02), bz = Math.floor(Z - n[2] * 0.02);
      const ball = (bx - moonAt.x) ** 2 + (by - moonAt.y) ** 2 + (bz - moonAt.z) ** 2 <= (moonAt.r + 1) ** 2;
      const win = ball ? undefined : windowOf.get(Grid.inside(bx, by, bz) ? Grid.at(bx, by, bz) : -1);
      const c = ball ? 'ball' : win !== undefined ? 'window' : gateAt(bx, by, bz) || kinds[k];
      votes[c] = (votes[c] || 0) + 1;
      seen.push({ c, X, Y, Z, n, win, t, bx, by, bz });
    }
    // a window wins even if it fills only a part of the pixel: otherwise narrow ones would come and go
    let c = 'sky', most = 0;
    for (const [k, n] of Object.entries(votes)) if (n > most) { most = n; c = k; }
    if (votes.window >= 3) c = 'window';
    if (c === 'sky') continue;
    const mine = seen.filter((s) => s.c === c);
    px[y * W + x] = { c, seen: mine, t: mine.reduce((s, m) => s + m.t, 0) / mine.length, win: mine[mine.length >> 1].win };
  }

  // light: a little from everywhere, a key light from the upper left in front, and the moon in the ring
  for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) {
    const p = px[y * W + x];
    if (!p) continue;
    let base = 0, moon = 0;
    for (const s of p.seen) {
      const { X, Y, Z, n } = s, ox = X + n[0] * 0.3, oy = Y + n[1] * 0.3, oz = Z + n[2] * 0.3;
      let open = 0;
      for (let i = 0; i < 9; i++) {
        const a = (i % 3 - 1) * 1.6, b = (Math.floor(i / 3) - 1) * 1.6;
        const q = n[1] ? [a, n[1] * 1.3, b] : n[0] ? [n[0] * 1.3, a, b] : [a, b, n[2] * 1.3];
        open += full(Math.floor(X + q[0]), Math.floor(Y + q[1]), Math.floor(Z + q[2])) ? 0 : 1 / 9;
      }
      if (Y < 99) base += 0.05 + 0.16 * Math.max(0, -n[1]) + 0.07 * Math.abs(n[0]) + 0.1 * clamp((88 - Y) / 50);
      const key = Math.max(0, n[0] * KEY[0] + n[1] * KEY[1] + n[2] * KEY[2]);
      base += (0.1 + 0.07 * n[1] + 0.34 * key * (key > 0 ? 0.45 + 0.55 * free(ox, oy, oz, ox + KEY[0] * 60, oy + KEY[1] * 60, oz + KEY[2] * 60) : 0)) * (0.45 + 0.55 * open);
      const lx = moonAt.x - X, ly = moonAt.y - Y, lz = moonAt.z - Z, far = Math.hypot(lx, ly, lz), nl = (n[0] * lx + n[1] * ly + n[2] * lz) / far;
      const falls = 1 / (1 + (far / 75) ** 2);
      moon += (Math.max(0, nl) * 1.15 * (nl > 0 ? free(ox, oy, oz, moonAt.x, moonAt.y, moonAt.z) : 0) + 0.16) * falls * (0.6 + 0.4 * open);
    }
    p.base = base / p.seen.length;
    p.moon = moon / p.seen.length;
  }
  return px;
}

/**
 * When each window wakes. No route is to be seen in it: the next one is always where the smallest part of those around it is lit, and
 * never beside those that woke just before. So at every moment lit and dark ones lie mixed over the whole castle.
 */
function wakes(kit, px) {
  // only those that can be seen count
  const seen = new Map();
  px.forEach((p, i) => {
    if (p?.c !== 'window') return;
    const s = seen.get(p.win) || { n: 0, x: 0, y: 0 };
    s.n++;
    s.x += i % W;
    s.y += Math.floor(i / W);
    seen.set(p.win, s);
  });
  const list = [...seen].map(([n, s]) => ({ n, size: s.n, x: s.x / s.n, y: s.y / s.n, name: kit.windows[n].name }));
  const rest = list.filter((w) => w.name !== 'rose'), apart = (a, b, wide) => Math.exp(-((a.x - b.x) ** 2 + (a.y - b.y) ** 2) / (2 * wide * wide));
  const all = rest.map((a) => rest.reduce((s, b) => s + apart(a, b, 34), 0)), lit = rest.map(() => 0), asleep = new Set(rest.keys()), woken = [];
  while (asleep.size) {
    const n = woken.length, just = woken.slice(-3), cost = (i) => lit[i] / all[i] + 0.1 * hash(i, n, 206) + just.reduce((s, w, k) => s + 0.2 * (k + 1) * apart(rest[i], w, 60), 0);
    const next = [...asleep].map((i) => [cost(i), i]).sort((a, b) => a[0] - b[0])[0][1], w = rest[next];
    asleep.delete(next);
    // not in step: some follow each other quickly, and then one takes its time
    w.when = 0.03 + 0.8 * (n + 0.5 + 0.8 * (hash(next, n, 207) - 0.5)) / rest.length;
    rest.forEach((o, i) => { lit[i] += apart(o, w, 34); });
    woken.push(w);
  }
  // the rose when the ring has closed; after it only the moon on the gate
  for (const w of list) if (w.name === 'rose') w.when = 0.94;
  return list;
}

/** The stars that nothing covers. A large one at an edge becomes a smaller one, so that its rays don't lie on a wall. */
function seen(stars, dark, moonAt) {
  const covered = (x, y) => dark[(y * W + x) * 4 + 3] > 0 || Math.hypot(x - moonAt.px, y - moonAt.py) < moonAt.size + 1;
  return stars.filter(([x, y]) => !covered(x, y)).map(([x, y, size, ...more]) => [x, y, size === 2 && [[1, 0], [-1, 0], [0, 1], [0, -1]].some(([a, b]) => y + b < 0 || covered(x + a, y + b)) ? 1 : size, ...more]);
}

function colours(px, list, moonAt) {
  const dark = Buffer.alloc(W * H * 4), full = Buffer.alloc(W * H * 4), gold = Buffer.alloc(W * H * 4), when = Buffer.alloc(W * H * 4);
  const at = (x, y) => x < 0 || y < 0 || x >= W || y >= H ? undefined : px[y * W + x];
  const byWindow = new Map(list.map((w) => [w.n, w]));
  const put = (b, i, c, a = 255) => { b[i * 4] = c[0]; b[i * 4 + 1] = c[1]; b[i * 4 + 2] = c[2]; b[i * 4 + 3] = a; };
  for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) {
    const i = y * W + x, p = px[i];
    when[i * 4 + 3] = 255;
    when[i * 4] = 255;
    if (!p) continue;
    // edges: what stands before something far behind it has a lit brim above and a dark one below
    const up = at(x, y - 1), down = at(x, y + 1), left = at(x - 1, y), right = at(x + 1, y), jump = (q) => !q || q.t > p.t + 5;
    let edge = 0;
    const toMoon = Math.sign(moonAt.px - x);
    if (jump(up)) edge += 0.13;
    if (jump(toMoon > 0 ? right : left)) edge += 0.09;
    if (jump(toMoon > 0 ? left : right)) edge -= 0.03;
    if (up && up.t < p.t - 5) edge -= 0.08;
    if (left && left.t < p.t - 5 || right && right.t < p.t - 5) edge -= 0.05;
    const s = p.seen[0], patch = (noise(s.bx + 300 + s.bz, s.by + 100, 4, 201) - 0.5) * 0.09 + (hash(s.bx + s.bz * 3, s.by, 202) - 0.5) * 0.05;
    const r = RAMPS[p.c] || RAMPS.stone, lift = { pale: 0.06, roof: -0.02, gold: 0.25, moon: 0.1, violet: 0.08, water: s.n[1] > 0 ? -0.16 + 0.34 * (hash(Math.floor((x + 3 * y) / 5), y, 204) < 0.3 ? 1 : 0) : 0.02 + 0.3 * hash(Math.floor(s.X), 7, 205) }[p.c] || 0;
    const shade = (moon) => p.base * (0.72 + 0.28 * moon) + p.moon * moon * 0.95 + edge * (0.35 + 0.65 * moon) + patch + lift * (0.5 + 0.5 * moon);
    // what is far lies in the mist, in a few clear steps
    const veil = Math.floor(clamp((p.t - 196) / 260) * 0.62 * 9 + lean(x, y) * 0.9) / 9;
    const low = Math.floor(clamp((y - H / 2 - 104) / 60) * 7 + lean(x, y) * 0.9) / 7; // and the island's underside sinks into it
    const air = (c) => c.map((v, k) => Math.round(mix(mix(v, MIST[k], veil), MIST[k] * 0.8, low * 0.72)));
    if (p.c === 'ball') {
      put(dark, i, [0, 0, 0], 0);
      continue;
    }
    if (p.c === 'window') {
      const w = byWindow.get(p.win), dx = x - w.x, dy = y - w.y, far = Math.hypot(dx, dy) / Math.max(1.2, Math.sqrt(w.size) * 0.62);
      const glass = tone(RAMPS.roof, 0.34 + 0.2 * (hash(x, y, 203) < 0.25 ? 1 : 0), x, y);
      put(dark, i, air(glass));
      put(full, i, air(tone(RAMPS.roof, 0.5 + 0.25 * (hash(x, y, 203) < 0.25 ? 1 : 0), x, y)));
      const rose = w.name === 'rose', petal = rose ? roseColour(s, x, y) : undefined;
      put(gold, i, petal || GLOW[far < 0.55 ? 0 : far < 0.95 ? 1 : 2]);
      // the lamp behind it first, then its edges
      when[i * 4] = Math.round(w.when * 250 + Math.min(1.4, far));
      continue;
    }
    if (p.c === 'lantern') {
      for (const b of [dark, full, gold]) put(b, i, GLOW[1]);
      when[i * 4 + 1] = 128;
      continue;
    }
    if (cave(s)) {
      const v = clamp(1.05 - Math.hypot(s.X / 11, (s.Y - 80) / 13));
      put(dark, i, hex('#0b1232'));
      put(full, i, hex('#111b45'));
      put(gold, i, p.c === 'water' ? GLOW[1] : p.c === 'shroom' || p.c === 'lamp' ? GLOW[s.n[1] > 0 ? 0 : 1] : tone(RAMPS.gold, v * 0.9, x, y));
      when[i * 4] = Math.round(0.4 * 250);
      if (p.c !== 'water') continue;
    }
    if (p.c === 'seal') {
      put(dark, i, air(tone(RAMPS.pale, 0.3, x, y)));
      put(full, i, air(tone(RAMPS.pale, 0.7, x, y)));
      put(gold, i, GLOW[0]);
      when[i * 4] = 240;
      continue;
    }
    if (p.c === 'lamp') {
      // the marks in the ring: they wake along its bow, after the last window
      const turn = Math.atan2(moonAt.py - y, x - moonAt.px), k = ((turn + 2 * Math.PI - 1.2) % (2 * Math.PI)) / (2 * Math.PI);
      put(dark, i, air(tone(RAMPS.pale, 0.35, x, y)));
      put(full, i, air(tone(RAMPS.pale, 0.62, x, y)));
      put(gold, i, GLOW[0]);
      when[i * 4] = Math.round((0.84 + 0.09 * k) * 250);
      continue;
    }
    put(dark, i, air(tone(r, shade(0.1), x, y)));
    put(full, i, air(tone(r, shade(1), x, y)));
    put(gold, i, [full[i * 4], full[i * 4 + 1], full[i * 4 + 2]]);
  }
  // the shine of each window on what is round it
  const add = new Float32Array(W * H), best = new Float32Array(W * H);
  const moon = painted(0.5, 105.5, GATE.z, W);
  for (const w of [...list, { x: moon.px, y: moon.py + (H - 360) / 2, size: 26, when: 0.96 }]) {
    const R = Math.min(22, 4 + Math.sqrt(w.size) * 2.6), power = Math.min(0.85, 0.36 + w.size * 0.011);
    for (let y = Math.max(0, Math.floor(w.y - R)); y <= Math.min(H - 1, w.y + R); y++) for (let x = Math.max(0, Math.floor(w.x - R)); x <= Math.min(W - 1, w.x + R); x++) {
      const i = y * W + x, p = px[i];
      if (!p || p.c === 'window' || p.c === 'ball') continue;
      const d = Math.hypot(x - w.x, (y - w.y) * (y > w.y ? 0.85 : 1.15)) / R, own = px[Math.round(w.y) * W + Math.round(w.x)];
      if (d >= 1 || own && Math.abs(own.t - p.t) > 26) continue;
      const v = power * (1 - d) ** 1.7;
      add[i] += v;
      // its shine spreads from it
      if (v > best[i]) { best[i] = v; when[i * 4] = Math.round(w.when * 250 + 1 + 2.5 * d); }
    }
  }
  for (let i = 0; i < W * H; i++) {
    if (!add[i]) continue;
    const x = i % W, y = Math.floor(i / W), v = Math.min(1, add[i]), step = Math.floor(v * 6 + lean(x, y) * 0.95) / 6, c = [full[i * 4], full[i * 4 + 1], full[i * 4 + 2]];
    const lum = (c[0] + c[1] + c[2]) / 765, warm = [255, 176, 84].map((k) => k * (0.3 + 0.95 * lum));
    for (let k = 0; k < 3; k++) gold[i * 4 + k] = Math.min(255, Math.round(mix(c[k], Math.max(c[k] * 0.9, warm[k] * 1.25 + c[k] * 0.3), step)));
  }
  return { dark, full, gold, when };
}

/** The panes of the rose: gold in the middle, blue and gold in turn round it. */
function roseColour(s) {
  const i = s.bx, j = s.by - 122, d = Math.hypot(i, j), turn = Math.atan2(j, i);
  if (d < 1.5) return GLOW[0];
  if (Math.abs(Math.sin(turn * 4)) < 0.26) return hex('#8a4a22');
  if (Math.abs(d - 3.3) < 0.5) return hex('#bfe0ff');
  if (d < 3.3) return GLOW[1];
  return Math.floor((turn + Math.PI) / (Math.PI / 4)) % 2 ? hex('#4f8dff') : GLOW[2];
}

/** The sky: from night to the pale blue over the clouds, with a veil of stars across it. */
function sky() {
  const b = Buffer.alloc(W * H * 4), stars = [];
  for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) {
    const river = Math.exp(-((((x - W * 0.62) * 0.55 + (y - H * 0.16) * 1.05) / 74) ** 2)) * (0.35 + 0.9 * noise(x, y, 26, 210) * noise(x + 50, y, 9, 211));
    const e = y / H + (lean(x, y) - 0.5) * 0.035;
    let i = 0;
    while (i < SKY.length - 2 && e > SKY[i + 1][0]) i++;
    const k = clamp((e - SKY[i][0]) / (SKY[i + 1][0] - SKY[i][0])), steps = Math.round(k * 4) / 4, c = SKY[i][1].map((v, n) => mix(v, SKY[i + 1][1][n], steps));
    const r = Math.floor(clamp(river * 0.9) * 5 + lean(x, y) * 0.9) / 5;
    const o = (y * W + x) * 4;
    b[o] = Math.round(c[0] + 26 * r);
    b[o + 1] = Math.round(c[1] + 30 * r);
    b[o + 2] = Math.round(c[2] + 52 * r);
    b[o + 3] = 255;
    const up = 1 - y / (H * 0.52), h = hash(x, y, 212), many = 0.0042 * Math.max(0, up) ** 0.7 * (1 + river * 3.2);
    if (up > 0.04 && h < many) {
      const size = hash(x, y, 213);
      stars.push([x, y, size > 0.965 ? 2 : size > 0.7 ? 1 : 0, Math.round(hash(x, y, 214) * 100) / 100, hash(x, y, 215) < 0.2 ? 1 : 0]);
    }
  }
  return { b, stars };
}

/**
 * A strip of heaped clouds that runs on without a seam. Each heap is a wide round with smaller ones on its back; their tops catch the
 * moon, and downwards all of them sink into the same deep tone, so that one sees a sea and no balls.
 */
function clouds({ base, spread, r0, r1, many, seed, top, deep, rise = 1, wide = 1.7 }) {
  const b = Buffer.alloc(W * H * 4), heaps = [], R = RAMPS.cloud;
  for (let i = 0; i < many; i++) {
    const g = Math.floor(hash(i, 1, seed) * 6), loose = i % 3 === 0, gx = loose ? (i / many + 0.02 * hash(i, 11, seed)) * W : (g + 0.5 + (hash(g, 2, seed) - 0.5) * 0.8) * W / 6, off = hash(i, 3, seed) + hash(i, 4, seed) - 1, near = 1 - Math.abs(off);
    const r = mix(r0, r1, hash(i, 5, seed) * 0.5 + near * 0.5 * hash(g, 8, seed)), x = loose ? gx : gx + off * W / 5, y = base + (hash(i, 6, seed) - 0.5) * spread - (loose ? 0 : near * near * r1 * rise * hash(g, 7, seed));
    heaps.push({ x, y, r, at: y });
    const n = 3 + Math.floor(hash(i, 9, seed) * 4);
    for (let k = 0; k < n; k++) {
      const a = Math.PI * (0.12 + 0.76 * (k + hash(i, 20 + k, seed)) / n), q = r * (0.28 + 0.3 * hash(i, 40 + k, seed));
      heaps.push({ x: x - Math.cos(a) * r * wide * 0.82, y: y - Math.sin(a) * r * 0.78, r: q, at: y - 0.1 });
    }
  }
  heaps.sort((p, q) => p.at - q.at);
  // where the strip begins in each column, smoothed: from there it darkens downwards
  const brow = Float32Array.from({ length: W }, (_, x) => base + r1 * 0.12 * Math.sin(x / W * Math.PI * 14));
  for (const c of heaps) for (const shift of [-W, 0, W]) for (let x = Math.max(0, Math.ceil(c.x + shift - c.r * wide)); x <= Math.min(W - 1, c.x + shift + c.r * wide); x++) {
    const k = (x - c.x - shift) / (c.r * wide);
    brow[x] = Math.min(brow[x], c.y - c.r * Math.sqrt(Math.max(0, 1 - k * k)));
  }
  const even = Float32Array.from(brow, (_, x) => { let s = 0; for (let k = -9; k <= 9; k++) s += brow[(x + k + W) % W]; return s / 19; }), mid = mix(deep, top, 0.42);
  const paintAt = (x, y, v, sunk) => {
    const s = clamp(sunk), body = mix(v, mid, Math.floor(s * 5 + lean(x, y) * 0.95) / 5), down = Math.floor(clamp((y - even[x] - r1 * 0.35) / (r1 * 1.9)) * 8 + lean(x, y) * 0.9) / 8, u = mix(body, deep, down);
    const c = tone(R, clamp(u), x, y, 0.6), o = (y * W + x) * 4;
    b[o] = c[0];
    b[o + 1] = c[1];
    b[o + 2] = c[2];
    b[o + 3] = 255;
  };
  for (const c of heaps) for (const shift of [-W, 0, W]) {
    const cx = c.x + shift, rx = c.r * wide;
    if (cx + rx < 0 || cx - rx > W) continue;
    for (let y = Math.max(0, Math.floor(c.y - c.r)); y <= Math.min(H - 1, c.y + c.r * 0.9); y++) for (let x = Math.max(0, Math.floor(cx - rx)); x <= Math.min(W - 1, cx + rx); x++) {
      const dx = (x - cx) / rx, dy = Math.min((y - c.y) / c.r, 0), d = dx * dx + dy * dy, ragged = (noise(x + 500, y + seed * 9, 3, seed + 20) - 0.5) * 0.34;
      if (d + ragged > 1) continue;
      // light comes from the ring's moon: from above, and from the side on which it stands
      const side = clamp((W / 2 - cx) / (W * 0.4), -1, 1), nz = Math.sqrt(Math.max(0, 1 - d)), v = mid + (top - mid) * clamp(0.3 + dx * side * 0.6 - dy * 0.95 - nz * 0.25);
      paintAt(x, y, v, ((y - c.y) / c.r + 0.75) / 0.9);
    }
  }
  for (let x = 0; x < W; x++) for (let y = Math.floor(even[x] + r1 * 0.5); y < H; y++) if (y >= 0 && !b[(y * W + x) * 4 + 3]) paintAt(x, y, mid, 1);
  return b;
}

async function paint(to) {
  const { make } = require('./see.js'), { MOON } = require('./castle.js');
  const { grid, kit } = make({ sea: false, gate: 'shut' }), m = painted(MOON.x + 0.5, MOON.y + 0.5, MOON.z + 0.5, W), moonAt = { x: MOON.x + 0.5, y: MOON.y + 0.5, z: MOON.z + 0.5, r: MOON.r, px: m.px, py: m.py + (H - 360) / 2, size: (MOON.r + 0.5) * m.size };
  const px = await castleSheets(grid, kit, moonAt), list = wakes(kit, px), sheets = colours(px, list, moonAt), s = sky();
  const M = H / 2;
  const strips = [
    { file: 'far', speed: 0.5, b: clouds({ base: M + 26, spread: 12, r0: 3, r1: 11, many: 120, seed: 301, top: 0.66, deep: 0.42, rise: 1.5 }) },
    { file: 'middle', speed: 1.1, b: clouds({ base: M + 66, spread: 22, r0: 6, r1: 19, many: 90, seed: 302, top: 0.74, deep: 0.3, rise: 1.1 }) },
    { file: 'near', speed: 2.2, b: clouds({ base: M + 132, spread: 26, r0: 10, r1: 27, many: 64, seed: 303, top: 0.66, deep: 0.13, rise: 0.9 }) },
  ];
  fs.mkdirSync(to, { recursive: true });
  const save = (n, px2) => fs.writeFileSync(path.join(to, n + '.png'), writePng({ w: W, h: H, px: px2 }));
  // beside the moment at which a pixel wakes: whether it is water and glitters (255), or a spark that breathes (128)
  px.forEach((p, i) => { if (p?.c === 'water') sheets.when[i * 4 + 1] = 255; });
  for (const n of ['dark', 'full', 'gold', 'when']) save(n, sheets[n]);
  save('sky', s.b);
  for (const c of strips) save(c.file, c.b);
  const about = {
    wide: W, high: H, focal: FOCAL, pitch: EYE.pitch, words: WORDS, moon: { x: moonAt.px, y: moonAt.py, r: moonAt.size }, dip: { x: W / 2, wide: 350, deep: 52 }, strips: strips.map(({ file, speed }) => ({ file, speed })),
    stars: seen(s.stars, sheets.dark, moonAt),
  };
  fs.writeFileSync(path.join(to, 'picture.json'), JSON.stringify(about));
  console.log(`${list.length} windows seen, ${about.stars.length} stars, moon at ${m.px.toFixed(1)}, ${moonAt.py.toFixed(1)}, ${moonAt.size.toFixed(1)} wide`);
}

if (require.main === module) {
  const args = process.argv.slice(2);
  paint(args[0] === '--to' ? args[1] : path.join(__dirname, '../../local/temp/picture')).catch((e) => { console.error(e); process.exit(1); });
}
module.exports = { paint, W, H, smooth };
