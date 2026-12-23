// Records what the live gas engine (the KubeJS scripts) does, tick by tick, under fixed seeds, for the Java engine to be
// compared with (README.md gives the format).
//   node prototypes/gases/traces/record.js --write   records every scenario into data/
//   node prototypes/gases/traces/record.js --check   records again in memory and compares with data/ (exit 1 on a difference)
// ONLY=<text>: only the fixture files whose name contains it (with --write, the index is then left alone).
const fs = require('fs')
const path = require('path')
const crypto = require('crypto')
const os = require('os')
const { Worker, isMainThread, parentPort, workerData } = require('worker_threads')
const harness = require('./harness.js')
const { files, RULES } = require('./scenarios.js')

const DATA = path.join(__dirname, 'data')
const START_TIME = 100 // the stub level's game time before the first tick
const lf = s => s.split('\r\n').join('\n')
const sha = file => crypto.createHash('sha256').update(lf(fs.readFileSync(file, 'utf8'))).digest('hex')

// Every block tag the gas tables and the engine ask about, so a palette entry can say which of them a block has.
function askedTags(startup) {
  const tags = new Set(['faetouched:gas_permeable', 'faetouched:sky_shade'])
  const add = ref => { if (ref && String(ref)[0] === '#') tags.add(String(ref).slice(1)) }
  startup.faetouchedGasReactions.forEach(r => (Array.isArray(r.with) ? r.with : [r.with]).forEach(w => { add(w.block); add(w.fluid) }))
  startup.faetouchedGasBleach.forEach(b => add(b.from))
  return [...tags].sort()
}

// A block state's name in the fixtures: gas:layers for a cloud, else the ID and its properties; and the way back.
function names(H) {
  const memo = new Map()
  const propsOf = st => {
    if (st === H.AIR) return {}
    const o = {}
    st.getBlock().getStateDefinition().getProperties().forEach(p => { o[p.getName()] = String(st.getValue(p)) })
    return o
  }
  const nameOf = st => {
    if (st.layers) return st.gas + ':' + st.layers
    let n = memo.get(st)
    if (n === undefined) {
      const p = propsOf(st)
      const keys = Object.keys(p).sort()
      n = st.getId() + (keys.length ? '[' + keys.map(k => k + '=' + p[k]).join(',') + ']' : '')
      memo.set(st, n)
    }
    return n
  }
  const special = {}
  Object.values(H.named).forEach(st => { special[nameOf(st)] = st })
  const stateOf = name => {
    if (special[name]) return special[name]
    const m = /^([a-z0-9_]+):([a-z0-9_/]+)(?:\[(.*)\])?$/.exec(name)
    if (!m) throw new Error('record: bad block name ' + name)
    if (H.gasStates[m[1]] && /^[1-8]$/.test(m[2])) return H.gasStates[m[1]][m[2] - 1]
    const props = {}
    if (m[3]) m[3].split(',').forEach(kv => { const [k, v] = kv.split('='); props[k] = v })
    const st = H.stateOf(m[1] + ':' + m[2], props)
    if (!st || nameOf(st) !== name) throw new Error('record: the stub has no block state ' + name + (st ? ' (it gives ' + nameOf(st) + ')' : ''))
    return st
  }
  return { nameOf, stateOf, propsOf }
}

// What a reader without the stub must know about a block: tags, fluid, light, motion, bonemeal.
function facts(H, N, st, tags) {
  const o = {}
  const has = tags.filter(t => st.hasTag(t))
  if (has.length) o.tags = has
  const fs1 = st.getFluidState()
  if (!fs1.isEmpty()) {
    const type = fs1.getType()
    o.fluid = { id: type.getId(), source: fs1.isSource() }
    const ft = tags.filter(t => type.hasTag(t))
    if (ft.length) o.fluid.tags = ft
    o.fluid.ownBlock = fs1.isSource() && N.nameOf(fs1.createLegacyBlock()) === N.nameOf(st)
  }
  const [dims, motion] = H.skyInfo(st)
  o.dimsLight = dims
  o.blocksMotion = motion
  if (typeof st.getBlock().isValidBonemealTarget === 'function') o.bonemealable = true
  return o
}

function record(s, opts) {
  const H = harness.load(opts)
  const N = names(H)
  const ctx = H.ctx
  const get = n => H.vm.runInContext(n, ctx)
  const g = ctx.global
  const warnings = []
  const keepWarn = console.warn
  console.warn = (...a) => warnings.push(a.join(' '))
  try {
    if (s.reactions === false) H.vm.runInContext('for (var i = 0; i < GAS_RULES.length; i++) GAS_RULES[i] = []', ctx)
    const palette = new Map()
    const tags = askedTags(H.startup)
    const note = st => { if (st === H.AIR || st.layers) return; const n = N.nameOf(st); if (!palette.has(n)) palette.set(n, facts(H, N, st, tags)) }

    const levels = s.levels.map(d => {
      const L = H.makeLevel({ sx: d.size[0], h: d.size[1], sz: d.size[2], dim: d.dimension, ultra: d.ultraWarm })
      L.t = START_TIME
      L.day = d.day; L.thunder = d.thunder; L.raining = d.raining; L.temp = d.temperature; L.precip = d.precipitation; L.light = d.light
      const inside = (x, y, z) => { if (!(x >= 0 && y >= 0 && z >= 0 && x < d.size[0] && y < d.size[1] && z < d.size[2])) throw new Error('record: ' + s.id + ' puts something outside its level: ' + [x, y, z]) }
      const put = (x, y, z, st) => { inside(x, y, z); note(st); if (st === H.AIR) L.grid.delete(new H.Pos(x, y, z).__key()); else L.put(x, y, z, st) }
      d.blocks.forEach(line => {
        const p = line.split(' ')
        const [x1, y1, z1, x2, y2, z2] = p.slice(0, 6).map(Number)
        const st = N.stateOf(p.slice(6).join(' '))
        for (let x = x1; x <= x2; x++) for (let y = y1; y <= y2; y++) for (let z = z1; z <= z2; z++) put(x, y, z, st)
      })
      d.gas.forEach(line => { const p = line.split(' '); put(+p[0], +p[1], +p[2], N.stateOf(p[3])) })
      if (d.crops) { L.agri = new Map(); d.crops.forEach(line => { const p = line.split(' '); L.agri.set(p.slice(0, 3).join(','), { plant: true, stage: Number(p[3]) }) }) }
      return L
    })
    const before = levels.map(L => new Map(L.grid))

    // The engine's own functions, wrapped to count updates and to name the rules that fire.
    let updates = 0
    let fired = []
    const total = {}
    const gasUpdate = get('gasUpdate')
    ctx.gasUpdate = function (level, p, now) { updates++; return gasUpdate(level, p, now) }
    const gasApply = get('gasApply')
    ctx.gasApply = function (level, r, react) {
      const at = levels.indexOf(level)
      const res = gasApply.apply(null, arguments)
      if (res === 1) { fired.push(r.id + where(at, react)); total[r.id] = (total[r.id] || 0) + 1 }
      return res
    }
    const where = (i, p) => ' ' + (i ? '#' + i + ' ' : '') + [p.x, p.y, p.z].join(' ')
    const dimMap = (map, L, make) => { let m = map.get(L.getDimension()); if (!m) { m = make(); map.set ? map.set(L.getDimension(), m) : map.put(L.getDimension(), m) } return m }

    const refused = [] // what `add` could not place, per action
    function act(line) {
      const p = line.split(' ')
      const L = levels[Number(p[1])]
      const pos = new H.Pos(+p[3], +p[4], +p[5])
      switch (p[2]) {
        case 'add': { const left = get('gasAdd')(L, pos, get('gasIndexOf')(p[6]), Number(p[7])); if (left > 0) refused.push(line + ' -> ' + left); break }
        case 'take': { // as the collector takes a layer: written, queued if gas is left, and the cube around it woken
          const code = get('gasCell')(L, pos)
          const had = code & 15
          const left = Math.max(0, had - Number(p[6]))
          if (code < 0 || !get('gasWrite')(L, pos, get('GASES')[code >> 4], left, had)) throw new Error('record: nothing to take in ' + s.id + ': ' + line)
          if (left > 0) get('gasEnqueue')(L, pos, L.t + 1)
          get('gasWakeAround')(L, pos, L.t + 1)
          break
        }
        case 'wake': get('gasEnqueue')(L, pos, L.t); break
        case 'break': H.handlers.broken({ block: { level: L, pos } }); L.setBlock(pos, H.AIR, 3); break
        case 'place': { const st = N.stateOf(p.slice(6).join(' ')); note(st); L.setBlock(pos, st, 3); H.handlers.placed({ block: { level: L, pos } }); break }
        case 'set': { const st = p[6] === 'minecraft:air' ? H.AIR : N.stateOf(p.slice(6).join(' ')); note(st); L.setBlock(pos, st, 3); break }
        case 'random': g.faetouchedGasInbox.add(new H.SimpleEntry(L, pos)); break
        case 'hold': dimMap(g.faetouchedGasHeld, L, () => new H.HashMap()).put(pos, Number(p[6])); break
        case 'pipe': {
          const byPos = dimMap(g.faetouchedGasPipe, L, () => new H.HashMap())
          let m = byPos.get(pos)
          if (!m) { m = new H.HashMap(); byPos.put(pos, m) }
          const fluid = ctx.Fluid.getType('faetouched:' + p[6])
          m.put(fluid, Number(m.get(fluid) || 0) + Number(p[7]))
          break
        }
        case 'explode': L.explode(null, null, null, pos.x + 0.5, pos.y + 0.5, pos.z + 0.5, Number(p[6]), p[7] === 'true', p[8]); break
        default: throw new Error('record: unknown action in ' + s.id + ': ' + line)
      }
    }
    const queued = L => { const t = g.faetouchedGasQueues.get(L.getDimension()); let n = 0; if (t) { const it = t.entrySet().iterator(); while (it.hasNext()) n += it.next().getValue().size() } return n }
    const byTick = {}
    s.actions.forEach(a => { const t = Number(a.split(' ')[0]); (byTick[t] = byTick[t] || []).push(a) })
    const lastAction = Math.max(...Object.keys(byTick).map(Number))
    const server = { getAllLevels: () => { let i = 0; return { iterator: () => ({ hasNext: () => i < levels.length, next: () => levels[i++] }) } }, getPlayerList: () => ({ getPlayers: () => ({ size: () => 0, get: () => null }) }) }

    H.setSeed(s.seed)
    const ticks = []
    let drawsBefore = 0
    let n = 0
    const last = levels.map(L => new Map(L.grid)) // each level as the last recorded tick left it
    const cellOf = kk => { const [x, y, z] = kk.split(',').map(Number); return { x, y, z } }
    const order = (a, b) => a.i - b.i || a.c.y - b.c.y || a.c.z - b.c.z || a.c.x - b.c.x
    // Cells whose state differs between two copies of every level, lowest first, as "x y z state" lines.
    const diff = (from, to, keep) => {
      const out = []
      to.forEach((m, i) => { for (const kk of new Set([...from[i].keys(), ...m.keys()])) { const a = from[i].get(kk) || H.AIR; const b = m.get(kk) || H.AIR; if (a !== b && (!keep || keep(b))) out.push({ i, c: cellOf(kk), st: b }) } })
      return lines(out)
    }
    const lines = out => out.sort(order).map(e => { note(e.st); return (e.i ? '#' + e.i + ' ' : '') + [e.c.x, e.c.y, e.c.z].join(' ') + ' ' + N.nameOf(e.st) })
    while (n < s.ticks) {
      n++
      updates = 0; fired = []
      levels.forEach(L => { L.log = []; L.events = []; L.explosions = []; L.particles = [] })
      const stages = levels.map(L => (L.agri ? [...L.agri].map(e => e[1].stage).join() : ''))
      ;(byTick[n] || []).forEach(act)
      levels.forEach(L => { L.t++ })
      H.handlers.tick({ server })
      const e = { n }
      if (updates) e.updates = updates
      if (H.draws() !== drawsBefore) e.draws = H.draws() - drawsBefore
      drawsBefore = H.draws()
      if (fired.length) e.fired = fired
      const set = []
      levels.forEach((L, i) => {
        for (const kk of new Set(L.log.map(w => w[0]))) {
          const st = L.grid.get(kk) || H.AIR
          if (st === (last[i].get(kk) || H.AIR)) continue
          set.push({ i, c: cellOf(kk), st })
          if (st === H.AIR) last[i].delete(kk); else last[i].set(kk, st)
        }
      })
      if (set.length) e.set = lines(set)
      const each = (key, f) => { const o = levels.flatMap((L, i) => L[key].map(v => (i ? '#' + i + ' ' : '') + f(v))); if (o.length) e[key] = o }
      each('events', v => [Math.floor(v.x), Math.floor(v.y), Math.floor(v.z), v.id].join(' '))
      each('explosions', v => [Math.floor(v.x), Math.floor(v.y), Math.floor(v.z), v.props.strength, v.props.causesFire, v.props.mode].join(' '))
      each('particles', v => [Math.floor(v.args[2]), Math.floor(v.args[3]), Math.floor(v.args[4]), v.args[0], v.args[8]].join(' '))
      levels.forEach((L, i) => { if (L.agri && [...L.agri].map(x => x[1].stage).join() !== stages[i]) e.crops = [...L.agri].map(x => x[0].split(',').join(' ') + ' ' + x[1].stage) })
      if (Object.keys(e).length > 1) ticks.push(e)
      if (n >= lastAction && levels.every(L => queued(L) === 0) && g.faetouchedGasInbox.isEmpty()) break
    }
    if (levels.some(L => L.badWrites || L.drops)) throw new Error('record: ' + s.id + ' wrote no state, or dropped items')
    if (warnings.length) throw new Error('record: ' + s.id + ' made the script warn: ' + warnings.join(' | '))

    const gas = {}
    levels.forEach(L => L.cells().forEach(c => { const k = N.nameOf(L.grid.get([c.x, c.y, c.z].join(','))).split(':')[0]; gas[k] = (gas[k] || 0) + c.L }))
    const empty = levels.map(() => new Map())
    const end = {
      ticks: n, queued: levels.map(queued).reduce((a, b) => a + b, 0), draws: H.draws(), gas,
      cells: diff(empty, levels.map(L => L.grid), st => !!st.layers),
      blocks: diff(before, levels.map(L => L.grid), st => !st.layers).filter(l => !/ minecraft:air$/.test(l))
    }
    if (refused.length) end.refused = refused
    const pipes = levels.flatMap((L, i) => { const m = g.faetouchedGasPipe.get(L.getDimension()); const o = []; if (m) { const it = m.entrySet().iterator(); while (it.hasNext()) { const e = it.next(); const f = e.getValue().entrySet().iterator(); while (f.hasNext()) { const x = f.next(); o.push((i ? '#' + i + ' ' : '') + [e.getKey().x, e.getKey().y, e.getKey().z].join(' ') + ' ' + String(x.getKey().__key()).split(':')[1] + ' ' + x.getValue()) } } } return o })
    if (pipes.length) end.pipes = pipes

    const x = s.expect || {}
    const problems = []
    ;(x.fires || []).forEach(id => { if (!total[id]) problems.push(id + ' never fired') })
    ;(x.never || []).forEach(id => { if (total[id]) problems.push(id + ' fired, ' + total[id] + ' times') })
    if (x.drained !== undefined && x.drained !== (end.queued === 0)) problems.push('the queue ended with ' + end.queued + ' cells after ' + n + ' ticks')
    return {
      problems,
      trace: {
        id: s.id, about: s.about, seed: s.seed, reactions: s.reactions !== false, ticks: s.ticks,
        levels: s.levels.map(d => { const o = {}; Object.keys(d).forEach(k => { if (k !== 'filled' && d[k] !== undefined) o[k] = d[k] }); return o }),
        palette: Object.fromEntries([...palette].sort((a, b) => (a[0] < b[0] ? -1 : 1))),
        actions: s.actions, rules: total, record: ticks, end
      }
    }
  } finally { console.warn = keepWarn }
}

// JSON with one line per tick, so a change shows as the ticks it touches.
function text(traces) {
  const j = JSON.stringify
  return '[\n' + traces.map(t => {
    const head = Object.keys(t).filter(k => k !== 'record' && k !== 'end').map(k => '  ' + j(k) + ': ' + j(t[k]))
    return '{\n' + head.join(',\n') + ',\n  "record": [\n' + t.record.map(e => '    ' + j(e)).join(',\n') + '\n  ],\n  "end": ' + j(t.end) + '\n}'
  }).join(',\n') + '\n]\n'
}

function tables(H) {
  const s = H.startup
  return JSON.stringify({ gases: s.faetouchedGases, reactions: s.faetouchedGasReactions, bleach: s.faetouchedGasBleach }, null, 1) + '\n'
}

function index(all, H) {
  const rules = {}
  Object.keys(RULES).forEach(n => {
    const id = RULES[n]
    const inTraces = all.filter(t => t.rules[id])
    rules[n] = { id, traces: inTraces.length, firings: inTraces.reduce((a, t) => a + t.rules[id], 0) }
  })
  return JSON.stringify({
    source: { server: sha(harness.SERVER), startup: sha(harness.STARTUP) },
    gases: H.startup.faetouchedGases.length, reactions: H.startup.faetouchedGasReactions.length,
    traces: all.length, ticks: all.reduce((a, t) => a + t.end.ticks, 0), rules
  }, null, 1) + '\n'
}

// One fixture file: its text, its problems and what the index needs of each trace.
function recordFile(scenarios, opts) {
  const problems = []
  const traces = scenarios.map(s => { const r = record(s, opts); r.problems.forEach(p => problems.push(s.id + ': ' + p)); return r.trace })
  return { text: text(traces), problems, all: traces.map(t => ({ id: t.id, rules: t.rules, end: { ticks: t.end.ticks } })) }
}

const planOf = H => files(H.startup.faetouchedGasReactions)

// Every fixture file's text by name, and the problems met. Several worker threads take one file at a time each.
async function recordAll(only) {
  const H = harness.load()
  const plan = planOf(H)
  const names = Object.keys(plan).filter(f => !only || f.includes(only))
  const seen = new Set()
  names.forEach(f => plan[f].forEach(s => { if (seen.has(s.id)) throw new Error('record: two scenarios are named ' + s.id); seen.add(s.id) }))
  const results = {}
  const todo = names.slice()
  const count = Math.min(names.length, Number(process.env.WORKERS) || Math.max(1, Math.min(6, os.cpus().length - 2)))
  await Promise.all(Array.from({ length: count }, () => new Promise((resolve, reject) => {
    const w = new Worker(__filename, { workerData: 'gas-traces' })
    const next = () => { if (todo.length) w.postMessage(todo.shift()); else w.terminate().then(resolve) }
    w.on('message', m => { if (m.error) { w.terminate(); reject(new Error(m.error)); return } results[m.file] = m; next() })
    w.on('error', reject)
    next()
  })))
  const out = {}
  const problems = []
  const all = []
  for (const f of names) { out[f + '.json'] = results[f].text; problems.push(...results[f].problems); all.push(...results[f].all) }
  if (!only) {
    out['tables.json'] = tables(H)
    out['index.json'] = index(all, H)
    for (const n of Object.keys(RULES)) if (!all.some(t => t.rules[RULES[n]])) problems.push(n + ' (' + RULES[n] + ') fires in no trace')
  }
  return { out, problems, all }
}

async function main() {
  const mode = process.argv[2]
  if (mode !== '--write' && mode !== '--check') { console.log('usage: node record.js --write | --check   (ONLY=<text> for some files)'); process.exit(2) }
  const only = process.env.ONLY || null
  const { out, problems, all } = await recordAll(only)
  problems.forEach(p => console.log('PROBLEM ' + p))
  const names = Object.keys(out)
  const held = fs.existsSync(DATA) ? fs.readdirSync(DATA).filter(f => f.endsWith('.json')) : []
  const extra = only ? [] : held.filter(f => !names.includes(f))
  let bad = problems.length
  if (mode === '--write') {
    if (bad) { console.log('nothing written'); process.exit(1) }
    fs.mkdirSync(DATA, { recursive: true })
    names.forEach(f => fs.writeFileSync(path.join(DATA, f), out[f]))
  } else {
    for (const f of names) {
      const p = path.join(DATA, f)
      const have = fs.existsSync(p) ? lf(fs.readFileSync(p, 'utf8')) : null
      if (have === out[f]) continue
      bad++
      if (have == null) { console.log('MISSING ' + f); continue }
      const a = have.split('\n')
      const b = out[f].split('\n')
      const i = a.findIndex((l, k) => l !== b[k])
      const id = a.slice(0, i + 1).reverse().find(l => l.startsWith('  "id"')) || ''
      console.log('DIFFERS ' + f + ' line ' + (i + 1) + ' ' + id.trim() + '\n  recorded: ' + String(a[i]).slice(0, 300) + '\n  now:      ' + String(b[i]).slice(0, 300))
    }
    bad += extra.length
  }
  extra.forEach(f => console.log('EXTRA ' + f + ' is in data/ but no scenario makes it'))
  const bytes = names.reduce((a, f) => a + Buffer.byteLength(out[f]), 0)
  console.log((mode === '--write' ? 'wrote ' : 'compared ') + names.length + ' files, ' + all.length + ' traces, ' + all.reduce((a, t) => a + t.end.ticks, 0) + ' ticks, ' + Math.round(bytes / 1024) + ' KB; ' + bad + ' problems')
  process.exit(bad ? 1 : 0)
}

if (!isMainThread && workerData === 'gas-traces') {
  const plan = planOf(harness.load())
  parentPort.on('message', f => { try { parentPort.postMessage(Object.assign({ file: f }, recordFile(plan[f]))) } catch (err) { parentPort.postMessage({ file: f, error: err.stack }) } })
} else if (require.main === module) main().catch(err => { console.error(err.stack); process.exit(1) })
module.exports = { record, planOf, text }
