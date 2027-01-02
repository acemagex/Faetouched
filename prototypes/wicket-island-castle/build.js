// Builds the castle and writes it as the one file that Wicket unpacks: land, light, `castle.json` and, if it is there, the picture.
//   node prototypes/wicket-island-castle/build.js --zip <file> [--picture <folder that paint.js wrote>] [--trial]   (--trial: with the lights of trial.js)
// Everything that could go wrong in the game stops it here: a block nobody knows, something in the eye's way, a room nobody reaches,
// a gate without room to open.
'use strict';
const fs = require('fs');
const path = require('path');
const land = require('./grid.js');
const { make } = require('./see.js');
const { Models, BIOME } = require('./models.js');
const { Drawer } = require('./draw.js');
const { Walker } = require('./walk.js');
const { ASSETS } = require('./swatches.js');
const ids = require('./ids.js');
const flight = require('./flight.js');
const shore = require('./shore.js');
const { tour } = require('./tour.js');
const trial = require('./trial.js');

/** The mist under the island gives its light up to here: over its clouds, and under everything one walks on. */
const MIST = 76;

/** Every state of a block that stands there, each with one place of it. */
function states(grid) {
  const seen = new Map();
  for (let i = 0; i < grid.cells.length; i++) if (grid.cells[i] && !seen.has(grid.cells[i])) seen.set(grid.cells[i], i);
  return [...seen].map(([n, i]) => [grid.names[n], i % land.WIDE + land.LOW, Math.floor(i / land.WIDE / land.WIDE) + land.FLOOR, Math.floor(i / land.WIDE) % land.WIDE + land.LOW]);
}

/** What the painter writes, and what of it the game needs. */
const PICTURE = ['picture.json', 'sky.png', 'dark.png', 'full.png', 'gold.png', 'when.png', 'far.png', 'middle.png', 'near.png'];

function main() {
  const args = process.argv.slice(2), given = (n) => args.includes(n) ? args[args.indexOf(n) + 1] : undefined, zip = given('--zip'), picture = given('--picture');
  if (!zip) throw new Error('where to? --zip <file>');
  const clock = Date.now(), said = (t) => console.log(`${((Date.now() - clock) / 1000).toFixed(1)} s  ${t}`);
  // open, as in the game: every room must be reached
  const open = make({ boat: false }), w = new Walker(open.grid).walk(0.5, 101, 6.5), lost = [...open.kit.rooms.filter((r) => !w.measure(r).floor), ...open.kit.places.filter((p) => !w.around(p))];
  if (lost.length) throw new Error('nobody gets to: ' + lost.map((r) => r.name).join(', '));
  said(`${open.kit.rooms.length} rooms and ${open.kit.places.length} places outside, all reached`);
  const fall = flight.falls(open.kit.clouds, w);
  said(`the lowest way lies at ${fall.lowest}, the highest cloud within reach at ${fall.top}`);
  const look = tour(open.kit, w);
  said(`${look.views.length} places to look at, and one comes within ${look.far.toFixed(1)} blocks of the boat on foot`);
  // shut, as in the file
  const { grid, kit } = make({ gate: 'shut', boat: false });
  if (args.includes('--trial')) {
    said(`for trial: ${trial.crowns(kit)} brighter lights at the trees in the middle, ${trial.clouds(kit)} on the clouds in the east, and ${trial.leaves(kit)} other leaves in the east`);
  }
  const { unknown, mods } = ids.check(grid);
  if (unknown.length) throw new Error('no such block: ' + unknown.join(', '));
  said(`${grid.names.length} states of blocks from ${Object.keys(mods).join(', ')}`);
  const speed = flight.check(grid);
  said(`both ways are free; the fastest of the long one is ${speed.long.toFixed(0)} blocks a second, of the short one ${speed.short.toFixed(0)}`);
  said(`the boat has ${shore.check(grid)} blocks of free water before it`);
  const models = new Models(ASSETS), d = new Drawer(grid, models, 1), lit = d.light(undefined, MIST);
  d.close();
  if (models.odd.size) throw new Error('the looks of these are missing, so their light would be wrong: ' + [...models.odd].slice(0, 9).join(', '));
  said('lit');
  const more = picture ? Object.fromEntries(PICTURE.map((f) => ['picture/' + f, fs.readFileSync(path.join(picture, f))])) : {};
  fs.mkdirSync(path.dirname(path.resolve(zip)), { recursive: true });
  const n = require('../wicket-castle/anvil.js').write(grid, lit, zip, { ...flight.PLAN, mods: Object.keys(mods).filter((m) => m !== 'minecraft').sort() }, shore.BOATS, { ...land, biome: BIOME }, more);
  fs.writeFileSync(zip.replace(/\.zip$/, '') + '.tour.json', JSON.stringify({ ...look, states: states(grid) }));
  said(`${zip}: ${(n / 1048576).toFixed(1)} MB${picture ? ', with its picture' : ''}`);
}

main();
