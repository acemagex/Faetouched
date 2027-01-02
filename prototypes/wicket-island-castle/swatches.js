// Boards of blocks side by side by night, each four wide and three high with its name under it: for choosing materials by eye.
//   node prototypes/wicket-island-castle/swatches.js <board.png> [--how shader|game] [--columns 12] <block> <block> ...
//   node prototypes/wicket-island-castle/swatches.js <board.png> --list <a file with one block to a line>
'use strict';
const fs = require('fs');
const path = require('path');
const { Grid } = require('./grid.js');
const { Models, readPng } = require('./models.js');
const { Drawer } = require('./draw.js');
const { writePng } = require('../../tools/png-rgba.js');

const ROOT = path.join(__dirname, '..', '..'), ASSETS = process.env.CASTLE_ASSETS || path.join(ROOT, 'local/temp/assets');

/** Writes with the game's own letters. */
class Letters {
  constructor(assets = ASSETS) {
    const p = readPng(path.join(assets, 'minecraft/textures/font/ascii.png'));
    Object.assign(this, p);
    this.cell = p.w / 16;
  }

  write(pic, x, y, text, colour = [220, 225, 245], size = 1) {
    let at = x;
    for (const ch of text) {
      const n = ch.charCodeAt(0), u = (n & 15) * this.cell, v = (n >> 4) * this.cell;
      let last = ch === ' ' ? 3 : 0;
      for (let j = 0; j < this.cell; j++) for (let i = 0; i < this.cell; i++) {
        if (this.px[((v + j) * this.w + u + i) * 4 + 3] < 128) continue;
        last = Math.max(last, i);
        for (let a = 0; a < size; a++) for (let b = 0; b < size; b++) {
          const X = at + i * size + a, Y = y + j * size + b;
          if (X >= 0 && Y >= 0 && X < pic.w && Y < pic.h) pic.px.set([...colour, 255], (Y * pic.w + X) * 4);
        }
      }
      at += (last + 2) * size;
    }
    return at;
  }
}

const AIR = { how: 'shader', sky: [[-1, [8, 10, 26]], [0, [24, 28, 62]], [1, [8, 10, 30]]], moon: [-0.45, 0.75, 0.6] };

const glass = (n) => /glass$|leaves|_bars|cloud/.test(n);

async function main() {
  const args = process.argv.slice(2), file = args.shift();
  let how = 'shader', columns = 12, names = [];
  while (args.length) {
    const a = args.shift();
    if (a === '--how') how = args.shift();
    else if (a === '--columns') columns = Number(args.shift());
    else if (a === '--list') names.push(...fs.readFileSync(args.shift(), 'utf8').split(/\r?\n/).map((l) => l.trim()).filter((l) => l && !l.startsWith('#')));
    else names.push(a);
  }
  const grid = new Grid(), rows = Math.ceil(names.length / columns), models = new Models(ASSETS), W = 5, H = 4, low = 100;
  const kept = [], whole = new Map(), states = new Map();
  for (const n of names) {
    try {
      const full = models.usual(n);
      states.set(n, full);
      whole.set(n, models.solid(models.pieces(full).pieces));
      kept.push(n);
    } catch (e) {
      console.log(`left out: ${n}: ${e.message.split(',')[0]}`);
    }
  }
  kept.forEach((n, i) => {
    const x = (i % columns) * W - Math.floor(columns * W / 2), y = low + (rows - 1 - Math.floor(i / columns)) * H;
    if (whole.get(n) || glass(n)) grid.fill(x, y + 1, 0, x + 3, y + 3, 0, states.get(n));
    else {
      // what is no whole block stands three times before a dark wall: alone, and as a pair one above the other
      const two = (k, a) => states.get(n).replace(new RegExp('\\b' + k + '=\\w+'), k + '=' + a), s = states.get(n);
      grid.fill(x, y + 1, -1, x + 3, y + 3, -1, 'deepslate_bricks');
      grid.set(x, y + 1, 0, s);
      grid.set(x + 2, y + 1, 0, s);
      grid.set(x + 2, y + 2, 0, /half=lower/.test(s) ? two('half', 'upper') : /part=/.test(s) ? two('part', 'top') : s);
    }
    // a lamp before the right part, to see it by warm light too
    grid.set(x + 3, y + 1, 1, 'light[level=9]');
  });
  const drawer = new Drawer(grid, models, 4);
  drawer.light();
  const px = 32, w = columns * W * px, h = rows * H * px, far = 400;
  const pic = await drawer.draw({ x: -0.5, y: low + rows * H / 2, z: far, yaw: 180, pitch: 0, fov: 2 * Math.atan(rows * H / 2 / (far - 1)) * 180 / Math.PI }, w, h, { ...AIR, how });
  drawer.close();
  const letters = new Letters();
  kept.forEach((n, i) => {
    const x = (i % columns) * W * px + 2, y = Math.floor(i / columns) * H * px + 3 * px, [mod, id] = n.replace('minecraft:', ':').split(':'), t = id ?? mod;
    letters.write(pic, x + 14, y + 3, t.replace(/\[.*/, '').slice(0, 27));
    if (id) letters.write(pic, x + 14, y + 14, mod, [140, 150, 190]);
    letters.write(pic, x + 14, y + 23, t.replace(/\[.*/, '').slice(27), [200, 205, 230]);
  });
  fs.writeFileSync(file, writePng(pic));
  if (models.odd.size) console.log([...models.odd].slice(0, 20).join('\n'));
  console.log(`${file}: ${kept.length} blocks, ${w} by ${h}`);
}

module.exports = { Letters, ASSETS };
if (require.main === module) main();
