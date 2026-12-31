// Tests tools/session-digest.js on synthetic transcripts built here in the shapes measured on
// 2026-11-24 (Claude Code 2.1.3xx): user entries with origin.kind human / peer / task-notification,
// meta hook feedback, compaction summaries, wrap_up tool inputs, is_error tool results, git commit
// output and relocated records.
// Run with: node tools/test-session-digest.js
'use strict';
const assert = require('assert');
const fs = require('fs');
const { tempDir } = require('./temp.js');
const path = require('path');
const sd = require('./session-digest');

const dir = tempDir('session-digest-test-');
let n = 0;
function test(name, fn) { fn(); n++; console.log('ok ' + n + ' - ' + name); }

let clock = Date.parse('2026-11-20T10:00:00Z');
const at = () => new Date(clock += 60000).toISOString();
const base = (extra) => Object.assign({ sessionId: 'S', isSidechain: false, gitBranch: 'main', timestamp: at() }, extra);
const user = (content, extra = {}) => base(Object.assign({ type: 'user', message: { role: 'user', content } }, extra));
const human = (text, extra = {}) => user([{ type: 'text', text: '<system-reminder>\nnoise\n</system-reminder>' }, { type: 'text', text }], Object.assign({ origin: { kind: 'human' }, promptSource: 'sdk' }, extra));
const asst = (content) => base({ type: 'assistant', message: { role: 'assistant', content } });
const toolUse = (id, name, input) => asst([{ type: 'tool_use', id, name, input }]);
const toolResult = (id, text, isError) => user([{ type: 'tool_result', tool_use_id: id, content: text, is_error: !!isError }]);

function transcript(records) { return records.map(r => JSON.stringify(r)).join('\n') + '\n'; }

const recordsA = [
  { type: 'api-request', sessionId: 'S', params: { model: 'x' } },
  { type: 'custom-title', customTitle: 'Gas fixes', sessionId: 'S' },
  { type: 'relocated', relocatedCwd: 'C:/x', sessionId: 'S' },
  human('Fix the vent. <pasted_content id="ab">' + 'x'.repeat(1000) + '</pasted_content>'),
  asst([{ type: 'thinking', thinking: 'hidden' }, { type: 'text', text: 'Looking first.' }]),
  toolUse('t1', 'Bash', { command: 'git commit -m "vent"' }),
  toolResult('t1', 'secret scan OK\n[task/B-034 abc1234] B-034: vent drains its buffer\n 2 files changed'),
  toolUse('t2', 'Write', { file_path: 'C:\\Users\\Ace\\repo\\knowledge\\lessons.md', content: '...' }),
  toolResult('t2', 'File written'),
  toolUse('t3', 'Bash', { command: 'false' }),
  toolResult('t3', 'Exit code 1\n\nsed: unterminated s command\nmore', true),
  toolUse('t4', 'mcp__ccd_turn__wrap_up', { recap: 'The vent drains now.', ask: 'Test in game?' }),
  toolResult('t4', 'Box shown'),
  asst([{ type: 'text', text: 'Done: the vent drains its buffer.' }]),
  user([{ type: 'text', text: 'Stop hook feedback: This turn committed but now.md...' }], { isMeta: true }),
  user([{ type: 'text', text: '[Subagent hand-back] The text below is the final report. The report follows:\n  Found three IDs.' }], { isMeta: true, origin: { kind: 'peer', name: 'model-router:scout' }, promptSource: 'system' }),
  user('<task-notification>agent done</task-notification>', { origin: { kind: 'task-notification' }, promptSource: 'system' }),
  human("No, that's wrong: the nozzle reaches behind too."),
  user([{ type: 'text', text: '<command-name>/model</command-name>\n<command-message>model</command-message>\n<command-args>opus</command-args>' }], { origin: { kind: 'human' }, promptSource: 'sdk' }),
  user([{ type: 'text', text: '<local-command-stdout>Set model</local-command-stdout>' }]),
  user('This session is being continued from a previous conversation. Summary: the vent work.', { isCompactSummary: true }),
  asst([{ type: 'text', text: 'Fixing the nozzle reach.' }]),
  toolUse('t5', 'Edit', { file_path: 'C:/r/kubejs/x.js' }),
  toolResult('t5', 'ok'),
  asst([{ type: 'text', text: 'Partly done.' }]),
  { type: 'assistant', isSidechain: true, sessionId: 'S', timestamp: '2030-01-01T00:00:00Z', message: { content: [{ type: 'text', text: 'sidechain' }] } },
];

const sA = sd.parseSession(transcript(recordsA), 'aaaaaaaa-1111', 'Faetouched');

test('reads title, dates, branch and relocated', () => {
  assert.strictEqual(sA.title, 'Gas fixes');
  assert.strictEqual(sA.relocated, 1);
  assert.deepStrictEqual([...sA.branches], ['main']);
  assert.ok(sA.start < sA.end);
  assert.ok(sA.end < '2030', 'sidechain entries are skipped');
});

test('finds commits, knowledge writes and errors with their tool', () => {
  assert.deepStrictEqual(sA.commits, [{ branch: 'task/B-034', hash: 'abc1234', subject: 'B-034: vent drains its buffer' }]);
  assert.deepStrictEqual([...sA.kbWrites], ['knowledge/lessons.md']);
  assert.strictEqual(sA.lessonsWrites, 1);
  assert.strictEqual(sA.errors.length, 1);
  assert.strictEqual(sA.errors[0].tool, 'Bash');
  assert.strictEqual(sA.errors[0].line, 'Exit code 1: sed: unterminated s command');
});

test('separates the author from notifications, reports, hooks and commands', () => {
  assert.strictEqual(sA.authorMessages, 2);
  assert.strictEqual(sA.corrections, 1);
  assert.strictEqual(sA.notifications, 1);
  assert.strictEqual(sA.reports, 1);
  assert.strictEqual(sA.hooks, 1);
  const kinds = sA.entries.map(e => e.kind);
  assert.deepStrictEqual(kinds, ['author', 'closing', 'report', 'author', 'author', 'closing']);
  assert.strictEqual(sA.entries[4].text, '/model opus');
  assert.ok(!sA.entries[0].text.includes('noise'), 'reminders are stripped');
  assert.ok(sA.entries[2].text.startsWith('model-router:scout: Found three IDs.'));
});

test('cuts pastes with a marker and keeps the closing message after the last tool call', () => {
  assert.ok(/\[paste, 1000 characters\] x{400} \[paste cut: 600 more characters\]/.test(sA.entries[0].text));
  assert.strictEqual(sA.entries[1].text, 'Done: the vent drains its buffer.');
  assert.strictEqual(sA.entries[5].text, 'Partly done.');
});

test('records recaps, compactions and a cut-off last turn', () => {
  assert.strictEqual(sA.recaps.length, 1);
  assert.strictEqual(sA.recaps[0].text, 'The vent drains now. (asked: Test in game?)');
  assert.strictEqual(sA.compactions.length, 1);
  assert.strictEqual(sA.wrapUps, 1);
  assert.strictEqual(sA.cutOff, true, 'the last turn has no wrap-up');
});

test('a session that never used wrap_up has cutOff unknown', () => {
  const s = sd.parseSession(transcript([human('hello'), asst([{ type: 'text', text: 'hi' }])]), 'b', 'Faetouched');
  assert.strictEqual(s.cutOff, null);
  assert.strictEqual(s.entries[1].text, 'hi');
});

test('a parent brief is a brief, not the author', () => {
  const s = sd.parseSession(transcript([
    user('Background (from the session that started this one): build the tool.', { promptSource: 'sdk', turnOrigin: 'host_synthetic' }),
    human('Background (from the session that started this one): later text is still the author'),
    user('<side-sessions-event>session X ended</side-sessions-event>'),
  ]), 'c', 'Faetouched');
  assert.deepStrictEqual(s.entries.map(e => e.kind), ['brief', 'author', 'note']);
  assert.strictEqual(s.authorMessages, 1);
});

test('a quiet commit counts only when git knows the hash and its time fits', () => {
  const t0 = clock;
  const full = 'deadbeef' + '0'.repeat(32);
  const known = new Map([['deadbee', [{ hash: full, time: t0 + 30000, subject: 'Claim B-1', repo: 'Faetouched' }]],
    ['0123abc', [{ hash: '0123abcd' + '0'.repeat(32), time: t0 - 60000, subject: 'parent, made by a parallel session', repo: 'Faetouched' }]],
    ['cafef00', [{ hash: 'cafef00d' + '0'.repeat(32), time: t0 - 86400000, subject: 'old', repo: 'Faetouched' }]]]);
  const recs = [
    human('commit it'),
    toolUse('q1', 'Bash', { command: 'node claim.js' }),
    toolResult('q1', 'HEAD 0123abc files 1\nsecret scan OK\ndeadbee Claim B-1\n0123abc parent\ncafef00 is an old parent'),
    toolUse('q2', 'Bash', { command: 'git log --oneline -1' }),
    toolResult('q2', 'deadbee Claim B-1'),
  ];
  const s = sd.parseSession(transcript(recs), 'q', 'Faetouched', { known });
  assert.deepStrictEqual(s.commits.map(c => c.subject), ['Claim B-1'], 'the old hash and the non-commit command are ignored');
  // Control: without the known commits, nothing is counted.
  assert.strictEqual(sd.parseSession(transcript(recs), 'q', 'Faetouched').commits.length, 0);
});

test('a fork skips the history it copied from its parent', () => {
  const parent = [human('first', { uuid: 'u1' }), asst([{ type: 'text', text: 'answer' }])];
  parent[1].uuid = 'u2';
  const fork = parent.concat([human('fork question', { uuid: 'u3' })]);
  const seen = new Set();
  const p = sd.parseSession(transcript(parent), 'p', 'Faetouched', { seen });
  const f = sd.parseSession(transcript(fork), 'f', 'Faetouched', { seen });
  assert.strictEqual(p.authorMessages, 1);
  assert.strictEqual(f.authorMessages, 1);
  assert.strictEqual(f.inherited, 2);
  assert.strictEqual(f.entries[0].text, 'fork question');
});

test('correction heuristic', () => {
  assert.ok(sd.isCorrection('no, use the other one'));
  assert.ok(sd.isCorrection('It still doesn\'t work after the restart'));
  assert.ok(sd.isCorrection('Actually, I have realized the err of my ways'));
  assert.ok(sd.isCorrection('did you account for the 10 failed background tasks?'));
  assert.ok(sd.isCorrection('I assume it\'s not supposed to be unreadably tiny.'));
  assert.ok(!sd.isCorrection('Notes look good, go ahead'));
  assert.ok(!sd.isCorrection('<pasted_content id="1">no that is wrong</pasted_content> summarise this'));
});

test('risk ranks a relocated, corrected, unrecorded session above a quiet one', () => {
  const quiet = sd.parseSession(transcript([human('thanks'), asst([{ type: 'text', text: 'ok' }])]), 'q', 'Faetouched');
  assert.ok(sd.riskScore(sA) > sd.riskScore(quiet), sd.riskScore(sA) + ' vs ' + sd.riskScore(quiet));
});

test('digest has every section', () => {
  const md = sd.renderDigest(sA);
  for (const h of ['# Session aaaaaaaa-1111: Gas fixes', '## Commits', '## Conversation', '## Recaps', '## Errors', '## Compaction summaries', '**Author (correction?)**', '`abc1234` (task/B-034)'])
    assert.ok(md.includes(h), 'missing ' + h);
});

test('projects are named from their folders', () => {
  assert.strictEqual(sd.projectOf('C--Users-Ace-AppData-Roaming-PrismLauncher-instances-Faetouched'), 'Faetouched');
  assert.strictEqual(sd.projectOf('C--Users-Ace-AppData-Roaming-PrismLauncher-instances-Faetouched--claude-worktrees-mod-audit-e6fc38'), 'Faetouched-wt-mod-audit-e6fc38');
  assert.strictEqual(sd.projectOf('D--Modding-claude-mods'), 'claude-mods');
  assert.strictEqual(sd.projectOf('D--Programming-claude-mods'), 'claude-mods');
  assert.strictEqual(sd.projectOf('D--Modding-PrismLauncher-instances-Faetouched--claude-worktrees-mod-audit-e6fc38'), 'Faetouched-wt-mod-audit-e6fc38');
});

test('the pack is read from its history folders on C: and on D:, and no others are', () => {
  const root = path.join(dir, 'projects-moved');
  const pack = 'PrismLauncher-instances-Faetouched';
  const names = { old: `C--Users-Ace-AppData-Roaming-${pack}`, moved: `D--Modding-${pack}`, tree: `D--Modding-${pack}--claude-worktrees-x-1`, test: `D--Modding-${pack}-test`, elsewhere: `D--${pack}` };
  for (const [id, name] of Object.entries(names)) {
    fs.mkdirSync(path.join(root, name), { recursive: true });
    fs.writeFileSync(path.join(root, name, `${id}.jsonl`), transcript([human(`words of ${id}`), asst([{ type: 'text', text: 'ok' }])]));
  }
  const args = Object.assign(sd.parseArgs(['--root', root, '--out', path.join(dir, 'out-moved')]), { known: new Map() });
  const rows = sd.run(args, () => {}).rows;
  assert.deepStrictEqual(rows.map(r => [r.id, r.project]).sort(), [['moved', 'Faetouched'], ['old', 'Faetouched'], ['tree', 'Faetouched-wt-x-1']]);
});

test('run writes digests, index and state; mark and --new skip audited sessions', () => {
  const root = path.join(dir, 'projects');
  const proj = path.join(root, 'C--Users-Ace-AppData-Roaming-PrismLauncher-instances-Faetouched');
  const other = path.join(root, 'C--Users-Ace-elsewhere');
  fs.mkdirSync(path.join(proj, 'aaaaaaaa-1111', 'subagents'), { recursive: true });
  fs.mkdirSync(other, { recursive: true });
  fs.writeFileSync(path.join(proj, 'aaaaaaaa-1111.jsonl'), transcript(recordsA));
  fs.writeFileSync(path.join(proj, 'aaaaaaaa-1111', 'subagents', 'agent-x.jsonl'), transcript([human('subagent text')]));
  fs.writeFileSync(path.join(other, 'zzzz.jsonl'), transcript([human('not ours')]));
  const out = path.join(dir, 'out');
  const quiet = () => {};
  const r1 = sd.run(Object.assign(sd.parseArgs(['--root', root, '--out', out]), { known: new Map() }), quiet);
  assert.strictEqual(r1.rows.length, 1);
  assert.ok(fs.existsSync(path.join(out, r1.rows[0].digest)));
  const csv = fs.readFileSync(path.join(out, 'index.csv'), 'utf8').split('\n');
  assert.ok(csv[0].startsWith('id,project,title,'));
  assert.ok(csv[1].startsWith('aaaaaaaa-1111,Faetouched,Gas fixes,'));
  assert.strictEqual(JSON.parse(fs.readFileSync(path.join(out, 'index.json'), 'utf8'))[0].relocated, true);
  // Control: without a watermark, --new reads everything.
  assert.strictEqual(sd.run(Object.assign(sd.parseArgs(['--root', root, '--out', out, '--new']), { known: new Map() }), quiet).rows.length, 1);
  sd.mark(sd.parseArgs(['mark', '--out', out]), quiet);
  assert.strictEqual(sd.run(Object.assign(sd.parseArgs(['--root', root, '--out', out, '--new']), { known: new Map() }), quiet).rows.length, 0);
  // A newer session is read after the mark.
  fs.writeFileSync(path.join(proj, 'bbbbbbbb-2222.jsonl'), transcript([human('newer work'), asst([{ type: 'text', text: 'ok' }])]));
  const r3 = sd.run(Object.assign(sd.parseArgs(['--root', root, '--out', out, '--new']), { known: new Map() }), quiet);
  assert.deepStrictEqual(r3.rows.map(r => r.id), ['bbbbbbbb-2222']);
});

test('run puts a parent before its fork when their first timestamps tie', () => {
  const root = path.join(dir, 'projects-fork');
  const proj = path.join(root, 'C--Users-Ace-AppData-Roaming-PrismLauncher-instances-Faetouched');
  fs.mkdirSync(proj, { recursive: true });
  const p1 = human('parent question', { uuid: 'pu1' });
  const p2 = asst([{ type: 'text', text: 'parent answer' }]); p2.uuid = 'pu2';
  const f1 = human('fork question', { uuid: 'fu1' });
  // The parent's file is made first but sorts last by name; the fork's sorts first.
  fs.writeFileSync(path.join(proj, 'zzzzzzzz-parent.jsonl'), transcript([p1, p2]));
  const t = Date.now(); while (Date.now() - t < 30) { /* a later creation time for the fork */ }
  fs.writeFileSync(path.join(proj, 'aaaaaaaa-fork.jsonl'), transcript([p1, p2, f1]));
  assert.ok(fs.readdirSync(proj)[0].startsWith('aaaaaaaa'), 'the listing must give the fork first, or this test proves nothing');
  const args = sd.parseArgs(['--root', root, '--out', path.join(dir, 'out-fork')]);
  args.known = new Map();
  const rows = sd.run(args, () => {}).rows;
  const byId = Object.fromEntries(rows.map(r => [r.id, r]));
  assert.strictEqual(byId['zzzzzzzz-parent'].inherited, 0);
  assert.strictEqual(byId['zzzzzzzz-parent'].authorMessages, 1);
  assert.strictEqual(byId['aaaaaaaa-fork'].inherited, 2);
  assert.strictEqual(byId['aaaaaaaa-fork'].authorMessages, 1);
});

test('a write to knowledge/ counts only when it succeeded', () => {
  const s = sd.parseSession(transcript([
    human('edit'),
    toolUse('w1', 'Edit', { file_path: 'C:/r/knowledge/now.md' }),
    toolResult('w1', 'String to replace not found', true),
    toolUse('w2', 'Edit', { file_path: 'C:/r/.claude/rules/kubejs.md' }),
    toolResult('w2', 'updated'),
  ]), 'w', 'Faetouched');
  assert.deepStrictEqual([...s.kbWrites], ['.claude/rules/kubejs.md']);
  assert.strictEqual(s.rulesWrites, 1);
});

test('a file is read line by line: the same session, whatever the size of the parts', () => {
  const text = transcript([human('Grüße, 木 and 🌿'), asst([{ type: 'text', text: 'Fée, done.' }])]);
  const file = path.join(dir, 'lines.jsonl');
  fs.writeFileSync(file, text);
  const whole = JSON.stringify(sd.parseSession(text, 'l', 'Faetouched'));
  assert.match(whole, /木 and 🌿/);
  for (const part of [1, 3, 7, 64, 1 << 20]) {
    assert.strictEqual(JSON.stringify(sd.parseSession(sd.fileLines(file, part), 'l', 'Faetouched')), whole, 'parts of ' + part);
  }
  fs.writeFileSync(file, 'a\n\nlast, with no newline');
  assert.deepStrictEqual([...sd.fileLines(file, 4)], ['a', '', 'last, with no newline']);
});

test('unknown arguments fail', () => {
  assert.throws(() => sd.parseArgs(['--bogus']), /unknown argument/);
  assert.throws(() => sd.parseArgs(['frob']), /unknown command/);
});

fs.rmSync(dir, { recursive: true, force: true });
console.log('all ' + n + ' tests passed');
