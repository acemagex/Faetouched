#!/usr/bin/env node
// Checks a stave pattern modelled in Blockbench and prints it as the boxes a `stint:carve` guide takes.
//
//   node tools/stave-boxes.js <file.bbmodel> [--size x,y,z]
//
// A stave pattern is a set of whole cells inside the wood, 16 cells to a block (Stint's contract,
// "The workpiece is a mask of cells"). A guide's boxes are half-open {x0, y0, z0, x1, y1, z1} in cells
// (Carving.guide), which is a Blockbench cube's `from` and `to` as they stand. So the rules a model must keep:
// every exported cube on whole numbers, unrotated, inside the log, and all of them one connected piece.
// Cubes that are not exported (their own switch, or their group's) are left out: the template's reference frame.
// Exit 0 and the boxes when the model keeps the rules; exit 1 and every broken rule when it does not.
'use strict';
const fs = require('fs');

const args = process.argv.slice(2);
let file = null;
let size = [16, 32, 16];
for (let i = 0; i < args.length; i++) {
  if (args[i] === '--size') {
    size = String(args[++i] || '').split(',').map(Number);
    if (size.length !== 3 || size.some(n => !Number.isInteger(n) || n < 1)) { console.error('stave-boxes: --size takes three whole numbers, x,y,z in cells'); process.exit(2); }
  } else if (!file) file = args[i];
  else { console.error('stave-boxes: one file at a time'); process.exit(2); }
}
if (!file) { console.error('usage: node tools/stave-boxes.js <file.bbmodel> [--size x,y,z]'); process.exit(2); }

let model;
try {
  let text = fs.readFileSync(file, 'utf8');
  if (text.charCodeAt(0) === 0xFEFF) text = text.slice(1);
  model = JSON.parse(text);
} catch (e) { console.error('stave-boxes: cannot read ' + file + ': ' + e.message); process.exit(2); }

// Which cubes sit under a group that is not exported. Blockbench 5 keeps groups in a flat list and the tree in
// `outliner` as uuids; older files keep each group inline in the tree.
const groupOff = new Map();
for (const g of model.groups || []) groupOff.set(g.uuid, g.export === false);
const hidden = new Set();
(function walk(nodes, off) {
  for (const n of nodes || []) {
    if (typeof n === 'string') { if (off) hidden.add(n); continue; }
    const mine = off || n.export === false || groupOff.get(n.uuid) === true;
    walk(n.children, mine);
  }
})(model.outliner, false);

const problems = [];
const boxes = [];
let skipped = 0;
for (const e of model.elements || []) {
  if (e.export === false || hidden.has(e.uuid)) { skipped++; continue; }
  if (e.type && e.type !== 'cube') { problems.push('"' + e.name + '" is a ' + e.type + ', not a cube: a pattern is cubes only'); continue; }
  const name = '"' + e.name + '"';
  const from = e.from || [], to = e.to || [];
  const lo = [0, 1, 2].map(i => Math.min(from[i], to[i]));
  const hi = [0, 1, 2].map(i => Math.max(from[i], to[i]));
  let ok = true;
  if ([...lo, ...hi].some(n => !Number.isInteger(n))) { problems.push(name + ' is not on whole cells: from ' + JSON.stringify(from) + ' to ' + JSON.stringify(to)); ok = false; }
  if ((e.rotation || []).some(r => r !== 0)) { problems.push(name + ' is rotated ' + JSON.stringify(e.rotation) + ': cells cannot turn'); ok = false; }
  if (e.inflate) { problems.push(name + ' is inflated by ' + e.inflate + ': set Inflate to 0'); ok = false; }
  if (ok && [0, 1, 2].some(i => lo[i] < 0 || hi[i] > size[i])) { problems.push(name + ' reaches outside the log (' + size.join(' x ') + '): from ' + JSON.stringify(lo) + ' to ' + JSON.stringify(hi)); ok = false; }
  if (ok && [0, 1, 2].some(i => hi[i] === lo[i])) { problems.push(name + ' is flat: it holds no cell'); ok = false; }
  if (ok) boxes.push([...lo, ...hi]);
}
if (!boxes.length && !problems.length) problems.push('no exported cube: the pattern is empty');

// One piece: every cell reachable from the first through shared faces.
let cells = 0;
if (!problems.length) {
  const [nx, ny, nz] = size;
  const on = new Uint8Array(nx * ny * nz);
  const at = (x, y, z) => (y * nz + z) * nx + x;
  for (const b of boxes) for (let y = b[1]; y < b[4]; y++) for (let z = b[2]; z < b[5]; z++) for (let x = b[0]; x < b[3]; x++) on[at(x, y, z)] = 1;
  let first = -1;
  for (let i = 0; i < on.length; i++) if (on[i]) { cells++; if (first < 0) first = i; }
  const stack = [first];
  on[first] = 2;
  let reached = 0;
  while (stack.length) {
    const i = stack.pop();
    reached++;
    const x = i % nx, z = Math.floor(i / nx) % nz, y = Math.floor(i / (nx * nz));
    const next = [];
    if (x > 0) next.push(i - 1);
    if (x < nx - 1) next.push(i + 1);
    if (z > 0) next.push(i - nx);
    if (z < nz - 1) next.push(i + nx);
    if (y > 0) next.push(i - nx * nz);
    if (y < ny - 1) next.push(i + nx * nz);
    for (const j of next) if (on[j] === 1) { on[j] = 2; stack.push(j); }
  }
  if (reached !== cells) problems.push('the pattern is in more than one piece: ' + (cells - reached) + ' of its ' + cells + ' cells do not touch the rest by a face');
}

if (problems.length) {
  console.error('stave-boxes: ' + file + ' breaks ' + problems.length + ' rule(s):');
  for (const p of problems) console.error('  - ' + p);
  process.exit(1);
}
console.log('stave-boxes: OK. ' + boxes.length + ' cube(s), ' + cells + ' cells, log ' + size.join(' x ') + (skipped ? ', ' + skipped + ' reference cube(s) left out' : '') + '.');
console.log(JSON.stringify({ boxes }));
