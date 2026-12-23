#!/usr/bin/env node
// Instinct's agreement with the trial (suite/instinct/docs/engine.md). Copies the trial's two
// creatures and their stories from prototypes/state-tree/ into Instinct's test resources, and writes there what the trial's
// engine gives for each: the log of every story, and the random run's summary for each creature. The Java tests
// (AgreementTest) play the same and must give the same. Run it again only if the trial changes; it is not expected to.
//
//   node tools/instinct-compare.js [--check]    --check: write nothing, say whether the resources match the trial
'use strict'
const fs = require('fs')
const os = require('os')
const path = require('path')

const ROOT = path.resolve(__dirname, '..')
const TRIAL = path.join(ROOT, 'prototypes', 'state-tree')
const OUT = path.join(ROOT, 'suite', 'instinct', 'src', 'test', 'resources', 'creatures')
const T = require(path.join(TRIAL, 'tree.js'))
const stories = require(path.join(TRIAL, 'stories.js'))
// The random run's size for the comparison: small enough for every build.
const WILD = { 'leshy.tree.json': [20, 2000], 'wisp.tree.json': [20, 2000] }

const check = process.argv.includes('--check')
const want = {}
for (const f of ['leshy.tree.json', 'leshy.body.json', 'wisp.tree.json', 'wisp.body.json']) want[f] = fs.readFileSync(path.join(TRIAL, f), 'utf8')
for (const n of stories.names) want[`stories/${n}.json`] = fs.readFileSync(path.join(stories.dir, n + '.json'), 'utf8')
// The trial's logs, written as if beside the stories' trees (trial/ is one folder below creatures/), so their head names ../<tree>.
const tmp = fs.mkdtempSync(path.join(os.tmpdir(), 'instinct-compare-'))
try {
  const logs = path.join(tmp, 'trial')
  fs.mkdirSync(logs)
  for (const n of stories.names) {
    const r = T.play(path.join(stories.dir, n + '.json'), path.join(logs, n + '.log'))
    if (r.wrong.length) throw new Error(`the trial's own story ${n} fails: ${r.wrong.join('; ')}`)
    // the head names the tree from where the log lies: here, from trial/ beside the copied trees
    const text = fs.readFileSync(path.join(logs, n + '.log'), 'utf8').split('\n')
    const head = /^tree (\S+) seed (\d+)$/.exec(text[0])
    if (!head) throw new Error(`the trial's log of ${n} has no head line`)
    text[0] = `tree ../${path.basename(head[1])} seed ${head[2]}`
    want[`trial/${n}.log`] = text.join('\n')
  }
  for (const [f, [runs, ticks]] of Object.entries(WILD)) {
    const w = T.wild(T.load(path.join(TRIAL, f)).tree, runs, ticks)
    want[`trial/${f.replace('.tree.json', '')}.wild.json`] = JSON.stringify({ runs, ticks, changes: w.changes, flickers: w.flickers, trouble: w.trouble, unseen: w.unseen, untaken: w.untaken }, null, 1) + '\n'
  }
} finally {
  fs.rmSync(tmp, { recursive: true, force: true })
}
let differ = 0
for (const [f, text] of Object.entries(want)) {
  const p = path.join(OUT, f)
  const have = fs.existsSync(p) ? fs.readFileSync(p, 'utf8') : null
  if (have === text) continue
  differ++
  if (check) console.log(`differs: ${f}`)
  else { fs.mkdirSync(path.dirname(p), { recursive: true }); fs.writeFileSync(p, text) }
}
console.log(check ? (differ ? `instinct-compare: ${differ} of ${Object.keys(want).length} files differ from the trial` : `instinct-compare: all ${Object.keys(want).length} files match the trial`) : `instinct-compare: wrote ${differ} of ${Object.keys(want).length} files`)
process.exitCode = check && differ ? 1 : 0
