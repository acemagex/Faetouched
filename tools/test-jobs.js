// Unit tests for tools/jobs.js and the results' common form in tools/github-twin.js. Nothing is built, and GitHub is
// never asked: a stand-in answers. Run with: node tools/test-jobs.js
'use strict';

const assert = require('assert');
const fs = require('fs');
const os = require('os');
const path = require('path');
const j = require('./jobs.js');
const t = require('./github-twin.js');

let passed = 0;
async function test(name, fn) {
  await fn();
  passed++;
  console.log(`ok - ${name}`);
}
const pair = (run, more = {}) => ({ job: 'suite-tests', run, commit: `c${run}`, differ: [], failing: 0, ...more });
const ten = Array.from({ length: 10 }, (_, i) => pair(i, { failing: i < 2 ? 1 : 0 }));

(async () => {
  await test('a job is proven by ten matching pairs, some on failing code; one difference, or only passing code, proves nothing', () => {
    assert.strictEqual(j.proven('suite-tests', ten, 10).ok, true);
    assert.strictEqual(j.proven('suite-tests', ten.slice(1), 10).ok, false);
    assert.strictEqual(j.proven('suite-tests', [...ten, pair(11, { differ: ['x'] })], 10).ok, false);
    assert.strictEqual(j.proven('suite-tests', ten.map((p) => ({ ...p, failing: 0 })), 10).ok, false);
    assert.strictEqual(j.proven('fixes-tests', ten, 10).ok, false, 'another kind of job proves nothing for this one');
    assert.strictEqual(j.proven('suite-tests', Array(10).fill(pair(1, { failing: 1 })), 10).ok, false, 'one pair compared ten times is one');
  });

  const yes = { ok: true, why: 'proven' };
  const no = { ok: false, why: '3 of 10' };
  const at = (more) => j.route({ job: 'suite-tests', line: 5, github: null, evidence: yes, githubDecides: true, ...more });
  await test('the switch alone decides whether GitHub\'s result can count, and only for a proven job', () => {
    assert.deepStrictEqual([at({}).counts, at({}).beside], ['github', false]);
    for (const [what, more, beside] of [
      ['the switch is off', { githubDecides: false }, true],
      ['not proven', { evidence: no }, true],
      ['nobody waits here', { line: 0 }, false],
      ['GitHub is full', { github: 'full' }, false],
      ['this PC was asked for', { where: 'pc' }, false],
      ['the switch is off and this PC was asked for', { where: 'pc', githubDecides: false }, false],
      ['never on GitHub', { job: 'stint-mutants' }, false],
    ]) assert.deepStrictEqual([at(more).counts, at(more).beside], ['pc', beside], what);
    assert.match(at({ githubDecides: false }).why.join(), /switch in tools\/jobs\.json is off/);
    assert.match(at({ github: 'full' }).why.join(), /can't take it now: full/);
  });

  await test('the switch in the repository is off', () => {
    assert.strictEqual(j.readSwitch().githubDecides, false, 'turned on by the author only: then change this test with it');
    assert.strictEqual(j.readSwitch().pairsNeeded, 10);
    const f = path.join(fs.mkdtempSync(path.join(os.tmpdir(), 'jobs-test-')), 'jobs.json');
    fs.writeFileSync(f, '{"githubDecides": "yes", "pairsNeeded": 10}');
    assert.throws(() => j.readSwitch(f), /true or false/);
    fs.rmSync(path.dirname(f), { recursive: true });
  });

  // A stand-in for GitHub, and for this PC's side.
  const world = (more = {}) => {
    const w = { did: [], said: [], refuse: null, result: null, pc: 0, open: [] };
    w.github = {
      start: () => { w.did.push('start'); if (w.refuse) throw new Error(w.refuse); },
      waitFor: async () => { w.did.push('wait'); return w.result; },
      isClean: () => true, uncompared: () => w.open.splice(0), compare: (p) => w.did.push(`compare ${p.commit}`),
    };
    w.state = { job: 'suite-tests', line: 5, github: null, evidence: no, githubDecides: false, ...more };
    w.run = (opts = {}) => j.run({ job: 'suite-tests', ...opts }, { github: w.github, look: () => w.state, log: (x) => w.said.push(x), sleep: async () => {}, runHere: async () => { w.did.push('pc'); return w.pc; } });
    return w;
  };
  const verdicts = (done, exit = 0) => ({ done, exit, verdicts: new Map([['a', 'passes'], ['b', exit ? 'fails' : 'passes']]) });

  await test('in tandem: both sides start, and the exit code is this PC\'s', async () => {
    const w = world();
    w.pc = 1;
    assert.strictEqual(await w.run(), 1);
    assert.deepStrictEqual(w.did, ['start', 'pc']);
  });

  await test('a full or unreachable GitHub holds nothing up; it is asked once more at the end', async () => {
    const w = world();
    w.refuse = '8 twin runs wait or run already';
    assert.strictEqual(await w.run(), 0);
    assert.deepStrictEqual(w.did, ['start', 'pc', 'start']);
    const twinThere = world();
    twinThere.refuse = 'this commit has its twin already (completed): u';
    await twinThere.run();
    assert.deepStrictEqual(twinThere.did, ['start', 'pc']);
    const down = world();
    down.github.uncompared = () => { throw new Error('gh failed'); };
    assert.strictEqual(await down.run(), 0);
    assert.match(down.said.join('\n'), /nothing is compared: gh failed/);
  });

  await test('pairs that ended meanwhile are compared, and one that can\'t be read stops nothing', async () => {
    const w = world();
    w.open = [{ job: 'suite-tests', commit: 'aaaaaaaaaa' }, { job: 'suite-tests', commit: 'bbbbbbbbbb' }];
    w.github.compare = (p) => { w.did.push(p.commit[0]); if (p.commit[0] === 'a') throw new Error('no log'); };
    await w.run();
    assert.deepStrictEqual(w.did, ['a', 'b', 'start', 'pc']);
  });

  await test('with the switch on GitHub\'s result counts; without a result this PC runs the job', async () => {
    const w = world({ evidence: yes, githubDecides: true });
    w.result = verdicts(true, 1);
    assert.strictEqual(await w.run(), 1);
    assert.deepStrictEqual(w.did, ['start', 'wait']);
    assert.ok(w.said.includes('FAILS b: fails'));
    for (const [what, set] of [['cancelled', () => null], ['cut short', () => verdicts(false, 1)]]) {
      const x = world({ evidence: yes, githubDecides: true });
      x.result = set();
      assert.strictEqual(await x.run(), 0, what);
      assert.deepStrictEqual(x.did, ['start', 'wait', 'pc'], what);
    }
    const refused = world({ evidence: yes, githubDecides: true });
    refused.refuse = 'the usual checks go first';
    assert.strictEqual(await refused.run(), 0);
    assert.deepStrictEqual(refused.did, ['start', 'pc']);
  });

  await test('a result reads the same from every place, and one cut short is not done', () => {
    const lines = t.resultLines({ job: 'suite-tests', only: null, commit: 'c', exit: 1 }, { verdicts: new Map([['heddle: A > "b" [1]', 'fails'], ['x', 'passes']]), done: true });
    const github = lines.map((l) => `2026-12-24T01:02:03.1234567Z ${l}`).join('\r\n');
    for (const text of [lines.join('\n'), `Gradle says things\n${github}`]) {
      const r = t.readResult(text);
      assert.deepStrictEqual([[...r.verdicts], r.done, r.exit], [[['heddle: A > "b" [1]', 'fails'], ['x', 'passes']], true, 1]);
    }
    assert.strictEqual(t.readResult(lines.slice(0, 2).join('\n')).done, false);
    assert.strictEqual(t.readResult(lines.slice(1).join('\n')).done, false, 'a verdict is missing');
    assert.strictEqual(t.readResult('anneal-mutants: the clean copy passes'), null, 'a log from before the result lines');
  });

  await test('Gradle\'s tests: this run\'s reports only, a failed compile named, and a dead network is no result', () => {
    const root = fs.mkdtempSync(path.join(os.tmpdir(), 'jobs-test-'));
    const put = (mod, name, text, age = 0) => {
      const f = path.join(root, 'suite', mod, 'build', 'test-results', 'test', `TEST-${name}.xml`);
      fs.mkdirSync(path.dirname(f), { recursive: true });
      fs.writeFileSync(f, text);
      const at = new Date(Date.now() - age);
      fs.utimesSync(f, at, at);
    };
    put('heddle', 'A', '<testsuite><testcase name="one &lt;b&gt;()" classname="dev.x.ATest" time="0.1"/>\n<testcase name="two()" classname="dev.x.ATest" time="0.1">\n<failure message="no">at x</failure>\n</testcase><testcase name="two()" classname="dev.x.ATest" time="1"><skipped/></testcase></testsuite>');
    put('stint', 'Old', '<testsuite><testcase name="old()" classname="OldTest" time="0"/></testsuite>', 3600000);
    const read = t.testVerdicts('suite');
    const r = read('> Task :stint:compileJava FAILED\n> Task :heddle:test FAILED\n', { exit: 1, root, from: Date.now() - 60000 });
    assert.deepStrictEqual([...r.verdicts], [['(the run)', 'fails'], ['task :stint:compileJava', 'fails'], ['task :heddle:test', 'fails'],
      ['heddle: ATest > one <b>()', 'passes'], ['heddle: ATest > two()', 'fails'], ['heddle: ATest > two() #2', 'skipped']]);
    assert.strictEqual(r.done, true);
    assert.strictEqual(read('Could not resolve net.neoforged:x', { exit: 1, root, from: 0 }).done, false);
    assert.strictEqual(read('ended after its time limit of 60 min', { exit: 1, root, from: 0 }).done, false);
    assert.strictEqual(read('BUILD SUCCESSFUL', { exit: 0, root, from: Date.now() + 60000 }).done, false, 'passed without one test');
    fs.rmSync(root, { recursive: true });
  });

  await test('the mutant tools\' three ways to say it', () => {
    const cantrip = t.mutantVerdicts('cantrip-mutants: the clean copy passes\nBITES  a [b] c [PlayableRulesTest]\nMISSED d [no test failed, Gradle exit 1]\ncantrip-mutants: 1 of 2 mutant(s) not caught');
    assert.deepStrictEqual([[...cantrip.verdicts], cantrip.done], [[['(the clean copy)', 'passes'], ['a [b] c', 'BITES: PlayableRulesTest'], ['d', 'MISSED: no test failed, Gradle exit 1']], true]);
    const effluvia = t.effluviaVerdicts('ok    the clean copy passes\nok    a flip forgotten: 40 tests completed, 1 failed\nBAD   gas for nothing: no test noticed\n1 of 2 wrong');
    assert.deepStrictEqual([[...effluvia.verdicts], effluvia.done], [[['(the clean copy)', 'passes'], ['a flip forgotten', 'BITES: 40 tests completed, 1 failed'], ['gas for nothing', 'MISSED: no test noticed']], true]);
    assert.strictEqual(t.effluviaVerdicts('ok    the clean copy passes').done, false);
    assert.deepStrictEqual(['MISSED: x', 'fails', 'BITES: x', 'passes', 'skipped'].map(t.isFailure), [true, true, false, false, false]);
  });

  await test('the words a caller can say, and what a cloud session is told', () => {
    assert.deepStrictEqual(j.parseArgs(['run', 'anneal-mutants', '--only', 'the ', '--where', 'pc']), { command: 'run', where: 'pc', job: 'anneal-mutants', only: 'the ' });
    for (const bad of [[], ['run'], ['run', 'x'], ['run', 'suite-tests', '--where', 'github'], ['here', 'suite-tests', '--where', 'pc'], ['run', 'suite-tests', '--only', 'x'], ['status', 'x'], ['run', 'anneal-mutants', '--only', '$(x)']]) assert.throws(() => j.parseArgs(bad), Error, bad.join(' '));
    assert.match(j.brief({ job: 'suite-tests' }), /node tools\/jobs\.js here suite-tests\n/);
    assert.match(j.whereText({ job: 'stint-mutants' }, { job: 'stint-mutants', line: 2, github: null, evidence: no, githubDecides: false }), /GitHub +no: it compiles against mod jars/);
    assert.match(j.statusText({ githubDecides: true, pairsNeeded: 10 }, ten, 0, 'x'), /suite-tests +proven: 10 of 10 pairs/);
  });

  console.log(`${passed} tests passed`);
})().catch((e) => {
  console.error(e);
  process.exitCode = 1;
});
