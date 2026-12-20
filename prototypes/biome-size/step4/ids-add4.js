// Confirm step 4's new biome IDs in the game export and append them to extra-ids.txt.
const fs = require('fs');
const R = 'C:/Users/Ace/AppData/Roaming/PrismLauncher/instances/Faetouched/';
const ids = 'biomeswevegone:ebony_woods terralith:sakura_grove biomeswevegone:sakura_grove terralith:moonlight_valley regions_unexplored:poppy_fields terralith:amethyst_canyon terralith:warped_mesa terralith:red_oasis biomesoplenty:rainforest biomesoplenty:tropics regions_unexplored:fungal_fen biomeswevegone:weeping_witch_forest biomeswevegone:fragment_jungle terralith:orchid_swamp terralith:sandstone_valley biomesoplenty:field biomesoplenty:fungal_jungle'.split(' ');
const all = {}; for (const f of fs.readdirSync(R + 'minecraft/local/visualizer/biomes')) Object.assign(all, JSON.parse(fs.readFileSync(R + 'minecraft/local/visualizer/biomes/' + f)));
const missing = ids.filter((i) => !all[i]); if (missing.length) throw new Error('not in the export: ' + missing.join(' '));
const f = R + 'reference/dumps/extra-ids.txt'; let t = fs.readFileSync(f, 'utf8');
const eol = t.includes('\r\n') ? '\r\n' : '\n';
for (const i of ids) if (t.split(/\r?\n/).some((l) => l.split(/\s/)[0] === i)) throw new Error('already there: ' + i);
if (!t.endsWith(eol)) t += eol;
t += '# B-031 step 4: biome IDs the balancer rules add (targets and replacements), from the game export minecraft/local/visualizer/biomes/ and the headless /biome share runs (2026-11-20)' + eol + ids.join(eol) + eol;
fs.writeFileSync(f, t); console.log('added', ids.length);
