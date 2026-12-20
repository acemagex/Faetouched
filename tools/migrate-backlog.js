#!/usr/bin/env node
// Migrates open ([ ]) and claimed ([~]) items from knowledge/backlog.md (or
// knowledge/archive/backlog-legacy.md) into GitHub Issues, plus seeds the Wave 3
// monolith doc refactor issues as agent-ready tasks.
//
// Idempotent: skips any item whose [B-NNN] or [Wave3-...] tag already exists on the repo.
//
// Usage:
//   node tools/migrate-backlog.js --repo owner/name --dry-run
//   node tools/migrate-backlog.js --repo owner/name --apply [--project <num>]
'use strict';

const fs = require('fs');
const path = require('path');
const { spawnSync } = require('child_process');

const ROOT = path.resolve(__dirname, '..');

const WAVE3_MONOLITHS = [
  { key: 'Wave3-gases', title: '[Refactor] Split knowledge/systems/gases.md (278 KB) into modular present-tense docs', file: 'knowledge/systems/gases.md', area: 'area:kubejs' },
  { key: 'Wave3-cantrip', title: '[Refactor] Consolidate knowledge/apis/suite-cantrip.md (264 KB) into suite/cantrip/docs/', file: 'knowledge/apis/suite-cantrip.md', area: 'area:suite' },
  { key: 'Wave3-stint', title: '[Refactor] Consolidate knowledge/apis/suite-stint.md (224 KB) into suite/stint/docs/', file: 'knowledge/apis/suite-stint.md', area: 'area:suite' },
  { key: 'Wave3-garden', title: '[Refactor] Consolidate knowledge/apis/suite-garden.md (106 KB) into suite/trellis/docs/', file: 'knowledge/apis/suite-garden.md', area: 'area:suite' },
  { key: 'Wave3-qualia', title: '[Refactor] Consolidate knowledge/apis/suite-qualia.md (83 KB) into suite/qualia/docs/', file: 'knowledge/apis/suite-qualia.md', area: 'area:suite' },
  { key: 'Wave3-heddle', title: '[Refactor] Consolidate knowledge/apis/suite-heddle.md (79 KB) into suite/heddle/docs/', file: 'knowledge/apis/suite-heddle.md', area: 'area:suite' },
];

function inferLabels(id, state, text) {
  const labels = ['type:task'];
  const lower = text.toLowerCase();
  if (state === '~') labels.push('status:in-progress');
  else if (/author|decide|choose|review|unverified|vision/.test(lower)) labels.push('status:needs-design');
  else labels.push('status:ready');

  if (/\b(heddle|qualia|knack|stint|cantrip|lode|trellis|tendon|instinct|systems suite|suite\/)\b/.test(lower)) labels.push('area:suite');
  else if (/\bfixes\b|faetouched fixes/.test(lower)) labels.push('area:fixes');
  else if (/\b(biome|structure|worldgen|ore|tree|cave|dimension)\b/.test(lower)) labels.push('area:worldgen');
  else if (/\bvisualizer\b/.test(lower)) labels.push('area:visualizer');
  else if (/\b(knowledge|concept|audit|backlog|claude-mods|model-router|model routing|board|route stats)\b/.test(lower)) labels.push('area:tooling');
  else if (/\b(texture|blockbench|cascadeur|animation|npc|3d model|modelling)\b/.test(lower)) labels.push('area:art');
  else labels.push('area:kubejs');

  return [...new Set(labels)];
}

function parseBacklog(filePath) {
  const raw = fs.readFileSync(filePath, 'utf8').replace(/\r\n/g, '\n');
  const items = [];
  for (const line of raw.split('\n')) {
    const m = /^- \[([ ~])\] (B-\d+)\s+(.+)$/.exec(line);
    if (!m) continue;
    const state = m[1];
    const id = m[2];
    const rest = m[3].trim();
    // Derive a clean short title (first sentence/clause up to 90 chars).
    const firstClause = rest.split(/[:.(]/)[0].trim();
    const shortTitle = (firstClause.length >= 12 ? firstClause : rest).slice(0, 88).trim();
    const links = [...rest.matchAll(/\[([^\]]+)\]\(([^)]+)\)/g)].map((x) => `- [${x[1]}](${x[2]})`);
    const labels = inferLabels(id, state, rest);
    const body = [
      `> Migrated from legacy backlog item **${id}** (${state === '~' ? 'previously claimed in local workflow' : 'open'}).`,
      '',
      '## Original Specification & Context',
      '',
      rest,
      ...(links.length ? ['', '## Referenced Knowledge Docs', '', ...links] : []),
      '',
      '## Verification Checklist',
      '- [ ] Implementation matches settled design/contract',
      '- [ ] `node tools/verify.js` passes',
      '- [ ] Relevant live docs updated in place (present tense)',
    ].join('\n');
    items.push({ key: id, title: `[${id}] ${shortTitle}`, labels, body });
  }
  return items;
}

function wave3Issues() {
  return WAVE3_MONOLITHS.map((m) => ({
    key: m.key,
    title: m.title,
    labels: ['type:refactor', 'area:knowledge', m.area, 'status:ready', 'agent-ready'],
    body: [
      `> Tracking tag: \`[${m.key}]\``,
      '',
      `## Goal`,
      `Refactor \`${m.file}\` into crisp, present-tense modular pages following \`knowledge/AGENTS.md\` (each page ≤ 12 KB target / 20 KB cap, \`summary\` ≤ 160 chars, no build diaries).`,
      '',
      '## Preservation Rules (Lossless)',
      `1. Copy the verbatim original into \`knowledge/archive/\` before editing so zero historical context is lost.`,
      '2. Audit every `[author]` decision/invariant in the original and verify it appears in the refactored present-tense spec.',
      `3. Remove \`${m.file}\` from \`tools/check-docs-baseline.json\`.`,
      '4. Run `node tools/gen-docs-index.js --write` and `node tools/verify.js --strict` (on changed files).',
    ].join('\n'),
  }));
}

function opt(args, flag) {
  const i = args.indexOf(flag);
  return i >= 0 ? args[i + 1] : null;
}

function main() {
  const args = process.argv.slice(2);
  const repo = opt(args, '--repo');
  const apply = args.includes('--apply');
  const legacyPath = path.join(ROOT, 'knowledge', 'archive', 'backlog-legacy.md');
  const livePath = path.join(ROOT, 'knowledge', 'backlog.md');
  const srcPath = fs.existsSync(legacyPath) ? legacyPath : livePath;

  const backlogItems = parseBacklog(srcPath);
  const all = [...backlogItems, ...wave3Issues()];

  if (!repo) {
    console.log(`Parsed ${backlogItems.length} open/claimed backlog items + ${WAVE3_MONOLITHS.length} Wave 3 refactor issues = ${all.length} total.`);
    console.log('Pass --repo <owner/name> --dry-run (or --apply) to migrate to GitHub Issues.');
    return;
  }

  let existingTitles = [];
  if (apply) {
    const r = spawnSync('gh', ['issue', 'list', '--repo', repo, '--state', 'all', '--limit', '500', '--json', 'title'], { encoding: 'utf8' });
    if (r.status === 0 && r.stdout.trim()) {
      existingTitles = JSON.parse(r.stdout).map((x) => x.title);
    }
  }

  let created = 0;
  let skipped = 0;
  for (const item of all) {
    const dup = existingTitles.some((t) => t.includes(`[${item.key}]`));
    if (dup) {
      skipped++;
      continue;
    }
    if (!apply) {
      console.log(`  [dry-run] ${item.title}  labels=[${item.labels.join(', ')}]`);
      continue;
    }
    const r = spawnSync('gh', ['issue', 'create', '--repo', repo, '--title', item.title, '--body', item.body, '--label', item.labels.join(',')], { encoding: 'utf8' });
    if (r.status !== 0) {
      console.error(`  FAIL ${item.key}: ${(r.stderr || r.stdout).trim()}`);
    } else {
      created++;
      console.log(`  created ${item.key}: ${r.stdout.trim()}`);
    }
  }
  console.log(`\nmigrate-backlog: ${apply ? `created ${created}, skipped ${skipped} existing` : `${all.length} issue(s) ready to create`} (source: ${path.relative(ROOT, srcPath)})`);
}

if (require.main === module) main();
