// List the 0012 replace_fully injectors (not Twilight's): target -> replacement; and build the slot-measuring overlay.
// node inj-map.js            prints the map, writes inj-map.json
// node inj-map.js --overlay  also writes share-overlays/slots/ (each target replaced by itself: no injection)
const fs = require('fs'); const path = require('path');
const root = 'C:/Users/Ace/AppData/Roaming/PrismLauncher/instances/Faetouched';
const rel = 'kubejs/data/faetouched/lithostitched/biome_injector';
const D = path.join(root, 'minecraft', rel);
const dir = path.dirname(__filename);
const rules = [];
for (const e of fs.readdirSync(D, { withFileTypes: true })) {
  if (!e.isFile()) continue;
  const j = JSON.parse(fs.readFileSync(path.join(D, e.name), 'utf8'));
  if (j.type !== 'lithostitched:replace_fully') throw new Error('unexpected type in ' + e.name);
  for (const t of j.targets) rules.push({ file: e.name, target: t, replacement: j.replacement });
}
fs.writeFileSync(path.join(dir, 'inj-map.json'), JSON.stringify(rules, null, 1));
const byNs = {}; for (const r of rules) { const k = r.target.split(':')[0] + ' -> ' + r.replacement.split(':')[0]; byNs[k] = (byNs[k] || 0) + 1; }
console.log(rules.length, 'targets in', new Set(rules.map((r) => r.file)).size, 'files'); console.log(byNs);
const self = rules.filter((r) => r.target === r.replacement); if (self.length) console.log('self-replacements:', self.map((r) => r.target).join(', '));
if (process.argv.includes('--overlay')) {
  const out = path.join(dir, 'share-overlays', 'slots', rel);
  if (fs.existsSync(path.join(dir, 'share-overlays', 'slots'))) throw new Error('slots overlay exists');
  fs.mkdirSync(out, { recursive: true });
  const files = {};
  for (const r of rules) (files[r.file] = files[r.file] || []).push(r.target);
  for (const [f, ts] of Object.entries(files)) {
    ts.forEach((t, k) => {
      const name = k === 0 ? f : f.replace(/\.json$/, `__slot${k}.json`);
      fs.writeFileSync(path.join(out, name), JSON.stringify({ type: 'lithostitched:replace_fully', dimension: 'minecraft:overworld', targets: [t], replacement: t }, null, 2) + '\n');
    });
  }
  console.log('overlay written:', Object.values(files).reduce((s, v) => s + v.length, 0), 'identity rules');
}
