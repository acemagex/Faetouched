// The effect editor without its screens: what it refuses, what it says of costs,
// what it writes, and that it still says what is recorded for Heddle's test.
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { cpSync, existsSync, mkdirSync, mkdtempSync, readdirSync, readFileSync, rmSync, writeFileSync } from 'node:fs'
import { tmpdir } from 'node:os'
import { join } from 'node:path'
import { change, startHistory } from '../components/editor/history.ts'
import type { Json } from '../components/editor/pointer.ts'
import { toCss } from './colour.ts'
import { isChanges, readDisk, saveToDisk } from './disk.ts'
import { record, RECORDED, recordedText, ROOT } from './record.ts'
import { costOf, curve, notesOf, problemsOf, settle, type World } from './rules.ts'
import { changedOf, changeOf, forget, fromAssetPath, isChanged, madeFrom, packPath, uidOf, valueOf, worldOf, writable, type Drafts } from './state.ts'

const disk = readDisk(ROOT)
const world = (layers: Record<string, Json> = {}): World => ({ schemas: disk.schemas, effects: new Map(), layers: new Map(Object.entries(layers)) })
const said = (w: World, value: Json) => problemsOf(w, 'effect', value).map((p) => `${p.path.join('/')} ${p.rule}`)
const plain = (...layers: Json[]): Json => ({ format: 2, layers })

test('every effect and layer in the repository is read without a problem', () => {
  const all = worldOf(disk)
  assert.ok(all.effects.has('heddle:example_bolt') && all.layers.has('heddle:example_ring'))
  for (const f of disk.files) {
    const v = valueOf(f)
    assert.ok('value' in v, f.path)
    assert.deepEqual(problemsOf(all, f.kind, v.value, f.id), [], f.path)
  }
})

test('what a layer is made from is laid under it, and what it draws replaces what that draws', () => {
  const w = world({ 'x:a': { sprite: 'x:p', burst: 4, color: 'wood' }, 'x:b': { from: 'x:a', burst: 9 }, 'x:me': { from: 'x:me' } })
  assert.deepEqual(settle(w, { from: 'x:b', photon: 'x:f' }), { ok: true, value: { burst: 9, colour: 'wood', photon: 'x:f' } })
  assert.deepEqual(said(w, plain({ from: 'x:a' })), [])
  assert.deepEqual(said(w, plain({ from: 'x:none' }, { from: 'x:me' })), ['layers/0/from from', 'layers/1/from from'])
  assert.deepEqual(problemsOf(w, 'layer', { from: 'x:b' }, 'x:a').map((p) => p.rule), ['from'], 'a layer made from what is made from it')
})

test('what no schema says is a problem at its field', () => {
  const w = world()
  assert.deepEqual(said(w, plain({ size: 1 })), ['layers/0 empty'])
  assert.deepEqual(said(w, plain({ rate: 1, every: 2 })), ['layers/0/every every'])
  assert.deepEqual(said(w, plain({ burst: 1, life: [9, 3] })), ['layers/0/life order'])
  assert.deepEqual(said(w, plain({ burst: 1, size: { points: [[0, 1], [0.5, 1], [0.5, 2]] } })), ['layers/0/size/points/2 order'])
  assert.deepEqual(problemsOf(w, 'layer', { size: 1 }, 'x:a'), [], 'a layer file may leave the burst to what is made from it')
  const has = { sprite: () => false, particle: () => true, photon: () => true }
  assert.deepEqual(
    notesOf(w, 'effect', { format: 2, moments: { linger: [{ burst: 3, sprite: 'x:p' }] } }, has).map((p) => p.path.join('/')),
    ['moments/linger/0/sprite', 'moments/linger/0/burst'],
  )
})

test('costs are the game’s: overlapping bursts, the steady rate, the size of a sprite', () => {
  const w = world()
  assert.deepEqual(costOf(w, [{ burst: 10, size: 2 }], 0), { layers: 1, sprites: 10, cover: 40, photon: 0 })
  assert.equal(costOf(w, [{ burst: 2, every: 4, life: 10 }], 200)!.sprites, 6)
  assert.equal(costOf(w, [{ rate: 100, life: 20 }], 200)!.sprites, 100)
  assert.equal(costOf(w, [{ rate: 2000, life: 400 }], 200)!.sprites, 512)
  assert.deepEqual(costOf(w, [{ photon: 'x:f' }], 0), { layers: 1, sprites: 0, cover: 0, photon: 1 })
  assert.equal(curve([0, 1, 0], 0)![16], 1)
  assert.equal(curve({ points: [[0, 0], [1, 8]], ease: 'in_cubic' }, 0)![16], 1)
  assert.equal(toCss({ of: 'wood', towards: '#FFFFFF', by: 1 }), '#ffffff')
})

test('paths: only the pack’s own effect and layer files may be written', () => {
  assert.deepEqual(writable(packPath('layer', 'faetouched:ember/ring')), { kind: 'layer', id: 'faetouched:ember/ring' })
  for (const bad of ['minecraft/kubejs/assets/x/heddle_effects/../../../../a.json', 'minecraft/kubejs/assets/x/lang/en_us.json', 'suite/heddle/src/main/resources/assets/heddle/heddle_effects/a.json', 'minecraft/kubejs/assets/../heddle_effects/a.json', 'minecraft/kubejs/assets/x/heddle_effects/A.json']) assert.equal(writable(bad), null, bad)
  assert.equal(fromAssetPath('x/heddle_effects//a.json'), null)
  assert.ok(!isChanges([]) && !isChanges([{ file: 1, before: null, after: '' }]) && isChanges([{ file: 'a', before: null, after: '' }]))
})

test('a save writes, an undo after it is a change again, and a file changed outside stops it', (t) => {
  const root = mkdtempSync(join(tmpdir(), 'effect-editor-'))
  t.after(() => rmSync(root, { recursive: true, force: true }))
  mkdirSync(join(root, 'suite'), { recursive: true })
  for (const part of ['schemas', 'src/main/resources/assets/heddle']) cpSync(join(ROOT, 'suite/heddle', part), join(root, 'suite/heddle', part), { recursive: true })
  const uid = uidOf('effect', 'faetouched:ember/bolt')
  const save = (drafts: Drafts) => saveToDisk(root, changedOf(readDisk(root), drafts).map((u) => changeOf(readDisk(root), drafts, u)))

  const one: Drafts = { [uid]: { value: plain({ burst: 5 }) } }
  assert.deepEqual(save(one), { ok: true })
  const file = join(root, packPath('effect', 'faetouched:ember/bolt'))
  assert.equal(readFileSync(file, 'utf8'), '{\n  "format": 2,\n  "layers": [\n    {\n      "burst": 5\n    }\n  ]\n}\n')
  assert.ok(!isChanged(readDisk(root), one, uid))
  const two: Drafts = { [uid]: { value: plain({ burst: 6 }) } }
  assert.deepEqual(save(two), { ok: true })
  assert.ok(isChanged(readDisk(root), one, uid), 'the value before, undone to, is not what is on disk')

  const change = changeOf(readDisk(root), one, uid)
  writeFileSync(file, '{ "format": 2, "layers": [{ "burst": 7 }] }')
  const stale = saveToDisk(root, [change])
  assert.ok(!stale.ok && stale.status === 409 && stale.stale?.length === 1)
  const refused = save({ [uid]: { value: plain({ burst: 5 }) }, [uidOf('layer', 'x:a')]: { value: { life: 0 } } })
  assert.ok(!refused.ok && refused.status === 422 && refused.error.includes('x:a'))
  assert.match(readFileSync(file, 'utf8'), /7/, 'one refused file keeps all of them back')
  assert.ok(!existsSync(join(root, packPath('layer', 'x:a'))))
  assert.deepEqual(save({ [uid]: null }), { ok: true })
  assert.ok(!existsSync(file))
  assert.deepEqual(readdirSync(join(root, 'minecraft'), { recursive: true, encoding: 'utf8' }).filter((f) => f.endsWith('.tmp')), [])
})

test('a file changed outside is taken out of the undo history, and the other files’ steps stay', () => {
  const v = (n: number) => ({ value: n })
  let h = startHistory<Drafts>({})
  h = change(h, { a: v(1) }, 'a1')
  h = change(h, { a: v(1), b: v(1) }, 'b1')
  h = change(h, { a: v(2), b: v(1) }, 'a2')
  const after = forget(h, 'a')
  assert.deepEqual([after.now, after.past], [{ b: v(1) }, [{ value: {}, what: 'b1' }]])
})

test('the pack’s file goes before a mod’s, and the mod’s comes back when it goes', () => {
  const uid = uidOf('layer', 'heddle:example_ring')
  const own = worldOf(disk).layers.get('heddle:example_ring')
  assert.deepEqual(worldOf(disk, { [uid]: { value: { burst: 1 } } }).layers.get('heddle:example_ring'), { burst: 1 })
  assert.deepEqual(worldOf(disk, { [uid]: null }).layers.get('heddle:example_ring'), own)
  assert.ok(madeFrom(worldOf(disk), 'heddle:example_ring').includes('effect heddle:example_bolt'))
})

test('the editor says what is recorded for Heddle’s EditorAgreesTest', () => {
  const now = recordedText(record())
  assert.ok(now === readFileSync(RECORDED, 'utf8').replaceAll('\r\n', '\n'), 'It differs: run node visualizer/src/effect-editor/record.ts, then Heddle’s tests, which say whether Heddle agrees.')
})
