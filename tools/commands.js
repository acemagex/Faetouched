#!/usr/bin/env node
// commands: the pack's command reference (B-201). One source, `visualizer/commands.json`, hand-kept;
// two views made from it: COMMANDS.md at the repository's root (this tool writes it) and the visualizer's
// Commands tab (it imports the JSON itself).
//
//   node tools/commands.js            write COMMANDS.md
//   node tools/commands.js --check    exit 1 unless the source and the code agree and COMMANDS.md is current
//
// Why a hand-kept file with a check, not a reader of the code: the descriptions, examples and "who may run it"
// cannot be read from code, and the trees Qualia and Heddle build in loops (a word per enum value, a carrier
// grafted onto several parents) cannot be read reliably by a pattern. A check can still compare the two ways
// that matter. It fails when:
//   1. the code registers a root the source does not list, or the source lists a root the code no longer has
//      (roots are found in suite/*/src/main, fixes/ and the KubeJS server and client scripts);
//   2. a root's source files hold a command word (`Commands.literal("x")`) that no line of that root's
//      commands mentions;
//   3. a listed command's first word after the root is in none of that root's source files;
//   4. a root's source file is missing, a listed command starts with an unknown root, or a file that spells
//      out command words is under no root's "src";
//   5. COMMANDS.md is not what this tool would write.
// What it cannot see: a word built in a loop from data (it is not a literal), an argument's type, and whether
// the description is true. A listed first word counts as found if the quoted word is anywhere in the files.
'use strict'
const fs = require('node:fs')
const path = require('node:path')

const ROOT = path.resolve(__dirname, '..')
const SOURCE = path.join(ROOT, 'visualizer', 'commands.json')
const OUT = path.join(ROOT, 'COMMANDS.md')

function load() {
  return JSON.parse(fs.readFileSync(SOURCE, 'utf8').replace(/^\uFEFF/, ''))
}

function rootOf(cmd) {
  const m = /^\/([a-z0-9_]+)/.exec(cmd)
  return m ? m[1] : null
}

function needs(c) {
  const bits = []
  if (c.side === 'client') bits.push('client')
  if (c.switch) bits.push('test switch: ' + c.switch)
  bits.push(c.op === 0 ? 'anyone' : 'op ' + c.op)
  return bits.join(', ')
}

function render(src) {
  const out = []
  out.push('# Commands')
  out.push('')
  out.push('<!-- Written by `node tools/commands.js` from visualizer/commands.json. Edit the JSON, not this file. -->')
  out.push('')
  out.push('Every command the pack has built for itself: the systems suite (Heddle, Qualia, Knack, Stint, Lode, Trellis, Tendon), and the pack\'s KubeJS scripts. The same list is the Commands tab of the visualizer (search, copy). Other mods\' commands are not here.')
  out.push('')
  out.push('**Reading the last column.** `client` runs in your own game (no permission needed); the rest run on the server. `anyone` needs no rights; `op 2` is an operator (cheats on in single player); `op 4` is the owner or the console. A *test switch* means the command exists only when that switch is on at launch:')
  out.push('')
  out.push('| Switch | How to turn it on | Gates |')
  out.push('|---|---|---|')
  for (const s of src.switches) out.push(`| ${s.name} | ${s.how} | ${s.gates} |`)
  for (const g of src.groups) {
    out.push('')
    out.push(`## ${g.title}`)
    out.push('')
    out.push(g.blurb)
    out.push('')
    out.push('| Command | What it does | Needs |')
    out.push('|---|---|---|')
    for (const c of g.commands) {
      const ex = c.example ? ` Example: \`${c.example.replace(/\|/g, '\\|')}\`` : ''
      out.push(`| \`${c.cmd.replace(/\|/g, '\\|')}\` | ${c.does.replace(/\|/g, '\\|')}${ex} | ${needs(c)} |`)
    }
  }
  if (src.terminal) {
    out.push('')
    out.push(`## ${src.terminal.title}`)
    out.push('')
    out.push(src.terminal.blurb)
    out.push('')
    out.push('| Command | What it does |')
    out.push('|---|---|')
    for (const c of src.terminal.commands) out.push(`| \`${c.cmd.replace(/\|/g, '\\|')}\` | ${c.does.replace(/\|/g, '\\|')} |`)
  }
  const al = Object.entries(src.aliases || {})
  if (al.length) {
    out.push('')
    out.push('## Old names')
    out.push('')
    out.push('These names changed (B-201, B-206). Each old one still answers for one release and only says the new name; then it goes.')
    out.push('')
    out.push('| Old | New |')
    out.push('|---|---|')
    for (const [o, n] of al) out.push(`| \`/${o}\` | \`/${n}\` |`)
  }
  out.push('')
  return out.join('\n')
}

function walk(dir, test, out) {
  if (!fs.existsSync(dir)) return out
  for (const e of fs.readdirSync(dir, { withFileTypes: true })) {
    if (e.name === 'build' || e.name === 'node_modules' || e.name === '.gradle') continue
    const p = path.join(dir, e.name)
    if (e.isDirectory()) walk(p, test, out)
    else if (test(p)) out.push(p)
  }
  return out
}

// The roots the code registers: a `Commands.literal("x")` handed straight to a register call, or assigned
// to a variable named root, in Java under suite/*/src/main and fixes/, and in the pack's KubeJS scripts.
function codeRoots() {
  const files = []
  const suite = path.join(ROOT, 'suite')
  for (const m of fs.readdirSync(suite, { withFileTypes: true })) {
    if (m.isDirectory()) walk(path.join(suite, m.name, 'src', 'main'), (p) => p.endsWith('.java'), files)
  }
  walk(path.join(ROOT, 'fixes', 'src'), (p) => p.endsWith('.java'), files)
  for (const d of ['server_scripts', 'client_scripts']) walk(path.join(ROOT, 'minecraft', 'kubejs', d), (p) => p.endsWith('.js'), files)
  const re = /(?:\bregister\(\s*(?:\w+\(\s*)?|\broot\s*=\s*)(?:[\w.]*\.)?\w*Commands\.literal\(\s*["']([A-Za-z0-9_]+)["']\s*\)/g
  const found = new Map()
  const wordFiles = new Set()   // every file that spells out a command word, a registering one or not
  for (const f of files) {
    const text = fs.readFileSync(f, 'utf8')
    if (/\w*Commands\.literal\(\s*["']/.test(text)) wordFiles.add(path.relative(ROOT, f).replace(/\\/g, '/'))
    let m
    const rel = path.relative(ROOT, f).replace(/\\/g, '/')
    const usesPaths = /\bCommandPaths\.under/.test(text)
    while ((m = re.exec(text))) {
      if (usesPaths && /^root/.test(m[0])) continue   // a leaf handed to CommandPaths, not a root
      if (!found.has(m[1])) found.set(m[1], [])
      found.get(m[1]).push(rel)
    }
    // Heddle's commands go through CommandPaths.under(dispatcher, level, "oldRoot", leaf): that registers /heddle <leaf>
    // and the old root as an alias that only names the new command (B-201)
    const viaPaths = /\bCommandPaths\.under(?:Test)?\(\s*[\w.]+,\s*\d+,\s*["']([A-Za-z0-9_]+)["']/g
    while ((m = viaPaths.exec(text))) {
      for (const n of ['heddle', m[1]]) {
        if (!found.has(n)) found.set(n, [])
        found.get(n).push(rel)
      }
    }
  }
  return { found, wordFiles }
}

function check() {
  const problems = []
  const src = load()
  const roots = src.roots
  const cmds = src.groups.flatMap((g) => g.commands)

  const { found, wordFiles } = codeRoots()
  const listed = new Set(Object.values(roots).flatMap((r) => r.src))
  for (const rel of wordFiles) {
    if (!listed.has(rel)) problems.push(`NEW FILE ${rel} spells out command words but no root lists it. In visualizer/commands.json add it to the "src" of the root whose commands it builds (or a new root), then list its words in that root's command lines. Then run node tools/commands.js`)
  }
  const aliases = src.aliases || {}   // old root -> the new command it names (kept one release)
  for (const [name, files] of found) {
    if (!roots[name] && !aliases[name]) problems.push(`NEW ROOT /${name}: the code registers it in ${files[0]}. In visualizer/commands.json add under "roots": "${name}": { "src": ["${files[0]}"] }, and add a command line starting "/${name}" (cmd, does, side, op, use) to a group under "groups". Then run node tools/commands.js`)
  }
  for (const name of Object.keys(roots)) {
    if (!found.has(name)) problems.push(`GONE ROOT /${name}: no code registers it any more. In visualizer/commands.json delete "${name}" under "roots" and every command line that starts with /${name} (or, if it was renamed, change them to the new name). Then run node tools/commands.js`)
  }

  for (const name of Object.keys(aliases)) {
    if (!found.has(name)) problems.push(`GONE ALIAS /${name}: no code registers the old name any more. In visualizer/commands.json delete "${name}" under "aliases". Then run node tools/commands.js`)
    const target = /^[a-z0-9_]+/.exec(aliases[name])
    if (!target || !roots[target[0]]) problems.push(`ALIAS /${name} names "${aliases[name]}", whose root is not under "roots"`)
  }

  const words = new Map()   // root -> the words its commands mention
  for (const name of Object.keys(roots)) words.set(name, new Set())
  for (const c of cmds) {
    const r = rootOf(c.cmd)
    if (!r || !roots[r]) { problems.push(`"${c.cmd}" starts with a root that "roots" does not list`); continue }
    words.get(r).add(r)
    for (const w of c.cmd.slice(1).match(/[A-Za-z_][A-Za-z0-9_]*/g) || []) words.get(r).add(w)
    for (const w of c.also || []) words.get(r).add(w)
  }
  for (const name of Object.keys(roots)) {
    if (!cmds.some((c) => rootOf(c.cmd) === name)) problems.push(`/${name} is a root in the source but no command line starts with it`)
  }

  const text = new Map()    // file -> its text
  function read(rel) {
    if (!text.has(rel)) {
      const p = path.join(ROOT, rel)
      text.set(rel, fs.existsSync(p) ? fs.readFileSync(p, 'utf8') : null)
    }
    return text.get(rel)
  }
  const fileWords = new Map()   // file -> the words of every root that names the file
  for (const [name, r] of Object.entries(roots)) {
    for (const rel of r.src) {
      if (read(rel) === null) { problems.push(`/${name}: source file ${rel} does not exist`); continue }
      if (!fileWords.has(rel)) fileWords.set(rel, new Set())
      for (const w of words.get(name)) fileWords.get(rel).add(w)
    }
  }
  // 2: every command word the code spells out must be mentioned.
  const litRe = /\w*Commands\.literal\(\s*["']([A-Za-z0-9_]+)["']\s*\)/g
  for (const [rel, have] of fileWords) {
    const t = read(rel)
    let m
    const missing = new Set()
    while ((m = litRe.exec(t))) if (!have.has(m[1]) && !aliases[m[1]]) missing.add(m[1])
    const owners = Object.keys(roots).filter((r) => roots[r].src.includes(rel)).map((r) => '/' + r).join(' or ')
    for (const w of missing) problems.push(`NEW WORD "${w}": ${rel} registers it and no command line of ${owners} mentions it. In visualizer/commands.json, in the group holding ${owners}'s commands, add a line { "cmd": "${owners.split(' or ')[0]} ... ${w} ...", "does": "...", "side": "server" or "client", "op": 0, 2 or 4, "use": "check" } (a client command runs in the player's own game and needs op 0; "op" is what the code asks for, "side" and "op" are not checked, so copy them from a neighbouring line of the same root when in doubt), or add "${w}" to an existing line's "also" list if it is only an option word. Then run node tools/commands.js`)
  }
  // 3: the first word after the root must be in the root's files.
  for (const c of cmds) {
    const r = rootOf(c.cmd)
    if (!r || !roots[r]) continue
    const second = /^\/[a-z0-9_]+\s+([a-z_][a-z0-9_]*)/.exec(c.cmd)
    if (!second) continue
    const w = second[1]
    const hit = roots[r].src.some((rel) => { const t = read(rel); return t && (t.includes(`"${w}"`) || t.includes(`'${w}'`)) })
    if (!hit) problems.push(`GONE WORD "${w}": the line "${c.cmd}" in visualizer/commands.json names it, but none of /${r}'s source files ("roots"."${r}"."src") holds it. Rename or delete the line, or add the file that registers it to "src". Then run node tools/commands.js`)
  }
  // 5: COMMANDS.md is current.
  const want = render(src)
  const have = fs.existsSync(OUT) ? fs.readFileSync(OUT, 'utf8').replace(/\r\n/g, '\n') : null
  if (have !== want) problems.push('COMMANDS.md is not what visualizer/commands.json makes: run node tools/commands.js')
  return problems
}

function main() {
  if (process.argv.includes('--check')) {
    const problems = check()
    if (problems.length) {
      for (const p of problems) console.log(p)
      console.error('How to fix: the command reference is visualizer/commands.json (suite/README.md, "Commands"). Edit it as each line above says, run node tools/commands.js to rewrite COMMANDS.md, and commit both with the change that added or removed the command.')
      process.exit(1)
    }
    const src = load()
    console.log(`commands OK: ${Object.keys(src.roots).length} roots, ${src.groups.reduce((n, g) => n + g.commands.length, 0)} command lines`)
    return
  }
  fs.writeFileSync(OUT, render(load()))
  console.log('wrote COMMANDS.md')
}

main()
