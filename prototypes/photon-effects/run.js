// Works Gobo, the spell editor, and plays casts from saved files, in a small hidden, muted client. See README.md.
//
//   node run.js build                     compile the test mod only
//   node run.js [--scenes gobo,player]    compile, play the scenes, say what held; cost, machine, orb and orb-cost only when named
//   --heddle <jar>, --gobo <jar>          default: this checkout's own builds
//   --work <folder>                       results and the small game folder (default ~/faetouched-photon-proof)
//   --visible                             on the author's desktop. Without it nobody sees the client (tools/hidden-desktop.js)
//
// The client needs a turn of the whole computer:
//   node tools/line.js add --kind whole --what "..." -- node tools/headless-test.js whole --minutes 8 --what "..." -- node prototypes/photon-effects/run.js
// Nothing is written into the author's game. Exit code 6: Minecraft, Shipbreaker or another client is open; 7: too little free memory.
'use strict';
const fs = require('fs');
const os = require('os');
const path = require('path');
const { spawn, spawnSync } = require('child_process');
const env = require('../performance/env.js');
const { listJavaProcesses } = require(path.join(env.repo, 'tools/headless-test.js'));
const isNeighbour = require(path.join(env.repo, 'tools/headless-slots.js')).neighbours(); // the other test client, when the line lets two run
const { inSlot } = require(path.join(env.repo, 'tools/build-in-slot.js'));
const hidden = require(path.join(env.repo, 'tools/hidden-desktop.js'));

const argv = process.argv.slice(2);
if (argv[0] !== 'build' && hidden.again(argv)) return;
const option = (k) => { const i = argv.indexOf('--' + k); return i < 0 ? null : argv[i + 1] || env.fail(`--${k} wants a value`); };
const work = path.resolve(option('work') || path.join(os.homedir(), 'faetouched-photon-proof'));
if (work.startsWith(path.join(env.main, 'minecraft'))) env.fail('the work folder may not be inside the game');
const scenes = option('scenes') || 'gobo,player';
const NEEDS_GB = 7.5; // 3 of heap, about 1.5 beside it, 3 to spare
const MINUTES = 6;
const pack = path.join(env.main, 'minecraft');
const slash = (p) => p.split(path.sep).join('/');

function ourJar(mod) {
  const version = /^mod_version=(.+)$/m.exec(fs.readFileSync(path.join(env.repo, 'suite', mod, 'gradle.properties'), 'utf8'))[1].trim();
  const jar = path.resolve(option(mod) || path.join(env.repo, 'suite', mod, 'build/libs', `${mod}-${version}.jar`));
  if (!fs.existsSync(jar)) env.fail(`no ${jar}: run "node tools/suite.js gradle :heddle:jar :gobo:jar" first`);
  return jar;
}
const ours = [ourJar('heddle'), ourJar('gobo')];
function packJar(start) {
  const hit = fs.readdirSync(path.join(pack, 'mods')).filter((f) => f.startsWith(start) && f.endsWith('.jar'));
  if (hit.length !== 1) env.fail(`${hit.length} jars in the pack start with ${start}`);
  return path.join(pack, 'mods', hit[0]);
}
const machine = scenes.split(',').includes('machine');
const jars = ['photon-neoforge', 'ldlib2-neoforge', 'sodium-neoforge', 'iris-neoforge', ...(machine ? ['Multiblocked2-', 'create-1.21.1-'] : [])].map(packJar);
// the version that the author's instance is set to
const neoforge = JSON.parse(fs.readFileSync(path.join(env.main, 'mmc-pack.json'), 'utf8')).components.find((c) => c.uid === 'net.neoforged').version;

function build() {
  const merged = [env.repo, env.main].map((d) => path.join(d, `suite/heddle/build/moddev/artifacts/neoforge-${neoforge}-merged.jar`)).find((p) => fs.existsSync(p));
  if (!merged) env.fail(`no neoforge-${neoforge}-merged.jar in this checkout or the main one: run "node tools/suite.js gradle :heddle:jar" first`);
  // LDLib2 keeps two layout libraries inside its jar, and its classes name them
  const inner = path.join(work, 'inner');
  fs.mkdirSync(inner, { recursive: true });
  for (const j of jars.slice(0, 2)) spawnSync(path.join(env.jdk, 'bin/jar.exe'), ['xf', j, 'META-INF/jarjar'], { cwd: inner });
  const nested = path.join(inner, 'META-INF/jarjar');
  const cp = [merged, ...ours, ...jars.slice(0, 2), ...fs.readdirSync(nested).filter((f) => f.endsWith('.jar')).map((f) => path.join(nested, f))];
  const walk = (d) => {
    for (const e of fs.existsSync(d) ? fs.readdirSync(d, { withFileTypes: true }) : []) {
      const p = path.join(d, e.name);
      if (e.isDirectory()) walk(p);
      else if (p.endsWith('.jar') && !/natives|srg|sources|slim|extra/.test(p)) cp.push(p);
    }
  };
  for (const d of ['org/lwjgl', 'org/slf4j', 'org/joml', 'it/unimi/dsi/fastutil', 'net/neoforged/bus', 'net/neoforged/fancymodloader', 'net/neoforged/mergetool', 'com/mojang/authlib', 'com/mojang/brigadier',
    'com/mojang/datafixerupper', 'com/mojang/logging', 'io/netty', 'com/google/guava', 'com/google/code/gson', 'com/github/oshi', 'org/apache/maven']) walk(path.join(env.libraries, d));
  const out = path.join(work, 'classes'), src = path.join(__dirname, 'mod/src/photonproof'), args = path.join(work, 'javac.args'), jar = path.join(work, 'photonproof.jar');
  fs.rmSync(out, { recursive: true, force: true });
  fs.mkdirSync(out, { recursive: true });
  fs.writeFileSync(args, ['-proc:none', '-nowarn', '--release', '21', '-d', `"${slash(out)}"`, '-sourcepath', `"${slash(path.dirname(src))}"`, '-cp', `"${cp.map(slash).join(';')}"`,
    ...fs.readdirSync(src).map((f) => `"${slash(path.join(src, f))}"`)].join('\n'));
  let r = spawnSync(path.join(env.jdk, 'bin/javac.exe'), ['@' + args], { encoding: 'utf8' });
  if (r.status !== 0) env.fail('javac failed\n' + String(r.stderr || r.error).slice(0, 9000));
  fs.cpSync(path.join(__dirname, 'mod/res'), out, { recursive: true });
  // the pictures of the pack's own effects that a scene shows
  for (const p of ['sheerie_glow.png', 'sheerie_mist.png']) fs.cpSync(path.join(env.repo, 'minecraft/kubejs/assets/faetouched/textures/particle', p), path.join(out, 'assets/faetouched/textures/particle', p));
  r = spawnSync(path.join(env.jdk, 'bin/jar.exe'), ['--create', '--file', jar, '-C', out, '.'], { encoding: 'utf8' });
  if (r.status !== 0) env.fail('jar failed\n' + r.stderr);
  console.log('built ' + jar);
  return jar;
}

/** A game folder of its own for this run: only these mods, silent, asking nobody anything. */
function prepare(test) {
  const game = path.join(work, 'runs', new Date().toISOString().slice(0, 19).replace(/[^0-9]/g, '-'));
  for (const d of ['mods', 'config', 'shaderpacks']) fs.mkdirSync(path.join(game, d), { recursive: true });
  for (const j of [...jars, ...ours, test]) fs.copyFileSync(j, path.join(game, 'mods', path.basename(j)));
  for (const c of ['sodium-options.json', 'iris.properties']) if (fs.existsSync(path.join(pack, 'config', c))) fs.copyFileSync(path.join(pack, 'config', c), path.join(game, 'config', c));
  for (const n of fs.readdirSync(path.join(pack, 'shaderpacks')).filter((x) => /^ComplementaryReimagined.*(zip|txt)$/.test(x))) fs.copyFileSync(path.join(pack, 'shaderpacks', n), path.join(game, 'shaderpacks', n));
  // the pictures begin without shaders; the cost scene turns them on itself
  const iris = path.join(game, 'config/iris.properties');
  if (!fs.existsSync(iris)) env.fail('the pack has no iris.properties, so no shader pack is chosen');
  fs.writeFileSync(iris, fs.readFileSync(iris, 'utf8').replace(/^enableShaders=.*$/m, 'enableShaders=false'));
  fs.writeFileSync(path.join(game, 'options.txt'), ['version:3955', 'soundCategory_master:0.0', 'onboardAccessibility:false', 'tutorialStep:none', 'skipMultiplayerWarning:true', 'joinedFirstServer:true',
    'pauseOnLostFocus:false', 'narrator:0', 'fullscreen:false', 'renderDistance:6', 'simulationDistance:5', 'maxFps:260', 'enableVsync:false', 'guiScale:1', 'renderClouds:"false"', 'bobView:false',
    ...(machine ? ['resourcePacks:["vanilla","mod_resources","file/ours"]'] : []), ''].join('\n'));
  if (machine) { // the machine's file, and our own model and picture of it, as this checkout has them
    fs.cpSync(path.join(env.repo, 'minecraft/ldlib2/assets/mbd2'), path.join(game, 'ldlib2/assets/mbd2'), { recursive: true });
    const looks = path.join(game, 'resourcepacks/ours');
    for (const p of ['models/block/gas_vent_kinetic.json', 'textures/block/gas_vent.png']) fs.cpSync(path.join(env.repo, 'minecraft/kubejs/assets/faetouched', p), path.join(looks, 'assets/faetouched', p));
    fs.writeFileSync(path.join(looks, 'pack.mcmeta'), '{"pack":{"pack_format":34,"description":"the machine under test"}}');
  }
  return game;
}

/** What Prism's launcher hands to Java, from the installer and the metadata Prism downloaded. No account is read: an offline test name. */
function commandLine(game) {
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
  cp.add(`${base}/com/mojang/minecraft/1.21.1/minecraft-1.21.1-client.jar`);
  const sub = (s) => s.split('${library_directory}').join(base).split('${classpath_separator}').join(';').split('${version_name}').join('minecraft-1.21.1-client');
  return ['-Xms512m', '-Xmx3g', '-Dphotonproof.scenes=' + scenes, ...v.arguments.jvm.map(sub), '-cp', [...cp].join(';'), v.mainClass, ...v.arguments.game,
    '--username', 'PhotonTest', '--version', '1.21.1', '--gameDir', game, '--assetsDir', path.join(env.prism, 'assets'), '--assetIndex', '17', '--uuid', '00000000000040008000000000000005',
    '--accessToken', '0', '--userType', 'legacy', '--versionType', 'release', '--width', '1600', '--height', '900'];
}

/** The game the author has open, or ''. Prism runs Minecraft as javaw.exe; ours is java.exe. The line doesn't look for Shipbreaker. */
function authorPlays() {
  const said = spawnSync('tasklist', ['/FO', 'CSV', '/NH'], { encoding: 'utf8', maxBuffer: 2 ** 24 });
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
  const guard = setInterval(() => { const g = authorPlays(); if (!why && g && !g.startsWith('unknown')) { why = `the author started a game (${g})`; end(); } }, 5000);
  const limit = setTimeout(() => { why = `over ${MINUTES} minutes`; end(); }, MINUTES * 60000);
  const code = await new Promise((r) => java.on('exit', r));
  clearInterval(guard);
  clearTimeout(limit);
  process.off('exit', end);
  const log = fs.readFileSync(path.join(game, 'console.log'), 'utf8').split(/\r?\n/);
  const said = log.filter((l) => l.includes('PROOF {')).map((l) => JSON.parse(l.slice(l.indexOf('PROOF {') + 6)));
  for (const s of said) console.log(JSON.stringify(s));
  console.log(log.filter((l) => /STEP FAILED|\/(ERROR|FATAL)\]|\[Iris compat\]|Parent transform/.test(l)).slice(0, 25).map((l) => l.slice(0, 300)).join('\n'));
  const checks = said.filter((s) => 'check' in s), bad = checks.filter((s) => !s.ok), over = log.some((l) => l.includes('PROOF OVER'));
  console.log(`exit ${code} after ${Math.round((Date.now() - begun) / 1000)} s${why ? ', STOPPED: ' + why : ''}; ${checks.length} checks, ${bad.length} failed${over ? '' : '; IT DID NOT REACH THE END'}`);
  if (/author/.test(why)) process.exit(6);
  return code === 0 && over && checks.length > 0 && !bad.length;
}

(async () => {
  // a compile by itself takes a build slot, so that it never runs inside another session's measurement
  const code = argv[0] === 'build' ? inSlot(__filename, argv, 'Photon proof: compile the test mod') : null;
  if (code !== null) return void (process.exitCode = code);
  fs.mkdirSync(work, { recursive: true });
  const test = build();
  if (argv[0] === 'build') return;
  process.exitCode = await play(test) ? 0 : 1;
})();
