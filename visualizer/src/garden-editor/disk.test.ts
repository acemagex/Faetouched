// One save of the plant editor, on a copy of the garden's files: what is written, and what is refused.
import { test } from 'node:test'
import assert from 'node:assert/strict'
import fs, { cpSync, existsSync, mkdirSync, readdirSync, rmSync, writeFileSync } from 'node:fs'
import { createRequire, syncBuiltinESMExports } from 'node:module'
import { dirname, join } from 'node:path'
import { fileURLToPath } from 'node:url'
import type { JsonObject } from '../components/editor/pointer.ts'
import { keptSaves, saveFiles, takeBack } from '../components/editor/saves.ts'
import { deskOf, load, readTexts, textureFile } from './disk.ts'
import { addPair, addPlant, edited, openGarden, PACK, removePlant, speciesFile, written, type Garden, type Texts } from './garden.ts'

const { tempDir } = createRequire(import.meta.url)('../../../tools/temp.js') as { tempDir(prefix: string): string }

const REPO = fileURLToPath(new URL('../../../', import.meta.url))
const root = tempDir('garden-disk-')
test.after(() => rmSync(root, { recursive: true, force: true }))

/** A fresh copy of what the editor reads. */
function copy(): { texts: Texts; garden: Garden } {
  for (const f of readdirSync(root)) rmSync(join(root, f), { recursive: true })
  for (const f of [PACK.data, PACK.lang!, PACK.known!, 'suite/trellis/schemas', 'reference/dumps/item.txt']) {
    mkdirSync(dirname(join(root, f)), { recursive: true })
    cpSync(join(REPO, f), join(root, f), { recursive: true })
  }
  const texts = readTexts(root, PACK)
  return { texts, garden: openGarden(PACK, texts).garden }
}
const files = () => readTexts(root, PACK)
const save = (body: { changes: unknown }) => saveFiles(deskOf(root, PACK), body.changes)

test('a save writes the files of its comparison, to the letter, and leaves nothing else behind', () => {
  const { texts, garden } = copy()
  // plants of the test's own: the pack may well hold the examples
  const [first] = Object.keys(garden.species)
  let made = addPlant(garden, 'test_reed', 'Reed of Mine', garden.species[first] as JsonObject)
  made = addPlant(made, 'test_crown', 'Test Crown', garden.species[first] as JsonObject)
  made = addPair(made, `faetouched:${first}`, 'faetouched:test_reed', 'faetouched:test_crown')
  const changes = written(PACK, texts, made)
  assert.equal(changes.length, 5)
  const saved = save({ changes })
  assert.ok(saved.ok)
  assert.deepEqual(files(), { ...texts, ...Object.fromEntries(changes.map((c) => [c.file, c.after])) })
  assert.ok(!readdirSync(root, { recursive: true, encoding: 'utf8' }).some((f) => f.endsWith('.tmp')))
  // and a plant taken out again takes its file with it
  const g = openGarden(PACK, files()).garden
  assert.ok(save({ changes: written(PACK, files(), removePlant(PACK, g, 'test_crown')) }).ok)
  assert.ok(!existsSync(join(root, speciesFile(PACK, 'test_crown'))))
})

test('a save is taken back whole, and what the garden would then lack is said first', () => {
  const { texts, garden } = copy()
  const [first, second] = Object.keys(garden.species)
  const desk = deskOf(root, PACK)
  const reed = addPlant(garden, 'test_reed', 'Reed of Mine', garden.species[first] as JsonObject)
  assert.ok(save({ changes: written(PACK, texts, reed) }).ok)
  assert.deepEqual(keptSaves(desk).map((s) => [s.moved, s.warnings]), [[[], []]])
  const now = files()
  const paired = addPair(openGarden(PACK, now).garden, `faetouched:${first}`, `faetouched:${second}`, 'faetouched:test_reed')
  assert.deepEqual(save({ changes: written(PACK, now, paired) }), { ok: true })
  const [pair, plant] = keptSaves(desk)
  assert.deepEqual(plant.moved, [])
  assert.ok(plant.warnings.some((w) => w.includes('test_reed')), plant.warnings.join())
  // What is wrong already is no news.
  const file = speciesFile(PACK, first)
  const [text, was] = [files()[file], pair.warnings]
  writeFileSync(join(root, file), JSON.stringify({ ...JSON.parse(text), tier: 'high' }))
  assert.deepEqual([load(root, PACK).texts[file] === text, keptSaves(desk)[0].warnings], [false, was])
  writeFileSync(join(root, file), text)
  assert.ok(takeBack(desk, pair.id).ok)
  assert.deepEqual(files(), now)
  assert.ok(takeBack(desk, plant.id).ok)
  assert.deepEqual(files(), texts)
})

test('nothing is written over a file that changed meanwhile', () => {
  const { texts, garden } = copy()
  const [first] = Object.keys(garden.species)
  const changes = written(PACK, texts, edited(garden, ['species', first, 'water'], 99))
  writeFileSync(join(root, speciesFile(PACK, first)), JSON.stringify({ ...(garden.species[first] as JsonObject), mana: 5 }))
  const now = files()
  const saved = save({ changes })
  assert.ok(!saved.ok && saved.stale && saved.error.includes(speciesFile(PACK, first)))
  assert.deepEqual(files(), now)
})

test('what is no garden, or no change of the garden\'s, is refused whole', () => {
  const { texts, garden } = copy()
  const [first] = Object.keys(garden.species)
  const file = speciesFile(PACK, first)
  const before = texts[file]
  const good = written(PACK, texts, edited(garden, ['species', first, 'water'], 99))
  const lang = JSON.parse(texts[PACK.lang!]) as JsonObject
  const cases: [string, { changes: unknown }, RegExp][] = [
    ['no list', { changes: 'all' }, /no list/],
    ['nothing', { changes: [] }, /no list/],
    ['a file outside', { changes: [...good, { file: 'AGENTS.md', before: null, after: 'x' }] }, /the editor does not write/],
    ['a way out of the folder', { changes: [{ file: `${PACK.data}species/../../../../../../AGENTS.json`, before: null, after: '{}' }] }, /the editor does not write/],
    ['a tier', { changes: [{ file: `${PACK.data}tier/tier1.json`, before: texts[`${PACK.data}tier/tier1.json`], after: '{}' }] }, /the editor does not write/],
    ['no JSON', { changes: [{ file, before, after: '{' }] }, /no JSON/],
    ['a plant the mod refuses', { changes: [{ file, before, after: '{ "format": 1 }' }] }, /Needs a value/],
    ['a plant its pairs still name', { changes: [{ file, before, after: null }] }, /./],
    ['another line of the language file', { changes: [...good, { file: PACK.lang, before: texts[PACK.lang!], after: JSON.stringify({ ...lang, 'item.minecraft.stick': 'Wand' }) }] }, /not the garden's/],
  ]
  for (const [what, body, says] of cases) {
    const saved = save(body)
    assert.ok(!saved.ok, what)
    assert.match(saved.error, says, what)
    assert.deepEqual(files(), texts, `${what}: a file changed`)
  }
  assert.ok(save({ changes: good }).ok, 'the good change alone is taken')
})

test('a file that can\'t be read and that the save leaves alone stops nothing; one that can\'t be written brings all back', () => {
  const { texts, garden } = copy()
  const [first, second] = Object.keys(garden.species)
  const tier = Object.keys(texts).find((f) => f.includes('/weed/'))!
  writeFileSync(join(root, tier), `// a note\n${texts[tier]}`)
  const at = files()
  const change = (g: Garden) => written(PACK, at, edited(g, ['species', first, 'water'], 99))
  assert.ok(save({ changes: change(openGarden(PACK, at).garden) }).ok)

  // the second file's place is taken by a folder that holds something: the first is written already
  const now = files()
  const both = written(PACK, now, edited(edited(openGarden(PACK, now).garden, ['species', first, 'water'], 98), ['species', second, 'water'], 98))
  const last = both.at(-1)!.file
  const real = { rename: fs.renameSync }
  fs.renameSync = ((from: string, to: string) => {
    if (to === join(root, last)) throw Object.assign(new Error('EPERM: operation not permitted'), { code: 'EPERM' })
    real.rename(from, to)
  }) as typeof fs.renameSync
  syncBuiltinESMExports()
  try {
    const saved = save({ changes: both })
    assert.ok(!saved.ok)
    assert.ok(saved.error.startsWith(`Nothing was saved: ${last} can't be written; perhaps another program`), saved.error)
  } finally {
    fs.renameSync = real.rename
    syncBuiltinESMExports()
  }
  assert.deepEqual(files(), now)
  assert.ok(!readdirSync(root, { recursive: true, encoding: 'utf8' }).some((f) => f.endsWith('.tmp')))
})

test('a plant file with a dot or a dash in its name, which the game takes, can be changed too', () => {
  const { texts, garden } = copy()
  const [first] = Object.keys(garden.species)
  const file = speciesFile(PACK, 'dew-cap.old')
  writeFileSync(join(root, file), texts[speciesFile(PACK, first)])
  const now = files()
  const saved = save({ changes: written(PACK, now, edited(openGarden(PACK, now).garden, ['species', 'dew-cap.old', 'water'], 99)) })
  assert.ok(saved.ok, saved.ok ? '' : saved.error)
})

test('the tab is given the stand-ins, the schemas and the items; a texture only from the pack\'s own art', () => {
  const l = load(REPO, PACK)
  for (const stage of ['stage_0', 'stage_1', 'bell_2', 'spike_3', 'cap_3', 'buds_2']) assert.ok(l.models[`trellis:trellis/plant/placeholder/${stage}`], stage)
  assert.ok(l.schemas['trellis/schemas/species.schema.json'] && l.items.includes('minecraft:wheat'))
  assert.ok(!l.items.includes('minecraft:air'), 'air is nothing a plant can leave')
  for (const id of ['minecraft:block/fern', '../../secret:x', '..:x', 'a:../../x', '']) assert.equal(textureFile(REPO, id), null, id)
})
