// The controlled A/B for Unium (B-109): the same /biome bench run (minecraft/kubejs/server_scripts/zz_unibench.js) on
// the headless server (tools/headless-test.js, full tier, one seed, a fresh world each run, so every run generates
// exactly the same square), in these setups (the VARIANTS table below):
//   off       Unium left out (--drop-mod unium); Chunky at its own 50 chunks in flight
//   on        Unium as the pack ships it (chunkyInFlight 200)
//   nochunky  Unium on, but chunkyInFlight 0 (Chunky's own 50): separates Unium's worldgen work from its Chunky boost
//   on-stats  on, with Unium's counters logged; on-stats-nomemo the same with its climate memo off. For reading what
//             Unium does (unium.log in the run's results), not for timing
//   unium-order-on, unium-order-off   the pack as installed (Unium in, nothing left out, the installed Faetouched Fixes),
//             with the parameter-order fix on and off by its own Java property: the fix timed in the author's pack
//   sr-off    Unium out, Streams Reflowing with no streams or lakes: the ceiling for any optimization of it
//             (different terrain: compare speed only)
//   sr-low    Unium out, Streams Reflowing's cheaper settings (adaptiveGridRead=false, terrainAccuracyLevel=LOW)
//   lean-*    the pack as installed, but with the Faetouched Fixes jar built in this checkout: its litho_lean_lookup
//             on, off or in verify mode
//   fastnoise-biome-off, fastnoise-biome-on   the pack as installed, with and without Fast Noise writing out biomes
//             itself (mixin.perf.biome; issue 381)
//   b111-*    the chunk generation speed additions of B-111 (Faetouched Fixes): Unium and the installed Faetouched
//             Fixes jar out, the jar built in this checkout's fixes/build/libs in, each addition switched on, off
//             or to verify mode by its own Java property (the b111() table below)
//   dh-out, dh-plain, dh-kept   without Distant Horizons, beside it with Unium's repairs only, and beside it with the
//             shortcuts Faetouched Fixes' unium_beside_dh keeps (this checkout's jar): is the land the same?
//   b231-*    C2ME's OpenCL add-on with Faetouched Fixes' c2me_opencl_lithostitched (B-231): b231-off and b231-on
//             time it, the -verify ones compare the card's terrain with the processor's (the b231() table below);
//             all need --java <a Java 25 java.exe>
//
//   node prototypes/unium-bench/run.js [--rounds 2] [--variants off,on,nochunky] [--radius 384] [--profile]
//                                      [--keep-region] [--mode companion|lead] [--seed 7637826658531608882]
//                                      [--out <dir>] [--mods <dir>]
//
// --keep-region: also copies the centre region file of slot 0 out of the scratch world after each run, for an
// offline block and biome comparison between runs.
//
// --mode: next to C2ME, Unium 1.1 runs as C2ME's companion in single player (its log: "client with C2ME: C2ME keeps
// the chunk scheduling of the integrated server, Unium runs as its companion") but takes over chunk scheduling on a
// dedicated server, where these runs happen. companion (the default) passes -Dunium.leadOnServer=false so the
// server measures what single player gets; lead lets it take over (what a dedicated server would get).
//
// Runs are interleaved (off, on, nochunky, off, on, nochunky, ...) so drift on the machine (heat, other programs)
// spreads over all setups. With --profile, round 1 of each setup also runs `/biome bench profile` after the timed run
// (in slot 1, other land; the timed numbers come from slot 0 only), and the spark profile is collected too.
// Results: <out>/<variant>-<round>/ (default minecraft/local/unium-bench/ in the main folder, git-ignored), then
// compare.js prints the table. Nothing in the pack is written. It refuses while a client of the pack runs
// (headless-test.js checks), and never accepts the EULA (the scratch server already holds the author's acceptance).

const fs = require('fs');
const path = require('path');
const os = require('os');
const { spawn, spawnSync } = require('child_process');

const here = __dirname;
const pack = path.resolve(here, '..', '..');
const HEADLESS = path.join(pack, 'tools', 'headless-test.js');
const COMPARE = path.join(here, 'compare.js');

// The main folder holds the jars and the git-ignored local/ folder; a task folder (.tasks/B-NNN) has neither.
function mainFolder() {
  const m = pack.replace(/\\/g, '/').match(/^(.*)\/\.tasks\/[^/]+$/);
  return m ? m[1] : pack;
}

// The setups. dropMods: jars left out; overlay: a folder here copied over the scratch server (config-edits.json for
// .toml keys); properties: keys set in a .properties config, in a copy of the pack's file (an overlay built per run,
// since headless-test.js's config edits know .toml only). One of overlay and properties per setup.
// The sr-* setups measure Streams Reflowing with Unium out: sr-off is the most any Streams Reflowing optimization
// could save (no streams or lakes at all, so different terrain: compare speed only), sr-low its own cheaper settings.
const SR_FILE = 'config/reflowing.properties';
// B-111's additions, by their fix id in Faetouched Fixes: each has an off switch (-Dfaetouched.fixes.<id>=false) and
// a verify mode (-Dfaetouched.fixes.<id>.verify=true: the old answer is computed too and compared). A b111 setup
// names every switch, so it never depends on a default. fixesJar: the jar built in this checkout (node
// tools/fixes.js build) goes in with --extra-mod; jvmProps: -D switches for the server's Java.
// Only fixes in the jar's list (Fixes.ALL) belong here: a switch for a parked one does nothing, so a setup naming it
// would measure the wrong thing. A1's litho_cellular_cells and A3 (surface_stored_biomes) are parked, and A1's
// litho_density_memo is part of litho_lean_lookup (the lean-* setups); the setups that measured A1 on 2026-12-13 are in git history (577e6b7b).
const ORDER = 'litho_parameter_order';
const B111_FIXES = [ORDER];
function b111(on, verify = []) {
  for (const id of [...on, ...verify]) if (!B111_FIXES.includes(id)) throw new Error(`unknown B-111 fix ${id}`);
  const jvmProps = [];
  for (const id of B111_FIXES) jvmProps.push(`faetouched.fixes.${id}=${on.includes(id)}`, `faetouched.fixes.${id}.verify=${verify.includes(id)}`);
  return { dropMods: ['unium', 'faetouched_fixes'], fixesJar: true, jvmProps };
}
// B-231: C2ME's OpenCL add-on with Faetouched Fixes' c2me_opencl_lithostitched (translators for Lithostitched's
// shift and cellular functions). Base as b111 (Unium and the installed fixes jar out, the built jar in), on Java 25
// (the add-on's classes need it: --java <Java 25>, required for these setups), with Chunky's chunks in flight
// pinned at 192 on both sides (the add-on sets chunky.maxWorkingCount to 192 itself below a 10 GB heap, Chunky's own
// default is 50: left free, the two sides would differ in that too). On: the add-on's jar (the main folder's
// .jar.disabled, copied under a .jar name) and C2ME's openclAccel.allowIncompatibilityFallback, without which the
// Twilight Forest, whose own terrain functions the card cannot run, stops the server. b231-verify compares the
// card's terrain with the processor's for every chunk: slow, never timed.
const OPENCL_FIX = 'c2me_opencl_lithostitched';
const NO_LIQUID_REGIONS = '{\n  "liquidRegions": {}\n}\n';
// A new file for the run (not in the pack): RU's density function regions_unexplored:special_cave_cells as 0.
const NO_CAVE_CELLS = { file: 'kubejs/data/regions_unexplored/worldgen/density_function/special_cave_cells.json', text: '{\n  "type": "minecraft:constant",\n  "argument": 0.0\n}\n', isNew: true };
const ADDON_JAR = 'c2me-neoforge-opts-accel-opencl-mc1.21.1-0.4.0-alpha.0.124.jar';
function b231(on, verify = false) {
  const jvmProps = [`faetouched.fixes.${ORDER}=true`, `faetouched.fixes.${ORDER}.verify=false`, 'chunky.maxWorkingCount=192',
    `faetouched.fixes.${OPENCL_FIX}=true`, `faetouched.fixes.${OPENCL_FIX}.verify=${verify}`];
  const def = { dropMods: ['unium', 'faetouched_fixes'], fixesJar: true, jvmProps, needsJava: true, keepLogs: true };
  if (on) {
    def.addonJar = true;
    def.tomlAppend = [{ file: 'config/c2me.toml', text: '[openclAccel]\n\tallowIncompatibilityFallback = true\n' }];
  }
  return def;
}
const FASTNOISE_FILE = 'config/zfastnoise.mixin.properties';
// The author's pack (Unium in) with this checkout's Faetouched Fixes; the setups differ in the one switch.
function lean(on, verify = false) {
  const id = 'faetouched.fixes.litho_lean_lookup';
  return { dropMods: ['faetouched_fixes'], fixesJar: true, keepLogs: true, jvmProps: [`${id}=${on}`, `${id}.verify=${verify}`] };
}
// Beside Distant Horizons (its land making off, as LandMaking wants it): the same land must come out of dh-out
// (without it), dh-plain (with it, Unium's repairs only) and dh-kept (with unium_beside_dh), all with this checkout's jar.
const DH_FILE = { file: 'config/DistantHorizons.toml', text: ['_version = 6', '', '[common]', '\t[common.multiThreading]',
  '\t\tnumberOfThreads = 2', '\t[common.worldGenerator]', '\t\tgeneratorPlan = "DISABLED"', '\t[common.logging]', '',
  '[client]', '\t[client.advanced]', '\t\t[client.advanced.autoUpdater]', '\t\t\tenableAutoUpdater = false', ''].join('\n') };
function besideDh(kept) {
  return { dropMods: ['faetouched_fixes'], fixesJar: true, keepLogs: true, files: [DH_FILE], jvmProps: [`faetouched.fixes.unium_beside_dh=${kept}`] };
}
const VARIANTS = {
  'dh-out': { dropMods: ['faetouched_fixes', 'distanthorizons'], fixesJar: true, keepLogs: true },
  'dh-plain': besideDh(false),
  'dh-kept': besideDh(true),
  'b231-off': b231(false),
  'b231-on': b231(true),
  'b231-verify': b231(true, true),
  // The verify mode's control: the add-on with no graphics card allowed, so every world falls back to the processor
  // and verify mode compares the processor with itself. It is not zero in this pack: 43 of 2,834 chunks (its ten logged
  // ones water against lava or stone), with Better Caves' liquid regions on or off (2026-12-17, cause unknown).
  'b231-verify-cpu': {
    ...b231(true, true),
    tomlAppend: [{ file: 'config/c2me.toml', text: '[openclAccel]\n\tallowIncompatibilityFallback = true\n\tallowGPUDevices = false\n' }],
  },
  // Better Caves' liquid regions off (its liquidregions.json with no dimension: plain aquifers, its README): they
  // change the processor's aquifers through a mixin the card's aquifer code does not have. The mod itself stays: the
  // pack's KubeJS data overrides one of its carvers, and the pack does not load without it. Regions Unexplored
  // cannot be dropped either (the pack's data names its biomes): the -bare setups below replace its cells instead.
  'b231-verify-nolr': { ...b231(true, true), files: [{ file: 'config/bettercaves/neoforge-1_21_1/liquidregions.json', text: NO_LIQUID_REGIONS }] },
  // Liquid regions off and no node of the fix in the terrain: Regions Unexplored's special_cave_cells (the pack's only
  // shift and cellular function) replaced by a constant through a KubeJS data file for the run (the pack does not
  // load without Regions Unexplored: its data names RU's biomes). What the card still gets wrong is the add-on's own.
  'b231-verify-bare': {
    ...b231(true, true),
    files: [{ file: 'config/bettercaves/neoforge-1_21_1/liquidregions.json', text: NO_LIQUID_REGIONS }, NO_CAVE_CELLS],
  },
  'b231-verify-cpu-bare': {
    ...b231(true, true),
    files: [{ file: 'config/bettercaves/neoforge-1_21_1/liquidregions.json', text: NO_LIQUID_REGIONS }, NO_CAVE_CELLS],
    tomlAppend: [{ file: 'config/c2me.toml', text: '[openclAccel]\n\tallowIncompatibilityFallback = true\n\tallowGPUDevices = false\n' }],
  },
  'b231-verify-cpu-nolr': {
    ...b231(true, true),
    files: [{ file: 'config/bettercaves/neoforge-1_21_1/liquidregions.json', text: NO_LIQUID_REGIONS }],
    tomlAppend: [{ file: 'config/c2me.toml', text: '[openclAccel]\n\tallowIncompatibilityFallback = true\n\tallowGPUDevices = false\n' }],
  },
  'b111-off': b111([]),
  'b111-order': b111([ORDER]),
  'b111-orderv': b111([ORDER], [ORDER]),
  // The same with the heap pinned (-Xms equal to -Xmx, 8 GB): what G1's resizing and concurrent marking cost (the
  // author's call, 2026-12-12: "Queue the test for pinning the heap size"; B-109's analyst, fix 5).
  'b111-order-heap': { ...b111([ORDER]), minMemory: 8 },
  off: { dropMods: ['unium'] },
  on: {},
  // Unium's own counters in the server log (unium.stats, Unium 2.0.1), and the control with its climate memo off.
  'on-stats': { jvmProps: ['unium.stats=true'] },
  'on-stats-nomemo': { jvmProps: ['unium.stats=true', 'unium.climateMemo=false'] },
  // The parameter-order fix in the pack as installed: Unium in, nothing left out, the Faetouched Fixes jar of the mods
  // folder. They differ in this one switch. Unium's counters stay off: these are timed.
  'unium-order-on': { keepLogs: true, jvmProps: [`faetouched.fixes.${ORDER}=true`] },
  'unium-order-off': { keepLogs: true, jvmProps: [`faetouched.fixes.${ORDER}=false`] },
  nochunky: { overlay: 'overlay-nochunky' },
  'lean-on': lean(true),
  'lean-off': lean(false),
  'lean-verify': lean(true, true),
  'fastnoise-biome-on': { properties: [{ file: FASTNOISE_FILE, set: { 'mixin.perf.biome': 'true' } }] },
  'fastnoise-biome-off': { properties: [{ file: FASTNOISE_FILE, set: { 'mixin.perf.biome': 'false' } }] },
  'sr-off': { dropMods: ['unium'], properties: [{ file: SR_FILE, set: { generateStreams: 'false', generateLakes: 'false' } }] },
  'sr-low': { dropMods: ['unium'], properties: [{ file: SR_FILE, set: { adaptiveGridRead: 'false', terrainAccuracyLevel: 'LOW' } }] },
};

// Builds <work>/overlay-<variant>/ holding each named .properties file of the pack with its keys set. A key must be
// in the file exactly once, as `key=value` at the start of a line.
function propertiesOverlay(work, variant, edits) {
  const dir = path.join(work, `overlay-${variant}`);
  for (const e of edits) {
    // The committed file, as headless-test.js pins it for every other setup: an uncommitted edit to the config must
    // not reach these setups alone (the overlay replaces the whole file after the pinning).
    const shown = spawnSync('git', ['-C', pack, 'show', `HEAD:minecraft/${e.file}`], { encoding: 'utf8', maxBuffer: 1 << 26 });
    if (shown.status !== 0) throw new Error(`git show HEAD:minecraft/${e.file} failed: ${shown.stderr}`);
    const nl = String.fromCharCode(10);
    const lines = shown.stdout.split(nl);
    for (const [key, value] of Object.entries(e.set)) {
      const hits = lines.map((l, i) => (l.startsWith(`${key}=`) ? i : -1)).filter((i) => i >= 0);
      if (hits.length !== 1) throw new Error(`${e.file}: expected exactly one "${key}=" line, found ${hits.length}`);
      const cr = lines[hits[0]].endsWith(String.fromCharCode(13)) ? String.fromCharCode(13) : '';
      lines[hits[0]] = `${key}=${value}${cr}`;
    }
    const target = path.join(dir, e.file);
    fs.mkdirSync(path.dirname(target), { recursive: true });
    fs.writeFileSync(target, lines.join(nl));
  }
  return dir;
}

// B-231: <work>/overlay-<variant>/ holding each named .toml file of the pack (committed, as above) with a table
// appended: for keys the pack's file does not have yet (headless-test.js's config edits change existing keys only);
// and each of `files` written whole (a file the pack has in git, replaced for the run). One folder, one --overlay.
function tomlAppendOverlay(work, variant, appends, files = []) {
  const dir = path.join(work, `overlay-${variant}`);
  for (const f of files) {
    const known = spawnSync('git', ['-C', pack, 'ls-files', '--error-unmatch', `minecraft/${f.file}`], { encoding: 'utf8' });
    if (!f.isNew && known.status !== 0) throw new Error(`minecraft/${f.file} is not a file of the pack in git: refusing to write one the pack lacks`);
    if (f.isNew && known.status === 0) throw new Error(`minecraft/${f.file} is a file of the pack: it is not new`);
    const target = path.join(dir, f.file);
    fs.mkdirSync(path.dirname(target), { recursive: true });
    fs.writeFileSync(target, f.text);
  }
  for (const a of appends) {
    const shown = spawnSync('git', ['-C', pack, 'show', `HEAD:minecraft/${a.file}`], { encoding: 'utf8', maxBuffer: 1 << 26 });
    if (shown.status !== 0) throw new Error(`git show HEAD:minecraft/${a.file} failed: ${shown.stderr}`);
    const nl = String.fromCharCode(10);
    const table = a.text.split(nl)[0];
    if (shown.stdout.split(nl).some((l) => l.trim() === table)) throw new Error(`${a.file} already has ${table}: edit its keys instead`);
    const target = path.join(dir, a.file);
    fs.mkdirSync(path.dirname(target), { recursive: true });
    fs.writeFileSync(target, shown.stdout + nl + a.text);
  }
  return dir;
}

// B-231: the OpenCL add-on's jar, which this pack keeps disabled (.jar.disabled), copied under a .jar name into the
// series' work folder, once.
function addonJarCopy(work, mods) {
  const target = path.join(work, ADDON_JAR);
  if (!fs.existsSync(target)) {
    const source = path.join(mods, ADDON_JAR + '.disabled');
    const enabled = path.join(mods, ADDON_JAR);
    fs.copyFileSync(fs.existsSync(source) ? source : enabled, target);
  }
  return target;
}

// The one jar `node tools/fixes.js build` leaves in this checkout's fixes/build/libs.
function builtFixesJar() {
  const dir = path.join(pack, 'fixes', 'build', 'libs');
  const jars = fs.existsSync(dir) ? fs.readdirSync(dir).filter((f) => f.startsWith('faetouched_fixes-') && f.endsWith('.jar') && !f.endsWith('-sources.jar')) : [];
  if (jars.length !== 1) throw new Error(`expected exactly one built faetouched_fixes jar in ${dir}, found ${jars.length}: run node tools/fixes.js build in this checkout`);
  return path.join(dir, jars[0]);
}

function usage(msg) {
  if (msg) console.error(msg);
  console.error(`usage: node prototypes/unium-bench/run.js [--rounds n] [--variants ${Object.keys(VARIANTS).join(',')}] [--radius r] [--profile] [--keep-region] [--mode companion|lead] [--seed n] [--out dir] [--mods dir] [--java <java.exe>]`);
  process.exit(2);
}

function parse(argv) {
  const o = { rounds: 2, variants: ['off', 'on', 'nochunky'], radius: 384, profile: false, seed: '7637826658531608882', mode: 'companion' };
  let out = null;
  o.mods = path.join(mainFolder(), 'minecraft', 'mods');
  for (let i = 0; i < argv.length; i++) {
    const a = argv[i];
    const v = () => { if (i + 1 >= argv.length) usage(`${a} needs a value`); return argv[++i]; };
    if (a === '--rounds') o.rounds = Number(v());
    else if (a === '--variants') o.variants = v().split(',');
    else if (a === '--radius') o.radius = Number(v());
    else if (a === '--profile') o.profile = true;
    else if (a === '--keep-region') o.keepRegion = true;
    else if (a === '--seed') o.seed = v();
    else if (a === '--out') out = path.resolve(v());
    else if (a === '--mods') o.mods = path.resolve(v());
    else if (a === '--mode') o.mode = v();
    else if (a === '--java') o.java = path.resolve(v());
    else usage(`unknown option ${a}`);
  }
  if (o.variants.some((v) => VARIANTS[v] && VARIANTS[v].needsJava) && !o.java) usage('the b231-* setups need --java <a Java 25 java.exe> (the OpenCL add-on)');
  if (!(o.rounds >= 1)) usage('--rounds is 1 or more');
  if (!(o.radius >= 128 && o.radius <= 1000)) usage('--radius is 128..1000 (zz_unibench.js: UB_MAX_RADIUS, so slots never overlap)');
  for (const v of o.variants) if (!VARIANTS[v]) usage(`unknown variant ${v} (known: ${Object.keys(VARIANTS).join(', ')})`);
  if (!['companion', 'lead'].includes(o.mode)) usage('--mode is companion or lead');
  o.out = out || path.join(mainFolder(), 'minecraft', 'local', 'unium-bench', o.mode);
  if (!/^-?\d{1,19}$/.test(o.seed)) usage('--seed is an integer');
  return o;
}

function commandsFile(dir, radius, profile) {
  const done = '\\[unibench\\] done';
  // An unknown command (the script failed to load) or a start error ends the run at once instead of after 30 minutes.
  const fail = '\\[unibench\\] (could not start|no fresh slot|stopped)|Unknown or incomplete command';
  const list = [{ cmd: `biome bench ${radius}`, waitFor: done, failOn: fail, timeoutMin: 30 }];
  if (profile) list.push({ cmd: 'biome bench profile', waitFor: done, failOn: fail, timeoutMin: 30 });
  const file = path.join(dir, 'commands.json');
  fs.writeFileSync(file, JSON.stringify(list, null, 2));
  return file;
}

// Whole-machine CPU counters (busy and total milliseconds over every core), from Node.
function machineTimes() {
  let busy = 0;
  let total = 0;
  for (const c of os.cpus()) {
    const t = c.times;
    busy += t.user + t.nice + t.sys + t.irq;
    total += t.user + t.nice + t.sys + t.irq + t.idle;
  }
  return { ms: Date.now(), busy, total };
}

// Runs headless-test.js while sampling CPU: the server's own CPU seconds and other Java processes' (cpu-sampler.ps1),
// and the whole machine's busy share (Node). Resolves with the exit code and the samples.
function runSampled(args) {
  return new Promise((resolve) => {
    const machine = [machineTimes()];
    const java = [];
    const sampler = spawn('powershell', ['-NoProfile', '-ExecutionPolicy', 'Bypass', '-File', path.join(here, 'cpu-sampler.ps1')], { stdio: ['ignore', 'pipe', 'ignore'] });
    sampler.on('error', (e) => console.error(`cpu-sampler could not start (${e.message}): this run has no server CPU figures`));
    let buf = '';
    sampler.stdout.on('data', (d) => {
      buf += d.toString();
      const lines = buf.split(/\r?\n/);
      buf = lines.pop();
      for (const l of lines) {
        const m = l.trim().match(/^(\d+) (.+)$/);
        if (!m) continue;
        const cpu = {};
        for (const part of m[2].split(';')) { const kv = part.split('='); if (kv.length === 2) cpu[kv[0]] = Number(kv[1]); }
        java.push({ ms: Number(m[1]), cpu });
      }
    });
    const timer = setInterval(() => machine.push(machineTimes()), 2000);
    // The run's output is passed through and read, whole lines at a time, for the slot it took: headless-slots.js
    // prints "slot pack-2 taken" on stderr, so both streams are read (B-143).
    const child = spawn(process.execPath, args, { stdio: ['inherit', 'pipe', 'pipe'] });
    let slot = null;
    const watch = (stream, out) => {
      let pending = '';
      stream.on('data', (d) => {
        out.write(d);
        pending += d.toString();
        const lines = pending.split(/\r?\n/);
        pending = lines.pop();
        for (const l of lines) { const m = l.match(/slot (pack-\d|bare) taken/); if (m) slot = m[1]; }
      });
    };
    watch(child.stdout, process.stdout);
    watch(child.stderr, process.stderr);
    child.on('close', (code) => {
      clearInterval(timer);
      machine.push(machineTimes());
      sampler.kill();
      resolve({ status: code, machine, java, slot });
    });
  });
}

// The sample nearest to a moment.
function nearest(list, ms) {
  let best = null;
  for (const s of list) if (best == null || Math.abs(s.ms - ms) < Math.abs(best.ms - ms)) best = s;
  return best;
}

// CPU use during the timed pregen of the run's first (unprofiled) /biome bench report: written as cpu.json beside it.
function cpuReport(collect, samples) {
  const reports = [];
  const walk = (d) => { for (const f of fs.readdirSync(d)) { const p = path.join(d, f); if (fs.statSync(p).isDirectory()) walk(p); else if (/\.json$/.test(f)) { try { const j = JSON.parse(fs.readFileSync(p, 'utf8')); if (j.pregen) reports.push(j); } catch (e) { /* not a report */ } } } };
  if (fs.existsSync(collect)) walk(collect);
  const r = reports.filter((j) => !j.profile).sort((a, b) => a.started.localeCompare(b.started))[0];
  if (!r) return null;
  const start = Date.parse(r.started);
  const end = start + r.pregen.seconds * 1000;
  const m0 = nearest(samples.machine, start);
  const m1 = nearest(samples.machine, end);
  // Per sample: this run's server (its slot's entry), the other slots' servers, and every other Java process.
  const mine = samples.slot;
  if (!mine) {
    // Without the slot nothing says which server is this run's: no CPU figure and no overlap verdict, and said so.
    const none = { slot: null, pregenSeconds: r.pregen.seconds, serverCpuSeconds: null, overlapped: null, note: 'the run did not say which slot it took: no CPU figures' };
    fs.writeFileSync(path.join(collect, 'cpu.json'), JSON.stringify(none, null, 2));
    return none;
  }
  const view = samples.java.map((s) => {
    let others = 0;
    for (const k of Object.keys(s.cpu)) if (k !== mine && k !== 'other') others += s.cpu[k];
    return { ms: s.ms, server: mine in s.cpu ? s.cpu[mine] : -1, otherServers: others, otherJava: s.cpu.other || 0 };
  });
  const server = view.filter((s) => s.server >= 0);
  const j0 = nearest(server, start);
  const j1 = nearest(server, end);
  const o0 = nearest(view, start);
  const o1 = nearest(view, end);
  const cores = os.cpus().length;
  const wall = (m1.ms - m0.ms) / 1000;
  // Another slot's server that used CPU while this one generated makes the timing the machine's, not the mod's.
  // Servers that end inside the window lose their CPU total, so a count of the samples that saw one is kept too.
  const during = view.filter((s) => s.ms >= start && s.ms <= end);
  const sawOther = during.filter((s) => s.otherServers > 0).length;
  const otherServerCpu = o0 && o1 ? Math.round((o1.otherServers - o0.otherServers) * 10) / 10 : null;
  const out = {
    slot: mine,
    pregenSeconds: r.pregen.seconds,
    sampledSeconds: Math.round(wall * 10) / 10,
    cores,
    serverCpuSeconds: j0 && j1 ? Math.round((j1.server - j0.server) * 10) / 10 : null,
    otherServerCpuSeconds: otherServerCpu,
    samplesWithAnotherServer: sawOther,
    overlapped: sawOther > 0,
    otherJavaCpuSeconds: o0 && o1 ? Math.round((o1.otherJava - o0.otherJava) * 10) / 10 : null,
    machineBusyShare: m1.total > m0.total ? Math.round((1000 * (m1.busy - m0.busy)) / (m1.total - m0.total)) / 10 : null,
  };
  if (out.serverCpuSeconds != null) {
    out.chunksPerCpuSecond = Math.round((100 * r.pregen.done) / out.serverCpuSeconds) / 100;
    out.serverCores = Math.round((10 * out.serverCpuSeconds) / wall) / 10;
    // Busy cores not used by the server: other programs competing with it (sampled every 2 s, so a rough figure).
    out.otherBusyCores = out.machineBusyShare != null ? Math.round(10 * ((out.machineBusyShare / 100) * cores - out.serverCores)) / 10 : null;
  }
  fs.writeFileSync(path.join(collect, 'cpu.json'), JSON.stringify(out, null, 2));
  return out;
}

// spark saves `/spark profiler stop --save-to-file` into the server's config/spark/, which headless-test.js makes
// new for every run: copy this run's profiles into its results before the next run wipes them.
// The server folder of the slot a run took (B-143: <scratch>/slots/<slot>/server).
function slotServer(slot) { return path.join(os.homedir(), 'faetouched-headless', 'slots', slot, 'server'); }

function keepProfiles(collect, sinceMs, slot) {
  if (!slot) { console.log('the run did not say which slot it took: no profile kept (another slot could hold another session\'s)'); return; }
  const dir = path.join(slotServer(slot), 'config', 'spark');
  if (!fs.existsSync(dir)) { console.log('no spark folder in the scratch server: no profile kept'); return; }
  const kept = [];
  for (const f of fs.readdirSync(dir)) {
    const p = path.join(dir, f);
    if (!/\.sparkprofile$/.test(f) || fs.statSync(p).mtimeMs < sinceMs) continue;
    fs.mkdirSync(collect, { recursive: true });
    fs.copyFileSync(p, path.join(collect, f));
    kept.push(f);
  }
  console.log(kept.length ? `kept spark profile(s): ${kept.join(', ')}` : 'no spark profile from this run found');
}

// --keep-region: copies the region file holding slot 0's centre (x and z 200008: chunk 12500, region 390) out of the
// scratch world, which the next run deletes, so two runs' blocks and biomes can be compared offline.
function keepRegion(collect, slot) {
  if (!slot) { console.log('the run did not say which slot it took: no region kept'); return; }
  const r = Math.floor(Math.floor(200008 / 16) / 32);
  const name = `r.${r}.${r}.mca`;
  const file = path.join(slotServer(slot), 'world', 'region', name);
  if (!fs.existsSync(file)) { console.log(`no ${name} in the scratch world: no region kept`); return; }
  fs.mkdirSync(collect, { recursive: true });
  fs.copyFileSync(file, path.join(collect, name));
  console.log(`kept ${name} (${Math.round(fs.statSync(file).size / 1048576)} MB)`);
}

// For a setup with unium.stats or keepLogs: Unium's log lines (its role beside C2ME among them) and, with unium.stats,
// its counters (logged once at server start and once at stop, a headline and then indented lines) go into the run's
// results as unium.log, since the next run replaces the server's log. Returns a one-line summary for the console.
function keepUniumLog(collect, slot, stats) {
  if (!slot) return 'the run did not say which slot it took: no unium.log kept';
  const file = path.join(slotServer(slot), 'logs', 'latest.log');
  if (!fs.existsSync(file)) return 'no server log found: no unium.log kept';
  const kept = [];
  let blocks = 0;
  let inBlock = false;
  for (const l of fs.readFileSync(file, 'utf8').split(/\r?\n/)) {
    const head = l.includes('[Unium/]') && l.includes('counters since the game started');
    if (head) blocks++;
    inBlock = head || (inBlock && l.startsWith('  '));
    if (inBlock || l.includes('[Unium/]')) kept.push(l);
  }
  if (!kept.length) return 'NO Unium lines in the server log: no unium.log kept';
  fs.mkdirSync(collect, { recursive: true });
  fs.writeFileSync(path.join(collect, 'unium.log'), kept.join(String.fromCharCode(10)) + String.fromCharCode(10));
  const memo = kept.map((l) => l.trim()).filter((l) => l.startsWith('climate '));
  const role = kept.some((l) => l.includes('Unium runs as its companion')) ? "C2ME's companion" : 'NOT seen as companion';
  const counters = stats ? (blocks ? `; ${blocks} counter blocks; ${memo.join('; ') || 'no climate line'}` : '; NO counters') : '';
  return `unium.log kept: ${role}${counters}`;
}

// For a setup with the built Faetouched Fixes jar, or keepLogs: its lines of the scratch server's log (which the next run
// replaces) go into the run's results as fixes.log: which fixes were armed or skipped, which mixins applied, and
// verify mode's mismatches and totals. Returns a one-line summary for the console.
function keepFixesLog(collect, slot) {
  if (!slot) return 'the run did not say which slot it took: no fixes.log kept';
  const file = path.join(slotServer(slot), 'logs', 'latest.log');
  if (!fs.existsSync(file)) return 'no server log found: no fixes.log kept';
  const lines = fs.readFileSync(file, 'utf8').split(/\r?\n/).filter((l) => l.includes('faetouched_fixes') || l.includes('Faetouched Fixes') || /\bFix [a-z0-9_]+ (armed|skipped|verify)/.test(l));
  fs.mkdirSync(collect, { recursive: true });
  fs.writeFileSync(path.join(collect, 'fixes.log'), lines.join(String.fromCharCode(10)) + String.fromCharCode(10));
  const armed = lines.map((l) => l.match(/Fix ([a-z0-9_]+) armed: /)).filter(Boolean).map((m) => m[1]);
  const totals = lines.filter((l) => /verify: \d+ checks/.test(l)).map((l) => l.slice(l.indexOf('Fix ')));
  const mismatches = lines.filter((l) => l.includes('verify MISMATCH')).length;
  const off = lines.map((l) => l.match(/Fix ([a-z0-9_]+) skipped \((?!client-only)/)).filter(Boolean).map((m) => m[1]);
  return `fixes armed: ${armed.join(', ') || 'none'}${off.length ? `; skipped: ${off.join(', ')}` : ''}${totals.length ? `; ${totals.join('; ')}` : ''}${mismatches ? `; ${mismatches} MISMATCH lines` : ''}`;
}

async function main() {
  const o = parse(process.argv.slice(2));
  fs.mkdirSync(o.out, { recursive: true });
  fs.writeFileSync(path.join(o.out, 'machine.json'), JSON.stringify({ cpus: os.cpus().length, cpu: os.cpus()[0].model, totalMemGB: Math.round(os.totalmem() / 1073741824), serverHeapGB: 8, mode: o.mode, at: new Date().toISOString() }, null, 2));
  // One built jar for the whole series: found before the first run, so a missing jar stops nothing halfway.
  const fixesJar = o.variants.some((v) => VARIANTS[v].fixesJar) ? builtFixesJar() : null;
  const work = fs.mkdtempSync(path.join(o.out, '.work-'));
  const runs = [];
  for (let r = 1; r <= o.rounds; r++) for (const v of o.variants) runs.push({ variant: v, round: r });
  console.log(`unium-bench: ${runs.length} runs (${o.variants.join(', ')} x ${o.rounds}), Unium as ${o.mode}, radius ${o.radius}, seed ${o.seed}`);
  const results = [];
  for (const run of runs) {
    const collect = path.join(o.out, `${run.variant}-${run.round}`);
    if (fs.existsSync(collect) && fs.readdirSync(collect).length) {
      console.log(`\n== ${run.variant} round ${run.round}: ${collect} already holds results; skipped (move it away to rerun)`);
      results.push({ ...run, collect, status: 'kept' });
      continue;
    }
    const profile = o.profile && run.round === 1;
    const args = [HEADLESS, 'run', '--tier', 'full', '--seed', o.seed, '--memory', '8', '--timeout', profile ? '75' : '45',
      '--mods', o.mods, '--pack', pack, '--commands', commandsFile(work, o.radius, profile), '--collect-dir', collect,
      '--report', path.join(collect + '.report.md')];
    if (o.mode === 'companion') args.push('--jvm-prop', 'unium.leadOnServer=false');
    const def = VARIANTS[run.variant];
    for (const id of def.dropMods || []) args.push('--drop-mod', id);
    if (def.fixesJar) args.push('--extra-mod', fixesJar);
    for (const p of def.jvmProps || []) args.push('--jvm-prop', p);
    if (def.minMemory) args.push('--min-memory', String(def.minMemory));
    if (def.overlay) args.push('--overlay', path.join(here, def.overlay));
    if (def.properties) args.push('--overlay', propertiesOverlay(work, run.variant, def.properties));
    if (def.tomlAppend || def.files) args.push('--overlay', tomlAppendOverlay(work, run.variant, def.tomlAppend || [], def.files || []));
    if (def.addonJar) args.push('--extra-mod', addonJarCopy(work, o.mods));
    if (o.java) args.push('--java', o.java);
    console.log(`\n== ${run.variant} round ${run.round}${profile ? ' (with a profile)' : ''}`);
    const started = Date.now();
    const res = await runSampled(args);
    if (res.status === 2) {
      // The run could not be made (headless-test.js's exit 2): mostly a refusal before a server started (a client
      // running, no slot), when the slot's server log is another run's; also a tool error later on, when it is this
      // run's but the run is no measurement anyway. So no log is kept (B-231, 2026-12-17: a refused run kept a
      // stranger's fixes.log, and the next series would have skipped the setup as done). A folder the tool itself
      // filled before failing stays: move it away before rerunning that setup.
      console.log(`== ${run.variant} round ${run.round}: the run could not be made (exit 2); nothing kept`);
      results.push({ ...run, collect, status: res.status });
      console.error('the run could not be made; stopping');
      break;
    }
    const cpu = cpuReport(collect, res);
    if (profile) keepProfiles(collect, started, res.slot);
    if (o.keepRegion) keepRegion(collect, res.slot);
    const stats = (def.jvmProps || []).includes('unium.stats=true');
    if (def.fixesJar || def.keepLogs) console.log(keepFixesLog(collect, res.slot));
    if (stats || def.keepLogs) console.log(keepUniumLog(collect, res.slot, stats));
    console.log(`== ${run.variant} round ${run.round}: exit ${res.status} after ${Math.round((Date.now() - started) / 1000)} s${cpu ? `; server ${cpu.serverCpuSeconds} CPU s (${cpu.chunksPerCpuSecond} chunks per CPU s), machine ${cpu.machineBusyShare}% busy, others ${cpu.otherBusyCores} cores${cpu.overlapped ? '; OVERLAPPED by another headless server: not a timing' : ''}` : ''}`);
    results.push({ ...run, collect, status: res.status });
  }
  console.log('\n' + results.map((r) => `${r.variant}-${r.round}: ${r.status}`).join(', '));
  const dirs = results.map((r) => r.collect).filter((d) => fs.existsSync(d));
  if (dirs.length) spawnSync(process.execPath, [COMPARE, ...dirs], { stdio: 'inherit' });
}

main().catch((e) => { console.error(e); process.exit(2); });
