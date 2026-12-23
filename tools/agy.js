#!/usr/bin/env node
// Hands a Claude subagent's job to a Claude model in Google Antigravity when
// the Anthropic meter is nearly spent (B-051, the author's calls,
// 2026-11-23: overflow only, at 95% or more on the weekly or the 5-hour window).
//
//   node tools/agy.js status
//       the latest weekly and 5-hour readings, whether overflow is on, the roles
//   node tools/agy.js run <role> <brief.md> [--worktree <path>] [--title <text>]
//                     [--force] [--timeout <minutes>] [--dry-run]
//       runs `agy -p` for the role from .claude/agy-routes.json and prints a
//       short report; the full JSON goes to .claude/handoffs/; the title
//       (default: the brief's first # heading) names the run in the run log and
//       in the session meter's Routes list
//   node tools/agy.js runs [<#>] [--all]
//       lists past runs (agy and ask-claude, newest first) from the run log, or
//       shows one: its brief, reply, guard refusals and how to reopen it
//   node tools/agy.js reddit <question.md | question text> [--title <text>]
//                     [--model <gemini slug>] [--timeout <minutes>] [--dry-run]
//       asks Gemini what Reddit says (B-058): a read-only run whose only web
//       tool is search_web, which draws on Reddit through Google, while
//       Claude's WebFetch and WebSearch refuse Reddit. It returns a distillation,
//       not thread pages (headless agy has no URL reader). Not gated on the
//       meter: Reddit, not the usage limit, is why it runs. Same result file
//       and run log as `run`
//   node tools/agy.js creative <writer|critic|artist> <brief.md> [--title <text>]
//                     [--timeout <minutes>] [--dry-run]
//       hands work with no ground truth to Gemini Neon XHigh (B-066, the
//       author's call, 2026-11-25): writer for story and dialogue, critic for a
//       second opinion on a proposal built from layers of creative decisions;
//       artist (true art drafts in Blockbench) is slice 2 and refuses for now.
//       Read-only runs: the reply is the work, and Claude places it. Not gated
//       on Claude's meter. Same result file and run log as `run`
//
// Every command: when agy reports the quota spent (an AGY_ERROR line with
// RESOURCE_EXHAUSTED), the run stops with exit 5 and says so; the session
// tells the author, who decides whether there is a fallback (B-066).
//
// Gates, in order (exit codes in brackets):
//   - loop guard: refuses inside a delegated run (FAETOUCHED_DELEGATE=1) [3]
//   - role: one of the routes; reviewer and escalation stay on Claude [2]
//   - overflow: the latest usage reading (readingFrom below) must be
//     fresh, with the weekly window at or past `weeklyAtLeast` or the 5-hour
//     window at or past `fiveHourAtLeast` (each ignored after its own reset);
//     --force only when the author asks for a run outside overflow [4]
//   - write roles need --worktree: a worktree of this repo on a task/* branch
//     (node tools/task.js new B-NNN, B-048) where no protected
//     path (the guard, hooks and the scripts they run; PROTECTED in
//     tools/agy-guard.js) differs from main or holds untracked files [2]
// The run itself: read roles in this folder, write roles in the worktree, both
// with `--mode accept-edits` and no permission grants; FAETOUCHED_DELEGATE,
// FAETOUCHED_AGY_MODE and FAETOUCHED_AGY_ROOT tell the guard hook
// (tools/agy-guard.js), which approves or denies every command and file
// change. A run that ends without SUCCESS, or with an empty reply [1].
// Every run is logged to .claude/agy-log.jsonl for the efficacy benchmark.
// Tests: node tools/test-agy.js

'use strict';
const { spawn, spawnSync, execFileSync } = require('child_process');
const fs = require('fs');
const os = require('os');
const path = require('path');
// The live feed of a running run, for the session meter (B-113). It never breaks a run.
const { startFeed, feedFileOf, safeNeedle, resultWord } = require('./agy-live.js');

const ROOT = path.resolve(__dirname, '..');

// The newest usage reading (7-day and 5-hour windows) in the meter lines model-router writes.
function latestWeekly(text) {
  const lines = text.trimEnd().split('\n');
  for (let i = lines.length - 1; i >= 0; i--) {
    if (!lines[i].includes('"seven_day"')) continue;
    try {
      const d = JSON.parse(lines[i]);
      if (d.limits && typeof d.limits.seven_day === 'number') {
        return {
          percent: d.limits.seven_day, at: d.at, resets: d.resets && d.resets.seven_day,
          fiveHour: typeof d.limits.five_hour === 'number' ? d.limits.five_hour : null,
          fiveHourResets: d.resets && d.resets.five_hour,
        };
      }
    } catch { /* a torn line: keep looking */ }
  }
  return null;
}

// Whether overflow is on: { on, why }. On when either window is at or past its
// line (weekly `weeklyAtLeast`, 5-hour `fiveHourAtLeast`; the author's calls,
// 2026-11-23), going by a fresh reading taken before that window's reset.
function overflowGate(reading, cfg, now = new Date()) {
  const o = cfg.overflow;
  if (!reading) return { on: false, why: 'no usage reading found in model-router\'s meter records' };
  const age = (now - new Date(reading.at)) / 60000;
  if (!(age >= 0) || age > o.maxReadingAgeMinutes) {
    return { on: false, why: `the latest usage reading (${reading.at}) is ${Math.round(age)} min old, past ${o.maxReadingAgeMinutes}` };
  }
  const windows = [
    ['weekly', reading.percent, o.weeklyAtLeast, reading.resets],
    ['5-hour', reading.fiveHour, o.fiveHourAtLeast, reading.fiveHourResets],
  ];
  const notes = [];
  for (const [name, percent, need, resets] of windows) {
    if (typeof need !== 'number') continue;
    if (typeof percent !== 'number') { notes.push(`no ${name} reading`); continue; }
    if (resets && now >= new Date(resets)) { notes.push(`the ${name} window reset at ${resets}`); continue; }
    if (percent >= need) return { on: true, why: `${name} ${percent}% is at or past ${need}%` };
    notes.push(`${name} ${percent}% is under ${need}%`);
  }
  return { on: false, why: notes.join('; ') };
}

function git(dir, args) {
  return execFileSync('git', ['-C', dir, ...args], { encoding: 'utf8', stdio: ['ignore', 'pipe', 'pipe'] }).trim();
}

// A write run's worktree must belong to this repo, sit on task/*, and carry
// the guard hook. Returns the problem, or null.
function worktreeProblem(wt, root = ROOT) {
  if (!wt) return 'a write role needs --worktree <path> (make one with node tools/task.js new B-NNN)';
  if (!fs.existsSync(wt)) return `${wt} doesn't exist`;
  let branch, common, mine;
  try {
    branch = git(wt, ['rev-parse', '--abbrev-ref', 'HEAD']);
    common = path.resolve(wt, git(wt, ['rev-parse', '--git-common-dir']));
    mine = path.resolve(root, git(root, ['rev-parse', '--git-common-dir']));
  } catch (err) { return `${wt} isn't a git worktree (${err.message.split('\n')[0]})`; }
  if (common.toLowerCase() !== mine.toLowerCase()) return `${wt} belongs to another repository`;
  if (!branch.startsWith('task/')) return `${wt} is on ${branch}, not a task/* branch`;
  if (!fs.existsSync(path.join(wt, '.agents', 'hooks.json'))) return `${wt} has no .agents/hooks.json, so the guard hook wouldn't run`;
  // The worktree runs its own guard, hooks and the scripts they call, so every
  // protected path must match main: no edits (committed or not), no extra files.
  const { PROTECTED } = require('./agy-guard.js');
  const guarded = PROTECTED.filter((p) => p !== '.git/' && p !== '.claude/').map((p) => p.replace(/\/$/, ''));
  try {
    execFileSync('git', ['-C', wt, 'diff', '--quiet', 'main', '--', ...guarded], { stdio: 'ignore' });
  } catch { return `${wt}: the guard, the hooks or a script they run differs from main (${guarded.join(', ')}), so the guard can't be trusted there`; }
  const extra = git(wt, ['ls-files', '--others', '--', ...guarded]);
  if (extra) return `${wt}: untracked files where the guard and hooks live: ${extra.split('\n').slice(0, 3).join(', ')}`;
  return null;
}

// The role's own instructions, as Claude's subagent of that role gets them
// (the text of .claude/agents/<role>.md, B-056), so a delegated run
// keeps the same discipline. CLAUDE.md reads as AGENTS.md (Antigravity's
// rulebook), and a write run drops "Do not commit": it commits on its task
// branch as told below. Empty when the file or the role is missing.
function rolePrompt(role, write, root = ROOT) {
  let p = '';
  try { p = fs.readFileSync(path.join(root, '.claude', 'agents', role + '.md'), 'utf8'); } catch { return ''; }
  p = p.replace(/^\uFEFF?---\r?\n[\s\S]*?\r?\n---[ \t]*(\r?\n|$)/, '');
  p = p.split('CLAUDE.md').join('AGENTS.md');
  if (write) p = p.replace(/\s*Do not commit[^.]*\./g, '');
  return p.trim();
}

// What a read-only run may use, as the guard (tools/agy-guard.js) allows it.
const READ_TOOLS = 'Read with your file viewing tools; to search, the guard allows only git grep, git ls-files, git status, git diff, git log and git show, with plain flags, node tools/jar.js list|read|grep|class to read mod jars ("node tools/jar.js grep <jar> <regex>", or "class <jar> <a.b.Class>" for a class as javap prints it, where <jar> is enough of a file name in minecraft/mods to match exactly one jar, such as create-1.21.1; or "grep --all <regex>" over every jar, which is slow), and node tools/peek.js list|tree|grep to list and search the main folder\'s files, git-ignored ones included ("node tools/peek.js grep reference/source/<mod> <regex>", paths relative to the main folder), all without quotes, commas or other shell syntax. No run may open a secrets file.';

function preamble(role, model, write, wt, branch, root = ROOT) {
  const lines = [
    `You are a delegate of a Claude Code session working on the Faetouched modpack, standing in for its ${role} subagent while the Anthropic usage limit is nearly spent. Follow AGENTS.md and your rules.`,
  ];
  const own = rolePrompt(role, write, root);
  if (own) lines.push(`The ${role} subagent's instructions, which apply to you too: ${own}`);
  if (write) {
    lines.push(`This is a write run in the task worktree ${wt} on branch ${branch}. Edit files only inside it with your file tools (the guard, hooks and .claude/ are protected). ${mainFolderNote(root)} To commit: stage with "git add <explicit paths>", write the message to .claude/handoffs/commit-msg.txt (ending with the line "Co-Authored-By: Antigravity ${model} <noreply@antigravity.invalid>"), then run "git commit -F .claude/handoffs/commit-msg.txt". The guard allows only these commands: git status, diff, log, show, grep, ls-files, add <paths>, commit -F <that file>, node tools/jar.js list|read|grep|class, node tools/peek.js list|tree|grep, node tools/agents-rules.js --check and powershell -NoProfile -ExecutionPolicy Bypass -File tools/check-knowledge.ps1, without quotes or other shell syntax. Never push, merge or switch branches; the Claude session reviews and merges.`);
  } else {
    lines.push(`This is a read-only run: change no files. ${READ_TOOLS} Report what you find.`);
  }
  lines.push('Never call Claude or agy yourself. If the guard refuses something, do not work around it: say in your summary what you needed.');
  lines.push('End your reply with a section headed "Summary" of at most 200 words: what you did, files changed, commits made, anything you could not do or confirm, and every problem you hit (what failed, the cause or "cause unknown", what you did instead), however small.');
  return lines.join('\n');
}

// agy's arguments for a delegated run. A write run works in its task worktree,
// which holds no git-ignored files (mod jars, reference/source, the game's
// logs), and agy reads only inside its workspace: one read outside it ends a
// headless run with an empty reply (B-114's and B-116's first runs). So a write
// run gets one read rule for the main folder, for this session only (B-117,
// the author's call, 2026-12-05: a run reads what a Claude session reads).
// Reading is all that widens: the rule names read_file alone, the workspace
// stays the worktree, and the guard still refuses every file change outside
// it and every read of a secrets file. A read run already works in the main
// folder. NOT --add-dir: with the main folder added as a second workspace
// folder, a run's commands ran in the main folder ("git status" answered "On
// branch main" in a probe on 2026-12-05), where git add and git commit would
// have landed on main; with the rule they stay in the worktree (same probe).
// The rule's form is agy's own: read_file(<folder>), forward slashes, no
// wildcard (read_file(<folder>/**) granted nothing in that probe).
// A folder whose name holds a bracket would end the rule early, so it gets no
// rule: such a run reads its worktree only, as before B-117.
function readRule(root) {
  if (/[()]/.test(String(root))) return null;
  return `read_file(${String(root).split(path.sep).join('/')})`;
}
// What a write run is told about the main folder: with the read rule, that it may open files
// there; without one (readRule), only that peek.js can list and search it, since one refused
// read would end the run (a reviewer, B-117).
function mainFolderNote(root) {
  const where = `Mod jars, reference/source, logs and other git-ignored files exist only in the main folder, ${root}.`;
  const peek = 'List or search them with "node tools/peek.js list|tree|grep <path relative to the main folder>"';
  if (!readRule(root)) return `${where} ${peek}; your file viewer cannot open files there on this run, so do not try. Change nothing there.`;
  return `You may read the main folder too. ${where} Open its files by absolute path with your file viewer. ${peek}. Change nothing there, and no run may open a secrets file.`;
}
function runArgs(prompt, model, minutes, write, root = ROOT) {
  const a = ['-p', prompt, '--model', model, '--mode', 'accept-edits', '--output-format', 'json', '--print-timeout', `${minutes}m`];
  const rule = write ? readRule(root) : null;
  if (rule) a.push('--settings', JSON.stringify({ permissions: { allow: [rule] } }));
  return a;
}

// Runs a command, and on timeout kills its whole process tree (taskkill /T),
// so nothing it started keeps running. Resolves { status, stdout, stderr, error }.
function runTree(cmd, args, opts, ms) {
  return new Promise((resolve) => {
    const child = spawn(cmd, args, { ...opts, stdio: ['ignore', 'pipe', 'pipe'], windowsHide: true });
    let stdout = '';
    let stderr = '';
    let timedOut = false;
    child.stdout.on('data', (d) => { stdout += d; });
    child.stderr.on('data', (d) => { stderr += d; });
    const timer = setTimeout(() => {
      timedOut = true;
      try { spawnSync('taskkill', ['/PID', String(child.pid), '/T', '/F'], { stdio: 'ignore' }); } catch { child.kill(); }
    }, ms);
    child.on('error', (err) => { clearTimeout(timer); resolve({ status: null, stdout, stderr, error: err }); });
    child.on('close', (code) => {
      clearTimeout(timer);
      resolve({ status: code, stdout, stderr, error: timedOut ? Object.assign(new Error(`timed out after ${Math.round(ms / 60000)} min; process tree killed`), { code: 'ETIMEDOUT' }) : undefined });
    });
  });
}

// Whether agy stopped on a spent quota, from its stderr: { reset } or null.
// agy writes `AGY_ERROR: {...}` with status RESOURCE_EXHAUSTED (code 429) and
// "Resets in 3h30m8s." in its short_error (seen in the B-054 bench, 2026-11-24).
// Only that line counts: a reply or brief that mentions quotas is no stop.
const QUOTA_EXIT = 5;
function quotaStop(stderr) {
  for (const line of String(stderr || '').split(/\r?\n/)) {
    const m = /^\s*AGY_ERROR:\s*(\{.*\})\s*$/.exec(line);
    if (!m) continue;
    let e;
    try { e = JSON.parse(m[1]); } catch { continue; }
    if (e.status !== 'RESOURCE_EXHAUSTED' && e.error_code !== 429) continue;
    const r = /Resets in ([0-9hms]+)/.exec(String(e.short_error || ''));
    return { reset: r ? r[1] : null };
  }
  return null;
}
function quotaMessage(q, model) {
  return `QUOTA: the Antigravity quota for ${model} is spent${q.reset ? ` (resets in ${q.reset})` : ''}. Stop and tell the author; they decide whether there is a fallback (B-066). Don't rerun on another model unasked.`;
}

function findAgy() {
  const local = path.join(process.env.LOCALAPPDATA || path.join(os.homedir(), 'AppData', 'Local'), 'agy', 'bin', 'agy.exe');
  return fs.existsSync(local) ? local : 'agy';
}

function stamp(d = new Date()) { return d.toISOString().replace(/[-:]/g, '').replace(/\.\d+Z$/, 'Z'); }

function parseArgs(argv) {
  const out = { _: [] };
  for (let i = 0; i < argv.length; i++) {
    const a = argv[i];
    if (a === '--force' || a === '--dry-run' || a === '--all') out[a.slice(2)] = true;
    // --model is ask-claude's; a value flag not listed here would land in `_`
    // and be dropped silently (--model was, until B-052).
    else if (a === '--worktree' || a === '--timeout' || a === '--title' || a === '--model') out[a.slice(2)] = argv[++i];
    else out._.push(a);
  }
  return out;
}

// A run's short name for the run log and the session meter's Routes list
// (model-router 0.13.0 reads `title`): --title if given, else the brief's first
// `#` heading, else empty (the meter then shows the role). One line, at most
// 120 characters.
// Headings inside ``` or ~~~ fences (shell comments) don't count, nor do empty
// ones; closing hashes ("Title ##") are dropped.
function headingOf(text) {
  let fence = null;
  // A leading byte-order mark needs no strip: JavaScript's \s matches U+FEFF.
  for (const raw of String(text || '').split(/\r?\n/)) {
    const f = /^\s{0,3}(`{3,}|~{3,})/.exec(raw);
    if (f) { if (!fence) fence = f[1][0]; else if (f[1][0] === fence) fence = null; continue; }
    if (fence) continue;
    const m = /^\s{0,3}#{1,6}[ \t]+(.*)$/.exec(raw);
    const h = m && m[1].replace(/[ \t]+#+[ \t]*$/, '').trim();
    if (h) return h;
  }
  return '';
}
function briefTitle(text, given) {
  const pick = given != null && String(given).trim() ? String(given) : headingOf(text);
  const t = pick.replace(/\s+/g, ' ').trim();
  return t.length > 120 ? `${t.slice(0, 119)}…` : t;
}

function resolveLocalClaudeFile(root, name) {
  const direct = path.join(root, '.claude', name);
  if (fs.existsSync(direct)) return direct;
  try {
    const { mainOfTaskFolder } = require('./task.js');
    const main = mainOfTaskFolder(root);
    if (main) {
      const fallback = path.join(main, '.claude', name);
      if (fs.existsSync(fallback)) return fallback;
    }
  } catch { /* ignore */ }
  return direct;
}

function loadCfg(root = ROOT) {
  return JSON.parse(fs.readFileSync(resolveLocalClaudeFile(root, 'agy-routes.json'), 'utf8'));
}

// The end of a file, since a decision log can pass a megabyte.
function tailOf(file, bytes = 262144) {
  const fd = fs.openSync(file, 'r');
  try {
    const size = fs.fstatSync(fd).size;
    const buf = Buffer.alloc(Math.min(size, bytes));
    fs.readSync(fd, buf, 0, buf.length, size - buf.length);
    return buf.toString('utf8');
  } finally { fs.closeSync(fd); }
}

// The newest usage reading from every place model-router keeps its meter lines (ADR 0021):
// its plugin store (one `meter:<folder>` list per project with no routing) and, where a
// project still routes, .claude/routing-decisions.jsonl. The limits belong to the account,
// so a reading from any folder counts. FAETOUCHED_PLUGIN_STORE moves the store, for tests.
function readingFrom(root = ROOT, { log, store } = {}) {
  const found = [];
  const add = (read) => { try { const r = latestWeekly(read()); if (r && Number.isFinite(Date.parse(r.at))) found.push(r); } catch { /* missing or half-written: the others count */ } };
  add(() => tailOf(log || resolveLocalClaudeFile(root, 'routing-decisions.jsonl')));
  const dir = store || process.env.FAETOUCHED_PLUGIN_STORE || path.join(os.homedir(), '.claude', 'plugins', 'store');
  let names = [];
  try { names = fs.readdirSync(dir).filter((n) => /^model-router_.*\.json$/.test(n)); } catch { /* no store */ }
  for (const n of names) {
    let data = {};
    try { data = JSON.parse(fs.readFileSync(path.join(dir, n), 'utf8')) || {}; } catch { continue; }
    for (const [key, lines] of Object.entries(data)) if (key.startsWith('meter:') && Array.isArray(lines)) add(() => lines.join('\n'));
  }
  return found.reduce((best, r) => (!best || Date.parse(r.at) > Date.parse(best.at) ? r : best), null);
}

function status() {
  const cfg = loadCfg();
  const g = overflowGate(readingFrom(), cfg);
  console.log(`overflow: ${g.on ? 'ON' : 'off'} (${g.why})`);
  for (const [role, r] of Object.entries(cfg.roles)) console.log(`  ${role}: ${r.model}${r.write ? ' (write, needs --worktree)' : ' (read-only)'}`);
  for (const [role, why] of Object.entries(cfg.stayOnClaude)) console.log(`  ${role}: stays on Claude (${why})`);
  if (cfg.reddit) console.log(`  reddit: ${cfg.reddit.model} (read-only, not meter-gated: node tools/agy.js reddit <question>)`);
  if (cfg.creative) {
    for (const [kind, k] of Object.entries(cfg.creative.kinds || {})) {
      console.log(`  creative ${kind}: ${cfg.creative.model}${k.built === false ? ' (not built yet)' : ' (read-only, not meter-gated: node tools/agy.js creative ' + kind + ' <brief.md>)'}`);
    }
  }
  return 0;
}

async function run(args) {
  if (process.env.FAETOUCHED_DELEGATE === '1') { console.log('refused: this is already a delegated run (loop guard)'); return 3; }
  const [role, brief] = args._;
  const cfg = loadCfg();
  if (!role || !brief) { console.log('usage: node tools/agy.js run <role> <brief.md> [--worktree <path>] [--title <text>] [--force] [--timeout <min>] [--dry-run]'); return 2; }
  if (cfg.stayOnClaude[role]) { console.log(`refused: ${role} stays on Claude (${cfg.stayOnClaude[role]})`); return 2; }
  const route = cfg.roles[role];
  if (!route) { console.log(`refused: no route "${role}" (have: ${Object.keys(cfg.roles).join(', ')})`); return 2; }
  if (!fs.existsSync(brief)) { console.log(`refused: brief ${brief} not found`); return 2; }

  const gate = overflowGate(readingFrom(), cfg);
  if (!gate.on && !args.force) { console.log(`refused: overflow is off (${gate.why}); use the Agent tool, or --force only if the author asked for this run`); return 4; }

  const write = !!route.write;
  let cwd = ROOT;
  let branch = '';
  if (write) {
    const problem = worktreeProblem(args.worktree);
    if (problem) { console.log(`refused: ${problem}`); return 2; }
    cwd = path.resolve(args.worktree);
    branch = git(cwd, ['rev-parse', '--abbrev-ref', 'HEAD']);
  } else if (!fs.existsSync(path.join(ROOT, '.agents', 'hooks.json'))) {
    console.log('refused: .agents/hooks.json is missing, so the guard hook would not run'); return 2;
  }

  // The brief goes inside the workspace (git-ignored), where agy may read it.
  // Nothing is written before the dry-run return below.
  const handoffs = path.join(cwd, '.claude', 'handoffs');
  // The process id keeps two runs of one role started in the same second
  // from sharing a result file (B-118 and B-119, 2026-12-05).
  const id = `${stamp()}-${role}-${process.pid}`;
  const briefCopy = path.join(handoffs, `${id}-brief.md`);
  const briefText = fs.readFileSync(brief, 'utf8'); // kept as given: the run may edit its copy
  const title = briefTitle(briefText, args.title);
  // A route may stand in for another agent (`as` in agy-routes.json, B-115): it then takes that
  // agent's instructions from .claude/agents/, and only its model differs.
  const prompt = `${preamble(route.as || role, route.model, write, cwd, branch)}\n\nYour task is in the file ${briefCopy}. Read it with your file viewer, then do it.`;

  // No permission grants and accept-edits for both kinds of run: the guard hook
  // approves or denies every command and file change itself (plan mode would
  // stop at a plan waiting for a click; an ungranted command would end the run
  // with an empty reply).
  const minutes = Number(args.timeout || 30);
  if (!(minutes > 0 && minutes <= 240)) { console.log(`refused: --timeout is minutes from 1 to 240, not ${args.timeout}`); return 2; }
  const agyArgs = runArgs(prompt, route.model, minutes, write);
  const env = { ...process.env, FAETOUCHED_DELEGATE: '1', FAETOUCHED_AGY_MODE: write ? 'write' : 'read', FAETOUCHED_AGY_ROOT: cwd };

  if (args['dry-run']) {
    console.log(JSON.stringify({ cwd, title, agy: findAgy(), args: agyArgs, env: { FAETOUCHED_DELEGATE: '1', FAETOUCHED_AGY_MODE: env.FAETOUCHED_AGY_MODE, FAETOUCHED_AGY_ROOT: cwd }, gate }, null, 1));
    return 0;
  }
  fs.mkdirSync(handoffs, { recursive: true });
  fs.writeFileSync(briefCopy, briefText);

  const started = Date.now();
  // The feed goes to the main folder, where the meter is; tool-call paths lose the run's own folder.
  const live = startFeed({ feedFile: feedFileOf(ROOT), root: cwd, key: id, title, role, model: route.model, needle: `${id}-brief.md`, startedMs: started });
  const res = await runTree(findAgy(), agyArgs, { cwd, env }, (minutes + 2) * 60000);
  const seconds = Math.round((Date.now() - started) / 1000);
  let out = null;
  try { out = JSON.parse(res.stdout); } catch { /* reported below */ }
  live.stop(resultWord(res, out, quotaStop(res.stderr)), seconds, out && out.response);
  // Results stay in the main folder, which outlives a removed worktree.
  const results = path.join(ROOT, '.claude', 'handoffs');
  fs.mkdirSync(results, { recursive: true });
  const resultFile = path.join(results, `${id}-result.json`);
  const spawnError = res.error ? `${res.error.code || ''} ${res.error.message}`.trim() : null;
  fs.writeFileSync(resultFile, JSON.stringify({ role, title, model: route.model, write, cwd, branch, gate, brief: briefText, exit: res.status, spawnError, stderr: res.stderr, result: out, raw: out ? undefined : res.stdout }, null, 1));

  const q = quotaStop(res.stderr);
  const log = { at: new Date().toISOString(), role, title, model: route.model, write, branch: branch || null, forced: !gate.on, gate: gate.why, exit: res.status, spawnError, quota: q ? (q.reset || true) : undefined, status: out && out.status, seconds, usage: out && out.usage, conversation: out && out.conversation_id, result: path.relative(ROOT, resultFile).replace(/\\/g, '/') };
  fs.appendFileSync(path.join(ROOT, '.claude', 'agy-log.jsonl'), JSON.stringify(log) + '\n');

  console.log(`agy ${role} on ${route.model}${write ? ` in ${branch}` : ' (read-only)'}: ${out ? out.status : `no JSON (exit ${res.status}${spawnError ? `, ${spawnError}` : ''})`}, ${seconds} s${out && out.usage ? `, ${out.usage.input_tokens} in / ${out.usage.output_tokens} out` : ''}`);
  if (res.stderr && res.stderr.trim()) console.log(`stderr: ${res.stderr.trim().slice(0, 600)}`);
  if (out && out.response) {
    const r = out.response.trim();
    console.log(r.length > 6000 ? `${r.slice(0, 6000)}\n[... cut at 6000 characters; full reply in the result file]` : r);
  }
  console.log(`full result: ${resultFile}`);
  const quota = quotaStop(res.stderr);
  if (quota) { console.log(quotaMessage(quota, route.model)); return QUOTA_EXIT; }
  if (out && out.status === 'SUCCESS' && !(out.response || '').trim()) console.log('empty reply: agy stopped early (see stderr above); treat the run as failed');
  return out && out.status === 'SUCCESS' && (out.response || '').trim() ? 0 : 1;
}

// --- `reddit`: Reddit research through Gemini (B-058, the author's go-ahead,
// 2026-11-24). Two test runs that day showed headless agy has 15 tools and no
// URL reader on any model; search_web answers from Google's grounding, which
// draws on Reddit and links it through Google redirects. So a run distils what
// the searches surfaced, and the preamble keeps it from inventing threads (the
// Flash test made up two thread titles when asked for threads). The author:
// distilled findings are enough, no redirect resolving.

const REDDIT_MAX_QUESTION = 8000;

// The question: the file's text when the one argument names a file, else the
// arguments joined as text.
const isFile = (f) => { try { return fs.statSync(f).isFile(); } catch { return false; } };
function redditQuestion(parts, exists = isFile, read = (f) => fs.readFileSync(f, 'utf8')) {
  if (!parts || !parts.length) return '';
  if (parts.length === 1 && exists(parts[0])) return String(read(parts[0])).trim();
  return parts.join(' ').trim();
}

function redditPreamble() {
  return [
    'You are a research delegate of a Claude Code session working on Faetouched, a fae-themed Minecraft 1.21.1 NeoForge modpack. Claude\'s own web tools cannot read Reddit; you are asked because your web search draws on Reddit through Google.',
    'This is a read-only run: change no files, run no commands and read no project files. Use search_web only, with several different queries: the question\'s own terms with the word reddit, the subreddits likely to discuss it (such as r/feedthebeast, r/Minecraft, r/MinecraftMod or r/admincraft), and the mod, setting or feature names involved. Keep searching until new queries stop adding points, up to about eight queries.',
    'Distil what Reddit users say. Rules: report only what your searches returned. Mark each point\'s origin in brackets: [reddit] when the result came from reddit.com, [web: <site>] when it came from elsewhere. Never invent thread titles, usernames, quotes, scores, dates or URLs, and never claim you opened a thread: you cannot. Say how strong each point is (a theme across several sources, or a single mention) and how recent (game versions or years) where the results show it. Give both sides of a disagreement. Prefer specifics (mod names, settings, versions, numbers) to generalities.',
    'Reply in this shape: "## Answer" with the distilled points as bullets, most useful first; "## Signal" with roughly how many distinct Reddit sources your results drew on, how recent they were, and how far to trust the answer; "## Gaps" with what the question asked that the searches could not answer; "## Summary" in at most 100 words, ending with every problem you hit (a failed search, a refused tool), however small.',
  ].join('\n');
}

const REDDIT_SECTIONS = ['## Answer', '## Signal', '## Gaps', '## Summary'];
function redditMissingSections(reply) {
  return REDDIT_SECTIONS.filter((h) => !new RegExp(`^${h}\\b`, 'm').test(String(reply || '')));
}

async function reddit(args) {
  if (process.env.FAETOUCHED_DELEGATE === '1') { console.log('refused: this is already a delegated run (loop guard)'); return 3; }
  const usage = 'usage: node tools/agy.js reddit <question.md | question text> [--title <text>] [--model <gemini slug>] [--timeout <min>] [--dry-run]';
  const question = redditQuestion(args._);
  if (!question) { console.log(usage); return 2; }
  if (question.length > REDDIT_MAX_QUESTION) { console.log(`refused: the question is ${question.length} characters, over ${REDDIT_MAX_QUESTION}`); return 2; }
  const route = loadCfg().reddit;
  if (!route || !route.model) { console.log('refused: no "reddit" route in .claude/agy-routes.json'); return 2; }
  const model = args.model || route.model;
  if (!/^gemini-/.test(model)) { console.log(`refused: --model ${model}: Reddit runs stay on Gemini, whose search draws on Reddit through Google`); return 2; }
  if (!fs.existsSync(path.join(ROOT, '.agents', 'hooks.json'))) { console.log('refused: .agents/hooks.json is missing, so the guard hook would not run'); return 2; }
  const minutes = Number(args.timeout || route.timeoutMinutes || 15);
  if (!(minutes > 0 && minutes <= 60)) { console.log(`refused: --timeout is minutes from 1 to 60, not ${args.timeout}`); return 2; }
  const firstLine = question.split(/\r?\n/).find((l) => l.trim()) || '';
  const title = briefTitle(question, args.title) || briefTitle('', firstLine);
  const prompt = `${redditPreamble()}\n\nThe question:\n${question}`;
  const agyArgs = ['-p', prompt, '--model', model, '--mode', 'accept-edits', '--output-format', 'json', '--print-timeout', `${minutes}m`];
  const env = { ...process.env, FAETOUCHED_DELEGATE: '1', FAETOUCHED_AGY_MODE: 'read', FAETOUCHED_AGY_ROOT: ROOT };

  if (args['dry-run']) {
    // The environment shown is the one the run would get, read from `env` itself.
    console.log(JSON.stringify({ cwd: ROOT, title, model, agy: findAgy(), args: agyArgs, env: { FAETOUCHED_DELEGATE: env.FAETOUCHED_DELEGATE, FAETOUCHED_AGY_MODE: env.FAETOUCHED_AGY_MODE, FAETOUCHED_AGY_ROOT: env.FAETOUCHED_AGY_ROOT } }, null, 1));
    return 0;
  }
  const started = Date.now();
  // A Reddit run has no brief copy to name, so its transcript is found by a plain stretch of the question.
  const live = startFeed({ feedFile: feedFileOf(ROOT), root: ROOT, key: `${stamp()}-reddit-${process.pid}`, title, role: 'reddit', model, needle: safeNeedle(question), startedMs: started });
  const res = await runTree(findAgy(), agyArgs, { cwd: ROOT, env }, (minutes + 2) * 60000);
  const seconds = Math.round((Date.now() - started) / 1000);
  let out = null;
  try { out = JSON.parse(res.stdout); } catch { /* reported below */ }
  live.stop(resultWord(res, out, quotaStop(res.stderr)), seconds, out && out.response);
  const results = path.join(ROOT, '.claude', 'handoffs');
  fs.mkdirSync(results, { recursive: true });
  // The process id keeps two runs that finish in the same second apart.
  const resultFile = path.join(results, `${stamp()}-reddit-${process.pid}-result.json`);
  const spawnError = res.error ? `${res.error.code || ''} ${res.error.message}`.trim() : null;
  fs.writeFileSync(resultFile, JSON.stringify({ role: 'reddit', title, model, write: false, cwd: ROOT, brief: question, exit: res.status, spawnError, stderr: res.stderr, result: out, raw: out ? undefined : res.stdout }, null, 1));
  const q = quotaStop(res.stderr);
  const log = { at: new Date().toISOString(), role: 'reddit', title, model, write: false, branch: null, forced: false, gate: 'Reddit research, not meter-gated (B-058)', exit: res.status, spawnError, quota: q ? (q.reset || true) : undefined, status: out && out.status, seconds, usage: out && out.usage, conversation: out && out.conversation_id, result: path.relative(ROOT, resultFile).replace(/\\/g, '/') };
  fs.appendFileSync(path.join(ROOT, '.claude', 'agy-log.jsonl'), JSON.stringify(log) + '\n');

  const reply = out && out.response ? out.response.trim() : '';
  console.log(`agy reddit on ${model} (read-only): ${out ? out.status : `no JSON (exit ${res.status}${spawnError ? `, ${spawnError}` : ''})`}, ${seconds} s${out && out.usage ? `, ${out.usage.input_tokens} in / ${out.usage.output_tokens} out` : ''}`);
  if (res.stderr && res.stderr.trim()) console.log(`stderr: ${res.stderr.trim().slice(0, 600)}`);
  // A calling agent reads the reply from here, so print it whole up to a high
  // cap (the first test reply ran past 8,000 characters and lost its Summary).
  if (reply) console.log(reply.length > 20000 ? `${reply.slice(0, 20000)}\n[... cut at 20000 characters; full reply in the result file]` : reply);
  const missing = reply ? redditMissingSections(reply) : [];
  if (missing.length) console.log(`note: the reply lacks ${missing.join(', ')}; read it with care`);
  console.log(`full result: ${resultFile}`);
  const quota = quotaStop(res.stderr);
  if (quota) { console.log(quotaMessage(quota, model)); return QUOTA_EXIT; }
  if (out && out.status === 'SUCCESS' && !reply) console.log('empty reply: agy stopped early (see stderr above); treat the run as failed');
  return out && out.status === 'SUCCESS' && reply ? 0 : 1;
}

// --- `creative`: work with no ground truth on Gemini Neon XHigh (B-066, the
// author's call, 2026-11-25). The test: if a script, a dump or the game can
// say the result is right, it stays on Claude; if only the author's eye can,
// it goes here. Read-only runs: the reply is the work, and the Claude session
// places it (mixed tasks are split: Claude writes the files and IDs, Gemini
// the words). The brief gives the context and criteria; Gemini picks its own
// direction (voice, palette, mood) and reads the knowledge base itself.

const CREATIVE_SECTIONS = {
  writer: ['## Work', '## Direction', '## Summary'],
  critic: ['## Verdict', '## Strengths', '## Problems', '## Alternatives', '## Questions for the author', '## Summary'],
};

function creativePreamble(kind) {
  const lines = [
    'You are a creative delegate of a Claude Code session working on Faetouched, a fae-themed Minecraft 1.21.1 NeoForge modpack. The author routes work to you that has no ground truth and wants creative taste. Follow AGENTS.md.',
    'Pull context from the knowledge base where it is relevant before you start: knowledge/index.md, the vision and its pillars in knowledge/vision/pack-vision.md, and the gameplay, world, or suite docs the brief names. The brief gives the context and the criteria; within them, choose your own direction and say what you chose.',
    `This is a read-only run: change no files. ${READ_TOOLS} Your reply is the deliverable.`,
  ];
  if (kind === 'writer') {
    lines.push('Write what the brief asks for (story, dialogue, lore, quest or flavour text) in full, ready to use: Claude will place your text in the pack\'s files and IDs, so write no file formats, IDs or code unless the brief asks. Keep to the facts of the pack the knowledge base records; where the story needs a fact it doesn\'t record, invent it and list it.');
    lines.push('Reply in this shape: "## Work" with the text itself; "## Direction" with the voice, tone and choices you made, and any facts you invented; "## Summary" in at most 150 words, ending with every problem you hit (a refused tool, a file you could not read), however small.');
  } else {
    lines.push('Give a second opinion on the proposal in the brief, drafted by Claude for the author: a design built from layers of creative decisions. Judge it as a designer: whether its layers hang together, whether they serve the vision and the pillars, what is bland, derivative or overbuilt, what is missing, and what would make it more memorable to play. Be direct and specific, and propose concrete alternatives, not general advice. Leave IDs, code and numbers to Claude.');
    lines.push('Reply in this shape: "## Verdict" in one paragraph (adopt as is, adopt with changes, or rethink); "## Strengths"; "## Problems", most important first; "## Alternatives", each tied to a problem; "## Questions for the author", only the ones that are truly the author\'s taste to settle; "## Summary" in at most 150 words, ending with every problem you hit, however small.');
  }
  lines.push('Never call Claude or agy yourself. If the guard refuses something, do not work around it: say in your summary what you needed.');
  return lines.join('\n');
}

function creativeMissingSections(kind, reply) {
  return (CREATIVE_SECTIONS[kind] || []).filter((h) => !new RegExp(`^${h}\\b`, 'm').test(String(reply || '')));
}

async function creative(args) {
  if (process.env.FAETOUCHED_DELEGATE === '1') { console.log('refused: this is already a delegated run (loop guard)'); return 3; }
  const usage = 'usage: node tools/agy.js creative <writer|critic|artist> <brief.md> [--title <text>] [--timeout <min>] [--dry-run]';
  const [kind, brief] = args._;
  if (!kind || !brief) { console.log(usage); return 2; }
  const route = loadCfg().creative;
  if (!route || !route.model || !route.kinds) { console.log('refused: no "creative" route in .claude/agy-routes.json'); return 2; }
  const k = route.kinds[kind];
  if (!k) { console.log(`refused: no creative kind "${kind}" (have: ${Object.keys(route.kinds).join(', ')})`); return 2; }
  if (k.built === false || !CREATIVE_SECTIONS[kind]) { console.log(`refused: creative ${kind} isn't built yet (${k.about})`); return 2; }
  if (!isFile(brief)) { console.log(`refused: brief ${brief} not found`); return 2; }
  if (!fs.existsSync(path.join(ROOT, '.agents', 'hooks.json'))) { console.log('refused: .agents/hooks.json is missing, so the guard hook would not run'); return 2; }
  const minutes = Number(args.timeout || route.timeoutMinutes || 45);
  if (!(minutes > 0 && minutes <= 120)) { console.log(`refused: --timeout is minutes from 1 to 120, not ${args.timeout}`); return 2; }

  const handoffs = path.join(ROOT, '.claude', 'handoffs');
  const id = `${stamp()}-${kind}-${process.pid}`;
  const briefCopy = path.join(handoffs, `${id}-brief.md`);
  const briefText = fs.readFileSync(brief, 'utf8');
  const title = briefTitle(briefText, args.title);
  const prompt = `${creativePreamble(kind)}\n\nYour task is in the file ${briefCopy}. Read it with your file viewer, then do it.`;
  const agyArgs = ['-p', prompt, '--model', route.model, '--mode', 'accept-edits', '--output-format', 'json', '--print-timeout', `${minutes}m`];
  const env = { ...process.env, FAETOUCHED_DELEGATE: '1', FAETOUCHED_AGY_MODE: 'read', FAETOUCHED_AGY_ROOT: ROOT };
  const gate = `creative ${kind} (B-066), not gated on Claude's meter`;

  if (args['dry-run']) {
    console.log(JSON.stringify({ cwd: ROOT, title, model: route.model, agy: findAgy(), args: agyArgs, env: { FAETOUCHED_DELEGATE: env.FAETOUCHED_DELEGATE, FAETOUCHED_AGY_MODE: env.FAETOUCHED_AGY_MODE, FAETOUCHED_AGY_ROOT: env.FAETOUCHED_AGY_ROOT }, gate }, null, 1));
    return 0;
  }
  fs.mkdirSync(handoffs, { recursive: true });
  fs.writeFileSync(briefCopy, briefText);

  const started = Date.now();
  const live = startFeed({ feedFile: feedFileOf(ROOT), root: ROOT, key: id, title, role: kind, model: route.model, needle: `${id}-brief.md`, startedMs: started });
  const res = await runTree(findAgy(), agyArgs, { cwd: ROOT, env }, (minutes + 2) * 60000);
  const seconds = Math.round((Date.now() - started) / 1000);
  let out = null;
  try { out = JSON.parse(res.stdout); } catch { /* reported below */ }
  live.stop(resultWord(res, out, quotaStop(res.stderr)), seconds, out && out.response);
  const resultFile = path.join(handoffs, `${id}-result.json`);
  const spawnError = res.error ? `${res.error.code || ''} ${res.error.message}`.trim() : null;
  const quota = quotaStop(res.stderr);
  fs.writeFileSync(resultFile, JSON.stringify({ role: kind, creative: true, title, model: route.model, write: false, cwd: ROOT, gate, brief: briefText, exit: res.status, spawnError, quota, stderr: res.stderr, result: out, raw: out ? undefined : res.stdout }, null, 1));
  const log = { at: new Date().toISOString(), role: kind, creative: true, title, model: route.model, write: false, branch: null, forced: false, gate, exit: res.status, spawnError, quota: quota ? (quota.reset || true) : undefined, status: out && out.status, seconds, usage: out && out.usage, conversation: out && out.conversation_id, result: path.relative(ROOT, resultFile).replace(/\\/g, '/') };
  fs.appendFileSync(path.join(ROOT, '.claude', 'agy-log.jsonl'), JSON.stringify(log) + '\n');

  const reply = out && out.response ? out.response.trim() : '';
  console.log(`agy creative ${kind} on ${route.model} (read-only): ${out ? out.status : `no JSON (exit ${res.status}${spawnError ? `, ${spawnError}` : ''})`}, ${seconds} s${out && out.usage ? `, ${out.usage.input_tokens} in / ${out.usage.output_tokens} out` : ''}`);
  if (res.stderr && res.stderr.trim()) console.log(`stderr: ${res.stderr.trim().slice(0, 600)}`);
  if (reply) console.log(reply.length > 30000 ? `${reply.slice(0, 30000)}\n[... cut at 30000 characters; full reply in the result file]` : reply);
  const missing = reply ? creativeMissingSections(kind, reply) : [];
  if (missing.length) console.log(`note: the reply lacks ${missing.join(', ')}; read it with care`);
  console.log(`full result: ${resultFile}`);
  if (quota) { console.log(quotaMessage(quota, route.model)); return QUOTA_EXIT; }
  if (out && out.status === 'SUCCESS' && !reply) console.log('empty reply: agy stopped early (see stderr above); treat the run as failed');
  return out && out.status === 'SUCCESS' && reply ? 0 : 1;
}

// --- `runs`: our own view of past delegated runs (agy's headless runs and
// ask-claude's calls appear in neither app's sidebar; B-052). Reads the run log
// (.claude/agy-log.jsonl) and each run's result file in .claude/handoffs/.

function readRuns(root = ROOT) {
  const f = path.join(root, '.claude', 'agy-log.jsonl');
  if (!fs.existsSync(f)) return [];
  return fs.readFileSync(f, 'utf8').split('\n').filter((l) => l.trim()).map((l) => {
    try { return JSON.parse(l); } catch { return null; }
  }).filter(Boolean).reverse(); // newest first; run 1 is the latest
}

const localTime = (iso) => {
  const d = new Date(iso);
  if (Number.isNaN(d.getTime())) return String(iso || '?');
  const p = (n) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())} ${p(d.getHours())}:${p(d.getMinutes())}`;
};
const outcome = (r) => r.quota ? 'quota' : r.spawnError ? 'error' : r.status ? (r.status === 'SUCCESS' ? 'ok' : r.status.toLowerCase()) : r.role === 'ask-claude' ? (r.exit === 0 && r.error === false ? 'ok' : r.exit === 0 ? 'answered' : `exit ${r.exit}`) : `exit ${r.exit}`;
// Claude's usage counts cached input apart (cache_read_input_tokens,
// cache_creation_input_tokens); agy's input_tokens already includes it. Both
// are shown as total input so the two compare.
const tokens = (u) => {
  if (!u) return '';
  const input = (u.input_tokens ?? 0) + (u.cache_read_input_tokens ?? 0) + (u.cache_creation_input_tokens ?? 0);
  return `${input} in / ${u.output_tokens ?? '?'} out`;
};

// One run's list row as data, for the terminal list.
function runSummary(r, i) {
  return {
    n: i + 1, at: r.at, when: localTime(r.at), title: r.title || '', role: r.role || '?', model: r.model || '?',
    why: r.role === 'ask-claude' ? '' : r.role === 'reddit' ? 'reddit' : r.creative ? 'creative' : r.forced ? 'forced' : 'overflow',
    where: r.branch || (r.write ? 'write' : r.role === 'ask-claude' ? '' : 'read'),
    took: r.seconds != null ? `${r.seconds}s` : '', result: outcome(r), tokens: tokens(r.usage),
  };
}

// One run in full as data: the log line plus its result file.
function runDetails(run, n, root = ROOT) {
  const d = { ...runSummary(run, n - 1), gate: run.gate || '', forced: !!run.forced, branch: run.branch || '', resultPath: run.result || '', problem: '', brief: '', reply: '', refusals: [], error: '', stderr: '', reopen: [] };
  // A log line names its result file; only a *-result.json inside
  // .claude/handoffs/ is read, so a crafted line can't point `runs` at any
  // other file.
  const handoffs = path.resolve(root, '.claude', 'handoffs');
  const file = run.result ? path.resolve(root, run.result) : null;
  const inside = file && file.toLowerCase().startsWith(handoffs.toLowerCase() + path.sep) && /-result\.json$/i.test(file);
  let res = null;
  if (file && !inside) d.problem = `result path refused (not a -result.json in .claude/handoffs/): ${run.result}`;
  else if (file && fs.existsSync(file)) {
    try { res = JSON.parse(fs.readFileSync(file, 'utf8')); } catch { d.problem = `result file unreadable: ${run.result}`; }
  } else d.problem = `result file missing: ${run.result || '(none logged)'}`;
  if (res) {
    let brief = res.brief || res.question; // ask-claude keeps its question as `question`
    if (!brief && file) {
      const side = file.replace(/-result\.json$/, run.role === 'ask-claude' ? '-question.md' : '-brief.md');
      if (fs.existsSync(side)) brief = fs.readFileSync(side, 'utf8');
    }
    d.brief = String(brief || '').trim();
    d.reply = String(res.result ? (res.result.response ?? res.result.result ?? '') : (res.raw || '')).trim();
    d.refusals = d.reply.split('\n').filter((l) => /faetouched guard:/.test(l));
    d.error = res.spawnError || '';
    d.stderr = (res.stderr || '').trim().slice(0, 1500);
  }
  if (run.conversation) d.reopen.push(`agy --conversation ${run.conversation}`);
  if (run.session) d.reopen.push(`powershell -ExecutionPolicy Bypass -File tools\\claude.ps1 --resume ${run.session}`);
  return d;
}

function formatRunList(runs, limit = 20) {
  if (!runs.length) return 'no runs logged yet (.claude/agy-log.jsonl)';
  const shown = runs.slice(0, limit);
  const rows = shown.map((r, i) => {
    const s = runSummary(r, i);
    const title = s.title.length > 40 ? `${s.title.slice(0, 39)}…` : s.title;
    return [String(s.n), s.when, s.role, title, s.model, s.why, s.where, s.took, s.result, s.tokens];
  });
  const head = ['#', 'when', 'role', 'title', 'model', 'why', 'where', 'took', 'result', 'tokens'];
  const width = head.map((h, c) => Math.max(h.length, ...rows.map((row) => row[c].length)));
  const line = (cells) => cells.map((c, k) => c.padEnd(width[k])).join('  ').trimEnd();
  const more = runs.length > shown.length ? `\n(${runs.length - shown.length} older; --all lists every run)` : '';
  return [line(head), ...rows.map(line)].join('\n') + more + '\nshow one: node tools/agy.js runs <#>';
}

function formatRun(run, n, root = ROOT) {
  const d = runDetails(run, n, root);
  const out = [`run ${n}: ${d.title ? `"${d.title}", ` : ''}${d.role} on ${d.model}, ${d.when}, ${d.result}${d.took ? `, ${d.took.replace('s', ' s')}` : ''}${d.tokens ? `, ${d.tokens}` : ''}`];
  if (d.gate) out.push(`why: ${d.forced ? 'forced (' + d.gate + ')' : d.gate}`);
  if (d.branch) out.push(`branch: ${d.branch}`);
  if (d.problem) out.push(d.problem);
  else {
    out.push('', '--- brief', d.brief || '(not kept for this run)');
    out.push('', '--- reply', d.reply || '(no reply)');
    if (d.refusals.length) out.push('', `--- guard refusals quoted in the reply: ${d.refusals.length}`);
    if (d.error) out.push('', `--- error: ${d.error}`);
    if (d.stderr) out.push('', '--- stderr', d.stderr);
    out.push('', `full result: ${d.resultPath}`);
  }
  for (const r of d.reopen) out.push(`${r.startsWith('agy') ? 'reopen in agy' : 'reopen in Claude'}: ${r}`);
  return out.join('\n');
}

function runs(args) {
  const all = readRuns();
  const which = args._[0];
  if (which === undefined) { console.log(formatRunList(all, args.all ? Infinity : 20)); return 0; }
  const n = Number(which);
  if (!Number.isInteger(n) || n < 1 || n > all.length) { console.log(`no run ${which} (have 1 to ${all.length}; 1 is the latest)`); return 2; }
  console.log(formatRun(all[n - 1], n));
  return 0;
}

module.exports = { latestWeekly, readingFrom, rolePrompt, overflowGate, worktreeProblem, preamble, runArgs, parseArgs, briefTitle, runTree, readRuns, runSummary, runDetails, formatRunList, formatRun, redditQuestion, redditPreamble, redditMissingSections, quotaStop, quotaMessage, QUOTA_EXIT, creativePreamble, creativeMissingSections, creative, loadCfg, resolveLocalClaudeFile };

if (require.main === module) {
  const args = parseArgs(process.argv.slice(2));
  const cmd = args._.shift();
  const work = cmd === 'status' ? Promise.resolve().then(status) : cmd === 'run' ? run(args) : cmd === 'reddit' ? reddit(args) : cmd === 'creative' ? creative(args) : cmd === 'runs' ? Promise.resolve().then(() => runs(args)) : Promise.resolve((console.log('usage: node tools/agy.js status | run <role> <brief.md> [options] | reddit <question> [options] | creative <writer|critic|artist> <brief.md> [options] | runs [<#>] [--all]'), 2));
  work.then((code) => process.exit(code), (err) => { console.log(`error: ${err.message}`); process.exit(1); });
}
