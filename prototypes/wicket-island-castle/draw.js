// Draws a grid of blocks without the game: one ray for each pixel, with the blocks' own models and pictures. It works on a few threads.
// Two ways of lighting: `game` is the game's light map at midnight, `shader` guesses what a shader pack makes of it (moonlight with
// shadows, warm lamps, glow). Both are for judging a building, not for measuring one.
//   const d = new Drawer(grid, models); d.light(); const pic = await d.draw(view, wide, high, air); d.close();
'use strict';
const { Worker, isMainThread, parentPort, workerData } = require('worker_threads');
const { LOW, WIDE, FLOOR, HIGH, parse } = require('./grid.js');
const { shines } = require('./light.js');
const { TINTS } = require('./models.js');

const NONE = 0, SOLID = 1, PIECES = 2, WATER = 3;
const SIZE = 22; // numbers to a piece
const COARSE = 8, CW = WIDE / COARSE, CH = HIGH / COARSE;

const shared = (Type, n) => new Type(new SharedArrayBuffer(Math.max(1, n) * Type.BYTES_PER_ELEMENT));

class Drawer {
  constructor(grid, models, threads = 5) {
    Object.assign(this, { grid, models, threads, workers: [] });
  }

  /** What each kind of block looks like, as plain numbers for the threads. */
  bake() {
    const { grid, models } = this, water = models.picture('block/water_still'), kinds = grid.names.map((name) => {
      const { id, mod } = parse(name);
      if (id === 'air' || id === 'light' || id === 'barrier' || id === 'structure_void') return { how: NONE, pieces: [] };
      if (id === 'water') return { how: WATER, pieces: [] };
      const { pieces, tint } = models.pieces(name), solid = models.solid(pieces);
      return { how: solid ? SOLID : PIECES, pieces, tint, glass: /glass|ice$|wispy|crystal|slime|honey/.test(id) && mod !== 'x' };
    });
    const many = kinds.reduce((s, k) => s + k.pieces.length, 0), nums = shared(Float32Array, many * SIZE), how = shared(Uint8Array, kinds.length), first = shared(Int32Array, kinds.length + 1);
    const glass = shared(Uint8Array, kinds.length), leafy = shared(Uint8Array, kinds.length);
    let at = 0;
    kinds.forEach((k, i) => {
      how[i] = k.how;
      first[i] = at;
      glass[i] = k.glass ? 1 : 0;
      leafy[i] = /leaves/.test(grid.names[i]) ? 1 : 0;
      for (const p of k.pieces) {
        const q = at * SIZE, uu = p.u.reduce((s, v) => s + v * v, 0), vv = p.v.reduce((s, v) => s + v * v, 0), t = p.tint ? k.tint : [255, 255, 255];
        nums.set([...p.n, p.o.reduce((s, v, j) => s + v * p.n[j], 0), ...p.o, ...p.u.map((v) => v / uu), ...p.v.map((v) => v / vv)], q);
        nums.set([p.pic, p.side, p.shade, t[0] / 255, t[1] / 255, t[2] / 255], q + 13);
        at++;
      }
    });
    first[kinds.length] = at;
    // where on its picture each piece begins, and how it runs on
    const maps = shared(Float32Array, many * 6);
    at = 0;
    for (const k of kinds) for (const p of k.pieces) maps.set([p.uv[0][0], p.uv[0][1], p.uv[3][0] - p.uv[0][0], p.uv[3][1] - p.uv[0][1], p.uv[1][0] - p.uv[0][0], p.uv[1][1] - p.uv[0][1]], at++ * 6);
    const sizes = shared(Int32Array, models.pictures.length * 3), px = shared(Uint8Array, models.pictures.reduce((s, p) => s + p.px.length, 0));
    at = 0;
    models.pictures.forEach((p, i) => {
      sizes.set([at, p.w, p.h], i * 3);
      px.set(p.px, at);
      at += p.px.length;
    });
    this.solid = Uint8Array.from(kinds, (k) => k.how === SOLID ? 1 : 0);
    const gives = Uint8Array.from(grid.names, (n) => shines(n));
    this.baked = { nums, how, first, glass, leafy, maps, sizes, px, gives, water };
  }

  /** The light of the land, and where nothing stands at all. To be called again whenever the grid has changed. */
  light(lit, mist) {
    this.bake();
    this.lit = lit || require('./light.js').light(this.grid, this.solid, mist);
    const busy = shared(Uint8Array, CW * CW * CH), { cells } = this.grid;
    for (let y = 0, i = 0; y < HIGH; y++) for (let z = 0; z < WIDE; z++) for (let x = 0; x < WIDE; x++, i++) if (cells[i]) busy[((y >> 3) * CW + (z >> 3)) * CW + (x >> 3)] = 1;
    this.close();
    const data = { cells, sky: this.lit.sky, block: this.lit.block, busy, ...this.baked };
    this.workers = Array.from({ length: this.threads }, () => new Worker(__filename, { workerData: data }).setMaxListeners(0));
    // they hold the program only while they draw: one that forgets to close them ends all the same
    for (const k of this.workers) k.unref();
    return this.lit;
  }

  /**
   * @param view { x, y, z, yaw, pitch, fov } in the game's degrees, `fov` upright, pitch below 0 looking up
   * @param air  { sky: [[how far up, colour], ...], fog: { from, to, colour }, how: 'game' | 'shader', gamma, moon: [x, y, z] the way its light comes from }
   * @param more { fine: rays to a pixel's side, deep: whether to hand back what each ray hit }
   */
  async draw(view, wide, high, air, more = {}) {
    const fine = more.fine || 1, w = wide * fine, h = high * fine, out = shared(Float32Array, w * h * 3), hit = more.deep ? shared(Int32Array, w * h) : undefined, far = more.deep ? shared(Float32Array, w * h * 2) : undefined, next = shared(Int32Array, 1);
    await Promise.all(this.workers.map((k) => new Promise((done, fail) => {
      k.ref();
      k.once('message', () => { k.unref(); done(); });
      k.once('error', fail);
      k.postMessage({ view, w, h, air, out, hit, far, next });
    })));
    const sum = new Float32Array(wide * high * 3), part = 1 / (fine * fine);
    for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) for (let i = 0; i < 3; i++) sum[((Math.floor(y / fine)) * wide + Math.floor(x / fine)) * 3 + i] += out[(y * w + x) * 3 + i] * part;
    if (air.how === 'shader') develop(sum, wide, high, air);
    const px = Buffer.alloc(wide * high * 4);
    for (let i = 0; i < wide * high; i++) {
      for (let c = 0; c < 3; c++) px[i * 4 + c] = Math.min(255, Math.max(0, sum[i * 3 + c]));
      px[i * 4 + 3] = 255;
    }
    return { w: wide, h: high, px, hit, far };
  }

  close() {
    for (const k of this.workers) k.terminate();
    this.workers = [];
  }
}

/** From light to a picture: what is bright glows round itself, and the whole is brought into a screen's range. */
function develop(sum, w, h, air) {
  const glow = new Float32Array(sum.length), bloom = air.bloom ?? 0.6;
  for (let i = 0; i < sum.length; i += 3) {
    const l = Math.max(sum[i], sum[i + 1], sum[i + 2]), k = Math.max(0, l - 0.5) / Math.max(l, 1e-6);
    for (let c = 0; c < 3; c++) glow[i + c] = Math.min(4, sum[i + c]) * k;
  }
  const blur = (from, r) => {
    const across = new Float32Array(from.length), out = new Float32Array(from.length), n = 2 * r + 1;
    for (let pass = 0; pass < 2; pass++) {
      const a = pass ? out : from;
      for (let y = 0; y < h; y++) for (let c = 0; c < 3; c++) {
        let s = 0;
        for (let x = -r; x <= r; x++) s += a[(y * w + Math.min(w - 1, Math.max(0, x))) * 3 + c];
        for (let x = 0; x < w; x++) {
          across[(y * w + x) * 3 + c] = s / n;
          s += a[(y * w + Math.min(w - 1, x + r + 1)) * 3 + c] - a[(y * w + Math.max(0, x - r)) * 3 + c];
        }
      }
      for (let x = 0; x < w; x++) for (let c = 0; c < 3; c++) {
        let s = 0;
        for (let y = -r; y <= r; y++) s += across[(Math.min(h - 1, Math.max(0, y)) * w + x) * 3 + c];
        for (let y = 0; y < h; y++) {
          out[(y * w + x) * 3 + c] = s / n;
          s += across[(Math.min(h - 1, y + r + 1) * w + x) * 3 + c] - across[(Math.max(0, y - r) * w + x) * 3 + c];
        }
      }
    }
    return out;
  };
  const near = blur(glow, Math.max(1, Math.round(h / 180))), wide = blur(glow, Math.max(2, Math.round(h / 40)));
  const expose = air.expose ?? 1;
  for (let i = 0; i < sum.length; i++) {
    const v = (sum[i] + bloom * (0.5 * near[i] + 0.5 * wide[i])) * expose;
    // a soft shoulder, then the screen's curve
    const t = v * (1 + v / 9) / (1 + v);
    sum[i] = 255 * Math.pow(Math.min(1, t * 1.25), 1 / 2.2);
  }
}

// ---- one thread's work

function work() {
  const { cells, sky, block, busy, nums, how, first, glass, leafy, maps, sizes, px, water } = workerData;
  const layer = WIDE * WIDE, NX = [0, 0, 0, 0, -1, 1], NY = [-1, 1, 0, 0, 0, 0], NZ = [0, 0, -1, 1, 0, 0];
  const texel = [0, 0, 0, 0], lamp = [0, 0, 0], linear = Float32Array.from({ length: 256 }, (_, i) => Math.pow(i / 255, 2.2));

  /** The game's light map at midnight: the light of the sky and of blocks to a colour. */
  const lightMap = (gamma) => {
    const map = new Float32Array(256 * 3), bright = (i) => i / 15 / (4 - 3 * i / 15), dark = 0.2, day = dark * 0.95 + 0.05;
    for (let s = 0; s < 16; s++) {
      for (let b = 0; b < 16; b++) {
        const k = bright(s) * day, l = bright(b) * 1.5, own = [l, l * ((l * 0.6 + 0.4) * 0.6 + 0.4), l * (l * l * 0.6 + 0.4)], above = [dark, dark, 1].map((c) => (c + (1 - c) * 0.35) * k);
        for (let i = 0; i < 3; i++) {
          let v = own[i] + above[i];
          v = Math.min(1, v + (0.75 - v) * 0.04);
          v += (1 - (1 - v) ** 4 - v) * gamma;
          v += (0.75 - v) * 0.04;
          map[(s * 16 + b) * 3 + i] = Math.min(1, Math.max(0, v));
        }
      }
    }
    return map;
  };
  const look = (map, s, b, i) => {
    // between four entries
    const a = Math.min(14, s | 0), d = Math.min(14, b | 0), u = s - a, v = b - d, o = (a * 16 + d) * 3 + i;
    return (map[o] * (1 - v) + map[o + 3] * v) * (1 - u) + (map[o + 48] * (1 - v) + map[o + 51] * v) * u;
  };

  /** The light half a block before a surface, between the middles of the blocks there; `lamp` gets the sky's, the blocks' and how open the corner is. */
  const soft = (x, y, z, nx, ny, nz) => {
    const px = x + nx * 0.5 - 0.5, py = y + ny * 0.5 - 0.5, pz = z + nz * 0.5 - 0.5, a = Math.floor(px), b = Math.floor(py), c = Math.floor(pz), u = px - a, v = py - b, w = pz - c;
    let s = 0, l = 0, sum = 0, open = 0;
    for (let i = 0; i < 8; i++) {
      const k = (i & 1 ? u : 1 - u) * (i & 2 ? v : 1 - v) * (i & 4 ? w : 1 - w);
      if (k < 1e-4) continue;
      const X = a + (i & 1), Y = b + (i >> 1 & 1), Z = c + (i >> 2);
      if (X < 0 || Y < 0 || Z < 0 || X >= WIDE || Y >= HIGH || Z >= WIDE) {
        s += 15 * k;
        sum += k;
        open += k;
        continue;
      }
      const at = (Y * WIDE + Z) * WIDE + X;
      if (how[cells[at]] === SOLID) continue;
      s += sky[at] * k;
      l += block[at] * k;
      sum += k;
      open += k * (leafy[cells[at]] ? 0.75 : 1);
    }
    lamp[0] = sum ? s / sum : 0;
    lamp[1] = sum ? l / sum : 0;
    lamp[2] = open;
  };

  /** Whether a way through the land is free: for the moon's shadows. */
  const free = (x, y, z, dx, dy, dz, far) => {
    let X = Math.floor(x), Y = Math.floor(y), Z = Math.floor(z);
    const sx = dx > 0 ? 1 : -1, sy = dy > 0 ? 1 : -1, sz = dz > 0 ? 1 : -1, ix = Math.abs(1 / dx), iy = Math.abs(1 / dy), iz = Math.abs(1 / dz);
    let tx = (dx > 0 ? X + 1 - x : x - X) * ix, ty = (dy > 0 ? Y + 1 - y : y - Y) * iy, tz = (dz > 0 ? Z + 1 - z : z - Z) * iz, left = 1;
    for (let i = 0; i < 400; i++) {
      if (X < 0 || Y < 0 || Z < 0 || X >= WIDE || Y >= HIGH || Z >= WIDE) return left;
      if (i > 0) {
        const k = cells[(Y * WIDE + Z) * WIDE + X];
        if (how[k] === SOLID) return 0;
        if (how[k] === PIECES) left *= leafy[k] ? 0.45 : glass[k] ? 0.9 : 0.8;
        if (left < 0.1) return 0;
      }
      if (Math.min(tx, ty, tz) > far) return left;
      if (tx < ty && tx < tz) { X += sx; tx += ix; } else if (ty < tz) { Y += sy; ty += iy; } else { Z += sz; tz += iz; }
    }
    return left;
  };

  const read = (n, s, t) => {
    const m = n * 6, pic = nums[n * SIZE + 13] * 3, w = sizes[pic + 1], h = sizes[pic + 2];
    const i = Math.min(w - 1, Math.max(0, Math.floor((maps[m] + maps[m + 2] * s + maps[m + 4] * t) / 16 * w))), j = Math.min(h - 1, Math.max(0, Math.floor((maps[m + 1] + maps[m + 3] * s + maps[m + 5] * t) / 16 * h))), o = sizes[pic] + (j * w + i) * 4;
    texel[0] = px[o];
    texel[1] = px[o + 1];
    texel[2] = px[o + 2];
    texel[3] = px[o + 3];
  };

  parentPort.on('message', ({ view, w, h, air, out, hit, far, next }) => {
    const map = lightMap(air.gamma ?? 0.5), shader = air.how === 'shader', moon = air.moon || [0.25, 0.95, 0.2], ml = Math.hypot(...moon), M = moon.map((v) => v / ml);
    const night = { above: [0.05, 0.075, 0.16], moon: [0.17, 0.215, 0.36], lamps: [1.9, 0.98, 0.36], least: 0.006, ...air.night };
    const yaw = view.yaw * Math.PI / 180, pitch = view.pitch * Math.PI / 180, f = [-Math.sin(yaw) * Math.cos(pitch), -Math.sin(pitch), Math.cos(yaw) * Math.cos(pitch)];
    const right = [-Math.cos(yaw), 0, -Math.sin(yaw)], up = [right[1] * f[2] - right[2] * f[1], right[2] * f[0] - right[0] * f[2], right[0] * f[1] - right[1] * f[0]];
    const tan = Math.tan(view.fov * Math.PI / 360), c = [0, 0, 0];
    const skyAt = (e) => {
      const s = air.sky;
      let i = 0;
      while (i < s.length - 2 && e > s[i + 1][0]) i++;
      const k = Math.min(1, Math.max(0, (e - s[i][0]) / (s[i + 1][0] - s[i][0])));
      return s[i][1].map((v, j) => v + (s[i + 1][1][j] - v) * k);
    };
    const fogColour = shader && air.fog ? air.fog.colour.map((v) => Math.pow(v / 255, 2.2)) : air.fog?.colour;
    for (let py; (py = Atomics.add(next, 0, 1)) < h;) {
      for (let pxl = 0; pxl < w; pxl++) {
        const sx = (pxl + 0.5 - w / 2) / (h / 2) * tan, sy = (h / 2 - py - 0.5) / (h / 2) * tan;
        let dx = f[0] + right[0] * sx + up[0] * sy, dy = f[1] + right[1] * sx + up[1] * sy, dz = f[2] + right[2] * sx + up[2] * sy;
        const len = Math.hypot(dx, dy, dz);
        dx = dx / len || 1e-9;
        dy = dy / len || 1e-9;
        dz = dz / len || 1e-9;
        // (a little off the grid: a camera exactly on a corner sends its rays round in circles)
        let ox = view.x - LOW + 0.0013, oy = view.y - FLOOR + 0.0017, oz = view.z - LOW + 0.0011, mirror, leg = 0, left = 1;
        c[0] = c[1] = c[2] = 0;
        const o3 = (py * w + pxl);
        if (hit) { hit[o3] = -1; far[o3 * 2] = Infinity; }
        // a second leg, where still water throws the ray back
        for (; leg < 2; leg++) {
        if (leg) {
          if (!mirror) break;
          [ox, oy, oz] = mirror.at;
          dy = -dy;
          left = mirror.much;
        }
        const stepX = dx > 0 ? 1 : -1, stepY = dy > 0 ? 1 : -1, stepZ = dz > 0 ? 1 : -1, ix = Math.abs(1 / dx), iy = Math.abs(1 / dy), iz = Math.abs(1 / dz);
        // from outside: to where the land's box begins
        let t = 0, side = -1;
        const enter = (o, d, most) => d > 0 ? [-o / d, (most - o) / d] : [(most - o) / d, -o / d];
        const [ax, bx] = enter(ox, dx, WIDE), [ay, by] = enter(oy, dy, HIGH), [az, bz] = enter(oz, dz, WIDE), a0 = Math.max(ax, ay, az), b0 = Math.min(bx, by, bz);
        let wet = leg > 0, before = 0;
        if (b0 > Math.max(0, a0)) {
          if (a0 > 0) {
            t = a0 + 1e-4;
            side = a0 === ax ? (stepX > 0 ? 4 : 5) : a0 === ay ? (stepY > 0 ? 0 : 1) : stepZ > 0 ? 2 : 3;
          }
          let x = Math.min(WIDE - 1, Math.max(0, Math.floor(ox + dx * t))), y = Math.min(HIGH - 1, Math.max(0, Math.floor(oy + dy * t))), z = Math.min(WIDE - 1, Math.max(0, Math.floor(oz + dz * t)));
          let tx = (dx > 0 ? x + 1 - ox : ox - x) * ix, ty = (dy > 0 ? y + 1 - oy : oy - y) * iy, tz = (dz > 0 ? z + 1 - oz : oz - z) * iz;
          const add = (r, g, b, a, dist) => {
            const k = air.fog ? Math.min(air.fog.most ?? 1, Math.max(0, (dist - air.fog.from) / (air.fog.to - air.fog.from))) : 0, q = fogColour || c;
            c[0] += left * a * (r + (q[0] - r) * k);
            c[1] += left * a * (g + (q[1] - g) * k);
            c[2] += left * a * (b + (q[2] - b) * k);
            left *= 1 - a;
          };
          /** Lights what was read into `texel`, at a place with a normal, and adds it. */
          const show = (X, Y, Z, n, nx, ny, nz, a, dist, gives) => {
            soft(X, Y, Z, nx, ny, nz);
            const q = n * SIZE, r = texel[0] * nums[q + 16], g = texel[1] * nums[q + 17], b = texel[2] * nums[q + 18];
            if (!shader) {
              const sh = nums[q + 15] * (0.2 + 0.8 * lamp[2]), l = gives ? 15 : lamp[1];
              add(r * look(map, lamp[0], l, 0) * sh, g * look(map, lamp[0], l, 1) * sh, b * look(map, lamp[0], l, 2) * sh, a, dist);
              return;
            }
            const R = linear[r | 0], G = linear[g | 0], B = linear[b | 0], s = lamp[0] / 15, ao = 0.25 + 0.75 * lamp[2], above = (s * s * (0.6 + 0.25 * ny + 0.15 * Math.abs(nz)) + 0.02) * ao, lm = lamp[1] / 15, warm = lm * lm * lm * (0.3 + 0.7 * ao), own = gives * 1.35;
            const facing = Math.max(0, nx * M[0] + ny * M[1] + nz * M[2]), lit = facing > 0 && s > 0.2 ? facing * free(X + nx * 0.02, Y + ny * 0.02, Z + nz * 0.02, M[0], M[1], M[2], 300) : 0, N = night;
            add(R * (N.above[0] * above + N.moon[0] * lit + N.lamps[0] * warm + N.least + own), G * (N.above[1] * above + N.moon[1] * lit + N.lamps[1] * warm + N.least + own * 0.94), B * (N.above[2] * above + N.moon[2] * lit + N.lamps[2] * warm + N.least + own * 0.86), a, dist);
          };
          for (let go = 0; go < 2000 && left > 0.02; go++) {
            if (x < 0 || x >= WIDE || y < 0 || y >= HIGH || z < 0 || z >= WIDE) break;
            if (!busy[((y >> 3) * CW + (z >> 3)) * CW + (x >> 3)]) {
              // nothing in this cube of eight: on to its far side at once
              const X = x >> 3, Y = y >> 3, Z = z >> 3, qx = (dx > 0 ? (X + 1) * 8 - ox : ox - X * 8) * ix, qy = (dy > 0 ? (Y + 1) * 8 - oy : oy - Y * 8) * iy, qz = (dz > 0 ? (Z + 1) * 8 - oz : oz - Z * 8) * iz;
              if (qx < qy && qx < qz) {
                t = qx;
                x = dx > 0 ? (X + 1) * 8 : X * 8 - 1;
                y = Math.floor(oy + dy * t);
                z = Math.floor(oz + dz * t);
                side = stepX > 0 ? 4 : 5;
              } else if (qy < qz) {
                t = qy;
                y = dy > 0 ? (Y + 1) * 8 : Y * 8 - 1;
                x = Math.floor(ox + dx * t);
                z = Math.floor(oz + dz * t);
                side = stepY > 0 ? 0 : 1;
              } else {
                t = qz;
                z = dz > 0 ? (Z + 1) * 8 : Z * 8 - 1;
                x = Math.floor(ox + dx * t);
                y = Math.floor(oy + dy * t);
                side = stepZ > 0 ? 2 : 3;
              }
              tx = (dx > 0 ? x + 1 - ox : ox - x) * ix;
              ty = (dy > 0 ? y + 1 - oy : oy - y) * iy;
              tz = (dz > 0 ? z + 1 - oz : oz - z) * iz;
              before = 0;
              continue;
            }
            const cell = (y * WIDE + z) * WIDE + x, n = cells[cell], kind = how[n];
            if (kind === SOLID && side >= 0) {
              const hx = ox + dx * t, hy = oy + dy * t, hz = oz + dz * t;
              for (let p = first[n]; p < first[n + 1]; p++) {
                const q = p * SIZE;
                if (nums[q + 14] !== side) continue;
                const a = hx - x - nums[q + 4], b = hy - y - nums[q + 5], d = hz - z - nums[q + 6];
                read(p, a * nums[q + 7] + b * nums[q + 8] + d * nums[q + 9], a * nums[q + 10] + b * nums[q + 11] + d * nums[q + 12]);
                if (texel[3] < 26) continue;
                show(hx, hy, hz, p, NX[side], NY[side], NZ[side], 1, t, block[cell] >= 13 && shinesAt(n) ? 1 : 0);
                break;
              }
              if (hit && !leg && hit[o3] < 0) { hit[o3] = n; far[o3 * 2] = t; far[o3 * 2 + 1] = side; }
              left = 0;
              break;
            }
            if (kind === WATER && !wet) {
              const top = 0.888, t2 = dy < 0 && !(y + 1 < HIGH && how[cells[cell + layer]] === WATER) ? (oy - y - top) / -dy : t;
              if (t2 <= Math.min(tx, ty, tz)) {
                wet = true;
                const pic = water * 3, w2 = sizes[pic + 1], i = Math.floor(((ox + dx * t2) % 1) * w2), j = Math.floor(((oz + dz * t2) % 1) * w2), o = sizes[pic] + (j * w2 + i) * 4;
                soft(ox + dx * t2, oy + dy * t2 + 0.3, oz + dz * t2, 0, 1, 0);
                const tint = TINTS.water;
                if (!shader) add(px[o] * tint[0] / 255 * look(map, lamp[0], lamp[1], 0), px[o + 1] * tint[1] / 255 * look(map, lamp[0], lamp[1], 1), px[o + 2] * tint[2] / 255 * look(map, lamp[0], lamp[1], 2), px[o + 3] / 255, t2);
                else {
                  const lm = (lamp[1] / 15) ** 3;
                  if (t2 > t + 1e-9 || side === 1) {
                    // from above: a mirror, the more the flatter one looks, over deep blue
                    const much = 0.12 + 0.88 * (1 - Math.abs(dy)) ** 4, ripple = 0.5 + px[o] / 255;
                    mirror = { at: [ox + dx * t2, oy + dy * t2 + 0.002, oz + dz * t2], much: left * much };
                    left *= 1 - much;
                    add((0.004 + 0.05 * lm) * ripple, (0.014 + 0.05 * lm) * ripple, (0.05 + 0.05 * lm) * ripple, 0.72, t2);
                  } else {
                    // from the side: falling water, in white strands
                    const X = ox + dx * t2, Y = oy + dy * t2, Z = oz + dz * t2, fine = t2 > 90 ? 1 : t2 > 35 ? 4 : 8, u = Math.floor((side > 3 ? Z : X) * fine), k = Math.sin(u * 12.9898) * 43758.5453, thread = k - Math.floor(k), q = Math.sin(u * 7.13 + Math.floor(Y * (fine > 1 ? 1.5 : 0.2) + thread * 9) * 3.7) * 0.5 + 0.5, v = (0.25 + 0.75 * thread * q) * (0.35 + 0.65 * lamp[0] / 15);
                    add(0.13 * v + 0.35 * lm * v, 0.19 * v + 0.2 * lm * v, 0.34 * v + 0.09 * lm * v, 0.5 + 0.35 * thread * q, t2);
                  }
                }
                if (hit && !leg && hit[o3] < 0) { hit[o3] = n; far[o3 * 2] = t2; far[o3 * 2 + 1] = t2 > t + 1e-9 || side === 1 || side < 0 ? 1 : side; }
              }
            } else if (kind === PIECES) {
              // the nearest of its pieces that the ray meets; what one sees through goes on behind
              let from = -1e-4;
              for (let again = 0; again < 4; again++) {
                let best = Infinity, which = -1, back = false;
                const lx = ox - x, ly = oy - y, lz = oz - z;
                for (let p = first[n]; p < first[n + 1]; p++) {
                  const q = p * SIZE, nd = nums[q] * dx + nums[q + 1] * dy + nums[q + 2] * dz;
                  if (nd > -1e-7 && nd < 1e-7) continue;
                  const d = (nums[q + 3] - nums[q] * lx - nums[q + 1] * ly - nums[q + 2] * lz) / nd;
                  if (d <= Math.max(from, t - 0.02) || d >= best || d < 0) continue;
                  const a = lx + dx * d - nums[q + 4], b = ly + dy * d - nums[q + 5], e = lz + dz * d - nums[q + 6];
                  const u = a * nums[q + 7] + b * nums[q + 8] + e * nums[q + 9], v = a * nums[q + 10] + b * nums[q + 11] + e * nums[q + 12];
                  if (u < -1e-4 || v < -1e-4 || u > 1.0001 || v > 1.0001) continue;
                  // the game draws a side from its front alone
                  if (nd > 0) continue;
                  // between two of the same glass nothing is drawn
                  if (glass[n] && before === n && nums[q + 14] === side && d < t + 1e-3) continue;
                  read(p, u, v);
                  if (texel[3] < 26) continue;
                  best = d;
                  which = p;
                  back = nd > 0;
                }
                if (which < 0) break;
                const q = which * SIZE, a = lx + dx * best - nums[q + 4], b = ly + dy * best - nums[q + 5], e = lz + dz * best - nums[q + 6];
                read(which, a * nums[q + 7] + b * nums[q + 8] + e * nums[q + 9], a * nums[q + 10] + b * nums[q + 11] + e * nums[q + 12]);
                const s = back ? -1 : 1, al = glass[n] ? Math.max(0.12, texel[3] / 255) : 1;
                show(ox + dx * best, oy + dy * best, oz + dz * best, which, nums[q] * s, nums[q + 1] * s, nums[q + 2] * s, al, best, block[cell] >= 9 && shinesAt(n) && texel[0] + texel[1] + texel[2] > 420 ? 1 : 0);
                if (hit && !leg && hit[o3] < 0 && al > 0.5) { hit[o3] = n; far[o3 * 2] = best; far[o3 * 2 + 1] = nums[q + 14]; }
                if (al >= 1 || left < 0.02) { left = al >= 1 ? 0 : left; break; }
                from = best + 1e-4;
              }
            }
            before = n;
            if (tx < ty && tx < tz) {
              t = tx;
              tx += ix;
              x += stepX;
              side = stepX > 0 ? 4 : 5;
            } else if (ty < tz) {
              t = ty;
              ty += iy;
              y += stepY;
              side = stepY > 0 ? 0 : 1;
            } else {
              t = tz;
              tz += iz;
              z += stepZ;
              side = stepZ > 0 ? 2 : 3;
            }
          }
        }
        if (left > 0.02) {
          const s = skyAt(dy);
          for (let i = 0; i < 3; i++) c[i] += left * (shader ? Math.pow(s[i] / 255, 2.2) : s[i]);
        }
        }
        out[o3 * 3] = c[0];
        out[o3 * 3 + 1] = c[1];
        out[o3 * 3 + 2] = c[2];
      }
    }
    parentPort.postMessage('done');
  });

  function shinesAt(n) {
    return workerData.gives[n] > 8;
  }
}

if (!isMainThread) work();
module.exports = { Drawer };
