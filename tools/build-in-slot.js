// For tools/suite.js and tools/fixes.js: a build waits for its slot (tools/headless-slots.js) before it reads anything.
// The wait can last hours, and a merge into the folder meanwhile gave jars a stamp of source they were not built from
// and judged new code by the rules of the old tool, which Node had loaded at the start (2026-12-24).
//
//   inSlot       holds the slot and runs the same tool with the same arguments in a new process, which loads the rules
//                and takes the stamp as the folder is then
//   rulesWatch   whether the tool's own files are still the ones this process started with
//   movedReason  why a result can't be trusted, or null
'use strict';
const crypto = require('crypto');
const fs = require('fs');
const path = require('path');
const { spawnSync } = require('child_process');
const slots = require('./headless-slots.js');

const IN_SLOT = 'FAETOUCHED_IN_BUILD_SLOT';

// The new process's exit code; null in that process itself, which is to do the work.
function inSlot(tool, argv, what) {
  if (process.env[IN_SLOT]) {
    delete process.env[IN_SLOT]; // not for Gradle and what it starts
    return null;
  }
  const r = slots.withBuildSlot(what, () => spawnSync(process.execPath, [...process.execArgv, tool, ...argv], { stdio: 'inherit', env: { ...process.env, [IN_SLOT]: '1' } }));
  if (r.error) throw r.error;
  return r.status === null ? 2 : r.status;
}

// Called at the start: gives a function that names the files of tools/ loaded by then that have changed since.
function rulesWatch(files = Object.keys(require.cache).filter((f) => path.dirname(f) === __dirname)) {
  const print = (f) => (fs.existsSync(f) ? crypto.createHash('sha256').update(fs.readFileSync(f)).digest('hex') : 'gone');
  const at = files.map((f) => [f, print(f)]);
  return () => at.filter(([f, was]) => print(f) !== was).map(([f]) => path.basename(f)).sort();
}

// folder: 'suite/' or 'fixes/'; was, now: its stamps; rules: rulesWatch's changed files.
function movedReason(folder, was, now, rules = []) {
  const why = [];
  if (was !== now) why.push(`${folder} changed meanwhile (tree ${was} when the build began, ${now} now)`);
  if (rules.length) why.push(`the rules changed meanwhile (tools/${rules.join(', tools/')})`);
  return why.length ? why.join(', and ') : null;
}

module.exports = { inSlot, rulesWatch, movedReason, IN_SLOT };
