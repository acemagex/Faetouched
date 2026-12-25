#!/usr/bin/env node
// suite-rows: every server row of one suite mod, on a bare server, with one command. Where the mod has rows for after a
// restart (testing/world-again.json), the same server starts again on the same world for them.
//
//   node tools/suite-rows.js <mod> [--with <mod>]... [--list <file in testing/>] [--wait <minutes>] [--accept-eula] [--dry-run]
//
//   --with <mod>    another mod beside it, by its ID: one of the suite's with what it requires, or one of the pack's own,
//                   whose jar is then taken from the main folder's mods. Give it once per mod.
//   --list <file>   other rows of the mod instead, such as its times; no restart
//   --wait          how long to wait for a slot and for the game to be closed (tools/headless-test.js)
//   --accept-eula   passed on: only for somebody who has accepted Minecraft's licence for this machine
//   --dry-run       says what it would run, and builds and starts nothing
//
// It takes the jars `node tools/suite.js build` made if they are of suite/ as it is now, and has them built if not.
// The JVM properties come from the mod's world-faults.json: a planted fault runs the same rows (suite.js world-faults).
// A mod that is not the suite's may fail two of the server's own checks (TOLERATED); the rows still judge the run.
// Exit: 0 every row passed, 1 one failed, 75 no slot in time, 2 no result. Test: node tools/test-suite-rows.js

const fs = require('fs');
const path = require('path');
const { spawnSync } = require('child_process');

const ROOT = path.resolve(__dirname, '..');
const USAGE = 'usage: node tools/suite-rows.js <mod> [--with <mod>]... [--list <file in testing/>] [--wait <minutes>] [--accept-eula] [--dry-run]';
const GAVE_UP = 75; // headless-test.js: no slot in time
// What a mod from outside the suite fails for reasons of its own: C2ME's client mixins ask for client classes, and it
// lists the mods nested in its jar.
const TOLERATED = ['No client code is touched', 'Only the given mods are loaded'];

function parseArgs(argv) {
  const [mod, ...rest] = argv;
  if (!mod || mod.startsWith('-')) throw new Error(USAGE);
  const opts = { mod, with: [], list: null, wait: null, acceptEula: false, dryRun: false };
  while (rest.length) {
    const a = rest.shift();
    const value = () => {
      if (!rest.length || rest[0].startsWith('--')) throw new Error(`${a} needs a value\n${USAGE}`);
      return rest.shift();
    };
    if (a === '--with') opts.with.push(value());
    else if (a === '--list') opts.list = value();
    else if (a === '--wait') {
      opts.wait = Number(value());
      if (!(opts.wait > 0)) throw new Error('--wait takes minutes');
    } else if (a === '--accept-eula') opts.acceptEula = true;
    else if (a === '--dry-run') opts.dryRun = true;
    else throw new Error(`unknown option ${a}\n${USAGE}`);
  }
  if (opts.list !== null && !/^[\w-]+\.json$/.test(opts.list)) throw new Error('--list takes the name of a file in the mod\'s testing/ folder');
  return opts;
}

/** The file name the pack's mod list gives a mod that is switched on. */
function packJar(modlist, id) {
  const rows = modlist.split(/\r?\n/).map((l) => (l.match(/"([^"]*)"/g) || []).map((x) => x.slice(1, -1)));
  const row = rows.find((f) => (f[1] || '').split(/[;, ]+/).includes(id) && f[3] === 'True');
  if (!row) throw new Error(`${id} is neither a suite mod nor a mod that is switched on in reference/modlist.csv`);
  return row[row.length - 1];
}

/** Which suite mods run, in the suite's order, and which jars of the pack beside them. */
function chooseMods(opts, { SUITE_MODS, withRequirements }) {
  const own = (id) => SUITE_MODS.find((m) => m.id === id);
  if (!own(opts.mod)) throw new Error(`${opts.mod} is no suite mod`);
  const need = new Set([opts.mod, ...opts.with].filter(own).flatMap((id) => withRequirements(own(id), SUITE_MODS)).map((m) => m.id));
  return { suite: SUITE_MODS.filter((m) => need.has(m.id)), pack: opts.with.filter((id) => !own(id)) };
}

/** The rows to run: the lists, and the JVM properties that register them. */
function rowsOf(opts, suiteDir) {
  const dir = path.join(suiteDir, opts.mod, 'testing');
  const at = (name) => path.join(dir, name);
  const list = at(opts.list || 'world.json');
  if (!fs.existsSync(list)) throw new Error(`${opts.mod} has no testing/${path.basename(list)}`);
  const faults = fs.existsSync(at('world-faults.json')) ? JSON.parse(fs.readFileSync(at('world-faults.json'), 'utf8')) : {};
  return { list, again: !opts.list && fs.existsSync(at('world-again.json')) ? at('world-again.json') : null, jvmProps: faults.jvmProps || [] };
}

/** What the server's own words say: { exit, lines }. */
function judge({ status, stdout }, { outside, again }) {
  if (status === GAVE_UP) return { exit: GAVE_UP, lines: ['no slot in time: no row ran'] };
  const ran = /^console commands: (.+)$/m.exec(stdout);
  if (!ran) return { exit: 2, lines: [`no result: the server's run ended with exit code ${status} and did not say how its rows went`] };
  const lines = [`rows: ${ran[1]}`];
  const failed = [...stdout.matchAll(/^FAIL +([^:\n]+): (.*)$/gm)].map((m) => ({ name: m[1], why: m[2] }));
  const second = /^(PASS|FAIL) +The second start: (.*)$/m.exec(stdout);
  if (again) lines.push(`after the restart: ${second ? second[2] : 'nothing was said'}`);
  const tolerated = failed.filter((f) => outside && TOLERATED.includes(f.name));
  const bad = failed.filter((f) => !tolerated.includes(f));
  for (const f of tolerated) lines.push(`passed over, since a mod from outside the suite runs beside it: ${f.name}: ${f.why}`);
  for (const f of bad) lines.push(`FAILS ${f.name}: ${f.why}`);
  const all = /^all \d+ finished$/.test(ran[1]) && (!again || (second && second[1] === 'PASS'));
  // A failure this tool can't name is one all the same.
  if (all && !bad.length && status !== 0 && !tolerated.length) lines.push(`FAILS exit code ${status}, for no reason given above`);
  return { exit: all && !bad.length && (status === 0 || tolerated.length) ? 0 : 1, lines };
}

/** headless-test.js's arguments: the suite's own (suite.js serverArgs), then what these rows need. */
function serverCommand(opts, base, beside, rows) {
  const args = [...base];
  for (const f of beside) args.push('--extra-mod', f);
  args.push('--commands', rows.list);
  if (rows.again) args.push('--then', rows.again);
  for (const p of rows.jvmProps) args.push('--jvm-prop', p);
  if (opts.acceptEula) args.push('--accept-eula');
  return args;
}

/** What the rows themselves said on the server's console: a time, or what a row saw. */
const rowWords = (log) => log.split(/\r?\n/).map((l) => /\[[a-z0-9_]+-test\] .*/.exec(l)).filter(Boolean).map((m) => m[0]);

function builtJars(suite, mods) {
  try {
    return suite.asBuilt(undefined, undefined, mods).jars;
  } catch (e) {
    console.log(`suite-rows: ${e.message.split(':')[0]}: building first`);
  }
  const r = spawnSync(process.execPath, [path.join(__dirname, 'suite.js'), 'build'], { cwd: ROOT, stdio: 'inherit' });
  if (r.status !== 0) throw Object.assign(new Error('the build failed, so no row ran'), { exit: r.status === GAVE_UP ? GAVE_UP : 2 });
  return suite.asBuilt(undefined, undefined, mods).jars;
}

function main() {
  const opts = parseArgs(process.argv.slice(2));
  const suite = require('./suite.js');
  const { mainFolder } = require('./game-guard.js');
  const rows = rowsOf(opts, path.join(ROOT, 'suite'));
  const mods = chooseMods(opts, suite);
  const folder = path.join(mainFolder(), 'minecraft', 'mods');
  const modlist = mods.pack.length ? fs.readFileSync(path.join(mainFolder(), 'reference', 'modlist.csv'), 'utf8') : '';
  const beside = mods.pack.map((id) => path.join(folder, packJar(modlist, id)));
  const told = `${opts.mod}'s rows in ${path.basename(rows.list)}${rows.again ? `, then after a restart those in ${path.basename(rows.again)}` : ''}, on a bare server with ${[...mods.suite.map((m) => m.id), ...mods.pack].join(', ')}`;
  if (opts.dryRun) return console.log(`suite-rows: would run ${told}${rows.jvmProps.length ? ` (${rows.jvmProps.join(', ')})` : ''}`);
  for (const f of beside) if (!fs.existsSync(f)) throw new Error(`${f} is missing`);
  const jars = builtJars(suite, mods.suite);
  const args = serverCommand(opts, suite.serverArgs({ bare: true, wait: opts.wait }, mainFolder(), jars), beside, rows);
  console.log(`suite-rows: ${told}`);
  const r = spawnSync(process.execPath, args, { cwd: ROOT, encoding: 'utf8', maxBuffer: 1 << 28, stdio: ['ignore', 'pipe', 'inherit'] });
  process.stdout.write(r.stdout || '');
  for (const m of (r.stdout || '').matchAll(/^(?:second start's )?console output: (.+)$/gm)) {
    if (fs.existsSync(m[1].trim())) for (const l of rowWords(fs.readFileSync(m[1].trim(), 'utf8'))) console.log(l);
  }
  const verdict = judge({ status: r.status, stdout: r.stdout || '' }, { outside: beside.length > 0, again: rows.again !== null });
  for (const l of verdict.lines) console.log(`suite-rows: ${l}`);
  console.log(`suite-rows: ${verdict.exit === 0 ? 'every row passed' : verdict.exit === 1 ? 'NOT every row passed' : 'NO RESULT'}`);
  process.exitCode = verdict.exit;
}

if (require.main === module) {
  try {
    main();
  } catch (e) {
    console.error(`suite-rows: ${e.message}`);
    process.exit(e.exit || 2);
  }
}

module.exports = { parseArgs, packJar, chooseMods, rowsOf, serverCommand, rowWords, judge, TOLERATED };
