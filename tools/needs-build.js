#!/usr/bin/env node
// Says whether a pull request needs the mods built (.github/workflows/checks.yml): "build=false" if it changes documents
// alone, else "build=true". The author's call, 2026-12-25 (knowledge/guides/testing/how-much-is-tested.md).
//
//   node tools/needs-build.js            what HEAD, GitHub's merge commit, changes against its first parent
//
// The mods' builds read code, data, schemas and typings, and no document but those in TESTED_DOCS.
'use strict';
const { execFileSync } = require('child_process');

// Documents a mod's own tests read: Instinct runs the examples in its docs (DocsTest, GroupTest).
const TESTED_DOCS = ['suite/instinct/docs/'];

// Any other Markdown file, the generated text index, and the knowledge folder with its maps and pictures.
const isDocument = (file) => !TESTED_DOCS.some((d) => file.startsWith(d)) && (/\.md$/i.test(file) || /^llms[\w-]*\.txt$/.test(file) || file.startsWith('knowledge/'));

/** files: the changed paths, a moved file as its old and its new one. No files is no answer, so it builds. */
const needsBuild = (files) => !files.length || files.some((f) => !isDocument(f));

module.exports = { needsBuild, isDocument, TESTED_DOCS };

if (require.main === module) {
  const out = execFileSync('git', ['diff', '--name-only', '--no-renames', '-z', 'HEAD^1', 'HEAD'], { encoding: 'utf8', maxBuffer: 1 << 26 });
  const files = out.split('\0').filter(Boolean);
  const code = files.filter((f) => !isDocument(f));
  console.error(`needs-build: ${files.length} file(s) changed, ${code.length} of them no document${code.length ? ` (${code.slice(0, 5).join(', ')}${code.length > 5 ? ', ...' : ''})` : ''}`);
  console.log(`build=${needsBuild(files)}`);
}
