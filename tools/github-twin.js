#!/usr/bin/env node
// github-twin: runs the same job for the same commit on this PC and on GitHub, and compares the verdicts name by name.
// GitHub's run only shows whether it could be trusted one day; whose result counts is said in tools/jobs.js, which starts
// both sides by itself (`node tools/jobs.js run <job>`). The checks a pull request needs don't change.
//
//   node tools/github-twin.js start <job> [--only <name prefix>] [--again]   GitHub's side, for this checkout's commit
//   node tools/github-twin.js local <job> [--only <name prefix>]             this PC's side, logged for the comparison
//   node tools/github-twin.js compare <job> [--only <name prefix>] [--commit <sha>]
//                                 exit 0: every verdict agrees; 1: some differ; 3: one side has none yet
//   node tools/github-twin.js pairs                                          the comparisons so far, per job
//
// start and local want a clean checkout, and start one whose commit is its branch's tip on GitHub. start refuses:
//   - while MAX_ACTIVE twin runs wait or run, whichever session began them;
//   - while a pull request's own checks wait for a runner (they go first);
//   - a commit whose twin of that job is under way or has a verdict, unless --again.
// Starting a job again on the same branch cancels its older run there (the workflow's concurrency group).
// The workflow is .github/workflows/twin.yml: started by hand only, no secrets, nothing uploaded. Its log is all there
// is, and a job may never print or keep Minecraft's own files.
// Test: node tools/test-github-twin.js

const fs = require('fs');
const os = require('os');
const path = require('path');
const { spawn, spawnSync } = require('child_process');

const ROOT = path.resolve(__dirname, '..');
const REPO = 'acemagex/Faetouched';
const WORKFLOW = 'twin.yml';
const MAX_ACTIVE = 8;
const STORE = path.join(os.homedir(), 'faetouched-twins'); // logs and pairs.jsonl, shared by every checkout
const ACTIVE = ['queued', 'in_progress', 'waiting', 'requested', 'pending'];

// What a job runs, and how its verdicts are read: read(text, { exit, root, from }). notOnGithub: why it can never run on a
// machine that isn't this PC. The workflow offers all the others (tested).
const LOCAL_JARS = 'it compiles against mod jars that lie only on this PC';
const JOBS = {
  'anneal-mutants': { what: "Anneal's planted faults", command: ['tools/anneal-mutants.js'], only: true, read: mutantVerdicts },
  'effluvia-mutants': { what: "Effluvia's planted faults", command: ['tools/effluvia-mutants.js'], only: true, read: effluviaVerdicts },
  'handandhearth-mutants': { what: "Hand and Hearth's planted faults", command: ['tools/handandhearth-mutants.js'], only: true, read: mutantVerdicts },
  'suite-tests': { what: "every suite mod's unit tests", command: ['tools/suite.js', 'gradle', 'test', '--rerun', '--continue'], read: testVerdicts('suite') },
  'fixes-tests': { what: "the Fixes' unit tests", command: ['tools/fixes.js', 'gradle', 'test', '--rerun', '--continue'], read: testVerdicts('fixes') },
  'cantrip-mutants': { what: "Cantrip's planted faults", command: ['tools/cantrip-mutants.js'], only: true, read: mutantVerdicts, notOnGithub: LOCAL_JARS },
  'knack-mutants': { what: "Knack's planted faults", command: ['tools/knack-mutants.js'], only: true, read: mutantVerdicts, notOnGithub: LOCAL_JARS },
  'stint-mutants': { what: "Stint's planted faults", command: ['tools/stint-mutants.js'], only: true, read: mutantVerdicts, notOnGithub: LOCAL_JARS },
  'trellis-mutants': { what: "Trellis's planted faults", command: ['tools/trellis-mutants.js'], only: true, read: mutantVerdicts, notOnGithub: LOCAL_JARS },
  'suite-server': { what: 'the suite on bare servers: all its mods, then each with only what it requires', command: ['tools/suite-server.js'], read: serverVerdicts },
};

// ---------- verdicts ----------

// GitHub puts a time before each line, and either side may colour it.
const plain = (text) => text.replace(new RegExp(`${String.fromCharCode(27)}\\[[0-9;]*[A-Za-z]`, 'g'), '').split(/\r?\n/).map((l) => l.replace(/^\uFEFF?\d{4}-\d\d-\d\dT[\d:.]+Z /, ''));

// A mutant tool's log: { verdicts: Map(name -> verdict), done }. done: it came to its end, so none is missing.
function mutantVerdicts(text) {
  const verdicts = new Map();
  let done = false;
  for (const line of plain(text)) {
    let m;
    if (/^[a-z]+-mutants: the clean copy passes$/.test(line)) verdicts.set('(the clean copy)', 'passes');
    else if (/^[a-z]+-mutants: the clean copy's tests fail/.test(line)) { verdicts.set('(the clean copy)', 'fails'); done = true; }
    else if ((m = /^(BITES |MISSED) (.+) \(expected a failure in (\w+)(?:; (.+))?\)$/.exec(line))) {
      if (verdicts.has(m[2])) throw new Error(`two verdicts for "${m[2]}" in one log`);
      verdicts.set(m[2], `${m[1].trim()} in ${m[3]}${m[4] ? `: ${m[4]}` : ''}`);
    } else if ((m = /^(BITES |MISSED) (.+) \[([^\]]*)\]$/.exec(line))) { // Cantrip's
      if (verdicts.has(m[2])) throw new Error(`two verdicts for "${m[2]}" in one log`);
      verdicts.set(m[2], `${m[1].trim()}: ${m[3]}`);
    } else if (/^[a-z]+-mutants: (OK, each of the \d+ mutant|\d+ of \d+ mutant)/.test(line)) done = true;
  }
  return { verdicts, done };
}

// Effluvia's log: "ok    <name>: 40 tests completed, 1 failed" and "BAD   <name>: <why>".
function effluviaVerdicts(text) {
  const verdicts = new Map();
  let done = false;
  for (const line of plain(text)) {
    let m;
    if (line === 'ok    the clean copy passes') verdicts.set('(the clean copy)', 'passes');
    else if (/^effluvia-mutants: the clean copy fails/.test(line)) { verdicts.set('(the clean copy)', 'fails'); done = true; }
    else if ((m = /^(ok   |BAD  ) (.+?): (.*)$/.exec(line))) {
      if (verdicts.has(m[2])) throw new Error(`two verdicts for "${m[2]}" in one log`);
      verdicts.set(m[2], `${m[1] === 'BAD  ' ? 'MISSED' : 'BITES'}: ${m[3]}`);
    } else if (/^(all \d+ mutants were noticed|\d+ of \d+ wrong)$/.test(line)) done = true;
  }
  return { verdicts, done };
}

// What stopped a run that says nothing about the code: such a run has no result.
const NOT_THE_CODE = /Could not (resolve|GET|HEAD|download)|No space left|OutOfMemoryError|ended after its time limit|Unable to tunnel|No JDK 21|no JDK 21/;

// Gradle's tests: one verdict per test from the report files this run wrote, one per task that failed, and one for the run.
function testVerdicts(folder) {
  return (text, { exit, root = ROOT, from = 0 }) => {
    const verdicts = new Map([['(the run)', exit === 0 ? 'passes' : 'fails']]);
    const cause = exit !== 0 && NOT_THE_CODE.exec(text);
    if (cause) return { verdicts, done: false, why: cause[0] };
    for (const m of plain(text).join('\n').matchAll(/^> Task (:\S+) FAILED$/gm)) verdicts.set(`task ${m[1]}`, 'fails');
    const reports = [];
    const walk = (dir, deep) => {
      if (!fs.existsSync(dir)) return;
      for (const e of fs.readdirSync(dir, { withFileTypes: true })) {
        const f = path.join(dir, e.name);
        if (e.isDirectory() && deep > 0) walk(f, deep - 1);
        else if (/^TEST-.*\.xml$/.test(e.name) && fs.statSync(f).mtimeMs >= from) reports.push(f);
      }
    };
    const base = path.join(root, folder);
    for (const mod of ['', ...(fs.existsSync(base) ? fs.readdirSync(base) : [])]) walk(path.join(base, mod, 'build', 'test-results'), 1);
    for (const f of reports) {
      const mod = path.relative(base, f).split(path.sep)[0];
      for (const [name, v] of junit(fs.readFileSync(f, 'utf8'))) {
        let key = `${mod === 'build' ? '' : `${mod}: `}${name}`;
        for (let n = 2; verdicts.has(key); n++) key = `${key.replace(/ #\d+$/, '')} #${n}`; // a test repeated under one name
        verdicts.set(key, v);
      }
    }
    return reports.length || exit !== 0 ? { verdicts, done: true } : { verdicts, done: false, why: 'it passed without running one test' };
  };
}

// The tests in one of Gradle's report files: [[Class > test, verdict]].
function junit(xml) {
  const read = (s) => s.replace(/&lt;/g, '<').replace(/&gt;/g, '>').replace(/&quot;/g, '"').replace(/&apos;/g, "'").replace(/&#(\d+);/g, (_, n) => String.fromCodePoint(Number(n))).replace(/&amp;/g, '&');
  return [...xml.matchAll(/<testcase name="([^"]*)" classname="([^"]*)"[^>]*?(\/>|>([\s\S]*?)<\/testcase>)/g)]
    .map((m) => [`${read(m[2]).replace(/^.*\./, '')} > ${read(m[1])}`, /<(failure|error)\b/.test(m[4] || '') ? 'fails' : /<skipped\b/.test(m[4] || '') ? 'skipped' : 'passes']);
}

// tools/suite-server.js's log: the rules, each outside mod's file, and one verdict per server, named after its suite mods.
// It stops at the first server that fails, on both sides alike.
function serverVerdicts(text, { exit }) {
  const verdicts = new Map();
  const no = (why) => ({ verdicts, done: false, why });
  let server = null; // the one that has no verdict yet
  let bad = [];
  let all = false;
  for (const line of plain(text)) {
    let m;
    if (line === 'suite-server: the jars keep the rules') verdicts.set('(the rules)', 'passes');
    else if ((m = /^suite-server: outside mod (\w+): ([0-9a-f]{40})$/.exec(line))) verdicts.set(`(outside mod ${m[1]})`, m[2]);
    else if (/^suite: node .*headless-test\.js/.test(line)) {
      const mods = [...line.matchAll(/[\\/]([a-z0-9_]+)-\d[^\\/ "]*\.jar(?=["\s]|$)/g)].map((x) => x[1]);
      server = `server with ${[...new Set(mods)].sort().join(', ')}`;
      if (verdicts.has(server)) throw new Error(`two verdicts for "${server}" in one log`);
      bad = [];
    } else if (server && (m = /^FAIL +([^:]+): (.*)$/.exec(line))) {
      if (/it was killed|did not stop within|time limit/.test(m[2])) return no(`${server}: ${m[2]}`); // too slow, or cut off
      bad.push(m[1]);
    } else if (server && /^suite: .*every check passed$/.test(line)) {
      verdicts.set(server, 'passes');
      server = null;
    } else if (line === 'suite-server: every server passed') all = true;
  }
  const cause = exit !== 0 && NOT_THE_CODE.exec(text);
  if (cause) return no(cause[0]);
  if (exit === 0) return all && !server ? { verdicts, done: true } : no('it passed without showing every server');
  if (exit !== 1) return no(`exit code ${exit}`);
  if (!verdicts.has('(the rules)')) verdicts.set('(the rules)', 'fails');
  else if (server && (bad.length || /not in the server log: /.test(text))) verdicts.set(server, `fails: ${bad.join(', ') || 'a mod did not say that it loaded'}`);
  else return no('it stopped between two servers');
  return { verdicts, done: true };
}

const isFailure = (v) => /^(MISSED|fails)/.test(v);

// ---- one form for every result, whatever ran where: lines at the end of the job's log (tools/jobs.js, `here`).
function resultLines(about, { verdicts, done, why }) {
  return [...[...verdicts].map((v) => `JOB VERDICT ${JSON.stringify(v)}`), `JOB END ${JSON.stringify({ ...about, verdicts: verdicts.size, done, ...(why ? { why } : {}) })}`];
}

// A log's result: { verdicts, done, about }, or null if the log has no result lines. Cut short, it is not done.
function readResult(text) {
  const verdicts = new Map();
  let about = null;
  for (const line of plain(text)) {
    if (line.startsWith('JOB VERDICT ')) verdicts.set(...JSON.parse(line.slice(12)));
    else if (line.startsWith('JOB END ')) about = JSON.parse(line.slice(8));
  }
  if (!about && !verdicts.size) return null;
  return { verdicts, done: Boolean(about) && about.done && about.verdicts === verdicts.size, about, exit: about ? about.exit : null };
}

// A side's result; a log from before the result lines is read by its job's own rule.
const sideOf = (job, text) => readResult(text) || JOBS[job].read(text, { exit: null });

// Every difference between the two sides, by name; and what agrees.
function compareVerdicts(here, there) {
  const out = { same: [], differ: [] };
  for (const name of new Set([...here.verdicts.keys(), ...there.verdicts.keys()])) {
    const a = here.verdicts.get(name) || 'no verdict';
    const b = there.verdicts.get(name) || 'no verdict';
    (a === b ? out.same : out.differ).push({ name, here: a, there: b });
  }
  return out;
}

// ---------- the two sides ----------

const run = (cmd, args) => {
  const r = spawnSync(cmd, args, { cwd: ROOT, encoding: 'utf8', maxBuffer: 1 << 28 });
  if (r.error || r.status !== 0) throw new Error(`${cmd} ${args.slice(0, 3).join(' ')} failed: ${(r.error ? r.error.message : r.stderr || r.stdout).trim().slice(0, 400)}`);
  return r.stdout;
};

function cleanCommit() {
  const dirty = run('git', ['status', '--porcelain']).trim();
  if (dirty) throw new Error(`this checkout has changes that no commit holds, so the two sides would not run the same:\n${dirty.split('\n').slice(0, 10).join('\n')}`);
  return run('git', ['rev-parse', 'HEAD']).trim();
}

const titleOf = (job, only, commit) => `twin ${job}${only ? ` [${only}]` : ''} @ ${commit}`;
const logName = (job, only, commit) => `${commit.slice(0, 12)}-${job}${only ? `-${only.replace(/[^A-Za-z0-9]+/g, '_')}` : ''}.log`;
const twins = (gh) => JSON.parse(gh(['run', 'list', '-R', REPO, '-w', WORKFLOW, '-L', '100', '--json', 'databaseId,displayTitle,status,conclusion,url']));

// Why GitHub's side may not start now, or null.
function refusal({ title, runs, checks, again }) {
  const mine = runs.filter((r) => r.displayTitle === title);
  if (!again) {
    const there = mine.find((r) => ACTIVE.includes(r.status) || ['success', 'failure'].includes(r.conclusion));
    if (there) return `this commit has its twin already (${there.status}${there.conclusion ? `, ${there.conclusion}` : ''}): ${there.url}`;
  }
  const active = runs.filter((r) => ACTIVE.includes(r.status));
  if (active.length >= MAX_ACTIVE) return `${active.length} twin runs wait or run already, and ${MAX_ACTIVE} is the most: try again when one has ended`;
  const waiting = checks.filter((r) => ACTIVE.includes(r.status) && r.status !== 'in_progress');
  if (waiting.length) return `${waiting.length} run(s) of the usual checks wait for a runner, and they go first: try again in a few minutes`;
  return null;
}

const isClean = () => !run('git', ['status', '--porcelain']).trim();
const activeRuns = (gh = (args) => run('gh', args)) => twins(gh).filter((r) => ACTIVE.includes(r.status)).length;

// Throws, or says why GitHub's side may not start now; null if it may.
function whyNotNow(opts, gh = (args) => run('gh', args)) {
  if (JOBS[opts.job].notOnGithub) throw new Error(`GitHub never runs ${opts.job}: ${JOBS[opts.job].notOnGithub}`);
  const commit = cleanCommit();
  const branch = run('git', ['rev-parse', '--abbrev-ref', 'HEAD']).trim();
  if (branch === 'HEAD') throw new Error('this checkout is on no branch, and GitHub runs a branch');
  const tip = run('git', ['ls-remote', 'origin', `refs/heads/${branch}`]).split(/\s/)[0];
  if (tip !== commit) throw new Error(`GitHub has ${tip ? tip.slice(0, 8) : 'nothing'} for ${branch}, and this checkout is at ${commit.slice(0, 8)}: push it first`);
  const title = titleOf(opts.job, opts.only, commit);
  const checks = JSON.parse(gh(['run', 'list', '-R', REPO, '-w', 'checks.yml', '-L', '40', '--json', 'status']));
  return refusal({ title, runs: twins(gh), checks, again: opts.again });
}

function start(opts, gh = (args) => run('gh', args)) {
  const no = whyNotNow(opts, gh);
  if (no) throw new Error(no);
  const commit = cleanCommit();
  const branch = run('git', ['rev-parse', '--abbrev-ref', 'HEAD']).trim();
  const title = titleOf(opts.job, opts.only, commit);
  gh(['workflow', 'run', WORKFLOW, '-R', REPO, '--ref', branch, '-f', `job=${opts.job}`, '-f', `only=${opts.only || ''}`, '-f', `commit=${commit}`]);
  console.log(`github-twin: started "${title}"\ngithub-twin: this PC's side: node tools/github-twin.js local ${opts.job}${opts.only ? ` --only "${opts.only}"` : ''}`);
}

function local(opts) {
  const commit = cleanCommit();
  fs.mkdirSync(STORE, { recursive: true });
  const file = path.join(STORE, logName(opts.job, opts.only, commit));
  const part = `${file}.${process.pid}.part`; // a run that is stopped leaves no log to compare
  const out = fs.createWriteStream(part);
  const child = spawn(process.execPath, ['tools/jobs.js', 'here', opts.job, ...(opts.only ? ['--only', opts.only] : [])], { cwd: ROOT, stdio: ['ignore', 'pipe', 'pipe'] });
  for (const [from, to] of [[child.stdout, process.stdout], [child.stderr, process.stderr]]) from.on('data', (d) => { out.write(d); to.write(d); });
  child.on('close', (code) => out.end(() => {
    let changed = null;
    try {
      changed = cleanCommit() !== commit;
    } catch (e) {
      changed = e.message;
    }
    if (changed) {
      console.error(`github-twin: the checkout changed while it ran, so this log is of no use for a comparison (${part})`);
      process.exit(2);
    }
    fs.renameSync(part, file);
    console.log(`github-twin: logged ${file}`);
    process.exit(code === null ? 2 : code);
  }));
}

function theirResult(job, theirs, gh) {
  const id = JSON.parse(gh(['api', `repos/${REPO}/actions/runs/${theirs.databaseId}/jobs`])).jobs[0].id;
  return sideOf(job, gh(['api', '--allow-escape-sequences', `repos/${REPO}/actions/jobs/${id}/logs`]));
}

const readPairs = (file = path.join(STORE, 'pairs.jsonl')) => (fs.existsSync(file) ? fs.readFileSync(file, 'utf8').split('\n').filter(Boolean).map((l) => JSON.parse(l)) : []);

// This PC's results of the last two weeks whose GitHub side has ended and that were not compared with it.
function uncompared(gh = (args) => run('gh', args), store = STORE) {
  if (!fs.existsSync(store)) return [];
  const known = new Set(readPairs(path.join(store, 'pairs.jsonl')).map((p) => p.run));
  const mine = [];
  for (const f of fs.readdirSync(store).filter((x) => x.endsWith('.log'))) {
    const file = path.join(store, f);
    if (Date.now() - fs.statSync(file).mtimeMs > 14 * 86400000) continue;
    const r = readResult(fs.readFileSync(file, 'utf8'));
    if (r && r.done) mine.push({ job: r.about.job, only: r.about.only || undefined, commit: r.about.commit });
  }
  if (!mine.length) return [];
  const runs = twins(gh);
  return mine.filter((m) => {
    const theirs = runs.find((r) => r.displayTitle === titleOf(m.job, m.only, m.commit) && r.conclusion !== 'cancelled');
    return theirs && theirs.status === 'completed' && !known.has(theirs.databaseId);
  });
}

// GitHub's result, once its run has ended; null if it was cancelled or never appears.
async function waitFor(opts, { sleep, gh = (args) => run('gh', args), minutes = 90 } = {}) {
  const title = titleOf(opts.job, opts.only, cleanCommit());
  for (let i = 0; i < minutes * 2; i++) {
    await sleep(30000);
    const theirs = twins(gh).find((r) => r.displayTitle === title);
    if (theirs && theirs.status === 'completed') return theirs.conclusion === 'cancelled' ? null : theirResult(opts.job, theirs, gh);
  }
  return null;
}

function compare(opts, gh = (args) => run('gh', args)) {
  const commit = opts.commit ? run('git', ['rev-parse', '--verify', `${opts.commit}^{commit}`]).trim() : run('git', ['rev-parse', 'HEAD']).trim();
  const title = titleOf(opts.job, opts.only, commit);
  const file = path.join(STORE, logName(opts.job, opts.only, commit));
  const notYet = (why) => { console.log(`github-twin: no comparison yet: ${why}`); return 3; };
  if (!fs.existsSync(file)) return notYet(`this PC has no finished log of ${title}`);
  const theirs = twins(gh).find((r) => r.displayTitle === title && r.conclusion !== 'cancelled');
  if (!theirs) return notYet(`GitHub has no run "${title}"`);
  if (theirs.status !== 'completed') return notYet(`GitHub's run is ${theirs.status}: ${theirs.url}`);
  const here = sideOf(opts.job, fs.readFileSync(file, 'utf8'));
  const there = theirResult(opts.job, theirs, gh);
  for (const [side, r] of [['this PC', here], ['GitHub', there]]) {
    if (!r.done || !r.verdicts.size) return notYet(`${side}'s run did not come to its end (${r.verdicts.size} verdict(s)); look at ${side === 'GitHub' ? theirs.url : file}`);
  }
  const c = compareVerdicts(here, there);
  for (const d of c.differ) console.log(`DIFFERS ${d.name}\n    this PC: ${d.here}\n    GitHub:  ${d.there}`);
  const failing = [...here.verdicts.values()].filter(isFailure).length;
  fs.appendFileSync(path.join(STORE, 'pairs.jsonl'), `${JSON.stringify({ at: new Date().toISOString(), job: opts.job, only: opts.only || null, commit, run: theirs.databaseId, same: c.same.length, differ: c.differ.map((d) => d.name), failing })}\n`);
  console.log(`github-twin: ${title}: ${c.same.length} verdict(s) agree, ${c.differ.length} differ; ${failing} of this PC's are failures (${theirs.url})`);
  return c.differ.length ? 1 : 0;
}

// One pair per GitHub run, its latest comparison.
function pairSummary(lines) {
  const byRun = new Map(lines.map((l) => [l.run, l]));
  const jobs = {};
  for (const p of byRun.values()) {
    const j = (jobs[p.job] = jobs[p.job] || { pairs: 0, matching: 0, withFailures: 0, commits: new Set() });
    j.pairs++;
    j.commits.add(p.commit);
    if (!p.differ.length) j.matching++;
    if (p.failing) j.withFailures++;
  }
  return Object.entries(jobs).map(([job, j]) => `${job}: ${j.pairs} pair(s) on ${j.commits.size} commit(s), ${j.matching} matching, ${j.withFailures} on code that must fail`);
}

// ---------- the command line ----------

const USAGE = `usage: node tools/github-twin.js start|local|compare <job> [--only <name prefix>] [--again] [--commit <sha>], or pairs
jobs: ${Object.keys(JOBS).join(', ')}`;

function parseArgs(argv) {
  const [command, ...rest] = argv;
  if (command === 'pairs' && !rest.length) return { command };
  if (!['start', 'local', 'compare'].includes(command)) throw new Error(USAGE);
  const opts = { command, job: rest.shift() };
  if (!Object.prototype.hasOwnProperty.call(JOBS, opts.job || '')) throw new Error(`no such job: ${opts.job || '(none given)'}\n${USAGE}`);
  while (rest.length) {
    const a = rest.shift();
    if (a === '--again' && command === 'start') opts.again = true;
    else if (a === '--only' && JOBS[opts.job].only && rest.length) opts.only = rest.shift();
    else if (a === '--commit' && command === 'compare' && rest.length) opts.commit = rest.shift();
    else throw new Error(`unknown or incomplete option ${a}\n${USAGE}`);
  }
  // It becomes part of a run's title and a shell variable there: words only.
  if (opts.only !== undefined && !/^[A-Za-z0-9][A-Za-z0-9 ,.'-]{0,80}$/.test(opts.only)) throw new Error('--only takes letters, digits, spaces and , . \' - only');
  return opts;
}

function main() {
  try {
    const opts = parseArgs(process.argv.slice(2));
    if (opts.command === 'pairs') {
      console.log(pairSummary(readPairs()).join('\n') || 'github-twin: no pair compared yet');
    } else if (opts.command === 'start') start(opts);
    else if (opts.command === 'local') local(opts);
    else process.exit(compare(opts));
  } catch (e) {
    console.error(`github-twin: ${e.message}`);
    process.exit(2);
  }
}

if (require.main === module) main();

module.exports = { JOBS, MAX_ACTIVE, start, whyNotNow, waitFor, uncompared, compare, readPairs, activeRuns, isClean, isFailure, resultLines, readResult, junit, serverVerdicts, effluviaVerdicts, testVerdicts, mutantVerdicts, compareVerdicts, refusal, titleOf, logName, parseArgs, pairSummary };
