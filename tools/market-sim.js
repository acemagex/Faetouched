#!/usr/bin/env node
// Stock Demand simulator: tunes the rate ratchet before anything is built.
//
// It runs the market's own rules, loaded from the prototype's script
// (prototypes/stock-demand/server_scripts/market_core.js), against ways of
// playing: an honest factory, a stockpile, saving up and dumping, breakdowns,
// time away, and pausing the intake to refill.
//
//   node tools/market-sim.js ladder                      each step: rate, price, hold, what it costs to reach
//   node tools/market-sim.js run <strategy>              one way of playing, in detail
//   node tools/market-sim.js compare --rate 3            the standard strategies for a factory of that rate
//   node tools/market-sim.js sweep --vary floor=previous,current --vary price.factor=1.1,1.25,1.5
//   node tools/market-sim.js rotation --pool <file>      the goods each period, and how often each comes up
//   node tools/market-sim.js goods --data <main folder>  candidate goods from the recipe graph, deepest chains first
//        (--top N, --items a,b for chosen items, --all to keep marked ones, --fixed as if the loops were closed)
//
// Options for every ratchet command: --params <file.json>, --set key=value
// (repeatable, dots for nesting: --set rate.factor=1.5), --hours N (default
// 24), --price <thousandths of a spur per item at step 1> (default 1000),
// --storage N (items an honest factory can hold back before it stops, default
// 1728, one intake's worth).
//
// Strategies (rates in items per second, times in seconds):
//   steady:R                 a factory making R, delivering all of it
//   stockpile:S              S items saved up and no production
//   stocked:S:R              S items saved up, then a factory making R
//   burst:R:T                a factory making R that saves for T, then delivers everything, again and again
//   outage:R:EVERY:LENGTH    a factory making R that stops for LENGTH every EVERY (a jam)
//   away:R:EVERY:LENGTH      the same, but the intake is not ticking either (logged off, chunk unloaded)
//   pause:R:LOW:HIGH         a factory making R; the intake is taken away under LOW items saved, put back at HIGH
'use strict'
const fs = require('fs')
const path = require('path')
const vm = require('vm')

const CORE_FILE = path.join(__dirname, '..', 'prototypes', 'stock-demand', 'server_scripts', 'market_core.js')

/** The market's rules, from the same file the game would load. */
function loadCore(file = CORE_FILE) {
  // Compiled as a function of `global`, in this context, so what it returns are ordinary arrays and objects.
  const scope = {}
  vm.compileFunction(fs.readFileSync(file, 'utf8'), ['global'], { filename: file })(scope)
  if (!scope.MarketCore) throw new Error(`${file} did not set global.MarketCore`)
  return scope.MarketCore
}

// ----- Strategies -----

/** Parses "name:a:b" into a strategy: per second, what is made and whether the intake ticks and is fed. */
function strategy(text) {
  const [name, ...raw] = String(text).split(':')
  const n = raw.map(Number)
  if (n.some((x) => !Number.isFinite(x) || x < 0)) throw new Error(`bad numbers in strategy ${text}`)
  const need = (count) => {
    if (n.length !== count) throw new Error(`strategy ${name} takes ${count} numbers, got ${n.length}: ${text}`)
  }
  switch (name) {
    case 'steady':
      need(1)
      return { text, rate: n[0], stock: 0, make: () => n[0], deliver: () => true, ticking: () => true }
    case 'stockpile':
      need(1)
      return { text, rate: 0, stock: n[0], hoard: true, make: () => 0, deliver: () => true, ticking: () => true }
    case 'stocked':
      need(2)
      return { text, rate: n[1], stock: n[0], hoard: true, make: () => n[1], deliver: () => true, ticking: () => true }
    case 'burst': {
      need(2)
      let dumping = false
      return {
        text, rate: n[0], stock: 0, hoard: true, make: () => n[0], ticking: () => true,
        deliver: (t, buffer, sinceStart) => {
          if (!dumping && sinceStart.saved >= n[1]) dumping = true
          if (dumping && buffer < Math.max(1, 2 * n[0])) {
            dumping = false
            sinceStart.saved = 0
          }
          if (!dumping) sinceStart.saved++
          return dumping
        },
      }
    }
    case 'outage':
    case 'away': {
      need(3)
      if (!(n[1] > 0)) throw new Error(`${name} needs EVERY above 0`)
      const down = (t) => t % n[1] >= n[1] - n[2]
      return { text, rate: n[0], stock: 0, make: (t) => (down(t) ? 0 : n[0]), deliver: () => true, ticking: (t) => name === 'outage' || !down(t) }
    }
    case 'pause': {
      need(3)
      let present = false
      return {
        text, rate: n[0], stock: 0, hoard: true, make: () => n[0], deliver: () => true,
        ticking: (t, buffer) => {
          if (present && buffer < n[1]) present = false
          else if (!present && buffer >= n[2]) present = true
          return present
        },
      }
    }
    default:
      throw new Error(`unknown strategy ${name} (steady, stockpile, stocked, burst, outage, away, pause)`)
  }
}

/**
 * Plays one strategy for `seconds`, one reading a second. Returns the totals.
 * opts: priceMilli (default 1000), periodSeconds (saturation period, default
 * 1200), intake (items the intake holds, default 1728), storage (items a
 * factory can hold back before it stops, default 1728; strategies that hoard
 * on purpose have no limit), timeline (keep a log).
 */
function simulate(core, params, strat, seconds, opts = {}) {
  const p = core.params(params)
  const s = core.newState()
  const priceMilli = opts.priceMilli ?? 1000
  const periodSeconds = opts.periodSeconds ?? 1200
  const intake = opts.intake ?? 1728
  const storage = strat.hoard ? Infinity : (opts.storage ?? 1728)
  let halted = 0
  let buffer = strat.stock
  let made = strat.stock
  let frac = 0
  let sold = 0
  let spurs = 0
  let stepSeconds = 0
  const atStep = []
  const log = []
  const memo = { saved: 0 }
  for (let t = 0; t < seconds; t++) {
    frac += strat.make(t)
    const whole = Math.floor(frac + 1e-9)
    frac -= whole
    buffer += whole
    made += whole
    if (!strat.ticking(t, buffer)) {
      if (buffer > storage) {
        halted += buffer - storage
        buffer = storage
      }
      continue
    }
    const offered = strat.deliver(t, buffer, memo) ? Math.min(buffer, intake) : 0
    const r = core.sample(p, s, t, offered, priceMilli, Math.floor(t / periodSeconds))
    buffer -= r.accepted
    if (buffer > storage) {
      halted += buffer - storage
      buffer = storage
    }
    sold += r.accepted
    spurs += r.spurs
    stepSeconds += r.step
    atStep[r.step] = (atStep[r.step] ?? 0) + 1
    if (opts.timeline) for (const e of r.events) log.push({ t, event: e, step: r.step })
  }
  const ticked = atStep.reduce((a, b) => a + (b ?? 0), 0)
  return {
    strategy: strat.text, seconds, made, sold, left: buffer, halted, spurs,
    perItem: sold ? spurs / sold : 0, perHour: spurs / (seconds / 3600),
    meanStep: ticked ? stepSeconds / ticked : 1, best: s.best, final: s.step, ups: s.ups, misses: s.misses,
    atStep: atStep.map((x) => x ?? 0), log,
  }
}

/** The ladder: what each step asks and pays. Stock to reach = items a pure stockpile must burn to arrive there. */
function ladder(core, params, priceMilli = 1000) {
  const p = core.params(params)
  const rows = []
  let stock = 0
  let time = 0
  for (let step = 1; step <= p.maxStep; step++) {
    const cap = core.capAt(p, step)
    const hold = core.holdAt(p, step)
    rows.push({
      step, cap, floor: core.floorAt(p, step), priceMult: core.priceMult(p, step), hold,
      perHour: (cap * 3600 * priceMilli * core.priceMult(p, step)) / 1000, stockToReach: Math.round(stock), timeToReach: time,
    })
    stock += cap * hold
    time += hold
  }
  return rows
}

/**
 * What a factory making `rate` would earn per hour sitting at the highest step
 * whose baseline it can hold, with no climbing and no falls: the yardstick.
 */
function ideal(core, params, rate, priceMilli = 1000) {
  const p = core.params(params)
  let step = 1
  while (step < p.maxStep && core.capAt(p, step) * (1 - p.tolerance) <= rate + 1e-9) step++
  return { step, perHour: (Math.min(rate, core.capAt(p, step)) * 3600 * priceMilli * core.priceMult(p, step)) / 1000 }
}

/** The standard set of strategies for a factory making `rate`, each against plain steady delivery. */
function compare(core, params, rate, seconds, opts = {}) {
  const p = core.params(params)
  const hold = p.holdSeconds
  const texts = [
    `steady:${rate}`,
    `stocked:${Math.round(rate * 3600)}:${rate}`,
    `burst:${rate}:${hold}`,
    `burst:${rate}:${hold * 4}`,
    `burst:${rate}:${hold * 12}`,
    `outage:${rate}:3600:60`,
    `outage:${rate}:3600:600`,
    `away:${rate}:14400:3600`,
    `pause:${rate}:${Math.round(rate * 60)}:${Math.round(rate * hold * 4)}`,
  ]
  const rows = texts.map((t) => simulate(core, params, strategy(t), seconds, opts))
  const base = rows[0].spurs || 1
  for (const r of rows) r.vsSteady = r.spurs / base
  return rows
}

/** One score line for a parameter set: what honest play earns and what each trick or mishap does to it. */
function score(core, params, rate, seconds, opts = {}) {
  const rows = compare(core, params, rate, seconds, opts)
  const by = (prefix) => rows.filter((r) => r.strategy.startsWith(prefix))
  const steady = rows[0]
  return {
    steadyPerHour: steady.perHour, steadyMeanStep: steady.meanStep, steadyMisses: steady.misses,
    idealStep: ideal(core, params, rate, opts.priceMilli).step, ofIdeal: steady.perHour / ideal(core, params, rate, opts.priceMilli).perHour,
    stocked: by('stocked')[0].vsSteady,
    burst: Math.max(...by('burst').map((r) => r.vsSteady)),
    jam1m: by('outage')[0].vsSteady, jam10m: by('outage')[1].vsSteady,
    away: by('away')[0].vsSteady, pause: by('pause')[0].vsSteady,
  }
}

/** Every combination of the varied keys. vary: [[key, [values]], ...]. */
function sweep(core, params, vary, rate, seconds, opts = {}) {
  const out = []
  const walk = (i, over) => {
    if (i === vary.length) {
      const merged = JSON.parse(JSON.stringify(params ?? {}))
      for (const [k, v] of Object.entries(over)) setPath(merged, k, v)
      out.push({ set: { ...over }, ...score(core, merged, rate, seconds, opts) })
      return
    }
    for (const v of vary[i][1]) walk(i + 1, { ...over, [vary[i][0]]: v })
  }
  walk(0, {})
  return out
}

/** How often each good of a pool comes up over many periods, against its weight. */
function rotationStats(core, pool, seedText, periods, slots) {
  const seen = new Map(pool.map((g) => [g.id, 0]))
  const first = []
  for (let period = 0; period < periods; period++) {
    const picks = core.rotation(pool, seedText, period, slots)
    if (period < 10) first.push(picks)
    for (const id of picks) seen.set(id, seen.get(id) + 1)
  }
  const total = pool.reduce((a, g) => a + Math.max(0, g.weight), 0)
  return { first, rows: pool.map((g) => ({ id: g.id, weight: g.weight, share: g.weight / total, shown: seen.get(g.id) / periods })) }
}

// ----- Candidate goods, from the recipe graph -----

/**
 * Ranks what could be a market good: reachable, deep chains first, with the
 * exploit loops marked. Depth is the shortest way to a first one, so an item
 * that also turns up in a chest or as a drop has depth 0 whatever its recipe. `pack` is recipe-graph.js's loadPack(), `a` its analyse().
 */
function rankGoods(pack, a) {
  const g = pack.graph
  const base = pack.base
  const id = (n) => g.keys[n]
  const inLoop = new Set()
  for (const l of a.gain.loops) for (const s of l.steps) inLoop.add(s.from).add(s.to)
  for (const r of a.recycling) inLoop.add(r.item)
  const uncraft = new Set(a.uncrafting.gains.map((r) => r.item))
  // Fed by a loop: some recipe that can run takes a loop item, or something fed by one.
  const fed = new Set(inLoop)
  const live = g.recipes.filter((r) => base.fired[r.index] >= 0 && r.cost === 1 && !r.src.extras.derived)
  for (let changed = true; changed; ) {
    changed = false
    for (const r of live) {
      if (!r.slots.some((alts) => alts.some((n) => fed.has(n)))) continue
      for (const o of r.outputs) if (!fed.has(o.node)) changed = fed.add(o.node) && true
    }
  }
  const routes = new Map(a.routeCounts.map((r) => [r.n, r]))
  const rows = []
  g.keys.forEach((key, n) => {
    if (!key.startsWith('item:') || !pack.items.has(key.slice(5)) || base.depth[n] < 0) return
    const ns = key.slice(5, key.indexOf(':', 5))
    if (a.variants.has(ns)) return
    const makers = g.producers[n].map((ri) => g.recipes[ri] ?? ri).filter((r) => r && base.fired[r.index] >= 0 && r.cost === 1)
    rows.push({
      item: key.slice(5), depth: base.depth[n], routes: routes.get(n)?.routes ?? makers.length,
      types: [...new Set(makers.map((r) => r.type))].sort(),
      inLoop: inLoop.has(n), loopFed: fed.has(n) && !inLoop.has(n), uncraftGain: uncraft.has(n),
    })
  })
  rows.sort((x, y) => y.depth - x.depth || (x.item < y.item ? -1 : 1))
  return { rows, inLoop: [...inLoop].map(id), fedCount: fed.size, uncraftCount: uncraft.size }
}

// ----- Command line -----

function setPath(obj, key, value) {
  const parts = key.split('.')
  let at = obj
  for (const part of parts.slice(0, -1)) at = at[part] = typeof at[part] === 'object' && at[part] ? at[part] : {}
  at[parts[parts.length - 1]] = value
}

function parseValue(text) {
  try {
    return JSON.parse(text)
  } catch {
    return text
  }
}

function parseArgs(argv) {
  const out = { _: [], set: [], vary: [] }
  for (let i = 0; i < argv.length; i++) {
    const a = argv[i]
    if (a === '--set' || a === '--vary') out[a.slice(2)].push(argv[++i])
    else if (a === '--timeline' || a === '--all' || a === '--fixed') out[a.slice(2)] = true
    else if (a.startsWith('--')) out[a.slice(2)] = argv[++i]
    else out._.push(a)
  }
  return out
}

function readParams(args) {
  const params = args.params ? JSON.parse(fs.readFileSync(args.params, 'utf8')) : {}
  delete params.comment
  for (const s of args.set) {
    const eq = s.indexOf('=')
    if (eq < 1) throw new Error(`--set wants key=value, got ${s}`)
    setPath(params, s.slice(0, eq), parseValue(s.slice(eq + 1)))
  }
  return params
}

const num = (x, d = 2) => (Number.isInteger(x) ? String(x) : x.toFixed(d))
const pct = (x) => `${Math.round(x * 100)}%`

function table(head, rows) {
  const all = [head, ...rows].map((r) => r.map(String))
  const w = head.map((_, c) => Math.max(...all.map((r) => r[c].length)))
  return all.map((r, i) => r.map((cell, c) => cell.padEnd(w[c])).join('  ').trimEnd() + (i === 0 ? '\n' + w.map((x) => '-'.repeat(x)).join('  ') : '')).join('\n')
}

function resultRow(r) {
  return [r.strategy, r.made, r.sold, Math.round(r.spurs), num(r.perItem, 3), Math.round(r.perHour), num(r.meanStep), r.best, r.final, r.ups, r.misses, r.vsSteady === undefined ? '' : pct(r.vsSteady)]
}
const RESULT_HEAD = ['strategy', 'made', 'sold', 'spurs', 'spurs/item', 'spurs/hour', 'mean step', 'best', 'final', 'ups', 'falls', 'vs steady']

async function main() {
  const args = parseArgs(process.argv.slice(2))
  const cmd = args._[0]
  const core = loadCore(args.core)
  const seconds = Math.round(Number(args.hours ?? 24) * 3600)
  const opts = { priceMilli: Number(args.price ?? 1000), periodSeconds: Number(args.period ?? 1200), timeline: !!args.timeline, ...(args.storage !== undefined ? { storage: Number(args.storage) } : {}) }
  if (cmd === 'ladder') {
    const params = readParams(args)
    console.log(table(['step', 'items/s', 'baseline/s', 'price x', 'hold s', 'spurs/hour at cap', 'stock to reach', 'time to reach s'],
      ladder(core, params, opts.priceMilli).map((r) => [r.step, num(r.cap), num(r.floor), num(r.priceMult, 3), Math.round(r.hold), Math.round(r.perHour), r.stockToReach, Math.round(r.timeToReach)])))
  } else if (cmd === 'run') {
    const params = readParams(args)
    const r = simulate(core, params, strategy(args._[1] ?? ''), seconds, opts)
    console.log(table(RESULT_HEAD.slice(0, -1), [resultRow(r).slice(0, -1)]))
    console.log('\nseconds at each step: ' + r.atStep.map((x, i) => (i ? `${i}: ${x}` : null)).filter(Boolean).join(', '))
    if (args.timeline) console.log('\n' + r.log.map((e) => `${String(e.t).padStart(7)}s  ${e.event} -> step ${e.step}`).join('\n'))
  } else if (cmd === 'compare') {
    const params = readParams(args)
    const rate = Number(args.rate ?? 3)
    console.log(table(RESULT_HEAD, compare(core, params, rate, seconds, opts).map(resultRow)))
    const best = ideal(core, params, rate, opts.priceMilli)
    console.log(`
The yardstick: sitting at step ${best.step}, the highest this factory can hold, pays ${Math.round(best.perHour)} spurs an hour.`)
  } else if (cmd === 'sweep') {
    const params = readParams(args)
    const vary = args.vary.map((v) => {
      const eq = v.indexOf('=')
      if (eq < 1) throw new Error(`--vary wants key=v1,v2, got ${v}`)
      return [v.slice(0, eq), v.slice(eq + 1).split(',').map(parseValue)]
    })
    if (!vary.length) throw new Error('sweep needs at least one --vary key=v1,v2')
    const rows = sweep(core, params, vary, Number(args.rate ?? 3), seconds, opts)
    console.log(table([...vary.map((v) => v[0]), 'steady spurs/hour', 'of ideal', 'mean step', 'falls', 'stocked', 'best burst', 'jam 1m/h', 'jam 10m/h', 'away 1h/4h', 'pause trick'],
      rows.map((r) => [...vary.map((v) => r.set[v[0]]), Math.round(r.steadyPerHour), pct(r.ofIdeal), num(r.steadyMeanStep), r.steadyMisses, pct(r.stocked), pct(r.burst), pct(r.jam1m), pct(r.jam10m), pct(r.away), pct(r.pause)])))
    console.log('\nThe last six columns are income against plain steady delivery from the same factory: above 100% the trick pays, below it the mishap costs.')
  } else if (cmd === 'rotation') {
    if (!args.pool) throw new Error('rotation needs --pool <file.json> ({ "goods": [{ "id", "weight" }] })')
    const pool = JSON.parse(fs.readFileSync(args.pool, 'utf8')).goods
    const st = rotationStats(core, pool, String(args.seed ?? '0'), Number(args.periods ?? 1000), Number(args.slots ?? 3))
    st.first.forEach((picks, i) => console.log(`period ${i}: ${picks.join(', ')}`))
    console.log('\n' + table(['good', 'weight', 'share of weight', 'periods shown'], st.rows.map((r) => [r.id, r.weight, pct(r.share), pct(r.shown)])))
  } else if (cmd === 'goods') {
    const graph = require('./recipe-graph.js')
    const pack = await graph.loadPack({ data: args.data })
    const res = rankGoods(pack, graph.analyse(pack))
    const want = args.items ? new Set(args.items.split(',')) : null
    const flag = (r) => [r.inLoop ? 'in a loop' : '', r.loopFed ? 'fed by a loop' : '', r.uncraftGain ? 'uncrafts for gain' : ''].filter(Boolean).join(', ') || '-'
    const row = (r) => [r.item, r.depth, r.routes, r.types.join(' ') || '-', flag(r)]
    // --fixed: as if the loops were closed and the Uncrafting Table off, so only the loop items themselves are left out.
    const made = res.rows.filter((r) => r.depth > 0)
    const clean = made.filter((r) => !r.inLoop && (args.fixed || (!r.loopFed && !r.uncraftGain)))
    const picked = want ? res.rows.filter((r) => want.has(r.item)) : (args.all ? made : clean).slice(0, Number(args.top ?? 40))
    console.log(`export of ${pack.exportedAt ?? 'unknown date'}: ${made.length} made items outside the variant namespaces (depth 1 or more; depth 0 means one can be found, dropped or looted with no recipe); ${clean.length} with no loop mark; ${res.inLoop.length} items in a loop, ${res.fedCount} nodes fed by one, ${res.uncraftCount} items that uncraft for gain.\n`)
    console.log(table(['item', 'depth', 'routes', 'made by', 'loops'], picked.map(row)))
    if (want) for (const w of want) if (!picked.some((r) => r.item === w)) console.log(`${w}: not in the graph's reach (unreachable, not registered, or in a variant namespace)`)
    if (args.json) fs.writeFileSync(args.json, JSON.stringify({ exportedAt: pack.exportedAt, ...res }))
  } else {
    console.error('usage: node tools/market-sim.js ladder|run <strategy>|compare|sweep|rotation|goods  (see the top of this file)')
    process.exit(2)
  }
}

if (require.main === module) {
  main().catch((e) => {
    console.error(e.message)
    process.exit(2)
  })
}

module.exports = { loadCore, strategy, simulate, ladder, ideal, compare, score, sweep, rotationStats, rankGoods, setPath }
