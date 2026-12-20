#!/usr/bin/env node
// Tests for visualizer/src/shared/create-rates.ts: each expected number is
// worked by hand from the formula in the function's comment.
//   node tools/test-create-rates.js
'use strict'
const assert = require('node:assert/strict')
const path = require('node:path')
const { pathToFileURL } = require('node:url')

const tests = []
const test = (name, fn) => tests.push([name, fn])

async function main() {
  const r = await import(pathToFileURL(path.join(__dirname, '..', 'visualizer', 'src', 'shared', 'create-rates.ts')).href)

  test('millstone: speed is |rpm|/16 cut to a whole number, at least 1', () => {
    assert.equal(r.millSpeed(8), 1)
    assert.equal(r.millSpeed(-32), 2)
    assert.equal(r.millSpeed(256), 16)
    assert.equal(r.millTicks(100, 32), 51) // 100/2 + the tick that sets the timer
    assert.equal(r.millTicks(100, 256), 8) // ceil(100/16) = 7, + 1
    assert.equal(r.millTicks(100, 8), 101)
    assert.equal(r.millTicks(0, 64), Infinity)
    assert.equal(r.millTicks(100, 0), Infinity)
  })

  test('crushing wheels: 20 a tick at full speed for one item, slower by log2 of the stack', () => {
    // 256 rpm: 256/50*4 = 20.48, clamped to 20. 250 -> 10 after 12 ticks (applied), done on the 13th.
    assert.equal(r.crushTicks(250, 256, 1), 13)
    // A stack of 64 divides by 6: 3.4133 a tick. 250 - 68*3.4133 = 17.9 (<20) at tick 68, then 20 a tick: tick 69.
    assert.equal(r.crushTicks(250, 256, 64), 69)
    // 50 rpm: speed 4, one item still gets the clamp's 20 until applied, then 4 a tick:
    // 250 -> 10 at tick 12, then 6, 2, -2: tick 15.
    assert.equal(r.crushTicks(250, 50, 1), 15)
    assert.equal(r.crushTicks(250, 0, 1), Infinity)
  })

  test('press: 240 running ticks a cycle, stopping at 120', () => {
    assert.equal(r.pressSpeed(256), 30) // 1 + 59 * 0.5 = 30.5
    assert.equal(r.pressSpeed(32), 4) // 1 + 59/16 = 4.6875
    assert.equal(r.pressTicks(256), 10) // 4 + 4 + 2
    assert.equal(r.pressTicks(32), 62) // 30 + 30 + 2
    assert.equal(r.pressTicks(1), 242)
  })

  test('mixer: processing ticks from log2(512/rpm) and the duration', () => {
    assert.equal(r.mixTicks(100, 256), 57) // log2(2)=1 * 15 + 1 = 16, + 41
    assert.equal(r.mixTicks(100, 32), 102) // log2(16)=4 * 15 + 1 = 61, + 41
    assert.equal(r.mixTicks(0, 32), 102) // no duration counts as 100
    assert.equal(r.mixTicks(200, 64), 132) // log2(8)=3 * 30 + 1 = 91, + 41
    assert.equal(r.mixTicks(100, 100), 72) // (int)5.12 = 5, log2 = 2: 31 + 41
  })

  test('saw: |rpm|/24 a tick, then 20 more after the cut', () => {
    assert.equal(r.sawTicks(50, 240, 1), 7) // 10 a tick: 0 at tick 5 (cut), 20 -> 0 at tick 7
    assert.equal(r.sawTicks(50, 24, 1), 66) // 1 a tick: under 5 at tick 46, then 20
    assert.equal(r.sawTicks(50, 240, 10), 12) // duration x 2: 100 -> 0 at tick 10, then 2
  })

  test('deployer: 2500 timer units a cycle at 2 x rpm, at least 8', () => {
    assert.equal(r.deployerSpeed(256), 512)
    assert.equal(r.deployerSpeed(2), 8)
    assert.equal(r.deployerTicks(256), 5) // 1 + 2 * 2
    assert.equal(r.deployerTicks(2), 313) // 63 + 2 * 125
    assert.equal(r.deployerTicks(32), 40) // 64: 8 + 2 * 16
  })

  test('fan: the config time per 16 items, whatever the speed', () => {
    assert.equal(r.fanTicks(1), 151)
    assert.equal(r.fanTicks(16), 151)
    assert.equal(r.fanTicks(17), 301)
    assert.equal(r.fanTicks(64), 601)
    assert.equal(r.timing('create:splashing', 8, undefined).ticks, r.timing('create:splashing', 256, undefined).ticks)
  })

  test('timing: stress is impact x rpm x blocks, from the pack config', () => {
    assert.equal(r.timing('create:pressing', 64, undefined).stress, 512)
    assert.equal(r.timing('create:crushing', 128, 250).stress, 2048) // two wheels of 8
    assert.equal(r.timing('create:milling', -64, 100).stress, 256)
    assert.equal(r.timing('create:filling', 64, undefined).stress, 0)
    assert.equal(r.timing('create:splashing', 64, undefined).stress, 128)
    assert.equal(r.timing('create:milling', 999, 100).stress, 4 * 256) // capped at maxRotationSpeed
  })

  test('timing: runs a cycle, unknown types, vanilla cooking', () => {
    assert.equal(r.timing('create:crushing', 256, 250, { stack: 64 }).runs, 64)
    assert.equal(r.timing('create:pressing', 256, undefined, { stack: 64 }).runs, 1)
    assert.equal(r.timing('create:pressing', 256, undefined, { stack: 64, config: { ...r.PACK_CONFIG, bulkPressing: true } }).runs, 64)
    assert.equal(r.timing('create:mechanical_crafting', 64, undefined), null)
    assert.equal(r.timing('minecraft:smelting', 0, undefined).ticks, 200)
    assert.equal(r.timing('minecraft:blasting', 0, 60).ticks, 60)
    assert.equal(r.timing('create:emptying', 0, undefined).confirmed, false)
    for (const type of r.TIMED_TYPES) assert.ok(r.timing(type, 64, 100), type)
  })

  test('runsPerSecond and rpmFor', () => {
    assert.equal(r.runsPerSecond(r.timing('create:milling', 256, 100)), 2.5) // 20 / 8
    assert.equal(r.runsPerSecond(r.timing('create:milling', 64, 0)), 0)
    // One milling run a second needs 20 ticks or fewer: ceil(100/s) + 1 <= 20 from s = 6, so 96 rpm.
    assert.equal(r.rpmFor('create:milling', 1, 100), 96)
    assert.equal(r.rpmFor('create:milling', 3, 100), null) // 2.5 at most
    assert.equal(r.rpmFor('create:splashing', 1, undefined), null) // speed does not help a fan
    assert.equal(r.rpmFor('create:filling', 1, undefined), 1) // any speed: a spout needs none
    assert.equal(r.rpmFor('create:nothing', 1, undefined), null)
  })

  test('faster never means fewer runs a second', () => {
    for (const type of r.TIMED_TYPES) {
      let last = 0
      for (let rpm = 1; rpm <= 256; rpm++) {
        const now = r.runsPerSecond(r.timing(type, rpm, 150, { stack: 8 }))
        assert.ok(now >= last, `${type} at ${rpm}`)
        last = now
      }
    }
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
