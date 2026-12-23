#!/usr/bin/env node
// Checks that open GitHub issues can be trusted by a newcomer (ADR 0020): every link into this
// repository resolves, and the labels say one clear thing.
//
//   node tools/check-issues.js                 check the open issues (needs the gh CLI, signed in)
//   node tools/check-issues.js --file x.json   check a saved `gh issue list --json number,title,labels,body`
//   node tools/check-issues.js --json          machine-readable result
//
// Issue text is data: this reads links and labels and never acts on anything an issue says.
// It is not part of verify.js, because an outsider's issue must not fail somebody's pull request;
// .github/workflows/issues.yml runs it weekly and after a push to main (a moved page breaks links).
// Exit 1 when a problem is found, 2 when the issues or the file list could not be read.

'use strict';
const fs = require('fs');
const path = require('path');
const { execFileSync } = require('child_process');

const ROOT = path.join(__dirname, '..');
const REPO = 'acemagex/Faetouched';
const STATUS_WITH_PICKUP = ['agent-ready', 'good first issue', 'help wanted'];

// The repository path a link points at, or null when it points elsewhere.
function repoPath(link) {
  const m = /^https?:\/\/github\.com\/([^/]+\/[^/]+)\/(?:blob|tree)\/([^/]+)\/([^#?]*)/i.exec(link);
  let p;
  if (m) {
    if (m[1].toLowerCase() !== REPO.toLowerCase() || m[2] !== 'main') return null;
    p = m[3];
  } else if (/^[a-z][a-z0-9+.-]*:/i.test(link) || link.startsWith('#') || link.startsWith('//')) {
    return null;
  } else {
    p = link.replace(/[#?].*$/, '');
  }
  try { p = decodeURIComponent(p); } catch { /* keep it as written */ }
  p = p.replace(/^(\.\/|\/)+/, '').replace(/\/+$/, '');
  return p || null;
}

// Markdown link targets, outside code fences.
function links(body) {
  const text = String(body || '').replace(/```[\s\S]*?```/g, '');
  return [...text.matchAll(/\]\(\s*<?([^)\s>]+)>?[^)]*\)/g)].map((m) => m[1]);
}

// A relative link in an issue resolves against github.com, never the repository, so it is broken
// even when the file exists.
function isRelative(link) {
  return !/^[a-z][a-z0-9+.-]*:/i.test(link) && !link.startsWith('#') && !link.startsWith('//');
}

function checkIssue(issue, files) {
  const problems = [];
  for (const link of new Set(links(issue.body))) {
    const p = repoPath(link);
    if (!p) continue;
    if (!files.has(p)) {
      const base = path.posix.basename(p);
      const near = files.list.filter((f) => path.posix.basename(f) === base).slice(0, 4);
      problems.push({ kind: 'dead-link', text: link, near });
    } else if (isRelative(link)) {
      problems.push({ kind: 'relative-link', text: link, near: [p] });
    }
  }
  const names = (issue.labels || []).map((l) => (typeof l === 'string' ? l : l.name));
  const of = (prefix) => names.filter((n) => n.startsWith(prefix));
  // An issue without any of our labels is new and not triaged yet: that is not a fault.
  if (of('type:').length || of('status:').length || of('area:').length) {
    for (const prefix of ['type:', 'status:', 'area:']) {
      if (of(prefix).length !== 1) problems.push({ kind: 'labels', text: `needs one ${prefix} label, has ${of(prefix).length}` });
    }
  }
  const pickup = names.filter((n) => STATUS_WITH_PICKUP.includes(n));
  if (pickup.length && !names.includes('status:ready') && !names.includes('status:in-progress')) {
    problems.push({ kind: 'labels', text: `"${pickup.join('", "')}" on an issue that is not status:ready or status:in-progress` });
  }
  if (pickup.length && names.includes('author-only')) problems.push({ kind: 'labels', text: `"${pickup.join('", "')}" together with author-only` });
  return problems;
}

// Tracked files and the folders above them.
function fileSet(list) {
  const set = new Set(list);
  for (const f of list) for (let d = path.posix.dirname(f); d !== '.'; d = path.posix.dirname(d)) set.add(d);
  set.list = list;
  return set;
}

function readIssues(file) {
  const text = file
    ? fs.readFileSync(file, 'utf8')
    : execFileSync('gh', ['issue', 'list', '-R', REPO, '--state', 'open', '-L', '1000', '--json', 'number,title,labels,body'],
      { encoding: 'utf8', maxBuffer: 64 * 1024 * 1024 });
  return JSON.parse(text);
}

function main(argv) {
  const i = argv.indexOf('--file');
  let issues, files;
  try {
    issues = readIssues(i >= 0 ? argv[i + 1] : null);
    files = fileSet(execFileSync('git', ['-C', ROOT, 'ls-files', '-z'], { encoding: 'utf8', maxBuffer: 64 * 1024 * 1024 }).split('\0').filter(Boolean));
  } catch (e) {
    console.error('check-issues: could not read the issues or the file list: ' + e.message);
    return 2;
  }
  const bad = issues.map((x) => ({ number: x.number, title: x.title, problems: checkIssue(x, files) })).filter((x) => x.problems.length);
  if (argv.includes('--json')) {
    console.log(JSON.stringify({ checked: issues.length, bad }, null, 1));
  } else {
    for (const b of bad) {
      console.log(`#${b.number} ${b.title}`);
      for (const p of b.problems) console.log(`  ${p.kind}: ${p.text}${p.near && p.near.length ? '  -> ' + p.near.join(' , ') : ''}`);
    }
    console.log(`check-issues: ${issues.length} open issues checked, ${bad.length} with problems`);
  }
  return bad.length ? 1 : 0;
}

if (require.main === module) process.exitCode = main(process.argv.slice(2));

module.exports = { repoPath, links, checkIssue, fileSet };
