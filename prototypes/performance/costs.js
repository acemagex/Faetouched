// The tables of /snag costs from one or more runs, side by side: what each mod costs in a frame and in a tick, by place.
//   node prototypes/performance/costs.js <run> [run ...] [--top 25] [--md]
// Every figure is the middle one of the runs; with two runs or more the lowest and the highest stand behind it. A dash means that no look found the mod.
'use strict';
const fs = require('fs');
const path = require('path');
const env = require('./env.js');

const args = process.argv.slice(2);
const flag = (name) => { const i = args.indexOf('--' + name); return i < 0 ? undefined : args.splice(i, 2)[1]; };
const top = Number(flag('top') || 25);
const md = args.includes('--md');
const runs = args.filter((a) => !a.startsWith('--'));
if (!runs.length) env.fail('costs.js <run> [run ...]');

/** place -> { frame: [..], tick: [..], looks: [..], mods: mod -> {frame: [..], tick: [..]}, threads: name -> [..] }, one value a run */
const places = new Map();
for (const run of runs) {
  const dir = fs.existsSync(path.join(run, 'debug.log')) ? run : path.join(env.work(), 'runs', run);
  let now = null;
  for (const l of fs.readFileSync(path.join(dir, 'debug.log'), 'utf8').split(/\r?\n/)) {
    let m = /COSTS at \d+ \d+ s place=(.*) frame=([\d.]+) tick=([\d.]+) looks=(\d+)(?: stopped=(-?[\d.]+) stops=([\d.]+))?/.exec(l);
    if (m) {
      now = places.get(m[1]) || { runs: 0, frame: [], tick: [], looks: [], stopped: [], mods: new Map(), threads: new Map() };
      places.set(m[1], now);
      now.runs++; now.frame.push(Number(m[2])); now.tick.push(Number(m[3])); now.looks.push(Number(m[4])); if (Number(m[5]) >= 0) now.stopped.push(100 * Number(m[5]));
      continue;
    }
    if (!now) continue;
    m = /COSTS   mod (\S+) frame=([\d.]+) tick=([\d.]+)(?: at=(\S+) (\d+)%)?/.exec(l);
    if (m) {
      const x = now.mods.get(m[1]) || { frame: [], tick: [], places: new Map() };
      x.frame.push(Number(m[2])); x.tick.push(Number(m[3])); now.mods.set(m[1], x);
      if (m[4] && m[4] !== '-') x.places.set(m[4], [...(x.places.get(m[4]) || []), Number(m[5])]);
      continue;
    }
    m = /COSTS   threads (.+) processors=([\d.]+)/.exec(l);
    if (m) { const x = now.threads.get(m[1]) || []; x.push(Number(m[2])); now.threads.set(m[1], x); }
  }
}
if (!places.size) env.fail('no table of /snag costs in ' + runs.join(', '));

const middle = (a) => { const s = [...a].sort((x, y) => x - y); return s.length % 2 ? s[s.length >> 1] : (s[s.length / 2 - 1] + s[s.length / 2]) / 2; };
/** A run in which no look found the mod counts as 0. */
const cell = (values, n) => {
  const all = [...values, ...Array(Math.max(0, n - values.length)).fill(0)], mid = middle(all);
  if (!all.some((x) => x > 0)) return '-';
  return mid.toFixed(2) + (n > 1 ? ` (${Math.min(...all).toFixed(2)} to ${Math.max(...all).toFixed(2)})` : '');
};
const line = (cells, widths) => (md ? `| ${cells.join(' | ')} |` : cells.map((c, i) => (i ? String(c).padStart(widths[i]) : String(c).padEnd(widths[i]))).join('  '));

for (const [place, p] of places) {
  console.log(`\n${md ? '### ' : ''}${place}: a frame ${cell(p.frame, p.runs)} ms, a tick ${cell(p.tick, p.runs)} ms (${p.runs} run(s), ${p.looks.join(' and ')} looks)${p.stopped.length ? `; the whole game stood still for ${cell(p.stopped, p.stopped.length)}% of the time` : ''}\n`);
  const w = [34, 24, 24];
  const placed = [...p.mods.values()].some((x) => x.places.size);
  const where = (x) => (placed ? [[...x.places].sort((a, b) => b[1].length - a[1].length || middle(b[1]) - middle(a[1])).slice(0, 2).map(([at, share]) => (md ? '`' + at + '`' : at) + ` ${middle(share).toFixed(0)}%`).join(', ')] : []);
  console.log(line(['Mod', 'ms a frame', 'ms a tick', ...(placed ? ['Seen most often in'] : [])], w));
  if (md) console.log('|---|---|---|' + (placed ? '---|' : ''));
  const weight = ([, x]) => middle([...x.frame, ...Array(p.runs - x.frame.length).fill(0)]) / Math.max(0.01, middle(p.frame)) + middle([...x.tick, ...Array(p.runs - x.tick.length).fill(0)]) / Math.max(0.01, middle(p.tick));
  for (const [mod, x] of [...p.mods].sort((a, b) => weight(b) - weight(a)).slice(0, top)) console.log(line([mod === '-' ? 'Minecraft itself' : mod, cell(x.frame, p.runs), cell(x.tick, p.runs), ...where(x)], w));
  if (p.threads.size) {
    console.log();
    console.log(line(['Threads beside the game', 'processors'], w));
    if (md) console.log('|---|---|');
    for (const [name, x] of [...p.threads].sort((a, b) => middle(b[1]) - middle(a[1])).slice(0, 12)) console.log(line([name, cell(x, p.runs)], w));
  }
}
