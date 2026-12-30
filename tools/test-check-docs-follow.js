// Tests tools/check-docs-follow.js: the rules on made-up changes, then the real command in a scratch repository.
// Run with: node tools/test-check-docs-follow.js
'use strict';
const assert = require('assert');
const fs = require('fs');
const { tempDir } = require('./temp.js');
const path = require('path');
const { spawnSync } = require('child_process');
const { findGaps, unnamedVersions, optOut, changesBehaviour, pageChanged, coveringPages, describe } = require('./check-docs-follow.js');

let passed = 0;
const test = (name, fn) => {
  try { fn(); } catch (err) { console.error(`FAILED: ${name}`); throw err; }
  passed++;
};

const PAGES = [
  { id: 'knowledge/lessons/node-tools.md', covers: ['tools/**/*.js', 'tools/task.js'] },
  { id: 'knowledge/guides/wide.md', covers: ['tools/**', 'minecraft/**'] },
  { id: 'knowledge/guides/git.md', covers: ['tools/task.js'] },
  { id: 'knowledge/decisions/0001-tasks.md', covers: ['tools/task.js', 'tools/alone.js'] },
  { id: 'knowledge/gameplay/ores.md', covers: ['minecraft/kubejs/data/faetouched/worldgen/ore_*.json'] },
  { id: 'knowledge/world/tuning.md', covers: ['minecraft/kubejs/data/faetouched/**'] },
  { id: 'suite/stint/docs/index.md', covers: ['suite/stint/gradle.properties'] },
  { id: 'suite/stint/docs/veins.md', covers: ['suite/stint/src/main/java/stint/vein/**'] },
  { id: 'suite/stint/docs/architecture.md', covers: ['suite/stint/src/main/java/stint/**'] },
];
const add = (p) => ({ path: p, status: 'A' });
const edit = (p, removed, added) => ({ path: p, status: 'M', hunks: [{ removed, added }] });
const gaps = (...changes) => findGaps(changes.map((c) => (typeof c === 'string' ? edit(c, ['old']  , ['new']) : c)), PAGES);
const VEIN = 'suite/stint/src/main/java/stint/vein/Vein.java';

test('a mod needs a page of its own docs, and the most specific one is named', () => {
  assert.deepStrictEqual(gaps(VEIN), [{ area: 'suite/stint', files: [VEIN], pages: ['suite/stint/docs/veins.md'] }]);
  assert.deepStrictEqual(gaps(VEIN, 'suite/stint/docs/index.md'), []);
  assert.strictEqual(gaps(VEIN, 'knowledge/guides/git.md').length, 1, 'a page elsewhere is not the mod\'s own');
  assert.strictEqual(gaps(VEIN, 'suite/stint/README.md').length, 1);
  assert.deepStrictEqual(gaps('fixes/src/main/java/A.java')[0].pages, ['fixes/docs/index.md']);
});
test('each changed mod needs its own page; a new mod is asked for docs/index.md', () => {
  const g = gaps(VEIN, 'suite/new/src/main/java/N.java', 'suite/stint/docs/veins.md');
  assert.deepStrictEqual(g.map((x) => [x.area, x.pages]), [['suite/new', ['suite/new/docs/index.md']]]);
});
test('a mod removed or renamed with its pages asks for nothing under the old name', () => {
  const gone = [{ path: 'suite/old/src/main/java/O.java', status: 'D' }, { path: 'suite/old/docs/index.md', status: 'D' }];
  assert.deepStrictEqual(gaps(...gone), []);
  assert.strictEqual(gaps(gone[0]).length, 1, 'its pages stay behind');
  assert.deepStrictEqual(gaps({ path: 'suite/stint/docs/old.md', status: 'D' }, VEIN).map((g) => g.area), ['suite/stint'], 'a mod that still has pages');
});
test('elsewhere: the most specific covering page is named, any covering page is enough, for all files together', () => {
  const ore = 'minecraft/kubejs/data/faetouched/worldgen/ore_tin.json';
  assert.deepStrictEqual(gaps(ore)[0].pages, ['knowledge/gameplay/ores.md']);
  assert.deepStrictEqual(gaps(ore, 'knowledge/world/tuning.md'), []);
  assert.deepStrictEqual(gaps(ore, 'tools/task.js', 'knowledge/guides/git.md'), []);
});
test('lessons and wide patterns never count; a decision counts but never asks', () => {
  assert.deepStrictEqual(gaps('tools/unknown.js', 'minecraft/config/x.toml'), []);
  assert.deepStrictEqual(gaps('tools/alone.js'), []);
  assert.deepStrictEqual(gaps('tools/task.js')[0].pages, ['knowledge/guides/git.md']);
  assert.strictEqual(gaps('tools/task.js', 'knowledge/lessons/node-tools.md', 'knowledge/guides/wide.md').length, 1);
  assert.deepStrictEqual(gaps('tools/task.js', 'knowledge/decisions/0001-tasks.md'), []);
  assert.deepStrictEqual(coveringPages(PAGES, 'suite/build.gradle'), []);
  assert.deepStrictEqual(gaps('suite/build.gradle', 'suite/settings.gradle', 'suite/gradle/wrapper/x.properties'), []);
});
test('tests, generated files, art, prose, blank space and comments are not behaviour', () => {
  for (const p of ['suite/stint/src/test/java/T.java', 'suite/stint/testing/bare.json', 'tools/test-task.js', 'tools/knack-mutants.js', 'tools/headless-test.json', 'visualizer/commands.json', 'tools/suite-schema-fixtures/x.json',
    'minecraft/kubejs/server_scripts/test_world/tests/a.js', 'llms.txt', 'knowledge/world/map.json', 'COMMANDS.md', 'reference/dumps/item.txt', 'reference/modlist.csv',
    'art/blockbench/leshy.bbmodel', 'minecraft/kubejs/assets/faetouched/textures/a.png', 'structures/a.nbt', 'suite/README.md', '.agents/rules/x.md', 'minecraft/mods/.index/a.pw.toml']) {
    assert.ok(!changesBehaviour(edit(p, ['1'], ['2'])), p);
  }
  assert.ok(!changesBehaviour(edit('a.java', ['if (x) {', '  y(); }'], ['if (x)', '{', '\ty();', '}\r'])));
  assert.ok(!changesBehaviour(edit('a.java', ['  // old', '   * old'], ['  /** new', '   */', ''])));
  for (const p of ['a.toml', '.githooks/pre-commit']) assert.ok(!changesBehaviour(edit(p, ['# old'], ['# new'])), p);
  assert.ok(!changesBehaviour(edit('build.gradle', ['// old'], ['// new'])));
  assert.ok(!changesBehaviour(add('suite/cantrip/docs/station-mockup.html')));
  const moved = (p) => ({ path: p, status: 'M', hunks: [{ removed: ['one();'], added: [] }, { removed: [], added: ['one();'] }] });
  assert.ok(changesBehaviour(moved('a.java')), 'a moved line');
  assert.ok(pageChanged(moved('a.md')), 'a moved section');
  // and these are
  for (const c of [add('a.java'), { path: 'a.java', status: 'D' }, edit('a.java', ['x = 1; // a'], ['x = 2; // a']), edit('a.js', ['# x'], ['# y']), edit('a.json', ['// x'], ['// y']),
    edit('a.sh', ['#!/bin/sh'], ['#!/bin/bash']), edit('a.js', ['*b'], ['*c']), edit('a.js', ['* 3;'], ['* 4;']), edit('a.js', ['/* x */ a = 1'], ['/* x */ a = 2']), edit('.githooks/x', ['#!/bin/sh'], ['#!/bin/bash']), { path: 'a.java', status: 'M' }, add('suite/stint/src/main/java/stint/Latest.java')]) assert.ok(changesBehaviour(c), JSON.stringify(c));
});
test('a page follows when its words change, not when it is deleted, re-dated or re-wrapped', () => {
  assert.ok(pageChanged(edit('a.md', ['updated: 1', 'x'], ['updated: 2', 'y'])));
  assert.ok(pageChanged(add('a.md')));
  assert.ok(!pageChanged({ path: 'a.md', status: 'D' }));
  assert.ok(!pageChanged(edit('a.md', ['updated: 1'], ['updated: 2'])));
  assert.ok(!pageChanged(edit('a.md', ['one two'], ['one', 'two'])));
  assert.strictEqual(gaps(VEIN, edit('suite/stint/docs/veins.md', ['updated: 1'], ['updated: 2'])).length, 1);
});
test('the reason line: read anywhere on its own line, never from the template\'s comment or without a reason', () => {
  assert.strictEqual(optOut('Text\r\n\r\nDocs: none needed, because it only renames a private method.\r\nMore'), 'it only renames a private method');
  assert.ok(optOut('- **Docs:** none needed, because the log text only'));
  assert.ok(optOut('docs: None needed because nothing visible changed'));
  for (const l of ['- [x] Docs: none needed, because it only renames', '1. Docs: none needed, because it only renames', '## Docs: none needed, because it only renames', '**Docs: none needed, because it only renames**']) assert.ok(optOut(l), l);
  for (const bad of ['', null, undefined, 'Docs: none needed', 'Docs: none needed, because ', 'Docs: none needed, because <reason>', 'Docs: none needed, because x', 'Docs: none needed, because ...', 'Docs: updated',
    '<!-- Docs: none needed, because the example says so -->', '<!--\nDocs: none needed, because the example says so\n-->', '<!-- open\nDocs: none needed, because the comment never ends', 'He wrote Docs: none needed, because of this']) {
    assert.strictEqual(optOut(bad), null, String(bad));
  }
  const start = Date.now();
  optOut('<!--'.repeat(20000)); optOut(`Docs: none needed, because ${' .'.repeat(40000)}`); optOut('* '.repeat(40000));
  assert.ok(Date.now() - start < 1000, 'hostile text is read quickly');
});
test('a raised version stands on a page of its own mod that changed with it', () => {
  const raise = (area, from, to) => edit(`${area}/gradle.properties`, [`mod_version=${from}`], [`mod_version=${to}`]);
  const asked = (text, ...changes) => unnamedVersions(changes, () => text).map((v) => `${v.area} ${v.version}`);
  const page = edit('suite/stint/docs/veins.md', ['a'], ['b']);
  const up = raise('suite/stint', '0.30.2', '0.31.0');
  assert.deepStrictEqual(asked('Veins sing (since 0.31.0).', up, page), []);
  assert.deepStrictEqual(asked('Veins sing, since 0.31.0', up, add('suite/stint/docs/new.md')), [], 'a new page');
  assert.deepStrictEqual(asked('Built as stint-0.31.0.jar', up, page), []);
  // the planted faults: no version, another version that holds its figures, no page of this mod, only a new date, a page that went
  for (const text of ['Veins sing.', 'since 0.30.2', 'since 0.31.01', 'since 10.31.0', 'since 0.31.0.1', 'since 0a31b0']) assert.deepStrictEqual(asked(text, up, page), ['suite/stint 0.31.0'], text);
  for (const other of [[], [edit('suite/knack/docs/index.md', ['a'], ['b'])], [edit('knowledge/now.md', ['a'], ['b'])], [edit('suite/stint/README.md', ['a'], ['b'])],
    [edit('suite/stint/docs/veins.md', ['updated: 1'], ['updated: 2'])], [{ path: 'suite/stint/docs/veins.md', status: 'D' }]]) assert.deepStrictEqual(asked('since 0.31.0', up, ...other), ['suite/stint 0.31.0'], JSON.stringify(other));
  assert.deepStrictEqual(asked('', raise('fixes', '1.36.0', '1.37.0'), up), ['fixes 1.37.0', 'suite/stint 0.31.0'], 'each mod for itself');
  // nothing is raised: another line, a respaced one, a new mod, the file of all mods
  assert.deepStrictEqual(asked('', edit('suite/stint/gradle.properties', ['mod_description=a'], ['mod_description=b'])), []);
  assert.deepStrictEqual(asked('', edit('suite/stint/gradle.properties', ['mod_version=0.31.0'], ['mod_version = 0.31.0'])), []);
  assert.deepStrictEqual(asked('', add('suite/new/gradle.properties'), edit('suite/gradle.properties', ['neo_version=1'], ['neo_version=2'])), []);
});
test('a hostile file name cannot start a line or carry a command to GitHub Actions', () => {
  const out = describe([{ area: 'x', files: ['a\n::error::gotcha\u001b[31m'], pages: ['p.md'] }]);
  assert.doesNotMatch(out, /^\s*::/m);
  assert.ok(!out.includes('\u001b'));
  assert.doesNotMatch(describe([{ area: 'x', files: ['suite/stint/src/x##[error]y.java', 'a::add-mask::b'], pages: ['p.md'] }]), /##\[|::/);
});

// ---------------------------------------------------------------- the command itself

const top = fs.realpathSync.native(tempDir('docs-follow-'));
try {
  const repo = path.join(top, 'repo');
  const env = Object.fromEntries(Object.entries(process.env).filter(([k]) => !/^(GIT_|GITHUB_|CLAUDE)/.test(k)));
  const git = (...a) => {
    const r = spawnSync('git', ['-C', repo, '-c', 'user.name=t', '-c', 'user.email=t@example.invalid', '-c', 'core.hooksPath=none', '-c', 'core.autocrlf=false', ...a], { env, encoding: 'utf8' });
    assert.strictEqual(r.status, 0, `git ${a.join(' ')}: ${r.stderr}`);
    return r.stdout.trim();
  };
  const write = (f, s) => { fs.mkdirSync(path.dirname(path.join(repo, f)), { recursive: true }); fs.writeFileSync(path.join(repo, f), s); };
  const commit = () => { git('add', '-A'); git('commit', '-q', '-m', 'x'); };
  for (const f of ['check-docs-follow.js', 'gen-knowledge-v2-map.js', 'check-knowledge-v2.js']) write(`tools/${f}`, fs.readFileSync(path.join(__dirname, f), 'utf8'));
  git('init', '-q', '-b', 'main');
  const page = (covers) => `---\ntitle: T\nsummary: S\nkind: guide\nstatus: active\ncovers:\n  - ${covers}\n---\n# T\n`;
  write('knowledge/guides/one.md', page('minecraft/kubejs/one.js'));
  write('suite/fresh/docs/guts.md', page('suite/fresh/src/main/java/**')); // a mod no list names yet
  write('suite/fresh/src/main/java/F.java', 'class F {\n  int a = 1;\n}\n');
  write('suite/fresh/gradle.properties', 'mod_id=fresh\nmod_version=0.1.0\n');
  write('minecraft/kubejs/one.js', 'let a = 1\n');
  write('minecraft/kubejs/sp ace \u00e9.js', 'let b = 1\n');
  commit();
  git('switch', '-q', '-c', 'feat/x');
  const run = (args, body) => {
    const event = path.join(top, 'event.json');
    fs.writeFileSync(event, JSON.stringify({ pull_request: { body } }));
    const r = spawnSync(process.execPath, [path.join(repo, 'tools/check-docs-follow.js'), ...args], { env: { ...env, GITHUB_EVENT_PATH: event }, encoding: 'utf8' });
    return { code: r.status, out: r.stdout + r.stderr };
  };

  test('local: warns about uncommitted work and passes', () => {
    write('minecraft/kubejs/one.js', 'let a = 2\n');
    const r = run([]);
    assert.strictEqual(r.code, 0, r.out);
    assert.match(r.out, /WARNING[\s\S]*minecraft\/kubejs\/one\.js[\s\S]*knowledge\/guides\/one\.md[\s\S]*Docs: none needed, because/);
    write('suite/fresh/src/main/java/New.java', 'class New {}\n'); // untracked
    assert.match(run([]).out, /suite\/fresh: 1 changed/);
  });
  test('in GitHub Actions: fails on the merge commit, names both ways, and either way passes', () => {
    write('minecraft/kubejs/sp ace \u00e9.js', 'let b = 2\n');
    commit();
    git('switch', '-q', 'main');
    write('other.txt', 'main moved\n');
    commit();
    git('switch', '-q', '--detach');
    git('merge', '-q', '--no-ff', '-m', 'merge', 'feat/x'); // what actions/checkout gives a pull request
    const r = run(['--github'], 'no reason here');
    assert.strictEqual(r.code, 1, r.out);
    assert.match(r.out, /FAILED[\s\S]*Two ways to pass/);
    assert.match(r.out, /suite\/fresh\/docs\/guts\.md/);
    assert.strictEqual(run(['--github'], null).code, 1);
    assert.strictEqual(run(['--github'], 'Docs: none needed, because only a test value moved').code, 0);
    const shell = run(['--github'], 'Docs: none needed, because $(touch pwned) `x`\n::error::boo');
    assert.strictEqual(shell.code, 0);
    assert.doesNotMatch(shell.out, /pwned|boo/);
    git('switch', '-q', 'feat/x');
    write('knowledge/guides/one.md', `${page('minecraft/kubejs/one.js')}more\n`);
    write('suite/fresh/docs/guts.md', `${page('suite/fresh/src/main/java/**')}more\n`);
    commit();
    const ok = run(['--base', 'main~1']);
    assert.strictEqual(ok.code, 0, ok.out);
  });
  test('comment-only and blank-space edits are read from git as such, several files at once', () => {
    git('switch', '-q', '-C', 'feat/y', 'main');
    write('minecraft/kubejs/one.js', '// why\nlet   a = 1\n');
    write('suite/fresh/src/main/java/F.java', 'class F\n{\n  int a = 1;\n}\n');
    assert.match(run([]).out, /minecraft\/kubejs\/one\.js/, 'a comment and a respacing in one edit are not told apart: it asks');
    write('minecraft/kubejs/one.js', '// why\nlet a = 1\n');
    assert.match(run([]).out, /docs-follow: OK/);
  });
  test('a raised version on no page fails on GitHub, warns here, and passes with the version or a reason', () => {
    write('suite/fresh/gradle.properties', 'mod_id=fresh\nmod_version=0.2.0\n');
    write('suite/fresh/docs/guts.md', `${page('suite/fresh/src/main/java/**')}It hums now.\n`);
    const here = run([]);
    assert.strictEqual(here.code, 0, here.out);
    assert.match(here.out, /WARNING, a new version stands on no page[\s\S]*suite\/fresh: mod_version is 0\.2\.0 now/);
    commit();
    const r = run(['--base', 'main']);
    assert.strictEqual(r.code, 1, r.out);
    assert.match(r.out, /FAILED, a new version stands on no page/);
    write('suite/fresh/docs/guts.md', `${page('suite/fresh/src/main/java/**')}It hums (since 0.2.0).\n`);
    assert.match(run([]).out, /docs-follow: OK/);
    assert.strictEqual(run(['--base', 'main']).code, 1, 'what is not committed does not count there');
    commit();
    assert.match(run(['--base', 'main']).out, /docs-follow: OK/);
  });
  test('a bad base is an error, not a pass', () => {
    assert.strictEqual(run(['--base', 'nowhere']).code, 2);
    assert.strictEqual(run(['--base']).code, 2);
  });
  test('local: a clone that does not show where the branch began is not a failure', () => {
    git('switch', '-q', '--orphan', 'alone');
    git('commit', '-q', '--allow-empty', '-m', 'alone');
    for (const f of ['check-docs-follow.js', 'gen-knowledge-v2-map.js', 'check-knowledge-v2.js']) write(`tools/${f}`, fs.readFileSync(path.join(__dirname, f), 'utf8'));
    const r = run([]);
    assert.strictEqual(r.code, 0, r.out);
    assert.match(r.out, /nothing checked/);
  });
} finally {
  fs.rmSync(top, { recursive: true, force: true, maxRetries: 5, retryDelay: 200 });
}
console.log(`test-check-docs-follow: ${passed} passed`);
