// Single frames of the picture as PNG files, each painted pixel `dot` screen pixels wide.
//   node prototypes/wicket-island-castle/stills.js 0 0.5 1 [--dot 3] [--wide 640] [--from local/temp/picture] [--to local/temp/stills]
// With --stand 10 it looks at ten seconds in which loading stands still at each of these values, and says how much moves meanwhile.
'use strict';
const fs = require('fs');
const path = require('path');
const { readPng } = require('./models.js');
const { Player } = require('./play.js');
const { writePng } = require('../../tools/png-rgba.js');

function load(from) {
  const about = JSON.parse(fs.readFileSync(path.join(from, 'picture.json'), 'utf8')), sheets = {};
  for (const n of ['sky', 'dark', 'full', 'gold', 'when', ...about.strips.map((s) => s.file)]) sheets[n] = readPng(path.join(from, n + '.png'));
  return new Player(sheets, about);
}

const larger = (px, w, h, dot) => {
  const out = Buffer.alloc(w * h * dot * dot * 4);
  for (let y = 0; y < h * dot; y++) for (let x = 0; x < w * dot; x++) px.copy(out, (y * w * dot + x) * 4, (Math.floor(y / dot) * w + Math.floor(x / dot)) * 4, (Math.floor(y / dot) * w + Math.floor(x / dot)) * 4 + 4);
  return { w: w * dot, h: h * dot, px: out };
};

/** How much of the picture changes while nothing loads: for each half second the pixels that do, and how many parts of the picture (8 by 6) hold some. */
function stand(player, p, seconds, { wide, high, time }) {
  const rows = [];
  let before;
  for (let s = 0; s <= seconds; s += 0.5) {
    const px = Buffer.alloc(wide * high * 4), parts = new Set();
    player.frame(px, wide, high, p, time + s);
    let n = 0;
    if (before) for (let i = 0; i < wide * high; i++) {
      if (Math.max(...[0, 1, 2].map((k) => Math.abs(px[i * 4 + k] - before[i * 4 + k]))) < 12) continue;
      n++;
      parts.add(Math.floor((i % wide) / wide * 8) + 8 * Math.floor(Math.floor(i / wide) / high * 6));
    }
    if (before) rows.push({ n, parts: parts.size });
    before = px;
  }
  const least = (k) => Math.min(...rows.map((r) => r[k])), mid = (k) => rows.map((r) => r[k]).sort((a, b) => a - b)[rows.length >> 1];
  return `${p}: each half second ${mid('n')} pixels change (at least ${least('n')}), in ${mid('parts')} of 48 parts (at least ${least('parts')})`;
}

if (require.main === module) {
  const root = path.join(__dirname, '../../local/temp'), args = process.argv.slice(2), o = { dot: 3, wide: 640, high: 360, from: path.join(root, 'picture'), to: path.join(root, 'stills'), time: 7 }, at = [];
  while (args.length) { const a = args.shift(); if (a.startsWith('--')) o[a.slice(2)] = isNaN(args[0]) ? args.shift() : Number(args.shift()); else at.push(Number(a)); }
  const player = load(o.from);
  fs.mkdirSync(o.to, { recursive: true });
  for (const p of at) {
    if (o.stand) { console.log(stand(player, p, o.stand, o)); continue; }
    const px = Buffer.alloc(o.wide * o.high * 4), t = Date.now();
    player.frame(px, o.wide, o.high, p, o.time + p * 20);
    fs.writeFileSync(path.join(o.to, `picture-${String(Math.round(p * 100)).padStart(3, '0')}.png`), writePng(larger(px, o.wide, o.high, o.dot)));
    console.log(`${p}: ${Date.now() - t} ms`);
  }
}
module.exports = { load, larger };
