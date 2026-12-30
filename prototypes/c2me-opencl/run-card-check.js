// B-231: compiles and runs CellularCardCheck.java (this folder), which runs Faetouched Fixes' OpenCL cellular
// helpers on the machine's OpenCL graphics card and compares every answer with the Java twin, bit for bit.
//
//   node tools/fixes.js build                          (once: the main and test classes it reads)
//   node prototypes/c2me-opencl/run-card-check.js [device name part, e.g. "RTX"]
//
// It needs: a JDK 21 or later (tools/fixes.js finds one), the C2ME OpenCL add-on's jar in the main folder's
// minecraft/mods (enabled or .disabled; LWJGL's OpenCL binding and natives are taken out of it, into a scratch
// folder under the system temp folder), and C2ME's jar there (its density function compiler). It writes nothing
// in the pack. Never run it while the game is open: the card is the game's.
// Exit: the check's own (0 every answer equal, 1 a difference, 2 no GPU or a build error), or 2 when it cannot run.

const fs = require('fs');
const { tempDirTillExit } = require('../../tools/temp.js');
const path = require('path');
const { spawnSync } = require('child_process');

const here = __dirname;
const pack = path.resolve(here, '..', '..');
const { findJdk } = require(path.join(pack, 'tools', 'fixes.js'));

function mainFolder() {
  const m = pack.replace(/\\/g, '/').match(/^(.*)\/\.tasks\/[^/]+$/);
  return m ? m[1] : pack;
}

function fail(msg) {
  console.error(msg);
  process.exit(2);
}

// Entries of a jar (a zip), taken out by the JDK's own jar tool into dir.
function extract(jdk, jar, dir, entries) {
  fs.mkdirSync(dir, { recursive: true });
  const r = spawnSync(path.join(jdk, 'bin', 'jar' + (process.platform === 'win32' ? '.exe' : '')), ['xf', jar, ...entries], { cwd: dir, encoding: 'utf8' });
  if (r.status !== 0) fail(`jar xf ${jar} failed: ${r.stderr}`);
  for (const e of entries) if (!fs.existsSync(path.join(dir, e))) fail(`${e} is not in ${jar}`);
}

function main() {
  const jdk = findJdk().home;
  const mods = path.join(mainFolder(), 'minecraft', 'mods');
  const addonName = 'c2me-neoforge-opts-accel-opencl-mc1.21.1-0.4.0-alpha.0.124.jar';
  const addon = [addonName, addonName + '.disabled'].map((n) => path.join(mods, n)).find((f) => fs.existsSync(f));
  if (!addon) fail(`no ${addonName} (or .disabled) in ${mods}`);
  const c2me = path.join(mods, 'c2me-neoforge-mc1.21.1-0.4.0-alpha.0.124.jar');
  if (!fs.existsSync(c2me)) fail(`no ${c2me}`);
  const classes = path.join(pack, 'fixes', 'build', 'classes', 'java');
  for (const d of ['main', 'test']) if (!fs.existsSync(path.join(classes, d))) fail(`no ${path.join(classes, d)}: run node tools/fixes.js build first`);

  const work = tempDirTillExit('b231-card-');
  const lwjgl = ['META-INF/jars/lwjgl-3.3.3.jar', 'META-INF/jars/lwjgl-opencl-3.3.3.jar', 'META-INF/jars/lwjgl-3.3.3-natives-windows.jar'];
  const dfc = 'META-INF/jars/c2me-neoforge-opts-dfc-mc1.21.1-0.4.0-alpha.0.124.jar';
  extract(jdk, addon, work, lwjgl);
  extract(jdk, c2me, work, [dfc]);
  const cp = [path.join(classes, 'main'), path.join(classes, 'test'), ...lwjgl.map((e) => path.join(work, e)), path.join(work, dfc)].join(path.delimiter);
  const out = path.join(work, 'classes');
  const exe = process.platform === 'win32' ? '.exe' : '';
  const javac = spawnSync(path.join(jdk, 'bin', 'javac' + exe), ['-d', out, '-cp', cp, path.join(here, 'CellularCardCheck.java')], { encoding: 'utf8' });
  if (javac.status !== 0) fail(`javac failed:\n${javac.stdout}${javac.stderr}`);
  const run = spawnSync(path.join(jdk, 'bin', 'java' + exe), ['-cp', [out, cp].join(path.delimiter), 'net.faetouched.fixes.fix.c2me.CellularCardCheck', ...process.argv.slice(2)], { stdio: 'inherit' });
  process.exit(run.status == null ? 2 : run.status);
}

main();
