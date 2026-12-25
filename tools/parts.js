// A list of planted faults split over several machines: "--part 2/4" is the second of four parts. The parts are dealt out
// like cards, not cut into blocks, since neighbours in a list tend to be alike and equally slow. Together the parts hold
// each entry exactly once. Used by the mutant tools and tools/suite.js world-faults; tools/jobs.js starts the parts and
// puts their results together. "--only" takes one group of them by how their names begin. Test: node tools/test-parts.js

function parsePart(text) {
  const m = /^([1-9]\d?)\/([1-9]\d?)$/.exec(text === undefined ? '' : text);
  if (!m || Number(m[1]) > Number(m[2])) throw new Error(`--part takes <number>/<how many>, such as 2/4, not ${text}`);
  return { part: Number(m[1]), of: Number(m[2]) };
}

/** The entries of one part, or the whole list without one. An empty part is an error: it would pass and prove nothing. */
function ofPart(list, text) {
  if (text === undefined) return list;
  const { part, of } = parsePart(text);
  const mine = list.filter((_, i) => i % of === part - 1);
  if (!mine.length) throw new Error(`part ${text} of ${list.length} is empty`);
  return mine;
}

/**
 * The names that "--only" means: those that begin so. "a cut,a hit" means either, so that one machine takes several small
 * groups; a name may hold a comma itself, so the whole text goes first. A beginning that no name has is an error: its
 * faults would be missing, and nobody told.
 */
function beginSo(names, only) {
  if (only === undefined) return names;
  const so = (begin) => names.filter((n) => n.startsWith(begin));
  if (so(only).length || !only.includes(',')) return so(only);
  const begins = only.split(',');
  const none = begins.find((b) => !b || !so(b).length);
  if (none !== undefined) throw new Error(`--only ${only}: no name begins with "${none}"`);
  return names.filter((n) => begins.some((b) => n.startsWith(b)));
}

module.exports = { parsePart, ofPart, beginSo };
