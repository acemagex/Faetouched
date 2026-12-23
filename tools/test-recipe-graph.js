#!/usr/bin/env node
// Tests for tools/recipe-graph.js and the graph in visualizer/src/shared/recipe-graph.ts,
// on small made-up packs (every ID here is invented: a:, b:, m:).
//   node tools/test-recipe-graph.js
'use strict'
const assert = require('node:assert/strict')
const fs = require('node:fs')
const os = require('node:os')
const path = require('node:path')
const { pathToFileURL } = require('node:url')
const tool = require('./recipe-graph.js')

const item = (id) => ({ kind: 'item', id })
const tag = (id) => ({ kind: 'tag', id })
/** A recipe: inputs and outputs as 'id', ['id', count] or { alts, count, chance }. */
const slot = (x) => (typeof x === 'string' ? { alts: [x.startsWith('#') ? tag(x.slice(1)) : item(x)] } : Array.isArray(x) ? { ...slot(x[0]), count: x[1] } : x)
const recipe = (id, inputs, outputs, type = 'minecraft:crafting', extras = {}) => ({ id, type, serializer: type, inputs: inputs.map(slot), outputs: outputs.map(slot), adapter: 'shaped', extras, inScope: false })
const source = (...ids) => ids.map((i) => recipe(`seed:${i}`, [], [i], 'source:seed', { cost: 0 }))

const tests = []
const test = (name, fn) => tests.push([name, fn])

async function main() {
  const core = await import(pathToFileURL(path.join(__dirname, '..', 'visualizer', 'src', 'shared', 'recipe-graph.ts')).href)
  const build = (recipes, tags = {}, machines = {}, registered = []) => core.buildGraph({ recipes, tags, machines, registered })
  const depthOf = (g, r, id) => r.depth[g.index.get(`item:${id}`)]

  test('reach: a recipe fires when every slot has a reachable alternative', () => {
    const g = build([...source('a:ore', 'a:coal'), recipe('a:ingot', ['a:ore', 'a:coal'], ['a:ingot']), recipe('a:gear', ['a:ingot', 'a:missing'], ['a:gear']), recipe('a:plate', [['a:ingot', 2]], ['a:plate'])])
    const r = core.reach(g)
    assert.equal(depthOf(g, r, 'a:ore'), 0)
    assert.equal(depthOf(g, r, 'a:ingot'), 1)
    assert.equal(depthOf(g, r, 'a:plate'), 2)
    assert.equal(depthOf(g, r, 'a:gear'), -1)
    assert.deepEqual(core.unsatisfied(g, r, g.recipes.find((x) => x.id === 'a:gear')), ['item:a:missing'])
  })

  test('reach: a tag is satisfied by any member, an empty tag by nothing', () => {
    const tags = { 'tag:c:planks': ['a:oak', 'a:birch'], 'tag:c:empty': [] }
    const g = build([...source('a:birch'), recipe('a:stick', ['#c:planks'], ['a:stick']), recipe('a:never', ['#c:empty'], ['a:never'])], tags)
    const r = core.reach(g)
    assert.equal(depthOf(g, r, 'a:stick'), 1)
    assert.equal(depthOf(g, r, 'a:never'), -1)
    assert.equal(depthOf(g, r, 'a:oak'), -1)
  })

  test('reach: depth takes the shallowest recipe and the deepest slot', () => {
    const g = build([...source('a:x'), recipe('r1', ['a:x'], ['a:y']), recipe('r2', ['a:y'], ['a:z']), recipe('r3', ['a:z', 'a:x'], ['a:w']), recipe('r4', ['a:x'], ['a:w2']), recipe('r5', ['a:w2'], ['a:z'])])
    const r = core.reach(g)
    assert.equal(depthOf(g, r, 'a:z'), 2)
    assert.equal(depthOf(g, r, 'a:w'), 3)
  })

  test('reach: loot and sources add no step, even when found after a real recipe', () => {
    // a:b is first reached by a real recipe at depth 1, then by breaking a block at depth 0.
    const g = build([...source('a:x', 'a:block'), recipe('r1', ['a:x'], ['a:b']), recipe('loot:a', ['a:block'], ['a:b'], 'loot:block', { cost: 0 }), recipe('r2', ['a:b'], ['a:c'])])
    const r = core.reach(g)
    assert.equal(depthOf(g, r, 'a:b'), 0)
    assert.equal(depthOf(g, r, 'a:c'), 1)
  })

  test('reach: a recipe type needs its machine, or one that also runs it', () => {
    const machines = { 'm:pressing': { machine: 'm:press', with: ['m:basin'], also: ['m:big_press'] } }
    const recipes = [...source('a:x'), recipe('a:sheet', ['a:x'], ['a:sheet'], 'm:pressing')]
    let g = build(recipes, {}, machines)
    assert.equal(depthOf(g, core.reach(g), 'a:sheet'), -1)
    g = build([...recipes, ...source('m:big_press')], {}, machines)
    assert.equal(depthOf(g, core.reach(g), 'a:sheet'), -1, 'the basin is still missing')
    g = build([...recipes, ...source('m:big_press', 'm:basin')], {}, machines)
    assert.equal(depthOf(g, core.reach(g), 'a:sheet'), 1)
    g = build(recipes, {}, {})
    assert.equal(depthOf(g, core.reach(g), 'a:sheet'), 1, 'no machine table, no requirement')
  })

  test('reach: unreadable slots are assumed satisfiable and counted', () => {
    const g = build([...source('a:x'), { ...recipe('r', ['a:x'], ['a:y']), inputs: [slot('a:x'), { alts: [] }] }])
    assert.equal(g.recipes.find((x) => x.id === 'r').unreadable, 1)
    assert.equal(depthOf(g, core.reach(g), 'a:y'), 1)
  })

  test('lock: recipes by ID and pattern, types, mods and items', () => {
    const tags = { 'tag:c:metal': ['a:iron', 'b:tin'] }
    const g = build([...source('a:iron', 'b:tin'), recipe('a:plate', ['#c:metal'], ['a:plate']), recipe('b:plate_alt', ['b:tin'], ['a:plate'], 'b:rolling'), recipe('a:box', ['a:plate'], ['a:box'])], tags)
    const base = core.reach(g)
    const lostBy = (lock) => core.lost(base, core.reach(g, lock)).map((n) => g.keys[n]).sort()
    assert.deepEqual(lostBy({ recipes: ['a:plate'] }), [])
    assert.deepEqual(lostBy({ recipes: ['a:plate', 'b:plate_alt'] }), ['item:a:box', 'item:a:plate'])
    assert.deepEqual(lostBy({ recipes: ['*plate*'] }), ['item:a:box', 'item:a:plate'])
    assert.deepEqual(lostBy({ types: ['b:rolling'] }), [])
    assert.deepEqual(lostBy({ types: ['b:rolling', 'minecraft:crafting'] }), ['item:a:box', 'item:a:plate'])
    assert.deepEqual(lostBy({ mods: ['b'] }), ['item:b:tin'], 'the mod loses its item and its recipe; iron still makes the plate')
    assert.deepEqual(lostBy({ items: ['a:plate'] }), ['item:a:box', 'item:a:plate'])
    assert.deepEqual(lostBy({ items: ['#c:metal'] }), ['item:a:box', 'item:a:iron', 'item:a:plate', 'item:b:tin'])
    assert.deepEqual(core.lockedNodes(g, ['a:nope', '#c:nope']).unknown, ['a:nope', '#c:nope'])
    const merged = core.mergeLocks({ mods: ['a'] }, { mods: ['b'], items: ['x'] })
    assert.deepEqual([merged.mods, merged.items], [['a', 'b'], ['x']])
  })

  test('chain and routes', () => {
    const g = build([...source('a:x'), recipe('r1', ['a:x'], ['a:y']), recipe('r2', ['a:y'], ['a:z']), recipe('r3', ['a:missing'], ['a:z'])])
    const r = core.reach(g)
    const z = g.index.get('item:a:z')
    assert.deepEqual(core.chain(g, r, z).map((s) => s.recipe.id), ['seed:a:x', 'r1', 'r2'])
    assert.deepEqual(core.routes(g, r, z), { recipes: 2, usable: 1, sources: 0 })
    assert.deepEqual(core.routes(g, r, g.index.get('item:a:x')), { recipes: 0, usable: 0, sources: 1 })
  })

  test('cycles: groups of items made from one another', () => {
    const g = build([...source('a:ingot'), recipe('to_block', [['a:ingot', 9]], ['a:block']), recipe('to_ingot', ['a:block'], [['a:ingot', 9]]), recipe('other', ['a:ingot'], ['a:rod']), recipe('self', ['a:rod'], ['a:rod', 'a:dust'])])
    const groups = core.cycles(g).map((c) => c.map((n) => g.keys[n]).sort())
    assert.deepEqual(groups, [['item:a:block', 'item:a:ingot'], ['item:a:rod']])
  })

  test('gain loops: a loop that returns more than it takes', () => {
    const g = build([...source('a:chip'), recipe('pack', [['a:chip', 4]], ['a:board']), recipe('crush', ['a:board'], [{ alts: [item('a:chip')], count: 10, chance: 0.75 }], 'm:crushing')])
    const { loops, truncated } = core.gainLoops(g)
    assert.equal(truncated, false)
    assert.equal(loops.length, 1)
    assert.ok(Math.abs(loops[0].gain - 1.875) < 1e-9)
    assert.deepEqual(loops[0].steps.map((s) => s.recipe.id).sort(), ['crush', 'pack'])
  })

  test('gain loops: a lossless loop counts only when it has a by-product', () => {
    const plain = build([...source('a:ingot'), recipe('to_block', [['a:ingot', 9]], ['a:block']), recipe('to_ingot', ['a:block'], [['a:ingot', 9]])])
    assert.equal(core.gainLoops(plain).loops.length, 0)
    const free = build([...source('a:ingot'), recipe('to_block', [['a:ingot', 9]], ['a:block']), recipe('to_ingot', ['a:block'], [['a:ingot', 9], 'a:bonus'])])
    const { loops } = core.gainLoops(free)
    assert.equal(loops.length, 1)
    assert.ok(Math.abs(loops[0].gain - 1) < 1e-9)
    assert.deepEqual(loops[0].byproducts.map((b) => g2key(free, b.node)), ['item:a:bonus'])
    const selfLoop = build([...source('a:mold'), recipe('cast', ['a:mold'], ['a:mold', 'a:coin'])])
    assert.deepEqual(core.gainLoops(selfLoop).loops[0].byproducts.map((b) => g2key(selfLoop, b.node)), ['item:a:coin'])
    const lossy = build([...source('a:ingot'), recipe('to_block', [['a:ingot', 9]], ['a:block']), recipe('to_ingot', ['a:block'], [['a:ingot', 8], 'a:bonus'])])
    assert.equal(core.gainLoops(lossy).loops.length, 0, 'a loop that loses is no exploit, by-product or not')
  })

  test('gain loops: recipes with several consumed slots are left out, and the filter is respected', () => {
    const g = build([...source('a:chip', 'a:glue'), recipe('pack', [['a:chip', 4], 'a:glue'], ['a:board']), recipe('crush', ['a:board'], [['a:chip', 8]])])
    assert.equal(core.gainLoops(g).loops.length, 0)
    const g2 = build([...source('a:chip'), recipe('pack', [['a:chip', 4]], ['a:board']), recipe('crush', ['a:board'], [['a:chip', 8]])])
    assert.equal(core.gainLoops(g2).loops.length, 1)
    assert.equal(core.gainLoops(g2, (r) => r.id !== 'crush').loops.length, 0)
  })

  test('gain loops: several loops in one group are all found', () => {
    const g = build([...source('a:chip'), recipe('pack', [['a:chip', 4]], ['a:board']), recipe('crush', ['a:board'], [['a:chip', 8]]), recipe('slab', ['a:board'], [['a:slab', 2]]), recipe('crush_slab', ['a:slab'], [['a:chip', 3]])])
    const gains = core.gainLoops(g).loops.map((l) => +l.gain.toFixed(3)).sort()
    assert.deepEqual(gains, [1.5, 2])
  })

  test('covers and refunds: made one way, taken apart another', () => {
    assert.equal(core.covers([{ alts: [1], qty: 1 }], [{ alts: [1, 2], qty: 2 }, { alts: [3], qty: 4 }]), 5)
    assert.equal(core.covers([{ alts: [1], qty: 3 }], [{ alts: [1], qty: 2 }]), -1)
    assert.equal(core.covers([{ alts: [1], qty: 1 }, { alts: [1, 2], qty: 1 }], [{ alts: [1], qty: 1 }, { alts: [2], qty: 1 }]), 0, 'the slot with fewer choices draws first')
    // A gate: sawn from one plank, or crafted from two planks and four sticks.
    const tags = { 'tag:c:planks': ['a:oak', 'a:birch'] }
    const g = build([...source('a:oak', 'a:stick'), recipe('saw', ['a:oak'], ['a:gate'], 'm:cutting'), recipe('craft', [['#c:planks', 2], ['a:stick', 4]], ['a:gate'])], tags)
    const gate = g.index.get('item:a:gate')
    const craft = g.recipes.find((r) => r.id === 'craft')
    const unmakers = new Map([[gate, [{ recipe: craft, back: craft.slots.map((alts, s) => ({ alts, qty: craft.counts[s] })) }]]])
    const found = core.refunds(g, () => true, unmakers)
    assert.equal(found.length, 1)
    assert.deepEqual([found[0].make.id, found[0].unmake.id, found[0].cost, found[0].back], ['saw', 'craft', 1, 6])
  })

  test('loot: counts, nested tables, tags and block states', () => {
    const tables = new Map(Object.entries({
      'a:blocks/ore': { pools: [{ entries: [{ type: 'minecraft:alternatives', children: [{ type: 'minecraft:item', name: 'a:ore' }, { type: 'minecraft:item', name: 'a:raw', functions: [{ function: 'minecraft:set_count', count: { min: 1, max: 3 } }] }] }] }] },
      'a:chests/hut': { pools: [{ entries: [{ type: 'minecraft:loot_table', value: 'a:chests/common' }, { type: 'minecraft:tag', name: 'c:gems' }] }] },
      'a:chests/common': { pools: [{ entries: [{ type: 'minecraft:item', name: 'a:bread', functions: [{ function: 'minecraft:set_count', count: 2 }] }] }] },
      'a:blocks/crop': { pools: [{ entries: [{ type: 'minecraft:item', name: 'a:seed' }] }, { entries: [{ type: 'minecraft:item', name: 'a:grain', conditions: [{ condition: 'minecraft:block_state_property', properties: { age: '7' } }] }] }] },
    }))
    const tags = { 'tag:c:gems': ['a:ruby'] }
    assert.deepEqual([...tool.lootItems(tables, tags, tables.get('a:blocks/ore'))], [['a:ore', 1], ['a:raw', 3]])
    assert.deepEqual([...tool.lootItems(tables, tags, tables.get('a:chests/hut'))], [['a:bread', 2], ['a:ruby', 1]])
    const stateful = new Set()
    tool.lootItems(tables, tags, tables.get('a:blocks/crop'), new Set(), stateful)
    assert.deepEqual([...stateful], ['a:grain'])
  })

  test('sources: worldgen, mobs, placed blocks, crops and the seed list', () => {
    const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'recipe-graph-test-'))
    try {
      fs.mkdirSync(path.join(dir, 'loot'))
      fs.mkdirSync(path.join(dir, 'configured_features'))
      const drop = (...names) => ({ pools: [{ entries: names.map((name) => ({ type: 'minecraft:item', name })) }] })
      fs.writeFileSync(path.join(dir, 'loot', 'a.json'), JSON.stringify({
        'a:blocks/ore': drop('a:raw'), 'a:blocks/lamp': drop('a:lamp', 'a:dust'), 'a:blocks/plain': drop('a:plain'), 'a:blocks/crop': drop('a:seed', 'a:grain'),
        'a:entities/cow': drop('a:hide'), 'a:entities/unused': drop('a:ghost'), 'a:chests/hut': drop('a:bread'), 'a:blocks/gone': drop('a:unregistered'),
      }))
      fs.writeFileSync(path.join(dir, 'configured_features', 'a.json'), JSON.stringify({ 'a:ore_feature': { config: { state: { Name: 'a:ore' } } }, 'a:reed_feature': { config: { state: { Name: 'a:reed' } } } }))
      fs.writeFileSync(path.join(dir, 'entities.json'), JSON.stringify({ 'a:cow': { loot_table: 'a:entities/cow' } }))
      const items = new Set(['a:ore', 'a:raw', 'a:lamp', 'a:dust', 'a:plain', 'a:seed', 'a:grain', 'a:hide', 'a:ghost', 'a:bread', 'a:reed', 'a:egg'])
      const blocks = new Set(['a:ore', 'a:lamp', 'a:plain', 'a:crop', 'a:reed', 'a:gone'])
      const res = tool.sourceRecipes(dir, {}, items, blocks, { items: ['a:egg'], fluids: ['a:water'] }, () => {})
      const byId = Object.fromEntries(res.recipes.map((r) => [r.id, r]))
      assert.equal(byId['loot:a:blocks/ore'].type, 'source:worldgen')
      assert.equal(byId['loot:a:blocks/lamp'].type, 'loot:block')
      assert.deepEqual(byId['loot:a:blocks/lamp'].outputs.map((o) => o.alts[0].id), ['a:dust'], 'a placed block gives back only what is not itself')
      assert.equal(byId['loot:a:blocks/plain'], undefined, 'a block that only drops itself tells nothing')
      assert.equal(byId['loot:a:blocks/crop#a:seed'].type, 'loot:plant')
      assert.equal(byId['loot:a:entities/cow'].type, 'source:mob')
      assert.equal(byId['loot:a:entities/unused'], undefined, 'an entity table no entity uses is not a source')
      assert.equal(byId['loot:a:chests/hut'].type, 'source:loot')
      assert.equal(byId['worldgen:a:reed'].type, 'source:worldgen', 'a placed block with no loot table drops itself')
      assert.equal(byId['seed:a:egg'].type, 'source:seed')
      assert.equal(byId['seed:fluid:a:water'].outputs[0].alts[0].kind, 'fluid')
      assert.equal(byId['loot:a:blocks/gone'], undefined, 'drops that are not registered are dropped')
      assert.deepEqual(res.candidates.map((c) => c.block).sort(), ['a:crop', 'a:lamp', 'a:plain'])
    } finally {
      fs.rmSync(dir, { recursive: true, force: true })
    }
  })

  test('prepare: viewer-only types, unregistered IDs and workbench exchanges', () => {
    const recipes = [
      recipe('v', ['a:x'], ['a:y'], 'justenoughbreeding:breeding'),
      recipe('named', ['a:x', 'a:gone'], ['a:y']),
      { ...recipe('fallback', ['a:x', 'a:gone'], ['a:y', 'a:gone2']), adapter: 'generic' },
      { ...recipe('bench', ['#chipped:stone'], [], 'chipped:workbench'), adapter: 'generic' },
    ]
    const dropped = tool.prepare(recipes, { 'tag:chipped:stone': ['a:x', 'a:y', 'a:gone'] }, new Set(['a:x', 'a:y']), new Set())
    assert.equal(dropped.viewerOnly, 1)
    assert.equal(dropped.workbench, 1)
    assert.deepEqual([...dropped.unknown.keys()].sort(), ['item:a:gone', 'item:a:gone2'])
    const byId = Object.fromEntries(recipes.map((r) => [r.id, r]))
    assert.equal(byId.v, undefined)
    assert.deepEqual(byId.named.inputs[1].alts, [{ kind: 'tag', id: 'missing:a:gone' }], 'a named adapter read it: the slot stays, and nothing fills it')
    assert.deepEqual(byId.fallback.inputs[1].alts, [], 'the fallback read it: unreadable')
    assert.equal(byId.fallback.outputs.length, 1)
    assert.deepEqual(byId['bench#chipped:stone'].outputs.map((o) => o.alts[0].id), ['a:x', 'a:y'])
    const g = build([...source('a:x'), ...recipes], { 'tag:chipped:stone': ['a:x', 'a:y'] })
    const r = core.reach(g)
    assert.equal(r.fired[g.recipes.find((x) => x.id === 'named').index], -1)
    assert.ok(r.fired[g.recipes.find((x) => x.id === 'fallback').index] >= 0)
  })

  test('world rules: buckets and weathering, only for registered IDs', () => {
    const rules = tool.worldRules(new Set(['a:oil_bucket', 'minecraft:bucket', 'a:copper_tile', 'a:exposed_copper_tile', 'a:weathered_copper_tile', 'a:waxed_exposed_copper_tile', 'a:oxidized_lamp']), new Set(['a:oil', 'a:tea']))
    assert.deepEqual(rules.map((r) => r.id).sort(), ['world:empty:a:oil', 'world:fill:a:oil', 'world:weathering:a:exposed_copper_tile', 'world:weathering:a:weathered_copper_tile'])
  })

  test('world rules: concrete powder hardens and logs are stripped, only for registered IDs', () => {
    const rules = tool.worldRules(new Set(['a:red_concrete_powder', 'a:red_concrete', 'a:blue_concrete_powder', 'a:oak_log', 'a:stripped_oak_log', 'a:stripped_ghost_log', 'b:ch/a/elm_log', 'b:ch/a/stripped_elm_log', 'a:fir_log', 'a:fir_stripped_log']), new Set())
    assert.deepEqual(rules.map((r) => r.id).sort(), ['world:concrete:a:red_concrete_powder', 'world:stripping:a:fir_stripped_log', 'world:stripping:a:stripped_oak_log', 'world:stripping:b:ch/a/stripped_elm_log'])
    const strip = rules.find((r) => r.id === 'world:stripping:b:ch/a/stripped_elm_log')
    assert.equal(strip.inputs[0].alts[0].id, 'b:ch/a/elm_log')
    assert.equal(rules.find((r) => r.type === 'world:concrete').outputs[0].alts[0].id, 'a:red_concrete')
  })

  test('world rules: a knife on grass gives straw, needing both, only for registered IDs', () => {
    const straw = 'farmersdelight:straw'
    const rules = tool.worldRules(new Set([straw, 'minecraft:short_grass']), new Set())
    assert.deepEqual(rules.map((r) => r.id), ['world:harvest:minecraft:short_grass'])
    assert.deepEqual(tool.worldRules(new Set(['minecraft:short_grass']), new Set()), [])
    const reached = (have) => {
      const g = build([...source(...have), ...rules], { 'tag:farmersdelight:straw_harvesters': ['a:knife'] }, {}, ['item:a:knife', 'item:minecraft:short_grass', `item:${straw}`])
      return depthOf(g, core.reach(g), straw) >= 0
    }
    assert.equal(reached(['minecraft:short_grass', 'a:knife']), true)
    assert.equal(reached(['minecraft:short_grass']), false)
    assert.equal(reached(['a:knife']), false)
  })

  test('missing machines: a recipe type whose machine is not registered is named, unless another machine runs it', () => {
    const recipes = [recipe('a:mix', ['a:x'], ['a:y'], 'm:mixing'), recipe('a:cut', ['a:x'], ['a:z'], 'm:cutting'), recipe('a:press', ['a:x'], ['a:w'], 'm:pressing')]
    const machines = { 'm:mixing': { machine: 'm:mixer', with: ['m:basin'] }, 'm:cutting': { machine: 'm:saw', also: ['m:laser'] }, 'm:pressing': { machine: 'm:press', with: ['m:basin'] }, 'm:unused': { machine: 'm:ghost' } }
    assert.deepEqual(tool.missingMachines(recipes, machines, new Set(['m:laser', 'm:press', 'm:basin'])), [{ type: 'm:mixing', machine: 'm:mixer', recipes: 1 }])
    assert.deepEqual(tool.missingMachines(recipes, machines, new Set(['m:laser', 'm:press', 'm:mixer'])), [{ type: 'm:mixing', machine: 'm:basin', recipes: 1 }, { type: 'm:pressing', machine: 'm:basin', recipes: 1 }])
  })

  test('uncraftable: reads the Twilight Forest config', () => {
    const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'recipe-graph-test-'))
    try {
      fs.mkdirSync(path.join(dir, 'minecraft', 'config'), { recursive: true })
      const cfg = (extra) => fs.writeFileSync(path.join(dir, 'minecraft', 'config', 'twilightforest-common.toml'), `["Uncrafting Table"]\n\tdisableUncraftingRecipes = ["a:off"]\n\tflipRecipeList = false\n\tblacklistedUncraftingModIds = ["b"]\n\tflipIdList = false\n\tenableShapelessCrafting = false\n${extra}`)
      cfg('\tdisableUncrafting = false\n')
      const recipes = [recipe('a:on', ['a:x'], ['a:y']), recipe('a:off', ['a:x'], ['a:z']), recipe('b:mod', ['a:x'], ['b:w']), recipe('a:banned', ['a:x'], ['a:v']), { ...recipe('a:shapeless', ['a:x'], ['a:u']), adapter: 'shapeless' }, recipe('a:smelt', ['a:x'], ['a:t'], 'minecraft:smelting')]
      const tags = { 'tag:twilightforest:banned_uncraftables': ['a:v'] }
      assert.deepEqual(tool.uncraftable(recipes, tags, dir).recipes.map((r) => r.id), ['a:on'])
      cfg('\tdisableUncrafting = true\n')
      assert.deepEqual(tool.uncraftable(recipes, tags, dir).recipes, [])
    } finally {
      fs.rmSync(dir, { recursive: true, force: true })
    }
  })

  test('uncraftReverse: made-up reverse recipes use a type in no mod namespace, and give back tag members except banned ones', () => {
    const u = { recipes: [recipe('a:gate', ['#a:planks', ['a:stick', 2]], [['a:gate', 2]])], bannedIngredients: new Set(['a:bad_plank']) }
    const [rev] = tool.uncraftReverse(u, { 'tag:a:planks': ['a:oak', 'a:bad_plank'] })
    assert.equal(rev.type, tool.UNCRAFT_TYPE)
    assert.equal(rev.type, 'uncraft:reverse')
    assert.ok(!/^(twilightforest|minecraft):/.test(rev.type))
    assert.equal(rev.id, 'uncraft:a:gate')
    assert.equal(rev.inputs[0].alts[0].id, 'a:gate')
    assert.equal(rev.inputs[0].count, 2)
    assert.deepEqual(rev.outputs.map((o) => o.alts[0].id).sort(), ['a:oak', 'a:stick'])
  })

  test('pairs: a pair holds when each side can be had and locking either loses no goal', () => {
    const recipes = [...source('a:steel', 'a:knight', 'a:amber'), recipe('a:goal_from_steel', ['a:steel'], ['a:goal']), recipe('a:goal_from_knight', ['a:knight'], ['a:goal']), recipe('a:lens', ['a:amber'], ['a:lens']), recipe('a:toy', ['a:steel'], ['a:toy']), recipe('a:ruby', ['a:nowhere'], ['a:ruby'])]
    const g = build(recipes)
    const pack = { graph: g, base: core.reach(g), core, items: new Set(['a:steel', 'a:knight', 'a:amber', 'a:goal', 'a:lens', 'a:toy', 'a:ruby']) }
    const res = tool.checkPairs(pack, { always_goals: [], pairs: [
      { id: 'P1', name: 'two routes', a: { name: 'A', items: ['a:steel'] }, b: { name: 'B', items: ['a:knight'] }, goals: ['a:goal'] },
      { id: 'P2', name: 'one route', a: { name: 'A', items: ['a:amber'] }, b: { name: 'B', items: ['a:steel'] }, goals: ['a:lens'] },
      { id: 'P3', name: 'a side out of reach', a: { name: 'A', items: ['a:amber'] }, b: { name: 'B', items: ['a:ruby'] } },
      { id: 'P4', name: 'placeholder', a: { name: 'A', items: [] }, b: { name: 'B', items: ['a:steel'] } },
      { id: 'P5', name: 'not registered', a: { name: 'A', items: ['a:typo'] }, b: { name: 'B', items: ['a:steel'] } },
    ] })
    assert.deepEqual(res.rows.map((r) => r.verdict), ['holds', 'fails', 'fails', 'not checkable', 'fails'])
    assert.deepEqual(res.rows[0].sides[1].lockedOther.lost, ['item:a:toy'], 'with A locked, only what A alone makes is lost')
    assert.deepEqual(res.rows[1].sides[1].lockedOther.goalsLost, ['a:lens'])
    assert.ok(tool.renderPairs(pack, res).includes('| P2 one route | fails |'))
  })

  test('lock report: what is lost, and each goal', () => {
    const g = build([...source('a:x', 'b:y'), recipe('r1', ['a:x'], ['a:p']), recipe('r2', ['b:y'], ['a:q'])])
    const pack = { graph: g, base: core.reach(g), core }
    const rep = tool.lockReport(pack, { mods: ['b'] }, ['a:p', 'a:q', 'a:unknown'])
    assert.deepEqual(rep.gone.map((n) => g.keys[n]), ['item:a:q'])
    assert.deepEqual(rep.lockedItems.map((n) => g.keys[n]), ['item:b:y'])
    assert.deepEqual(rep.goals.map((x) => [x.id, x.known, x.before, x.after]), [['a:p', true, true, true], ['a:q', true, true, false], ['a:unknown', false, false, false]])
  })

  test('shipped sources: the crafting table is one, since every crafting recipe needs it and it is crafted itself', () => {
    const shipped = JSON.parse(fs.readFileSync(path.join(__dirname, 'recipe-graph-sources.json'), 'utf8'))
    assert.ok(shipped.items.includes('minecraft:crafting_table'))
  })

  const g2key = (g, n) => g.keys[n]
  let failed = 0
  for (const [name, fn] of tests) {
    try {
      await fn()
      console.log('ok   ' + name)
    } catch (e) {
      failed++
      console.log('FAIL ' + name + '\n     ' + String(e.message).split('\n').join('\n     '))
    }
  }
  console.log(`${tests.length - failed} of ${tests.length} passed`)
  if (failed) process.exit(1)
}

main().catch((e) => { console.error(e); process.exit(1) })
