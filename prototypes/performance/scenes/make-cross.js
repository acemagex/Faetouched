// Writes cross.txt: do spark's stops and Flywheel's low helpers make the hitches together? Both causes, each there and not there, in turns
// within one flight over new land, beside eight busy threads, on a quiet computer, and beside a full load. node scenes/make-cross.js
// The four states go 1 2 3 4 4 3 2 1, so any two of them stand as A B B A.
'use strict';
const fs = require('fs');
const path = require('path');

const on = 'cmd spark profiler start --interval 10', off = 'cmd spark profiler cancel'; // never "stop": that sends the profile to a website
// [name, spark's profiler runs, rank of Flywheel's helpers]: 3 is Flywheel's own, 7 what /flywheel_helpers higher gives them
const STATES = [['sparklow', true, 3], ['low', false, 3], ['sparkhigh', true, 7], ['high', false, 7]];
const block = (level, [name, spark, rank], seconds) => [off, 'sleep 1', ...(spark ? [on] : []), `priority ${rank} Flywheel Task Executor`, 'sleep 2', `measure x${level}-${name} ${seconds}`];
const there = [...STATES, ...STATES.slice().reverse()], back = [...STATES.slice().reverse(), ...STATES];
const turns = (level, rounds, seconds) => rounds.flatMap((r) => r.flatMap((s) => block(level, s, seconds)));

const lines = [
  "# spark's background profiler on and off, and Flywheel's helpers at rank 3 and 7, in all four pairs, over new land: beside eight busy threads,",
  '# on a quiet computer, and beside sixteen, where the game may stand still. About 13 minutes.',
  '#   node load.js 8,16 18 --when <work>/client/perf.marker -- node run.js <label> scenes/cross.txt --world base --minutes 16',
  '#   node pieces.js <label> --on x8-sparklow --off x8-low, and --on x8-sparkhigh --off x8-high; the same with x0 and x16',
  '# Written by make-cross.js: change it there.',
  'marker off', 'open base', 'waitworld', 'fly on', 'cmd tp @s -300 230 0', 'look 90 20', 'settle 60', 'sleep 5',
  'forward on', 'sprint on', 'measure warm 15',
  'marker on', 'sleep 3', ...turns(8, [there, back], 10),
  'marker off', 'sleep 5', ...turns(0, [there], 12),
  'marker on', 'sleep 3', ...turns(16, [there], 10),
  'marker off', 'forward off', 'sprint off', 'sleep 2', 'quit',
];
fs.writeFileSync(path.join(__dirname, 'cross.txt'), lines.join('\n') + '\n');
console.log(`cross.txt: ${lines.length} lines`);
