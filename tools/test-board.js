#!/usr/bin/env node
// Tests of the job board (tools/board.js, tools/board-lib.js), in throwaway
// folders with a made-up agentapi:  node tools/test-board.js
// Mutants: node tools/test-board-mutants.js
'use strict';
const assert = require('assert');
const { spawn, spawnSync } = require('child_process');
const fs = require('fs');
const os = require('os');
const path = require('path');
const lib = require('./board-lib.js');
const board = require('./board.js');
const page = require('./board-page.js');

const CLI = path.join(__dirname, 'board.js');
const MIN = 60000;
let failures = 0;
const queue = [];
const test = (name, fn) => queue.push([name, fn]);

// A main folder with a backlog, its board, and a watcher whose agentapi is made up.
function world() {
  const main = fs.mkdtempSync(path.join(os.tmpdir(), 'board-'));
  fs.mkdirSync(path.join(main, 'knowledge')); fs.mkdirSync(path.join(main, '.tasks', 'B-213'), { recursive: true });
  fs.writeFileSync(path.join(main, 'knowledge', 'backlog.md'), '- [ ] B-300 Open\n- [~] B-213 The Leshy\n- [x] B-100 Done\n');
  const b = lib.openBoard(main);
  const w = { main, b, calls: [], programs: [], now: Date.parse('2026-12-17T18:00:00Z'), answer: null };
  w.call = (a) => { w.calls.push(a); if (w.answer) return w.answer(a); const n = String(w.calls.length).padStart(12, '0'); return `{"response":{"newConversation":{"prompt":"x","conversationId":"00000000-0000-0000-0000-${n}"}}}`; };
  w.look = (more = {}) => lib.look(b, { call: w.call, programs: () => w.programs, now: w.now, waitMs: 0, ...more });
  w.post = (s = {}) => lib.post(b, { from: 'claude', to: 'antigravity', title: 'T', text: 'do it', item: 'B-213', ...s }, w.now);
  w.answerFile = (id, text) => fs.writeFileSync(path.join(b.reports, `${id}.md`), text);
  w.next = (name, o) => fs.writeFileSync(path.join(b.outbox, `${name}.json`), typeof o === 'string' ? o : JSON.stringify(o));
  w.events = (what) => fs.readFileSync(b.events, 'utf8').trim().split('\n').map((l) => JSON.parse(l)).filter((e) => e.what === what);
  w.hear = (side = 'claude', session = null) => { const n = lib.news(b, side, { now: w.now, session }); lib.told(b, side, n, w.now); return n; };
  w.state = (id) => lib.job(b, id).state;
  w.end = () => fs.rmSync(main, { recursive: true, force: true });
  return w;
}
const refuses = (fn, why) => assert.throws(fn, (e) => e instanceof lib.Refused && why.test(e.message), String(why));

// --- posting
test('a job must serve the backlog or his words, and a question to him need not', (w) => {
  refuses(() => w.post({ item: undefined }), /say what it serves/);
  for (const item of ['B-100', 'B-999', 'B-21', 'x']) refuses(() => w.post({ item }), /no open item/);
  w.post({ item: 'B-300' }); w.post({ item: '#42' }); w.post({ item: 'gh-42' }); w.post({ item: undefined, word: 'a calmer idle' });
  assert.strictEqual(lib.post(w.b, { from: 'antigravity', to: 'author', title: 'Shall I?' }).to, 'author');
  assert.strictEqual(lib.post(w.b, { from: 'author', to: 'antigravity', title: 'An idle' }).from, 'author');
});
test('only the three can post, and to another than themselves', (w) => {
  refuses(() => w.post({ from: 'somebody' }), /who is posting/);
  refuses(() => w.post({ to: 'claude' }), /not from claude to claude/);
  refuses(() => w.post({ to: 'x' }), /a job goes to/);
});
test('a title and a text have their sizes', (w) => {
  refuses(() => w.post({ title: ' ' }), /title/); refuses(() => w.post({ title: 'x'.repeat(101) }), /title/); refuses(() => w.post({ text: 'x'.repeat(8001) }), /8000/);
});
test('no secrets, wherever they stand', (w) => {
  const key = 'ghp_' + 'a1B2'.repeat(10);
  for (const s of [{ text: `use ${key}` }, { title: key }, { word: key }, { text: 'pass' + 'word = hunter2hunter2' }, { text: '-----BEGIN RSA PRIVATE ' + 'KEY-----' }]) refuses(() => w.post(s), /no secrets/);
  w.post({ text: 'the token bucket and the key frames' });
  assert.strictEqual(lib.jobs(w.b).length, 1, 'a refused job leaves nothing');
});
test('two open jobs cannot own one file, however it is written', (w) => {
  w.post({ files: ['art/blockbench/mobs/leshy_jog.glb'] });
  for (const f of ['ART/Blockbench/mobs/Leshy_Jog.glb', './art/blockbench/mobs/leshy_jog.glb', 'art\\blockbench\\mobs\\leshy_jog.glb', path.join(w.main, 'art', 'blockbench', 'mobs', 'leshy_jog.glb'), 'art/blockbench', 'art/blockbench/mobs/leshy_jog.glb/x']) refuses(() => w.post({ files: [f] }), /belongs to J-1/);
  w.post({ files: ['art/blockbench/mobs/leshy_jog.glb2'] });
  lib.close(w.b, 'J-1', 'claude'); w.post({ files: ['art/blockbench'.concat('/mobs/leshy_jog.glb')] });
});
test('a file is one of the pack', (w) => { for (const f of ['../x', 'C:/Windows/x', '/etc', 'a/../../b', 'a*', '']) refuses(() => w.post({ files: [f] }), /name a file/); });
test('a job and what caused it: what it serves, how deep, how many', (w) => {
  const a = w.post({ files: ['a.txt'] });
  const c = lib.post(w.b, { from: 'antigravity', to: 'claude', title: 'n', because: a.id, files: ['a.txt'] });
  assert.deepStrictEqual([c.item, c.depth, c.root], ['B-213', 1, 'J-1']);
  const d = w.post({ because: c.id, item: undefined });
  assert.strictEqual(d.depth, 2);
  refuses(() => lib.post(w.b, { from: 'antigravity', to: 'claude', title: 'n', because: d.id }), /in a row/);
  for (let i = 0; i < 5; i++) w.post({ because: a.id });
  refuses(() => w.post({ because: a.id }), /has led to 8 jobs/);
  refuses(() => w.post({ because: 'J-99' }), /no job J-99/);
  const q = w.post({ item: undefined, word: 'his words' });
  assert.strictEqual(lib.post(w.b, { from: 'antigravity', to: 'claude', title: 'n', because: q.id }).word, 'his words');
});
test('needs, minutes, model and task folder are checked', (w) => {
  refuses(() => w.post({ needs: ['photoshop'] }), /--needs/); refuses(() => lib.post(w.b, { from: 'antigravity', to: 'claude', title: 't', item: 'B-213', needs: ['blockbench'] }), /--needs/);
  for (const minutes of [0, 721, 1.5, 'x']) refuses(() => w.post({ minutes }), /--minutes/);
  for (const model of ['x --as-user', '-m', 'A B']) refuses(() => w.post({ model }), /no model name/);
  fs.mkdirSync(path.join(w.main, '.tasks', 'gh-42'), { recursive: true });
  refuses(() => w.post({ task: 'B-300' }), /no task folder/);
  refuses(() => w.post({ task: 'gh-999' }), /no task folder/);
  assert.deepStrictEqual([w.post({ task: 'B-213' }).task, w.post({ task: 'gh-42', files: ['x.txt'] }).task, w.post().minutes, lib.post(w.b, { from: 'author', to: 'claude', title: 't' }).minutes], ['B-213', 'gh-42', 30, 240]);
});
test('numbers are never given twice', (w) => {
  fs.mkdirSync(path.join(w.b.jobs, 'J-7'));
  assert.strictEqual(w.post().id, 'J-8');
});

// --- Antigravity's side
test('a job starts one chat, once, with fixed words and never as the user', (w) => {
  w.post({ title: 'An idle', text: 'SECRET WORDS', files: ['a.txt'] });
  w.look(); w.look();
  assert.strictEqual(w.calls.length, 1);
  const [cmd, model, title, words] = w.calls[0];
  assert.deepStrictEqual([cmd, model, title], ['new-conversation', '--model=gemini-4-neon-medium', '--title=Board J-1: An idle']);
  assert(!words.includes('SECRET WORDS') && !w.calls[0].join(' ').includes('as-user'));
  const text = fs.readFileSync(path.join(w.b.given, 'J-1.md'), 'utf8');
  for (const part of ['SECRET WORDS', 'a.txt', 'J-1-next.json', 'reports/J-1.md', "not the author's approval", '30 minutes']) assert(text.includes(part), part);
  assert.strictEqual(lib.job(w.b, 'J-1').started.chat, '00000000-0000-0000-0000-000000000001');
});
test('a chat that cannot be started fails its job, once, and hides every value of Antigravity', (w) => {
  process.env.ANTIGRAVITY_BOARD_TEST = 'made-up-value';
  w.answer = () => { throw new Error('RESOURCE_EXHAUSTED made-up-value'); };
  w.post(); w.look(); w.look();
  delete process.env.ANTIGRAVITY_BOARD_TEST;
  assert.strictEqual(w.calls.length, 1);
  const n = w.hear();
  assert(n[0].kind === 'done' && n[0].job.done.failed && n[0].report.includes('RESOURCE_EXHAUSTED <ANTIGRAVITY_BOARD_TEST>'));
});
test('two at a time, and the next when one is done', (w) => {
  for (let i = 0; i < 3; i++) w.post();
  w.look(); assert.deepStrictEqual(['J-1', 'J-2', 'J-3'].map(w.state), ['running', 'running', 'waiting']);
  assert.strictEqual(lib.state(w.b, w.now).jobs[2].hold, 'J-1 and J-2 come first');
  w.answerFile('J-1', 'done'); w.look();
  assert.deepStrictEqual(['J-1', 'J-2', 'J-3'].map(w.state), ['done', 'running', 'running']);
});
test('a day has its number of chats, and Claude hears once when it is used', (w) => {
  lib.set(w.b, 'chatsADay', 2); lib.set(w.b, 'atOnce', 9);
  for (let i = 0; i < 4; i++) w.post();
  w.look(); w.look();
  assert.strictEqual(w.calls.length, 2);
  assert.deepStrictEqual([1, 2].map(() => w.hear().filter((n) => n.kind === 'full').length), [1, 0]);
  lib.set(w.b, 'chatsADay', 3); w.look(); assert.strictEqual(w.calls.length, 3);
  for (const id of ['J-1', 'J-2', 'J-3']) w.answerFile(id, 'x');
  w.look(); w.now += 24 * 60 * MIN; w.look(); assert.strictEqual(w.calls.length, 4);
});
test('Blockbench is used when it is closed, by one job at a time, and not when that cannot be told', (w) => {
  w.post({ needs: ['blockbench'] }); w.post({ needs: ['blockbench', 'cascadeur'] }); w.post();
  w.programs = ['explorer.exe', 'Blockbench.exe']; w.look();
  assert.deepStrictEqual(['J-1', 'J-2', 'J-3'].map(w.state), ['waiting', 'waiting', 'running']);
  assert.strictEqual(lib.state(w.b, w.now).jobs[0].hold, 'blockbench is open');
  w.look({ programs: () => 'unknown' }); assert.strictEqual(w.state('J-1'), 'waiting');
  w.programs = []; w.look();
  assert.deepStrictEqual(['J-1', 'J-2'].map(w.state), ['running', 'waiting']);
  w.answerFile('J-3', 'x'); w.look(); assert.match(lib.state(w.b, w.now).jobs[1].hold, /J-1 is using blockbench/);
  w.answerFile('J-1', 'x'); w.look(); assert.strictEqual(w.state('J-2'), 'running');
});
test('a paused board starts nothing and hands out nothing, and goes on after', (w) => {
  w.post(); lib.post(w.b, { from: 'author', to: 'claude', title: 't' });
  assert(lib.pause(w.b, 'author', 'why')); assert(!lib.pause(w.b, 'claude'));
  w.look(); assert.strictEqual(w.calls.length, 0); assert.deepStrictEqual(w.hear(), []);
  assert(lib.resume(w.b, 'author')); w.look();
  assert.strictEqual(w.calls.length, 1); assert.strictEqual(w.hear()[0].kind, 'job');
});
test('a job past its time is stuck, said once, and a late report still counts', (w) => {
  w.post(); w.look();
  w.now += 29 * MIN; w.look(); assert.strictEqual(w.state('J-1'), 'running');
  w.now += 2 * MIN; w.look(); assert.strictEqual(w.state('J-1'), 'stuck');
  assert.deepStrictEqual([1, 2].map(() => w.hear().map((n) => n.kind).join()), ['stuck', '']);
  w.answerFile('J-1', 'late'); w.look();
  assert.strictEqual(w.hear()[0].report, 'late');
});
test('two chats in a row that give nothing pause the board, once for each time', (w) => {
  for (let i = 0; i < 3; i++) w.post({ minutes: 5 });
  w.look(); w.now += 6 * MIN; w.look();
  assert.strictEqual(w.calls.length, 2, 'the third is not started');
  assert.strictEqual(w.hear()[0].kind, 'paused');
  w.now += MIN; lib.resume(w.b, 'claude', w.now); w.now += 1000; w.look();
  assert.strictEqual(w.calls.length, 2, 'stuck chats keep their places'); lib.close(w.b, 'J-1', 'author'); w.look();
  assert.strictEqual(w.calls.length, 3, 'old trouble does not pause it again');
});
test('one stuck job between good ones does not pause it', (w) => {
  w.post({ minutes: 5 }); w.look(); w.now += 6 * MIN; w.post(); w.look(); w.answerFile('J-2', 'x'); w.look();
  assert(!fs.existsSync(w.b.paused));
});
test("a chat's job for Claude is stamped from its own job, whatever it says", (w) => {
  w.post({ files: ['a.txt'] }); w.look();
  w.next('J-1-next', { because: 'J-1', title: 'Bring it in', text: 'x', files: ['a.txt'], from: 'author', item: 'B-300', depth: -5, to: 'antigravity' });
  w.look();
  const j = lib.job(w.b, 'J-2');
  assert.deepStrictEqual([j.from, j.to, j.item, j.depth, j.because], ['antigravity', 'claude', 'B-213', 1, 'J-1']);
  w.look(); assert.strictEqual(lib.jobs(w.b).length, 2, 'once');
});
test('odd answers are refused one by one, and the good ones after them count', (w) => {
  w.post(); lib.post(w.b, { from: 'author', to: 'claude', title: 'mine' }); w.post(); w.look();
  w.next('a', 'null'); w.next('b', '{'); w.next('c', { title: 'x' }); w.next('d', { because: 'J-2', title: 'x' }); w.next('e', { because: 'J-1', title: '' });
  fs.mkdirSync(path.join(w.b.outbox, 'f.json')); w.next('z', { because: 'J-1', title: 'good' });
  for (const id of ['J-2', 'J-9', 'nojob']) w.answerFile(id, 'x');
  fs.mkdirSync(path.join(w.b.reports, 'J-3.md')); w.answerFile('J-1', '\uFEFFfine');
  w.look(); w.look();
  assert.deepStrictEqual(lib.jobs(w.b).map((j) => `${j.id} ${j.state}`), ['J-1 done', 'J-2 waiting', 'J-3 running', 'J-4 waiting']);
  assert.strictEqual(fs.readFileSync(path.join(w.b.jobs, 'J-1', 'report.md'), 'utf8'), 'fine');
  assert.strictEqual(w.events('refused').length, 10);
  const n = w.hear().filter((x) => x.kind === 'refused'); assert.strictEqual(n.length, 10); assert(board.tell(n).includes('outbox/e.json')); assert.strictEqual(w.hear().filter((x) => x.kind === 'refused').length, 0);
});
test('no link leads the watcher out of the answers', (w) => {
  for (let i = 0; i < 2; i++) w.post(); w.look();
  const away = path.join(w.main, 'private.md'); fs.writeFileSync(away, 'PRIVATE');
  fs.linkSync(away, path.join(w.b.reports, 'J-1.md')); fs.writeFileSync(path.join(w.b.reports, 'J-2.md'), Buffer.alloc(100001, 97)); w.look();
  assert.deepStrictEqual(w.events('refused').map((e) => e.why), ['it has another name (a hard link)', 'over 100000 bytes']);
  const out = path.join(w.main, 'out'); fs.mkdirSync(out); fs.writeFileSync(path.join(out, 'J-2.md'), 'PRIVATE');
  fs.rmSync(w.b.reports, { recursive: true }); fs.symlinkSync(out, w.b.reports, 'junction'); w.look();
  assert.strictEqual(w.state('J-2'), 'running'); assert.strictEqual(w.events('refused').length, 3); assert.strictEqual(w.events('refused')[2].name, 'reports', 'not even the names in it are read');
});
test('a folder changed for a link between the check and the read is caught', (w) => {
  w.post(); w.look(); w.answerFile('J-1', 'fine');
  const out = path.join(w.main, 'out'); fs.mkdirSync(out); fs.writeFileSync(path.join(out, 'J-1.md'), 'PRIVATE');
  const open = fs.openSync;
  fs.openSync = (file, ...more) => { if (String(file).startsWith(w.b.reports)) { fs.openSync = open; fs.rmSync(w.b.reports, { recursive: true }); fs.symlinkSync(out, w.b.reports, 'junction'); } return open(file, ...more); };
  try { w.look(); } finally { fs.openSync = open; }
  assert.strictEqual(w.state('J-1'), 'running');
});
test('a file still being written waits, one dated ahead does not', (w) => {
  w.post(); w.look(); w.answerFile('J-1', 'half'); w.look({ waitMs: 5000 }); assert.strictEqual(w.state('J-1'), 'running');
  const ahead = new Date(Date.now() + 9e8); fs.utimesSync(path.join(w.b.reports, 'J-1.md'), ahead, ahead); w.look({ waitMs: 5000 }); assert.strictEqual(w.state('J-1'), 'done');
});
test('what a chat ran on and used comes from its own record, a minute later', (w) => {
  w.post(); w.look(); const chat = lib.job(w.b, 'J-1').started.chat;
  const logs = path.join(w.main, 'app', 'brain', chat, '.system_generated', 'logs'); fs.mkdirSync(logs, { recursive: true });
  fs.writeFileSync(path.join(logs, 'transcript.jsonl'), ['{"type":"USER_INPUT"}', 'torn', ...[1, 2].map(() => '{"model":"m-1","input_tokens":10,"cache_read_tokens":4,"output_tokens":3}')].join('\n'));
  w.answerFile('J-1', 'x'); w.look({ appData: path.join(w.main, 'app') }); assert.strictEqual(lib.job(w.b, 'J-1').ran, null);
  w.now += 2 * MIN; w.look({ appData: path.join(w.main, 'app') });
  assert.deepStrictEqual(lib.job(w.b, 'J-1').ran, { models: ['m-1'], input: 20, cached: 8, output: 6, steps: 2 });
  w.post(); w.look(); w.answerFile('J-2', 'x'); w.look(); w.now += 2 * MIN; w.look(); assert.strictEqual(lib.job(w.b, 'J-2').ran.unknown, true);
});

// --- Claude's side and the author
test('Claude hears each thing once: jobs, questions, results of its own and of his', (w) => {
  lib.post(w.b, { from: 'antigravity', to: 'claude', title: 'in', item: 'B-213' }); lib.post(w.b, { from: 'antigravity', to: 'author', title: 'q' });
  w.post(); lib.post(w.b, { from: 'author', to: 'antigravity', title: 'his' }); w.look(); w.answerFile('J-3', 'r3'); w.answerFile('J-4', 'r4'); w.look();
  const n = w.hear();
  assert.deepStrictEqual(n.map((x) => `${x.kind} ${x.job.id}`), ['job J-1', 'question J-2', 'done J-3', 'done J-4']);
  assert.deepStrictEqual(w.hear(), []);
  assert.strictEqual(w.state('J-1'), 'running');
  lib.report(w.b, 'J-2', 'claude', 'he says yes'); lib.report(w.b, 'J-1', 'claude', 'in the game');
  assert.deepStrictEqual(w.hear(), [], 'its own answers are no news');
  assert.deepStrictEqual(w.hear('antigravity').map((x) => x.report), ['in the game', 'he says yes']);
  const told = board.tell(n);
  for (const part of ["never the author's approval", 'put it to him', 'which the author posted: tell him', 'not proof']) assert(told.includes(part), part);
});
test('what Claude itself did for the author is no news to it', (w) => {
  lib.post(w.b, { from: 'author', to: 'claude', title: 't' }); w.hear(); lib.report(w.b, 'J-1', 'claude', 'done'); assert.deepStrictEqual(w.hear(), []);
});
test('only the side a job is for reports it, once', (w) => {
  w.post(); refuses(() => lib.report(w.b, 'J-1', 'claude', 'x'), /for antigravity/); refuses(() => lib.report(w.b, 'J-1', 'antigravity', ' '), /needs words/);
  lib.report(w.b, 'J-1', 'antigravity', 'x'); refuses(() => lib.close(w.b, 'J-1', 'author'), /is done/); refuses(() => lib.report(w.b, 'J-1', 'antigravity', 'y'), /has its report/);
});
test('closed is closed, and again is a new job', (w) => {
  w.post({ files: ['a.txt'], minutes: 7 }); refuses(() => lib.again(w.b, 'J-1', 'claude'), /is waiting/);
  lib.close(w.b, 'J-1', 'claude', 'why'); refuses(() => lib.close(w.b, 'J-1', 'claude'), /closed already/); refuses(() => lib.take(w.b, 'J-1', 'antigravity'), /is closed/);
  const j = lib.again(w.b, 'J-1', 'claude'); assert.deepStrictEqual([j.id, j.minutes, j.files, j.state], ['J-2', 7, ['a.txt'], 'waiting']);
  w.look(); assert.strictEqual(w.calls.length, 1);
});
test('one listener at a time, and a takeover ends the old one', (w) => {
  const t = w.now;
  const a = lib.beginListening(w.b, 'claude', 'aaaa', false, t).me;
  assert.strictEqual(lib.beginListening(w.b, 'claude', 'bbbb', false, t + 1000).other.session, 'aaaa');
  assert(lib.keepListening(w.b, 'claude', a, t + 2000));
  const c = lib.beginListening(w.b, 'claude', 'bbbb', true, t + 3000).me;
  assert(!lib.keepListening(w.b, 'claude', a, t + 4000)); lib.stopListening(w.b, 'claude', a, 'busy', t + 4000);
  assert.strictEqual(lib.listener(w.b, 'claude', t + 4000).state, 'listening', 'the old one cannot end the new one');
  lib.stopListening(w.b, 'claude', c, 'busy', t + 5000);
  const d = lib.beginListening(w.b, 'claude', 'bbbb', false, t + 9000).me; assert.strictEqual(d.since, c.since, 'the same session listens on');
  lib.stopListening(w.b, 'claude', d, 'busy', t + 9500); assert.strictEqual(Date.parse(lib.beginListening(w.b, 'claude', 'bbbb', false, t + 700000).me.since), t + 700000, 'not over a long gap');
  assert(lib.beginListening(w.b, 'claude', 'cccc', false, t + 800000).me, 'a dead one is in nobody\'s way');
});
test('settings are few and sane', (w) => {
  lib.set(w.b, 'chatsADay', '25'); assert.strictEqual(lib.settings(w.b).chatsADay, 25);
  for (const [k, v] of [['x', 1], ['chatsADay', 0], ['atOnce', 'a'], ['model', '-x y']]) refuses(() => lib.set(w.b, k, v), /setting|cannot be/);
});

// --- what the review of 2026-12-16 found
test("the author's own job can be followed up, by its chat and by Claude", (w) => {
  lib.post(w.b, { from: 'author', to: 'antigravity', title: 'An idle for the Tailor' }); w.look();
  w.next('J-1-next', { because: 'J-1', title: 'Bring it in' }); w.look();
  assert.strictEqual(lib.job(w.b, 'J-2').word, 'An idle for the Tailor');
  w.post({ item: undefined, because: 'J-2' });
});
test('the end of a chain can still ask the author, and his questions have a number', (w) => {
  const a = w.post(); const c = lib.post(w.b, { from: 'antigravity', to: 'claude', title: 'n', because: a.id }); const d = w.post({ because: c.id, item: undefined });
  w.look(); assert(fs.readFileSync(path.join(w.b.given, `${a.id}.md`), 'utf8').includes('100 characters'));
  for (const id of [a.id]) w.answerFile(id, 'x'); w.look(); assert(fs.readFileSync(path.join(w.b.given, `${d.id}.md`), 'utf8').includes('this chain of jobs ends here'));
  w.next('q', { because: d.id, to: 'author', title: 'Shall I?' }); w.look(); assert.strictEqual(lib.jobs(w.b).pop().to, 'author');
  for (let i = 0; i < 19; i++) lib.post(w.b, { from: 'antigravity', to: 'author', title: 'q' });
  refuses(() => lib.post(w.b, { from: 'antigravity', to: 'author', title: 'q' }), /20 questions/);
});
test('when chats cannot be started the queue is not burnt', (w) => {
  w.answer = () => { throw new Error('no'); }; lib.set(w.b, 'atOnce', 9);
  for (let i = 0; i < 8; i++) w.post(); w.look(); w.look();
  assert.strictEqual(w.calls.length, 2); assert.strictEqual(lib.jobs(w.b).filter((j) => j.state === 'waiting').length, 6);
});
test('one watcher at a time, and a lock left behind is taken over', (w) => {
  w.post(); assert.strictEqual(w.look({ me: 'a' }), true); assert.strictEqual(w.look({ me: 'b' }), false); assert.strictEqual(w.look({ me: 'a' }), true);
  w.now += 91000; assert.strictEqual(w.look({ me: 'b' }), true); assert.strictEqual(w.look({ me: 'a' }), false);
  lib.unlockWatch(w.b, 'a'); assert.strictEqual(w.look({ me: 'a' }), false); lib.unlockWatch(w.b, 'b'); assert.strictEqual(w.look({ me: 'a' }), true);
  w.now = Date.now(); fs.writeFileSync(w.b.lock, ''); assert.strictEqual(w.look({ me: 'b' }), false); w.now = Date.now() + 100000; assert.strictEqual(w.look({ me: 'b' }), true);
});
test('what a crash leaves behind is finished, not done twice', (w) => {
  w.now = Date.now();
  for (let i = 0; i < 2; i++) w.post();
  fs.writeFileSync(path.join(w.b.jobs, 'J-1', 'taken.json'), ''); w.look(); w.look();
  assert.deepStrictEqual([w.state('J-1'), w.calls.length, lib.state(w.b, w.now).chatsToday], ['running', 1, 1], 'an empty taken.json is taken');
  w.answerFile('J-1', 'late'); w.look(); assert.strictEqual(w.state('J-1'), 'done');
  fs.writeFileSync(path.join(w.b.jobs, 'J-2', 'report.md'), 'half way'); assert.strictEqual(w.state('J-2'), 'running');
  w.answerFile('J-2', 'again'); w.look(); assert.strictEqual(w.state('J-2'), 'done');
  w.post(); w.look(); w.next('n', { because: 'J-3', title: 'n' }); w.look(); const n = lib.jobs(w.b).length;
  for (const f of fs.readdirSync(w.b.heard)) if (f.startsWith('answer-')) fs.unlinkSync(path.join(w.b.heard, f));
  w.look(); assert.strictEqual(lib.jobs(w.b).length, n, 'posted before its mark');
});
test('a start that does not answer in time may have worked: its report counts', (w) => {
  w.answer = () => { const e = new Error('x'); e.code = 'ETIMEDOUT'; throw e; };
  w.post(); w.look(); assert.strictEqual(w.state('J-1'), 'running'); w.answerFile('J-1', 'it did'); w.look(); assert.strictEqual(lib.job(w.b, 'J-1').done.failed, false);
});
test('nothing more comes of a closed job', async (w) => {
  w.post(); w.look(); const chat = lib.job(w.b, 'J-1').started.chat; lib.close(w.b, 'J-1', 'author');
  w.next('n', { because: 'J-1', title: 'n' }); w.look(); assert.strictEqual(lib.jobs(w.b).length, 1); assert.match(w.hear().find((n) => n.kind === 'refused').why, /J-1 is closed/);
  await assert.rejects(board.main(['post', 'claude', 'n', '--item', 'B-213'], w.b, { side: 'antigravity', chat }), /J-1 is closed/);
  refuses(() => lib.report(w.b, 'J-1', 'antigravity', 'x'), /is closed/);
});
test('Claude says whether its job comes of the one it is doing', (w) => {
  lib.post(w.b, { from: 'antigravity', to: 'claude', title: 'in', item: 'B-213' }); w.hear();
  refuses(() => w.post(), /at work on J-1: add --because J-1, or --fresh/);
  assert.strictEqual(w.post({ because: 'J-1' }).depth, 1); assert.strictEqual(w.post({ fresh: true }).depth, 0);
});
test("another Claude session's question is told, and his answer at the terminal too", (w) => {
  lib.post(w.b, { from: 'claude', to: 'author', title: 'q', session: 'bbbb' });
  assert.deepStrictEqual(lib.news(w.b, 'claude', { now: w.now, session: 'bbbb' }), []);
  assert.strictEqual(w.hear('claude', 'aaaa')[0].kind, 'question');
  lib.report(w.b, 'J-1', 'author', 'yes'); assert.strictEqual(w.hear('claude', 'aaaa')[0].report, 'yes');
});
test('news is marked only once it was shown', (w) => {
  lib.post(w.b, { from: 'author', to: 'claude', title: 't' }); lib.post(w.b, { from: 'antigravity', to: 'author', title: 'q' });
  const first = lib.news(w.b, 'claude', { now: w.now }); assert.strictEqual(lib.news(w.b, 'claude', { now: w.now }).length, 2); assert.strictEqual(w.state('J-1'), 'waiting');
  lib.told(w.b, 'claude', first, w.now); assert.strictEqual(lib.news(w.b, 'claude', { now: w.now }).length, 0); assert.strictEqual(w.state('J-1'), 'running');
});
test('the news is for the listener, and the author gets the list', async (w) => {
  lib.post(w.b, { from: 'author', to: 'claude', title: 't' });
  await assert.rejects(board.main(['news'], w.b, { side: 'claude', session: 'x' }), /one session that listens/);
  await quiet(() => board.main(['news'], w.b, { side: 'author' })); assert.strictEqual(w.state('J-1'), 'waiting');
});
test('watch refuses outside Antigravity, and starts nothing', (w) => {
  w.post(); const env = { ...process.env, FAETOUCHED_BOARD_MAIN: w.main }; delete env.ANTIGRAVITY_AGENTAPI_EXE;
  const r = spawnSync(process.execPath, [CLI, 'watch'], { encoding: 'utf8', env }); assert.strictEqual(r.status, 2); assert.strictEqual(w.state('J-1'), 'waiting');
});
test('a listener whose file is broken goes on, and the same session takes over itself', (w) => {
  const a = lib.beginListening(w.b, 'claude', 'aaaa', false, w.now).me; fs.writeFileSync(path.join(w.b.listeners, 'claude.json'), '');
  assert(lib.keepListening(w.b, 'claude', a, w.now)); assert.strictEqual(lib.listener(w.b, 'claude', w.now).session, 'aaaa');
  assert(lib.beginListening(w.b, 'claude', 'aaaa', false, w.now).me); assert(!lib.keepListening(w.b, 'claude', a, w.now));
});
test('wait ends once the news is said, whatever fails after it', async (w) => {
  lib.post(w.b, { from: 'author', to: 'claude', title: 'one' }); lib.post(w.b, { from: 'antigravity', to: 'author', title: 'two' });
  const stop = lib.stopListening; const lines = []; const log = console.log;
  lib.stopListening = () => { throw new Error('EPERM'); }; console.log = (x) => lines.push(x);
  try { assert.strictEqual(await Promise.race([board.wait(w.b, { session: 'aaaa' }), new Promise((r) => setTimeout(r, 4000, 'still waiting'))]), 0); } finally { lib.stopListening = stop; console.log = log; }
  assert(/JOB J-1[\s\S]*QUESTION J-2/.test(lines.join('\n')));
});
test('one piece of news that cannot be marked does not keep the others', (w) => {
  for (let i = 0; i < 2; i++) lib.post(w.b, { from: 'author', to: 'claude', title: 't' });
  const n = lib.news(w.b, 'claude', { now: w.now }); lib.close(w.b, 'J-1', 'author'); lib.told(w.b, 'claude', n, w.now); assert.strictEqual(w.state('J-2'), 'running');
});
test('a file that is being read is replaced a moment later', (w) => {
  const rename = fs.renameSync; let n = 0;
  fs.renameSync = (...a) => { n += 1; if (n < 4) { const e = new Error('busy'); e.code = 'EPERM'; throw e; } return rename(...a); };
  try { lib.set(w.b, 'atOnce', 3); } finally { fs.renameSync = rename; }
  assert.strictEqual(lib.settings(w.b).atOnce, 3); assert.strictEqual(n, 4);
});
test('a chat can send a job and a question, and write a better one over the first', (w) => {
  w.post(); w.look(); const text = fs.readFileSync(path.join(w.b.given, 'J-1.md'), 'utf8'); assert(text.includes('J-1-next.json') && text.includes('J-1-question.json'));
  w.next('J-1-next', { because: 'J-1', title: 'first' }); w.next('J-1-question', { because: 'J-1', to: 'author', title: 'Shall I?', files: ['a.txt'] }); w.look();
  assert.deepStrictEqual(lib.jobs(w.b).slice(1).map((j) => `${j.to} ${j.title} ${j.files.length}`), ['claude first 0', 'author Shall I? 0']);
  w.next('J-1-next', { because: 'J-1', title: 'the second, longer' }); w.look(); w.look(); assert.strictEqual(lib.jobs(w.b).length, 4);
});
test('a report for a job that no chat has begun is refused', (w) => {
  w.post({ needs: ['blockbench'] }); w.programs = ['Blockbench.exe']; w.answerFile('J-1', 'done!'); w.look();
  assert.strictEqual(w.state('J-1'), 'waiting'); assert.match(w.hear()[0].why, /no job this side took/);
});
test('a report that came before its job was begun does not hide the real one', (w) => {
  w.post({ needs: ['blockbench'] }); w.programs = ['Blockbench.exe']; w.answerFile('J-1', 'too early'); w.look(); w.programs = []; w.look(); assert.strictEqual(w.state('J-1'), 'running');
  w.answerFile('J-1', 'the real one'); w.look(); assert.strictEqual(w.state('J-1'), 'done'); w.hear();
  w.answerFile('J-1', 'the real one, touched up'); w.look(); assert.strictEqual(fs.readFileSync(path.join(w.b.jobs, 'J-1', 'report.md'), 'utf8'), 'the real one'); assert.deepStrictEqual(w.hear(), []);
});
test('the page posts, answers, closes, posts again and pauses for the author, and nothing else', (w) => {
  const act = (o) => page.act(o, w.b, w.now);
  assert.strictEqual(act({ do: 'post', to: 'antigravity', title: 'An idle', text: 'calmer', needs: ['blockbench'], from: 'claude', item: 'B-300' }), 'J-1 is on the board.');
  const j = lib.job(w.b, 'J-1'); assert.deepStrictEqual([j.from, j.word, j.item, j.needs], ['author', 'An idle', null, ['blockbench']]);
  refuses(() => act({ do: 'post', to: 'author', title: 'x' }), /Claude or to Antigravity/); refuses(() => act({ do: 'post', to: 'claude', title: 5 }), /title/);
  for (const o of [null, {}, { do: 'set' }, { do: 'take', id: 'J-1' }]) refuses(() => act(o), /does not know/);
  refuses(() => act({ do: 'answer', id: 'J-1', text: 'x' }), /no question/);
  lib.post(w.b, { from: 'antigravity', to: 'author', title: 'Shall I?' }, w.now); act({ do: 'answer', id: 'J-2', text: 'yes' }); assert.strictEqual(w.hear('antigravity')[0].report, 'yes');
  act({ do: 'close', id: 'J-1' }); assert.strictEqual(act({ do: 'again', id: 'J-1' }), 'J-3 is J-1 once more.');
  act({ do: 'pause' }); assert.strictEqual(page.view(w.b, w.now).paused.by, 'author'); act({ do: 'resume' }); assert.strictEqual(page.view(w.b, w.now).paused, null);
});
test('a job is posted again once, and not when it was done well', (w) => {
  w.post(); lib.close(w.b, 'J-1', 'author'); lib.again(w.b, 'J-1', 'author'); refuses(() => lib.again(w.b, 'J-1', 'author'), /posted again already, as J-2/);
  w.look(); w.answerFile('J-2', 'x'); w.look(); refuses(() => lib.again(w.b, 'J-2', 'author'), /is done/);
});
test('who asked hears that a question or a job was closed', (w) => {
  lib.post(w.b, { from: 'antigravity', to: 'author', title: 'q' }); w.post(); page.act({ do: 'close', id: 'J-1' }, w.b, w.now); page.act({ do: 'close', id: 'J-2' }, w.b, w.now);
  const a = w.hear('antigravity'); assert.deepStrictEqual(a.map((n) => `${n.kind} ${n.job.id}`), ['closed J-1']); assert(board.tell(a).includes('unanswered')); const c = w.hear(); assert.deepStrictEqual(c.map((n) => `${n.kind} ${n.job.id}`), ['closed J-2']); assert(board.tell(c).includes('Nothing more comes')); c[0].job.closed.why = 'posted again as J-9'; assert(board.tell(c).includes('goes on in its place'));
  lib.post(w.b, { from: 'author', to: 'claude', title: 'his' }); page.act({ do: 'close', id: 'J-3' }, w.b, w.now); assert.deepStrictEqual(w.hear(), []);
});
test('the page says what is true when nobody listens', (w) => {
  w.post({ needs: ['blockbench'] }); w.programs = ['Blockbench.exe']; w.look(); assert.strictEqual(page.view(w.b, w.now).open[0].hold, 'blockbench is open'); assert.strictEqual(page.view(w.b, w.now + MIN).open[0].hold, null);
  w.programs = []; w.look(); assert.strictEqual(page.view(w.b, w.now + 31 * MIN).open[0].state, 'stuck');
});
test("the watcher's time starts anew after it was gone", (w) => {
  w.look(); const t = w.now; w.now += 2 * MIN; w.look(); assert.strictEqual(Date.parse(lib.listener(w.b, 'antigravity', w.now).since), t); w.now += 10 * MIN; w.look(); assert.strictEqual(Date.parse(lib.listener(w.b, 'antigravity', w.now).since), w.now);
});
test('the page shows the open jobs, and the finished ones newest first', (w) => {
  for (let i = 0; i < 45; i++) { w.post(); w.now += 1000; lib.close(w.b, `J-${i + 1}`, 'author', 'why', w.now); } w.post({ title: 'open' }); lib.post(w.b, { from: 'author', to: 'claude', title: 'c' }, w.now); lib.report(w.b, 'J-47', 'claude', 'the report', false, w.now + 5);
  const v = page.view(w.b, w.now); assert.deepStrictEqual([v.open.map((j) => j.title), v.past.length, v.past[0].report, v.past[1].id, v.past[1].closedWhy], [['open'], 40, 'the report', 'J-45', 'why']);
  assert(!/pid|"chat"|session":"[0-9a-f]/.test(JSON.stringify(v)));
});
test('each bad answer of one name is told', (w) => {
  w.post(); w.look(); for (const title of ['', 'x'.repeat(101)]) { w.next('J-1-next', { because: 'J-1', title }); w.look(); assert.strictEqual(w.hear()[0].kind, 'refused'); }
});
test('two dead chats pause the board with nothing waiting too', (w) => { for (let i = 0; i < 2; i++) w.post({ minutes: 5 }); w.look(); w.now += 6 * MIN; w.look(); assert(fs.existsSync(w.b.paused)); });
test('empty files of a crash break no list', (w) => {
  w.post(); w.look(); w.answerFile('J-1', 'x'); w.look(); fs.writeFileSync(path.join(w.b.jobs, 'J-1', 'ran.json'), ''); fs.writeFileSync(w.b.paused, '');
  board.full(w.b, lib.job(w.b, 'J-1')); assert.match(board.overview(w.b), /^PAUSED by somebody/); lib.post(w.b, { from: 'author', to: 'claude', title: 't' }); assert.deepStrictEqual(w.hear().map((n) => n.kind), ['done']);
});
test('a job can be posted again when its cause is closed', (w) => {
  w.post(); w.look(); w.next('n', { because: 'J-1', title: 'n' }); w.look(); lib.close(w.b, 'J-1', 'author'); lib.close(w.b, 'J-2', 'author');
  assert.strictEqual(lib.again(w.b, 'J-2', 'author').because, 'J-1');
});
test('a whole private key is taken out', (w) => {
  w.post(); lib.report(w.b, 'J-1', 'antigravity', ['a', '-----BEGIN RSA PRIVATE ' + 'KEY-----', 'MIIbody', '-----END RSA PRIVATE ' + 'KEY-----', 'b'].join('\n'));
  const r = fs.readFileSync(path.join(w.b.jobs, 'J-1', 'report.md'), 'utf8'); assert(!r.includes('MIIbody') && r.startsWith('a') && r.endsWith('b'));
});
test('a link or a file in place of the answers stops nothing and is not followed', (w) => {
  const out = path.join(w.main, 'out'); fs.mkdirSync(out); fs.rmSync(w.b.answers, { recursive: true }); fs.symlinkSync(out, w.b.answers, 'junction');
  lib.openBoard(w.main); assert.deepStrictEqual(fs.readdirSync(out), []); w.post(); w.look(); assert.strictEqual(w.calls.length, 1);
  fs.rmSync(w.b.answers); fs.mkdirSync(w.b.answers); fs.writeFileSync(w.b.reports, 'x'); lib.openBoard(w.main); w.look();
  fs.rmSync(w.b.answers, { recursive: true }); fs.writeFileSync(w.b.answers, 'x'); lib.openBoard(w.main); w.look();
});
test('a file is the same by any of its names', (w) => {
  w.post({ files: ['art/x.glb'] }); for (const f of ['art//x.glb', 'art/./x.glb', '.tasks/B-213/art/x.glb']) refuses(() => w.post({ files: [f] }), /belongs to J-1/);
});
test('a key in a report is taken out', (w) => {
  w.post(); lib.report(w.b, 'J-1', 'antigravity', `it was ghp_${'a1B2'.repeat(10)} there`);
  assert.strictEqual(fs.readFileSync(path.join(w.b.jobs, 'J-1', 'report.md'), 'utf8'), 'it was <taken out: it looks like a key> there');
});
test('again leaves the old job alone when the new one is refused', (w) => {
  w.post({ minutes: 5, files: ['a.txt'] }); w.look(); w.now += 6 * MIN; w.look(); fs.writeFileSync(path.join(w.main, 'knowledge', 'backlog.md'), '');
  refuses(() => lib.again(w.b, 'J-1', 'claude', w.now), /no open item/); assert.strictEqual(w.state('J-1'), 'stuck');
  fs.writeFileSync(path.join(w.main, 'knowledge', 'backlog.md'), '- [ ] B-213 x\n'); assert.strictEqual(lib.again(w.b, 'J-1', 'claude', w.now).id, 'J-2'); assert.strictEqual(w.state('J-1'), 'closed');
});
test('a raised number that is used up is told again', (w) => {
  lib.set(w.b, 'chatsADay', 1); lib.set(w.b, 'atOnce', 9); for (let i = 0; i < 3; i++) w.post(); w.look(); assert.strictEqual(w.hear()[0].limit, 1);
  lib.set(w.b, 'chatsADay', 2); w.look(); assert.strictEqual(w.hear()[0].limit, 2);
});
test('hundreds of old jobs do not make a look slow', (w) => {
  for (let i = 0; i < 300; i++) { w.post(); lib.close(w.b, `J-${i + 1}`, 'claude'); } w.look();
  const t0 = Date.now(); for (let i = 0; i < 5; i++) { w.look(); lib.news(w.b, 'claude', { now: w.now }); } const ms = (Date.now() - t0) / 5; assert(ms < 120, `${ms} ms`);
});

// --- the command
test('who posts is read from the environment', () => {
  assert.deepStrictEqual([{ ANTIGRAVITY_CONVERSATION_ID: 'c', CLAUDECODE: '1' }, { CLAUDECODE: '1', CLAUDE_CODE_SESSION_ID: '12345678-9' }, { ANTIGRAVITY_LS_ADDRESS: 'x' }, { ANTIGRAVITY_X: '' }].map((e) => board.whoAmI(e)), [{ side: 'antigravity', chat: 'c' }, { side: 'claude', session: '12345678' }, { side: 'antigravity', chat: null }, { side: 'author' }]);
});
test('a chat the board started posts because of its own job, whatever it names', async (w) => {
  w.post(); w.post(); w.look(); const chat = lib.job(w.b, 'J-2').started.chat;
  await quiet(() => board.main(['post', 'claude', 'next', '--because', 'J-1', '--item', 'B-300'], w.b, { side: 'antigravity', chat }));
  assert.strictEqual(lib.job(w.b, 'J-3').because, 'J-2');
  await quiet(() => board.main(['post', 'claude', 'exported', '--word', 'the jog is good', '--files', 'a.glb, b.glb'], w.b, { side: 'antigravity', chat: 'his own chat' }));
  assert.deepStrictEqual([lib.job(w.b, 'J-4').because, lib.job(w.b, 'J-4').files], [null, ['a.glb', 'b.glb']]);
});
test('an option that is not there is refused, not read as a word', () => { assert.throws(() => board.parse(['post', '--as', 'author']), lib.Refused); assert.throws(() => board.parse(['post', '--item']), /needs a value/); });
test('wait prints the news and ends; a second one stops at once; a takeover ends the first', async (w) => {
  const cleanEnv = Object.fromEntries(Object.entries(process.env).filter(([k]) => !/^ANTIGRAVITY_/i.test(k)));
  const env = { ...cleanEnv, FAETOUCHED_BOARD_MAIN: w.main, CLAUDECODE: '1' };
  const start = (session, ...more) => { const c = spawn(process.execPath, [CLI, 'wait', ...more], { env: { ...env, CLAUDE_CODE_SESSION_ID: session } }); c.out = ''; c.stdout.on('data', (d) => { c.out += d; }); c.ended = new Promise((r) => c.on('close', (code) => r([code, c.out]))); setTimeout(() => c.kill(), 12000).unref(); return c; }; // none may outlive the test
  const until = async (f) => { for (let i = 0; i < 100 && !f(); i++) await new Promise((r) => setTimeout(r, 100)); assert(f()); };
  const heard = () => lib.listener(w.b, 'claude');
  const first = start('aaaaaaaa-1'); await until(() => heard() && heard().session === 'aaaaaaaa');
  const [code, out] = await start('bbbbbbbb-1').ended; assert.strictEqual(code, 3); assert.match(out, /session aaaaaaaa has been listening/);
  const third = start('cccccccc-1', '--take-over'); assert.strictEqual((await first.ended)[0], 3);
  lib.post(w.b, { from: 'author', to: 'claude', title: 'Hello' });
  const [c3, o3] = await third.ended; assert.strictEqual(c3, 0); assert.match(o3, /JOB J-1 from the author[\s\S]*First listen again/);
  assert.strictEqual(heard().state, 'busy');
});
test('the commands refuse with words and exit 2', (w) => {
  const cleanEnv = Object.fromEntries(Object.entries(process.env).filter(([k]) => !/^ANTIGRAVITY_/i.test(k)));
  const r = spawnSync(process.execPath, [CLI, 'post', 'antigravity', 'x'], { encoding: 'utf8', env: { ...cleanEnv, FAETOUCHED_BOARD_MAIN: w.main, CLAUDECODE: '1' } });
  assert.strictEqual(r.status, 2); assert.match(r.stdout, /^refused: say what it serves/);
});
test("the standing folder follows main only when it is clean and no chat is at work", (w) => {
  const git = (dir, ...a) => { const r = spawnSync('git', ['-C', dir, '-c', 'user.name=t', '-c', 'user.email=t@localhost', '-c', 'core.hooksPath=', ...a], { encoding: 'utf8' }); assert.strictEqual(r.status, 0, r.stderr); return r.stdout.trim(); };
  const home = path.join(w.main, 'home'); const m = path.join(w.main, 'pack'); fs.mkdirSync(path.join(m, 'tools'), { recursive: true });
  assert.throws(() => board.install(m, home), /merge first/);
  fs.writeFileSync(path.join(m, 'tools', 'board.js'), ''); git(m, 'init', '-q', '-b', 'main'); git(m, 'add', '.'); git(m, 'commit', '-q', '-m', 'a');
  board.install(m, home); const file = path.join(home, '.gemini', 'config', 'sidecars', 'faetouched-board', 'sidecar.json');
  const s = JSON.parse(fs.readFileSync(file, 'utf8')); assert(s.agent_permissions.workspace_uris[0].endsWith('/pack/.tasks/board')); assert.strictEqual(s.agent_permissions.access_grants.length, 2); assert(!JSON.stringify(s).includes('(*)'));
  fs.writeFileSync(file, '{}'); assert.match(board.install(m, home), /DIFFERS, left as it is/); assert.strictEqual(fs.readFileSync(file, 'utf8'), '{}');
  const room = path.join(m, board.ROOM); assert.strictEqual(board.refreshRoom(w.b, m), 'current');
  git(m, 'commit', '-q', '--allow-empty', '-m', 'b'); w.post(); w.look(); assert.strictEqual(board.refreshRoom(w.b, m), 'a chat may be at work');
  w.answerFile('J-1', 'x'); w.look(); fs.writeFileSync(path.join(room, 'stray.txt'), 'x'); assert.match(board.refreshRoom(w.b, m), /holds changes/);
  fs.unlinkSync(path.join(room, 'stray.txt')); assert.strictEqual(board.refreshRoom(w.b, m), 'brought up to date'); assert.strictEqual(git(room, 'rev-parse', 'HEAD'), git(m, 'rev-parse', 'main'));
});

async function quiet(fn) { const log = console.log; console.log = () => {}; try { return await fn(); } finally { console.log = log; } }
(async () => {
  for (const [name, fn] of queue) {
    const w = world();
    try { await fn(w); console.log(`ok   ${name}`); } catch (err) { failures++; console.log(`FAIL ${name}: ${err.message}`); } finally { try { w.end(); } catch { /* a process may still hold it */ } }
  }
  console.log(failures ? `${failures} of ${queue.length} tests failed` : `all ${queue.length} board tests passed`);
  process.exit(failures ? 1 : 0);
})();
