// B-109 diagnosis: the G1 heap over time in a flight recording: committed heap size, heap used after each GC, the
// number of young GCs and concurrent cycles, per 10-second window (local time, as jfr prints it).
//   node jfr-heap.js <rec.jfr>
const { spawn } = require('child_process');
const path = require('path');
const readline = require('readline');
const file = process.argv[2];
const jfr = path.join(process.env.APPDATA, 'PrismLauncher', 'java', 'java-runtime-delta', 'bin', 'jfr.exe');
const p = spawn(jfr, ['print', '--events', 'jdk.GCHeapSummary,jdk.GarbageCollection,jdk.G1HeapSummary', file]);
const rl = readline.createInterface({ input: p.stdout });
const win = new Map();
let cur = null;
const size = (s) => { const m = s.match(/([\d.]+) (bytes|kB|MB|GB)/); return m ? Number(m[1]) * { bytes: 1, kB: 1e3, MB: 1e6, GB: 1e9 }[m[2]] : NaN; };
const done = () => {
  if (!cur || !cur.time) { cur = null; return; }
  const k = cur.time.slice(0, 7) + '0';
  const w = win.get(k) || { young: 0, old: 0, committed: 0, usedAfter: [], gcPause: 0 };
  if (cur.type === 'GarbageCollection') { if (/G1New/.test(cur.name)) w.young++; if (/G1Old/.test(cur.name)) w.old++; w.gcPause += cur.pause || 0; }
  if (cur.type === 'GCHeapSummary') { if (cur.committed) w.committed = Math.max(w.committed, cur.committed); if (cur.when === 'After GC' && cur.used) w.usedAfter.push(cur.used); }
  win.set(k, w);
  cur = null;
};
rl.on('line', (l) => {
  let m;
  if ((m = l.match(/^jdk\.(\w+) \{$/))) { done(); cur = { type: m[1] }; return; }
  if (!cur) return;
  if ((m = l.match(/^\s+startTime = (\d\d:\d\d:\d\d)/))) cur.time = m[1];
  else if ((m = l.match(/^\s+name = "(\w+)"/))) cur.name = m[1];
  else if ((m = l.match(/^\s+when = "([^"]+)"/))) cur.when = m[1];
  else if ((m = l.match(/^\s+heapUsed = (.+)$/))) cur.used = size(m[1]);
  else if ((m = l.match(/^\s+committedSize = (.+)$/))) { if (!cur.committed) cur.committed = size(m[1]); }
  else if ((m = l.match(/^\s+sumOfPauses = ([\d.]+) ms/))) cur.pause = Number(m[1]);
});
rl.on('close', () => {
  done();
  console.log('window    young  conc  pauses ms  committed GB  used after GC GB (min-max)');
  for (const [k, w] of [...win.entries()].sort()) {
    const ua = w.usedAfter.length ? `${(Math.min(...w.usedAfter) / 1e9).toFixed(2)}-${(Math.max(...w.usedAfter) / 1e9).toFixed(2)}` : '-';
    console.log(`${k}  ${String(w.young).padStart(5)} ${String(w.old).padStart(5)} ${w.gcPause.toFixed(0).padStart(10)}  ${(w.committed / 1e9).toFixed(2).padStart(12)}  ${ua}`);
  }
});