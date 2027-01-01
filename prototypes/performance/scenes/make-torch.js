// Writes torch.txt: what a light in the hand costs (LambDynamicLights), an empty hand and a torch in turns, plain and with the shader pack.
//   node prototypes/performance/scenes/make-torch.js
'use strict';
const fs = require('fs');
const path = require('path');

const ROUNDS = 5, HALF = 10; // seconds. A lap takes two halves, so in each round of four both hands walk the whole lap once
const hand = (side) => `cmd item replace entity @s weapon.mainhand with minecraft:${side === 'a' ? 'air' : 'torch'}`;
const name = (kind, side) => `${kind}-${side === 'a' ? 'empty' : 'torch'}`;
const rounds = (kind) => Array.from({ length: ROUNDS }, (_, i) => [...(i % 2 ? 'baab' : 'abba')]).flat().flatMap((s) => [hand(s), `measure ${name(kind, s)} ${HALF}`]);
const part = (kind) => [
  `# --- ${kind}: both pictures from one spot, a lap or two thrown away, then the rounds`,
  'cmd execute at @e[tag=ring,limit=1] run tp @s ~13.75 ~ ~ 0 10',
  'sleep 2',
  ...['a', 'b'].flatMap((s) => [hand(s), 'sleep 3', `shot ${name(kind, s)}`]),
  'forward on',
  'spin 18',
  `measure ${kind}-warm 40`,
  `state ${kind}-walks`,
  ...rounds(kind),
  'phase -',
  `state ${kind}-walked`,
  'forward off',
  'spin 0',
];

const lines = [
  '# What a light in the hand costs: walking in a circle at night, an empty hand and a torch in turns, plain and then with the shader pack. About 13 minutes.',
  '#   node run.js <label> scenes/torch.txt --minutes 17',
  '#   node alternate.js <label> --a plain-empty --b plain-torch, then the same with shaders-empty and shaders-torch',
  '# It makes its own world (seed 4242) and a clearing in a rainforest: nothing stands in the way, and the land around is real. A lap takes 20 seconds.',
  '# Whether the torch was at work: the two pictures of each half, and meter.csv (what the threads that redraw the land took).',
  '# Written by make-torch.js: change it there.',
  'opt maxFps 260',
  'opt vsync off',
  'opt renderDistance 16',
  'opt simulationDistance 12',
  'world torch_walk 4242',
  'waitworld',
  'window active',
  'cmd gamerule doDaylightCycle false',
  'cmd gamerule doWeatherCycle false',
  'cmd gamerule doMobSpawning false',
  'cmd gamerule sendCommandFeedback false',
  'cmd time set 18000',
  'cmd weather clear',
  'cmd difficulty peaceful',
  'shaders off',
  'autojump on',
  'goto biomesoplenty:rainforest',
  'settle 90',
  '# the middle of the clearing, its floor, and the room above it',
  'cmd summon minecraft:marker ~ ~ ~ {Tags:["ring"]}',
  'cmd fill ~-20 ~-1 ~-20 ~20 ~-1 ~20 minecraft:grass_block',
  'cmd fill ~-20 ~ ~-20 ~20 ~8 ~20 minecraft:air',
  'cmd fill ~-20 ~9 ~-20 ~20 ~24 ~20 minecraft:air',
  'fly off',
  'settle 150',
  'sleep 15',
  'state ready',
  ...part('plain'),
  'shaders on',
  'sleep 10',
  'settle 60',
  ...part('shaders'),
  'quit',
];
fs.writeFileSync(path.join(__dirname, 'torch.txt'), [...lines, ''].join(String.fromCharCode(10)));
console.log(`torch.txt: ${lines.length} lines`);
