// Unit tests for tools/github-twin.js. Run with: node tools/test-github-twin.js
'use strict';

const assert = require('assert');
const fs = require('fs');
const { tempDir } = require('./temp.js');
const path = require('path');
const { spawnSync } = require('child_process');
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

test('GitHub\'s side starts once per commit, never on a ninth machine, and after the checks that wait', () => {
  const title = t.titleOf('anneal-mutants', undefined, 'a'.repeat(40));
  const run = (status, conclusion = '', displayTitle = 'twin x @ b') => ({ status, conclusion, displayTitle, url: 'u' });
  const no = (runs, checks = [], again = false, busy = 0, need = 1) => t.refusal({ title, runs, checks, again, busy, need });
  assert.strictEqual(no([]), null);
  assert.match(no([run('in_progress', '', title)]), /has its twin already/);
  assert.match(no([run('completed', 'failure', title)]), /has its twin already/);
  assert.strictEqual(no([run('completed', 'cancelled', title)]), null);
  assert.strictEqual(no([run('completed', 'success', title)], [], true), null);
  assert.strictEqual(no([], [], false, t.MAX_MACHINES - 4, 4), null);
  assert.match(no([], [], true, t.MAX_MACHINES - 3, 4), /11 machine\(s\) are busy.*takes 4, and 14 is the most: try again/);
  assert.match(no([], [run('queued')]), /go first/);
  assert.strictEqual(no([], [run('in_progress'), run('completed', 'success')]), null);
});

test('the costly question is asked last, and only if nothing else stands in the way', () => {
  const none = () => { throw new Error('asked for the busy machines'); };
  const run = (status, displayTitle = 'x') => ({ status, conclusion: '', displayTitle, url: 'u' });
  assert.match(t.refusal({ title: 't', runs: [run('in_progress', 't')], checks: [], busy: none, need: 1 }), /twin already/);
  assert.match(t.refusal({ title: 't', runs: [], checks: [run('queued')], busy: none, need: 1 }), /go first/);
  assert.match(t.refusal({ title: 't', runs: [], checks: [], busy: () => t.MAX_MACHINES, need: 1 }), /is the most/);
  assert.ok(fs.readFileSync(path.join(__dirname, 'github-twin.js'), 'utf8').includes('busy: () => busyMachines('));
});

test('a pair is found by its commit, also when GitHub has begun a hundred runs since', () => {
  const store = tempDir('twin-');
  const commit = spawnSync('git', ['rev-parse', 'HEAD'], { cwd: __dirname, encoding: 'utf8' }).stdout.trim();
  const text = t.resultLines({ job: 'suite-server', only: null, commit, exit: 1 }, { verdicts: new Map([['a', 'passes'], ['b', 'fails: x']]), done: true }).join('\n');
  const file = path.join(store, t.logName('suite-server', undefined, commit));
  fs.writeFileSync(file, text);
  const run = (id, title) => ({ id, display_title: title, status: 'completed', conclusion: 'failure', html_url: `u/${id}` });
  const asked = [];
  const gh = ([, url]) => {
    asked.push(url);
    if (/head_sha=/.test(url)) return JSON.stringify({ workflow_runs: url.endsWith(`head_sha=${commit}`) ? [run(7, t.titleOf('suite-server', undefined, commit))] : [] });
    if (/runs\?per_page/.test(url)) return JSON.stringify({ workflow_runs: [run(200, 'another')] });
    return /\/jobs\?/.test(url) ? '{"jobs":[{"id":1}]}' : text;
  };
  const ask = (args) => gh(args[1].startsWith('--') ? args.slice(1) : args);
  try {
    const open = [{ job: 'suite-server', only: undefined, commit }];
    assert.deepStrictEqual(t.uncompared(ask, store), open);
    const old = new Date(Date.now() - 3 * 86400000);
    fs.utimesSync(file, old, old);
    assert.deepStrictEqual(t.uncompared(ask, store), [], 'an old one costs no question');
    fs.utimesSync(file, new Date(), new Date());
    assert.strictEqual(t.compare({ job: 'suite-server' }, ask, store), 0);
    const [pair] = t.readPairs(path.join(store, 'pairs.jsonl'));
    assert.deepStrictEqual([pair.run, pair.same, pair.differ, pair.failing], [7, 2, [], 1]);
    asked.length = 0;
    assert.deepStrictEqual(t.uncompared(ask, store), []);
    assert.strictEqual(asked.length, 1, 'what was compared is not asked for again');
  } finally {
    fs.rmSync(store, { recursive: true, force: true });
  }
});

test('a log is read by a gh that knows the flag for colour codes and by one that does not', () => {
  const text = t.resultLines({ job: 'suite-tests', only: null, commit: 'c', exit: 0 }, { verdicts: new Map([['a', 'passes']]), done: true }).join('\n');
  for (const knows of [true, false]) {
    const asked = [];
    const gh = (args) => {
      if (args[1] === '--help') return knows ? 'FLAGS\n      --allow-escape-sequences   Allow them\n' : 'FLAGS\n  -X, --method string\n';
      asked.push(args);
      if (/\/jobs\?/.test(args[1])) return '{"jobs":[{"id":1}]}';
      const flagged = args.includes('--allow-escape-sequences');
      if (flagged && !knows) throw new Error('unknown flag: --allow-escape-sequences');
      if (!flagged && knows) throw new Error('the response contains terminal escape sequences');
      return text;
    };
    assert.strictEqual(t.theirResult('suite-tests', { databaseId: 9, url: 'u' }, gh).done, true, String(knows));
    assert.match(asked[1][asked[1].length - 1], /actions\/jobs\/1\/logs$/);
  }
});

test('a set in many parts works on three machines at a time, and is counted so', () => {
  assert.strictEqual(t.machinesOf({ job: 'stint-mutants' }), 3);
  assert.strictEqual(t.machinesOf({ job: 'knack-mutants' }), 2);
  assert.strictEqual(t.machinesOf({ job: 'stint-mutants', only: 'x' }), 1);
  const busy = (...states) => t.busyMachines(() => JSON.stringify({ jobs: states.map((status) => ({ status })) }), [{ databaseId: 1, status: 'in_progress' }]);
  assert.strictEqual(busy('in_progress', 'in_progress', 'in_progress', 'queued', 'queued', 'completed'), 3);
  assert.strictEqual(busy('in_progress', 'in_progress', 'in_progress', 'in_progress', 'queued'), 4, 'a run from before the limit');
  assert.strictEqual(busy('queued', 'completed', 'completed'), 1);
  assert.strictEqual(busy('queued', 'queued', 'queued', 'queued'), 3);
  const yml = fs.readFileSync(path.join(__dirname, '..', '.github', 'workflows', 'twin.yml'), 'utf8');
  assert.strictEqual(Number(/^ {6}max-parallel: (\d+)/m.exec(yml)[1]), t.AT_ONCE);
  assert.ok(fs.readFileSync(path.join(__dirname, 'github-twin.js'), 'utf8').includes('need: machinesOf(opts)'));
});

test('only known jobs and plain words get through', () => {
  assert.deepStrictEqual(t.parseArgs(['start', 'anneal-mutants', '--only', "a finish that's read"]), { command: 'start', job: 'anneal-mutants', only: "a finish that's read" });
  for (const bad of [[], ['start'], ['start', 'constructor'], ['start', 'x'], ['local', 'anneal-mutants', '--again'], ['pairs', 'x'], ['start', 'anneal-mutants', '--only'], ['start', 'anneal-mutants', '--only', 'a$(x)'], ['start', 'anneal-mutants', '--only', '-x']]) assert.throws(() => t.parseArgs(bad), Error, bad.join(' '));
});

test('names too long for --only are refused for their length, and other signs for what they are', () => {
  const only = (text) => t.parseArgs(['start', 'anneal-mutants', '--only', text]).only;
  assert.strictEqual(only('a'.repeat(81)).length, 81);
  assert.throws(() => only('a'.repeat(82)), /81 characters at most, and this has 82/);
  assert.throws(() => only('looks for ways: a wall'), /letters, digits, spaces/);
});

test('pairs are counted per GitHub run, the last comparison of each', () => {
  const p = (run, commit, differ, failing) => ({ job: 'j', run, commit, differ, failing });
  assert.deepStrictEqual(t.pairSummary([p(1, 'a', ['x'], 0), p(1, 'a', [], 0), p(2, 'a', [], 2), p(3, 'b', ['y'], 0)]), ['j: 3 pair(s) on 2 commit(s), 2 matching, 1 on code that must fail']);
});

test('machines are counted, not runs: a run\'s jobs that have not ended, and one for a run too new to show any', () => {
  const runs = [{ databaseId: 1, status: 'in_progress' }, { databaseId: 2, status: 'completed' }, { databaseId: 3, status: 'queued' }];
  const jobs = { 1: [{ status: 'completed' }, { status: 'completed' }, { status: 'in_progress' }, { status: 'queued' }], 3: [] };
  const gh = (args) => JSON.stringify({ jobs: jobs[/runs\/(\d+)\/jobs/.exec(args[1])[1]] });
  assert.strictEqual(t.busyMachines(gh, runs), 3);
});

test('a job is split into its parts, one of its faults alone is not', () => {
  assert.deepStrictEqual(t.partsOf({ job: 'stint-mutants' }), ['1/4', '2/4', '3/4', '4/4']);
  assert.deepStrictEqual(t.partsOf({ job: 'stint-mutants', only: 'x' }), ['']);
  assert.deepStrictEqual(t.partsOf({ job: 'suite-tests' }), ['']);
  for (const [name, j] of Object.entries(t.JOBS)) assert.ok(!j.parts || (Number.isInteger(j.parts) && j.parts >= 1 && j.parts <= t.MAX_MACHINES), name);
});

const part = (name, verdicts, more = {}) => t.readResult(t.resultLines({ job: 'j', only: null, part: name, commit: 'c', exit: 0, ...more }, { verdicts: new Map(verdicts), done: true, ...more.result }).join('\n'));
test('a job that is split runs a tool that takes a part', () => {
  const split = Object.entries(t.JOBS).filter(([, j]) => j.parts > 1);
  assert.ok(split.some(([name]) => name === 'effluvia-mutants'));
  for (const [name, j] of split) assert.match(fs.readFileSync(path.join(__dirname, '..', j.command[0]), 'utf8'), /--part/, name);
});

test('the parts are one result only if each is there once, done, and agrees on what they share', () => {
  const one = part('1/2', [['(the clean copy)', 'passes'], ['a', 'BITES']]);
  const two = part('2/2', [['(the clean copy)', 'passes'], ['b', 'MISSED']], { exit: 1 });
  const whole = t.mergeParts([two, one]);
  assert.deepStrictEqual([whole.done, whole.exit, [...whole.verdicts].sort()], [true, 1, [['(the clean copy)', 'passes'], ['a', 'BITES'], ['b', 'MISSED']]]);
  assert.match(t.mergeParts([one]).why, /1 of 2 parts/);
  assert.match(t.mergeParts([one, one]).why, /don't belong together/);
  assert.match(t.mergeParts([one, part('2/3', [['b', 'BITES']])]).why, /don't belong together/);
  assert.match(t.mergeParts([one, null]).why, /a machine gave no result/);
  assert.match(t.mergeParts([one, part('2/2', [], { result: { done: false, why: 'No space left' } })]).why, /part 2\/2 gave no result: No space left/);
  assert.match(t.mergeParts([one, part('2/2', [['(the clean copy)', 'fails']])]).why, /disagree on \(the clean copy\): passes, fails/);
  for (const bad of [[one], [one, null]]) assert.strictEqual(t.mergeParts(bad).done, false);
  const unsplit = t.readResult(t.resultLines({ job: 'j', exit: 0 }, { verdicts: new Map([['a', 'passes']]), done: true }).join('\n'));
  assert.strictEqual(t.mergeParts([unsplit]), unsplit, 'a run on one machine is taken as it is');
  assert.strictEqual(t.mergeParts([null]).done, false);
});

test('a planted fault on a server reads the same from both machines, and a slow or unfinished run is no result', () => {
  const SHA = 'c16fae93'.padEnd(40, '0');
  const log = (dir) => [
    `suite-server: outside mod ldlib2: ${SHA}`,
    "world-faults: stint: the clean tree's rows (testing/world.json)",
    "world-faults: stint: the clean tree's rows pass (testing/world.json)",
    'BITES  stint: remains (all) lost (stint_sequence.remains): bites at its row (command 4)',
    `BITES  stint: two (stint/x): bites at its row (command 2); the plain tests catch it too (gradle -PldlibJar=${dir}/a.jar build failed (exit 1)), so it was built again without them`,
    `FAILED stint: three (stint/y=z): MISSED: every row passed; console: ${dir}/console.log`,
    `FAILED stint: four (stint/w): CAUGHT BY THE BUILD even without the plain tests (gradle -PldlibJar=${dir}/a.jar assemble failed (exit 1)): the compiler or another build step, never its row`,
    `FAILED stint: five (stint/v): ABORTED during command 5 (the server exited before the commands finished): a crash or the time limit, not its row's catch; console: ${dir}/c.log`,
    'suite: 3 of 5 world fault(s) did not bite at their row',
  ];
  const read = (lines, exit) => t.faultVerdicts(lines.join('\n'), { exit });
  const here = read(log('C:/Some folder'), 1);
  assert.deepStrictEqual([here.done, [...here.verdicts]], [true, [
    ['(outside mod ldlib2)', SHA], ['(the clean rows in testing/world.json)', 'passes'],
    ['remains (all) lost', 'BITES: bites at its row (command 4)'],
    ['two', 'BITES: bites at its row (command 2); the plain tests catch it too'],
    ['three', 'MISSED: MISSED: every row passed'],
    ['four', 'MISSED: caught by the build'],
    ['five', 'MISSED: ABORTED during command 5'],
  ]]);
  assert.deepStrictEqual(t.compareVerdicts(here, read(log('/home/runner'), 1)).differ, []);
  assert.strictEqual(read(log('x').slice(0, -1), 1).done, false, 'cut short');
  assert.strictEqual(read(log('x').filter((l) => !/three/.test(l)), 1).done, false, 'a verdict is missing');
  assert.strictEqual(read(log('x'), 75).done, false);
  assert.match(read(log('x').map((l) => l.replace('the server exited before the commands finished', 'over 25 minutes')), 1).why, /five: ABORTED/);
  const clean = (why) => read([`suite: stint: the clean tree's rows in testing/world.json do not all pass (${why}): fix them before proving faults`], 1);
  assert.deepStrictEqual([clean('console commands: stopped at command 2 of 9, exit 1').done, [...clean('console commands: stopped at command 2 of 9, exit 1').verdicts]], [true, [['(the clean rows in testing/world.json)', 'fails']]]);
  assert.strictEqual(clean('no commands line, exit 1').done, false);
  // the words are the runner's own
  const world = fs.readFileSync(path.join(__dirname, 'suite-world.js'), 'utf8');
  for (const words of ["the clean tree's rows pass (testing/", "the clean tree's rows in testing/", 'do not all pass (', 'world-faults: OK, each of the ', 'world fault(s) did not bite at their row', "'BITES ' : 'FAILED'", '; the plain tests catch it too (', 'CAUGHT BY THE BUILD', 'ABORTED during command ', '; console: ']) assert.ok(world.includes(words), words);
});

test('the rows alone are a result, and so are a broken rule and a row that fails; a dead network is none', () => {
  const read = (lines, exit) => t.faultVerdicts(lines.join('\n'), { exit });
  const pass = "world-faults: stint: the clean tree's rows pass (testing/world.json)";
  const rows = read([pass, 'world-faults: stint: rows only, no fault planted'], 0);
  assert.deepStrictEqual([rows.done, [...rows.verdicts]], [true, [['(the clean rows in testing/world.json)', 'passes']]]);
  assert.strictEqual(read([pass], 0).done, false, 'cut short');
  const rule = read(["suite: fix the rule's static problems first (node tools/suite.js check):", 'stint: world: x'], 1);
  assert.deepStrictEqual([rule.done, [...rule.verdicts]], [true, [['(the rule about rows and faults)', 'fails']]]);
  assert.strictEqual(read(["suite: stint: the clean tree's rows in testing/world.json do not all pass (the build failed: Could not resolve x): fix them"], 1).done, false);
  // the words are the runner's own
  const world = fs.readFileSync(path.join(__dirname, 'suite-world.js'), 'utf8');
  for (const words of ['rows only, no fault planted', "fix the rule's static problems first"]) assert.ok(world.includes(words), words);
});

test('what failed is told from the logs: each line once, the rule\'s problems, the console, and no more than asked', () => {
  const log = theirs(['PASS  a: b', 'FAIL  The console commands run: command 3 said no', '  | [12:00:00] the console', 'JOB VERDICT ["x","fails"]']);
  assert.deepStrictEqual(t.failedLines([log, log]), ['FAIL  The console commands run: command 3 said no', '  | [12:00:00] the console']);
  assert.deepStrictEqual(t.failedLines([theirs(["suite: fix the rule's static problems first (x):", 'stint: world: y is marked', 'JOB VERDICT ["x","fails"]', 'stint: later'])]),
    ["suite: fix the rule's static problems first (x):", 'stint: world: y is marked']);
  const many = t.failedLines([Array.from({ length: 9 }, (_, i) => `FAILED ${i}`).join('\n')], 5);
  assert.deepStrictEqual([many.length, many[5]], [6, '... and 4 more line(s) in its log']);
});

test('GitHub is asked through gh api alone, as a cloud session can', () => {
  const code = ['github-twin.js', 'jobs.js'].map((f) => fs.readFileSync(path.join(__dirname, f), 'utf8')).join('\n');
  const calls = code.match(/\bgh\(\[[^,\]]+/g);
  assert.ok(calls.length >= 4);
  for (const c of calls) assert.strictEqual(c, "gh(['api'");
  const gh = (args) => { assert.match(args[1], /workflows\/twin\.yml\/runs\?per_page=100$/); return JSON.stringify({ workflow_runs: [{ id: 5, display_title: 't', status: 'queued', conclusion: null, html_url: 'u' }] }); };
  assert.strictEqual(t.busyMachines((args) => (/runs\/5\/jobs/.test(args[1]) ? '{"jobs":[]}' : gh(args))), 1);
});

test('every mod with faults for its server rows has a job, without those that need the pack', () => {
  const fs2 = require('fs');
  const dir = tempDir('twin-test-');
  try {
    const put = (mod, faults, more = {}) => { fs2.mkdirSync(path.join(dir, mod, 'testing'), { recursive: true }); fs2.writeFileSync(path.join(dir, mod, 'testing', 'world-faults.json'), JSON.stringify({ ...more, faults })); };
    put('few', [{}, { test: 'H1' }]);
    put('many', Array(500).fill({}));
    put('packonly', [{ test: 'H1' }]);
    put('rowsonly', [], { commands: 'world.json' }); // no fault is asked for, and its rows run all the same
    fs2.mkdirSync(path.join(dir, 'none'));
    const jobs = t.faultJobs(dir);
    assert.deepStrictEqual(Object.keys(jobs), ['rows-few', 'faults-few', 'rows-many', 'faults-many', 'rows-rowsonly']);
    assert.deepStrictEqual([jobs['faults-few'].parts, jobs['faults-many'].parts], [1, 8]);
    assert.deepStrictEqual(jobs['faults-few'].command, ['tools/suite-server.js', '--faults', 'few']);
    assert.deepStrictEqual([jobs['rows-few'].command, jobs['rows-few'].parts], [['tools/suite-server.js', '--rows', 'few'], undefined]);
  } finally {
    fs2.rmSync(dir, { recursive: true, force: true });
  }
});

test('the workflow runs the same commands, by hand only, with read rights, a time limit and nothing uploaded', () => {
  const y = fs.readFileSync(path.join(__dirname, '..', '.github', 'workflows', 'twin.yml'), 'utf8').replace(/\r/g, '');
  assert.ok(y.includes('node tools/jobs.js here "$JOB" "${more[@]}"\n'), 'both sides start a job with the same command');
  assert.match(y, /part: \$\{\{ fromJSON\(inputs\.parts\) \}\}/);
  assert.match(y, /fail-fast: false/, 'a failing part does not stop the others');
  const code = y.split('\n').filter((l) => !/^\s*#/.test(l)).join('\n');
  assert.deepStrictEqual(code.match(/^on:\n((?: .*\n|\n)+)/m)[1].match(/^ {2}\w+/gm).map((x) => x.trim()), ['workflow_dispatch']);
  assert.match(code, /^permissions:\n {2}contents: read\n\n/m);
  assert.match(code, /timeout-minutes: \d+/);
  assert.doesNotMatch(code, /secrets\.|upload-artifact|cache\/save|actions\/cache@|: write/i); // the licence: test-suite-server.js
  const script = code.slice(code.indexOf('- name: Run it')).split('run: |')[1];
  assert.doesNotMatch(script, /\$\{\{/, 'an input reaches the shell as a variable only');
});

console.log(`${passed} tests passed`);
