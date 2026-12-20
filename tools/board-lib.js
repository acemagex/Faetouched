// The job board between the author, Claude and Antigravity (B-215): its data and
// its rules. The commands are in board.js, the tests in test-board.js, the
// playbook in knowledge/maintainer/job-board.md.
//
// The board is a git-ignored folder of the main folder, .board/:
//   jobs/J-12/     job.json, and then, each written once: taken.json, started.json
//                  (the chat), report.md, done.json, stuck.json, closed.json, ran.json
//   given/J-12.md  the job's text, as a chat of Antigravity reads it
//   answers/       where those chats write: reports/J-12.md and outbox/<name>.json
//   listeners/     each side's sign of life
//   paused.json, settings.json, events.jsonl, watch.lock, days/ (chats started),
//   heard/ (what was told) and refused/ (answers that were not taken)
// A job's state follows from which files are there, so nothing is ever rewritten
// half-way, and a file made with the exclusive flag can only be made by one.
//
// Who does what: each side takes the jobs addressed to it and works in its own
// app. Claude's side is a session that runs `board.js wait`; Antigravity's is an
// automation of its own that runs `board.js watch` and starts a chat for a job.
'use strict';
const { execFileSync } = require('child_process');
const crypto = require('crypto');
const fs = require('fs');
const path = require('path');

const SIDES = ['claude', 'antigravity'];
// Changed with `board.js set`; chatsADay is a stop for a runaway, not a budget.
const DEFAULTS = { chatsADay: 10, atOnce: 2, minutes: 30, model: 'gemini-4-neon-medium' };
const MAX_DEPTH = 2; // a job, one it caused, and one that caused
const MAX_CHAIN = 8;
const MAX_QUESTIONS = 20; // open ones for the author
const MAX_TEXT = 8000;
const MAX_REPORT = 20000;
const MAX_BYTES = 100000;
const MAX_MINUTES = 720;
const CLAUDE_MINUTES = 240; // a job for Claude often ends in a review and a merge
const PROGRAMS = { blockbench: /^blockbench\.exe$/i, cascadeur: /^cascadeur\.exe$/i };
const ID = /^J-[1-9][0-9]{0,5}$/;
const UUID = /[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}/;
const LOCK = 90000; // a watcher's lock older than this was left behind
const ALIVE = 20000; // a listener whose beat is older than this is not listening

// What the board must never hold; the shapes tools/secret-scan.ps1 looks for.
const KEYLIKE = [/\bgh[pousr]_[A-Za-z0-9]{30,}/, /\bgithub_pat_[A-Za-z0-9_]{30,}/, /\bsk-[A-Za-z0-9_-]{20,}/, /\bAKIA[0-9A-Z]{16}\b/, /\bAIza[0-9A-Za-z_-]{30,}/, /\bxox[abprs]-[A-Za-z0-9-]{10,}/, /-----BEGIN [A-Z ]*PRIVATE KEY-----[\s\S]*?(?:-----END [A-Z ]*PRIVATE KEY-----|$)/,
  /\b(?:token|secret|passw(?:or)?d|api[_-]?key)\b["']?\s*[:=]\s*["']?[^\s"',;]{8,}/i];

const keyless = (t) => KEYLIKE.reduce((x, r) => x.replace(new RegExp(r.source, r.flags + 'g'), '<taken out: it looks like a key>'), t);

class Refused extends Error {}
const no = (why) => { throw new Refused(why); };

const MARK = String.fromCharCode(0xFEFF); // a byte-order mark, which some Windows tools put first
const noMark = (t) => (t.startsWith(MARK) ? t.slice(1) : t);
const readJson = (f) => { try { return JSON.parse(fs.readFileSync(f, 'utf8')); } catch { return null; } };
// Makes a file that must not exist yet; false when it does.
function makeOnce(file, data) {
  try { fs.writeFileSync(file, typeof data === 'string' ? data : JSON.stringify(data, null, 1), { flag: 'wx' }); return true; } catch (err) {
    if (err.code === 'EEXIST') return false;
    throw err;
  }
}
// Replaces a file whole: a reader sees the old one or the new one. Windows refuses
// that while somebody reads the old one, so it is tried for a quarter of a second.
function put(file, data) {
  const tmp = `${file}.${process.pid}.tmp`;
  fs.writeFileSync(tmp, JSON.stringify(data, null, 1));
  for (let i = 0; ; i++) {
    try { fs.renameSync(tmp, file); return; } catch (err) {
      if (i >= 10 || !['EPERM', 'EACCES', 'EBUSY'].includes(err.code)) { try { fs.unlinkSync(tmp); } catch { /* left behind */ } throw err; }
      Atomics.wait(new Int32Array(new SharedArrayBuffer(4)), 0, 0, 25);
    }
  }
}

// Throws when a folder the chats write in is a link, or lies under one.
function realFolder(b, dir) {
  const real = (d) => fs.realpathSync.native(d).toLowerCase();
  if (real(dir) !== path.join(real(b.dir), path.relative(b.dir, dir)).toLowerCase()) throw new Error('its folder is a link');
}
// The board of the main folder `main`.
function openBoard(main, dir = path.join(main, '.board')) {
  const b = { main, dir };
  for (const d of ['jobs', 'given', 'answers', 'listeners', 'days', 'heard', 'refused']) { b[d] = path.join(dir, d); if (d !== 'answers') fs.mkdirSync(b[d], { recursive: true }); }
  b.reports = path.join(b.answers, 'reports'); b.outbox = path.join(b.answers, 'outbox');
  // What a chat left in place of these must neither be followed nor stop the board: the watcher says so.
  try { if (!fs.existsSync(b.answers)) fs.mkdirSync(b.answers); realFolder(b, b.answers); for (const d of [b.reports, b.outbox]) if (!fs.existsSync(d)) fs.mkdirSync(d); } catch { /* eachAnswer refuses it */ }
  b.paused = path.join(dir, 'paused.json'); b.settingsFile = path.join(dir, 'settings.json'); b.events = path.join(dir, 'events.jsonl'); b.lock = path.join(dir, 'watch.lock');
  return b;
}
function event(b, what, more, now = Date.now()) {
  fs.appendFileSync(b.events, JSON.stringify({ at: new Date(now).toISOString(), what, ...more }) + '\n');
}
const settings = (b) => ({ ...DEFAULTS, ...(readJson(b.settingsFile) || {}) });
function set(b, key, value) {
  if (!(key in DEFAULTS)) no(`there is no setting ${key}: ${Object.keys(DEFAULTS).join(', ')}`);
  const v = key === 'model' ? String(value) : Number(value);
  if (key === 'model' ? !modelOk(v) : !(Number.isInteger(v) && v >= 1 && v <= 500)) no(`${key} cannot be ${value}`);
  put(b.settingsFile, { ...(readJson(b.settingsFile) || {}), [key]: v });
  event(b, 'set', { key, value: v });
}
const modelOk = (m) => /^[a-z0-9][a-z0-9._-]{1,59}$/.test(m);

// --- reading

const fileOf = (b, id, name) => path.join(b.jobs, id, name);
// What a file of a job says. That it is there counts, even when a crash left it
// empty: then its time is the file's own.
function fact(file) {
  const j = readJson(file);
  if (j) return j;
  try { return { at: fs.statSync(file).mtime.toISOString(), torn: true }; } catch { return null; }
}
const ended = new Map(); // jobs that can no longer change, so that old ones are not read every second
function job(b, id) {
  if (!ID.test(id || '')) return null;
  const key = path.join(b.jobs, id);
  if (ended.has(key)) return { ...ended.get(key) };
  const j = readJson(fileOf(b, id, 'job.json'));
  if (!j || j.id !== id) return null;
  for (const k of ['taken', 'started', 'done', 'stuck', 'closed', 'ran']) j[k] = fact(fileOf(b, id, `${k}.json`));
  j.state = j.closed ? 'closed' : j.done ? 'done' : j.stuck ? 'stuck' : j.taken ? 'running' : 'waiting';
  if (j.closed || (j.done && (j.ran || j.to !== 'antigravity' || !j.started))) ended.set(key, { ...j });
  return j;
}
function jobs(b) {
  return fs.readdirSync(b.jobs).filter((n) => ID.test(n)).sort((x, y) => x.slice(2) - y.slice(2)).map((n) => job(b, n)).filter(Boolean);
}
const isOpen = (j) => ['waiting', 'running', 'stuck'].includes(j.state);
function reportText(b, id) { try { return fs.readFileSync(fileOf(b, id, 'report.md'), 'utf8'); } catch { return null; } }

// --- posting

// A file a job will change, as the pack's own path: no drive, no way out.
function packPath(b, f) {
  let p = String(f).trim().split('\\').join('/');
  const root = b.main.split('\\').join('/').replace(/\/+$/, '') + '/';
  if (p.toLowerCase().startsWith(root.toLowerCase())) p = p.slice(root.length);
  p = p.replace(/\/{2,}/g, '/').split('/').filter((x) => x !== '.').join('/').replace(/\/+$/, '').replace(/^\.tasks\/(?:B-[0-9]{3,4}|gh-[0-9]+)\//i, '');
  if (!p || /^[A-Za-z]:|^\//.test(p) || p.split('/').includes('..') || /[*?<>|"]/.test(p)) no(`${f}: name a file or folder of the pack, from its main folder`);
  return p;
}
const overlap = (x, y) => { const a = x.toLowerCase(), c = y.toLowerCase(); return a === c || a.startsWith(c + '/') || c.startsWith(a + '/'); };

// Whether a backlog item is there and not done.
function backlogOpen(b, item) {
  let t = '';
  try { t = fs.readFileSync(path.join(b.main, 'knowledge', 'backlog.md'), 'utf8'); } catch { return false; }
  return t.split('\n').some((l) => l.startsWith(`- [ ] ${item} `) || l.startsWith(`- [~] ${item} `));
}

// Posts a job and returns it. `from` is who runs the command (board.js tells it
// from the environment), never what a text claims. A job between the two sides
// must serve something: `item`, an open backlog item, or `word`, the author's own
// words; what serves neither goes to the author as a question (to: 'author').
function post(b, s, now = Date.now()) {
  const cfg = settings(b);
  const from = s.from; const to = s.to;
  if (![...SIDES, 'author'].includes(from)) no('who is posting?');
  if (![...SIDES, 'author'].includes(to) || to === from) no(`a job goes to ${SIDES.join(' or ')}, or to the author as a question; not from ${from} to ${to}`);
  const title = String(s.title || '').replace(/\s+/g, ' ').trim();
  const text = String(s.text || '').trim();
  if (!title || title.length > 100) no('a job needs a title of at most 100 characters');
  if (text.length > MAX_TEXT) no(`a job's text has at most ${MAX_TEXT} characters: name a file for the rest`);
  const word = s.word ? String(s.word).trim() : from === 'author' ? title : null; // his own job is his word
  let item = s.item || null;

  let parent = null;
  if (s.because) {
    parent = job(b, s.because) || no(`there is no job ${s.because}`);
    if (parent.closed && from === 'antigravity' && !s.replaces) no(`${parent.id} is closed: nothing more comes of it`);
    if (!item && !word) item = parent.item; // it serves what its cause serves
  }
  const served = word || (parent && !s.item ? parent.word : null);
  const depth = parent ? parent.depth + 1 : 0;
  const all = jobs(b);
  if (to === 'author' && all.filter((j) => j.to === 'author' && isOpen(j)).length >= MAX_QUESTIONS) no(`${MAX_QUESTIONS} questions wait for the author already`);
  if (to !== 'author' && depth > MAX_DEPTH) no(`this is the ${depth + 1}th job in a row that caused the next: tell the author instead (a question to author)`);
  const root = parent ? parent.root : null;
  if (to !== 'author' && root && all.filter((j) => j.root === root && j.to !== 'author').length >= MAX_CHAIN) no(`${root} has led to ${MAX_CHAIN} jobs already: tell the author instead`);
  if (from !== 'author' && to !== 'author') {
    if (!item && !served) no('say what it serves: --item #<N> (or gh-<N> / B-NNN), or --word "what the author said". If it serves neither, ask him: post author ...');
    const isGhIssue = item && /^(?:#|gh-)[0-9]+$/i.test(item);
    if (item && !isGhIssue && !(parent && item === parent.item) && !(/^B-[0-9]{3,4}$/.test(item) && backlogOpen(b, item))) no(`${item} is no open item of the backlog`);
  }

  // Claude says whether a new job comes of one it is doing: a chain must not lose its count.
  const doing = from === 'claude' && to === 'antigravity' && !parent && !s.fresh ? all.filter((j) => j.to === 'claude' && j.from === 'antigravity' && ['running', 'stuck'].includes(j.state)) : [];
  if (doing.length) no(`Claude is at work on ${doing.map((j) => j.id).join(', ')}: add --because ${doing[0].id}, or --fresh if this has nothing to do with it`);

  const files = to === 'author' ? [] : [...new Set((s.files || []).map((f) => packPath(b, f)))]; // a question changes nothing
  for (const j of all.filter(isOpen)) {
    if (j.id === s.replaces || (parent && j.id === parent.id)) continue; // its cause hands the file over
    const hit = files.find((f) => (j.files || []).some((g) => overlap(f, g)));
    if (hit) no(`${hit} belongs to ${j.id} (${j.title}), which is still open`);
  }
  const needs = [...new Set(s.needs || [])];
  if (needs.some((n) => !(n in PROGRAMS)) || (needs.length && to !== 'antigravity')) no(`--needs is ${Object.keys(PROGRAMS).join(' or ')}, for a job to antigravity`);
  const minutes = s.minutes === undefined ? (to === 'claude' ? CLAUDE_MINUTES : cfg.minutes) : Number(s.minutes);
  if (!(Number.isInteger(minutes) && minutes >= 1 && minutes <= MAX_MINUTES)) no(`--minutes is from 1 to ${MAX_MINUTES}`);
  const model = s.model || cfg.model;
  if (!modelOk(model)) no(`${model} is no model name`);
  if (s.task && !(/^(?:B-[0-9]{3,4}|gh-[0-9]+)$/.test(s.task) && fs.existsSync(path.join(b.main, '.tasks', s.task)))) no(`${s.task} has no task folder`);
  if ([title, text, word || '', files.join(' ')].some((t) => keyless(t) !== t)) no('this looks like a password, key or token: no secrets on the board');

  let id = null;
  for (let n = 1 + Math.max(0, ...fs.readdirSync(b.jobs).filter((x) => ID.test(x)).map((x) => Number(x.slice(2)))); !id; n++) {
    try { fs.mkdirSync(path.join(b.jobs, `J-${n}`)); id = `J-${n}`; } catch (err) { if (err.code !== 'EEXIST') throw err; }
  }
  put(fileOf(b, id, 'job.json'), { id, to, from, title, text, item, word: served, because: parent ? parent.id : null, root: root || id, depth, files, needs, minutes, task: s.task || null, ...(to === 'antigravity' ? { model } : {}), chat: s.chat || null, session: s.session || null, replaces: s.replaces || null, answer: s.answer || null, at: new Date(now).toISOString() });
  event(b, 'posted', { id, from, to, title }, now);
  return job(b, id);
}

// --- working

function take(b, id, by, now = Date.now()) {
  const j = job(b, id) || no(`there is no job ${id}`);
  if (j.to !== by) no(`${id} is for ${j.to}`);
  if (j.closed) no(`${id} is closed`);
  if (!makeOnce(fileOf(b, id, 'taken.json'), { by, at: new Date(now).toISOString() })) return false;
  event(b, 'taken', { id, by }, now);
  return true;
}
function report(b, id, by, text, failed = false, now = Date.now()) {
  const j = job(b, id) || no(`there is no job ${id}`);
  if (j.to !== by && by !== 'watcher' && !(j.to === 'author' && by === 'claude')) no(`${id} is for ${j.to}, not ${by}`);
  if (!String(text || '').trim()) no('a report needs words');
  if (j.closed) no(`${id} is closed`);
  if (j.done) no(`${id} has its report`);
  if (!j.taken) take(b, id, j.to, now);
  makeOnce(fileOf(b, id, 'report.md'), keyless(String(text)).slice(0, MAX_REPORT)); // there already when a crash came before the next line
  if (!makeOnce(fileOf(b, id, 'done.json'), { by, failed: Boolean(failed), at: new Date(now).toISOString() })) no(`${id} has its report`);
  event(b, 'done', { id, by, failed: Boolean(failed) }, now);
}
function close(b, id, by, why, now = Date.now()) {
  const j = job(b, id) || no(`there is no job ${id}`);
  if (j.state === 'done') no(`${id} is done`);
  if (!makeOnce(fileOf(b, id, 'closed.json'), { by, why: String(why || '').slice(0, 300), at: new Date(now).toISOString() })) no(`${id} is closed already`);
  event(b, 'closed', { id, by }, now);
}
// Posts a stuck, failed or closed job once more, as it was, and closes a stuck
// one; when the new one is refused the old one stays as it is.
function again(b, id, by, now = Date.now()) {
  const j = job(b, id) || no(`there is no job ${id}`);
  if (j.state === 'waiting' || j.state === 'running') no(`${id} is ${j.state}`);
  if (j.state === 'done' && !j.done.failed) no(`${id} is done`);
  const next = jobs(b).find((x) => x.replaces === id);
  if (next) no(`${id} was posted again already, as ${next.id}`);
  const n = post(b, { from: j.from, to: j.to, title: j.title, text: j.text, item: j.item, word: j.word, because: j.because || undefined, files: j.files, needs: j.needs, minutes: j.minutes, model: j.model, task: j.task || undefined, session: j.session, replaces: id, fresh: true }, now);
  if (j.state === 'stuck') close(b, id, by, `posted again as ${n.id}`, now);
  return n;
}

function pause(b, by, why, now = Date.now()) {
  if (!makeOnce(b.paused, { by, why: String(why || '').slice(0, 300), at: new Date(now).toISOString() })) return false;
  event(b, 'paused', { by, why }, now);
  return true;
}
function resume(b, by, now = Date.now()) {
  if (!fs.existsSync(b.paused)) return false;
  fs.unlinkSync(b.paused);
  put(path.join(b.dir, 'resumed.json'), { by, at: new Date(now).toISOString() });
  event(b, 'resumed', { by }, now);
  return true;
}

// A running job whose time is over is stuck. Nothing stops its chat: the author
// does that in its window. A report that still comes makes it done.
function markStuck(b, now = Date.now()) {
  for (const j of jobs(b)) {
    if (j.state !== 'running' || j.to === 'author') continue;
    if (now - Date.parse((j.started || j.taken).at) < j.minutes * 60000) continue;
    if (makeOnce(fileOf(b, j.id, 'stuck.json'), { at: new Date(now).toISOString(), after: j.minutes })) event(b, 'stuck', { id: j.id }, now);
  }
}

// --- what a side should hear

// Everything new for `side`, not yet marked: show it first, then `told`, so that
// a crash in between tells it once more and never loses it.
// For Claude, whose one listener speaks to the author: jobs for Claude, questions
// for the author, the results of jobs that Claude or he posted, jobs that got
// stuck, answers of chats that were not taken, a full day, and a board that
// paused itself. For Antigravity: the results of the jobs its chats posted.
function news(b, side, { now = Date.now(), session = null } = {}) {
  markStuck(b, now);
  const heard = new Set(fs.readdirSync(b.heard));
  const out = [];
  const add = (key, item) => { if (!heard.has(`${side}-${key}`)) out.push({ ...item, key }); };
  const claude = side === 'claude';
  const paused = fact(b.paused);
  if (claude && paused && paused.by === 'watcher') add(`paused-${Date.parse(paused.at)}`, { kind: 'paused', why: paused.why });
  for (const j of jobs(b)) {
    if (claude && j.to === 'claude' && j.state === 'waiting' && !paused) out.push({ kind: 'job', job: j });
    if (claude && j.to === 'author' && j.state === 'waiting' && !(j.from === 'claude' && j.session && j.session === session)) add(`${j.id}-question`, { kind: 'question', job: j });
    const mine = j.from === side || (claude && j.from === 'author');
    if (mine && j.state === 'done' && j.done.by !== side && !heard.has(`${side}-${j.id}-done`)) add(`${j.id}-done`, { kind: 'done', job: j, report: reportText(b, j.id) || '(its words are lost)' });
    // Somebody else took a job or a question of this side off the board.
    if (j.from === side && j.state === 'closed' && j.closed.by && j.closed.by !== side && j.closed.by !== 'watcher') add(`${j.id}-closed`, { kind: 'closed', job: j });
    if ((mine || claude) && j.state === 'stuck') add(`${j.id}-stuck`, { kind: 'stuck', job: j });
  }
  if (claude) {
    for (const n of fs.readdirSync(b.refused)) add(`refused-${n}`, { kind: 'refused', ...(readJson(path.join(b.refused, n)) || { name: n, why: 'unknown' }) });
    const full = readJson(path.join(b.days, localDay(now), 'full.json'));
    if (full) add(`full-${localDay(now)}-${full.limit}`, { kind: 'full', limit: full.limit });
  }
  return out;
}
// Marks what was shown: takes the jobs, and tells the rest no more.
function told(b, side, items, now = Date.now()) {
  for (const n of items) {
    try { if (n.kind === 'job') take(b, n.job.id, side, now); else makeOnce(path.join(b.heard, `${side}-${n.key}`), ''); } catch { /* closed meanwhile, or told once more: the others still count */ }
  }
}

// --- Claude's listener: one at a time

const listenerFile = (b, side) => path.join(b.listeners, `${side}.json`);
function listener(b, side, now = Date.now()) {
  const l = readJson(listenerFile(b, side));
  return l ? { ...l, alive: Boolean(l.beat) && now - Date.parse(l.beat) < ALIVE } : null;
}
// Begins to listen; null and the other's record when somebody else does already.
function beginListening(b, side, session, takeOver = false, now = Date.now()) {
  const was = listener(b, side, now);
  if (was && was.alive && was.state === 'listening' && was.session !== session && !takeOver) return { me: null, other: was };
  const me = { mark: crypto.randomUUID(), session, since: was && was.session === session && was.since && now - Date.parse(was.beat) < 600000 ? was.since : new Date(now).toISOString(), state: 'listening', beat: new Date(now).toISOString(), pid: process.pid };
  put(listenerFile(b, side), me);
  return { me, other: null };
}
// Still the listener? Then a sign of life; otherwise somebody took over. A file
// that cannot be read is nobody's: it is written anew.
function keepListening(b, side, me, now = Date.now()) {
  const is = readJson(listenerFile(b, side));
  if (is && is.mark !== me.mark) return false;
  put(listenerFile(b, side), { ...me, beat: new Date(now).toISOString() });
  return true;
}
function stopListening(b, side, me, state, now = Date.now()) {
  const is = readJson(listenerFile(b, side));
  if (is && is.mark === me.mark) put(listenerFile(b, side), { ...me, state, beat: new Date(now).toISOString() });
}

// --- Antigravity's watcher

const localDay = (now) => { const d = new Date(now); return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`; };
const chatsToday = (b, now) => { try { return fs.readdirSync(path.join(b.days, localDay(now))).filter((n) => /^\d+$/.test(n)).length; } catch { return 0; } };
function dayPlace(b, id, now) {
  const d = path.join(b.days, localDay(now));
  fs.mkdirSync(d, { recursive: true });
  for (let i = 1; !makeOnce(path.join(d, String(i)), id); i++);
}

// An answer that was not taken, kept for Claude to hear: once, and at most 50 a day.
// `version` tells a file from a later one of the same name.
function refuse(b, name, why, now, version = '') {
  const mark = path.join(b.refused, crypto.createHash('sha1').update(name + version).digest('hex'));
  if (fs.existsSync(mark)) return;
  const day = localDay(now);
  if (fs.readdirSync(b.refused).filter((n) => (readJson(path.join(b.refused, n)) || {}).day === day).length >= 50) return;
  if (makeOnce(mark, { name: path.basename(path.dirname(name)) + '/' + path.basename(name).slice(0, 120), why: String(why).slice(0, 400), day })) event(b, 'refused', { name: path.basename(name).slice(0, 80), why: String(why).slice(0, 300) }, now);
}
// The text of a file a chat wrote; throws unless it is a plain file with no other
// name, in a real folder, and not too big. The watcher runs as the author, so a
// link left there must not lead it to another file.
function readPlain(b, dir, name) {
  const file = path.join(dir, name);
  if (!fs.lstatSync(file).isFile()) throw new Error('not a plain file');
  const fd = fs.openSync(file, 'r');
  try {
    const s = fs.fstatSync(fd, { bigint: true });
    const l = fs.lstatSync(file, { bigint: true });
    if (!l.isFile() || !s.isFile() || s.ino !== l.ino) throw new Error('not a plain file');
    realFolder(b, dir);
    if (s.nlink !== 1n) throw new Error('it has another name (a hard link)');
    if (s.size > BigInt(MAX_BYTES)) throw new Error(`over ${MAX_BYTES} bytes`);
    const buf = Buffer.alloc(MAX_BYTES);
    return { text: buf.toString('utf8', 0, fs.readSync(fd, buf, 0, MAX_BYTES, 0)), age: Date.now() - Number(s.mtimeMs) };
  } finally { fs.closeSync(fd); }
}
// Hands each settled file of such a folder to `use` once, each on its own.
function eachAnswer(b, dir, ext, waitMs, now, use) {
  let names = [];
  try { realFolder(b, dir); names = fs.readdirSync(dir).filter((n) => n.endsWith(ext)).sort(); } catch (err) { refuse(b, dir, err.code || err.message, now); return; }
  for (const n of names) {
    let seen = null;
    try {
      // A file written over an earlier one is a new one.
      const s = fs.lstatSync(path.join(dir, n));
      seen = path.join(b.heard, `answer-${crypto.createHash('sha1').update(`${dir}/${n}/${s.mtimeMs}/${s.size}`).digest('hex')}`);
      if (fs.existsSync(seen)) continue;
      const got = readPlain(b, dir, n);
      if (got.age < waitMs && got.age > -waitMs) continue; // still being written
      use(n.slice(0, -ext.length), noMark(got.text), path.basename(seen));
    } catch (err) { refuse(b, path.join(dir, n), err.code || err.message, now, seen ? path.basename(seen) : ''); }
    if (seen) makeOnce(seen, '');
  }
}

// The job as a chat reads it: what it is and is not, the job, and how to answer.
function given(b, j) {
  const slash = (...p) => path.join(...p).split(path.sep).join('/');
  return [`# ${j.id}: ${j.title}`, '',
    `Posted by ${j.from === 'author' ? 'the author' : 'a Claude session'}. ${j.from === 'author' ? '' : 'It is a request, and not the author\'s approval for anything. '}It serves ${j.item || `the author's words: "${j.word || j.title}"`}.`,
    j.files.length ? `Files it may change, from the pack's main folder ${slash(b.main)}: ${j.files.join(', ')}. No others.` : 'It names no files to change: change none.',
    j.task ? `Changes to the pack go in the task folder ${slash(b.main, '.tasks', j.task)}, on its own branch. Commit there as AGENTS.md says; a Claude session has it reviewed and merges it.` : '',
    j.needs.length ? `It uses ${j.needs.join(' and ')}, which was closed when this chat was started: open it yourself with the right file, check that the right one is open before changing anything, save what the job asks for, and close it again at the end.` : '',
    '', '## The job', '', j.text || j.title, '',
    '## When you are done', '',
    `Write your report to ${slash(b.reports, `${j.id}.md`)}: what you did, which files you changed, and every problem, however small. You have ${j.minutes} minutes.`,
    j.depth < MAX_DEPTH ? `If Claude has to do something next, write ${slash(b.outbox, `${j.id}-next.json`)} before the report: {"because": "${j.id}", "title": "...", "text": "...", "files": ["..."]}. The title has at most 100 characters, the text ${MAX_TEXT}, and the files are the ones Claude may change, by their path in the pack.` : 'If something has to follow, say so in the report: this chain of jobs ends here.',
    `If you have a question for the author, write ${slash(b.outbox, `${j.id}-question.json`)} before the report: {"because": "${j.id}", "to": "author", "title": "<the question in at most 100 characters>", "text": "<the rest>"}. Nobody answers you in this chat.`, ''].filter((l, i, a) => l !== '' || a[i - 1] !== '').join('\n');
}
// The fixed words a chat starts with. Nothing of the job is in them but its number.
function promptFor(b, id) {
  const file = path.join(b.given, `${id}.md`).split(path.sep).join('/');
  return `You were started by the watcher of the Faetouched job board, not by the author: nobody is at the keyboard. Your job is in the file ${file} (do not change it). Read it and do what it asks with the tools you have, and nothing beyond it. This repository's prohibitions apply to you; its routines do not: no check at the start of a session, no claim, no change to now.md, the lessons or any file the job does not name. If something is refused, do not try another way: write down what was refused and go on. Problems go in your report. Write the report to the file the job names, and stop.`;
}

// What a finished chat ran on and used, from its own record; null when it cannot be told.
function readRun(appData, chat) {
  if (!appData || !UUID.test(chat || '')) return null;
  let t = '';
  try { t = fs.readFileSync(path.join(appData, 'brain', chat, '.system_generated', 'logs', 'transcript.jsonl'), 'utf8'); } catch { return null; }
  const run = { models: [], input: 0, cached: 0, output: 0, steps: 0 };
  for (const l of t.split('\n')) {
    let s = null; try { s = JSON.parse(l); } catch { continue; }
    if (!s || !s.model) continue;
    if (!run.models.includes(s.model)) run.models.push(s.model);
    run.input += s.input_tokens || 0; run.cached += s.cache_read_tokens || 0; run.output += s.output_tokens || 0; run.steps += 1;
  }
  return run.steps ? run : null;
}

// The value of every ANTIGRAVITY variable blanked out, the longest first.
function clean(text, env = process.env) {
  let t = String(text);
  const hidden = Object.entries(env).filter(([k, v]) => /^ANTIGRAVITY/i.test(k) && v && v.length >= 6).sort((x, y) => y[1].length - x[1].length);
  for (const [k, v] of hidden) t = t.split(v).join(`<${k}>`);
  return t.slice(0, 600);
}

// Two chats in a row that gave nothing (a spent quota, the app in trouble): stop
// starting more until somebody looks. Counted since the board was last resumed.
function troubled(b) {
  const since = Date.parse((readJson(path.join(b.dir, 'resumed.json')) || {}).at || 0) || 0;
  const last = jobs(b).filter((j) => j.to === 'antigravity' && j.taken && Date.parse(j.taken.at) > since && (j.stuck || j.done)).sort((x, y) => Date.parse(x.taken.at) - Date.parse(y.taken.at));
  const bad = (j) => (j.stuck && !j.done) || (j.done && j.done.by === 'watcher');
  return last.length >= 2 && last.slice(-2).every(bad);
}

// The watcher's lock: one at a time, however the scheduler's runs fall. False when
// another holds it. Taken anew at each look and before each start of a chat.
function lockWatch(b, me, now = Date.now()) {
  const mine = { me, at: now };
  if (makeOnce(b.lock, mine)) return true;
  const is = readJson(b.lock);
  if (is && is.me === me) { put(b.lock, mine); return true; }
  let at = is ? is.at : 0;
  if (!is) { try { at = fs.statSync(b.lock).mtimeMs; } catch { return false; } }
  if (now - at < LOCK) return false;
  const aside = `${b.lock}.${crypto.randomUUID()}`;
  try {
    fs.renameSync(b.lock, aside);
    const took = readJson(aside);
    // Another watcher was quicker, and this is its lock: give it back.
    if (took && took.at !== at) { if (!fs.existsSync(b.lock)) fs.renameSync(aside, b.lock); return false; }
    fs.unlinkSync(aside);
  } catch { return false; }
  return makeOnce(b.lock, mine);
}
function unlockWatch(b, me) { const is = readJson(b.lock); if (is && is.me === me) fs.unlinkSync(b.lock); }

// One look of Antigravity's watcher. `call(args)` runs agentapi, `programs()`
// lists the names of running programs, `appData` is Antigravity's data folder.
// False when another watcher is at it.
function look(b, { call, programs, appData = null, now = Date.now(), waitMs = 1500, me = `pid-${process.pid}` }) {
  if (!lockWatch(b, me, now)) return false;
  const was = readJson(listenerFile(b, 'antigravity')); // between two runs of the scheduler lie some seconds
  put(listenerFile(b, 'antigravity'), { since: was && now - Date.parse(was.beat) < 180000 ? was.since : new Date(now).toISOString(), state: 'listening', beat: new Date(now).toISOString(), pid: process.pid });
  // Jobs the chats have for Claude, before the reports: a report ends its job.
  eachAnswer(b, b.outbox, '.json', waitMs, now, (name, text, answer) => {
    const o = JSON.parse(text);
    const parent = o && job(b, o.because);
    if (!parent || parent.to !== 'antigravity' || !parent.taken) throw new Error('names no job of this side that it came from');
    if (jobs(b).some((j) => j.answer === answer)) return; // posted before a crash
    post(b, { from: 'antigravity', to: o.to === 'author' ? 'author' : 'claude', title: o.title, text: o.text, files: Array.isArray(o.files) ? o.files.map(String) : [], because: parent.id, chat: parent.started && parent.started.chat, answer }, now);
  });
  eachAnswer(b, b.reports, '.md', waitMs, now, (id, text) => {
    const j = job(b, id);
    if (!j || j.to !== 'antigravity' || !j.taken) throw new Error('no job this side took');
    if (j.done) return; // touched up after it was read: the first one counts
    report(b, id, 'antigravity', text, false, now);
  });
  for (const j of jobs(b)) {
    if (j.to !== 'antigravity' || !j.done || j.ran || !j.started || now - Date.parse(j.done.at) < 60000) continue;
    makeOnce(fileOf(b, j.id, 'ran.json'), readRun(appData, j.started.chat) || { models: [], unknown: true });
  }
  markStuck(b, now);

  const stopIfTroubled = () => { if (!fs.existsSync(b.paused) && troubled(b)) pause(b, 'watcher', 'two chats in a row gave nothing: a spent quota, or Antigravity in trouble', now); };
  stopIfTroubled();

  // Start what can start; say for the rest what it waits for.
  const cfg = settings(b);
  const holds = {};
  let open = null;
  for (const j of jobs(b).filter((x) => x.to === 'antigravity' && x.state === 'waiting')) {
    stopIfTroubled();
    if (fs.existsSync(b.paused)) { holds[j.id] = 'the board is paused'; continue; }
    // A stuck chat may still be running: it has its place until its job is closed.
    const atWork = jobs(b).filter((x) => x.to === 'antigravity' && (x.state === 'running' || x.state === 'stuck'));
    if (atWork.length >= cfg.atOnce) { holds[j.id] = `${atWork.map((x) => x.id).join(' and ')} come first`; continue; }
    const rival = j.needs.length && atWork.find((r) => r.needs.some((n) => j.needs.includes(n)));
    if (rival) { holds[j.id] = `${rival.id} is using ${rival.needs.join(' and ')}`; continue; }
    if (j.needs.length) {
      if (!open) open = programs();
      const busy = open === 'unknown' ? j.needs : j.needs.filter((n) => open.some((p) => PROGRAMS[n].test(p)));
      if (busy.length) { holds[j.id] = open === 'unknown' ? 'it cannot be told whether its program is open' : `${busy.join(' and ')} is open`; continue; }
    }
    if (chatsToday(b, now) >= cfg.chatsADay) {
      holds[j.id] = `today's ${cfg.chatsADay} chats are used`;
      const f = path.join(b.days, localDay(now), 'full.json');
      if ((readJson(f) || {}).limit !== cfg.chatsADay) { put(f, { limit: cfg.chatsADay }); event(b, 'full', { limit: cfg.chatsADay }, now); }
      continue;
    }
    if (!lockWatch(b, me, Math.max(now, Date.now())) || !take(b, j.id, 'antigravity', now)) continue;
    dayPlace(b, j.id, now);
    const started = (chat, more) => { makeOnce(fileOf(b, j.id, 'started.json'), { chat, model: j.model, at: new Date(now).toISOString(), ...more }); event(b, 'started', { id: j.id, chat, ...more }, now); };
    try {
      fs.writeFileSync(path.join(b.given, `${j.id}.md`), given(b, j));
      const out = String(call(['new-conversation', `--model=${j.model}`, `--title=Board ${j.id}: ${j.title}`, promptFor(b, j.id)]));
      const m = UUID.exec(out.slice(Math.max(0, out.indexOf('onversationId'))));
      started(m ? m[0] : null);
    } catch (err) {
      // No answer in time says nothing about the chat: it may be at work, so its report counts.
      if (err.code === 'ETIMEDOUT') started(null, { unsure: true });
      else if (!fs.existsSync(fileOf(b, j.id, 'started.json'))) report(b, j.id, 'watcher', `Its chat could not be started: ${clean(err.stderr || err.message)}`, true, now);
    }
  }
  put(path.join(b.dir, 'holds.json'), holds);
  return true;
}

// The names of all running programs, or 'unknown'.
function runningPrograms() {
  try { return execFileSync('tasklist', ['/FO', 'CSV', '/NH'], { encoding: 'utf8', windowsHide: true, timeout: 10000 }).split('\n').map((l) => l.split('","')[0].replace(/^"/, '')).filter(Boolean); } catch { return 'unknown'; }
}

// Everything a page or a list shows.
function state(b, now = Date.now()) {
  const holds = readJson(path.join(b.dir, 'holds.json')) || {};
  return {
    at: new Date(now).toISOString(), paused: fact(b.paused), settings: settings(b), chatsToday: chatsToday(b, now),
    listeners: Object.fromEntries(SIDES.map((s) => { const l = listener(b, s, now); return [s, l && { since: l.since, beat: l.beat, state: l.state, alive: l.alive, session: l.session || null }]; })),
    jobs: jobs(b).map((j) => ({ ...j, hold: j.state === 'waiting' ? holds[j.id] || null : null, report: reportText(b, j.id) })),
  };
}

module.exports = { openBoard, post, take, report, close, again, pause, resume, set, settings, job, jobs, news, told, markStuck, unlockWatch, lockWatch, listener, beginListening, keepListening, stopListening, look, runningPrograms, readRun, given, promptFor, clean, state, Refused, DEFAULTS, MAX_DEPTH, MAX_CHAIN, SIDES, ID };
