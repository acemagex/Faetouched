// The painted picture beside a picture of the same place from the game, so that one sees whether the one can melt into the other:
// side by side, and in strips taken from both by turns. Says too by how much the game's outlines lie off the painted ones.
//   node prototypes/wicket-island-castle/beside.js <painted.png> <game.png> <out.png>     writes <out.png> and <out>-strips.png
'use strict';
const fs = require('fs');
const { readPng, writePng } = require('../../tools/png-rgba.js');

/** A picture at another size: the mean of what falls into each pixel, or the nearest one where it grows. */
function sized(p, w, h) {
  const px = Buffer.alloc(w * h * 4);
  for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) {
    const x0 = Math.floor(x * p.w / w), x1 = Math.max(x0 + 1, Math.floor((x + 1) * p.w / w)), y0 = Math.floor(y * p.h / h), y1 = Math.max(y0 + 1, Math.floor((y + 1) * p.h / h)), s = [0, 0, 0];
    for (let b = y0; b < y1; b++) for (let a = x0; a < x1; a++) for (let c = 0; c < 3; c++) s[c] += p.px[(b * p.w + a) * 4 + c];
    const n = (x1 - x0) * (y1 - y0), i = (y * w + x) * 4;
    for (let c = 0; c < 3; c++) px[i + c] = Math.round(s[c] / n);
    px[i + 3] = 255;
  }
  return { w, h, px };
}

/** The middle of a picture in the shape of 16 by 9. */
function wide(p) {
  const h = Math.min(p.h, Math.round(p.w * 9 / 16)), w = Math.min(p.w, Math.round(h * 16 / 9)), left = (p.w - w) >> 1, top = (p.h - h) >> 1, px = Buffer.alloc(w * h * 4);
  for (let y = 0; y < h; y++) p.px.copy(px, y * w * 4, ((y + top) * p.w + left) * 4, ((y + top) * p.w + left + w) * 4);
  return { w, h, px };
}

/** How strongly the brightness changes at each pixel. */
function edges({ w, h, px }) {
  const at = (x, y) => { const i = (y * w + x) * 4; return Math.sqrt(px[i] * 0.3 + px[i + 1] * 0.59 + px[i + 2] * 0.11); }, e = new Float64Array(w * h);
  for (let y = 1; y < h - 1; y++) for (let x = 1; x < w - 1; x++) e[y * w + x] = Math.min(3, Math.hypot(at(x + 1, y) - at(x - 1, y), at(x, y + 1) - at(x, y - 1)));
  return e;
}

/** How alike two maps of edges are when the second one is moved: 1 is the same, 0 has nothing to do with it. */
function alike(a, b, w, h, dx, dy) {
  let n = 0, sa = 0, sb = 0, aa = 0, bb = 0, ab = 0;
  for (let y = 12; y < h - 12; y++) for (let x = 12; x < w - 12; x++) { const p = a[y * w + x], q = b[(y + dy) * w + x + dx]; n++; sa += p; sb += q; aa += p * p; bb += q * q; ab += p * q; }
  return (ab - sa * sb / n) / Math.sqrt((aa - sa * sa / n) * (bb - sb * sb / n));
}

const [painted, game, out] = process.argv.slice(2);
if (!out) { console.error('wants <painted.png> <game.png> <out.png>'); process.exit(2); }
const W = 960, H = 540, both = [painted, game].map((f) => sized(wide(readPng(fs.readFileSync(f))), W, H)), gap = 8;
const side = { w: W * 2 + gap, h: H, px: Buffer.alloc((W * 2 + gap) * H * 4, 255) }, strips = { w: W, h: H, px: Buffer.alloc(W * H * 4) };
for (let y = 0; y < H; y++) {
  both.forEach((p, k) => p.px.copy(side.px, (y * side.w + k * (W + gap)) * 4, y * W * 4, (y + 1) * W * 4));
  for (let x = 0; x < W; x++) both[Math.floor(x / 60) % 2].px.copy(strips.px, (y * W + x) * 4, (y * W + x) * 4, (y * W + x + 1) * 4);
}
fs.writeFileSync(out, writePng(side));
fs.writeFileSync(out.replace(/\.png$/, '-strips.png'), writePng(strips));
const small = both.map((p) => edges(sized(p, 480, 270))), found = [];
for (let dy = -8; dy <= 8; dy++) for (let dx = -8; dx <= 8; dx++) found.push([alike(small[0], small[1], 480, 270, dx, dy), dx, dy]);
found.sort((p, q) => q[0] - p[0]);
const as = found.find((f) => !f[1] && !f[2]);
console.log(`the outlines agree best with the game's picture moved by ${found[0][1]}, ${found[0][2]} pixels of a picture 480 wide (${found[0][0].toFixed(3)}; as they are ${as[0].toFixed(3)}; at 8, 8 apart ${found.find((f) => f[1] === 8 && f[2] === 8)[0].toFixed(3)})`);
