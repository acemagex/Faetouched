#!/usr/bin/env node
// Checker for the archived professions design set aside on 2026-11-21 (knowledge/archive/professions/profession-principles.md), stages 1 to 3: the 90 fork paths, the 144 pair chains and the 84 trio chains, against the palette.
//   node prototypes/professions/v2/check2.js            check and print the report (--write retired 2026-12-20)
//   node prototypes/professions/v2/check2.js --verbose  also list every material's uses
// Data: ../palette.json (cores, materials) and every v2/primaries-*.json file:
//   { "additions": [palette-style materials], "tiers": [ { of, tier, title, question,
//     A: { name, tradeoff, steps: [ { t, m, in: [], out: [], do } ] }, B: { ... } } ] }
// A step: t = technique name or null, m = machine or method, in/out = material names, do = one line.
// Exit code 1 when a rule fails.
'use strict';
const fs = require('fs');
const path = require('path');

const here = __dirname;
const root = path.resolve(here, '..', '..', '..');
const pal = JSON.parse(fs.readFileSync(path.join(here, '..', 'palette.json'), 'utf8'));
const files = fs.readdirSync(here).filter(f => /^primaries-.*\.json$/.test(f));
const roles = { MET: 'Metallurgist', SMI: 'Smith', ART: 'Artificer', CUL: 'Cultivator', ALC: 'Alchemist', ENC: 'Enchanter', PRO: 'Prospector', TAI: 'Tailor', MAS: 'Mason' };
const codes = Object.keys(roles);
const errors = [], warnings = [];
const verbose = process.argv.includes('--verbose');

const techFile = path.join(root, 'knowledge', 'archive', 'wave3-v1-systems', 'processing-techniques.md');
const techniques = [...fs.readFileSync(techFile, 'utf8').matchAll(/^- \*\*([^*]+)\*\*.*\*Chain:\*/gm)].map(m => m[1]);
if (techniques.length !== 44) errors.push(`read ${techniques.length} techniques, expected 44`);

// --- materials: the palette plus the builders' additions --------------------------
const tiers = [], pairs = [], trios = [], materials = [...pal.materials];
const pairFiles = fs.readdirSync(here).filter(f => /^pairs-.*\.json$/.test(f));
const trioFiles = fs.readdirSync(here).filter(f => /^trios-.*\.json$/.test(f));
for (const f of [...files, ...pairFiles, ...trioFiles]) {
  let d;
  try { d = JSON.parse(fs.readFileSync(path.join(here, f), 'utf8')); } catch (e) { errors.push(`${f}: ${e.message}`); continue; }
  for (const a of d.additions || []) materials.push({ ...a, added: f });
  for (const t of d.tiers || []) tiers.push({ ...t, file: f });
  for (const p of d.pairs || []) pairs.push({ ...p, file: f });
  for (const p of d.trios || []) trios.push({ ...p, file: f });
}
const parts = n => n.split(/, | and /).map(s => s.trim());
const byName = new Map();
for (const m of materials) {
  // "chain Tn": an intermediate only one pair or trio chain makes (it locks that chain's reward).
  if (!/^(raw|merchant|chain T[2-5]|(MET|SMI|ART|CUL|ALC|ENC|PRO|TAI|MAS) T[1-5])$/.test(m.src)) errors.push(`${m.n}: bad source "${m.src}"`);
  if (m.added && m.st !== 'new') errors.push(`${m.n} (added in ${m.added}): additions must be "new"`);
  if (m.src.startsWith('chain') && !(m.added || '').startsWith('pairs-') && !(m.added || '').startsWith('trios-')) errors.push(`${m.n}: only pair and trio files may add chain materials`);
  if (m.st === 'new' && (m.uses || '').split(/[,;]/).filter(s => s.trim()).length < 2) errors.push(`${m.n}: a new material needs at least two planned uses`);
  for (const p of new Set([m.n, ...parts(m.n)])) {
    if (byName.has(p) && byName.get(p) !== m) errors.push(`material "${p}" is listed twice`);
    byName.set(p, m);
  }
}
const srcTier = m => m.src === 'raw' ? 0 : m.src === 'merchant' ? 2 : Number(m.src.slice(-1));
const srcProf = m => /^[A-Z]{3} T/.test(m.src) ? m.src.slice(0, 3) : null;

// --- machine limits, read from the installed jars (reviewer, 2026-11-18) -----------------
// Create 6.0.10: CuttingRecipe 1 item in, up to 4 out; PressingRecipe 1 item in, up to 2 out, no fluid;
// FillingRecipe 1 item and 1 fluid in, 1 out; washing and haunting fans up to 12 out; smoking and blasting
// fans, the smoker, furnace and campfire run vanilla cooking recipes: 1 in, 1 out. Diesel Generators 1.3.15:
// HammerRecipe and WireCuttingRecipe 1 in, 1 out; DistillationRecipe 1 fluid in, up to 6 fluids out, no items. A step inside a sequenced assembly or an MMR machine is exempt.
const isFluid = n => { const m = byName.get(n); return !!m && (m.f === 'fluid' || m.f === 'gas'); };
const LIMITS = [
  { re: /wire cutter/i, items: 1, fluids: 0, out: 1, name: 'the Diesel Generators wire cutter' },
  { re: /\bhammer\b/i, not: /trip|drop|power/i, items: 1, fluids: 0, out: 1, name: 'the Diesel Generators hammer' },
  { re: /\bspout\b/i, items: 1, fluids: 1, out: 1, name: 'spout filling' },
  { re: /fan,?[^;]*?\b(blasting|smoking)\b|\b(blasting|smoking) fan|\bsmoker\b|\bfurnace\b|\bcampfire\b/i, items: 1, fluids: 0, out: 1, fluidOut: false, name: 'a cooking recipe (fan, smoker, furnace or campfire)' },
  { re: /fan,?[^;]*?\b(washing|haunting|splashing)\b|\b(washing|haunting) fan/i, items: 1, fluids: 0, out: 12, fluidOut: false, name: 'fan washing or haunting' },
  { re: /distillation tower/i, items: 0, fluids: 1, out: 6, itemOut: false, name: 'the Diesel Generators distillation tower (one fluid in, fluids out only)' },
  { re: /\bkiln\b/i, items: 1, fluids: 0, out: 1, fluidOut: false, name: 'a kiln (a furnace recipe)' },
  { re: /Ore Excavation (drill|extractor)|drilling rig/i, items: 1, fluids: 1, out: 2, name: 'the Ore Excavation drill (a fluid and one kept drill head; no other item inputs)' },
  { re: /mechanical saw|\bsaw\b/i, items: 1, fluids: 0, out: 4, name: 'the mechanical saw' },
  { re: /\bpress\b/i, not: /compression|drop|sequenced/i, items: 1, fluids: 0, out: 2, name: 'the mechanical press' }
];
function checkMachine(s, sl) {
  // Exempt: sequenced assembly and MMR steps, a step whose main machine (named first) is a new scripted block,
  // and spout handlers acting on a placed block. A new block named after a Create machine doesn't change that machine.
  if (/sequenced|MMR|\bframe\b/i.test(s.m) || /^[^;,]*\(new/i.test(s.m) || /spout[^;]*(placed|handler)|(placed|handler)[^;]*spout/i.test(s.m)) return;
  const L = LIMITS.find(l => l.re.test(s.m) && !(l.not && l.not.test(s.m)));
  if (!L) return;
  const items = s.in.filter(n => !isFluid(n)).length, fluids = s.in.filter(isFluid).length;
  if (items > L.items) errors.push(`${sl}: ${L.name} takes ${L.items} item input, this step has ${items} (${s.in.join(', ')})`);
  if (fluids > L.fluids) errors.push(`${sl}: ${L.name} takes ${L.fluids} fluid input, this step has ${fluids}`);
  if (s.out.length > L.out) errors.push(`${sl}: ${L.name} gives at most ${L.out} output, this step has ${s.out.length} (${s.out.join(', ')})`);
  if (L.fluidOut === false && s.out.some(isFluid)) errors.push(`${sl}: ${L.name} can't output a fluid or gas`);
  if (L.itemOut === false && s.out.some(n => n === 'reward' || !isFluid(n))) errors.push(`${sl}: ${L.name} can't output an item`);
}

// --- the tiers --------------------------------------------------------------------------
const seen = new Map();
const uses = new Map();            // material -> list of places it is an input
const madeBy = new Map();          // material -> list of places that make it
const techUse = new Map(techniques.map(t => [t, []]));
for (const c of codes) for (const x of pal.cores[c]) {
  if (x.technique) techUse.get(x.technique).push(`${c} T${x.tier} core`);
  for (const mk of x.makes || []) { const m = byName.get(mk); if (m) { if (!madeBy.has(m)) madeBy.set(m, []); madeBy.get(m).push(`${c} T${x.tier} core`); } }
}
function available(c, n, m) {
  // What a tier-n primary of profession c may use: raw, merchant from tier 2, any profession's tier < n,
  // its own tier-n core and products made earlier in the same path.
  const t = srcTier(m);
  if (m.src === 'raw') return true;
  if (m.src === 'merchant') return n >= 2;
  return t < n;
}
for (const x of tiers) {
  const label = `${x.of} T${x.tier}`;
  if (!roles[x.of] || !(x.tier >= 1 && x.tier <= 5)) { errors.push(`${label} (${x.file}): bad profession or tier`); continue; }
  if (seen.has(label)) errors.push(`${label}: written twice (${seen.get(label)} and ${x.file})`);
  seen.set(label, x.file);
  if (!x.title || !x.question) errors.push(`${label}: needs title and question`);
  const core = pal.cores[x.of].find(k => k.tier === x.tier);
  const coreMakes = new Set((core.makes || []).map(n => byName.get(n)).filter(Boolean));
  const products = materials.filter(m => m.src === `${x.of} T${x.tier}`);
  const mustMake = products.filter(m => !coreMakes.has(m) && m.f !== 'gas');   // gases are byproducts, not tier products
  const techSets = {};
  for (const side of ['A', 'B']) {
    const p = x[side];
    const pl = `${label} ${side}`;
    if (!p || !p.name || !p.tradeoff || !Array.isArray(p.steps)) { errors.push(`${pl}: needs name, tradeoff and steps`); continue; }
    if (p.steps.length < 3 || p.steps.length > 7) errors.push(`${pl}: ${p.steps.length} steps, want 3 to 7`);
    const have = new Set(coreMakes);
    const made = new Set();
    techSets[side] = new Set();
    p.steps.forEach((s, i) => {
      const sl = `${pl} step ${i + 1}`;
      if (!s.m || !s.do || !Array.isArray(s.in) || !Array.isArray(s.out)) { errors.push(`${sl}: needs m, do, in and out`); return; }
      if (s.t) {
        if (!techUse.has(s.t)) errors.push(`${sl}: unknown technique "${s.t}"`);
        else { techUse.get(s.t).push(pl); techSets[side].add(s.t); }
      }
      for (const n of s.in) {
        const m = byName.get(n);
        if (!m) { errors.push(`${sl}: input "${n}" isn't in the palette or additions`); continue; }
        if (!have.has(m) && !available(x.of, x.tier, m)) errors.push(`${sl}: input "${n}" comes from ${m.src}, not available to a tier-${x.tier} ${roles[x.of]} path`);
        if (!uses.has(m)) uses.set(m, []);
        uses.get(m).push(pl);
      }
      if (!s.out.length) errors.push(`${sl}: makes nothing`);
      checkMachine(s, sl);
      for (const n of s.out) {
        const m = byName.get(n);
        if (!m) { errors.push(`${sl}: output "${n}" isn't in the palette or additions`); continue; }
        const st = srcTier(m), sp = srcProf(m);
        if (m.f !== 'gas' && m.src !== 'raw' && m.src !== 'merchant' && !(sp === x.of && st === x.tier) && !(st < x.tier) && !have.has(m)) errors.push(`${sl}: output "${n}" is sourced to ${m.src}; a ${label} path can't be its first maker`);
        have.add(m); made.add(m);
        if (!madeBy.has(m)) madeBy.set(m, []);
        madeBy.get(m).push(pl);
      }
    });
    if (!techSets[side].size) errors.push(`${pl}: teaches no technique`);
    for (const m of mustMake) if (!made.has(m)) errors.push(`${pl}: never makes "${m.n}", a ${label} product`);
    if (!mustMake.length && ![...coreMakes].some(m => made.has(m))) errors.push(`${pl}: the tier has no products beyond the core, so the path must make one of the core's (${[...coreMakes].map(m => m.n).join(', ')}) its own way`);
  }
  if (techSets.A && techSets.B) {
    const a = [...techSets.A], b = [...techSets.B];
    if (!a.some(t => !techSets.B.has(t)) || !b.some(t => !techSets.A.has(t))) errors.push(`${label}: each path needs a technique the other doesn't use (A: ${a.join(', ') || '-'}; B: ${b.join(', ') || '-'})`);
  }
}
for (const c of codes) for (let t = 1; t <= 5; t++) if (!seen.has(`${c} T${t}`)) warnings.push(`${c} T${t}: not written yet`);

// --- pair chains (stage 2) ------------------------------------------------------------------
// One chain per pairing per tier 2..5. A tier-n chain of A and B may use raw materials, the merchant's goods,
// any profession's materials from tiers below n, A's and B's own tier-n materials, its own chain materials,
// and what its earlier steps made. Its reward is a filler, frame, gear, or a modulator on A's or B's signature.
const REWARDS = ['filler', 'frame', 'gear', 'modulator'];
const chainMods = [];                 // modulators that pair and trio chains add to signature ladders
const chainNames = new Map();
const chainMatMaker = new Map();      // chain material -> the one chain that makes it
const rewardNames = new Map();        // reward item names, which must not repeat a path name or another reward
const nameKey = s => s.toLowerCase().replace(/s$/, '');   // "Firepot" and "Firepots" are one name
for (const t of tiers) for (const side of ['A', 'B']) if (t[side] && t[side].name) rewardNames.set(nameKey(t[side].name), `${t.of} T${t.tier} path ${side}`);
const pairSeen = new Map();
const kindsList = ['material', 'structure', 'module', 'process', 'place', 'condition', 'tool'];
function checkChain(x, who, label) {
  const n = x.tier;
  if (!x.name) errors.push(`${label}: no name`);
  if (chainNames.has(x.name)) errors.push(`${label}: name "${x.name}" already used by ${chainNames.get(x.name)}`);
  chainNames.set(x.name, label);
  if (!Array.isArray(x.steps) || x.steps.length < 3 || x.steps.length > 6) { errors.push(`${label}: wants 3 to 6 steps`); return; }
  const have = new Set();
  const by = new Set();
  let techs = 0;
  x.steps.forEach((s, i) => {
    const sl = `${label} step ${i + 1}`;
    if (!who.includes(s.by)) errors.push(`${sl}: "by" must be one of ${who.join(', ')}`);
    by.add(s.by);
    if (!s.m || !s.do || !Array.isArray(s.in) || !Array.isArray(s.out) || !s.out.length) { errors.push(`${sl}: needs by, m, do, in and out`); return; }
    if (s.t) { if (!techUse.has(s.t)) errors.push(`${sl}: unknown technique "${s.t}"`); else { techUse.get(s.t).push(label); techs++; } }
    for (const nm of s.in) {
      const m = byName.get(nm);
      if (!m) { errors.push(`${sl}: input "${nm}" isn't a material`); continue; }
      const ok = have.has(m) || m.src === 'raw' || (m.src === 'merchant' && n >= 2) ||
        (srcProf(m) && (srcTier(m) < n || (srcTier(m) === n && who.includes(srcProf(m)))));
      if (!ok) errors.push(`${sl}: input "${nm}" (${m.src}) isn't available to a tier-${n} chain of ${who.join(', ')}`);
      if (!uses.has(m)) uses.set(m, []);
      uses.get(m).push(label);
    }
    for (const nm of s.out) {
      if (nm === 'reward') { if (i !== x.steps.length - 1) errors.push(`${sl}: only the last step makes the reward`); continue; }
      const m = byName.get(nm);
      if (!m) { errors.push(`${sl}: output "${nm}" isn't a material (the reward item is written "reward")`); continue; }
      if (m.src.startsWith('chain') && srcTier(m) !== n) errors.push(`${sl}: chain material "${nm}" is sourced to ${m.src}, not tier ${n}`);
      if (m.src.startsWith('chain')) { if (!chainMatMaker.has(m)) chainMatMaker.set(m, label); else if (chainMatMaker.get(m) !== label) errors.push(`${sl}: chain material "${nm}" is also made by ${chainMatMaker.get(m)}`); }
      if (m.f !== 'gas' && srcProf(m) && !have.has(m) && srcTier(m) > n) errors.push(`${sl}: makes "${nm}" (${m.src}) before its tier`);
      have.add(m);
      if (!madeBy.has(m)) madeBy.set(m, []);
      madeBy.get(m).push(label);
    }
    checkMachine(s, sl);
  });
  for (const c of who) if (!by.has(c)) errors.push(`${label}: no step by ${c}`);
  if (!techs) errors.push(`${label}: teaches no technique`);
  // The chain is the recipe for its reward: the last step makes it. A filler, frame or gear is written "reward";
  // a modulator's last step makes "reward" or the chain material the modulator adds.
  const last = x.steps[x.steps.length - 1];
  if (last && Array.isArray(last.out)) {
    const makesReward = last.out.includes('reward') || last.out.some(nm => { const m = byName.get(nm); return m && m.src.startsWith('chain'); });
    if (!makesReward) errors.push(`${label}: the last step must make the reward ("reward" in its outputs${(x.reward || {}).type === 'modulator' ? ', or the chain material the modulator adds' : ''})`);
  }
  // A chain material is used by a later step of the chain that makes it.
  x.steps.forEach((s, i) => (s.out || []).forEach(nm => {
    const m = byName.get(nm);
    if (m && m.src.startsWith('chain') && !x.steps.slice(i + 1).some(t => (t.in || []).includes(nm)) && !(i === x.steps.length - 1 && (x.reward || {}).type === 'modulator')) errors.push(`${label}: chain material "${nm}" is never used by a later step of its chain`);
  }));
  // A crafting grid takes items only: a fluid or gas goes in through a spout, a sequenced assembly or a hatch.
  x.steps.forEach((s, i) => {
    if (!/crafting table|mechanical crafter/i.test(s.m || '') || /sequenced|MMR|spout/i.test(s.m || '')) return;
    const fl = (s.in || []).filter(nm => ['fluid', 'gas'].includes((byName.get(nm) || {}).f));
    if (fl.length) errors.push(`${label} step ${i + 1}: a crafting grid takes items only, but gets ${fl.join(', ')}; fill it with a spout or a sequenced assembly`);
  });
  // Every item or fluid a step before the last makes is taken by a later step: one nothing later takes is clutter.
  // Gases are exempt: a gas is a real output that runs as a fluid in machines or stands in the world on its
  // own, so a step may make only gases (the author's call, 2026-11-19); the last step's byproducts are exempt too. Names compare as palette
  // materials, so two part names of one material ("nickel", "cobalt") match.
  const canon = nm => byName.get(nm) || nm;
  x.steps.slice(0, -1).forEach((s, i) => {
    const later = new Set(x.steps.slice(i + 1).flatMap(t => (t.in || []).map(canon)));
    const outs = (s.out || []).filter(nm => nm !== 'reward');
    const unused = outs.filter(nm => !later.has(canon(nm)) && (byName.get(nm) || {}).f !== 'gas');
    if (unused.length) errors.push(`${label} step ${i + 1}: makes ${unused.join(', ')}, which no later step takes; feed it on or drop it`);
  });
  // The last step uses something an earlier step made, or the reward wouldn't need the chain.
  if (last && Array.isArray(last.in)) {
    const made = new Set(x.steps.slice(0, -1).flatMap(s => (s.out || []).map(canon)));
    if (!last.in.some(nm => made.has(canon(nm)))) errors.push(`${label}: the last step uses nothing the chain made`);
  }
  const r = x.reward || {};
  const rname = String(r.what || '').split(':')[0].trim();
  if (r.type !== 'modulator' && rname) {
    const key = nameKey(rname);
    if (rewardNames.has(key)) errors.push(`${label}: reward name "${rname}" is also ${rewardNames.get(key)}`);
    rewardNames.set(key, label);
  }
  if (!REWARDS.includes(r.type) || !r.what) errors.push(`${label}: reward needs a type (${REWARDS.join(', ')}) and what`);
  if (r.type === 'modulator') {
    const s = st.signatures.find(g => g.id === r.modulates);
    if (!s) errors.push(`${label}: modulates unknown signature "${r.modulates}"`);
    else {
      if (!who.includes(s.of)) errors.push(`${label}: modulates ${s.id}, which belongs to none of ${who.join(', ')}`);
      if (s.core > n) errors.push(`${label}: modulates ${s.id}, founded at tier ${s.core}, after the chain's tier`);
      if (!kindsList.includes(r.kind)) errors.push(`${label}: modulator kind "${r.kind}"`);
      for (const f of ['add', 'changes', 'complication']) if (!r[f]) errors.push(`${label}: modulator has no ${f}`);
      chainMods.push({ sig: s.id, tier: n, by: x.name, kind: r.kind, add: r.add, changes: r.changes, complication: r.complication, trio: who.length === 3 });
    }
  }
  // A chain material should be used by its own chain (it locks the reward), or it is clutter.
}
const st = JSON.parse(fs.readFileSync(path.join(here, 'structure.json'), 'utf8'));
for (const x of pairs) {
  const who = Array.isArray(x.pair) ? x.pair : [];
  const label = `pair ${who.join('-')} T${x.tier}`;
  if (who.length !== 2 || who[0] === who[1] || who.some(c => !roles[c]) || !(x.tier >= 2 && x.tier <= 5)) { errors.push(`${label} (${x.file}): bad pair or tier`); continue; }
  const k = [...who].sort().join('-') + ' T' + x.tier;
  if (pairSeen.has(k)) errors.push(`${label}: written twice (${pairSeen.get(k)} and ${x.file})`);
  pairSeen.set(k, x.file);
  checkChain(x, who, label);
}
if (pairs.length) for (let i = 0; i < 9; i++) for (let j = i + 1; j < 9; j++) for (let t = 2; t <= 5; t++) {
  const k = [codes[i], codes[j]].sort().join('-') + ' T' + t;
  if (!pairSeen.has(k)) warnings.push(`pair ${k}: not written yet`);
}
// Clutter budget (the author: no needless items): at most 12 chain materials per pair file (36 chains).
for (const f of pairFiles) {
  const n = materials.filter(m => m.added === f && m.src.startsWith('chain')).length;
  if (n > 12) errors.push(`${f}: ${n} chain materials, over the budget of 12; make rewards from shared materials instead`);
}
// --- trio chains (stage 3) ---------------------------------------------------------------
// One chain per set of three professions (84), each in the tier the balanced schedule gives it (every
// profession in exactly 7 trios per tier 2..5). The schedule is read from the old idea-bank file.
const trioSchedule = new Map(JSON.parse(fs.readFileSync(path.join(here, '..', 'trios.json'), 'utf8')).map(x => [[...x.trio].sort().join('-'), x.tier]));
const trioSeen = new Map();
for (const x of trios) {
  const who = Array.isArray(x.trio) ? x.trio : [];
  const label = `trio ${who.join('-')} T${x.tier}`;
  if (who.length !== 3 || new Set(who).size !== 3 || who.some(c => !roles[c])) { errors.push(`${label} (${x.file}): bad trio`); continue; }
  const k = [...who].sort().join('-');
  if (trioSchedule.get(k) !== x.tier) errors.push(`${label}: the schedule puts this trio in tier ${trioSchedule.get(k)}`);
  if (trioSeen.has(k)) errors.push(`${label}: written twice (${trioSeen.get(k)} and ${x.file})`);
  trioSeen.set(k, x.file);
  checkChain(x, who, label);
}
if (trios.length) for (const k of trioSchedule.keys()) if (!trioSeen.has(k)) warnings.push(`trio ${k}: not written yet`);
for (const f of trioFiles) {
  const n = materials.filter(m => m.added === f && m.src.startsWith('chain')).length;
  if (n > 10) errors.push(`${f}: ${n} chain materials, over the budget of 10; make rewards from shared materials instead`);
}
const trioTally = {};
for (const c of codes) trioTally[c] = Object.fromEntries(REWARDS.map(r => [r, 0]));
for (const x of trios) if (Array.isArray(x.trio) && x.trio.every(c => roles[c]) && REWARDS.includes((x.reward || {}).type)) for (const c of x.trio) trioTally[c][x.reward.type]++;
if (trios.length === 84) for (const c of codes) for (const r of REWARDS) if (trioTally[c][r] < 4) errors.push(`${roles[c]}: only ${trioTally[c][r]} ${r} rewards across its 28 trio chains (want at least 4)`);

const pairTally = {};
for (const c of codes) pairTally[c] = Object.fromEntries(REWARDS.map(r => [r, 0]));
for (const x of pairs) if (Array.isArray(x.pair) && x.pair.every(c => roles[c]) && REWARDS.includes((x.reward || {}).type)) for (const c of x.pair) pairTally[c][x.reward.type]++;
if (pairs.length === 144) for (const c of codes) for (const r of REWARDS) if (pairTally[c][r] < 4) errors.push(`${roles[c]}: only ${pairTally[c][r]} ${r} rewards across its 32 pair chains (want at least 4)`);

// --- milestones and signature processes (structure.json) --------------------------------
const kinds = kindsList;
for (const ms of st.milestones) {
  for (const c of codes) {
    const n = ms.parts[c];
    const m = n && byName.get(n);
    if (!m) { errors.push(`${ms.id}: ${roles[c]} part "${n}" isn't a palette material`); continue; }
    if (srcProf(m) !== c) errors.push(`${ms.id}: ${roles[c]} part "${n}" is sourced to ${m.src}, not to the ${roles[c]}`);
    if (srcTier(m) > ms.after) errors.push(`${ms.id}: "${n}" comes from tier ${srcTier(m)}, after the milestone's tier ${ms.after}`);
    if (!uses.has(m)) uses.set(m, []);
    uses.get(m).push(ms.id);
  }
}
for (const s of st.signatures) {
  const core = (pal.cores[s.of] || []).find(k => k.tier === s.core);
  if (!core) { errors.push(`${s.id}: no ${s.of} core at tier ${s.core}`); continue; }
  const m = byName.get(s.makes);
  if (m && srcProf(m) && (srcProf(m) !== s.of || srcTier(m) > s.core)) errors.push(`${s.id}: makes "${s.makes}", sourced to ${m.src}`);
  if (!m) warnings.push(`${s.id}: makes "${s.makes}", which isn't a palette material (fine for a machine or a factory)`);
  if (!(s.modulators || []).length) errors.push(`${s.id}: no modulator`);
  for (const md of s.modulators || []) {
    if (!(md.core > s.core && md.core <= 5)) errors.push(`${s.id}: a modulator at core ${md.core}, not after the founding core ${s.core}`);
    if (!kinds.includes(md.kind)) errors.push(`${s.id}: unknown kind ${md.kind}`);
    for (const f of ['add', 'changes', 'complication']) if (!md[f]) errors.push(`${s.id} core ${md.core}: no ${f}`);
  }
}
for (const c of codes) for (const k of pal.cores[c]) if (k.founds) for (const nm of k.founds.split('; ')) {
  if (!st.signatures.some(s => s.of === c && s.name === nm && s.core === k.tier)) errors.push(`${c} T${k.tier}: founds "${nm}", which structure.json doesn't define at that core`);
}

// --- reuse ------------------------------------------------------------------------------
const complete = tiers.length === 45;
// A proposed gas needs two places, but they may sit on one fork of a tier: a gas is a byproduct, never a
// tier material another path must have, so a player on the other fork loses only an optional use of it.
// A step that takes a gas in must still find it available (made earlier, by a lower tier, or raw).
for (const m of materials.filter(m => m.proposed)) {
  const n = new Set([...(uses.get(m) || []), ...(madeBy.get(m) || [])]).size;
  if (complete && n < 2) errors.push(`proposed gas "${m.n}" appears in ${n} place(s); a new gas needs at least two`);
}
const flag = complete ? errors : warnings;   // once every tier is written, these are hard rules
for (const t of techniques) if (!techUse.get(t).length) flag.push(`technique "${t}" is taught nowhere`);
const newMats = materials.filter(m => m.st === 'new');
// A modulator chain may end on the chain material it adds: that material is the reward, not a dead end.
const rewardMats = new Set([...pairs, ...trios].filter(x => (x.reward || {}).type === 'modulator' && Array.isArray(x.steps) && x.steps.length)
  .flatMap(x => (x.steps[x.steps.length - 1].out || []).map(n => byName.get(n)).filter(m => m && m.src.startsWith('chain'))));
const deadEnds = newMats.filter(m => !(uses.get(m) || []).length && !rewardMats.has(m));
const unmade = materials.filter(m => m.src !== 'raw' && m.src !== 'merchant' && !(madeBy.get(m) || []).length);
for (const m of deadEnds) flag.push(`new material "${m.n}" is never used as an input`);
for (const m of unmade) flag.push(`"${m.n}" (${m.src}) is made by no core or path`);

console.log(`${tiers.length} of 45 tiers written in ${files.length} file(s); ${materials.length} materials (${materials.length - pal.materials.length} added)`);
console.log(`techniques taught: ${techniques.filter(t => techUse.get(t).length).length} of 44`);
console.log(`new materials never used as an input yet: ${deadEnds.length}${deadEnds.length ? ' (' + deadEnds.map(m => m.n).join('; ') + ')' : ''}`);
console.log(`made materials no core or path makes yet: ${unmade.length}${unmade.length ? ' (' + unmade.map(m => m.n).join('; ') + ')' : ''}`);
const counts = materials.map(m => [m, (uses.get(m) || []).length]).sort((a, b) => b[1] - a[1]);
console.log('most reused: ' + counts.slice(0, 12).map(([m, n]) => `${m.n} ${n}`).join(', '));
if (verbose) for (const [m, n] of counts) console.log(`  ${n}\t${m.n} (${m.src}, ${m.st})`);
for (const w of warnings) console.log('warning: ' + w);
for (const e of errors) console.log('ERROR: ' + e);
if (errors.length) process.exit(1);
console.log(`Stage 1 ok${pairs.length ? `; ${pairs.length} pair chains ok` : ''}${trios.length ? `; ${trios.length} trio chains ok` : ''}.`);
if (process.argv.includes('--write')) {
  console.error('--write is retired (2026-12-20): the 2026-11-21 professions design is frozen in knowledge/archive/professions/.');
  process.exit(1);
}
process.exit(0);

// --- render knowledge/systems/profession-questlines.md --------------------------------------
const out = path.join(root, 'knowledge', 'systems', 'profession-questlines.md');
const at = new Date().toISOString().replace(/\.\d+Z$/, 'Z');
const tierNames = { 1: 'Foothold', 2: 'Bargain', 3: 'Court', 4: 'Market', 5: 'Muster' };
const cell = s => String(s).replace(/\|/g, '/');
const added = materials.length - pal.materials.length;
const L = [];
L.push('---', 'type: Pack System', 'title: Profession questlines',
  `description: The nine professions' primary questlines on the shared cores (stage 1 of the design set aside on 2026-11-21, see Profession principles): every tier's core, its locked choice between two contrasting paths to the same products with each step's technique, inputs and outputs, the five milestones and the ${st.signatures.length} signature processes. Generated from data files; the pair and trio chains are in Profession crossings.`,
  'tags: [quests, progression, professions, npc]', 'status: draft',
  `generated: { by: claude-code/claude-opus-5-5, at: ${at} }`,
  'files: [../../prototypes/professions/palette.json, ../../prototypes/professions/v2/structure.json, ../../prototypes/professions/v2/check2.js]',
  'sources:',
  '  - id: techniques', '    resource: /systems/processing-techniques.md', '    title: Processing techniques (each technique\'s chain and machine)',
  '  - id: palette', '    resource: /systems/profession-palette.md', '    title: Profession palette (the shared cores and the materials)',
  '---', '', '<!-- Generated by prototypes/professions/v2/check2.js --write. Edit the JSON files, not this file. -->', '');
L.push('# How to read this', '', `Theorycraft for the professions design set aside on 2026-11-21, kept as [Profession principles](/systems/profession-principles.md). Every tier opens with its shared core from the [palette](/systems/profession-palette.md); then the NPC's question picks path A or B, and the other path stays locked until the pack is complete. Both paths make the same products. Each step names its technique (from [processing techniques](/systems/processing-techniques.md), as that concept defines it), its machine, and its inputs and outputs, all palette materials${added ? ` (${added} added by the paths and chains, listed at the end)` : ''}. A path may use any profession's cores and products from earlier tiers, the merchant's goods from tier 2, raw materials and its own tier's core.[^techniques][^palette]`, '');
L.push('# Milestones', '', 'Each needs every profession\'s tier, by either path, and one part from each profession.', '');
for (const ms of st.milestones) {
  L.push(`## ${ms.id} ${ms.name} (after tier ${ms.after}${ms.opens ? `, opens tier ${ms.opens}` : ', the ending'})`, '', `${ms.story} ${ms.how}`, '', '| Profession | Part |', '|---|---|');
  for (const c of codes) L.push(`| ${roles[c]} | ${ms.parts[c]} |`);
  L.push('');
}
L.push('# Primary branches', '');
const steps = p => p.steps.map((s, i) => `| ${i + 1} | ${s.t || '-'} | ${cell(s.m)} | ${cell(s.in.join('; ') || '-')} | ${cell(s.out.join('; '))} | ${cell(s.do)} |`);
for (const c of codes) {
  L.push(`## ${roles[c]}`, '');
  for (let t = 1; t <= 5; t++) {
    const x = tiers.find(y => y.of === c && y.tier === t);
    const core = pal.cores[c].find(k => k.tier === t);
    const products = materials.filter(m => m.src === `${c} T${t}`).map(m => m.n);
    L.push(`### Tier ${t} ${tierNames[t]}: ${x.title}`, '');
    L.push(`**Core:** ${core.machines.join('; ')}${core.technique ? ` (${core.technique})` : ''}. ${core.teaches} **Tier products:** ${products.join('; ') || '-'}.`, '');
    L.push(`*"${x.question}"*`, '');
    for (const side of ['A', 'B']) {
      const p = x[side];
      L.push(`**Path ${side}: ${p.name}.** ${p.tradeoff}`, '', '| # | Technique | Machine | In | Out | What happens |', '|---|---|---|---|---|---|', ...steps(p), '');
    }
  }
  for (const s of st.signatures.filter(s => s.of === c)) {
    L.push(`### Signature process: ${s.name}`, '', `Founded by the tier ${s.core} core: **${s.makes}** from ${s.from}.`, '', '| Tier | Unlocked by | Kind | Add | What changes | New complication |', '|---|---|---|---|---|---|');
    const ladder = [...s.modulators.map(md => ({ tier: md.core, by: 'core (every player)', ...md })),
      ...chainMods.filter(md => md.sig === s.id).map(md => ({ ...md, by: `${md.trio ? 'trio' : 'pair'} chain: ${md.by}` }))].sort((a, b) => a.tier - b.tier);
    for (const md of ladder) L.push(`| ${md.tier} | ${cell(md.by)} | ${md.kind} | ${cell(md.add)} | ${cell(md.changes)} | ${cell(md.complication)} |`);
    L.push('');
  }
}
L.push('# Techniques', '', 'Where each technique is taught: a core (every player), a path, or a pair or trio chain.', '', '| Technique | Where |', '|---|---|');
for (const t of techniques) L.push(`| ${t} | ${cell(techUse.get(t).join('; '))} |`);
L.push('', '# Gases', '', 'Where each [gas](/systems/gases.md) is made (vented as a byproduct) and used, across the paths and the pair and trio chains. "From the quests" marks the five gases this design proposed, which the gas engine has carried since 2026-11-19 (see Gases for their numbers and reactions).', '', '| Gas | Status | Made in | Used in |', '|---|---|---|---|');
for (const m of materials.filter(m => m.f === 'gas')) {
  const made = [...new Set(madeBy.get(m) || [])], used = [...new Set(uses.get(m) || [])];
  L.push(`| ${m.n} | ${m.proposed ? 'from the quests' : 'engine'} | ${cell(made.join('; ') || '-')} | ${cell(used.join('; ') || '-')} |`);
}
L.push('', '# Materials reuse', '', 'How many steps (paths, pair and trio chains) and milestones use each material as an input, most first. A low count for a new material is a candidate to cut or reuse.', '', '| Material | From | Status | Used |', '|---|---|---|---|');
for (const [m, n] of counts) L.push(`| ${cell(m.n)} | ${m.src} | ${m.st}${m.added ? ' (added)' : ''} | ${n} |`);
L.push('', '[^techniques]: [Processing techniques](/systems/processing-techniques.md): the 44 chains.', '[^palette]: [Profession palette](/systems/profession-palette.md): the cores and the materials list.', '');
fs.writeFileSync(out, L.join('\n'), 'utf8');
console.log('Wrote ' + path.relative(root, out));

// --- render knowledge/systems/profession-crossings.md (once all 144 pair chains exist) ----------
if (pairs.length === 144) {
  const outC = path.join(root, 'knowledge', 'systems', 'profession-crossings.md');
  const chainAdds = materials.filter(m => m.src.startsWith('chain'));
  const C = [];
  const allTrios = trios.length === 84;
  const trioFileList = trioFiles.map(f => `../../prototypes/professions/v2/${f}`).join(', ');
  C.push('---', 'type: Pack System', 'title: Profession crossings',
    `description: The nine professions' pair chains on the shared cores (stage 2 of the design set aside on 2026-11-21, see Profession principles): one chain for every pairing in each of tiers 2 to 5 (${pairs.length} in all), each step naming its machine, inputs and outputs and its technique where it uses one, with a filler, frame, gear or modulator as the reward. Generated from data files; ${allTrios ? 'also the 84 trio chains, one for every set of three professions' : 'the trio chains were stage 3'}.`,
    'tags: [quests, progression, professions, npc]', 'status: draft',
    `generated: { by: claude-code/claude-opus-5-5, at: ${at} }`,
    `files: [../../prototypes/professions/v2/pairs-1.json, ../../prototypes/professions/v2/pairs-2.json, ../../prototypes/professions/v2/pairs-3.json, ../../prototypes/professions/v2/pairs-4.json, ${allTrios ? trioFileList + ', ' : ''}../../prototypes/professions/v2/check2.js, ../../prototypes/professions/palette.json]`,
    'sources:',
    '  - id: techniques', '    resource: /systems/processing-techniques.md', '    title: Processing techniques (each technique\'s chain and machine)',
    '  - id: palette', '    resource: /systems/profession-palette.md', '    title: Profession palette (the shared cores and the materials)',
    '---', '', '<!-- Generated by prototypes/professions/v2/check2.js --write. Edit the JSON files, not this file. -->', '');
  C.push('# How to read this', '', `Theorycraft for the professions design set aside on 2026-11-21, kept as [Profession principles](/systems/profession-principles.md); the primary paths and the signature processes these chains modulate are in [Profession questlines](/systems/profession-questlines.md). A tier-n chain may use its own professions' materials up to tier n (two for a pair, three for a trio), any profession's from below n, the merchant's goods, raw materials and its own chain materials (intermediates only it makes, which lock its reward${chainAdds.length ? `; ${chainAdds.length} of them, listed at the end` : ''}). ${allTrios ? 'Pair and trio chains are' : 'Pair chains are'} optional: no milestone or primary tier needs one. Each technique is as [processing techniques](/systems/processing-techniques.md) defines it; materials are from the [palette](/systems/profession-palette.md).[^techniques][^palette]`, '');
  C.push('# Pair matrix', '', '| Pairing | ' + [2, 3, 4, 5].map(t => `T${t} ${tierNames[t]}`).join(' | ') + ' |', '|---|---|---|---|---|');
  const keyOf = x => [...x.pair].sort().join('-');
  for (let i = 0; i < 9; i++) for (let j = i + 1; j < 9; j++) {
    const k = [codes[i], codes[j]].sort().join('-');
    C.push(`| ${roles[codes[i]]} and ${roles[codes[j]]} | ` + [2, 3, 4, 5].map(t => cell((pairs.find(x => keyOf(x) === k && x.tier === t) || {}).name || '')).join(' | ') + ' |');
  }
  C.push('');
  const rw = r => `**${r.type}**: ${cell(r.what)}${r.modulates ? ` (modulates ${st.signatures.find(s => s.id === r.modulates).name}: ${cell(r.changes)}; complication: ${cell(r.complication)})` : ''}`;
  for (const t of [2, 3, 4, 5]) {
    C.push(`# Tier ${t}: ${tierNames[t]}`, '');
    for (const x of pairs.filter(y => y.tier === t)) {
      C.push(`## ${x.name} (${roles[x.pair[0]]} and ${roles[x.pair[1]]})`, '', '| # | By | Technique | Machine | In | Out | What happens |', '|---|---|---|---|---|---|---|');
      x.steps.forEach((s, i) => C.push(`| ${i + 1} | ${roles[s.by] || s.by} | ${s.t || '-'} | ${cell(s.m)} | ${cell(s.in.join('; ') || '-')} | ${cell(s.out.join('; '))} | ${cell(s.do)} |`));
      C.push('', `Reward: ${rw(x.reward)}`, '');
    }
  }
  C.push('# Balance', '', 'Reward types per profession across its 32 pair chains:', '', '| | ' + REWARDS.join(' | ') + ' |', '|---|' + REWARDS.map(() => '---').join('|') + '|');
  for (const c of codes) C.push(`| ${roles[c]} | ` + REWARDS.map(r => pairTally[c][r]).join(' | ') + ' |');
  if (chainAdds.length) {
    C.push('', '# Chain materials', '', '| Material | Tier | Planned uses |', '|---|---|---|');
    for (const m of chainAdds) C.push(`| ${cell(m.n)} | ${m.src.slice(-1)} | ${cell(m.uses)} |`);
  }
  if (trios.length === 84) {
    C.push('', '# Trio chains', '', 'One chain for every set of three professions, in the tier the balanced schedule gives it: every profession is in 7 trios in each of tiers 2 to 5.', '');
    for (const t of [2, 3, 4, 5]) {
      C.push(`## Trios, tier ${t}: ${tierNames[t]}`, '');
      for (const x of trios.filter(y => y.tier === t)) {
        C.push(`### ${x.name} (${x.trio.map(c => roles[c]).join(', ')})`, '', '| # | By | Technique | Machine | In | Out | What happens |', '|---|---|---|---|---|---|---|');
        x.steps.forEach((s, i) => C.push(`| ${i + 1} | ${roles[s.by] || s.by} | ${s.t || '-'} | ${cell(s.m)} | ${cell(s.in.join('; ') || '-')} | ${cell(s.out.join('; '))} | ${cell(s.do)} |`));
        C.push('', `Reward: ${rw(x.reward)}`, '');
      }
    }
    C.push('## Trio balance', '', 'Reward types per profession across its 28 trio chains:', '', '| | ' + REWARDS.join(' | ') + ' |', '|---|' + REWARDS.map(() => '---').join('|') + '|');
    for (const c of codes) C.push(`| ${roles[c]} | ` + REWARDS.map(r => trioTally[c][r]).join(' | ') + ' |');
    C.push('');
  } else {
    C.push('', '# Trio chains', '', 'Not written: they were stage 3 of the design set aside on 2026-11-21. The chains from before stage 1 are kept as an idea bank in `prototypes/professions/trios.json` (git history has their rendered form).', '');
  }
  C.push('[^techniques]: [Processing techniques](/systems/processing-techniques.md): the 44 chains.', '[^palette]: [Profession palette](/systems/profession-palette.md): the cores and the materials list.', '');
  fs.writeFileSync(outC, C.join('\n'), 'utf8');
  console.log('Wrote ' + path.relative(root, outC));
}
