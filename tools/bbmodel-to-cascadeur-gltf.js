#!/usr/bin/env node
'use strict';

/**
 * bbmodel-to-cascadeur-gltf.js
 *
 * Converts a Blockbench GeckoLib/Bedrock .bbmodel directly into a skinned glTF 2.0
 * (.glb or .gltf) tailored for Cascadeur (Option A pipeline):
 *   - Rotates 180 deg around Y (Blockbench -Z forward -> Cascadeur/glTF +Z forward,
 *     proper determinant +1 rotation with zero winding inversion).
 *   - Scales pixels -> Cascadeur centimeters (100/16 = 6.25 cm/px, i.e., 1 block = 1 meter
 *     in Cascadeur's native cm coordinate system) so AutoPhysics gravity matches entity size.
 *   - Skins every visible cube rigidly (weight 1.0) to its owning bone joint, preserving
 *     box/per-face UVs and embedding the linked PNG texture with NEAREST filtering.
 *   - In default --rig-mode cascadeur:
 *       * Reparents root-sibling legs (left_leg/right_leg) under pelvis/body so
 *         Cascadeur's Quick Rigging Tool (QRT) sees a single connected humanoid hip.
 *       * By default (--autopose-rig, opt-out with --no-autopose-rig), inserts an
 *         inline virtual stomach (_csc_stomach between pelvis and chest) and short
 *         88%-width stub clavicles (_csc_left_clavicle/_csc_right_clavicle) right
 *         beside the shoulder sockets so Cascadeur's neural AutoPosing solver works
 *         while keeping blocky shoulders within <3 cm of the chest socket. Pass
 *         --no-autopose-rig for minimal clavicle-free Chibi-style export.
 *       * Inserts lightweight virtual foot/toe/head-tip helpers (_csc_left_foot,
 *         _csc_right_foot, _csc_left_toe, _csc_right_toe, _csc_head_end) where missing. A model
 *         with feet of its own (left_foot, right_foot) keeps them, and gets the toes and a heel marker.
 *       * Stores the original .bbmodel hierarchy in glTF extras.faetouched so
 *         tools/gltf-to-geckolib.js re-projects Cascadeur motion cleanly back onto
 *         the untouched .bbmodel skeleton.
 *
 * Usage:
 *   node tools/bbmodel-to-cascadeur-gltf.js <input.bbmodel> [output.glb|.gltf]
 *     [--scale 6.25] [--rig-mode cascadeur|exact] [--no-autopose-rig]
 *     [--clavicle-ratio 0.88] [--texture <path.png>]
 */

const fs = require('fs');
const path = require('path');

const DEG2RAD = Math.PI / 180;

function parseArgs(argv) {
  const opts = {
    input: null,
    output: null,
    scale: 100 / 16,
    rigMode: 'cascadeur',
    autoposeRig: true,
    virtualClavicles: false,
    clavicleRatio: 0.88,
    texturePath: null,
  };
  const positional = [];
  for (let i = 0; i < argv.length; i++) {
    const a = argv[i];
    if (a === '--scale' && i + 1 < argv.length) {
      opts.scale = Number(argv[++i]);
    } else if (a === '--rig-mode' && i + 1 < argv.length) {
      opts.rigMode = argv[++i];
    } else if (a === '--autopose-rig') {
      opts.autoposeRig = true;
    } else if (a === '--no-autopose-rig') {
      opts.autoposeRig = false;
    } else if (a === '--virtual-clavicles') {
      opts.virtualClavicles = true;
    } else if (a === '--clavicle-ratio' && i + 1 < argv.length) {
      opts.clavicleRatio = Number(argv[++i]);
    } else if (a === '--texture' && i + 1 < argv.length) {
      opts.texturePath = argv[++i];
    } else if (a === '-h' || a === '--help') {
      opts.help = true;
    } else if (!a.startsWith('--')) {
      positional.push(a);
    } else {
      throw new Error(`Unknown option: ${a}`);
    }
  }
  opts.input = positional[0] || null;
  opts.output = positional[1] || null;
  if (!['cascadeur', 'exact'].includes(opts.rigMode)) {
    throw new Error(`Invalid --rig-mode "${opts.rigMode}" (expected "cascadeur" or "exact")`);
  }
  return opts;
}

// Blockbench point [x, y, z] -> glTF/Cascadeur point (R_y(180) + scale)
function bbToGltfPoint(p, scale) {
  return [-p[0] * scale, p[1] * scale, -p[2] * scale];
}

// Apply Blockbench intrinsic ZYX Euler rotation (in degrees) around an origin
function rotatePointZYX(p, origin, rotDeg) {
  if (!rotDeg || (rotDeg[0] === 0 && rotDeg[1] === 0 && rotDeg[2] === 0)) {
    return [p[0], p[1], p[2]];
  }
  let x = p[0] - origin[0];
  let y = p[1] - origin[1];
  let z = p[2] - origin[2];

  // Blockbench/Three.js default ZYX order (apply X, then Y, then Z on vector)
  const rx = rotDeg[0] * DEG2RAD;
  const ry = rotDeg[1] * DEG2RAD;
  const rz = rotDeg[2] * DEG2RAD;

  if (rx !== 0) {
    const c = Math.cos(rx), s = Math.sin(rx);
    const ny = y * c - z * s;
    const nz = y * s + z * c;
    y = ny; z = nz;
  }
  if (ry !== 0) {
    const c = Math.cos(ry), s = Math.sin(ry);
    const nx = x * c + z * s;
    const nz = -x * s + z * c;
    x = nx; z = nz;
  }
  if (rz !== 0) {
    const c = Math.cos(rz), s = Math.sin(rz);
    const nx = x * c - y * s;
    const ny = x * s + y * c;
    x = nx; y = ny;
  }
  return [x + origin[0], y + origin[1], z + origin[2]];
}

// Compute quaternion for R_z(rz) * R_y(ry) * R_x(rx) in Blockbench space, then conjugate by R_y(180)
function bbRotDegToGltfQuat(rotDeg) {
  const rx = (rotDeg?.[0] || 0) * DEG2RAD * 0.5;
  const ry = (rotDeg?.[1] || 0) * DEG2RAD * 0.5;
  const rz = (rotDeg?.[2] || 0) * DEG2RAD * 0.5;
  const cx = Math.cos(rx), sx = Math.sin(rx);
  const cy = Math.cos(ry), sy = Math.sin(ry);
  const cz = Math.cos(rz), sz = Math.sin(rz);

  // q_bb = qz * qy * qx
  const qx = sx * cy * cz - cx * sy * sz;
  const qy = cx * sy * cz + sx * cy * sz;
  const qz = cx * cy * sz - sx * sy * cz;
  const qw = cx * cy * cz + sx * sy * sz;

  // Conjugate by R_y(180): (-qx, +qy, -qz, qw)
  return [-qx, qy, -qz, qw];
}

function readPngDimensions(buf) {
  if (buf.length < 24 || buf.readUInt32BE(0) !== 0x89504e47) return null;
  return { width: buf.readUInt32BE(16), height: buf.readUInt32BE(20) };
}

function resolveTextureBuffer(bb, bbmodelPath, overridePath) {
  if (overridePath) {
    const resolved = path.resolve(overridePath);
    if (!fs.existsSync(resolved)) throw new Error(`Texture override not found: ${resolved}`);
    return { buffer: fs.readFileSync(resolved), path: resolved, name: path.basename(resolved) };
  }
  const tex = (bb.textures || [])[0];
  if (!tex) return null;
  if (tex.source && tex.source.startsWith('data:image/png;base64,')) {
    return {
      buffer: Buffer.from(tex.source.slice('data:image/png;base64,'.length), 'base64'),
      path: null,
      name: tex.name || 'texture.png',
    };
  }
  const candidates = [];
  // Blockbench stores the link as an absolute path on the machine that saved it. The same
  // file inside this checkout comes first, so a clone or a task folder uses its own copy.
  const inPack = /(minecraft[/\\]kubejs[/\\]assets[/\\].+)$/.exec(tex.path || '');
  if (inPack) candidates.push(path.join(__dirname, '..', ...inPack[1].split(/[/\\]/)));
  if (tex.path) candidates.push(tex.path);
  if (tex.relative_path) candidates.push(path.resolve(path.dirname(bbmodelPath), tex.relative_path));
  for (const c of candidates) {
    if (c && fs.existsSync(c)) {
      return { buffer: fs.readFileSync(c), path: c, name: tex.name || path.basename(c) };
    }
  }
  return null;
}

function parseBbmodelHierarchy(bb) {
  const groupById = new Map((bb.groups || []).map((g) => [g.uuid, g]));
  const elemById = new Map((bb.elements || []).map((e) => [e.uuid, e]));

  const bones = [];
  const boneByName = new Map();
  const rootBones = [];

  function walk(nodes, parentBone) {
    for (const node of nodes || []) {
      if (typeof node === 'string') {
        const el = elemById.get(node);
        if (el && parentBone && el.export !== false && el.visibility !== false) {
          parentBone.elements.push(el);
        }
        continue;
      }
      const g = groupById.get(node.uuid) || node;
      if (g.export === false || g.visibility === false) continue;
      const bone = {
        name: g.name,
        uuid: g.uuid,
        originBb: (g.origin || [0, 0, 0]).slice(0, 3),
        rotationBb: (g.rotation || [0, 0, 0]).slice(0, 3),
        originalParent: parentBone ? parentBone.name : null,
        parent: parentBone ? parentBone.name : null,
        children: [],
        elements: [],
        virtual: false,
      };
      bones.push(bone);
      boneByName.set(bone.name, bone);
      if (parentBone) {
        parentBone.children.push(bone);
      } else {
        rootBones.push(bone);
      }
      walk(node.children || [], bone);
    }
  }

  walk(bb.outliner || [], null);
  return { bones, boneByName, rootBones };
}

function computeSubtreeBoundsBb(bone) {
  let minX = Infinity, minY = Infinity, minZ = Infinity;
  let maxX = -Infinity, maxY = -Infinity, maxZ = -Infinity;
  function visit(b) {
    for (const el of b.elements) {
      if (el.type && el.type !== 'cube') continue;
      const inf = el.inflate || 0;
      const f = el.from, t = el.to;
      const corners = [
        [f[0] - inf, f[1] - inf, f[2] - inf],
        [t[0] + inf, f[1] - inf, f[2] - inf],
        [f[0] - inf, t[1] + inf, f[2] - inf],
        [t[0] + inf, t[1] + inf, f[2] - inf],
        [f[0] - inf, f[1] - inf, t[2] + inf],
        [t[0] + inf, f[1] - inf, t[2] + inf],
        [f[0] - inf, t[1] + inf, t[2] + inf],
        [t[0] + inf, t[1] + inf, t[2] + inf],
      ];
      for (const c of corners) {
        const r = rotatePointZYX(c, el.origin || [0, 0, 0], el.rotation);
        if (r[0] < minX) minX = r[0];
        if (r[1] < minY) minY = r[1];
        if (r[2] < minZ) minZ = r[2];
        if (r[0] > maxX) maxX = r[0];
        if (r[1] > maxY) maxY = r[1];
        if (r[2] > maxZ) maxZ = r[2];
      }
    }
    for (const ch of b.children) visit(ch);
  }
  visit(bone);
  if (!Number.isFinite(minX)) return null;
  return { min: [minX, minY, minZ], max: [maxX, maxY, maxZ] };
}

function findBone(boneByName, candidates) {
  for (const name of candidates) {
    if (boneByName.has(name)) return boneByName.get(name);
  }
  // Case-insensitive fallback
  const lower = new Map([...boneByName.entries()].map(([k, v]) => [k.toLowerCase(), v]));
  for (const name of candidates) {
    if (lower.has(name.toLowerCase())) return lower.get(name.toLowerCase());
  }
  return null;
}

function reparentBone(bone, newParent, boneByName, rootBones) {
  if (!bone || !newParent || bone.parent === newParent.name) return;
  if (bone.parent) {
    const oldParent = boneByName.get(bone.parent);
    if (oldParent) {
      oldParent.children = oldParent.children.filter((c) => c !== bone);
    }
  } else {
    const idx = rootBones.indexOf(bone);
    if (idx >= 0) rootBones.splice(idx, 1);
  }
  bone.parent = newParent.name;
  newParent.children.push(bone);
}

function insertVirtualParent(child, virtualName, originBb, bones, boneByName, rootBones) {
  if (boneByName.has(virtualName)) return boneByName.get(virtualName);
  const oldParent = child.parent ? boneByName.get(child.parent) : null;
  const vBone = {
    name: virtualName,
    uuid: null,
    originBb: originBb.slice(0, 3),
    rotationBb: [0, 0, 0],
    originalParent: null,
    parent: oldParent ? oldParent.name : null,
    children: [child],
    elements: [],
    virtual: true,
  };
  if (oldParent) {
    const idx = oldParent.children.indexOf(child);
    if (idx >= 0) oldParent.children[idx] = vBone;
    else oldParent.children.push(vBone);
  } else {
    const idx = rootBones.indexOf(child);
    if (idx >= 0) rootBones[idx] = vBone;
    else rootBones.push(vBone);
  }
  child.parent = vBone.name;
  bones.push(vBone);
  boneByName.set(vBone.name, vBone);
  return vBone;
}

function addVirtualChild(parent, virtualName, originBb, bones, boneByName) {
  if (!parent || boneByName.has(virtualName)) return boneByName.get(virtualName) || null;
  const vBone = {
    name: virtualName,
    uuid: null,
    originBb: originBb.slice(0, 3),
    rotationBb: [0, 0, 0],
    originalParent: null,
    parent: parent.name,
    children: [],
    elements: [],
    virtual: true,
  };
  parent.children.push(vBone);
  bones.push(vBone);
  boneByName.set(vBone.name, vBone);
  return vBone;
}

function prepareCascadeurRig(hierarchy, opts = {}) {
  const { bones, boneByName, rootBones } = hierarchy;
  const pelvis = findBone(boneByName, ['pelvis', 'hips', 'body']);
  const chest = findBone(boneByName, ['upper_body', 'chest', 'torso', 'spine', 'body']);
  const neck = findBone(boneByName, ['neck']);
  const head = findBone(boneByName, ['head']);

  const leftLeg = findBone(boneByName, ['left_leg', 'leg_left', 'thigh_l', 'left_thigh']);
  const rightLeg = findBone(boneByName, ['right_leg', 'leg_right', 'thigh_r', 'right_thigh']);
  const leftShin = findBone(boneByName, ['left_shin', 'shin_left', 'calf_l', 'left_calf', 'left_lower_leg']);
  const rightShin = findBone(boneByName, ['right_shin', 'shin_right', 'calf_r', 'right_calf', 'right_lower_leg']);
  let leftFoot = findBone(boneByName, ['left_foot', 'foot_left', 'foot_l']);
  let rightFoot = findBone(boneByName, ['right_foot', 'foot_right', 'foot_r']);
  let leftToe = findBone(boneByName, ['left_toe', 'toe_left', 'toe_l']);
  let rightToe = findBone(boneByName, ['right_toe', 'toe_right', 'toe_r']);

  const leftArm = findBone(boneByName, ['left_arm', 'arm_left', 'upper_arm_l', 'left_upper_arm']);
  const rightArm = findBone(boneByName, ['right_arm', 'arm_right', 'upper_arm_r', 'right_upper_arm']);
  const leftForearm = findBone(boneByName, ['left_forearm', 'forearm_left', 'lower_arm_l', 'left_lower_arm']);
  const rightForearm = findBone(boneByName, ['right_forearm', 'forearm_right', 'lower_arm_r', 'right_lower_arm']);
  const leftHand = findBone(boneByName, ['left_hand', 'hand_left', 'hand_l']);
  const rightHand = findBone(boneByName, ['right_hand', 'hand_right', 'hand_r']);
  let leftClavicle = findBone(boneByName, ['left_clavicle', 'clavicle_l', 'left_shoulder']);
  let rightClavicle = findBone(boneByName, ['right_clavicle', 'clavicle_r', 'right_shoulder']);

  // 1. Ensure legs are children of pelvis (or body) so Cascadeur QRT sees a unified hip root.
  // The topmost of these, so the rig's hip carries everything below it.
  const hips = ['body', 'pelvis', 'hips'].map((n) => findBone(boneByName, [n])).filter(Boolean);
  const isUnder = (b, top) => { for (let p = b.parent; p; p = boneByName.get(p).parent) if (p === top.name) return true; return false; };
  const hipAnchor = hips.find((h) => !hips.some((o) => isUnder(h, o))) || null;
  if (hipAnchor) {
    if (leftLeg && leftLeg.parent !== hipAnchor.name && (!pelvis || leftLeg.parent !== pelvis.name)) {
      reparentBone(leftLeg, hipAnchor, boneByName, rootBones);
    }
    if (rightLeg && rightLeg.parent !== hipAnchor.name && (!pelvis || rightLeg.parent !== pelvis.name)) {
      reparentBone(rightLeg, hipAnchor, boneByName, rootBones);
    }
  }

  // 2. AutoPosing rig helpers (default in cascadeur mode; disable via --no-autopose-rig):
  // Cascadeur's neural AutoPosing solver (AutoPosingTool.add) requires BOTH an inline
  // stomach (strict ancestor of chest) AND clavicle_l/clavicle_r. Placing virtual
  // clavicles as short 88%-width stubs (~9-10 cm next to the arm socket, NOT 45% mid-chest
  // levers) satisfies AutoPosing while keeping blocky shoulder drift <3 cm.
  const useAutoposeRig = opts.autoposeRig !== false;
  const clavRatio = Number.isFinite(opts.clavicleRatio) ? opts.clavicleRatio : 0.88;
  if (useAutoposeRig || opts.virtualClavicles) {
    if (leftArm && !leftClavicle && chest) {
      const clavOrigin = [
        chest.originBb[0] + (leftArm.originBb[0] - chest.originBb[0]) * clavRatio,
        leftArm.originBb[1],
        leftArm.originBb[2],
      ];
      leftClavicle = insertVirtualParent(leftArm, '_csc_left_clavicle', clavOrigin, bones, boneByName, rootBones);
    }
    if (rightArm && !rightClavicle && chest) {
      const clavOrigin = [
        chest.originBb[0] + (rightArm.originBb[0] - chest.originBb[0]) * clavRatio,
        rightArm.originBb[1],
        rightArm.originBb[2],
      ];
      rightClavicle = insertVirtualParent(rightArm, '_csc_right_clavicle', clavOrigin, bones, boneByName, rootBones);
    }
  }

  // 3. Add virtual foot & toe joints at the bottom of each shin/leg if missing.
  for (const side of [
    { prefix: 'left', leg: leftLeg, shin: leftShin, foot: leftFoot, toe: leftToe },
    { prefix: 'right', leg: rightLeg, shin: rightShin, foot: rightFoot, toe: rightToe },
  ]) {
    const lower = side.shin || side.leg;
    if (!lower) continue;
    const bounds = computeSubtreeBoundsBb(lower);
    const footY = bounds ? Math.max(bounds.min[1] + 2, 1) : 2;
    const footZ = lower.originBb[2];
    const toeY = bounds ? bounds.min[1] : 0;
    const toeZ = bounds ? bounds.min[2] : footZ - 6; // Blockbench -Z is forward
    let foot = side.foot;
    if (!foot) {
      foot = addVirtualChild(lower, `_csc_${side.prefix}_foot`, [lower.originBb[0], footY, footZ], bones, boneByName);
    }
    let toe = side.toe;
    if (!toe && foot) {
      toe = addVirtualChild(foot, `_csc_${side.prefix}_toe`, [foot.originBb[0], toeY, toeZ], bones, boneByName);
    }
    // A real foot's joint is at the ankle, well above the ground, so nothing would show a heel going through the
    // floor: mark it, for tools/cascadeur-rig-audit.py. The rig does not use it; it goes with the foot.
    if (side.foot && bounds) {
      addVirtualChild(foot, `_csc_${side.prefix}_heel`, [foot.originBb[0], toeY, bounds.max[2]], bones, boneByName);
    }
    if (side.prefix === 'left') { leftFoot = foot; leftToe = toe; }
    else { rightFoot = foot; rightToe = toe; }
  }

  // 4. Add head tip helper joint so head orientation is visible in Cascadeur.
  let headEnd = findBone(boneByName, ['head_end', '_csc_head_end']);
  if (head && !headEnd) {
    const hb = computeSubtreeBoundsBb(head);
    const tipY = hb ? Math.min(hb.max[1], head.originBb[1] + 12) : head.originBb[1] + 10;
    headEnd = addVirtualChild(head, '_csc_head_end', [head.originBb[0], tipY, head.originBb[2]], bones, boneByName);
  }

  const stomachCand = findBone(boneByName, ['stomach', 'abdomen', 'spine', 'core']);
  // Cascadeur QRT requires stomach to be an ancestor of chest; skip if it's a sibling/leaf.
  let stomach = null;
  if (stomachCand && chest && stomachCand !== chest) {
    let cur = chest.parent ? boneByName.get(chest.parent) : null;
    while (cur) {
      if (cur === stomachCand) { stomach = stomachCand; break; }
      cur = cur.parent ? boneByName.get(cur.parent) : null;
    }
  }
  // If AutoPosing rig mode is on and no ancestor stomach exists, insert inline _csc_stomach
  // strictly between hipAnchor (pelvis/body) and chest (upper_body).
  if (!stomach && useAutoposeRig && chest && hipAnchor && chest !== hipAnchor) {
    const stomachOrigin = [
      (hipAnchor.originBb[0] + chest.originBb[0]) * 0.5,
      (hipAnchor.originBb[1] + chest.originBb[1]) * 0.5,
      (hipAnchor.originBb[2] + chest.originBb[2]) * 0.5,
    ];
    stomach = insertVirtualParent(chest, '_csc_stomach', stomachOrigin, bones, boneByName, rootBones);
  }

  return {
    pelvis: hipAnchor?.name || pelvis?.name || null,
    stomach: stomach?.name || null,
    chest: chest?.name || null,
    neck: neck?.name || null,
    head: head?.name || null,
    head_end: headEnd?.name || null,
    clavicle_l: leftClavicle?.name || null,
    arm_l: leftArm?.name || null,
    forearm_l: leftForearm?.name || null,
    hand_l: leftHand?.name || null,
    clavicle_r: rightClavicle?.name || null,
    arm_r: rightArm?.name || null,
    forearm_r: rightForearm?.name || null,
    hand_r: rightHand?.name || null,
    thigh_l: leftLeg?.name || null,
    calf_l: leftShin?.name || null,
    foot_l: leftFoot?.name || null,
    toe_l: leftToe?.name || null,
    thigh_r: rightLeg?.name || null,
    calf_r: rightShin?.name || null,
    foot_r: rightFoot?.name || null,
    toe_r: rightToe?.name || null,
  };
}

function buildQrigcascTemplate(boneByName, qrtMapping) {
  if (!qrtMapping) return null;
  function jointPath(jointName) {
    const chain = [];
    let cur = boneByName.get(jointName);
    while (cur && cur.parent) {
      chain.unshift(cur.parent);
      cur = boneByName.get(cur.parent);
    }
    return chain;
  }
  function makeSection(sectionName, pairs) {
    const names = [];
    for (const [boneName, jointName] of pairs) {
      if (!jointName || !boneByName.has(jointName)) continue;
      names.push({
        'Bone name': boneName,
        'Joint name': jointName,
        'Joint path': jointPath(jointName),
      });
    }
    return names.length ? { Section: sectionName, Names: names } : null;
  }

  const sections = [
    makeSection('Body', [
      ['pelvis', qrtMapping.pelvis],
      ['stomach', qrtMapping.stomach],
      ['chest', qrtMapping.chest],
      ['neck', qrtMapping.neck],
      ['head', qrtMapping.head],
    ]),
    makeSection('Left arm', [
      ['clavicle_l', qrtMapping.clavicle_l],
      ['arm_l', qrtMapping.arm_l],
      ['forearm_l', qrtMapping.forearm_l],
      ['hand_l', qrtMapping.hand_l],
    ]),
    makeSection('Right arm', [
      ['clavicle_r', qrtMapping.clavicle_r],
      ['arm_r', qrtMapping.arm_r],
      ['forearm_r', qrtMapping.forearm_r],
      ['hand_r', qrtMapping.hand_r],
    ]),
    makeSection('Left leg', [
      ['thigh_l', qrtMapping.thigh_l],
      ['calf_l', qrtMapping.calf_l],
      ['foot_l', qrtMapping.foot_l],
      ['toe_l', qrtMapping.toe_l],
    ]),
    makeSection('Right leg', [
      ['thigh_r', qrtMapping.thigh_r],
      ['calf_r', qrtMapping.calf_r],
      ['foot_r', qrtMapping.foot_r],
      ['toe_r', qrtMapping.toe_r],
    ]),
  ].filter(Boolean);

  return {
    Document: [{ Title: 'Body', Sections: sections }],
    Settings: {
      'Is align pelvis': false,
      'Is create layers': true,
      'Is spline ik': true,
    },
  };
}

// Build mesh vertices for all cubes skinned to their owning bone joint index
function buildSkinnedMeshGeometry(bones, jointIndexByName, scale, texW, texH) {
  const positions = [];
  const normals = [];
  const uvs = [];
  const joints = [];
  const weights = [];
  const indices = [];

  // Blockbench cube face definitions in local BB coordinates (outward CCW winding in right-handed space)
  // Vertices ordered: [top-left, top-right, bottom-right, bottom-left] matching UV [u1, v1, u2, v2]
  const FACE_DEFS = {
    north: { // -Z face (front in BB)
      corners: (x0, y0, z0, x1, y1, z1) => [
        [x1, y1, z0], [x0, y1, z0], [x0, y0, z0], [x1, y0, z0],
      ],
      normalBb: [0, 0, -1],
    },
    south: { // +Z face (back in BB)
      corners: (x0, y0, z0, x1, y1, z1) => [
        [x0, y1, z1], [x1, y1, z1], [x1, y0, z1], [x0, y0, z1],
      ],
      normalBb: [0, 0, 1],
    },
    east: { // +X face (character right in BB)
      corners: (x0, y0, z0, x1, y1, z1) => [
        [x1, y1, z1], [x1, y1, z0], [x1, y0, z0], [x1, y0, z1],
      ],
      normalBb: [1, 0, 0],
    },
    west: { // -X face (character left in BB)
      corners: (x0, y0, z0, x1, y1, z1) => [
        [x0, y1, z0], [x0, y1, z1], [x0, y0, z1], [x0, y0, z0],
      ],
      normalBb: [-1, 0, 0],
    },
    up: { // +Y face
      corners: (x0, y0, z0, x1, y1, z1) => [
        [x0, y1, z0], [x1, y1, z0], [x1, y1, z1], [x0, y1, z1],
      ],
      normalBb: [0, 1, 0],
    },
    down: { // -Y face
      corners: (x0, y0, z0, x1, y1, z1) => [
        [x0, y0, z1], [x1, y0, z1], [x1, y0, z0], [x0, y0, z0],
      ],
      normalBb: [0, -1, 0],
    },
  };

  let vCount = 0;

  for (const bone of bones) {
    const jIdx = jointIndexByName.get(bone.name);
    for (const el of bone.elements) {
      if (el.type && el.type !== 'cube') continue;
      const inf = el.inflate || 0;
      const x0 = el.from[0] - inf;
      const y0 = el.from[1] - inf;
      const z0 = el.from[2] - inf;
      const x1 = el.to[0] + inf;
      const y1 = el.to[1] + inf;
      const z1 = el.to[2] + inf;

      const elOrigin = el.origin || [0, 0, 0];
      const elRot = el.rotation || [0, 0, 0];

      for (const [faceName, faceDef] of Object.entries(FACE_DEFS)) {
        const face = el.faces?.[faceName];
        if (!face || face.texture === null) continue;
        const uvRect = face.uv || [0, 0, 0, 0];
        // Skip zero-area degenerate faces
        const rawCorners = faceDef.corners(x0, y0, z0, x1, y1, z1);
        const p0 = bbToGltfPoint(rotatePointZYX(rawCorners[0], elOrigin, elRot), scale);
        const p1 = bbToGltfPoint(rotatePointZYX(rawCorners[1], elOrigin, elRot), scale);
        const p2 = bbToGltfPoint(rotatePointZYX(rawCorners[2], elOrigin, elRot), scale);
        const p3 = bbToGltfPoint(rotatePointZYX(rawCorners[3], elOrigin, elRot), scale);

        // Compute face normal from transformed edges (guaranteed outward CCW)
        const e1 = [p1[0] - p0[0], p1[1] - p0[1], p1[2] - p0[2]];
        const e2 = [p2[0] - p0[0], p2[1] - p0[1], p2[2] - p0[2]];
        let nx = e1[1] * e2[2] - e1[2] * e2[1];
        let ny = e1[2] * e2[0] - e1[0] * e2[2];
        let nz = e1[0] * e2[1] - e1[1] * e2[0];
        const len = Math.hypot(nx, ny, nz);
        if (len < 1e-8) continue;
        nx /= len; ny /= len; nz /= len;

        // Verify winding matches expected transformed normal
        const rotN = rotatePointZYX(faceDef.normalBb, [0, 0, 0], elRot);
        const expN = [-rotN[0], rotN[1], -rotN[2]];
        const dot = nx * expN[0] + ny * expN[1] + nz * expN[2];
        const flip = dot < 0;

        const u1 = uvRect[0] / texW;
        const v1 = uvRect[1] / texH;
        const u2 = uvRect[2] / texW;
        const v2 = uvRect[3] / texH;
        let faceUVs = [
          [u1, v1],
          [u2, v1],
          [u2, v2],
          [u1, v2],
        ];
        // Handle face UV rotation (0, 90, 180, 270)
        const rotSteps = (((face.rotation || 0) / 90) % 4 + 4) % 4;
        for (let r = 0; r < rotSteps; r++) {
          faceUVs = [faceUVs[3], faceUVs[0], faceUVs[1], faceUVs[2]];
        }

        const quadPts = [p0, p1, p2, p3];
        const fn = flip ? [-nx, -ny, -nz] : [nx, ny, nz];
        for (let k = 0; k < 4; k++) {
          positions.push(quadPts[k][0], quadPts[k][1], quadPts[k][2]);
          normals.push(fn[0], fn[1], fn[2]);
          uvs.push(faceUVs[k][0], faceUVs[k][1]);
          joints.push(jIdx, 0, 0, 0);
          weights.push(1, 0, 0, 0);
        }
        if (flip) {
          indices.push(vCount, vCount + 2, vCount + 1, vCount, vCount + 3, vCount + 2);
        } else {
          indices.push(vCount, vCount + 1, vCount + 2, vCount, vCount + 2, vCount + 3);
        }
        vCount += 4;
      }
    }
  }

  return { positions, normals, uvs, joints, weights, indices, vertexCount: vCount };
}

function pad4(buf) {
  const rem = buf.length % 4;
  return rem === 0 ? buf : Buffer.concat([buf, Buffer.alloc(4 - rem)]);
}

function buildGltfDocument(bb, bbmodelPath, opts) {
  const hierarchy = parseBbmodelHierarchy(bb);
  const qrtMapping = opts.rigMode === 'cascadeur' ? prepareCascadeurRig(hierarchy, opts) : null;

  const { bones, boneByName, rootBones } = hierarchy;
  const texInfo = resolveTextureBuffer(bb, bbmodelPath, opts.texturePath);
  const pngDims = texInfo ? readPngDimensions(texInfo.buffer) : null;
  const texW = bb.resolution?.width || pngDims?.width || 64;
  const texH = bb.resolution?.height || pngDims?.height || 64;

  // Order joints deterministically in pre-order traversal
  const orderedBones = [];
  function collect(list) {
    for (const b of list) {
      orderedBones.push(b);
      collect(b.children);
    }
  }
  collect(rootBones);

  // Node layout:
  //   node 0 .. N-1: skeleton joints (matching orderedBones)
  //   node N: skinned mesh node
  const jointCount = orderedBones.length;
  const jointIndexByName = new Map(orderedBones.map((b, i) => [b.name, i]));

  const nodes = orderedBones.map((b) => {
    const parent = b.parent ? boneByName.get(b.parent) : null;
    const worldGltf = bbToGltfPoint(b.originBb, opts.scale);
    const parentWorldGltf = parent ? bbToGltfPoint(parent.originBb, opts.scale) : [0, 0, 0];
    const relTrans = [
      worldGltf[0] - parentWorldGltf[0],
      worldGltf[1] - parentWorldGltf[1],
      worldGltf[2] - parentWorldGltf[2],
    ];
    const node = { name: b.name };
    if (Math.hypot(relTrans[0], relTrans[1], relTrans[2]) > 1e-9) {
      node.translation = relTrans;
    }
    if (b.rotationBb && (b.rotationBb[0] || b.rotationBb[1] || b.rotationBb[2])) {
      node.rotation = bbRotDegToGltfQuat(b.rotationBb);
    }
    if (b.children.length > 0) {
      node.children = b.children.map((c) => jointIndexByName.get(c.name));
    }
    if (b.virtual) {
      node.extras = { faetouched_virtual: true };
    }
    return node;
  });

  const meshNodeIdx = nodes.length;
  nodes.push({
    name: `${bb.name || 'model'}_mesh`,
    mesh: 0,
    skin: 0,
  });

  const geom = buildSkinnedMeshGeometry(orderedBones, jointIndexByName, opts.scale, texW, texH);

  // Build binary buffer chunks (4-byte aligned)
  const chunks = [];
  const bufferViews = [];
  const accessors = [];
  let byteOffset = 0;

  function appendChunk(buf, target) {
    const padded = pad4(buf);
    const bvIdx = bufferViews.length;
    const bv = { buffer: 0, byteOffset, byteLength: buf.length };
    if (target) bv.target = target;
    bufferViews.push(bv);
    chunks.push(padded);
    byteOffset += padded.length;
    return bvIdx;
  }

  function addAccessor(typedArray, componentType, type, target, computeMinMax = false) {
    const buf = Buffer.from(typedArray.buffer, typedArray.byteOffset, typedArray.byteLength);
    const bvIdx = appendChunk(buf, target);
    const stride = type === 'SCALAR' ? 1 : type === 'VEC2' ? 2 : type === 'VEC3' ? 3 : type === 'VEC4' ? 4 : 16;
    const count = typedArray.length / stride;
    const acc = { bufferView: bvIdx, componentType, count, type };
    if (computeMinMax && count > 0) {
      const min = new Array(stride).fill(Infinity);
      const max = new Array(stride).fill(-Infinity);
      for (let i = 0; i < count; i++) {
        for (let k = 0; k < stride; k++) {
          const v = typedArray[i * stride + k];
          if (v < min[k]) min[k] = v;
          if (v > max[k]) max[k] = v;
        }
      }
      acc.min = min;
      acc.max = max;
    }
    const idx = accessors.length;
    accessors.push(acc);
    return idx;
  }

  // Inverse bind matrices: column-major 4x4 translating from world to each joint's rest pivot
  // (All GeckoLib rest bones have zero rotation; handles non-zero rest rotation if ever present)
  const ibmArray = new Float32Array(jointCount * 16);
  for (let i = 0; i < jointCount; i++) {
    const b = orderedBones[i];
    const wp = bbToGltfPoint(b.originBb, opts.scale);
    const off = i * 16;
    ibmArray[off + 0] = 1;
    ibmArray[off + 5] = 1;
    ibmArray[off + 10] = 1;
    ibmArray[off + 12] = -wp[0];
    ibmArray[off + 13] = -wp[1];
    ibmArray[off + 14] = -wp[2];
    ibmArray[off + 15] = 1;
  }

  const posAcc = addAccessor(new Float32Array(geom.positions), 5126, 'VEC3', 34962, true);
  const normAcc = addAccessor(new Float32Array(geom.normals), 5126, 'VEC3', 34962, false);
  const uvAcc = addAccessor(new Float32Array(geom.uvs), 5126, 'VEC2', 34962, false);
  const jointAcc = addAccessor(new Uint16Array(geom.joints), 5123, 'VEC4', 34962, false);
  const weightAcc = addAccessor(new Float32Array(geom.weights), 5126, 'VEC4', 34962, false);
  const useUint32 = geom.vertexCount > 65535;
  const idxAcc = addAccessor(
    useUint32 ? new Uint32Array(geom.indices) : new Uint16Array(geom.indices),
    useUint32 ? 5125 : 5123,
    'SCALAR',
    34963,
    false
  );
  const ibmAcc = addAccessor(ibmArray, 5126, 'MAT4', null, false);

  const gltf = {
    asset: {
      version: '2.0',
      generator: 'Faetouched bbmodel-to-cascadeur-gltf',
    },
    scene: 0,
    scenes: [
      {
        name: bb.name || 'Scene',
        nodes: [...rootBones.map((b) => jointIndexByName.get(b.name)), meshNodeIdx],
      },
    ],
    nodes,
    skins: [
      {
        name: `${bb.name || 'model'}_armature`,
        inverseBindMatrices: ibmAcc,
        joints: orderedBones.map((_, i) => i),
        skeleton: rootBones.length === 1 ? jointIndexByName.get(rootBones[0].name) : 0,
      },
    ],
    meshes: [
      {
        name: `${bb.name || 'model'}_mesh`,
        primitives: [
          {
            attributes: {
              POSITION: posAcc,
              NORMAL: normAcc,
              TEXCOORD_0: uvAcc,
              JOINTS_0: jointAcc,
              WEIGHTS_0: weightAcc,
            },
            indices: idxAcc,
            material: 0,
          },
        ],
      },
    ],
    materials: [
      {
        name: 'entity_material',
        pbrMetallicRoughness: {
          baseColorFactor: [1, 1, 1, 1],
          metallicFactor: 0,
          roughnessFactor: 0.9,
        },
        alphaMode: 'MASK',
        alphaCutoff: 0.5,
        doubleSided: false,
      },
    ],
    accessors,
    bufferViews,
    buffers: [{ byteLength: byteOffset }],
    extras: {
      faetouched: {
        version: 1,
        sourceBbmodel: path.basename(bbmodelPath),
        scale: opts.scale,
        rigMode: opts.rigMode,
        rotationY180: true,
        qrtMapping,
        originalHierarchy: orderedBones
          .filter((b) => !b.virtual)
          .map((b) => ({
            name: b.name,
            originalParent: b.originalParent,
            cascadeurParent: b.parent,
            originBb: b.originBb,
            rotationBb: b.rotationBb,
          })),
      },
    },
  };

  if (texInfo) {
    const imgBv = appendChunk(texInfo.buffer, null);
    gltf.buffers[0].byteLength = byteOffset;
    gltf.images = [{ name: texInfo.name, bufferView: imgBv, mimeType: 'image/png' }];
    gltf.samplers = [{ magFilter: 9728, minFilter: 9728, wrapS: 33071, wrapT: 33071 }]; // NEAREST
    gltf.textures = [{ sampler: 0, source: 0 }];
    gltf.materials[0].pbrMetallicRoughness.baseColorTexture = { index: 0 };
  }

  const binBuffer = Buffer.concat(chunks);
  const qrigcasc = buildQrigcascTemplate(boneByName, qrtMapping);
  return { gltf, binBuffer, qrtMapping, qrigcasc, stats: { joints: jointCount, virtualJoints: orderedBones.filter((b) => b.virtual).length, vertices: geom.vertexCount, triangles: geom.indices.length / 3 } };
}

function writeGlb(outPath, gltf, binBuffer) {
  const jsonBuf = Buffer.from(JSON.stringify(gltf), 'utf8');
  const jsonPad = (4 - (jsonBuf.length % 4)) % 4;
  const jsonChunk = jsonPad ? Buffer.concat([jsonBuf, Buffer.alloc(jsonPad, 0x20)]) : jsonBuf;
  const binChunk = pad4(binBuffer);

  const totalLen = 12 + 8 + jsonChunk.length + 8 + binChunk.length;
  const header = Buffer.alloc(12);
  header.writeUInt32LE(0x46546c67, 0); // "glTF"
  header.writeUInt32LE(2, 4);
  header.writeUInt32LE(totalLen, 8);

  const jHdr = Buffer.alloc(8);
  jHdr.writeUInt32LE(jsonChunk.length, 0);
  jHdr.writeUInt32LE(0x4e4f534a, 4); // "JSON"

  const bHdr = Buffer.alloc(8);
  bHdr.writeUInt32LE(binChunk.length, 0);
  bHdr.writeUInt32LE(0x004e4942, 4); // "BIN\0"

  fs.writeFileSync(outPath, Buffer.concat([header, jHdr, jsonChunk, bHdr, binChunk]));
}

function writeGltfEmbedded(outPath, gltf, binBuffer) {
  const embedded = JSON.parse(JSON.stringify(gltf));
  embedded.buffers[0].uri = `data:application/octet-stream;base64,${binBuffer.toString('base64')}`;
  fs.writeFileSync(outPath, JSON.stringify(embedded, null, 2) + '\n', 'utf8');
}

function convertBbmodelToCascadeurGltf(inputPath, outputPath, opts = {}) {
  const resolvedIn = path.resolve(inputPath);
  const bb = JSON.parse(fs.readFileSync(resolvedIn, 'utf8'));
  const resolvedOut = outputPath
    ? path.resolve(outputPath)
    : path.join(path.dirname(resolvedIn), `${path.basename(resolvedIn, '.bbmodel')}.cascadeur.glb`);

  fs.mkdirSync(path.dirname(resolvedOut), { recursive: true });
  const mergedOpts = { scale: 100 / 16, rigMode: 'cascadeur', autoposeRig: true, clavicleRatio: 0.88, texturePath: null, ...opts };
  const result = buildGltfDocument(bb, resolvedIn, mergedOpts);

  if (resolvedOut.toLowerCase().endsWith('.gltf')) {
    writeGltfEmbedded(resolvedOut, result.gltf, result.binBuffer);
  } else {
    writeGlb(resolvedOut, result.gltf, result.binBuffer);
  }

  let qrigPath = null;
  if (result.qrigcasc) {
    qrigPath = resolvedOut.replace(/\.(glb|gltf)$/i, '') + '.qrigcasc';
    fs.writeFileSync(qrigPath, JSON.stringify(result.qrigcasc, null, '\t') + '\n', 'utf8');
  }

  return { outputPath: resolvedOut, qrigPath, ...result };
}

if (require.main === module) {
  try {
    const opts = parseArgs(process.argv.slice(2));
    if (opts.help || !opts.input) {
      console.log('Usage: node tools/bbmodel-to-cascadeur-gltf.js <input.bbmodel> [output.glb|.gltf] [--scale 6.25] [--rig-mode cascadeur|exact] [--no-autopose-rig] [--clavicle-ratio 0.88] [--texture <path.png>]');
      process.exit(opts.help ? 0 : 1);
    }
    const res = convertBbmodelToCascadeurGltf(opts.input, opts.output, opts);
    console.log(`Exported ${res.outputPath}`);
    if (!res.gltf.images) console.warn('  WARNING: no texture found for this model, so the export has none (pass --texture <path.png>)');
    if (res.qrigPath) console.log(`Template ${res.qrigPath}`);
    console.log(`  Joints: ${res.stats.joints} (${res.stats.virtualJoints} virtual QRT helpers) | Vertices: ${res.stats.vertices} | Triangles: ${res.stats.triangles}`);
    if (res.qrtMapping) {
      console.log('  Cascadeur QRT Body mapping:');
      for (const [slot, bone] of Object.entries(res.qrtMapping)) {
        if (bone) console.log(`    ${slot.padEnd(12)} -> ${bone}`);
      }
    }
  } catch (err) {
    console.error(`Error: ${err.message}`);
    process.exit(1);
  }
}

module.exports = { convertBbmodelToCascadeurGltf, buildGltfDocument, buildQrigcascTemplate, bbToGltfPoint, bbRotDegToGltfQuat };
