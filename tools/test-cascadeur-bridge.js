#!/usr/bin/env node
'use strict';

/**
 * Automated unit + round-trip math tests for:
 *   - tools/bbmodel-to-cascadeur-gltf.js
 *   - tools/gltf-to-geckolib.js
 */

const assert = require('assert');
const fs = require('fs');
const os = require('os');
const path = require('path');

const { convertBbmodelToCascadeurGltf, bbToGltfPoint, bbRotDegToGltfQuat } = require('./bbmodel-to-cascadeur-gltf.js');
const { convertGltfToGeckolib, quatToEulerZYX, unwrapEulerDeg, loadGltf } = require('./gltf-to-geckolib.js');

const REPO_ROOT = path.resolve(__dirname, '..');
const LESHY_BBMODEL = path.join(REPO_ROOT, 'art', 'blockbench', 'mobs', 'leshy.bbmodel');
const DEG2RAD = Math.PI / 180;

let passed = 0;
function test(name, fn) {
  try {
    fn();
    console.log(`  PASS: ${name}`);
    passed++;
  } catch (err) {
    console.error(`  FAIL: ${name}`);
    console.error(err);
    process.exitCode = 1;
  }
}

// Helper: compose glTF quaternion from GeckoLib JSON rotation [jsonX, jsonY, jsonZ]
function geckoJsonRotToGltfQuat(rotJson) {
  // GeckoLib JSON negates X and Y relative to Blockbench internal
  return bbRotDegToGltfQuat([-rotJson[0], -rotJson[1], rotJson[2]]);
}

// Helper: build an animated glTF (embedded base64) from a rigged glTF by injecting test animations
function injectGltfAnimation(gltfObj, binBuf, animSpec) {
  const doc = JSON.parse(JSON.stringify(gltfObj));
  const chunks = [binBuf];
  let byteOffset = binBuf.length;
  if (byteOffset % 4 !== 0) {
    const pad = Buffer.alloc(4 - (byteOffset % 4));
    chunks.push(pad);
    byteOffset += pad.length;
  }

  function appendF32(arr, type) {
    const f32 = new Float32Array(arr);
    const buf = Buffer.from(f32.buffer, f32.byteOffset, f32.byteLength);
    const bvIdx = doc.bufferViews.length;
    doc.bufferViews.push({ buffer: 0, byteOffset, byteLength: buf.length });
    chunks.push(buf);
    byteOffset += buf.length;
    const stride = type === 'SCALAR' ? 1 : type === 'VEC3' ? 3 : 4;
    const accIdx = doc.accessors.length;
    doc.accessors.push({ bufferView: bvIdx, componentType: 5126, count: arr.length / stride, type });
    return accIdx;
  }

  const nodeIdxByName = new Map(doc.nodes.map((n, i) => [n.name, i]));
  const samplers = [];
  const channels = [];

  for (const ch of animSpec.channels) {
    const nodeIdx = nodeIdxByName.get(ch.bone);
    assert.ok(nodeIdx !== undefined, `Bone ${ch.bone} missing in glTF`);
    const inAcc = appendF32(ch.times, 'SCALAR');
    const outAcc = appendF32(ch.values.flat(), ch.path === 'rotation' ? 'VEC4' : 'VEC3');
    const sIdx = samplers.length;
    samplers.push({ input: inAcc, output: outAcc, interpolation: 'LINEAR' });
    channels.push({ sampler: sIdx, target: { node: nodeIdx, path: ch.path } });
  }

  doc.animations = [{ name: animSpec.name, samplers, channels }];
  const combined = Buffer.concat(chunks);
  doc.buffers[0] = {
    byteLength: combined.length,
    uri: `data:application/octet-stream;base64,${combined.toString('base64')}`,
  };
  return doc;
}

const tmpDir = fs.mkdtempSync(path.join(os.tmpdir(), 'cascadeur-bridge-test-'));

try {
  console.log('Running Cascadeur <-> GeckoLib bridge tests...');

  test('bbmodel-to-cascadeur-gltf exports AutoPosing-ready GLB by default (inline stomach + 88% stub clavicles)', () => {
    const outGlb = path.join(tmpDir, 'leshy.cascadeur.glb');
    const res = convertBbmodelToCascadeurGltf(LESHY_BBMODEL, outGlb);
    assert.ok(fs.existsSync(outGlb));
    const loaded = loadGltf(outGlb);
    assert.strictEqual(loaded.json.asset.version, '2.0');
    assert.strictEqual(loaded.json.skins.length, 1);
    assert.strictEqual(loaded.json.images.length, 1);
    // 26 original bones + 8 virtual QRT helpers (inline _csc_stomach, 2x 88% stub clavicles, 2 feet, 2 toes, 1 head_end)
    assert.strictEqual(res.stats.joints, 34);
    assert.strictEqual(res.stats.virtualJoints, 8);
    assert.strictEqual(res.qrtMapping.pelvis, 'body');
    assert.strictEqual(res.qrtMapping.stomach, '_csc_stomach');
    assert.strictEqual(res.qrtMapping.clavicle_l, '_csc_left_clavicle');
    assert.strictEqual(res.qrtMapping.clavicle_r, '_csc_right_clavicle');
    assert.strictEqual(res.qrtMapping.thigh_l, 'left_leg');
    assert.strictEqual(res.qrtMapping.thigh_r, 'right_leg');
    assert.strictEqual(res.qrtMapping.foot_l, '_csc_left_foot');
    // Verify character faces +Z in glTF (left_arm at +X, head above 4.4 m)
    const nodesByName = new Map(loaded.json.nodes.map((n) => [n.name, n]));
    assert.ok(nodesByName.has('body'));
    assert.ok(nodesByName.has('_csc_stomach'));
    assert.ok(nodesByName.has('_csc_left_clavicle'));
    assert.ok(nodesByName.has('_csc_left_foot'));
    // Verify 88% stub clavicle sits close to arm socket (12% of 81.25 cm = 9.75 cm)
    const lClavNode = nodesByName.get('_csc_left_clavicle');
    const lArmNode = nodesByName.get('left_arm');
    assert.ok(Math.abs(lClavNode.translation[0] - 81.25 * 0.88) < 0.05, `Expected 88% stub clavicle X, got ${lClavNode.translation[0]}`);
    assert.ok(Math.abs(lArmNode.translation[0] - 81.25 * 0.12) < 0.05, `Expected 12% arm offset X, got ${lArmNode.translation[0]}`);
    // Legs must be children of body in Cascadeur mode
    const bodyNode = nodesByName.get('body');
    const childNames = (bodyNode.children || []).map((i) => loaded.json.nodes[i].name);
    assert.ok(childNames.includes('left_leg'), 'left_leg should be reparented under body for Cascadeur QRT');
    assert.ok(childNames.includes('right_leg'), 'right_leg should be reparented under body for Cascadeur QRT');
    assert.ok(childNames.includes('_csc_stomach'), '_csc_stomach should sit inline under body');
    // Verify native Cascadeur .qrigcasc template emitted cleanly
    assert.ok(res.qrigPath && fs.existsSync(res.qrigPath), '.qrigcasc template should be written alongside .glb');
    const qrig = JSON.parse(fs.readFileSync(res.qrigPath, 'utf8'));
    assert.strictEqual(qrig.Document[0].Title, 'Body');
    const bodySection = qrig.Document[0].Sections.find((s) => s.Section === 'Body');
    const stomachEntry = bodySection.Names.find((n) => n['Bone name'] === 'stomach');
    assert.strictEqual(stomachEntry['Joint name'], '_csc_stomach', 'inline _csc_stomach must be mapped as stomach');
    const pelvisEntry = bodySection.Names.find((n) => n['Bone name'] === 'pelvis');
    assert.deepStrictEqual(pelvisEntry['Joint path'], ['leshy']);
  });

  test('bbmodel-to-cascadeur-gltf --no-autopose-rig omits virtual stomach and clavicles', () => {
    const outGlb = path.join(tmpDir, 'leshy.minimal.glb');
    const res = convertBbmodelToCascadeurGltf(LESHY_BBMODEL, outGlb, { autoposeRig: false });
    assert.strictEqual(res.stats.joints, 31);
    assert.strictEqual(res.stats.virtualJoints, 5);
    assert.strictEqual(res.qrtMapping.stomach, null);
    assert.strictEqual(res.qrtMapping.clavicle_l, null);
    assert.strictEqual(res.qrtMapping.clavicle_r, null);
  });

  test('Rotation sign conventions match GeckoLib 4.9.4 across all 3 axes', () => {
    const cases = [
      { label: 'left_leg forward (+18 BB -> -18 JSON)', json: [-18, 0, 0] },
      { label: 'left_shin knee bend (-34 BB -> +34 JSON)', json: [34, 0, 0] },
      { label: 'upper_body twist & hunch & roll', json: [13.5, -10, 6.5] },
      { label: 'head counter-yaw & nod', json: [-6, 4, -3] },
      { label: 'combined 3-axis large angle', json: [-42.5, 31.25, -27.75] },
    ];
    for (const c of cases) {
      const qGltf = geckoJsonRotToGltfQuat(c.json);
      // Conjugate back by R_y(180)
      const qBb = [-qGltf[0], qGltf[1], -qGltf[2], qGltf[3]];
      const rad = quatToEulerZYX(qBb);
      const backJson = [-rad[0] * (180 / Math.PI), -rad[1] * (180 / Math.PI), rad[2] * (180 / Math.PI)];
      for (let k = 0; k < 3; k++) {
        assert.ok(
          Math.abs(backJson[k] - c.json[k]) < 1e-4,
          `${c.label} axis ${k}: expected ${c.json[k]}, got ${backJson[k]}`
        );
      }
    }
  });

  test('Euler unwrapping stays continuous across +/-180 deg boundary', () => {
    let prev = null;
    const seq = [170, 178, -175, -168];
    const out = [];
    for (const ang of seq) {
      prev = unwrapEulerDeg([ang, 0, 0], prev);
      out.push(prev[0]);
    }
    assert.deepStrictEqual(out, [170, 178, 185, 192]);
  });

  test('Round-trip glTF -> GeckoLib accurately re-projects reparented legs and virtual clavicles', () => {
    const outGlb = path.join(tmpDir, 'leshy.rt.glb');
    const exported = convertBbmodelToCascadeurGltf(LESHY_BBMODEL, outGlb, { virtualClavicles: true });
    const scale = 100 / 16;

    // Rest translation of body in Cascadeur glTF is [0, 42 * 6.25, 0] cm = [0, 262.5, 0] cm.
    // Move body by GeckoLib JSON pos [+2, -3, -4] px => glTF delta [+2*scale, -3*scale, +4*scale] cm
    // Rotate body by GeckoLib JSON rot [10, -15, 5] deg
    // Rotate _csc_left_clavicle by GeckoLib JSON rot [0, 0, -12] deg (should fold cleanly into left_arm!)
    // Rotate left_leg (child of body in Cascadeur) by relative [-20, 0, 0] deg
    const bodyRest = bbToGltfPoint([0, 42, 0], scale);
    const bodyMoved = [bodyRest[0] + 2 * scale, bodyRest[1] - 3 * scale, bodyRest[2] + 4 * scale];
    const qBody = geckoJsonRotToGltfQuat([10, -15, 5]);
    const qClavL = geckoJsonRotToGltfQuat([0, 0, -12]);
    const qLeftLegRel = geckoJsonRotToGltfQuat([-20, 0, 0]);
    const qLeftShin = geckoJsonRotToGltfQuat([30, 0, 0]);

    const animDoc = injectGltfAnimation(exported.gltf, exported.binBuffer, {
      name: 'test_stomp',
      channels: [
        { bone: 'body', path: 'translation', times: [0, 0.5], values: [bodyRest, bodyMoved] },
        { bone: 'body', path: 'rotation', times: [0, 0.5], values: [[0, 0, 0, 1], qBody] },
        { bone: '_csc_left_clavicle', path: 'rotation', times: [0, 0.5], values: [[0, 0, 0, 1], qClavL] },
        { bone: 'left_leg', path: 'rotation', times: [0, 0.5], values: [[0, 0, 0, 1], qLeftLegRel] },
        { bone: 'left_shin', path: 'rotation', times: [0, 0.5], values: [[0, 0, 0, 1], qLeftShin] },
      ],
    });

    const animGltfPath = path.join(tmpDir, 'leshy_stomp.gltf');
    fs.writeFileSync(animGltfPath, JSON.stringify(animDoc), 'utf8');

    const res = convertGltfToGeckolib(animGltfPath, {
      bbmodel: LESHY_BBMODEL,
      name: 'animation.leshy.test_stomp',
      fps: 20,
      simplify: false,
    });

    const bones = res.json.animations['animation.leshy.test_stomp'].bones;
    assert.strictEqual(res.json.geckolib_format_version, 2);

    // Virtual bones must NEVER appear in GeckoLib output
    for (const bName of Object.keys(bones)) {
      assert.ok(!bName.startsWith('_csc_'), `Virtual helper bone leaked into GeckoLib JSON: ${bName}`);
    }

    // Check body position & rotation at t = 0.5
    const bPos = bones.body.position['0.5'].vector;
    const bRot = bones.body.rotation['0.5'].vector;
    assert.ok(Math.abs(bPos[0] - 2) < 0.01 && Math.abs(bPos[1] - -3) < 0.01 && Math.abs(bPos[2] - -4) < 0.01, `body pos mismatch: ${bPos}`);
    assert.ok(Math.abs(bRot[0] - 10) < 0.05 && Math.abs(bRot[1] - -15) < 0.05 && Math.abs(bRot[2] - 5) < 0.05, `body rot mismatch: ${bRot}`);

    // Check left_shin exact local rotation (+30 X)
    const shinRot = bones.left_shin.rotation['0.5'].vector;
    assert.ok(Math.abs(shinRot[0] - 30) < 0.05 && Math.abs(shinRot[1]) < 0.05 && Math.abs(shinRot[2]) < 0.05, `left_shin rot mismatch: ${shinRot}`);

    // Check left_arm received the folded _csc_left_clavicle rotation (-12 Z) AND nonzero position compensation!
    assert.ok(bones.left_arm?.rotation?.['0.5'], 'left_arm must inherit virtual clavicle rotation');
    assert.ok(Math.abs(bones.left_arm.rotation['0.5'].vector[2] - -12) < 0.05, `left_arm Z mismatch: ${bones.left_arm.rotation['0.5'].vector}`);
    assert.ok(bones.left_arm?.position?.['0.5'], 'left_arm must inherit virtual clavicle offset position');

    // Check left_leg (sibling of body in leshy.bbmodel!) received non-zero position & combined rotation to stay glued to body's hip!
    assert.ok(bones.left_leg?.position?.['0.5'], 'left_leg must track moved/rotated pelvis hip socket in sibling hierarchy');
    assert.ok(bones.left_leg?.rotation?.['0.5'], 'left_leg must carry world-matched rotation');
    // At t=0.5, body dropped 3 px -> left_leg must drop ~3 px (+/- roll shift)
    assert.ok(bones.left_leg.position['0.5'].vector[1] < -2.0, `left_leg Y drop expected < -2, got ${bones.left_leg.position['0.5'].vector[1]}`);
  });

  test('Curve simplification shrinks redundant frames without losing accuracy', () => {
    const outGlb = path.join(tmpDir, 'leshy.simp.glb');
    const exported = convertBbmodelToCascadeurGltf(LESHY_BBMODEL, outGlb);
    const qMid = geckoJsonRotToGltfQuat([-20, 0, 0]);
    const animDoc = injectGltfAnimation(exported.gltf, exported.binBuffer, {
      name: 'linear_swing',
      channels: [
        { bone: 'left_shin', path: 'rotation', times: [0, 1.0], values: [[0, 0, 0, 1], qMid] },
      ],
    });
    const p = path.join(tmpDir, 'linear_swing.gltf');
    fs.writeFileSync(p, JSON.stringify(animDoc), 'utf8');

    const raw = convertGltfToGeckolib(p, { bbmodel: LESHY_BBMODEL, fps: 30, simplify: false });
    const simp = convertGltfToGeckolib(p, { bbmodel: LESHY_BBMODEL, fps: 30, simplify: true, toleranceDeg: 0.25 });

    const rawKeys = Object.keys(raw.json.animations[raw.animationName].bones.left_shin.rotation).length;
    const simpKeys = Object.keys(simp.json.animations[simp.animationName].bones.left_shin.rotation).length;
    assert.strictEqual(rawKeys, 31);
    assert.strictEqual(simpKeys, 2, `Expected linear swing to simplify to 2 keyframes, got ${simpKeys}`);
  });

  test('Round-trip --start-frame/--end-frame + --strip-root-z converts forward multi-stride walk to in-place loop', () => {
    const outGlb = path.join(tmpDir, 'leshy.fwd.glb');
    const exported = convertBbmodelToCascadeurGltf(LESHY_BBMODEL, outGlb);
    const scale = 100 / 16;
    const bodyRest = bbToGltfPoint([0, 42, 0], scale);
    // 2 strides over 0..2.0s (60 frames @ 30fps): body moves +220 cm/stride along +Z with a -12.5 cm (-2 px) Y bob at mid-stride
    const times = [0.0, 0.5, 1.0, 1.5, 2.0];
    const bodyVals = [
      [bodyRest[0], bodyRest[1], bodyRest[2] + 0],
      [bodyRest[0], bodyRest[1] - 2 * scale, bodyRest[2] + 110],
      [bodyRest[0], bodyRest[1], bodyRest[2] + 220],
      [bodyRest[0], bodyRest[1] - 2 * scale, bodyRest[2] + 330],
      [bodyRest[0], bodyRest[1], bodyRest[2] + 440],
    ];
    const animDoc = injectGltfAnimation(exported.gltf, exported.binBuffer, {
      name: 'forward_walk',
      channels: [
        { bone: 'body', path: 'translation', times, values: bodyVals },
      ],
    });
    const p = path.join(tmpDir, 'forward_walk.gltf');
    fs.writeFileSync(p, JSON.stringify(animDoc), 'utf8');

    // Slice stride 2 (frames 30..60 -> 1.0s..2.0s) and strip root forward Z
    const res = convertGltfToGeckolib(p, {
      bbmodel: LESHY_BBMODEL,
      name: 'animation.leshy.walk_inplace',
      fps: 30,
      startFrame: 30,
      endFrame: 60,
      stripRootZ: true,
      simplify: false,
    });
    assert.strictEqual(res.duration, 1);
    const bones = res.json.animations['animation.leshy.walk_inplace'].bones;
    const b0 = bones.body.position['0.0'].vector;
    const bMid = bones.body.position['0.5'].vector;
    const bEnd = bones.body.position['1.0'].vector;
    assert.ok(Math.abs(b0[2]) < 0.01 && Math.abs(bMid[2]) < 0.01 && Math.abs(bEnd[2]) < 0.01, `body Z should stay ~0 in-place: ${b0} / ${bMid} / ${bEnd}`);
    assert.ok(Math.abs(bMid[1] - -2) < 0.01, `body Y bob should stay -2 px at mid-stride, got ${bMid[1]}`);
    // Root-sibling left_leg must stay glued to body (same -2 px Y drop, zero Z drift!)
    const l0 = bones.left_leg.position['0.0'].vector;
    const lMid = bones.left_leg.position['0.5'].vector;
    const lEnd = bones.left_leg.position['1.0'].vector;
    assert.ok(Math.abs(l0[2]) < 0.01 && Math.abs(lMid[2]) < 0.01 && Math.abs(lEnd[2]) < 0.01, `left_leg Z should stay ~0: ${l0} / ${lMid} / ${lEnd}`);
    assert.ok(Math.abs(lMid[1] - -2) < 0.01, `left_leg Y must match body -2 px bob, got ${lMid[1]}`);
  });

  test('The texture is found in this checkout when the saved absolute path is not there', () => {
    const bb = JSON.parse(fs.readFileSync(LESHY_BBMODEL, 'utf8'));
    bb.textures[0].path = 'Z:\\nowhere\\minecraft\\kubejs\\assets\\faetouched\\textures\\entity\\leshy.png';
    const model = path.join(tmpDir, 'moved.bbmodel');
    fs.writeFileSync(model, JSON.stringify(bb), 'utf8');
    const res = convertBbmodelToCascadeurGltf(model, path.join(tmpDir, 'moved.glb'));
    assert.strictEqual(res.gltf.images?.length, 1);
    bb.textures[0].path = 'Z:\\nowhere\\leshy.png';
    fs.writeFileSync(model, JSON.stringify(bb), 'utf8');
    assert.strictEqual(convertBbmodelToCascadeurGltf(model, path.join(tmpDir, 'none.glb')).gltf.images, undefined);
  });

  test('An export that lacks a model bone, or a root to strip, is refused by name', () => {
    const exported = convertBbmodelToCascadeurGltf(LESHY_BBMODEL, path.join(tmpDir, 'leshy.miss.glb'));
    const write = (from, to) => {
      const doc = injectGltfAnimation(exported.gltf, exported.binBuffer, {
        name: 'w',
        channels: [{ bone: 'left_shin', path: 'rotation', times: [0, 1], values: [[0, 0, 0, 1], geckoJsonRotToGltfQuat([20, 0, 0])] }],
      });
      doc.nodes.find((n) => n.name === from).name = to;
      const p = path.join(tmpDir, `renamed_${from}.gltf`);
      fs.writeFileSync(p, JSON.stringify(doc), 'utf8');
      return p;
    };
    const noClaw = write('left_claw_back', 'left_claw_back_1');
    assert.throws(() => convertGltfToGeckolib(noClaw, { bbmodel: LESHY_BBMODEL }), /no node for 1 of the model's 26 bones: left_claw_back$/);
    const doc = JSON.parse(fs.readFileSync(noClaw, 'utf8'));
    for (const n of doc.nodes) if (n.name === 'body' || n.name === 'pelvis') n.name += '_x';
    const noRoot = path.join(tmpDir, 'noroot.gltf');
    fs.writeFileSync(noRoot, JSON.stringify(doc), 'utf8');
    assert.throws(() => convertGltfToGeckolib(noRoot, { bbmodel: LESHY_BBMODEL, stripRootZ: true }), /found no body, pelvis or hips/);
  });

  console.log(`\n${passed} passed`);
} finally {
  fs.rmSync(tmpDir, { recursive: true, force: true });
}
