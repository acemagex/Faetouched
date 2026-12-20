#!/usr/bin/env node
// Tests for tools/where-said.js, on a small made-up corpus in a temporary folder.
//   node tools/test-where-said.js
'use strict'
const assert = require('node:assert/strict')
const { spawnSync } = require('node:child_process')
const fs = require('node:fs')
const os = require('node:os')
const path = require('node:path')
const tool = require('./where-said.js')

const tmp = fs.mkdtempSync(path.join(os.tmpdir(), 'where-said-'))
const put = (rel, text) => { const p = path.join(tmp, rel); fs.mkdirSync(path.dirname(p), { recursive: true }); fs.writeFileSync(p, text) }
const root = path.join(tmp, 'pack')
const mods = path.join(tmp, 'mods')
put('pack/AGENTS.md', '# Rules\n\nThe pack uses BetterEnd for the End.\n')
put('pack/CLAUDE.md', '﻿# Claude\n\nNothing about the End here.\n')
put('pack/knowledge/mods/betterend.md', '---\ntype: Mod\n---\n\nBetterEnd stays for its worldgen.\nThe End biomes come from BetterEnd and its library.\nab\n')
put('pack/knowledge/systems/worldgen.md', 'The End is vanilla plus one mod.\r\nRun tools/apply-biome-picks.js after changing picks.\r\n')
put('pack/knowledge/log.md', '- 2026-10-29: BetterEnd re-enabled.\n')
put('pack/knowledge/lessons-archive.md', '- BetterEnd crashed once.\n')
put('pack/knowledge/archive/v1-snapshots/old.md', '- BetterEnd legacy snapshot.\n')
put('pack/knowledge/lessons/archive/retired-2026.md', '- BetterEnd retired lesson.\n')
put('pack/.claude/rules/worldgen.md', '# Worldgen\n\n- Never run apply-biome-picks on the injector files.\n')
put('pack/notes.txt', 'BetterEnd in a text file is not searched.\n')
put('mods/CLAUDE.md', '# Mods\n\nBetterEnd is not a plugin.\n')
put('mods/README.md', 'BetterEnd in a README is not searched.\n')

const tests = []
const test = (name, fn) => tests.push([name, fn])
const lines = () => tool.corpus({ root, mods })
const run = (...args) => spawnSync(process.execPath, [path.join(__dirname, 'where-said.js'), '--root', root, '--mods', mods, ...args], { encoding: 'utf8' })

test('corpus: knowledge, rules, AGENTS, CLAUDE and claude-mods files only, trivial lines dropped', () => {
  const files = new Set(lines().map((l) => l.file))
  assert.deepEqual([...files].sort(), ['.claude/rules/worldgen.md', 'AGENTS.md', 'CLAUDE.md', 'claude-mods/CLAUDE.md', 'knowledge/archive/v1-snapshots/old.md', 'knowledge/lessons-archive.md', 'knowledge/lessons/archive/retired-2026.md', 'knowledge/log.md', 'knowledge/mods/betterend.md', 'knowledge/systems/worldgen.md'])
  assert.ok(!lines().some((l) => l.text === 'ab'), 'a line of 3 characters or fewer is dropped')
  assert.ok(lines().some((l) => l.where === 'CLAUDE.md:1' && l.text === '# Claude'), 'a byte-order mark is stripped')
  assert.ok(lines().some((l) => l.where === 'knowledge/systems/worldgen.md:2' && !l.text.endsWith('\r')), 'CRLF lines are numbered and trimmed')
})

test('corpus: a missing claude-mods folder is a note, not an error', () => {
  const notes = []
  const l = tool.corpus({ root, mods: path.join(tmp, 'nowhere'), notes })
  assert.ok(l.length > 0)
  assert.match(notes.join('\n'), /not found, so claude-mods was not searched/)
})

test('search: case-insensitive, history and archive files left out and counted', () => {
  const r = tool.search(lines(), ['betterend'])
  assert.deepEqual(r.hits.map((h) => h.where).sort(), ['AGENTS.md:3', 'claude-mods/CLAUDE.md:3', 'knowledge/mods/betterend.md:5', 'knowledge/mods/betterend.md:6'])
  assert.equal(r.history, 4)
  assert.equal(r.freq.betterend, 8, 'the frequency counts every line, history included')
  const h = tool.search(lines(), ['BetterEnd'], { history: true })
  assert.equal(h.hits.length, 8)
  assert.equal(h.history, 0)
})

test('search: the rarer term ranks first, more terms break ties', () => {
  const r = tool.search(lines(), ['the end', 'library'])
  assert.equal(r.hits[0].where, 'knowledge/mods/betterend.md:6', 'the only line naming the rare term, and both terms')
  assert.deepEqual(r.hits[0].terms, ['the end', 'library'])
  assert.ok(r.hits[0].score > r.hits[1].score)
})

test('search: --all keeps only lines holding every term; phrases match as written', () => {
  const r = tool.search(lines(), ['betterend', 'library'], { all: true })
  assert.deepEqual(r.hits.map((h) => h.where), ['knowledge/mods/betterend.md:6'])
  assert.deepEqual(tool.search(lines(), ['apply-biome-picks']).hits.map((h) => h.where).sort(), ['.claude/rules/worldgen.md:3', 'knowledge/systems/worldgen.md:2'])
  assert.equal(tool.search(lines(), ['biome picks']).hits.length, 0, 'a phrase is not split into words')
})

test('args: short terms, unknown options and a bad --top are refused', () => {
  assert.throws(() => tool.parseArgs(['ab']), /under 3 characters/)
  assert.throws(() => tool.parseArgs(['--frob', 'abc']), /unknown option --frob/)
  assert.throws(() => tool.parseArgs(['--top', '-1', 'abc']), /whole number/)
  assert.throws(() => tool.parseArgs(['--top']), /needs a value/)
  assert.throws(() => tool.parseArgs([]), /at least one term/)
})

test('cli: prints the hits and a summary; exit 0', () => {
  const r = run('BetterEnd')
  assert.equal(r.status, 0, r.stderr)
  assert.match(r.stdout, /knowledge\/mods\/betterend\.md:5 {2}\[1\/1, /)
  assert.match(r.stdout, /4 lines in 3 files; 4 in history files, left as they are/)
})

test('cli: --top cuts the list and says how many more', () => {
  const r = run('--top', '1', 'BetterEnd')
  assert.equal(r.stdout.split('\n').filter((l) => l.includes('  [')).length, 1)
  assert.match(r.stdout, /3 more lines \(--top 0 shows all\)/)
})

test('cli: --expect-none exits 1 on a hit and 0 when the wording is gone (history does not count)', () => {
  assert.equal(run('--expect-none', 'apply-biome-picks').status, 1)
  assert.equal(run('--expect-none', 're-enabled').status, 0, 'only log.md says it, and history is left as it is')
  assert.equal(run('--expect-none', 'nowhere-to-be-found').status, 0)
})

test('cli: --json carries the term counts and the hits', () => {
  const j = JSON.parse(run('--json', 'library').stdout)
  assert.deepEqual(j.terms, { library: 1 })
  assert.equal(j.total, 1)
  assert.equal(j.hits[0].where, 'knowledge/mods/betterend.md:6')
})

test('cli: a usage error exits 2 and says why', () => {
  const r = run('ab')
  assert.equal(r.status, 2)
  assert.match(r.stderr, /under 3 characters/)
})

let failed = 0
for (const [name, fn] of tests) {
  try { fn(); console.log('ok   ' + name) } catch (e) { failed++; console.log('FAIL ' + name + '\n     ' + e.message) }
}
fs.rmSync(tmp, { recursive: true, force: true })
console.log(failed ? failed + ' of ' + tests.length + ' failed' : 'all ' + tests.length + ' passed')
process.exitCode = failed ? 1 : 0
