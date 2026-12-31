#!/usr/bin/env node
// histogram.js: the session history chart behind /timeline (B-084; /histogram until B-088). Every Claude Code session in
// every folder of ~/.claude/projects becomes one block on a day-by-day stacked chart; hovering a block
// shows one line: when it started, how long it ran, its folder and a one-line summary. The page's main
// view is a timeline (B-087): one zoomable time axis with each session's active spans as bars; a dated
// journal and the block chart are its other views.
//
// Summaries are written by Haiku and cached, so each session is summarised once; a session that went
// on for more than an hour after its summary is queued again. A session still running waits, unless it
// started on an earlier day and has no summary yet (then it gets one now, and a fresh one later).
//
// Each local day also gets a summary of one or two sentences (B-085), written from that day's session
// summaries once the day is over and every session of it has one; it is queued again when the day's
// sessions or their summaries change (a fingerprint of both is kept with it).
//
// Since B-093 this tool writes the summaries itself ("auto"): it batches what is missing, hands each
// batch to Haiku through the Claude Code CLI bundled with the desktop app (headless, no tools, no
// transcript saved, so the calls never become sessions on the chart), and merges the answers. A
// SessionStart hook in .claude/settings.json runs "auto --background" on every session start: at most
// once an hour, one run at a time (auto.lock), and never while the weekly or 5-hour meter is at the
// overflow line in .claude/agy-routes.json (95%). A run that began counts for the hour, so one that fails is not tried
// again at every session start. It reads every transcript, so it also stays away while a turn holds the whole PC or the
// author plays. The /timeline command runs "auto" in the foreground.
// "pending" and "add" remain for doing it by hand.
//
// Usage:
//   node tools/histogram.js auto [--if-due] [--force]
//                                                 summarise what is missing (up to 3 rounds); --if-due
//                                                 skips when a run finished in the last hour, --force
//                                                 ignores the meters
//   node tools/histogram.js auto --background     the hook's form: start "auto --if-due" detached (output
//                                                 to auto.log) when one is due, print nothing
//   node tools/histogram.js build                 parse the transcripts, write sessions.json and index.html
//   node tools/histogram.js pending [--size 30] [--day-size 10]
//                                                 write batches of sessions with no current summary to
//                                                 pending/batch-NN.md, and of days to pending/days-NN.md
//                                                 (and manifest.json); print them
//   node tools/histogram.js add                   merge every out file the scouts wrote into summaries.json
//                                                 and days.json, then remove the merged batch files
//   node tools/histogram.js serve [--port 5179]   serve the page, rebuilt from the transcripts on each load
//   node tools/histogram.js status
// Options: --root <projects dir> (default ~/.claude/projects), --out <dir> (default
// reference/sessions/histogram/ in the main checkout: git-ignored, since summaries and first asks
// hold the author's words).
//
// A scout's output line: {"id":"<session id>","summary":"<one line, 8-160 characters>"}, or for a day
// {"id":"<YYYY-MM-DD>","summary":"<one line, 20-320 characters>"}
'use strict';
const crypto = require('crypto');
const fs = require('fs');
const os = require('os');
const path = require('path');
const http = require('http');
const { execFileSync, spawn, spawnSync } = require('child_process');
const sd = require('./session-digest');

// Folder groups, in the chart's fixed colour order (slots 1-5 of the dataviz reference palette).
const GROUPS = ['Faetouched', 'claude-mods', 'Reserve runs', 'Blockbench bench', 'Other'];
function groupOf(dir) {
  if (/PrismLauncher-instances-Faetouched/.test(dir)) return 'Faetouched';
  if (/^D--(Modding|Programming)-claude-mods/.test(dir)) return 'claude-mods';
  if (/^D--Modding-reserve-runner/.test(dir)) return 'Reserve runs';
  if (/blockbench-bench-runs/.test(dir)) return 'Blockbench bench';
  return 'Other';
}
function folderOf(dir) {
  const p = sd.projectOf(dir);
  return p === dir ? dir.replace(/^C--Users-[^-]+-/, '') : p;
}

const RESUMMARISE_AFTER = 3600e3; // a session that went on this long past its summary is queued again
const LIVE_WINDOW = 15 * 60e3;    // a session active this recently is probably still running: wait
const SUMMARY_MIN = 8, SUMMARY_MAX = 160;
const DAY_MIN = 20, DAY_MAX = 320;
const SPAN_GAP = 30 * 60e3;       // a pause longer than this ends an active span (timeline)
const WEEKDAYS_LONG = ['Sunday', 'Monday', 'Tuesday', 'Wednesday', 'Thursday', 'Friday', 'Saturday'];
const MONTHS_LONG = ['January', 'February', 'March', 'April', 'May', 'June', 'July', 'August', 'September', 'October', 'November', 'December'];
const pad2 = n => String(n).padStart(2, '0');

const oneLine = (t, max) => {
  // Pastes arrive already cut by session-digest's cutPastes ("[paste, N characters] ...").
  const s = String(t || '').replace(/\s+/g, ' ').trim();
  return s.length <= max ? s : s.slice(0, max - 1).trimEnd() + '…';
};

function mainCheckout() {
  try {
    // Hidden: the background run has no console, so Windows would open a window for git, over a game too.
    const common = execFileSync('git', ['rev-parse', '--path-format=absolute', '--git-common-dir'], { cwd: __dirname, encoding: 'utf8', stdio: ['ignore', 'pipe', 'ignore'], windowsHide: true }).trim();
    return path.dirname(common);
  } catch { return path.join(__dirname, '..'); }
}

function readJson(file, fallback) {
  try { return JSON.parse(fs.readFileSync(file, 'utf8')); } catch { return fallback; }
}
function writeJson(file, value) {
  fs.mkdirSync(path.dirname(file), { recursive: true });
  fs.writeFileSync(file, JSON.stringify(value, null, 1) + '\n');
}

function readHead(file) {
  const fd = fs.openSync(file, 'r');
  try {
    const buf = Buffer.alloc(65536);
    const n = fs.readSync(fd, buf, 0, buf.length, 0);
    return buf.toString('utf8', 0, n);
  } finally { fs.closeSync(fd); }
}

// Every session in every folder, oldest first so a fork's copied history is skipped in the fork
// (the same order and tie-breaks as session-digest.js run()). Subagent transcripts live in
// <session>/subagents/ and are not read: only top-level .jsonl files are sessions.
function collect(root) {
  const files = [];
  for (const d of fs.readdirSync(root)) {
    const dir = path.join(root, d);
    let st; try { st = fs.statSync(dir); } catch { continue; }
    if (!st.isDirectory()) continue;
    for (const f of fs.readdirSync(dir).filter(f => f.endsWith('.jsonl'))) {
      const full = path.join(dir, f);
      const head = readHead(full).match(/"timestamp":"([^"]+)"/);
      files.push({ full, f, d, first: head ? head[1] : '9999', born: fs.statSync(full).birthtimeMs });
    }
  }
  files.sort((x, y) => (x.first < y.first ? -1 : x.first > y.first ? 1 : x.born - y.born || (x.f < y.f ? -1 : x.f > y.f ? 1 : 0)));
  const seen = new Set();
  const sessions = [];
  for (const { full, f, d } of files) {
    const times = [];
    const s = sd.parseSession(sd.fileLines(full), f.replace(/\.jsonl$/, ''), sd.projectOf(d), { seen, times });
    if (!s.start) continue; // no conversation of its own
    // The author's first three messages; slash commands (/model, /handoff) only when there is nothing else.
    const said = s.entries.filter(e => e.kind === 'author');
    const words = said.filter(e => !/^\//.test(e.text.trim()));
    const asks = (words.length ? words : said).slice(0, 3).map(e => oneLine(e.text, 300));
    const brief = s.entries.find(e => e.kind === 'brief');
    const lastRecap = s.recaps[s.recaps.length - 1];
    const closings = s.entries.filter(e => e.kind === 'closing');
    const lastClosing = closings[closings.length - 1];
    sessions.push({
      id: s.id, dir: d, folder: folderOf(d), group: groupOf(d), title: s.title, start: s.start, end: s.end,
      authorMessages: s.authorMessages, commits: s.commits.length, branches: [...s.branches].join(' '),
      asks, brief: brief ? oneLine(brief.text, 400) : '',
      ended: lastRecap ? oneLine(lastRecap.text, 300) : lastClosing ? oneLine(lastClosing.text, 300) : '',
      spans: activeSpans(times),
    });
  }
  return sessions;
}

// The stretches a session was active: its records' times, split wherever a gap is longer than
// SPAN_GAP. A session resumed days later becomes several spans, not one bar across the days.
// Each span is [start ms, end ms].
function activeSpans(times) {
  const ms = times.map(t => Date.parse(t)).filter(n => !Number.isNaN(n)).sort((x, y) => x - y);
  const spans = [];
  for (const t of ms) {
    const last = spans[spans.length - 1];
    if (last && t - last[1] <= SPAN_GAP) last[1] = t;
    else spans.push([t, t]);
  }
  return spans;
}

// A session still running (active in the last LIVE_WINDOW) waits for its summary, unless it started
// on an earlier day and has none: its day can't be summarised without one, and a session resumed
// across days may never be quiet when a run comes. It is summarised again once quiet, if it went on.
function needsSummary(s, cache, now) {
  const live = now - Date.parse(s.end) < LIVE_WINDOW;
  const c = cache[s.id];
  if (!c) return !live || localDay(s.start) < localDay(new Date(now).toISOString());
  if (live) return false;
  return Date.parse(s.end) - Date.parse(c.upTo) > RESUMMARISE_AFTER;
}

// Days are local calendar days, as the page draws them (the page runs on the same machine).
function localDay(iso) {
  const d = new Date(iso);
  return d.getFullYear() + '-' + pad2(d.getMonth() + 1) + '-' + pad2(d.getDate());
}
function byLocalDay(sessions) {
  const m = new Map();
  for (const s of sessions) {
    const k = localDay(s.start);
    if (!m.has(k)) m.set(k, []);
    m.get(k).push(s);
  }
  for (const list of m.values()) list.sort((x, y) => Date.parse(x.start) - Date.parse(y.start) || (x.id < y.id ? -1 : 1));
  return new Map([...m].sort((x, y) => (x[0] < y[0] ? -1 : 1)));
}
// A day's fingerprint: its sessions and their summaries. A changed fingerprint queues the day again.
function daySig(list, cache) {
  const text = list.map(s => s.id + ' ' + (cache[s.id] ? cache[s.id].summary : '')).join('\n');
  return crypto.createHash('sha1').update(text).digest('hex').slice(0, 12);
}
// A day is summarised once it is over (an earlier local day than now's) and every session in it has a
// current summary. A session of that day still running doesn't hold it up: when that session's summary
// changes later, the fingerprint changes and the day is summarised again.
function dayNeedsSummary(key, list, cache, dayCache, now) {
  if (key >= localDay(new Date(now).toISOString())) return false;
  const ready = list.every(s => cache[s.id] && !needsSummary(s, cache, now));
  if (!ready) return false;
  const c = dayCache[key];
  return !c || c.sig !== daySig(list, cache);
}

function fmtLen(ms) {
  const m = Math.round(ms / 60e3);
  if (m < 1) return 'under a minute';
  if (m < 60) return m + ' min';
  return Math.floor(m / 60) + 'h' + String(m % 60).padStart(2, '0');
}

function batchText(n, list) {
  const out = ['# Session batch ' + n, '', list.length + ' sessions. One summary line per session, keyed by the id after "## ".', ''];
  for (const s of list) {
    out.push('## ' + s.id);
    out.push('folder: ' + s.folder + ' | started: ' + s.start.slice(0, 16).replace('T', ' ') + ' UTC | ran: ' +
      fmtLen(Date.parse(s.end) - Date.parse(s.start)) + ' | author messages: ' + s.authorMessages + ' | commits: ' + s.commits);
    if (s.title) out.push('title: ' + s.title);
    if (s.asks.length) s.asks.forEach((a, i) => out.push('ask ' + (i + 1) + ': ' + a));
    else if (s.brief) out.push('brief (no author messages; started by another session or a scheduled run): ' + s.brief);
    if (s.ended) out.push('ended with: ' + s.ended);
    out.push('');
  }
  return out.join('\n');
}

function dayBatchText(n, entries, cache) {
  const out = ['# Day batch ' + n, '', entries.length + ' days. One summary per day, keyed by the date after "## ". Times are local.', ''];
  for (const [key, list] of entries) {
    const d = new Date(key + 'T00:00:00');
    out.push('## ' + key);
    out.push(WEEKDAYS_LONG[d.getDay()] + ' ' + d.getDate() + ' ' + MONTHS_LONG[d.getMonth()] + ' ' + d.getFullYear() + ', ' +
      list.length + (list.length === 1 ? ' session:' : ' sessions:'));
    for (const s of list) {
      const t = new Date(s.start);
      out.push('- ' + pad2(t.getHours()) + ':' + pad2(t.getMinutes()) + ' | ' + fmtLen(Date.parse(s.end) - Date.parse(s.start)) +
        ' | ' + s.folder + ' | ' + cache[s.id].summary);
    }
    out.push('');
  }
  return out.join('\n');
}

// The pending folder is this tool's own: it removes only files its manifest lists.
function clearPending(out) {
  const pend = path.join(out, 'pending');
  const man = readJson(path.join(pend, 'manifest.json'), null);
  if (!man) return;
  for (const b of man.batches || []) {
    for (const f of [b.file, b.out]) { try { fs.unlinkSync(path.join(pend, f)); } catch {} }
  }
  try { fs.unlinkSync(path.join(pend, 'manifest.json')); } catch {}
}

function pending(a, log = console.log) {
  const sessions = collect(a.root);
  const cache = readJson(path.join(a.out, 'summaries.json'), {});
  const now = a.now || Date.now();
  const todo = sessions.filter(s => needsSummary(s, cache, now));
  const dayCache = readJson(path.join(a.out, 'days.json'), {});
  const days = byLocalDay(sessions);
  const dayTodo = [...days].filter(([k, list]) => dayNeedsSummary(k, list, cache, dayCache, now));
  clearPending(a.out);
  const pend = path.join(a.out, 'pending');
  const batches = [];
  for (let i = 0; i < todo.length; i += a.size) {
    const n = String(batches.length + 1).padStart(2, '0');
    const list = todo.slice(i, i + a.size);
    const b = { file: 'batch-' + n + '.md', out: 'out-' + n + '.jsonl', ids: {} };
    for (const s of list) b.ids[s.id] = s.end;
    fs.mkdirSync(pend, { recursive: true });
    fs.writeFileSync(path.join(pend, b.file), batchText(n, list));
    batches.push(b);
  }
  for (let i = 0, k = 1; i < dayTodo.length; i += a.daySize, k++) {
    const n = String(k).padStart(2, '0');
    const entries = dayTodo.slice(i, i + a.daySize);
    const b = { kind: 'day', file: 'days-' + n + '.md', out: 'days-out-' + n + '.jsonl', ids: {} };
    for (const [key, list] of entries) b.ids[key] = daySig(list, cache);
    fs.mkdirSync(pend, { recursive: true });
    fs.writeFileSync(path.join(pend, b.file), dayBatchText(n, entries, cache));
    batches.push(b);
  }
  if (batches.length) writeJson(path.join(pend, 'manifest.json'), { at: new Date(now).toISOString(), batches });
  log('histogram: ' + todo.length + ' of ' + sessions.length + ' sessions and ' + dayTodo.length + ' of ' + days.size + ' days need a summary' +
    (batches.length ? ', in ' + batches.length + ' batches:' : '.'));
  for (const b of batches) log('  ' + path.join(pend, b.file) + ' -> ' + path.join(pend, b.out) + ' (' + Object.keys(b.ids).length + (b.kind === 'day' ? ' days' : '') + ')');
  return { todo: todo.length, days: dayTodo.length, batches };
}

function checkText(v, min, max) {
  if (typeof v !== 'string') return 'not a string';
  const t = v.trim();
  if (/[\r\n]/.test(t)) return 'more than one line';
  if (t.length < min || t.length > max) return 'length ' + t.length + ' (allowed ' + min + '-' + max + ')';
  return null;
}
const checkSummary = v => checkText(v, SUMMARY_MIN, SUMMARY_MAX);
const checkDaySummary = v => checkText(v, DAY_MIN, DAY_MAX);

function add(a, log = console.log) {
  const pend = path.join(a.out, 'pending');
  const man = readJson(path.join(pend, 'manifest.json'), null);
  if (!man) throw new Error('no pending batches: run "node tools/histogram.js pending" first');
  const cachePath = path.join(a.out, 'summaries.json');
  const cache = readJson(cachePath, {});
  const dayPath = path.join(a.out, 'days.json');
  const dayCache = readJson(dayPath, {});
  let added = 0, addedDays = 0;
  const problems = [];
  const left = [];
  for (const b of man.batches) {
    const isDay = b.kind === 'day';
    const check = isDay ? checkDaySummary : checkSummary;
    const outFile = path.join(pend, b.out);
    if (!fs.existsSync(outFile)) { problems.push(b.out + ': missing (batch not done)'); left.push(b); continue; }
    const got = new Set();
    const BOM = String.fromCharCode(0xFEFF);
    let text = fs.readFileSync(outFile, 'utf8');
    if (text.startsWith(BOM)) text = text.slice(1);
    const lines = text.split('\n');
    lines.forEach((line, i) => {
      if (!line.trim()) return;
      let o; try { o = JSON.parse(line); } catch { problems.push(b.out + ':' + (i + 1) + ': not JSON'); return; }
      if (!o || !Object.prototype.hasOwnProperty.call(b.ids, o.id)) { problems.push(b.out + ':' + (i + 1) + ': id not in this batch: ' + (o && o.id)); return; }
      const bad = check(o.summary);
      if (bad) { problems.push(b.out + ':' + (i + 1) + ': ' + bad); return; }
      const at = new Date().toISOString();
      if (isDay) { dayCache[o.id] = { summary: o.summary.trim(), sig: b.ids[o.id], at }; addedDays++; }
      else { cache[o.id] = { summary: o.summary.trim(), upTo: b.ids[o.id], at }; added++; }
      got.add(o.id);
    });
    const missing = Object.keys(b.ids).filter(id => !got.has(id));
    if (missing.length) problems.push(b.out + ': no summary for ' + missing.length + ' of ' + Object.keys(b.ids).length + ' (' + missing.map(x => (isDay ? x : x.slice(0, 8))).join(' ') + ')');
    if (missing.length) { left.push(b); continue; }
    for (const f of [b.file, b.out]) { try { fs.unlinkSync(path.join(pend, f)); } catch {} }
  }
  writeJson(cachePath, cache);
  if (addedDays) writeJson(dayPath, dayCache);
  if (left.length) writeJson(path.join(pend, 'manifest.json'), { at: man.at, batches: left });
  else { try { fs.unlinkSync(path.join(pend, 'manifest.json')); } catch {} }
  log('histogram: ' + added + ' session and ' + addedDays + ' day summaries added; ' + Object.keys(cache).length + ' sessions and ' +
    Object.keys(dayCache).length + ' days cached' + (left.length ? '; ' + left.length + ' batches incomplete: run "pending" again to batch what is still missing' : ''));
  for (const p of problems) log('  ' + p);
  return { added, addedDays, problems, left: left.length };
}

// The page's data: every session with its summary (or none yet), and each day's summary.
function pageData(sessions, cache, builtAt, dayCache = {}) {
  const days = {};
  for (const [k, v] of Object.entries(dayCache)) days[k] = v.summary;
  return {
    builtAt, groups: GROUPS, days,
    sessions: sessions.map(s => ({
      id: s.id, folder: s.folder, group: GROUPS.indexOf(s.group), title: s.title, start: s.start, end: s.end,
      authorMessages: s.authorMessages, commits: s.commits, asks: s.asks, brief: s.brief, ended: s.ended, spans: s.spans || [],
      summary: cache[s.id] ? cache[s.id].summary : '',
    })),
  };
}

function renderPage(data) {
  const tpl = fs.readFileSync(path.join(__dirname, 'histogram-page.html'), 'utf8');
  // Embedded in a <script>: every "<" becomes the JSON escape u003c, so neither "</script>" nor
  // "<!--" in session text can end or derail the script (JSON.parse reads it back as "<").
  const json = JSON.stringify(data).split('<').join(String.fromCharCode(92) + 'u003c');
  const parts = tpl.split('/*HISTOGRAM_DATA*/null');
  if (parts.length !== 2) throw new Error('histogram-page.html must hold the data placeholder exactly once');
  return parts[0] + json + parts[1];
}

function build(a, log = console.log) {
  const t0 = Date.now();
  const sessions = collect(a.root);
  writeJson(path.join(a.out, 'sessions.json'), sessions);
  const cache = readJson(path.join(a.out, 'summaries.json'), {});
  const dayCache = readJson(path.join(a.out, 'days.json'), {});
  const html = renderPage(pageData(sessions, cache, new Date().toISOString(), dayCache));
  fs.writeFileSync(path.join(a.out, 'index.html'), html);
  const summed = sessions.filter(s => cache[s.id]).length;
  log('histogram: ' + sessions.length + ' sessions, ' + summed + ' with a summary, ' + Object.keys(dayCache).length + ' day summaries; wrote ' +
    path.join(a.out, 'index.html') + ' in ' + (Date.now() - t0) + ' ms');
  return { sessions: sessions.length, summed, html };
}

function serve(a, log = console.log) {
  let last = null;
  const server = http.createServer((req, res) => {
    if (req.url !== '/' && !req.url.startsWith('/?')) { res.writeHead(404); res.end('not found'); return; }
    try {
      // Rebuilt on each load, at most every 20 s (a full parse takes a few seconds), and at once
      // when the summaries changed.
      let sumTime = 0;
      for (const f of ['summaries.json', 'days.json']) { try { sumTime += fs.statSync(path.join(a.out, f)).mtimeMs; } catch {} }
      if (!last || Date.now() - last.at > 20e3 || sumTime !== last.sumTime) last = { at: Date.now(), sumTime, html: build(a, () => {}).html };
      res.writeHead(200, { 'Content-Type': 'text/html; charset=utf-8', 'Cache-Control': 'no-store' });
      res.end(last.html);
    } catch (e) {
      res.writeHead(500, { 'Content-Type': 'text/plain; charset=utf-8' });
      res.end('histogram: ' + e.message);
    }
  });
  server.listen(a.port, '127.0.0.1', () => log('histogram: serving http://localhost:' + a.port));
  return server;
}

function status(a, log = console.log) {
  const sessions = readJson(path.join(a.out, 'sessions.json'), []);
  const cache = readJson(path.join(a.out, 'summaries.json'), {});
  const dayCache = readJson(path.join(a.out, 'days.json'), {});
  const man = readJson(path.join(a.out, 'pending', 'manifest.json'), null);
  const last = readJson(path.join(a.out, 'auto.json'), null);
  log('histogram: ' + sessions.length + ' sessions at the last build, ' + Object.keys(cache).length + ' session and ' +
    Object.keys(dayCache).length + ' day summaries cached, ' +
    (man ? man.batches.length + ' batches pending (' + man.at + ')' : 'no batches pending') +
    (last ? '; last automatic run ' + last.lastRun + ': ' + last.sessions + ' sessions, ' + last.days + ' days, ' + (last.problems || []).length + ' problems' : '; no automatic run yet'));
}

// ---- Automatic summaries (B-093) ----

const AUTO_EVERY = 60 * 60e3;       // --if-due: at most one run an hour
const AUTO_LOCK_STALE = 30 * 60e3;  // a lock older than this belongs to a run that died
const AUTO_ROUNDS = 3;              // a round summarises sessions, the next the days they completed
const CALL_TIMEOUT = 5 * 60e3;

const SESSION_PROMPT = [
  'Summarise Claude Code sessions, one line each. The batch is on stdin: each session starts at a "## <id>" heading, followed by its folder, start, length, title, the author\'s first asks (or the brief that started it) and what it ended with.',
  'For every session write one summary: what it set out to do and where it got to, 50 to 140 characters, plain words, no markdown, no double quotes, starting with a past-tense verb (for example: Built the gas vent\'s tank view; fixed two bugs from the author\'s test). Use only what the batch says; for a session with no words of its own, say what started it (Scheduled reserve run: ...; Headless test: ...).',
  'Reply with JSON lines only, one per session, each {"id":"<the full id from its heading>","summary":"<summary>"}: no code fence, no other text. Every id in the batch needs exactly one line.',
].join('\n');
const DAY_PROMPT = [
  'Summarise days of Claude Code work, one or two sentences each. The batch is on stdin: each day starts at a "## <YYYY-MM-DD>" heading, followed by its date and one line per session that day: local start time, length, folder and the session\'s own summary.',
  'For every day write one summary of the day\'s broad strokes: the main threads of work and what came of them, the biggest first, 80 to 300 characters, plain words, no markdown, no double quotes, past tense (for example: Built and merged the session history chart, then filled its summaries; a reserve run checked jar facts.). Group small sessions (tests, quick questions, scheduled runs) rather than listing each. Use only what the batch says.',
  'Reply with JSON lines only, one per day, each {"id":"<the date from its heading>","summary":"<summary>"}: no code fence, no other text. Every date in the batch needs exactly one line.',
].join('\n');

// The CLI that ships with the desktop app, newest version first. The Store build keeps it under
// %LOCALAPPDATA%\Claude-Data\<profile>\claude-code\<version>\<hash>\ (as tools/claude.ps1 searches).
function findClaude() {
  if (process.env.FAETOUCHED_CLAUDE_EXE) return process.env.FAETOUCHED_CLAUDE_EXE;
  const roots = [];
  if (process.env.APPDATA) roots.push(path.join(process.env.APPDATA, 'Claude', 'claude-code'));
  const data = process.env.LOCALAPPDATA ? path.join(process.env.LOCALAPPDATA, 'Claude-Data') : null;
  if (data && fs.existsSync(data)) for (const d of fs.readdirSync(data)) roots.push(path.join(data, d, 'claude-code'));
  let best = null, bestVersion = '';
  for (const r of roots) {
    let versions; try { versions = fs.readdirSync(r); } catch { continue; }
    for (const v of versions) {
      let subs; try { subs = fs.readdirSync(path.join(r, v)); } catch { continue; }
      for (const s of subs) {
        const exe = path.join(r, v, s, 'claude.exe');
        if (fs.existsSync(exe) && (!best || v.localeCompare(bestVersion, undefined, { numeric: true }) > 0)) { best = exe; bestVersion = v; }
      }
    }
  }
  return best;
}

// One headless Haiku call: the batch on stdin, no tools, no MCP servers, no transcript saved, run from
// the temp folder (so no project's hooks or CLAUDE.md apply), without the host session's own variables
// (as tools/ask-claude.js drops them) and with the loop guard set. Returns { text, cost } or { error }.
function askClaude(prompt, input) {
  const exe = findClaude();
  if (!exe) return { error: 'the Claude Code CLI was not found (is the desktop app installed?)' };
  const env = Object.fromEntries(Object.entries(process.env).filter(([k]) => !/^(CLAUDECODE|CLAUDE_CODE_|CLAUDE_AGENT_SDK_|CLAUDE_PID$|CLAUDE_EFFORT$|CLAUDE_PREVIEW_|ANTHROPIC_BASE_URL$)/.test(k)));
  env.FAETOUCHED_HISTOGRAM_AUTO = '1';
  const res = spawnSync(exe, ['-p', prompt, '--model', 'haiku', '--tools', '', '--no-session-persistence', '--strict-mcp-config', '--output-format', 'json'],
    { cwd: os.tmpdir(), env, input, encoding: 'utf8', timeout: CALL_TIMEOUT, windowsHide: true, maxBuffer: 16 * 1024 * 1024 });
  if (res.error) return { error: res.error.message };
  let o; try { o = JSON.parse(res.stdout); } catch { return { error: 'exit ' + res.status + ', no JSON: ' + oneLine(res.stderr || res.stdout, 200) }; }
  if (o.is_error || typeof o.result !== 'string') return { error: 'the call failed: ' + oneLine(o.result || o.subtype || '', 200) };
  return { text: o.result, cost: o.total_cost_usd || 0 };
}

// The JSON lines of a model's answer, with any code fence or stray prose dropped (add() checks the rest).
function jsonLines(text) {
  return String(text || '').split(/\r?\n/).map(l => l.trim()).filter(l => l.startsWith('{') && l.endsWith('}'));
}

// The meters, read by tools/agy.js (readingFrom), against the overflow line in .claude/agy-routes.json.
// sources ({ log, store }) names other files to read, for the tests.
function meterGate(now, sources) {
  try {
    const root = mainCheckout();
    const { readingFrom, overflowGate } = require('./agy.js');
    const cfg = JSON.parse(fs.readFileSync(path.join(root, '.claude', 'agy-routes.json'), 'utf8'));
    // A reading of any age counts (unlike agy.js, where a stale reading means "not overflowing"):
    // readings come only with a session's turns, so the first session after a break would otherwise
    // run at 97%. A window whose reset time has passed is cleared by overflowGate itself.
    const keepOld = { overflow: Object.assign({}, cfg.overflow, { maxReadingAgeMinutes: Infinity }) };
    return overflowGate(readingFrom(root, sources), keepOld, new Date(now));
  } catch (e) { return { on: false, why: 'meters unread (' + e.message + ')' }; }
}

const lockPath = out => path.join(out, 'auto.lock');
function lockHeld(out, now) {
  const held = readJson(lockPath(out), null);
  return !!(held && now - Date.parse(held.at) < AUTO_LOCK_STALE);
}
function takeLock(out, now) {
  fs.mkdirSync(out, { recursive: true });
  for (let i = 0; i < 2; i++) {
    try {
      const fd = fs.openSync(lockPath(out), 'wx');
      fs.writeSync(fd, JSON.stringify({ pid: process.pid, at: new Date(now).toISOString() }));
      fs.closeSync(fd);
      return true;
    } catch (e) {
      if (e.code !== 'EEXIST' || lockHeld(out, now)) return false;
      try { fs.unlinkSync(lockPath(out)); } catch {} // a dead run's lock
    }
  }
  return false;
}
// The running run's own lock only: its time is renewed before each call (a long run never looks
// dead), and it is removed only by the process that holds it.
function ownsLock(out) {
  const held = readJson(lockPath(out), null);
  return !!(held && held.pid === process.pid);
}
function touchLock(out) {
  if (ownsLock(out)) fs.writeFileSync(lockPath(out), JSON.stringify({ pid: process.pid, at: new Date().toISOString() }));
}
function dropLock(out) {
  if (ownsLock(out)) { try { fs.unlinkSync(lockPath(out)); } catch {} }
}

// Why a run shouldn't start now, or null. The loop guard comes first: a summary call is itself a
// Claude Code session, and must never start another run.
function autoBlocked(a, now) {
  if (process.env.FAETOUCHED_HISTOGRAM_AUTO === '1') return 'inside a summary call (loop guard)';
  if (a.ifDue) {
    const { lastRun, lastTry } = readJson(path.join(a.out, 'auto.json'), {});
    if (lastRun && now - Date.parse(lastRun) < AUTO_EVERY) return 'not due: the last run finished at ' + lastRun;
    if (lastTry && now - Date.parse(lastTry) < AUTO_EVERY) return 'not due: a run that did not finish began at ' + lastTry;
  }
  if (lockHeld(a.out, now)) return 'another run is summarising (auto.lock)';
  if (!a.force) {
    const gate = (a.gate || meterGate)(now);
    if (gate.on) return 'paused while ' + gate.why;
  }
  return null;
}

// Why the computer is not free for a run nobody asked for, or null: a turn that holds all of it (a measurement), or a game.
function pcHeld() {
  const slots = require('./headless-slots.js');
  const scratch = path.join(os.homedir(), 'faetouched-headless');
  const turn = slots.locksNow(scratch).find(l => l.whole && slots.pidAlive(l.toolPid));
  if (turn) return 'a turn holds the whole computer (' + (turn.what || 'pid ' + turn.toolPid) + ')';
  const game = slots.gameLook(scratch, { small: true });
  return game ? game.why : null;
}

function auto(a, log = console.log) {
  const now = a.now || Date.now();
  const say = t => log(new Date().toISOString().slice(0, 19) + 'Z histogram auto: ' + t);
  const blocked = autoBlocked(a, now) || (a.ifDue ? (a.pcHeld || pcHeld)() : null);
  if (blocked) { say('skipped, ' + blocked); return { skipped: blocked }; }
  if (!takeLock(a.out, now)) { say('skipped, another run is summarising (auto.lock)'); return { skipped: 'locked' }; }
  writeJson(path.join(a.out, 'auto.json'), Object.assign(readJson(path.join(a.out, 'auto.json'), {}), { lastTry: new Date().toISOString() }));
  const ask = a.ask || askClaude;
  const res = { sessions: 0, days: 0, calls: 0, cost: 0, problems: [] };
  try {
    for (let round = 0; round < AUTO_ROUNDS; round++) {
      const p = pending(a, () => {});
      if (!p.batches.length) break;
      say('round ' + (round + 1) + ': ' + p.todo + ' sessions and ' + p.days + ' days in ' + p.batches.length + ' batches');
      const pend = path.join(a.out, 'pending');
      let lost = false;
      for (const b of p.batches) {
        if (!ownsLock(a.out)) { lost = true; break; }
        touchLock(a.out);
        const r = ask(b.kind === 'day' ? DAY_PROMPT : SESSION_PROMPT, fs.readFileSync(path.join(pend, b.file), 'utf8'));
        res.calls++;
        // Taken over during the call (a failed call included): its pending/ is no longer ours.
        if (!ownsLock(a.out)) { lost = true; break; }
        if (r.error) { res.problems.push(b.file + ': ' + r.error); continue; }
        res.cost += r.cost || 0;
        const lines = jsonLines(r.text);
        fs.writeFileSync(path.join(pend, b.out), lines.length ? lines.join('\n') + '\n' : '');
      }
      // Another run took the lock (this one went silent for 30 minutes, say while the machine slept):
      // leave pending/ and the caches to it, no merge and no further round. Checked once more here,
      // right before the merge, whatever path left the loop.
      if (lost || !ownsLock(a.out)) { res.problems.push('the lock was taken over by another run: stopped without merging'); break; }
      const added = add(a, () => {});
      res.sessions += added.added;
      res.days += added.addedDays;
      res.problems.push(...added.problems);
      if (!added.added && !added.addedDays) break; // nothing went in: another round would only repeat it
    }
    const state = { lastRun: new Date().toISOString(), sessions: res.sessions, days: res.days, calls: res.calls,
      cost: Math.round(res.cost * 10000) / 10000, problems: res.problems.slice(0, 20) };
    writeJson(path.join(a.out, 'auto.json'), state);
  } finally {
    dropLock(a.out);
  }
  say(res.sessions + ' session and ' + res.days + ' day summaries added in ' + res.calls + ' calls ($' + res.cost.toFixed(4) + ')' +
    (res.problems.length ? '; ' + res.problems.length + ' problems:' : ''));
  for (const p of res.problems) log('  ' + p);
  return res;
}

// The SessionStart hook's form: decide quickly, start the run detached so the session never waits
// for it, print nothing (a SessionStart hook's output would become the session's context). The run
// uses the main checkout's copy when there is one and starts in the temp folder, so a task worktree
// is never held open (task.js gh-remove removes it).
function background(a) {
  if (autoBlocked(Object.assign({}, a, { ifDue: true }), Date.now())) return { started: false };
  const main = path.join(mainCheckout(), 'tools', 'histogram.js');
  const script = fs.existsSync(main) ? main : __filename;
  fs.mkdirSync(a.out, { recursive: true });
  const logFile = path.join(a.out, 'auto.log');
  try { if (fs.statSync(logFile).size > 200e3) fs.renameSync(logFile, logFile + '.1'); } catch {}
  const fd = fs.openSync(logFile, 'a');
  const child = spawn(process.execPath, [script, 'auto', '--if-due', '--root', a.root, '--out', a.out],
    { detached: true, stdio: ['ignore', fd, fd], windowsHide: true, cwd: os.tmpdir() });
  child.on('error', () => {});
  child.unref();
  fs.closeSync(fd);
  return { started: true };
}

function parseArgs(argv) {
  const a = { cmd: 'build', root: path.join(os.homedir(), '.claude', 'projects'), out: null, size: 30, daySize: 10, port: 5179 };
  const rest = argv.slice();
  if (rest[0] && !rest[0].startsWith('--')) a.cmd = rest.shift();
  for (let i = 0; i < rest.length; i++) {
    const k = rest[i];
    if (k === '--root') a.root = rest[++i];
    else if (k === '--out') a.out = rest[++i];
    else if (k === '--size') a.size = Math.max(1, parseInt(rest[++i], 10) || 30);
    else if (k === '--day-size') a.daySize = Math.max(1, parseInt(rest[++i], 10) || 10);
    else if (k === '--port') a.port = parseInt(rest[++i], 10);
    else if (k === '--if-due') a.ifDue = true;
    else if (k === '--force') a.force = true;
    else if (k === '--background') a.background = true;
    else throw new Error('unknown argument: ' + k);
  }
  if (!['build', 'pending', 'add', 'serve', 'status', 'auto'].includes(a.cmd)) throw new Error('unknown command: ' + a.cmd);
  if (!a.out) a.out = path.join(mainCheckout(), 'reference', 'sessions', 'histogram');
  return a;
}

function main(argv) {
  const a = parseArgs(argv);
  if (a.cmd === 'auto' && a.background) return background(a);
  return { build, pending, add, serve, status, auto }[a.cmd](a);
}

module.exports = { GROUPS, groupOf, folderOf, collect, activeSpans, needsSummary, checkSummary, checkDaySummary, localDay, byLocalDay, daySig, dayNeedsSummary,
  batchText, dayBatchText, pending, add, pageData, renderPage, build, parseArgs, auto, autoBlocked, background, jsonLines, findClaude, meterGate, SESSION_PROMPT, DAY_PROMPT };

if (require.main === module) {
  const argv = process.argv.slice(2);
  // The hook's form never fails a session start and never prints.
  // It runs only where the maintainer automation is on (tools/maintainer.js, ADR 0020).
  if (argv.includes('--background')) { try { if (require('./maintainer.js').isMaintainer()) main(argv); } catch {} process.exit(0); }
  try { main(argv); } catch (e) { console.error('histogram: ' + e.message); process.exit(1); }
}
