#!/usr/bin/env node
// open-items: pending lines in the knowledge base ("not yet tested in game", open questions, waits on the
// author) and what the author said about them later, so lines don't outlive the answer (B-068, from the
// B-063 audit: 194 pending items were answered or partly answered in later sessions and never updated).
//
//   node tools/open-items.js list [--kind k,k] [--older-than DAYS] [--no-github] [--json]
//       Every pending item with its file:line, kind and date (git blame of the line; uncommitted = today).
//   node tools/open-items.js match [--since YYYY-MM-DD] [--out FILE] [--per-item N] [--no-github]
//       Matches the items against the author's messages in the session digests (tools/session-digest.js)
//       dated after both the item's own date and --since (default: the last `mark`, else 7 days ago).
//       Writes the items that have such messages to FILE (default reference/sessions/open-items/match-<date>.jsonl)
//       for a model to judge, and prints counts. No model is called here. With --out the run is a trial:
//       its record goes beside FILE, so a later `mark` ignores it.
//   node tools/open-items.js mark
//       Records the newest message date the last `match` read, so the next one starts there.
//   Options: --root DIR (the checkout; default the one holding this script), --mods DIR (claude-mods,
//   default D:/Programming/claude-mods), --digests DIR (default reference/sessions/digests of the main checkout).
//
// Items: open backlog items (from GitHub Issues when `.claude/knowledge.json` configures `githubBacklog.repo`,
// plus legacy `knowledge/backlog.md` lines when present), open reserve lines, every now.md list line, bullets
// under "Open questions" or "Questions for the author", and other lines with a pending marker (MARK below);
// `knowledge/archive/`, history files, lessons.md and ideas.md are skipped. A message matches an item when they share three rare words, or two
// of which one is an identifier (a word with _ : / . or a B-/R- number); rare = in at most RARE_SHARE of
// all the author's messages (old ones too). Messages repeated word for word (a fork copies its parent's) count once.
// The full B-063 audit's claim-based version stays in reference/sessions/open-collect.js (git-ignored).
'use strict'
const fs = require('node:fs')
const path = require('node:path')
const { execFileSync } = require('node:child_process')

const DEFAULT_MODS = 'D:/Programming/claude-mods'
const MARK = /\b(untested|not yet (seen|tested|checked|run|confirmed|verified)|not (seen|tested|checked|run) (in game|live)|unconfirmed|unverified|waits? (on|for) the author|open question|to check in game|still to (run|check|test)|not confirmed|needs? (a|an) (test|check)|awaiting)\b/i
const SKIP = /(?:^|\/)knowledge\/(?:archive\/|lessons\/|(?:log|lessons-archive|reserve-archive|ideas|lessons)\.md$)/
const RARE_SHARE = 0.02
const STOP = new Set('about after again also because been before being both could does done each from have here into just more most much must never only other over same should since some such than that their them then there these they this those through under until very want were what when where which while will with would your'.split(' '))
const today = () => new Date().toISOString().slice(0, 10)

function walk(dir, out) {
  if (!fs.existsSync(dir)) return out
  for (const e of fs.readdirSync(dir, { withFileTypes: true })) {
    const p = path.join(dir, e.name)
    if (e.isDirectory()) walk(p, out)
    else if (e.name.endsWith('.md')) out.push(p)
  }
  return out
}

/** Line number -> YYYY-MM-DD from git blame; uncommitted lines get today. Empty map outside git. */
function blameDates(gitDir, rel) {
  const dates = new Map()
  let out
  try { out = execFileSync('git', ['-C', gitDir, 'blame', '--line-porcelain', '--', rel], { encoding: 'utf8', maxBuffer: 64 << 20, stdio: ['ignore', 'pipe', 'ignore'] }) } catch { return dates }
  let line = 0, time = 0, uncommitted = false
  for (const l of out.split('\n')) {
    const h = l.match(/^([0-9a-f]{40}) \d+ (\d+)/)
    if (h) { line = Number(h[2]); uncommitted = /^0{40}$/.test(h[1]); continue }
    if (l.startsWith('author-time ')) time = Number(l.slice(12))
    if (l.startsWith('\t')) dates.set(line, uncommitted ? today() : new Date(time * 1000).toISOString().slice(0, 10))
  }
  return dates
}

const sentences = (t) => t.match(/[^.!?]+(?:[.!?]+(?=\s|$)|$)/g) || [t]

/** Parse `gh issue list --json number,title,createdAt` output into open-item records. */
function parseGithubIssues(jsonText) {
  if (!jsonText || !String(jsonText).trim()) return []
  let arr
  try { arr = JSON.parse(jsonText) } catch { return [] }
  if (!Array.isArray(arr)) return []
  const out = []
  for (const iss of arr) {
    if (!iss || typeof iss.number !== 'number' || typeof iss.title !== 'string') continue
    const date = typeof iss.createdAt === 'string' && /^\d{4}-\d{2}-\d{2}/.test(iss.createdAt) ? iss.createdAt.slice(0, 10) : today()
    out.push({ where: 'github:#' + iss.number, kind: 'backlog', date, text: '#' + iss.number + ' ' + iss.title.trim() })
  }
  return out
}

/** Read open GitHub Issues when `.claude/knowledge.json` configures `githubBacklog.repo`. Fails silently if `gh` is unavailable. */
function githubBacklogItems(root) {
  const cfgPath = path.join(root, '.claude', 'knowledge.json')
  if (!fs.existsSync(cfgPath)) return []
  let repo = ''
  try {
    const cfg = JSON.parse(fs.readFileSync(cfgPath, 'utf8'))
    repo = (cfg.githubBacklog && cfg.githubBacklog.repo) || (cfg.backlog && cfg.backlog.github) || ''
  } catch { return [] }
  if (!repo || typeof repo !== 'string') return []
  try {
    const out = execFileSync('gh', ['issue', 'list', '--repo', repo, '--state', 'open', '--limit', '200', '--json', 'number,title,createdAt'], {
      encoding: 'utf8',
      timeout: 8000,
      maxBuffer: 8 << 20,
      stdio: ['ignore', 'pipe', 'ignore'],
    })
    return parseGithubIssues(out)
  } catch { return [] }
}

/** The pending items: { where, kind, date, text }. */
function collect({ root, mods, github = true }) {
  const files = walk(path.join(root, 'knowledge'), []).map((f) => ({ abs: f, rel: path.relative(root, f).split(path.sep).join('/'), gitDir: root, label: null }))
  if (mods && fs.existsSync(mods)) for (const f of ['CLAUDE.md', 'ARCHITECTURE.md']) if (fs.existsSync(path.join(mods, f))) files.push({ abs: path.join(mods, f), rel: f, gitDir: mods, label: 'claude-mods/' + f })
  const items = []
  const add = (where, kind, text, date) => items.push({ where, kind, date, text: text.length > 900 ? text.slice(0, 900) + '…' : text })
  for (const f of files) {
    if (!f.label && SKIP.test(f.rel)) continue
    const name = f.label || f.rel
    const lines = fs.readFileSync(f.abs, 'utf8').replace(/^\uFEFF/, '').split(/\r?\n/)
    const dates = blameDates(f.gitDir, f.rel)
    let inFront = lines[0] === '---', openSection = false
    lines.forEach((t, i) => {
      if (inFront) { if (i > 0 && t === '---') inFront = false; return }
      const h = t.match(/^#{1,4}\s+(.*)$/)
      if (h) { openSection = /open questions|questions for the author/i.test(h[1]); return }
      if (!t.trim()) return
      const n = i + 1, where = name + ':' + n, date = dates.get(n) || today()
      if (f.rel === 'knowledge/backlog.md') { if (/^- \[[ ~]\] B-\d+/.test(t)) add(where, 'backlog', t.trim(), date); return }
      if (f.rel === 'knowledge/reserve.md') { if (/^- \[[ ~]\] R-\d+/.test(t)) add(where, 'reserve', t.trim(), date); return }
      if (f.rel === 'knowledge/now.md') { if (/^(- |\d+\. )/.test(t)) add(where, 'now', t.trim(), date); return }
      if (openSection && /^\s*(- |\d+\. )/.test(t)) { add(where, 'open-question', t.trim(), date); return }
      if (MARK.test(t)) add(where, 'marker', sentences(t).filter((s) => MARK.test(s)).join(' ').trim() || t.trim(), date)
    })
  }
  if (github) for (const it of githubBacklogItems(root)) add(it.where, it.kind, it.text, it.date)
  return items
}

/** The author's messages in the digests: { where, date, text }. */
function authorMessages(digestsDir) {
  const msgs = []
  for (const f of walk(digestsDir, [])) {
    const rel = path.relative(digestsDir, f).split(path.sep).join('/')
    const lines = fs.readFileSync(f, 'utf8').split(/\r?\n/)
    let cur = null
    const flush = () => { if (cur && cur.text.trim()) msgs.push({ ...cur, text: cur.text.trim() }); cur = null }
    lines.forEach((t, i) => {
      const h = t.match(/^\*\*([A-Za-z ]+)\*\* (\d{4}-\d{2}-\d{2})/)
      if (h || /^## /.test(t) || /^- \*\*/.test(t)) {
        flush()
        if (h && h[1] === 'Author') cur = { where: rel + ':' + (i + 1), date: h[2], text: '' }
        return
      }
      if (cur) cur.text += t.replace(/^> ?/, '') + '\n'
    })
    flush()
  }
  return msgs
}

const IDENT = /[_:/.]|^[br]-\d+$/
/** Distinct words worth matching: 4+ letters (or an identifier), not a stop word. */
function words(text) {
  const out = new Set()
  for (const raw of text.toLowerCase().match(/[a-z0-9][a-z0-9_:/.-]*[a-z0-9]/g) || []) {
    const w = raw.replace(/[.:/]+$/, '')
    if (STOP.has(w) || /^\d+([.:-]\d+)*$/.test(w)) continue
    if (w.length >= 4 || IDENT.test(w)) out.add(w)
  }
  return out
}

/** Items with later author messages that share rare words. Returns [{ ...item, evidence: [...] }]. */
function match(items, msgs, { since = '0000-00-00', perItem = 3 } = {}) {
  // Rarity is measured over every message, not just the new ones: in a week's few dozen messages any word
  // said once looks rare ("request", "check").
  // A fork copies its parent's messages: keep the earliest copy, or the copies make rare words look common.
  const once = new Map()
  for (const m of [...msgs].sort((a, b) => a.date.localeCompare(b.date))) { const k = m.text.trim(); if (!once.has(k)) once.set(k, m) }
  const all = [...once.values()].map((m) => ({ ...m, words: words(m.text) }))
  const pool = all.filter((m) => m.date > since)
  const df = new Map()
  for (const m of all) for (const w of m.words) df.set(w, (df.get(w) || 0) + 1)
  const rareMax = Math.max(1, Math.floor(all.length * RARE_SHARE))
  const idf = (w) => Math.log((all.length + 1) / ((df.get(w) || 0) + 1))
  const out = []
  for (const it of items) {
    const iw = [...words(it.text)].filter((w) => df.has(w) && df.get(w) <= rareMax)
    if (!iw.length) continue
    const scored = []
    for (const m of pool) {
      if (m.date <= it.date) continue
      const shared = iw.filter((w) => m.words.has(w))
      const idents = shared.filter((w) => IDENT.test(w)).length
      if (shared.length >= 3 || (shared.length >= 2 && idents >= 1)) scored.push({ m, shared, score: shared.reduce((s, w) => s + idf(w), 0) })
    }
    if (!scored.length) continue
    scored.sort((a, b) => b.score - a.score)
    out.push({ ...it, evidence: scored.slice(0, perItem).map(({ m, shared }) => ({ where: m.where, date: m.date, shared, text: m.text.trim().length > 600 ? m.text.trim().slice(0, 600) + '…' : m.text.trim() })) })
  }
  // newest counts the copies too, so a mark never leaves a fork's later date to be read again.
  return { matched: out, read: pool.length, newest: msgs.filter((m) => m.date > since).reduce((d, m) => (m.date > d ? m.date : d), '') }
}

/** The main checkout (where git-ignored reference/sessions lives), also from a worktree. */
function mainCheckout(root) {
  try {
    const common = execFileSync('git', ['-C', root, 'rev-parse', '--path-format=absolute', '--git-common-dir'], { encoding: 'utf8', stdio: ['ignore', 'pipe', 'ignore'] }).trim()
    return path.dirname(common)
  } catch { return root }
}

function parseArgs(argv) {
  const o = { cmd: argv[0], root: path.resolve(__dirname, '..'), mods: DEFAULT_MODS, json: false, github: true, kinds: null, olderThan: 0, perItem: 3 }
  for (let i = 1; i < argv.length; i++) {
    const a = argv[i]
    const value = () => { if (i + 1 >= argv.length) throw new Error(a + ' needs a value'); return argv[++i] }
    if (a === '--json') o.json = true
    else if (a === '--no-github') o.github = false
    else if (a === '--kind') o.kinds = value().split(',')
    else if (a === '--older-than') { o.olderThan = Number(value()); if (!(o.olderThan >= 0)) throw new Error('--older-than takes a number of days') }
    else if (a === '--since') { o.since = value(); if (!/^\d{4}-\d{2}-\d{2}$/.test(o.since)) throw new Error('--since takes YYYY-MM-DD') }
    else if (a === '--per-item') o.perItem = Number(value())
    else if (a === '--out') o.out = value()
    else if (a === '--root') o.root = path.resolve(value())
    else if (a === '--mods') o.mods = value()
    else if (a === '--digests') o.digests = value()
    else throw new Error('unknown option ' + a)
  }
  if (!['list', 'match', 'mark'].includes(o.cmd)) throw new Error('give a command: list, match or mark')
  return o
}

function main(argv) {
  let o
  try { o = parseArgs(argv) } catch (e) { console.error('open-items: ' + e.message + ' (usage at the top of tools/open-items.js)'); return 2 }
  const sessions = path.join(mainCheckout(o.root), 'reference', 'sessions')
  const stateFile = path.join(sessions, 'open-items', 'state.json')
  if (o.cmd === 'mark') {
    const last = path.join(sessions, 'open-items', 'last-match.json')
    if (!fs.existsSync(last)) { console.error('open-items: no match to mark: run match first'); return 1 }
    const { newest } = JSON.parse(fs.readFileSync(last, 'utf8'))
    fs.writeFileSync(stateFile, JSON.stringify({ since: newest, markedAt: new Date().toISOString() }, null, 1) + '\n')
    console.log('open-items: the next match starts after ' + newest)
    return 0
  }
  let items = collect(o)
  if (o.cmd === 'list') {
    if (o.kinds) items = items.filter((it) => o.kinds.includes(it.kind))
    if (o.olderThan) { const cut = new Date(Date.now() - o.olderThan * 864e5).toISOString().slice(0, 10); items = items.filter((it) => it.date < cut) }
    if (o.json) console.log(JSON.stringify(items, null, 1))
    else { for (const it of items) console.log(it.where + '  [' + it.kind + ', ' + it.date + ']  ' + (it.text.length > 160 ? it.text.slice(0, 160) + '…' : it.text)); console.log(items.length + ' pending items') }
    return 0
  }
  const digests = o.digests || path.join(sessions, 'digests')
  if (!fs.existsSync(digests)) { console.error('open-items: no digests at ' + digests + ': run node tools/session-digest.js --new first'); return 1 }
  const since = o.since || (fs.existsSync(stateFile) ? JSON.parse(fs.readFileSync(stateFile, 'utf8')).since : new Date(Date.now() - 7 * 864e5).toISOString().slice(0, 10))
  const r = match(items, authorMessages(digests), { since, perItem: o.perItem })
  const out = o.out || path.join(sessions, 'open-items', 'match-' + today() + '.jsonl')
  fs.mkdirSync(path.dirname(out), { recursive: true })
  fs.writeFileSync(out, r.matched.map((x) => JSON.stringify(x)).join('\n') + (r.matched.length ? '\n' : ''))
  // A trial run with --out keeps its record beside its output, so it never changes what `mark` records.
  const lastFile = o.out ? out.replace(/(\.jsonl)?$/, '.last-match.json') : path.join(sessions, 'open-items', 'last-match.json')
  fs.mkdirSync(path.dirname(lastFile), { recursive: true })
  fs.writeFileSync(lastFile, JSON.stringify({ since, newest: r.newest || since, at: new Date().toISOString() }, null, 1) + '\n')
  console.log('open-items: ' + items.length + ' pending items, ' + r.read + ' author messages after ' + since + '; ' + r.matched.length + ' items with later messages -> ' + out)
  return 0
}

module.exports = { collect, parseGithubIssues, authorMessages, words, match, parseArgs, main, MARK }
if (require.main === module) process.exitCode = main(process.argv.slice(2))
