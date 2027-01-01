// Wicket's waking screen and its menu, looked at by a hidden, muted test client. See README.md.
//
//   node run.js build    compile the test mod only
//   node run.js          Wicket alone with the game
//   node run.js mods     beside the pack's mods that draw on screens, with the pack's settings of theirs
//
//   --work <folder>      results and the game folder (default ~/faetouched-wicket-waking)
//   --visible            on the author's desktop. Without it nobody sees the client (tools/hidden-desktop.js)
//
// First Wicket's jar: node tools/suite.js gradle :wicket:build
// It needs a turn of the whole computer, since it measures:
//   node tools/line.js add --what "..." -- node tools/headless-test.js whole --minutes 6 -- node prototypes/wicket-waking/run.js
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
if (argv[0] !== 'build' && hidden.again(argv)) return;
const at = argv.indexOf('--work');
const work = path.resolve(at < 0 ? path.join(os.homedir(), 'faetouched-wicket-waking') : argv[at + 1] || env.fail('--work wants a folder'));
if (work.startsWith(path.join(env.main, 'minecraft'))) env.fail('the work folder may not be inside the game');
const MODS = argv.includes('mods'), MINUTES = 5, HEAP_MB = 2000, NEEDS_GB = 5;
// who draws on screens in the pack, and what they need
const DRAWERS = ['fancymenu_', 'drippyloadingscreen_', 'konkrete_', 'melody_', 'smoothloadingscreen-', 'ImmediatelyFast-', 'sodium-neoforge-', 'iris-neoforge-'];
const SETTINGS = ['fancymenu', 'drippyloadingscreen', 'juxtui', 'immediatelyfast.json'];
const game = path.join(work, 'game');
const slash = (p) => p.split(path.sep).join('/');

function wicketJar() {
  const dir = path.join(env.repo, 'suite/wicket/build/libs'), jars = fs.existsSync(dir) ? fs.readdirSync(dir).filter((f) => /^wicket-[\d.]+\.jar$/.test(f)) : [];
  if (jars.length !== 1) env.fail(`${jars.length} Wicket jars in ${dir}: run node tools/suite.js gradle :wicket:build`);
  return path.join(dir, jars[0]);
}
const wicket = wicketJar();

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

function build() {
  const artifacts = path.join(env.main, 'suite/heddle/build/moddev/artifacts');
  const merged = fs.existsSync(artifacts) && fs.readdirSync(artifacts).find((f) => f.endsWith('-merged.jar'));
  if (!merged) env.fail(`no *-merged.jar in ${artifacts}: run "node tools/suite.js gradle :heddle:compileJava" in the main checkout first`);
  const cp = [path.join(artifacts, merged), ...classPath().jars.filter((j) => !/minecraft-1\.21\.1-client\.jar$/.test(j) && fs.existsSync(j))];
  const src = path.join(__dirname, 'mod/src'), out = path.join(work, 'classes'), args = path.join(work, 'javac.args'), jar = path.join(work, 'wicketwaking.jar');
  const files = fs.readdirSync(src, { recursive: true }).filter((f) => f.endsWith('.java'));
  fs.rmSync(out, { recursive: true, force: true });
  fs.mkdirSync(out, { recursive: true });
  fs.writeFileSync(args, ['-proc:none', '-nowarn', '-sourcepath', `"${slash(src)}"`, '--release', '21', '-d', `"${slash(out)}"`, '-cp', `"${cp.map(slash).join(';')}"`, ...files.map((f) => `"${slash(path.join(src, f))}"`)].join('\n'));
  let r = spawnSync(path.join(env.jdk, 'bin/javac.exe'), ['@' + args], { encoding: 'utf8' });
  if (r.status !== 0) env.fail('javac failed\n' + String(r.stderr || r.error).slice(0, 12000));
  fs.cpSync(path.join(__dirname, 'mod/res'), out, { recursive: true });
  r = spawnSync(path.join(env.jdk, 'bin/jar.exe'), ['--create', '--file', jar, '-C', out, '.'], { encoding: 'utf8' });
  if (r.status !== 0) env.fail('jar failed\n' + r.stderr);
  console.log('built ' + jar);
  return jar;
}

/** A fresh game folder, silent, asking nobody anything. */
function prepare(test) {
  fs.rmSync(game, { recursive: true, force: true });
  fs.mkdirSync(path.join(game, 'mods'), { recursive: true });
  fs.writeFileSync(path.join(game, 'options.txt'), ['version:3955', 'soundCategory_master:0.0', 'onboardAccessibility:false', 'tutorialStep:none', 'skipMultiplayerWarning:true', 'joinedFirstServer:true',
    'pauseOnLostFocus:false', 'narrator:0', 'fullscreen:false', 'renderDistance:6', 'simulationDistance:5', 'maxFps:60', 'enableVsync:false', ''].join('\n'));
  for (const j of [wicket, test]) fs.copyFileSync(j, path.join(game, 'mods', path.basename(j)));
  if (!MODS) return;
  const from = path.join(env.main, 'minecraft'), all = fs.readdirSync(path.join(from, 'mods')).filter((f) => f.endsWith('.jar'));
  for (const d of DRAWERS) {
    const found = all.filter((f) => f.startsWith(d));
    if (found.length !== 1) env.fail(`${found.length} jars of the pack begin with ${d}`);
    fs.copyFileSync(path.join(from, 'mods', found[0]), path.join(game, 'mods', found[0]));
  }
  for (const s of SETTINGS) if (fs.existsSync(path.join(from, 'config', s))) fs.cpSync(path.join(from, 'config', s), path.join(game, 'config', s), { recursive: true });
}

/** What Prism's launcher hands to Java. No account is read: an offline test name. */
function commandLine() {
  const { v, base, jars } = classPath();
  const sub = (s) => s.split('${library_directory}').join(base).split('${classpath_separator}').join(';').split('${version_name}').join('minecraft-1.21.1-client');
  return ['-Xms512m', `-Xmx${HEAP_MB}m`, ...v.arguments.jvm.map(sub), '-cp', jars.join(';'), v.mainClass, ...v.arguments.game,
    '--username', 'WakingTest', '--version', '1.21.1', '--gameDir', game, '--assetsDir', path.join(env.prism, 'assets'), '--assetIndex', '17', '--uuid', '00000000000040008000000000000001',
    '--accessToken', '0', '--userType', 'legacy', '--versionType', 'release', '--width', '1280', '--height', '720'];
}

let testGame; // its pid, once it runs
const authorPlays = watcher(() => testGame);
const otherClient = () => listJavaProcesses().some((p) => /assetIndex|org\.prismlauncher|forgeclient|neoforgeclient/i.test(p.cmd) && !isNeighbour(p.pid));

async function play(test) {
  if (authorPlays() || otherClient()) { console.log('NOT STARTED, a game client is running'); process.exit(6); }
  const free = os.freemem() / 2 ** 30;
  if (free < NEEDS_GB) { console.log(`NOT STARTED, ${free.toFixed(1)} GB free, wants ${NEEDS_GB}`); process.exit(7); }
  prepare(test);
  const out = path.join(work, MODS ? 'run-mods' : 'run'), begun = Date.now();
  fs.rmSync(out, { recursive: true, force: true });
  fs.mkdirSync(out, { recursive: true });
  const log = (n) => fs.openSync(path.join(out, n), 'w');
  const java = spawn(path.join(env.jdk, 'bin/java.exe'), commandLine(), { cwd: game, stdio: ['ignore', log('console.log'), log('stderr.log')] });
  testGame = java.pid;
  process.on('exit', () => java.exitCode === null && java.kill());
  let why = '';
  const stop = (text) => { if (!why) { why = text; java.kill(); } };
  const guard = setInterval(() => {
    const seen = authorPlays();
    if (seen) stop(`the author started the game (${seen})`);
    else if (os.freemem() < 1.2 * 2 ** 30) stop('memory ran short');
    else if (fs.existsSync(path.join(game, 'crash-reports'))) stop('it crashed');
  }, 5000);
  const limit = setTimeout(() => {
    spawnSync(path.join(env.jdk, 'bin/jstack.exe'), [String(java.pid)], { stdio: ['ignore', log('jstack.txt'), 'ignore'] });
    stop(`over ${MINUTES} minutes`);
  }, MINUTES * 60000);
  const code = await new Promise((r) => java.on('exit', r));
  clearInterval(guard); clearTimeout(limit);
  for (const f of ['logs/latest.log', 'crash-reports', 'wicketwaking']) if (fs.existsSync(path.join(game, f))) fs.cpSync(path.join(game, f), path.join(out, path.basename(f)), { recursive: true });
  console.log(`exit ${code} after ${Math.round((Date.now() - begun) / 1000)} s, ${free.toFixed(1)} GB was free${why ? ', STOPPED: ' + why : ''}`);
  if (/author/.test(why)) process.exit(6);
  return out;
}

function judge(out) {
  const file = path.join(out, 'wicketwaking/results.jsonl');
  const lines = fs.existsSync(file) ? fs.readFileSync(file, 'utf8').trim().split('\n').map((l) => JSON.parse(l)) : [];
  const facts = lines.filter((l) => l.kind === 'fact'), bad = facts.filter((f) => !f.ok), ended = lines.some((l) => l.kind === 'end');
  for (const f of facts) console.log(`${f.ok ? 'ok  ' : 'FAIL'} ${f.name}${f.detail ? '  (' + f.detail.slice(0, 400) + ')' : ''}`);
  for (const c of lines.filter((l) => l.kind === 'cost')) console.log(`a picture of ${c.what}: processor ${c.processorMs.toFixed(3)} ms (one in a hundred over ${c.worstProcessorMs.toFixed(3)}), graphics card ${c.graphicsMs.toFixed(3)} ms, ${(c.bytes / 1024).toFixed(1)} KB made anew`);
  console.log(`${facts.length - bad.length} of ${facts.length} facts hold, ${ended ? 'played to its end' : 'NOT PLAYED TO ITS END'}. Pictures: ${path.join(out, 'wicketwaking/shots')}`);
  return ended && !bad.length && facts.length ? 0 : 1;
}

(async () => {
  fs.mkdirSync(work, { recursive: true });
  const test = withBuildSlot('javac of prototypes/wicket-waking', build);
  if (argv[0] === 'build') return;
  process.exit(judge(await play(test)));
})();
