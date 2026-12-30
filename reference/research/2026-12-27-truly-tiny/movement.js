// Replays the game's own player movement arithmetic (LivingEntity.aiStep, travel, jumpFromGround,
// Entity.move) for one body on flat ground, to see what a body at 1/16 does.
// k: factors on each constant. Attributes can set speed, jump, gravity, step; air and sprintJump are constants in code.
function sim({ speed = 0.1, jump = 0.42, g = 0.08, air = 0.02, sprintBoost = 0.2, cut = 0.003, sprint = false, input = 1, startY = 0, jumpAt = -1, ticks = 400, moveMin = 1e-7 }) {
  let x = 0, y = startY, vx = 0, vy = 0, ground = startY === 0, out = [], peak = y, landed = null, noJump = 0
  const sp = speed * (sprint ? 1.3 : 1)
  for (let t = 0; t < ticks; t++) {
    if (Math.abs(vx) < cut) vx = 0
    if (Math.abs(vy) < cut) vy = 0
    if (t === jumpAt && ground) { vy = jump; if (sprint) vx += sprintBoost; }
    const inp = input * 0.98
    const f = 0.6
    vx += inp * (ground ? sp * (0.21600002 / (f * f * f)) : (sprint ? air * 1.3 : air))
    let mx = vx, my = vy, wasGround = ground
    // vertical collision with floor y=0
    if (y + my <= 0) { my = -y; ground = vy <= 0 } else ground = false
    const d2 = mx * mx + my * my
    if (d2 > moveMin) { x += mx; y += my }
    if (ground && vy < 0) vy = 0
    if (!wasGround && ground && landed === null) landed = t + 1
    const fr = wasGround ? f * 0.91 : 0.91
    vy = (vy - g) * 0.98
    vx *= fr
    peak = Math.max(peak, y)
    out.push([x, y, vx, vy])
  }
  return { x, peak, landed, out }
}
const r = n => Math.round(n * 10000) / 10000
function steady(o) { const s = sim({ ...o, ticks: 200 }); return r((s.out[199][0] - s.out[198][0]) * 20) }
function report(name, o) {
  const s = 1 / 16
  const walk = steady(o), spr = steady({ ...o, sprint: true }), sneak = steady({ ...o, input: 0.3 })
  const j = sim({ ...o, input: 0, jumpAt: 2 })
  const jr = sim({ ...o, input: 1, sprint: true, jumpAt: 60 })
  const jumpLen = (() => { let a = jr.out[59][0], i = 60; while (i < 400 && jr.out[i][1] > 0) i++; return jr.out[i][0] - a })()
  const fall = h => { const f = sim({ ...o, input: 0, startY: h, ticks: 2000 }); return f.landed / 20 }
  console.log(name.padEnd(34), 'walk', walk, 'sprint', spr, 'sneak', sneak, '| jump peak', r(j.peak), 'air s', (j.landed - 2) / 20, 'sprint jump len', r(jumpLen), '| fall s: 1/16', fall(1 / 16), '0.5', fall(.5), '1', fall(1), '3', fall(3))
}
// speed, jump and g are attributes (commands can set them); air and sprintBoost are fixed in the game's code.
const all = f => ({ speed: 0.1 * f, jump: 0.42 * f, g: 0.08 * f, air: 0.02 * f, sprintBoost: 0.2 * f })
report('full size (check: 4.317, 1.252)', {})
report('1/16, only the scale changed', {})
report('1/16, attributes / 16', { speed: 0.1 / 16, jump: 0.42 / 16, g: 0.08 / 16 })
report('1/16, everything / 16', all(1 / 16))
report('same, small speeds not cut off', { ...all(1 / 16), cut: 0.003 / 16, moveMin: 1e-7 / 256 })
report('everything / 8', all(1 / 8))
report('everything / 4', all(1 / 4))
report('speed / 4, full gravity', { ...all(1 / 4), g: 0.08 })
report('speed / 8, jump / 6, gravity / 4', { ...all(1 / 8), jump: 0.07, g: 0.02 })
report('speed / 4, jump / 6, gravity / 4', { ...all(1 / 4), jump: 0.07, g: 0.02 })
report('trial A by commands', { speed: 0.025, jump: 0.105, g: 0.08 })
report('trial B by commands', { speed: 0.0125, jump: 0.0525, g: 0.01 })

// The body of page 9, worked out from its size s. Each number has its factor at 1/16; other sizes take the same power of s.
const at16 = { walk: 1 / 8, sprint: 1 / 4, jump: 1 / 6, gravity: 1 / 4 }
const power = (f, s) => Math.pow(f, Math.log(s) / Math.log(1 / 16))
console.log('\nThe body of page 9, with the cut for slow steps (0.003) times the walking factor too')
for (const s of [1, 1 / 2, 1 / 4, 1 / 8, 1 / 16]) {
  const walk = power(at16.walk, s), run = power(at16.sprint, s)
  const o = { speed: 0.1 * walk, jump: 0.42 * power(at16.jump, s), g: 0.08 * power(at16.gravity, s), air: 0.02 * walk, sprintBoost: 0.2 * walk }
  o.cut = 0.003 * walk
  const w = steady(o)
  const j = sim({ ...o, input: 0, jumpAt: 2 }), long = sim({ ...o, jumpAt: 60 })
  let i = 60
  while (i < 400 && long.out[i][1] > 0) i++
  // near plane: nine tenths of the nearest a wall or a ceiling can be, as seen in the picture's corner, never above the game's 0.05
  const near = d => { const t = Math.tan(d * Math.PI / 360); return Math.min(0.05, 0.9 * Math.min(0.3 * s, 0.18 * s) / Math.hypot(1, t, t * 16 / 9)) }
  console.log(('size ' + r(s)).padEnd(12), 'walk', w, 'sprint', r(steady({ ...o, speed: 0.1 * run, sprint: true })), 'sneak', r(steady({ ...o, input: 0.3 }) / w), 'of the walk | jump', r(j.peak), '=', r(j.peak / s), 'body cells, air s', (j.landed - 2) / 20,
    'walking jump', r(long.out[i][0] - long.out[59][0]), '| near at 70', r(near(70)), 'at 90', r(near(90)), 'at 110', r(near(110)))
}
// The cut works on each axis alone, so an unmended slow walk bends towards the axis. Which way and how fast one goes when steering at an angle:
const steer = (speed, deg, cut) => {
  const a = deg * Math.PI / 180; let x = 0, z = 0, dx = 0, dz = 0
  for (let t = 0; t < 400; t++) {
    if (Math.abs(x) < cut) x = 0
    if (Math.abs(z) < cut) z = 0
    dx = x += speed * 0.98 * Math.cos(a); dz = z += speed * 0.98 * Math.sin(a)
    x *= 0.546; z *= 0.546
  }
  return r(Math.atan2(dz, dx) * 180 / Math.PI) + ' degrees at ' + r(Math.hypot(dx, dz) * 20)
}
for (const d of [5, 20, 45]) console.log('steering', d, 'degrees at 1/16: unmended', steer(0.0125, d, 0.003), '| mended', steer(0.0125, d, 0.003 / 8), '| sneaking unmended', steer(0.00375, d, 0.003))
// What the game's fixed pushes do under a quarter of gravity: how high they throw a body
const thrown = (v, g) => { let y = 0, m = 0; for (let i = 0; i < 400; i++) { y += v; m = Math.max(m, y); v = (v - g) * 0.98 } return r(m) }
for (const [n, v] of [['hop out of water', 0.3], ['the hop / 4', 0.075], ['the hop / 6', 0.05], ['knockback', 0.4], ['wall jump', 0.55]]) console.log(n.padEnd(18), 'full gravity', thrown(v, 0.08), 'a quarter', thrown(v, 0.02))
