#!/usr/bin/env node
'use strict';

/**
 * gltf-to-geckolib.js
 *
 * Converts an animated glTF 2.0 (.glb or .gltf) exported from Cascadeur back into a
 * GeckoLib 4.9.4 / Bedrock .animation.json (geckolib_format_version: 2) ready to
 * import into Blockbench (Animation -> Import Animations) or load directly in-game.
 *
 * Key guarantees:
 *   - Supports .glb binary and .gltf (embedded base64 or external .bin) files.
 *   - World-space hierarchy re-projection: if the Cascadeur rig reparented legs under
 *     body/pelvis or inserted virtual QRT helper bones (_csc_*), computes world transforms
 *     in Cascadeur and solves exact local rotation/position in the original .bbmodel
 *     parent hierarchy (via --bbmodel or glTF extras.faetouched).
 *   - Exact coordinate conversion from Cascadeur (+Z forward, cm at 6.25 cm/px) to GeckoLib/Bedrock
 *     (-Z forward, pixels = units / scale, ZYX Euler with X/Y negated, posX/posZ negated).
 *   - Continuous Euler unwrapping across frames (prevents +/-180 deg flips).
 *   - Optional Ramer-Douglas-Peucker curve simplification so animations stay compact and
 *     editable in Blockbench while remaining 100% linear (zero bezier keyframes).
 *
 *   - The rest pose is the skin's bind pose (inverseBindMatrices), never the nodes' own transforms,
 *     which an exporter may write as the first frame; an export without them is refused when the model
 *     is known, and warned about when not. It is checked against the model's bone origins.
 *   - Refused by name: a bone the export lacks, a bone that rests rotated (GeckoLib adds a key's angles
 *     to the resting ones, which this tool does not undo), a rest pose or scale that is not the model's.
 *
 * --fps is the rate the result is sampled at; --start-frame and --end-frame count frames of the scene,
 * at --scene-fps.
 *
 * Usage:
 *   node tools/gltf-to-geckolib.js <input.glb|.gltf> [output.animation.json]
 *     [--bbmodel <source.bbmodel>] [--name <animation.mod.clip>] [--clip <index|name>]
 *     [--fps <20|30>] [--scene-fps 30] [--loop true|false|hold] [--scale 6.25] [--no-rotate-y180]
 *     [--start-frame <N>] [--end-frame <M>] [--strip-root-z]
 *     [--tolerance-deg 0.25] [--tolerance-px 0.05] [--no-simplify]
 */

const fs = require('fs');
const path = require('path');

const RAD2DEG = 180 / Math.PI;
const DEG2RAD = Math.PI / 180;

function parseArgs(argv) {
  const opts = {
    input: null,
    output: null,
    bbmodel: null,
    name: null,
    clip: null,
    fps: 30,
    sceneFps: 30,
    loop: true,
    scale: null,
    rotateY180: null,
    startFrame: null,
    endFrame: null,
    stripRootZ: false,
    toleranceDeg: 0.25,
    tolerancePx: 0.05,
    toleranceScale: 0.002,
    simplify: true,
  };
  const positional = [];
  for (let i = 0; i < argv.length; i++) {
    const a = argv[i];
    if (a === '--bbmodel' && i + 1 < argv.length) opts.bbmodel = argv[++i];
    else if (a === '--name' && i + 1 < argv.length) opts.name = argv[++i];
    else if (a === '--clip' && i + 1 < argv.length) opts.clip = argv[++i];
    else if (a === '--fps' && i + 1 < argv.length) opts.fps = Number(argv[++i]);
    else if (a === '--scene-fps' && i + 1 < argv.length) opts.sceneFps = Number(argv[++i]);
    else if (a === '--loop' && i + 1 < argv.length) {
      const v = argv[++i].toLowerCase();
      opts.loop = v === 'true' ? true : v === 'false' ? false : v === 'hold' ? 'hold_on_last_frame' : v;
    } else if (a === '--scale' && i + 1 < argv.length) opts.scale = Number(argv[++i]);
    else if (a === '--no-rotate-y180') opts.rotateY180 = false;
    else if (a === '--rotate-y180') opts.rotateY180 = true;
    else if (a === '--start-frame' && i + 1 < argv.length) opts.startFrame = Number(argv[++i]);
    else if (a === '--end-frame' && i + 1 < argv.length) opts.endFrame = Number(argv[++i]);
    else if (a === '--strip-root-z') opts.stripRootZ = true;
    else if (a === '--tolerance-deg' && i + 1 < argv.length) opts.toleranceDeg = Number(argv[++i]);
    else if (a === '--tolerance-px' && i + 1 < argv.length) opts.tolerancePx = Number(argv[++i]);
    else if (a === '--no-simplify') opts.simplify = false;
    else if (a === '-h' || a === '--help') opts.help = true;
    else if (!a.startsWith('--')) positional.push(a);
    else throw new Error(`Unknown option: ${a}`);
  }
  opts.input = positional[0] || null;
  opts.output = positional[1] || null;
  return opts;
}

// --- glTF / GLB loader ---

function loadGltf(filePath) {
  const resolved = path.resolve(filePath);
  const raw = fs.readFileSync(resolved);
  let json;
  let glbBin = null;

  if (raw.length >= 12 && raw.readUInt32LE(0) === 0x46546c67) {
    const version = raw.readUInt32LE(4);
    if (version !== 2) throw new Error(`Unsupported GLB version: ${version}`);
    let offset = 12;
    while (offset + 8 <= raw.length) {
      const chunkLen = raw.readUInt32LE(offset);
      const chunkType = raw.readUInt32LE(offset + 4);
      const chunkData = raw.subarray(offset + 8, offset + 8 + chunkLen);
      if (chunkType === 0x4e4f534a) {
        json = JSON.parse(chunkData.toString('utf8'));
      } else if (chunkType === 0x004e4942) {
        glbBin = chunkData;
      }
      offset += 8 + chunkLen;
    }
    if (!json) throw new Error('Invalid GLB: missing JSON chunk');
  } else {
    json = JSON.parse(raw.toString('utf8'));
  }

  const baseDir = path.dirname(resolved);
  const buffers = (json.buffers || []).map((b, idx) => {
    if (!b.uri) {
      if (idx === 0 && glbBin) return glbBin;
      throw new Error(`Buffer ${idx} missing URI and no GLB BIN chunk`);
    }
    if (b.uri.startsWith('data:')) {
      const comma = b.uri.indexOf(',');
      return Buffer.from(b.uri.slice(comma + 1), 'base64');
    }
    return fs.readFileSync(path.resolve(baseDir, b.uri));
  });

  return { json, buffers };
}

const COMP_BYTES = { 5120: 1, 5121: 1, 5122: 2, 5123: 2, 5125: 4, 5126: 4 };
const TYPE_COMPONENTS = { SCALAR: 1, VEC2: 2, VEC3: 3, VEC4: 4, MAT2: 4, MAT3: 9, MAT4: 16 };

function readComponent(buf, byteOffset, componentType, normalized) {
  let v;
  switch (componentType) {
    case 5126: return buf.readFloatLE(byteOffset);
    case 5120: v = buf.readInt8(byteOffset); return normalized ? Math.max(v / 127, -1) : v;
    case 5121: v = buf.readUInt8(byteOffset); return normalized ? v / 255 : v;
    case 5122: v = buf.readInt16LE(byteOffset); return normalized ? Math.max(v / 32767, -1) : v;
    case 5123: v = buf.readUInt16LE(byteOffset); return normalized ? v / 65535 : v;
    case 5125: return buf.readUInt32LE(byteOffset);
    default: throw new Error(`Unsupported glTF componentType: ${componentType}`);
  }
}

function readAccessor(gltf, accessorIdx) {
  const acc = gltf.json.accessors[accessorIdx];
  const bv = gltf.json.bufferViews[acc.bufferView];
  const buf = gltf.buffers[bv.buffer];
  const numComp = TYPE_COMPONENTS[acc.type];
  const compSize = COMP_BYTES[acc.componentType];
  const elemSize = numComp * compSize;
  const stride = bv.byteStride || elemSize;
  const start = (bv.byteOffset || 0) + (acc.byteOffset || 0);
  const out = new Float64Array(acc.count * numComp);
  const norm = Boolean(acc.normalized);

  for (let i = 0; i < acc.count; i++) {
    const base = start + i * stride;
    for (let k = 0; k < numComp; k++) {
      out[i * numComp + k] = readComponent(buf, base + k * compSize, acc.componentType, norm);
    }
  }
  return { data: out, count: acc.count, stride: numComp };
}

// --- Quaternion & 4x4 Matrix Math (column-major) ---

function quatNormalize(q) {
  const len = Math.hypot(q[0], q[1], q[2], q[3]);
  if (len < 1e-12) return [0, 0, 0, 1];
  return [q[0] / len, q[1] / len, q[2] / len, q[3] / len];
}

function quatSlerp(a, b, t) {
  let ax = a[0], ay = a[1], az = a[2], aw = a[3];
  let bx = b[0], by = b[1], bz = b[2], bw = b[3];
  let dot = ax * bx + ay * by + az * bz + aw * bw;
  if (dot < 0) {
    dot = -dot;
    bx = -bx; by = -by; bz = -bz; bw = -bw;
  }
  if (dot > 0.9995) {
    return quatNormalize([
      ax + (bx - ax) * t,
      ay + (by - ay) * t,
      az + (bz - az) * t,
      aw + (bw - aw) * t,
    ]);
  }
  const theta0 = Math.acos(Math.min(1, Math.max(-1, dot)));
  const sin0 = Math.sin(theta0);
  const s0 = Math.sin((1 - t) * theta0) / sin0;
  const s1 = Math.sin(t * theta0) / sin0;
  return [s0 * ax + s1 * bx, s0 * ay + s1 * by, s0 * az + s1 * bz, s0 * aw + s1 * bw];
}

function quatMul(a, b) {
  const ax = a[0], ay = a[1], az = a[2], aw = a[3];
  const bx = b[0], by = b[1], bz = b[2], bw = b[3];
  return [
    aw * bx + ax * bw + ay * bz - az * by,
    aw * by - ax * bz + ay * bw + az * bx,
    aw * bz + ax * by - ay * bx + az * bw,
    aw * bw - ax * bx - ay * by - az * bz,
  ];
}

function quatConjugate(q) {
  return [-q[0], -q[1], -q[2], q[3]];
}

function mat4Identity() {
  return [1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1];
}

function mat4FromTRS(t, q, s) {
  const x = q[0], y = q[1], z = q[2], w = q[3];
  const x2 = x + x, y2 = y + y, z2 = z + z;
  const xx = x * x2, xy = x * y2, xz = x * z2;
  const yy = y * y2, yz = y * z2, zz = z * z2;
  const wx = w * x2, wy = w * y2, wz = w * z2;
  const sx = s[0], sy = s[1], sz = s[2];
  return [
    (1 - (yy + zz)) * sx, (xy + wz) * sx, (xz - wy) * sx, 0,
    (xy - wz) * sy, (1 - (xx + zz)) * sy, (yz + wx) * sy, 0,
    (xz + wy) * sz, (yz - wx) * sz, (1 - (xx + yy)) * sz, 0,
    t[0], t[1], t[2], 1,
  ];
}

function mat4Mul(a, b) {
  const out = new Array(16);
  for (let col = 0; col < 4; col++) {
    const b0 = b[col * 4], b1 = b[col * 4 + 1], b2 = b[col * 4 + 2], b3 = b[col * 4 + 3];
    out[col * 4 + 0] = a[0] * b0 + a[4] * b1 + a[8] * b2 + a[12] * b3;
    out[col * 4 + 1] = a[1] * b0 + a[5] * b1 + a[9] * b2 + a[13] * b3;
    out[col * 4 + 2] = a[2] * b0 + a[6] * b1 + a[10] * b2 + a[14] * b3;
    out[col * 4 + 3] = a[3] * b0 + a[7] * b1 + a[11] * b2 + a[15] * b3;
  }
  return out;
}

function mat4InvertAffine(m) {
  // General 4x4 cofactor inverse for full robustness with non-uniform scale
  const a00 = m[0], a01 = m[1], a02 = m[2], a03 = m[3];
  const a10 = m[4], a11 = m[5], a12 = m[6], a13 = m[7];
  const a20 = m[8], a21 = m[9], a22 = m[10], a23 = m[11];
  const a30 = m[12], a31 = m[13], a32 = m[14], a33 = m[15];

  const b00 = a00 * a11 - a01 * a10;
  const b01 = a00 * a12 - a02 * a10;
  const b02 = a00 * a13 - a03 * a10;
  const b03 = a01 * a12 - a02 * a11;
  const b04 = a01 * a13 - a03 * a11;
  const b05 = a02 * a13 - a03 * a12;
  const b06 = a20 * a31 - a21 * a30;
  const b07 = a20 * a32 - a22 * a30;
  const b08 = a20 * a33 - a23 * a30;
  const b09 = a21 * a32 - a22 * a31;
  const b10 = a21 * a33 - a23 * a31;
  const b11 = a22 * a33 - a23 * a32;

  let det = b00 * b11 - b01 * b10 + b02 * b09 + b03 * b08 - b04 * b07 + b05 * b06;
  if (Math.abs(det) < 1e-14) return mat4Identity();
  det = 1 / det;

  return [
    (a11 * b11 - a12 * b10 + a13 * b09) * det,
    (a02 * b10 - a01 * b11 - a03 * b09) * det,
    (a31 * b05 - a32 * b04 + a33 * b03) * det,
    (a22 * b04 - a21 * b05 - a23 * b03) * det,
    (a12 * b08 - a10 * b11 - a13 * b07) * det,
    (a00 * b11 - a02 * b08 + a03 * b07) * det,
    (a32 * b02 - a30 * b05 - a33 * b01) * det,
    (a20 * b05 - a22 * b02 + a23 * b01) * det,
    (a10 * b10 - a11 * b08 + a13 * b06) * det,
    (a01 * b08 - a00 * b10 - a03 * b06) * det,
    (a30 * b04 - a31 * b02 + a33 * b00) * det,
    (a21 * b02 - a20 * b04 - a23 * b00) * det,
    (a11 * b07 - a10 * b09 - a12 * b06) * det,
    (a00 * b09 - a01 * b07 + a02 * b06) * det,
    (a31 * b01 - a30 * b03 - a32 * b00) * det,
    (a20 * b03 - a21 * b01 + a22 * b00) * det,
  ];
}

function mat4DecomposeTRS(m) {
  const t = [m[12], m[13], m[14]];
  let sx = Math.hypot(m[0], m[1], m[2]);
  let sy = Math.hypot(m[4], m[5], m[6]);
  let sz = Math.hypot(m[8], m[9], m[10]);

  // Check determinant of upper-left 3x3 for negative scale
  const det3 =
    m[0] * (m[5] * m[10] - m[6] * m[9]) -
    m[4] * (m[1] * m[10] - m[2] * m[9]) +
    m[8] * (m[1] * m[6] - m[2] * m[5]);
  if (det3 < 0) sx = -sx;

  const r00 = sx ? m[0] / sx : 1, r10 = sx ? m[1] / sx : 0, r20 = sx ? m[2] / sx : 0;
  const r01 = sy ? m[4] / sy : 0, r11 = sy ? m[5] / sy : 1, r21 = sy ? m[6] / sy : 0;
  const r02 = sz ? m[8] / sz : 0, r12 = sz ? m[9] / sz : 0, r22 = sz ? m[10] / sz : 1;

  // Rotation matrix -> quaternion
  const trace = r00 + r11 + r22;
  let q;
  if (trace > 0) {
    const s = Math.sqrt(trace + 1.0) * 2;
    q = [(r21 - r12) / s, (r02 - r20) / s, (r10 - r01) / s, 0.25 * s];
  } else if (r00 > r11 && r00 > r22) {
    const s = Math.sqrt(1.0 + r00 - r11 - r22) * 2;
    q = [0.25 * s, (r01 + r10) / s, (r02 + r20) / s, (r21 - r12) / s];
  } else if (r11 > r22) {
    const s = Math.sqrt(1.0 + r11 - r00 - r22) * 2;
    q = [(r01 + r10) / s, 0.25 * s, (r12 + r21) / s, (r02 - r20) / s];
  } else {
    const s = Math.sqrt(1.0 + r22 - r00 - r11) * 2;
    q = [(r02 + r20) / s, (r12 + r21) / s, 0.25 * s, (r10 - r01) / s];
  }

  return { t, q: quatNormalize(q), s: [sx, sy, sz] };
}

// Decompose unit quaternion q = R_z(rz) * R_y(ry) * R_x(rx) into [rx, ry, rz] radians
function quatToEulerZYX(q) {
  const x = q[0], y = q[1], z = q[2], w = q[3];
  const m00 = 1 - 2 * (y * y + z * z);
  const m10 = 2 * (x * y + w * z);
  const m20 = 2 * (x * z - w * y);
  const m21 = 2 * (y * z + w * x);
  const m22 = 1 - 2 * (x * x + y * y);
  const m11 = 1 - 2 * (x * x + z * z);
  const m12 = 2 * (y * z - w * x);

  const sinY = Math.max(-1, Math.min(1, -m20));
  const ry = Math.asin(sinY);
  let rx, rz;
  if (Math.abs(sinY) < 0.999999) {
    rx = Math.atan2(m21, m22);
    rz = Math.atan2(m10, m00);
  } else {
    rx = Math.atan2(-m12, m11);
    rz = 0;
  }
  return [rx, ry, rz];
}

// Choose the continuous Euler representation closest to prevDeg (handles +/-180 and gimbal flips)
function unwrapEulerDeg(deg, prevDeg) {
  if (!prevDeg) return deg.slice();
  const wrapNear = (a, ref) => {
    let d = a - ref;
    while (d > 180) d -= 360;
    while (d < -180) d += 360;
    return ref + d;
  };
  const cand1 = [
    wrapNear(deg[0], prevDeg[0]),
    wrapNear(deg[1], prevDeg[1]),
    wrapNear(deg[2], prevDeg[2]),
  ];
  const cand2 = [
    wrapNear(deg[0] + 180, prevDeg[0]),
    wrapNear(180 - deg[1], prevDeg[1]),
    wrapNear(deg[2] + 180, prevDeg[2]),
  ];
  const dist1 =
    (cand1[0] - prevDeg[0]) ** 2 + (cand1[1] - prevDeg[1]) ** 2 + (cand1[2] - prevDeg[2]) ** 2;
  const dist2 =
    (cand2[0] - prevDeg[0]) ** 2 + (cand2[1] - prevDeg[1]) ** 2 + (cand2[2] - prevDeg[2]) ** 2;
  return dist2 < dist1 ? cand2 : cand1;
}

// Sample a glTF animation sampler at time t
function sampleChannel(sampler, t, isQuat) {
  const times = sampler.times;
  const vals = sampler.values;
  const stride = sampler.stride;
  const n = times.length;
  if (n === 0) return null;

  const getVal = (idx, offset = 0) => {
    const base = (sampler.interpolation === 'CUBICSPLINE' ? idx * 3 + offset : idx) * stride;
    const arr = new Array(stride);
    for (let k = 0; k < stride; k++) arr[k] = vals[base + k];
    return arr;
  };

  if (t <= times[0] || n === 1) {
    const v = getVal(0, 1);
    return isQuat ? quatNormalize(v) : v;
  }
  if (t >= times[n - 1]) {
    const v = getVal(n - 1, 1);
    return isQuat ? quatNormalize(v) : v;
  }

  // Binary search interval [lo, lo + 1]
  let lo = 0, hi = n - 1;
  while (lo + 1 < hi) {
    const mid = (lo + hi) >> 1;
    if (times[mid] <= t) lo = mid;
    else hi = mid;
  }

  if (sampler.interpolation === 'STEP') {
    const v = getVal(lo, 1);
    return isQuat ? quatNormalize(v) : v;
  }

  const dt = times[hi] - times[lo];
  const alpha = dt > 1e-12 ? (t - times[lo]) / dt : 0;

  if (sampler.interpolation === 'CUBICSPLINE') {
    const v0 = getVal(lo, 1);
    const b0 = getVal(lo, 2);
    const a1 = getVal(hi, 0);
    const v1 = getVal(hi, 1);
    const s2 = alpha * alpha;
    const s3 = s2 * alpha;
    const h00 = 2 * s3 - 3 * s2 + 1;
    const h10 = s3 - 2 * s2 + alpha;
    const h01 = -2 * s3 + 3 * s2;
    const h11 = s3 - s2;
    const out = new Array(stride);
    for (let k = 0; k < stride; k++) {
      out[k] = h00 * v0[k] + h10 * dt * b0[k] + h01 * v1[k] + h11 * dt * a1[k];
    }
    return isQuat ? quatNormalize(out) : out;
  }

  // LINEAR
  const v0 = getVal(lo, 1);
  const v1 = getVal(hi, 1);
  if (isQuat) return quatSlerp(v0, v1, alpha);
  const out = new Array(stride);
  for (let k = 0; k < stride; k++) out[k] = v0[k] + (v1[k] - v0[k]) * alpha;
  return out;
}

// Ramer-Douglas-Peucker simplification for [{ time, value: [x,y,z] }]
function simplifyTrack(points, tolerance) {
  if (points.length <= 2 || tolerance <= 0) return points;
  const keep = new Uint8Array(points.length);
  keep[0] = 1;
  keep[points.length - 1] = 1;

  function recurse(start, end) {
    if (end <= start + 1) return;
    const p0 = points[start];
    const p1 = points[end];
    const dt = p1.time - p0.time;
    let maxErr = -1;
    let maxIdx = -1;
    for (let i = start + 1; i < end; i++) {
      const pi = points[i];
      const u = dt > 1e-12 ? (pi.time - p0.time) / dt : 0;
      const ex = pi.value[0] - (p0.value[0] + (p1.value[0] - p0.value[0]) * u);
      const ey = pi.value[1] - (p0.value[1] + (p1.value[1] - p0.value[1]) * u);
      const ez = pi.value[2] - (p0.value[2] + (p1.value[2] - p0.value[2]) * u);
      const err = Math.max(Math.abs(ex), Math.abs(ey), Math.abs(ez));
      if (err > maxErr) {
        maxErr = err;
        maxIdx = i;
      }
    }
    if (maxErr > tolerance && maxIdx > start) {
      keep[maxIdx] = 1;
      recurse(start, maxIdx);
      recurse(maxIdx, end);
    }
  }

  recurse(0, points.length - 1);
  return points.filter((_, i) => keep[i]);
}

function parseBbmodelTargets(bbmodelPath) {
  const bb = JSON.parse(fs.readFileSync(path.resolve(bbmodelPath), 'utf8'));
  const groupById = new Map((bb.groups || []).map((g) => [g.uuid, g]));
  const targets = [];
  function walk(nodes, parentName) {
    for (const n of nodes || []) {
      if (typeof n === 'string') continue;
      const g = groupById.get(n.uuid) || n;
      if (g.export === false || g.visibility === false) continue;
      targets.push({
        name: g.name,
        originalParent: parentName,
        originBb: (g.origin || [0, 0, 0]).slice(0, 3),
        rotationBb: (g.rotation || [0, 0, 0]).slice(0, 3),
      });
      walk(n.children || [], g.name);
    }
  }
  walk(bb.outliner || [], null);
  return { name: bb.name || path.basename(bbmodelPath, '.bbmodel'), targets };
}

function roundNum(v, decimals = 3) {
  const f = 10 ** decimals;
  const r = Math.round(v * f) / f;
  return Object.is(r, -0) ? 0 : r;
}

function formatTimeKey(t) {
  const r = roundNum(t, 4);
  const s = String(r);
  return s.includes('.') ? s : `${s}.0`;
}

function convertGltfToGeckolib(inputPath, opts = {}) {
  const gltf = loadGltf(inputPath);
  const json = gltf.json;
  const animations = json.animations || [];
  if (animations.length === 0) {
    throw new Error(`No animations found in ${inputPath}`);
  }

  let anim;
  if (opts.clip !== null && opts.clip !== undefined) {
    const asNum = Number(opts.clip);
    anim = Number.isInteger(asNum) && animations[asNum]
      ? animations[asNum]
      : animations.find((a) => a.name === opts.clip);
    if (!anim) throw new Error(`Animation clip "${opts.clip}" not found in ${inputPath}`);
  } else {
    anim = animations[0];
  }

  const meta = json.extras?.faetouched || null;
  const scale = opts.scale ?? meta?.scale ?? (100 / 16);
  const rotateY180 = opts.rotateY180 ?? meta?.rotationY180 ?? true;

  const nodes = json.nodes || [];
  const nodeIndexByName = new Map();
  const cscParentByIdx = new Array(nodes.length).fill(-1);
  for (let i = 0; i < nodes.length; i++) {
    if (nodes[i].name) nodeIndexByName.set(nodes[i].name, i);
    for (const ch of nodes[i].children || []) {
      cscParentByIdx[ch] = i;
    }
  }

  // Decode rest TRS for every glTF node
  const restTRS = nodes.map((n) => {
    if (n.matrix) return mat4DecomposeTRS(n.matrix);
    return {
      t: (n.translation || [0, 0, 0]).slice(0, 3),
      q: quatNormalize(n.rotation || [0, 0, 0, 1]),
      s: (n.scale || [1, 1, 1]).slice(0, 3),
    };
  });

  // Compute rest world transforms in glTF space
  function computeWorldMatrices(trsList) {
    const worlds = new Array(nodes.length).fill(null);
    function getWorld(idx) {
      if (worlds[idx]) return worlds[idx];
      const local = mat4FromTRS(trsList[idx].t, trsList[idx].q, trsList[idx].s);
      const pIdx = cscParentByIdx[idx];
      worlds[idx] = pIdx >= 0 ? mat4Mul(getWorld(pIdx), local) : local;
      return worlds[idx];
    }
    for (let i = 0; i < nodes.length; i++) getWorld(i);
    return worlds;
  }

  const restWorlds = computeWorldMatrices(restTRS);

  // Determine target bone list and original parent hierarchy
  let targets;
  let modelName = 'model';
  if (opts.bbmodel) {
    const parsed = parseBbmodelTargets(opts.bbmodel);
    targets = parsed.targets;
    modelName = parsed.name;
  } else if (meta?.originalHierarchy) {
    targets = meta.originalHierarchy;
    modelName = path.basename(meta.sourceBbmodel || 'model', '.bbmodel');
  } else {
    // Fallback: use all non-virtual glTF skeleton/animated nodes directly
    const skinJoints = new Set((json.skins?.[0]?.joints) || []);
    targets = nodes
      .map((n, idx) => ({ n, idx }))
      .filter(({ n, idx }) => {
        if (!n.name) return false;
        if (n.extras?.faetouched_virtual || n.name.startsWith('_csc_')) return false;
        if (n.mesh !== undefined && !skinJoints.has(idx)) return false;
        return skinJoints.size === 0 || skinJoints.has(idx);
      })
      .map(({ n, idx }) => ({
        name: n.name,
        originalParent: cscParentByIdx[idx] >= 0 ? nodes[cscParentByIdx[idx]].name : null,
        originBb: null,
        rotationBb: [0, 0, 0],
      }));
  }

  // Decode animation samplers and map to node channels
  const decodedSamplers = anim.samplers.map((s) => {
    const inAcc = readAccessor(gltf, s.input);
    const outAcc = readAccessor(gltf, s.output);
    return {
      times: inAcc.data,
      values: outAcc.data,
      stride: outAcc.stride,
      interpolation: s.interpolation || 'LINEAR',
    };
  });

  const channelsByNode = new Map();
  let minTime = Infinity;
  let maxTime = 0;
  for (const ch of anim.channels) {
    const nodeIdx = ch.target.node;
    if (nodeIdx === undefined) continue;
    const sampler = decodedSamplers[ch.sampler];
    if (sampler.times.length > 0) {
      if (sampler.times[0] < minTime) minTime = sampler.times[0];
      if (sampler.times[sampler.times.length - 1] > maxTime) maxTime = sampler.times[sampler.times.length - 1];
    }
    if (!channelsByNode.has(nodeIdx)) channelsByNode.set(nodeIdx, {});
    channelsByNode.get(nodeIdx)[ch.target.path] = sampler;
  }

  if (!Number.isFinite(minTime)) minTime = 0;
  const fps = opts.fps ?? 30;
  const sceneFps = opts.sceneFps ?? 30;
  for (const [what, v] of [['--fps', fps], ['--scene-fps', sceneFps]]) {
    if (!(Number.isFinite(v) && v > 0)) throw new Error(`${what} must be a number above 0, not ${v}`);
  }
  const lastFrame = (maxTime - minTime) * sceneFps;
  for (const [what, v] of [['--start-frame', opts.startFrame], ['--end-frame', opts.endFrame]]) {
    if (v === null || v === undefined) continue;
    if (!Number.isFinite(v)) throw new Error(`${what} is not a number`);
    if (v < 0 || v > lastFrame + 0.5) throw new Error(`${what} ${v} is outside the clip, which has frames 0 to ${roundNum(lastFrame, 1)} at ${sceneFps} a second`);
  }
  const winStart = minTime + (opts.startFrame ?? 0) / sceneFps;
  const winEnd = opts.endFrame === null || opts.endFrame === undefined ? maxTime : minTime + opts.endFrame / sceneFps;
  if (winEnd <= winStart && maxTime > minTime) throw new Error('the frame window is empty: --end-frame must come after --start-frame');
  const duration = Math.max(0, winEnd - winStart);

  // Build sample timestamps at target FPS (always including exact 0 and duration)
  const sampleTimes = [];
  if (duration === 0) {
    sampleTimes.push(0);
  } else {
    const steps = Math.max(1, Math.round(duration * fps));
    for (let i = 0; i <= steps; i++) {
      sampleTimes.push((i / steps) * duration);
    }
  }

  function evalWorldMatricesAt(absTime) {
    const frameTRS = restTRS.map((r, idx) => {
      const chs = channelsByNode.get(idx);
      if (!chs) return r;
      return {
        t: chs.translation ? sampleChannel(chs.translation, absTime, false) : r.t,
        q: chs.rotation ? sampleChannel(chs.rotation, absTime, true) : r.q,
        s: chs.scale ? sampleChannel(chs.scale, absTime, false) : r.s,
      };
    });
    return computeWorldMatrices(frameTRS);
  }

  // The bind pose: where each joint stood when the mesh was skinned to it.
  const bindInverse = new Map();
  for (const skin of json.skins || []) {
    if (skin.inverseBindMatrices === undefined) continue;
    const { data } = readAccessor(gltf, skin.inverseBindMatrices);
    skin.joints.forEach((j, i) => { if (!bindInverse.has(j)) bindInverse.set(j, Array.from(data.slice(i * 16, i * 16 + 16))); });
  }
  // Without a bind matrix the node's own transform is all there is, and it may hold the first frame's pose.
  const unbound = targets.filter((t) => nodeIndexByName.has(t.name) && !bindInverse.has(nodeIndexByName.get(t.name))).map((t) => t.name);
  if (unbound.length > 0) {
    const which = unbound.length === targets.length ? 'every bone' : unbound.join(', ');
    if (targets.some((t) => t.originBb)) throw new Error(`The export has no bind matrix for ${which}, so its rest pose is unknown: export the mesh with its skin`);
    console.warn(`WARNING: no bind matrix for ${which}: the rest pose is taken from the nodes, which may hold a posed frame`);
  }
  const bindOf = (idx) => (bindInverse.has(idx) ? mat4InvertAffine(bindInverse.get(idx)) : restWorlds[idx]);

  // Optional --strip-root-z: remove uniform linear forward Z travel from the moving
  // character subtree (pelvis/body + all Cascadeur descendants) so a forward-moving
  // AutoPhysics multi-stride walk converts cleanly into an in-place Minecraft loop.
  // Or opts.rootPath: the creature's own way through the scene, [x, y, z] in scene units for every frame of it from 0
  // (a move with a leap in it, B-224); the clip is then what the body does about that moving place.
  if (opts.rootPath && opts.stripRootZ) throw new Error('take the travel out by stripRootZ or by rootPath, not both');
  if (opts.rootPath) {
    const need = Math.ceil((winEnd - minTime) * (opts.sceneFps ?? 30) - 1e-3);
    if (opts.rootPath.length <= need) throw new Error(`the path holds ${opts.rootPath.length} frames and the clip needs frame ${need}: the rest of the travel would stay in the clip`);
  }
  let stripInfo = null;
  if (opts.stripRootZ || opts.rootPath) {
    const roots = ['body', 'pelvis', 'hips'].filter((n) => nodeIndexByName.has(n)).map((n) => nodeIndexByName.get(n));
    const isUnder = (idx, top) => { for (let p = cscParentByIdx[idx]; p >= 0; p = cscParentByIdx[p]) if (p === top) return true; return false; };
    // The topmost of them, so nothing that carries the legs is left behind with the travel.
    const rootIdx = roots.find((r) => !roots.some((o) => isUnder(r, o)));
    if (rootIdx === undefined) {
      throw new Error('--strip-root-z or a root path found no body, pelvis or hips node to take the forward travel from');
    }
    const movingSubtree = new Set();
    const queue = [rootIdx];
    while (queue.length) {
      const cur = queue.pop();
      if (movingSubtree.has(cur)) continue;
      movingSubtree.add(cur);
      for (const ch of nodes[cur].children || []) queue.push(ch);
    }
    const wStart = evalWorldMatricesAt(winStart);
    const wEnd = evalWorldMatricesAt(winEnd);
    const z0 = wStart[rootIdx][14] - bindOf(rootIdx)[14];
    const z1 = wEnd[rootIdx][14] - bindOf(rootIdx)[14];
    stripInfo = { movingSubtree, z0, dz: z1 - z0 };
  }

  const targetRestRel = new Map();
  for (const t of targets) {
    const idx = nodeIndexByName.get(t.name);
    if (idx === undefined) continue;
    const pIdx = t.originalParent ? nodeIndexByName.get(t.originalParent) : undefined;
    const bind = bindOf(idx);
    const inv = mat4InvertAffine(bind);
    targetRestRel.set(t.name, { idx, pIdx, inv, pivot: [bind[12], bind[13], bind[14]] });
  }
  const turned = targets.filter((t) => (t.rotationBb || []).some((r) => Math.abs(r) > 1e-6)).map((t) => t.name);
  if (turned.length > 0) throw new Error(`These bones rest rotated, which this tool cannot convert: ${turned.join(', ')}`);
  const off = targets.filter((t) => t.originBb && targetRestRel.has(t.name)).map((t) => {
    const p = targetRestRel.get(t.name).pivot, s = rotateY180 ? -1 : 1;
    const want = [s * t.originBb[0] * scale, t.originBb[1] * scale, s * t.originBb[2] * scale];
    return { name: t.name, px: Math.hypot(p[0] - want[0], p[1] - want[1], p[2] - want[2]) / scale };
  }).filter((x) => x.px > 0.5).sort((a, b) => b.px - a.px);
  if (off.length > 0) {
    throw new Error(`The export's rest pose is not the model's: ${off.length} bones are off, the worst ${off[0].name} by ${roundNum(off[0].px, 1)} px. ` +
      'Either the model changed since the scene was made, or the export is in other units (--scale) or facing another way.');
  }

  // A model bone the export lacks would stand still in the game with nothing said.
  const missing = targets.filter((t) => !targetRestRel.has(t.name)).map((t) => t.name);
  if (missing.length > 0) {
    throw new Error(`The glTF has no node for ${missing.length} of the model's ${targets.length} bones: ${missing.join(', ')}`);
  }

  // Sample every frame and re-project into original hierarchy
  const rawTracks = new Map();
  for (const name of targetRestRel.keys()) {
    rawTracks.set(name, { rotation: [], position: [], scale: [], prevEuler: null });
  }

  for (const relTime of sampleTimes) {
    const absTime = winStart + relTime;
    const frameWorlds = evalWorldMatricesAt(absTime);
    if (stripInfo) {
      const u = duration > 0 ? relTime / duration : 0;
      let gone = [0, 0, stripInfo.z0 + stripInfo.dz * u];
      if (opts.rootPath) {
        const at = (absTime - minTime) * (opts.sceneFps ?? 30), i = Math.min(Math.floor(at + 1e-6), opts.rootPath.length - 1), j = Math.min(i + 1, opts.rootPath.length - 1);
        gone = opts.rootPath[i].map((v, k) => v + (opts.rootPath[j][k] - v) * Math.max(0, at - i));
      }
      for (const idx of stripInfo.movingSubtree) for (const k of [0, 1, 2]) frameWorlds[idx][12 + k] -= gone[k];
    }

    for (const [name, info] of targetRestRel.entries()) {
      // How the bone moves its cubes, seen from how its model parent moves its own: posed world times
      // inverse bind. The joints' own axes drop out, so it does not matter how the exporter turned them.
      const parent = info.pIdx !== undefined ? targets.find((t) => nodeIndexByName.get(t.name) === info.pIdx) : null;
      const parentInv = parent ? mat4InvertAffine(mat4Mul(frameWorlds[info.pIdx], targetRestRel.get(parent.name).inv)) : mat4Identity();
      const moved = mat4Mul(parentInv, mat4Mul(frameWorlds[info.idx], info.inv));
      const local = mat4DecomposeTRS(moved);
      if (Math.max(...local.s.map((v) => Math.abs(v - 1))) > 0.5) {
        throw new Error(`${name} is scaled by ${local.s.map((v) => roundNum(v, 2)).join(', ')}: the export is probably in other units`);
      }
      const qBb = rotateY180 ? [-local.q[0], local.q[1], -local.q[2], local.q[3]] : local.q;

      const eulerRad = quatToEulerZYX(qBb);
      // Bedrock / GeckoLib JSON negates X and Y relative to Blockbench internal
      const rotJsonRaw = [
        -eulerRad[0] * RAD2DEG,
        -eulerRad[1] * RAD2DEG,
        eulerRad[2] * RAD2DEG,
      ];
      const track = rawTracks.get(name);
      const rotUnwrapped = unwrapEulerDeg(rotJsonRaw, track.prevEuler);
      track.prevEuler = rotUnwrapped;

      // Where the pivot goes -> GeckoLib pixels
      const [x, y, z] = info.pivot;
      const dtGltf = [
        moved[0] * x + moved[4] * y + moved[8] * z + moved[12] - x,
        moved[1] * x + moved[5] * y + moved[9] * z + moved[13] - y,
        moved[2] * x + moved[6] * y + moved[10] * z + moved[14] - z,
      ];
      const posJson = rotateY180
        ? [dtGltf[0] / scale, dtGltf[1] / scale, -dtGltf[2] / scale]
        : [-dtGltf[0] / scale, dtGltf[1] / scale, dtGltf[2] / scale];

      const scaleJson = local.s;

      track.rotation.push({ time: relTime, value: rotUnwrapped });
      track.position.push({ time: relTime, value: posJson });
      track.scale.push({ time: relTime, value: scaleJson });
    }
  }

  // Prune static channels and optionally simplify curves
  const bonesOut = {};
  let totalKeyframes = 0;

  for (const [name, track] of rawTracks.entries()) {
    const boneEntry = {};

    const rotMoved = track.rotation.some(
      (p) => Math.max(Math.abs(p.value[0]), Math.abs(p.value[1]), Math.abs(p.value[2])) > 0.05
    );
    if (rotMoved) {
      const pts = opts.simplify !== false ? simplifyTrack(track.rotation, opts.toleranceDeg ?? 0.25) : track.rotation;
      boneEntry.rotation = {};
      for (const p of pts) {
        boneEntry.rotation[formatTimeKey(p.time)] = {
          vector: [roundNum(p.value[0], 2), roundNum(p.value[1], 2), roundNum(p.value[2], 2)],
        };
        totalKeyframes++;
      }
    }

    const posMoved = track.position.some(
      (p) => Math.max(Math.abs(p.value[0]), Math.abs(p.value[1]), Math.abs(p.value[2])) > 0.02
    );
    if (posMoved) {
      const pts = opts.simplify !== false ? simplifyTrack(track.position, opts.tolerancePx ?? 0.05) : track.position;
      boneEntry.position = {};
      for (const p of pts) {
        boneEntry.position[formatTimeKey(p.time)] = {
          vector: [roundNum(p.value[0], 3), roundNum(p.value[1], 3), roundNum(p.value[2], 3)],
        };
        totalKeyframes++;
      }
    }

    const scaleMoved = track.scale.some(
      (p) =>
        Math.max(Math.abs(p.value[0] - 1), Math.abs(p.value[1] - 1), Math.abs(p.value[2] - 1)) >
        (opts.toleranceScale ?? 0.002)
    );
    if (scaleMoved) {
      const pts = opts.simplify !== false ? simplifyTrack(track.scale, opts.toleranceScale ?? 0.002) : track.scale;
      boneEntry.scale = {};
      for (const p of pts) {
        boneEntry.scale[formatTimeKey(p.time)] = {
          vector: [roundNum(p.value[0], 3), roundNum(p.value[1], 3), roundNum(p.value[2], 3)],
        };
        totalKeyframes++;
      }
    }

    if (Object.keys(boneEntry).length > 0) {
      bonesOut[name] = boneEntry;
    }
  }

  const rawClipName = opts.name || anim.name || path.basename(inputPath, path.extname(inputPath));
  const animName = rawClipName.startsWith('animation.')
    ? rawClipName
    : `animation.${modelName}.${rawClipName.replace(/[^a-zA-Z0-9_.-]/g, '_')}`;

  const animObj = {
    animation_length: roundNum(duration, 4),
    bones: bonesOut,
  };
  if (opts.loop === true || opts.loop === 'hold_on_last_frame') {
    animObj.loop = opts.loop;
  }

  const outJson = {
    format_version: '1.8.0',
    animations: {
      [animName]: animObj,
    },
    geckolib_format_version: 2,
  };

  return {
    animationName: animName,
    duration: animObj.animation_length,
    animatedBones: Object.keys(bonesOut).length,
    totalKeyframes,
    travelPx: stripInfo ? Math.abs(stripInfo.dz) / scale : null, // how far the scene moved, taken out of the clip
    json: outJson,
  };
}

if (require.main === module) {
  try {
    const opts = parseArgs(process.argv.slice(2));
    if (opts.help || !opts.input) {
      console.log('Usage: node tools/gltf-to-geckolib.js <input.glb|.gltf> [output.animation.json] [--bbmodel <path>] [--name <animation.mod.clip>] [--fps 30] [--scene-fps 30] [--loop true|false|hold] [--start-frame N] [--end-frame M] [--strip-root-z] [--tolerance-deg 0.25] [--no-simplify]');
      process.exit(opts.help ? 0 : 1);
    }
    const res = convertGltfToGeckolib(opts.input, opts);
    const outPath = opts.output
      ? path.resolve(opts.output)
      : path.join(path.dirname(path.resolve(opts.input)), `${path.basename(opts.input, path.extname(opts.input))}.animation.json`);
    fs.mkdirSync(path.dirname(outPath), { recursive: true });
    fs.writeFileSync(outPath, JSON.stringify(res.json, null, '\t') + '\n', 'utf8');
    console.log(`Wrote ${outPath}`);
    console.log(`  Animation: ${res.animationName} | Length: ${res.duration}s | Bones: ${res.animatedBones} | Keyframes: ${res.totalKeyframes}`);
  } catch (err) {
    console.error(`Error: ${err.message}`);
    process.exit(1);
  }
}

module.exports = { convertGltfToGeckolib, quatToEulerZYX, unwrapEulerDeg, simplifyTrack, loadGltf };
