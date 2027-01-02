// The castle's doorway and the orbs beside it, played by a hidden, muted test client with few mods. See README.md.
//
//   node run.js build    compile the test mod only (in a build slot)
//   node run.js rows     compile, and try on a bare server what others hear of somebody's door (a bare slot; no client)
//   node run.js          compile, start the client and the castle's server, play the scene, judge it
//
//   --part <door|new|land|left|stars|stars-shaded|free|free-shaded|others|others-shaded|others-alone|others-alone-shaded|menus|shaders|step|gold>  only one of the eleven (others-alone is the half of others that needs no castle, for a computer without a server), or of the door only the ways through it, or of the shaders only the gold
//   --wicket <jar> another Wicket than the one that was built here, to see what it did before. The scene is compiled against the built one
//   --fixes <jar>  another Faetouched Fixes than the pack's: the land needs one that mends World Preview
//   --work <folder>      results and the small game folder (default ~/faetouched-wicket-doorway)
//   --visible            on the author's desktop. Without it nobody sees the client (tools/hidden-desktop.js)
//
// First Wicket's jar: node tools/suite.js gradle :wicket:build
// It needs a turn of the whole computer:
//   node tools/line.js add --what "..." -- node tools/headless-test.js whole --minutes 28 -- node prototypes/wicket-doorway/run.js
// Exit code 6: the author's game or another client runs; 7: too little free memory; 1: something failed.
'use strict';
const fs = require('fs');
const os = require('os');
const path = require('path');
const { spawn, spawnSync } = require('child_process');
const env = require('../performance/env.js');
const { listJavaProcesses } = require(path.join(env.repo, 'tools/headless-test.js'));
const isNeighbour = require(path.join(env.repo, 'tools/headless-slots.js')).neighbours(); // the other test client, when the line lets two run
const { withBuildSlot } = require(path.join(env.repo, 'tools/headless-slots.js'));
const { watcher } = require('../wicket-title/author.js');
const hidden = require(path.join(env.repo, 'tools/hidden-desktop.js'));

const argv = process.argv.slice(2);
// a word it doesn't know starts nothing: what it would start takes the whole computer
const WITH = ['--part', '--wicket', '--fixes', '--work'];
const odd = argv.filter((a, i) => !['build', 'rows', '--visible', ...WITH].includes(a) && !WITH.includes(argv[i - 1]));
if (odd.length) env.fail(`unknown: ${odd.join(' ')}. The options stand at the top of this file`);
if (!['build', 'rows'].includes(argv[0]) && hidden.again(argv)) return;
const at = argv.indexOf('--work');
const work = path.resolve(at < 0 ? path.join(os.homedir(), 'faetouched-wicket-doorway') : argv[at + 1] || env.fail('--work wants a folder'));
if (work.startsWith(path.join(env.main, 'minecraft'))) env.fail('the work folder may not be inside the game');
const ONE = argv.includes('--part') && argv[argv.indexOf('--part') + 1];
const OTHER = argv.includes('--wicket') && path.resolve(argv[argv.indexOf('--wicket') + 1]);
const FIXES = argv.includes('--fixes') && path.resolve(argv[argv.indexOf('--fixes') + 1]);
const game = path.join(work, 'game'), shared = path.join(work, 'shared');
/** Played with the pack's shaders, as the pack is. And what the land needs: World Preview, and the mods that its mending names. */
const SHADED = ['shaders', 'gold', 'land', 'free-shaded', 'others-shaded', 'others-alone-shaded', 'stars-shaded'], MAP = ['world_preview-', 'TerraBlender-neoforge-', 'structurify-neoforge-', 'lithostitched-', 'yet_another_config_lib_v3-'];
const HEAP_GB = 3, NEEDS_GB = /^others-alone/.test(ONE) ? 6 : 8, MINUTES = 16; // the client's heap and about 1.5 beside it, 2 for the castle, the rest to spare
const slash = (p) => p.split(path.sep).join('/');
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

function one(dir, test, hint) {
  const hit = fs.existsSync(dir) ? fs.readdirSync(dir).filter((f) => test.test(f)) : [];
  if (hit.length !== 1) env.fail(`${hit.length} jars in ${dir} match ${test}${hint}`);
  return path.join(dir, hit[0]);
}
const pack = (start) => one(path.join(env.main, 'minecraft/mods'), new RegExp(`^${start}.*\\.jar$`), '');
// the jar of this version: an older one stays beside it after the number was raised
const version = /^mod_version=([\d.]+)\s*$/m.exec(fs.readFileSync(path.join(env.repo, 'suite/wicket/gradle.properties'), 'utf8'))[1];
const wicket = one(path.join(env.repo, 'suite/wicket/build/libs'), new RegExp(`^wicket-${version.split('.').join('\\.')}\\.jar$`), ': run node tools/suite.js gradle :wicket:build');
const played = OTHER || wicket;
// it changes the order in which things are drawn, so no part goes without it
const fast = pack('ImmediatelyFast-NeoForge-');
const portals = pack('immersive_portals-'), cloth = pack('cloth-config-'), sodium = pack('sodium-neoforge-'), fixes = FIXES || pack('faetouched_fixes-');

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

/** A hook into a method that Wicket no longer has like that ends the game as it starts, and a turn of the whole computer with it. So they are looked up here. */
function hooks(src) {
  const dir = path.join(src, 'doorlook/mixin'), lost = [];
  let found = 0;
  for (const f of fs.readdirSync(dir)) {
    const text = fs.readFileSync(path.join(dir, f), 'utf8'), target = /targets = "([^"]+)"/.exec(text);
    if (!target) continue; // one of the game's own classes
    const r = spawnSync(path.join(env.jdk, 'bin/javap.exe'), ['-p', '-s', '-cp', wicket, target[1]], { encoding: 'utf8' });
    if (r.status !== 0) { lost.push(`${f}: Wicket has no ${target[1]}`); continue; }
    const there = new Set(), lines = r.stdout.split('\n').map((l) => l.trim());
    lines.forEach((l, i) => {
      const name = l.startsWith('descriptor: (') && /([^ (]+)\(/.exec(lines[i - 1]);
      if (name) for (const s of ['', l.slice('descriptor: '.length)]) there.add((name[1] === target[1] ? '<init>' : name[1]) + s);
    });
    for (const line of text.split('\n')) {
      const into = !line.includes('require = 0') && /method = (\{[^}]*\}|"[^"]*")/.exec(line);
      if (into) for (const [, m] of into[1].matchAll(/"([^"]+)"/g)) if (there.has(m)) found++; else lost.push(`${f}: ${target[1]} has no ${m}`);
    }
  }
  if (lost.length || !found) env.fail(`hooks that find nothing:\n${lost.join('\n') || 'none was looked up at all'}`);
  console.log(`${found} hooks into Wicket find their methods`);
}

function build() {
  const merged = one(path.join(env.main, 'suite/heddle/build/moddev/artifacts'), /-merged\.jar$/, ': run "node tools/suite.js gradle :heddle:compileJava" in the main checkout first');
  const cp = [merged, wicket, ...classPath().jars.filter((j) => !/minecraft-1\.21\.1-client\.jar$/.test(j) && fs.existsSync(j))];
  const src = path.join(__dirname, 'mod/src'), out = path.join(work, 'classes'), args = path.join(work, 'javac.args'), jar = path.join(work, 'doorlook.jar');
  const files = fs.readdirSync(src, { recursive: true }).filter((f) => f.endsWith('.java'));
  fs.rmSync(out, { recursive: true, force: true });
  fs.mkdirSync(out, { recursive: true });
  fs.writeFileSync(args, ['-proc:none', '-nowarn', '-Xmaxerrs', '60', '--release', '21', '-d', `"${slash(out)}"`, '-sourcepath', `"${slash(src)}"`, '-cp', `"${cp.map(slash).join(';')}"`, ...files.map((f) => `"${slash(path.join(src, f))}"`)].join('\n'));
  let r = spawnSync(path.join(env.jdk, 'bin/javac.exe'), ['@' + args], { encoding: 'utf8' });
  if (r.status !== 0) env.fail('javac failed\n' + String(r.stderr || r.error).slice(0, 12000));
  hooks(src);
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
    'pauseOnLostFocus:false', 'narrator:0', 'fullscreen:false', 'renderDistance:8', 'simulationDistance:5', 'maxFps:260', 'enableVsync:false', 'guiScale:2', ''].join('\n'));
  fs.writeFileSync(path.join(game, 'config/immersive_portals.json'), JSON.stringify({ checkModInfoFromInternet: false, enableUpdateNotification: false, initialScreenShown: true }, null, 2));
  fs.writeFileSync(path.join(game, 'config/wicket-client.toml'), 'castle = true\nfree_mb = 500\n');
}

/** What Prism's launcher hands to Java. No account is read: an offline test name. */
function commandLine() {
  const { v, base, jars } = classPath();
  const sub = (s) => s.split('${library_directory}').join(base).split('${classpath_separator}').join(';').split('${version_name}').join('minecraft-1.21.1-client');
  return ['-Xms512m', `-Xmx${HEAP_GB}g`, ...v.arguments.jvm.map(sub), '-cp', jars.join(';'), v.mainClass, ...v.arguments.game,
    '--username', 'LobbyTest', '--version', '1.21.1', '--gameDir', game, '--assetsDir', path.join(env.prism, 'assets'), '--assetIndex', '17', '--uuid', '00000000000040008000000000000001',
    '--accessToken', '0', '--userType', 'legacy', '--versionType', 'release', '--width', '1280', '--height', '720'];
}

let testGame; // its pid, once it runs
const authorPlays = watcher(() => testGame);
const otherClient = () => listJavaProcesses().some((p) => /assetIndex|org\.prismlauncher|forgeclient|neoforgeclient/i.test(p.cmd) && !isNeighbour(p.pid));

/** The castle's server: a bare one of tools/headless-test.js, since Wicket's own needs a player's yes to Minecraft's terms. */
function lendServer(test, log) {
  const commands = path.join(work, 'castle-commands.json'), castle = fs.readFileSync(path.join(shared, 'go.txt'), 'utf8').trim();
  fs.writeFileSync(commands, JSON.stringify([{ cmd: 'list', waitFor: 'CASTLE OVER', timeoutMin: MINUTES + 1 }]));
  return spawn(process.execPath, [path.join(env.repo, 'tools/headless-test.js'), 'run', '--bare', '--wait', '1', ...[played, portals, cloth, fixes, test].flatMap((j) => ['--extra-mod', j]), '--commands', commands, '--timeout', String(MINUTES + 2)],
    { env: { ...process.env, DOORLOOK_DIR: shared, _JAVA_OPTIONS: `-Dwicket.castle=${slash(castle)}` }, stdio: ['ignore', log('castle.log'), log('castle-errors.log')] });
}

/** What others hear of somebody's door, on a bare server with players who have no game. */
function rows(test) {
  const commands = path.join(work, 'rows-commands.json');
  fs.writeFileSync(commands, JSON.stringify([{ cmd: 'doorrows', waitFor: 'DOORROWS OVER', timeoutMin: 2 }]));
  const r = spawnSync(process.execPath, [path.join(env.repo, 'tools/headless-test.js'), 'run', '--bare', ...[played, test].flatMap((j) => ['--extra-mod', j]), '--jvm-prop', 'doorlook.rows=true', '--commands', commands, '--timeout', '8'], { encoding: 'utf8', maxBuffer: 2 ** 28 });
  const said = `${r.stdout}\n${r.stderr}`;
  fs.writeFileSync(path.join(work, 'rows.log'), said);
  const report = /^report: (.+?)report\.md/m.exec(said), log = report && path.join(report[1], 'console.log');
  const lines = log && fs.existsSync(log) ? fs.readFileSync(log, 'utf8').split('\n').filter((l) => /DOORROWS? /.test(l)).map((l) => l.slice(l.indexOf('DOORROW')).trim()) : [];
  for (const l of lines) console.log(l);
  const good = lines.some((l) => l.startsWith('DOORROWS OVER, 0 failed')) && !lines.some((l) => l.startsWith('DOORROW FAIL'));
  console.log(`${good ? 'every row holds' : 'NOT EVERY ROW HOLDS'}; the server's run ended with exit ${r.status}, its words are in ${path.join(work, 'rows.log')}`);
  return good ? r.status : 1;
}

/** The settings the player has, but it asks nobody on the internet. */
function quietMap() {
  const from = path.join(env.main, 'minecraft/journeymap/config/6.0/journeymap.core.config'), to = path.join(game, 'journeymap/config/6.0');
  fs.mkdirSync(to, { recursive: true });
  const text = fs.readFileSync(from, 'utf8'), quiet = text.replace('"checkUpdates": "true"', '"checkUpdates": "false"');
  if (quiet === text && !text.includes('"checkUpdates": "false"')) env.fail(`no checkUpdates in ${from}`);
  fs.writeFileSync(path.join(to, path.basename(from)), quiet);
}

/** The shader pack and its settings as the player has them. */
function shaders() {
  const from = path.join(env.main, 'minecraft'), text = fs.readFileSync(path.join(from, 'config/iris.properties'), 'utf8');
  const name = (/^shaderPack=(.+?)\s*$/m.exec(text) || [])[1];
  if (!name || !/^enableShaders=true\s*$/m.test(text)) env.fail('the pack plays without a shader pack at the moment');
  fs.mkdirSync(path.join(game, 'shaderpacks'), { recursive: true });
  for (const f of [name, name + '.txt']) if (fs.existsSync(path.join(from, 'shaderpacks', f))) fs.cpSync(path.join(from, 'shaderpacks', f), path.join(game, 'shaderpacks', f), { recursive: true });
  fs.writeFileSync(path.join(game, 'config/iris.properties'), text.replace('disableUpdateMessage=false', 'disableUpdateMessage=true'));
}

async function play(test, part) {
  if (authorPlays() || otherClient()) { console.log('NOT STARTED, a game client is running'); process.exit(6); }
  const free = os.freemem() / 2 ** 30;
  if (free < NEEDS_GB) { console.log(`NOT STARTED, ${free.toFixed(1)} GB free, wants ${NEEDS_GB}`); process.exit(7); }
  testGame = undefined;
  prepare([portals, cloth, sodium, fast, fixes, played, test, ...(part === 'menus' ? [pack('journeymap-')] : SHADED.includes(part) ? [pack('iris-neoforge-')] : []), ...(part === 'land' ? MAP.map(pack) : [])]); // without our fixes Immersive Portals stops the game beside this Sodium
  if (part === 'menus') quietMap();
  if (SHADED.includes(part)) shaders();
  const out = path.join(work, 'run', part), begun = Date.now();
  fs.mkdirSync(out, { recursive: true });
  const log = (n) => fs.openSync(path.join(out, n), 'w');
  const java = spawn(path.join(env.jdk, 'bin/java.exe'), commandLine(), { cwd: game, env: { ...process.env, DOORLOOK_DIR: shared, DOORLOOK_PART: part, DOORLOOK_SHADED: String(SHADED.includes(part)) }, stdio: ['ignore', log('console.log'), log('stderr.log')] });
  testGame = java.pid;
  process.once('exit', () => java.exitCode === null && java.kill());
  let server = null, serverEnded = false, why = '';
  const stop = (text) => { if (!why) { why = text; java.kill(); } };
  const poll = setInterval(() => {
    if (server || !fs.existsSync(path.join(shared, 'go.txt'))) return;
    server = lendServer(test, log);
    server.on('exit', () => { serverEnded = true; });
  }, 500);
  const guard = setInterval(() => {
    const seen = authorPlays();
    if (seen) stop(`the author started the game (${seen})`);
    else if (fs.existsSync(path.join(game, 'crash-reports'))) stop('it crashed');
    else if (serverEnded) stop("the castle's server ended");
    else if (os.freemem() < 1.2 * 2 ** 30) stop('memory ran short');
  }, 5000);
  const limit = setTimeout(() => {
    spawnSync(path.join(env.jdk, 'bin/jstack.exe'), [String(java.pid)], { stdio: ['ignore', log('jstack.txt'), 'ignore'] });
    stop(`over ${MINUTES} minutes`);
  }, MINUTES * 60000);
  const code = await new Promise((r) => java.on('exit', r));
  clearInterval(poll); clearInterval(guard); clearTimeout(limit);
  // told to stop and left to it: killing the tool would leave its server behind
  fs.writeFileSync(path.join(shared, 'stop.txt'), '');
  for (let i = 0; server && i < 90 && !serverEnded; i++) await sleep(1000);
  if (server && !serverEnded) console.log("THE CASTLE'S SERVER IS STILL THERE, pid file: " + path.join(shared, 'pid.txt'));
  for (const f of ['logs/latest.log', 'logs/debug.log', 'crash-reports', 'doorlook']) if (fs.existsSync(path.join(game, f))) fs.cpSync(path.join(game, f), path.join(out, path.basename(f)), { recursive: true });
  console.log(`${part}: exit ${code} after ${Math.round((Date.now() - begun) / 1000)} s, ${free.toFixed(1)} GB was free${why ? ', STOPPED: ' + why : ''}`);
  if (/author/.test(why)) process.exit(6);
  return out;
}

function judge(out) {
  const file = path.join(out, 'doorlook/results.jsonl');
  const lines = fs.existsSync(file) ? fs.readFileSync(file, 'utf8').trim().split('\n').map((l) => JSON.parse(l)) : [];
  const facts = lines.filter((l) => l.kind === 'fact'), bad = facts.filter((f) => !f.ok), ended = lines.some((l) => l.kind === 'end');
  for (const f of facts) console.log(`${f.ok ? 'ok  ' : 'FAIL'} ${f.name}${f.detail ? '  (' + f.detail.slice(0, 400) + ')' : ''}`);
  for (const l of lines) if (l.kind === 'frames') console.log(`from one picture to the next, ${l.what}: ${l.medianMs.toFixed(1)} ms, one in twenty over ${l.p95Ms.toFixed(1)}`);
  console.log(`${facts.length - bad.length} of ${facts.length} facts hold, ${ended ? 'played to its end' : 'NOT PLAYED TO ITS END'}. Pictures: ${path.join(out, 'doorlook/shots')}`);
  return ended && !bad.length && facts.length ? 0 : 1;
}

(async () => {
  fs.mkdirSync(work, { recursive: true });
  const test = withBuildSlot('javac of prototypes/wicket-doorway', build);
  if (argv[0] === 'build') return;
  if (argv[0] === 'rows') process.exit(rows(test));
  const parts = ONE ? [ONE] : ['door', 'new', 'land', 'left', 'stars', 'stars-shaded', 'free', 'free-shaded', 'others-shaded', 'menus', 'shaders'];
  // the pictures of a part that isn't played now are kept
  for (const part of parts) fs.rmSync(path.join(work, 'run', part), { recursive: true, force: true });
  let bad = 0;
  for (const part of parts) bad += judge(await play(test, part));
  process.exit(bad ? 1 : 0);
})();
