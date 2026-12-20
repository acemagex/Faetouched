'use strict';
// What a creature with more than one pace needs from its clips (B-221), for tools/mob-export.js:
//   measureTravel   the speed of a gait in which all feet leave the ground (an all-fours bound): how far its scene
//                   travels, checked on the feet and palms while they lie flat on the floor
//   startAt         the same loop begun at another point of the stride
//   bestChanges     for every change of pace, where in the stride the next clip should start and how long the blend
//                   should take, so that the feet slide least
//
// Why changes need this: GeckoLib 4.9.4 (AnimationController.process) changes clips by holding the pose it had and
// blending it to the FIRST FRAME of the next clip; only then does that clip start to run. Every clip starting at the
// left foot's landing, a change at any other moment drags the feet over the ground. So each pace is written as several
// copies of its loop, each starting at another point, and the script picks the copy and the blend's length from the
// table made here.
//
// Lengths are model pixels (16 to a block), times ticks (20 a second), speeds blocks a tick unless said otherwise.

const DEG = Math.PI / 180;
const STEPS = 480;      // moments of a stride a gait is measured at
const FLAT = 1.0;       // px: a foot or palm is planted while its whole contact face is within this of the floor
const PHASES = 16;      // points of the stride a change is worked out for
const BLENDS = [3, 4, 5, 6, 7, 8]; // ticks
const BLENDS_IDLE = [4, 5, 6, 7, 8];
const WAITS = [0, 2, 4, 6]; // ticks the old clip may run on first, to a moment better for the change
const TURN_LIMIT = 32;  // degrees a tick a joint may turn in a blend; the sprint itself turns its arms by up to about 27
const SMOOTH = 0.5;     // how much of each tick's new speed the script takes into the speed it judges by
const HEAD_LIMIT = 0.28; // blocks a tick the head may move in a blend: rising from all fours in 3 ticks looked like a jump cut
const CHANGE_AT = 0.6;  // the share of the way from the old speed to the new at which the clip changes (hysteresis)
const STEP = [0.015, 0.01]; // blocks a tick: from standing it walks above the first, and stands again below the second

const round = (v, n) => { const r = Math.round(v * 10 ** n) / 10 ** n; return Object.is(r, -0) ? 0 : r; };

// ---- contact faces ----------------------------------------------------------------------------

// A foot's contact points: the lowest corners of its bone's unrotated boxes and of every bone under it (its toes).
function solePoints(foot, bones) {
  const under = (b) => { for (let p = b; p; p = bones.find((x) => x.name === p.parent)) if (p.name === foot) return true; return false; };
  const pts = [];
  for (const b of bones.filter(under)) {
    for (const c of b.cubes) {
      if (c.rotation && c.rotation.some((r) => r)) continue;
      for (const x of [c.from[0], c.to[0]]) for (const z of [c.from[2], c.to[2]]) pts.push({ bone: b.name, p: [x, c.from[1], z] });
    }
  }
  if (!pts.length) throw new Error(`foot bone "${foot}" has no unrotated cube to stand on`);
  const low = Math.min(...pts.map((q) => q.p[1]));
  return pts.filter((q) => q.p[1] <= low + 0.5);
}

// A palm's: one side of a named box, { "cube": "left_palm", "side": "+x" }.
function palmPoints(bone, spec, bones) {
  const b = bones.find((x) => x.name === bone), c = b && b.cubes.find((x) => x.name === spec.cube);
  if (!c) throw new Error(`palm of "${bone}": no box "${spec.cube}" in that bone`);
  if (c.rotation && c.rotation.some((r) => r)) throw new Error(`palm box "${spec.cube}" rests turned`);
  const m = /^([+-])([xyz])$/.exec(spec.side || '');
  if (!m) throw new Error(`palm of "${bone}": side must be one of +x -x +y -y +z -z`);
  const axis = 'xyz'.indexOf(m[2]), at = (m[1] === '+' ? c.to : c.from)[axis], [u, v] = [0, 1, 2].filter((i) => i !== axis);
  return [c.from[u], c.to[u]].flatMap((i) => [c.from[v], c.to[v]].map((j) => { const p = []; p[axis] = at; p[u] = i; p[v] = j; return { bone, p }; }));
}

// The sole as one face: the foot bone's own four outermost contact corners, so a bent toe does not lift it.
function soleFace(foot, bones) {
  const own = solePoints(foot, bones).filter((q) => q.bone === foot).map((q) => q.p);
  if (!own.length) throw new Error(`foot bone "${foot}" has no contact corner of its own`);
  const x = own.map((p) => p[0]), z = own.map((p) => p[2]), y = own[0][1];
  return [Math.min(...x), Math.max(...x)].flatMap((a) => [Math.min(...z), Math.max(...z)].map((b) => ({ bone: foot, p: [a, y, b] })));
}

// ---- a gait with all feet off the ground --------------------------------------------------------

// travelPx: how far the scene moved in one loop. move(point, bone, t) gives a model point's place at t seconds.
function measureTravel(clip, travelPx, faces, move) {
  const T = clip.animation_length, dt = T / STEPS, speed = travelPx / T; // px a second
  const limbs = {};
  let floor = Infinity;
  for (const [name, { kind, pts }] of Object.entries(faces)) {
    const at = Array.from({ length: STEPS + 1 }, (_, i) => pts.map((q) => move(q.p, q.bone, (i % STEPS) * dt)));
    const on = at.slice(0, STEPS).map((ps) => Math.max(...ps.map((p) => p[1])) < FLAT);
    const mid = at.map((ps) => [0, 2].map((k) => ps.reduce((s, p) => s + p[k], 0) / ps.length));
    const first = on.indexOf(false);
    let slide = 0, planted = 0, back = 0, x = 0, z = 0, box = [0, 0, 0, 0];
    if (first < 0) throw new Error(`${name} never leaves the floor`);
    for (let j = 0; j < STEPS; j++) { // from a moment it is off the floor, so a stance over the loop's seam counts whole
      const i = (first + j) % STEPS;
      if (!on[i]) { x = 0; z = 0; box = [0, 0, 0, 0]; continue; }
      const vz = mid[i + 1][1] - mid[i][1];
      planted++; back += vz;
      x += mid[i + 1][0] - mid[i][0]; z += vz - speed * dt;
      box = [Math.min(box[0], x), Math.max(box[1], x), Math.min(box[2], z), Math.max(box[3], z)];
      slide = Math.max(slide, Math.hypot(box[1] - box[0], box[3] - box[2]));
      floor = Math.min(floor, ...at[i].map((p) => p[1]));
    }
    limbs[name] = { kind, share: round(planted / STEPS, 3), slidePx: round(slide, 2), blocksPerSecond: planted ? round(back / planted / dt / 16, 2) : 0 };
  }
  const blocksPerTick = speed / 16 / 20;
  const most = (kind) => Math.max(0, ...Object.values(limbs).filter((l) => l.kind === kind).map((l) => l.slidePx));
  return { seconds: T, strideBlocks: round(travelPx / 16, 4), blocksPerTick: round(blocksPerTick, 6), slidePx: most('foot'), palmSlidePx: most('palm'), floorPx: round(floor, 2), limbs };
}

// ---- the same loop from another point -----------------------------------------------------------

const keysOf = (channel) => Object.entries(channel).map(([t, k]) => [Number(t), k]).sort((a, b) => a[0] - b[0]);
const timeKey = (t) => { const s = String(round(t, 4)); return s.includes('.') ? s : `${s}.0`; };

function startAt(clip, share) {
  const T = clip.animation_length, from = share * T;
  if (clip.loop !== true) throw new Error('only a loop can start at another point');
  const out = { ...clip, bones: {} };
  for (const [bone, channels] of Object.entries(clip.bones)) {
    out.bones[bone] = {};
    for (const [ch, frames] of Object.entries(channels)) {
      const keys = keysOf(frames);
      if (keys.some(([, k]) => k.easing)) throw new Error(`${bone} ${ch} has an eased key: only plain keys can be started elsewhere`);
      if (keys.length === 1) { out.bones[bone][ch] = frames; continue; }
      const value = (t) => {
        if (t <= keys[0][0]) return keys[0][1].vector;
        const i = keys.findIndex(([k]) => t <= k);
        if (i < 0) return keys[keys.length - 1][1].vector;
        const [t0, a] = keys[i - 1], [t1, b] = keys[i], u = (t - t0) / (t1 - t0);
        return a.vector.map((v, k) => round(v + (b.vector[k] - v) * u, 4));
      };
      const start = value(from), got = new Map([[0, start], [round(T, 4), start]]);
      for (const [t, k] of keys) {
        if (t >= T - 1e-4) continue; // the loop's end is its start
        const at = round((t - from + T) % T, 4);
        if (at > 1e-3 && at < T - 1e-3) got.set(at, k.vector);
      }
      out.bones[bone][ch] = Object.fromEntries([...got].sort((a, b) => a[0] - b[0]).map(([t, vector]) => [timeKey(t), { vector }]));
    }
  }
  return out;
}

// ---- poses, as GeckoLib draws and blends them ---------------------------------------------------------

// names: the bones that count. A pose is { bone: [rotation, position] }.
function poser(bones, names, channelAt) {
  const byName = new Map(bones.map((b) => [b.name, b]));
  const read = (clip, t) => Object.fromEntries(names.map((n) => { const c = clip.bones[n] || {}; return [n, [channelAt(c.rotation, t, [0, 0, 0]), channelAt(c.position, t, [0, 0, 0])]]; }));
  const mix = (a, b, f) => Object.fromEntries(names.map((n) => [n, [0, 1].map((k) => a[n][k].map((v, i) => v + (b[n][k][i] - v) * f))]));
  const place = (q, pose) => {
    let p = q.p;
    for (let b = byName.get(q.bone); b; b = byName.get(b.parent)) {
      const [r, s] = pose[b.name];
      let x = p[0] - b.origin[0], y = p[1] - b.origin[1], z = p[2] - b.origin[2], c, n;
      c = Math.cos(-r[0] * DEG); n = Math.sin(-r[0] * DEG); [y, z] = [y * c - z * n, y * n + z * c];
      c = Math.cos(-r[1] * DEG); n = Math.sin(-r[1] * DEG); [x, z] = [x * c + z * n, -x * n + z * c];
      c = Math.cos(r[2] * DEG); n = Math.sin(r[2] * DEG); [x, y] = [x * c - y * n, x * n + y * c];
      p = [x + b.origin[0] - s[0], y + b.origin[1] + s[1], z + b.origin[2] + s[2]];
    }
    return p;
  };
  const head = byName.has('head') ? { bone: 'head', p: byName.get('head').origin } : null;
  const headOf = (a, b) => { if (!head) return 0; const p = place(head, a), q = place(head, b); return Math.hypot(...p.map((v, i) => v - q[i])) / 16; };
  const turnOf = (a, b) => Math.max(...names.flatMap((n) => a[n][0].map((v, i) => Math.abs(v - b[n][0][i]))));
  return { read, mix, place, headOf, turnOf };
}

// ---- changes of pace ------------------------------------------------------------------------------

// paces: { name: { clip, blocksPerTick } } with one called "idle" (speed 0). points: the feet's and palms' contact points, a
// list for each limb. channelAt(channel, t, rest) reads a clip. starts: how many copies of each loop there are.
// Gives changes[from][to] = [[start, ticks, wait], ...], one for each of PHASES points of the stride the change may come at.
function bestChanges(paces, points, bones, channelAt, starts) {
  const byName = new Map(bones.map((b) => [b.name, b])), FINE = PHASES * starts;
  const used = new Set();
  for (const q of points.flat()) for (let b = byName.get(q.bone); b; b = byName.get(b.parent)) used.add(b.name);
  for (const p of Object.values(paces)) for (const b of Object.keys(p.clip.bones)) used.add(b);
  const names = [...used];
  const { read, mix, place, headOf, turnOf } = poser(bones, names, channelAt);
  const poses = {}, ticks = {}, V = {};
  for (const [n, p] of Object.entries(paces)) {
    ticks[n] = p.clip.animation_length * 20; V[n] = p.blocksPerTick;
    poses[n] = n === 'idle' ? [read(p.clip, 0)] : Array.from({ length: FINE }, (_, i) => read(p.clip, (i / FINE) * p.clip.animation_length));
  }
  const poseAt = (n, u) => poses[n][Math.round((((u % 1) + 1) % 1) * FINE) % poses[n].length];

  // One change as a player sees it: the server's speed settles as vanilla's friction lets it, the client closes a third
  // of the gap to the server's place each tick, and the clip changes once the seen speed has come far enough. `phase` is the
  // point of the stride at the tick the change falls due, as the script looks it up, not where the speed began to change.
  // It stops, giving nothing, once it is sure to score worse than `limit`.
  const score = (worst, total) => worst + total / 4;
  const BEGIN = 2; // the tick the server's speed starts to change
  function motion(from, to) { // the speed seen in each tick, and the tick the change falls due
    const a = V[from], b = V[to], seen = [];
    let server = a, lead = 2 * a, near = a, due = -1;
    for (let tick = 0; tick < 34; tick++) {
      server = server * 0.546 + (tick < BEGIN ? a : b) * 0.454;
      lead += server;
      seen.push(lead / 3); lead -= seen[tick]; near += (seen[tick] - near) * SMOOTH;
      const now = from === 'idle' && to === 'walk' ? near >= STEP[0] : to === 'idle' && from === 'walk' ? near <= STEP[1] : Math.abs(near - a) >= CHANGE_AT * Math.abs(b - a);
      if (due < 0 && now) due = tick;
    }
    return { seen, due };
  }
  function play(from, to, phase, start, blend, wait, limit) {
    const DT = 0.25, { seen: speeds, due } = moves[from][to];
    let g = from, u = phase - due / ticks[from], snap = null, k = 0, shown = null, prev = null, worst = 0, total = 0;
    const run = points.map(() => 0);
    for (let tick = 0; tick < speeds.length; tick++) {
      const seen = speeds[tick], change = tick === due + wait;
      for (let f = 0; f < 1; f += DT) {
        if (change && snap === null && shown) { snap = shown; k = 0; }
        let pose;
        if (snap && g === from) { pose = mix(snap, poseAt(to, start), Math.min(1, k / blend)); k += DT; if (k > blend) { g = to; u = start; } } else {
          pose = poseAt(g, u);
          if (g !== 'idle') u += DT / ticks[g];
        }
        shown = pose;
        const now = points.map((limb) => limb.map((q) => place(q, pose)));
        if (prev && tick >= BEGIN) {
          now.forEach((limb, i) => {
            let low = 0;
            limb.forEach((p, j) => { if (p[1] < limb[low][1]) low = j; });
            if (limb[low][1] < FLAT) {
              const slip = limb[low][2] - prev[i][low][2] - seen * DT * 16;
              run[i] += slip; total += Math.abs(slip); worst = Math.max(worst, Math.abs(run[i]));
            } else run[i] = 0;
          });
          if (score(worst, total) >= limit) return null;
        }
        prev = now;
      }
    }
    return { worst, score: score(worst, total) };
  }

  const changes = {}, slides = {}, moves = {};
  for (const from of Object.keys(paces)) moves[from] = Object.fromEntries(Object.keys(paces).map((to) => [to, motion(from, to)]));
  for (const from of Object.keys(paces)) {
    changes[from] = {};
    for (const to of Object.keys(paces)) {
      if (from === to) continue;
      const row = [];
      let most = 0;
      for (let i = 0; i < (from === 'idle' ? 1 : PHASES); i++) {
        let best = null;
        for (const wait of from === 'idle' ? [0] : WAITS) {
          for (let s = 0; s < (to === 'idle' ? 1 : starts); s++) {
            const left = poseAt(from, i / PHASES + (from === 'idle' ? 0 : wait / ticks[from])), next = poseAt(to, s / starts);
            const turn = turnOf(left, next), rise = headOf(left, next);
            const lengths = to === 'idle' || from === 'idle' ? BLENDS_IDLE : BLENDS;
            const fit = lengths.filter((n) => turn / n <= TURN_LIMIT && rise / n <= HEAD_LIMIT);
            for (const n of fit.length ? fit : [lengths[lengths.length - 1]]) {
              const r = play(from, to, i / PHASES, s / starts, n, wait, best ? best.score - 1e-9 : Infinity);
              if (r) best = { ...r, pick: [s, n, wait] };
            }
          }
        }
        row.push(best.pick);
        most = Math.max(most, best.worst);
      }
      changes[from][to] = row;
      slides[`${from} to ${to}`] = round(most / 16, 2);
    }
  }
  return { changes, slides };
}

// ---- joining a move to the paces --------------------------------------------------------------------

// A leap begins with LEAD ticks at the sprint's own speed, in which the client brings the stride round to the wind-up. Blended to it
// straight from the hind feet's landing, the feet are dragged 3 blocks over the ground; so the way goes through another copy
// of the sprint, one with its legs drawn up in the air, and the feet lift. It ends in the stride too: how long before the
// landing clip's end to leave it (out), into which copy of the sprint, over how many ticks.
// enter: for each of PHASES points of the stride at the lead's first tick, [wait, copy, blend, run, blend]: run on, blend to the copy,
// run it, blend to the wind-up; or [wait, blend] where straight is best. They add up to LEAD. leave: [out, copy, blend].
const LEAD = 10;
function moveJoins(sprint, jump, land, points, bones, channelAt, starts) {
  const byName = new Map(bones.map((b) => [b.name, b])), used = new Set([sprint, jump, land].flatMap((m) => Object.keys(m.clip.bones)));
  for (const q of points.flat()) for (let b = byName.get(q.bone); b; b = byName.get(b.parent)) used.add(b.name);
  const { read, mix, place, turnOf } = poser(bones, [...used], channelAt), V = sprint.blocksPerTick, stride = sprint.clip.animation_length * 20, DT = 0.5, FINE = 128;
  const table = (clip, n) => Array.from({ length: n + 1 }, (_, i) => read(clip, (i / n) * clip.animation_length));
  const runs = table(sprint.clip, FINE), run = (u) => runs[Math.round((((u % 1) + 1) % 1) * FINE) % FINE];
  const still = (m) => { const n = Math.round(m.ticks * 6), all = table(m.clip, n); return (t) => all[Math.max(0, Math.min(n, Math.round((t / m.ticks) * n)))]; };
  const jumps = still(jump), lands = still(land);
  const wayAt = (way, t) => { const i = Math.max(0, Math.min(way.length - 2, Math.floor(t))); return way[i] + (way[i + 1] - way[i]) * Math.min(1, t - i); };
  // how far a limb near the floor slides at worst from t0 to t1, and in all; null once it is sure to be worse than limit
  const slide = (poseAt, placeAt, t0, t1, limit) => {
    let prev = null, worst = 0, total = 0;
    const slip = points.map(() => 0);
    for (let t = t0; t <= t1 + 1e-9; t += DT) {
      const p = poseAt(t), now = points.map((limb) => limb.map((q) => place(q, p))), gone = placeAt(t) * 16;
      if (prev) now.forEach((limb, i) => {
        let low = 0;
        limb.forEach((c, j) => { if (c[1] < limb[low][1]) low = j; });
        if (limb[low][1] < FLAT) { const d = limb[low][2] - prev.now[i][low][2] - (gone - prev.gone); slip[i] += d; total += Math.abs(d); worst = Math.max(worst, Math.abs(slip[i])); } else slip[i] = 0;
      });
      if (worst + total / 4 >= limit) return null;
      prev = { now, gone };
    }
    return { worst, score: worst + total / 4 };
  };
  const first = jumps(0), enter = [], lead = (t) => (t < LEAD ? V * t : V * LEAD + wayAt(jump.way, t - LEAD));
  let enterWorst = 0;
  for (let i = 0; i < PHASES; i++) {
    let best = null;
    const take = (poseAt, pick) => { const r = slide((t) => (t < LEAD ? poseAt(t) : jumps(t - LEAD)), lead, 0, LEAD + 2, best ? best.score : Infinity); if (r) best = { ...r, pick }; };
    for (let wait = 0; wait <= LEAD - BLENDS[0]; wait++) {
      const held = run(i / PHASES + wait / stride), on = (t) => run(i / PHASES + t / stride), left = LEAD - wait;
      if (turnOf(held, first) / left <= TURN_LIMIT) take((t) => (t < wait ? on(t) : mix(held, first, (t - wait) / left)), [wait, left]);
      for (let copy = 0; copy < starts; copy++) for (let blend = 2; blend <= 6; blend++) {
        const through = run(copy / starts);
        if (turnOf(held, through) / blend > TURN_LIMIT) continue;
        for (let more = 0; more <= 4; more++) {
          const last = left - blend - more, leaves = run(copy / starts + more / stride);
          if (last < BLENDS[0] || last > BLENDS[BLENDS.length - 1] || turnOf(leaves, first) / last > TURN_LIMIT) continue;
          take((t) => (t < wait ? on(t) : t < wait + blend ? mix(held, through, (t - wait) / blend)
            : t < LEAD - last ? run(copy / starts + (t - wait - blend) / stride) : mix(leaves, first, (t - LEAD + last) / last)), [wait, copy, blend, more, last]);
        }
      }
    }
    if (!best) throw new Error(`no way from ${i}/${PHASES} of the sprint into the wind-up turns its joints slowly enough`);
    enter.push(best.pick);
    enterWorst = Math.max(enterWorst, best.worst);
  }
  const end = land.ticks;
  let best = null;
  for (let out = 0; out <= 4; out++) for (let k = 0; k < starts; k++) for (let blend = 2; blend <= 6; blend++) {
    const held = lands(end - out), next = run(k / starts);
    if (turnOf(held, next) / blend > TURN_LIMIT) continue;
    const r = slide((t) => (t < end - out ? lands(t) : t < end - out + blend ? mix(held, next, (t - end + out) / blend) : run(k / starts + (t - end + out - blend) / stride)),
      (t) => (t < end ? wayAt(land.way, t) : land.way[land.way.length - 1] + V * (t - end)), land.down, end + 10, best ? best.score : Infinity);
    if (r) best = { ...r, pick: [out, k, blend] };
  }
  if (!best) throw new Error('no way from the landing into the sprint turns its joints slowly enough');
  return { lead: LEAD, enter, leave: best.pick, slides: { 'sprint to jump': round(enterWorst / 16, 2), 'land to sprint': round(best.worst / 16, 2) } };
}

module.exports = { FLAT, PHASES, SMOOTH, CHANGE_AT, STEP, solePoints, soleFace, palmPoints, measureTravel, startAt, bestChanges, moveJoins, poser };
