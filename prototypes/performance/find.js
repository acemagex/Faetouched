// Where a text (a class, a method, a mod ID) stands in the stacks of late frames and ticks, over any number of runs.
//   node prototypes/performance/find.js <run|all> [run ...] --names <file>      one name a line: "label = regular expression"
//   node prototypes/performance/find.js <run|all> [run ...] --text <expression>
// "looks" is the share of all looks whose stack holds the text anywhere, "late" the number of late frames or ticks with at least one such look.
// "fills" counts those in which at least half of the looks hold it, three looks or more: there it may be the cause. --lines n prints the n most frequent lines that matched.
// These stacks exist only while a frame or tick is late. A name that isn't found cost nothing there; it may still cost a little in every frame.
'use strict';
const fs = require('fs');
const path = require('path');
const env = require('./env.js');

const argv = process.argv.slice(2);
const opt = (name) => { const i = argv.indexOf('--' + name); return i < 0 ? undefined : argv.splice(i, 2)[1]; };
const file = opt('names'), text = opt('text'), show = Number(opt('lines') || 0);
if (!argv.length || !(file || text)) env.fail('find.js <run|all> [run ...] --names <file> | --text <expression>');
const names = (file ? fs.readFileSync(file, 'utf8').split(/\r?\n/).filter((l) => l.trim() && l[0] !== '#') : [`${text} = ${text}`]).map((l) => {
  const at = l.indexOf(' = ');
  if (at < 0) env.fail(`no " = " in: ${l}`);
  return { label: l.slice(0, at).trim(), re: new RegExp(l.slice(at + 3).trim()) };
});
const base = path.join(env.work(), 'runs');
const whole = (r) => ['samples.csv', 'stacks.txt', 'phases.csv'].every((f) => fs.existsSync(path.join(base, r, f)));
const runs = argv[0] === 'all' ? fs.readdirSync(base).filter(whole) : argv;

/** thread -> { looks, late: beat -> looks } and label -> thread -> { looks, late: beat -> looks, where: phase -> looks, lines: line -> looks } */
const up = (map, key) => map.set(key, (map.get(key) || 0) + 1);
const all = {}, found = new Map(names.map((n) => [n.label, {}]));
for (const run of runs) {
  if (!whole(run)) env.fail(`${run}: no stacks`);
  const read = (f) => fs.readFileSync(path.join(base, run, f), 'utf8').split(/\r?\n/);
  const phases = new Map(read('phases.csv').slice(1).filter(Boolean).map((l) => l.split(',')).map((p) => [p[0], p[1]]));
  const hits = new Map(); // stack -> labels
  let id = null, lines = [];
  const close = () => { if (id !== null) { const s = lines.join('\n'), l = names.filter((n) => n.re.test(s)).map((n) => ({ label: n.label, line: (lines.find((x) => n.re.test(x)) || lines[0]).trim() })); if (l.length) hits.set(id, l); } };
  for (const l of read('stacks.txt')) { if (l[0] === '#') { close(); id = l.slice(1); lines = []; } else lines.push(l); }
  close();
  for (const l of read('samples.csv').slice(1)) {
    const [ns, phase, thread, , age, stack] = l.split(',');
    const name = phases.get(phase);
    if (!name || name === '-' || name === 'start') continue;
    const beat = run + thread + Math.round((Number(ns) / 1e6 - Number(age)) / 4); // looks at the same frame began it at the same time, to a few ms
    const t = all[thread] = all[thread] || { looks: 0, late: new Map() };
    t.looks++; up(t.late, beat);
    for (const { label, line } of hits.get(stack) || []) {
      const f = found.get(label), x = f[thread] = f[thread] || { looks: 0, late: new Map(), where: new Map(), lines: new Map() };
      x.looks++; up(x.late, beat); up(x.where, `${run} ${name}`); up(x.lines, line);
    }
  }
}
console.log(`${runs.length} runs: ${Object.entries(all).map(([t, x]) => `${t} ${x.looks} looks at about ${x.late.size} late ones`).join(', ')}`);
for (const [label, f] of found) {
  if (!Object.keys(f).length) { console.log(`${label.padEnd(34)} not found`); continue; }
  for (const [thread, x] of Object.entries(f)) {
    const where = [...x.where].sort((a, b) => b[1] - a[1]);
    console.log(`${label.padEnd(34)} ${thread.padEnd(7)} ${String(x.looks).padStart(6)} looks (${(100 * x.looks / all[thread].looks).toFixed(2)}%), about ${x.late.size} late, fills ${[...x.late].filter(([b, n]) => n >= 3 && n >= all[thread].late.get(b) / 2).length}; ${where.slice(0, 4).map(([p, n]) => `${p} ${n}`).join(', ')}${where.length > 4 ? `, and ${where.length - 4} more` : ''}`);
    for (const [l, n] of [...x.lines].sort((a, b) => b[1] - a[1]).slice(0, show)) console.log(`      ${String(n).padStart(5)} ${l}`);
  }
}
