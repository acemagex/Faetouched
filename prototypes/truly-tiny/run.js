// Looks at Dwindle in the game: a player of 1/32 at walls, before far hills, in water, on a lift, leaving and joining, in a small hidden, muted client. See README.md.
//
//   node run.js build       compile the test mod only (takes a build slot by itself)
//   node run.js             compile, play the scene in one client, judge it
//   --fixes <jar>           Faetouched Fixes 1.31.0 or later; default: the one that the pack has installed
//   --mods <folder>         the folder that holds suite/, where Dwindle and Heddle are built (default: this checkout)
//   --lift                  only the lift, tick by tick (about a minute)
//   --among                 only step 2: what is refused, with the real keys, and the key that grows one back (about a minute)
//   --moves                 only step 3's ways of moving: flying, jumping, climbing, and growing in the middle of a flight (about four minutes)
//   --flight                only how fast one flies on open wings, against what the limit in Faetouched Fixes should give (about four minutes)
//   --numbers               only whether the player's own game goes by /faetouched_flight; nobody flies (under two minutes)
//   --outside               only the far hills (about two minutes)
//   --houses                only step 4: the house of tiny blocks lived in, its small furniture beside another mod's, and what a hundred houses cost (about seven minutes)
//   --rooms                 of --houses all but the villages (about three minutes)
//   --carry                 only the tiny house carried away by a large hand: on the ground, in the hand, in the bag, set down again (about two minutes)
//   --hands                 only a tiny player who builds: sets down, takes up, heaps and the pouch, in the hand and in the bag (about two minutes)
//   --carve                 only real blocks carved by a tiny hand: by the real button, refused with words, beside whole ones, as an item, and the light behind them (about three minutes)
//   --lights                only the same small scenes built of real blocks and of tiny ones, each seen from the same place, without shaders and with (about ten minutes), then laid side by side
//   --small                 only small furniture set down, used and taken up by a tiny hand, by day and by night (about three minutes)
//   --held                  only what a burning piece of Anneal gives off in the hand (about a minute); needs Anneal and Stint built
//   --spells                only what leaves the hand as one casts (about a minute); needs Cantrip and Helve built, and takes their libraries from the pack
//   --golem                 only Stint's golem at a fletching table (about a minute); needs Nock and Stint built
//   --work <folder>         results and the small game folder (default ~/faetouched-truly-tiny)
//   --visible               on the author's desktop. Without it nobody sees the client (tools/hidden-desktop.js)
//
// The client needs a turn of the whole computer:
//   node tools/line.js add --kind whole --what "..." -- node tools/headless-test.js whole --minutes 16 --what "..." -- node prototypes/truly-tiny/run.js
// Nothing is written into the author's game. Exit code 6: a game or another client is open; 7: too little free memory.
'use strict';
const fs = require('fs');
const os = require('os');
const path = require('path');
const { spawn, spawnSync } = require('child_process');
const env = require('../performance/env.js');
const { listJavaProcesses } = require(path.join(env.repo, 'tools/headless-test.js'));
const slots = require(path.join(env.repo, 'tools/headless-slots.js'));
const isNeighbour = slots.neighbours(); // the other test client, when the line lets two run
const { inSlot } = require(path.join(env.repo, 'tools/build-in-slot.js'));
const hidden = require(path.join(env.repo, 'tools/hidden-desktop.js'));
const { missing } = require('./needs.js');

const argv = process.argv.slice(2);
// a word it doesn't know once began the whole scene, outside the line and beside another session's client: `--help`, on 2027-01-01
const WITH = ['--fixes', '--mods', '--work'], ALONE = ['--lift', '--among', '--moves', '--flight', '--numbers', '--outside', '--houses', '--rooms', '--carry', '--hands', '--carve', '--lights', '--small', '--held', '--spells', '--golem', '--visible'];
const unknown = argv.filter((a, i) => !(i === 0 && a === 'build') && !ALONE.includes(a) && !WITH.includes(a) && !WITH.includes(argv[i - 1]));
if (unknown.length) {
  console.log((unknown.some((a) => /^(--help|-h)$/.test(a)) ? '' : `unknown: ${unknown.join(' ')}\n`) + fs.readFileSync(__filename, 'utf8').split(/\r?\n/).filter((l) => /^\/\/ /.test(l)).map((l) => l.slice(3)).join('\n'));
  process.exit(2);
}
const hasLine = fs.existsSync(path.join(os.homedir(), 'faetouched-headless', '.faetouched-headless')); // a PC without the line of tests has no turn to give
if (argv[0] !== 'build' && hasLine && !process.env[slots.WHOLE_ENV]) env.fail('a scene is played in a turn of the whole computer: see the head of this file');
if (argv[0] !== 'build' && hidden.again(argv)) return;
const option = (k) => { const i = argv.indexOf('--' + k); return i < 0 ? null : path.resolve(argv[i + 1] || env.fail(`--${k} wants a value`)); };
const work = option('work') || path.join(os.homedir(), 'faetouched-truly-tiny');
const pack = path.join(env.main, 'minecraft');
if (work.startsWith(pack)) env.fail('the work folder may not be inside the game');
const NEEDS_GB = 7.5; // 3 of heap, about 1.5 beside it, 3 to spare
const MINUTES = argv.includes('--lights') ? 18 : 14; // the scene itself is about 8
const slash = (p) => p.split(path.sep).join('/');

function packJar(start) {
  const hit = fs.readdirSync(path.join(pack, 'mods')).filter((f) => f.startsWith(start) && f.endsWith('.jar'));
  if (hit.length !== 1) env.fail(`${hit.length} jars in the pack start with ${start}`);
  return path.join(pack, 'mods', hit[0]);
}
/** The jar of the version that the checkout holds, as `node tools/suite.js gradle :dwindle:build` left it; an older one may lie beside it. */
function built(mod) {
  const at = path.join(option('mods') || env.repo, 'suite', mod);
  const jar = path.join(at, 'build/libs', `${mod}-${/^mod_version=(\S+)/m.exec(fs.readFileSync(path.join(at, 'gradle.properties'), 'utf8'))[1]}.jar`);
  if (!fs.existsSync(jar)) env.fail(`no ${jar}: run "node tools/suite.js gradle :${mod}:build"`);
  return jar;
}
const among = argv.includes('--among'), moves = argv.includes('--moves'), flight = argv.includes('--flight'), held = argv.includes('--held'), spells = argv.includes('--spells'), golem = argv.includes('--golem'), lights = argv.includes('--lights'), houses = argv.includes('--houses') || argv.includes('--rooms');
const dwindle = built('dwindle'), heddle = built('heddle'), fixes = option('fixes') || packJar('faetouched_fixes-');
// what draws, what else patches the same methods, and what a small body may not get along with
const jars = [dwindle, heddle, fixes, ...['immersive_portals-', 'iris-neoforge-', 'cloth-config-', 'sodium-neoforge-', 'steppy-neoforge-', 'create-1.21.1-', 'amendments-', 'moonlight-'].map(packJar),
  // step 2 has a line in Instinct, and Faetouched Fixes in the others; Pollard's line has a row of its own, and it needs Dynamic Trees
  ...(among ? [built('instinct'), ...['walljump-', 'better_climbing-', 'HangGlider-', 'puzzleslib-', 'effortlessbuilding-', 'effortlessbuildingexpanded-', 'oilcanister-', 'gravestone-'].map(packJar)] : []),
  // step 3: whatever pushes a player through the air
  ...(moves || flight ? ['walljump-', 'better_climbing-', 'HangGlider-', 'puzzleslib-', 'oilcanister-', 'Icarus-NeoForge-', 'Sparkweave-NeoForge-', 'icarusrewinged-', 'curios-neoforge-', 'caelus-neoforge-', 'aileron-', 'common-networking-neoforge-', 'resourcefulconfig-neoforge-'].map(packJar) : []),
  ...(held ? [built('anneal'), built('stint')] : []),
  // a door and a lantern that are not the game's
  ...(houses ? ['mcw-doors-', 'mcw-lights-'].map(packJar) : []),
  // a torch in the hand lights what is about it
  ...(lights ? ['lambdynamiclights-'].map(packJar) : []),
  ...(golem ? ['stint', 'nock'].map(built) : []),
  ...(spells ? [built('cantrip'), built('helve'), ...['ldlib2-neoforge-', 'photon-neoforge-'].map(packJar)] : [])];
for (const j of jars) if (!fs.existsSync(j)) env.fail('no such jar: ' + j);
const lacking = missing(jars);
if (lacking.length) env.fail('the game would not start without ' + lacking.join(', '));
// the version that the author's instance is set to
const neoforge = JSON.parse(fs.readFileSync(path.join(env.main, 'mmc-pack.json'), 'utf8')).components.find((c) => c.uid === 'net.neoforged').version;

const files = (d) => fs.readdirSync(d, { withFileTypes: true }).flatMap((e) => (e.isDirectory() ? files(path.join(d, e.name)) : [path.join(d, e.name)]));

function build() {
  const artifacts = [env.repo, env.main].map((d) => path.join(d, 'suite/heddle/build/moddev/artifacts')).find((d) => fs.existsSync(d) && fs.readdirSync(d).some((f) => f.endsWith('-merged.jar')));
  if (!artifacts) env.fail('no *-merged.jar of the game: run "node tools/suite.js gradle :heddle:compileJava" once');
  const cp = [path.join(artifacts, fs.readdirSync(artifacts).filter((f) => f.endsWith('-merged.jar')).sort().at(-1)), dwindle, heddle, fixes, ...(golem ? ['stint', 'nock'].map(built) : [])];
  // never whatever lies in Prism's folder: it keeps other versions too, and against an older DataFixerUpper all compiles and then breaks in the game (2026-12-30)
  cp.push(...[...libraries().cp].filter((p) => fs.existsSync(p)));
  const out = path.join(work, 'classes'), src = path.join(__dirname, 'mod/src'), args = path.join(work, 'javac.args'), jar = path.join(work, 'trulytiny.jar');
  fs.rmSync(out, { recursive: true, force: true });
  fs.mkdirSync(out, { recursive: true });
  fs.writeFileSync(args, ['-proc:none', '-nowarn', '--release', '21', '-d', `"${slash(out)}"`, '-sourcepath', `"${slash(src)}"`, '-cp', `"${cp.map(slash).join(';')}"`, ...files(src).filter((f) => golem || path.basename(f) !== 'Golems.java').map((f) => `"${slash(f)}"`)].join('\n'));
  let r = spawnSync(path.join(env.jdk, 'bin/javac.exe'), ['@' + args], { encoding: 'utf8' });
  if (r.status !== 0) env.fail('javac failed\n' + String(r.stderr || r.error).slice(0, 9000));
  fs.cpSync(path.join(__dirname, 'mod/res'), out, { recursive: true });
  r = spawnSync(path.join(env.jdk, 'bin/jar.exe'), ['--create', '--file', jar, '-C', out, '.'], { encoding: 'utf8' });
  if (r.status !== 0) env.fail('jar failed\n' + r.stderr);
  console.log('built ' + jar);
  return jar;
}

/** A game folder of its own for this run: only these mods, silent, asking nobody anything. */
function prepare(test) {
  const game = path.join(work, 'runs', new Date().toISOString().slice(0, 19).replace(/[^0-9]/g, '-'));
  for (const d of ['mods', 'config', 'shaderpacks']) fs.mkdirSync(path.join(game, d), { recursive: true });
  for (const j of [...jars, test]) fs.copyFileSync(j, path.join(game, 'mods', path.basename(j)));
  for (const c of ['sodium-options.json', 'iris.properties', 'amendments-common.toml', 'steppy.toml', 'walljump.json5', 'gravestone-server.toml', 'icarus.jsonc', 'aileron.json', 'hangglider-client.toml', 'hangglider-server.toml', 'lambdynlights.toml']) if (fs.existsSync(path.join(pack, 'config', c))) fs.copyFileSync(path.join(pack, 'config', c), path.join(game, 'config', c));
  for (const n of fs.readdirSync(path.join(pack, 'shaderpacks')).filter((x) => /^ComplementaryReimagined.*(zip|txt)$/.test(x))) fs.copyFileSync(path.join(pack, 'shaderpacks', n), path.join(game, 'shaderpacks', n));
  // the scene begins without shaders and turns them on itself
  const chosen = path.join(game, 'config/iris.properties');
  if (!fs.existsSync(chosen)) env.fail('the pack has no iris.properties, so no shader pack is chosen');
  fs.writeFileSync(chosen, fs.readFileSync(chosen, 'utf8').replace(/^enableShaders=.*$/m, 'enableShaders=false'));
  fs.writeFileSync(path.join(game, 'config/immersive_portals.json'), JSON.stringify({ checkModInfoFromInternet: false, enableUpdateNotification: false, initialScreenShown: true }, null, 2));
  // a gust turns the glider by chance, and no two flights could be compared
  const wind = path.join(game, 'config/hangglider-server.toml');
  if (moves) fs.writeFileSync(wind, fs.readFileSync(wind, 'utf8').replace(/allow_wind = true/, 'allow_wind = false'));
  // the press that opens the wings is also Wall-Jump's second jump, and that ends a fall before the wings are open
  const leaps = path.join(game, 'config/walljump.json5');
  if (flight) fs.writeFileSync(leaps, fs.readFileSync(leaps, 'utf8').replace(/"useDoubleJump": true/, '"useDoubleJump": false'));
  // the pack's rockets push nobody; the mod's own setting that lets them is what is tried
  const wings = path.join(game, 'config/aileron.json');
  if (moves || flight) fs.writeFileSync(wings, JSON.stringify({ ...JSON.parse(fs.readFileSync(wings, 'utf8')), fireworkUseBehaviour: 'NORMAL' }, null, 2));
  // a room is all there is to see
  fs.writeFileSync(path.join(game, 'options.txt'), ['version:3955', 'soundCategory_master:0.0', 'onboardAccessibility:false', 'tutorialStep:none', 'skipMultiplayerWarning:true', 
    'pauseOnLostFocus:false', 'narrator:0', 'fullscreen:false', 'renderDistance:6', 'simulationDistance:6', 'maxFps:260', 'enableVsync:false', 'guiScale:1', 'fovEffectScale:0.0', 'renderClouds:"false"', 'bobView:false', 'joinedFirstServer:true', ''].join('\n'));
  return game;
}

/** NeoForge's own list, and the jars the game runs with. */
function libraries() {
  const base = slash(env.libraries), forge = path.join(env.libraries, 'net/neoforged/neoforge', neoforge);
  if (!fs.existsSync(forge)) env.fail(`NeoForge ${neoforge} is not in Prism's libraries: start the instance once`);
  const r = spawnSync(path.join(env.jdk, 'bin/jar.exe'), ['xf', path.join(forge, `neoforge-${neoforge}-installer.jar`), 'version.json'], { cwd: work });
  if (r.status !== 0) env.fail('could not read version.json from NeoForge\'s installer');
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
  return { v, cp };
}

/** What Prism's launcher hands to Java, from the installer and the metadata Prism downloaded. No account is read: an offline test name. */
function commandLine(game) {
  const base = slash(env.libraries), { v, cp } = libraries();
  cp.add(`${base}/com/mojang/minecraft/1.21.1/minecraft-1.21.1-client.jar`);
  const sub = (s) => s.split('${library_directory}').join(base).split('${classpath_separator}').join(';').split('${version_name}').join('minecraft-1.21.1-client');
  return ['-Xms512m', '-Xmx3g', ...(argv.includes('--lift') ? ['-Dtrulytiny.only=lift'] : among ? ['-Dtrulytiny.only=among'] : moves ? ['-Dtrulytiny.only=moves'] : flight ? ['-Dtrulytiny.only=flight'] : argv.includes('--numbers') ? ['-Dtrulytiny.only=numbers'] : golem ? ['-Dtrulytiny.only=golem'] : held ? ['-Dtrulytiny.only=held'] : spells ? ['-Dtrulytiny.only=spells', '-Dcantrip.test=true'] : argv.includes('--outside') ? ['-Dtrulytiny.only=outside'] : argv.includes('--houses') ? ['-Dtrulytiny.only=houses'] : argv.includes('--rooms') ? ['-Dtrulytiny.only=rooms'] : argv.includes('--carry') ? ['-Dtrulytiny.only=carry'] : argv.includes('--hands') ? ['-Dtrulytiny.only=hands'] : argv.includes('--carve') ? ['-Dtrulytiny.only=carve'] : lights ? ['-Dtrulytiny.only=lights'] : argv.includes('--small') ? ['-Dtrulytiny.only=small'] : []), ...v.arguments.jvm.map(sub), '-cp', [...cp].join(';'), v.mainClass, ...v.arguments.game,
    '--username', 'TrulyTiny', '--version', '1.21.1', '--gameDir', game, '--assetsDir', path.join(env.prism, 'assets'), '--assetIndex', '17', '--uuid', '00000000000040008000000000000016',
    '--accessToken', '0', '--userType', 'legacy', '--versionType', 'release', '--width', '1280', '--height', '720'];
}

/** The game the author has open, or ''. Prism runs Minecraft as javaw.exe; ours is java.exe. */
function authorPlays() {
  const said = spawnSync('tasklist', ['/FO', 'CSV', '/NH'], { encoding: 'utf8', windowsHide: true, maxBuffer: 2 ** 24 });
  if (said.status !== 0 || !/"tasklist\.exe"/i.test(said.stdout)) return 'unknown: tasklist gave no list';
  return (/^"(javaw|shipbreaker)\.exe"/im.exec(said.stdout) || ['', ''])[1];
}
const otherClient = () => listJavaProcesses().some((p) => /assetIndex|org\.prismlauncher|forgeclient|neoforgeclient/i.test(p.cmd) && !isNeighbour(p.pid));

async function play(test) {
  const open = authorPlays() || (otherClient() ? 'another test client' : '');
  if (open) { console.log(`NOT STARTED, a game is open (${open})`); process.exit(6); }
  const free = os.freemem() / 2 ** 30;
  if (free < NEEDS_GB) { console.log(`NOT STARTED, ${free.toFixed(1)} GB free, wants ${NEEDS_GB}`); process.exit(7); }
  const game = prepare(test), begun = Date.now();
  const java = spawn(path.join(env.jdk, 'bin/java.exe'), commandLine(game), { cwd: game, windowsHide: true, stdio: ['ignore', fs.openSync(path.join(game, 'console.log'), 'w'), fs.openSync(path.join(game, 'stderr.log'), 'w')] });
  console.log(`started pid ${java.pid}, ${game}`);
  const end = () => java.kill();
  process.on('exit', end);
  let why = '';
  const guard = setInterval(() => {
    const g = authorPlays();
    if (!why && g && !g.startsWith('unknown')) { why = `the author started a game (${g})`; end(); }
    // a game whose mods don't load shows that on a screen and never ends by itself
    else if (!why && fs.existsSync(path.join(game, 'crash-reports'))) { why = 'it wrote a crash report'; setTimeout(end, 2000); }
  }, 5000);
  const limit = setTimeout(() => {
    why = `over ${MINUTES} minutes`;
    spawnSync(path.join(env.jdk, 'bin/jstack.exe'), [String(java.pid)], { stdio: ['ignore', fs.openSync(path.join(game, 'jstack.txt'), 'w'), 'ignore'] });
    end();
  }, MINUTES * 60000);
  const code = await new Promise((r) => java.on('exit', r));
  clearInterval(guard);
  clearTimeout(limit);
  process.off('exit', end);
  const log = fs.readFileSync(path.join(game, 'console.log'), 'utf8').split(/\r?\n/);
  console.log(log.filter((l) => /STEP FAILED|\/(ERROR|FATAL)\]|cannot teleport|Mixin apply failed/.test(l)).slice(0, 25).map((l) => l.slice(0, 300)).join('\n'));
  console.log(`exit ${code} after ${Math.round((Date.now() - begun) / 1000)} s, ${free.toFixed(1)} GB was free${why ? ', STOPPED: ' + why : ''}${fs.existsSync(path.join(game, 'crash-reports')) ? ', CRASH REPORT' : ''}`);
  if (/author/.test(why)) process.exit(6);
  if (/crash report/.test(why)) for (const f of files(path.join(game, 'crash-reports'))) console.log(fs.readFileSync(f, 'utf8').split(/\r?\n/).filter((l) => /^Description|Failure message|Currently,/.test(l.trim())).slice(0, 20).join('\n'));
  if (!fs.existsSync(path.join(game, 'results.jsonl'))) return 1;
  const judged = spawnSync(process.execPath, [path.join(__dirname, 'check.js'), game, ...(golem ? ['--golem'] : [])], { stdio: 'inherit' }).status;
  return code === 0 ? judged || (lights ? pairs(game) : 0) : 1;
}

/** The single pictures go into a folder of their own and their sheets into "shots", which is all that leaves another PC: 15 MB in place of 80. */
function pairs(game) {
  const shots = path.join(game, 'shots'), into = path.join(game, 'pairs');
  fs.mkdirSync(into);
  for (const f of fs.readdirSync(shots)) if (/-(real|tiny)\.png$/.test(f)) fs.renameSync(path.join(shots, f), path.join(into, f));
  return spawnSync(path.join(env.jdk, 'bin/java.exe'), [path.join(__dirname, 'Pairs.java'), into], { stdio: 'inherit' }).status === 0 ? 0 : 1;
}

(async () => {
  // a compile by itself takes a build slot, so that it never runs inside another session's measurement
  const code = argv[0] === 'build' ? inSlot(__filename, argv, 'Truly tiny: compile the test mod') : null;
  if (code !== null) return void (process.exitCode = code);
  fs.mkdirSync(work, { recursive: true });
  const test = build();
  if (argv[0] === 'build') return;
  process.exitCode = await play(test);
})();
