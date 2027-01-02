// Every room on one sheet after the other, each seen by somebody who stands in it: where the walker of `walk.js` can go, as far from
// the room's middle as one still sees it. Written to local/temp/see/rooms-<n>.png, and a plain list of the rooms with --list.
//   node prototypes/wicket-island-castle/sheet.js [part of a room's name ...] [--across 4] [--down 4] [--wide 480]
'use strict';
const fs = require('fs');
const path = require('path');
const { Models } = require('./models.js');
const { Drawer } = require('./draw.js');
const { Letters, ASSETS } = require('./swatches.js');
const { NIGHT } = require('./eye.js');
const { Walker } = require('./walk.js');
const { MOON } = require('./castle.js');
const { writePng } = require('../../tools/png-rgba.js');

/** Things that don't stand in a picture's way. */
const THIN = /air$|\blight\[|vine|chain|candle|lantern|chandelier|carpet|end_rod|grass|fern|flower|allium|torch|pane|rail/, CLEAR = /air$|\blight\[/;

/**
 * Places made for one thing to look at, and where it is: the moon, the well between its pillars, the garden beside its tree, and in each
 * nest the first of its three things, past the trunk (`wild.js`).
 */
const moon = () => [MOON.x + 0.5, MOON.y + 0.5, MOON.z + 0.5], ACROSS = (153 + 180 - 48) * Math.PI / 180;
const nest = (r) => [r.x + 0.5 + Math.cos(ACROSS) * 2, r.y + 2.2, r.z + 0.5 + Math.sin(ACROSS) * 2];
const well = (r) => [r.x + 0.5, r.y + 3.2, r.z + 0.5], garden = (r) => [r.x - 4, r.y + 2.2, r.z + 4];
const AIMS = { 'Moon balcony': moon, 'Cradle of the moon': moon, 'Hall of the Moonwell': well, 'Crown garden': garden, 'Lower nest': nest, 'Middle nest': nest, 'Upper nest': nest };

/** Where one stands to see it: as far from it as the room lets, with nothing between, and nothing close beside the look either. */
function aimed(w, r, [tx, ty, tz]) {
  const a = r.r ?? r.a, b = r.r ?? r.b, y = r.y + 2.62;
  let best = { score: -Infinity };
  for (let z = Math.floor(r.z - b); z <= r.z + b; z++) for (let x = Math.floor(r.x - a); x <= r.x + a; x++) {
    if (!w.on(x, r.y, z) || r.r > 10 && Math.hypot(x - r.x, z - r.z) > r.r - 1) continue;
    const d = [tx - x - 0.5, ty - y, tz - z - 0.5], far = Math.hypot(...d), most = Math.min(far - 1, 20);
    let free = 0.5;
    while (free < most && THIN.test(w.g.get(Math.floor(x + 0.5 + d[0] / far * free), Math.floor(y + d[1] / far * free), Math.floor(z + 0.5 + d[2] / far * free)) || 'air')) free += 0.25;
    let beside = 0;
    // as wide as the picture: a trunk at its side takes a third of it
    for (let i = -7; i <= 7; i++) {
      const t = Math.atan2(d[2], d[0]) + i * 0.13, near = Math.min(4, far - 1);
      let open = 0.5;
      while (open < near && THIN.test(w.g.get(Math.floor(x + 0.5 + Math.cos(t) * open), Math.floor(y), Math.floor(z + 0.5 + Math.sin(t) * open)) || 'air')) open += 0.25;
      beside += Math.max(0, near - open);
    }
    const score = (free < most ? free - 100 : far) - beside;
    if (score > best.score) best = { score, x: x + 0.5, z: z + 0.5, d };
  }
  if (!best.d) throw new Error(`nobody can stand in ${r.name}`);
  const { x, z, d } = best;
  return { x, y, z, yaw: Math.atan2(-d[0], d[2]) * 180 / Math.PI, pitch: -Math.atan2(d[1], Math.hypot(d[0], d[2])) * 180 / Math.PI, fov: 80 };
}

/**
 * Where one stands to see the most of a room: the eye, looking at its middle. Of all places it is the one from which a fan of looks
 * reaches farthest, and from which nothing stands close before the eye.
 */
function place(w, r) {
  if (AIMS[r.name]) return aimed(w, r, AIMS[r.name](r));
  const a = r.r ?? r.a, b = r.r ?? r.b, seen = [];
  for (let z = Math.floor(r.z - b); z <= r.z + b; z++) for (let x = Math.floor(r.x - a); x <= r.x + a; x++) {
    if (!w.on(x, r.y, z) || r.r && Math.hypot(x - r.x, z - r.z) > r.r) continue;
    // through to the other side, as far as the room is free at the height of the eye
    const dx = r.x - x, dz = r.z - z, n = Math.hypot(dx, dz);
    if (n < 1) continue;
    const ahead = Math.atan2(dz, dx), most = 2 * Math.max(a, b);
    let sum = 0;
    // the outermost looks, at the picture's sides, only say whether something stands close there
    for (let i = -6; i <= 6; i++) for (const up of [-0.12, 0.16, 0.42]) {
      const t = ahead + i * 0.16, c = Math.cos(t), s = Math.sin(t);
      let far = 0.5;
      for (; far < most; far += 0.5) if (!(far < 2.5 ? CLEAR : THIN).test(w.g.get(Math.floor(x + 0.5 + c * far), Math.floor(r.y + 2.62 + up * far), Math.floor(z + 0.5 + s * far)) || 'air')) break;
      sum += (Math.abs(i) > 4 ? 0 : Math.min(far, most)) - (far < 1.5 ? 16 : far < 2.5 ? 6 : far < 4 ? 2 : 0);
    }
    seen.push([sum, x, z]);
  }
  seen.sort((p, q) => q[0] - p[0]);
  const [, x, z] = seen[0] || [0, r.x, r.z];
  return { x: x + 0.5, y: r.y + 2.62, z: z + 0.5, yaw: Math.atan2(-(r.x - x), r.z - z) * 180 / Math.PI, pitch: -3, fov: 80 };
}

async function main() {
  const args = process.argv.slice(2), o = { across: 4, down: 4, wide: 480 }, only = [];
  while (args.length) { const a = args.shift(); if (a.startsWith('--')) o[a.slice(2)] = Number(args.shift()); else only.push(a.toLowerCase()); }
  const { grid, kit } = require('./see.js').make(), w = new Walker(grid).walk(0.5, 101, 6.5), models = new Models(ASSETS), d = new Drawer(grid, models, 5), letters = new Letters(ASSETS);
  d.light();
  const list = kit.rooms.filter((r) => !only.length || only.some((n) => r.name.toLowerCase().includes(n))), W = o.wide, H = Math.round(W * 9 / 16), each = o.across * o.down, to = path.join(__dirname, '../../local/temp/see');
  fs.mkdirSync(to, { recursive: true });
  for (let s = 0; s * each < list.length; s++) {
    const part = list.slice(s * each, (s + 1) * each), rows = Math.ceil(part.length / o.across), big = { w: W * Math.min(o.across, part.length), h: H * rows };
    big.px = Buffer.alloc(big.w * big.h * 4, 255);
    for (const [i, r] of part.entries()) {
      const pic = await d.draw(place(w, r), W, H, NIGHT, { fine: 2 }), X = i % o.across * W, Y = Math.floor(i / o.across) * H;
      letters.write(pic, 5, 5, `${r.name} (${r.y})`);
      for (let y = 0; y < H; y++) pic.px.copy(big.px, ((Y + y) * big.w + X) * 4, y * W * 4, (y + 1) * W * 4);
    }
    fs.writeFileSync(path.join(to, `rooms-${s + 1}.png`), writePng(big));
  }
  d.close();
  console.log(`${list.length} rooms on ${Math.ceil(list.length / each)} sheets`);
}

module.exports = { AIMS, place };
if (require.main === module) main().catch((e) => { console.error(e); process.exit(1); });
