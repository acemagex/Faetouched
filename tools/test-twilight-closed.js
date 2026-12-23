#!/usr/bin/env node
// Tests of tools/twilight-closed.js that need no game export: node tools/test-twilight-closed.js
'use strict'
const assert = require('node:assert')
const fs = require('node:fs')
const path = require('node:path')
const t = require('./twilight-closed')

const REPO = path.resolve(__dirname, '..')
const KJS = path.join(REPO, 'minecraft', 'kubejs')
let failed = 0
let count = 0
function test(name, fn) {
  count++
  try { fn(); console.log(`ok   ${name}`) } catch (e) { failed++; console.log(`FAIL ${name}: ${e.message}`) }
}

test('isMagic: the four woods and what other mods make of them, and nothing else', () => {
  for (const id of ['twilightforest:time_sapling', 'twilightforest:hollow_mining_log', 'twilightforest:stripped_sorting_wood', 'twilightforest:transformation_log_core', 'dttwilightforest:time_seed',
    'supplementaries:twilightforest/way_sign_time', 'suppsquared:twilightforest/item_shelf_mining', 'dramaticdoors:tall_transwood_door']) assert.ok(t.isMagic(id), id)
  for (const id of ['twilightforest:transformation_powder', 'twilightforest:dark_log', 'twilightforest:hollow_oak_log', 'supplementaries:twilightforest/way_sign_dark', 'dramaticdoors:tall_darkwood_door', 'biomesoplenty:magic_log', 'create:pulse_timer']) assert.ok(!t.isMagic(id), id)
})

test('features: only biomes outside the dimension count, nested features and blocks placed by code included', () => {
  const biomes = { 'twilightforest:forest': { biome: { features: [['a:nest']] } }, 'twilightforest:glacier': { biome: { features: [['a:ice']] } } }
  const placed = { 'a:nest': { feature: 'a:pick' }, 'a:ice': { feature: 'a:aurora' } }
  const configured = {
    'a:pick': { type: 'minecraft:random_selector', config: { default: 'a:log' } },
    'a:log': { type: 'twilightforest:fallen_hollow_log', config: { state: { Name: 'twilightforest:root' } } },
    'a:aurora': { type: 'x', config: { state: { Name: 'twilightforest:aurora_block' } } },
  }
  const { blocks } = t.featuresOf(biomes, placed, configured, (b) => b === 'twilightforest:forest')
  assert.ok(blocks.has('twilightforest:root') && blocks.has('twilightforest:moss_patch'))
  assert.ok(!blocks.has('twilightforest:aurora_block'))
})

test('species: a tree placed only inside the dimension does not count', () => {
  const rule = (biome, s) => ({ select: { name: biome }, apply: { species: { random: { '...': 1, [s]: 1 } } } })
  const got = t.speciesOf([[rule('twilightforest:forest', 'dttwilightforest:canopy'), rule('twilightforest:snowy_forest', 'dttwilightforest:giga_spruce')]], (b) => b === 'twilightforest:forest')
  assert.deepStrictEqual([...got], ['dttwilightforest:canopy'])
})

test('sources: chests and unused creatures of the dimension give nothing, kept creatures and other mods do', () => {
  const world = { blocks: new Set(['twilightforest:root']), treeParts: new Set(['canopy']) }
  const gives = (type, id) => t.stillGives({ type, id }, world)
  assert.ok(!gives('source:loot', 'loot:twilightforest:tree_cache'))
  assert.ok(!gives('source:mob', 'loot:twilightforest:entities/naga'))
  assert.ok(gives('source:mob', 'loot:twilightforest:entities/troll'))
  assert.ok(gives('source:worldgen', 'loot:twilightforest:blocks/root'))
  assert.ok(!gives('source:worldgen', 'loot:twilightforest:blocks/castle_brick'))
  assert.ok(gives('source:worldgen', 'loot:dttwilightforest:trees/branches/canopy'))
  assert.ok(!gives('source:worldgen', 'loot:dttwilightforest:trees/branches/time'))
  assert.ok(!gives('source:seed', 'seed:twilightforest:naga_scale'))
  assert.ok(gives('source:loot', 'loot:minecraft:chests/igloo_chest'))
  assert.ok(gives('loot:block', 'loot:twilightforest:blocks/liveroot_block'))
})

test('recipes: one that makes a magic wood item goes, one that also takes other woods stays', () => {
  const slot = (...ids) => ({ alts: ids.map((id) => ({ kind: 'item', id })) })
  assert.ok(t.touchesMagic({ inputs: [slot('minecraft:oak_door')], outputs: [slot('twilightforest:time_door')] }))
  assert.ok(t.touchesMagic({ inputs: [slot('twilightforest:time_log')], outputs: [slot('minecraft:stick')] }))
  assert.ok(!t.touchesMagic({ inputs: [slot('twilightforest:time_planks', 'minecraft:oak_planks')], outputs: [slot('minecraft:stick')] }))
})

test('hide list: written between the markers only, and read back', () => {
  const text = `a\n${t.BEGIN}\n  'x:old',\n${t.END}\nz\n`
  const out = t.writeHidden(text, ['x:a', 'x:b'])
  assert.deepStrictEqual(t.readHidden(out).ids, ['x:a', 'x:b'])
  assert.ok(out.startsWith('a\n') && out.endsWith('\nz\n') && !out.includes('x:old'))
  assert.throws(() => t.readHidden('no markers'), /marker/)
})

test('pack: every magic tree item is hidden, and no spawn egg is', () => {
  const { ids } = t.readHidden(fs.readFileSync(t.HIDDEN, 'utf8'))
  const hidden = new Set(ids)
  assert.strictEqual(hidden.size, ids.length, 'an item is listed twice')
  const items = fs.readFileSync(path.join(REPO, 'reference', 'dumps', 'item.txt'), 'utf8').split(/\r?\n/)
  assert.deepStrictEqual(items.filter((i) => t.isMagic(i) && !hidden.has(i)), [])
  assert.deepStrictEqual(ids.filter(t.isEgg), [])
})

test('pack: nothing our design pages name is hidden, but for what the author switched off', () => {
  const off = new Set(['twilightforest:uncrafting_table'])
  const hidden = t.readHidden(fs.readFileSync(t.HIDDEN, 'utf8')).ids.filter((i) => !t.isMagic(i) && !off.has(i))
  assert.deepStrictEqual(hidden.filter(t.isNamed), [])
  const pages = require('node:child_process').execFileSync('git', ['-C', REPO, 'ls-files', 'knowledge/gameplay', 'knowledge/world', 'knowledge/vision'], { encoding: 'utf8' }).split('\n').filter((f) => f.endsWith('.md'))
  assert.ok(pages.length > 50, 'found almost no pages')
  const found = []
  for (const f of pages) {
    const text = fs.readFileSync(path.join(REPO, f), 'utf8')
    const words = new Set(text.match(/[a-z0-9_]+:[a-z0-9_/]+/g))
    const bare = new Set((text.match(/`[a-z0-9_]+`/g) ?? []).map((w) => `twilightforest:${w.slice(1, -1)}`))
    for (const id of hidden) if (words.has(id) || bare.has(id)) found.push(`${id} in ${f}`)
  }
  assert.deepStrictEqual(found, [])
})

test('pack: the script that removes the magic trees\' recipes uses the tool\'s pattern', () => {
  const script = fs.readFileSync(path.join(KJS, 'server_scripts', 'faetouched_magic_trees.js'), 'utf8')
  const m = /output: \/(.*)\/ \}\)/.exec(script)
  assert.ok(m, 'no pattern found')
  assert.strictEqual(m[1], t.MAGIC.source)
})

test('pack: the portal is shut, the cores are off and the loot table holds no magic sapling', () => {
  const cfg = fs.readFileSync(path.join(REPO, 'minecraft', 'config', 'twilightforest-common.toml'), 'utf8')
  assert.match(cfg, /^\s*disablePortalCreation = true\r?$/m)
  for (const k of ['time', 'transformation', 'mining', 'sorting']) assert.match(cfg, new RegExp(`^\\s*${k}CoreRange = 0\\r?$`, 'm'))
  const loot = fs.readFileSync(path.join(KJS, 'data', 'twilightforest', 'loot_table', 'tree_cache.json'), 'utf8')
  assert.ok(!/(time|transformation|mining|sorting)_sapling/.test(loot))
})

console.log(`${count - failed} of ${count} passed`)
process.exitCode = failed ? 1 : 0
