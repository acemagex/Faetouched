#!/usr/bin/env node
// Checks the Faetouched knowledge base for structure, budgets, links, and lifecycle hygiene.
//
// Usage:
//   node tools/check-docs.js                  check live knowledge/ (grandfathered monoliths warn via baseline)
//   node tools/check-docs.js --strict         enforce budgets on every live doc (no baseline exemptions)
//   node tools/check-docs.js --changed        strictly check only git-changed knowledge/ files
//   node tools/check-docs.js --ci             CI mode (skips git-ignored runtime paths such as jars/local dumps)
//   node tools/check-docs.js --json           machine-readable JSON output
//   node tools/check-docs.js --write-baseline record current oversized live docs into tools/check-docs-baseline.json
//
// Rules enforced:
//   1. Valid OKF/YAML frontmatter (no tabs, no block scalars, required title + type/kind + description/summary).
//   2. Concise descriptions: warn > 200 chars, fail > 260 chars (keeps index.md and llms.txt scannable).
//   3. Real byte & line budgets (cures stuffing whole histories onto single lines):
//      - Live concept/guide: warn > 12 KB, fail > 20 KB
//      - Decision (ADR): warn > 6 KB, fail > 10 KB
//      - Status (now.md): fail > 6 KB or > 60 lines
//      - Max single non-table line: warn > 1,200 chars, fail > 2,000 chars
//   4. Valid internal markdown links and `files:` paths.
//   5. Lifecycle hygiene: adopted/rejected proposals should move to knowledge/archive/proposals/.
//   6. Timeline parseability: decisions and archived items carry a parseable date.
//
// Exit code: 0 on pass (warnings allowed), 1 on any error.
'use strict';

const fs = require('fs');
const path = require('path');
const { execFileSync } = require('child_process');

const BOM = String.fromCharCode(0xfeff);
const stripBom = (s) => (s.charCodeAt(0) === 0xfeff ? s.slice(1) : s);

const LIMITS = {
  descWarn: 200,
  descFail: 260,
  docWarnBytes: 12 * 1024,
  docFailBytes: 20 * 1024,
  adrWarnBytes: 6 * 1024,
  adrFailBytes: 10 * 1024,
  nowFailBytes: 6 * 1024,
  nowFailLines: 60,
  lineWarnChars: 1200,
  lineFailChars: 2000,
};

// Runtime/git-ignored prefixes that exist only on a live Prism instance, not in CI or fresh worktrees.
const RUNTIME_ONLY_PREFIXES = [
  'minecraft/mods/',
  'minecraft/local/',
  'reference/source/',
  'reference/vanilla/',
  'reference/sessions/',
  '../libraries/',
  '../../libraries/',
  '../../../../libraries/',
];

function walkMd(dir, out = []) {
  if (!fs.existsSync(dir)) return out;
  for (const e of fs.readdirSync(dir, { withFileTypes: true })) {
    const p = path.join(dir, e.name);
    if (e.isDirectory()) walkMd(p, out);
    else if (e.isFile() && e.name.endsWith('.md')) out.push(p);
  }
  return out;
}

function parseFrontmatter(raw) {
  const text = stripBom(raw).replace(/\r\n/g, '\n');
  const m = /^---\n([\s\S]*?)\n---(?:\n|$)/.exec(text);
  if (!m) return { fmRaw: null, fields: {}, body: text, lintErrors: ['missing YAML frontmatter'] };
  const fmRaw = m[1];
  const body = text.slice(m[0].length);
  const lines = fmRaw.split('\n');
  const lintErrors = [];
  const fields = {};
  let openKey = null;

  for (let i = 0; i < lines.length; i++) {
    const line = lines[i];
    const n = i + 2;
    if (/^\s*$/.test(line) || /^\s*#/.test(line)) continue;
    if (line.includes('\t')) {
      lintErrors.push(`unsupported YAML on line ${n}: tab`);
      continue;
    }
    const km = /^([A-Za-z_][A-Za-z0-9_]*):(.*)$/.exec(line);
    if (km) {
      const key = km[1];
      const val = km[2].trim();
      if (/^[|>][+-]?\d*$/.test(val)) {
        lintErrors.push(`unsupported YAML on line ${n}: block scalar`);
        openKey = key;
        fields[key] = '';
        continue;
      }
      if (val === '') {
        openKey = key;
        fields[key] = [];
      } else {
        openKey = null;
        fields[key] = unquote(val);
      }
      continue;
    }
    if (/^\s+/.test(line) && openKey) {
      if (Array.isArray(fields[openKey])) fields[openKey].push(line.trim());
      continue;
    }
    lintErrors.push(`unsupported YAML on line ${n}`);
  }
  return { fmRaw, fields, body, lintErrors };
}

function unquote(v) {
  if ((v.startsWith('"') && v.endsWith('"')) || (v.startsWith("'") && v.endsWith("'"))) {
    return v.slice(1, -1);
  }
  return v;
}

function parseInlineList(val) {
  if (typeof val !== 'string') return [];
  const m = /^\[([\s\S]*)\]$/.exec(val.trim());
  if (!m) return [];
  return m[1]
    .split(',')
    .map((s) => unquote(s.trim()))
    .filter(Boolean);
}

function isRuntimeOnlyPath(target) {
  const norm = target.replace(/\\/g, '/').replace(/^(\.\/)+/, '');
  if (norm.startsWith('../../../../libraries/') || norm.includes('/libraries/')) return true;
  const stripped = norm.replace(/^(\.\.\/)+/, '');
  return RUNTIME_ONLY_PREFIXES.some((p) => norm.startsWith(p) || stripped.startsWith(p));
}

function stripCodeBlocks(md) {
  let inFence = false;
  const out = [];
  for (const line of md.split('\n')) {
    if (/^\s*(`{3,}|~{3,})/.test(line)) {
      inFence = !inFence;
      out.push('');
      continue;
    }
    if (inFence) {
      out.push('');
      continue;
    }
    // Strip inline code spans so literal examples don't trigger link checks.
    out.push(line.replace(/`[^`]*`/g, ''));
  }
  return out.join('\n');
}

function extractLinks(body) {
  const cleaned = stripCodeBlocks(body);
  const links = [];
  const re = /!?\[[^\]]*\]\(([^)\s]+)(?:\s+"[^"]*")?\)/g;
  let m;
  while ((m = re.exec(cleaned)) !== null) {
    links.push(m[1]);
  }
  return links;
}

function resolveDocLink(href, fileAbs, knowledgeRoot, repoRoot) {
  const clean = href.split('#')[0].split('?')[0];
  if (!clean) return null;
  if (/^(https?:|mailto:|file:|#)/i.test(clean)) return null;
  if (clean.startsWith('/')) {
    return path.join(knowledgeRoot, clean.slice(1));
  }
  return path.resolve(path.dirname(fileAbs), clean);
}

function loadPublicExcludes(root) {
  const p = path.join(root, 'tools', 'public-exclude.json');
  if (!fs.existsSync(p)) return [];
  try {
    const data = JSON.parse(stripBom(fs.readFileSync(p, 'utf8')));
    return Array.isArray(data.excludePaths) ? data.excludePaths : [];
  } catch {
    return [];
  }
}

function loadBaseline(root) {
  const p = path.join(root, 'tools', 'check-docs-baseline.json');
  if (!fs.existsSync(p)) return new Set();
  try {
    const data = JSON.parse(stripBom(fs.readFileSync(p, 'utf8')));
    return new Set(Array.isArray(data.exempt) ? data.exempt : []);
  } catch {
    return new Set();
  }
}

function changedKnowledgeFiles(root) {
  try {
    const out = execFileSync('git', ['-C', root, 'status', '--porcelain'], { encoding: 'utf8' });
    const files = new Set();
    for (const line of out.split(/\r?\n/)) {
      if (!line.trim()) continue;
      const p = line.slice(3).trim().replace(/^"|"$/g, '');
      const finalPath = p.includes(' -> ') ? p.split(' -> ').pop() : p;
      if (finalPath.startsWith('knowledge/') && finalPath.endsWith('.md')) {
        files.add(finalPath.replace(/\\/g, '/'));
      }
    }
    return files;
  } catch {
    return new Set();
  }
}

function checkDocs(root, opts = {}) {
  const knowledgeRoot = path.join(root, 'knowledge');
  const errors = [];
  const warnings = [];
  const oversized = [];
  if (!fs.existsSync(knowledgeRoot)) {
    return { ok: false, errors: ['knowledge/ directory not found'], warnings, oversized, checked: 0 };
  }

  const baseline = opts.strict ? new Set() : loadBaseline(root);
  const publicExcludes = loadPublicExcludes(root);
  const isPublicExcluded = (absTarget) => {
    const r = path.relative(root, absTarget).replace(/\\/g, '/');
    return publicExcludes.some((ex) => r === ex || r.startsWith(ex + '/'));
  };
  const changedSet = opts.changed ? changedKnowledgeFiles(root) : null;
  const allFiles = walkMd(knowledgeRoot).sort();
  let checked = 0;

  for (const abs of allFiles) {
    const rel = path.relative(root, abs).replace(/\\/g, '/');
    const relInK = path.relative(knowledgeRoot, abs).replace(/\\/g, '/');
    const base = path.basename(relInK);
    const inArchive = relInK.startsWith('archive/') || relInK.startsWith('lessons/archive/');
    const isMaintainer = relInK.startsWith('maintainer/');
    const isGeneratedCatalog = relInK.startsWith('reference/') || relInK.startsWith('generated/');
    const isIndex = base === 'index.md';
    const isLog = relInK === 'log.md';
    const isAgentsGuide = base === 'AGENTS.md';

    if (isAgentsGuide) continue;
    if (changedSet && !changedSet.has(rel)) continue;
    checked++;

    const raw = fs.readFileSync(abs, 'utf8');
    const bytes = Buffer.byteLength(raw, 'utf8');
    const normText = stripBom(raw).replace(/\r\n/g, '\n');
    const lines = normText.split('\n');
    const { fields, body, lintErrors } = parseFrontmatter(raw);

    // 1. Archive & index files have lighter rules (only root knowledge/index.md carries okf_version frontmatter).
    if (isIndex || isLog) {
      if (relInK === 'index.md' && !/^---\n/.test(normText)) {
        errors.push(`${rel}: missing frontmatter`);
      }
      continue;
    }

    if (inArchive) {
      // Cold storage: only validate YAML syntax if frontmatter is present.
      if (/^---\n/.test(normText)) {
        for (const e of lintErrors) warnings.push(`${rel}: ${e}`);
      }
      continue;
    }

    // 2. Frontmatter validity & required fields on live docs.
    for (const e of lintErrors) errors.push(`${rel}: ${e}`);
    const docType = fields.type || fields.kind || '';
    const title = fields.title || '';
    const desc = fields.summary || fields.description || '';
    if (!docType) errors.push(`${rel}: frontmatter missing type or kind`);
    if (!title) errors.push(`${rel}: frontmatter missing title`);
    if (!desc && !isGeneratedCatalog) warnings.push(`${rel}: frontmatter missing summary/description`);

    const isExempt = !opts.changed && baseline.has(rel);

    // 3. Description / summary length.
    if (desc.length > LIMITS.descFail) {
      const msg = `${rel}: summary/description is ${desc.length} chars (limit ${LIMITS.descFail}); keep to 1 concise sentence`;
      if (isExempt) warnings.push(`[baseline] ${msg}`);
      else errors.push(msg);
      oversized.push(rel);
    } else if (desc.length > LIMITS.descWarn) {
      warnings.push(`${rel}: summary/description is ${desc.length} chars (aim for <= ${LIMITS.descWarn})`);
    }

    // 4. Byte & line budgets (skips auto-generated catalogs and reserve/lessons special files).
    const isNow = relInK === 'now.md';
    const isAdr = relInK.startsWith('decisions/');
    const isSpecialRoot = ['backlog.md', 'lessons.md', 'lessons-archive.md', 'reserve.md', 'reserve-archive.md', 'ideas.md'].includes(relInK);

    if (isNow) {
      if (bytes > LIMITS.nowFailBytes) {
        const msg = `${rel}: ${Math.round(bytes / 1024 * 10) / 10} KB exceeds now.md limit (${LIMITS.nowFailBytes / 1024} KB)`;
        if (isExempt) warnings.push(`[baseline] ${msg}`);
        else errors.push(msg);
        oversized.push(rel);
      }
      if (lines.length > LIMITS.nowFailLines) {
        const msg = `${rel}: ${lines.length} lines exceeds now.md limit (${LIMITS.nowFailLines} lines)`;
        if (isExempt) warnings.push(`[baseline] ${msg}`);
        else errors.push(msg);
      }
    } else if (!isGeneratedCatalog && !isSpecialRoot) {
      const isLexicon = docType === 'lexicon';
      const failLimit = isAdr ? LIMITS.adrFailBytes : isLexicon ? 24 * 1024 : LIMITS.docFailBytes;
      const warnLimit = isAdr ? LIMITS.adrWarnBytes : isLexicon ? 20 * 1024 : LIMITS.docWarnBytes;
      if (bytes > failLimit) {
        const msg = `${rel}: ${(bytes / 1024).toFixed(1)} KB exceeds ${(failLimit / 1024)} KB budget (split into modular pages or move history to archive/)`;
        if (isExempt) warnings.push(`[baseline] ${msg}`);
        else errors.push(msg);
        oversized.push(rel);
      } else if (bytes > warnLimit) {
        warnings.push(`${rel}: ${(bytes / 1024).toFixed(1)} KB approaching ${(failLimit / 1024)} KB budget`);
      }
    }

    // 5. Max line length (catches single-line paragraph stuffing; ignores markdown table rows & generated catalogs).
    if (!isGeneratedCatalog && !isSpecialRoot) {
      let maxLine = 0;
      let maxLineNo = 0;
      const bodyLines = body.split('\n');
      for (let i = 0; i < bodyLines.length; i++) {
        const l = bodyLines[i];
        if (/^\s*\|/.test(l)) continue; // markdown table row
        if (l.length > maxLine) {
          maxLine = l.length;
          maxLineNo = i + 1;
        }
      }
      if (maxLine > LIMITS.lineFailChars) {
        const msg = `${rel}: body line ${maxLineNo} is ${maxLine} chars (limit ${LIMITS.lineFailChars}); break up dense paragraphs`;
        if (isExempt) warnings.push(`[baseline] ${msg}`);
        else errors.push(msg);
        oversized.push(rel);
      } else if (maxLine > LIMITS.lineWarnChars) {
        warnings.push(`${rel}: body line ${maxLineNo} is ${maxLine} chars (aim for <= ${LIMITS.lineWarnChars})`);
      }
    }

    // 6. Lifecycle check: adopted/rejected proposals should move out of active proposals/.
    if (relInK.startsWith('proposals/')) {
      const verdict = (fields.verdict || '').toLowerCase();
      if (verdict === 'adopted' || verdict === 'rejected') {
        const msg = `${rel}: proposal has verdict "${verdict}" — fold into live spec and move to knowledge/archive/proposals/`;
        if (isExempt) warnings.push(`[baseline] ${msg}`);
        else warnings.push(msg);
      }
    }

    // 7. Timeline parseability for decisions: require either `date:`, `updated:`, or `generated:` timestamp.
    if (isAdr) {
      const hasDate = Boolean(fields.date || fields.updated || (typeof fields.generated === 'string' && /\d{4}-\d{2}-\d{2}/.test(fields.generated)));
      if (!hasDate) {
        warnings.push(`${rel}: decision missing parseable date/updated/generated timestamp for timeline`);
      }
    }

    // 8. Link & `files:` existence checks.
    if (!isMaintainer) {
      for (const href of extractLinks(body)) {
        if (isRuntimeOnlyPath(href)) {
          if (!opts.ci) {
            const target = resolveDocLink(href, abs, knowledgeRoot, root);
            if (target && !fs.existsSync(target)) {
              warnings.push(`${rel}: runtime link not present in this checkout: ${href}`);
            }
          }
          continue;
        }
        const target = resolveDocLink(href, abs, knowledgeRoot, root);
        if (target && !fs.existsSync(target)) {
          errors.push(`${rel}: broken link -> ${href}`);
        }
      }

      for (const fEntry of parseInlineList(fields.files)) {
        if (isRuntimeOnlyPath(fEntry)) continue;
        const target = path.resolve(path.dirname(abs), fEntry);
        if (!fs.existsSync(target) && !isPublicExcluded(target)) {
          errors.push(`${rel}: files entry not found -> ${fEntry}`);
        }
      }
    }
  }

  return {
    ok: errors.length === 0,
    checked,
    errors,
    warnings,
    oversized: [...new Set(oversized)].sort(),
  };
}

function main() {
  const args = process.argv.slice(2);
  const root = path.resolve(__dirname, '..');
  const opts = {
    strict: args.includes('--strict'),
    changed: args.includes('--changed'),
    ci: args.includes('--ci') || process.env.CI === 'true',
    json: args.includes('--json'),
    writeBaseline: args.includes('--write-baseline'),
  };

  if (opts.writeBaseline) {
    const res = checkDocs(root, { strict: true, ci: true });
    const outPath = path.join(root, 'tools', 'check-docs-baseline.json');
    const payload = {
      note: 'Legacy oversized docs grandfathered during the Wave 3 refactor. Any new or edited doc is checked strictly; remove entries as each monolith is split.',
      updated: new Date().toISOString().slice(0, 10),
      exempt: res.oversized,
    };
    fs.writeFileSync(outPath, JSON.stringify(payload, null, 2) + '\n', 'utf8');
    console.log(`check-docs: wrote ${res.oversized.length} grandfathered path(s) to tools/check-docs-baseline.json`);
    return;
  }

  const res = checkDocs(root, opts);
  if (opts.json) {
    console.log(JSON.stringify(res, null, 2));
  } else {
    for (const w of res.warnings) console.log(`warning: ${w}`);
    for (const e of res.errors) console.error(`ERROR: ${e}`);
    console.log(`check-docs: ${res.checked} files checked, ${res.errors.length} error(s), ${res.warnings.length} warning(s)${res.ok ? ' — OK' : ' — FAILED'}`);
  }
  process.exit(res.ok ? 0 : 1);
}

module.exports = { checkDocs, parseFrontmatter, LIMITS };
if (require.main === module) main();
