#!/usr/bin/env node
// Plays one scene of the game on another PC, judges it by itself and hands back texts and pictures. One recipe for all
// scenes: what may be played stands in tools/play-scenes.json, and the commit names one row of it in trials/play.txt.
//
//   node tools/play-scene.js --pack <folder> [--memory <MB>] [--java <name>] [--results <folder>]
//   node tools/play-scene.js <scene> --pack ...   the same with the scene named here, to try one
//   node tools/play-scene.js list                 the scenes, what each plays and what counts as passed
//   node tools/play-scene.js restore              only ends and clears what a cut-off run left
//
//   --pack <folder>      the instance of the published test pack in Prism Launcher, up to date and started once. It is only read
//   --memory <MB>        the game's memory, 4096 to 12288. As much must be free. A small client keeps its own
//   --java <name>        the game's Java switches by name: usual (none, as testers have it) or zgc. A small client keeps its own
//   --results <folder>   where the texts and pictures go (default local/temp/play-scene-results/<scene> of this clone)
//   --wait <minutes>     where this PC has a line of tests: how long it may wait for its turn. Without it, what is left of the hour
//
// It runs in a fresh clone of its own, at the commit that is tested, on Windows with Node, Git and a JDK 21:
//   1. builds the suite and the Fixes, and copies the test pack's other jars, by this commit's own list. Settings and
//      scripts are this commit's
//   2. plays, with a made-up player's name and no account, and ends the game after the scene's minutes. All in all it takes
//      less than an hour
//   3. puts only .txt, .csv, .png and .bin into the results, at most 60 MB, without names and paths of the PC
//   4. takes away what it laid into the clone, and ends what it started. A run that was cut off is cleared by the next one
//
// Its last line, and the exit code:   PASSED <scene>   0      FAILED <scene>: <why>   1      NOT RUN <scene>: <why>   3
// BEGAN <scene> stands before the game's start: as the last line it says that the run was cut off.
//
// Nobody is answered for: a scene with a castle needs a server, and runs only where a person has accepted Minecraft's
// terms for it. This script looks for their answer and never gives one.
// knowledge/guides/testing/scenes-on-another-pc.md; test, without a game: node tools/test-play-scene.js
'use strict';
const fs = require('fs');
const os = require('os');
const crypto = require('crypto');
const path = require('path');
const { spawn, spawnSync } = require('child_process');
const { tempRoot } = require('./temp.js');
const slots = require('./headless-slots.js');
const turn = require('./whole-run.js');
const setup = require('./dev-setup.js');
const { VARIABLE: PRISM } = require('./prism-data.js');

const ROOT = path.resolve(__dirname, '..');
const LIST = path.join(__dirname, 'play-scenes.json');
const PLAY = path.join(ROOT, 'trials/play.txt'); // the scene's name, in the commit itself
const CODE = { PASSED: 0, FAILED: 1, 'NOT RUN': 3 };
const JAVA = { usual: [], zgc: ['-XX:+UseZGC', '-XX:+ZGenerational'] }; // for Java 21; later ones know no other ZGC
const MARK = 'play-scene, made by tools/play-scene.js'; // the instance's name: nobody's own instance is called that
const LIMIT_MB = 60, TEXT_MB = 6; // all that is handed back, and one text
const SPARE_GB = 8; // on the disk, for two copies of the jars, the builds and a world
const SCRATCH = path.join(os.homedir(), 'faetouched-headless'); // where the line of tests and its server live, if this PC has them
const INNER = 'FAETOUCHED_PLAY_SCENE'; // set for its own second start, inside the turn: the folder of this run
const ALL_MINUTES = 57; // for everything together: whoever started it ends it after 60
const LEAST_MB = 4096, MOST_MB = 12288;
const NUMBERS = ['frames.bin', 'ticks.bin']; // the recorder's own, nothing but numbers
const TEXTS = ['.txt', '.log', '.csv', '.json', '.jsonl'];

/** Ends the run with NOT RUN or FAILED. */
class Over extends Error {
  constructor(verdict, why) { super(why); this.verdict = verdict; }
}
const notRun = (why) => { throw new Over('NOT RUN', why); };

// ---------------------------------------------------------------- what is asked for

const NAME = /^[a-z0-9]+(-[a-z0-9]+)*$/;
const readList = (file = LIST) => JSON.parse(fs.readFileSync(file, 'utf8')).scenes;

/** The one name in the commit's file. Empty lines and those that begin with # don't count. */
function named(file) {
  if (!fs.existsSync(file)) notRun('no scene was named: this commit has no trials/play.txt');
  const said = fs.readFileSync(file, 'utf8').replace(String.fromCharCode(0xfeff), '').split(/\r?\n/).map((l) => l.trim()).filter((l) => l && !l.startsWith('#'));
  if (said.length !== 1) notRun(`trials/play.txt names ${said.length} scenes, not one`);
  return said[0];
}

/** What was asked for. Everything it doesn't know is refused, never passed on. */
function parse(argv, scenes = readList(), file = PLAY) {
  const inFile = argv[0] === undefined || argv[0].startsWith('--'), name = inFile ? named(file) : argv[0], rest = inFile ? argv : argv.slice(1);
  if (!NAME.test(name) || name.length > 40) notRun('a scene is named by small letters, digits and hyphens');
  const scene = scenes.find((s) => s.name === name);
  if (!scene) notRun(`no scene of that name. There are: ${scenes.map((s) => s.name).join(', ')}`);
  const got = {};
  for (let i = 0; i < rest.length; i += 2) {
    const key = ['--pack', '--memory', '--java', '--results', '--wait'].find((k) => k === rest[i]), value = rest[i + 1];
    if (!key) notRun('an option it does not know: only --pack, --memory, --java, --results and --wait');
    if (!value || value.startsWith('--')) notRun(`${key} wants a value`);
    if (key.slice(2) in got) notRun(`${key} came twice`);
    got[key.slice(2)] = value;
  }
  if (got.memory && !/^\d{4,5}$/.test(got.memory)) notRun('--memory wants megabytes, in digits');
  if (got.memory && (Number(got.memory) < LEAST_MB || Number(got.memory) > MOST_MB)) notRun(`--memory may be ${LEAST_MB} to ${MOST_MB}`);
  if (got.wait && !/^\d{1,3}$/.test(got.wait)) notRun('--wait wants minutes, in digits');
  const memory = scene.memory ? Number(got.memory || scene.memory) : null; // a small client keeps its own, whatever comes with the request
  if (got.java && !Object.keys(JAVA).includes(got.java)) notRun(`--java may be ${Object.keys(JAVA).join(' or ')}`);
  if (scene.pack !== false && !got.pack) notRun('--pack is missing: the folder of the test pack\'s instance');
  return { scene, memory, java: scene.memory ? got.java || 'usual' : null, wait: got.wait ? Number(got.wait) : null, pack: got.pack ? path.resolve(got.pack) : null, results: got.results ? path.resolve(got.results) : null };
}

/** The scene's commands with their places filled in. They come from the list alone. */
const commands = (scene, places) => scene.steps.map((s) => s.map((a, i) => {
  const text = a.replace(/\{(\w+)\}/g, (all, key) => (places[key] === undefined ? all : String(places[key])));
  return i === 0 ? path.join(ROOT, text) : text;
}));

// ---------------------------------------------------------------- texts without names and paths

const plain = (s) => s.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
/** A folder however it is written: with either slash, doubled, or with %20 for a space. */
const anyWay = (p) => p.split(/[\\/]+/).filter(Boolean).map((part) => plain(part).replace(/ /g, '(?: |%20|\\\\ )')).join('(?:[\\\\/]+|%5C|%2F)');
const alone = (word) => `(?<![A-Za-z0-9])${plain(word)}(?![A-Za-z0-9])`;

/** { clean, left }: takes this PC's names and folders out of a text, and says what is still there afterwards. */
function cleaner({ folders = {}, names = [] }) {
  const rules = Object.entries(folders).filter(([, p]) => p && path.parse(p).root !== p).sort((a, b) => b[1].length - a[1].length).map(([word, p]) => [new RegExp(anyWay(p), 'gi'), `<${word}>`]);
  rules.push([/(?<![A-Za-z0-9])[A-Z]:[\\/]+Users[\\/]+[^\\/:*?"<>|\r\n]+?(?=[\\/"'<>|\r\n;,]|$)/gi, '<home>']);
  // whatever else lies on a drive keeps its last name alone. A folder may hold spaces, but "a.jar and" ends a path. In an escaped
  // text a drive may stand right behind the n of a line break
  rules.push([/(?:(?<![A-Za-z0-9])|(?<=\\[nrt]))[A-Z]:[\\/]+(?:(?![^\\/\r\n]*\.[a-z]{2,5}(?:[\s,;)']|\\[nrt"]))[^\\/:*?"<>|\r\n]+[\\/]+)*/gi, '<path>/']);
  rules.push([/(?<![\\\w:>])\\\\(?:\\\\)?[A-Za-z0-9_.-]+(?=\\)/g, '<machine>']); // as Windows writes it before its counters and shares
  // what else the owner has open or what their line of tests holds is theirs
  rules.push([/^.*\bby pid \d+.*$/gm, '<a line about other work on this PC>'], [/(opened beside the run: |too big to measure beside: |a game is open \()[^\n)"]*/g, '$1<a program>']);
  // a sign-in, wherever it came from: by its option, or by its look
  rules.push([/(--(?:accessToken|clientId|xuid|uuid)["',\s=]+)[^\s"',]+/gi, '$1<left out>'], [/eyJ[\w-]{8,}(?:\.[\w-]*)*/g, '<left out>']);
  const words = [...new Set(names.filter((n) => n && n.length >= 3))].map((n) => new RegExp(alone(n), 'gi'));
  const left = [/(?:(?<![A-Za-z0-9])|(?<=\\[nrt]))[A-Z]:[\\/]/i, ...words.map((w) => new RegExp(w.source, 'i'))];
  return {
    clean: (text) => words.reduce((t, w) => t.replace(w, '<name>'), rules.reduce((t, [find, to]) => t.replace(find, to), text)),
    left: (text) => left.some((r) => r.test(text)),
  };
}

const SKIP = new Set(['mods', 'config', 'defaultconfigs', 'server_scripts', 'client_scripts', 'startup_scripts', 'data', 'saves', 'resourcepacks', 'shaderpacks', 'datapacks', 'ldlib2', 'assets', 'classes', 'inner', 'pristine', 'parked', 'worlds', 'journeymap', 'libraries', 'natives']);
/** Every file below a folder that may be handed back: texts, and the pictures that a scene took itself. Textures aren't ours to give. */
function* files(dir, shots = false) {
  for (const e of fs.readdirSync(dir, { withFileTypes: true })) {
    const at = path.join(dir, e.name), name = e.name.toLowerCase();
    if (e.isDirectory()) {
      if (!SKIP.has(name) && !name.startsWith('.') && !name.startsWith('probe-')) yield* files(at, shots || ['shots', 'screenshots'].includes(name));
    } else if (e.isFile() && (TEXTS.includes(path.extname(name)) || NUMBERS.includes(name) || (shots && path.extname(name) === '.png')) && !['options.txt', 'programs.csv'].includes(name) && !name.startsWith('usercache')) yield at;
  }
}

const isPng = (b) => b.length > 8 && b.readUInt32BE(0) === 0x89504e47;
/** A text that is too long keeps its beginning and its end. */
function shortened(text, most = TEXT_MB * 2 ** 20) {
  if (text.length <= most) return text;
  const half = Math.floor(most / 2);
  return `${text.slice(0, half)}\n\n[... ${text.length - 2 * half} letters left out ...]\n\n${text.slice(-half)}`;
}

/** Copies what may be handed back. from: [{ dir, as }]. Returns the names of what had to stay. */
function gather(from, to, words, most = LIMIT_MB * 2 ** 20) {
  const all = from.filter(({ dir }) => fs.existsSync(dir)).flatMap(({ dir, as }) => [...files(dir)].map((file) => ({ file, name: words.clean(path.join(as, path.relative(dir, file)).split(path.sep).join('/')).replace(/[<>]/g, '') })));
  const kind = (f) => ['.png', '.bin'].indexOf(path.extname(f.file).toLowerCase()); // the texts first, then the pictures as they fit, then the numbers
  all.sort((a, b) => kind(a) - kind(b) || fs.statSync(a.file).size - fs.statSync(b.file).size);
  let size = 0;
  const stayed = [];
  for (const f of all) {
    let data = fs.readFileSync(f.file);
    if (kind(f) === 0) { if (!isPng(data)) { stayed.push(`${f.name}: no picture`); continue; } }
    else if (kind(f) < 0) {
      const text = words.clean(shortened(data.toString('utf8')));
      if (words.left(text)) { stayed.push(`${f.name}: it still named something of this PC`); continue; }
      data = Buffer.from(text, 'utf8');
      if (!/\.(txt|csv)$/i.test(f.name)) f.name += '.txt'; // the other side takes no .log and no .json
    }
    if (size + data.length > most) { stayed.push(`${f.name}: over ${LIMIT_MB} MB in all`); continue; }
    size += data.length;
    const at = path.join(to, f.name);
    try { fs.mkdirSync(path.dirname(at), { recursive: true }); fs.writeFileSync(at, data); } catch (e) { stayed.push(`${f.name}: ${e.code}`); }
  }
  return stayed;
}

// ---------------------------------------------------------------- did it pass

const lines = (file) => (fs.existsSync(file) ? fs.readFileSync(file, 'utf8').split(/\r?\n/) : []);

/** A scene of prototypes/performance/run.js, which keeps a record but gives no verdict. Returns { verdict, why }. */
function judgePack(dir, want) {
  const bad = (why) => ({ verdict: 'FAILED', why });
  if (!fs.existsSync(path.join(dir, 'run.json'))) return bad('the run left no record');
  const run = JSON.parse(fs.readFileSync(path.join(dir, 'run.json'), 'utf8')), log = lines(path.join(dir, 'latest.log'));
  if (/author|opened beside/.test(run.stopped)) return { verdict: 'NOT RUN', why: `it was disturbed: ${run.stopped}` };
  if (run.stopped) return bad(`it was stopped: ${run.stopped}`);
  if (fs.existsSync(path.join(dir, 'crash-reports'))) return bad('the game crashed');
  if (run.exit !== 0) return bad(`the game ended with exit code ${run.exit}`);
  if (run.failed) return bad(`${run.failed} steps failed, the first: ${(log.find((l) => l.includes('STEP FAILED')) || '').split('STEP FAILED').pop().trim().slice(0, 200)}`);
  const phases = lines(path.join(dir, 'phases.csv')).slice(1).map((l) => l.split(',')[1]);
  const missing = (want.phases || []).filter((p) => !phases.includes(p));
  if (missing.length) return bad(`it never came to ${missing.join(', ')}`);
  if (want.land) {
    const there = log.map((l) => /SETTLED after \d+ s, C: \d+\/(\d+)/.exec(l)).filter(Boolean).map((m) => Number(m[1]));
    if (there.length !== want.land.times || there.some((n) => n !== want.land.sections)) return bad(`the land was whole ${there.filter((n) => n === want.land.sections).length} times, not ${want.land.times}`);
  }
  if (want.places) {
    const places = new Set(log.map((l) => /STATE \S+ client pos=(\([^)]*\))/.exec(l)).filter(Boolean).map((m) => m[1]));
    if (places.size < want.places) return bad(`the player was seen at ${places.size} places, not ${want.places}: it did not fly`);
  }
  return { verdict: 'PASSED', why: '' };
}

/** A runner's own exit code and words. 6, 7 and 75 are its ways to say that it never began, or that it was disturbed. */
function judgeRunner(code, text) {
  const said = text.split(/\r?\n/).map((l) => l.trim()).filter(Boolean);
  const last = (...kinds) => { for (const k of kinds) { const hit = said.filter((l) => k.test(l)).pop(); if (hit) return hit.slice(0, 300); } return 'it said nothing'; };
  if (code === 0) return { verdict: 'PASSED', why: '' };
  if ([6, 7, slots.GAVE_UP].includes(code)) return { verdict: 'NOT RUN', why: last(/NOT STARTED|GAVE UP|STOPPED/, /./) };
  const facts = said.filter((l) => /^FAIL /.test(l) || /^\{.*"ok":false/.test(l)).map((l) => l.replace(/^FAIL /, ''));
  return { verdict: 'FAILED', why: facts.length ? `${facts.length} facts don't hold, the first: ${facts[0].slice(0, 300)}` : `exit code ${code}: ${last(/^FAILED: |STOPPED: |CRASH REPORT|STEP FAILED/, /facts hold|checks, \d+ failed/, /./)}` };
}

/** All parts of a scene together: one that failed outweighs one that didn't run, and that one outweighs the rest. */
const together = (parts) => parts.find((p) => p.verdict === 'FAILED') || parts.find((p) => p.verdict === 'NOT RUN') || parts[0] || { verdict: 'FAILED', why: 'nothing was played' };

// ---------------------------------------------------------------- what is laid into the clone, and taken away again

const placeOf = (root = ROOT) => path.join(tempRoot(root), 'play-scene');
const noteFile = (root) => path.join(placeOf(root), 'begun.json');
const readNote = (root) => { try { return JSON.parse(fs.readFileSync(noteFile(root), 'utf8')); } catch { return null; } };
/** Written whole beside the old one and renamed: a run may be cut off at any moment. */
function writeNote(root, note) {
  fs.mkdirSync(placeOf(root), { recursive: true });
  const next = noteFile(root) + '.new';
  fs.writeFileSync(next, JSON.stringify(note, null, 1));
  fs.renameSync(next, noteFile(root));
}

/** Ends programs by their number, if they are still the ones that were noted: Windows gives a number to another program later. */
function endNoted(noted, { processes = slots.listProcesses, kill = (pid) => process.kill(pid) } = {}) {
  if (!noted || !noted.length) return [];
  const now = processes(), there = noted.filter((n) => now.some((p) => p.pid === n.pid && p.born === n.born));
  for (const n of there) try { kill(n.pid); } catch (e) { if (e.code !== 'ESRCH') throw e; }
  return there;
}

/** The scene that is being played in this clone right now, or null. */
function underWay(root = ROOT, processes = slots.listProcesses) {
  const note = readNote(root);
  return note && note.pid && processes().some((p) => p.pid === note.pid && p.born === note.born) ? note.scene : null;
}

/** Takes away what a run laid down, going by its own note alone. */
function restore(root = ROOT, deps = {}) {
  const note = readNote(root);
  if (!note) return null;
  const ended = endNoted(note.programs, deps);
  const inside = (rel) => {
    const at = path.resolve(root, rel);
    if (!at.startsWith(path.resolve(root) + path.sep)) throw new Error(`the note names ${rel}, outside the clone`);
    return at;
  };
  for (const rel of note.laid || []) fs.rmSync(inside(rel), { recursive: true, force: true, maxRetries: 10, retryDelay: 300 });
  for (const [rel, text] of Object.entries(note.was || {})) fs.writeFileSync(inside(rel), text);
  fs.rmSync(path.join(placeOf(root), 'work'), { recursive: true, force: true, maxRetries: 10, retryDelay: 300 });
  fs.rmSync(noteFile(root), { force: true });
  return { scene: note.scene, ended: ended.length, laid: (note.laid || []).length };
}

/** Each file of the test pack with its size and time: nothing in there may change. */
function look(dir) {
  const seen = new Map();
  for (const e of fs.readdirSync(dir, { withFileTypes: true, recursive: true })) {
    if (!e.isFile()) continue;
    const at = path.join(e.parentPath || e.path, e.name);
    try { const s = fs.statSync(at); seen.set(path.relative(dir, at), `${s.size} ${s.mtimeMs}`); } catch { /* gone meanwhile */ }
  }
  return seen;
}
const changed = (before, after) => [...new Set([...before.keys(), ...after.keys()])].filter((k) => before.get(k) !== after.get(k));

const git = (...args) => { const r = spawnSync('git', ['-C', ROOT, ...args], { encoding: 'utf8', windowsHide: true }); if (r.status !== 0) notRun(`git ${args[0]} failed: ${String(r.stderr || r.error).trim().slice(0, 200)}`); return r.stdout.trimEnd(); };

/** Only in a clone that is there for this: never where somebody plays or works. */
function checkClone(root = ROOT) {
  if (setup.isLinkedWorktree(root)) notRun('this is a worktree of another checkout: it wants a clone of its own');
  for (const f of ['instance.cfg', 'minecraft/saves', 'minecraft/options.txt']) if (fs.existsSync(path.join(root, f))) notRun(`this clone holds ${f}: somebody plays in it. It wants a clone of its own`);
  const mods = path.join(root, 'minecraft/mods');
  if (fs.existsSync(mods) && fs.readdirSync(mods).some((f) => f.endsWith('.jar'))) notRun('this clone holds mod jars already. It wants a clone of its own');
  const odd = git('status', '--porcelain');
  if (odd) notRun(`the clone differs from its commit in ${odd.split('\n').length} files: nobody could say what was tested`);
}

/** The test pack's folder, and Prism's around it. */
function checkPack(pack) {
  if (!fs.existsSync(path.join(pack, 'minecraft/mods'))) notRun('--pack is no instance of Prism Launcher: it holds no minecraft/mods');
  const inside = (a, b) => (a + path.sep).toLowerCase().startsWith((b + path.sep).toLowerCase());
  if (inside(pack, ROOT) || inside(ROOT, pack)) notRun('the clone and the test pack may not lie inside each other');
  const prism = path.resolve(pack, '../..'), { neoforge } = setup.readMmcVersions(ROOT);
  for (const f of ['libraries', 'assets/indexes/17.json', 'meta/net.minecraft/1.21.1.json']) if (!fs.existsSync(path.join(prism, f))) notRun(`Prism's folder two above the test pack has no ${f}: start the pack once in Prism`);
  if (!fs.existsSync(path.join(prism, 'libraries/net/neoforged/neoforge', neoforge))) notRun(`this commit plays with NeoForge ${neoforge}, which Prism doesn't have: bring the test pack up to date and start it once`);
  return prism;
}

/** The jars of other people's mods that this commit plays with, all of them from the test pack. */
function packJars(pack) {
  const { thirdParty } = setup.readEnabledMods(ROOT), dir = path.join(pack, 'minecraft/mods');
  const missing = thirdParty.filter((f) => !fs.existsSync(path.join(dir, f)));
  if (missing.length) notRun(`the test pack lacks ${missing.length} jars of this commit (${missing.slice(0, 5).join(', ')}${missing.length > 5 ? ' ...' : ''}): bring it up to date`);
  return thirdParty;
}

/** The shader pack that this commit's settings choose, and whether the test pack has it. The published one brings none: a player adds it. */
function shaders(pack) {
  const name = (/^shaderPack=(.+)$/m.exec(fs.readFileSync(path.join(ROOT, 'minecraft/config/iris.properties'), 'utf8')) || [])[1];
  return { name: name && name.trim(), there: !!name && fs.existsSync(path.join(pack, 'minecraft/shaderpacks', name.trim())) };
}

/** Whether a person here has accepted Minecraft's terms for the test server. Only looked at: the answer is theirs alone. */
function termsAccepted(scratch = SCRATCH) {
  const file = path.join(scratch, 'server/eula.txt');
  return fs.existsSync(file) && /^eula=true\s*$/m.test(fs.readFileSync(file, 'utf8'));
}

// ---------------------------------------------------------------- playing

/** Ends a program and all below it. */
const endTree = (pid) => spawnSync('taskkill', ['/PID', String(pid), '/T', '/F'], { windowsHide: true });

/** Notes what runs below this program: whoever clears a cut-off run must know it. Returns the memory it all holds together, in GB. */
function noteBelow(known) {
  try {
    const below = slots.tree(slots.listProcesses(), [process.pid]).filter((p) => p.pid !== process.pid);
    for (const p of below) known.set(p.pid, { pid: p.pid, born: p.born });
    writeNote(ROOT, { ...readNote(ROOT), programs: [...known.values()] });
    return below.reduce((sum, p) => sum + (p.memGb || 0), 0);
  } catch (e) { console.error(`note: the programs could not be listed just now (${e.message})`); return 0; }
}

/** The inner start, in a turn where this PC has a line: plays the steps, ends what runs over the time, writes down how each ended. */
async function play(dir) {
  delete process.env[INNER]; // not for what it starts
  const job = JSON.parse(fs.readFileSync(path.join(dir, 'job.json'), 'utf8')), ends = [], known = new Map();
  let now = null;
  turn.endWithStarter(() => now && endTree(now.pid));
  const memory = { free: os.freemem(), least: Infinity, held: 0 };
  const note = () => { memory.held = Math.max(memory.held, noteBelow(known)); };
  // a list of all programs takes a moment of the processor, so a scene that is timed gets few
  const timers = [setTimeout(note, 15000), setInterval(note, job.often ? 15000 : 60000), setInterval(() => { memory.least = Math.min(memory.least, os.freemem()); }, 1000)];
  const byScene = Date.now() + job.minutes * 60000, until = Math.min(byScene, job.until || Infinity);
  console.log(`BEGAN ${job.scene}`);
  for (const [i, [script, ...args]] of job.steps.entries()) {
    const file = path.join(dir, 'texts', `${i + 1}-${path.basename(path.dirname(script))}.txt`), out = fs.openSync(file, 'w');
    now = spawn(process.execPath, [script, ...args], { cwd: ROOT, stdio: ['ignore', out, out], windowsHide: true });
    let late = false;
    const limit = setTimeout(() => { late = true; note(); endTree(now.pid); }, Math.max(0, until - Date.now()));
    const code = await new Promise((r) => { now.on('exit', r); now.on('error', () => r(null)); });
    clearTimeout(limit);
    fs.closeSync(out);
    now = null;
    ends.push({ code, late, hour: late && until < byScene, file });
    if (late || (code !== 0 && !job.goOn)) break;
  }
  timers.forEach((t) => clearTimeout(t));
  await new Promise((r) => setTimeout(r, 3000)); // what is ending by itself may do so
  const left = endNoted([...known.values()]).length;
  const gb = (bytes) => Math.round(bytes / 2 ** 30 * 10) / 10;
  const memoryGb = { freeAtTheStart: gb(memory.free), leastFree: gb(Math.min(memory.free, memory.least)), heldByTheScene: Math.round(memory.held * 10) / 10 };
  fs.writeFileSync(path.join(dir, 'ends.json'), JSON.stringify({ ends, left, memoryGb }));
  console.log(`PLAYED ${job.scene}`);
}

/** Runs the inner start: in a turn of the line if this PC has one, else alone. A row with `gb` takes a test client's turn, which a second one may share. */
function inTurn(dir, scene, wait) {
  process.env[INNER] = dir;
  const minutes = scene.minutes + 3;
  if (fs.existsSync(path.join(SCRATCH, '.faetouched-headless'))) return turn.runInTurn({ script: __filename, what: `the scene ${scene.name}, as on another PC`, minutes, wait, client: scene.gb ? { gb: scene.gb, folder: dir } : null, verdict: /^PLAYED /m, stderr: fs.openSync(path.join(placeOf(), 'line.txt'), 'w') });
  const child = spawn(process.execPath, [__filename], { stdio: ['ignore', 'pipe', fs.openSync(path.join(placeOf(), 'line.txt'), 'w')], env: { ...process.env, [turn.STARTER_ENV]: String(process.pid) }, windowsHide: true });
  child.stdout.setEncoding('utf8').on('data', (d) => process.stdout.write(d));
  const limit = setTimeout(() => endTree(child.pid), minutes * 60000);
  return new Promise((r) => child.on('close', (code) => { clearTimeout(limit); r(code); }));
}

const NO_NET = /Could not (?:GET|HEAD|download)|UnknownHostException|Connection (?:refused|reset|timed out)|No such host|Read timed out/;

/** Builds both, and returns the stamp of each one's sources. With it in the jars, the same sources give the same sum everywhere. */
async function build(jdk, until) {
  const stamps = {};
  // without the plain tests: GitHub runs those for every commit
  for (const [tool, what] of [['fixes.js', 'the Fixes'], ['suite.js', 'the suite']]) {
    const file = path.join(placeOf(), 'work/texts', `0-build-${tool.split('.')[0]}.txt`), out = fs.openSync(file, 'w');
    const stamp = spawnSync(process.execPath, [path.join(__dirname, tool), 'stamp'], { cwd: ROOT, encoding: 'utf8', windowsHide: true }).stdout.trim();
    if (!/^[0-9a-f]{40}$/.test(stamp)) throw new Error(`no stamp for ${what}`);
    stamps[tool.split('.')[0]] = stamp;
    const p = spawn(process.execPath, [path.join(__dirname, tool), 'gradle', 'assemble', `-PsourceTree=${stamp}`], { cwd: ROOT, stdio: ['ignore', out, out], windowsHide: true });
    const known = new Map(), look = setInterval(() => noteBelow(known), 10000);
    let late = false;
    const limit = setTimeout(() => { late = true; endTree(p.pid); }, Math.max(0, until - Date.now()));
    const status = await new Promise((r) => { p.on('exit', r); p.on('error', () => r(null)); });
    clearTimeout(limit);
    clearInterval(look);
    fs.closeSync(out);
    if (late) notRun(`${what} were not built before the hour was over: a first build here has much to fetch, a second one is quicker`);
    if (status === slots.GAVE_UP) notRun(`${what} got no turn to be built on this PC`);
    if (status !== 0 && lines(file).some((l) => NO_NET.test(l))) notRun(`${what} could not be built, since something could not be fetched: is this PC online?`);
    if (status !== 0) throw new Over('FAILED', `${what} did not build with ${jdk.major}: ${(lines(file).filter((l) => /error:|FAILED|went wrong|Could not/.test(l))[0] || `exit code ${status}`).trim().slice(0, 250)}`);
  }
  return stamps;
}

const CASTLE = 'minecraft/config/wicket-client.toml';
/** No castle in place of the title, whatever the commit's own setting says. A scene that plays the castle is lent one, and its runner sets the switch for itself. */
const castleOff = (text) => (/^[ \t]*castle[ \t]*=/m.test(text) ? text.replace(/^([ \t]*castle[ \t]*=).*$/m, '$1 false') : `castle = false\n${text}`);
/** What a player has answered once and the repository doesn't hold: no castle, and no welcome page of Immersive Portals before the title. */
const ANSWERED = {
  [CASTLE]: castleOff(''),
  'minecraft/config/immersive_portals.json': JSON.stringify({ checkModInfoFromInternet: false, enableUpdateNotification: false, initialScreenShown: true }, null, 2) + '\n',
};
/** The game's settings. render: the render distance in chunks, which a row may set where memory is short. */
const options = (render = 12) => ['version:3955', 'soundCategory_master:0.0', 'onboardAccessibility:false', 'tutorialStep:none', 'skipMultiplayerWarning:true', 'joinedFirstServer:true', 'pauseOnLostFocus:false',
  'narrator:0', 'fullscreen:false', `renderDistance:${render}`, 'simulationDistance:8', 'maxFps:60', 'enableVsync:false', 'lang:en_us', ''].join('\n');

const sha256 = (file) => crypto.createHash('sha256').update(fs.readFileSync(file)).digest('hex');

/** As much as the game may take must be free before it starts. The game wants more beside its heap, but Windows can make room. */
function checkFree(mb, free = os.freemem()) {
  if (free < mb * 2 ** 20) notRun(`only ${Math.floor(free / 2 ** 20)} MB of memory are free, it wants ${mb}`);
}

/** Everything between the request and the verdict. `say` prints a line without names and paths. */
async function run(asked, { say, words }) {
  const { scene, memory, java, pack } = asked, work = path.join(placeOf(), 'work'), texts = path.join(work, 'texts');
  const results = asked.results, began = Date.now(), until = began + ALL_MINUTES * 60000;
  if (process.platform !== 'win32') notRun('it plays on Windows only');
  const busy = underWay();
  if (busy) notRun(`the scene ${busy} is being played in this clone`);
  const cleared = restore();
  if (cleared) say(`cleared what a cut-off run of ${cleared.scene} had left: ${cleared.ended} programs, ${cleared.laid} files and folders`);
  checkClone();
  if (fs.existsSync(results) && fs.readdirSync(results).length) notRun('the folder for the results is not empty');
  const prism = pack && checkPack(pack);
  if (prism) process.env[PRISM] = prism;
  let jdk;
  try { jdk = setup.findJdk21({ root: ROOT }); } catch { notRun('no JDK 21 was found: set JAVA_HOME to one'); }
  process.env.JAVA_HOME = jdk.home;
  if (scene.castle && !termsAccepted()) notRun('it needs a server, and nobody here has accepted Minecraft\'s terms for the test server. Only the person who may do so can: knowledge/guides/testing/scenes-on-another-pc.md says how');
  checkFree(memory || LEAST_MB);
  if (scene.castle) { const { neoforge } = setup.readMmcVersions(ROOT); if (!fs.existsSync(path.join(SCRATCH, 'server/libraries/net/neoforged/neoforge', neoforge))) notRun(`the test server here is not NeoForge ${neoforge}: run node tools/headless-test.js setup once`); }
  const shader = pack ? shaders(pack) : null;
  if (scene.shaders && !shader.there) notRun(`it plays with the shader pack ${shader.name}, which the test pack's shaderpacks folder lacks`);
  const disk = fs.statfsSync(ROOT), freeGb = disk.bavail * disk.bsize / 2 ** 30;
  if (freeGb < SPARE_GB) notRun(`only ${freeGb.toFixed(1)} GB are free on the disk, it wants ${SPARE_GB}`);
  const theirs = scene.pack === false ? [] : packJars(pack), seen = pack ? look(pack) : null;
  const commit = git('rev-parse', 'HEAD'), sums = {}, stamps = {};

  const ours = scene.pack === false ? [] : setup.expectedCustomJars(ROOT).filter((j) => !setup.readEnabledMods(ROOT).disabled.has(path.basename(j.src)));
  const own = ['instance.cfg', 'minecraft/options.txt', ...[...Object.keys(ANSWERED), 'minecraft/local', 'minecraft/shaderpacks'].filter((f) => !fs.existsSync(path.join(ROOT, f)))];
  const was = scene.pack !== false && fs.existsSync(path.join(ROOT, CASTLE)) ? { [CASTLE]: fs.readFileSync(path.join(ROOT, CASTLE), 'utf8') } : {}; // the commit's own, put back at the end
  const me = slots.listProcesses().find((p) => p.pid === process.pid);
  writeNote(ROOT, { scene: scene.name, commit, pid: process.pid, born: me && me.born, began: new Date(began).toISOString(), was, laid: scene.pack === false ? [] : [...own, ...[...theirs, ...ours.map((j) => path.basename(j.src))].map((f) => `minecraft/mods/${f}`)] });
  let end = { verdict: 'FAILED', why: 'it was cut off' }, stayed = [], playing = false, told = [], memoryGb;
  try {
    fs.mkdirSync(texts, { recursive: true });
    for (const k of scene.keep) if (!k.startsWith('{work}')) fs.rmSync(path.join(ROOT, k), { recursive: true, force: true }); // an older run's, which Gradle leaves there
    const mods = path.join(ROOT, 'minecraft/mods');
    if (scene.pack !== false) {
      say(`${theirs.length} jars of the test pack, then the build`);
      for (const f of theirs) fs.copyFileSync(path.join(pack, 'minecraft/mods', f), path.join(mods, f));
      const packs = path.join(pack, 'minecraft/shaderpacks');
      if (own.includes('minecraft/shaderpacks')) { if (fs.existsSync(packs)) fs.cpSync(packs, path.join(ROOT, 'minecraft/shaderpacks'), { recursive: true }); else fs.mkdirSync(path.join(ROOT, 'minecraft/shaderpacks')); }
      if (own.includes('minecraft/local')) fs.mkdirSync(path.join(ROOT, 'minecraft/local'));
      for (const [f, text] of Object.entries(ANSWERED)) if (own.includes(f)) fs.writeFileSync(path.join(ROOT, f), text);
      for (const [f, text] of Object.entries(was)) fs.writeFileSync(path.join(ROOT, f), castleOff(text));
      fs.writeFileSync(path.join(ROOT, 'minecraft/options.txt'), options(scene.render));
      fs.writeFileSync(path.join(ROOT, 'instance.cfg'), ['[General]', `name=${MARK}`, `JavaPath=${path.join(jdk.home, 'bin/javaw.exe').split(path.sep).join('/')}`, `MaxMemAlloc=${memory || 4096}`, 'MinMemAlloc=512', `JvmArgs="${JAVA[java || 'usual'].join(' ')}"`, ''].join('\n'));
      Object.assign(stamps, await build(jdk, until));
      for (const j of ours) { fs.copyFileSync(j.src, path.join(mods, path.basename(j.src))); sums[path.basename(j.src)] = sha256(j.src); }
      checkFree(memory || LEAST_MB);
    }
    fs.writeFileSync(path.join(work, 'job.json'), JSON.stringify({ scene: scene.name, minutes: scene.minutes, until: asked.wait ? null : until, goOn: !!scene.goOn, often: !!scene.gb, steps: commands(scene, { work, memory }) }));
    playing = true;
    const code = await inTurn(work, scene, asked.wait || Math.max(1, Math.round((until - Date.now()) / 60000) - scene.minutes));
    const file = path.join(work, 'ends.json');
    if (!fs.existsSync(file)) {
      if (code === turn.NOTHING_RAN) notRun('this PC\'s line gave it no turn');
      if (slots.gameLook(SCRATCH)) notRun('it was ended because a game was opened here');
      throw new Over('FAILED', 'it was cut off while it played');
    }
    const { ends, left, ...rest } = JSON.parse(fs.readFileSync(file, 'utf8'));
    memoryGb = rest.memoryGb;
    told = ends.flatMap((e) => lines(e.file)).filter((l) => l.startsWith('TOLD ')).map((l) => words.clean(l.slice(5)));
    end = together(ends.map((e) => (e.hour ? { verdict: 'NOT RUN', why: 'the hour was over before the scene had its minutes: a second run here builds quicker' } : e.late ? { verdict: 'FAILED', why: `it was not over after ${scene.minutes} minutes` } : judgeRunner(e.code, fs.readFileSync(e.file, 'utf8')))));
    if (end.verdict === 'PASSED' && scene.judge) end = judgePack(path.join(work, 'runs', scene.name), scene.judge);
    if (left) say(`${left} programs of this run were still there at its end, and were ended`);
  } catch (e) {
    end = e instanceof Over ? e : { verdict: playing ? 'FAILED' : 'NOT RUN', why: `the recipe itself failed: ${e.message}` };
  }
  end = { verdict: end.verdict, why: words.clean(end.why || end.message || '').replace(/\s+/g, ' ') };
  const touched = seen ? changed(seen, look(pack)) : [];
  if (touched.length) say(`NOTE ${touched.length} files of the test pack changed meanwhile, though this only reads it: ${touched.slice(0, 3).join(', ')}`);
  fs.mkdirSync(results, { recursive: true });
  try {
    stayed = gather([{ dir: texts, as: 'texts' }, ...(scene.keep || []).map((k) => ({ dir: k.startsWith('{work}') ? path.join(work, k.slice(6)) : path.join(ROOT, k), as: path.basename(k) }))], results, words);
  } catch (e) { stayed = [`the rest: ${words.clean(e.message)}`]; }
  fs.writeFileSync(path.join(results, 'result.txt'), JSON.stringify({ scene: scene.name, commit, ...end, told: told.length ? told : undefined, memory, memoryGb, java, shaderPack: shader ? shader.there : undefined, seconds: Math.round((Date.now() - began) / 1000), memoryOfThePcGb: Math.round(os.totalmem() / 2 ** 30), testPackChanged: touched.length, notHandedBack: stayed, sourceStamps: stamps, sha256OfOurJars: sums }, null, 1) + '\n');
  try { restore(); } catch (e) { say(`NOTE not everything could be taken away again (${e.message}): the next start tries once more`); }
  return end;
}

async function main(argv) {
  if (argv[0] === 'list' && argv.length === 1) {
    for (const s of readList()) console.log(`${s.name}  (${s.minutes} min${s.memory ? `, ${s.memory} MB` : ''}${s.castle ? ', needs the terms' : ''}${s.shaders ? ', needs the shader pack' : ''})\n    ${s.plays}\n    passed: ${s.passed}${s.not ? `\n    not for: ${s.not}` : ''}`);
    return 0;
  }
  if (argv[0] === 'restore' && argv.length === 1) {
    const busy = underWay();
    if (busy) { console.log(`left alone: the scene ${busy} is being played in this clone`); return CODE['NOT RUN']; }
    const r = restore();
    console.log(r ? `cleared what a run of ${r.scene} had left: ${r.ended} programs, ${r.laid} files and folders` : 'nothing was left');
    return 0;
  }
  let name = '', asked = null, end, words = cleaner({ folders: { home: os.homedir(), clone: ROOT } });
  const write = process.stdout.write.bind(process.stdout);
  const say = (text) => write(`${words.clean(text)}\n`);
  try {
    asked = parse(argv);
    name = asked.scene.name;
    const usual = path.join(tempRoot(ROOT), 'play-scene-results', name);
    if (!asked.results && !underWay()) fs.rmSync(usual, { recursive: true, force: true, maxRetries: 5, retryDelay: 200 }); // the last run's, ours alone
    asked.results = asked.results || usual;
    words = cleaner({ folders: { clone: ROOT, 'test pack': asked.pack, prism: asked.pack && path.resolve(asked.pack, '../..'), results: asked.results, home: os.homedir(), temp: os.tmpdir() }, names: [os.userInfo().username, os.hostname(), process.env.COMPUTERNAME] });
    process.stdout.write = (text, ...more) => write(words.clean(String(text)), ...more); // the line of tests names folders too
    end = await run(asked, { say, words });
  } catch (e) {
    end = { verdict: e instanceof Over ? e.verdict : 'NOT RUN', why: e instanceof Over ? e.message : `the recipe itself failed: ${e.message}` };
  }
  // a run that never began says so in the results too, for whoever looks only there
  if (asked && asked.results && (!fs.existsSync(asked.results) || !fs.readdirSync(asked.results).length)) {
    fs.mkdirSync(asked.results, { recursive: true });
    fs.writeFileSync(path.join(asked.results, 'result.txt'), JSON.stringify({ scene: name, verdict: end.verdict, why: words.clean(end.why) }, null, 1) + '\n');
  }
  say(`${end.verdict}${name ? ` ${name}` : ''}${end.why ? `: ${end.why}` : ''}`);
  return CODE[end.verdict];
}

module.exports = { parse, checkFree, commands, cleaner, files, shortened, gather, judgePack, judgeRunner, together, restore, underWay, writeNote, readNote, endNoted, look, changed, termsAccepted, readList, placeOf, Over, JAVA, ROOT, LIMIT_MB };

if (require.main === module) {
  (process.env[INNER] ? play(process.env[INNER]) : main(process.argv.slice(2)).then((code) => { process.exitCode = code; })).catch((e) => { console.error(e.message); process.exitCode = 1; });
}
