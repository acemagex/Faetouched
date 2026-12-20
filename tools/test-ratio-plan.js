#!/usr/bin/env node
// Tests for visualizer/src/shared/ratio-plan.ts on small made-up packs (every
// ID here is invented: a:, m:), with the real timing from create-rates.ts.
//   node tools/test-ratio-plan.js
'use strict'
const assert = require('node:assert/strict')
const path = require('node:path')
const { pathToFileURL } = require('node:url')

const item = (id) => ({ kind: 'item', id })
const slot = (x) => (typeof x === 'string' ? { alts: [item(x)] } : Array.isArray(x) ? { ...slot(x[0]), count: x[1] } : x)
const recipe = (id, inputs, outputs, type = 'minecraft:crafting', time) => ({ id, type, serializer: type, inputs: inputs.map(slot), outputs: outputs.map(slot), adapter: 'shaped', extras: {}, inScope: false, ...(time !== undefined ? { time } : {}) })
const source = (...ids) => ids.map((i) => ({ ...recipe(`seed:${i}`, [], [i], 'source:seed'), extras: { cost: 0 } }))

const tests = []
const test = (name, fn) => tests.push([name, fn])
const near = (a, b, what) => assert.ok(Math.abs(a - b) < 1e-6, `${what ?? ''} ${a} is not ${b}`)

async function main() {
  const shared = (f) => import(pathToFileURL(path.join(__dirname, '..', 'visualizer', 'src', 'shared', f)).href)
  const [core, rates, rp] = await Promise.all([shared('recipe-graph.ts'), shared('create-rates.ts'), shared('ratio-plan.ts')])
  const setup = (recipes) => {
    const g = core.buildGraph({ recipes, tags: {} })
    return { g, r: core.reach(g), n: (id) => g.index.get(`item:${id}`) }
  }
  const lineOf = (p, id) => p.lines.find((l) => l.recipe.id === id)

  // ore -(crushing 250 ticks)-> 2 crushed -(milling 100 ticks)-> dust; plate = pressing dust
  const metal = () =>
    setup([
      ...source('a:ore'),
      recipe('a:crush', ['a:ore'], [['a:crushed', 2], { alts: [item('a:nugget')], chance: 0.25 }], 'create:crushing', 250),
      recipe('a:mill', ['a:crushed'], ['a:dust'], 'create:milling', 100),
      recipe('a:press', ['a:dust'], ['a:plate'], 'create:pressing'),
    ])

  test('runs a second follow the recipe quantities down the chain', () => {
    const { g, r, n } = metal()
    const p = rp.plan(g, r, rates, n('a:plate'), 1, { rpm: 256 })
    assert.deepEqual(p.lines.map((l) => l.recipe.id), ['a:press', 'a:mill', 'a:crush'])
    near(lineOf(p, 'a:press').runs, 1)
    near(lineOf(p, 'a:mill').runs, 1)
    near(lineOf(p, 'a:crush').runs, 0.5) // two crushed a run
    assert.deepEqual(p.raw, [{ node: n('a:ore'), rate: 0.5, why: 'source' }])
    assert.deepEqual(p.byproducts, [{ node: n('a:nugget'), rate: 0.125 }]) // 0.5 runs x 25%
    assert.equal(p.unmodelled, 0)
    assert.equal(p.truncated, false)
  })

  test('machines, stress and the slowest speed that keeps up', () => {
    const { g, r, n } = metal()
    const p = rp.plan(g, r, rates, n('a:plate'), 1, { rpm: 256 })
    // Press at 256: 10 ticks a cycle = 2 a second, so one press; stress 8 x 256.
    const press = lineOf(p, 'a:press')
    near(press.exact, 0.5)
    assert.equal(press.machines, 1)
    assert.equal(press.stress, 2048)
    // One press needs 20 ticks or fewer: ceil(120/s) + floor(120/s) + 2 <= 20 from s = 14, which is
    // 1 + 59 * rpm/512 >= 14, so rpm >= 112.8: 113.
    assert.equal(press.rpmNeeded, 113)
    assert.equal(press.stressNeeded, 8 * 113)
    // Millstone at 256: 8 ticks = 2.5 a second: one, and 96 rpm is enough (test-create-rates.js).
    const mill = lineOf(p, 'a:mill')
    assert.equal(mill.machines, 1)
    assert.equal(mill.rpmNeeded, 96)
    // Crusher at 256, one item: 13 ticks = 1.538 runs a second; 0.5 needed.
    const crush = lineOf(p, 'a:crush')
    near(crush.exact, 0.5 / (20 / 13))
    assert.equal(crush.machines, 1)
    assert.equal(crush.stress, 2 * 8 * 256)
    assert.equal(p.stress, 2048 + 4 * 256 + 4096)
    assert.ok(p.stressNeeded < p.stress)
  })

  test('a slow line needs several machines, rounded up', () => {
    const { g, r, n } = metal()
    const p = rp.plan(g, r, rates, n('a:plate'), 1, { rpm: 32 })
    // Press at 32: 62 ticks; 1 a second needs 3.1 presses: 4.
    const press = lineOf(p, 'a:press')
    near(press.exact, 3.1)
    assert.equal(press.machines, 4)
    assert.equal(press.stress, 4 * 8 * 32)
    // Four presses need 0.25 a second each: 80 ticks, so s = 3 (40 + 40 + 2 = 82) is too slow and
    // s = 4 (62) is enough: 1 + 59 * rpm/512 >= 4 from rpm 26.03: 27.
    assert.equal(press.rpmNeeded, 27)
    // Millstone at 32: 51 ticks; 2.55: 3.
    assert.equal(lineOf(p, 'a:mill').machines, 3)
  })

  test('an ingredient two branches share gets one line with the summed demand', () => {
    const { g, r, n } = setup([
      ...source('a:ore'),
      recipe('a:mill', ['a:ore'], ['a:dust'], 'create:milling', 100),
      recipe('a:press', ['a:dust'], ['a:plate'], 'create:pressing'),
      recipe('a:mix', [['a:dust', 3], 'a:plate'], ['a:alloy'], 'create:mixing', 100),
    ])
    const p = rp.plan(g, r, rates, n('a:alloy'), 0.2, { rpm: 64 })
    assert.equal(p.lines.filter((l) => l.recipe.id === 'a:mill').length, 1)
    near(lineOf(p, 'a:mill').runs, 0.8) // 3 x 0.2 for the mixer + 0.2 for the plate
    near(p.raw[0].rate, 0.8)
    assert.deepEqual(lineOf(p, 'a:mix').inputs, [{ node: n('a:dust'), rate: 0.6000000000000001 }, { node: n('a:plate'), rate: 0.2 }])
  })

  test('a type with no timing is listed but left out of the totals', () => {
    const { g, r, n } = setup([...source('a:ore'), recipe('a:craft', [['a:ore', 4]], ['a:block']), recipe('a:press', ['a:block'], ['a:plate'], 'create:pressing')])
    const p = rp.plan(g, r, rates, n('a:plate'), 1, { rpm: 256 })
    assert.equal(p.unmodelled, 1)
    const craft = lineOf(p, 'a:craft')
    assert.equal(craft.timing, null)
    assert.equal(craft.machines, 0)
    near(craft.runs, 1)
    near(p.raw[0].rate, 4)
    assert.equal(p.stress, 2048)
  })

  test('given items stop the walk; unreachable ones are named', () => {
    const { g, r, n } = metal()
    const p = rp.plan(g, r, rates, n('a:plate'), 1, { rpm: 256, given: new Set([n('a:dust')]) })
    assert.deepEqual(p.lines.map((l) => l.recipe.id), ['a:press'])
    assert.deepEqual(p.raw, [{ node: n('a:dust'), rate: 1, why: 'given' }])
    const gap = setup([recipe('a:press', ['a:nowhere'], ['a:plate'], 'create:pressing')])
    const q = rp.plan(gap.g, gap.r, rates, gap.n('a:plate'), 2, { rpm: 256 })
    assert.deepEqual(q.raw, [{ node: gap.n('a:plate'), rate: 2, why: 'unreachable' }])
  })

  test('choose makes an item by another recipe', () => {
    const { g, r, n } = setup([
      ...source('a:ore', 'a:scrap'),
      recipe('a:mill', ['a:ore'], ['a:dust'], 'create:milling', 100),
      recipe('a:crush', ['a:scrap'], [['a:dust', 4]], 'create:crushing', 100),
    ])
    const other = g.recipes.find((x) => x.id === (g.recipes[r.via[n('a:dust')]].id === 'a:mill' ? 'a:crush' : 'a:mill'))
    const p = rp.plan(g, r, rates, n('a:dust'), 1, { rpm: 128, choose: new Map([[n('a:dust'), other.index]]) })
    assert.deepEqual(p.lines.map((l) => l.recipe.id), [other.id])
  })

  test('a stack fed to the crusher counts as that many runs a cycle', () => {
    const { g, r, n } = metal()
    const one = lineOf(rp.plan(g, r, rates, n('a:crushed'), 8, { rpm: 256 }), 'a:crush')
    const many = lineOf(rp.plan(g, r, rates, n('a:crushed'), 8, { rpm: 256, stack: 64 }), 'a:crush')
    near(one.exact, 4 / (20 / 13)) // 2.6: three crushers
    assert.equal(one.machines, 3)
    near(many.exact, 4 / ((64 * 20) / 69)) // 0.2156: one
    assert.equal(many.machines, 1)
  })

  test('a loop the override creates is cut, not followed for ever', () => {
    const { g, r, n } = setup([...source('a:ore'), recipe('a:mill', ['a:ore'], ['a:dust'], 'create:milling', 100), recipe('a:back', ['a:dust'], ['a:ore'], 'create:pressing')])
    const back = g.recipes.find((x) => x.id === 'a:back')
    const p = rp.plan(g, r, rates, n('a:dust'), 1, { rpm: 64, choose: new Map([[n('a:ore'), back.index]]) })
    assert.equal(p.truncated, true)
    assert.ok(p.lines.length <= 2)
  })

  test('generatorsFor: capacity is per RPM of the generator', () => {
    assert.equal(rp.generatorsFor(2048, 32, 8), 8) // a water wheel at 8 rpm gives 256
    assert.equal(rp.generatorsFor(2049, 32, 8), 9)
    assert.equal(rp.generatorsFor(0, 32, 8), 0)
  })

  let failed = 0
  for (const [name, fn] of tests) {
    try {
      await fn()
      console.log(`ok   ${name}`)
    } catch (e) {
      failed++
      console.log(`FAIL ${name}\n     ${String(e.message).split('\n').join('\n     ')}`)
    }
  }
  console.log(`${tests.length - failed} of ${tests.length} passed`)
  process.exit(failed ? 1 : 0)
}
main()
