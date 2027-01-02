// Checks every block of the castle against the game's own list (reference/dumps/block.txt), and says which mods the castle needs.
//   node prototypes/wicket-island-castle/ids.js [--mods]      ends with 1 if a name is unknown
'use strict';
const fs = require('fs');
const path = require('path');

const known = () => new Set(fs.readFileSync(path.join(__dirname, '../../reference/dumps/block.txt'), 'utf8').split('\n').map((l) => l.trim()).filter(Boolean));
const idOf = (state) => { const n = state.split('[')[0]; return n.includes(':') ? n : 'minecraft:' + n; };

/** Names that the game doesn't know, and how many blocks each mod gives. Only what really stands in the grid counts. */
function check(grid) {
  const list = known(), many = new Uint32Array(grid.names.length), unknown = [], mods = {};
  for (const c of grid.cells) many[c]++;
  grid.names.forEach((n, i) => {
    const id = idOf(n), mod = id.split(':')[0];
    if (!many[i]) return;
    if (!list.has(id)) unknown.push(id);
    (mods[mod] ||= { blocks: 0, kinds: new Set() }).blocks += many[i];
    mods[mod].kinds.add(id);
  });
  return { unknown: [...new Set(unknown)], mods };
}

if (require.main === module) {
  const { grid } = require('./see.js').make(), { unknown, mods } = check(grid);
  if (process.argv.includes('--mods')) for (const [m, v] of Object.entries(mods).sort((a, b) => b[1].blocks - a[1].blocks)) console.log(String(v.blocks).padStart(9), String(v.kinds.size).padStart(4), m);
  for (const u of unknown) console.log('unknown', u);
  console.log(`${Object.values(mods).reduce((s, m) => s + m.kinds.size, 0)} blocks from ${Object.keys(mods).length} mods, ${unknown.length} unknown`);
  process.exitCode = unknown.length ? 1 : 0;
}
module.exports = { check };
