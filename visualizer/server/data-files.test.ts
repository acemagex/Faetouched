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

test('a write that fails later puts back what was written before it, and leaves nothing behind', async (c) => {
  const t = toy()
  const before = t.read(ONE)
  const files = [
    { kind: 'gem', id: 'x:one', value: { cut: 'x:mine' }, base: revs(t.files)['x:one'] },
    { kind: 'gem', id: 'x:two', value: { cut: 'x:two' }, base: null },
  ]
  const rename = fs.renameSync
  const seen: (string | null)[] = []
  c.mock.method(fs, 'renameSync', (from: string, to: string) => {
    if (to.endsWith('two.json')) {
      seen.push(t.read(ONE))
      throw new Error('EPERM: planted')
    }
    rename(from, to)
  })
  await assert.rejects(t.files.save(files, 'both'), /planted/)
  assert.ok(seen[0]?.includes('x:mine'), 'the first file was written by then')
  assert.equal(t.read(ONE), before)
  assert.deepEqual(fs.readdirSync(path.join(t.root, 'pack/data/x/toy/gem')), ['one.json'], 'no half-written file stays')
  assert.deepEqual(t.files.notes(), [], 'and no record of a save that was not')
})

test('a file is written beside its place and moved in, so none is ever half there', async (c) => {
  const t = toy()
  const write = fs.writeFileSync
  const at: string[] = []
  c.mock.method(fs, 'writeFileSync', (...args: Parameters<typeof write>) => {
    at.push(String(args[0]))
    write(...args)
  })
  assert.ok((await t.files.save([{ kind: 'gem', id: 'x:one', value: { cut: 'x:mine' }, base: revs(t.files)['x:one'] }], 'one')).ok)
  assert.equal(at.some((f) => f.endsWith('one.json')), false, at.join(', '))
})

test('what could not be put back is still kept, and the error says where', async (c) => {
  const t = toy()
  const rename = fs.renameSync
  let writes = 0
  c.mock.method(fs, 'renameSync', (from: string, to: string) => {
    if (++writes > 1) throw new Error('EPERM: planted')
    rename(from, to)
  })
  const files = [{ kind: 'gem', id: 'x:one', value: { cut: 'x:mine' }, base: revs(t.files)['x:one'] }, { kind: 'gem', id: 'x:two', value: { cut: 'x:two' }, base: null }]
  await assert.rejects(t.files.save(files, 'both'), (e: Error) => e.message.includes('could not be put back') && e.message.includes(ONE))
  assert.equal(t.files.notes().length, 1)
})

test('a folder that will not go is no reason to lose the file that did', async (c) => {
  const t = toy()
  c.mock.method(fs, 'rmdirSync', () => {
    throw new Error('EBUSY: planted')
  })
  const a = await t.files.save([{ kind: 'gem', id: 'x:one', value: null, base: revs(t.files)['x:one'] }], 'out')
  assert.ok(a.ok)
  assert.equal(t.read(ONE), null)
  assert.ok((await t.files.undoSave(a.saves[0].id)).ok)
  assert.ok(t.read(ONE))
})

test('nothing is changed when what it replaces can not be kept', async () => {
  const t = toy()
  const before = t.read(ONE)
  fs.writeFileSync(path.join(t.root, 'saves'), 'a file where the folder should be')
  await assert.rejects(t.files.save([{ kind: 'gem', id: 'x:one', value: { cut: 'x:mine' }, base: revs(t.files)['x:one'] }], 'one'))
  assert.equal(t.read(ONE), before)
})

test('saves are kept in the order they were made, whatever the clock says, and only so many', async (c) => {
  const t = toy()
  c.mock.timers.enable({ apis: ['Date'], now: Date.parse('2026-12-24T03:00:00Z') })
  const save = async (cut: string) => assert.ok((await t.files.save([{ kind: 'gem', id: 'x:one', value: { cut }, base: revs(t.files)['x:one'] }], cut)).ok)
  await save('x:a')
  c.mock.timers.setTime(Date.parse('2026-12-24T02:00:00Z'))
  for (const cut of ['x:b', 'x:c', 'x:d']) await save(cut)
  assert.deepEqual(t.files.notes().map((n) => n.label), ['x:d', 'x:c', 'x:b', 'x:a'])
  for (let i = 0; i < 100; i++) await save(i % 2 === 0 ? 'x:even' : 'x:odd')
  assert.equal(fs.readdirSync(path.join(t.root, 'saves', 'toys')).length, 100)
  assert.equal(t.files.notes()[0].label, 'x:odd')
})

test('a file changed while the mod was being asked is not written over, and saves wait for each other', async () => {
  let during: (() => void) | undefined
  const order: string[] = []
  const judge: Judge = {
    state: () => ({ ready: true }),
    ask: async (changes) => {
      const cut = (changes[0]?.value as { cut?: string } | undefined)?.cut
      if (cut) order.push(`asked ${cut}`)
      await new Promise((r) => setTimeout(r, 5))
      if (cut) order.push(`answered ${cut}`)
      during?.()
      return { refused: [], remarks: [] }
    },
  }
  const t = toy(judge)
  const save = (id: string, cut: string, base: string | null) => t.files.save([{ kind: 'gem', id, value: { cut }, base }], cut)
  await Promise.all([save('x:two', 'x:first', null), save('x:three', 'x:second', null)])
  assert.deepEqual(order, ['asked x:first', 'answered x:first', 'asked x:second', 'answered x:second'])
  during = () => t.put(ONE, '{ "cut": "x:theirs" }')
  const a = await save('x:one', 'x:mine', revs(t.files)['x:one'])
  assert.ok(!a.ok && a.stale?.length === 1)
  assert.equal(t.read(ONE), '{ "cut": "x:theirs" }')
})

test('the mod is asked only about what can be a file', async () => {
  const asked: string[] = []
  const t = toy({ state: () => ({ ready: true }), ask: (changes) => (asked.push(...changes.map((c) => c.id)), Promise.resolve({ refused: [], remarks: [] })) })
  const bad = [{ kind: 'gem', id: 'x:../../out' }, { kind: 'spell', id: 'x:two' }, { kind: 'gem', id: 'x:fine' }].map((c) => ({ ...c, value: {}, base: null }))
  const got = await t.files.check(bad)
  assert.deepEqual(asked, ['x:fine'])
  assert.deepEqual(got.verdict?.refused.map((r) => r.id), ['x:../../out', 'x:two'])
})

test('a number too long to be held exactly is said, not rounded', () => {
  const t = toy()
  t.put('pack/data/x/toy/gem/long.json', '{ "cut": "x:a", "power": 12345678901234567890 }')
  assert.match(t.files.load().files.find((f) => f.id === 'x:long')?.error ?? '', /12345678901234567890/)
  t.put('pack/data/x/toy/gem/long.json', '{ "cut": "x:12345678901234567890", "power": 9007199254740991 }')
  assert.equal(t.files.load().files.find((f) => f.id === 'x:long')?.error, undefined)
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
