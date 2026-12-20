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

const PERSONAL_PATH_RE = /(?:[A-Za-z]:[\\/]+Users[\\/]+Ace\b|[A-Za-z]:[\\/]+Modding[\\/]+claude-mods\b|AppData[\\/]+Roaming[\\/]+PrismLauncher[\\/]+instances[\\/]+Faetouched)/i;

// Secret scanning patterns mirroring tools/secret-scan.ps1.
const LABELLED_SECRET_RE = /["']?\b(auth|token|secret|passw(?:or)?d|api[_-]?key|webhook|client[_-]?secret|private[_-]?key)\b["']?\s*[:=]\s*["']?([^\s"',;]{6,})/i;
const TOKEN_FORMATS = [
  /gh[pousr]_[A-Za-z0-9]{36,}/,
  /github_pat_[A-Za-z0-9_]{40,}/,
  /sk-ant-[A-Za-z0-9_-]{20,}/,
  /AKIA[0-9A-Z]{16}/,
  /xox[abprs]-[A-Za-z0-9-]{10,}/,
  /-----BEGIN [A-Z ]*PRIVATE KEY-----/,
];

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
    const line = raw.trim();
    if (!line || line.startsWith('#')) continue;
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
    ? ['-C', root, '-c', 'core.quotePath=false', 'diff', '--cached', '--name-only', '--diff-filter=ACMR']
    : ['-C', root, '-c', 'core.quotePath=false', 'ls-files'];
  const out = execFileSync('git', args, { encoding: 'utf8', maxBuffer: 1 << 26 });
  return out.split(/\r?\n/).map((l) => l.trim()).filter(Boolean);
}

function scanSecrets(root, files, staged) {
  const { ignorePaths, ignoreMatches } = loadSecretIgnore(root);
  const hits = [];

  for (const rel of files) {
    if (ignorePaths.some((re) => re.test(rel))) continue;
    let buf;
    try {
      if (staged) {
        buf = execFileSync('git', ['-C', root, 'show', `:${rel}`], { maxBuffer: 12 * 1024 * 1024 });
      } else {
        const abs = path.join(root, rel);
        if (!fs.existsSync(abs) || fs.statSync(abs).isDirectory()) continue;
        if (fs.statSync(abs).size > 10 * 1024 * 1024) {
          hits.push(`${rel}: over 10 MB; add path:${rel} to .secret-scan-ignore if intended`);
          continue;
        }
        buf = fs.readFileSync(abs);
      }
    } catch {
      continue;
    }
    // Skip binary files (NUL byte in first 8 KB).
    if (buf.subarray(0, 8192).includes(0)) continue;
    const text = buf.toString('utf8');
    const lines = text.split(/\r?\n/);

    for (let i = 0; i < lines.length; i++) {
      const line = lines[i];
      for (const fmt of TOKEN_FORMATS) {
        const m = fmt.exec(line);
        if (m && !ignoreMatches.some((im) => im.test(m[0]))) {
          hits.push(`${rel}:${i + 1}: known token format (${mask(m[0])})`);
        }
      }
      const lm = LABELLED_SECRET_RE.exec(line);
      if (lm) {
        const val = lm[2];
        const looksPlaceholder = /^(true|false|null|none|empty|changeme|example|placeholder|test|dummy|your_|<|\$|%|\{)/i.test(val)
          || /^[a-z0-9_.-]+:[a-z0-9_./-]+$/i.test(val)
          || val.startsWith('http://') || val.startsWith('https://');
        if (!looksPlaceholder && !ignoreMatches.some((im) => im.test(val))) {
          // Only flag labelled values with plausible secret entropy (>= 3.3) or length >= 16 mixed.
          if (shannonEntropy(val) >= 3.6 && /[A-Za-z]/.test(val) && /\d/.test(val)) {
            hits.push(`${rel}:${i + 1}: labelled ${lm[1]} value (${mask(val)})`);
          }
        }
      }
    }
  }
  return hits;
}

function checkHygiene(root, opts = {}) {
  const errors = [];
  const warnings = [];
  let files = [];
  try {
    files = listTrackedFiles(root, Boolean(opts.staged));
  } catch (err) {
    return { ok: false, errors: [`git ls-files failed: ${err.message}`], warnings };
  }

  // 1. Secret scan.
  const secretHits = scanSecrets(root, files, Boolean(opts.staged));
  for (const h of secretHits) errors.push(`secret: ${h}`);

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
  for (const rel of files) {
    const isPortable = PORTABLE_PREFIXES.some((p) => (p.endsWith('/') ? rel.startsWith(p) : rel === p));
    if (!isPortable) continue;
    // Historical api-sketch files inside suite/*/docs are archived in Wave 1; skip if already moved.
    if (/\/docs\/api-sketch/.test(rel)) continue;
    const abs = path.join(root, rel);
    if (!fs.existsSync(abs) || fs.statSync(abs).isDirectory()) continue;
    const buf = fs.readFileSync(abs);
    if (buf.subarray(0, 4096).includes(0)) continue;
    const lines = buf.toString('utf8').split(/\r?\n/);
    for (let i = 0; i < lines.length; i++) {
      if (PERSONAL_PATH_RE.test(lines[i])) {
        const msg = `${rel}:${i + 1}: hardcoded local machine path in contributor-facing file`;
        if (opts.publicAudit) errors.push(msg);
        else warnings.push(msg);
      }
    }
  }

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

  return { ok: errors.length === 0, scanned: files.length, errors, warnings };
}

function main() {
  const args = process.argv.slice(2);
  const root = path.resolve(__dirname, '..');
  const opts = {
    publicAudit: args.includes('--public-audit'),
    staged: args.includes('--staged'),
    json: args.includes('--json'),
  };
  const res = checkHygiene(root, opts);
  if (opts.json) {
    console.log(JSON.stringify(res, null, 2));
  } else {
    for (const w of res.warnings) console.log(`warning: ${w}`);
    for (const e of res.errors) console.error(`ERROR: ${e}`);
    console.log(`check-repo-hygiene: ${res.scanned} tracked file(s) scanned, ${res.errors.length} error(s), ${res.warnings.length} warning(s)${res.ok ? ' — OK' : ' — FAILED'}`);
  }
  process.exit(res.ok ? 0 : 1);
}

module.exports = { checkHygiene, scanSecrets };
if (require.main === module) main();
