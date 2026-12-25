// Saving, undo after a save, renaming, notes and examples, on a copy of the
// repository's Cantrip files. What Cantrip itself makes of the editor's files
// is tested on its side, from the files record.ts writes.
import assert from 'node:assert/strict'
import fs, { existsSync, readFileSync, rmSync, writeFileSync } from 'node:fs'
import { syncBuiltinESMExports } from 'node:module'
import { join } from 'node:path'
import test from 'node:test'
import { change, startHistory, undo, type History } from '../components/editor/history.ts'
import { setAt, type Json } from '../components/editor/pointer.ts'
import { validate, type SchemaNode } from '../components/editor/schema.ts'
import { keptSaves, takeBack, type FileChange } from '../components/editor/saves.ts'
import type { MagicEntry } from '../shared/magic.ts'
import { WORDS, type Kind, type World } from './data.ts'
import { deskOf, readDisk, saveToDisk } from './disk.ts'
import { add, addExample, afterSave, changedDrafts, draftOf, drop, fromUid, put, readWork, rename, staleDrafts, startWork, touched, uidOf, workText, type Work } from './drafts.ts'
import { EXAMPLES } from './examples.ts'
import { draftFromNote, freeId } from './notes.ts'
import { MADE_STAFF, makeThem, sampleRoot } from './record.ts'
import { readWorld } from './rules.ts'
import { outcomeOf } from './bench.ts'
import { CHAT_TAKES, componentOf, giveCommand, makingOf, staffOf } from './staff.ts'
import { changesOf, LANG_FILE, langBroken, namesOf, PACK_DATA, packPath, worldOf, type DiskState } from './state.ts'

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
    const twice: FileChange = { file: GEM, before: good, after: good.replace('#4FB8A8', '#000000') }
    refused(saveToDisk(root, [twice, twice]), 400)
    assert.equal(read(root, GEM), good)
  }))

test('a save is refused whole where one file changed since it was opened', () =>
  saved((root, state) => {
    writeFileSync(join(root, GEM), state.files.find((f) => f.path === GEM)!.text + '\n')
    const spell = state.files.find((f) => f.path === SPELL)!
    const changes: FileChange[] = [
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

test('a save that one file stops half way puts the others back, and says what stands', () =>
  saved((root, state) => {
    const [gem, spell] = [GEM, SPELL].map((path) => state.files.find((f) => f.path === path)!.text) as [string, string]
    const fresh = packPath('glyph', 'cantrip_made:fresh')
    const changes: FileChange[] = [
      { file: GEM, before: gem, after: gem.replace('#4FB8A8', '#000000') },
      { file: fresh, before: null, after: '{ "format": 1, "paths": "cantrip_made:fresh" }' },
      { file: SPELL, before: spell, after: spell.replace('"range": 24', '"range": 30') },
    ]
    const { renameSync, writeFileSync: write } = fs
    const failing = (more: Partial<typeof fs>, run: () => void) => {
      const before = { renameSync: fs.renameSync, writeFileSync: fs.writeFileSync }
      Object.assign(fs, { renameSync: (from: string, to: string) => { if (to.endsWith('lance.json')) throw new Error('EPERM'); renameSync(from, to) } }, more)
      syncBuiltinESMExports()
      try {
        run()
      } finally {
        Object.assign(fs, before)
        syncBuiltinESMExports()
      }
    }
    failing({}, () => assert.match(refused(saveToDisk(root, changes), 500), /^Nothing was saved: .*lance\.json can't be written; .*EPERM/))
    assert.deepEqual([read(root, GEM), existsSync(join(root, fresh)), read(root, SPELL)], [gem, false, spell])
    // The gem can't be put back either.
    failing({ writeFileSync: ((file: string, text: string, how: 'utf8') => { if (file.endsWith('shard.json')) throw new Error('EPERM'); write(file, text, how) }) as typeof write }, () => {
      const said = refused(saveToDisk(root, changes), 500)
      assert.ok(said.includes(`This file already has its new text and could not be put back: ${GEM}. What stood there is kept in visualizer/.saves/magic/`), said)
    })
    assert.match(read(root, GEM), /#000000/)
    assert.ok(!existsSync(join(root, fresh)))
    assert.deepEqual(fs.readdirSync(join(root, PACK_DATA), { recursive: true, encoding: 'utf8' }).filter((f) => f.endsWith('.tmp')), [])
  }))

test('a language file that can’t be read is left alone, by the page and by the save', () =>
  saved((root, state) => {
    const slip = state.lang.replace(/"\n\}\n$/, '",\n}\n')
    assert.notEqual(slip, state.lang)
    writeFileSync(join(root, LANG_FILE), slip)
    const now = readDisk(root)
    assert.ok(langBroken(now.lang))
    assert.equal(langBroken(state.lang), undefined)
    const named = add(startWork(), { kind: 'glyph', id: 'cantrip_made:named', name: 'Named', value: { format: 1, paths: 'cantrip_made:named' } }).work
    assert.deepEqual(changesOf(now, named.drafts).map((c) => c.file), [packPath('glyph', 'cantrip_made:named')], 'the page writes no names')
    assert.match(refused(saveToDisk(root, [{ file: LANG_FILE, before: slip, after: '{\n  "one": "line"\n}\n' }]), 422), /left alone/)
    assert.equal(read(root, LANG_FILE), slip)
    // The game reads past a comment, and a save would lose it.
    const noted = state.lang.replace('{', '{ // the pack’s own')
    writeFileSync(join(root, LANG_FILE), noted)
    assert.equal(namesOf(readDisk(root)).get('spell cantrip_made:lance'), 'Made spell', 'the names are still known')
    refused(saveToDisk(root, [{ file: LANG_FILE, before: noted, after: state.lang }]), 422)
  }))

test('a file with comments is read for the others, and not worked on', () =>
  saved((root, state) => {
    writeFileSync(join(root, GEM), `// mine\n${state.files.find((f) => f.path === GEM)!.text}`)
    const now = readDisk(root)
    const reading = readWorld(worldOf(now))
    const spell = reading.get('spell cantrip_made:lance')!
    assert.deepEqual([spell.problems, spell.notes], [[], []], 'its spell still finds it')
    assert.deepEqual(reading.get('gem cantrip_made:shard')!.problems, [], 'and it is checked like any other')
    assert.equal(draftOf(now, startWork(), 'gem cantrip_made:shard'), undefined)
    // One the editor can make nothing of is there all the same.
    writeFileSync(join(root, GEM), "{ 'format': 1 }")
    const verdict = readWorld(worldOf(readDisk(root))).get('spell cantrip_made:lance')!
    assert.deepEqual(verdict.problems, [])
    assert.match(verdict.notes.map((n) => n.message).join(), /The gem file cantrip_made:shard is there, but this editor can’t read it/)
  }))

test('a whole save is taken back, and what Cantrip would then refuse is said first', () =>
  saved((root, state) => {
    const spell = state.files.find((f) => f.path === SPELL)!
    const other = packPath('spell', 'cantrip_made:other')
    assert.deepEqual(keptSaves(deskOf(root)).map((s) => [s.moved, s.warnings]), [[[], []]])
    // Another spell of the gem that the first save made: the pack stands without it only while that spell is not there.
    assert.ok(saveToDisk(root, [{ file: other, before: null, after: spell.text }]).ok)
    const [, first] = keptSaves(deskOf(root))
    assert.equal(first!.warnings.length, 1)
    // What is wrong already is no news.
    const wrong = packPath('spell', 'cantrip_made:wrong')
    writeFileSync(join(root, wrong), '{}')
    assert.equal(keptSaves(deskOf(root))[1]!.warnings.length, 1)
    rmSync(join(root, wrong))
    assert.match(first!.warnings[0]!, /^Cantrip would refuse the spell cantrip_made:other: .*cantrip_made:shard/)
    assert.ok(takeBack(deskOf(root), first!.id).ok)
    assert.deepEqual([existsSync(join(root, GEM)), existsSync(join(root, SPELL)), read(root, other)], [false, false, spell.text])
    assert.notEqual(read(root, LANG_FILE), state.lang)
    // The author’s own files come through a save and its way back without a byte’s change.
    assert.ok(takeBack(deskOf(root), keptSaves(deskOf(root))[0]!.id).ok)
    assert.deepEqual([read(root, SPELL), read(root, LANG_FILE)], [spell.text, state.lang])
  }))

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

test('a draft that says what its file says again is nothing to save, and no quarrel', () =>
  saved((root, state) => {
    const [d] = [draftOf(state, { ...startWork(), drafts: [] }, uidOf('gem', 'cantrip_made:shard'))!]
    const old = { ...d, base: '{"another": "text"}' }
    const work: Work = { ...startWork(), drafts: [old] }
    assert.deepEqual([changedDrafts(state, work), staleDrafts(state, work)], [[], []])
    const other: Work = { ...work, drafts: [{ ...old, value: setAt(old.value, ['colour'], '#000000') }] }
    assert.deepEqual([changedDrafts(state, other).length, staleDrafts(state, other).length], [1, 1])
    const named: Work = { ...work, drafts: [{ ...old, texts: { 'cantrip.gem.cantrip_made.shard': 'Other name' } }] }
    assert.deepEqual([changedDrafts(state, named).length, staleDrafts(state, named).length], [1, 1])
    const gone: Work = { ...work, drafts: [{ ...old, gone: true }] }
    assert.equal(changedDrafts(state, gone).length, 1)
    rmSync(join(root, GEM))
    assert.deepEqual(changedDrafts(readDisk(root), gone), [])
  }))

test('undo after a save loses nothing of the steps before it', () => {
  const root = sampleRoot()
  try {
    let state = readDisk(root)
    let h: History<Work> = startHistory(startWork())
    let at = 0
    const step = (next: Work) => void (h = change(h, next, 'A step', undefined, (at += 5000)))
    const glyph = (id: string, paths = id) => add(h.now, { kind: 'glyph', id: `cantrip_made:${id}`, value: { format: 1, paths: `cantrip_made:${paths}` } }).work
    const save = () => {
      const drafts = changedDrafts(state, h.now)
      assert.deepEqual(saveToDisk(root, changesOf(state, drafts)), { ok: true })
      const after = readDisk(root)
      h = afterSave(h, state, after, drafts)
      state = after
    }
    const back = (n: number) => Array.from({ length: n }).reduce<History<Work>>(undo, h).now.drafts.map((d): Json => [d.id.split(':')[1]!, d.gone ? 'gone' : (d.value as { paths: string }).paths.split(':')[1]!])

    // A draft that was dropped before another file was made and saved.
    step(glyph('dropped'))
    step(drop(h.now, h.now.drafts[0]!.uid))
    step(glyph('second'))
    save()
    assert.deepEqual(back(2), [['dropped', 'dropped'], ['second', 'gone']])

    // A file filled in first and given its ID last.
    h = startHistory(startWork())
    step(glyph('new_glyph', 'an_hours_work'))
    step(rename(h.now, h.now.drafts[0]!.uid, 'cantrip_made:final', readWorld(worldOf(state, h.now.drafts))))
    save()
    assert.deepEqual(back(1), [['new_glyph', 'an_hours_work'], ['final', 'gone']])

    // Two saves after each other.
    step(glyph('third'))
    save()
    assert.deepEqual(back(1), [['third', 'gone']])
    assert.deepEqual(back(2), [['new_glyph', 'an_hours_work'], ['final', 'gone'], ['third', 'gone']])
  } finally {
    rmSync(root, { recursive: true, force: true })
  }
})

test('a file that goes leaves its name, unless that is taken out too', () =>
  saved((_, state) => {
    const gem = { ...draftOf(state, startWork(), 'gem cantrip_made:shard')!, gone: true }
    const key = 'cantrip.gem.cantrip_made.shard'
    const files = (texts: Record<string, string>) => changesOf(state, [{ ...gem, texts }]).map((c) => [c.file, c.after === null || !c.after.includes(key)])
    assert.deepEqual(files({}), [[GEM, true]])
    assert.deepEqual(files({ [key]: 'Another name' }), [[GEM, true]], 'a name typed before it was taken out goes nowhere')
    assert.deepEqual(files({ [key]: '' }), [[GEM, true], [LANG_FILE, true]])
  }))

test('only the kinds the editor works on open as files', () => {
  assert.deepEqual(fromUid('gem a:b'), { kind: 'gem', id: 'a:b' })
  for (const uid of ['element cantrip:fire', 'nothing a:b', 'gem', 'new-1', 'constructor a:b']) assert.equal(fromUid(uid), undefined, uid)
})

test('another ID for a new file goes to all that name it', () => {
  const root = sampleRoot()
  try {
    const state = readDisk(root)
    let work = makeThem(state)
    // A piece that gives charges back names a tag, which Cantrip looks up only in the game.
    work = add(work, { kind: 'tag', id: 'cantrip_made:school', value: { format: 1, kind: 'school' } }).work
    work = add(work, { kind: 'enchantment', id: 'cantrip_made:hum', value: { format: 1, break_effect: [{ piece: 'cantrip:restore_charges', tag: 'cantrip_made:school' }] } }).work
    for (const [kind, from, to] of [['tag', 'school', 'college'], ['gem', 'shard', 'splinter'], ['spell', 'lance', 'pike'], ['glyph', 'fork', 'trident'], ['wood', 'cherry', 'plum']] as const) {
      const mine = work.drafts.find((d) => d.kind === kind && d.id === `cantrip_made:${from}`)!
      work = rename(work, mine.uid, `cantrip_made:${to}`, readWorld(worldOf(state, work.drafts)))
    }
    // The glyph's "paths" is its drawing, which has a name of its own.
    const written = JSON.stringify(work).replace('"paths":"cantrip_made:fork"', '')
    assert.doesNotMatch(written, /cantrip_made[:.](school|shard|lance|fork"|cherry)/)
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

    // Of two lines with one label the first is in the file, and the second says so.
    const twice = from(note('Gem', ['Pattern', 'cantrip_made:one'], ['Pattern', 'cantrip_made:two']), 'frame')
    assert.equal(twice.value.pattern, 'cantrip_made:one')
    assert.deepEqual([twice.from.taken, twice.from.left].map((l) => l.map((x) => x.text)), [['cantrip_made:one'], ['cantrip_made:two']])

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

test('the command that gives a staff works in the chat or in a command block, and its length tells which', () =>
  saved((_, state) => {
    const { value } = componentOf(worldOf(state), MADE_STAFF)
    const command = giveCommand(value)
    assert.match(command, /^\/give @p faetouched:cantrip_staff\[cantrip:staff=\{/)
    assert.ok(command.length > CHAT_TAKES, 'a staff with one gem is too long for the chat already')
    assert.ok(giveCommand(componentOf(worldOf(state), { faces: [] }).value).length <= CHAT_TAKES)
  }))

test('what Cantrip looks up only in the game refuses no file', () => {
  const root = sampleRoot()
  try {
    const state = readDisk(root)
    const verdict = (tag: Json) => {
      let work = add(startWork(), { kind: 'tag', id: 'cantrip_made:school', value: tag }).work
      work = add(work, { kind: 'enchantment', id: 'cantrip_made:hum', value: { format: 1, break_effect: [{ piece: 'cantrip:restore_charges', tag: 'cantrip_made:school' }] } }).work
      const reading = readWorld(worldOf(state, work.drafts))
      return [reading.get('tag cantrip_made:school')!.problems.length > 0, reading.get('enchantment cantrip_made:hum')!.problems]
    }
    assert.deepEqual(verdict({ format: 1, kind: 'school' }), [false, []])
    assert.deepEqual(verdict({ format: 1, kind: 'nothing' }), [true, []], 'the tag is refused, and what names it is not')
  } finally {
    rmSync(root, { recursive: true, force: true })
  }
})

test('a species is held to what its behaviours read, and another mod’s behaviour is left to that mod', () => {
  const root = sampleRoot()
  try {
    const world = worldOf(readDisk(root))
    const files = new Map(world.files)
    const put = (kind: Kind, id: string, value: Json) => void files.set(kind, new Map(files.get(kind)).set(id, value))
    put('tag', 'cantrip_made:beast', { format: 1, kind: 'creature_kind' })
    put('kind', 'cantrip_made:beast', { format: 1 })
    put('tag', 'cantrip_made:hare', { format: 1, kind: 'species' })
    const says = (behaviour: Json, key = 'behaviours') => {
      put('species', 'cantrip_made:hare', { format: 1, entities: ['minecraft:wolf'], kind: 'cantrip_made:beast', [key]: [behaviour] })
      const { problems, notes } = readWorld({ ...world, files }).get('species cantrip_made:hare')!
      return { wrong: problems.map((p) => p.path.join('/')), notes: notes.map((n) => n.path.join('/')) }
    }
    const fine = { wrong: [], notes: [] }
    assert.deepEqual(says({ behaviour: 'cantrip:turn_aside', elements: ['cantrip:fire'], angle: 180 }), fine)
    assert.deepEqual(says({ behaviour: 'cantrip:blink_away', range: 6, least: 6, tells: 'dodge' }), fine)
    assert.deepEqual(says({ behaviour: 'cantrip:blink_away', range: 6, least: 7 }).wrong, ['behaviours/0/least'])
    assert.deepEqual(says({ behaviour: 'cantrip:blink_away', least: 8 }), fine, 'range is 8 when it is left out')
    assert.deepEqual(says({ behavior: 'cantrip:blink_away', least: 9 }, 'behaviors').wrong, ['behaviors/0/least'], 'in the American spelling too')
    assert.deepEqual(says({ behaviour: 'cantrip:turn_aside', range: 6 }).wrong, ['behaviours/0/range'], 'a setting of the other behaviour')
    assert.deepEqual(says({ behaviour: 'cantrip:turn_aside', elements: ['cantrip:nothing'] }).wrong, ['behaviours/0/elements/0'])
    assert.deepEqual(says({ behaviour: 'cantrip:hop' }).wrong, ['behaviours/0/behaviour'])
    assert.deepEqual(says({ behaviour: 'other:hop', height: 3 }), { wrong: [], notes: ['behaviours/0'] })
  } finally {
    rmSync(root, { recursive: true, force: true })
  }
})

test('of one stat written in two ways the last holds, on the bench as in Cantrip, and the page says so', () =>
  saved((_, state) => {
    const pair = draftOf(state, startWork(), uidOf('pair', 'cantrip_made:fork_lance'))!
    const world = worldOf(state, [{ ...pair, value: { ...(pair.value as object), stats: { damage: { flat: 100 }, 'cantrip:damage': { flat: 1 } } } }])
    const reading = readWorld(world)
    const verdict = reading.get('pair cantrip_made:fork_lance')!
    assert.deepEqual(verdict.problems, [])
    assert.deepEqual(verdict.notes.map((n) => n.path), [['stats', 'damage']])
    const [face] = outcomeOf(world, reading, MADE_STAFF).faces
    // 6, half as much again for ice from the wood, and 1.
    assert.equal(face!.stats.find((s) => s.stat === 'cantrip:damage')!.value, 10)
  }))

test('a spell for a gem says so when nothing gives it charges, and is saved all the same', () =>
  saved((_, state) => {
    const lance = draftOf(state, startWork(), uidOf('spell', 'cantrip_made:lance'))!
    const notes = (change: object) => {
      const { problems, notes } = readWorld(worldOf(state, [{ ...lance, value: { ...(lance.value as object), ...change } }])).get('spell cantrip_made:lance')!
      assert.deepEqual(problems, [])
      return notes.filter((n) => n.message.includes('always empty')).map((n) => n.path)
    }
    assert.deepEqual(notes({}), [])
    assert.deepEqual(notes({ stats: { damage: 6 } }), [['stats']])
    assert.deepEqual(notes({ stats: { max_charges: 0 } }), [['stats', 'max_charges']])
    assert.deepEqual(notes({ stats: { max_charges: 0, 'cantrip:max_charges': 4 } }), [], 'of one stat written twice the last holds')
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
