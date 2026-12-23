// Tests for tools/check-issues.js: node tools/test-check-issues.js
'use strict';
const assert = require('assert');
const { repoPath, links, checkIssue, fileSet } = require('./check-issues.js');

let passed = 0;
const test = (name, fn) => { fn(); passed++; };
const files = fileSet(['README.md', 'knowledge/decisions/0001-a.md', 'suite/stint/docs/index.md']);
const BLOB = 'https://github.com/acemagex/Faetouched/blob/main/';
const issue = (body, labels = ['type:task', 'status:ready', 'area:suite']) => ({ number: 1, title: 't', body, labels: labels.map((name) => ({ name })) });
const kinds = (i) => checkIssue(i, files).map((p) => p.kind);

test('a full link to a tracked file or folder is fine', () => {
  assert.deepStrictEqual(kinds(issue(`[a](${BLOB}knowledge/decisions/0001-a.md#context) [b](https://github.com/acemagex/Faetouched/tree/main/suite/stint)`)), []);
});
test('a full link to a missing file is dead, and names a file of the same name', () => {
  const [p] = checkIssue(issue(`[a](${BLOB}knowledge/old/0001-a.md)`), files);
  assert.strictEqual(p.kind, 'dead-link');
  assert.deepStrictEqual(p.near, ['knowledge/decisions/0001-a.md']);
});
test('a relative link is a fault even when the file exists: GitHub resolves it against its own site', () => {
  assert.deepStrictEqual(kinds(issue('[a](/README.md)')), ['relative-link']);
  assert.deepStrictEqual(kinds(issue('[a](/decisions/0001-a.md)')), ['dead-link']);
});
test('other sites, other repositories, other branches, anchors and mail are left alone', () => {
  for (const l of ['https://example.com/x.md', 'https://github.com/other/repo/blob/main/x.md', 'https://github.com/acemagex/Faetouched/blob/dev/x.md', '#top', 'mailto:a@b.c']) {
    assert.strictEqual(repoPath(l), null, l);
  }
});
test('links in code blocks are not links; titles and angle brackets are read', () => {
  assert.deepStrictEqual(links('```\n[a](/x.md)\n```\n[b](</y.md>) [c](/z.md "title")'), ['/y.md', '/z.md']);
});
test('triaged issues carry exactly one type, status and area', () => {
  assert.deepStrictEqual(kinds(issue('', ['type:task', 'status:ready', 'status:blocked', 'area:suite'])), ['labels']);
  assert.deepStrictEqual(kinds(issue('', ['type:task', 'status:ready'])), ['labels']);
});
test('a new issue without our labels is not a fault', () => assert.deepStrictEqual(kinds(issue('hello', ['bug'])), []));
test('a pick-up label needs a ready issue, and never sits with author-only', () => {
  assert.deepStrictEqual(kinds(issue('', ['type:task', 'status:needs-design', 'area:suite', 'agent-ready'])), ['labels']);
  assert.deepStrictEqual(kinds(issue('', ['type:task', 'status:ready', 'area:suite', 'good first issue', 'author-only'])), ['labels']);
  assert.deepStrictEqual(kinds(issue('', ['type:task', 'status:ready', 'area:suite', 'agent-ready'])), []);
});
test('an empty body is read', () => assert.deepStrictEqual(kinds(issue(null)), []));

console.log(`test-check-issues: ${passed} passed`);
