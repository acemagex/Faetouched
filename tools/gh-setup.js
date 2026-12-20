#!/usr/bin/env node
// Idempotently provisions a GitHub repository as the Faetouched collaboration hub:
//   - Creates structured label taxonomy (type:*, status:*, area:*, agent-ready, author-only, etc.)
//   - Enables GitHub Discussions & Projects
//   - Creates a GitHub Project v2 board ("Faetouched Roadmap & Work Board") with custom fields
//   - Optionally configures branch protection on `main` (--protect)
//
// Usage:
//   node tools/gh-setup.js --repo owner/name --dry-run
//   node tools/gh-setup.js --repo owner/name --apply [--protect]
'use strict';

const { spawnSync } = require('child_process');

const LABELS = [
  // Types
  { name: 'type:task', color: '1d76db', desc: 'Scoped engineering or pack implementation task' },
  { name: 'type:bug', color: 'd73a4a', desc: 'Crash, broken mechanic, recipe error, or tooling fault' },
  { name: 'type:proposal', color: 'a2eeef', desc: 'Design RFC or architectural proposal' },
  { name: 'type:docs', color: '0075ca', desc: 'Knowledge base, guides, or API documentation' },
  { name: 'type:refactor', color: '5319e7', desc: 'Structural cleanup, doc split, or architecture refactor' },
  // Status / workflow
  { name: 'status:needs-design', color: 'fbca04', desc: 'Awaiting design decision before implementation starts' },
  { name: 'status:ready', color: '0e8a16', desc: 'Spec settled and ready to pick up' },
  { name: 'status:in-progress', color: '0052cc', desc: 'Actively claimed and being worked on' },
  { name: 'status:needs-playtest', color: 'e99695', desc: 'Implemented; awaiting in-game playtest verification' },
  { name: 'status:blocked', color: 'b60205', desc: 'Blocked on another issue or external dependency' },
  // Contributor & agent routing
  { name: 'agent-ready', color: '2cbe4e', desc: 'Maintainer-vetted task safe and clear for AI coding agents' },
  { name: 'author-only', color: 'd93f0b', desc: 'Requires project author decision, final art, or in-game feel check' },
  { name: 'good first issue', color: '7057ff', desc: 'Well-scoped starter task for new contributors' },
  { name: 'help wanted', color: '008672', desc: 'Community contributions especially welcome' },
  // Subsystem areas
  { name: 'area:suite', color: 'bfdadc', desc: 'Custom NeoForge systems suite (suite/)' },
  { name: 'area:fixes', color: 'c5def5', desc: 'Faetouched Fixes compat patches (fixes/)' },
  { name: 'area:kubejs', color: 'fef2c0', desc: 'KubeJS 7 scripts, recipes, datapacks, pack mechanics' },
  { name: 'area:worldgen', color: 'c2e0c6', desc: 'Biomes, structures, trees, ore veins, terrain' },
  { name: 'area:knowledge', color: 'd4c5f9', desc: 'Knowledge base, ADRs, guides, and docs portal' },
  { name: 'area:tooling', color: 'ededed', desc: 'Node verification tools, CI workflows, packwiz scripts' },
  { name: 'area:visualizer', color: 'f9d0c4', desc: 'Local React/Vite pack visualizer' },
  { name: 'area:art', color: 'f7c6c7', desc: 'Blockbench models, textures, Cascadeur animations, audio' },
];

function gh(args, allowFail = false) {
  const r = spawnSync('gh', args, { encoding: 'utf8' });
  if (r.status !== 0 && !allowFail) {
    throw new Error(`gh ${args.join(' ')} failed (${r.status}): ${(r.stderr || r.stdout || '').trim()}`);
  }
  return { code: r.status, out: (r.stdout || '').trim(), err: (r.stderr || '').trim() };
}

function opt(args, flag) {
  const i = args.indexOf(flag);
  return i >= 0 ? args[i + 1] : null;
}

function main() {
  const args = process.argv.slice(2);
  const repo = opt(args, '--repo');
  const apply = args.includes('--apply');
  const protect = args.includes('--protect');

  if (!repo || !repo.includes('/')) {
    console.error('Usage: node tools/gh-setup.js --repo <owner/name> [--dry-run | --apply] [--protect]');
    process.exit(2);
  }

  const [owner, name] = repo.split('/');
  console.log(`gh-setup: target ${repo} (${apply ? 'APPLY' : 'DRY-RUN'})`);

  // 1. Labels
  console.log(`\n[1/4] Labels (${LABELS.length}):`);
  for (const l of LABELS) {
    if (!apply) {
      console.log(`  would ensure label: ${l.name} (#${l.color}) — ${l.desc}`);
      continue;
    }
    const r = gh(['label', 'create', l.name, '--repo', repo, '--color', l.color, '--description', l.desc, '--force']);
    console.log(`  ok label: ${l.name}`);
  }

  // 2. Repo features (Issues, Projects, Discussions)
  console.log('\n[2/4] Repository features (Issues, Projects, Discussions):');
  if (!apply) {
    console.log(`  would run: gh repo edit ${repo} --enable-issues --enable-projects --enable-discussions`);
  } else {
    gh(['repo', 'edit', repo, '--enable-issues', '--enable-projects', '--enable-discussions']);
    console.log('  ok enabled issues, projects, and discussions');
  }

  // 3. GitHub Project v2 board
  console.log('\n[3/4] GitHub Project v2 ("Faetouched Roadmap & Work Board"):');
  if (!apply) {
    console.log(`  would create/verify Project v2 under @${owner} with Readiness, Area, and Priority fields`);
  } else {
    const existing = gh(['project', 'list', '--owner', owner, '--format', 'json'], true);
    let projNum = null;
    if (existing.code === 0 && existing.out) {
      try {
        const list = JSON.parse(existing.out).projects || [];
        const match = list.find((p) => p.title === 'Faetouched Roadmap & Work Board');
        if (match) projNum = match.number;
      } catch { /* ignore */ }
    }
    if (!projNum) {
      const created = gh(['project', 'create', '--owner', owner, '--title', 'Faetouched Roadmap & Work Board', '--format', 'json'], true);
      if (created.code !== 0) {
        console.log(`  warning: could not create Project v2 (run \`gh auth refresh -s project\` if missing project scope): ${created.err}`);
      } else {
        projNum = JSON.parse(created.out).number;
        console.log(`  ok created Project #${projNum}`);
      }
    } else {
      console.log(`  ok Project #${projNum} already exists`);
    }
    if (projNum) {
      gh(['project', 'link', String(projNum), '--owner', owner, '--repo', repo], true);
      gh([
        'project', 'edit', String(projNum), '--owner', owner,
        '--visibility', 'PUBLIC',
        '--description', 'Public roadmap, active work, and contributor-ready issues for the Faetouched Minecraft 1.21.1 NeoForge modpack & custom mod suite.',
      ], true);
      gh(['project', 'field-create', String(projNum), '--owner', owner, '--name', 'Readiness', '--data-type', 'SINGLE_SELECT', '--single-select-options', 'Needs Design,Ready,Agent-Ready,In Progress,Needs Playtest,Blocked'], true);
      gh(['project', 'field-create', String(projNum), '--owner', owner, '--name', 'Area', '--data-type', 'SINGLE_SELECT', '--single-select-options', 'Suite,Fixes,KubeJS,Worldgen,Knowledge,Tooling,Visualizer,Art'], true);
      gh(['project', 'field-create', String(projNum), '--owner', owner, '--name', 'Priority', '--data-type', 'SINGLE_SELECT', '--single-select-options', 'P0 Critical,P1 High,P2 Normal,P3 Nice-to-Have'], true);

      // Ensure the 5 standard views via GitHub Projects v2 REST API (2026-03-10).
      const fieldsRes = gh(['api', '-H', 'Accept: application/vnd.github+json', '-H', 'X-GitHub-Api-Version: 2026-03-10', `/users/${owner}/projectsV2/${projNum}/fields`], true);
      if (fieldsRes.code === 0 && fieldsRes.out) {
        try {
          const fieldByName = new Map(JSON.parse(fieldsRes.out).map((f) => [f.name, f.id]));
          const projView = gh(['project', 'view', String(projNum), '--owner', owner, '--format', 'json'], true);
          const projNodeId = projView.code === 0 ? JSON.parse(projView.out).id : null;
          let existingViews = new Set();
          if (projNodeId) {
            const vRes = gh(['api', 'graphql', '-f', `query={ node(id: "${projNodeId}") { ... on ProjectV2 { views(first: 20) { nodes { name } } } } }`], true);
            if (vRes.code === 0 && vRes.out) {
              existingViews = new Set((JSON.parse(vRes.out).data?.node?.views?.nodes || []).map((v) => v.name));
            }
          }
          const fid = (n) => fieldByName.get(n);
          const viewSpecs = [
            { name: 'Roadmap', layout: 'table', group_by: [fid('Area')], visible_fields: [fid('Title'), fid('Readiness'), fid('Priority'), fid('Status'), fid('Labels'), fid('Assignees'), fid('Linked pull requests')].filter(Boolean) },
            { name: 'In Progress', layout: 'board', filter: 'readiness:"In Progress"', vertical_group_by: [fid('Area')], visible_fields: [fid('Title'), fid('Readiness'), fid('Priority'), fid('Labels'), fid('Assignees'), fid('Linked pull requests')].filter(Boolean) },
            { name: 'Ready for Contributors', layout: 'table', filter: 'readiness:Ready,"Agent-Ready"', group_by: [fid('Area')], visible_fields: [fid('Title'), fid('Readiness'), fid('Priority'), fid('Status'), fid('Labels'), fid('Assignees')].filter(Boolean) },
            { name: 'Agent-Ready', layout: 'table', filter: 'readiness:"Agent-Ready"', visible_fields: [fid('Title'), fid('Area'), fid('Priority'), fid('Status'), fid('Labels'), fid('Assignees'), fid('Linked pull requests')].filter(Boolean) },
            { name: 'Needs Playtest', layout: 'table', filter: 'readiness:"Needs Playtest"', visible_fields: [fid('Title'), fid('Area'), fid('Priority'), fid('Status'), fid('Labels'), fid('Assignees'), fid('Linked pull requests')].filter(Boolean) },
          ];
          for (const spec of viewSpecs) {
            if (existingViews.has(spec.name)) continue;
            spawnSync('gh', ['api', '--method', 'POST', '-H', 'Accept: application/vnd.github+json', '-H', 'X-GitHub-Api-Version: 2026-03-10', `/users/${owner}/projectsV2/${projNum}/views`, '--input', '-'], {
              input: JSON.stringify(spec),
              encoding: 'utf8',
            });
          }
        } catch { /* ignore optional view sync errors */ }
      }
      console.log(`  ok linked public Project #${projNum} to ${repo} and ensured fields & views`);
    }
  }

  // 4. Branch protection on main
  console.log('\n[4/4] Branch protection on main:');
  if (!protect) {
    console.log('  skipped (pass --protect once the first CI run on main has completed)');
  } else if (!apply) {
    console.log(`  would protect ${repo}:main requiring PR + "Verify docs, IDs, lint, schemas & hygiene" + "Build & test suite + fixes (JDK 21)"`);
  } else {
    const payload = JSON.stringify({
      required_status_checks: {
        strict: true,
        contexts: [
          'Verify docs, IDs, lint, schemas & hygiene',
          'Build & test suite + fixes (JDK 21)',
        ],
      },
      enforce_admins: false,
      // Solo-maintainer parity: require PR + green CI without self-approval deadlock
      // when local agents open PRs under the maintainer's GitHub identity; external
      // fork PRs still require maintainer merge.
      required_pull_request_reviews: { required_approving_review_count: 0, dismiss_stale_reviews: false },
      restrictions: null,
      allow_force_pushes: false,
      allow_deletions: false,
    });
    const r = spawnSync('gh', ['api', '-X', 'PUT', `repos/${owner}/${name}/branches/main/protection`, '--input', '-'], {
      input: payload,
      encoding: 'utf8',
    });
    if (r.status === 0) console.log('  ok branch protection enabled on main');
    else console.log(`  warning: branch protection call returned ${r.status} (note: GitHub Free private repos don't support branch protection; works once public): ${(r.stderr || '').trim()}`);
  }
}

if (require.main === module) main();
