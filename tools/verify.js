#!/usr/bin/env node
// Single universal verification entrypoint for Faetouched (humans, AI agents, and GitHub Actions CI).
//
// Usage:
//   node tools/verify.js              run all fast repository checks
//   node tools/verify.js --changed    strictly verify git-changed docs & pack scripts
//   node tools/verify.js --ci         CI mode (clean clone, skips runtime-only links & local tsc if absent)
//   node tools/verify.js --strict     strict doc budget enforcement (no baseline exemptions)
//   node tools/verify.js --public     include public-repo readiness audit
//   node tools/verify.js --json       JSON report
//
// Exit code: 0 if every required check passes, 1 otherwise.
'use strict';

const fs = require('fs');
const path = require('path');
const { spawnSync } = require('child_process');

const ROOT = path.resolve(__dirname, '..');

function runNode(scriptRel, extraArgs = []) {
  const abs = path.join(ROOT, scriptRel);
  if (!fs.existsSync(abs)) {
    return { skipped: true, code: 0, ms: 0, out: `${scriptRel} not found (skipped)` };
  }
  const t0 = Date.now();
  const r = spawnSync(process.execPath, [abs, ...extraArgs], {
    cwd: ROOT,
    encoding: 'utf8',
    maxBuffer: 1 << 25,
  });
  const ms = Date.now() - t0;
  const out = ((r.stdout || '') + (r.stderr || '')).trim();
  return { skipped: false, code: r.status ?? 1, ms, out };
}

function main() {
  const args = process.argv.slice(2);
  const changed = args.includes('--changed');
  const ci = args.includes('--ci') || process.env.CI === 'true';
  const strict = args.includes('--strict');
  const pub = args.includes('--public');
  const json = args.includes('--json');

  const hasTsc = fs.existsSync(path.join(ROOT, 'visualizer', 'node_modules', 'typescript', 'bin', 'tsc'));

  const steps = [
    {
      name: 'docs',
      script: 'tools/check-docs.js',
      args: ['--strict', ...(changed ? ['--changed'] : []), ...(ci ? ['--ci'] : [])],
    },
    {
      name: 'knowledge-v2',
      script: 'tools/check-knowledge-v2.js',
      args: [],
    },
    {
      name: 'docs-index',
      script: 'tools/gen-docs-index.js',
      args: ['--check'],
    },
    {
      name: 'mods',
      script: 'tools/check-mods.js',
      args: [...(ci ? ['--ci'] : [])],
    },
    {
      name: 'repo-hygiene',
      script: 'tools/check-repo-hygiene.js',
      args: [...(pub ? ['--public-audit'] : [])],
    },
    {
      name: 'id-check',
      script: 'tools/id-check.js',
      args: [...(changed ? ['--changed'] : [])],
    },
    {
      name: 'kubejs-lint',
      script: 'tools/kubejs-lint.js',
      args: ['--quiet'],
    },
    {
      name: 'commands',
      script: 'tools/commands.js',
      args: ['--check'],
    },
    {
      name: 'suite-schemas',
      script: 'tools/suite-schemas.js',
      args: [],
    },
    {
      name: 'effluvia-export',
      script: 'tools/effluvia-export.js',
      args: ['--check'],
    },
    {
      name: 'suite-typings',
      script: 'tools/suite-typings.js',
      args: hasTsc ? [] : ['--no-tsc'],
    },
    {
      name: 'editor-tests',
      script: 'tools/test-editors.js',
      args: [],
    },
    {
      name: 'agents-rules',
      script: 'tools/agents-rules.js',
      args: ['--check'],
    },
  ];

  // A local run has no pull request text, so this only warns; docs-follow.yml decides on GitHub.
  if (changed) steps.push({ name: 'docs-follow', script: 'tools/check-docs-follow.js', args: [], warns: true });

  const results = [];
  let allOk = true;

  for (const s of steps) {
    const r = runNode(s.script, s.args);
    const ok = r.code === 0;
    if (!ok) allOk = false;
    results.push({ name: s.name, ok, skipped: r.skipped, ms: r.ms, output: r.out });
    if (!json) {
      const badge = r.skipped ? 'SKIP' : ok ? 'PASS' : 'FAIL';
      console.log(`[${badge}] ${s.name.padEnd(15)} (${r.ms} ms)`);
      if (s.warns && ok && r.out.includes('WARNING')) console.log(r.out.replace(/^/gm, '       '));
      if (!ok && r.out) {
        const lines = r.out.split(/\r?\n/);
        for (const l of lines.slice(0, 25)) console.error(`       ${l}`);
        if (lines.length > 25) console.error(`       ... (${lines.length - 25} more lines)`);
      }
    }
  }

  if (json) {
    console.log(JSON.stringify({ ok: allOk, results }, null, 2));
  } else {
    console.log(`\nverify: ${results.filter((r) => r.ok).length}/${results.length} checks passed${allOk ? ' — ALL OK' : ' — FAILED'}`);
  }
  process.exit(allOk ? 0 : 1);
}

if (require.main === module) main();
