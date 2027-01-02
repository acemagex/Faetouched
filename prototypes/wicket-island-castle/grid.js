// A piece of a world as a plain list of numbers, one for each block: which kind of block stands there. Like the one of
// `prototypes/wicket-castle`, but it knows the blocks of every mod, reaches down to the island's underside, and lies in memory that
// several threads can read.
'use strict';

const LOW = -208, WIDE = 416, FLOOR = -32, HIGH = 352; // x and z from -208 to 207 (26 chunks), y from -32 to 319

/** Blocks of this castle that the game keeps more of than their looks. Whoever builds with another one names it here: the game's log says so if one is named that isn't. */
const HOLDS = /^minecraft:(bell|barrel|chest|campfire|soul_campfire|beehive|bee_nest|lectern|decorated_pot|chiseled_bookshelf|enchanting_table|brewing_stand|jukebox|hopper|furnace|smoker|beacon|conduit|[a-z_]*(banner|_sign|_skull|_head))(\[|$)/;

const full = (name) => {
  const cut = name.indexOf('['), id = cut < 0 ? name : name.slice(0, cut);
  return id.includes(':') ? name : 'minecraft:' + name;
};

class Grid {
  constructor(from) {
    this.cells = from ? from.cells : new Uint16Array(new SharedArrayBuffer(WIDE * WIDE * HIGH * 2));
    this.names = from ? from.names : ['minecraft:air'];
    this.numbers = new Map(this.names.map((n, i) => [n, i]));
    this.short = new Map();
  }

  /** A block by its name, with its properties behind it: 'oak_stairs[facing=east,half=top]'. Without a mod's name it is Minecraft's. */
  number(name) {
    let n = this.short.get(name);
    if (n !== undefined) return n;
    const whole = full(name);
    n = this.numbers.get(whole);
    if (n === undefined) {
      n = this.names.length;
      if (n > 65535) throw new Error('too many kinds of blocks');
      this.names.push(whole);
      this.numbers.set(whole, n);
    }
    this.short.set(name, n);
    return n;
  }

  static inside(x, y, z) {
    return x >= LOW && x < LOW + WIDE && z >= LOW && z < LOW + WIDE && y >= FLOOR && y < FLOOR + HIGH;
  }

  static at(x, y, z) {
    return ((y - FLOOR) * WIDE + z - LOW) * WIDE + x - LOW;
  }

  set(x, y, z, name) {
    if (Grid.inside(x, y, z)) this.cells[Grid.at(x, y, z)] = this.number(name);
  }

  /** The block's name, 'minecraft:air' outside. */
  get(x, y, z) {
    return Grid.inside(x, y, z) ? this.names[this.cells[Grid.at(x, y, z)]] : 'minecraft:air';
  }

  empty(x, y, z) {
    return !Grid.inside(x, y, z) || this.cells[Grid.at(x, y, z)] === 0;
  }

  /** A box, both corners included. The name can be a function of the place; what it leaves undefined stays as it is. */
  fill(x, y, z, u, v, w, name) {
    for (let j = Math.min(y, v); j <= Math.max(y, v); j++) {
      for (let k = Math.min(z, w); k <= Math.max(z, w); k++) {
        for (let i = Math.min(x, u); i <= Math.max(x, u); i++) {
          const b = typeof name === 'function' ? name(i, j, k) : name;
          if (b !== undefined) this.set(i, j, k, b);
        }
      }
    }
  }
}

/** 'create:cut_tuff_stairs[facing=east]' becomes { mod: 'create', id: 'cut_tuff_stairs', name: 'create:cut_tuff_stairs', p: { facing: 'east' } }. */
function parse(state) {
  const whole = full(state), cut = whole.indexOf('['), name = cut < 0 ? whole : whole.slice(0, cut), p = {};
  if (cut >= 0) for (const pair of whole.slice(cut + 1, -1).split(',')) p[pair.split('=')[0]] = pair.split('=')[1];
  const [mod, id] = name.split(':');
  return { mod, id, name, p };
}

/** The same number for the same place at every run, 0 to 1. The hash of Wicket's `Painting`. */
function hash(x, y, seed) {
  let h = Math.imul(x, 0x27D4EB2D) ^ Math.imul(y, 0x165667B1) ^ Math.imul(seed, 0x9E3779B1);
  h = Math.imul(h ^ h >>> 15, 0x85EBCA6B);
  h = Math.imul(h ^ h >>> 13, 0xC2B2AE35);
  return ((h ^ h >>> 16) >>> 8) / (1 << 24);
}
const hash3 = (x, y, z, seed) => hash(x * 7919 + z, y, seed);

const clamp = (v, a = 0, b = 1) => Math.min(b, Math.max(a, v));
const smooth = (k) => {
  const c = clamp(k);
  return c * c * (3 - 2 * c);
};
const mix = (a, b, k) => a + (b - a) * k;

/** Soft waves between 0 and 1, a wave being about `size` wide. */
function noise(x, y, size, seed) {
  const a = Math.floor(x / size), b = Math.floor(y / size), u = smooth(x / size - a), v = smooth(y / size - b);
  return (hash(a, b, seed) * (1 - u) + hash(a + 1, b, seed) * u) * (1 - v) + (hash(a, b + 1, seed) * (1 - u) + hash(a + 1, b + 1, seed) * u) * v;
}

/** The same in space. */
function noise3(x, y, z, size, seed) {
  const c = Math.floor(z / size), w = smooth(z / size - c);
  return noise(x, y, size, seed + c * 131) * (1 - w) + noise(x, y, size, seed + (c + 1) * 131) * w;
}

module.exports = { Grid, LOW, WIDE, FLOOR, HIGH, HOLDS, parse, hash, hash3, noise, noise3, smooth, clamp, mix };
