// Draws a grid of blocks without the game: one ray for each pixel, with the game's own models and textures, its light at midnight
// and its shading. It is close enough to judge a building by; what only a shader does is not in it.
'use strict';
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');
const { LOW, WIDE, FLOOR, HIGH, parse, hash } = require('./grid.js');

// ---- pictures

/** Any PNG of the game's: palettes, greys and few bits too. */
function readPng(file) {
  const b = fs.readFileSync(file);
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
        const v = line[x * bits >> 3] >> 8 - bits - (x * bits & 7) & (1 << bits) - 1;
        if (type === 3) px.set([palette[v * 3], palette[v * 3 + 1], palette[v * 3 + 2], clear && v < clear.length ? clear[v] : 255], o);
        else px.set([v * 255 / ((1 << bits) - 1), v * 255 / ((1 << bits) - 1), v * 255 / ((1 << bits) - 1), clear && clear.readUInt16BE(0) === v ? 0 : 255], o);
      } else if (type === 3) px.set([palette[line[x] * 3], palette[line[x] * 3 + 1], palette[line[x] * 3 + 2], clear && line[x] < clear.length ? clear[line[x]] : 255], o);
      else if (type === 0) px.set([line[x], line[x], line[x], clear && clear.readUInt16BE(0) === line[x] ? 0 : 255], o);
      else if (type === 4) px.set([line[x * 2], line[x * 2], line[x * 2], line[x * 2 + 1]], o);
      else if (type === 2) px.set([line[x * 3], line[x * 3 + 1], line[x * 3 + 2], 255], o);
      else px.set(line.subarray(x * 4, x * 4 + 4), o);
    }
    last = line;
  }
  return { w, h, px };
}

// ---- the game's models

const SIDE = { down: 0, up: 1, north: 2, south: 3, west: 4, east: 5 };
const NORMAL = [[0, -1, 0], [0, 1, 0], [0, 0, -1], [0, 0, 1], [-1, 0, 0], [1, 0, 0]];
const SHADE = [0.5, 1, 0.8, 0.8, 0.6, 0.6];
/** The colours of the castle's biome, a frozen sea: grass, leaves and water take theirs from it. */
const TINT = (id) => /cherry|azalea/.test(id) ? [255, 255, 255] : /spruce_leaves/.test(id) ? [0x61, 0x99, 0x61] : id === 'lily_pad' ? [0x20, 0x80, 0x30] : /leaves|vine/.test(id) ? [0x60, 0xA1, 0x7B] : /grass|fern/.test(id) ? [0x80, 0xB4, 0x97] : [255, 255, 255];
const WATER_TINT = [0x39, 0x38, 0xC9];

class Models {
  /** `assets` is the folder `assets/minecraft` out of the game's own resources. */
  constructor(assets) {
    this.assets = assets;
    this.pictures = new Map();
    this.models = new Map();
  }

  picture(name) {
    const n = name.replace('minecraft:', '');
    if (!this.pictures.has(n)) this.pictures.set(n, readPng(path.join(this.assets, 'textures', n + '.png')));
    return this.pictures.get(n);
  }

  json(kind, name) {
    return JSON.parse(fs.readFileSync(path.join(this.assets, kind, name.replace('minecraft:', '') + '.json'), 'utf8'));
  }

  /** A model with all it takes from its parents. */
  model(name) {
    if (!this.models.has(name)) {
      const m = this.json('models', name), up = m.parent && !m.parent.startsWith('builtin') ? this.model(m.parent) : {};
      this.models.set(name, { textures: { ...up.textures, ...m.textures }, elements: m.elements || up.elements });
    }
    return this.models.get(name);
  }

  /** The boxes a block is drawn as, each with the turn of its model. */
  block(name) {
    const { id, p } = parse(name), state = this.json('blockstates', id), chosen = [];
    const first = (v) => Array.isArray(v) ? v[0] : v;
    if (state.variants) {
      const key = Object.keys(state.variants).find((k) => k === '' || k.split(',').every((c) => {
        const [a, b] = c.split('=');
        return p[a] === undefined || p[a] === b;
      }));
      if (key === undefined) throw new Error('no such state: ' + name);
      chosen.push(first(state.variants[key]));
    } else {
      const fits = (w) => w.OR ? w.OR.some(fits) : w.AND ? w.AND.every(fits) : Object.entries(w).every(([a, b]) => String(b).split('|').includes(p[a] ?? 'false'));
      for (const part of state.multipart) if (!part.when || fits(part.when)) chosen.push(first(part.apply));
    }
    const boxes = [];
    for (const c of chosen) {
      const m = this.model(c.model), look = (t) => {
        let n = t;
        while (n.startsWith('#')) n = m.textures[n.slice(1)];
        return this.picture(n);
      };
      for (const e of m.elements || []) {
        const faces = new Array(6).fill(null);
        for (const [side, f] of Object.entries(e.faces)) faces[SIDE[side]] = { pic: look(f.texture), uv: f.uv, turn: f.rotation || 0, tint: f.tintindex !== undefined };
        boxes.push({ from: e.from.map((v) => v / 16), to: e.to.map((v) => v / 16), faces, own: e.rotation, x: c.x || 0, y: c.y || 0, shade: e.shade !== false });
      }
    }
    return boxes;
  }
}

/** Turns a point about the middle of an axis, by the game's sign. */
function turn(v, axis, degrees, about) {
  if (!degrees) return v;
  const r = degrees * Math.PI / 180, c = Math.cos(r), s = Math.sin(r), a = v[0] - about[0], b = v[1] - about[1], d = v[2] - about[2];
  if (axis === 'x') return [v[0], about[1] + b * c - d * s, about[2] + b * s + d * c];
  if (axis === 'y') return [about[0] + a * c + d * s, v[1], about[2] - a * s + d * c];
  return [about[0] + a * c - b * s, about[1] + a * s + b * c, v[2]];
}
const HALF = [0.5, 0.5, 0.5], ZERO = [0, 0, 0];

// ---- light

/** The game's light map at midnight, for its brightness slider in the middle: the light of the sky and of blocks to a colour. */
function lightMap(gamma) {
  const map = new Float32Array(256 * 3), bright = (i) => i / 15 / (4 - 3 * i / 15), dark = 0.2, day = dark * 0.95 + 0.05;
  for (let s = 0; s < 16; s++) {
    for (let b = 0; b < 16; b++) {
      const k = bright(s) * day, l = bright(b) * 1.5, own = [l, l * ((l * 0.6 + 0.4) * 0.6 + 0.4), l * (l * l * 0.6 + 0.4)], sky = [dark, dark, 1].map((c) => (c + (1 - c) * 0.35) * k);
      for (let i = 0; i < 3; i++) {
        let v = own[i] + sky[i];
        v = Math.min(1, v + (0.75 - v) * 0.04);
        v += (1 - (1 - v) ** 4 - v) * gamma;
        v += (0.75 - v) * 0.04;
        map[(s * 16 + b) * 3 + i] = Math.min(1, Math.max(0, v));
      }
    }
  }
  return map;
}

// ---- the picture

/**
 * @param view { x, y, z, yaw, pitch, fov } in the game's degrees, `fov` upright, pitch below 0 looking up
 * @param air  { colour(up) of the sky by the ray's height, fog: { from, to, colour } }
 */
function draw(grid, lit, models, view, wide, high, air, gamma = 0.5) {
  const cells = grid.cells, layer = WIDE * WIDE, map = lightMap(gamma), out = new Uint8Array(wide * high * 4), hits = new Uint8Array(wide * high);
  const kinds = grid.names.map((name) => {
    const { id } = parse(name);
    if (id === 'air' || id === 'light') return { how: 0 };
    if (id === 'water') return { how: 3, pic: models.picture('block/water_still') };
    const boxes = models.block(name), b = boxes[0];
    const whole = boxes.length === 1 && !b.own && !b.x && !b.y && b.from.every((v) => v === 0) && b.to.every((v) => v === 1);
    const solid = whole && b.faces.every((f) => f && f.pic.px.every((v, i) => (i & 3) !== 3 || v === 255));
    return { how: solid ? 1 : 2, boxes, glass: /glass$/.test(id), tint: TINT(id) };
  });
  const solid = Uint8Array.from(kinds, (k) => k.how === 1 ? 1 : 0), how = Uint8Array.from(kinds, (k) => k.how);
  const at = (x, y, z) => (y * WIDE + z) * WIDE + x, free = (x, y, z) => x >= 0 && y >= 0 && z >= 0 && x < WIDE && z < WIDE && y < HIGH;
  const c = [0, 0, 0], texel = [0, 0, 0, 0], light = [0, 0, 0];

  const read = (f, box, side, p) => {
    // where on the picture: the game derives it from the box unless the model says so
    const [x, y, z] = p.map((v) => v * 16), [a, b, d] = box.from.map((v) => v * 16), [e, g, h] = box.to.map((v) => v * 16);
    let u, v;
    if (f.uv) {
      const s = side < 2 ? (x - a) / (e - a || 1) : side === 2 ? (e - x) / (e - a || 1) : side === 3 ? (x - a) / (e - a || 1) : side === 4 ? (z - d) / (h - d || 1) : (h - z) / (h - d || 1);
      const t = side === 1 ? (z - d) / (h - d || 1) : side === 0 ? (h - z) / (h - d || 1) : (g - y) / (g - b || 1);
      const [m, n] = f.turn === 90 ? [t, 1 - s] : f.turn === 180 ? [1 - s, 1 - t] : f.turn === 270 ? [1 - t, s] : [s, t];
      u = f.uv[0] + (f.uv[2] - f.uv[0]) * m;
      v = f.uv[1] + (f.uv[3] - f.uv[1]) * n;
    } else {
      u = side < 2 || side === 3 ? x : side === 2 ? 16 - x : side === 4 ? z : 16 - z;
      v = side === 1 ? z : side === 0 ? 16 - z : 16 - y;
    }
    const size = f.pic.w, i = Math.min(size - 1, Math.max(0, Math.floor(u / 16 * size))), j = Math.min(size - 1, Math.max(0, Math.floor(v / 16 * size))), o = (j * size + i) * 4;
    for (let q = 0; q < 4; q++) texel[q] = f.pic.px[o + q];
  };
  const shine = (x, y, z) => free(x, y, z) ? lit.sky[at(x, y, z)] * 16 + Math.max(lit.block[at(x, y, z)], 0) : 240;

  /** The light on a side of a whole block: soft between its corners, and darker in nooks, as the game does it. */
  const soft = (x, y, z, s, fx, fy, fz) => {
    const n = NORMAL[s], X = x + n[0], Y = y + n[1], Z = z + n[2];
    const [ux, uy, uz, vx, vy, vz, u, v] = s < 2 ? [1, 0, 0, 0, 0, 1, fx, fz] : s < 4 ? [1, 0, 0, 0, 1, 0, fx, fy] : [0, 0, 1, 0, 1, 0, fz, fy];
    let r = 0, g = 0, b = 0;
    for (let i = 0; i < 4; i++) {
      const a = i & 1 ? 1 : -1, d = i & 2 ? 1 : -1, w = (i & 1 ? u : 1 - u) * (i & 2 ? v : 1 - v);
      let sky = 0, block = 0, many = 0, open = 0;
      let shutA = false, shutB = false;
      for (let q = 0; q < 4; q++) {
        const e = q & 1 ? a : 0, f = q & 2 ? d : 0, X2 = X + ux * e + vx * f, Y2 = Y + uy * e + vy * f, Z2 = Z + uz * e + vz * f;
        if (!free(X2, Y2, Z2)) {
          sky += 15;
          many++;
          open++;
          continue;
        }
        const k = at(X2, Y2, Z2), full = solid[cells[k]];
        if (q === 1) shutA = full;
        if (q === 2) shutB = full;
        if (full || q === 3 && shutA && shutB) continue;
        open++;
        sky += lit.sky[k];
        block += lit.block[k];
        many++;
      }
      if (!many) continue;
      const m = (Math.round(sky / many) * 16 + Math.round(block / many)) * 3, ao = 0.2 + 0.8 * open / 4;
      r += w * map[m] * ao;
      g += w * map[m + 1] * ao;
      b += w * map[m + 2] * ao;
    }
    light[0] = r;
    light[1] = g;
    light[2] = b;
  };

  const yaw = view.yaw * Math.PI / 180, pitch = view.pitch * Math.PI / 180, f = [-Math.sin(yaw) * Math.cos(pitch), -Math.sin(pitch), Math.cos(yaw) * Math.cos(pitch)];
  const right = [-Math.cos(yaw), 0, -Math.sin(yaw)], up = [right[1] * f[2] - right[2] * f[1], right[2] * f[0] - right[0] * f[2], right[0] * f[1] - right[1] * f[0]].map((v) => v);
  const tan = Math.tan(view.fov * Math.PI / 360);

  for (let py = 0; py < high; py++) {
    for (let px = 0; px < wide; px++) {
      const sx = (px + 0.5 - wide / 2) / (high / 2) * tan, sy = (high / 2 - py - 0.5) / (high / 2) * tan;
      let dx = f[0] + right[0] * sx + up[0] * sy, dy = f[1] + right[1] * sx + up[1] * sy, dz = f[2] + right[2] * sx + up[2] * sy;
      const len = Math.hypot(dx, dy, dz);
      dx /= len;
      dy /= len;
      dz /= len;
      const ox = view.x - LOW, oy = view.y - FLOOR, oz = view.z - LOW;
      let x = Math.floor(ox), y = Math.floor(oy), z = Math.floor(oz), t = 0, side = -1, before = 0, left = 1, wet = false;
      c[0] = c[1] = c[2] = 0;
      const stepX = dx > 0 ? 1 : -1, stepY = dy > 0 ? 1 : -1, stepZ = dz > 0 ? 1 : -1, ix = Math.abs(1 / dx), iy = Math.abs(1 / dy), iz = Math.abs(1 / dz);
      let tx = (dx > 0 ? x + 1 - ox : ox - x) * ix, ty = (dy > 0 ? y + 1 - oy : oy - y) * iy, tz = (dz > 0 ? z + 1 - oz : oz - z) * iz;
      const add = (r, g, b, a, dist, whole) => {
        const k = air.fog ? Math.min(1, Math.max(0, (dist - air.fog.from) / (air.fog.to - air.fog.from))) * (air.fog.most ?? 1) : 0, q = air.fog ? air.fog.colour : c;
        c[0] += left * a * (r + (q[0] - r) * k);
        c[1] += left * a * (g + (q[1] - g) * k);
        c[2] += left * a * (b + (q[2] - b) * k);
        left *= 1 - a;
        if (whole) hits[py * wide + px] = 1;
      };
      for (let go = 0; go < 1400 && left > 0.02; go++) {
        if (x < 0 && stepX < 0 || x >= WIDE && stepX > 0 || y < 0 && stepY < 0 || y >= HIGH && stepY > 0 || z < 0 && stepZ < 0 || z >= WIDE && stepZ > 0) break;
        if (free(x, y, z)) {
          const n = cells[at(x, y, z)], kind = how[n];
          if (kind === 1 && side >= 0) {
            const hx = ox + dx * t - x, hy = oy + dy * t - y, hz = oz + dz * t - z, box = kinds[n].boxes[0], face = box.faces[side];
            read(face, box, side, [hx, hy, hz]);
            soft(x, y, z, side, hx, hy, hz);
            const tint = face.tint ? kinds[n].tint : null, sh = SHADE[side];
            add(texel[0] * light[0] * sh * (tint ? tint[0] / 255 : 1), texel[1] * light[1] * sh * (tint ? tint[1] / 255 : 1), texel[2] * light[2] * sh * (tint ? tint[2] / 255 : 1), 1, t, true);
            break;
          }
          if (kind === 3 && !wet) {
            const top = 0.888, t2 = dy < 0 ? (oy - y - top) / -dy : t;
            if (t2 <= Math.min(tx, ty, tz)) {
              wet = true;
              const pic = kinds[n].pic, i = Math.floor(((ox + dx * t2) % 1) * 16) & 15, j = Math.floor(((oz + dz * t2) % 1) * 16) & 15, o = (j * pic.w + i) * 4, m = shine(x, y + 1, z) * 3;
              // the game draws water with the picture's own thinness
              add(pic.px[o] * WATER_TINT[0] / 255 * map[m], pic.px[o + 1] * WATER_TINT[1] / 255 * map[m + 1], pic.px[o + 2] * WATER_TINT[2] / 255 * map[m + 2], pic.px[o + 3] / 255, t2, true);
            }
          } else if (kind === 2) {
            const k = kinds[n];
            let best = Infinity, bs = 0, br = 0, bg = 0, bb = 0, ba = 0;
            for (const box of k.boxes) {
              let o = [ox - x, oy - y, oz - z], d = [dx, dy, dz];
              // the model's turn, undone on the ray: y first, then x
              if (box.y) {
                o = turn(o, 'y', box.y, HALF);
                d = turn(d, 'y', box.y, ZERO);
              }
              if (box.x) {
                o = turn(o, 'x', box.x, HALF);
                d = turn(d, 'x', box.x, ZERO);
              }
              if (box.own) {
                o = turn(o, box.own.axis, -box.own.angle, box.own.origin.map((v) => v / 16));
                d = turn(d, box.own.axis, -box.own.angle, ZERO);
              }
              let near = -Infinity, far = Infinity, s = -1;
              for (let a = 0; a < 3; a++) {
                if (Math.abs(d[a]) < 1e-9) {
                  if (o[a] < box.from[a] || o[a] > box.to[a]) near = Infinity;
                  continue;
                }
                const p = (box.from[a] - o[a]) / d[a], q = (box.to[a] - o[a]) / d[a], lo = Math.min(p, q), hi = Math.max(p, q);
                if (lo > near) {
                  near = lo;
                  s = [4, 0, 2][a] + (d[a] > 0 ? 0 : 1);
                }
                far = Math.min(far, hi);
              }
              if (near > far + 1e-7 || near < 0 || near > best + 1e-6 || !box.faces[s]) continue;
              // a side that lies on the block's own edge against the same glass is not drawn
              if (k.glass && before === n) continue;
              read(box.faces[s], box, s, [0, 1, 2].map((a) => o[a] + d[a] * near));
              if (texel[3] < 26) continue;
              let nn = NORMAL[s];
              if (box.x) nn = turn(nn, 'x', -box.x, ZERO);
              if (box.y) nn = turn(nn, 'y', -box.y, ZERO);
              const ax = Math.abs(nn[0]) > 0.7 ? nn[0] > 0 ? 5 : 4 : Math.abs(nn[1]) > 0.7 ? nn[1] > 0 ? 1 : 0 : nn[2] > 0 ? 3 : 2, tint = box.faces[s].tint ? k.tint : [255, 255, 255], sh = box.shade ? SHADE[ax] : 1;
              best = near;
              bs = ax;
              br = texel[0] * tint[0] / 255 * sh;
              bg = texel[1] * tint[1] / 255 * sh;
              bb = texel[2] * tint[2] / 255 * sh;
              ba = k.glass ? texel[3] / 255 : 1;
            }
            if (best < Infinity) {
              const a = shine(x, y, z), nn = NORMAL[bs], b = shine(x + nn[0], y + nn[1], z + nn[2]), m = (Math.max(a >> 4, b >> 4) * 16 + Math.max(a & 15, b & 15)) * 3;
              add(br * map[m], bg * map[m + 1], bb * map[m + 2], ba, best, true);
            }
          }
          before = n;
        } else before = 0;
        if (tx < ty && tx < tz) {
          t = tx;
          tx += ix;
          x += stepX;
          side = stepX > 0 ? 4 : 5;
        } else if (ty < tz) {
          t = ty;
          ty += iy;
          y += stepY;
          side = stepY > 0 ? 0 : 1;
        } else {
          t = tz;
          tz += iz;
          z += stepZ;
          side = stepZ > 0 ? 2 : 3;
        }
      }
      if (left > 0.02) {
        const s = air.colour(dy, px / wide, py / high);
        c[0] += left * s[0];
        c[1] += left * s[1];
        c[2] += left * s[2];
      }
      const o = (py * wide + px) * 4;
      out[o] = Math.min(255, c[0]);
      out[o + 1] = Math.min(255, c[1]);
      out[o + 2] = Math.min(255, c[2]);
      out[o + 3] = 255;
    }
  }
  return { px: out, hits };
}

module.exports = { Models, draw, readPng, hash };
