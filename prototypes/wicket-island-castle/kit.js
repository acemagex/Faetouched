// The mason's tools: round towers, spires, gables, windows, battlements, stairs. They know shapes and no castle.
// A side of a building is named by the way it looks: 'n', 's', 'e' or 'w'. Along a side runs `a`, into the wall runs `d` (0 is the
// wall's outer face, -1 stands out from it).
'use strict';
const { Grid, WIDE, FLOOR, LOW, HIGH, hash } = require('./grid.js');
const { PART, SHAPES, stairs, slab, post, GLASS, LAMP } = require('./palette.js');

const OUT = { n: [0, -1], s: [0, 1], e: [1, 0], w: [-1, 0] };
const BACK = { n: 's', s: 'n', e: 'w', w: 'e' };
const LEFT = { n: 'w', w: 's', s: 'e', e: 'n' }; // the side to the left of somebody who looks that way
const ALL = ['n', 'e', 's', 'w'];
/** From a side's own measure to the world's. */
const at = (dir, x, z, a, d) => dir === 's' ? [x + a, z - d] : dir === 'n' ? [x + a, z + d] : dir === 'e' ? [x - d, z + a] : [x + d, z + a];
/** The sides along which `a` grows and falls, for a wall that looks to `dir`. */
const along = (dir) => dir === 's' || dir === 'n' ? ['e', 'w'] : ['s', 'n'];

class Kit {
  constructor(grid) {
    this.g = grid;
    this.roofs = new Uint8Array(WIDE * WIDE * HIGH);
    this.windows = [];
  }

  set(x, y, z, b) {
    this.g.set(x, y, z, typeof b === 'function' ? b(x, y, z) : b);
  }

  fill(x, y, z, u, v, w, b) {
    this.g.fill(x, y, z, u, v, w, b);
  }

  clear(x, y, z, u, v, w) {
    this.g.fill(x, y, z, u, v, w, 'air');
  }

  /** Only where nothing stands yet. */
  add(x, y, z, b) {
    if (this.g.empty(x, y, z)) this.set(x, y, z, b);
  }

  roof(x, y, z, b = PART.roof) {
    this.set(x, y, z, b);
    if (Grid.inside(x, y, z)) this.roofs[Grid.at(x, y, z)] = 1;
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
        if (r <= h) this.set(X, y + j, Z, 'air');
        else if (r === h + 1 && r <= H) this.set(X, y + j, Z, stairs(of, a < 0 ? left : right, true));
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

  /** A winding stair in a round shaft of inner radius r (2 or 3), from the floor y0 up to the floor y1, round a post. `turn` is the quarter it starts at. */
  winding(cx, cz, r, y0, y1, { of = 'create:cut_andesite_bricks', core = PART.dark, turn = 0, way = 1 } = {}) {
    // the ring of places round the post, one step each
    const ring = [];
    const rim = r === 2 ? [[2, 0], [2, 1], [1, 2], [0, 2], [-1, 2], [-2, 1], [-2, 0], [-2, -1], [-1, -2], [0, -2], [1, -2], [2, -1]] : [[1, 0], [1, 1], [0, 1], [-1, 1], [-1, 0], [-1, -1], [0, -1], [1, -1]];
    for (const p of rim) ring.push(p);
    const n = ring.length;
    for (let y = y0; y <= y1 + 3; y++) this.set(cx, y, cz, core);
    for (let i = 0; i < y1 - y0; i++) {
      const k = (((turn * n / 4 | 0) + way * i) % n + n) % n, m = (k + way + n) % n, [dx, dz] = ring[k], [ex, ez] = ring[m];
      const dir = Math.abs(ex - dx) >= Math.abs(ez - dz) ? ex > dx ? 'e' : 'w' : ez > dz ? 's' : 'n';
      const y = y0 + 1 + i;
      for (const s of r === 2 ? [1, 0.5] : [1]) {
        const X = cx + Math.round(dx * s), Z = cz + Math.round(dz * s);
        if (X === cx && Z === cz) continue;
        this.set(X, y, Z, stairs(of, dir));
        for (let j = 1; j <= 3; j++) if (!/stairs/.test(this.g.get(X, y + j, Z))) this.set(X, y + j, Z, 'air');
      }
    }
    return ((turn * n / 4 | 0) + way * (y1 - y0)) % n;
  }

  /** A chain from one place to another straight below it. */
  chain(x, y0, y1, z) {
    for (let y = Math.min(y0, y1); y <= Math.max(y0, y1); y++) this.add(x, y, z, 'chain[axis=y,waterlogged=false]');
  }
}

module.exports = { Kit, at, along, OUT, BACK, LEFT, ALL, hash, FLOOR, LOW };
