#!/usr/bin/env node
// Instinct's command line, without the game (suite/instinct/README.md). Finds a JDK as tools/suite.js does and runs
// the tool in Instinct's built jar, with Heddle's jar beside it for the names of Heddle's rules:
//
//   node tools/instinct.js check <tree> [--declares <file>]...   everything wrong with a creature's file (or a <name>.group.json)
//   node tools/instinct.js picture <tree>                        the tree in plain words
//   node tools/instinct.js play <story> [--log <file>]           a story told in facts
//   node tools/instinct.js stories <folder>                      every story in a folder
//   node tools/instinct.js wild <tree> [runs] [ticks]            facts at random
//   node tools/instinct.js replay <log>                          a log's facts again
//   node tools/instinct.js ask <log> <state> <tick>              why it did or did not go there then
//   node tools/instinct.js shelf                                 every kind of fact, task and aspect
//   node tools/instinct.js way [lands] [folder] [--precision <p>] the long trial of way-finding (100 lands of each kind: a minute)
//   node tools/instinct.js chase [lands]                         one and forty who hunt somebody that runs (10 lands: half a minute)
//
// It builds nothing: with no jar it says to run `node tools/suite.js build`, and it warns when Instinct's source is
// newer than its jar (a check against an old checker). Exit codes are the tool's: 0 good, 1 refused or wrong, 2 used wrongly.
'use strict'
const fs = require('fs')
const path = require('path')
const { spawnSync } = require('child_process')
const { findJdk } = require('./fixes.js')

const ROOT = path.resolve(__dirname, '..')

function jarOf(mod) {
  const dir = path.join(ROOT, 'suite', mod, 'build', 'libs')
  const jars = fs.existsSync(dir) ? fs.readdirSync(dir).filter((f) => new RegExp(`^${mod}-[0-9][^-]*\\.jar$`).test(f)) : []
  // the one built last: by name, 0.9.0 would come after 0.13.1
  const at = (f) => fs.statSync(path.join(dir, f)).mtimeMs
  return jars.length ? path.join(dir, jars.sort((a, b) => at(a) - at(b)).pop()) : null
}

function newest(dir) {
  let t = 0
  for (const e of fs.readdirSync(dir, { withFileTypes: true })) {
    const p = path.join(dir, e.name)
    t = Math.max(t, e.isDirectory() ? newest(p) : fs.statSync(p).mtimeMs)
  }
  return t
}

function main() {
  const instinct = jarOf('instinct')
  if (!instinct) {
    console.log('instinct: Instinct is not built: run node tools/suite.js build')
    return 2
  }
  const src = path.join(ROOT, 'suite', 'instinct', 'src', 'main')
  if (fs.existsSync(src) && newest(src) > fs.statSync(instinct).mtimeMs) console.error(`instinct: warning: Instinct's source is newer than ${path.basename(instinct)}: run node tools/suite.js build for the checker as it now is`)
  const heddle = jarOf('heddle')
  if (!heddle) console.error("instinct: warning: Heddle is not built, so Heddle's rule names cannot be checked")
  const cp = [instinct, heddle].filter(Boolean).join(path.delimiter)
  const args = process.argv.slice(2)
  if (args[0] === 'way') { // the pack's own land is among them, if no other folder is given
    const given = args.slice(1).filter((a, i, all) => !a.startsWith('--') && !(all[i - 1] || '').startsWith('--'))
    const rest = args.slice(1).filter((a) => !given.includes(a))
    args.splice(1, args.length, given[0] || '100', given[1] || path.join(ROOT, 'prototypes', 'way-finding', 'real-land'), ...rest)
  }
  const jdk = findJdk()
  const java = path.join(jdk.home, 'bin', process.platform === 'win32' ? 'java.exe' : 'java')
  const r = spawnSync(java, ['-Dstdout.encoding=UTF-8', '-Dfile.encoding=UTF-8', '-cp', cp, 'dev.acemagex.instinct.tool.Main', ...args], { stdio: 'inherit' })
  if (r.error) {
    console.log(`instinct: cannot run ${java}: ${r.error.message}`)
    return 2
  }
  return r.status === null ? 2 : r.status
}

process.exitCode = main()
