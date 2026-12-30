#!/usr/bin/env node
// Deterministically generates discovery indexes, llms.txt, the full mod catalog,
// and the machine-readable decision/history timeline (knowledge/timeline.json).
//
// Usage:
//   node tools/gen-docs-index.js --write    write all generated files
//   node tools/gen-docs-index.js --check    exit 1 if any generated file is missing or stale
//   node tools/gen-docs-index.js --json     print summary as JSON
//
// Generated outputs (all marked with a generator header):
//   - llms.txt                              tiered agent discovery index at repo root
//   - knowledge/generated/mod-catalog.md    full mod table from reference/modlist.csv + curated mod notes
//   - knowledge/timeline.json               structured history of decisions, proposals, and milestones
//                                           (for future timeline visualizations & changelog tooling)
'use strict';

const fs = require('fs');
const path = require('path');
const { readOff, offKey } = require('./check-mods.js');
const { parseFrontmatter } = require('./check-docs');

const stripBom = (s) => (s.charCodeAt(0) === 0xfeff ? s.slice(1) : s);

function readUtf8(p) {
  return stripBom(fs.readFileSync(p, 'utf8')).replace(/\r\n/g, '\n');
}

function walkMd(dir, out = []) {
  if (!fs.existsSync(dir)) return out;
  for (const e of fs.readdirSync(dir, { withFileTypes: true })) {
    const p = path.join(dir, e.name);
    if (e.isDirectory()) walkMd(p, out);
    else if (e.isFile() && e.name.endsWith('.md')) out.push(p);
  }
  return out;
}

function shortSummary(text, max = 160) {
  const clean = String(text || '').replace(/\s+/g, ' ').trim();
  if (!clean) return '';
  if (clean.length <= max) return clean;
  // Cut cleanly at sentence or word boundary.
  const firstSent = /^(.{30,155}?[.!?])(?:\s|$)/.exec(clean);
  if (firstSent) return firstSent[1];
  return clean.slice(0, max - 3).replace(/\s+\S*$/, '') + '...';
}

function parseCsvLine(line) {
  const out = [];
  let cur = '';
  let inQ = false;
  for (let i = 0; i < line.length; i++) {
    const c = line[i];
    if (inQ) {
      if (c === '"' && line[i + 1] === '"') {
        cur += '"';
        i++;
      } else if (c === '"') {
        inQ = false;
      } else {
        cur += c;
      }
    } else if (c === '"') {
      inQ = true;
    } else if (c === ',') {
      out.push(cur);
      cur = '';
    } else {
      cur += c;
    }
  }
  out.push(cur);
  return out;
}

function loadModlist(root) {
  const csvPath = path.join(root, 'reference', 'modlist.csv');
  if (!fs.existsSync(csvPath)) return [];
  const lines = readUtf8(csvPath).split('\n').filter((l) => l.trim());
  if (lines.length < 2) return [];
  const headers = parseCsvLine(lines[0]);
  return lines.slice(1).map((line) => {
    const cols = parseCsvLine(line);
    const row = {};
    for (let i = 0; i < headers.length; i++) row[headers[i]] = cols[i] ?? '';
    return row;
  });
}

function extractDate(fields, relPath) {
  if (fields.date && /^\d{4}-\d{2}-\d{2}/.test(fields.date)) return fields.date.slice(0, 10);
  if (fields.updated && /^\d{4}-\d{2}-\d{2}/.test(fields.updated)) return fields.updated.slice(0, 10);
  if (typeof fields.generated === 'string') {
    const m = /(\d{4}-\d{2}-\d{2})/.exec(fields.generated);
    if (m) return m[1];
  }
  const fn = /(\d{4}-\d{2}-\d{2})/.exec(path.basename(relPath));
  return fn ? fn[1] : null;
}

function buildModCatalog(root) {
  const rows = loadModlist(root);
  const off = readOff(root);
  const curatedModsDir = path.join(root, 'knowledge', 'technical', 'mods');
  const curated = new Map(); // modId -> relative link from knowledge/generated/
  let maxUpdated = '2026-12-20';
  if (fs.existsSync(curatedModsDir)) {
    for (const abs of walkMd(curatedModsDir)) {
      if (path.basename(abs) === 'index.md') continue;
      const id = path.basename(abs, '.md');
      const relFromGenerated = path.posix.relative('knowledge/generated', path.relative(root, abs).replace(/\\/g, '/'));
      curated.set(id, relFromGenerated);
      const { fields } = parseFrontmatter(fs.readFileSync(abs, 'utf8'));
      if (fields.updated && /^\d{4}-\d{2}-\d{2}$/.test(fields.updated) && fields.updated > maxUpdated) {
        maxUpdated = fields.updated;
      }
    }
  }

  const enabled = rows.filter((r) => String(r.enabled).toLowerCase() === 'true').sort((a, b) => (a.name || a.mod_ids).localeCompare(b.name || b.mod_ids));
  const disabled = rows.filter((r) => String(r.enabled).toLowerCase() !== 'true').sort((a, b) => (a.name || a.mod_ids).localeCompare(b.name || b.mod_ids));

  const formatRow = (r) => {
    const ids = (r.mod_ids || '').split(/\s+/).filter(Boolean);
    const primary = ids[0] || '';
    const display = r.name || primary;
    let link = display;
    if (primary && fs.existsSync(path.join(root, 'suite', primary, 'docs', 'index.md'))) {
      link = `[${display}](../../suite/${primary}/docs/index.md)`;
    } else if (primary === 'faetouched_fixes' && fs.existsSync(path.join(root, 'fixes', 'docs', 'index.md'))) {
      link = `[${display}](../../fixes/docs/index.md)`;
    } else if (primary && curated.has(primary)) {
      link = `[${display}](${curated.get(primary)})`;
    }
    const ver = (r.version || '').replace(/\|/g, '\\|');
    const idCol = ids.map((i) => `\`${i}\``).join(', ');
    const src = r.source || '';
    return `| ${link.replace(/\|/g, '\\|')} | ${idCol} | ${ver} | ${src} |`;
  };
  const why = (r) => {
    const e = off[offKey(r)];
    return e ? `${e.reason.replace(/\|/g, '\\|')} (since ${e.since})` : '';
  };

  const out = [
    '---',
    'title: Mod Catalog',
    'summary: Auto-generated index of every mod in Faetouched from reference/modlist.csv, linking to curated mod notes and custom suite/fixes docs.',
    'kind: generated',
    'status: active',
    `updated: ${maxUpdated}`,
    '---',
    '',
    '<!-- Generated by `node tools/gen-docs-index.js --write` from reference/modlist.csv. Do not edit by hand. -->',
    '',
    '# Mod Catalog',
    '',
    `Enabled mods: **${enabled.length}** | Disabled mods: **${disabled.length}** | Curated third-party notes: **${curated.size}**`,
    '',
    'Custom suite mods link to `suite/<mod>/docs/index.md`, Faetouched Fixes links to `fixes/docs/index.md`, and curated third-party mods link to `knowledge/technical/mods/`.',
    '',
    '## Enabled mods',
    '',
    '| Mod | ID(s) | Version | Source |',
    '|---|---|---|---|',
    ...enabled.map(formatRow),
    '',
    '## Disabled mods',
    '',
    'The reasons stand in `reference/mods-off.json`; `tools/check-mods.js` asks for one.',
    '',
    '| Mod | ID(s) | Version | Source | Why it is off |',
    '|---|---|---|---|---|',
    ...disabled.map((r) => `${formatRow(r)} ${why(r)} |`),
    '',
  ];
  return out.join('\n');
}

function collectDocs(root, subdir) {
  const dir = path.join(root, subdir);
  if (!fs.existsSync(dir)) return [];
  return walkMd(dir)
    .filter((f) => path.basename(f) !== 'index.md')
    .sort()
    .map((abs) => {
      const rel = path.relative(root, abs).replace(/\\/g, '/');
      const { fields } = parseFrontmatter(fs.readFileSync(abs, 'utf8'));
      return {
        rel,
        title: fields.title || path.basename(rel, '.md'),
        summary: shortSummary(fields.summary || fields.description || '', 155),
        type: fields.type || fields.kind || '',
        status: fields.status || 'draft',
        verdict: fields.verdict || null,
        supersedes: fields.supersedes || null,
        superseded_by: fields.superseded_by || null,
        date: extractDate(fields, rel),
      };
    });
}

function buildLlmsTxt(root) {
  const sections = [
    { heading: 'Start Here', items: [
      { rel: 'AGENTS.md', title: 'AGENTS.md', summary: 'Universal rules, build/verify commands, ID policy, and PR workflow for all AI coding agents.' },
      { rel: 'CONTRIBUTING.md', title: 'CONTRIBUTING.md', summary: 'Contributor setup for Java suite mods, KubeJS/pack work, art, and AI-assisted PR guidelines.' },
      { rel: 'COMMANDS.md', title: 'COMMANDS.md', summary: 'Complete reference of custom in-game commands registered by Faetouched and its suite mods.' },
      { rel: 'knowledge/now.md', title: 'Current Focus (now.md)', summary: 'Short executive snapshot of active milestones and pointer to GitHub Issues/Projects.' },
    ].filter((i) => fs.existsSync(path.join(root, i.rel))) },
    { heading: 'Vision & Pillars (v2)', items: collectDocs(root, 'knowledge/vision') },
    { heading: 'Gameplay & Systems (v2)', items: collectDocs(root, 'knowledge/gameplay') },
    { heading: 'World Domain (v2)', items: collectDocs(root, 'knowledge/world') },
    { heading: 'Architectural Decisions (ADRs)', items: collectDocs(root, 'knowledge/decisions') },
    { heading: 'Lessons (Categorized)', items: collectDocs(root, 'knowledge/lessons').filter((d) => !d.rel.startsWith('knowledge/lessons/archive/')) },
    { heading: 'Technical Reference (v2)', items: [
      ...collectDocs(root, 'knowledge/technical/scripting'),
      ...collectDocs(root, 'knowledge/technical/mbd2'),
      ...collectDocs(root, 'knowledge/technical/suite-bridges'),
      ...['knowledge/technical/hitches.md', 'knowledge/technical/photon-effects.md', 'knowledge/technical/mods/index.md', 'knowledge/technical/mods/core-and-tooling/index.md', 'knowledge/technical/mods/worldgen/index.md', 'knowledge/technical/mods/mobs-and-combat/index.md', 'knowledge/technical/mods/content-and-qol/index.md', 'knowledge/technical/mods/performance/index.md']
        .filter((rel) => fs.existsSync(path.join(root, rel)))
        .map((rel) => {
          const { fields } = parseFrontmatter(fs.readFileSync(path.join(root, rel), 'utf8'));
          return { rel, title: fields.title || rel, summary: shortSummary(fields.summary || '', 155) };
        }),
    ] },
    { heading: 'Custom Mod Suite Docs', items: [] },
    { heading: 'Contributor & Workflow Guides (v2)', items: collectDocs(root, 'knowledge/guides') },
    { heading: 'Reference & Machine-Readable Data', items: [
      { rel: 'knowledge/generated/mod-catalog.md', title: 'Mod Catalog', summary: 'Complete list of installed and disabled mods with versions and links to curated mod docs.' },
      { rel: 'knowledge/generated/testpack-drop-lists.md', title: 'Test Pack Drop Lists', summary: 'Auto-generated lists of enabled mods disabled for the test and light pack tiers.' },
      { rel: 'knowledge/timeline.json', title: 'Decision & Change Timeline (JSON)', summary: 'Machine-readable chronological ledger of architectural decisions, proposals, and milestones.' },
      { rel: 'reference/modlist.csv', title: 'Mod Manifest CSV', summary: 'Authoritative CSV of every mod ID, version, and enabled state.' },
      { rel: 'reference/testpack-tiers.json', title: 'Test-Pack Tier Assignments (JSON)', summary: 'Authoritative light/test/full tier assignments for all enabled mods.' },
      { rel: 'reference/dumps/extra-ids.txt', title: 'Confirmed Extra Registry IDs', summary: 'Hand-confirmed IDs supplementing the game registry dumps.' },
    ].filter((i) => fs.existsSync(path.join(root, i.rel)) || i.rel.startsWith('knowledge/generated/') || i.rel === 'knowledge/timeline.json') },
  ];

  // Add top-level docs routers for each custom mod in suite/ and fixes/.
  const suiteDir = path.join(root, 'suite');
  if (fs.existsSync(suiteDir)) {
    const suiteItems = [];
    if (fs.existsSync(path.join(suiteDir, 'README.md'))) {
      suiteItems.push({ rel: 'suite/README.md', title: 'Systems Suite Overview', summary: 'Architecture, build commands, and enforced bytecode rules for all custom NeoForge mods.' });
    }
    for (const e of fs.readdirSync(suiteDir, { withFileTypes: true }).sort((a, b) => a.name.localeCompare(b.name))) {
      if (!e.isDirectory() || e.name === 'archive' || e.name.startsWith('.')) continue;
      const docsIdx = path.join(suiteDir, e.name, 'docs', 'index.md');
      const readme = path.join(suiteDir, e.name, 'README.md');
      if (fs.existsSync(docsIdx)) {
        const { fields } = parseFrontmatter(fs.readFileSync(docsIdx, 'utf8'));
        suiteItems.push({
          rel: `suite/${e.name}/docs/index.md`,
          title: fields.title || `Suite Mod: ${e.name}`,
          summary: shortSummary(fields.summary || `Canonical docs for the ${e.name} NeoForge mod.`, 155),
        });
      } else if (fs.existsSync(readme)) {
        suiteItems.push({
          rel: `suite/${e.name}/README.md`,
          title: `Suite Mod: ${e.name}`,
          summary: `Overview, API, schemas, and docs for the ${e.name} NeoForge mod.`,
        });
      }
    }
    const fixesIdx = path.join(root, 'fixes', 'docs', 'index.md');
    if (fs.existsSync(fixesIdx)) {
      const { fields } = parseFrontmatter(fs.readFileSync(fixesIdx, 'utf8'));
      suiteItems.push({
        rel: 'fixes/docs/index.md',
        title: fields.title || 'Faetouched Fixes',
        summary: shortSummary(fields.summary || 'Runtime compatibility and performance patches for Faetouched.', 155),
      });
    }
    sections.find((s) => s.heading === 'Custom Mod Suite Docs').items = suiteItems;
  }

  const out = [
    '# Faetouched',
    '',
    '> Minecraft 1.21.1 NeoForge modpack and custom systems-mod suite (Heddle, Qualia, Knack, Stint, Cantrip, Lode, Trellis, Tendon).',
    '> Run `node tools/verify.js` before opening a pull request. Never invent unconfirmed registry IDs.',
    '',
    '<!-- Generated by `node tools/gen-docs-index.js --write`. Do not edit by hand. -->',
    '',
  ];

  for (const sec of sections) {
    if (!sec.items.length) continue;
    out.push(`## ${sec.heading}`);
    out.push('');
    // An empty line after each entry: git merges no two changes that touch, and most branches change a line here.
    for (const item of sec.items) {
      out.push(`- [${item.title}](${item.rel})${item.summary ? `: ${item.summary}` : ''}`, '');
    }
  }
  return out.join('\n');
}

function buildTimeline(root) {
  const entries = [];
  const addGroup = (subdir, category) => {
    for (const d of collectDocs(root, subdir)) {
      entries.push({
        id: path.basename(d.rel, '.md'),
        category,
        date: d.date,
        title: d.title,
        status: d.status,
        verdict: d.verdict,
        supersedes: d.supersedes,
        superseded_by: d.superseded_by,
        path: d.rel,
        summary: d.summary,
      });
    }
  };

  addGroup('knowledge/decisions', 'decision');
  addGroup('knowledge/vision', 'vision');
  addGroup('knowledge/gameplay', 'gameplay');
  addGroup('knowledge/world', 'world');
  addGroup('knowledge/archive/proposals', 'proposal-archived');
  addGroup('knowledge/archive/decisions', 'decision-archived');

  // Sort chronologically (newest first, nulls last, deterministic tiebreak by path).
  entries.sort((a, b) => {
    if (a.date && b.date && a.date !== b.date) return b.date.localeCompare(a.date);
    if (a.date && !b.date) return -1;
    if (!a.date && b.date) return 1;
    return a.path.localeCompare(b.path);
  });

  return JSON.stringify({
    schemaVersion: 1,
    generator: 'tools/gen-docs-index.js',
    entries, // no count of them: two branches that each add one would merge to a wrong one
  }, null, 2) + '\n';
}

function generateAll(root) {
  return new Map([
    ['knowledge/generated/mod-catalog.md', buildModCatalog(root)],
    ['llms.txt', buildLlmsTxt(root)],
    ['knowledge/timeline.json', buildTimeline(root)],
  ]);
}

function run(root, mode) {
  const outputs = generateAll(root);
  const stale = [];
  const written = [];

  for (const [rel, content] of outputs) {
    const abs = path.join(root, rel);
    const existing = fs.existsSync(abs) ? readUtf8(abs) : null;
    if (existing !== content) {
      if (mode === 'write') {
        fs.mkdirSync(path.dirname(abs), { recursive: true });
        fs.writeFileSync(abs, content, 'utf8');
        written.push(rel);
      } else {
        stale.push(rel);
      }
    }
  }
  return { ok: stale.length === 0, stale, written, total: outputs.size };
}

function main() {
  const args = process.argv.slice(2);
  const root = path.resolve(__dirname, '..');
  const write = args.includes('--write');
  const json = args.includes('--json');
  const res = run(root, write ? 'write' : 'check');
  if (json) {
    console.log(JSON.stringify(res, null, 2));
  } else if (write) {
    console.log(`gen-docs-index: wrote ${res.written.length} of ${res.total} generated file(s)${res.written.length ? ' (' + res.written.join(', ') + ')' : ' (all up to date)'}`);
  } else if (res.ok) {
    console.log(`gen-docs-index: all ${res.total} generated files are current — OK`);
  } else {
    for (const s of res.stale) console.error(`ERROR: stale generated file -> ${s} (run \`node tools/gen-docs-index.js --write\`)`);
  }
  process.exit(res.ok ? 0 : 1);
}

module.exports = { generateAll, buildModCatalog, run, shortSummary };
if (require.main === module) main();
