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
const { writePng } = require('../../tools/png-rgba.js');

/** Where one stands to see the most of a room: the eye, looking at its middle. */
function place(w, r) {
  const a = r.r ?? r.a, b = r.r ?? r.b, seen = [];
  for (let z = Math.floor(r.z - b); z <= r.z + b; z++) for (let x = Math.floor(r.x - a); x <= r.x + a; x++) {
    if (!w.on(x, r.y, z) || r.r && Math.hypot(x - r.x, z - r.z) > r.r) continue;
    // through to the other side, as far as the room is free at the height of the eye
    const dx = r.x - x, dz = r.z - z, n = Math.hypot(dx, dz);
    if (n < 1) continue;
    let far = 0;
    for (; far < 2 * n + 2; far += 0.5) if (w.kind(Math.floor(x + 0.5 + dx / n * far), r.y + 2, Math.floor(z + 0.5 + dz / n * far)) === undefined) break;
    seen.push([Math.min(far, 2 * n) + 0.1 * n, x, z]);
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

if (require.main === module) main().catch((e) => { console.error(e); process.exit(1); });
module.exports = { place };
