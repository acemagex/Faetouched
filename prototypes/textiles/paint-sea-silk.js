// Draws the placeholder pictures of sea silk (knowledge/gameplay/textiles-sea-silk.md), from nothing but numbers and, for the things in the hand, the
// pack's own placeholders of wool and moon silk in other colours.
//   node prototypes/textiles/paint-sea-silk.js
const fs = require('fs'), path = require('path')
const { readPng, writePng } = require('../../tools/png-rgba.js')
const T = path.join(__dirname, '../../minecraft/kubejs/assets/faetouched/textures')

function random(seed) { // mulberry32: the same picture each time
  return () => { seed = (seed + 0x6D2B79F5) | 0; let t = Math.imul(seed ^ (seed >>> 15), 1 | seed); t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t; return ((t ^ (t >>> 14)) >>> 0) / 4294967296 }
}
const rgb = hex => [hex >> 16, hex >> 8 & 255, hex & 255]
// A picture of 16 by 16; colour(x, y) gives a number 0xRRGGBB, or null for nothing there.
function paint(name, colour) {
  const px = Buffer.alloc(16 * 16 * 4)
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
    const c = colour(x, y)
    if (c != null) px.set([...rgb(c), 255], (y * 16 + x) * 4)
  }
  fs.mkdirSync(path.join(T, 'block'), { recursive: true })
  fs.writeFileSync(path.join(T, 'block', name + '.png'), writePng({ w: 16, h: 16, px }))
}
// Patches of the colours given, two pixels wide, with single pixels of the last strewn in.
function mottled(name, seed, colours, strewn) {
  const next = random(seed), grid = Array.from({ length: 64 }, next)
  paint(name, (x, y) => next() < strewn ? colours[colours.length - 1] : colours[Math.floor(grid[(y >> 1) * 8 + (x >> 1)] * (colours.length - 1))])
}
mottled('rotting_wrack', 1, [0x3A4A1E, 0x4C5F26, 0x5E7030, 0x2A3316, 0x9DB04A], 0.12)
mottled('wasting_wrack', 2, [0x40391F, 0x4F4627, 0x5C5230, 0x332D18, 0x7D8040], 0.07)
mottled('spent_wrack', 3, [0x4A453E, 0x57514A, 0x615B54, 0x3E3A34, 0x6E6860], 0.05)
mottled('blackened_silt', 4, [0x2B2D30, 0x34373A, 0x3C4043, 0x26282B, 0x4A4F52], 0.06)
{ // the same silt with holes
  const next = random(4), grid = Array.from({ length: 64 }, next), holes = [[3, 3], [10, 2], [6, 8], [12, 10], [3, 12]]
  const silt = [0x2B2D30, 0x34373A, 0x3C4043, 0x26282B]
  paint('seeping_silt', (x, y) => {
    const d = Math.min(...holes.map(([a, b]) => Math.max(Math.abs(x - a - 0.5), Math.abs(y - b - 0.5))))
    return d < 1 ? 0x0C0E10 : d < 2 ? 0x62696D : silt[Math.floor(grid[(y >> 1) * 8 + (x >> 1)] * 4)]
  })
}
paint('fae_clam', (x, y) => [0x6E6A8C, 0x8A86A8, 0xA7A2C4, 0x8A86A8][(x + (y >> 2)) % 4])
paint('fae_clam_flesh', (x, y) => (x - 7.5) ** 2 + (y - 7.5) ** 2 < 8 ? 0xF2D9E6 : (x + y) % 3 ? 0xD79BB8 : 0xC285A4)
paint('sea_silk_strand', (x, y) => {
  const at = 7.5 + 2 * Math.sin(y * Math.PI / 8)
  return Math.abs(x - at) < 1 ? 0xD0B45C : Math.abs(x - at) < 1.6 && y % 4 < 2 ? 0xA88A3A : null
})
// Poor byssus has holes and is dull, fine byssus is thick and bright.
for (const [grade, seed, holes, colours] of [['poor', 5, 0.4, [0x6B5A2C, 0x86713A]], ['plain', 6, 0.18, [0xA88A3A, 0xBFA24C]], ['fine', 7, 0.04, [0xD0B45C, 0xF0DC98]]]) {
  const next = random(seed)
  paint('byssus_' + grade, (x, y) => next() < holes ? null : colours[(x * 2 + y) % 5 < 2 ? 1 : 0])
}

// In the hand: each from a placeholder there already, by how light a pixel is.
const GOLD = [0x3E3312, 0x5A4A1C, 0xA88A3A, 0xD0B45C, 0xF0DC98, 0xFFF4CC]
for (const [from, to] of [['washed_wool', 'byssus'], ['combed_wool', 'combed_byssus'], ['moon_silk_thread', 'sea_silk_thread'], ['moon_silk_on_the_loom', 'sea_silk_on_the_loom'], ['moon_silk', 'sea_silk']]) {
  const { w, h, px } = readPng(path.join(T, 'item', from + '.png'))
  const light = i => (px[i] * 3 + px[i + 1] * 6 + px[i + 2]) / 10
  let low = 255, high = 0
  for (let i = 0; i < px.length; i += 4) if (px[i + 3]) { low = Math.min(low, light(i)); high = Math.max(high, light(i)) }
  for (let i = 0; i < px.length; i += 4) {
    if (!px[i + 3]) continue
    const at = high > low ? (light(i) - low) / (high - low) * (GOLD.length - 1) : 3, k = Math.min(GOLD.length - 2, Math.floor(at)), a = rgb(GOLD[k]), b = rgb(GOLD[k + 1])
    for (let c = 0; c < 3; c++) px[i + c] = Math.round(a[c] + (b[c] - a[c]) * (at - k))
  }
  fs.writeFileSync(path.join(T, 'item', to + '.png'), writePng({ w, h, px }))
}
console.log('painted')
