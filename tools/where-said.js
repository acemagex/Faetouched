#!/usr/bin/env node
// where-said: every line in the rules and the knowledge base that names some words, rarest first (B-068).
//
// When a decision changes or reverses something, run it on the OLD wording and fix every hit in the same
// commit: B-063 found BetterEnd's reversal in now.md and log.md but not in four concepts, and decision 0012
// still recommending a tool after its retarget.
//
//   node tools/where-said.js [options] <term> [<term>...]
//     A term is matched case-insensitively anywhere in a line; quote a phrase ("apply-biome-picks").
//     Terms under 3 characters are refused (they match nearly everything).
//   --all            only lines holding every term
//   --top N          show the N best lines (default 60; 0 = all)
//   --history        include history files (log.md and the archives), which record the past and are
//                    normally left as they are; without it they are only counted
//   --expect-none    exit 1 if any line outside the history files matches (for "is the old wording gone?")
//   --json           print the hits as JSON
//   --root DIR       the Faetouched checkout (default: the one holding this script)
//   --mods DIR       the claude-mods checkout (default D:/Programming/claude-mods; skipped with a note if absent)
//
// Corpus: every .md under knowledge/, .claude/rules/, AGENTS.md, CLAUDE.md, and claude-mods' CLAUDE.md and
// ARCHITECTURE.md (working copies, so uncommitted edits count). A line scores the summed rarity (idf) of the
// terms it holds, so a line naming the rare term ranks above one naming only a common one. Lines are matched
// one at a time: wording broken across a line break is missed.
// Exit: 0 = hits (or none without --expect-none), 1 = --expect-none and hits found, 2 = usage error.
'use strict'
const fs = require('node:fs')
const path = require('node:path')

const HISTORY = /(^|\/)knowledge\/(?:(?:log|lessons-archive|reserve-archive)\.md|(?:archive|lessons\/archive)\/)/
const DEFAULT_MODS = 'D:/Programming/claude-mods'

function walk(dir, out) {
  if (!fs.existsSync(dir)) return out
  for (const e of fs.readdirSync(dir, { withFileTypes: true })) {
    const p = path.join(dir, e.name)
    if (e.isDirectory()) walk(p, out)
    else if (e.name.endsWith('.md')) out.push(p)
  }
  return out
}

/** Every non-trivial line of the corpus: { where: 'file:line', file, history, low, text }. */
function corpus({ root, mods, notes = [] }) {
  const rel = (base, f, prefix) => prefix + path.relative(base, f).split(path.sep).join('/')
  const files = walk(path.join(root, 'knowledge'), []).concat(walk(path.join(root, '.claude', 'rules'), []))
    .concat(['AGENTS.md', 'CLAUDE.md'].map((f) => path.join(root, f)).filter((f) => fs.existsSync(f)))
    .map((f) => ({ abs: f, name: rel(root, f, '') }))
  if (mods && fs.existsSync(mods)) {
    for (const f of ['CLAUDE.md', 'ARCHITECTURE.md']) if (fs.existsSync(path.join(mods, f))) files.push({ abs: path.join(mods, f), name: 'claude-mods/' + f })
  } else if (mods) notes.push('where-said: ' + mods + ' not found, so claude-mods was not searched')
  const lines = []
  for (const f of files) {
    const history = HISTORY.test(f.name)
    fs.readFileSync(f.abs, 'utf8').replace(/^\uFEFF/, '').split(/\r?\n/).forEach((t, i) => {
      if (t.trim().length > 3) lines.push({ where: f.name + ':' + (i + 1), file: f.name, history, low: t.toLowerCase(), text: t.trim() })
    })
  }
  return lines
}

/** Rank the lines holding the terms. Returns { hits, freq, history } (history = hits in history files left out). */
function search(lines, rawTerms, { all = false, history = false } = {}) {
  const terms = [...new Set(rawTerms.map((t) => String(t).toLowerCase().trim()))]
  const freq = Object.fromEntries(terms.map((t) => [t, lines.reduce((n, l) => n + (l.low.includes(t) ? 1 : 0), 0)]))
  const idf = (t) => Math.log((lines.length + 1) / (freq[t] + 1))
  const hits = []
  let left = 0
  for (const l of lines) {
    const held = terms.filter((t) => l.low.includes(t))
    if (!held.length || (all && held.length < terms.length)) continue
    if (l.history && !history) { left++; continue }
    hits.push({ where: l.where, file: l.file, history: l.history, terms: held, score: held.reduce((s, t) => s + idf(t), 0), text: l.text })
  }
  hits.sort((a, b) => b.score - a.score || b.terms.length - a.terms.length || a.where.localeCompare(b.where, 'en', { numeric: true }))
  return { hits, freq, history: left }
}

function parseArgs(argv) {
  const o = { terms: [], all: false, history: false, expectNone: false, json: false, top: 60, root: path.resolve(__dirname, '..'), mods: DEFAULT_MODS }
  for (let i = 0; i < argv.length; i++) {
    const a = argv[i]
    const value = () => { if (i + 1 >= argv.length) throw new Error(a + ' needs a value'); return argv[++i] }
    if (a === '--all') o.all = true
    else if (a === '--history') o.history = true
    else if (a === '--expect-none') o.expectNone = true
    else if (a === '--json') o.json = true
    else if (a === '--top') { o.top = Number(value()); if (!Number.isInteger(o.top) || o.top < 0) throw new Error('--top takes a whole number (0 = all)') }
    else if (a === '--root') o.root = path.resolve(value())
    else if (a === '--mods') o.mods = value()
    else if (a === '--help' || a === '-h') o.help = true
    else if (a.startsWith('--')) throw new Error('unknown option ' + a)
    else o.terms.push(a)
  }
  if (!o.help && !o.terms.length) throw new Error('give at least one term')
  const short = o.terms.filter((t) => t.trim().length < 3)
  if (short.length) throw new Error('terms under 3 characters match nearly everything: ' + short.join(', '))
  return o
}

function main(argv) {
  let o
  try { o = parseArgs(argv) } catch (e) { console.error('where-said: ' + e.message + ' (--help for usage)'); return 2 }
  if (o.help) { console.log(fs.readFileSync(__filename, 'utf8').split('\n').slice(1, 25).map((l) => l.replace(/^\/\/ ?/, '')).join('\n')); return 0 }
  const notes = []
  const lines = corpus({ root: o.root, mods: o.mods, notes })
  for (const n of notes) console.error(n)
  const { hits, freq, history } = search(lines, o.terms, o)
  const shown = o.top ? hits.slice(0, o.top) : hits
  if (o.json) console.log(JSON.stringify({ terms: freq, total: hits.length, historyLeftOut: history, hits: shown }, null, 1))
  else {
    console.log('where-said: ' + lines.length + ' lines searched; lines holding each term: ' + Object.entries(freq).map(([t, n]) => JSON.stringify(t) + ' ' + n).join(', '))
    const byFile = new Map()
    for (const h of shown) { if (!byFile.has(h.file)) byFile.set(h.file, 0); byFile.set(h.file, byFile.get(h.file) + 1) }
    for (const h of shown) {
      const cut = h.text.length > 220 ? h.text.slice(0, 220) + '…' : h.text
      console.log(h.where + '  [' + h.terms.length + '/' + Object.keys(freq).length + ', ' + h.score.toFixed(1) + ']  ' + cut)
    }
    const tail = []
    if (hits.length > shown.length) tail.push((hits.length - shown.length) + ' more lines (--top 0 shows all)')
    if (history) tail.push(history + ' in history files, left as they are (--history shows them)')
    console.log(hits.length + ' lines in ' + new Set(hits.map((h) => h.file)).size + ' files' + (tail.length ? '; ' + tail.join('; ') : ''))
  }
  return o.expectNone && hits.length ? 1 : 0
}

module.exports = { corpus, search, parseArgs, main, HISTORY }
if (require.main === module) process.exitCode = main(process.argv.slice(2))
