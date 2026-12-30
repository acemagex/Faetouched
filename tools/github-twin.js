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
//   - when it would bring the busy machines over MAX_MACHINES, whichever session began the others;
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
const { isLimited, limitMs, limitText } = require('./gh-limit.js');

const ROOT = path.resolve(__dirname, '..');
const REPO = 'acemagex/Faetouched';
const WORKFLOW = 'twin.yml';
const MAX_MACHINES = 14; // busy at once, over all sessions; GitHub's own limit is 20 jobs for a free account, so two pull requests' checks (3 jobs each) fit beside them
const MAX_PARTS = 8;
const AT_ONCE = 3; // machines one run works on at a time (max-parallel in twin.yml): a set that wanted 8 at once waited longest
const FAULTS_A_MACHINE = 12;
const STORE = path.join(os.homedir(), 'faetouched-twins'); // logs and pairs.jsonl, shared by every checkout
const ACTIVE = ['queued', 'in_progress', 'waiting', 'requested', 'pending'];

// What a job runs, and how its verdicts are read: read(text, { exit, root, from }). parts: over how many of GitHub's
// machines it is split there (tools/parts.js), so that none runs long; this PC runs it whole, and the comparison puts the
// parts together. kind: gradle (it compiles and runs plain tests) or servers (it starts bare servers); whose result
// counts is switched per kind (tools/jobs.json). notOnGithub: why it can never run on a machine that isn't this PC.
const MUTANTS = (mod, what, parts) => ({ what, kind: 'gradle', command: [`tools/${mod}-mutants.js`], only: true, read: mutantVerdicts, parts });
const JOBS = {
  'anneal-mutants': MUTANTS('anneal', "Anneal's planted faults"),
  'effluvia-mutants': { what: "Effluvia's planted faults", kind: 'gradle', command: ['tools/effluvia-mutants.js'], only: true, read: effluviaVerdicts, parts: 4 },
  'suite-tests': { what: "every suite mod's unit tests", kind: 'gradle', command: ['tools/suite.js', 'gradle', 'test', '--rerun', '--continue'], read: testVerdicts('suite') },
  'fixes-tests': { what: "the Fixes' unit tests", kind: 'gradle', command: ['tools/fixes.js', 'gradle', 'test', '--rerun', '--continue'], read: testVerdicts('fixes') },
  'cantrip-mutants': MUTANTS('cantrip', "Cantrip's planted faults", 4),
  'handandhearth-mutants': MUTANTS('handandhearth', "Hand and Hearth's planted faults", 4),
  'knack-mutants': MUTANTS('knack', "Knack's planted faults", 2),
  'stint-mutants': MUTANTS('stint', "Stint's planted faults", 4),
  'trellis-mutants': MUTANTS('trellis', "Trellis's planted faults", 2),
  'suite-server': { what: 'the suite on bare servers: all its mods, then each with only what it requires', kind: 'servers', command: ['tools/suite-server.js'], read: serverVerdicts },
  'rows-fixes': { what: "the Fixes' server rows on bare servers: one fix on and off, and the flight command", kind: 'servers', command: ['tools/fixes-server.js'], read: fixesVerdicts },
  ...faultJobs(),
};

// Two jobs per mod with planted faults for its server rows (suite/<mod>/testing/world-faults.json), found and not listed,
// so a new mod's faults need no change here: rows-<mod>, the mod's own rows file and those the faults use, on the code as
// it is, and faults-<mod>, if it has any. Without the faults whose row needs the whole pack: no other machine has it.
function faultJobs(suite = path.join(ROOT, 'suite')) {
  const jobs = {};
  for (const mod of fs.readdirSync(suite).sort()) {
    const file = path.join(suite, mod, 'testing', 'world-faults.json');
    if (!fs.existsSync(file)) continue;
    const { faults, commands } = JSON.parse(fs.readFileSync(file, 'utf8'));
    const bare = faults.filter((f) => f.test === undefined).length;
    if (!bare && !commands) continue;
    jobs[`rows-${mod}`] = { what: `${mod}'s rows on bare servers, no fault planted`, kind: 'servers', command: ['tools/suite-server.js', '--rows', mod], read: faultVerdicts };
    if (bare) jobs[`faults-${mod}`] = { what: `${mod}'s ${bare} planted faults on bare servers`, kind: 'servers', command: ['tools/suite-server.js', '--faults', mod], only: true, read: faultVerdicts, parts: Math.min(MAX_PARTS, Math.ceil(bare / FAULTS_A_MACHINE)) };
  }
  return jobs;
}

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

// tools/fixes-server.js's log: one verdict for each of its three runs.
function fixesVerdicts(text, { exit }) {
  const verdicts = new Map();
  for (const line of plain(text)) {
    const m = /^fixes-server: (mend on|mend off|flight): (passes|fails)$/.exec(line);
    if (m) verdicts.set(m[1], m[2]);
  }
  const cause = exit !== 0 && NOT_THE_CODE.exec(text);
  if (cause) return { verdicts, done: false, why: cause[0] };
  const failed = [...verdicts.values()].includes('fails');
  if (verdicts.size === 3 && exit === (failed ? 1 : 0)) return { verdicts, done: true };
  return { verdicts, done: false, why: `exit code ${exit} after ${verdicts.size} of 3 runs` };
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

// tools/suite-server.js --faults' or --rows' log (tools/suite-world.js): the clean rows, and one verdict per planted fault, without
// what differs from machine to machine (paths, the wording of a build's failure).
function faultVerdicts(text, { exit }) {
  const verdicts = new Map();
  const no = (why) => ({ verdicts, done: false, why });
  const put = (name, v) => {
    if (verdicts.has(name)) throw new Error(`two verdicts for "${name}" in one log`);
    verdicts.set(name, v);
  };
  let faults = 0;
  let total = null;
  for (const line of plain(text)) {
    let m;
    if ((m = /^suite-server: outside mod (\w+): ([0-9a-f]{40})$/.exec(line))) put(`(outside mod ${m[1]})`, m[2]);
    else if ((m = /^world-faults: \w+: the clean tree's rows pass \((\S+)\)$/.exec(line))) put(`(the clean rows in ${m[1]})`, 'passes');
    else if ((m = /^suite: \w+: the clean tree's rows in (\S+) do not all pass \((.*)$/.exec(line))) {
      if (!/^(console commands: stopped at|the build failed)/.test(m[2])) return no(m[2]);
      put(`(the clean rows in ${m[1]})`, 'fails');
      total = 0;
    } else if (/^suite: fix the rule's static problems first/.test(line)) {
      put('(the rule about rows and faults)', 'fails');
      total = 0;
    } else if (/^world-faults: \w+: rows only, no fault planted$/.test(line)) {
      total = 0;
    } else if ((m = /^(BITES |FAILED) \w+: (.+?) \(([^()\s]+)\): (.*)$/.exec(line))) {
      const v = m[4].split('; console: ')[0];
      const aborted = /^ABORTED during command \d+ \((.*)\)/.exec(v);
      if (/^the run printed no/.test(v) || (aborted && !/exited/.test(aborted[1]))) return no(`${m[2]}: ${v}`); // too slow, or it never ran
      const also = /; the plain tests catch it too/.test(v) ? '; the plain tests catch it too' : '';
      put(m[2], `${m[1] === 'BITES ' ? 'BITES' : 'MISSED'}: ${/^CAUGHT BY THE BUILD/.test(v) ? 'caught by the build' : aborted ? v.split(' (')[0] : v.split('; the plain tests')[0]}${also}`);
      faults++;
    } else if ((m = /^world-faults: OK, each of the (\d+) fault|^suite: \d+ of (\d+) world fault\(s\) did not bite/.exec(line))) total = Number(m[1] || m[2]);
  }
  const cause = exit !== 0 && NOT_THE_CODE.exec(text);
  if (cause) return no(cause[0]);
  if (exit !== 0 && exit !== 1) return no(`exit code ${exit}`);
  if (total === null) return no('it did not come to its end');
  if (total !== faults) return no(`${faults} verdict(s) for ${total} fault(s)`);
  return { verdicts, done: true };
}

const isFailure = (v) => /^(MISSED|fails)/.test(v);
const isCaught = (v) => /^BITES/.test(v); // a planted fault that was noticed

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

// The results of a job's parts as one, done only if every part is there and done. What each part says anew (the clean
// copy, an outside mod's file) must be the same in all.
function mergeParts(parts) {
  const no = (why) => ({ verdicts: new Map(), done: false, why });
  if (parts.length === 1 && !(parts[0] && parts[0].about && parts[0].about.part)) return parts[0] || no('its log holds no result');
  const seen = new Set();
  const verdicts = new Map();
  let of = null;
  for (const p of parts) {
    const name = p && p.about && p.about.part;
    if (!name) return no('a machine gave no result');
    if (!p.done) return no(`part ${name} gave no result${p.about.why ? `: ${p.about.why}` : ''}`);
    of = of || name.split('/')[1];
    if (name.split('/')[1] !== of || seen.has(name)) return no(`the parts don't belong together (${name})`);
    seen.add(name);
    for (const [k, v] of p.verdicts) {
      if (verdicts.has(k) && verdicts.get(k) !== v) return no(`two machines disagree on ${k}: ${verdicts.get(k)}, ${v}`);
      verdicts.set(k, v);
    }
  }
  if (seen.size !== Number(of)) return no(`${seen.size} of ${of} parts are there`);
  const { part, ...about } = parts[0].about;
  return { verdicts, done: true, about, exit: Math.max(...parts.map((p) => p.exit)) };
}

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
// Only `gh api`, here and below: a cloud session's gh may have nothing else.
const runsOf = (workflow, gh, n, sha) => JSON.parse(gh(['api', `repos/${REPO}/actions/workflows/${workflow}/runs?per_page=${n}${sha ? `&head_sha=${sha}` : ''}`])).workflow_runs
  .map((r) => ({ databaseId: r.id, displayTitle: r.display_title, status: r.status, conclusion: r.conclusion || '', url: r.html_url }));
const twins = (gh) => runsOf(WORKFLOW, gh, 100); // the newest: half a day's, on a busy day
const counted = (title) => (r) => r.displayTitle === title && r.conclusion !== 'cancelled';

// GitHub answers 5000 questions an hour, for all sessions of the maintainer together: so those that wait ask seldom, and
// the costly question (busy: one per run) comes last, only if nothing else stands in the way.

// Why GitHub's side may not start now, or null. busy: a number, or a function that asks for it.
function refusal({ title, runs, checks, again, busy, need }) {
  const mine = runs.filter((r) => r.displayTitle === title);
  if (!again) {
    const there = mine.find((r) => ACTIVE.includes(r.status) || ['success', 'failure'].includes(r.conclusion));
    if (there) return `this commit has its twin already (${there.status}${there.conclusion ? `, ${there.conclusion}` : ''}): ${there.url}`;
  }
  const waiting = checks.filter((r) => ACTIVE.includes(r.status) && r.status !== 'in_progress');
  if (waiting.length) return `${waiting.length} run(s) of the usual checks wait for a runner, and they go first: try again in a few minutes`;
  const taken = typeof busy === 'function' ? busy() : busy;
  if (taken + need > MAX_MACHINES) return `${taken} machine(s) are busy with twin runs, this job takes ${need}, and ${MAX_MACHINES} is the most: try again when a run has ended`;
  return null;
}

const isClean = () => !run('git', ['status', '--porcelain']).trim();
const jobsOf = (id, gh) => JSON.parse(gh(['api', `repos/${REPO}/actions/runs/${id}/jobs?per_page=100`])).jobs;
// The machines that twin runs hold or wait for. A run that has only just been asked for shows no job yet: it counts as one.
// Parts beyond AT_ONCE hold none yet; a run from before that limit can really have more at work.
const busyMachines = (gh = (args) => run('gh', args), runs = twins(gh)) => runs.filter((r) => ACTIVE.includes(r.status)).reduce((n, r) => {
  const open = jobsOf(r.databaseId, gh).filter((j) => j.status !== 'completed');
  return n + Math.max(1, Math.min(open.length, AT_ONCE), open.filter((j) => j.status === 'in_progress').length);
}, 0);
// The parts GitHub runs: a run of some faults alone is short, and stays on one machine.
const partsOf = (opts) => {
  const of = opts.only ? 1 : JOBS[opts.job].parts || 1;
  return of === 1 ? [''] : Array.from({ length: of }, (_, i) => `${i + 1}/${of}`);
};
const machinesOf = (opts) => Math.min(partsOf(opts).length, AT_ONCE);

// Throws, or says why GitHub's side may not start now; null if it may.
function whyNotNow(opts, gh = (args) => run('gh', args)) {
  if (JOBS[opts.job].notOnGithub) throw new Error(`GitHub never runs ${opts.job}: ${JOBS[opts.job].notOnGithub}`);
  const commit = cleanCommit();
  const branch = run('git', ['rev-parse', '--abbrev-ref', 'HEAD']).trim();
  if (branch === 'HEAD') throw new Error('this checkout is on no branch, and GitHub runs a branch');
  const tip = run('git', ['ls-remote', 'origin', `refs/heads/${branch}`]).split(/\s/)[0];
  if (tip !== commit) throw new Error(`GitHub has ${tip ? tip.slice(0, 8) : 'nothing'} for ${branch}, and this checkout is at ${commit.slice(0, 8)}: push it first`);
  const title = titleOf(opts.job, opts.only, commit);
  const checks = runsOf('checks.yml', gh, 40);
  const runs = twins(gh);
  return refusal({ title, runs, checks, again: opts.again, busy: () => busyMachines(gh, runs), need: machinesOf(opts) });
}

// Returns the newest run there was before this one: what waitFor then waits for is newer.
function start(opts, gh = (args) => run('gh', args)) {
  const no = whyNotNow(opts, gh);
  if (no) throw new Error(no);
  const commit = cleanCommit();
  const branch = run('git', ['rev-parse', '--abbrev-ref', 'HEAD']).trim();
  const title = titleOf(opts.job, opts.only, commit);
  const before = Math.max(0, ...twins(gh).map((r) => r.databaseId));
  const parts = partsOf(opts);
  gh(['api', '-X', 'POST', `repos/${REPO}/actions/workflows/${WORKFLOW}/dispatches`, '-f', `ref=${branch}`, '-f', `inputs[job]=${opts.job}`, '-f', `inputs[only]=${opts.only || ''}`, '-f', `inputs[commit]=${commit}`, '-f', `inputs[parts]=${JSON.stringify(parts)}`]);
  console.log(`github-twin: started "${title}"${parts.length > 1 ? ` in ${parts.length} parts, ${machinesOf(opts)} at a time` : ''}`);
  return before;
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

// A newer gh refuses a log with colour codes without this flag; an older one (2.89.0, on the cloud's machines) doesn't know it
// and has no such rule. Its help says which it is, and asks GitHub nothing.
const colourFlag = (gh) => (/--allow-escape-sequences/.test(gh(['api', '--help'])) ? ['--allow-escape-sequences'] : []);

function theirResult(job, theirs, gh) {
  const flag = colourFlag(gh);
  const logs = jobsOf(theirs.databaseId, gh).map((j) => gh(['api', ...flag, `repos/${REPO}/actions/jobs/${j.id}/logs`]));
  return { ...mergeParts(logs.map((text) => sideOf(job, text))), url: theirs.url, failed: failedLines(logs) };
}

// What the logs of a run say about its failures, for a caller that has no other look at the machine: each line once.
function failedLines(logs, most = 80) {
  const out = new Set();
  for (const text of logs) {
    let after = 0; // lines that belong to the one before them
    for (const line of plain(text)) {
      if (/^suite: fix the rule's static problems first/.test(line)) after = 20;
      else if (line.startsWith('JOB VERDICT ') || line.startsWith('##[')) after = 0;
      else if (after > 0) after--;
      else if (!/^(FAIL |FAILED |MISSED |BAD  )|^  \| |: error: |^suite: .* do not all pass/.test(line)) continue;
      if (line.trim() && !line.startsWith('JOB VERDICT ') && !line.startsWith('##[')) out.add(line.slice(0, 400));
    }
  }
  const all = [...out];
  return all.length > most ? [...all.slice(0, most), `... and ${all.length - most} more line(s) in its log`] : all;
}

const readPairs = (file = path.join(STORE, 'pairs.jsonl')) => (fs.existsSync(file) ? fs.readFileSync(file, 'utf8').split('\n').filter(Boolean).map((l) => JSON.parse(l)) : []);

// This PC's results of the last two weeks whose GitHub side has ended and that were not compared with it.
function uncompared(gh = (args) => run('gh', args), store = STORE) {
  if (!fs.existsSync(store)) return [];
  const pairs = readPairs(path.join(store, 'pairs.jsonl'));
  const known = new Set(pairs.map((p) => p.run));
  const compared = new Set(pairs.map((p) => titleOf(p.job, p.only, p.commit)));
  const mine = [];
  for (const f of fs.readdirSync(store).filter((x) => x.endsWith('.log'))) {
    const file = path.join(store, f);
    const days = (Date.now() - fs.statSync(file).mtimeMs) / 86400000;
    if (days > 14) continue;
    const r = readResult(fs.readFileSync(file, 'utf8'));
    if (r && r.done) mine.push({ job: r.about.job, only: r.about.only || undefined, commit: r.about.commit, days });
  }
  if (!mine.length) return [];
  const runs = twins(gh);
  const asked = new Map();
  // This PC's side can come many hours after GitHub's, whose run is then no longer among the newest.
  const byCommit = (sha) => { if (!asked.has(sha)) asked.set(sha, runsOf(WORKFLOW, gh, 100, sha)); return asked.get(sha); };
  return mine.filter((m) => {
    const title = titleOf(m.job, m.only, m.commit);
    const theirs = runs.find(counted(title)) || (m.days < 2 && !compared.has(title) ? byCommit(m.commit).find(counted(title)) : null);
    return theirs && theirs.status === 'completed' && !known.has(theirs.databaseId);
  }).map(({ job, only, commit }) => ({ job, only, commit }));
}

// GitHub's result, once its run has ended. after: the newest run there was before the one waited for. Without a result:
// { done: false, why }, and final if starting it again would not help. GitHub out of reach for a while is waited out.
async function waitFor(opts, { sleep, after = 0, gh = (args) => run('gh', args), minutes = partsOf(opts).length > AT_ONCE ? 180 : 120, commit = cleanCommit(), limit = limitMs, log = console.log } = {}) {
  const title = titleOf(opts.job, opts.only, commit);
  let trouble = 0;
  let ended = null;
  for (let i = 0; i < minutes; i++) {
    try {
      const theirs = twins(gh).find((r) => r.displayTitle === title && r.databaseId > after);
      if (theirs && theirs.status === 'completed') ended = theirs;
      if (ended) return theirs.conclusion === 'cancelled' ? { done: false, why: `its run was cancelled: ${theirs.url}`, final: true } : theirResult(opts.job, theirs, gh);
      trouble = 0;
    } catch (e) {
      if (isLimited(e.message)) {
        const ms = limit();
        log(`github-twin: ${limitText(ms)}`);
        await sleep(ms);
        continue;
      }
      if (++trouble === 10) return { done: false, why: ended ? `its run ended as "${ended.conclusion}", but its log can't be read from here: ${e.message}` : `GitHub can't be reached: ${e.message}`, url: ended && ended.url, final: true };
    }
    await sleep(60000);
  }
  return { done: false, why: `no result after ${minutes} minutes`, final: true };
}

function compare(opts, gh = (args) => run('gh', args), store = STORE) {
  const commit = opts.commit ? run('git', ['rev-parse', '--verify', `${opts.commit}^{commit}`]).trim() : run('git', ['rev-parse', 'HEAD']).trim();
  const title = titleOf(opts.job, opts.only, commit);
  const file = path.join(store, logName(opts.job, opts.only, commit));
  const notYet = (why) => { console.log(`github-twin: no comparison yet: ${why}`); return 3; };
  if (!fs.existsSync(file)) return notYet(`this PC has no finished log of ${title}`);
  const theirs = runsOf(WORKFLOW, gh, 100, commit).find(counted(title));
  if (!theirs) return notYet(`GitHub has no run "${title}"`);
  if (theirs.status !== 'completed') return notYet(`GitHub's run is ${theirs.status}: ${theirs.url}`);
  const here = sideOf(opts.job, fs.readFileSync(file, 'utf8'));
  const there = theirResult(opts.job, theirs, gh);
  for (const [side, r] of [['this PC', here], ['GitHub', there]]) {
    if (!r.done || !r.verdicts.size) return notYet(`${side}'s run did not come to its end (${r.why || (r.about && r.about.why) || `${r.verdicts.size} verdict(s)`}); look at ${side === 'GitHub' ? theirs.url : file}`);
  }
  const c = compareVerdicts(here, there);
  for (const d of c.differ) console.log(`DIFFERS ${d.name}\n    this PC: ${d.here}\n    GitHub:  ${d.there}`);
  const failing = [...here.verdicts.values()].filter(isFailure).length;
  const caught = [...here.verdicts.values()].filter(isCaught).length;
  fs.appendFileSync(path.join(store, 'pairs.jsonl'), `${JSON.stringify({ at: new Date().toISOString(), job: opts.job, only: opts.only || null, commit, run: theirs.databaseId, same: c.same.length, differ: c.differ.map((d) => d.name), failing, caught })}\n`);
  console.log(`github-twin: ${title}: ${c.same.length} verdict(s) agree, ${c.differ.length} differ; ${failing} of this PC's are failures, ${caught} are planted faults that were caught (${theirs.url})`);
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

const MOST_ONLY = 81;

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
  // It becomes part of a run's title and a shell variable there: words only, and no more than a title holds.
  if (opts.only !== undefined && opts.only.length > MOST_ONLY) throw new Error(`--only takes ${MOST_ONLY} characters at most, and this has ${opts.only.length}: give only how the names begin, or run them in two goes`);
  if (opts.only !== undefined && !/^[A-Za-z0-9][A-Za-z0-9 ,.'-]*$/.test(opts.only)) throw new Error('--only takes letters, digits, spaces and , . \' - only');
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

module.exports = { JOBS, MAX_MACHINES, AT_ONCE, machinesOf, theirResult, limitMs, faultJobs, failedLines, partsOf, mergeParts, faultVerdicts, start, whyNotNow, waitFor, uncompared, compare, readPairs, busyMachines, isClean, isFailure, isCaught, resultLines, readResult, junit, serverVerdicts, effluviaVerdicts, testVerdicts, mutantVerdicts, compareVerdicts, refusal, titleOf, logName, parseArgs, pairSummary };
