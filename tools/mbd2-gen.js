// Writes Multiblocked2 machine files (.cm, .sm) from JSON specs kept in git, so
// no machine is made by hand in MBD2's editor. MBD2 fails silently on almost
// every mistake in these files, so every spec is validated first and nothing is
// written unless all of them pass. Format: knowledge/technical/mbd2/mbd2-file-format.md.
//
//   node tools/mbd2-gen.js                 validate every mbd2/machines/*.json, then write all
//   node tools/mbd2-gen.js --check         validate and compare each output byte for byte; writes nothing
//   node tools/mbd2-gen.js --decode <file> print any .sm/.cm/NBT file as a tree with tag types
//
// A spec: { "kind": "create_machine" | "machine", "name": "<its file name>",
//           "definition": { ...data.definition... }, "comment": "optional, ignored",
//           "gate": "optional: a file under minecraft/, e.g. local/spike.json" }
// A spec with a gate is left out entirely (not validated, written or checked) unless that file exists and holds
// something other than nothing or JSON null: a throwaway machine stays off in normal play (B-089).
// Typing: string -> TAG_String; true/false -> TAG_Byte 1/0; integer -> TAG_Int;
// {"f": n} TAG_Float; {"d": n} TAG_Double; {"b": n} TAG_Byte; {"l": n} TAG_Long;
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
};

// Every .txt dump in reference/dumps/ (not full/): the first word of each line;
// lines starting with # are comments (extra-ids.txt) or tags (tag-names.txt).
function loadIds(root) {
  const dir = path.join(root, 'reference', 'dumps');
  const ids = new Set();
  const tags = new Set();
  if (!fs.existsSync(dir)) return { ids, tags };
  for (const f of fs.readdirSync(dir).filter(n => n.endsWith('.txt')).sort()) {
    for (const raw of fs.readFileSync(path.join(dir, f), 'utf8').split('\n')) {
      const line = raw.replace(/\r$/, '').trim();
      if (!line) continue;
      if (line.startsWith('#')) {
        if (f === 'tag-names.txt') tags.add(line.slice(1).split(/\s/)[0]);
        continue;
      }
      ids.add(line.split(/\s/)[0]);
    }
  }
  return { ids, tags };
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
};
const IO = ['IN', 'OUT', 'BOTH', 'NONE'];
const TRAIT_TYPES = ['fluid_tank', 'item_slot', 'forge_energy_storage', 'entity_handler', '!create_rotation', 'empty'];
const TOGGLES = ['renderer', 'rotationRenderer', 'shape', 'lightLevel', 'renderingBox', 'machineSound', 'machineFXs',
  'creativeTab', 'fluidFilterSettings', 'itemFilterSettings', 'autoIO', 'autoInput', 'autoOutput',
  'fancyRendererSettings', 'recipeLogicSettings', 'partSettings', 'catalyst'];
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
    'isGlobalVisible', 'useBlockLight', 'isGui3d'],
};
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
        } else if (type !== 'json_model' || !isPlainObject(r.data) || typeof r.data.modelLocation !== 'string') {
          err('RENDERER_UNSUPPORTED', `${at}.value`, `generated files use json_model with data.modelLocation (${type} is registered, but not supported here)`);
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
  } else if (kind === 'machine') {
    if ('kineticMachineSettings' in def || hasRotationTrait || (isPlainObject(root) && 'rotationRenderer' in root)) {
      err('KIND_MISMATCH', 'definition', 'kineticMachineSettings, !create_rotation and rotationRenderer belong to kind create_machine');
    }
  }
  return { errors, warnings };
}

function outputRel(spec) {
  const k = KINDS[spec.kind];
  return ['minecraft', 'ldlib2', 'assets', 'mbd2', k.folder, spec.name + k.suffix].join('/');
}

// The file's bytes: the editor's envelope around the definition.
function buildFile(spec) {
  const k = KINDS[spec.kind];
  const tree = { meta: { suffix: k.suffix, version: '1.0', name: k.project }, data: { definition: spec.definition } };
  return encode(toNode(tree), '');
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
    const extra = Object.keys(spec).filter(k => !['kind', 'name', 'definition', 'comment', 'gate'].includes(k));
    if (extra.length) fail('SPEC_SHAPE', '', `unknown top-level keys: ${extra.join(', ')} (allowed: kind, name, definition, comment, gate)`);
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
    const rel = outputRel(spec);
    if (fs.existsSync(path.join(ctx.root, ...rel.split('/')))) warnings.push(`${rel} is still on disk although its spec's gate (minecraft/${spec.gate}) is shut: its machine stays registered until the file is recycled (tools/recycle.ps1)`);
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

  const outputs = specs.map(s => ({ spec: s, rel: outputRel(s), bytes: buildFile(s) }));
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
  validateAll, buildFile, outputRel, formatError, main,
};

if (require.main === module) process.exitCode = main(process.argv.slice(2));
