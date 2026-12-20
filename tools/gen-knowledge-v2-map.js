#!/usr/bin/env node
// gen-knowledge-v2-map: Builds machine-readable map.json (with computed used_by backlinks),
// single-read llms-pilot.txt routing index, and evaluates code-to-doc covers: drift on changed paths.
//
//   node tools/gen-knowledge-v2-map.js --write
//   node tools/gen-knowledge-v2-map.js --drift <repo-rel-path> [...]
'use strict';
const fs = require('node:fs');
const path = require('node:path');
const {
  parseFrontmatter,
  globToRegex,
  collectScopeFiles,
  DEFAULT_PILOT_TARGETS,
} = require('./check-knowledge-v2.js');

function buildMap(root, targets = DEFAULT_PILOT_TARGETS) {
  const { files } = collectScopeFiles(root, targets);
  const nodes = {};

  for (const rel of files) {
    const raw = fs.readFileSync(path.join(root, rel), 'utf8');
    const { fm } = parseFrontmatter(raw);
    const bytes = Buffer.byteLength(raw, 'utf8');
    const dirParts = rel.startsWith('knowledge/')
      ? path.posix.dirname(rel).split('/').slice(1)
      : path.posix.dirname(rel).split('/');
    nodes[rel] = {
      id: rel,
      title: (fm && fm.title) || path.posix.basename(rel, '.md'),
      summary: (fm && fm.summary) || '',
      kind: (fm && fm.kind) || 'unknown',
      status: (fm && fm.status) || 'unknown',
      updated: (fm && fm.updated) || '',
      bytes,
      kb: +(bytes / 1024).toFixed(1),
      depth: dirParts.length,
      covers: Array.isArray(fm && fm.covers) ? fm.covers : [],
      depends_on: Array.isArray(fm && fm.depends_on) ? fm.depends_on : [],
      relates_to: Array.isArray(fm && fm.relates_to) ? fm.relates_to : [],
      used_by: [],
      related_by: [],
    };
  }

  // Compute reverse backlinks: hard used_by (depends_on only) vs soft related_by (relates_to)
  for (const node of Object.values(nodes)) {
    for (const ref of node.depends_on) {
      if (nodes[ref] && !nodes[ref].used_by.includes(node.id)) {
        nodes[ref].used_by.push(node.id);
      }
    }
    for (const ref of node.relates_to) {
      if (nodes[ref] && !nodes[ref].related_by.includes(node.id)) {
        nodes[ref].related_by.push(node.id);
      }
    }
  }
  for (const node of Object.values(nodes)) {
    node.used_by.sort();
    node.related_by.sort();
  }

  return {
    schema: 'faetouched-knowledge-v2-map',
    generated_at: new Date().toISOString().slice(0, 10),
    doc_count: Object.keys(nodes).length,
    total_kb: +(Object.values(nodes).reduce((s, n) => s + n.bytes, 0) / 1024).toFixed(1),
    nodes,
  };
}

function renderLlmsPilot(map) {
  const lines = [
    '# Faetouched Knowledge v2 Fractal Map',
    `> ${map.doc_count} canonical v2 docs (${map.total_kb} KB total). Compact fractal entry: read a domain router (index.md) before opening leaves.`,
    '',
  ];
  const groups = {};
  for (const n of Object.values(map.nodes)) {
    // Keep the entry map compact & fractal: list all World domain docs + every folder router across Vision, Gameplay, Technical, Generated, Decisions, Lessons, Fixes, and Suite mods.
    const isWorld = n.id.startsWith('knowledge/world/');
    const isRouter = n.kind === 'router';
    const isSuiteBridge = n.id.startsWith('knowledge/technical/suite-bridges/suite-');
    if (!isWorld && !isRouter && !isSuiteBridge) continue;

    let g;
    if (n.id.startsWith('suite/')) g = 'Custom Suite Mod Routers (read index.md for leaves)';
    else if (n.id.startsWith('fixes/')) g = 'Faetouched Fixes Router';
    else if (isSuiteBridge) g = 'Faetouched Pack Integration Bridges (Suite APIs)';
    else if (n.id.startsWith('knowledge/technical/')) g = 'Technical Reference Routers (read index.md for leaves)';
    else if (n.id.startsWith('knowledge/generated/')) g = 'Generated Reference Router';
    else if (n.id.startsWith('knowledge/guides/')) g = 'Contributor & Workflow Guide Routers (read index.md for leaves)';
    else if (n.id.startsWith('knowledge/maintainer/')) g = 'Maintainer Operations Router';
    else if (n.id.startsWith('knowledge/vision/')) g = 'Vision Router';
    else if (n.id.startsWith('knowledge/gameplay/')) g = 'Gameplay & Systems Routers (read index.md for leaves)';
    else if (n.id.startsWith('knowledge/decisions/')) g = 'Decisions Router';
    else if (n.id.startsWith('knowledge/lessons/')) g = 'Lessons Routers';
    else g = 'World: ' + (n.id.split('/')[2] === 'index.md' ? '(Domain Root)' : n.id.split('/')[2]);
    (groups[g] = groups[g] || []).push(n);
  }
  for (const [g, list] of Object.entries(groups).sort()) {
    lines.push(`## ${g}`);
    list.sort((a, b) => (a.id.endsWith('/index.md') ? -1 : b.id.endsWith('/index.md') ? 1 : a.id.localeCompare(b.id)));
    for (const n of list) {
      const cov = n.covers.length ? ` [covers: ${n.covers.slice(0, 2).join(', ')}${n.covers.length > 2 ? ', ...' : ''}]` : '';
      const back = n.used_by.length ? ` [used_by: ${n.used_by.length}]` : '';
      lines.push(`- \`${n.id}\` (${n.kind}, ${n.kb} KB): ${n.summary}${cov}${back}`);
    }
    lines.push('');
  }
  return lines.join('\n');
}

function detectDrift(map, changedPaths) {
  const direct = new Map(); // docId -> Set(changedFiles)
  for (const changed of changedPaths) {
    const norm = changed.replace(/\\/g, '/').replace(/^\.\//, '');
    for (const node of Object.values(map.nodes)) {
      for (const glob of node.covers) {
        if (globToRegex(glob).test(norm)) {
          if (!direct.has(node.id)) direct.set(node.id, new Set());
          direct.get(node.id).add(norm);
        }
      }
    }
  }
  const transitive = new Set();
  for (const docId of direct.keys()) {
    const node = map.nodes[docId];
    if (!node) continue;
    for (const dep of node.used_by) {
      if (!direct.has(dep)) transitive.add(dep);
    }
  }
  return {
    direct: [...direct.entries()].map(([doc, files]) => ({ doc, files: [...files].sort() })).sort((a, b) => a.doc.localeCompare(b.doc)),
    transitive: [...transitive].sort(),
  };
}

if (require.main === module) {
  const root = path.resolve(__dirname, '..');
  const args = process.argv.slice(2);
  const map = buildMap(root);

  if (args[0] === '--write') {
    const mapOut = path.join(root, 'knowledge/world/map.json');
    const llmsOut = path.join(root, 'knowledge/world/llms-pilot.txt');
    fs.writeFileSync(mapOut, JSON.stringify(map, null, 2) + '\n', 'utf8');
    const llms = renderLlmsPilot(map);
    fs.writeFileSync(llmsOut, llms, 'utf8');
    console.log(`gen-knowledge-v2-map: wrote map.json (${map.doc_count} docs) and llms-pilot.txt (${(Buffer.byteLength(llms, 'utf8') / 1024).toFixed(1)} KB)`);
  } else if (args[0] === '--drift') {
    const res = detectDrift(map, args.slice(1));
    console.log(JSON.stringify(res, null, 2));
  } else {
    console.log(`Usage: node tools/gen-knowledge-v2-map.js --write | --drift <path...>`);
    process.exit(2);
  }
}

module.exports = { buildMap, renderLlmsPilot, detectDrift };
