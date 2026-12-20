// Tests tools/market-sim.js and the market rules it loads from
// prototypes/stock-demand/server_scripts/market_core.js. Everything here is
// arithmetic on made-up numbers: nothing was run in game.
// Run with: node tools/test-market-sim.js
const assert = require('assert')
const fs = require('fs')
const path = require('path')
const sim = require('./market-sim')

const core = sim.loadCore()
const near = (a, b, what, eps = 1e-6) => assert.ok(Math.abs(a - b) < eps, `${what}: ${a} is not ${b}`)
let count = 0
const test = (name, fn) => {
  try {
    fn()
    count++
  } catch (e) {
    e.message = `${name}: ${e.message}`
    throw e
  }
}

// Feeds `rate` items a second for `seconds`, from time `from`. Returns the last reading.
function feed(p, s, from, seconds, rate, price = 1000) {
  let last = null
  let paid = 0
  let taken = 0
  for (let t = from; t < from + seconds; t++) {
    last = core.sample(p, s, t, rate, price, 0)
    paid += last.spurs
    taken += last.accepted
  }
  return { last, paid, taken }
}

test('the rules file is plain enough for Rhino', () => {
  const text = fs.readFileSync(path.join(__dirname, '..', 'prototypes', 'stock-demand', 'server_scripts', 'market_core.js'), 'utf8')
  const code = text.split('\n').filter((l) => !l.trim().startsWith('//')).join('\n')
  for (const [bad, what] of [[/=>/, 'arrow function'], [/\bclass\b/, 'class'], [/\.\.\./, 'spread'], [/\?\./, 'optional chaining'], [/\?\?/, 'nullish'], [/`/, 'template text'], [/\b(let|const)\b/, 'let or const'], [/\brequire\(/, 'require']]) {
    assert.ok(!bad.test(code), `market_core.js uses ${what}`)
  }
  assert.match(text, /^\/\/ priority: 100/)
})

test('steps: rate, price, hold and baseline', () => {
  const p = core.params({ baseRate: 2, rate: { type: 'geometric', factor: 2 }, price: { type: 'linear', add: 0.5 }, holdSeconds: 100, holdGrowth: 2 })
  near(core.capAt(p, 1), 2, 'cap 1')
  near(core.capAt(p, 4), 16, 'cap 4')
  near(core.priceMult(p, 1), 1, 'price 1')
  near(core.priceMult(p, 3), 2, 'price 3')
  near(core.holdAt(p, 3), 400, 'hold 3')
  near(core.floorAt(p, 1), 0, 'no baseline at step 1')
  near(core.floorAt(p, 3), 4, 'baseline is the previous cap')
  p.floor = 'current'
  near(core.floorAt(p, 3), 8, 'baseline is the current cap')
  p.floor = 0.5
  near(core.floorAt(p, 3), 4, 'baseline is a share of the cap')
  near(core.grow({ type: 'table', values: [1, 3, 7] }, 2), 3, 'table')
  near(core.grow({ type: 'table', values: [1, 3, 7] }, 9), 7, 'a table repeats its last value')
})

test('a window takes its budget and no more', () => {
  const p = core.params({ windowSeconds: 10, holdSeconds: 1e9 })
  const s = core.newState()
  const a = core.sample(p, s, 0, 500, 1000, 0)
  assert.strictEqual(a.accepted, 10)
  assert.strictEqual(a.spurs, 10)
  assert.strictEqual(core.sample(p, s, 5, 500, 1000, 0).accepted, 0, 'the window is spent')
  assert.strictEqual(core.sample(p, s, 10, 500, 1000, 0).accepted, 10, 'the next window opens')
  const slow = core.params({ baseRate: 0.01, windowSeconds: 10 })
  assert.strictEqual(core.windowBudget(slow, 1), 1, 'a window always takes at least one item')
})

test('holding the cap steps up, and pays the higher price', () => {
  const p = core.params({ windowSeconds: 10, holdSeconds: 30, price: { type: 'geometric', factor: 2 } })
  const s = core.newState()
  const r = feed(p, s, 0, 31, 5)
  assert.strictEqual(r.last.step, 2)
  assert.deepStrictEqual(r.last.events, ['up'])
  assert.strictEqual(r.last.accepted, 5, 'the new cap is 2 a second, 20 a window')
  assert.strictEqual(r.last.spurs, 10)
  assert.strictEqual(s.ups, 1)
})

test('tolerance: a window just short still counts as full', () => {
  const p = core.params({ windowSeconds: 10, holdSeconds: 10, tolerance: 0.1 })
  const s = core.newState()
  core.sample(p, s, 0, 9, 1000, 0)
  assert.strictEqual(core.sample(p, s, 10, 0, 1000, 0).step, 2, '9 of 10 is full')
  const t = core.newState()
  core.sample(p, t, 0, 8, 1000, 0)
  assert.strictEqual(core.sample(p, t, 10, 0, 1000, 0).step, 1, '8 of 10 is not')
})

test('under the baseline: reset, or drop one step', () => {
  const up = (onMiss, floor) => {
    const p = core.params({ windowSeconds: 10, holdSeconds: 10, onMiss, floor })
    const s = core.newState()
    // Three full windows; the third closes at second 30 and makes it step 4
    // (cap 8 a second, 80 a window, baseline 4), with `offered` in the new window.
    return (offered) => {
      const s = core.newState()
      feed(p, s, 0, 30, 100)
      const at30 = core.sample(p, s, 30, offered, 1000, 0)
      assert.strictEqual(at30.step, 4)
      assert.deepStrictEqual(at30.events, ['up'])
      return { s, next: core.sample(p, s, 40, 0, 1000, 0) }
    }
  }
  const fall = up('reset', 'previous')(0).next
  assert.strictEqual(fall.step, 1)
  assert.deepStrictEqual(fall.events, ['miss'])
  assert.strictEqual(up('drop', 'previous')(0).next.step, 3, 'drop loses one step')
  // 5 a second, between the baseline and the cap: the step is kept, the time held is lost.
  const kept = up('reset', 'previous')(50)
  assert.strictEqual(kept.next.step, 4)
  assert.deepStrictEqual(kept.next.events, [])
  assert.strictEqual(kept.s.held, 0)
  assert.strictEqual(up('reset', 'current')(50).next.step, 1, 'with the current cap as baseline, the same window is a fall')
})

test('the top step holds', () => {
  const p = core.params({ windowSeconds: 10, holdSeconds: 10, maxStep: 3 })
  const s = core.newState()
  feed(p, s, 0, 200, 1000)
  assert.strictEqual(s.step, 3)
  assert.strictEqual(s.misses, 0)
})

test('a gap: pause keeps the step, reset loses it, decay loses some', () => {
  const after = (gap, away) => {
    const p = core.params({ windowSeconds: 10, holdSeconds: 10, gap, decaySeconds: 100 })
    const s = core.newState()
    feed(p, s, 0, 41, 1000)
    assert.strictEqual(s.step, 5)
    return core.sample(p, s, 40 + away, 1000, 1000, 0)
  }
  assert.strictEqual(after('pause', 5000).step, 5)
  assert.deepStrictEqual(after('pause', 5000).events, [])
  assert.strictEqual(after('reset', 5000).step, 1)
  assert.deepStrictEqual(after('reset', 5000).events, ['gap-reset'])
  assert.strictEqual(after('decay', 250).step, 3)
  assert.strictEqual(after('decay', 5000).step, 1)
  assert.strictEqual(after('reset', 10).step, 6, 'one window of silence is not a gap: the full window before it still counts')
})

test('pay: fractions of a spur carry over', () => {
  const p = core.params({ windowSeconds: 10, holdSeconds: 1e9, baseRate: 1 })
  const s = core.newState()
  let paid = 0
  for (let t = 0; t < 100; t += 10) paid += core.sample(p, s, t, 10, 250, 0).spurs // 10 items at a quarter spur
  assert.strictEqual(paid, 25)
  near(s.carry, 0, 'carry')
  const one = core.newState()
  assert.strictEqual(core.sample(p, one, 0, 3, 250, 0).spurs, 0)
  near(one.carry, 750, 'three quarters wait')
})

test('saturation lowers the price inside a period and starts again in the next', () => {
  const p = core.params({ windowSeconds: 10, holdSeconds: 1e9, baseRate: 10, saturation: { shape: 'hyperbolic', quota: 100, floor: 0.25 } })
  near(core.saturationMult(p, 0), 1, 'fresh')
  near(core.saturationMult(p, 100), 0.5, 'at the quota')
  near(core.saturationMult(p, 100000), 0.25, 'never under the floor')
  const s = core.newState()
  const first = core.sample(p, s, 0, 100, 1000, 0).spurs
  const second = core.sample(p, s, 10, 100, 1000, 0).spurs
  assert.strictEqual(first, 75) // mean of 1 and 0.5
  assert.ok(second < first)
  assert.strictEqual(core.sample(p, s, 20, 100, 1000, 1).spurs, 75, 'a new period')
  near(core.saturationMult(core.params(), 5000), 1, 'off by default')
})

test('rotation: the same for everyone, never one good twice, heavier goods more often', () => {
  const pool = [{ id: 'a', weight: 6 }, { id: 'b', weight: 3 }, { id: 'c', weight: 1 }, { id: 'd', weight: 0 }]
  const one = core.rotation(pool, 'seed', 7, 2)
  assert.deepStrictEqual(core.rotation(pool.slice().reverse(), 'seed', 7, 2), one, 'the order of the file does not matter')
  assert.strictEqual(new Set(one).size, 2)
  assert.deepStrictEqual(core.rotation(pool, 'seed', 0, 9).slice().sort(), ['a', 'b', 'c'], 'a weight of 0 is never picked')
  let differ = 0
  for (let period = 0; period < 50; period++) if (String(core.rotation(pool, 'seed', period, 1)) !== String(core.rotation(pool, 'other', period, 1))) differ++
  assert.ok(differ > 5, 'another seed gives another order')
  const st = sim.rotationStats(core, pool, 'seed', 4000, 1)
  const shown = Object.fromEntries(st.rows.map((r) => [r.id, r.shown]))
  near(shown.a, 0.6, 'a', 0.04)
  near(shown.b, 0.3, 'b', 0.04)
  near(shown.c, 0.1, 'c', 0.03)
  assert.strictEqual(shown.d, 0)
  assert.strictEqual(st.first.length, 10)
})

test('coins: the fewest for a sum', () => {
  assert.deepStrictEqual(core.coins(4096 + 2 * 64 + 9), [['sun', 1], ['cog', 2], ['bevel', 1], ['spur', 1]])
  assert.deepStrictEqual(core.coins(0), [])
  assert.strictEqual(core.coins(123456).reduce((a, [name, n]) => a + n * core.COINS.find((c) => c[0] === name)[1], 0), 123456)
})

test('the ladder and the yardstick', () => {
  const rows = sim.ladder(core, {})
  assert.strictEqual(rows.length, 8)
  assert.strictEqual(rows[2].stockToReach, 1800) // 600 s at 1, then 600 s at 2
  near(rows[1].perHour, 2 * 3600 * 1.25, 'step 2 at cap')
  assert.strictEqual(sim.ideal(core, {}, 3).step, 3)
  near(sim.ideal(core, {}, 3).perHour, 3 * 3600 * 1.5625, 'step 3, limited by the factory')
  assert.strictEqual(sim.ideal(core, {}, 0.5).step, 1)
  assert.strictEqual(sim.ideal(core, {}, 3.7).step, 4, '3.7 holds a cap of 4 within the tolerance')
})

test('strategies', () => {
  assert.throws(() => sim.strategy('steady'), /takes 1 numbers/)
  assert.throws(() => sim.strategy('nonsense:1'), /unknown strategy/)
  assert.throws(() => sim.strategy('steady:x'), /bad numbers/)
  const day = 24 * 3600
  // A factory that makes less than the first cap never climbs and sells everything.
  const small = sim.simulate(core, {}, sim.strategy('steady:0.5'), 3600)
  assert.strictEqual(small.best, 1)
  assert.strictEqual(small.sold, 1800)
  assert.strictEqual(small.spurs, 1800)
  // No storage: a factory settles on the step it can hold and never falls.
  const lean = sim.simulate(core, {}, sim.strategy('steady:3'), day, { storage: 0 })
  assert.strictEqual(lean.final, 3)
  assert.strictEqual(lean.misses, 0)
  assert.ok(lean.halted > 0, 'what the cap refuses is lost')
  // With storage, the backlog carries it one step too far, again and again.
  const backed = sim.simulate(core, {}, sim.strategy('steady:3'), day)
  assert.ok(backed.misses > 10, `falls: ${backed.misses}`)
  assert.ok(sim.simulate(core, { onMiss: 'drop' }, sim.strategy('steady:3'), day).misses <= 2)
  // A stockpile buys time and nothing else: it ends at step 1 with nothing left.
  const pile = sim.simulate(core, {}, sim.strategy('stockpile:9000'), day, { timeline: true })
  assert.strictEqual(pile.sold, 9000)
  assert.strictEqual(pile.final, 1)
  assert.ok(pile.best >= 4)
  assert.ok(pile.log.some((e) => e.event === 'miss'))
  // Saving up really stops delivering, then really delivers.
  const burst = sim.simulate(core, {}, sim.strategy('burst:3:7200'), day)
  assert.ok(burst.best > backed.best)
  assert.ok(burst.atStep[1] > 3600)
  // Time away is not sampled at all.
  const away = sim.simulate(core, {}, sim.strategy('away:3:14400:3600'), day)
  assert.strictEqual(away.atStep.reduce((a, b) => a + b, 0), day * 0.75)
  assert.strictEqual(sim.simulate(core, {}, sim.strategy('outage:3:3600:600'), day).made, 3 * day * (5 / 6))
})

test('what the simulator is for: tricks against steady delivery', () => {
  const day = 24 * 3600
  // A flat price leaves nothing to gain by saving up.
  const flat = sim.score(core, { price: { type: 'geometric', factor: 1 } }, 3, day)
  // (A point or two is left: the hoard has no storage limit, so it sells items the steady factory had to stop making.)
  assert.ok(flat.burst <= 1.03, `flat price, burst ${flat.burst}`)
  near(sim.simulate(core, { price: { type: 'geometric', factor: 1 } }, sim.strategy('burst:3:7200'), day).perItem, 1, 'every item sells for the same')
  // A rising price pays for it.
  assert.ok(sim.score(core, {}, 3, day).burst > 1.2)
  // Pausing the intake keeps the step; resetting on a gap takes most of that away.
  const paused = sim.score(core, { gap: 'pause' }, 3, day).pause
  const reset = sim.score(core, { gap: 'reset' }, 3, day).pause
  assert.ok(paused > 2 && reset < paused / 1.5, `pause ${paused}, reset ${reset}`)
  const rows = sim.sweep(core, {}, [['floor', ['previous', 'current']], ['price.factor', [1, 1.5]]], 3, 3600)
  assert.strictEqual(rows.length, 4)
  assert.deepStrictEqual(rows[3].set, { floor: 'current', 'price.factor': 1.5 })
})

test('setPath', () => {
  const o = { rate: { type: 'geometric', factor: 2 } }
  sim.setPath(o, 'rate.factor', 3)
  sim.setPath(o, 'saturation.quota', 5)
  assert.deepStrictEqual(o, { rate: { type: 'geometric', factor: 3 }, saturation: { quota: 5 } })
})

console.log(`market-sim tests passed (${count})`)
