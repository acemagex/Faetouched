#!/usr/bin/env node
// Tests for the pack's own loot tables (minecraft/kubejs/data/*/loot_table/).
//   node tools/test-loot-tables.js
//
// Minecraft 1.21 reads the table a `minecraft:loot_table` entry points at from "value". A table that
// still says "name" (the old field) fails to load as a whole, so its block drops nothing. Beautify
// 2.0.2 ships 11 of those; the pack holds mended copies.
'use strict'
const assert = require('node:assert/strict')
const fs = require('node:fs')
const path = require('node:path')

const DATA = path.join(__dirname, '..', 'minecraft', 'kubejs', 'data')
const WOODS = ['acacia', 'birch', 'crimson', 'dark_oak', 'jungle', 'mangrove', 'oak', 'spruce', 'warped']
const range = (n) => Array.from({ length: n + 1 }, (_, i) => String(i))
/** Beautify's broken tables: the block, the state its drop depends on, and every value that state takes in play. */
const MENDED = [
  ...WOODS.map((w) => ({ block: `${w}_trellis`, property: 'flowers', values: range(8) })),
  { block: 'hanging_pot', property: 'potflower', values: range(25) },
  { block: 'lamp_jar', property: 'fill_level', values: ['0', '5', '10', '15'] },
]

/** Every `minecraft:loot_table` entry in a table, however deep. */
function nested(json) {
  const out = []
  const walk = (v) => {
    if (Array.isArray(v)) v.forEach(walk)
    else if (v && typeof v === 'object') {
      if (v.type === 'minecraft:loot_table') out.push(v)
      Object.values(v).forEach(walk)
    }
  }
  walk(json.pools ?? [])
  return out
}

const tests = []
const test = (name, fn) => tests.push([name, fn])

test('every nested table in the pack\'s loot tables is named by "value"', () => {
  let read = 0
  for (const f of fs.readdirSync(DATA, { recursive: true }).map((x) => String(x).split(path.sep).join('/'))) {
    if (!/^[^/]+\/loot_table\/.*\.json$/.test(f)) continue
    read++
    for (const e of nested(JSON.parse(fs.readFileSync(path.join(DATA, f), 'utf8')))) assert.ok(e.value !== undefined && e.name === undefined, `${f}: a loot_table entry has "name" where 1.21 reads "value"`)
  }
  assert.ok(read > 0, 'no loot table read')
})

for (const { block, property, values } of MENDED) {
  test(`beautify:${block} drops itself or its filled table for every ${property}`, () => {
    const table = JSON.parse(fs.readFileSync(path.join(DATA, 'beautify', 'loot_table', 'blocks', `${block}.json`), 'utf8'))
    assert.equal(table.type, 'minecraft:block')
    assert.equal(table.pools.length, 1)
    const { entries } = table.pools[0]
    for (const e of entries) {
      assert.equal(e.conditions.length, 1)
      assert.equal(e.conditions[0].condition, 'minecraft:block_state_property')
      assert.equal(e.conditions[0].block, `beautify:${block}`)
      assert.deepEqual(Object.keys(e.conditions[0].properties), [property])
    }
    assert.deepEqual(entries.map((e) => e.conditions[0].properties[property]).sort((a, b) => a - b), values)
    const [empty, ...filled] = [...entries].sort((a, b) => a.conditions[0].properties[property] - b.conditions[0].properties[property])
    assert.equal(empty.type, 'minecraft:item')
    assert.equal(empty.name, `beautify:${block}`)
    for (const e of filled) {
      assert.equal(e.type, 'minecraft:loot_table')
      assert.match(e.value, /^beautify:blocks\/[a-z0-9_]+$/)
      assert.notEqual(e.value, `beautify:blocks/${block}`)
    }
    assert.equal(new Set(filled.map((e) => e.value)).size, filled.length)
  })
}

let failed = 0
for (const [name, fn] of tests) {
  try {
    fn()
    console.log(`ok   ${name}`)
  } catch (e) {
    failed++
    console.log(`FAIL ${name}\n     ${String(e.message).split('\n').join('\n     ')}`)
  }
}
console.log(`${tests.length - failed} of ${tests.length} passed`)
process.exitCode = failed ? 1 : 0
