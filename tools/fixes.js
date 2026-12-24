#!/usr/bin/env node
// Builds, checks and installs Faetouched Fixes, the pack's own NeoForge fix mod (B-079,
// decision 0017, docs fixes/docs/development.md). Its source is fixes/.
//
//   node tools/fixes.js build [--java <path>]   build fixes/build/libs/faetouched_fixes-<version>.jar (runs the JUnit tests)
//   node tools/fixes.js check [--java <path>]   build, then read the jar: metadata, mixin config, every mixin class,
//                                               the source stamp, each <mod>_modrinth_version against mods/.index
//   node tools/fixes.js install                 copy the built jar into minecraft/mods/ (an older one goes to the
//                                               Recycle Bin), then rerun tools/modlist.ps1 and tools/mod-meta.ps1.
//                                               Only in the main folder: a task worktree's minecraft/mods/ is empty.
//   node tools/fixes.js stamp                   print the source stamp of fixes/ as it is now
//
// The source stamp: the git tree hash of fixes/'s files that git would track (ignored build output left
// out), computed through a temporary index, so it is the same as `git rev-parse <commit>:fixes` once the
// files are committed unchanged. The jar's manifest carries it as Faetouched-Source-Tree, and
// tools/testpack.js ships the installed jar only when it equals the release commit's.
//
// The first build downloads Gradle and NeoForge's build files into ~/.gradle (about 1 GB, the author's OK
// 2026-11-28). The JDK: --java, JAVA_HOME, instance.cfg's JavaPath, Prism's java/ folders, the first that is a
// JDK 21 with javac (Prism's java-runtime-delta is one; PATH's java on this machine is a JRE 17, the instance's
// Java is 25 since 2026-12-17, and the build's toolchain takes only 21).
//
// Exit 0: done. 1: a check failed. 2: could not run.
'use strict';
const fs = require('fs');
const os = require('os');
const path = require('path');
const { spawnSync } = require('child_process');
const jar = require('./jar.js');
const { withBuildSlot } = require('./headless-slots.js');
const { inSlot, rulesWatch, movedReason } = require('./build-in-slot.js');

const ROOT = path.resolve(__dirname, '..');
const FIXES = path.join(ROOT, 'fixes');
const MOD_ID = 'faetouched_fixes';
const STAMP_KEY = 'Faetouched-Source-Tree';
const EXE = process.platform === 'win32' ? '.exe' : '';

function git(args, opts = {}) {
  const r = spawnSync('git', args, { cwd: ROOT, encoding: 'utf8', maxBuffer: 1 << 26, ...opts });
  if (r.status !== 0) throw new Error(`git ${args.join(' ')} failed: ${(r.stderr || '').trim()}`);
  return r.stdout.trim();
}

const rulesChanged = rulesWatch();

// ---------- the source stamp ----------

function sourceTree(root = ROOT) {
  const index = path.join(fs.mkdtempSync(path.join(os.tmpdir(), 'fixes-stamp-')), 'index');
  const env = { ...process.env, GIT_INDEX_FILE: index };
  try {
    // Seeded from HEAD, so files already committed keep their recorded mode: with core.filemode=false
    // (Windows) a fresh index would record gradlew as 100644, not the committed 100755, and the stamp
    // would never match `git rev-parse <commit>:fixes`. (No HEAD yet: start empty.)
    spawnSync('git', ['read-tree', 'HEAD'], { cwd: root, env, encoding: 'utf8' });
    // Then fixes/ as git would add it (.gitignore and .gitattributes apply).
    const r = spawnSync('git', ['add', '-A', '--', 'fixes'], { cwd: root, env, encoding: 'utf8' });
    if (r.status !== 0) throw new Error(`git add (temporary index) failed: ${(r.stderr || '').trim()}`);
    const top = spawnSync('git', ['write-tree'], { cwd: root, env, encoding: 'utf8' });
    if (top.status !== 0) throw new Error(`git write-tree failed: ${(top.stderr || '').trim()}`);
    const sub = spawnSync('git', ['rev-parse', `${top.stdout.trim()}:fixes`], { cwd: root, env, encoding: 'utf8' });
    if (sub.status !== 0) throw new Error(`no fixes/ folder in ${root}`);
    return sub.stdout.trim();
  } finally {
    fs.rmSync(path.dirname(index), { recursive: true, force: true });
  }
}

// ---------- jars ----------

// A JAR manifest: "Key: value" lines, continued by lines that start with one space.
function parseManifest(text) {
  const out = {};
  let last = null;
  for (const line of text.split(/\r?\n/)) {
    if (line.startsWith(' ') && last) out[last] += line.slice(1);
    else {
      const i = line.indexOf(': ');
      if (i > 0) out[(last = line.slice(0, i))] = line.slice(i + 2);
    }
  }
  return out;
}

function jarEntry(buf, name) {
  const e = jar.readEntries(buf).find((x) => x.name === name);
  return e ? jar.readEntry(buf, e) : null;
}

// The source stamp in a jar's manifest, or null.
function jarStamp(buf) {
  const m = jarEntry(buf, 'META-INF/MANIFEST.MF');
  return m ? parseManifest(m.toString('utf8'))[STAMP_KEY] || null : null;
}

function isFixesJar(name) {
  return new RegExp(`^${MOD_ID}-.+\\.jar$`).test(name);
}

function readProps(file) {
  const out = {};
  for (const line of fs.readFileSync(file, 'utf8').split(/\r?\n/)) {
    const m = /^\s*([\w.-]+)\s*=\s*(.*?)\s*$/.exec(line);
    if (m && !line.trim().startsWith('#')) out[m[1]] = m[2];
  }
  return out;
}

function builtJar() {
  const props = readProps(path.join(FIXES, 'gradle.properties'));
  return path.join(FIXES, 'build', 'libs', `${MOD_ID}-${props.mod_version}.jar`);
}

// ---------- the JDK ----------

function javaMajor(javaExe) {
  const r = spawnSync(javaExe, ['-version'], { encoding: 'utf8' });
  if (r.status !== 0) return 0;
  const m = /version "(\d+)/.exec(r.stderr || '');
  return m ? Number(m[1]) : 0;
}

// A JDK home (with javac) of Java 21 exactly: the build's toolchain is 21 and Gradle may use no other (auto-detect
// and download are off), so the instance's newer Java (25 since 2026-12-17) is passed over, not taken.
function findJdk(given) {
  const homes = [];
  if (given) homes.push(path.resolve(given).replace(/[\\/]bin[\\/]javaw?(\.exe)?$/i, ''));
  else {
    if (process.env.JAVA_HOME) homes.push(process.env.JAVA_HOME);
    const cfg = path.join(ROOT, 'instance.cfg');
    if (fs.existsSync(cfg)) {
      const m = /^JavaPath=(.+)$/m.exec(fs.readFileSync(cfg, 'utf8'));
      if (m) homes.push(m[1].trim().replace(/[\\/]bin[\\/]javaw?(\.exe)?$/i, ''));
    }
    const prism = path.join(process.env.APPDATA || '', 'PrismLauncher', 'java');
    if (process.env.APPDATA && fs.existsSync(prism)) for (const d of fs.readdirSync(prism)) homes.push(path.join(prism, d));
  }
  const tried = [];
  for (const h of homes) {
    const java = path.join(h, 'bin', 'java' + EXE);
    const javac = path.join(h, 'bin', 'javac' + EXE);
    const major = fs.existsSync(java) ? javaMajor(java) : 0;
    tried.push(`${h} (${major ? `Java ${major}` : 'no java'}${fs.existsSync(javac) ? '' : ', no javac'})`);
    if (major === 21 && fs.existsSync(javac)) return { home: h, major };
  }
  throw new Error(`no JDK 21 with javac found (the build's toolchain is Java 21); tried ${tried.join(', ') || 'nothing'}. `
    + 'Pass --java <a JDK 21 folder>.');
}

// ---------- commands ----------

function gradle(jdk, args) {
  const wrapper = path.join(FIXES, process.platform === 'win32' ? 'gradlew.bat' : 'gradlew');
  const home = jdk.home.split(path.sep).join('/');
  const all = ['--no-daemon', `-Dorg.gradle.java.installations.paths=${home}`, ...args];
  const env = { ...process.env, JAVA_HOME: jdk.home };
  // A .bat needs cmd.exe; every part is quoted so paths with spaces survive (/s strips only the outer pair).
  // one of the machine's build slots (tools/headless-slots.js), waited for
  const r = withBuildSlot(`gradle in ${FIXES}`, (mark) => process.platform === 'win32'
    ? spawnSync('cmd.exe', ['/d', '/s', '/c', `"${[wrapper, ...mark, ...all].map((a) => `"${a}"`).join(' ')}"`], { cwd: FIXES, stdio: 'inherit', env, windowsVerbatimArguments: true })
    : spawnSync(wrapper, [...mark, ...all], { cwd: FIXES, stdio: 'inherit', env }));
  if (r.status !== 0) throw Object.assign(new Error(`gradle ${args.join(' ')} failed (exit ${r.status})`), { exit: 1 });
}

function build(opts) {
  const jdk = findJdk(opts.java);
  const stamp = sourceTree();
  console.log(`fixes: building with ${jdk.home} (Java ${jdk.major}); source stamp ${stamp}`);
  const out = builtJar(); // named by the version of now, not of a change meanwhile
  const moved = () => movedReason('fixes/', stamp, sourceTree());
  try {
    gradle(jdk, [`-PsourceTree=${stamp}`, 'build']);
  } catch (e) {
    const why = moved();
    if (why) throw Object.assign(new Error(`${e.message}. That may say nothing about the code: ${why}. Run it again`), { exit: 2 });
    throw e;
  }
  const why = moved();
  if (why) {
    // Removed, so that install can't take it once the folder is back at the stamp it carries.
    fs.rmSync(out, { force: true });
    throw Object.assign(new Error(`the jar is refused and removed, since nobody can say which source it holds: ${why}. Run it again`), { exit: 2 });
  }
  if (!fs.existsSync(out)) throw new Error(`the build finished but ${out} is missing`);
  console.log(`fixes: built ${path.relative(ROOT, out)}`);
  return { out, stamp };
}

// What check reads in the jar. Returns a list of problems (empty: fine).
// coordinates: [{ mod, version (gradle.properties <mod>_modrinth_version), index (.index's Modrinth version id, or null) }]
function checkJar(buf, { stamp, coordinates = [], mixinSources }) {
  const problems = [];
  const names = new Set(jar.readEntries(buf).map((e) => e.name));
  const toml = jarEntry(buf, 'META-INF/neoforge.mods.toml');
  if (!toml) problems.push('no META-INF/neoforge.mods.toml');
  else {
    const t = toml.toString('utf8');
    if (!t.includes(`modId="${MOD_ID}"`)) problems.push(`mods.toml does not declare modId "${MOD_ID}"`);
    if (!t.includes(`config="${MOD_ID}.mixins.json"`)) problems.push('mods.toml does not name the mixin config');
    if (t.includes('${')) problems.push('mods.toml still holds an unexpanded ${...} placeholder');
  }
  const mixinJson = jarEntry(buf, `${MOD_ID}.mixins.json`);
  if (!mixinJson) problems.push(`no ${MOD_ID}.mixins.json`);
  else {
    const m = JSON.parse(mixinJson.toString('utf8'));
    if (m.required !== true) problems.push('the mixin config is not "required": true');
    if (!m.injectors || m.injectors.defaultRequire !== 1) problems.push('the mixin config lacks injectors.defaultRequire 1');
    if (m.refmap) problems.push('the mixin config names a refmap (none on NeoForge 1.21.1)');
    if (!m.plugin || !names.has(m.plugin.replace(/\./g, '/') + '.class')) problems.push(`the mixin plugin ${m.plugin} is not in the jar`);
    for (const k of ['mixins', 'client', 'server']) if ((m[k] || []).length) problems.push(`the mixin config lists ${k} itself; the plugin's getMixins() must be the only list`);
  }
  for (const src of mixinSources) {
    const cls = 'net/faetouched/fixes/mixin/' + src.replace(/\.java$/, '.class');
    if (!names.has(cls)) problems.push(`mixin ${cls} missing from the jar`);
  }
  const jarStampValue = jarStamp(buf);
  if (jarStampValue !== stamp) problems.push(`source stamp ${jarStampValue} is not fixes/'s current ${stamp} (rebuild)`);
  for (const c of coordinates) {
    if (c.version !== c.index) problems.push(`gradle.properties ${c.mod}_modrinth_version ${c.version} differs from minecraft/mods/.index/${c.mod}.pw.toml's ${c.index || '(no Modrinth version id)'}`);
  }
  return problems;
}

function listMixinSources() {
  const base = path.join(FIXES, 'src', 'main', 'java', 'net', 'faetouched', 'fixes', 'mixin');
  const out = [];
  const walk = (dir) => {
    for (const e of fs.readdirSync(dir, { withFileTypes: true })) {
      const p = path.join(dir, e.name);
      if (e.isDirectory()) walk(p);
      else if (e.name.endsWith('.java')) out.push(path.relative(base, p).split(path.sep).join('/'));
    }
  };
  if (fs.existsSync(base)) walk(base);
  return out;
}

function indexModrinthVersion(mod) {
  const f = path.join(ROOT, 'minecraft', 'mods', '.index', `${mod}.pw.toml`);
  if (!fs.existsSync(f)) return null;
  // Prism writes single-quoted TOML strings; accept either quote.
  const m = /\[update\.modrinth\][\s\S]*?^version\s*=\s*(['"])([^'"]+)\1/m.exec(fs.readFileSync(f, 'utf8'));
  return m ? m[2] : null;
}

function check(opts) {
  const { out, stamp } = build(opts);
  const props = readProps(path.join(FIXES, 'gradle.properties'));
  const problems = checkJar(fs.readFileSync(out), {
    stamp,
    coordinates: Object.keys(props).filter((k) => k.endsWith('_modrinth_version')).map((k) => {
      const mod = k.slice(0, -'_modrinth_version'.length);
      return { mod, version: props[k], index: indexModrinthVersion(mod) };
    }),
    mixinSources: listMixinSources(),
  });
  const why = movedReason('fixes/', stamp, sourceTree(), rulesChanged());
  if (why) throw Object.assign(new Error(`no verdict: ${why}. Run it again`), { exit: 2 });
  if (problems.length) {
    for (const p of problems) console.error(`fixes check: ${p}`);
    throw Object.assign(new Error(`${problems.length} problem(s)`), { exit: 1 });
  }
  console.log('fixes check: OK (tests passed, jar metadata, mixin config, mixin classes, source stamp, target mods\' Modrinth version ids)');
}

function inTaskWorktree() {
  return path.resolve(ROOT, git(['rev-parse', '--git-dir'])) !== path.resolve(ROOT, git(['rev-parse', '--git-common-dir']));
}

function powershell(script) {
  const r = spawnSync('powershell', ['-NoProfile', '-ExecutionPolicy', 'Bypass', '-File', path.join(__dirname, script)], { cwd: ROOT, stdio: 'inherit' });
  if (r.status !== 0) throw new Error(`${script} failed (exit ${r.status})`);
}

function install() {
  if (inTaskWorktree()) throw new Error('install runs only in the main folder: a task worktree has no mod jars, and modlist.ps1 there would list none. Merge first, then install on main.');
  const src = builtJar();
  if (!fs.existsSync(src)) throw new Error(`${path.relative(ROOT, src)} is not built: run node tools/fixes.js build first`);
  const stamp = jarStamp(fs.readFileSync(src));
  const now = sourceTree();
  if (stamp !== now) throw new Error(`the built jar's source stamp ${stamp} is not fixes/'s current ${now}: rebuild first`);
  const mods = path.join(ROOT, 'minecraft', 'mods');
  const old = fs.readdirSync(mods).filter((f) => isFixesJar(f.replace(/\.disabled$/, ''))).map((f) => path.join(mods, f));
  if (old.length) {
    const r = spawnSync('powershell', ['-NoProfile', '-ExecutionPolicy', 'Bypass', '-File', path.join(__dirname, 'recycle.ps1'), ...old], { stdio: 'inherit' });
    if (r.status !== 0) throw new Error('recycling the old jar failed');
  }
  // A jar the author disabled stays disabled: the new one goes in as .disabled too.
  const keepDisabled = old.length > 0 && old.every((p) => p.endsWith('.disabled'));
  const dst = path.join(mods, path.basename(src) + (keepDisabled ? '.disabled' : ''));
  fs.copyFileSync(src, dst);
  console.log(`fixes: installed ${path.relative(ROOT, dst)} (stamp ${stamp})${old.length ? `, recycled ${old.map((p) => path.basename(p)).join(', ')}` : ''}`);
  if (keepDisabled) console.log('fixes: the old jar was disabled, so the new one is too; enable it in Prism to use it.');
  powershell('modlist.ps1');
  powershell('mod-meta.ps1');
  console.log('fixes: commit reference/modlist.csv and reference/mod-meta.json with the change that needed the new jar.');
}

function parseArgs(argv) {
  const opts = { command: argv[0] };
  if (opts.command === 'gradle' && argv.length > 1) return { ...opts, args: argv.slice(1) };
  for (let i = 1; i < argv.length; i++) {
    if (argv[i] === '--java' && i + 1 < argv.length) opts.java = argv[++i];
    else throw new Error(`unknown option ${argv[i]}`);
  }
  if (!['build', 'check', 'install', 'stamp'].includes(opts.command)) throw new Error('usage: node tools/fixes.js build|check|install|stamp [--java <JDK folder>], or gradle <arguments for gradlew>');
  return opts;
}

function main() {
  let opts;
  try {
    opts = parseArgs(process.argv.slice(2));
  } catch (e) {
    console.error(e.message);
    process.exit(2);
  }
  try {
    if (opts.command === 'build' || opts.command === 'check') {
      const code = inSlot(__filename, process.argv.slice(2), `fixes.js ${opts.command} in ${ROOT}`);
      if (code !== null) process.exit(code);
    }
    if (opts.command === 'build') build(opts);
    else if (opts.command === 'check') check(opts);
    else if (opts.command === 'install') install();
    else if (opts.command === 'gradle') gradle(findJdk(), opts.args);
    else console.log(sourceTree());
  } catch (e) {
    console.error(`fixes: ${e.message}`);
    process.exit(e.exit || 2);
  }
}

if (require.main === module) main();

module.exports = { sourceTree, parseManifest, jarStamp, isFixesJar, checkJar, findJdk, parseArgs, readProps, indexModrinthVersion, STAMP_KEY, MOD_ID };
