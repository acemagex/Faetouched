'use strict';
// Gate 1 for the climbs' finished clips (B-224): node prototypes/leshy-moves/climb-gate.js
// A climb is posed and not solved: Cascadeur's physics knows no ground but the floor. So what the solve and the leap's audit would
// have held it to is measured here, on the clip as the game plays it, with the creature moved along its own path
// (art/blockbench/mobs/leshy_v2_climb_<n>.path.json: up first, then ahead) and the ledge where that file says it is:
//   its fastest joint in a frame (limit 30 degrees, as tools/cascadeur-leshy-audit.py)
//   how far a palm lies from the top of the ledge while it carries, and how far it slides there (limits 2 px and 1.5 px)
//   the same for each foot, from the frame it is set on the ledge
//   how deep any box of the model is inside the ledge (limit 3.5 px, a fifth of a block: a forearm lies across the edge while the
//   hands carry; the antlers and the loincloth apart)
// Exit 1 when one is over its limit.
const fs = require('fs'), path = require('path'), R = path.join(__dirname, '..', '..');
const mx = require(R + '/tools/mob-export.js'), P = require(R + '/tools/mob-paces.js'), O = require(R + '/tools/mob-overlay.js');
const dir = R + '/art/blockbench/mobs', spec = JSON.parse(fs.readFileSync(dir + '/leshy.mob.json', 'utf8')), bones = mx.readBones(JSON.parse(fs.readFileSync(path.join(dir, spec.model), 'utf8')));
const C = JSON.parse(fs.readFileSync(R + '/minecraft/kubejs/assets/faetouched/animations/entity/leshy.animation.json', 'utf8')).animations;
const names = bones.map((b) => b.name), { read, place } = P.poser(bones, names, mx.channelAt);
const ang = (a, b) => { let t = 0; for (let i = 0; i < 3; i++) for (let j = 0; j < 3; j++) t += a[i][j] * b[i][j]; return Math.acos(Math.max(-1, Math.min(1, (t - 1) / 2))) * 180 / Math.PI; };
const turn = (c, p) => { const [rx, ry, rz] = (c.rotation || [0, 0, 0]).map((r) => r * Math.PI / 180), o = c.origin || [0, 0, 0]; let [x, y, z] = p.map((v, i) => v - o[i]); [y, z] = [y * Math.cos(rx) - z * Math.sin(rx), y * Math.sin(rx) + z * Math.cos(rx)]; [x, z] = [x * Math.cos(ry) + z * Math.sin(ry), -x * Math.sin(ry) + z * Math.cos(ry)]; [x, y] = [x * Math.cos(rz) - y * Math.sin(rz), x * Math.sin(rz) + y * Math.cos(rz)]; return [x + o[0], y + o[1], z + o[2]]; };
const corners = bones.filter((b) => !/antler|loincloth/.test(b.name)).flatMap((b) => b.cubes.filter((c) => !/antler/.test(c.name)).flatMap((c) => [0, 1, 2, 3, 4, 5, 6, 7].map((k) => ({ bone: b.name, cube: c.name, p: turn(c, [c[k & 1 ? 'from' : 'to'][0], c[k & 2 ? 'from' : 'to'][1], c[k & 4 ? 'from' : 'to'][2]]) }))));
const LIMIT = { step: 30, off: 2, slide: 1.5, deep: 3.5 };
let bad = 0;
for (const n of [2, 3]) {
  const way = JSON.parse(fs.readFileSync(`${dir}/leshy_v2_climb_${n}.path.json`, 'utf8')), [first, last] = way.clips[`climb.${n}`], clip = C[`animation.leshy.climb_${n}`], marks = way.marks[`climb.${n}`];
  const top = way.ledge.top * 0.16, face = way.ledge.face * 0.16;
  // a point of the model in the world, in pixels: up, and ahead of where the creature began
  const world = (q, f) => { const p = place(q, read(clip, (f - first) / 30)), r = way.path[f]; return [p[0], p[1] + r[1] * 0.16, -p[2] + r[2] * 0.16]; };
  const fast = [0], deep = [0];
  let prev = null;
  for (let f = first; f <= last; f++) {
    const pose = read(clip, (f - first) / 30);
    if (prev) for (const b of names) { const d = ang(O.toMatrix(prev[b][0]), O.toMatrix(pose[b][0])); if (d > fast[0]) fast.splice(0, 3, d, b, f); }
    prev = pose;
    for (const q of corners) { const [, y, z] = world(q, f), d = Math.min(z - face, top - y); if (d > deep[0]) deep.splice(0, 3, d, q.cube, f); }
  }
  // what stands on the ledge: [name, its points, from which frame, to which]
  const carried = (pts, from, to) => {
    let off = 0, slide = 0; const mids = [];
    for (let f = from; f <= to; f++) {
      const ps = pts.map((q) => world(q, f));
      off = Math.max(off, ...ps.map((p) => Math.abs(p[1] - top)));
      mids.push([0, 2].map((k) => ps.reduce((s, p) => s + p[k], 0) / ps.length));
    }
    for (const a of mids) for (const b of mids) slide = Math.max(slide, Math.hypot(a[0] - b[0], a[1] - b[1]));
    return [off, slide];
  };
  const stands = [
    ...Object.entries(spec.palms).map(([b, p]) => [b, P.palmPoints(b, p, bones), first + marks.hands, first + marks.lift]),
    ['left_foot', P.solePoints('left_foot', bones).filter((q) => q.bone === 'left_foot'), first + marks.foot, last],
    ['right_foot', P.solePoints('right_foot', bones).filter((q) => q.bone === 'right_foot'), first + marks.other, last],
  ].map(([name, pts, from, to]) => [name, from, to, ...carried(pts, from, to)]);
  const fails = [fast[0] > LIMIT.step, deep[0] > LIMIT.deep, ...stands.map((s) => s[3] > LIMIT.off || s[4] > LIMIT.slide)].filter(Boolean).length;
  bad += fails;
  console.log(`climb ${n}: ${((last - first) / 1.5).toFixed(1)} ticks | fastest ${fast[0].toFixed(1)} ${fast[1]} @${fast[2]} | deepest in the ledge ${deep[0].toFixed(1)} px ${deep[1] || ''} @${deep[2] || ''}`);
  for (const s of stands) console.log(`   ${s[0].padEnd(10)} frames ${s[1]} to ${s[2]}: ${s[3].toFixed(1)} px off the top, slides ${s[4].toFixed(1)} px`);
  console.log(`   ${fails ? fails + ' over the limit' : 'within every limit'}`);
}
process.exitCode = bad ? 1 : 0;
