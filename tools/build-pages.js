#!/usr/bin/env node
// Builds the static GitHub Pages Knowledge Portal for Faetouched (zero external npm dependencies).
//
// Features:
//   - Clean dark/light responsive documentation site covering knowledge/, suite/*/docs/, COMMANDS.md, README.md, CONTRIBUTING.md
//   - Instant client-side search across all pages and headings
//   - Interactive Decision & Change Timeline page (/timeline.html) powered by knowledge/timeline.json
//   - Serves /llms.txt, /timeline.json, and raw .md copies for external AI agents
//
// Usage:
//   node tools/build-pages.js --out _site [--repo acemagex/Faetouched]
'use strict';

const fs = require('fs');
const path = require('path');
const { parseFrontmatter } = require('./check-docs');
const { SUITE_MODS } = require('./suite');

const ROOT = path.resolve(__dirname, '..');
const stripBom = (s) => (s.charCodeAt(0) === 0xfeff ? s.slice(1) : s);

function escHtml(s) {
  return String(s).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
}

function walkMd(dir, out = []) {
  if (!fs.existsSync(dir)) return out;
  for (const e of fs.readdirSync(dir, { withFileTypes: true })) {
    if (e.name === 'node_modules' || e.name === 'build' || e.name === '.gradle') continue;
    const p = path.join(dir, e.name);
    if (e.isDirectory()) walkMd(p, out);
    else if (e.isFile() && e.name.endsWith('.md')) out.push(p);
  }
  return out;
}

// Lightweight, deterministic Markdown -> HTML renderer (headings, fenced code, tables, lists, blockquotes, inline formatting).
function renderMarkdown(md, currentHtmlRel) {
  const lines = stripBom(md).replace(/\r\n/g, '\n').split('\n');
  const html = [];
  let inCode = false;
  let codeLang = '';
  let codeBuf = [];
  let inList = false;
  let inTable = false;
  let tableHeaderDone = false;

  const closeList = () => { if (inList) { html.push('</ul>'); inList = false; } };
  const closeTable = () => { if (inTable) { html.push('</tbody></table></div>'); inTable = false; tableHeaderDone = false; } };

  const rewriteHref = (href) => {
    if (/^(https?:|mailto:|#)/i.test(href)) return href;
    const [rawPath, hash] = href.split('#');
    let target = rawPath;
    if (target.startsWith('/')) {
      // Bundle-relative knowledge link -> compute relative from currentHtmlRel
      const fromDir = path.posix.dirname(currentHtmlRel);
      const dest = 'knowledge/' + target.slice(1);
      target = path.posix.relative(fromDir, dest);
    }
    if (target.endsWith('.md')) target = target.slice(0, -3) + '.html';
    else if (target.endsWith('/')) target = target + 'index.html';
    return target + (hash ? '#' + hash : '');
  };

  const inline = (txt) => {
    const codeSpans = [];
    let s = txt.replace(/`([^`]+)`/g, (_, c) => {
      codeSpans.push(`<code>${escHtml(c)}</code>`);
      return `\u0000CODE${codeSpans.length - 1}\u0000`;
    });
    s = escHtml(s);
    s = s.replace(/\[([^\]]+)\]\(([^)\s]+)(?:\s+&quot;[^&]*&quot;)?\)/g, (_, label, href) => {
      const cleanHref = href.replace(/&amp;/g, '&');
      return `<a href="${escHtml(rewriteHref(cleanHref))}">${label}</a>`;
    });
    s = s.replace(/\*\*([^*]+)\*\*/g, '<strong>$1</strong>');
    s = s.replace(/(^|[\s(])\*([^*]+)\*(?=[\s).,;!?]|$)/g, '$1<em>$2</em>');
    s = s.replace(/\u0000CODE(\d+)\u0000/g, (_, idx) => codeSpans[Number(idx)]);
    return s;
  };

  for (let i = 0; i < lines.length; i++) {
    const line = lines[i];
    if (/^\s*```/.test(line)) {
      closeList();
      closeTable();
      if (!inCode) {
        inCode = true;
        codeLang = line.replace(/^\s*```/, '').trim();
        codeBuf = [];
      } else {
        html.push(`<pre><code class="lang-${escHtml(codeLang)}">${escHtml(codeBuf.join('\n'))}</code></pre>`);
        inCode = false;
      }
      continue;
    }
    if (inCode) { codeBuf.push(line); continue; }
    if (/^\s*<!--.*-->\s*$/.test(line)) continue;
    if (/^\s*$/.test(line)) { closeList(); closeTable(); continue; }

    // Heading
    const hm = /^(#{1,6})\s+(.+)$/.exec(line);
    if (hm) {
      closeList();
      closeTable();
      const lvl = hm[1].length;
      const id = hm[2].toLowerCase().replace(/[^a-z0-9]+/g, '-').replace(/^-|-$/g, '');
      html.push(`<h${lvl} id="${escHtml(id)}">${inline(hm[2])}</h${lvl}>`);
      continue;
    }

    // Horizontal rule
    if (/^---+$/.test(line.trim())) { closeList(); closeTable(); html.push('<hr>'); continue; }

    // Table
    if (/^\|.*\|$/.test(line.trim())) {
      closeList();
      const cells = line.trim().slice(1, -1).split('|').map((c) => c.trim());
      if (!inTable) {
        inTable = true;
        tableHeaderDone = false;
        html.push('<div class="table-wrap"><table><thead><tr>' + cells.map((c) => `<th>${inline(c)}</th>`).join('') + '</tr></thead><tbody>');
      } else if (!tableHeaderDone && cells.every((c) => /^:?-{2,}:?$/.test(c))) {
        tableHeaderDone = true;
      } else {
        html.push('<tr>' + cells.map((c) => `<td>${inline(c)}</td>`).join('') + '</tr>');
      }
      continue;
    }
    closeTable();

    // Blockquote
    if (/^>\s?/.test(line)) {
      closeList();
      html.push(`<blockquote><p>${inline(line.replace(/^>\s?/, ''))}</p></blockquote>`);
      continue;
    }

    // List item
    const lm = /^\s*(?:[-*+]|\d+\.)\s+(.+)$/.exec(line);
    if (lm) {
      if (!inList) { html.push('<ul>'); inList = true; }
      html.push(`<li>${inline(lm[1])}</li>`);
      continue;
    }
    closeList();

    html.push(`<p>${inline(line)}</p>`);
  }
  closeList();
  closeTable();
  if (inCode) html.push(`<pre><code>${escHtml(codeBuf.join('\n'))}</code></pre>`);
  return html.join('\n');
}

const CSS = `
:root { --bg:#0d1117; --surface:#161b22; --border:#30363d; --text:#e6edf3; --muted:#8b949e; --accent:#7ee787; --link:#58a6ff; --code:#1f242c; }
@media (prefers-color-scheme: light) { :root { --bg:#ffffff; --surface:#f6f8fa; --border:#d0d7de; --text:#1f2328; --muted:#656d76; --accent:#1a7f37; --link:#0969da; --code:#eff1f3; } }
* { box-sizing: border-box; }
body { margin:0; font-family: system-ui, -apple-system, Segoe UI, Roboto, sans-serif; background:var(--bg); color:var(--text); line-height:1.65; }
.layout { display:grid; grid-template-columns:270px 1fr; min-height:100vh; }
nav { background:var(--surface); border-right:1px solid var(--border); padding:20px 16px; position:sticky; top:0; height:100vh; overflow-y:auto; }
nav h1 { font-size:1.15rem; margin:0 0 6px; }
nav .sub { font-size:0.82rem; color:var(--muted); margin-bottom:14px; }
nav input { width:100%; padding:8px 10px; border-radius:6px; border:1px solid var(--border); background:var(--bg); color:var(--text); margin-bottom:14px; }
nav .group { margin:14px 0 6px; font-size:0.75rem; text-transform:uppercase; letter-spacing:.06em; color:var(--muted); font-weight:600; }
nav a { display:block; padding:4px 8px; border-radius:5px; color:var(--text); text-decoration:none; font-size:0.9rem; }
nav a:hover, nav a.active { background:var(--code); color:var(--link); }
main { max-width:920px; width:100%; padding:36px 42px; }
a { color:var(--link); text-decoration:none; }
a:hover { text-decoration:underline; }
code { background:var(--code); padding:2px 5px; border-radius:4px; font-size:0.88em; font-family: ui-monospace, SFMono-Regular, Consolas, monospace; }
pre { background:var(--surface); border:1px solid var(--border); border-radius:8px; padding:14px 16px; overflow-x:auto; }
pre code { background:none; padding:0; }
blockquote { border-left:3px solid var(--accent); margin:16px 0; padding:6px 14px; background:var(--surface); border-radius:0 6px 6px 0; }
.table-wrap { overflow-x:auto; margin:16px 0; }
table { border-collapse:collapse; width:100%; font-size:0.9rem; }
th, td { border:1px solid var(--border); padding:8px 10px; text-align:left; }
th { background:var(--surface); }
.meta { display:flex; flex-wrap:wrap; gap:8px; margin:0 0 18px; font-size:0.82rem; color:var(--muted); }
.pill { background:var(--surface); border:1px solid var(--border); padding:2px 8px; border-radius:999px; }
.card { background:var(--surface); border:1px solid var(--border); border-radius:8px; padding:14px 16px; margin-bottom:12px; }
.filters { display:flex; flex-wrap:wrap; gap:8px; margin-bottom:18px; }
.filters button { background:var(--surface); color:var(--text); border:1px solid var(--border); padding:6px 12px; border-radius:6px; cursor:pointer; }
.filters button.on { border-color:var(--link); color:var(--link); }
#search-results { display:none; margin-bottom:18px; }
@media (max-width: 820px) { .layout { grid-template-columns:1fr; } nav { position:static; height:auto; border-right:0; border-bottom:1px solid var(--border); } main { padding:20px; } }
`;

function layoutHtml({ title, rootPrefix, bodyHtml, rawMdRel, repo, metaPills = [] }) {
  const rp = rootPrefix;
  const nav = `
    <h1><a href="${rp}index.html">Faetouched</a></h1>
    <div class="sub">Open-Book Docs &amp; Mod Suite</div>
    <input id="q" type="search" placeholder="Search docs &amp; mods..." autocomplete="off">
    <div id="search-results"></div>
    <div class="group">Hub</div>
    <a href="${rp}index.html">Home &amp; Quick Start</a>
    <a href="${rp}timeline.html">Decision &amp; Change Timeline</a>
    <a href="${rp}CONTRIBUTING.html">Contributing</a>
    <a href="${rp}COMMANDS.html">Commands Reference</a>
    <a href="${rp}AGENTS.html">AI Agent Guide</a>
    <a href="${rp}llms.txt">llms.txt (Raw Index)</a>
    <a href="https://github.com/acemagex/faetouched-testpack" target="_blank" rel="noopener">Install Tester Pack (Prism) ↗</a>
    <a href="https://github.com/${repo}/issues" target="_blank" rel="noopener">GitHub Issues &amp; Board ↗</a>
    <div class="group">Knowledge</div>
    <a href="${rp}knowledge/now.html">Current Focus</a>
    <a href="${rp}knowledge/vision/index.html">Vision &amp; Pillars</a>
    <a href="${rp}knowledge/gameplay/index.html">Gameplay &amp; Systems</a>
    <a href="${rp}knowledge/world/index.html">World Domain</a>
    <a href="${rp}knowledge/decisions/index.html">Decisions (ADRs)</a>
    <a href="${rp}knowledge/lessons/index.html">Lessons</a>
    <a href="${rp}knowledge/technical/index.html">Technical &amp; APIs</a>
    <a href="${rp}knowledge/technical/mods/index.html">Curated Mods</a>
    <a href="${rp}knowledge/generated/mod-catalog.html">Full Mod Catalog</a>
    <a href="${rp}knowledge/playbooks/index.html">Playbooks &amp; Guides</a>
    <a href="${rp}knowledge/archive/index.html">Archive (History)</a>
    <div class="group">Systems Suite &amp; Fixes</div>
    <a href="${rp}suite/README.html">Suite Overview</a>
    ${SUITE_MODS.map((m) => `<a href="${rp}suite/${m.id}/README.html">${escHtml(m.name)}</a>`).join('\n    ')}
    <a href="${rp}fixes/README.html">Faetouched Fixes</a>
  `;

  const pillsHtml = metaPills.length
    ? `<div class="meta">${metaPills.map((p) => `<span class="pill">${escHtml(p)}</span>`).join('')}${rawMdRel ? `<a class="pill" href="${rp}${rawMdRel}">Raw .md</a>` : ''}</div>`
    : (rawMdRel ? `<div class="meta"><a class="pill" href="${rp}${rawMdRel}">Raw .md</a></div>` : '');

  return `<!doctype html>
<html lang="en">
<head>
  <meta charset="utf-8">
  <meta name="viewport" content="width=device-width,initial-scale=1">
  <title>${escHtml(title)} — Faetouched</title>
  <style>${CSS}</style>
</head>
<body>
  <div class="layout">
    <nav>${nav}</nav>
    <main>
      ${pillsHtml}
      ${bodyHtml}
    </main>
  </div>
  <script>
    (function(){
      var idx = null, q = document.getElementById('q'), box = document.getElementById('search-results');
      q.addEventListener('input', function(){
        var term = q.value.trim().toLowerCase();
        if (!term) { box.style.display = 'none'; box.innerHTML = ''; return; }
        var run = function(items) {
          var hits = items.filter(function(it){
            return (it.title + ' ' + it.summary + ' ' + it.path).toLowerCase().indexOf(term) >= 0;
          }).slice(0, 14);
          box.style.display = 'block';
          box.innerHTML = hits.length
            ? hits.map(function(h){ return '<a href="${rp}' + h.url + '"><strong>' + h.title + '</strong><br><small style="color:var(--muted)">' + h.path + '</small></a>'; }).join('')
            : '<div style="font-size:.85rem;color:var(--muted);padding:4px 8px">No matches</div>';
        };
        if (idx) run(idx);
        else fetch('${rp}search-index.json').then(function(r){ return r.json(); }).then(function(d){ idx = d; run(d); });
      });
    })();
  </script>
</body>
</html>`;
}

function timelinePageHtml(repo) {
  const body = `
    <h1>Decision &amp; Change Timeline</h1>
    <p>Every architectural decision, active proposal, archived proposal, and system milestone indexed from <code>knowledge/timeline.json</code>.</p>
    <div class="filters" id="filters">
      <button class="on" data-cat="all">All</button>
      <button data-cat="decision">Decisions (ADRs)</button>
      <button data-cat="vision">Vision</button>
      <button data-cat="gameplay">Gameplay &amp; Systems</button>
      <button data-cat="world">World Domain</button>
      <button data-cat="proposal-archived">Archived Proposals</button>
      <button data-cat="decision-archived">Archived Decisions</button>
    </div>
    <div id="tl-list">Loading timeline...</div>
    <script>
      fetch('timeline.json').then(function(r){ return r.json(); }).then(function(data){
        var cur = 'all', list = document.getElementById('tl-list');
        function draw() {
          var rows = data.entries.filter(function(e){ return cur === 'all' || e.category === cur; });
          list.innerHTML = rows.map(function(e){
            var url = e.path.replace(/\\.md$/, '.html');
            var badges = [e.date || 'undated', e.category, e.status, e.verdict ? 'verdict: ' + e.verdict : ''].filter(Boolean);
            return '<div class="card"><div class="meta">' + badges.map(function(b){ return '<span class="pill">' + b + '</span>'; }).join('') + '</div><strong><a href="' + url + '">' + e.title + '</a></strong><p style="margin:6px 0 0;color:var(--muted)">' + (e.summary || '') + '</p></div>';
          }).join('');
        }
        document.querySelectorAll('#filters button').forEach(function(btn){
          btn.addEventListener('click', function(){
            document.querySelectorAll('#filters button').forEach(function(b){ b.classList.remove('on'); });
            btn.classList.add('on');
            cur = btn.getAttribute('data-cat');
            draw();
          });
        });
        draw();
      });
    </script>
  `;
  return layoutHtml({ title: 'Decision & Change Timeline', rootPrefix: '', bodyHtml: body, rawMdRel: 'timeline.json', repo });
}

function build(outDir, repo) {
  fs.rmSync(outDir, { recursive: true, force: true });
  fs.mkdirSync(outDir, { recursive: true });
  // Prevent GitHub Pages Jekyll from ignoring files/folders starting with underscore.
  fs.writeFileSync(path.join(outDir, '.nojekyll'), '', 'utf8');

  const rootDocs = ['README.md', 'CONTRIBUTING.md', 'COMMANDS.md', 'AGENTS.md', 'SECURITY.md']
    .map((f) => path.join(ROOT, f))
    .filter((f) => fs.existsSync(f));
  const kDocs = walkMd(path.join(ROOT, 'knowledge')).filter((f) => {
    const rel = path.relative(ROOT, f).replace(/\\/g, '/');
    return !rel.startsWith('knowledge/maintainer/');
  });
  const suiteDocs = walkMd(path.join(ROOT, 'suite')).filter((f) => {
    const rel = path.relative(ROOT, f).replace(/\\/g, '/');
    return !rel.startsWith('suite/archive/');
  });
  const fixesDocs = walkMd(path.join(ROOT, 'fixes'));

  // Completeness guard: every active suite mod and Faetouched Fixes must have both README.md and docs/index.md.
  const missingCustomDocs = [];
  for (const m of SUITE_MODS) {
    if (m.notInstalled) continue;
    for (const rel of [`suite/${m.id}/README.md`, `suite/${m.id}/docs/index.md`]) {
      if (!fs.existsSync(path.join(ROOT, rel))) missingCustomDocs.push(rel);
    }
  }
  for (const rel of ['fixes/README.md', 'fixes/docs/index.md']) {
    if (!fs.existsSync(path.join(ROOT, rel))) missingCustomDocs.push(rel);
  }
  if (missingCustomDocs.length) {
    throw new Error(`build-pages: missing required custom mod docs -> ${missingCustomDocs.join(', ')}`);
  }

  const allMd = [...rootDocs, ...kDocs, ...suiteDocs, ...fixesDocs];
  const searchIndex = [];

  for (const abs of allMd) {
    const rel = path.relative(ROOT, abs).replace(/\\/g, '/');
    const htmlRel = rel === 'README.md' ? 'index.html' : rel.replace(/\.md$/, '.html');
    const raw = fs.readFileSync(abs, 'utf8');
    const { fields, body } = /^---\r?\n/.test(stripBom(raw)) ? parseFrontmatter(raw) : { fields: {}, body: raw };
    const title = fields.title || (rel === 'README.md' ? 'Home' : path.basename(rel, '.md'));
    const summary = fields.summary || fields.description || '';

    const depth = htmlRel.split('/').length - 1;
    const rootPrefix = '../'.repeat(depth);
    const metaPills = [fields.type || fields.kind, fields.status, fields.date || fields.updated, fields.verdict ? `verdict: ${fields.verdict}` : ''].filter(Boolean);
    const bodyHtml = renderMarkdown(body, htmlRel);
    const pageHtml = layoutHtml({ title, rootPrefix, bodyHtml, rawMdRel: rel, repo, metaPills });

    const outHtmlAbs = path.join(outDir, htmlRel);
    fs.mkdirSync(path.dirname(outHtmlAbs), { recursive: true });
    fs.writeFileSync(outHtmlAbs, pageHtml, 'utf8');

    // Mirror raw markdown for external AI agents browsing the Pages site.
    const outMdAbs = path.join(outDir, rel);
    fs.mkdirSync(path.dirname(outMdAbs), { recursive: true });
    fs.writeFileSync(outMdAbs, raw, 'utf8');

    searchIndex.push({ title, summary: summary.slice(0, 180), path: rel, url: htmlRel });
  }

  // Copy llms.txt & timeline.json to site root + render interactive timeline page.
  for (const [srcRel, dstRel] of [['llms.txt', 'llms.txt'], ['knowledge/timeline.json', 'timeline.json']]) {
    const src = path.join(ROOT, srcRel);
    if (fs.existsSync(src)) fs.copyFileSync(src, path.join(outDir, dstRel));
  }
  fs.writeFileSync(path.join(outDir, 'timeline.html'), timelinePageHtml(repo), 'utf8');
  fs.writeFileSync(path.join(outDir, 'search-index.json'), JSON.stringify(searchIndex), 'utf8');

  console.log(`build-pages: generated ${allMd.length} HTML + raw .md pages + timeline.html + llms.txt in ${outDir}`);
}

function main() {
  const args = process.argv.slice(2);
  const oi = args.indexOf('--out');
  const ri = args.indexOf('--repo');
  const outDir = path.resolve(ROOT, oi >= 0 ? args[oi + 1] : '_site');
  const repo = ri >= 0 ? args[ri + 1] : 'acemagex/Faetouched';
  build(outDir, repo);
}

if (require.main === module) main();
