#!/usr/bin/env node
// Reads the console log of a headless run of commands.json (README.md) and checks that a script type follows each
// reload route with no data read again: the stamp a script quantity returns (drawn once per load of the server
// scripts, test_world/tests/h2_heddle_scripts.js) changes after `/kubejs reload server-scripts` and again after
// `/reload`, and the loads between the three readings are the ones expected (one, then two: `/reload` loads the
// server scripts twice, and the last load wins).
//
//   node prototypes/heddle-reload/check.js <console.log>
// Exit 0: pass. 1: fail (says why). 2: could not read the log.
'use strict';
const fs = require('fs');

const file = process.argv[2];
if (!file) {
  console.error('usage: node prototypes/heddle-reload/check.js <console.log>');
  process.exit(2);
}
let text;
try {
  text = fs.readFileSync(file, 'utf8');
} catch (e) {
  console.error(`check: cannot read ${file}: ${e.message}`);
  process.exit(2);
}

// Events in log order: a reading (the stamp) or a load of the scripts' types.
const events = [];
for (const line of text.split(/\r?\n/)) {
  const read = /\[heddle\] eval quantity -> (\S+)/.exec(line);
  if (read) events.push({ kind: 'read', value: read[1] });
  else if (/Heddle: \d+ script types loaded/.test(line)) events.push({ kind: 'load' });
}
const reads = events.map((e, i) => ({ ...e, i })).filter((e) => e.kind === 'read');
const problems = [];
if (reads.length !== 3) problems.push(`expected 3 readings of the stamp, found ${reads.length}`);
else {
  const loadsBetween = (a, b) => events.slice(a.i + 1, b.i).filter((e) => e.kind === 'load').length;
  const [r1, r2, r3] = reads;
  for (const r of reads) if (!/^\d+$/.test(r.value) || r.value === '0') problems.push(`a reading is ${r.value}, not a stamp (is the script type registered?)`);
  if (r1.value === r2.value) problems.push(`the stamp did not change across /kubejs reload server-scripts (${r1.value})`);
  if (r2.value === r3.value) problems.push(`the stamp did not change across /reload (${r2.value})`);
  const l1 = loadsBetween(r1, r2);
  const l2 = loadsBetween(r2, r3);
  if (l1 !== 1) problems.push(`/kubejs reload server-scripts loaded the scripts' types ${l1} times, expected 1`);
  if (l2 !== 2) problems.push(`/reload loaded the scripts' types ${l2} times, expected 2`);
  if (!problems.length) console.log(`check: PASS: stamps ${r1.value} -> ${r2.value} (script reload, ${l1} load) -> ${r3.value} (/reload, ${l2} loads)`);
}
if (problems.length) {
  for (const p of problems) console.error(`check: FAIL: ${p}`);
  process.exit(1);
}
