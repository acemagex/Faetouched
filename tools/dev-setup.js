#!/usr/bin/env node
// Contributor / developer Prism Launcher bootstrap for Faetouched.
//
// Turns a fresh git clone of acemagex/Faetouched into a complete, launchable
// Prism Launcher dev instance — downloading every enabled third-party mod jar
// from minecraft/mods/.index/*.pw.toml (via packwiz-installer-bootstrap in
// mods-only mode, so local kubejs/ and config/ edits are NEVER overwritten),
// building and installing Faetouched Fixes and all active suite/ mods via
// Gradle (JDK 21), and creating a starter instance.cfg if missing. It also turns on the commit checks (.githooks),
// which a fresh clone has but does not use.
//
// Usage:
//   node tools/dev-setup.js [options]
//
// Options:
//   --java <path>       JDK 21 folder (or java binary) for building fixes/ & suite/
//   --skip-mods         Skip syncing third-party mods (only rebuild & install custom jars)
//   --skip-build        Skip building fixes/ & suite/ jars (only sync third-party mods)
//   --offline           Skip CurseForge -> Modrinth SHA-1 lookups
//   --gui               Show packwiz-installer's GUI window (for manual CurseForge prompts)
//   --dry-run           Print the setup plan without downloading, building, or writing files
//   --allow-worktree    Allow running inside a linked git worktree (.tasks/...)
//   --name <title>      Instance name if creating a new instance.cfg (default: "Faetouched (dev)")
//   --help, -h          Print this usage text
'use strict';

const fs = require('fs');
const { tempDir } = require('./temp.js');
const os = require('os');
const path = require('path');
const crypto = require('crypto');
const { pathToFileURL } = require('url');
const { spawnSync } = require('child_process');

const testpack = require('./testpack.js');
const fixes = require('./fixes.js');
const { VARIABLE: PRISM_VARIABLE, prismData } = require('./prism-data.js');
const suite = require('./suite.js');
const { refuseIfGameRunning } = require('./game-guard.js');

const ROOT = path.resolve(__dirname, '..');
const EXE = process.platform === 'win32' ? '.exe' : '';

const BOOTSTRAP_VERSION = 'v0.0.3';
const BOOTSTRAP_URL = `https://github.com/packwiz/packwiz-installer-bootstrap/releases/download/${BOOTSTRAP_VERSION}/packwiz-installer-bootstrap.jar`;
const BOOTSTRAP_SHA256 = 'a8fbb24dc604278e97f4688e82d3d91a318b98efc08d5dbfcbcbcab6443d116c';
const BOOTSTRAP_JAR = 'packwiz-installer-bootstrap.jar';
const INSTALLER_JAR = 'packwiz-installer.jar';

function usage() {
  console.log([
    'Usage: node tools/dev-setup.js [options]',
    '',
    'Turns a clone of acemagex/Faetouched into a launchable Prism Launcher dev instance:',
    '  1. Downloads/syncs all enabled third-party mods from minecraft/mods/.index/*.pw.toml',
    '     (mods-only packwiz sync — never touches config/, kubejs/, saves/, or local edits).',
    '  2. Builds Faetouched Fixes (fixes/) and all active suite/ mods with JDK 21 and installs',
    '     the 9 jars into minecraft/mods/ without dirtying tracked manifests.',
    '  3. Creates a starter instance.cfg (if absent) with no auto-updater PreLaunchCommand.',
    '  4. Verifies every enabled mod in reference/modlist.csv is present in minecraft/mods/.',
    '',
    'Options:',
    '  --java <path>       Path to a JDK 21 home (or java binary)',
    '  --skip-mods         Skip syncing third-party mod jars',
    '  --skip-build        Skip building and installing fixes/ and suite/ jars',
    '  --offline           Skip CurseForge -> Modrinth SHA-1 lookups',
    '  --gui               Run packwiz-installer with a GUI window (manual CF download fallback)',
    '  --dry-run           Show what would be done without writing anything',
    '  --allow-worktree    Allow running inside a linked git worktree (.tasks/...)',
    '  --name <title>      Prism instance name when creating instance.cfg (default: "Faetouched (dev)")',
    '  --help, -h          Show this help message',
  ].join('\n'));
}

function parseArgs(argv) {
  const opts = {
    java: null,
    skipMods: false,
    skipBuild: false,
    offline: false,
    gui: false,
    dryRun: false,
    allowWorktree: false,
    name: 'Faetouched (dev)',
    help: false,
  };
  for (let i = 0; i < argv.length; i++) {
    const a = argv[i];
    if (a === '--help' || a === '-h') opts.help = true;
    else if (a === '--skip-mods') opts.skipMods = true;
    else if (a === '--skip-build') opts.skipBuild = true;
    else if (a === '--offline') opts.offline = true;
    else if (a === '--gui') opts.gui = true;
    else if (a === '--dry-run') opts.dryRun = true;
    else if (a === '--allow-worktree') opts.allowWorktree = true;
    else if (a === '--java' && i + 1 < argv.length) opts.java = argv[++i];
    else if (a === '--name' && i + 1 < argv.length) opts.name = argv[++i];
    else throw new Error(`unknown option: ${a} (run with --help for options)`);
  }
  return opts;
}

function sha256(buf) {
  return crypto.createHash('sha256').update(buf).digest('hex');
}

function readProps(file) {
  const out = {};
  for (const line of fs.readFileSync(file, 'utf8').split(/\r?\n/)) {
    const m = /^\s*([\w.]+)\s*=\s*(.*?)\s*$/.exec(line);
    if (m && !line.trim().startsWith('#')) out[m[1]] = m[2];
  }
  return out;
}

function isLinkedWorktree(root = ROOT) {
  const dir = spawnSync('git', ['rev-parse', '--path-format=absolute', '--git-dir'], { cwd: root, encoding: 'utf8' });
  const common = spawnSync('git', ['rev-parse', '--path-format=absolute', '--git-common-dir'], { cwd: root, encoding: 'utf8' });
  if (dir.status !== 0 || common.status !== 0) return false;
  return path.resolve(dir.stdout.trim()) !== path.resolve(common.stdout.trim());
}

// ---------- Java / JDK 21 discovery (cross-platform) ----------

function javaMajor(javaExe) {
  const r = spawnSync(javaExe, ['-version'], { encoding: 'utf8' });
  if (r.status !== 0) return 0;
  const m = /version "(\d+)/.exec((r.stderr || '') + '\n' + (r.stdout || ''));
  return m ? Number(m[1]) : 0;
}

function javaHomeFromPath(env = process.env) {
  const r = spawnSync('java', ['-XshowSettings:properties', '-version'], { encoding: 'utf8', env });
  const text = (r.stderr || '') + '\n' + (r.stdout || '');
  const m = /^\s*java\.home\s*=\s*(.+)$/m.exec(text);
  return m ? m[1].trim() : null;
}

function listSubdirs(dir) {
  try {
    return fs.readdirSync(dir, { withFileTypes: true })
      .filter((e) => e.isDirectory())
      .map((e) => path.join(dir, e.name));
  } catch {
    return [];
  }
}

function normalizeJavaHome(p) {
  return path.resolve(p).replace(/[\\/]bin[\\/]javaw?(\.exe)?$/i, '');
}

function discoverJavaCandidates({
  given = null,
  root = ROOT,
  env = process.env,
  platform = process.platform,
  homedir = os.homedir(),
  pathJavaHome = undefined,
} = {}) {
  const homes = [];
  const add = (p) => {
    if (!p) return;
    const norm = normalizeJavaHome(p);
    if (!homes.includes(norm)) homes.push(norm);
  };

  if (given) {
    add(given);
    return homes;
  }

  if (env.JAVA_HOME) add(env.JAVA_HOME);

  const cfgPath = path.join(root, 'instance.cfg');
  if (fs.existsSync(cfgPath)) {
    const m = /^JavaPath=(.+)$/m.exec(fs.readFileSync(cfgPath, 'utf8'));
    if (m) add(m[1].trim());
  }

  const fromPath = pathJavaHome !== undefined ? pathJavaHome : javaHomeFromPath(env);
  if (fromPath) add(fromPath);

  // Portable Prism Launcher install: <prism>/instances/<this-repo> -> <prism>/java/*
  for (const d of listSubdirs(path.join(path.dirname(path.dirname(path.resolve(root))), 'java'))) {
    add(path.join(d, 'Contents', 'Home'));
    add(d);
  }

  // Wherever Prism's own variable says its data is, on any system.
  if (env[PRISM_VARIABLE]) {
    for (const d of listSubdirs(path.join(prismData({ env, platform, home: homedir }).dir, 'java'))) {
      add(path.join(d, 'Contents', 'Home'));
      add(d);
    }
  }

  if (platform === 'win32') {
    for (const base of [
      env.APPDATA && path.join(env.APPDATA, 'PrismLauncher', 'java'), // prism-data: ok, after the variable above
      env.LOCALAPPDATA && path.join(env.LOCALAPPDATA, 'PrismLauncher', 'java'),
    ]) {
      if (base) for (const d of listSubdirs(base)) add(d);
    }
    const pf = env.ProgramFiles || 'C:\\Program Files';
    for (const vendor of ['Eclipse Adoptium', 'Microsoft', 'Java', 'Zulu', 'BellSoft', 'Temurin', 'Amazon Corretto']) {
      for (const d of listSubdirs(path.join(pf, vendor))) add(d);
    }
  } else if (platform === 'darwin') {
    for (const d of listSubdirs(path.join(homedir, 'Library', 'Application Support', 'PrismLauncher', 'java'))) {
      add(path.join(d, 'Contents', 'Home'));
      add(d);
    }
    for (const base of ['/Library/Java/JavaVirtualMachines', path.join(homedir, 'Library', 'Java', 'JavaVirtualMachines')]) {
      for (const d of listSubdirs(base)) add(path.join(d, 'Contents', 'Home'));
    }
  } else {
    for (const base of [
      path.join(homedir, '.local', 'share', 'PrismLauncher', 'java'),
      path.join(homedir, '.var', 'app', 'org.prismlauncher.PrismLauncher', 'data', 'PrismLauncher', 'java'),
      '/usr/lib/jvm',
      path.join(homedir, '.sdkman', 'candidates', 'java'),
    ]) {
      for (const d of listSubdirs(base)) add(d);
    }
  }

  return homes;
}

function inspectJavaHome(home) {
  const java = path.join(home, 'bin', 'java' + EXE);
  const javac = path.join(home, 'bin', 'javac' + EXE);
  const hasJava = fs.existsSync(java);
  const hasJavac = fs.existsSync(javac);
  const major = hasJava ? javaMajor(java) : 0;
  return { home, java, javac, hasJava, hasJavac, major };
}

function findJdk21(opts = {}) {
  const candidates = discoverJavaCandidates(opts);
  const tried = [];
  for (const h of candidates) {
    const info = inspectJavaHome(h);
    tried.push(`${h} (${info.major ? `Java ${info.major}` : 'no java'}${info.hasJavac ? '' : ', no javac'})`);
    if (info.major === 21 && info.hasJavac) return info;
  }
  const installTip = process.platform === 'win32'
    ? 'Install Temurin 21 (e.g. `winget install EclipseAdoptium.Temurin.21.JDK` or via Prism Launcher -> Settings -> Java -> Download)'
    : process.platform === 'darwin'
      ? 'Install Temurin 21 (e.g. `brew install --cask temurin@21` or via Prism Launcher -> Settings -> Java -> Download)'
      : 'Install OpenJDK 21 (e.g. `sudo apt install openjdk-21-jdk` or via Prism Launcher -> Settings -> Java -> Download)';
  throw new Error(
    `no JDK 21 with javac found (required by fixes/ and suite/ Gradle toolchains); tried ${tried.join(', ') || 'nothing'}.\n`
    + `  ${installTip}, or pass --java <path-to-jdk-21>.`
  );
}

function findAnyJava(opts = {}) {
  const candidates = discoverJavaCandidates(opts);
  for (const h of candidates) {
    const info = inspectJavaHome(h);
    if (info.hasJava && info.major === 21) return info;
  }
  for (const h of candidates) {
    const info = inspectJavaHome(h);
    if (info.hasJava && info.major >= 17) return info;
  }
  for (const h of candidates) {
    const info = inspectJavaHome(h);
    if (info.hasJava && info.major > 0) return info;
  }
  throw new Error('no Java runtime found to run packwiz-installer-bootstrap. Install Java 21 or pass --java <path>.');
}

// ---------- manifest & mods-only packwiz builder ----------

function readEnabledMods(root = ROOT) {
  const csvPath = path.join(root, 'reference', 'modlist.csv');
  const lines = fs.readFileSync(csvPath, 'utf8').replace(/^\uFEFF/, '').split(/\r?\n/).filter(Boolean);
  const head = testpack.parseCsvLine(lines[0]);
  const col = (k) => {
    const i = head.indexOf(k);
    if (i < 0) throw new Error(`reference/modlist.csv has no "${k}" column`);
    return i;
  };
  const fileCol = col('file');
  const enCol = col('enabled');
  const enabled = new Set();
  const disabled = new Set();
  for (const line of lines.slice(1)) {
    const r = testpack.parseCsvLine(line);
    const bare = r[fileCol].replace(/\.disabled$/, '');
    (r[enCol] === 'True' ? enabled : disabled).add(bare);
  }
  const fixesJars = [...enabled].filter((f) => fixes.isFixesJar(f));
  const suiteJars = [...enabled].filter((f) => Boolean(suite.suiteModOfJar(f)));
  const thirdParty = [...enabled].filter((f) => !fixes.isFixesJar(f) && !suite.suiteModOfJar(f));
  return { enabled, disabled, fixesJars, suiteJars, thirdParty };
}

function readMmcVersions(root = ROOT) {
  const mmc = JSON.parse(fs.readFileSync(path.join(root, 'mmc-pack.json'), 'utf8'));
  const comp = (uid) => (mmc.components.find((c) => c.uid === uid) || {}).version;
  const minecraft = comp('net.minecraft');
  const neoforge = comp('net.neoforged');
  if (!minecraft || !neoforge) throw new Error('mmc-pack.json is missing net.minecraft or net.neoforged version');
  return { minecraft, neoforge };
}

function readMemoryMb(root = ROOT) {
  const cfgPath = path.join(root, 'tools', 'testpack.json');
  if (!fs.existsSync(cfgPath)) return 10240;
  try {
    const cfg = JSON.parse(fs.readFileSync(cfgPath, 'utf8'));
    return Number(cfg.memoryMb) || 10240;
  } catch {
    return 10240;
  }
}

function collectThirdPartyMetafiles(root, enabledThirdParty, disabled) {
  const indexDir = path.join(root, 'minecraft', 'mods', '.index');
  if (!fs.existsSync(indexDir)) throw new Error(`${indexDir} is missing`);
  const enabledSet = new Set(enabledThirdParty);
  const disabledSet = new Set(disabled);
  const metas = [];
  const seenFiles = new Set();
  for (const name of fs.readdirSync(indexDir).sort()) {
    if (!name.endsWith('.pw.toml')) continue;
    const raw = fs.readFileSync(path.join(indexDir, name), 'utf8');
    const meta = testpack.parseToml(raw);
    if (disabledSet.has(meta.filename)) continue;
    if (!enabledSet.has(meta.filename)) {
      throw new Error(`minecraft/mods/.index/${name}: ${meta.filename} is not enabled in reference/modlist.csv`);
    }
    metas.push({ file: name, meta });
    seenFiles.add(meta.filename);
  }
  const missing = [...enabledSet].filter((f) => !seenFiles.has(f));
  if (missing.length) {
    throw new Error(`enabled third-party jar(s) missing .pw.toml metadata in minecraft/mods/.index/: ${missing.join(', ')}`);
  }
  return metas;
}

// Builds an in-memory mods-only packwiz bundle (pack.toml, index.toml, mods/*.pw.toml).
// Intentionally omits config/, kubejs/, and custom jars so packwiz-installer never touches
// tracked pack files or locally built suite/fixes jars.
function buildModsOnlyPack({ minecraft, neoforge, metas, swaps = new Map() }) {
  const files = [];
  for (const { file, meta } of metas) {
    const swap = swaps.get(file) || null;
    files.push({
      path: 'mods/' + file,
      data: Buffer.from(testpack.metafile(meta, swap), 'utf8'),
      metafile: true,
      name: meta.name,
    });
  }
  const indexData = Buffer.from(testpack.indexToml(files), 'utf8');
  const packData = Buffer.from(testpack.packToml({
    name: 'Faetouched (dev mods)',
    author: 'acemagex',
    version: 'dev-mods-sync',
    indexData,
    minecraft,
    neoforge,
  }), 'utf8');
  return { packData, indexData, files };
}

function devInstanceCfg({ instanceName = 'Faetouched (dev)', memoryMb = 10240 } = {}) {
  // No PreLaunchCommand: contributors edit kubejs/, config/, and suite/ directly without
  // packwiz overwriting their files on launch.
  return [
    '[General]',
    'ConfigVersion=1.3',
    'InstanceType=OneSix',
    `name=${instanceName}`,
    'iconKey=default',
    'OverrideMemory=true',
    `MaxMemAlloc=${memoryMb}`,
    'MinMemAlloc=512',
    'AutomaticJava=true',
    '',
  ].join('\r\n');
}

// ---------- bootstrap download & execution ----------

async function ensureBootstrapJar(cacheDir) {
  fs.mkdirSync(cacheDir, { recursive: true });
  const jarPath = path.join(cacheDir, BOOTSTRAP_JAR);
  if (fs.existsSync(jarPath)) {
    const actual = sha256(fs.readFileSync(jarPath));
    if (actual === BOOTSTRAP_SHA256) return jarPath;
    console.log(`dev-setup: cached ${BOOTSTRAP_JAR} hash mismatch (${actual}), re-downloading...`);
  }
  console.log(`dev-setup: downloading ${BOOTSTRAP_JAR} (${BOOTSTRAP_VERSION})...`);
  const res = await fetch(BOOTSTRAP_URL, { headers: { 'User-Agent': 'faetouched-dev-setup/1.0' } });
  if (!res.ok) throw new Error(`failed to download ${BOOTSTRAP_URL}: HTTP ${res.status}`);
  const buf = Buffer.from(await res.arrayBuffer());
  const actual = sha256(buf);
  if (actual !== BOOTSTRAP_SHA256) {
    throw new Error(`SHA-256 verification failed for ${BOOTSTRAP_JAR}: got ${actual}, expected ${BOOTSTRAP_SHA256}`);
  }
  const tmp = jarPath + '.tmp';
  fs.writeFileSync(tmp, buf);
  fs.renameSync(tmp, jarPath);
  return jarPath;
}

async function resolveModrinthSwaps(metas, offline) {
  const swaps = new Map();
  const swappedNames = [];
  const cfOnly = [];
  for (const { file, meta } of metas) {
    if (meta.download && meta.download.mode === 'metadata:curseforge') {
      let swap = null;
      if (!offline && meta.download['hash-format'] === 'sha1') {
        swap = await testpack.modrinthBySha1(meta.download.hash);
      }
      if (swap) {
        swaps.set(file, swap);
        swappedNames.push(meta.name);
      } else {
        cfOnly.push(`${meta.name} (${meta.filename})`);
      }
    }
  }
  return { swaps, swappedNames, cfOnly };
}

function syncThirdPartyMods({ root, javaExe, bootstrapJar, cacheDir, bundle, gui }) {
  const tmpDir = tempDir('faetouched-dev-mods-');
  try {
    fs.writeFileSync(path.join(tmpDir, 'pack.toml'), bundle.packData);
    fs.writeFileSync(path.join(tmpDir, 'index.toml'), bundle.indexData);
    for (const f of bundle.files) {
      const dest = path.join(tmpDir, ...f.path.split('/'));
      fs.mkdirSync(path.dirname(dest), { recursive: true });
      fs.writeFileSync(dest, f.data);
    }
    const packUrl = pathToFileURL(path.join(tmpDir, 'pack.toml')).href;
    const installerJar = path.join(cacheDir, INSTALLER_JAR);
    const args = ['-jar', bootstrapJar, '--bootstrap-main-jar', installerJar];
    if (!gui) args.push('-g');
    args.push(packUrl);

    const mcDir = path.join(root, 'minecraft');
    fs.mkdirSync(path.join(mcDir, 'mods'), { recursive: true });
    console.log(`dev-setup: syncing ${bundle.files.length} third-party mods into minecraft/mods/ (${gui ? 'GUI' : 'headless'})...`);
    const r = spawnSync(javaExe, args, { cwd: mcDir, stdio: 'inherit' });
    if (r.status !== 0) {
      throw new Error(
        `packwiz-installer exited with code ${r.status}.\n`
        + '  If a CurseForge mod blocked third-party API downloads, re-run with `--gui` (opens packwiz\'s\n'
        + '  download prompt), or place the reported jar into minecraft/mods/ and re-run `node tools/dev-setup.js`.'
      );
    }
  } finally {
    fs.rmSync(tmpDir, { recursive: true, force: true });
  }
}

// ---------- custom jar build & install (cross-platform, zero manifest churn) ----------

function removeOldJars(files, root) {
  if (!files.length) return;
  const recycleScript = path.join(root, 'tools', 'recycle.ps1');
  if (process.platform === 'win32' && fs.existsSync(recycleScript)) {
    const r = spawnSync('powershell', ['-NoProfile', '-ExecutionPolicy', 'Bypass', '-File', recycleScript, ...files], { stdio: 'inherit' });
    if (r.status === 0) return;
  }
  for (const f of files) fs.rmSync(f, { force: true });
}

function runNodeTool(root, scriptRel, args) {
  const r = spawnSync(process.execPath, [path.join(root, scriptRel), ...args], { cwd: root, stdio: 'inherit' });
  if (r.status !== 0) throw new Error(`node ${scriptRel} ${args.join(' ')} failed (exit ${r.status})`);
}

function expectedCustomJars(root = ROOT) {
  const out = [];
  const fixesProps = readProps(path.join(root, 'fixes', 'gradle.properties'));
  out.push({
    id: fixes.MOD_ID,
    kind: 'fixes',
    src: path.join(root, 'fixes', 'build', 'libs', `${fixes.MOD_ID}-${fixesProps.mod_version}.jar`),
    matchOld: (name) => fixes.isFixesJar(name),
  });
  for (const m of suite.SUITE_MODS) {
    if (m.notInstalled !== undefined) continue;
    const props = readProps(path.join(root, 'suite', m.id, 'gradle.properties'));
    out.push({
      id: m.id,
      kind: 'suite',
      src: path.join(root, 'suite', m.id, 'build', 'libs', `${m.id}-${props.mod_version}.jar`),
      matchOld: (name) => {
        const mod = suite.suiteModOfJar(name);
        return Boolean(mod && mod.id === m.id);
      },
    });
  }
  return out;
}

function buildAndInstallCustomMods({ root, jdk21Home }) {
  console.log(`dev-setup: building Faetouched Fixes (JDK 21: ${jdk21Home})...`);
  runNodeTool(root, 'tools/fixes.js', ['build', '--java', jdk21Home]);
  console.log(`dev-setup: building systems suite (${suite.SUITE_MODS.filter((m) => m.notInstalled === undefined).length} active mods)...`);
  runNodeTool(root, 'tools/suite.js', ['build', '--java', jdk21Home]);

  const modsDir = path.join(root, 'minecraft', 'mods');
  fs.mkdirSync(modsDir, { recursive: true });
  const existing = fs.readdirSync(modsDir);
  const jars = expectedCustomJars(root);
  const installed = [];

  for (const j of jars) {
    if (!fs.existsSync(j.src)) throw new Error(`build succeeded but expected jar is missing: ${path.relative(root, j.src)}`);
    const oldFiles = existing
      .filter((f) => j.matchOld(f.replace(/\.disabled$/, '')))
      .map((f) => path.join(modsDir, f));
    const keepDisabled = oldFiles.length > 0 && oldFiles.every((p) => p.endsWith('.disabled'));
    removeOldJars(oldFiles, root);
    const dst = path.join(modsDir, path.basename(j.src) + (keepDisabled ? '.disabled' : ''));
    fs.copyFileSync(j.src, dst);
    installed.push(path.basename(dst));
  }
  console.log(`dev-setup: installed ${installed.length} custom jars into minecraft/mods/: ${installed.join(', ')}`);
  return installed;
}

// ---------- verification & Prism hint ----------

function verifyInstalledMods(root = ROOT) {
  const { enabled } = readEnabledMods(root);
  const modsDir = path.join(root, 'minecraft', 'mods');
  const onDisk = fs.existsSync(modsDir) ? new Set(fs.readdirSync(modsDir)) : new Set();
  const missing = [];
  let present = 0;
  for (const f of [...enabled].sort()) {
    if (onDisk.has(f)) present++;
    else missing.push(f);
  }
  return { expected: enabled.size, present, missing };
}

function prismInstancesHint(platform = process.platform, env = process.env) {
  if (env[PRISM_VARIABLE]) return path.join(prismData({ env, platform }).dir, 'instances') + path.sep;
  if (platform === 'win32') return '%APPDATA%\\PrismLauncher\\instances\\'; // prism-data: ok, text to read
  if (platform === 'darwin') return '~/Library/Application Support/PrismLauncher/instances/';
  return '~/.local/share/PrismLauncher/instances/';
}

function looksInsidePrismInstances(root = ROOT, env = process.env) {
  if (env[PRISM_VARIABLE] && path.dirname(path.resolve(root)).toLowerCase() === path.join(prismData({ env }).dir, 'instances').toLowerCase()) return true;
  const norm = path.resolve(root).replace(/\\/g, '/').toLowerCase();
  return norm.includes('/prismlauncher/instances/');
}

// ---------- main ----------

// Points git at .githooks unless this clone uses some hooks folder already (its own, or a personal one set for every
// repository, which is left alone and named). Returns the line to print. write false: only says what it would do.
function turnOnHooks(root = ROOT, write = true, env = process.env) {
  const git = (...a) => spawnSync('git', ['-C', root, ...a], { encoding: 'utf8', env });
  const by = 'git config core.hooksPath .githooks';
  const now = git('config', '--get', 'core.hooksPath');
  const at = (now.stdout || '').trim();
  if (now.error || now.status > 1) return `could not be read (${(now.error ? now.error.message : now.stderr || '').trim()}); turn them on with: ${by}`;
  if (at) {
    return path.resolve(root, at) === path.join(path.resolve(root), '.githooks') ? 'on' : `OFF: git uses the hooks in ${at}; to use this project's instead: ${by}`;
  }
  if (!write) return 'will turn on (.githooks)';
  const set = git('config', 'core.hooksPath', '.githooks');
  return set.status === 0 ? 'turned on (.githooks)' : `could not be turned on (${(set.stderr || '').trim()}); by hand: ${by}`;
}

async function run(opts, root = ROOT) {
  if (opts.help) {
    usage();
    return;
  }
  if (!opts.allowWorktree && isLinkedWorktree(root)) {
    throw new Error(
      'refusing to download mod jars into a linked git worktree (.tasks/...).\n'
      + '  Run `node tools/dev-setup.js` from your main clone, or pass `--allow-worktree` if intentional.'
    );
  }

  const { minecraft, neoforge } = readMmcVersions(root);
  const memoryMb = readMemoryMb(root);
  const mods = readEnabledMods(root);
  const metas = collectThirdPartyMetafiles(root, mods.thirdParty, mods.disabled);
  const customJars = expectedCustomJars(root);

  const jdk21 = !opts.skipBuild ? findJdk21({ given: opts.java, root }) : null;
  const runtimeJava = !opts.skipMods ? (jdk21 || findAnyJava({ given: opts.java, root })) : null;

  console.log(`Faetouched dev-setup (Minecraft ${minecraft}, NeoForge ${neoforge})`);
  console.log(`  Instance root:    ${root}`);
  console.log(`  Third-party mods: ${metas.length} enabled (${opts.skipMods ? 'skipped' : opts.offline ? 'offline metafiles' : 'with Modrinth SHA-1 swaps'})`);
  console.log(`  Custom mods:      ${customJars.length} jars (${customJars.map((j) => path.basename(j.src)).join(', ')}) (${opts.skipBuild ? 'skipped' : 'build + install'})`);
  if (jdk21) console.log(`  JDK 21 (build):   ${jdk21.home} (Java ${jdk21.major})`);
  if (runtimeJava && (!jdk21 || runtimeJava.java !== jdk21.java)) console.log(`  Java (sync):      ${runtimeJava.java} (Java ${runtimeJava.major})`);

  const cfgPath = path.join(root, 'instance.cfg');
  const willCreateCfg = !fs.existsSync(cfgPath);
  console.log(`  instance.cfg:     ${willCreateCfg ? `will create ("${opts.name}", ${memoryMb} MB RAM, no auto-updater)` : 'already exists (kept unchanged)'}`);
  console.log(`  Commit checks:    ${turnOnHooks(root, !opts.dryRun)}`);

  if (opts.dryRun) {
    if (!opts.skipMods) {
      const { swappedNames, cfOnly } = await resolveModrinthSwaps(metas, opts.offline);
      if (swappedNames.length) console.log(`  Modrinth swaps:   ${swappedNames.length} (${swappedNames.join(', ')})`);
      if (cfOnly.length) console.log(`  CurseForge-only:  ${cfOnly.length} (${cfOnly.map((s) => s.split(' (')[0]).join(', ')})`);
    }
    const status = verifyInstalledMods(root);
    console.log(`  Currently present: ${status.present}/${status.expected} enabled jars in minecraft/mods/`);
    console.log('Dry run: nothing downloaded, built, or written.');
    return;
  }

  refuseIfGameRunning(root);

  if (!opts.skipMods) {
    const cacheDir = path.join(root, 'minecraft', '.dev-setup');
    const bootstrapJar = await ensureBootstrapJar(cacheDir);
    const { swaps, swappedNames, cfOnly } = await resolveModrinthSwaps(metas, opts.offline);
    if (swappedNames.length) console.log(`dev-setup: swapped ${swappedNames.length} CurseForge mod(s) to identical Modrinth files.`);
    if (cfOnly.length) console.log(`dev-setup: ${cfOnly.length} mod(s) stay on CurseForge.`);
    const bundle = buildModsOnlyPack({ minecraft, neoforge, metas, swaps });
    syncThirdPartyMods({ root, javaExe: runtimeJava.java, bootstrapJar, cacheDir, bundle, gui: opts.gui });
  }

  if (!opts.skipBuild) {
    buildAndInstallCustomMods({ root, jdk21Home: jdk21.home });
  }

  if (willCreateCfg) {
    fs.writeFileSync(cfgPath, devInstanceCfg({ instanceName: opts.name, memoryMb }), 'utf8');
    console.log(`dev-setup: wrote starter instance.cfg ("${opts.name}", ${memoryMb} MB RAM).`);
  }

  const check = verifyInstalledMods(root);
  if (check.missing.length) {
    console.error(`dev-setup: WARNING — ${check.missing.length} of ${check.expected} enabled jar(s) still missing from minecraft/mods/:`);
    for (const f of check.missing.slice(0, 20)) console.error(`  - ${f}`);
    if (check.missing.length > 20) console.error(`  ... and ${check.missing.length - 20} more`);
    if (!opts.skipMods && !opts.skipBuild) process.exit(1);
  } else {
    console.log(`dev-setup: OK — all ${check.present}/${check.expected} enabled mods are installed in minecraft/mods/.`);
  }

  if (!looksInsidePrismInstances(root)) {
    console.log(`\nNext step: move or symlink this folder into Prism Launcher's instances directory (${prismInstancesHint()}), then restart Prism Launcher and launch "${opts.name}".`);
  } else {
    console.log(`\nReady! Restart Prism Launcher (if open) and launch "${opts.name}".`);
  }
}

async function main() {
  let opts;
  try {
    opts = parseArgs(process.argv.slice(2));
  } catch (e) {
    console.error(`dev-setup: ${e.message}`);
    process.exit(2);
  }
  try {
    await run(opts, ROOT);
  } catch (e) {
    console.error(`dev-setup: ${e.message}`);
    process.exit(1);
  }
}

if (require.main === module) main();

module.exports = {
  turnOnHooks,
  BOOTSTRAP_VERSION,
  BOOTSTRAP_URL,
  BOOTSTRAP_SHA256,
  parseArgs,
  isLinkedWorktree,
  discoverJavaCandidates,
  findJdk21,
  readEnabledMods,
  readMmcVersions,
  collectThirdPartyMetafiles,
  buildModsOnlyPack,
  devInstanceCfg,
  expectedCustomJars,
  verifyInstalledMods,
  prismInstancesHint,
  looksInsidePrismInstances,
};
