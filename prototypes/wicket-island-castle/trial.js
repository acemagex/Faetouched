// Small moons beside the island, each of other blocks, to be judged in the game: no drawing says how bright a shader pack makes a block,
// and under one that isn't made to glow a lit white stone turns orange. `build.js --trial` puts them in, for a look and never for keeps.
'use strict';
const { moon } = require('./castle.js');

/** Name, blocks from the bright land to the middle of the seas, and what the air beside the ball is made of. */
const SETS = [
  ['froglight and sea lantern', ['pearlescent_froglight[axis=y]', 'pearlescent_froglight[axis=y]', 'sea_lantern']],
  ['froglight, sea lantern, packed ice', ['pearlescent_froglight[axis=y]', 'sea_lantern', 'packed_ice']],
  ['sea lantern, packed ice', ['sea_lantern', 'sea_lantern', 'packed_ice']],
  ['sea lantern, packed ice, blue ice', ['sea_lantern', 'packed_ice', 'blue_ice']],
  ['snow, packed ice, blue ice, lit', ['snow_block', 'packed_ice', 'blue_ice'], 'light[level=15,waterlogged=false]'],
  ['quartz, calcite, light grey, lit a little', ['smooth_quartz', 'calcite', 'light_gray_concrete'], 'light[level=8,waterlogged=false]'],
  ['quartz, calcite, light grey, unlit', ['smooth_quartz', 'calcite', 'light_gray_concrete']],
];
const AT = (i) => ({ x: 70 + i * 20, y: 170, z: 190, r: 7 });

/** Puts them up, and says from where they are seen: from near, and from as far as the moon is when the flight begins. */
function trial(kit) {
  SETS.forEach(([name, of, beside], i) => {
    const at = AT(i);
    for (let y = -9; y <= 9; y++) for (let z = -9; z <= 9; z++) for (let x = -9; x <= 9; x++) if (!kit.g.empty(at.x + x, at.y + y, at.z + z)) throw new Error(`no room for the trial moon of ${name}`);
    moon(kit, at, of, beside);
  });
  return [...[100, 160].map((x, i) => ({ name: `trial moons ${i + 1}`, x, y: 170.5, z: 152, yaw: 0, pitch: 0, fov: 62 })), { name: 'trial moons far', x: 130, y: 170.5, z: -40, yaw: 0, pitch: 0, fov: 32 }];
}

module.exports = { trial, SETS };
