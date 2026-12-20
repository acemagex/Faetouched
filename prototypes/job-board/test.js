// Tests of the small test's own pieces, in a throwaway folder with a made-up agentapi.
//   node prototypes/job-board/test.js
'use strict';
const assert = require('assert');
const fs = require('fs');
const os = require('os');
const path = require('path');
const gate = require('./gate.js');
const board = require('./board.js');
const { setup, sidecarJson } = require('./setup.js');

const CHAT = '11111111-2222-3333-4444-555555555555';
let count = 0;
function test(name, fn) {
  const home = fs.mkdtempSync(path.join(os.tmpdir(), 'board-test-'));
  const t = path.join(home, 'agy-board-test');
  const p = gate.paths(t);
  const calls = [];
  const call = (a) => { calls.push(a); return `{"conversationId":"${CHAT}"}`; };
  const look = (how = call, now = Date.now()) => gate.step(t, how, now, 0);
  const job = (id) => { board.post(t, { id, text: 'x' }); look(); }; // a job Antigravity has
  try { setup(home, false); fn({ home, t, p, calls, call, look, job }); count += 1; } catch (err) { console.log(`FAIL ${name}: ${err.message}`); process.exitCode = 1; } finally { fs.rmSync(home, { recursive: true, force: true }); }
}
const events = (p, what) => fs.readFileSync(p.events, 'utf8').trim().split('\n').map((l) => JSON.parse(l)).filter((e) => e.what === what);
const outbox = (p, name, j) => fs.writeFileSync(path.join(p.wOutbox, name), typeof j === 'string' ? j : JSON.stringify(j));
const boardFile = (p, j) => fs.writeFileSync(path.join(p.jobs, j.id + '.json'), JSON.stringify(j));

test('a job starts one chat, once, and its text is not in the prompt', ({ t, p, calls, look }) => {
  board.post(t, { id: 'a1', text: 'SECRET WORDS', model: 'flash' });
  look(); look();
  assert.strictEqual(calls.length, 1);
  assert.strictEqual(calls[0][0], 'new-conversation');
  assert(!calls[0].join(' ').includes('SECRET WORDS'));
  assert.strictEqual(fs.readFileSync(path.join(p.given, 'a1.md'), 'utf8'), 'SECRET WORDS');
});
test('a follow-up goes to the same chat and never as the user', ({ t, calls, look }) => {
  board.post(t, { id: 'b2', text: 'more', follows: 'b3' });
  look();
  assert.strictEqual(calls.length, 0, 'it waits for the chat it follows');
  board.post(t, { id: 'b3', text: 'first' });
  look(); look();
  assert.strictEqual(calls[1][0], 'send-message');
  assert(calls[1].includes(CHAT));
  assert(!calls.flat().some((x) => x.includes('as-user')));
});
test('a follow-up of a job that got no chat fails, and says so', ({ t, p, look }) => {
  let n = 0;
  const none = () => { n += 1; if (n === 1) throw new Error('refused'); return 'no id here'; };
  board.post(t, { id: 'b4', text: 'x' }); board.post(t, { id: 'b5', text: 'x' });
  board.post(t, { id: 'b6', text: 'x', follows: 'b4' }); board.post(t, { id: 'b7', text: 'x', follows: 'b5' });
  look(none); look(none);
  assert.strictEqual(n, 2);
  assert.deepStrictEqual(events(p, 'failed').map((e) => e.id), ['b4', 'b6', 'b7']);
});
test('an unusual model name falls back to flash', ({ t, calls, look }) => {
  board.post(t, { id: 'c1', text: 'x', model: 'x --as-user' });
  look();
  assert(calls[0].includes('--model=flash'));
});
test('no more than MAX_CHATS chats, with two watchers at once too', ({ t, p, calls, call, look }) => {
  for (let i = 0; i < gate.MAX_CHATS + 3; i++) board.post(t, { id: 'd' + i, text: 'x' });
  let inside = false;
  look((a) => { if (!inside) { inside = true; look(); } return call(a); }); // a second look in the middle of the first
  look();
  assert.strictEqual(calls.length, gate.MAX_CHATS);
  assert.strictEqual(fs.readdirSync(p.chats).length, gate.MAX_CHATS);
  assert(events(p, 'left').length >= 1, 'a job with no place left is said');
});
test('the places for chats run out by themselves, whoever counts', ({ p }) => {
  const got = Array.from({ length: gate.MAX_CHATS + 2 }, () => gate.slot(p, 'x'));
  assert.strictEqual(got.filter(Boolean).length, gate.MAX_CHATS);
});
test('nothing after the end date, and nothing in a half-made folder', ({ t, p, calls, look }) => {
  board.post(t, { id: 'e1', text: 'x' });
  assert.strictEqual(look(undefined, gate.EXPIRES), 'expired');
  fs.unlinkSync(p.ready);
  assert.strictEqual(look(), 'not set up');
  assert.strictEqual(calls.length, 0);
});
test('a failed start is written down, with no variable\'s value, and not tried again', ({ t, p, look }) => {
  let n = 0;
  process.env.ANTIGRAVITY_BOARD_TEST = 'made-up-value';
  process.env.ANTIGRAVITY_A_SHORT = 'made-up';
  board.post(t, { id: 'f1', text: 'x' });
  const bad = () => { n += 1; throw new Error('RESOURCE_EXHAUSTED made-up-value'); };
  look(bad); look(bad);
  delete process.env.ANTIGRAVITY_BOARD_TEST;
  delete process.env.ANTIGRAVITY_A_SHORT;
  assert.strictEqual(n, 1);
  assert.strictEqual(events(p, 'failed')[0].why, 'RESOURCE_EXHAUSTED <ANTIGRAVITY_BOARD_TEST>');
});
test('a start that fails before agentapi is written down too', ({ t, p, calls, look }) => {
  fs.mkdirSync(path.join(p.given, 'f2.md'));
  board.post(t, { id: 'f2', text: 'x' });
  look();
  assert.strictEqual(calls.length, 0);
  assert.strictEqual(events(p, 'failed').length, 1);
});
test('a file just written waits', ({ t, p, call, job }) => {
  job('g0');
  fs.writeFileSync(path.join(p.wReports, 'g0.md'), 'half');
  gate.step(t, call, Date.now(), 60000);
  assert.deepStrictEqual(fs.readdirSync(p.reports), []);
  const ahead = new Date(Date.now() + 9e8);
  fs.utimesSync(path.join(p.wReports, 'g0.md'), ahead, ahead);
  gate.step(t, call, Date.now(), 60000);
  assert.deepStrictEqual(fs.readdirSync(p.reports), ['g0.md']);
});
test('a report counts only for a job Antigravity took, never for one of Claude\'s', ({ t, p, look, job }) => {
  job('g1');
  outbox(p, 'g2.json', { because: 'g1', text: 'for Claude' });
  look();
  assert.strictEqual(board.next(t).id, 'g2');
  for (const id of ['g1', 'g2', 'nojob']) fs.writeFileSync(path.join(p.wReports, id + '.md'), 'done');
  look();
  assert.deepStrictEqual(fs.readdirSync(p.reports), ['g1.md']);
  board.report(t, 'g2', 'mine');
  assert.strictEqual(fs.readFileSync(path.join(p.reports, 'g2.md'), 'utf8'), 'mine');
});
test('a job for Claude is stamped by the watcher, whatever the chat wrote', ({ t, p, look, job }) => {
  job('h1');
  outbox(p, 'h2.json', { because: 'h1', text: 'count', from: 'the author', depth: -5, to: 'antigravity' });
  look();
  const j = board.next(t);
  assert.deepStrictEqual([j.from, j.to, j.depth, j.because], ['antigravity', 'claude', 1, 'h1']);
  assert.strictEqual(board.next(t), null, 'taken once');
});
test('a chain ends on both sides', ({ t, p, calls, look, job }) => {
  job('i1');
  outbox(p, 'i2.json', { because: 'i1', text: 'ask' });
  look();
  assert.throws(() => board.post(t, { id: 'i3', text: 'back', because: 'i2' }), /past 1/);
  boardFile(p, { id: 'i4', to: 'antigravity', from: 'claude', depth: 7, text: 'x' });
  boardFile(p, { id: 'i5', to: 'antigravity', from: 'claude', text: 'x' });
  look();
  outbox(p, 'i8.json', { because: 'i5', text: 'from a job with no depth' });
  look();
  assert.strictEqual(calls.length, 1);
  assert.strictEqual(events(p, 'failed').length, 2);
  board.post(t, { id: 'i6', text: 'x', because: 'i1' }); look();
  outbox(p, 'i7.json', { because: 'i6', text: 'again' });
  look();
  assert.strictEqual(events(p, 'posted').filter((e) => e.by === 'antigravity').length, 1);
});
test('the chats get MAX_ASKS jobs for Claude, and the log does not fill up', ({ p, look, job }) => {
  job('j1');
  for (let i = 0; i < 60; i++) outbox(p, `j1-${i}.json`, { because: 'j1', text: 'x' });
  look(); look();
  assert.strictEqual(events(p, 'posted').filter((e) => e.by === 'antigravity').length, gate.MAX_ASKS);
  assert(events(p, 'refused').length <= gate.MAX_REFUSED);
});
test('odd entries are refused one by one, and the good one after them still goes through', ({ p, look, job }) => {
  job('k1');
  fs.mkdirSync(path.join(p.wReports, 'k1.md'));
  outbox(p, 'a-null.json', 'null');
  outbox(p, 'a-broken.json', '{');
  outbox(p, 'a-nowhere.json', { text: 'x' });
  outbox(p, 'k1.json', { because: 'k1', text: 'over a job that exists' });
  outbox(p, 'x'.repeat(200) + '.json', 'x');
  fs.symlinkSync(path.join(p.home, 'gone'), path.join(p.wOutbox, 'a-gone.json'), 'junction');
  outbox(p, 'z-good.json', { because: 'k1', text: 'fine' });
  look(); look();
  assert.deepStrictEqual(events(p, 'posted').map((e) => e.id), ['k1', 'z-good']);
  assert.strictEqual(events(p, 'refused').length, 7);
});
test('an outbox job waits while a board job is half written', ({ p, look, job }) => {
  job('l1');
  fs.writeFileSync(path.join(p.jobs, 'l2.json'), '{"id":');
  outbox(p, 'l3.json', { because: 'l1', text: 'x' });
  look(); look();
  assert.strictEqual(events(p, 'posted').length, 1);
  assert.strictEqual(events(p, 'waiting').length, 1);
  fs.unlinkSync(path.join(p.jobs, 'l2.json'));
  look();
  assert.strictEqual(events(p, 'posted').length, 2);
});
test('no link is followed out of the chats\' folder, and nothing is written in it', ({ t, p, look, job }) => {
  job('m1'); job('m2'); job('m3');
  fs.mkdirSync(path.join(t, 'outside'));
  const away = path.join(t, 'outside', 'private.md');
  fs.writeFileSync(path.join(t, 'outside', 'not-for-you.txt'), 'x');
  fs.writeFileSync(away, 'PRIVATE');
  fs.linkSync(away, path.join(p.wReports, 'm1.md'));
  fs.writeFileSync(path.join(p.wReports, 'm2.md'), Buffer.alloc(gate.MAX_BYTES + 1, 97));
  look();
  fs.rmSync(p.wReports, { recursive: true });
  fs.renameSync(away, path.join(t, 'outside', 'm3.md'));
  fs.symlinkSync(path.join(t, 'outside'), p.wReports, 'junction');
  look();
  assert.deepStrictEqual(fs.readdirSync(p.reports), []);
  assert.deepStrictEqual(events(p, 'refused').map((e) => e.why), ['it has another name (a hard link)', `over ${gate.MAX_BYTES} bytes`, 'its folder is a link']);
  assert(!fs.readFileSync(p.events, 'utf8').includes('not-for-you'), 'not even the names in a linked folder');
  assert.deepStrictEqual(fs.readdirSync(path.join(t, 'answers')).sort(), ['outbox', 'reports']);
});
test('a folder changed for a link between the check and the read is caught', ({ t, p, look, job }) => {
  job('o1');
  fs.writeFileSync(path.join(p.wReports, 'o1.md'), 'fine');
  fs.mkdirSync(path.join(t, 'outside'));
  fs.writeFileSync(path.join(t, 'outside', 'o1.md'), 'PRIVATE');
  const open = fs.openSync;
  fs.openSync = (file, ...more) => {
    if (String(file).startsWith(p.wReports)) {
      fs.openSync = open;
      fs.rmSync(p.wReports, { recursive: true });
      fs.symlinkSync(path.join(t, 'outside'), p.wReports, 'junction');
    }
    return open(file, ...more);
  };
  try { look(); } finally { fs.openSync = open; }
  assert.deepStrictEqual(fs.readdirSync(p.reports), []);
  assert(events(p, 'refused').some((e) => e.report === 'o1.md' && e.why === 'its folder is a link'));
});
test('a board file with a path as its id, or another id than its name, is no job', ({ t, p, calls, look }) => {
  fs.writeFileSync(path.join(p.jobs, 'n2.json'), JSON.stringify({ id: 'n3', to: 'antigravity', depth: 0, text: 'x' }));
  fs.writeFileSync(path.join(p.jobs, 'n1.json'), JSON.stringify({ id: '../../n1', to: 'claude', depth: 0, text: 'x' }));
  look();
  assert.strictEqual(board.next(t), null);
  assert.strictEqual(calls.length, 0);
});
test('the automation names its workspace and each thing the jobs need, and nothing by the handful', ({ home }) => {
  const s = sidecarJson(home, path.join(home, 'x', '.tasks', 'B-215')).agent_permissions;
  assert.strictEqual(s.workspace_uris.length, 1);
  assert(/^file:\/\/\/.*\/x\/[.]tasks\/B-215$/.test(s.workspace_uris[0]));
  assert(/^read_file\([^()*]+\/agy-board-test\/given\)$/.test(s.access_grants[0]));
  assert(/^write_file\([^()*]+\/agy-board-test\/answers\)$/.test(s.access_grants[1]));
  assert.deepStrictEqual(s.access_grants.slice(2), ['mcp(blockbench/get_project_info)', 'mcp(blockbench/list_outline)', 'mcp(blockbench/add_group)']);
  assert.strictEqual(s.allows_user_interactions, false);
});
test('the scratch model is the Tailor with nothing that leads back to the pack', ({ t }) => {
  const text = fs.readFileSync(path.join(t, 'model', 'board-test-model.bbmodel'), 'utf8');
  const m = JSON.parse(text);
  assert.strictEqual(m.name, 'board-test-model');
  assert(m.textures.length >= 1 && m.textures.every((x) => x.source.startsWith('data:') && !x.path && !x.relative_path));
  assert(!/PrismLauncher|kubejs/i.test(JSON.stringify({ ...m, textures: m.textures.map(({ source, ...x }) => x) })));
});
test('it installs only over a task folder with a guard that fails closed, and overwrites nothing', ({ home, p }) => {
  const repo = path.join(home, 'repo');
  const put = (f, t) => { fs.mkdirSync(path.dirname(path.join(repo, f)), { recursive: true }); fs.writeFileSync(path.join(repo, f), t); };
  const side = path.join(home, '.gemini', 'config', 'sidecars', 'faetouched-board-test');
  put('.agents/hooks.json', 'node ../tools/agy-guard.js');
  put('.git', 'gitdir: x');
  assert.throws(() => setup(home, true, repo), /fails closed/);
  put('.agents/hooks.json', 'node ../tools/agy-guard-run.js || type guard-failed.json');
  assert.throws(() => setup(home, true, repo), /fails closed/, 'the runner itself is missing');
  put('tools/agy-guard-run.js', '');
  fs.unlinkSync(path.join(repo, '.git')); fs.mkdirSync(path.join(repo, '.git'));
  assert.throws(() => setup(home, true, repo), /not a task folder/);
  fs.rmdirSync(path.join(repo, '.git')); put('.git', 'gitdir: x');
  assert(!fs.existsSync(side));
  setup(home, true, repo);
  assert.deepStrictEqual(fs.readdirSync(side).sort(), ['gate.js', 'sidecar.json']);
  assert.throws(() => setup(home, true, repo), /EEXIST/);
  fs.unlinkSync(p.ready);
  assert.throws(() => setup(home, true, repo), /never finished/);
});
console.log(`${count} tests passed`);
