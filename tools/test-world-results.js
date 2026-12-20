// Prints the test world's results file, one line per test and per row, so a run can be read without
// opening the JSON: the file a headless run collects (`headless-test.js run --test-world <ids>
// --collect-dir <dir>`), or the author's own (`minecraft/local/test-world/<world>/latest.json`).
//
//   node tools/test-world-results.js <latest.json, or a folder to search for one>
//
// Exit 0 printed, 1 no results file found, 2 bad usage or unreadable JSON. It judges nothing:
// read the statuses.
'use strict';
const fs = require('fs');
const path = require('path');

function find(dir) {
  for (const e of fs.readdirSync(dir, { withFileTypes: true })) {
    const p = path.join(dir, e.name);
    if (e.isDirectory()) { const f = find(p); if (f) return f; } else if (e.name === 'latest.json') return p;
  }
  return null;
}
const target = process.argv[2];
if (!target || process.argv.length !== 3) { console.error('usage: node tools/test-world-results.js <latest.json or a folder>'); process.exit(2); }
let file = target;
try { if (fs.statSync(target).isDirectory()) file = find(target); } catch (err) { console.error(`cannot read ${target}: ${err.message}`); process.exit(2); }
if (!file) { console.error(`no latest.json under ${target}`); process.exit(1); }
let data;
try { data = JSON.parse(fs.readFileSync(file, 'utf8').replace(String.fromCharCode(0xFEFF), '')); } catch (err) { console.error(`${file}: ${err.message}`); process.exit(2); }
console.log(`${file}\nrun ${data.run}, counts ${JSON.stringify(data.counts)}`);
const tests = Array.isArray(data.tests) ? data.tests : Object.keys(data.tests || {}).map((k) => Object.assign({ id: k }, data.tests[k]));
for (const t of tests) {
  console.log(`\n${t.id}: ${t.status}  ${t.title || ''}`);
  if (t.note) console.log(`   note: ${t.note}`);
  for (const r of t.rows || []) console.log(`   ${r.status}  ${r.name}: ${r.detail || r.note || ''}`);
  for (const l of t.log || []) console.log(`   log: ${l}`);
}
