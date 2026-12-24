#!/usr/bin/env node
// Runs the tests of the visualizer's data editors, which compare the editors with the suite's own schemas and
// recorded cases, so an editor can't drift from the mod whose files it writes. Part of tools/verify.js.
//
//   node tools/test-editors.js              every test
//   node tools/test-editors.js --changed    nothing if this branch changed no file that they look at (COVERS)
//
// It runs every *.test.ts in visualizer/src/components/editor/ and in each visualizer/src/<name>-editor/. These need
// no node_modules (GitHub's check runs them on a bare clone): Node strips the types itself, so a test here imports
// only Node's own modules and relative .ts files.
'use strict';

const fs = require('fs');
const os = require('os');
const path = require('path');
const { spawnSync } = require('child_process');
const { pathToFileURL } = require('url');

const ROOT = path.resolve(__dirname, '..');
const SRC = path.join(ROOT, 'visualizer', 'src');
const TRACE = path.join(__dirname, 'editor-tests-trace.mjs');
const AT_ONCE = 4; // test files; each is a Node process of its own

// What the tests look at. A path that ends in a slash stands for all below it, * for one name. Each run writes down
// what the tests open or import and fails if one of those is not here, so a new one can't be left out.
const COVERS = [
  'visualizer/src/',
  'visualizer/magic-staves.json',
  'suite/*/schemas/',
  'suite/*/src/main/resources/',
  'suite/*/src/test/resources/',
  'suite/cantrip/gradle.properties',
  'suite/trellis/src/main/java/dev/acemagex/trellis/core/world/TileBlocks.java',
  'minecraft/kubejs/assets/',
  'minecraft/kubejs/data/',
  'reference/dumps/',
  'tools/suite-schema-fixtures/',
  'tools/headless-test.d/trellis.json',
  'tools/test-editors.js',
  'tools/editor-tests-trace.mjs',
];
// Folders whose names alone are read, to look for a covered path in each.
const LISTED = ['suite/'];

const RULES = COVERS.map((c) => new RegExp(`^${c.replace(/[.+?^${}()|[\]\\]/g, '\\$&').replace(/\*/g, '[^/]+')}${c.endsWith('/') ? '' : '/?$'}`));
const covered = (p) => RULES.some((r) => r.test(p) || r.test(`${p}/`));

// Every file that differs from where this branch left main, new and deleted ones too; null if git can't say.
function changedFiles(root) {
  const git = (...args) => {
    const r = spawnSync('git', ['-C', root, ...args], { encoding: 'utf8', maxBuffer: 1 << 28 });
    return r.status === 0 ? r.stdout : null;
  };
  const base = git('merge-base', 'refs/remotes/origin/main', 'HEAD');
  if (!base) return null;
  const parts = [
    git('diff', '--name-only', '--no-renames', '--no-ext-diff', '-z', base.trim()),
    git('ls-files', '--others', '--exclude-standard', '-z'),
  ];
  return parts.includes(null) ? null : parts.join('').split('\0').filter(Boolean);
}

function main(argv = process.argv.slice(2)) {
  const [major, minor] = process.versions.node.split('.').map(Number);
  if (major < 22 || (major === 22 && minor < 18)) {
    console.error(`Node ${process.versions.node} can't run TypeScript by itself: the visualizer's editors need Node 24.`);
    process.exit(1);
  }
  if (argv.includes('--changed')) {
    const changed = changedFiles(ROOT);
    if (changed && !changed.some(covered)) {
      console.log('NOT NEEDED: this branch changed nothing that the editor tests look at.');
      return;
    }
  }
  const folders = ['components/editor', ...fs.readdirSync(SRC).filter((d) => d.endsWith('-editor'))];
  const tests = folders.flatMap((d) => fs.readdirSync(path.join(SRC, d), { recursive: true })
    .filter((f) => String(f).endsWith('.test.ts'))
    .map((f) => path.join(SRC, d, String(f)))).sort();
  if (tests.length === 0) {
    console.error('No editor test was found: visualizer/src/components/editor/ holds some.');
    process.exit(1);
  }
  const trace = fs.mkdtempSync(path.join(os.tmpdir(), 'editor-tests-'));
  let r;
  let looked;
  try {
    r = spawnSync(process.execPath, ['--import', pathToFileURL(TRACE).href, '--test', `--test-concurrency=${AT_ONCE}`, '--test-reporter=spec', ...tests], {
      encoding: 'utf8', maxBuffer: 1 << 26, env: { ...process.env, EDITOR_TESTS_TRACE: trace },
    });
    looked = new Set(fs.readdirSync(trace).flatMap((f) => fs.readFileSync(path.join(trace, f), 'utf8').split('\n').filter(Boolean)));
  } finally {
    fs.rmSync(trace, { recursive: true, force: true });
  }
  const out = (r.stdout || '') + (r.stderr || '');
  const passed = Number(/^ℹ pass (\d+)/m.exec(out)?.[1] ?? 0);
  if (r.status !== 0 || passed === 0) {
    // The failures and their reasons come last: verify.js shows the first lines of what a failed check prints.
    console.error(out.slice(Math.max(0, out.indexOf('failing tests:'))));
    process.exit(1);
  }
  const unseen = tests.map((t) => path.relative(ROOT, t).replace(/\\/g, '/')).filter((t) => !looked.has(t));
  if (unseen.length) {
    console.error(`What the tests look at was not written down (tools/editor-tests-trace.mjs), so COVERS can't be checked: ${unseen.join(', ')}`);
    process.exit(1);
  }
  const missing = [...looked].filter((p) => !covered(p) && !LISTED.includes(p)).sort();
  if (missing.length) {
    console.error(`The editor tests look at paths that COVERS in tools/test-editors.js leaves out, so --changed would not run them after a change there. Add:\n${missing.map((m) => `  ${m}`).join('\n')}`);
    process.exit(1);
  }
  console.log(`${passed} editor tests in ${tests.length} files passed.`);
}

module.exports = { covered, changedFiles };
if (require.main === module) main();
