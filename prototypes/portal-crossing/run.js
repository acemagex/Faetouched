// Walks a hidden client through a portal, with and without our fixes, and judges what mods were told. See README.md.
//
//   node run.js build    compile the test mod only
//   node run.js          compile, play the scenes in two or three small clients one after another, judge them
//
//   --fixes <jar> --heddle <jar> --stint <jar>   default: this checkout's own build
//   --stint-before <jar>                         a Stint that still forgets a player at a crossing, to show that fault (a third client)
//   --scenes stint                               only the crossing beside a stint, with the fix on
//   --scenes photon                              Photon's effects beside portals, with immersive_portals_photon on and off (check-photon.js)
//   --add <jar>                                  this jar in place of the pack's own of the same mod, e.g. a newer Photon (may repeat)
//   --work <folder>                              results and the small game folder (default ~/faetouched-portal-crossing)
//   --visible                                    on the author's desktop. Without it nobody sees the clients (tools/hidden-desktop.js)
//
// The clients need a turn of the whole computer:
//   node tools/line.js add --what "..." -- node tools/headless-test.js whole --minutes 20 -- node prototypes/portal-crossing/run.js
// Nothing is written into the author's game. Exit code 6: the author's game or another client runs; 7: too little free memory.
'use strict';
const fs = require('fs');
const os = require('os');
const path = require('path');
const { spawn, spawnSync } = require('child_process');
const env = require('../performance/env.js');
const { listJavaProcesses } = require(path.join(env.repo, 'tools/headless-test.js'));
const isNeighbour = require(path.join(env.repo, 'tools/headless-slots.js')).neighbours(); // the other test client, when the line lets two run
const hidden = require(path.join(env.repo, 'tools/hidden-desktop.js'));

const argv = process.argv.slice(2);
if (argv[0] !== 'build' && hidden.again(argv)) return;
const option = (k) => { const i = argv.indexOf('--' + k); return i < 0 ? null : path.resolve(argv[i + 1] || env.fail(`--${k} wants a value`)); };
const work = option('work') || path.join(os.homedir(), 'faetouched-portal-crossing');
if (path.resolve(work).startsWith(path.join(env.main, 'minecraft'))) env.fail('the work folder may not be inside the game');
const game = path.join(work, 'game');
const scenes = argv.includes('--scenes') ? argv[argv.indexOf('--scenes') + 1] : '';
if (!['', 'stint', 'photon'].includes(scenes)) env.fail('--scenes wants stint or photon');
const onlyStint = scenes === 'stint', photon = scenes === 'photon';
const NEEDS_GB = 7.5; // 2 of heap (3 with the shader pack), about 1.5 beside it, the rest to spare
const MINUTES = 7;
const slash = (p) => p.split(path.sep).join('/');

function built(folder, name) {
  const version = /^mod_version=(.+)$/m.exec(fs.readFileSync(path.join(env.repo, folder, 'gradle.properties'), 'utf8'))[1].trim();
  return path.join(env.repo, folder, 'build/libs', `${name}-${version}.jar`);
}
const added = argv.flatMap((a, i) => (a === '--add' ? [path.resolve(argv[i + 1] || env.fail('--add wants a jar'))] : []));
function packJar(start) {
  const own = added.filter((f) => path.basename(f).startsWith(start));
  if (own.length === 1) return own[0];
  const hit = fs.readdirSync(path.join(env.main, 'minecraft/mods')).filter((f) => f.startsWith(start) && f.endsWith('.jar'));
  if (hit.length !== 1) env.fail(`${hit.length} jars in the pack start with ${start}`);
  return path.join(env.main, 'minecraft/mods', hit[0]);
}
// for Photon's scene our two mods are only compiled against, so the pack's own jars will do
const jars = {
  fixes: option('fixes') || built('fixes', 'faetouched_fixes'),
  heddle: option('heddle') || (photon ? packJar('heddle-') : built('suite/heddle', 'heddle')),
  stint: option('stint') || (photon ? packJar('stint-') : built('suite/stint', 'stint')),
  before: option('stint-before'),
};
for (const j of Object.values(jars)) if (j && !fs.existsSync(j)) env.fail('no such jar: ' + j);
const fromPack = ['immersive_portals-', 'cloth-config-', 'sodium-neoforge-'].map(packJar);
const photonJars = ['photon-neoforge-', 'ldlib2-neoforge-'].map(packJar);
const iris = photon ? [packJar('iris-neoforge-')] : [];

function build() {
  const artifacts = path.join(env.main, 'suite/heddle/build/moddev/artifacts');
  const merged = fs.existsSync(artifacts) && fs.readdirSync(artifacts).find((f) => f.endsWith('-merged.jar'));
  if (!merged) env.fail(`no *-merged.jar in ${artifacts}: run "node tools/suite.js gradle :heddle:compileJava" in the main checkout first`);
  // LDLib2 keeps libraries inside its jar, and its classes name them
  const inner = path.join(work, 'inner');
  fs.rmSync(inner, { recursive: true, force: true });
  fs.mkdirSync(inner, { recursive: true });
  for (const j of photonJars) spawnSync(path.join(env.jdk, 'bin/jar.exe'), ['xf', j, 'META-INF/jarjar'], { cwd: inner });
  const nested = path.join(inner, 'META-INF/jarjar');
  const cp = [path.join(artifacts, merged), fromPack[0], jars.heddle, jars.stint, ...photonJars, ...fs.readdirSync(nested).filter((f) => f.endsWith('.jar')).map((f) => path.join(nested, f))];
  const walk = (d) => {
    for (const e of fs.existsSync(d) ? fs.readdirSync(d, { withFileTypes: true }) : []) {
      const p = path.join(d, e.name);
      if (e.isDirectory()) walk(p);
      else if (p.endsWith('.jar') && !/natives|srg|sources|slim|extra/.test(p)) cp.push(p);
    }
  };
  for (const d of ['org/lwjgl', 'org/slf4j', 'org/joml', 'it/unimi/dsi/fastutil', 'net/neoforged/bus', 'net/neoforged/fancymodloader', 'net/neoforged/mergetool', 'net/fabricmc/sponge-mixin',
    'com/mojang/authlib', 'com/mojang/brigadier', 'com/mojang/datafixerupper', 'com/mojang/logging', 'io/netty', 'com/google/guava', 'com/google/code/gson', 'com/github/oshi', 'org/apache/maven', 'org/jetbrains']) walk(path.join(env.libraries, d));
  const out = path.join(work, 'classes'), src = path.join(__dirname, 'mod/src/portalcross'), args = path.join(work, 'javac.args'), jar = path.join(work, 'portalcross.jar');
  fs.rmSync(out, { recursive: true, force: true });
  fs.mkdirSync(out, { recursive: true });
  fs.writeFileSync(args, ['-proc:none', '-nowarn', '--release', '21', '-d', `"${slash(out)}"`, '-sourcepath', `"${slash(path.dirname(src))}"`, '-cp', `"${cp.map(slash).join(';')}"`, ...fs.readdirSync(src).map((f) => `"${slash(path.join(src, f))}"`)].join('\n'));
  let r = spawnSync(path.join(env.jdk, 'bin/javac.exe'), ['@' + args], { encoding: 'utf8' });
  if (r.status !== 0) env.fail('javac failed\n' + String(r.stderr || r.error).slice(0, 6000));
  fs.cpSync(path.join(__dirname, 'mod/res'), out, { recursive: true });
  r = spawnSync(path.join(env.jdk, 'bin/jar.exe'), ['--create', '--file', jar, '-C', out, '.'], { encoding: 'utf8' });
  if (r.status !== 0) env.fail('jar failed\n' + r.stderr);
  console.log('built ' + jar);
  return jar;
}

/** A fresh game folder: only these mods, silent, with low distances, asking nobody anything. */
function prepare(mods) {
  fs.rmSync(game, { recursive: true, force: true });
  fs.mkdirSync(path.join(game, 'mods'), { recursive: true });
  fs.mkdirSync(path.join(game, 'config'));
  for (const j of mods) fs.copyFileSync(j, path.join(game, 'mods', path.basename(j)));
  fs.writeFileSync(path.join(game, 'options.txt'), ['version:3955', 'soundCategory_master:0.0', 'onboardAccessibility:false', 'tutorialStep:none', 'skipMultiplayerWarning:true', 'joinedFirstServer:true',
    'pauseOnLostFocus:false', 'narrator:0', 'fullscreen:false', 'renderDistance:6', 'simulationDistance:5', 'maxFps:60', ''].join('\n'));
  fs.writeFileSync(path.join(game, 'config/immersive_portals.json'), JSON.stringify({ checkModInfoFromInternet: false, enableUpdateNotification: false, initialScreenShown: true }, null, 2));
  if (!photon) return;
  // the pack's own choice of how effects are laid over the picture, and its shader pack, off until the scene switches it on
  const pack = path.join(env.main, 'minecraft');
  fs.copyFileSync(path.join(pack, 'config/photon-client.toml'), path.join(game, 'config/photon-client.toml'));
  const set = fs.readFileSync(path.join(pack, 'config/iris.properties'), 'utf8'), chosen = (/^shaderPack=(.+)$/m.exec(set) || [])[1];
  if (!chosen || !fs.existsSync(path.join(pack, 'shaderpacks', chosen.trim()))) env.fail('the pack has no shader pack chosen');
  fs.writeFileSync(path.join(game, 'config/iris.properties'), set.replace(/^enableShaders=.*$/m, 'enableShaders=false'));
  fs.mkdirSync(path.join(game, 'shaderpacks'), { recursive: true });
  for (const f of [chosen.trim(), chosen.trim() + '.txt']) if (fs.existsSync(path.join(pack, 'shaderpacks', f))) fs.copyFileSync(path.join(pack, 'shaderpacks', f), path.join(game, 'shaderpacks', f));
}

/** What Prism's launcher hands to Java, from the installer and the metadata Prism downloaded. No account is read: an offline test name. */
function commandLine(label, props) {
  // the version the instance is set to now: with an older one NeoForge shows an error screen, and the client waits on it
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
  const sub = (s) => s.split('${library_directory}').join(base).split('${classpath_separator}').join(';').split('${version_name}').join('minecraft-1.21.1-client');
  return ['-Xms512m', '-Xmx' + (photon ? 3 : 2) + 'g', '-Dportalcross.run=' + label, '-Dstint.test=true', ...props, ...v.arguments.jvm.map(sub), '-cp', [...cp].join(';'), v.mainClass, ...v.arguments.game,
    '--username', 'PortalTest', '--version', '1.21.1', '--gameDir', game, '--assetsDir', path.join(env.prism, 'assets'), '--assetIndex', '17', '--uuid', '00000000000040008000000000000001',
    '--accessToken', '0', '--userType', 'legacy', '--versionType', 'release', '--width', '1280', '--height', '720'];
}

// Prism runs the author's game as javaw.exe; ours is java.exe
const authorPlays = () => (spawnSync('tasklist', ['/FI', 'IMAGENAME eq javaw.exe', '/NH'], { encoding: 'utf8' }).stdout || '').toLowerCase().includes('javaw.exe');
const otherClient = () => listJavaProcesses().some((p) => /assetIndex|org\.prismlauncher|forgeclient|neoforgeclient/i.test(p.cmd) && !isNeighbour(p.pid));

async function play(label, mods, props) {
  if (authorPlays() || otherClient()) { console.log(label + ': NOT STARTED, a game client is running'); process.exit(6); }
  const free = os.freemem() / 2 ** 30;
  if (free < NEEDS_GB) { console.log(`${label}: NOT STARTED, ${free.toFixed(1)} GB free, wants ${NEEDS_GB}`); process.exit(7); }
  prepare(mods);
  const out = path.join(work, 'runs', label), begun = Date.now();
  fs.rmSync(out, { recursive: true, force: true });
  fs.mkdirSync(out, { recursive: true });
  const java = spawn(path.join(env.jdk, 'bin/java.exe'), commandLine(label, props), { cwd: game, stdio: ['ignore', fs.openSync(path.join(out, 'console.log'), 'w'), fs.openSync(path.join(out, 'stderr.log'), 'w')] });
  const end = () => java.kill();
  process.on('exit', end);
  let why = '';
  const guard = setInterval(() => { if (!why && authorPlays()) { why = 'the author started the game'; end(); } }, 5000);
  const limit = setTimeout(() => {
    why = `over ${MINUTES} minutes`;
    spawnSync(path.join(env.jdk, 'bin/jstack.exe'), [String(java.pid)], { stdio: ['ignore', fs.openSync(path.join(out, 'jstack.txt'), 'w'), 'ignore'] });
    end();
  }, MINUTES * 60000);
  const code = await new Promise((r) => java.on('exit', r));
  clearInterval(guard);
  clearTimeout(limit);
  process.off('exit', end);
  for (const f of ['logs/latest.log', 'logs/debug.log', 'crash-reports', 'shots']) if (fs.existsSync(path.join(game, f))) fs.cpSync(path.join(game, f), path.join(out, path.basename(f)), { recursive: true });
  console.log(`${label}: exit ${code} after ${Math.round((Date.now() - begun) / 1000)} s, ${free.toFixed(1)} GB was free${why ? ', STOPPED: ' + why : ''}${fs.existsSync(path.join(out, 'crash-reports')) ? ', CRASH REPORT' : ''}`);
  if (/author/.test(why)) process.exit(6);
  return out;
}

(async () => {
  fs.mkdirSync(work, { recursive: true });
  const test = build();
  if (argv[0] === 'build') return;
  if (photon) {
    const mods = [...fromPack, ...photonJars, ...iris, jars.fixes, test], scene = '-Dportalcross.scenes=photon';
    const on = await play('photon-on', mods, [scene]);
    const off = await play('photon-off', mods, [scene, '-Dportalcross.short=true', '-Dfaetouched.fixes.immersive_portals_photon=false']);
    process.exitCode = spawnSync(process.execPath, [path.join(__dirname, 'check-photon.js'), on, off], { stdio: 'inherit' }).status;
    return;
  }
  const base = [...fromPack, jars.fixes, jars.heddle, test];
  const runs = [await play('on', [...base, jars.stint], onlyStint ? ['-Dportalcross.scenes=stint'] : [])];
  if (!onlyStint) runs.push(await play('off', [...base, jars.stint], ['-Dportalcross.scenes=events', '-Dfaetouched.fixes.immersive_portals_crossing_events=false']));
  if (jars.before) runs.push(await play('stint-before', [...base, jars.before], ['-Dportalcross.scenes=stint']));
  process.exitCode = spawnSync(process.execPath, [path.join(__dirname, 'check.js'), ...(onlyStint ? ['--stint'] : []), ...runs], { stdio: 'inherit' }).status;
})();
