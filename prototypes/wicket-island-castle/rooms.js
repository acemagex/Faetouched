// What the rooms look like from inside: floors, vaults, beams, window bays, lamps, and a little furniture along the walls. The
// middle of every room stays free: that is where characters and showpieces go later.
'use strict';
const { Grid, WIDE, parse, hash, hash3, noise, clamp } = require('./grid.js');
const { PART, stairs, slab, post, GLASS, LAMP } = require('./palette.js');
const { RAIL, OUT, BACK, ALL, at } = require('./kit.js');
const { G, WALL, ROUND, TALL } = require('./castle.js');
const { LEAF } = require('./green.js');
const piece = require('./pieces.js');
const { signOf, Space, gallery, organ } = require('./signs.js');
const { galleries } = require('./galleries.js');
const wild = require('./wild.js');

const LB = 'createdeco:long_blue_bricks', GOLD = 'betternether:cincinnasite_block', CHAIN = 'chain[axis=y,waterlogged=false]';
const KEEPS = '[distance=1,persistent=true,waterlogged=false]';
const FULL = { n: 'north', s: 'south', e: 'east', w: 'west' };
const LANTERN = (hanging) => `lantern[hanging=${hanging},waterlogged=false]`;
/** Candles on a wall; `dir` is the side the wall is on. */
const SCONCE = (dir, n = 2) => `suppsquared:gold_candle_holder[face=wall,facing=${FULL[BACK[dir]]},candles=${n},lit=true,waterlogged=false]`;
const CANDLES = (n = 3) => `suppsquared:gold_candle_holder[face=floor,facing=north,candles=${n},lit=true,waterlogged=false]`;
const CHANDELIER = 'betterend:gold_chandelier[facing=down]';
const log = (wood, axis) => `${wood}[axis=${axis}]`;

const isAir = (kit, x, y, z) => kit.g.empty(x, y, z);
const OPEN = /air$|vine|carpet|light$|candle|lantern|chandelier/;
/** Whether a block is a plain wall: whole, and neither glass nor lamp. */
const plain = (kit, x, y, z) => {
  const n = kit.g.get(x, y, z);
  return !isAir(kit, x, y, z) && !/_slab|_stairs|_wall\[|_fence|glass|froglight|shroomlight|lantern|candle|water|vine|leaves|chain|chandelier|carpet|light\[|bars|banner|rod/.test(n);
};

/** Every window gets its inner side: a bay of the same glass with a pale frame, so that no bare lamp looks into a room. */
function bays(kit) {
  for (const w of kit.windows) {
    if (/far|rose/.test(w.name)) continue;
    const left = w.cells.filter(([x, y, z]) => /glass/.test(kit.g.get(x, y, z)));
    if (left.length < w.cells.length * 0.8) {
      w.shut = true;
      for (const [x, y, z] of left) for (let d = 0; d < 4; d++) {
        const [u, v] = [x - OUT[w.dir][0] * d, z - OUT[w.dir][1] * d];
        if (/glass|froglight|shroomlight/.test(kit.g.get(u, y, v))) kit.set(u, y, v, d ? PART.main : PART.wall);
      }
      continue;
    }
    for (const [x, y, z] of left) if (!/froglight|shroomlight|glass/.test(kit.g.get(x - OUT[w.dir][0], y, z - OUT[w.dir][1]))) kit.set(x, y, z, LAMP.gold);
    const put = new Map(), key = (a, j, d) => `${a},${j},${d}`;
    let ok = true;
    for (let j = 0; j < w.high; j++) for (let a = -2; a <= 2; a++) {
      const [x, z] = at(w.dir, w.x, w.z, a, 0);
      if (!w.cells.some(([p, q, r]) => p === x && q === w.y + j && r === z)) continue;
      // the first free place behind the lamp
      for (let d = 1; d < 6; d++) {
        const [u, v] = at(w.dir, w.x, w.z, a, d), y = w.y + j;
        if (kit.isInner(u, y, v) && isAir(kit, u, y, v)) {
          const [lx, lz] = at(w.dir, w.x, w.z, a, d - 1);
          if (/froglight|shroomlight/.test(kit.g.get(lx, y, lz))) put.set(key(a, j, d), [u, y, v, a, j, d]);
          break;
        }
        if (!/froglight|shroomlight/.test(kit.g.get(u, y, v))) break;
      }
    }
    if (!put.size) continue;
    const cells = [...put.values()], deep = Math.max(...cells.map((c) => c[5]));
    // where a stair runs past, the lamp stays bare
    for (const [u, , v] of cells) for (let y = w.y - 2; y < w.y + w.high; y++) if (/slab|stairs|_wall\[/.test(kit.g.get(u, y, v))) ok = false;
    if (!ok) continue;
    const frame = (a, j, d, b) => {
      const [u, v] = at(w.dir, w.x, w.z, a, d);
      if (!put.has(key(a, j, d)) && kit.isInner(u, w.y + j, v) && isAir(kit, u, w.y + j, v)) kit.set(u, w.y + j, v, b);
    };
    for (const [u, y, v] of cells) kit.set(u, y, v, GLASS[w.glass] || GLASS.gold);
    const H = (w.wide - 1) / 2;
    for (let a = -H - 1; a <= H + 1; a++) {
      for (let j = -1; j <= w.high; j++) if (Math.abs(a) <= H || j < w.high) frame(a, j, deep, Math.abs(a) > H || j >= 0 && j < w.high ? PART.trim : j < 0 ? PART.trim : stairs(LB, w.dir, true));
      // down to the floor
      for (let j = -2; j > -5; j--) {
        const [u, v] = at(w.dir, w.x, w.z, a, deep);
        if (!kit.isInner(u, w.y + j, v) || !isAir(kit, u, w.y + j, v) || w.y + j < w.y - 2) break;
        kit.set(u, w.y + j, v, PART.main);
      }
    }
  }
}

/** The free floor of a room: its columns, each with the height of its ceiling. */
function floorOf(kit, r) {
  const A = r.r ?? r.a, B = r.r ?? r.b, cells = new Map();
  for (let z = Math.floor(r.z - B); z <= Math.ceil(r.z + B); z++) for (let x = Math.floor(r.x - A); x <= Math.ceil(r.x + A); x++) {
    if (r.r && Math.hypot(x - r.x, z - r.z) > r.r + 0.35) continue;
    if (isAir(kit, x, r.y, z) || !isAir(kit, x, r.y + 1, z) || !isAir(kit, x, r.y + 2, z) || /slab|stairs|water/.test(kit.g.get(x, r.y, z))) continue;
    let h = 2;
    while (h < 40 && isAir(kit, x, r.y + h + 1, z)) h++;
    cells.set(x + ',' + z, { x, z, h });
  }
  return cells;
}

/** Places along the walls where something may stand: a whole wall behind, no door and no stair near. */
function slots(kit, r, cells) {
  const near = new Set(), out = [], y = r.y;
  for (const c of cells.values()) for (const d of ALL) {
    const x = c.x + OUT[d][0], z = c.z + OUT[d][1];
    if (cells.has(x + ',' + z) || plain(kit, x, y + 1, z)) continue;
    for (let b = -2; b <= 2; b++) for (let a = -2; a <= 2; a++) near.add((c.x + a) + ',' + (c.z + b));
  }
  for (const c of cells.values()) {
    if (near.has(c.x + ',' + c.z)) continue;
    const d = ALL.find((s) => [1, 2, 3].every((j) => plain(kit, c.x + OUT[s][0], y + j, c.z + OUT[s][1])));
    if (d) out.push({ x: c.x, z: c.z, d, turn: Math.atan2(c.z - r.z, c.x - r.x) });
  }
  return out.sort((p, q) => p.turn - q.turn);
}

const WOODS = {
  dark: ['dark_oak_planks', 'dark_oak_log', 'dark_oak'], warm: ['spruce_planks', 'stripped_spruce_log', 'spruce'], blue: ['biomesoplenty:umbran_planks', 'dark_oak_log', 'dark_oak'], black: ['biomeswevegone:ebony_planks', 'dark_oak_log', 'dark_oak'],
};
/** What stands along the walls of a room, by what it may become: each a pile of blocks from the floor up. `D` is the way into the room. */
const shelf = (b) => () => [b, b, b, 'dark_oak_slab[type=bottom,waterlogged=false]'];
const bench = (b, on) => () => on ? [b, on] : [b];
const seat = (s) => [`dark_oak_stairs[facing=${FULL[s.d]},half=bottom,shape=straight,waterlogged=false]`];
const pot = (p) => () => [PART.trim(), p];
const bush = (leaf) => (s, y) => ['composter[level=8]', leaf(s.x, y, s.z) + KEEPS];
const THEMES = {
  books: { wood: 'dark', props: [shelf('biomeswevegone:ebony_bookshelf'), shelf('twilightforest:canopy_bookshelf'), shelf('bookshelf'), bench('dark_oak_planks', CANDLES(3)), seat] },
  craft: { wood: 'warm', props: [bench('crafting_table'), bench('smithing_table'), bench('spruce_planks', CANDLES(2)), bench('fletching_table'), bench('stonecutter[facing=north]'), () => ['hay_block[axis=y]', 'hay_block[axis=x]'], seat] },
  art: { wood: 'dark', props: [bench('loom[facing=north]'), bench('cartography_table'), pot('potted_cornflower'), () => ['blue_wool', 'light_blue_wool', 'white_wool'], bench('dark_oak_planks', CANDLES(3)), seat] },
  plants: { wood: 'warm', props: [bush(LEAF.deep), bush(LEAF.moon), pot('potted_fern'), pot('potted_blue_orchid'), bench('spruce_planks', 'potted_azalea_bush'), bush(LEAF.violet), seat] },
  food: { wood: 'warm', props: [() => ['spruce_planks', 'cake[bites=0]'], bench('smooth_stone', CANDLES(2)), () => ['hay_block[axis=y]'], bench('water_cauldron[level=3]'), () => ['farmersdelight:carrot_crate', 'farmersdelight:potato_crate'], () => ['farmersdelight:beetroot_crate'], seat] },
  stars: { wood: 'blue', props: [shelf('biomeswevegone:ebony_bookshelf'), bench('lapis_block', CANDLES(3)), bench('amethyst_block', 'amethyst_cluster[facing=up,waterlogged=false]'), bench('dark_oak_planks', CANDLES(2)), seat] },
  rest: { wood: 'blue', props: [() => ['blue_wool'], pot('potted_allium'), bench('dark_oak_planks', CANDLES(2)), () => ['light_blue_wool', 'blue_carpet'], shelf('twilightforest:canopy_bookshelf'), seat] },
  guard: { wood: 'dark', props: [bench('smithing_table'), bench('grindstone[face=floor,facing=north]'), bench('anvil[facing=north]'), () => ['spruce_planks', 'spruce_planks'], bench('dark_oak_planks', CANDLES(2)), seat] },
  stone: { wood: 'dark', props: [pot('potted_fern'), bench('chiseled_stone_bricks', CANDLES(3)), seat] },
};
const themeOf = (r) => {
  const t = (r.name + ' ' + r.use).toLowerCase();
  for (const [k, re] of [['books', /book|librar|archive|map|lore|enchant/], ['food', /kitchen|tavern|brew|mill|grain|honey|casks|food/], ['plants', /garden|plant|herb|green|grotto|bee/], ['stars', /star|astronom|observ|alchem|gem|storm|sickle/],
    ['rest', /bed|guest|dream|quiet|loft|portrait|picture|music|nest/], ['guard', /guard|watch|lookout|armour|smith|forge|bell/], ['art', /weav|paint|potter|clay|lantern|toy|trade|glass|common/], ['craft', /clock|gear|stone|bench|machine|workshop|cut/]]) if (re.test(t)) return k;
  return 'stone';
};

/** What the walls of a room are lined with: below, above, the posts between, and whether cloth hangs there. */
const LINING = {
  books: { low: 'dark_oak_planks', wall: 'create:cut_asurine_bricks', post: 'dark_oak_log[axis=y]' },
  craft: { low: 'spruce_planks', wall: 'create:cut_calcite_bricks', post: 'stripped_spruce_log[axis=y]' },
  art: { low: 'dark_oak_planks', wall: 'regions_unexplored:chalk_bricks', post: 'dark_oak_log[axis=y]', cloth: 'blue_wool' },
  plants: { low: 'mossy_stone_bricks', wall: 'create:small_calcite_bricks', post: 'createdeco:long_blue_bricks' },
  food: { low: 'spruce_planks', wall: 'create:cut_calcite_bricks', post: 'dark_oak_log[axis=y]' },
  stars: { low: 'create:polished_cut_asurine', wall: 'createdeco:blue_bricks', post: 'createdeco:long_blue_bricks', cloth: 'blue_wool' },
  rest: { low: 'biomesoplenty:umbran_planks', wall: 'create:small_calcite_bricks', post: 'createdeco:long_blue_bricks', cloth: 'light_blue_wool' },
  guard: { low: 'create:cut_deepslate_bricks', wall: 'create:small_andesite_bricks', post: 'createdeco:long_blue_bricks', cloth: 'blue_wool' },
  stone: { low: 'create:cut_asurine_bricks', wall: 'create:cut_andesite_bricks', post: 'createdeco:long_blue_bricks' },
};
/** Lines the walls, one block deep, and only where another block lies behind: the outside never changes. */
function line(kit, r, cells, theme, high, own) {
  const L = own?.line || LINING[theme];
  for (const c of cells.values()) for (const d of ALL) {
    const x = c.x + OUT[d][0], z = c.z + OUT[d][1], k = ((x + z) % 6 + 6) % 6;
    if (cells.has(x + ',' + z)) continue;
    for (let j = 1; j <= high; j++) {
      const y = r.y + j, n = kit.g.get(x, y, z);
      if (!plain(kit, x, y, z) || /long_blue|cincinnasite|polished_deepslate|log|planks|shelf/.test(n) || isAir(kit, x + OUT[d][0], y, z + OUT[d][1]) || kit.isInner(x, y, z) || kit.isRoof(x, y, z) || kit.isRoof(x + OUT[d][0], y, z + OUT[d][1])) continue;
      kit.set(x, y, z, j === high ? (k === 3 ? GOLD : PART.trim) : j < 3 ? L.low : k === 0 ? L.post : L.cloth && high > 5 && k === 3 && j < 6 ? (j === 3 ? 'yellow_wool' : L.cloth) : L.wall);
    }
  }
}

/** The pattern in the middle of a round floor: tiles, a star, or a compass. */
function medal(kind, dx, dz) {
  const a = Math.abs(dx), b = Math.abs(dz), m = Math.max(a, b), l = Math.min(a, b), d = Math.hypot(a, b);
  if (d < 0.6) return 'betternether:cincinnasite_tile_small';
  if (kind === 0) return d <= 2.4 ? 'bits_n_bobs:asurine_tiles' : d <= 3.3 ? 'create:polished_cut_calcite' : undefined;
  if (kind === 1) return a + b <= 2 || m <= 1 ? 'create:polished_cut_calcite' : a + b <= 4 && (l === 0 || m <= 3) || m <= 2 ? 'create:polished_cut_asurine' : a + b <= 5 && m <= 4 && l <= 2 ? 'create:polished_cut_calcite' : undefined;
  return l === 0 && m <= 4 ? 'create:polished_cut_calcite' : a === b && m <= 2 ? 'betternether:cincinnasite_tile_small' : d <= 3.3 ? 'bits_n_bobs:asurine_tiles' : undefined;
}

/** Lays a floor: a pale edge, the room's own wood or stone, a round or a square in its middle. */
function pave(kit, r, cells, theme, kind, n = 0, own) {
  const wood = WOODS[own?.wood || THEMES[theme].wood][0], A = r.r ?? r.a, B = r.r ?? r.b;
  for (const c of cells.values()) {
    const dx = c.x - r.x, dz = c.z - r.z, d = r.r ? Math.hypot(dx, dz) : Math.max(Math.abs(dx) - (A - Math.min(A, B)), Math.abs(dz) - (B - Math.min(A, B))), in1 = (r.r ?? Math.min(A, B)) - d;
    let b = kind === 'stone' ? PART.floor(c.x, r.y, c.z) : wood;
    if (in1 < 0.8) b = kind === 'stone' ? 'create:polished_cut_asurine' : 'create:cut_andesite_bricks';
    else if (r.r && medal(n % 3, Math.round(dx), Math.round(dz))) b = medal(n % 3, Math.round(dx), Math.round(dz));
    else if (!r.r && /books|rest|art|stars/.test(theme) && Math.abs(dx) < A * 0.55 && Math.abs(dz) < B * 0.5) b = Math.abs(dx) > A * 0.55 - 1 || Math.abs(dz) > B * 0.5 - 1 ? 'yellow_wool' : 'blue_wool';
    else if (r.r > 10 && Math.abs(d - r.r * 0.55) < 0.6) b = 'create:polished_cut_asurine';
    if (own?.floor && in1 >= 0.8) b = own.floor(Math.round(dx), Math.round(dz), Math.hypot(dx, dz), r.r ?? Math.min(A, B)) || b;
    kit.set(c.x, r.y, c.z, b);
  }
}

/** Lights on long chains under a roof. */
function spireLights(kit, r) {
  const far = (r.r ?? Math.min(r.a, r.b)) * 0.55, at = [[0, 0, 5]];
  for (const [a, b] of [[1, 1], [-1, 1], [1, -1], [-1, -1]]) at.push([Math.round(a * far * 0.75), Math.round(b * far * 0.75), 4]);
  for (const [a, b, low] of at) {
    const x = Math.round(r.x) + a, z = Math.round(r.z) + b;
    let top = r.y + 1;
    while (isAir(kit, x, top, z) && top < r.y + 45) top++;
    if (top < r.y + 5 || top >= r.y + 45 || isAir(kit, x, top, z)) continue;
    const y = Math.min(top - 1, r.y + low + (a ? Math.floor(3 * hash(x, z, 305)) : 1));
    for (let j = y + 1; j < top; j++) kit.set(x, j, z, CHAIN);
    kit.set(x, y, z, a ? LANTERN(true) : CHANDELIER);
    if (!a && top - y > 10) { kit.set(x, y + 6, z, GOLD); for (const d of ALL) if (isAir(kit, x + OUT[d][0], y + 6, z + OUT[d][1])) kit.set(x + OUT[d][0], y + 6, z + OUT[d][1], slab(GOLD)), kit.set(x + OUT[d][0], y + 7, z + OUT[d][1], CANDLES(3)); }
  }
}

/** Beams under a flat ceiling, and what hangs from them. */
function beams(kit, r, cells, theme, own) {
  const wood = WOODS[THEMES[theme].wood][1], levels = [...cells.values()].map((c) => c.h).sort((a, b) => a - b), h = levels[levels.length >> 1];
  if (!h || h < 5 || h > 20 || [...cells.values()].filter((c) => c.h === h).length < cells.size * 0.35) {
    if (own?.hang) own.hang(new Space(kit, r, cells));
    else spireLights(kit, r);
    return h || 0;
  }
  const roomy = h > 5, flat = (c) => c.h === h, y = r.y + h - (roomy ? 1 : 0), top = { dark: 'dark_oak_planks', warm: 'dark_oak_planks', blue: 'biomeswevegone:ebony_planks', black: 'biomeswevegone:ebony_planks' }[THEMES[theme].wood];
  if (roomy) for (const c of cells.values()) if (flat(c)) kit.set(c.x, r.y + h, c.z, own?.top ? own.top(c.x - Math.round(r.x), c.z - Math.round(r.z)) : top);
  if (own?.hang && own.beams === false) {
    own.hang(new Space(kit, r, cells));
    return h;
  }
  const long = r.r ? 0 : r.a >= r.b;
  const put = (c, axis) => { if (flat(c)) kit.set(c.x, y, c.z, log(wood, axis)); };
  for (const c of cells.values()) {
    const dx = c.x - Math.round(r.x), dz = c.z - Math.round(r.z);
    if (r.r) {
      if (dx === 0) put(c, 'z'); else if (dz === 0) put(c, 'x');
      else if (r.r > 10 && (dx === dz || dx === -dz)) put(c, 'x');
    } else if (long ? dx % 4 === 0 : dz % 4 === 0) put(c, long ? 'z' : 'x');
  }
  // brackets where a beam meets the wall
  for (const c of cells.values()) {
    if (!flat(c) || !/log/.test(kit.g.get(c.x, y, c.z))) continue;
    const d = ALL.find((s) => plain(kit, c.x + OUT[s][0], y - 1, c.z + OUT[s][1]));
    if (d && isAir(kit, c.x, y - 1, c.z)) kit.set(c.x, y - 1, c.z, `${WOODS[THEMES[theme].wood][2]}_stairs[facing=${FULL[d]},half=top,shape=straight,waterlogged=false]`);
  }
  if (own?.hang) {
    own.hang(new Space(kit, r, cells));
    return h;
  }
  const hang = (x, z, n) => {
    const c = cells.get(x + ',' + z);
    if (!c || !flat(c)) return;
    for (let j = 1; j < n; j++) kit.set(x, y - j, z, CHAIN);
    kit.set(x, y - n, z, h > 5 ? CHANDELIER : LANTERN(true));
  };
  if (r.r) {
    hang(Math.round(r.x), Math.round(r.z), h > 9 ? 4 : h > 6 ? 2 : 1);
    if (r.r > 10) for (let i = 0; i < 8; i++) {
      const t = i * Math.PI / 4, m = r.r * 0.55, p = i % 2 ? Math.round(m * 0.7071) : Math.round(m);
      hang(Math.round(r.x) + Math.round(Math.sign(Math.round(Math.cos(t) * 9)) * p), Math.round(r.z) + Math.round(Math.sign(Math.round(Math.sin(t) * 9)) * p), 3);
    }
  } else for (let i = -8; i <= 8; i++) if (i % 2 === 0) hang(Math.round(r.x) + (long ? i * 4 : 0), Math.round(r.z) + (long ? 0 : i * 4), h > 9 ? 3 : 1);
  return h;
}

/** One room, by its theme. */
function furnish(kit, r, n, { floor = 'wood', props = 0.5, ceiling = true, stage = 'all' } = {}) {
  const own = signOf(r), theme = themeOf(r), cells = floorOf(kit, r), all = slots(kit, r, cells), kinds = own?.things || THEMES[theme].props;
  const mid = [...cells.values()].map((c) => c.h).sort((a, b) => a - b)[cells.size >> 1] || 5;
  if (stage !== 'things') {
    line(kit, r, cells, theme, mid > 14 ? 9 : mid > 5 ? mid - 1 : Math.max(4, mid), own);
    if (floor) pave(kit, r, cells, theme, floor, n, own);
  }
  if (stage === 'floor') return;
  if (ceiling) beams(kit, r, cells, theme, own);
  if (own?.pictures) gallery(kit, r, all, whole(kit), own.pictures);
  if (own?.organ) organ(kit, r, all, mid);
  const list = all.filter((s) => !s.taken);
  let i = 0;
  while (i < list.length) {
    // a group of the same kind, then a gap with a light in its middle
    const long = 1 + Math.floor(hash(i, n, 301) * 3), what = kinds[Math.floor(hash(i, n, 302) * kinds.length)], gap = 1 + Math.round((1 - props) * 4 * hash(i, n, 303));
    for (let k = 0; k < long && i < list.length; k++, i++) {
      const s = list[i], pile = what(s, r.y + 1);
      pile.forEach((b, j) => { if (isAir(kit, s.x, r.y + 1 + j, s.z)) kit.set(s.x, r.y + 1 + j, s.z, turned(b, s.d)); });
    }
    for (let k = 0; k < gap && i < list.length; k++, i++) if (k === gap >> 1 && isAir(kit, list[i].x, r.y + 3, list[i].z)) kit.set(list[i].x, r.y + 3, list[i].z, SCONCE(list[i].d));
  }
}
/** A wall with nothing in it, into which a picture can go. */
const whole = (kit) => (x, y, z) => plain(kit, x, y, z) && !kit.isInner(x, y, z) && !kit.isRoof(x, y, z);
/** A block that looks somewhere looks into the room. */
const turned = (b, d) => /^(loom|stonecutter|grindstone|anvil)/.test(b) ? b.replace('facing=north', 'facing=' + FULL[/anvil/.test(b) ? { n: 'e', s: 'w', e: 's', w: 'n' }[d] : BACK[d]]) : b;

/** The great hall: a starry vault on pale ribs, clustered shafts, balconies, crowns of candles, and the wall with the door. */
function hall(kit) {
  const S = 33, bay = (z) => ((z - 1.5) % 7 + 7) % 7 - 3.5; // 0 in the middle of a bay
  const arcs = (x, z) => [128 - 9 * Math.pow(Math.min(1, Math.abs(x) / 8.6), 1.9), 128 - 9 * Math.pow(Math.min(1, Math.abs(bay(z)) / 3.6), 1.9)];
  for (let z = 0; z <= S; z++) for (let x = -8; x <= 8; x++) {
    const [a, b] = arcs(x, z), v = Math.round(Math.max(a, b)), rib = Math.abs(bay(z)) > 2.9 || Math.abs(a - b) < 0.75 || x === 0;
    for (let y = v; y <= 128; y++) kit.set(x, y, z, y === v && rib ? PART.trim : y <= v + 1 ? 'create:cut_asurine' : PART.main);
    if (!rib && hash(x + 50, z, 311) < 0.16) kit.set(x, v - 1, z, 'end_rod[facing=down]');
  }
  for (const s of [-1, 1]) {
    for (let z = 1.5; z <= 30; z += 7) for (const k of [0, 1]) {
      const c = Math.floor(z) + k;
      for (let y = G + 1; y <= 121; y++) if (isAir(kit, s * 8, y, c)) kit.set(s * 8, y, c, y === G + 1 || y === 108 || y === 116 ? PART.pale : PART.trim);
      kit.set(s * 7, G + 1, c, stairs(LB, s < 0 ? 'w' : 'e'));
      for (const y of [108, 116]) kit.set(s * 7, y, c, stairs(LB, s < 0 ? 'w' : 'e', true));
      kit.set(s * 7, 105, c, k ? SCONCE(s < 0 ? 'w' : 'e', 3) : 'air');
      if (k) kit.set(s * 7, 113, c, SCONCE(s < 0 ? 'w' : 'e', 3));
    }
    // a band of blue and gold over the gallery
    for (let z = 0; z <= S; z++) for (const [y, b] of [[116, PART.trim], [117, z % 7 === 5 ? GOLD : 'create:polished_cut_asurine'], [118, PART.trim]]) if (!isAir(kit, s * 9, y, z) && isAir(kit, s * 8, y, z)) kit.set(s * 9, y, z, b);
    // leaves over the balustrade, here and there down to the arches
    for (let z = 2; z <= 31; z++) {
      const n = noise(z + 40 + s * 50, 9, 3.5, 312), long = Math.round((n - 0.4) * 12);
      for (let j = 0; j < long; j++) if (isAir(kit, s * 8, 109 - j, z)) kit.set(s * 8, 109 - j, z, (n > 0.66 ? LEAF.moon : LEAF.deep)(s * 8, 109 - j, z) + KEEPS);
    }
    // the aisles: a low vault of beams, lanterns
    for (const y of [G, 108]) for (let z = 2; z <= 31; z++) for (let x = 11; x <= 14; x++) {
      let top = y + 1;
      while (isAir(kit, s * x, top, z) && top < y + 14) top++;
      if ((z + 2) % 7 < 2) { if (top - y > 4) kit.set(s * x, top - 1, z, PART.trim); } else if (x === 12 && z % 7 === 5) kit.set(s * x, top - 1, z, LANTERN(true));
      kit.set(s * x, y, z, (z + 2) % 7 < 2 ? 'create:polished_cut_asurine' : PART.floor(s * x, y, z));
    }
  }
  // the way from the gate to the door: pale and blue, with lights sunk into it
  for (let z = 0; z <= 46; z++) for (let x = -8; x <= 8; x++) {
    if (isAir(kit, x, G, z) || z > 43 && Math.abs(x) > 3) continue;
    const a = Math.abs(x), lit = a === 0 && z % 4 === 2, moss = a > 3 && noise(x + 90, z + 90, 4, 313) + a * 0.04 > 0.93;
    kit.set(x, G, z, lit ? GLASS.pale : a === 0 ? 'create:polished_cut_calcite' : a === 1 ? 'bits_n_bobs:asurine_tiles' : a === 2 ? 'create:polished_cut_calcite' : moss ? 'moss_block' : PART.floor(x, G, z));
    kit.set(x, G - 1, z, lit ? LAMP.pale : PART.foot);
  }
  // crowns of candles on long chains
  for (const [z, y] of [[12, 115], [19, 117], [26, 114]]) {
    let top = y + 1;
    while (isAir(kit, 0, top, z) && top < 130) kit.set(0, top++, z, CHAIN);
    for (let b = -2; b <= 2; b++) for (let a = -2; a <= 2; a++) {
      const d = Math.hypot(a, b);
      if (d > 2.3 || d < 1.5) continue;
      kit.set(a, y, z + b, slab(GOLD));
      if (d > 1.5) kit.set(a, y + 1, z + b, CANDLES(4));
    }
    for (const d of ALL) kit.set(OUT[d][0], y + 1, z + OUT[d][1], CHAIN);
    for (const d of ALL) kit.set(OUT[d][0], y + 2, z + OUT[d][1], slab(GOLD));
    kit.set(0, y + 2, z, GOLD);
    kit.set(0, y + 1, z, CHAIN);
    kit.set(0, y, z, CHANDELIER);
  }
  doorWall(kit);
  // the porch: a flat vault with ribs; its last two rows are left high, since the gate's leaves rest there
  for (let z = 34; z <= 41; z++) for (let x = -8; x <= 8; x++) {
    const low = 111 - Math.round(4 * Math.pow(Math.abs(x) / 8.5, 2.4));
    for (let y = low + 1; y <= 111; y++) kit.set(x, y, z, z % 3 === 1 ? PART.trim : 'create:cut_asurine');
  }
  for (const [x, z] of [[-4, 36], [4, 36], [0, 38]]) kit.set(x, x ? 110 : 111, z, x ? LANTERN(true) : CHANDELIER);
}

/** Flat and free for six blocks to each side and seven up: the orbs and the wheel hang there. The frame's stones are Wicket's. */
function doorWall(kit) {
  for (let y = G + 1; y <= 114; y++) for (let x = -8; x <= 8; x++) {
    const a = Math.abs(x);
    kit.set(x, y, -1, a === 8 ? PART.pale : y === 109 ? PART.trim : y === 110 ? (x & 1 ? 'create:polished_cut_asurine' : GOLD) : y === 111 ? PART.trim : PART.main);
    kit.set(x, y, -2, PART.main);
  }
  const y = G + 1;
  for (let x = -2; x <= 2; x++) for (let j = 0; j < 5; j++) {
    const open = Math.abs(x) < 2 && j < 4;
    kit.set(x, y + j, -1, open ? 'air' : 'polished_deepslate');
    kit.set(x, y + j, -2, open ? 'black_concrete' : 'stone_bricks');
  }
  for (let x = -2; x <= 2; x++) kit.set(x, G, -2, 'stone_bricks');
  for (let x = -1; x <= 1; x++) kit.set(x, G, -1, 'deepslate_tiles');
  for (const s of [-1, 1]) {
    kit.set(s * 3, G + 6, 1, 'light[level=14,waterlogged=false]');
    // ivy only at the edges and over the band
    for (let j = 0; j < 14; j++) if (hash(j, s + 5, 314) < 0.8 && isAir(kit, s * 7, 114 - j, 0)) kit.set(s * 7, 114 - j, 0, LEAF.deep(s * 7, 114 - j, 0) + KEEPS);
  }
  for (let x = -6; x <= 6; x++) {
    const long = Math.round(3.4 * noise(x + 30, 2, 2.2, 315));
    for (let j = 0; j < long; j++) if (isAir(kit, x, 114 - j, 0)) kit.set(x, 114 - j, 0, (Math.abs(x) < 3 ? LEAF.moon : LEAF.deep)(x, 114 - j, 0) + KEEPS);
  }
}

/** Slender shafts in a circle that carry the floor above, with a capital of stairs. */
function shafts(kit, r, far, many, top, shift = 0.5) {
  for (let i = 0; i < many; i++) {
    const t = (i + shift) * 2 * Math.PI / many, x = Math.round(r.x + Math.cos(t) * far), z = Math.round(r.z + Math.sin(t) * far);
    if (!isAir(kit, x, r.y + 1, z)) continue;
    for (let y = r.y + 1; y < top; y++) kit.set(x, y, z, y === r.y + 1 || y === top - 1 ? PART.pale : PART.trim);
    for (const d of ALL) {
      if (isAir(kit, x + OUT[d][0], top - 1, z + OUT[d][1])) kit.set(x + OUT[d][0], top - 1, z + OUT[d][1], stairs(LB, BACK[d], true));
      if (isAir(kit, x + OUT[d][0], r.y + 4, z + OUT[d][1]) && (i + ALL.indexOf(d)) % 2) kit.set(x + OUT[d][0], r.y + 4, z + OUT[d][1], SCONCE(BACK[d]));
    }
  }
}

/** A dark ceiling with stars of light. */
function stars(kit, r, h, share = 0.05) {
  for (const c of floorOf(kit, r).values()) if (c.h === h) {
    kit.set(c.x, r.y + h, c.z, hash(c.x + 70, c.z + 70, 320) < 0.5 ? 'create:cut_asurine' : 'create:polished_cut_asurine');
    if (hash(c.x + 70, c.z + 70, 321) < share) kit.set(c.x, r.y + h - 1, c.z, 'end_rod[facing=down]');
  }
}

/** The vaulted way, the gallery and the walk in the four walls. */
function wallWays(kit) {
  const X = WALL.x, sides = [['s', WALL.outer, -52, -22], ['s', WALL.outer, 22, 52], ['n', WALL.back - 3, -52, 52], ['w', -X - 3, -66, -28], ['w', -X - 3, -8, 30], ['e', X + 3, -66, -28], ['e', X + 3, -8, 30]];
  for (const [dir, line, from, to] of sides) for (let a = from; a <= to; a++) for (const y of [G, 108]) {
    const middle = dir === 's' ? Math.sign(from) * 37 : dir === 'n' ? 0 : -18, k = (((a - middle) % 8) + 8) % 8;
    if (k === 0) {
      const p = (d, a2 = 0) => dir === 's' ? [a + a2, line - d] : dir === 'n' ? [a + a2, line + d] : dir === 'e' ? [line - d, a + a2] : [line + d, a + a2], [x, z] = p(6), [u, v] = p(7);
      if (!isAir(kit, ...[p(5)[0], y + 2, p(5)[1]]) || kit.isLane(x, y + 2, z)) { /* a door is here */ } else if ([1, 2, 3, 4].every((j) => plain(kit, x, y + j, z) && plain(kit, u, y + j, v))) {
        const h = hash(a + 99, y + line, 306);
        kit.set(x, y + 1, z, PART.trim);
        kit.set(x, y + 2, z, h < 0.34 ? CANDLES(4) : h < 0.6 ? 'potted_fern' : h < 0.8 ? 'amethyst_cluster[facing=up,waterlogged=false]' : 'potted_blue_orchid');
        kit.set(x, y + 3, z, 'air');
        kit.set(x, y + 4, z, stairs(LB, dir, true));
        for (const s of [-1, 1]) for (let j = 1; j < 5; j++) { const [q, w] = p(6, s); if (plain(kit, q, y + j, w)) kit.set(q, y + j, w, PART.trim); }
      }
    }
    for (let d = 2; d <= 5; d++) {
      const [x, z] = dir === 's' ? [a, line - d] : dir === 'n' ? [a, line + d] : dir === 'e' ? [line - d, a] : [line + d, a];
      if (!isAir(kit, x, y + 1, z) || isAir(kit, x, y, z)) continue;
      const edge = d === 2 || d === 5;
      kit.set(x, y, z, k === 4 ? 'create:polished_cut_asurine' : edge ? 'create:cut_andesite_bricks' : PART.floor(x, y, z));
      if (!isAir(kit, x, y + 7, z)) continue;
      if (k === 4) {
        kit.set(x, y + 7, z, PART.trim);
        if (edge && isAir(kit, x, y + 6, z)) kit.set(x, y + 6, z, stairs(LB, d === 2 ? dir : BACK[dir], true));
        if (d === 2 && isAir(kit, x, y + 3, z) && plain(kit, ...((p) => [p[0], y + 3, p[1]])([x + OUT[dir][0], z + OUT[dir][1]]))) kit.set(x, y + 3, z, SCONCE(dir));
      } else if (k === 0 && d === 4) kit.set(x, y + 7, z, LANTERN(true));
      else if (edge) kit.set(x, y + 7, z, stairs(LB, d === 2 ? dir : BACK[dir], true));
    }
  }
}

/** A roof's timbers: a tie beam every few blocks at the height y, with a post and a lantern. */
function timbers(kit, { x0, x1, z0, z1, y, axis, every = 5, wood = 'dark_oak_log' }) {
  const [p0, p1, q0, q1] = axis === 'z' ? [x0, x1, z0, z1] : [z0, z1, x0, x1], mid = Math.round((p0 + p1) / 2);
  for (let q = q0 + 2; q <= q1 - 1; q += every) {
    for (let p = p0; p <= p1; p++) {
      const [x, z] = axis === 'z' ? [p, q] : [q, p];
      if (isAir(kit, x, y, z)) kit.set(x, y, z, log(wood, axis === 'z' ? 'x' : 'z'));
    }
    const [x, z] = axis === 'z' ? [mid, q] : [q, mid];
    for (let j = 1; j < 20 && isAir(kit, x, y + j, z); j++) kit.set(x, y + j, z, log(wood, 'y'));
    kit.set(x, y - 1, z, CHAIN);
    kit.set(x, y - 2, z, CHANDELIER);
  }
}

/** A hearth in a wall: the fire, a mantle, a breast of stone up to the ceiling. `dir` is the side the wall is on. */
function hearth(kit, x, y, z, dir, high) {
  for (let a = -2; a <= 2; a++) for (let j = 1; j <= high; j++) {
    const [X, Z] = at(dir, x, z, a, 0), open = Math.abs(a) < 2 && j < 3;
    if (j > 4 && Math.abs(a) > 1) continue;
    kit.set(X, y + j, Z, open ? j === 1 ? 'campfire[facing=north,lit=true,signal_fire=false,waterlogged=false]' : 'air' : j === 4 ? PART.trim : PART.dark);
    if (j === 4) { const [U, V] = at(dir, x, z, a, 1); if (isAir(kit, U, y + 4, V)) kit.set(U, y + 4, V, slab(LB, true)); }
  }
}

function special(kit) {
  const room = (n) => kit.rooms.find((r) => r.name === n);
  // below
  const u = room('Undercroft');
  for (let z = 6; z <= 27; z += 7) for (const x of [-6, 6]) {
    for (let y = 89; y <= 96; y++) for (const [a, b] of [[0, 0], [1, 0], [0, 1], [1, 1]]) kit.set(x + a, y, z + b, y === 89 || y === 94 ? PART.trim : PART.dark);
    for (let j = 1; j <= 5; j++) for (const s of [-1, 1]) for (const b of [0, 1]) {
      const X = s < 0 ? x - j : x + 1 + j, low = 96 - Math.max(0, 2 - Math.floor(j / 2));
      for (let y = low; y <= 96; y++) if (isAir(kit, X, y, z + b) && Math.abs(X) < 13) kit.set(X, y, z + b, PART.dark);
    }
    for (const d of ALL) { const X = x + (d === 'e' ? 2 : d === 'w' ? -1 : 0), Z = z + (d === 's' ? 2 : d === 'n' ? -1 : 0); if (isAir(kit, X, 92, Z)) kit.set(X, 92, Z, SCONCE(BACK[d], 3)); }
  }
  furnish(kit, u, 1, { floor: 'stone', ceiling: false });
  const c = room('Crypt of the well');
  shafts(kit, c, 7.5, 8, 97);
  for (const k of floorOf(kit, c).values()) {
    if (noise(k.x + 60, k.z + 60, 4, 330) > 0.56) kit.set(k.x, 88, k.z, 'moss_block');
    else kit.set(k.x, 88, k.z, hash(k.x + 60, k.z + 60, 331) < 0.5 ? 'create:cut_deepslate_bricks' : 'create:polished_cut_deepslate');
    if (k.h > 5 && hash(k.x + 60, k.z + 60, 332) < 0.12) vines(kit, k.x, 88 + k.h, k.z, 1 + Math.floor(4 * hash(k.x + 60, k.z, 333)));
  }
  // the hall of the well: shafts, a starry ceiling, green round the water
  const m = room('Hall of the Moonwell');
  for (const k of floorOf(kit, m).values()) {
    const d = Math.hypot(k.x - m.x, k.z - m.z), t = Math.atan2(k.z - m.z, k.x - m.x), ray = Math.abs(Math.sin(t * 8)) * d < 1.1;
    if (d > 4.5) kit.set(k.x, G, k.z, Math.abs(d - 6) < 0.6 || Math.abs(d - 12.2) < 0.6 ? 'create:polished_cut_asurine' : ray ? 'create:polished_cut_calcite' : d < 6 ? 'bits_n_bobs:asurine_tiles' : PART.floor(k.x, G, k.z));
  }
  stars(kit, { ...m, r: 12.5 }, 13, 0.07);
  shafts(kit, m, 9.5, 8, 114);
  for (let i = 0; i < 12; i++) {
    const t = i * Math.PI / 6, x = Math.round(Math.cos(t) * 4), z = Math.round(m.z + Math.sin(t) * 4);
    if (/calcite|chalk|blue_bricks/.test(kit.g.get(x, G + 1, z)) && isAir(kit, x, G + 2, z)) kit.set(x, G + 2, z, i % 3 === 0 ? CANDLES(4) : LEAF.moon(x, G + 2, z) + KEEPS);
  }
  for (const k of floorOf(kit, room('Moonwell balcony')).values()) kit.set(k.x, 108, k.z, k.x + k.z & 1 ? 'create:polished_cut_asurine' : 'create:polished_cut_calcite');
  furnish(kit, room('Round table'), 2, { floor: 'stone', props: 0.7 });
  furnish(kit, room('Wheel archive'), 3, { floor: 'wood', props: 0.9 });
  const o = room('Observatory');
  stars(kit, o, 9, 0.1);
  furnish(kit, o, 4, { floor: 'stone', props: 0.5, ceiling: false });
  piece.armillary(kit, o.x, o.y, o.z, 3.4);
  for (const [a, b] of [[1, 1], [-1, 1], [1, -1], [-1, -1]]) { kit.set(o.x + a * 7, o.y + 9, o.z + b * 7, CHAIN); kit.set(o.x + a * 7, o.y + 8, o.z + b * 7, CHANDELIER); }
  // houses with open roofs
  const L = { x0: -52, x1: -38, z0: -4, z1: 22, y: 118, axis: 'z' };
  timbers(kit, L);
  timbers(kit, { x0: 37, x1: 49, z0: 4, z1: 24, y: 120, axis: 'z' });
  timbers(kit, { x0: -32, x1: 32, z0: -72, z1: -62, y: 124, axis: 'x', every: 8 });
  timbers(kit, { x0: -10, x1: 10, z0: 34, z1: 44, y: 131, axis: 'z', every: 4 });
  timbers(kit, { x0: -12, x1: 2, z0: -23, z1: -11, y: 241, axis: 'z', every: 4 });
  for (const s of [-24, 24]) timbers(kit, { x0: s - 6, x1: s + 6, z0: -23, z1: -11, y: 132, axis: 'x', every: 4 });
  hearth(kit, 4, G, -72, 'n', 7);
  hearth(kit, -24, G, -72, 'n', 7);
  hearth(kit, -4, 108, -72, 'n', 9);
}

/** The single rooms that have something of their own. */
function showpieces(kit) {
  const room = (n) => kit.rooms.find((r) => r.name === n);
  piece.crescent(kit, 0, 109, -20, 4, 114);
  // books: shelves between the windows above, stacks and a long table below
  for (const z of [-1, 17]) piece.shelves(kit, -43, G, z, 5, 'x');
  for (const z of [3, 13]) piece.shelves(kit, -42, G, z, 4, 'z');
  piece.table(kit, -48, G, 6, 7, 'z');
  for (const z of [4, 9, 14]) piece.shelves(kit, -51, 108, z, 3, 'z', 4);
  for (const z of [0, 5, 10]) piece.shelves(kit, -39, 108, z, 3, 'z', 4);
  piece.table(kit, -47, 108, -1, 5, 'x');
  // the chapel: a moon in its northern wall, a star in the floor before it
  piece.relief(kit, 43, 112, 3, 's', 4);
  for (let x = 40; x <= 46; x++) for (let z = 4; z <= 6; z++) kit.set(x, 101, z, z === 6 ? slab('create:cut_calcite_bricks') : 'create:polished_cut_asurine');
  kit.set(43, 102, 4, PART.trim);
  kit.set(43, 103, 4, 'amethyst_cluster[facing=up,waterlogged=false]');
  for (const x of [41, 45]) kit.set(x, 102, 4, CANDLES(4));
  // company
  for (const [x, z] of [[-6, -65], [-6, -69], [1, -65], [1, -69], [7, -69]]) piece.table(kit, x, G, z, 3, 'x', 'spruce');
  piece.table(kit, -5, 108, -66, 4, 'x');
  piece.table(kit, -26, G, -66, 6, 'x', 'spruce', { seats: false });
  for (const [x, b] of [[20, 'anvil[facing=north]'], [22, 'lava_cauldron'], [24, 'smithing_table']]) kit.set(x, G + 1, -67, b);
  piece.throne(kit, 2, 226, -17, 'w');
  piece.armillary(kit, -37, 214, -27, 2.4);
  // the long loft: a row of things under cloths
  for (let x = -28; x <= 28; x += 8) if (Math.abs(x - 10) > 4) for (const z of [-71, -63]) { kit.set(x, 119, z, 'spruce_planks'); kit.set(x + 1, 119, z, 'spruce_planks'); kit.set(x, 120, z, CANDLES(3)); }
  // the eyes of the gate towers' stairs, and the brink of the garden in the ring
  for (const s of [-1, 1]) piece.newel(kit, s * 16, 42, s < 0 ? 79 : 89, 131);
  piece.brink(kit, [-10, -25, 24, -3], 160);
  // gardens in the air
  const t = room('Ring terrace');
  for (let i = 0; i < 24; i++) {
    const w = (i + 0.5) * Math.PI / 12;
    for (const [far, k] of [[15, 0], [14.2, 1]]) { const x = Math.round(t.x + Math.cos(w + k * 0.09) * far), z = Math.round(t.z + Math.sin(w + k * 0.09) * far); if (i % 3 && piece.free(kit, x, 147, z) && piece.free(kit, x, 148, z) && !isAir(kit, x, 146, z)) piece.bed(kit, x, 146, z); }
    const x = Math.round(t.x + Math.cos(w) * 14.5), z = Math.round(t.z + Math.sin(w) * 14.5);
    if (i % 3 === 0 && piece.free(kit, x, 147, z) && !isAir(kit, x, 146, z)) { for (let j = 147; j < 150; j++) kit.set(x, j, z, j === 147 ? PART.pale : RAIL); kit.set(x, 150, z, LANTERN(false)); }
  }
  piece.meadow(kit, [-16, -36, 16, -4], 146, 0.42, 371);
  piece.meadow(kit, [-8, -18, 20, -9], 160, 0.5, 372);
  for (const [x, z] of [[-4, -11], [3, -11], [9, -11], [15, -11], [0, -17], [12, -17]]) if (piece.free(kit, x, 161, z) && !isAir(kit, x, 160, z)) piece.bed(kit, x, 160, z, 1, LEAF.moon);
  const crown = room('Crown garden');
  piece.meadow(kit, [crown.x - 7, crown.z - 7, crown.x + 7, crown.z + 7], crown.y, 0.75, 373);
}

/** The plants have taken the great hall, and are on their way into the house of the well. */
function overgrow(kit) {
  const nearDoor = (x, y, z) => z < 4 && Math.abs(x) < 8 && y < 112;
  piece.indoorIvy(kit, [-15, 101, 0, 15, 128, 46], 0.43, { clear: nearDoor, seed: 361, leaves: 0.62 });
  piece.indoorIvy(kit, [-17, 101, -37, 17, 113, -4], 0.3, { seed: 363 });
  piece.meadow(kit, [-14, 2, 14, 43], G, 0.4, 374, (x, z) => Math.abs(x) > 3 && z > 5);
  // strands from the vault and from the galleries' edges
  for (let z = 3; z <= 42; z++) for (let x = -8; x <= 8; x++) {
    const h = hash(x + 80, z + 80, 375);
    if (h > 0.12 || Math.abs(x) < 2 && z < 30) continue;
    let y = 127;
    while (y > 105 && !isAir(kit, x, y, z)) y--;
    if (y < 110 || isAir(kit, x, y + 1, z) || /rod|glass|lantern/.test(kit.g.get(x, y + 1, z))) continue;
    piece.strand(kit, x, y, z, 2 + Math.floor(7 * hash(x + 80, z + 80, 376)), h < 0.045);
  }
}

/** Glowing berries on a string from the ceiling. */
function vines(kit, x, y, z, long) {
  for (let j = 0; j < long; j++) {
    if (!isAir(kit, x, y - j, z)) return;
    const lit = hash(x + j * 5 + 90, z + 90, 334) < 0.5;
    kit.set(x, y - j, z, j === long - 1 ? `cave_vines[age=25,berries=${lit}]` : `cave_vines_plant[berries=${lit}]`);
  }
}

/** Green shafts and gardens inside. */
function gardens(kit) {
  const shaft = kit.rooms.find((r) => r.name === 'Green shaft');
  for (let y = 102; y < 172; y++) kit.round(shaft.x, shaft.z, 4.5, (x, z, dx, dz, edge) => {
    if (!edge || !isAir(kit, x, y, z) || !isAir(kit, x, y - 1, z) || !isAir(kit, x, y - 2, z)) return;
    const d = ALL.find((s) => plain(kit, x + OUT[s][0], y, z + OUT[s][1]));
    if (d && noise(x * 3 + z * 2 + 200, y, 5, 340) > 0.5) kit.set(x, y, z, `vine[north=${d === 'n'},south=${d === 's'},east=${d === 'e'},west=${d === 'w'},up=false]`);
    else if (d && hash3(x, y, z, 341) < 0.05) kit.set(x, y, z, SCONCE(d, 3));
  });
  wild.shaft(kit, floorOf);
  const glass = kit.rooms.find((r) => r.name === 'Glass house'), beds = (x, z) => Math.abs(z + 48) > 3 && Math.abs(z + 48) < 7 && Math.abs(x - 32) > 2 && Math.abs(x - 32) < 11;
  for (const k of floorOf(kit, glass).values()) {
    if (!beds(k.x, k.z)) { kit.set(k.x, G, k.z, Math.abs(k.x - 32) < 3 && Math.abs(k.z + 48) < 3 ? 'bits_n_bobs:asurine_tiles' : PART.floor(k.x, G, k.z)); continue; }
    const h = hash(k.x, k.z + 300, 342);
    kit.set(k.x, G, k.z, 'moss_block');
    kit.set(k.x, G + 1, k.z, h < 0.2 ? LEAF.moon(k.x, G + 1, k.z) + KEEPS : h < 0.35 ? LEAF.violet(k.x, G + 1, k.z) + KEEPS : h < 0.5 ? 'fern' : h < 0.62 ? 'blue_orchid' : h < 0.75 ? 'allium' : h < 0.85 ? 'flowering_azalea' : 'moss_carpet');
  }
  for (const x of [24, 32, 40]) { kit.set(x, 115, -48, CHAIN); kit.set(x, 114, -48, CHANDELIER); }
}

/** Walls, fences and bars reach out to their neighbours, as the game would have them. */
const WHOLE = (n) => !/air$|slab|stairs|_wall\[|fence|glass_pane|bars|water|vine|lantern|candle|chain|chandelier|carpet|rod|\blight\[|leaves|cluster|potted|torch|campfire|cauldron|door|petals|fern|orchid|allium|azalea$|grass$/.test(n);
function join(kit) {
  const { g } = kit, wall = [], fence = [];
  g.names.forEach((n, i) => {
    const { id, p } = parse(n);
    wall[i] = /_wall$/.test(id) && p.up !== undefined;
    fence[i] = /_fence$|_bars$|_pane$/.test(id) && p.north !== undefined;
  });
  const whole = g.names.map((n) => WHOLE(n));
  const set = [];
  for (let i = 0; i < g.cells.length; i++) {
    const k = g.cells[i];
    if (!k || !wall[k] && !fence[k]) continue;
    const near = { north: g.cells[i - 416], south: g.cells[i + 416], west: g.cells[i - 1], east: g.cells[i + 1] }, { name, p } = parse(g.names[k]), on = {};
    for (const [s, n] of Object.entries(near)) on[s] = !!n && (wall[k] ? wall[n] || whole[n] : fence[n] || whole[n]);
    if (wall[k]) {
      const over = g.cells[i + 416 * 416], line = on.north && on.south && !on.east && !on.west || on.east && on.west && !on.north && !on.south;
      const up = !line || !!over && (wall[over] || /lantern|candle|rod/.test(g.names[over]));
      set.push([i, `${name}[up=${up},${Object.keys(near).map((s) => `${s}=${on[s] ? 'low' : 'none'}`).join(',')},waterlogged=${p.waterlogged || 'false'}]`]);
    } else set.push([i, `${name}[${Object.keys(near).map((s) => `${s}=${on[s]}`).join(',')},waterlogged=${p.waterlogged || 'false'}]`]);
  }
  for (const [i, n] of set) g.cells[i] = g.number(n);
}

/** Rooms that `special` and the others have already seen to. */
const DONE = /^(Undercroft|Crypt|Grotto|Porch|Rose|West aisle|East aisle|West hall|East hall|Great hall|Hall of|Moonwell|Round table|Wheel|Observatory|Ring terrace|Cradle|Moon balcony|Lower nest|Middle nest|Upper nest|Green shaft|Crown|Glass|Walk|Front gallery|Back gallery|West gallery|East gallery)/;

function rooms(kit) {
  kit.guard = true;
  bays(kit);
  hall(kit);
  wallWays(kit);
  special(kit);
  gardens(kit);
  for (const stage of ['floor', 'things']) {
    kit.rooms.forEach((r, n) => { if (!DONE.test(r.name)) furnish(kit, r, n + 10, { stage }); });
    if (stage === 'floor') showpieces(kit);
  }
  furnish(kit, kit.rooms.find((r) => r.name === 'Rose gallery'), 5, { floor: 'stone', props: 0.3, ceiling: false });
  galleries(kit, { floorOf, slots, whole: whole(kit) });
  overgrow(kit);
}

/** The rooms in the roofs of the corner towers get a lining of light wood with dark posts, as high as a ladder reaches: seen from inside, tiles are black. */
function lineSpires(kit) {
  for (const r of kit.rooms) {
    if (!/^(North|South)(east|west) spire$/.test(r.name)) continue;
    const X = Math.round(r.x), Z = Math.round(r.z), far = r.r + 3, seen = new Set(), next = [[X, r.y + 2, Z]], put = [], key = (x, y, z) => x + ',' + y + ',' + z;
    while (next.length) {
      const [x, y, z] = next.pop();
      if (seen.has(key(x, y, z)) || y <= r.y || y > r.y + 13 || Math.hypot(x - r.x, z - r.z) > far) continue;
      seen.add(key(x, y, z));
      if (/blue_obsidian|umbralith/.test(kit.g.get(x, y, z))) {
        // what shows outside stays a roof
        if (![[1, 0, 0], [-1, 0, 0], [0, 1, 0], [0, -1, 0], [0, 0, 1], [0, 0, -1]].some(([a, b, c]) => kit.g.empty(x + a, y + b, z + c) && Math.hypot(x + a - r.x, z + c - r.z) > Math.hypot(x - r.x, z - r.z) + 0.01)) put.push([x, y, z]);
        continue;
      }
      if (!isAir(kit, x, y, z) && /brick|stone|plank|slab|stairs|calcite|andesite|log|glass|froglight/.test(kit.g.get(x, y, z))) continue;
      for (const [a, b, c] of [[1, 0, 0], [-1, 0, 0], [0, 1, 0], [0, -1, 0], [0, 0, 1], [0, 0, -1]]) next.push([x + a, y + b, z + c]);
    }
    for (const [x, y, z] of put) {
      const turn = Math.atan2(z - r.z, x - r.x) / (Math.PI / 4), post = Math.abs(turn - Math.round(turn)) * (Math.PI / 4) * Math.hypot(x - r.x, z - r.z) < 0.6;
      kit.g.set(x, y, z, post ? 'dark_oak_log[axis=y]' : (y - r.y) % 5 === 0 ? 'dark_oak_planks' : 'birch_planks');
    }
  }
  boards(kit);
}

const LOFT = /^Long loft$/;
/**
 * The long loft lies under bare tiles, which are black from inside: it gets boards between its rafters, on the inner side, so that the
 * roof stays as it is. Where the roof has a hole, and before its windows, there are none.
 */
function boards(kit) {
  const r = kit.rooms.find((o) => LOFT.test(o.name)), put = [], X = Math.round(r.x), Z = Math.round(r.z), SIX = [[1, 0, 0], [-1, 0, 0], [0, 1, 0], [0, -1, 0], [0, 0, 1], [0, 0, -1]];
  const tile = (x, y, z) => /blue_obsidian|umbralith/.test(kit.g.get(x, y, z));
  for (let x = X - r.a; x <= X + r.a; x++) for (let y = r.y + 1; y < r.y + 13; y++) for (const s of [-1, 1]) {
    // the outermost tile on this side, at this height
    let far = r.b + 4;
    while (far > 1 && !tile(x, y, Z + s * far)) far--;
    if (far < 2) continue;
    for (const [a, b] of [[far - 1, 0], [far, -1]]) put.push([x, y + b, Z + s * a]);
  }
  for (const [x, y, z] of put) {
    if (y <= r.y || !kit.g.empty(x, y, z) || SIX.some(([a, b, c]) => /glass|froglight|shroomlight/.test(kit.g.get(x + a, y + b, z + c)))) continue;
    kit.g.set(x, y, z, x % 5 === 0 ? 'dark_oak_log[axis=y]' : hash(x >> 2, y, 312) < 0.25 ? 'birch_planks' : 'spruce_planks');
  }
}

/** These lie under the open sky, and belong to the night. */
const OPEN_AIR = /^(Cradle of the moon|Walk on the walls|Moon balcony|Ring terrace|Green shaft|Crown garden)$/;
/** How much light a room has at least where people stand, on its walls and under its ceiling: under 9 dark wood can't be told from the night with shaders. `dark`: so much more on a floor of dark wood. */
const BY = { floor: 12, wall: 10, under: 9, dark: 1 };

/**
 * Fills the dark between the lamps with the game's own light that has no lamp: it can't be seen, only what it falls on. It hangs over
 * people's heads, one at a time where a room is darkest, until there is enough everywhere.
 */
function glow(kit) {
  const { g } = kit, { light, nature } = require('./light.js'), lamp = (level) => g.number(`light[level=${level},waterlogged=false]`), LEVELS = [12, 14].map((l) => [l, lamp(l)]);
  const solid = g.names.map((n) => WHOLE(n) && !/glass/.test(n)), takes = g.names.map((n, i) => nature(n, solid[i]).takes), { block } = light(g, solid), layer = WIDE * WIDE, steps = [-layer, layer, -WIDE, WIDE, -1, 1];
  const shed = (i, level) => {
    block[i] = Math.max(block[i], level);
    for (const next = [i]; next.length;) {
      const j = next.shift(), v = block[j];
      for (const s of steps) {
        const k = j + s, left = v - Math.max(1, takes[g.cells[k]]);
        if (takes[g.cells[k]] < 15 && left > block[k]) { block[k] = left; next.push(k); }
      }
    }
  };
  let all = 0;
  for (const r of kit.rooms) {
    if (OPEN_AIR.test(r.name)) continue;
    const a = r.r ?? r.a, b = r.r ?? r.b, want = [], more = WOODS[THEMES[themeOf(r)].wood][0] === 'dark_oak_planks' || LOFT.test(r.name) ? BY.dark : 0;
    for (let z = Math.ceil(r.z - b); z <= r.z + b; z++) for (let x = Math.ceil(r.x - a); x <= r.x + a; x++) {
      if (r.r && Math.hypot(x - r.x, z - r.z) > r.r + 0.35 || g.empty(x, r.y, z) || !g.empty(x, r.y + 2, z)) continue;
      want.push([x, r.y + 2, z, BY.floor + more]);
      let top = 3;
      while (top < 11 && g.empty(x, r.y + top, z)) top++;
      if (top > 3 && top < 11) want.push([x, r.y + top - 1, z, BY.under + more]);
      for (let j = 3; j < 8 && g.empty(x, r.y + j, z); j++) if ([[1, 0], [-1, 0], [0, 1], [0, -1]].some(([p, q]) => !g.empty(x + p, r.y + j, z + q))) want.push([x, r.y + j, z, BY.wall + more]);
    }
    const lack = (c) => c[3] - block[Grid.at(c[0], c[1], c[2])];
    for (let n = 0; n < 400 && want.length; n++) {
      let worst = 0;
      for (let i = 1; i < want.length; i++) if (lack(want[i]) > lack(want[worst])) worst = i;
      const c = want[worst];
      if (lack(c) <= 0) break;
      // as far from the walls as it can hang and still reach the place
      let best, most = -1;
      for (let y = Math.max(r.y + 3, c[1] - 1); y <= Math.max(r.y + 4, c[1] + 1); y++) for (let z = c[2] - 2; z <= c[2] + 2; z++) for (let x = c[0] - 2; x <= c[0] + 2; x++) {
        if (!g.empty(x, y, z) || Math.abs(x - c[0]) + Math.abs(z - c[2]) > 3) continue;
        let free = 0;
        for (const [p, q] of [[1, 0], [-1, 0], [0, 1], [0, -1]]) for (let k = 1; k < 4 && g.empty(x + p * k, y, z + q * k); k++) free++;
        if (free > most) { most = free; best = [x, y, z]; }
      }
      const before = lack(c);
      if (best) {
        const [level, number] = LEVELS[before > 3 ? 1 : 0], i = Grid.at(...best);
        g.cells[i] = number;
        shed(i, level);
        all++;
      }
      if (!best || lack(c) >= before) want.splice(worst, 1);
    }
  }
  return all;
}

module.exports = { rooms, join, line: lineSpires, glow, clamp, Grid, post, TALL, ROUND, OPEN };
