// Compares the stored biomes of two region files (B-111): the second exactness check for a chunk generation speed
// addition. Two runs of the same seed and square, one with the addition on and one with it off, must hold the same
// biome in every 4x4x4 cell of every section (blocks cannot be the test: ores differ between launches of the same
// seed, see reference/research/unium/speed-additions.md).
//
//   node prototypes/unium-bench/biomes.js <a.mca> <b.mca> [--json <out.json>]
//
// The files are the centre region `run.js --keep-region` copies out of the scratch world (standard Anvil). Only
// chunks whose Status is minecraft:full in both files are compared; the rest are counted. Every run ends with a
// control: one cell of the first file is changed in memory and the comparison must report exactly that one cell,
// so "identical" is never the answer of a comparison that cannot see a difference.
//
// Exit 0: every compared cell identical (and at least one chunk compared). 1: differences, or nothing to compare.
// 2: could not read a file.
'use strict';
const fs = require('fs');
const zlib = require('zlib');

// ---- NBT (big-endian, Java edition), just enough to walk a chunk; long arrays are kept as raw bytes ----

function readNbt(buf) {
  let pos = 0;
  const str = () => { const n = buf.readUInt16BE(pos); pos += 2; const s = buf.toString('utf8', pos, pos + n); pos += n; return s; };
  const payload = (type) => {
    switch (type) {
      case 1: return buf.readInt8(pos++);
      case 2: pos += 2; return buf.readInt16BE(pos - 2);
      case 3: pos += 4; return buf.readInt32BE(pos - 4);
      case 4: pos += 8; return buf.readBigInt64BE(pos - 8);
      case 5: pos += 4; return buf.readFloatBE(pos - 4);
      case 6: pos += 8; return buf.readDoubleBE(pos - 8);
      case 7: { const n = buf.readInt32BE(pos); pos += 4 + n; return { bytes: n }; }
      case 8: return str();
      case 9: {
        const inner = buf.readUInt8(pos++);
        const n = buf.readInt32BE(pos);
        pos += 4;
        const list = [];
        for (let i = 0; i < n; i++) list.push(payload(inner));
        return list;
      }
      case 10: {
        const out = {};
        for (;;) {
          const t = buf.readUInt8(pos++);
          if (t === 0) return out;
          const name = str();
          out[name] = payload(t);
        }
      }
      case 11: { const n = buf.readInt32BE(pos); pos += 4 + 4 * n; return { ints: n }; }
      case 12: { const n = buf.readInt32BE(pos); pos += 4; const at = pos; pos += 8 * n; return { longs: n, at }; }
      default: throw new Error(`unknown NBT tag type ${type} at byte ${pos}`);
    }
  };
  const rootType = buf.readUInt8(pos++);
  if (rootType !== 10) throw new Error(`chunk NBT does not start with a compound (tag ${rootType})`);
  str();
  return payload(10);
}

// ---- Anvil ----

// Returns Map("x,z" -> { status, sections: Map(sectionY -> string[64] | string) }): a section's biomes as its 64
// cell names (index (y * 4 + z) * 4 + x), or one name when the whole section holds a single biome.
function readRegion(file) {
  const data = fs.readFileSync(file);
  if (data.length < 8192) throw new Error(`${file}: shorter than a region header`);
  const chunks = new Map();
  for (let i = 0; i < 1024; i++) {
    const entry = data.readUInt32BE(4 * i);
    const sector = entry >>> 8;
    if (!sector) continue;
    const at = sector * 4096;
    const length = data.readUInt32BE(at);
    const compression = data.readUInt8(at + 4);
    if (compression & 0x80) throw new Error(`${file}: chunk ${i} is kept in an external .mcc file, which this tool does not read`);
    const raw = data.subarray(at + 5, at + 4 + length);
    let nbt;
    if (compression === 2) nbt = zlib.inflateSync(raw);
    else if (compression === 1) nbt = zlib.gunzipSync(raw);
    else if (compression === 3) nbt = raw;
    else throw new Error(`${file}: chunk ${i} uses compression type ${compression}, which this tool does not read`);
    const chunk = readNbt(nbt);
    const sections = new Map();
    for (const s of chunk.sections || []) {
      if (!s.biomes) continue;
      sections.set(s.Y, unpackBiomes(s.biomes, nbt, `${file} chunk ${chunk.xPos},${chunk.zPos} section ${s.Y}`));
    }
    chunks.set(`${chunk.xPos},${chunk.zPos}`, { status: chunk.Status, sections });
  }
  return chunks;
}

// A section's biome container as written by PalettedContainer.pack: a palette, and (when it has more than one
// entry) 64 indexes of ceil(log2(palette size)) bits each, packed into longs lowest bits first, never across longs.
function unpackBiomes(biomes, nbt, where) {
  const palette = biomes.palette;
  if (!Array.isArray(palette) || !palette.length) throw new Error(`${where}: no biome palette`);
  if (palette.length === 1) return palette[0];
  if (!biomes.data) throw new Error(`${where}: a palette of ${palette.length} without data`);
  const bits = Math.ceil(Math.log2(palette.length));
  const perLong = Math.floor(64 / bits);
  if (biomes.data.longs !== Math.ceil(64 / perLong)) throw new Error(`${where}: ${biomes.data.longs} longs for ${bits}-bit cells, expected ${Math.ceil(64 / perLong)}`);
  const mask = (1n << BigInt(bits)) - 1n;
  const cells = new Array(64);
  for (let i = 0; i < 64; i++) {
    const word = nbt.readBigUInt64BE(biomes.data.at + 8 * Math.floor(i / perLong));
    const index = Number((word >> BigInt(bits * (i % perLong))) & mask);
    if (index >= palette.length) throw new Error(`${where}: cell ${i} points past the palette`);
    cells[i] = palette[index];
  }
  return cells;
}

const cell = (section, i) => (typeof section === 'string' ? section : section[i]);

// ---- comparison ----

function compare(a, b) {
  const out = { onlyA: 0, onlyB: 0, notFull: 0, chunks: 0, identicalChunks: 0, sections: 0, differingSections: 0, cells: 0, differingCells: 0, pairs: new Map(), examples: [] };
  for (const key of b.keys()) if (!a.has(key)) out.onlyB++;
  for (const [key, ca] of a) {
    const cb = b.get(key);
    if (!cb) { out.onlyA++; continue; }
    if (ca.status !== 'minecraft:full' || cb.status !== 'minecraft:full') { out.notFull++; continue; }
    out.chunks++;
    let chunkSame = true;
    const ys = new Set([...ca.sections.keys(), ...cb.sections.keys()]);
    for (const y of ys) {
      out.sections++;
      const sa = ca.sections.get(y);
      const sb = cb.sections.get(y);
      let differing = 0;
      for (let i = 0; i < 64; i++) {
        out.cells++;
        const va = sa === undefined ? '(no section)' : cell(sa, i);
        const vb = sb === undefined ? '(no section)' : cell(sb, i);
        if (va !== vb) {
          differing++;
          const pair = `${va} -> ${vb}`;
          out.pairs.set(pair, (out.pairs.get(pair) || 0) + 1);
          if (out.examples.length < 10) out.examples.push(`chunk ${key} section ${y} cell x${i & 3} y${i >> 4} z${(i >> 2) & 3}: ${pair}`);
        }
      }
      if (differing) { out.differingSections++; out.differingCells += differing; chunkSame = false; }
    }
    if (chunkSame) out.identicalChunks++;
  }
  return out;
}

// The control: a copy of `a` with one cell of its first full chunk renamed must differ from `a` in exactly that cell.
function control(a) {
  for (const [key, chunk] of a) {
    if (chunk.status !== 'minecraft:full' || !chunk.sections.size) continue;
    const [y, section] = chunk.sections.entries().next().value;
    const changed = typeof section === 'string' ? new Array(64).fill(section) : section.slice();
    changed[37] = 'control:changed';
    const copy = new Map(a);
    copy.set(key, { status: chunk.status, sections: new Map(chunk.sections).set(y, changed) });
    const r = compare(a, copy);
    return r.differingCells === 1 && r.differingSections === 1 && r.identicalChunks === r.chunks - 1;
  }
  return false;
}

function main(argv) {
  const files = [];
  let jsonOut = null;
  for (let i = 0; i < argv.length; i++) {
    if (argv[i] === '--json') jsonOut = argv[++i];
    else files.push(argv[i]);
  }
  if (files.length !== 2) { console.error('usage: node prototypes/unium-bench/biomes.js <a.mca> <b.mca> [--json <out.json>]'); return 2; }
  let a;
  let b;
  try { a = readRegion(files[0]); b = readRegion(files[1]); } catch (e) { console.error(e.message); return 2; }
  const r = compare(a, b);
  const controlOk = control(a);
  console.log(`a: ${files[0]} (${a.size} chunks)`);
  console.log(`b: ${files[1]} (${b.size} chunks)`);
  console.log(`compared ${r.chunks} chunks that are full in both (${r.onlyA} only in a, ${r.onlyB} only in b, ${r.notFull} not full in one)`);
  console.log(`chunks with identical biomes: ${r.identicalChunks} of ${r.chunks}`);
  console.log(`sections: ${r.sections - r.differingSections} of ${r.sections} identical; cells: ${r.cells - r.differingCells} of ${r.cells} identical`);
  const pairs = [...r.pairs].sort((x, y) => y[1] - x[1]);
  if (pairs.length) {
    console.log('differing cells by biome pair (a -> b):');
    for (const [pair, n] of pairs.slice(0, 20)) console.log(`  ${String(n).padStart(7)}  ${pair}`);
    console.log('first differences:');
    for (const e of r.examples) console.log(`  ${e}`);
  }
  console.log(`control (one changed cell must be reported as one difference): ${controlOk ? 'passed' : 'FAILED'}`);
  if (jsonOut) fs.writeFileSync(jsonOut, JSON.stringify({ a: files[0], b: files[1], ...r, pairs, controlOk }, null, 2));
  if (!controlOk) { console.error('the control failed: this comparison proves nothing'); return 1; }
  if (!r.chunks) { console.error('no chunk is full in both files: nothing was compared'); return 1; }
  return r.differingCells ? 1 : 0;
}

if (require.main === module) process.exitCode = main(process.argv.slice(2));
module.exports = { readRegion, unpackBiomes, compare, control };
