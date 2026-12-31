// The door between two living sessions: a lobby on a server of its own, a save beside it in the game. See README.md.
//
//   node run.js build    compile the test mod only (in a build slot)
//   node run.js          compile, start the lobby's server and a hidden client, play the scene, judge it
//   node run.js pack     the same with a copy of the whole pack, in three starts of the game: one makes the test save (kept for the
//                        next time), one opens it alone, one plays the scene with a lobby that has the pack's mods too
//     --heap <GB>        the client's heap (default: 6, or 5 if the memory leaves no room for more)
//     --only-scene       leave the first two starts out if their results are there
//
//   --work <folder>      results and the small game folder (default ~/faetouched-lobby-door)
//   --visible            on the author's desktop. Without it nobody sees the client (tools/hidden-desktop.js)
//
// It needs a turn of the whole computer (--minutes 50 for the pack):
//   node tools/line.js add --what "..." -- node tools/headless-test.js whole --minutes 25 -- node prototypes/lobby-door/run.js
// The lobby's server is a bare one of tools/headless-test.js. Nothing is written into the author's game, and only worlds this
// script makes are opened. Exit code 6: the author's game or another client runs; 7: too little free memory.
'use strict';
const fs = require('fs');
const os = require('os');
const path = require('path');
const { spawn, spawnSync } = require('child_process');
const env = require('../performance/env.js');
const { listJavaProcesses } = require(path.join(env.repo, 'tools/headless-test.js'));
const { withBuildSlot } = require(path.join(env.repo, 'tools/headless-slots.js'));
const hidden = require(path.join(env.repo, 'tools/hidden-desktop.js'));

const argv = process.argv.slice(2);
if (argv[0] !== 'build' && hidden.again(argv)) return;
const at = argv.indexOf('--work');
const work = path.resolve(at < 0 ? path.join(os.homedir(), 'faetouched-lobby-door') : argv[at + 1] || env.fail('--work wants a folder'));
if (work.startsWith(path.join(env.main, 'minecraft'))) env.fail('the work folder may not be inside the game');
const smallGame = path.join(work, 'game'), shared = path.join(work, 'shared');
const PACK = argv.includes('pack');
const LOBBY_GB = PACK ? 3 : 1; // the heap of the lobby's server
const MINUTES = PACK ? 25 : 12;
const slash = (p) => p.split(path.sep).join('/');
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

function packJar(start) {
  const hit = fs.readdirSync(path.join(env.main, 'minecraft/mods')).filter((f) => f.startsWith(start) && f.endsWith('.jar'));
  if (hit.length !== 1) env.fail(`${hit.length} jars in the pack start with ${start}`);
  return path.join(env.main, 'minecraft/mods', hit[0]);
}
const portals = packJar('immersive_portals-'), cloth = packJar('cloth-config-'), sodium = packJar('sodium-neoforge-'), fixes = packJar('faetouched_fixes-');

function build() {
  const artifacts = path.join(env.main, 'suite/heddle/build/moddev/artifacts');
  const merged = fs.existsSync(artifacts) && fs.readdirSync(artifacts).find((f) => f.endsWith('-merged.jar'));
  if (!merged) env.fail(`no *-merged.jar in ${artifacts}: run "node tools/suite.js gradle :heddle:compileJava" in the main checkout first`);
  // exactly the libraries the game starts with: Prism's folder holds several versions, and an older one compiles and then breaks in the game
  const cp = [path.join(artifacts, merged), portals, ...classPath().jars.filter((j) => !/minecraft-1\.21\.1-client\.jar$/.test(j) && fs.existsSync(j))];
  const src = path.join(__dirname, 'mod/src'), out = path.join(work, 'classes'), args = path.join(work, 'javac.args'), jar = path.join(work, 'lobbydoor.jar');
  const files = fs.readdirSync(src, { recursive: true }).filter((f) => f.endsWith('.java'));
  fs.rmSync(out, { recursive: true, force: true });
  fs.mkdirSync(out, { recursive: true });
  fs.writeFileSync(args, ['-proc:none', '-nowarn', '-Xmaxerrs', '60', '--release', '21', '-d', `"${slash(out)}"`, '-sourcepath', `"${slash(src)}"`, '-cp', `"${cp.map(slash).join(';')}"`, ...files.map((f) => `"${slash(path.join(src, f))}"`)].join('\n'));
  let r = spawnSync(path.join(env.jdk, 'bin/javac.exe'), ['@' + args], { encoding: 'utf8' });
  if (r.status !== 0) env.fail('javac failed\n' + String(r.stderr || r.error).slice(0, 12000));
  fs.cpSync(path.join(__dirname, 'mod/res'), out, { recursive: true });
  r = spawnSync(path.join(env.jdk, 'bin/jar.exe'), ['--create', '--file', jar, '-C', out, '.'], { encoding: 'utf8' });
  if (r.status !== 0) env.fail('jar failed\n' + r.stderr);
  console.log('built ' + jar);
  return jar;
}

/** A fresh game folder: only these mods, silent, asking nobody anything. */
function prepare(mods) {
  const game = smallGame;
  for (const d of [game, shared]) fs.rmSync(d, { recursive: true, force: true });
  for (const d of [path.join(game, 'mods'), path.join(game, 'config'), shared]) fs.mkdirSync(d, { recursive: true });
  for (const j of mods) fs.copyFileSync(j, path.join(game, 'mods', path.basename(j)));
  fs.writeFileSync(path.join(game, 'options.txt'), ['version:3955', 'soundCategory_master:0.0', 'onboardAccessibility:false', 'tutorialStep:none', 'skipMultiplayerWarning:true', 'joinedFirstServer:true',
    'pauseOnLostFocus:false', 'narrator:0', 'fullscreen:false', 'renderDistance:10', 'simulationDistance:6', 'maxFps:260', 'enableVsync:false', ''].join('\n'));
  fs.writeFileSync(path.join(game, 'config/immersive_portals.json'), JSON.stringify({ checkModInfoFromInternet: false, enableUpdateNotification: false, initialScreenShown: true }, null, 2));
}

/** The whole pack as the author has it on the disk, copied by the script that never takes a file with a login along. */
function copyPack() {
  const r = spawnSync(process.execPath, [path.join(env.repo, 'prototypes/performance/run.js'), 'copy', '--work', path.join(work, 'pack')], { stdio: 'inherit' });
  if (r.status !== 0) env.fail('the pack was not copied');
  // Wicket would stand in front of the title this trial waits for, and the trial brings a lobby of its own
  const mods = path.join(work, 'pack/client/mods');
  for (const f of fs.readdirSync(mods)) if (/^wicket-.*\.jar$/.test(f)) fs.rmSync(path.join(mods, f));
}

/** A fresh game folder of the pack: its mods and ours, its settings, silent, without shaders until the scene switches them on. */
function preparePack(test, saves) {
  const pack = path.join(work, 'pack/client'), pristine = path.join(work, 'pack/pristine');
  for (const d of fs.readdirSync(pack)) if (d !== 'mods') fs.rmSync(path.join(pack, d), { recursive: true, force: true });
  fs.cpSync(pristine, pack, { recursive: true });
  fs.copyFileSync(test, path.join(pack, 'mods', path.basename(test)));
  const iris = path.join(pack, 'config/iris.properties'), set = fs.readFileSync(iris, 'utf8');
  if (!/^enableShaders=/m.test(set)) env.fail('iris.properties has no enableShaders');
  fs.writeFileSync(iris, set.replace(/^enableShaders=.*$/m, 'enableShaders=false'));
  if (!/^soundCategory_master:0\.0\r?$/m.test(fs.readFileSync(path.join(pack, 'options.txt'), 'utf8'))) env.fail('the copy is not muted');
  for (const s of saves) fs.cpSync(path.join(work, 'pack/source'), path.join(pack, 'saves', s), { recursive: true, filter: (f) => path.basename(f) !== 'session.lock' });
  return pack;
}

/** The jars for the lobby's server, in a folder of links to the copy. headless-test.js leaves the client's own out by Prism's records. */
function lobbyMods(test) {
  const from = path.join(work, 'pack/client/mods'), to = path.join(work, 'pack/servermods'), records = path.join(env.main, 'minecraft/mods/.index');
  fs.rmSync(to, { recursive: true, force: true });
  fs.mkdirSync(to, { recursive: true });
  for (const f of fs.readdirSync(from)) if (f.endsWith('.jar') && f !== path.basename(test)) fs.linkSync(path.join(from, f), path.join(to, f));
  // JEI registers names that the game has, so the lobby needs them; without its record it counts as a mod for both sides
  fs.cpSync(records, path.join(to, '.index'), { recursive: true, filter: (f) => path.basename(f) !== 'jei.pw.toml' });
  return to;
}

/** A pack folder for the lobby's server whose files are the game's own copy: the author's folder may be updated while the trial runs. */
function lobbyPack() {
  const to = path.join(work, 'pack/both');
  fs.mkdirSync(to, { recursive: true });
  fs.copyFileSync(path.join(env.main, 'mmc-pack.json'), path.join(to, 'mmc-pack.json'));
  if (!fs.existsSync(path.join(to, 'minecraft'))) fs.symlinkSync(path.join(work, 'pack/pristine'), path.join(to, 'minecraft'), 'junction');
  return to;
}

/** Multiblocked2 makes blocks out of files, and the tool copies only the committed ones: a machine behind a gate is in the game, and its server would lack it. */
function lobbyMachines() {
  const to = path.join(work, 'pack/machines'), files = 'ldlib2/assets/mbd2';
  fs.rmSync(to, { recursive: true, force: true });
  fs.cpSync(path.join(work, 'pack/pristine', files), path.join(to, files), { recursive: true });
  return to;
}

/** The libraries of the game and its loader, from the installer and the metadata Prism downloaded. */
function classPath() {
  const { version } = JSON.parse(fs.readFileSync(path.join(env.main, 'mmc-pack.json'), 'utf8')).components.find((c) => c.uid === 'net.neoforged');
  const base = slash(env.libraries), forge = path.join(env.libraries, 'net/neoforged/neoforge', version);
  fs.rmSync(path.join(work, 'version.json'), { force: true });
  spawnSync(path.join(env.jdk, 'bin/jar.exe'), ['xf', path.join(forge, `neoforge-${version}-installer.jar`), 'version.json'], { cwd: work });
  if (!fs.existsSync(path.join(work, 'version.json'))) env.fail(`could not read version.json from the installer of NeoForge ${version}`);
  const v = JSON.parse(fs.readFileSync(path.join(work, 'version.json'), 'utf8'));
  const cp = new Set(v.libraries.map((l) => `${base}/${l.downloads.artifact.path}`));
  for (const f of ['net.minecraft/1.21.1.json', 'org.lwjgl3/3.3.3.json']) {
    for (const l of JSON.parse(fs.readFileSync(path.join(env.prism, 'meta', f), 'utf8')).libraries) {
      if (l.rules && !l.rules.some((x) => x.action === 'allow' && (!x.os || x.os.name === 'windows'))) continue;
      if (!(l.downloads && l.downloads.artifact)) continue;
      const [g, n, ver, cl] = l.name.split(':'), dir = `${base}/${g.split('.').join('/')}/${n}/`;
      const p = `${dir}${ver}/${n}-${ver}${cl ? '-' + cl : ''}.jar`;
      if (fs.existsSync(p) && (cl || ![...cp].some((x) => x.startsWith(dir)))) cp.add(p);
    }
  }
  cp.add(`${base}/com/mojang/minecraft/1.21.1/minecraft-1.21.1-client.jar`);
  return { v, base, jars: [...cp] };
}

/** What Prism's launcher hands to Java. No account is read: an offline test name. */
function commandLine(scene, folder, heapMb) {
  const { v, base, jars } = classPath();
  const sub = (s) => s.split('${library_directory}').join(base).split('${classpath_separator}').join(';').split('${version_name}').join('minecraft-1.21.1-client');
  return ['-Xms512m', `-Xmx${heapMb}m`, ...(PACK ? env.jvmArgs : []), '-Dlobbydoor.scene=' + scene, ...v.arguments.jvm.map(sub), '-cp', jars.join(';'), v.mainClass, ...v.arguments.game,
    '--username', 'LobbyTest', '--version', '1.21.1', '--gameDir', folder, '--assetsDir', path.join(env.prism, 'assets'), '--assetIndex', '17', '--uuid', '00000000000040008000000000000001',
    '--accessToken', '0', '--userType', 'legacy', '--versionType', 'release', '--width', '1280', '--height', '720'];
}

// Prism runs the author's game as javaw.exe; ours is java.exe
const authorPlays = () => (spawnSync('tasklist', ['/FI', 'IMAGENAME eq javaw.exe', '/NH'], { encoding: 'utf8' }).stdout || '').toLowerCase().includes('javaw.exe');
const otherClient = () => listJavaProcesses().some((p) => /assetIndex|org\.prismlauncher|forgeclient|neoforgeclient/i.test(p.cmd));

/** scene: "true" is the small run; "prepare", "cold" and "pack" are the pack's three. Only the first and the last have a lobby. */
async function play(test, scene, saves = []) {
  const withLobby = scene === 'true' || scene === 'pack', game = PACK ? path.join(work, 'pack/client') : smallGame;
  if (authorPlays() || otherClient()) { console.log('NOT STARTED, a game client is running'); process.exit(6); }
  const free = os.freemem() / 2 ** 30;
  const asked = argv.indexOf('--heap') < 0 ? 0 : Number(argv[argv.indexOf('--heap') + 1]) * 1000;
  // beside the client's heap: what Java takes outside it (3 with the pack), the lobby (3.2 with the pack), the rest to spare
  const beside = !PACK ? 5 : withLobby ? 7 : 4, least = PACK ? 5000 : 3000;
  const heapMb = asked || (PACK ? Math.min(env.heapMax, 6000, Math.floor(free - beside) * 1000) : 3000);
  // a heap that large may stay half empty: started all the same, and ended early when it doesn't
  const large = heapMb > 8000, wants = large ? 13 : heapMb / 1000 + beside;
  if (heapMb < least || free < wants) { console.log(`NOT STARTED, ${free.toFixed(1)} GB free, wants ${large ? wants : Math.max(heapMb, least) / 1000 + beside}`); process.exit(7); }
  console.log(`${scene}: ${free.toFixed(1)} GB free, heap ${heapMb} MB`);
  fs.rmSync(shared, { recursive: true, force: true });
  if (PACK) preparePack(test, saves); else prepare([portals, cloth, sodium, fixes, test]); // without our fixes Immersive Portals stops the game beside this Sodium
  fs.mkdirSync(shared, { recursive: true });
  const out = path.join(work, PACK ? 'pack/run-' + scene : 'run'), begun = Date.now();
  fs.rmSync(out, { recursive: true, force: true });
  fs.mkdirSync(out, { recursive: true });
  const log = (n) => fs.openSync(path.join(out, n), 'w');
  const kids = [];
  process.on('exit', () => kids.forEach((k) => k.exitCode === null && k.kill()));
  const childEnv = { ...process.env, LOBBYDOOR_DIR: shared, LOBBYDOOR_PACK: PACK ? 'yes' : 'no' };

  const commands = path.join(work, 'lobby-commands.json');
  fs.writeFileSync(commands, JSON.stringify([{ cmd: 'list', waitFor: 'LOBBY OVER', timeoutMin: MINUTES + 3 }]));
  const lobbyLog = path.join(out, 'lobby.log');
  const kind = PACK ? ['--tier', 'full', '--mods', withLobby ? lobbyMods(test) : '', '--pack', lobbyPack(), '--overlay', lobbyMachines(), '--java', path.join(env.jdk, 'bin/java.exe'), '--working-tree', '--flat', '--memory', String(LOBBY_GB), '--wait', '1', '--jvm-prop', 'unium.leadOnServer=false', '--extra-mod', test]
    : ['--bare', '--extra-mod', test, '--extra-mod', portals, '--extra-mod', cloth, '--extra-mod', fixes];
  let lobbyEnded = !withLobby;
  if (withLobby) {
    const lobby = spawn(process.execPath, [path.join(env.repo, 'tools/headless-test.js'), 'run', ...kind, '--commands', commands, '--timeout', String(MINUTES + 5)],
      { env: childEnv, stdio: ['ignore', fs.openSync(lobbyLog, 'w'), fs.openSync(path.join(out, 'lobby-errors.log'), 'w')] });
    lobby.on('exit', () => { lobbyEnded = true; });
  }
  // told to stop and left to it: killing the tool would leave its server behind
  const lobbyOver = async () => {
    fs.writeFileSync(path.join(shared, 'stop.txt'), '');
    for (let i = 0; i < 90 && !lobbyEnded; i++) await sleep(1000);
    if (!lobbyEnded) console.log("THE LOBBY'S SERVER IS STILL THERE, pid file: " + path.join(shared, 'pid.txt'));
  };
  // the pack's lobby waits for the game's numbers, so the game has to start beside it
  while (withLobby && !fs.existsSync(path.join(shared, PACK ? 'waits.txt' : 'port.txt'))) {
    if (lobbyEnded || Date.now() - begun > 6 * 60000) { await lobbyOver(); env.fail('the lobby never stood:\n' + fs.readFileSync(lobbyLog, 'utf8').slice(-3000)); }
    await sleep(500);
  }
  if (withLobby) console.log(`the lobby ${PACK ? 'waited for the numbers' : 'stood'} after ${Math.round((Date.now() - begun) / 1000)} s`);

  const java = spawn(path.join(env.jdk, 'bin/java.exe'), commandLine(scene, game, heapMb), { cwd: game, env: childEnv, stdio: ['ignore', log('console.log'), log('stderr.log')] });
  const pidFile = path.join(shared, 'pid.txt'), serverPid = withLobby ? fs.readFileSync(pidFile, 'utf8').trim() : '0';
  const meter = spawn('powershell.exe', ['-NoProfile', '-NonInteractive', '-Command',
    `while ($true) { $l = [DateTimeOffset]::UtcNow.ToUnixTimeMilliseconds(); foreach ($p in Get-Process -Id ${java.pid},${serverPid} -ErrorAction SilentlyContinue) { "$l $($p.Id) $($p.WorkingSet64) $($p.PrivateMemorySize64)" }; $o = Get-CimInstance Win32_OperatingSystem; "$l 1 $($o.FreePhysicalMemory * 1024) $($o.FreeVirtualMemory * 1024)"; Start-Sleep -Seconds 1 }`],
    { stdio: ['ignore', log('memory.txt'), 'ignore'], windowsHide: true });
  kids.push(java, meter);
  let why = '';
  let tight = 0;
  const guard = setInterval(() => {
    tight = os.freemem() < (large ? 1.8 : 1.2) * 2 ** 30 ? tight + 1 : 0;
    if (!why && withLobby && lobbyEnded) { why = "the lobby's server ended"; java.kill(); }
    if (!why && (authorPlays() || tight >= 3)) { why = tight >= 3 ? 'memory ran short' : 'the author started the game'; java.kill(); }
  }, 5000);
  const limit = setTimeout(() => {
    why = `over ${MINUTES} minutes`;
    spawnSync(path.join(env.jdk, 'bin/jstack.exe'), [String(java.pid)], { stdio: ['ignore', log('jstack.txt'), 'ignore'] });
    java.kill();
  }, MINUTES * 60000);
  const code = await new Promise((r) => java.on('exit', r));
  clearInterval(guard);
  clearTimeout(limit);
  meter.kill();
  await lobbyOver();
  for (const f of ['logs/latest.log', 'logs/debug.log', 'crash-reports', 'lobbydoor']) if (fs.existsSync(path.join(game, f))) fs.cpSync(path.join(game, f), path.join(out, path.basename(f)), { recursive: true });
  fs.writeFileSync(path.join(out, 'pids.json'), JSON.stringify({ client: java.pid, lobby: Number(serverPid), free: 1 }));
  console.log(`exit ${code} after ${Math.round((Date.now() - begun) / 1000)} s, ${free.toFixed(1)} GB was free${why ? ', STOPPED: ' + why : ''}${fs.existsSync(path.join(out, 'crash-reports')) ? ', CRASH REPORT' : ''}`);
  if (/author/.test(why)) process.exit(6);
  return out;
}

(async () => {
  fs.mkdirSync(work, { recursive: true });
  const test = withBuildSlot('javac of prototypes/lobby-door', build);
  if (argv[0] === 'build') return;
  const judge = (out) => spawnSync(process.execPath, [path.join(__dirname, 'check.js'), out], { stdio: 'inherit' }).status;
  if (!PACK) { process.exitCode = judge(await play(test, 'true')); return; }
  const source = path.join(work, 'pack/source'), ended = (out) => fs.existsSync(path.join(out, 'lobbydoor/results.jsonl')) && /"kind":"end"/.test(fs.readFileSync(path.join(out, 'lobbydoor/results.jsonl'), 'utf8'));
  const only = argv.includes('--only-scene');
  if (!only || !fs.existsSync(path.join(work, 'pack/mods.txt'))) copyPack();
  if (!only || !fs.existsSync(source)) {
    if (!ended(await play(test, 'prepare'))) env.fail('the test save was not made');
    fs.rmSync(source, { recursive: true, force: true });
    fs.cpSync(path.join(work, 'pack/client/saves/source'), source, { recursive: true, filter: (f) => path.basename(f) !== 'session.lock' });
  }
  const alone = path.join(work, 'pack/run-cold');
  if (!only || !ended(alone)) { await play(test, 'cold', ['cold']); judge(alone); }
  process.exitCode = judge(await play(test, 'pack', ['still', 'walk', 'normal1', 'normal2', 'shade']));
})();
