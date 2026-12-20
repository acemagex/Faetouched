#!/usr/bin/env node
// Follows a running Antigravity (Gemini) run started with tools/agy.js, read-only (B-113).
//
//   node tools/agy-watch.js                 the newest run, its last 5 turns, then live
//   node tools/agy-watch.js --all           the newest run from its first turn, then live
//   node tools/agy-watch.js --once          print and leave (no following)
//   node tools/agy-watch.js --list          the 10 newest runs with their ids
//   node tools/agy-watch.js <conversation>  a run by its conversation id (or the start of it)
//   node tools/agy-watch.js --feed          also write this run to the session meter's live feed
//
// agy.js prints nothing until a run ends, but the Antigravity CLI writes each step as it happens
// (tools/agy-live.js says where, and holds the reading code). Each turn of the model is printed
// with the CLI's summary of its thinking and the tools it called; the tools' results (whole files,
// mostly) are only counted. Stop with Ctrl+C: that ends the watching, never the run.
//
// --feed is for a run agy.js is not feeding itself: one started before the feed existed, or by
// hand. agy.js feeds its own runs (.claude/agy-live.js), so a second writer is not needed there.
'use strict';
const path = require('path');
const live = require('./agy-live.js');

const ROOT = path.resolve(__dirname, '..');
const POLL_MS = 2000;
const QUIET_END_MS = 15000;

function clock(iso) {
  const d = new Date(iso);
  return isNaN(d) ? '--:--:--' : d.toLocaleTimeString('en-GB');
}

function wrap(text, indent) {
  const out = [];
  for (const para of String(text).split('\n')) {
    if (!para.trim()) continue;
    let line = '';
    for (const word of para.trim().split(' ')) {
      if (line && (line.length + word.length + 1) > 100) { out.push(indent + line); line = ''; }
      line = line ? line + ' ' + word : word;
    }
    if (line) out.push(indent + line);
    out.push('');
  }
  while (out.length && out[out.length - 1] === '') out.pop();
  return out.join('\n');
}

// One step as the lines to print (none for a tool's result). Adds the step to the state.
function linesFor(state, step, root) {
  if (step.type === 'USER_INPUT') {
    live.fold(state, step, root);
    return [`${clock(step.created_at)}  brief: ${live.titleOf(step.content)}`];
  }
  if (step.type === 'CHECKPOINT') return [`${clock(step.created_at)}  (checkpoint: the CLI cut its context down)`];
  const turn = live.fold(state, step, root);
  if (!turn) return step.type === 'GENERIC' ? [] : [`${clock(step.created_at)}  (${step.type})`];
  const out = [`\n${clock(turn.at)}  turn ${turn.n} (step ${step.step_index}; context ${state.contextTokens} tokens, ${state.outputTokens} written so far)`];
  if (turn.thinking) out.push(wrap(turn.thinking, '    '));
  // Printed as written, not wrapped: the answer is markdown, and wrapping would break its tables.
  if (turn.says) out.push(`  says:\n${turn.says}`);
  for (const call of turn.calls) out.push(`  -> ${call}`);
  return out;
}

function list(brain) {
  const all = live.listRuns(brain).slice(0, 10);
  if (!all.length) { console.log(`no runs under ${brain}`); return 1; }
  for (const r of all) {
    let title = '(unreadable first line)';
    const first = new live.Tail(r.file).read()[0];
    if (first) title = live.titleOf(first.content);
    console.log(`${new Date(r.mtime).toLocaleString('en-GB')}  ${r.id}  ${Math.round(r.size / 1024)} KB  ${title}`);
  }
  return 0;
}

function main(argv) {
  const flag = (name) => argv.includes(name);
  const wanted = argv.find((a) => !a.startsWith('--'));
  const brain = live.brainDir();
  if (flag('--list')) return list(brain);
  const all = live.listRuns(brain);
  const run = wanted ? all.find((r) => r.id.startsWith(wanted)) : all[0];
  if (!run) { console.log(wanted ? `no run whose id starts with ${wanted} (see --list)` : `no runs under ${brain}`); return 1; }
  console.log(`watching ${run.id}\n${run.file}\n(read-only; Ctrl+C stops the watching, not the run)`);

  const state = live.newState();
  const tail = new live.Tail(run.file);
  let lastGrowth = Date.now();

  // First read: everything already written. Without --all only the last 5 turns are printed,
  // but every turn is counted, so the numbering and totals stay true.
  const first = tail.read();
  const turnAt = first.map((s, i) => (s.type === 'PLANNER_RESPONSE' ? i : -1)).filter((i) => i >= 0);
  const from = flag('--all') || turnAt.length <= 5 ? 0 : turnAt[turnAt.length - 5];
  if (from > 0) console.log(`(${turnAt.length - 5} earlier turns not shown; --all shows them)`);
  first.forEach((s, i) => {
    const lines = linesFor(state, s, ROOT);
    if (i >= from || s.type === 'USER_INPUT') for (const l of lines) console.log(l);
  });
  console.log(`\n(so far: ${state.turns} turns, ${state.toolResults} tool results)`);
  if (flag('--once')) return 0;

  const hand = live.handoffOf(state.brief);
  const feed = flag('--feed') ? {
    key: hand ? hand.key : `watch-${run.id}`,
    conversation: run.id,
    title: live.titleOf(state.brief),
    role: hand ? hand.role : '',
    startedMs: Date.parse(state.started) || Date.now(),
  } : null;
  const feedFile = live.feedFileOf(ROOT);
  const writeFeed = (extra) => {
    if (!feed) return;
    try { live.writeFeed(feedFile, live.runEntry(feed, state, extra)); } catch (err) { console.log(`  (the feed was not written: ${err.message})`); }
  };
  if (feed) { console.log(`(feeding ${feedFile})`); writeFeed(); }

  const timer = setInterval(() => {
    const steps = tail.read();
    if (steps.length) lastGrowth = Date.now();
    for (const s of steps) for (const l of linesFor(state, s, ROOT)) console.log(l);
    // The CLI leaves presence/<id>.lock behind after a run (locks from November were still there
    // on 2026-12-04), so the lock says nothing. The end is the answer turn followed by quiet.
    if (state.answered && Date.now() - lastGrowth > QUIET_END_MS) {
      console.log(`\nthe run has given its answer (${state.turns} turns, ${state.toolResults} tool results). agy.js saves it as the newest *-result.json in .claude/handoffs/`);
      // The watcher cannot see how agy.js judged the run, so the feed says only that it answered.
      if (feed) writeFeed({ state: 'ended', ended: new Date().toISOString(), result: 'answered', seconds: Math.round((Date.now() - feed.startedMs) / 1000) });
      clearInterval(timer);
      return;
    }
    writeFeed();
  }, POLL_MS);
  return null;
}

if (require.main === module) {
  const code = main(process.argv.slice(2));
  if (code !== null) process.exit(code);
}

module.exports = { linesFor, wrap, clock };
