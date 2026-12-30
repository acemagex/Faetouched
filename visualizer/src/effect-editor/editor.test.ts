// The effect editor without its screens: what it refuses, what it says of costs,
// what it writes, and that it still says what is recorded for Heddle's test.
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { cpSync, existsSync, mkdirSync, readdirSync, readFileSync, rmSync, writeFileSync } from 'node:fs'
import { createRequire } from 'node:module'
import { join } from 'node:path'
import { change, redo, startHistory, undo, type History } from '../components/editor/history.ts'
import type { Json } from '../components/editor/pointer.ts'
import { toCss } from './colour.ts'
import { keptSaves, takeBack } from '../components/editor/saves.ts'
import { deskOf, readDisk, saveToDisk } from './disk.ts'
import { record, RECORDED, recordedText, ROOT } from './record.ts'
import { costOf, curve, notesOf, problemsOf, settle, type World } from './rules.ts'
import { afterSave, changedOf, changeOf, follow, fromAssetPath, isChanged, isStale, keepOver, madeFrom, newlyRefused, packPath, putDraft, touched, uidOf, valueOf, worldOf, writable, type Drafts, type Work } from './state.ts'

const { tempDir } = createRequire(import.meta.url)('../../../tools/temp.js') as { tempDir(prefix: string): string }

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

test('a layer is judged as it is once it lies over what it is made from', () => {
  const w = world({ 'x:bad': { burst: 2, life: 0 }, 'x:odd': { burst: 2, brightness: 1 } })
  assert.deepEqual(said(w, plain({ from: 'x:bad' }, { from: 'x:bad', life: 4 }, { from: 'x:odd' })), ['layers/0/from from', 'layers/2/from from'])
  assert.deepEqual(said(w, plain({ burst: 1, shape: 'Ring', size: { points: [[0, 1], [1, 2]], ease: 'OUT_CUBIC' } })), [], 'words in any case')
  assert.deepEqual(said(w, { moments: { impact: [{ burst: 1 }] } }), ['format format'])
  const has = { sprite: () => true, particle: () => true, photon: () => true }
  const capped = (l: Json) => notesOf(w, 'effect', plain(l), has).length
  assert.deepEqual([capped({ burst: 512, sprite: 'x:p' }), capped({ burst: 512, particle: { type: 'x:p' } })], [1, 0])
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
})

test('a save writes, an undo after it is a change again, and a file changed outside stops it', (t) => {
  const root = tempDir('effect-editor-')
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
  const elsewhere = saveToDisk(root, [{ file: 'suite/heddle/a.json', before: null, after: '{}' }])
  assert.ok(!elsewhere.ok && elsewhere.status === 400)
  const layer = uidOf('layer', 'x:a')
  assert.deepEqual(save({ [layer]: { value: { burst: 1 } } }), { ok: true })
  assert.deepEqual(save({ [uid]: { value: plain({ from: 'x:a' }) } }), { ok: true })
  const made = keptSaves(deskOf(root))[1]!
  assert.deepEqual([made.files[0]!.how, made.warnings.length], ['new', 1])
  assert.match(made.warnings[0]!, /refuse the effect faetouched:ember\/bolt/)
  assert.deepEqual(takeBack(deskOf(root), made.id), { ok: true })
  assert.ok(!existsSync(join(root, packPath('layer', 'x:a'))))
  assert.deepEqual(save({ [uid]: null }), { ok: true })
  assert.ok(!existsSync(file))
  assert.deepEqual(readdirSync(join(root, 'minecraft'), { recursive: true, encoding: 'utf8' }).filter((f) => f.endsWith('.tmp')), [])
})

test('undo leads back across saves, and never over a file that changed outside', () => {
  const uid = uidOf('effect', 'x:a')
  const on = (burst: number | null) => ({ ...disk, files: burst === null ? [] : [{ path: packPath('effect', 'x:a'), kind: 'effect' as const, id: 'x:a', text: JSON.stringify(plain({ burst })), own: false }] })
  const burst = (h: History<Work>) => { const d = h.now.drafts[uid]; return d && (d.value as { layers: { burst: number }[] }).layers[0]!.burst }
  const put = (h: History<Work>, state: typeof disk, n: number | null | undefined) => change(h, putDraft(state, h.now, uid, typeof n === 'number' ? plain({ burst: n }) : n), 'it')
  const none = startHistory<Work>({ drafts: {}, bases: {} })

  // The first edit of a file, saved: the undo is a change that can be saved, and so is the redo after it.
  let h = afterSave(put(none, on(1), 2), on(1), on(2), [uid])
  assert.ok(!isChanged(on(2), h.now.drafts, uid))
  h = undo(h)
  assert.deepEqual([burst(h), isChanged(on(2), h.now.drafts, uid), isStale(on(2), h.now, uid)], [1, true, false])
  h = redo(afterSave(h, on(2), on(1), [uid]))
  assert.deepEqual([burst(h), isChanged(on(1), h.now.drafts, uid), isStale(on(1), h.now, uid)], [2, true, false])

  // A file that was taken out comes back; one that was new goes again.
  h = undo(afterSave(put(none, on(1), null), on(1), on(null), [uid]))
  assert.deepEqual([burst(h), isStale(on(null), h.now, uid)], [1, false])
  h = undo(afterSave(put(none, on(null), 5), on(null), on(5), [uid]))
  assert.deepEqual([burst(h), isChanged(on(5), h.now.drafts, uid)], [null, true])

  // Changed outside, the file's text taken, and that undone: the draft is back, and known to be out of date.
  h = undo(put(follow(put(none, on(1), 2), on(9)), on(9), undefined))
  assert.deepEqual([burst(h), isStale(on(9), h.now, uid)], [2, true])
  assert.ok(!isStale(on(9), keepOver(on(9), h.now, uid), uid))
  // The same after another file was saved in between, and a draft of nothing new follows its file.
  assert.ok(isStale(on(9), afterSave(h, on(9), on(8), ['effect x:b']).now, uid))
  assert.deepEqual(follow(afterSave(put(none, on(1), 2), on(1), on(2), [uid]), on(7)).now.drafts, {})
  // Two texts further on, that draft still is what it was: a save of later work does not make it a fresh one.
  h = afterSave(put(put(follow(put(none, on(1), 2), on(9)), on(9), undefined), on(9), 3), on(9), on(3), [uid])
  h = undo(h)
  assert.deepEqual([burst(h), isStale(on(3), h.now, uid)], [9, false])
  h = undo(h)
  assert.deepEqual([burst(h), isStale(on(3), h.now, uid)], [2, true])
  assert.equal(touched(none.now, h.now), uid)
})

test('a shared layer that would break an effect made from it is known before it is saved', () => {
  const uid = uidOf('layer', 'heddle:example_ring')
  assert.ok(newlyRefused(disk, { [uid]: { value: { size: 1 } } }, [uid]).some(([e]) => e === 'effect heddle:example_bolt'))
  assert.deepEqual(newlyRefused(disk, { [uid]: { value: { burst: 1 } } }, [uid]), [])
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
