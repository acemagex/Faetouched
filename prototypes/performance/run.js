// Starts scratch clients one after another and keeps what each one measured. See README.md.
//
//   node run.js copy                                   make (or renew) the scratch copy of the game: mods, configs, scripts, options
//   node run.js <label> <scene file> [options] [+ <label> <scene file> [options]]...
//   node run.js watch <label> <hours>                  beside the author's own game: waits for it, logs free memory and the other
//                                                      programs until it ends, then copies its recording. Starts and stops nothing else.
//
//   --work <folder>      where the copy and the results live (env.js)
//   --world <name>       copy worlds/<name> into saves/ before the start (each run gets a fresh copy)
//   --keep <save>=<name> after the run, keep saves/<save> as worlds/<name>
//   --minutes <n>        stop this run's client after so long (default 12)
//   --drop <prefix>      leave out the mods whose file name starts so (may repeat)
//   --add <jar>          put this jar in; a jar of the same mod (same name up to the version) leaves (may repeat)
//   --overlay <folder>   copy this tree over the scratch game folder, e.g. <folder>/config/x.toml (may repeat)
//   --option <k>=<v>     change one line of options.txt (may repeat)
//   --jvm <argument>     one more Java argument (may repeat); --xms <MB>, --xmx <MB> replace the instance's heap sizes
//   --quiet <s>          wait at most so long for a quiet processor (default 180; 0: do not wait, a run that times nothing)
//   --jars <folder>      takes perfrecord.jar and perfdrive.jar from there instead of the work folder
//   --set <NAME>=<text>  replaces $NAME in the scene file (may repeat)
//   --sound on           leaves the author's volume. Without it every client is silent: a hidden one was heard on 2026-12-23
//   --beside <folder>    lets one other test client run beside this one: the one whose --work is that folder (neighbour.js). Only for
//                        the trial of two at once. In a client's turn the PC's line names the neighbour; a timed run has none
//   --visible            on the author's desktop, for a timed run with nobody at the PC. Without it nobody sees the client
//                        (tools/hidden-desktop.js), and it draws up to twice as many frames
//
// Every timed run belongs in a turn of the whole computer:
//   node tools/headless-test.js whole --what "..." --minutes 28 --wait 240 -- node prototypes/performance/run.js ...
// With FAETOUCHED_PERF_END (milliseconds since 1970) it starts no run that cannot be over by then, and ends one that is not.
// It never writes into the author's game, starts nothing while another game client runs, and closes its own client at once when
// the author starts theirs (Prism runs it as javaw.exe; ours is java.exe with -Dfaetouched.perf=<label>). Shipbreaker.exe counts too.
// Exit code 6: the author's game or another client runs or was opened, 7: a program too big to measure beside. Then no further run starts.
'use strict';
const fs = require('fs');
const os = require('os');
const path = require('path');
const { spawn, spawnSync } = require('child_process');
const env = require('./env.js');
const others = require('./others.js');
const { note, folder, neighbour } = require('./neighbour.js');
const { listJavaProcesses } = require(path.join(env.repo, 'tools/headless-test.js'));
const hidden = require(path.join(env.repo, 'tools/hidden-desktop.js'));

const args = process.argv.slice(2), work = env.work(), beside = folder(args, work, env.fail), isNeighbour = neighbour(beside);
const client = path.join(work, 'client'), pristine = path.join(work, 'pristine'), parked = path.join(work, 'parked');
const NEVER = /(^|[\\/])(web_server\.json|resourceful-config-web\.json|\.env[^\\/]*)$/; // these two hold logins: never copied, never read
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));
const clock = () => new Date().toLocaleTimeString('en-GB');
const isClient = (p) => /assetIndex|gameDir|org\.prismlauncher|forgeclient|neoforgeclient/i.test(p.cmd);
const mine = (p) => p.cmd.includes('-Dfaetouched.perf=');
// another program's name is only for trying "watch" out: a javaw.exe of ours would make other sessions close their clients
const GAME = process.env.FAETOUCHED_PERF_GAME || 'javaw.exe';
const authorPlays = () => (spawnSync('tasklist', ['/FI', 'IMAGENAME eq ' + GAME, '/NH'], { encoding: 'utf8' }).stdout || '').toLowerCase().includes(GAME);

// The line lets this one pass, since ShipCoop's test runs start it too; those never run while a flight holds the whole computer.
const GAMES = [GAME.toLowerCase(), 'shipbreaker.exe'];
/** The author's game that is open, or ''. It throws when Windows gives no list, so a failed look never reads as "none". */
const gameOpen = (list = others.processes()) => GAMES.find((g) => list.some((p) => p.name.toLowerCase() + '.exe' === g)) || '';

/** The lobby would start a second server beside the run and stand before its scene: a copy starts without it. A scene that wants it brings its own file with --overlay. */
function withoutCastle(file) {
  if (!fs.existsSync(file)) return;
  const text = fs.readFileSync(file, 'utf8'), off = text.replace(/^(\s*castle\s*=\s*)true\b/m, '$1false');
  if (!/^\s*castle\s*=\s*false\b/m.test(off)) env.fail(`${file} has no castle setting: the lobby may start beside the run`);
  fs.writeFileSync(file, off);
}

function copy() {
  if (listJavaProcesses().some((p) => mine(p) && !isNeighbour(p.pid))) env.fail('one of our clients is running');
  const game = path.join(env.main, 'minecraft');
  fs.mkdirSync(client, { recursive: true });
  fs.rmSync(pristine, { recursive: true, force: true });
  fs.mkdirSync(pristine, { recursive: true });
  fs.rmSync(parked, { recursive: true, force: true });
  const mods = path.join(client, 'mods');
  fs.mkdirSync(mods, { recursive: true });
  const want = fs.readdirSync(path.join(game, 'mods')).filter((f) => f.endsWith('.jar'));
  for (const f of fs.readdirSync(mods)) if (!want.includes(f)) fs.rmSync(path.join(mods, f));
  for (const f of want) {
    const from = path.join(game, 'mods', f), to = path.join(mods, f);
    if (!fs.existsSync(to) || fs.statSync(to).size !== fs.statSync(from).size) fs.copyFileSync(from, to);
  }
  for (const d of ['config', 'kubejs', 'defaultconfigs', 'ldlib2', 'shaderpacks', 'resourcepacks', 'datapacks', 'trees', 'easy_npc', 'moonlight-global-datapacks', 'options.txt']) {
    const from = path.join(game, d);
    if (fs.existsSync(from)) fs.cpSync(from, path.join(pristine, d), { recursive: true, filter: (s) => !NEVER.test(s) });
  }
  mute(path.join(pristine, 'options.txt'));
  withoutCastle(path.join(pristine, 'config', 'wicket-client.toml'));
  fs.writeFileSync(path.join(work, 'mods.txt'), want.join('\n') + '\n');
  console.log(`copied: ${want.length} mods, configs and scripts as they are on disk (${new Date().toISOString()})`);
}

/** The master volume at nothing, in a copy's options only. The game then does not start its sounds at all. */
function mute(file) {
  const lines = fs.readFileSync(file, 'utf8').split(/\r?\n/), key = 'soundCategory_master:';
  if (path.resolve(file).startsWith(path.resolve(env.main, 'minecraft') + path.sep)) env.fail('that is the author\'s own options.txt');
  if (lines.filter((l) => l.startsWith(key)).length !== 1) env.fail('no single line ' + key + ' in ' + file);
  fs.writeFileSync(file, lines.map((l) => (l.startsWith(key) ? key + '0.0' : l)).join('\n'));
}

function readOptions(argv) {
  const o = { label: argv[0], scene: argv[1], minutes: 12, quiet: 180, drop: [], add: [], overlay: [], option: [], jvm: [], set: [] };
  if (!o.label || !/^[\w.-]+$/.test(o.label) || !o.scene || !fs.existsSync(o.scene)) env.fail(`a run is <label> <scene file>, got: ${argv.join(' ')}`);
  for (let i = 2; i < argv.length; i += 2) {
    const k = argv[i].slice(2), v = argv[i + 1];
    if (!argv[i].startsWith('--') || v === undefined) env.fail(`unknown argument ${argv[i]}`);
    if (Array.isArray(o[k])) o[k].push(v);
    else if (['world', 'keep', 'minutes', 'quiet', 'xms', 'xmx', 'jars', 'sound'].includes(k)) o[k] = v;
    else if (k !== 'work') env.fail(`unknown option --${k}`);
  }
  return o;
}

/** The game's folder as the author's is, whatever the last run changed in it. */
function prepare(o) {
  const mods = path.join(client, 'mods');
  fs.mkdirSync(parked, { recursive: true });
  const list = fs.readFileSync(path.join(work, 'mods.txt'), 'utf8').split('\n').filter(Boolean);
  for (const f of fs.readdirSync(mods)) if (!list.includes(f)) fs.rmSync(path.join(mods, f));
  for (const f of fs.readdirSync(parked)) fs.renameSync(path.join(parked, f), path.join(mods, f));
  const out = [];
  const park = (f) => { fs.renameSync(path.join(mods, f), path.join(parked, f)); out.push('- ' + f); };
  for (const d of o.drop) {
    const hit = fs.readdirSync(mods).filter((f) => f.startsWith(d));
    if (hit.length !== 1) env.fail(`--drop ${d} matches ${hit.length} jars`);
    hit.forEach(park);
  }
  for (const j of o.add) {
    const stem = path.basename(j).replace(/-\d.*$/, '');
    fs.readdirSync(mods).filter((f) => f.replace(/-\d.*$/, '') === stem).forEach(park);
    fs.copyFileSync(j, path.join(mods, path.basename(j)));
    out.push('+ ' + path.basename(j));
  }
  for (const f of ['perfrecord.jar', 'perfdrive.jar']) fs.copyFileSync(path.join(o.jars || work, f), path.join(mods, f));
  const missing = list.filter((f) => !fs.existsSync(path.join(mods, f)) && !fs.existsSync(path.join(parked, f)));
  if (missing.length) env.fail(`the copy lacks ${missing.join(', ')}: node run.js copy`);

  for (const d of fs.readdirSync(client)) if (d !== 'mods') fs.rmSync(path.join(client, d), { recursive: true, force: true });
  fs.cpSync(pristine, client, { recursive: true });
  for (const d of o.overlay) { fs.cpSync(d, client, { recursive: true }); out.push('overlay ' + d); }
  if (o.option.length) {
    const f = path.join(client, 'options.txt');
    let t = fs.readFileSync(f, 'utf8');
    for (const kv of o.option) {
      const k = kv.slice(0, kv.indexOf('=')), v = kv.slice(kv.indexOf('=') + 1);
      if (t.split('\n').filter((l) => l.startsWith(k + ':')).length !== 1) env.fail(`options.txt has no line ${k}`);
      t = t.split(/\r?\n/).map((l) => (l.startsWith(k + ':') ? `${k}:${v}` : l)).join('\n');
      out.push('option ' + kv);
    }
    fs.writeFileSync(f, t);
  }
  if (o.sound !== 'on') { mute(path.join(client, 'options.txt')); out.push('muted'); }
  if (hidden.isHidden()) out.push('hidden desktop'); // conditions.js asks for it
  if (o.world) fs.cpSync(path.join(work, 'worlds', o.world), path.join(client, 'saves', o.world), { recursive: true });
  let scene = fs.readFileSync(o.scene, 'utf8');
  for (const kv of o.set) scene = scene.split('$' + kv.slice(0, kv.indexOf('='))).join(kv.slice(kv.indexOf('=') + 1));
  if (/\$[A-Z]/.test(scene)) env.fail(`the scene still holds ${/\$[A-Z]+/.exec(scene)[0]}: give it with --set`);
  fs.writeFileSync(path.join(client, 'probe.txt'), scene);
  for (const m of scene.matchAll(/^run (\S+)/gm)) fs.copyFileSync(path.join(path.dirname(o.scene), m[1]), path.join(client, m[1]));
  return out;
}

/** What Prism's own launcher hands to Java, from the installer and the metadata it downloaded. */
function commandLine(o) {
  const lib = env.libraries;
  // the version the author's instance is set to, so that an update of NeoForge needs no change here
  const { version } = JSON.parse(fs.readFileSync(path.join(env.main, 'mmc-pack.json'), 'utf8')).components.find((c) => c.uid === 'net.neoforged');
  if (!fs.existsSync(path.join(lib, 'net/neoforged/neoforge', version))) env.fail(`NeoForge ${version} is not in Prism's libraries: start the instance once`);
  const cache = path.join(work, `neoforge-version-${version}.json`);
  if (!fs.existsSync(cache)) {
    const r = spawnSync(path.join(env.jdk, 'bin/jar.exe'), ['xf', path.join(lib, `net/neoforged/neoforge/${version}/neoforge-${version}-installer.jar`), 'version.json'], { cwd: work });
    if (r.status !== 0) env.fail('could not read the installer\'s version.json');
    fs.renameSync(path.join(work, 'version.json'), cache);
  }
  const v = JSON.parse(fs.readFileSync(cache, 'utf8'));
  const cp = new Set(v.libraries.map((l) => `${lib}/${l.downloads.artifact.path}`.split('\\').join('/')));
  const base = lib.split('\\').join('/');
  for (const f of ['net.minecraft/1.21.1.json', 'org.lwjgl3/3.3.3.json']) {
    for (const l of JSON.parse(fs.readFileSync(path.join(env.prism, 'meta', f), 'utf8')).libraries) {
      if (l.rules && !l.rules.some((r) => r.action === 'allow' && (!r.os || r.os.name === 'windows'))) continue;
      if (!(l.downloads && l.downloads.artifact)) continue;
      const [g, n, ver, cl] = l.name.split(':');
      const dir = `${base}/${g.split('.').join('/')}/${n}/`;
      const p = `${dir}${ver}/${n}-${ver}${cl ? '-' + cl : ''}.jar`;
      if (fs.existsSync(p) && (cl || ![...cp].some((x) => x.startsWith(dir)))) cp.add(p);
    }
  }
  cp.add(`${base}/com/mojang/minecraft/1.21.1/minecraft-1.21.1-client.jar`);
  const sub = (s) => s.split('${library_directory}').join(base).split('${classpath_separator}').join(';').split('${version_name}').join('minecraft-1.21.1-client');
  return [`-Xms${o.xms || env.heapMin}m`, `-Xmx${o.xmx || env.heapMax}m`, ...env.jvmArgs, '-Dfaetouched.perf=' + o.label, '-Dfaetouched.perf.parent=' + process.pid, '-Xlog:gc*,safepoint:file=perf-gc.log:uptimenanos,level,tags:filecount=0',
    '-XX:FlightRecorderOptions=stackdepth=160', '-Xlog:jfr*=off', ...o.jvm, ...v.arguments.jvm.map(sub), '-cp', [...cp].join(';'), v.mainClass, ...v.arguments.game,
    '--username', 'PerfTest', '--version', '1.21.1', '--gameDir', client, '--assetsDir', path.join(env.prism, 'assets'), '--assetIndex', '17', '--uuid', '00000000000040008000000000000001',
    '--accessToken', '0', '--userType', 'legacy', '--versionType', 'release', '--width', '1920', '--height', '1080'];
}

const load = () => os.cpus().reduce((a, c) => { const t = Object.values(c.times).reduce((x, y) => x + y, 0); return [a[0] + t - c.times.idle, a[1] + t]; }, [0, 0]);
async function quiet(max) {
  const seen = [], start = Date.now();
  let last = load(), good = 0;
  while (Date.now() - start < max * 1000) {
    await sleep(5000);
    const now = load(), busy = 100 * (now[0] - last[0]) / (now[1] - last[1]);
    last = now;
    seen.push(Math.round(busy));
    good = busy < 25 ? good + 1 : 0;
    if (good >= 6) return { quiet: true, seen };
  }
  return { quiet: false, seen };
}

/** Every ten seconds, each program's share of the whole processor, so that a run another program disturbed can be told. */
function otherPrograms(file) {
  const ps = "while ($true) { $t = [DateTimeOffset]::UtcNow.ToUnixTimeMilliseconds(); (Get-Counter '\\Process(*)\\% Processor Time' -SampleInterval 2 -MaxSamples 1 -ErrorAction SilentlyContinue).CounterSamples | "
    + "Where-Object { $_.CookedValue -gt 5 } | Group-Object InstanceName | ForEach-Object { \"$t,$($_.Name),$([Math]::Round((($_.Group | Measure-Object CookedValue -Sum).Sum) / " + os.cpus().length + ", 1))\" }; Start-Sleep 8 }";
  return spawn('powershell.exe', ['-NoProfile', '-NonInteractive', '-Command', ps], { stdio: ['ignore', fs.openSync(file, 'w'), 'ignore'] });
}

/** Once a second, how the machine stands: threads that are ready but have no processor, idle time, reads from the page file. */
function machine(file) {
  // Java's own figure for the whole machine counts turbo speed as load, so it reads 100% long before the processors are all taken
  return spawn('typeperf.exe', ['\\System\\Processor Queue Length', '\\Processor(_Total)\\% Idle Time', '\\Memory\\Pages Input/sec', '\\Memory\\Available MBytes', '\\Memory\\Page Faults/sec',
    '\\Paging File(_Total)\\% Usage', '\\Memory\\Pages Output/sec', '\\Memory\\Committed Bytes', '-si', '1'], // new ones at the end: conditions.js reads by place
    { stdio: ['ignore', fs.openSync(file, 'w'), 'ignore'] });
}

/** When the turn ends (milliseconds since 1970), if whoever holds it said so: no run starts that cannot be over by then. */
const turnEnd = Number(process.env.FAETOUCHED_PERF_END) || Infinity;
const took = new Map(); // seconds the last run of a scene took, with everything around it

async function one(o) {
  const begun = Date.now(), needs = took.get(o.scene) || Number(o.minutes) * 60 * 0.8;
  if (begun + needs * 1000 > turnEnd) { console.log(`${clock()} ${o.label}: LEFT OUT, it needs about ${Math.round(needs)} s and the turn has ${Math.round((turnEnd - begun) / 1000)} s left`); return true; }
  if (gameOpen() || listJavaProcesses().some((p) => isClient(p) && !isNeighbour(p.pid))) { console.log(`${o.label}: NOT STARTED, a game client is running (${gameOpen() || 'java.exe'})`); process.exitCode = 6; return false; }
  // Windows' own desktop draws more than the limit while somebody looks on from afar: that spoils a timing, and no picture
  const large = others.big({ except: Number(o.quiet) > 0 ? [] : ['dwm'], allowed: isNeighbour });
  if (large.length) { console.log(`${o.label}: NOT STARTED, too big to measure beside: ${large.join('; ')}`); process.exitCode = 7; return false; }
  const changed = prepare(o);
  const out = path.join(work, 'runs', o.label);
  fs.rmSync(out, { recursive: true, force: true });
  fs.mkdirSync(out, { recursive: true });
  const q = Number(o.quiet) > 0 ? await quiet(Number(o.quiet)) : { quiet: null, seen: [] };
  if (gameOpen()) { console.log(`${o.label}: NOT STARTED, the author's game is running (${gameOpen()})`); process.exitCode = 6; return false; }
  console.log(`${clock()} ${o.label}: start (${q.quiet === null ? 'not timed' : q.quiet ? 'processor quiet' : 'PROCESSOR NOT QUIET'}; ${q.seen.join(' ')})${changed.length ? ' ' + changed.join(', ') : ''}`);
  const who = otherPrograms(path.join(out, 'programs.csv')), queue = machine(path.join(out, 'machine.csv'));
  const t0 = Date.now();
  const java = spawn(path.join(env.jdk, 'bin/java.exe'), commandLine(o), { cwd: client, stdio: ['ignore', fs.openSync(path.join(out, 'console.log'), 'w'), fs.openSync(path.join(out, 'stderr.log'), 'w')] });
  let why = '';
  const stop = (text) => { if (!why) { why = text; java.kill(); } };
  const guard = setInterval(() => { // one look at the list of programs answers both
    let list;
    try { list = others.processes(); } catch (e) { return; } // the next look comes in ten seconds
    if (gameOpen(list)) stop(`the author started the game (${gameOpen(list)})`);
    let opened = [];
    try { opened = others.big({ list, quick: true, mine: [java.pid], allowed: isNeighbour }); } catch (e) { return; }
    if (opened.length) stop('opened beside the run: ' + opened.join('; '));
  }, 10000);
  const timer = setTimeout(() => {
    spawnSync(path.join(env.jdk, 'bin/jstack.exe'), [String(java.pid)], { stdio: ['ignore', fs.openSync(path.join(out, 'jstack.txt'), 'w'), 'ignore'] });
    stop(`over ${o.minutes} minutes`);
  }, Number(o.minutes) * 60000);
  const last = turnEnd === Infinity ? null : setTimeout(() => stop('the turn is nearly over'), Math.max(0, turnEnd - Date.now()));
  process.on('exit', () => { java.kill(); who.kill(); queue.kill(); });
  const code = await new Promise((r) => java.on('exit', r));
  clearInterval(guard);
  clearTimeout(timer);
  clearTimeout(last);
  who.kill();
  queue.kill();
  const take = (from, to) => { if (fs.existsSync(path.join(client, from))) fs.cpSync(path.join(client, from), path.join(out, to || path.basename(from)), { recursive: true }); };
  // the recorder makes a folder for each start of the game, and this copy was started once
  const kept = path.join(client, 'local/perf');
  for (const d of fs.existsSync(kept) ? fs.readdirSync(kept) : []) take('local/perf/' + d, '.');
  ['perf-gc.log', 'perf-start.jfr', 'logs/latest.log', 'logs/debug.log', 'logs/kubejs', 'crash-reports', 'probe.txt'].forEach((f) => take(f));
  if (o.keep && !why && code === 0) {
    const [save, name] = o.keep.split('=');
    fs.rmSync(path.join(work, 'worlds', name), { recursive: true, force: true });
    fs.cpSync(path.join(client, 'saves', save), path.join(work, 'worlds', name), { recursive: true });
  }
  const log = fs.existsSync(path.join(out, 'latest.log')) ? fs.readFileSync(path.join(out, 'latest.log'), 'utf8').split(/\r?\n/) : [];
  const failed = log.filter((l) => l.includes('STEP FAILED'));
  const lost = [...new Set(log.map((l) => l.split('minecraft:item]: create:')[1]).filter(Boolean).map((l) => l.split(/[^a-z0-9_]/)[0]))]; // Create loses an item at some starts (fixes/docs/runtime-and-ui.md)
  fs.writeFileSync(path.join(out, 'run.json'), JSON.stringify({ label: o.label, scene: path.basename(o.scene), options: o, java: env.jvmArgs, changed, start: new Date(t0).toISOString(), seconds: Math.round((Date.now() - t0) / 1000),
    exit: code, stopped: why, quiet: q.quiet, before: q.seen, failed: failed.length, lost, stamp: fs.readFileSync(path.join(work, 'mods.txt'), 'utf8').split('\n').length - 1 }, null, 1));
  console.log(`${clock()} ${o.label}: exit ${code} after ${Math.round((Date.now() - t0) / 1000)} s${why ? ', STOPPED: ' + why : ''}, ${failed.length} failed steps${fs.existsSync(path.join(out, 'crash-reports')) ? ', CRASH REPORT' : ''}${lost.length ? ', CREATE LOST ' + lost.join(' ') : ''}`);
  failed.slice(0, 8).forEach((l) => console.log('   ' + l.slice(0, 260)));
  if (!why) took.set(o.scene, (Date.now() - begun) / 1000);
  const cut = /author/.test(why) ? 6 : /opened beside/.test(why) ? 7 : 0; // the same codes as for a run that was not started
  if (cut) process.exitCode = cut;
  return !cut;
}

/** The author plays with perfrecord.jar in their mods: the state of the computer beside it, since the jar only sees the game. */
async function watch(label, hours) {
  if (!/^[\w.-]+$/.test(label || '') || !(hours > 0 && hours <= 12)) env.fail('watch <label> <hours, at most 12>');
  const recordings = path.join(env.main, 'minecraft/local/perf'), list = () => (fs.existsSync(recordings) ? fs.readdirSync(recordings) : []);
  const before = new Set(list()), out = path.join(work, 'runs', label), end = Date.now() + hours * 3600000;
  if (fs.existsSync(out)) env.fail(`runs/${label} is there already`);
  console.log(`${clock()} waiting for the author's game, at most ${hours} h`);
  while (!authorPlays()) { if (Date.now() > end) { console.log('no game in that time'); return; } await sleep(5000); }
  fs.mkdirSync(out, { recursive: true });
  const who = otherPrograms(path.join(out, 'programs.csv')), queue = machine(path.join(out, 'machine.csv'));
  process.on('exit', () => { who.kill(); queue.kill(); });
  console.log(`${clock()} the author's game runs`);
  while (authorPlays() && Date.now() < end) await sleep(5000);
  who.kill();
  queue.kill();
  const made = list().filter((d) => !before.has(d));
  if (made.length) fs.cpSync(path.join(recordings, made[made.length - 1]), out, { recursive: true });
  console.log(`${clock()} over; ${made.length} new recording(s)${made.length ? ', copied to runs/' + label : ': was perfrecord.jar in the mods folder?'}`);
}

(async () => {
  const argv = args;
  if (argv[0] === 'copy') return copy();
  if (argv[0] === 'watch') return watch(argv[1], Number(argv[2] || 4));
  if (hidden.again(argv)) return;
  note(work);
  const runs = [[]];
  for (const a of argv) a === '+' ? runs.push([]) : runs[runs.length - 1].push(a);
  const all = runs.map(readOptions);
  for (const o of all) if (!(await one(o))) break;
})();
