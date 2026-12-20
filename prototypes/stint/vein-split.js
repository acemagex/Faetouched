// The vanilla ore shape in solid rock, split into face-connected pieces (the way a stint's mark joins blocks).
const T = Number(process.argv[2] || 50000)
function parts(n) {
  const f = Math.random() * Math.PI, g = n / 8
  const x0 = Math.sin(f) * g, z0 = Math.cos(f) * g
  const y0 = Math.floor(Math.random() * 3) - 2, y1 = Math.floor(Math.random() * 3) - 2
  const b = new Set()
  for (let j = 0; j < n; j++) {
    const t = j / n, r = ((Math.sin(Math.PI * t) + 1) * Math.random() * n / 16 + 1) / 2
    const cx = x0 - 2 * x0 * t, cy = y0 + (y1 - y0) * t, cz = z0 - 2 * z0 * t
    for (let x = Math.floor(cx - r); x <= Math.floor(cx + r); x++)
      for (let y = Math.floor(cy - r); y <= Math.floor(cy + r); y++)
        for (let z = Math.floor(cz - r); z <= Math.floor(cz + r); z++)
          if (((x + 0.5 - cx) / r) ** 2 + ((y + 0.5 - cy) / r) ** 2 + ((z + 0.5 - cz) / r) ** 2 < 1) b.add(x + ',' + y + ',' + z)
  }
  const out = []
  while (b.size) {
    const first = b.values().next().value
    b.delete(first)
    const stack = [first]
    let count = 0
    while (stack.length) {
      const [x, y, z] = stack.pop().split(',').map(Number)
      count++
      for (const k of [[x + 1, y, z], [x - 1, y, z], [x, y + 1, z], [x, y - 1, z], [x, y, z + 1], [x, y, z - 1]].map(String))
        if (b.delete(k)) stack.push(k)
    }
    out.push(count)
  }
  return out
}
for (const n of [20, 16, 12, 10]) {
  let split = 0, small = 0, main = 0
  for (let i = 0; i < T; i++) {
    const p = parts(n)
    if (p.length > 1) split++
    small += p.filter(v => v < 8).length
    if (Math.max(...p) < 8) main++
  }
  console.log(`size ${n}: in more than one piece ${(100 * split / T).toFixed(3)}%, pieces under 8 per 1000 placements ${(1000 * small / T).toFixed(2)}, no piece of 8 ${(100 * main / T).toFixed(3)}%`)
}
