#!/usr/bin/env node
'use strict';
// Tests the Leshy's leap and its climb without the game: node tools/test-leshy-leap.js
//   the land: leshyLeap (server_scripts/faetouched_leshy_leap.js) is given made-up ground; what it answers is flown tick by tick
//             through that ground by this test's own check of the box, and copies of the script with a rule taken out must be caught
//   the play: the real startup script on a copy of GeckoLib's clock and of the client's smoothing, told of a leap 0 to 5 ticks late:
//             where the creature is seen, which clip shows when, and how far a foot or palm on the ground slides
const assert = require('assert');
const fs = require('fs');
const path = require('path');
const vm = require('vm');
const mobx = require('./mob-export.js');
const paces = require('./mob-paces.js');
const { controllerOf } = require('./geckolib-clock.js');

const KUBEJS = path.join(__dirname, '..', 'minecraft', 'kubejs'), read = (f) => fs.readFileSync(path.join(KUBEJS, f), 'utf8');
const gait = JSON.parse(read('assets/faetouched/gait/leshy.json')), clips = JSON.parse(read('assets/faetouched/animations/entity/leshy.animation.json')).animations;
const START = read('startup_scripts/faetouched_leshy.js'), LEAP = read('server_scripts/faetouched_leshy_leap.js');

let passed = 0;
function test(name, fn) {
  try { fn(); passed++; console.log(`  PASS: ${name}`); } catch (e) { console.error(`  FAIL: ${name}\n${e.stack}`); process.exitCode = 1; }
}

// The startup script with the game's objects faked: the global it fills, its controller and its tick callback.
function startup(text = START) {
  const out = { global: {}, controller: null, tick: null };
  const builder = new Proxy({}, { get: (_, name) => (...a) => { if (name === 'addAnimationController') out.controller = a[2]; if (name === 'tick') out.tick = a[0]; return builder; } });
  class Box { constructor(...v) { this.v = v; } deflate() { return this; } }
  vm.compileFunction(text, ['JsonIO', 'StartupEvents', 'Platform', 'Java', 'global'])(
    { read: () => gait }, { registry: (_, fn) => fn({ create: () => builder }) }, { isClientEnvironment: () => false },
    { loadClass: (n) => { if (/AABB$/.test(n)) return Box; throw new Error(`no ${n} here`); } }, out.global);
  return out;
}
const leaper = (global, edit = (s) => s) => {
  const api = vm.compileFunction(`${edit(LEAP)}\nreturn { leshyLeap, leshyAtOnce, LESHY_LEAP, leshyClimb }`, ['global'])(global);
  const whole = (search) => (world, from, goal) => api.leshyAtOnce(search(world, from, goal));
  return { LESHY_LEAP: api.LESHY_LEAP, leshyLeap: whole(api.leshyLeap), leshyClimb: whole(api.leshyClimb) };
};

// ---- made-up land ----

// solid(x, y, z) and harm(x, y, z) of whole blocks: what harms is a liquid, or, where it is solid too, ground that burns. Boxes are 1.9 wide.
function land(solid, harmful = () => false) {
  const free = (x, y, z, h, grow = 0) => {
    const w = 0.95 + grow;
    for (let bx = Math.floor(x - w + 1e-6); bx <= Math.floor(x + w - 1e-6); bx++) for (let bz = Math.floor(z - w + 1e-6); bz <= Math.floor(z + w - 1e-6); bz++) {
      for (let by = Math.floor(y + 0.01); by <= Math.floor(y + h - 1e-6); by++) if (solid(bx, by, bz) || harmful(bx, by, bz)) return false;
    }
    return true;
  };
  const stands = (x, y, z) => { for (const i of [-0.94, 0.94]) for (const k of [-0.94, 0.94]) if (solid(Math.floor(x + i), Math.floor(y - 0.5), Math.floor(z + k))) return true; return false; };
  return {
    free, solid,
    harm: (x, y, z) => { for (let i = -1; i <= 1; i++) for (let k = -1; k <= 1; k++) if (harmful(Math.floor(x) + i, Math.floor(y + 0.01), Math.floor(z) + k) || harmful(Math.floor(x) + i, Math.floor(y - 0.5), Math.floor(z) + k)) return true; return false; },
    tops: (x, z, high, low) => {
      const list = [];
      for (let y = Math.floor(high) + 4, air = 0; y >= Math.floor(low) - 1; y--) {
        if (!solid(Math.floor(x), y, Math.floor(z))) { air++; continue; }
        if (air >= 4 && y + 1 <= high + 0.01 && y + 1 >= low - 0.01) list.push(y + 1);
        air = 0;
      }
      return list;
    },
    open: (x, y, z, dx, dz, most) => {
      let far = 0;
      while (far < most) {
        const step = Math.min(1, most - far), px = x + dx * (far + step), pz = z + dz * (far + step);
        if (free(px, y, pz, 4.95)) { if (!stands(px, y, pz)) { if (!free(px, y - 1, pz, 4.95) || !stands(px, y - 1, pz)) break; y -= 1; } } else if (free(px, y + 1, pz, 4.95)) y += 1; else break;
        far += step;
      }
      return far;
    },
  };
}
const game = startup(), PLAN = game.global.leshyPlan, { leshyLeap, LESHY_LEAP, leshyClimb } = leaper(game.global);
const at = (x, y, z, more) => ({ x, y, z, yaw: -90, moving: true, past: [], ...more }); // facing +x

// Flies a leap through the land with a box of its own, and says what is wrong with where it goes and lands.
function faults(world, leap) {
  const out = [], p = PLAN.read(leap.plan);
  let was = PLAN.place(p, 0);
  for (let t = 0; t <= p.end; t++) {
    const q = PLAN.place(p, t), ground = t <= p.off || t >= p.touch;
    if (!world.free(q.x, q.y + (ground ? 0.02 : 0), q.z, PLAN.high(p, t))) out.push(`in a block at tick ${t}`);
    if (Math.hypot(q.x - was.x, q.z - was.z) > 0.7) out.push(`goes ${Math.hypot(q.x - was.x, q.z - was.z).toFixed(2)} ahead in tick ${t}`);
    if (ground && world.tops(q.x, q.z, q.y + 0.05, q.y - 0.55).length === 0 && t !== p.off) out.push(`no ground under it at tick ${t}`);
    if (t >= p.touch && world.harm(q.x, q.y, q.z)) out.push(`hurt at tick ${t}`);
    was = q;
  }
  if (Math.abs(PLAN.place(p, p.touch).y - leap.land.y) > 1e-3) out.push('comes down at another height than it chose');
  return out;
}
const flat = (x, y) => y < 0;
const CASES = {
  gap: { world: land((x, y) => y < 0 && (x < 7 || x >= 13)), goal: { x: 30, y: 0, z: 0.5 }, feet: false },
  'ledge up': { world: land((x, y) => y < (x < 11 ? 0 : 4)), goal: { x: 30, y: 4, z: 0.5 }, feet: true },
  'terrace down': { world: land((x, y) => y < (x < 8 ? 0 : -7)), goal: { x: 30, y: -7, z: 0.5 }, feet: false },
  'lava moat': { world: land((x, y) => y < (x >= 7 && x < 14 ? -2 : 0), (x, y) => x >= 7 && x < 14 && y === -2), goal: { x: 30, y: 0, z: 0.5 }, feet: false },
};

test('it leaps a gap, up a ledge, down a terrace and over lava: through clear air, to ground it can go on from', () => {
  for (const [name, c] of Object.entries(CASES)) {
    const leap = leshyLeap(c.world, at(0.5, 0, 0.5), c.goal);
    assert.ok(leap.ok, `${name}: ${leap.why}`);
    assert.strictEqual(leap.feet, c.feet, `${name}: lands on the wrong end`);
    assert.deepStrictEqual(faults(c.world, leap), [], name);
    assert.ok(leap.ticks === PLAN.read(leap.plan).end && leap.left < 30, name);
  }
});

test('under another gravity it leaps higher or flatter, comes down where it chose, and the plan both sides play says so', () => {
  const high = (leap) => { const p = PLAN.read(leap.plan); let top = -99; for (let t = p.off; t <= p.touch; t++) top = Math.max(top, PLAN.place(p, t).y); return top; };
  const c = CASES['terrace down'], tops = [0.035, LESHY_LEAP.gravity, 0.09].map((gravity) => {
    const leap = leshyLeap(c.world, at(0.5, 0, 0.5, { gravity }), c.goal);
    assert.ok(leap.ok, `${gravity}: ${leap.why}`);
    assert.deepStrictEqual(faults(c.world, leap), [], `${gravity}`);
    assert.strictEqual(PLAN.read(leap.plan).gravity, gravity);
    return high(leap);
  });
  assert.ok(tops[0] + 0.3 < tops[1] && tops[1] + 0.3 < tops[2], `${tops}`);
  assert.strictEqual(JSON.parse(read('data/faetouched/instinct/leshy.body.json')).way.leap.gravity, LESHY_LEAP.gravity, 'its body file and its script name another gravity to begin with');
});

test('from standing it needs no run-up, and the same land gives another take-off', () => {
  const w = CASES.gap.world, near = at(5, 0, 0.5, { moving: false }), leap = leshyLeap(w, near, CASES.gap.goal);
  assert.ok(leap.ok, leap.why);
  assert.deepStrictEqual(faults(w, leap), []);
  assert.strictEqual(PLAN.read(leap.plan).kind, 'stand');
  assert.ok(!leshyLeap(w, at(5, 0, 0.5), CASES.gap.goal).ok, 'two blocks from the edge there is no run-up at a sprint');
});

const refuses = (world, from, goal, why, message) => { const r = leshyLeap(world, from, goal); assert.ok(!r.ok, `${message}: it leapt to ${JSON.stringify(r.land)}`); assert.match(r.why, why, message); };
test('from standing it turns no more than its four ticks allow', () => {
  // ground only 24 degrees to the side: out of the sprint there is time to turn that far, from standing not
  const aside = land((x, y, z) => y < 0 && (x < 8 || (z > 4 && x < 40)) && !(x >= 8 && z <= 4)), goal = { x: 30, y: 0, z: 0.5 };
  const run = leshyLeap(aside, at(0.5, 0, 0.5), goal), stand = leshyLeap(aside, at(5.5, 0, 0.5, { moving: false }), goal);
  assert.ok(run.ok && Math.abs(run.yaw + 90) > 20, run.why || `${run.yaw}`);
  assert.ok(!stand.ok || Math.abs(stand.yaw + 90) <= 16, `${stand.yaw}`);
});

test('it says why it will not: nothing to land on, a pit, a roof, no run-up, no nearer, where it just was', () => {
  refuses(land((x, y) => y < 0 && x < 8), at(0.5, 0, 0.5), { x: 30, y: 0, z: 0.5 }, /nowhere|no nearer/, 'the void');
  // deeper than it can leap out of, and 13 blocks across: room to walk about in, and no way on
  const pit = (deep) => land((x, y, z) => y < (x < 8 ? 0 : x < 21 && z > -6 && z < 7 ? -deep : 9));
  refuses(pit(9), at(0.5, 0, 0.5), { x: 60, y: -9, z: 0.5 }, /dead end/, 'a pit with no way out');
  assert.ok(leshyLeap(pit(5), at(0.5, 0, 0.5), { x: 60, y: -5, z: 0.5 }).ok, 'out of a pit five deep it can leap again');
  refuses(land((x, y) => y < 0 && (x < 7 || x >= 13) || y === 5), at(0.5, 0, 0.5), { x: 30, y: 0, z: 0.5 }, /arc/, 'a roof too low for any arc');
  refuses(land((x, y, z) => y < (x < 9 ? 0 : -6) || (x === 3 && y === 0)), at(0.5, 0, 0.5), { x: 30, y: -6, z: 0.5 }, /run-up/, 'a step in the run-up');
  refuses(land(flat), at(0.5, 0, 0.5), { x: 3, y: 0, z: 0.5 }, /nearer/, 'a goal nearer than any leap');
  refuses(land((x, y) => y < 0 && (x < 25 || x > 30)), at(0.5, 0, 0.5, { clear: 24 }), { x: 40, y: 0, z: 0.5 }, /as well run/, 'the gap is still far off');
  refuses(land(flat), at(0.5, 0, 0.5, { yaw: 90 }), { x: 30, y: 0, z: 0.5 }, /./, 'a goal behind it');
  const gap = CASES.gap, first = leshyLeap(gap.world, at(0.5, 0, 0.5), gap.goal);
  const again = leshyLeap(gap.world, at(0.5, 0, 0.5, { past: [first.land] }), gap.goal);
  assert.ok(!again.ok || Math.abs(again.land.x - first.land.x) + Math.abs(again.land.z - first.land.z) >= LESHY_LEAP.apart, 'lands where it lately leapt from');
});

test('random land: whatever it agrees to is flown clear and stood on, and a script with a rule taken out is caught', () => {
  let seed = 11;
  const rand = () => { seed = (seed * 48271) % 2147483647; return seed / 2147483647; };
  const lands = Array.from({ length: 260 }, () => {
    const steps = [], cut = 6 + Math.floor(rand() * 5);
    for (let i = 0; i < 12; i++) steps.push({ from: cut + i * 4, y: Math.floor(rand() * 14) - 8, lava: rand() < 0.25, none: rand() < 0.2, burns: rand() < 0.3 });
    const blocks = new Set(Array.from({ length: 12 }, () => `${2 + Math.floor(rand() * 28)},${Math.floor(rand() * 9) - 1},${Math.floor(rand() * 7) - 3}`));
    const of = (x) => (x < cut ? { y: 0 } : steps[Math.min(11, Math.floor((x - cut) / 4))]);
    return land((x, y, z) => blocks.has(`${x},${y},${z}`) || (!of(x).none && y < of(x).y), (x, y) => (!!of(x).lava && y === of(x).y) || (!!of(x).burns && !of(x).none && y === of(x).y - 1));
  });
  const run = (fn) => { let leaps = 0, bad = []; for (const w of lands) for (const moving of [true, false]) { const r = fn(w, at(0.5, 0, 0.5, { moving }), { x: 34, y: 0, z: 0.5 }); if (r.ok) { leaps++; bad.push(...faults(w, r)); } } return { leaps, bad }; };
  const good = run(leshyLeap);
  assert.ok(good.leaps > 60, `only ${good.leaps} leaps in 520 tries: the land tests nothing`);
  assert.deepStrictEqual(good.bad.slice(0, 5), []);
  const without = (from, to) => { assert.strictEqual(LEAP.split(from).length, 2, from); return run(leaper(game.global, (s) => s.replace(from, () => to)).leshyLeap).bad.length; };
  assert.ok(without("if (!world.free(ox + c.dx * arc.ahead * t, y, oz + c.dz * arc.ahead * t, l.height, l.margin)) return false", '') > 0, 'the arc unchecked');
  assert.ok(without("if (tops.length == 0 || world.harm(px, tops[0], pz)) return false", 'if (tops.length == 0) return false') > 0, 'harm unchecked');
  assert.ok(without('if (!level) { fail(2); continue }', '') > 0, 'the ground past the landing unchecked');
  assert.ok(without('if (!runs[key]) { fail(4); continue }', '') > 0, 'the run-up unchecked');
});

test('it reads only the land that could hold a better landing, and answers as if it had read it all', () => {
  let seed = 23, reads = 0;
  const rand = () => { seed = (seed * 48271) % 2147483647; return seed / 2147483647; };
  const asks = Array.from({ length: 400 }, () => {
    const cut = 6 + Math.floor(rand() * 5), tall = Array.from({ length: 200 }, () => Math.floor(rand() * 12) - 7), none = tall.map(() => rand() < 0.2);
    const n = (x, z) => (((Math.floor(x / 4) * 7 + Math.floor(z / 5) * 13) % 200) + 200) % 200;
    const w = land((x, y, z) => (x < cut ? y < 0 : !none[n(x, z)] && (y < tall[n(x, z)] || y === tall[n(x, z)] + 9)));
    const moving = rand() < 0.5, goal = { x: 8 + rand() * 30, y: Math.floor(rand() * 12) - 6, z: rand() * 16 - 8 };
    return [{ ...w, tops: (x, z, high, low) => { if (high - low > 10) reads++; return w.tops(x, z, high, low); } }, at(0.5, 0, 0.5, { moving, past: rand() < 0.3 ? [{ x: 14, y: 0, z: 0.5 }] : [], clear: rand() * 8 }), goal];
  });
  const LEAST = 'least: least }', answers = (to) => { assert.strictEqual(LEAP.split(LEAST).length, 2); const fn = leaper(game.global, (s) => s.replace(LEAST, () => to)).leshyLeap; reads = 0; return asks.map((a) => { const had = reads, r = fn(...a); if (!r.ok) reads = had; return r; }); }; // counted for the looks that end in a leap
  const lazy = answers(LEAST), some = reads, all = answers('least: -1e9 }'), every = reads, leapt = all.filter((r) => r.ok).length;
  assert.ok(leapt > 60 && leapt < 380, `${leapt} leaps in 400`);
  assert.deepStrictEqual(lazy, all);
  assert.ok(some < every * 0.75, `${some} columns read of ${every}`);
  assert.notDeepStrictEqual(answers('least: least + 3 }'), all, 'a column passed over that held a better landing');
  console.log(`        ${leapt} leaps in 400 looks; for those ${some} columns read of ${every}`);
});

// ---- the climb ----

// What is wrong with where a climb goes: in a block while its feet carry it, off the ground there, too fast, or not at the ledge's foot when its hands take hold.
function climbFaults(world, climb) {
  const out = [], p = PLAN.read(climb.plan), foot = PLAN.place(p, p.lead), rise = p.up;
  let was = PLAN.place(p, 0);
  if (Math.hypot(was.x - climb.start.x, was.z - climb.start.z) > 1e-3) out.push('begins elsewhere');
  for (let t = 0; t <= p.end; t++) {
    const q = PLAN.place(p, t), step = Math.hypot(q.x - was.x, q.z - was.z);
    if (!PLAN.hangs(p, t)) {
      if (!world.free(q.x, q.y + 0.02, q.z, PLAN.high(p, t))) out.push(`in a block at tick ${t}`);
      if (world.tops(q.x, q.z, q.y + 0.05, q.y - 0.05).length === 0) out.push(`no ground at tick ${t}`);
      if (world.harm(q.x, q.y, q.z)) out.push(`hurt at tick ${t}`);
    } else if (!world.free(q.x, Math.max(q.y, p.y + rise) + 0.02, q.z, 4.9)) out.push(`in a roof at tick ${t}`);
    if (step > (t <= p.lead ? 0.0451 : 0.25)) out.push(`goes ${step.toFixed(3)} in tick ${t}`);
    was = q;
  }
  for (const k of [-1, 1]) { // where its hands lie: the edge of the ledge, and air before it
    const over = (a) => world.tops(foot.x + p.dx * a - p.dz * k, foot.z + p.dz * a + p.dx * k, p.y + rise + 0.05, p.y + rise - 0.05).length > 0;
    if (!over(1.34) || over(1.0)) out.push('its hands are not on the edge');
  }
  if (Math.abs(was.y - climb.land.y) > 1e-3 || Math.hypot(was.x - climb.land.x, was.z - climb.land.z) > 1e-3) out.push('ends elsewhere');
  return out;
}
const turned = (w, k) => { // the same land seen another way round: +x becomes +z, -x, -z
  const of = [(x, z) => [x, z], (x, z) => [z, -1 - x], (x, z) => [-1 - x, -1 - z], (x, z) => [-1 - z, x]][k];
  return land((x, y, z) => { const [a, b] = of(x, z); return w(a, y, b); });
};
const round = (k, x, z) => [[x, z], [-z, x], [-x, -z], [z, -x]][k];

test('it climbs a ledge two or three blocks up, from any side and out of its line, and its hands lie on the edge', () => {
  for (const high of [2, 3]) for (let k = 0; k < 4; k++) for (const [ahead, aside, off] of [[8.4, 0.5, 0], [6.2, 0.1, 30], [7, 3.7, -55], [8.95 - 0.95, 0.5, 5]]) {
    const w = turned((x, y) => y < (x < 9 ? 0 : high), k), [x, z] = round(k, ahead - (ahead > 8.05 ? 0.4 : 0), aside), [gx, gz] = round(k, 14, aside);
    const c = leshyClimb(w, { x, y: 0, z, yaw: -90 + k * 90 + off, past: [] }, { x: gx, y: high, z: gz }), what = `${high} up, side ${k}, from ${ahead}`;
    assert.ok(c.ok, `${what}: ${c.why}`);
    assert.deepStrictEqual(climbFaults(w, c), [], what);
    assert.ok(c.ticks === PLAN.read(c.plan).end && Math.abs((((c.yaw - (-90 + k * 90)) % 360) + 540) % 360 - 180) < 1e-6, what);
    assert.ok(PLAN.read(c.plan).lead >= Math.abs(off) / 4 - 1e-9, `${what}: it turns too fast`);
  }
  // right under them too, where no side is nearer
  const w = land((x, y) => y < (x < 9 ? 0 : 3)), c = leshyClimb(w, { x: 7.9, y: 0, z: 0.5, yaw: -90, past: [] }, { x: 8.2, y: 3, z: 0.5 });
  assert.ok(c.ok && climbFaults(w, c).length === 0, c.why);
});

test('it steps aside to where the ledge is wide enough for it', () => {
  const w = land((x, y, z) => y < (x < 9 || z < 0 ? 0 : 2)), c = leshyClimb(w, { x: 7.5, y: 0, z: 0.5, yaw: -90, past: [] }, { x: 14, y: 2, z: 1 });
  assert.ok(c.ok, c.why);
  assert.ok(c.land.z >= 1, `${c.land.z}`);
  assert.deepStrictEqual(climbFaults(w, c), []);
});

test('it says why it will not climb: too high, a step, a roof, no room, lava, a gap before it, behind it, no nearer, where it came down', () => {
  const from = { x: 7.5, y: 0, z: 0.5, yaw: -90, past: [] }, goal = { x: 14, y: 3, z: 0.5 };
  const no = (solid, why, message, f = from, g = goal, harm) => { const r = leshyClimb(land(solid, harm), f, g); assert.ok(!r.ok, `${message}: it climbs to ${JSON.stringify(r.land)}`); assert.match(r.why, why, message); };
  no((x, y) => y < (x < 9 ? 0 : 4), /no ledge/, 'four up');
  no((x, y) => y < (x < 9 ? 0 : 1), /no ledge/, 'a step');
  no((x, y) => y < 0, /no ledge/, 'open ground');
  no((x, y) => y < (x < 15 ? 0 : 3), /no ledge/, 'a ledge farther than it looks', from, { x: 20, y: 3, z: 0.5 });
  no((x, y) => y < (x < 9 ? 0 : 3) || y === 7, /no ledge|no room/, 'a roof over the ledge');
  no((x, y) => y < (x < 9 ? 0 : 3) || y === 6 && x < 9, /no room/, 'a roof before it');
  no((x, y, z) => y < (x < 9 || x > 10 ? 0 : 3), /no room/, 'a wall two thick');
  no((x, y, z) => y < (x < 9 || z !== 0 ? 0 : 3), /no ledge/, 'a pillar');
  no((x, y) => y < (x < 9 ? 0 : 3), /no room/, 'lava up there', from, goal, (x, y) => x >= 10 && y === 2);
  no((x, y) => (x === 8 ? y < -4 : y < (x < 9 ? 0 : 3)), /no ledge/, 'a gap before it');
  no((x, y, z) => y < (x < 9 ? 0 : 3) || x === 8 && z === 1 && y === 0, /no ledge|foot/, 'a stone at its foot');
  no((x, y) => y < (x < 9 ? 0 : 3), /no ledge/, 'its back to it, right under the goal', { ...from, x: 7.9, yaw: 90 }, { x: 8.1, y: 3, z: 0.5 });
  no((x, y) => y < (x < 9 ? 0 : 3), /no nearer/, 'a goal down here', from, { x: 8.2, y: 0, z: 0.5 });
  no((x, y) => y < (x < 9 ? 0 : 3), /no nearer/, 'where it came down again', { ...from, past: [{ x: 10.1, y: 3, z: 0.5 }] });
});

test('it comes on to a ledge as it was, stops at its foot and climbs; it never stops farther off to leap up there', () => {
  const server = read('server_scripts/faetouched_leshy.js'), part = (from, to) => { const a = server.indexOf(from), b = server.indexOf(to); assert.ok(a >= 0 && b > a, from); return server.slice(a, b); };
  const text = part('function leshyOff(', '// Walks a straight line in thought') + part('var LESHY_NEAR_EDGE', '// The first look of all');
  const w = land((x, y) => y < (x < 9 ? 0 : 3)), walk = gait.paces.walk.blocksPerTick, jog = gait.paces.jog.blocksPerTick;
  const asked = (clear, speed, yaw = -90, edit = (t) => t, edge = 0.98) => {
    const mob = { getStringUuid: () => 'u', level: { getTime: () => 100 }, getX: () => 9 - edge - clear, getY: () => 0, getZ: () => 0.5, getYaw: () => yaw, tickCount: 7, persistentData: { putString() {} } }, did = [];
    const ask = { speed: () => speed, clear: () => clear, x: () => 14, y: () => 3, z: () => 0.5, paced: () => 5, allows: () => true, late: () => false, later: () => { did.push('later'); }, halt: () => { did.push('halt'); }, offer: (way) => { did.push(way); return true; } };
    vm.compileFunction(`${edit(LEAP)}\nvar LESHY_IN_STRIDE = 20, LESHY_OFF_PLAN = 0.3, LeshyPaces = paces\nfunction leshyWorld() { return world }\n${edit(text)}\nleshyAsk(mob, ask)`, ['global', 'paces', 'world', 'mob', 'ask'])(game.global, gait.paces, w, mob, ask);
    return did.join(' ');
  };
  for (const clear of [5, 4, 3, 2]) for (const speed of [walk, jog]) assert.strictEqual(asked(clear, speed), '', `${clear} before it at ${speed}`);
  assert.strictEqual(asked(5, 0), '', 'standing, too far off');
  assert.strictEqual(asked(1, jog), 'halt');
  assert.strictEqual(asked(1, walk), 'climb');
  assert.strictEqual(asked(2, 0), 'climb', 'from where it stands');
  assert.strictEqual(asked(1, 0, 90), 'climb', 'its back to it');
  const without = (from, to) => (t) => t.split(from).join(to);
  assert.strictEqual(asked(5, jog, -90, without('near: 7,', 'near: 4,')), 'halt', 'control: a ledge seen too late');
  assert.strictEqual(asked(5, 0, -90, without('near: 7,', 'near: 4,')), 'leap', 'control: and leapt from where it stands');
});

test('random ledges: whatever it agrees to climb is climbed clear and stood on, and a script with a rule taken out is caught', () => {
  let seed = 5;
  const rand = () => { seed = (seed * 48271) % 2147483647; return seed / 2147483647; };
  const lands = Array.from({ length: 900 }, () => {
    const high = Array.from({ length: 4 }, () => (rand() < 0.75 ? 2 + Math.floor(rand() * 2) : Math.floor(rand() * 5))), cut = Math.floor(rand() * 5) - 2, burns = rand() < 0.15 ? 9 + Math.floor(rand() * 3) : 99, first = 2 + Math.floor(rand() * 2);
    const blocks = new Set(Array.from({ length: 5 }, () => `${5 + Math.floor(rand() * 7)},${Math.floor(rand() * 9)},${Math.floor(rand() * 7) - 3}`)), roof = rand() < 0.2 ? 6 + Math.floor(rand() * 3) : 99;
    const top = (x, z) => (x < 9 ? 0 : z < cut ? high[0] : first);
    return { w: land((x, y, z) => y < top(x, z) || y === roof || (y >= top(x, z) && blocks.has(`${x},${y},${z}`) && rand2(x, y, z)), (x, y, z) => x === burns && y === top(x, z) - 1), at: { x: 5 + rand() * 2.9, y: 0, z: rand() * 2 - 1, yaw: -90 + (rand() * 100 - 50), past: [] }, to: { x: 9 + rand() * 6, y: first, z: rand() * 6 - 3 } };
  });
  function rand2(x, y, z) { return ((x * 7 + y * 13 + z * 29) & 1) === 0; }
  const run = (fn) => { let climbs = 0; const bad = []; for (const l of lands) { if (!l.w.free(l.at.x, 0, l.at.z, 4.95)) continue; const r = fn(l.w, l.at, l.to); if (r.ok) { climbs++; bad.push(...climbFaults(l.w, r)); } } return { climbs, bad }; };
  const good = run(leshyClimb);
  assert.ok(good.climbs > 100, `only ${good.climbs} climbs: the land tests nothing`);
  assert.deepStrictEqual(good.bad.slice(0, 5), []);
  const without = (from, to) => { assert.strictEqual(LEAP.split(from).length, 2, from); return run(leaper(game.global, (t) => t.replace(from, () => to)).leshyClimb).bad.length; };
  assert.ok(without('    if (!hold) continue\n', '') > 0, 'its hands on nothing');
  assert.ok(without('!leshyStands(world, lx, top, lz, 0.95) || ', '') > 0, 'the ground up there unchecked');
  assert.ok(without('!world.free(sx, from.y, sz, rise + 4.95, 0) ||', '') > 0, 'the air over its foot unchecked');
  assert.ok(without('return world.free(sx + d.x * a, top, sz + d.z * a, 4.95, 0)', 'return true') > 0, 'the air over the ledge unchecked');
  assert.ok(without('    if (!clear) { fail(3); continue }\n', '') > 0, 'its last steps unchecked');
  console.log(`        ${good.climbs} climbs in ${lands.length} looks`);
});

// ---- the look, tick by tick ----

// The real leshyAsk (server_scripts/faetouched_leshy.js) asked each tick as Instinct does, of a creature that runs or stands before a
// gap, or before a ledge `high` blocks up. A tick's time for looks is up after `steps` readings of the land; at most `ticks` ticks. Gives what it offers and when.
// In a tick the game sets a creature's old place to where it is, then it thinks, and only then it moves: no step can be read off it.
// slant: blocks along z for each along x of the line it is sent, which leads to where its goal was, and not to where that is now.
const SERVER = read('server_scripts/faetouched_leshy.js'), ASKS = SERVER.slice(SERVER.indexOf('var LESHY_NEAR_EDGE'), SERVER.indexOf('// The first look of all'));
function looks({ steps, ticks = 200, from = 0.5, sprint = true, paced = 6, slant = 0, veer = 0, flees = 0, high = 0, pace = 'sprint', air = () => false, ways = [high > 0 ? 'climb' : 'leap'], edit = (s) => s, ahead = null }) {
  let reads = 0, budget = 0, stands = false, told = '', got = null, asked = -99, longest = 0, halted = 999;
  const ground = land(high > 0 ? (x, y) => y < (x < 24 ? 0 : high) : (x, y) => y < 0 && (x < 24 || x >= 30)), edge = high > 0 ? 23.05 : 24.95, count = (f) => (...a) => { reads++; return f(...a); };
  const world = { ...ground, tops: count(ground.tops), free: count(ground.free), harm: count(ground.harm), open: count(ground.open) };
  const v = gait.paces[pace].blocksPerTick, me = { x: from, y: 0, z: 0.5, xo: from, zo: 0.5 }, goal = { x: 45, y: high, z: 0.5 };
  const text = edit(ASKS);
  const api = vm.compileFunction(`${LEAP}\nvar LESHY_IN_STRIDE = 20, LESHY_OFF_PLAN = 0.3\n${text}\nreturn { leshyAsk, ahead: (n) => { if (n != null) leshyAhead = n; return leshyAhead } }`, ['global', 'LeshyPaces', 'leshyWorld', 'leshyOff'])(game.global, gait.paces, () => world, () => 0);
  api.ahead(ahead);
  let going = sprint ? v : 0;
  const mob = {
    getX: () => me.x, getY: () => me.y, getZ: () => me.z, get xo() { return me.xo; }, get zo() { return me.zo; }, getYaw: () => -90, tickCount: 0,
    getStringUuid: () => 'it', level: { getTime: () => mob.tickCount }, persistentData: { putString: (_, s) => { told = s; } },
  };
  const all = [];
  for (let t = 0; t < ticks && got === null; t++) {
    mob.tickCount++;
    const moves = sprint && !stands;
    going = going * 0.546 + (moves ? v * 0.454 : 0); // the game's own drag on the ground: it neither stops nor sets off at once
    const dx = edge - me.x > going ? going / Math.hypot(1, slant) : 0, dz = dx * slant + (dx > 0 && moves && t > 20 ? veer : 0); // a look that ends in a leap begins before tick 20
    me.x += dx; me.z += dz; // in the tick before
    me.xo = me.x; me.zo = me.z;
    if (t > 20) goal.x -= flees;
    // while a look goes on it is asked each tick, else every five
    const on = asked === mob.tickCount - 1;
    if (!on && mob.tickCount % 5 !== 0) continue;
    if (air(t)) { if (on) asked = mob.tickCount; continue; } // it waits for ground under it
    budget = reads + steps;
    const before = reads;
    told = '';
    stands = false; // a look that says nothing lets it come on
    api.leshyAsk(mob, {
      x: () => goal.x, y: () => goal.y, z: () => goal.z, clear: () => edge - me.x, speed: () => Math.hypot(dx, dz), stepX: () => dx, stepZ: () => dx * slant, paced: () => paced + t, allows: (w) => ways.includes(w),
      goesOn: () => on, late: () => reads >= budget, later: (stand) => { asked = mob.tickCount; stands = stand; }, halt: () => { if (edge - me.x <= halted - 1.5) { stands = true; halted = edge - me.x; } },
      offer: (way, plan, x, y, z) => { got = { way, plan, land: { x, y, z }, tick: t, at: me.x, z: me.z }; return true; },
    });
    longest = Math.max(longest, reads - before);
    if (told) all.push(told);
  }
  return { got, longest, reads, all, ahead: api.ahead() };
}

test('a look is spread over ticks: it ends in the same leap, and no tick has more of it than its time holds', () => {
  const once = looks({ steps: 1e9 });
  assert.ok(once.got && once.got.way === 'leap', JSON.stringify(once));
  for (const steps of [30, 60, 120, 300]) {
    const slow = looks({ steps });
    assert.ok(slow.got, `${steps}: ${JSON.stringify(slow)}`);
    assert.strictEqual(slow.got.plan, once.got.plan, `${steps} readings a tick`);
    assert.ok(slow.longest < steps + 30, `${slow.longest} readings in one tick, where its time holds ${steps}`);
    const p = PLAN.read(slow.got.plan.slice(slow.got.plan.indexOf(' ') + 1));
    assert.ok(p.kind === 'run' && Math.abs(p.x - slow.got.at) < 0.2, `planned from ${p.x}, begun at ${slow.got.at}`);
  }
  const all = looks({ steps: 30, edit: (s) => { assert.strictEqual(s.split(' && !ask.late()').length, 2); return s.replace(' && !ask.late()', ''); } });
  assert.ok(all.longest > 200, `a script that never asks for the time takes only ${all.longest} readings in one tick`);
});

test('a look for a climb is spread over ticks too: it comes on to the ledge meanwhile, and climbs from its foot', () => {
  for (const pace of ['walk', 'jog', 'sprint']) for (const steps of [1, 10, 40, 1e9]) {
    const r = looks({ steps, from: 16, high: 3, pace, ticks: 400 }), what = `${pace}, ${steps} readings a tick: ${JSON.stringify(r)}`;
    assert.ok(r.got && r.got.way === 'climb' && r.got.at > (steps < 1e9 ? 20.05 : 21.3), what); // a slow look ends where a fast one stopped for it
    assert.ok(r.longest < steps + 40, what);
    const p = PLAN.read(r.got.plan.slice(r.got.plan.indexOf(' ') + 1)), at = PLAN.place(p, 0);
    assert.ok(Math.hypot(at.x - r.got.at, at.z - r.got.z) < 0.3, what);
  }
  const whole = looks({ steps: 1e9, from: 16, high: 3, pace: 'jog' });
  assert.ok(whole.longest > 60, `in one tick it reads only ${whole.longest} times: this shows nothing`);
});

test('one that looks for a ledge to climb where there is a gap stops while it has the room to leap from standing', () => {
  const tries = (pace, edit) => [1, 3, 10, 20, 40, 120, 1e9].flatMap((steps) => [15, 15.5, 16, 16.5, 17, 17.5, 18, 18.5].map((from) => looks({ steps, from, pace, ways: ['climb', 'leap'], ticks: 400, edit })));
  const over = (pace, edit = (s) => s) => tries(pace, edit).filter((r) => r.got && r.got.way === 'leap').length;
  const without = (x, y) => (s) => { assert.strictEqual(s.split(x).length, 2); return s.replace(x, y); };
  const jog = over('jog'), sprint = over('sprint'), runsOn = over('sprint', without('? LESHY_STOPS_BY :', '? LESHY_NEAR_LEDGE :')), creeps = over('sprint', (s) => without('look.stands || clear', 'clear')(without('|| speed < Number(LeshyPaces.walk.blocksPerTick) * 0.9)', '|| speed <= 0.02)')(s)));
  console.log(`        of 56 it leaps in ${jog} at a jog, ${sprint} at a sprint; ${runsOn} where it runs on as it looks, ${creeps} where it creeps on as it slows down`);
  assert.ok(jog >= 54 && sprint >= 53, `it leaps in only ${jog} and ${sprint} of 56`);
  assert.ok(runsOn < 45 && creeps < 45, 'one that runs or creeps on to the edge as it looks leaps as often: this shows nothing');
});

test('it looks from where it will be, whether or not it runs straight at its goal', () => {
  const step = 'step = { x: Number(ask.stepX()), z: Number(ask.stepZ()) }', by = (x, z) => (s) => { assert.strictEqual(s.split(step).length, 2); return s.replace(step, `step = { x: ${x}, z: ${z} }`); };
  const old = by('at.x - Number(mob.xo)', 'at.z - Number(mob.zo)'), line = by('(goal.x - at.x) / Math.hypot(goal.x - at.x, goal.z - at.z) * speed', '(goal.z - at.z) / Math.hypot(goal.x - at.x, goal.z - at.z) * speed');
  const runs = (r) => r.got !== null && PLAN.read(r.got.plan.slice(r.got.plan.indexOf(' ') + 1)).kind === 'run';
  for (const steps of [30, 60, 120, 300]) for (const slant of [0, 0.03, -0.06]) {
    const r = looks({ steps, slant });
    assert.ok(runs(r), `${steps} readings a tick, ${slant}: ${JSON.stringify(r)}`);
    assert.ok(!runs(looks({ steps, slant, edit: old })), 'by its old place, which is where it is, it leaps out of its sprint too: this shows nothing');
  }
  assert.ok(!runs(looks({ steps: 30, slant: -0.06, edit: line })) && runs(looks({ steps: 30, edit: line })), 'by the line to its goal it leaps as well: this shows nothing');
});

test('a tick in the air now and then, as on uneven ground, does not cost it its look', () => {
  for (const steps of [30, 60, 120, 300, 1e9]) for (const every of [4, 6]) {
    const air = Array.from({ length: every }, (_, n) => looks({ steps, air: (t) => t % every === n }));
    assert.ok(air.filter((r) => r.got && / run /.test(r.got.plan)).length >= every - 1, `one tick in ${every} in the air, ${steps} readings a tick: ${JSON.stringify(air.map((r) => [r.got && r.got.plan, r.all]))}`);
  }
  const drops = looks({ steps: 60, air: (t) => t % 6 === 0, edit: (s) => { assert.strictEqual(s.split('!ask.goesOn()').length, 2); return s.replace('!ask.goesOn()', 'mob.tickCount % 6 === 2'); } });
  assert.ok(!drops.got || !/ run /.test(drops.got.plan), 'a look begun anew after each such tick ends in a leap too: this shows nothing');
});

test('from standing it waits for its answer, however long that takes', () => {
  for (const steps of [1, 5, 40, 1e9]) {
    const r = looks({ steps, from: 21, sprint: false });
    assert.ok(r.got, `${steps}: ${JSON.stringify(r)}`);
    assert.strictEqual(PLAN.read(r.got.plan.slice(r.got.plan.indexOf(' ') + 1)).kind, 'stand');
  }
});

test('a look that comes too late, or that it or its goal has left behind, ends in no leap from there', () => {
  const late = looks({ steps: 1, ahead: 4 });
  assert.ok(late.got === null || PLAN.read(late.got.plan.slice(late.got.plan.indexOf(' ') + 1)).kind === 'stand', JSON.stringify(late.got));
  assert.ok(late.all.includes('its look took too long') && late.ahead === 20, JSON.stringify(late.all) + late.ahead);
  const veers = looks({ steps: 30, veer: 0.05, ticks: 40 });
  assert.ok(veers.all.includes('it came to another place than it looked from'), JSON.stringify(veers));
  const back = looks({ steps: 30, flees: 2.5, ticks: 35 });
  assert.ok(back.got === null && back.all.some((s) => /no nearer any more/.test(s)), JSON.stringify(back));
  assert.strictEqual(looks({ steps: 1e9, ahead: 20 }).ahead, 4, 'after a quick look it looks no farther ahead than it must');
});

// ---- the play ----

const PLANS = { // blocks 7 ticks apart are nobody's: these stand for the shortest, a middling and the longest leap
  'a short hop': { kind: 'run', ticks: 12, ahead: 0.35, up: 0.33, land: 'hands' },
  'up a ledge': { kind: 'run', ticks: 22, ahead: 0.34, up: 4 / 22 + 0.055 * 11, land: 'feet' },
  'far down': { kind: 'run', ticks: 33, ahead: 0.42, up: -12 / 33 + 0.055 * 16.5, land: 'hands' },
  'from standing': { kind: 'stand', ticks: 20, ahead: 0.35, up: 0.55, land: 'hands' },
};
const CLIMBS = { // lead 5 is the least, a turn; 25 walks up to it
  'two up at once': { kind: 'climb', x: 0, ticks: 5, ahead: 0, up: 2, land: 'feet', side: 0 },
  'three up after a few steps': { kind: 'climb', x: 1.1, ticks: 25, ahead: 1.1, up: 3, land: 'feet', side: 0 },
};
const V = gait.paces.sprint.blocksPerTick;
const spec = JSON.parse(fs.readFileSync(path.join(__dirname, '..', 'art/blockbench/mobs/leshy.mob.json'), 'utf8'));
const model = mobx.readBones(JSON.parse(fs.readFileSync(path.join(__dirname, '..', 'art/blockbench/mobs', spec.model), 'utf8')));
const contacts = [...spec.feet.map((f) => paces.solePoints(f, model)), ...Object.entries(spec.palms).map(([b, p]) => paces.palmPoints(b, p, model))];
const poser = paces.poser(model, model.map((b) => b.name), mobx.channelAt), { read: poseOf, place } = poser, Controller = controllerOf(clips, poser);

// One leap as a player sees it, along +x. late: the ticks word takes to arrive; with: how many ticks of its places come with the
// plan's text, 2 in single player, where both are there at once; phase: ticks of sprint before it; before and after it the creature
// runs (or stands). again: a second leap, 6 ticks after the first has ended. Gives what was drawn in each frame.
function see(scripts, spec1, { late = 1, with: w = 2, phase = 0, fps = 40, broken = null, again = null } = {}) {
  const P = scripts.global.leshyPlan, run = spec1.kind === 'run', t0 = 40 + phase, text = P.begin(P.write({ x: 0, y: 0, z: 0, dx: 1, dz: 0, gravity: 0.055, ...spec1 }), t0), p = P.read(text);
  const t1 = t0 + p.end + 6, end = P.place(p, p.end), text2 = again && P.begin(P.write({ x: end.x, y: end.y, z: 0, dx: 1, dz: 0, gravity: 0.055, ...again }), t1), p2 = again && P.read(text2);
  const server = (n) => { // the creature's place once tick n of the server is over
    if (again && n > t1) { const q = P.place(p2, Math.min(n - t1, p2.end)); return [q.x + (p2.land === 'hands' ? V * Math.max(0, n - t1 - p2.end) : 0), q.y]; }
    if (n <= t0) return [run ? V * (n - t0) : 0, 0];
    if (broken != null && n > t0 + broken) n = t0 + broken;
    const q = P.place(p, Math.min(n - t0, p.end));
    return [q.x + (p.land === 'hands' && broken == null ? V * Math.max(0, n - t0 - p.end) : 0), q.y];
  };
  let x = server(0)[0], y = 0, steps = 0, tx = x, ty = 0, next = 1.013; // frames fall anywhere in a tick
  const frames = [], mob = {
    tickCount: 0, setSyncedData() {}, xo: x, zo: 0, yo: 0, yBodyRot: -90, yBodyRotO: -90, getX: () => x, getY: () => y, getZ: () => 0, getStringUuid: () => 'leshy', getYaw: () => -90, setBodyYaw() {}, getBbWidth: () => 1.9,
    setPos(a, b) { x = a; y = b; }, setBoundingBox(b) { mob.box = b.v; }, getAttributeValue: () => (run ? gait.paces.sprint.movementSpeed : gait.paces.walk.movementSpeed),
    getSyncedData: (key) => (key !== 'leshy_plan' || mob.tickCount < t0 + late + w ? null : again && mob.tickCount >= t1 + late + w ? text2 : broken != null && mob.tickCount >= t0 + broken + late + w ? '' : text), level: { isClientSide: () => true, getTime: () => mob.tickCount - late, noCollision: () => true },
  };
  const c = new Controller(scripts.controller, mob);
  for (let n = 1; n < (again ? t1 + p2.end : t0 + p.end) + 45; n++) {
    mob.tickCount = n; mob.xo = x; mob.yo = y;
    const was = server(n - 1 - late), before = server(n - 2 - late);
    if (was[0] !== before[0] || was[1] !== before[1]) { [tx, ty] = was; steps = 3; }
    if (steps > 0) { x += (tx - x) / steps; y += (ty - y) / steps; steps--; }
    scripts.tick({ ...mob, entity: mob, level: mob.level, getX: mob.getX, setPos: mob.setPos, setBoundingBox: mob.setBoundingBox });
    for (; next < n + 1; next += 20 / fps) {
      const f = next - n;
      c.frame(n + f, f);
      frames.push({ now: n + f, x: mob.xo + (x - mob.xo) * f, y: mob.yo + (y - mob.yo) * f, clip: c.raw, at: c.at, state: c.state, pose: c.pose, n });
    }
  }
  return { frames, log: c.log, p, t0, t1, server };
}
const short = (n) => n.replace('animation.leshy.', '');
// the farthest a foot or palm near the ground slides over it between two moments, in blocks
function slides(r, from, to, only = () => true) {
  const slip = contacts.map(() => 0);
  let worst = 0, prev = null;
  for (const f of r.frames) {
    const now = contacts.map((limb) => limb.map((q) => place(q, f.pose))), ground = r.p.land === 'feet' && f.x > 8 ? r.server(1e6)[1] : f.x > 8 ? r.server(1e6)[1] : 0;
    if (prev && f.now >= from && f.now <= to && only(f)) now.forEach((limb, i) => {
      let low = 0;
      limb.forEach((q, j) => { if (q[1] < limb[low][1]) low = j; });
      const near = limb[low][1] + (f.y - ground) * 16 < paces.FLAT;
      slip[i] = near ? slip[i] + limb[low][2] - prev.now[i][low][2] - (f.x - prev.x) * 16 : 0;
      if (Math.abs(slip[i]) / 16 > worst) worst = Math.abs(slip[i]) / 16;
    });
    prev = { now, x: f.x };
  }
  return worst;
}

test('the clips of a leap come in their order and on time, at any latency and frame rate', () => {
  for (const [name, plan] of Object.entries(PLANS)) for (const late of [0, 1, 3, 5]) for (const fps of [13, 40, 144]) {
    const r = see(startup(), plan, { late, fps, phase: 3 }), seen = r.log.filter((l) => l.now >= r.t0).map((l) => short(l.name)), what = `${name}, ${late} ticks late, ${fps} fps: ${seen}`;
    const rise = plan.kind === 'run' ? 'jump' : 'jump_stand', down = plan.land === 'feet' ? 'land_feet' : 'land';
    assert.strictEqual(seen.filter((n) => n === rise).length, 1, what);
    assert.strictEqual(seen.filter((n) => n === down).length, 1, what);
    assert.ok(seen.indexOf(rise) < seen.indexOf(down), what);
    assert.match(seen[seen.length - 1], plan.land === 'feet' ? /^idle$/ : /^sprint/, what);
    assert.ok(r.log.filter((l) => /jump|land/.test(l.name)).every((l) => l.hold), `${what}: a move must be held, not looped`);
    // the landing clip must be where it lands when the creature is seen to land
    const touch = r.frames.find((f) => short(f.clip) === down && f.state === 'RUNNING' && Math.abs(f.y - r.server(1e6)[1]) < 1e-6);
    assert.ok(touch && Math.abs(touch.at - gait.moves[down].down) < 1 + 20 / fps, `${what}: ${touch && touch.at} at the ground, not ${gait.moves[down].down}`);
  }
});

test('it is seen to go smoothly: no jump in its place, and back in the server\'s hands at the end', () => {
  for (const [name, plan] of Object.entries(PLANS)) for (const late of [0, 2, 5]) for (const w of [1, 2]) {
    const r = see(startup(), plan, { late, with: w }), steps = r.frames.slice(1).map((f, i) => Math.hypot(f.x - r.frames[i].x, f.y - r.frames[i].y) / (f.now - r.frames[i].now));
    assert.ok(Math.max(...steps) < 1.5, `${name}, ${late} late: ${Math.max(...steps).toFixed(2)} blocks in a tick`);
    const end = r.frames[r.frames.length - 1], now = r.server(end.n);
    assert.ok(Math.abs(end.x - now[0]) < V * (late + 4) && Math.abs(end.y - now[1]) < 0.01, `${name}, ${late} late: ends ${(now[0] - end.x).toFixed(2)} behind`);
  }
});

test('a climb is seen as it is told: a walk to the foot, the clip on its time, no jump in its place, and then it stands up there', () => {
  for (const [name, plan] of Object.entries(CLIMBS)) for (const late of [0, 1, 3, 5]) for (const fps of [13, 40, 144]) {
    const r = see(startup(), plan, { late, fps }), clip = plan.up === 3 ? 'climb_3' : 'climb_2', what = `${name}, ${late} late, ${fps} fps`;
    const seen = r.log.filter((l) => l.now >= r.t0).map((l) => short(l.name)), at = seen.indexOf(clip);
    assert.ok(at >= 0 && seen.lastIndexOf(clip) === at, `${what}: ${seen}`);
    assert.deepStrictEqual(seen.slice(0, at).filter((n) => n !== 'idle').map((n) => n.replace(/\..*/, '')), plan.ticks >= 10 ? ['walk'] : [], `${what}: ${seen}`);
    assert.strictEqual(seen[seen.length - 1], 'idle', `${what}: ${seen}`);
    assert.ok(r.log.filter((l) => /climb/.test(l.name)).every((l) => l.hold), `${what}: held, not looped`);
    // the clip's own rise and the creature's go together: its hands stay on the edge
    const M = gait.moves[clip], way = (t) => { const i = Math.max(0, Math.min(M.rise.length - 2, Math.floor(t))); return M.rise[i] + (M.rise[i + 1] - M.rise[i]) * (t - i); };
    const apart = Math.max(...r.frames.filter((f) => short(f.clip) === clip && f.state === 'RUNNING' && f.at > M.off && f.at < M.down).map((f) => Math.abs(f.y - way(f.at))));
    assert.ok(apart < (fps < 20 ? 0.2 : 0.12), `${what}: the clip is ${apart.toFixed(2)} blocks off the climb`);
    const steps = r.frames.slice(1).map((f, i) => Math.hypot(f.x - r.frames[i].x, f.y - r.frames[i].y) / (f.now - r.frames[i].now));
    assert.ok(Math.max(...steps) < 0.45, `${what}: ${Math.max(...steps).toFixed(2)} blocks in a tick`);
    const end = r.frames[r.frames.length - 1], now = r.server(end.n);
    assert.ok(Math.abs(end.x - now[0]) < 0.05 && Math.abs(end.y - now[1]) < 0.01, `${what}: ends at ${end.x.toFixed(2)} ${end.y.toFixed(2)}`);
  }
});

test('a leap from standing is played as far behind the server as a running creature is seen, no farther', () => {
  const lag = (text) => { // in ticks, in the middle of the air
    const r = see(startup(text), PLANS['from standing'], { late: 0 }), n = r.t0 + r.p.off + 12, last = r.frames.filter((f) => f.n === n).pop(), start = r.frames.find((f) => f.n === n), x = start.x + (last.x - start.x) / (last.now - start.now) * (n + 1 - start.now);
    return (r.server(n)[0] - x) / r.p.ahead;
  };
  assert.ok(lag(START) > 1.9 && lag(START) < 3.1, `${lag(START).toFixed(2)} ticks behind`);
  assert.ok(lag(START.replace('seen.t = -2', 'seen.t = -4')) > 4, 'the control is as near');
});

test('its feet and palms hold the ground, from every eighth of the stride; with the plan not played on the client they do not', () => {
  let worst = 0;
  for (let k = 0; k < 8; k++) for (const late of [0, 2]) {
    const r = see(startup(), PLANS['a short hop'], { late, phase: k * 2 });
    worst = Math.max(worst, slides(r, r.t0, r.t0 + r.p.end + 12));
  }
  for (const n of ['up a ledge', 'from standing']) { const r = see(startup(), PLANS[n]); worst = Math.max(worst, slides(r, r.t0, r.t0 + r.p.end + 12)); }
  assert.ok(worst < 1, `slides ${worst.toFixed(2)} blocks`);
  // the brake by itself, where both feet stand: from the wind-up's second tick to the launch. And the ground, met at once
  const brake = (scripts, opt) => { const r = see(scripts, PLANS['a short hop'], opt); return slides(r, 0, 1e9, (f) => short(f.clip) === 'jump' && f.state === 'RUNNING' && f.at > 2 && f.at < 16); };
  const hover = (scripts) => { const r = see(scripts, PLANS['a short hop'], { late: 2 }), top = r.frames.findIndex((f) => f.y > 0.8), down = r.frames.slice(top); return down.filter((f) => f.y < 0.4 && f.y > 0.02).length / 2; };
  let braked = 0;
  const brakes = (text, rates) => [0, 2, 4, 6, 8, 10, 12, 14].flatMap((phase) => rates.map((fps) => brake(startup(text), { late: 2, phase, fps })));
  braked = Math.max(...brakes(START, [40, 60, 144]));
  const slow = brakes(START, [13, 23]);
  assert.ok(Math.max(...slow) < 0.2, `${Math.max(...slow).toFixed(2)} in the brake at 13 to 23 frames a second`);
  console.log(`        at worst ${worst.toFixed(2)} blocks, ${braked.toFixed(2)} in the brake, ${hover(startup())} ticks just over the ground, where the game's own smoothing hangs ${hover(startup(START.replace('  mob.setPos(at.x, at.y, at.z)\n', '')))}`);
  assert.ok(braked < 0.1 && hover(startup()) <= 2, `${braked.toFixed(2)} in the brake`);
  // the controls: the same clips on the game's own smoothing, and with the plan's clock not leaning to the clip's
  const bare = startup(START.replace('  mob.setPos(at.x, at.y, at.z)\n', ''));
  assert.ok(brake(bare, { late: 2, phase: 0 }) > 0.3 && hover(bare) > 4, `the first control slides ${brake(bare, { late: 2, phase: 0 })}, hangs ${hover(bare)}`);
  const sum = (l) => l.reduce((a, b) => a + b, 0), stiff = brakes(START.replace('seen.t += 1 - lean', 'seen.t += 1'), [13, 23]);
  assert.ok(sum(stiff) > 1.25 * sum(slow), `the second control slides ${sum(stiff).toFixed(2)} in all, against ${sum(slow).toFixed(2)}`);
});

test('a second leap on the same creature starts clean: no clip of the first comes back, whatever the two are', () => {
  const seen = (text, first, next) => { const r = see(startup(text), PLANS[first], { again: PLANS[next] }); return r.log.filter((l) => l.now >= r.t1).map((l) => short(l.name)); };
  for (const first of ['up a ledge', 'a short hop', 'from standing']) for (const next of ['from standing', 'a short hop']) {
    if (first === 'up a ledge' && next === 'a short hop') continue; // off its feet it stands
    const got = seen(START, first, next), rise = got.findIndex((n) => /^jump/.test(n));
    assert.ok(rise >= 0 && got.slice(0, rise).every((n) => /^(idle|walk|sprint)/.test(n)), `${first}, then ${next}: ${got}`);
    assert.deepStrictEqual(got.slice(rise + 1).map((n) => n.replace(/\..*/, '')).slice(0, 2), ['land', 'sprint'], `${first}, then ${next}: ${got}`);
  }
  // the control: as it was, the landing on its feet flashed up again
  const was = START.replace('show.steps = leshySteps(seen.plan, show, now, t); show.clip = null;', 'show.steps = leshySteps(seen.plan, show, now, t);').replace('      show.steps = null\n      show.clip = null\n', '      show.steps = null\n');
  assert.ok(seen(was, 'up a ledge', 'from standing').slice(0, 2).includes('land_feet'), 'the control is clean too');
});

test('a stride already on the copy the table names is started afresh', () => {
  // the sprint comes out of the jog on copy 4 at times: here always
  const four = (text) => text.replace('    show.start = show.next.start\n', '    show.start = 4\n');
  const runs = (text) => [0, 2, 4, 6, 8, 10, 12, 14].map((phase) => { const r = see(startup(four(text)), PLANS['a short hop'], { phase }); return { again: r.log.some((l) => l.now >= r.t0 && l.name === l.from), slide: slides(r, r.t0, r.t0 + r.p.off) }; });
  const now = runs(START), was = runs(START.replace('controller.forceAnimationReset()', ''));
  assert.ok(now.some((r) => r.again), 'no case has the copy playing already');
  assert.ok(Math.max(...now.map((r) => r.slide)) < 1, `slides ${Math.max(...now.map((r) => r.slide)).toFixed(2)}`);
  assert.ok(was.every((r) => !r.again) && Math.max(...was.map((r) => r.slide)) > Math.max(...now.map((r) => r.slide)), 'the control slides as little');
});

test('a leap broken off in the air lets go: the paces choose the clip again', () => {
  const r = see(startup(), PLANS['far down'], { broken: 35 }), after = r.log.filter((l) => l.now > r.t0 + 35);
  assert.ok(after.length && after[0].now < r.t0 + 35 + 1 + 2 + 1 && after.every((l) => !/jump|land/.test(l.name)), after.map((l) => `${short(l.name)} at ${(l.now - r.t0).toFixed(1)}`).join(', '));
  assert.strictEqual(short(r.log[r.log.length - 1].name), 'idle');
});

test('come into view in mid-leap it is where the leap is by then; a clock that runs ahead does not throw an old one forward', () => {
  const s = startup(), P = s.global.leshyPlan, text = P.begin(P.write({ x: 0, y: 0, z: 0, dx: 1, dz: 0, gravity: 0.055, ...PLANS['far down'] }), 1000), p = P.read(text);
  let put = null;
  const mob = { tickCount: 2, setSyncedData() {}, getStringUuid: () => 'v', getYaw: () => 0, setBodyYaw() {}, getX: () => (put ? put[0] : 0), getY: () => (put ? put[1] : 0), getZ: () => 0, getBbWidth: () => 1.9, getAttributeValue: () => gait.paces.walk.movementSpeed,
    setPos(...a) { put = a; }, setBoundingBox() {}, getSyncedData: (key) => (key === 'leshy_plan' ? text : null), level: { isClientSide: () => true, getTime: () => 1040, noCollision: () => true } };
  s.tick(mob);
  assert.ok(put && Math.abs(put[0] - P.place(p, 38).x) < 0.5, `at ${put}, where tick 38 is at ${P.place(p, 38).x}`);
  put = null;
  startup().tick({ ...mob, tickCount: 500 });
  assert.ok(put === null || put[0] < 0.1, `thrown to ${put}`);
});

test('its box is low on all fours and in the air, high when it rears, and never grows into a block', () => {
  const told = [], s = startup(), P = s.global.leshyPlan, p = P.read(P.write({ x: 0, y: 0, z: 0, dx: 1, dz: 0, gravity: 0.055, ...PLANS['up a ledge'] }));
  assert.deepStrictEqual([0, p.lead + 5, p.off + 5, p.touch + 2, p.touch + 20].map((t) => P.high(p, t)), [3.4, 4.95, 3.4, 3.4, 4.95]);
  let roof = false, box = null;
  const forgot = [], mob = { tickCount: 1, isAlive() { return !this.dead; }, persistentData: { remove: (n) => forgot.push(n) }, setSyncedData: (n, v) => told.push(`${n}=${v}`), getStringUuid: () => 'b', getYaw: () => 0, setBodyYaw() {}, getX: () => 0, getY: () => 0, getZ: () => 0, getBbWidth: () => 1.9, speed: gait.paces.sprint.movementSpeed,
    getAttributeValue() { return this.speed; }, setBoundingBox(b) { box = b.v; }, level: { isClientSide: () => false, noCollision: () => !roof } };
  s.tick(mob); assert.strictEqual(box[4], 3.4);
  assert.deepStrictEqual([told, forgot], [['leshy_plan=', 'leshy_show='], ['leshy_spot', 'leshy_show']], 'loaded again, it takes back the plan it was saved with, and where it was going');
  mob.tickCount = 2;
  roof = true; mob.speed = gait.paces.walk.movementSpeed; box = null; s.tick(mob); assert.strictEqual(box[4], 3.4, 'it stood up into the roof');
  mob.tickCount = 1; s.global.leshyFlights.b = { plan: p, t: 5 }; s.tick(mob);
  assert.ok(!s.global.leshyFlights.b, 'a flight from before the world was closed goes on');
  mob.tickCount = 2; s.global.leshyFlights.b = { plan: p, t: 5 }; s.tick(mob);
  assert.ok(s.global.leshyFlights.b, 'a flight is dropped while it lives');
  told.length = 0; mob.dead = true; s.tick(mob);
  assert.ok(!s.global.leshyFlights.b && told[0] === 'leshy_plan=', 'dead in mid-leap it is carried on along the arc');
  mob.dead = false;
  roof = false; box = null; s.tick(mob); assert.strictEqual(box[4], 4.95, 'standing still, it keeps its low box');
  box = null; s.tick(mob); assert.strictEqual(box, null, 'upright, the game\'s own box is right');
});

console.log(`\n${passed} passed`);
