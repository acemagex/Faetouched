// Tests for tools/check-faults.js, and for what tools/verify.js shows of a failed check.
//   node tools/test-check-faults.js
'use strict';
const assert = require('assert');
const fs = require('fs');
const path = require('path');
const { spawnSync } = require('child_process');
const { check } = require('./check-faults.js');
const { failedLines } = require('./verify.js');
const { tempDirTillExit } = require('./temp.js');

let passed = 0;
const test = (name, fn) => {
  try {
    fn();
    passed++;
  } catch (e) {
    console.error(`FAIL ${name}\n${e.stack}`);
    process.exitCode = 1;
  }
};

const FAULTS = [
  { name: 'found', file: 'A.java', from: 'one' },
  { name: 'gone', file: 'A.java', from: 'none' },
  { name: 'twice', file: 'A.java', from: 'two' },
  { name: 'two lines', file: 'A.java', from: 'two\nthree' },
  { name: 'no file', file: 'B.java', from: 'one' },
];
const tool = (faults) => `module.exports = { planted: { in: 'suite', faults: ${JSON.stringify(faults)} } };\nif (require.main === module) throw new Error('it ran');\n`;
const pack = (tools) => {
  const root = tempDirTillExit('check-faults-');
  for (const d of ['tools', 'suite']) fs.mkdirSync(path.join(root, d));
  fs.writeFileSync(path.join(root, 'suite', 'A.java'), 'one\r\ntwo\r\ntwo\r\nthree\r\n');
  for (const [name, text] of Object.entries(tools)) fs.writeFileSync(path.join(root, 'tools', name), text);
  return root;
};

test('a text that is gone, there twice, or in a file that is gone is named; line ends do not matter', () => {
  const r = check(pack({ 'x-mutants.js': tool(FAULTS), 'other.js': 'throw new Error("not a fault tool");' }));
  assert.deepStrictEqual([r.sources, r.faults], [1, 5]);
  assert.deepStrictEqual(r.problems, [
    'tools/x-mutants.js: "gone": its text is 0 times in suite/A.java, not once',
    'tools/x-mutants.js: "twice": its text is 2 times in suite/A.java, not once',
    'tools/x-mutants.js: "no file": suite/B.java is not there',
  ]);
});

test('a tool that would run when loaded is not loaded, and one that exports nothing is named', () => {
  const root = pack({ 'runs-mutants.js': "require('fs').writeFileSync(__dirname + '/ran', '');\n", 'bare-mutants.js': 'if (require.main !== module) return;\n', 'none-mutants.js': tool([]) });
  const r = check(root);
  assert.strictEqual(r.problems.length, 3);
  assert.match(r.problems[0], /^tools\/bare-mutants\.js: exports no faults/);
  assert.match(r.problems[1], /^tools\/none-mutants\.js: exports no faults/);
  assert.match(r.problems[2], /^tools\/runs-mutants\.js: runs as soon as it is loaded/);
  assert.ok(!fs.existsSync(path.join(root, 'tools', 'ran')));
});

test('world faults are looked at too, and a list that is no JSON is named', () => {
  const root = pack({});
  for (const [mod, text] of [['a', JSON.stringify({ faults: FAULTS.slice(0, 2) })], ['b', '{'], ['c', null]]) {
    fs.mkdirSync(path.join(root, 'suite', mod, 'testing'), { recursive: true });
    if (text) fs.writeFileSync(path.join(root, 'suite', mod, 'testing', 'world-faults.json'), text);
  }
  const r = check(root);
  assert.deepStrictEqual([r.sources, r.faults, r.problems.length], [1, 2, 2]);
  assert.match(r.problems[0], /^suite\/b\/testing\/world-faults\.json: can't be read/);
  assert.strictEqual(r.problems[1], 'suite/a/testing/world-faults.json: "gone": its text is 0 times in suite/A.java, not once');
});

test('the command ends with 1 and names the error, or with 0', () => {
  for (const [faults, status] of [[FAULTS.slice(0, 1), 0], [FAULTS.slice(0, 2), 1]]) {
    const root = pack({ 'x-mutants.js': tool(faults) });
    fs.copyFileSync(path.join(__dirname, 'check-faults.js'), path.join(root, 'tools', 'check-faults.js'));
    const r = spawnSync(process.execPath, [path.join(root, 'tools', 'check-faults.js')], { encoding: 'utf8' });
    assert.strictEqual(r.status, status, r.stderr);
    assert.strictEqual(/^ERROR: .*"gone"/m.test(r.stderr), status === 1);
    assert.match(r.stdout, new RegExp(`${status + 1} planted faults in 1 lists, ${status} error`));
  }
});

const many = (n, text) => Array.from({ length: n }, (_, i) => `${text} ${i + 1}`);

test('one error behind 43 warnings comes first, and the warnings left out are counted', () => {
  const out = [...many(43, 'warning: a page'), 'check-docs: 370 files checked, 1 error(s), 43 warning(s) — FAILED'].join('\n');
  const lines = failedLines([out, 'ERROR: a link leads nowhere\n']);
  assert.deepStrictEqual(lines.slice(0, 3), ['ERROR: a link leads nowhere', 'check-docs: 370 files checked, 1 error(s), 43 warning(s) — FAILED', 'warning: a page 1']);
  assert.strictEqual(lines.length, 26);
  assert.strictEqual(lines[25], '... (20 more warning(s))');
});

test('errors on stdout come before its other lines, and every way of warning is known', () => {
  const out = ['  warnings (2):', '    WARN: a', 'x.js:4:1: warning: .push()', 'OK   a kind', 'FAIL another kind'].join('\r\n');
  assert.deepStrictEqual(failedLines([out, '']), ['FAIL another kind', 'OK   a kind', '  warnings (2):', '    WARN: a', 'x.js:4:1: warning: .push()']);
});

test('more errors than fit are counted apart from the warnings', () => {
  const lines = failedLines([many(4, 'warning: w').join('\n'), many(30, 'ERROR: e').join('\n')]);
  assert.strictEqual(lines[24], 'ERROR: e 25');
  assert.strictEqual(lines[25], '... (5 more line(s), 4 more warning(s))');
});

process.on('exit', () => console.log(`test-check-faults: ${passed} passed`));
