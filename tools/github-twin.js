#!/usr/bin/env node
// github-twin: runs the same job for the same commit on this PC and on GitHub, and compares the verdicts name by name.
// This PC's result alone decides. GitHub's run beside it only shows whether it could be trusted one day: nothing here is
// skipped for it, and the checks a pull request needs don't change.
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

// What a job runs here, and how its verdicts are read. The workflow has the same command for the same name (tested).
const JOBS = {
  'anneal-mutants': { command: ['tools/anneal-mutants.js'], only: true, read: mutantVerdicts },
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
    } else if (/^[a-z]+-mutants: (OK, each of the \d+ mutant|\d+ of \d+ mutant)/.test(line)) done = true;
  }
  return { verdicts, done };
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

function start(opts, gh = (args) => run('gh', args)) {
  const commit = cleanCommit();
  const branch = run('git', ['rev-parse', '--abbrev-ref', 'HEAD']).trim();
  if (branch === 'HEAD') throw new Error('this checkout is on no branch, and GitHub runs a branch');
  const tip = run('git', ['ls-remote', 'origin', `refs/heads/${branch}`]).split(/\s/)[0];
  if (tip !== commit) throw new Error(`GitHub has ${tip ? tip.slice(0, 8) : 'nothing'} for ${branch}, and this checkout is at ${commit.slice(0, 8)}: push it first`);
  const title = titleOf(opts.job, opts.only, commit);
  const checks = JSON.parse(gh(['run', 'list', '-R', REPO, '-w', 'checks.yml', '-L', '40', '--json', 'status']));
  const no = refusal({ title, runs: twins(gh), checks, again: opts.again });
  if (no) throw new Error(no);
  gh(['workflow', 'run', WORKFLOW, '-R', REPO, '--ref', branch, '-f', `job=${opts.job}`, '-f', `only=${opts.only || ''}`, '-f', `commit=${commit}`]);
  console.log(`github-twin: started "${title}"\ngithub-twin: this PC's side: node tools/github-twin.js local ${opts.job}${opts.only ? ` --only "${opts.only}"` : ''}`);
}

function local(opts) {
  const commit = cleanCommit();
  fs.mkdirSync(STORE, { recursive: true });
  const file = path.join(STORE, logName(opts.job, opts.only, commit));
  const part = `${file}.${process.pid}.part`; // a run that is stopped leaves no log to compare
  const out = fs.createWriteStream(part);
  const child = spawn(process.execPath, [...JOBS[opts.job].command, ...(opts.only ? ['--only', opts.only] : [])], { cwd: ROOT, stdio: ['ignore', 'pipe', 'pipe'] });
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

function compare(opts, gh = (args) => run('gh', args)) {
  const commit = opts.commit ? run('git', ['rev-parse', '--verify', `${opts.commit}^{commit}`]).trim() : run('git', ['rev-parse', 'HEAD']).trim();
  const title = titleOf(opts.job, opts.only, commit);
  const file = path.join(STORE, logName(opts.job, opts.only, commit));
  const notYet = (why) => { console.log(`github-twin: no comparison yet: ${why}`); return 3; };
  if (!fs.existsSync(file)) return notYet(`this PC has no finished log of ${title}`);
  const theirs = twins(gh).find((r) => r.displayTitle === title && r.conclusion !== 'cancelled');
  if (!theirs) return notYet(`GitHub has no run "${title}"`);
  if (theirs.status !== 'completed') return notYet(`GitHub's run is ${theirs.status}: ${theirs.url}`);
  const read = JOBS[opts.job].read;
  const here = read(fs.readFileSync(file, 'utf8'));
  const id = JSON.parse(gh(['api', `repos/${REPO}/actions/runs/${theirs.databaseId}/jobs`])).jobs[0].id;
  const there = read(gh(['api', '--allow-escape-sequences', `repos/${REPO}/actions/jobs/${id}/logs`]));
  for (const [side, r] of [['this PC', here], ['GitHub', there]]) {
    if (!r.done || !r.verdicts.size) return notYet(`${side}'s run did not come to its end (${r.verdicts.size} verdict(s)); look at ${side === 'GitHub' ? theirs.url : file}`);
  }
  const c = compareVerdicts(here, there);
  for (const d of c.differ) console.log(`DIFFERS ${d.name}\n    this PC: ${d.here}\n    GitHub:  ${d.there}`);
  const failing = [...here.verdicts.values()].filter((v) => /^(MISSED|fails)/.test(v)).length;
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
      const file = path.join(STORE, 'pairs.jsonl');
      const lines = fs.existsSync(file) ? fs.readFileSync(file, 'utf8').split('\n').filter(Boolean).map((l) => JSON.parse(l)) : [];
      console.log(pairSummary(lines).join('\n') || 'github-twin: no pair compared yet');
    } else if (opts.command === 'start') start(opts);
    else if (opts.command === 'local') local(opts);
    else process.exit(compare(opts));
  } catch (e) {
    console.error(`github-twin: ${e.message}`);
    process.exit(2);
  }
}

if (require.main === module) main();

module.exports = { JOBS, MAX_ACTIVE, mutantVerdicts, compareVerdicts, refusal, titleOf, logName, parseArgs, pairSummary };
