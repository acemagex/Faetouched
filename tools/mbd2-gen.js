// Writes Multiblocked2 machine files (.cm, .sm, .mb) from JSON specs kept in git, so
// no machine is made by hand in MBD2's editor. MBD2 fails silently on almost
// every mistake in these files, so every spec is validated first and nothing is
// written unless all of them pass. Format: knowledge/technical/mbd2/mbd2-file-format.md.
//
//   node tools/mbd2-gen.js                 validate every mbd2/machines/*.json, then write all
//   node tools/mbd2-gen.js --check         validate and compare each output byte for byte; writes nothing
//   node tools/mbd2-gen.js --decode <file> print any .sm/.cm/NBT file as a tree with tag types
//
// A spec: { "kind": "create_machine" | "machine" | "multiblock", "name": "<its file name>",
//           "definition": { ...data.definition... }, "comment": "optional, ignored",
//           "gate": "optional: a file under minecraft/, e.g. local/spike.json" }
// A multiblock also has "predicates" (named block tests) and "pattern" (the structure drawn in rows of symbols):
// mbd2/README.md, "A multiblock". Each predicate becomes its own file beside the .mb, which names it by path.
// A spec with a gate is left out entirely (not validated, written or checked) unless that file exists and holds
// something other than nothing or JSON null: a throwaway machine stays off in normal play (B-089).
// Typing: string -> TAG_String; true/false -> TAG_Byte 1/0; integer -> TAG_Int;
// {"f": n} TAG_Float; {"d": n} TAG_Double; {"b": n} TAG_Byte; {"l": n} TAG_Long; {"int_array": [n, ...]} TAG_Int_Array;
// array -> TAG_List (empty: element type TAG_End, as the editor writes it);
// object -> TAG_Compound, keys in the spec's order.
//
// Exit 0: done. 1: a validation error, or --check found a difference. 2: bad
// usage, or a file couldn't be read.
'use strict';
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

const REPO = path.join(__dirname, '..');

// ---------------------------------------------------------------- NBT

const TAG = { END: 0, BYTE: 1, SHORT: 2, INT: 3, LONG: 4, FLOAT: 5, DOUBLE: 6, BYTE_ARRAY: 7, STRING: 8,
  LIST: 9, COMPOUND: 10, INT_ARRAY: 11, LONG_ARRAY: 12 };
const TAG_NAMES = ['end', 'byte', 'short', 'int', 'long', 'float', 'double', 'byte_array', 'string', 'list',
  'compound', 'int_array', 'long_array'];

// A named error: the code is what tests and readers match on.
class GenError extends Error {
  constructor(code, where, message) {
    super(message);
    this.code = code;
    this.where = where || '';
  }
}

const WRAPPERS = { f: TAG.FLOAT, d: TAG.DOUBLE, b: TAG.BYTE, l: TAG.LONG };

function isPlainObject(v) {
  return v !== null && typeof v === 'object' && !Array.isArray(v);
}

// {"f": 4} and friends: one key from WRAPPERS holding a number (or a string for a long).
function isWrapper(v) {
  if (!isPlainObject(v)) return false;
  const keys = Object.keys(v);
  return keys.length === 1 && keys[0] in WRAPPERS && (typeof v[keys[0]] === 'number' || typeof v[keys[0]] === 'string');
}

// {"int_array": [1, 2]}: a TAG_Int_Array, which NBT keeps apart from a list of ints (getIntArray reads only the first).
function isIntArray(v) {
  return isPlainObject(v) && Object.keys(v).length === 1 && Array.isArray(v.int_array);
}

// Plain JSON (with the wrappers) -> { type, value } nodes. Compounds keep key order.
function toNode(v, where) {
  where = where || '(root)';
  if (typeof v === 'string') return { type: TAG.STRING, value: v };
  if (typeof v === 'boolean') return { type: TAG.BYTE, value: v ? 1 : 0 };
  if (typeof v === 'number') {
    if (!Number.isInteger(v)) throw new GenError('TYPE_NUMBER', where, `${v} is not an integer: write {f: n} or {d: n}`);
    if (v < -2147483648 || v > 2147483647) throw new GenError('TYPE_NUMBER', where, `${v} doesn't fit TAG_Int: write {l: n}`);
    return { type: TAG.INT, value: v };
  }
  if (v === null || v === undefined) throw new GenError('TYPE_NULL', where, 'null has no NBT type: leave the key out');
  if (Array.isArray(v)) {
    const items = v.map((x, i) => toNode(x, `${where}[${i}]`));
    const elemType = items.length ? items[0].type : TAG.END;
    items.forEach((it, i) => {
      if (it.type !== elemType) {
        throw new GenError('TYPE_LIST_MIXED', `${where}[${i}]`,
          `a list holds one tag type: element 0 is ${TAG_NAMES[elemType]}, this one ${TAG_NAMES[it.type]}`);
      }
    });
    return { type: TAG.LIST, elemType, value: items };
  }
  if (isIntArray(v)) {
    v.int_array.forEach((n, i) => {
      if (!Number.isInteger(n) || n < -2147483648 || n > 2147483647) throw new GenError('TYPE_WRAPPER', `${where}[${i}]`, `${JSON.stringify(n)} in an int_array is not a 32-bit integer`);
    });
    return { type: TAG.INT_ARRAY, value: v.int_array.slice() };
  }
  if (isWrapper(v)) {
    const k = Object.keys(v)[0];
    const n = v[k];
    if (k === 'l') {
      let big;
      if (typeof n === 'string' && /^-?\d+$/.test(n)) big = BigInt(n);
      else if (typeof n === 'number' && Number.isSafeInteger(n)) big = BigInt(n);
      else throw new GenError('TYPE_WRAPPER', where, `{l: ${JSON.stringify(n)}} needs an integer (a string for big values)`);
      if (big < -(2n ** 63n) || big >= 2n ** 63n) throw new GenError('TYPE_WRAPPER', where, `${n} doesn't fit TAG_Long`);
      return { type: TAG.LONG, value: big };
    }
    if (typeof n !== 'number' || !Number.isFinite(n)) {
      throw new GenError('TYPE_WRAPPER', where, `{${k}: ${JSON.stringify(n)}} needs a finite number`);
    }
    if (k === 'b') {
      if (!Number.isInteger(n) || n < -128 || n > 127) throw new GenError('TYPE_WRAPPER', where, `{b: ${n}} needs an integer from -128 to 127`);
      return { type: TAG.BYTE, value: n };
    }
    return { type: WRAPPERS[k], value: n };
  }
  if (isPlainObject(v)) {
    return { type: TAG.COMPOUND, value: Object.keys(v).map(k => [k, toNode(v[k], where === '(root)' ? k : `${where}.${k}`)]) };
  }
  throw new GenError('TYPE_NULL', where, `a ${typeof v} has no NBT type`);
}

// Java's modified UTF-8 (DataOutput.writeUTF): NUL as C0 80, surrogates one by one.
function encodeMUtf8(s) {
  const out = [];
  for (let i = 0; i < s.length; i++) {
    const c = s.charCodeAt(i);
    if (c !== 0 && c < 0x80) out.push(c);
    else if (c < 0x800) out.push(0xc0 | (c >> 6), 0x80 | (c & 0x3f));
    else out.push(0xe0 | (c >> 12), 0x80 | ((c >> 6) & 0x3f), 0x80 | (c & 0x3f));
  }
  return Buffer.from(out);
}

function decodeMUtf8(buf) {
  let s = '';
  for (let i = 0; i < buf.length;) {
    const a = buf[i];
    if (a < 0x80) { s += String.fromCharCode(a); i += 1; }
    else if ((a & 0xe0) === 0xc0) { s += String.fromCharCode(((a & 0x1f) << 6) | (buf[i + 1] & 0x3f)); i += 2; }
    else { s += String.fromCharCode(((a & 0x0f) << 12) | ((buf[i + 1] & 0x3f) << 6) | (buf[i + 2] & 0x3f)); i += 3; }
  }
  return s;
}

function encode(rootNode, rootName) {
  const parts = [];
  const u8 = n => { const b = Buffer.alloc(1); b.writeInt8(n > 127 ? n - 256 : n); parts.push(b); };
  const i32 = n => { const b = Buffer.alloc(4); b.writeInt32BE(n); parts.push(b); };
  const str = s => {
    const b = encodeMUtf8(s);
    if (b.length > 65535) throw new GenError('TYPE_STRING', '', `a string of ${b.length} bytes is longer than NBT allows (65535)`);
    const h = Buffer.alloc(2); h.writeUInt16BE(b.length); parts.push(h, b);
  };
  function payload(node) {
    switch (node.type) {
      case TAG.BYTE: u8(node.value); break;
      case TAG.SHORT: { const b = Buffer.alloc(2); b.writeInt16BE(node.value); parts.push(b); break; }
      case TAG.INT: i32(node.value); break;
      case TAG.LONG: { const b = Buffer.alloc(8); b.writeBigInt64BE(BigInt(node.value)); parts.push(b); break; }
      case TAG.FLOAT: { const b = Buffer.alloc(4); b.writeFloatBE(node.value); parts.push(b); break; }
      case TAG.DOUBLE: { const b = Buffer.alloc(8); b.writeDoubleBE(node.value); parts.push(b); break; }
      case TAG.STRING: str(node.value); break;
      case TAG.LIST: u8(node.elemType); i32(node.value.length); node.value.forEach(payload); break;
      case TAG.COMPOUND:
        for (const [k, child] of node.value) { u8(child.type); str(k); payload(child); }
        u8(TAG.END);
        break;
      case TAG.INT_ARRAY: i32(node.value.length); node.value.forEach(i32); break;
      default: throw new GenError('TYPE_NULL', '', `can't encode tag type ${node.type}`);
    }
  }
  u8(rootNode.type);
  str(rootName || '');
  payload(rootNode);
  return Buffer.concat(parts);
}

// Any NBT file -> { gzip, name, node, trailing }. Throws on a truncated or unknown tag.
function decode(input) {
  let buf = input;
  const gzip = buf.length >= 2 && buf[0] === 0x1f && buf[1] === 0x8b;
  if (gzip) buf = zlib.gunzipSync(buf);
  let p = 0;
  const need = n => { if (p + n > buf.length) throw new Error(`truncated at byte ${p}: wanted ${n} more of ${buf.length}`); };
  const u8 = () => { need(1); return buf[p++]; };
  const i8 = () => { need(1); return buf.readInt8(p++); };
  const i16 = () => { need(2); const v = buf.readInt16BE(p); p += 2; return v; };
  const i32 = () => { need(4); const v = buf.readInt32BE(p); p += 4; return v; };
  const str = () => { need(2); const n = buf.readUInt16BE(p); p += 2; need(n); const s = decodeMUtf8(buf.subarray(p, p + n)); p += n; return s; };
  const count = () => { const n = i32(); if (n < 0) throw new Error(`negative length ${n} at byte ${p - 4}`); return n; };
  function payload(t) {
    switch (t) {
      case TAG.BYTE: return { type: t, value: i8() };
      case TAG.SHORT: return { type: t, value: i16() };
      case TAG.INT: return { type: t, value: i32() };
      case TAG.LONG: { need(8); const v = buf.readBigInt64BE(p); p += 8; return { type: t, value: v }; }
      case TAG.FLOAT: { need(4); const v = buf.readFloatBE(p); p += 4; return { type: t, value: v }; }
      case TAG.DOUBLE: { need(8); const v = buf.readDoubleBE(p); p += 8; return { type: t, value: v }; }
      case TAG.BYTE_ARRAY: { const n = count(); need(n); const v = Array.from(buf.subarray(p, p + n), x => (x > 127 ? x - 256 : x)); p += n; return { type: t, value: v }; }
      case TAG.STRING: return { type: t, value: str() };
      case TAG.LIST: {
        const elemType = u8();
        const n = count();
        const value = [];
        for (let i = 0; i < n; i++) value.push(payload(elemType));
        return { type: t, elemType, value };
      }
      case TAG.COMPOUND: {
        const value = [];
        for (;;) {
          const ct = u8();
          if (ct === TAG.END) break;
          const name = str();
          value.push([name, payload(ct)]);
        }
        return { type: t, value };
      }
      case TAG.INT_ARRAY: { const n = count(); const v = []; for (let i = 0; i < n; i++) v.push(i32()); return { type: t, value: v }; }
      case TAG.LONG_ARRAY: { const n = count(); need(8 * n); const v = []; for (let i = 0; i < n; i++) { v.push(buf.readBigInt64BE(p)); p += 8; } return { type: t, value: v }; }
      default: throw new Error(`unknown tag type ${t} at byte ${p - 1}`);
    }
  }
  const rootType = u8();
  if (rootType === TAG.END) throw new Error('the file starts with TAG_End: no root tag');
  const name = str();
  const node = payload(rootType);
  return { gzip, name, node, trailing: buf.length - p };
}

// The shortest decimal that reads back as the same float32.
function floatText(v) {
  if (!Number.isFinite(v)) return String(v);
  for (let p = 1; p <= 9; p++) {
    const s = Number(v.toPrecision(p));
    if (Math.fround(s) === v) return String(s);
  }
  return String(v);
}

// Node -> the spec's JSON form (bytes as {b}, floats as {f}, ...), for comparisons.
function toPlain(node) {
  switch (node.type) {
    case TAG.BYTE: return { b: node.value };
    case TAG.SHORT: return { s: node.value };
    case TAG.INT: return node.value;
    case TAG.LONG: return { l: node.value >= BigInt(Number.MIN_SAFE_INTEGER) && node.value <= BigInt(Number.MAX_SAFE_INTEGER) ? Number(node.value) : node.value.toString() };
    case TAG.FLOAT: return { f: Number(floatText(node.value)) };
    case TAG.DOUBLE: return { d: node.value };
    case TAG.STRING: return node.value;
    case TAG.LIST: return node.value.map(toPlain);
    case TAG.COMPOUND: { const o = {}; for (const [k, c] of node.value) o[k] = toPlain(c); return o; }
    case TAG.INT_ARRAY: return { int_array: node.value.slice() };
    default: return { [TAG_NAMES[node.type]]: node.value.map(String) };
  }
}

// One child of a compound node by key, or undefined.
function child(node, key) {
  if (!node || node.type !== TAG.COMPOUND) return undefined;
  const e = node.value.find(([k]) => k === key);
  return e ? e[1] : undefined;
}

function formatTree(decoded) {
  const lines = [];
  function scalar(node) {
    switch (node.type) {
      case TAG.STRING: return JSON.stringify(node.value);
      case TAG.FLOAT: return floatText(node.value);
      case TAG.LONG: return node.value.toString();
      case TAG.BYTE_ARRAY: case TAG.INT_ARRAY: case TAG.LONG_ARRAY: {
        const shown = node.value.slice(0, 16).map(String).join(', ');
        return `[${shown}${node.value.length > 16 ? ', ...' : ''}]`;
      }
      default: return String(node.value);
    }
  }
  function walk(label, node, depth) {
    const pad = '  '.repeat(depth);
    if (node.type === TAG.COMPOUND) {
      lines.push(`${pad}${label}: compound (${node.value.length} ${node.value.length === 1 ? 'key' : 'keys'})`);
      for (const [k, c] of node.value) walk(k, c, depth + 1);
    } else if (node.type === TAG.LIST) {
      lines.push(`${pad}${label}: list of ${TAG_NAMES[node.elemType]} (${node.value.length})`);
      node.value.forEach((c, i) => walk(`[${i}]`, c, depth + 1));
    } else if (node.type === TAG.BYTE_ARRAY || node.type === TAG.INT_ARRAY || node.type === TAG.LONG_ARRAY) {
      lines.push(`${pad}${label}: ${TAG_NAMES[node.type]} (${node.value.length}) = ${scalar(node)}`);
    } else {
      lines.push(`${pad}${label}: ${TAG_NAMES[node.type]} = ${scalar(node)}`);
    }
  }
  walk(`${JSON.stringify(decoded.name)} (root)`, decoded.node, 0);
  return lines;
}

// ---------------------------------------------------------------- the pack: ids, namespaces, models

const KINDS = {
  create_machine: { folder: 'create_machine', suffix: '.cm', project: 'create_machine_project' },
  machine: { folder: 'machine', suffix: '.sm', project: 'single_machine_project' },
  multiblock: { folder: 'multiblock', suffix: '.mb', project: 'multiblock_machine_project' },
};
// Where a multiblock's predicates go: LDLib2 reads any file(./...) path inside the game folder with this suffix.
const PREDICATE_FOLDER = 'ldlib2/assets/mbd2/predicate';
const PREDICATE_SUFFIX = '.predicate.nbt';

// Every .txt dump in reference/dumps/ (not full/): the first word of each line;
// lines starting with # are comments (extra-ids.txt) or tags (tag-names.txt).
// blocks, fluids and blockTags (full/tags.txt, whose lines name the registry) also take the lines of every
// extra-ids*.txt, which don't say what they are; so an item's id or tag in a structure is caught unless one of those lists it.
function loadIds(root) {
  const dir = path.join(root, 'reference', 'dumps');
  const ids = new Set();
  const tags = new Set();
  const blocks = new Set();
  const fluids = new Set();
  const blockTags = new Set();
  if (!fs.existsSync(dir)) return { ids, tags, blocks, fluids, blockTags };
  const full = path.join(dir, 'full', 'tags.txt');
  if (fs.existsSync(full)) {
    for (const line of fs.readFileSync(full, 'utf8').split('\n')) {
      const m = /^#(\S+) \[block\]/.exec(line);
      if (m) blockTags.add(m[1]);
    }
  }
  for (const f of fs.readdirSync(dir).filter(n => n.endsWith('.txt')).sort()) {
    for (const raw of fs.readFileSync(path.join(dir, f), 'utf8').split('\n')) {
      const line = raw.replace(/\r$/, '').trim();
      if (!line) continue;
      if (line.startsWith('#')) {
        if (f === 'tag-names.txt') tags.add(line.slice(1).split(/\s/)[0]);
        continue;
      }
      const id = line.split(/\s/)[0];
      ids.add(id);
      const extra = /^extra-ids(-.+)?\.txt$/.test(f);
      if (f === 'block.txt' || extra) blocks.add(id);
      if (f === 'fluid.txt' || extra) fluids.add(id);
      if (extra) blockTags.add(id);
    }
  }
  return { ids, tags, blocks, fluids, blockTags };
}

function parseCsvLine(line) {
  const out = [];
  const re = /"((?:[^"]|"")*)"|([^,]*)/g;
  let m;
  while ((m = re.exec(line)) !== null) {
    out.push(m[1] !== undefined ? m[1].replace(/""/g, '"') : m[2]);
    if (re.lastIndex >= line.length) break;
    re.lastIndex++; // skip the comma
  }
  return out;
}

// Mod ids from reference/modlist.csv (the mod_ids column may hold several, space-separated),
// plus the pack's own namespaces from .claude/knowledge.json's ID guard (faetouched, kubejs).
function loadNamespaces(root) {
  const ns = new Set();
  const csv = path.join(root, 'reference', 'modlist.csv');
  if (fs.existsSync(csv)) {
    const lines = fs.readFileSync(csv, 'utf8').split('\n').map(l => l.replace(/\r$/, '')).filter(Boolean);
    const header = parseCsvLine(lines[0]);
    const col = header.indexOf('mod_ids');
    if (col >= 0) {
      for (const l of lines.slice(1)) for (const id of (parseCsvLine(l)[col] || '').split(/\s+/)) if (id) ns.add(id);
    }
  }
  for (const n of loadPackNamespaces(root)) ns.add(n);
  return ns;
}

// The pack's own namespaces (faetouched, kubejs), from .claude/knowledge.json's ID guard. A machine id must use one:
// MBD2 registers the block, item and block entity type under the id, so another mod's id would be registered twice,
// which stops the game at startup.
function loadPackNamespaces(root) {
  const ns = new Set();
  const kj = path.join(root, '.claude', 'knowledge.json');
  if (fs.existsSync(kj)) {
    try {
      const g = JSON.parse(fs.readFileSync(kj, 'utf8')).guard;
      for (const n of (g && g.namespaces) || []) ns.add(n);
    } catch (e) { /* the guard list is optional */ }
  }
  return ns;
}

// A zip's central directory, read without loading the whole jar.
function zipIndex(file) {
  const fd = fs.openSync(file, 'r');
  try {
    const size = fs.fstatSync(fd).size;
    const tailLen = Math.min(size, 65557);
    const tail = Buffer.alloc(tailLen);
    fs.readSync(fd, tail, 0, tailLen, size - tailLen);
    let end = -1;
    for (let i = tailLen - 22; i >= 0; i--) if (tail.readUInt32LE(i) === 0x06054b50) { end = i; break; }
    if (end < 0) throw new Error('not a zip file');
    const count = tail.readUInt16LE(end + 10);
    const cdSize = tail.readUInt32LE(end + 12);
    const cdOffset = tail.readUInt32LE(end + 16);
    if (count === 0xffff || cdOffset === 0xffffffff) throw new Error('zip64 archives are not supported');
    const cd = Buffer.alloc(cdSize);
    fs.readSync(fd, cd, 0, cdSize, cdOffset);
    const entries = new Map();
    let p = 0;
    for (let i = 0; i < count; i++) {
      if (cd.readUInt32LE(p) !== 0x02014b50) throw new Error(`bad central directory at entry ${i}`);
      const nameLength = cd.readUInt16LE(p + 28);
      entries.set(cd.toString('utf8', p + 46, p + 46 + nameLength), {
        method: cd.readUInt16LE(p + 10), packed: cd.readUInt32LE(p + 20), start: cd.readUInt32LE(p + 42),
      });
      p += 46 + nameLength + cd.readUInt16LE(p + 30) + cd.readUInt16LE(p + 32);
    }
    return entries;
  } finally {
    fs.closeSync(fd);
  }
}

function zipRead(file, entry) {
  const fd = fs.openSync(file, 'r');
  try {
    const head = Buffer.alloc(30);
    fs.readSync(fd, head, 0, 30, entry.start);
    const data = entry.start + 30 + head.readUInt16LE(26) + head.readUInt16LE(28);
    const packed = Buffer.alloc(entry.packed);
    fs.readSync(fd, packed, 0, entry.packed, data);
    if (entry.method === 0) return packed;
    if (entry.method === 8) return zlib.inflateRawSync(packed);
    throw new Error(`compression method ${entry.method} is not supported`);
  } finally {
    fs.closeSync(fd);
  }
}

// Where models and textures can come from: KubeJS assets, resource packs, enabled mod
// jars and the vanilla client jar (from Prism's libraries, by mmc-pack.json's version).
function defaultAssetSources(root) {
  const dirs = [];
  const zips = [];
  const kubejs = path.join(root, 'minecraft', 'kubejs', 'assets');
  if (fs.existsSync(kubejs)) dirs.push(kubejs);
  const rp = path.join(root, 'minecraft', 'resourcepacks');
  if (fs.existsSync(rp)) {
    for (const n of fs.readdirSync(rp).sort()) {
      const p = path.join(rp, n);
      if (fs.statSync(p).isDirectory() && fs.existsSync(path.join(p, 'assets'))) dirs.push(path.join(p, 'assets'));
      else if (/\.zip$/i.test(n)) zips.push(p);
    }
  }
  const mods = path.join(root, 'minecraft', 'mods');
  if (fs.existsSync(mods)) for (const n of fs.readdirSync(mods).sort()) if (/\.jar$/i.test(n)) zips.push(path.join(mods, n));
  let vanilla = null;
  try {
    const pack = JSON.parse(fs.readFileSync(path.join(root, 'mmc-pack.json'), 'utf8'));
    const mc = (pack.components || []).find(c => c.uid === 'net.minecraft');
    if (mc) {
      const v = mc.version;
      const jar = path.join(root, '..', '..', 'libraries', 'com', 'mojang', 'minecraft', v, `minecraft-${v}-client.jar`);
      if (fs.existsSync(jar)) { zips.push(jar); vanilla = jar; }
    }
  } catch (e) { /* no vanilla jar: minecraft: assets go unchecked, with a warning */ }
  return { dirs, zips, vanilla };
}

// Finds assets/<ns>/<rel> in the sources; returns { where, read() } or null.
function findAsset(ctx, ns, rel) {
  const src = ctx.assetSources;
  for (const d of src.dirs) {
    const p = path.join(d, ns, ...rel.split('/'));
    if (fs.existsSync(p)) return { where: path.relative(ctx.root, p).split(path.sep).join('/'), read: () => fs.readFileSync(p) };
  }
  const name = `assets/${ns}/${rel}`;
  for (const z of src.zips) {
    if (!ctx.zipCache.has(z)) {
      try { ctx.zipCache.set(z, zipIndex(z)); } catch (e) { ctx.zipCache.set(z, null); ctx.skippedZips.push(`${path.basename(z)} (${e.message})`); }
    }
    const idx = ctx.zipCache.get(z);
    if (idx && idx.has(name)) return { where: `${path.basename(z)}!/${name}`, read: () => zipRead(z, idx.get(name)) };
  }
  return null;
}

function parseLooseJson(text) {
  try { return JSON.parse(text); } catch (e) { /* some pack JSON has // comment lines */ }
  return JSON.parse(text.split('\n').filter(l => !/^\s*\/\//.test(l)).join('\n'));
}

// ---------------------------------------------------------------- validation

const ENUMS = {
  rotationState: ['ALL', 'NONE', 'Y_AXIS', 'NON_Y_AXIS'],
  frontRotation: ['FRONT', 'BACK', 'LEFT', 'RIGHT', 'UP', 'DOWN'],
  connectionType: ['SHAFT', 'SMALL_COGWHEEL', 'LARGE_COGWHEEL', 'SHAFT_AND_SMALL_COG', 'SHAFT_AND_LARGE_COG'],
  recipeHandlerIO: ['IN', 'OUT', 'BOTH', 'NONE'],
  guiIO: ['IN', 'OUT', 'BOTH', 'NONE'],
  rarity: ['common', 'uncommon', 'rare', 'epic'],
  catalystType: ['CONSUME_ITEM', 'CONSUME_DURABILITY'],
};
const IO = ['IN', 'OUT', 'BOTH', 'NONE'];
const TRAIT_TYPES = ['fluid_tank', 'item_slot', 'forge_energy_storage', 'entity_handler', '!create_rotation', 'empty'];
const TOGGLES = ['renderer', 'rotationRenderer', 'shape', 'lightLevel', 'renderingBox', 'machineSound', 'machineFXs',
  'creativeTab', 'fluidFilterSettings', 'itemFilterSettings', 'autoIO', 'autoInput', 'autoOutput',
  'fancyRendererSettings', 'recipeLogicSettings', 'partSettings', 'catalyst', 'candidates'];
const RENDERER_TYPES = ['json_model', 'ui_resource_renderer', 'renderer_group', 'geckolib_model', 'beacon_beam',
  'custom_script', 'empty'];
const FORBIDDEN = ['blueprints', 'photonFXs', 'proxyControllerCapabilities'];
// Keys whose NBT type the editor fixes; only names that mean one thing everywhere in the definition.
const KEY_TYPES = {
  float: ['torque', 'friction', 'speedFactor', 'jumpFactor', 'destroyTime', 'explosionResistance', 'volumeIn', 'pitchIn'],
  int: ['maxRPM', 'capacity', 'tankSize', 'slotSize', 'slotLimit', 'maxStackSize', 'priority', 'machineLevel',
    'renderingRadius', 'maxReceive', 'maxExtract'],
  byte: ['_enable', 'hasUI', 'isGenerator', 'hasBackRotation', 'dropMachineItem', 'isWhitelist', 'matchComponent',
    'allowSameFluids', 'allowSameItems', 'keepDataOnDrop', 'isDistinct', 'useAO', 'hasCollision', 'canOcclude',
    'isGlobalVisible', 'useBlockLight', 'isGui3d', 'showUIOnlyFormed', 'showUIWhenClickStructure',
    'useGlowingLayer', 'useTranslucent', 'useEntityGuiLighting', 'scheduleStateAnimation', 'isWait'],
};
KEY_TYPES.float.push('scaleWidth', 'scaleHeight');
KEY_TYPES.int.push('additionalTicks', 'consumeItemAmount', 'consumeDurabilityValue');
const ID_RE = /^[a-z0-9_.-]+:[a-z0-9_./-]+$/;

function jsonType(v) {
  if (typeof v === 'boolean') return 'byte';
  if (typeof v === 'number') return Number.isInteger(v) ? 'int' : 'number';
  if (isWrapper(v)) return { f: 'float', d: 'double', b: 'byte', l: 'long' }[Object.keys(v)[0]];
  return Array.isArray(v) ? 'list' : typeof v;
}

const isTrue = v => v === true || (isWrapper(v) && v.b === 1);

function parseResource(loc) {
  const i = loc.indexOf(':');
  return i < 0 ? { ns: 'minecraft', path: loc } : { ns: loc.slice(0, i), path: loc.slice(i + 1) };
}

// Checks one model id: the model JSON must exist, and so must the textures it names itself.
function checkModel(ctx, loc, where, errors, warnings) {
  if (typeof loc !== 'string' || !/^([a-z0-9_.-]+:)?[a-z0-9_./-]+$/.test(loc)) {
    errors.push(new GenError('MODEL_NOT_FOUND', where, `${JSON.stringify(loc)} is not a model id (lowercase ns:path)`));
    return;
  }
  const { ns, path: p } = parseResource(loc);
  if (ns === 'minecraft' && !ctx.assetSources.vanilla) {
    warnings.push(`${where}: ${loc} is vanilla and the vanilla client jar wasn't found: unchecked`);
    return;
  }
  const found = findAsset(ctx, ns, `models/${p}.json`);
  if (!found) {
    const skipped = ctx.skippedZips.length ? ` (${ctx.skippedZips.length} archives couldn't be read: ${ctx.skippedZips.join(', ')})` : '';
    errors.push(new GenError('MODEL_NOT_FOUND', where,
      `no model assets/${ns}/models/${p}.json in minecraft/kubejs/assets/, a resource pack or a mod jar${skipped}`));
    return;
  }
  let model;
  try { model = parseLooseJson(found.read().toString('utf8')); } catch (e) {
    warnings.push(`${where}: ${found.where} isn't readable JSON (${e.message}): its textures are unchecked`);
    return;
  }
  for (const [key, tex] of Object.entries((model && model.textures) || {})) {
    if (typeof tex !== 'string' || tex.startsWith('#')) continue;
    const t = parseResource(tex);
    if (t.ns === 'minecraft' && !ctx.assetSources.vanilla) {
      warnings.push(`${where}: texture ${tex} in ${found.where} is vanilla and the vanilla jar wasn't found: unchecked`);
      continue;
    }
    if (!findAsset(ctx, t.ns, `textures/${t.path}.png`)) {
      errors.push(new GenError('MODEL_TEXTURE_NOT_FOUND', where, `${found.where} names texture "${key}": ${tex}, and no assets/${t.ns}/textures/${t.path}.png exists`));
    }
  }
}

// A geckolib_model renderer's data. MBD2 draws nothing, with no log line, when the model, texture or animation file is
// missing, and ignores a key it doesn't know, so every part is checked here. "_additional" is the list of named
// animations: with scheduleStateAnimation the one named like the machine's state plays, else a script triggers it.
const GECKO_KEYS = ['modelPath', 'texturePath', 'animationPath', 'itemTransformModel', 'scaleWidth', 'scaleHeight',
  'useGlowingLayer', 'useTranslucent', 'useEntityGuiLighting', 'scheduleStateAnimation', '_additional'];
const GECKO_FILES = { modelPath: ['geo/', '.json'], texturePath: ['textures/', '.png'], animationPath: ['animations/', '.json'] };
const LOOP_TYPES = ['DEFAULT', 'PLAY_ONCE', 'HOLD_ON_LAST_FRAME', 'LOOP'];

function checkGecko(ctx, data, where, states, errors, warnings) {
  const err = (code, at, msg) => errors.push(new GenError(code, at, msg));
  if (!isPlainObject(data)) { err('GECKO_KEY', where, 'a geckolib_model needs data {modelPath, texturePath, animationPath, ...}'); return; }
  for (const k of Object.keys(data)) if (!GECKO_KEYS.includes(k)) err('GECKO_KEY', `${where}.${k}`, `unknown key, ignored silently in game (known: ${GECKO_KEYS.join(', ')}; animations go in "_additional")`);
  let clips = null;
  for (const [k, [prefix, suffix]] of Object.entries(GECKO_FILES)) {
    const loc = data[k];
    const at = `${where}.${k}`;
    if (typeof loc !== 'string' || !ID_RE.test(loc) || !parseResource(loc).path.startsWith(prefix) || !loc.endsWith(suffix)) {
      err('GECKO_PATH', at, `${JSON.stringify(loc)}: write the whole file path as ns:${prefix}...${suffix}`);
      continue;
    }
    const { ns, path: p } = parseResource(loc);
    const found = findAsset(ctx, ns, p);
    if (!found) { err('GECKO_NOT_FOUND', at, `no assets/${ns}/${p} in minecraft/kubejs/assets/, a resource pack or a mod jar: the machine would be invisible`); continue; }
    if (k === 'texturePath') continue;
    let json;
    try { json = parseLooseJson(found.read().toString('utf8')); } catch (e) { err('GECKO_FILE', at, `${found.where} isn't readable JSON (${e.message})`); continue; }
    if (k === 'modelPath' && !(json && Array.isArray(json['minecraft:geometry']))) err('GECKO_FILE', at, `${found.where} has no "minecraft:geometry" list: not a GeckoLib model`);
    if (k === 'animationPath') {
      if (!json || !isPlainObject(json.animations)) err('GECKO_FILE', at, `${found.where} has no "animations": not a GeckoLib animation file`);
      else clips = Object.keys(json.animations);
    }
  }
  if (data.itemTransformModel !== undefined) checkModel(ctx, data.itemTransformModel, `${where}.itemTransformModel`, errors, warnings);
  const list = data._additional;
  if (list !== undefined && !Array.isArray(list)) { err('GECKO_ANIMATION', `${where}._additional`, 'must be a list of {name, stages}'); return; }
  const names = new Set();
  (list || []).forEach((a, i) => {
    const at = `${where}._additional[${i}]`;
    if (!isPlainObject(a) || typeof a.name !== 'string' || !a.name || !Array.isArray(a.stages) || !a.stages.length || Object.keys(a).length !== 2) { err('GECKO_ANIMATION', at, 'an animation is {name, stages: [{animationName, loopType} or {isWait: true, additionalTicks}]}'); return; }
    if (names.has(a.name)) err('GECKO_ANIMATION', `${at}.name`, `"${a.name}" is used twice: only the first plays`);
    names.add(a.name);
    a.stages.forEach((s, j) => {
      const sat = `${at}.stages[${j}]`;
      const odd = isPlainObject(s) ? Object.keys(s).filter(k => !['isWait', 'additionalTicks', 'animationName', 'loopType'].includes(k)) : ['(not a compound)'];
      if (odd.length) { err('GECKO_ANIMATION', sat, `unknown in a stage: ${odd.join(', ')} (known: isWait, additionalTicks, animationName, loopType)`); return; }
      if (isTrue(s.isWait)) return;
      if (typeof s.animationName !== 'string' || (clips && !clips.includes(s.animationName))) err('GECKO_ANIMATION', `${sat}.animationName`, `${JSON.stringify(s.animationName)} is not in the animation file${clips ? ` (it has ${clips.join(', ')})` : ''}`);
      if (!LOOP_TYPES.includes(s.loopType)) err('ENUM_VALUE', `${sat}.loopType`, `${JSON.stringify(s.loopType)} is not one of ${LOOP_TYPES.join(', ')} (an unknown name reads as DEFAULT, silently)`);
    });
  });
  if (isTrue(data.scheduleStateAnimation) && ![...names].some(n => states.has(n))) err('GECKO_ANIMATION', `${where}.scheduleStateAnimation`, `it plays the animation named like the machine's state, and none of [${[...names].join(', ')}] is a state this renderer draws (${[...states].join(', ')})`);
}

// ---------------------------------------------------------------- multiblocks

// Symbols with a fixed meaning in a pattern; every other one is looked up in pattern.key.
const SYMBOLS = { '@': 'the controller', ' ': 'any block', '.': 'air' };
const PREDICATE_TYPES = {
  blocks: ['blocks'], tags: ['tags'], blockstates: ['states'], fluids: ['fluids'], partial_state: ['block', 'requirements'],
};
// The fields every predicate type shares, with the JSON type each needs.
const PREDICATE_FIELDS = {
  minCount: 'int', maxCount: 'int', minLayerCount: 'int', maxLayerCount: 'int', previewCount: 'int', io: 'string',
  slotName: 'string', recipeLogics: 'list', nbt: 'object', controllerNbt: 'object', controllerFront: 'object',
  rotateFollowController: 'byte', allowOpenUI: 'byte',
};
const DIRECTIONS = ['down', 'up', 'north', 'south', 'west', 'east'];

function checkPredicate(ctx, name, p, where, errors) {
  const err = (code, at, msg) => errors.push(new GenError(code, at, msg));
  if (!/^[a-z0-9_]+$/.test(name)) err('PREDICATE_NAME', where, `"${name}": a predicate's name is its file's, so lowercase letters, digits and _ only`);
  if (!isPlainObject(p) || !Object.prototype.hasOwnProperty.call(PREDICATE_TYPES, p.type)) { err('PREDICATE_TYPE', `${where}.type`, `${JSON.stringify(p && p.type)} is not one of ${Object.keys(PREDICATE_TYPES).join(', ')} (MBD2 reads an unknown type as "any block"; for any or air use the symbols " " and ".")`); return; }
  try { toNode(p, where); } catch (e) { if (e instanceof GenError) { errors.push(e); return; } throw e; }
  const own = PREDICATE_TYPES[p.type];
  for (const [k, v] of Object.entries(p)) {
    if (k === 'type' || own.includes(k)) continue;
    if (!Object.prototype.hasOwnProperty.call(PREDICATE_FIELDS, k)) { err('PREDICATE_KEY', `${where}.${k}`, `not a key of a ${p.type} predicate (${own.concat(Object.keys(PREDICATE_FIELDS)).join(', ')}): MBD2 would ignore it silently`); continue; }
    if (jsonType(v) !== PREDICATE_FIELDS[k]) err('PREDICATE_KEY', `${where}.${k}`, `must be ${{ int: 'an integer', byte: 'true or false', list: 'a list' }[PREDICATE_FIELDS[k]] || `a ${PREDICATE_FIELDS[k]}`}`);
  }
  if (p.io !== undefined && !IO.includes(p.io)) err('ENUM_VALUE', `${where}.io`, `${JSON.stringify(p.io)} is not one of ${IO.join(', ')}`);
  if (isPlainObject(p.controllerFront)) {
    if (!('_enable' in p.controllerFront)) err('TOGGLE_NO_ENABLE', `${where}.controllerFront`, 'a toggle without _enable reads as disabled');
    if (!DIRECTIONS.includes(p.controllerFront.value)) err('ENUM_VALUE', `${where}.controllerFront.value`, `must be one of ${DIRECTIONS.join(', ')}`);
  }
  const block = (id, at) => { if (typeof id !== 'string' || !ctx.blocks.has(id)) err('BLOCK_UNCONFIRMED', at, `${JSON.stringify(id)} is no block in reference/dumps/block.txt or extra-ids.txt: MBD2 would accept air there, silently`); };
  const list = k => {
    if (Array.isArray(p[k]) && p[k].length) return p[k];
    err('PREDICATE_KEY', `${where}.${k}`, `a ${p.type} predicate needs a non-empty list "${k}": without it MBD2 uses its own example block`);
    return [];
  };
  if (p.type === 'blocks') list('blocks').forEach((id, i) => block(id, `${where}.blocks[${i}]`));
  if (p.type === 'fluids') list('fluids').forEach((id, i) => { if (!ctx.fluids.has(id)) err('BLOCK_UNCONFIRMED', `${where}.fluids[${i}]`, `${JSON.stringify(id)} is no fluid in reference/dumps/fluid.txt or extra-ids.txt`); });
  if (p.type === 'tags') {
    list('tags').forEach((t, i) => {
      if (typeof t !== 'string' || !ID_RE.test(t)) err('TAG_FORMAT', `${where}.tags[${i}]`, `${JSON.stringify(t)}: write a block tag's id as ns:path, without #`);
      else if (!ctx.blockTags.has(t)) err('TAG_UNCONFIRMED', `${where}.tags[${i}]`, `#${t} is no block tag in reference/dumps/full/tags.txt or extra-ids.txt`);
    });
  }
  if (p.type === 'blockstates') {
    list('states').forEach((s, i) => {
      const at = `${where}.states[${i}]`;
      if (!isPlainObject(s) || Object.keys(s).some(k => k !== 'Name' && k !== 'Properties')) { err('PREDICATE_KEY', at, 'a state is {Name, Properties}, spelled so: another key is ignored silently'); return; }
      block(s.Name, `${at}.Name`);
      if (s.Properties !== undefined && !(isPlainObject(s.Properties) && Object.values(s.Properties).every(v => typeof v === 'string'))) err('PREDICATE_KEY', `${at}.Properties`, 'every property value is a string ("true", "3")');
    });
  }
  if (p.type === 'partial_state') {
    block(p.block, `${where}.block`);
    list('requirements').forEach((r, i) => { if (!isPlainObject(r) || typeof r.property !== 'string' || typeof r.value !== 'string' || !r.property || Object.keys(r).length !== 2) err('PREDICATE_KEY', `${where}.requirements[${i}]`, 'a requirement is {property, value}, both strings'); });
  }
}

// The structure as a grid: { x, y, z, at(x, y, z) } from pattern.layers (bottom to top, each a list of rows from north,
// the machine's front, to south, each a string from west to east), or null after reporting what is wrong.
function readGrid(pattern, err) {
  const layers = pattern.layers;
  if (!Array.isArray(layers) || !layers.length || !layers.every(l => Array.isArray(l) && l.length && l.every(r => typeof r === 'string' && r.length))) {
    err('PATTERN_SHAPE', 'pattern.layers', 'write layers, bottom to top: each a list of rows (north, the front, to south), each row a string (west to east)');
    return null;
  }
  const rows = layers.map(l => l.map(r => [...r]));
  const z = rows[0].length;
  const x = rows[0][0].length;
  for (let i = 0; i < rows.length; i++) {
    if (rows[i].length !== z) { err('PATTERN_SHAPE', `pattern.layers[${i}]`, `${rows[i].length} rows, but layer 0 has ${z}`); return null; }
    for (let j = 0; j < z; j++) if (rows[i][j].length !== x) { err('PATTERN_SHAPE', `pattern.layers[${i}][${j}]`, `"${layers[i][j]}" is ${rows[i][j].length} wide, but the first row is ${x}`); return null; }
  }
  return { x, y: rows.length, z, at: (cx, cy, cz) => rows[cy][cz][cx] };
}

function eachCell(grid, fn) {
  for (let x = 0; x < grid.x; x++) for (let y = 0; y < grid.y; y++) for (let z = 0; z < grid.z; z++) fn(grid.at(x, y, z), x, y, z);
}

const keyNames = v => (Array.isArray(v) ? v : [v]);

function checkMultiblock(spec, ctx, errors, warnings) {
  const err = (code, at, msg) => errors.push(new GenError(code, at, msg));
  const bp = isPlainObject(spec.definition.blockProperties) ? spec.definition.blockProperties : {};
  if (bp.rotationState === 'ALL' || bp.rotationState === 'Y_AXIS') {
    err('ROTATION_INCONSISTENT', 'definition.blockProperties.rotationState', `${bp.rotationState} lets the controller face up or down, and MBD2 throws while it tracks such a structure's blocks: use NON_Y_AXIS or NONE`);
  }
  const ms = isPlainObject(spec.definition.multiblockSettings) ? spec.definition.multiblockSettings : {};
  const cand = isPlainObject(ms.catalyst) && isPlainObject(ms.catalyst.candidates) ? ms.catalyst.candidates.value : undefined;
  if (cand !== undefined) {
    (Array.isArray(cand) ? cand : [cand]).forEach((id, i) => {
      if (typeof id !== 'string' || !ctx.blocks.has(id)) err('BLOCK_UNCONFIRMED', `definition.multiblockSettings.catalyst.candidates.value[${i}]`, `${JSON.stringify(id)} is no block in reference/dumps/block.txt or extra-ids.txt`);
    });
  }
  const predicates = spec.predicates === undefined ? {} : spec.predicates;
  if (!isPlainObject(predicates)) { err('SPEC_SHAPE', 'predicates', 'predicates is an object {name: {type, ...}}'); return; }
  for (const [name, p] of Object.entries(predicates)) checkPredicate(ctx, name, p, `predicates.${name}`, errors);

  const pattern = spec.pattern;
  if (!isPlainObject(pattern)) { err('PATTERN_SHAPE', 'pattern', 'a multiblock needs a pattern {layers, key}: without one MBD2 makes a single-block machine, silently'); return; }
  const extra = Object.keys(pattern).filter(k => !['layers', 'key', 'layerAxis', 'repeats'].includes(k));
  if (extra.length) err('SPEC_SHAPE', 'pattern', `unknown keys: ${extra.join(', ')} (allowed: layers, key, layerAxis, repeats)`);
  const grid = readGrid(pattern, err);
  const key = pattern.key === undefined ? {} : pattern.key;
  if (!isPlainObject(key)) { err('PATTERN_SYMBOL', 'pattern.key', 'key is an object {symbol: predicate name or list of names}'); return; }
  const usedNames = new Set();
  for (const [s, v] of Object.entries(key)) {
    const at = `pattern.key[${JSON.stringify(s)}]`;
    if ([...s].length !== 1 || s in SYMBOLS) err('PATTERN_SYMBOL', at, `a symbol is one character, and not ${Object.entries(SYMBOLS).map(([k, m]) => `"${k}" (${m})`).join(', ')}`);
    if (!keyNames(v).length) err('PATTERN_SYMBOL', at, 'names no predicate: nothing could stand there');
    for (const n of keyNames(v)) {
      if (typeof n !== 'string' || !Object.prototype.hasOwnProperty.call(predicates, n)) err('PATTERN_SYMBOL', at, `${JSON.stringify(n)} is not in predicates: MBD2 drops an unknown one silently`);
      else usedNames.add(n);
    }
  }
  if (spec.schematic !== undefined && typeof spec.schematic !== 'boolean') err('SPEC_SHAPE', 'schematic', 'must be true or false');
  if (spec.schematic === true) {
    for (const [s, v] of Object.entries(key)) {
      const p = predicates[keyNames(v)[0]];
      if (isPlainObject(p) && schematicState(p) === undefined) err('SCHEMATIC_BLOCK', `pattern.key[${JSON.stringify(s)}]`, `a schematic can't hold a ${p.type} predicate: name a block first`);
    }
  }
  if (!grid) return;

  const seen = new Map();
  const controllers = [];
  eachCell(grid, (s, x, y, z) => { seen.set(s, (seen.get(s) || 0) + 1); if (s === '@') controllers.push([x, y, z]); });
  if (controllers.length !== 1) err('PATTERN_CONTROLLER', 'pattern.layers', `a structure has exactly one controller "@", this one ${controllers.length}`);
  for (const s of seen.keys()) if (!(s in SYMBOLS) && !Object.prototype.hasOwnProperty.call(key, s)) err('PATTERN_SYMBOL', 'pattern.layers', `"${s}" is not in pattern.key`);
  for (const s of Object.keys(key)) if (!seen.has(s)) err('PATTERN_SYMBOL', `pattern.key[${JSON.stringify(s)}]`, 'is used in no layer');
  for (const n of Object.keys(predicates)) if (!usedNames.has(n)) err('PATTERN_SYMBOL', `predicates.${n}`, 'no symbol in pattern.key uses it');

  const axis = pattern.layerAxis === undefined ? 'Y' : pattern.layerAxis;
  if (!['X', 'Y', 'Z'].includes(axis)) { err('ENUM_VALUE', 'pattern.layerAxis', `${JSON.stringify(axis)} is not X, Y or Z (uppercase): MBD2 stops the game's loading on anything else`); return; }
  const slices = grid[axis.toLowerCase()];
  const repeats = pattern.repeats === undefined ? Array(slices).fill([1, 1]) : pattern.repeats;
  const okPair = r => Array.isArray(r) && r.length === 2 && r.every(Number.isInteger) && r[0] >= 1 && r[1] >= r[0];
  if (!Array.isArray(repeats) || repeats.length !== slices || !repeats.every(okPair)) {
    err('PATTERN_REPEAT', 'pattern.repeats', `needs one [min, max] for each of the ${slices} slices along ${axis} (min at least 1, max at least min)`);
    return;
  }
  const slice = (x, y, z) => ({ X: x, Y: y, Z: z }[axis]);
  if (controllers.length === 1 && repeats[slice(...controllers[0])][1] !== 1) err('PATTERN_REPEAT', `pattern.repeats[${slice(...controllers[0])}]`, 'the controller\'s own slice can\'t repeat: there is one controller');

  // Each slice's symbols along the layer axis, in one fixed order, and the predicates a symbol names.
  const names = s => (Object.prototype.hasOwnProperty.call(key, s) ? keyNames(key[s]) : []);
  const symbolsBySlice = Array.from({ length: slices }, () => []);
  eachCell(grid, (s, x, y, z) => { symbolsBySlice[slice(x, y, z)].push(s); });

  // Counts: how many cells could hold each predicate at the largest size, and how many must at the smallest.
  for (const [name, p] of Object.entries(predicates)) {
    if (!isPlainObject(p)) continue;
    const at = `predicates.${name}`;
    const n = k => (Number.isInteger(p[k]) ? p[k] : -1);
    let most = 0;
    let must = 0;
    eachCell(grid, (s, x, y, z) => {
      if (!Object.prototype.hasOwnProperty.call(key, s) || !keyNames(key[s]).includes(name)) return;
      most += repeats[slice(x, y, z)][1];
      if (keyNames(key[s]).length === 1) must += repeats[slice(x, y, z)][0];
    });
    if (n('maxCount') !== -1 && n('minCount') > n('maxCount')) err('PREDICATE_COUNT', at, 'minCount is above maxCount: the structure could never form');
    if (n('minCount') > most) err('PREDICATE_COUNT', at, `minCount ${n('minCount')} is more than the ${most} places it can stand: the structure could never form`);
    if (n('maxCount') !== -1 && n('maxCount') < must) err('PREDICATE_COUNT', at, `maxCount ${n('maxCount')} is less than the ${must} places only it can fill: the structure could never form`);
    if (n('minLayerCount') === -1 && n('maxLayerCount') === -1) continue;
    if (n('minCount') === -1 && n('maxCount') === -1) err('PREDICATE_COUNT', at, 'a layer count is read only beside minCount or maxCount: MBD2 ignores it otherwise, silently');
    if (n('maxLayerCount') !== -1 && n('minLayerCount') > n('maxLayerCount')) err('PREDICATE_COUNT', at, 'minLayerCount is above maxLayerCount: the structure could never form');
    symbolsBySlice.forEach((symbols, i) => {
      const can = symbols.filter(s => names(s).includes(name)).length;
      const has = symbols.filter(s => names(s).length === 1 && names(s)[0] === name).length;
      if (can && n('minLayerCount') > can) err('PREDICATE_COUNT', at, `minLayerCount ${n('minLayerCount')} is more than the ${can} places in slice ${i}: the structure could never form`);
      if (n('maxLayerCount') !== -1 && n('maxLayerCount') < has) err('PREDICATE_COUNT', at, `maxLayerCount ${n('maxLayerCount')} is less than the ${has} places only it can fill in slice ${i}: the structure could never form`);
    });
  }

  // A repeating slice is matched greedily: MBD2 takes one more while it fits, up to max, and never steps back. So the
  // slice after it must differ from it in at least one cell, and what is counted in the failed tries stays counted.
  const accepts = s => new Set([].concat(...names(s).map(p => { const d = predicates[p]; return [`predicate ${p}`].concat(isPlainObject(d) && d.type === 'blocks' && Array.isArray(d.blocks) ? d.blocks : []); })));
  const canEat = (s, next) => {
    if (s === ' ') return true;
    if (s === '.') return next === '.' || next === ' ';
    if (next === ' ') return true;
    const own = accepts(s);
    return [...accepts(next)].some(x => own.has(x));
  };
  symbolsBySlice.forEach((symbols, i) => {
    const next = symbolsBySlice[i + 1];
    if (!next || repeats[i][0] === repeats[i][1]) return;
    if (symbols.every((s, j) => canEat(s, next[j]))) {
      err('PATTERN_GREEDY', `pattern.repeats[${i}]`, `slice ${i + 1} could also pass as one more slice ${i}: MBD2 takes it as a repeat and never steps back, so the structure forms only at its largest, or never. Make one cell differ (draw a hollow with "." and not with a space)`);
    }
    const counted = [...new Set([].concat(...next.map(names)))].filter(p => isPlainObject(predicates[p]) && (predicates[p].minCount > -1 || predicates[p].maxCount > -1) && symbols.some(s => names(s).includes(p)));
    if (counted.length) warnings.push(`pattern: ${counted.join(', ')} is counted, and may stand both in repeating slice ${i} and in slice ${i + 1}: MBD2 can count one in slice ${i + 1} several times over while it tries for another repeat. Leave it out of one of the two`);
  });
}

const predicateRel = (spec, name) => `${PREDICATE_FOLDER}/${spec.name}/${name}${PREDICATE_SUFFIX}`;

// The .mb file's data beside definition. Cells are stored x first, then y, then z (index = (x * sy + y) * sz + z),
// each the index of its holder: the list of predicates of which one must match.
function multiblockData(spec) {
  const grid = readGrid(spec.pattern, () => {});
  const key = spec.pattern.key || {};
  const axis = spec.pattern.layerAxis || 'Y';
  const holders = [];
  const index = new Map();
  const cells = [];
  eachCell(grid, s => {
    if (!index.has(s)) {
      index.set(s, holders.length);
      const predicates = s === '@' || s === ' ' ? ['built-in(built-in:any)'] : s === '.' ? ['built-in(built-in:air)']
        : keyNames(key[s]).map(n => `file(./${predicateRel(spec, n)})`);
      holders.push({ predicates, isController: s === '@', facing: 'north' });
    }
    cells.push(index.get(s));
  });
  const repeats = spec.pattern.repeats || Array(grid[axis.toLowerCase()]).fill([1, 1]);
  return {
    placeholders: { holders, x: grid.x, y: grid.y, z: grid.z, pattern: { int_array: cells } },
    layer_axis: axis,
    aisle_repetitions: { int_array: [].concat(...repeats) },
  };
}

// Every check that needs only one spec. Returns { errors, warnings }.
function validateSpec(spec, ctx) {
  const errors = [];
  const warnings = [];
  const err = (code, where, msg) => errors.push(new GenError(code, where, msg));
  const def = spec.definition;
  const kind = spec.kind;

  try { toNode(def, 'definition'); } catch (e) {
    if (e instanceof GenError) errors.push(e); else throw e;
  }

  // id
  const id = def.id;
  if (id === undefined) err('ID_MISSING', 'definition.id', 'every machine needs an id');
  else if (typeof id !== 'string' || !ID_RE.test(id)) err('ID_FORMAT', 'definition.id', `${JSON.stringify(id)} is not a lowercase ns:path id`);
  else {
    const ns = id.split(':')[0];
    if (!ctx.namespaces.has(ns)) err('ID_NAMESPACE', 'definition.id', `namespace "${ns}" is not a mod id in reference/modlist.csv or a pack namespace`);
    else if (!ctx.packNamespaces.has(ns)) err('ID_FOREIGN', 'definition.id', `${id} is in another mod's namespace: MBD2 would register it a second time and the game would stop at startup; use one of ${[...ctx.packNamespaces].join(', ') || 'the pack namespaces in .claude/knowledge.json'}`);
    if (!ctx.ids.has(id)) err('ID_UNCONFIRMED', 'definition.id', `${id} is in no reference/dumps/*.txt: add it to reference/dumps/extra-ids.txt with a comment naming this spec`);
  }
  // Sound and creative tab ids: MBD2 quietly uses no sound (or no tab) for an unknown one, so a typo would pass unseen.
  const refs = [];
  const sound = def.blockProperties && def.blockProperties.blockSound;
  if (isPlainObject(sound)) for (const k of ['breakSound', 'stepSound', 'placeSound', 'hitSound', 'fallSound']) if (typeof sound[k] === 'string') refs.push([`definition.blockProperties.blockSound.${k}`, sound[k]]);
  const tab = def.itemProperties && def.itemProperties.creativeTab;
  if (isPlainObject(tab) && isTrue(tab._enable) && typeof tab.value === 'string') refs.push(['definition.itemProperties.creativeTab.value', tab.value]);
  for (const [at, ref] of refs) if (!ctx.ids.has(ref)) err('REF_UNCONFIRMED', at, `${ref} is in no reference/dumps/*.txt: confirm it in the mod's (or vanilla's) jar and add it to reference/dumps/extra-ids.txt`);
  if (kind === 'machine') warnings.push(`${spec.name}: .sm files go to minecraft/ldlib2/assets/mbd2/machine/, which .gitignore still ignores (only create_machine/ is re-included): add machine/ to the chain before committing one`);
  if (kind === 'multiblock' && !spec.gate) warnings.push(`${spec.name}: a multiblock's files go to minecraft/ldlib2/assets/mbd2/multiblock/ and predicate/, which .gitignore still ignores and tools/headless-test.js does not copy: add both folders to both before committing one`);

  // The state names, for renderers whose animations follow them.
  const statesUnder = (s, out) => {
    if (!isPlainObject(s)) return out;
    out.add(typeof s.name === 'string' ? s.name : 'base');
    if (Array.isArray(s.children)) s.children.forEach(c => statesUnder(c, out));
    return out;
  };
  const stateNames = statesUnder(isPlainObject(def.stateMachine) ? def.stateMachine.root : undefined, new Set());

  // A walk over the whole tree for key-based rules.
  function walk(v, where, parentKey) {
    if (Array.isArray(v)) { v.forEach((x, i) => walk(x, `${where}[${i}]`, parentKey)); return; }
    if (!isPlainObject(v) || isWrapper(v)) return;
    for (const [k, val] of Object.entries(v)) {
      const at = `${where}.${k}`;
      if (FORBIDDEN.includes(k)) err('FORBIDDEN_KEY', at, `leave ${k} out: the editor and the source disagree on its format`);
      const allowed = ENUMS[k] || (parentKey === 'capabilityIO' ? IO : null) || (parentKey === 'autoIO' && k.endsWith('IO') ? IO : null);
      if (allowed && !allowed.includes(val)) {
        err('ENUM_VALUE', at, `${JSON.stringify(val)} is not one of ${allowed.join(', ')} (an unknown name reads as null, silently)`);
      }
      for (const [type, keys] of Object.entries(KEY_TYPES)) {
        if (keys.includes(k) && jsonType(val) !== type) {
          const how = { float: '{f: n}', int: 'an integer', byte: 'true or false' }[type];
          err('KEY_TYPE', at, `the editor writes ${k} as TAG_${type[0].toUpperCase() + type.slice(1)}: write ${how}`);
        }
      }
      if (TOGGLES.includes(k) && isPlainObject(val) && !isWrapper(val) && !('_enable' in val)) {
        err('TOGGLE_NO_ENABLE', at, `a toggle without _enable reads as disabled, fields and all: add "_enable": true or false`);
      }
      if ((k === 'renderer' || k === 'rotationRenderer') && isPlainObject(val) && isTrue(val._enable)) {
        const r = val.value;
        const type = isPlainObject(r) ? r.type : undefined;
        if (!RENDERER_TYPES.includes(type)) {
          err('RENDERER_TYPE', `${at}.value.type`, `${JSON.stringify(type)} is not a registered renderer (${RENDERER_TYPES.join(', ')}); an unknown one draws nothing, silently`);
        } else if (type === 'geckolib_model' && k === 'renderer') { // a rotationRenderer must be a block model: else it is drawn a quarter turn off
          checkGecko(ctx, r.data, `${at}.value.data`, statesUnder(v, new Set()), errors, warnings);
        } else if (type !== 'json_model' || !isPlainObject(r.data) || typeof r.data.modelLocation !== 'string') {
          err('RENDERER_UNSUPPORTED', `${at}.value`, `generated files use json_model with data.modelLocation, or geckolib_model (${type} is registered, but not supported here)`);
        }
      }
      if (k === 'modelLocation') checkModel(ctx, val, at, errors, warnings);
      if (k === 'filterTags' && Array.isArray(val)) {
        val.forEach((t, i) => {
          if (typeof t !== 'string' || t.startsWith('#') || !ID_RE.test(t)) err('TAG_FORMAT', `${at}[${i}]`, `${JSON.stringify(t)}: write a tag id as ns:path, without #`);
          else if (!ctx.tags.has(t) && !ctx.ids.has(t)) err('TAG_UNCONFIRMED', `${at}[${i}]`, `tag #${t} is in neither reference/dumps/tag-names.txt nor extra-ids.txt`);
        });
      }
      walk(val, at, k);
    }
  }
  walk(def, 'definition', null);

  // traits
  const ms = def.machineSettings;
  const traits = isPlainObject(ms) ? ms.traitDefinitions : undefined;
  if (traits !== undefined && !Array.isArray(traits)) err('LIST_ELEMENT', 'definition.machineSettings.traitDefinitions', 'must be a list');
  const traitList = Array.isArray(traits) ? traits : [];
  const names = new Map();
  traitList.forEach((t, i) => {
    const at = `definition.machineSettings.traitDefinitions[${i}]`;
    if (!isPlainObject(t)) { err('LIST_ELEMENT', at, 'a trait is a compound {type, ...}; anything else parses as null'); return; }
    if (!TRAIT_TYPES.includes(t.type)) err('TRAIT_TYPE', `${at}.type`, `${JSON.stringify(t.type)} is not one of ${TRAIT_TYPES.join(', ')} (an unknown type becomes the empty trait, silently)`);
    const name = typeof t.name === 'string' ? t.name : t.type;
    if (names.has(name)) err('TRAIT_NAME_DUPLICATE', `${at}.name`, `trait name "${name}" is also trait ${names.get(name)}'s: saved data and getTraitByName are keyed by it`);
    else names.set(name, i);
  });

  // states
  const sm = def.stateMachine;
  const root = isPlainObject(sm) ? sm.root : undefined;
  if (!isPlainObject(root)) {
    err('STATE_ROOT_MISSING', 'definition.stateMachine.root', 'write stateMachine.root: without it the machine loses every default state');
  } else {
    if (!Array.isArray(root.children)) err('STATE_CHILDREN_MISSING', 'definition.stateMachine.root.children', 'write children (an array, [] for none): the file\'s list always replaces the defaults');
    const seen = new Set([typeof root.name === 'string' ? root.name : 'base']);
    (function states(list, where) {
      if (!Array.isArray(list)) return;
      list.forEach((s, i) => {
        const at = `${where}[${i}]`;
        if (!isPlainObject(s)) { err('LIST_ELEMENT', at, 'a state is a compound; anything else parses as null'); return; }
        if (typeof s.name !== 'string' || !s.name) err('STATE_NAME', `${at}.name`, 'every child state needs a name, the one scripts pass to setMachineState');
        else if (seen.has(s.name)) err('STATE_NAME', `${at}.name`, `state name "${s.name}" is used twice`);
        else seen.add(s.name);
        if (s.children !== undefined && !Array.isArray(s.children)) err('LIST_ELEMENT', `${at}.children`, 'children must be a list');
        states(s.children, `${at}.children`);
      });
    }(root.children, 'definition.stateMachine.root.children'));
  }

  // keys every machine writes
  if (!isPlainObject(ms) || !('hasUI' in ms)) err('HAS_UI_MISSING', 'definition.machineSettings.hasUI', 'write hasUI: the default (true) opens the default machine screen on a right click');
  if (!('recipeLogicSettings' in def)) err('RECIPE_LOGIC_MISSING', 'definition.recipeLogicSettings', 'write recipeLogicSettings ({_enable: false} without recipes): when absent MBD2 reads machineSettings as an old-format tag');
  if (!('partSettings' in def)) err('PART_SETTINGS_MISSING', 'definition.partSettings', 'write partSettings ({_enable: false} for a plain machine)');

  // kind-specific
  const hasRotationTrait = traitList.some(t => isPlainObject(t) && t.type === '!create_rotation');
  if (kind === 'create_machine') {
    if (!isPlainObject(def.kineticMachineSettings)) err('CM_KINETIC_MISSING', 'definition.kineticMachineSettings', 'a .cm writes its kinetic settings');
    const rotations = traitList.filter(t => isPlainObject(t) && t.type === '!create_rotation').length;
    if (!(isPlainObject(traitList[0]) && traitList[0].type === '!create_rotation') || rotations !== 1) {
      err('CM_ROTATION_TRAIT', 'definition.machineSettings.traitDefinitions', 'a .cm lists {type: "!create_rotation"} first, once: the file\'s list replaces the one MBD2 adds');
    }
    if (!(isPlainObject(root) && isPlainObject(root.rotationRenderer) && isTrue(root.rotationRenderer._enable))) {
      err('CM_ROTATION_RENDERER', 'definition.stateMachine.root.rotationRenderer', 'set an enabled rotationRenderer on the root (json_model, authored along +Y): the fallback is drawn a quarter turn off');
    }
    const ks = isPlainObject(def.kineticMachineSettings) ? def.kineticMachineSettings : {};
    const bp = isPlainObject(def.blockProperties) ? def.blockProperties : {};
    const rs = bp.rotationState === undefined ? 'NON_Y_AXIS' : bp.rotationState;
    const fr = ks.frontRotation === undefined ? 'FRONT' : ks.frontRotation;
    if ((rs === 'ALL' || rs === 'Y_AXIS') && (fr === 'UP' || fr === 'DOWN')) {
      err('ROTATION_INCONSISTENT', 'definition.kineticMachineSettings.frontRotation', `with rotationState ${rs} a vertical front turns ${fr} into north or south: pair UP/DOWN with NON_Y_AXIS or NONE`);
    }
  } else {
    if ('kineticMachineSettings' in def || hasRotationTrait || (isPlainObject(root) && 'rotationRenderer' in root)) {
      err('KIND_MISMATCH', 'definition', 'kineticMachineSettings, !create_rotation and rotationRenderer belong to kind create_machine');
    }
  }
  if (kind === 'multiblock') {
    if (!stateNames.has('formed')) err('STATE_FORMED_MISSING', 'definition.stateMachine.root.children', 'a multiblock needs a state "formed": without it the built structure looks and acts as the bare controller');
    checkMultiblock(spec, ctx, errors, warnings);
  } else if ('multiblockSettings' in def) err('KIND_MISMATCH', 'definition.multiblockSettings', 'belongs to kind multiblock');
  return { errors, warnings };
}

function outputRel(spec) {
  const k = KINDS[spec.kind];
  return ['minecraft', 'ldlib2', 'assets', 'mbd2', k.folder, spec.name + k.suffix].join('/');
}

// The file's bytes: the editor's envelope around the definition (and a multiblock's structure).
function buildFile(spec) {
  const k = KINDS[spec.kind];
  const data = Object.assign({ definition: spec.definition }, spec.kind === 'multiblock' ? multiblockData(spec) : {});
  const tree = { meta: { suffix: k.suffix, version: '1.0', name: k.project }, data };
  return encode(toNode(tree), '');
}

// The state a predicate stands for in a schematic, as {Name, Properties?}: a block predicate's first block. null for a tag,
// a slot the player fills with a block of their own choice; undefined for what a schematic can't hold.
function schematicState(p) {
  if (p.type === 'tags') return null;
  if (p.type === 'blocks') return { Name: p.blocks[0] };
  if (p.type === 'blockstates') return p.states[0];
  if (p.type === 'partial_state') return { Name: p.block, Properties: Object.fromEntries(p.requirements.map(r => [r.property, r.value])) };
  return undefined;
}

// A multiblock's frame as a Create schematic (the game's own structure file, gzipped), as drawn and facing north. The game
// reads the player's copy in schematics/ and the server's in the folder of its owner, so the same file goes to both.
// Stored without compression, so that the bytes don't depend on Node's version.
const SCHEMATIC_OWNER = 'faetouched';
function buildSchematic(spec) {
  const grid = readGrid(spec.pattern, () => {});
  const palette = [];
  const index = new Map();
  const blocks = [];
  eachCell(grid, (s, x, y, z) => {
    if (s === ' ' || s === '.') return;
    if (!index.has(s)) {
      const state = s === '@' ? { Name: spec.definition.id, Properties: { facing: 'north' } } : schematicState(spec.predicates[keyNames(spec.pattern.key[s])[0]]);
      index.set(s, state ? palette.push(state) - 1 : -1);
    }
    if (index.get(s) >= 0) blocks.push({ pos: [x, y, z], state: index.get(s) });
  });
  const tree = { size: [grid.x, grid.y, grid.z], entities: [], blocks, palette, DataVersion: 3955 };
  return zlib.gzipSync(encode(toNode(tree), ''), { level: 0 });
}

// Every file a spec gives, as [{ rel, build() }]: the machine's, then a multiblock's predicates (LDLib2's resource
// envelope {data, type}), which the machine's file names by path, and its schematic if it asks for one.
function outputFiles(spec) {
  const files = [{ rel: outputRel(spec), build: () => buildFile(spec) }];
  if (spec.kind === 'multiblock' && isPlainObject(spec.predicates)) {
    for (const [name, p] of Object.entries(spec.predicates)) {
      files.push({ rel: `minecraft/${predicateRel(spec, name)}`, build: () => encode(toNode({ data: p, type: 'predicate' }), '') });
    }
    if (spec.schematic) for (const dir of ['', `uploaded/${SCHEMATIC_OWNER}/`]) files.push({ rel: `minecraft/schematics/${dir}${spec.name}.nbt`, build: () => buildSchematic(spec) });
  }
  return files;
}

function makeContext(opts) {
  opts = opts || {};
  const root = opts.root || REPO;
  const loaded = (opts.ids && opts.tags) ? null : loadIds(root);
  return {
    root,
    specDir: opts.specDir || path.join(root, 'mbd2', 'machines'),
    ids: new Set(opts.ids || loaded.ids),
    tags: new Set(opts.tags || loaded.tags),
    blocks: new Set(opts.blocks || (loaded ? loaded.blocks : opts.ids)),
    fluids: new Set(opts.fluids || (loaded ? loaded.fluids : opts.ids)),
    blockTags: new Set(opts.blockTags || (loaded ? loaded.blockTags : opts.tags)),
    namespaces: new Set(opts.namespaces || loadNamespaces(root)),
    packNamespaces: new Set(opts.packNamespaces || loadPackNamespaces(root)),
    assetSources: opts.assetSources || defaultAssetSources(root),
    zipCache: new Map(),
    skippedZips: [],
    log: opts.log || (s => console.log(s)),
  };
}

// Reads every spec file. Returns { specs, errors } (errors carry .file).
function loadSpecs(ctx) {
  const specs = [];
  const errors = [];
  const skipped = [];
  if (!fs.existsSync(ctx.specDir)) return { specs, errors, skipped };
  for (const f of fs.readdirSync(ctx.specDir).filter(n => n.endsWith('.json')).sort()) {
    const file = path.join(ctx.specDir, f);
    const rel = path.relative(ctx.root, file).split(path.sep).join('/');
    const fail = (code, where, msg) => { const e = new GenError(code, where, msg); e.file = rel; errors.push(e); };
    let spec;
    try { spec = JSON.parse(fs.readFileSync(file, 'utf8')); } catch (e) { fail('SPEC_JSON', '', e.message); continue; }
    if (!isPlainObject(spec)) { fail('SPEC_SHAPE', '', 'a spec is an object {kind, name, definition}'); continue; }
    const allowed = ['kind', 'name', 'definition', 'comment', 'gate'].concat(spec.kind === 'multiblock' ? ['predicates', 'pattern', 'schematic'] : []);
    const extra = Object.keys(spec).filter(k => !allowed.includes(k));
    if (extra.length) fail('SPEC_SHAPE', '', `unknown top-level keys: ${extra.join(', ')} (allowed: ${allowed.join(', ')})`);
    if (!(spec.kind in KINDS)) { fail('SPEC_KIND', 'kind', `${JSON.stringify(spec.kind)} is not one of ${Object.keys(KINDS).join(', ')}`); continue; }
    if (spec.name !== f.slice(0, -5)) { fail('SPEC_NAME', 'name', `name must be the spec's file name without .json ("${f.slice(0, -5)}"), and is the output's file name`); continue; }
    if (!isPlainObject(spec.definition)) { fail('SPEC_SHAPE', 'definition', 'definition must be an object'); continue; }
    spec.file = rel;
    if ('gate' in spec) {
      const gate = spec.gate;
      if (typeof gate !== 'string' || !gate || path.isAbsolute(gate) || gate.includes('\\') || gate.split('/').some(s => s === '..' || s === '')) {
        fail('SPEC_GATE', 'gate', 'gate must be a file path under minecraft/, written with forward slashes and no ".." (e.g. "local/spike.json")');
        continue;
      }
      if (!gateOpen(ctx, gate)) { skipped.push(spec); continue; }
    }
    specs.push(spec);
  }
  return { specs, errors, skipped };
}

// A spec's gate (B-089): open while minecraft/<gate> exists and holds something other than nothing or JSON null, the
// rule KubeJS scripts apply to the same file (JsonIO.readString gives the text "null" for a missing or empty file).
// While it is shut the spec is left out entirely: not validated, not written, not compared by --check.
function gateOpen(ctx, gate) {
  const file = path.join(ctx.root, 'minecraft', ...gate.split('/'));
  try {
    if (!fs.statSync(file).isFile()) return false;
    let text = fs.readFileSync(file, 'utf8');
    if (text.charAt(0) === String.fromCharCode(0xFEFF)) text = text.slice(1);
    text = text.trim();
    return text !== '' && text !== 'null';
  } catch (e) { return false; }
}

// Machine files on disk that no spec writes (the editor's, say), with their ids.
function otherMachineFiles(ctx, specs) {
  const own = new Set(specs.map(outputRel));
  const base = path.join(ctx.root, 'minecraft', 'ldlib2', 'assets', 'mbd2');
  const found = [];
  const warnings = [];
  for (const [folder, suffix] of [['machine', '.sm'], ['create_machine', '.cm'], ['multiblock', '.mb']]) {
    (function scan(dir) {
      if (!fs.existsSync(dir)) return;
      for (const n of fs.readdirSync(dir).sort()) {
        const p = path.join(dir, n);
        if (fs.statSync(p).isDirectory()) { scan(p); continue; }
        if (!n.endsWith(suffix)) continue;
        const rel = path.relative(ctx.root, p).split(path.sep).join('/');
        if (own.has(rel)) continue;
        try {
          const d = decode(fs.readFileSync(p));
          if (d.gzip) { warnings.push(`${rel} is gzipped: MBD2 skips it silently`); continue; }
          const idNode = child(child(child(d.node, 'data'), 'definition'), 'id');
          if (idNode && idNode.type === TAG.STRING) found.push({ rel, id: idNode.value });
        } catch (e) { warnings.push(`${rel} couldn't be decoded (${e.message}): MBD2 skips it silently`); }
      }
    }(path.join(base, folder)));
  }
  return { found, warnings };
}

// Loads and validates every spec. Returns { specs, errors, warnings, skipped } (skipped: specs whose gate is shut).
function validateAll(ctx) {
  const { specs, errors, skipped } = loadSpecs(ctx);
  const warnings = [];
  // A gated spec's file left on disk keeps its machine registered although the gate is shut.
  for (const spec of skipped) {
    for (const { rel } of outputFiles(spec)) if (fs.existsSync(path.join(ctx.root, ...rel.split('/')))) warnings.push(`${rel} is still on disk although its spec's gate (minecraft/${spec.gate}) is shut: its machine stays registered until the file is recycled (tools/recycle.ps1)`);
  }
  const ids = new Map();
  for (const spec of specs) {
    const r = validateSpec(spec, ctx);
    for (const e of r.errors) { e.file = spec.file; errors.push(e); }
    for (const w of r.warnings) warnings.push(`${spec.file}: ${w}`);
    const id = spec.definition.id;
    if (typeof id === 'string') {
      if (ids.has(id)) {
        const e = new GenError('ID_DUPLICATE', 'definition.id', `${id} is also the id in ${ids.get(id)}: a duplicate stops the game loading`);
        e.file = spec.file;
        errors.push(e);
      } else ids.set(id, spec.file);
    }
  }
  const others = otherMachineFiles(ctx, specs);
  warnings.push(...others.warnings);
  for (const o of others.found) {
    if (ids.has(o.id)) {
      const e = new GenError('ID_DUPLICATE', 'definition.id', `${o.id} is also the id in ${o.rel}: a duplicate stops the game loading`);
      e.file = ids.get(o.id);
      errors.push(e);
    }
  }
  return { specs, errors, warnings, skipped };
}

function formatError(e) {
  return `ERROR ${e.code} ${e.file || ''}${e.where ? ': ' + e.where : ''}: ${e.message}`;
}

// ---------------------------------------------------------------- command line

const USAGE = 'usage: node tools/mbd2-gen.js [--check | --decode <file>]';

function main(argv, opts) {
  opts = opts || {};
  const log = opts.log || (s => console.log(s));
  const errOut = opts.err || (s => console.error(s));

  if (argv[0] === '--decode') {
    if (argv.length !== 2) { errOut(USAGE); return 2; }
    let buf;
    try { buf = fs.readFileSync(argv[1]); } catch (e) { errOut(`can't read ${argv[1]}: ${e.message}`); return 2; }
    let d;
    try { d = decode(buf); } catch (e) { errOut(`${argv[1]}: not readable NBT: ${e.message}`); return 2; }
    log(`${argv[1]}: ${buf.length} bytes, ${d.gzip ? 'GZIP-compressed: MBD2 reads only uncompressed NBT and skips this file silently' : 'uncompressed'}`);
    for (const l of formatTree(d)) log(l);
    if (d.trailing) log(`(${d.trailing} bytes after the root tag)`);
    return 0;
  }
  if (argv.length > 1 || (argv.length === 1 && argv[0] !== '--check')) { errOut(USAGE); return 2; }
  const check = argv[0] === '--check';

  const ctx = makeContext(Object.assign({}, opts, { log }));
  const { specs, errors, warnings, skipped } = validateAll(ctx);
  for (const s of skipped) log(`skipped ${s.file}: its gate minecraft/${s.gate} is shut (missing, empty or null)`);
  for (const w of warnings) log(`warning: ${w}`);
  if (errors.length) {
    for (const e of errors) errOut(formatError(e));
    errOut(`${errors.length} error(s) in ${path.relative(ctx.root, ctx.specDir) || ctx.specDir}: nothing written`);
    return 1;
  }
  if (!specs.length) { log(`no specs in ${path.relative(ctx.root, ctx.specDir).split(path.sep).join('/')}: nothing to do`); return 0; }

  const outputs = [].concat(...specs.map(s => outputFiles(s).map(f => ({ spec: s, rel: f.rel, bytes: f.build() }))));
  let bad = 0;
  for (const o of outputs) {
    const file = path.join(ctx.root, ...o.rel.split('/'));
    const onDisk = fs.existsSync(file) ? fs.readFileSync(file) : null;
    if (check) {
      if (!onDisk) { log(`MISSING ${o.rel} (from ${o.spec.file})`); bad++; continue; }
      if (onDisk.equals(o.bytes)) { log(`ok ${o.rel}`); continue; }
      let i = 0;
      while (i < onDisk.length && i < o.bytes.length && onDisk[i] === o.bytes[i]) i++;
      log(`DIFFERS ${o.rel}: first difference at byte ${i} (the spec gives ${o.bytes.length} bytes, the file has ${onDisk.length}); rerun node tools/mbd2-gen.js`);
      bad++;
    } else if (onDisk && onDisk.equals(o.bytes)) {
      log(`unchanged ${o.rel}`);
    } else {
      fs.mkdirSync(path.dirname(file), { recursive: true });
      fs.writeFileSync(file, o.bytes);
      log(`wrote ${o.rel} (${o.bytes.length} bytes, id ${o.spec.definition.id})`);
    }
  }
  if (check) log(bad ? `${bad} of ${outputs.length} output(s) out of date` : `all ${outputs.length} output(s) match their specs`);
  return bad ? 1 : 0;
}

module.exports = {
  TAG, TAG_NAMES, KINDS, GenError, toNode, encode, decode, toPlain, child, formatTree, floatText,
  loadIds, loadNamespaces, defaultAssetSources, findAsset, zipIndex, makeContext, loadSpecs, validateSpec,
  validateAll, buildFile, outputRel, outputFiles, formatError, main,
};

if (require.main === module) process.exitCode = main(process.argv.slice(2));
