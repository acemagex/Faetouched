// Makes the placeholder pattern of Heddle's unevenly darkened marks (B-223):
// suite/heddle/src/main/resources/assets/heddle/textures/drawing/grain.png, 64 by 64 greys that tile, laid over 4 blocks,
// so one of its pixels is one of a block's. Soft patches 2 to 5 pixels wide, every grey used equally often, so a band of
// brightness is filled evenly. The author may paint over it; this script then refuses to write unless told --force.
//   node tools/grain-texture.js [--force]
'use strict';
const fs = require('fs');
const path = require('path');
const { readPng, writePng } = require('./png-rgba.js');

const OUT = path.join(__dirname, '..', 'suite', 'heddle', 'src', 'main', 'resources', 'assets', 'heddle', 'textures', 'drawing', 'grain.png');
const N = 64;

// a small repeatable random source (mulberry32)
function random(seed) {
  let a = seed;
  return () => {
    a = (a + 0x6d2b79f5) | 0;
    let t = Math.imul(a ^ (a >>> 15), 1 | a);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}

// value noise on a lattice every `cell` pixels, wrapped at N so the picture tiles
function layer(cell, seed) {
  const n = N / cell, r = random(seed), v = Array.from({ length: n * n }, () => r());
  const ease = (t) => t * t * (3 - 2 * t);
  return (x, y) => {
    const gx = x / cell, gy = y / cell, i = Math.floor(gx), j = Math.floor(gy), s = ease(gx - i), t = ease(gy - j);
    const at = (a, b) => v[(b % n) * n + (a % n)];
    return (at(i, j) * (1 - s) + at(i + 1, j) * s) * (1 - t) + (at(i, j + 1) * (1 - s) + at(i + 1, j + 1) * s) * t;
  };
}

function picture() {
  const wide = layer(4, 223), fine = layer(2, 224);
  const value = [];
  for (let y = 0; y < N; y++) for (let x = 0; x < N; x++) value.push(wide(x, y) + 0.45 * fine(x, y));
  // by rank, so each grey comes up 16 times
  const order = value.map((_, i) => i).sort((a, b) => value[a] - value[b] || a - b);
  const px = Buffer.alloc(N * N * 4, 255);
  order.forEach((i, rank) => px.fill(Math.floor((rank * 256) / order.length), i * 4, i * 4 + 3));
  return { w: N, h: N, px };
}

const made = picture();
if (fs.existsSync(OUT)) {
  if (readPng(OUT).px.equals(made.px)) {
    console.log('grain-texture: up to date');
    process.exit(0);
  }
  if (!process.argv.includes('--force')) {
    console.log('grain-texture: the picture there is not this script\'s (the author\'s?); --force writes over it');
    process.exit(1);
  }
}
fs.mkdirSync(path.dirname(OUT), { recursive: true });
fs.writeFileSync(OUT, writePng(made));
console.log('grain-texture: wrote ' + path.relative(process.cwd(), OUT));
