#!/usr/bin/env node
// Runs the tests of the visualizer's data editors, which compare the editors with the suite's own schemas and
// recorded cases, so an editor can't drift from the mod whose files it writes. Part of tools/verify.js.
//
//   node tools/test-editors.js
//
// It runs every *.test.ts in visualizer/src/components/editor/ and in each visualizer/src/<name>-editor/. These need
// no node_modules (GitHub's check runs them on a bare clone): Node strips the types itself, so a test here imports
// only Node's own modules and relative .ts files.
'use strict';

const fs = require('fs');
const path = require('path');
const { spawnSync } = require('child_process');

const SRC = path.resolve(__dirname, '..', 'visualizer', 'src');

function main() {
  const [major, minor] = process.versions.node.split('.').map(Number);
  if (major < 22 || (major === 22 && minor < 18)) {
    console.error(`Node ${process.versions.node} can't run TypeScript by itself: the visualizer's editors need Node 24.`);
    process.exit(1);
  }
  const folders = ['components/editor', ...fs.readdirSync(SRC).filter((d) => d.endsWith('-editor'))];
  const tests = folders.flatMap((d) => fs.readdirSync(path.join(SRC, d), { recursive: true })
    .filter((f) => String(f).endsWith('.test.ts'))
    .map((f) => path.join(SRC, d, String(f)))).sort();
  if (tests.length === 0) {
    console.error('No editor test was found: visualizer/src/components/editor/ holds some.');
    process.exit(1);
  }
  const r = spawnSync(process.execPath, ['--test', '--test-reporter=spec', ...tests], { encoding: 'utf8', maxBuffer: 1 << 26 });
  const out = (r.stdout || '') + (r.stderr || '');
  const passed = Number(/^ℹ pass (\d+)/m.exec(out)?.[1] ?? 0);
  if (r.status !== 0 || passed === 0) {
    // The failures and their reasons come last: verify.js shows the first lines of what a failed check prints.
    console.error(out.slice(Math.max(0, out.indexOf('failing tests:'))));
    process.exit(1);
  }
  console.log(`${passed} editor tests in ${tests.length} files passed.`);
}

if (require.main === module) main();
