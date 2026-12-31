// Tests tools/histogram.js on synthetic transcripts in a temporary projects folder: folder groups,
// asks without slash commands, fork deduplication, pending batches, adding summaries (and refusing
// bad ones), re-queueing a session that went on, day summaries (queued once a day is over and its
// sessions are all summarised, again when they change), the page's data embedding, and the automatic
// run (B-093) with a stand-in for Haiku: its rounds, failures, loop guard, hourly due check, lock and
// meter gate. No test calls a model, and the only program started is git, by the last test.
// Run with: node tools/test-histogram.js
'use strict';
// Day keys are local days: pin the zone so the fixtures fall on the same days everywhere (at UTC+14
// two of them would share one). Set inside Node, since Git Bash's TZ=... doesn't reach it.
process.env.TZ = 'UTC';
// Should a test forget its stand-in for Haiku, the real CLI is never reached: this path doesn't exist.
process.env.FAETOUCHED_CLAUDE_EXE = require('path').join(__dirname, 'no-such-claude.exe');
const assert = require('assert');
const fs = require('fs');
const { tempDir } = require('./temp.js');
const path = require('path');
// Every program that the job starts is written down here, and started as usual.
const started = [];
const cp = require('child_process');
for (const name of ['spawn', 'spawnSync', 'execFileSync']) {
  const real = cp[name];
  cp[name] = (cmd, args, opts) => { started.push({ cmd, hidden: !!(opts && opts.windowsHide) }); return real(cmd, args, opts); };
}
const h = require('./histogram');

const tmp = tempDir('histogram-test-');
const root = path.join(tmp, 'projects');
const out = path.join(tmp, 'out');
// Removed on any exit, a failed assertion included.
process.on('exit', () => fs.rmSync(tmp, { recursive: true, force: true }));
let n = 0;
function test(name, fn) { fn(); n++; console.log('ok ' + n + ' - ' + name); }

const human = (at, text, uuid) => ({ type: 'user', uuid, timestamp: at, isSidechain: false, origin: { kind: 'human' }, promptSource: 'sdk', message: { role: 'user', content: [{ type: 'text', text }] } });
const reply = (at, text, uuid) => ({ type: 'assistant', uuid, timestamp: at, isSidechain: false, message: { role: 'assistant', content: [{ type: 'text', text }] } });
const recap = (at, text, uuid) => ({ type: 'assistant', uuid, timestamp: at, isSidechain: false, message: { role: 'assistant', content: [{ type: 'tool_use', id: 'w' + uuid, name: 'mcp__ccd_turn__wrap_up', input: { recap: text } }] } });
function writeSession(dir, id, records) {
  fs.mkdirSync(path.join(root, dir), { recursive: true });
  fs.writeFileSync(path.join(root, dir, id + '.jsonl'), records.map(r => JSON.stringify(r)).join('\n') + '\n');
}

const PACK = 'C--Users-Ace-AppData-Roaming-PrismLauncher-instances-Faetouched';
writeSession(PACK, 'aaaa1111', [
  { type: 'custom-title', customTitle: 'Gas vents', sessionId: 'aaaa1111' },
  human('2026-11-20T10:00:00Z', '/model opus', 'a1'),
  human('2026-11-20T10:01:00Z', 'Make the vent drain. <pasted_content id="x">' + 'y'.repeat(500) + '</pasted_content>', 'a2'),
  reply('2026-11-20T10:30:00Z', 'Done.', 'a3'),
  recap('2026-11-20T11:00:00Z', 'The vent drains now.', 'a4'),
]);
// A fork copies its parent's records, then adds its own.
writeSession(PACK + '--claude-worktrees-B-084', 'bbbb2222', [
  human('2026-11-20T10:00:00Z', '/model opus', 'a1'),
  human('2026-11-20T10:01:00Z', 'Make the vent drain.', 'a2'),
  human('2026-11-21T09:00:00Z', 'Now the collector, with a </script> in it.', 'b1'),
]);
writeSession('D--Modding-claude-mods', 'cccc3333', [human('2026-11-22T08:00:00Z', 'Fix the meter.', 'c1')]);
writeSession('C--Users-Ace-blockbench-bench-runs-opus-high-1', 'dddd4444', [human('2026-11-23T08:00:00Z', 'Model a chair.', 'd1')]);
writeSession('C--Users-Ace-AppData-Local-Temp', 'eeee5555', [human('2026-11-24T08:00:00Z', 'Reply with ok.', 'e1')]);
// A subagent transcript sits in <session>/subagents/ and is not a session.
fs.mkdirSync(path.join(root, PACK, 'aaaa1111', 'subagents'), { recursive: true });
fs.writeFileSync(path.join(root, PACK, 'aaaa1111', 'subagents', 'agent-x.jsonl'), JSON.stringify(human('2026-11-20T10:05:00Z', 'scout work', 'z1')) + '\n');

const NOW = Date.parse('2026-12-01T00:00:00Z');
const args = extra => Object.assign(h.parseArgs(['--root', root, '--out', out]), { now: NOW }, extra || {});
const quiet = () => {};

test('groups and folder labels', () => {
  assert.strictEqual(h.groupOf(PACK), 'Faetouched');
  assert.strictEqual(h.groupOf(PACK + '--claude-worktrees-B-084'), 'Faetouched');
  assert.strictEqual(h.groupOf('D--Modding-claude-mods'), 'claude-mods');
  assert.strictEqual(h.groupOf('D--Programming-claude-mods'), 'claude-mods');
  assert.strictEqual(h.groupOf('D--Modding-reserve-runner'), 'Reserve runs');
  assert.strictEqual(h.groupOf('C--Users-Ace-blockbench-bench-runs-smoke-claude'), 'Blockbench bench');
  assert.strictEqual(h.groupOf('C--Users-Ace-AppData-Local-Temp'), 'Other');
  assert.strictEqual(h.folderOf('C--Users-Ace-AppData-Local-Temp'), 'AppData-Local-Temp');
  assert.strictEqual(h.folderOf(PACK + '--claude-worktrees-B-084'), 'Faetouched-wt-B-084');
});

test('collect: every folder, forks deduplicated, slash commands left out of asks, subagents skipped', () => {
  const ss = h.collect(root);
  assert.deepStrictEqual(ss.map(s => s.id), ['aaaa1111', 'bbbb2222', 'cccc3333', 'dddd4444', 'eeee5555']);
  const a = ss[0];
  assert.strictEqual(a.title, 'Gas vents');
  assert.strictEqual(a.asks.length, 1, 'the /model command is left out');
  assert.match(a.asks[0], /^Make the vent drain\. \[paste, 500 characters\] y+…$/);
  assert.ok(a.asks[0].length <= 300);
  assert.strictEqual(a.ended, 'The vent drains now.');
  const b = ss[1];
  assert.strictEqual(b.start, '2026-11-21T09:00:00Z', 'the fork starts at its own first record');
  assert.deepStrictEqual(b.asks, ['Now the collector, with a </script> in it.']);
});

test('pending writes batches with a manifest', () => {
  const r = h.pending(args({ size: 2 }), quiet);
  assert.strictEqual(r.todo, 5);
  assert.strictEqual(r.batches.length, 3);
  const md = fs.readFileSync(path.join(out, 'pending', 'batch-01.md'), 'utf8');
  assert.match(md, /## aaaa1111/);
  assert.match(md, /title: Gas vents/);
  assert.match(md, /ask 1: Make the vent drain/);
});

test('add merges good summaries, refuses bad ones and keeps an unfinished batch', () => {
  const p = f => path.join(out, 'pending', f);
  fs.writeFileSync(p('out-01.jsonl'), String.fromCharCode(0xFEFF) + '{"id":"aaaa1111","summary":"Made the gas vent drain its tank."}\n{"id":"bbbb2222","summary":"Built the gas collector."}\n');
  fs.writeFileSync(p('out-02.jsonl'), '{"id":"cccc3333","summary":"short"}\n{"id":"zzzz","summary":"Not in this batch at all."}\n{"id":"dddd4444","summary":"Modelled a chair for the Blockbench bench."}\n');
  const r = h.add(args(), quiet);
  assert.strictEqual(r.added, 3);
  assert.strictEqual(r.left, 2, 'batch 02 (one refused) and batch 03 (no output) stay');
  assert.ok(r.problems.some(x => /length 5/.test(x)));
  assert.ok(r.problems.some(x => /id not in this batch: zzzz/.test(x)));
  assert.ok(!fs.existsSync(p('batch-01.md')) && !fs.existsSync(p('out-01.jsonl')), 'a finished batch is removed');
  assert.ok(fs.existsSync(p('batch-02.md')));
  const cache = JSON.parse(fs.readFileSync(path.join(out, 'summaries.json'), 'utf8'));
  assert.strictEqual(cache.aaaa1111.summary, 'Made the gas vent drain its tank.');
  assert.strictEqual(cache.aaaa1111.upTo, '2026-11-20T11:00:00Z');
});

test('pending again: only sessions still without a summary; a session that went on is queued again', () => {
  // aaaa1111 goes on two hours past its summary.
  fs.appendFileSync(path.join(root, PACK, 'aaaa1111.jsonl'), JSON.stringify(human('2026-11-20T13:30:00Z', 'One more thing.', 'a5')) + '\n');
  const r = h.pending(args({ size: 30 }), quiet);
  const ids = Object.keys(r.batches[0].ids).sort();
  assert.deepStrictEqual(ids, ['aaaa1111', 'cccc3333', 'eeee5555']);
  assert.ok(!fs.existsSync(path.join(out, 'pending', 'batch-02.md')), 'the old batches are cleared');
});

test('a session active in the last 15 minutes waits', () => {
  const ss = h.collect(root);
  assert.strictEqual(h.needsSummary(ss[2], {}, Date.parse('2026-11-22T08:10:00Z')), false);
  assert.strictEqual(h.needsSummary(ss[2], {}, Date.parse('2026-11-22T08:20:00Z')), true);
});

test('active spans: a pause over 30 minutes splits a session; forks keep only their own records', () => {
  const T = s => Date.parse('2026-11-20T' + s + ':00Z');
  assert.deepStrictEqual(h.activeSpans([]), []);
  assert.deepStrictEqual(h.activeSpans(['2026-11-20T10:30:00Z', '2026-11-20T10:00:00Z', '2026-11-20T11:00:00Z', '2026-11-20T11:31:00Z']),
    [[T('10:00'), T('11:00')], [T('11:31'), T('11:31')]], 'sorted; 30 minutes joins, 31 splits');
  const ss = h.collect(root);
  // aaaa1111 ran 10:00-11:00, then came back at 13:30 (appended above).
  assert.deepStrictEqual(ss.find(s => s.id === 'aaaa1111').spans, [[T('10:00'), T('11:00')], [T('13:30'), T('13:30')]]);
  // The fork's copied records (10:00, 10:01) are its parent's: only its own record counts.
  const b = ss.find(s => s.id === 'bbbb2222');
  assert.deepStrictEqual(b.spans, [[Date.parse('2026-11-21T09:00:00Z'), Date.parse('2026-11-21T09:00:00Z')]]);
});

test('checkSummary', () => {
  assert.strictEqual(h.checkSummary('Built the gas collector.'), null);
  assert.match(h.checkSummary('two\nlines here'), /one line/);
  assert.match(h.checkSummary('x'.repeat(161)), /length 161/);
  assert.match(h.checkSummary(5), /not a string/);
});

// Days are local (UTC here, pinned above); the keys come from localDay all the same.
const dayOf = id => h.localDay(h.collect(root).find(s => s.id === id).start);

test('pending queues a day once every session in it has a summary; add stores it with its fingerprint', () => {
  const r = h.pending(args({ size: 30 }), quiet);
  // aaaa1111 waits to be summarised again, cccc3333 and eeee5555 have none: only two days are ready.
  const dayBatch = r.batches.find(b => b.kind === 'day');
  assert.strictEqual(r.days, 2);
  assert.deepStrictEqual(Object.keys(dayBatch.ids).sort(), [dayOf('bbbb2222'), dayOf('dddd4444')].sort());
  const md = fs.readFileSync(path.join(out, 'pending', dayBatch.file), 'utf8');
  assert.ok(md.includes('## ' + dayOf('bbbb2222')));
  assert.match(md, /\| Built the gas collector\.$/m);
  fs.writeFileSync(path.join(out, 'pending', dayBatch.out),
    JSON.stringify({ id: dayOf('bbbb2222'), summary: 'Built the gas collector after the vent work of the day before.' }) + '\n' +
    JSON.stringify({ id: dayOf('dddd4444'), summary: 'Too short.' }) + '\n');
  const a = h.add(args(), quiet);
  assert.strictEqual(a.addedDays, 1);
  assert.strictEqual(a.added, 0);
  assert.ok(a.problems.some(x => /length 10 \(allowed 20-320\)/.test(x)));
  const days = JSON.parse(fs.readFileSync(path.join(out, 'days.json'), 'utf8'));
  assert.strictEqual(days[dayOf('bbbb2222')].summary, 'Built the gas collector after the vent work of the day before.');
  assert.match(days[dayOf('bbbb2222')].sig, /^[0-9a-f]{12}$/);
});

test('a day is queued again when a summary in it changes, and waits until it is over', () => {
  let r = h.pending(args({ size: 30 }), quiet);
  assert.deepStrictEqual(Object.keys(r.batches.find(b => b.kind === 'day').ids), [dayOf('dddd4444')]);
  const cachePath = path.join(out, 'summaries.json');
  const cache = JSON.parse(fs.readFileSync(cachePath, 'utf8'));
  cache.bbbb2222.summary = 'Built the gas collector and its filter slot.';
  fs.writeFileSync(cachePath, JSON.stringify(cache));
  r = h.pending(args({ size: 30 }), quiet);
  assert.deepStrictEqual(Object.keys(r.batches.find(b => b.kind === 'day').ids).sort(), [dayOf('bbbb2222'), dayOf('dddd4444')].sort());
  const ss = h.collect(root);
  const list = [ss.find(s => s.id === 'dddd4444')];
  assert.strictEqual(h.dayNeedsSummary(dayOf('dddd4444'), list, cache, {}, Date.parse('2026-11-23T08:05:00Z')), false, 'today: waits until the day is over');
  assert.strictEqual(h.dayNeedsSummary(dayOf('dddd4444'), list, cache, {}, NOW), true);
});

test('checkDaySummary', () => {
  assert.strictEqual(h.checkDaySummary('Built the collector; fixed two bugs.'), null);
  assert.match(h.checkDaySummary('x'.repeat(321)), /length 321/);
  assert.match(h.checkDaySummary('one\ntwo lines of a day'), /one line/);
});

test('build: the page embeds the data safely', () => {
  const r = h.build(args(), quiet);
  assert.strictEqual(r.sessions, 5);
  const html = fs.readFileSync(path.join(out, 'index.html'), 'utf8');
  assert.ok(!html.includes('/*HISTOGRAM_DATA*/'), 'placeholder replaced');
  const scriptBodies = html.split('<script>').slice(1).map(x => x.split('</script>')[0]);
  assert.strictEqual(scriptBodies.length, 1, 'the data did not end the script early');
  assert.ok(scriptBodies[0].includes('Built the gas collector and its filter slot.'));
  const json = scriptBodies[0].match(/const DATA = (.*);/)[1];
  assert.ok(!json.includes('<'), 'every < in the data is escaped');
  const data = JSON.parse(json);
  assert.strictEqual(data.sessions.find(s => s.id === 'bbbb2222').asks[0], 'Now the collector, with a </script> in it.');
  assert.deepStrictEqual(data.groups, h.GROUPS);
  assert.strictEqual(data.sessions.find(s => s.id === 'cccc3333').group, 1);
  assert.strictEqual(data.sessions.find(s => s.id === 'aaaa1111').spans.length, 2, 'the page gets the spans');
  assert.strictEqual(data.days[dayOf('bbbb2222')], 'Built the gas collector after the vent work of the day before.');
});

test('a running session from an earlier day gets a summary; a day waits until it is over, not for its running sessions', () => {
  const ss = h.collect(root);
  const d = ss.find(s => s.id === 'dddd4444'); // 2026-11-23, one record at 08:00
  const live = Object.assign({}, d, { end: '2026-11-24T09:00:00Z' }); // still running the next morning
  const at = Date.parse('2026-11-24T09:05:00Z');
  assert.strictEqual(h.needsSummary(live, {}, at), true, 'started yesterday, no summary: summarise now');
  assert.strictEqual(h.needsSummary(Object.assign({}, live, { start: '2026-11-24T08:00:00Z' }), {}, at), false, 'started today: waits while running');
  const cache = { dddd4444: { summary: 'Modelled a chair.', upTo: '2026-11-23T08:00:00Z' } };
  assert.strictEqual(h.needsSummary(live, cache, at), false, 'has one: the fresh one waits until it is quiet');
  assert.strictEqual(h.dayNeedsSummary('2026-11-23', [live], cache, {}, at), true, 'the day is over: summarised although a session runs on');
  assert.strictEqual(h.dayNeedsSummary('2026-11-24', [Object.assign({}, live, { start: '2026-11-24T08:00:00Z' })], cache, {}, Date.parse('2026-11-24T20:00:00Z')), false, 'today: waits');
});

test('jsonLines keeps only the JSON lines of an answer', () => {
  assert.deepStrictEqual(h.jsonLines('Here you go:\n```json\n{"id":"a","summary":"x"}\r\n  {"id":"b","summary":"y"}  \n```\n'),
    ['{"id":"a","summary":"x"}', '{"id":"b","summary":"y"}']);
  assert.deepStrictEqual(h.jsonLines(undefined), []);
});

// A stand-in for Haiku: one good line per heading of the batch on stdin.
function fakeAsk(calls) {
  return (prompt, input) => {
    calls.push(prompt === h.DAY_PROMPT ? 'day' : 'session');
    const ids = [...input.matchAll(/^## (\S+)$/gm)].map(m => m[1]);
    const text = ids.map(id => JSON.stringify({ id, summary: prompt === h.DAY_PROMPT ? 'Did the work of ' + id + ' and wrapped it up.' : 'Worked on ' + id + '.' })).join('\n');
    return { text: 'Sure:\n' + text, cost: 0.001 };
  };
}
const out2 = path.join(tmp, 'out-auto');
const autoArgs = extra => Object.assign(h.parseArgs(['--root', root, '--out', out2]), { now: NOW, gate: () => ({ on: false }) }, extra || {});

test('auto: summarises the sessions, then the days they complete, and records the run', () => {
  const calls = [];
  const r = h.auto(autoArgs({ ask: fakeAsk(calls) }), quiet);
  assert.strictEqual(r.sessions, 5);
  assert.strictEqual(r.days, 5, 'every fixture day is over at NOW');
  assert.deepStrictEqual(calls, ['session', 'day'], 'round 1 the sessions, round 2 their days');
  assert.deepStrictEqual(r.problems, []);
  const state = JSON.parse(fs.readFileSync(path.join(out2, 'auto.json'), 'utf8'));
  assert.strictEqual(state.sessions, 5);
  assert.ok(!fs.existsSync(path.join(out2, 'auto.lock')), 'the lock is released');
  assert.ok(!fs.existsSync(path.join(out2, 'pending', 'manifest.json')), 'nothing left pending');
  const again = h.auto(autoArgs({ ask: fakeAsk(calls) }), quiet);
  assert.strictEqual(again.calls, 0, 'nothing missing: no calls');
});

test('auto: a failed call or a bad answer leaves that batch for the next run', () => {
  const out3 = path.join(tmp, 'out-fail');
  const args3 = extra => Object.assign(h.parseArgs(['--root', root, '--out', out3]), { now: NOW, gate: () => ({ on: false }) }, extra || {});
  let r = h.auto(args3({ ask: () => ({ error: 'exit 1, no JSON: Not logged in' }) }), quiet);
  assert.strictEqual(r.sessions, 0);
  assert.strictEqual(r.calls, 1, 'one round only: nothing went in');
  assert.ok(r.problems.some(p => /Not logged in/.test(p)));
  r = h.auto(args3({ ask: () => ({ text: 'I cannot help with that.' }) }), quiet);
  assert.ok(r.problems.some(p => /no summary for 5 of 5/.test(p)));
  r = h.auto(args3({ ask: fakeAsk([]) }), quiet);
  assert.strictEqual(r.sessions, 5, 'the next run catches up');
});

test('auto: skips inside a summary call, when not due, while another run holds the lock, and at the meter line', () => {
  const calls = [];
  process.env.FAETOUCHED_HISTOGRAM_AUTO = '1';
  try {
    assert.match(h.auto(autoArgs({ ask: fakeAsk(calls) }), quiet).skipped, /loop guard/);
    assert.deepStrictEqual(h.background(autoArgs()), { started: false }, 'the hook form starts nothing either');
  } finally { delete process.env.FAETOUCHED_HISTOGRAM_AUTO; }
  // out2 had a run "just now" (its lastRun is the real clock): --if-due skips at the real time.
  assert.match(h.autoBlocked(autoArgs({ ifDue: true }), Date.now()), /not due/);
  assert.strictEqual(h.autoBlocked(autoArgs({ ifDue: true }), Date.now() + 61 * 60e3), null, 'due again after an hour');
  fs.writeFileSync(path.join(out2, 'auto.lock'), JSON.stringify({ pid: 1, at: new Date(NOW).toISOString() }));
  assert.match(h.auto(autoArgs({ ask: fakeAsk(calls) }), quiet).skipped, /another run/);
  assert.strictEqual(h.autoBlocked(autoArgs(), NOW + 31 * 60e3), null, 'a lock over 30 minutes old is a dead run');
  fs.unlinkSync(path.join(out2, 'auto.lock'));
  const gate = () => ({ on: true, why: 'the weekly meter is at 96% (at or past 95%)' });
  assert.match(h.auto(autoArgs({ ask: fakeAsk(calls), gate }), quiet).skipped, /paused while the weekly meter/);
  assert.strictEqual(h.autoBlocked(autoArgs({ gate, force: true }), NOW), null, '--force ignores the meters');
  assert.deepStrictEqual(calls, [], 'no skipped run made a call');
});

test('auto: a run that fails still counts for the hour, so the next session start does not repeat it', () => {
  const out = path.join(tmp, 'out-broken');
  const args = Object.assign(h.parseArgs(['--root', path.join(tmp, 'no-such-folder'), '--out', out]), { now: NOW, gate: () => ({ on: false }) });
  assert.throws(() => h.auto(args, quiet), /ENOENT/);
  assert.ok(!fs.existsSync(path.join(out, 'auto.lock')), 'the lock is released');
  const due = Object.assign({}, args, { ifDue: true });
  assert.match(h.autoBlocked(due, Date.now()), /did not finish/);
  assert.strictEqual(h.autoBlocked(due, Date.now() + 61 * 60e3), null, 'tried again after an hour');
});

test('auto: a run nobody asked for waits while the computer is held, one by hand does not', () => {
  const out = path.join(tmp, 'out-held');
  const calls = [];
  const args = extra => Object.assign(h.parseArgs(['--root', root, '--out', out]), { now: NOW, gate: () => ({ on: false }), ask: fakeAsk(calls), pcHeld: () => 'a turn holds the whole computer (a flight)' }, extra);
  assert.match(h.auto(args({ ifDue: true }), quiet).skipped, /a flight/);
  assert.deepStrictEqual(calls, []);
  assert.ok(!fs.existsSync(path.join(out, 'auto.json')), 'a skipped run does not count for the hour');
  assert.strictEqual(h.auto(args({}), quiet).sessions, 5);
});

test('meter gate: a stale reading still pauses until its window resets', () => {
  const log = path.join(tmp, 'routing-decisions.jsonl');
  fs.writeFileSync(log, JSON.stringify({ at: '2026-12-01T20:00:00Z', limits: { five_hour: 40, seven_day: 97 },
    resets: { five_hour: '2026-12-01T22:00:00Z', seven_day: '2026-12-02T00:00:00Z' } }) + '\n');
  const before = h.meterGate(Date.parse('2026-12-01T23:30:00Z'), { log, store: path.join(tmp, 'no-store') }); // 3.5 hours old, past agy.js's 90 minutes
  assert.strictEqual(before.on, true, 'paused: ' + before.why);
  const after = h.meterGate(Date.parse('2026-12-02T00:10:00Z'), { log, store: path.join(tmp, 'no-store') });
  assert.strictEqual(after.on, false, 'the weekly window reset: ' + after.why);
});

test('auto: renews its own lock before each call, and never removes another run\'s', () => {
  const out4 = path.join(tmp, 'out-lock');
  const args4 = extra => Object.assign(h.parseArgs(['--root', root, '--out', out4]), { now: NOW, gate: () => ({ on: false }) }, extra || {});
  const seen = [];
  // A stand-in that, on its first call, finds this run's lock renewed, then has another run take it over.
  const ask = (prompt, input) => {
    const held = JSON.parse(fs.readFileSync(path.join(out4, 'auto.lock'), 'utf8'));
    seen.push(held.pid);
    assert.ok(Date.parse(held.at) > NOW, 'renewed with the real clock before the call');
    fs.writeFileSync(path.join(out4, 'auto.lock'), JSON.stringify({ pid: 999999, at: new Date().toISOString() }));
    return fakeAsk([])(prompt, input);
  };
  const r = h.auto(args4({ ask }), quiet);
  assert.deepStrictEqual(seen, [process.pid], 'one call, then it stopped');
  assert.ok(r.problems.some(p => /taken over/.test(p)));
  assert.strictEqual(r.sessions, 0, 'its answer was not merged');
  assert.ok(!fs.existsSync(path.join(out4, 'summaries.json')), 'the caches are left to the other run');
  assert.ok(!fs.existsSync(path.join(out4, 'pending', 'out-01.jsonl')), 'nor its out file written');
  // The same when the call that was overtaken then fails (a timeout after a sleep, say): the new owner's
  // out file stays as it wrote it, and nothing is merged or batched again.
  const out5 = path.join(tmp, 'out-lock-fail');
  const args5 = extra => Object.assign(h.parseArgs(['--root', root, '--out', out5]), { now: NOW, gate: () => ({ on: false }) }, extra || {});
  let calls = 0;
  const failing = (prompt, input) => {
    calls++;
    fs.writeFileSync(path.join(out5, 'auto.lock'), JSON.stringify({ pid: 999999, at: new Date().toISOString() }));
    fs.writeFileSync(path.join(out5, 'pending', 'out-01.jsonl'), fakeAsk([])(prompt, input).text.split('\n').slice(1).join('\n') + '\n');
    return { error: 'ETIMEDOUT' };
  };
  const r5 = h.auto(args5({ ask: failing }), quiet);
  assert.strictEqual(calls, 1, 'no second call or round');
  assert.strictEqual(r5.sessions, 0, 'the new owner\'s answer was not merged by this run');
  assert.ok(!fs.existsSync(path.join(out5, 'summaries.json')));
  assert.ok(fs.existsSync(path.join(out5, 'pending', 'out-01.jsonl')), 'the new owner\'s out file is left alone');
  assert.strictEqual(JSON.parse(fs.readFileSync(path.join(out5, 'auto.lock'), 'utf8')).pid, 999999);
  assert.strictEqual(JSON.parse(fs.readFileSync(path.join(out4, 'auto.lock'), 'utf8')).pid, 999999, 'the other run keeps its lock');
});

test('a background run hides what it starts: it has no console, so each program would open a window', () => {
  started.length = 0;
  // With the real meter gate, as the hook's run has it: that one looks for the main checkout with git.
  h.autoBlocked(h.parseArgs(['--root', root, '--out', path.join(tmp, 'out-hidden'), '--if-due']), NOW);
  assert.ok(started.some(p => p.cmd === 'git'), 'the gate still asks git (else this test looks at nothing)');
  assert.deepStrictEqual(started.filter(p => !p.hidden), []);
});

console.log('test-histogram: ' + n + ' passed');
