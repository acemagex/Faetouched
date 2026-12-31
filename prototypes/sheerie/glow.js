// Draws the two placeholder pictures of the Sheerie's orb, white, so that they take any colour: a soft round glow, and a patch of mist.
//   node prototypes/sheerie/glow.js
// The final ones are the author's. They lie at minecraft/kubejs/assets/faetouched/textures/particle/sheerie_glow.png and sheerie_mist.png.
'use strict'
const fs = require('fs')
const path = require('path')
const zlib = require('zlib')

const SIZE = 64
const to = path.join(__dirname, '../../minecraft/kubejs/assets/faetouched/textures/particle')

function png(alpha) {
  const raw = Buffer.alloc((SIZE * 4 + 1) * SIZE)
  for (let y = 0; y < SIZE; y++) {
    for (let x = 0; x < SIZE; x++) {
      const at = y * (SIZE * 4 + 1) + 1 + x * 4
      raw.fill(255, at, at + 3)
      raw[at + 3] = Math.round(255 * Math.min(1, Math.max(0, alpha(x, y))))
    }
  }
  const chunk = (type, data) => {
    const body = Buffer.concat([Buffer.from(type, 'latin1'), data]), out = Buffer.alloc(body.length + 8)
    out.writeUInt32BE(data.length, 0)
    body.copy(out, 4)
    out.writeUInt32BE(zlib.crc32(body) >>> 0, body.length + 4)
    return out
  }
  const head = Buffer.alloc(13)
  head.writeUInt32BE(SIZE, 0)
  head.writeUInt32BE(SIZE, 4)
  head[8] = 8 // bits
  head[9] = 6 // colour and alpha
  return Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), chunk('IHDR', head), chunk('IDAT', zlib.deflateSync(raw, { level: 9 })), chunk('IEND', Buffer.alloc(0))])
}

const smooth = (t) => t * t * (3 - 2 * t)
const off = (x, y) => Math.hypot(x + 0.5 - SIZE / 2, y + 0.5 - SIZE / 2) / (SIZE / 2)
// 1 in the middle, 0 at the edge, with no edge to be seen
const round = (r) => (r >= 1 ? 0 : Math.pow(smooth(1 - r), 1.6))

// noise that is the same on every run
let seed = 20261230
const next = () => (seed = (seed * 48271) % 2147483647) / 2147483647
const noise = (cells) => {
  const grid = Array.from({ length: (cells + 1) * (cells + 1) }, next)
  return (x, y) => {
    const u = x / SIZE * cells, v = y / SIZE * cells, i = Math.floor(u), j = Math.floor(v), a = smooth(u - i), b = smooth(v - j)
    const g = (p, q) => grid[q * (cells + 1) + p]
    return (g(i, j) * (1 - a) + g(i + 1, j) * a) * (1 - b) + (g(i, j + 1) * (1 - a) + g(i + 1, j + 1) * a) * b
  }
}
const wide = noise(4), fine = noise(9)

fs.mkdirSync(to, { recursive: true })
fs.writeFileSync(path.join(to, 'sheerie_glow.png'), png((x, y) => round(off(x, y))))
fs.writeFileSync(path.join(to, 'sheerie_mist.png'), png((x, y) => Math.pow(round(off(x, y)), 0.7) * smooth(Math.min(1, Math.max(0, wide(x, y) * 0.7 + fine(x, y) * 0.5 - 0.1)))))
console.log('drawn in ' + to)
