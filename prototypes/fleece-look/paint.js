// Draws the two test fleeces, from nothing but sums: 64 x 32, light greys, holes where alpha is 0. Placeholders for a look, not art.
'use strict';
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

const W = 64, H = 32;
const hash = (x, y, s) => { const n = Math.sin(x * 127.1 + y * 311.7 + s * 74.7) * 43758.5453; return n - Math.floor(n); };
const mix = (a, b, t) => a + (b - a) * t * t * (3 - 2 * t);
/** Soft noise from 0 to 1, in lumps of `size` pixels. */
function lumps(x, y, size, seed) {
  const gx = Math.floor(x / size), gy = Math.floor(y / size), tx = x / size - gx, ty = y / size - gy;
  return mix(mix(hash(gx, gy, seed), hash(gx + 1, gy, seed), tx), mix(hash(gx, gy + 1, seed), hash(gx + 1, gy + 1, seed), tx), ty);
}

/** Thin and ragged: coarse lumps, dark flecks, holes that show the skin. */
function poor(x, y) {
  if (lumps(x, y, 3, 1) < 0.37) return null;
  return hash(x, y, 2) < 0.1 ? 95 : 145 + 75 * lumps(x, y, 2, 3);
}

/** Dense, in rows of small curls, each bright at the top and dark at its foot. */
const CURL = [[235, 255, 255, 205], [255, 245, 205, 160], [225, 205, 160, 130]];
const fine = (x, y) => CURL[y % 3][(x + (Math.floor(y / 3) % 2) * 2) % 4] - 8 * hash(x, y, 4);

function crc(buf) {
  let c = ~0;
  for (const b of buf) { c ^= b; for (let k = 0; k < 8; k++) c = (c >>> 1) ^ (c & 1 ? 0xedb88320 : 0); }
  return ~c >>> 0;
}
function chunk(type, data) {
  const body = Buffer.concat([Buffer.from(type, 'latin1'), data]), out = Buffer.alloc(body.length + 8);
  out.writeUInt32BE(data.length, 0);
  body.copy(out, 4);
  out.writeUInt32BE(crc(body), body.length + 4);
  return out;
}
function png(grey) {
  const rows = Buffer.alloc(H * (W * 4 + 1));
  for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) {
    const g = grey(x, y), at = y * (W * 4 + 1) + 1 + x * 4;
    if (g !== null) rows.fill(Math.round(g), at, at + 3).fill(255, at + 3, at + 4);
  }
  const head = Buffer.alloc(13);
  head.writeUInt32BE(W, 0);
  head.writeUInt32BE(H, 4);
  head.set([8, 6, 0, 0, 0], 8);
  return Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), chunk('IHDR', head), chunk('IDAT', zlib.deflateSync(rows)), chunk('IEND', Buffer.alloc(0))]);
}

/** Writes fleece_poor.png and fleece_fine.png into a folder. */
exports.paint = (to) => {
  fs.mkdirSync(to, { recursive: true });
  fs.writeFileSync(path.join(to, 'fleece_poor.png'), png(poor));
  fs.writeFileSync(path.join(to, 'fleece_fine.png'), png(fine));
};
if (require.main === module) exports.paint(path.resolve(process.argv[2] || '.'));
