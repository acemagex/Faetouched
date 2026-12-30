#!/usr/bin/env node
// Tests of tools/needs-build.js and of its place in the workflow: node tools/test-needs-build.js
'use strict';
const assert = require('assert');
const fs = require('fs');
const path = require('path');
const { needsBuild, TESTED_DOCS } = require('./needs-build.js');

for (const docs of [['knowledge/log.md'], ['AGENTS.md', 'llms.txt', 'knowledge/world/map.json'], ['suite/stint/docs/testing.md', '.claude/rules/pack.md', 'reference/research/x.md']]) assert.strictEqual(needsBuild(docs), false, docs.join());
for (const code of ['suite/stint/src/main/java/A.java', 'suite/stint/gradle.properties', 'fixes/build.gradle', 'minecraft/kubejs/data/faetouched/x.json', 'prototypes/gases/traces/data/a.txt', 'tools/suite.js', '.github/workflows/checks.yml', 'suite/x/md', 'notes.md.java', 'suite/llms.txt', 'suite/instinct/docs/data-formats.md']) {
  assert.strictEqual(needsBuild(['knowledge/log.md', code]), true, code);
}
assert.strictEqual(needsBuild([]), true, 'nothing found is no answer');

// A mod that hands its docs folder to its tests (as Instinct's build.gradle does) must be on the list.
const suite = path.join(__dirname, '..', 'suite');
const handsOver = fs.readdirSync(suite).filter((mod) => {
  const gradle = path.join(suite, mod, 'build.gradle');
  return fs.existsSync(gradle) && /file\(['"]docs/.test(fs.readFileSync(gradle, 'utf8'));
});
assert.deepStrictEqual(handsOver.map((mod) => `suite/${mod}/docs/`), TESTED_DOCS, 'the mods whose tests read their docs');

// Each step after the question hangs on it, and only a clear "false" leaves one out.
const y = fs.readFileSync(path.join(__dirname, '..', '.github', 'workflows', 'checks.yml'), 'utf8').replace(/\r/g, '');
const after = y.slice(y.indexOf('node tools/needs-build.js')).split(/\n {6}- /).slice(1);
assert.ok(after.length >= 8, `${after.length} steps`);
for (const step of after) assert.match(step, /\n {8}if: steps\.what\.outputs\.build != 'false'( && .+)?\n/, step.split('\n')[0]);
console.log('needs-build: all tests passed');
