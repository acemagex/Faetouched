// The start of the game and of a world as its log tells it. node startup.js <debug.log or latest.log> [smallest gap in s] [until s]
// First the milestones, then the silences: a long gap between two lines belongs to whatever came after the first line.
'use strict';
const fs = require('fs');
const [file, least = '0.7', until = '400'] = process.argv.slice(2);
const lines = fs.readFileSync(file, 'utf8').split(/\r?\n/);
const stamp = /^\[(\d+)\w+\d+ (\d+):(\d+):([\d.]+)\]/;
const marks = [['mods found', /Found mod file|Loading \d+ mods/], ['mixins ready', /SpongePowered MIXIN Subsystem/], ['NeoForge mod loading', /NeoForge mod loading, version/], ['Minecraft starts', /Setting user:/], ['KubeJS startup scripts', /Loaded \d+\/\d+ KubeJS startup scripts/],
  ['registries frozen', /Registries frozen|Unfreezing vanilla|Freezing registries/], ['resource reload begins', /Reloading ResourceManager/], ['sound engine up', /Sound engine started/], ['atlases made', /Created: \d+x\d+x\d+ minecraft:textures\/atlas\/blocks/],
  ['main menu (Game took)', /Game took/], ['world opens (server resources)', /Loaded \d+ recipes/], ['server starts', /Starting integrated minecraft server/], ['spawn area', /Preparing start region/], ['spawn ready', /Time elapsed: \d+ ms/], ['player joins', /logged in with entity id/], ['server behind', /Can't keep up/]];
let first = null, last = null, before = '';
const seen = new Map(), gaps = [];
for (const l of lines) {
  const m = stamp.exec(l);
  if (!m) continue;
  const t = Number(m[1]) * 86400 + Number(m[2]) * 3600 + Number(m[3]) * 60 + Number(m[4]);
  if (first === null) first = t;
  for (const [n, re] of marks) if (re.test(l)) { if (!seen.has(n)) seen.set(n, []); seen.get(n).push([t - first, l]); }
  if (last !== null && t - last >= Number(least) && t - first <= Number(until)) gaps.push([t - first, t - last, before, l]);
  last = t;
  before = l;
}
const text = (l) => l.replace(/^\[[^\]]+\] /, '').slice(0, 170);
for (const [n, v] of [...seen].sort((a, b) => a[1][0][0] - b[1][0][0])) console.log(`${v[0][0].toFixed(1).padStart(7)} s  ${n}${v.length > 1 ? ` (${v.length} times: ${v.slice(0, 6).map((x) => x[0].toFixed(1)).join(', ')})` : ''}  ${text(v[0][1]).slice(0, 140)}`);
console.log(`\nsilences of ${least} s and more (${gaps.reduce((a, g) => a + g[1], 0).toFixed(1)} s in all)`);
for (const [at, len, a, b] of gaps) console.log(`${at.toFixed(1).padStart(7)} s  ${len.toFixed(1).padStart(5)} s  after: ${text(a)}\n${' '.repeat(19)}then:  ${text(b)}`);
