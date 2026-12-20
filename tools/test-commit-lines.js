// Tests for tools/commit-lines.js (B-081) in a scratch repository: only the
// caller's block is committed, other sessions' uncommitted lines and the
// shared index stay as they were. Run with: node tools/test-commit-lines.js
'use strict';
const assert = require('assert');
const fs = require('fs');
const os = require('os');
const path = require('path');
const { spawnSync } = require('child_process');

const TOOL = path.join(__dirname, 'commit-lines.js');
const scratch = fs.mkdtempSync(path.join(os.tmpdir(), 'commit-lines-test-'));
const repo = path.join(scratch, 'repo');
let passed = 0;
const step = (name, fn) => { fn(); passed++; console.log(`ok - ${name}`); };
const env = { ...process.env, GIT_CONFIG_NOSYSTEM: '1' };
const sh = (cmd, args, cwd = repo) => { const r = spawnSync(cmd, args, { cwd, env, encoding: 'utf8' }); return { code: r.status, out: `${r.stdout || ''}${r.stderr || ''}` }; };
const git = (...args) => sh('git', args);
const tool = (...args) => sh(process.execPath, [TOOL, ...args]);
const must = (r, what) => { assert.strictEqual(r.code, 0, `${what} failed:\n${r.out}`); return r.out; };
const write = (rel, text) => { fs.mkdirSync(path.dirname(path.join(repo, rel)), { recursive: true }); fs.writeFileSync(path.join(repo, rel), text); };
const read = (rel) => fs.readFileSync(path.join(repo, rel), 'utf8');
const block = (name, text) => { const p = path.join(scratch, name); fs.writeFileSync(p, text); return p; };
const LOG = (...e) => `# Log\n\n${e.map((x) => `## 2026-11-29\n- ${x}\n\n`).join('')}## 2026-11-28\n- old entry\n`;

try {
  fs.mkdirSync(repo);
  must(git('init', '-q', '-b', 'main'), 'init');
  must(git('config', 'user.name', 'Test'), 'config');
  must(git('config', 'user.email', 'test@example.invalid'), 'config');
  write('.gitattributes', '* -text\n');
  write('knowledge/log.md', LOG());
  write('knowledge/now.md', 'a\nb\n');
  write('docs/mine.md', 'v1\n');
  must(git('add', '.'), 'add');
  must(git('commit', '-q', '-m', 'init'), 'commit');

  step('an inserted log entry is committed alone; another session\'s entry above it stays uncommitted', () => {
    write('knowledge/log.md', LOG('other session', 'scout run'));
    write('knowledge/now.md', 'a\nb\nother session line\n');
    const b = block('scout.md', '## 2026-11-29\n- scout run\n\n');
    const out = must(tool('-m', 'log: the scout run', `insert:knowledge/log.md=${b}`), 'commit-lines');
    assert.match(out, /committed knowledge\/log\.md/);
    assert.strictEqual(git('show', 'HEAD:knowledge/log.md').out, LOG('scout run'));
    assert.strictEqual(git('show', '--name-only', '--format=', 'HEAD').out.trim(), 'knowledge/log.md', 'only log.md');
    assert.strictEqual(read('knowledge/log.md'), LOG('other session', 'scout run'), 'working copy unchanged');
    assert.strictEqual(git('diff', '--cached', '--name-only').out, '', 'shared index lined up, nothing staged');
    const diff = git('diff', '--', 'knowledge/log.md').out.split('\n').filter((l) => /^[+-]- /.test(l));
    assert.deepStrictEqual(diff, ['+- other session'], 'the other session\'s entry is what stays uncommitted');
  });

  step('dry run prints the diff and commits nothing', () => {
    write('knowledge/log.md', LOG('second scout', 'other session', 'scout run'));
    const h = git('rev-parse', 'HEAD').out;
    const out = must(tool('-m', 'x', '--dry-run', `insert:knowledge/log.md=${block('b2.md', '## 2026-11-29\n- second scout\n\n')}`), 'dry run');
    assert.match(out, /\+- second scout/);
    assert.doesNotMatch(out, /\+- other session/);
    assert.strictEqual(git('rev-parse', 'HEAD').out, h);
  });

  step('refusals commit nothing: block not in the file, a file another session staged, a block that replaces lines', () => {
    const h = git('rev-parse', 'HEAD').out;
    let r = tool('-m', 'x', `insert:knowledge/log.md=${block('b3.md', '- never written\n')}`);
    assert.notStrictEqual(r.code, 0); assert.match(r.out, /isn't among the file's uncommitted added lines/);
    must(git('add', '--', 'knowledge/now.md'), 'another session stages now.md');
    r = tool('-m', 'x', `insert:knowledge/now.md=${block('b4.md', 'other session line\n')}`);
    assert.notStrictEqual(r.code, 0); assert.match(r.out, /staged in the shared index/);
    must(git('reset', '-q', '--', 'knowledge/now.md'), 'unstage');
    write('knowledge/now.md', 'a\nB changed\n');
    r = tool('-m', 'x', `insert:knowledge/now.md=${block('b5.md', 'B changed\n')}`);
    assert.notStrictEqual(r.code, 0); assert.match(r.out, /isn't a pure insertion/);
    assert.strictEqual(git('rev-parse', 'HEAD').out, h, 'HEAD unchanged');
  });

  step('a block with non-ASCII text (dashes, accents) is found and committed byte for byte', () => {
    const text = '## 2026-11-29\n- Café Mod — a scout line\n\n';
    const before = git('show', 'HEAD:knowledge/log.md').out;
    write('knowledge/log.md', before.replace('# Log\n\n', `# Log\n\n${text}`));
    must(tool('-m', 'non-ascii', `insert:knowledge/log.md=${block('u.md', text)}`), 'commit-lines with non-ASCII');
    assert.strictEqual(git('show', 'HEAD:knowledge/log.md').out, before.replace('# Log\n\n', `# Log\n\n${text}`));
  });

  step('a block found twice among the added lines is refused', () => {
    const h = git('rev-parse', 'HEAD').out;
    write('knowledge/log.md', `${read('knowledge/log.md')}- twice\n- twice\n`);
    const r = tool('-m', 'x', `insert:knowledge/log.md=${block('t.md', '- twice\n')}`);
    assert.notStrictEqual(r.code, 0); assert.match(r.out, /more than once/);
    assert.strictEqual(git('rev-parse', 'HEAD').out, h);
    write('knowledge/log.md', git('show', 'HEAD:knowledge/log.md').out);
  });

  step('file: commits a whole file the caller alone edited, leaving the others alone', () => {
    write('docs/mine.md', 'v2\n');
    must(tool('-m', 'mine', 'file:docs/mine.md'), 'file commit');
    assert.strictEqual(git('show', 'HEAD:docs/mine.md').out, 'v2\n');
    assert.strictEqual(git('show', '--name-only', '--format=', 'HEAD').out.trim(), 'docs/mine.md');
    assert.match(git('status', '--porcelain').out, / M knowledge\/now\.md/, 'others\' edits still uncommitted');
  });

  console.log(`${passed} steps passed`);
} finally {
  fs.rmSync(scratch, { recursive: true, force: true });
}
