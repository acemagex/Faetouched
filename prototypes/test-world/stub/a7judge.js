// A7's twA7Judge against the checklist's readings (prototypes/suite-spike/README.md, A7 "If not").
// Usage: node prototypes/test-world/stub/a7judge.js [server_scripts/test_world/tests folder]
'use strict';
const fs = require('fs');
const path = require('path');
const vm = require('vm');
const testsDir = process.argv[2] || path.join(__dirname, '../../../minecraft/kubejs/server_scripts/test_world/tests');
const ctx = { Java: { loadClass: () => ({}) } };
vm.createContext(ctx);
vm.runInContext(fs.readFileSync(path.join(testsDir, 'a7_held_chunk_ticks.js'), 'utf8'), ctx);
let failures = 0;
function judge(r) {
  const out = { rows: [], status: null, note: null, log: [] };
  const order = ['fail', 'error', 'inconclusive', 'needs a player', 'pass'];
  const t = {
    log: (s) => out.log.push(s), row: (n, s, note) => out.rows.push({ n, s, note }),
    inconclusive: (note) => { out.status = 'inconclusive'; out.note = note; },
    fromRows: () => { let w = 'pass'; out.rows.forEach((x) => { if (order.indexOf(x.s) >= 0 && order.indexOf(x.s) < order.indexOf(w)) w = x.s; }); out.status = w; },
  };
  ctx.twA7Judge(t, Object.assign({ samples: 180, controlLoaded: 0, loaderLoaded: 180, near: 0, steamStart: 40, steamEnd: 0 }, r));
  return out;
}
const full = [7, 7, 7, 7, 7, 7, 7, 7], none = [0, 0, 0, 0, 0, 0, 0, 0], some = [3, 3, 3, 3, 3, 3, 3, 3];
const cases = [
  ['loader grew, control not, steam gone: pass', { loader: full, control: none }, 'pass'],
  ['neither grew, steam gone: fail (held chunk without random ticks)', { loader: none, control: none }, 'fail'],
  ['loader grew, steam still there: fail', { loader: full, control: none, steamEnd: 12 }, 'fail'],
  ['neither grew, steam still there: inconclusive (never held)', { loader: none, control: none, steamEnd: 12 }, 'inconclusive'],
  ['neither grew, no steam placed: inconclusive', { loader: none, control: none, steamStart: 0 }, 'inconclusive'],
  ['middling growth, steam still there: fail (gas stood still)', { loader: some, control: none, steamEnd: 12 }, 'fail'],
  ['steam not placed: wheat decides, steam row skipped', { loader: full, control: none, steamStart: 0 }, 'pass'],
  ['control grew too: inconclusive', { loader: full, control: full }, 'inconclusive'],
  ['middling growth: inconclusive', { loader: some, control: none }, 'inconclusive'],
  ['a player went near: inconclusive', { loader: full, control: none, near: 3 }, 'inconclusive'],
  ['control chunk kept loaded: inconclusive', { loader: full, control: none, controlLoaded: 90 }, 'inconclusive'],
  ['loader chunk dropped: inconclusive', { loader: none, control: none, loaderLoaded: 20 }, 'inconclusive'],
  ['wheat gone from a patch: inconclusive', { loader: [7, 7, -1, 7, 7, 7, 7, 7], control: none }, 'inconclusive'],
];
for (const [name, r, want] of cases) {
  const got = judge(r);
  const ok = got.status === want;
  if (!ok) failures++;
  console.log((ok ? 'ok   ' : 'FAIL ') + name + (ok ? '' : ' -> ' + got.status + ' ' + JSON.stringify(got.rows)));
}
console.log(failures ? failures + ' FAILED' : 'all passed');
process.exit(failures ? 1 : 0);
