#!/usr/bin/env node
// Render pool shapes as a PNG: two /biome patches grids of the same square (with and without pools); samples that differ
// are pools, each pool coloured by its biome, the rest grey (land) or blue (water).
//
//   node prototypes/biome-pools/render.js <with.json> <without.json> <out.png> [--crop 4000] [--scale 2]
// --crop: side of the centred square to draw, in blocks (default the whole grid); --scale: pixels per sample.
'use strict';
const fs = require('fs'); const zlib = require('zlib');
const args = process.argv.slice(2);
const opt = (k, d) => { const i = args.indexOf(k); return i >= 0 ? Number(args[i + 1]) : d; };
const pos = args.filter((a, i) => !a.startsWith('--') && !['--crop', '--scale'].includes(args[i - 1]));
if (pos.length !== 3) { console.error('usage: node prototypes/biome-pools/render.js <with.json> <without.json> <out.png> [--crop blocks] [--scale px]'); process.exit(2); }
const read = (f) => { const j = JSON.parse(fs.readFileSync(f, 'utf8')); return { j, g: j.rows.map((r) => r.split(',').map((c) => j.palette[parseInt(c, 36)])) }; };
const A = read(pos[0]); const B = read(pos[1]);
const step = A.j.step; const H = A.g.length; const W = A.g[0].length;
const crop = Math.min(opt('--crop', W * step), W * step); const n = Math.floor(crop / step); const y0 = Math.floor((H - n) / 2); const x0 = Math.floor((W - n) / 2);
const sc = opt('--scale', 2);
const hue = (s) => { let h = 0; for (const ch of s) h = (h * 31 + ch.charCodeAt(0)) >>> 0; return h % 360; };
const hsl = (h, s, l) => { const a = s * Math.min(l, 1 - l); const f = (k) => { const m = (k + h / 30) % 12; return Math.round(255 * (l - a * Math.max(-1, Math.min(m - 3, 9 - m, 1)))); }; return [f(0), f(8), f(4)]; };
const WATER = /(ocean|river|beach|shore)/;
const px = Buffer.alloc((n * sc * 3 + 1) * n * sc);
for (let y = 0; y < n; y++) for (let x = 0; x < n; x++) {
  const a = A.g[y0 + y][x0 + x]; const b = B.g[y0 + y][x0 + x];
  const c = a !== b ? hsl(hue(a), 0.75, 0.5) : WATER.test(b) ? [70, 110, 170] : [hue(b) % 2 ? 190 : 175, hue(b) % 2 ? 190 : 175, hue(b) % 2 ? 180 : 168];
  for (let dy = 0; dy < sc; dy++) for (let dx = 0; dx < sc; dx++) { const o = (y * sc + dy) * (n * sc * 3 + 1) + 1 + (x * sc + dx) * 3; px[o] = c[0]; px[o + 1] = c[1]; px[o + 2] = c[2]; }
}
const crcT = []; for (let k = 0; k < 256; k++) { let c = k; for (let j = 0; j < 8; j++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1; crcT[k] = c >>> 0; }
const crc = (buf) => { let c = 0xffffffff; for (const b of buf) c = crcT[(c ^ b) & 255] ^ (c >>> 8); return (c ^ 0xffffffff) >>> 0; };
const chunk = (t, d) => { const len = Buffer.alloc(4); len.writeUInt32BE(d.length); const td = Buffer.concat([Buffer.from(t), d]); const cr = Buffer.alloc(4); cr.writeUInt32BE(crc(td)); return Buffer.concat([len, td, cr]); };
const ihdr = Buffer.alloc(13); ihdr.writeUInt32BE(n * sc, 0); ihdr.writeUInt32BE(n * sc, 4); ihdr[8] = 8; ihdr[9] = 2;
fs.writeFileSync(pos[2], Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), chunk('IHDR', ihdr), chunk('IDAT', zlib.deflateSync(px)), chunk('IEND', Buffer.alloc(0))]));
console.log(`wrote ${pos[2]}: ${n * sc}x${n * sc} px, ${n * step} blocks across (${step} blocks per sample, ${sc} px per sample)`);
