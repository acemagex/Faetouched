// B-031 step 2: writes one test variant of the biome size field (prototypes/biome-size/README.md), or the
// permanent pack copy of variant PC (--permanent, below).
//
//   node prototypes/biome-size/build.js <variant> [--scale 0.03125] [--sbig 0.155] [--w 0.1] [--region-freq 0.0005]
//                                       [--install | --uninstall | --out <dir>] [--check]
//   node prototypes/biome-size/build.js PC --permanent [--scale 0.03125] [--sbig 0.155] [--w 0.1]
//   node prototypes/biome-size/build.js [PC] --permanent --check [--scale ..] [--sbig ..] [--w ..]
//   node prototypes/biome-size/build.js [PC] --permanent --remove
//
//   <variant>     W0, W1, A, PB, PC or T (below); not needed with --uninstall, or with --check --out <dir>
//   --scale       xz_scale of the broad reads (the originals read at 0.25)
//   --sbig, --w   the massive zone's threshold and blend width: t_big = clamp((S - sbig) / w, 0, 1)
//   --region-freq Lithostitched's overworld region noise frequency for W1, A and PB (theirs is 0.002; 0.0005
//                 gives cells of about 2,000 blocks, 0.00025 about 4,000). Pass it with --check of an
//                 installed variant too, since the region file is checked against it.
//   --install     writes the variant into minecraft/kubejs/data/ (and sets TerraBlender's region size
//                 for W1, A and PB), recording every file in prototypes/biome-size/.installed.json;
//                 refuses if a variant is already installed or a target file exists, and refuses every
//                 variant with fields (A, PB, PC, T) while the permanent size files exist (two wraps of one
//                 router target); W0 and W1 still install beside them. It checks first.
//   --uninstall   moves exactly the manifest's files to the Recycle Bin (tools/recycle.ps1), restores
//                 terrablender.toml's region size, then recycles the manifest
//   --out <dir>   writes the variant into <dir> (as data/...; the folder must be empty or new)
//   --check       validates: every file parses, every faetouched:size_test/* reference is a generated
//                 file, no file lies outside the size_test paths, every type and field is one this
//                 builder knows, no reference loops, the region override matches Lithostitched's own file
//                 but for its frequency. With a variant and no --out it checks in memory and writes
//                 nothing; with --out and a variant it checks what it wrote; with --out alone it checks
//                 an existing folder (exit 1 on any problem).
//   --permanent   the pack's own copy of PC (the author kept it, 2026-11-20), meant to be committed. Only with
//                 PC. Writes the same content under permanent names into minecraft/kubejs/data/:
//                   noise faetouched:size_field           data/faetouched/worldgen/noise/size_field.json
//                   density functions faetouched:size/<n> data/faetouched/worldgen/density_function/size/<n>.json
//                                                         (s, t_big, comp, the broad reads and base_*_broad)
//                   modifiers                             data/faetouched/lithostitched/worldgen_modifier/
//                                                         size_<field>.json, one per wrapped router field
//                 WITHOUT the Lithostitched region override (Claude's call, 2026-11-20, from the headless PB-r02
//                 diagnostic: it only reshuffles Regions Unexplored's biomes slightly), so Lithostitched's region
//                 noise stays at its own 0.002.
//                 Sets minecraft/config/terrablender.toml's overworld_region_size to 6 (one line, line ending
//                 kept). Refuses while a test variant's manifest or any size_test file exists, and refuses if
//                 permanent files already exist unless they equal what it would write. Checks first, in memory.
//                 --scale, --sbig and --w work as above; the defaults are the tested ones, and
//                 zz_biome_patches.js' SIZE_SBIG and SIZE_W must match any others. No --region-freq.
//     --check     with --permanent: validates the permanent files on disk (the check below, with the permanent
//                 names: no size_test or region file, no lithostitched:mix, router wraps only), that they equal
//                 what --permanent writes with the given thresholds, and that the region size is 6.
//     --remove    with --permanent: moves exactly the files at the permanent paths to the Recycle Bin
//                 (tools/recycle.ps1), and the folders that leaves empty, and restores overworld_region_size 4
//                 if it holds 6. Refuses while a test variant is installed.
// Any other argument is refused; --help prints this header.
//
// Variants (each includes the ones above it):
//   W0  control: the noise faetouched:size_test_field and faetouched:size_test/s only, no wraps.
//       Proves the noise loads and lets /biome size and /biome patches record S.
//   W1  enlarged regions: Lithostitched's overworld region noise at frequency 0.0005 instead of 0.002
//       (an override of data/lithostitched/lithostitched/fast_noise_config/region/overworld.json, copied
//       byte for byte from lithostitched-1.8.1-neoforge-21.1.jar with only the frequency changed), and
//       TerraBlender's overworld_region_size set to 6 (its maximum; TerraBlenderConfig: default 3, range 2-6)
//       in minecraft/config/terrablender.toml. That is a config, not data: it applies to every world while
//       installed, and --uninstall puts the old value back.
//   A   W1 plus wraps of the router's temperature and vegetation.
//   PB  "protected B", the target: W1 plus wraps of temperature, vegetation, ridges and erosion, reading the
//       originals in river valleys (|ridges| < 0.05) and low erosion (<= -0.2225) and keeping the blend out of
//       those ranges elsewhere.
//   PC  PB plus a wrap of continents, reading the original below continentalness 0.03 (ocean, coast, near
//       inland) and keeping the blend above it elsewhere. Kept by the author (2026-11-20): --permanent.
//   T   the size field in the terrain too: wrap_density_function on the registered climate functions, no
//       router wraps.
//
// Definitions (vanilla density function JSON; shapes read in the 1.21.1 client jar and Terralith 2.6.2):
//   noise faetouched:size_test_field   firstOctave -11, amplitudes [1, 1]
//   size_test/s        flat_cache(shifted_noise faetouched:size_test_field, xz_scale 0.25, y_scale 0,
//                      shift_x minecraft:shift_x, shift_y 0, shift_z minecraft:shift_z)
//   size_test/t_big    clamp(mul(add(s, -sbig), 1/w), 0, 1)
//   size_test/comp     spline on t_big: 1, 1.2649, 1.4142, 1.2649, 1 at 0, 0.25, 0.5, 0.75, 1, every derivative
//                      0 (1/sqrt((1-t)^2 + t^2), restoring the spread a blend of two independent values loses;
//                      zero derivatives make each piece a smoothstep, so it stays within 1..1.4142)
//   broad reads        flat_cache(shifted_noise <noise>, xz_scale = --scale, y_scale 0,
//                      shift_x add(minecraft:shift_x, 10000), shift_y 0, shift_z add(minecraft:shift_z, 10000)).
//                      The offset decorrelates the broad read from the original near spawn; the shift is
//                      added after scaling, so 10000 noise units are 10000 / scale blocks (320,000 at 0.03125).
//     size_test/temperature_broad    minecraft:temperature
//     size_test/vegetation_broad     minecraft:vegetation
//     size_test/ridges_broad         minecraft:ridge (vanilla overworld/ridges reads it at 0.25)
//     size_test/base_erosion_broad   minecraft:erosion (Terralith's overworld/base_erosion reads it at 0.25)
//     size_test/erosion_broad        a copy of Terralith's overworld/erosion with every
//                                    minecraft:overworld/base_erosion replaced by size_test/base_erosion_broad
//   blend for field F  mul(add(wrapped_marker, mul(add(F_broad, mul(wrapped_marker, -1)), t_big)), comp): vanilla
//                      nodes only, since C2ME's density function compiler crashed on lithostitched:mix (2026-11-20)
//   PB protection (range_choice: min inclusive, max exclusive)
//     ridges   range_choice(marker, -0.05, 0.05, marker, PUSH(blend)), PUSH(b) = range_choice(b, -0.05, 0, -0.0501,
//              range_choice(b, 0, 0.05, 0.0501, b))
//     erosion  range_choice(marker, -1000000, -0.2225, marker, max(blend, -0.2224))
//   Lithostitched replaces every wrapped_marker with the original field (mapAll), so repeats are fine.
//   modifiers  data/faetouched/lithostitched/worldgen_modifier/size_test_<field>.json:
//              lithostitched:wrap_noise_router, dimension minecraft:overworld, target <field>, priority 1000
//              (inside Underground Rivers' vegetation wrap at 2000), the wrapper inline.
//
// Terralith's data/minecraft/worldgen/density_function/overworld/erosion.json, as read from
// Terralith_1.21.1_v2.6.2_Neoforge.jar (2026-11-19); the build refuses if the jar's copy differs:
//   {"type":"minecraft:flat_cache","argument":{"type":"minecraft:range_choice","input":"minecraft:overworld/continents",
//    "min_inclusive":-1000000,"max_exclusive":-0.8,"when_in_range":{"type":"minecraft:range_choice","input":
//    {"type":"minecraft:cache_once","argument":"minecraft:overworld/base_erosion"},"min_inclusive":0.4,
//    "max_exclusive":1000000,"when_in_range":{"type":"minecraft:add","argument1":0.4,"argument2":{"type":"minecraft:mul",
//    "argument1":1.485,"argument2":{"type":"minecraft:add","argument1":-0.4,"argument2":"minecraft:overworld/base_erosion"}}},
//    "when_out_of_range":"minecraft:overworld/base_erosion"},"when_out_of_range":"minecraft:overworld/base_erosion"}}
//
// The names above are the test variants' (size_test). With --permanent every size_test_field, size_test/ and
// size_test_ becomes size_field, size/ and size_ (faetouched:size_field, faetouched:size/t_big, ...).
// Every generated test ID is in the faetouched namespace under size_test paths (plus the one Lithostitched region
// override), so install and uninstall touch nothing else. The repository .gitignore keeps them out of git; the
// permanent files are tracked.
// Not confirmed until a world runs: that a kubejs/data override of Lithostitched's region noise wins over the
// jar's copy, the lithostitched: prefix of mix (only wrapped_marker was seen in use), and the cost.
'use strict';
const fs = require('fs');
const path = require('path');
const { spawnSync } = require('child_process');

const root = path.resolve(__dirname, '..', '..');
const KUBEJS = path.join(root, 'minecraft', 'kubejs');
const MANIFEST = path.join(__dirname, '.installed.json');
const TOML = path.join(root, 'minecraft', 'config', 'terrablender.toml');
const RECYCLE = path.join(root, 'tools', 'recycle.ps1');
const JAR_TOOL = path.join(root, 'tools', 'jar.js');

const LITHO_JAR = 'lithostitched-1.8.1-neoforge-21.1.jar';
const TERRALITH_JAR = 'Terralith_1.21.1_v2.6.2_Neoforge.jar';
const REGION_PATH = 'data/lithostitched/lithostitched/fast_noise_config/region/overworld.json';
const EROSION_ENTRY = 'data/minecraft/worldgen/density_function/overworld/erosion.json';
const EFFCONT_ENTRY = 'data/minecraft/worldgen/density_function/overworld/effective_continentalness.json';
const REGION_FREQ_OLD = '0.002';
let REGION_FREQ_NEW = '0.0005'; // set by --region-freq
const REGION_SIZE_NEW = 6;

// The two sets of names: the test variants' and the permanent copy's. useNames() switches between them; the test
// names are the default, and only --permanent switches.
const TEST_NAMES = {
  label: 'size_test', permanent: false,
  noiseId: 'faetouched:size_test_field', noisePath: 'data/faetouched/worldgen/noise/size_test_field.json',
  dfPrefix: 'faetouched:size_test/', dfDir: 'data/faetouched/worldgen/density_function/size_test/',
  modPrefix: 'data/faetouched/lithostitched/worldgen_modifier/size_test_',
};
const PERM_NAMES = {
  label: 'permanent size', permanent: true,
  noiseId: 'faetouched:size_field', noisePath: 'data/faetouched/worldgen/noise/size_field.json',
  dfPrefix: 'faetouched:size/', dfDir: 'data/faetouched/worldgen/density_function/size/',
  modPrefix: 'data/faetouched/lithostitched/worldgen_modifier/size_',
};
const PERM_VARIANT = 'PC';
const REGION_SIZE_BEFORE_PERMANENT = 4; // terrablender.toml's committed value before --permanent (HEAD, 2026-11-20)
let NAMES = TEST_NAMES;
let NOISE_ID = NAMES.noiseId;
let NOISE_PATH = NAMES.noisePath;
let DF_PREFIX = NAMES.dfPrefix;
function useNames(n) { NAMES = n; NOISE_ID = n.noiseId; NOISE_PATH = n.noisePath; DF_PREFIX = n.dfPrefix; }
const df = (name) => DF_PREFIX + name;
const dfPath = (name) => `${NAMES.dfDir}${name}.json`;
const modPath = (field) => `${NAMES.modPrefix}${field}.json`;
const MARKER = { type: 'lithostitched:wrapped_marker' };
const SHIFT_OFFSET = 10000;
const PRIORITY = 1000;

const EROSION_ORIGINAL = {
  type: 'minecraft:flat_cache',
  argument: {
    type: 'minecraft:range_choice', input: 'minecraft:overworld/continents', min_inclusive: -1000000, max_exclusive: -0.8,
    when_in_range: {
      type: 'minecraft:range_choice',
      input: { type: 'minecraft:cache_once', argument: 'minecraft:overworld/base_erosion' },
      min_inclusive: 0.4, max_exclusive: 1000000,
      when_in_range: { type: 'minecraft:add', argument1: 0.4, argument2: { type: 'minecraft:mul', argument1: 1.485, argument2: { type: 'minecraft:add', argument1: -0.4, argument2: 'minecraft:overworld/base_erosion' } } },
      when_out_of_range: 'minecraft:overworld/base_erosion',
    },
    when_out_of_range: 'minecraft:overworld/base_erosion',
  },
};

// Terralith's overworld/effective_continentalness (the router's continents field reads it); the underlying
// overworld/continents is vanilla's flat_cache(shifted_noise minecraft:continentalness, 0.25), not in Terralith's jar.
const EFFCONT_ORIGINAL = {
  type: 'minecraft:flat_cache',
  argument: { type: 'minecraft:spline', spline: { coordinate: 'minecraft:overworld/continents', points: [
    { derivative: 1, location: -0.91, value: -1.05 },
    { derivative: 1, location: -0.8, value: -0.8 },
  ] } },
};
// Below this continentalness (ocean, coast, near-inland in vanilla's bands) the original stays, so coasts and
// ocean biomes keep matching the terrain, which still reads the original; only mid- and far-inland stretch.
const CONT_PROTECT = 0.03;

const VARIANTS = {
  W0: { region: false, fields: [] },
  W1: { region: true, fields: [] },
  A: { region: true, fields: ['temperature', 'vegetation'] },
  PB: { region: true, fields: ['temperature', 'vegetation', 'ridges', 'erosion'], protect: true },
  PC: { region: true, fields: ['temperature', 'vegetation', 'ridges', 'erosion', 'continents'], protect: true },
  // T: the size field in the terrain too. wrap_density_function on the registered climate functions that both the
  // terrain (offset, factor, jaggedness, depth, Terralith's features) and the router read, so biomes and terrain
  // stretch together and nothing needs protecting. No router wraps.
  T: { region: true, fields: ['temperature', 'vegetation', 'continents', 'erosion', 'ridges'], terrain: true },
};

// ---- Arguments ---------------------------------------------------------------------------------
function usage(msg) { console.error(`${msg}: see --help`); process.exit(1); }
function parseArgs(argv) {
  if (argv.includes('--help') || argv.includes('-h')) {
    const lines = fs.readFileSync(__filename, 'utf8').split('\n');
    const end = lines.findIndex((l) => !l.startsWith('//'));
    console.log(lines.slice(0, end).map((l) => l.replace(/^\/\/ ?/, '').replace(/\r$/, '')).join('\n'));
    process.exit(0);
  }
  const opt = { variant: null, scale: 0.03125, sbig: 0.155, w: 0.1, regionFreq: '0.0005', install: false, uninstall: false, out: null, check: false, permanent: false, remove: false };
  let regionFreqGiven = false;
  for (let i = 0; i < argv.length; i++) {
    const a = argv[i];
    if (a === '--scale' || a === '--sbig' || a === '--w') {
      const v = argv[++i];
      if (v === undefined || !/^-?(\d+\.?\d*|\.\d+)(e-?\d+)?$/i.test(v)) usage(`${a} needs a number`);
      opt[a.slice(2)] = Number(v);
    } else if (a === '--region-freq') {
      const v = argv[++i];
      if (v === undefined || !/^0?\.\d+$/.test(v)) usage('--region-freq needs a decimal like 0.00025');
      opt.regionFreq = v;
      regionFreqGiven = true;
    } else if (a === '--out') {
      const v = argv[++i];
      if (v === undefined || v.startsWith('--')) usage('--out needs a folder');
      opt.out = path.resolve(v);
    } else if (a === '--install' || a === '--uninstall' || a === '--check' || a === '--permanent' || a === '--remove') opt[a.slice(2)] = true;
    else if (a.startsWith('-')) usage(`unknown argument ${a}`);
    else if (opt.variant) usage(`one variant only (got ${opt.variant} and ${a})`);
    else if (!VARIANTS[a]) usage(`unknown variant ${a} (W0, W1, A, PB, PC or T)`);
    else opt.variant = a;
  }
  if (opt.remove && !opt.permanent) usage('--remove goes with --permanent (test variants use --uninstall)');
  if (opt.permanent) {
    if (opt.install || opt.uninstall || opt.out) usage('--permanent excludes --install, --uninstall and --out');
    if (opt.variant && opt.variant !== PERM_VARIANT) usage(`--permanent is for variant ${PERM_VARIANT} only (got ${opt.variant})`);
    if (!opt.variant && !opt.check && !opt.remove) usage(`--permanent needs the variant ${PERM_VARIANT} to write`);
    if (opt.check && opt.remove) usage('--check and --remove exclude each other');
    if (regionFreqGiven) usage('--region-freq does not apply to --permanent: it writes no region override');
  }
  if ([opt.install, opt.uninstall, !!opt.out].filter(Boolean).length > 1) usage('--install, --uninstall and --out exclude each other');
  if (!opt.install && !opt.uninstall && !opt.out && !opt.check && !opt.permanent) usage('nothing to do: give --install, --uninstall, --out <dir>, --check or --permanent');
  if (opt.uninstall && (opt.variant || opt.check)) usage('--uninstall takes no variant and no --check (it removes what the manifest lists)');
  if ((opt.install || (!opt.out && opt.check && !opt.permanent)) && !opt.variant) usage('a variant is needed');
  if (opt.out && !opt.variant && !opt.check) usage('a variant is needed to write');
  if (!(opt.scale > 0 && opt.scale < 0.25)) usage('--scale must be between 0 and 0.25 (the originals read at 0.25)');
  if (!(opt.w > 0 && opt.w <= 2)) usage('--w must be above 0 and at most 2');
  if (!(opt.sbig > -2 && opt.sbig < 2)) usage('--sbig must be between -2 and 2');
  // Above 0.002 (smaller cells) is allowed for diagnostics: at 0.02 Regions Unexplored's biomes turn to confetti if the override loads.
  if (!(Number(opt.regionFreq) > 0 && Number(opt.regionFreq) <= 0.05) || opt.regionFreq === '0.002') usage('--region-freq must be above 0, at most 0.05, and not Lithostitched\'s own 0.002');
  REGION_FREQ_NEW = opt.regionFreq;
  return opt;
}

// ---- Jar reads ---------------------------------------------------------------------------------
function readJar(jar, entry) {
  const r = spawnSync(process.execPath, [JAR_TOOL, 'read', jar, entry], { encoding: 'buffer', maxBuffer: 64 * 1024 * 1024 });
  if (r.status !== 0) throw new Error(`could not read ${entry} from ${jar}: ${String(r.stderr || '').trim() || 'exit ' + r.status}`);
  return r.stdout.toString('utf8');
}
function regionOriginal() { return readJar(LITHO_JAR, REGION_PATH); }
function regionOverride(original) {
  const re = /("frequency"\s*:\s*)([-0-9.eE]+)/g;
  const hits = [...original.matchAll(re)];
  if (hits.length !== 1) throw new Error(`${REGION_PATH} in ${LITHO_JAR}: expected one "frequency", found ${hits.length}`);
  if (hits[0][2] !== REGION_FREQ_OLD) throw new Error(`${REGION_PATH} in ${LITHO_JAR}: frequency is ${hits[0][2]}, not ${REGION_FREQ_OLD}; recheck the plan before overriding it`);
  return original.replace(re, (all, key) => key + REGION_FREQ_NEW);
}
function erosionOriginal() {
  const jar = JSON.parse(readJar(TERRALITH_JAR, EROSION_ENTRY));
  if (JSON.stringify(sortKeys(jar)) !== JSON.stringify(sortKeys(EROSION_ORIGINAL))) throw new Error(`${EROSION_ENTRY} in ${TERRALITH_JAR} differs from the copy quoted in build.js: recheck it`);
  return jar;
}
function effContOriginal() {
  const jar = JSON.parse(readJar(TERRALITH_JAR, EFFCONT_ENTRY));
  if (JSON.stringify(sortKeys(jar)) !== JSON.stringify(sortKeys(EFFCONT_ORIGINAL))) throw new Error(`${EFFCONT_ENTRY} in ${TERRALITH_JAR} differs from the copy quoted in build.js: recheck it`);
  return jar;
}
function sortKeys(v) {
  if (Array.isArray(v)) return v.map(sortKeys);
  if (v && typeof v === 'object') return Object.fromEntries(Object.keys(v).sort().map((k) => [k, sortKeys(v[k])]));
  return v;
}

// ---- Build ---------------------------------------------------------------------------------------
function shifted(noise, xzScale, offset) {
  const sx = offset ? { type: 'minecraft:add', argument1: 'minecraft:shift_x', argument2: SHIFT_OFFSET } : 'minecraft:shift_x';
  const sz = offset ? { type: 'minecraft:add', argument1: 'minecraft:shift_z', argument2: SHIFT_OFFSET } : 'minecraft:shift_z';
  return { type: 'minecraft:flat_cache', argument: { type: 'minecraft:shifted_noise', noise, shift_x: sx, shift_y: 0, shift_z: sz, xz_scale: xzScale, y_scale: 0 } };
}
function replaceRef(v, from, to, count) {
  if (v === from) { count.n++; return to; }
  if (Array.isArray(v)) return v.map((x) => replaceRef(x, from, to, count));
  if (v && typeof v === 'object') return Object.fromEntries(Object.entries(v).map(([k, x]) => [k, replaceRef(x, from, to, count)]));
  return v;
}
// T's targets: the registered functions (all flat_cache(shifted_noise <noise>, 0.25): Terralith's temperature,
// vegetation and base_erosion, vanilla's continents and ridges) and the broad read standing in for each.
const TERRAIN = {
  temperature: { target: 'minecraft:overworld/temperature', broad: 'temperature_broad', noise: 'minecraft:temperature' },
  vegetation: { target: 'minecraft:overworld/vegetation', broad: 'vegetation_broad', noise: 'minecraft:vegetation' },
  continents: { target: 'minecraft:overworld/continents', broad: 'base_continents_broad', noise: 'minecraft:continentalness' },
  erosion: { target: 'minecraft:overworld/base_erosion', broad: 'base_erosion_broad', noise: 'minecraft:erosion' },
  ridges: { target: 'minecraft:overworld/ridges', broad: 'ridges_broad', noise: 'minecraft:ridge' },
};
const TERRAIN_TARGETS = new Set(Object.values(TERRAIN).map((x) => x.target));
const BROAD_ID = { temperature: 'temperature_broad', vegetation: 'vegetation_broad', ridges: 'ridges_broad', erosion: 'erosion_broad', continents: 'continents_broad' };
// The blend in vanilla nodes only: a + (b - a) * t, with t = t_big already clamped to 0..1. It was
// lithostitched:mix, but C2ME's density function compiler (c2me_opts_dfc, which "implements all functions
// provided by vanilla") generated invalid bytecode for it inside the mul and crashed world creation
// (crash-2026-11-20_09.32.43-server.txt, ArrayIndexOutOfBounds in ASM Frame.merge under MulNodeEmitter).
function blend(field, broadId) {
  const lerp = {
    type: 'minecraft:add',
    argument1: MARKER,
    argument2: { type: 'minecraft:mul', argument1: { type: 'minecraft:add', argument1: df(broadId || BROAD_ID[field]), argument2: { type: 'minecraft:mul', argument1: MARKER, argument2: -1 } }, argument2: df('t_big') },
  };
  return { type: 'minecraft:mul', argument1: lerp, argument2: df('comp') };
}
function rangeChoice(input, min, max, inside, outside) {
  return { type: 'minecraft:range_choice', input, min_inclusive: min, max_exclusive: max, when_in_range: inside, when_out_of_range: outside };
}
function protectedWrapper(field) {
  const b = blend(field);
  if (field === 'ridges') {
    const push = rangeChoice(b, -0.05, 0, -0.0501, rangeChoice(b, 0, 0.05, 0.0501, b));
    return rangeChoice(MARKER, -0.05, 0.05, MARKER, push);
  }
  if (field === 'erosion') return rangeChoice(MARKER, -1000000, -0.2225, MARKER, { type: 'minecraft:max', argument1: b, argument2: -0.2224 });
  if (field === 'continents') return rangeChoice(MARKER, -1000000, CONT_PROTECT, MARKER, { type: 'minecraft:max', argument1: b, argument2: CONT_PROTECT + 0.0001 });
  return b;
}

// Returns a Map of path (relative to minecraft/kubejs/) -> file text.
function build(variant, opt) {
  const v = VARIANTS[variant];
  const files = new Map();
  const put = (rel, obj) => files.set(rel, JSON.stringify(obj, null, 2) + '\n');
  put(NOISE_PATH, { firstOctave: -11, amplitudes: [1, 1] });
  put(dfPath('s'), shifted(NOISE_ID, 0.25, false));
  // The permanent copy never carries the region override (Lithostitched's region noise stays at its 0.002).
  if (v.region && !NAMES.permanent) files.set(REGION_PATH, regionOverride(regionOriginal()));
  if (!v.fields.length) return files;
  put(dfPath('t_big'), { type: 'minecraft:clamp', input: { type: 'minecraft:mul', argument1: { type: 'minecraft:add', argument1: df('s'), argument2: -opt.sbig }, argument2: 1 / opt.w }, min: 0, max: 1 });
  put(dfPath('comp'), { type: 'minecraft:spline', spline: { coordinate: df('t_big'), points: [[0, 1], [0.25, 1.2649], [0.5, 1.4142], [0.75, 1.2649], [1, 1]].map(([location, value]) => ({ location, value, derivative: 0 })) } });
  if (v.terrain) {
    for (const field of v.fields) {
      const x = TERRAIN[field];
      put(dfPath(x.broad), shifted(x.noise, opt.scale, true));
      put(modPath(field), { type: 'lithostitched:wrap_density_function', priority: PRIORITY, target_function: x.target, wrapper_function: blend(field, x.broad) });
    }
    return files;
  }
  for (const field of v.fields) {
    if (field === 'temperature') put(dfPath('temperature_broad'), shifted('minecraft:temperature', opt.scale, true));
    if (field === 'vegetation') put(dfPath('vegetation_broad'), shifted('minecraft:vegetation', opt.scale, true));
    if (field === 'ridges') put(dfPath('ridges_broad'), shifted('minecraft:ridge', opt.scale, true));
    if (field === 'erosion') {
      put(dfPath('base_erosion_broad'), shifted('minecraft:erosion', opt.scale, true));
      const count = { n: 0 };
      put(dfPath('erosion_broad'), replaceRef(erosionOriginal(), 'minecraft:overworld/base_erosion', df('base_erosion_broad'), count));
      if (count.n !== 4) throw new Error(`expected 4 base_erosion references in Terralith's erosion, replaced ${count.n}`);
    }
    if (field === 'continents') {
      put(dfPath('base_continents_broad'), shifted('minecraft:continentalness', opt.scale, true));
      const count = { n: 0 };
      put(dfPath('continents_broad'), replaceRef(effContOriginal(), 'minecraft:overworld/continents', df('base_continents_broad'), count));
      if (count.n !== 1) throw new Error(`expected 1 overworld/continents reference in Terralith's effective_continentalness, replaced ${count.n}`);
    }
    put(modPath(field), { type: 'lithostitched:wrap_noise_router', dimension: 'minecraft:overworld', target: field, priority: PRIORITY, wrapper_function: v.protect ? protectedWrapper(field) : blend(field) });
  }
  return files;
}

// ---- Check ---------------------------------------------------------------------------------------
const reEscape = (s) => s.replace(/[.*+?^${}()|[\]\\/]/g, '\\$&');
const FIELD_NAMES = ['temperature', 'vegetation', 'ridges', 'erosion', 'continents'];
// The paths a set of names may write (relative to minecraft/kubejs/). The permanent modifiers are the five field
// names exactly, so size_test_* never matches them; the region override is a test file only.
function allowedPaths(n) {
  if (n.permanent) {
    return [
      new RegExp('^' + reEscape(n.noisePath) + '$'),
      new RegExp('^' + reEscape(n.dfDir) + '[a-z0-9_]+\\.json$'),
      new RegExp('^' + reEscape(n.modPrefix) + '(' + FIELD_NAMES.join('|') + ')\\.json$'),
    ];
  }
  return [
    new RegExp('^' + reEscape(n.noisePath) + '$'),
    new RegExp('^' + reEscape(n.dfDir) + '[a-z0-9_]+\\.json$'),
    new RegExp('^' + reEscape(n.modPrefix) + '[a-z0-9_]+\\.json$'),
    new RegExp('^' + reEscape(REGION_PATH) + '$'),
  ];
}
const ALLOWED_PATHS = allowedPaths(TEST_NAMES); // the test variants' (uninstall checks a manifest against these)
const PERM_ALLOWED_PATHS = allowedPaths(PERM_NAMES);
// Density function types this builder writes, with their fields; the DF-valued fields are walked.
const DF_TYPES = {
  'minecraft:flat_cache': ['argument'],
  'minecraft:cache_once': ['argument'],
  'minecraft:shifted_noise': ['noise', 'shift_x', 'shift_y', 'shift_z', 'xz_scale', 'y_scale'],
  'minecraft:add': ['argument1', 'argument2'],
  'minecraft:mul': ['argument1', 'argument2'],
  'minecraft:max': ['argument1', 'argument2'],
  'minecraft:clamp': ['input', 'min', 'max'],
  'minecraft:spline': ['spline'],
  'minecraft:range_choice': ['input', 'min_inclusive', 'max_exclusive', 'when_in_range', 'when_out_of_range'],
  'lithostitched:mix': ['input', 'argument1', 'argument2'],
  'lithostitched:wrapped_marker': [],
};
const DF_FIELDS = new Set(['argument', 'argument1', 'argument2', 'input', 'shift_x', 'shift_y', 'shift_z', 'when_in_range', 'when_out_of_range']);
const NUMBER_FIELDS = new Set(['xz_scale', 'y_scale', 'min', 'max', 'min_inclusive', 'max_exclusive']);
// References outside the generated set, all read in the client jar or Terralith's jar.
const VANILLA_NOISES = ['minecraft:temperature', 'minecraft:vegetation', 'minecraft:ridge', 'minecraft:erosion', 'minecraft:continentalness'];
const EXTERNAL_DF = new Set(['minecraft:shift_x', 'minecraft:shift_z', 'minecraft:overworld/continents']);
const TARGETS = new Set(FIELD_NAMES);
// Not allowed in the permanent copy: lithostitched:mix crashed C2ME's density function compiler (2026-11-20), and
// the permanent copy is PC, router wraps only.
const PERM_FORBIDDEN_TYPES = new Set(['lithostitched:mix']);

// Checks a set of files written under the current names (useNames): the test variants' by default.
function check(files) { // files: Map rel -> text
  const problems = [];
  const bad = (rel, msg) => problems.push(`${rel}: ${msg}`);
  const parsed = new Map();
  const allowed = NAMES.permanent ? PERM_ALLOWED_PATHS : ALLOWED_PATHS;
  const NOISES = new Set([...VANILLA_NOISES, NOISE_ID]);
  for (const [rel, text] of files) {
    if (!allowed.some((re) => re.test(rel))) bad(rel, `outside the ${NAMES.label} paths`);
    try { parsed.set(rel, JSON.parse(text)); } catch (e) { bad(rel, `does not parse: ${e.message}`); }
  }
  const generated = new Set();
  const dfRe = new RegExp('^' + reEscape(NAMES.dfDir) + '([a-z0-9_]+)\\.json$');
  for (const rel of parsed.keys()) {
    const m = dfRe.exec(rel);
    if (m) generated.add(df(m[1]));
  }
  if (!parsed.has(NOISE_PATH)) problems.push(`${NOISE_PATH}: missing`);
  if (!generated.has(df('s'))) problems.push(`${dfPath('s')}: missing`);
  const edges = new Map(); // generated DF -> referenced generated DFs
  const used = new Set();
  const targets = new Map();

  const walkDf = (rel, v, where, ctx) => {
    if (typeof v === 'number') return;
    if (typeof v === 'string') {
      if (v.startsWith(DF_PREFIX)) {
        if (!generated.has(v)) bad(rel, `${where}: ${v} is not a generated file`);
        used.add(v);
        if (ctx.self) edges.get(ctx.self).add(v);
      } else if (v.startsWith('faetouched:')) bad(rel, `${where}: ${v} is not a ${NAMES.label} density function`);
      else if (!EXTERNAL_DF.has(v)) bad(rel, `${where}: unknown density function ${v}`);
      return;
    }
    if (!v || typeof v !== 'object' || Array.isArray(v)) { bad(rel, `${where}: not a density function`); return; }
    const fields = DF_TYPES[v.type];
    if (!fields) { bad(rel, `${where}: unknown type ${v.type}`); return; }
    if (NAMES.permanent && PERM_FORBIDDEN_TYPES.has(v.type)) bad(rel, `${where}: ${v.type} is not allowed in the permanent copy (vanilla types only, besides wrapped_marker)`);
    for (const k of Object.keys(v)) if (k !== 'type' && !fields.includes(k)) bad(rel, `${where}: ${v.type} has no field ${k}`);
    for (const k of fields) if (!(k in v)) bad(rel, `${where}: ${v.type} lacks ${k}`);
    if (v.type === 'lithostitched:wrapped_marker') {
      if (!ctx.wrapper) bad(rel, `${where}: wrapped_marker outside a wrapper`);
      ctx.markers++;
    }
    if (v.type === 'minecraft:shifted_noise') {
      if (!NOISES.has(v.noise)) bad(rel, `${where}.noise: unknown noise ${v.noise}`);
      if (v.noise === NOISE_ID && !parsed.has(NOISE_PATH)) bad(rel, `${where}.noise: ${NOISE_ID} has no file`);
    }
    if (v.type === 'minecraft:range_choice' && typeof v.min_inclusive === 'number' && !(v.min_inclusive < v.max_exclusive)) bad(rel, `${where}: empty range`);
    if (v.type === 'minecraft:clamp' && !(v.min <= v.max)) bad(rel, `${where}: clamp min above max`);
    for (const k of fields) {
      if (NUMBER_FIELDS.has(k) && typeof v[k] !== 'number') bad(rel, `${where}.${k}: not a number`);
      if (DF_FIELDS.has(k) && k in v) walkDf(rel, v[k], `${where}.${k}`, ctx);
    }
    if (v.type === 'minecraft:spline') {
      const s = v.spline;
      if (!s || typeof s !== 'object' || !Array.isArray(s.points) || !s.points.length) { bad(rel, `${where}.spline: needs coordinate and points`); return; }
      for (const k of Object.keys(s)) if (k !== 'coordinate' && k !== 'points') bad(rel, `${where}.spline: no field ${k}`);
      walkDf(rel, s.coordinate, `${where}.spline.coordinate`, ctx);
      let last = -Infinity;
      s.points.forEach((p, i) => {
        const keys = Object.keys(p || {}).sort().join(',');
        if (keys !== 'derivative,location,value' || [p.location, p.value, p.derivative].some((x) => typeof x !== 'number')) { bad(rel, `${where}.points[${i}]: needs numeric location, value, derivative`); return; }
        if (!(p.location > last)) bad(rel, `${where}.points[${i}]: locations must increase`);
        last = p.location;
        if (s.coordinate === df('t_big') && !(p.value >= 1 && p.value <= 1.4143)) bad(rel, `${where}.points[${i}]: compensation ${p.value} outside 1..1.4143`);
      });
    }
  };

  for (const [rel, obj] of parsed) {
    if (rel === NOISE_PATH) {
      if (obj.firstOctave !== -11 || JSON.stringify(obj.amplitudes) !== '[1,1]' || Object.keys(obj).length !== 2) bad(rel, 'expected firstOctave -11 and amplitudes [1, 1] only');
    } else if (rel === REGION_PATH) {
      let original = null;
      try { original = JSON.parse(regionOriginal()); } catch (e) { bad(rel, `cannot compare with Lithostitched's copy: ${e.message}`); }
      if (original) {
        const want = { ...original, frequency: Number(REGION_FREQ_NEW) };
        if (JSON.stringify(sortKeys(obj)) !== JSON.stringify(sortKeys(want))) bad(rel, `differs from Lithostitched's own file by more than frequency ${REGION_FREQ_OLD} -> ${REGION_FREQ_NEW}`);
      }
    } else if (rel.includes('/density_function/')) {
      const self = df(path.basename(rel, '.json'));
      edges.set(self, edges.get(self) || new Set());
      const ctx = { self, wrapper: false, markers: 0 };
      walkDf(rel, obj, 'root', ctx);
    } else if (rel.includes('/worldgen_modifier/')) {
      const keys = Object.keys(obj).sort().join(',');
      if (obj.type === 'lithostitched:wrap_density_function') {
        if (NAMES.permanent) bad(rel, 'wrap_density_function is not part of the permanent copy (PC wraps the router only)');
        if (keys !== 'priority,target_function,type,wrapper_function') bad(rel, `unexpected fields: ${keys}`);
        if (obj.priority !== PRIORITY) bad(rel, `priority ${obj.priority}, not ${PRIORITY}`);
        const field = Object.keys(TERRAIN).find((k) => TERRAIN[k].target === obj.target_function);
        if (!TERRAIN_TARGETS.has(obj.target_function)) bad(rel, `target_function ${obj.target_function} is not one of ${[...TERRAIN_TARGETS].join(', ')}`);
        else if (rel !== modPath(field)) bad(rel, `file name does not match target ${obj.target_function}`);
        if (targets.has(obj.target_function)) bad(rel, `second wrap of ${obj.target_function} (also ${targets.get(obj.target_function)})`);
        targets.set(obj.target_function, rel);
      } else {
      if (keys !== 'dimension,priority,target,type,wrapper_function') bad(rel, `unexpected fields: ${keys}`);
      if (obj.type !== 'lithostitched:wrap_noise_router') bad(rel, `type ${obj.type}, not lithostitched:wrap_noise_router`);
      if (obj.dimension !== 'minecraft:overworld') bad(rel, `dimension ${obj.dimension}`);
      if (obj.priority !== PRIORITY) bad(rel, `priority ${obj.priority}, not ${PRIORITY}`);
      if (!TARGETS.has(obj.target)) bad(rel, `target ${obj.target} is not one of ${[...TARGETS].join(', ')}`);
      else if (rel !== modPath(obj.target)) bad(rel, `file name does not match target ${obj.target}`);
      if (targets.has(obj.target)) bad(rel, `second wrap of ${obj.target} (also ${targets.get(obj.target)})`);
      targets.set(obj.target, rel);
      }
      const ctx = { self: null, wrapper: true, markers: 0 };
      walkDf(rel, obj.wrapper_function, 'wrapper_function', ctx);
      if (!ctx.markers) bad(rel, 'the wrapper never reads the original (no wrapped_marker)');
    }
  }
  // The permanent copy is PC whole: one router wrap for each of its fields.
  if (NAMES.permanent) for (const f of VARIANTS[PERM_VARIANT].fields) if (!targets.has(f)) problems.push(`${modPath(f)}: missing (${PERM_VARIANT} wraps ${f})`);
  // Generated functions must be used (s is read by the survey through its noise) and must not loop.
  for (const g of generated) if (g !== df('s') && !used.has(g)) problems.push(`${g}: generated but never referenced`);
  const state = new Map();
  const visit = (n, trail) => {
    if (state.get(n) === 2) return;
    if (state.get(n) === 1) { problems.push(`reference loop: ${[...trail, n].join(' -> ')}`); return; }
    state.set(n, 1);
    for (const m of edges.get(n) || []) visit(m, [...trail, n]);
    state.set(n, 2);
  };
  for (const n of edges.keys()) visit(n, []);
  return problems;
}

function readTree(dir) {
  const files = new Map();
  const walk = (d) => {
    for (const e of fs.readdirSync(d, { withFileTypes: true })) {
      const full = path.join(d, e.name);
      if (e.isDirectory()) walk(full);
      else files.set(path.relative(dir, full).split(path.sep).join('/'), fs.readFileSync(full, 'utf8'));
    }
  };
  walk(dir);
  return files;
}
function report(problems, what) {
  if (problems.length) {
    console.error(`check failed for ${what}: ${problems.length} problem(s)`);
    for (const p of problems) console.error(`  ${p}`);
    return false;
  }
  console.log(`check passed for ${what}`);
  return true;
}

// ---- TerraBlender region size ------------------------------------------------------------------------
function readRegionSize() {
  const text = fs.readFileSync(TOML, 'utf8');
  const lines = text.split('\n');
  const hits = [];
  lines.forEach((l, i) => { if (/^\s*overworld_region_size\s*=/.test(l)) hits.push(i); });
  if (hits.length !== 1) throw new Error(`${path.relative(root, TOML)}: expected one overworld_region_size line, found ${hits.length}`);
  const i = hits[0];
  const cr = lines[i].endsWith('\r');
  const m = /^(\s*overworld_region_size\s*=\s*)(\d+)(\s*)$/.exec(cr ? lines[i].slice(0, -1) : lines[i]);
  if (!m) throw new Error(`${path.relative(root, TOML)}: cannot read "${lines[i].trim()}"`);
  return { lines, i, cr, m, value: Number(m[2]) };
}
function writeRegionSize(value) {
  const r = readRegionSize();
  r.lines[r.i] = r.m[1] + value + r.m[3] + (r.cr ? '\r' : '');
  fs.writeFileSync(TOML, r.lines.join('\n'));
}

// ---- Install / uninstall ---------------------------------------------------------------------------
function existingSizeTest() {
  const found = [];
  const base = path.join(KUBEJS, 'data', 'faetouched');
  const walk = (d) => {
    if (!fs.existsSync(d)) return;
    for (const e of fs.readdirSync(d, { withFileTypes: true })) {
      const full = path.join(d, e.name);
      if (e.name.startsWith('size_test')) found.push(path.relative(root, full));
      else if (e.isDirectory()) walk(full);
    }
  };
  walk(base);
  if (fs.existsSync(path.join(KUBEJS, REGION_PATH))) found.push(path.relative(root, path.join(KUBEJS, REGION_PATH)));
  return found;
}
// The permanent copy's files on disk, as paths relative to minecraft/kubejs/: `files` at the permanent paths, and
// `others`, anything else in the permanent density function folder (which only build.js --permanent writes).
function permanentPresent() {
  const files = [];
  const others = [];
  if (fs.existsSync(path.join(KUBEJS, PERM_NAMES.noisePath))) files.push(PERM_NAMES.noisePath);
  const dfDir = path.join(KUBEJS, PERM_NAMES.dfDir);
  if (fs.existsSync(dfDir)) {
    for (const e of fs.readdirSync(dfDir, { withFileTypes: true })) {
      const rel = PERM_NAMES.dfDir + e.name;
      if (e.isFile() && PERM_ALLOWED_PATHS.some((re) => re.test(rel))) files.push(rel);
      else others.push(rel + (e.isDirectory() ? '/' : ''));
    }
  }
  for (const f of FIELD_NAMES) {
    const rel = `${PERM_NAMES.modPrefix}${f}.json`;
    if (fs.existsSync(path.join(KUBEJS, rel))) files.push(rel);
  }
  return { files: files.sort(), others: others.sort() };
}
function install(opt) {
  if (fs.existsSync(MANIFEST)) throw new Error(`a variant is already installed (${path.relative(root, MANIFEST)}): --uninstall first`);
  const present = existingSizeTest();
  if (present.length) throw new Error(`size_test files already exist, not from a manifest: ${present.join(', ')}`);
  // A test variant with fields would wrap the same router targets as the permanent copy: two wraps of one target.
  const perm = permanentPresent();
  if (VARIANTS[opt.variant].fields.length && perm.files.length) {
    throw new Error(`the permanent size field is in the pack (${perm.files.length} files, e.g. ${perm.files[0]}), and ${opt.variant} wraps ${VARIANTS[opt.variant].fields.join(', ')} again: ` +
      'two wraps of one target. Only W0 and W1 install beside it; to test a variant with fields, take the permanent copy out first (build.js --permanent --remove) and put it back after.');
  }
  const files = build(opt.variant, opt);
  if (!report(check(files), `variant ${opt.variant}`)) throw new Error('not installed');
  const v = VARIANTS[opt.variant];
  let toml = null;
  if (v.region) {
    const r = readRegionSize();
    toml = { file: path.relative(root, TOML).split(path.sep).join('/'), original: r.value, set: REGION_SIZE_NEW, lineEnding: r.cr ? 'CRLF' : 'LF' };
  }
  // Folders the install creates, deepest last, so uninstall can recycle the empty ones.
  const dirs = [];
  for (const rel of files.keys()) {
    let d = path.dirname(path.join(KUBEJS, rel));
    const chain = [];
    while (d.startsWith(KUBEJS) && d !== KUBEJS && !fs.existsSync(d)) { chain.unshift(d); d = path.dirname(d); }
    for (const c of chain) if (!dirs.includes(c)) dirs.push(c);
  }
  const rel = (p) => path.relative(root, p).split(path.sep).join('/');
  const manifest = { variant: opt.variant, scale: opt.scale, sbig: opt.sbig, w: opt.w, regionFreq: opt.regionFreq, at: new Date().toISOString(),
    files: [...files.keys()].map((f) => rel(path.join(KUBEJS, f))), dirs: dirs.map(rel), terrablender: toml };
  fs.writeFileSync(MANIFEST, JSON.stringify(manifest, null, 2) + '\n'); // first, so a half-done install can be undone
  for (const [f, text] of files) {
    const full = path.join(KUBEJS, f);
    fs.mkdirSync(path.dirname(full), { recursive: true });
    fs.writeFileSync(full, text, { flag: 'wx' });
  }
  if (toml && toml.original !== toml.set) writeRegionSize(toml.set);
  console.log(`installed ${opt.variant} (scale ${opt.scale}, sbig ${opt.sbig}, w ${opt.w}, region frequency ${opt.regionFreq}): ${files.size} files${toml ? `, TerraBlender overworld_region_size ${toml.original} -> ${toml.set}` : ''}; manifest ${rel(MANIFEST)}`);
}
function recycle(paths) {
  if (!paths.length) return;
  const r = spawnSync('powershell', ['-NoProfile', '-ExecutionPolicy', 'Bypass', '-File', RECYCLE, ...paths], { encoding: 'utf8' });
  if (r.status !== 0) throw new Error(`recycle.ps1 failed (exit ${r.status}): ${(r.stderr || r.stdout || '').trim()}`);
  process.stdout.write(r.stdout);
}
function uninstall() {
  if (!fs.existsSync(MANIFEST)) throw new Error(`nothing installed (no ${path.relative(root, MANIFEST)})`);
  const m = JSON.parse(fs.readFileSync(MANIFEST, 'utf8'));
  for (const f of m.files) {
    const ok = ALLOWED_PATHS.some((re) => re.test(path.relative(KUBEJS, path.join(root, f)).split(path.sep).join('/')));
    if (!ok) throw new Error(`manifest lists ${f}, outside the size_test paths: not touching anything`);
  }
  // Folders too, checked before anything is recycled: only folders under minecraft/kubejs/data that hold
  // a listed file are ever considered.
  for (const d of m.dirs || []) {
    const full = path.join(root, d);
    if (!full.startsWith(path.join(KUBEJS, 'data')) || !m.files.some((f) => path.join(root, f).startsWith(full + path.sep))) throw new Error(`manifest lists folder ${d}, which holds none of its files: not touching anything`);
  }
  const present = m.files.filter((f) => fs.existsSync(path.join(root, f)));
  const missing = m.files.filter((f) => !present.includes(f));
  if (missing.length) console.log(`already gone: ${missing.join(', ')}`);
  recycle(present.map((f) => path.join(root, f)));
  const emptyDirs = [];
  for (const d of [...(m.dirs || [])].sort((a, b) => b.length - a.length)) { // deepest first
    const full = path.join(root, d);
    if (fs.existsSync(full) && fs.readdirSync(full).every((e) => emptyDirs.includes(path.join(full, e)))) emptyDirs.push(full);
  }
  // Recycling the outermost empty folder takes its empty children with it.
  const outer = emptyDirs.filter((d) => !emptyDirs.some((o) => o !== d && d.startsWith(o + path.sep)));
  recycle(outer);
  if (m.terrablender) {
    const now = readRegionSize().value;
    if (now === m.terrablender.set) { writeRegionSize(m.terrablender.original); console.log(`TerraBlender overworld_region_size ${now} -> ${m.terrablender.original}`); }
    else if (now !== m.terrablender.original) console.log(`TerraBlender overworld_region_size is ${now}, not the ${m.terrablender.set} the install set: left as it is (the original was ${m.terrablender.original})`);
  }
  recycle([MANIFEST]);
  console.log(`uninstalled ${m.variant}`);
}

// ---- Permanent copy (--permanent) ------------------------------------------------------------------------
function permanentBuild(opt) {
  useNames(PERM_NAMES);
  const files = build(PERM_VARIANT, opt);
  for (const rel of files.keys()) if (!PERM_ALLOWED_PATHS.some((re) => re.test(rel))) throw new Error(`internal: ${rel} is outside the permanent paths`);
  return files;
}
function refuseWhileTesting(what) {
  if (fs.existsSync(MANIFEST)) throw new Error(`a test variant is installed (${path.relative(root, MANIFEST)}): --uninstall it before ${what}`);
  const stray = existingSizeTest();
  if (stray.length) throw new Error(`size_test files exist (${stray.join(', ')}): take them out before ${what}`);
}
function permanentWrite(opt) {
  refuseWhileTesting('writing the permanent copy');
  const files = permanentBuild(opt);
  if (!report(check(files), `${PERM_VARIANT} --permanent (in memory)`)) throw new Error('nothing written');
  const present = permanentPresent();
  if (present.others.length) throw new Error(`${PERM_NAMES.dfDir} holds files build.js does not write: ${present.others.join(', ')}`);
  if (present.files.length) {
    const differ = present.files.filter((f) => !files.has(f) || fs.readFileSync(path.join(KUBEJS, f), 'utf8') !== files.get(f));
    const missing = [...files.keys()].filter((f) => !present.files.includes(f));
    if (differ.length || missing.length) {
      throw new Error(`permanent files already exist and differ from what it would write (${[...differ.map((f) => 'differs: ' + f), ...missing.map((f) => 'missing: ' + f)].join(', ')}): ` +
        'take them out with --permanent --remove first');
    }
    console.log(`the permanent copy is already in place: ${files.size} files, identical`);
  } else {
    for (const [f, text] of files) {
      const full = path.join(KUBEJS, f);
      fs.mkdirSync(path.dirname(full), { recursive: true });
      fs.writeFileSync(full, text, { flag: 'wx' });
    }
    console.log(`wrote ${PERM_VARIANT} permanently (scale ${opt.scale}, sbig ${opt.sbig}, w ${opt.w}; no region override): ${files.size} files under minecraft/kubejs/`);
    for (const f of files.keys()) console.log(`  ${f}`);
  }
  const before = readRegionSize().value;
  if (before !== REGION_SIZE_NEW) { writeRegionSize(REGION_SIZE_NEW); console.log(`TerraBlender overworld_region_size ${before} -> ${REGION_SIZE_NEW}`); }
  else console.log(`TerraBlender overworld_region_size already ${REGION_SIZE_NEW}`);
  if (opt.sbig !== 0.155 || opt.w !== 0.1) console.log(`note: sbig ${opt.sbig} and w ${opt.w} are not the tested 0.155 and 0.1: set SIZE_SBIG and SIZE_W in minecraft/kubejs/server_scripts/zz_biome_patches.js to match`);
}
function permanentCheck(opt) {
  useNames(PERM_NAMES);
  const present = permanentPresent();
  const problems = [];
  for (const o of present.others) problems.push(`${o}: in the permanent density function folder, but not a file build.js writes`);
  if (!present.files.length) problems.push('no permanent files on disk (build.js PC --permanent writes them)');
  const files = new Map(present.files.map((f) => [f, fs.readFileSync(path.join(KUBEJS, f), 'utf8')]));
  if (present.files.length) problems.push(...check(files));
  // They must also be exactly what --permanent writes with these thresholds: a hand edit shows up here.
  let want = null;
  if (present.files.length) try { want = permanentBuild(opt); } catch (e) { problems.push(`cannot build ${PERM_VARIANT} to compare: ${e.message}`); }
  if (want) {
    for (const [f, text] of want) {
      if (!files.has(f)) problems.push(`${f}: missing (build.js writes it)`);
      else if (files.get(f) !== text) problems.push(`${f}: differs from what build.js PC --permanent writes with scale ${opt.scale}, sbig ${opt.sbig}, w ${opt.w} (pass the thresholds it was written with)`);
    }
  }
  let size = null;
  try { size = readRegionSize().value; } catch (e) { problems.push(e.message); }
  if (size !== null && size !== REGION_SIZE_NEW) problems.push(`${path.relative(root, TOML)}: overworld_region_size is ${size}, not ${REGION_SIZE_NEW}`);
  if (fs.existsSync(path.join(KUBEJS, REGION_PATH))) {
    console.log(`note: the region override ${REGION_PATH} exists: ${fs.existsSync(MANIFEST) ? 'a test variant\'s (manifest present), not the permanent copy\'s' : 'not from a manifest; the permanent copy writes none, so it is a stray test file'}`);
  }
  if (!report([...new Set(problems)], `the permanent copy (${present.files.length} files)`)) process.exitCode = 1;
}
function permanentRemove(opt) {
  refuseWhileTesting('removing the permanent copy');
  const found = permanentPresent();
  // Only the files --permanent writes (their names don't depend on the thresholds); anything else stays.
  const names = new Set(permanentBuild(opt).keys());
  const present = { files: found.files.filter((f) => names.has(f)), others: [...found.others, ...found.files.filter((f) => !names.has(f))].sort() };
  if (!present.files.length) console.log('no permanent files on disk');
  // Every path is re-checked against the permanent patterns before anything is recycled.
  for (const f of present.files) if (!PERM_ALLOWED_PATHS.some((re) => re.test(f))) throw new Error(`internal: ${f} is outside the permanent paths: not touching anything`);
  recycle(present.files.map((f) => path.join(KUBEJS, f)));
  if (present.others.length) console.log(`left in place (not files build.js writes): ${present.others.join(', ')}`);
  // Folders the permanent copy lives in, deepest first, recycled only when empty.
  const folders = [PERM_NAMES.dfDir, 'data/faetouched/worldgen/density_function/', 'data/faetouched/worldgen/noise/', 'data/faetouched/lithostitched/worldgen_modifier/'];
  for (const d of folders) {
    const full = path.join(KUBEJS, d);
    if (fs.existsSync(full) && !fs.readdirSync(full).length) recycle([full]);
  }
  const now = readRegionSize().value;
  if (now === REGION_SIZE_NEW) { writeRegionSize(REGION_SIZE_BEFORE_PERMANENT); console.log(`TerraBlender overworld_region_size ${now} -> ${REGION_SIZE_BEFORE_PERMANENT}`); }
  else console.log(`TerraBlender overworld_region_size is ${now}, not ${REGION_SIZE_NEW}: left as it is`);
  console.log(`removed the permanent copy (${present.files.length} files)`);
}

// ---- Main ------------------------------------------------------------------------------------------
function main() {
  const opt = parseArgs(process.argv.slice(2));
  if (opt.permanent) {
    if (opt.remove) return permanentRemove(opt);
    if (opt.check) return permanentCheck(opt);
    return permanentWrite(opt);
  }
  if (opt.uninstall) return uninstall();
  if (opt.install) return install(opt);
  if (opt.out) {
    if (opt.variant) {
      if (fs.existsSync(opt.out) && fs.readdirSync(opt.out).length) throw new Error(`${opt.out} is not empty`);
      const files = build(opt.variant, opt);
      for (const [f, text] of files) {
        const full = path.join(opt.out, f);
        fs.mkdirSync(path.dirname(full), { recursive: true });
        fs.writeFileSync(full, text);
      }
      console.log(`wrote ${opt.variant} (scale ${opt.scale}, sbig ${opt.sbig}, w ${opt.w}): ${files.size} files to ${opt.out}`);
    }
    if (opt.check && !report(check(readTree(opt.out)), opt.out)) process.exitCode = 1;
    return;
  }
  if (!report(check(build(opt.variant, opt)), `variant ${opt.variant} (in memory)`)) process.exitCode = 1;
}

// Run directly, it is the CLI above; required (by run-variant.js), it only exports what that script needs.
if (require.main === module) {
  try { main(); } catch (e) { console.error(e.message); process.exit(1); }
}
module.exports = { VARIANTS, REGION_SIZE_NEW, permanentPresent };
