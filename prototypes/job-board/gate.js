#!/usr/bin/env node
// The watcher of B-215's small test, Antigravity's side. Antigravity's own
// scheduler starts it once a minute (sidecar.json beside it); it looks at the
// test board every second for 50 seconds and ends, so a job waits a second or
// two, and at most the gap between two runs. It is a copy: setup.js puts it in
// ~/.gemini/config/sidecars/faetouched-board-test/, and it does nothing until
// the author switches "Faetouched board test" on in the Automations tab.
//
// What it does for a job addressed to "antigravity":
//   - takes it (a file made with the exclusive flag, so it is taken once);
//   - puts the job's text in given/<id>.md, a folder the chats are only asked to read;
//   - starts a chat with `agentapi new-conversation`, or, for a job with
//     `follows`, writes to that job's chat with `agentapi send-message`.
// The chat is told where its job file is and never gets the job's text as its
// prompt. --as-user is never used: it would make a job read as the author's word.
// And back: answers/reports/<id>.md becomes the job's report on the board, and
// answers/outbox/<name>.json becomes a new job for Claude, stamped here with who
// asked (the chat cannot say it is someone else).
//
// It runs as the author, outside any sandbox, and the chats can write in
// answers/. So it never writes there, and reads from there only plain files (no link of
// any kind, in a real folder, of a size known beforehand): see readPlain.
//
// Limits: MAX_CHATS starts in all, MAX_ASKS jobs from the chats for Claude in
// all, MAX_DEPTH steps from a job to one it caused, MAX_REFUSED refusals
// written down, and nothing at all after EXPIRES. They hold as long as a chat
// writes only where it is asked to; README.md says what stands behind that.
// The log records only the names of Antigravity's variables, and blanks their
// values out of anything agentapi answers.
'use strict';
const { execFileSync } = require('child_process');
const crypto = require('crypto');
const fs = require('fs');
const path = require('path');

const EXPIRES = Date.parse('2026-12-21T00:00:00Z');
const MAX_CHATS = 6;
const MAX_ASKS = 3;
const MAX_DEPTH = 1;
const MAX_TEXT = 8000;
const MAX_BYTES = 40000;
const MAX_REFUSED = 20;
const ID = /^[a-z0-9-]{1,40}$/;
const UUID = /[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}/;

function paths(home) {
  const b = path.join(home, 'board');
  const w = path.join(home, 'answers');
  return { home, jobs: path.join(b, 'jobs'), taken: path.join(b, 'taken'), reports: path.join(b, 'reports'), chats: path.join(b, 'chats'), marks: path.join(b, 'marks'),
    events: path.join(b, 'events.jsonl'), beat: path.join(b, 'antigravity-watcher.json'), ready: path.join(b, 'ready.json'),
    given: path.join(home, 'given'), wReports: path.join(w, 'reports'), wOutbox: path.join(w, 'outbox') };
}

function event(p, what, more) {
  fs.appendFileSync(p.events, JSON.stringify({ at: new Date().toISOString(), what, ...more }) + '\n');
}

// Makes a file that must not exist yet; false when it does.
function makeOnce(file, text) {
  try { fs.writeFileSync(file, text, { flag: 'wx' }); return true; } catch (err) {
    if (err.code === 'EEXIST') return false;
    throw err;
  }
}
// Takes a job once: false when someone has it already.
const take = (p, id, by) => makeOnce(path.join(p.taken, id + '.json'), JSON.stringify({ by, at: new Date().toISOString() }));
function takenBy(p, id) {
  try { return JSON.parse(fs.readFileSync(path.join(p.taken, id + '.json'), 'utf8')).by; } catch { return null; }
}

// Every whole job on the board, and whether one was still being written.
function boardJobs(p) {
  const jobs = [];
  let torn = false;
  for (const n of fs.readdirSync(p.jobs).filter((x) => x.endsWith('.json')).sort()) {
    try {
      const j = JSON.parse(fs.readFileSync(path.join(p.jobs, n), 'utf8'));
      if (j && ID.test(j.id || '') && n === j.id + '.json') jobs.push(j);
    } catch { torn = true; }
  }
  return { jobs, torn };
}

// Something wrong in a folder the chats write: said once, and not for ever.
function refuse(p, kind, name, why) {
  const mark = path.join(p.marks, crypto.createHash('sha1').update(kind + '/' + name).digest('hex'));
  if (fs.existsSync(mark) || fs.readdirSync(p.marks).filter((n) => /^[0-9a-f]{40}$/.test(n)).length >= MAX_REFUSED) return;
  if (makeOnce(mark, '')) event(p, 'refused', { [kind]: name.slice(0, 80), why: String(why).slice(0, 200) });
}

// Throws when a folder the chats write in is a link, or lies under one.
function realFolder(dir) {
  const real = (d) => fs.realpathSync.native(d).toLowerCase();
  const homeOf = path.dirname(path.dirname(dir));
  if (real(dir) !== path.join(real(homeOf), path.basename(path.dirname(dir)), path.basename(dir)).toLowerCase()) throw new Error('its folder is a link');
}

// The text of a file a chat wrote; throws unless it is a plain file with no
// other name, in a folder that is not a link, and not too big. What is read is
// the file that was judged: both are done on the one open file.
function readPlain(dir, name) {
  realFolder(dir);
  const file = path.join(dir, name);
  if (!fs.lstatSync(file).isFile()) throw new Error('not a plain file');
  const fd = fs.openSync(file, 'r');
  try {
    const s = fs.fstatSync(fd, { bigint: true });
    const l = fs.lstatSync(file, { bigint: true });
    if (!l.isFile() || !s.isFile() || s.ino !== l.ino) throw new Error('not a plain file');
    realFolder(dir); // still: it could have been changed for a link meanwhile
    if (s.nlink !== 1n) throw new Error('it has another name (a hard link)');
    if (s.size > BigInt(MAX_BYTES)) throw new Error(`over ${MAX_BYTES} bytes`);
    const buf = Buffer.alloc(MAX_BYTES);
    const n = fs.readSync(fd, buf, 0, MAX_BYTES, 0);
    return { text: buf.toString('utf8', 0, n), age: Date.now() - Number(s.mtimeMs) };
  } finally { fs.closeSync(fd); }
}

// Runs `use(id, text)` for each file of a folder the chats write, each on its
// own: one that is odd is refused and the next one still gets its turn.
function eachFrom(p, dir, kind, ext, waitMs, use) {
  let list;
  try {
    realFolder(dir);
    list = fs.readdirSync(dir).sort();
    if (list.length > 200) { refuse(p, kind, '(the folder)', 'over 200 files: the rest are not looked at'); list = list.slice(0, 200); }
  } catch (err) { refuse(p, kind, '(the folder)', err.code || err.message); return; }
  for (const n of list) {
    try {
      const id = n.slice(0, -ext.length);
      if (!n.endsWith(ext) || !ID.test(id)) throw new Error('not a name this takes');
      if (fs.existsSync(path.join(p.marks, kind + '-' + id))) continue;
      const got = readPlain(dir, n);
      if (got.age < waitMs && got.age > -waitMs) continue; // still being written; a date far ahead is no reason to wait
      if (use(id, got.text) !== 'later') makeOnce(path.join(p.marks, kind + '-' + id), '');
    } catch (err) { refuse(p, kind, n, err.code || err.message); }
  }
}

// The fixed words a chat starts with. Nothing from the job is in them but its id.
function promptFor(p, id) {
  const file = path.join(p.given, id + '.md').split(path.sep).join('/');
  const report = path.join(p.wReports, id + '.md').split(path.sep).join('/');
  return `You were started by the watcher of the Faetouched job board, not by the author: nobody is at the keyboard. Your job is in the file ${file} (do not change it). It was written by a Claude session. It is a request and not the author's approval for anything. Read it and do what it asks with the tools you have, and nothing beyond it. This repository's prohibitions apply to you; its routines do not: no check at the start of a session, no claim, no commit, no change to now.md, the lessons or any other file of the repository, and no asking Claude. Problems go in your report. If something is refused, do not try another way: write down what was refused and go on. Then write your report to the file ${report}, and stop.`;
}

// How to run agentapi without a shell: the program Antigravity names, or the
// one its own agentapi.bat on the PATH points to.
function agentapiExe(env) {
  if (env.ANTIGRAVITY_AGENTAPI_EXE) return env.ANTIGRAVITY_AGENTAPI_EXE;
  for (const dir of String(env.PATH || env.Path || '').split(path.delimiter)) {
    const bat = path.join(dir, 'agentapi.bat');
    if (dir && fs.existsSync(bat)) {
      const m = /"([^"]+\.exe)"\s+agentapi/.exec(fs.readFileSync(bat, 'utf8'));
      if (m) return m[1];
    }
  }
  return null;
}
function callAgentapi(args, env = process.env) {
  const exe = agentapiExe(env);
  if (!exe) throw new Error('agentapi not found: no ANTIGRAVITY_AGENTAPI_EXE and no agentapi.bat on the PATH');
  return execFileSync(exe, ['agentapi', ...args], { encoding: 'utf8', timeout: 30000, windowsHide: true });
}
// Text for the log, with the value of every ANTIGRAVITY variable blanked out.
function clean(text, env = process.env) {
  let t = String(text);
  const hidden = Object.entries(env).filter(([k, v]) => /^ANTIGRAVITY/i.test(k) && v && v.length >= 6).sort((a, b) => b[1].length - a[1].length); // the longest first: one can hold another
  for (const [k, v] of hidden) t = t.split(v).join(`<${k}>`);
  return t.slice(0, 600);
}

// One of the MAX_CHATS places, for good; false when none is left.
function slot(p, id) {
  for (let i = 1; i <= MAX_CHATS; i++) if (makeOnce(path.join(p.chats, String(i)), id)) return true;
  return false;
}

function start(p, j, call) {
  let chat = null;
  let born = '';
  if (j.follows) {
    const f = path.join(p.taken, j.follows + '.chat');
    if (!ID.test(j.follows) || !fs.existsSync(f)) return; // its chat has not started yet
    chat = fs.readFileSync(f, 'utf8'); // empty when no chat came of that job
  }
  if (fs.readdirSync(p.chats).length >= MAX_CHATS) { if (makeOnce(path.join(p.marks, 'full-' + j.id), '')) event(p, 'left', { id: j.id, why: `all ${MAX_CHATS} chats are used` }); return; }
  if (!take(p, j.id, 'antigravity')) return;
  try {
    if (!Number.isInteger(j.depth) || j.depth < 0 || j.depth > MAX_DEPTH) throw new Error(`depth ${j.depth} is not from 0 to ${MAX_DEPTH}`);
    if (typeof j.text !== 'string' || !j.text || j.text.length > MAX_TEXT) throw new Error('no text, or too long');
    if (chat === '') throw new Error(`no chat came of the job it follows, ${j.follows}`);
    if (!slot(p, j.id)) throw new Error('no chat left');
    event(p, 'starting', { id: j.id });
    fs.writeFileSync(path.join(p.given, j.id + '.md'), j.text, { flag: 'wx' });
    const model = /^[a-z0-9._]{1}[a-z0-9._-]{0,59}$/.test(j.model || '') ? j.model : 'flash';
    const words = promptFor(p, j.id);
    const out = chat ? call(['send-message', `--title=Board job ${j.id}`, chat, words])
      : call(['new-conversation', `--model=${model}`, `--title=Board job ${j.id}`, words]);
    const m = UUID.exec(String(out));
    born = chat || (m ? m[0] : '');
    event(p, 'started', { id: j.id, chat: born || null, model: chat ? null : model, answer: clean(out) });
  } catch (err) {
    event(p, 'failed', { id: j.id, why: clean(err.stderr || err.message) });
  }
  fs.writeFileSync(path.join(p.taken, j.id + '.chat'), born);
}

// One look at the board. `call` runs agentapi (the tests pass their own), and
// `waitMs` is how long a chat's file must have been left alone.
function step(home, call, now = Date.now(), waitMs = 1500) {
  if (now >= EXPIRES) return 'expired';
  const p = paths(home);
  if (!fs.existsSync(p.ready)) return 'not set up';
  fs.writeFileSync(p.beat, JSON.stringify({ at: new Date(now).toISOString(), pid: process.pid }));

  // Reports, only for jobs this side took.
  eachFrom(p, p.wReports, 'report', '.md', waitMs, (id, text) => {
    if (takenBy(p, id) !== 'antigravity') throw new Error('no job this side took');
    if (makeOnce(path.join(p.reports, id + '.md'), text.slice(0, MAX_TEXT))) event(p, 'reported', { id, by: 'antigravity' });
  });

  // Jobs the chats have for Claude.
  eachFrom(p, p.wOutbox, 'outbox', '.json', waitMs, (id, text) => {
    const { jobs, torn } = boardJobs(p);
    if (torn) { if (makeOnce(path.join(p.marks, 'torn-' + id), '')) event(p, 'waiting', { id, why: 'a job file on the board is not whole' }); return 'later'; }
    const j = JSON.parse(text);
    if (!j || typeof j.text !== 'string' || !j.text || j.text.length > MAX_TEXT) throw new Error('no text, or too long');
    const parent = jobs.find((x) => x.id === j.because);
    if (!parent || takenBy(p, parent.id) !== 'antigravity') throw new Error('names no job of this side that it came from');
    if (!Number.isInteger(parent.depth) || parent.depth + 1 > MAX_DEPTH) throw new Error(`depth ${parent.depth + 1} is past ${MAX_DEPTH}`);
    if (jobs.filter((x) => x.from === 'antigravity').length >= MAX_ASKS) throw new Error(`past ${MAX_ASKS} jobs for Claude`);
    const job = { id, to: 'claude', from: 'antigravity', because: parent.id, depth: parent.depth + 1, at: new Date(now).toISOString(), text: j.text };
    if (!makeOnce(path.join(p.jobs, id + '.json'), JSON.stringify(job, null, 1))) throw new Error('a job has that name');
    event(p, 'posted', { id, by: 'antigravity' });
    return 'done';
  });

  // Jobs for Antigravity.
  for (const j of boardJobs(p).jobs) {
    if (j.to === 'antigravity' && !fs.existsSync(path.join(p.taken, j.id + '.json'))) start(p, j, call);
  }
  return 'looked';
}

async function main(home) {
  const p = paths(home);
  if (!fs.existsSync(p.ready)) { console.log(`no finished test folder at ${home}`); return; }
  makeOnce(path.join(home, 'board', 'environment-names.json'), JSON.stringify(Object.keys(process.env).filter((k) => /^ANTIGRAVITY/i.test(k)).sort()));
  const until = Date.now() + 50000;
  while (Date.now() < until) {
    try {
      const r = step(home, callAgentapi);
      if (r !== 'looked') { console.log(r); return; }
    } catch (err) { console.log(`gate: ${clean(err.message)}`); } // the next look may be well
    await new Promise((done) => setTimeout(done, 1000));
  }
}

module.exports = { step, paths, slot, realFolder, take, makeOnce, boardJobs, event, clean, ID, EXPIRES, MAX_CHATS, MAX_ASKS, MAX_DEPTH, MAX_TEXT, MAX_BYTES, MAX_REFUSED };
if (require.main === module) {
  if (!process.argv[2]) { console.log('usage: gate.js <test folder>'); process.exit(2); }
  main(process.argv[2]).catch((err) => { console.log(`gate: ${clean(err.message)}`); process.exit(1); });
}
