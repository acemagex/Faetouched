// How evenly the pictures come, round by round: the small steady stutter that a count of late frames (50 ms and more) can't see.
//   node prototypes/performance/pace.js <run> [--phase <regex>] [--hz 60]
// short/s   pictures a second that are missing from the screen's rate; below 0 there are more pictures than the screen can show
// miss/s    pictures that took 1.25 refreshes or more, so that at least one refresh had no new picture; then the same split in two:
// work      the picture's own work took more than 0.75 of a refresh
// waits     its work was short, and the time went into the wait for the screen (swap) or for the game's own limit (limiter)
// uneven    handed over less than 0.84 or more than 1.14 refreshes after the one before (14 and 19 ms at 60 Hz)
// too long  the picture's work alone took longer than a refresh
// The times are those of the drawing thread. What a screen shows, and when, no program inside the game can see.
'use strict';
const fs = require('fs');
const path = require('path');
const env = require('./env.js');

const args = process.argv.slice(2);
const flag = (n) => { const i = args.indexOf('--' + n); return i < 0 ? undefined : args.splice(i, 2)[1]; };
const only = new RegExp(flag('phase') || '.'), refresh = 1000 / Number(flag('hz') || 60);
if (!args[0]) env.fail('pace.js <run> [--phase <regex>] [--hz 60]');
const dir = path.join(env.work(), 'runs', args[0]);
const lines = (file) => fs.readFileSync(path.join(dir, file), 'utf8').split(/\r?\n/).filter(Boolean);
const names = lines('columns.txt').find((l) => l.startsWith('frames ')).slice(7).split(',');
const phaseName = new Map(lines('phases.csv').slice(1).map((l) => l.split(',')).map((c) => [Number(c[0]), c[1]]));
const b = fs.readFileSync(path.join(dir, 'frames.bin')), row = names.length * 8;
const at = (o, c) => Number(b.readBigInt64LE(o + names.indexOf(c) * 8)) / 1e6;
const id = (o) => Number(b.readBigInt64LE(o + names.indexOf('phase') * 8));

const rounds = new Map();
for (let o = 0; o + 2 * row <= b.length; o += row) {
  const phase = id(o);
  if (!only.test(phaseName.get(phase) || '?') || id(o + row) !== phase) continue; // the last frame of a phase runs into the next
  const next = at(o + row, 'start'), length = next - at(o, 'start'), limiter = at(o, 'limiter');
  if (!rounds.has(phase)) rounds.set(phase, []);
  rounds.get(phase).push({ length, work: length - at(o, 'swap') - limiter, handed: next - limiter });
}
const seen = new Map();
console.log('round'.padEnd(16) + ['seconds', 'pictures', 'short/s', 'miss/s', 'work', 'waits', 'uneven', 'too long'].map((h) => h.padStart(10)).join(''));
for (const [phase, f] of rounds) {
  const name = phaseName.get(phase), n = (seen.get(name) || 0) + 1, s = f.reduce((a, x) => a + x.length, 0) / 1000;
  seen.set(name, n);
  const missed = f.filter((x) => x.length > 1.25 * refresh), byWork = missed.filter((x) => x.work > 0.75 * refresh).length;
  const gaps = f.slice(1).map((x, i) => (x.handed - f[i].handed) / refresh);
  const percent = (part, all) => (all ? (100 * part) / all : 0).toFixed(1) + '%';
  console.log(`${name} ${n}`.padEnd(16) + [s.toFixed(1), f.length, ((s * 1000) / refresh / s - f.length / s).toFixed(2), (missed.length / s).toFixed(2), (byWork / s).toFixed(2),
    ((missed.length - byWork) / s).toFixed(2), percent(gaps.filter((g) => g < 0.84 || g >= 1.14).length, gaps.length), percent(f.filter((x) => x.work > refresh).length, f.length)].map((v) => String(v).padStart(10)).join(''));
}
