#!/usr/bin/env node
// Checks the archived stage-0 palette (palette.json) for the 2026-11-21 professions design.
//   node prototypes/professions/palette.js   check only (--write retired 2026-12-20; see knowledge/archive/professions/)
'use strict';
const fs = require('fs');
const path = require('path');

const here = __dirname;
const root = path.resolve(here, '..', '..');
const pal = JSON.parse(fs.readFileSync(path.join(here, 'palette.json'), 'utf8'));
const out = path.join(root, 'knowledge', 'systems', 'profession-palette.md');
const roles = { MET: 'Metallurgist', SMI: 'Smith', ART: 'Artificer', CUL: 'Cultivator', ALC: 'Alchemist', ENC: 'Enchanter', PRO: 'Prospector', TAI: 'Tailor', MAS: 'Mason' };
const codes = Object.keys(roles);
const tierNames = { 1: 'Foothold', 2: 'Bargain', 3: 'Court', 4: 'Market', 5: 'Muster' };
const errors = [], warnings = [];

const techFile = path.join(root, 'knowledge', 'archive', 'wave3-v1-systems', 'processing-techniques.md');
// A technique entry is a bold-named bullet that carries a *Chain:* line (rules and palette bullets don't).
const techniques = [...fs.readFileSync(techFile, 'utf8').matchAll(/^- \*\*([^*]+)\*\*.*\*Chain:\*/gm)].map(m => m[1]);
if (techniques.length !== 44) errors.push(`read ${techniques.length} techniques from processing-techniques.md, expected 44`);

// Material names; a combined entry ("tin and lead", "clay, sand, gravel") answers to each part.
const parts = n => n.split(/, | and /).map(s => s.trim());
const matByPart = new Map();
for (const m of pal.materials) {
  if (!/^(raw|merchant|(MET|SMI|ART|CUL|ALC|ENC|PRO|TAI|MAS) T[1-5])$/.test(m.src)) errors.push(`${m.n}: bad source "${m.src}"`);
  if (!['pack', 'new', 'gas'].includes(m.st)) errors.push(`${m.n}: bad status "${m.st}"`);
  if (m.st === 'new' && (m.uses || '').split(/[,;]/).filter(s => s.trim()).length < 2) errors.push(`${m.n}: a new material needs at least two planned uses`);
  for (const p of [m.n, ...parts(m.n)]) {
    if (matByPart.has(p) && matByPart.get(p) !== m) errors.push(`material name "${p}" is listed twice`);
    matByPart.set(p, m);
  }
}

// Cores.
const coreTech = new Map();
for (const c of codes) {
  const list = pal.cores[c] || [];
  if (list.map(x => x.tier).join(',') !== '1,2,3,4,5') errors.push(`${c}: cores must cover tiers 1 to 5`);
  for (const x of list) {
    const label = `${c} T${x.tier}`;
    if (!x.machines || !x.machines.length) errors.push(`${label}: no machine`);
    if (!x.teaches) errors.push(`${label}: no teaches line`);
    if (x.technique) {
      if (!techniques.includes(x.technique)) errors.push(`${label}: unknown technique "${x.technique}"`);
      if (coreTech.has(x.technique)) warnings.push(`${label}: ${x.technique} is also ${coreTech.get(x.technique)}'s core technique`);
      coreTech.set(x.technique, label);
    }
    for (const mk of x.makes || []) {
      const m = matByPart.get(mk);
      if (!m) errors.push(`${label}: makes "${mk}", which isn't in the materials list`);
      else if (m.src !== `${c} T${x.tier}` && m.src !== 'raw') warnings.push(`${label}: makes "${mk}", but the list sources it to ${m.src}`);
    }
  }
}
const forPaths = techniques.filter(t => !coreTech.has(t));

// Counts.
const newBySrc = {};
for (const m of pal.materials) if (m.st === 'new') newBySrc[m.src] = (newBySrc[m.src] || 0) + 1;
const nNew = pal.materials.filter(m => m.st === 'new').length;
const nPack = pal.materials.filter(m => m.st === 'pack').length;
const nGas = pal.materials.filter(m => m.st === 'gas').length;

console.log(`${pal.materials.length} materials (${nPack} in the pack, ${nNew} new, ${nGas} gases); ${coreTech.size} core techniques; ${forPaths.length} techniques left only for paths: ${forPaths.join(', ')}`);
for (const w of warnings) console.log('warning: ' + w);
for (const e of errors) console.log('ERROR: ' + e);
if (errors.length) process.exit(1);
console.log('Palette ok.');
if (process.argv.includes('--write')) {
  console.error('--write is retired (2026-12-20): the 2026-11-21 professions design is frozen in knowledge/archive/professions/.');
  process.exit(1);
}
process.exit(0);

// --- render ---
const at = new Date().toISOString().replace(/\.\d+Z$/, 'Z');
const cell = s => String(s).replace(/\|/g, '/');
const L = [];
L.push('---', 'type: Pack System', 'title: Profession palette',
  `description: The palette of the professions design set aside on 2026-11-21, kept for reuse (see Profession principles): the shared core of all 45 primary tiers (the machine and technique every player gets before the fork) and the ${pal.materials.length}-entry materials palette every chain must draw from (${nPack} already in the pack, ${nNew} new, ${nGas} gases). Generated from a data file; nothing built.`,
  'tags: [quests, progression, professions, materials]', 'status: draft',
  `generated: { by: claude-code/claude-opus-5-5, at: ${at} }`,
  'files: [../../prototypes/professions/palette.json, ../../prototypes/professions/palette.js]',
  'sources:',
  '  - id: techniques', '    resource: /systems/processing-techniques.md', '    title: Processing techniques (the 44, their chains and machines)',
  '  - id: draft', '    resource: ../../reference/research/2026-10-24-materials-draft.md', '    title: Materials draft, section 3 (the catalogue; existing items checked against the dumps on 2026-10-23)',
  '  - id: materials', '    resource: /systems/materials.md', '    title: Materials (what B-017 put in the pack)',
  '  - id: gases', '    resource: /systems/gases.md', '    title: Gases (B-034), still changing',
  '  - id: agricraft', '    resource: /mods/agricraft.md', '    title: AgriCraft ReReloaded (crop sticks, analyzer, soils as new blocks, block conditions under the soil, deployer fertilizers, fertilizer-locked growth)',
  '  - id: coe', '    resource: /mods/createoreexcavation.md', '    title: Create Ore Excavation (vein finder, veins by biome, drilling fluid)',
  '  - id: dt', '    resource: /mods/dynamictrees.md', '    title: Dynamic Trees (trees grown from seed)',
  '---', '', '<!-- Generated by prototypes/professions/palette.js --write from palette.json. Edit the JSON, not this file. -->', '');
L.push('# What this is', '', `The palette of the professions design the author set aside as a plan on 2026-11-21; its reusable work is described in [Profession principles](/systems/profession-principles.md), and the current design is in [Professions](/systems/professions.md). It was stage 0 of that design, written under the author's rules of 2026-11-18 for the author's cuts, and stage 1 built the forks from it. Design names only: "new" items would be added, "pack" items exist already (in the pack or an installed mod, per the materials draft's checked list, the B-017 slice or the registry dumps), and gases come from [Gases](/systems/gases.md), which is still changing.[^draft][^materials][^gases]`, '');
L.push('# Rules', '');
for (const r of pal.rules) L.push(`- ${r}`);
L.push('', `# Shared cores`, '', `What every player builds and learns at the start of each primary tier, before choosing a path. A core technique is one of the [processing techniques](/systems/processing-techniques.md);[^techniques] ${coreTech.size} of the 44 are taught by a core, and the other ${forPaths.length} (${forPaths.join(', ')}) are left for the paths. Any technique may still appear in paths and chains. "Founds" names the [signature process](/systems/profession-principles.md) a core starts, the process later modulators change. The Cultivator's cores lean on AgriCraft and Dynamic Trees and the Prospector's on Ore Excavation, as their concepts describe.[^agricraft][^dt][^coe]`, '');
for (const c of codes) {
  L.push(`## ${roles[c]}`, '', '| Tier | Machines | Core technique | Every player learns | Founds | Makes |', '|---|---|---|---|---|---|');
  for (const x of pal.cores[c]) L.push(`| ${x.tier} ${tierNames[x.tier]} | ${cell(x.machines.join('; '))} | ${x.technique || '-'} | ${cell(x.teaches)} | ${x.founds || '-'} | ${cell((x.makes || []).join('; '))} |`);
  L.push('');
}
L.push('# Materials', '', 'Grouped by where they first come from. "Raw" is what any player gathers from the world; "merchant" arrives with the merchant from tier 2 on.', '');
const order = ['raw', 'merchant', ...[1, 2, 3, 4, 5].flatMap(t => codes.map(c => `${c} T${t}`))];
const bySrc = new Map();
for (const m of pal.materials) { if (!bySrc.has(m.src)) bySrc.set(m.src, []); bySrc.get(m.src).push(m); }
L.push('| From | Material | Kind | Status | Planned uses |', '|---|---|---|---|---|');
for (const s of order) for (const m of bySrc.get(s) || []) {
  const from = s === 'raw' ? 'raw' : s === 'merchant' ? 'merchant' : `${roles[s.slice(0, 3)]} T${s.slice(5)}`;
  L.push(`| ${from} | ${cell(m.n)} | ${m.f} | ${m.st} | ${cell(m.uses)} |`);
}
L.push('', '# New materials by source', '', '| Source | New materials |', '|---|---|');
for (const s of order) if (newBySrc[s]) L.push(`| ${s === 'merchant' ? 'merchant' : s === 'raw' ? 'raw' : `${roles[s.slice(0, 3)]} T${s.slice(5)}`} | ${newBySrc[s]} |`);
L.push('', '# Questions for the author', '', 'Asked while the design was live; kept for reuse, to ask again only if a smaller questline reuses these cores.', '',
  '1. Strike or swap any core machine or core technique. Each core founds the tier for every player, so it is the most important thing to get right.',
  '2. Strike any new material, or point it at an existing item instead.',
  `3. Should the merchant's list stay this short (${pal.materials.filter(m => m.src === 'merchant').map(m => m.n).join(', ')}), or carry more?`,
  `4. These cores teach no catalogue technique: ${codes.flatMap(c => pal.cores[c].filter(x => !x.technique).map(x => `${roles[c]} T${x.tier}`)).join(', ')}. Keep them plain, or give each a technique?`, '');
L.push('[^techniques]: [Processing techniques](/systems/processing-techniques.md): the 44 entries and their chains.',
  '[^draft]: Materials draft, section 3: the catalogue, with existing items marked and their IDs checked on 2026-10-23.',
  '[^materials]: Materials: "In the pack now" (B-017).',
  '[^gases]: Gases: the six gases of B-034.',
  '[^agricraft]: AgriCraft ReReloaded: crop sticks and analyzer, soils as new blocks, block conditions under the soil, deployer-applied fertilizers and fertilizer-locked growth.',
  '[^dt]: Dynamic Trees: trees grown from seed.',
  '[^coe]: Create Ore Excavation: the vein finder, veins by biome, drilling with a fluid drained each cycle.', '');
fs.writeFileSync(out, L.join('\n'), 'utf8');
console.log('Wrote ' + path.relative(root, out));
