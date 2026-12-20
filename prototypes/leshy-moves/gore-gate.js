'use strict';
// Gate 1 for the gore's finished clips (B-224): node prototypes/leshy-moves/gore-gate.js
// For each of the eight: its fastest joint in a frame (limit 30 degrees, as tools/cascadeur-leshy-audit.py; the sprint has 24), how far its
// first and last poses are off the stride, and the lowest the head comes, in blocks. Then, by the clip's ticks, how far ahead the
// antlers reach and, where that is past 2.2 blocks, how low, how high and how far to the side: what a hit must cover.
// Exit 1 when a joint is too fast, a clip does not end in the stride, or the head is in the ground.
const R = require('path').join(__dirname, '..', '..'), fs = require('fs');
let bad = 0;
const mx = require(R + '/tools/mob-export.js'), P = require(R + '/tools/mob-paces.js'), O = require(R + '/tools/mob-overlay.js');
const bones = mx.readBones(JSON.parse(fs.readFileSync(R + '/art/blockbench/mobs/leshy_v2.bbmodel', 'utf8'))), C = JSON.parse(fs.readFileSync(R + '/minecraft/kubejs/assets/faetouched/animations/entity/leshy.animation.json', 'utf8')).animations;
const names = bones.map((b) => b.name), { read, place } = P.poser(bones, names, mx.channelAt), S = C['animation.leshy.sprint'], D = Math.PI / 180;
const ang = (a, b) => { let t = 0; for (let i = 0; i < 3; i++) for (let j = 0; j < 3; j++) t += a[i][j] * b[i][j]; return Math.acos(Math.max(-1, Math.min(1, (t - 1) / 2))) / D; };
const turn = (c, p) => { const [rx, ry, rz] = (c.rotation || [0, 0, 0]).map((r) => r * D), o = c.origin; let [x, y, z] = p.map((v, i) => v - o[i]); [y, z] = [y * Math.cos(rx) - z * Math.sin(rx), y * Math.sin(rx) + z * Math.cos(rx)]; [x, z] = [x * Math.cos(ry) + z * Math.sin(ry), -x * Math.sin(ry) + z * Math.cos(ry)]; [x, y] = [x * Math.cos(rz) - y * Math.sin(rz), x * Math.sin(rz) + y * Math.cos(rz)]; return [x + o[0], y + o[1], z + o[2]]; };
const cor = bones.flatMap((b) => b.cubes.flatMap((c) => [0, 1, 2, 3, 4, 5, 6, 7].map((k) => ({ bone: b.name, cube: c.name, p: turn(c, [c[k & 1 ? 'from' : 'to'][0], c[k & 2 ? 'from' : 'to'][1], c[k & 4 ? 'from' : 'to'][2]]) }))));
const antler = (q) => /antler/i.test(q.bone + q.cube), headq = cor.filter((q) => /head|antler|neck/i.test(q.bone));
const reach = {};
for (let k = 0; k < 8; k++) {
  const c = C['animation.leshy.gore' + (k ? '.' + k : '')], n = Math.round(c.animation_length * 30); let fast = [0], low = [99], prev = null;
  for (let f = 0; f <= n; f++) {
    const p = read(c, f / 30); if (prev) for (const b of names) { const d = ang(O.toMatrix(prev[b][0]), O.toMatrix(p[b][0])); if (d > fast[0]) fast = [d, b, f]; } prev = p;
    let a = 0, hi = 0, lo = 99, side = 0; for (const q of headq) { const [x, y, z] = place(q, p); if (y < low[0]) low = [y, q.cube, f]; if (antler(q)) { a = Math.max(a, -z / 16); } if (antler(q) && -z / 16 > 2.2) { hi = Math.max(hi, y / 16); lo = Math.min(lo, y / 16); side = Math.max(side, Math.abs(x) / 16); } }
    if (f % 3 === 0) { const t = f / 1.5; (reach[t] ||= []).push([a, lo, hi, side]); }
  }
  const end = read(S, (((k * 3 + n) % 24) / 30)), last = read(c, c.animation_length), seam = names.map((b) => [ang(O.toMatrix(last[b][0]), O.toMatrix(end[b][0])), b]).sort((x, y) => y[0] - x[0]);
  const st = read(S, k * 3 / 30), first = read(c, 0), open = names.map((b) => [ang(O.toMatrix(first[b][0]), O.toMatrix(st[b][0])), b]).sort((x, y) => y[0] - x[0]);
  if (fast[0] > 30 || seam[0][0] > 1 || low[0] < 0) bad++;
  console.log('gore.' + k, 'fastest', fast[0].toFixed(1), fast[1], '@' + fast[2], '| ends off the stride by', seam.slice(0, 3).map((s) => s[1] + ' ' + s[0].toFixed(1)).join(', '), '| opens off it by', open[0][1], open[0][0].toFixed(1), '| head lowest', (low[0] / 16).toFixed(2), low[1], '| bones', Object.keys(c.bones).length);
}
console.log('tick: antlers ahead (least of the eight, most), low, high, side');
for (const [t, r] of Object.entries(reach)) if (t <= 12) console.log(t.padStart(3), Math.min(...r.map((v) => v[0])).toFixed(1), Math.max(...r.map((v) => v[0])).toFixed(1), '|', Math.min(...r.map((v) => v[1])).toFixed(1), Math.max(...r.map((v) => v[2])).toFixed(1), Math.max(...r.map((v) => v[3])).toFixed(1));
process.exitCode = bad ? 1 : 0;
