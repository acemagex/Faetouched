// Plays test clients alone and two at a time, and keeps what each took. See README.md.
//
//   node run.js <results folder> <trials.json> <step>... [--note <text> | --ask <command>] [--least <GB>]
//                                                            a step is a trial's name, or two with a plus: door flight door+flight. The note
//                                                            stands in each row: what was different on the computer. --ask takes the first line
//                                                            that the command prints, asked anew before each step. --least: with less free
//                                                            memory than that for ten seconds, the second of a pair is ended: it doesn't fit
//   node run.js table <results folder>...                    one line for each run that was kept
//   node run.js watch <file.json> <minutes> [<clients>]      starts nothing: notes the memory beside test clients that others play
//                                                            in turns of their own, until so many (2) have begun and ended
//   node run.js memory <folder>                              what the memory logs in it say (gc-*.txt, perf-gc.log)
//
// trials.json names each trial: { "door": { "command": ["node", "prototypes/wicket-title/run.js", "door"], "work": "<its own folder>",
// "keep": ["run-door", "game/gc-*.txt"] } }. "env" adds to the environment; "keep" are files and folders under "work" to copy away (pictures stay behind).
// The command gets --work, and in a pair --beside with the other's folder (../performance/neighbour.js). "plain": true is for a command that
// is no client, such as a build: it gets neither, and its neighbour names nobody.
//
// Inside one turn of the whole computer, of at most 20 minutes:
//   node tools/headless-test.js whole --what "..." --minutes 20 -- node prototypes/two-clients/run.js ...
// Exit code 6: the author's game was opened, and no further step starts. 1: a run failed; the steps after it are still played.
'use strict';
const fs = require('fs');
const os = require('os');
const path = require('path');
const { spawn, spawnSync } = require('child_process');

const repo = path.resolve(__dirname, '../..'), GB = 2 ** 30;
const slots = require(path.join(repo, 'tools/headless-slots.js'));
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));
const clock = () => new Date().toLocaleTimeString('en-GB');
const fail = (text) => { console.error('FAILED: ' + text); process.exit(1); };
const asked = (command) => { const r = spawnSync(command, { shell: true, encoding: 'utf8', windowsHide: true }); return (r.stdout || '').split(/\r?\n/)[0].trim() || `no answer from: ${command}`; };
const load = () => os.cpus().reduce((a, c) => { const t = Object.values(c.times).reduce((x, y) => x + y, 0); return [a[0] + t - c.times.idle, a[1] + t]; }, [0, 0]);

/** Free memory twice a second, and the processors' and the graphics card's state, until it is told to end. */
function meter(file) {
  const out = fs.openSync(file, 'w'), card = { free: null, busy: null }, seen = { free: [], busy: [], cardFree: [], cardBusy: [] };
  // -lms: the same program says it again every second
  const smi = spawn('nvidia-smi', ['--query-gpu=memory.free,utilization.gpu', '--format=csv,noheader,nounits', '-lms', '1000'], { stdio: ['ignore', 'pipe', 'ignore'], windowsHide: true });
  smi.on('error', () => {}); // another card: its columns stay empty
  let rest = ''; // a line may come in two pieces, and the second alone read as "0 MB free"
  smi.stdout.on('data', (d) => {
    const lines = (rest + d).split('\n');
    rest = lines.pop();
    for (const l of lines) {
      const m = /^(\d+), (\d+)\s*$/.exec(l);
      if (m) { [card.free, card.busy] = [Number(m[1]), Number(m[2])]; seen.cardFree.push(card.free); seen.cardBusy.push(card.busy); }
    }
  });
  let last = load();
  fs.writeSync(out, 'ms,free_mb,processor_percent,card_free_mb,card_percent\n');
  const timer = setInterval(() => {
    const now = load(), busy = 100 * (now[0] - last[0]) / Math.max(1, now[1] - last[1]), free = os.freemem();
    last = now;
    seen.free.push(free / GB);
    seen.busy.push(busy);
    fs.writeSync(out, `${Date.now()},${Math.round(free / 2 ** 20)},${busy.toFixed(0)},${card.free ?? ''},${card.busy ?? ''}\n`);
  }, 500);
  process.once('exit', () => smi.kill());
  const mean = (a) => (a.length ? Math.round(a.reduce((x, y) => x + y, 0) / a.length) : null);
  return () => {
    clearInterval(timer);
    smi.kill();
    fs.closeSync(out);
    return { leastFreeGb: Math.min(...seen.free), processor: mean(seen.busy), fullSeconds: seen.busy.filter((b) => b > 95).length / 2, leastCardMb: seen.cardFree.length ? Math.min(...seen.cardFree) : null, card: mean(seen.cardBusy) };
  };
}

/** One runner from its start to its end. */
function start(name, trial, other, out) {
  const log = path.join(out, name + '.txt'), fd = fs.openSync(log, 'w');
  const args = [...trial.command.slice(1), ...(trial.plain ? [] : ['--work', trial.work, ...(other && !other.plain ? ['--beside', other.work] : [])])], begun = Date.now();
  const p = spawn(trial.command[0] === 'node' ? process.execPath : trial.command[0], args, { cwd: repo, env: { ...process.env, ...trial.env }, stdio: ['ignore', fd, fd], windowsHide: true });
  return { pid: p.pid, over: new Promise((done) => p.on('exit', (code) => { fs.closeSync(fd); done({ name, code, seconds: (Date.now() - begun) / 1000, log }); })) };
}

/** Ends the second of a pair, with all that it started, once less than `least` GB has been free for ten seconds. Gives a question: why it was ended. */
function guard(least, second) {
  let since = null, why = '';
  const timer = setInterval(() => {
    const free = os.freemem() / GB;
    if (free >= least) return void (since = null);
    since = since || Date.now();
    if (Date.now() - since < 10000) return;
    clearInterval(timer);
    why = `DOESN'T FIT: ${free.toFixed(1)} GB free, under ${least} for 10 s; ${second.name} was ended`;
    console.log(`${clock()} ${why}`);
    for (const p of slots.tree(slots.listProcesses(), [second.pid]).reverse()) try { process.kill(p.pid); } catch (e) { /* it is over already */ }
  }, 500);
  second.over.then(() => clearInterval(timer));
  return () => { clearInterval(timer); return why; };
}

function keep(name, trial, out) {
  if (trial.plain) return;
  const to = path.join(out, 'runs', name); // so that ../performance/analyze.js --work <out> reads it
  for (const k of trial.keep || []) {
    const from = path.join(trial.work, path.dirname(k)), [head, tail] = path.basename(k).split('*');
    for (const f of fs.existsSync(from) ? fs.readdirSync(from) : []) {
      if (tail === undefined ? f === head : f.startsWith(head) && f.endsWith(tail)) fs.cpSync(path.join(from, f), path.join(to, f), { recursive: true, filter: (x) => !/[\\/]shots$/.test(x) });
    }
  }
}

const ASKED = /System\.gc|Diagnostic Command|Heap Inspection|Heap Dump/; // somebody wanted these: the trial itself, or a mod
/** What Java's own log says of a client's memory: the most its heap held, the longest stop, and each full clean-up with its cause. */
function memoryOf(folder) {
  const logs = fs.existsSync(folder) ? fs.readdirSync(folder).filter((f) => /^(gc-.*\.txt|perf-gc\.log)$/.test(f)) : [], got = { heapMb: 0, longestMs: 0, fullAsked: 0, fullOwn: [] };
  for (const f of logs) for (const m of fs.readFileSync(path.join(folder, f), 'utf8').matchAll(/ Pause ([A-Z]\w+)([^\r\n]*?) (\d+)M->\d+M\(\d+M\) ([\d.]+)ms/g)) {
    got.heapMb = Math.max(got.heapMb, Number(m[3]));
    if (m[1] === 'Full' && ASKED.test(m[2])) got.fullAsked++; // its length is the trial's own doing
    else got.longestMs = Math.max(got.longestMs, Number(m[4]));
    if (m[1] === 'Full' && !ASKED.test(m[2])) got.fullOwn.push(`${m[2].trim()} ${m[4]} ms`);
  }
  return logs.length ? got : null;
}

async function step(results, trials, text, note, least) {
  const names = text.split('+'), n = fs.readdirSync(results).filter((d) => d.replace(/^\d+-/, '') === text).length + 1;
  const all = fs.readdirSync(results).filter((d) => /^\d+-/.test(d)).length + 1, out = path.join(results, `${String(all).padStart(2, '0')}-${text}`);
  fs.mkdirSync(out);
  const free = os.freemem() / GB, end = meter(path.join(out, 'meter.csv')), begun = Date.now();
  console.log(`${clock()} ${text}, time ${n}: start, ${free.toFixed(1)} GB free`);
  const begunRuns = names.map((name) => ({ name, ...start(name, trials[name], names.length > 1 ? trials[names.find((x) => x !== name)] : null, out) })), why = least && names.length > 1 ? guard(least, begunRuns[1]) : () => '';
  const runs = await Promise.all(begunRuns.map((r) => r.over)), ended = why();
  const seconds = (Date.now() - begun) / 1000, m = end();
  for (const r of runs) keep(r.name, trials[r.name], out);
  const line = { step: text, time: n, note, at: new Date(begun).toISOString(), freeGb: free, ...m, ...(ended ? { ended } : {}), seconds, runs: runs.map(({ log, ...r }) => ({ ...r, ...verdict(fs.readFileSync(log, 'utf8')), memory: memoryOf(path.join(out, 'runs', r.name)) })) };
  fs.writeFileSync(path.join(out, 'step.json'), JSON.stringify(line, null, 1));
  console.log(`${clock()} ${row(line)}`);
  return runs.some((r) => r.code === 6) ? 6 : runs.some((r) => r.code) ? 1 : 0;
}

/** What a runner said of itself: wicket-title counts its facts, performance/run.js its failed steps. */
function verdict(text) {
  const facts = [...text.matchAll(/^(\d+) of (\d+) facts hold, (played to its end|NOT PLAYED TO ITS END)/gm)].map((m) => `${m[1]}/${m[2]}${m[3].startsWith('NOT') ? ' NOT TO ITS END' : ''}`);
  const steps = [...text.matchAll(/: exit (\S+) after (\d+) s(.*?), (\d+) failed steps(.*)$/gm)].map((m) => `exit ${m[1]}, ${m[4]} failed${m[3]}${m[5]}`);
  const built = [...text.matchAll(/^BUILD (SUCCESSFUL|FAILED) in .*$/gm)].map((m) => m[0]);
  return { verdict: [...facts, ...steps, ...built].join('; ') || text.split(/\r?\n/).filter(Boolean).slice(-1).join('').slice(0, 200) || 'nothing said', failed: [...text.matchAll(/^FAIL (.*)$/gm)].map((m) => m[1].slice(0, 300)), played: [...text.matchAll(/^\S+: exit \S+ after (\d+) s/gm), ...text.matchAll(/ \S+: exit \S+ after (\d+) s/g)].map((m) => Number(m[1])) };
}
const row = (l) => `${l.step}, time ${l.time}${l.note ? ` (${l.note})` : ''}: ${l.seconds.toFixed(0)} s; free ${l.freeGb.toFixed(1)} -> ${l.leastFreeGb.toFixed(1)} GB at the least; card ${l.leastCardMb ?? '?'} MB free at the least, ${l.card ?? '?'}% busy; processors ${l.processor}% busy, full for ${l.fullSeconds} s; ${l.ended ? `${l.ended}; ` : ''}`
  + l.runs.map((r) => `${r.name}: exit ${r.code}, ${r.seconds.toFixed(0)} s, ${r.verdict}${r.failed.length ? `, FAILED: ${r.failed.join(' | ')}` : ''}${r.memory ? `, heap ${r.memory.heapMb} MB at the most, longest stop ${r.memory.longestMs.toFixed(0)} ms, full clean-ups ${r.memory.fullOwn.length} of Java's own accord${r.memory.fullOwn.length ? ` (${r.memory.fullOwn.slice(0, 3).join('; ')})` : ''}, ${r.memory.fullAsked} asked for` : ''}`).join('; ');

function table(folders) {
  for (const f of folders) for (const d of fs.readdirSync(f).sort()) {
    const file = path.join(f, d, 'step.json');
    console.log(fs.existsSync(file) ? row(JSON.parse(fs.readFileSync(file, 'utf8'))) : `${d}: cut off`);
  }
}

/** Clients of other sessions, each in a client's turn: who played when, what each took of the free memory, and the least with one and with both. */
async function watch(file, minutes, clients) {
  if (!file || !(minutes > 0) || !(clients > 0)) fail('run.js watch <file.json> <minutes> [<clients>]');
  const scratch = path.join(os.homedir(), 'faetouched-headless'), until = Date.now() + minutes * 60000, seen = new Map(), least = {};
  let end = null, free = os.freemem() / GB, looked = 0;
  const save = (more) => fs.writeFileSync(file, JSON.stringify({ clients: [...seen.values()], leastFreeGb: least, ...more }, null, 1)); // as it goes: a watcher may be ended
  while (Date.now() < until) {
    const before = free, turns = slots.clientTurns(slots.locksNow(scratch)).filter((l) => slots.pidAlive(l.toolPid));
    free = os.freemem() / GB;
    for (const l of turns) {
      const c = seen.get(l.whole) || { what: l.what, asked: l.client.gb, from: l.started, freeGb: before, leastGb: free, javaGb: 0, beside: 0 };
      if (!seen.has(l.whole)) console.log(`${clock()} starts beside ${turns.length - 1}: ${l.what}, ${before.toFixed(1)} GB free`);
      seen.set(l.whole, { ...c, pid: l.toolPid, leastGb: Math.min(c.leastGb, free), beside: Math.max(c.beside, turns.length - 1), to: new Date().toISOString() });
    }
    if (turns.length) {
      end = end || meter(file.replace(/(\.json)?$/, '.csv'));
      least[turns.length] = Math.min(least[turns.length] ?? Infinity, free);
      if (Date.now() - looked > 15000) { // what its programs of Java hold themselves: less than the free memory loses, since the picture's driver holds some too
        looked = Date.now();
        try { const list = slots.listProcesses(); for (const c of seen.values()) c.javaGb = Math.max(c.javaGb, slots.treeGb(list, [c.pid])); } catch (e) { /* the next look comes */ }
      }
      save();
    } else if (seen.size >= clients) break;
    await sleep(1000);
  }
  save(end ? { all: end() } : {});
  for (const c of seen.values()) console.log(`${c.what}: asked for ${c.asked} GB; free ${c.freeGb.toFixed(1)} -> ${c.leastGb.toFixed(1)}, so ${(c.freeGb - c.leastGb).toFixed(1)} GB; Java alone ${c.javaGb.toFixed(1)}; ${c.beside ? 'beside another' : 'alone'}; ${Math.round((Date.parse(c.to) - Date.parse(c.from)) / 1000)} s`);
  process.exit(seen.size ? 0 : 3); // 3: nobody played
}

(async () => {
  const argv = process.argv.slice(2), take = (k) => { const i = argv.indexOf(k); return i < 0 ? '' : argv.splice(i, 2)[1] || fail(`${k} wants a text`); }, text = take('--note'), ask = take('--ask'), least = Number(take('--least') || 0);
  const [first, file, ...steps] = argv;
  if (first === 'memory') return console.log(memoryOf(file));
  if (first === 'watch') return watch(file && path.resolve(file), Number(steps[0]), Number(steps[1] || 2));
  if (first === 'table') return table([file, ...steps].filter(Boolean));
  if (!first || !file || !steps.length) fail('run.js <results folder> <trials.json> <step>...');
  if (!(least >= 0)) fail('--least wants GB');
  const trials = JSON.parse(fs.readFileSync(file, 'utf8')), results = path.resolve(first);
  for (const s of steps) {
    const names = s.split('+');
    if (names.length > 2 || names.some((n) => !trials[n])) fail(`${s} is no step: ${Object.keys(trials).join(', ')}, or two of them with a plus`);
    if (names.length === 2 && !names.some((n) => trials[n].plain) && path.resolve(trials[names[0]].work) === path.resolve(trials[names[1]].work)) fail(`${s}: each needs a work folder of its own`);
  }
  fs.mkdirSync(results, { recursive: true });
  let code = 0;
  for (const s of steps) {
    const c = await step(results, trials, s, ask ? asked(ask) : text, least);
    if (c === 6) { console.log('no further step: a game is open'); process.exit(6); }
    code = code || c;
    await sleep(5000);
  }
  process.exit(code);
})();
