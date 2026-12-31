#!/usr/bin/env node
// Checks repository hygiene, contributor portability, agent rule budgets,
// cross-platform secret scanning, and public-launch readiness.
//
// Usage:
//   node tools/check-repo-hygiene.js                 standard checks (secrets, budgets, portability)
//   node tools/check-repo-hygiene.js --public-audit  extra checks before publishing a clean public repo
//   node tools/check-repo-hygiene.js --staged        scan only staged files for secrets
//   node tools/check-repo-hygiene.js --json          JSON output
//
// Exit code: 0 on pass, 1 on any error.
'use strict';

const fs = require('fs');
const path = require('path');
const { execFileSync } = require('child_process');

const stripBom = (s) => (s.charCodeAt(0) === 0xfeff ? s.slice(1) : s);

const AGENTS_ROOT_MAX_BYTES = 8000;
const AGENTS_NESTED_MAX_BYTES = 5000;

// Contributor-facing paths that must never contain hardcoded personal machine paths.
const PORTABLE_PREFIXES = [
  'README.md',
  'CONTRIBUTING.md',
  'SECURITY.md',
  'AGENTS.md',
  'suite/',
  'fixes/',
  '.github/',
  'knowledge/guides/',
  'knowledge/maintainer/',
];

const PERSONAL_PATH_RE = /(?:[A-Za-z]:[\\/]+Users[\\/]+Ace\b|[A-Za-z]:[\\/]+(?:Modding|Programming)[\\/]+claude-mods\b|(?:AppData[\\/]+Roaming|[A-Za-z]:[\\/]+Modding)[\\/]+PrismLauncher[\\/]+instances[\\/]+Faetouched)/i;

// The secret rules of tools/secret-scan.ps1, which is the commit hook on Windows. This check runs on GitHub, so what it
// lets through reaches main and then blocks every commit there: it must flag at least everything the script flags.
// Change both together; tools/test-secret-scan-parity.js runs both over the same samples.
// .NET's \b and \s, spelled out, because JavaScript's differ outside ASCII. The value is only looked at, not consumed,
// so that a value too short to count doesn't hide a label inside it.
const WORD = String.raw`[\p{L}\p{Mn}\p{Nd}\p{Pc}]`;
const SPACE = String.raw`\f\n\r\t\v\x85\p{Z}`;
const LABELS = 'auth|token|secret|passw(?:or)?d|api[_\\-]?key|webhook|client[_\\-]?secret|private[_\\-]?key';
const LABELLED_SECRET_RE = new RegExp(`(?<!${WORD})(${LABELS})(?!${WORD})["']?[${SPACE}]*[:=][${SPACE}]*["']?(?=([^${SPACE}"',;]+))`, 'giu');
const LABELLED_MIN = 6;
const NO_SECRET_RE = /^(true|false|null|none|\$\{|<|\*+$)/i;
const TOKEN_FORMATS = [
  /gh[pousr]_[A-Za-z0-9]{36,}/g,
  /github_pat_[A-Za-z0-9_]{40,}/g,
  /sk-ant-[A-Za-z0-9_-]{20,}/g,
  /AKIA[0-9A-Z]{16}/g,
  /xox[abprs]-[A-Za-z0-9-]{10,}/g,
  /-----BEGIN [A-Z ]*PRIVATE KEY-----/g,
];
const RANDOM_RE = /[A-Za-z0-9_+/=-]{24,}/g;
const RANDOM_BITS = 4.5 - 1e-9; // the script asks for more than 4.5; a rounding difference must not let one through

// Paths that should never be shipped into a clean-start public repository.
const PRIVATE_ONLY_PATTERNS = [
  /^\.claude\/routing-log\.md$/,
  /^\.claude\/fable-week\.md$/,
  /^\.claude\/agy-routes\.json$/,
  /^\.claude\/settings\.local\.json$/,
  /^\.claude\/scheduled_tasks\.lock$/,
  /^reference\/sessions\//,
  /^reference\/research\/2026-12-11-rift-wizard-mechanics\.md$/,
];

function globToRegExp(glob) {
  const esc = glob.replace(/[.+^${}()|[\]\\]/g, '\\$&').replace(/\*/g, '.*').replace(/\?/g, '.');
  return new RegExp(`^${esc}$`, 'i');
}

function loadSecretIgnore(root) {
  const p = path.join(root, '.secret-scan-ignore');
  const ignorePaths = [];
  const ignoreMatches = [];
  if (!fs.existsSync(p)) return { ignorePaths, ignoreMatches };
  for (const raw of stripBom(fs.readFileSync(p, 'utf8')).split(/\r?\n/)) {
    const line = raw; // as the script reads it: a line with a space before "path:" is a comment
    if (line.startsWith('path:')) ignorePaths.push(globToRegExp(line.slice(5).trim()));
    else if (line.startsWith('match:')) ignoreMatches.push(new RegExp(line.slice(6).trim()));
  }
  return { ignorePaths, ignoreMatches };
}

function shannonEntropy(str) {
  const counts = new Map();
  for (const ch of str) counts.set(ch, (counts.get(ch) || 0) + 1);
  let h = 0;
  for (const c of counts.values()) {
    const p = c / str.length;
    h -= p * Math.log2(p);
  }
  return h;
}

function mask(s) {
  return s.length <= 8 ? '****' : `${s.slice(0, 4)}...(${s.length} chars)`;
}

function listTrackedFiles(root, staged) {
  const args = staged
    ? ['-C', root, 'diff', '--cached', '--name-only', '--diff-filter=ACMR', '-z']
    : ['-C', root, 'ls-files', '-z'];
  return execFileSync('git', args, { encoding: 'utf8', maxBuffer: 1 << 26 }).split('\0').filter(Boolean);
}

// A file's text, or null for a binary one. A byte-order mark decides the encoding, as it does for the script.
function decode(buf) {
  let text = null;
  if (buf.length >= 4 && (buf.readUInt32LE(0) === 0xfeff || buf.readUInt32BE(0) === 0xfeff)) {
    const read = buf.readUInt32LE(0) === 0xfeff ? 'readUInt32LE' : 'readUInt32BE';
    text = '';
    for (let i = 4; i + 4 <= buf.length; i += 4) {
      const c = buf[read](i);
      text += c <= 0x10ffff ? String.fromCodePoint(c) : '\ufffd';
    }
  } else if (buf.length >= 2 && buf.readUInt16LE(0) === 0xfeff) text = buf.toString('utf16le', 2);
  else if (buf.length >= 2 && buf.readUInt16BE(0) === 0xfeff) text = Buffer.from(buf.subarray(2, buf.length - (buf.length % 2))).swap16().toString('utf16le');
  if (text !== null) return text.includes('\0') ? null : text;
  return buf.subarray(0, 8192).includes(0) ? null : buf.toString('utf8');
}

// Whether some line of a text could hold a secret: false only if secretsIn finds nothing in any of them. Asking the whole
// text once is much quicker than asking each line. A line's end is a space to the labelled rule and no part of the others.
function mayHoldSecret(text) {
  for (const m of text.matchAll(LABELLED_SECRET_RE)) if (m[2].length >= LABELLED_MIN) return true;
  if (TOKEN_FORMATS.some((format) => text.search(format) >= 0)) return true;
  for (const [s] of text.matchAll(RANDOM_RE)) if (looksRandom(s)) return true;
  return false;
}

const looksRandom = (s) => /[A-Z]/.test(s) && /[a-z]/.test(s) && /\d/.test(s) && !s.includes('/') && shannonEntropy(s) > RANDOM_BITS;

// What looks like a secret in one line: [{ kind, value }].
function secretsIn(line) {
  const found = [];
  const lm = [...line.matchAll(LABELLED_SECRET_RE)].find((m) => m[2].length >= LABELLED_MIN);
  if (lm && !NO_SECRET_RE.test(lm[2])) found.push({ kind: `labelled ${lm[1]} value`, value: lm[2] });
  for (const format of TOKEN_FORMATS) for (const m of line.matchAll(format)) found.push({ kind: 'known token format', value: m[0] });
  for (const [s] of line.matchAll(RANDOM_RE)) {
    if (looksRandom(s)) found.push({ kind: 'random-looking string', value: s });
  }
  return found;
}

// The secrets in one file: its bytes, or the error met when reading it.
function secretsInFile(rel, buf, { ignorePaths, ignoreMatches }) {
  if (ignorePaths.some((re) => re.test(rel))) return [];
  if (!Buffer.isBuffer(buf)) return buf.code === 'ENOENT' ? [] : [`${rel}: could not be read`]; // tracked, but deleted here; else it fails closed, as the script does
  if (buf.length > 10 * 1024 * 1024) return [`${rel}: over 10 MB; add path:${rel} to .secret-scan-ignore if intended`];
  const text = decode(buf);
  if (text === null || !mayHoldSecret(text)) return [];
  return text.split(/\r?\n/).flatMap((line, i) => secretsIn(line)
    .filter(({ value }) => !ignoreMatches.some((im) => im.test(value)))
    .map(({ kind, value }) => `${rel}:${i + 1}: ${kind} (${mask(value)})`));
}

function read(root, rel, staged) {
  try {
    if (staged) return execFileSync('git', ['-C', root, 'show', `:${rel}`], { maxBuffer: 1 << 28, stdio: ['ignore', 'pipe', 'ignore'] });
    return fs.readFileSync(path.join(root, rel));
  } catch (e) {
    return e;
  }
}

function scanSecrets(root, files, staged) {
  const ignore = loadSecretIgnore(root);
  return files.flatMap((rel) => secretsInFile(rel, read(root, rel, staged), ignore));
}

// This computer's own paths in one contributor-facing file.
function ownPathsIn(rel, buf) {
  if (!PORTABLE_PREFIXES.some((p) => (p.endsWith('/') ? rel.startsWith(p) : rel === p))) return [];
  // Historical api-sketch files inside suite/*/docs are archived in Wave 1; skip if already moved.
  if (/\/docs\/api-sketch/.test(rel)) return [];
  if (!Buffer.isBuffer(buf)) return []; // deleted, or the secret scan says that it could not be read
  if (buf.subarray(0, 4096).includes(0)) return [];
  const text = buf.toString('utf8');
  if (!PERSONAL_PATH_RE.test(text)) return [];
  return text.split(/\r?\n/).flatMap((line, i) => (PERSONAL_PATH_RE.test(line) ? [`${rel}:${i + 1}: hardcoded local machine path in contributor-facing file`] : []));
}

// Both looks at every file as it is on disk, each read once and some at the same time: read one after another, most of
// the time went into waiting for the disk and the virus scanner. In the order of `files`.
const READS = 8;
async function lookThrough(root, files) {
  const ignore = loadSecretIgnore(root);
  const secrets = [];
  const ownPaths = [];
  let next = 0;
  await Promise.all(Array.from({ length: READS }, async () => {
    while (next < files.length) {
      const i = next++;
      const buf = await fs.promises.readFile(path.join(root, files[i])).catch((e) => e);
      secrets[i] = secretsInFile(files[i], buf, ignore);
      ownPaths[i] = ownPathsIn(files[i], buf);
    }
  }));
  return { secrets: secrets.flat(), ownPaths: ownPaths.flat() };
}

async function checkHygiene(root, opts = {}) {
  const errors = [];
  const warnings = [];
  let files = [];
  try {
    files = listTrackedFiles(root, Boolean(opts.staged));
  } catch (err) {
    return { ok: false, errors: [`git ls-files failed: ${err.message}`], warnings };
  }

  // 1. Secret scan.
  const looked = await lookThrough(root, files);
  for (const h of opts.staged ? scanSecrets(root, files, true) : looked.secrets) errors.push(`secret: ${h}`);

  // 2. AGENTS.md size caps (root & nested).
  for (const rel of files) {
    if (path.basename(rel) !== 'AGENTS.md') continue;
    const abs = path.join(root, rel);
    if (!fs.existsSync(abs)) continue;
    const bytes = fs.statSync(abs).size;
    const max = rel === 'AGENTS.md' ? AGENTS_ROOT_MAX_BYTES : AGENTS_NESTED_MAX_BYTES;
    if (bytes > max) {
      const msg = `${rel}: ${bytes} bytes exceeds ${max}-byte cap (keep AGENTS.md concise; link details out)`;
      if (opts.publicAudit) errors.push(msg);
      else warnings.push(msg);
    }
  }

  // 3. Hardcoded personal paths in contributor-facing files.
  (opts.publicAudit ? errors : warnings).push(...looked.ownPaths);

  // 4. Licence placeholder check on suite/ & fixes/.
  for (const propRel of ['suite/gradle.properties', 'fixes/gradle.properties']) {
    const abs = path.join(root, propRel);
    if (!fs.existsSync(abs)) continue;
    const text = fs.readFileSync(abs, 'utf8');
    if (/^\s*mod_license\s*=\s*All Rights Reserved/m.test(text)) {
      const msg = `${propRel}: mod_license is still placeholder "All Rights Reserved"`;
      if (opts.publicAudit) errors.push(msg);
      else warnings.push(msg);
    }
  }

  // 5. Public-audit checks (required community files + private-only tracked files).
  if (opts.publicAudit) {
    for (const req of ['LICENSE', 'README.md', 'CONTRIBUTING.md', 'SECURITY.md', 'AGENTS.md', '.github/PULL_REQUEST_TEMPLATE.md']) {
      if (!fs.existsSync(path.join(root, req))) {
        errors.push(`missing required community file: ${req}`);
      }
    }
    for (const rel of files) {
      if (PRIVATE_ONLY_PATTERNS.some((re) => re.test(rel))) {
        errors.push(`private/operational file should be excluded from public repo: ${rel}`);
      }
    }
  }

  // 6. A runner that starts a client itself sends it to a desktop that nobody sees (knowledge/guides/testing/hidden-clients.md).
  for (const rel of files) {
    if (!/^prototypes\/.*\.js$/.test(rel) || !fs.existsSync(path.join(root, rel))) continue;
    const text = fs.readFileSync(path.join(root, rel), 'utf8');
    if (text.includes("'--gameDir'") && !text.includes('hidden.again(')) errors.push(`${rel}: its client would open in the author's sight; add the two lines at the top of tools/hidden-desktop.js`);
  }

  return { ok: errors.length === 0, scanned: files.length, errors, warnings };
}

async function main() {
  const args = process.argv.slice(2);
  const root = path.resolve(__dirname, '..');
  const opts = {
    publicAudit: args.includes('--public-audit'),
    staged: args.includes('--staged'),
    json: args.includes('--json'),
  };
  const res = await checkHygiene(root, opts);
  if (opts.json) {
    console.log(JSON.stringify(res, null, 2));
  } else {
    for (const w of res.warnings) console.log(`warning: ${w}`);
    for (const e of res.errors) console.error(`ERROR: ${e}`);
    console.log(`check-repo-hygiene: ${res.scanned} tracked file(s) scanned, ${res.errors.length} error(s), ${res.warnings.length} warning(s)${res.ok ? ' — OK' : ' — FAILED'}`);
  }
  process.exit(res.ok ? 0 : 1);
}

module.exports = { checkHygiene, scanSecrets, listTrackedFiles, TOKEN_FORMATS, LABELS };
if (require.main === module) main();
