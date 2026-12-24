// The plant editor's model: what it opens, what it says is wrong, what a save writes, and the plot it plays.
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { readdirSync, readFileSync } from 'node:fs'
import { join } from 'node:path'
import { fileURLToPath } from 'node:url'
import { parseJsonText } from '../components/editor/json-text.ts'
import { toPointer, type Json, type JsonObject } from '../components/editor/pointer.ts'
import type { SchemaFiles, SchemaNode } from '../components/editor/schema.ts'
import { change, redo, startHistory, undo, type History } from '../components/editor/history.ts'
import { addExamples, EXAMPLES } from './examples.ts'
import { addPair, addPlant, edited, fileNameFrom, fileNameProblem, filesOf, openGarden, pairsOf, PACK, rebased, rebasedHistory, removePairs, removePlant, setName, shownName, speciesFile, written, type Garden } from './garden.ts'
import { MADE, madeFile, STARTING, textsOf } from './made.ts'
import { check } from './problems.ts'
import { read } from './readers.ts'
import { boardIndex, EMPTY_PLOT, harvestAt, runPlot, startPlot, type Plot, type Words } from './plot.ts'
import { stageOf } from './rules.ts'
import { allTies, tiesOn } from './why.ts'

const ROOT = fileURLToPath(new URL('../../../', import.meta.url))
const SCHEMAS = join(ROOT, 'suite/trellis/schemas')
const schemas: SchemaFiles = Object.fromEntries(readdirSync(SCHEMAS).filter((f) => f.endsWith('.schema.json')).map((f) => [`trellis/schemas/${f}`, parseJsonText(readFileSync(join(SCHEMAS, f), 'utf8')) as SchemaNode]))
const items = new Set(readFileSync(join(ROOT, 'reference/dumps/item.txt'), 'utf8').split(/\r?\n/))

const texts = textsOf(PACK)
const pack = openGarden(PACK, texts)
const checked = (garden: Garden) => check(PACK, schemas, garden, pack.rest, (i) => items.has(i))
/** `/species/dewcap/water: Needs …` */
const said = (garden: Garden) => checked(garden).problems.map((p) => `${toPointer(p.path)}: ${p.message}`)
const id = (name: string) => `faetouched:${name}`
const [first, second] = Object.keys(pack.garden.species)

test('the pack\'s own garden opens whole, has nothing wrong, and is not touched by a save with no change', () => {
  assert.deepEqual(pack.broken, [])
  assert.ok(Object.keys(pack.garden.species).length >= 4 && pairsOf(pack.garden).length > 0)
  assert.deepEqual(said(pack.garden), [])
  assert.deepEqual(written(PACK, texts, pack.garden), [])
})

test('a new plant is one file, its pair a line, its name a language line, its ID on the headless list, and nothing else', () => {
  const pairs = Object.keys(pack.garden.pairs)[0]
  let g = addPlant(pack.garden, 'test_bloom', 'Tést Bloom!', pack.garden.species[first] as JsonObject)
  g = addPair(g, id(first), id('test_bloom'), id(second))
  assert.deepEqual(said(g).filter((l) => !l.includes('already give')), [])
  const out = written(PACK, texts, g)
  assert.deepEqual(out.map((c) => c.file).sort(), [`${PACK.data}pairs/${pairs}.json`, PACK.lang, `${PACK.data}species/test_bloom.json`, PACK.known].sort())
  const file = out.find((c) => c.file.includes('/species/'))!
  assert.equal(file.before, null)
  assert.equal(file.after, JSON.stringify({ ...(pack.garden.species[first] as JsonObject), model: 'test_bloom' }, null, 2) + '\n')
  for (const c of out) {
    if (c.before === null) continue
    // whole lines come in, and no line but a comma's changes
    const [was, now] = [c.before, c.after!].map((t) => t.split(/\r?\n/).map((l) => l.replace(/,$/, '')))
    let at = 0
    for (const l of now) if (l === was[at]) at++
    assert.equal(at, was.length, `${c.file} keeps every line it had`)
  }
  assert.match(out.find((c) => c.file === PACK.lang)!.after!, /"trellis\.species\.faetouched\.test_bloom": "Tést Bloom!"/)
})

test('a name that is only the file\'s name spelled out needs no language line; another gets one, and an emptied one loses it', () => {
  const g = addPlant(pack.garden, 'test_bloom', 'Test Bloom', pack.garden.species[first] as JsonObject)
  assert.equal(shownName(PACK, g, 'test_bloom'), 'Test Bloom')
  assert.ok(!written(PACK, texts, g).some((c) => c.file === PACK.lang))
  const named = setName(pack.garden, first, 'Another Name')
  assert.equal(shownName(PACK, named, first), 'Another Name')
  assert.deepEqual(written(PACK, texts, named).map((c) => c.file), [PACK.lang])
  assert.deepEqual(setName(named, first, '').names, pack.garden.names)
  // the field holds what is typed, on the way through the plant's own name too
  const own = shownName(PACK, pack.garden, first)
  assert.equal(setName(pack.garden, first, own).names[first], own)
  assert.deepEqual(written(PACK, texts, setName(pack.garden, first, own)), [])
  // a line that stands in the file with a space at its end is no change
  const spaced = { ...texts, [PACK.lang!]: JSON.stringify({ [`trellis.species.${PACK.ns}.${first}`]: 'Dew ' }) }
  assert.deepEqual(written(PACK, spaced, openGarden(PACK, spaced).garden), [])
  assert.match(fileNameProblem(pack.garden, 'nul')!, /Windows/)
  assert.equal(fileNameFrom(' Crème  brûlée 2! '), 'creme_brulee_2')
  assert.match(fileNameProblem(pack.garden, first)!, /already/)
  assert.match(fileNameProblem(pack.garden, 'Two Words')!, /small letters/)
  assert.equal(fileNameProblem(pack.garden, 'two_words'), null)
})

test('a plant taken out takes its file, its pairs and its lines with it', () => {
  const g = addPair(addPlant(pack.garden, 'test_bloom', 'Bloom', pack.garden.species[first] as JsonObject), id(first), id('test_bloom'), id(second))
  assert.deepEqual(removePlant(PACK, g, 'test_bloom'), pack.garden)
  const p = pairsOf(pack.garden)[0]
  const gone = p.child.slice(PACK.ns.length + 1)
  const out = written(PACK, texts, removePlant(PACK, pack.garden, gone))
  assert.deepEqual(out.find((c) => c.file === speciesFile(PACK, gone))?.after, null)
  for (const c of out) if (c.after !== null) assert.ok(!c.after.includes(`"${p.child}"`) || c.after.includes(`as ${p.child}`), `${c.file} still names ${p.child}`)
})

test('a plant that shares its name with a weed leaves the weed its line in the list of IDs', () => {
  const weed = Object.keys(pack.rest.weeds)[0].slice(PACK.ns.length + 1)
  const g = addPlant(pack.garden, weed, 'Twin', pack.garden.species[first] as JsonObject)
  const saved = { ...texts, ...Object.fromEntries(written(PACK, texts, g).map((c) => [c.file, c.after!])) }
  const out = written(PACK, saved, removePlant(PACK, openGarden(PACK, saved).garden, weed))
  assert.deepEqual(out.map((c) => c.file).sort(), [PACK.lang, speciesFile(PACK, weed)].sort())
})

test('what stands in the way in a file the editor does not write is told with that file', () => {
  const [tier, value] = Object.entries(pack.rest.tiers)[0]
  const rest = { ...pack.rest, tiers: { ...pack.rest.tiers, [tier]: { ...(value as JsonObject), strange: 1 } } }
  const { problems } = check(PACK, schemas, pack.garden, rest, (i) => items.has(i))
  assert.equal(problems.length, 1)
  assert.deepEqual(problems[0].path, [])
  assert.match(problems[0].message, new RegExp(`trellis/tier/${tier.split(':')[1]}\\.json: .*strange.*by hand`))
  // and a pair whose plant can't be read says so, where "no such plant" would be untrue
  const p = pairsOf(pack.garden)[0]
  const name = p.child.split(':')[1]
  const open = openGarden(PACK, { ...texts, [speciesFile(PACK, name)]: '// a note\n{}' })
  const lines = check(PACK, schemas, open.garden, open.rest, (i) => items.has(i), open.broken.map((b) => b.file)).problems
  assert.ok(lines.length > 0 && lines.every((l) => /can't be read/.test(l.message)))
})

test('mistakes are told at their field, in plain words', () => {
  const cases: [key: string, value: Json | undefined, says: RegExp][] = [
    ['tier', 12, /Must be .*1.*11/],
    ['tier', 2.5, /whole number/],
    ['tier', undefined, /Needs a value/],
    ['water', 0, /Must be .*0/],
    ['water', 'soon', /Needs a number/],
    ['growth', 0.01, /Must be .*0\.05/],
    ['wilt', 2_000_000, /Must be .*1,?000,?000/],
    ['hardiness', -1, /Must be .*0/],
    ['mana', -5, /Must be .*0/],
    ['difficulty', 5000, /Must be .*1,?000/],
    ['model', 'Dew Cap', /isn't/],
    ['model', undefined, /art/],
    ['produce', 'wheat', /full ID/],
    ['produce', 'minecraft:wheet', /no item minecraft:wheet/],
    ['colour', 'red', /isn't a field/],
  ]
  for (const [key, value, says] of cases) {
    const lines = said(edited(pack.garden, ['species', first, key], value))
    assert.equal(lines.length, 1, `${key} = ${JSON.stringify(value)}: ${JSON.stringify(lines)}`)
    assert.ok(lines[0].startsWith(`/species/${first}/${key}: `), lines[0])
    assert.match(lines[0], says)
    assert.doesNotMatch(lines[0], /species a:b|undefined|\[object/)
  }
  assert.deepEqual(said(edited(pack.garden, ['species', first, 'produce'], 'minecraft:wheat')), [])
})

test('mistakes in a pair are told at the plant that is wrong', () => {
  const p = pairsOf(pack.garden)[0]
  const n = pairsOf(pack.garden).filter((q) => q.file === p.file).length
  const at = `/pairs/${p.file}/pairs/${n}`
  const last = (g: Garden) => said(g).filter((l) => l.startsWith(at))
  assert.match(last(addPair(pack.garden, id(first), id(first), id(second)))[0], new RegExp(`^${at}/parents/1: .* own kind`))
  assert.match(last(addPair(pack.garden, p.parents[1], p.parents[0], id(first)))[0], new RegExp(`^${at}/parents/1: .*already give`))
  assert.match(last(addPair(pack.garden, id(`${first}x`), id(second), p.child))[0], new RegExp(`^${at}/parents/0: There is no plant faetouched:${first}x; did you mean faetouched:${first}`))
  assert.match(last(addPair(pack.garden, id(first), id(second), ''))[0], new RegExp(`^${at}/child: Choose a plant`))
})

test('what the mod only warns of is a note, and stops nothing', () => {
  const g = addExamples(PACK, pack.garden)
  const { problems, notes } = checked(edited(g, ['species', 'example_crown', 'tier'], 1))
  assert.deepEqual(problems, [])
  assert.ok(notes.some((n) => n.rule === 'tier' && /below a parent/.test(n.message)))
  assert.equal(notes.filter((n) => n.rule === 'example').length, EXAMPLES.length)
  const twins = checked(setName(pack.garden, first, shownName(PACK, pack.garden, second))).notes
  assert.equal(twins.filter((n) => n.rule === 'twin').length, 2)
  const alone = checked(removePairs(pack.garden, () => true))
  assert.ok(alone.notes.some((n) => /can't be won.*whose two parents are/.test(n.message)))
})

test('the editor finds nothing wrong exactly where the mod\'s load refuses nothing', () => {
  const values: (Json | undefined)[] = [undefined, null, true, '', '5', 'a b', 'x:y', 'dewcap', [], {}, -1, 0, 0.049, 0.05, 0.5, 1, 1.5, 11, 12, 1000, 1001, 1e6, 1e6 + 1]
  const sound = pack.garden.species[first] as JsonObject
  let refusedOnes = 0
  for (const key of [...Object.keys(sound), 'produce', 'stranger']) {
    for (const value of values) {
      if (key === 'model' && (value === undefined || value === '')) continue // the pack's own check asks for one, the mod does not
      const g = edited(pack.garden, ['species', first, key], value)
      const mod = read(filesOf(PACK, g, pack.rest), (i) => items.has(i))
      const mine = checked(g).problems
      const dropped = mod.warnings.some((w) => w.includes('is no item'))
      // the schema is stricter about text: a number is no name, and a name has a pattern
      const stricter = mine.every((p) => ['type', 'pattern'].includes(p.rule))
      if (mod.refused.length > 0 || dropped) {
        refusedOnes++
        assert.ok(mine.length > 0, `${key} = ${JSON.stringify(value)}: the mod says ${mod.refused[0] ?? mod.warnings[0]}, the editor nothing`)
      } else assert.ok(mine.length === 0 || stricter, `${key} = ${JSON.stringify(value)}: the mod takes it, the editor says ${mine[0]?.message}`)
    }
  }
  assert.ok(refusedOnes > 100)
})

test('undo goes back over a change, and a save after it writes nothing', () => {
  let h = startHistory(pack.garden)
  h = change(h, edited(h.now, ['species', first, 'water'], 99), 'Water')
  assert.deepEqual(written(PACK, texts, h.now).map((c) => c.file), [speciesFile(PACK, first)])
  h = undo(h)
  assert.deepEqual(written(PACK, texts, h.now), [])
})

test('files that changed on disk meanwhile keep what is new in them, under the author\'s own changes', () => {
  let mine = edited(pack.garden, ['species', first, 'water'], 99)
  mine = addPlant(mine, 'test_bloom', 'Tést', pack.garden.species[first] as JsonObject)
  mine = addPair(mine, id(first), id('test_bloom'), id(second))
  const p = pairsOf(pack.garden)[0]
  mine = removePairs(mine, (q) => q.child === p.child && q.parents.join() === p.parents.join())
  let disk = edited(pack.garden, ['species', first, 'mana'], 77)
  disk = addPlant(disk, 'theirs', 'Theirs', pack.garden.species[first] as JsonObject)
  disk = addPair(disk, id(second), id('theirs'), id(first))
  const out = rebased(pack.garden, mine, disk)
  assert.equal((out.species[first] as JsonObject).water, 99)
  assert.equal((out.species[first] as JsonObject).mana, 77)
  assert.ok('theirs' in out.species && 'test_bloom' in out.species)
  assert.equal(out.names.test_bloom, 'Tést')
  const has = (a: string, b: string) => pairsOf(out).some((q) => q.parents.join() === [a, b].join())
  assert.ok(has(id(first), id('test_bloom')) && has(id(second), id('theirs')) && !has(...p.parents))
  assert.deepEqual(rebased(pack.garden, pack.garden, disk), disk)
})

test('a name given to a plant that is gone from the files goes with it', () => {
  const mine = setName(pack.garden, first, 'Mine')
  const out = rebased(pack.garden, mine, removePlant(PACK, pack.garden, first))
  assert.ok(!(first in out.species) && !(first in out.names))
})

test('undo past newer files takes back the author\'s own changes, and never what is new in the files', () => {
  const step = (h: History<{ garden: Garden }>, g: Garden, what: string) => change(h, { garden: g }, what)
  let h = startHistory({ garden: pack.garden })
  h = step(h, edited(h.now.garden, ['species', first, 'water'], 98), 'Water')
  h = step(h, edited(h.now.garden, ['species', first, 'growth'], 97), 'Growth')
  h = undo(h)
  const file = speciesFile(PACK, second)
  const newer = { ...texts, [file]: JSON.stringify({ ...(pack.garden.species[second] as JsonObject), mana: 77 }) }
  h = rebasedHistory(h, pack.garden, openGarden(PACK, newer).garden)
  assert.deepEqual(written(PACK, newer, h.now.garden).map((c) => c.file), [speciesFile(PACK, first)])
  const on = redo(h).now.garden.species
  assert.deepEqual([(on[first] as JsonObject).water, (on[first] as JsonObject).growth, (on[second] as JsonObject).mana], [98, 97, 77])
  assert.deepEqual(written(PACK, newer, undo(h).now.garden), [])
})

test('a file that is no JSON is named, and the rest opens', () => {
  const file = speciesFile(PACK, first)
  const o = openGarden(PACK, { ...texts, [file]: '{ "tier": 1,, }' })
  assert.deepEqual(o.broken.map((b) => b.file), [file])
  assert.ok(!(first in o.garden.species) && second in o.garden.species)
})

test('the files the mod\'s own loader reads in its tests are what the editor saves today', () => {
  const now = readFileSync(MADE, 'utf8').replaceAll('\r\n', '\n')
  assert.equal(now, madeFile(), 'the editor saves other files than the mod was shown: node visualizer/src/garden-editor/made.ts, then the mod\'s tests')
})

// ---- the plot (on the mod's starting garden, whose numbers the author does not change)

const mod = openGarden(STARTING, textsOf(STARTING))
const { data } = read(filesOf(STARTING, mod.garden, mod.rest))
const t = (name: string) => `trellis_test:${name}`
const bare = (v: string) => v.slice(v.indexOf(':') + 1)
const words: Words = { plant: bare, weed: bare, pest: bare }
const plot = (tiles: Plot['tiles'], o: Partial<Plot> = {}): Plot => ({ ...EMPTY_PLOT, minutes: 5, tiles, ...o })
const care = (o: Partial<Plot['care']>) => ({ ...EMPTY_PLOT.care, cross: false, ...o })

test('a plant left alone goes through its stages on time, stops when dry, and dies', () => {
  const p = plot({ '1,1': { plant: { id: t('dewcap'), bred: 0 } } }, { care: care({ water: 'never' }) })
  const run = runPlot(data, p, words)
  const at = boardIndex(p, 1, 1)
  const stage = (second: number) => stageOf(data, run.frames[second].cells[at].plant!)
  // dewcap: 20 s a step, 50 s of water, 45 s dry
  assert.deepEqual([0, 19, 20, 39, 40, 49].map(stage), [0, 0, 1, 1, 2, 2])
  assert.deepEqual(run.events.map((e) => [e.second, e.kind]), [[50, 'dry'], [95, 'wilted']])
  assert.equal(run.frames[95].cells[at].plant, null)
  assert.equal(run.length, 300)
})

test('watered, two of a kind are harvested together at the end, the one from a ring twice over; by hand they leave seeds', () => {
  const one = (ring?: true) => ({ plant: { id: t('dewcap'), bred: 0 }, ...(ring && { ring }) })
  const run = runPlot(data, plot({ '1,1': one(), '2,1': one(true), '4,3': { plant: { id: t('starglass'), bred: 0 } } }, { minutes: 2, tier: 1, care: care({}) }), words)
  const h = harvestAt(run.frames.at(-1)!)
  assert.deepEqual(h.groups.map((g) => [g.id, g.tiles.length, g.enchanted, g.gain]), [[t('dewcap'), 2, 1, 7.5]])
  assert.equal(h.mana, 7.5)
  assert.deepEqual(h.not.map((n) => [n.id, n.why]), [[t('starglass'), 'it is not fully grown']])
  assert.deepEqual(h.leaves.map((l) => [l.id, l.plants, l.seeds]), [[t('dewcap'), 2, 4], [t('starglass'), 1, 1]])
})

test('two parents breed their child when there is mana for it, and otherwise the plot says why not', () => {
  const tiles: Plot['tiles'] = { '1,1': { plant: { id: t('dewcap'), bred: 0 } }, '2,1': { plant: { id: t('glimmerbean'), bred: 0 } } }
  const rich = runPlot(data, plot(tiles, { mana: 30 }), words)
  assert.deepEqual(rich.events.filter((e) => ['cross', 'seed'].includes(e.kind)).map((e) => e.kind), ['cross', 'seed'])
  assert.deepEqual(rich.frames.at(-1)!.hand, [{ id: t('moonbell'), bred: 1, count: 1 }])
  assert.equal(rich.frames.at(-1)!.mana, 0)
  const poor = runPlot(data, plot(tiles), words)
  assert.ok(!poor.events.some((e) => e.kind === 'cross'))
  const tie = tiesOn(poor.frames.at(-1)!, boardIndex(EMPTY_PLOT, 1, 1), words).find((x) => x.tone === 'breeds')!
  assert.match(tie.text, /breed moonbell: 30 mana, 42\.5 s \(not now: there are 10 mana\)/)
  // harvesting earns what the crossbreed costs
  const worked = runPlot(data, plot(tiles, { minutes: 9, care: { ...EMPTY_PLOT.care, harvest: true } }), words)
  assert.ok(worked.events.some((e) => e.kind === 'harvest') && worked.events.some((e) => e.kind === 'seed'))
})

test('weeds and pests hinder, with the numbers the rules give', () => {
  const p = plot({ '1,1': { plant: { id: t('hushmoss'), bred: 0 }, pest: { type: t('nibbler'), at: 5 } }, '2,1': { weed: t('strangleroot') }, '2,2': { weed: t('thornrush') } }, { care: care({ water: 'never' }) })
  const run = runPlot(data, p, words)
  const ties = allTies(run.frames[10], words)
  assert.equal(ties.length, 2)
  // hushmoss: 80 s of water; strangleroot drinks 3 more a second. nibbler: 8 s x 4 hardiness / 1
  assert.match(ties[0].text, /strangleroot .* 3 more seconds .* lasts 20 s in place of 80/)
  assert.match(ties[1].text, /nibbler eats it: 15% gone, 27\.1 s left\. A whole meal takes 32 s/)
  assert.deepEqual(run.events.map((e) => [e.second, e.kind]), [[5, 'pest'], [20, 'dry'], [37, 'eaten']])
  // two weeds at one plant: each its own share, and the time is said to be of both
  const two = runPlot(data, plot({ '1,1': { plant: { id: t('dewcap'), bred: 0 } }, '2,1': { weed: t('strangleroot') }, '0,1': { weed: t('creepvine') } }, { care: care({ water: 'never' }) }), words)
  const said = allTies(two.frames[0], words).map((x) => x.text)
  assert.ok(said.length === 2 && said.every((x) => /with everything that drinks here, a full dewcap lasts 10 s in place of 50/.test(x)), said.join('\n'))
  // cut away, it is gone; the thornrush across the corner never mattered
  const cut = runPlot(data, { ...p, care: care({ water: 'never', weeds: true }) }, words)
  assert.equal(cut.events.filter((e) => e.kind === 'cut').length, 2)
})

test('a plant from a bred seed wins its garden; a tile with a plant nobody knows is left empty', () => {
  const run = runPlot(data, plot({ '1,1': { plant: { id: t('moonbell'), bred: 1 } }, '3,1': { plant: { id: t('gone'), bred: 0 } } }), words)
  assert.deepEqual(run.won, [t('moonbell')])
  assert.equal(run.events.at(-1)!.kind, 'won')
  assert.equal(run.length, 90)
  assert.deepEqual(run.unknown, [t('gone')])
})

test('the plot a garden starts with shows a crossbreed, a group, a ring and a weed, and the fullest plot plays quickly', () => {
  const start = startPlot(data)
  const run = runPlot(data, start, words)
  const kinds = new Set(allTies(run.frames[0], words).map((x) => x.tone))
  assert.deepEqual([...kinds].sort(), ['breeds', 'helps', 'hinders'])
  assert.ok(run.events.some((e) => e.kind === 'seed'))
  const full: Plot = { ...EMPTY_PLOT, width: 9, depth: 9, weedsCome: true, minutes: 33, tier: 11, care: { water: 'always', cross: true, harvest: true, weeds: true }, tiles: {} }
  const all = [...data.species.keys()]
  for (let i = 0; i < 81; i++) full.tiles[`${i % 9},${Math.floor(i / 9)}`] = { plant: { id: all[i % 7], bred: 0 } }
  const before = performance.now()
  assert.equal(runPlot(data, full, words).length, 1980)
  assert.ok(performance.now() - before < 8000, 'a whole garden of 33 minutes is played while the author waits a moment')
})
