// Unit tests for tools/github-twin.js. Run with: node tools/test-github-twin.js
'use strict';

const assert = require('assert');
const fs = require('fs');
const path = require('path');
const t = require('./github-twin.js');

let passed = 0;
function test(name, fn) {
  fn();
  passed++;
  console.log(`ok - ${name}`);
}

const LOG = [
  'anneal-mutants: the clean copy passes',
  'BITES  a stroke can be cut short (expected a failure in FireTest)',
  'MISSED the bellows (all of them) take pulls (expected a failure in FireTest; every test passed)',
  'MISSED a warning is not saved (expected a failure in PieceStateTest; it did not compile)',
  'anneal-mutants: 2 of 3 mutant(s) not caught',
];
// As GitHub gives a log: a byte-order mark, a time before each line, colours, and the runner's own lines.
const ESC = String.fromCharCode(27);
const theirs = (lines) => String.fromCharCode(0xFEFF) + ['Run it', `${ESC}[36;1mcase "$JOB" in${ESC}[0m`, ...lines].map((l) => `2026-12-23T23:05:48.5403443Z ${l}`).join('\r\n');

test('the same log reads the same from this PC and from GitHub, with the reason a mutant was missed', () => {
  const here = t.mutantVerdicts(LOG.join('\n'));
  const there = t.mutantVerdicts(theirs(LOG));
  assert.deepStrictEqual([...there.verdicts], [...here.verdicts]);
  assert.deepStrictEqual([...here.verdicts], [
    ['(the clean copy)', 'passes'],
    ['a stroke can be cut short', 'BITES in FireTest'],
    ['the bellows (all of them) take pulls', 'MISSED in FireTest: every test passed'],
    ['a warning is not saved', 'MISSED in PieceStateTest: it did not compile'],
  ]);
  assert.ok(here.done && there.done);
  assert.deepStrictEqual(t.compareVerdicts(here, there).differ, []);
});

test('a differing verdict, a differing reason and a name only one side has are each named', () => {
  const here = t.mutantVerdicts(LOG.join('\n'));
  const changed = LOG.slice();
  changed[1] = 'MISSED a stroke can be cut short (expected a failure in FireTest; every test passed)';
  changed[3] = 'MISSED a warning is not saved (expected a failure in PieceStateTest; every test passed)';
  changed[2] = 'BITES  another one (expected a failure in FireTest)';
  assert.deepStrictEqual(t.compareVerdicts(here, t.mutantVerdicts(theirs(changed))).differ.map((d) => d.name).sort(), ['a stroke can be cut short', 'a warning is not saved', 'another one', 'the bellows (all of them) take pulls']);
});

test('a run that was cut off, or never got to a verdict, is not done; a failing clean copy is a verdict', () => {
  assert.strictEqual(t.mutantVerdicts(theirs(LOG.slice(0, 3))).done, false);
  assert.strictEqual(t.mutantVerdicts('no JDK 21 with javac found').done, false);
  const broken = t.mutantVerdicts("anneal-mutants: the clean copy's tests fail; fix them first");
  assert.deepStrictEqual([broken.done, [...broken.verdicts]], [true, [['(the clean copy)', 'fails']]]);
  assert.throws(() => t.mutantVerdicts([LOG[1], LOG[1]].join('\n')), /two verdicts/);
});

test('GitHub\'s side starts once per commit, never as the ninth, and after the checks that wait', () => {
  const title = t.titleOf('anneal-mutants', undefined, 'a'.repeat(40));
  const run = (status, conclusion = '', displayTitle = 'twin x @ b') => ({ status, conclusion, displayTitle, url: 'u' });
  const no = (runs, checks = [], again = false) => t.refusal({ title, runs, checks, again });
  assert.strictEqual(no([]), null);
  assert.match(no([run('in_progress', '', title)]), /has its twin already/);
  assert.match(no([run('completed', 'failure', title)]), /has its twin already/);
  assert.strictEqual(no([run('completed', 'cancelled', title)]), null);
  assert.strictEqual(no([run('completed', 'success', title)], [], true), null);
  assert.strictEqual(no(Array(t.MAX_ACTIVE - 1).fill(run('queued'))), null);
  assert.match(no(Array(t.MAX_ACTIVE).fill(run('in_progress')), [], true), /8 is the most/);
  assert.match(no([], [run('queued')]), /go first/);
  assert.throws(() => t.whyNotNow({ job: 'stint-mutants' }, () => assert.fail('GitHub was asked')), /GitHub never runs stint-mutants/);
  assert.strictEqual(no([], [run('in_progress'), run('completed', 'success')]), null);
});

test('only known jobs and plain words get through', () => {
  assert.deepStrictEqual(t.parseArgs(['start', 'anneal-mutants', '--only', "a finish that's read"]), { command: 'start', job: 'anneal-mutants', only: "a finish that's read" });
  for (const bad of [[], ['start'], ['start', 'constructor'], ['start', 'x'], ['local', 'anneal-mutants', '--again'], ['pairs', 'x'], ['start', 'anneal-mutants', '--only'], ['start', 'anneal-mutants', '--only', 'a$(x)'], ['start', 'anneal-mutants', '--only', '-x']]) assert.throws(() => t.parseArgs(bad), Error, bad.join(' '));
});

test('pairs are counted per GitHub run, the last comparison of each', () => {
  const p = (run, commit, differ, failing) => ({ job: 'j', run, commit, differ, failing });
  assert.deepStrictEqual(t.pairSummary([p(1, 'a', ['x'], 0), p(1, 'a', [], 0), p(2, 'a', [], 2), p(3, 'b', ['y'], 0)]), ['j: 3 pair(s) on 2 commit(s), 2 matching, 1 on code that must fail']);
});

test('the workflow runs the same commands, by hand only, with read rights, a time limit and nothing uploaded', () => {
  const y = fs.readFileSync(path.join(__dirname, '..', '.github', 'workflows', 'twin.yml'), 'utf8').replace(/\r/g, '');
  const list = y.match(/options:\n((?: +- .+\n)+)/)[1].trim().split('\n').map((l) => l.replace(/^ *- /, ''));
  assert.deepStrictEqual(list, Object.keys(t.JOBS).filter((n) => !t.JOBS[n].notOnGithub));
  assert.ok(y.includes('node tools/jobs.js here "$JOB" "${only[@]}"\n'), 'both sides start a job with the same command');
  const code = y.split('\n').filter((l) => !/^\s*#/.test(l)).join('\n');
  assert.deepStrictEqual(code.match(/^on:\n((?: .*\n|\n)+)/m)[1].match(/^ {2}\w+/gm).map((x) => x.trim()), ['workflow_dispatch']);
  assert.match(code, /^permissions:\n {2}contents: read\n\n/m);
  assert.match(code, /timeout-minutes: \d+/);
  assert.doesNotMatch(code, /secrets\.|upload-artifact|cache\/save|actions\/cache@|: write/i); // the licence: test-suite-server.js
  const script = code.slice(code.indexOf('- name: Run it')).split('run: |')[1];
  assert.doesNotMatch(script, /\$\{\{/, 'an input reaches the shell as a variable only');
});

console.log(`${passed} tests passed`);
