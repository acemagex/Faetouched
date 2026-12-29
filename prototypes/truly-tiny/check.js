// Judges a run of run.js.
//   node check.js <game folder of the run>
//   node check.js --self-test      each kind of fault planted in good results must be found, alone
// PASS and FAIL are judged; LOOK lines only say what happened. The pictures in shots/ are for eyes.
'use strict';
const fs = require('fs');
const path = require('path');

const SIZE = 1 / 32, TALL = 1.8 * SIZE, EYES = 1.62 * SIZE, RIM = 1 / 9;
const FIRST = ['straight', 'along', 'foot', 'ceiling', 'ceiling, ahead'];
const BEHIND = ['behind, back to the wall', 'behind, along the wall', 'behind, looking up', 'behind, under the ceiling'];
const near = (a, b, by) => typeof a === 'number' && Math.abs(a - b) <= by;

/** A share of sight lines must end beyond 140 blocks, or the far ridge isn't in the picture and nothing is shown. */
function hills(say, of) {
  for (const shaders of [false, true]) {
    for (const fov of [70, 110]) {
      const h = of('hills', { shaders, fov })[0];
      say(h && h.far > 0.03 && h.mended <= h.apart + 0.02, `${shaders ? 'with shaders' : 'without shaders'}, a view of ${fov}: hills up to 170 blocks away look as they do when the picture begins at 0.05`, h);
    }
  }
}

function lift(say, look, of) {
  for (const up of [false, true]) {
    const row = (l) => l && { on: l.on, aside: l.aside, apart: l.apart, travelled: l.travelled }, text = up ? 'up' : 'down';
    const l = of('lift', { up, size: SIZE })[0], full = of('lift', { up, size: 1 })[0];
    say(full && full.on, `a full-size player rides the lift ${text} (the control)`, row(full));
    say(l && l.on && l.travelled > (up ? 9 : 14), `a tiny one rides it ${text} for ${up ? 15 : 23} seconds`, row(l));
    look(`at a quarter, ${text}`, row(of('lift', { up, size: 0.25 })[0]));
  }
}

/** Only the far hills and the ride on the lift. */
function judgeOutside(all) {
  const out = [], say = (ok, name, row) => out.push({ kind: ok ? 'PASS' : 'FAIL', name, row: JSON.stringify(row) || 'missing' });
  const of = (part, want = {}) => all.filter((o) => o.part === part && Object.entries(want).every(([k, v]) => o[k] === v));
  hills(say, of);
  lift(say, (name, row) => out.push({ kind: 'LOOK', name, row: JSON.stringify(row) || 'missing' }), of);
  say(of('over').length === 1, 'the scene was played to its end', of('over')[0]);
  return out;
}

function judge(all) {
  const out = [], say = (ok, name, row) => out.push({ kind: ok ? 'PASS' : 'FAIL', name, row: JSON.stringify(row) || 'missing' });
  const look = (name, row) => out.push({ kind: 'LOOK', name, row: JSON.stringify(row) || 'missing' });
  const of = (part, want = {}) => all.filter((o) => o.part === part && Object.entries(want).every(([k, v]) => o[k] === v));

  for (const shaders of [false, true]) {
    const text = shaders ? 'with shaders' : 'without shaders', row = (v) => [v.what, v.through];
    const control = of('view', { shaders, control: true }).filter((v) => FIRST.includes(v.what));
    say(control.length === FIRST.length && control.some((v) => v.through > 0.02), `${text}: at 0.05 one sees through a block (so there is something to mend)`, control.map(row));
    for (const fov of [70, 110]) {
      for (const [who, names] of [['with one\'s own eyes', FIRST], ['from behind', BEHIND]]) {
        const got = of('view', { shaders, control: false, fov }).filter((v) => names.includes(v.what));
        say(got.length === names.length && got.every((v) => v.through < 0.001), `${text}, a view of ${fov}, ${who}: through no block`, got.map(row));
      }
    }
  }
  const told = of('view', { shaders: true, control: false });
  say(told.length === 20 && told.every((v) => near(v.told, v.near, v.near * 0.01)), 'shaders are told where the picture begins', told.slice(0, 1).concat(told.slice(-1)).map((v) => [v.fov, v.near, v.told]));

  hills(say, of);
  const pixels = of('pixels', { size: SIZE })[0];
  say(pixels && near(pixels.tall, 0.9, 1e-3) && near(pixels.eyes, 0.81, 1e-3), 'beside a block they are 0.9 pixels tall, the eyes at 0.81', pixels);

  for (const sneaks of [false, true]) {
    const w = of('walk', { sneaks })[0];
    say(w && w.way > 0.05 && near(w.angle, 20, 0.5), `${sneaks ? 'sneaking' : 'walking'} at 20 degrees goes 20 degrees`, w);
  }

  const f = of('float')[0];
  say(f && f.low > -TALL && f.high < 0 && f.low + f.eyes > 0, 'held at the surface: feet in the water, eyes out of it', f);
  if (f) look('how much they bob up and down, in parts of their height', Number(((f.high - f.low) / TALL).toFixed(3)));
  const o = of('out')[0];
  say(o && o.ticks <= 600 && o.height > -0.01 && o.height < RIM, 'out of the pool, over its rim', o);

  const joined = of('both', { when: 'joined' })[0], grown = of('both', { when: 'grown' })[0];
  say(joined && near(joined.size, SIZE, 1e-4) && near(joined.sizeThere, SIZE, 1e-4) && joined.moved <= 0.01 && joined.apart <= 0.01, 'left and joined under a ledge: as small, at the same place', joined);
  say(grown && near(grown.size, 1, 1e-4) && near(grown.sizeThere, 1, 1e-4) && grown.free && grown.apart <= 0.01 && grown.moved < 3, 'grown there: big, in no block, close by, the same on both sides', grown);

  lift(say, look, of);

  for (const who of ['full-size', 'tiny']) {
    const c = of('cost', { who })[0];
    say(c && c.tick < 5000 && c.frame < 3000, `${who}: our lines cost under 5 microseconds a tick and 3 a frame`, c && { tick: c.tick, frame: c.frame });
  }
  say(of('over').length === 1, 'the scene was played to its end', of('over')[0]);
  return out;
}

function good() {
  const all = [];
  for (const shaders of [false, true]) {
    for (const what of [...FIRST, 'away']) all.push({ part: 'view', what, fov: 70, shaders, control: true, near: 0.0058, through: 0.4 });
    for (const fov of [70, 110]) for (const what of [...FIRST, 'away', ...BEHIND]) all.push({ part: 'view', what, fov, shaders, control: false, near: 0.0058, told: 0.0058, through: 0 });
  }
  for (const sneaks of [false, true]) all.push({ part: 'walk', sneaks, way: 0.3, angle: 20.01 });
  all.push({ part: 'float', low: -0.7 * TALL, high: -0.6 * TALL, eyes: EYES }, { part: 'out', ticks: 120, height: 0, z: -5.9 });
  for (const shaders of [false, true]) for (const fov of [70, 110]) all.push({ part: 'hills', shaders, fov, near: 0.0029, apart: 0.01, mended: 0.015, far: 0.1 });
  all.push({ part: 'pixels', size: 2 * SIZE, tall: 1.8, eyes: 1.62, wide: 0.6 }, { part: 'pixels', size: SIZE, tall: 0.9, eyes: 0.81, wide: 0.3 });
  all.push({ part: 'both', when: 'joined', size: SIZE, sizeThere: SIZE, apart: 0, moved: 0, free: true });
  all.push({ part: 'both', when: 'grown', size: 1, sizeThere: 1, apart: 0, moved: 1.2, free: true });
  for (const up of [false, true]) for (const size of [1, 0.25, SIZE]) all.push({ part: 'lift', up, size, on: true, aside: 0.01, apart: 0.01, travelled: size === SIZE ? 14.375 : 1.875 });
  for (const who of ['full-size', 'tiny']) all.push({ part: 'cost', who, tick: 400, frame: 100 });
  all.push({ part: 'over' });
  return all;
}

function selfTest() {
  let bad = 0;
  const t = (name, plant, want = 1) => {
    const all = good();
    plant((part, w = {}) => all.find((o) => o.part === part && Object.entries(w).every(([k, v]) => o[k] === v)), all);
    const found = judge(all).filter((x) => x.kind === 'FAIL').map((x) => x.name);
    if (found.length !== want) bad++;
    console.log(found.length === want ? 'ok ' : 'BAD', name, found.length ? '-> ' + found.join(' / ') : '');
  };
  t('good results', () => {}, 0);
  t('nothing to mend', (o, all) => { for (const v of all) if (v.control && !v.shaders) v.through = 0; });
  t('through the ceiling at a wide view', (o) => { o('view', { what: 'ceiling', fov: 110, shaders: false, control: false }).through = 0.01; });
  t('through the wall from behind', (o) => { o('view', { what: 'behind, looking up', fov: 70, shaders: true, control: false }).through = 0.01; });
  t('a picture is missing', (o, all) => { all.splice(all.findIndex((v) => v.what === 'foot' && !v.control), 1); });
  t('shaders are told 0.05', (o) => { o('view', { what: 'straight', fov: 110, shaders: true, control: false }).told = 0.05; });
  t('the way turns toward the axis', (o) => { o('walk', { sneaks: true }).angle = 0; });
  t('no step at all', (o) => { Object.assign(o('walk', { sneaks: true }), { way: 0, angle: 0 }); });
  t('leaps out of the water', (o) => { o('float').high = 0.1; });
  t('eyes under water', (o) => { o('float').low = -0.98 * TALL; });
  t('far hills flicker', (o) => { o('hills', { shaders: true, fov: 110 }).mended = 0.2; });
  t('the far ridge is hidden', (o) => { o('hills', { shaders: false, fov: 70 }).far = 0; });
  t('still twice as big', (o) => { o('pixels', { size: SIZE }).tall = 1.8; });
  t('stuck in the pool', (o) => { Object.assign(o('out'), { ticks: 601, height: -0.2 }); });
  t('moved by joining', (o) => { o('both', { when: 'joined' }).moved = 0.2; });
  t('big after joining', (o) => { o('both', { when: 'joined' }).size = 1; });
  t('grown into the ledge', (o) => { o('both', { when: 'grown' }).free = false; });
  t('server and client apart', (o) => { o('both', { when: 'grown' }).apart = 0.3; });
  t('fell off the lift', (o) => { o('lift', { up: true, size: SIZE }).on = false; });
  t('too dear', (o) => { o('cost', { who: 'full-size' }).tick = 9000; });
  t('ended early', (o, all) => { all.pop(); });
  console.log(bad ? `${bad} BAD` : 'self-test: all found');
  process.exit(bad ? 1 : 0);
}

if (process.argv[2] === '--self-test') selfTest();

/** The lift alone: a tiny player must do on it what a full-size one does. */
function judgeLift(all) {
  const out = [];
  for (const o of all.filter((x) => x.part === 'ride')) {
    const end = o.rows.at(-1), from = o.rows[0], aside = Math.hypot(end[1] - from[1], end[2] - from[2]);
    const row = JSON.stringify({ above: end[0], aside: Number(aside.toFixed(4)), pushed: o.rows.filter((r) => Math.hypot(r[3], r[5]) > 0.01).length });
    out.push({ kind: Math.abs(end[0]) < 0.01 && aside < 0.05 ? 'PASS' : 'FAIL', name: `${o.size === 1 ? 'full-size' : 'tiny'}: ${o.what}`, row });
  }
  out.push({ kind: out.length === 9 && all.at(-1).part === 'over' ? 'PASS' : 'FAIL', name: 'the scene was played to its end', row: String(out.length) });
  return out;
}

/** Step 2, with the real keys. What a big one can do shows that the scene really tried it. */
function judgeAmong(all) {
  const out = [], tiny = SIZE, of = (what, size) => all.find((o) => o.part === 'among' && o.what === what && o.size === size);
  const say = (ok, name, row) => out.push({ kind: ok ? 'PASS' : 'FAIL', name, row: JSON.stringify(row) || 'missing' });
  for (const what of ['dig', 'dig, says the server', 'place', 'place, says the server', 'draw a bow', 'draw a bow, says the server', 'cling to a wall', 'may glide']) {
    const big = of(what, 1), small = of(what, tiny);
    say(big && big.done && !big.sign && small && !small.done, `${what}: a big one does, a tiny one doesn't`, [big, small]);
    if (small && 'sign' in small) say(/too small to .*Home/.test(small.sign), `${what}: the sign names the reason and the key`, small.sign);
  }
  for (const what of ['aim past grass', 'open the chest behind it']) say(of(what, 1) && !of(what, 1).done && of(what, tiny) && of(what, tiny).done, `${what}: only a tiny one does`, [of(what, 1), of(what, tiny)]);
  for (const what of ['grow back by the key', 'in no block then', 'who dies tiny wakes big', 'a grave stands there, and holds what they had', 'sneaking in it gives everything back']) say(of(what, 1) && of(what, 1).done, what, of(what, 1));
  say(all.at(-1).part === 'over', 'the scene was played to its end', all.at(-1));
  return out;
}

const lines = fs.readFileSync(path.join(process.argv[2], 'results.jsonl'), 'utf8').split('\n').filter(Boolean).map((l) => JSON.parse(l));
const out = lines.some((l) => l.part === 'ride') ? judgeLift(lines) : lines.some((l) => l.part === 'among') ? judgeAmong(lines) : lines.some((l) => l.part === 'hills') && !lines.some((l) => l.part === 'view') ? judgeOutside(lines) : judge(lines);
for (const x of out) console.log(`${x.kind}  ${x.name}  ${x.row.slice(0, 600)}`);
const failed = out.filter((x) => x.kind === 'FAIL').length;
console.log(failed ? `${failed} FAILED` : 'all passed');
process.exit(failed ? 1 : 0);
