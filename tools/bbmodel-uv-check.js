#!/usr/bin/env node
// Checks a Blockbench model's texture against its UV layout (B-069, from the B-054 benchmark's
// lessons: a draft's notes said "no orphan pixels" while 36 sat outside every UV island).
//   node tools/bbmodel-uv-check.js <model.bbmodel> [texture.png] [--erase]
// The texture defaults to the model's first texture path, which is absolute and points into the main
// folder: in a task worktree, pass the worktree's texture explicitly or the check reads main's copy. Reports:
//   - stray pixels: painted (alpha > 0) but outside every face's UV rectangle; these never
//     render, but they confuse whoever paints the sheet next;
//   - holes: pixels inside a face's UV rectangle that are fully transparent, which render as
//     see-through spots (fine only where a cube is meant to show through).
// --erase clears the stray pixels (alpha 0) and rewrites the PNG; holes are only reported.
// Reads 8-bit RGBA, non-interlaced PNGs (what Blockbench saves); it refuses anything else.
'use strict';
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

const args = process.argv.slice(2);
const erase = args.includes('--erase');
const [modelPath, texArg] = args.filter((a) => !a.startsWith('--'));
if (!modelPath) { console.error('usage: node tools/bbmodel-uv-check.js <model.bbmodel> [texture.png] [--erase]'); process.exit(2); }
const model = JSON.parse(fs.readFileSync(modelPath, 'utf8'));
const texPath = texArg || (model.textures && model.textures[0] && model.textures[0].path);
if (!texPath || !fs.existsSync(texPath)) { console.error(`texture not found: ${texPath}`); process.exit(2); }

// --- PNG read (8-bit RGBA, no interlace) ---
function readPng(file) {
  const b = fs.readFileSync(file);
  if (b.readUInt32BE(0) !== 0x89504e47) throw new Error('not a PNG');
  let pos = 8, w, h, depth, type, interlace; const idat = [];
  while (pos < b.length) {
    const len = b.readUInt32BE(pos), t = b.toString('ascii', pos + 4, pos + 8), d = b.subarray(pos + 8, pos + 8 + len);
    if (t === 'IHDR') { w = d.readUInt32BE(0); h = d.readUInt32BE(4); depth = d[8]; type = d[9]; interlace = d[12]; }
    else if (t === 'IDAT') idat.push(d);
    else if (t === 'IEND') break;
    pos += 12 + len;
  }
  if (depth !== 8 || type !== 6 || interlace !== 0) throw new Error(`only 8-bit RGBA non-interlaced PNGs (depth ${depth}, colour type ${type}, interlace ${interlace})`);
  const raw = zlib.inflateSync(Buffer.concat(idat)), bpp = 4, stride = w * bpp, px = Buffer.alloc(h * stride);
  for (let y = 0; y < h; y++) {
    const f = raw[y * (stride + 1)], line = raw.subarray(y * (stride + 1) + 1, (y + 1) * (stride + 1));
    for (let x = 0; x < stride; x++) {
      const a = x >= bpp ? px[y * stride + x - bpp] : 0, up = y ? px[(y - 1) * stride + x] : 0, c = x >= bpp && y ? px[(y - 1) * stride + x - bpp] : 0;
      let v = line[x];
      if (f === 1) v += a; else if (f === 2) v += up; else if (f === 3) v += (a + up) >> 1;
      else if (f === 4) { const p = a + up - c, pa = Math.abs(p - a), pb = Math.abs(p - up), pc = Math.abs(p - c); v += pa <= pb && pa <= pc ? a : pb <= pc ? up : c; }
      else if (f !== 0) throw new Error(`unknown PNG filter ${f}`);
      px[y * stride + x] = v & 255;
    }
  }
  return { w, h, px };
}
// --- PNG write (filter 0) ---
const crcT = []; for (let k = 0; k < 256; k++) { let c = k; for (let j = 0; j < 8; j++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1; crcT[k] = c >>> 0; }
const crc = (buf) => { let c = 0xffffffff; for (const x of buf) c = crcT[(c ^ x) & 255] ^ (c >>> 8); return (c ^ 0xffffffff) >>> 0; };
const chunk = (t, d) => { const len = Buffer.alloc(4); len.writeUInt32BE(d.length); const td = Buffer.concat([Buffer.from(t), d]); const cr = Buffer.alloc(4); cr.writeUInt32BE(crc(td)); return Buffer.concat([len, td, cr]); };
function writePng(file, { w, h, px }) {
  const ihdr = Buffer.alloc(13); ihdr.writeUInt32BE(w, 0); ihdr.writeUInt32BE(h, 4); ihdr[8] = 8; ihdr[9] = 6;
  const raw = Buffer.alloc(h * (w * 4 + 1));
  for (let y = 0; y < h; y++) px.copy(raw, y * (w * 4 + 1) + 1, y * w * 4, (y + 1) * w * 4);
  fs.writeFileSync(file, Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), chunk('IHDR', ihdr), chunk('IDAT', zlib.deflateSync(raw)), chunk('IEND', Buffer.alloc(0))]));
}

const img = readPng(texPath);
// UV units to texture pixels (Blockbench stores face UVs in the project's UV resolution).
const res = model.resolution || { width: img.w, height: img.h };
const sx = img.w / res.width, sy = img.h / res.height;
const inside = new Uint8Array(img.w * img.h);
let faces = 0;
for (const el of model.elements || []) {
  for (const [dir, f] of Object.entries(el.faces || {})) {
    if (!f || f.texture === null || f.texture === undefined || !Array.isArray(f.uv)) continue;
    const x1 = Math.round(Math.min(f.uv[0], f.uv[2]) * sx), x2 = Math.round(Math.max(f.uv[0], f.uv[2]) * sx);
    const y1 = Math.round(Math.min(f.uv[1], f.uv[3]) * sy), y2 = Math.round(Math.max(f.uv[1], f.uv[3]) * sy);
    if (x2 <= x1 || y2 <= y1) continue; // a zero-size face (a flat cube's edge)
    faces++;
    for (let y = Math.max(0, y1); y < Math.min(img.h, y2); y++) for (let x = Math.max(0, x1); x < Math.min(img.w, x2); x++) inside[y * img.w + x] = 1;
    void dir;
  }
}
const stray = [], holes = [];
for (let y = 0; y < img.h; y++) for (let x = 0; x < img.w; x++) {
  const a = img.px[(y * img.w + x) * 4 + 3];
  if (!inside[y * img.w + x] && a > 0) stray.push([x, y]);
  if (inside[y * img.w + x] && a === 0) holes.push([x, y]);
}
const list = (pts) => pts.slice(0, 40).map(([x, y]) => `${x},${y}`).join(' ') + (pts.length > 40 ? ` ... (+${pts.length - 40})` : '');
console.log(`${path.basename(modelPath)}: ${faces} textured faces on a ${img.w}x${img.h} sheet (${path.basename(texPath)})`);
console.log(`stray pixels (painted, outside every face): ${stray.length}${stray.length ? `: ${list(stray)}` : ''}`);
console.log(`holes (transparent, inside a face): ${holes.length}${holes.length ? `: ${list(holes)}` : ''}`);
if (erase && stray.length) {
  for (const [x, y] of stray) img.px.fill(0, (y * img.w + x) * 4, (y * img.w + x) * 4 + 4);
  writePng(texPath, img);
  console.log(`erased ${stray.length} stray pixels in ${texPath}`);
}
process.exit(stray.length || holes.length ? 1 : 0);
