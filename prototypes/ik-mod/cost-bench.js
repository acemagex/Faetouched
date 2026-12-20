// Runs CostBench.java on a copy of suite/, which it makes in a scratch folder: node prototypes/ik-mod/cost-bench.js <scratch folder> [git revision of suite/tendon]
// With a revision it benches that one (0.3.0 is bbd6b818), else the working files. Never while the game is open.
const fs = require('fs'), path = require('path'), { spawnSync, execFileSync } = require('child_process');
const { mainFolder, refuseIfGameRunning } = require('../../tools/game-guard.js');
const here = path.resolve(__dirname, '..', '..'); const main = mainFolder(); const [scratch, rev] = process.argv.slice(2);
if (!scratch) { console.log('usage: node prototypes/ik-mod/cost-bench.js <scratch folder> [revision]'); process.exit(2); }
try { refuseIfGameRunning(main); } catch (e) { console.log(`not started: ${e.message}`); process.exit(3); }
// the copy of the run before goes, and nothing else ever: only a folder with this script's own mark in it is deleted
const dir = path.join(path.resolve(scratch), 'suite'); const mark = path.join(dir, '.made-by-cost-bench');
if (fs.existsSync(dir) && !fs.existsSync(mark)) { console.log(`not started: ${dir} is there and this script did not make it. Give another scratch folder.`); process.exit(2); }
fs.rmSync(dir, { recursive: true, force: true }); fs.mkdirSync(dir, { recursive: true }); fs.writeFileSync(mark, 'made by prototypes/ik-mod/cost-bench.js, which deletes this folder when it runs again\n');
fs.cpSync(path.join(here, 'suite'), dir, { recursive: true, filter: (s) => !['build', '.gradle', 'run'].includes(path.basename(s)) });
if (rev) {
  const src = path.join(dir, 'tendon', 'src'); fs.rmSync(src, { recursive: true, force: true });
  for (const f of execFileSync('git', ['-C', here, 'ls-tree', '-r', '--name-only', rev, '--', 'suite/tendon/src'], { encoding: 'utf8' }).trim().split('\n')) {
    const to = path.join(path.dirname(dir), f); fs.mkdirSync(path.dirname(to), { recursive: true }); fs.writeFileSync(to, execFileSync('git', ['-C', here, 'show', `${rev}:${f}`], { maxBuffer: 1e8 }));
  }
}
const tests = path.join(dir, 'tendon', 'src', 'test', 'java', 'dev', 'acemagex', 'tendon');
const byIndex = fs.readFileSync(path.join(tests, 'Giant.java'), 'utf8').includes('handles'); // since 0.3.1 bones are found once
const ground = fs.readFileSync(path.join(dir, 'tendon/src/main/java/dev/acemagex/tendon/client/LevelGround.java'), 'utf8').includes('void forget()');
const b = fs.readFileSync(path.join(__dirname, 'CostBench.java'), 'utf8')
  .split('READ;').join(byIndex ? 'g.bones.read(g.handles, pose);' : 'for (int i = 0; i < pose.joints.length; i++) g.bones.read(g.rig.bones.get(i), pose.joints[i]);')
  .split('WRITE;').join(byIndex ? 'g.bones.write(g.handles, pose);' : 'for (int i = 0; i < pose.joints.length; i++) g.bones.write(g.rig.bones.get(i), pose.joints[i]);')
  .split('NEWFRAME;').join(ground ? '((LevelGround) real).forget();' : '');
fs.writeFileSync(path.join(tests, 'CostBench.java'), b);
const { findJdk } = require(path.join(here, 'tools', 'fixes.js')), { SUITE_MODS } = require(path.join(here, 'tools', 'suite.js')); const jdk = findJdk();
const csv = fs.readFileSync(path.join(main, 'reference', 'modlist.csv'), 'utf8').split('\n');
const jar = (id) => { const c = csv.find((l) => l.includes(`"${id}"`) && l.includes('"True"')).match(/"([^"]*)"/g).map((x) => x.slice(1, -1)); return path.join(path.resolve(main), 'minecraft', 'mods', c[c.length - 1]).split(path.sep).join('/'); };
const args = ['--no-daemon', '-q', `-Dorg.gradle.java.installations.paths=${jdk.home.split(path.sep).join('/')}`, ...[...new Set(SUITE_MODS.flatMap((m) => m.compileAgainst || []))].map((id) => `-P${id}Jar=${jar(id)}`), ':tendon:test', '-i', '--rerun', '--tests', '*CostBench'];
const r = spawnSync('cmd.exe', ['/d', '/s', '/c', `"${[path.join(dir, 'gradlew.bat'), ...args].map((a) => `"${a}"`).join(' ')}"`], { cwd: dir, encoding: 'utf8', maxBuffer: 1e8, env: { ...process.env, JAVA_HOME: jdk.home }, windowsVerbatimArguments: true });
fs.writeFileSync(path.join(path.dirname(dir), 'cost.txt'), r.stdout + r.stderr);
console.log(rev || 'working files', 'exit', r.status);
console.log((r.stdout + r.stderr).split(/\r?\n/).filter((l) => /cost:|error:|FAILED|Exception/.test(l)).slice(0, 40).map((l) => l.trim()).join('\n'));
process.exit(r.status);
