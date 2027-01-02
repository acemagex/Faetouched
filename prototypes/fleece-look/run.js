// Shows poor, plain and fine fleeces side by side in a small hidden, muted client, and measures fifty sheep. See README.md.
//
//   node run.js build         compile the test mod only (takes a build slot by itself)
//   node run.js               compile, play the scene, say what held; the pictures lie in the run's folder
//   --mods <folder>           the folder that holds suite/, where Heddle and Qualia are built (default: this checkout)
//   --only pictures|fifty     half of it: the pictures need no quiet computer, so a client turn does for them
//   --work <folder>           results and the small game folder (default local/temp/fleece-look)
//   --visible                 on the author's desktop. Without it nobody sees the client (tools/hidden-desktop.js)
//
// The client needs a turn of the whole computer:
//   node tools/line.js add --kind whole --what "..." -- node tools/headless-test.js whole --minutes 9 --what "..." -- node prototypes/fleece-look/run.js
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
const { tempRoot } = require(path.join(env.repo, 'tools/temp.js'));

const argv = process.argv.slice(2);
if (argv[0] !== 'build' && hidden.again(argv)) return;
const option = (k) => { const i = argv.indexOf('--' + k); return i < 0 ? null : argv[i + 1] || env.fail(`--${k} wants a value`); };
const work = path.resolve(option('work') || path.join(tempRoot(), 'fleece-look'));
if (work.startsWith(path.join(env.main, 'minecraft'))) env.fail('the work folder may not be inside the game');
const only = option('only') || '';
if (!['', 'pictures', 'fifty'].includes(only)) env.fail('--only is pictures or fifty');
const NEEDS_GB = 7.5; // 3 of heap, about 1.5 beside it, 3 to spare
const MINUTES = 8;
const pack = path.join(env.main, 'minecraft');
const slash = (p) => p.split(path.sep).join('/');

/** The jar of the version that the checkout holds; an older one may lie beside it. */
function built(mod) {
  const at = path.join(path.resolve(option('mods') || env.repo), 'suite', mod);
  const jar = path.join(at, 'build/libs', `${mod}-${/^mod_version=(\S+)/m.exec(fs.readFileSync(path.join(at, 'gradle.properties'), 'utf8'))[1]}.jar`);
  if (!fs.existsSync(jar)) env.fail(`no ${jar}: run "node tools/suite.js gradle :heddle:jar :qualia:jar" first`);
  return jar;
}
const ours = ['heddle', 'qualia'].map(built);
function packJar(start) {
  const hit = fs.readdirSync(path.join(pack, 'mods')).filter((f) => f.startsWith(start) && f.endsWith('.jar'));
  if (hit.length !== 1) env.fail(`${hit.length} jars in the pack start with ${start}`);
  return path.join(pack, 'mods', hit[0]);
}
const jars = ['sodium-neoforge', 'iris-neoforge', 'ImmediatelyFast-NeoForge'].map(packJar);
// the version that the author's instance is set to
const neoforge = JSON.parse(fs.readFileSync(path.join(env.main, 'mmc-pack.json'), 'utf8')).components.find((c) => c.uid === 'net.neoforged').version;

function build() {
  // the suite is compiled against an older NeoForge than the pack plays
  const artifacts = [path.resolve(option('mods') || env.repo), env.main].map((d) => path.join(d, 'suite/heddle/build/moddev/artifacts')).find((d) => fs.existsSync(d) && fs.readdirSync(d).some((f) => f.endsWith('-merged.jar')));
  if (!artifacts) env.fail('no *-merged.jar of the game: run "node tools/suite.js gradle :heddle:jar" once');
  const merged = path.join(artifacts, fs.readdirSync(artifacts).filter((f) => f.endsWith('-merged.jar')).sort().at(-1));
  const cp = [merged, ...ours];
  const walk = (d) => {
    for (const e of fs.existsSync(d) ? fs.readdirSync(d, { withFileTypes: true }) : []) {
      const p = path.join(d, e.name);
      if (e.isDirectory()) walk(p);
      else if (p.endsWith('.jar') && !/natives|srg|sources|slim|extra/.test(p)) cp.push(p);
    }
  };
  for (const d of ['org/lwjgl', 'org/slf4j', 'org/joml', 'it/unimi/dsi/fastutil', 'net/neoforged/bus', 'net/neoforged/fancymodloader', 'net/neoforged/mergetool', 'com/mojang/authlib', 'com/mojang/brigadier',
    'com/mojang/datafixerupper', 'com/mojang/logging', 'io/netty', 'com/google/guava', 'com/google/code/gson', 'com/github/oshi', 'org/apache/maven', 'net/fabricmc/sponge-mixin']) walk(path.join(env.libraries, d));
  const out = path.join(work, 'classes'), src = path.join(__dirname, 'mod/src'), args = path.join(work, 'javac.args'), jar = path.join(work, 'fleecelook.jar');
  fs.rmSync(out, { recursive: true, force: true });
  fs.mkdirSync(out, { recursive: true });
  fs.writeFileSync(args, ['-proc:none', '-nowarn', '--release', '21', '-d', `"${slash(out)}"`, '-sourcepath', `"${slash(src)}"`, '-cp', `"${cp.map(slash).join(';')}"`,
    ...fs.readdirSync(src, { recursive: true }).filter((f) => f.endsWith('.java')).map((f) => `"${slash(path.join(src, f))}"`)].join('\n'));
  let r = spawnSync(path.join(env.jdk, 'bin/javac.exe'), ['@' + args], { encoding: 'utf8' });
  if (r.status !== 0) env.fail('javac failed\n' + String(r.stderr || r.error).slice(0, 9000));
  fs.cpSync(path.join(__dirname, 'mod/res'), out, { recursive: true });
  // Bare.java cuts its holes into the game's own wool, which lies in the work folder only, never in git
  const art = path.join(out, 'assets/fleecelook/textures/entity/sheep/fleece_bare.png');
  r = spawnSync(path.join(env.jdk, 'bin/java.exe'), [path.join(__dirname, 'Bare.java'), path.join(env.libraries, 'com/mojang/minecraft/1.21.1/minecraft-1.21.1-client.jar'), art], { encoding: 'utf8' });
  if (r.status !== 0) env.fail('no texture with bare patches\n' + r.stderr);
  // about as many qualia as the pack declares, so that a lookup takes as long as it does there
  const quale = path.join(out, 'data/fleecelook/qualia/quale');
  for (let i = 0; i < 44; i++) fs.writeFileSync(path.join(quale, `other_${i}.json`), JSON.stringify({ format: 1, shape: 'percentage', carriers: ['item'] }));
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
  // the pictures begin without shaders; the scene turns them on itself
  const iris = path.join(game, 'config/iris.properties');
  if (!fs.existsSync(iris)) env.fail('the pack has no iris.properties, so no shader pack is chosen');
  fs.writeFileSync(iris, fs.readFileSync(iris, 'utf8').replace(/^enableShaders=.*$/m, 'enableShaders=false'));
  // without NeoForge's early window, which now and then trips over its own settings at the start
  fs.writeFileSync(path.join(game, 'config/fml.toml'), 'earlyWindowControl = false\n');
  fs.writeFileSync(path.join(game, 'options.txt'), ['version:3955', 'soundCategory_master:0.0', 'onboardAccessibility:false', 'tutorialStep:none', 'skipMultiplayerWarning:true', 'joinedFirstServer:true',
    'pauseOnLostFocus:false', 'narrator:0', 'fullscreen:false', 'renderDistance:6', 'simulationDistance:5', 'maxFps:260', 'enableVsync:false', 'guiScale:2', 'renderClouds:"false"', 'bobView:false', ''].join('\n'));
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
  return ['-Xms512m', '-Xmx3g', '-XX:+ExitOnOutOfMemoryError', '-Dmixin.debug.export=true', `-Dfleecelook.only=${only}`, ...v.arguments.jvm.map(sub), '-cp', [...cp].join(';'), v.mainClass, ...v.arguments.game,
    '--username', 'FleeceLook', '--version', '1.21.1', '--gameDir', game, '--assetsDir', path.join(env.prism, 'assets'), '--assetIndex', '17', '--uuid', '00000000000040008000000000000020',
    '--accessToken', '0', '--userType', 'legacy', '--versionType', 'release', '--width', '1600', '--height', '900'];
}

/** The game the author has open, or ''. Prism runs Minecraft as javaw.exe; ours is java.exe. The line doesn't look for Shipbreaker. */
function authorPlays() {
  const said = spawnSync('tasklist', ['/FO', 'CSV', '/NH'], { encoding: 'utf8', maxBuffer: 2 ** 24 });
  if (said.status !== 0 || !/"tasklist\.exe"/i.test(said.stdout)) return 'unknown: tasklist gave no list';
  return (/^"(javaw|shipbreaker)\.exe"/im.exec(said.stdout) || ['', ''])[1];
}
const otherClient = () => listJavaProcesses().some((p) => /assetIndex|org\.prismlauncher|forgeclient|neoforgeclient/i.test(p.cmd) && !isNeighbour(p.pid));

async function play(test, again = false) {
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
  const limit = setTimeout(() => { why = `over ${MINUTES} minutes`; end(); }, MINUTES * 60000);
  const code = await new Promise((r) => java.on('exit', r));
  clearInterval(guard);
  clearTimeout(limit);
  process.off('exit', end);
  // NeoForge reads fml.toml twice at the start, and its early window may ask for a value while the second reading has only begun
  const reports = path.join(game, 'crash-reports');
  const raced = fs.existsSync(reports) && fs.readdirSync(reports).some((f) => /FMLConfig\.getBoolConfigValue[\s\S]*DisplayWindow\.initRender/.test(fs.readFileSync(path.join(reports, f), 'utf8')));
  if (raced && !again) {
    console.log('NeoForge\'s early window tripped over its own settings (a race at the start): once more');
    return play(test, true);
  }
  const log = fs.readFileSync(path.join(game, 'console.log'), 'utf8').split(/\r?\n/);
  const said = log.filter((l) => l.includes('PROOF {')).map((l) => JSON.parse(l.slice(l.indexOf('PROOF {') + 6)));
  for (const s of said) console.log(JSON.stringify(s));
  console.log(log.filter((l) => /STEP FAILED|\/(ERROR|FATAL)\]|\[Iris compat\]|Parent transform/.test(l)).slice(0, 25).map((l) => l.slice(0, 300)).join('\n'));
  // what Mixin made of the wool layer: each place that reads its texture or its model must ask Qualia
  const made = path.join(game, '.mixin.out/class/net/minecraft/client/renderer/entity/layers/SheepFurLayer.class');
  const asm = fs.existsSync(made) ? spawnSync(path.join(env.jdk, 'bin/javap.exe'), ['-c', '-p', made], { encoding: 'utf8' }).stdout : '';
  const asks = (what) => asm.split(/\r?\n/).filter((l) => l.includes('invoke') && l.includes(`qualia$${what}:`)).length;
  const texture = asks('fleece'), model = asks('fleeceModel'), colour = asks('fleeceColour');
  said.push({ check: `the wool and the outline both ask Qualia: ${texture} times for the texture, ${model} for the model; the wool ${colour} time for its colour`, ok: texture === 2 && model === 5 && colour === 1 });
  const lost = log.filter((l) => l.includes('there is no texture fleecelook:textures/entity/sheep/gone.png')).length;
  said.push({ check: `a missing texture is named in the log: ${lost} times`, ok: lost > 0 });
  for (const s of said.slice(-2)) console.log(JSON.stringify(s));
  const checks = said.filter((s) => 'check' in s), bad = checks.filter((s) => !s.ok), over = log.some((l) => l.includes('PROOF OVER'));
  console.log(`exit ${code} after ${Math.round((Date.now() - begun) / 1000)} s${why ? ', STOPPED: ' + why : ''}; ${checks.length} checks, ${bad.length} failed${over ? '' : '; IT DID NOT REACH THE END'}`);
  if (/author/.test(why)) process.exit(6);
  return code === 0 && over && checks.length > 0 && !bad.length;
}

(async () => {
  // a compile by itself takes a build slot, so that it never runs inside another session's measurement
  const code = argv[0] === 'build' ? inSlot(__filename, argv, 'Fleece: compile the test mod') : null;
  if (code !== null) return void (process.exitCode = code);
  fs.mkdirSync(work, { recursive: true });
  const test = build();
  if (argv[0] === 'build') return;
  process.exit(await play(test) ? 0 : 1);
})();
