// The editor's store as the page drives it, against a dev server made of a few lines. The store leans on zustand, so where
// the visualizer's packages are not installed (GitHub's checks) these tests are skipped, and say so.
import assert from 'node:assert/strict'
import { test, type TestContext } from 'node:test'
import type { Json } from './json.ts'
import type { DiskFile } from './session.ts'
import type { FileChange, JudgeState, Loaded, SaveAnswer } from './wire.ts'

type Store = typeof import('./store.ts')

const shelf = new Map<string, string>()
let full = false
Object.assign(globalThis, {
  localStorage: {
    get length() {
      return shelf.size
    },
    key: (i: number) => [...shelf.keys()][i] ?? null,
    getItem: (k: string) => shelf.get(k) ?? null,
    setItem: (k: string, v: string) => {
      if (full) throw new Error('full')
      shelf.set(k, v)
    },
    removeItem: (k: string) => void shelf.delete(k),
  },
})

const file = (id: string, value: Json | undefined, layer: string, rev = '1'): DiskFile => ({ kind: 'gem', id, layer, path: `${layer}/${id}`, text: value === undefined ? '{ "cut": ' : JSON.stringify(value), rev, ...(value === undefined ? { error: 'it ends too soon' } : { value }) })

/** An editor over a dev server that answers from `answers`; `skip`s the test where zustand is missing. */
async function open(t: TestContext, files: DiskFile[], answers: Record<string, (body: { files: FileChange[] }) => unknown> = {}, judge: JudgeState = { ready: false, none: true }) {
  let made: Store
  try {
    made = await import('./store.ts')
  } catch (e) {
    if ((e as { code?: string }).code !== 'ERR_MODULE_NOT_FOUND') throw e
    t.skip('the visualizer’s packages are not installed')
    return null
  }
  const loaded: Loaded = {
    name: 'toys', kinds: { gem: 'gem.json' }, folders: { gem: 'toy/gem' }, files, saves: [], judge,
    schemas: { 'gem.json': { type: 'object', required: ['cut'], properties: { cut: { type: 'string', minLength: 1 }, power: { type: 'number' } } } },
    layers: [{ id: 'mod', label: 'The mod', dir: 'mod', write: false }, { id: 'pack', label: 'The pack', dir: 'pack', write: true }],
  }
  t.mock.method(globalThis, 'fetch', async (url: string, init?: { body: string }) => {
    const word = url.split('/')[3]
    try {
      const body = word === undefined ? loaded : await answers[word](JSON.parse(init?.body ?? '{}') as { files: FileChange[] })
      return Response.json(body)
    } catch (e) {
      return Response.json({ ok: false, error: (e as Error).message }, { status: 500 })
    }
  })
  const editor = made.createEditor(t.name.replace(/\W/g, ''))
  await editor.getState().load()
  return { editor, now: () => editor.getState(), again: async () => {
    const next = made.createEditor(t.name.replace(/\W/g, ''))
    await next.getState().load()
    return next.getState()
  } }
}

test('a letter typed and taken back leaves no draft that could undo what others change', async (t) => {
  const e = await open(t, [file('x:a', { cut: 'one' }, 'pack')])
  if (!e) return
  e.now().edit('gem', 'x:a', 'Cut', () => ({ cut: 'onee' }), 'cut')
  assert.equal(e.now().changed().length, 1)
  assert.deepEqual(Object.keys((await e.again()).session.drafts), ['gem|x:a'], 'kept over a reload')
  e.now().edit('gem', 'x:a', 'Cut', () => ({ cut: 'one' }), 'cut')
  assert.deepEqual(e.now().session.drafts, {})
  assert.deepEqual((await e.again()).session.drafts, {})
})

test('a broken file is not hidden by the one under it, and nothing is written over it unseen', async (t) => {
  const e = await open(t, [file('x:a', { cut: 'the mod’s' }, 'mod'), file('x:a', undefined, 'pack')])
  if (!e) return
  assert.equal(e.now().value('gem', 'x:a'), undefined)
  assert.match(e.now().problems('gem', 'x:a')[0].text, /no JSON/)
  e.now().edit('gem', 'x:a', 'Cut', () => ({ cut: 'x' }))
  assert.deepEqual(e.now().session.drafts, {})
})

test('a file taken out can be changed on from the one under it', async (t) => {
  const e = await open(t, [file('x:a', { cut: 'the mod’s' }, 'mod'), file('x:a', { cut: 'mine' }, 'pack')])
  if (!e) return
  e.now().remove('gem', 'x:a')
  assert.deepEqual(e.now().value('gem', 'x:a'), { cut: 'the mod’s' })
  e.now().edit('gem', 'x:a', 'Power', (v) => ({ ...(v as object), power: 2 }))
  assert.deepEqual(e.now().value('gem', 'x:a'), { cut: 'the mod’s', power: 2 })
})

test('a new file of a name the mod has begins as a copy, and a name that can be no file is refused', async (t) => {
  const e = await open(t, [file('x:a', { cut: 'the mod’s' }, 'mod')])
  if (!e) return
  assert.equal(e.now().add('gem', 'x:a'), null)
  assert.deepEqual(e.now().value('gem', 'x:a'), { cut: 'the mod’s' })
  assert.deepEqual(e.now().changed(), [], 'and is no change yet')
  assert.match(e.now().add('gem', 'x:con') ?? '', /on every computer/)
  assert.equal(e.now().add('gem', 'x:b'), null)
  assert.deepEqual(e.now().value('gem', 'x:b'), { cut: '' })
})

test('an error of the dev server is said, and the page goes on', async (t) => {
  const broken = () => {
    throw new Error('no JDK 21')
  }
  let check: () => unknown = broken
  const e = await open(t, [file('x:a', { cut: 'one' }, 'pack')], { check: () => check(), ready: broken, save: broken }, { ready: true })
  if (!e) return
  await e.now().ask()
  assert.deepEqual(e.now().judge, { ready: false, why: 'no JDK 21' })
  check = () => ({ judge: { ready: false, why: 'it is not built' } })
  await e.now().prepare()
  await new Promise((r) => setTimeout(r, 20))
  assert.deepEqual(e.now().judge, { ready: false, why: 'no JDK 21' })
  e.now().edit('gem', 'x:a', 'Cut', () => ({ cut: 'two' }))
  const a = await e.now().save(['gem|x:a'], 'two')
  assert.ok(!a.ok && a.error.includes('no JDK 21'))
  assert.equal(e.now().changed().length, 1, 'the draft stays')
})

test('undo waits for a save that is on its way', async (t) => {
  let answer: ((a: SaveAnswer) => void) | undefined
  const e = await open(t, [file('x:a', { cut: 'one' }, 'pack')], { save: () => new Promise((r) => (answer = r)) })
  if (!e) return
  e.now().edit('gem', 'x:a', 'Cut', () => ({ cut: 'two' }))
  const saved = e.now().save(['gem|x:a'], 'two')
  while (!answer) await new Promise((r) => setTimeout(r, 1))
  e.now().undo()
  assert.deepEqual(e.now().value('gem', 'x:a'), { cut: 'two' })
  answer({ ok: true, files: [{ kind: 'gem', id: 'x:a', file: file('x:a', { cut: 'two' }, 'pack', '2') }], saves: [] })
  assert.ok((await saved).ok)
  assert.deepEqual(e.now().changed(), [])
  e.now().undo()
  assert.deepEqual(e.now().value('gem', 'x:a'), { cut: 'one' }, 'now as a change to the new file')
  assert.equal(e.now().changed()[0].base, '2')
})

test('a browser that can keep nothing is said, and all is kept again when it can', async (t) => {
  const e = await open(t, [])
  if (!e) return
  full = true
  e.now().add('gem', 'x:a')
  assert.equal(e.now().kept, false)
  full = false
  e.now().add('gem', 'x:b')
  assert.equal(e.now().kept, true)
  assert.deepEqual(Object.keys((await e.again()).session.drafts).sort(), ['gem|x:a', 'gem|x:b'])
})
