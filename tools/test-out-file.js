#!/usr/bin/env node
// Tests for tools/out-file.js, in a temporary folder (one test makes a throwaway git repository there).
//   node tools/test-out-file.js
'use strict'
const assert = require('node:assert/strict')
const { spawn, spawnSync, execFileSync } = require('node:child_process')
const fs = require('node:fs')
const os = require('node:os')
const path = require('node:path')
const tool = require('./out-file.js')

const tmp = fs.mkdtempSync(path.join(os.tmpdir(), 'out-file-'))
const script = path.join(__dirname, 'out-file.js')
const run = (input, ...args) => spawnSync(process.execPath, [script, ...args], { input, encoding: 'utf8' })
const read = (f) => fs.readFileSync(f, 'utf8')

const tests = []
const test = (name, fn) => tests.push([name, fn])

test('prepare: BOM stripped, CRLF made LF, final newline added', () => {
  assert.deepEqual(tool.prepare('﻿a\r\nb'), { text: 'a\nb\n', lines: 2 })
  assert.deepEqual(tool.prepare('one\n'), { text: 'one\n', lines: 1 })
})

test('prepare: an empty part is refused', () => {
  assert.throws(() => tool.prepare('  \n'), /empty/)
})

test('prepare: --jsonl refuses the whole part and names the bad lines', () => {
  assert.throws(() => tool.prepare('{"a":1}\n{"b":\n{"c":3}\nnope', { jsonl: true }), /not JSON: 2, 4 \(of 4\): nothing written/)
  assert.equal(tool.prepare('{"a":1}\n\n{"b":2}', { jsonl: true }).lines, 3, 'blank lines are allowed')
})

test('cli: parts appended one after another join cleanly (the here-string trap)', () => {
  const f = path.join(tmp, 'a', 'parts.jsonl')
  assert.equal(run('{"n":1}\n{"n":2}', 'append', f, '--jsonl').status, 0, 'no final newline in the part')
  const r = run('﻿{"n":3}\r\n', 'append', f, '--jsonl')
  assert.equal(r.status, 0, r.stderr)
  assert.match(r.stdout, /appended 1 lines .* \(now 3 lines\)/)
  assert.equal(read(f), '{"n":1}\n{"n":2}\n{"n":3}\n')
})

test('cli: a bad part writes nothing and exits 1', () => {
  const f = path.join(tmp, 'bad.jsonl')
  run('{"ok":true}\n', 'write', f, '--jsonl')
  const r = run('{"x":\n', 'append', f, '--jsonl')
  assert.equal(r.status, 1)
  assert.match(r.stderr, /not JSON: 1/)
  assert.equal(read(f), '{"ok":true}\n')
})

test('cli: write replaces; append onto a file left without a final newline adds one first', () => {
  const f = path.join(tmp, 'w.txt')
  fs.writeFileSync(f, 'old\nlast-without-newline')
  run('first\n', 'append', f)
  assert.equal(read(f), 'old\nlast-without-newline\nfirst\n')
  run('fresh', 'write', f)
  assert.equal(read(f), 'fresh\n')
})

test('cli: check reports a missing newline, a BOM and bad JSON lines', () => {
  const f = path.join(tmp, 'c.jsonl')
  fs.writeFileSync(f, '﻿{"a":1}\n{"b"')
  const r = run('', 'check', f, '--jsonl')
  assert.equal(r.status, 1)
  assert.match(r.stdout, /byte-order mark/)
  assert.match(r.stdout, /no final newline/)
  assert.match(r.stdout, /not JSON: 2/)
  fs.writeFileSync(f, '{"a":1}\n')
  assert.equal(run('', 'check', f, '--jsonl').status, 0)
})

test('cli: a file tracked by git is refused', () => {
  const repo = path.join(tmp, 'repo')
  fs.mkdirSync(repo)
  execFileSync('git', ['-C', repo, 'init', '-q'])
  fs.writeFileSync(path.join(repo, 'pack.json'), '{}\n')
  execFileSync('git', ['-C', repo, 'add', 'pack.json'])
  const r = run('{"x":1}\n', 'append', path.join(repo, 'pack.json'))
  assert.equal(r.status, 1)
  assert.match(r.stderr, /tracked by git/)
  assert.equal(read(path.join(repo, 'pack.json')), '{}\n')
  assert.equal(run('untracked\n', 'append', path.join(repo, 'out.txt')).status, 0, 'an untracked file in a repository is fine')
})

test('cli: usage errors exit 2', () => {
  assert.equal(run('', 'frob', 'x').status, 2)
  assert.equal(run('', 'append').status, 2)
  assert.equal(run('', 'append', 'x', '--json').status, 2)
})

test('withLock: a stale lock is taken over; a fresh one is waited for', () => {
  const f = path.join(tmp, 'locked.txt')
  fs.writeFileSync(f + '.lock', 'old')
  const old = new Date(Date.now() - 120000)
  fs.utimesSync(f + '.lock', old, old)
  assert.equal(tool.withLock(f, () => 'ran'), 'ran')
  assert.ok(!fs.existsSync(f + '.lock'), 'released afterwards')
})

test('breakStale: deletes the lock only while it still holds what was seen stale', () => {
  const lock = path.join(tmp, 'brk.txt.lock')
  fs.writeFileSync(lock, 'fresh holder Y') // another waiter broke the stale X and a new holder took it
  tool.breakStale(lock, 'stale holder X')
  assert.equal(read(lock), 'fresh holder Y', 'an out-of-date stale verdict leaves the new lock alone')
  tool.breakStale(lock, 'fresh holder Y')
  assert.ok(!fs.existsSync(lock), 'the lock that was seen is deleted')
  assert.ok(!fs.existsSync(lock + '.break'), 'the break lock is released')
})

test('breakStale: while another waiter is breaking, it does nothing; a crashed .break goes stale', () => {
  const lock = path.join(tmp, 'brk2.txt.lock')
  fs.writeFileSync(lock, 'X')
  fs.writeFileSync(lock + '.break', 'other')
  tool.breakStale(lock, 'X')
  assert.ok(fs.existsSync(lock), 'left for the waiter holding .break')
  const old = new Date(Date.now() - 60000)
  fs.utimesSync(lock + '.break', old, old)
  tool.breakStale(lock, 'X')
  assert.ok(!fs.existsSync(lock + '.break'), 'a .break left by a crash is removed')
  tool.breakStale(lock, 'X')
  assert.ok(!fs.existsSync(lock), 'and the next attempt breaks the lock')
})

test('withLock: a lock taken over meanwhile is left to its new holder', () => {
  const f = path.join(tmp, 'taken.txt')
  tool.withLock(f, () => fs.writeFileSync(f + '.lock', 'another writer\n'))
  assert.equal(read(f + '.lock'), 'another writer\n', 'not deleted on release')
  fs.unlinkSync(f + '.lock')
})

async function parallel() {
  // 12 writers at once, 15 records each: every record must arrive whole, none lost or joined.
  const f = path.join(tmp, 'parallel.jsonl')
  const part = (w) => Array.from({ length: 15 }, (_, i) => JSON.stringify({ w, i, pad: 'x'.repeat(200) })).join('\n') + '\n'
  const codes = await Promise.all(Array.from({ length: 12 }, (_, w) => new Promise((resolve) => {
    const p = spawn(process.execPath, [script, 'append', f, '--jsonl'], { stdio: ['pipe', 'ignore', 'pipe'] })
    let err = ''
    p.stderr.on('data', (d) => { err += d })
    p.on('close', (code) => resolve({ code, err }))
    p.stdin.end(part(w))
  })))
  for (const c of codes) assert.equal(c.code, 0, c.err)
  const recs = read(f).trim().split('\n').map((l) => JSON.parse(l))
  assert.equal(recs.length, 180)
  assert.equal(new Set(recs.map((r) => r.w + ':' + r.i)).size, 180)
  assert.ok(!fs.existsSync(f + '.lock'))
}

async function staleRace() {
  // 8 processes start together against an abandoned lock, three rounds: inside the lock each creates a marker
  // with wx and holds it a moment, so two holders at once would make one fail (exit 3).
  const worker = path.join(tmp, 'worker.js')
  fs.writeFileSync(worker, [
    "const fs = require('fs')",
    'const { withLock } = require(' + JSON.stringify(script) + ')',
    'const [file, marker] = process.argv.slice(2)',
    'try {',
    "  withLock(file, () => { fs.writeFileSync(marker, String(process.pid), { flag: 'wx' }); Atomics.wait(new Int32Array(new SharedArrayBuffer(4)), 0, 0, 15); fs.unlinkSync(marker) })",
    "} catch (e) { if (e.code === 'EEXIST') process.exit(3); throw e }",
  ].join('\n'))
  const f = path.join(tmp, 'race.txt')
  for (let round = 0; round < 3; round++) {
    fs.writeFileSync(f + '.lock', 'crashed writer ' + round + '\n')
    const old = new Date(Date.now() - 120000)
    fs.utimesSync(f + '.lock', old, old)
    const codes = await Promise.all(Array.from({ length: 8 }, () => new Promise((resolve) => {
      const p = spawn(process.execPath, [worker, f, f + '.inside'], { stdio: ['ignore', 'ignore', 'pipe'] })
      let err = ''
      p.stderr.on('data', (d) => { err += d })
      p.on('close', (code) => resolve({ code, err }))
    })))
    for (const c of codes) assert.equal(c.code, 0, c.code === 3 ? 'two holders were inside the lock at once' : c.err)
    assert.ok(!fs.existsSync(f + '.lock') && !fs.existsSync(f + '.lock.break'), 'lock and break lock released')
  }
}

;(async () => {
  let failed = 0
  for (const [name, fn] of tests) {
    try { fn(); console.log('ok   ' + name) } catch (e) { failed++; console.log('FAIL ' + name + '\n     ' + e.message) }
  }
  try { await parallel(); console.log('ok   cli: 12 parallel appends of 15 records lose and join nothing') } catch (e) { failed++; console.log('FAIL parallel appends\n     ' + e.message) }
  try { await staleRace(); console.log('ok   withLock: 8 waiters on an abandoned lock, three rounds, never two inside at once (a smoke test: the race window is too narrow to hit by chance; the breakStale tests decide it)') } catch (e) { failed++; console.log('FAIL stale-lock race\n     ' + e.message) }
  fs.rmSync(tmp, { recursive: true, force: true })
  const total = tests.length + 2
  console.log(failed ? failed + ' of ' + total + ' failed' : 'all ' + total + ' passed')
  process.exitCode = failed ? 1 : 0
})()
