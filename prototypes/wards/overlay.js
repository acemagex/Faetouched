// node prototypes/wards/overlay.js <folder>: this checkout's ward files and the counting script, laid out as in the game's folder.
'use strict';
const fs = require('fs');
const path = require('path');

const to = process.argv[2];
if (!to) { console.error('which folder?'); process.exit(1); }
const kube = path.join(__dirname, '../../minecraft/kubejs');
const files = [
  'startup_scripts/faetouched_wards.js', 'server_scripts/faetouched_wards.js', 'data/faetouched/wards.json',
  'assets/faetouched/textures/block/ward.png', 'assets/faetouched/textures/item/ward_token_undead.png',
];
function put(from, name) {
  const at = path.join(to, 'kubejs', name);
  fs.mkdirSync(path.dirname(at), { recursive: true });
  fs.copyFileSync(from, at);
}
for (const f of files) put(path.join(kube, f), f);
put(path.join(__dirname, 'count/ward_count.js'), 'server_scripts/ward_count.js');
console.log(`${files.length + 1} files in ${to}`);
