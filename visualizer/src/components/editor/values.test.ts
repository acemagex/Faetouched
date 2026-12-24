// Places, undo, comparison and text, without a schema.
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { getAt, isUnder, moveItem, renameKey, sameJson, setAt, toPointer, type Json } from './pointer.ts'
import { canRedo, canUndo, change, redo, startHistory, undo } from './history.ts'
import { diffLines, diffValues, foldDiff } from './diff.ts'
import { mixedEndings, parseJsonText, stillBroken, toJsonText, withoutComments } from './json-text.ts'

test('a change leaves the old value and the order of the keys alone', () => {
  const before: Json = { a: 1, b: { c: [1, 2, 3] }, d: 4 }
  const after = setAt(before, ['b', 'c', 1], 9)
  assert.deepEqual(getAt(before, ['b', 'c', 1]), 2)
  assert.equal(JSON.stringify(after), '{"a":1,"b":{"c":[1,9,3]},"d":4}')
  assert.equal(JSON.stringify(setAt(after, ['b', 'c', 0], undefined)), '{"a":1,"b":{"c":[9,3]},"d":4}')
  assert.equal(JSON.stringify(setAt(after, ['b'], undefined)), '{"a":1,"d":4}')
  assert.equal(JSON.stringify(setAt({}, ['x', 'y'], true)), '{"x":{"y":true}}')
  assert.equal(JSON.stringify(setAt({ a: 1, d: 4 }, ['b'], 2, ['a', 'b', 'c', 'd'])), '{"a":1,"b":2,"d":4}')
  assert.equal(JSON.stringify(setAt({ a: 1 }, ['zz'], 2, ['a'])), '{"a":1,"zz":2}')
  assert.equal(JSON.stringify(renameKey({ a: 1, b: 2 }, 'a', 'z')), '{"z":1,"b":2}')
  assert.deepEqual(moveItem([1, 2, 3], 0, 1), [2, 1, 3])
  assert.deepEqual(moveItem([1, 2, 3], 0, -1), [1, 2, 3])
  assert.equal(toPointer(['a/b', 0, 'c~d']), '/a~1b/0/c~0d')
  assert.ok(isUnder(['a', 1, 'b'], ['a', 1]) && !isUnder(['a'], ['a', 1]))
  assert.ok(sameJson({ a: 1, b: 2 }, { b: 2, a: 1 }) && !sameJson([1, 2], [2, 1]))
})

test('undo goes back step by step, and typing in one field is one step', () => {
  let h = startHistory('')
  h = change(h, 'a', 'Name', 'name', 0)
  h = change(h, 'ab', 'Name', 'name', 500)
  h = change(h, 'abc', 'Name', 'name', 5000)
  h = change(h, 'abc!', 'Mark', 'mark', 5100)
  assert.equal(h.past.length, 3)
  h = undo(h)
  assert.deepEqual([h.now, h.future[0]!.what], ['abc', 'Mark'])
  h = undo(h)
  assert.equal(h.now, 'ab')
  h = undo(h)
  assert.deepEqual([h.now, canUndo(h), canRedo(h)], ['', false, true])
  h = redo(redo(h))
  assert.equal(h.now, 'abc')
  h = change(h, 'x', 'Name', 'name', 6000)
  assert.equal(canRedo(h), false)
  assert.equal(undo(startHistory(1)).now, 1)
})

test('the comparison shows the changed lines and folds the rest', () => {
  const a = Array.from({ length: 20 }, (_, i) => `line ${i}`).join('\n') + '\n'
  const b = a.replace('line 10\n', 'line ten\nline ten and a half\n')
  const lines = diffLines(a, b)
  assert.deepEqual(
    lines.filter((l) => l.kind !== 'same').map((l) => `${l.kind} ${l.text}`),
    ['gone line 10', 'new line ten', 'new line ten and a half'],
  )
  assert.equal(lines.at(-1)!.after, 21)
  const folded = foldDiff(lines)
  assert.deepEqual([folded[0], folded.at(-1), folded.length], [null, null, 11])
  assert.deepEqual(diffLines('a\r\nb\r\n', 'a\nb\n').filter((l) => l.kind !== 'same'), [], 'line endings alone are no change')
  assert.equal(diffLines('', 'a\n').length, 1)
})

test('a change is named at its own place', () => {
  assert.deepEqual(diffValues({ a: 1, b: { c: 2, d: 3 }, l: [1, 2] }, { a: 1, b: { c: 5 }, l: [1, 2, 3] }), [
    { path: ['b', 'c'], before: 2, after: 5 },
    { path: ['b', 'd'], before: 3 },
    { path: ['l'], before: [1, 2], after: [1, 2, 3] },
  ])
})

test('a file keeps its own line endings and indent', () => {
  const crlf = '{\r\n    "a": 1\r\n}\r\n'
  assert.equal(toJsonText({ a: 2 }, crlf), '{\r\n    "a": 2\r\n}\r\n')
  assert.equal(toJsonText({ a: 2 }), '{\n  "a": 2\n}\n')
  assert.equal(toJsonText({ a: 2 }, '{\n  "a": 1\n}'), '{\n  "a": 2\n}')
  assert.deepEqual(parseJsonText(String.fromCharCode(0xfeff) + '{"a":1}'), { a: 1 })
  // Of two sorts of line ending the commoner stays, and the comparison can say that the other goes.
  const mostly = '{\n  "a": 1,\r\n  "b": 2\n}\n'
  assert.ok(!toJsonText({ a: 2, b: 2 }, mostly).includes('\r'))
  assert.deepEqual([mostly, crlf, '{\n}\n', '{}'].map(mixedEndings), [true, false, false, false])
})

test('comments go, and what only looks like one in a text stays', () => {
  assert.deepEqual(JSON.parse(withoutComments('{ // one\n "a": "http://x/*y*/", /* two\n */ "b\\"//": 1 }')), { a: 'http://x/*y*/', 'b"//': 1 })
})

test('text that is no JSON yet counts only while the value it was typed over stands', () => {
  const text = { path: ['a', 0, 'when'], text: '{ "type"', over: { type: 'all' }, message: 'no' }
  assert.deepEqual(stillBroken([text], { a: [{ when: { type: 'all' } }] }), [text])
  assert.deepEqual(stillBroken([text], { a: [{ when: { type: 'any' } }] }), [], 'undo put another value there')
  assert.deepEqual(stillBroken([text], { a: [] }), [], 'the entry was taken out')
})
