// Tests of the dev server's side of the editors: reading, checking, saving and taking a save back, in a folder of their
// own; and the pack's real files, which an editor must read without one false alarm.
//   node tools/test-editor.js      (part of node tools/verify.js; no npm package needed)
import assert from 'node:assert/strict'
import fs from 'node:fs'
import os from 'node:os'
import path from 'node:path'
import { after, test } from 'node:test'
import { fileURLToPath } from 'node:url'
import { problems } from '../src/editor/plain.ts'
import { Schemas, starter } from '../src/editor/schema.ts'
import type { FileChange, Verdict } from '../src/editor/wire.ts'
import { DataFiles, type Judge, type Source } from './data-files.ts'

const made: string[] = []
after(() => made.forEach((d) => fs.rmSync(d, { recursive: true, force: true })))

const GEM = { $schema: 'https://json-schema.org/draft/2020-12/schema', type: 'object', additionalProperties: false, required: ['cut'], properties: { cut: { $ref: 'common.schema.json#/$defs/spellId' }, power: { type: 'integer', minimum: 0 } } }

/** A small repository with a mod "toy" that has two kinds, a pack folder and the mod's own files. */
function toy(judge?: Judge): { root: string; files: DataFiles; put(rel: string, text: string): void; read(rel: string): string | null } {
  const root = fs.mkdtempSync(path.join(os.tmpdir(), 'editor-test-'))
  made.push(root)
  const put = (rel: string, text: string) => {
    fs.mkdirSync(path.dirname(path.join(root, rel)), { recursive: true })
    fs.writeFileSync(path.join(root, rel), text)
  }
  put('suite/toy/schemas/kinds.json', JSON.stringify({ kinds: { toy_gem: { schema: 'gem.schema.json' }, toy_pair_file: { schema: 'pair.schema.json' } } }))
  put('suite/toy/schemas/gem.schema.json', JSON.stringify(GEM))
  put('suite/toy/schemas/pair.schema.json', JSON.stringify({ type: 'object' }))
  put('suite/toy/schemas/common.schema.json', JSON.stringify({ $defs: { spellId: { type: 'string', pattern: '^[a-z]+:[a-z_]+$' } } }))
  put('mod/data/toy/toy/gem/plain.json', '{ "cut": "toy:plain" }')
  put('pack/data/x/toy/gem/one.json', '{\r\n  "cut": "x:one"\r\n}\r\n')
  const source: Source = {
    name: 'toys', mod: 'toy', folder: (kind) => `toy/${kind}`, judge,
    layers: [{ id: 'mod', label: 'The mod', dir: 'mod/data' }, { id: 'pack', label: 'The pack', dir: 'pack/data', write: true }],
  }
  return { root, put, files: new DataFiles(root, source, path.join(root, 'saves')), read: (rel) => (fs.existsSync(path.join(root, rel)) ? fs.readFileSync(path.join(root, rel), 'utf8') : null) }
}

const ONE = 'pack/data/x/toy/gem/one.json'
const revs = (f: DataFiles) => Object.fromEntries(f.load().files.map((x) => [x.id, x.rev]))

test('it gives the kinds, their schemas with those they lean on, and the files of each layer', () => {
  const t = toy()
  const got = t.files.load()
  assert.deepEqual(got.kinds, { gem: 'suite/toy/schemas/gem.schema.json', pair_file: 'suite/toy/schemas/pair.schema.json' })
  assert.deepEqual(Object.keys(got.schemas).sort(), ['suite/toy/schemas/common.schema.json', 'suite/toy/schemas/gem.schema.json', 'suite/toy/schemas/pair.schema.json'])
  assert.deepEqual(got.files.map((f) => [f.kind, f.id, f.layer, f.path]), [['gem', 'toy:plain', 'mod', 'mod/data/toy/toy/gem/plain.json'], ['gem', 'x:one', 'pack', ONE]])
  assert.deepEqual(got.judge, { ready: false, none: true })
})

test('a file that is no JSON is given with its fault', () => {
  const t = toy()
  t.put('pack/data/x/toy/gem/bad.json', '{ "cut": ')
  const bad = t.files.load().files.find((f) => f.id === 'x:bad')
  assert.ok(bad?.error)
  assert.equal(bad?.value, undefined)
})

test('a save writes new and changed files, keeps their line endings, and can be taken back', async () => {
  const t = toy()
  const before = t.read(ONE)
  const a = await t.files.save([
    { kind: 'gem', id: 'x:one', value: { cut: 'x:other' }, base: revs(t.files)['x:one'] },
    { kind: 'gem', id: 'x:deep/new', value: { cut: 'x:new', power: 3 }, base: null },
  ], 'two gems')
  assert.ok(a.ok)
  assert.equal(t.read(ONE), '{\r\n  "cut": "x:other"\r\n}\r\n')
  assert.equal(t.read('pack/data/x/toy/gem/deep/new.json'), '{\n  "cut": "x:new",\n  "power": 3\n}\n')
  assert.deepEqual(a.saves[0].files.map((f) => f.how), ['changed', 'new'])
  const b = await t.files.undoSave(a.saves[0].id)
  assert.ok(b.ok)
  assert.equal(t.read(ONE), before)
  assert.equal(t.read('pack/data/x/toy/gem/deep/new.json'), null)
  assert.deepEqual(fs.readdirSync(path.join(t.root, 'pack/data/x/toy/gem')), ['one.json'], 'no empty folder stays')
  assert.ok(b.saves[0].undone)
  assert.equal((await t.files.undoSave(a.saves[0].id)).ok, false, 'only once')
})

test('taking a file out is a change like any other', async () => {
  const t = toy()
  const a = await t.files.save([{ kind: 'gem', id: 'x:one', value: null, base: revs(t.files)['x:one'] }], 'out')
  assert.ok(a.ok)
  assert.equal(t.read(ONE), null)
  assert.ok((await t.files.undoSave(a.saves[0].id)).ok)
  assert.ok(t.read(ONE))
})

test('nothing is written when a field is wrong, an ID can not be a file, or a kind is unknown', async () => {
  const t = toy()
  const before = t.read(ONE)
  const base = revs(t.files)['x:one']
  const good = { kind: 'gem', id: 'x:one', value: { cut: 'x:other' }, base }
  const bads: FileChange[] = [
    { kind: 'gem', id: 'x:two', value: { cut: 'x:a', power: -1 }, base: null },
    { kind: 'gem', id: 'x:../../../escape', value: { cut: 'x:a' }, base: null },
    { kind: 'gem', id: '..:escape', value: { cut: 'x:a' }, base: null },
    { kind: 'spell', id: 'x:two', value: {}, base: null },
    { kind: '__proto__', id: 'x:two', value: {}, base: null },
    good,
  ]
  for (const bad of bads) {
    const a = await t.files.save([good, bad], 'bad')
    assert.equal(a.ok, false, JSON.stringify(bad))
  }
  assert.equal(t.read(ONE), before)
  assert.deepEqual(t.files.notes(), [])
  assert.deepEqual(fs.readdirSync(t.root).sort(), ['mod', 'pack', 'suite'])
})

test('a file changed by something else is not written over', async () => {
  const t = toy()
  const base = revs(t.files)['x:one']
  t.put(ONE, '{ "cut": "x:theirs" }')
  const a = await t.files.save([{ kind: 'gem', id: 'x:one', value: { cut: 'x:mine' }, base }], 'mine')
  assert.ok(!a.ok && a.stale?.length === 1)
  assert.equal(t.read(ONE), '{ "cut": "x:theirs" }')
  const b = await t.files.save([{ kind: 'gem', id: 'x:one', value: { cut: 'x:mine' }, base: null }], 'as new')
  assert.ok(!b.ok && b.stale?.length === 1)
})

test('a save is not taken back over a later change', async () => {
  const t = toy()
  const a = await t.files.save([{ kind: 'gem', id: 'x:one', value: { cut: 'x:mine' }, base: revs(t.files)['x:one'] }], 'mine')
  assert.ok(a.ok)
  t.put(ONE, '{ "cut": "x:later" }')
  const b = await t.files.undoSave(a.saves[0].id)
  assert.ok(!b.ok && b.error.includes('x:one'))
  assert.equal(t.read(ONE), '{ "cut": "x:later" }')
})

test('the mod\'s own loader has the last word', async () => {
  let ready = false
  const asked: number[] = []
  const judge: Judge = {
    state: () => (ready ? { ready } : { ready, why: 'it is not built' }),
    ask: (changes) => {
      asked.push(changes.length)
      // "x:one" was refused before too; a new file of power 13 is refused, and one of power 14 breaks another.
      const powers = changes.map((c) => (c.value as { power?: number } | null)?.power)
      const verdict: Verdict = { refused: [{ kind: 'gem', id: 'x:one', text: 'old fault' }], remarks: [] }
      if (powers.includes(13)) verdict.refused.push({ kind: 'gem', id: 'x:two', text: 'unlucky' })
      if (powers.includes(14)) verdict.refused.push({ kind: 'gem', id: 'toy:plain', text: 'lost its partner' })
      return Promise.resolve(verdict)
    },
  }
  const t = toy(judge)
  const two = (power: number) => [{ kind: 'gem', id: 'x:two', value: { cut: 'x:two', power }, base: null }]
  const a = await t.files.save(two(1), 'two')
  assert.ok(!a.ok && a.error.includes('it is not built'))
  assert.deepEqual(await t.files.check(two(1)), { judge: { ready: false, why: 'it is not built' } })
  assert.deepEqual(asked, [])
  ready = true
  for (const [power, who] of [[13, 'x:two'], [14, 'toy:plain']] as const) {
    const b = await t.files.save(two(power), 'two')
    assert.deepEqual(!b.ok && b.refused?.map((r) => r.id), [who])
  }
  assert.equal(t.read('pack/data/x/toy/gem/two.json'), null)
  assert.ok((await t.files.save(two(1), 'two')).ok, 'an old fault elsewhere is no reason to refuse')
})

test('two saves at once go one after the other', async () => {
  const t = toy()
  const base = revs(t.files)['x:one']
  const save = (cut: string) => t.files.save([{ kind: 'gem', id: 'x:one', value: { cut }, base }], cut)
  const [a, b] = await Promise.all([save('x:first'), save('x:second')])
  assert.ok(a.ok)
  assert.ok(!b.ok && b.stale)
  assert.ok(t.read(ONE)?.includes('x:first'))
})

test('a write that fails puts back the files before it', async () => {
  const t = toy()
  const before = t.read(ONE)
  // A folder where the second file should go.
  fs.mkdirSync(path.join(t.root, 'pack/data/x/toy/gem/two.json/in-the-way'), { recursive: true })
  const files = [{ kind: 'gem', id: 'x:one', value: { cut: 'x:mine' }, base: revs(t.files)['x:one'] }, { kind: 'gem', id: 'x:two', value: { cut: 'x:two' }, base: null }]
  await assert.rejects(t.files.save(files, 'both'))
  assert.equal(t.read(ONE), before)
  assert.deepEqual(t.files.notes(), [])
})

// ---- the real files ----

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..', '..')
const REAL: Source[] = [
  { name: 'cantrip', mod: 'cantrip', layers: [{ id: 'mod', label: '', dir: 'suite/cantrip/src/main/resources/data' }, { id: 'pack', label: '', dir: 'minecraft/kubejs/data', write: true }], folder: (k) => `cantrip/${k}` },
  { name: 'trellis', mod: 'trellis', layers: [{ id: 'pack', label: '', dir: 'minecraft/kubejs/data', write: true }], folder: (k) => `trellis/${k}` },
  { name: 'heddle', mod: 'heddle', layers: [{ id: 'mod', label: '', dir: 'suite/heddle/src/main/resources/assets', write: true }], folder: () => 'heddle_effects' },
]

for (const source of REAL) {
  test(`every ${source.name} file in the repository reads without a false alarm, and every kind has a form`, () => {
    const got = new DataFiles(ROOT, source, path.join(os.tmpdir(), 'editor-test-none')).load()
    const schemas = new Schemas(got.schemas)
    assert.ok(got.files.length > 0)
    for (const f of got.files) assert.deepEqual(f.value === undefined ? f.error : problems(schemas, schemas.root(got.kinds[f.kind]), f.value), [], f.path)
    for (const [kind, file] of Object.entries(got.kinds)) {
      const shape = schemas.shape(schemas.root(file), starter(schemas, schemas.root(file)))
      assert.ok(shape.props.length > 0, `${kind} has no settings to show`)
    }
  })
}
