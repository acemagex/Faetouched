#!/usr/bin/env node
// Tests for tools/open-items.js, on a made-up git repository and made-up digests in a temporary folder.
//   node tools/test-open-items.js
'use strict'
const assert = require('node:assert/strict')
const { spawnSync, execFileSync } = require('node:child_process')
const fs = require('node:fs')
const os = require('node:os')
const path = require('node:path')
const tool = require('./open-items.js')

const tmp = fs.mkdtempSync(path.join(os.tmpdir(), 'open-items-'))
const root = path.join(tmp, 'pack')
const digests = path.join(tmp, 'digests')
const put = (abs, text) => { fs.mkdirSync(path.dirname(abs), { recursive: true }); fs.writeFileSync(abs, text) }
const git = (...a) => execFileSync('git', ['-C', root, ...a], { encoding: 'utf8', env: { ...process.env, GIT_AUTHOR_DATE: '2026-11-10T12:00:00Z', GIT_COMMITTER_DATE: '2026-11-10T12:00:00Z' } })

put(path.join(root, 'knowledge/backlog.md'), '# Backlog\n\n- [ ] B-010 Steam vents (open)\n- [~] B-011 Wards - owner: x\n- [x] B-009 Done thing\n')
put(path.join(root, 'knowledge/now.md'), '---\ntype: Status\n---\n\n# In progress\n\n- **Gases** work in game.\n1. Next step\nplain prose line\n')
put(path.join(root, 'knowledge/mods/c2me.md'), '---\ntype: Mod\n---\n\n# Open questions\n\n- Is asyncSerialization behind the network protocol error disconnects?\n\n# Notes\n\nThe glimmer_lamp is not yet tested in game. Another sentence without it.\n- An ordinary bullet.\n')
put(path.join(root, 'knowledge/log.md'), '- 2026-11-01: something untested was logged.\n')
put(path.join(root, 'knowledge/lessons.md'), '- A lesson whose cause is unconfirmed.\n')
put(path.join(root, 'knowledge/archive/old-spec.md'), '# Open questions\n\n- Archived question that is not yet tested in game.\n')
git('init', '-q'); git('add', '.'); git('-c', 'user.name=t', '-c', 'user.email=t@example.invalid', 'commit', '-q', '-m', 'seed')
fs.appendFileSync(path.join(root, 'knowledge/mods/c2me.md'), '- Uncommitted open question about render distance?\n')

put(path.join(digests, 'P/2026-11-05-aaaa.md'), '# Session a\n\n## Conversation\n\n**Author** 2026-11-05 10:00\n\n> The network protocol error came back with asyncSerialization on.\n\n**Claude** 2026-11-05 10:01\n\nnoted\n')
put(path.join(digests, 'P/2026-11-20-bbbb.md'), '# Session b\n\n## Conversation\n\n**Author** 2026-11-20 09:00\n\n> Raised render distance: network protocol error again, asyncSerialization was off this time.\n\n**Claude** 2026-11-20 09:05\n\nThe network protocol error is not from asyncSerialization.\n\n- **Subagent report** 2026-11-20 09:06: network protocol error asyncSerialization\n\n**Author** 2026-11-20 09:10\n\n> The glimmer_lamp works in game now.\n')
put(path.join(digests, 'P/2026-11-21-cccc.md'), '# Session c (a fork)\n\n## Conversation\n\n**Author** 2026-11-21 09:00\n\n> Raised render distance: network protocol error again, asyncSerialization was off this time.\n')
// Filler, so the shared words are rare among all messages (rare = in at most 2% of them).
for (let i = 0; i < 120; i++) put(path.join(digests, 'F/2026-11-01-f' + i + '.md'), '**Author** 2026-11-01 08:00\n\n> please carry on with the next thing number ' + i + '\n')

const tests = []
const test = (name, fn) => tests.push([name, fn])
const items = () => tool.collect({ root, mods: null })
const find = (where) => items().find((i) => i.where === where)

test('collect: open backlog lines only, done ones left out', () => {
  assert.deepEqual(items().filter((i) => i.kind === 'backlog').map((i) => i.where), ['knowledge/backlog.md:3', 'knowledge/backlog.md:4'])
})

test('collect: now.md list lines after the frontmatter, prose skipped', () => {
  assert.deepEqual(items().filter((i) => i.kind === 'now').map((i) => i.where), ['knowledge/now.md:7', 'knowledge/now.md:8'])
})

test('collect: open-question bullets, and only the marked sentence of a marker line', () => {
  assert.equal(find('knowledge/mods/c2me.md:7').kind, 'open-question')
  const m = find('knowledge/mods/c2me.md:11')
  assert.equal(m.kind, 'marker')
  assert.equal(m.text, 'The glimmer_lamp is not yet tested in game.')
  assert.equal(find('knowledge/mods/c2me.md:12'), undefined, 'a bullet outside an open-questions section with no marker')
})

test('collect: history files, lessons.md and knowledge/archive/ are skipped', () => {
  assert.ok(!items().some((i) => /knowledge\/(log|lessons)\.md/.test(i.where)))
  assert.ok(!items().some((i) => i.where.startsWith('knowledge/archive/')))
})

test('parseGithubIssues: extracts open issues and ignores invalid JSON', () => {
  const parsed = tool.parseGithubIssues(JSON.stringify([
    { number: 42, title: 'Fix gas vent leak', createdAt: '2026-12-18T14:00:00Z' },
    { number: 43, title: '  Split monolith spec  ', createdAt: '2026-12-19T08:30:00Z' },
    { bad: true },
  ]))
  assert.deepEqual(parsed, [
    { where: 'github:#42', kind: 'backlog', date: '2026-12-18', text: '#42 Fix gas vent leak' },
    { where: 'github:#43', kind: 'backlog', date: '2026-12-19', text: '#43 Split monolith spec' },
  ])
  assert.deepEqual(tool.parseGithubIssues('not json'), [])
  assert.deepEqual(tool.parseGithubIssues(''), [])
})

test('collect: dates come from git blame, uncommitted lines are today', () => {
  assert.equal(find('knowledge/mods/c2me.md:7').date, '2026-11-10')
  assert.equal(find('knowledge/mods/c2me.md:13').date, new Date().toISOString().slice(0, 10))
})

test('authorMessages: only Author turns, quote marks stripped, ended by the next heading or report', () => {
  const m = tool.authorMessages(digests).filter((x) => !x.where.startsWith('F/'))
  assert.deepEqual(m.map((x) => x.where).sort(), ['P/2026-11-05-aaaa.md:5', 'P/2026-11-20-bbbb.md:15', 'P/2026-11-20-bbbb.md:5', 'P/2026-11-21-cccc.md:5'])
  const b = m.find((x) => x.where === 'P/2026-11-20-bbbb.md:5')
  assert.equal(b.date, '2026-11-20')
  assert.ok(b.text.startsWith('Raised render distance') && !b.text.includes('not from'), 'stops at the Claude turn')
})

test('words: identifiers kept whole, short words, numbers and stop words dropped', () => {
  const w = tool.words('The glimmer_lamp, B-063 and faetouched:steam work with 1.21.1 in game.')
  assert.ok(w.has('glimmer_lamp') && w.has('b-063') && w.has('faetouched:steam'))
  assert.ok(!w.has('the') && !w.has('with') && !w.has('1.21.1'))
})

test('match: only messages after the item and after --since; forks counted once', () => {
  const r = tool.match(items(), tool.authorMessages(digests), { since: '2026-11-15' })
  const q = r.matched.find((x) => x.where === 'knowledge/mods/c2me.md:7')
  assert.ok(q, 'the open question has later evidence')
  assert.deepEqual(q.evidence.map((e) => e.where), ['P/2026-11-20-bbbb.md:5'], 'the 11-05 message predates the item; the fork copy is a duplicate')
  assert.ok(q.evidence[0].shared.includes('asyncserialization'))
  assert.equal(r.newest, '2026-11-21')
})

test('match: one identifier plus one rare word is enough; a single shared word is not', () => {
  const r = tool.match(items(), tool.authorMessages(digests), { since: '2026-11-15' })
  assert.ok(r.matched.some((x) => x.where === 'knowledge/mods/c2me.md:11'), 'glimmer_lamp + tested')
  assert.ok(!r.matched.some((x) => x.where === 'knowledge/backlog.md:3'), 'nothing said about steam vents')
})

test('match: --since after every message finds nothing', () => {
  const r = tool.match(items(), tool.authorMessages(digests), { since: '2026-12-01' })
  assert.equal(r.matched.length, 0)
  assert.equal(r.read, 0)
})

test('cli: a trial match (--out) leaves mark alone; a real match and mark move the start', () => {
  const run = (...a) => spawnSync(process.execPath, [path.join(__dirname, 'open-items.js'), ...a, '--root', root, '--digests', digests], { encoding: 'utf8' })
  const out = path.join(tmp, 'out.jsonl')
  const r = run('match', '--since', '2026-11-15', '--out', out)
  assert.equal(r.status, 0, r.stderr)
  assert.match(r.stdout, /items with later messages/)
  assert.ok(fs.readFileSync(out, 'utf8').includes('c2me.md:7'))
  assert.ok(fs.existsSync(path.join(tmp, 'out.last-match.json')), 'the trial keeps its record beside its output')
  assert.equal(run('mark').status, 1, 'nothing to mark after a trial only')
  const real = run('match', '--since', '2026-11-15')
  assert.equal(real.status, 0, real.stderr)
  assert.ok(fs.readdirSync(path.join(root, 'reference/sessions/open-items')).some((f) => /^match-\d{4}-\d{2}-\d{2}\.jsonl$/.test(f)))
  const m = run('mark')
  assert.equal(m.status, 0, m.stderr)
  const state = JSON.parse(fs.readFileSync(path.join(root, 'reference/sessions/open-items/state.json'), 'utf8'))
  assert.equal(state.since, '2026-11-21')
  assert.equal(run('frob').status, 2)
})

let failed = 0
for (const [name, fn] of tests) {
  try { fn(); console.log('ok   ' + name) } catch (e) { failed++; console.log('FAIL ' + name + '\n     ' + e.message) }
}
fs.rmSync(tmp, { recursive: true, force: true })
console.log(failed ? failed + ' of ' + tests.length + ' failed' : 'all ' + tests.length + ' passed')
process.exitCode = failed ? 1 : 0
