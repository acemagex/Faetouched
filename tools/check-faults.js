// Every planted fault still finds its text, exactly once, in the file it names: those of the tools/*-mutants.js, and the
// world faults (suite/<mod>/testing/world-faults.json). Builds nothing. A change to that file can take the text away, and
// the fault tool then stops before its first run: four of Stint's stood so for days, and Instinct's before them.
//
//   node tools/check-faults.js
//
// A fault tool exports `planted: { in: '<folder>', faults: [{ name, file, from }] }` and runs only as the main program.
// What else a world fault needs (its row, its key) is checked by `node tools/suite.js check`.
'use strict';

const fs = require('fs');
const path = require('path');

const ROOT = path.resolve(__dirname, '..');

// { sources, faults: how many, problems: [text] }
function check(root = ROOT) {
  const problems = [];
  const texts = new Map();
  const read = (f) => {
    if (!texts.has(f)) texts.set(f, fs.existsSync(f) ? fs.readFileSync(f, 'utf8').split('\r\n').join('\n') : null);
    return texts.get(f);
  };

  const sources = []; // { at, in, faults }
  const folders = fs.readdirSync(path.join(root, 'tools')).filter((f) => f.endsWith('-mutants.js')).sort();
  for (const tool of folders) {
    const at = `tools/${tool}`;
    // Looked for first: without it, loading the tool would start its whole run.
    if (!/require\.main\s*[!=]==\s*module/.test(read(path.join(root, at)))) {
      problems.push(`${at}: runs as soon as it is loaded, so its faults can't be read: start it only if require.main === module`);
      continue;
    }
    const { planted } = require(path.join(root, at));
    if (!planted || !planted.faults || !planted.faults.length) problems.push(`${at}: exports no faults (planted: { in, faults })`);
    else sources.push({ at, ...planted });
  }
  for (const mod of fs.readdirSync(path.join(root, 'suite')).sort()) {
    const at = `suite/${mod}/testing/world-faults.json`;
    const text = read(path.join(root, at));
    if (text === null) continue;
    try {
      sources.push({ at, in: 'suite', faults: JSON.parse(text).faults.map(({ name, file, from }) => ({ name, file: String(file), from })) });
    } catch (e) {
      problems.push(`${at}: can't be read: ${e.message}`);
    }
  }

  let faults = 0;
  for (const s of sources) {
    for (const { name, file, from } of s.faults) {
      faults++;
      const text = read(path.join(root, s.in, file));
      const times = text === null ? 0 : text.split(from).length - 1;
      if (text === null) problems.push(`${s.at}: "${name}": ${s.in}/${file} is not there`);
      else if (times !== 1) problems.push(`${s.at}: "${name}": its text is ${times} times in ${s.in}/${file}, not once`);
    }
  }
  return { sources: sources.length, faults, problems };
}

module.exports = { check };

if (require.main === module) {
  const r = check();
  for (const p of r.problems) console.error(`ERROR: ${p}`);
  if (r.problems.length) console.error('Give each a text that fits the code of today and still plants the same fault, and run that one (--only "<name>"). Take it out only if the code it broke is gone.');
  console.log(`check-faults: ${r.faults} planted faults in ${r.sources} lists, ${r.problems.length} error(s)${r.problems.length ? ' — FAILED' : ' — OK'}`);
  process.exitCode = r.problems.length ? 1 : 0;
}
