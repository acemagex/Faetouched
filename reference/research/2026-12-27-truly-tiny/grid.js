// Sizes of one real block that holds a grid of tiny cells: memory, disk, quads, collision boxes.
const zlib = require('zlib')
let seed = 12345
const rnd = () => { seed = (seed * 1103515245 + 12345) & 0x7fffffff; return seed / 0x7fffffff }
function make(N, f) { const a = new Uint8Array(N * N * N); for (let y = 0; y < N; y++) for (let z = 0; z < N; z++) for (let x = 0; x < N; x++) a[(y * N + z) * N + x] = f(x, y, z, N); return a }
const scenes = {
  'one wall block with a mouse hole (1 material)': (x, y, z, N) => { const c = N / 16; return (x >= 6 * c && x < 10 * c && y < 5 * c) ? 0 : 1 },
  'furnished room, walls 1 cell': (x, y, z, N) => {
    const e = N - 1
    if (y === 0) return (x + z) % 7 === 0 ? 2 : 1
    if (y === e) return 3
    if (x === 0 || z === 0 || x === e || z === e) { if (y > 3 && y < 7 && (x % 5 === 2 || z % 5 === 2)) return 4; return (y < 3) ? 5 : 6 }
    if (y === 1 && rnd() < 0.12) return 7 + Math.floor(rnd() * 6)
    if (y === 2 && rnd() < 0.03) return 13
    return 0
  },
  'street corner: ground, two small houses': (x, y, z, N) => {
    const g = 2 + Math.floor(1.2 * Math.sin(x / 3) + 1.2 * Math.cos(z / 4))
    if (y <= g) return y === g ? 1 : 2
    const house = (hx, hz, w, h, m) => { const lx = x - hx, lz = z - hz; if (lx < 0 || lz < 0 || lx >= w || lz >= w) return 0; if (y > g + h) return (y - g - h <= Math.min(lx, w - 1 - lx) + 1) ? m + 1 : 0; const edge = lx === 0 || lz === 0 || lx === w - 1 || lz === w - 1; if (!edge) return 0; if (y < g + 3 && lx === 2 && lz === 0) return 0; return (lx + y) % 5 === 0 ? m + 2 : m }
    return house(0, 1, Math.min(7, N), 5, 3) || house(9 * N / 16 | 0, 8 * N / 16 | 0, Math.min(6, N), 4, 7)
  },
  'worst case: half full at random, 60 materials': () => rnd() < 0.5 ? 0 : 1 + Math.floor(rnd() * 60),
}
function measure(a, N) {
  const at = (x, y, z) => (x < 0 || y < 0 || z < 0 || x >= N || y >= N || z >= N) ? 0 : a[(y * N + z) * N + x]
  let solid = 0, faces = 0
  const mats = new Set()
  const D = [[1, 0, 0], [-1, 0, 0], [0, 1, 0], [0, -1, 0], [0, 0, 1], [0, 0, -1]]
  for (let y = 0; y < N; y++) for (let z = 0; z < N; z++) for (let x = 0; x < N; x++) { const m = at(x, y, z); if (!m) continue; solid++; mats.add(m); for (const [i, j, k] of D) if (!at(x + i, y + j, z + k)) faces++ }
  // greedy merged faces of equal material (possible only when the picture is cut from the full texture, or for one flat colour)
  let merged = 0
  for (let ax = 0; ax < 3; ax++) for (const s of [1, -1]) for (let d = 0; d < N; d++) {
    const mask = new Int32Array(N * N)
    for (let u = 0; u < N; u++) for (let v = 0; v < N; v++) { const p = [0, 0, 0]; p[ax] = d; p[(ax + 1) % 3] = u; p[(ax + 2) % 3] = v; const q = p.slice(); q[ax] += s; const m = at(...p); mask[u * N + v] = m && !at(...q) ? m : 0 }
    for (let u = 0; u < N; u++) for (let v = 0; v < N;) { const m = mask[u * N + v]; if (!m) { v++; continue } let w = 1; while (v + w < N && mask[u * N + v + w] === m) w++; let h = 1; out: while (u + h < N) { for (let k = 0; k < w; k++) if (mask[(u + h) * N + v + k] !== m) break out; h++ } for (let i = 0; i < h; i++) for (let k = 0; k < w; k++) mask[(u + i) * N + v + k] = 0; merged++; v += w }
  }
  // greedy boxes for collision, material ignored
  const used = new Uint8Array(a.length); let boxes = 0
  for (let y = 0; y < N; y++) for (let z = 0; z < N; z++) for (let x = 0; x < N; x++) {
    const id = (i, j, k) => (j * N + k) * N + i
    const ok = (i, j, k) => at(i, j, k) && !used[id(i, j, k)]
    if (!ok(x, y, z)) continue
    let w = 1; while (x + w < N && ok(x + w, y, z)) w++
    let d = 1; o1: while (z + d < N) { for (let i = 0; i < w; i++) if (!ok(x + i, y, z + d)) break o1; d++ }
    let h = 1; o2: while (y + h < N) { for (let k = 0; k < d; k++) for (let i = 0; i < w; i++) if (!ok(x + i, y + h, z + k)) break o2; h++ }
    for (let j = 0; j < h; j++) for (let k = 0; k < d; k++) for (let i = 0; i < w; i++) used[id(x + i, y + j, z + k)] = 1
    boxes++
  }
  const pal = mats.size + 1, bits = Math.max(1, Math.ceil(Math.log2(pal)))
  const packed = Buffer.alloc(Math.ceil(a.length * bits / 8))
  const map = new Map([[0, 0]]); [...mats].sort((p, q) => p - q).forEach((m, i) => map.set(m, i + 1))
  for (let i = 0; i < a.length; i++) { const v = map.get(a[i]); for (let b = 0; b < bits; b++) if (v >> b & 1) packed[(i * bits + b) >> 3] |= 1 << ((i * bits + b) & 7) }
  const names = 30 * pal // about 30 bytes for a block's name and tag
  const disk = zlib.deflateSync(Buffer.concat([packed, Buffer.from([...map.keys()].map(k => 'minecraft_some_block_name_' + k).join('\0'))]), { level: 6 }).length
  return { solid, pal, bits, packed: packed.length, raw: packed.length + names, disk, faces, merged, boxes }
}
for (const N of [16, 8, 4]) {
  console.log('\n--- ' + N + ' cells to a block')
  for (const [n, f] of Object.entries(scenes)) { seed = 12345; const a = make(N, f); const t = process.hrtime.bigint(); let m; for (let i = 0; i < 20; i++) m = measure(a, N); const ms = Number(process.hrtime.bigint() - t) / 20e6; console.log(n.padEnd(48), JSON.stringify(m), 'mesh KB (20 B/vertex)', Math.round(m.faces * 80 / 102.4) / 10, 'merged', Math.round(m.merged * 80 / 102.4) / 10) }
}
