#!/usr/bin/env node
// The OLD professions design (before the 2026-11-18 redo), kept as an idea bank. Check only:
//   node prototypes/professions/check.js           check the old data and print its balance tables
// --write is retired; the redo's checker and renderer is v2/check2.js.
// Data: questlines.json (core, first 72 pair chains), forks.json (path B of every primary tier),
// crossings-2.json (the other 72 pair chains), trios.json (one chain per set of three professions).
// Exit code 1 when a structural rule fails.
'use strict';
const fs = require('fs');
const path = require('path');

const here = __dirname;
const root = path.resolve(here, '..', '..');
const load = f => JSON.parse(fs.readFileSync(path.join(here, f), 'utf8'));
const data = load('questlines.json');
const forks = load('forks.json');
const pairs = [...data.crossings, ...load('crossings-2.json')];
const trios = load('trios.json');
const outQuest = path.join(root, 'knowledge', 'systems', 'profession-questlines.md');
const outCross = path.join(root, 'knowledge', 'systems', 'profession-crossings.md');

const codes = data.professions.map(p => p.code);
const role = Object.fromEntries(data.professions.map(p => [p.code, p.role]));
const tiers = data.tiers.map(t => t.n);
const linkTiers = tiers.filter(t => t > 1);          // pair and trio chains live in tiers 2..5
const types = Object.keys(data.rewardTypes);
const kinds = Object.keys(data.modulatorKinds || {});
const key = list => [...list].sort().join('-');
const actorsOf = x => x.pair || x.trio;
const errors = [];
const warnings = [];

// Technique names are the bold entry names in the processing techniques concept.
const techFile = path.join(root, 'knowledge', 'systems', 'processing-techniques.md');
// A technique entry is a bold-named bullet that carries a *Chain:* line (rules and palette bullets don't).
const techniques = [...fs.readFileSync(techFile, 'utf8').matchAll(/^- \*\*([^*]+)\*\*.*\*Chain:\*/gm)].map(m => m[1]);
if (techniques.length !== 44) errors.push(`read ${techniques.length} techniques from processing-techniques.md, expected 44`);
const techUse = Object.fromEntries(techniques.map(t => [t, []]));
const useTech = (t, where) => { if (!techUse[t]) errors.push(`${where}: unknown technique "${t}"`); else techUse[t].push(where); };

// --- primary branches and forks -------------------------------------------------
for (const c of codes) {
  const p = data.primary[c];
  if (!p) { errors.push(`${c}: no primary branch`); continue; }
  if (p.map(x => x.tier).join(',') !== tiers.join(',')) errors.push(`${c}: primary tiers are ${p.map(x => x.tier)}`);
  for (const x of p) for (const t of x.techniques || []) useTech(t, `${role[c]} T${x.tier} A`);
}
const forkOf = new Map();
for (const f of forks) {
  const label = `fork ${f.of} T${f.tier}`;
  if (!codes.includes(f.of) || !tiers.includes(f.tier)) { errors.push(`${label}: no such profession or tier`); continue; }
  if (forkOf.has(`${f.of}${f.tier}`)) errors.push(`${label}: duplicate`);
  forkOf.set(`${f.of}${f.tier}`, f);
  if (!f.question) errors.push(`${label}: no question`);
  if (!f.A || !f.A.name || !f.A.tradeoff) errors.push(`${label}: path A needs name and tradeoff`);
  const B = f.B || {};
  for (const k of ['name', 'tradeoff']) if (!B[k]) errors.push(`${label}: path B has no ${k}`);
  if (!Array.isArray(B.beats) || B.beats.length < 3) errors.push(`${label}: path B needs at least 3 beats`);
  if (!Array.isArray(B.machines) || !B.machines.length) errors.push(`${label}: path B needs machines`);
  for (const t of B.techniques || []) useTech(t, `${role[f.of]} T${f.tier} B`);
  const a = (data.primary[f.of].find(x => x.tier === f.tier).techniques || []).join('|');
  if (a && a === (B.techniques || []).join('|')) warnings.push(`${label}: path B teaches exactly path A's techniques`);
}
for (const c of codes) for (const t of tiers) if (!forkOf.has(`${c}${t}`)) errors.push(`${role[c]} T${t}: no fork`);

for (const m of data.milestones) {
  const missing = codes.filter(c => !m.parts[c]);
  if (missing.length) errors.push(`${m.id}: no part from ${missing.join(', ')}`);
}

// --- pair and trio chains ---------------------------------------------------------
const names = new Map();
function checkChain(x, n) {
  const who = actorsOf(x);
  const label = `${x.name} (${who.join('-')}, T${x.tier})`;
  if (!who || who.length !== n || new Set(who).size !== n || who.some(c => !codes.includes(c))) errors.push(`${label}: needs ${n} different professions`);
  if (!linkTiers.includes(x.tier)) errors.push(`${label}: tier must be ${linkTiers[0]} to ${linkTiers[linkTiers.length - 1]}`);
  if (!x.reward || !types.includes(x.reward.type)) errors.push(`${label}: unknown reward type`);
  if (!x.reward || !x.reward.what) errors.push(`${label}: reward has no what`);
  const actors = new Set(x.chain.map(s => s.split(':')[0]));
  for (const c of who) if (!actors.has(c)) errors.push(`${label}: no step by ${c}`);
  for (const s of x.chain) if (!who.includes(s.split(':')[0])) errors.push(`${label}: step not by one of its professions: ${s}`);
  if (names.has(x.name)) errors.push(`${label}: name already used`);
  names.set(x.name, x);
  for (const t of techniques) if (x.chain.some(s => s.includes(`(${t})`))) techUse[t].push(`${x.name} (T${x.tier})`);
}
pairs.forEach(x => checkChain(x, 2));
trios.forEach(x => checkChain(x, 3));

const byPair = new Map(), byTrio = new Map();
for (const x of pairs) { const k = key(x.pair); if (!byPair.has(k)) byPair.set(k, []); byPair.get(k).push(x); }
for (const x of trios) { const k = key(x.trio); if (!byTrio.has(k)) byTrio.set(k, []); byTrio.get(k).push(x); }
for (let i = 0; i < 9; i++) for (let j = i + 1; j < 9; j++) {
  const k = key([codes[i], codes[j]]);
  const got = (byPair.get(k) || []).map(x => x.tier).sort().join(',');
  if (got !== linkTiers.join(',')) errors.push(`pairing ${k}: chains in tiers [${got}], want one in each of ${linkTiers.join(',')}`);
  for (let l = j + 1; l < 9; l++) {
    const t = key([codes[i], codes[j], codes[l]]);
    const n = (byTrio.get(t) || []).length;
    if (n !== 1) errors.push(`trio ${t}: ${n} chains, want 1`);
  }
}
for (const t of techniques) if (!techUse[t].length) errors.push(`technique "${t}" is taught nowhere`);

// --- signature processes and modulators ----------------------------------------------
const sigById = new Map((data.signatures || []).map(s => [s.id, s]));
const ladder = new Map((data.signatures || []).map(s => [s.id, []]));   // every modulator, merged
const modUse = new Map();
function checkMod(s, m, label) {
  if (!kinds.includes(m.kind)) errors.push(`${label}: unknown kind ${m.kind}`);
  for (const f of ['add', 'changes', 'complication']) if (!m[f]) errors.push(`${label}: no ${f}`);
  if (m.tier < s.base.tier) errors.push(`${label}: before its base tier ${s.base.tier}`);
  ladder.get(s.id).push(m);
}
for (const s of data.signatures || []) {
  if (!codes.includes(s.of)) errors.push(`${s.id}: unknown profession ${s.of}`);
  if (!s.base || !s.base.makes || !s.base.from) errors.push(`${s.id}: base needs makes and from`);
  for (const m of s.modulators || []) {
    const label = `${s.id} T${m.tier} (${m.by})`;
    checkMod(s, m, label);
    if (m.by === 'primary') continue;
    const x = names.get(m.by);
    if (!x) { errors.push(`${label}: no chain named "${m.by}"`); continue; }
    if (x.reward.type !== 'modulator') errors.push(`${label}: "${m.by}" doesn't reward a modulator`);
    if (!actorsOf(x).includes(s.of)) errors.push(`${label}: "${m.by}" doesn't involve ${s.of}`);
    if (x.tier !== m.tier) errors.push(`${label}: "${m.by}" is in tier ${x.tier}`);
    modUse.set(m.by, (modUse.get(m.by) || 0) + 1);
  }
}
for (const x of [...pairs, ...trios]) {
  if (x.reward.type !== 'modulator') continue;
  const r = x.reward;
  if (r.modulates) {
    const s = sigById.get(r.modulates);
    if (!s) { errors.push(`${x.name}: modulates unknown signature ${r.modulates}`); continue; }
    if (!actorsOf(x).includes(s.of)) errors.push(`${x.name}: modulates ${s.id}, which belongs to none of its professions`);
    if (modUse.has(x.name)) errors.push(`${x.name}: defined both inline and in signatures`);
    checkMod(s, { tier: x.tier, by: x.name, kind: r.kind, add: r.add, changes: r.changes, complication: r.complication }, `${x.name} -> ${s.id}`);
  } else if (modUse.get(x.name) !== 1) errors.push(`${x.name}: a modulator reward must modulate exactly one signature process`);
}
for (const c of codes) if (!(data.signatures || []).some(s => s.of === c)) errors.push(`${c}: no signature process`);

// --- balance ----------------------------------------------------------------------
function tally(list) {
  const perTier = {}, perType = {}, tierType = {};
  for (const c of codes) { perTier[c] = {}; perType[c] = {}; }
  for (const t of tiers) tierType[t] = {};
  for (const x of list) {
    for (const c of actorsOf(x)) {
      perTier[c][x.tier] = (perTier[c][x.tier] || 0) + 1;
      perType[c][x.reward.type] = (perType[c][x.reward.type] || 0) + 1;
    }
    tierType[x.tier][x.reward.type] = (tierType[x.tier][x.reward.type] || 0) + 1;
  }
  const cells = new Set(codes.flatMap(c => linkTiers.map(t => perTier[c][t] || 0)));
  return { perTier, perType, tierType, even: cells.size === 1 ? [...cells][0] : null };
}
const P = tally(pairs), T3 = tally(trios), ALL = tally([...pairs, ...trios]);
if (P.even === null) errors.push('pair chains per profession differ between tiers or professions');
if (T3.even === null) errors.push('trio chains per profession differ between tiers or professions');
for (const c of codes) for (const t of types) if (!ALL.perType[c][t]) warnings.push(`${c}: no ${t} reward from any pair or trio chain`);

const pad = (s, n) => String(s).padEnd(n);
function table(rows, head) {
  const w = head.map((h, i) => Math.max(String(h).length, ...rows.map(r => String(r[i]).length)));
  return [head, ...rows].map(r => r.map((v, i) => pad(v, w[i])).join('  ')).join('\n');
}
const nMods = [...ladder.values()].reduce((n, l) => n + l.length, 0);
console.log(`${forks.length} forks; ${pairs.length} pair chains; ${trios.length} trio chains; ${ladder.size} signature processes with ${nMods} modulators; ${techniques.filter(t => techUse[t].length).length} of ${techniques.length} techniques taught\n`);
console.log('Chains per profession and tier (pairs + trios)');
console.log(table(codes.map(c => [c, ...linkTiers.map(t => `${P.perTier[c][t] || 0}+${T3.perTier[c][t] || 0}`)]), ['', ...linkTiers.map(t => 'T' + t)]));
console.log('\nReward types per profession (pairs and trios)');
console.log(table(codes.map(c => [c, ...types.map(t => ALL.perType[c][t] || 0)]), ['', ...types]));
console.log('\nReward types per tier (pairs and trios)');
console.log(table(linkTiers.map(t => ['T' + t, ...types.map(y => ALL.tierType[t][y] || 0)]), ['', ...types]));
for (const w of warnings) console.log('warning: ' + w);
for (const e of errors) console.log('ERROR: ' + e);
if (errors.length) process.exit(1);
console.log('\nStructure ok.');

// --- render -------------------------------------------------------------------------
// Retired (2026-11-18): the redo's v2/check2.js now writes profession-questlines.md, and profession-crossings.md
// is kept by hand as the old idea bank until stages 2 and 3. Writing from here would overwrite both.
if (process.argv.includes('--write')) { console.log('check.js --write is retired: use prototypes/professions/v2/check2.js --write. The old data stays readable as an idea bank.'); process.exit(1); }
if (!process.argv.includes('--write')) process.exit(0);
const at = new Date().toISOString().replace(/\.\d+Z$/, 'Z');
const tierName = Object.fromEntries(data.tiers.map(t => [t.n, t.name]));
const cell = s => String(s).replace(/\|/g, '/');
const files = '[../../prototypes/professions/questlines.json, ../../prototypes/professions/forks.json, ../../prototypes/professions/crossings-2.json, ../../prototypes/professions/trios.json, ../../prototypes/professions/check.js]';
function head(L, title, description) {
  L.push('---', 'type: Pack System', `title: ${title}`, `description: ${description}`,
    'tags: [quests, progression, professions, npc]', 'status: draft',
    `generated: { by: claude-code/claude-opus-5-5, at: ${at} }`, `files: ${files}`,
    'sources:',
    '  - id: techniques', '    resource: /systems/processing-techniques.md', '    title: Processing techniques (how each technique is built with installed mods, read in their jars)',
    '  - id: agricraft', '    resource: /mods/agricraft.md', '    title: AgriCraft ReReloaded (ore-rooted crops, soils, deployer fertilizers, fertilizer-locked growth)',
    '  - id: coe', '    resource: /mods/createoreexcavation.md', '    title: Create Ore Excavation (veins by biome, drilling fluid drained each cycle)',
    '---', '', '<!-- Generated by prototypes/professions/check.js --write. Edit the JSON files, not this file. -->', '');
}
const factsLine = 'Everything here is a design name: no registry IDs, and "(new)" marks a material, machine or block that no installed mod provides. Each chain step starts with the profession that does it. What installed mods can do (the altar, the deployer, Diesel Generators\' machines, MMR\'s requirements, AgriCraft, Ore Excavation) is from the concepts cited.[^techniques][^agricraft][^coe]';
const footnotes = ['[^techniques]: [Processing techniques](/systems/processing-techniques.md): each technique\'s Build line and its footnotes.',
  '[^agricraft]: [AgriCraft ReReloaded](/mods/agricraft.md): block conditions, soils, fertilizers and fertilizer-locked growth.',
  '[^coe]: [Create Ore Excavation](/mods/createoreexcavation.md): veins by biome and the drilling fluid.', ''];

// Concept 1: primary branches with their forks, signature processes, milestones, techniques.
const Q = [];
head(Q, 'Profession questlines', `The nine professions' primary questlines, theorycraft: every tier with its locked choice between two contrasting paths to the same products (${forks.length} forks), the ${ladder.size} signature processes with their ${nMods} modulators, the five milestones, and where each technique is taught. Generated from data files; pair and trio chains are in Profession crossings.`);
Q.push('# How to read this', '', `Theorycraft for [Professions](/systems/professions.md), which holds the structure, the rules and the questions for the author; the pair and trio chains are in [Profession crossings](/systems/profession-crossings.md). ${factsLine}`, '');
Q.push('Codes: ' + data.professions.map(p => `**${p.code}** ${p.role}`).join(', ') + '.', '');
Q.push('# Tiers', '', '| Tier | Name | Story stage | Factories |', '|---|---|---|---|');
for (const t of data.tiers) Q.push(`| ${t.n} | ${t.name} | ${t.stage} | ${t.factory} |`);
Q.push('', '# Milestones', '', 'Each milestone needs every profession\'s primary tier, by either path, then one deliverable built from a part by each profession. No pair or trio chain is ever required.', '');
for (const m of data.milestones) {
  Q.push(`## ${m.id} ${m.name} (after tier ${m.after}${m.opens ? `, opens tier ${m.opens}` : ', the ending'})`, '', m.story, '', '| Profession | Part |', '|---|---|');
  for (const c of codes) Q.push(`| ${role[c]} | ${cell(m.parts[c])} |`);
  Q.push('');
}
Q.push('# Primary branches', '', 'Each tier needs only that profession. At the start of each tier the profession\'s NPC asks a question; the answer picks path A or path B, and the other path stays locked until the pack is complete. Both paths make the same outputs.', '');
for (const p of data.professions) {
  Q.push(`## ${p.role}`, '', p.domain + '.', '');
  for (const x of data.primary[p.code]) {
    const f = forkOf.get(`${p.code}${x.tier}`);
    Q.push(`### Tier ${x.tier} ${tierName[x.tier]}: ${x.title}`, '', `*"${f.question}"* Both paths make: ${x.outputs.join('; ')}.`, '');
    Q.push('| Path | Techniques | Quest beats | Machines | Complication |', '|---|---|---|---|---|');
    Q.push(`| **A: ${cell(f.A.name)}** | ${(x.techniques || []).join('; ') || '-'} | ${cell(x.beats.join('; '))} | ${cell(x.machines.join('; '))} | ${cell(f.A.tradeoff)} |`);
    Q.push(`| **B: ${cell(f.B.name)}** | ${(f.B.techniques || []).join('; ') || '-'} | ${cell(f.B.beats.join('; '))} | ${cell(f.B.machines.join('; '))} | ${cell(f.B.tradeoff)} |`);
    Q.push('');
  }
  for (const s of (data.signatures || []).filter(s => s.of === p.code)) {
    Q.push(`### Signature process: ${s.name}`, '', `Tier ${s.base.tier}: **${s.base.makes}** from ${s.base.from}.`, '');
    Q.push('| Tier | Unlocked by | Kind | Add | What changes | New complication |', '|---|---|---|---|---|---|');
    for (const m of [...ladder.get(s.id)].sort((a, b) => a.tier - b.tier)) {
      const x = names.get(m.by);
      const by = m.by === 'primary' ? 'primary branch' : `${x && x.trio ? 'trio' : 'pair'} chain: ${m.by}`;
      Q.push(`| ${m.tier} | ${cell(by)} | ${m.kind} | ${cell(m.add)} | ${cell(m.changes)} | ${cell(m.complication)} |`);
    }
    Q.push('');
  }
}
Q.push('# Techniques', '', 'Where each of the [processing techniques](/systems/processing-techniques.md) is taught (A and B are the two paths of a primary tier).', '', '| Technique | Where |', '|---|---|');
for (const t of techniques) Q.push(`| ${t} | ${cell(techUse[t].join('; '))} |`);
Q.push('', ...footnotes);
fs.writeFileSync(outQuest, Q.join('\n'), 'utf8');

// Concept 2: pair and trio chains.
const C = [];
head(C, 'Profession crossings', `The nine professions' pair and trio chains, theorycraft: ${pairs.length} pair chains (one for every pairing in each of tiers ${linkTiers[0]} to ${linkTiers[linkTiers.length - 1]}) and ${trios.length} trio chains (one for every set of three professions), each with its reward: a filler, frame, gear or modulator. Generated from data files; primary branches are in Profession questlines.`);
C.push('# How to read this', '', `Theorycraft for [Professions](/systems/professions.md); primary branches, forks and signature processes are in [Profession questlines](/systems/profession-questlines.md). A modulator reward changes one signature process; its full entry is in that process's ladder there. ${factsLine}`, '');
C.push('# Pair matrix', '', 'Every pairing has one chain in each tier, named here.', '');
C.push('| Pairing | ' + linkTiers.map(t => `T${t} ${tierName[t]}`).join(' | ') + ' |', '|---|' + linkTiers.map(() => '---').join('|') + '|');
for (const [k, list] of [...byPair.entries()].sort()) C.push(`| ${k.split('-').map(c => role[c]).join(' and ')} | ` + linkTiers.map(t => cell((list.find(x => x.tier === t) || {}).name || '')).join(' | ') + ' |');
C.push('');
const rewardCell = r => `**${r.type}**: ${cell(r.what)}${r.modulates ? ` (modulates ${sigById.get(r.modulates).name})` : ''}`;
for (const t of linkTiers) {
  C.push(`# Tier ${t}: ${tierName[t]}`, '', `## Pair chains`, '', '| Pair | Chain | Steps | Reward |', '|---|---|---|---|');
  for (const x of pairs.filter(x => x.tier === t)) C.push(`| ${x.pair.map(c => role[c]).join(' and ')} | ${cell(x.name)} | ${cell(x.chain.join('; '))} | ${rewardCell(x.reward)} |`);
  C.push('', '## Trio chains', '', '| Trio | Chain | Steps | Reward |', '|---|---|---|---|');
  for (const x of trios.filter(x => x.tier === t)) C.push(`| ${x.trio.map(c => role[c]).join(', ')} | ${cell(x.name)} | ${cell(x.chain.join('; '))} | ${rewardCell(x.reward)} |`);
  C.push('');
}
C.push('# Balance', '', `Every profession has ${P.even} pair chains and ${T3.even} trio chains in each of tiers ${linkTiers[0]} to ${linkTiers[linkTiers.length - 1]}.`, '');
C.push('Reward types per profession, pairs and trios together:', '', '| | ' + types.join(' | ') + ' |', '|---|' + types.map(() => '---').join('|') + '|');
for (const c of codes) C.push(`| ${role[c]} | ` + types.map(t => ALL.perType[c][t] || 0).join(' | ') + ' |');
C.push('', 'Reward types per tier, pairs and trios together:', '', '| | ' + types.join(' | ') + ' |', '|---|' + types.map(() => '---').join('|') + '|');
for (const t of linkTiers) C.push(`| T${t} | ` + types.map(y => ALL.tierType[t][y] || 0).join(' | ') + ' |');
C.push('', ...footnotes);
fs.writeFileSync(outCross, C.join('\n'), 'utf8');
console.log('Wrote ' + path.relative(root, outQuest) + ' and ' + path.relative(root, outCross));
