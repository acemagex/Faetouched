#!/usr/bin/env node
// out-file: how a subagent without a Write tool writes an output file, in parts, safely (B-071).
//
// Analysts, reviewers and researchers have no Write or Edit tool. Writing through PowerShell or a shell
// broke files in B-063: one command holding a whole file failed with ENAMETOOLONG past about 20 KB, a
// here-string dropped its final newline so the next part joined the last line, and parallel appends to one
// file collided about one batch in five. This takes the content on stdin, one part at a time:
//
//   node tools/out-file.js append <file> [--jsonl]   add this part to the end (creates the file)
//   node tools/out-file.js write <file> [--jsonl]    replace the file with this part (the first part)
//   node tools/out-file.js check <file> [--jsonl]    say whether the file is whole: final newline, no BOM,
//                                                     and with --jsonl every line parses (exit 1 if not)
//
// Every part: a byte-order mark is stripped (PowerShell's pipe adds one), CRLF becomes LF, a final newline is
// added if missing, empty parts are refused, and with --jsonl every non-empty line must parse as JSON or
// nothing is written (the bad line numbers are printed). A lock file (<file>.lock) makes parallel writers
// wait their turn; a lock older than 20 s is taken as abandoned. Files tracked by git are refused: this is
// for output files, never pack files.
//
// Bash:        node tools/out-file.js append out/verdicts-03.jsonl --jsonl <<'EOF'
//              {"id":"q001","verdict":"open"}
//              EOF
// PowerShell:  @'
//              {"id":"q001","verdict":"open"}
//              '@ | node tools/out-file.js append out/verdicts-03.jsonl --jsonl
// Keep each part to about 15 records: a long heredoc or command still fails in the shell before this runs.
// Exit: 0 written (or whole), 1 refused (nothing written) or check found problems, 2 usage error.
'use strict'
const fs = require('node:fs')
const path = require('node:path')
const { spawnSync } = require('node:child_process')

const LOCK_WAIT_MS = 30000
const LOCK_STALE_MS = 20000 // under LOCK_WAIT_MS, so a waiter outlasts a crashed writer's lock instead of giving up
const BREAK_STALE_MS = 5000 // breaking takes a read and an unlink; a .break this old was left by a crash

const sleep = (ms) => Atomics.wait(new Int32Array(new SharedArrayBuffer(4)), 0, 0, ms)

/** Normalise one part. Returns { text, lines } or throws with the reason. */
function prepare(raw, { jsonl = false } = {}) {
  let text = raw.replace(/^﻿/, '').replace(/\r\n/g, '\n')
  if (!text.trim()) throw new Error('the part is empty: nothing written (did the pipe or heredoc carry the text?)')
  if (!text.endsWith('\n')) text += '\n'
  const lines = text.slice(0, -1).split('\n')
  if (jsonl) {
    const bad = []
    lines.forEach((l, i) => { if (l.trim()) { try { JSON.parse(l) } catch (e) { bad.push(i + 1) } } })
    if (bad.length) throw new Error('lines that are not JSON: ' + bad.slice(0, 10).join(', ') + (bad.length > 10 ? ' and ' + (bad.length - 10) + ' more' : '') + ' (of ' + lines.length + '): nothing written')
  }
  return { text, lines: lines.length }
}

/** Whole-file check: problems as strings (empty = whole). */
function check(file, { jsonl = false } = {}) {
  if (!fs.existsSync(file)) return ['no such file']
  const t = fs.readFileSync(file, 'utf8')
  const out = []
  if (t.startsWith('﻿')) out.push('starts with a byte-order mark')
  if (t.length && !t.endsWith('\n')) out.push('no final newline (the next append would join its last line)')
  if (/\r\n/.test(t)) out.push('has CRLF line endings')
  if (jsonl) {
    const bad = []
    t.replace(/^﻿/, '').split(/\r?\n/).forEach((l, i) => { if (l.trim()) { try { JSON.parse(l) } catch { bad.push(i + 1) } } })
    if (bad.length) out.push('lines that are not JSON: ' + bad.slice(0, 10).join(', ') + (bad.length > 10 ? ' and ' + (bad.length - 10) + ' more' : ''))
  }
  return out
}

function tracked(file) {
  const r = spawnSync('git', ['-C', path.dirname(file), 'ls-files', '--error-unmatch', '--', path.basename(file)], { stdio: 'ignore' })
  return r.status === 0
}

/**
 * Delete an abandoned lock, but only the one judged stale. Breaking is itself guarded by <lock>.break, which
 * one waiter at a time can create; under it the lock's content is read again and deleted only if it is still
 * exactly what was seen stale (every holder writes a unique token). So a waiter whose stale verdict is out of
 * date (another waiter already broke the lock and a new holder took it) finds different content and leaves
 * it. A .break left by a crash goes stale after BREAK_STALE_MS.
 */
function breakStale(lock, seen) {
  const brk = lock + '.break'
  try { fs.writeFileSync(brk, String(process.pid), { flag: 'wx' }) } catch (e) {
    if (e.code !== 'EEXIST') throw e
    try { if (Date.now() - fs.statSync(brk).mtimeMs > BREAK_STALE_MS) fs.unlinkSync(brk) } catch {}
    return
  }
  try {
    let now = null
    try { now = fs.readFileSync(lock, 'utf8') } catch {}
    if (now !== null && now === seen) fs.unlinkSync(lock)
  } finally { try { fs.unlinkSync(brk) } catch {} }
}

/** Run fn while holding <file>.lock. */
function withLock(file, fn) {
  const lock = file + '.lock'
  const mine = process.pid + ' ' + new Date().toISOString() + ' ' + Math.random().toString(36).slice(2) + '\n'
  const start = Date.now()
  for (;;) {
    try {
      fs.writeFileSync(lock, mine, { flag: 'wx' })
      break
    } catch (e) {
      if (e.code !== 'EEXIST') throw e
      let age = 0, seen = null
      // Content first, then age: a lock replaced in between shows a young age, so it is never judged stale.
      try { seen = fs.readFileSync(lock, 'utf8'); age = Date.now() - fs.statSync(lock).mtimeMs } catch { continue } // released meanwhile
      if (age > LOCK_STALE_MS) { breakStale(lock, seen); continue }
      if (Date.now() - start > LOCK_WAIT_MS) throw new Error('waited ' + LOCK_WAIT_MS / 1000 + ' s for ' + lock + ': nothing written (another writer is stuck; delete the lock only if no writer runs)')
      sleep(25 + Math.floor(Math.random() * 50))
    }
  }
  try { return fn() } finally {
    // Release only our own lock: one taken over after we were judged stale belongs to its new holder.
    try { if (fs.readFileSync(lock, 'utf8') === mine) fs.unlinkSync(lock) } catch {}
  }
}

/** Append or replace. Returns the file's line count afterwards. */
function put(file, raw, { mode, jsonl = false }) {
  const { text, lines } = prepare(raw, { jsonl })
  if (fs.existsSync(file) && fs.statSync(file).isDirectory()) throw new Error(file + ' is a folder')
  if (tracked(file)) throw new Error(file + ' is tracked by git: out-file writes output files only, never pack files')
  fs.mkdirSync(path.dirname(file), { recursive: true })
  return withLock(file, () => {
    if (mode === 'append' && fs.existsSync(file)) {
      const old = fs.readFileSync(file, 'utf8')
      if (old.length && !old.endsWith('\n')) fs.appendFileSync(file, '\n') // a file another tool left unterminated
    }
    if (mode === 'write') fs.writeFileSync(file, text)
    else fs.appendFileSync(file, text)
    const total = fs.readFileSync(file, 'utf8').split('\n').length - 1
    return { added: lines, total }
  })
}

function main(argv) {
  const [cmd, file, ...rest] = argv
  const jsonl = rest.includes('--jsonl')
  const unknown = rest.filter((a) => a !== '--jsonl')
  if (!['append', 'write', 'check'].includes(cmd) || !file || unknown.length) {
    console.error('out-file: usage: node tools/out-file.js append|write|check <file> [--jsonl] (content on stdin; details at the top of tools/out-file.js)')
    return 2
  }
  const abs = path.resolve(file)
  if (cmd === 'check') {
    const p = check(abs, { jsonl })
    if (p.length) { console.log('out-file: ' + file + ': ' + p.join('; ')); return 1 }
    console.log('out-file: ' + file + ' is whole (' + (fs.readFileSync(abs, 'utf8').split('\n').length - 1) + ' lines)')
    return 0
  }
  if (process.stdin.isTTY) { console.error('out-file: pipe the content in (a heredoc in Bash, a here-string piped in PowerShell): nothing written'); return 1 }
  let raw
  try { raw = fs.readFileSync(0, 'utf8') } catch (e) { console.error('out-file: could not read stdin (' + e.code + '): nothing written'); return 1 }
  try {
    const r = put(abs, raw, { mode: cmd, jsonl })
    console.log('out-file: ' + (cmd === 'write' ? 'wrote ' : 'appended ') + r.added + ' lines to ' + file + ' (now ' + r.total + ' lines)')
    return 0
  } catch (e) { console.error('out-file: ' + e.message); return 1 }
}

module.exports = { prepare, check, put, withLock, breakStale, main }
if (require.main === module) process.exitCode = main(process.argv.slice(2))
