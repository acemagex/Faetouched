// Judges a run of run.js.
//   node check.js <game folder of the run>
//   node check.js --self-test      each kind of fault planted in good results must be found, alone
// PASS and FAIL are judged; LOOK lines only say what happened. The pictures in shots/ are for eyes.
'use strict';
const fs = require('fs');
const path = require('path');

const RUNS = 5, WALK = 4.317 / 20, SIZE = 1 / 16, EYES = 1.62;
const near = (a, b, by) => Math.abs(a - b) <= by;
const r3 = (n) => (Number.isFinite(n) ? Number(n.toPrecision(3)) : n);
// a row: inside, x, height, z, speed x y z, eyes, size, and on the client the camera's height above the feet
const Z = 3, HEIGHT = 2, EYE = 7, SCALE = 8, CAMERA = 9;

/** What the rows after the crossing say; null if there was none. */
function landing(rows, toInside) {
  const to = toInside ? 1 : 0, first = rows.findIndex((r, i) => i > 0 && r[0] === to && rows[i - 1][0] !== to);
  if (first < 0) return null;
  const after = rows.slice(first), pace = (list) => Math.max(0, ...list.slice(1).map((r, i) => Math.abs(r[Z] - list[i][Z])));
  return {
    stays: after.every((r) => r[0] === to), first: after[0], last: after.at(-1),
    before: pace(rows.slice(0, first)), after: pace(after), flown: Math.abs(after.at(-1)[Z] - after[0][Z]),
    high: Math.max(...after.map((r) => r[HEIGHT])), low: Math.min(...after.map((r) => r[HEIGHT])),
    camera: after.length > 1 ? after[1][CAMERA] : NaN,
  };
}

function judge(all) {
  const out = [], say = (ok, name, row) => out.push({ kind: ok ? 'PASS' : 'FAIL', name, row: JSON.stringify(row) || 'missing' });
  const look = (name, row) => out.push({ kind: 'LOOK', name, row: JSON.stringify(row) || 'missing' });
  const of = (part, want = {}) => all.filter((o) => o.part === part && Object.entries(want).every(([k, v]) => o[k] === v));

  // 1. the view
  const ours = of('view', { loading: 'ours' });
  say(ours.length === 7 && ours.every((v) => v.chunks === v.of), 'with our own loader the whole room is there, near and far', ours.map((v) => [v.who, v.far, v.chunks]));
  look('chunks of the room (of 25) with the portal mod\'s own loading', of('view', { loading: 'ip' }).map((v) => [v.who, v.far, v.chunks]));
  look('mobs of the room (of 6) that the client knows, our loader', ours.map((v) => [v.who, v.far, v.mobsKnown]));

  // 2 and 3. through the hole
  for (const [way, inside] of [['there', true], ['back', false]]) {
    const size = inside ? 1 : SIZE;
    for (const pace of ['fit', 'full']) {
      const runs = of('crossing', { way }).filter((o) => o.run.startsWith(pace + '-'));
      const got = runs.map((o) => ({ c: landing(o.client, inside), s: landing(o.server, inside) }));
      const text = pace === 'fit' ? 'pace in proportion' : 'today\'s pace';
      const crossed = got.filter((g) => g.c && g.s && g.c.stays && g.s.stays);
      say(runs.length === RUNS && crossed.length === RUNS, `${way}, ${text}: ${RUNS} of ${RUNS} cross and stay, on both sides`, got.map((g) => [!!g.c, !!g.s]));
      if (!crossed.length) continue;
      say(crossed.every((g) => [g.c.first, g.c.last, g.s.last].every((r) => near(r[SCALE], size, 1e-4))), `${way}, ${text}: size ${size} from the first tick`, crossed.map((g) => [g.c.first[SCALE], g.c.last[SCALE], g.s.last[SCALE]]));
      say(crossed.every((g) => near(g.c.first[EYE], EYES * size, 0.002 * size) && near(g.c.last[EYE], EYES * size, 0.002 * size)), `${way}, ${text}: eyes at ${r3(EYES * size)}`, crossed.map((g) => [g.c.first[EYE], g.c.last[EYE]]));
      say(crossed.every((g) => near(g.c.last[Z], g.s.last[Z], 0.5 * size)), `${way}, ${text}: server and client agree where they are`, crossed.map((g) => r3(g.c.last[Z] - g.s.last[Z])));
      const figures = crossed.map((g) => ({ high: r3(g.c.high), low: r3(g.c.low), before: r3(g.c.before), after: r3(g.c.after), flown: r3(g.c.flown), camera: r3(g.c.camera) }));
      if (pace === 'fit') {
        say(crossed.every((g) => g.c.high <= 0.1 * size && g.c.low >= -0.01 * size), `${way}, ${text}: they land on the floor, not above or in it`, figures.map((f) => [f.low, f.high]));
        say(crossed.every((g) => g.c.after <= WALK * size * 1.1), `${way}, ${text}: no faster than a walk at that size (${r3(WALK * size)} a tick)`, figures.map((f) => f.after));
        say(crossed.every((g) => near(g.c.camera, EYES * size, 0.1 * size)), `${way}, ${text}: the camera is at the eyes at once, no swoop`, figures.map((f) => f.camera));
      } else look(`${way}, ${text}: fastest tick before and after, how far they slid, how high (a walk at that size: ${r3(WALK * size)})`, figures);
    }
  }

  // 4. the trap
  for (const [when, inside, want] of [['inside, still under the potion', true, 1], ['the potion ends inside', true, 16], ['the portal\'s own factor taken off', true, 1],
    ['then out through the hole, with no potion', false, SIZE], ['the portal\'s own factor taken off again', false, 1]]) {
    const t = of('trap', { when })[0];
    say(t && t.inside === inside && near(t.client, want, 1e-4) && near(t.server, want, 1e-4), `the trap: ${when}, size ${want}`, t);
  }

  // 5. at the wall
  for (const shaders of [false, true]) {
    const walls = (mend) => of('wall', { shaders, mend }).filter((w) => w.view !== 'away'), text = shaders ? 'with shaders' : 'without shaders';
    const row = (w) => [w.view, w.through];
    say(walls(false).length === 4 && walls(false).some((w) => w.through > 0.02), `${text}: unmended, one sees through the wall (so there is something to mend)`, walls(false).map(row));
    say(walls(true).length === 4 && walls(true).every((w) => w.through < 0.001), `${text}: with the camera's mend, no more`, walls(true).map(row));
  }
  for (const f of ['film-plain', 'film-mend']) look(`${f}: share of the picture showing what is behind the wall, picture by picture through the hole`, (of('film', { name: f })[0] || {}).through);

  // 6. things
  for (const [what, way] of [['item', 'there'], ['arrow', 'there'], ['pig, tiny', 'there'], ['pig, full-size', 'there'], ['item', 'back'], ['arrow', 'back'], ['pig, full-size', 'back']]) {
    const t = of('thing', { what, way })[0], inside = way === 'there', l = t && landing(t.server, inside), end = t && t.server.at(-1);
    const speed = (r) => r && r3(Math.hypot(r[4], r[5], r[6]));
    const row = t && { crossed: !!l, speedBefore: t.server.length ? speed(t.server[Math.max(0, t.server.findIndex((r) => r[0] === (inside ? 1 : 0)) - 1)]) : null, speedAfter: l && speed(l.first), end: end && { inside: end[0], height: end[2], z: end[3], tall: end[7], size: end[8], inWall: end[9] } };
    if (what === 'pig, full-size' && inside) say(t && end && !l && end[3] < 4, 'a full-size pig does not get into the hole', row);
    else if (what.startsWith('pig')) say(l && l.stays && near(end[8], inside ? 1 : SIZE, 1e-4) && !end[9], `${what}, ${way}: crosses and changes size`, row);
    else look(`${what}, ${way}`, row);
  }

  // frame times
  for (const shaders of [false, true]) {
    const text = shaders ? 'with shaders' : 'without shaders', limit = shaders ? 2.6 : 0.9;
    const mean = (who, doors) => { const l = of('cost', { who, doors, shaders }).map((c) => c.mean); return l.length ? l.reduce((a, b) => a + b) / l.length : NaN; };
    const one = mean('full-size', 1) - mean('full-size', 0);
    say(one <= limit, `${text}: one door costs at most ${limit} ms a frame (${r3(one)})`, [0, 1, 3, 5].map((n) => [n, r3(mean('full-size', n))]));
    look(`${text}: a tiny player right before the hole, without and with the door, ms`, [r3(mean('tiny', 0)), r3(mean('tiny', 1))]);
    look(`${text}: slowest 1% of frames`, of('cost', { shaders }).map((c) => [c.who, c.doors, r3(c.slowest1)]));
  }
  say(of('over').length === 1, 'the scene was played to its end', of('over')[0]);
  return out;
}

function good() {
  const all = [], row = (inside, z, size, more = {}) => [inside, 0, more.height || 0, z, 0, 0, 0, EYES * size, size, EYES * size];
  for (const loading of ['ip', 'ours']) for (const [who, far] of [['full-size', 12], ['full-size', 6], ['full-size', 3], ['full-size', 1], ['tiny', 2], ['tiny', 0.5], ['tiny', 0.15]]) all.push({ part: 'view', loading, who, far, chunks: loading === 'ip' ? 9 : 25, of: 25, mobsKnown: 6 });
  for (const pace of ['fit', 'full']) for (let i = 0; i < RUNS; i++) for (const way of ['there', 'back']) {
    const [from, to] = way === 'there' ? [SIZE, 1] : [1, SIZE], a = way === 'there' ? 0 : 1, step = (s) => WALK * s;
    const rows = () => [0, 1, 2].map((n) => row(a, n * step(from), from)).concat([0, 1, 2, 3].map((n) => row(1 - a, 2001 + n * step(to), to)));
    all.push({ part: 'crossing', run: `${pace}-${i}`, way, client: rows(), server: rows() });
  }
  const t = (when, inside, n) => all.push({ part: 'trap', when, inside, client: n, server: n });
  t('inside, still under the potion', true, 1); t('the potion ends inside', true, 16); t('the portal\'s own factor taken off', true, 1);
  t('then out through the hole, with no potion', false, SIZE); t('the portal\'s own factor taken off again', false, 1);
  for (const shaders of [false, true]) {
    for (const mend of [false, true]) for (const view of ['straight', 'towards the hole', 'along', 'foot', 'away']) all.push({ part: 'wall', view, shaders, mend, through: mend ? 0 : 0.5 });
    for (const doors of [0, 1, 3, 5]) all.push({ part: 'cost', who: 'full-size', doors, shaders, mean: 1 + doors * 0.5, slowest1: 3 });
    for (const doors of [0, 1]) all.push({ part: 'cost', who: 'tiny', doors, shaders, mean: 1, slowest1: 3 });
  }
  const thing = (what, way, crosses, size) => { const a = way === 'there' ? 0 : 1, e = (inside, s) => [inside, 0, 0, inside ? 2003 : 3, 0, 0, 0.1, 1, s, 0]; all.push({ part: 'thing', what, way, server: crosses ? [e(a, 1), e(1 - a, size), e(1 - a, size)] : [e(a, 1), e(a, 1)] }); };
  thing('item', 'there', true, 1); thing('arrow', 'there', true, 1); thing('pig, tiny', 'there', true, 1); thing('pig, full-size', 'there', false);
  thing('item', 'back', true, 1); thing('arrow', 'back', true, 1); thing('pig, full-size', 'back', true, SIZE);
  all.push({ part: 'over' });
  return all;
}

function selfTest() {
  let bad = 0;
  const t = (name, plant, want) => {
    const all = good(), one = (part, w) => all.find((o) => o.part === part && Object.entries(w).every(([k, v]) => o[k] === v));
    plant(one, all);
    const found = judge(all).filter((x) => x.kind === 'FAIL').map((x) => x.name);
    if (found.length !== want) bad++;
    console.log(found.length === want ? 'ok ' : 'BAD', name, found.length ? '-> ' + found.join(' / ') : '');
  };
  const run = (one, way, pace = 'fit') => one('crossing', { run: pace + '-2', way });
  t('good results', () => {}, 0);
  t('a chunk of the room is missing', (o) => { o('view', { loading: 'ours', far: 1 }).chunks = 24; }, 1);
  t('one run doesn\'t cross', (o) => { const r = run(o, 'there'); r.client = r.client.slice(0, 3); r.server = r.server.slice(0, 3); }, 1);
  t('thrown back again', (o) => { const r = run(o, 'back', 'full'); r.client.push(r.client[0]); }, 1);
  t('the server keeps another size', (o) => { run(o, 'there').server.at(-1)[SCALE] = SIZE; }, 1);
  t('eyes too low', (o) => { run(o, 'there').client.at(-1)[EYE] = 1.2; }, 1);
  t('lands above the floor', (o) => { run(o, 'there').client[3][HEIGHT] = 0.5; }, 1);
  t('sunk in the floor, tiny', (o) => { run(o, 'back').client[3][HEIGHT] = -0.01; }, 1);
  t('16 times too fast', (o) => { const r = run(o, 'there'); for (const k of ['client', 'server']) r[k].at(-1)[Z] += 3; }, 1);
  t('the camera swoops', (o) => { run(o, 'there').client[4][CAMERA] = 0.3; }, 1);
  t('server and client apart', (o) => { run(o, 'back').server.at(-1)[Z] += 0.1; }, 1);
  t('no giant in the trap', (o) => { o('trap', { when: 'the potion ends inside' }).client = 1; }, 1);
  t('nothing to mend', (o, all) => { for (const w of all) if (w.part === 'wall' && !w.shaders) w.through = 0; }, 1);
  t('the mend leaves a gap', (o) => { o('wall', { mend: true, view: 'along', shaders: true }).through = 0.01; }, 1);
  t('a full-size pig gets in', (o) => { o('thing', { what: 'pig, full-size', way: 'there' }).server.push([1, 0, 0, 2003, 0, 0, 0, 1, 1, 0]); }, 1);
  t('a pig keeps its size', (o) => { o('thing', { what: 'pig, full-size', way: 'back' }).server.at(-1)[8] = 1; }, 1);
  t('a door is dear', (o) => { o('cost', { doors: 1, who: 'full-size', shaders: false }).mean = 3; }, 1);
  t('frame times are missing', (o, all) => { all.splice(all.findIndex((c) => c.part === 'cost' && c.doors === 0 && c.shaders), 1); }, 1);
  t('stopped before the end', (o, all) => { all.pop(); }, 1);
  process.exit(bad ? 1 : 0);
}

function main() {
  if (!process.argv[2]) { console.error('usage: node check.js <game folder of the run> | --self-test'); process.exit(2); }
  const all = fs.readFileSync(path.join(process.argv[2], 'results.jsonl'), 'utf8').split('\n').filter(Boolean).map((l) => JSON.parse(l));
  const said = judge(all), wrong = said.filter((x) => x.kind === 'FAIL').length, judged = said.filter((x) => x.kind !== 'LOOK').length;
  for (const x of said) console.log(x.kind, x.name, '|', x.row);
  console.log(wrong ? `NOT PASSED: ${wrong} of ${judged}` : `ALL ${judged} PASSED`);
  process.exit(wrong ? 1 : 0);
}

if (process.argv[2] === '--self-test') selfTest();
else main();
