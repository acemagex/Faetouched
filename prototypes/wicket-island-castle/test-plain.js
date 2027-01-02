// Tests the judge of plain.js without a game: node prototypes/wicket-island-castle/test-plain.js
// A made-up run that is right must pass, and each planted fault must be named.
'use strict';
const assert = require('assert');
const fs = require('fs');
const path = require('path');
const { tempDirTillExit } = require('../../tools/temp.js');
const { writePng, readPng } = require('../../tools/png-rgba.js');
const { judge, scene, shots } = require('./plain.js');
const models = require('./models.js');

const view = (name) => ({ name, x: 1, y: 103.62, z: -2.5, yaw: 180, pitch: -3, fov: 80 });
const tour = { views: [view('Great hall'), view('outside front')], skies: [{ name: 'deep', clouds: 24, colour: '0A1868', light: 0.35, mist: '26438F' }], under: ['outside front'] };
const own = { clouds: 24, colour: '081048', light: 0.2, mist: '26438F' }, passes = ['plain', 'shaders'], names = shots(tour, passes).map((s) => s.shot);
assert.deepStrictEqual(names.slice(0, 3), ['plain-outside-front', 'plain-sky-deep-outside-front', 'plain-great-hall'], 'the outside first: a run that is cut off has shown the most');

const lines = scene(tour, passes, own).split('\n');
assert(lines.includes('cmd tp @s 1.00 102.00 -2.50 180.00 -3.00'), 'the eye stands 1.62 over the feet, and a whole number keeps its point');
assert.strictEqual(lines.filter((l) => l.startsWith('sky ')).join(), 'sky 24 0A1868 0.35 26438F,sky 24 081048 0.2 26438F,sky 24 0A1868 0.35 26438F,sky 24 081048 0.2 26438F', 'the castle\'s own sky comes back after each trial');
const day = scene(tour, ['day', ...passes], own).split('\n'), at = (l) => day.indexOf(l);
assert(at('sky none') > at('cmd time set 6000') && at('shot day-outside-front') > at('sky none') && at('cmd time set 18000') > at('shot day-outside-front') && at('sky 24 081048 0.2 26438F') > at('cmd time set 18000'), 'by day the game\'s own sky, and after it the castle\'s again');
assert.deepStrictEqual(day.filter((l) => /^(opt renderDistance|settle|phase)/.test(l)), ['opt renderDistance 25', 'settle 240', 'settle 120', 'phase day', 'settle 120', 'phase plain', 'opt renderDistance 14', 'settle 120', 'opt renderDistance 25', 'settle 120', 'phase shaders', 'opt renderDistance 14', 'settle 120'], 'less land for the rooms, and it stands still before the next picture');
assert(lines.indexOf('shaders on') > lines.indexOf('shot plain-great-hall') && lines.at(-2) === 'quit');

const picture = (blue) => { const px = Buffer.alloc(1280 * 8 * 4, 255); for (let i = 0; i < px.length; i += 4) { px[i] = i % 97; px[i + 1] = 40; px[i + 2] = blue; } return { w: 1280, h: 8, px }; };
const LOG = ['IN WORLD (0.5, 1, 2)', '[PerfTest] RIGHT 0', '[CHAT] [PerfTest] RIGHT 1', 'SHADERS in use: true', ...names.map(() => 'READY after 44 ticks, all land, C: 12/34')];
/** A run with one thing changed, judged. */
function judged(change = () => {}) {
  const work = tempDirTillExit('plain-'), run = path.join(work, 'runs/castle-look'), made = { log: [...LOG], shots: [...names], blue: 90 };
  change(made);
  fs.mkdirSync(path.join(run, 'shots'), { recursive: true });
  fs.mkdirSync(path.join(work, 'look'));
  fs.writeFileSync(path.join(work, 'look/asked.json'), JSON.stringify({ states: ['minecraft:stone', 'create:cut_tuff'], passes, shots: names }));
  fs.writeFileSync(path.join(run, 'latest.log'), made.log.join('\r\n'));
  fs.writeFileSync(path.join(run, 'debug.log'), 'x');
  for (const s of made.shots) fs.writeFileSync(path.join(run, 'shots', s + '.png'), writePng(picture(made.blue)));
  return { ...judge(work), run };
}
const good = judged();
assert.deepStrictEqual(good.wrong, []);
assert(!fs.existsSync(path.join(good.run, 'debug.log')) && good.told.some((t) => t.includes('great-hall')) && good.told.some((t) => t.startsWith(`${names.length} pictures`)));
const sent = models.readPng(path.join(good.run, 'shots/plain-great-hall.png'));
assert(sent.w === 720 && Math.abs(sent.px[2] - 90) < 4, 'small, and its colours are still those');
assert.throws(() => readPng(path.join(good.run, 'shots/plain-great-hall.png')), 'a table of colours');

const FAULTS = [
  ['a block that is air there', (m) => m.log.splice(2, 1), /1 of 2 states.*create:cut_tuff/],
  ['a picture that is missing', (m) => m.shots.pop(), /5 of 6 pictures were taken, not shaders-great-hall/],
  ['land that never came', (m) => { m.log[5] = 'READY after 400 ticks, NOT ALL land, C: 1/2'; }, /all land was there at 5 of 6 places, not at plain-sky-deep-outside-front/],
  ['a run that stopped half way', (m) => m.log.splice(6), /all land was there at 2 of 6 places, not at plain-great-hall, shaders-/],
  ['the game\'s black night', (m) => { m.blue = 9; }, /not the painted one/],
  ['a hook that found no place', (m) => m.log.push('Wicket: a hook found no place in x'), /not its own sky/],
  ['no shader pack in use', (m) => m.log.splice(3, 1), /shader pack was not in use/],
  ['a file the game can\'t read', (m) => m.log.push('Recoverable errors when loading section [1, 2, 3]'), /could not read/],
  ['a world that never opened', (m) => m.log.splice(0, 1), /never opened/],
];
for (const [name, change, why] of FAULTS) assert(judged(change).wrong.some((w) => why.test(w)), name);
console.log(`plain.js: the good run passes, ${FAULTS.length} faults are found`);
