#!/usr/bin/env node
// Tests for tools/agy-live.js and the printing in tools/agy-watch.js (B-113):
//   node tools/test-agy-live.js
// Every test works in a fresh folder under the OS temp folder, which it leaves there; nothing
// under ~/.gemini or the project's .claude/ is read or written.
'use strict';
const assert = require('assert');
const fs = require('fs');
const os = require('os');
const path = require('path');
const live = require('./agy-live.js');
const watch = require('./agy-watch.js');

let failures = 0;
const pending = [];
function test(name, fn) {
  const fail = (err) => { failures++; console.log('FAIL ' + name + ': ' + err.message); };
  try {
    const r = fn();
    if (r && typeof r.then === 'function') { pending.push(r.then(() => console.log('ok   ' + name), fail)); return; }
    console.log('ok   ' + name);
  } catch (err) { fail(err); }
}
const sleep = (ms) => new Promise((resolve) => setTimeout(resolve, ms));
const scratch = () => fs.mkdtempSync(path.join(os.tmpdir(), 'agy-live-test-'));
const BACKSLASH = String.fromCharCode(92);

// A transcript as the CLI writes it: one JSON line per step.
const user = (content, at = '2026-12-04T15:45:15Z') => ({ step_index: 0, source: 'USER_EXPLICIT', type: 'USER_INPUT', status: 'DONE', created_at: at, content });
const planner = (i, more = {}) => Object.assign({ step_index: i, source: 'MODEL', type: 'PLANNER_RESPONSE', status: 'DONE', created_at: '2026-12-04T15:46:00Z', model: 'gemini-test', input_tokens: 100, cache_read_tokens: 900, output_tokens: 10, thinking: `thinking ${i}`, tool_calls: [{ name: 'read_file', args: { Path: JSON.stringify(`C:${BACKSLASH}repo${BACKSLASH}suite${BACKSLASH}A.java`) } }] }, more);
const result = (i) => ({ step_index: i, source: 'MODEL', type: 'GENERIC', status: 'DONE', created_at: '2026-12-04T15:46:01Z', content: 'file text' });
const lines = (steps) => steps.map((s) => JSON.stringify(s) + '\n').join('');

function makeRun(brain, id, steps) {
  const file = live.transcriptOf(brain, id);
  fs.mkdirSync(path.dirname(file), { recursive: true });
  fs.writeFileSync(file, lines(steps));
  return file;
}

test('Tail: whole lines only, and a character cut in two by a read is put back together', () => {
  const dir = scratch();
  const file = path.join(dir, 't.jsonl');
  const bytes = Buffer.from(JSON.stringify({ a: 'caf' + String.fromCharCode(233) + ' ' + String.fromCodePoint(0x1F600) }) + '\n' + JSON.stringify({ b: 2 }) + '\n', 'utf8');
  const cutAt = bytes.indexOf(0xC3) + 1; // inside the two-byte letter
  fs.writeFileSync(file, bytes.subarray(0, cutAt));
  const tail = new live.Tail(file);
  assert.deepStrictEqual(tail.read(), [], 'half a line is not a line');
  fs.appendFileSync(file, bytes.subarray(cutAt, bytes.length - 3));
  const first = tail.read();
  assert.strictEqual(first.length, 1);
  assert.strictEqual(first[0].a, 'caf' + String.fromCharCode(233) + ' ' + String.fromCodePoint(0x1F600));
  fs.appendFileSync(file, bytes.subarray(bytes.length - 3));
  assert.deepStrictEqual(tail.read(), [{ b: 2 }]);
  assert.deepStrictEqual(tail.read(), [], 'nothing new, nothing read');
  fs.appendFileSync(file, 'not json\n');
  assert.deepStrictEqual(tail.read(), []);
  assert.strictEqual(tail.bad, 1, 'a line that is not JSON is counted, not thrown');
  assert.deepStrictEqual(new live.Tail(path.join(dir, 'missing.jsonl')).read(), []);
  // The file goes between the size check and the open: nothing read, nothing thrown, and the
  // next read picks the line up.
  fs.appendFileSync(file, JSON.stringify({ c: 3 }) + '\n');
  const open = fs.openSync;
  fs.openSync = () => { throw Object.assign(new Error('gone'), { code: 'ENOENT' }); };
  try { assert.deepStrictEqual(tail.read(), []); } finally { fs.openSync = open; }
  assert.deepStrictEqual(tail.read(), [{ c: 3 }]);
});

test('fold: counts turns and tool results, keeps the last 30 turns, and knows the answer turn', () => {
  const state = live.newState();
  assert.strictEqual(live.fold(state, user('<USER_REQUEST>hello'), 'C:/repo'), null);
  assert.strictEqual(state.brief, '<USER_REQUEST>hello');
  for (let i = 1; i <= 35; i++) {
    const turn = live.fold(state, planner(i, { input_tokens: i, cache_read_tokens: 1000 }), 'C:/repo');
    assert.strictEqual(turn.n, i);
    live.fold(state, result(100 + i), 'C:/repo');
  }
  assert.strictEqual(state.turns, 35);
  assert.strictEqual(state.toolResults, 35);
  assert.strictEqual(state.outputTokens, 350);
  assert.strictEqual(state.contextTokens, 1035, 'the last turn\'s input plus cache read');
  assert.strictEqual(state.steps.length, live.KEEP_TURNS);
  assert.strictEqual(state.steps[0].n, 6);
  assert.strictEqual(state.model, 'gemini-test');
  assert.deepStrictEqual(Object.keys(state.steps[0]), ['n', 'at', 'thinking', 'calls', 'says'], 'the feed\'s contract for a step');
  assert.deepStrictEqual(state.steps[0].calls, ['read_file suite/A.java'], 'the path lost its root and its second layer of JSON');
  assert.strictEqual(state.answered, false);
  live.fold(state, planner(99, { content: 'thinking aloud', tool_calls: [{ name: 'grep', args: { Query: '"x"', Path: '"C:/repo/suite"' } }] }), 'C:/repo');
  assert.strictEqual(state.answered, false, 'a turn that still calls a tool is not the answer');
  assert.deepStrictEqual(state.steps[state.steps.length - 1].calls, ['grep Query=x Path=suite'], 'two arguments are named, and each path loses the root');
  const last = live.fold(state, planner(100, { content: '# The answer', tool_calls: [], thinking: undefined }), 'C:/repo');
  assert.strictEqual(state.answered, true);
  assert.strictEqual(last.says, '# The answer');
  assert.strictEqual(last.thinking, '');
  for (const junk of [null, 'text', 7, { type: 'CHECKPOINT' }, {}]) assert.strictEqual(live.fold(state, junk, 'C:/repo'), null);
});

test('fold: long thinking, long answers and many calls are cut, and say so', () => {
  const state = live.newState();
  const calls = [];
  for (let i = 0; i < 20; i++) calls.push({ name: 'read_file', args: { Path: `"f${i}"` } });
  const turn = live.fold(state, planner(1, { thinking: 'x'.repeat(live.MAX_THINKING + 50), tool_calls: calls }), '');
  assert.ok(turn.thinking.endsWith(`[... cut at ${live.MAX_THINKING} characters]`));
  assert.strictEqual(turn.calls.length, live.MAX_CALLS + 1);
  assert.strictEqual(turn.calls[live.MAX_CALLS], '(+8 more)');
  const answer = live.fold(state, planner(2, { content: 'y'.repeat(live.MAX_SAYS + 1), tool_calls: [] }), '');
  assert.ok(answer.says.endsWith(`[... cut at ${live.MAX_SAYS} characters]`));
});

test('titleOf and handoffOf: the name comes from the brief copy the prompt names', () => {
  const dir = scratch();
  const brief = path.join(dir, '20261204T154510Z-critic-21384-brief.md');
  fs.writeFileSync(brief, 'intro line\r\n# A blind review\r\n\r\nbody\r\n');
  const prompt = `<USER_REQUEST>\nYou are a delegate.\n\nYour task is in the file ${brief}. Read it with your file viewer, then do it.`;
  assert.strictEqual(live.titleOf(prompt), 'A blind review');
  assert.deepStrictEqual(live.handoffOf(prompt), { key: '20261204T154510Z-critic-21384', role: 'critic' });
  assert.deepStrictEqual(live.handoffOf('...handoffs/20261204T154510Z-builder-brief.md.'), { key: '20261204T154510Z-builder', role: 'builder' });
  assert.strictEqual(live.handoffOf('no brief here'), null);
  assert.strictEqual(live.titleOf('<USER_REQUEST>\n# Its own heading\nmore'), 'Its own heading');
  assert.strictEqual(live.titleOf(`<USER_REQUEST>read ${path.join(dir, 'gone-brief.md')} now`).startsWith('read '), true, 'a missing copy falls back to the prompt\'s start');
});

test('safeNeedle: a plain stretch of the question, or nothing when too short to tell runs apart', () => {
  assert.strictEqual(live.safeNeedle('What do players say about "Create: Aeronautics" & its <airships>?'), 'What do players say about');
  assert.strictEqual(live.safeNeedle('"a" & <b>'), null);
  assert.strictEqual(live.safeNeedle(''), null);
});

test('findTranscript: the run whose prompt holds the needle, never an older or another run', () => {
  const brain = path.join(scratch(), 'brain');
  const old = makeRun(brain, 'old-run', [user('task in X-brief.md')]);
  const longAgo = new Date(Date.now() - 3600000);
  fs.utimesSync(old, longAgo, longAgo);
  makeRun(brain, 'other-run', [user('task in Y-brief.md')]);
  makeRun(brain, 'this-run', [user('task in X-brief.md'), planner(1)]);
  const since = Date.now() - 60000;
  assert.strictEqual(live.findTranscript(brain, 'X-brief.md', since).id, 'this-run');
  assert.strictEqual(live.findTranscript(brain, 'Y-brief.md', since).id, 'other-run');
  assert.strictEqual(live.findTranscript(brain, 'Z-brief.md', since), null);
  assert.strictEqual(live.findTranscript(brain, null, since), null);
  assert.strictEqual(live.findTranscript(path.join(brain, 'nowhere'), 'X-brief.md', since), null, 'no brain folder: nothing found, nothing thrown');
  assert.strictEqual(live.findTranscript(brain, 'X-brief.md', Date.now() + 60000), null, 'a run from before the start is not this run');
});

test('writeFeed: one statement a page can load, round trip, other runs kept, at most 5', () => {
  const file = path.join(scratch(), '.claude', 'agy-live.js');
  const entry = (key, startedMs, extra) => live.runEntry({ key, title: key, role: 'critic', model: 'm', startedMs }, live.newState(), extra);
  const t0 = Date.parse('2026-12-04T15:00:00Z');
  const text = live.writeFeed(file, entry('a', t0));
  assert.strictEqual(fs.readFileSync(file, 'utf8'), text);
  assert.ok(/^window\.agyLive = \{.*\};\n$/.test(text) && text.split('\n').length === 2, 'one statement on one line');
  const window = {};
  new Function('window', text)(window);
  assert.strictEqual(window.agyLive.format, 1);
  assert.deepStrictEqual(Object.keys(window.agyLive.runs[0]), ['key', 'conversation', 'title', 'role', 'model', 'started', 'beat', 'state', 'ended', 'result', 'seconds', 'turns', 'toolResults', 'contextTokens', 'outputTokens', 'steps'], 'the feed\'s contract for a run');
  assert.deepStrictEqual(live.parseFeed(text), window.agyLive);
  live.writeFeed(file, entry('b', t0 + 1000));
  live.writeFeed(file, entry('a', t0, { state: 'ended', result: 'SUCCESS' }));
  let feed = live.parseFeed(fs.readFileSync(file, 'utf8'));
  assert.deepStrictEqual(feed.runs.map((r) => r.key), ['b', 'a'], 'newest first, and a run is replaced, not repeated');
  assert.strictEqual(feed.runs[1].state, 'ended');
  for (let i = 0; i < 6; i++) live.writeFeed(file, entry(`n${i}`, t0 + 2000 + i));
  feed = live.parseFeed(fs.readFileSync(file, 'utf8'));
  assert.deepStrictEqual(feed.runs.map((r) => r.key), ['n5', 'n4', 'n3', 'n2', 'n1']);
  live.writeFeed(file, entry('late-old', t0 - 5000));
  feed = live.parseFeed(fs.readFileSync(file, 'utf8'));
  assert.strictEqual(feed.runs.length, 5);
  assert.ok(feed.runs.some((r) => r.key === 'late-old'), 'the run being written is never the one pushed out');
  assert.deepStrictEqual(fs.readdirSync(path.dirname(file)), ['agy-live.js'], 'no side file is left behind');
});

test('writeFeed: a feed that is not ours, or of another format, is replaced, never read as runs', () => {
  const file = path.join(scratch(), 'agy-live.js');
  const entry = live.runEntry({ key: 'a', startedMs: 0 }, live.newState());
  for (const junk of ['', 'garbage', 'window.agyLive = {"format":2,"runs":[{"key":"x"}]};', 'window.agyLive = {"format":1,"runs":"no"};', 'window.agyLive = {oops};']) {
    fs.writeFileSync(file, junk);
    assert.strictEqual(live.parseFeed(junk), null, junk);
    live.writeFeed(file, entry);
    assert.deepStrictEqual(live.parseFeed(fs.readFileSync(file, 'utf8')).runs.map((r) => r.key), ['a']);
  }
});

test('feedText: text a model wrote cannot close a script or open a tag, and reads back unchanged', () => {
  const state = live.newState();
  const nasty = '</script><script>alert(1)</script><img src=x onerror=alert(2)> line' + String.fromCharCode(0x2028) + 'sep';
  live.fold(state, planner(1, { thinking: nasty, content: nasty, tool_calls: [] }), '');
  const text = live.feedText({ format: 1, written: 'now', runs: [live.runEntry({ key: 'a', title: nasty, startedMs: 0 }, state)] });
  assert.strictEqual(text.includes('<'), false, 'no "<" survives in the file');
  const window = {};
  new Function('window', text)(window);
  assert.strictEqual(window.agyLive.runs[0].title, nasty);
  assert.strictEqual(window.agyLive.runs[0].steps[0].says, nasty);
  assert.strictEqual(live.parseFeed(text).runs[0].steps[0].thinking, nasty);
});

test('startFeed: finds the transcript when it appears, follows it, and writes the end', async () => {
  const dir = scratch();
  const brain = path.join(dir, 'brain');
  const feedFile = path.join(dir, '.claude', 'agy-live.js');
  const startedMs = Date.now();
  const feed = live.startFeed({ feedFile, brain, root: 'C:/repo', key: 'K', title: 'T', role: 'critic', model: 'gemini-x', needle: 'K-brief.md', startedMs, intervalMs: 30 });
  let now = live.parseFeed(fs.readFileSync(feedFile, 'utf8')).runs[0];
  assert.strictEqual(now.state, 'running');
  assert.strictEqual(now.conversation, null, 'written at once, before the CLI has made a transcript');
  assert.strictEqual(now.turns, 0);
  const file = makeRun(brain, 'conv-1', [user('task in K-brief.md'), planner(1), result(2)]);
  await sleep(150);
  now = live.parseFeed(fs.readFileSync(feedFile, 'utf8')).runs[0];
  assert.strictEqual(now.conversation, 'conv-1');
  assert.strictEqual(now.turns, 1);
  assert.strictEqual(now.toolResults, 1);
  assert.deepStrictEqual(now.steps[0].calls, ['read_file suite/A.java']);
  fs.appendFileSync(file, lines([planner(3, { content: 'the answer', tool_calls: [] })]));
  feed.stop('SUCCESS', 42);
  const end = live.parseFeed(fs.readFileSync(feedFile, 'utf8')).runs[0];
  assert.strictEqual(end.state, 'ended');
  assert.strictEqual(end.result, 'SUCCESS');
  assert.strictEqual(end.seconds, 42);
  assert.strictEqual(end.turns, 2, 'the stop reads what was written last');
  assert.strictEqual(end.steps[1].says, 'the answer');
  assert.ok(Date.parse(end.ended) >= startedMs);
  const frozen = fs.readFileSync(feedFile, 'utf8');
  await sleep(100);
  assert.strictEqual(fs.readFileSync(feedFile, 'utf8'), frozen, 'nothing is written after the stop');
});

test('the answer: the transcript\'s cut copy says it is cut, and the stop puts the whole answer in', async () => {
  const state = live.newState();
  const cut = live.fold(state, planner(1, { content: 'start ... end', tool_calls: [], truncated_fields: ['content'] }), '');
  assert.ok(cut.says.startsWith('start ... end\n[... the CLI\'s transcript keeps only the start and the end'), cut.says);
  assert.strictEqual(live.fold(state, planner(2, { content: 'short', tool_calls: [], truncated_fields: ['thinking'] }), '').says, 'short', 'only a cut answer is marked');

  const dir = scratch();
  const brain = path.join(dir, 'brain');
  const read = (file) => live.parseFeed(fs.readFileSync(file, 'utf8')).runs[0];
  const steps = [user('task in K-brief.md'), planner(1), result(2), planner(3, { content: 'start ... end', tool_calls: [], truncated_fields: ['content'] })];
  makeRun(brain, 'conv-1', steps);
  const whole = 'start, the middle the transcript dropped, end';
  const a = live.startFeed({ feedFile: path.join(dir, 'a.js'), brain, key: 'K', needle: 'K-brief.md', startedMs: Date.now() - 1000, intervalMs: 5000 });
  a.stop('SUCCESS', 9, `  ${whole}\n`);
  assert.strictEqual(read(path.join(dir, 'a.js')).steps[1].says, whole, 'the whole answer, trimmed, replaces the cut copy');
  assert.strictEqual(read(path.join(dir, 'a.js')).state, 'ended');
  const b = live.startFeed({ feedFile: path.join(dir, 'b.js'), brain, key: 'K', needle: 'K-brief.md', startedMs: Date.now() - 1000, intervalMs: 5000 });
  b.stop('SUCCESS', 9);
  assert.ok(read(path.join(dir, 'b.js')).steps[1].says.includes('keeps only the start and the end'), 'with no answer handed in, the cut copy stays, marked');
  for (const junk of ['', '   ', null, 7, { text: 'x' }]) {
    const c = live.startFeed({ feedFile: path.join(dir, 'c.js'), brain, key: 'K', needle: 'K-brief.md', startedMs: Date.now() - 1000, intervalMs: 5000 });
    c.stop('SUCCESS', 9, junk);
    assert.ok(read(path.join(dir, 'c.js')).steps[1].says.startsWith('start ... end'), `an answer of ${JSON.stringify(junk)} changes nothing`);
  }
  // A run that never answered (it timed out mid-work) gets no answer written onto its last turn.
  makeRun(brain, 'conv-2', [user('task in Q-brief.md'), planner(1)]);
  const d = live.startFeed({ feedFile: path.join(dir, 'd.js'), brain, key: 'Q', needle: 'Q-brief.md', startedMs: Date.now() - 1000, intervalMs: 5000 });
  d.stop('timed out', 9, 'text from somewhere');
  assert.strictEqual(read(path.join(dir, 'd.js')).steps[0].says, null);
  const long = live.startFeed({ feedFile: path.join(dir, 'e.js'), brain, key: 'K', needle: 'K-brief.md', startedMs: Date.now() - 1000, intervalMs: 5000 });
  long.stop('SUCCESS', 9, 'z'.repeat(live.MAX_SAYS + 10));
  assert.ok(read(path.join(dir, 'e.js')).steps[1].says.endsWith(`[... cut at ${live.MAX_SAYS} characters]`), 'the whole answer is capped too');
});

test('startFeed: nothing it meets may throw into the run', async () => {
  const dir = scratch();
  // The feed's folder cannot be made: a file sits where the folder should be.
  fs.writeFileSync(path.join(dir, 'blocked'), 'x');
  const a = live.startFeed({ feedFile: path.join(dir, 'blocked', 'agy-live.js'), brain: path.join(dir, 'no-brain'), key: 'K', needle: 'K-brief.md', intervalMs: 20 });
  await sleep(60);
  a.stop('error', 1);
  const b = live.startFeed(null);
  b.stop();
  const c = live.startFeed({ feedFile: path.join(dir, 'ok.js'), brain: path.join(dir, 'no-brain'), key: 'K2', needle: null, intervalMs: 20 });
  c.stop();
  assert.strictEqual(live.parseFeed(fs.readFileSync(path.join(dir, 'ok.js'), 'utf8')).runs[0].result, 'error', 'an end with no word given reads as an error');
});

test('resultWord: quota first, then a timeout, then the CLI\'s own word', () => {
  assert.strictEqual(live.resultWord({ error: { code: 'ETIMEDOUT' } }, { status: 'SUCCESS' }, { reset: 'x' }), 'quota');
  assert.strictEqual(live.resultWord({ error: { code: 'ETIMEDOUT' } }, null, null), 'timed out');
  assert.strictEqual(live.resultWord({}, { status: 'SUCCESS' }, null), 'SUCCESS');
  assert.strictEqual(live.resultWord({ error: { code: 'ENOENT' } }, null, null), 'error');
  assert.strictEqual(live.resultWord(null, null, null), 'error');
});

test('agy-watch: a turn prints its time, thinking and calls; a tool result prints nothing', () => {
  const state = live.newState();
  assert.strictEqual(watch.linesFor(state, user('<USER_REQUEST>\n# The job'), 'C:/repo')[0].endsWith('brief: The job'), true);
  const out = watch.linesFor(state, planner(5), 'C:/repo').join('\n');
  assert.ok(out.includes('turn 1 (step 5; context 1000 tokens, 10 written so far)'), out);
  assert.ok(out.includes('    thinking 5'));
  assert.ok(out.includes('  -> read_file suite/A.java'));
  assert.deepStrictEqual(watch.linesFor(state, result(6), 'C:/repo'), []);
  assert.strictEqual(state.toolResults, 1);
  assert.ok(watch.linesFor(state, { type: 'CHECKPOINT', created_at: 'x' }, 'C:/repo')[0].includes('checkpoint'));
  const answer = watch.linesFor(state, planner(7, { content: '| a | b |\n|---|---|', tool_calls: [] }), 'C:/repo').join('\n');
  assert.ok(answer.includes('  says:\n| a | b |\n|---|---|'), 'the answer is printed as written');
  assert.strictEqual(watch.wrap('word '.repeat(60), '  ').split('\n').every((l) => l.length <= 102), true);
});

Promise.all(pending).then(() => {
  console.log(failures ? `\n${failures} failed` : '\nall passed');
  process.exit(failures ? 1 : 0);
});
