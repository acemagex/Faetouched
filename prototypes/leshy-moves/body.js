'use strict';
// Measures the Leshy's body for prototypes/leshy-moves/states.md, "The body": node prototypes/leshy-moves/body.js
// The room each clip fills about the creature's middle, in blocks, from every corner of every box at 41 moments of the clip
// (antlers apart), the lowest and highest its claws get, and the turns its turning speed allows.
const fs = require('fs');
const path = require('path');
const ROOT = path.join(__dirname, '..', '..'), mobx = require(path.join(ROOT, 'tools/mob-export.js')), paces = require(path.join(ROOT, 'tools/mob-paces.js'));
const K = path.join(ROOT, 'minecraft/kubejs/assets/faetouched'), DEG = Math.PI / 180;
const bones = mobx.readBones(JSON.parse(fs.readFileSync(path.join(ROOT, 'art/blockbench/mobs/leshy_v2.bbmodel'), 'utf8')));
const clips = JSON.parse(fs.readFileSync(path.join(K, 'animations/entity/leshy.animation.json'), 'utf8')).animations, gait = JSON.parse(fs.readFileSync(path.join(K, 'gait/leshy.json'), 'utf8'));
const { read, place } = paces.poser(bones, bones.map((b) => b.name), mobx.channelAt);

// a box's corners, turned about its own origin as Blockbench draws it
const turned = (c, p) => {
  const [rx, ry, rz] = (c.rotation || [0, 0, 0]).map((r) => r * DEG), o = c.origin || [0, 0, 0];
  let [x, y, z] = p.map((v, i) => v - o[i]);
  [y, z] = [y * Math.cos(rx) - z * Math.sin(rx), y * Math.sin(rx) + z * Math.cos(rx)];
  [x, z] = [x * Math.cos(ry) + z * Math.sin(ry), -x * Math.sin(ry) + z * Math.cos(ry)];
  [x, y] = [x * Math.cos(rz) - y * Math.sin(rz), x * Math.sin(rz) + y * Math.cos(rz)];
  return [x + o[0], y + o[1], z + o[2]];
};
const corners = bones.flatMap((b) => b.cubes.flatMap((c) => [c.from[0], c.to[0]].flatMap((x) => [c.from[1], c.to[1]].flatMap((y) => [c.from[2], c.to[2]].map((z) => ({ bone: b.name, cube: c.name, p: turned(c, [x, y, z]) }))))));
const antler = (q) => /antler/i.test(q.bone) || /antler|tine|beam/i.test(q.cube), claw = (q) => /claw|thumb|hand/i.test(q.bone);
if (!corners.some(antler) || !corners.some(claw)) throw new Error('no antlers or claws found by name');

const out = {};
for (const n of ['idle', 'walk', 'jog', 'sprint', 'jump', 'jump_stand', 'land', 'land_feet']) {
  const clip = clips[`animation.leshy.${n}`], r = { ahead: 0, behind: 0, side: 0, top: 0, antlers: 0, clawLow: 99, clawHigh: 0 };
  for (let i = 0; i <= 40; i++) {
    const pose = read(clip, (i / 40) * clip.animation_length);
    for (const q of corners) {
      const [x, y, z] = place(q, pose).map((v) => v / 16);
      if (antler(q)) { r.antlers = Math.max(r.antlers, y); continue; }
      r.ahead = Math.max(r.ahead, -z); r.behind = Math.max(r.behind, z); r.side = Math.max(r.side, Math.abs(x)); r.top = Math.max(r.top, y);
      if (claw(q)) { r.clawLow = Math.min(r.clawLow, y); r.clawHigh = Math.max(r.clawHigh, y); }
    }
  }
  out[n] = Object.fromEntries(Object.entries(r).map(([k, v]) => [k, Number(v.toFixed(1))]));
}
console.table(out);
const at = (n) => bones.find((b) => b.name === n).origin, len = (a, b) => Math.hypot(...at(a).map((v, i) => v - at(b)[i])) / 16;
const rest = read(clips['animation.leshy.idle'], 0), tips = corners.filter((q) => /^left_(claw|thumb)/.test(q.bone)).map((q) => place(q, rest)), wrist = place({ bone: 'left_hand', p: at('left_hand') }, rest);
const hand = Math.max(...tips.map((p) => Math.hypot(...p.map((v, i) => v - wrist[i])))) / 16, arm = len('left_arm', 'left_forearm') + len('left_forearm', 'left_hand');
console.log(`shoulder ${(at('left_arm')[1] / 16).toFixed(2)} up; shoulder to wrist ${arm.toFixed(2)}, wrist to claw tip ${hand.toFixed(2)}; hip to sole ${(at('left_leg')[1] / 16).toFixed(2)}`);
const script = fs.readFileSync(path.join(ROOT, 'minecraft/kubejs/startup_scripts/faetouched_leshy.js'), 'utf8'), turn = Number(/^var LESHY_TURN = (\d+)/m.exec(script)[1]);
for (const p of ['walk', 'jog', 'sprint']) console.log(`${p}: ${gait.paces[p].blocksPerTick} blocks a tick; at ${turn} degrees a tick a circle of ${(gait.paces[p].blocksPerTick / (turn * DEG)).toFixed(1)} blocks' radius`);
// what a leap needs of the ground, from the startup script's own functions
const own = {}, any = new Proxy({}, { get: () => () => any });
require('vm').compileFunction(script, ['JsonIO', 'StartupEvents', 'Platform', 'Java', 'global'])({ read: () => gait }, any, any, any, own);
console.log(`level ground before a leap: ${own.leshyPlan.runUp('run').toFixed(2)} out of the sprint, ${own.leshyPlan.runUp('stand').toFixed(2)} from standing; after it: ${own.leshyPlan.after('hands').toFixed(2)} on its hands, ${own.leshyPlan.after('feet').toFixed(2)} on its feet`);
