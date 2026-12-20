// Commit only your own lines of shared files on main (B-081).
//
// Several sessions (and scheduled runs) edit log.md, now.md and the indexes in
// the main folder at once. `git add` would take everyone's uncommitted lines,
// so this builds the commit in a private index from HEAD: your block is
// inserted into HEAD's version where it sits in your working copy, the shared
// index and everyone else's uncommitted lines stay as they were.
//
// Usage (from the main folder):
//   node tools/commit-lines.js -m "<message>" [--dry-run] <spec>...
//     insert:<path>=<block file>   the block (already written into <path>) as a pure insertion:
//                                  committed into HEAD's version at the same place, nothing else
//     file:<path>                  the whole working file, for a file only you edited
//                                  (check `git diff -- <path>` first: it is all committed)
// Refuses, committing nothing, when another session has <path> staged, when the
// block isn't in the file exactly once as added lines, or when HEAD moves while
// it works. --dry-run prints the diff it would commit.
// Known limit: HEAD is checked a few milliseconds before `git commit` reads it
// (git commit itself guards everything after, hooks included). A commit landing
// in that gap would be reverted by this one; the parent check after the commit
// catches it and says so, naming both commits. It stays `git commit` rather than
// commit-tree plus update-ref so the pre-commit hook (secret scan, gate) runs.
'use strict';
const fs = require('fs');
const path = require('path');
const { spawnSync } = require('child_process');

function sh(args, { cwd, env, input } = {}) {
  const r = spawnSync('git', args, { cwd, env: env || process.env, input, encoding: 'utf8', maxBuffer: 1 << 28 });
  return { code: r.status, out: r.stdout || '', err: r.stderr || '' };
}
function git(args, opts) {
  const r = sh(args, opts);
  if (r.code !== 0) throw new Error(`git ${args.join(' ')} failed:\n${r.err || r.out}`);
  return r.out;
}

// Splits text into lines that keep their "\n", so joining restores it byte for byte.
const linesOf = (text) => text.match(/[^\n]*\n|[^\n]+$/g) || [];

// Where the block was inserted, as a HEAD line index, from `git diff -U0 HEAD`.
// Returns { at, block } (block possibly with its blank lines rotated as the
// diff aligned them) or an error string.
function insertionPoint(rel, block, cwd) {
  // Decoded as latin1, like the block file, so non-ASCII lines (dashes, accents) compare byte for byte.
  const d = spawnSync('git', ['diff', '-U0', '--no-color', '--no-ext-diff', 'HEAD', '--', rel], { cwd, maxBuffer: 1 << 28 });
  if (d.status !== 0) throw new Error(`git diff failed:\n${String(d.stderr)}`);
  const diff = d.stdout.toString('latin1');
  const want = linesOf(block);
  const forms = [want];
  let k = 0;
  while (k < want.length && /^\r?\n$/.test(want[want.length - 1 - k])) k++;
  if (k && k < want.length) forms.push([...want.slice(want.length - k), ...want.slice(0, want.length - k)]);
  const hunks = [];
  for (const line of diff.split('\n')) {
    const m = line.match(/^@@ -(\d+)(?:,(\d+))? \+\d+(?:,\d+)? @@/);
    if (m) { hunks.push({ start: Number(m[1]), removed: m[2] === undefined ? 1 : Number(m[2]), added: [] }); continue; }
    if (hunks.length && line.startsWith('+') && !line.startsWith('+++')) hunks[hunks.length - 1].added.push(line.slice(1));
  }
  const strip = (l) => l.replace(/\n$/, '');
  const found = [];
  for (const h of hunks) {
    for (const form of forms) {
      const f = form.map(strip);
      for (let i = 0; i + f.length <= h.added.length; i++) {
        if (f.every((l, j) => h.added[i + j] === l)) found.push({ h, form });
      }
    }
  }
  if (!found.length) return `${rel}: the block isn't among the file's uncommitted added lines (write it into the file first, exactly as in the block file)`;
  // The block as written wins; the rotated form only stands in when the block as
  // written isn't there (the diff moved its blank lines). Either way, exactly once.
  const exact = found.filter((x) => x.form === want);
  const pick = exact.length ? exact : found;
  if (pick.length > 1) return `${rel}: the block appears more than once among the added lines (make it unique, or commit it by hand)`;
  const { h, form } = pick[0];
  if (h.removed !== 0) return `${rel}: the block's lines replace committed text, so it isn't a pure insertion (use file:${rel} if the whole file is yours)`;
  return { at: h.start, block: form.join('') }; // -U0: a pure insertion after HEAD line `start`
}

function main(argv) {
  let message = null; let dry = false; let allowMain = false; const specs = [];
  for (let i = 0; i < argv.length; i++) {
    if (argv[i] === '-m') message = argv[++i];
    else if (argv[i] === '--dry-run') dry = true;
    else if (argv[i] === '--allow-main') allowMain = true;
    else specs.push(argv[i]);
  }
  if (!message || !specs.length) { console.log('usage: node tools/commit-lines.js -m "<message>" [--dry-run] insert:<path>=<block file> | file:<path> ... (see the header of this file)'); return 2; }
  const top = git(['rev-parse', '--show-toplevel']).trim();
  const branch = sh(['rev-parse', '--abbrev-ref', 'HEAD'], { cwd: top }).out.trim();
  const origin = sh(['remote', 'get-url', 'origin'], { cwd: top }).out.trim();
  if (branch === 'main' && /github\.com[:/]acemagex\/Faetouched(?:\.git)?$/i.test(origin) && !allowMain && !dry) {
    throw new Error('main is protected on GitHub; commit on a feature/task branch and open a Pull Request instead (pass --allow-main only if explicitly intended)');
  }
  const head = git(['rev-parse', 'HEAD'], { cwd: top }).trim();

  // Compute each file's new committed content from HEAD's.
  const plan = [];
  for (const spec of specs) {
    const m = spec.match(/^(insert|file):([^=]+?)(?:=(.+))?$/);
    if (!m || (m[1] === 'insert') !== !!m[3]) throw new Error(`can't read "${spec}": insert:<path>=<block file> or file:<path>`);
    const rel = m[2].replace(/\\/g, '/');
    const abs = path.join(top, rel);
    if (sh(['diff', '--cached', '--quiet', 'HEAD', '--', rel], { cwd: top }).code !== 0) throw new Error(`${rel} is staged in the shared index (another session's commit in progress): try again after it lands`);
    const tree = sh(['ls-tree', 'HEAD', '--', rel], { cwd: top }).out.trim();
    const mode = tree ? tree.split(/\s/)[0] : '100644';
    let text;
    if (m[1] === 'file') {
      text = fs.readFileSync(abs, 'latin1');
    } else {
      if (!tree) throw new Error(`${rel} isn't in HEAD: commit a new file with file:${rel}`);
      let block = fs.readFileSync(path.resolve(m[3]), 'latin1');
      if (!block.endsWith('\n')) block += '\n';
      const p = insertionPoint(rel, block, top);
      if (typeof p === 'string') throw new Error(p);
      // HEAD's version raw (latin1 keeps every byte), never trimmed.
      const r = spawnSync('git', ['cat-file', 'blob', `${head}:${rel}`], { cwd: top, maxBuffer: 1 << 28 });
      if (r.status !== 0) throw new Error(`${rel}: couldn't read HEAD's version`);
      const raw = r.stdout.toString('latin1');
      const lines = linesOf(raw);
      if (p.at > lines.length) throw new Error(`${rel}: insertion point past the end of HEAD's version`);
      if (p.at === lines.length && raw && !raw.endsWith('\n')) throw new Error(`${rel}: HEAD's version doesn't end in a newline`);
      text = lines.slice(0, p.at).join('') + p.block + lines.slice(p.at).join('');
    }
    plan.push({ rel, mode, text });
  }

  // The private index, built at the last moment from HEAD.
  const index = path.join(path.resolve(top, git(['rev-parse', '--git-common-dir'], { cwd: top }).trim()), `commit-lines-${process.pid}.index`);
  const env = { ...process.env, GIT_INDEX_FILE: index, GIT_OPTIONAL_LOCKS: '0' };
  try {
    git(['read-tree', head], { cwd: top, env });
    for (const p of plan) {
      const blob = spawnSync('git', ['hash-object', '-w', '--stdin'], { cwd: top, input: Buffer.from(p.text, 'latin1') });
      if (blob.status !== 0) throw new Error(`git hash-object failed: ${String(blob.stderr)}`);
      git(['update-index', '--add', '--cacheinfo', `${p.mode},${String(blob.stdout).trim()},${p.rel}`], { cwd: top, env });
    }
    const names = git(['diff', '--cached', '--name-only', head], { cwd: top, env }).split('\n').filter(Boolean).sort();
    const expected = plan.map((p) => p.rel).sort();
    if (!names.length) { console.log('commit-lines: nothing to commit: HEAD already has these lines.'); return 0; }
    if (names.some((r) => !expected.includes(r))) throw new Error(`staged files ${names.join(', ')} aren't the ones asked for`);
    const removed = git(['diff', '--cached', '--no-color', head], { cwd: top, env }).split('\n').filter((l) => /^-(?!--)/.test(l));
    const inserts = specs.filter((s) => s.startsWith('insert:')).length === specs.length;
    if (inserts && removed.length) throw new Error(`an insertion would remove committed lines:\n${removed.join('\n')}`);
    if (dry) { console.log(git(['diff', '--cached', '--no-color', head], { cwd: top, env })); console.log('commit-lines: dry run, nothing committed.'); return 0; }
    // Last moment: HEAD unchanged and nobody staged these paths meanwhile.
    if (git(['rev-parse', 'HEAD'], { cwd: top }).trim() !== head) throw new Error('HEAD moved while preparing: run it again');
    for (const p of plan) if (sh(['diff', '--cached', '--quiet', 'HEAD', '--', p.rel], { cwd: top }).code !== 0) throw new Error(`${p.rel} was staged meanwhile: run it again after that commit`);
    const c = sh(['commit', '-q', '-m', message], { cwd: top, env });
    process.stdout.write(c.out + c.err);
    if (c.code !== 0) throw new Error('git commit failed (above); nothing was committed');
    const parent = git(['rev-parse', 'HEAD^'], { cwd: top }).trim();
    if (parent !== head) throw new Error(`HEAD moved just before the commit: the new commit sits on ${parent} but was built on ${head}, so it undoes ${parent}'s changes outside ${names.join(', ')}. Tell the author before anything else; git diff ${parent} HEAD shows what it undid`);
    // Line the shared index up with the new HEAD for these paths (they weren't staged).
    git(['reset', '-q', 'HEAD', '--', ...names], { cwd: top });
    console.log(`commit-lines: committed ${names.join(', ')} as ${git(['rev-parse', '--short', 'HEAD'], { cwd: top }).trim()}; other sessions' uncommitted lines stay uncommitted.`);
    return 0;
  } finally { fs.rmSync(index, { force: true }); }
}

if (require.main === module) {
  try { process.exitCode = main(process.argv.slice(2)); } catch (err) { console.error(`commit-lines: ${err.message}`); process.exitCode = 1; }
}
module.exports = { insertionPoint, linesOf };
