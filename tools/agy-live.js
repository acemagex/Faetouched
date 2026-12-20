// The live side of delegated Antigravity runs (B-113): reading a run's transcript while the CLI
// writes it, and a feed of running runs for the session meter. A module, used by tools/agy.js
// (which writes the feed while it waits on a run) and tools/agy-watch.js (which follows a run in
// a terminal). Tests: node tools/test-agy-live.js
//
// Where the CLI writes (agy 1.5, read on 2026-12-04):
//   ~/.gemini/antigravity-cli/brain/<conversation>/.system_generated/logs/transcript.jsonl
// one JSON line per step. USER_INPUT is the prompt, PLANNER_RESPONSE one turn of the model (a
// summary of its thinking, its tool calls, and on the last turn its answer as `content`), GENERIC a
// tool's result, CHECKPOINT a point where the CLI cut its context down.
//
// The feed is <project>/.claude/agy-live.js (git-ignored), rewritten about every 2 seconds while
// a run goes. It is a script, not JSON: a page opened from disk cannot fetch a local file, but it
// can load a script. One statement on one line:
//   window.agyLive = { format: 1, written: <ISO>, runs: [ <run>, ... ] };
// runs: newest first, at most 5. A run:
//   key           unique per run (the hand-off id, such as 20261204T154510Z-critic-21384)
//   conversation  the CLI's conversation id, null until the transcript is found
//   title, role, model
//   started, beat ISO times; beat is this run's writer's last write. A running run whose beat is
//                 more than 30 seconds old has lost its writer
//   state         "running" or "ended"; ended (ISO or null); result (null, then SUCCESS, quota,
//                 "timed out", error, ...); seconds (the run's length once ended)
//   turns, toolResults, contextTokens, outputTokens
//   steps         the last 30 turns, oldest first: { n, at, thinking, calls: [text], says }
//                 says is null, or text the model wrote. On the last turn it is the run's answer:
//                 while the run goes it is the transcript's copy, which the CLI cuts short (the
//                 text then ends with a note saying so); once agy.js has the run's result it is
//                 the whole answer, up to 100,000 characters
// Everything in it is text a model wrote: a page shows it as text, never as HTML.
'use strict';
const fs = require('fs');
const os = require('os');
const path = require('path');

const FORMAT = 1;
const KEEP_TURNS = 30;
const KEEP_RUNS = 5;
const MAX_THINKING = 3000;
const MAX_SAYS = 100000;
const MAX_CALLS = 12;
const HEAD = 'window.agyLive = ';
const CUT_NOTE = '\n[... the CLI\'s transcript keeps only the start and the end of a long text; the whole answer is in the run\'s result file]';
// Built from its code: a backslash escape written through the edit tools has been lost before.
const BACKSLASH = String.fromCharCode(92);

function cliHome() { return path.join(os.homedir(), '.gemini', 'antigravity-cli'); }
function brainDir(home = cliHome()) { return path.join(home, 'brain'); }
function transcriptOf(brain, id) { return path.join(brain, id, '.system_generated', 'logs', 'transcript.jsonl'); }
function feedFileOf(root) { return path.join(root, '.claude', 'agy-live.js'); }

// Every run the CLI has a transcript for, newest first.
function listRuns(brain = brainDir()) {
  let ids;
  try { ids = fs.readdirSync(brain); } catch { return []; }
  const out = [];
  for (const id of ids) {
    const file = transcriptOf(brain, id);
    let stat;
    try { stat = fs.statSync(file); } catch { continue; }
    out.push({ id, file, mtime: stat.mtimeMs, size: stat.size });
  }
  return out.sort((a, b) => b.mtime - a.mtime);
}

const slashes = (s) => String(s).split(BACKSLASH).join('/');
function shorten(text, max, root) {
  let s = slashes(text);
  if (root) s = s.split(slashes(root) + '/').join('');
  s = s.split('\r').join('').split('\n').join(' ');
  return s.length > max ? s.slice(0, max) + ' ...' : s;
}
function cap(text, max) {
  return text.length > max ? `${text.slice(0, max)}\n[... cut at ${max} characters]` : text;
}

// A tool's arguments arrive as JSON text inside JSON text ("\"C:\\\\...\""): unwrap one level.
function plain(value) {
  if (typeof value !== 'string') return JSON.stringify(value);
  try { const v = JSON.parse(value); return typeof v === 'string' ? v : JSON.stringify(v); } catch { return value; }
}

// One tool call as a short line: "read_file suite/x/Y.java", or "grep Query=... Path=..." when
// there is more than one argument. Paths under root lose the root.
function callText(call, root) {
  const a = (call && call.args && typeof call.args === 'object') ? call.args : {};
  const keys = Object.keys(a);
  const parts = keys.map((k) => (keys.length > 1 ? `${k}=` : '') + shorten(plain(a[k]), 140, root));
  return [String((call && call.name) || '(tool)')].concat(parts).join(' ');
}

// Reads what a growing file gained since the last read, whole lines only. The tail is kept as
// bytes, so a character cut in two by a read is put back together by the next one.
class Tail {
  constructor(file) { this.file = file; this.offset = 0; this.rest = Buffer.alloc(0); this.bad = 0; }
  read() {
    let size;
    try { size = fs.statSync(this.file).size; } catch { return []; }
    if (size <= this.offset) return [];
    let buf = Buffer.alloc(size - this.offset);
    // The file can go between the size check and the open (a run's folder cleared away): that
    // read finds nothing, like a file that was never there, and the next one tries again.
    try {
      const fd = fs.openSync(this.file, 'r');
      try { buf = buf.subarray(0, fs.readSync(fd, buf, 0, buf.length, this.offset)); } finally { fs.closeSync(fd); }
    } catch { return []; }
    this.offset += buf.length;
    const all = Buffer.concat([this.rest, buf]);
    const cut = all.lastIndexOf(10);
    if (cut < 0) { this.rest = all; return []; }
    this.rest = all.subarray(cut + 1);
    const out = [];
    for (const line of all.subarray(0, cut).toString('utf8').split('\n')) {
      if (!line.trim()) continue;
      try { out.push(JSON.parse(line)); } catch { this.bad += 1; }
    }
    return out;
  }
}

function newState() {
  return { turns: 0, toolResults: 0, contextTokens: 0, outputTokens: 0, steps: [], answered: false, brief: null, started: null, model: null };
}

// Adds one transcript step to a run's state. Returns the turn for a PLANNER_RESPONSE, else null.
function fold(state, step, root) {
  if (!step || typeof step !== 'object') return null;
  if (step.type === 'USER_INPUT') {
    if (state.brief === null) { state.brief = String(step.content || ''); state.started = step.created_at || null; }
    return null;
  }
  if (step.type === 'GENERIC') { state.toolResults += 1; return null; }
  if (step.type !== 'PLANNER_RESPONSE') return null;
  state.turns += 1;
  if (step.model) state.model = String(step.model);
  state.outputTokens += Number(step.output_tokens) || 0;
  state.contextTokens = (Number(step.input_tokens) || 0) + (Number(step.cache_read_tokens) || 0);
  const calls = Array.isArray(step.tool_calls) ? step.tool_calls : [];
  const text = [step.content, step.response, step.text].find((t) => typeof t === 'string' && t.trim());
  const shown = calls.slice(0, MAX_CALLS).map((c) => callText(c, root));
  if (calls.length > MAX_CALLS) shown.push(`(+${calls.length - MAX_CALLS} more)`);
  const turn = {
    n: state.turns,
    at: step.created_at || null,
    thinking: cap(String(step.thinking || '').trim(), MAX_THINKING),
    calls: shown,
    says: text ? cap(text.trim(), MAX_SAYS) : null,
  };
  // The transcript keeps only the start and the end of a long text, with no mark where the
  // middle went (seen 2026-12-04: about 4,000 of an answer's 70,000 characters), and names the
  // field in truncated_fields. Say so in the text; agy.js puts the whole answer in at the end.
  if (turn.says && Array.isArray(step.truncated_fields) && step.truncated_fields.includes('content')) turn.says += CUT_NOTE;
  // A turn that says something and calls no tool is how a run's answer looked in the finished
  // runs read on 2026-12-04 (a -p run ends when the model stops calling tools).
  if (turn.says && !calls.length) state.answered = true;
  state.steps.push(turn);
  if (state.steps.length > KEEP_TURNS) state.steps.shift();
  return turn;
}

// A run's name, from its first step: the "# " heading of its brief. agy.js hands the CLI a copy
// of the brief by path (.claude/handoffs/<id>-brief.md), so the heading is read from that copy;
// a prompt that carries its own heading is read directly.
function titleOf(content) {
  const text = String(content || '');
  const own = /^# (.+)$/m.exec(text);
  if (own) return own[1].trim();
  const file = /[A-Za-z]:[^\s"]*-brief\.md/.exec(text);
  if (file) {
    try {
      const head = /^# (.+)$/m.exec(fs.readFileSync(file[0], 'utf8'));
      if (head) return head[1].trim();
    } catch { /* the copy is gone: fall through */ }
  }
  return shorten(text.split('<USER_REQUEST>').join(''), 100);
}

// The hand-off id and role inside a prompt that names its brief copy, or null.
function handoffOf(content) {
  const m = /([0-9]{8}T[0-9]{6}Z-([a-z-]+?)(-[0-9]+)?)-brief\.md/.exec(String(content || ''));
  return m ? { key: m[1], role: m[2] } : null;
}

// Text to look for in a transcript's first line when the prompt names no brief copy (the Reddit
// runs): the longest plain stretch near the start of the prompt. Only letters, digits, spaces
// and a few marks, because the CLI escapes other characters its own way. Null when too short
// to tell runs apart.
function safeNeedle(text) {
  const runs = String(text || '').slice(0, 300).match(/[A-Za-z0-9 ,.-]+/g) || [];
  const best = runs.sort((a, b) => b.length - a.length)[0] || '';
  return best.trim().length >= 12 ? best.trim() : null;
}

// The transcript of the run whose prompt holds `needle`, among those written since `sinceMs`.
function findTranscript(brain, needle, sinceMs) {
  if (!needle) return null;
  for (const r of listRuns(brain)) {
    if (r.mtime < sinceMs - 5000) break; // newest first: the rest are older still
    let head = '';
    try {
      const fd = fs.openSync(r.file, 'r');
      try {
        const b = Buffer.alloc(Math.min(r.size, 262144));
        head = b.subarray(0, fs.readSync(fd, b, 0, b.length, 0)).toString('utf8');
      } finally { fs.closeSync(fd); }
    } catch { continue; }
    if (head.split('\n')[0].includes(needle)) return r;
  }
  return null;
}

function parseFeed(text) {
  const t = String(text || '').trim();
  if (!t.startsWith(HEAD) || !t.endsWith(';')) return null;
  try {
    const o = JSON.parse(t.slice(HEAD.length, -1));
    return o && o.format === FORMAT && Array.isArray(o.runs) ? o : null;
  } catch { return null; }
}

// "<" is written as an escape, so the text stays harmless if a page ever inlines the file.
function feedText(feed) {
  return HEAD + JSON.stringify(feed).split('<').join(`${BACKSLASH}u003c`) + ';\n';
}

// Writes one run into the feed, keeping the other runs already there (each run has its own
// writer). Written to a side file and renamed over the feed, so a page never loads half a file;
// if the rename is refused (the file is open elsewhere) the feed is written in place, and the
// side file is reused by the next write.
// Known limit: read, change, write is not locked. Two runs writing in the same instant can drop
// each other's entry; a running run puts its own back 2 seconds later, but a run's last write
// (its end) can be lost, and the feed then shows it as running with a beat that never moves,
// which a reader already treats as "lost its writer". Only the display is affected.
function writeFeed(feedFile, run, now = new Date()) {
  let others = [];
  try {
    const old = parseFeed(fs.readFileSync(feedFile, 'utf8'));
    if (old) others = old.runs.filter((r) => r && typeof r === 'object' && r.key !== run.key);
  } catch { /* no feed yet */ }
  const byStart = (a, b) => String(b.started).localeCompare(String(a.started));
  let runs = [run].concat(others).sort(byStart).slice(0, KEEP_RUNS);
  if (!runs.includes(run)) runs = runs.slice(0, KEEP_RUNS - 1).concat([run]);
  const text = feedText({ format: FORMAT, written: now.toISOString(), runs });
  fs.mkdirSync(path.dirname(feedFile), { recursive: true });
  const side = `${feedFile}.${process.pid}.tmp`;
  try { fs.writeFileSync(side, text); fs.renameSync(side, feedFile); } catch { fs.writeFileSync(feedFile, text); }
  return text;
}

function runEntry(o, state, extra) {
  return Object.assign({
    key: o.key,
    conversation: o.conversation || null,
    title: o.title || '',
    role: o.role || '',
    model: o.model || state.model || '',
    started: new Date(o.startedMs).toISOString(),
    beat: new Date().toISOString(),
    state: 'running',
    ended: null,
    result: null,
    seconds: null,
    turns: state.turns,
    toolResults: state.toolResults,
    contextTokens: state.contextTokens,
    outputTokens: state.outputTokens,
    steps: state.steps,
  }, extra || {});
}

// Starts the feed for one run: finds its transcript once the CLI has made it, then every
// intervalMs reads what is new and rewrites the feed. Returns { stop(result, seconds) }, which
// writes the run's end. Nothing here may break a run: every failure is swallowed.
//   opts: feedFile, root (paths in tool calls lose it), key, title, role, model, needle,
//         startedMs, brain, intervalMs
function startFeed(opts) {
  try {
    const o = Object.assign({ startedMs: Date.now(), intervalMs: 2000, brain: brainDir(), conversation: null }, opts);
    const state = newState();
    let tail = null;
    const tick = (extra) => {
      try {
        if (!tail) {
          const found = findTranscript(o.brain, o.needle, o.startedMs);
          if (found) { tail = new Tail(found.file); o.conversation = found.id; }
        }
        if (tail) for (const step of tail.read()) fold(state, step, o.root);
        writeFeed(o.feedFile, runEntry(o, state, extra));
      } catch { /* the feed never breaks a run */ }
    };
    tick();
    const timer = setInterval(tick, o.intervalMs);
    return {
      stop(result, seconds, answer) {
        clearInterval(timer);
        const end = { state: 'ended', ended: new Date().toISOString(), result: result || 'error', seconds: seconds == null ? null : seconds };
        tick(end);
        // The whole answer, which only the caller holds (the transcript's copy is cut short),
        // replaces the answer turn's text. Written as a second write, so the end is on record
        // even if this one fails.
        try {
          const last = state.steps[state.steps.length - 1];
          if (typeof answer === 'string' && answer.trim() && state.answered && last && last.says) {
            last.says = cap(answer.trim(), MAX_SAYS);
            tick(end);
          }
        } catch { /* the feed never breaks a run */ }
      },
    };
  } catch { return { stop() {} }; }
}

// The one word the feed gives for how a run ended, from what agy.js knows at the end.
function resultWord(res, out, quota) {
  if (quota) return 'quota';
  if (res && res.error && res.error.code === 'ETIMEDOUT') return 'timed out';
  if (out && out.status) return String(out.status);
  return 'error';
}

module.exports = {
  FORMAT, KEEP_TURNS, KEEP_RUNS, MAX_THINKING, MAX_SAYS, MAX_CALLS,
  cliHome, brainDir, transcriptOf, feedFileOf, listRuns, shorten, callText, Tail, newState, fold, titleOf,
  handoffOf, safeNeedle, findTranscript, parseFeed, feedText, writeFeed, runEntry, startFeed, resultWord,
};
