// A list of planted faults split over several machines: "--part 2/4" is the second of four parts. The parts are dealt out
// like cards, not cut into blocks, since neighbours in a list tend to be alike and equally slow. Together the parts hold
// each entry exactly once. Used by the mutant tools and tools/suite.js world-faults; tools/jobs.js starts the parts and
// puts their results together. Test: node tools/test-parts.js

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

module.exports = { parsePart, ofPart };
