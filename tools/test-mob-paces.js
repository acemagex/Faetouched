#!/usr/bin/env node
'use strict';
// Tests a creature's paces (B-221): tools/mob-paces.js, and the clip chooser in the Leshy's startup script, run for real
// against a copy of the parts of GeckoLib 4.9.4's AnimationController that keep a clip's time.
//   node tools/test-mob-paces.js
const assert = require('assert');
const fs = require('fs');
const path = require('path');
const vm = require('vm');
const paces = require('./mob-paces.js');
const mobx = require('./mob-export.js');

const KUBEJS = path.join(__dirname, '..', 'minecraft', 'kubejs');
const read = (f) => JSON.parse(fs.readFileSync(path.join(KUBEJS, f), 'utf8'));
let passed = 0;
function test(name, fn) {
  try { fn(); passed++; console.log(`  PASS: ${name}`); } catch (e) { console.error(`  FAIL: ${name}\n${e.stack}`); process.exitCode = 1; }
}

// ---- the arithmetic ----

const key = (...v) => ({ vector: v });
const loop = { loop: true, animation_length: 2, bones: { a: {
  position: { '0.0': key(0, 0, -8), '0.5': key(0, 0, 0), '1.0': key(0, 0, 8), '1.5': key(0, 6, 0), '2.0': key(0, 0, -8) },
  rotation: { '0.0': key(5, 0, 0) } } } };

test('a loop started at another point is the same loop, shifted, and still closes', () => {
  for (const share of [0.125, 0.25, 0.4, 0.999]) {
    const moved = paces.startAt(loop, share);
    assert.strictEqual(moved.animation_length, 2);
    for (let t = 0; t < 2; t += 0.05) {
      const want = mobx.channelAt(loop.bones.a.position, (t + share * 2) % 2, null), got = mobx.channelAt(moved.bones.a.position, t, null);
      want.forEach((v, i) => assert.ok(Math.abs(v - got[i]) < 0.02, `${share} at ${t}: ${got} for ${want}`));
    }
    const keys = Object.values(moved.bones.a.position);
    assert.deepStrictEqual(keys[0], keys[keys.length - 1]);
    assert.deepStrictEqual(moved.bones.a.rotation, loop.bones.a.rotation);
  }
  assert.throws(() => paces.startAt({ ...loop, loop: undefined }, 0.5), /only a loop/);
  const eased = JSON.parse(JSON.stringify(loop)); eased.bones.a.position['0.5'].easing = 'easeInSine';
  assert.throws(() => paces.startAt(eased, 0.5), /eased key/);
});

// A foot and a hand on poles: each on the floor for a quarter of a 1 s bound, going back at 64 px/s, both in the air between.
const block = (name, x) => ({ name, parent: null, origin: [x, 20, 0], rotation: [0, 0, 0], mirror: false, cubes: [{ name: `${name}_box`, from: [x - 2, 0, -2], to: [x + 2, 20, 2] }] });
const rig = [block('foot', 0), block('hand', 10)], rigByName = new Map(rig.map((b) => [b.name, b]));
const bound = (handBack = 16) => ({ loop: true, animation_length: 1, bones: {
  foot: { position: { '0.0': key(0, 0, -8), '0.25': key(0, 0, 8), '0.26': key(0, 5, 8), '0.99': key(0, 5, -8), '1.0': key(0, 0, -8) } },
  hand: { position: { '0.0': key(0, 5, 0), '0.49': key(0, 5, -8), '0.5': key(0, 0, -8), '0.75': key(0, 0, -8 + handBack), '0.76': key(0, 5, -8 + handBack), '1.0': key(0, 5, 0) } } } });
const measure = (clip, travel) => paces.measureTravel(clip, travel, {
  foot: { kind: 'foot', pts: paces.soleFace('foot', rig) },
  hand: { kind: 'palm', pts: paces.palmPoints('hand', { cube: 'hand_box', side: '-y' }, rig) },
}, (p, b, t) => mobx.movePoint(p, b, rigByName, clip, t));

test('a bound\'s speed is how far its scene went, and what is planted is checked against it', () => {
  const good = measure(bound(), 64);
  assert.strictEqual(good.strideBlocks, 4);
  assert.ok(Math.abs(good.blocksPerTick - 0.2) < 1e-9);
  assert.ok(good.slidePx < 0.2 && good.palmSlidePx < 0.2, `${good.slidePx}, ${good.palmSlidePx}`);
  assert.ok(Math.abs(good.limbs.foot.share - 0.25) < 0.01 && Math.abs(good.limbs.foot.blocksPerSecond - 4) < 0.05);
  // a scene that went half as far again: both slide by half a stance. A hand that pulls too hard: only it does
  const far = measure(bound(), 96), hard = measure(bound(24), 64);
  assert.ok(far.slidePx > 7 && far.palmSlidePx > 7, `${far.slidePx}`);
  assert.ok(hard.slidePx < 0.2 && hard.palmSlidePx > 7, `${hard.palmSlidePx}`);
  assert.throws(() => paces.palmPoints('hand', { cube: 'no', side: '-y' }, rig), /no box "no"/);
  assert.throws(() => paces.palmPoints('hand', { cube: 'hand_box', side: 'y' }, rig), /side must be/);
});

// ---- the Leshy's clip chooser on GeckoLib's clock ----

const gait = read('assets/faetouched/gait/leshy.json');
const clips = read('assets/faetouched/animations/entity/leshy.animation.json').animations;

// The startup script with the game's objects faked, giving its animation controller callback.
function loadChooser(edit = (s) => s) {
  let controller = null;
  const builder = new Proxy({}, { get: (_, name) => (...a) => { if (name === 'addAnimationController') controller = a[2]; return builder; } });
  const run = vm.compileFunction(edit(fs.readFileSync(path.join(KUBEJS, 'startup_scripts/faetouched_leshy.js'), 'utf8')), ['JsonIO', 'StartupEvents', 'Platform', 'Java']);
  run({ read: () => gait }, { registry: (_, fn) => fn({ create: () => builder }) }, { isClientEnvironment: () => false }, { loadClass: () => { throw new Error('no classes here'); } });
  return controller;
}

// GeckoLib 4.9.4's AnimationController, its clock only: process(), setAnimation() and adjustTick() in the order they run.
class Controller {
  constructor(handler, mob) { Object.assign(this, { handler, mob, state: 'STOPPED', offset: 0, transition: 4, raw: null, reset: false, justStarted: false, justStopped: true, log: [] }); }
  transitionLength(n) { assert.ok(Number.isInteger(n) && n > 0, `a blend of ${n} ticks`); this.transition = n; return this; }
  getAnimationState() { return this.state; }
  adjust(now) { if (!this.reset) return Math.max(now - this.offset, 0); if (this.state !== 'STOPPED') this.offset = now; this.reset = false; return 0; }
  set(name, now) {
    if (name === this.raw) return;
    assert.ok(clips[name], `no clip ${name}`);
    this.log.push({ name, now, from: this.raw, left: this.state === 'RUNNING' ? this.at : null });
    this.raw = name; this.reset = true; this.state = 'TRANSITIONING'; this.justStarted = true;
  }
  frame(now) {
    let t = this.adjust(now);
    if (this.state === 'TRANSITIONING' && t >= this.transition) { this.reset = true; this.state = 'RUNNING'; t = this.adjust(now); }
    this.at = t;
    this.handler({ entity: { getSyncedData: () => null, ...this.mob }, getController: () => this, getAnimationTick: () => now, getPartialTick: () => 0, thenLoop: (name) => this.set(name, now) });
    if (this.justStarted && (this.reset || this.justStopped)) { this.justStopped = false; t = this.adjust(now); }
    if (this.state === 'TRANSITIONING') this.justStarted = false;
    if (this.state === 'RUNNING' && t >= clips[this.raw].animation_length * 20) { this.reset = true; t = this.adjust(now); }
    this.at = t;
  }
}

// Drives it: speedAt(tick) in blocks a tick, frames at any rate. Gives the clips shown and the controller.
function drive(handler, speedAt, ticks, { fps = 60, turnAt = () => 0, each = () => {} } = {}) {
  const mob = { tickCount: 0, xo: 0, yBodyRot: 0, yBodyRotO: 0, x: 0, zo: 0, getX() { return this.x; }, getZ: () => 0, getStringUuid: () => 'leshy' };
  const c = new Controller(handler, mob);
  for (let now = 0.013, last = -1; now < ticks; now += 20 / fps) {
    const tick = Math.floor(now);
    while (last < tick) { last++; mob.tickCount = last; mob.xo = mob.x; mob.x += speedAt(last); mob.yBodyRotO = mob.yBodyRot; mob.yBodyRot += turnAt(last); }
    c.frame(now);
    each(c, now);
  }
  return c;
}
const V = Object.fromEntries(Object.entries(gait.paces).map(([p, g]) => [p, g.blocksPerTick]));
const paceOf = (clip) => clip.replace('animation.leshy.', '').replace(/\.\d+$/, '');
const shown = (c) => c.log.map((l) => paceOf(l.name));
// a speed that settles as vanilla's friction and the client's smoothing let it
function settling(targetAt, from = 0) { let v = from, lead = 2 * from; return (tick) => { v = v * 0.546 + targetAt(tick) * 0.454; lead += v; const seen = lead / 3; lead -= seen; return seen; }; }

test('each steady speed shows its own clip, at any frame rate, and stays on it', () => {
  for (const fps of [13, 30, 60, 144]) for (const p of ['idle', 'walk', 'jog', 'sprint']) {
    const c = drive(loadChooser(), () => V[p], 400, { fps });
    assert.strictEqual(paceOf(c.raw), p, `${fps} fps`);
    assert.strictEqual(c.log.length, 1, `${p} at ${fps} fps: ${shown(c)}`);
  }
});

test('from standing to the sprint and back it shows each pace once, and a change lands at the copy the table names', () => {
  const plan = (t) => (t < 40 ? 0 : t < 120 ? V.walk : t < 180 ? V.jog : t < 260 ? V.sprint : t < 320 ? V.jog : t < 400 ? V.walk : 0);
  for (const fps of [20, 37, 60, 144]) {
    const c = drive(loadChooser(), settling(plan), 460, { fps });
    assert.deepStrictEqual(shown(c), ['idle', 'walk', 'jog', 'sprint', 'jog', 'walk', 'idle'], `${fps} fps`);
    for (const l of c.log.slice(1)) {
      const from = paceOf(l.from), to = paceOf(l.name), row = gait.changes[from][to], start = Number((/\.(\d+)$/.exec(l.name) || [0, 0])[1]);
      // where GeckoLib itself had the old clip when the change came, less the wait, must be a point whose row names this copy
      const copy = Number((/\.(\d+)$/.exec(l.from) || [0, 0])[1]), length = clips[l.from].animation_length * 20;
      const fits = row.some(([s, , wait], i) => {
        if (s !== start) return false;
        const u = copy / gait.starts + (l.left - wait) / length, off = Math.abs((((u - i / row.length) % 1) + 1.5) % 1 - 0.5);
        return off < 0.5 / row.length + (20 / fps + 0.01) / length; // half a step of the table, and the frame it waited for
      });
      assert.ok(from === 'idle' || fits, `${fps} fps, ${l.from} to ${l.name} at ${l.left}`);
    }
  }
});

test('a speed that jitters, hangs between two paces or jumps does not make it flicker', () => {
  let seed = 7;
  const rand = () => { seed = (seed * 16807) % 2147483647; return seed / 2147483647; };
  for (const p of ['walk', 'jog', 'sprint']) {
    // a tick with no word from the server, and the next with two
    const c = drive(loadChooser(), (t) => V[p] * (t % 7 === 3 ? 0.7 : t % 7 === 4 ? 1.3 : 0.95 + 0.1 * rand()), 600);
    assert.strictEqual(c.log.length, 1, `${p}: ${shown(c)}`);
  }
  for (const [a, b] of [['walk', 'jog'], ['jog', 'sprint']]) {
    const middle = (V[a] + V[b]) / 2;
    const c = drive(loadChooser(), (t) => (t < 60 ? V[a] : middle * (0.97 + 0.06 * rand())), 600);
    assert.ok(c.log.length <= 2, `between ${a} and ${b}: ${shown(c)}`);
  }
  assert.strictEqual(drive(loadChooser(), (t) => (t === 100 ? 40 : V.walk), 300).log.length, 1, 'a teleport is no sprint');
  // the control: judged by the bare middle between two paces and unsmoothed, the same jitter must be seen to flicker
  const gaitWas = [gait.changeAt, gait.smooth]; gait.changeAt = 0.5; gait.smooth = 1;
  const bad = drive(loadChooser(), (t) => (V.walk + V.jog) / 2 * (0.97 + 0.06 * rand()), 600);
  [gait.changeAt, gait.smooth] = gaitWas;
  assert.ok(bad.log.length > 5, `the control shows ${bad.log.length} changes`);
});

// The whole of it as a player sees it: the real script picks, the poses blend as GeckoLib blends them, and a foot or palm near
// the floor is followed over the ground. With the table's own picks the feet must slide much less than when every change
// starts at the first frame; the same table read a few ticks off (as the first version was) must not pass.
const spec = JSON.parse(fs.readFileSync(path.join(__dirname, '..', 'art/blockbench/mobs/leshy.mob.json'), 'utf8'));
const model = mobx.readBones(JSON.parse(fs.readFileSync(path.join(__dirname, '..', 'art/blockbench/mobs', spec.model), 'utf8')));
const modelBy = new Map(model.map((b) => [b.name, b]));
const contacts = [...spec.feet.map((f) => paces.solePoints(f, model)), ...Object.entries(spec.palms).map(([b, p]) => paces.palmPoints(b, p, model))];
const moved = [...new Set(contacts.flat().flatMap((q) => { const up = []; for (let b = modelBy.get(q.bone); b; b = modelBy.get(b.parent)) up.push(b.name); return up; }))];
const poseOf = (value) => ({ bones: Object.fromEntries(moved.map((n) => [n, { rotation: { '0.0': { vector: value(n, 'rotation') } }, position: { '0.0': { vector: value(n, 'position') } } }])) });
const still = (clip, t) => poseOf((n, c) => mobx.channelAt((clip.bones[n] || {})[c], t, [0, 0, 0]));
const between = (a, b, f) => poseOf((n, c) => a.bones[n][c]['0.0'].vector.map((v, i) => v + (b.bones[n][c]['0.0'].vector[i] - v) * f));
function slideOf(from, to) { // the worst of eight moments of the stride, in blocks
  const length = gait.paces[from].seconds * 20;
  let worst = 0;
  for (let k = 0; k < 8; k++) {
    const at = Math.round(10 + length + (k * length) / 8), seen = [], slip = contacts.map(() => 0);
    const go = settling((t) => (t < at ? V[from] : V[to]), V[from]);
    let pose = null, held = null, raw = null, prev = null;
    drive(loadChooser(), (t) => (seen[t] = go(t)), at + 45, { fps: 80, each: (c, now) => {
      if (c.raw !== raw) { held = pose; raw = c.raw; }
      pose = c.state === 'RUNNING' ? still(clips[raw], c.at / 20) : held ? between(held, still(clips[raw], 0), Math.min(1, c.at / c.transition)) : still(clips[raw], 0);
      const points = contacts.map((limb) => limb.map((q) => mobx.movePoint(q.p, q.bone, modelBy, pose, 0)));
      if (prev && now >= at) points.forEach((limb, i) => {
        let low = 0;
        limb.forEach((p, j) => { if (p[1] < limb[low][1]) low = j; });
        slip[i] = limb[low][1] < paces.FLAT ? slip[i] + limb[low][2] - prev[i][low][2] - seen[Math.floor(now)] * 4 : 0;
        worst = Math.max(worst, Math.abs(slip[i]) / 16);
      });
      prev = points;
    } });
  }
  return worst;
}

test('in the four changes between paces the feet slide far less than from the first frame, the table read at the right moment', () => {
  const table = gait.changes, first = {}, late = {};
  for (const [a, row] of Object.entries(table)) {
    first[a] = Object.fromEntries(Object.entries(row).map(([b, r]) => [b, r.map(() => [0, 8, 0])]));
    late[a] = Object.fromEntries(Object.entries(row).map(([b, r]) => [b, r.map((_, i) => r[(i + Math.round((6 / (gait.paces[a].seconds * 20)) * r.length)) % r.length])]));
  }
  const all = [];
  for (const [a, b] of [['walk', 'jog'], ['jog', 'walk'], ['jog', 'sprint'], ['sprint', 'jog']]) {
    const score = (t) => { gait.changes = t; try { return slideOf(a, b); } finally { gait.changes = table; } };
    all.push({ change: `${a} to ${b}`, own: score(table), first: score(first), late: score(late) });
  }
  console.log(all.map((r) => `        ${r.change}: ${r.own.toFixed(2)} blocks; from the first frame ${r.first.toFixed(2)}; read six ticks off ${r.late.toFixed(2)}`).join('\n'));
  for (const r of all) assert.ok(r.own < 1.1 && r.own < 0.5 * r.first, `${r.change} slides ${r.own.toFixed(2)} blocks`);
  const sum = (k) => all.reduce((s, r) => s + r[k], 0);
  assert.ok(sum('late') > 1.4 * sum('own'), 'the control: a table read six ticks off must be seen to slide more');
});

test('in no other change do they slide more than a stop from a run does', () => {
  // it makes only the first two by itself; the rest come of a pace asked for, and may go through the one between
  const all = [['idle', 'walk', 0.5], ['walk', 'idle', 1], ['sprint', 'walk', 1.3], ['walk', 'sprint', 1.8], ['idle', 'jog', 1.8], ['idle', 'sprint', 1.8], ['jog', 'idle', 1.3], ['sprint', 'idle', 1.3]]
    .map(([a, b, limit]) => ({ change: `${a} to ${b}`, limit, own: slideOf(a, b) }));
  console.log(`        ${all.map((r) => `${r.change} ${r.own.toFixed(2)}`).join(', ')}`);
  for (const r of all) assert.ok(r.own < r.limit, `${r.change} slides ${r.own.toFixed(2)} blocks`);
});

// ---- the line it walks in thought ----

// The server script's own leshyClear and leshyGo over made-up ground: ground(x) is the height of the column at x.
function loadLine() {
  class Box { constructor(x0, y0, z0, x1, y1) { Object.assign(this, { x0, y0, x1, y1 }); } }
  class Plain { constructor(...a) { this.a = a; } getX() { return this.a[0]; } getY() { return this.a[1]; } getZ() { return this.a[2]; } }
  const Java = { loadClass: (n) => (n.endsWith('.AABB') ? Box : Plain) };
  const quiet = new Proxy({}, { get: () => () => {} });
  const source = fs.readFileSync(path.join(KUBEJS, 'server_scripts/faetouched_leshy.js'), 'utf8');
  return vm.compileFunction(`${source}\nreturn { leshyClear: leshyClear, leshyGo: leshyGo }`, ['Java', 'JsonIO', 'EntityJSEvents', 'ServerEvents', 'EntityEvents'])(Java, { read: () => gait }, quiet, quiet, quiet);
}
const { leshyClear, leshyGo } = loadLine();
const world = (ground) => ({ containsAnyLiquid: () => false, noCollision: (_, b) => { for (let i = Math.floor(b.x0 + 1e-7); i < b.x1 - 1e-7; i++) if (ground(i) > b.y0 + 1e-7) return false; return true; } });
const stood = (ground, x) => { let y = -99; for (let i = Math.floor(x - 0.95 + 1e-7); i < x + 0.95 - 1e-7; i++) y = Math.max(y, ground(i)); return y; };
const walker = (ground, x) => ({ level: world(ground), getBbWidth: () => 1.9, getBbHeight: () => 4.95, getX: () => x, getY: () => stood(ground, x), getZ: () => 0.5, getNavigation: () => ({ moveTo() {} }) });
const flight = (i) => Math.max(0, Math.min(12, 22 - i)); // level at 12 up to x 10, down a block a block, level at 0 from 22

test('from any place on a flight of stairs the line ahead is clear, and it knows it is on stairs until the last two blocks', () => {
  for (const [end, dir] of [[60.5, 1], [-29.5, -1]]) {
    let was = { steep: false };
    for (let x = dir > 0 ? 0 : 32; dir > 0 ? x < 32 : x > 0; x += dir * 0.01) {
      const mob = walker(flight, x), y = mob.getY(), line = leshyClear(mob.level, mob, x, y, 0.5, dir, 0, 12);
      assert.ok(line.far > 11.9, `at ${x.toFixed(2)} going ${dir} the line ends after ${line.far}`);
      const left = dir > 0 ? y : 12 - y;
      was = leshyGo(mob, end, dir > 0 ? 0 : 12, 0.5, was);
      assert.ok(was.straight, `at ${x.toFixed(2)} going ${dir} the way is not straight`);
      if (left > 2 && left < 12) assert.ok(was.steep, `at ${x.toFixed(2)} going ${dir}, ${left} blocks left, it would sprint`);
      if (left === 0) assert.ok(!was.steep, `at ${x.toFixed(2)} going ${dir}, past the stairs, it still holds back`);
    }
  }
});

test('single steps and gentle slopes neither break the line nor hold it back, and a wall, a drop or a gap does break it', () => {
  for (const every of [2, 3, 6, 9]) for (const way of [1, -1]) {
    const ground = (i) => way * Math.floor(i / every);
    for (let x = 0; x < 12; x += 0.05) {
      const mob = walker(ground, x), end = x + 40, got = leshyGo(mob, end, stood(ground, end), 0.5, { steep: false });
      assert.ok(got.straight && !got.steep, `a step ${way} every ${every} blocks, at ${x.toFixed(2)}: ${JSON.stringify(got)}`);
    }
  }
  const broken = { 'a wall of two': (i) => (i >= 10 ? 2 : 0), 'a drop of two': (i) => (i >= 10 ? -2 : 0), 'a pit three wide': (i) => (i >= 10 && i < 13 ? -5 : 0) };
  for (const [name, ground] of Object.entries(broken)) assert.ok(!leshyGo(walker(ground, 0.5), 30.5, stood(ground, 30.5), 0.5, { steep: false }).straight, name);
  // cut short by a wall in the middle of the stairs, it must not forget them
  const walled = (i) => (i >= 17 ? 12 : flight(i));
  assert.ok(leshyGo(walker(walled, 14.5), 40.5, 12, 0.5, { steep: true }).steep, 'a line cut short keeps what it knew');
});

test('turning on the spot it steps, and stops when it has turned', () => {
  const c = drive(loadChooser(), () => 0, 200, { turnAt: (t) => (t >= 50 && t < 100 ? 4 : 0) });
  assert.deepStrictEqual(shown(c), ['idle', 'walk', 'idle']);
});

test('a creature seen again after a while, or by a new controller, starts afresh', () => {
  const handler = loadChooser();
  assert.strictEqual(paceOf(drive(handler, () => V.sprint, 100).raw), 'sprint');
  const again = drive(handler, () => V.walk, 100); // the same creature, a new controller: the old clip must not be taken for shown
  assert.deepStrictEqual(shown(again), ['walk']);
});

// ---- the files in the game ----

test('every pace has its copies, each the same loop from its point, and every change names one that exists', () => {
  assert.strictEqual(gait.starts, 8);
  for (const [p, g] of Object.entries(gait.paces)) {
    if (p === 'idle') continue;
    for (let i = 1; i < gait.starts; i++) {
      const copy = clips[`${g.clip}.${i}`];
      assert.ok(copy, `${g.clip}.${i}`);
      for (const [b, ch] of Object.entries(clips[g.clip].bones)) for (const [k, frames] of Object.entries(ch)) {
        // the one place they may differ: the loop's seam, where the export is off by a little and the copy closes it
        const T = copy.animation_length, end = mobx.channelAt(frames, T, null);
        const seam = Math.max(...mobx.channelAt(frames, 0, null).map((v, n) => Math.abs(v - end[n])));
        assert.ok(seam < 1.5, `${g.clip} ${b} ${k} is open by ${seam}`);
        for (const t of [0, 0.3 * T, 0.7 * T]) {
          const want = mobx.channelAt(frames, (t + (i / gait.starts) * T) % T, null), got = mobx.channelAt(copy.bones[b][k], t, null);
          want.forEach((v, n) => assert.ok(Math.abs(v - got[n]) < 0.02 + seam, `${g.clip}.${i} ${b} ${k} at ${t}: ${got} for ${want}`));
        }
      }
    }
  }
  for (const [from, row] of Object.entries(gait.changes)) for (const [to, picks] of Object.entries(row)) {
    assert.strictEqual(picks.length, from === 'idle' ? 1 : paces.PHASES, `${from} to ${to}`);
    for (const [start, blend, wait] of picks) assert.ok(start >= 0 && start < (to === 'idle' ? 1 : gait.starts) && blend >= 3 && blend <= 8 && wait >= 0 && wait <= 6, `${from} to ${to}: ${start} ${blend} ${wait}`);
  }
  assert.ok(V.walk > 0.04 && V.jog > 3 * V.walk && V.sprint > 2 * V.jog, JSON.stringify(V));
  for (const p of ['walk', 'jog', 'sprint']) assert.ok(Math.abs(mobx.movementSpeedFor(V[p]) - gait.paces[p].movementSpeed) < 2e-6, p);
});

console.log(`\n${passed} passed`);
