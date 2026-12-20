// Write the hand table as a complete injector set (overlay, or --out <dir> for the pack later).
// Every original 0012 file is rewritten: its unchanged targets keep their rule; changed targets become one rule each
// (replace_fully) or one replace_partially per weirdness slice.
const fs = require('fs'); const path = require('path');
const dir = path.dirname(__filename);
const R = 'C:/Users/Ace/AppData/Roaming/PrismLauncher/instances/Faetouched';
const rel = 'kubejs/data/faetouched/lithostitched/biome_injector';
const res = JSON.parse(fs.readFileSync(path.join(dir, 'hand-result.json'), 'utf8'));
const rules = JSON.parse(fs.readFileSync(path.join(dir, 'inj-map.json'), 'utf8'));
const outArg = process.argv.indexOf('--out');
const out = outArg > 0 ? process.argv[outArg + 1] : path.join(dir, 'share-overlays', 'hand', rel);
if (outArg < 0 && fs.existsSync(path.join(dir, 'share-overlays', 'hand'))) throw new Error('hand overlay exists');
fs.mkdirSync(out, { recursive: true });
const files = {};
const fileOf = Object.fromEntries(rules.map((r) => [r.target, r.file]));
const byFile = {}; for (const r of rules) (byFile[r.file] = byFile[r.file] || []).push(r);
const changedT = new Set(res.pieces.filter((p) => p.changed).map((p) => p.target));
const json = (o) => JSON.stringify(o, null, 2) + '\n';
const name = (t) => t.replace(':', '_').replace(/\//g, '_');
for (const [file, rs] of Object.entries(byFile)) {
  const keep = rs.filter((r) => !changedT.has(r.target));
  if (keep.length) files[file] = json({ type: 'lithostitched:replace_fully', dimension: 'minecraft:overworld', targets: keep.map((r) => r.target), replacement: rs[0].replacement });
}
for (const t of changedT) {
  const ps = res.pieces.filter((p) => p.target === t);
  ps.forEach((p, i) => {
    const o = p.ranges
      ? { type: 'lithostitched:replace_partially', dimension: 'minecraft:overworld', targets: [t], replacement: p.to, parameters: { weirdness: { min_inclusive: p.ranges[0], max_inclusive: p.ranges[1] } } }
      : { type: 'lithostitched:replace_fully', dimension: 'minecraft:overworld', targets: [t], replacement: p.to };
    let f = `retarget_${name(t)}${ps.length > 1 ? '_' + (i + 1) : ''}.json`;
    files[f] = json(o);
  });
}
// An original file whose targets all changed must still be overwritten (the overlay can't delete): give it the first
// changed rule of its own targets and drop that rule's retarget_ copy.
for (const file of Object.keys(byFile)) {
  if (files[file]) continue;
  const t = byFile[file][0].target; const ps = res.pieces.filter((p) => p.target === t);
  const f = `retarget_${name(t)}${ps.length > 1 ? '_1' : ''}.json`;
  files[file] = files[f]; delete files[f];
}
for (const [f, t] of Object.entries(files)) fs.writeFileSync(path.join(out, f), t);
console.log(Object.keys(files).length, 'files written to', out, '(originals', Object.keys(byFile).length + ')');
