// Saving, undo after a save, renaming, notes and examples, on a copy of the
// repository's Cantrip files. What Cantrip itself makes of the editor's files
// is tested on its side, from the files record.ts writes.
import assert from 'node:assert/strict'
import { existsSync, readFileSync, rmSync, writeFileSync } from 'node:fs'
import { join } from 'node:path'
import test from 'node:test'
import { change, startHistory, undo } from '../components/editor/history.ts'
import { setAt } from '../components/editor/pointer.ts'
import { validate, type SchemaNode } from '../components/editor/schema.ts'
import type { MagicEntry } from '../shared/magic.ts'
import { WORDS, type World } from './data.ts'
import { isChanges, readDisk, saveToDisk } from './disk.ts'
import { addExample, afterSave, changedDrafts, draftOf, put, readWork, rename, staleDrafts, startWork, touched, uidOf, workText, type Work } from './drafts.ts'
import { EXAMPLES } from './examples.ts'
import { draftFromNote, freeId } from './notes.ts'
import { MADE_STAFF, makeThem, sampleRoot } from './record.ts'
import { readWorld } from './rules.ts'
import { componentOf, makingOf, staffOf } from './staff.ts'
import { changesOf, LANG_FILE, namesOf, PACK_DATA, packPath, worldOf, type Change, type DiskState } from './state.ts'

/** A copy with the recorded files saved into it. */
function saved(run: (root: string, state: DiskState, work: Work) => void): void {
  const root = sampleRoot()
  try {
    const before = readDisk(root)
    const work = makeThem(before)
    assert.deepEqual(saveToDisk(root, changesOf(before, work.drafts)), { ok: true })
    run(root, readDisk(root), work)
  } finally {
    rmSync(root, { recursive: true, force: true })
  }
}
const GEM = packPath('gem', 'cantrip_made:shard')
const SPELL = packPath('spell', 'cantrip_made:lance')
const read = (root: string, file: string) => readFileSync(join(root, file), 'utf8')
const refused = (a: ReturnType<typeof saveToDisk>, status: number): string => {
  assert.ok(!a.ok && a.status === status, `refused with ${status}: ${JSON.stringify(a)}`)
  return a.error
}

test('a save writes nowhere but to Cantrip’s files of the pack, the language file and the kept staves', () =>
  saved((root) => {
    const good = read(root, GEM)
    for (const file of ['AGENTS.md', '../x.json', `${PACK_DATA}/../cantrip/gem/x.json`, `${PACK_DATA}/../x.json`, `${PACK_DATA}/a/cantrip/gem/../../../../x.json`, `${PACK_DATA}/a/cantrip/nothing/x.json`, `${PACK_DATA}/a/recipe/x.json`, `${PACK_DATA}/a/cantrip/gem/X.json`, 'suite/cantrip/src/main/resources/data/cantrip/cantrip/tag/fire.json'])
      refused(saveToDisk(root, [{ file, before: null, after: good }]), 400)
    refused(saveToDisk(root, [{ file: LANG_FILE, before: read(root, LANG_FILE), after: null }]), 400)
    const twice: Change = { file: GEM, before: good, after: good.replace('#4FB8A8', '#000000') }
    refused(saveToDisk(root, [twice, twice]), 400)
    assert.equal(read(root, GEM), good)
  }))

test('a save is refused whole where one file changed since it was opened', () =>
  saved((root, state) => {
    writeFileSync(join(root, GEM), state.files.find((f) => f.path === GEM)!.text + '\n')
    const spell = state.files.find((f) => f.path === SPELL)!
    const changes: Change[] = [
      { file: SPELL, before: spell.text, after: spell.text.replace('"range": 24', '"range": 30') },
      { file: GEM, before: state.files.find((f) => f.path === GEM)!.text, after: null },
    ]
    assert.notEqual(changes[0]!.after, spell.text)
    const answer = saveToDisk(root, changes)
    refused(answer, 409)
    assert.deepEqual(!answer.ok && answer.stale, [GEM])
    assert.equal(read(root, SPELL), spell.text, 'the other file is not written either')
    assert.ok(existsSync(join(root, GEM)))
  }))

test('a save that Cantrip would refuse is refused, whatever the page let through', () =>
  saved((root, state) => {
    const spell = state.files.find((f) => f.path === SPELL)!
    const to = (after: string): string => refused(saveToDisk(root, [{ file: SPELL, before: spell.text, after }]), 422)
    assert.match(to('{'), /would not be JSON/)
    assert.match(to(spell.text.replace('cantrip_made:shard', 'cantrip_made:nothing')), /cantrip_made:nothing/)
    assert.match(to(spell.text.replace('"range": 24', '"rang": 24')), /rang/)
    refused(saveToDisk(root, [{ file: LANG_FILE, before: state.lang, after: '{"a": 1}' }]), 422)
    // A gem that a file of the same save still needs.
    const gem = state.files.find((f) => f.path === GEM)!
    refused(saveToDisk(root, [{ file: GEM, before: gem.text, after: null }, { file: SPELL, before: spell.text, after: spell.text.replace('"range": 24', '"range": 30') }]), 422)
    assert.equal(read(root, SPELL), spell.text)
    assert.equal(read(root, GEM), gem.text)
  }))

test('only a list of changes is a save', () => {
  const good = { file: 'a', before: null, after: 'b' }
  assert.ok(isChanges([good]))
  for (const no of [[good, 'a'], null, {}, [], [null], ['a'], [{ file: 'a', before: null }], [{ file: 1, before: null, after: null }], [{ file: 'a', before: 1, after: null }], Array.from({ length: 201 }, () => ({ file: 'a', before: null, after: null }))]) assert.ok(!isChanges(no), JSON.stringify(no)?.slice(0, 80))
})

test('undo after a save leads back, and saving that puts back every byte', () => {
  const root = sampleRoot()
  try {
    const save = (state: DiskState, work: Work) => {
      assert.deepEqual(saveToDisk(root, changesOf(state, changedDrafts(state, work))), { ok: true })
      return readDisk(root)
    }
    const first = readDisk(root)
    let h = startHistory(startWork())
    h = change(h, makeThem(first), 'Make them')
    const second = save(first, h.now)
    h = afterSave(h, first, second, h.now.drafts)
    assert.deepEqual(h.now.drafts, [], 'nothing is left to save')
    assert.deepEqual(changedDrafts(second, h.now), [])

    const gem = draftOf(second, h.now, uidOf('gem', 'cantrip_made:shard'))!
    h = change(h, put(h.now, { ...gem, value: setAt(gem.value, ['colour'], '#000000'), texts: { ...gem.texts, 'cantrip.gem.cantrip_made.shard': 'Other name' } }), 'Colour')
    const third = save(second, h.now)
    h = afterSave(h, second, third, h.now.drafts)
    assert.match(read(root, GEM), /#000000/)

    const back = undo(h)
    assert.equal(touched(third, h.now, back.now), gem.uid, 'the page goes to the gem')
    assert.deepEqual(staleDrafts(third, back.now), [], 'and may save it')
    const fourth = save(third, back.now)
    assert.equal(read(root, GEM), second.files.find((f) => f.path === GEM)!.text)
    assert.equal(fourth.lang, second.lang)

    // Back before the first save there were no files at all.
    const start = undo(undo(h))
    assert.equal(changedDrafts(fourth, start.now).length, 7)
    assert.ok(changesOf(fourth, changedDrafts(fourth, rebasedAll(fourth, start.now))).filter((c) => c.file !== LANG_FILE).every((c) => c.after === null))
    save(fourth, rebasedAll(fourth, start.now))
    assert.deepEqual(readDisk(root).files.map((f) => f.path), first.files.map((f) => f.path))
  } finally {
    rmSync(root, { recursive: true, force: true })
  }
})
const rebasedAll = (state: DiskState, work: Work): Work => ({ ...work, drafts: work.drafts.map((d) => ({ ...d, base: state.files.find((f) => f.path === packPath(d.kind, d.id))?.text ?? null })) })

test('another ID for a new file goes to all that name it', () => {
  const root = sampleRoot()
  try {
    const state = readDisk(root)
    let work = makeThem(state)
    for (const [kind, from, to] of [['gem', 'shard', 'splinter'], ['spell', 'lance', 'pike'], ['glyph', 'fork', 'trident'], ['wood', 'cherry', 'plum']] as const) {
      const mine = work.drafts.find((d) => d.kind === kind && d.id === `cantrip_made:${from}`)!
      work = rename(work, mine.uid, `cantrip_made:${to}`, readWorld(worldOf(state, work.drafts)))
    }
    // The glyph's "paths" is its drawing, which has a name of its own.
    const written = JSON.stringify(work).replace('"paths":"cantrip_made:fork"', '')
    assert.doesNotMatch(written, /cantrip_made[:.](shard|lance|fork"|cherry)/)
    assert.deepEqual(work.staff, { ...MADE_STAFF, wood: 'cantrip_made:plum', faces: [{ spell: 'cantrip_made:pike', glyph: 'cantrip_made:trident' }, {}, {}, {}] })
    const reading = readWorld(worldOf(state, work.drafts))
    for (const d of work.drafts) assert.deepEqual(reading.get(uidOf(d.kind, d.id))!.problems, [], d.id)
    assert.equal(namesOf(state, work.drafts).get('spell cantrip_made:pike'), 'Made spell', 'and keeps its name')
  } finally {
    rmSync(root, { recursive: true, force: true })
  }
})

test('the drafts a browser keeps are read back as they were, and anything else as nothing', () =>
  saved((_, __, work) => {
    assert.deepEqual(readWork(workText(work)), work)
    for (const no of [null, '', '{', '[]', '{"format":2}', workText({ ...work, drafts: [{ ...work.drafts[0]!, kind: 'nothing' as never }] })]) assert.equal(readWork(no), undefined)
  }))

test('every example can be saved as it is, and says that it is one', () => {
  const root = sampleRoot()
  try {
    const state = readDisk(root)
    for (const example of EXAMPLES) {
      const { work } = addExample(state, startWork(), example)
      const world = worldOf(state, work.drafts)
      const reading = readWorld(world)
      for (const d of work.drafts) {
        assert.deepEqual(reading.get(uidOf(d.kind, d.id))!.problems, [], d.id)
        assert.match(d.id, /^faetouched:example_/)
        assert.ok(d.example)
      }
      assert.equal(addExample(state, work, example).work.drafts.length, work.drafts.length, 'opened twice, it is there once')
      assert.deepEqual(componentOf(world, work.staff).missing, [])
    }
  } finally {
    rmSync(root, { recursive: true, force: true })
  }
})

// ---------- Notes ----------

const note = (name: string, ...fields: [string, string][]): MagicEntry => ({ id: 'note-1', name, fields: fields.map(([label, text]) => ({ label, text })) }) as MagicEntry

test('a note’s lines go where they plainly belong, and every other one stays word for word', () =>
  saved((_, state) => {
    const world: World = worldOf(state)
    const names = namesOf(state)
    const from = (entry: MagicEntry, kind: Parameters<typeof draftFromNote>[3]) => {
      const d = draftFromNote(world, names, entry, kind, () => false)
      assert.equal(d.from.taken.length + d.from.left.length, entry.fields.filter((f) => f.label !== '' || f.text !== '').length, 'no line is lost')
      return d
    }
    const spell = from(note('Ember’s Heart', ['Gem', 'Made gem'], ['Damage', '6'], ['Range', 'quite far'], ['Tags', 'cantrip:projectile, cantrip:ice'], ['Look', 'a red thread'], ['Level', '']), 'spell')
    assert.equal(spell.id, 'faetouched:embers_heart')
    assert.equal(spell.value.gem, 'cantrip_made:shard', 'a gem is found by its name')
    assert.deepEqual(spell.value.stats, { damage: 6 })
    assert.deepEqual(spell.value.tags, ['cantrip:projectile', 'cantrip:ice'])
    assert.deepEqual(spell.from.left.map((l) => [l.label, l.text]), [['Range', 'quite far'], ['Look', 'a red thread'], ['Level', '']])

    const frame = from(note('Frame', ['Range', '+15%'], ['Damage', '2'], ['Speed', 'fast']), 'frame')
    assert.deepEqual(frame.value.bonuses, [{ scope: 'global', stat: 'range', percent: 15 }, { scope: 'global', stat: 'damage', flat: 2 }])
    assert.deepEqual(frame.from.left.map((l) => l.label), ['Speed'])

    // A colour that is a word is not made up into a number.
    assert.equal(from(note('Gem', ['Colour', 'red']), 'gem').value.colour, undefined)
    assert.equal(freeId((id) => ['faetouched:a', 'faetouched:a_2'].includes(id), 'gem', 'A'), 'faetouched:a_3')
  }))

// ---------- The staff ----------

test('a staff comes back from its component as it was', () =>
  saved((_, state) => {
    const { value, missing } = componentOf(worldOf(state), MADE_STAFF)
    assert.deepEqual(missing, [])
    assert.deepEqual(staffOf(value), MADE_STAFF)
    assert.deepEqual(staffOf(null), { faces: [{}, {}, {}, {}] })
    // A spell that no gem holds can't sit in a staff, and that is said.
    assert.equal(componentOf(worldOf(state), { faces: [{ spell: 'cantrip_made:nothing' }] }).missing.length, 1)
  }))

test('the outcomes that make a staff are shown only where Cantrip has them, in its own form', () => {
  const root = sampleRoot()
  try {
    const { schemas } = readDisk(root)
    const path = 'cantrip/schemas/rules.schema.json'
    const defs = (schemas[path] as { $defs: Record<string, SchemaNode> }).$defs
    const steps = makingOf(schemas, { ...MADE_STAFF, enchantment: 'cantrip_made:hum' })
    if (!('cantripMakeStaff' in defs)) return assert.equal(steps, undefined)
    assert.ok(steps)
    assert.deepEqual(steps.map((s) => s.type), ['cantrip:make_staff', 'cantrip:carve_glyph', 'cantrip:enchant_staff', 'cantrip:cut_gem'])
    const def: Record<string, string> = { 'cantrip:make_staff': 'cantripMakeStaff', 'cantrip:carve_glyph': 'cantripCarveGlyph', 'cantrip:enchant_staff': 'cantripEnchantStaff', 'cantrip:cut_gem': 'cantripCutGem' }
    for (const s of steps) {
      const name = def[String(s.type)]!
      assert.ok(defs[name], `Cantrip has ${s.type}`)
      assert.deepEqual(validate(schemas, { file: path, at: `/$defs/${name}`, schema: defs[name] }, s, WORDS), [], String(s.type))
    }
  } finally {
    rmSync(root, { recursive: true, force: true })
  }
})
