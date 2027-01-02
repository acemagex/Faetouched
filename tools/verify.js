#!/usr/bin/env node
// Single universal verification entrypoint for Faetouched (humans, AI agents, and GitHub Actions CI).
//
// Usage:
//   node tools/verify.js              run all fast repository checks
//   node tools/verify.js --changed    strictly verify git-changed docs & pack scripts; the editor tests only when
//                                     something they look at changed
//   node tools/verify.js --ci         CI mode (clean clone, skips runtime-only links & local tsc if absent)
//   node tools/verify.js --strict     strict doc budget enforcement (no baseline exemptions)
//   node tools/verify.js --public     include public-repo readiness audit
//   node tools/verify.js --json       JSON report
//
// The checks only read, so some run at the same time; the report keeps their order.
//
// Exit code: 0 if every required check passes, 1 otherwise.
'use strict';

const fs = require('fs');
const os = require('os');
const path = require('path');
const { spawn } = require('child_process');

const ROOT = path.resolve(__dirname, '..');

// Checks at the same time. The PC may be short of memory while test servers run on it.
const AT_ONCE = 4;
const AT_ONCE_SHORT = 2;
const SHORT_GB = 3;
// The longest ones, which start first so that none of them is left to run alone at the end.
const LONG = ['editor-tests', 'repo-hygiene'];

// What is shown of a failed check, whose output can hold many warnings before its one error: first what it wrote to stderr,
// then the lines that name a failure, then the rest, and the warnings last. The last line counts what was left out.
const SHOWN = 25;
const WARNS = /^\s*(WARN\b|warnings?\b)|: warning: /i;
const FAILS = /\b(ERRORS?|FAIL(S|ED|URE)?)\b/;
function failedLines([out, err], shown = SHOWN) {
  const kinds = [[], [], [], []];
  const sort = (text, kind) => {
    for (const l of text.split(/\r?\n/)) if (l.trim()) kinds[WARNS.test(l) ? 3 : kind(l)].push(l);
  };
  sort(err, () => 0);
  sort(out, (l) => (FAILS.test(l) ? 1 : 2));
  const all = kinds.flat();
  const warnings = Math.min(kinds[3].length, Math.max(0, all.length - shown));
  const others = Math.max(0, all.length - shown) - warnings;
  const left = [others && `${others} more line(s)`, warnings && `${warnings} more warning(s)`].filter(Boolean);
  return [...all.slice(0, shown), ...(left.length ? [`... (${left.join(', ')})`] : [])];
}

async function runNode(scriptRel, extraArgs = []) {
  const abs = path.join(ROOT, scriptRel);
  if (!fs.existsSync(abs)) {
    return { skipped: true, code: 0, ms: 0, out: `${scriptRel} not found (skipped)` };
  }
  const t0 = Date.now();
  // Without its optional locks, a git of one check can't get in the way of another's.
  const child = spawn(process.execPath, [abs, ...extraArgs], { cwd: ROOT, env: { ...process.env, GIT_OPTIONAL_LOCKS: '0' }, stdio: ['ignore', 'pipe', 'pipe'] });
  const said = ['', ''];
  [child.stdout, child.stderr].forEach((s, i) => s.setEncoding('utf8').on('data', (d) => (said[i] += d)));
  const code = await new Promise((resolve) => {
    child.on('error', (e) => { said[1] += e.message; resolve(1); });
    child.on('close', (c) => resolve(c ?? 1)); // null: ended by a signal
  });
  return { skipped: false, code, ms: Date.now() - t0, out: said.join('').trim(), said };
}

async function main() {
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
      args: [], // always all of it: a name can also go from the lists, and it takes two seconds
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
      name: 'suite-typings',
      script: 'tools/suite-typings.js',
      args: hasTsc ? [] : ['--no-tsc'],
    },
    {
      name: 'editor-tests',
      script: 'tools/test-editors.js',
      args: [...(changed && !ci ? ['--changed'] : [])],
    },
    {
      name: 'agents-rules',
      script: 'tools/agents-rules.js',
      args: ['--check'],
    },
    {
      name: 'planted-faults',
      script: 'tools/check-faults.js',
      args: [],
    },
  ];

  // A local run has no pull request text, so this only warns; docs-follow.yml decides on GitHub.
  if (changed) steps.push({ name: 'docs-follow', script: 'tools/check-docs-follow.js', args: [], warns: true });

  const results = [];
  let allOk = true;

  const atOnce = os.freemem() / 2 ** 30 < SHORT_GB ? AT_ONCE_SHORT : AT_ONCE;
  const waiting = [...steps].sort((a, b) => LONG.includes(b.name) - LONG.includes(a.name));
  const ran = new Map(steps.map((s) => [s, Promise.withResolvers()]));
  for (let i = 0; i < atOnce; i++) {
    (async () => {
      for (let s; (s = waiting.shift());) ran.get(s).resolve(await runNode(s.script, s.args));
    })();
  }

  for (const s of steps) {
    const r = await ran.get(s).promise;
    const ok = r.code === 0;
    if (!ok) allOk = false;
    results.push({ name: s.name, ok, skipped: r.skipped, ms: r.ms, output: r.out });
    if (!json) {
      const badge = r.skipped || r.out.startsWith('NOT NEEDED') ? 'SKIP' : ok ? 'PASS' : 'FAIL';
      console.log(`[${badge}] ${s.name.padEnd(15)} (${r.ms} ms)`);
      if (s.warns && ok && r.out.includes('WARNING')) console.log(r.out.replace(/^/gm, '       '));
      if (ok && r.out.includes('NOT RUN,')) console.log(`       ${r.out}`);
      if (ok) for (const l of r.out.split(/\r?\n/).filter((x) => x.startsWith('NOTE:'))) console.log(`       ${l}`);
      if (!ok && r.out) {
        for (const l of failedLines(r.said)) console.error(`       ${l}`);
        console.error(`       all of it: node ${[s.script, ...s.args].join(' ')}`);
      }
    }
  }

  const notNeeded = results.filter((r) => r.output.startsWith('NOT NEEDED')).map((r) => r.name);
  if (json) {
    console.log(JSON.stringify({ ok: allOk, results }, null, 2));
  } else {
    console.log(`\nverify: ${results.filter((r) => r.ok).length}/${results.length} checks passed${notNeeded.length ? ` (${notNeeded.join(', ')} not needed)` : ''}${allOk ? ' — ALL OK' : ' — FAILED'}`);
  }
  process.exit(allOk ? 0 : 1);
}

module.exports = { failedLines };
if (require.main === module) main();
