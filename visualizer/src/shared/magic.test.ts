// Tests for the Magic tab's shared change function (src/shared/magic.ts, B-234).
// Run with Node's own test runner, which strips the types (no dependency):
//   node --test src/shared/magic.test.ts        (from visualizer/, with node_modules for zod)
import { test } from 'node:test'
import assert from 'node:assert/strict'
import {
  applyMagicMutation,
  applyMagicMutations,
  emptyMagicFile,
  labelSuggestions,
  labelsToCopy,
  MagicFile,
  mergeTextChange,
  sameTextTarget,
  serializeMagicFile,
  type MagicFile as MagicFileT,
  type MagicMutation,
} from './magic.ts'

/** Applies a change that must succeed. */
function apply(file: MagicFileT, m: MagicMutation): MagicFileT {
  const r = applyMagicMutation(file, m)
  if (!r.ok) assert.fail(`refused: ${r.error}`)
  return r.file
}

/** Applies a change that must be refused, and checks the file is unchanged. */
function refuse(file: MagicFileT, m: MagicMutation): string {
  const before = JSON.stringify(file)
  const r = applyMagicMutation(file, m)
  assert.equal(r.ok, false, 'should be refused')
  assert.equal(JSON.stringify(file), before, 'the file passed in must not change')
  return r.ok ? '' : r.error
}

/** A file with two gems, the first holding two fields. */
function twoGems(): MagicFileT {
  let f = emptyMagicFile()
  f = apply(f, { op: 'add_entry', section: 'gems', name: 'A' })
  f = apply(f, { op: 'add_entry', section: 'gems', name: 'B' })
  f = apply(f, { op: 'add_field', section: 'gems', id: 'gem-1' })
  f = apply(f, { op: 'add_field', section: 'gems', id: 'gem-1' })
  f = apply(f, { op: 'set_field', section: 'gems', id: 'gem-1', index: 0, label: 'L1', text: 'T1' })
  f = apply(f, { op: 'set_field', section: 'gems', id: 'gem-1', index: 1, label: 'L2', text: 'T2' })
  return f
}

const gems = (f: MagicFileT) => f.sections.gems.entries

test('the empty file passes its own schema and is written with two spaces and a final newline', () => {
  const f = emptyMagicFile()
  assert.ok(MagicFile.safeParse(f).success)
  const text = serializeMagicFile(f)
  assert.ok(text.endsWith('}\n'))
  assert.ok(text.includes('\n  "version": 1,'))
  assert.deepEqual(Object.keys(f.sections), ['frames', 'woods', 'gems', 'glyphs', 'enchantments', 'curios'])
})

test('add an entry: trimmed name, no fields, a fresh id, at the end', () => {
  let f = emptyMagicFile()
  f = apply(f, { op: 'add_entry', section: 'frames', name: '  Oak frame  ' })
  f = apply(f, { op: 'add_entry', section: 'frames', name: 'Second' })
  assert.deepEqual(f.sections.frames.entries, [
    { id: 'frame-1', name: 'Oak frame', fields: [] },
    { id: 'frame-2', name: 'Second', fields: [] },
  ])
  assert.equal(f.sections.frames.nextId, 3)
  const r = applyMagicMutation(f, { op: 'add_entry', section: 'woods', name: 'W' })
  assert.ok(r.ok && r.created === 'wood-1')
  refuse(f, { op: 'add_entry', section: 'frames', name: '   ' })
})

test('the file passed in is never changed', () => {
  const f = twoGems()
  const before = JSON.stringify(f)
  apply(f, { op: 'delete_entry', section: 'gems', id: 'gem-1' })
  apply(f, { op: 'set_field', section: 'gems', id: 'gem-1', index: 0, text: 'changed' })
  apply(f, { op: 'move_entry', section: 'gems', id: 'gem-1', dir: 'down' })
  assert.equal(JSON.stringify(f), before)
})

test('rename an entry', () => {
  const f = apply(twoGems(), { op: 'rename_entry', section: 'gems', id: 'gem-2', name: ' Ember\nstone ' })
  assert.equal(gems(f)[1].name, 'Ember stone')
  assert.equal(gems(f)[1].id, 'gem-2')
  refuse(f, { op: 'rename_entry', section: 'gems', id: 'gem-2', name: '' })
})

test('duplicate an entry: a copy with a new id, right after the original, its fields copied', () => {
  const f = apply(twoGems(), { op: 'duplicate_entry', section: 'gems', id: 'gem-1' })
  assert.deepEqual(gems(f).map((e) => e.id), ['gem-1', 'gem-3', 'gem-2'])
  assert.equal(gems(f)[1].name, 'A (copy)')
  assert.deepEqual(gems(f)[1].fields, gems(f)[0].fields)
  // Editing the copy leaves the original alone.
  const g = apply(f, { op: 'set_field', section: 'gems', id: 'gem-3', index: 0, text: 'copy only' })
  assert.equal(gems(g)[0].fields[0].text, 'T1')
  assert.equal(gems(g)[1].fields[0].text, 'copy only')
})

test('move an entry up and down; past either end is refused', () => {
  let f = twoGems()
  f = apply(f, { op: 'move_entry', section: 'gems', id: 'gem-2', dir: 'up' })
  assert.deepEqual(gems(f).map((e) => e.id), ['gem-2', 'gem-1'])
  f = apply(f, { op: 'move_entry', section: 'gems', id: 'gem-2', dir: 'down' })
  assert.deepEqual(gems(f).map((e) => e.id), ['gem-1', 'gem-2'])
  refuse(f, { op: 'move_entry', section: 'gems', id: 'gem-1', dir: 'up' })
  refuse(f, { op: 'move_entry', section: 'gems', id: 'gem-2', dir: 'down' })
})

test('delete an entry', () => {
  const f = apply(twoGems(), { op: 'delete_entry', section: 'gems', id: 'gem-1' })
  assert.deepEqual(gems(f).map((e) => e.id), ['gem-2'])
})

test('ids are never reused after a delete', () => {
  let f = twoGems()
  f = apply(f, { op: 'delete_entry', section: 'gems', id: 'gem-2' })
  f = apply(f, { op: 'add_entry', section: 'gems', name: 'C' })
  assert.equal(gems(f)[1].id, 'gem-3')
  f = apply(f, { op: 'delete_entry', section: 'gems', id: 'gem-3' })
  f = apply(f, { op: 'duplicate_entry', section: 'gems', id: 'gem-1' })
  assert.equal(gems(f)[1].id, 'gem-4')
})

test('an id added by hand above the counter is not given again', () => {
  const f = emptyMagicFile()
  f.sections.curios.entries.push({ id: 'curio-7', name: 'Hand-made', fields: [] })
  const g = apply(f, { op: 'add_entry', section: 'curios', name: 'New' })
  assert.equal(g.sections.curios.entries[1].id, 'curio-8')
  assert.equal(g.sections.curios.nextId, 9)
})

test('add a field: an empty label and text at the end', () => {
  const f = apply(twoGems(), { op: 'add_field', section: 'gems', id: 'gem-2' })
  assert.deepEqual(gems(f)[1].fields, [{ label: '', text: '' }])
})

test('edit a field: label and text separately; text keeps its line breaks and spaces, a label is one line', () => {
  let f = twoGems()
  f = apply(f, { op: 'set_field', section: 'gems', id: 'gem-1', index: 0, text: '  line one\nline two\n' })
  assert.deepEqual(gems(f)[0].fields[0], { label: 'L1', text: '  line one\nline two\n' })
  f = apply(f, { op: 'set_field', section: 'gems', id: 'gem-1', index: 0, label: 'Mana\r\ncost ' })
  assert.deepEqual(gems(f)[0].fields[0], { label: 'Mana cost ', text: '  line one\nline two\n' })
  refuse(f, { op: 'set_field', section: 'gems', id: 'gem-1', index: 2, text: 'x' })
  refuse(f, { op: 'set_field', section: 'gems', id: 'gem-1', index: 0 })
})

test('move a field up and down; past either end is refused', () => {
  let f = twoGems()
  f = apply(f, { op: 'move_field', section: 'gems', id: 'gem-1', index: 1, dir: 'up' })
  assert.deepEqual(gems(f)[0].fields.map((x) => x.label), ['L2', 'L1'])
  f = apply(f, { op: 'move_field', section: 'gems', id: 'gem-1', index: 0, dir: 'down' })
  assert.deepEqual(gems(f)[0].fields.map((x) => x.label), ['L1', 'L2'])
  refuse(f, { op: 'move_field', section: 'gems', id: 'gem-1', index: 0, dir: 'up' })
  refuse(f, { op: 'move_field', section: 'gems', id: 'gem-1', index: 1, dir: 'down' })
  refuse(f, { op: 'move_field', section: 'gems', id: 'gem-1', index: 5, dir: 'up' })
})

test('delete a field', () => {
  let f = apply(twoGems(), { op: 'delete_field', section: 'gems', id: 'gem-1', index: 0 })
  assert.deepEqual(gems(f)[0].fields, [{ label: 'L2', text: 'T2' }])
  refuse(f, { op: 'delete_field', section: 'gems', id: 'gem-1', index: 1 })
  f = apply(f, { op: 'delete_field', section: 'gems', id: 'gem-1', index: 0 })
  assert.deepEqual(gems(f)[0].fields, [])
})

test("copy another entry's labels: empty text, labels already there and blank ones skipped", () => {
  let f = twoGems()
  f = apply(f, { op: 'add_field', section: 'gems', id: 'gem-1' }) // a third field with a blank label
  f = apply(f, { op: 'add_field', section: 'gems', id: 'gem-2' })
  f = apply(f, { op: 'set_field', section: 'gems', id: 'gem-2', index: 0, label: 'l2 ', text: 'mine' })
  assert.equal(labelsToCopy(gems(f)[1], gems(f)[0]), 1)
  f = apply(f, { op: 'copy_labels', section: 'gems', id: 'gem-2', from: 'gem-1' })
  assert.deepEqual(gems(f)[1].fields, [
    { label: 'l2 ', text: 'mine' },
    { label: 'L1', text: '' },
  ])
  // The source is untouched.
  assert.deepEqual(gems(f)[0].fields.slice(0, 2), [
    { label: 'L1', text: 'T1' },
    { label: 'L2', text: 'T2' },
  ])
  refuse(f, { op: 'copy_labels', section: 'gems', id: 'gem-2', from: 'gem-2' })
  refuse(f, { op: 'copy_labels', section: 'gems', id: 'gem-2', from: 'gem-9' })
})

test("set a section's notes, kept as typed", () => {
  const f = apply(emptyMagicFile(), { op: 'set_notes', section: 'glyphs', notes: 'Every glyph\n  changes one gem.' })
  assert.equal(f.sections.glyphs.notes, 'Every glyph\n  changes one gem.')
  assert.equal(f.sections.gems.notes, '')
})

test('an unknown section or id is refused without changing the file', () => {
  const f = twoGems()
  refuse(f, { op: 'add_entry', section: 'wands', name: 'X' } as unknown as MagicMutation)
  refuse(f, { op: 'set_notes', section: 'wands', notes: 'X' } as unknown as MagicMutation)
  refuse(f, { op: 'rename_entry', section: 'gems', id: 'gem-9', name: 'X' })
  refuse(f, { op: 'rename_entry', section: 'woods', id: 'gem-1', name: 'X' }) // the right id in the wrong section
  refuse(f, { op: 'duplicate_entry', section: 'gems', id: 'nope' })
  refuse(f, { op: 'move_entry', section: 'gems', id: 'nope', dir: 'up' })
  refuse(f, { op: 'delete_entry', section: 'gems', id: 'nope' })
  refuse(f, { op: 'add_field', section: 'gems', id: 'nope' })
  refuse(f, { op: 'set_field', section: 'gems', id: 'nope', index: 0, text: 'x' })
  refuse(f, { op: 'move_field', section: 'gems', id: 'nope', index: 0, dir: 'down' })
  refuse(f, { op: 'delete_field', section: 'gems', id: 'nope', index: 0 })
  refuse(f, { op: 'copy_labels', section: 'gems', id: 'nope', from: 'gem-1' })
})

test('a batch applies in order and skips only what is refused', () => {
  const f = twoGems()
  const r = applyMagicMutations(f, [
    { op: 'rename_entry', section: 'gems', id: 'gem-1', name: 'First' },
    { op: 'delete_entry', section: 'gems', id: 'gem-9' },
    { op: 'add_entry', section: 'gems', name: 'Third' },
  ])
  assert.deepEqual(r.refused.map((x) => x.index), [1])
  assert.deepEqual(gems(r.file).map((e) => `${e.id}:${e.name}`), ['gem-1:First', 'gem-2:B', 'gem-3:Third'])
})

test('the schema refuses a file with an id used twice, and keeps keys added by hand', () => {
  const f = twoGems()
  const dup = JSON.parse(JSON.stringify(f))
  dup.sections.woods.entries.push({ id: 'gem-1', name: 'Dup', fields: [] })
  assert.equal(MagicFile.safeParse(dup).success, false)
  const extra = JSON.parse(JSON.stringify(f))
  extra.sections.gems.entries[0].status = 'draft'
  const parsed = MagicFile.parse(extra)
  const saved = apply(parsed, { op: 'rename_entry', section: 'gems', id: 'gem-1', name: 'Kept' })
  assert.equal((gems(saved)[0] as Record<string, unknown>).status, 'draft')
  // A file without nextId (written by hand) still loads.
  const bare = JSON.parse(JSON.stringify(f))
  delete bare.sections.frames.nextId
  assert.equal(MagicFile.parse(bare).sections.frames.nextId, 1)
})

test('label suggestions come from the other entries of the same section, each once', () => {
  let f = twoGems()
  f = apply(f, { op: 'add_field', section: 'gems', id: 'gem-2' })
  f = apply(f, { op: 'set_field', section: 'gems', id: 'gem-2', index: 0, label: 'l1' })
  assert.deepEqual(labelSuggestions(f.sections.gems, 'gem-2'), ['L1', 'L2'])
  assert.deepEqual(labelSuggestions(f.sections.gems, 'gem-1'), ['l1'])
  assert.deepEqual(labelSuggestions(f.sections.woods, 'x'), [])
})

test('text changes to the same box fold together; others do not', () => {
  const a: MagicMutation = { op: 'set_field', section: 'gems', id: 'gem-1', index: 0, label: 'L' }
  const b: MagicMutation = { op: 'set_field', section: 'gems', id: 'gem-1', index: 0, text: 'T' }
  const c: MagicMutation = { op: 'set_field', section: 'gems', id: 'gem-1', index: 1, text: 'T' }
  assert.ok(sameTextTarget(a, b))
  assert.ok(!sameTextTarget(a, c))
  assert.deepEqual(mergeTextChange(a, b), { op: 'set_field', section: 'gems', id: 'gem-1', index: 0, label: 'L', text: 'T' })
  assert.ok(sameTextTarget({ op: 'set_notes', section: 'gems', notes: '' }, { op: 'set_notes', section: 'gems', notes: 'x' }))
  assert.ok(!sameTextTarget({ op: 'set_notes', section: 'gems', notes: '' }, { op: 'set_notes', section: 'woods', notes: 'x' }))
})
