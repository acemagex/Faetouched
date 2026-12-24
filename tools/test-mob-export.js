#!/usr/bin/env node
'use strict';
// Tests tools/mob-export.js and, end to end, the way back from Cascadeur (tools/gltf-to-geckolib.js):
//   node tools/test-mob-export.js
// Most of it needs no export from Cascadeur: a known walk is played into a glTF the way an exporter might write it,
// converted, and compared bone by bone with the walk it was made from. The last test builds the Leshy from its real one.
const assert = require('assert');
const fs = require('fs');
const os = require('os');
const path = require('path');
const mobx = require('./mob-export.js');
const paces = require('./mob-paces.js');
const overlay = require('./mob-overlay.js');
const { convertBbmodelToCascadeurGltf } = require('./bbmodel-to-cascadeur-gltf.js');
const { convertGltfToGeckolib } = require('./gltf-to-geckolib.js');

const MODEL = path.join(__dirname, '..', 'art', 'blockbench', 'mobs', 'leshy.bbmodel');
const bb = JSON.parse(fs.readFileSync(MODEL, 'utf8'));
const bones = mobx.readBones(bb);
const byName = new Map(bones.map((b) => [b.name, b]));
const walk = mobx.compileClip(bb.animations.find((a) => a.name === 'animation.leshy.walk'));
const SCALE = 6.25, STRIDE = 220, FPS = 30, CYCLE = 72;

let passed = 0;
function test(name, fn) {
  try { fn(); passed++; console.log(`  PASS: ${name}`); } catch (e) { console.error(`  FAIL: ${name}\n${e.stack}`); process.exitCode = 1; }
}
const tmp = fs.mkdtempSync(path.join(os.tmpdir(), 'mob-export-test-'));

// ---- a made-up Cascadeur export ----

// 3x4 affine matrices as [x axis, y axis, z axis, origin], apart from the tools' own matrix code
const add = (a, b) => a.map((v, i) => v + b[i]);
const sub = (a, b) => a.map((v, i) => v - b[i]);
const mul = (m, v) => [0, 1, 2].map((i) => m[0][i] * v[0] + m[1][i] * v[1] + m[2][i] * v[2]);
const compose = (a, b) => [mul(a, b[0]), mul(a, b[1]), mul(a, b[2]), add(mul(a, b[3]), a[3])];
const len = (v) => Math.hypot(...v);
function invert(m) { // turned and scaled along its own axes, never sheared
  const s = [0, 1, 2].map((i) => len(m[i]) ** 2);
  const rows = [0, 1, 2].map((i) => m[i].map((v) => v / s[i]));
  const cols = [0, 1, 2].map((i) => rows.map((r) => r[i]));
  return [...cols, mul([...cols], m[3]).map((v) => -v)];
}
function quat(m) {
  const [x, y, z] = [0, 1, 2].map((i) => m[i].map((v) => v / len(m[i])));
  const w = Math.sqrt(Math.max(0, 1 + x[0] + y[1] + z[2])) / 2;
  if (w > 0.1) return [(y[2] - z[1]) / (4 * w), (z[0] - x[2]) / (4 * w), (x[1] - y[0]) / (4 * w), w];
  const qx = Math.sqrt(Math.max(0, 1 + x[0] - y[1] - z[2])) / 2, qy = Math.sqrt(Math.max(0, 1 - x[0] + y[1] - z[2])) / 2, qz = Math.sqrt(Math.max(0, 1 - x[0] - y[1] + z[2])) / 2;
  if (qx >= qy && qx >= qz) return [qx, (x[1] + y[0]) / (4 * qx), (z[0] + x[2]) / (4 * qx), (y[2] - z[1]) / (4 * qx)];
  if (qy >= qz) return [(x[1] + y[0]) / (4 * qy), qy, (y[2] + z[1]) / (4 * qy), (z[0] - x[2]) / (4 * qy)];
  return [(z[0] + x[2]) / (4 * qz), (y[2] + z[1]) / (4 * qz), qz, (x[1] - y[0]) / (4 * qz)];
}
const toGltf = (p) => [-p[0] * SCALE, p[1] * SCALE, -p[2] * SCALE];

// The Leshy with feet of its own: five whole boxes a side move from the shin into a foot with its ankle 10 px up.
const FOOT_BOXES = ['shin_lower', 'toe_outer', 'toe_inner', 'heel_root', 'shin_root_outer'];
function withFeet() {
  const m = JSON.parse(JSON.stringify(bb));
  const find = (nodes, uuid) => { for (const n of nodes) { if (typeof n === 'string') continue; if (n.uuid === uuid) return n; const r = find(n.children, uuid); if (r) return r; } return null; };
  for (const [side, x] of [['left', -7], ['right', 7]]) {
    const shin = find(m.outliner, m.groups.find((g) => g.name === `${side}_shin`).uuid);
    const ids = FOOT_BOXES.map((n) => m.elements.find((e) => e.name === `${side}_${n}`).uuid);
    shin.children = shin.children.filter((c) => !ids.includes(c));
    const uuid = `foot-${side}`;
    m.groups.push({ name: `${side}_foot`, uuid, export: true, origin: [x, 10, 0], rotation: [0, 0, 0] });
    shin.children.push({ uuid, children: ids });
  }
  return m;
}

// Where `bone` carries its rest space at time t of the walk, in the export's axes and centimetres.
function carried(bone, t, of) {
  const at = (p) => toGltf(mobx.movePoint(p, bone, of.byName, of.walk, t));
  const o = at([0, 0, 0]), u = 1 / SCALE;
  return [sub(at([-u, 0, 0]), o), sub(at([0, u, 0]), o), sub(at([0, 0, -u]), o), o];
}

// opts: strides, turnAxes (joints whose own axes are not the model's), posedNodes (the first frame written as the
// nodes' transforms), ahead (centimetres the walk starts ahead of where the mesh was skinned), bake(doc) to damage the result
function fakeExport(file, opts = {}) {
  const { strides = 4, turnAxes = true, posedNodes = true, rename = true, ahead = 0, of = { model: MODEL, byName, walk } } = opts;
  const made = convertBbmodelToCascadeurGltf(of.model, path.join(tmp, 'rig.glb'));
  const doc = JSON.parse(JSON.stringify(made.gltf));
  const joints = doc.skins[0].joints;
  const parent = new Map();
  doc.nodes.forEach((n, i) => (n.children || []).forEach((c) => parent.set(c, i)));
  const rest = new Map();
  const restOf = (i) => {
    if (!rest.has(i)) rest.set(i, add(parent.has(i) ? restOf(parent.get(i)) : [0, 0, 0], doc.nodes[i].translation || [0, 0, 0]));
    return rest.get(i);
  };
  // a helper joint goes with the model bone nearest above it; left_arm's clavicle with upper_body, and so on
  const carrier = (i) => { while (!of.byName.has(doc.nodes[i].name)) i = parent.get(i); return doc.nodes[i].name; };
  const bind = (i) => {
    const a = turnAxes ? (i * 37) % 360 * Math.PI / 180 : 0;
    return [[Math.cos(a), 0, -Math.sin(a)], [0, 1, 0], [Math.sin(a), 0, Math.cos(a)], restOf(i)];
  };
  const world = (i, frame) => {
    const m = compose(carried(carrier(i), ((frame % CYCLE) / CYCLE) * of.walk.animation_length, of), bind(i));
    if (doc.nodes[i].name !== 'leshy') m[3] = add(m[3], [0, 0, ahead + (frame / CYCLE) * STRIDE]);
    return m;
  };
  const local = (i, frame) => {
    const m = parent.has(i) ? compose(invert(world(parent.get(i), frame)), world(i, frame)) : world(i, frame);
    return { t: m[3], q: quat(m), s: [0, 1, 2].map((k) => len(m[k])) };
  };
  const chunks = [made.binBuffer];
  let size = made.binBuffer.length;
  const put = (nums, type, n) => {
    const b = Buffer.from(new Float32Array(nums).buffer);
    doc.bufferViews.push({ buffer: 0, byteOffset: size, byteLength: b.length });
    chunks.push(b); size += b.length;
    doc.accessors.push({ bufferView: doc.bufferViews.length - 1, componentType: 5126, count: nums.length / n, type });
    return doc.accessors.length - 1;
  };
  doc.skins[0].inverseBindMatrices = put(joints.flatMap((i) => {
    const m = invert(bind(i));
    return [...m[0], 0, ...m[1], 0, ...m[2], 0, ...m[3], 1];
  }), 'MAT4', 16);
  const frames = Array.from({ length: strides * CYCLE + 1 }, (_, f) => f);
  const input = put(frames.map((f) => f / FPS), 'SCALAR', 1);
  const samplers = [], channels = [];
  for (const i of joints) {
    const ls = frames.map((f) => local(i, f));
    for (const [p, key, type, n] of [['translation', 't', 'VEC3', 3], ['rotation', 'q', 'VEC4', 4], ['scale', 's', 'VEC3', 3]]) {
      samplers.push({ input, output: put(ls.flatMap((l) => l[key]), type, n), interpolation: 'LINEAR' });
      channels.push({ sampler: samplers.length - 1, target: { node: i, path: p } });
    }
    const node = posedNodes ? ls[0] : null;
    if (node) Object.assign(doc.nodes[i], { translation: node.t, rotation: node.q, scale: node.s });
  }
  doc.animations = [{ name: 'Take 001', samplers, channels }];
  delete doc.extras; // Cascadeur need not keep it
  for (const n of doc.nodes) {
    delete n.extras;
    if (rename) n.name = n.name.replace(/^_csc_(stomach|left_clavicle|right_clavicle)$/, '$1'); // as in the approved scene
  }
  const bin = Buffer.concat(chunks);
  doc.buffers = [{ byteLength: bin.length, uri: `data:application/octet-stream;base64,${bin.toString('base64')}` }];
  if (opts.bake) opts.bake(doc);
  fs.writeFileSync(file, JSON.stringify(doc));
  return file;
}

// The farthest any bone's pivot, or a point 16 px beyond it, stands from where the walk puts it.
function worstGap(clip, times, of = { byName, walk }) {
  let worst = { px: 0 };
  for (const b of of.byName.values()) {
    for (const p of [b.origin, add(b.origin, [0, -16, 0]), add(b.origin, [9, 0, -9])]) {
      for (const t of times) {
        const px = len(sub(mobx.movePoint(p, b.name, of.byName, of.walk, t), mobx.movePoint(p, b.name, of.byName, clip, t)));
        if (px > worst.px) worst = { px, bone: b.name, t };
      }
    }
  }
  return worst;
}
const convert = (file, opts = {}) => {
  const r = convertGltfToGeckolib(file, { bbmodel: MODEL, name: 'animation.leshy.walk', startFrame: 72, endFrame: 144, stripRootZ: true, ...opts });
  return r.json.animations['animation.leshy.walk'];
};
const onFrames = Array.from({ length: CYCLE + 1 }, (_, f) => f / FPS);

try {
  console.log('Running mob-export tests...');

  test('the walk compiles to what Blockbench\'s GeckoLib plugin compiled from the same project', () => {
    const ref = JSON.parse(fs.readFileSync(path.join(__dirname, 'mob-export-fixtures', 'leshy_walk.blockbench.json'), 'utf8'));
    assert.deepStrictEqual(walk, ref.animations['animation.leshy.walk']);
  });

  test('every cube keeps its place and its texture in GeckoLib\'s reading of the geometry', () => {
    const geo = mobx.compileGeo(bb, 'leshy')['minecraft:geometry'][0];
    assert.strictEqual(geo.bones.length, 26);
    let n = 0;
    for (const g of geo.bones) {
      const src = byName.get(g.name);
      assert.deepStrictEqual([-g.pivot[0] + 0, g.pivot[1], g.pivot[2]], src.origin.map((v) => v + 0));
      assert.strictEqual(g.parent || null, src.parent);
      (g.cubes || []).forEach((c, i) => {
        const s = src.cubes[i], [x, y, z] = c.size, [u, v] = c.uv;
        // BakedModelFactory.constructCube: x = -(origin + size); the corner that comes out must be Blockbench's
        assert.deepStrictEqual([-(c.origin[0] + x) + 0, c.origin[1], c.origin[2]], s.from.map((w) => w + 0));
        // buildQuad's box UVs against the rectangles Blockbench stores for the faces
        const want = { east: [u, v + z, u + z, v + z + y], north: [u + z, v + z, u + z + x, v + z + y], west: [u + z + x, v + z, u + z + x + z, v + z + y], south: [u + z + x + z, v + z, u + 2 * z + 2 * x, v + z + y] };
        for (const [face, r] of Object.entries(want)) assert.deepStrictEqual(s.faces[face].uv, r, `${s.name} ${face}`);
        if (s.rotation && s.rotation.some((r) => r)) assert.deepStrictEqual([-c.rotation[0] + 0, -c.rotation[1] + 0, c.rotation[2]], s.rotation.map((r) => r + 0));
        else assert.strictEqual(c.rotation, undefined);
        n++;
      });
    }
    assert.strictEqual(n, 133);
  });

  test('a forward walk of four strides comes back as the same walk in place', () => {
    const file = fakeExport(path.join(tmp, 'walk.gltf'));
    const raw = convert(file, { simplify: false });
    assert.strictEqual(raw.animation_length, 2.4);
    const exact = worstGap(raw, onFrames);
    assert.ok(exact.px < 0.05, `off by ${exact.px} px at ${exact.bone}, ${exact.t} s`);
    const packed = worstGap(convert(file, mobx.CURVE_TOLERANCE), onFrames);
    assert.ok(packed.px < 0.2, `simplified: off by ${packed.px} px at ${packed.bone}, ${packed.t} s`);
    assert.deepStrictEqual(mobx.checkClip('walk', convert(file), bones), []);
    assert.ok(!Object.keys(raw.bones).some((b) => /stomach|clavicle|_csc_/.test(b)));
    // the control: the same comparison must see a walk that is not the same
    assert.ok(worstGap(convert(file, { startFrame: 36, endFrame: 108, simplify: false }), onFrames).px > 5);
  });

  test('a walk that starts away from the bind pose still comes back under the creature', () => {
    for (const ahead of [25, 220]) {
      const gap = worstGap(convert(fakeExport(path.join(tmp, 'ahead.gltf'), { strides: 2, ahead }), { simplify: false }), onFrames);
      assert.ok(gap.px < 0.05, `${ahead} cm ahead: off by ${gap.px} px at ${gap.bone}`);
    }
  });

  test('an export without bind matrices is refused by name', () => {
    const all = fakeExport(path.join(tmp, 'nobind.gltf'), { strides: 2, bake: (doc) => { delete doc.skins[0].inverseBindMatrices; } });
    assert.throws(() => convert(all), /no bind matrix for every bone/);
    const one = fakeExport(path.join(tmp, 'onebind.gltf'), { strides: 2, bake: (doc) => {
      const skin = doc.skins[0], shin = doc.nodes.findIndex((n) => n.name === 'left_shin');
      if (skin.joints[shin] !== shin) throw new Error('joints are not in node order');
      skin.joints[shin] = doc.nodes.length - 1; // the mesh's node, so the shin is in no skin
    } });
    assert.throws(() => convert(one), /no bind matrix for left_shin,/);
  });

  test('a result sampled at 20 a second still cuts the scene by its own 30', () => {
    const clip = convert(fakeExport(path.join(tmp, 'fps.gltf')), { fps: 20, simplify: false });
    assert.strictEqual(clip.animation_length, 2.4);
    assert.strictEqual(Object.keys(clip.bones.left_leg.rotation).length, 49);
    const gap = worstGap(clip, Array.from({ length: 25 }, (_, i) => i / 10));
    assert.ok(gap.px < 0.6, `off by ${gap.px} px`);
  });

  test('frames outside the clip, in the wrong order or not numbers are refused', () => {
    const file = fakeExport(path.join(tmp, 'win.gltf'), { strides: 2 });
    assert.throws(() => convert(file, { startFrame: 72, endFrame: 400 }), /--end-frame 400 is outside the clip, which has frames 0 to 144/);
    assert.throws(() => convert(file, { startFrame: 144, endFrame: 72 }), /window is empty/);
    assert.throws(() => convert(file, { startFrame: NaN }), /--start-frame is not a number/);
    assert.throws(() => convert(file, { fps: 0 }), /--fps must be a number above 0/);
  });

  test('a rest pose that is not the model\'s, other units and a resting turn are refused', () => {
    const file = path.join(tmp, 'x.gltf');
    fakeExport(file, { strides: 2 });
    const moved = JSON.parse(fs.readFileSync(MODEL, 'utf8'));
    moved.groups.find((g) => g.name === 'left_shin').origin[1] += 3;
    const other = path.join(tmp, 'moved.bbmodel');
    fs.writeFileSync(other, JSON.stringify(moved));
    assert.throws(() => convert(file, { bbmodel: other }), /rest pose is not the model's: 1 bones are off, the worst left_shin by 3 px/);
    assert.throws(() => convert(file, { scale: 0.0625 }), /rest pose is not the model's/);
    const turned = JSON.parse(fs.readFileSync(MODEL, 'utf8'));
    turned.groups.find((g) => g.name === 'left_forearm').rotation = [20, 0, 0];
    fs.writeFileSync(other, JSON.stringify(turned));
    assert.throws(() => convert(file, { bbmodel: other }), /rest rotated.*: left_forearm$/);
  });

  test('travel is taken from the topmost of body and pelvis', () => {
    // a chain root > pelvis > body, the travel on the pelvis
    const node = (name, children, translation = [0, 0, 0]) => ({ name, children, translation });
    const doc = { asset: { version: '2.0' }, nodes: [node('root', [1]), node('pelvis', [2, 3]), node('body', []), node('left_leg', [])], accessors: [], bufferViews: [] };
    const bin = Buffer.from(new Float32Array([0, 1, 0, 0, 0, 0, 0, 100]).buffer);
    doc.buffers = [{ byteLength: 32, uri: `data:;base64,${bin.toString('base64')}` }];
    doc.bufferViews = [{ buffer: 0, byteOffset: 0, byteLength: 8 }, { buffer: 0, byteOffset: 8, byteLength: 24 }];
    doc.accessors = [{ bufferView: 0, componentType: 5126, count: 2, type: 'SCALAR' }, { bufferView: 1, componentType: 5126, count: 2, type: 'VEC3' }];
    doc.animations = [{ name: 'w', samplers: [{ input: 0, output: 1 }], channels: [{ sampler: 0, target: { node: 1, path: 'translation' } }] }];
    const file = path.join(tmp, 'pelvis.gltf');
    fs.writeFileSync(file, JSON.stringify(doc));
    const r = convertGltfToGeckolib(file, { name: 'animation.x.w', stripRootZ: true });
    assert.deepStrictEqual(r.json.animations['animation.x.w'].bones, {});
    assert.ok(Object.keys(convertGltfToGeckolib(file, { name: 'animation.x.w' }).json.animations['animation.x.w'].bones).length > 0);
  });

  // ---- feet of its own ----

  const footed = withFeet(), footedPath = path.join(tmp, 'leshy_feet.bbmodel');
  fs.writeFileSync(footedPath, JSON.stringify(footed));
  const footBones = new Map(mobx.readBones(footed).map((b) => [b.name, b]));

  test('a model with feet exports them as its feet, with a toe and a heel marker; one without is as before', () => {
    const r = convertBbmodelToCascadeurGltf(footedPath, path.join(tmp, 'feet.glb'));
    const names = r.gltf.nodes.map((n) => n.name);
    assert.strictEqual(r.qrtMapping.foot_l, 'left_foot');
    assert.strictEqual(r.qrtMapping.foot_r, 'right_foot');
    assert.strictEqual(r.qrtMapping.toe_l, '_csc_left_toe');
    assert.ok(!names.includes('_csc_left_foot') && !names.includes('_csc_right_foot'));
    const node = (n) => r.gltf.nodes.find((x) => x.name === n);
    const childNames = (n) => (node(n).children || []).map((i) => names[i]);
    assert.deepStrictEqual(childNames('left_shin'), ['left_foot']);
    assert.deepStrictEqual(childNames('left_foot').sort(), ['_csc_left_heel', '_csc_left_toe']);
    // ankle 62.5 cm up and 75 below the knee; the toe and heel on the ground, 50 cm either way
    assert.deepStrictEqual(node('left_foot').translation.map((v) => v + 0), [0, -75, 0]);
    assert.deepStrictEqual(node('_csc_left_toe').translation.map((v) => v + 0), [0, -62.5, 50]);
    assert.deepStrictEqual(node('_csc_left_heel').translation.map((v) => v + 0), [0, -62.5, -50]);
    const legs = r.qrigcasc.Document[0].Sections.find((s) => s.Section === 'Left leg').Names;
    const foot = legs.find((n) => n['Bone name'] === 'foot_l');
    assert.strictEqual(foot['Joint name'], 'left_foot');
    assert.deepStrictEqual(foot['Joint path'].slice(-2), ['left_leg', 'left_shin']);
    const old = convertBbmodelToCascadeurGltf(MODEL, path.join(tmp, 'nofeet.glb'));
    assert.strictEqual(old.qrtMapping.foot_l, '_csc_left_foot');
    assert.ok(!old.gltf.nodes.some((n) => /heel/.test(n.name)));
  });

  test('a rolling foot comes back from the export on its own bone', () => {
    const roll = JSON.parse(JSON.stringify(walk));
    for (const [foot, shift] of [['left_foot', 0], ['right_foot', 1.2]]) {
      const keys = [[0, -10], [0.3, 0], [0.9, 0], [1.2, 25], [1.8, 5], [2.4, -10]].map(([t, x]) => [(t + shift) % 2.4, x]);
      const at0 = keys.find(([t]) => t === 0)[1];
      const rotation = {};
      for (const [t, x] of [...keys.filter(([t]) => t !== 0), [0, at0], [2.4, at0]].sort((p, q) => p[0] - q[0])) rotation[t.toFixed(1)] = { vector: [x, 0, 0] };
      roll.bones[foot] = { rotation };
    }
    const of = { model: footedPath, byName: footBones, walk: roll };
    const file = fakeExport(path.join(tmp, 'roll.gltf'), { of });
    const clip = convert(file, { bbmodel: footedPath, simplify: false });
    const gap = worstGap(clip, onFrames, of);
    assert.ok(gap.px < 0.05, `off by ${gap.px} px at ${gap.bone}`);
    assert.ok(Math.abs(mobx.channelAt(clip.bones.left_foot.rotation, 1.2, null)[0] - 25) < 0.1);
    // the control: the same walk with stiff feet is seen to differ
    assert.ok(worstGap(walk, onFrames, of).px > 3);
    assert.ok(!Object.keys(clip.bones).some((b) => /toe|heel/.test(b)));
  });

  test('with feet that stay still the model and its gait are the same as without', () => {
    const a = mobx.measureGait(bones, ['left_shin', 'right_shin'], walk), b = mobx.measureGait([...footBones.values()], ['left_foot', 'right_foot'], walk);
    assert.deepStrictEqual(b, a);
    const geo = mobx.compileGeo(footed, 'leshy')['minecraft:geometry'][0];
    assert.strictEqual(geo.bones.length, 28);
    assert.deepStrictEqual(geo.bones.find((g) => g.name === 'left_foot'), { name: 'left_foot', parent: 'left_shin', pivot: [7, 10, 0], cubes: geo.bones.find((g) => g.name === 'left_foot').cubes });
    assert.strictEqual(geo.bones.find((g) => g.name === 'left_foot').cubes.length, 5);
  });

  test('the rebone check passes the split and names every other change', () => {
    const { compare } = require('./bbmodel-rebone-check.js');
    const r = compare(bb, footed);
    assert.deepStrictEqual(r.faults, []);
    assert.strictEqual(r.moved.length, 10);
    assert.deepStrictEqual(r.added.map((x) => [x.name, x.parent, x.pivot.join(), x.boxes]), [['left_foot', 'left_shin', '-7,10,0', 5], ['right_foot', 'right_shin', '7,10,0', 5]]);
    const broken = (edit) => { const m = JSON.parse(JSON.stringify(footed)); edit(m); return compare(bb, m).faults.join('; '); };
    const box = (m, n) => m.elements.find((e) => e.name === n);
    assert.match(broken((m) => { box(m, 'left_toe_inner').to[1] += 1; }), /^box left_toe_inner changed/);
    assert.match(broken((m) => { box(m, 'left_toe_inner').uv_offset = [9, 9]; }), /^box left_toe_inner changed/);
    assert.match(broken((m) => { m.groups.find((g) => g.name === 'left_shin').origin = [-7, 21, 0]; }), /^bone left_shin has its pivot at -7,21,0/);
    assert.match(broken((m) => { box(m, 'left_heel_root').name = 'x'; }), /^box left_heel_root is gone; box x is new$/);
  });

  // ---- the gait ----

  // Two feet on poles: each slides back 24 px in the first or second half of 2 s, and is lifted home in the other.
  const stilts = ['a', 'b'].map((name, i) => ({ name, parent: null, origin: [i * 20, 30, 0], rotation: [0, 0, 0], mirror: false, cubes: [{ from: [i * 20 - 4, 0, -6], to: [i * 20 + 4, 30, 6] }] }));
  const pace = (easing) => {
    const k = (z, y = 0, e) => ({ vector: [0, y, z], ...(e ? { easing: e } : {}) });
    return { loop: true, animation_length: 2, bones: {
      a: { position: { '0.0': k(-12), '1.0': k(12, 0, easing), '1.5': k(0, 6), '2.0': k(-12) } },
      b: { position: { '0.0': k(12), '0.5': k(0, 6), '1.0': k(-12), '2.0': k(12, 0, easing) } } } };
  };

  test('the walking speed is the planted foot\'s, and an even step does not slide', () => {
    const g = mobx.measureGait(stilts, ['a', 'b'], pace());
    assert.ok(Math.abs(g.strideBlocks - 3) < 0.03, `stride ${g.strideBlocks}`);
    assert.ok(Math.abs(g.blocksPerTick - 0.075) < 0.001, `speed ${g.blocksPerTick}`);
    assert.ok(g.slidePx < 0.3, `slide ${g.slidePx}`);
    const eased = mobx.measureGait(stilts, ['a', 'b'], pace('easeInOutSine'));
    assert.ok(Math.abs(eased.strideBlocks - 3) < 0.05 && eased.slidePx > 4, `an eased step must be seen to slide: ${eased.slidePx}`);
  });

  test('movement_speed gives the speed it was asked for, by vanilla\'s own tick', () => {
    for (const want of [0.0458, 0.0586, 0.11]) {
      const s = mobx.movementSpeedFor(want);
      let v = 0, step = 0;
      for (let i = 0; i < 60; i++) { step = v + 0.98 * s * s; v = step * 0.6 * 0.91; }
      assert.ok(Math.abs(step - want) < 1e-9, `${step} for ${want}`);
    }
  });

  // ---- the guards ----

  test('a clip with an unknown bone, an open loop, a bezier key or a Molang value is refused', () => {
    const copy = () => JSON.parse(JSON.stringify(walk));
    assert.deepStrictEqual(mobx.checkClip('w', walk, bones), []);
    const extra = copy(); extra.bones.left_wing = { rotation: { '0.0': { vector: [0, 0, 0] } } };
    assert.match(mobx.checkClip('w', extra, bones).join(), /left_wing/);
    const open = copy(); open.bones.body.rotation['2.4'].vector[1] += 4;
    assert.match(mobx.checkClip('w', open, bones).join(), /body rotation jumps 4/);
    const keyed = (edit) => {
      const a = JSON.parse(JSON.stringify(bb.animations[0]));
      edit(Object.values(a.animators).find((x) => x.name === 'body').keyframes[0]);
      return () => mobx.compileClip(a);
    };
    assert.throws(keyed((k) => { k.interpolation = 'bezier'; }), /body, rotation at 0: bezier/);
    assert.throws(keyed((k) => { k.data_points[0].x = 'math.sin(query.anim_time)'; }), /is not a number/);
  });

  test('the glow keeps the mask\'s strength and the body\'s texture whole', () => {
    const base = { w: 2, h: 1, px: Buffer.from([10, 20, 30, 255, 40, 50, 60, 255]) };
    const mask = { w: 2, h: 1, px: Buffer.from([255, 255, 255, 175, 0, 0, 0, 0]) };
    assert.deepStrictEqual([...mobx.glowTexture(base, mask).px], [10, 20, 30, 175, 0, 0, 0, 0]);
    assert.deepStrictEqual([...base.px], [10, 20, 30, 255, 40, 50, 60, 255]);
    assert.throws(() => mobx.glowTexture(base, { w: 1, h: 1, px: Buffer.alloc(4) }), /glowmask is 1x1/);
  });

  test('what the leg-bending mod relies on holds (B-214): an empty, unmoved top bone and a place sent every tick', () => {
    const top = bones.filter((b) => !b.parent);
    assert.deepStrictEqual(top.map((b) => [b.name, b.cubes.length]), [['leshy', 0]]);
    const root = path.join(__dirname, '..', 'minecraft', 'kubejs');
    const written = JSON.parse(fs.readFileSync(path.join(root, 'assets/faetouched/animations/entity/leshy.animation.json'), 'utf8'));
    for (const [name, clip] of Object.entries(written.animations)) assert.ok(!('leshy' in clip.bones), `${name} moves the top bone`);
    const script = fs.readFileSync(path.join(root, 'startup_scripts/faetouched_leshy.js'), 'utf8');
    assert.ok(/event\.create\('faetouched:leshy'/.test(script) && !/\.updateInterval\s*\(/.test(script));
  });

  // ---- the whole build, with and without the Cascadeur export ----

  test('the export from Cascadeur replaces the stand-in by being there', () => {
    const dir = path.join(tmp, 'mobs');
    fs.mkdirSync(dir);
    const from = path.dirname(MODEL);
    for (const f of ['leshy.bbmodel', 'leshy.mob.json', 'leshy_idle.placeholder.animation.json']) fs.copyFileSync(path.join(from, f), path.join(dir, f));
    // the model without feet, with a stand-in behind the export, as the Leshy had at first
    const spec = JSON.parse(fs.readFileSync(path.join(dir, 'leshy.mob.json'), 'utf8'));
    const first = spec.clips['animation.leshy.walk'].from;
    spec.clips = { 'animation.leshy.walk': { gait: true, from: [...first, { bbmodel: true }] }, 'animation.leshy.idle': { from: spec.clips['animation.leshy.idle'].from } };
    Object.assign(spec, { model: 'leshy.bbmodel', feet: ['left_shin', 'right_shin'], palms: undefined });
    fs.writeFileSync(path.join(dir, 'leshy.mob.json'), JSON.stringify(spec));
    const idleFile = path.join(dir, 'leshy_idle.placeholder.animation.json'), idle = JSON.parse(fs.readFileSync(idleFile, 'utf8'));
    const rest = idle.animations['animation.leshy.idle'].bones;
    for (const b of Object.keys(rest)) if (!byName.has(b)) delete rest[b];
    fs.writeFileSync(idleFile, JSON.stringify(idle));
    const before = mobx.build('leshy', { dir });
    assert.strictEqual(before.sources['animation.leshy.walk'], 'leshy.bbmodel');
    assert.strictEqual(before.files.size, 4);
    assert.deepStrictEqual(Object.keys(before.gait).filter((k) => /starts|paces|changes/.test(k)), [], 'a creature with one gait has no paces');
    const name = spec.clips['animation.leshy.walk'].from[0].gltf;
    fakeExport(path.join(dir, name));
    const after = mobx.build('leshy', { dir });
    assert.strictEqual(after.sources['animation.leshy.walk'], name);
    assert.strictEqual(after.gait.source, name);
    assert.ok(Math.abs(after.gait.strideBlocks - before.gait.strideBlocks) < 0.05);
    const anims = JSON.parse(after.files.get('minecraft/kubejs/assets/faetouched/animations/entity/leshy.animation.json')).animations;
    assert.deepStrictEqual(Object.keys(anims).sort(), ['animation.leshy.idle', 'animation.leshy.walk']);
  });

  test('the Leshy in the game is its second model, on its three clips from Cascadeur, what it stands on still on the ground', () => {
    const { files, gait, sources, bones: count } = mobx.build('leshy');
    assert.strictEqual(count, 33);
    for (const p of ['walk', 'jog', 'sprint']) assert.strictEqual(sources[`animation.leshy.${p}`], `leshy_v2_${p}.glb`);
    for (const p of ['walk', 'jog']) {
      const g = gait.paces[p];
      assert.ok(g.slidePx < 0.5, `${p} slides ${g.slidePx} px`);
      assert.ok(g.floorPx[0] > -0.5 && g.floorPx[1] < 0.5, `${p}: soles at ${g.floorPx}`);
    }
    const s = gait.paces.sprint;
    assert.ok(s.slidePx < 0.5 && s.palmSlidePx < 3 && s.floorPx > -0.5, `the sprint: soles slide ${s.slidePx}, palms ${s.palmSlidePx}, at ${s.floorPx}`);
    assert.deepStrictEqual(Object.keys(s.limbs).sort(), ['left_foot', 'left_hand', 'right_foot', 'right_hand']);
    const geo = JSON.parse(files.get('minecraft/kubejs/assets/faetouched/geo/entity/leshy.geo.json'))['minecraft:geometry'][0];
    const parent = new Map(geo.bones.map((b) => [b.name, b.parent]));
    // GeckoLib blends what the next clip names over the controller's 8 ticks and the rest back to rest over 5: a bone the
    // walk, jog or sprint moves and the idle does not name would leave the others behind when it stops
    const clips = JSON.parse(files.get('minecraft/kubejs/assets/faetouched/animations/entity/leshy.animation.json')).animations;
    const named = (name) => new Set(Object.entries(clips[name].bones).flatMap(([b, ch]) => Object.keys(ch).map((c) => `${b}'s ${c}`)));
    const idle = named('animation.leshy.idle'), moved = ['walk', 'jog', 'sprint'].map((p) => named(`animation.leshy.${p}`));
    for (const set of moved) for (const c of set) assert.ok(idle.has(c), `the idle does not name ${c}`);
    assert.strictEqual(new Set([...moved[2]].map((c) => c.split('\'')[0])).size, 28);
    // the leg-bending mod's file (Tendon, B-214) names bones of this model, each limb's a chain
    const tendon = JSON.parse(fs.readFileSync(path.join(__dirname, '..', 'minecraft/kubejs/assets/faetouched/tendon/leshy.json'), 'utf8'));
    for (const b of [tendon.top, ...tendon.lower]) assert.ok(parent.has(b), `no bone ${b}`);
    // it would pull the feet back to the ground it has just left: it must let go for both leaps, by the clips' real names
    assert.deepStrictEqual(tendon.off_during, ['animation.leshy.jump', 'animation.leshy.jump_stand', 'animation.leshy.climb_2', 'animation.leshy.climb_3']);
    for (const c of tendon.off_during) assert.ok(clips[c], `no clip ${c}`);
    for (const l of Object.values(tendon.limbs)) {
      assert.strictEqual(parent.get(l.bend), l.upper);
      assert.strictEqual(parent.get(l.end), l.bend);
    }
  });

  test('the Leshy\'s moves stand still on the ground while the creature goes its own way, and a wrong way is refused', () => {
    const dir = path.join(__dirname, '..', 'art', 'blockbench', 'mobs'), v2 = mobx.readBones(JSON.parse(fs.readFileSync(path.join(dir, 'leshy_v2.bbmodel'), 'utf8')));
    const spec = JSON.parse(fs.readFileSync(path.join(dir, 'leshy.mob.json'), 'utf8')), { moves, clips } = mobx.build('leshy');
    assert.deepStrictEqual(Object.keys(moves).sort(), ['carry', 'climb_2', 'climb_3', 'gore', 'grab', 'grab_miss', 'jump', 'jump_stand', 'land', 'land_feet', 'throw']);
    const faces = Object.fromEntries(spec.feet.map((f) => [f, paces.soleFace(f, v2)]));
    for (const m of Object.values(moves)) assert.strictEqual(Object.keys(clips[m.clip].bones).length, 28, `${m.clip} must name every bone the others move`);
    for (const [n, m] of Object.entries(moves).filter(([, q]) => !q.over)) {
      assert.ok(m.slidePx < 0.5 && m.lowPx > -2, `${n}: slides ${m.slidePx} px, its lowest box at ${m.lowPx}`);
      assert.strictEqual(m.way[0], 0);
      assert.ok(m.way.every((w, i) => !i || w >= m.way[i - 1]), `${n} goes back`);
      assert.strictEqual(m.way.length, Math.ceil(m.ticks) + 1);
      assert.strictEqual(clips[m.clip].loop, 'hold_on_last_frame');
      assert.strictEqual(Object.keys(clips[m.clip].bones).length, 28, `${n} must name every bone the others move`);
    }
    assert.ok(moves.jump.off > 0 && moves.jump.down === null && moves.land.down > 0 && moves.land.off === null);
    const src = spec.clips['animation.leshy.jump'].from[0], file = JSON.parse(fs.readFileSync(path.join(dir, src.path), 'utf8'));
    const way = { ...file, frames: file.clips[src.clip] }, jump = clips['animation.leshy.jump'];
    assert.deepStrictEqual(mobx.measureMove('jump', jump, way, v2, faces).faults, []);
    // the creature moved a quarter faster than the clip was cut for: its standing feet slide
    const fast = { ...way, path: way.path.map(([x, y, z]) => [x, y, z * 1.25]) };
    assert.ok(mobx.measureMove('jump', jump, fast, v2, faces).faults.some((f) => /slides/.test(f)));
    // a path that ends before its clip does, or goes sideways, would leave travel in the clip with nothing said
    const convert = (p) => convertGltfToGeckolib(path.join(dir, src.gltf), { bbmodel: path.join(dir, spec.model), startFrame: way.frames[0], endFrame: way.frames[1], rootPath: p });
    assert.throws(() => convert(way.path.slice(0, way.frames[1])), /needs frame/);
    assert.ok(convert(way.path.slice(0, way.frames[1] + 1)));
    const aside = path.join(tmp, 'aside');
    fs.mkdirSync(aside);
    for (const f of fs.readdirSync(dir).filter((n) => /^leshy(_v2|_idle|\.mob).*\.(glb|json|bbmodel)$/.test(n))) fs.copyFileSync(path.join(dir, f), path.join(aside, f));
    fs.writeFileSync(path.join(aside, src.path), JSON.stringify({ ...file, path: file.path.map(([, y, z], i) => [i * 0.1, y, z]) }));
    assert.throws(() => mobx.build('leshy', { dir: aside }), /goes sideways/);
    // a clip that sits a fifth of a block too low
    const low = { ...jump, bones: Object.fromEntries(Object.entries(jump.bones).map(([b, ch]) => [b, !['body', 'left_leg', 'right_leg'].includes(b) ? ch
      : { ...ch, position: Object.fromEntries(Object.entries(ch.position).map(([t, k]) => [t, { vector: [k.vector[0], k.vector[1] - 3.2, k.vector[2]] }])) }])) };
    assert.ok(mobx.measureMove('jump', low, way, v2, faces).faults.some((f) => /under the ground/.test(f)));
  });

  test('the gore runs on in the approved stride: hips and legs to the digit, standing hands in their place, and out into the loop', () => {
    const dir = path.join(__dirname, '..', 'art', 'blockbench', 'mobs'), v2 = mobx.readBones(JSON.parse(fs.readFileSync(path.join(dir, 'leshy_v2.bbmodel'), 'utf8')));
    const { moves, clips } = mobx.build('leshy'), run = clips['animation.leshy.sprint'], g = moves.gore, names = v2.map((b) => b.name);
    const { read } = paces.poser(v2, names, mobx.channelAt);
    assert.ok(g.pulledPx <= 1 && g.starts === 8 && g.marks.hook < g.marks.hook_end && g.marks.hook_end < g.ticks, JSON.stringify(g));
    const angle = (a, b) => { const [A, C] = [a, b].map(overlay.toMatrix); let t = 0; for (let i = 0; i < 3; i++) for (let j = 0; j < 3; j++) t += A[i][j] * C[i][j]; return Math.acos(Math.max(-1, Math.min(1, (t - 1) / 2))) * 180 / Math.PI; };
    let gored = 0;
    for (let k = 0; k < 8; k++) {
      const c = clips[`animation.leshy.gore${k ? `.${k}` : ''}`], frames = Math.round(c.animation_length * 30), own = (f) => read(run, ((k * 3 + f) % 24) / 30); // by whole frames: at the end of the loop its first frame, not its last, which differs by the seam
      assert.deepStrictEqual(Object.keys(c.bones).sort(), Object.keys(run.bones).sort(), 'it must name the bones the loop names');
      for (let f = 0; f <= frames; f++) {
        const p = read(c, f / 30), o = own(f);
        for (const b of ['body', 'left_leg', 'right_leg', 'left_shin', 'right_shin', 'left_foot', 'right_foot', 'left_toe', 'right_toe']) {
          assert.ok(angle(p[b][0], o[b][0]) < 0.3 && Math.max(...p[b][1].map((v, i) => Math.abs(v - o[b][1][i]))) < 0.1, `clip ${k}, frame ${f}: ${b} leaves the stride`);
        }
        const P = overlay.stand(v2, p), O = overlay.stand(v2, o);
        for (const h of ['left_hand', 'right_hand']) if (O[h].at[1] < 6) assert.ok(Math.hypot(...P[h].at.map((v, i) => v - O[h].at[i])) < 1, `clip ${k}, frame ${f}: ${h} is pulled from where it stands`);
        gored = Math.max(gored, angle(p.neck[0], o.neck[0]));
        if (f === frames) for (const b of names) assert.ok(angle(p[b][0], o[b][0]) < 0.5, `clip ${k} ends ${angle(p[b][0], o[b][0]).toFixed(1)} degrees off the stride in ${b}`);
      }
    }
    assert.ok(gored > 40, `the neck turns only ${gored.toFixed(0)} degrees: nothing is gored`);
  });

  test('the gore is seen coming: its head is down soon after it begins, and stays there until the blow', () => {
    const dir = path.join(__dirname, '..', 'art', 'blockbench', 'mobs'), v2 = mobx.readBones(JSON.parse(fs.readFileSync(path.join(dir, 'leshy_v2.bbmodel'), 'utf8')));
    const { moves, clips } = mobx.build('leshy'), run = clips['animation.leshy.sprint'], { read } = paces.poser(v2, v2.map((b) => b.name), mobx.channelAt);
    for (let k = 0; k < 8; k++) for (let t = 4; t <= moves.gore.marks.hook; t += 2) {
      const f = Math.round(t * 1.5), a = overlay.stand(v2, read(clips[`animation.leshy.gore${k ? `.${k}` : ''}`], f / 30)).head.turn, b = overlay.stand(v2, read(run, ((k * 3 + f) % 24) / 30)).head.turn;
      let same = 0;
      for (let i = 0; i < 3; i++) for (let j = 0; j < 3; j++) same += a[i][j] * b[i][j];
      const off = Math.acos(Math.max(-1, Math.min(1, (same - 1) / 2))) * 180 / Math.PI;
      assert.ok(off > 55, `clip ${k}, tick ${t}: its head is only ${off.toFixed(0)} degrees from where it runs with it`);
    }
  });

  test('a move is laid over a loop rightly: nothing changes nothing, an arm too short is told, and the trunk gives way for a hand that stands', () => {
    const dir = path.join(__dirname, '..', 'art', 'blockbench', 'mobs'), v2 = mobx.readBones(JSON.parse(fs.readFileSync(path.join(dir, 'leshy_v2.bbmodel'), 'utf8')));
    const o = JSON.parse(fs.readFileSync(path.join(dir, 'leshy.mob.json'), 'utf8')).clips['animation.leshy.gore'].over, run = mobx.build('leshy').clips['animation.leshy.sprint'];
    const { read } = paces.poser(v2, v2.map((b) => b.name), mobx.channelAt), loop = (f) => read(run, (f % 24) / 30);
    for (let f = 0; f < 24; f++) {
      const a = overlay.stand(v2, loop(f)), b = overlay.stand(v2, overlay.lay(v2, o, loop(f), loop(f), loop(f), 0).pose);
      for (const n of Object.keys(a)) assert.ok(Math.hypot(...a[n].at.map((v, i) => v - b[n].at[i])) < 1e-6, `frame ${f}: ${n} moves with nothing laid over it`);
    }
    // a chest thrown 40 degrees up for twelve frames, over the hands' standing
    const up = (pose, deg) => ({ ...pose, upper_body: [[pose.upper_body[0][0] + deg, ...pose.upper_body[0].slice(1)], pose.upper_body[1]] }), scene = (f) => (f >= 60 && f < 72 ? up(loop(f), -40) : loop(f));
    const bare = Array.from({ length: 12 }, (_, i) => 60 + i).map((f) => Math.max(0, ...Object.values(overlay.lay(v2, o, loop(f), loop(f), scene(f), 0).missed)));
    assert.ok(Math.max(...bare) > 3, 'the control is no strain on the arms');
    const { report } = overlay.layClip(v2, o, loop, scene, { loop: 24, plain: 0, from: 50, to: 90 });
    assert.ok(report.pulled <= 0.6 && report.share < 0.9, JSON.stringify(report));
    for (const r of [[10, 20, 30], [-80, 5, 170], [95, -40, -20]]) { const back = overlay.toMatrix(overlay.toAngles(overlay.toMatrix(r), r)), is = overlay.toMatrix(r); assert.ok(is.every((q, i) => q.every((v, j) => Math.abs(v - back[i][j]) < 1e-9))); }
  });

  console.log(`\n${passed} passed`);
} finally {
  fs.rmSync(tmp, { recursive: true, force: true });
}
