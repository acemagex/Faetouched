'use strict';
// A move made over a running loop (B-224): the Leshy gores without breaking its stride. For tools/mob-export.js.
//
// The limbs must run on exactly as in the approved sprint, and a scene solved afresh in Cascadeur gives them a little
// differently every stride. So only what is new is taken from the scene: how the spine, neck and skull turn, as the difference
// between a stride with the move and a plain stride of the same scene at the same point. That is laid over the loop's own clip. The
// hips and legs are the loop's to the digit, so such a clip meets the loop wherever the difference is nothing. The arms hang on the
// chest, so each is bent anew: the hand keeps the loop's turn and place, or rides up with the shoulder while it is in the air.
//
// Angles are GeckoLib's file's (X and Y the other way round), lengths model pixels. A rotation is a 3 x 3 matrix, a list of rows.

const DEG = Math.PI / 180;
const mul = (a, b) => a.map((r) => [0, 1, 2].map((j) => r[0] * b[0][j] + r[1] * b[1][j] + r[2] * b[2][j]));
const apply = (m, v) => m.map((r) => r[0] * v[0] + r[1] * v[1] + r[2] * v[2]);
const T = (m) => [0, 1, 2].map((i) => m.map((r) => r[i]));
const add = (a, b) => a.map((v, i) => v + b[i]), sub = (a, b) => a.map((v, i) => v - b[i]), scale = (a, k) => a.map((v) => v * k);
const dot = (a, b) => a[0] * b[0] + a[1] * b[1] + a[2] * b[2], len = (a) => Math.sqrt(dot(a, a)), unit = (a) => scale(a, 1 / Math.max(1e-9, len(a)));
const cross = (a, b) => [a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]];
const I = [[1, 0, 0], [0, 1, 0], [0, 0, 1]];

// About X, then Y, then Z, as GeckoLib draws it and movePoint in tools/mob-export.js does.
function toMatrix(r) {
  const [a, b, c] = [-r[0] * DEG, -r[1] * DEG, r[2] * DEG], [ca, sa, cb, sb, cc, sc] = [Math.cos(a), Math.sin(a), Math.cos(b), Math.sin(b), Math.cos(c), Math.sin(c)];
  return mul([[cc, -sc, 0], [sc, cc, 0], [0, 0, 1]], mul([[cb, 0, sb], [0, 1, 0], [-sb, 0, cb]], [[1, 0, 0], [0, ca, -sa], [0, sa, ca]]));
}
// Back to angles, of the two ways to write a turn the one nearest to `near`, with no full turns between them.
function toAngles(m, near) {
  const b = Math.asin(Math.max(-1, Math.min(1, -m[2][0]))), a = Math.atan2(m[2][1], m[2][2]), c = Math.atan2(m[1][0], m[0][0]);
  const ways = [[a, b, c], [a + Math.PI, Math.PI - b, c + Math.PI]].map(([x, y, z]) => [-x / DEG, -y / DEG, z / DEG].map((v, i) => v - 360 * Math.round((v - near[i]) / 360)));
  const off = (w) => Math.max(...w.map((v, i) => Math.abs(v - near[i])));
  return off(ways[0]) <= off(ways[1]) ? ways[0] : ways[1];
}

// Every bone's turn and the place of its pivot, for a pose { bone: [angles, position] }.
function stand(bones, pose) {
  const out = {};
  for (const b of bones) { // parents come first
    const up = b.parent ? out[b.parent] : { turn: I, from: [0, 0, 0], at: [0, 0, 0] }, [r, p] = pose[b.name];
    out[b.name] = { at: add(up.at, apply(up.turn, add(sub(b.origin, up.from), [-p[0], p[1], p[2]]))), turn: mul(up.turn, toMatrix(r)), from: b.origin };
  }
  return out;
}
// A limb's own axes: along the bone, and square to the plane the limb bends in.
const axes = (along, normal) => { const x = unit(along), z = unit(sub(normal, scale(x, dot(normal, x)))); return T([x, cross(z, x), z]); };

// A share of a turn, about the same axis.
function part(m, share) {
  if (share >= 1) return m;
  const angle = Math.acos(Math.max(-1, Math.min(1, (m[0][0] + m[1][1] + m[2][2] - 1) / 2)));
  if (angle < 1e-6) return m;
  const [x, y, z] = unit([m[2][1] - m[1][2], m[0][2] - m[2][0], m[1][0] - m[0][1]]), c = Math.cos(angle * share), s = Math.sin(angle * share), k = 1 - c;
  return [[c + x * x * k, x * y * k - z * s, x * z * k + y * s], [y * x * k + z * s, c + y * y * k, y * z * k - x * s], [z * x * k - y * s, z * y * k + x * s, c + z * z * k]];
}

// spec: { trunk: [bones], neck: [bones], arms: [{ upper, bend, end }], taken: [bones whose turns are the scene's own, such as an arm held up] }. loop, plain and move: poses at one moment: the loop's
// clip, the plain stride and the move in the scene. ride: 0 to 1, how far a hand goes with its shoulder. share: how much of the
// difference the trunk takes; the neck takes all; whole: how much of it there is at this moment. Gives the pose, and how far a hand missed its place since the arm is too short.
function lay(bones, spec, loop, plain, move, ride, share = 1, whole = 1) {
  const pose = { ...loop }, missed = {};
  const turned = (n, much) => [toAngles(mul(toMatrix(loop[n][0]), part(mul(T(toMatrix(plain[n][0])), toMatrix(move[n][0])), whole * much)), loop[n][0]), loop[n][1]];
  for (const n of [...spec.trunk, ...spec.neck]) pose[n] = turned(n, spec.trunk.includes(n) ? share : 1);
  const up = (n) => bones.find((b) => b.name === n).parent;
  // a limb that is taken is held as in the scene, however the loop's own trunk leans: its first bone by its turn in the world
  (spec.taken || []).forEach((n, i) => {
    pose[n] = [toAngles(i ? toMatrix(move[n][0]) : mul(T(stand(bones, pose)[up(n)].turn), stand(bones, move)[n].turn), move[n][0]), loop[n][1]];
  });
  const was = stand(bones, loop), now = stand(bones, pose);
  for (const { upper, bend, end } of spec.arms) {
    const S0 = was[upper].at, E0 = was[bend].at, W0 = was[end].at, S = now[upper].at;
    const a = len(sub(E0, S0)), b = len(sub(W0, E0)), most = Math.max(0.985 * (a + b), len(sub(W0, S0))); // no straighter than the loop has it
    let W = add(W0, scale(sub(S, S0), ride));
    const far = len(sub(W, S));
    if (far > most) { missed[end] = far - most; W = add(S, scale(sub(W, S), most / far)); }
    const line = sub(W, S), d = len(line), x = unit(line), along = (a * a - b * b + d * d) / (2 * d), high = Math.sqrt(Math.max(0, a * a - along * along));
    // the elbow stays on the side it was
    const x0 = unit(sub(W0, S0)), out0 = sub(sub(E0, S0), scale(x0, dot(sub(E0, S0), x0))), side = unit(sub(out0, scale(x, dot(out0, x))));
    const E = add(S, add(scale(x, along), scale(side, high))), n0 = cross(x0, out0), n = cross(x, side);
    const turnUpper = mul(mul(axes(sub(E, S), n), T(axes(sub(E0, S0), n0))), was[upper].turn), turnBend = mul(mul(axes(sub(W, E), n), T(axes(sub(W0, E0), n0))), was[bend].turn);
    const parent = now[bones.find((q) => q.name === upper).parent].turn;
    pose[upper] = [toAngles(mul(T(parent), turnUpper), loop[upper][0]), loop[upper][1]];
    pose[bend] = [toAngles(mul(T(turnUpper), turnBend), loop[bend][0]), loop[bend][1]];
    pose[end] = [toAngles(mul(T(turnBend), was[end].turn), loop[end][0]), loop[end][1]];
  }
  return { pose, missed };
}

// The whole clip. loopAt(i) and sceneAt(f): poses by the frame, loop the loop's frames, plain the scene's frame where a plain stride
// begins, from and to the move's frames in the scene, whose strides begin at multiples of loop. Where a hand that stands would be
// pulled from its place, the trunk gives way, smoothly over the frames about it, until it is not.
// Over its last frames what is left of the move dies away, so that it ends in the loop's own pose.
// notice: frames by which what comes before the mark `until` takes longer, for whoever is to see it coming: the move goes there
// quickly, then ever slower, while the loop runs on. phase: the loop's frame it starts at; the scene's own once the mark is there.
const STANDS = 6, PULLED = 0.5; // px: a wrist lower than this in the loop carries weight; how far it may be pulled
const DIES = 9; // frames
const HELD = 0.12; // of the move, let go again in the middle of a notice: held in full over every part of the stride, the lowest point meets the ground
function layClip(bones, spec, loopAt, sceneAt, { loop, plain, from, to, phase = from, notice = 0, until = 0 }) {
  const sceneOf = (f) => { const i = f - from, wait = until + notice; return i <= 0 || !notice ? f : i >= wait ? f - notice : from + until * (1 - (1 - i / wait) ** 3); };
  const inLoop = (f) => (((phase + f - from) % loop) + loop) % loop, end = to + notice;
  const rideAt = (f) => { const b = (inLoop(f) / loop) * spec.ride.length, i = Math.floor(b); return spec.ride[i] + (spec.ride[(i + 1) % spec.ride.length] - spec.ride[i]) * (b - i); };
  const whole = (f) => { const u = Math.max(0, Math.min(1, (to - f) / DIES)); return u * u * (3 - 2 * u); };
  const held = (f) => { const u = (f - from) / (until + notice); return notice && u > 0 && u < 1 ? 1 - HELD * Math.sin(Math.PI * u) ** 2 : 1; };
  const at = (f, share) => { const s = sceneOf(f); return lay(bones, spec, loopAt(inLoop(f)), sceneAt(plain + (s % loop)), sceneAt(s), rideAt(f), share, whole(s) * held(f)); };
  const standing = (f) => { const s = stand(bones, loopAt(inLoop(f))); return spec.arms.filter((a) => s[a.end].at[1] < STANDS).map((a) => a.end); };
  const bears = new Map(), need = (f) => {
    if (!bears.has(f)) {
      const down = standing(f), pulled = (share) => Math.max(0, ...down.map((h) => at(f, share).missed[h] || 0));
      let share = 1;
      while (down.length && share > 0 && pulled(share) > PULLED) share = Math.round((share - 0.1) * 10) / 10;
      bears.set(f, share);
    }
    return bears.get(f);
  };
  const most = spec.most ?? 1; // of the difference, that the trunk ever takes
  const around = (f, r) => Array.from({ length: 2 * r + 1 }, (_, i) => f - r + i), low = (f) => Math.min(...around(f, 3).map(need));
  const poses = [], report = { share: 1, pulled: 0 };
  for (let f = from; f <= end; f++) {
    const share = Math.min(most, around(f, 2).reduce((s, g) => s + low(g), 0) / 5), r = at(f, share);
    report.share = Math.min(report.share, share);
    for (const h of standing(f)) report.pulled = Math.max(report.pulled, r.missed[h] || 0);
    poses.push(r.pose);
  }
  return { poses, report };
}

// A loop over a loop, such as a walk with one arm held up: its poses from 0 to loop - 1. from: the scene's frame where the stride to
// take begins. Its last MIXED frames run over into the stride before it, so that it meets itself.
const MIXED = 12;
function layLoop(bones, spec, loopAt, sceneAt, { loop, plain, from }) {
  const poses = [], report = { share: 1, pulled: 0 };
  for (let f = 0; f < loop; f++) {
    const late = Math.max(0, f - (loop - MIXED)) / MIXED, u = late * late * (3 - 2 * late), stride = (first) => {
      const here = sceneAt(first + f), before = u > 0 && sceneAt(first + f - loop);
      return u === 0 ? here : Object.fromEntries(Object.entries(here).map(([n, [r, p]]) => {
        const a = toMatrix(r);
        return [n, [toAngles(mul(a, part(mul(T(a), toMatrix(before[n][0])), u)), r), p]];
      }));
    };
    const r = lay(bones, spec, loopAt(f), stride(plain), stride(from), 0);
    for (const v of Object.values(r.missed)) report.pulled = Math.max(report.pulled, v);
    poses.push(r.pose);
  }
  return { poses, report };
}

module.exports = { toMatrix, toAngles, stand, lay, layClip, layLoop };
