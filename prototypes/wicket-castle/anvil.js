// Writes a grid of blocks as the game's own region files (1.21.1), with the light in them, into the one file that Wicket unpacks
// before the castle's server starts.
'use strict';
const fs = require('fs');
const zlib = require('zlib');
const LAND = require('./grid.js');

const VERSION = 3955; // the game's number for 1.21.1
const BIOME = 'minecraft:deep_frozen_ocean'; // a castle with a land of its own may name another there

// ---- the game's tree of values (NBT)

const byte = (v) => ({ t: 1, v }), int = (v) => ({ t: 3, v }), long = (v) => ({ t: 4, v: BigInt(v) }), text = (v) => ({ t: 8, v }), list = (v) => ({ t: 9, v }), tree = (v) => ({ t: 10, v });
const bytes = (v) => ({ t: 7, v }), longs = (v) => ({ t: 12, v }), ints = (v) => ({ t: 11, v }), float = (v) => ({ t: 5, v }), double = (v) => ({ t: 6, v });

function payload(n, out) {
  const b = (size, put) => {
    const x = Buffer.alloc(size);
    put(x);
    out.push(x);
  };
  if (n.t === 1) b(1, (x) => x.writeInt8(n.v));
  else if (n.t === 3) b(4, (x) => x.writeInt32BE(n.v));
  else if (n.t === 4) b(8, (x) => x.writeBigInt64BE(n.v));
  else if (n.t === 5) b(4, (x) => x.writeFloatBE(n.v));
  else if (n.t === 6) b(8, (x) => x.writeDoubleBE(n.v));
  else if (n.t === 11) b(4 + n.v.length * 4, (x) => {
    x.writeInt32BE(n.v.length);
    n.v.forEach((v, i) => x.writeInt32BE(v, 4 + i * 4));
  });
  else if (n.t === 7) {
    b(4, (x) => x.writeInt32BE(n.v.length));
    out.push(Buffer.from(n.v));
  } else if (n.t === 8) {
    const s = Buffer.from(n.v, 'utf8');
    b(2, (x) => x.writeUInt16BE(s.length));
    out.push(s);
  } else if (n.t === 9) {
    b(5, (x) => {
      x.writeInt8(n.v.length ? n.v[0].t : 0);
      x.writeInt32BE(n.v.length, 1);
    });
    for (const v of n.v) payload(v, out);
  } else if (n.t === 10) {
    for (const [k, v] of Object.entries(n.v)) {
      const s = Buffer.from(k, 'utf8');
      b(3, (x) => {
        x.writeInt8(v.t);
        x.writeUInt16BE(s.length, 1);
      });
      out.push(s);
      payload(v, out);
    }
    out.push(Buffer.from([0]));
  } else if (n.t === 12) b(4 + n.v.length * 8, (x) => {
    x.writeInt32BE(n.v.length);
    n.v.forEach((v, i) => x.writeBigUInt64BE(v, 4 + i * 8));
  });
  else throw new Error('no such tag: ' + n.t);
}

function nbt(v) {
  const out = [Buffer.from([10, 0, 0])];
  payload(v, out);
  return Buffer.concat(out);
}

// ---- chunks

/** 4096 numbers, each in as few bits as the longest needs (4 at least), none across two longs. */
function pack(numbers, kinds) {
  const bits = Math.max(4, Math.ceil(Math.log2(kinds))), each = Math.floor(64 / bits), out = new Array(Math.ceil(4096 / each)).fill(0n);
  for (let i = 0; i < 4096; i++) out[Math.floor(i / each)] |= BigInt(numbers[i]) << BigInt(i % each * bits);
  return out;
}

/** `HOLDS` says which blocks have a part of their own beside their looks (a bell, a barrel). The game makes it from a mere word that there is one. */
function chunk(grid, lit, cx, cz, { LOW, WIDE, FLOOR, HIGH, parse, HOLDS, biome = BIOME }) {
  const sections = [], held = [], x0 = cx * 16 - LOW, z0 = cz * 16 - LOW;
  let any = false;
  for (let sy = 0; sy < HIGH / 16; sy++) {
    const kinds = new Map(), numbers = new Uint16Array(4096), block = new Uint8Array(2048), sky = new Uint8Array(2048);
    let dark = true, bright = true;
    for (let i = 0; i < 4096; i++) {
      const at = ((sy * 16 + (i >> 8)) * WIDE + z0 + (i >> 4 & 15)) * WIDE + x0 + (i & 15), n = grid.cells[at];
      if (!kinds.has(n)) kinds.set(n, kinds.size);
      numbers[i] = kinds.get(n);
      if (HOLDS && n && HOLDS.test(grid.names[n])) held.push(tree({ id: text('DUMMY'), keepPacked: byte(1), x: int(cx * 16 + (i & 15)), y: int(FLOOR + sy * 16 + (i >> 8)), z: int(cz * 16 + (i >> 4 & 15)) }));
      block[i >> 1] |= lit.block[at] << (i & 1) * 4;
      sky[i >> 1] |= lit.sky[at] << (i & 1) * 4;
      if (lit.block[at]) dark = false;
      if (lit.sky[at] !== 15) bright = false;
    }
    const empty = kinds.size === 1 && kinds.has(0);
    // open air with nothing in it need not be told
    if (empty && dark && bright) continue;
    any = true;
    const palette = [...kinds.keys()].map((n) => {
      const { id, name = 'minecraft:' + id, p } = parse(grid.names[n]), v = { Name: text(name) };
      if (Object.keys(p).length) v.Properties = tree(Object.fromEntries(Object.entries(p).map(([k, w]) => [k, text(w)])));
      return tree(v);
    });
    const states = { palette: list(palette) };
    if (kinds.size > 1) states.data = longs(pack(numbers, kinds.size));
    const s = { Y: byte(sy + FLOOR / 16), block_states: tree(states), biomes: tree({ palette: list([text(biome)]) }), SkyLight: bytes(sky) };
    if (!dark) s.BlockLight = bytes(block);
    sections.push(tree(s));
  }
  if (!any) return undefined;
  return nbt(tree({
    DataVersion: int(VERSION), xPos: int(cx), yPos: int(-4), zPos: int(cz), Status: text('minecraft:full'), LastUpdate: long(0), InhabitedTime: long(0),
    isLightOn: byte(1), sections: list(sections), block_entities: list(held), Heightmaps: tree({}), structures: tree({ References: tree({}), starts: tree({}) }),
  }));
}

/** The things of one chunk that are no blocks: here boats alone. Nobody can break them but a creative player. */
function things(boats, cx, cz) {
  const here = boats.filter((b) => Math.floor(b.x / 16) === cx && Math.floor(b.z / 16) === cz);
  if (!here.length) return undefined;
  return nbt(tree({
    DataVersion: int(VERSION), Position: ints([cx, cz]), Entities: list(here.map((b, i) => tree({
      id: text('minecraft:boat'), Type: text(b.wood), Pos: list([b.x, b.y, b.z].map(double)), Motion: list([0, 0, 0].map(double)), Rotation: list([b.yaw, 0].map(float)),
      UUID: ints([0x57696b, 0x4000, -0x80000000, i]), Invulnerable: byte(1),
    }))),
  }));
}

/** Region files, 32 by 32 chunks each: a table of places, then the chunks in steps of 4 KB. */
function regions(kind, of, { LOW, WIDE }) {
  const files = new Map(), from = LOW / 16, to = from + WIDE / 16;
  for (let cz = from; cz < to; cz++) {
    for (let cx = from; cx < to; cx++) {
      const data = of(cx, cz);
      if (!data) continue;
      const name = `${kind}/r.${cx >> 5}.${cz >> 5}.mca`;
      if (!files.has(name)) files.set(name, []);
      const z = zlib.deflateSync(data, { level: 9 }), body = Buffer.alloc(Math.ceil((z.length + 5) / 4096) * 4096);
      body.writeUInt32BE(z.length + 1, 0);
      body[4] = 2;
      z.copy(body, 5);
      files.get(name).push([(cz & 31) * 32 + (cx & 31), body]);
    }
  }
  const out = {};
  for (const [name, chunks] of files) {
    const head = Buffer.alloc(8192);
    let sector = 2;
    for (const [i, body] of chunks) {
      const n = body.length / 4096;
      if (n > 255) throw new Error('a chunk is too large');
      head.writeUInt32BE(sector * 256 + n, i * 4);
      head.writeUInt32BE(1, 4096 + i * 4);
      sector += n;
    }
    out[name] = Buffer.concat([head, ...chunks.map((c) => c[1])]);
  }
  return out;
}

// ---- the one file

/** A plain ZIP, always with the same date, so that the same castle gives the same file. */
function zip(files) {
  const parts = [], table = [];
  let at = 0;
  for (const [name, data] of Object.entries(files)) {
    const n = Buffer.from(name), z = zlib.deflateRawSync(data, { level: 9 }), h = Buffer.alloc(30);
    h.writeUInt32LE(0x04034B50, 0);
    h.writeUInt16LE(20, 4);
    h.writeUInt16LE(8, 8);
    h.writeUInt32LE(0x5C210000, 10); // 1 January 2026
    h.writeUInt32LE(zlib.crc32(data), 14);
    h.writeUInt32LE(z.length, 18);
    h.writeUInt32LE(data.length, 22);
    h.writeUInt16LE(n.length, 26);
    const c = Buffer.alloc(46);
    c.writeUInt32LE(0x02014B50, 0);
    c.writeUInt16LE(20, 4);
    h.copy(c, 6, 4, 30);
    c.writeUInt32LE(at, 42);
    parts.push(h, n, z);
    table.push(c, n);
    at += h.length + n.length + z.length;
  }
  const end = Buffer.alloc(22), size = table.reduce((s, b) => s + b.length, 0), many = Object.keys(files).length;
  end.writeUInt32LE(0x06054B50, 0);
  end.writeUInt16LE(many, 8);
  end.writeUInt16LE(many, 10);
  end.writeUInt32LE(size, 12);
  end.writeUInt32LE(at, 16);
  return Buffer.concat([...parts, ...table, end]);
}

/** JSON for people to change: a list of plain values stays on one line. A list begins with a new line here, a bracket in a name does not. */
const readable = (value) => JSON.stringify(value, null, 2).replace(/\[\n[^[\]{}]*\]/g, (list) => `[${JSON.parse(list).map((v) => JSON.stringify(v)).join(', ')}]`) + '\n';

/**
 * @param places what `castle.json` in the file says
 * @param land   how large the grid is, and how its blocks' names are read: another castle's `grid.js` may say it otherwise
 * @param more   other files for the ZIP, by name
 */
function write(grid, lit, file, places, boats, land = LAND, more = {}) {
  const data = zip({ 'castle.json': Buffer.from(readable(places)), ...regions('region', (x, z) => chunk(grid, lit, x, z, land), land), ...regions('entities', (x, z) => things(boats, x, z), land), ...more });
  fs.writeFileSync(file, data);
  return data.length;
}

module.exports = { write, nbt, tree, text, int };
