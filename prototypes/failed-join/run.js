// A join that is made to fail and an ordinary leave, in a hidden, muted test client. See README.md.
//
//   node run.js build        compile the test mod only
//   node run.js              Effortless Building Expanded and Faetouched Fixes alone, twice: with the fix switched off the game must
//                            crash, with it nothing may. --only without | with plays one of the two
//   node run.js pack         once in a copy of the whole pack, without the castle: does any other mod ask in that moment?
//
//   --fixes <jar>            default: this checkout's own build
//   --work <folder>          results and the game folders (default local/temp/failed-join of this checkout; remove it when done)
//
// It needs a turn of the whole computer (--minutes 8, for the pack 20):
//   node tools/line.js add --kind whole --what "..." -- node tools/headless-test.js whole --minutes 8 --what "..." -- node prototypes/failed-join/run.js
// Nothing is written into the author's game. Exit code 6: the author's game or another client runs; 7: too little free memory; 1: something failed.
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
const work = path.resolve(option('work') || path.join(tempRoot(), 'failed-join'));
if (work.startsWith(path.join(env.main, 'minecraft'))) env.fail('the work folder may not be inside the game');
const PACK = argv[0] === 'pack', ONLY = option('only');
if (ONLY && !['with', 'without'].includes(ONLY)) env.fail('--only wants with or without');
const NEEDS_GB = PACK ? 10 : 5, MINUTES = PACK ? 16 : 3.5;
const OFF = '-Dfaetouched.fixes.building_expanded_unloaded_settings=false';
const UNLOADED = 'Cannot get config value before config is loaded';
const pack = path.join(env.main, 'minecraft');
const slash = (p) => p.split(path.sep).join('/');
const neoforge = JSON.parse(fs.readFileSync(path.join(env.main, 'mmc-pack.json'), 'utf8')).components.find((c) => c.uid === 'net.neoforged').version;

function fixesJar() {
  const version = /^mod_version=([\d.]+)\s*$/m.exec(fs.readFileSync(path.join(env.repo, 'fixes/gradle.properties'), 'utf8'))[1];
  const jar = path.resolve(option('fixes') || path.join(env.repo, 'fixes/build/libs', `faetouched_fixes-${version}.jar`));
  if (!fs.existsSync(jar)) env.fail(`no ${jar}: run "node tools/fixes.js check" first`);
  return jar;
}
function packJar(start) {
  const hit = fs.readdirSync(path.join(pack, 'mods')).filter((f) => f.startsWith(start) && f.endsWith('.jar'));
  if (hit.length !== 1) env.fail(`${hit.length} jars in the pack start with ${start}`);
  return path.join(pack, 'mods', hit[0]);
}

/** The libraries of the game and its loader, from the installer and the metadata Prism downloaded. */
function classPath() {
  const base = slash(env.libraries);
  const r = spawnSync(path.join(env.jdk, 'bin/jar.exe'), ['xf', path.join(env.libraries, `net/neoforged/neoforge/${neoforge}/neoforge-${neoforge}-installer.jar`), 'version.json'], { cwd: work });
  if (r.status !== 0) env.fail(`could not read version.json from the installer of NeoForge ${neoforge}`);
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
  const artifacts = [env.repo, env.main].map((d) => path.join(d, 'suite/heddle/build/moddev/artifacts')).find((d) => fs.existsSync(d) && fs.readdirSync(d).some((f) => f.endsWith('-merged.jar')));
  if (!artifacts) env.fail('no *-merged.jar in this checkout or the main one: run "node tools/suite.js gradle :heddle:compileJava" first');
  const merged = fs.readdirSync(artifacts).find((f) => f.endsWith('-merged.jar'));
  const cp = [path.join(artifacts, merged), ...classPath().jars.filter((j) => !/minecraft-1\.21\.1-client\.jar$/.test(j) && fs.existsSync(j))];
  const src = path.join(__dirname, 'mod/src/failedjoin'), out = path.join(work, 'classes'), args = path.join(work, 'javac.args'), jar = path.join(work, 'failedjoin.jar');
  fs.rmSync(out, { recursive: true, force: true });
  fs.mkdirSync(out, { recursive: true });
  // the merged jar holds the game's sources too: with a source path of ours, javac leaves them alone
  fs.writeFileSync(args, ['-proc:none', '-nowarn', '--release', '21', '-sourcepath', `"${slash(path.dirname(src))}"`, '-d', `"${slash(out)}"`, '-cp', `"${cp.map(slash).join(';')}"`, ...fs.readdirSync(src).map((f) => `"${slash(path.join(src, f))}"`)].join('\n'));
  let r = spawnSync(path.join(env.jdk, 'bin/javac.exe'), ['@' + args], { encoding: 'utf8' });
  if (r.status !== 0) env.fail('javac failed\n' + String(r.stderr || r.error).slice(0, 9000));
  fs.cpSync(path.join(__dirname, 'mod/res'), out, { recursive: true });
  r = spawnSync(path.join(env.jdk, 'bin/jar.exe'), ['--create', '--file', jar, '-C', out, '.'], { encoding: 'utf8' });
  if (r.status !== 0) env.fail('jar failed\n' + r.stderr);
  console.log('built ' + jar);
  return jar;
}

/** A fresh game folder, silent, asking nobody anything. The pack's comes from the script that never takes a file with a login along. */
function prepare(name, test) {
  const fixes = fixesJar();
  if (!PACK) {
    const game = path.join(work, name);
    fs.rmSync(game, { recursive: true, force: true });
    fs.mkdirSync(path.join(game, 'mods'), { recursive: true });
    for (const j of [packJar('effortlessbuildingexpanded-'), fixes, test]) fs.copyFileSync(j, path.join(game, 'mods', path.basename(j)));
    fs.writeFileSync(path.join(game, 'options.txt'), ['version:3955', 'soundCategory_master:0.0', 'onboardAccessibility:false', 'tutorialStep:none', 'skipMultiplayerWarning:true', 'joinedFirstServer:true',
      'pauseOnLostFocus:false', 'narrator:0', 'fullscreen:false', 'renderDistance:5', 'simulationDistance:5', 'maxFps:60', 'enableVsync:false', ''].join('\n'));
    return game;
  }
  const r = spawnSync(process.execPath, [path.join(env.repo, 'prototypes/performance/run.js'), 'copy', '--work', path.join(work, 'pack')], { stdio: 'inherit' });
  if (r.status !== 0) env.fail('the pack was not copied');
  const game = path.join(work, 'pack/client');
  for (const d of fs.readdirSync(game)) if (d !== 'mods') fs.rmSync(path.join(game, d), { recursive: true, force: true });
  fs.cpSync(path.join(work, 'pack/pristine'), game, { recursive: true });
  if (!/^soundCategory_master:0\.0\r?$/m.test(fs.readFileSync(path.join(game, 'options.txt'), 'utf8'))) env.fail('the copy is not muted');
  if (!/^\s*castle\s*=\s*false\b/m.test(fs.readFileSync(path.join(game, 'config/wicket-client.toml'), 'utf8'))) env.fail('the castle is not switched off in the copy');
  for (const f of fs.readdirSync(path.join(game, 'mods'))) if (/^faetouched_fixes-.*\.jar$/.test(f)) fs.rmSync(path.join(game, 'mods', f));
  for (const j of [fixes, test]) fs.copyFileSync(j, path.join(game, 'mods', path.basename(j)));
  return game;
}

/** What Prism's launcher hands to Java. No account is read: an offline test name. */
function commandLine(game, more) {
  const { v, base, jars } = classPath();
  const sub = (s) => s.split('${library_directory}').join(base).split('${classpath_separator}').join(';').split('${version_name}').join('minecraft-1.21.1-client');
  return ['-Xms512m', PACK ? '-Xmx6000m' : '-Xmx2g', ...(PACK ? env.jvmArgs : []), ...more, ...v.arguments.jvm.map(sub), '-cp', jars.join(';'), v.mainClass, ...v.arguments.game,
    '--username', 'JoinTest', '--version', '1.21.1', '--gameDir', game, '--assetsDir', path.join(env.prism, 'assets'), '--assetIndex', '17', '--uuid', '00000000000040008000000000000009',
    '--accessToken', '0', '--userType', 'legacy', '--versionType', 'release', '--width', '1280', '--height', '720'];
}

/** The game the author has open, or ''. Prism runs Minecraft as javaw.exe; ours is java.exe. */
function authorPlays() {
  const said = spawnSync('tasklist', ['/FO', 'CSV', '/NH'], { encoding: 'utf8', maxBuffer: 2 ** 24 });
  if (said.status !== 0 || !/"tasklist\.exe"/i.test(said.stdout)) return 'unknown: tasklist gave no list';
  return (/^"(javaw|shipbreaker|pathofexile[^"]*)\.exe"/im.exec(said.stdout) || ['', ''])[1];
}
const otherClient = () => listJavaProcesses().some((p) => /assetIndex|org\.prismlauncher|forgeclient|neoforgeclient/i.test(p.cmd) && !isNeighbour(p.pid));

/** Plays once. crash: this is the run in which the game must crash, at the mod's setting. */
async function play(name, test, more, crash) {
  const open = authorPlays() || (otherClient() ? 'another test client' : '');
  if (open) { console.log(`NOT STARTED, a game is open (${open})`); process.exit(6); }
  const free = os.freemem() / 2 ** 30;
  if (free < NEEDS_GB) { console.log(`NOT STARTED, ${free.toFixed(1)} GB free, wants ${NEEDS_GB}`); process.exit(7); }
  const game = prepare(name, test), begun = Date.now(), reports = path.join(game, 'crash-reports');
  const java = spawn(path.join(env.jdk, 'bin/java.exe'), commandLine(game, more), { cwd: game, windowsHide: true, stdio: ['ignore', fs.openSync(path.join(game, 'console.log'), 'w'), fs.openSync(path.join(game, 'stderr.log'), 'w')] });
  console.log(`\n${name}: started pid ${java.pid}, ${game}`);
  const end = () => java.kill();
  process.on('exit', end);
  let why = '', looks = 0;
  const guard = setInterval(() => {
    const g = authorPlays();
    if (!why && g && !g.startsWith('unknown')) { why = `the author started a game (${g})`; end(); }
    // it ends by itself after a crash; this is for one that hangs, and leaves the report time to be written
    if (!why && fs.existsSync(reports) && ++looks > 4) { why = 'it crashed and did not end'; end(); }
  }, 5000);
  const limit = setTimeout(() => { why = `over ${MINUTES} minutes`; end(); }, MINUTES * 60000);
  const code = await new Promise((r) => java.on('exit', r));
  clearInterval(guard);
  clearTimeout(limit);
  process.off('exit', end);
  if (/author/.test(why)) { console.log(why); process.exit(6); }

  const log = fs.readFileSync(path.join(game, 'console.log'), 'utf8').split(/\r?\n/);
  const said = log.filter((l) => l.includes('PROOF {')).map((l) => JSON.parse(l.slice(l.indexOf('PROOF {') + 6)));
  const report = fs.existsSync(reports) ? fs.readdirSync(reports).filter((f) => f.endsWith('.txt')).map((f) => fs.readFileSync(path.join(reports, f), 'utf8')).join('\n') : '';
  const window = log.findIndex((l) => l.includes('PROOF WINDOW')), over = log.some((l) => l.includes('PROOF OVER'));
  for (const s of said) console.log(`${s.ok ? 'ok  ' : 'FAIL'} ${s.check} (${s.detail})`);
  for (const l of log.filter((x) => /Fix building_expanded_unloaded_settings|STEP FAILED/.test(x))) console.log(l.slice(0, 300));
  const told = `exit ${code} after ${Math.round((Date.now() - begun) / 1000)} s${why ? ', STOPPED: ' + why : ''}`;
  if (crash) {
    const right = report.includes(UNLOADED) && report.includes('sophisticated.building.') && window >= 0 && !over;
    console.log(report.split(/\r?\n/).filter((l) => /^Description|IllegalState|^\tat /.test(l)).slice(0, 14).join('\n'));
    console.log(`${right ? 'ok  ' : 'FAIL'} without the fix the game crashes at the mod's setting; ${told}`);
    return right;
  }
  // whoever else asks for a server setting in that moment: an error that somebody caught
  const asked = log.map((l, i) => [i, l]).filter(([, l]) => l.includes(UNLOADED) && !l.includes('FAILEDJOIN'));
  for (const [i] of asked.slice(0, 6)) console.log(`ASKED at line ${i + 1}:\n` + log.slice(Math.max(0, i - 2), i + 14).map((l) => '  ' + l.slice(0, 220)).join('\n'));
  if (report) console.log(report.slice(0, 5000));
  const bad = said.filter((s) => !s.ok).length;
  console.log(`${told}; ${said.length} checks, ${bad} failed; ${asked.length} lines name an unloaded setting${report ? '; IT CRASHED' : ''}${over ? '' : '; IT DID NOT REACH THE END'}`);
  return code === 0 && over && said.length > 0 && !bad && !asked.length && !report;
}

(async () => {
  // a compile by itself takes a build slot, so that it never runs inside another session's measurement
  const code = argv[0] === 'build' ? inSlot(__filename, argv, 'A failed join: compile the test mod') : null;
  if (code !== null) return void (process.exitCode = code);
  fs.mkdirSync(work, { recursive: true });
  const test = build();
  if (argv[0] === 'build') return;
  let ok = true;
  if (PACK) ok = await play('pack', test, [], false);
  else {
    if (ONLY !== 'with') ok = await play('without', test, [OFF], true);
    if (ONLY !== 'without') ok = await play('with', test, [], false) && ok;
  }
  console.log(ok ? '\nALL AS IT SHOULD BE' : '\nNOT AS IT SHOULD BE');
  process.exitCode = ok ? 0 : 1;
})();
