// A picture of the game made small enough to be sent: fewer pixels, and 256 colours chosen for that picture alone.
//   const { small } = require('./small.js')   ->  small(readPng(file), 960)  gives the bytes of a PNG of that width, or of its own if that is less
'use strict';
const zlib = require('zlib');
const { chunk } = require('../../tools/png-rgba.js');

/** Each pixel the mean of those it stands for. */
function shrink({ w, h, px }, wide) {
  if (w <= wide) return { w, h, px };
  const W = wide, H = Math.round(h * wide / w), out = Buffer.alloc(W * H * 4);
  for (let y = 0; y < H; y++) {
    const y0 = Math.floor(y * h / H), y1 = Math.max(y0 + 1, Math.floor((y + 1) * h / H));
    for (let x = 0; x < W; x++) {
      const x0 = Math.floor(x * w / W), x1 = Math.max(x0 + 1, Math.floor((x + 1) * w / W)), n = (x1 - x0) * (y1 - y0);
      let r = 0, g = 0, b = 0;
      for (let j = y0; j < y1; j++) for (let i = x0; i < x1; i++) { const k = (j * w + i) * 4; r += px[k]; g += px[k + 1]; b += px[k + 2]; }
      const k = (y * W + x) * 4;
      out[k] = r / n; out[k + 1] = g / n; out[k + 2] = b / n; out[k + 3] = 255;
    }
  }
  return { w: W, h: H, px: out };
}

/** At most `most` colours: the box of colours whose longest side holds the most of the picture is cut in two, again and again. */
function colours({ px }, most = 256) {
  const many = new Map();
  for (let i = 0; i < px.length; i += 4) { const k = px[i] >> 2 << 12 | px[i + 1] >> 2 << 6 | px[i + 2] >> 2; many.set(k, (many.get(k) || 0) + 1); }
  const part = (k, c) => k >> (12 - 6 * c) & 63, box = (keys) => {
    let side = 0, long = -1, sum = 0;
    for (let c = 0; c < 3; c++) { let lo = 63, hi = 0; for (const k of keys) { const v = part(k, c); if (v < lo) lo = v; if (v > hi) hi = v; } if (hi - lo > long) { long = hi - lo; side = c; } }
    for (const k of keys) sum += many.get(k);
    return { keys, side, sum, weight: long * long * Math.sqrt(sum) };
  };
  const boxes = [box([...many.keys()])];
  while (boxes.length < most) {
    boxes.sort((a, b) => a.weight - b.weight);
    const b = boxes.pop();
    if (b.keys.length < 2) { boxes.push(b); break; }
    b.keys.sort((p, q) => part(p, b.side) - part(q, b.side));
    let half = 0, at = 0;
    while (at < b.keys.length - 1 && half < b.sum / 2) half += many.get(b.keys[at++]);
    boxes.push(box(b.keys.slice(0, at)), box(b.keys.slice(at)));
  }
  const table = Buffer.alloc(boxes.length * 3), of = new Map();
  boxes.forEach((b, n) => {
    const sum = [0, 0, 0];
    for (const k of b.keys) { of.set(k, n); for (let c = 0; c < 3; c++) sum[c] += many.get(k) * (part(k, c) * 4 + 2); }
    for (let c = 0; c < 3; c++) table[n * 3 + c] = Math.round(sum[c] / b.sum);
  });
  return { table, of };
}

function small(picture, wide) {
  const p = shrink(picture, wide), { table, of } = colours(p), raw = Buffer.alloc(p.h * (p.w + 1));
  for (let y = 0; y < p.h; y++) for (let x = 0; x < p.w; x++) { const i = (y * p.w + x) * 4; raw[y * (p.w + 1) + 1 + x] = of.get(p.px[i] >> 2 << 12 | p.px[i + 1] >> 2 << 6 | p.px[i + 2] >> 2); }
  const head = Buffer.alloc(13);
  head.writeUInt32BE(p.w, 0);
  head.writeUInt32BE(p.h, 4);
  head[8] = 8; // bits
  head[9] = 3; // numbers of a table of colours
  return Buffer.concat([Buffer.from([0x89, 0x50, 0x4e, 0x47, 13, 10, 26, 10]), chunk('IHDR', head), chunk('PLTE', table), chunk('IDAT', zlib.deflateSync(raw, { level: 9 })), chunk('IEND', Buffer.alloc(0))]);
}

module.exports = { small, shrink };
