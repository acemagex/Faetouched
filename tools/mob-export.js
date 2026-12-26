#!/usr/bin/env node
'use strict';
// Writes a creature's game files from its Blockbench project, without Blockbench (B-213).
//
//   node tools/mob-export.js <mob>            write the files, print the gait
//   node tools/mob-export.js <mob> --check    write nothing; exit 1 if a file on disk differs
//   node tools/mob-export.js <mob> --force    also overwrite files this tool did not write
//   node tools/mob-export.js <mob> --dry-run  build and check everything in memory, print the gait, write nothing
//
// <mob> names art/blockbench/mobs/<mob>.mob.json:
//   id      the entity's ID; the files land under minecraft/kubejs/assets/<namespace>/
//   model   the .bbmodel beside it
//   feet    the bones whose lowest corners are the soles
//   glow    true: blend <texture>_glowmask.png into <texture>_glow.png (see glowTexture)
//   clips   each animation and its sources, best first. The first whose file exists is used, so an
//           export from Cascadeur replaces a stand-in by being there:
//             { "gltf": "x.glb", "startFrame", "endFrame", "stripRootZ", "sceneFps" }   tools/gltf-to-geckolib.js
//             { "json": "x.animation.json" }                                a GeckoLib file
//             { "gltf": "x.glb", "path": "x.path.json", "clip": "jump" }    a move played once (B-224): the path file, written
//                                                           beside the scene, has the creature's own way through it and the
//                                                           clip's frames. The way is taken out of the clip and goes to the server
//             { "bbmodel": true }                                           the project's own clip
//           "gait": true      its speed over the ground is measured from the planted foot (see measureGait)
//           "gait": "travel"  for a bound, with every foot off the ground at times: the speed is how far the scene
//                             travelled, checked on the feet and "palms" while they lie flat (tools/mob-paces.js)
//           "pace": "walk"    for a creature with several paces: its name among them; the one that stands is "idle"
//           "starts": 8       write the loop this many times, each starting at another point of the stride, as
//                             <clip>, <clip>.1, <clip>.2 ..., so a change of pace can land in step
//           "over": { ... }   with "move": a move made over a running loop, so as not to break its stride (tools/mob-overlay.js):
//                             "loop" the clip, "trunk", "neck" and "arms" the bones it moves, "ride" how far the hands go with the
//                             shoulders by the eighth of the stride. One clip for each "starts" of the loop: <clip>, <clip>.1 ..., each begun
//                             at that point of the stride and ending in it
//           "move": "jump"    a clip played once and held; its numbers go under "moves" in the gait file (see measureMove)
//   palms   for "travel": each hand bone's side that goes on the ground, { "left_hand": { "cube": "left_palm", "side": "+x" } }
//
// Written: geo/entity/<mob>.geo.json, animations/entity/<mob>.animation.json,
// textures/entity/<mob>_glow.png and gait/<mob>.json (the numbers the entity's script reads): the first clip with
// "gait": true at the top and, with paces, each pace's numbers under "paces" and the best way from each to each under "changes".
// tools/mob-export.lock.json keeps the hash of each, so a file changed by hand is not overwritten.
//
// The geometry follows Blockbench 5.2.4's own Bedrock compile (compileCube, compileGroup in its app.asar)
// and the animations GeckoLib 4.9.4's readers; tools/test-mob-export.js compares the Leshy's walk with
// the file Blockbench's GeckoLib plugin compiled from the same project.

const fs = require('fs');
const path = require('path');
const crypto = require('crypto');
const { readPng, writePng } = require('./png-rgba.js');
const { convertGltfToGeckolib, simplifyTrack } = require('./gltf-to-geckolib.js');
const paceTools = require('./mob-paces.js');
const overlay = require('./mob-overlay.js');

const ROOT = path.resolve(__dirname, '..');
const MOBS = path.join(ROOT, 'art', 'blockbench', 'mobs');
const LOCK = path.join(__dirname, 'mob-export.lock.json');
const DEG = Math.PI / 180;

// ---- Geometry -------------------------------------------------------------------------------

// Every group of the project in outliner order, with its parent and its own cubes.
function readBones(bb) {
  const groups = new Map((bb.groups || []).map((g) => [g.uuid, g]));
  const elements = new Map((bb.elements || []).map((e) => [e.uuid, e]));
  const bones = [];
  const walk = (nodes, parent) => {
    for (const node of nodes) {
      if (typeof node === 'string') {
        const el = elements.get(node);
        if (!el || el.export === false) continue;
        if (!parent) throw new Error(`cube "${el.name}" is in no group: give every part a named bone`);
        if (el.type !== 'cube') throw new Error(`"${el.name}" is a ${el.type}: only cubes are exported`);
        parent.cubes.push(el);
        continue;
      }
      const g = groups.get(node.uuid) || node;
      if (g.export === false) continue;
      if (bones.some((b) => b.name === g.name)) throw new Error(`two bones are named "${g.name}"`);
      const bone = { name: g.name, parent: parent ? parent.name : null, origin: g.origin || [0, 0, 0], rotation: g.rotation || [0, 0, 0], mirror: !!g.mirror_uv, cubes: [] };
      bones.push(bone);
      walk(node.children || [], bone);
    }
  };
  walk(bb.outliner, null);
  return bones;
}

const clean = (v) => { const r = Math.round(v * 1e4) / 1e4; return Object.is(r, -0) ? 0 : r; };
const any = (v) => v && v.some((n) => n !== 0);

function compileGeo(bb, name) {
  const bones = readBones(bb).map((b) => {
    const out = { name: b.name };
    if (b.parent) out.parent = b.parent;
    out.pivot = [-b.origin[0], b.origin[1], b.origin[2]].map(clean);
    if (any(b.rotation)) out.rotation = [-b.rotation[0], -b.rotation[1], b.rotation[2]].map(clean);
    if (b.mirror) out.mirror = true;
    if (b.cubes.length) out.cubes = b.cubes.map((c) => compileCube(c, b));
    return out;
  });
  const box = bb.visible_box || [1, 1, 0];
  return {
    format_version: '1.12.0',
    'minecraft:geometry': [{
      description: {
        identifier: `geometry.${bb.model_identifier || name}`,
        texture_width: bb.resolution.width, texture_height: bb.resolution.height,
        visible_bounds_width: box[0], visible_bounds_height: box[1], visible_bounds_offset: [0, box[2], 0],
      },
      bones,
    }],
  };
}

function compileCube(c, bone) {
  if (!c.box_uv) throw new Error(`cube "${c.name}" has per-face UVs: this tool writes box UVs only`);
  const size = [0, 1, 2].map((i) => c.to[i] - c.from[i]);
  // GeckoLib floors a box UV's size, so a part-pixel cube would show a shifted texture.
  if (size.some((n) => Math.abs(n - Math.round(n)) > 1e-6)) throw new Error(`cube "${c.name}" is ${size.join(' x ')}: box UVs need whole pixels`);
  const out = { origin: [-(c.from[0] + size[0]), c.from[1], c.from[2]].map(clean), size: size.map(clean) };
  if (c.inflate) out.inflate = c.inflate;
  if (any(c.rotation)) {
    out.pivot = [-c.origin[0], c.origin[1], c.origin[2]].map(clean);
    out.rotation = [-c.rotation[0], -c.rotation[1], c.rotation[2]].map(clean);
  }
  out.uv = (c.uv_offset || [0, 0]).slice();
  if (!!c.mirror_uv !== bone.mirror) out.mirror = !!c.mirror_uv;
  return out;
}

// ---- Animations -----------------------------------------------------------------------------

const timeKey = (t) => { const s = String(Math.round(t * 1e4) / 1e4); return s.includes('.') ? s : `${s}.0`; };

// A project's own clip as GeckoLib reads it. Blockbench 5 keeps X and Y of a rotation, and X of a
// position, with the opposite sign to the file.
function compileClip(anim) {
  const bones = {};
  for (const a of Object.values(anim.animators || {})) {
    if (a.type !== 'bone' || !a.keyframes) continue;
    const channels = {};
    for (const k of a.keyframes.slice().sort((x, y) => x.time - y.time)) {
      const at = `${anim.name}, ${a.name}, ${k.channel} at ${k.time}`;
      if (k.interpolation !== 'linear') throw new Error(`${at}: ${k.interpolation} interpolation; use linear keyframes with a GeckoLib easing`);
      if (k.data_points.length !== 1) throw new Error(`${at}: a keyframe with two values`);
      const p = k.data_points[0];
      const v = [p.x, p.y, p.z].map((s) => {
        if (String(s).trim() === '' || !Number.isFinite(Number(s))) throw new Error(`${at}: "${s}" is not a number`);
        return Number(s);
      });
      if (k.channel === 'rotation') { v[0] = -v[0]; v[1] = -v[1]; }
      if (k.channel === 'position') v[0] = -v[0];
      const frame = { vector: v.map(clean) };
      if (k.easing && k.easing !== 'linear') frame.easing = k.easing;
      if (k.easingArgs && k.easingArgs.length) frame.easingArgs = k.easingArgs;
      (channels[k.channel] ||= {})[timeKey(k.time)] = frame;
    }
    bones[a.name] = {};
    for (const ch of ['rotation', 'position', 'scale']) if (channels[ch]) bones[a.name][ch] = channels[ch];
  }
  const out = {};
  if (anim.loop === 'loop') out.loop = true;
  else if (anim.loop === 'hold') out.loop = 'hold_on_last_frame';
  out.animation_length = anim.length;
  out.bones = bones;
  return out;
}

// Tighter than the converter's own defaults: each joint's error adds to the next, and a foot that misses
// the ground by half a pixel shows.
const CURVE_TOLERANCE = { toleranceDeg: 0.05, tolerancePx: 0.02 };

function pickClip(name, spec, bb, dir, modelPath) {
  for (const src of spec.from) {
    const file = src.gltf || src.json;
    if (file && !fs.existsSync(path.join(dir, file))) continue;
    if (src.path) {
      const way = JSON.parse(fs.readFileSync(path.join(dir, src.path), 'utf8')), frames = way.clips[src.clip];
      if (!frames) throw new Error(`${src.path} has no clip "${src.clip}"`);
      if (way.path.some((p) => p[0] !== 0)) throw new Error(`${src.path} goes sideways: the server is only told how far ahead a move goes`);
      const r = convertGltfToGeckolib(path.join(dir, file), {
        bbmodel: modelPath, name, startFrame: frames[0], endFrame: frames[1], rootPath: way.path, sceneFps: way.fps ?? 30, loop: 'hold_on_last_frame', ...CURVE_TOLERANCE,
      });
      return { source: file, clip: r.json.animations[name], way: { ...way, frames } };
    }
    if (src.gltf) {
      const r = convertGltfToGeckolib(path.join(dir, file), {
        bbmodel: modelPath, name, startFrame: src.startFrame ?? null, endFrame: src.endFrame ?? null,
        stripRootZ: !!src.stripRootZ, sceneFps: src.sceneFps ?? 30, loop: true, ...CURVE_TOLERANCE,
      });
      return { source: file, clip: r.json.animations[name], travelPx: r.travelPx };
    }
    if (src.json) {
      const clip = JSON.parse(fs.readFileSync(path.join(dir, file), 'utf8')).animations[name];
      if (!clip) throw new Error(`${file} holds no ${name}`);
      return { source: file, clip };
    }
    const anim = (bb.animations || []).find((a) => a.name === name);
    if (anim) return { source: path.basename(modelPath), clip: compileClip(anim) };
  }
  throw new Error(`no source of ${name} exists`);
}

// ---- Playing a clip as GeckoLib does ----------------------------------------------------------

const pow = (n) => (t) => t ** n;
const CURVES = {
  sine: (t) => 1 - Math.cos((t * Math.PI) / 2), quad: pow(2), cubic: pow(3), quart: pow(4), quint: pow(5),
  expo: (t) => 2 ** (10 * (t - 1)), circ: (t) => 1 - Math.sqrt(1 - t * t),
};
function ease(name, t) {
  if (!name || name === 'linear') return t;
  const m = /^ease(InOut|In|Out)(Sine|Quad|Cubic|Quart|Quint|Expo|Circ)$/.exec(name);
  if (!m) throw new Error(`easing "${name}" is not one this tool can play`);
  const f = CURVES[m[2].toLowerCase()];
  if (m[1] === 'In') return f(t);
  if (m[1] === 'Out') return 1 - f(1 - t);
  return t < 0.5 ? f(t * 2) / 2 : 1 - f((1 - t) * 2) / 2;
}

function channelAt(channel, t, rest) {
  if (!channel) return rest;
  const keys = Object.keys(channel).map((k) => [Number(k), channel[k]]).sort((a, b) => a[0] - b[0]);
  if (t <= keys[0][0]) return keys[0][1].vector;
  for (let i = 1; i < keys.length; i++) {
    if (t > keys[i][0]) continue;
    const [t0, a] = keys[i - 1], [t1, b] = keys[i];
    const u = ease(b.easing, (t - t0) / (t1 - t0)); // the easing of the key a segment ends on
    return a.vector.map((v, k) => v + (b.vector[k] - v) * u);
  }
  return keys[keys.length - 1][1].vector;
}

// A point of `bone` at rest (model pixels, Blockbench's axes: front -Z, the creature's left -X), moved by the
// clip: for each bone up the chain scale, then X, Y, Z about its pivot, then its shift (RenderUtil.prepMatrixForBone).
function movePoint(point, boneName, byName, clip, t) {
  let p = point.slice();
  for (let b = byName.get(boneName); b; b = b.parent ? byName.get(b.parent) : null) {
    const c = clip.bones[b.name] || {};
    const r = channelAt(c.rotation, t, [0, 0, 0]), m = channelAt(c.position, t, [0, 0, 0]), s = channelAt(c.scale, t, [1, 1, 1]);
    const rx = (b.rotation[0] - r[0]) * DEG, ry = (b.rotation[1] - r[1]) * DEG, rz = (b.rotation[2] + r[2]) * DEG;
    let [x, y, z] = p.map((v, i) => (v - b.origin[i]) * s[i]);
    [y, z] = [y * Math.cos(rx) - z * Math.sin(rx), y * Math.sin(rx) + z * Math.cos(rx)];
    [x, z] = [x * Math.cos(ry) + z * Math.sin(ry), -x * Math.sin(ry) + z * Math.cos(ry)];
    [x, y] = [x * Math.cos(rz) - y * Math.sin(rz), x * Math.sin(rz) + y * Math.cos(rz)];
    p = [x + b.origin[0] - m[0], y + b.origin[1] + m[1], z + b.origin[2] + m[2]];
  }
  return p;
}

// A move over a running loop: its clips, one for each start of the stride. Only the trunk, the neck and the arms differ from the loop.
function buildOver(name, spec, loopClip, bones, dir, modelPath) {
  const o = spec.over, src = spec.from[0], way = JSON.parse(fs.readFileSync(path.join(dir, src.path), 'utf8')), fps = way.fps ?? 30;
  const whole = convertGltfToGeckolib(path.join(dir, src.gltf), { bbmodel: modelPath, name, startFrame: 0, endFrame: way.path.length - 1, rootPath: way.path, sceneFps: fps, ...CURVE_TOLERANCE }).json.animations[name];
  if (Math.abs(way.stride / fps - loopClip.animation_length) > 1e-3) throw new Error(`${name}: the scene's stride is ${way.stride} frames, the loop ${loopClip.animation_length} s`);
  for (const [n, [a, b]] of Object.entries(way.clips)) if (a < way.plain + way.stride && b + way.stride / 8 > way.plain) throw new Error(`${src.path}: its plain stride, frames ${way.plain} to ${way.plain + way.stride}, runs into the clip "${n}", ${a} to ${b}`);
  const { read } = paceTools.poser(bones, bones.map((b) => b.name), channelAt), clips = {}, report = {};
  const once = o.loops && overlay.layLoop(bones, o, (i) => read(loopClip, i / fps), (f) => read(whole, f / fps), { loop: way.stride, plain: way.plain, from: way.clips[src.clip][0] });
  const perTick = fps / 20, notice = (o.notice ?? 0) * perTick, later = (notice * o.starts) / way.stride, until = way.marks && Object.values(way.marks)[0];
  if (notice && (!Number.isInteger(later) || !until)) throw new Error(`${name}: a notice is whole ${20 * way.stride / fps / o.starts}ths of ticks, before the scene's first mark`);
  for (let k = 0; k < o.starts; k++) {
    // with a notice, the scene's stride that is in step with the loop once the notice is over
    const own = (k + later) % o.starts, tail = k === 0 ? '' : `.${k}`, taken = src.clip + (own === 0 ? '' : `.${own}`), from = (k * way.stride) / o.starts, frames = o.loops ? [from, from + way.stride] : way.clips[taken];
    if (!frames) throw new Error(`${src.path} has no clip "${taken}"`);
    if (frames[0] % way.stride !== (own * way.stride) / o.starts) throw new Error(`${src.path}: "${taken}" does not start at ${own}/${o.starts} of the stride`);
    const { poses, report: r } = once ? { poses: Array.from({ length: way.stride + 1 }, (_, i) => once.poses[(from + i) % way.stride]), report: once.report } : overlay.layClip(bones, o, (i) => read(loopClip, i / fps), (f) => read(whole, f / fps), { loop: way.stride, plain: way.plain, from: frames[0], to: frames[1], phase: from, notice, until });
    const out = {};
    // the loop's bones, each named whole, and those taken from the scene
    for (const [bone, channels] of Object.entries({ ...Object.fromEntries((o.taken || []).map((b) => [b, { rotation: {} }])), ...loopClip.bones })) {
      out[bone] = {};
      for (const [at, ch, tol, places] of [[0, 'rotation', CURVE_TOLERANCE.toleranceDeg, 100], [1, 'position', CURVE_TOLERANCE.tolerancePx, 1000]]) {
        if (!channels[ch]) continue;
        out[bone][ch] = Object.fromEntries(simplifyTrack(poses.map((p, i) => ({ time: i / fps, value: p[bone][at] })), tol).map((q) => [timeKey(q.time), { vector: q.value.map((v) => clean(Math.round(v * places) / places)) }]));
      }
    }
    clips[name + tail] = { loop: o.loops ? true : 'hold_on_last_frame', animation_length: clean((frames[1] - frames[0] + notice) / fps), bones: out };
    report[name + tail] = r;
  }
  return { source: src.gltf, clips, report, marks: Object.fromEntries(Object.entries(way.marks).map(([m, f]) => [m, clean((f + notice) / perTick)])), ticks: clean((way.clips[src.clip][1] - way.clips[src.clip][0] + notice) / perTick) };
}

// How fast the ground goes by under the planted foot, toes included. At each moment the foot that reaches lowest carries the
// creature, and its lowest corner should stand still on the ground, so in the model it moves back (+Z) at the
// walking speed. The speed is the mean over the clip; `slidePx` is how far a planted sole drifts in one
// step when the creature moves at that speed, `floorPx` the lowest and highest the carrying sole gets.
const GAIT_STEPS = 480;
function measureGait(bones, feet, clip) {
  const byName = new Map(bones.map((b) => [b.name, b]));
  const soles = feet.map((f) => {
    if (!byName.has(f)) throw new Error(`foot bone "${f}" is not in the model`);
    return { foot: f, pts: paceTools.solePoints(f, bones) };
  });
  const T = clip.animation_length, dt = T / GAIT_STEPS;
  const at = (i) => soles.map((s) => s.pts.map((q) => movePoint(q.p, q.bone, byName, clip, i * dt)));
  const frames = [];
  for (let i = 0; i <= GAIT_STEPS; i++) frames.push(at(i));
  const steps = [];
  for (let i = 0; i < GAIT_STEPS; i++) {
    let best = null;
    frames[i].forEach((pts, f) => pts.forEach((p, k) => { if (!best || p[1] < best.y) best = { y: p[1], f, k }; }));
    const a = frames[i][best.f][best.k], b = frames[i + 1][best.f][best.k];
    steps.push({ foot: best.f, y: best.y, vx: (b[0] - a[0]) / dt, vz: (b[2] - a[2]) / dt });
  }
  const speed = steps.reduce((s, x) => s + x.vz, 0) / steps.length; // px a second
  let slide = 0, run = [0, 0, 0, 0], foot = -1, x = 0, z = 0;
  for (const s of steps.concat(steps)) { // twice round, so a step across the loop's seam counts whole
    if (s.foot !== foot) { foot = s.foot; x = 0; z = 0; run = [0, 0, 0, 0]; }
    x += s.vx * dt; z += (s.vz - speed) * dt;
    run = [Math.min(run[0], x), Math.max(run[1], x), Math.min(run[2], z), Math.max(run[3], z)];
    slide = Math.max(slide, Math.hypot(run[1] - run[0], run[3] - run[2]));
  }
  const ys = steps.map((s) => s.y);
  const blocksPerTick = speed / 16 / 20;
  return {
    seconds: T,
    strideBlocks: clean((speed * T) / 16),
    blocksPerTick: Math.round(blocksPerTick * 1e6) / 1e6,
    movementSpeed: blocksPerTick > 0 ? Math.round(movementSpeedFor(blocksPerTick) * 1e6) / 1e6 : 0,
    slidePx: Math.round(slide * 100) / 100,
    floorPx: [Math.min(...ys), Math.max(...ys)].map((n) => Math.round(n * 100) / 100),
  };
}

// A move played once. ticks: its length; off and down: the tick it leaves the ground and the tick it lands, null when that is not
// in it; way: how far ahead the creature is at each tick, in blocks, while it is on the ground; lowPx: how far any box comes under
// the ground while it stands on it; slidePx: the farthest a sole or palm lying flat moves over the ground. A move has its body
// in place about the creature, so the creature must be moved by exactly this way, or its feet slide.
// A corner of a box that rests turned: about the box's own origin, X then Y then Z, as Blockbench draws it.
function turnedCorner(c, p) {
  if (!any(c.rotation)) return p;
  const [rx, ry, rz] = c.rotation.map((r) => r * DEG);
  let [x, y, z] = p.map((v, i) => v - c.origin[i]);
  [y, z] = [y * Math.cos(rx) - z * Math.sin(rx), y * Math.sin(rx) + z * Math.cos(rx)];
  [x, z] = [x * Math.cos(ry) + z * Math.sin(ry), -x * Math.sin(ry) + z * Math.cos(ry)];
  [x, y] = [x * Math.cos(rz) - y * Math.sin(rz), x * Math.sin(rz) + y * Math.cos(rz)];
  return [x + c.origin[0], y + c.origin[1], z + c.origin[2]];
}
// Where a hand has whoever it holds, tick by tick: the middle of their body from the creature's own place, in blocks, as [to its right, up,
// ahead]. hold: { bone, at }: that middle from the bone's pivot, in pixels, as the bone hangs.
function measureHold(clip, hold, bones) {
  const { read } = paceTools.poser(bones, bones.map((b) => b.name), channelAt), n = Math.ceil(clip.animation_length * 20 - 1e-6);
  return Array.from({ length: n + 1 }, (_, t) => {
    const s = overlay.stand(bones, read(clip, Math.min(clip.animation_length, t / 20)))[hold.bone];
    const p = s.at.map((v, i) => v + s.turn[i][0] * hold.at[0] + s.turn[i][1] * hold.at[1] + s.turn[i][2] * hold.at[2]);
    return [p[0] / 16, p[1] / 16, -p[2] / 16].map((v) => Math.round(v * 1000) / 1000);
  });
}
const MOVE_LIMITS = { low: -2, slide: 1.5 };
function measureMove(name, clip, way, bones, faces) {
  const byName = new Map(bones.map((b) => [b.name, b])), fps = way.fps ?? 30, [first, last] = way.frames, faults = [];
  const perTick = fps / 20, ticks = (last - first) / perTick, SCALE = 100;
  const at = (f) => { const i = Math.min(Math.floor(f), way.path.length - 1), j = Math.min(i + 1, way.path.length - 1); return way.path[i].map((v, k) => v + (way.path[j][k] - v) * (f - i)); };
  const tickOf = (f) => (f > first && f < last ? clean((f - first) / perTick) : null);
  let low = 0, lowAt = null, slide = 0;
  const corners = bones.flatMap((b) => b.cubes.flatMap((c) => [c.from[0], c.to[0]].flatMap((x) => [c.from[1], c.to[1]].flatMap((y) => [c.from[2], c.to[2]].map((z) => ({ bone: b.name, cube: c.name, p: turnedCorner(c, [x, y, z]) }))))));
  const run = {};
  for (let f = first; f <= last; f++) {
    const t = Math.min((f - first) / fps, clip.animation_length), z = at(f)[2] * 16 / SCALE;
    const air = (f > way.off && f < way.down) || (way.ledge && f > way.off);
    if (!air) for (const c of corners) { const y = movePoint(c.p, c.bone, byName, clip, t)[1]; if (y < low) { low = y; lowAt = `${c.cube} at frame ${f}`; } }
    for (const [n, pts] of Object.entries(faces)) {
      const ps = pts.map((q) => movePoint(q.p, q.bone, byName, clip, t));
      if (air || Math.max(...ps.map((p) => p[1])) > 1) { run[n] = null; continue; }
      const mid = [0, 2].map((k) => ps.reduce((s, p) => s + p[k], 0) / ps.length); // ahead is -z in the model
      mid[1] -= z;
      (run[n] ||= []).push(mid);
      for (const p of run[n]) slide = Math.max(slide, Math.hypot(p[0] - mid[0], p[1] - mid[1]));
    }
  }
  if (low < MOVE_LIMITS.low) faults.push(`${name}: ${lowAt} is ${clean(low)} px under the ground`);
  if (slide > MOVE_LIMITS.slide) faults.push(`${name}: a sole or palm on the ground slides ${clean(slide)} px`);
  const z0 = at(first)[2], n = Math.ceil(ticks);
  return {
    faults,
    move: {
      clip: name, seconds: clip.animation_length, ticks: clean(ticks), off: tickOf(way.off), down: tickOf(way.down),
      lowPx: Math.round(low * 100) / 100, lowAt, slidePx: Math.round(slide * 100) / 100,
      way: Array.from({ length: n + 1 }, (_, i) => clean((at(Math.min(last, first + i * perTick))[2] - z0) / SCALE)),
      // a climb: how high the creature itself is by the tick, and the ledge it was made for, in blocks
      ...(way.ledge ? { rise: Array.from({ length: n + 1 }, (_, i) => clean(at(Math.min(last, first + i * perTick))[1] / SCALE)), ledge: { high: way.ledge.top / SCALE, from: way.ledge.face / SCALE } } : {}),
    },
  };
}

// The movement_speed attribute that walks a mob at `v` blocks a tick on ordinary ground. Each tick a mob adds
// 0.98 * speed * speed (its forward input is the speed itself) and keeps 0.6 * 0.91 of what it had, so it
// settles at 0.98 * speed^2 / (1 - 0.546).
function movementSpeedFor(v) { return Math.sqrt((v * (1 - 0.6 * 0.91)) / 0.98); }

// What would show in the game as a fault: an unknown bone stands still, an open loop jumps.
function checkClip(name, clip, bones) {
  const known = new Set(bones.map((b) => b.name));
  const faults = Object.keys(clip.bones).filter((b) => !known.has(b)).map((b) => `${name}: bone "${b}" is not in the model`);
  for (const [bone, channels] of Object.entries(clip.bones)) {
    for (const [ch, frames] of Object.entries(channels)) {
      const times = Object.keys(frames).map(Number);
      if (Math.max(...times) > clip.animation_length + 1e-4) faults.push(`${name}: ${bone} ${ch} has a key after the clip's end`);
      if (clip.loop !== true) continue;
      const a = channelAt(frames, 0, null), b = channelAt(frames, clip.animation_length, null);
      const gap = Math.max(...a.map((v, i) => Math.abs(v - b[i])));
      const limit = ch === 'rotation' ? 1.5 : ch === 'position' ? 0.25 : 0.02;
      if (gap > limit) faults.push(`${name}: ${bone} ${ch} jumps ${clean(gap)} where the loop closes`);
    }
  }
  return faults;
}

// ---- The glow ---------------------------------------------------------------------------------

// The base texture's colours where the glowmask is painted, with the mask's alpha. Drawn full-bright over the lit
// body, it gives the mix Blockbench's glowmask preview shows. GeckoLib's own glow (AutoGlowingTexture 4.9.4) would
// not: it empties the body's texture under every painted pixel, so a half-strength one is see-through.
function glowTexture(base, mask) {
  if (base.w !== mask.w || base.h !== mask.h) throw new Error(`the glowmask is ${mask.w}x${mask.h}, the texture ${base.w}x${base.h}`);
  const px = Buffer.alloc(base.px.length);
  let lit = 0;
  for (let i = 0; i < px.length; i += 4) {
    const a = mask.px[i + 3];
    if (!a || !base.px[i + 3]) continue;
    base.px.copy(px, i, i, i + 3);
    px[i + 3] = a;
    lit++;
  }
  if (!lit) throw new Error('the glowmask lights no pixel of the texture');
  return { w: base.w, h: base.h, px };
}

// ---- Files ------------------------------------------------------------------------------------

// Tab-indented JSON with each cube, keyframe and short list on one line.
function format(value) {
  const inline = (v) => {
    if (Array.isArray(v)) return `[${v.map(inline).join(', ')}]`;
    if (v && typeof v === 'object') return `{${Object.entries(v).map(([k, x]) => `${JSON.stringify(k)}: ${inline(x)}`).join(', ')}}`;
    return JSON.stringify(v);
  };
  const flat = (v) => !v || typeof v !== 'object' || (Array.isArray(v) ? v.every((x) => typeof x !== 'object') : 'vector' in v || ('origin' in v && 'size' in v));
  const go = (v, d) => {
    if (flat(v)) return inline(v);
    const pad = '\t'.repeat(d + 1), end = '\n' + '\t'.repeat(d);
    if (Array.isArray(v)) return v.length ? `[\n${v.map((x) => pad + go(x, d + 1)).join(',\n')}${end}]` : '[]';
    return `{\n${Object.entries(v).map(([k, x]) => `${pad}${JSON.stringify(k)}: ${go(x, d + 1)}`).join(',\n')}${end}}`;
  };
  return go(value, 0) + '\n';
}

// The slides a bound may have, in pixels: a foot's as for any gait, a palm's more, since the arms pull harder than the
// creature moves and the hand is on the ground for a sixth of a second.
const BOUND_LIMITS = { foot: 1, palm: 3, floor: -1 };

function measureBound(name, spec, bones, clip, travelPx) {
  if (!(travelPx > 0)) throw new Error(`${name}: "gait": "travel" needs a glTF source with stripRootZ, and a scene that moves`);
  const byName = new Map(bones.map((b) => [b.name, b])), faces = {};
  for (const f of spec.feet) faces[f] = { kind: 'foot', pts: paceTools.soleFace(f, bones) };
  for (const [b, p] of Object.entries(spec.palms || {})) faces[b] = { kind: 'palm', pts: paceTools.palmPoints(b, p, bones) };
  const g = paceTools.measureTravel(clip, travelPx, faces, (p, b, t) => movePoint(p, b, byName, clip, t)), faults = [];
  for (const [b, l] of Object.entries(g.limbs)) {
    if (!l.share) faults.push(`${name}: ${b} is never flat on the floor`);
    if (l.slidePx > BOUND_LIMITS[l.kind]) faults.push(`${name}: ${b} slides ${l.slidePx} px while it is planted`);
  }
  if (g.floorPx < BOUND_LIMITS.floor) faults.push(`${name}: a planted foot or palm sinks to ${g.floorPx} px`);
  return { faults, gait: { ...g, movementSpeed: Math.round(movementSpeedFor(g.blocksPerTick) * 1e6) / 1e6 } };
}

// Each pace's numbers, its copies and the changes between paces, for a creature whose clips name paces.
function buildPaces(spec, clips, gaits, bones) {
  const named = Object.entries(spec.clips).filter(([, c]) => c.pace);
  if (!named.length) return null;
  const byPace = Object.fromEntries(named.map(([clip, c]) => [c.pace, { clip, starts: c.starts || 1 }]));
  if (Object.keys(byPace).length !== named.length || !byPace.idle) throw new Error('every pace needs a name of its own, and one must be "idle"');
  const moving = Object.entries(byPace).filter(([p]) => p !== 'idle'), counts = new Set(moving.map(([, p]) => p.starts));
  for (const [p, { clip }] of moving) if (!gaits[clip]) throw new Error(`pace "${p}": its clip has no "gait"`);
  if (counts.size !== 1) throw new Error('every moving pace must have the same number of starts');
  const starts = [...counts][0];
  const points = [...spec.feet.map((f) => paceTools.solePoints(f, bones)), ...Object.entries(spec.palms || {}).map(([b, p]) => paceTools.palmPoints(b, p, bones))];
  const { changes, slides } = paceTools.bestChanges(
    Object.fromEntries(Object.entries(byPace).map(([p, { clip }]) => [p, { clip: clips[clip], blocksPerTick: p === 'idle' ? 0 : gaits[clip].blocksPerTick }])),
    points, bones, channelAt, starts);
  const copies = {};
  for (const [clipName, clip] of Object.entries(clips)) {
    copies[clipName] = clip;
    if (moving.some(([, p]) => p.clip === clipName)) for (let i = 1; i < starts; i++) copies[`${clipName}.${i}`] = paceTools.startAt(clip, i / starts);
  }
  const paces = Object.fromEntries(Object.entries(byPace).map(([p, { clip }]) => [p, p === 'idle' ? { clip, seconds: clips[clip].animation_length, blocksPerTick: 0 } : { clip, ...gaits[clip] }]));
  return { copies, gait: { starts, paces, smooth: paceTools.SMOOTH, changeAt: paceTools.CHANGE_AT, step: paceTools.STEP, changes }, slides };
}

// Builds every file in memory: { files: Map<repo path, Buffer>, report }. Throws on anything the game would show wrong.
function build(mob, { dir = MOBS, root = ROOT } = {}) {
  const spec = JSON.parse(fs.readFileSync(path.join(dir, `${mob}.mob.json`), 'utf8'));
  const [ns, name] = spec.id.split(':');
  const modelPath = path.join(dir, spec.model);
  const bb = JSON.parse(fs.readFileSync(modelPath, 'utf8'));
  const bones = readBones(bb);
  const assets = `minecraft/kubejs/assets/${ns}`;
  const files = new Map(), clips = {}, sources = {}, faults = [], gaits = {}, moves = {};
  let gait = null;
  for (const [clipName, clipSpec] of Object.entries(spec.clips)) {
    if (clipSpec.over) {
      const run = gaits[clipSpec.over.loop];
      if (!run) throw new Error(`${clipName}: the loop it goes over, ${clipSpec.over.loop}, must come before it and have a gait`);
      const over = buildOver(clipName, clipSpec, clips[clipSpec.over.loop], bones, dir, modelPath);
      sources[clipName] = over.source;
      Object.assign(clips, over.clips);
      const pulled = Math.max(...Object.values(over.report).map((r) => r.pulled));
      if (pulled > 1) faults.push(`${clipName}: a hand that stands is pulled ${clean(pulled)} px from its place`);
      moves[clipSpec.move] = { source: over.source, clip: clipName, over: run.source && clipSpec.over.loop, starts: clipSpec.over.starts, seconds: clean(over.ticks / 20), ticks: over.ticks, marks: over.marks, pulledPx: Math.round(pulled * 100) / 100, trunkShare: Math.round(Math.min(...Object.values(over.report).map((r) => r.share)) * 100) / 100, ...(clipSpec.holds ? { hold: measureHold(over.clips[clipName], spec.hold, bones) } : {}) };
      continue;
    }
    const { source, clip, travelPx, way } = pickClip(clipName, clipSpec, bb, dir, modelPath);
    faults.push(...checkClip(clipName, clip, bones));
    clips[clipName] = clip;
    sources[clipName] = source;
    if (clipSpec.move) {
      if (!way) throw new Error(`${clipName}: a move needs a source with a path`);
      const faces = Object.fromEntries([...spec.feet.map((f) => [f, paceTools.soleFace(f, bones)]), ...Object.entries(spec.palms || {}).map(([b, p]) => [b, paceTools.palmPoints(b, p, bones)])]);
      const m = measureMove(clipName, clip, way, bones, faces);
      faults.push(...m.faults);
      const marks = Object.fromEntries(Object.entries((way.marks || {})[clipSpec.from[0].clip] || {}).map(([n, f]) => [n, clean(f / ((way.fps ?? 30) / 20))]));
      moves[clipSpec.move] = { source, ...m.move, ...(Object.keys(marks).length ? { marks } : {}), ...(clipSpec.holds ? { hold: measureHold(clip, spec.hold, bones) } : {}) };
      continue;
    }
    if (!clipSpec.gait || faults.length) continue;
    if (clipSpec.gait === 'travel') {
      const bound = measureBound(clipName, spec, bones, clip, travelPx);
      faults.push(...bound.faults);
      gaits[clipName] = { source, ...bound.gait };
      continue;
    }
    gaits[clipName] = { source, ...measureGait(bones, spec.feet, clip) };
    if (!(gaits[clipName].blocksPerTick > 0)) faults.push(`${clipName}: the planted foot does not move back, so it walks nowhere`);
    gait ||= { clip: clipName, ...gaits[clipName] };
  }
  if (faults.length) throw new Error(faults.join('\n'));
  // A move names every bone that any move turns, at rest where it does not turn it itself: GeckoLib lets a bone the next clip does
  // not name fall back by itself, in its own time, and a claw shut in one move would open at another pace than the hand about it.
  const moved = Object.values(moves).flatMap((m) => Array.from({ length: m.starts || 1 }, (_, k) => clips[m.clip + (k ? `.${k}` : '')]));
  const turned = [...new Set(moved.flatMap((c) => Object.keys(c.bones)))];
  for (const c of moved) for (const b of turned) c.bones[b] ||= { rotation: { '0.0': { vector: [0, 0, 0] } } };
  const paced = buildPaces(spec, clips, gaits, bones);
  if (paced) gait = { ...gait, ...paced.gait };
  let joins = null;
  if (moves.jump && moves.land && paced) {
    const points = [...spec.feet.map((f) => paceTools.solePoints(f, bones)), ...Object.entries(spec.palms || {}).map(([b, p]) => paceTools.palmPoints(b, p, bones))];
    const of = (n) => ({ ...moves[n], clip: clips[moves[n].clip] });
    const run = paced.gait.paces.sprint;
    joins = paceTools.moveJoins({ clip: clips[run.clip], blocksPerTick: run.blocksPerTick }, of('jump'), of('land'), points, bones, channelAt, paced.gait.starts);
  }
  if (Object.keys(moves).length) gait = { ...gait, moves, ...(joins ? { joins: { lead: joins.lead, enter: joins.enter, leave: joins.leave } } : {}) };
  files.set(`${assets}/geo/entity/${name}.geo.json`, Buffer.from(format(compileGeo(bb, name))));
  files.set(`${assets}/animations/entity/${name}.animation.json`,
    Buffer.from(format({ format_version: '1.8.0', animations: paced ? paced.copies : clips, geckolib_format_version: 2 })));
  if (gait) files.set(`${assets}/gait/${name}.json`, Buffer.from(format(gait)));
  if (spec.glow) {
    const tex = path.join(root, assets, 'textures', 'entity', name);
    files.set(`${assets}/textures/entity/${name}_glow.png`, writePng(glowTexture(readPng(`${tex}.png`), readPng(`${tex}_glowmask.png`))));
  }
  return { files, sources, gait, gaits, moves, clips, slides: paced && { ...paced.slides, ...(joins ? joins.slides : {}) }, bones: bones.length, cubes: bones.reduce((n, b) => n + b.cubes.length, 0) };
}

// A PNG is compared by its pixels: another zlib may pack the same picture differently.
function same(file, want) {
  if (!fs.existsSync(file)) return false;
  const have = fs.readFileSync(file);
  if (have.equals(want)) return true;
  return file.endsWith('.png') && readPng(have).px.equals(readPng(want).px);
}
const sha = (b) => crypto.createHash('sha256').update(b).digest('hex');

function main(args) {
  const mob = args.find((a) => !a.startsWith('--'));
  const unknown = args.filter((a) => a.startsWith('--') && !['--check', '--force', '--dry-run'].includes(a));
  if (!mob || unknown.length) throw new Error(`${unknown.length ? `unknown option ${unknown[0]}\n` : ''}usage: node tools/mob-export.js <mob> [--check | --dry-run] [--force]`);
  const r = build(mob);
  const stale = [...r.files].filter(([f, b]) => !same(path.join(ROOT, f), b));
  console.log(`${mob}: ${r.bones} bones, ${r.cubes} cubes; ${Object.entries(r.sources).map(([c, s]) => `${c} from ${s}`).join(', ')}`);
  for (const [clip, g] of Object.entries(r.gaits)) {
    console.log(`gait of ${clip}: ${g.strideBlocks} blocks in ${g.seconds} s, ${clean(g.blocksPerTick * 20)} blocks a second, movement_speed ${g.movementSpeed}; ` +
      (g.limbs ? `flat on the floor, a sole slides up to ${g.slidePx} px, a palm up to ${g.palmSlidePx}, and none is under ${g.floorPx} px` : `a planted sole drifts up to ${g.slidePx} px, its height ${g.floorPx[0]} to ${g.floorPx[1]} px`));
    if (g.slidePx > 2) console.log(`  WARNING: the planted foot does not move back evenly, so it slides ${g.slidePx} px at any steady walking speed: a fault of the clip, not of the speed`);
  }
  for (const [m, g] of Object.entries(r.moves).filter(([, g]) => g.over)) console.log(`move ${m}: ${g.starts} clips of ${g.ticks} ticks over ${g.over}, ${Object.entries(g.marks).map(([k, v]) => `${k} at ${v}`).join(', ')}; a standing hand is pulled up to ${g.pulledPx} px, for which the trunk gives way to ${g.trunkShare}`);
  for (const [m, g] of Object.entries(r.moves).filter(([, g]) => !g.over)) {
    console.log(`move ${m}: ${g.ticks} ticks${g.off === null ? '' : `, off the ground at ${g.off}`}${g.down === null ? '' : `, down at ${g.down}`}; on the ground a sole or palm slides up to ${g.slidePx} px, and the lowest box is at ${g.lowPx} px${g.lowAt ? ` (${g.lowAt})` : ''}`);
  }
  if (r.slides) console.log(`changes of pace, the farthest a foot or palm on the ground slides, in blocks: ${Object.entries(r.slides).map(([k, v]) => `${k} ${v}`).join(', ')}`);
  if (args.includes('--dry-run')) {
    console.log(`${r.files.size} files built and checked; nothing written`);
    return;
  }
  if (args.includes('--check')) {
    for (const [f] of stale) console.error(`differs: ${f}`);
    if (stale.length) throw new Error(`run node tools/mob-export.js ${mob}`);
    console.log('every file on disk matches');
    return;
  }
  const lock = fs.existsSync(LOCK) ? JSON.parse(fs.readFileSync(LOCK, 'utf8')) : {};
  const foreign = stale.filter(([f]) => fs.existsSync(path.join(ROOT, f)) && lock[f] !== sha(fs.readFileSync(path.join(ROOT, f))));
  if (foreign.length && !args.includes('--force')) {
    throw new Error(`changed since this tool wrote it, or not written by it (--force overwrites):\n${foreign.map(([f]) => `  ${f}`).join('\n')}`);
  }
  for (const [f, b] of stale) {
    fs.mkdirSync(path.dirname(path.join(ROOT, f)), { recursive: true });
    fs.writeFileSync(path.join(ROOT, f), b);
    console.log(`wrote ${f}`);
  }
  for (const [f] of r.files) lock[f] = sha(fs.readFileSync(path.join(ROOT, f)));
  fs.writeFileSync(LOCK, JSON.stringify(Object.fromEntries(Object.entries(lock).sort()), null, 1) + '\n');
  if (!stale.length) console.log('nothing to write: every file matches');
}

if (require.main === module) {
  try { main(process.argv.slice(2)); } catch (e) { console.error(`mob-export: ${e.message}`); process.exit(1); }
}

module.exports = { CURVE_TOLERANCE, readBones, compileGeo, compileClip, checkClip, measureGait, measureMove, movementSpeedFor, movePoint, channelAt, glowTexture, build, format };
