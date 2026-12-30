#!/usr/bin/env node
'use strict';
// Plays the moves /leshy gore, grab and miss show, without the game: node tools/test-leshy-moves.js
// The real startup script, on a copy of GeckoLib's clock, is told of a show as a client is: which clips it plays and when, whether the
// legs run on in the stride through a gore, and whether the armor stand is where the hand is drawn until it is thrown.
const assert = require('assert');
const fs = require('fs');
const path = require('path');
const vm = require('vm');
const mobx = require('./mob-export.js');
const paces = require('./mob-paces.js');
const overlay = require('./mob-overlay.js');
const { controllerOf } = require('./geckolib-clock.js');

const ROOT = path.join(__dirname, '..'), KUBEJS = path.join(ROOT, 'minecraft', 'kubejs'), text = (f) => fs.readFileSync(path.join(KUBEJS, f), 'utf8');
const gait = JSON.parse(text('assets/faetouched/gait/leshy.json')), clips = JSON.parse(text('assets/faetouched/animations/entity/leshy.animation.json')).animations;
const START = text('startup_scripts/faetouched_leshy.js'), spec = JSON.parse(fs.readFileSync(path.join(ROOT, 'art/blockbench/mobs/leshy.mob.json'), 'utf8'));
const model = mobx.readBones(JSON.parse(fs.readFileSync(path.join(ROOT, 'art/blockbench/mobs', spec.model), 'utf8')));
const poser = paces.poser(model, model.map((b) => b.name), mobx.channelAt), Controller = controllerOf(clips, poser);

let passed = 0;
function test(name, fn) {
  try { fn(); passed++; console.log(`  PASS: ${name}`); } catch (e) { console.error(`  FAIL: ${name}\n${e.stack}`); process.exitCode = 1; }
}
function startup(source = START) {
  const out = { global: {}, controller: null };
  const builder = new Proxy({}, { get: (_, name) => (...a) => { if (name === 'addAnimationController') out.controller = a[2]; return builder; } });
  vm.compileFunction(source, ['JsonIO', 'StartupEvents', 'Platform', 'Java', 'global'])({ read: () => gait }, { registry: (_, fn) => fn({ create: () => builder }) }, { isClientEnvironment: () => false }, { loadClass: (n) => { throw new Error(`no ${n} here`); } }, out.global);
  return out;
}
const short = (n) => n.replace('animation.leshy.', '');
const angle = (a, b) => { const A = overlay.toMatrix(a), B = overlay.toMatrix(b); let t = 0; for (let i = 0; i < 3; i++) for (let j = 0; j < 3; j++) t += A[i][j] * B[i][j]; return Math.acos(Math.max(-1, Math.min(1, (t - 1) / 2))) * 180 / Math.PI; };

// A creature facing +z, seen frame by frame. speedAt(t): blocks in tick t since it was told; told: at which tick; kind: null for none.
function see(scripts, kind, speedAt, { told = 60, ticks = 170, fps = 40 } = {}) {
  let z = 0, next = 1.013;
  const stand = { x: 0, y: 0, z: 0, getX: () => stand.x, getY: () => stand.y, getZ: () => stand.z, setPos(a, b, c) { Object.assign(stand, { x: a, y: b, z: c }); }, getBoundingBox: () => ({ move: (a, b) => ({ low: stand.y + b }) }) };
  const hold = scripts.global.leshyShow && gait.moves.grab.hold[Math.round(gait.moves.grab.marks.shut)];
  if (kind === 'grab') stand.setPos(-hold[0], 0, hold[2]);
  const mob = {
    tickCount: 0, xo: 0, yo: 0, zo: 0, yBodyRot: 0, yBodyRotO: 0, getX: () => 0, getY: () => 0, getZ: () => z, getStringUuid: () => 'leshy',
    getSyncedData: (key) => (key === 'leshy_show' && kind && mob.tickCount >= told ? `1 ${told} ${kind} 7` : null),
    level: { getTime: () => mob.tickCount, getEntity: (n) => (n === 7 ? stand : null), noCollision: (_, box) => box.low > 0 },
  };
  const c = new Controller(scripts.controller, mob), frames = [];
  for (let n = 1; n < ticks; n++) {
    mob.tickCount = n;
    mob.zo = z;
    z += speedAt(n - told);
    for (; next < n + 1; next += 20 / fps) {
      const f = next - n;
      c.frame(next, f);
      frames.push({ t: next - told, z: mob.zo + (z - mob.zo) * f, clip: short(c.raw), state: c.state, pose: c.pose, stand: [stand.x, stand.y, stand.z], at: c.at });
    }
  }
  return { frames, log: c.log.filter((l) => l.now >= told).map((l) => ({ name: short(l.name), at: l.now - told, hold: l.hold })) };
}

test('a gore plays the copy in step with the stride, at any moment of it: the legs run on as if nothing were', () => {
  const V = gait.paces.sprint.blocksPerTick, LEGS = ['body', 'left_leg', 'left_shin', 'left_foot', 'right_leg', 'right_shin', 'right_foot'];
  const off = (source, phase, fps) => {
    const a = see(startup(source), 'gore', () => V, { told: 60 + phase, fps, ticks: 130 }), b = see(startup(source), null, () => V, { told: 60 + phase, fps, ticks: 130 });
    const names = a.log.map((l) => l.name);
    assert.strictEqual(names.filter((n) => /^gore/.test(n)).length, 1, `${names}`);
    assert.match(names[names.length - 1], /^sprint/);
    assert.ok(a.log.find((l) => /^gore/.test(l.name)).hold && !a.log[a.log.length - 1].hold);
    // while GeckoLib blends, two ticks at each end, it goes straight from one pose to the next, as at every change of pace
    const by = (which) => Math.max(0, ...a.frames.map((f, i) => (which(f) ? Math.max(...LEGS.map((l) => angle(f.pose[l][0], b.frames[i].pose[l][0]))) : 0)));
    return [by((f) => f.state === 'RUNNING'), by(() => true)];
  };
  const copies = new Set();
  let worst = 0, blent = 0;
  for (let phase = 0; phase < 16; phase++) for (const fps of [20, 30, 40, 60, 144]) { const [run, all] = off(START, phase, fps); worst = Math.max(worst, run); blent = Math.max(blent, all); }
  for (let phase = 0; phase < 16; phase++) copies.add(see(startup(), 'gore', () => V, { told: 60 + phase, ticks: 130 }).log.find((l) => /^gore/.test(l.name)).name);
  assert.ok(copies.size >= 6, `only ${[...copies]} came up`);
  assert.ok(worst < 26 && blent < 45, `the legs are ${worst.toFixed(1)} degrees off, ${blent.toFixed(1)} in a blend`);
  const wrong = off(START.replace('copy = (next + 1) % 8', 'copy = (next + 3) % 8'), 3, 40)[0];
  assert.ok(wrong > 2 * worst, `the control is only ${wrong.toFixed(1)} off`);
  console.log(`        at worst ${worst.toFixed(1)} degrees off (a tick of the sprint is up to 36), ${blent.toFixed(1)} in a blend, ${wrong.toFixed(0)} with the wrong copy; ${copies.size} copies came up`);
});

test("its tree's body file says the paces, clips and boxes that are drawn", () => {
  const body = JSON.parse(text('data/faetouched/instinct/leshy.body.json'));
  for (const p of ['walk', 'jog', 'sprint']) assert.strictEqual(body.paces[p], gait.paces[p].blocksPerTick, p);
  for (const [n, c] of Object.entries(body.clips)) {
    assert.ok(gait.moves[n], `the gait file has no move ${n}`);
    const blend = { gore: 2, grab: 3, grab_miss: 3, throw: 3 }[n] || 0; // what leshyShowSteps blends it in for, where its marks must be right
    assert.strictEqual(c.ticks, Math.ceil(gait.moves[n].ticks) + blend, n);
    for (const [m, at] of Object.entries(c.marks)) assert.strictEqual(at, Math.ceil(gait.moves[n].marks[m]) + blend, `${n}.${m}`);
  }
  assert.strictEqual(body.clips.gore.carries, body.paces.sprint, 'a gore keeps the pace it comes out of');
  const numbers = JSON.parse(text('data/faetouched/instinct/leshy.tree.json')).numbers;
  assert.strictEqual(body.clips.gore.marks.hook, 18, "it shows itself 0.9 seconds before it strikes: the author's");
  assert.strictEqual(numbers.gore_notice.value, spec.clips['animation.leshy.gore'].over.notice, 'its tree reckons with another notice than its clip has');
  const high = /LESHY_HIGH = ([\d.]+), LESHY_JOG_HIGH = ([\d.]+), LESHY_LOW = ([\d.]+)/.exec(START).slice(1).map(Number);
  assert.deepStrictEqual([body.boxes.upright[1], body.boxes.hunched[1], body.boxes.all_fours[1]], high);
});

test('seen from before it, its legs are where its body file says: hounds come up behind one', () => {
  const [from, to] = JSON.parse(text('data/faetouched/instinct/leshy.body.json')).front.map((n) => n * 16);
  const bones = JSON.parse(text('assets/faetouched/geo/entity/leshy.geo.json'))['minecraft:geometry'][0].bones;
  for (const side of ['left', 'right']) {
    const cubes = bones.filter((b) => ['leg', 'shin', 'foot'].some((n) => b.name === `${side}_${n}`)).flatMap((b) => b.cubes);
    for (let y = 0.5; y < 38; y++) {
      let closed = 0;
      for (let x = from + 0.25; x < to; x += 0.5) if (cubes.some((c) => { const at = side === 'left' ? x : -x; return at > c.origin[0] && at < c.origin[0] + c.size[0] && y > c.origin[1] && y < c.origin[1] + c.size[1]; })) closed += 0.5;
      assert.ok(closed >= 4, `${side}, ${y} pixels up: ${closed} of ${to - from} pixels are closed`); // all of it but at the knee
    }
  }
});

test('it asks for the turn to gore in time for its way to be cleared, and never so early that the turn goes back unused', () => {
  const tree = JSON.parse(text('data/faetouched/instinct/leshy.tree.json')), within = JSON.parse(text('data/faetouched/instinct/leshy.group.json')).begin_within;
  const door = tree.states['hunt.sprint'].go.find((g) => g.to === 'gore').when;
  const asks = new Function('f', `with (f) { return ${door.replace(/\band\b/g, '&&')} }`);
  // ticks from its asking to the gore, as it gains on them by so many blocks a tick; the turn is given at once
  const waits = (closing) => {
    let asked = null;
    const f = Object.fromEntries(Object.entries(tree.numbers).map(([k, n]) => [k, n.value]));
    Object.assign(f, { closing, since_gore: 999, rise: 0, off: 0, ahead: 'open', now: 0 });
    Object.defineProperty(f, 'turn', { get: () => { asked ??= f.now; return true; } });
    for (f.gap = 28; f.gap > 0; f.gap -= closing, f.now++) if (asks(f)) return f.now - asked;
    return null;
  };
  for (const closing of [0.03, 0.07, 0.15, 0.25, gait.paces.sprint.blocksPerTick]) {
    const n = waits(closing);
    assert.ok(n >= 10 && n < within, `gaining ${closing} a tick it asks ${n} ticks before, and a turn lasts ${within}`);
  }
});

test('it looks no farther for a wall than it gets to with someone in its hand', () => {
  const n = JSON.parse(text('data/faetouched/instinct/leshy.tree.json')).numbers, gets = n.carry_for.value * gait.paces.walk.blocksPerTick + n.throw_from.value;
  assert.ok(n.wall_within.value <= gets && n.wall_within.value > n.throw_from.value, `it looks ${n.wall_within.value} blocks far and gets to ${gets.toFixed(1)}`);
});

test("a clip its tree plays is shown once, from when it is told until it is over", () => {
  const s = startup(), mob = { tickCount: 1, xo: 0, yo: 0, zo: 0, yBodyRot: 0, yBodyRotO: 0, getX: () => 0, getY: () => 0, getZ: () => 0, getStringUuid: () => 'lands', isVehicle: () => false, getSyncedData: () => null, level: { getTime: () => mob.tickCount, getEntity: () => null } };
  s.global.leshyMind = () => ({ clip: () => (mob.tickCount >= 20 && mob.tickCount < 52 ? '3 20 land_feet' : ''), boxed: () => true });
  const c = new Controller(s.controller, mob);
  for (let n = 1; n < 80; n++) { mob.tickCount = n; for (let f = 0; f < 1; f += 0.25) c.frame(n + f, f); }
  assert.deepStrictEqual(c.log.map((l) => [short(l.name), Math.round(l.now)]), [['idle', 1], ['land_feet', 20], ['idle', 52]]);
});

test('a gore its tree plays is shown to its end, though its tree is done first, and is cut short by a stagger', () => {
  const P = gait.paces.sprint.blocksPerTick;
  for (const from of [6, 60, 61, 62, 63]) for (const ends of [Math.ceil(gait.moves.gore.ticks) + 2, 12]) {
    const s = startup(), mob = { tickCount: 1, xo: 0, yo: 0, zo: 0, yBodyRot: 0, yBodyRotO: 0, z: 0, getX: () => 0, getY: () => 0, getZ: () => mob.z, getStringUuid: () => 'gores', isVehicle: () => false, getSyncedData: () => null, level: { getTime: () => mob.tickCount, getEntity: () => null } };
    s.global.leshyMind = () => ({ clip: () => (mob.tickCount >= from && mob.tickCount < from + ends ? `3 ${from} gore` : ''), boxed: () => true });
    const c = new Controller(s.controller, mob);
    for (let n = 1; n < 100; n++) { mob.tickCount = n; mob.zo = mob.z; mob.z += P; for (let f = 0; f < 1; f += 0.25) c.frame(n + f, f); }
    const at = c.log.findIndex((l) => /gore/.test(l.name)), next = c.log[at + 1];
    assert.ok(at > 0 && next, `told at ${from}: ${c.log.map((l) => short(l.name)).join(' ')}`);
    if (ends > 12) { assert.ok(/sprint/.test(next.name), `after it ${next.name}`); assert.ok(next.now - c.log[at].now >= gait.moves.gore.ticks, `it is shown for ${next.now - c.log[at].now} ticks`); }
    else assert.ok(next.now <= from + ends + 1, `broken off at ${from + ends}, it is shown until ${next.now}`);
  }
});

const G = startup().global.leshyShow, W = gait.paces.walk.blocksPerTick, way = (t) => (t >= G.grab && t < G.grab + G.carry ? W : 0);
const inHand = (f) => { const s = overlay.stand(model, f.pose).right_hand, p = s.at.map((v, i) => v + s.turn[i].reduce((q, r, j) => q + r * spec.hold.at[j], 0)); return [-p[0] / 16, p[1] / 16 - 0.95, -p[2] / 16 + f.z]; };
const apart = (a, b) => Math.hypot(...a.map((v, i) => v - b[i]));

test('a grab lifts, carries and throws, in that order, and comes to rest', () => {
  for (const fps of [20, 40, 144]) {
    const names = see(startup(), 'grab', way, { fps, ticks: 240 }).log.map((l) => l.name.replace(/\.\d$/, ''));
    assert.deepStrictEqual(names.filter((n, i) => n !== names[i - 1]), ['grab', 'carry', 'throw', 'idle'], `${fps}: ${names}`);
  }
});

test('the stand is in the hand as it is drawn, from the moment it shuts until it lets go, and then flies ahead', () => {
  const r = see(startup(), 'grab', way, { ticks: 240 }), from = G.blend + gait.moves.grab.marks.shut, gone = G.grab + G.carry + G.settle + gait.moves.throw.marks.let_go;
  const worst = r.frames.filter((f) => f.t > from + 3 && f.t < gone - 1).map((f) => [apart(f.stand, inHand(f)), f.t]).sort((a, b) => b[0] - a[0])[0];
  assert.ok(worst[0] < 0.8, `${worst[0].toFixed(2)} blocks from the hand at tick ${worst[1].toFixed(0)}`);
  const steps = r.frames.slice(1).map((f, i) => apart(f.stand, r.frames[i].stand) * 2);
  assert.ok(Math.max(...steps) < 1.7, `it jumps ${Math.max(...steps).toFixed(2)} blocks in a tick`);
  const end = r.frames[r.frames.length - 1];
  assert.ok(end.stand[2] - end.z > 8 && end.stand[1] < 0.6, `it comes down ${(end.stand[2] - end.z).toFixed(1)} ahead, ${end.stand[1].toFixed(1)} up`);
  console.log(`        at worst ${worst[0].toFixed(2)} blocks from the hand (tick ${worst[1].toFixed(0)}); it comes down ${(end.stand[2] - end.z).toFixed(1)} ahead`);
});

test('a miss parts from the grab where the hand would shut, and comes to rest', () => {
  const r = see(startup(), 'miss', () => 0), names = r.log.map((l) => l.name);
  assert.deepStrictEqual(names, ['grab', 'grab_miss', 'idle']);
  const steps = r.frames.slice(1).map((f, i) => Math.max(...model.map((b) => angle(f.pose[b.name][0], r.frames[i].pose[b.name][0]))));
  assert.ok(Math.max(...steps) < 32, `a joint jumps ${Math.max(...steps).toFixed(0)} degrees in half a tick`);
});

// A grab as its tree plays it: told clip by clip, whoever it takes riding it, walking between the two.
function treeGrab(source, { fps = 40, miss = false, ends = 'throw' } = {}) {
  const body = JSON.parse(text('data/faetouched/instinct/leshy.body.json')).clips, s = startup(source), from = 60, up = from + body.grab.ticks, off = up + 50, gone = off + body.throw.marks.let_go;
  const shut = from + body.grab.marks.shut, clipAt = (n) => (miss ? (n < from ? '' : n < shut ? `3 ${from} grab` : n < shut + body.grab_miss.ticks ? `4 ${shut} grab_miss` : '') : n >= from && n < up ? `3 ${from} grab` : ends === 'throw' && n >= off && n < off + body.throw.ticks ? `4 ${off} throw` : '');
  let z = 0, n = 0, next = 1.013;
  const rides = () => !miss && n >= shut && n < (ends === 'throw' ? gone : off);
  const mob = { tickCount: 0, xo: 0, yo: 0, zo: 0, yBodyRot: 0, yBodyRotO: 0, getX: () => 0, getY: () => 0, getZ: () => z, getStringUuid: () => 'grabs', isVehicle: rides, getSyncedData: () => null, level: { getTime: () => mob.tickCount, isClientSide: () => true, getEntity: () => null } };
  const who = { at: { x: 0.4, y: 0.6, z: 3 }, getStringUuid: () => 'held', getX: () => who.at.x, getY: () => who.at.y, getZ: () => who.at.z };
  s.global.leshyMind = () => ({ clip: () => clipAt(mob.tickCount), boxed: () => true });
  const c = new Controller(s.controller, mob), frames = [];
  for (n = 1; n < 190; n++) {
    mob.tickCount = n; mob.zo = z;
    if (n >= up + 4 && n < off - 10 && !miss) z += W;
    const was = who.at;
    if (rides()) who.at = s.global.leshyHand(mob, who);
    for (; next < n + 1; next += 20 / fps) {
      const f = next - n;
      c.frame(next, f);
      if (rides()) frames.push({ t: n - shut, z: mob.zo + (z - mob.zo) * f, pose: c.pose, at: [was.x + (who.at.x - was.x) * f, was.y + (who.at.y - was.y) * f - 0.6, was.z + (who.at.z - was.z) * f] });
    }
  }
  return { frames, names: c.log.map((l) => short(l.name).replace(/\.\d$/, '')).filter((v, i, a) => v !== a[i - 1]) };
}

test('whoever its tree grabs is in the hand as it is drawn: lifted, carried at a walk, and until it lets go', () => {
  for (const fps of [20, 40, 144]) {
    const r = treeGrab(START, { fps });
    assert.deepStrictEqual(r.names, ['idle', 'grab', 'carry', 'throw', 'idle'], `${fps}: ${r.names}`);
    const worst = r.frames.filter((f) => f.t > 5).map((f) => [apart(f.at, inHand(f)), f.t]).sort((a, b) => b[0] - a[0])[0];
    assert.ok(worst[0] < 1.4, `${fps}: ${worst[0].toFixed(2)} blocks from the hand, ${worst[1]} ticks after it shut`);
    if (fps === 40) console.log(`        at worst ${worst[0].toFixed(2)} blocks from the hand, ${worst[1]} ticks after it shut`);
  }
  assert.deepStrictEqual(treeGrab(START, { ends: 'dropped' }).names, ['idle', 'grab', 'carry', 'idle'], 'freed on the way');
  assert.deepStrictEqual(treeGrab(START, { miss: true }).names, ['idle', 'grab', 'grab_miss', 'idle'], 'a miss');
  assert.notDeepStrictEqual(treeGrab(START.replace("text == '' && mind != null && mob.isVehicle()", 'false')).names, ['idle', 'grab', 'carry', 'throw', 'idle'], 'control: nobody tells that it carries');
});

test('a creature that comes into view after a show does not play it', () => {
  const s = startup(), mob = { tickCount: 1, xo: 0, yo: 0, zo: 0, yBodyRot: 0, yBodyRotO: 0, getX: () => 0, getY: () => 0, getZ: () => 0, getStringUuid: () => 'late', getSyncedData: (k) => (k === 'leshy_show' ? '4 100 grab 7' : null), level: { getTime: () => 400, getEntity: () => null } };
  const c = new Controller(s.controller, mob);
  for (let n = 1; n < 40; n++) { mob.tickCount = n; c.frame(n, 0); }
  assert.deepStrictEqual(c.log.map((l) => short(l.name)), ['idle']);
});

console.log(`${passed} passed`);
