// The mods whose code no tool of ours reads, because their developers refuse it. This is the one place that says so.
// Their other files (models, textures, texts, settings) may be read.
//
//   const { closedWhy } = require('./closed-jars');
//   closedWhy(buf)   why this jar's classes stay closed; undefined: they may be read. Opens no class to find out.
//
// A tool that goes through the classes of mods asks this for each jar, takes a jar inside a closed one as closed too,
// and names what it left closed. Users: hot-paths.js, missing-assets.js, config-drift.js, jar.js.
// Besides the list, a jar is closed that says so itself: by a notice to AI (META-INF/NOTICE-AI.txt), or by a licence
// at its top that forbids taking the code apart. So a mod installed tomorrow is left closed before anyone lists it.
'use strict';

/** mod: the ID in the jar's neoforge.mods.toml. why: said wherever the jar is left closed. */
const CLOSED = [
  { mod: 'streamsreflowing', why: 'its licence forbids decompiling, and its META-INF/NOTICE-AI.txt refuses analysis by AI' },
  { mod: 'journeymap', why: 'its licence forbids taking the code apart' },
];

const NOTICE = /^META-INF[/]NOTICE-AI([.][a-z]+)?$/i;
const LICENCE = /^(META-INF[/])?[^/]*(licen[sc]e|terms|eula|copying)[^/]*$/i;
const FORBIDS = /(may not|shall not|must not|not permit|not allowed|prohibit|forbid)[^.]{0,200}(revers[a-z]*[ -]?engineer|decompil|disassembl)/i;

/** The mods a jar holds itself. The mods it only needs stand under [[dependencies.x]] and don't count. */
const ownMods = (toml) => toml.split('[[').slice(1).filter((part) => /^\s*mods\s*\]\]/.test(part))
  .map((part) => /^\s*modId\s*=\s*["']([^"']+)/m.exec(part)).filter(Boolean).map((m) => m[1]);

function closedWhy(buf) {
  const { readEntries, readEntry } = require('./jar.js'); // here, since jar.js asks this file in turn
  const entries = readEntries(buf);
  const text = (e) => readEntry(buf, e).toString('utf8');
  const toml = entries.find((e) => e.name === 'META-INF/neoforge.mods.toml');
  const mods = toml ? ownMods(text(toml)) : [];
  const listed = CLOSED.find((c) => mods.includes(c.mod));
  if (listed) return listed.why;
  if (entries.some((e) => NOTICE.test(e.name))) return 'a notice to AI in it refuses that its code is read';
  if (entries.some((e) => LICENCE.test(e.name) && !/[.](class|jar|png)$|[/]$/i.test(e.name) && FORBIDS.test(text(e)))) return 'its licence forbids taking the code apart';
  return undefined;
}

module.exports = { CLOSED, closedWhy };
