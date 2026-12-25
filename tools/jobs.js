#!/usr/bin/env node
// jobs: one command for a build, a test run or a mutant set. It says where the job can run (this PC, GitHub's machines, a
// cloud session), runs it there, and gives every result in one form.
//
//   node tools/jobs.js run <job> [--only <name prefix>] [--where pc]   runs it; the exit code is that of the result that counts
//   node tools/jobs.js github <mod>|<job> [--only <name prefix>]       GitHub's machines alone, from a cloud session too: a mod's
//                                                                      rows. Waits, says what failed. --only: those of its
//                                                                      planted faults; faults-<mod>: all, before a release
//   node tools/jobs.js where <job>                                     where it could run now, where not, and why
//   node tools/jobs.js status                                          the line here, GitHub's runs, the evidence, the switch
//   node tools/jobs.js here <job> [--only <name prefix>] [--part 2/4]  just the job, or one part of it, on whatever machine this is, with its
//                                                                      result lines (GitHub and a cloud session call this)
//   node tools/jobs.js brief <job> [--only <name prefix>]              the text to start a cloud session with
//
// Whose result counts is switched per kind of job, "githubDecides" in tools/jobs.json, and only the author's word turns a
// kind on:
//   false  this PC's result counts, always. A job that GitHub can run too runs there beside it, for the comparison
//          (tools/github-twin.js), and never instead of it.
//   true   GitHub runs the job in place of this PC, whether or not the author plays, once "pairsNeeded" whole runs of that
//          very job matched here and there. A full GitHub is waited for FULL_MINUTES, a run without a result is started
//          once more, and after that this PC runs the job as before. One commit in sixteen still runs in both places. One
//          difference in any job of the kind, and the whole kind runs in both places again, this PC's result counting,
//          until the GitHub run's number stands under "settled".
// "onePairForAll" names the kinds whose jobs all run through the same code: there one matching whole run of any job stands
// for the rest. A pair on broken code is needed in every kind: two places that call everything sound would agree too.
// A cloud session's result never counts by itself: nothing has compared one with this PC yet.
// Test: node tools/test-jobs.js

const fs = require('fs');
const os = require('os');
const path = require('path');
const { spawn, spawnSync } = require('child_process');
const twin = require('./github-twin.js');
const { GAVE_UP } = require('./headless-slots.js');
const { parsePart } = require('./parts.js');
const { isLimited, limitText } = require('./gh-limit.js');

const ROOT = path.resolve(__dirname, '..');
const SCRATCH = path.join(os.homedir(), 'faetouched-headless');
const NO_RESULT = 3; // the job began, or tried to, and gave no verdict
const FULL_MINUTES = 60; // the longest wait for GitHub's machines before this PC takes the job
const ASK_MINUTES = 5; // between two questions to a full GitHub
const LONG_MINUTES = 240; // the same for `github`, which has no other place to go
const SOON = /try again/; // what tools/github-twin.js says when GitHub is only busy
const THERE = /has its twin already/;
const { JOBS } = twin;

const readSwitch = (file = path.join(__dirname, 'jobs.json')) => {
  const j = JSON.parse(fs.readFileSync(file, 'utf8'));
  const kinds = [...new Set(Object.values(JOBS).map((x) => x.kind))].sort();
  const given = j.githubDecides && typeof j.githubDecides === 'object' ? Object.keys(j.githubDecides).sort() : [];
  if (given.join() !== kinds.join() || Object.values(j.githubDecides).some((v) => typeof v !== 'boolean')) throw new Error(`${file}: githubDecides says true or false for each of ${kinds.join(', ')}`);
  if (!Number.isInteger(j.pairsNeeded) || j.pairsNeeded < 1) throw new Error(`${file}: pairsNeeded is a whole number from 1`);
  if (!Array.isArray(j.onePairForAll) || j.onePairForAll.some((k) => !kinds.includes(k))) throw new Error(`${file}: onePairForAll is a list of kinds (${kinds.join(', ')})`);
  if (!Array.isArray(j.settled) || j.settled.some((n) => !Number.isInteger(n))) throw new Error(`${file}: settled is a list of GitHub run numbers`);
  return j;
};

// ---------- where ----------

// Whether a job has shown that both sides agree: { ok, why }. Its own whole runs prove it, or its kind's where one stands
// for all; a difference anywhere in its kind, or a kind that never agreed on broken code, holds it back.
function proven(job, pairs, { pairsNeeded, onePairForAll = [], settled = [] }) {
  const asOne = onePairForAll.includes(JOBS[job].kind);
  const last = [...new Map(pairs.map((p) => [p.run, p])).values()].filter((p) => JOBS[p.job] && JOBS[p.job].kind === JOBS[job].kind && !settled.includes(p.run));
  const differ = last.filter((p) => p.differ.length);
  const own = last.filter((p) => (asOne || p.job === job) && !p.only && !p.differ.length).length;
  // A test or server that failed in both, or a planted fault that both caught.
  const failing = last.filter((p) => (p.failing || p.caught) && !p.differ.length).length;
  const why = differ.length ? `the two places differed: ${differ.map((p) => `${p.job}, run ${p.run}`).join('; ')}`
    : `${own} matching pair(s) of ${asOne ? 'its kind' : 'its own'}, ${pairsNeeded} needed; its kind matched ${last.length} times, ${failing} on broken code`;
  return { ok: own >= pairsNeeded && !differ.length && failing > 0, why };
}

/**
 * Where a job runs. github: why GitHub can't take it now, or null. evidence: from proven.
 * Returns { counts: 'pc' | 'github', beside: whether GitHub runs it as well, why: [lines] }.
 */
function route({ job, where, github, evidence, githubDecides, commit }) {
  const decides = githubDecides[JOBS[job].kind];
  const spot = decides && evidence.ok && /^0/.test(commit || '');
  const mayDecide = decides && evidence.ok && !spot;
  const why = [];
  const has = Boolean(github) && THERE.test(github);
  const there = !JOBS[job].notOnGithub && !github;
  if (JOBS[job].notOnGithub) why.push(`GitHub never runs it: ${JOBS[job].notOnGithub}`);
  else if (has) why.push('GitHub has run this commit already, or is at it');
  else if (github) why.push(`GitHub can't take it now: ${github}`);
  if (!JOBS[job].notOnGithub && mayDecide && where !== 'pc' && (there || has || SOON.test(github) || isLimited(github))) {
    return { counts: 'github', beside: false, why: [`GitHub's results count for this job (${evidence.why})`, ...why] };
  }
  why.unshift(where === 'pc' ? 'this PC was asked for' : mayDecide ? 'GitHub can\'t run it: this PC does' : `this PC's result counts (${spot ? 'one commit in sixteen runs in both places, to see that they still agree' : decides ? evidence.why : 'the switch in tools/jobs.json is off for this kind'})`);
  const beside = there && where !== 'pc'; // a pair for the comparison
  if (beside) why.push(`GitHub runs it beside, for the comparison (${evidence.why})`);
  return { counts: 'pc', beside, why };
}

function pidAlive(pid) {
  try {
    process.kill(pid, 0);
    return true;
  } catch (e) {
    return e.code === 'EPERM';
  }
}

// The builds and whole turns that wait in this PC's line. Reads the tickets only: it takes no place and lists no process.
function waitingHere(scratch = SCRATCH) {
  const dir = path.join(scratch, 'slots', 'queue');
  if (!fs.existsSync(dir)) return 0;
  return fs.readdirSync(dir).filter((f) => {
    if (!/^(build|whole)-.*\.json$/.test(f)) return false;
    try {
      return pidAlive(JSON.parse(fs.readFileSync(path.join(dir, f), 'utf8')).toolPid);
    } catch (e) {
      return false; // taken back, or being written
    }
  }).length;
}

// Everything `route` asks for. GitHub that can't be reached is only a reason, never an error: this PC can always run it.
function look(opts, deps = twin) {
  const given = readSwitch();
  const { githubDecides } = given;
  const evidence = proven(opts.job, deps.readPairs(), given);
  let github = null;
  if (!JOBS[opts.job].notOnGithub) {
    try {
      github = deps.whyNotNow(opts);
    } catch (e) {
      github = e.message.split('\n')[0].replace(/:$/, '');
    }
  }
  return { job: opts.job, where: opts.where, line: waitingHere(), github, evidence, githubDecides, commit: headCommit() };
}

// ---------- running ----------

// The job on this machine, whichever it is: its own output, then its result lines.
function here(opts) {
  const job = JOBS[opts.job];
  const from = Date.now();
  let text = '';
  const child = spawn(process.execPath, [...job.command, ...(opts.only ? ['--only', opts.only] : []), ...(opts.part ? ['--part', opts.part] : [])], { cwd: ROOT, stdio: ['ignore', 'pipe', 'pipe'] });
  for (const [stream, to] of [[child.stdout, process.stdout], [child.stderr, process.stderr]]) {
    stream.setEncoding('utf8');
    stream.on('data', (d) => {
      text += d;
      to.write(d);
    });
  }
  child.on('close', (code) => {
    let result;
    try {
      result = job.read(text, { exit: code, root: ROOT, from });
    } catch (e) {
      result = { verdicts: new Map(), done: false, why: e.message };
    }
    console.log(twin.resultLines({ job: opts.job, only: opts.only || null, ...(opts.part ? { part: opts.part } : {}), commit: headCommit(), exit: code, seconds: Math.round((Date.now() - from) / 1000) }, result).join('\n'));
    process.exitCode = result.done ? code : code || NO_RESULT;
  });
}

function headCommit() {
  const r = spawnSync('git', ['rev-parse', 'HEAD'], { cwd: ROOT, encoding: 'utf8' });
  return r.status === 0 ? r.stdout.trim() : null;
}

const command = (script, args) => new Promise((resolve) => {
  const child = spawn(process.execPath, [path.join(__dirname, script), ...args], { cwd: ROOT, stdio: 'inherit' });
  child.on('error', () => resolve(NO_RESULT));
  child.on('close', (code) => resolve(code === null ? NO_RESULT : code));
});
const wait = (ms) => new Promise((r) => setTimeout(r, ms));

// GitHub's result for the job, or null: then this PC runs it.
async function viaGithub(opts, github, sleep, log, fullMinutes = FULL_MINUTES) {
  for (const again of [false, true]) {
    let after = null;
    for (let waited = 0; after === null; waited += ASK_MINUTES) {
      try {
        after = github.start({ ...opts, again });
      } catch (e) {
        if (THERE.test(e.message)) after = 0; // that run's result is as good
        else if (isLimited(e.message) && waited < fullMinutes) {
          const ms = github.limitMs();
          log(`jobs: ${limitText(ms)}`);
          await sleep(ms);
          waited += ms / 60000 - ASK_MINUTES; // what it really was
        } else if (!SOON.test(e.message) || waited >= fullMinutes) {
          log(`jobs: GitHub: ${e.message}`);
          return null;
        } else {
          if (!waited) log(`jobs: GitHub is busy, waiting up to ${fullMinutes} minutes: ${e.message}`);
          await sleep(ASK_MINUTES * 60000);
        }
      }
    }
    const result = await github.waitFor(opts, { sleep, after });
    if (result.done) return result;
    log(`jobs: GitHub gave no result: ${result.why || (result.about && result.about.why) || 'its log is cut short'}${result.url ? ` (${result.url})` : ''}`);
    if (result.final) return null;
    if (!again) log('jobs: starting it there once more');
  }
  return null;
}

// GitHub alone: this PC takes no part, so nothing here waits in its line. The faults start only if the rows pass, so that
// one broken row does not hold three machines. Exit: 0 all passed, 1 something failed, 3 no result.
async function onGithub({ jobs, only }, deps = {}) {
  const { github = twin, log = console.log, sleep = wait, given = readSwitch(), commit = headCommit() } = deps;
  for (const job of jobs) {
    const result = await viaGithub({ job, ...(only ? { only } : {}) }, github, sleep, log, LONG_MINUTES);
    if (!result) {
      log(`jobs: no result for ${job}: that is no pass`);
      return NO_RESULT;
    }
    const bad = [...result.verdicts].filter(([, v]) => twin.isFailure(v));
    for (const line of result.failed && result.exit ? result.failed : []) log(line);
    for (const [name, v] of bad) log(`FAILS ${name}: ${v}`);
    log(`jobs: ${job} on GitHub: ${result.verdicts.size} verdict(s), ${bad.length} failed, exit ${result.exit}${result.url ? ` (${result.url})` : ''}`);
    const { kind } = JOBS[job];
    log(!given.githubDecides[kind] ? 'jobs: an early look: for this kind of job the maintainer\'s PC still has to say the same'
      : /^0/.test(commit || '') ? 'jobs: one commit in sixteen runs on the maintainer\'s PC too, and this is one: say so in the pull request'
      : given.onePairForAll.includes(kind) ? 'jobs: this result counts'
      : 'jobs: GitHub counts for this kind of job, once one run of this very job has matched on the maintainer\'s PC');
    if (result.exit) return result.exit;
  }
  return 0;
}

async function run(opts, deps = {}) {
  const { github = twin, runHere, log = console.log, sleep = wait, look: ask = look } = deps;
  const tail = [opts.job, ...(opts.only ? ['--only', opts.only] : [])];
  settle(github, log);
  const at = route(ask(opts, github));
  for (const line of at.why) log(`jobs: ${line}`);
  // This PC's side is logged for the comparison only if a commit holds exactly what runs.
  const onPc = runHere || ((logged) => command(logged ? 'github-twin.js' : 'jobs.js', [logged ? 'local' : 'here', ...tail]));
  if (at.counts === 'github') {
    const result = await viaGithub(opts, github, sleep, log);
    if (result) {
      for (const [name, v] of result.verdicts) if (twin.isFailure(v)) log(`FAILS ${name}: ${v}`);
      log(`jobs: GitHub's result counts: ${result.verdicts.size} verdict(s), exit ${result.exit}${result.url ? ` (${result.url})` : ''}`);
      return result.exit;
    }
    log('jobs: so this PC runs it');
    return onPc(github.isClean());
  }
  let started = false;
  const begin = () => {
    try {
      github.start(opts);
      started = true;
    } catch (e) {
      if (THERE.test(e.message)) started = true;
      else log(`jobs: GitHub's side has not started (this PC goes on): ${e.message}`);
    }
  };
  if (at.beside) begin();
  const code = await onPc(github.isClean());
  if (at.beside && !started) begin(); // full, or the usual checks waited: once more, now that this PC's side is there
  settle(github, log);
  if (started) log('jobs: the two sides are compared by the next jobs run or status, once both have ended');
  if (code === GAVE_UP) log('GAVE UP: no result from this PC, its wait in the line ran out (its own line above says after how long)');
  return code;
}

// Compares every pair of which both sides have ended and that has not been compared.
function settle(github = twin, log = console.log) {
  let open;
  try {
    open = github.uncompared();
  } catch (e) {
    return log(`jobs: GitHub's side can't be read now, so nothing is compared: ${e.message}`);
  }
  for (const pair of open) {
    try {
      github.compare(pair);
    } catch (e) {
      log(`jobs: ${pair.job} at ${pair.commit.slice(0, 8)} can't be compared: ${e.message}`);
    }
  }
}

// ---------- words ----------

function brief(opts) {
  const tail = `${opts.job}${opts.only ? ` --only "${opts.only}"` : ''}`;
  const commit = headCommit();
  return `Run one test job and report its result. Change no file of the repository.
1. Check out commit ${commit} of acemagex/Faetouched.
2. Run: node tools/jobs.js here ${tail}
   It takes minutes, so run it in the background. Run it once. Mend nothing, whatever it says.
3. Answer with its last lines, from the first "JOB VERDICT" to "JOB END", unchanged. If there is no "JOB END", say what stopped it.
Upload nothing, and print no file of Minecraft's own. If the network refuses a host, name the host and stop.
A failing result is a result: the code may be broken on purpose.`;
}

function whereText(opts, state) {
  const job = JOBS[opts.job];
  const at = route(state);
  return [
    `${opts.job}: ${job.what}`,
    `  this PC   yes, ${state.line} build(s) and whole turn(s) wait in its line`,
    `  GitHub    ${job.notOnGithub ? `no: ${job.notOnGithub}` : THERE.test(state.github || '') ? 'it has run this commit already, or is at it' : state.github ? `not now: ${state.github}` : `yes, at once${twin.partsOf(opts).length > 1 ? `, in ${twin.partsOf(opts).length} parts, ${twin.machinesOf(opts)} at a time` : ''}`}`,
    `  cloud     ${job.notOnGithub ? `no: ${job.notOnGithub}` : 'only as a session that someone starts (node tools/jobs.js brief): it costs plan usage, its result is not proven, and nobody has tried it yet'}`,
    `  now: ${at.counts === 'github' ? 'GitHub' : at.beside ? 'this PC, and GitHub beside it' : 'this PC'}. ${at.why.join('; ')}`,
  ].join('\n');
}

function statusText(given, pairs, line, active) {
  const { githubDecides } = given;
  return [
    `GitHub's result counts for: ${Object.keys(githubDecides).filter((k) => githubDecides[k]).map((k) => `${k} jobs marked "on GitHub"`).join(', ') || 'nothing'}; this PC's for all the rest (tools/jobs.json)`,
    `this PC: ${line} build(s) and whole turn(s) wait (node tools/headless-test.js slots)`,
    `GitHub: ${active}`,
    ...Object.entries(JOBS).map(([name, job]) => {
      const p = proven(name, pairs, given);
      return `  ${name.padEnd(18)} ${job.kind.padEnd(8)} ${job.notOnGithub ? 'this PC only' : `${p.ok && githubDecides[job.kind] ? 'on GitHub' : 'this PC'}: ${p.why}`}`;
    }),
  ].join('\n');
}

const USAGE = `usage: node tools/jobs.js run|github|where|here|brief <job> [--only <name prefix>] [--where pc], or status
github also takes a suite mod's name: its rows, or with --only those of its planted faults
jobs: ${Object.keys(JOBS).join(', ')}`;

function parseArgs(argv) {
  const [verb, ...rest] = argv;
  if (verb === 'status' && !rest.length) return { command: verb };
  if (!['run', 'github', 'where', 'here', 'brief'].includes(verb)) throw new Error(USAGE);
  if (verb === 'github') {
    // A mod's name: its rows, once. Its planted faults only when some are named (--only) or as faults-<mod>, since the full
    // sets wait for a release (the author, 2026-12-25). Their run checks the rows first anyway.
    const mod = Object.hasOwn(JOBS, `rows-${rest[0]}`);
    const { job, only } = twin.parseArgs(['local', ...(mod ? [`${rest.includes('--only') ? 'faults' : 'rows'}-${rest[0]}`, ...rest.slice(1)] : rest)]);
    return { command: verb, jobs: [job], ...(only ? { only } : {}) };
  }
  const opts = { command: verb };
  const kept = [];
  while (rest.length) {
    const a = rest.shift();
    if (a === '--where' && verb === 'run') {
      opts.where = rest.shift();
      if (opts.where !== 'pc') throw new Error('--where takes pc only: GitHub\'s side starts by itself, and a cloud session is started by a session (brief)');
    } else if (a === '--part' && verb === 'here') {
      opts.part = rest.shift();
      parsePart(opts.part);
    } else kept.push(a);
  }
  const { job, only } = twin.parseArgs(['local', ...kept]); // the same names and the same plain words
  if (opts.part && !JOBS[job].parts) throw new Error(`${job} has no parts`);
  return { ...opts, job, ...(only ? { only } : {}) };
}

async function main() {
  try {
    const opts = parseArgs(process.argv.slice(2));
    if (opts.command === 'here') here(opts);
    else if (opts.command === 'run') process.exitCode = await run(opts);
    else if (opts.command === 'github') process.exitCode = await onGithub(opts);
    else if (opts.command === 'where') console.log(whereText(opts, look(opts)));
    else if (opts.command === 'brief') {
      if (JOBS[opts.job].notOnGithub) throw new Error(`no cloud session can run it: ${JOBS[opts.job].notOnGithub}`);
      console.log(brief(opts));
    } else {
      settle();
      let active;
      try {
        active = `${twin.busyMachines()} of at most ${twin.MAX_MACHINES} machines are taken`;
      } catch (e) {
        active = `can't be asked now (${e.message})`;
      }
      console.log(statusText(readSwitch(), twin.readPairs(), waitingHere(), active));
    }
  } catch (e) {
    console.error(`jobs: ${e.message}`);
    process.exitCode = 2;
  }
}

if (require.main === module) main();

module.exports = { NO_RESULT, proven, route, run, onGithub, settle, waitingHere, readSwitch, parseArgs, whereText, statusText, brief };
