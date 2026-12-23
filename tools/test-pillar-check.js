#!/usr/bin/env node
// Tests for tools/pillar-check.js, on small made-up packs (every ID here is invented: a:, b:, m:, deco:).
//   node tools/test-pillar-check.js
'use strict'
const assert = require('node:assert/strict')
const { spawnSync } = require('node:child_process')
const fs = require('node:fs')
const os = require('node:os')
const path = require('node:path')
const { pathToFileURL } = require('node:url')
const tool = require('./pillar-check.js')

const item = (id) => ({ kind: 'item', id })
const tag = (id) => ({ kind: 'tag', id })
const slot = (x) => ({ alts: [x.startsWith('#') ? tag(x.slice(1)) : item(x)] })
const recipe = (id, inputs, outputs, type = 'minecraft:crafting', more = {}) => ({ id, type, serializer: type, inputs: inputs.map(slot), outputs: outputs.map(slot), adapter: 'shaped', extras: {}, inScope: false, ...more })
const source = (...ids) => ids.map((i) => recipe(`seed:${i}`, [], [i], 'source:seed', { extras: { cost: 0 } }))

const BASE = { hand_types: ['minecraft:crafting', 'minecraft:smelting'], tools: { tags: ['c:tools'] }, building: { tags: ['c:deco'], namespaces: ['deco'] } }
const config = (more = {}) => tool.readConfig({ ...BASE, ...more })

const tests = []
const test = (name, fn) => tests.push([name, fn])

async function main() {
  const core = await import(pathToFileURL(path.join(__dirname, '..', 'visualizer', 'src', 'shared', 'recipe-graph.ts')).href)
  /** A pack as loadPack() returns it, as far as the checker reads it. Every item a recipe names is registered; `blocks` are also blocks. */
  const pack = (recipes, tags = {}, blocks = [], machines = { 'm:pressing': { machine: 'm:press' } }) => {
    const items = new Set()
    for (const r of recipes) for (const s of [...r.inputs, ...r.outputs]) for (const a of s.alts) if (a.kind === 'item') items.add(a.id)
    for (const members of Object.values(tags)) for (const m of members) items.add(m)
    const graph = core.buildGraph({ recipes, tags, machines, registered: [...items].map((i) => `item:${i}`) })
    return { graph, base: core.reach(graph), core, tags, items, blocks: new Set(blocks) }
  }
  // A world with ore, a stick and a press; plates only come out of the press.
  const world = (...more) => [...source('a:ore', 'a:stick', 'm:press'), recipe('a:ingot', ['a:ore'], ['a:ingot'], 'minecraft:smelting'), recipe('m:plate', ['a:ingot'], ['a:plate'], 'm:pressing'), ...more]

  test('config: problems are all named, and an exception needs a reason', () => {
    assert.throws(() => tool.readConfig({ hand_types: [] }), /hand_types is empty/)
    assert.throws(() => tool.readConfig({ ...BASE, exceptions: [{ match: 'a:x', check: 'tools' }] }), /needs a "reason"/)
    assert.throws(() => tool.readConfig({ ...BASE, exceptions: [{ match: 'a:x', check: 'armour', reason: 'r' }] }), /"check" must be one of/)
    assert.throws(() => tool.readConfig({ ...BASE, min_runnable: '90%' }), /min_runnable must be a number/)
    assert.throws(() => tool.readConfig({ ...BASE, tools: { tags: 'c:tools' } }), /tools\.tags must be a list/)
    assert.equal(config({ exceptions: [{ match: 'a:*', check: 'tools', reason: 'r' }] }).exceptions.length, 1)
  })

  test('tools: a hand route passes, a machine-only route fails and says why', () => {
    const p = pack(world(
      recipe('a:pick', ['a:ingot', 'a:stick'], ['a:pick']),
      recipe('a:saw', ['a:plate', 'a:stick'], ['a:saw']),
      recipe('m:drill', ['a:ingot'], ['a:drill'], 'm:pressing'),
      recipe('m:axe', ['a:ingot'], ['a:axe'], 'm:pressing'),
      recipe('a:axe', ['a:ingot', 'a:stick'], ['a:axe']),
    ), { 'tag:c:tools': ['a:pick', 'a:saw', 'a:drill', 'a:axe'] })
    const res = tool.check(p, config())
    assert.equal(res.tools.checked, 4)
    assert.equal(res.tools.pass, 2)
    assert.deepEqual(res.tools.failures, [{ id: 'a:drill', types: ['m:pressing'], lacks: [] }, { id: 'a:saw', types: [], lacks: ['item:a:plate'] }])
    assert.deepEqual(res.machineTypes, ['m:pressing'])
    assert.equal(res.ok, false)
    assert.equal(res.failures, 2)
    assert.deepEqual(res.blockers.map((b) => [b.label, b.items]).sort(), [['item:a:plate', 1], ['only by m:pressing', 1]])
  })

  test('tools: a recipe type the config does not list is a machine', () => {
    const p = pack(world(recipe('a:pick', ['a:ingot'], ['a:pick'], 'b:new_station')), { 'tag:c:tools': ['a:pick'] })
    assert.deepEqual(tool.check(p, config()).tools.failures.map((f) => f.id), ['a:pick'])
    assert.deepEqual(tool.check(p, config({ hand_types: [...BASE.hand_types, 'b:new_station'] })).tools.failures, [])
  })

  test('tools: an item nothing makes today is listed apart, not failed', () => {
    const p = pack(world(recipe('a:pick', ['a:nowhere'], ['a:pick'])), { 'tag:c:tools': ['a:pick', 'a:relic'] })
    // One of this small pack's three recipes is stuck on purpose, so the runnable share is not asked for.
    const res = tool.check(p, config({ min_runnable: 0 }))
    assert.deepEqual(res.tools.unreachable, ['a:pick', 'a:relic'])
    assert.equal(res.tools.failures.length, 0)
    assert.equal(res.ok, true)
  })

  test('tools: single items in the config are checked too, an unregistered one is a warning', () => {
    const p = pack(world(recipe('a:saw', ['a:plate'], ['a:saw'])), { 'tag:c:tools': [] })
    const res = tool.check(p, config({ tools: { tags: ['c:tools', 'c:absent'], items: ['a:saw', 'a:typo'] } }))
    assert.deepEqual(res.tools.failures.map((f) => f.id), ['a:saw'])
    assert.deepEqual(res.warnings.filter((w) => w.startsWith('tools:')), ['tools: tag c:absent is not in the export', 'tools: item a:typo is not registered'])
  })

  test('building: tags and namespaces, blocks only, and a tool is not checked twice', () => {
    const p = pack(world(
      recipe('deco:lamp', ['a:plate'], ['deco:lamp']),
      recipe('deco:chair', ['a:stick'], ['deco:chair']),
      recipe('deco:hammer', ['a:plate'], ['deco:hammer']),
      recipe('a:tile', ['a:plate'], ['a:tile']),
      recipe('a:fork', ['a:plate'], ['a:fork']),
    ), { 'tag:c:tools': ['a:fork'], 'tag:c:deco': ['a:tile', 'a:fork'] }, ['deco:lamp', 'deco:chair', 'a:tile', 'a:fork'])
    const res = tool.check(p, config())
    assert.deepEqual(res.building.failures.map((f) => f.id), ['a:tile', 'deco:lamp'])
    assert.equal(res.building.checked, 3)
    assert.equal(res.building.pass, 1)
    assert.deepEqual(res.tools.failures.map((f) => f.id), ['a:fork'])
    assert.equal(res.failedItems, 3)
    // With blocks_only off, the namespace's hammer counts as well.
    const all = tool.check(p, config({ building: { ...BASE.building, blocks_only: false } }))
    assert.deepEqual(all.building.failures.map((f) => f.id), ['a:tile', 'deco:hammer', 'deco:lamp'])
    assert.deepEqual(tool.check(p, config({ building: { tags: [], namespaces: ['nothing'] } })).warnings, ['building: namespace nothing has no registered item'])
  })

  test('exceptions: a match excepts, for its own check only, and an unused one is reported', () => {
    const p = pack(world(recipe('a:saw', ['a:plate'], ['a:saw']), recipe('deco:lamp', ['a:plate'], ['deco:lamp'])), { 'tag:c:tools': ['a:saw'], 'tag:c:deco': [] }, ['deco:lamp'])
    const res = tool.check(p, config({ exceptions: [
      { match: 'a:s*', check: 'tools', reason: 'a technical tool' },
      { match: 'deco:lamp', check: 'tools', reason: 'wrong check' },
      { match: 'a:gone', check: 'building', reason: 'stale' },
    ] }))
    assert.deepEqual(res.tools.excepted, [{ id: 'a:saw', reason: 'a technical tool' }])
    assert.equal(res.tools.failures.length, 0)
    assert.deepEqual(res.building.failures.map((f) => f.id), ['deco:lamp'])
    assert.deepEqual(res.unusedExceptions, [{ match: 'deco:lamp', check: 'tools' }, { match: 'a:gone', check: 'building' }])
    assert.equal(res.ok, false)
  })

  test('ids: a made-up ID or a script serializer outside the pack namespace fails', () => {
    const p = pack(world(
      recipe('faetouched:pick', ['a:ingot'], ['a:pick'], 'minecraft:crafting', { serializer: 'kubejs:shaped' }),
      recipe('minecraft:kjs/abc123', ['a:ingot'], ['a:hoe']),
      recipe('m:kjs/def456', ['a:ingot'], ['a:rod'], 'm:pressing'),
      recipe('a:named', ['a:ingot'], ['a:cup'], 'minecraft:crafting', { serializer: 'kubejs:shapeless' }),
      recipe('a:kjsnot/x', ['a:ingot'], ['a:bowl']),
      recipe('b:derived#kjs', ['a:ingot'], ['a:pan'], 'minecraft:crafting', { extras: { derived: true }, serializer: 'kubejs:shaped' }),
    ), { 'tag:c:tools': [], 'tag:c:deco': [] })
    const res = tool.check(p, config())
    assert.deepEqual(res.ids.failures.map((f) => f.id).sort(), ['a:named', 'm:kjs/def456', 'minecraft:kjs/abc123'])
    assert.equal(res.ids.pack, 1)
    assert.equal(res.ids.checked, 7)
    assert.match(res.ids.failures.find((f) => f.id === 'a:named').why, /kubejs:shapeless/)
    const excepted = tool.check(p, config({ exceptions: [{ match: '*:kjs/*', check: 'ids', reason: 'test' }] }))
    assert.deepEqual(excepted.ids.failures.map((f) => f.id), ['a:named'])
    assert.equal(excepted.ids.excepted.length, 2)
    // Another pack namespace.
    assert.equal(tool.check(p, config({ ids: { namespace: 'a' } })).ids.failures.some((f) => f.id === 'a:named'), false)
  })

  test('report: the verdict table, the failures and what stands in the way', () => {
    const p = pack(world(recipe('a:saw', ['a:plate'], ['a:saw']), recipe('deco:lamp', ['a:plate'], ['deco:lamp'])), { 'tag:c:tools': ['a:saw'], 'tag:c:deco': [] }, ['deco:lamp'])
    const res = tool.check(p, config())
    const text = tool.render(res)
    assert.match(text, /Survival tools and armour need no machine \| \*\*FAIL\*\* \(1\) \| 1 \| 0 \| 1 \| 0 \| 0 \|/)
    assert.match(text, /\| `a:saw` \| - \| `a:plate` \|/)
    assert.match(text, /\| `a:plate` \| 2 \| `a:saw` \|/)
    assert.match(text, /Pack recipes carry the pack's ID \| pass/)
    assert.match(tool.summary(res), /^FAIL tools   : 1 fail, 0 pass/)
    const clean = tool.render(tool.check(pack(world(recipe('a:pick', ['a:ingot'], ['a:pick'])), { 'tag:c:tools': ['a:pick'], 'tag:c:deco': [] }), config()))
    assert.match(clean, /No failures: all 1 tools and pieces of armour/)
    assert.doesNotMatch(clean, /What stands in the way/)
  })

  test('unsound: a graph where few recipes can run gives no verdict, even with nothing failing', () => {
    // No crafting table: every crafting recipe is stuck, so nothing can be made and nothing fails.
    const machines = { 'minecraft:crafting': { machine: 'a:table' } }
    const recipes = [...source('a:ore', 'a:stick'), recipe('a:pick', ['a:stick'], ['a:pick']), recipe('a:ingot', ['a:ore'], ['a:ingot'], 'minecraft:smelting')]
    const tags = { 'tag:c:tools': ['a:pick'], 'tag:c:deco': ['a:table'] }
    const blind = tool.check(pack(recipes, tags, [], machines), config())
    assert.equal(blind.failures, 0)
    assert.equal(blind.ok, false)
    assert.equal(blind.unsound.length, 1)
    assert.match(blind.unsound[0], /only 1 of 2 recipes can run/)
    assert.match(tool.summary(blind), /^NO VERDICT: only 1 of 2/)
    assert.match(tool.render(blind), /^\*\*No verdict\.\*\*/)
    const seen = tool.check(pack([...source('a:table'), ...recipes], tags, [], machines), config())
    assert.deepEqual(seen.unsound, [])
    assert.equal(seen.ok, true)
    assert.doesNotMatch(tool.summary(seen), /NO VERDICT/)
  })

  test('unsound: a machine the export lacks gives no verdict, and the loader warnings are passed on', () => {
    const p = pack(world(recipe('a:pick', ['a:ingot', 'a:stick'], ['a:pick'])), { 'tag:c:tools': ['a:pick'], 'tag:c:deco': [] })
    const res = tool.check({ ...p, missingMachines: [{ type: 'm:mixing', machine: 'm:mixer', recipes: 3 }], warnings: ['a stale file'] }, config())
    assert.match(res.unsound[0], /m:mixer is not registered.*m:mixing \(3 recipes\)/)
    assert.equal(res.ok, false)
    assert.ok(res.warnings.includes('a stale file'))
  })

  test('command line: a bad config or a stray argument exits 2 before anything is loaded', () => {
    const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'pillar-check-test-'))
    try {
      const bad = path.join(dir, 'bad.json')
      fs.writeFileSync(bad, JSON.stringify({ hand_types: [] }))
      const run = (...args) => spawnSync(process.execPath, [path.join(__dirname, 'pillar-check.js'), ...args], { encoding: 'utf8' })
      const a = run('--config', bad)
      assert.equal(a.status, 2)
      assert.match(a.stderr, /hand_types is empty/)
      assert.equal(run('report').status, 2)
      assert.equal(run('--config', path.join(dir, 'absent.json')).status, 2)
    } finally {
      fs.rmSync(dir, { recursive: true, force: true })
    }
  })

  test("the shipped config holds the author's rulings of 2026-12-23: the hand hammer counts, brass blocks are excepted", () => {
    const cfg = tool.readConfig(JSON.parse(fs.readFileSync(path.join(__dirname, 'pillar-check.json'), 'utf8')))
    assert.ok(cfg.handTypes.includes('createdieselgenerators:hammering'))
    const excepted = (id) => cfg.exceptions.some((e) => e.check === 'building' && e.test.test(id))
    for (const id of ['createdeco:brass_bars', 'createdeco:blue_brass_lamp', 'createdeco:locked_brass_door', 'createdeco:red_placard', 'dramaticdoors:tall_locked_brass_door', 'create:brass_door']) assert.ok(excepted(id), id)
    for (const id of ['createdeco:zinc_coinstack', 'createdeco:blue_zinc_lamp', 'createdeco:red_shipping_container', 'dramaticdoors:tall_create_train_door', 'create:train_door']) assert.ok(!excepted(id), id)
  })

  test('the shipped config reads', () => {
    const cfg = tool.readConfig(JSON.parse(fs.readFileSync(path.join(__dirname, 'pillar-check.json'), 'utf8')))
    assert.ok(cfg.handTypes.includes('minecraft:crafting'))
    assert.equal(cfg.ids.namespace, 'faetouched')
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
  process.exitCode = failed ? 1 : 0
}

main().catch((e) => { console.error(e); process.exit(1) })
