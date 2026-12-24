// Tests of the editors' pure parts: reading a schema, plain errors, places, the comparison and undo.
//   node tools/test-editor.js      (part of node tools/verify.js; no npm package needed)
import assert from 'node:assert/strict'
import { test } from 'node:test'
import type { JsonSchema } from '../../../tools/lib/json-schema.mjs'
import { diffLines, shorten } from './diff.ts'
import { idFault, idFrom, search } from './ids.ts'
import { insertItem, moveItem, removeAt, renameKey, sameJson, setAt, toText, type Json, type JsonObject } from './json.ts'
import { closest, EMPTY, problems } from './plain.ts'
import { choicesOfPattern, humanize, pointsAt, Schemas, setSwitch, starter } from './schema.ts'
import { change, changes, EMPTY_SESSION, fileKey, isStale, keepDrafts, keptDrafts, prune, rebase, redo, reviveSession, undo, valueNow, type DiskFile, type Draft, type Shelf } from './session.ts'
import { readNumber } from './typed.ts'

const COMMON: JsonSchema = {
  $defs: {
    id: { type: 'string', pattern: '^[a-z0-9_.-]+:[a-z0-9_./-]+$' },
    idOrTag: { type: 'string', pattern: '^#?[a-z0-9_.-]+:[a-z0-9_./-]+$' },
    itemId: { $ref: '#/$defs/id' },
    colour: { type: 'string', pattern: '^#[0-9a-fA-F]{6}$' },
    chance: { type: 'number', minimum: 0, maximum: 1 },
    shape: {
      type: 'object',
      required: ['piece'],
      properties: { piece: { type: 'string', enum: ['bolt', 'line', 'cloud'] } },
      allOf: [
        {
          if: { required: ['piece'], properties: { piece: { const: 'bolt' } } },
          then: { description: 'Flies until it hits.', additionalProperties: false, properties: { piece: {}, speed: { type: 'number', exclusiveMinimum: 0 }, spread: { $ref: '#/$defs/chance' } }, required: ['speed'] },
        },
        {
          if: { required: ['piece'], properties: { piece: { const: 'line' } } },
          then: { description: 'At once, along a line.', additionalProperties: false, properties: { piece: {}, reach: { type: 'integer', minimum: 1, maximum: 64 } }, required: ['reach'] },
        },
      ],
    },
  },
}

const THING: JsonSchema = {
  type: 'object',
  description: 'A thing.',
  additionalProperties: false,
  required: ['format', 'cast'],
  properties: {
    format: { const: 1 },
    cast: { $ref: 'common.json#/$defs/shape' },
    colour: { $ref: 'common.json#/$defs/colour' },
    item: { $ref: 'common.json#/$defs/itemId', description: 'What it is made of.' },
    power: { type: 'integer', minimum: 0, maximum: 10, default: 5 },
    mood: { anyOf: [{ const: 'calm', description: 'Never strikes first.' }, { const: 'wild', description: 'Strikes first.' }] },
    amount: { anyOf: [{ type: 'number', title: 'a number' }, { type: 'object', title: 'a range', additionalProperties: false, required: ['min', 'max'], properties: { min: { type: 'number' }, max: { type: 'number' } } }] },
    lasts: { anyOf: [{ type: 'integer', minimum: 1 }, { const: 'permanent' }] },
    list: { type: 'array', minItems: 1, items: { $ref: 'common.json#/$defs/idOrTag' }, uniqueItems: true },
    stats: { type: 'object', propertyNames: { enum: ['damage', 'range'] }, additionalProperties: { type: 'number' } },
    left: { type: 'string' },
    right: { type: 'string' },
  },
  not: { required: ['left', 'right'] },
}

const schemas = new Schemas({ 's/thing.json': THING, 's/common.json': COMMON })
const root = schemas.root('s/thing.json')
const say = (v: Json) => problems(schemas, root, v).map((p) => `${p.at.join('.')}: ${p.text}`)
const good: JsonObject = { format: 1, cast: { piece: 'bolt', speed: 2 } }

test('a schema says which settings there are, through references and conditions', () => {
  const s = schemas.shape(root, good)
  assert.deepEqual(s.props.map((p) => p.key), ['format', 'cast', 'colour', 'item', 'power', 'mood', 'amount', 'lasts', 'list', 'stats', 'left', 'right'])
  assert.deepEqual(s.props.filter((p) => p.required).map((p) => p.key), ['format', 'cast'])
  assert.equal(s.rest, false)
  const cast = schemas.shape(s.props[1].where, good.cast)
  assert.deepEqual(cast.props.map((p) => p.key), ['piece', 'speed', 'spread'])
  assert.deepEqual(cast.switches.get('piece'), [{ value: 'bolt', about: 'Flies until it hits.' }, { value: 'line', about: 'At once, along a line.' }])
  const line = schemas.shape(s.props[1].where, { piece: 'line' })
  assert.deepEqual(line.props.map((p) => p.key), ['piece', 'reach'])
})

test('a setting knows its limits, its choices and what it points at', () => {
  const s = schemas.shape(root, good)
  const of = (key: string, value?: Json) => schemas.shape(s.props.find((p) => p.key === key)!.where, value)
  assert.deepEqual([of('power').min, of('power').max, of('power').start, of('power').types], [0, 10, 5, ['integer']])
  assert.deepEqual(of('mood').options, [{ value: 'calm', about: 'Never strikes first.' }, { value: 'wild', about: 'Strikes first.' }])
  assert.equal(pointsAt(of('item')), 'item')
  assert.equal(of('item').about, 'What it is made of.')
  assert.equal(pointsAt(of('colour')), undefined)
  assert.deepEqual(of('amount').forms.map((f) => f.label), ['a number', 'a range'])
  assert.equal(of('amount', 3).form, 0)
  assert.equal(of('amount', { min: 1 }).form, 1, 'a half-filled range is still a range')
  assert.deepEqual(['', 0.5, 3, 'permanent', 'x'].map((v) => of('lasts', v).form), [0, 0, 0, 1, 1])
  assert.deepEqual(of('stats').rest !== null && schemas.shape(of('stats').keys!, '').options.map((o) => o.value), ['damage', 'range'])
})

test('a new file holds what is needed and guesses nothing', () => {
  assert.deepEqual(starter(schemas, root), { format: 1, cast: { piece: '' } })
  const s = schemas.shape(root, good)
  const of = (key: string) => starter(schemas, s.props.find((p) => p.key === key)!.where)
  assert.equal(of('power'), 5, 'the default the schema names')
  assert.equal(of('mood'), '')
  assert.deepEqual(of('list'), [''])
  assert.deepEqual(say(starter(schemas, root)), [`cast.piece: ${EMPTY}`])
})

test('another choice brings its settings and takes the old ones out', () => {
  const where = schemas.shape(root, good).props[1].where
  const r = setSwitch(schemas, where, { piece: 'bolt', speed: 2, spread: 0.1 }, 'piece', 'line')
  assert.deepEqual(r, { value: { piece: 'line', reach: '' }, dropped: ['speed', 'spread'] })
})

test('errors are in plain words, at the field', () => {
  assert.deepEqual(say(good), [])
  assert.deepEqual(say({ format: 1 }), ['cast: “Cast” is needed here.'])
  assert.deepEqual(say({ ...good, colur: '#112233' }), ['colur: “colur” is no setting of this. Did you mean “colour”?'])
  assert.deepEqual(say({ ...good, power: 11 }), ['power: At most 10.'])
  assert.deepEqual(say({ ...good, power: 1.5 }), ['power: This must be a whole number.'])
  assert.deepEqual(say({ ...good, power: '' }), [`power: ${EMPTY}`])
  assert.deepEqual(say({ ...good, item: 'Oak Log' }), ['item: “Oak Log”: an ID has small letters only.'])
  assert.deepEqual(say({ ...good, item: 'oak_log' }), ['item: “oak_log” needs its namespace before it, as in faetouched:oak_log.'])
  assert.deepEqual(say({ ...good, item: '#minecraft:logs' }), ["item: “#minecraft:logs”: a tag can't stand here, only one ID."])
  assert.deepEqual(say({ ...good, mood: 'clam' }), ['mood: “clam” is not allowed here. Did you mean “calm”?'])
  assert.deepEqual(say({ ...good, cast: { piece: 'bolt', speed: 0 } }), ['cast.speed: More than 0.'])
  assert.deepEqual(say({ ...good, cast: { piece: 'bolt', speed: 1, reach: 3 } }), ['cast.reach: “reach” is no setting of this as it is now: take it out.'])
  assert.deepEqual(say({ ...good, amount: { min: 1 } }), ['amount.max: “Max” is needed here.'])
  assert.deepEqual(say({ ...good, amount: true }), ['amount: This must be a number or a group of settings.'])
  assert.deepEqual(say({ ...good, lasts: 0.5 }), ['lasts: This must be a whole number.', 'lasts: At least 1.'])
  assert.deepEqual(say({ ...good, lasts: 'permanant' }), ['lasts: “permanant” is not allowed here. Did you mean “permanent”?'])
  assert.deepEqual(say({ ...good, lasts: true }), ['lasts: This must be a whole number or “permanent”.'])
  assert.deepEqual(say({ ...good, list: [] }), ['list: This list needs at least one entry.'])
  assert.deepEqual(say({ ...good, list: ['a:b', 'a:b'] }), ['list.1: Entry 2 is the same as entry 1.'])
  assert.deepEqual(say({ ...good, stats: { damge: 1 } }), ['stats.damge: “damge” is no name that is known here. Did you mean “damage”?'])
  assert.deepEqual(say({ ...good, left: 'a', right: 'b' }), ['right: “Right” can\'t stand beside “Left”: take one out.'])
})

test('a slip of the hand finds the name that was meant, and nothing far from it', () => {
  assert.equal(closest('damgae', ['damage', 'range']), 'damage')
  assert.equal(closest('fire', ['damage', 'range']), undefined)
  assert.equal(closest('cantrip:bolr', ['cantrip:bolt', 'cantrip:burst']), 'cantrip:bolt')
  assert.deepEqual(choicesOfPattern('^(cantrip:)?(cast|hit|kill)$'), ['cast', 'hit', 'kill'])
  assert.deepEqual(choicesOfPattern('^[a-z]+$'), [])
  assert.equal(humanize('num_projectiles'), 'Num projectiles')
})

test('a change at a place leaves the old value as it was', () => {
  const v: Json = { a: { b: [1, 2, 3] }, c: 1 }
  const before = JSON.stringify(v)
  assert.deepEqual(setAt(v, ['a', 'b', 1], 9), { a: { b: [1, 9, 3] }, c: 1 })
  assert.deepEqual(setAt(v, ['x', 'y'], 1), { a: { b: [1, 2, 3] }, c: 1, x: { y: 1 } })
  assert.deepEqual(removeAt(v, ['a', 'b', 0]), { a: { b: [2, 3] }, c: 1 })
  assert.deepEqual(removeAt(v, ['a']), { c: 1 })
  assert.deepEqual(insertItem(v, ['a', 'b'], 1, 7), { a: { b: [1, 7, 2, 3] }, c: 1 })
  assert.deepEqual(moveItem(v, ['a', 'b'], 0, 2), { a: { b: [2, 3, 1] }, c: 1 })
  assert.equal(moveItem(v, ['a', 'b'], 0, 3), v)
  assert.deepEqual(Object.keys(renameKey(v, [], 'a', 'z') as JsonObject), ['z', 'c'], 'a renamed key keeps its place')
  assert.equal(renameKey(v, [], 'a', 'c'), v, 'a name that is taken takes nothing over')
  assert.equal(JSON.stringify(v), before)
  assert.ok(sameJson({ a: 1, b: 2 }, { b: 2, a: 1 }))
  assert.ok(!sameJson([1, 2], [2, 1]))
})

test('the comparison shows what goes out and what comes in', () => {
  const kinds = (a: string, b: string) => diffLines(a, b).map((l) => `${{ same: ' ', out: '-', in: '+' }[l.kind]}${l.text}`)
  assert.deepEqual(kinds('a\nb\nc\n', 'a\nx\nc\n'), [' a', '-b', '+x', ' c'])
  assert.deepEqual(kinds('', 'a\n'), ['+a'])
  assert.deepEqual(kinds('a\r\nb\r\n', 'a\nb\n'), [' a', ' b'], 'line endings are no change')
  const long = Array.from({ length: 30 }, (_, i) => `line ${i}`)
  const next = long.map((l, i) => (i === 15 ? 'other' : l))
  const short = shorten(diffLines(long.join('\n'), next.join('\n')), 2)
  assert.deepEqual(short.map((l) => (l.kind === 'gap' ? l.lines : l.text)), [13, 'line 13', 'line 14', 'line 15', 'other', 'line 16', 'line 17', 12])
})

const file = (value: Json, rev: string): DiskFile => ({ kind: 'gem', id: 'x:a', layer: 'pack', path: 'p', text: toText(value), value, rev })
const draft = (value: Json | null, base: string | null): Draft => ({ kind: 'gem', id: 'x:a', value, base })
const KEY = fileKey('gem', 'x:a')

test('undo and redo walk through the steps; typing on in one box is one', () => {
  let s = change(EMPTY_SESSION, 'one', { [KEY]: draft({ a: 1 }, null) }, 0)
  s = change(s, 'type', { [KEY]: draft({ a: 12 }, null) }, 1000, 'a')
  s = change(s, 'type', { [KEY]: draft({ a: 123 }, null) }, 1500, 'a')
  s = change(s, 'type', { [KEY]: draft({ a: 1234 }, null) }, 9000, 'a')
  assert.equal(s.past.length, 3)
  s = undo(s)
  assert.deepEqual(s.drafts[KEY].value, { a: 123 })
  s = undo(s)
  assert.deepEqual(s.drafts[KEY].value, { a: 1 })
  s = undo(s)
  assert.deepEqual(s.drafts, {})
  assert.equal(undo(s), s)
  s = redo(redo(s))
  assert.deepEqual(s.drafts[KEY].value, { a: 123 })
  s = change(s, 'other', { [KEY]: undefined }, 20000)
  assert.equal(s.future.length, 0, 'a new step ends the way forward')
})

test('after a save, undo still leads back to the text before it, as a draft against the new file', () => {
  const old = file({ a: 1 }, 'r1')
  let s = change(EMPTY_SESSION, 'edit', { [KEY]: draft({ a: 2 }, 'r1') }, 0)
  assert.deepEqual(changes(s, { [KEY]: old }).map((d) => d.value), [{ a: 2 }])
  const saved = file({ a: 2 }, 'r2')
  s = rebase(s, [{ key: KEY, kind: 'gem', id: 'x:a', before: old, after: saved }])
  assert.deepEqual(s.drafts, {}, 'the disk holds it now')
  s = undo(s)
  assert.deepEqual(s.drafts[KEY], { kind: 'gem', id: 'x:a', value: { a: 1 }, base: 'r2' })
  assert.deepEqual(changes(s, { [KEY]: saved }).length, 1)
  s = redo(s)
  assert.deepEqual(changes(s, { [KEY]: saved }), [])
})

test('after a new file is saved, undo leads to its being taken out again', () => {
  let s = change(EMPTY_SESSION, 'new', { [KEY]: draft({ a: 1 }, null) }, 0)
  const saved = file({ a: 1 }, 'r1')
  s = rebase(s, [{ key: KEY, kind: 'gem', id: 'x:a', before: undefined, after: saved }])
  s = undo(s)
  assert.deepEqual(changes(s, { [KEY]: saved }), [{ kind: 'gem', id: 'x:a', value: null, base: 'r1' }])
})

test('a file that changed on disk is noticed, and drafts outlive the page', () => {
  assert.ok(isStale(draft({}, 'r1'), file({}, 'r2')))
  assert.ok(isStale(draft({}, null), file({}, 'r2')))
  assert.ok(isStale(draft({}, 'r1'), undefined))
  assert.ok(!isStale(draft({}, null), undefined))
  const s = change(EMPTY_SESSION, 'new', { [KEY]: { ...draft({ a: 1 }, null), from: 'a note' } }, 0)
  assert.deepEqual(reviveSession(JSON.stringify({ drafts: s.drafts })).drafts, s.drafts)
  assert.deepEqual(reviveSession('{ broken'), EMPTY_SESSION)
  assert.deepEqual(reviveSession(JSON.stringify({ drafts: { [KEY]: { kind: 'gem' }, other: draft({}, null) } })).drafts, {})
})

test('a choice within a choice shows each of its own forms, and a plain number once', () => {
  const RULE: JsonSchema = { title: 'A rule', allOf: [{ anyOf: [{ type: 'number' }, { type: 'object', required: ['type'], properties: { type: { type: 'string', minLength: 1 } } }] }] }
  const s = new Schemas({ 'a.json': { anyOf: [{ type: 'number' }, RULE] } })
  const at = s.root('a.json')
  const forms = s.shape(at, undefined).forms
  assert.deepEqual(forms.map((f) => f.label), ['a number', 'A rule'])
  assert.deepEqual(starter(s, forms[1].begin), { type: '' }, 'picking the rule begins one')
  assert.equal(s.shape(at, { type: '' }).form, 1)
  assert.equal(s.shape(at, 5).form, 0)
  for (const half of ['', '-', '.', '1e', '1,000']) assert.equal(s.shape(at, half).form, 0, `“${half}” is a number on its way`)
})

test('an empty box is the form that was picked', () => {
  const s = new Schemas({ 'a.json': { anyOf: [{ enum: ['all', 'none'] }, { type: 'integer' }] } })
  assert.equal(s.shape(s.root('a.json'), '').form, 0)
  assert.equal(s.shape(s.root('a.json'), '', 1).form, 1)
  assert.equal(s.shape(s.root('a.json'), 'all', 1).form, 0, 'a value that fits says it itself')
})

test('of two spellings only the other one is shut', () => {
  const s = new Schemas({ 'a.json': { type: 'object', properties: { colour: { type: 'string' }, color: { type: 'string' } }, oneOf: [{ required: ['colour'] }, { required: ['color'] }] } })
  assert.deepEqual(s.shape(s.root('a.json'), { colour: '#fff' }).shut, ['color'])
  assert.deepEqual(s.shape(s.root('a.json'), {}).shut, [])
})

test('a choice takes out the settings it has no place for, shut ones too', () => {
  const s = new Schemas({
    'a.json': {
      type: 'object', additionalProperties: false, required: ['scope'], properties: { scope: { enum: ['spell', 'tag'] }, spell: { type: 'string' }, tag: { type: 'string' } },
      allOf: [
        { if: { properties: { scope: { const: 'spell' } }, required: ['scope'] }, then: { required: ['spell'], not: { required: ['tag'] } } },
        { if: { properties: { scope: { const: 'tag' } }, required: ['scope'] }, then: { required: ['tag'], not: { required: ['spell'] } } },
      ],
    },
  })
  assert.deepEqual(setSwitch(s, s.root('a.json'), { scope: 'tag', tag: 'x' }, 'scope', 'spell'), { value: { scope: 'spell', spell: '' }, dropped: ['tag'] })
})

test('a number is read as it is written, and nothing is made of a comma', () => {
  assert.deepEqual(['7', '-0.1', '.5', '1.', '1e3', ' 4 '].map(readNumber), [7, -0.1, 0.5, 1, 1000, 4])
  assert.deepEqual(['', '-', '1,000', '0,5', '0x10', 'Infinity', '7a'].map(readNumber), ['', '-', '1,000', '0,5', '0x10', 'Infinity', '7a'])
  const s = new Schemas({ 'a.json': { anyOf: [{ type: 'number' }, { type: 'object' }] } })
  assert.match(problems(s, s.root('a.json'), '1,000')[0].text, /without a comma/)
  assert.equal(problems(s, s.root('a.json'), '-')[0].text, 'Not a number yet.')
})

test('no fault goes unsaid', () => {
  const s = new Schemas({ 'a.json': { type: 'object', propertyNames: { not: { anyOf: [{ const: 'type' }, { const: 'id' }] } } } })
  assert.deepEqual(problems(s, s.root('a.json'), { type: 1 }).map((p) => p.text), ["“type” can't be a name here."])
  // A rule nothing here has words for still stands in the way of a save.
  const odd = new Schemas({ 'a.json': { not: { anyOf: [{ properties: { a: { const: 1 } }, required: ['a', 'b', 'c'] }, { minProperties: 1 }] } } })
  assert.equal(problems(odd, odd.root('a.json'), { z: 1 }).length, 1)
})

const PLAIN_FILE = (value: Json, rev = '1', layer = 'pack'): DiskFile => ({ ...file(value, rev), layer })

test('a draft that says what the file says is no draft', () => {
  const mod = { [KEY]: PLAIN_FILE({ a: 1 }, 'm', 'mod') }
  const own = { [KEY]: PLAIN_FILE({ a: 2 }) }
  assert.deepEqual(prune({ [KEY]: draft({ a: 2 }, '1') }, own, mod), {})
  assert.deepEqual(prune({ [KEY]: draft({ a: 1 }, null) }, {}, mod), {}, 'nor one that says what the file under it says')
  const kept = { [KEY]: draft({ a: 1 }, '1') }
  assert.equal(prune(kept, own, mod), kept, 'but over a file of its own it is one')
  assert.deepEqual(prune({ [KEY]: draft(null, null) }, {}, mod), {})
})

test('a broken file stands before the one under it', () => {
  const broken: DiskFile = { kind: 'gem', id: 'x:a', layer: 'pack', path: 'p', text: '{', rev: '1', error: 'no' }
  const mod = { [KEY]: PLAIN_FILE({ a: 1 }, 'm', 'mod') }
  assert.equal(valueNow(KEY, {}, { [KEY]: broken }, mod), undefined)
  assert.deepEqual(valueNow(KEY, {}, {}, mod), { a: 1 })
  assert.deepEqual(valueNow(KEY, { [KEY]: draft(null, '1') }, { [KEY]: broken }, mod), { a: 1 }, 'taken out: the one under it holds again')
})

test('two open pages keep their drafts beside each other', () => {
  const held = new Map<string, string>([['other', 'x']])
  const shelf: Shelf = { get length() { return held.size }, key: (i) => [...held.keys()][i] ?? null, getItem: (k) => held.get(k) ?? null, setItem: (k, v) => void held.set(k, v), removeItem: (k) => void held.delete(k) }
  const b: Draft = { kind: 'gem', id: 'x:b', value: { b: 1 }, base: null }
  const one = { [KEY]: draft({ a: 1 }, null) }
  keepDrafts(shelf, 'p', {}, one)
  keepDrafts(shelf, 'p', {}, { [fileKey('gem', 'x:b')]: b })
  assert.deepEqual(Object.keys(keptDrafts(shelf, 'p').drafts).sort(), ['gem|x:a', 'gem|x:b'])
  keepDrafts(shelf, 'p', one, {})
  assert.deepEqual(keptDrafts(shelf, 'p').drafts, { 'gem|x:b': b })
  held.set('p|gem|x:c', '{ half')
  assert.deepEqual(Object.keys(keptDrafts(shelf, 'p').drafts), ['gem|x:b'], 'what can not be read is left out')
  assert.equal(held.get('other'), 'x')
})

test('after a save the steps forth lead on from the new file, and what was typed meanwhile stays', () => {
  const before = PLAIN_FILE({ a: 1 }, '1')
  let s = change(EMPTY_SESSION, 'two', { [KEY]: draft({ a: 2 }, '1') }, 0)
  s = undo(change(s, 'three', { [KEY]: draft({ a: 3 }, '1') }, 10_000))
  const after = PLAIN_FILE({ a: 2 }, '2')
  const saved = rebase(s, [{ key: KEY, kind: 'gem', id: 'x:a', before, after }])
  assert.deepEqual(saved.drafts, {})
  assert.deepEqual(redo(saved).drafts[KEY], draft({ a: 3 }, '2'))
  const typed = rebase(change(s, 'four', { [KEY]: draft({ a: 4 }, '1') }, 20_000), [{ key: KEY, kind: 'gem', id: 'x:a', before, after }])
  assert.deepEqual(typed.drafts[KEY], draft({ a: 4 }, '2'))
})

test('a name becomes an ID, and an ID that can not name a file is refused', () => {
  assert.equal(idFrom('Fire Bolt', 'faetouched'), 'faetouched:fire_bolt')
  assert.equal(idFrom(' Fée’s  Éclair! ', 'faetouched'), 'faetouched:fees_eclair')
  assert.equal(idFrom('other:thing/part', 'faetouched'), 'other:thing/part')
  assert.equal(idFrom('  ', 'faetouched'), '')
  for (const id of ['a:b', 'a:b/c_d-e.f']) assert.equal(idFault(id), undefined, id)
  for (const id of ['a', 'A:b', 'a:../b', 'a:b/../../c', '..:b', 'a:/b', 'a:b/', 'a:con', 'a:b c', 'a:b:c', 'a:nul.x', 'a:b./c', 'a.:b', 'a:b.']) assert.ok(idFault(id), id)
})

test('a list is searched by ID and by name, the nearest first', () => {
  const list = [{ value: 'minecraft:iron_golem', label: 'Iron Golem' }, { value: 'minecraft:golem_core' }, { value: 'minecraft:cow', label: 'Cow' }]
  assert.deepEqual(search(list, 'golem').map((c) => c.value), ['minecraft:golem_core', 'minecraft:iron_golem'])
  assert.deepEqual(search(list, 'iron gol').map((c) => c.value), ['minecraft:iron_golem'])
  assert.deepEqual(search(list, 'zzz'), [])
  assert.equal(search(list, '').length, 3)
})

test('a name typed whole is the first of the list, whatever else holds it', () => {
  const ids = ['a:oak_log_pile', ...Array.from({ length: 300 }, (_, i) => `b:oak_log_${i}`), 'minecraft:stripped_oak_log', 'minecraft:oak_log']
  const list = ids.map((value) => ({ value }))
  assert.equal(search(list, 'minecraft:oak_log')[0].value, 'minecraft:oak_log')
  assert.equal(search(list, 'Oak_log')[0].value, 'minecraft:oak_log')
  assert.equal(search(list, 'oak log 299')[0].value, 'b:oak_log_299')
  assert.equal(search(list, 'oak')[0].value, 'a:oak_log_pile')
  assert.equal(new Set(search(list, 'oak_log').map((c) => c.value)).size, search(list, 'oak_log').length, 'and it stands there once')
  assert.deepEqual(search(list, 'birch'), [])
})
