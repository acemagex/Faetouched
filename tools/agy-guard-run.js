#!/usr/bin/env node
// What .agents/hooks.json starts before every Antigravity tool call: it runs the
// guard (agy-guard.js, beside it) and passes its answer on, and whatever goes
// wrong with the guard it answers "deny" (B-217). Antigravity's documentation
// says that a workspace hook which crashes, exits with an error, runs past its
// time or prints something unreadable lets the call through
// (https://antigravity.google/docs/hooks/, "Timeouts and failure behavior"), and
// agy 1.5.32 did so for each of those on 2026-12-16.
//
// Three things can fail, each covered by the next one out:
//   - the guard: it answers "deny" itself for an error it can catch;
//   - the guard's program (it does not load, it crashes, it hangs on a git call
//     or a network path, it prints nonsense): this file says "deny",
//     DEADLINE after it has loaded at the latest (the hook itself has 60 seconds);
//   - this file or node itself not starting: the `|| type guard-failed.json` in
//     hooks.json prints a "deny" that needs no program of ours.
// Not covered: a hooks.json that Antigravity cannot read and a folder the app does
// not trust (no hook runs at all), a computer so slow that node needs most of the
// hook's 60 seconds to start, and guard-failed.json gone while this file fails too.
// Tests: node tools/test-agy.js; mutants: node tools/test-agy-mutants.js
'use strict';
const { spawn } = require('child_process');
const path = require('path');

// hooks.json gives 60 seconds, so that a slow start of node still leaves room; a
// test holds the two together.
const DEADLINE = 10000;
const DECISIONS = ['allow', 'auto_approve', 'deny'];

const denied = (why) => ({ decision: 'deny', reason: `faetouched guard: it failed, so nothing may run (${why}). Tell the author; do not look for another way` });

// The guard's answer if it is one, else a deny that says why.
function answerFrom(code, out) {
  if (code !== 0) return denied(`it ended with ${code === null ? 'no exit code' : `exit code ${code}`}`);
  let a;
  try { a = JSON.parse(out); } catch { return denied('its answer is not JSON'); }
  if (!a || typeof a !== 'object' || !DECISIONS.includes(a.decision)) return denied('its answer holds no decision it may give');
  return typeof a.reason === 'string' ? { decision: a.decision, reason: a.reason } : { decision: a.decision };
}

// Runs `guard` on the tool call that arrives on `input`; always resolves.
function run(guard, input, deadline = DEADLINE) {
  return new Promise((resolve) => {
    let child = null;
    const done = (answer) => { clearTimeout(timer); resolve(answer); if (child) child.kill(); };
    const timer = setTimeout(() => done(denied(`no answer in ${deadline / 1000} s`)), deadline);
    try {
      child = spawn(process.execPath, [guard], { stdio: ['pipe', 'pipe', 'ignore'], windowsHide: true });
      const parts = [];
      child.stdout.on('data', (d) => parts.push(d));
      child.stdout.on('error', () => {});
      child.on('error', (err) => done(denied(err.code || 'it did not start')));
      child.on('close', (code) => done(answerFrom(code, Buffer.concat(parts).toString('utf8'))));
      child.stdin.on('error', () => {}); // a guard that ends early is judged by how it ended
      input.on('error', () => done(denied('the tool call could not be read')));
      input.pipe(child.stdin);
    } catch (err) { done(denied(err.code || 'it did not start')); }
  });
}

module.exports = { run, answerFrom, DEADLINE };

if (require.main === module) {
  let said = false;
  const say = (answer) => {
    if (said) return; // two answers would be no answer
    said = true;
    process.stdout.write(JSON.stringify(answer), () => process.exit(0));
  };
  process.on('uncaughtException', () => say(denied('its runner failed')));
  run(path.join(__dirname, 'agy-guard.js'), process.stdin).then(say, () => say(denied('its runner failed')));
}
