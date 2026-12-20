// Minimal reader for Minecraft 1.21.1 region files (.mca) and chunk NBT, for the B-109 diagnosis scripts in this
// folder. readRegion(file) -> Map "cx,cz" -> chunk NBT (plain objects; long arrays stay Buffers). decodeSection(sec)
// -> { blocks: string[4096] (block names, index (y*16+z)*16+x), biomes: string[64] (index (y*4+z)*4+x) }.
// Handles zlib, gzip and uncompressed chunks; throws on LZ4 or external (.mcc) chunks rather than guessing.
const fs = require('fs');
const zlib = require('zlib');

function parseNbt(buf) {
  let p = 0;
  const u8 = () => buf[p++];
  const i16 = () => { const v = buf.readInt16BE(p); p += 2; return v; };
  const u16 = () => { const v = buf.readUInt16BE(p); p += 2; return v; };
  const i32 = () => { const v = buf.readInt32BE(p); p += 4; return v; };
  const str = () => { const n = u16(); const s = buf.toString('utf8', p, p + n); p += n; return s; };
  function payload(t) {
    switch (t) {
      case 1: return buf.readInt8(p++);
      case 2: return i16();
      case 3: return i32();
      case 4: { const v = buf.readBigInt64BE(p); p += 8; return v; }
      case 5: { const v = buf.readFloatBE(p); p += 4; return v; }
      case 6: { const v = buf.readDoubleBE(p); p += 8; return v; }
      case 7: { const n = i32(); const v = buf.subarray(p, p + n); p += n; return v; }
      case 8: return str();
      case 9: { const et = u8(); const n = i32(); const a = []; for (let i = 0; i < n; i++) a.push(payload(et)); return a; }
      case 10: { const o = {}; for (;;) { const ct = u8(); if (ct === 0) break; const name = str(); o[name] = payload(ct); } return o; }
      case 11: { const n = i32(); const a = []; for (let i = 0; i < n; i++) a.push(i32()); return a; }
      case 12: { const n = i32(); const v = buf.subarray(p, p + 8 * n); p += 8 * n; return v; }
      default: throw new Error(`NBT tag type ${t} at ${p}`);
    }
  }
  const t = u8();
  if (t !== 10) throw new Error('NBT root is not a compound');
  str();
  return payload(10);
}

function readRegion(file) {
  const buf = fs.readFileSync(file);
  const m = file.replace(/\\/g, '/').match(/r\.(-?\d+)\.(-?\d+)\.mca$/);
  const rx = Number(m[1]), rz = Number(m[2]);
  const chunks = new Map();
  for (let i = 0; i < 1024; i++) {
    const off = (buf[4 * i] << 16) | (buf[4 * i + 1] << 8) | buf[4 * i + 2];
    if (!off) continue;
    const at = off * 4096;
    const len = buf.readUInt32BE(at);
    const comp = buf[at + 4];
    const data = buf.subarray(at + 5, at + 4 + len);
    let raw;
    if (comp === 2) raw = zlib.inflateSync(data);
    else if (comp === 1) raw = zlib.gunzipSync(data);
    else if (comp === 3) raw = data;
    else throw new Error(`${file}: chunk ${i} uses compression ${comp}, not handled`);
    const cx = rx * 32 + (i & 31), cz = rz * 32 + (i >> 5);
    chunks.set(`${cx},${cz}`, parseNbt(raw));
  }
  return chunks;
}

function unpack(data, bits, count, palette) {
  const out = new Array(count);
  if (!bits || !data || !data.length) { out.fill(palette[0]); return out; }
  const per = Math.floor(64 / bits);
  const mask = bits === 32 ? 0xffffffff : (2 ** bits) - 1;
  for (let i = 0; i < count; i++) {
    const li = Math.floor(i / per);
    const o = (i % per) * bits;
    const hi = data.readUInt32BE(8 * li), lo = data.readUInt32BE(8 * li + 4);
    let v;
    if (o + bits <= 32) v = Math.floor(lo / 2 ** o) & mask;
    else if (o >= 32) v = Math.floor(hi / 2 ** (o - 32)) & mask;
    else v = Math.floor(lo / 2 ** o) + (hi & ((2 ** (bits - (32 - o))) - 1)) * 2 ** (32 - o);
    out[i] = palette[v];
  }
  return out;
}

const ceillog2 = (n) => (n <= 1 ? 0 : Math.ceil(Math.log2(n)));

function decodeSection(sec) {
  const bs = sec.block_states, bi = sec.biomes;
  let blocks = null, biomes = null;
  if (bs && bs.palette) {
    const pal = bs.palette.map((e) => e.Name);
    const bits = pal.length <= 1 ? 0 : Math.max(4, ceillog2(pal.length));
    blocks = unpack(bs.data, bits, 4096, pal);
  }
  if (bi && bi.palette) biomes = unpack(bi.data, ceillog2(bi.palette.length), 64, bi.palette);
  return { blocks, biomes };
}

module.exports = { parseNbt, readRegion, decodeSection };