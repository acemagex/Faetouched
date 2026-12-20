#!/usr/bin/env node
'use strict';
// Compares two versions of a Blockbench model in which boxes were meant only to change bone (B-213, the Leshy's feet):
//   node tools/bbmodel-rebone-check.js <before.bbmodel> <after.bbmodel>
// Prints the new bones and the boxes that moved to another bone. Exits 1 when anything else differs: a box added, lost,
// reshaped, turned or painted from another place, an old bone moved, turned, renamed or hung elsewhere, a changed
// texture size. What it does not compare: animations, colours, the order of things, editor settings.
const fs = require('fs');
const { readBones } = require('./mob-export.js');

function compare(before, after) {
  const faults = [], moved = [], added = [];
  const a = readBones(before), b = readBones(after);
  const oldBones = new Map(a.map((x) => [x.name, x])), newBones = new Map(b.map((x) => [x.name, x]));
  for (const [name, x] of oldBones) {
    const y = newBones.get(name);
    if (!y) { faults.push(`bone ${name} is gone`); continue; }
    if (y.parent !== x.parent) faults.push(`bone ${name} hangs on ${y.parent}, not ${x.parent}`);
    if (String(x.origin) !== String(y.origin)) faults.push(`bone ${name} has its pivot at ${y.origin}, not ${x.origin}`);
    if (String(x.rotation) !== String(y.rotation)) faults.push(`bone ${name} rests turned by ${y.rotation}, not ${x.rotation}`);
  }
  for (const y of b) if (!oldBones.has(y.name)) added.push({ name: y.name, parent: y.parent, pivot: y.origin, boxes: y.cubes.length });
  const boxes = (bones) => {
    const out = new Map();
    for (const bone of bones) for (const c of bone.cubes) {
      if (out.has(c.name)) throw new Error(`two boxes are named ${c.name}`);
      out.set(c.name, { bone: bone.name, c });
    }
    return out;
  };
  const shape = (c) => {
    const turned = (c.rotation || []).some((r) => r);
    return JSON.stringify([c.from, c.to, c.inflate || 0, turned ? [c.rotation, c.origin] : 0, c.uv_offset || [0, 0], !!c.mirror_uv]);
  };
  const was = boxes(a), now = boxes(b);
  for (const [name, x] of was) {
    const y = now.get(name);
    if (!y) { faults.push(`box ${name} is gone`); continue; }
    if (shape(x.c) !== shape(y.c)) faults.push(`box ${name} changed: ${shape(x.c)} is now ${shape(y.c)}`);
    if (x.bone !== y.bone) moved.push({ name, from: x.bone, to: y.bone });
  }
  for (const name of now.keys()) if (!was.has(name)) faults.push(`box ${name} is new`);
  if (String([before.resolution.width, before.resolution.height]) !== String([after.resolution.width, after.resolution.height])) faults.push('the texture size changed');
  return { faults, moved, added };
}

if (require.main === module) {
  const [before, after] = process.argv.slice(2);
  if (!before || !after) { console.error('usage: node tools/bbmodel-rebone-check.js <before.bbmodel> <after.bbmodel>'); process.exit(2); }
  try {
    const r = compare(JSON.parse(fs.readFileSync(before, 'utf8')), JSON.parse(fs.readFileSync(after, 'utf8')));
    for (const x of r.added) console.log(`new bone ${x.name} in ${x.parent}, pivot ${x.pivot.join(', ')}, ${x.boxes} boxes`);
    for (const x of r.moved) console.log(`moved ${x.name}: ${x.from} -> ${x.to}`);
    for (const x of r.faults) console.error(`FAULT: ${x}`);
    console.log(`${r.added.length} new bones, ${r.moved.length} boxes moved, ${r.faults.length} faults`);
    process.exit(r.faults.length ? 1 : 0);
  } catch (e) { console.error(`bbmodel-rebone-check: ${e.message}`); process.exit(1); }
}

module.exports = { compare };
