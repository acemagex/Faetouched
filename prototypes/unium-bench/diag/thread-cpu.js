// B-109 diagnosis: reads the thread snapshots watch-server.ps1 saved (threads-NNNN.txt, the header lines of jcmd
// Thread.print with each thread's cpu=) and prints CPU seconds per thread group between two snapshots: C2ME workers,
// G1 concurrent marking, G1 parallel (pause) threads, C2 and C1 compilers, the server thread, the rest. With a
// unibench results JSON it picks the snapshots nearest the timed generation's start and end.
//   node thread-cpu.js <watch dir> [<results .json>]
const fs = require('fs');
const path = require('path');
const [dir, resFile] = process.argv.slice(2);
const snaps = fs.readdirSync(dir).filter((f) => /^threads-\d+\.txt$/.test(f)).sort().map((f) => {
  const lines = fs.readFileSync(path.join(dir, f), 'utf8').replace(/^\uFEFF/, '').split(/\r?\n/);
  const at = Date.parse(lines[0].replace(/^# /, ''));
  const threads = new Map();
  for (const l of lines.slice(1)) {
    const m = l.match(/^"([^"]+)".*?(?: #(\d+))?.*?cpu=([\d.]+)ms/);
    const id = l.match(/nid=(\d+)/);
    if (m && id) threads.set(`${m[1]}|${id[1]}`, Number(m[3]) / 1000);
  }
  return { f, at, threads };
});
const group = (name) => {
  if (/^c2me-worker/.test(name)) return 'c2me workers';
  if (/^G1 Conc/.test(name)) return 'G1 concurrent mark';
  if (/^GC Thread/.test(name)) return 'G1 parallel (pauses)';
  if (/^G1 /.test(name)) return 'G1 other';
  if (/^C2 Compiler/.test(name)) return 'C2 compiler';
  if (/^C1 Compiler/.test(name)) return 'C1 compiler';
  if (name === 'Server thread') return 'server thread';
  if (/^VM Thread/.test(name)) return 'VM thread';
  if (/^(JFR|spark)/.test(name)) return 'profilers';
  return 'other';
};
let a = snaps[0], b = snaps[snaps.length - 1];
if (resFile) {
  const r = JSON.parse(fs.readFileSync(resFile, 'utf8'));
  const t0 = Date.parse(r.started), t1 = t0 + r.pregen.seconds * 1000;
  const near = (t) => snaps.reduce((p, q) => (Math.abs(q.at - t) < Math.abs(p.at - t) ? q : p));
  a = near(t0); b = near(t1);
  console.log(`timed generation ${r.pregen.seconds} s, ${r.pregen.done} chunks; snapshots ${a.f} (${((a.at - t0) / 1000).toFixed(1)} s from start) to ${b.f} (${((b.at - t1) / 1000).toFixed(1)} s from end)`);
}
const wall = (b.at - a.at) / 1000;
const sums = new Map();
for (const [k, cpu] of b.threads) {
  const before = a.threads.get(k) || 0;
  const g = group(k.split('|')[0]);
  sums.set(g, (sums.get(g) || 0) + Math.max(0, cpu - before));
}
let total = 0;
for (const v of sums.values()) total += v;
console.log(`window ${wall.toFixed(1)} s; CPU s by group (cores = CPU s / window):`);
for (const [g, v] of [...sums.entries()].sort((p, q) => q[1] - p[1])) console.log(`  ${g.padEnd(22)} ${v.toFixed(1).padStart(8)} s  ${(v / wall).toFixed(2).padStart(6)} cores`);
console.log(`  ${'total'.padEnd(22)} ${total.toFixed(1).padStart(8)} s  ${(total / wall).toFixed(2).padStart(6)} cores`);