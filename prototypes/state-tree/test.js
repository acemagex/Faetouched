#!/usr/bin/env node
'use strict'
// Does what the notes claim, with faults planted to show that each check bites.   node prototypes/state-tree/test.js
const assert = require('assert')
const fs = require('fs')
const { tempDirTillExit } = require('../../tools/temp.js')
const path = require('path')
const { check } = require('./check.js')
const { Engine } = require('./engine.js')
const T = require('./tree.js')
const stories = require('./stories.js')

const file = (n) => path.join(__dirname, n)
const raw = (n) => JSON.parse(fs.readFileSync(file(n), 'utf8'))
let passed = 0
const test = (name, fn) => { try { fn(); passed++; console.log(`  pass  ${name}`) } catch (e) { console.log(`  FAIL  ${name}\n${e.stack}`); process.exitCode = 1 } }

for (const n of ['leshy.tree.json', 'wisp.tree.json']) test(`${n} is good, with nothing to look at`, () => { const r = check(file(n)); assert.deepStrictEqual([r.errors, r.warnings], [[], []]) })

// ---- each fault an agent might write, and the words that must come back ----
const faults = {
  'a state that is not there': [(t) => { t.states['hunt.jog'].go[1].to = 'hunt.wallk' }, /hunt\.jog\.go\[2\]: there is no state "hunt\.wallk": did you mean "hunt\.walk"/],
  'a fact that is not there': [(t) => { t.states.calm.go[0].when = 'has(pray)' }, /calm\.go\[1\]: "has\(pray\)" there is no "pray": did you mean "prey"/],
  'a key that is not there': [(t) => { t.states.gore.cooldown = 5 }, /gore: there is no "cooldown" here/],
  'a task that is not there': [(t) => { t.states['calm.stroll'].do[0].type = 'wandr' }, /calm\.stroll\.do\[1\]: there is no task "wandr": did you mean "wander"/],
  'a mark the clip has not got': [(t) => { t.states.gore.do[1].at = 'strike' }, /gore\.do\[2\]\.at: the clip "gore" has no mark "strike"/],
  'a word that is never so': [(t) => { t.states['hunt.walk'].go[1].when = "going == 'stuck'" }, /going is never 'stuck': it is one of/],
  'a creature where a yes or no belongs': [(t) => { t.states.calm.go[0].when = 'prey' }, /gives a creature, and a yesno is wanted: ask has\(prey\)/],
  'JavaScript signs': [(t) => { t.states.gore.then[0].when = 'gap < 3 && off < 60' }, /cannot read "&" at character 9: write "and"/],
  'a state with no way out': [(t) => { delete t.states.staggered.most; t.states.staggered.go = [] }, /staggered: could last for ever: give it "most"/],
  'a move with no time limit': [(t) => { delete t.states['grab.carry'].most }, /grab\.carry: could last for ever/],
  'a fact nobody declared': [(t) => { delete t.facts.going }, /there is no fact "going": add "going": \{"type":"going"\} to "facts"/],
  'a quantity with no range': [(t) => { t.facts.gap = { type: 'rule', quantity: { type: 'health' } } }, /facts\.gap: a quantity needs "range"/],
  'a state that stays and ends': [(t) => { t.states.recover.stays = true }, /recover: "stays", but a task in it ends by itself and "then" leads on/],
  'a move that can fail and says not what then': [(t) => { delete t.states['hunt.leap'].otherwise }, /hunt\.leap: can fail and has no "otherwise", nor has any state around it within the one that commits/],
  'a clip that ends, and nothing after': [(t) => { delete t.states.recover.then }, /recover: its play will end, and there is no "then"/],
  'ways out that go round': [(t) => { t.states.recover.then = 'staggered' }, /ways out go round in a circle/],
  'a way out that could refuse': [(t) => { t.states.recover.rest = 20 }, /recover can refuse \(it has "rest"\)/],
  'a state nothing leads to': [(t) => { t.states['hunt.sprint'].go.shift() }, /gore: nothing leads here/],
  'a door another always takes first': [(t) => { t.states['hunt.walk'].go.push({ to: 'hunt.sprint', when: 'off < 5 and time_here > 20' }) }, /hunt\.walk\.go\[3\]: is never taken: whenever/],
  'a door hidden behind an "or"': [(t) => { t.states['hunt.sprint'].go = [{ to: 'hunt.jog', when: "ahead != 'open' or gap < 6" }, { to: 'gore', when: 'gap <= gore_range and off < 25' }] }, /hunt\.sprint\.go\[2\]: is never taken: whenever/],
  'arrived, and not answered': [(t) => { t.states.hunt.go[3].when = "going == 'no_way'" ; t.states['hunt.baffled'].go[0].when = "time_here >= 20 and going == 'under_way'" }, /hunt\.walk: goes somewhere \(by the go_to of hunt, where one door would do for all inside it\), and no door here or around it says what to do when it has arrived/],
  'two states that take turns from anywhere': [(t) => { t.anytime[1].when = 'airborne >= 8' }, /anytime\[3\]: and anytime\[2\] can both be open at once: it would go to and fro between fall and flounder/],
  'a door that is fetched back at once': [(t) => { t.states.calm.go[1].when = 'has(caller)'; delete t.states.called.rest }, /calm\.go\[2\]: leads to called while anytime\[4\] may still hold, which fetches it back to calm at once/],
  'a door to a state that is active already': [(t) => { t.states['hunt.jog'].go[1].to = 'hunt' }, /hunt\.jog\.go\[2\]: leads to hunt, which is active already whenever this is asked/],
  'a tree that may begin in a move': [(t) => { t.states.calm.start = [{ to: 'calm.dive', when: 'told_calm' }, { to: 'calm.stand' }]; t.states['calm.dive'] = { says: 'x', do: [{ type: 'play', clip: 'gore' }], then: 'recover' }; delete t.states.calm.stays; t.states['calm.stand'].stays = t.states['calm.stroll'].stays = true }, /start: may begin in calm\.dive, which does not stay/],
  'a must-open door left to odds that can all refuse': [(t) => { t.states.recover.then = [{ pick: 'odds', of: [{ to: 'grab', odds: 1 }, { to: 'gore', odds: 1 }] }] }, /recover\.then\[1\]: the last door of "then" must be open always: one of its choices needs no "when"/],
  'a hold from a mark that is not there': [(t) => { t.states['grab.reach'].while.grip.from = 'shut' }, /grab\.reach\.while\.grip: the clip "grab" has no mark "shut"/],
  'a condition that cannot hold': [(t) => { t.states['hunt.sprint'].go[0].when = 'gap < 5 and gap > 12' }, /hunt\.sprint\.go\[1\]: "gap < 5 and gap > 12" can never hold/],
  'a leap allowed and not answered': [(t) => { t.states.hunt.go[1].when = "ahead == 'round' and stage == 'none'" }, /hunt\.walk: allows way-finding to offer a leap, and no door/],
  'no way, and not answered': [(t) => { t.states.hunt.go[3].when = "going == 'arrived' and rise >= 2" }, /hunt\.sprint: goes somewhere .*, and no door here or around it says what to do when there is no way/],
  'memory of the wrong kind': [(t) => { t.states.grab.set.throw_at = 'prey' }, /grab\.set\.throw_at: "prey" is a creature, and "throw_at" keeps a place/],
  'ignoring what never comes': [(t) => { t.states['hunt.leap'].ignores = ['stunned'] }, /hunt\.leap\.ignores: nothing in "anytime" goes to "stunned"/],
  'a count from a state that is not there': [(t) => { t.facts.missed = { type: 'since_state', state: 'grab.mis' } }, /facts\.missed\.state: there is no state "grab\.mis": did you mean "grab\.miss"/],
  'an area with no bottom': [(t) => { delete t.area.under }, /area: needs one of the two: "under"/],
  'a question about an area it has not got': [(t) => { delete t.area }, /facts\.empty_for: asks about its area, and the file has no "area"/],
  'no plain words': [(t) => { delete t.states.calm.says }, /calm: needs "says"/],
  'a length that is not fixed': [(t) => { t.states.recover.most = 'gap * 2' }, /recover\.most: must be fixed when the file loads, and "gap" changes/],
}
for (const [name, [spoil, want]] of Object.entries(faults)) test(`refused: ${name}`, () => {
  const t = raw('leshy.tree.json')
  spoil(t)
  const r = check(file('leshy.tree.json'), JSON.stringify(t))
  assert.ok(r.errors.some((e) => want.test(e)), `wanted ${want}, got:\n${r.errors.join('\n') || 'nothing wrong'}`)
})
test('a byte-order mark does no harm', () => assert.deepStrictEqual(check(file('leshy.tree.json'), String.fromCharCode(0xFEFF) + fs.readFileSync(file('leshy.tree.json'), 'utf8')).errors, []))
test('seen: a rule whose name nobody here knows', () => {
  const t = raw('wisp.tree.json')
  t.facts.light = { type: 'rule', quantity: { type: 'faetouched:light_level' }, range: [0, 15] }
  assert.match(check(file('wisp.tree.json'), JSON.stringify(t)).warnings.join(), /facts\.light\.quantity: no rule "faetouched:light_level" is known here/)
})
test('refused: a key written twice', () => {
  const text = fs.readFileSync(file('leshy.tree.json'), 'utf8').replace('"says": "Jogs.",', '"says": "Jogs.", "stays": true,')
  assert.match(check(file('leshy.tree.json'), text).errors.join(), /"stays": is written twice/)
})
test('seen: two states that would go to and fro', () => {
  const t = raw('leshy.tree.json')
  t.states['hunt.walk'].go[1].when = 'gap > 3'
  t.states['hunt.jog'].go[1].when = 'gap < 5'
  assert.match(check(file('leshy.tree.json'), JSON.stringify(t)).warnings.join(), /go to and fro every tick/)
})

// ---- the stories, and each run again from its log alone ----
const tmp = tempDirTillExit('state-tree-')
for (const n of stories.names) test(`story ${n}, and again from its log`, () => {
  const log = path.join(tmp, n + '.log'), r = T.play(path.join(stories.dir, n + '.json'), log)
  assert.deepStrictEqual(r.wrong, [])
  if (/save_and_load/.test(JSON.stringify(r.story))) return // a log of one life: a load begins another
  const back = T.again(log)
  assert.ok(back.told.length > 2)
  assert.deepStrictEqual(back.got, back.told)
})
test('control: a log with one fact changed does not come out the same', () => {
  const log = path.join(tmp, 'hunt-gore-throw.log'), text = fs.readFileSync(log, 'utf8')
  assert.strictEqual(text.split('gap=4.6').length, 2)
  fs.writeFileSync(path.join(tmp, 'other.log'), text.replace('gap=4.6', 'gap=6.6'))
  const back = T.again(path.join(tmp, 'other.log'))
  assert.notDeepStrictEqual(back.got, back.told)
})
test('a question asked of a log afterwards', () => {
  const log = path.join(tmp, 'hunt-gore-throw.log')
  assert.match(T.why(log, 'gore', 35), /hunt\.sprint\.go\[1\] was shut: not gap \(25\) <= gore_range \(5\)/)
  assert.match(T.why(log, 'gore', 40), /hunt\.sprint\.go\[1\] was taken/)
  assert.match(T.why(log, 'gore', 5), /no door there leads to gore/)
})
test('control: a story that expects the wrong thing fails', () => {
  const s = raw('stories/on-a-pillar.json')
  s.steps[1].expect = 'calm.stand'
  s.tree = file('leshy.tree.json')
  fs.writeFileSync(path.join(tmp, 's.json'), JSON.stringify(s))
  assert.match(T.play(path.join(tmp, 's.json')).wrong.join(), /expected calm\.stand, and it is in hunt\.baffled/)
})

// ---- the engine's own rules ----
const sound = (r) => { assert.deepStrictEqual(r.errors, []); return r.tree }
const small = (states, more = {}) => sound(check('x', JSON.stringify({ format: 1, start: 'a', facts: { n: { type: 'rule', quantity: { type: 'health' }, range: [0, 10] }, yes: { type: 'rule', condition: { type: 'chance' } } }, states, ...more })))
test('what commits is not broken off from around it, whose tasks wait and go on', () => {
  const t = small({ out: { says: 'o', start: 'out.a', do: [{ type: 'wander' }], stays: true, go: [{ to: 'away', when: 'n > 5' }] }, 'out.a': { says: 'a', go: [{ to: 'out.move', when: 'yes' }] },
    'out.move': { says: 'm', commits: true, most: 10, otherwise: 'out.a', while: { glow: 1 } }, away: { says: 'w', stays: true, go: [{ to: 'out', when: 'n < 1' }] } }, { start: 'out' })
  const paused = [], started = [], e = new Engine(t, { host: { start: (k) => started.push(k.type), pause: (k) => paused.push(k.paused) } })
  e.tick({ n: 2, yes: false }); e.tick({ yes: true }); assert.strictEqual(e.at, 'out.move')
  for (let i = 0; i < 9; i++) { e.tick({ n: 9, yes: false }); assert.strictEqual(e.at, 'out.move') }
  e.tick({}); assert.strictEqual(e.at, 'out.a'); e.tick({}); assert.strictEqual(e.at, 'away')
  assert.deepStrictEqual([paused, started], [[true, false], ['wander']])
})
test('what ends is stopped before what follows begins, so a late stop can undo nothing new', () => {
  const t = small({ a: { says: 'a', stays: true, do: [{ type: 'wander' }], while: { glow: 1 }, go: [{ to: 'b', when: 'yes' }] }, b: { says: 'b', stays: true, do: [{ type: 'wander' }], while: { glow: 2 }, go: [{ to: 'a', when: 'not yes' }] } })
  const did = [], e = new Engine(t, { host: { start: (k) => did.push(`start ${k.state}`), stop: (k) => did.push(`stop ${k.state}`) } })
  e.tick({ n: 1, yes: false }); e.tick({ yes: true })
  assert.deepStrictEqual(did, ['start a', 'stop a', 'start b'])
  assert.strictEqual(e.holds.glow, 2)
})
test('refused: a limit that leads back inside the state that ran out', () => {
  const r = check('x', JSON.stringify({ format: 1, start: 'a', facts: { yes: { type: 'rule', condition: { type: 'chance' } } }, states: { a: { says: 'a', stays: true, go: [{ to: 'x', when: 'yes' }] },
    x: { says: 'x', start: 'x.a', most: 10, otherwise: 'x.b' }, 'x.a': { says: 'xa', go: [{ to: 'a', when: 'yes' }] }, 'x.b': { says: 'xb', go: [{ to: 'a', when: 'yes' }] } } }))
  assert.match(r.errors.join(), /x\.b: its ways out go round in a circle/)
})
test('an anytime pick leaves alone the state that is active, and what it ignores', () => {
  const t = small({ a: { says: 'a', stays: true, ignores: ['c'], go: [] }, b: { says: 'b', stays: true, ignores: ['c'], go: [{ to: 'a', when: 'n > 9 and not yes' }] }, c: { says: 'c', stays: true, go: [{ to: 'a', when: 'n > 9 and not yes' }] } }, { anytime: [{ pick: 'best', when: 'yes', of: [{ to: 'c', score: 9 }, { to: 'b', score: 1 }] }] })
  const log = [], e = new Engine(t, { log: (l) => log.push(l) })
  e.tick({ n: 1, yes: false }); for (let i = 0; i < 6; i++) e.tick({ yes: true })
  assert.strictEqual(log.length, 2, log.join('\n')) // a to b, and b is left alone
  assert.match(log[1], /a -> b/)
})
test('odds that all come to nothing still lead on where something must', () => {
  const t = small({ a: { says: 'a', start: [{ pick: 'odds', of: [{ to: 'a.x', odds: 'n' }, { to: 'a.y', odds: 'n' }] }], stays: true, go: [{ to: 'b', when: 'yes' }] }, 'a.x': { says: 'x' }, 'a.y': { says: 'y' }, b: { says: 'b', stays: true, go: [{ to: 'a', when: 'not yes' }] } })
  const e = new Engine(t)
  e.tick({ n: 0, yes: false })
  assert.strictEqual(e.at, 'a.y')
})
test('a failure around it comes before "then" within, in the same tick', () => {
  const t = small({ a: { says: 'a', stays: true, go: [{ to: 'o', when: 'yes' }] }, o: { says: 'o', start: 'o.i', do: [{ type: 'cross' }], then: 'a', otherwise: 'bad' }, 'o.i': { says: 'i', do: [{ type: 'give', outcome: { type: 'chance' } }], then: 'a' }, bad: { says: 'bad', stays: true, go: [{ to: 'a', when: 'n > 9' }] } })
  const e = new Engine(t)
  e.tick({ n: 1, yes: true }); e.tick({}); assert.strictEqual(e.at, 'o.i')
  e.tick({}, { fail: { cross: 'x' }, done: ['give'] })
  assert.strictEqual(e.at, 'bad')
})
test('"set" is done before "start" is asked', () => {
  const t = small({ a: { says: 'a', stays: true, go: [{ to: 'o', when: 'yes' }] }, o: { says: 'o', stays: true, set: { m: '7' }, start: [{ to: 'o.x', when: 'm == 7' }, { to: 'o.y' }], go: [{ to: 'a', when: 'n > 9' }] }, 'o.x': { says: 'x' }, 'o.y': { says: 'y' } }, { memory: { m: { is: 'number', says: 'm' } } })
  const e = new Engine(t)
  e.tick({ n: 1, yes: true }); e.tick({})
  assert.strictEqual(e.at, 'o.x')
})
test('one change a tick at most, so two doors that are always open cannot hang it', () => {
  const t = small({ a: { says: 'a', stays: true, go: [{ to: 'b', when: 'n >= 0' }] }, b: { says: 'b', stays: true, go: [{ to: 'a', when: 'n >= 0' }] } })
  const log = [], e = new Engine(t, { log: (l) => log.push(l) })
  for (let i = 0; i < 10; i++) e.tick({ n: 1, yes: false })
  assert.strictEqual(log.length, 10)
})
test('the decision is made on the rounded number, the one the log shows', () => {
  const t = small({ a: { says: 'a', stays: true, go: [{ to: 'b', when: 'n < 5' }] }, b: { says: 'b', stays: true, go: [{ to: 'a', when: 'yes' }] } })
  const e = new Engine(t)
  e.tick({ n: 4.998, yes: false }); e.tick({ n: 4.998, yes: false })
  assert.strictEqual(e.at, 'a') // 4.998 is read as 5
  e.tick({ n: 4.99, yes: false })
  assert.strictEqual(e.at, 'b')
})
test('a pick by score takes the best that will have it, and the log has every score', () => {
  const t = small({ a: { says: 'a', stays: true, go: [{ pick: 'best', when: 'yes', of: [{ to: 'b', score: '10 - n' }, { to: 'c', score: 'n' }] }] },
    b: { says: 'b', stays: true, go: [{ to: 'a', when: 'not yes' }] }, c: { says: 'c', rest: 50, stays: true, go: [{ to: 'a', when: 'not yes' }] } })
  const log = [], e = new Engine(t, { log: (l) => log.push(l) })
  e.tick({ n: 8, yes: false }); e.tick({ yes: true }); assert.strictEqual(e.at, 'c')
  assert.match(log[1], /best of b 2, c 8/)
  e.tick({ yes: false }); e.tick({ yes: true }); assert.strictEqual(e.at, 'b') // c rests
})
test('a refusal is logged once, not every tick', () => {
  const r = T.play(path.join(stories.dir, 'reload-mid-gore.json'))
  assert.strictEqual(r.lines.filter((l) => /hunt\.sprint refused gore/.test(l)).length, 1)
})
test('ticks since a state of its own: 999 before, 0 within, counting after, and kept over a load', () => {
  const t = small({ a: { says: 'a', stays: true, go: [{ to: 'b', when: 'yes and since_b > 5' }] }, b: { says: 'b', stays: true, go: [{ to: 'a', when: 'not yes' }] } }, { facts: { yes: { type: 'rule', condition: { type: 'chance' } }, since_b: { type: 'since_state', state: 'b' } } })
  const e = new Engine(t)
  e.tick({ yes: false }); assert.strictEqual(e.get('since_b'), 999)
  e.tick({ yes: true }); assert.deepStrictEqual([e.at, e.get('since_b')], ['b', 0])
  e.tick({ yes: false }); assert.strictEqual(e.at, 'a')
  for (let i = 0; i < 3; i++) { e.tick({ yes: true }); assert.strictEqual(e.at, 'a') }
  const l = Engine.load(t, JSON.parse(JSON.stringify(e.save())))
  l.tick({ yes: true }); l.tick({ yes: true }); assert.strictEqual(l.at, 'a') // five ticks, over the load
  l.tick({ yes: true }); assert.strictEqual(l.at, 'b')
})
test('one that comes back fresh keeps no state, no memory and no rest', () => {
  const t = small({ a: { says: 'a', stays: true, go: [{ to: 'b', when: 'yes' }] }, b: { says: 'b', rest: 50, set: { m: '7' }, stays: true, go: [{ to: 'a', when: 'not yes' }] } }, { comes_back: 'fresh', memory: { m: { is: 'number', says: 'm' } } })
  const e = new Engine(t)
  e.tick({ n: 1, yes: true }); e.tick({}); assert.strictEqual(e.at, 'b')
  e.tick({ yes: false }); e.tick({ yes: true }); assert.strictEqual(e.at, 'a') // it rests
  const l = Engine.load(t, JSON.parse(JSON.stringify(e.save())))
  l.tick({ yes: true }); assert.deepStrictEqual([l.at, l.memory.m], ['a', 0])
  l.tick({ yes: true }); assert.strictEqual(l.at, 'b')
})
test('odds come out as written, and the same seed gives the same', () => {
  const t = small({ a: { says: 'a', stays: true, go: [{ pick: 'odds', when: 'yes', of: [{ to: 'b', odds: 1 }, { to: 'c', odds: 3 }] }] }, b: { says: 'b', stays: true, go: [{ to: 'a', when: 'yes' }] }, c: { says: 'c', stays: true, go: [{ to: 'a', when: 'yes' }] } })
  const go = (seed) => { const e = new Engine(t, { seed }), got = []; for (let i = 0; i < 8000; i++) { e.tick({ n: 1, yes: true }); if (e.at !== 'a') got.push(e.at) } return got }
  const one = go(5), share = one.filter((x) => x === 'c').length / one.length
  assert.ok(Math.abs(share - 0.75) < 0.02, String(share))
  assert.deepStrictEqual(go(5), one)
  assert.notDeepStrictEqual(go(6), one)
})

// ---- at random ----
for (const [n, runs] of [['leshy.tree.json', 400], ['wisp.tree.json', 100]]) test(`${n} at random: every state come to, every door taken there or in a story, nothing left running, nothing over its time`, () => {
  const w = T.wild(T.load(file(n)).tree, runs, 4000)
  const told = stories.names.flatMap((s) => T.play(path.join(stories.dir, s + '.json')).lines).map((l) => (/ \[(.+\])\]$/.exec(l) || [])[1])
  assert.deepStrictEqual([w.unseen, w.untaken.filter((d) => !told.includes(d))], [[], []])
  assert.deepStrictEqual(Object.keys(w.trouble), [])
  assert.ok(w.flickers * 10000 <= w.runs * w.ticks, `to and fro ${w.flickers} times: ${(w.sample || []).join(' | ')}`)
  console.log(`        ${w.runs * w.ticks} ticks, ${w.changes} changes; to and fro ${w.flickers} times; only in a story: ${w.untaken.join(', ') || 'none'}`)
})
test('control: the random run sees a state the checker cannot prove dead', () => {
  const t = raw('leshy.tree.json')
  t.states['hunt.sprint'].go[0].when = 'gap * gap < 0 - 1 and off < 25' // past the checker's arithmetic
  const r = check(file('leshy.tree.json'), JSON.stringify(t))
  assert.deepStrictEqual(r.errors, [])
  assert.deepStrictEqual(T.wild(r.tree, 200, 3000).unseen, ['gore', 'turn'])
})
console.log(`${passed} passed${process.exitCode ? ', some failed' : ''}`)
