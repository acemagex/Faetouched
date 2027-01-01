// The door between two living sessions: a lobby on a server of its own, a save beside it in the game. See README.md.
//
//   node run.js build    compile the test mod only (in a build slot)
//   node run.js          compile, start the lobby's server and a hidden client, play the scene, judge it
//
//   --work <folder>      results and the small game folder (default ~/faetouched-lobby-door)
//   --visible            on the author's desktop. Without it nobody sees the client (tools/hidden-desktop.js)
//
// It needs a turn of the whole computer:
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
const isNeighbour = require(path.join(env.repo, 'tools/headless-slots.js')).neighbours(); // the other test client, when the line lets two run
const { withBuildSlot } = require(path.join(env.repo, 'tools/headless-slots.js'));
const hidden = require(path.join(env.repo, 'tools/hidden-desktop.js'));

const argv = process.argv.slice(2);
if (argv[0] !== 'build' && hidden.again(argv)) return;
const at = argv.indexOf('--work');
const work = path.resolve(at < 0 ? path.join(os.homedir(), 'faetouched-lobby-door') : argv[at + 1] || env.fail('--work wants a folder'));
if (work.startsWith(path.join(env.main, 'minecraft'))) env.fail('the work folder may not be inside the game');
const game = path.join(work, 'game'), shared = path.join(work, 'shared');
const HEAP_GB = 3, NEEDS_GB = 8; // the client's heap and about 1.5 beside it, 2 for the lobby's server, the rest to spare
const MINUTES = 12;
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
  for (const d of [game, shared]) fs.rmSync(d, { recursive: true, force: true });
  for (const d of [path.join(game, 'mods'), path.join(game, 'config'), shared]) fs.mkdirSync(d, { recursive: true });
  for (const j of mods) fs.copyFileSync(j, path.join(game, 'mods', path.basename(j)));
  fs.writeFileSync(path.join(game, 'options.txt'), ['version:3955', 'soundCategory_master:0.0', 'onboardAccessibility:false', 'tutorialStep:none', 'skipMultiplayerWarning:true', 'joinedFirstServer:true',
    'pauseOnLostFocus:false', 'narrator:0', 'fullscreen:false', 'renderDistance:10', 'simulationDistance:6', 'maxFps:260', 'enableVsync:false', ''].join('\n'));
  fs.writeFileSync(path.join(game, 'config/immersive_portals.json'), JSON.stringify({ checkModInfoFromInternet: false, enableUpdateNotification: false, initialScreenShown: true }, null, 2));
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
function commandLine() {
  const { v, base, jars } = classPath();
  const sub = (s) => s.split('${library_directory}').join(base).split('${classpath_separator}').join(';').split('${version_name}').join('minecraft-1.21.1-client');
  return ['-Xms512m', `-Xmx${HEAP_GB}g`, '-Dlobbydoor.scene=true', ...v.arguments.jvm.map(sub), '-cp', jars.join(';'), v.mainClass, ...v.arguments.game,
    '--username', 'LobbyTest', '--version', '1.21.1', '--gameDir', game, '--assetsDir', path.join(env.prism, 'assets'), '--assetIndex', '17', '--uuid', '00000000000040008000000000000001',
    '--accessToken', '0', '--userType', 'legacy', '--versionType', 'release', '--width', '1280', '--height', '720'];
}

// Prism runs the author's game as javaw.exe; ours is java.exe
const authorPlays = () => (spawnSync('tasklist', ['/FI', 'IMAGENAME eq javaw.exe', '/NH'], { encoding: 'utf8' }).stdout || '').toLowerCase().includes('javaw.exe');
const otherClient = () => listJavaProcesses().some((p) => /assetIndex|org\.prismlauncher|forgeclient|neoforgeclient/i.test(p.cmd) && !isNeighbour(p.pid));

async function play(test) {
  if (authorPlays() || otherClient()) { console.log('NOT STARTED, a game client is running'); process.exit(6); }
  const free = os.freemem() / 2 ** 30;
  if (free < NEEDS_GB) { console.log(`NOT STARTED, ${free.toFixed(1)} GB free, wants ${NEEDS_GB}`); process.exit(7); }
  prepare([portals, cloth, sodium, fixes, test]); // without our fixes Immersive Portals stops the game beside this Sodium
  const out = path.join(work, 'run'), begun = Date.now();
  fs.rmSync(out, { recursive: true, force: true });
  fs.mkdirSync(out, { recursive: true });
  const log = (n) => fs.openSync(path.join(out, n), 'w');
  const kids = [];
  process.on('exit', () => kids.forEach((k) => k.exitCode === null && k.kill()));
  const childEnv = { ...process.env, LOBBYDOOR_DIR: shared };

  const commands = path.join(work, 'lobby-commands.json');
  fs.writeFileSync(commands, JSON.stringify([{ cmd: 'list', waitFor: 'LOBBY OVER', timeoutMin: MINUTES + 3 }]));
  const lobbyLog = path.join(out, 'lobby.log');
  const lobby = spawn(process.execPath, [path.join(env.repo, 'tools/headless-test.js'), 'run', '--bare', '--extra-mod', test, '--extra-mod', portals, '--extra-mod', cloth, '--extra-mod', fixes, '--commands', commands, '--timeout', String(MINUTES + 5)],
    { env: childEnv, stdio: ['ignore', fs.openSync(lobbyLog, 'w'), fs.openSync(path.join(out, 'lobby-errors.log'), 'w')] });
  let lobbyEnded = false;
  lobby.on('exit', () => { lobbyEnded = true; });
  // told to stop and left to it: killing the tool would leave its server behind
  const lobbyOver = async () => {
    fs.writeFileSync(path.join(shared, 'stop.txt'), '');
    for (let i = 0; i < 90 && !lobbyEnded; i++) await sleep(1000);
    if (!lobbyEnded) console.log("THE LOBBY'S SERVER IS STILL THERE, pid file: " + path.join(shared, 'pid.txt'));
  };
  while (!fs.existsSync(path.join(shared, 'port.txt'))) {
    if (lobbyEnded || Date.now() - begun > 6 * 60000) { await lobbyOver(); env.fail('the lobby never stood:\n' + fs.readFileSync(lobbyLog, 'utf8').slice(-3000)); }
    await sleep(500);
  }
  console.log(`the lobby stood after ${Math.round((Date.now() - begun) / 1000)} s`);

  const java = spawn(path.join(env.jdk, 'bin/java.exe'), commandLine(), { cwd: game, env: childEnv, stdio: ['ignore', log('console.log'), log('stderr.log')] });
  const serverPid = fs.readFileSync(path.join(shared, 'pid.txt'), 'utf8').trim();
  const meter = spawn('powershell.exe', ['-NoProfile', '-NonInteractive', '-Command',
    `while ($true) { $l = [DateTimeOffset]::UtcNow.ToUnixTimeMilliseconds(); foreach ($p in Get-Process -Id ${java.pid},${serverPid} -ErrorAction SilentlyContinue) { "$l $($p.Id) $($p.WorkingSet64) $($p.PrivateMemorySize64)" }; Start-Sleep -Seconds 1 }`],
    { stdio: ['ignore', log('memory.txt'), 'ignore'], windowsHide: true });
  kids.push(java, meter);
  let why = '';
  const guard = setInterval(() => { if (!why && authorPlays()) { why = 'the author started the game'; java.kill(); } }, 5000);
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
  fs.writeFileSync(path.join(out, 'pids.json'), JSON.stringify({ client: java.pid, lobby: Number(serverPid) }));
  console.log(`exit ${code} after ${Math.round((Date.now() - begun) / 1000)} s, ${free.toFixed(1)} GB was free${why ? ', STOPPED: ' + why : ''}${fs.existsSync(path.join(out, 'crash-reports')) ? ', CRASH REPORT' : ''}`);
  if (/author/.test(why)) process.exit(6);
  return out;
}

(async () => {
  fs.mkdirSync(work, { recursive: true });
  const test = withBuildSlot('javac of prototypes/lobby-door', build);
  if (argv[0] === 'build') return;
  const out = await play(test);
  process.exitCode = spawnSync(process.execPath, [path.join(__dirname, 'check.js'), out], { stdio: 'inherit' }).status;
})();
