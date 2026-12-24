// Writes spark.txt: what spark's background profiler costs, on and off in turns within one flight. node scenes/make-spark.js
// Only "cancel" is used: "/spark profiler stop" sends its results to spark's website, "cancel" throws them away.
'use strict';
const fs = require('fs');
const path = require('path');

const on = 'cmd spark profiler start --interval 10', off = 'cmd spark profiler cancel';
// "on" ends the one that runs first, so that both states begin with a command and a pause
const block = (name, state, seconds) => [off, 'sleep 1', ...(state === 'on' ? [on] : []), 'sleep 2', `measure ${name}-${state} ${seconds}`];
const turns = (name, rounds, seconds) => rounds.flatMap((r) => r.split('').flatMap((c) => block(name, c === '1' ? 'on' : 'off', seconds)));

const lines = [
  "# spark's background profiler, which is on in this pack, against none: standing still and over new land, in turns. About 9 minutes.",
  '#   node run.js <label> scenes/spark.txt --world base --minutes 12',
  '#   node alternate.js <label> --a still-on --b still-off, and --a fly-on --b fly-off',
  '# Written by make-spark.js: change it there.',
  'open base', 'waitworld', 'fly on', 'cmd tp @s -300 230 0', 'look 90 20', 'settle 60', 'sleep 10',
  ...turns('still', ['1001', '0110'], 12),
  'forward on', 'sprint on', 'measure warm 15',
  ...turns('fly', ['1001', '0110', '1001'], 15),
  'forward off', 'sprint off', 'sleep 2', 'quit',
];
fs.writeFileSync(path.join(__dirname, 'spark.txt'), lines.join('\n') + '\n');
console.log(`spark.txt: ${lines.length} lines`);
