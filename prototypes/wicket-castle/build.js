// Builds the first draft of Wicket's castle and draws it without the game. See README.md.
//   node prototypes/wicket-castle/build.js [--look <views>] [--open] [--assets <assets/minecraft>] [--to <folder>] [--zip <file>] [--size 1280x720]
'use strict';
const fs = require('fs');
const path = require('path');
const { Grid } = require('./grid.js');
const { light } = require('./light.js');
const castle = require('./castle.js');
const eye = require('./eye.js');
const flight = require('./flight.js');

const ROOT = path.join(__dirname, '..', '..');

/** Every name is looked up in the game's own list, as AGENTS.md asks. */
function check(grid) {
  const known = new Set(fs.readFileSync(path.join(ROOT, 'reference/dumps/block.txt'), 'utf8').split(/\r?\n/));
  const wrong = [...new Set([...grid.names, ...Object.entries(flight.PLAN.gate.rests).flat()].map((n) => n.split('[')[0]))].filter((n) => !known.has(n));
  if (wrong.length) throw new Error('no such block: ' + wrong.join(', '));
}

const FULL = (UP) => -UP * 180 / Math.PI;
const VIEWS = {
  far: () => ({ ...eye.EYE, yaw: 180, pitch: FULL(eye.UP), fov: eye.FOV * 180 / Math.PI }),
  near: () => ({ x: 14, y: 104, z: 78, yaw: 170, pitch: -14, fov: 70 }),
  gate: () => ({ x: 0.5, y: 103, z: 44, yaw: 180, pitch: -8, fov: 70 }),
  side: () => ({ x: 120, y: 150, z: 110, yaw: 132, pitch: 14, fov: 60 }),
  back: () => ({ x: -70, y: 130, z: -90, yaw: -38, pitch: 5, fov: 65 }),
  arrive: () => ({ x: 0.5, y: 102.62, z: 4.5, yaw: 180, pitch: 0, fov: 70 }),
  hall: () => ({ x: 0.5, y: 103.5, z: 20, yaw: 180, pitch: -18, fov: 80 }),
  nave: () => ({ x: 0.5, y: 103, z: 1.5, yaw: 0, pitch: -24, fov: 85 }),
};

/** A view by its name, or `way5.5` and `short1`: the eye at that second of the long or the short way in, with the gate as it stands. */
function view(name) {
  const [, way, second] = /^(way|short)([\d.]+)$/.exec(name) || [];
  if (!way) return VIEWS[name]();
  const w = way === 'way' ? flight.LONG : flight.SHORT, [x, y, z, yaw, pitch] = flight.at(w, +second), whole = w.keys.at(-1)[0], k = way === 'way' ? Math.min(1, +second / whole) : 1;
  return { x, y, z, yaw, pitch, fov: eye.FOV * 180 / Math.PI * (1 - k) + 70 * k };
}

const mix = (a, b, k) => a.map((v, i) => v + (b[i] - v) * k);
/** The night as Wicket colours it when no shader does: the painting's sky, from the horizon up. */
const AIR = {
  colour(up) {
    const k = Math.min(1, Math.max(0, up / 0.42));
    return k < 0.3 ? mix([72, 68, 128], [42, 44, 96], k / 0.3) : k < 0.6 ? mix([42, 44, 96], [15, 21, 56], (k - 0.3) / 0.3) : mix([15, 21, 56], [5, 7, 26], (k - 0.6) / 0.4);
  },
  fog: { from: 170, to: 900, colour: [60, 60, 118] },
};

function main() {
  const args = process.argv.slice(2), given = (n, other) => args.includes(n) ? args[args.indexOf(n) + 1] : other;
  const clock = Date.now(), said = (t) => console.log(`${((Date.now() - clock) / 1000).toFixed(1)} s  ${t}`);
  const grid = new Grid();
  castle.build(grid);
  try {
    require('./hall.js').build(grid);
  } catch (e) {
    if (e.code !== 'MODULE_NOT_FOUND') throw e;
  }
  check(grid);
  flight.check(grid);
  // as it stands in the castle: each leaf turned by half a circle (`Leaf.java`). In the file it is shut
  if (args.includes('--open')) {
    if (args.includes('--zip')) throw new Error('the castle\'s file has the gate shut');
    const { from, to, of, rests } = flight.PLAN.gate, leaves = [];
    grid.fill(...from, ...to, (x, y, z) => {
      const b = grid.get(x, y, z);
      if (!of.includes(b.split('[')[0])) return undefined;
      if (2 * x <= from[0] + to[0]) leaves.push([2 * from[0] - 1 - x, y, 2 * from[2] - 1 - z, rests[b] ?? b]);
      if (2 * x >= from[0] + to[0]) leaves.push([2 * to[0] + 1 - x, y, 2 * from[2] - 1 - z, rests[b] ?? b]);
      return 'air';
    });
    for (const [x, y, z, b] of leaves) grid.set(x, y, z, b);
  }
  said(`built, ${grid.names.length} kinds of blocks`);
  const lit = light(grid);
  said('lit');
  const to = given('--to', path.join(ROOT, 'local/temp/castle'));
  fs.mkdirSync(to, { recursive: true });
  const zip = given('--zip');
  if (zip) {
    const n = require('./anvil.js').write(grid, lit, zip, flight.PLAN, castle.BOATS);
    said(`${zip}: ${(n / 1024).toFixed(0)} KB`);
  }
  const look = given('--look');
  if (!look) return;
  const { Models, draw, readPng } = require('./draw.js'), { writePng } = require('../../tools/png-rgba.js');
  const models = new Models(given('--assets', path.join(ROOT, 'local/temp/mc/assets/minecraft'))), [w, h] = given('--size', '1280x720').split('x').map(Number);
  for (const v of look.split(',')) {
    const picture = args.includes('--fine') ? finer(draw(grid, lit, models, view(v), w * 2, h * 2, AIR), w, h) : draw(grid, lit, models, view(v), w, h, AIR);
    fs.writeFileSync(path.join(to, v + '.png'), writePng({ w, h, px: Buffer.from(picture.px) }));
    said(v);
    if (v === 'far' && args.includes('--painting')) compare(picture, readPng(given('--painting')), w, h, to, writePng, said);
  }
}

/** Four rays to a pixel. */
function finer(picture, w, h) {
  const px = new Uint8Array(w * h * 4);
  for (let y = 0; y < h; y++) {
    for (let x = 0; x < w; x++) {
      for (let i = 0; i < 4; i++) {
        let sum = 0;
        for (const [a, b] of [[0, 0], [1, 0], [0, 1], [1, 1]]) sum += picture.px[((y * 2 + b) * w * 2 + x * 2 + a) * 4 + i];
        px[(y * w + x) * 4 + i] = sum / 4;
      }
    }
  }
  return { px };
}

/** The painting and the real castle side by side, and the one half seen through the other. */
function compare(picture, painting, w, h, to, writePng, said) {
  if (painting.w !== w || painting.h !== h) throw new Error(`the painting is ${painting.w} by ${painting.h}`);
  const px = Buffer.alloc(w * h * 2 * 4);
  for (let y = 0; y < h; y++) {
    for (let x = 0; x < w; x++) {
      const o = (y * w + x) * 4;
      painting.px.slice(o, o + 4).forEach((v, i) => { px[(y * 2 * w + x) * 4 + i] = v; });
      Buffer.from(picture.px.subarray(o, o + 4)).copy(px, (y * 2 * w + w + x) * 4);
    }
  }
  fs.writeFileSync(path.join(to, 'both.png'), writePng({ w: w * 2, h, px }));
  const mixed = Buffer.alloc(w * h * 4);
  for (let i = 0; i < mixed.length; i++) mixed[i] = (i & 3) === 3 ? 255 : painting.px[i] + picture.px[i] >> 1;
  fs.writeFileSync(path.join(to, 'mixed.png'), writePng({ w, h, px: mixed }));
  said('both, side by side');
}

main();
