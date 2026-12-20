#!/usr/bin/env node
// Exports a spotless, clean-history public repository tree strictly from a git
// commit (default: HEAD — never dirty working-tree files), excluding only
// private operational files listed in tools/public-exclude.json, then runs full
// verification + public-audit checks inside the exported copy.
//
// Usage:
//   node tools/prepare-public.js --out <target-folder> [--ref HEAD] [--init-git]
//
// Example:
//   node tools/prepare-public.js --out C:\Users\Ace\Faetouched-public --init-git
'use strict';

const fs = require('fs');
const path = require('path');
const { execFileSync, spawnSync } = require('child_process');

const ROOT = path.resolve(__dirname, '..');
const CHUNK_MAX_BYTES = 32 * 1024 * 1024;
const CHUNK_MAX_FILES = 500;

function opt(args, flag) {
  const i = args.indexOf(flag);
  return i >= 0 ? args[i + 1] : null;
}

function loadExcludes(root, ref) {
  let raw = null;
  try {
    raw = execFileSync('git', ['-C', root, 'show', `${ref}:tools/public-exclude.json`], {
      encoding: 'utf8',
      stdio: ['ignore', 'pipe', 'pipe'],
    });
  } catch {
    const fallback = path.join(root, 'tools', 'public-exclude.json');
    if (fs.existsSync(fallback)) raw = fs.readFileSync(fallback, 'utf8');
  }
  if (!raw) return [];
  const cfg = JSON.parse(raw);
  return cfg.excludePaths || [];
}

function listTreeBlobs(root, ref) {
  const out = execFileSync('git', ['-C', root, '-c', 'core.quotePath=false', 'ls-tree', '-r', '-l', '-z', ref], {
    encoding: 'utf8',
    maxBuffer: 1 << 26,
  });
  const entries = [];
  for (const rec of out.split('\0')) {
    if (!rec) continue;
    const tab = rec.indexOf('\t');
    if (tab < 0) continue;
    const meta = rec.slice(0, tab).trim().split(/\s+/);
    const rel = rec.slice(tab + 1);
    const [mode, type, oid, sizeStr] = meta;
    if (type !== 'blob') continue;
    entries.push({ mode, oid, size: Number(sizeStr) || 0, rel });
  }
  return entries;
}

function writeBatch(root, outDir, batch) {
  const input = batch.map((e) => e.oid).join('\n') + '\n';
  const expectedBytes = batch.reduce((sum, e) => sum + e.size + 128, 0);
  const buf = execFileSync('git', ['-C', root, 'cat-file', '--batch'], {
    input,
    maxBuffer: Math.max(64 * 1024 * 1024, expectedBytes * 2),
  });

  let offset = 0;
  for (const entry of batch) {
    const nl = buf.indexOf(0x0a, offset);
    if (nl < 0) throw new Error(`prepare-public: unexpected EOF reading git blob for ${entry.rel}`);
    const header = buf.subarray(offset, nl).toString('utf8');
    const parts = header.split(' ');
    if (parts.length < 3 || parts[1] !== 'blob') {
      throw new Error(`prepare-public: invalid cat-file header for ${entry.rel}: ${header}`);
    }
    const size = parseInt(parts[2], 10);
    const start = nl + 1;
    const end = start + size;
    if (end > buf.length) {
      throw new Error(`prepare-public: truncated blob for ${entry.rel} (${size} bytes)`);
    }
    const content = buf.subarray(start, end);
    const dst = path.join(outDir, entry.rel);
    fs.mkdirSync(path.dirname(dst), { recursive: true });
    fs.writeFileSync(dst, content);
    if (entry.mode === '100755' && process.platform !== 'win32') {
      fs.chmodSync(dst, 0o755);
    }
    offset = end + 1; // skip trailing LF after blob payload
  }
}

function exportRef(root, outDir, opts = {}) {
  const ref = opts.ref || 'HEAD';
  const excludes = opts.excludes || loadExcludes(root, ref);
  const blobs = listTreeBlobs(root, ref);

  fs.mkdirSync(outDir, { recursive: true });
  let copied = 0;
  let excluded = 0;
  let batch = [];
  let batchBytes = 0;

  const flush = () => {
    if (!batch.length) return;
    writeBatch(root, outDir, batch);
    copied += batch.length;
    batch = [];
    batchBytes = 0;
  };

  for (const entry of blobs) {
    const isExcluded = excludes.some((ex) => entry.rel === ex || entry.rel.startsWith(ex + '/'));
    if (isExcluded) {
      excluded++;
      continue;
    }
    if (batch.length >= CHUNK_MAX_FILES || (batch.length > 0 && batchBytes + entry.size > CHUNK_MAX_BYTES)) {
      flush();
    }
    batch.push(entry);
    batchBytes += entry.size;
  }
  flush();

  return { ref, copied, excluded };
}

function main() {
  const args = process.argv.slice(2);
  const outArg = opt(args, '--out');
  const ref = opt(args, '--ref') || 'HEAD';
  const initGit = args.includes('--init-git');

  if (!outArg) {
    console.error('Usage: node tools/prepare-public.js --out <folder> [--ref HEAD] [--init-git]');
    process.exit(2);
  }
  const outDir = path.resolve(outArg);
  if (fs.existsSync(outDir) && fs.readdirSync(outDir).length > 0) {
    console.error(`prepare-public: target folder already exists and is not empty: ${outDir}`);
    process.exit(1);
  }

  const res = exportRef(ROOT, outDir, { ref });
  console.log(`prepare-public: exported ${res.copied} committed file(s) from ${res.ref} to ${outDir} (excluded ${res.excluded} private/operational file(s))`);

  if (initGit) {
    execFileSync('git', ['init', '-b', 'main'], { cwd: outDir, stdio: 'inherit' });
    // Stage all files in the throwaway/new clean-start repo so hygiene/secret scan sees them as tracked.
    execFileSync('git', ['add', '--', '.'], { cwd: outDir, stdio: 'inherit' });
  }

  // Run verification + public audit inside the exported repo.
  const verifyScript = path.join(outDir, 'tools', 'verify.js');
  const v = spawnSync(process.execPath, [verifyScript, '--ci', ...(initGit ? ['--public'] : [])], {
    cwd: outDir,
    stdio: 'inherit',
  });
  if (v.status !== 0) {
    console.error('prepare-public: verification/public audit FAILED on exported tree!');
    process.exit(1);
  }

  console.log('\nprepare-public: CLEAN EXPORT PASSED ALL CHECKS!');
  if (initGit) {
    console.log('\nNext steps to publish your clean-history public repository:');
    console.log(`  1. Inspect staged tree in: ${outDir}`);
    console.log('  2. Create initial commit:  git -C "<outDir>" commit -m "Initial public release of Faetouched"');
    console.log('  3. Rename old private repo to archive (optional): gh repo rename Faetouched-archive -R acemagex/Faetouched');
    console.log('  4. Create & push public repo: gh repo create acemagex/Faetouched --public --source "<outDir>" --push');
    console.log('  5. Provision labels, Project board & Issues:');
    console.log('       node tools/gh-setup.js --repo acemagex/Faetouched --apply');
    console.log('       node tools/migrate-backlog.js --repo acemagex/Faetouched --apply');
  }
}

module.exports = { exportRef, listTreeBlobs, loadExcludes };
if (require.main === module) main();
