// B-109 diagnosis: aggregates execution samples (or allocation samples) from a flight recording by stack, so two
// launches can be compared method by method. Runs the JDK's `jfr print` itself and streams its text output.
//   node jfr-stacks.js <rec.jfr> [--event jdk.ExecutionSample] [--depth 12] [--from HH:MM:SS --to HH:MM:SS]
//        [--thread c2me-worker] [--top 40] [--frame <regex>]   (--frame: callers of samples whose stack holds it)
// --from and --to are local times, as `jfr print` shows startTime (not UTC, which the benchmark's results use).
// Prints the top frames ("self"), the frames anywhere on the stack ("total", each counted once per sample), and with
// --frame the commonest stack slices from that frame down to the caller.
const { spawn } = require('child_process');
const path = require('path');
const readline = require('readline');
const args = process.argv.slice(2);
const opt = (k, d) => { const i = args.indexOf(k); return i >= 0 ? args[i + 1] : d; };
const file = args[0];
const event = opt('--event', 'jdk.ExecutionSample');
const depth = Number(opt('--depth', '12'));
const from = opt('--from', null), to = opt('--to', null);
const thread = new RegExp(opt('--thread', 'c2me-worker'));
const top = Number(opt('--top', '40'));
const frameRe = opt('--frame', null) ? new RegExp(opt('--frame', null)) : null;
const down = args.includes('--down'); // --down: the slice from that frame into its callees instead of its callers
const jfr = path.join(process.env.APPDATA, 'PrismLauncher', 'java', 'java-runtime-delta', 'bin', 'jfr.exe');
const p = spawn(jfr, ['print', '--events', event, '--stack-depth', String(depth), file]);
const rl = readline.createInterface({ input: p.stdout });
const self = new Map(), total = new Map(), slices = new Map(), weights = new Map();
let n = 0, kept = 0, cur = null;
const add = (m, k, v = 1) => m.set(k, (m.get(k) || 0) + v);
const clean = (f) => f.replace(/\s+line: \d+.*$/, '').replace(/^\s+/, '');
function finish() {
  if (!cur) return;
  n++;
  const t = cur.time;
  if ((from && t < from) || (to && t > to) || !thread.test(cur.thread || '')) { cur = null; return; }
  kept++;
  const w = cur.weight || 1;
  const fr = cur.frames.map(clean);
  if (fr.length) add(self, fr[0], w);
  for (const f of new Set(fr)) add(total, f, w);
  if (cur.cls) add(weights, cur.cls, w);
  if (frameRe) {
    const i = fr.findIndex((f) => frameRe.test(f));
    const short = (f) => f.replace(/\(.*\)$/, '').split('.').slice(-2).join('.');
    if (i >= 0) add(slices, down ? fr.slice(Math.max(0, i - 7), i + 1).reverse().map(short).join(' > ') : fr.slice(i, i + 8).map(short).join(' < '), w);
  }
  cur = null;
}
rl.on('line', (l) => {
  if (/^\S+ \{$/.test(l)) { finish(); cur = { frames: [], inStack: false }; return; }
  if (!cur) return;
  let m;
  if ((m = l.match(/^\s+startTime = (\d\d:\d\d:\d\d)/))) cur.time = m[1];
  else if ((m = l.match(/^\s+(?:sampledThread|eventThread) = "([^"]+)"/))) cur.thread = m[1];
  else if ((m = l.match(/^\s+objectClass = (\S+)/))) cur.cls = m[1];
  else if ((m = l.match(/^\s+weight = ([\d.]+) (\w+)/))) cur.weight = Number(m[1]) * ({ bytes: 1, kB: 1e3, MB: 1e6, GB: 1e9 }[m[2]] || 1);
  else if (/^\s+stackTrace = \[/.test(l)) cur.inStack = true;
  else if (cur.inStack && /^\s+\]/.test(l)) cur.inStack = false;
  else if (cur.inStack && /\S/.test(l) && !/^\s+\.\.\.$/.test(l)) cur.frames.push(l);
});
rl.on('close', () => {
  finish();
  const show = (title, m) => {
    let sum = 0;
    for (const v of m.values()) sum += v;
    console.log(`\n${title}`);
    for (const [k, v] of [...m.entries()].sort((a, b) => b[1] - a[1]).slice(0, top)) console.log(`  ${(100 * v / (kept ? (event === 'jdk.ExecutionSample' ? kept : sum) : 1)).toFixed(2).padStart(6)}%  ${String(Math.round(v)).padStart(12)}  ${k.slice(0, 230)}`);
  };
  console.log(`${event}: ${n} events, ${kept} in the window and thread filter`);
  show('top frame (self)', self);
  show('anywhere on the stack (total)', total);
  if (weights.size) show('by object class (weight)', weights);
  if (frameRe) show(`stack slices from ${frameRe}`, slices);
});