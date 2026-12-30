// Every fault that a tools/*-mutants.js plants still finds its text, exactly once, in the file it names. Builds nothing.
// A change to that file can take the text away, and the fault tool then stops before its first run: four of Stint's stood
// so for days, and Instinct's before them.
//
//   node tools/check-faults.js
//
// A fault tool exports `planted: { in: '<folder>', faults: [{ name, file, from }] }` and runs only as the main program.
// The world faults (suite/<mod>/testing/world-faults.json) are checked by `node tools/suite.js check`.
'use strict';

const fs = require('fs');
const path = require('path');

const ROOT = path.resolve(__dirname, '..');

// { tools, faults: how many, problems: [text] }
function check(root = ROOT) {
  const dir = path.join(root, 'tools');
  const problems = [];
  let faults = 0;
  const texts = new Map();
  const read = (f) => {
    if (!texts.has(f)) texts.set(f, fs.existsSync(f) ? fs.readFileSync(f, 'utf8').split('\r\n').join('\n') : null);
    return texts.get(f);
  };
  const tools = fs.readdirSync(dir).filter((f) => f.endsWith('-mutants.js')).sort();
  for (const tool of tools) {
    // Looked for first: without it, loading the tool would start its whole run.
    if (!/require\.main\s*[!=]==\s*module/.test(read(path.join(dir, tool)))) {
      problems.push(`tools/${tool}: runs as soon as it is loaded, so its faults can't be read: start it only if require.main === module`);
      continue;
    }
    const { planted } = require(path.join(dir, tool));
    if (!planted || !planted.faults || !planted.faults.length) {
      problems.push(`tools/${tool}: exports no faults (planted: { in, faults })`);
      continue;
    }
    for (const { name, file, from } of planted.faults) {
      faults++;
      const text = read(path.join(root, planted.in, file));
      const where = `tools/${tool}: "${name}":`;
      if (text === null) problems.push(`${where} ${planted.in}/${file} is not there`);
      else if (text.split(from).length !== 2) problems.push(`${where} its text is ${text.split(from).length - 1} times in ${planted.in}/${file}, not once`);
    }
  }
  return { tools: tools.length, faults, problems };
}

module.exports = { check };

if (require.main === module) {
  const r = check();
  for (const p of r.problems) console.error(`ERROR: ${p}`);
  if (r.problems.length) console.error('Give each a text that fits the code of today and still plants the same fault, and run it: node tools/<mod>-mutants.js --only "<name>". Take it out only if the code it broke is gone.');
  console.log(`check-faults: ${r.faults} planted faults of ${r.tools} tools, ${r.problems.length} error(s)${r.problems.length ? ' — FAILED' : ' — OK'}`);
  process.exitCode = r.problems.length ? 1 : 0;
}
