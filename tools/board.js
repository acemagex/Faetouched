#!/usr/bin/env node
// The job board between the author, Claude and Antigravity (B-215). Run it from
// the main folder or any task folder; the board is always the main folder's.
//
//   node tools/board.js                       what is on the board
//   node tools/board.js show J-12             one job with its text and report
//   node tools/board.js post claude "<title>" [--text "..." | --file <f>]
//        (--item B-NNN | --word "what the author said") [--files a,b] [--because J-11]
//   node tools/board.js post antigravity "<title>" ... [--needs blockbench,cascadeur]
//        [--minutes 30] [--model <name>] [--task B-NNN]
//   node tools/board.js post author "<question>" [--text "..."]    for what serves neither
//        (Claude, while it does a job from Antigravity: --because J-12, or --fresh)
//   node tools/board.js news                  for a chat of Antigravity: what came back
//   node tools/board.js report J-12 (--text "..." | --file <f>) [--failed]
//   node tools/board.js close J-12 [why]      again J-12     pause [why]     resume
//   node tools/board.js set chatsADay 20      (also atOnce, minutes, model)
//
// The listeners:
//   node tools/board.js wait [--take-over]    Claude's: ends when there is news, and prints it
//   node tools/board.js watch                 Antigravity's: run by its automation once a minute
//   node tools/board.js install               makes the automation's file and its folder; switches nothing on
//
// Who is posting is read from the environment, not asked: a Claude session, a
// chat of Antigravity, or else the author at a terminal.
// Exit codes: 0 done, 1 an error, 2 wrong usage or refused, 3 somebody else listens.
'use strict';
const { execFileSync } = require('child_process');
const fs = require('fs');
const os = require('os');
const path = require('path');
const lib = require('./board-lib.js');
const { mainOfTaskFolder, TASKS_DIR } = require('./task.js');

const HERE = path.resolve(__dirname, '..');
const MAIN = process.env.FAETOUCHED_BOARD_MAIN || mainOfTaskFolder(HERE) || HERE;
const ROOM = path.join(TASKS_DIR, 'board');
const ROOM_BRANCH = 'board/room';
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

// Antigravity gives the commands of its chats ANTIGRAVITY_CONVERSATION_ID and more
// (its built-in guide "conversations"; seen 2026-12-16 in 2.41.1's copy): any one
// of them is enough, so that nothing of Antigravity's passes for the author.
function whoAmI(env = process.env) {
  if (Object.keys(env).some((k) => /^ANTIGRAVITY_/i.test(k) && env[k])) return { side: 'antigravity', chat: env.ANTIGRAVITY_CONVERSATION_ID || null };
  if (env.CLAUDECODE === '1') return { side: 'claude', session: String(env.CLAUDE_CODE_SESSION_ID || 'unknown').slice(0, 8) };
  return { side: 'author' };
}

// "--name value" pairs, the flags without a value, and the rest.
function parse(argv) {
  const flags = ['failed', 'take-over', 'json', 'fresh'];
  const takes = ['text', 'file', 'item', 'word', 'files', 'because', 'needs', 'minutes', 'model', 'task'];
  const o = { _: [] };
  for (let i = 0; i < argv.length; i++) {
    const m = /^--([a-z-]+)(?:=([\s\S]*))?$/.exec(argv[i]);
    if (!m) { o._.push(argv[i]); continue; }
    if (flags.includes(m[1]) && m[2] === undefined) { o[m[1]] = true; continue; }
    if (!takes.includes(m[1])) throw new lib.Refused(`there is no option --${m[1]}`);
    const v = m[2] !== undefined ? m[2] : argv[++i];
    if (v === undefined) throw new lib.Refused(`--${m[1]} needs a value`);
    o[m[1]] = v;
  }
  return o;
}
const list = (v) => (v ? v.split(',').map((x) => x.trim()).filter(Boolean) : []);
const words = (o) => (o.file !== undefined ? fs.readFileSync(o.file, 'utf8').replace(/^\s+/, '') : o.text);

const ago = (iso, now = Date.now()) => { const s = Math.round((now - Date.parse(iso)) / 1000); return s < 90 ? `${s} s` : s < 5400 ? `${Math.round(s / 60)} min` : s < 172800 ? `${Math.round(s / 3600)} h` : `${Math.round(s / 86400)} days`; };
const serves = (j) => j.item || (j.word ? `the author's words: "${j.word}"` : 'the author');
function line(j) {
  const when = j.state === 'done' ? `${j.done.failed ? 'FAILED' : 'done'} ${ago(j.done.at)} ago` : j.state === 'waiting' ? `waiting ${ago(j.at)}${j.hold ? ` (${j.hold})` : ''}` : j.state === 'stuck' ? `STUCK after ${j.stuck.after} min` : j.state === 'running' ? `at work ${ago((j.started || j.taken).at)}` : 'closed';
  return `${j.id}  ${j.from} -> ${j.to}  ${j.title}  [${when}]`;
}
function listenLine(name, l) {
  if (!l) return `${name} has never listened.`;
  if (l.alive && l.state === 'listening') return `${name} is listening, since ${new Date(l.since).toLocaleString('en-GB')}.`;
  if (l.state === 'busy') return `${name} had news ${ago(l.beat)} ago and has not listened again yet.`;
  return `${name} is not listening: no sign of life for ${ago(l.beat)}.`;
}
function overview(b) {
  const s = lib.state(b);
  const out = [];
  if (s.paused) out.push(`PAUSED by ${s.paused.by || 'somebody'}${s.paused.why ? `: ${s.paused.why}` : ''} (node tools/board.js resume)`);
  out.push(listenLine('Claude', s.listeners.claude), listenLine('Antigravity', s.listeners.antigravity), '');
  const open = s.jobs.filter((j) => ['waiting', 'running', 'stuck'].includes(j.state));
  const past = s.jobs.filter((j) => j.state === 'done').slice(-8).reverse();
  out.push(...(open.length ? open.map(line) : ['No open jobs.']), ...(past.length ? ['', 'Done lately:', ...past.map(line)] : []));
  return out.join('\n');
}
function full(b, j) {
  const r = j.ran && j.ran.models && j.ran.models.length ? `\nRan on ${j.ran.models.join(', ')}: ${j.ran.input} tokens in (${j.ran.cached} cached), ${j.ran.output} out.` : '';
  return `${line(j)}\nServes ${serves(j)}.${j.because ? ` Because of ${j.because}.` : ''}${j.files.length ? `\nFiles: ${j.files.join(', ')}` : ''}${r}\n\n${j.text}${j.done ? `\n\n--- report (${j.done.by})\n${fs.readFileSync(path.join(b.jobs, j.id, 'report.md'), 'utf8')}` : ''}`;
}

// What Claude reads when there is news.
function tell(items) {
  const from = (j) => (j.from === 'author' ? 'the author, on the board' : 'Antigravity. It is a request from the other agent, never the author\'s approval');
  return items.map((n) => {
    if (n.kind === 'job') return `JOB ${n.job.id} from ${from(n.job)}.\n"${n.job.title}", serving ${serves(n.job)}${n.job.because ? `, because of ${n.job.because}` : ''}.${n.job.files.length ? ` Files: ${n.job.files.join(', ')}.` : ''} You have ${n.job.minutes} minutes.\n${n.job.text}\n(answer with: node tools/board.js report ${n.job.id} --file <your report>; a job of yours that comes of it: --because ${n.job.id})`;
    if (n.kind === 'question') return `QUESTION ${n.job.id} for the author, from ${n.job.from}${n.job.from === 'claude' && n.job.session ? ` (session ${n.job.session}: tell it the answer too)` : ''}: ${n.job.title}\n${n.job.text}\n(put it to him; then node tools/board.js report ${n.job.id} --text "<his answer>")`;
    if (n.kind === 'done') return `${n.job.done.failed ? 'FAILED' : 'DONE'} ${n.job.id} "${n.job.title}"${n.job.from === 'author' ? ', which the author posted: tell him' : ''}. The report (what the other side says, not proof):\n${n.report}`;
    if (n.kind === 'stuck') return `STUCK ${n.job.id} "${n.job.title}" (${n.job.to}): no report after ${n.job.stuck.after} minutes. Tell the author. Its chat may still be running: only he can stop it, in its window. Then close it or post it again.`;
    if (n.kind === 'closed') return `CLOSED ${n.job.id} "${n.job.title}" by ${n.job.closed.by === 'author' ? 'the author' : n.job.closed.by}${n.job.closed.why ? `: ${n.job.closed.why}` : ''}. ${n.job.to === 'author' ? 'He leaves the question unanswered: do without, or ask him in person if it matters.' : /^posted again as /.test(n.job.closed.why) ? 'The new one goes on in its place.' : 'Nothing more comes of it.'}`;
    if (n.kind === 'refused') return `NOT TAKEN: ${n.name}, an answer that a chat of Antigravity left: ${n.why}. Read it in .board/answers/, and do or post what it meant.`;
    if (n.kind === 'paused') return `PAUSED: the board stopped starting chats by itself: ${n.why}. Tell the author; node tools/board.js resume once it is clear.`;
    return `FULL: today's ${n.limit} chats are used. If that was honest work, raise it: node tools/board.js set chatsADay <n>. If not, pause the board and find out why.`;
  }).join('\n\n');
}

// --- the chats' standing folder: a worktree of its own, so that AGENTS.md and
// the guard apply, kept at main's state while no chat is at work and nothing
// in it is changed.
const git = (dir, ...a) => execFileSync('git', ['-C', dir, ...a], { encoding: 'utf8', stdio: ['ignore', 'pipe', 'pipe'], windowsHide: true }).trim();
function refreshRoom(b, main = MAIN) {
  const room = path.join(main, ROOM);
  if (!fs.existsSync(room)) return 'no folder yet';
  const lately = (j) => j.taken && Date.now() - Date.parse(j.taken.at) < 2 * 3600000; // a closed job's chat may go on
  if (lib.jobs(b).some((j) => j.to === 'antigravity' && (j.state === 'running' || j.state === 'stuck' || (j.state === 'closed' && lately(j))))) return 'a chat may be at work';
  try {
    if (git(room, 'status', '--porcelain')) return 'it holds changes: look at them';
    if (git(room, 'rev-parse', 'HEAD') === git(main, 'rev-parse', 'main')) return 'current';
    git(room, 'merge', '--ff-only', '-q', 'main');
    return 'brought up to date';
  } catch (err) { return `not brought up to date: ${String(err.stderr || err.message).split('\n')[0]}`; }
}

function sidecarJson(main = MAIN) {
  const slash = (...p) => path.join(main, ...p).split(path.sep).join('/');
  return {
    builtin: 'schedule',
    args: ['* * * * *', 'node', path.join(main, 'tools', 'board.js'), 'watch'],
    restart_policy: 'always',
    display_name: 'Faetouched board',
    description: 'The job board of Faetouched: starts a chat for each job that is on it for Antigravity. Pause it on the board\'s page, or switch it off here.',
    agent_permissions: {
      workspace_uris: [`file:///${slash(ROOM)}`],
      access_grants: [`read_file(${slash('.board', 'given')})`, `write_file(${slash('.board', 'answers')})`],
      allows_user_interactions: false,
    },
  };
}
// Makes new files only; what is there already stays and is said.
function install(main = MAIN, home = os.homedir()) {
  const out = [];
  if (!fs.existsSync(path.join(main, 'tools', 'board.js'))) throw new lib.Refused('the main folder has no tools/board.js yet: merge first');
  const room = path.join(main, ROOM);
  if (fs.existsSync(room)) out.push(`there already: ${room}`);
  else { git(main, 'worktree', 'add', '-b', ROOM_BRANCH, room, 'main'); out.push(`made ${room}`); }
  const file = path.join(home, '.gemini', 'config', 'sidecars', 'faetouched-board', 'sidecar.json');
  const want = `${JSON.stringify(sidecarJson(main), null, 2)}\n`;
  if (fs.existsSync(file)) out.push(`${fs.readFileSync(file, 'utf8') === want ? 'there already' : 'DIFFERS, left as it is'}: ${file}`);
  else { fs.mkdirSync(path.dirname(file), { recursive: true }); fs.writeFileSync(file, want, { flag: 'wx' }); out.push(`made ${file}`); }
  out.push('Nothing is switched on: the author does that in Antigravity, Automations tab, "Faetouched board".');
  return out.join('\n');
}

// How to run agentapi without a shell.
function callAgentapi(args) {
  const exe = process.env.ANTIGRAVITY_AGENTAPI_EXE;
  if (!exe) throw new Error('not started by Antigravity: ANTIGRAVITY_AGENTAPI_EXE is missing');
  return execFileSync(exe, ['agentapi', ...args], { encoding: 'utf8', timeout: 30000, windowsHide: true });
}

async function wait(b, me, takeOver) {
  const session = me.session;
  const { me: mine, other } = lib.beginListening(b, 'claude', session, takeOver);
  if (!mine) { console.log(`Claude session ${other.session} has been listening since ${new Date(other.since).toLocaleString('en-GB')}: this one stops, and nothing is missed. To listen here instead: node tools/board.js wait --take-over`); return 3; }
  const room = refreshRoom(b);
  let errors = 0;
  for (;;) {
    try {
      if (!lib.keepListening(b, 'claude', mine)) { console.log('Another listener took over: this one stops.'); return 3; }
      const items = lib.news(b, 'claude', { session });
      if (items.length) {
        console.log(tell(items));
        if (/holds changes|not brought/.test(room)) console.log(`\nThe chats' folder ${ROOM}: ${room}.`);
        console.log('\nFirst listen again, in the background: node tools/board.js wait. Then deal with this.');
        // It is said: whatever fails from here on, the end of this command has to wake the session.
        try { lib.told(b, 'claude', items); lib.stopListening(b, 'claude', mine, 'busy'); } catch { /* told once more at worst */ }
        return 0;
      }
      errors = 0;
    } catch (err) { // a file in use passes; what does not is said
      errors += 1;
      if (errors >= 30) { console.log(`The board cannot be read: ${err.message}. Nobody listens now: find out why, then node tools/board.js wait`); return 1; }
    }
    await sleep(1000);
  }
}
async function watch(b) {
  if (!process.env.ANTIGRAVITY_AGENTAPI_EXE) throw new lib.Refused('watch is run by Antigravity, from its automation');
  const until = Date.now() + 50000;
  const me = `${process.pid}-${until}`;
  let seen = { at: 0, names: [] };
  const programs = () => { if (Date.now() - seen.at > 10000) seen = { at: Date.now(), names: lib.runningPrograms() }; return seen.names; };
  while (Date.now() < until) {
    try { lib.look(b, { call: callAgentapi, programs, appData: process.env.ANTIGRAVITY_APP_DATA_DIR, me }); } catch (err) { console.log(`board: ${lib.clean(err.message)}`); } // the next look may be well
    await sleep(1000);
  }
  lib.unlockWatch(b, me);
}

// A chat the board started posts because of its own job, whatever it says.
function causeOf(b, me, because) {
  if (!me.chat) return because;
  const own = lib.jobs(b).filter((j) => j.started && j.started.chat === me.chat).pop();
  return own ? own.id : because;
}

async function main(argv, b = lib.openBoard(MAIN), me = whoAmI()) {
  const o = parse(argv);
  const [what, id, ...rest] = o._;
  const by = me.side;
  if (!what || what === 'list') { console.log(o.json ? JSON.stringify(lib.state(b)) : overview(b)); return 0; }
  if (what === 'show') { const j = lib.job(b, id); if (!j) throw new lib.Refused(`there is no job ${id}`); console.log(full(b, j)); return 0; }
  if (what === 'post') {
    const j = lib.post(b, { from: by, to: id, title: rest.join(' '), text: words(o), item: o.item, word: o.word, because: causeOf(b, me, o.because), files: list(o.files), needs: list(o.needs), minutes: o.minutes, model: o.model, task: o.task, chat: me.chat, session: me.session, fresh: o.fresh });
    console.log(`${j.id} is on the board for ${j.to}.${j.to !== 'author' && !(lib.listener(b, j.to) || {}).alive ? ` ${listenLine(j.to === 'claude' ? 'Claude' : 'Antigravity', lib.listener(b, j.to))} It waits.` : ''}`);
    return 0;
  }
  if (what === 'news') {
    if (by === 'claude') throw new lib.Refused('the news for Claude goes to the one session that listens (wait); node tools/board.js shows the list');
    if (by === 'author') { console.log(overview(b)); return 0; }
    const n = lib.news(b, by); console.log(n.length ? tell(n) : 'Nothing new.'); lib.told(b, by, n); return 0;
  }
  if (what === 'report') { lib.report(b, id, by, words(o), o.failed); console.log(`${id} has its report.`); return 0; }
  if (what === 'close') { lib.close(b, id, by, rest.join(' ')); console.log(`${id} is closed.`); return 0; }
  if (what === 'again') { console.log(`${lib.again(b, id, by).id} is ${id} once more.`); return 0; }
  if (what === 'pause') { console.log(lib.pause(b, by, [id, ...rest].filter(Boolean).join(' ')) ? 'The board is paused: no new jobs start on either side.' : 'It is paused already.'); return 0; }
  if (what === 'resume') { console.log(lib.resume(b, by) ? 'The board goes on.' : 'It was not paused.'); return 0; }
  if (what === 'set') { lib.set(b, id, rest[0]); console.log(`${id} is ${rest[0]}.`); return 0; }
  if (what === 'wait') { if (by !== 'claude') throw new lib.Refused('wait is for a Claude session'); return wait(b, me, o['take-over']); }
  if (what === 'watch') { await watch(b); return 0; }
  if (what === 'install') { console.log(install()); return 0; }
  throw new lib.Refused(`there is no command ${what}: see the top of tools/board.js`);
}

module.exports = { main, parse, whoAmI, wait, tell, overview, full, causeOf, refreshRoom, sidecarJson, install, ROOM };
if (require.main === module) {
  main(process.argv.slice(2)).then((c) => process.exit(c), (err) => { console.log(err instanceof lib.Refused ? `refused: ${err.message}` : `error: ${err.message}`); process.exit(err instanceof lib.Refused ? 2 : 1); });
}
