// Makes the placeholder pictures of Nock's bows without a string (issue 55), so that they are told apart from the strung
// one, which wears the game's bow: suite/nock/src/main/resources/assets/nock/textures/item/rough_bow.png (thick and
// nearly straight, fresh from the knife), rough_bow_tillered.png (slender and bent, with a grip) and longbow_unstrung.png
// (dark as the finished bow, the ends of its torn string hanging from its tips), 16 by 16.
// The author may paint over any of them; this script then refuses to write that one unless told --force.
//   node tools/nock-bow-art.js [--force]
'use strict';
const fs = require('fs');
const path = require('path');
const { readPng, writePng } = require('./png-rgba.js');

const DIR = path.join(__dirname, '..', 'suite', 'nock', 'src', 'main', 'resources', 'assets', 'nock', 'textures', 'item');
const N = 16;

// A bow lies as the game's does: its ends at the lower left and the upper right, its back to the upper left.
// `belly` is how far its middle stands off the line between the ends, `thick` half its width there, both in pixels.
const BOWS = {
  'rough_bow.png': { from: [2, 14], to: [14, 2], belly: 1.2, thick: 1.5, taper: 0.25, wood: [[222, 190, 134], [196, 158, 101], [160, 121, 72]], edge: [104, 74, 42], grip: null },
  'rough_bow_tillered.png': { from: [2, 14.5], to: [14.5, 2], belly: 3.6, thick: 0.8, taper: 0.2, wood: [[190, 142, 84], [160, 113, 61], [128, 87, 45]], edge: [74, 48, 24], grip: [116, 44, 36] },
  'longbow_unstrung.png': { from: [2, 14.5], to: [14.5, 2], belly: 3.6, thick: 0.8, taper: 0.2, wood: [[150, 112, 54], [120, 87, 38], [88, 63, 27]], edge: [50, 35, 15], grip: null,
    string: [[14, 3], [14, 4], [13, 5], [13, 6], [14, 7], [3, 14], [4, 14], [5, 13], [6, 14]] },
};
const STEPS = 200;
const STRING = [214, 214, 208];

function picture(bow) {
  const px = Buffer.alloc(N * N * 4);
  const [x0, y0] = bow.from, [x1, y1] = bow.to;
  const long = Math.hypot(x1 - x0, y1 - y0), ux = (x1 - x0) / long, uy = (y1 - y0) / long;
  // the bow's middle line, from end to end
  const line = Array.from({ length: STEPS + 1 }, (_, i) => {
    const t = i / STEPS, off = bow.belly * (1 - (2 * t - 1) ** 2);
    return { t, x: x0 + ux * long * t + uy * off, y: y0 + uy * long * t - ux * off };
  });
  for (let y = 0; y < N; y++) {
    for (let x = 0; x < N; x++) {
      const cx = x + 0.5, cy = y + 0.5;
      const near = line.reduce((a, b) => (Math.hypot(b.x - cx, b.y - cy) < Math.hypot(a.x - cx, a.y - cy) ? b : a));
      const away = Math.hypot(near.x - cx, near.y - cy), half = bow.thick * (1 - bow.taper * Math.abs(2 * near.t - 1));
      if (away > half + 0.75) continue;
      // light falls on its back, to the upper left
      const side = (near.x - cx + near.y - cy) / half;
      const wood = bow.grip && Math.abs(near.t - 0.5) < 0.1 ? bow.grip : bow.wood[side > 0.5 ? 0 : side > -0.5 ? 1 : 2];
      px.set([...(away > half ? bow.edge : wood), 255], (y * N + x) * 4);
    }
  }
  for (const [x, y] of bow.string || []) px.set([...STRING, 255], (y * N + x) * 4);
  return { w: N, h: N, px };
}

let refused = false;
for (const [name, bow] of Object.entries(BOWS)) {
  const out = path.join(DIR, name), made = picture(bow);
  if (fs.existsSync(out)) {
    let same = false;
    try {
      same = readPng(out).px.equals(made.px);
    } catch (e) {
      // of another kind than this script writes, so not its own
    }
    if (same) {
      console.log(`nock-bow-art: ${name} is up to date`);
      continue;
    }
    if (!process.argv.includes('--force')) {
      console.log(`nock-bow-art: ${name} is not this script's (the author's?); --force writes over it`);
      refused = true;
      continue;
    }
  }
  fs.mkdirSync(DIR, { recursive: true });
  fs.writeFileSync(out, writePng(made));
  console.log('nock-bow-art: wrote ' + path.relative(process.cwd(), out));
}
process.exitCode = refused ? 1 : 0;
