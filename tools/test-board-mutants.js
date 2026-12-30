#!/usr/bin/env node
// Mutation check for tools/test-board.js (B-215): each mutant switches off one
// rule in a copy of the board, and the tests must then fail.
//   node tools/test-board-mutants.js [<part of a label>]
'use strict';
const fs = require('fs');
const { tempDir } = require('./temp.js');
const path = require('path');
const { spawnSync } = require('child_process');

const L = 'board-lib.js';
const C = 'board.js';
const P = 'board-page.js';
const mutants = [
  [L, "if (!item && !served) no(", 'if (false) no(', 'a job that serves nothing'],
  [L, "&& backlogOpen(b, item))) no(", ')) no(', 'an item that is not open'],
  [L, '|| to === from) no(', ') no(', 'a job to oneself'],
  [L, "if (![...SIDES, 'author'].includes(from)) no(", 'if (false) no(', 'anybody posts'],
  [L, 'if (hit) no(', 'if (false) no(', 'one file, two jobs'],
  [L, 'const a = x.toLowerCase(), c = y.toLowerCase();', 'const a = x, c = y;', 'letter case hides a file'],
  [L, "|| a.startsWith(c + '/') || c.startsWith(a + '/')", '', 'a folder over a file'],
  [L, "|| p.split('/').includes('..')", '', 'a way out of the pack'],
  [L, 'if (!item && !word) item = parent.item;', '', 'a job forgets what it serves'],
  [L, "(needs.length && to !== 'antigravity')", 'false', 'needs for Claude'],
  [L, 'if (!modelOk(model)) no(', 'if (false) no(', 'any model name'],
  [L, "if (!makeOnce(fileOf(b, id, 'taken.json'), { by,", "if (makeOnce(fileOf(b, id, 'taken.json'), { by,", 'taken the wrong way round'],
  [L, "if (j.to !== by && by !== 'watcher' && !(j.to === 'author' && by === 'claude')) no(", 'if (false) no(', 'anybody reports'],
  [L, "j.done ? 'done' : j.stuck ? 'stuck'", "j.stuck ? 'stuck' : j.done ? 'done'", 'a late report does not count'],
  [L, 'if (is && is.mark === me.mark) put(', 'if (true) put(', 'the old one ends the new one'],
  [L, 'if (busy.length) {', 'if (false) {', 'a program that is open'],
  [L, "open === 'unknown' ? j.needs :", "open === 'unknown' ? [] :", 'a program that cannot be told'],
  [L, "if (fs.existsSync(b.paused)) { holds", 'if (false) { holds', 'a paused board starts chats'],
  [L, 'Date.parse(j.taken.at) > since', 'true', 'old trouble pauses it again'],
  [L, 'realFolder(b, dir); names =', 'names =', 'a linked folder is listed'],
  [L, '    realFolder(b, dir);\n    if (s.nlink', '    if (s.nlink', 'a folder changed for a link'],
  [L, 'if (s.nlink !== 1n)', 'if (false)', 'a hard link'],
  [L, 'if (s.size > BigInt(MAX_BYTES))', 'if (false)', 'any size'],
  [L, 'if (got.age < waitMs && got.age > -waitMs) continue;', '', 'a half-written file'],
  [L, '&& got.age > -waitMs', '', 'a date ahead waits for ever'],
  [L, 'promptFor(b, j.id)]', 'promptFor(b, j.id) + j.text]', "a job's text as a prompt"],
  [L, "t = t.split(v).join(`<${k}>`)", 't = t', "Antigravity's values in a report"],
  [L, '|| now - Date.parse(j.done.at) < 60000) continue;', ') continue;', 'a record read too early'],
  [C, "throw new lib.Refused(`there is no option --${m[1]}`)", '{ o._.push(argv[i]); continue; }', 'an unknown option read as a word'],
  [C, "if (git(room, 'status', '--porcelain')) return 'it holds changes: look at them';", '', 'a changed folder moved on'],
  [C, ": 'DIFFERS, left as it is'}", ": 'there already'}", 'a differing install not said'],
  [L, 'j.minutes * 60000) continue;', 'j.minutes * 1e12) continue;', 'nothing gets stuck'],
  [L, 'if (to !== \'author\' && depth > MAX_DEPTH) no(', 'if (false) no(', 'a chain without end'],
  [L, 'if (to !== \'author\' && depth > MAX_DEPTH) no(', 'if (depth > MAX_DEPTH) no(', 'the end of a chain cannot ask'],
  [L, '.length >= MAX_CHAIN) no(', '.length >= 999) no(', 'a chain without number'],
  [L, '.length >= MAX_QUESTIONS) no(', '.length >= 999) no(', 'questions without number'],
  [L, 'if (doing.length) no(', 'if (false) no(', 'Claude forgets what its job comes of'],
  [L, "from === 'author' ? title : null;", 'null;', "his own job serves nothing"],
  [L, "if (parent.closed && from === 'antigravity' && !s.replaces) no(", 'if (false) no(', 'a closed job causes work'],
  [L, '(parent && j.id === parent.id)) continue;', 'false) continue;', 'a cause cannot hand its file over'],
  [L, ".some((t) => keyless(t) !== t)) no(", '.some(() => false)) no(', 'secrets on the board'],
  [L, 'keyless(String(text)).slice(', 'String(text).slice(', 'a key in a report'],
  [L, "if (j.closed) no(`${id} is closed`);\n  if (j.done)", 'if (j.done)', 'a closed job is reported'],
  [L, "if (j.state === 'done') no(", 'if (false) no(', 'a done job is closed'],
  [L, "if (claude && j.to === 'claude' && j.state === 'waiting' && !paused)", "if (claude && j.to === 'claude' && j.state === 'waiting')", 'a paused board hands out jobs'],
  [L, 'if (!heard.has(`${side}-${key}`)) out', 'if (true) out', 'news told again'],
  [L, "j.state === 'done' && j.done.by !== side &&", "j.state === 'done' &&", 'its own answers as news'],
  [L, "&& !(j.from === 'claude' && j.session && j.session === session))", '&& true)', 'its own question as news'],
  [L, "if (was && was.alive && was.state === 'listening' && was.session !== session && !takeOver)", 'if (false)', 'two listeners'],
  [L, 'if (is && is.mark !== me.mark) return false;', '', 'a takeover does not end the old one'],
  [L, 'if (is && is.mark !== me.mark) return false;', 'if (!is || is.mark !== me.mark) return false;', 'a broken file ends the listener'],
  [L, 'if (chatsToday(b, now) >= cfg.chatsADay) {', 'if (false) {', 'no number for the day'],
  [L, 'if (atWork.length >= cfg.atOnce)', 'if (false)', 'any number at once'],
  [L, "(x.state === 'running' || x.state === 'stuck'));\n    if (atWork", "x.state === 'running');\n    if (atWork", 'a stuck chat loses its place'],
  [L, '    if (j.done) return; // touched up', '    // touched up', 'a touched-up report is told as refused'],
  [L, 'if (next) no(', 'if (false) no(', 'a job posted again twice'],
  [L, "if (j.state === 'done' && !j.done.failed) no(", 'if (false) no(', 'a good job posted again'],
  [L, "if (j.from === side && j.state === 'closed' &&", 'if (false &&', 'a closed question is not told'],
  [L, '&& was.since && now - Date.parse(was.beat) < 600000 ?', '&& was.since ?', 'Claude listens over a long gap'],
  [L, 'was && now - Date.parse(was.beat) < 180000 ?', 'was ?', 'the watcher listens since ever'],
  [P, '  lib.markStuck(b, now); // also', '  // also', 'nothing gets stuck while nobody listens'],
  [P, 's.listeners.antigravity && s.listeners.antigravity.alive ? j.hold : null', 'j.hold', 'an old reason to wait'],
  [P, "if (!j || j.to !== 'author') throw", 'if (!j) throw', 'the page answers any job'],
  [P, "{ from: 'author', to: o.to", '{ from: o.from, to: o.to', 'the page posts as anybody'],
  [P, 'if (!lib.SIDES.includes(o.to)) throw', 'if (false) throw', 'the page asks the author himself'],
  [L, 'if (rival) {', 'if (false) {', 'two jobs in one program'],
  [L, '&& troubled(b)) pause(', '&& false) pause(', 'trouble does not pause it'],
  [L, 'last.slice(-2).every(bad)', 'last.slice(-2).some(bad)', 'one bad chat pauses it'],
  [L, "parent.to !== 'antigravity' || !parent.taken) throw", 'false) throw', "a chat answers for another's job"],
  [L, "if (!j || j.to !== 'antigravity' || !j.taken) throw", 'if (!j) throw', "a chat reports Claude's job"],
  [L, 'title: o.title, text: o.text,', 'title: o.title, text: o.text, item: o.item,', 'a chat says what its job serves'],
  [L, 'if (jobs(b).some((j) => j.answer === answer)) return;', '', 'a job posted twice after a crash'],
  [L, 'if (!lockWatch(b, me, now)) return false;', '', 'two watchers'],
  [L, 'if (now - at < LOCK) return false;', 'return false;', 'a lock left behind for good'],
  [L, "if (err.code === 'ETIMEDOUT') started(null, { unsure: true });\n      else if", 'if', 'a slow start counts as none'],
  [L, 'return { at: fs.statSync(file).mtime.toISOString(), torn: true };', 'return null;', 'an empty file is no file'],
  [L, 'realFolder(b, b.answers); for', 'for', 'a linked folder is filled'],
  [L, "if (i >= 10 || !['EPERM'", "if (true || !['EPERM'", 'a busy file stops it'],
  [L, 'catch { /* closed meanwhile, or told once more: the others still count */ }', 'catch (err) { throw err; }', 'one bad mark keeps the others'],
  [L, "${n}/${s.mtimeMs}/${s.size}`", '${n}`', 'a better answer is not read'],
  [L, "err.code || err.message, now, seen ? path.basename(seen) : '');", 'err.code || err.message, now);', 'a second bad answer is not told'],
  [L, '  stopIfTroubled();\n\n  // Start', '\n  // Start', 'trouble waits for the next job'],
  [L, "&& from === 'antigravity' && !s.replaces) no(", "&& from === 'antigravity') no(", 'a closed cause stops again'],
  [C, 'catch { /* told once more at worst */ }', 'catch (err) { throw err; }', 'wait goes on after the news is said'],
  [L, '(j.ran || j.to !== \'antigravity\' || !j.started))) ended.set(', 'true)) ended.set(', 'a record never read'],
  [L, 'if (j.closed || (j.done &&', 'if (false && (j.done &&', 'old jobs read every time'],
  [L, "  if (j.state === 'stuck') close(b, id, by,", '  if (false) close(b, id, by,', 'again leaves the old one open'],
  [C, "/^ANTIGRAVITY_/i.test(k) && env[k]", "k === 'ANTIGRAVITY_CONVERSATION_ID' && env[k]", 'a chat without its number passes for the author'],
  [C, "if (by === 'claude') throw", 'if (false) throw', "anybody takes the listener's news"],
  [C, "if (!process.env.ANTIGRAVITY_AGENTAPI_EXE) throw", 'if (false) throw', 'watch outside Antigravity'],
  [C, 'return own ? own.id : because;', 'return because;', 'a chat hides its cause'],
  [C, "j.state === 'running' || j.state === 'stuck' || (j.state === 'closed' && lately(j))", 'false', 'a folder moved under a chat'],
];

module.exports = { planted: { in: 'tools', faults: mutants.map(([file, from, , name]) => ({ file, from, name })) } }; // for tools/check-faults.js
if (require.main !== module) return;
const only = process.argv[2];
const base = tempDir('board-mutants-');
const work = path.join(base, 'tools'); // so the copied temp.js makes its folder in here too
fs.mkdirSync(work);
const files = [L, C, P, 'test-board.js', 'task.js', 'temp.js'];
function copy() { for (const f of files) fs.copyFileSync(path.join(__dirname, f), path.join(work, f)); }
const run = () => spawnSync(process.execPath, [path.join(work, 'test-board.js')], { encoding: 'utf8', timeout: 180000 });
let code = 0;
try {
  copy();
  const bad = mutants.filter(([f, from]) => fs.readFileSync(path.join(work, f), 'utf8').split(from).length !== 2);
  if (bad.length) { for (const m of bad) console.log(`anchor for "${m[3]}" not found exactly once in ${m[0]}: update this mutant`); code = 2; } else if (run().status !== 0) { console.log('the unmutated copy fails its tests, so the mutants prove nothing'); code = 2; } else {
    let survived = 0; let n = 0;
    for (const [f, from, to, label] of mutants) {
      if (only && !label.includes(only)) continue;
      copy(); n += 1;
      const file = path.join(work, f);
      fs.writeFileSync(file, fs.readFileSync(file, 'utf8').split(from).join(to));
      const killed = run().status !== 0;
      if (!killed) survived += 1;
      console.log(`${killed ? 'killed  ' : 'SURVIVED'} ${label}`);
    }
    console.log(survived ? `${survived} of ${n} mutants survived: the tests miss them` : `all ${n} mutants killed`);
    code = survived ? 1 : 0;
  }
} finally { fs.rmSync(base, { recursive: true, force: true }); }
process.exit(code);
