// The mason's tools: round towers, spires, gables, windows, battlements, stairs. They know shapes and no castle.
// A side of a building is named by the way it looks: 'n', 's', 'e' or 'w'. Along a side runs `a`, into the wall runs `d` (0 is the
// wall's outer face, -1 stands out from it).
'use strict';
const { Grid, WIDE, FLOOR, LOW, HIGH, hash, clamp } = require('./grid.js');
const { PART, SHAPES, stairs, slab, post, GLASS, LAMP } = require('./palette.js');

const OUT = { n: [0, -1], s: [0, 1], e: [1, 0], w: [-1, 0] };
const BACK = { n: 's', s: 'n', e: 'w', w: 'e' };
const LEFT = { n: 'w', w: 's', s: 'e', e: 'n' }; // the side to the left of somebody who looks that way
const ALL = ['n', 'e', 's', 'w'];
/** A balustrade; how its pieces join is worked out at the end (`join.js`). */
const RAIL = post('create:cut_andesite_bricks');
/** What may hang or lie in a way without standing in it. */
const THIN = /^(minecraft:)?(air|light\[|.*carpet|vine|cave_vines)/;
/** From a side's own measure to the world's. */
const at = (dir, x, z, a, d) => dir === 's' ? [x + a, z - d] : dir === 'n' ? [x + a, z + d] : dir === 'e' ? [x - d, z + a] : [x + d, z + a];
/** The sides along which `a` grows and falls, for a wall that looks to `dir`. */
const along = (dir) => dir === 's' || dir === 'n' ? ['e', 'w'] : ['s', 'n'];

class Kit {
  constructor(grid) {
    this.g = grid;
    this.roofs = new Uint8Array(WIDE * WIDE * HIGH);
    this.windows = [];
    /** The air of rooms and ways: nothing may grow into it. */
    this.inner = new Uint8Array(WIDE * WIDE * HIGH);
    /** The ways: steps, doors and the heads of those who go there. Once `guard` is set, nothing solid is put into them any more. */
    this.lane = new Uint8Array(WIDE * WIDE * HIGH);
    this.guard = false;
    /** The rooms, as `rooms.js` names them. */
    this.rooms = [];
    /** The places outside, as `grounds.js` names them. */
    this.places = [];
  }

  set(x, y, z, b) {
    const what = typeof b === 'function' ? b(x, y, z) : b;
    if (this.guard && what && this.isLane(x, y, z) && !THIN.test(what)) return;
    this.g.set(x, y, z, what);
    if (b === 'air' && Grid.inside(x, y, z)) this.inner[Grid.at(x, y, z)] = 1;
  }

  fill(x, y, z, u, v, w, b) {
    this.g.fill(x, y, z, u, v, w, b);
  }

  clear(x, y, z, u, v, w) {
    for (let j = Math.min(y, v); j <= Math.max(y, v); j++) for (let k = Math.min(z, w); k <= Math.max(z, w); k++) for (let i = Math.min(x, u); i <= Math.max(x, u); i++) this.set(i, j, k, 'air');
  }

  /** Whether a place is the air of a room or a way. */
  isInner(x, y, z) {
    return Grid.inside(x, y, z) && this.inner[Grid.at(x, y, z)] === 1;
  }

  /** Keeps `high` blocks from (x, y, z) upwards free for those who walk there. */
  keep(x, y, z, high) {
    for (let j = 0; j < high; j++) if (Grid.inside(x, y + j, z)) this.lane[Grid.at(x, y + j, z)] = 1;
  }

  isLane(x, y, z) {
    return Grid.inside(x, y, z) && this.lane[Grid.at(x, y, z)] === 1;
  }

  /** Only where nothing stands yet. */
  add(x, y, z, b) {
    if (this.g.empty(x, y, z)) this.set(x, y, z, b);
  }

  roof(x, y, z, b = PART.roof) {
    this.set(x, y, z, b);
    if (Grid.inside(x, y, z)) this.roofs[Grid.at(x, y, z)] = 1;
  }

  isRoof(x, y, z) {
    return Grid.inside(x, y, z) && this.roofs[Grid.at(x, y, z)] === 1;
  }

  /** Whether a place lies in a round of that radius; a third of a block more makes small rounds look round. */
  static within(dx, dz, r) {
    return dx * dx + dz * dz <= (r + 0.35) * (r + 0.35);
  }

  /** Calls `f(x, z, dx, dz, edge)` for a round, `edge` being true on its rim. */
  round(cx, cz, r, f) {
    const n = Math.ceil(r + 1);
    for (let dz = -n; dz <= n; dz++) for (let dx = -n; dx <= n; dx++) {
      if (!Kit.within(dx, dz, r)) continue;
      f(cx + dx, cz + dz, dx, dz, !Kit.within(dx - 1, dz, r) || !Kit.within(dx + 1, dz, r) || !Kit.within(dx, dz - 1, r) || !Kit.within(dx, dz + 1, r));
    }
  }

  disc(cx, cz, r, y, b) {
    this.round(cx, cz, r, (x, z) => this.set(x, y, z, b));
  }

  /** A hollow round wall. What is inside becomes air. */
  tube(cx, cz, r, thick, y0, y1, b, inside = 'air') {
    this.round(cx, cz, r, (x, z, dx, dz) => {
      const shell = !Kit.within(dx, dz, r - thick);
      for (let y = y0; y <= y1; y++) if (shell) this.set(x, y, z, b); else if (inside) this.set(x, y, z, inside);
    });
  }

  /** A round wall that grows wider from `r` to `to` while it rises: what carries a parapet, or a turret that hangs on a wall. */
  flare(cx, cz, r, to, y0, y1, b) {
    for (let y = y0; y <= y1; y++) this.disc(cx, cz, r + (to - r) * Math.sqrt((y - y0 + 1) / (y1 - y0 + 1)), y, b);
  }

  /** The stairs under an overhang, upside down, all round a tower: `r` is the radius they stand out to. */
  corbels(cx, cz, r, y, of) {
    this.round(cx, cz, r, (x, z, dx, dz) => {
      if (Kit.within(dx, dz, r - 1)) return;
      const way = Math.abs(dx) > Math.abs(dz) ? dx > 0 ? 'w' : 'e' : dz > 0 ? 'n' : 's';
      this.set(x, y, z, stairs(of, way, true));
    });
  }

  /** A parapet with its teeth, on a round tower's top. */
  crown(cx, cz, r, y, b, cap) {
    let i = 0;
    const rim = [];
    this.round(cx, cz, r, (x, z, dx, dz, edge) => { if (edge) rim.push([Math.atan2(dz, dx), x, z]); });
    rim.sort((p, q) => p[0] - q[0]);
    for (const [, x, z] of rim) {
      this.set(x, y, z, b);
      if (i++ % 4 < 2) {
        this.set(x, y + 1, z, b);
        if (cap) this.set(x, y + 2, z, slab(cap));
      }
    }
  }

  /**
   * A slender pointed roof on a round tower, a little hollow in its flanks as if it had sagged; its foot stands out over the wall.
   * @return the height of its tip
   */
  spire(cx, cz, r, y, high, { b = PART.roof, over = 1, sag = 1.25, tip = true, hollow = true } = {}) {
    for (let j = 0; j < high; j++) {
      const t = j / high, R = (r + over) * Math.pow(1 - t, sag) - (j === 0 ? 0 : 0.05);
      const next = (r + over) * Math.pow(1 - (j + 1) / high, sag);
      this.round(cx, cz, Math.max(0, R), (x, z, dx, dz) => {
        if (hollow && R > 3.5 && Kit.within(dx, dz, Math.min(R - 2, next - 1.2)) && j > 0) this.set(x, y + j, z, 'air');
        else this.roof(x, y + j, z, b);
      });
    }
    if (tip) this.finial(cx, y + high, cz, Math.max(1, Math.round(high / 9)));
    return y + high;
  }

  /** The gilded point of a roof. */
  finial(x, y, z, n = 1) {
    for (let j = 0; j < n; j++) this.set(x, y + j, z, j === 0 ? 'betternether:cincinnasite_block' : 'betternether:cincinnasite_wall[up=true,north=none,south=none,east=none,west=none,waterlogged=false]');
    this.set(x, y + n, z, 'lightning_rod[facing=up,powered=false,waterlogged=false]');
  }

  /**
   * A steep gabled roof over the box x0..x1, z0..z1 whose eaves lie at y. Its ridge runs along `axis`. Below the roof its two ends
   * are closed with `wall`. @return the ridge's height
   */
  gable(x0, z0, x1, z1, y, { axis = 'z', steep = 1.5, over = 1, wall = PART.wall, b = PART.roof, ends = 'both', hollow = true, ridge = true } = {}) {
    const [p0, p1, q0, q1] = axis === 'z' ? [x0, x1, z0, z1] : [z0, z1, x0, x1], mid = (p0 + p1) / 2, half = (p1 - p0) / 2 + over;
    const put = (p, j, q, kind, what) => {
      const [x, z] = axis === 'z' ? [p, q] : [q, p];
      if (kind === 'roof') this.roof(x, j, z, what); else this.set(x, j, z, what);
    };
    const up = (d) => Math.round((half - d) * steep), top = up((p1 - p0) % 2 ? 0.5 : 0);
    for (let p = p0 - over; p <= p1 + over; p++) {
      const d = Math.abs(p - mid), h = up(d), low = d + 1 > half ? 0 : up(d + 1) + 1;
      for (let q = q0 - over; q <= q1 + over; q++) {
        for (let j = Math.min(low, h); j <= h; j++) put(p, y + j, q, 'roof', b);
        const end = q === q0 || q === q1;
        for (let j = 0; j < Math.min(low, h); j++) {
          if (p < p0 || p > p1 || q < q0 || q > q1) continue;
          const shut = end && (ends === 'both' || ends === 'first' && q === q0 || ends === 'last' && q === q1);
          if (shut) put(p, y + j, q, '', wall); else if (hollow) put(p, y + j, q, '', 'air');
        }
      }
    }
    if (ridge) for (let q = q0 - over; q <= q1 + over; q++) for (const p of (p1 - p0) % 2 ? [Math.floor(mid), Math.ceil(mid)] : [mid]) put(p, y + top + 1, q, '', (q - q0) % 4 === 0 ? post('betternether:cincinnasite_block', '') : slab('betternether:blue_obsidian_bricks'));
    return y + top;
  }

  /** After all roofs stand: their steps become stairs, so that they look sloped from near and from far. */
  soften() {
    const { g, roofs } = this, step = { n: -WIDE, s: WIDE, w: -1, e: 1 }, layer = WIDE * WIDE, todo = [];
    for (let i = 0; i < roofs.length - layer; i++) {
      if (!roofs[i] || g.cells[i + layer]) continue;
      const high = ALL.filter((d) => roofs[i + layer + step[d]]), open = ALL.filter((d) => !g.cells[i + step[d]]);
      if (high.length === 4 || high.length === 0 && !open.length) continue;
      todo.push([i, high, open]);
    }
    for (const [i, high, open] of todo) {
      const name = g.names[g.cells[i]], of = Object.keys(SHAPES).find((k) => (k.includes(':') ? k : 'minecraft:' + k) === name);
      if (!of) continue;
      const put = (b) => { g.cells[i] = g.number(b); };
      if (high.length === 1) put(stairs(of, high[0]));
      else if (high.length === 2 && BACK[high[0]] !== high[1]) {
        // a corner that looks inward: full on two sides
        const f = high.find((d) => high.includes(LEFT[d]));
        put(stairs(of, f, false, 'inner_left'));
      } else if (high.length === 0) {
        const layerUp = i + layer, corner = ALL.find((d) => roofs[layerUp + step[d] + step[LEFT[d]]]);
        if (corner) put(stairs(of, corner, false, 'outer_left'));
        else if (open.length >= 2) put(slab(of));
      }
    }
  }

  /**
   * A window of coloured glass with its own light in it, so that it shines into the night and into its room alike.
   * (x, z) is the middle of its outer face, y its lowest row, `wide` is odd. It ends in a point; a pale frame stands round it.
   */
  window({ x, y, z, dir, wide = 1, high = 3, glass = 'gold', lamp = 'gold', edge = 'warm', frame = PART.trim, deep = 2, stands = true, sill = 'createdeco:long_blue_bricks', name = '', shut = false }) {
    const H = (wide - 1) / 2, half = (k) => wide === 1 ? 0 : Math.min(H, k), cells = [], [right, left] = along(dir);
    const put = (a, j, d, b) => {
      const [X, Z] = at(dir, x, z, a, d);
      this.set(X, y + j, Z, b);
      return [X, y + j, Z];
    };
    for (let j = 0; j < high; j++) {
      const h = half(high - 1 - j);
      for (let a = -H - 1; a <= H + 1; a++) {
        const r = Math.abs(a);
        if (r <= h) {
          const rim = r === h && wide > 1;
          cells.push(put(a, j, 0, GLASS[glass]));
          put(a, j, 1, LAMP[shut ? 'pale' : rim ? edge : lamp]);
          for (let d = 2; d < deep; d++) put(a, j, d, d === deep - 1 ? GLASS[glass] : LAMP[lamp]);
        } else if (r === h + 1 && r <= H) put(a, j, 0, stairs(sill, a < 0 ? left : right, true));
        else if (frame) put(a, j, 0, frame);
      }
    }
    if (frame) {
      put(0, high, 0, frame);
      for (let a = -H - 1; a <= H + 1; a++) {
        if (stands) put(a, -1, -1, stairs(sill, BACK[dir], true));
        put(a, -1, 0, frame);
        if (Math.abs(a) <= Math.max(0, H - 1) || wide === 1) {
          put(a, high, 0, frame);
          if (stands && wide > 1) put(a, high, -1, slab(sill));
        }
      }
      if (stands && wide === 1) put(0, high, -1, slab(sill));
    }
    this.windows.push({ name, x, y, z, dir, wide, high, glass, cells });
    return this.windows[this.windows.length - 1];
  }

  /** A way through a wall with a pointed head; `deep` blocks long from its outer face. */
  arch({ x, y, z, dir, wide = 3, high = 4, deep = 1, frame = PART.trim, of = 'createdeco:long_blue_bricks', stands = false }) {
    const H = (wide - 1) / 2, [right, left] = along(dir);
    for (let d = 0; d < deep; d++) for (let j = 0; j < high; j++) {
      const h = Math.min(H, high - 1 - j + (wide > 5 ? Math.floor((high - 1 - j) / 2) : 0));
      for (let a = -H - 1; a <= H + 1; a++) {
        const [X, Z] = at(dir, x, z, a, d), r = Math.abs(a), rim = d === 0 || d === deep - 1;
        if (r <= h) {
          this.set(X, y + j, Z, 'air');
          if (j < 3) for (const o of rim ? [0, d ? 1 : -1] : [0]) this.keep(...((p) => [p[0], y + j, p[1]])(at(dir, x, z, a, d + o)), 1);
        } else if (r === h + 1 && r <= H) this.set(X, y + j, Z, stairs(of, a < 0 ? left : right, true));
        else if (r === H + 1 && rim && frame) this.set(X, y + j, Z, frame);
      }
    }
    for (const d of [0, deep - 1]) {
      const [X, Z] = at(dir, x, z, 0, d);
      if (frame) this.set(X, y + high, Z, frame);
    }
    if (stands) for (let a = -H - 1; a <= H + 1; a++) {
      const [X, Z] = at(dir, x, z, a, -1);
      this.set(X, y + high, Z, slab(of));
    }
  }

  /** Teeth along a straight wall's edge: from (x0, z0) to (x1, z1), on the height y. */
  teeth(x0, z0, x1, z1, y, b, cap = 'createdeco:long_blue_bricks') {
    const n = Math.max(Math.abs(x1 - x0), Math.abs(z1 - z0)), sx = Math.sign(x1 - x0), sz = Math.sign(z1 - z0);
    for (let i = 0; i <= n; i++) {
      const x = x0 + sx * i, z = z0 + sz * i;
      this.set(x, y, z, b);
      if (i % 4 < 2) {
        this.set(x, y + 1, z, b);
        this.set(x, y + 2, z, slab(cap));
      }
    }
  }

  /** One step of a way that climbs: whoever stands on it stands at `level`, a whole or a half number. Above it three blocks are free. */
  step(x, z, level, of = 'create:cut_andesite_bricks', free = 3) {
    const low = Math.floor(level);
    if (low === level) this.set(x, low - 1, z, of);
    else {
      this.set(x, low, z, slab(of));
      this.set(x, low - 1, z, slab(of, true));
    }
    for (let j = low === level ? 0 : 1; j < free; j++) this.set(x, low + j, z, 'air');
    this.keep(x, low, z, low === level ? 3 : 4);
  }

  /**
   * Stairs along a round wall, in steps of half a block, so that one walks them without a jump. They fill the ring between the radii
   * `rin` and `rout` round (x, z), from the angle `from` at the floor y0 to the angle `to` at the floor y1 (in degrees: 0 east, 90 south,
   * 180 west, 270 north; beyond 360 it goes on round). `flat` are the degrees at both ends that stay level, before the doors.
   */
  flight({ x, z, rin, rout, from, to, y0, y1, flat = [25, 25], of = 'create:cut_andesite_bricks', free = 3, string = false }) {
    const A = Math.abs(to - from), way = Math.sign(to - from), steps = [];
    this.round(x, z, rout, (X, Z, dx, dz) => {
      const d = Math.hypot(dx, dz);
      if (d <= rin) return;
      const t0 = Math.atan2(dz, dx) * 180 / Math.PI;
      for (let k = -1; k <= A / 360 + 1; k++) {
        const a = ((way * (t0 - from)) % 360 + 360) % 360 + 360 * k;
        if (a < -4 || a > A + 4) continue;
        const u = clamp((a - flat[0]) / (A - flat[0] - flat[1]));
        steps.push([y0 + 1 + Math.round(u * (y1 - y0) * 2) / 2, X, Z]);
      }
    });
    steps.sort((p, q) => p[0] - q[0]);
    const before = new Map();
    for (const [, X, Z] of steps) before.set(X + ',' + Z, !this.g.empty(X, y1, Z));
    for (const [level, X, Z] of steps) this.step(X, Z, level, of, free);
    // an inner string with a rail on it, where the middle of the shaft is open
    if (string) this.round(x, z, rin, (X, Z, dx, dz) => {
      if (Math.hypot(dx, dz) <= rin - 1) return;
      const t0 = Math.atan2(dz, dx) * 180 / Math.PI;
      for (let k = -1; k <= A / 360 + 1; k++) {
        const a = ((way * (t0 - from)) % 360 + 360) % 360 + 360 * k;
        if (a < flat[0] || a > A - flat[1]) continue;
        const level = Math.floor(y0 + 1 + (a - flat[0]) / (A - flat[0] - flat[1]) * (y1 - y0));
        this.set(X, level - 1, Z, of);
        this.set(X, level, Z, RAIL);
      }
    });
    // a rail round the hole in the upper floor
    for (const [level, X, Z] of steps) {
      if (level > y1 || !before.get(X + ',' + Z) || !this.g.empty(X, y1, Z)) continue;
      for (const d of ALL) {
        const a = X + OUT[d][0], b = Z + OUT[d][1];
        if (before.has(a + ',' + b) || this.g.empty(a, y1, b) || !this.g.empty(a, y1 + 1, b)) continue;
        this.set(a, y1 + 1, b, RAIL);
      }
    }
  }

  /**
   * A stair tower's stairs from stop to stop: each { y, at: the angle of its door, flat: how many degrees to each side are level }.
   * Between two stops they go round as often as they need to stay gentle. `way` 1 turns from east over south to west.
   */
  spiral({ x, z, rin = 0.5, rout = 2, stops, way = 1, core, of, string }) {
    const gap = 58 / rout, low = stops[0].y;
    if (core) for (let y = low + 1; y <= stops[stops.length - 1].y + 3; y++) this.set(x, y, z, core);
    this.round(x, z, rout, (X, Z, dx, dz) => { if (Math.hypot(dx, dz) > rin) this.set(X, low, Z, PART.floor); });
    let at = stops[0].at;
    for (let i = 1; i < stops.length; i++) {
      const s = stops[i - 1], e = stops[i], flat = [s.flat ?? 30, e.flat ?? 30], need = flat[0] + flat[1] + 2 * (e.y - s.y) * gap;
      let to = e.at;
      while (way * (to - at) < need) to += 360 * way;
      while (way * (to - at) >= need + 360) to -= 360 * way;
      this.flight({ x, z, rin, rout, from: at, to, y0: s.y, y1: e.y, flat, of, string });
      at = to;
    }
    // the last landing reaches a little farther than its door
    const last = stops[stops.length - 1];
    this.round(x, z, rout, (X, Z, dx, dz) => {
      const a = ((way * (Math.atan2(dz, dx) * 180 / Math.PI - at)) % 360 + 360) % 360;
      if (Math.hypot(dx, dz) <= rin || a >= 55) return;
      this.set(X, last.y, Z, PART.floor);
      for (let j = 1; j < 4; j++) this.set(X, last.y + j, Z, 'air');
    });
    if (core) this.set(x, stops[stops.length - 1].y + 1, z, core);
  }

  /** A way through whatever is there, from one place to another: a level floor and free air above it. */
  way(x0, z0, x1, z1, y, { wide = 3, high = 4, floor = PART.floor, frame } = {}) {
    const n = Math.hypot(x1 - x0, z1 - z0), h = wide / 2, cells = [];
    for (let Z = Math.floor(Math.min(z0, z1) - h - 1); Z <= Math.max(z0, z1) + h + 1; Z++) for (let X = Math.floor(Math.min(x0, x1) - h - 1); X <= Math.max(x0, x1) + h + 1; X++) {
      const t = n ? clamp(((X - x0) * (x1 - x0) + (Z - z0) * (z1 - z0)) / (n * n)) : 0, d = Math.hypot(X - x0 - t * (x1 - x0), Z - z0 - t * (z1 - z0));
      if (d <= h) cells.push([X, Z, d]);
      else if (frame && d <= h + 1) for (let j = 1; j <= high + 1; j++) if (!this.g.empty(X, y + j, Z)) this.set(X, y + j, Z, frame);
    }
    for (const [X, Z, d] of cells) {
      this.set(X, y, Z, floor);
      this.keep(X, y + 1, Z, 3);
      for (let j = 1; j <= high; j++) if (!(j === high && wide > 2 && d > h - 0.9)) this.set(X, y + j, Z, 'air');
    }
  }

  /**
   * A bridge or a path in the air along the curve through `points` ([x, z] each), from the level y0 to y1 (where one stands).
   * `deck` is its stone or wood; `rail` stands on both edges.
   */
  bridge({ points, y0, y1, wide = 3, deck = 'create:cut_andesite_bricks', rail = RAIL, sag = 0, free = 4, skip = () => false }) {
    const way = [], near = new Map(), h = wide / 2;
    for (let s = 0; s < points.length - 1; s++) {
      const p = points[Math.max(0, s - 1)], q = points[s], r = points[s + 1], w = points[Math.min(points.length - 1, s + 2)], n = Math.ceil(Math.hypot(r[0] - q[0], r[1] - q[1]) * 4);
      for (let i = 0; i < n + (s === points.length - 2 ? 1 : 0); i++) {
        const t = i / n, c = (k) => 0.5 * (2 * q[k] + (r[k] - p[k]) * t + (2 * p[k] - 5 * q[k] + 4 * r[k] - w[k]) * t * t + (3 * q[k] - p[k] - 3 * r[k] + w[k]) * t * t * t);
        way.push([c(0), c(1)]);
      }
    }
    let long = 0;
    const far = way.map((p, i) => i ? long += Math.hypot(p[0] - way[i - 1][0], p[1] - way[i - 1][1]) : 0);
    way.forEach(([a, b], i) => {
      for (let Z = Math.floor(b - h - 1); Z <= b + h + 1; Z++) for (let X = Math.floor(a - h - 1); X <= a + h + 1; X++) {
        const d = Math.hypot(X - a, Z - b), k = X + ',' + Z;
        if (d <= h && (!near.has(k) || near.get(k)[0] > d)) near.set(k, [d, far[i] / long, X, Z]);
      }
    });
    for (const [d, t, X, Z] of near.values()) {
      if (skip(X, Z)) continue;
      const level = Math.round((y0 + (y1 - y0) * t - sag * Math.sin(t * Math.PI)) * 2) / 2;
      this.step(X, Z, level, deck, free);
      if (rail && d > h - 1 && ALL.some((s) => !near.has((X + OUT[s][0]) + ',' + (Z + OUT[s][1])) && this.g.empty(X + OUT[s][0], Math.ceil(level), Z + OUT[s][1]) && this.g.empty(X + OUT[s][0], Math.ceil(level) - 1, Z + OUT[s][1]))) this.set(X, Math.ceil(level), Z, rail);
    }
    return near;
  }

  /** A straight flight: from (x, z) towards `dir`, `wide` blocks to its right, up from the floor y0 to y1; the ground under it is filled. */
  stair({ x, z, dir, wide = 2, y0, y1, of = 'create:cut_andesite_bricks', fill = true }) {
    const [ox, oz] = OUT[dir], [rx, rz] = OUT[BACK[LEFT[dir]]];
    for (let i = 0; i < y1 - y0; i++) for (let a = 0; a < wide; a++) {
      const X = x + ox * i + rx * a, Z = z + oz * i + rz * a, y = y0 + 1 + i;
      this.set(X, y, Z, stairs(of, dir));
      for (let j = 1; j <= 4; j++) this.set(X, y + j, Z, 'air');
      this.keep(X, y, Z, 4);
      if (i === 0) for (let j = 1; j < 4; j++) this.keep(X - ox * j, y0 + 1, Z - oz * j, 3);
      if (i === y1 - y0 - 1) for (let j = 1; j < 4; j++) this.keep(X + ox * j, y1 + 1, Z + oz * j, 3);
      for (let j = y - 1; fill && j > y0; j--) this.set(X, j, Z, of);
    }
  }

  /** Names a room: what it may become, the middle of its floor, and how far it reaches (a radius, or half its length along x and z). */
  room(name, use, x, y, z, size) {
    this.rooms.push({ name, use, x, y, z, ...(typeof size === 'number' ? { r: size } : { a: size[0], b: size[1] }) });
  }

  /** A chain from one place to another straight below it. */
  chain(x, y0, y1, z) {
    for (let y = Math.min(y0, y1); y <= Math.max(y0, y1); y++) this.add(x, y, z, 'chain[axis=y,waterlogged=false]');
  }
}

module.exports = { Kit, RAIL, at, along, OUT, BACK, LEFT, ALL, hash, FLOOR, LOW };
