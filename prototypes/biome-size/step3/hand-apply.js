// Apply the confirmed hand table (hand-result.json) to the pack's 0012 injectors.
//   node hand-apply.js --plan   print what changes, write nothing; lists the files to recycle in recycle-list.txt
//   node hand-apply.js --write  write the rewritten and new files (run tools/recycle.ps1 on the list first)
// Originals with some targets kept are rewritten with only those; originals with none kept are recycled;
// each changed target gets retarget_<target>[_n].json (replace_fully, or replace_partially per weirdness slice).
const fs = require('fs'); const path = require('path');
const dir = path.dirname(__filename);
const R = 'C:/Users/Ace/AppData/Roaming/PrismLauncher/instances/Faetouched';
const D = path.join(R, 'minecraft/kubejs/data/faetouched/lithostitched/biome_injector');
const res = JSON.parse(fs.readFileSync(path.join(dir, 'hand-result.json'), 'utf8'));
const rules = JSON.parse(fs.readFileSync(path.join(dir, 'inj-map.json'), 'utf8'));
const json = (o) => JSON.stringify(o, null, 2) + '\n';
const name = (t) => t.replace(':', '_').replace(/\//g, '_');
const changedT = new Set(res.pieces.filter((p) => p.changed).map((p) => p.target));
const byFile = {}; for (const r of rules) (byFile[r.file] = byFile[r.file] || []).push(r);
const write = {}; const recycle = [];
for (const [file, rs] of Object.entries(byFile)) {
  // The originals must still be what inj-map.json read.
  const keep = rs.filter((r) => !changedT.has(r.target));
  // A file to be recycled may already be gone (recycled after --plan); every other original must be unchanged.
  if (!(keep.length === 0 && !fs.existsSync(path.join(D, file)))) {
    const cur = JSON.parse(fs.readFileSync(path.join(D, file), 'utf8'));
    if (JSON.stringify(cur.targets) !== JSON.stringify(rs.map((r) => r.target)) || cur.replacement !== rs[0].replacement) throw new Error(file + ' changed since the map was made');
  }
  if (keep.length === rs.length) continue;
  if (keep.length) write[file] = json({ type: 'lithostitched:replace_fully', dimension: 'minecraft:overworld', targets: keep.map((r) => r.target), replacement: rs[0].replacement });
  else recycle.push(path.join(D, file));
}
for (const t of changedT) {
  const ps = res.pieces.filter((p) => p.target === t);
  ps.forEach((p, i) => {
    const f = `retarget_${name(t)}${ps.length > 1 ? '_' + (i + 1) : ''}.json`;
    if (fs.existsSync(path.join(D, f))) throw new Error(f + ' already exists');
    write[f] = json(p.ranges
      ? { type: 'lithostitched:replace_partially', dimension: 'minecraft:overworld', targets: [t], replacement: p.to, parameters: { weirdness: { min_inclusive: p.ranges[0], max_inclusive: p.ranges[1] } } }
      : { type: 'lithostitched:replace_fully', dimension: 'minecraft:overworld', targets: [t], replacement: p.to });
  });
}
console.log(`rewrite ${Object.keys(write).filter((f) => !f.startsWith('retarget_')).length}, new ${Object.keys(write).filter((f) => f.startsWith('retarget_')).length}, recycle ${recycle.length}`);
fs.writeFileSync(path.join(dir, 'recycle-list.txt'), recycle.join('\n') + '\n');
if (process.argv.includes('--write')) {
  const left = recycle.filter((f) => fs.existsSync(f)); if (left.length) throw new Error('recycle these first: ' + left.length);
  for (const [f, t] of Object.entries(write)) fs.writeFileSync(path.join(D, f), t);
  console.log('written');
}
