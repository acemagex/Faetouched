// Draws the castle from the views of `eye.js`, into local/temp/see/<view>.png.
//   node prototypes/wicket-island-castle/see.js front above ... [--wide 960] [--high 540] [--fine 2] [--how shader|game] [--at x,y,z,yaw,pitch,fov]
'use strict';
const fs = require('fs');
const path = require('path');
const { Grid } = require('./grid.js');
const { Models } = require('./models.js');
const { Drawer } = require('./draw.js');
const { Kit } = require('./kit.js');
const { ASSETS } = require('./swatches.js');
const { VIEWS, NIGHT } = require('./eye.js');
const { writePng } = require('../../tools/png-rgba.js');

/** The whole land, as it stands today; the gate stands 'open', as in the game, or 'shut', as in the file and in the picture; the boat is drawn with blocks, which the file must not have. */
function make({ sea = true, gate = 'open', boat = true } = {}) {
  const grid = new Grid(), kit = new Kit(grid);
  kit.tops = require('./land.js').island(kit);
  const c = require('./castle.js'), green = require('./green.js'), grounds = require('./grounds.js');
  c.castle(kit);
  require('./ways.js').ways(kit);
  require('./rooms.js').rooms(kit);
  grounds.grounds(kit);
  require('./ruin.js').fallen(kit);
  green.crownTree(kit, c.WILD);
  require('./wild.js').boughs(kit);
  green.trees(kit);
  require('./ruin.js').grown(kit);
  green.springs(kit);
  grounds.grotto(kit);
  require('./shore.js').shore(kit, { boat });
  green.face(kit);
  green.rim(kit);
  require('./ruin.js').cellars(kit);
  grounds.meadow(kit);
  green.wetland(kit);
  grounds.below(kit);
  kit.soften();
  // the gate isn't hung yet, so all of the castle can be walked
  const w = require('./ruin.js').stumps(kit);
  // the painter paints its own clouds and falls
  if (sea) { grounds.clouds(kit, w); grounds.foam(kit); }
  require('./gate.js').gate(kit, gate);
  require('./rooms.js').join(kit);
  require('./rooms.js').line(kit);
  if (sea) { require('./rooms.js').glow(kit); grounds.shine(kit); green.shining(kit); } // the painter has no use for it
  return { grid, kit };
}

async function main() {
  const args = process.argv.slice(2), names = [], o = { wide: 960, high: 540, fine: 1, how: 'shader' };
  while (args.length) {
    const a = args.shift();
    if (a === '--at') {
      const [x, y, z, yaw, pitch, fov] = args.shift().split(',').map(Number);
      VIEWS.at = { x, y, z, yaw, pitch, fov };
      names.push('at');
    } else if (a.startsWith('--')) o[a.slice(2)] = isNaN(args[0]) ? args.shift() : Number(args.shift());
    else names.push(a);
  }
  const t0 = Date.now(), { grid } = make(), models = new Models(ASSETS), d = new Drawer(grid, models, 5), t1 = Date.now();
  d.light();
  const t2 = Date.now(), to = path.join(__dirname, '../../local/temp/see');
  fs.mkdirSync(to, { recursive: true });
  for (const n of names) {
    const pic = await d.draw(VIEWS[n], o.wide, o.high, { ...NIGHT, how: o.how, ...(n === 'plan' || n === 'above' ? { fog: undefined } : {}) }, { fine: o.fine });
    fs.writeFileSync(path.join(to, n + '.png'), writePng(pic));
  }
  d.close();
  if (models.odd.size) console.log([...models.odd].slice(0, 20).join('\n'));
  console.log(`built ${t1 - t0} ms, lit ${t2 - t1} ms, drawn ${Date.now() - t2} ms; ${grid.names.length} kinds of blocks; ${names.join(', ')}`);
}

module.exports = { make };
if (require.main === module) main().catch((e) => { console.error(e); process.exit(1); });
