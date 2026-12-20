#!/usr/bin/env node
// Diagnostic: copy every pack biome injector (main folder and twilight/) into an overlay with an explicit "priority",
// optionally adding a pool overlay's files. Lithostitched sorts each injector type by priority (default 1000) and breaks
// ties by the iteration order of a HashMap of injector ids, so with every pack file at 1000 the winner between two
// partial rules that both match (ours and Regions Unexplored's own placements) depends on how many injectors exist.
//
//   node prototypes/biome-pools/priority-overlay.js --out <dir> --priority 1100 [--pools <pool overlay dir>]
'use strict';
const fs = require('fs'); const path = require('path');
const root = path.resolve(__dirname, '..', '..');
const args = process.argv.slice(2);
const get = (k) => { const i = args.indexOf(k); return i >= 0 ? args[i + 1] : null; };
const out = get('--out'); const prio = Number(get('--priority')); const pools = get('--pools');
if (!out || !Number.isInteger(prio)) { console.error('usage: --out <dir> --priority <int> [--pools <dir>]'); process.exit(2); }
// path.relative ignores case on Windows (a startsWith check let `Minecraft/` through; a reviewer, 2026-11-21).
const rel = path.relative(path.join(root, 'minecraft'), path.resolve(out));
if (rel === '' || (!rel.startsWith('..') && !path.isAbsolute(rel))) { console.error('--out must not be inside minecraft/'); process.exit(2); }
const REL = 'kubejs/data/faetouched/lithostitched/biome_injector';
const src = path.join(root, 'minecraft', REL);
let n = 0;
for (const sub of ['', 'twilight']) {
  const d = path.join(src, sub); const o = path.join(out, REL, sub); fs.mkdirSync(o, { recursive: true });
  for (const f of fs.readdirSync(d)) { const p = path.join(d, f); if (!fs.statSync(p).isFile()) continue; const j = JSON.parse(fs.readFileSync(p, 'utf8')); j.priority = prio; fs.writeFileSync(path.join(o, f), JSON.stringify(j, null, 2) + '\n'); n++; }
}
if (pools) {
  const copy = (a, b) => { for (const e of fs.readdirSync(a, { withFileTypes: true })) { const s = path.join(a, e.name); const t = path.join(b, e.name); if (e.isDirectory()) { fs.mkdirSync(t, { recursive: true }); copy(s, t); } else if (e.name !== 'config-edits.json') fs.copyFileSync(s, t); } };
  copy(path.join(pools, 'kubejs'), path.join(out, 'kubejs'));
}
fs.writeFileSync(path.join(out, 'config-edits.json'), '[]');
console.log(`${n} pack injectors at priority ${prio}${pools ? ', plus the pools from ' + pools : ''}, in ${out}`);
