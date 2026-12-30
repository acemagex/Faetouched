// B-031 step 2: runs one size-field test variant end to end on the headless dedicated server
// (tools/headless-test.js) instead of the game client. The pack's content is never written: the variant goes into a
// temporary overlay that the headless tool copies over its scratch server (see README.md, "Headless runs"); the only
// writes inside the instance are the results, in the git-ignored minecraft/local/size-tests/.
//
//   node prototypes/biome-size/run-variant.js <variant> [--scale 0.03125] [--sbig 0.155] [--w 0.1] [--region-freq 0.0005]
//                                             [--centres 8000,12000;-13000,-28000] [--seed 7637826658531608882]
//                                             [--timeout 90] [--tag headless] [--dry-run]
//
//   <variant>       W0, W1, A or PB (build.js)
//   --scale, --sbig, --w, --region-freq   passed to build.js; --sbig and --w also go to tools/biome-patches.js
//   --centres       survey centres for /biome patches, "x,z" pairs separated by ";" (default: W0's two squares,
//                   8000,12000 (massive) and -13000,-28000 (medium), which every comparison uses; S depends only on
//                   the seed, so they stay the same squares in every variant)
//   --seed          the world seed (default 7637826658531608882, the baseline's)
//   --timeout       minutes before the headless run is stopped, whatever it is doing (default 90)
//   --tag           the results go to minecraft/local/size-tests/<variant>-<tag>/ (default headless; the folder
//                   must be new or empty)
//   --dry-run       builds the overlay and the commands file in a temp folder, prints everything it would do and
//                   starts nothing
//
// What it does:
//   1. build.js <variant> --out <overlay>/kubejs --check: the variant's files as <overlay>/kubejs/data/...
//   2. <overlay>/config-edits.json: TerraBlender's overworld_region_size = 6 (config/terrablender.toml in the
//      scratch copy) when the variant has enlarged regions (W1, A, PB; build.js says which)
//   3. a commands file: "biome size" at spawn, then for each centre "execute positioned X 320 Z run biome patches"
//      (the command reads the position of its source; it rounds the centre to the step, so -13000 becomes -13008)
//   4. tools/headless-test.js run --tier full --seed --overlay --commands --collect-dir --timeout, never with
//      --accept-eula: the tool starts only if the scratch server's eula.txt already says eula=true, and this script
//      never writes an acceptance
//   5. tools/biome-patches.js on each collected biome-patches-<x>_<z>.json with the 2026-11-19 baseline, into
//      <results>/patches-<x>_<z>/ (one folder per centre: the tool always writes biome-patches.json and .md), and a
//      short summary of each, plus the survey's candidate centres
// It refuses to start while a Minecraft client of this pack is running (headless-test.js checks; memory is tight),
// and refuses any variant with fields (A, PB, PC, T) while the pack holds the permanent size field (build.js
// --permanent), even for --dry-run: the scratch server gets the pack's kubejs/ too, so the targets would be wrapped twice.
// Any other argument is refused; --help prints this header.
'use strict';
const fs = require('fs');
const { tempDir } = require('../../tools/temp.js');
const os = require('os');
const path = require('path');
const { spawnSync } = require('child_process');
const { VARIANTS, REGION_SIZE_NEW, permanentPresent } = require('./build.js');

const root = path.resolve(__dirname, '..', '..');
const BUILD = path.join(__dirname, 'build.js');
const HEADLESS = path.join(root, 'tools', 'headless-test.js');
const PATCHES = path.join(root, 'tools', 'biome-patches.js');
const BASELINE = path.join(root, 'reference', 'research', 'biome-patches-baseline-2026-11-19.json');
const RESULTS = path.join(root, 'minecraft', 'local', 'size-tests');
const REGION_PATH = 'data/lithostitched/lithostitched/fast_noise_config/region/overworld.json';
const DEFAULT_SEED = '7637826658531608882';
const STEP = 16; // /biome patches' default step
// Console lines that mean a command went wrong (the vanilla failure texts and this script's own refusals).
// "An unexpected error occurred..." is what a dedicated server prints when a script throws inside a command;
// NeoForge's "threw an exception" only appears in a dev environment (the review, 2026-11-20).
const FAIL_ON = "An unexpected error occurred trying to execute that command|A player is required to run this command here|threw an exception|Unknown or incomplete command|Unknown command|Incorrect argument for command|No size field|Cannot read the size field|Too many samples";

function usage(msg) {
  console.error(`${msg}: see --help`);
  process.exit(1);
}

function parseCentres(text) {
  const out = [];
  for (const part of text.split(';')) {
    const m = /^\s*(-?\d{1,6})\s*,\s*(-?\d{1,6})\s*$/.exec(part);
    if (!m) throw new Error(`--centres wants "x,z" pairs separated by ";" (like 8000,12000;-13000,-28000), got "${part}"`);
    out.push({ x: Number(m[1]), z: Number(m[2]) });
  }
  if (!out.length) throw new Error('--centres is empty');
  return out;
}

function parseArgs(argv) {
  if (argv.includes('--help') || argv.includes('-h')) {
    const lines = fs.readFileSync(__filename, 'utf8').split('\n');
    const end = lines.findIndex((l) => !l.startsWith('//'));
    console.log(lines.slice(0, end).map((l) => l.replace(/^\/\/ ?/, '').replace(/\r$/, '')).join('\n'));
    process.exit(0);
  }
  const opt = { variant: null, build: [], scale: null, sbig: 0.155, w: 0.1, centres: null, seed: DEFAULT_SEED, timeout: 90, tag: 'headless', dryRun: false };
  const number = /^-?(\d+\.?\d*|\.\d+)(e-?\d+)?$/i;
  for (let i = 0; i < argv.length; i++) {
    const a = argv[i];
    if (a === '--scale' || a === '--sbig' || a === '--w') {
      const v = argv[++i];
      if (v === undefined || !number.test(v)) usage(`${a} needs a number`);
      opt.build.push(a, v);
      if (a !== '--scale') opt[a.slice(2)] = Number(v);
      else opt.scale = Number(v);
    } else if (a === '--region-freq') {
      const v = argv[++i];
      if (v === undefined || !/^0?\.\d+$/.test(v)) usage('--region-freq needs a decimal like 0.00025');
      opt.build.push(a, v);
      opt.regionFreq = v;
    } else if (a === '--centres') {
      const v = argv[++i];
      if (v === undefined) usage('--centres needs a value');
      try {
        opt.centres = parseCentres(v);
      } catch (e) {
        usage(e.message);
      }
    } else if (a === '--seed') {
      const v = argv[++i];
      if (v === undefined || !/^-?\d{1,19}$/.test(v)) usage('--seed needs an integer');
      opt.seed = v;
    } else if (a === '--timeout') {
      const v = argv[++i];
      if (v === undefined || !(Number(v) > 0)) usage('--timeout needs a number of minutes above 0');
      opt.timeout = Number(v);
    } else if (a === '--tag') {
      const v = argv[++i];
      if (v === undefined || !/^[A-Za-z0-9_.-]{1,40}$/.test(v)) usage('--tag needs a short name of letters, digits, _ . -');
      opt.tag = v;
    } else if (a === '--dry-run') opt.dryRun = true;
    else if (a.startsWith('-')) usage(`unknown argument ${a}`);
    else if (opt.variant) usage(`one variant only (got ${opt.variant} and ${a})`);
    else if (!VARIANTS[a]) usage(`unknown variant ${a} (${Object.keys(VARIANTS).join(', ')})`);
    else opt.variant = a;
  }
  if (!opt.variant) usage('a variant is needed (W0, W1, A, PB, PC or T)');
  if (!opt.centres) opt.centres = parseCentres('8000,12000;-13000,-28000'); // W0's two squares
  return opt;
}

// The commands file: /biome size at spawn, then one /biome patches per centre. The waitFor of a patch survey is loose
// on the coordinates because the command rounds the centre to its step; commands run one at a time, so the next
// "[biomepatches] ... around x, z in" line is its own.
function makeCommands(centres, timeoutMin = { size: 20, patches: 25 }) { // patches: PB took 470 s in the client
  const list = [{ cmd: 'biome size', waitFor: '\\[biomesize\\] \\d+ samples of S', failOn: FAIL_ON, timeoutMin: timeoutMin.size }];
  for (const c of centres) {
    list.push({ cmd: `execute positioned ${c.x} 320 ${c.z} run biome patches`, waitFor: '\\[biomepatches\\] \\d+ samples around -?\\d+, -?\\d+ in', failOn: FAIL_ON, timeoutMin: timeoutMin.patches });
  }
  return list;
}

function walk(dir, base = dir, out = []) {
  for (const e of fs.readdirSync(dir, { withFileTypes: true })) {
    const full = path.join(dir, e.name);
    if (e.isDirectory()) walk(full, base, out);
    else out.push(path.relative(base, full).split(path.sep).join('/'));
  }
  return out;
}

function run(file, args, label) {
  const r = spawnSync(process.execPath, [file, ...args], { encoding: 'utf8', maxBuffer: 1 << 28 });
  if (r.status !== 0) throw new Error(`${label} failed (exit ${r.status}):\n${(r.stdout || '') + (r.stderr || '')}`.trim());
  return r.stdout;
}

// Writes <tmp>/overlay (kubejs/data/..., config-edits.json) and <tmp>/commands.json; returns what is in them.
function prepare(opt) {
  const tmp = tempDir(`faetouched-size-${opt.variant}-`);
  const overlay = path.join(tmp, 'overlay');
  fs.mkdirSync(overlay);
  const built = run(BUILD, [opt.variant, ...opt.build, '--out', path.join(overlay, 'kubejs'), '--check'], 'build.js');
  const v = VARIANTS[opt.variant];
  const edits = v.region ? [{ file: 'config/terrablender.toml', key: 'overworld_region_size', value: REGION_SIZE_NEW }] : [];
  if (edits.length) fs.writeFileSync(path.join(overlay, 'config-edits.json'), JSON.stringify(edits, null, 2) + '\n');
  const commands = makeCommands(opt.centres);
  const commandsFile = path.join(tmp, 'commands.json');
  fs.writeFileSync(commandsFile, JSON.stringify(commands, null, 2) + '\n');
  const files = walk(overlay);
  let regionFreq = null;
  const regionFile = path.join(overlay, 'kubejs', REGION_PATH);
  if (fs.existsSync(regionFile)) regionFreq = (/"frequency"\s*:\s*([-0-9.eE]+)/.exec(fs.readFileSync(regionFile, 'utf8')) || [])[1] || '?';
  return { tmp, overlay, commandsFile, commands, edits, files, regionFreq, built };
}

function headlessArgs(opt, prep, collect) {
  const args = ['run'];
  const eula = path.join(os.homedir(), 'faetouched-headless', 'server', 'eula.txt');
  // No --accept-eula: the tool starts when eula.txt already says true, and this script never writes an acceptance.
  if (!(fs.existsSync(eula) && /^eula=true/m.test(fs.readFileSync(eula, 'utf8')))) throw new Error(`${eula} does not say eula=true: accepting the Minecraft EULA is the author's to do, not this script's`);
  args.push('--tier', 'full', '--seed', opt.seed, '--overlay', prep.overlay, '--commands', prep.commandsFile, '--collect-dir', collect, '--timeout', String(opt.timeout));
  return args;
}

function describe(opt, prep, collect, hargs) {
  console.log(`variant ${opt.variant}${opt.build.length ? ` (${opt.build.join(' ')})` : ''}, seed ${opt.seed}, ${opt.centres.length} survey centre(s), timeout ${opt.timeout} min`);
  console.log(`temp folder: ${prep.tmp}`);
  console.log(`build.js: ${prep.built.trim().split('\n').join(' / ')}`);
  console.log(`overlay: ${prep.files.length} files`);
  for (const f of prep.files) console.log(`  ${f}`);
  console.log(`region override frequency: ${prep.regionFreq === null ? 'none (this variant keeps Lithostitched\'s own)' : prep.regionFreq}`);
  console.log(`config edits: ${prep.edits.length ? JSON.stringify(prep.edits) : 'none'}`);
  console.log(`commands (${prep.commandsFile}):`);
  for (const c of prep.commands) console.log(`  ${c.cmd}   waitFor /${c.waitFor}/ timeout ${c.timeoutMin} min`);
  console.log(`results folder: ${collect}`);
  console.log(`headless run: node ${path.relative(root, HEADLESS)} ${hargs.join(' ')}`);
}

function summarise(collect, opt) {
  const files = fs.existsSync(collect) ? fs.readdirSync(collect).filter((f) => /^biome-patches-.*\.json$/.test(f) && f !== 'biome-patches.json').sort() : [];
  if (!files.length) {
    console.log('\nno biome-patches-<x>_<z>.json was collected: nothing to analyse');
  }
  for (const f of files) {
    const tag = f.replace(/^biome-patches-/, '').replace(/\.json$/, '');
    const out = path.join(collect, `patches-${tag}`);
    console.log(`\n== survey ${tag} ==`);
    const r = spawnSync(process.execPath, [PATCHES, path.join(collect, f), '--baseline', BASELINE, '--out', out, '--sbig', String(opt.sbig), '--w', String(opt.w)], { encoding: 'utf8', maxBuffer: 1 << 28 });
    process.stdout.write(r.stdout || '');
    if (r.status !== 0) console.log(`biome-patches.js failed (exit ${r.status}): ${(r.stderr || '').trim()}`);
  }
  const sizeFile = path.join(collect, 'biome-size.json');
  if (fs.existsSync(sizeFile)) {
    const s = JSON.parse(fs.readFileSync(sizeFile, 'utf8'));
    const pick = (l) => (l && l[0] ? `${l[0].x} ${l[0].z} (${Math.round(100 * l[0].massiveShare)}% massive)` : 'none');
    console.log(`\n== size field survey ==\nmean ${s.stats.mean}, sd ${s.stats.sd}, massive zone ${Math.round(1000 * s.stats.massiveZoneShare) / 10}% of samples; best massive centre ${pick(s.candidates.massive)}, best medium centre ${pick(s.candidates.medium)} (use as --centres "x,z;x,z")`);
  } else console.log('\nno biome-size.json was collected');
}

// The headless tool copies the pack's kubejs/ (with the permanent size field, once written) under the overlay, so a
// variant with fields would wrap the same router targets a second time. build.js --out writes to a folder and does
// not refuse, so this script does, dry runs included; W0 and W1 (no fields) still run.
function refuseOverPermanent(variant, permFiles) {
  if (VARIANTS[variant].fields.length && permFiles.length) {
    throw new Error(`the permanent size field is in the pack (${permFiles.length} files under minecraft/kubejs/data, e.g. ${permFiles[0]}), and ${variant} wraps ${VARIANTS[variant].fields.join(', ')} again: ` +
      'two wraps of one target on the headless server too. Only W0 and W1 run beside it; take the permanent copy out first (build.js --permanent --remove) to test a variant with fields.');
  }
}

function main() {
  const opt = parseArgs(process.argv.slice(2));
  const collect = path.join(RESULTS, `${opt.variant}-${opt.tag}`);
  if (!opt.dryRun && fs.existsSync(collect) && fs.readdirSync(collect).length) throw new Error(`${path.relative(root, collect)} is not empty: pick another --tag`);
  if (!fs.existsSync(BASELINE)) throw new Error(`the baseline ${path.relative(root, BASELINE)} is missing`);
  refuseOverPermanent(opt.variant, permanentPresent().files);
  const prep = prepare(opt);
  const hargs = headlessArgs(opt, prep, collect);
  describe(opt, prep, collect, hargs);
  if (opt.dryRun) {
    console.log('\ndry run: nothing was started');
    return 0;
  }
  console.log('\nstarting the headless server (this takes a while: the survey commands run one after another)');
  const r = spawnSync(process.execPath, [HEADLESS, ...hargs], { stdio: 'inherit' });
  console.log(`\nheadless-test.js exit code ${r.status} (0: all its checks passed, 1: some check failed, 2: the run could not be made)`);
  if (r.status === 2 || r.status === null) return 2;
  summarise(collect, opt);
  return r.status;
}

if (require.main === module) {
  try {
    process.exitCode = main();
  } catch (e) {
    console.error(e.message);
    process.exit(2);
  }
}
module.exports = { parseArgs, parseCentres, makeCommands, summarise, refuseOverPermanent };
