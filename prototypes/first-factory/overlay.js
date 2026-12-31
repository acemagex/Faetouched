// node prototypes/first-factory/overlay.js <folder> [--cost | --look | --fault late-inputs]
// What a test run needs to have the first factory switched on, laid out as in the game's folder: the gate file and the
// machine files of mbd2/machines/bone_works*.json. Give the folder to tools/headless-test.js as --overlay.
//   --cost                 adds the test FAC2 (fac2_cost.js), which measures what factories cost the server
//   --look                 adds what the hidden client of the look*.txt scenes needs: try_looks.js, try_pages.js, this checkout's factory scripts and data, and three
//                          functions that set an unfinished frame at 0 -60 0, mend it in part, and fill it up
//   --fault late-inputs    plants a fault: goods are taken when a step ends and not when it begins. A factory broken at
//                          work then loses nothing, against the author's rule, and FAC1's row "broken" must fail.
'use strict';
const fs = require('fs');
const path = require('path');
const gen = require('../../tools/mbd2-gen.js');

const [to, flag, fault] = process.argv.slice(2);
if (!to || (flag && flag !== '--cost' && flag !== '--look' && (flag !== '--fault' || fault !== 'late-inputs'))) {
  console.error('usage: node prototypes/first-factory/overlay.js <folder> [--cost | --look | --fault late-inputs]');
  process.exit(2);
}
const ctx = gen.makeContext();
const machines = ['bone_works', 'bone_works_intake', 'bone_works_outlet'];
let bad = 0;
let count = 0;
function put(rel, bytes) {
  const at = path.join(to, rel);
  fs.mkdirSync(path.dirname(at), { recursive: true });
  fs.writeFileSync(at, bytes);
  count++;
}
for (const name of machines) {
  const spec = JSON.parse(fs.readFileSync(path.join(ctx.specDir, `${name}.json`), 'utf8'));
  for (const e of gen.validateSpec(spec, ctx).errors) { bad++; console.error(`${name}: ${e.code} ${e.where}: ${e.message}`); }
  if (fault && name === 'bone_works') spec.definition.recipeLogicSettings.consumeInputsAfterWorking = true;
  for (const f of gen.outputFiles(spec)) put(f.rel.replace(/^minecraft\//, ''), f.build());
}
if (bad) process.exit(1);
if (flag === '--cost') put('kubejs/server_scripts/test_world/tests/fac2_cost.js', fs.readFileSync(path.join(__dirname, 'fac2_cost.js')));
if (flag === '--look') {
  const kube = path.join(__dirname, '../../minecraft/kubejs');
  for (const f of ['startup_scripts/faetouched_factories.js', 'startup_scripts/faetouched_textile_machines.js', 'server_scripts/faetouched_factories.js', 'server_scripts/faetouched_factory_ghosts.js',
    'client_scripts/faetouched_factory_ghosts.js', 'client_scripts/faetouched_factory_guide.js', 'data/faetouched/factories.json', 'data/faetouched/loot_table/factories/bone_works_schematic.json',
    'assets/faetouched/lang/en_us.json']) put(`kubejs/${f}`, fs.readFileSync(path.join(kube, f)));
  const spec = JSON.parse(fs.readFileSync(path.join(ctx.specDir, 'bone_works.json'), 'utf8'));
  const set = { frame: [], mend: [], fill: [] };
  const gone = ['2 0 0', '2 2 0', '0 3 0'];
  spec.pattern.layers.forEach((rows, y) => rows.forEach((row, z) => [...row].forEach((sign, x) => {
    const p = spec.predicates[spec.pattern.key[sign]];
    const state = sign === '@' ? 'faetouched:bone_works[facing=north]' : p.type === 'tags' ? null : p.blocks ? p.blocks[0]
      : `${p.block}[${p.requirements.map((r) => `${r.property}=${r.value}`).join()}]`;
    const at = `${x} ${y - 60} ${z}`;
    if (!state) set[y < 2 ? 'mend' : 'fill'].push(`setblock ${at} create:brass_block`);
    else if (gone.includes(`${x} ${y} ${z}`)) set.mend.push(`setblock ${at} ${state}`);
    else if (sign === 'I') { set.frame.push(`setblock ${at} minecraft:stone`); set.fill.push(`setblock ${at} ${state}`); }
    else set.frame.push(`setblock ${at} ${state}`);
  })));
  put('local/heddle-test.json', '{ "on": true }\n');
  put('kubejs/server_scripts/zz_try_looks.js', fs.readFileSync(path.join(__dirname, 'try_looks.js')));
  put('kubejs/client_scripts/zz_try_pages.js', fs.readFileSync(path.join(__dirname, 'try_pages.js')));
  // power behind, bones on top, a barrel in front for what comes out
  set.fill.push('setblock 1 -59 3 create:cogwheel[axis=y]', 'setblock 1 -60 3 create:creative_motor[facing=up]', 'setblock 1 -56 1 minecraft:hopper[facing=down]{Items:[{Slot:0b,id:"minecraft:bone",count:64}]}');
  for (const [name, lines] of Object.entries(set)) put(`kubejs/data/faetouched/function/look_${name}.mcfunction`, `${lines.join('\n')}\n`);
}
put('local/first-factory.json', '{ "on": true }\n');
console.log(`${count} files in ${to}${fault ? ` with the fault ${fault}` : ''}`);
