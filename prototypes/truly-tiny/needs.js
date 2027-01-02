// Which mods some jars need and don't bring, the jars inside them included. A client that lacks one stops on a screen before
// the world loads, after its whole wait in the line. On its own: node prototypes/truly-tiny/needs.js <mods folder>
'use strict';
const fs = require('fs');
const path = require('path');
const { readEntries, readEntry } = require('../../tools/jar.js');

const soft = (t) => /type\s*=\s*["'](optional|incompatible|discouraged)["']/i.test(t) || /mandatory\s*=\s*false/.test(t);

/** What a neoforge.mods.toml brings and needs. Needs are written in two ways: [[dependencies.x]], or a list of { modId = ... }. */
function read(toml) {
  const mods = [], needs = [];
  for (const part of toml.split(/\r?\n/).filter((l) => !/^\s*#/.test(l)).join('\n').split(/^\s*(?=\[)/m)) {
    const id = (part.match(/^\s*modId\s*=\s*["']([^"']+)["']/m) || [])[1];
    if (/^\[\[\s*mods\s*\]\]/.test(part) && id) mods.push(id);
    if (/^\[\[\s*dependencies/.test(part) && id && !soft(part)) needs.push(id);
    for (const m of part.matchAll(/\{\s*modId\s*=\s*["']([^"']+)["'][^\n]*/g)) if (!soft(m[0])) needs.push(m[1]);
  }
  return { mods, needs };
}

/** ['commonnetworking (for Icarus-NeoForge-4.8.1.jar)', ...] */
function missing(jars) {
  const has = new Set(['minecraft', 'neoforge', 'java']), needs = [];
  const open = (buf, label) => {
    for (const e of readEntries(buf)) {
      if (/^META-INF\/(jarjar|jars)\/.*\.jar$/.test(e.name)) open(readEntry(buf, e), label);
      if (e.name !== 'META-INF/neoforge.mods.toml') continue;
      const said = read(readEntry(buf, e).toString('utf8'));
      said.mods.forEach((id) => has.add(id));
      said.needs.forEach((id) => needs.push([id, label]));
    }
  };
  for (const j of jars) open(fs.readFileSync(j), path.basename(j));
  return [...new Set(needs.filter(([id]) => !has.has(id)).map(([id, label]) => `${id} (for ${label})`))];
}

module.exports = { read, missing };

if (require.main === module) {
  const dir = process.argv[2], lacking = missing(fs.readdirSync(dir).filter((f) => f.endsWith('.jar')).map((f) => path.join(dir, f)));
  console.log(lacking.length ? 'missing: ' + lacking.join(', ') : 'nothing is missing');
  process.exit(lacking.length ? 1 : 0);
}
