#!/usr/bin/env node
'use strict'
// The throwaway runner of B-225, to find out whether the format holds. Not a tool of the pack.
//   node tree.js check <tree>                     everything wrong with the file, each with its place and its cure
//   node tree.js picture <tree>                   the tree in plain words, for the author
//   node tree.js play <scenario> [--log <file>]   a story told in facts, with what is expected when
//   node tree.js wild <tree> [runs] [ticks]       facts at random: states and doors never come to, dithering, time overrun
//   node tree.js replay <log>                     runs a log's facts again: does the same come out?
//   node tree.js ask <log> <state> <tick>         why it did not go to that state at that tick
const fs = require('fs')
const path = require('path')
const X = require('./expr.js')
const { check, line, interval, SHELF } = require('./check.js')
const { Engine, round } = require('./engine.js')

function load(file) {
  const r = check(file)
  if (r.errors.length) { const e = new Error(`${path.basename(file)} is refused:\n` + r.errors.map((x) => '  ' + x).join('\n')); e.errors = r.errors; throw e }
  return r
}

// ---- a log: every fact that changed, everything the world told, every change of state. Read by people and by replay. ----

const say = (v) => (v === null ? 'none' : v === true ? 'yes' : v === false ? 'no' : String(v))
const unsay = (s) => (s === 'none' ? null : s === 'yes' ? true : s === 'no' ? false : s !== '' && !isNaN(s) ? Number(s) : s)

class Recorder {
  constructor(tree, seed, file) { this.lines = [`tree ${file} seed ${seed}`]; this.was = {}; this.tree = tree }
  tick(t, facts, tells) {
    const diff = Object.entries(facts).map(([k, v]) => [k, say(round(v))]).filter(([k, v]) => this.was[k] !== v)
    diff.forEach(([k, v]) => { this.was[k] = v })
    if (diff.length) this.lines.push(`t=${t} facts ${diff.map(([k, v]) => `${k}=${v}`).join(' ')}`)
    if (Object.keys(tells).length) this.lines.push(`t=${t} world ${JSON.stringify(tells)}`)
  }
}

function again(file, upto = Infinity, each = () => {}) {
  const rows = fs.readFileSync(file, 'utf8').split('\n').filter(Boolean), head = /^tree (\S+) seed (\d+)/.exec(rows[0])
  const { tree } = load(path.resolve(path.dirname(file), head[1]))
  const at = {}, told = []
  let last = 0
  for (const r of rows.slice(1)) {
    const m = /^t=(\d+) (.*)$/.exec(r), t = Number(m[1]), row = at[t] = at[t] || { facts: {}, tells: {} }
    last = Math.max(last, t)
    if (m[2].startsWith('facts ')) for (const p of m[2].slice(6).split(' ')) row.facts[p.slice(0, p.indexOf('='))] = unsay(p.slice(p.indexOf('=') + 1))
    else if (m[2].startsWith('world ')) row.tells = JSON.parse(m[2].slice(6))
    else if (m[2].startsWith('end')) last = t
    else told.push(r)
  }
  const got = []
  const e = new Engine(tree, { seed: Number(head[2]), log: (l) => got.push(l) })
  for (let t = 1; t <= Math.min(last, upto); t++) { const row = at[t] || { facts: {}, tells: {} }; if (row.tells.settle) e.settle(row.tells.settle); e.tick(row.facts, row.tells); each(e, t) }
  return { engine: e, told, got, tree }
}

// ---- a story ----

function play(file, logTo) {
  const story = JSON.parse(fs.readFileSync(file, 'utf8')), treeFile = path.resolve(path.dirname(file), story.tree)
  const { tree } = load(treeFile)
  const seed = story.seed || 1, rec = new Recorder(tree, seed, path.relative(logTo ? path.dirname(logTo) : path.dirname(file), treeFile).split(path.sep).join('/'))
  const running = new Set(), wrong = []
  const host = { start: (k) => running.add(k), stop: (k) => { if (!running.delete(k)) wrong.push(`stopped ${k.type} of ${k.state}, which was not running`) } }
  let e = new Engine(tree, { seed, host, log: (l) => rec.lines.push(l) }), facts = { ...nothing(tree), ...story.facts }
  const end = Math.max(story.end || 0, ...story.steps.map((s) => s.at))
  for (let t = 1; t <= end; t++) {
    const step = story.steps.filter((s) => s.at === t), tells = {}
    for (const s of step) {
      Object.assign(facts, s.facts)
      for (const k of ['fail', 'done', 'lose', 'roll']) if (k in s) tells[k] = s[k]
      if (s.settle) { tells.settle = s.settle; e.settle(s.settle) }
      if (s.save_and_load) { const kept = JSON.parse(JSON.stringify(e.save())); running.clear(); e = Engine.load(tree, kept, { host, log: (l) => rec.lines.push(l) }); e.t = t - 1; for (const l of [e.rests, e.left]) for (const k of Object.keys(l)) l[k] += t - 1 }
    }
    rec.tick(t, facts, tells)
    e.tick(facts, tells)
    for (const s of step) {
      if (s.expect && e.at !== s.expect) wrong.push(`t=${t}: expected ${s.expect}, and it is in ${e.at}`)
      for (const [k, v] of Object.entries(s.holds || {})) if (JSON.stringify(e.holds[k] === undefined ? null : e.holds[k]) !== JSON.stringify(v)) wrong.push(`t=${t}: expected ${k} ${JSON.stringify(v)}, and it is ${JSON.stringify(e.holds[k])}`)
    }
    const want = new Set(e.tasks)
    if (want.size !== running.size || [...want].some((k) => !running.has(k))) wrong.push(`t=${t}: the tasks running are not the active states' own`)
  }
  const changes = rec.lines.filter((l) => / -> /.test(l)).length
  if (story.most_changes && changes > story.most_changes) wrong.push(`changed ${changes} times, and at most ${story.most_changes} were expected`)
  if (story.runs_on && e.tasks.filter((k) => k.type === story.runs_on && k.since <= 10 + 60).length !== 1) wrong.push(`${story.runs_on} was begun anew`)
  rec.lines.push(`t=${end} end`)
  if (logTo) fs.writeFileSync(logTo, rec.lines.join('\n') + '\n')
  return { story, wrong, lines: rec.lines }
}

// every fact as it is with nobody about
function nothing(tree) {
  const f = {}
  for (const n of Object.keys(tree.facts)) if (!SHELF.facts[tree.facts[n].type].own) { const i = tree.names[n]; f[n] = i.is === 'number' ? (i.nobody !== undefined ? i.nobody : i.range ? i.range[0] : 0) : i.is === 'yesno' ? false : i.is === 'one_of' ? i.values[0] : null }
  return f
}

// ---- at random ----

function wild(tree, runs = 200, ticks = 3000) {
  const states = new Set(), doors = new Set(), trouble = {}
  let changes = 0, flickers = 0, sample = null
  const say = (what) => { trouble[what] = (trouble[what] || 0) + 1 }
  for (let run = 1; run <= runs; run++) {
    const dice = new Engine(tree, { seed: run * 7919 })
    const r = () => dice.draw(), facts = nothing(tree), recent = [], times = {}
    let aim = null, aimed = 0
    const calm = run % 3 === 0 ? 0.1 : 1 // every third run is a quiet world, in which things last
    const running = new Set()
    const e = new Engine(tree, { seed: run, host: { slow: run % 4 === 0, start: (k) => running.add(k), stop: (k) => running.delete(k) }, log: (l) => {
      const m = /-> (\S+) because .*?(?:\[([^\]]+\](?:\.of\[\d+\])?|[^\]]+)\])?$/.exec(l)
      if (!m) return
      changes++
      if (m[2]) doors.add(m[2].replace(/(\[\d+)$/, '$1]'))
      recent.push(l)
      if (recent.length > 6) recent.shift()
      const was = times[m[2]] = (times[m[2]] || []).filter((t) => t > e.t - 20).concat(e.t)
      if (m[2] && was.length >= 3) { flickers++; sample = sample || [...recent]; times[m[2]] = [] } // the same door three times in a second
    } })
    for (let t = 1; t <= ticks; t++) {
      for (const [n, f] of Object.entries(tree.facts)) if (!SHELF.facts[f.type].own) { // its own the engine counts
        const i = tree.names[n], about = f.to || f.what || f.at, who = about && (about in facts ? facts[about] : e.memory[about])
        if (about && who == null) facts[n] = nothing(tree)[n]
        else if (SHELF.facts[f.type].rare) { // it is as usual, but for a moment now and then
          const usual = i.nobody === undefined ? null : i.nobody
          if (facts[n] === usual) { if (r() < 0.002 * calm) facts[n] = i.is === 'yesno' ? true : i.is === 'number' ? i.range[0] + r() * (i.range[1] - i.range[0]) : 'it' } else if (r() < 0.05) facts[n] = usual
        }
        else if (i.is === 'number') { const [lo, hi] = i.range || [0, 1], v = facts[n] === i.nobody || r() < 0.01 ? lo + r() * (hi - lo) : facts[n] + (r() - 0.5) * (hi - lo) * 0.05; facts[n] = Math.min(hi, Math.max(lo, v)) }
        else if (i.is === 'yesno') { if (r() < (facts[n] ? 0.03 : 0.004 * calm)) facts[n] = !facts[n] }
        else if (i.is === 'one_of') { if (r() < 0.04 * calm) facts[n] = i.values[Math.floor(r() * i.values.length)] }
        else if (facts[n] == null ? r() < 0.05 * calm : r() < 0.004) facts[n] = facts[n] == null ? 'it' : null
      }
      // a crossing has stages only while it is being made
      const stage = Object.keys(tree.facts).find((n) => tree.facts[n].type === 'stage'), on = e.tasks.find((k) => k.type === 'cross')
      if (stage) facts[stage] = on ? ['lead', 'wind_up', 'air', 'air', 'landing'][Math.min(4, Math.floor((e.t - on.since) / 10))] : 'none'
      // Chance alone seldom lines up three facts, so half the time a door is picked and the facts are bent to open it.
      if (e.at && r() < 0.02) {
        const near = [...tree.anytime, ...line(e.at).flatMap((n) => [...tree.states[n].go, ...(tree.states[n].then || [])])].flatMap((d) => [d, ...(d.of || [])]).filter((d) => d.when)
        aim = near.length ? interval(near[Math.floor(r() * near.length)].when, tree.names, tree.numbers) : null
        aimed = 30
      }
      if (aim && aim !== 'never' && aimed-- > 0) for (const [k, v] of Object.entries(aim)) {
        const n = k.replace(/^has\(|\)$/g, '')
        if (!(n in facts)) continue
        facts[n] = v.is ? (k === n ? v.is[0] : v.is[0] ? 'it' : null) : Math.min(v.hi, v.lo + (v.loOpen ? 0.01 : 0) + r() * Math.max(0, v.hi - v.lo - 0.02))
      }
      const tells = {}
      for (const k of e.tasks) if (!k.ended && !k.paused) { if (k.can_fail && r() < 0.01) tells.fail = { [k.type]: 'by chance' }; else if (k.ends && e.host.slow && r() < 0.02) tells.done = [k.type] }
      const c = Object.keys(e.holds).find((a) => SHELF.aspects[a].can_fail)
      if (c && r() < 0.01) tells.lose = { [c]: 'gone by chance' }
      const before = e.at
      e.tick({ ...facts }, tells)
      states.add(e.at)
      const over = line(e.at).find((n) => tree.states[n].most && e.t - e.entered[n] > tree.states[n].most)
      if (over) say(`${over} went past its "most"`)
      if (running.size !== e.tasks.length) say(`tasks left running after ${before} -> ${e.at}`)
      if (r() < 0.0005) { e.settle('a reload'); if (!tree.states[e.at].stays) say(`settled in ${e.at}, which does not stay`) }
    }
  }
  const all = [...tree.anytime, ...tree.order.flatMap((n) => [...tree.states[n].go, ...(tree.states[n].then || [])])].flatMap((d) => (d.pick ? d.of : [d])).map((d) => d.at)
  return { runs, ticks, changes, trouble, flickers, sample, unseen: tree.order.filter((n) => !tree.states[n].inside.length && !states.has(n)), untaken: all.filter((a) => !doors.has(a)) }
}

// ---- in plain words ----

function picture(tree) {
  const out = [`${tree.creature}: ${tree.says}`, '']
  const plain = (d) => (d.pick ? `${d.pick === 'best' ? 'whichever scores best of' : 'by chance one of'} ${d.of.map((o) => o.to).join(', ')}` : `${d.to}`) + (d.when ? `, when ${X.show(d.when)}` : '')
  if (tree.area) out.push(`Never leaves its area: ${tree.area.radius} blocks round its home, ${tree.area.under !== undefined ? `down to ${tree.area.under} under the surface` : `but for the top ${tree.area.free} of the surface`}. Who is outside it is nobody to it.${tree.fresh ? ' Comes back at full health and begins anew.' : ''}`, '')
  if (tree.anytime.length) out.push('At any time:', ...tree.anytime.map((d) => `  -> ${plain(d)}${tree.order.some((n) => tree.states[n].ignores.includes(d.to)) ? ` (not from ${tree.order.filter((n) => tree.states[n].ignores.includes(d.to)).join(', ')})` : ''}`), '')
  for (const n of tree.order) {
    const s = tree.states[n], pad = '  '.repeat(n.split('.').length - 1)
    const marks = [s.commits && 'cannot be broken off', s.most && `at most ${s.most / 20} s`, s.rest && `then not again for ${s.rest / 20} s`, s.needs && `only if ${X.show(s.needs)}`].filter(Boolean)
    out.push(`${pad}${n.split('.').pop().toUpperCase()}: ${s.says}${marks.length ? ` (${marks.join('; ')})` : ''}`)
    if (s.start) out.push(...s.start.map((d) => `${pad}    begins in ${plain(d)}`))
    s.go.forEach((d) => out.push(`${pad}    -> ${plain(d)}`))
    ;(s.then || []).forEach((d) => out.push(`${pad}    done -> ${plain(d)}`))
    if (s.otherwise) out.push(`${pad}    if it goes wrong -> ${s.otherwise}`)
  }
  out.push('', 'Numbers to turn:', ...Object.entries(tree.notes).map(([n, v]) => `  ${n} = ${v.value}: ${v.says}`))
  return out.join('\n')
}

// ---- why not? ----

function why(log, want, t) {
  const { engine: e, tree } = again(log, t - 1) // the log up to the tick before, then that tick's facts
  e.t = t
  e.no = []
  e.lost = []
  for (const [k, v] of Object.entries(factsAt(log, t))) e.facts[k] = round(v)
  const out = [`t=${t}, in ${e.at}:`], took = e.door()
  for (const [n, list] of [[null, tree.anytime], ...line(e.at).map((m) => [m, tree.states[m].go])]) for (const d of list) for (const o of d.pick ? d.of : [d]) {
    if (o.to !== want && !line(o.to).includes(want)) continue
    const bar = e.bars(o.to)
    if (o.when && !e.ask(o.when, n)) out.push(`  ${o.at} was shut: not ${e.not(o.when, n)}`)
    else if (bar) out.push(`  ${o.at} was open, and refused: ${bar}`)
    else out.push(took.at === o.at ? `  ${o.at} was taken` : `  ${o.at} was open, and ${took.at} came first: to ${took.to} because ${took.why}`)
  }
  if (out.length === 1) out.push(`  no door there leads to ${want}`)
  return out.join('\n')
}
function factsAt(log, t) {
  const f = {}
  for (const r of fs.readFileSync(log, 'utf8').split('\n')) { const m = /^t=(\d+) facts (.*)$/.exec(r); if (m && Number(m[1]) <= t) for (const p of m[2].split(' ')) f[p.slice(0, p.indexOf('='))] = unsay(p.slice(p.indexOf('=') + 1)) }
  return f
}

module.exports = { load, play, wild, picture, again, why, nothing }

if (require.main === module) {
  const [cmd, a, b, c] = process.argv.slice(2)
  try {
    const wants = { check: 1, picture: 1, play: 1, wild: 1, replay: 1, ask: 3 }[cmd]
    if (wants && process.argv.length - 3 < wants) { console.log(`${cmd} wants ${wants === 1 ? 'a file' : 'a log, a state and a tick'}: the first lines of tree.js say how`); process.exitCode = 2 }
    else if (cmd === 'check') { const r = check(a); r.errors.forEach((x) => console.log('wrong  ' + x)); r.warnings.forEach((x) => console.log('look   ' + x)); console.log(r.errors.length ? `refused: ${r.errors.length} wrong` : `good: ${Object.keys(r.tree.states).length} states, ${Object.keys(r.tree.facts).length} facts`); process.exitCode = r.errors.length ? 1 : 0 }
    else if (cmd === 'picture') console.log(picture(load(a).tree))
    else if (cmd === 'play') { const r = play(a, b === '--log' ? c : null); console.log(r.lines.filter((l) => !/ (facts|world) /.test(l)).join('\n')); r.wrong.forEach((w) => console.log('WRONG ' + w)); console.log(r.wrong.length ? 'failed' : 'as told'); process.exitCode = r.wrong.length ? 1 : 0 }
    else if (cmd === 'wild') console.log(JSON.stringify(wild(load(a).tree, Number(b) || 200, Number(c) || 3000), null, 1))
    else if (cmd === 'replay') { const r = again(a), same = r.told.join('\n') === r.got.join('\n'); console.log(same ? `the same ${r.told.length} lines came out` : 'DIFFERENT:\n' + r.told.map((l, i) => (l === r.got[i] ? null : `  log: ${l}\n  now: ${r.got[i]}`)).filter(Boolean).slice(0, 5).join('\n')); process.exitCode = same ? 0 : 1 }
    else if (cmd === 'ask') console.log(why(a, b, Number(c)))
    else { console.log('check, picture, play, wild, replay or ask'); process.exitCode = 2 }
  } catch (e) { if (!e.errors) throw e; console.log(e.message); process.exitCode = 1 }
}
