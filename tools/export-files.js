// The files of one section of the game's visualizer export (minecraft/local/visualizer: recipes, loot,
// biomes, placed_features, configured_features) that the latest export wrote.
//
// The export (zz_dump_visualizer.js) writes one <namespace>.json per section and can't delete files
// (KubeJS blocks java.io), so a removed mod's file stays behind: on 2026-11-25 recipes/ and loot/ held
// six (feywild from 2026-10-29, born_in_chaos_v1, chipped, everycomp, modular_machinery_reborn,
// stonezone) and the recipe graph and the visualizer still counted them (the B-063 audit). meta.json
// lists, per section, the namespaces the latest export wrote: read only those.
//
//   const { exportFiles } = require('./export-files')
//   const { files, stale } = exportFiles(exportDir, 'recipes')   // full paths, sorted; stale: namespaces skipped
//
// An export whose meta.json has no namespace list for the section (older format) gives every file.
'use strict';
const fs = require('fs');
const path = require('path');

function exportFiles(exportDir, section) {
  const dir = path.join(exportDir, section);
  if (!fs.existsSync(dir)) return { files: [], stale: [], dir };
  const all = fs.readdirSync(dir).filter((f) => f.endsWith('.json')).sort();
  let live = null;
  try {
    const meta = JSON.parse(fs.readFileSync(path.join(exportDir, 'meta.json'), 'utf8'));
    const ns = meta && meta.sections && meta.sections[section] && meta.sections[section].namespaces;
    if (Array.isArray(ns)) live = new Set(ns);
  } catch { /* no meta.json: read every file */ }
  const files = [], stale = [];
  for (const f of all) {
    const ns = f.slice(0, -5);
    if (live && !live.has(ns)) stale.push(ns); else files.push(path.join(dir, f));
  }
  return { files, stale, dir };
}

module.exports = { exportFiles };
