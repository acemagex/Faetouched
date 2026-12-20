'use strict';
// Reads chunks out of a COPY of a world's region files (Minecraft 1.21.1), with no dependencies. Never point it at a save.
//   const w = open(dir)            dir holds region/ and entities/ with the r.X.Z.mca files wanted
//   w.block(x, y, z)               the block's name and properties: { name, props }, or null where no chunk was copied
//   w.entities(id)                 every saved entity of that ID, as plain data
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

// One NBT compound. Longs as BigInt, byte, int and long arrays as arrays.
function nbt(buf) {
  let at = 0;
  const str = () => { const n = buf.readUInt16BE(at), s = buf.toString('utf8', at + 2, at + 2 + n); at += 2 + n; return s; };
  const read = (type) => {
    switch (type) {
      case 1: return buf.readInt8(at++);
      case 2: at += 2; return buf.readInt16BE(at - 2);
      case 3: at += 4; return buf.readInt32BE(at - 4);
      case 4: at += 8; return buf.readBigInt64BE(at - 8);
      case 5: at += 4; return buf.readFloatBE(at - 4);
      case 6: at += 8; return buf.readDoubleBE(at - 8);
      case 7: { const n = read(3); at += n; return Array.from(buf.subarray(at - n, at)); }
      case 8: return str();
      case 9: { const t = buf.readInt8(at++), n = read(3), out = []; for (let i = 0; i < n; i++) out.push(read(t)); return out; }
      case 10: { const out = {}; for (;;) { const t = buf.readInt8(at++); if (!t) return out; const k = str(); out[k] = read(t); } }
      case 11: { const n = read(3), out = []; for (let i = 0; i < n; i++) out.push(read(3)); return out; }
      case 12: { const n = read(3), out = []; for (let i = 0; i < n; i++) out.push(read(4)); return out; }
      default: throw new Error(`NBT tag ${type} at ${at}`);
    }
  };
  at = 1; str();
  return read(10);
}

function chunks(file) { // "cx,cz" inside the region -> its data
  const buf = fs.readFileSync(file), out = new Map();
  for (let i = 0; i < 1024; i++) {
    const at = buf.readUIntBE(i * 4, 3) * 4096;
    if (!at) continue;
    const size = buf.readUInt32BE(at), kind = buf[at + 4], data = buf.subarray(at + 5, at + 4 + size);
    if (![1, 2, 3].includes(kind)) throw new Error(`${file}: chunk ${i} is packed in way ${kind}`);
    out.set(`${i % 32},${Math.floor(i / 32)}`, () => nbt(kind === 1 ? zlib.gunzipSync(data) : kind === 2 ? zlib.inflateSync(data) : data));
  }
  return out;
}

function open(dir) {
  const files = new Map(), loaded = new Map(), get = (sub, cx, cz) => {
    const name = `${sub}/r.${cx >> 5}.${cz >> 5}.mca`;
    if (!files.has(name)) files.set(name, fs.existsSync(path.join(dir, name)) ? chunks(path.join(dir, name)) : null);
    const key = `${name}:${cx},${cz}`, file = files.get(name);
    if (!loaded.has(key)) { const c = file && file.get(`${cx & 31},${cz & 31}`); loaded.set(key, c ? c() : null); }
    return loaded.get(key);
  };
  const sections = new Map();
  return {
    block(x, y, z) {
      const key = `${x >> 4},${y >> 4},${z >> 4}`;
      if (!sections.has(key)) {
        const c = get('region', x >> 4, z >> 4), s = c && c.sections.find((q) => q.Y === (y >> 4));
        const pal = s && s.block_states && s.block_states.palette, bits = pal && Math.max(4, Math.ceil(Math.log2(pal.length))), per = bits && Math.floor(64 / bits);
        sections.set(key, !c ? null : !pal ? () => ({ name: 'minecraft:air' }) : (i) => pal[!s.block_states.data ? 0 : Number((BigInt.asUintN(64, s.block_states.data[Math.floor(i / per)]) >> BigInt((i % per) * bits)) & ((1n << BigInt(bits)) - 1n))]);
      }
      const s = sections.get(key), b = s && s(((y & 15) << 8) | ((z & 15) << 4) | (x & 15));
      return b && { name: b.name || b.Name, props: b.Properties || {} };
    },
    entities(id) {
      const out = [];
      for (const f of fs.readdirSync(path.join(dir, 'entities'))) for (const c of chunks(path.join(dir, 'entities', f)).values()) out.push(...(c().Entities || []).filter((e) => e.id === id));
      return out;
    },
  };
}

module.exports = { open, nbt };
