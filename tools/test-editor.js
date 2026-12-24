#!/usr/bin/env node
// Tests of the visualizer's editors that need no npm package: the shared parts (visualizer/src/editor/), the dev
// server's side (visualizer/server/) and whatever an editor adds in files named *.editor.test.ts.
//
//   node tools/test-editor.js
'use strict';

const fs = require('fs');
const path = require('path');
const { spawnSync } = require('child_process');

const VISUALIZER = path.join(path.resolve(__dirname, '..'), 'visualizer');

function find(dir, wanted) {
  return fs.readdirSync(path.join(VISUALIZER, dir), { withFileTypes: true }).flatMap((e) => {
    const rel = `${dir}/${e.name}`;
    if (e.isDirectory()) return find(rel, wanted);
    return wanted(rel) ? [rel] : [];
  });
}

const files = [
  ...find('src', (f) => (f.startsWith('src/editor/') && f.endsWith('.test.ts')) || f.endsWith('.editor.test.ts')),
  ...find('server', (f) => f.endsWith('.test.ts')),
];
const r = spawnSync(process.execPath, ['--test', '--test-reporter=spec', ...files], { cwd: VISUALIZER, encoding: 'utf8', maxBuffer: 1 << 25 });
const out = `${r.stdout || ''}${r.stderr || ''}`;
const passed = Number(/pass (\d+)/.exec(out)?.[1] ?? 0);
if (r.status !== 0 || passed === 0) {
  console.log(out);
  console.log(`editor tests: FAILED (${files.length} files)`);
  process.exit(1);
}
console.log(`editor tests: ${passed} passed, in ${files.length} files`);
