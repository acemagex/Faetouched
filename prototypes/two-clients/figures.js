// The figures of pack runs with different heaps, as Markdown. See README.md.
//
//   node figures.js <results folder>... [--than <trial>]      a line for each run, then the middle one of each trial and how far its runs
//                                                             lie apart. --than: that trial is the reference. A figure outside the range
//                                                             of its runs is bold, and each middle one is compared with its middle one
//
// Reads what run.js kept of ../performance/run.js with a scene like fresh-world.txt: a world made, "measure" parts, saved and closed.
// Parts of the same name are counted as one, and the land has to be there after each "settle".
// In a step of two it reads both halves; a runner without run.json (wicket-title) is left out, its facts stand in "run.js table".
'use strict';
const fs = require('fs');
const path = require('path');
const { spawnSync } = require('child_process');

const argv = process.argv.slice(2), i = argv.indexOf('--than'), than = i < 0 ? null : argv.splice(i, 2)[1];
const analyze = path.join(__dirname, '../performance/analyze.js');
const middle = (a) => { const s = a.filter(Number.isFinite).sort((x, y) => x - y); return s.length ? (s[(s.length - 1) >> 1] + s[s.length >> 1]) / 2 : NaN; };
const LEAST_DRAWN = 200; // sections of land in the picture after each wait
const MONTHS = 'JanFebMarAprMayJunJulAugSepOctNovDec';
const when = (line) => { const m = /^\[(\d\d)(\w{3})(\d{4}) (\d\d):(\d\d):(\d\d)\.(\d+)\]/.exec(line); return m ? new Date(m[3], MONTHS.indexOf(m[2]) / 3, m[1], m[4], m[5], m[6], m[7]).getTime() : NaN; };

/** Frames, slowest 1% and memory stops of each measured part, as ../performance/analyze.js gives them. */
function parts(stepFolder, name) {
  const r = spawnSync(process.execPath, [analyze, name, '--together', '--work', stepFolder], { encoding: 'utf8', maxBuffer: 1 << 26 });
  if (r.status !== 0) throw new Error(`analyze.js on ${stepFolder}: ${r.stderr.slice(0, 300)}`);
  const got = {};
  for (const block of r.stdout.split(/^## /m).slice(1)) {
    const lines = block.split(/\r?\n/), values = lines.filter((l) => l.startsWith(name + ' ')).map((l) => l.trim().split(/\s+/).slice(1).map(Number));
    if (values.length === 3) got[lines[0].trim()] = { fps: values[0][0], low: values[0][1], longest: values[0][4], tps: values[2][7], stop: values[2][13], stopsMs: values[2][12], processors: values[2][17] };
  }
  return got;
}

function read(stepFolder, name, step) {
  const dir = path.join(stepFolder, 'runs', name), log = fs.readFileSync(path.join(dir, 'latest.log'), 'utf8').split(/\r?\n/), run = JSON.parse(fs.readFileSync(path.join(dir, 'run.json'), 'utf8'));
  const at = (s) => when(log.find((l) => l.includes(s)) || ''), own = step.runs.find((r) => r.name === name);
  const scene = fs.readFileSync(path.join(dir, 'probe.txt'), 'utf8'), names = [...new Set([...scene.matchAll(/^measure (\S+)/gm)].map((m) => m[1]))], all = parts(stepFolder, name);
  // a run that flew ahead of its land held less of it, and needed less memory: each wait for land has to end before its limit, with as many
  // sections loaded as the scene names ("settle <seconds> <sections>")
  const limits = [...scene.matchAll(/^settle (\d+)(?: (\d+))?/gm)].map((m) => [Number(m[1]), Number(m[2] || 0)]), waits = log.map((l) => /SETTLED after (\d+) s, C: (\d+)\/(\d+)/.exec(l)).filter(Boolean).map((m) => m.slice(1).map(Number));
  const places = log.filter((l) => l.includes('client pos=')).map((l) => /client pos=\(([-\d.]+), ([-\d.]+), ([-\d.]+)/.exec(l)).filter(Boolean).map((m) => m.slice(1).map(Number));
  const wrong = [
    run.exit !== 0 && `exit ${run.exit}`, run.stopped && `stopped: ${run.stopped}`, run.failed && `${run.failed} failed steps`, !log.some((l) => l.includes('STEP quit')) && 'never got to quit',
    log.some((l) => /OutOfMemoryError/.test(l)) && 'OUT OF MEMORY', log.some((l) => /Preparing crash report|#@!@#/.test(l)) && 'crashed',
    places.some((p, k) => k && Math.hypot(...p.map((x, n) => x - places[k - 1][n])) < 16) && 'stood still where it should fly', names.some((n) => !all[n]) && 'a measured part is missing',
    waits.length !== limits.length && `${waits.length} of ${limits.length} waits for land`, waits.some(([s, drawn, loaded], k) => s >= limits[k]?.[0] || drawn < LEAST_DRAWN || (limits[k]?.[1] && loaded !== limits[k][1])) && 'THE LAND WAS NOT THERE',
    own.memory && own.memory.fullOwn.length && `${own.memory.fullOwn.length} full clean-ups of Java's own accord`,
  ].filter(Boolean);
  return {
    trial: name, run: path.basename(stepFolder), note: step.note || '', before: step.freeGb, heap: run.options.xmx || 'default', verdict: wrong.join(', ') || 'passed',
    figures: {
      'menu s': (at('STEP ') - Date.parse(run.start)) / 1000, 'world s': (at('IN WORLD') - at('STEP world ')) / 1000, 'save s': (at('STEP quit') - at('STEP savequit')) / 1000, 'whole run s': run.seconds,
      ...Object.fromEntries(names.filter((n) => all[n]).flatMap((n) => [[n + ' fps', all[n].fps], [n + ' slowest 1%', all[n].low], [n + ' longest frame ms', all[n].longest], [n + ' stop ms', all[n].stop], [n + ' ticks/s', all[n].tps]])),
      ...(waits.length && { 'least drawn': Math.min(...waits.map((w) => w[1])), 'longest wait for land s': Math.max(...waits.map((w) => w[0])), 'all waits s': waits.reduce((a, w) => a + w[0], 0) }),
      'heap held MB': own.memory ? own.memory.heapMb : NaN, 'least free GB': step.leastFreeGb, 'least card MB': step.leastCardMb,
    },
  };
}

const runs = [];
for (const folder of argv) for (const d of fs.readdirSync(folder).sort()) {
  const at = path.join(path.resolve(folder), d), file = path.join(at, 'step.json');
  if (!fs.existsSync(file)) continue;
  const step = JSON.parse(fs.readFileSync(file, 'utf8'));
  for (const r of step.runs) if (fs.existsSync(path.join(at, 'runs', r.name, 'run.json'))) runs.push(read(at, r.name, step));
}
if (!runs.length) { console.error('no pack run was kept there'); process.exit(1); }
const columns = [...new Set(runs.flatMap((r) => Object.keys(r.figures)))], show = (x) => (!Number.isFinite(x) ? '-' : Math.abs(x) < 100 ? x.toFixed(1) : x.toFixed(0));
const line = (cells) => console.log(`| ${cells.join(' | ')} |`);
const MEMORY = ['heap held MB', 'least free GB', 'least card MB']; // what a smaller heap is meant to change: never marked
const reference = runs.filter((r) => r.trial === than);
/** Bold where the reference runs never were. They show how much equal runs differ; whether a mark matters is for the reader to say. */
function marked(r, c) {
  const seen = reference.map((x) => x.figures[c]).filter(Number.isFinite), x = r.figures[c], text = show(x);
  return !seen.length || r.trial === than || MEMORY.includes(c) || !Number.isFinite(x) || (x >= Math.min(...seen) && x <= Math.max(...seen)) ? text : `**${text}**`;
}
if (than && !reference.length) { console.error(`no trial ${than}`); process.exit(1); }
if (than) console.log(`Bold: outside the range of the ${reference.length} runs of ${than}.\n`);
line(['run', 'note', 'free before, GB', 'heap', 'verdict', ...columns]);
line(['---', '---', '---:', '---:', '---', ...columns.map(() => '---:')]);
for (const r of runs) line([r.run, r.note, show(r.before), r.heap, r.verdict, ...columns.map((c) => marked(r, c))]);

const trials = [...new Set(runs.map((r) => r.trial))], of = (t, c) => runs.filter((r) => r.trial === t).map((r) => r.figures[c]).filter(Number.isFinite);
console.log('\nThe middle one of each, and in brackets how far its runs lie apart (largest less smallest, in % of the middle one):\n');
line(['trial', 'runs', ...columns]);
line(['---', '---:', ...columns.map(() => '---:')]);
for (const t of trials) line([t, runs.filter((r) => r.trial === t).length, ...columns.map((c) => { const v = of(t, c), m = middle(v); return v.length ? `${show(m)} (${(100 * (Math.max(...v) - Math.min(...v)) / m).toFixed(0)})` : '-'; })]);
if (than) {
  console.log(`\nThe middle one beside that of ${than}, in %:\n`);
  line(['trial', ...columns]);
  line(['---', ...columns.map(() => '---:')]);
  for (const t of trials.filter((x) => x !== than)) line([t, ...columns.map((c) => { const d = 100 * (middle(of(t, c)) / middle(of(than, c)) - 1); return Number.isFinite(d) ? `${d >= 0 ? '+' : ''}${d.toFixed(0)}` : '-'; })]);
}
