// Why the pack's tin veins are ore size 20 (B-150). Stint refuses to mark a blob over 64 blocks, and a vein block
// cannot be mined, so an oversized vein would be stuck for good. 100,000 trials gave, for size 24: median 51, largest
// 70, over 64 in 0.32% (the headless world measured 43 to 62, and once a blob over 64); size 22: largest 64, bound 68;
// size 20: largest 51, bound 52. It does not model two veins placed against each other.
// A model of vanilla 1.21.1 OreFeature.doPlace in solid rock: how many blocks one placement of "size" n changes.
// argv: trials. "cap" rows force every sphere to its largest random radius, an upper bound for any seed.
const trials = Number(process.argv[2] || 100000)
function place(n, cap) {
  const f = Math.random() * Math.PI, g = n / 8
  const x0 = Math.sin(f) * g, x1 = -x0, z0 = Math.cos(f) * g, z1 = -z0
  const y0 = Math.floor(Math.random() * 3) - 2, y1 = Math.floor(Math.random() * 3) - 2
  const s = []
  for (let j = 0; j < n; j++) {
    const t = j / n
    const d9 = (cap ? 1 : Math.random()) * n / 16
    s.push([x0 + (x1 - x0) * t, y0 + (y1 - y0) * t, z0 + (z1 - z0) * t, ((Math.sin(Math.PI * t) + 1) * d9 + 1) / 2])
  }
  const blocks = new Set()
  for (const [cx, cy, cz, r] of s) {
    for (let x = Math.floor(cx - r); x <= Math.floor(cx + r); x++) {
      for (let y = Math.floor(cy - r); y <= Math.floor(cy + r); y++) {
        for (let z = Math.floor(cz - r); z <= Math.floor(cz + r); z++) {
          const a = (x + 0.5 - cx) / r, b = (y + 0.5 - cy) / r, c = (z + 0.5 - cz) / r
          if (a * a + b * b + c * c < 1) blocks.add(x + ',' + y + ',' + z)
        }
      }
    }
  }
  return blocks.size
}
for (const n of [24, 22, 20, 18, 16]) {
  const all = []
  for (let i = 0; i < trials; i++) all.push(place(n, false))
  all.sort((a, b) => a - b)
  let top = 0
  for (let i = 0; i < trials / 4; i++) top = Math.max(top, place(n, true))
  const q = p => all[Math.floor(p * (all.length - 1))]
  const over = all.filter(v => v > 64).length
  console.log(`size ${n}: min ${q(0)} median ${q(0.5)} p99 ${q(0.99)} max seen ${q(1)} upper bound ${top} over64 ${(100 * over / trials).toFixed(3)}%`)
}
