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
const needed = { pairsNeeded: 1, onePairForAll: [], settled: [] };
const OFF = { gradle: false, servers: false };
const ON = { gradle: true, servers: false };

(async () => {
  await test('a job is proven by a whole run of its own that matched, in a kind that agreed on failing code and never differed', () => {
    const ok = (job, pairs, given = needed) => j.proven(job, pairs, given).ok;
    const fails = pair(1, { job: 'anneal-mutants', failing: 2 });
    assert.strictEqual(ok('suite-tests', [fails, pair(2)]), true);
    assert.strictEqual(ok('stint-mutants', [fails, pair(2)]), false, 'a new job needs a pair of its own');
    assert.strictEqual(ok('suite-tests', [pair(2)]), false, 'the kind never agreed on failing code');
    assert.strictEqual(ok('anneal-mutants', [{ ...fails, only: 'the ' }]), false, 'a few of its faults are not the job');
    assert.strictEqual(ok('suite-tests', [fails, pair(2)], { ...needed, pairsNeeded: 2 }), false);
    assert.strictEqual(ok('suite-tests', [fails, pair(2), pair(2)], { ...needed, pairsNeeded: 2 }), false, 'one run compared twice is one');
    assert.strictEqual(ok('faults-anneal', [fails, pair(2)]), false);
    assert.strictEqual(ok('suite-tests', [pair(1, { job: 'anneal-mutants', caught: 9 }), pair(2)]), true, 'planted faults that both caught are broken code too');
    const differs = [fails, pair(2), pair(9, { job: 'knack-mutants', differ: ['x'] })];
    assert.strictEqual(ok('suite-tests', differs), false, 'one difference holds the whole kind back');
    assert.match(j.proven('suite-tests', differs, needed).why, /differed: knack-mutants, run 9/);
    assert.strictEqual(ok('suite-tests', differs, { ...needed, settled: [9] }), true);
    assert.strictEqual(ok('suite-tests', [fails, pair(2), pair(9, { job: 'suite-server', differ: ['x'] })]), true, 'another kind is another matter');
  });

  await test('where all jobs of a kind run through the same code, one matching whole run on broken code stands for them', () => {
    const asOne = { ...needed, onePairForAll: ['servers'] };
    const ok = (job, pairs, given = asOne) => j.proven(job, pairs, given).ok;
    const sound = pair(1, { job: 'suite-server' });
    const faults = pair(2, { job: 'faults-qualia', caught: 9 });
    assert.strictEqual(ok('faults-stint', [faults]), true);
    assert.strictEqual(ok('rows-stint', [sound, faults]), true);
    assert.strictEqual(ok('faults-stint', [faults], needed), false, 'only where the switch says so');
    assert.strictEqual(ok('faults-stint', [sound]), false, 'sound code alone proves nothing');
    assert.strictEqual(ok('faults-stint', [{ ...faults, only: 'a ' }]), false, 'nor do some faults alone');
    assert.strictEqual(ok('stint-mutants', [faults]), false, 'another kind');
    const differs = [faults, pair(3, { job: 'faults-lode', differ: ['x'] })];
    assert.strictEqual(ok('faults-stint', differs), false);
    assert.match(j.proven('faults-stint', differs, asOne).why, /differed: faults-lode, run 3/);
    assert.match(j.proven('faults-stint', [faults], asOne).why, /1 matching pair\(s\) of its kind/);
  });

  const yes = { ok: true, why: 'proven' };
  const no = { ok: false, why: '3 of 10' };
  const at = (more) => j.route({ job: 'suite-tests', line: 5, github: null, evidence: yes, githubDecides: ON, commit: 'a1', ...more });
  await test('the switch alone decides whether GitHub\'s result can count, and only for a proven job', () => {
    assert.deepStrictEqual([at({}).counts, at({}).beside], ['github', false]);
    for (const [what, more, beside] of [
      ['the switch is off', { githubDecides: OFF }, true],
      ['the switch is off for its kind', { job: 'suite-server' }, true],
      ['one commit in sixteen', { commit: '0a' }, true],
      ['not proven', { evidence: no }, true],
      ['the commit is not on GitHub', { github: 'push it first' }, false],
      ['this PC was asked for', { where: 'pc' }, false],
      ['the switch is off and this PC was asked for', { where: 'pc', githubDecides: OFF }, false],
    ]) assert.deepStrictEqual([at(more).counts, at(more).beside], ['pc', beside], what);
    assert.match(at({ githubDecides: OFF }).why.join(), /switch in tools\/jobs\.json is off/);
    assert.match(at({ github: 'push it first' }).why.join(), /can't take it now: push it first/);
    // a busy GitHub is waited for, and a run that is there already is used, whether or not others wait here
    for (const github of ['8 machine(s) are busy: try again when a run has ended', 'this commit has its twin already (completed): u', 'gh: API rate limit exceeded for user ID 1 (HTTP 403)']) for (const line of [0, 5]) assert.strictEqual(at({ github, line }).counts, 'github');
    t.JOBS['pc-only'] = { ...t.JOBS['suite-tests'], notOnGithub: 'a reason' };
    try {
      assert.deepStrictEqual([at({ job: 'pc-only' }).counts, at({ job: 'pc-only' }).beside], ['pc', false]);
      assert.match(j.whereText({ job: 'pc-only' }, { job: 'pc-only', line: 2, github: null, evidence: no, githubDecides: OFF }), /GitHub +no: a reason/);
    } finally {
      delete t.JOBS['pc-only'];
    }
  });

  await test('the switch in the repository is what the author said: each kind once its comparison matched', () => {
    assert.deepStrictEqual(j.readSwitch().githubDecides, { gradle: true, servers: true }, 'turned by the author\'s word only: then change this test with it');
    assert.strictEqual(j.readSwitch().pairsNeeded, 1);
    assert.deepStrictEqual(j.readSwitch().onePairForAll, ['servers']);
    const f = path.join(fs.mkdtempSync(path.join(os.tmpdir(), 'jobs-test-')), 'jobs.json');
    for (const [bad, why] of [[{ githubDecides: true }, /true or false for each/], [{ githubDecides: { gradle: true } }, /true or false for each/], [{ githubDecides: { gradle: true, servers: 'yes' } }, /true or false for each/], [{ pairsNeeded: 0 }, /pairsNeeded/], [{ settled: ['9'] }, /settled/], [{ onePairForAll: ['server'] }, /onePairForAll/], [{ onePairForAll: undefined }, /onePairForAll/]]) {
      fs.writeFileSync(f, JSON.stringify({ githubDecides: ON, ...needed, ...bad }));
      assert.throws(() => j.readSwitch(f), why);
    }
    fs.rmSync(path.dirname(f), { recursive: true });
    for (const [name, job] of Object.entries(t.JOBS)) assert.strictEqual(job.kind, /server|^(faults|rows)-/.test(name) ? 'servers' : 'gradle', name);
  });

  // A stand-in for GitHub, and for this PC's side.
  const world = (more = {}) => {
    const w = { did: [], said: [], refuse: null, result: null, pc: 0, open: [] };
    w.github = {
      start: (o) => { w.did.push(o.again ? 'again' : 'start'); const no = Array.isArray(w.refuse) ? w.refuse.shift() : w.refuse; if (no) throw new Error(no); return 7; },
      waitFor: async (o, { after }) => { w.did.push(`wait ${after}`); return Array.isArray(w.result) ? w.result.shift() : w.result; },
      limitMs: () => 20 * 60000, isClean: () => true, uncompared: () => w.open.splice(0), compare: (p) => w.did.push(`compare ${p.commit}`),
    };
    w.state = { job: 'suite-tests', line: 5, github: null, evidence: no, githubDecides: OFF, commit: 'a1', ...more };
    w.run = (opts = {}) => j.run({ job: 'suite-tests', ...opts }, { github: w.github, look: () => w.state, log: (x) => w.said.push(x), sleep: async (ms) => { w.slept = (w.slept || 0) + ms; }, runHere: async () => { w.did.push('pc'); return w.pc; } });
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

  const on = (more = {}) => Object.assign(world({ evidence: yes, githubDecides: ON, line: 0 }), more);
  await test('with the switch on GitHub\'s result counts, and this PC does nothing', async () => {
    const w = on({ result: { ...verdicts(true, 1), url: 'u' }, pc: 9 });
    assert.strictEqual(await w.run(), 1);
    assert.deepStrictEqual(w.did, ['start', 'wait 7'], 'and it waits for a run newer than the last one');
    assert.ok(w.said.includes('FAILS b: fails'));
    assert.match(w.said.join('\n'), /GitHub's result counts: 2 verdict\(s\), exit 1 \(u\)/);
    const there = on({ result: verdicts(true), refuse: 'this commit has its twin already (completed, success): u' });
    assert.strictEqual(await there.run(), 0);
    assert.deepStrictEqual(there.did, ['start', 'wait 0'], 'a run that is there already will do');
  });

  await test('with the switch on, a GitHub that fails is asked once more, a full one waited for, and then this PC runs it', async () => {
    const cut = verdicts(false, 1);
    const second = on({ result: [cut, verdicts(true)] });
    assert.strictEqual(await second.run(), 0);
    assert.deepStrictEqual(second.did, ['start', 'wait 7', 'again', 'wait 7']);
    const twice = on({ result: [cut, cut], pc: 1 });
    assert.strictEqual(await twice.run(), 1);
    assert.deepStrictEqual(twice.did, ['start', 'wait 7', 'again', 'wait 7', 'pc']);
    const over = on({ result: { done: false, why: 'no result after 90 minutes', final: true } });
    assert.strictEqual(await over.run(), 0);
    assert.deepStrictEqual(over.did, ['start', 'wait 7', 'pc']);
    assert.match(over.said.join('\n'), /no result after 90 minutes/);
    const full = '8 machine(s) are busy with twin runs: try again when a run has ended';
    const soon = on({ refuse: [full, full], result: verdicts(true) });
    assert.strictEqual(await soon.run(), 0);
    assert.deepStrictEqual([soon.did, soon.slept], [['start', 'start', 'start', 'wait 7'], 600000]);
    const limited = on({ refuse: ['gh api x failed: gh: API rate limit exceeded for user ID 1 (HTTP 403)'], result: verdicts(true) });
    assert.strictEqual(await limited.run(), 0);
    assert.deepStrictEqual([limited.did, limited.slept], [['start', 'start', 'wait 7'], 20 * 60000], 'until the reset, and then it goes on');
    assert.match(limited.said.join('\n'), /used up .*waiting until/);
    const always = on({ refuse: 'API rate limit exceeded' });
    await always.run();
    assert.deepStrictEqual([always.did.filter((x) => x === 'start').length, always.did[always.did.length - 1]], [4, 'pc'], 'three waits of 20 minutes are the hour');
    const never = on({ refuse: full });
    await never.run();
    assert.deepStrictEqual([never.did.filter((x) => x === 'start').length, never.did[never.did.length - 1], never.slept], [13, 'pc', 60 * 60000]);
    const refused = on({ refuse: 'gh failed' });
    await refused.run();
    assert.deepStrictEqual(refused.did, ['start', 'pc']);
  });

  await test('GitHub alone: the rows first, the faults only if they pass, a full GitHub waited for longer, and never this PC', async () => {
    const go = async (w, jobs = ['rows-stint', 'faults-stint'], more = {}, deps = {}) => j.onGithub({ jobs, ...more }, { github: w.github, given: { githubDecides: OFF, ...needed }, commit: 'a1', ...deps, log: (x) => w.said.push(x), sleep: async (ms) => { w.slept = (w.slept || 0) + ms; } });
    const good = world();
    good.result = [verdicts(true), verdicts(true)];
    assert.strictEqual(await go(good), 0);
    assert.deepStrictEqual(good.did, ['start', 'wait 7', 'start', 'wait 7']);
    assert.match(good.said.join('\n'), /an early look/);
    for (const [says, given, commit] of [[/this result counts/, { onePairForAll: ['servers'] }, 'a1'], [/one commit in sixteen/, { onePairForAll: ['servers'] }, '0a'], [/once one run of this very job/, {}, 'a1']]) {
      const w = world();
      w.result = verdicts(true);
      await go(w, ['rows-stint'], {}, { given: { ...needed, githubDecides: { gradle: true, servers: true }, ...given }, commit });
      assert.match(w.said.join('\n'), says);
    }
    const broken = world();
    broken.result = [{ ...verdicts(true, 1), failed: ['FAIL  command 3'], url: 'u' }];
    assert.strictEqual(await go(broken), 1);
    assert.deepStrictEqual(broken.did, ['start', 'wait 7'], 'no fault is planted on broken rows');
    assert.ok(broken.said.includes('FAIL  command 3') && broken.said.includes('FAILS b: fails'));
    const none = world();
    none.result = verdicts(false);
    assert.strictEqual(await go(none), j.NO_RESULT);
    assert.match(none.said.join('\n'), /that is no pass/);
    const full = world();
    full.refuse = '8 machine(s) are busy with twin runs: try again when a run has ended';
    assert.strictEqual(await go(full), j.NO_RESULT);
    assert.strictEqual(full.slept, 240 * 60000);
  });

  await test('a wait outlasts the hour\'s limit, but not a GitHub that stays out of reach', async () => {
    const lines = t.resultLines({ job: 'suite-tests', only: null, commit: 'c', exit: 0 }, { verdicts: new Map([['a', 'passes']]), done: true }).join('\n');
    let slept = 0;
    const after = (times, why) => {
      let n = 0;
      const gh = ([, url]) => {
        if (n++ < times) throw new Error(why);
        if (/runs\?per_page/.test(url)) return JSON.stringify({ workflow_runs: [{ id: 9, display_title: t.titleOf('suite-tests', undefined, 'c'), status: 'completed', conclusion: 'success', html_url: 'u' }] });
        return /\/jobs\?/.test(url) ? '{"jobs":[{"id":1}]}' : lines;
      };
      return t.waitFor({ job: 'suite-tests' }, { sleep: async (ms) => { slept = ms; }, limit: () => 1234, log: () => {}, gh: (args) => gh(args[1].startsWith('--') ? args.slice(1) : args), commit: 'c' });
    };
    assert.strictEqual((await after(55, 'gh: API rate limit exceeded for user ID 1')).done, true);
    assert.strictEqual(slept, 1234, 'until the reset');
    assert.strictEqual((await after(9, 'no such host')).done, true);
    const lost = await after(500, 'no such host');
    assert.deepStrictEqual([lost.done, lost.final], [false, true]);
    assert.match(lost.why, /can't be reached: no such host/);
  });

  await test('a mod\'s name stands for its rows; with --only for those of its faults, and all of them only by the job\'s name', () => {
    assert.deepStrictEqual(j.parseArgs(['github', 'stint']), { command: 'github', jobs: ['rows-stint'] });
    assert.deepStrictEqual(j.parseArgs(['github', 'faults-stint']), { command: 'github', jobs: ['faults-stint'] });
    assert.deepStrictEqual(j.parseArgs(['github', 'stint', '--only', 'the ']), { command: 'github', jobs: ['faults-stint'], only: 'the ' });
    assert.deepStrictEqual(j.parseArgs(['github', 'suite-tests']), { command: 'github', jobs: ['suite-tests'] });
    for (const bad of [['github'], ['github', 'nomod'], ['github', 'stint', '--only', '$(x)'], ['github', 'stint', '--part', '1/2']]) assert.throws(() => j.parseArgs(bad), Error, bad.join(' '));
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
    assert.deepStrictEqual(['MISSED: x', 'fails', 'BITES: x', 'BITES in ATest', 'passes'].map(t.isCaught), [false, false, true, true, false]);
    assert.ok(fs.readFileSync(path.join(__dirname, 'github-twin.js'), 'utf8').includes('failing, caught })'), 'and a pair keeps their number');
  });

  await test('the words a caller can say, and what a cloud session is told', () => {
    assert.deepStrictEqual(j.parseArgs(['run', 'anneal-mutants', '--only', 'the ', '--where', 'pc']), { command: 'run', where: 'pc', job: 'anneal-mutants', only: 'the ' });
    for (const bad of [[], ['run'], ['run', 'x'], ['run', 'suite-tests', '--where', 'github'], ['here', 'suite-tests', '--where', 'pc'], ['run', 'suite-tests', '--only', 'x'], ['run', 'stint-mutants', '--part', '1/4'], ['here', 'stint-mutants', '--part', '5/4'], ['here', 'suite-tests', '--part', '1/4'], ['status', 'x'], ['run', 'anneal-mutants', '--only', '$(x)']]) assert.throws(() => j.parseArgs(bad), Error, bad.join(' '));
    assert.match(j.brief({ job: 'suite-tests' }), /node tools\/jobs\.js here suite-tests\n/);
    assert.deepStrictEqual(j.parseArgs(['here', 'stint-mutants', '--part', '2/4']), { command: 'here', part: '2/4', job: 'stint-mutants' });
    assert.match(j.whereText({ job: 'stint-mutants' }, { job: 'stint-mutants', line: 2, github: null, evidence: no, githubDecides: OFF }), /GitHub +yes, at once, in 4 parts, 3 at a time/);
    assert.match(j.statusText({ githubDecides: ON, ...needed }, [pair(1, { failing: 1 })], 0, 'x'), /suite-tests +gradle +on GitHub: 1 matching pair/);
  });

  console.log(`${passed} tests passed`);
})().catch((e) => {
  console.error(e);
  process.exitCode = 1;
});
