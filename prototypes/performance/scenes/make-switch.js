// Writes the four scenes that try /flywheel_helpers (Faetouched Fixes, flywheel_helpers) in all its states within one game.
//   node scenes/make-switch.js
// Each round goes through the states forwards and backwards, so that a drift hits all alike, and each has another order.
// Read them with alternate.js: --a full-flywheel --b full-higher, --a base-flywheel --b base-none, and so on.
'use strict';
const fs = require('fs');
const path = require('path');

const F = 'flywheel', H = 'higher', N = 'none';
const ORDERS = [[F, H, N], [H, N, F], [N, F, H], [F, N, H], [N, H, F], [H, F, N]];
const both = (order) => [...order, ...[...order].reverse()];
/** One block a state: the switch, then the phase. */
const blocks = (name, order, seconds) => order.flatMap((s) => [`client flywheel_helpers ${s}`, `measure ${name}-${s} ${seconds}`]);
const loaded = (lines) => ['marker on', ...lines, 'marker off'];

const newLand = ['open base', 'waitworld', 'fly on', 'cmd tp @s -300 230 0', 'look 90 20', 'settle 60', 'sleep 10', 'client flywheel_helpers', 'forward on', 'sprint on', 'measure warm 20'];
const stop = ['forward off', 'sprint off'];
const last = [`client flywheel_helpers ${F}`, 'sleep 2', 'quit'];
const base = ['cmd tp @s 25 215 -12', 'look 0 35', 'settle 45', 'sleep 8', 'state base', 'shot base'];

const scenes = {
  'switch-fly.txt': {
    about: ['New land, on a quiet computer and beside a load of eight threads, with the helpers in every state. About 11 minutes.',
      '  node load.js 8 25 --when <work>/client/perf.marker -- node run.js <label> scenes/switch-fly.txt --world base --add <jar> --minutes 13'],
    lines: ['marker off', ...newLand,
      ...ORDERS.slice(0, 4).flatMap((order, i) => {
        const calm = i % 2 ? [N, F] : [F, N];
        return [...blocks('calm', calm, 10), ...loaded(blocks('full', both(order), 10)), ...blocks('calm', [...calm].reverse(), 10)];
      }), ...stop, ...last],
  },
  'switch-base.txt': {
    about: ['The Create base (about 1,400 machines, all turning) with no limit on the frames: first quiet, then beside eight threads.',
      'Here the helpers have the most to do. About 10 minutes. Start it through load.js like switch-fly.txt.'],
    lines: ['marker off', 'open base', 'waitworld', 'opt maxFps 260', 'opt vsync off', 'fly on', ...base, `client flywheel_helpers ${F}`, 'measure warm 15',
      ...ORDERS.slice(0, 4).flatMap((order) => blocks('base', both(order), 10)),
      ...ORDERS.slice(0, 3).flatMap((order) => loaded(blocks('fullbase', both(order), 10))), ...last],
  },
  'switch-portal.txt': {
    about: ['Immersive Portals: machines beside a lit portal and beyond it, seen from both sides, with the helpers in every state. About 7 minutes.'],
    lines: ['open base', 'waitworld', 'fly on', 'cmd tp @s 1600.5 201 0.5', 'settle 60',
      'cmd fill 1590 200 -10 1610 200 10 minecraft:stone', 'cmd fill 1590 201 -10 1610 208 10 minecraft:air',
      'cmd fill 1599 201 5 1602 205 5 minecraft:obsidian', 'cmd fill 1600 202 5 1601 204 5 minecraft:air',
      ...[3, 8].flatMap((z) => machines('minecraft:overworld', 1594, 202, z)),
      'cmd tp @s 1601.0 202 0.5', 'look 0 5', 'fly off', 'sleep 10', 'shot before',
      'cmd setblock 1600 202 5 minecraft:fire', 'sleep 30', 'state lit', 'shot lit',
      ...ORDERS.slice(0, 2).flatMap((order) => blocks('view', both(order), 10)),
      ...[F, H, N].flatMap((s) => [`client flywheel_helpers ${s}`, 'sleep 2', `shot view-${s}`]),
      `client flywheel_helpers ${N}`, 'forward on', 'sleep 3', 'forward off', 'sleep 30', 'state through',
      'cmd execute at @s run fill ~-3 ~ ~2 ~3 ~2 ~4 minecraft:air', 'cmd execute at @s run setblock ~-3 ~1 ~3 create:creative_motor[facing=east]{ScrollValue:64}',
      'cmd execute at @s run setblock ~-2 ~1 ~3 create:mechanical_press[facing=east]', 'cmd execute at @s run setblock ~-1 ~1 ~3 create:mechanical_press[facing=east]',
      'sleep 5', 'shot beyond',
      ...ORDERS.slice(2, 4).flatMap((order) => blocks('beyond', both(order), 10)),
      'look 180 5', 'sleep 5', 'shot back',
      ...ORDERS.slice(4, 5).flatMap((order) => blocks('back', both(order), 10)),
      ...last],
  },
  'switch-shaders.txt': {
    about: ['With the author\'s shader pack: new land, then the Create base, with the helpers in every state. About 9 minutes.',
      '  node run.js <label> scenes/switch-shaders.txt --world base --add <jar> --overlay <the shaders overlay> --minutes 12'],
    lines: [...newLand, ...ORDERS.slice(0, 3).flatMap((order) => blocks('fly', both(order), 10)), ...stop, ...base,
      ...ORDERS.slice(3, 5).flatMap((order) => blocks('base', both(order), 10)), ...last],
  },
};

/** A motor, two shafts and two presses: some that only turn and some that move by themselves. */
function machines(dimension, x, y, z) {
  const at = (dx, block) => `cmd execute in ${dimension} run setblock ${x + dx} ${y} ${z} ${block}`;
  return [at(0, 'create:creative_motor[facing=east]{ScrollValue:64}'), ...[1, 2].map((d) => at(d, 'create:shaft[axis=x]')), ...[3, 4].map((d) => at(d, 'create:mechanical_press[facing=east]'))];
}

for (const [file, { about, lines }] of Object.entries(scenes)) {
  const head = [`# ${about[0]}`, ...about.slice(1).map((l) => `# ${l}`), '# Written by make-switch.js: change it there.'];
  fs.writeFileSync(path.join(__dirname, file), [...head, ...lines, ''].join('\n'));
  const seconds = lines.reduce((n, l) => n + (l.startsWith('measure ') ? Number(l.split(' ')[2]) : l.startsWith('sleep ') ? Number(l.split(' ')[1]) : 0), 0);
  console.log(file, lines.length, 'lines,', seconds, 's of measuring and waiting');
}
