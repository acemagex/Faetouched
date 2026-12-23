// Proves the traces notice a changed engine: breaks a copy of the live server script in one place at a time (in memory, no file
// is written), or drops one reaction rule, replays the scenarios and expects at least one trace to differ from data/.
//   node prototypes/gases/traces/control.js        (ONLY=<text>: only the changes whose name contains it)
// A change nothing notices is printed as MISSED and gives exit code 1.
const fs = require('fs')
const path = require('path')
const os = require('os')
const { Worker, isMainThread, parentPort, workerData } = require('worker_threads')
const harness = require('./harness.js')
const { record, planOf } = require('./record.js')
const { RULES } = require('./scenarios.js')

const src = fs.readFileSync(harness.SERVER, 'utf8').split('\r\n').join('\n')

// name, the text to change (exactly once in the script), its replacement.
const CHANGES = [
  ['drift-rising', 'GAS_DRIFT_RISING = 0.33', 'GAS_DRIFT_RISING = 0.34'],
  ['drift-sinking', 'GAS_DRIFT_SINKING = 0.2', 'GAS_DRIFT_SINKING = 0.21'],
  ['drift-share', 'return Math.max(1, Math.floor(L / 2))', 'return Math.max(1, Math.ceil(L / 2))'],
  ['interval', 'GAS_INTERVAL_SCALE = 3', 'GAS_INTERVAL_SCALE = 2'],
  ['slope-reach', 'GAS_SLOPE_REACH = 4', 'GAS_SLOPE_REACH = 3'],
  ['permeable-max-low', 'GAS_PERMEABLE_MAX = 64', 'GAS_PERMEABLE_MAX = 63'],
  ['permeable-max-high', 'GAS_PERMEABLE_MAX = 64', 'GAS_PERMEABLE_MAX = 65'],
  ['pressure-reach', 'GAS_PRESSURE_REACH = 48', 'GAS_PRESSURE_REACH = 47'],
  ['pressure-visits', 'GAS_PRESSURE_VISITS_PER_TICK = 192', 'GAS_PRESSURE_VISITS_PER_TICK = 240'],
  ['pressure-level', 'if (ahead > 0 && gasRoom(c, gi) > 0) return', 'if (ahead >= 0 && gasRoom(c, gi) > 0) return'],
  ['pressure-backward', 'if (g.dir * st[1] < 0) continue // never into a run backward', ''],
  ['updates', 'GAS_UPDATES_PER_TICK = 64', 'GAS_UPDATES_PER_TICK = 65'],
  ['ignitions', 'GAS_IGNITIONS_PER_TICK = 2', 'GAS_IGNITIONS_PER_TICK = 3'],
  ['retry', 'GAS_REACTION_RETRY = 10', 'GAS_REACTION_RETRY = 11'],
  ['shuffle', 'for (var i = a.length - 1; i > 0; i--) {', 'for (var i = a.length - 1; i > 1; i--) {'],
  ['corners-first', 'return gasShuffle(edges).concat(gasShuffle(corners))', 'return gasShuffle(corners).concat(gasShuffle(edges))'],
  ['seam', 'if (!pass[s] && !pass[s2]) continue', ''],
  ['spread-air', 'if (cur >= 2 || gasRoomAhead', 'if (cur >= 3 || gasRoomAhead'],
  ['spread-same', '(cn & 15) <= cur - 2) {', '(cn & 15) <= cur - 1) {'],
  ['swap-rule', 'return g.dir > 0 ? g.density < h.density : g.density > h.density', 'return g.density < h.density'],
  ['ceiling', 'p.getY() >= gasCeiling(g, level)', 'p.getY() > gasCeiling(g, level)'],
  ['void', '{ moved = L; done = true }', '{ moved = 1; done = true }'],
  ['wake-through', 'if (b != null && b.code >= 0) gasEnqueue(level, b.pos, due)', ''],
  ['wake-vertical', 'for (var v = 2; v <= 3; v++) {', 'for (var v = 2; v <= 2; v++) {'],
  ['wake-lines', 'for (var k = 2; k <= GAS_SLOPE_REACH; k++) gasWakeCell', 'for (var k = 2; k < GAS_SLOPE_REACH; k++) gasWakeCell'],
  ['queue-keeps-place', '  if (members.contains(pos)) return\n', ''],
  ['settle-time', 'now >= Number(since) + g.settle.after', 'now > Number(since) + g.settle.after'],
  ['settle-reset', 'if (g.settle != null) gasSettleForget(level, pos)\n  // Gas written', '// Gas written'],
  ['settle-nether', 'var settles = g.settle != null && !gasUltraWarm(level)', 'var settles = g.settle != null'],
  ['held', 'gasHeldUntil(level, p, now) > now) {', 'gasHeldUntil(level, p, now) > now + 1) {'],
  ['held-retry', 'if (retry) gasEnqueue(level, p, now + Math.max(g.interval, GAS_REACTION_RETRY))\n    else if', 'if'],
  ['level-rotation', 'var start = gasTickCount % levels.length', 'var start = 0'],
  ['pipe-rest', 'mb -= (layers - left) * GAS_LAYER_MB', 'mb -= layers * GAS_LAYER_MB'],
  ['primed-wait', 'if (ires == -1) { primed.add(p.immutable()); gasEnqueue(level, p, now + 1); return }', ''],
  ['stop-at-first', 'if (r.chance < 1 && Math.random() >= r.chance) { retry = true; continue }', 'if (r.chance < 1 && Math.random() >= r.chance) return 2'],
  ['ratio', 'Math.floor(take * r.resultRatio)', 'Math.ceil(take * r.resultRatio)'],
  ['partner-side', 'if (!asOther && L < r.minLayers) continue', 'if (asOther || L < r.minLayers) continue'],
  ['spill', 'if (resultL > 0) gasAdd(level, react, r.resultGas, resultL)', ''],
  ['flip', 'if (!r.flipWhenFull) return 0', 'return 0'],
  ['bleach-edge', 'if (dx * dx + dy * dy + dz * dz > r2) continue', 'if (dx * dx + dy * dy + dz * dz >= r2) continue'],
  ['ice-in-the-nether', 'next = k.water && gasUltraWarm(level) ? GAS_AIR_STATE : k.state', 'next = k.state'],
  ['condition-day', 'function gasCondDay(level, pos) { return level.isDay() == true }', 'function gasCondDay(level, pos) { return true }'],
  ['condition-sky', "if (level.canSeeSky(pos) != true) return false", ''],
  ['condition-shade', 'if (gasShadeBlock(level.getBlockState(pos.offset(0, y - pos.getY(), 0)))) return false', ''],
  ['condition-storm', 'return level.isThundering() == true && level.isRainingAt(pos) == true', 'return level.isRainingAt(pos) == true'],
  ['condition-rain', 'return level.isThundering() == true && level.isRainingAt(pos) == true', 'return level.isThundering() == true'],
  ['condition-warm', 'GAS_WARM_TEMPERATURE = 1.0', 'GAS_WARM_TEMPERATURE = 0.9'],
  ['vibration-settle', "gasVibrate(level, GAS_SETTLE_VIBRATION, p, 'settle')", '']
]
const jobs = Object.keys(RULES).map(n => ({ name: 'without-' + n, rule: RULES[n] })).concat(CHANGES.map(([name, from, to]) => ({ name, from, to })))

function optsOf(job) {
  if (job.rule) return { editRules: t => t.filter(r => r.id !== job.rule) }
  if (src.split(job.from).length !== 2) throw new Error('control: the text of ' + job.name + ' is in the script ' + (src.split(job.from).length - 1) + ' times')
  return { serverText: src.split(job.from).join(job.to) }
}

if (!isMainThread && workerData === 'gas-control') {
  // Each worker keeps the recorded traces by id, and tries the scenarios until one differs; a rule's own file comes first.
  const plan = planOf(harness.load())
  const recorded = {}
  const list = []
  Object.keys(plan).forEach(f => {
    JSON.parse(fs.readFileSync(path.join(__dirname, 'data', f + '.json'), 'utf8')).forEach(t => { recorded[t.id] = JSON.stringify([t.record, t.end]) })
    plan[f].forEach(s => list.push({ f, s }))
  })
  parentPort.on('message', job => {
    try {
      const opts = optsOf(job)
      const own = job.rule ? list.filter(x => x.f.endsWith('-' + job.rule)) : []
      const slow = x => (x.s.id.startsWith('plume') || x.s.id.startsWith('density') || x.s.id.startsWith('open') ? 1 : 0)
      const order = own.concat(list.filter(x => !own.includes(x)).sort((a, b) => slow(a) - slow(b)))
      let by = null
      for (const x of order) {
        let now
        try { const t = record(x.s, opts).trace; now = JSON.stringify([t.record, t.end]) } catch (err) { now = 'threw ' + err.message }
        if (now !== recorded[x.s.id]) { by = x.s.id; break }
      }
      parentPort.postMessage({ name: job.name, by })
    } catch (err) { parentPort.postMessage({ name: job.name, error: err.message }) }
  })
} else if (require.main === module) {
  const only = process.env.ONLY || ''
  const todo = jobs.filter(j => j.name.includes(only))
  const total = todo.length
  let missed = 0
  // First the control of the control: an unchanged copy must match every trace.
  todo.unshift({ name: 'unchanged', from: 'GAS_LAYER_MB = 125', to: 'GAS_LAYER_MB = 125' })
  const next = w => { if (todo.length) w.postMessage(todo.shift()); else w.terminate() }
  for (let i = 0; i < Math.max(1, Math.min(6, os.cpus().length - 2)); i++) {
    const w = new Worker(__filename, { workerData: 'gas-control' })
    w.on('message', m => {
      const ok = m.name === 'unchanged' ? !m.by && !m.error : !!m.by
      if (!ok) missed++
      console.log((ok ? 'ok     ' : m.name === 'unchanged' ? 'DIFFERS ' : 'MISSED ') + m.name + (m.by ? ' noticed by ' + m.by : '') + (m.error ? ' ' + m.error : ''))
      next(w)
    })
    w.on('error', err => { console.log('ERROR ' + err.stack); process.exitCode = 1 })
    next(w)
  }
  process.on('exit', () => { console.log(total + ' changes, ' + missed + ' missed'); if (missed) process.exitCode = 1 })
}
