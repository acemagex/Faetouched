// Writes base.commands, mobs.commands and gas.commands, the three places scenes/prepare.txt builds in the test world.
// node make-commands.js   Every block and creature ID is in reference/dumps/ (checked 2026-12-23).
'use strict';
const fs = require('fs');
const path = require('path');
const Y = 200; // the floors stand in the air at this height, over whatever land the seed gives
const write = (name, lines) => fs.writeFileSync(path.join(__dirname, name), lines.join('\n') + '\n');

// ---- a Create base of 25 bays, 10 by 9 blocks each, from (0, 200, 0): about 1,400 machines, all turning, items on 25 belts
const b = [`fill -4 ${Y} -4 54 ${Y} 50 minecraft:polished_andesite`, `fill -4 ${Y + 1} -4 54 ${Y + 10} 50 minecraft:air`];
const late = [];
for (let i = 0; i < 5; i++) for (let j = 0; j < 5; j++) {
  const X = i * 10, Z = j * 9, y = Y + 1;
  const set = (x, dy, z, block) => b.push(`setblock ${X + x} ${y + dy} ${Z + z} ${block}`);
  // two lines of shafts and cogwheels that drive each other, with fans at their ends
  set(0, 0, 0, 'create:creative_motor[facing=east]{ScrollValue:64}');
  for (let x = 1; x <= 7; x++) {
    set(x, 0, 0, x % 2 ? 'create:shaft[axis=x]' : 'create:cogwheel[axis=x]');
    set(x, 0, 1, x % 2 ? 'create:shaft[axis=x]' : 'create:cogwheel[axis=x]');
  }
  set(8, 0, 0, 'create:encased_fan[facing=east]');
  set(8, 0, 1, 'create:encased_fan[facing=east]');
  // a belt of eight, fed by a crate through a chute, emptied by a funnel into another crate
  set(0, 0, 2, 'create:creative_motor[facing=south]{ScrollValue:64}');
  set(0, 2, 3, `create:creative_crate{Filter:{id:"minecraft:${['iron_ingot', 'cobblestone', 'oak_log', 'copper_ingot', 'redstone'][(i + j) % 5]}",count:1}}`);
  set(0, 1, 3, 'create:chute[facing=down]');
  set(8, 1, 3, 'create:creative_crate');
  set(7, 1, 3, 'create:andesite_funnel[facing=west,extracting=false]');
  set(0, 0, 3, 'create:shaft[axis=z]');
  set(7, 0, 3, 'create:shaft[axis=z]');
  late.push(`belt ${X} ${y} ${Z + 3} ${X + 7} ${y} ${Z + 3}`);
  // presses over depots, a mixer over a basin, millstones, saws
  set(0, 2, 5, 'create:creative_motor[facing=east]{ScrollValue:64}');
  for (let x = 1; x <= 3; x++) {
    set(x, 2, 5, 'create:mechanical_press[facing=east]');
    set(x, 0, 5, 'create:depot');
  }
  set(5, 2, 5, 'create:mechanical_mixer');
  set(5, 0, 5, 'create:basin');
  set(6, 2, 5, 'create:cogwheel[axis=y]');
  set(6, 3, 5, 'create:creative_motor[facing=down]{ScrollValue:64}');
  set(8, 0, 5, 'create:creative_motor[facing=up]{ScrollValue:64}');
  set(8, 1, 5, 'create:millstone');
  set(0, 0, 7, 'create:creative_motor[facing=east]{ScrollValue:64}');
  set(1, 0, 7, 'create:mechanical_saw[facing=up,axis_along_first=true]');
  set(2, 0, 7, 'create:large_cogwheel[axis=x]');
  set(4, 0, 7, 'create:deployer[facing=up]');
  set(5, 0, 7, 'minecraft:chest[facing=south]');
  set(6, 0, 7, 'minecraft:barrel');
  set(7, 0, 7, 'minecraft:furnace');
}
// two windmills of 121 sails over the base
for (const [x, z] of [[14, 22], [34, 22]]) {
  b.push(`setblock ${x} ${Y + 7} ${z} create:windmill_bearing[facing=up]`, `fill ${x - 5} ${Y + 8} ${z - 5} ${x + 5} ${Y + 8} ${z + 5} create:white_sail[facing=up]`);
  late.push(`assemble ${x} ${Y + 7} ${z}`);
}
write('base.commands', b);
write('base-late.commands', late);

// ---- 150 creatures in a pen of 40 by 40 from (400, 200, 0)
const m = [`fill 398 ${Y} -2 442 ${Y} 42 minecraft:grass_block`, `fill 398 ${Y + 1} -2 442 ${Y + 6} 42 minecraft:air`];
for (const [x1, z1, x2, z2] of [[398, -2, 442, -2], [398, 42, 442, 42], [398, -2, 398, 42], [442, -2, 442, 42]]) m.push(`fill ${x1} ${Y + 1} ${z1} ${x2} ${Y + 4} ${z2} minecraft:barrier`);
const kinds = [['minecraft:cow', 25], ['minecraft:sheep', 25], ['minecraft:pig', 20], ['minecraft:chicken', 20], ['minecraft:villager', 10], ['minecraft:horse', 10], ['twilightforest:deer', 10], ['twilightforest:boar', 10],
  ['creeperoverhaul:jungle_creeper', 7], ['creeperoverhaul:snowy_creeper', 7], ['minecraft:iron_golem', 6]];
let n = 0;
for (const [id, count] of kinds) for (let k = 0; k < count; k++, n++) m.push(`summon ${id} ${402 + (n * 7) % 37}.5 ${Y + 1} ${2 + (n * 11) % 37}.5 {PersistenceRequired:1b}`);
write('mobs.commands', m);

// ---- gas: a hall of glass with twelve clouds of 48 layers, beside the pack's own test rig of every gas and rule (/gas debug)
const g = [`fill 790 ${Y} -10 838 ${Y} 38 minecraft:stone`, `fill 760 ${Y} -30 789 ${Y} -1 minecraft:stone`, `fill 760 ${Y + 1} -30 789 ${Y + 9} -1 minecraft:glass hollow`];
const gases = ['hydrogen', 'firedamp', 'steam'];
for (let k = 0; k < 12; k++) g.push(`execute positioned ${765 + (k % 4) * 6} ${Y + 1} ${-25 + Math.floor(k / 4) * 8} run gas 48 ${gases[k % 3]}`);
write('gas.commands', g);
console.log(`base ${b.length} commands and ${late.length} later ones, ${n} creatures, gas ${g.length}`);
