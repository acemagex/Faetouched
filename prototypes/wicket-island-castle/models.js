// The looks of blocks out of the game's and the mods' own files: a block's state becomes a list of flat pieces with their pictures.
// It reads the folder that `unpack.js` fills. Models that only a mod's own code can draw come out empty, and `odd` names them.
'use strict';
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');
const { parse } = require('./grid.js');

/** Any PNG of the game's: palettes, greys and few bits too. */
function readPng(file) {
  const b = Buffer.isBuffer(file) ? file : fs.readFileSync(file);
  let at = 8, w, h, depth, type, palette, clear;
  const parts = [];
  while (at < b.length) {
    const n = b.readUInt32BE(at), t = b.toString('ascii', at + 4, at + 8), d = b.subarray(at + 8, at + 8 + n);
    if (t === 'IHDR') [w, h, depth, type] = [d.readUInt32BE(0), d.readUInt32BE(4), d[8], d[9]];
    else if (t === 'PLTE') palette = d;
    else if (t === 'tRNS') clear = d;
    else if (t === 'IDAT') parts.push(d);
    at += 12 + n;
  }
  const many = { 0: 1, 2: 3, 3: 1, 4: 2, 6: 4 }[type], bits = many * depth, step = Math.max(1, bits >> 3), row = Math.ceil(w * bits / 8);
  const raw = zlib.inflateSync(Buffer.concat(parts)), px = new Uint8Array(w * h * 4);
  let last = new Uint8Array(row);
  for (let y = 0; y < h; y++) {
    const f = raw[y * (row + 1)], line = Uint8Array.from(raw.subarray(y * (row + 1) + 1, (y + 1) * (row + 1)));
    for (let i = 0; i < row; i++) {
      const a = i >= step ? line[i - step] : 0, u = last[i], c = i >= step ? last[i - step] : 0;
      if (f === 1) line[i] += a;
      else if (f === 2) line[i] += u;
      else if (f === 3) line[i] += a + u >> 1;
      else if (f === 4) {
        const p = a + u - c, pa = Math.abs(p - a), pb = Math.abs(p - u), pc = Math.abs(p - c);
        line[i] += pa <= pb && pa <= pc ? a : pb <= pc ? u : c;
      }
    }
    for (let x = 0; x < w; x++) {
      const o = (y * w + x) * 4;
      if (depth < 8) {
        const v = line[x * depth >> 3] >> 8 - depth - (x * depth & 7) & (1 << depth) - 1;
        if (type === 3) px.set([palette[v * 3], palette[v * 3 + 1], palette[v * 3 + 2], clear && v < clear.length ? clear[v] : 255], o);
        else {
          const g = v * 255 / ((1 << depth) - 1);
          px.set([g, g, g, clear && clear.readUInt16BE(0) === v ? 0 : 255], o);
        }
        continue;
      }
      const q = depth >> 3, p = x * many * q;
      if (type === 3) px.set([palette[line[p] * 3], palette[line[p] * 3 + 1], palette[line[p] * 3 + 2], clear && line[p] < clear.length ? clear[line[p]] : 255], o);
      else if (many < 3) px.set([line[p], line[p], line[p], many === 2 ? line[p + q] : clear && clear.readUInt16BE(0) === line[p] ? 0 : 255], o);
      else px.set([line[p], line[p + q], line[p + 2 * q], many === 4 ? line[p + 3 * q] : 255], o);
    }
    last = line;
  }
  return { w, h, px };
}

const SIDE = { down: 0, up: 1, north: 2, south: 3, west: 4, east: 5, bottom: 0, top: 1 };
const NORMAL = [[0, -1, 0], [0, 1, 0], [0, 0, -1], [0, 0, 1], [-1, 0, 0], [1, 0, 0]];
const SHADE = [0.5, 1, 0.8, 0.8, 0.6, 0.6];

/** Turns a point about the middle of an axis, by the game's sign. */
function turn(v, axis, degrees, about) {
  if (!degrees) return v;
  const r = degrees * Math.PI / 180, c = Math.cos(r), s = Math.sin(r), a = v[0] - about[0], b = v[1] - about[1], d = v[2] - about[2];
  if (axis === 'x') return [v[0], about[1] + b * c - d * s, about[2] + b * s + d * c];
  if (axis === 'y') return [about[0] + a * c + d * s, v[1], about[2] - a * s + d * c];
  return [about[0] + a * c - b * s, about[1] + a * s + b * c, v[2]];
}

const sub = (a, b) => [a[0] - b[0], a[1] - b[1], a[2] - b[2]], dot = (a, b) => a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
const cross = (a, b) => [a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]];
const scale = (a, k) => a.map((v) => v * k), unit = (a) => scale(a, 1 / (Math.hypot(...a) || 1));

/** The corners of a box's side as the game goes round them: top left, bottom left, bottom right, top right of its picture. */
function corners(side, [a, b, c], [d, e, f]) {
  return [
    [[a, b, f], [a, b, c], [d, b, c], [d, b, f]],
    [[a, e, c], [a, e, f], [d, e, f], [d, e, c]],
    [[d, e, c], [d, b, c], [a, b, c], [a, e, c]],
    [[a, e, f], [a, b, f], [d, b, f], [d, e, f]],
    [[a, e, c], [a, b, c], [a, b, f], [a, e, f]],
    [[d, e, f], [d, b, f], [d, b, c], [d, e, c]],
  ][side];
}

/** What the game takes for the picture's part when the model doesn't say. */
function natural(side, [a, b, c], [d, e, f]) {
  return [[a, 16 - f, d, 16 - c], [a, c, d, f], [16 - d, 16 - e, 16 - a, 16 - b], [a, 16 - e, d, 16 - b], [c, 16 - e, f, 16 - b], [16 - f, 16 - e, 16 - c, 16 - b]][side];
}

/** Where on the picture a corner lies if the picture simply goes on from block to block. */
const straight = (side, [x, y, z]) => [[x, 1 - z], [x, z], [1 - x, 1 - y], [x, 1 - y], [z, 1 - y], [1 - z, 1 - y]][side].map((v) => Math.min(16, Math.max(0, v * 16)));

// colours the game gives by the biome. The castle's biome is its own choice: these are the ones of `BIOME`:
// clear water, and the cool green of snowy land on grass and leaves. It has no sounds and no music of its own
const BIOME = 'biomesoplenty:hot_springs';
const TINTS = { grass: [0x80, 0xB4, 0x97], leaves: [0x60, 0xA1, 0x7B], water: [0x43, 0xD5, 0xEE] };
function tintOf(id) {
  if (/cherry|azalea|enchanted|spirit|skyris|sakura|wisteria|magnolia|maple|jacaranda|aspen|red_|orange_|yellow_|golden|silver|lucernia|tenanea|helix|pythadendron|dragon_tree|magic|empyreal|flowering_oak|snowblossom|origin|aurora|crystal|moss_|torchberry/.test(id)) return [255, 255, 255];
  if (id === 'spruce_leaves') return [0x61, 0x99, 0x61];
  if (id === 'birch_leaves') return [0x80, 0xA7, 0x55];
  if (/lily_pad/.test(id)) return [0x20, 0x80, 0x30];
  if (/leaves|vine|hedge|ivy/.test(id)) return TINTS.leaves;
  if (/grass|fern|clover|bush|reed|cattail|sprout|petal|moss|root|hydrangea|plant|shrub/.test(id)) return TINTS.grass;
  return [255, 255, 255];
}

class Models {
  /** `assets` is the folder that holds one folder for each mod. */
  constructor(assets) {
    this.assets = assets;
    this.pictures = [];
    this.pictureNumbers = new Map();
    this.models = new Map();
    this.states = new Map();
    this.odd = new Set();
  }

  file(kind, name, end) {
    const [mod, rest] = name.includes(':') ? name.split(':') : ['minecraft', name];
    return path.join(this.assets, mod, kind, rest + end);
  }

  /** The number of a picture. One that moves counts with its first look alone. */
  picture(name) {
    let n = this.pictureNumbers.get(name);
    if (n === undefined) {
      let pic;
      try {
        pic = readPng(this.file('textures', name, '.png'));
      } catch (e) {
        this.odd.add(`${name}: no picture`);
        pic = { w: 1, h: 1, px: Uint8Array.from([255, 0, 255, 255]) };
      }
      if (pic.h > pic.w) pic = { w: pic.w, h: pic.w, px: pic.px.slice(0, pic.w * pic.w * 4) };
      n = this.pictures.length;
      this.pictures.push(pic);
      this.pictureNumbers.set(name, n);
    }
    return n;
  }

  json(kind, name) {
    return JSON.parse(fs.readFileSync(this.file(kind, name, '.json'), 'utf8').replace(/^\uFEFF/, ''));
  }

  /** A model with all it takes from its parents. */
  model(name) {
    if (!this.models.has(name)) {
      const m = this.json('models', name);
      this.models.set(name, this.whole(m, name));
    }
    return this.models.get(name);
  }

  whole(m, name) {
    const up = m.parent && !/builtin/.test(m.parent) ? this.model(m.parent) : {};
    let elements = m.elements || up.elements;
    if (m.loader === 'neoforge:composite') {
      elements = [];
      for (const c of Object.values(m.children || {})) {
        const w = this.whole(c, name);
        for (const e of w.elements || []) elements.push({ ...e, own: { ...up.textures, ...m.textures, ...w.textures } });
      }
    } else if (m.loader && !m.elements && !up.elements) this.odd.add(`${name}: ${m.loader}`);
    return { textures: { ...up.textures, ...m.textures }, elements };
  }

  state(name) {
    if (!this.states.has(name)) this.states.set(name, this.json('blockstates', name));
    return this.states.get(name);
  }

  /** The models a state is made of, each with its turn. Throws if the block has no such state. */
  chosen(full) {
    const { name, p } = parse(full), state = this.state(name), first = (v) => Array.isArray(v) ? v[0] : v, out = [];
    if (state.variants) {
      const key = Object.keys(state.variants).find((k) => k === '' || k.split(',').every((c) => {
        const [a, b] = c.trim().split('=');
        return p[a] === undefined || p[a] === b;
      }));
      if (key === undefined) throw new Error('no such state: ' + full);
      return [first(state.variants[key])];
    }
    const fits = (w) => w.OR ? w.OR.some(fits) : w.AND ? w.AND.every(fits) : Object.entries(w).every(([a, b]) => String(b).split('|').includes(p[a] ?? 'false'));
    for (const part of state.multipart) if (!part.when || fits(part.when)) out.push(first(part.apply));
    return out;
  }

  /** The properties that a block's file speaks of, with the values it names: a wrong property would pass unseen otherwise. */
  properties(name) {
    const state = this.state(name), out = {};
    const note = (a, b) => (out[a] ??= new Set()).add(b);
    for (const k of Object.keys(state.variants || {})) for (const c of k.split(',').filter(Boolean)) note(...c.trim().split('='));
    const walk = (w) => w.OR ? w.OR.forEach(walk) : w.AND ? w.AND.forEach(walk) : Object.entries(w).forEach(([a, b]) => String(b).split('|').forEach((v) => note(a, v)));
    for (const part of state.multipart || []) if (part.when) walk(part.when);
    return out;
  }

  /** The state with a sensible value for all it doesn't say: as a player would see it put down, facing them and lit. */
  usual(full) {
    const { name, p } = parse(full), likes = ['true!lit', 'true!on', 'true!has_torchberries', 'south', 'lower', 'bottom', 'straight', 'single', 'floor', 'y', 'north_south', 'base', 'up'];
    const of = this.properties(name), all = { ...p };
    for (const [k, set] of Object.entries(of)) {
      if (all[k] !== undefined) continue;
      const v = [...set], good = likes.find((l) => l.includes('!') ? l.split('!')[1] === k && v.includes('true') : v.includes(l));
      all[k] = good ? good.split('!')[0] : v.includes('false') || v.includes('true') ? 'false' : v.sort()[0];
    }
    const said = Object.entries(all).map(([k, v]) => k + '=' + v).join(',');
    return said ? `${name}[${said}]` : name;
  }

  /** The flat pieces a block is drawn as: { o, u, v: a corner and two edges, n: its normal, pic, uv: [u0, v0, along u, along v], tint, shade, side }. */
  pieces(full) {
    const { id } = parse(full), out = [], half = [0.5, 0.5, 0.5];
    for (const c of this.chosen(full)) {
      let m;
      try {
        m = this.model(c.model);
      } catch (e) {
        this.odd.add(`${full}: ${e.message.split(',')[0]}`);
        continue;
      }
      for (const e of m.elements || []) {
        const names = { ...m.textures, ...e.own };
        const look = (t) => {
          let n = t;
          for (let i = 0; typeof n === 'string' && n.startsWith('#') && i < 9; i++) n = names[n.slice(1)];
          if (n && typeof n === 'object') n = n.sprite;
          if (!n || n.startsWith('#')) {
            this.odd.add(`${full}: no picture for ${t}`);
            n = 'minecraft:block/stone';
          }
          return this.picture(n);
        };
        for (const [side, f] of Object.entries(e.faces || {})) {
          const s = SIDE[side], uv = f.uv || natural(s, e.from, e.to), q = corners(s, e.from, e.to).map((v) => scale(v, 1 / 16));
          // the corners of the picture's part, in the same order as those of the side, and turned as the model says
          const at = [[uv[0], uv[1]], [uv[0], uv[3]], [uv[2], uv[3]], [uv[2], uv[1]]], t = ((f.rotation || 0) / 90 | 0) % 4;
          const tex = [0, 1, 2, 3].map((i) => at[(i + t) % 4]);
          let pts = q, n = NORMAL[s];
          if (e.rotation) {
            const r = e.rotation, about = (r.origin || [8, 8, 8]).map((v) => v / 16);
            if (r.rescale) {
              const k = 1 / Math.cos(Math.abs(r.angle) * Math.PI / 180), ax = 'xyz'.indexOf(r.axis);
              pts = pts.map((v) => v.map((w, i) => i === ax ? w : about[i] + (w - about[i]) * k));
            }
            pts = pts.map((v) => turn(v, r.axis, r.angle, about));
          }
          if (c.x) pts = pts.map((v) => turn(v, 'x', -c.x, half));
          if (c.y) pts = pts.map((v) => turn(v, 'y', -c.y, half));
          const u = sub(pts[3], pts[0]), v = sub(pts[1], pts[0]);
          n = unit(cross(v, u));
          if (!Number.isFinite(n[0]) || Math.hypot(...u) < 1e-6 || Math.hypot(...v) < 1e-6) continue;
          const ax = [Math.abs(n[0]), Math.abs(n[1]), Math.abs(n[2])], big = ax.indexOf(Math.max(...ax)), face = [n[0] > 0 ? 5 : 4, n[1] > 0 ? 1 : 0, n[2] > 0 ? 3 : 2][big];
          // a picture that doesn't turn with its block lies as if the side had been drawn where it came to lie
          const lies = c.uvlock && (c.x || c.y) && !e.rotation ? pts.map((w) => straight(face, w)) : tex;
          out.push({
            o: pts[0], u, v, n, pic: look(f.texture), uv: lies, tint: f.tintindex !== undefined && f.tintindex >= 0, shade: e.shade === false ? 1 : SHADE[face], side: face,
            glow: f.neoforge_data?.block_light ?? e.neoforge_data?.block_light ?? 0,
          });
        }
      }
    }
    return { pieces: out, tint: tintOf(id) };
  }

  /** Whether these pieces are nothing but the six sides of a whole block, all of them opaque. */
  solid(pieces) {
    const on = new Set();
    for (const p of pieces) {
      if (Math.abs(Math.max(Math.abs(p.n[0]), Math.abs(p.n[1]), Math.abs(p.n[2])) - 1) > 1e-6) return false;
      const a = [0, 1, 2].find((i) => Math.abs(p.n[i]) > 0.5), at = p.o[a];
      if (Math.abs(at - (p.n[a] > 0 ? 1 : 0)) > 1e-4) return false;
      if (Math.abs(Math.hypot(...p.u) - 1) > 1e-4 || Math.abs(Math.hypot(...p.v) - 1) > 1e-4) return false;
      if (!this.opaque(p.pic)) continue;
      on.add(p.side);
    }
    return on.size === 6;
  }

  opaque(n) {
    const pic = this.pictures[n];
    if (pic.whole === undefined) {
      pic.whole = true;
      for (let i = 3; i < pic.px.length; i += 4) if (pic.px[i] < 250) { pic.whole = false; break; }
    }
    return pic.whole;
  }
}

module.exports = { Models, readPng, SIDE, NORMAL, SHADE, BIOME, TINTS, sub, dot, cross, unit, scale };
