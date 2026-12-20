// Builds the gas dossier: for every gas, each quest step (paths, pairs, trios) that makes or takes it,
// plus rewards that mention it. Run from the Faetouched repo root: node <this> > dossier.md
const fs = require('fs');
const V = 'prototypes/professions/v2/';
const pal = JSON.parse(fs.readFileSync('prototypes/professions/palette.json', 'utf8'));
const engine = ['steam', 'hydrogen', 'glimmermist', 'bog miasma', 'carbon dioxide', 'chlorine', 'condensate'];
const proposed = pal.materials.filter(m => m.f === 'gas').map(m => m.n);
const gases = [...engine, ...proposed.filter(g => !engine.includes(g))];
const T = { 1: 'Foothold', 2: 'Bargain', 3: 'Court', 4: 'Market', 5: 'Muster' };
const rows = [], rewards = [];
for (const f of fs.readdirSync(V).filter(f => /^(primaries|pairs|trios)-.*\.json$/.test(f)).sort()) {
  const d = JSON.parse(fs.readFileSync(V + f, 'utf8'));
  for (const t of d.tiers || []) for (const k of ['A', 'B']) {
    t[k].steps.forEach((s, i) => rows.push({ where: `${t.of} tier ${t.tier} path ${k}, "${t[k].name}" step ${i + 1}`, s }));
    rewards.push({ where: `${t.of} tier ${t.tier} path ${k} tradeoff`, text: t[k].tradeoff });
  }
  for (const p of [...(d.pairs || []), ...(d.trios || [])]) {
    const who = (p.pair || p.trio).join('-');
    p.steps.forEach((s, i) => rows.push({ where: `${who} tier ${p.tier} (${p.pair ? 'pair' : 'trio'}), "${p.name}" step ${i + 1}`, s }));
    const r = p.reward || {};
    rewards.push({ where: `${who} tier ${p.tier} "${p.name}" reward (${r.type})`, text: [r.what, r.changes, r.complication].filter(Boolean).join(' | ') });
  }
}
const out = ['# Gases in the profession quests', '', `Generated ${new Date().toISOString().slice(0, 16)}Z from prototypes/professions/v2/ (paths, pairs, trios) and palette.json. Tiers: ${Object.entries(T).map(([k, v]) => k + ' ' + v).join(', ')}.`, ''];
for (const g of gases) {
  const pm = pal.materials.find(m => m.n === g);
  const made = rows.filter(r => r.s.out.includes(g)), taken = rows.filter(r => r.s.in.includes(g));
  const alias = { 'carbon dioxide': ['blackdamp', 'afterdamp'], 'bog miasma': ['rot gas', 'marsh gas'] }[g] || [];
  const re = new RegExp('\\b(' + [g, ...alias].join('|') + ')\\b', 'i');
  const told = rows.filter(r => !r.s.out.includes(g) && !r.s.in.includes(g) && re.test(r.s.do + ' ' + r.s.m));
  const rw = rewards.filter(r => re.test(r.text || ''));
  out.push(`## ${g} (${engine.includes(g) ? 'in the engine' : 'proposed by the quests, in the engine since 2026-11-19'})`, '');
  if (alias.length) out.push(`Also called: ${alias.join(', ')}.`, '');
  if (pm && pm.uses) out.push(`Palette: ${pm.uses}`, '');
  out.push(`Made in ${made.length} steps, taken in by ${taken.length}, mentioned in ${told.length} more steps and ${rw.length} rewards or tradeoffs.`, '');
  const line = r => `- ${r.where}: **${r.s.m}** | in: ${r.s.in.join(', ') || '-'} | out: ${r.s.out.join(', ')} | ${r.s.do}`;
  if (made.length) out.push('### Made', '', ...made.map(line), '');
  if (taken.length) out.push('### Taken in', '', ...taken.map(line), '');
  if (told.length) out.push('### Mentioned', '', ...told.map(line), '');
  if (rw.length) out.push('### Rewards and tradeoffs', '', ...rw.map(r => `- ${r.where}: ${r.text}`), '');
}
process.stdout.write(out.join('\n') + '\n');
