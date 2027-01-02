// Wicket in the title's place, played by a hidden, muted test client. See README.md.
//
//   node run.js build    compile the test mod only
//   node run.js check pack door ...   everything up to the game's start, and no game: is the copy as it was asked for?
//   node run.js          Wicket alone with the game: every section. With --press-accept the game starts three times: as on a first
//                        launch, with the switch off (for the times alone), and as ever after, with the castle begun early
//   node run.js server   the pack's server twice, with Java's usual settings and with the castle's: memory and time to start
//   node run.js pack     in a copy of the whole pack: the same, and a start with the launcher's heap and free_mb as shipped. The
//                        castle's memory, and how long the game's start takes with the castle beside it and without
//
//   node run.js [pack] door   the door: copies of one world opened as always and beside the castle, and what each left behind (saves.js)
//
//   node run.js [pack] passage the eye's two ways at the door (PassagePart): pulled in, and drawn back out; films of each in shots/. "plain" here too
//   node run.js [pack] works   the world in which the castle is built on (WorksPart): its door harmed, the ways into it, and the saved castle in a
//                        second start
//   node run.js [pack] flight the way from the waking picture into the hall (FlightPart): with few mods once plain ("flight plain": that alone) and once with the
//                        pack's shaders, or in the whole pack
//
//   node run.js pack named --castle <zip> [--name crescent]   another castle than Wicket's, under a name, with its picture (NamedPart): both ways in, a picture of
//                        every place in the .tour.json beside the zip, its boat, its clouds, the way back from a world, and the castle built on and saved
//
//   node run.js pack named views --castle <zip>   of that only the way in, the pictures of the places, some of them once more without the shader pack, and the door from both sides
//
//   node run.js [pack] door once   the same as far as the first way back: one world through the door, and what other threads and EMI find at the step
//
//   node run.js pack door once straight   the same with no world opened as always before it: what the door costs in memory on a player's evening
//
//   node run.js door wait   who waits behind the door can be hurt, and the first blow brings the player there; and the way out of a world
//                        through its door (WaitPart)
//
//   node run.js [pack] door back   the castle's door stands in the world the player came into: back through it, in again, away from it, and
//                        what a blow, a death, another choice and the menu do meanwhile (BackPart)
//
//   node run.js [pack] door stand  "Save and Quit" leaves the world standing behind the castle's door: back into it, or away until it fades, and what
//                        the disk holds meanwhile (StandPart)
//
//   node run.js door cut   the moment on the way back in which the game has no player: a message that asks for one comes then, and in another
//                        world the line is cut (CutPart)
//
//   node run.js [pack] door page   without a castle: the page for a new world with World Preview's map (PagePart), beside C2ME. Once as it
//                        ships, once with the Fixes' world_preview_no_standstill off, and with few mods first with world_preview_put_away off:
//                        there the picture must stand still, and here the page must not be left. The land must be the same (--fixes <jar>)
//   node run.js [pack] door page left   of that only who leaves while the map's server is made, with one world from a finished map as the control
//
//   node run.js pack door start --press-accept   Wicket's own castle and nothing lent: the yes, its process, the hall, one world through the door
//                        and back; then a second start, where the game is killed while the castle sleeps behind that world.
//                        With --castle <zip> [--name crescent] that castle stands, by its name in the settings, and the first start ends by its boat;
//                        with --own-castle too the player's own lies beside it, and must be the same file afterwards
//
//   node run.js pack door maps   three maps, each put away again: counts what stays in memory after each, and writes all of it to maps.hprof in the game's folder
//                                for prototypes/performance/HeapHolders.java (several GB, with the player's name: recycle it once read)
//   node run.js pack door menu   the menu for a new world in the wheel's place (MenuPart): World Preview's map, the game's own page behind its
//                        three dots, and a world made in it, held against the map and gone through
//
//   node run.js door read   a chosen world's data read on Wicket's own thread and in the game's own way, entry by entry beside ordinary openings (ReadPart, saves.js),
//                           and cut off in every way there is; "pack door read" too: there the castle stood still for it. In two starts there; "pack door read cut" plays the second alone
//   node run.js door hall   four worlds gone through, by turns with the item groups built while the door loads and without (HallPart), with ModernFix:
//                        the pictures of the hall, those at the step, and every group held against one built anew. "pack" too: that is where it counts
//
//   --without <fix>      with "pack door": a second start with this one of the Fixes off, as far as the first way back, and the pictures at
//                        the step and what EMI holds of both. Say what the fix is called in fixes/docs/status.md
//   --press-accept       the test game presses "I accept the terms" on Wicket's page, so that Wicket starts its own castle and a
//                        game can be killed beside it. Only by somebody to whom the author said yes; README.md, "The terms"
//   --work <folder>      results and the game folders (default ~/faetouched-wicket-title)
//   --fixes <jar>        this Faetouched Fixes in place of the pack's own
//   --add <jar>          with "pack": this jar in place of the installed one of the same mod (may repeat). Wicket and the Fixes too
//   --overlay <folder>   with "pack": this tree over the copy's game folder, e.g. <folder>/kubejs/... (may repeat)
//   --own-castle         with "pack": the castle that the player has built (config/wicket) comes along; only for parts that hold with any castle
//   --world <folder>     with "pack door": a copy of this world in place of the one that was played last
//   --heap <MB>          the game's heap in place of the trial's own (HEAP_MB below); not for a part that plays with the launcher's
//   --times-told         a fact that missed only by a time is told (TOLD) and fails nothing: for a computer that may be slower than this one (times.js)
//   --castle-heap <MB>   the same for the castle that is lent. Both end at once when they run out of it, and the trial fails
//   --beside <folder>    lets one other test client run beside this one: the one whose --work is that folder (../performance/neighbour.js).
//                        Only for the trial of two at once: in a client's turn the PC's line names it. Neither goes with a castle of
//                        Wicket's own: that is a javaw.exe, which stops the other
//   --visible            on the author's desktop. Without it nobody sees the client (tools/hidden-desktop.js)
//
// First Wicket's jar: node tools/suite.js gradle :wicket:build
// It needs a turn of the whole computer (--minutes 20, for the pack 45):
//   node tools/line.js add --what "..." -- node tools/headless-test.js whole --minutes 10 -- node prototypes/wicket-title/run.js
// Exit code 6: the author's game or another client runs; 7: too little free memory; 1: something failed.
'use strict';
const fs = require('fs');
const os = require('os');
const crypto = require('crypto');
const zlib = require('zlib');
const maps = require('./maps.js');
const path = require('path');
const { spawn, spawnSync } = require('child_process');
const env = require('../performance/env.js');
const { note, folder, neighbour } = require('../performance/neighbour.js');
const { listJavaProcesses } = require(path.join(env.repo, 'tools/headless-test.js'));
const { withBuildSlot } = require(path.join(env.repo, 'tools/headless-slots.js'));
const { watcher } = require('./author.js');
const hidden = require(path.join(env.repo, 'tools/hidden-desktop.js'));

const { onlyLate } = require('./times.js');
const argv = process.argv.slice(2);
if (!['build', 'server', 'check'].includes(argv[0]) && hidden.again(argv)) return;
const at = argv.indexOf('--work');
const work = path.resolve(at < 0 ? path.join(os.homedir(), 'faetouched-wicket-title') : argv[at + 1] || env.fail('--work wants a folder'));
if (work.startsWith(path.join(env.main, 'minecraft'))) env.fail('the work folder may not be inside the game');
const beside = folder(argv, work, env.fail), isNeighbour = neighbour(beside);
if ((beside || process.env.FAETOUCHED_CLIENT_TURN) && argv.includes('--press-accept')) env.fail('--press-accept starts a javaw.exe, which stops a neighbour: not with --beside or in a client\'s turn');
const PACK = argv.includes('pack'), DOOR = argv.includes('door'), PAGE = DOOR && argv.includes('page'), LEFT = PAGE && argv.includes('left'), START = DOOR && argv.includes('start'), MAPS = DOOR && argv.includes('maps'), MENU = MAPS || DOOR && argv.includes('menu'), ONCE = DOOR && argv.includes('once'), STRAIGHT = ONCE && argv.includes('straight'), TOLD = argv.includes('--times-told'), PASSAGE = argv.includes('passage'), WORKS = argv.includes('works'), NAMED = argv.includes('named'), FLIGHT = PASSAGE || WORKS || NAMED || argv.includes('flight'), WAIT = DOOR && argv.includes('wait'), BACK = DOOR && argv.includes('back'), STAND = DOOR && argv.includes('stand'), CUT = DOOR && argv.includes('cut') && !argv.includes('read'), HALL = DOOR && argv.includes('hall'), READ = DOOR && argv.includes('read'), ACCEPT = argv.includes('--press-accept'), MINUTES = DOOR && PACK ? 40 : PACK && (PASSAGE || WORKS || NAMED) ? 30 : PACK || DOOR ? 20 : 10;
if (START && !(ACCEPT && PACK)) env.fail('"start" is played with "pack" and --press-accept only');
if (argv.includes('straight') && !(STRAIGHT && PACK)) env.fail('"straight" is played with "pack door once": it opens a world that was brought along');
const CASTLE = argv.includes('--castle') ? path.resolve(argv[argv.indexOf('--castle') + 1] || '') : null, NAME = argv.includes('--name') ? argv[argv.indexOf('--name') + 1] || '' : 'crescent';
const TOUR = CASTLE && CASTLE.replace(/\.zip$/, '.tour.json');
if (NAMED && (!CASTLE || DOOR) || CASTLE && (!PACK || !NAMED && !START || !/^[a-z0-9_-]+$/.test(NAME) || !fs.existsSync(CASTLE) || !fs.existsSync(TOUR))) env.fail('"named" is played with "pack" and --castle <zip>, which has its .tour.json beside it; so is --castle with "pack door start"');
if (MENU && (!PACK || START || PAGE || ACCEPT)) env.fail('"menu" is played with "pack door", and in a castle that is lent');
const WITHOUT = argv.includes('--without') ? argv[argv.indexOf('--without') + 1] || '' : null;
if (WITHOUT !== null && (!/^[a-z0-9_]+$/.test(WITHOUT) || !PACK || !DOOR || START || PAGE || MENU)) env.fail('--without wants the name of a fix, and "pack door"');
const WORLD = argv.includes('--world') ? path.resolve(argv[argv.indexOf('--world') + 1] || '') : null;
if (WORLD && (!PACK || !DOOR || !fs.existsSync(path.join(WORLD, 'level.dat')))) env.fail('--world wants the folder of a world, and "pack door"');
if (ACCEPT) {
  // a game that somebody plays is never answered for: not in the launcher's folder, not under any instance
  const real = (p) => { let q = p; while (!fs.existsSync(q)) q = path.dirname(q); return path.join(fs.realpathSync.native(q), path.relative(q, p)).toLowerCase() + path.sep; };
  let up = real(work).slice(0, -1);
  if (real(work).startsWith(real(env.prism))) env.fail('--press-accept is refused inside the launcher\'s folder');
  for (; path.dirname(up) !== up; up = path.dirname(up)) if (['instance.cfg', 'mmc-pack.json'].some((f) => fs.existsSync(path.join(up, f)))) env.fail(`--press-accept is refused inside an instance: ${up}`);
}
const game = PACK ? path.join(work, 'pack/client') : path.join(work, 'game'), shared = path.join(work, 'shared');
// "pack door" opens 13 worlds in one start, and each leaves 120 to 200 MB behind: 6000 was too little (2026-12-31)
const megabytes = (name) => { const n = Number(argv[argv.indexOf(name) + 1]); return !argv.includes(name) ? 0 : n >= 100 && n <= 16000 ? n : env.fail(name + ' wants megabytes, 100 to 16000'); };
const GIVEN = megabytes('--heap'), CASTLE_MB = megabytes('--castle-heap') || 2560;
const USUAL_MB = PACK ? (DOOR ? 8000 : FLIGHT ? 6000 : 5000) : DOOR || FLIGHT ? 3000 : 2000, HEAP_MB = GIVEN || USUAL_MB;
// "pack door once" with 5120 MB and a castle of 1536 took 9.2 GB (2027-01-01), and asks for 10.6
// a castle is lent only while 7.5 GB are free (tools/headless-test.js), and the whole pack has taken 8.8 by then: with 15.0 at the start none was.
// A smaller castle changes nothing about that: the tool keeps 3.5 GB for any of them
// "pack door start" asked for 15 until 2027-01-01. The door once in the whole pack took 12.8 GB at most in two installs of that day, and with less than 1.2 GB free a run ends itself
const NEEDS_GB = (PACK ? (PAGE ? 12 : ONCE ? 14.5 : START ? 14 : READ ? 17.4 : DOOR ? 16.5 : 13) : DOOR || FLIGHT ? 8 : 6) + (HEAP_MB - USUAL_MB + (PACK && DOOR && !START && !ONCE ? 0 : CASTLE_MB - 2560)) / 1000; // the client's heap and what Java takes beside it (3 with the pack), the castle (up to 3.7), the rest to spare
const slash = (p) => p.split(path.sep).join('/');
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));
// what Wicket's own start gives its server (start/Launch.java), save that the terms were settled for this one by whoever set it up
const CASTLE_JAVA = [`-Xmx${CASTLE_MB}M`, '-XX:+UseSerialGC', '-XX:TieredStopAtLevel=1', '-XX:ReservedCodeCacheSize=192M', '-XX:MetaspaceSize=256M', '-XX:MaxNewSize=640M', ...(env.javaVersion() >= 25 ? ['-XX:+UseCompactObjectHeaders'] : [])];
// Without memory a game goes on half alive and its scene never ends. With this Java ends it at the first lack, with exit code 3 and one line, but
// no crash report. For the trial's own two only, never in what Wicket ships. A lack of direct memory it doesn't see: that one is thrown by Java's library
const ENDS_WITHOUT_MEMORY = '-XX:+ExitOnOutOfMemoryError';
const lastWord = (file) => (fs.existsSync(file) && /Terminating due to java\.lang\.OutOfMemoryError: ([^\r\n]*)/.exec(fs.readFileSync(file, 'utf8')) || [])[1];

const every = (name) => argv.flatMap((a, i) => (a === name ? [path.resolve(argv[i + 1] && !argv[i + 1].startsWith('--') ? argv[i + 1] : env.fail(name + ' wants a value'))] : []));
/** What isn't in the pack yet: jars, and pack files. Laid into the copy, from which Wicket takes its castle's too. */
const added = every('--add'), overlays = every('--overlay');
if ((added.length || overlays.length) && !PACK) env.fail('--add and --overlay belong to "pack"');
/** A jar's name up to its version. */
const stem = (f) => path.basename(f).replace(/-\d.*$/, '');
for (const j of added) {
  if (!j.endsWith('.jar') || !fs.existsSync(j)) env.fail(`--add wants a jar, not ${j}`);
  const hit = fs.readdirSync(path.join(env.main, 'minecraft/mods')).filter((f) => f.endsWith('.jar') && stem(f) === stem(j));
  if (hit.length !== 1) env.fail(`--add ${path.basename(j)}: ${hit.length} installed jars are named ${stem(j)}`);
  if (added.filter((x) => stem(x) === stem(j)).length > 1) env.fail(`--add: ${stem(j)} came twice`);
}
for (const d of overlays) if (!fs.existsSync(d) || !fs.statSync(d).isDirectory() || fs.existsSync(path.join(d, 'mods'))) env.fail(`--overlay wants a folder built like the game's own, without mods/ (jars come with --add), not ${d}`);
const addedJar = (start) => added.find((j) => path.basename(j).startsWith(start));
const digest = (f) => crypto.createHash('sha256').update(fs.readFileSync(f)).digest('hex').slice(0, 16);
const filesIn = (d) => fs.readdirSync(d, { recursive: true }).filter((f) => fs.statSync(path.join(d, f)).isFile()).map(slash);
/** Puts a jar into the copy in place of the one of the same mod, and says so: the log is to show what was played. */
function swap(jar) {
  const to = path.join(game, 'mods'), old = fs.readdirSync(to).filter((f) => f.endsWith('.jar') && stem(f) === stem(jar));
  for (const f of old) fs.rmSync(path.join(to, f));
  fs.copyFileSync(jar, path.join(to, path.basename(jar)));
  console.log(`mods: ${old.join(', ') || 'none'} left, ${path.basename(jar)} came (${digest(path.join(to, path.basename(jar)))})`);
}
function layOver(d) {
  const files = filesIn(d), there = files.filter((f) => fs.existsSync(path.join(game, f))).length;
  fs.cpSync(d, game, { recursive: true });
  console.log(`overlay: ${files.length} files came from ${d}, ${there} of them in place of the pack's`);
}
/** Wicket builds its castle's folder from the game's. It must hold the same new jars and files. */
function sameInTheCastle() {
  const castle = path.join(game, 'wicket/castle'), jars = [wicket, fixes, ...added].map((j) => path.basename(j)), wrong = [];
  for (const j of new Set(jars)) if (!fs.existsSync(path.join(castle, 'mods', j)) || digest(path.join(castle, 'mods', j)) !== digest(path.join(game, 'mods', j))) wrong.push(j);
  let same = 0, without = 0;
  for (const d of overlays) for (const f of filesIn(d)) {
    if (!fs.existsSync(path.join(castle, f))) without++; else if (digest(path.join(castle, f)) === digest(path.join(d, f))) same++; else wrong.push(f);
  }
  fact('the castle had the same new jars and pack files as the game', !wrong.length && (!overlays.length || same > 0), `${new Set(jars).size} jars, ${same} files laid over, ${without} that the castle doesn't take${wrong.length ? ', WRONG: ' + wrong.join(', ') : ''}`);
}

/** The Fixes that are tried: the pack's own, or a jar that isn't installed yet. */
function fixesJar() {
  const i = argv.indexOf('--fixes'), other = addedJar('faetouched_fixes-');
  if (i >= 0 && other) env.fail('the Fixes came twice, with --fixes and with --add');
  if (i < 0) return other || packJar('faetouched_fixes-');
  const jar = path.resolve(argv[i + 1] || '');
  if (!/^faetouched_fixes-.*\.jar$/.test(path.basename(jar)) || !fs.existsSync(jar)) env.fail(`--fixes wants a jar of Faetouched Fixes, not ${jar}`);
  return jar;
}

function wicketJar() {
  if (addedJar('wicket-')) return addedJar('wicket-');
  // an older version's jar may still lie beside it
  const version = /^mod_version=([\d.]+)\s*$/m.exec(fs.readFileSync(path.join(env.repo, 'suite/wicket/gradle.properties'), 'utf8'))[1];
  const jar = path.join(env.repo, 'suite/wicket/build/libs', `wicket-${version}.jar`);
  if (!fs.existsSync(jar)) env.fail(`no ${jar}: run node tools/suite.js gradle :wicket:build`);
  return jar;
}
const wicket = wicketJar();

function packJar(start) {
  const hit = fs.readdirSync(path.join(env.main, 'minecraft/mods')).filter((f) => f.startsWith(start) && f.endsWith('.jar'));
  if (hit.length !== 1) env.fail(`${hit.length} jars in the pack start with ${start}`);
  return path.join(env.main, 'minecraft/mods', hit[0]);
}
// Immersive Portals keeps worlds of its own beside the game's, so the door is tried with it. Without our fixes it stops the game beside this Sodium
const fixes = DOOR || PACK ? fixesJar() : null;
// the door both ways, with a mod that paints a map of each land
const MAPPED = DOOR && !(PAGE || START || MENU || ONCE || WAIT || BACK || STAND || CUT || HALL);
const both = DOOR && !PACK ? [...['immersive_portals-', 'cloth-config-'].map(packJar), fixes] : [], clientOnly = both.length ? [packJar('sodium-neoforge-'), packJar('world_preview-'), ...(PAGE ? [packJar('c2me-neoforge-mc')] : []), ...(HALL ? ['modernfix-neoforge-', 'ferritecore-'].map(packJar) : []), ...(MAPPED ? [packJar('journeymap-neoforge-')] : [])] : [];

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
  const cp = [path.join(artifacts, merged), wicket, ...classPath().jars.filter((j) => !/minecraft-1\.21\.1-client\.jar$/.test(j) && fs.existsSync(j))];
  const src = path.join(__dirname, 'mod/src'), out = path.join(work, 'classes'), args = path.join(work, 'javac.args'), jar = path.join(work, 'wicketlook.jar');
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

/** A fresh game folder, silent, asking nobody anything. The pack's comes from the script that never takes a file with a login along. */
function prepare(test) {
  fs.rmSync(shared, { recursive: true, force: true });
  fs.mkdirSync(shared, { recursive: true });
  if (PACK) {
    // the last run's: the script below takes only jars out of mods, and stops at a folder
    fs.rmSync(path.join(game, 'mods/.index'), { recursive: true, force: true });
    const r = spawnSync(process.execPath, [path.join(env.repo, 'prototypes/performance/run.js'), 'copy', '--work', path.join(work, 'pack'), ...(beside ? ['--beside', beside] : [])], { stdio: 'inherit' });
    if (r.status !== 0) env.fail('the pack was not copied');
    // .cache: Just Enough Structures fills its list of loot minutes after the first world, and EMI then shows more pages than before
    for (const d of fs.readdirSync(game)) if (d !== 'mods' && d !== '.cache') fs.rmSync(path.join(game, d), { recursive: true, force: true });
    fs.cpSync(path.join(work, 'pack/pristine'), game, { recursive: true });
    // what the script leaves behind and Wicket reads: the launcher's word on which mods are the player's alone, and the switches of the pack's scripts
    const from = path.join(env.main, 'minecraft');
    fs.cpSync(path.join(from, 'mods/.index'), path.join(game, 'mods/.index'), { recursive: true });
    fs.mkdirSync(path.join(game, 'local'), { recursive: true });
    for (const f of fs.readdirSync(path.join(from, 'local'))) if (f.endsWith('.json')) fs.copyFileSync(path.join(from, 'local', f), path.join(game, 'local', f));
    if (DOOR && !PAGE) bringWorld();
    overlays.forEach(layOver);
    if (!/^soundCategory_master:0\.0\r?$/m.test(fs.readFileSync(path.join(game, 'options.txt'), 'utf8'))) env.fail('the copy is not muted');
  } else {
    fs.rmSync(game, { recursive: true, force: true });
    fs.mkdirSync(path.join(game, 'mods'), { recursive: true });
    fs.writeFileSync(path.join(game, 'options.txt'), ['version:3955', 'soundCategory_master:0.0', 'onboardAccessibility:false', 'tutorialStep:none', 'skipMultiplayerWarning:true', 'joinedFirstServer:true',
      'pauseOnLostFocus:false', 'narrator:0', 'fullscreen:false', `renderDistance:${DOOR ? 10 : 6}`, 'simulationDistance:5', 'maxFps:60', 'enableVsync:false', ''].join('\n'));
    fs.mkdirSync(path.join(game, 'config'), { recursive: true });
    if (DOOR) fs.writeFileSync(path.join(game, 'config/immersive_portals.json'), JSON.stringify({ checkModInfoFromInternet: false, enableUpdateNotification: false, initialScreenShown: true }, null, 2));
  }
  // whatever a player has answered in their own game is not taken along
  fs.rmSync(path.join(game, 'wicket'), { recursive: true, force: true });
  // nor the castle they have built, unless it is wanted: the trial knows the one that Wicket ships
  if (!argv.includes('--own-castle')) fs.rmSync(path.join(game, 'config/wicket'), { recursive: true, force: true });
  if (CASTLE) {
    fs.mkdirSync(path.join(game, 'config/wicket/castles'), { recursive: true });
    fs.copyFileSync(CASTLE, path.join(game, 'config/wicket/castles', NAME + '.zip'));
    fs.copyFileSync(TOUR, path.join(shared, 'tour.json'));
    console.log(`the castle: ${NAME}, ${(fs.statSync(CASTLE).size / 2 ** 20).toFixed(1)} MB`);
  } else if (PACK) console.log(`the castle: ${fs.existsSync(path.join(game, 'config/wicket/castle.zip')) ? "the player's own" : "Wicket's"}`);
  // the ones that are installed come along with the pack
  if (PACK) new Set([wicket, fixes, ...added]).forEach(swap);
  for (const j of [test, ...(PACK ? [] : [wicket]), ...both, ...clientOnly]) fs.copyFileSync(j, path.join(game, 'mods', path.basename(j)));
}

/** Sodium, Iris, and the pack's shader pack with its settings, for the part that begins with few mods. */
function shaders() {
  const from = path.join(env.main, 'minecraft'), text = fs.readFileSync(path.join(from, 'config/iris.properties'), 'utf8');
  const name = (/^shaderPack=(.+?)\s*$/m.exec(text) || [])[1];
  if (!name || !/^enableShaders=true\s*$/m.test(text)) env.fail('the pack plays without a shader pack at the moment');
  fs.mkdirSync(path.join(game, 'shaderpacks'), { recursive: true });
  for (const f of [name, name + '.txt']) if (fs.existsSync(path.join(from, 'shaderpacks', f))) fs.cpSync(path.join(from, 'shaderpacks', f), path.join(game, 'shaderpacks', f), { recursive: true });
  fs.writeFileSync(path.join(game, 'config/iris.properties'), text.replace('disableUpdateMessage=false', 'disableUpdateMessage=true'));
  for (const j of ['sodium-neoforge-', 'iris-neoforge-'].map(packJar)) fs.copyFileSync(j, path.join(game, 'mods', path.basename(j)));
}

/** The one of the Fixes that a start goes without. */
const GOES_WITHOUT = { 'page-unmended': 'world_preview_put_away', 'page-waits': 'world_preview_no_standstill', 'door-without': WITHOUT };
const heapOf = (part) => (/own$/.test(part) ? env.heapMax : HEAP_MB);
/** What Prism's launcher hands to Java. No account is read: an offline test name. */
function commandLine(part) {
  const { v, base, jars } = classPath();
  const sub = (s) => s.split('${library_directory}').join(base).split('${classpath_separator}').join(';').split('${version_name}').join('minecraft-1.21.1-client');
  return [`-Xms${Math.min(512, HEAP_MB)}m`, `-Xmx${heapOf(part)}m`, ENDS_WITHOUT_MEMORY, ...(PACK ? env.jvmArgs : []), ...(GOES_WITHOUT[part] ? [`-Dfaetouched.fixes.${GOES_WITHOUT[part]}=false`] : []), ...v.arguments.jvm.map(sub), '-cp', jars.join(';'), v.mainClass, ...v.arguments.game,
    '--username', 'LobbyTest', '--version', '1.21.1', '--gameDir', game, '--assetsDir', path.join(env.prism, 'assets'), '--assetIndex', '17', '--uuid', '00000000000040008000000000000001',
    '--accessToken', '0', '--userType', 'legacy', '--versionType', 'release', '--width', '1280', '--height', '720'];
}

/** The mods Wicket chose for its castle, as links. No record marks one of them as the client's, so headless-test.js leaves out only what it knows itself. */
function castleMods(test) {
  // headless-test.js takes the folder two above the jars for an instance, and that must not be the one that holds its own scratch folder
  const to = path.join(work, 'castle/mods'), from = path.join(game, 'mods');
  const chosen = fs.readFileSync(path.join(shared, 'chosen.txt'), 'utf8').split(/\r?\n/).filter((f) => f && f !== path.basename(wicket) && f !== path.basename(test));
  fs.rmSync(to, { recursive: true, force: true });
  fs.mkdirSync(path.join(to, '.index'), { recursive: true });
  for (const f of chosen) fs.linkSync(path.join(from, f), path.join(to, f));
  console.log(`Wicket chose ${chosen.length} of the pack's ${fs.readdirSync(from).filter((f) => f.endsWith('.jar')).length - 2} jars for its castle`);
  return to;
}

const PACK_SERVER = ['--tier', 'full', '--pack', env.main, '--working-tree', '--flat', '--memory', '2'];
const JAVA = ['--java', path.join(env.jdk, 'bin/java.exe')]; // the game's own, as Wicket takes it: small object headers need Java 25

/** The same server with other Java settings, nobody in it. Measured a minute after it stands. */
async function measureServer(test, name, settings) {
  if (authorPlays()) { console.log('NOT STARTED, the author plays'); process.exit(6); }
  fs.rmSync(shared, { recursive: true, force: true });
  fs.mkdirSync(shared, { recursive: true });
  const out = path.join(work, 'server-' + name), commands = path.join(work, 'server-commands.json');
  fs.rmSync(out, { recursive: true, force: true });
  fs.mkdirSync(out, { recursive: true });
  fs.writeFileSync(commands, JSON.stringify([{ cmd: 'list', waitFor: 'CASTLE OVER', timeoutMin: 6 }]));
  const e = { ...process.env, WICKETLOOK_DIR: shared };
  delete e._JAVA_OPTIONS;
  if (settings.length) e._JAVA_OPTIONS = settings.join(' ');
  const tool = spawn(process.execPath, [path.join(env.repo, 'tools/headless-test.js'), 'run', ...PACK_SERVER, ...JAVA, '--wait', '1', '--extra-mod', wicket, '--extra-mod', test, '--commands', commands, '--timeout', '7'],
    { env: e, stdio: ['ignore', fs.openSync(path.join(out, 'console.log'), 'w'), fs.openSync(path.join(out, 'errors.log'), 'w')] });
  let ended = false, author = false;
  tool.on('exit', () => { ended = true; });
  const stands = path.join(shared, 'stands.txt');
  for (let i = 0; i < 480 && !ended && !fs.existsSync(stands); i++) { await sleep(1000); if (i % 5 === 0 && authorPlays()) { author = true; break; } }
  let m = null;
  if (!author && !ended && fs.existsSync(stands)) {
    await sleep(60000);
    const pid = Number(fs.readFileSync(path.join(shared, 'pid.txt'), 'utf8')), asked = '"$($p.WorkingSet64) $($p.PrivateMemorySize64)"';
    const r = spawnSync('powershell.exe', ['-NoProfile', '-NonInteractive', '-Command', `$p = Get-Process -Id ${pid}; ${asked}`], { encoding: 'utf8', windowsHide: true });
    const n = String(r.stdout).trim().split(' ').map(Number);
    if (n.length === 2 && n[1] > 0) m = { use: n[0] / 2 ** 30, own: n[1] / 2 ** 30, start: Number(fs.readFileSync(stands, 'utf8')) / 1000 };
  }
  fs.writeFileSync(path.join(shared, 'stop.txt'), '');
  for (let i = 0; i < 120 && !ended; i++) await sleep(1000);
  console.log(m ? `${name}: ${m.use.toFixed(2)} GB in use, ${m.own.toFixed(2)} GB its own, stood after ${m.start.toFixed(0)} s` : `${name}: NO FIGURE, see ${out}`);
  if (!ended) console.log('THE SERVER IS STILL THERE');
  if (author) process.exit(6);
  return m;
}

/**
 * What headless-test.js leaves out of its server, and the game has: Multiblocked2's machines behind a gate, which are blocks made out of
 * files, and the test switches in local/, which more things are registered by. A castle of Wicket's own gets both, and it refuses to
 * stand if it lacks a name of the game's. And what Wicket switches off in its castle's copies, as in start/Folder.java, switches: else
 * the pack's own land is made round the castle, and the castle's comes late.
 */
const SWITCHED_OFF = { 'config/immersive_portals.json': ['enableWarning'], 'config/wover/main.json': ['force_default_world_preset'], 'config/reflowing.properties': ['generateStreams', 'generateLakes', 'largeRivers', 'playersHelpServer'] };
function machines() {
  const to = path.join(work, 'machines'), files = 'ldlib2/assets/mbd2';
  fs.rmSync(to, { recursive: true, force: true });
  fs.cpSync(path.join(game, files), path.join(to, files), { recursive: true });
  fs.mkdirSync(path.join(to, 'local'));
  for (const f of fs.readdirSync(path.join(game, 'local'))) if (f.endsWith('.json')) fs.copyFileSync(path.join(game, 'local', f), path.join(to, 'local', f));
  for (const [f, keys] of Object.entries(SWITCHED_OFF)) {
    let text = fs.readFileSync(path.join(game, f), 'utf8');
    for (const key of keys) text = text.replace(new RegExp(`((?:^|")${key}"?\\s*[:=]\\s*)true`, 'm'), '$1false');
    fs.mkdirSync(path.dirname(path.join(to, f)), { recursive: true });
    fs.writeFileSync(path.join(to, f), text);
  }
  // and what Wicket writes before the first start of a castle with JourneyMap in it
  const maps = path.join(to, 'journeymap/server/6.0');
  fs.mkdirSync(maps, { recursive: true });
  fs.writeFileSync(path.join(maps, 'journeymap.server.global.config'), JSON.stringify(Object.fromEntries(['surface', 'topo', 'biome', 'cave'].map((k) => [k + 'Mapping', 'NONE'])), null, 2) + '\n');
  return to;
}

function lendServer(test, out, log) {
  const commands = path.join(work, 'castle-commands.json');
  fs.writeFileSync(commands, JSON.stringify([{ cmd: 'list', waitFor: 'CASTLE OVER', timeoutMin: MINUTES + 1 }]));
  const kind = PACK ? [...PACK_SERVER, '--mods', castleMods(test), '--overlay', machines()] : ['--bare', ...both.flatMap((j) => ['--extra-mod', j])];
  const castle = fs.readFileSync(path.join(shared, 'go.txt'), 'utf8').trim();
  // Wicket copies the game's settings into the castle before it starts one. Here nobody does, and Wicket's own would stand in
  if (NAMED) {
    fs.mkdirSync(path.join(castle, 'config/wicket/castles'), { recursive: true });
    fs.copyFileSync(CASTLE, path.join(castle, 'config/wicket/castles', NAME + '.zip'));
  }
  // Java reads this variable last, so its heap wins over the tool's
  const options = [...CASTLE_JAVA, ENDS_WITHOUT_MEMORY, `-Dwicket.castle=${slash(castle)}`, ...(NAMED ? [`-Dwicket.castle.name=${NAME}`] : [])].join(' ');
  return spawn(process.execPath, [path.join(env.repo, 'tools/headless-test.js'), 'run', ...kind, ...JAVA, '--wait', PACK ? '3' : '1', '--extra-mod', wicket, '--extra-mod', test, '--commands', commands, '--timeout', String(MINUTES + 2)],
    { env: { ...process.env, WICKETLOOK_DIR: shared, _JAVA_OPTIONS: options }, stdio: ['ignore', log('castle.log'), log('castle-errors.log')] });
}

let testGame; // its pid, once it runs
const authorPlays = watcher(() => testGame);
const otherClient = () => listJavaProcesses().some((p) => /assetIndex|org\.prismlauncher|forgeclient|neoforgeclient/i.test(p.cmd) && !isNeighbour(p.pid));

const alive = (pid) => { try { process.kill(pid, 0); return true; } catch { return false; } }; // 0 ends nothing, it only asks
const fact = (name, ok, detail) => fs.appendFileSync(path.join(game, 'wicketlook/results.jsonl'), JSON.stringify({ kind: 'fact', at: Date.now(), name, ok, detail: String(detail) }) + '\n');

/** The switch as this start wants it, and how much memory must be free. The pack's own file may hold whatever its player chose, so it is set both ways. */
function castleSwitch(on, freeMb) {
  const file = path.join(game, 'config/wicket-client.toml');
  let text = fs.existsSync(file) ? fs.readFileSync(file, 'utf8') : '';
  for (const [key, value] of [['castle', on], ['free_mb', freeMb], ['which', CASTLE ? `"${NAME}"` : '""']]) {
    const line = new RegExp(`^${key} *=.*$`, 'm');
    text = line.test(text) ? text.replace(line, `${key} = ${value}`) : `${key} = ${value}\n${text}`;
  }
  // the game can't read a file with half a line end: it writes its defaults over it, and plays with the castle off
  if (/\r(?!\n)/.test(text)) env.fail('the switch was not set cleanly');
  fs.mkdirSync(path.dirname(file), { recursive: true });
  fs.writeFileSync(file, text);
}

/** One start of the game. What an earlier part left in the castle's folder, the player's yes above all, stays for the next. */
/** The world that was played last, as a copy: real quests, stages and what mods keep. The game's own folder is only read. */
function bringWorld() {
  const saves = WORLD ? path.dirname(WORLD) : path.join(env.main, 'minecraft/saves'), played = (d) => fs.statSync(path.join(saves, d, 'level.dat')).mtimeMs;
  // the world in which they build their castle is no world to play in
  const last = WORLD ? path.basename(WORLD) : fs.readdirSync(saves).filter((d) => !d.startsWith('wickets_castle') &&fs.existsSync(path.join(saves, d, 'level.dat'))).sort((a, b) => played(b) - played(a))[0];
  if (!last) env.fail('no world to copy');
  fs.rmSync(path.join(game, 'saves'), { recursive: true, force: true });
  fs.cpSync(path.join(saves, last), path.join(game, 'saves/source'), { recursive: true, filter: (f) => path.basename(f) !== 'session.lock' });
}

/** Which castle stands, by the word of Wicket's own server: what it says last counts. */
function standing() {
  const said = path.join(game, 'wicket/castle/console.txt'), words = fs.existsSync(said) ? fs.readFileSync(said, 'utf8') : '';
  return (words.match(/Wicket: the castle is .*/g) || ['it never said']).at(-1).trim();
}

async function play(test, part, all) {
  if (authorPlays() || otherClient()) { console.log('NOT STARTED, a game client is running'); process.exit(6); }
  let free = os.freemem() / 2 ** 30;
  const first = free, since = Date.now();
  // what ran before this, and the copying of the pack just now, give their memory back only after a while
  if (free < NEEDS_GB) console.log(`memory: SHORT, ${free.toFixed(2)} GB free, wants ${NEEDS_GB}; waiting up to 5 minutes`);
  while (free < NEEDS_GB && Date.now() - since < 300_000) { await sleep(3000); free = os.freemem() / 2 ** 30; }
  if (free !== first) console.log(`memory: ${first.toFixed(1)} GB free at first, ${free.toFixed(1)} after ${Math.round((Date.now() - since) / 1000)} s`);
  if (free < NEEDS_GB) { console.log(`NOT STARTED, ${free.toFixed(1)} GB free, wants ${NEEDS_GB}`); process.exit(7); }
  for (const f of ['pid.txt', 'stop.txt', 'go.txt', 'kill-game.txt', 'stands.txt', 'land.txt']) fs.rmSync(path.join(shared, f), { force: true });
  for (const f of ['wicketlook', 'crash-reports']) fs.rmSync(path.join(game, f), { recursive: true, force: true });
  fs.mkdirSync(path.join(game, 'wicketlook'), { recursive: true });
  castleSwitch(part !== 'off' && !PAGE, /own$/.test(part) ? 4500 : 500);
  if (part.endsWith('-shaders')) shaders();
  if (part === 'door-without') bringWorld(); // it opens the same worlds as the start it is compared with
  const out = path.join(all, part), begun = Date.now();
  fs.mkdirSync(out, { recursive: true });
  const log = (n) => fs.openSync(path.join(out, n), 'w');
  const kids = [];
  process.on('exit', () => kids.forEach((k) => k.exitCode === null && k.kill()));
  const java = spawn(path.join(env.jdk, 'bin/java.exe'), commandLine(part), { cwd: game, env: { ...process.env, JAVA_TOOL_OPTIONS: '-Xlog:gc,codecache:file=gc-%p.txt', WICKETLOOK_DIR: shared, WICKETLOOK_PACK: PACK ? 'yes' : 'no', WICKETLOOK_ACCEPT: ACCEPT ? 'yes' : 'no', WICKETLOOK_PART: part, ...(CASTLE ? { WICKETLOOK_CASTLE: NAME, WICKETLOOK_VIEWS: argv.includes('views') ? 'yes' : 'no' } : {}) }, stdio: ['ignore', log('console.log'), log('stderr.log')] });
  kids.push(java);
  testGame = java.pid;
  let seen = '', killed = 0, server = null, serverEnded = false, judged = false, metered = false, why = '', tight = 0;
  const stop = (text) => { if (!why) { why = text; java.kill(); } };
  const poll = setInterval(() => {
    if (!killed && fs.existsSync(path.join(shared, 'kill-game.txt'))) {
      killed = Number(fs.readFileSync(path.join(shared, 'kill-game.txt'), 'utf8'));
      fact('a killed game: its castle stood until then', alive(killed), killed);
      java.kill(); // on Windows the end by force: the game can do nothing more
    }
    if (!server && fs.existsSync(path.join(shared, 'go.txt'))) {
      server = lendServer(test, out, log);
      server.on('exit', (code) => {
        serverEnded = true;
        // the server's own words lie where its tool says at its end
        const words = /^console output: (.*\S)/m.exec(fs.readFileSync(path.join(out, 'castle.log'), 'utf8')), lack = words && lastWord(words[1]);
        if (lack) return stop(`the lent castle ran out of memory, ${CASTLE_MB} MB (${lack})`);
        // without a castle every fact behind it fails, and the computer is held for nothing
        if (!fs.existsSync(path.join(shared, 'stands.txt'))) stop(`no castle could be lent (exit ${code}), see castle.log and castle-errors.log`);
      });
    }
    if (NAMED && !judged && fs.existsSync(path.join(shared, 'stands.txt'))) {
      judged = true;
      // one of ours names the mods it is built with, and Wicket's own needs none
      if (!(JSON.parse(fs.readFileSync(path.join(game, 'wicket/castle/castle.json'), 'utf8')).mods || []).length) stop('another castle stands than the one that was asked for: look for "another castle" in the console output that castle.log names');
    }
    if (CASTLE && START && !judged && fs.existsSync(said) && fs.readFileSync(said, 'utf8').includes("Wicket: the castle's land is laid out")) {
      judged = true;
      if (!standing().endsWith(`config/wicket/castles/${NAME}.zip`)) stop(`another castle stands than "${NAME}": ${standing()}`);
    }
    if (!metered && fs.existsSync(path.join(shared, 'pid.txt'))) {
      metered = true;
      const pid = fs.readFileSync(path.join(shared, 'pid.txt'), 'utf8').trim();
      kids.push(spawn('powershell.exe', ['-NoProfile', '-NonInteractive', '-Command',
        `while ($true) { $l = [DateTimeOffset]::UtcNow.ToUnixTimeMilliseconds(); foreach ($p in Get-Process -Id ${java.pid},${pid} -ErrorAction SilentlyContinue) { $n = if ($p.Id -eq ${pid}) { 'castle' } else { 'game' }; "$l $n $($p.WorkingSet64) $($p.PrivateMemorySize64) $([long]$p.TotalProcessorTime.TotalMilliseconds)" }; Start-Sleep -Seconds 1 }`],
        { stdio: ['ignore', log('memory.txt'), 'ignore'], windowsHide: true }));
    }
  }, 500);
  // what the castle's server does while somebody is in it, should it be slow then
  const stacks = path.join(out, 'castle-stacks.txt'), said = path.join(game, 'wicket/castle/console.txt');
  let looks = 0;
  const look = setInterval(() => {
    if (!PACK || !metered || part !== 'first' || looks >= 12 || !fs.existsSync(said) || !fs.readFileSync(said, 'utf8').includes(' logged in with entity id ')) return;
    looks++;
    const at = new Date().toLocaleTimeString('en-GB'), pid = fs.readFileSync(path.join(shared, 'pid.txt'), 'utf8').trim();
    const j = spawn(path.join(env.jdk, 'bin/jstack.exe'), [pid], { stdio: ['ignore', 'pipe', 'ignore'], windowsHide: true });
    let text = '';
    j.stdout.on('data', (d) => { text += d; });
    j.on('close', () => fs.appendFileSync(stacks, `== ${at}\n${text.split(/\r?\n\r?\n/).filter((t) => t.startsWith('"Server thread"')).join('\n').split('\n').slice(0, 40).join('\n')}\n`));
  }, 4000);
  let least = free;
  const frees = log('free.txt');
  const lowest = setInterval(() => { const f = os.freemem(); least = Math.min(least, f / 2 ** 30); fs.writeSync(frees, `${Date.now()} ${f}\n`); }, 500);
  const guard = setInterval(() => {
    tight = os.freemem() < 1.2 * 2 ** 30 ? tight + 1 : 0;
    if (tight >= 3) stop('memory ran short'); else if ((seen = authorPlays())) stop(`the author started the game (${seen})`);
    else if (fs.existsSync(path.join(game, 'crash-reports'))) stop('it crashed');
  }, 5000);
  const limit = setTimeout(() => {
    spawnSync(path.join(env.jdk, 'bin/jstack.exe'), [String(java.pid)], { stdio: ['ignore', log('jstack.txt'), 'ignore'] });
    stop(`over ${MINUTES} minutes`);
  }, MINUTES * 60000);
  // the castle's own words, before the next start writes over them
  const idle = () => {
    if (!ACCEPT || part === 'off' || !fs.existsSync(said)) return;
    const text = fs.readFileSync(said, 'utf8'), n = (r) => (text.match(r) || []).length;
    // with its switches off Streams Reflowing still notes a plan for every region, an empty one
    const plans = text.split('\n').filter((l) => l.includes('SR-PLANTIME')), rivers = plans.filter((l) => !/ total, 0 segs, 0 lakes,/.test(l)).length;
    fact('the castle plans no rivers and reads no loot', !rivers && !n(/Found mod file "JustEnoughStructures/g), `${rivers} of ${plans.length} regions with a river or lake, Just Enough Structures loaded ${n(/Found mod file "JustEnoughStructures/g)} times`);
  };
  const code = await new Promise((r) => java.on('exit', r)), lack = lastWord(path.join(out, 'console.log'));
  if (lack) why = `the game ran out of memory, ${heapOf(part)} MB (${lack})`;
  clearInterval(poll); clearInterval(guard); clearInterval(lowest); clearInterval(look); clearTimeout(limit);
  if (PACK) idle();
  if (server) {
    const land = path.join(shared, 'land.txt'), is = fs.existsSync(land) ? fs.readFileSync(land, 'utf8') : 'it never said so';
    fact("round the lent castle is an empty world, as round Wicket's own", is === 'nothing', is);
  }
  if (PACK && ACCEPT && part !== 'off') sameInTheCastle();
  if (CASTLE && ACCEPT) {
    fact(`the castle that stands is "${NAME}", by its server's own word`, standing().endsWith(`config/wicket/castles/${NAME}.zip`), standing());
    const own = ['config/wicket/castle.zip', `config/wicket/castles/${NAME}.zip`].map((f) => path.join(game, f)), from = [path.join(env.main, 'minecraft/config/wicket/castle.zip'), CASTLE];
    own.forEach((f, i) => { if (i || argv.includes('--own-castle')) fact(`${path.basename(f)} is the same file as before`, fs.existsSync(f) && digest(f) === digest(from[i]), fs.existsSync(f) ? digest(f) : 'it is gone'); });
  }
  if (killed) {
    let s = 0;
    while (alive(killed) && s < 30) { await sleep(1000); s++; }
    fact('a killed game: nothing of its castle is left', !alive(killed), `gone after ${s} s at most`);
  }
  const pid = ACCEPT && fs.existsSync(path.join(shared, 'pid.txt')) && Number(fs.readFileSync(path.join(shared, 'pid.txt'), 'utf8'));
  if (pid && pid !== killed) { await sleep(5000); fact('no castle outlives the game', !alive(pid), pid); }
  // only these open several copies of one world, whose maps can be laid beside each other
  if (part === 'door' || PACK && ['hall', 'back'].includes(part)) for (const f of maps.judge(path.join(game, 'journeymap/data'), begun)) fact(f.name, f.ok, f.more);
  // told to stop and left to it: killing the tool would leave its server behind
  fs.writeFileSync(path.join(shared, 'stop.txt'), '');
  for (let i = 0; server && i < 90 && !serverEnded; i++) await sleep(1000);
  if (server && !serverEnded) console.log("THE LENT SERVER IS STILL THERE, pid file: " + path.join(shared, 'pid.txt'));
  for (const f of ['logs/latest.log', 'crash-reports', 'wicketlook', 'wicket/castle/console.txt', 'wicket/castle/start.args', 'wicket/castle/logs', 'wicket/castle/crash-reports', ...(fs.existsSync(path.join(game, 'wicket/castle')) ? fs.readdirSync(path.join(game, 'wicket/castle')) : []).filter((f) => /^gc-\d+\.txt$/.test(f)).map((f) => 'wicket/castle/' + f)]) if (fs.existsSync(path.join(game, f))) fs.cpSync(path.join(game, f), path.join(out, path.basename(f)), { recursive: true });
  console.log(`${part}: exit ${code} after ${Math.round((Date.now() - begun) / 1000)} s, ${free.toFixed(1)} GB was free, ${least.toFixed(1)} at the lowest${why ? ', STOPPED: ' + why : ''}`);
  if (/author/.test(why)) process.exit(6);
  return { part, out, why };
}

/** The castle's own word on its hitches, at each of its starts in this part. A server owns up from 2 s on. */
function hitches(out, lines) {
  const logs = path.join(out, 'logs'), console_ = path.join(out, 'console.txt'), first = lines.find((l) => l.kind === 'first'), begun = first ? first.at - first.ms : 0;
  const own = !fs.existsSync(logs) ? [] : fs.readdirSync(logs).filter((f) => f === 'latest.log' || /^\d.*\.log\.gz$/.test(f)).map((f) => {
    const b = fs.readFileSync(path.join(logs, f)), text = (f.endsWith('.gz') ? zlib.gunzipSync(b) : b).toString('utf8');
    const at = /^\[(\d+)([A-Za-z]+)(\d{4}) ([\d:]+)\.\d+\].*Wicket: the castle stands/m.exec(text);
    return { text, at: at ? Date.parse(at.slice(1, 5).join(' ')) : NaN };
  }).filter((l) => l.at >= begun).sort((a, b) => a.at - b.at).map((l) => l.text); // the folder keeps the starts of earlier parts too
  const texts = own.length ? own : fs.existsSync(console_) ? [fs.readFileSync(console_, 'utf8')] : [];
  return texts.map((text, i) => {
    const late = (s) => [...s.matchAll(/Can't keep up![^\r\n]*?Running (\d+)ms/g)].map((m) => m[1] + ' ms').join(', ') || 'none', joined = text.indexOf(' logged in with entity id ');
    return `hitches of the castle's server, start ${i + 1} of ${texts.length}: ${joined < 0 ? late(text) + ', nobody joined' : `before the player joined ${late(text.slice(0, joined))}; after it ${late(text.slice(joined))}`}`;
  });
}

function judge({ part, out }) {
  const file = path.join(out, 'wicketlook/results.jsonl');
  const lines = fs.existsSync(file) ? fs.readFileSync(file, 'utf8').trim().split('\n').map((l) => JSON.parse(l)) : [];
  const facts = lines.filter((l) => l.kind === 'fact'), told = (f) => TOLD && onlyLate(f), bad = facts.filter((f) => !f.ok && !told(f)), ended = lines.some((l) => l.kind === 'end');
  console.log(`\n== ${part}`);
  for (const f of facts) console.log(`${f.ok ? 'ok  ' : told(f) ? 'TOLD' : 'FAIL'} ${f.name}${f.detail ? '  (' + f.detail.slice(0, 400) + ')' : ''}`);
  const s = (ms) => (ms / 1000).toFixed(1) + ' s';
  for (const l of lines) {
    if (l.kind === 'first') console.log(`time: the first screen (${l.screen}) ${s(l.ms)} after the game was started`);
    if (l.kind === 'castle') console.log(`time: the castle's process was begun ${s(l.aheadMs)} before that`);
    if (l.kind === 'stands' && l.beganMs) console.log(`time: ${l.when}, the castle stood ${s(l.beganMs)} after its process was begun`);
    if (l.kind === 'control') console.log(`time: ${l.way}, the player has control ${s(l.fromThePicturesEndMs)} after the picture was gone, ${s(l.fromTheMeltingMs)} after it began to melt`);
    if (l.kind === 'memory') console.log(`memory, ${l.when}: the game's heap holds ${l.heapMb} MB of ${l.ofMb}, ${l.chunks} chunks are there; drawn: ${l.drawn}`);
    if (l.kind === 'hall') console.log(`the hall, ${l.save}, ${l.ahead ? 'WITH' : 'without'} the building: usual picture ${l.usual} ms, one in twenty over ${l.slow20}, longest ${l.longest}; ${l.over33} over 33 and ${l.over50} over 50 of ${l.pictures} in ${l.seconds} s; the slowest ${l.slowest.join(', ')}${l.built ? `; ${l.built} of them held a building, and it pushed ${l.pushedOver33} over 33 ms and ${l.pushedOver50} over 50, in ms: ${l.slowestBuilt.join(', ')}` : ''}`);
    if (l.kind === 'unsteady') console.log(`item groups that come out otherwise each time they are built, ${l.save}: ${l.groups.join('; ') || 'none'}`);
    if (l.kind === 'read') console.log(`read, ${l.save}, ${l.apart ? "on Wicket's thread" : "in the game's own way"}: ${l.ms} ms and ${l.pictures} pictures until its server began; the longest ${l.longest} ms, all over 50 together ${l.held}; the slowest ${l.slowest.join(', ')}`);
    if (l.kind === 'groups') console.log(`the item groups, ${l.save}: built anew in ${l.ms} ms; the slowest ${l.slowest.join(', ')}`);
    if (l.kind === 'group failed') console.log(`the item group ${l.name} could not be built anew: ${l.why}`);
    if (l.kind === 'in') console.log(`time: ${l.when}, the player was in the castle ${s(l.ms)} after the game was started`);
  }
  for (const l of lines) if (l.kind === 'kept') console.log(`kept in the game after ${l.save} was closed: ${l.what}`);
  if (part !== 'off') hitches(out, lines).forEach((h) => console.log(h));
  const memory = path.join(out, 'memory.txt');
  if (fs.existsSync(memory)) {
    const m = fs.readFileSync(memory, 'utf8').split(/\r?\n/).filter(Boolean).map((l) => l.split(' ')), gb = (b) => (b / 2 ** 30).toFixed(2);
    const near = (who, at) => { const x = m.filter((l) => l[1] === who).sort((p, q) => Math.abs(p[0] - at) - Math.abs(q[0] - at))[0]; return x && Math.abs(x[0] - at) < 3000 ? x : null; };
    for (const l of lines.filter((x) => x.kind === 'stands' || x.kind === 'inside' || x.kind === 'memory')) for (const who of ['castle', 'game']) {
      const x = near(who, l.at);
      if (x) console.log(`memory, ${l.kind}${l.when ? ', ' + l.when : ''}, ${who}: ${gb(x[2])} GB in use, ${gb(x[3])} GB its own`);
    }
    const from = lines.find((l) => l.kind === 'alone from'), to = lines.find((l) => l.kind === 'alone to');
    const x = from && near('castle', from.at), y = to && near('castle', to.at);
    if (x && y && y[0] > x[0]) console.log(`processor: with the player standing in the menu the castle takes ${(100 * (y[4] - x[4]) / (y[0] - x[0])).toFixed(0)} % of one core`);
  }
  console.log(`${facts.length - bad.length} of ${facts.length} facts hold, ${ended ? 'played to its end' : 'NOT PLAYED TO ITS END'}. Pictures: ${path.join(out, 'wicketlook/shots')}`);
  if (DOOR) {
    // the figure that says whether the castle can hold beside a world on this computer
    const free = fs.readFileSync(path.join(out, 'free.txt'), 'utf8').split('\n').filter(Boolean).map((l) => l.split(' ').map(Number));
    const lowestIn = (a, b) => { const x = free.filter((l) => l[0] >= a && l[0] <= b).map((l) => l[1]); return x.length ? (Math.min(...x) / 2 ** 30).toFixed(2) : '?'; };
    const slow = lines.filter((l) => l.kind === 'slow'), between = (a, b) => slow.filter((l) => l.at >= a && l.at <= b).map((l) => l.ms).join(', ') || 'none';
    for (const b of lines.filter((l) => l.kind === 'back')) console.log(`time: from ${b.save} back: the castle is there after ${s(b.castleMs)}, and the player can walk in it after ${s(b.ms)}`);
    for (const c of lines.filter((l) => l.kind === 'crossed')) {
      const from = lines.filter((l) => l.kind === 'chosen' && l.save === c.save && l.at < c.at).at(-1), ready = lines.filter((l) => l.kind === 'ready' && l.save === c.save && l.at < c.at).at(-1);
      console.log(`pictures over 100 ms, ${c.save}, in ms: until the door opened ${between(from.at, ready.at)}; at the step and 10 s after it ${between(c.at - 3000, c.at + 10000)}`);
      console.log(`the longest picture, ${c.save}, at the step and 10 s after it: ${Math.max(0, ...slow.filter((l) => l.at >= c.at - 3000 && l.at <= c.at + 10000).map((l) => l.ms)) || 'under 100'} ms`);
      console.log(`free memory, ${c.save}: ${lowestIn(from.at - 1000, from.at)} GB when it was chosen, ${lowestIn(from.at, c.at)} at the lowest with both open, ${lowestIn(c.at, c.at + 60000)} in the minute after the crossing`);
    }
  }
  let more = 0;
  const saves = require('./saves.js');
  if (DOOR && PACK) {
    const log = path.join(out, 'latest.log'), text = fs.existsSync(log) ? fs.readFileSync(log, 'utf8') : '';
    // EMI took its enchantments from the castle while that was closed (Wicket 0.8.1 and before)
    const foreign = text.split('no ID available').length - 1;
    console.log(`${foreign ? 'FAIL' : 'ok  '} EMI made no recipe with the castle's things: ${foreign} lines say "no ID available"`);
    if (foreign) more++;
    console.log(`EMI held, world by world: ${saves.emiHeld(text).map((h) => `${h.world}${h.crossed ? ' (through the door)' : ''} ${h.holds || 'nothing yet'}`).join('; ') || 'nothing'}`);
    if (WITHOUT && /^door(-without)?$/.test(part)) {
      // a name that no fix has would switch nothing off, and the two starts would be alike
      const as = part === 'door' ? 'armed' : 'skipped', ok = new RegExp(`Fix ${WITHOUT} ${as}\\b`).test(text);
      console.log(`${ok ? 'ok  ' : 'FAIL'} control: ${WITHOUT} was ${as} in this start`);
      if (!ok) more++;
    }
  }
  if (part === 'door') more += saves.report(path.join(out, 'wicketlook'), PACK);
  if (/^read/.test(part)) more += saves.reportRead(path.join(out, 'wicketlook'), !PACK ? 'all' : part);
  if (['door-own', 'back', 'stand'].includes(part)) {
    const log = path.join(out, 'latest.log');
    for (const x of saves.judgeLog(fs.existsSync(log) ? fs.readFileSync(log, 'utf8') : '')) { console.log(`${x.ok ? 'ok  ' : 'FAIL'} ${x.name}${x.ok ? '' : ': ' + x.more}`); if (!x.ok) more++; }
  }
  if (['page', 'page-left', 'page-waits'].includes(part)) {
    const log = path.join(out, 'latest.log'), text = fs.existsSync(log) ? fs.readFileSync(log, 'utf8') : '';
    const wrong = text.split(/\r?\n/).filter((l) => /\/(ERROR|FATAL)\] \[world_preview\//.test(l) || /\/(WARN|ERROR)\] \[faetouched_fixes\/.*world_preview/.test(l));
    console.log(`${text && !wrong.length ? 'ok  ' : 'FAIL'} neither World Preview nor its fixes complain in the log${wrong.length ? ': ' + wrong.slice(0, 4).join(' | ').slice(0, 900) : ''}`);
    if (!text || wrong.length) more++;
  }
  return ended && !bad.length && facts.length && !more ? 0 : 1;
}

/** The start with the mend against the one without it: what the maps and the worlds of the same seeds are. */
function sameLand(played) {
  const land = (part, of, seed, when) => {
    const p = played.find((x) => x.part === part), file = p && path.join(p.out, 'wicketlook/results.jsonl');
    const l = !file || !fs.existsSync(file) ? [] : fs.readFileSync(file, 'utf8').trim().split('\n').map((x) => JSON.parse(x)).filter((x) => x.kind === 'land' && x.of === of && x.seed === seed && (!when || x.when.startsWith(when)));
    return l.length === 1 ? l[0].places : null; // none, or two where one was meant: nothing to hold against the other
  };
  const twelve = (a) => a && a.filter((x) => !/^seed /.test(x)).length === 12;
  let bad = 0;
  const say = (name, a, b, same = true) => {
    const ok = twelve(a) && twelve(b) && (JSON.stringify(a) === JSON.stringify(b)) === same, differ = a && b ? a.map((x, i) => (x === b[i] ? null : `${x} / ${b[i]}`)).filter(Boolean) : [];
    console.log(`${ok ? 'ok  ' : 'FAIL'} ${name}${ok && same ? '' : `  (${!a || !b ? 'one of them is missing' : `${differ.length} differ, as ${differ[0]}`})`}`);
    if (!ok) bad++;
  };
  console.log('\n== the same land with the mend and without it, at twelve places');
  const world = land('page-waits', 'world', 'tulips');
  say('the map of "tulips"', land('page-waits', 'map', 'tulips'), land('page', 'map', 'tulips'));
  say('a world made after its map was drawn: biome, climate, height of the ground', world, land('page', 'world', 'tulips', 'after'));
  say('a world made while the server of its map was made', world, land('page', 'world', 'tulips', 'while'));
  say('the map of "roses", typed while the server for "tulips" was made', land('page-waits', 'map', 'roses'), land('page', 'map', 'roses'));
  say('control: the two seeds are told apart', land('page', 'map', 'tulips'), land('page', 'map', 'roses'), false);
  return bad;
}

(async () => {
  fs.mkdirSync(work, { recursive: true });
  note(work);
  const test = withBuildSlot('javac of prototypes/wicket-title', build);
  if (argv[0] === 'build') return;
  if (argv[0] === 'server') {
    const usual = await measureServer(test, 'usual', []), castle = usual && await measureServer(test, 'castle', CASTLE_JAVA);
    if (castle) console.log(`the castle's settings save ${(usual.own - castle.own).toFixed(2)} GB`);
    process.exitCode = castle ? 0 : 1;
    return;
  }
  if (authorPlays() || otherClient()) { console.log('NOT STARTED, a game client is running'); process.exit(6); }
  prepare(test);
  if (argv[0] === 'check') { console.log(`checked: ${fs.readdirSync(path.join(game, 'mods')).filter((f) => f.endsWith('.jar')).length} jars stand in ${game}, and no game was started`); process.exit(0); }
  const all = path.join(work, (PACK ? 'run-pack' : 'run') + (DOOR ? '-door' : PASSAGE ? '-passage' : WORKS ? '-works' : NAMED ? '-named' : FLIGHT ? '-flight' : '')), played = [];
  fs.rmSync(all, { recursive: true, force: true });
  // the first start finds nothing in the computer's memory yet, so the two whose times are compared come after it
  const parts = START ? ['start-own', 'asleep-own'] : MENU ? [MAPS ? 'maps' : 'menu'] : LEFT ? ['page-left'] : PAGE ? [...(PACK ? [] : ['page-unmended']), 'page-waits', 'page'] : WAIT ? ['wait'] : BACK ? ['back'] : STAND ? ['stand'] : CUT ? ['cut'] : HALL ? ['hall'] : READ ? (!PACK ? ['read'] : argv.includes('cut') ? ['read-cut'] : ['read', 'read-cut']) : ONCE ? [STRAIGHT ? 'door-straight' : 'door-once'] : WORKS ? ['works', 'works-next'] : NAMED ? ['named'] : PASSAGE ? (PACK || argv.includes('plain') ? ['passage'] : ['passage', 'passage-shaders']) : FLIGHT ? (PACK || argv.includes('plain') ? ['flight'] : ['flight', 'flight-shaders']) : DOOR ? ['door', ...(PACK ? [] : ['door-next']), ...(PACK && ACCEPT ? ['door-own'] : []), ...(WITHOUT ? ['door-without'] : [])] : !ACCEPT ? ['first'] : PACK ? ['first', 'own', 'off', 'early'] : ['first', 'off', 'early'];
  for (const part of parts) {
    played.push(await play(test, part, all));
    if (played.at(-1).why) break; // stopped from outside: the next would fare no better
  }
  process.exit(played.map(judge).concat(PAGE && !LEFT ? sameLand(played) : 0).some(Boolean) || played.some((p) => p.why) || played.length < parts.length ? 1 : 0); // the meter runs for ever, and would keep this open with the whole computer held
})();
