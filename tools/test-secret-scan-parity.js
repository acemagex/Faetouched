#!/usr/bin/env node
// Runs the commit hook's secret scan (secret-scan.ps1) and GitHub's (check-repo-hygiene.js) over the same planted samples
// in a throwaway repository. GitHub's must flag every line the hook flags: a line that only the hook refuses can reach
// main, and then every commit that brings main in is refused on the maintainer's PC (2026-12-24).
// Needs PowerShell: Windows' own, or `pwsh` elsewhere (GitHub's Ubuntu machines have it). Without one it fails.
// The fake secrets are put together here, so neither scan finds one in this file. Run: node tools/test-secret-scan-parity.js
'use strict';

const assert = require('assert');
const fs = require('fs');
const os = require('os');
const path = require('path');
const { spawnSync } = require('child_process');
const { scanSecrets, listTrackedFiles, TOKEN_FORMATS, LABELS } = require('./check-repo-hygiene.js');

const PS1 = path.join(__dirname, 'secret-scan.ps1');
const SHELL = process.platform === 'win32' ? 'powershell.exe' : 'pwsh';
const repo = fs.mkdtempSync(path.join(os.tmpdir(), 'scan-parity-'));
const git = (...args) => {
  const r = spawnSync('git', ['-C', repo, ...args], { encoding: 'utf8' });
  assert.strictEqual(r.status, 0, `git ${args.join(' ')}: ${r.stderr}`);
};

const L = 'tok' + 'en'; // a label
const random = 'aB3dE5gH7jK9mN1p' + 'Q2rS4tU6vW8xY0zC';
const letters = 'abcdefghijklmnopqrstuvwx';
const accent = String.fromCharCode(0xe9);
const nbsp = String.fromCharCode(0xa0);
const nel = String.fromCharCode(0x85);
const smile = String.fromCodePoint(0x1f600);

// [what, line, flagged?]
const LINES = [
  ['the line that reached main', `const ${L} = raw.slice(at + 1);`, true],
  ['a plain word', `${L}: hunters`, true],
  ['six characters', `${L}=abcdef`, true],
  ['five characters', `${L}=abcde`, false],
  ['in quotes, with a colon', `"${L}": "correcthorse"`, true],
  ['capitals', `${L.toUpperCase()} = letmein-please`, true],
  ['a value that only begins like an example', `${L} = example-but-real`, true],
  ['a web address', `web` + `hook = https://example.invalid/hook`, true],
  ['name:value', `${L} = minecraft:stone`, true],
  ['a dollar sign', `${L} = $variable`, true],
  ['a template', `${L} = \${{ x }}`, false],
  ['true', `${L} = trueish-value`, false],
  ['stars', `${L} = ********`, false],
  ['stars, then more', `${L} = ****real`, true],
  ['the label inside a word', `my${L}s = abcdefgh`, false],
  ['the label after an underscore', `my_${L} = abcdefgh`, false],
  ['the label after an accent', `${accent}${L} = abcdefgh`, false],
  ['an accent does not hide the next label', `${accent}${L} = true ${L} = abcdefgh`, true],
  ['a short value does not hide the next label', `${L}=au` + `th="abcdefgh"`, true],
  ['a hard space', `${L}${nbsp}=${nbsp}abcdef`, true],
  ['a next-line character', `${L}${nel}=${nel}abcdef`, true],
  ['three emoji are six units', `${L}=${smile.repeat(3)}`, true],
  ...['au' + 'th', 'sec' + 'ret', 'pass' + 'wd', 'pass' + 'word', 'api' + 'key', 'api-' + 'key', 'client_' + 'secret', 'private-' + 'key'].map((w) => [`the label ${w}`, `${w} = abcdefgh`, true]),
  ['GitHub', `x gh${'p_'}${'a1'.repeat(18)}`, true],
  ['GitHub, new', `x github_${'pat_'}${'a1'.repeat(20)}`, true],
  ['Anthropic', `x sk-${'ant-'}${'a1'.repeat(10)}`, true],
  ['AWS', `x AK${'IA'}${'A1'.repeat(8)}`, true],
  ['Slack', `x xox${'b-'}${'a1'.repeat(5)}`, true],
  ['a private key', `-----BEGIN RSA ${'PRIVATE'} KEY-----`, true],
  ['a random string', `x ${random} y`, true],
  ['a random string with a slash', `x ${random.slice(0, 20)}/${random.slice(20)} y`, false],
  ['no digit', `x ${letters}ABCDEFGH y`, false],
  ['a hash', `x ${'c06111569e30af58d1ce'}${'c4b4ee4b545f0021172a'} y`, false],
  ['ignored by .secret-scan-ignore', `${L} = planted-and-fine`, false],
  ['an ignored format beside a real one', `sk-${'ant-'}${'okay'.repeat(6)} sk-${'ant-'}${'b2'.repeat(10)}`, true],
  ['a usual line', 'enabled = true', false],
];

const files = {
  'lines.txt': LINES.map((l) => l[1]).join('\n'),
  'windows.txt': `one\r\n${L} = abcdefgh\r\n`,
  'utf16le.txt': Buffer.from(`${String.fromCharCode(0xfeff)}a\r\n${L} = abcdefgh`, 'utf16le'),
  'utf16be.txt': Buffer.from(`${String.fromCharCode(0xfeff)}a\r\n${L} = abcdefgh`, 'utf16le').swap16(),
  'binary.bin': Buffer.from(`\0${L} = abcdefgh`),
  'big.txt': 'y '.repeat(6 * 1024 * 1024),
  'skipped/by path.txt': `${L} = abcdefgh`,
  [`a name with ${accent}.txt`]: `${L} = abcdefgh`,
  'not skipped.txt': `${L} = abcdefgh`,
};
const IGNORE = ['# a comment', 'path:skipped/*', ' path:not skipped.txt', 'match:^planted-', 'match:(okay){6}'].join('\n');

// "<file>:<line>" or "<file>" of every hit.
const places = (hits) => new Set(hits.map((h) => /^(.*?):(?:(\d+):)? /.exec(h)).map((m) => (m[2] ? `${m[1]}:${m[2]}` : m[1])));

function hook(staged) {
  const r = spawnSync(SHELL, ['-NoProfile', ...(process.platform === 'win32' ? ['-ExecutionPolicy', 'Bypass'] : []), '-File', PS1, ...(staged ? ['-Staged'] : [])], { cwd: repo, encoding: 'utf8' });
  if (r.error) throw new Error(`${SHELL} can't be started, so nothing was compared: ${r.error.message}`);
  assert.strictEqual(r.status, 1, `the hook's scan must find the samples: ${r.stdout}${r.stderr}`);
  return places(r.stdout.split(/\r?\n/).filter((l) => l.startsWith('  ')).map((l) => l.slice(2)));
}

try {
  git('init', '-q');
  for (const [name, content] of Object.entries(files)) {
    fs.mkdirSync(path.dirname(path.join(repo, name)), { recursive: true });
    fs.writeFileSync(path.join(repo, name), content);
  }
  fs.writeFileSync(path.join(repo, '.secret-scan-ignore'), IGNORE);
  git('-c', 'core.autocrlf=false', 'add', '-A');

  const should = new Set([
    ...LINES.map(([, , flagged], i) => (flagged ? `lines.txt:${i + 1}` : null)).filter(Boolean),
    'windows.txt:2', 'utf16le.txt:2', 'utf16be.txt:2', 'big.txt', `a name with ${accent}.txt:1`, 'not skipped.txt:1',
  ]);
  const what = (p) => { const m = /^lines\.txt:(\d+)$/.exec(p); return m ? `${p} (${LINES[m[1] - 1][0]})` : p; };
  const minus = (a, b) => [...a].filter((x) => !b.has(x)).map(what);

  for (const staged of [false, true]) {
    const mode = staged ? 'staged files' : 'tracked files';
    const theirs = hook(staged);
    const ours = places(scanSecrets(repo, listTrackedFiles(repo, staged), staged));
    assert.deepStrictEqual(minus(theirs, ours), [], `${mode}: only the hook flags these, so they could reach main`);
    assert.deepStrictEqual(minus(ours, should), [], `${mode}: GitHub's check flags these, and should not`);
    assert.deepStrictEqual(minus(should, ours), [], `${mode}: GitHub's check misses these`);
    // The hook reads staged UTF-16 as binary, a gap of its own; there GitHub's check may be the stricter one.
    assert.deepStrictEqual(minus(ours, theirs).filter((p) => !(staged && /^utf16/.test(p))), [], `${mode}: the hook misses these`);
    console.log(`ok - ${mode}: both flag the same ${theirs.size} of ${LINES.length + Object.keys(files).length - 1} samples`);
  }

  // A rule added to the script alone has no sample here yet, so the lists are compared too.
  const ps = fs.readFileSync(PS1, 'utf8');
  const formats = [.../\$formats = @\(([\s\S]*?)\r?\n\)/.exec(ps)[1].matchAll(/'([^']+)'/g)].map((m) => m[1]);
  assert.deepStrictEqual(TOKEN_FORMATS.map((r) => r.source), formats, 'the credential formats differ');
  const labels = /\\b\((auth.*?)\)\\b/.exec(ps)[1];
  assert.strictEqual(LABELS.replace(/\?:/g, '').replace(/\\-/g, '-'), labels, 'the labels differ');
  console.log('ok - both have the same credential formats and labels');
} finally {
  fs.rmSync(repo, { recursive: true, force: true, maxRetries: 5, retryDelay: 200 });
}
console.log('3 tests passed');
