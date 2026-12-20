#!/usr/bin/env node
// Karpathy-style periodic wiki health & compaction report for Faetouched's knowledge base.
//
// Usage:
//   node tools/doc-health.js           human-readable markdown report
//   node tools/doc-health.js --json    structured JSON output
//
// Reports:
//   - Live docs over 12 KB (candidates to split or compact)
//   - Proposals with a decided verdict still sitting in active knowledge/proposals/
//   - Docs with long descriptions (> 200 chars) or dense lines (> 1,200 chars)
//   - Docs whose `files:` changed in git more recently than the doc itself (potential drift)
//   - Total live vs. archived knowledge footprint
'use strict';

const fs = require('fs');
const path = require('path');
const { execFileSync } = require('child_process');
const { parseFrontmatter } = require('./check-docs');

function walkMd(dir, out = []) {
  if (!fs.existsSync(dir)) return out;
  for (const e of fs.readdirSync(dir, { withFileTypes: true })) {
    const p = path.join(dir, e.name);
    if (e.isDirectory()) walkMd(p, out);
    else if (e.isFile() && e.name.endsWith('.md')) out.push(p);
  }
  return out;
}

function gitLastCommitUnix(root, rel) {
  try {
    const out = execFileSync('git', ['-C', root, 'log', '-1', '--format=%ct', '--', rel], { encoding: 'utf8', stdio: ['ignore', 'pipe', 'ignore'] }).trim();
    return out ? Number(out) : 0;
  } catch {
    return 0;
  }
}

function analyze(root) {
  const kRoot = path.join(root, 'knowledge');
  const all = walkMd(kRoot).sort();
  let liveBytes = 0;
  let liveCount = 0;
  let archiveBytes = 0;
  let archiveCount = 0;

  const oversized = [];
  const decidedProposals = [];
  const longDescs = [];
  const staleByCode = [];

  for (const abs of all) {
    const rel = path.relative(root, abs).replace(/\\/g, '/');
    const relK = path.relative(kRoot, abs).replace(/\\/g, '/');
    const bytes = fs.statSync(abs).size;

    if (relK.startsWith('archive/') || relK.startsWith('lessons/archive/')) {
      archiveBytes += bytes;
      archiveCount++;
      continue;
    }
    liveBytes += bytes;
    liveCount++;

    if (path.basename(relK) === 'index.md' || relK.startsWith('reference/') || relK.startsWith('generated/')) continue;
    const raw = fs.readFileSync(abs, 'utf8');
    const { fields } = parseFrontmatter(raw);
    const desc = fields.summary || fields.description || '';

    if (bytes > 12 * 1024) {
      oversized.push({ path: rel, kb: Number((bytes / 1024).toFixed(1)) });
    }
    if (desc.length > 200) {
      longDescs.push({ path: rel, chars: desc.length });
    }
    if (relK.startsWith('proposals/') && fields.verdict && ['adopted', 'rejected'].includes(fields.verdict.toLowerCase())) {
      decidedProposals.push({ path: rel, verdict: fields.verdict });
    }

    // Check drift against linked `files:` for non-mod core docs (fast sample).
    if (typeof fields.files === 'string' && !relK.startsWith('mods/') && !relK.startsWith('maintainer/')) {
      const m = /^\[([\s\S]*)\]$/.exec(fields.files.trim());
      if (m) {
        const docTs = gitLastCommitUnix(root, rel);
        const linked = m[1].split(',').map((s) => s.trim().replace(/^["']|["']$/g, '')).filter(Boolean).slice(0, 5);
        for (const f of linked) {
          const targetAbs = path.resolve(path.dirname(abs), f);
          if (!fs.existsSync(targetAbs)) continue;
          const targetRel = path.relative(root, targetAbs).replace(/\\/g, '/');
          const codeTs = gitLastCommitUnix(root, targetRel);
          if (docTs > 0 && codeTs > docTs + 7 * 86400) {
            staleByCode.push({ doc: rel, newerFile: targetRel, daysBehind: Math.round((codeTs - docTs) / 86400) });
            break;
          }
        }
      }
    }
  }

  oversized.sort((a, b) => b.kb - a.kb);
  staleByCode.sort((a, b) => b.daysBehind - a.daysBehind);

  return {
    liveCount,
    liveKB: Number((liveBytes / 1024).toFixed(1)),
    archiveCount,
    archiveKB: Number((archiveBytes / 1024).toFixed(1)),
    oversized,
    decidedProposals,
    longDescs,
    staleByCode,
  };
}

function main() {
  const root = path.resolve(__dirname, '..');
  const json = process.argv.includes('--json');
  const r = analyze(root);
  if (json) {
    console.log(JSON.stringify(r, null, 2));
    return;
  }
  console.log(`# Knowledge Health Report\n`);
  console.log(`- **Live docs:** ${r.liveCount} files (${r.liveKB} KB)`);
  console.log(`- **Archived cold storage:** ${r.archiveCount} files (${r.archiveKB} KB)`);
  console.log(`- **Oversized live docs (>12 KB):** ${r.oversized.length}`);
  console.log(`- **Decided proposals still in active proposals/:** ${r.decidedProposals.length}`);
  console.log(`- **Long frontmatter summaries (>200 chars):** ${r.longDescs.length}`);
  console.log(`- **Docs whose linked files changed >7d more recently:** ${r.staleByCode.length}\n`);

  if (r.oversized.length) {
    console.log('## Largest live docs (refactor candidates)');
    for (const o of r.oversized.slice(0, 15)) console.log(`- ${o.path} (${o.kb} KB)`);
    console.log('');
  }
  if (r.decidedProposals.length) {
    console.log('## Decided proposals ready to archive');
    for (const p of r.decidedProposals) console.log(`- ${p.path} (verdict: ${p.verdict})`);
    console.log('');
  }
  if (r.staleByCode.length) {
    console.log('## Potentially stale docs (linked code newer)');
    for (const s of r.staleByCode.slice(0, 15)) console.log(`- ${s.doc} (${s.daysBehind}d behind ${s.newerFile})`);
    console.log('');
  }
}

module.exports = { analyze };
if (require.main === module) main();
