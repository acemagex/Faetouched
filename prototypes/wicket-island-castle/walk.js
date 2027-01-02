// A walker: follows every way a player can go on foot, without a single jump, from the place of arrival, and says which rooms it
// reached and how much room each has.
//   node prototypes/wicket-island-castle/walk.js [--list]
'use strict';
const { Grid, parse } = require('./grid.js');

const TALL = 1.8, HALF = 0.3, STEP = 0.6;
const THROUGH = /^(air|cave_air|void_air|light|structure_void)$|vine|lichen|_carpet$|torch|short_grass|tall_grass|fern$|flower|tulip|allium|bluet|orchid|daisy|poppy|dandelion|cornflower|lily_of|roots$|sapling|mushroom$|_button$|pressure_plate|sign$|banner|spore_blossom|silk|moss_plant$|spanish_moss|earlight|_door$|fence_gate|rail$|string|tripwire|hydrangea|lavender|torchberry|mushgloom|fiddlehead|creeping_moss|umbrella_moss|filalux|frost_lily|bush$|clover|petals|sprouts|grass$|moss_carpet|glowworm|rose$|lilac|peony|candle/;
const LIQUID = /^(water|lava)$|bubble_column/;

/** What of a block stands in the way: boxes [x0, y0, z0, x1, y1, z1]; undefined for a full block, 'wet' for water. */
function boxes(state) {
  const { id, p } = parse(state);
  if (LIQUID.test(id)) return 'wet';
  if (THROUGH.test(id) && !/grass_block|_block$|mushroom_block|stem$/.test(id)) return [];
  if (/_slab$/.test(id)) return p.type === 'double' ? undefined : p.type === 'top' ? [[0, 0.5, 0, 1, 1, 1]] : [[0, 0, 0, 1, 0.5, 1]];
  if (/_stairs$/.test(id)) {
    const top = p.half === 'top', base = top ? [0, 0.5, 0, 1, 1, 1] : [0, 0, 0, 1, 0.5, 1], a = top ? 0 : 0.5, b = top ? 0.5 : 1;
    const f = { north: [0, 0, 1, 0.5], south: [0, 0.5, 1, 1], west: [0, 0, 0.5, 1], east: [0.5, 0, 1, 1] }[p.facing];
    if (p.shape && p.shape.startsWith('outer')) return [base]; // a little less than it is
    return [base, [f[0], a, f[1], f[2], b, f[3]]];
  }
  if (/_wall$|_fence$|_bars$|_pane$/.test(id)) return [[0.25, 0, 0.25, 0.75, 1.5, 0.75], ...[['north', [0.3, 0, 0, 0.7, 1.5, 0.5]], ['south', [0.3, 0, 0.5, 0.7, 1.5, 1]], ['west', [0, 0, 0.3, 0.5, 1.5, 0.7]], ['east', [0.5, 0, 0.3, 1, 1.5, 0.7]]].filter(([s]) => p[s] && p[s] !== 'none' && p[s] !== 'false').map(([, b]) => b)];
  if (/^chain$|lantern$|^end_rod$|lightning_rod|chandelier/.test(id) && id !== 'sea_lantern') return [[0.3, 0, 0.3, 0.7, 1, 0.7]];
  if (/^farmland$|_path$/.test(id)) return [[0, 0, 0, 1, 0.9375, 1]];
  return undefined;
}

class Walker {
  constructor(grid) {
    this.g = grid;
    this.kinds = grid.names.map(boxes);
    this.seen = new Map(); // place -> heights
  }

  kind(x, y, z) {
    return Grid.inside(x, y, z) ? this.kinds[this.g.cells[Grid.at(x, y, z)]] : [];
  }

  /** Where one stands at (x, z) when one comes from the height h: undefined if it is no step away, or no room is there. */
  stand(x, z, h) {
    const x0 = x - HALF, x1 = x + HALF, z0 = z - HALF, z1 = z + HALF, hits = [];
    for (let Y = Math.floor(h) - 2; Y <= Math.floor(h + STEP + TALL); Y++) for (let Z = Math.floor(z0); Z <= Math.floor(z1); Z++) for (let X = Math.floor(x0); X <= Math.floor(x1); X++) {
      const k = this.kind(X, Y, Z);
      if (k === undefined) hits.push([Y, Y + 1]);
      else if (k === 'wet') hits.push([Y, Y + 1, 1]);
      else for (const b of k) if (X + b[0] < x1 && X + b[3] > x0 && Z + b[2] < z1 && Z + b[5] > z0) hits.push([Y + b[1], Y + b[4]]);
    }
    let floor = -99, wet = false;
    for (const [, t, w] of hits) if (t <= h + STEP + 1e-6 && t > floor) { floor = t; wet = !!w; }
    if (floor < h - STEP - 1e-6 || wet) return undefined;
    for (const [b, t] of hits) if (t > floor + 1e-6 && b < floor + TALL - 1e-6) return undefined;
    return floor;
  }

  static key(i, j) {
    return (i + 1000) * 4096 + j + 1000;
  }

  /** Where one can walk, roughly: the middles of the squares of eight by eight blocks that hold such a place. */
  squares() {
    const all = new Set();
    for (const k of this.seen.keys()) all.add(Math.round((Math.floor(k / 4096) - 1000) / 16) + ',' + Math.round((k % 4096 - 1000) / 16));
    return [...all].map((s) => s.split(',').map((v) => 8 * v));
  }

  /** Goes everywhere from (x, y, z), in half blocks. */
  walk(x, y, z) {
    const i0 = Math.round(x * 2), j0 = Math.round(z * 2), h0 = this.stand(i0 / 2, j0 / 2, y);
    if (h0 === undefined) throw new Error(`nobody can stand at ${x} ${y} ${z}`);
    const queue = [[i0, j0, h0]];
    const note = (i, j, h) => {
      const k = Walker.key(i, j), l = this.seen.get(k);
      if (l && l.includes(h)) return false;
      if (l) l.push(h); else this.seen.set(k, [h]);
      return true;
    };
    note(i0, j0, h0);
    while (queue.length) {
      const [i, j, h] = queue.pop();
      for (const [a, b] of [[1, 0], [-1, 0], [0, 1], [0, -1]]) {
        const n = this.stand((i + a) / 2, (j + b) / 2, h);
        if (n !== undefined && note(i + a, j + b, n)) queue.push([i + a, j + b, n]);
      }
    }
    return this;
  }

  /** Whether the walker stood on the block (x, y, z), or on something low on it. */
  on(x, y, z) {
    const l = this.seen.get(Walker.key(x * 2 + 1, z * 2 + 1));
    return !!l && l.some((h) => h >= y + 0.9 && h < y + 2);
  }

  /** A place outside: how many blocks of it one can stand on, a little up or down. */
  around(p) {
    let floor = 0;
    for (let z = p.z - p.r; z <= p.z + p.r; z++) for (let x = p.x - p.r; x <= p.x + p.r; x++) {
      const l = Math.hypot(x - p.x, z - p.z) <= p.r + 0.35 && this.seen.get(Walker.key(x * 2 + 1, z * 2 + 1));
      if (l && l.some((h) => Math.abs(h - p.y - 1) < 3)) floor++;
    }
    return floor;
  }

  /** What a room offers: how many blocks of its floor one can stand on, and how high it is over most of them. */
  measure(r, lit) {
    const a = r.r ?? r.a, b = r.r ?? r.b;
    let floor = 0;
    const highs = [], lights = [];
    for (let z = Math.floor(r.z - b); z <= r.z + b; z++) for (let x = Math.floor(r.x - a); x <= r.x + a; x++) {
      if (r.r && Math.hypot(x - r.x, z - r.z) > r.r + 0.35 || !this.on(x, r.y, z)) continue;
      floor++;
      let h = 1;
      while (h < 60 && this.kind(x, r.y + h, z) !== undefined) h++;
      highs.push(h - 1);
      if (lit) { const i = Grid.at(x, r.y + 1, z); lights.push(Math.max(lit.block[i], lit.sky[i] * 0.3)); }
    }
    return { floor, high: highs.sort((p, q) => p - q)[highs.length >> 1] || 0, light: lights.sort((p, q) => p - q)[lights.length >> 1] || 0 };
  }
}

function main() {
  const t = Date.now(), { grid, kit } = require('./see.js').make(), w = new Walker(grid).walk(0.5, 101, 6.5);
  let bad = 0;
  const rows = kit.rooms.map((r) => ({ ...r, ...w.measure(r) }));
  for (const r of rows) if (!r.floor) { bad++; console.log(`not reached: ${r.name} (${r.x} ${r.y} ${r.z})`); }
  for (const p of kit.places) {
    p.floor = w.around(p);
    if (!p.floor) { bad++; console.log(`not reached: ${p.name} (${p.x} ${p.y} ${p.z})`); }
  }
  if (process.argv.includes('--list')) for (const p of kit.places) console.log(`${String(p.floor).padStart(5)} blocks  y ${p.y}  ${p.name}: ${p.use}`);
  if (process.argv.includes('--list')) for (const r of rows) console.log(`${String(r.floor).padStart(5)} blocks ${String(r.high).padStart(3)} high  y ${r.y}  ${r.name}: ${r.use}`);
  console.log(`${rows.length} rooms, ${kit.places.length} places outside, ${bad} not reached; ${Math.round(w.seen.size / 4)} blocks of ways; ${Date.now() - t} ms`);
  if (bad) process.exitCode = 1;
}

module.exports = { Walker, boxes };
if (require.main === module) main();
