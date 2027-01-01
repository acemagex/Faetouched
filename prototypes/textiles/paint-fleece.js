// Draws the placeholder wool of a poor and a fine sheep (knowledge/gameplay/textiles-built.md), from nothing but numbers: 64 by 32 pixels in
// the layout of the game's wool model, light greys that the dye multiplies, every pixel there or not.
//   node prototypes/textiles/paint-fleece.js <folder for the two pictures>
const fs = require('fs'), path = require('path'), zlib = require('zlib')
const W = 64, H = 32

// The faces that the wool model shows: x, y, width, height. Body, head, legs (all four share theirs).
const BODY = [[34, 8, 8, 6], [42, 8, 8, 6], [28, 14, 28, 16]], HEAD = [[6, 0, 6, 6], [12, 0, 6, 6], [0, 6, 24, 6]], LEGS = [[4, 16, 4, 4], [8, 16, 4, 4], [0, 20, 16, 6]]

function random(seed) { // mulberry32: the same picture each time
  return () => { seed = (seed + 0x6D2B79F5) | 0; let t = Math.imul(seed ^ (seed >>> 15), 1 | seed); t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t; return ((t ^ (t >>> 14)) >>> 0) / 4294967296 }
}
// Patches some pixels wide: random corners, smooth between.
function patches(next, size) {
  const n = 80, grid = Array.from({ length: n * n }, next), at = (x, y) => grid[(y % n) * n + (x % n)], soft = t => t * t * (3 - 2 * t)
  return (x, y) => {
    const gx = x / size, gy = y / size, ix = Math.floor(gx), iy = Math.floor(gy), u = soft(gx - ix), v = soft(gy - iy)
    return (at(ix, iy) * (1 - u) + at(ix + 1, iy) * u) * (1 - v) + (at(ix, iy + 1) * (1 - u) + at(ix + 1, iy + 1) * u) * v
  }
}
function picture(faces, colour) {
  const px = Buffer.alloc(W * H * 4)
  for (const [x0, y0, w, h] of faces) for (let y = y0; y < y0 + h; y++) for (let x = x0; x < x0 + w; x++) {
    const c = colour(x, y, x - x0, y - y0)
    if (c == null) continue
    const v = Math.max(0, Math.min(255, Math.round(c)))
    px.set([v, v, Math.max(0, v - 4), 255], (y * W + x) * 4)
  }
  return px
}
function png(px) {
  const chunk = (name, data) => {
    const body = Buffer.concat([Buffer.from(name, 'latin1'), data]), out = Buffer.alloc(body.length + 8)
    out.writeUInt32BE(data.length, 0); body.copy(out, 4); out.writeUInt32BE(zlib.crc32(body), body.length + 4)
    return out
  }
  const head = Buffer.alloc(13); head.writeUInt32BE(W, 0); head.writeUInt32BE(H, 4); head.set([8, 6, 0, 0, 0], 8)
  const rows = Buffer.concat(Array.from({ length: H }, (_, y) => Buffer.concat([Buffer.from([0]), px.subarray(y * W * 4, (y + 1) * W * 4)])))
  return Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), chunk('IHDR', head), chunk('IDAT', zlib.deflateSync(rows)), chunk('IEND', Buffer.alloc(0))])
}

// Poor: holes in clumps through which the skin shows, their rims dark, burrs here and there; the legs nearly bare.
function poor() {
  const next = random(7), hole = patches(next, 2.6), shade = patches(next, 4), fleck = patches(next, 1)
  const wool = bare => (x, y) => {
    const h = hole(x, y)
    if (h < bare) return null
    return h < bare + 0.07 ? 150 : fleck(x, y) > 0.9 ? 118 : 178 + 36 * shade(x, y)
  }
  const px = picture(BODY, wool(0.38))
  for (const part of [picture(HEAD, wool(0.31)), picture(LEGS, wool(0.55))]) for (let i = 0; i < px.length; i++) if (part[i]) px[i] = part[i]
  return px
}
// Fine: no gap anywhere, small curls of four by three pixels in rows, each row half a curl on.
function fine() {
  const CURL = ['ohho', 'hool', 'olld'], TONE = { h: 255, o: 236, l: 212, d: 184 }, shade = patches(random(11), 5)
  return picture([...BODY, ...HEAD, ...LEGS], (x, y) => TONE[CURL[y % 3][(x + 2 * (Math.floor(y / 3) % 2)) % 4]] - 8 * shade(x, y))
}

const into = process.argv[2]
if (!into) { console.error('usage: node prototypes/textiles/paint-fleece.js <folder for the two pictures>'); process.exit(2) }
fs.mkdirSync(into, { recursive: true })
for (const [name, px] of [['fleece_poor', poor()], ['fleece_fine', fine()]]) {
  fs.writeFileSync(path.join(into, name + '.png'), png(px))
  let there = 0
  for (let i = 3; i < px.length; i += 4) if (px[i]) there++
  console.log(name + '.png: ' + there + ' pixels of wool')
}
