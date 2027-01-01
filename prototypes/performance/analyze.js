// Reads what run.js kept. See README.md.
//
//   node analyze.js <run>...                    one table per phase: every run a line, with the numbers of frames and ticks
//   node analyze.js --md <run>...               the same as Markdown: median of the runs, lowest and highest behind it
//   node analyze.js --hitches <run>...          long frames and ticks a minute, and what stood behind each long frame
//   node analyze.js --causes <run>... [--phase <name>] [--thread render|server] [--kind hitch|pace]
//                                               the sampled stacks, by the mod that was running
//   node analyze.js --sums <run>... [--phase <name>]     time by name: HUD layers, KubeJS events, who waited for a chunk
//   --together beside a table: parts of the same name in one run count as one (a flight in stretches, with a wait between them)
//   node analyze.js --worst <run> [--phase <name>]       the longest frames and ticks, what they were doing
//
// A run is a folder's name under <work>/runs, or "a-*" for every run whose name starts so.
'use strict';
const fs = require('fs');
const path = require('path');
const env = require('./env.js');
const { owners, ownerOf } = require('./owner.js');

const runsDir = path.join(env.work(), 'runs');
const args = process.argv.slice(2);
const flag = (n) => { const i = args.indexOf('--' + n); if (i < 0) return null; const v = args[i + 1]; args.splice(i, 2); return v; };
flag('work');
const together = args.includes('--together') && args.splice(args.indexOf('--together'), 1).length > 0;
const onlyPhase = flag('phase'), onlyThread = flag('thread'), onlyKind = flag('kind'), top = Number(flag('top') || 25);
const mode = (args.find((a) => a.startsWith('--')) || '--table').slice(2);
const names = args.filter((a) => !a.startsWith('--')).flatMap((a) => (a.endsWith('*') ? fs.readdirSync(runsDir).filter((r) => r.startsWith(a.slice(0, -1))).sort() : [a]));

const ms = (ns) => ns / 1e6;
const sum = (a) => a.reduce((x, y) => x + y, 0);
const mean = (a) => (a.length ? sum(a) / a.length : 0);
const at = (sorted, q) => (sorted.length ? sorted[Math.min(sorted.length - 1, Math.floor(q * sorted.length))] : 0);
const median = (a) => { const s = [...a].sort((x, y) => x - y); return s.length % 2 ? s[(s.length - 1) / 2] : (s[s.length / 2 - 1] + s[s.length / 2]) / 2; };

function rows(file, columns) {
  if (!fs.existsSync(file)) return [];
  const b = fs.readFileSync(file), w = columns.length, out = [];
  for (let o = 0; o + w * 8 <= b.length; o += w * 8) {
    const r = {};
    for (let c = 0; c < w; c++) r[columns[c]] = Number(b.readBigInt64LE(o + c * 8));
    out.push(r);
  }
  return out;
}

function gcPauses(dir, clock) {
  const f = path.join(dir, 'perf-gc.log');
  if (!clock) return [];
  if (!fs.existsSync(f)) {
    // The recording jar cannot set Java's own log, so it writes the collections itself. "G1 Concurrent GC" is among the stops: Java reports
    // G1's two short stops under that name. These times are 20 to 55 ms early, since Java counts them from a moment it does not tell.
    const own = path.join(dir, 'gc.csv');
    return !fs.existsSync(own) ? [] : fs.readFileSync(own, 'utf8').split('\n').slice(1).filter((l) => l && !l.includes('Cycles')).map((l) => { const c = l.split(','); return { end: clock + (Number(c[0]) + Number(c[1])) * 1e6, ms: Number(c[1]), kind: c[3] }; });
  }
  const out = [];
  for (const l of fs.readFileSync(f, 'utf8').split(/\r?\n/)) {
    const p = /^\[(\d+)ns\].*\bPause (.+?) \d+M->\d+M\(\d+M\) ([\d.]+)ms/.exec(l);
    if (p) out.push({ end: Number(p[1]) + clock, ms: Number(p[3]), kind: p[2] });
    const s = /^\[(\d+)ns\].*Safepoint "(\w+)".*Total:\s+(\d+) ns/.exec(l);
    if (s && Number(s[3]) > 5e6) out.push({ end: Number(s[1]) + clock, ms: Number(s[3]) / 1e6, kind: 'safepoint ' + s[2], safepoint: true });
  }
  return out;
}

function load(name) {
  const dir = fs.existsSync(path.join(name, 'columns.txt')) ? name : path.join(runsDir, name); // or the folder of a recording
  const col = Object.fromEntries(fs.readFileSync(path.join(dir, 'columns.txt'), 'utf8').split(/\r?\n/).filter(Boolean).map((l) => [l.slice(0, l.indexOf(' ')), l.slice(l.indexOf(' ') + 1).split(',')]));
  const phases = fs.readFileSync(path.join(dir, 'phases.csv'), 'utf8').split(/\r?\n/).slice(1).filter(Boolean).map((l) => { const [id, n, ns] = l.split(','); return { id: Number(id), name: n, start: Number(ns) }; });
  phases.forEach((p, i) => { p.end = i + 1 < phases.length ? phases[i + 1].start : Infinity; });
  const frames = rows(path.join(dir, 'frames.bin'), col.frames);
  for (let i = 0; i + 1 < frames.length; i++) frames[i].length = frames[i + 1].start - frames[i].start;
  frames.pop();
  const ticks = rows(path.join(dir, 'ticks.bin'), col.ticks);
  const clock = col.clock ? Number(col.clock[0]) - Number(col.clock[1]) * 1e6 : null;
  const meter = fs.existsSync(path.join(dir, 'meter.csv')) ? fs.readFileSync(path.join(dir, 'meter.csv'), 'utf8').split(/\r?\n/).slice(1).filter(Boolean).map((l) => {
    const c = l.split(',');
    return { ns: Number(c[0]), phase: Number(c[1]), used: Number(c[2]), committed: Number(c[3]), gcMs: Number(c[4]), gcs: Number(c[5]), machine: Number(c[7]), game: Number(c[8]), threads: Object.fromEntries((c[9] || '').split(' ').filter(Boolean).map((t) => { const i = t.lastIndexOf('='); return [t.slice(0, i), Number(t.slice(i + 1))]; })) };
  }) : [];
  const run = fs.existsSync(path.join(dir, 'run.json')) ? JSON.parse(fs.readFileSync(path.join(dir, 'run.json'), 'utf8')) : {};
  return { name, dir, phases, frames, ticks, meter, gc: gcPauses(dir, clock), run };
}

const PARTS = ['tasks', 'tick', 'level', 'hud', 'screen', 'swap', 'limiter'];
const LEVEL = ['sky', 'terrain', 'entities', 'blockEntities', 'translucent', 'particles', 'weather'];

/** One phase, or several as if they were one: what lies between them doesn't count. */
function measure(r, ...ps) {
  // the first frame of a phase still carries the step that began it
  const of = (list, p) => list.filter((x) => x.phase === p.id).slice(1), f = ps.flatMap((p) => of(r.frames, p)), t = ps.flatMap((p) => of(r.ticks, p));
  if (f.length < 20) return null;
  const len = f.map((x) => ms(x.length)).sort((a, b) => a - b), total = sum(len);
  const worst = (q) => mean(len.slice(-Math.max(1, Math.round(len.length * q))));
  const tl = t.map((x) => ms(x.length)).sort((a, b) => a - b);
  const o = { frames: f.length, seconds: total / 1000, fps: f.length / (total / 1000), med: at(len, 0.5), low1: 1000 / worst(0.01), low01: 1000 / worst(0.001), p99: at(len, 0.99), max: at(len, 1) };
  for (const n of [33, 50, 100, 250, 1000]) o['over' + n] = len.filter((x) => x > n).length;
  o.work = mean(f.map((x) => ms(x.length - x.limiter - x.swap)));
  for (const k of [...PARTS, ...LEVEL]) o[k] = mean(f.map((x) => ms(x[k])));
  o.levelOther = o.level - sum(LEVEL.map((k) => o[k]));
  o.renderOther = mean(f.map((x) => ms(x.render))) - o.level - o.hud - o.screen;
  o.other = mean(f.map((x) => ms(x.length))) - o.tasks - o.tick - o.swap - o.limiter - mean(f.map((x) => ms(x.render)));
  const g = f.filter((x) => x.gpuFrame > 0);
  for (const k of ['gpuFrame', 'gpuLevel', 'gpuTerrain', 'gpuEntities', 'gpuTranslucent']) o[k] = g.length ? median(g.map((x) => ms(x[k]))) : NaN;
  o.ticks = t.length;
  if (t.length) {
    Object.assign(o, { tick50: tl.filter((x) => x > 50).length, tmean: mean(tl), tmed: at(tl, 0.5), tp95: at(tl, 0.95), tp99: at(tl, 0.99), tmax: at(tl, 1), tkube: mean(t.map((x) => ms(x.kubejs))), twait: mean(t.map((x) => ms(x.chunkWait))), tps: Math.min(20, t.length / (total / 1000)) });
    const grown = (k) => sum(ps.map((p) => of(r.ticks, p)).filter((x) => x.length).map((x) => x[x.length - 1][k] - x[0][k])) / (total / 1000);
    o.chunksNew = grown('chunksNew');
    o.chunksLoaded = grown('chunksLoaded');
  }
  const spans = ps.map((p) => [p.start, p.end === Infinity ? f[f.length - 1].start : p.end]), inside = (ns) => spans.some(([from, to]) => ns > from && ns < to);
  const gc = r.gc.filter((x) => !x.safepoint && inside(x.end)), sp = r.gc.filter((x) => x.safepoint && inside(x.end));
  Object.assign(o, { gcN: gc.length, gcMs: sum(gc.map((x) => x.ms)), gcMax: Math.max(0, ...gc.map((x) => x.ms)), safeMax: Math.max(0, ...sp.map((x) => x.ms)) });
  const m = r.meter.filter((x) => inside(x.ns));
  if (m.length > 1) {
    o.heapMax = Math.max(...m.map((x) => x.used));
    o.machine = 100 * mean(m.map((x) => x.machine));
    o.game = 100 * mean(m.map((x) => x.game));
    // what was allocated: the heap's growth between two looks, where no collection fell in between
    const grow = m.slice(1).map((x, i) => (x.gcs === 0 && x.phase === m[i].phase ? (x.used - m[i].used) / ((x.ns - m[i].ns) / 1e9) : null)).filter((x) => x !== null && x >= 0);
    o.alloc = grow.length ? median(grow) : NaN;
  }
  return o;
}

const FRAME = [['fps', 'fps', 1], ['1% low', 'low1', 1], ['0.1% low', 'low01', 1], ['median ms', 'med', 1], ['longest ms', 'max', 0], ['>33', 'over33', 0], ['>100', 'over100', 0], ['>250', 'over250', 0], ['>1000', 'over1000', 0], ['CPU ms', 'work', 1], ['GPU ms', 'gpuFrame', 1]];
const SPLIT = [['tasks', 'tasks', 2], ['client tick', 'tick', 2], ['terrain', 'terrain', 2], ['entities', 'entities', 2], ['block ent.', 'blockEntities', 2], ['transl.', 'translucent', 2], ['particles', 'particles', 2], ['weather', 'weather', 2], ['sky', 'sky', 2], ['level rest', 'levelOther', 2], ['HUD', 'hud', 2], ['screen', 'screen', 2], ['render rest', 'renderOther', 2], ['swap', 'swap', 2], ['limiter', 'limiter', 2], ['rest', 'other', 2], ['GPU terrain', 'gpuTerrain', 1], ['GPU ent.', 'gpuEntities', 1], ['GPU transl.', 'gpuTranslucent', 1]];
const TICK = [['tick mean', 'tmean', 1], ['median', 'tmed', 1], ['p95', 'tp95', 1], ['p99', 'tp99', 0], ['longest', 'tmax', 0], ['>50 ms', 'tick50', 0], ['ticks', 'ticks', 0], ['TPS', 'tps', 1], ['KubeJS', 'tkube', 2], ['chunk wait', 'twait', 2], ['new chunks/s', 'chunksNew', 1], ['GC n', 'gcN', 0], ['GC ms', 'gcMs', 0], ['GC longest', 'gcMax', 0], ['heap MB', 'heapMax', 0], ['alloc MB/s', 'alloc', 0], ['game CPU %', 'game', 0], ['all CPU %', 'machine', 0]];
/** A run's figures for a name: one for each phase that has it, or one for all of them. */
const figures = (r, n) => { const ps = r.phases.filter((p) => p.name === n); return !ps.length ? [] : together ? [measure(r, ...ps)] : ps.map((p) => measure(r, p)); };
const num = (v, d) => (v === undefined || Number.isNaN(v) ? '-' : v.toFixed(d));

function phaseNames(all) {
  const s = new Set();
  for (const r of all) for (const p of r.phases) if (p.name !== '-' && (!onlyPhase || p.name === onlyPhase)) s.add(p.name);
  return s;
}

function table(all) {
  for (const n of phaseNames(all)) {
    const got = all.flatMap((r) => figures(r, n).map((o) => [r.name, o])).filter((x) => x[1]);
    if (!got.length) continue;
    console.log(`\n## ${n}`);
    for (const set of [FRAME, SPLIT, TICK]) {
      console.log(['run'.padEnd(18), ...set.map((c) => c[0].padStart(11))].join(''));
      for (const [run, o] of got) console.log([run.padEnd(18), ...set.map((c) => num(o[c[1]], c[2]).padStart(11))].join(''));
    }
  }
}

function markdown(all) {
  for (const set of [FRAME, SPLIT, TICK]) {
    console.log(`\n| scene | runs | ${set.map((c) => c[0]).join(' | ')} |\n|---|---|${set.map(() => '---').join('|')}|`);
    for (const n of phaseNames(all)) {
      const got = all.flatMap((r) => figures(r, n)).filter(Boolean);
      if (!got.length) continue;
      console.log(`| ${n} | ${got.length} | ${set.map((c) => {
        const v = got.map((o) => o[c[1]]).filter((x) => x !== undefined && !Number.isNaN(x));
        if (!v.length) return '-';
        return v.length < 2 ? num(v[0], c[2]) : `${num(median(v), c[2])} (${num(Math.min(...v), c[2])}-${num(Math.max(...v), c[2])})`;
      }).join(' | ')} |`);
    }
  }
}

function stacksOf(r) {
  const out = new Map();
  let cur = null;
  for (const l of fs.readFileSync(path.join(r.dir, 'stacks.txt'), 'utf8').split(/\r?\n/)) {
    if (l.startsWith('#')) out.set(Number(l.slice(1)), (cur = []));
    else if (l) cur.push(l);
  }
  return out;
}

function samples(r) {
  const st = stacksOf(r), byId = new Map(r.phases.map((p) => [p.id, p.name]));
  return fs.readFileSync(path.join(r.dir, 'samples.csv'), 'utf8').split(/\r?\n/).slice(1).filter(Boolean).map((l) => {
    const c = l.split(',');
    return { ns: Number(c[0]), phase: byId.get(Number(c[1])), thread: c[2], kind: c[3], age: Number(c[4]), stack: st.get(Number(c[5])) };
  }).filter((s) => s.stack && (!onlyPhase || s.phase === onlyPhase) && (!onlyThread || s.thread === onlyThread) && (!onlyKind || s.kind === onlyKind));
}

const short = (l) => { const x = l.slice(l.indexOf('/') + 1, l.lastIndexOf(':')).split('.'); return x.slice(-2).join('.'); };

function causes(all) {
  const groups = new Map();
  for (const r of all) for (const s of samples(r)) {
    const key = `${s.phase} | ${s.thread} | ${s.kind}`;
    if (!groups.has(key)) groups.set(key, { n: 0, self: new Map(), all: new Map(), where: new Map() });
    const g = groups.get(key), o = owners(s.stack);
    g.n++;
    g.self.set(o.first, (g.self.get(o.first) || 0) + 1);
    for (const x of o.all) g.all.set(x, (g.all.get(x) || 0) + 1);
    const own = s.stack.filter((l) => ownerOf(l)).slice(0, 2).map((l) => `${ownerOf(l)}:${short(l)}`).join(' < ');
    const w = `${short(s.stack[0])} … ${own || s.stack.filter((l) => l.startsWith('minecraft/')).slice(0, 3).map(short).join(' < ')}`;
    g.where.set(w, (g.where.get(w) || 0) + 1);
  }
  const best = (m, n, k) => [...m].sort((a, b) => b[1] - a[1]).slice(0, k).map(([x, c]) => `${(100 * c / n).toFixed(1).padStart(6)}%  ${x}`).join('\n');
  for (const [k, g] of groups) if (g.n > 30) console.log(`\n## ${k}: ${g.n} samples\n-- the mod running (the topmost mod in the stack)\n${best(g.self, g.n, top)}\n-- anywhere in the stack\n${best(g.all, g.n, top)}\n-- places\n${best(g.where, g.n, top)}`);
}

function sums(all) {
  const by = new Map();
  for (const r of all) {
    const f = path.join(r.dir, 'sums.csv');
    if (!fs.existsSync(f)) continue;
    for (const l of fs.readFileSync(f, 'utf8').split(/\r?\n/).filter(Boolean)) {
      const [, p, key, ns, n] = l.split('\t');
      if (onlyPhase && p !== onlyPhase) continue;
      const k = p + '\t' + key;
      if (!by.has(k)) by.set(k, [0, 0]);
      by.get(k)[0] += Number(ns);
      by.get(k)[1] += Number(n);
    }
  }
  for (const n of phaseNames(all)) {
    const got = [...by].filter(([k]) => k.startsWith(n + '\t')).sort((a, b) => b[1][0] - a[1][0]).slice(0, top);
    if (got.length) console.log(`\n## ${n}\n${got.map(([k, v]) => `${ms(v[0]).toFixed(1).padStart(10)} ms ${String(v[1]).padStart(8)} x ${(v[0] / v[1] / 1000).toFixed(1).padStart(9)} us  ${k.slice(n.length + 1)}`).join('\n')}`);
  }
}

function worst(all) {
  for (const r of all) {
    const byId = new Map(r.phases.map((p) => [p.id, p.name])), sm = samples(r);
    const during = (from, to, thread) => {
      const got = sm.filter((s) => s.thread === thread && s.ns > from && s.ns < to), m = new Map();
      for (const s of got) { const w = s.stack.filter((l) => ownerOf(l)).slice(0, 3).map((l) => `${ownerOf(l)}:${short(l)}`).join(' < ') || s.stack.slice(0, 6).map(short).join(' < '); m.set(w, (m.get(w) || 0) + 1); }
      return [...m].sort((a, b) => b[1] - a[1]).slice(0, 3).map(([w, n]) => `${n}/${got.length} ${w}`).join(' ;; ');
    };
    const gcIn = (from, to) => sum(r.gc.filter((g) => !g.safepoint && g.end > from && g.end - g.ms * 1e6 < to).map((g) => g.ms));
    console.log(`\n# ${r.name}: longest frames`);
    for (const f of [...r.frames].filter((x) => byId.get(x.phase) !== '-' && (!onlyPhase || byId.get(x.phase) === onlyPhase)).sort((a, b) => b.length - a.length).slice(0, top)) {
      const parts = [...PARTS, ...LEVEL].filter((k) => k !== 'level' && f[k] > f.length * 0.1).map((k) => `${k} ${ms(f[k]).toFixed(0)}`).join(', ');
      console.log(`${ms(f.length).toFixed(0).padStart(6)} ms ${byId.get(f.phase).padEnd(12)} gc ${gcIn(f.start, f.start + f.length).toFixed(0)} | ${parts} | ${during(f.start, f.start + f.length, 'render')}`);
    }
    console.log(`\n# ${r.name}: longest ticks`);
    for (const t of [...r.ticks].filter((x) => byId.get(x.phase) !== '-' && (!onlyPhase || byId.get(x.phase) === onlyPhase)).sort((a, b) => b.length - a.length).slice(0, top)) {
      console.log(`${ms(t.length).toFixed(0).padStart(6)} ms ${byId.get(t.phase).padEnd(12)} gc ${gcIn(t.start, t.start + t.length).toFixed(0)} | kubejs ${ms(t.kubejs).toFixed(0)}, chunk wait ${ms(t.chunkWait).toFixed(0)} | ${during(t.start, t.start + t.length, 'server')}`);
    }
  }
}

// ---- hitches: how many a minute, and what stood behind each
const LIMITS = [50, 100, 250, 1000];

/** What a long frame was doing: the collector, or the part of the frame that took longest with the mod the samples name. */
function cause(r, f, sm) {
  const from = f.start, to = f.start + f.length, L = ms(f.length);
  const gc = sum(r.gc.filter((g) => !g.safepoint && g.end > from && g.end - g.ms * 1e6 < to).map((g) => g.ms));
  if (gc > 0.4 * L) return 'garbage collector';
  const parts = { 'tasks from other threads': f.tasks, 'client tick': f.tick, 'drawing terrain': f.terrain, 'drawing creatures': f.entities, 'drawing block entities': f.blockEntities, 'drawing see-through blocks': f.translucent, 'drawing particles': f.particles, HUD: f.hud, screen: f.screen, 'waiting for the graphics card (swap)': f.swap, 'frame limiter': f.limiter };
  parts['rest of drawing the world'] = f.level - f.sky - f.terrain - f.entities - f.blockEntities - f.translucent - f.particles - f.weather;
  parts['rest of the frame'] = f.length - f.tasks - f.tick - f.swap - f.limiter - f.render;
  const [part] = Object.entries(parts).sort((a, b) => b[1] - a[1])[0];
  const got = sm.filter((s) => s.ns > from && s.ns < to), who = new Map();
  for (const s of got) { const o = owners(s.stack).first; who.set(o, (who.get(o) || 0) + 1); }
  const first = [...who].sort((a, b) => b[1] - a[1])[0];
  return `${part} / ${first ? (first[1] >= got.length / 2 ? first[0] : 'several mods') : 'not sampled'}`;
}

function hitches(all) {
  for (const n of phaseNames(all)) {
    const lines = [], causes = new Map();
    for (const r of all) {
      const sm = samples(r).filter((s) => s.thread === 'render');
      for (const p of r.phases.filter((x) => x.name === n)) {
        const f = r.frames.filter((x) => x.phase === p.id).slice(1), t = r.ticks.filter((x) => x.phase === p.id).slice(1);
        if (f.length < 20) continue;
        const min = sum(f.map((x) => ms(x.length))) / 60000;
        const per = (list) => LIMITS.map((l) => (list.filter((x) => ms(x.length) > l).length / min).toFixed(1).padStart(8)).join('');
        const lost = sum(f.map((x) => Math.max(0, ms(x.length) - 50))) / min / 1000;
        lines.push(`${r.name.padEnd(18)}${per(f)}${Math.max(...f.map((x) => ms(x.length))).toFixed(0).padStart(9)}${lost.toFixed(2).padStart(9)}  |${per(t)}${Math.max(0, ...t.map((x) => ms(x.length))).toFixed(0).padStart(9)}`);
        for (const x of f.filter((y) => ms(y.length) > 50)) {
          const c = cause(r, x, sm);
          if (!causes.has(c)) causes.set(c, []);
          causes.get(c).push(ms(x.length));
        }
      }
    }
    if (!lines.length) continue;
    console.log(`\n## ${n}: hitches a minute\n${'run'.padEnd(18)}${LIMITS.map((l) => ('>' + l).padStart(8)).join('')}  longest  lost s   | ticks${LIMITS.map((l) => ('>' + l).padStart(8)).join('').slice(6)}  longest\n${lines.join('\n')}`);
    const total = sum([...causes.values()].flat());
    for (const [c, v] of [...causes].sort((a, b) => sum(b[1]) - sum(a[1])).slice(0, top)) console.log(`${(100 * sum(v) / total).toFixed(1).padStart(6)}% of the time in long frames, ${String(v.length).padStart(4)} frames, longest ${Math.max(...v).toFixed(0).padStart(5)} ms: ${c}`);
  }
}

const all = names.map(load);
if (!all.length) env.fail('no runs named; there are: ' + fs.readdirSync(runsDir).join(' '));
for (const r of all) if (r.run.quiet === false || r.run.stopped || r.run.failed) console.log(`NOTE ${r.name}: ${r.run.quiet === false ? 'the processor was not quiet before the start. ' : ''}${r.run.stopped ? 'stopped: ' + r.run.stopped + '. ' : ''}${r.run.failed ? r.run.failed + ' failed steps.' : ''}`);
({ table, md: markdown, hitches, causes, sums, worst })[mode](all);
