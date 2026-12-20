#!/usr/bin/env node
// Builds the comparison page for one profession's two NPC candidates (B-072):
//   node npc-compare.js <subject> <out folder>
// Reads %USERPROFILE%\blockbench-bench\runs\npc-<subject>-a and -b (out/<subject>.bbmodel,
// out/<subject>.png, out/notes.md) and the four views render-views.js saved in renders\, checks
// the brief's hard rules from each model, runs tools/bbmodel-uv-check.js on each texture, and
// writes <out folder>/index.html with the reference and every image copied beside it, ready to
// publish as an artifact. Exit 1 if a candidate is missing its files or renders.
'use strict';
const fs = require('fs');
const path = require('path');
const os = require('os');
const { spawnSync } = require('child_process');

const [subject, outDir] = process.argv.slice(2);
if (!subject || !outDir || !/^[a-z_]+$/.test(subject)) { console.error('usage: node npc-compare.js <subject> <out folder>'); process.exit(2); }
const repo = path.resolve(__dirname, '..', '..');
const bench = path.join(os.homedir(), 'blockbench-bench');
const VIEWS = ['front', 'back', 'side', 'three_quarter'];
const NAMES = { alchemist: 'Alchemist', artificer: 'Artificer', cultivator: 'Cultivator', enchanter: 'Enchanter', mason: 'Mason', metallurgist: 'Metallurgist', prospector: 'Prospector', smith: 'Smith' };
const name = NAMES[subject] || subject;
const BOM = new RegExp('^' + String.fromCharCode(0xfeff));
const readJson = (p) => JSON.parse(fs.readFileSync(p, 'utf8').replace(BOM, ''));
const esc = (s) => String(s).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
const isInt = (v) => Math.abs(v - Math.round(v)) < 1e-6;

fs.mkdirSync(path.join(outDir, 'img'), { recursive: true });

// The hard rules from npc-brief.md, checked from the saved project.
function check(model, runDir) {
  const groups = model.groups || [];
  const byUuid = new Map(groups.map((g) => [g.uuid, g]));
  const elements = model.elements || [];
  const required = ['head', 'body', 'left_arm', 'right_arm', 'left_leg', 'right_leg'].concat(subject === 'artificer' ? ['left_wing', 'right_wing'] : []);
  const top = (model.outliner || []).map((n) => (typeof n === 'string' ? { loose: n } : byUuid.get(n.uuid) || { loose: n.uuid }));
  const topNames = top.filter((t) => t.name).map((t) => t.name);
  const named = (n) => groups.find((g) => g.name === n);
  const rules = [];
  const add = (ok, text, detail = '') => rules.push({ ok, text, detail });
  const missing = required.filter((b) => !named(b));
  add(!missing.length, 'Required bones present', missing.length ? `missing: ${missing.join(', ')}` : required.join(', '));
  const notTop = required.filter((b) => named(b) && !topNames.includes(b));
  add(!notTop.length, 'Required bones at the top level', notTop.join(', '));
  const la = named('left_arm'), ra = named('right_arm');
  add(!!la && !!ra && la.origin[0] < 0 && ra.origin[0] > 0, 'Character\'s left at -X', la && ra ? `left_arm x ${la.origin[0]}, right_arm x ${ra.origin[0]}` : '');
  const turned = groups.filter((g) => (g.rotation || [0, 0, 0]).some((r) => Math.abs(r) > 1e-6));
  add(!turned.length, 'Every bone rotation 0', turned.map((g) => g.name).join(', '));
  const badRot = elements.filter((e) => (e.rotation || [0, 0, 0]).some((r) => !isInt(r / 22.5)));
  add(!badRot.length, 'Cube turns in 22.5° steps', badRot.map((e) => e.name).join(', '));
  const offGrid = elements.filter((e) => [...e.from, ...e.to].some((v) => !isInt(v)));
  add(!offGrid.length, 'Whole-pixel cubes', offGrid.map((e) => e.name).join(', '));
  const unnamed = elements.filter((e) => !e.name || /^cube(\s|$|\d)/i.test(e.name));
  add(!unnamed.length, 'Every cube named', unnamed.length ? `${unnamed.length} unnamed` : '');
  const loose = top.filter((t) => t.loose);
  add(!loose.length, 'Every cube inside a group', loose.length ? `${loose.length} loose` : '');
  const tex = model.textures || [];
  const out = path.join(runDir, 'out').toLowerCase();
  const embedded = tex.some((t) => String(t.source || '').startsWith('data:'));
  const outside = tex.filter((t) => !String(t.path || '').toLowerCase().startsWith(out));
  add(tex.length === 1 && !embedded && !outside.length, 'One texture, linked inside out/', `${tex.length} texture(s)${embedded ? ', embedded' : ''}${outside.length ? ', linked outside out/' : ''}`);
  add(model.ai_used === true, 'Marked ai_used', String(model.ai_agents || ''));
  const ys = elements.flatMap((e) => [e.from[1], e.to[1]]);
  const stats = {
    height: ys.length ? Math.max(...ys) - Math.min(...ys) : 0,
    ground: ys.length ? Math.min(...ys) : 0,
    cubes: elements.length,
    bones: groups.length,
    sheet: model.resolution ? `${model.resolution.width} x ${model.resolution.height}` : '?',
  };
  return { rules, stats };
}

function uvCheck(modelPath, texPath) {
  const r = spawnSync(process.execPath, [path.join(repo, 'tools', 'bbmodel-uv-check.js'), modelPath, texPath], { encoding: 'utf8' });
  const text = (r.stdout || '') + (r.stderr || '');
  const count = (label) => { const m = text.match(new RegExp(label + '[^:]*:\\s*(\\d+)')); return m ? Number(m[1]) : null; };
  return { stray: count('stray pixels'), holes: count('holes'), status: r.status };
}

let failed = 0;
const cands = [];
for (const k of ['a', 'b']) {
  const id = `npc-${subject}-${k}`;
  const runDir = path.join(bench, 'runs', id);
  const modelPath = path.join(runDir, 'out', `${subject}.bbmodel`);
  const texPath = path.join(runDir, 'out', `${subject}.png`);
  if (!fs.existsSync(modelPath)) { console.error(`${id}: no ${modelPath}`); failed++; continue; }
  const model = readJson(modelPath);
  const { rules, stats } = check(model, runDir);
  const uv = uvCheck(modelPath, texPath);
  rules.push({ ok: uv.stray === 0 && uv.holes === 0, text: 'Texture clean (no stray paint, no holes)', detail: `stray ${uv.stray ?? '?'}, holes ${uv.holes ?? '?'}` });
  const views = [];
  for (const v of VIEWS) {
    const src = path.join(bench, 'renders', `${id}-${v}.png`);
    if (!fs.existsSync(src)) { console.error(`${id}: no render ${src}`); failed++; continue; }
    fs.copyFileSync(src, path.join(outDir, 'img', `${k}-${v}.png`));
    views.push(v);
  }
  fs.copyFileSync(texPath, path.join(outDir, 'img', `${k}-texture.png`));
  const notesPath = path.join(runDir, 'out', 'notes.md');
  const notes = fs.existsSync(notesPath) ? fs.readFileSync(notesPath, 'utf8') : '(no notes.md)';
  let minutes = '';
  for (const f of ['result.json', 'result-resume.json']) {
    const p = path.join(runDir, f);
    if (fs.existsSync(p)) { const r = readJson(p); if (r.minutes != null) minutes += (minutes ? ' + ' : '') + r.minutes; }
  }
  cands.push({ k, id, rules, stats, views, notes, minutes, structureTop: (model.outliner || []).length });
  console.log(`${id}: ${stats.height} px, ${stats.cubes} cubes, ${stats.bones} bones; rules ${rules.filter((r) => r.ok).length}/${rules.length}`);
}

const refFile = fs.readdirSync(path.join(repo, 'art', 'blockbench', 'npcs', 'reference')).find((f) => path.parse(f).name === subject);
if (refFile) fs.copyFileSync(path.join(repo, 'art', 'blockbench', 'npcs', 'reference', refFile), path.join(outDir, 'img', `reference${path.extname(refFile)}`));
else { console.error(`no reference picture for ${subject}`); failed++; }

const viewLabel = { front: 'Front', back: 'Back', side: 'Side', three_quarter: 'Three-quarter' };
const candHtml = cands.map((c) => `
  <section class="cand" aria-labelledby="h-${c.k}">
    <header class="cand-head">
      <h2 id="h-${c.k}">Candidate ${c.k.toUpperCase()}</h2>
      <dl class="stats">
        <div><dt>Height</dt><dd>${c.stats.height} px</dd></div>
        <div><dt>Cubes</dt><dd>${c.stats.cubes}</dd></div>
        <div><dt>Bones</dt><dd>${c.stats.bones}</dd></div>
        <div><dt>Sheet</dt><dd>${esc(c.stats.sheet)}</dd></div>
      </dl>
    </header>
    <div class="views">
      ${c.views.map((v) => `<figure><img src="img/${c.k}-${v}.png" alt="Candidate ${c.k.toUpperCase()}, ${viewLabel[v].toLowerCase()} view" loading="lazy"><figcaption>${viewLabel[v]}</figcaption></figure>`).join('\n      ')}
    </div>
    <details class="rules">
      <summary>${c.rules.every((r) => r.ok) ? 'Every hard rule met' : `${c.rules.filter((r) => !r.ok).length} hard rule(s) broken`} <span class="muted">(${c.rules.filter((r) => r.ok).length} of ${c.rules.length})</span></summary>
      <ul>${c.rules.map((r) => `<li class="${r.ok ? 'ok' : 'bad'}"><span class="mark">${r.ok ? 'met' : 'broken'}</span> ${esc(r.text)}${r.detail ? ` <span class="muted">${esc(r.detail)}</span>` : ''}</li>`).join('')}</ul>
    </details>
    <details class="tex">
      <summary>Texture sheet <span class="muted">(placeholder paint)</span></summary>
      <img class="sheet" src="img/${c.k}-texture.png" alt="Candidate ${c.k.toUpperCase()} texture sheet">
    </details>
    <details class="notes">
      <summary>The run's own notes</summary>
      <pre>${esc(c.notes)}</pre>
    </details>
  </section>`).join('\n');

const html = `<title>${esc(name)} Candidates</title>
<meta name="claude:viewport-fit-sides" content="cover">
<link rel="preconnect" href="https://fonts.googleapis.com">
<link rel="stylesheet" href="https://fonts.googleapis.com/css2?family=Pixelify+Sans:wght@500;700&family=Atkinson+Hyperlegible:wght@400;700&display=swap">
<style>
/* Layout: the reference on the left as the anchor, the two candidates side by side, four views each on a shared stage tone. */
:root {
  --bg: #f3f1ec; --panel: #fbfaf7; --fg: #23211d; --muted: #6d675d; --line: #d9d4c8;
  --stage: #c9d3c2; --accent: #8a5a2b; --ok: #3d7a3d; --bad: #b23a2a;
  --display: "Pixelify Sans", "Courier New", monospace; --body: "Atkinson Hyperlegible", system-ui, sans-serif;
}
@media (prefers-color-scheme: dark) { :root:not([data-theme="light"]) { --bg: #1b1a17; --panel: #24221e; --fg: #ece8df; --muted: #a39d91; --line: #3a372f; --stage: #3d4a3a; --accent: #d79a5c; --ok: #7cc47c; --bad: #ef7d6b; color-scheme: dark } }
:root[data-theme="dark"] { --bg: #1b1a17; --panel: #24221e; --fg: #ece8df; --muted: #a39d91; --line: #3a372f; --stage: #3d4a3a; --accent: #d79a5c; --ok: #7cc47c; --bad: #ef7d6b; color-scheme: dark }
body { background: var(--bg); color: var(--fg); font: 15px/1.5 var(--body); }
.wrap { max-width: 1400px; margin: 0 auto; padding-block: 24px 48px; padding-left: max(16px, env(safe-area-inset-left, 0px)); padding-right: max(16px, env(safe-area-inset-right, 0px)); display: grid; gap: 20px; }
h1 { font: 700 2rem/1.1 var(--display); margin: 0; letter-spacing: .01em; text-wrap: balance; }
h2 { font: 700 1.3rem/1.2 var(--display); margin: 0; }
.lede { margin: 6px 0 0; color: var(--muted); max-width: 70ch; }
.grid { display: grid; grid-template-columns: minmax(220px, 1fr) 2fr 2fr; gap: 16px; align-items: start; }
@media (max-width: 1100px) { .grid { grid-template-columns: 1fr 1fr; } .ref { grid-column: 1 / -1; } }
@media (max-width: 700px) { .grid { grid-template-columns: 1fr; } }
.ref, .cand { background: var(--panel); border: 1px solid var(--line); border-radius: 6px; padding: 14px; display: grid; gap: 12px; min-width: 0; }
.ref img { width: 100%; border-radius: 4px; display: block; }
.label { font: 600 .75rem/1 var(--body); text-transform: uppercase; letter-spacing: .08em; color: var(--muted); }
.cand-head { display: grid; gap: 8px; }
.stats { display: flex; flex-wrap: wrap; gap: 6px 18px; margin: 0; }
.stats div { display: grid; }
.stats dt { font-size: .72rem; text-transform: uppercase; letter-spacing: .08em; color: var(--muted); }
.stats dd { margin: 0; font-weight: 700; font-variant-numeric: tabular-nums; }
.views { display: grid; grid-template-columns: 1fr 1fr; gap: 8px; }
figure { margin: 0; display: grid; gap: 4px; }
figure img { width: 100%; aspect-ratio: 1; background: var(--stage); border-radius: 4px; image-rendering: pixelated; display: block; }
figcaption { font-size: .8rem; color: var(--muted); }
details { border-top: 1px solid var(--line); padding-top: 8px; }
summary { cursor: pointer; font-weight: 700; }
summary:focus-visible { outline: 2px solid var(--accent); outline-offset: 2px; }
.muted { color: var(--muted); font-weight: 400; }
.rules ul { list-style: none; padding: 0; margin: 8px 0 0; display: grid; gap: 4px; font-size: .9rem; }
.mark { display: inline-block; min-width: 4.2em; font-size: .72rem; text-transform: uppercase; letter-spacing: .06em; font-weight: 700; }
.ok .mark { color: var(--ok); } .bad .mark { color: var(--bad); }
.sheet { width: 100%; max-width: 512px; image-rendering: pixelated; background: repeating-conic-gradient(var(--line) 0 25%, transparent 0 50%) 0 0 / 16px 16px; margin-top: 8px; display: block; }
pre { white-space: pre-wrap; word-break: break-word; font-size: .82rem; max-height: 420px; overflow: auto; background: var(--bg); padding: 10px; border-radius: 4px; margin: 8px 0 0; }
</style>
<div class="wrap">
  <header>
    <h1>${esc(name)} candidates</h1>
    <p class="lede">Two takes on the ${esc(name)} from the same Midjourney reference and brief, each a Gemini Neon xhigh run with no other cast model to copy. Same cameras and scale for both; a player is 32 px tall. Textures are placeholders. Pick one, or name what to take from the other.</p>
  </header>
  <div class="grid">
    <section class="ref" aria-label="Reference">
      <span class="label">Reference</span>
      ${refFile ? `<img src="img/reference${path.extname(refFile)}" alt="The ${esc(name)}'s Midjourney reference picture">` : '<p>No reference found.</p>'}
    </section>
    ${candHtml}
  </div>
</div>
`;
fs.writeFileSync(path.join(outDir, 'index.html'), html);
console.log(`wrote ${path.join(outDir, 'index.html')}`);
process.exit(failed ? 1 : 0);
