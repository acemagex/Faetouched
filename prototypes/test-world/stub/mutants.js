// Control for stub.js: each mutant breaks one runner behaviour; the stub must fail on every one.
// Usage: node prototypes/test-world/stub/mutants.js [server_scripts/test_world folder]
// When a mutant's text no longer matches the runner (after an edit), it says SKIP: update the mutant with the change.
'use strict';
const fs = require('fs');
const { tempDirTillExit } = require('../../../tools/temp.js');
const path = require('path');
const { spawnSync } = require('child_process');
const src = process.argv[2] || path.join(__dirname, '../../../minecraft/kubejs/server_scripts/test_world');
const mutants = [
  ['active everywhere', 'function twActive(server) { return twLevel(server, TW_LAB) != null }', 'function twActive(server) { return true }'],
  ['no heartbeat', '    pd.putInt(TW_KEY_BEAT, now)\n    var due', '    var due'],
  ['no timeout', "run.tasks.push({ at: twTick(server) + timeout, entry: entry,", "run.tasks.push({ at: twTick(server) + timeout * 1000, entry: entry,"],
  ['plots never let go', "run.plots.forEach(function (p) { twCmd(server, TW_LAB, 'forceload remove ' + p.x + ' ' + p.z) })", ''],
  ['errors pass', "try { entry.def.run(t) } catch (err) { twFinish(server, run, entry, 'error', String(err)) }", "try { entry.def.run(t) } catch (err) { twFinish(server, run, entry, 'pass', String(err)) }"],
  ['no cleanup on finish', '  entry.ticks = twTick(server) - entry.startTick\n  twCleanup(entry)\n', '  entry.ticks = twTick(server) - entry.startTick\n'],
  ['no cleanup when cut off by a new run', "e.note = 'cut off: a new run started'; twCleanup(e) }", "e.note = 'cut off: a new run started' }"],
  ['no restores for a cut-off run', '      pd.remove(TW_KEY_RUNNING)\n      twApplyRestores(server)\n', '      pd.remove(TW_KEY_RUNNING)\n'],
  ['chat unguarded', 'function twSafe(fn) { try { fn() } catch (err) { twLog(\'a chat message failed: \' + err) } }', 'function twSafe(fn) { fn() }'],
  ['no start message', '  twSafe(function () { twRunningLines(server, twReport(server, run)).forEach(function (l) { twTellAll(server, l) }) })\n}', '}'],
  ['no progress lines', "  if (typeof entry.def.run == 'function') twSafe(function () {", "  if (false) twSafe(function () {"],
  ['rule 1 not enforced', "    if (typeof def.run != 'function' || def.kit) {", '    if (false) {'],
  ['kits allowed', "    if (typeof def.run != 'function' || def.kit) {", "    if (typeof def.run != 'function') {"],
  ['unknown end status allowed', '  if (TW_STATUSES.indexOf(String(status)) < 0) {\n    note =', '  if (false) {\n    note ='],
  ['unknown row status allowed', '    if (TW_STATUSES.indexOf(s) < 0) {', '    if (false) {'],
  ['runs on load again', '  twApplyRestores(server)\n  twData(server).remove(TW_KEY_BEAT)\n', "  twApplyRestores(server)\n  twData(server).putString(TW_KEY_REQUEST, 'all')\n  twData(server).remove(TW_KEY_BEAT)\n"],
  ['watched run starts all at once', '    if (run.watch) { twNext(server, run); return }', '    if (false) { twNext(server, run); return }'],
  ['nobody is moved', "  twCmd(server, spot.dim, 'tp ' + who + ' ' + spot.x + ' ' + spot.y + ' ' + spot.z + spot.look)", ''],
  ['watch: false ignored', "  if (def.watch !== false && def.visit) return", '  if (def.visit) return'],
  ['a failed watch setup stalls the run', "    twFinish(server, run, entry, 'error', 'the runner could not set it up for watching: ' + err)\n", ''],
  ['fixed start wait again', '    if (twPlotsLoaded(server, run) || twTick(server) - asked >= TW_START_DELAY) begin()', '    if (twTick(server) - asked >= TW_START_DELAY) begin()'],
  ['an off module runs', '  return !mod || mod.on !== false', '  return true'],
  ['a named id is dropped when its module is off', '  return ids.filter(function (id) { return want.indexOf(id.toUpperCase()) >= 0 || want.indexOf(twModuleOf(id)) >= 0 })', '  return ids.filter(function (id) { return (want.indexOf(id.toUpperCase()) >= 0 && twModuleOn(twModuleOf(id))) || want.indexOf(twModuleOf(id)) >= 0 })'],
  ['a module cannot be named', '  return ids.filter(function (id) { return want.indexOf(id.toUpperCase()) >= 0 || want.indexOf(twModuleOf(id)) >= 0 })', '  return ids.filter(function (id) { return want.indexOf(id.toUpperCase()) >= 0 })'],
  ['an instant run hides the switched-off modules', '    twSafe(function () { twOffLines(off).forEach(function (l) { twTellAll(server, l) }) })\n', ''],
  ['judgment data dropped', '      data: e.data, auto: !!e.auto', '      auto: !!e.auto'],
  ['gates open', "function twGateOpen(name) {\n  // Gates for later tiers.", "function twGateOpen(name) {\n  return true\n  // Gates for later tiers."],
];
let bad = 0;
for (const [name, from, to] of mutants) {
  const text = fs.readFileSync(path.join(src, 'runner.js'), 'utf8');
  const n = text.split(from).length - 1;
  if (n !== 1) { console.log('SKIP ' + name + ': matched ' + n + ' times'); bad++; continue; }
  const dir = tempDirTillExit('tw-mut-');
  fs.mkdirSync(path.join(dir, 'tests'));
  fs.writeFileSync(path.join(dir, 'runner.js'), text.split(from).join(to));
  for (const f of fs.readdirSync(path.join(src, 'tests'))) fs.copyFileSync(path.join(src, 'tests', f), path.join(dir, 'tests', f));
  const r = spawnSync(process.execPath, [path.join(__dirname, 'stub.js'), dir], { encoding: 'utf8' });
  const caught = r.status !== 0;
  console.log((caught ? 'caught  ' : 'MISSED  ') + name + (caught ? ': ' + (r.stdout.split('\n').find((l) => l.startsWith('FAIL')) || r.stderr.split('\n')[0]) : ''));
  if (!caught) bad++;
}
console.log(bad ? bad + ' not caught' : 'every mutant caught');
process.exit(bad ? 1 : 0);
