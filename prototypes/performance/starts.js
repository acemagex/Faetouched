// What a start's own log says about it: the jars of the pack's own fixes and of the added mods, every line of Faetouched Fixes that is no plain good news,
// Create's items (who wrote how many, what is missing), whether a world opened and closed, crash reports.
//   node starts.js <label> [<label> ...]
'use strict';
const fs = require('fs');
const path = require('path');
const env = require('./env.js');

const text = (f) => (fs.existsSync(f) ? fs.readFileSync(f, 'utf8').split(/\r?\n/) : []);
const clock = (l) => (/ (\d\d:\d\d:\d\d)\./.exec(l.slice(0, 40)) || [])[1];
const said = (l) => l.slice(l.indexOf(']: ') + 3);

for (const label of process.argv.slice(2)) {
  const dir = path.join(env.work(), 'runs', label), log = text(path.join(dir, 'latest.log'));
  if (!log.length) { console.log(`${label}: no log`); continue; }
  const run = fs.existsSync(path.join(dir, 'run.json')) ? JSON.parse(fs.readFileSync(path.join(dir, 'run.json'), 'utf8')) : {};
  console.log(`\n== ${label}: ${clock(log[0])} to ${clock([...log].reverse().find(clock) || '')}, exit ${run.exit}${run.stopped ? ', stopped: ' + run.stopped : ''}`);
  const jars = [...new Set(log.map((l) => (/Found mod file "((?:faetouched_fixes|snag|createdeco|create)-[^"]*)"/.exec(l) || [])[1]).filter(Boolean))];
  console.log(`   jars: ${jars.join(', ')}`);
  const fixes = log.filter((l) => l.includes('faetouched_fixes'));
  const armed = fixes.filter((l) => / armed: /.test(l)).length;
  const odd = fixes.filter((l) => /\/(WARN|ERROR|FATAL)\]/.test(l) || /\b(skipped|not armed|disarmed|failed|refused|switched off|disabled|LOST|REPAIRED)\b/i.test(said(l)))
    .filter((l) => !/ armed: |^\s*at /.test(l));
  console.log(`   Fixes: ${armed} armed; lines that say skipped, failed or warn: ${odd.length}`);
  for (const l of odd) console.log(`     ${clock(l) || ''} ${said(l).slice(0, 420)}`);
  const items = fixes.filter((l) => /Create items? and|Create entries of/.test(l));
  for (const l of items) console.log(`   ${clock(l)} ${said(l).slice(0, 700)}`);
  if (!items.length) console.log('   no line about Create\'s entries (Fixes before 1.23.0)');
  const lost = new Set();
  for (const mark of ['minecraft:item]: create:', 'unbound value: ResourceKey[minecraft:item / create:']) for (const l of log) if (l.includes(mark)) lost.add(l.split(mark)[1].split(/[^a-z0-9_]/)[0]);
  console.log(`   Create items the log misses: ${[...lost].join(', ') || 'none'}`);
  const joined = log.filter((l) => /joined the game/.test(l)), saved = log.filter((l) => /All dimensions are saved|ThreadedAnvilChunkStorage: All dimensions/.test(l)), stopping = log.filter((l) => /Stopping server/.test(l));
  console.log(`   world: opened ${joined.length} time(s) (${joined.map(clock).join(', ')}), server stopped ${stopping.length}, saved whole ${saved.length}`);
  const crash = path.join(dir, 'crash-reports');
  console.log(`   crash reports: ${fs.existsSync(crash) ? fs.readdirSync(crash).join(', ') : 'none'}; steps that failed: ${log.filter((l) => l.includes('STEP FAILED')).length}`);
}
