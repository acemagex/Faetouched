// Writes priorities.txt and priorities-back.txt: the thread priorities that three mods lower, in five states that take turns within one flight over
// new land, beside twelve and eight busy threads and on a quiet computer. node scenes/make-priorities.js
// The states go 1 2 3 4 5 5 4 3 2 1, so any two of them stand as A B B A and alternate.js can compare them. The second scene begins with the last.
'use strict';
const fs = require('fs');
const path = require('path');

// [start of the threads' names, as the pack has it, raised]. Minecraft itself gives the server thread 8 and its background workers 5.
const LAND = [['c2me-worker', 4, 5]]; // C2ME's workers: threadPoolPriorityPreset is BELOW_NORMAL
const GAME = [['Server thread', 4, 8], ['Worker-Main', 4, 5]]; // ModernFix, mixin.perf.thread_priorities
const HELPERS = [['Flywheel Task Executor', 3, 7]]; // Flywheel, as /flywheel_helpers higher does it
const ALL = [...LAND, ...GAME, ...HELPERS];
const STATES = { today: [], land: LAND, game: GAME, helpers: HELPERS, all: ALL };
const set = (raised) => ALL.map((t) => `priority ${raised.includes(t) ? t[2] : t[1]} ${t[0]}`);

const order = Object.keys(STATES), there = [...order, ...order.slice().reverse()], back = [...order.slice().reverse(), ...order];
const turns = (level, rounds, seconds) => rounds.flatMap((r) => r.flatMap((s) => [...set(STATES[s]), `measure p${level}-${s} ${seconds}`]));

const write = (file, first, second) => {
  const lines = [
    "# Thread priorities over new land, five states in turn: as the pack has them (today), C2ME's workers raised (land), what ModernFix lowers put",
    "# back (game), Flywheel's helpers raised (helpers), and all of it (all). Beside twelve busy threads, then eight, then none. About 12 minutes.",
    `#   node load.js 12,8 16 --when <work>/client/perf.marker -- node run.js <label> scenes/${file} --world base --minutes 14`,
    '#   node alternate.js <label> --a p12-today --b p12-all, and so on for each pair; node stops.js <label> for the longest stops',
    "# spark's background profiler is off all the time: its stops would cover the rest. Written by make-priorities.js: change it there.",
    'marker off', 'open base', 'waitworld', 'fly on', 'cmd tp @s -300 230 0', 'look 90 20', 'settle 60', 'sleep 5',
    'cmd spark profiler cancel', 'sleep 2',
    'forward on', 'sprint on', 'measure warm 15',
    'marker on', 'sleep 3', ...turns(12, [first, second], 10),
    'marker off', 'sleep 3', 'marker on', 'sleep 3', ...turns(8, [first, second], 10),
    'marker off', 'sleep 5', ...turns(0, [first], 10),
    'forward off', 'sprint off', 'sleep 2', 'quit',
  ];
  fs.writeFileSync(path.join(__dirname, file), lines.join('\n') + '\n');
  console.log(`${file}: ${lines.length} lines`);
};
write('priorities.txt', there, back);
write('priorities-back.txt', back, there);
