// Step 4 inputs: the 109 surface land biomes (tag rule) from the hand2 run, with each one's sources.
const fs = require('fs'); const path = require('path');
const dir = path.dirname(__filename);
const R = 'C:/Users/Ace/AppData/Roaming/PrismLauncher/instances/Faetouched/';
const tags = {}; const clim = {};
for (const f of fs.readdirSync(R + 'minecraft/local/visualizer/biomes')) for (const [id, e] of Object.entries(JSON.parse(fs.readFileSync(R + 'minecraft/local/visualizer/biomes/' + f)))) { tags[id] = new Set(e.tags || []); clim[id] = [e.biome.temperature, e.biome.downfall]; }
const load = (t) => Object.fromEntries(JSON.parse(fs.readFileSync(R + 'minecraft/local/size-tests/' + t + '/biome-share.json', 'utf8')).biomes.map((b) => [b.biome, b.percent]));
const h = load('share-hand2'); const slots = load('share-slots');
const rules = JSON.parse(fs.readFileSync(path.join(dir, 'hand-result.json'), 'utf8')).pieces;
const targets = new Set(JSON.parse(fs.readFileSync(path.join(dir, 'inj-map.json'), 'utf8')).map((r) => r.target));
const OUT = ['minecraft:is_ocean', 'minecraft:is_beach', 'c:is_ocean', 'c:is_beach', 'c:is_river', 'minecraft:is_river', 'c:is_cave', 'c:is_underground', 'minecraft:is_deep_ocean'];
const isLand = (b) => tags[b] && !b.startsWith('alexscaves:') && !OUT.some((t) => tags[b].has(t)) && !(tags[b].has('c:is_stony_shores') && b !== 'regions_unexplored:chalk_cliffs');
const kept = [...new Set([...Object.keys(h), ...Object.keys(slots)])].filter((b) => isLand(b) && !targets.has(b));
const land = kept.reduce((s, b) => s + (h[b] || 0), 0); const eq = land / kept.length;
// Sources: slot pieces feeding each biome.
const src = {}; for (const p of rules) if (kept.includes(p.to)) (src[p.to] = src[p.to] || []).push(`${p.target}${p.ranges ? ' w' + JSON.stringify(p.ranges) : ''} ~${(p.area / eq).toFixed(2)}`);
const rows = kept.map((b) => ({ b, x: (h[b] || 0) / eq, t: clim[b], src: src[b] || [] })).sort((a, b) => b.x - a.x);
console.log(`kept ${kept.length}, eq ${eq.toFixed(3)}% of samples`);
console.log('OVER 1.5x:'); for (const r of rows.filter((r) => r.x > 1.5)) console.log(`  ${r.b} ${r.x.toFixed(2)} t${r.t} ${r.src.length ? '<- ' + r.src.join('; ') : '(direct)'}`);
console.log('UNDER 0.5x:'); for (const r of rows.filter((r) => r.x < 0.5).reverse()) console.log(`  ${r.b} ${r.x.toFixed(2)} t${r.t} tags:${[...tags[r.b]].filter((t) => /^c:is_/.test(t)).map((t) => t.slice(5)).join(',')}`);
fs.writeFileSync(path.join(dir, 's4-rows.json'), JSON.stringify({ eq, rows }, null, 1));
