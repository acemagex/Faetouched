// Writes far-fill.txt and far-settings.txt: far land made while the player stands still, then five settings of Distant Horizons that take turns
// within one flight over it. node scenes/make-far.js
// The states go 1 2 3 4 5 5 4 3 2 1, so any two of them stand as A B B A and alternate.js can compare them.
'use strict';
const fs = require('fs');
const path = require('path');

const PLACE = ['fly on', 'cmd execute in minecraft:overworld run tp @s -300 230 3000', 'look 90 5'];
const PLAY = ['open $WORLD', 'waitworld', 'window active', 'opt hideGui on', 'opt maxFps 260', 'opt vsync off', 'opt renderDistance 16', 'opt simulationDistance 12'];
const write = (file, lines) => fs.writeFileSync(path.join(__dirname, file), lines.join('\n') + '\n');

const MINUTES = 9;
write('far-fill.txt', [
  '# Far land made while the player stands still, for as long as it lasts: how fast it grows, and what the making costs the picture (fill1 to fill4).',
  `# --world far --set WORLD=far --keep far=filled, generation on and its progress in the log. About ${MINUTES + 3} minutes. For more, again with "filled" for each "far".`, '# Written by make-far.js: change it there.',
  ...PLAY, ...PLACE, 'settle 60', 'state start',
  ...[1, 2, 3, 4].flatMap((n) => [`measure fill${n} ${MINUTES * 15}`, `state fill${n}`]),
  'shot filled', 'gc filled', 'cmd save-all flush', 'sleep 5', 'leave', 'sleep 10', 'quit',
]);

// distance in chunks, horizontal and vertical quality; without a distance nothing far is drawn
const STATES = { off: [], d128: [128, 'MEDIUM'], d256: [256, 'MEDIUM'], d256low: [256, 'LOW'], d256high: [256, 'HIGH'] };
const set = ([distance, quality]) => (distance
  ? ['dh rendering on', `dh distance ${distance}`, `dh quality ${quality}`, `dh vertical ${quality}`]
  : ['dh rendering off']);
const order = Object.keys(STATES);
let turn = 90;
const legs = [...order, ...order.slice().reverse()].flatMap((name) => {
  turn = -turn;
  // a new state builds its far land anew, so the first seconds of a leg don't count
  return [`look ${turn} 5`, ...set(STATES[name]), 'sleep 10', `measure ${name} 40`, `shot ${turn < 0 ? 'east' : 'west'}-${name}`];
});
write('far-settings.txt', [
  "# Distant Horizons' distance and quality, five states in turn, gliding at 33 blocks a second to and fro over the same known land.",
  '# --world filled --set WORLD=filled (from far-fill.txt), shaders on, generation off. About 13 minutes. node alternate.js <label> --a off --b d256, and so on: only the second pass counts, since the game makes its own near land during the first.',
  '# Written by make-far.js: change it there.',
  ...PLAY, 'shaders on', ...PLACE, 'dh plan DISABLED', 'settle 60', 'glide 33', 'sleep 50', ...legs,
  'glide off', 'state end', 'gc end', 'sleep 2', 'quit',
]);
