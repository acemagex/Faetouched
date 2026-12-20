#!/usr/bin/env node
// Structure Dev: lays out jigsaw structure pieces as connected structure-block boxes in a Structure Dev world,
// writes script-made placeholder pieces, and exports the author's saved pieces back (B-044; playbook:
// knowledge/guides/structure-dev/index.md).
//
//   node tools/structure-dev.js layout <spec.json> [--force-placeholders]
//       Writes the dev functions (layout, build, fill) into the Structure Dev datapack and any missing
//       placeholder pieces into minecraft/kubejs/data/<ns>/structure/<structure>/. Never overwrites a piece
//       unless --force-placeholders, and never one the manifest marks as the author's.
//   node tools/structure-dev.js check <spec.json>
//       Checks the spec and the plan (connections, box overlaps, sizes) and that the generated functions are
//       up to date. Exit 1 on any problem.
//   node tools/structure-dev.js export <spec.json> --world "<save folder name>" [--accept]
//       Reads the pieces saved in that world (/structuredev save), skips any still identical to its placeholder,
//       copies the rest into the pack and marks them the author's in the manifest. A piece that differs from the
//       spec in size or connectors is reported and not copied unless --accept. Exit 1 if any piece was refused.
//   node tools/structure-dev.js wire <spec.json> [--check]
//       Slice 2: from the spec's `wiring` and the piece files, writes a copy of each levelled piece per level (its
//       jigsaw pools rewritten), one template pool per pool and the structure, after checking the math: every
//       jigsaw's pool exists and holds only pieces that can join it, every piece is reachable from the start pool
//       within `size`. Writes nothing if a check fails. --check compares instead of writing (check runs it too).
//
// Coordinates are x east, y up, z south. The plan never rotates a piece: a child is attached by a jigsaw that
// faces opposite its parent's, so each box in the world is the piece as it is saved.

'use strict';
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

// Where outputs go and saves are read from; tests point it at a temporary folder.
const REPO = process.env.STRUCTURE_DEV_ROOT ? path.resolve(process.env.STRUCTURE_DEV_ROOT) : path.resolve(__dirname, '..');
const DATA_VERSION = 3955; // Minecraft 1.21.1, read from vanilla and YUNG structure files
const MAX_BOX = 48; // the structure block's size cap per axis (1.21.1)
const DEV_PACK = 'minecraft/config/paxi/datapacks/faetouched_structure_dev';

class DevError extends Error {}

// ---------- NBT ----------

const T = { END: 0, BYTE: 1, SHORT: 2, INT: 3, LONG: 4, FLOAT: 5, DOUBLE: 6, BYTE_ARRAY: 7, STRING: 8, LIST: 9, COMPOUND: 10, INT_ARRAY: 11, LONG_ARRAY: 12 };

// Reads gzipped or raw NBT into plain values: numbers, strings, arrays, objects. Longs become BigInt.
function readNbt(buf) {
  let data = buf;
  if (data[0] === 0x1f && data[1] === 0x8b) data = zlib.gunzipSync(data);
  let o = 0;
  const need = n => { if (o + n > data.length) throw new DevError('NBT ends early at byte ' + o); };
  const str = () => { need(2); const n = data.readUInt16BE(o); o += 2; need(n); const s = data.toString('utf8', o, o + n); o += n; return s; };
  function payload(t) {
    switch (t) {
      case T.BYTE: need(1); return data.readInt8(o++);
      case T.SHORT: { need(2); const v = data.readInt16BE(o); o += 2; return v; }
      case T.INT: { need(4); const v = data.readInt32BE(o); o += 4; return v; }
      case T.LONG: { need(8); const v = data.readBigInt64BE(o); o += 8; return v; }
      case T.FLOAT: { need(4); const v = data.readFloatBE(o); o += 4; return v; }
      case T.DOUBLE: { need(8); const v = data.readDoubleBE(o); o += 8; return v; }
      case T.BYTE_ARRAY: { need(4); const n = data.readInt32BE(o); o += 4; need(n); const a = Array.from(data.subarray(o, o + n), b => (b << 24) >> 24); o += n; return a; }
      case T.STRING: return str();
      case T.LIST: { need(5); const et = data[o++]; const n = data.readInt32BE(o); o += 4; const a = []; for (let i = 0; i < n; i++) a.push(payload(et)); return a; }
      case T.COMPOUND: { const c = {}; for (;;) { need(1); const tt = data[o++]; if (tt === T.END) break; const k = str(); c[k] = payload(tt); } return c; }
      case T.INT_ARRAY: { need(4); const n = data.readInt32BE(o); o += 4; const a = []; for (let i = 0; i < n; i++) { need(4); a.push(data.readInt32BE(o)); o += 4; } return a; }
      case T.LONG_ARRAY: { need(4); const n = data.readInt32BE(o); o += 4; const a = []; for (let i = 0; i < n; i++) { need(8); a.push(data.readBigInt64BE(o)); o += 8; } return a; }
      default: throw new DevError('unknown NBT tag ' + t + ' at byte ' + (o - 1));
    }
  }
  need(1);
  const t = data[o++];
  if (t !== T.COMPOUND) throw new DevError('NBT root is not a compound');
  str();
  return payload(T.COMPOUND);
}

// Writes a structure file. Values are typed by the caller with tagged wrappers where JS can't tell:
// int(n), byte(n), and lists of ints; plain numbers are ints, strings are strings, objects compounds.
const byte = v => ({ __t: T.BYTE, v });
function writeNbt(root) {
  const parts = [];
  const u8 = v => { const b = Buffer.alloc(1); b.writeUInt8(v); parts.push(b); };
  const i32 = v => { const b = Buffer.alloc(4); b.writeInt32BE(v); parts.push(b); };
  const str = s => { const b = Buffer.from(s, 'utf8'); const h = Buffer.alloc(2); h.writeUInt16BE(b.length); parts.push(h, b); };
  const typeOf = v => {
    if (v && v.__t !== undefined) return v.__t;
    if (typeof v === 'string') return T.STRING;
    if (typeof v === 'number') { if (!Number.isInteger(v)) throw new DevError('non-integer number in NBT: ' + v); return T.INT; }
    if (Array.isArray(v)) return T.LIST;
    if (v && typeof v === 'object') return T.COMPOUND;
    throw new DevError('cannot write ' + v + ' as NBT');
  };
  function payload(t, v) {
    switch (t) {
      case T.BYTE: { const b = Buffer.alloc(1); b.writeInt8(v.v); parts.push(b); return; }
      case T.INT: i32(v); return;
      case T.STRING: str(v); return;
      case T.LIST: {
        const et = v.length ? typeOf(v[0]) : T.END;
        v.forEach((x, i) => { if (typeOf(x) !== et) throw new DevError('NBT list mixes tag types at element ' + i); });
        u8(et); i32(v.length); v.forEach(x => payload(et, x)); return;
      }
      case T.COMPOUND:
        for (const [k, x] of Object.entries(v)) { const tt = typeOf(x); u8(tt); str(k); payload(tt, x); }
        u8(T.END); return;
      default: throw new DevError('unsupported NBT tag ' + t);
    }
  }
  u8(T.COMPOUND); str(''); payload(T.COMPOUND, root);
  return zlib.gzipSync(Buffer.concat(parts));
}

// Lossless NBT, for rewriting the author's saved pieces without changing anything else in them: every node keeps
// its tag type ({ t, v }; lists also carry their element type `et`), compounds keep their key order as
// [key, node] pairs, and the root keeps its name. writeNbtTyped(readNbtTyped(x)) gives back x's exact bytes.
function readNbtTyped(buf) {
  let data = buf;
  if (data[0] === 0x1f && data[1] === 0x8b) data = zlib.gunzipSync(data);
  let o = 0;
  const need = n => { if (o + n > data.length) throw new DevError('NBT ends early at byte ' + o); };
  const str = () => { need(2); const n = data.readUInt16BE(o); o += 2; need(n); const s = data.toString('utf8', o, o + n); o += n; return s; };
  function payload(t) {
    switch (t) {
      case T.BYTE: need(1); return { t, v: data.readInt8(o++) };
      case T.SHORT: { need(2); const v = data.readInt16BE(o); o += 2; return { t, v }; }
      case T.INT: { need(4); const v = data.readInt32BE(o); o += 4; return { t, v }; }
      case T.LONG: { need(8); const v = data.readBigInt64BE(o); o += 8; return { t, v }; }
      case T.FLOAT: { need(4); const v = data.readFloatBE(o); o += 4; return { t, v }; }
      case T.DOUBLE: { need(8); const v = data.readDoubleBE(o); o += 8; return { t, v }; }
      case T.BYTE_ARRAY: { need(4); const n = data.readInt32BE(o); o += 4; need(n); const v = Buffer.from(data.subarray(o, o + n)); o += n; return { t, v }; }
      case T.STRING: return { t, v: str() };
      case T.LIST: { need(5); const et = data[o++]; const n = data.readInt32BE(o); o += 4; const v = []; for (let i = 0; i < n; i++) v.push(payload(et)); return { t, et, v }; }
      case T.COMPOUND: { const v = []; for (;;) { need(1); const tt = data[o++]; if (tt === T.END) break; const k = str(); v.push([k, payload(tt)]); } return { t, v }; }
      case T.INT_ARRAY: { need(4); const n = data.readInt32BE(o); o += 4; const v = []; for (let i = 0; i < n; i++) { need(4); v.push(data.readInt32BE(o)); o += 4; } return { t, v }; }
      case T.LONG_ARRAY: { need(4); const n = data.readInt32BE(o); o += 4; const v = []; for (let i = 0; i < n; i++) { need(8); v.push(data.readBigInt64BE(o)); o += 8; } return { t, v }; }
      default: throw new DevError('unknown NBT tag ' + t + ' at byte ' + (o - 1));
    }
  }
  need(1);
  if (data[o++] !== T.COMPOUND) throw new DevError('NBT root is not a compound');
  const name = str();
  const root = payload(T.COMPOUND);
  if (o !== data.length) throw new DevError('NBT has ' + (data.length - o) + ' trailing bytes');
  return { name, root };
}

// Returns the raw (uncompressed) bytes; gzip them to write a file.
function writeNbtTyped(doc) {
  const parts = [];
  const put = (n, fn) => { const b = Buffer.alloc(n); fn(b); parts.push(b); };
  const str = s => { const b = Buffer.from(s, 'utf8'); put(2, h => h.writeUInt16BE(b.length)); parts.push(b); };
  function payload(node) {
    const { t, v } = node;
    switch (t) {
      case T.BYTE: return put(1, b => b.writeInt8(v));
      case T.SHORT: return put(2, b => b.writeInt16BE(v));
      case T.INT: return put(4, b => b.writeInt32BE(v));
      case T.LONG: return put(8, b => b.writeBigInt64BE(v));
      case T.FLOAT: return put(4, b => b.writeFloatBE(v));
      case T.DOUBLE: return put(8, b => b.writeDoubleBE(v));
      case T.BYTE_ARRAY: put(4, b => b.writeInt32BE(v.length)); parts.push(Buffer.from(v)); return;
      case T.STRING: return str(v);
      case T.LIST: put(1, b => b.writeUInt8(node.et)); put(4, b => b.writeInt32BE(v.length)); v.forEach(payload); return;
      case T.COMPOUND: for (const [k, x] of v) { put(1, b => b.writeUInt8(x.t)); str(k); payload(x); } put(1, b => b.writeUInt8(T.END)); return;
      case T.INT_ARRAY: put(4, b => b.writeInt32BE(v.length)); v.forEach(x => put(4, b => b.writeInt32BE(x))); return;
      case T.LONG_ARRAY: put(4, b => b.writeInt32BE(v.length)); v.forEach(x => put(8, b => b.writeBigInt64BE(x))); return;
      default: throw new DevError('unsupported NBT tag ' + t);
    }
  }
  put(1, b => b.writeUInt8(T.COMPOUND)); str(doc.name); payload(doc.root);
  return Buffer.concat(parts);
}
const cget = (node, key) => { const e = node && node.t === T.COMPOUND ? node.v.find(([k]) => k === key) : null; return e ? e[1] : undefined; };
const rawNbt = buf => (buf[0] === 0x1f && buf[1] === 0x8b ? zlib.gunzipSync(buf) : buf);

// ---------- directions ----------

const DIRS = {
  north: [0, 0, -1], south: [0, 0, 1], east: [1, 0, 0], west: [-1, 0, 0], up: [0, 1, 0], down: [0, -1, 0],
};
const OPPOSITE = { north: 'south', south: 'north', east: 'west', west: 'east', up: 'down', down: 'up' };

// The jigsaw block's `orientation` state: front then top. Vertical jigsaws point their top north, as vanilla does.
function orientationOf(facing) {
  if (facing === 'up' || facing === 'down') return facing + '_north';
  return facing + '_up';
}
function facingOfOrientation(o) { return String(o).split('_')[0]; }

const add = (a, b) => [a[0] + b[0], a[1] + b[1], a[2] + b[2]];
const sub = (a, b) => [a[0] - b[0], a[1] - b[1], a[2] - b[2]];
const scale = (a, k) => [a[0] * k, a[1] * k, a[2] * k];

// ---------- spec ----------

function loadSpec(specPath) {
  const abs = path.resolve(specPath);
  let spec;
  try { spec = JSON.parse(fs.readFileSync(abs, 'utf8')); } catch (e) { throw new DevError('cannot read spec ' + specPath + ': ' + e.message); }
  spec.__path = abs;
  return spec;
}

const ID_RE = /^[a-z0-9_.-]+:[a-z0-9_./-]+$/;
const SHORT_RE = /^[a-z0-9_./-]+$/;

// Expands a short name to <ns>:<structure>/<name>; full IDs (with a colon) stay as they are.
function fullId(spec, short) {
  if (short.includes(':')) return short;
  return spec.namespace + ':' + spec.structure + '/' + short;
}
function pieceId(spec, piece) { return spec.namespace + ':' + spec.structure + '/' + piece; }

// A jigsaw's pool as written into a placeholder: {level} reads `level`, a per-level map reads `by_level`.
function placeholderPool(spec, pool) {
  if (pool === undefined) return 'minecraft:empty';
  if (typeof pool === 'object') return fullId(spec, 'by_level');
  return fullId(spec, pool.split('{level}').join('level'));
}

// Every jigsaw of a piece with its connector filled in: { label, at, facing, name, target, pool, joint, final }.
function jigsawsOf(spec, pieceName) {
  const piece = spec.pieces[pieceName];
  return Object.entries(piece.jigsaws || {}).map(([label, j]) => {
    const c = spec.connectors[j.use] || {};
    return {
      label, at: j.at, facing: j.facing,
      name: fullId(spec, j.name || c.name || 'empty'),
      target: c.target || j.target ? fullId(spec, j.target || c.target) : 'minecraft:empty',
      pool: placeholderPool(spec, j.pool),
      joint: j.joint || c.joint || 'aligned',
      final: j.final || c.final || 'minecraft:air',
    };
  });
}

function validateSpec(spec) {
  const problems = [];
  const p = msg => problems.push(msg);
  if (!spec.structure || !SHORT_RE.test(spec.structure)) p('structure: a lowercase name is required');
  if (!spec.namespace || !/^[a-z0-9_.-]+$/.test(spec.namespace)) p('namespace: a lowercase namespace is required');
  if (!Array.isArray(spec.origin) || spec.origin.length !== 3) p('origin: [x, y, z] is required');
  if (!Number.isInteger(spec.gap) || spec.gap < 2) p('gap: an integer of at least 2 is required (the glass plates and structure blocks sit in it)');
  const levels = spec.levels || [];
  for (const [cname, c] of Object.entries(spec.connectors || {})) {
    if (!c.name) p(`connector ${cname}: name is required`);
    if (c.joint && !['rollable', 'aligned'].includes(c.joint)) p(`connector ${cname}: joint must be rollable or aligned`);
  }
  const pieces = spec.pieces || {};
  if (!Object.keys(pieces).length) p('pieces: none defined');
  for (const [name, piece] of Object.entries(pieces)) {
    const where = 'piece ' + name;
    if (!/^[a-z0-9_]+\/[a-z0-9_]+$/.test(name)) p(`${where}: name must be <kind>/<variant>, lowercase`);
    const s = piece.size;
    if (!Array.isArray(s) || s.length !== 3 || s.some(v => !Number.isInteger(v) || v < 1)) { p(`${where}: size must be three positive integers`); continue; }
    if (s.some(v => v > MAX_BOX)) p(`${where}: size ${s.join('x')} is over the structure block's ${MAX_BOX} per axis; split it`);
    for (const lv of piece.levels || []) if (!levels.includes(lv)) p(`${where}: level ${lv} is not in the spec's levels`);
    const seen = new Map();
    for (const [label, j] of Object.entries(piece.jigsaws || {})) {
      const jw = `${where} jigsaw ${label}`;
      if (!DIRS[j.facing]) { p(`${jw}: facing must be one of ${Object.keys(DIRS).join(', ')}`); continue; }
      if (!Array.isArray(j.at) || j.at.length !== 3) { p(`${jw}: at must be [x, y, z]`); continue; }
      if (j.at.some((v, i) => !Number.isInteger(v) || v < 0 || v >= s[i])) p(`${jw}: at ${j.at.join(',')} is outside the box`);
      else {
        // A jigsaw connects out of the box, so it sits on the face it points through. The one exception is an
        // up-facing pad inside the box (a house standing in its deck's box: the child must fit inside the parent).
        const d = DIRS[j.facing];
        const onFace = d.every((dv, i) => dv === 0 || (dv > 0 ? j.at[i] === s[i] - 1 : j.at[i] === 0));
        if (!onFace && j.facing !== 'up') p(`${jw}: faces ${j.facing} but is not on that face of the box`);
      }
      if (j.use && !spec.connectors[j.use]) p(`${jw}: unknown connector ${j.use}`);
      if (!j.use && !j.name) p(`${jw}: needs a connector (use) or a name`);
      if (typeof j.pool === 'string' && j.pool.includes('{level}') && !(piece.levels || []).length) p(`${jw}: pool uses {level} but the piece has no levels`);
      if (j.pool && typeof j.pool === 'object') for (const lv of piece.levels || []) if (!j.pool[lv]) p(`${jw}: pool map has no entry for level ${lv}`);
      const key = (j.at || []).join(',');
      if (seen.has(key)) p(`${jw}: same position as jigsaw ${seen.get(key)}`);
      seen.set(key, label);
    }
    for (const [i, op] of (piece.shape || []).entries()) {
      if (!Array.isArray(op) || !['fill', 'walls', 'sphere'].includes(op[0])) { p(`${where} shape ${i}: must be ["fill"|"walls"|"sphere", block, a, b]`); continue; }
      if (typeof op[1] !== 'string' || !ID_RE.test(op[1].split('[')[0])) p(`${where} shape ${i}: bad block ${op[1]}`);
    }
  }
  // Every connector target names some connector, so every jigsaw can find a partner.
  const names = new Set(Object.values(spec.connectors || {}).map(c => c.name));
  for (const [cname, c] of Object.entries(spec.connectors || {})) if (c.target && !names.has(c.target)) p(`connector ${cname}: target ${c.target} is no connector's name`);
  return problems;
}

// ---------- plan ----------

// Places every plan entry. Returns { boxes: [{piece, min, size}], links: [{from, to, cells}], problems }.
function computePlan(spec) {
  const problems = [];
  const placed = new Map();
  const links = [];
  const jig = (pieceName, label) => (spec.pieces[pieceName] && spec.pieces[pieceName].jigsaws || {})[label];
  for (const [i, entry] of (spec.plan || []).entries()) {
    const where = `plan ${i} (${entry.piece})`;
    const piece = spec.pieces[entry.piece];
    if (!piece) { problems.push(`${where}: no such piece`); continue; }
    if (placed.has(entry.piece)) { problems.push(`${where}: already placed; each piece has one box, so put a second use in another variant`); continue; }
    if (!entry.to) {
      if (i !== 0) problems.push(`${where}: only the first entry may have no "to"`);
      placed.set(entry.piece, { piece: entry.piece, min: spec.origin.slice(), size: piece.size });
      continue;
    }
    const [parentName, parentLabel] = entry.to.split('.');
    const parent = placed.get(parentName);
    if (!parent) { problems.push(`${where}: parent ${parentName} is not placed before it`); continue; }
    const pj = jig(parentName, parentLabel);
    const cj = jig(entry.piece, entry.via);
    if (!pj) { problems.push(`${where}: ${parentName} has no jigsaw ${parentLabel}`); continue; }
    if (!cj) { problems.push(`${where}: no jigsaw ${entry.via}`); continue; }
    if (cj.facing !== OPPOSITE[pj.facing]) {
      problems.push(`${where}: ${entry.via} faces ${cj.facing}, but ${entry.to} faces ${pj.facing}; the plan never rotates, so attach it by a jigsaw facing ${OPPOSITE[pj.facing]}`);
      continue;
    }
    // Connector match: the parent's target must be the child's name (as the game requires).
    const pc = spec.connectors[pj.use] || {};
    const cc = spec.connectors[cj.use] || {};
    const pTarget = fullId(spec, pj.target || pc.target || 'minecraft:empty');
    const cName = fullId(spec, cj.name || cc.name || 'minecraft:empty');
    if (pTarget !== cName) problems.push(`${where}: ${entry.to} targets "${pTarget}" but ${entry.via} is named "${cName}"; the game would never join them`);
    // Exploded view: step along the parent's facing until the boxes are at least `gap` apart on that axis.
    const d = DIRS[pj.facing];
    const axis = d.findIndex(v => v !== 0);
    const pWorld = add(parent.min, pj.at);
    let k = 1 + spec.gap;
    let min;
    for (;;) {
      const cWorld = add(pWorld, scale(d, k));
      min = sub(cWorld, cj.at);
      const sep = d[axis] > 0 ? min[axis] - (parent.min[axis] + parent.size[axis]) : parent.min[axis] - (min[axis] + piece.size[axis]);
      if (sep >= spec.gap) break;
      k++;
    }
    placed.set(entry.piece, { piece: entry.piece, min, size: piece.size });
    const cells = [];
    for (let s = 1; s < k; s++) cells.push(add(pWorld, scale(d, s)));
    links.push({ from: entry.to, to: entry.piece + '.' + entry.via, axis: ['x', 'y', 'z'][axis], cells });
  }
  // Rows: the other variants, side by side beyond the plan's south edge.
  const all = [...placed.values()];
  let maxZ = Math.max(...all.map(b => b.min[2] + b.size[2]), spec.origin[2]);
  let minX = Math.min(...all.map(b => b.min[0]), spec.origin[0]);
  let x = minX;
  const rowZ = maxZ + spec.gap + 6;
  for (const name of spec.rows || []) {
    const piece = spec.pieces[name];
    if (!piece) { problems.push(`rows: no such piece ${name}`); continue; }
    if (placed.has(name)) { problems.push(`rows: ${name} is already in the plan`); continue; }
    placed.set(name, { piece: name, min: [x, spec.origin[1], rowZ], size: piece.size, row: true });
    x += piece.size[0] + spec.gap + 2;
  }
  const missing = Object.keys(spec.pieces).filter(n => !placed.has(n));
  if (missing.length) problems.push('pieces in neither the plan nor the rows (they get no box): ' + missing.join(', '));
  // Overlaps, counting the plate below and the structure block at the corner (one block out on -x, -y, -z).
  const boxes = [...placed.values()];
  const ext = b => ({ lo: sub(b.min, [1, 1, 1]), hi: add(b.min, b.size) });
  for (let a = 0; a < boxes.length; a++) for (let b = a + 1; b < boxes.length; b++) {
    const A = ext(boxes[a]); const B = ext(boxes[b]);
    if ([0, 1, 2].every(i => A.lo[i] < B.hi[i] && B.lo[i] < A.hi[i])) problems.push(`boxes overlap: ${boxes[a].piece} and ${boxes[b].piece}`);
  }
  const inBox = c => boxes.some(b => [0, 1, 2].every(i => c[i] >= b.min[i] - 1 && c[i] < b.min[i] + b.size[i]));
  for (const l of links) l.cells = l.cells.filter(c => !inBox(c));
  return { boxes, links, problems };
}

// ---------- outputs ----------

function devDir(spec) { return path.join(REPO, DEV_PACK, 'data', spec.namespace, 'function', 'dev', spec.structure); }
function pieceDir(spec) { return path.join(REPO, 'minecraft', 'kubejs', 'data', spec.namespace, 'structure', spec.structure); }
function piecePath(spec, name) { return path.join(pieceDir(spec), ...name.split('/')) + '.nbt'; }
function manifestPath(spec) { return path.join(path.dirname(spec.__path), 'manifest.json'); }
// A missing manifest starts empty; an unreadable one stops everything, since it guards the author's pieces.
function readManifest(spec) {
  let text;
  try { text = fs.readFileSync(manifestPath(spec), 'utf8'); } catch (e) {
    if (e.code === 'ENOENT') return { pieces: {} };
    throw new DevError('cannot read ' + manifestPath(spec) + ': ' + e.message);
  }
  let m;
  try { m = JSON.parse(text); } catch (e) { throw new DevError('manifest ' + manifestPath(spec) + ' is not valid JSON (' + e.message + '); fix it by hand before running again'); }
  if (!m || typeof m.pieces !== 'object') throw new DevError('manifest ' + manifestPath(spec) + ' has no pieces map');
  return m;
}

const pos = p => p.join(' ');
const sbname = s => JSON.stringify(s);

function functionTexts(spec, plan) {
  const header = `# Generated by tools/structure-dev.js from structures/${spec.structure}/spec.json. Do not edit.\n`;
  const all = plan.boxes;
  const lo = [Math.min(...all.map(b => b.min[0])) - 2, Math.min(...all.map(b => b.min[1])) - 2, Math.min(...all.map(b => b.min[2])) - 2];
  const hi = [Math.max(...all.map(b => b.min[0] + b.size[0])) + 2, Math.max(...all.map(b => b.min[1] + b.size[1])) + 2, Math.max(...all.map(b => b.min[2] + b.size[2])) + 2];
  const fn = name => `${spec.namespace}:dev/${spec.structure}/${name}`;
  const layout = header + [
    `# Run once in a Structure Dev world: keeps it day, loads the area, then builds the boxes 2 seconds later.`,
    `gamerule doDaylightCycle false`, `gamerule doWeatherCycle false`, `gamerule doMobSpawning false`, `time set noon`, `weather clear`,
    `forceload add ${lo[0]} ${lo[2]} ${hi[0]} ${hi[2]}`,
    `tp @s ${spec.origin[0] - 6} ${spec.origin[1] + 2} ${spec.origin[2] - 6}`,
    `schedule function ${fn('build')} 2s`,
    `tellraw @s {"text":"Structure Dev: building the ${spec.structure} boxes in 2 seconds. Then /function ${fn('fill')} once for the placeholders."}`,
  ].join('\n') + '\n';
  const b = [`# Boxes: a structure block at each box's corner (save mode, outline shown), a glass plate under it, a sign.`];
  for (const box of all) {
    const [x, y, z] = box.min;
    const [sx, sy, sz] = box.size;
    b.push(`fill ${x} ${y - 1} ${z} ${x + sx - 1} ${y - 1} ${z + sz - 1} minecraft:glass`);
    b.push(`setblock ${x - 1} ${y - 1} ${z - 1} minecraft:structure_block[mode=save]{mode:"SAVE",name:${sbname(pieceId(spec, box.piece))},author:"structure-dev",posX:1,posY:1,posZ:1,sizeX:${sx},sizeY:${sy},sizeZ:${sz},rotation:"NONE",mirror:"NONE",ignoreEntities:1b,showboundingbox:1b,showair:0b,integrity:1.0f,seed:0L} replace`);
    const [kind, variant] = box.piece.split('/');
    b.push(`setblock ${x - 1} ${y} ${z - 1} minecraft:oak_sign[rotation=8]{front_text:{messages:['${JSON.stringify(kind)}','${JSON.stringify(variant)}','${JSON.stringify(box.row ? 'variant row' : 'plan')}','""']}} replace`);
  }
  b.push(`# Links: chains between joined jigsaws.`);
  for (const l of plan.links) for (const c of l.cells) b.push(`setblock ${pos(c)} minecraft:chain[axis=${l.axis}] keep`);
  b.push(`tellraw @a {"text":"Structure Dev: ${all.length} boxes built for ${spec.structure}."}`);
  const build = header + b.join('\n') + '\n';
  const f = [`# Fills every box with its saved piece (the placeholder until the author saves one). Overwrites the boxes' contents.`];
  for (const box of all) f.push(`place template ${pieceId(spec, box.piece)} ${pos(box.min)}`);
  f.push(`tellraw @a {"text":"Structure Dev: filled ${all.length} boxes of ${spec.structure}."}`);
  const fill = header + f.join('\n') + '\n';
  return { 'layout.mcfunction': layout, 'build.mcfunction': build, 'fill.mcfunction': fill };
}

// "minecraft:ladder[facing=south]" -> { Name, Properties }
function parseState(s) {
  const m = /^([a-z0-9_.-]+:[a-z0-9_./-]+)(?:\[(.*)\])?$/.exec(s);
  if (!m) throw new DevError('bad block state ' + s);
  const entry = { Name: m[1] };
  if (m[2]) {
    entry.Properties = {};
    for (const kv of m[2].split(',')) { const [k, v] = kv.split('='); if (!k || v === undefined) throw new DevError('bad block state ' + s); entry.Properties[k.trim()] = v.trim(); }
  }
  return entry;
}
const stateKey = e => e.Name + (e.Properties ? '[' + Object.entries(e.Properties).map(([k, v]) => k + '=' + v).join(',') + ']' : '');

// Builds a placeholder structure file from the piece's shape ops and jigsaws.
function placeholderNbt(spec, name) {
  const piece = spec.pieces[name];
  const [sx, sy, sz] = piece.size;
  const cells = new Map(); // "x,y,z" -> { state, nbt }
  const put = (x, y, z, state, nbt) => {
    if (x < 0 || y < 0 || z < 0 || x >= sx || y >= sy || z >= sz) return;
    const k = x + ',' + y + ',' + z;
    if (state === 'minecraft:air') cells.delete(k); else cells.set(k, { state, nbt });
  };
  for (const op of piece.shape || []) {
    const [kind, state, a, b] = op;
    if (kind === 'fill' || kind === 'walls') {
      const lo = [0, 1, 2].map(i => Math.min(a[i], b[i])); const hi = [0, 1, 2].map(i => Math.max(a[i], b[i]));
      for (let x = lo[0]; x <= hi[0]; x++) for (let y = lo[1]; y <= hi[1]; y++) for (let z = lo[2]; z <= hi[2]; z++) {
        if (kind === 'walls' && x !== lo[0] && x !== hi[0] && z !== lo[2] && z !== hi[2]) continue;
        put(x, y, z, state);
      }
    } else if (kind === 'sphere') {
      const [cx, cy, cz] = a; const [rx, ry, rz] = b;
      for (let x = cx - rx; x <= cx + rx; x++) for (let y = cy - ry; y <= cy + ry; y++) for (let z = cz - rz; z <= cz + rz; z++) {
        const v = ((x - cx) / (rx + 0.5)) ** 2 + ((y - cy) / (ry + 0.5)) ** 2 + ((z - cz) / (rz + 0.5)) ** 2;
        if (v <= 1) put(x, y, z, state);
      }
    }
  }
  for (const j of jigsawsOf(spec, name)) {
    put(j.at[0], j.at[1], j.at[2], `minecraft:jigsaw[orientation=${orientationOf(j.facing)}]`, {
      id: 'minecraft:jigsaw', name: j.name, target: j.target, pool: j.pool, final_state: j.final, joint: j.joint,
      placement_priority: 0, selection_priority: 0,
    });
  }
  const palette = []; const index = new Map();
  const blocks = [];
  for (const [k, c] of [...cells.entries()].sort()) {
    const e = parseState(c.state); const key = stateKey(e);
    if (!index.has(key)) { index.set(key, palette.length); palette.push(e); }
    const b = { pos: k.split(',').map(Number), state: index.get(key) };
    if (c.nbt) b.nbt = c.nbt;
    blocks.push(b);
  }
  return writeNbt({ size: [sx, sy, sz], entities: [], blocks, palette, DataVersion: DATA_VERSION });
}

// Reads a structure file into { size, jigsaws: [{at, facing, name, target, pool, joint, final}], blockCount }.
function readPiece(buf) {
  const root = readNbt(buf);
  const palette = root.palette || (root.palettes && root.palettes[0]);
  if (!Array.isArray(root.size) || !Array.isArray(palette) || !Array.isArray(root.blocks)) throw new DevError('not a structure file (no size, palette or blocks)');
  const jigsaws = [];
  for (const b of root.blocks) {
    const p = palette[b.state];
    if (!p || p.Name !== 'minecraft:jigsaw') continue;
    const n = b.nbt || {};
    jigsaws.push({ at: b.pos, facing: facingOfOrientation(p.Properties && p.Properties.orientation), name: n.name, target: n.target, pool: n.pool, joint: n.joint, final: n.final_state });
  }
  jigsaws.sort((a, b) => a.at.join(',').localeCompare(b.at.join(',')));
  return { size: root.size, jigsaws, blockCount: root.blocks.length, dataVersion: root.DataVersion };
}

// The non-air blocks of a structure file as "x,y,z=name" lines, sorted, for telling an untouched placeholder
// from a build. Blocks count by name only: the game saves every state property (axis, waterlogged, fence sides,
// leaf distance), and fences and leaves change state from their neighbours once placed, so a box nobody touched
// comes back with fuller states than its placeholder. Jigsaws count by orientation and connector fields. A change
// to block states alone (turning stairs) therefore isn't noticed.
const AIRS = new Set(['minecraft:air', 'minecraft:cave_air', 'minecraft:void_air']);
function contentKey(buf) {
  const root = readNbt(buf);
  const palette = root.palette || (root.palettes && root.palettes[0]) || [];
  const lines = [];
  for (const b of root.blocks || []) {
    const p = palette[b.state];
    if (!p || AIRS.has(p.Name)) continue;
    let line = b.pos.join(',') + '=' + p.Name;
    if (p.Name === 'minecraft:jigsaw') {
      const n = b.nbt || {};
      line += '[' + (p.Properties && p.Properties.orientation) + ']' + ['name', 'target', 'pool', 'joint', 'final_state'].map(k => k + '=' + n[k]).join(';');
    }
    lines.push(line);
  }
  return (root.size || []).join('x') + '\n' + lines.sort().join('\n');
}

// Differences between a saved piece and the spec: size, then jigsaws by position.
function comparePiece(spec, name, saved) {
  const diffs = [];
  const piece = spec.pieces[name];
  if (saved.size.join(',') !== piece.size.join(',')) diffs.push(`size ${saved.size.join('x')} (spec ${piece.size.join('x')})`);
  const want = new Map(jigsawsOf(spec, name).map(j => [j.at.join(','), j]));
  const got = new Map(saved.jigsaws.map(j => [j.at.join(','), j]));
  for (const [k, w] of want) {
    const g = got.get(k);
    if (!g) { diffs.push(`jigsaw ${w.label} missing at ${k}`); continue; }
    for (const f of ['facing', 'name', 'target', 'pool', 'joint']) if (String(g[f]) !== String(w[f])) diffs.push(`jigsaw ${w.label} at ${k}: ${f} ${g[f]} (spec ${w[f]})`);
  }
  for (const [k, g] of got) if (!want.has(k)) diffs.push(`extra jigsaw at ${k} facing ${g.facing} named ${g.name}`);
  return diffs;
}

// ---------- wiring (slice 2): per-level copies, pools, the structure ----------

const ENGINES = {
  'yungsapi:yung_jigsaw': { element: 'yungsapi:yung_single_element', maxSize: 128 },
  'minecraft:jigsaw': { element: 'minecraft:single_pool_element', maxSize: 20 },
};
const PROJECTIONS = ['rigid', 'terrain_matching'];
const TERRAIN = ['none', 'beard_thin', 'beard_box', 'bury', 'encapsulate'];
// Vanilla 1.21.1's generation steps and heightmap types (GenerationStep.Decoration, Heightmap.Types).
const STEPS = ['raw_generation', 'lakes', 'local_modifications', 'underground_structures', 'surface_structures', 'strongholds', 'underground_ores', 'underground_decoration', 'fluid_springs', 'vegetal_decoration', 'top_layer_modification'];
const HEIGHTMAPS = ['WORLD_SURFACE_WG', 'WORLD_SURFACE', 'OCEAN_FLOOR_WG', 'OCEAN_FLOOR', 'MOTION_BLOCKING', 'MOTION_BLOCKING_NO_LEAVES'];

function poolDir(spec) { return path.join(REPO, 'minecraft', 'kubejs', 'data', spec.namespace, 'worldgen', 'template_pool', spec.structure); }
function structurePath(spec) { return path.join(REPO, 'minecraft', 'kubejs', 'data', spec.namespace, 'worldgen', 'structure', spec.structure + '.json'); }
// A levelled piece's copy for one level: <structure>/levels/<level>/<kind>/<variant>.
const levelName = (name, lv) => 'levels/' + lv + '/' + name;
// A spec pool for one level: "decks_{level}" -> "decks_l1"; a map picks its level's entry.
function poolFor(pool, lv) {
  if (pool === undefined) return undefined;
  if (typeof pool === 'object') return pool[lv];
  return lv === undefined ? pool : pool.split('{level}').join(lv);
}

function validateWiring(spec) {
  const w = spec.wiring;
  const problems = [];
  const p = m => problems.push('wiring: ' + m);
  if (!w || typeof w !== 'object') return ['wiring: missing (the structure settings: engine, start_pool, size, ...)'];
  const eng = ENGINES[w.engine];
  if (!eng) p(`engine must be one of ${Object.keys(ENGINES).join(', ')}`);
  if (!w.start_pool || !SHORT_RE.test(w.start_pool)) p('start_pool: a pool name is required');
  if (!Number.isInteger(w.size) || w.size < 0 || (eng && w.size > eng.maxSize)) p(`size must be 0-${eng ? eng.maxSize : 128}`);
  const terrain = w.terrain_adaptation || 'none';
  if (!TERRAIN.includes(terrain)) p(`terrain_adaptation must be one of ${TERRAIN.join(', ')}`);
  const maxDist = terrain === 'none' ? 128 : 116; // both engines cap reach at 116 with vanilla terrain adaptation
  if (!Number.isInteger(w.max_distance_from_center) || w.max_distance_from_center < 1 || w.max_distance_from_center > maxDist) p(`max_distance_from_center must be 1-${maxDist}${terrain === 'none' ? '' : ' with terrain adaptation'}`);
  if (typeof w.biomes !== 'string' || !ID_RE.test(w.biomes.replace(/^#/, ''))) p('biomes: a biome tag (#ns:path) or biome ID is required');
  if (!Number.isInteger(w.start_height)) p('start_height: an integer (blocks above the surface when projected) is required');
  if (w.step !== undefined && !STEPS.includes(w.step)) p(`step must be one of ${STEPS.join(', ')}`);
  if (w.project_start_to_heightmap !== undefined && !HEIGHTMAPS.includes(w.project_start_to_heightmap)) p(`project_start_to_heightmap must be one of ${HEIGHTMAPS.join(', ')}`);
  if (w.processors !== undefined && (typeof w.processors !== 'string' || !ID_RE.test(w.processors))) p('processors: a processor list ID is required');
  for (const [name, piece] of Object.entries(spec.pieces || {})) {
    if (piece.projection && !PROJECTIONS.includes(piece.projection)) p(`piece ${name}: projection must be ${PROJECTIONS.join(' or ')}`);
    if (piece.weight !== undefined && (!Number.isInteger(piece.weight) || piece.weight < 1 || piece.weight > 150)) p(`piece ${name}: weight must be 1-150`);
    if (!(piece.pools || []).length) p(`piece ${name}: in no pool, so nothing can place it`);
  }
  return problems;
}

// Rewrites a levelled piece's jigsaw pools for one level, matching each jigsaw to the spec by position. Everything
// else in the file is left byte for byte. Returns { buf (raw NBT), problems }.
function levelCopy(spec, name, lv, buf) {
  const problems = [];
  const doc = readNbtTyped(buf);
  // A structure file has one `palette`, or several `palettes` sharing state indices: a jigsaw in any of them counts.
  const palettes = cget(doc.root, 'palette') ? [cget(doc.root, 'palette')] : ((cget(doc.root, 'palettes') || { v: [] }).v);
  const blocks = cget(doc.root, 'blocks');
  if (!palettes.length || !blocks) throw new DevError(`${name}: not a structure file`);
  const jigsawStates = new Set();
  for (const pal of palettes) pal.v.forEach((e, i) => { const n = cget(e, 'Name'); if (n && n.v === 'minecraft:jigsaw') jigsawStates.add(i); });
  const specJ = new Map(Object.entries(spec.pieces[name].jigsaws || {}).map(([label, j]) => [j.at.join(','), { label, j }]));
  for (const b of blocks.v) {
    const st = cget(b, 'state');
    if (!st || !jigsawStates.has(st.v)) continue;
    const at = cget(b, 'pos').v.map(n => n.v).join(',');
    const pool = cget(cget(b, 'nbt'), 'pool');
    const m = specJ.get(at);
    if (!m) { problems.push(`${name}: the jigsaw at ${at} is not in the spec, so its pool can't be set per level; add it to the spec`); continue; }
    if (m.j.pool === undefined) continue;
    const want = poolFor(m.j.pool, lv);
    if (!want) { problems.push(`${name} jigsaw ${m.label}: no pool for level ${lv}`); continue; }
    if (!pool || pool.t !== T.STRING) { problems.push(`${name} jigsaw ${m.label}: no pool field`); continue; }
    pool.v = fullId(spec, want);
  }
  return { buf: writeNbtTyped(doc), problems };
}

// Every placeable instance: a piece, or one copy per level. { id, piece, level, pools, buf (raw NBT), jigsaws }.
// Jigsaws are read from the piece files (the author's builds), not the spec: the files are what the game uses.
// `read` gives a piece's file contents (tests pass pieces made in memory).
function instancesOf(spec, read = name => fs.readFileSync(piecePath(spec, name))) {
  const out = []; const problems = [];
  for (const [name, piece] of Object.entries(spec.pieces)) {
    let src;
    try { src = read(name); } catch (e) { problems.push(e.code === 'ENOENT' ? `${name}: no piece file (run layout)` : `${name}: piece file unreadable (${e.message})`); continue; }
    for (const lv of piece.levels && piece.levels.length ? piece.levels : [undefined]) {
      let buf = rawNbt(src);
      if (lv !== undefined) { const r = levelCopy(spec, name, lv, src); buf = r.buf; problems.push(...r.problems); }
      const pools = (piece.pools || []).map(pl => poolFor(pl, lv));
      const rp = readPiece(buf);
      out.push({ id: lv === undefined ? name : levelName(name, lv), piece: name, level: lv, pools, buf, size: rp.size, jigsaws: rp.jigsaws });
    }
  }
  return { instances: out, problems };
}

// A jigsaw can join a partner whose front is opposite after some rotation: up takes down, down takes up, and any
// horizontal facing takes any horizontal one (the game tries all four rotations).
function canJoin(a, b) {
  if (a === 'up') return b === 'down';
  if (a === 'down') return b === 'up';
  return b !== 'up' && b !== 'down';
}

// Turning about the vertical axis, clockwise seen from above (north -> east): (x, z) -> (-z, x).
const turn = (p, r) => { let [x, y, z] = p; for (let i = 0; i < r; i++) [x, z] = [-z, x]; return [x, y, z]; };
const turnFacing = (f, r) => {
  if (f === 'up' || f === 'down') return f;
  const v = turn(DIRS[f], r);
  return Object.keys(DIRS).find(k => DIRS[k].every((d, i) => d === v[i]));
};
// A child joined at a cell inside its parent's box must fit wholly inside that box (vanilla's and YUNG's rule),
// under some rotation that turns its jigsaw to face the parent's. Returns true if any rotation fits.
function fitsInside(parentSize, pj, childSize, cj) {
  const cell = add(pj.at, DIRS[pj.facing]);
  if (!cell.every((v, i) => v >= 0 && v < parentSize[i])) return true; // an outward join: no containment rule
  for (let r = 0; r < 4; r++) {
    if (pj.facing !== 'up' && pj.facing !== 'down' && turnFacing(cj.facing, r) !== OPPOSITE[pj.facing]) continue;
    const a = turn([0, 0, 0], r); const b = turn(sub(childSize, [1, 1, 1]), r);
    const t = sub(cell, turn(cj.at, r));
    const lo = [0, 1, 2].map(i => Math.min(a[i], b[i]) + t[i]); const hi = [0, 1, 2].map(i => Math.max(a[i], b[i]) + t[i]);
    if (lo.every(v => v >= 0) && hi.every((v, i) => v < parentSize[i])) return true;
  }
  return false;
}

// The math: pools, partners, fit, reachability and depth. Returns { pools: Map(short -> [instance]),
// depth: Map(id -> n), problems, notes }. Notes are joins the game skips by itself (a piece that never fits
// inside one parent's box but serves others), so they don't stop wire.
function checkWiring(spec, instances) {
  const problems = []; const notes = [];
  const w = spec.wiring;
  const pools = new Map();
  for (const inst of instances) for (const pl of inst.pools) {
    if (!pl) { problems.push(`${inst.id}: a pool entry has no value for level ${inst.level}`); continue; }
    if (!pools.has(pl)) pools.set(pl, []);
    pools.get(pl).push(inst);
  }
  const byId = new Map([...pools.keys()].map(k => [fullId(spec, k), k]));
  const used = new Set([w.start_pool]);
  for (const inst of instances) for (const j of inst.jigsaws) {
    if (j.pool === 'minecraft:empty') continue;
    const where = `${inst.id} jigsaw at ${j.at.join(',')} (${j.facing})`;
    const short = byId.get(j.pool);
    if (!short) { problems.push(`${where}: pool ${j.pool} has no pieces`); continue; }
    used.add(short);
    if (j.target === 'minecraft:empty') { problems.push(`${where}: has pool ${short} but no target, so nothing can join it`); continue; }
    const fits = pools.get(short).filter(e => e.jigsaws.some(k => k.name === j.target && canJoin(j.facing, k.facing)));
    if (!fits.length) { problems.push(`${where}: no piece in pool ${short} has a jigsaw named ${j.target} that can face it`); continue; }
    for (const e of pools.get(short)) if (!fits.includes(e)) problems.push(`${e.id} is in pool ${short} but can never join ${where}: no jigsaw named ${j.target} facing ${j.facing === 'up' ? 'down' : j.facing === 'down' ? 'up' : 'sideways'}`);
    const room = fits.filter(e => e.jigsaws.some(k => k.name === j.target && canJoin(j.facing, k.facing) && fitsInside(inst.size, j, e.size, k)));
    if (!room.length) problems.push(`${where}: joins inside its own box, and no piece in pool ${short} fits there`);
    else for (const e of fits) if (!room.includes(e)) notes.push(`${e.id} never fits inside ${inst.id}'s box at ${j.at.join(',')}; the game picks another piece of ${short} there`);
  }
  if (!pools.has(w.start_pool)) problems.push(`start pool ${w.start_pool} has no pieces`);
  for (const k of pools.keys()) if (!used.has(k)) problems.push(`pool ${k} is never used by any jigsaw`);
  // Depth: fewest joins from the start pool to each instance; it must be within the structure's size.
  const depth = new Map();
  let frontier = (pools.get(w.start_pool) || []).map(i => i.id);
  frontier.forEach(id => depth.set(id, 0));
  const inst = new Map(instances.map(i => [i.id, i]));
  for (let d = 1; frontier.length; d++) {
    const next = [];
    for (const id of frontier) for (const j of inst.get(id).jigsaws) {
      const short = byId.get(j.pool);
      if (!short || j.target === 'minecraft:empty') continue;
      for (const e of pools.get(short)) if (!depth.has(e.id) && e.jigsaws.some(k => k.name === j.target && canJoin(j.facing, k.facing))) { depth.set(e.id, d); next.push(e.id); }
    }
    frontier = next;
  }
  for (const i of instances) {
    if (!depth.has(i.id)) problems.push(`${i.id} can't be reached from the start pool`);
    else if (depth.get(i.id) > w.size) problems.push(`${i.id} needs ${depth.get(i.id)} joins from the start, more than size ${w.size}`);
  }
  return { pools, depth, problems, notes };
}

// The files wiring writes: { relPath: Buffer|string } (piece copies as raw NBT, compared uncompressed).
function wiringOutputs(spec, instances, pools) {
  const w = spec.wiring;
  const eng = ENGINES[w.engine];
  const out = {};
  const rel = f => path.relative(REPO, f).split(path.sep).join('/');
  for (const i of instances) if (i.level !== undefined) out[rel(piecePath(spec, i.id))] = i.buf;
  for (const [short, members] of [...pools.entries()].sort((a, b) => a[0].localeCompare(b[0]))) {
    const elements = members.map(i => {
      const piece = spec.pieces[i.piece];
      return {
        element: { element_type: eng.element, location: pieceId(spec, i.id), processors: w.processors || 'minecraft:empty', projection: piece.projection || 'rigid' },
        weight: piece.weight || 1,
      };
    });
    out[rel(path.join(poolDir(spec), ...short.split('/')) + '.json')] = JSON.stringify({ _about: `Generated by tools/structure-dev.js wire from structures/${spec.structure}/spec.json. Do not edit.`, elements, fallback: 'minecraft:empty' }, null, 2) + '\n';
  }
  const structure = {
    _about: `Generated by tools/structure-dev.js wire from structures/${spec.structure}/spec.json. Do not edit. No structure set: it generates only through /place structure until one is added.`,
    type: w.engine,
    biomes: w.biomes,
    step: w.step || 'surface_structures',
    spawn_overrides: {},
    terrain_adaptation: w.terrain_adaptation || 'none',
    start_pool: fullId(spec, w.start_pool),
    size: w.size,
    start_height: { absolute: w.start_height },
    max_distance_from_center: w.max_distance_from_center,
    use_expansion_hack: false,
  };
  if (w.project_start_to_heightmap) structure.project_start_to_heightmap = w.project_start_to_heightmap;
  out[rel(structurePath(spec))] = JSON.stringify(structure, null, 2) + '\n';
  return out;
}

// Files in the wiring's own folders that it no longer writes (a renamed pool or piece): reported, never deleted.
function staleWiring(spec, outputs) {
  const stale = [];
  const walk = dir => { if (!fs.existsSync(dir)) return; for (const e of fs.readdirSync(dir, { withFileTypes: true })) { const f = path.join(dir, e.name); if (e.isDirectory()) walk(f); else { const r = path.relative(REPO, f).split(path.sep).join('/'); if (!(r in outputs)) stale.push(r); } } };
  walk(poolDir(spec));
  walk(path.join(pieceDir(spec), 'levels'));
  return stale;
}

// Differences between two content keys, for telling the author what changed: "+x,y,z=block" / "-x,y,z=block".
function keyDiff(a, b, limit = 6) {
  const A = new Set(a.split('\n').slice(1)); const B = new Set(b.split('\n').slice(1));
  const d = [...[...A].filter(x => !B.has(x)).map(x => '-' + x), ...[...B].filter(x => !A.has(x)).map(x => '+' + x)];
  return d.length > limit ? d.slice(0, limit).concat(`... ${d.length - limit} more`) : d;
}

// ---------- commands ----------

function cmdLayout(spec, opts) {
  const problems = validateSpec(spec);
  const plan = computePlan(spec);
  problems.push(...plan.problems);
  if (problems.length) throw new DevError('spec problems:\n  ' + problems.join('\n  '));
  const dir = devDir(spec);
  fs.mkdirSync(dir, { recursive: true });
  const texts = functionTexts(spec, plan);
  for (const [f, text] of Object.entries(texts)) fs.writeFileSync(path.join(dir, f), text);
  const manifest = readManifest(spec);
  const written = []; const kept = [];
  for (const name of Object.keys(spec.pieces)) {
    const file = piecePath(spec, name);
    const m = manifest.pieces[name];
    const authors = m && m.source === 'author';
    if (fs.existsSync(file) && (!opts.force || authors)) { kept.push(name + (authors ? ' (author)' : '')); continue; }
    fs.mkdirSync(path.dirname(file), { recursive: true });
    fs.writeFileSync(file, placeholderNbt(spec, name));
    manifest.pieces[name] = { source: 'placeholder', size: spec.pieces[name].size };
    written.push(name);
  }
  manifest.structure = spec.structure;
  writeManifest(spec, manifest);
  console.log(`layout: ${plan.boxes.length} boxes, ${plan.links.length} links; functions in ${path.relative(REPO, dir)}`);
  if (written.length) console.log('placeholders written: ' + written.join(', '));
  if (kept.length) console.log('pieces kept: ' + kept.join(', '));
  return 0;
}

function writeManifest(spec, manifest) {
  const sorted = {};
  for (const k of Object.keys(manifest.pieces).sort()) sorted[k] = manifest.pieces[k];
  const out = { _about: 'Written by tools/structure-dev.js: where each piece in the pack came from (placeholder or the author\'s export).', structure: manifest.structure, pieces: sorted };
  fs.writeFileSync(manifestPath(spec), JSON.stringify(out, null, 2) + '\n');
}

function cmdCheck(spec) {
  const problems = validateSpec(spec);
  const plan = computePlan(spec);
  problems.push(...plan.problems);
  if (!problems.length) {
    const texts = functionTexts(spec, plan);
    for (const [f, text] of Object.entries(texts)) {
      const file = path.join(devDir(spec), f);
      let cur = null;
      try { cur = fs.readFileSync(file, 'utf8'); } catch (e) { /* missing */ }
      if (cur !== text) problems.push(`${path.relative(REPO, file)} is ${cur === null ? 'missing' : 'out of date'}: run layout`);
    }
    for (const name of Object.keys(spec.pieces)) if (!fs.existsSync(piecePath(spec, name))) problems.push(`piece file missing for ${name}: run layout`);
  }
  if (!problems.length && spec.wiring) problems.push(...wire(spec, { check: true }).problems);
  if (problems.length) { console.log('check: ' + problems.length + ' problem(s)\n  ' + problems.join('\n  ')); return 1; }
  console.log(`check: OK (${Object.keys(spec.pieces).length} pieces, ${plan.links.length} links${spec.wiring ? ', wiring current' : ''})`);
  return 0;
}

// Builds the wiring and either writes it or (check) compares it with the files. Writes nothing when the math
// finds a problem. Returns { problems, written, instances, depth }.
function wire(spec, opts) {
  const problems = [...validateSpec(spec), ...validateWiring(spec)];
  if (problems.length) return { problems };
  const { instances, problems: ip } = instancesOf(spec);
  problems.push(...ip);
  if (problems.length) return { problems };
  const { pools, depth, problems: wp, notes } = checkWiring(spec, instances);
  problems.push(...wp);
  if (problems.length) return { problems };
  const outputs = wiringOutputs(spec, instances, pools);
  const written = [];
  for (const [r, content] of Object.entries(outputs)) {
    const file = path.join(REPO, r);
    const isNbt = r.endsWith('.nbt');
    let cur = null;
    try { cur = fs.readFileSync(file); } catch (e) { /* missing */ }
    const same = cur !== null && (isNbt ? rawNbt(cur).equals(content) : cur.toString('utf8') === content);
    if (same) continue;
    if (opts.check) { problems.push(`${r} is ${cur === null ? 'missing' : 'out of date'}: run wire`); continue; }
    fs.mkdirSync(path.dirname(file), { recursive: true });
    fs.writeFileSync(file, isNbt ? zlib.gzipSync(content) : content);
    written.push(r);
  }
  for (const s of staleWiring(spec, outputs)) problems.push(`${s} is no longer generated: move it to the Recycle Bin with tools/recycle.ps1`);
  return { problems, written, instances, depth, pools, notes };
}

function cmdWire(spec, opts) {
  const r = wire(spec, opts);
  if (r.problems.length && !r.instances) { console.log('wire: ' + r.problems.length + ' problem(s), nothing written\n  ' + r.problems.join('\n  ')); return 1; }
  const deepest = Math.max(...r.depth.values());
  console.log(`wire: ${r.instances.length} placeable pieces in ${r.pools.size} pools, deepest ${deepest} joins of size ${spec.wiring.size}`);
  if (r.notes.length) console.log('notes (the game handles these by picking other pieces):\n  ' + r.notes.join('\n  '));
  if (opts.check) console.log(r.problems.length ? '' : 'wire: outputs are current');
  else console.log(r.written.length ? 'written:\n  ' + r.written.join('\n  ') : 'nothing changed');
  if (r.problems.length) { console.log('problems:\n  ' + r.problems.join('\n  ')); return 1; }
  return 0;
}

// Saved structures live in <world>/generated/<ns>/structures/ (the 1.21.1 template manager's folder). A
// structure/ folder is read too, but a piece in structures/ wins, and having both is reported.
function savedPieces(spec, worldDir, warn) {
  const found = new Map();
  const seenIn = new Map();
  for (const folder of ['structure', 'structures']) {
    const base = path.join(worldDir, 'generated', spec.namespace, folder, spec.structure);
    if (!fs.existsSync(base)) continue;
    const walk = dir => {
      for (const e of fs.readdirSync(dir, { withFileTypes: true })) {
        const full = path.join(dir, e.name);
        if (e.isDirectory()) walk(full);
        else if (e.name.endsWith('.nbt')) {
          const name = path.relative(base, full).split(path.sep).join('/').replace(/\.nbt$/, '');
          if (seenIn.has(name) && warn) warn(`${name} is saved in both structure/ and structures/; using structures/`);
          seenIn.set(name, folder);
          found.set(name, full);
        }
      }
    };
    walk(base);
  }
  return found;
}

function cmdExport(spec, opts) {
  if (!opts.world) throw new DevError('export needs --world "<save folder name>"');
  const worldDir = path.join(REPO, 'minecraft', 'saves', opts.world);
  if (!fs.existsSync(worldDir)) throw new DevError('no such world: ' + path.relative(REPO, worldDir));
  const lines = [];
  const saved = savedPieces(spec, worldDir, msg => lines.push('  warning: ' + msg));
  if (!saved.size) throw new DevError(`no saved pieces under ${path.relative(REPO, worldDir)}/generated/${spec.namespace}/structures/${spec.structure}/ (run /structuredev save ${spec.structure} in the world first)`);
  const manifest = readManifest(spec);
  let bad = 0;
  for (const [name, file] of [...saved.entries()].sort()) {
    if (!spec.pieces[name]) { lines.push(`  ${name}: not in the spec, skipped`); bad++; continue; }
    const buf = fs.readFileSync(file);
    let piece;
    try { piece = readPiece(buf); } catch (e) { lines.push(`  ${name}: unreadable (${e.message})`); bad++; continue; }
    // /structuredev save saves every box, so a box the author never touched comes back as its placeholder.
    const savedKey = contentKey(buf); const placeholderKey = contentKey(placeholderNbt(spec, name));
    if (savedKey === placeholderKey) { lines.push(`  ${name}: unchanged placeholder, skipped`); continue; }
    // What changed from the placeholder, so a change the game made itself (a block that couldn't stand where the
    // placeholder put it) shows up as plainly as the author's.
    const changed = keyDiff(placeholderKey, savedKey);
    const diffs = comparePiece(spec, name, piece);
    if (diffs.length && !opts.accept) {
      bad++;
      lines.push(`  ${name}: NOT copied, differs from the spec (update the spec, or rerun with --accept):\n    ` + diffs.join('\n    '));
      continue;
    }
    const dest = piecePath(spec, name);
    fs.mkdirSync(path.dirname(dest), { recursive: true });
    fs.writeFileSync(dest, buf);
    manifest.pieces[name] = { source: 'author', size: piece.size, jigsaws: piece.jigsaws.length, blocks: piece.blockCount, exported: new Date().toISOString().replace(/\.\d+Z$/, 'Z') };
    if (diffs.length) lines.push(`  ${name}: copied with --accept, differs from the spec:\n    ` + diffs.join('\n    '));
    else lines.push(`  ${name}: copied, matches the spec (${piece.blockCount} blocks, ${piece.jigsaws.length} jigsaws)`);
    lines.push(`    changed from the placeholder: ${changed.join(' ')}`);
  }
  const notSaved = Object.keys(spec.pieces).filter(n => !saved.has(n));
  manifest.structure = spec.structure;
  writeManifest(spec, manifest);
  console.log(`export from ${opts.world}: ${saved.size} saved piece(s)`);
  console.log(lines.join('\n'));
  if (notSaved.length) console.log('not saved in this world (left as they are): ' + notSaved.join(', '));
  return bad ? 1 : 0;
}

function main(argv) {
  const [cmd, specPath, ...rest] = argv;
  const opts = { force: rest.includes('--force-placeholders'), accept: rest.includes('--accept') };
  const wi = rest.indexOf('--world');
  if (wi >= 0) opts.world = rest[wi + 1];
  opts.check = rest.includes('--check');
  if (!cmd || !specPath || !['layout', 'check', 'export', 'wire'].includes(cmd)) {
    console.error('usage: node tools/structure-dev.js layout|check|export|wire <spec.json> [--force-placeholders] [--world "<save>"] [--accept] [--check]');
    return 2;
  }
  const spec = loadSpec(specPath);
  if (cmd === 'layout') return cmdLayout(spec, opts);
  if (cmd === 'check') return cmdCheck(spec);
  if (cmd === 'wire') return cmdWire(spec, opts);
  return cmdExport(spec, opts);
}

if (require.main === module) {
  try { process.exitCode = main(process.argv.slice(2)); } catch (e) {
    if (e instanceof DevError) { console.error('structure-dev: ' + e.message); process.exitCode = 1; } else throw e;
  }
}

module.exports = { readNbtTyped, writeNbtTyped, cget, rawNbt, validateWiring, levelCopy, instancesOf, canJoin, fitsInside, checkWiring, wiringOutputs, wire, cmdWire, keyDiff, poolDir, structurePath, readNbt, writeNbt, byte, orientationOf, facingOfOrientation, loadSpec, validateSpec, computePlan, jigsawsOf, functionTexts, placeholderNbt, readPiece, comparePiece, contentKey, parseState, cmdLayout, cmdExport, piecePath, manifestPath, DevError, DIRS, OPPOSITE, REPO };
