#!/usr/bin/env node
'use strict';
// A contact sheet of a move in Cascadeur's current tab, with the camera going along with the creature (B-224). The
// bridge's own contact sheet frames the whole travel, which leaves the creature a few pixels high.
//
//   node tools/cascadeur-sheet.js <out.png> --path <x.path.json> --frames 24,28,34 [--view right|left|front|back|three_quarter]
//     --frames a-b:step   a range                 --cell 360     width of a picture
//     --columns 6                                 --far 900      the camera's distance in cm
//     --height 190        what it looks at, above the creature's own place; --ahead 60, before it
//     --still             the camera stays at the first frame's place, to see what slides
//   The frame numbers are printed, in reading order.

const fs = require('fs');
const { tempDirTillExit } = require('./temp.js');
const path = require('path');
const { call } = require('./cascadeur.js');
const { readPng, writePng } = require('./png-rgba.js');

const VIEWS = { right: [-1, 0.06, 0], left: [1, 0.06, 0], front: [0, 0.1, 1], back: [0, 0.1, -1], three_quarter: [-0.7, 0.22, 0.7] };

function framesOf(text) {
  return text.split(',').flatMap((part) => {
    const m = /^(\d+)-(\d+)(?::(\d+))?$/.exec(part);
    if (!m) return [Number(part)];
    const out = [];
    for (let f = Number(m[1]); f <= Number(m[2]); f += Number(m[3] || 1)) out.push(f);
    return out;
  });
}

// Pictures of one size, side by side in rows.
function join(pictures, columns) {
  const { w, h } = pictures[0], gap = 4, rows = Math.ceil(pictures.length / columns);
  const W = columns * w + (columns - 1) * gap, H = rows * h + (rows - 1) * gap, px = Buffer.alloc(W * H * 4, 255);
  pictures.forEach((p, i) => {
    if (p.w !== w || p.h !== h) throw new Error('the pictures differ in size');
    const x = (i % columns) * (w + gap), y = Math.floor(i / columns) * (h + gap);
    for (let r = 0; r < h; r++) p.px.copy(px, ((y + r) * W + x) * 4, r * w * 4, (r + 1) * w * 4);
  });
  return { w: W, h: H, px };
}

async function main(argv) {
  const opt = (n, d) => { const i = argv.indexOf(n); return i < 0 ? d : argv.splice(i, 2)[1]; };
  const still = argv.includes('--still') && !!argv.splice(argv.indexOf('--still'), 1);
  const file = opt('--path'), frames = framesOf(opt('--frames', '')), view = VIEWS[opt('--view', 'right')];
  const cell = Number(opt('--cell', 360)), columns = Number(opt('--columns', 6)), far = Number(opt('--far', 900));
  const height = Number(opt('--height', 190)), ahead = Number(opt('--ahead', 60)), out = argv[0];
  if (!out || !file || !view || !frames.length || frames.some((f) => !(f >= 0))) throw new Error('usage: see the head of the file');
  const at = JSON.parse(fs.readFileSync(file, 'utf8')).path, dir = tempDirTillExit('leshy-sheet-');
  const calls = frames.flatMap((f) => {
    const [x, y, z] = at[still ? frames[0] : f], target = [x, y + height, z + ahead];
    return [
      { tool: 'camera', arguments: { action: 'set', target, position: target.map((v, i) => v + view[i] * far) } },
      { tool: 'render', arguments: { action: 'image', frame: f, width: cell, height: Math.round(cell * 0.8), path: path.join(dir, `${f}.png`), overwrite: true } },
    ];
  });
  for (let i = 0; i < calls.length; i += 16) { // small batches: Cascadeur runs them on the thread that draws its window
    const r = await call('batch', { calls: calls.slice(i, i + 16), timeout: 110 }, 120);
    const text = (r.content || []).map((c) => c.text || '').join('\n');
    if (r.isError || /"ok": false/.test(text)) throw new Error(`Cascadeur: ${text.slice(0, 1500)}`);
  }
  fs.writeFileSync(out, writePng(join(frames.map((f) => readPng(path.join(dir, `${f}.png`))), columns)));
  console.log(`${out}: ${frames.join(' ')}`);
}

if (require.main === module) main(process.argv.slice(2)).catch((e) => { console.error(e.message); process.exitCode = 1; });
module.exports = { framesOf, join };
