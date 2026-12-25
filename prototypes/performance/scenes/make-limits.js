// Writes limits.txt: the frame limit and vsync in four states, in turns, always on the same 10 seconds of route over land that is made by then.
'use strict';
const fs = require('fs');
const path = require('path');
// name: [maxFps (260 is no limit), vsync]
const STATES = { both: [60, 'on'], vsync: [260, 'on'], limit: [60, 'off'], free: [260, 'off'] };
const fly = (name, seconds, how) => ['cmd tp @s -300 150 0', 'look 90 20', 'sleep 4', 'forward on', 'sprint on', 'sleep 1', `${how} ${name} ${seconds}`, 'forward off', 'sprint off'];
const block = (s) => [`opt maxFps ${STATES[s][0]}`, `opt vsync ${STATES[s][1]}`, ...fly('r-' + s, 10, 'measure')];
const order = Object.keys(STATES);
const lines = [
  '# The steady stutter: the game\'s own limit of 60 and vsync at once, each alone, and neither. Hidden window, so what the screen shows is not measured.',
  '# Written by make-limits.js: change it there. About 7 minutes.',
  'marker off', 'open base', 'waitworld', 'fly on', 'opt renderDistance 12', 'cmd tp @s -300 150 0', 'look 90 20', 'settle 60', 'sleep 3',
  'cmd spark profiler cancel', 'sleep 2',
  ...fly('warm', 12, 'measure'), ...fly('warm', 12, 'measure'),
  ...[...order, ...order.slice().reverse(), ...order.slice().reverse(), ...order].flatMap(block),
  'cmd tp @s -300 150 0', 'sleep 5',
  ...order.flatMap((s) => [`opt maxFps ${STATES[s][0]}`, `opt vsync ${STATES[s][1]}`, 'sleep 1', `measure s-${s} 8`]),
  'quit',
];
fs.writeFileSync(path.join(__dirname, 'limits.txt'), lines.join('\n') + '\n');
console.log(`limits.txt: ${lines.length} lines`);
