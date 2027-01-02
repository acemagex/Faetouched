// Writes ROOMS.md: every room and every place outside, where it is, how much room it has, and what it may become.
//   node prototypes/wicket-island-castle/list.js
'use strict';
const fs = require('fs');
const path = require('path');
const { Walker } = require('./walk.js');
const { Models } = require('./models.js');
const { Drawer } = require('./draw.js');
const { ASSETS } = require('./swatches.js');

/** The parts of the castle, from the ground up, by what a room's name or place says. */
const PARTS = [
  ['Below', (r) => r.y < 99],
  ['The great hall and the gate', (r) => /^(Great hall|Porch|Rose|West aisle|East aisle|West hall|East hall|West lookout|East lookout)/.test(r.name)],
  ['The round house', (r) => Math.hypot(r.x, r.z + 20) < 20 && r.y < 150],
  ['The ring, the tall tower and the keep', (r) => r.y >= 145 && Math.abs(r.x) < 34 || Math.hypot(r.x + 37, r.z + 27) < 9],
  ['The wild tower and what hangs on it', (r) => Math.hypot(r.x - 37, r.z + 24) < 9 || /turret$/i.test(r.name)],
  ['The houses in the courts', (r) => Math.abs(r.x) < 56 && (r.r ?? r.a) > 2.5 && Math.abs(r.z - 39.5) > 3 && Math.abs(r.z + 76) > 3],
  ['The walls and their towers', () => true],
];

function main() {
  const { grid, kit } = require('./see.js').make(), w = new Walker(grid).walk(0.5, 101, 6.5), d = new Drawer(grid, new Models(ASSETS), 1), lit = d.light(), rows = kit.rooms.map((r) => ({ ...r, ...w.measure(r, lit) })), left = new Set(rows);
  const line = (r) => `| ${r.name} | ${Math.round(r.x)} ${r.y + 1} ${Math.round(r.z)} | ${r.floor} | ${r.high > 30 ? 'open' : r.high} | ${r.use} |`;
  const out = ['# The rooms of the castle', '', `${rows.length} rooms and ${kit.places.length} places outside, all joined: a walker that never jumps reaches each of them from the place of arrival. Written by \`list.js\`; don't change it by hand.`, '',
    '"Place" is where one stands in the middle, "floor" how many blocks of it are free to stand on, "height" how many blocks of air lie over most of it. "May become" is a proposal, nothing is fixed: the middle of every room is free for characters and showpieces.', ''];
  for (const [name, is] of PARTS) {
    const mine = [...left].filter(is);
    mine.forEach((r) => left.delete(r));
    if (!mine.length) continue;
    out.push(`## ${name}`, '', '| Room | Place | Floor | Height | May become |', '|---|---|---|---|---|', ...mine.sort((a, b) => a.y - b.y || a.x - b.x).map(line), '');
  }
  out.push('## Outside', '', '| Place | Where | Free blocks | May become |', '|---|---|---|---|', ...kit.places.map((p) => `| ${p.name} | ${Math.round(p.x)} ${p.y + 1} ${Math.round(p.z)} | ${w.around(p)} | ${p.use} |`), '');
  fs.writeFileSync(path.join(__dirname, 'ROOMS.md'), out.join('\n'));
  d.close();
  const dark = rows.filter((r) => r.light < 7).sort((a, b) => a.light - b.light);
  if (dark.length) console.log(`dim, by the light over half of their floor: ${dark.map((r) => `${r.name} ${r.light.toFixed(0)}`).join(', ')}`);
  console.log(`${rows.length} rooms, ${kit.places.length} places outside; the smallest: ${rows.sort((a, b) => a.floor - b.floor).slice(0, 6).map((r) => `${r.name} ${r.floor}`).join(', ')}`);
}

main();
