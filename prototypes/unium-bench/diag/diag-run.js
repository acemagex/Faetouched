// B-109 diagnosis: one launch of run.js's `off` setup (Unium left out, companion mode, slot 0, radius 512, the same
// seed and headless-test.js arguments), plus what run.js cannot do: the feature-order dump overlay (b109dump runs
// before /biome bench), a flight recording and per-thread CPU snapshots (watch-server.ps1, started beside it), the
// server's CPU time as run.js samples it (../cpu-sampler.ps1, written to cpu.json the same way), and the centre
// region file. Refuses while a server JVM (java.exe with "nogui") runs. Ends with a line starting "== ".
//   node diag-run.js <out dir> [--jfc <settings .jfc>] [--no-dump]
//
// NOT USABLE AS IT STANDS (2026-12-12): it was written for one scratch server folder, before the headless slots
// (B-143). It starts its watcher before it knows its slot, reads the kept region from the install folder, and reads
// the CPU sampler's old line format. It refuses to run until it is ported; ../run.js shows each of the three (the
// slot read from the run's stderr, slotServer(), the sampler's name=seconds entries), and watch-server.ps1 takes -Slot.
console.log('== refused: diag-run.js predates the headless slots (B-143) and has not been ported; see its header');
process.exit(2);
const fs = require('fs');
const path = require('path');
const os = require('os');
const { spawn, spawnSync } = require('child_process');
const here = __dirname;
const pack = path.resolve(here, '..', '..', '..');
const main = pack.replace(/\\/g, '/').replace(/\/\.tasks\/[^/]+$/, '');
const args = process.argv.slice(2);
const out = path.resolve(args[0]);
const jfc = args.includes('--jfc') ? args[args.indexOf('--jfc') + 1] : 'profile';
const dump = !args.includes('--no-dump');
const ps = (cmd) => spawnSync('powershell', ['-NoProfile', '-NonInteractive', '-Command', cmd], { encoding: 'utf8' }).stdout || '';
if (/nogui/.test(ps("Get-CimInstance Win32_Process -Filter \"Name='java.exe'\" | ForEach-Object { $_.CommandLine }"))) { console.log('== refused: a server JVM is running'); process.exit(2); }
fs.mkdirSync(out, { recursive: true });
const collect = path.join(out, 'off-1');
const fail = '\\[unibench\\] (could not start|no fresh slot|stopped)|Unknown or incomplete command';
const cmds = [];
if (dump) cmds.push({ cmd: 'b109dump', waitFor: '\\[b109dump\\] (done|failed)', failOn: 'Unknown or incomplete command', timeoutMin: 3 });
cmds.push({ cmd: 'biome bench 512', waitFor: '\\[unibench\\] done', failOn: fail, timeoutMin: 30 });
fs.writeFileSync(path.join(out, 'commands.json'), JSON.stringify(cmds, null, 2));
const watcher = spawn('powershell', ['-NoProfile', '-ExecutionPolicy', 'Bypass', '-File', path.join(here, 'watch-server.ps1'), '-Out', path.join(out, 'watch'), '-Jfc', jfc, '-Every', '10'], { stdio: 'ignore' });
const java = [];
const sampler = spawn('powershell', ['-NoProfile', '-ExecutionPolicy', 'Bypass', '-File', path.join(here, '..', 'cpu-sampler.ps1')], { stdio: ['ignore', 'pipe', 'ignore'] });
let buf = '';
sampler.stdout.on('data', (d) => { buf += d; const ls = buf.split(/\r?\n/); buf = ls.pop(); for (const l of ls) { const m = l.trim().match(/^(\d+) (-?[\d.]+) ([\d.]+)$/); if (m) java.push({ ms: +m[1], server: +m[2], others: +m[3] }); } });
const hargs = [path.join(pack, 'tools', 'headless-test.js'), 'run', '--tier', 'full', '--seed', '7637826658531608882', '--memory', '8', '--timeout', '45',
  '--mods', path.join(main, 'minecraft', 'mods'), '--pack', pack, '--commands', path.join(out, 'commands.json'), '--collect-dir', collect,
  '--report', collect + '.report.md', '--jvm-prop', 'unium.leadOnServer=false', '--drop-mod', 'unium'];
if (dump) hargs.push('--overlay', path.join(here, 'overlay-featuredump'));
const started = Date.now();
const child = spawn(process.execPath, hargs, { stdio: 'inherit' });
child.on('exit', (code) => {
  sampler.kill();
  const reports = [];
  const walk = (d) => { if (!fs.existsSync(d)) return; for (const f of fs.readdirSync(d)) { const p = path.join(d, f); if (fs.statSync(p).isDirectory()) walk(p); else if (/^world-.*\.json$/.test(f)) { try { const j = JSON.parse(fs.readFileSync(p, 'utf8')); if (j.pregen) reports.push(j); } catch (e) { /* not a report */ } } } };
  walk(collect);
  const r = reports.sort((a, b) => a.started.localeCompare(b.started))[0];
  let line = `== exit ${code} after ${Math.round((Date.now() - started) / 1000)} s`;
  if (r) {
    const t0 = Date.parse(r.started), t1 = t0 + r.pregen.seconds * 1000;
    const srv = java.filter((s) => s.server >= 0);
    const near = (t) => srv.reduce((p, q) => (p == null || Math.abs(q.ms - t) < Math.abs(p.ms - t) ? q : p), null);
    const a = near(t0), b = near(t1);
    const cpu = a && b ? Math.round((b.server - a.server) * 10) / 10 : null;
    const res = { pregenSeconds: r.pregen.seconds, chunks: r.pregen.done, serverCpuSeconds: cpu, chunksPerCpuSecond: cpu ? Math.round(100 * r.pregen.done / cpu) / 100 : null, serverCores: cpu ? Math.round(10 * cpu / r.pregen.seconds) / 10 : null, fingerprint: r.fingerprint && r.fingerprint.combined };
    fs.writeFileSync(path.join(collect, 'cpu.json'), JSON.stringify(res, null, 2));
    line += `; ${r.pregen.done} chunks in ${r.pregen.seconds} s (${r.pregen.chunksPerSecond} chunks/s), server ${cpu} CPU s = ${res.chunksPerCpuSecond} chunks per CPU s`;
  }
  const region = path.join(os.homedir(), 'faetouched-headless', 'server', 'world', 'region', 'r.390.390.mca');
  if (fs.existsSync(region)) { fs.mkdirSync(collect, { recursive: true }); fs.copyFileSync(region, path.join(collect, 'r.390.390.mca')); } else line += '; no r.390.390.mca kept';
  const waitWatcher = () => {
    if (watcher.exitCode === null) return setTimeout(waitWatcher, 1000);
    const rec = path.join(out, 'watch', 'rec.jfr');
    if (!fs.existsSync(rec) || fs.statSync(rec).size === 0) line += '; no JFR dump at exit (recover it from the JVM repository in the temp folder)';
    console.log(line);
  };
  waitWatcher();
});