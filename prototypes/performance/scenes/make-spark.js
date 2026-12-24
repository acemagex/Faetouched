// Writes spark.txt and spark-full.txt: what spark's background profiler costs, on and off in turns within one flight, on a quiet computer and
// beside a full load. node scenes/make-spark.js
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

const full = [
  "# spark's background profiler on and off in turns beside a full load (load.js, 16 threads): standing still, then over new land. About 6 minutes.",
  '#   node load.js 16 10 --when <work>/client/perf.marker -- node run.js <label> scenes/spark-full.txt --world base --minutes 9 --jvm -XX:+SafepointTimeout --jvm -XX:SafepointTimeoutDelay=20',
  '#   node alternate.js <label> --a stillfull-on --b stillfull-off, and --a flyfull-on --b flyfull-off; node stopped.js <label>',
  '# The two Java options write into the log which threads the others had to wait for, whenever a stop took more than 20 ms to begin.',
  '# Written by make-spark.js: change it there.',
  'marker off', 'open base', 'waitworld', 'fly on', 'cmd tp @s -300 230 0', 'look 90 20', 'settle 60', 'sleep 10',
  'marker on', 'sleep 3',
  ...turns('stillfull', ['1001', '0110'], 10),
  'marker off', 'forward on', 'sprint on', 'measure warm 15',
  'marker on', 'sleep 3',
  ...turns('flyfull', ['1001', '0110', '1001'], 12),
  'marker off', 'forward off', 'sprint off', 'sleep 2', 'quit',
];
fs.writeFileSync(path.join(__dirname, 'spark-full.txt'), full.join('\n') + '\n');
console.log(`spark-full.txt: ${full.length} lines`);
