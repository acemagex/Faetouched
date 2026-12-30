#!/usr/bin/env node
// check-docs-follow: a change to behaviour also updates a page that describes it, or says why no page needs it.
//
//   node tools/check-docs-follow.js                    this branch since it left main, uncommitted files included: warns only
//   node tools/check-docs-follow.js --base <commit>    the same against a commit; fails (exit 1) when no page followed
//   node tools/check-docs-follow.js --github           in GitHub Actions: base HEAD^1, text from the event file
//
// Which pages count:
//   - a file in suite/<mod>/ or fixes/ needs a page in that mod's own docs/ (each changed mod needs its own);
//   - any other file needs one of the pages whose `covers:` list matches it. One changed page is enough for all
//     such files. A file that no page covers needs nothing.
//   - a mod whose mod_version changes (gradle.properties) needs that version on one of its pages that changed with it.
// Lesson files and very wide patterns (tools/**) never count. A decision page counts when it changed, but never
// asks for a change by itself.
// Left out, because they cannot change behaviour: tests, generated files, art, prose, and edits that touch only
// white space or comment lines.
// The other way to pass is a line in the pull request text:  Docs: none needed, because <reason>
//
// Pull request text and file names can come from strangers: they are only ever matched as data, never put in a
// command and never printed raw (GitHub Actions obeys "::" at the start of a line, and "##[" anywhere in one).
// Test: node tools/test-check-docs-follow.js
'use strict';
const fs = require('fs');
const path = require('path');
const { spawnSync } = require('child_process');
const { buildMap } = require('./gen-knowledge-v2-map.js');
const { globToRegex, DEFAULT_PILOT_TARGETS } = require('./check-knowledge-v2.js');

const ROOT = path.resolve(__dirname, '..');
const OPT_OUT = 'Docs: none needed, because <reason>';

// ---------------------------------------------------------------- what counts as a change of behaviour

const NO_BEHAVIOUR = [
  /\.(md|txt|png|jpe?g|gif|webp|ogg|wav|nbt|bbmodel|casc|psd|svg)$/i, // prose and art
  /^(suite\/[^/]+|fixes)\/docs\//,
  /^(art|structures|knowledge|reference\/(dumps|research))\//,
  /(^|\/)(test|tests|testing|gametest|test_world|[^/]*fixtures)\//, // tests
  /^tools\/(test-[^/]*|[^/]*-mutants)\.js$|^tools\/headless-test\.json$/,
  /^visualizer\/commands\.json$/, // the command reference itself: COMMANDS.md is written from it
  /^(llms\.txt|COMMANDS\.md|reference\/(modlist\.csv|mod-meta\.json|sources\.json))$/, // generated
  /(^|\/)(generated|package-lock\.json)(\/|$)|\.lock\.json$/,
  /^\.(agents|claude)\/rules\//,
  /^minecraft\/mods\/\.index\//, // Prism's record of a mod's version
  /(^|\/)(LICENSE[^/]*|\.gitignore|\.gitattributes|CODEOWNERS)$/,
];
// A whole line of comment. Code after a closed comment, or a line like "* 3;", is code.
const slashComment = (l) => /^\/\//.test(l) || /^\/\*(?!.*\*\/\s*\S)/.test(l) || /^\*(\/$|$|\s(?!.*(;|\*\/\s*\S.*)$))/.test(l);
const hashComment = (l) => /^#(?!!)/.test(l);
const SLASH = ['js', 'ts', 'tsx', 'mjs', 'java', 'json5', 'jsonc', 'gradle'];
const HASH = ['toml', 'properties', 'yml', 'yaml', 'sh', 'ps1', 'py', 'cfg'];
function commentTest(file) {
  const ext = path.posix.extname(file).slice(1).toLowerCase();
  if (SLASH.includes(ext)) return slashComment;
  return HASH.includes(ext) || (!ext && file.startsWith('.githooks/')) ? hashComment : null;
}

// c: { path, status: 'A'|'M'|'D', hunks: [{ added: [lines], removed: [lines] }] }; hunks only for an edited text file.
// White space is judged within each hunk: over the whole file, a moved line would look like no change.
const bare = (list) => list.join('').replace(/\s+/g, '');
function changesBehaviour(c) {
  if (NO_BEHAVIOUR.some((re) => re.test(c.path))) return false;
  return !onlyFormatting(c);
}
function onlyFormatting(c) {
  if (c.status !== 'M' || !c.hunks) return false;
  const comment = commentTest(c.path);
  return c.hunks.every((h) => bare(h.added) === bare(h.removed)
    || (!!comment && [...h.added, ...h.removed].every((l) => !l.trim() || comment(l.trim()))));
}
// A page followed when its words changed, not just its date.
function pageChanged(c) {
  if (c.status === 'D') return false;
  if (c.status !== 'M' || !c.hunks) return true;
  const words = (list) => bare(list.filter((l) => !/^updated:/.test(l)));
  return c.hunks.some((h) => words(h.added) !== words(h.removed));
}

// ---------------------------------------------------------------- which pages describe a file

const fixedPart = (glob) => glob.split(/[*?]/)[0];
const isGlob = (glob) => /[*?]/.test(glob);
// tools/**, minecraft/**: too wide to say what a page describes.
const isWide = (glob) => isGlob(glob) && fixedPart(glob).split('/').length - 1 < 2;

function modDocs(file) {
  const m = /^(suite\/[^/]+|fixes)\/./.exec(file);
  if (!m || /^suite\/(gradle|archive)$/.test(m[1]) || (m[1] !== 'fixes' && file.split('/').length < 3)) return null;
  return `${m[1]}/docs/`;
}

// pages: [{ id, covers }]. Returns the covering pages, most specific first: { id, score }.
function coveringPages(pages, file) {
  const out = [];
  for (const p of pages) {
    if (p.id.startsWith('knowledge/lessons/')) continue;
    let score = -1;
    for (const g of p.covers) {
      if (isWide(g) || !globToRegex(g).test(file)) continue;
      score = Math.max(score, isGlob(g) ? fixedPart(g).length : Infinity);
    }
    if (score >= 0) out.push({ id: p.id, score });
  }
  return out.sort((a, b) => b.score - a.score || a.id.localeCompare(b.id));
}
const isDecision = (id) => id.startsWith('knowledge/decisions/');
const mostSpecific = (list) => list.filter((p) => p.score === list[0].score).map((p) => p.id);

// The areas whose pages did not follow: [{ area, files, pages }]. A mod removed or renamed together with its pages
// has none left to update.
function findGaps(changes, pages) {
  const changedPages = new Set(changes.filter((c) => c.path.endsWith('.md') && pageChanged(c)).map((c) => c.path));
  const areas = new Map();
  const removed = (docs) => !pages.some((p) => p.id.startsWith(docs)) && changes.some((c) => c.status === 'D' && c.path.startsWith(docs) && c.path.endsWith('.md'));
  for (const c of changes.filter(changesBehaviour)) {
    const docs = modDocs(c.path);
    if (docs && removed(docs)) continue;
    const covering = coveringPages(pages, c.path);
    const key = docs || 'elsewhere';
    const a = areas.get(key) || { area: docs ? docs.slice(0, -6) : 'the rest of the repository', files: [], pages: new Set(), followed: false };
    if (docs) {
      a.followed = [...changedPages].some((p) => p.startsWith(docs));
      const own = covering.filter((p) => p.id.startsWith(docs));
      for (const id of own.length ? mostSpecific(own) : [`${docs}index.md`]) a.pages.add(id);
    } else {
      const asks = covering.filter((p) => !isDecision(p.id));
      if (!asks.length) continue;
      if (covering.some((p) => changedPages.has(p.id))) a.followed = true;
      for (const id of mostSpecific(asks)) a.pages.add(id);
    }
    a.files.push(c.path);
    areas.set(key, a);
  }
  return [...areas.values()].filter((a) => !a.followed).map(({ area, files, pages: p }) => ({ area, files, pages: [...p] }));
}

// The mods whose raised version stands on none of the pages in their docs/ that changed with it: [{ area, version }].
// read(path) gives a page as it is after the change. A new mod raises nothing yet.
function unnamedVersions(changes, read) {
  const out = [];
  for (const c of changes) {
    const m = /^(suite\/[^/]+|fixes)\/gradle\.properties$/.exec(c.path);
    if (!m || c.status !== 'M' || !c.hunks) continue;
    const version = (side) => c.hunks.flatMap((h) => h[side]).map((l) => (/^\s*mod_version\s*=\s*(\S+)/.exec(l) || [])[1]).find(Boolean);
    const now = version('added');
    if (!now || now === version('removed')) continue;
    const named = new RegExp(`(?<![\\d.])${now.replace(/[^A-Za-z0-9]/g, '\\$&')}(?!\\.?\\d)`);
    const pages = changes.filter((p) => p.path.startsWith(`${m[1]}/docs/`) && p.path.endsWith('.md') && pageChanged(p));
    if (!pages.some((p) => named.test(read(p.path)))) out.push({ area: m[1], version: now });
  }
  return out;
}

// The author's own reason for changing no page, on a line that may be a heading, a list item or a ticked box. Comments are taken out first, so the template's example is not one.
function optOut(text) {
  const shown = String(text || '').replace(/<!--[\s\S]*?(?:-->|$)/g, '');
  for (const line of shown.split(/\r?\n/)) {
    const m = /^[\s>*_`#+-]*(?:\d+[.)]\s*)?(?:\[[x ]\]\s*)?[*_`]*docs:[*_\s]*none needed,? because (.*)$/i.exec(line.slice(0, 1000));
    if (!m) continue;
    const reason = m[1].replace(/[*_`\s.]+$/, '').trim();
    if (!reason.startsWith('<') && (reason.match(/[\p{L}\p{N}]{2,}/gu) || []).length >= 2) return reason;
  }
  return null;
}

// ---------------------------------------------------------------- reading git

function git(root, args) {
  const r = spawnSync('git', ['-C', root, ...args], { encoding: 'utf8', maxBuffer: 1 << 28 });
  if (r.status !== 0) throw new Error(`git ${args[0]} failed: ${(r.stderr || (r.error && r.error.message) || '').trim()}`);
  return r.stdout;
}

// Changes from a commit to `to`, or to the working folder with its new files when `to` is not given.
function readChanges(root, base, to) {
  const range = to ? [base, to] : [base];
  const opts = ['-c', 'core.quotePath=false', 'diff', '--no-renames', '--no-ext-diff', '--no-color'];
  const parts = git(root, [...opts, '--name-status', '-z', ...range]).split('\0').filter(Boolean);
  const changes = [];
  for (let i = 0; i < parts.length; i += 2) changes.push({ path: parts[i + 1], status: parts[i] === 'A' || parts[i] === 'D' ? parts[i] : 'M' });
  if (!to) for (const p of git(root, ['ls-files', '--others', '--exclude-standard', '-z']).split('\0').filter(Boolean)) changes.push({ path: p, status: 'A' });
  // The edited lines, only where they can matter.
  const edited = changes.filter((c) => c.status === 'M' && (c.path.endsWith('.md') || !NO_BEHAVIOUR.some((re) => re.test(c.path))));
  for (let i = 0; i < edited.length; i += 100) {
    const some = edited.slice(i, i + 100);
    // One "diff --git" block for each file, in the order git lists them, which is by path in bytes.
    const blocks = git(root, [...opts, '-U0', ...range, '--', ...some.map((c) => `:(literal)${c.path}`)]).split(/^diff --git /m).slice(1);
    const byPath = [...some].sort((a, b) => Buffer.compare(Buffer.from(a.path), Buffer.from(b.path)));
    if (blocks.length !== byPath.length) continue; // cannot tell them apart: every edit then counts
    blocks.forEach((b, k) => {
      const hunks = b.split(/^@@ /m).slice(1); // none: binary, or only its mode changed
      if (!hunks.length) return;
      const side = (h, mark) => h.split('\n').slice(1).filter((l) => l[0] === mark).map((l) => l.slice(1));
      byPath[k].hunks = hunks.map((h) => ({ added: side(h, '+'), removed: side(h, '-') }));
    });
  }
  return changes;
}

function readPages(root) {
  const suite = path.join(root, 'suite');
  const mods = fs.existsSync(suite) ? fs.readdirSync(suite).map((m) => `suite/${m}/docs`) : [];
  return Object.values(buildMap(root, [...new Set([...DEFAULT_PILOT_TARGETS, ...mods])]).nodes).map(({ id, covers }) => ({ id, covers }));
}

// ---------------------------------------------------------------- the command

// Text safe to print: no control characters, and nothing GitHub Actions takes for a command.
const clean = (s) => String(s).replace(/[^\x20-\x7e\u00a0-\uffff]/g, '?').replace(/##\[/g, '#?[').replace(/::/g, ':?').slice(0, 200);
function describe(gaps) {
  const some = (list, n) => [...list.slice(0, n).map((x) => `     ${clean(x)}`), ...(list.length > n ? [`     and ${list.length - n} more`] : [])];
  return gaps.flatMap((g) => [`   ${clean(g.area)}: ${g.files.length} changed file(s), no page that describes them changed`,
    '    changed:', ...some(g.files, 4), '    described by:', ...some(g.pages, 6)]).join('\n');
}
const describeVersions = (list) => list.map((v) => `   ${clean(v.area)}: mod_version is ${clean(v.version)} now, and no page changed in ${clean(v.area)}/docs/ names it ("since ${clean(v.version)}", beside what is new)`).join('\n');
const HOW = `   Two ways to pass:
     1. do what is asked above for each part listed, in this pull request: update one of its pages, name the version on one; or
     2. put this line in the pull request's description:  ${OPT_OUT}
        (on a line of its own, outside any <!-- comment -->, with a reason of at least two words)`;

function main(argv) {
  const github = argv.includes('--github');
  const at = argv.indexOf('--base');
  let base = github ? 'HEAD^1' : at >= 0 ? argv[at + 1] : null;
  if (at >= 0 && !base) throw new Error('--base needs a commit');
  const strict = !!base;
  let text = '';
  if (github) text = (JSON.parse(fs.readFileSync(process.env.GITHUB_EVENT_PATH, 'utf8')).pull_request || {}).body || '';
  if (!base) {
    const ref = ['refs/remotes/origin/main', 'refs/heads/main'].find((r) => spawnSync('git', ['-C', ROOT, 'rev-parse', '-q', '--verify', r]).status === 0);
    if (!ref) { console.log('docs-follow: no main to compare with, nothing checked'); return 0; }
    const r = spawnSync('git', ['-C', ROOT, 'merge-base', ref, 'HEAD'], { encoding: 'utf8' });
    if (r.status !== 0) { console.log('docs-follow: this clone does not show where the branch left main, nothing checked'); return 0; }
    base = r.stdout.trim();
  }
  const changes = readChanges(ROOT, base, strict ? 'HEAD' : null);
  const gaps = findGaps(changes, readPages(ROOT));
  const versions = unnamedVersions(changes, (p) => (strict ? git(ROOT, ['show', `HEAD:${p}`]) : fs.readFileSync(path.join(ROOT, p), 'utf8')));
  if (!gaps.length && !versions.length) { console.log('docs-follow: OK, every changed part with a page of its own has one that changed too'); return 0; }
  if (optOut(text)) { console.log('docs-follow: OK, the pull request says why no page needs a change'); return 0; }
  const told = [gaps.length && `behaviour changed but its pages did not\n${describe(gaps)}`, versions.length && `a new version stands on no page\n${describeVersions(versions)}`].filter(Boolean);
  console.log(`docs-follow: ${strict ? 'FAILED' : 'WARNING'}, ${told.join('\n and ')}\n${HOW}`);
  return strict ? 1 : 0;
}

if (require.main === module) {
  try { process.exitCode = main(process.argv.slice(2)); } catch (e) { console.error(`docs-follow: could not check: ${clean(e.message)}`); process.exitCode = 2; }
}

module.exports = { findGaps, unnamedVersions, optOut, changesBehaviour, pageChanged, coveringPages, readChanges, readPages, describe };
