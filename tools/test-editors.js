#!/usr/bin/env node
// Runs the tests of the visualizer's data editors, which compare the editors with the suite's own schemas and
// recorded cases, so an editor can't drift from the mod whose files it writes. Part of tools/verify.js.
//
//   node tools/test-editors.js              every test
//   node tools/test-editors.js --changed    nothing if this branch changed no file that they look at (COVERS)
//
// It runs every *.test.ts under visualizer/src/, and fails on a test file by another ending, which nothing would run.
// Node strips the types itself, so a test here imports only Node's own modules and relative .ts files. The few that need
// the visualizer's packages stand in NEED_PACKAGES. Those come from visualizer/node_modules, a worktree's from the main
// folder; without them these tests are left out, which the last line says, but on GitHub that fails.
'use strict';

const fs = require('fs');
const { tempDir } = require('./temp.js');
const path = require('path');
const { spawnSync } = require('child_process');
const { pathToFileURL } = require('url');

const ROOT = path.resolve(__dirname, '..');
const SRC = path.join(ROOT, 'visualizer', 'src');
const TRACE = path.join(__dirname, 'editor-tests-trace.mjs');
const AT_ONCE = 4; // test files; each is a Node process of its own

// Tests that need the visualizer's npm packages, and one of those packages to look for.
const NEED_PACKAGES = ['visualizer/src/shared/magic.test.ts'];
const PACKAGE = 'zod';

// What the tests look at. A path that ends in a slash stands for all below it, * for one name. Each run writes down
// what the tests open or import and fails if one of those is not here, so a new one can't be left out.
const COVERS = [
  'visualizer/src/',
  'visualizer/magic-staves.json',
  'visualizer/package.json',
  'visualizer/package-lock.json',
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
  'tools/temp.js',
];
// What the tests make for themselves (tools/temp.js).
const OWN = 'local/temp/';
// Folders whose names alone are read, to look for a covered path in each; without the slash: a look whether it is there.
const LISTED = ['suite', 'suite/'];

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

// The tests under a folder, and the files that look like tests but that Node can't run as they are named.
function findTests(folder) {
  const all = fs.readdirSync(folder, { recursive: true, encoding: 'utf8' }).filter((f) => /[._-](test|spec)\.[cm]?[jt]sx?$/i.test(f)).sort().map((f) => path.join(folder, f));
  const run = (f) => f.endsWith('.test.ts');
  return { tests: all.filter(run), unrun: all.filter((f) => !run(f)) };
}

// The visualizer folder whose packages are installed: this one's or, in a worktree, the main folder's. Null without any.
function packagesFrom(root) {
  const r = spawnSync('git', ['-C', root, 'rev-parse', '--path-format=absolute', '--git-common-dir'], { encoding: 'utf8' });
  const folders = [root, ...(r.status === 0 ? [path.dirname(r.stdout.trim())] : [])].map((d) => path.join(d, 'visualizer'));
  return folders.find((d) => fs.existsSync(path.join(d, 'node_modules', PACKAGE, 'package.json'))) || null;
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
  const found = findTests(SRC);
  const { unrun } = found;
  const packages = packagesFrom(ROOT);
  const name = (t) => path.relative(ROOT, t).replace(/\\/g, '/');
  const tests = found.tests.filter((t) => packages || !NEED_PACKAGES.includes(name(t)));
  const leftOut = found.tests.filter((t) => !tests.includes(t)).map(name);
  if (leftOut.length && process.env.CI === 'true') {
    console.error(`These tests need the visualizer's packages, which are not installed (npm ci in visualizer/): ${leftOut.join(', ')}`);
    process.exit(1);
  }
  if (tests.length === 0) {
    console.error('No editor test was found: visualizer/src/components/editor/ holds some.');
    process.exit(1);
  }
  if (unrun.length) {
    console.error(`No check runs these tests, because only *.test.ts is run: rename them.\n${unrun.map((f) => `  ${path.relative(ROOT, f)}`).join('\n')}`);
    process.exit(1);
  }
  const trace = tempDir('editor-tests-');
  let r;
  let looked;
  try {
    r = spawnSync(process.execPath, ['--import', pathToFileURL(TRACE).href, '--test', `--test-concurrency=${AT_ONCE}`, '--test-reporter=spec', ...tests], {
      encoding: 'utf8', maxBuffer: 1 << 26, env: { ...process.env, EDITOR_TESTS_TRACE: trace, EDITOR_TESTS_PACKAGES: packages || '' },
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
  const unseen = tests.map(name).filter((t) => !looked.has(t));
  if (unseen.length) {
    console.error(`What the tests look at was not written down (tools/editor-tests-trace.mjs), so COVERS can't be checked: ${unseen.join(', ')}`);
    process.exit(1);
  }
  const missing = [...looked].filter((p) => !covered(p) && !LISTED.includes(p) && !`${p}/`.startsWith(OWN)).sort();
  if (missing.length) {
    console.error(`The editor tests look at paths that COVERS in tools/test-editors.js leaves out, so --changed would not run them after a change there. Add:\n${missing.map((m) => `  ${m}`).join('\n')}`);
    process.exit(1);
  }
  console.log(`${passed} editor tests in ${tests.length} files passed.${leftOut.length ? ` NOT RUN, since the visualizer's packages are not installed: ${leftOut.join(', ')}` : ''}`);
}

module.exports = { covered, changedFiles, findTests };
if (require.main === module) main();
