// What a drawing can't judge, to be looked at in the game and never for keeps: `build.js --trial` puts it in.
// Small moons beside the island, each of other blocks, to be judged in the game: no drawing says how bright a shader pack makes a block,
// and under one that isn't made to glow a lit white stone turns orange. Other nights over the castle (`sky` in `flight.js`). And light in
// front of one of the two falls over the edge, to see whether falling water needs it.
'use strict';
const { moon } = require('./castle.js');

/** Name, blocks from the bright land to the middle of the seas, and what the air beside the ball is made of. */
const SETS = [
  ...[15, 12, 9, 6].map((n) => [`snow, packed ice, blue ice, light ${n}`, ['snow_block', 'packed_ice', 'blue_ice'], `light[level=${n},waterlogged=false]`]),
  ['packed ice, blue ice, light 15', ['packed_ice', 'packed_ice', 'blue_ice'], 'light[level=15,waterlogged=false]'],
  ['snow alone, ice seas, no light', ['snow_block', 'packed_ice', 'blue_ice'], 'air'],
  ['borealis ice, packed ice, light 15', ['biomeswevegone:packed_borealis_ice', 'packed_ice', 'blue_ice'], 'light[level=15,waterlogged=false]'],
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

/**
 * Since the castle's own sky lies over a shader pack's, `colour` only colours that pack's haze before the land. These look for the one
 * that goes over into the painted sky without an edge. From where each is looked at says UNDER. `only`: nothing to see without a pack.
 */
const SKIES = [
  { name: 'painted', clouds: -300, colour: '223454', light: 0.35, mist: '26438F', only: 'shaders' },
  { name: 'mist', clouds: -300, colour: '26438F', light: 0.35, mist: '26438F', only: 'shaders' },
  { name: 'low', clouds: -300, colour: '10204A', light: 0.35, mist: '26438F', only: 'shaders' },
];
const UNDER = ['outside front', 'outside lake', 'outside under', 'outside below'];

/** In the air before the western fall, where nobody comes. */
function lights(kit) {
  for (const o of kit.over) for (let y = o.y - 2; o.x < -10 && y > 30; y -= 4) for (const [a, b] of [[1, 0], [-1, 0], [0, 1]]) if (kit.g.empty(o.x + a, y, o.z + b)) kit.g.set(o.x + a, y, o.z + b, 'light[level=12,waterlogged=false]');
}

module.exports = { trial, lights, SETS, SKIES, UNDER };
