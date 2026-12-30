#!/usr/bin/env node
// check-knowledge-v2: Strict validator for bounded-fractal v2 knowledge docs.
// Enforces uniform 6-field frontmatter, kind-based byte budgets (0 grandfathered),
// max depth <= 3, mandatory folder index.md coverage, valid links/depends_on/relates_to,
// live covers: globs, zero deprecated live docs, and standalone suite/ purity.
'use strict';
const fs = require('node:fs');
const path = require('node:path');
const { spawnSync } = require('node:child_process');

const VALID_KINDS = new Set(['router', 'spec', 'decision', 'reference', 'guide', 'proposal', 'lexicon', 'generated']);
const VALID_STATUS = new Set(['active', 'draft']);
const BUDGETS_KB = {
  router: { warn: 4, fail: 6 },
  decision: { warn: 5, fail: 6.5 },
  spec: { warn: 12, fail: 16 },
  reference: { warn: 12, fail: 16 },
  guide: { warn: 12, fail: 16 },
  proposal: { warn: 12, fail: 16 },
  lexicon: { warn: 20, fail: 24 },
  generated: { warn: 100, fail: 250 },
};
const EVERY_SESSION_KB = 28; // the lesson files that CLAUDE.md loads into every session, together (the author, 2026-12-30)
const MAX_FM_LINES = 24; // covers + depends_on + relates_to lists stay compact; blocks 40-75L citation walls
const MAX_SUMMARY_CHARS = 165;
const MAX_LINE_CHARS = 2000;
const MAX_DIR_DEPTH = 3; // directories below knowledge/ (e.g. world/creatures/leshy = 3)
const FORBIDDEN_SUITE_RE = /\b(faetouched|leshy)\b/i;

const toPosix = (p) => p.split(path.sep).join('/');

function parseFrontmatter(raw) {
  const m = raw.match(/^---\r?\n([\s\S]*?)\r?\n---\r?\n?/);
  if (!m) return { fm: null, fmLines: 0, body: raw };
  const lines = m[1].split(/\r?\n/);
  const fm = {};
  let currentListKey = null;
  for (const line of lines) {
    if (!line.trim() || line.trim().startsWith('#')) continue;
    const item = line.match(/^\s+-\s+(.*)$/);
    if (item && currentListKey) {
      fm[currentListKey].push(item[1].replace(/^["']|["']$/g, '').trim());
      continue;
    }
    const kv = line.match(/^([a-zA-Z0-9_-]+):\s*(.*)$/);
    if (kv) {
      const key = kv[1];
      const val = kv[2].trim();
      if (!val) {
        fm[key] = [];
        currentListKey = key;
      } else {
        fm[key] = val.replace(/^["']|["']$/g, '').trim();
        currentListKey = null;
      }
    }
  }
  return { fm, fmLines: lines.length, body: raw.slice(m[0].length) };
}

function globToRegex(glob) {
  let out = '^';
  for (let i = 0; i < glob.length; i++) {
    const ch = glob[i];
    if (ch === '*' && glob[i + 1] === '*') {
      if (glob[i + 2] === '/') { out += '(?:.*/)?'; i += 2; }
      else { out += '.*'; i += 1; }
    } else if (ch === '*') {
      out += '[^/]*';
    } else if (ch === '?') {
      out += '[^/]';
    } else if (/[.+^${}()|[\]\\]/.test(ch)) {
      out += '\\' + ch;
    } else {
      out += ch;
    }
  }
  return new RegExp(out + '$');
}

function listRepoFiles(root) {
  const skip = new Set(['.git', 'node_modules', '.gradle', 'build', 'saves', 'logs', 'crash-reports']);
  const out = [];
  function walk(dir) {
    for (const e of fs.readdirSync(dir, { withFileTypes: true })) {
      if (skip.has(e.name) || (dir === root && e.name === 'local')) continue; // local/temp: the tools' own (tools/temp.js)
      const p = path.join(dir, e.name);
      if (e.isDirectory()) walk(p);
      else out.push(toPosix(path.relative(root, p)));
    }
  }
  walk(root);
  return out;
}

function collectScopeFiles(root, targets) {
  const files = [];
  const dirs = new Set();
  for (const t of targets) {
    const abs = path.join(root, t);
    if (!fs.existsSync(abs)) continue;
    const st = fs.statSync(abs);
    if (st.isFile() && abs.endsWith('.md')) {
      files.push(toPosix(path.relative(root, abs)));
    } else if (st.isDirectory()) {
      const walk = (d) => {
        dirs.add(toPosix(path.relative(root, d)));
        for (const e of fs.readdirSync(d, { withFileTypes: true })) {
          const p = path.join(d, e.name);
          if (e.isDirectory()) walk(p);
          else if (e.name.endsWith('.md')) files.push(toPosix(path.relative(root, p)));
        }
      };
      walk(abs);
    }
  }
  return { files: [...new Set(files)].sort(), dirs: [...dirs].sort() };
}

function extractLinks(body) {
  // Strip fenced code blocks first
  const cleaned = body.replace(/```[\s\S]*?```/g, '');
  const links = [];
  const re = /\[[^\]]*\]\(([^)]+)\)/g;
  let m;
  while ((m = re.exec(cleaned)) !== null) {
    const raw = m[1].trim();
    if (!raw || /^(https?:|mailto:|#)/i.test(raw)) continue;
    const target = raw.split('#')[0].split('?')[0].trim();
    if (target) links.push(target);
  }
  return links;
}

// The lesson files that every session loads, as CLAUDE.md names them ("@knowledge/lessons/x.md"), so a fourth one counts too.
function everySessionLessons(root) {
  const p = path.join(root, 'CLAUDE.md');
  return fs.existsSync(p) ? [...fs.readFileSync(p, 'utf8').matchAll(/^@(knowledge\/lessons\/\S+\.md)\s*$/gm)].map((m) => m[1]) : [];
}

// Were they over the cap before this change already? Then it only warns: who found them so need not shorten them first.
// Once a change has brought them under it, the next one that goes over fails. Not to be told from git: false.
function lessonsWereOver(root) {
  const git = (...a) => spawnSync('git', ['-C', root, ...a], { encoding: 'utf8', windowsHide: true });
  const base = process.env.GITHUB_ACTIONS ? 'HEAD^1' : git('merge-base', 'refs/remotes/origin/main', 'HEAD').stdout.trim();
  if (!base) return false;
  const sizes = everySessionLessons(root).map((f) => Number(git('cat-file', '-s', `${base}:${f}`).stdout) || 0);
  return sizes.reduce((a, b) => a + b, 0) > EVERY_SESSION_KB * 1024;
}

function validateV2({ root, targets, legacyForbidden = [], wereOver = lessonsWereOver }) {
  const errors = [];
  const warnings = [];
  const stats = { files: 0, dirs: 0, totalBytes: 0, coversMatched: 0, byKind: {} };
  const { files, dirs } = collectScopeFiles(root, targets);
  const allRepoFiles = listRepoFiles(root);
  const repoSet = new Set(allRepoFiles);

  stats.files = files.length;
  stats.dirs = dirs.length;

  // 1. Check forbidden legacy duplicates
  for (const leg of legacyForbidden) {
    if (fs.existsSync(path.join(root, leg))) {
      errors.push(`duplicate legacy file still live: ${leg}`);
    }
  }

  const lessons = everySessionLessons(root).filter((f) => fs.existsSync(path.join(root, f)));
  const lessonsKb = lessons.reduce((sum, f) => sum + fs.statSync(path.join(root, f)).size, 0) / 1024;
  if (lessonsKb > EVERY_SESSION_KB) {
    (wereOver(root) ? warnings : errors).push(`${lessons.map((f) => path.basename(f)).join(' + ')}: ${lessonsKb.toFixed(1)} KB together, over the ${EVERY_SESSION_KB} KB for lessons that every session loads (move one to the page of its area: knowledge/lessons/index.md)`);
  }

  const parsed = new Map();

  // 2. Validate every file
  for (const rel of files) {
    const abs = path.join(root, rel);
    const raw = fs.readFileSync(abs, 'utf8');
    const bytes = Buffer.byteLength(raw, 'utf8');
    const kb = bytes / 1024;
    stats.totalBytes += bytes;

    const { fm, fmLines, body } = parseFrontmatter(raw);
    parsed.set(rel, { fm, body, bytes });

    if (!fm) {
      errors.push(`${rel}: missing YAML frontmatter`);
      continue;
    }

    if (fmLines > MAX_FM_LINES) {
      errors.push(`${rel}: frontmatter has ${fmLines} lines (max ${MAX_FM_LINES}; move sources to ## Sources footer)`);
    }
    if (fm.sources !== undefined) {
      errors.push(`${rel}: forbidden YAML 'sources:' wall in frontmatter (use ## Sources footer instead)`);
    }
    for (const req of ['title', 'summary', 'kind', 'status', 'updated']) {
      if (!fm[req] || typeof fm[req] !== 'string') {
        errors.push(`${rel}: missing required frontmatter field '${req}'`);
      }
    }
    if (fm.summary && fm.summary.length > MAX_SUMMARY_CHARS) {
      errors.push(`${rel}: summary is ${fm.summary.length} chars (max ${MAX_SUMMARY_CHARS})`);
    }
    if (fm.kind && !VALID_KINDS.has(fm.kind)) {
      errors.push(`${rel}: invalid kind '${fm.kind}'`);
    }
    if (fm.status && !VALID_STATUS.has(fm.status)) {
      errors.push(`${rel}: invalid live status '${fm.status}' (deprecated/superseded docs must move to archive/)`);
    }
    if (fm.updated && !/^\d{4}-\d{2}-\d{2}$/.test(fm.updated)) {
      errors.push(`${rel}: updated must be YYYY-MM-DD (got '${fm.updated}')`);
    }

    // Budget check
    const budget = BUDGETS_KB[fm.kind] || BUDGETS_KB.spec;
    stats.byKind[fm.kind] = (stats.byKind[fm.kind] || 0) + 1;
    if (kb > budget.fail) {
      errors.push(`${rel}: ${kb.toFixed(1)} KB exceeds ${fm.kind} hard cap (${budget.fail} KB)`);
    } else if (kb > budget.warn) {
      warnings.push(`${rel}: ${kb.toFixed(1)} KB above ${fm.kind} warn threshold (${budget.warn} KB)`);
    }

    // Single-line stuffing check
    const bodyLines = body.split(/\r?\n/);
    bodyLines.forEach((l, i) => {
      if (l.length > MAX_LINE_CHARS) {
        errors.push(`${rel}: body line ${i + 1} is ${l.length} chars (max ${MAX_LINE_CHARS})`);
      }
    });

    // Nesting depth check for knowledge/
    if (rel.startsWith('knowledge/')) {
      const dirParts = path.posix.dirname(rel).split('/').slice(1); // strip 'knowledge'
      if (dirParts.length > MAX_DIR_DEPTH) {
        errors.push(`${rel}: directory depth ${dirParts.length} exceeds max ${MAX_DIR_DEPTH} (${dirParts.join('/')})`);
      }
    }

    // Standalone suite/ purity check (individual mod folders suite/<mod>/**; root suite/README.md & suite/AGENTS.md exempt)
    if (/^suite\/[^/]+\//.test(rel)) {
      const m = raw.match(FORBIDDEN_SUITE_RE);
      if (m) errors.push(`${rel}: standalone suite doc leaks pack-specific term '${m[0]}'`);
    }

    // Link integrity check
    for (const target of extractLinks(body)) {
      const resolved = target.startsWith('/')
        ? path.posix.normalize('knowledge' + target)
        : path.posix.normalize(path.posix.join(path.posix.dirname(rel), target));
      if (!fs.existsSync(path.join(root, resolved))) {
        errors.push(`${rel}: broken link -> ${target} (resolved: ${resolved})`);
      }
    }

    // depends_on / relates_to check
    for (const field of ['depends_on', 'relates_to']) {
      if (Array.isArray(fm[field])) {
        for (const dep of fm[field]) {
          if (!fs.existsSync(path.join(root, dep))) {
            errors.push(`${rel}: broken ${field} -> ${dep}`);
          }
        }
      }
    }

    // covers: glob check
    if (Array.isArray(fm.covers)) {
      for (const glob of fm.covers) {
        const re = globToRegex(glob);
        const hits = allRepoFiles.filter((f) => re.test(f));
        if (!hits.length) {
          errors.push(`${rel}: covers glob matches 0 files -> ${glob}`);
        } else {
          stats.coversMatched += hits.length;
        }
      }
    }
  }

  // 3. Mandatory router index.md check in every scoped directory
  for (const dir of dirs) {
    const idxRel = path.posix.join(dir, 'index.md');
    if (!parsed.has(idxRel)) {
      errors.push(`${dir}/: missing mandatory router index.md`);
      continue;
    }
    const idx = parsed.get(idxRel);
    if (idx.fm && idx.fm.kind !== 'router') {
      errors.push(`${idxRel}: directory index.md must have kind: router (got '${idx.fm.kind}')`);
    }
    const idxLinks = new Set(extractLinks(idx.body).map((t) => path.posix.normalize(path.posix.join(dir, t))));
    const absDir = path.join(root, dir);
    for (const e of fs.readdirSync(absDir, { withFileTypes: true })) {
      if (e.name === 'index.md') continue;
      if (e.isFile() && e.name.endsWith('.md')) {
        const child = path.posix.join(dir, e.name);
        if (!idxLinks.has(child)) {
          errors.push(`${idxRel}: router omits child file '${e.name}'`);
        }
      } else if (e.isDirectory()) {
        const subIdx = path.posix.join(dir, e.name, 'index.md');
        if (fs.existsSync(path.join(root, subIdx)) && !idxLinks.has(subIdx)) {
          errors.push(`${idxRel}: router omits child folder '${e.name}/index.md'`);
        }
      }
    }
  }

  // 4. Standalone purity check on individual suite/<mod>/README.md files too
  const suiteRoot = path.join(root, 'suite');
  if (fs.existsSync(suiteRoot)) {
    for (const e of fs.readdirSync(suiteRoot, { withFileTypes: true })) {
      if (!e.isDirectory() || e.name === 'archive' || e.name.startsWith('.')) continue;
      const readmeRel = `suite/${e.name}/README.md`;
      const readmeAbs = path.join(root, readmeRel);
      if (fs.existsSync(readmeAbs)) {
        const raw = fs.readFileSync(readmeAbs, 'utf8');
        const m = raw.match(FORBIDDEN_SUITE_RE);
        if (m) errors.push(`${readmeRel}: standalone suite README leaks pack-specific term '${m[0]}'`);
      }
    }
  }

  return { ok: errors.length === 0, errors, warnings, stats };
}

const DEFAULT_PILOT_TARGETS = [
  'knowledge/vision',
  'knowledge/gameplay',
  'knowledge/world',
  'knowledge/technical',
  'knowledge/generated',
  'knowledge/guides',
  'knowledge/maintainer',
  'knowledge/decisions',
  'knowledge/lessons',
  'fixes/docs',
  'suite/heddle/docs',
  'suite/qualia/docs',
  'suite/knack/docs',
  'suite/stint/docs',
  'suite/cantrip/docs',
  'suite/lode/docs',
  'suite/trellis/docs',
  'suite/tendon/docs',
];

const DEFAULT_LEGACY_FORBIDDEN = [
  'knowledge/systems/worldgen.md',
  'knowledge/proposals/worldgen-tuning.md',
  'knowledge/proposals/fae-glades.md',
  'knowledge/proposals/nether-end-twilight-uses.md',
  'knowledge/apis/structure-placement.md',
  'knowledge/systems/leshy.md',
  'knowledge/systems/mobs.md',
  'knowledge/proposals/custom-mobs.md',
  'knowledge/mods/tendon.md',
  'knowledge/proposals/fae-creatures.md',
  'knowledge/proposals/fae-places.md',
  'knowledge/lessons.md',
  'knowledge/lessons-archive.md',
  'knowledge/mods/heddle.md',
  'knowledge/mods/qualia.md',
  'knowledge/mods/knack.md',
  'knowledge/mods/stint.md',
  'knowledge/mods/cantrip.md',
  'knowledge/mods/lode.md',
  'knowledge/mods/trellis.md',
  'knowledge/mods/faetouched_fixes.md',
  'knowledge/playbooks/faetouched-fixes.md',
  'knowledge/apis/suite-first-vein-stint.md',
  'knowledge/apis/suite-garden.md',
  'knowledge/design/vision.md',
  'knowledge/systems/contracts.md',
  'knowledge/systems/factories.md',
  'knowledge/systems/gases.md',
  'knowledge/systems/materials.md',
  'knowledge/systems/merchant.md',
  'knowledge/systems/processing-techniques.md',
  'knowledge/systems/profession-palette.md',
  'knowledge/systems/profession-principles.md',
  'knowledge/systems/professions.md',
  'knowledge/systems/stock-demand.md',
  'knowledge/proposals/branching-plotline.md',
  'knowledge/proposals/builder-track.md',
  'knowledge/proposals/exclusive-choices.md',
  'knowledge/proposals/gas-mod.md',
  'knowledge/proposals/progression-gating.md',
  'knowledge/proposals/recipe-pipeline.md',
  'knowledge/proposals/stock-demand-market.md',
  'knowledge/proposals/story-delivery.md',
  'knowledge/proposals/suite-magic.md',
  'knowledge/proposals/systems-suite.md',
  'knowledge/proposals/systems-suite-components.md',
  'knowledge/proposals/systems-suite-gameplan.md',
  'knowledge/proposals/textiles.md',
  'knowledge/apis/kubejs-hooks.md',
  'knowledge/apis/mbd2-file-format.md',
  'knowledge/apis/mbd2-machines.md',
  'knowledge/apis/mbd2-kinetic.md',
  'knowledge/apis/recipe-types.md',
  'knowledge/apis/create-heat-js.md',
  'knowledge/apis/mmr-structures.md',
  'knowledge/apis/suite-heddle.md',
  'knowledge/apis/suite-qualia.md',
  'knowledge/apis/suite-knack.md',
  'knowledge/apis/suite-stint.md',
  'knowledge/apis/suite-cantrip.md',
  'knowledge/apis/suite-lode.md',
  'knowledge/apis/suite-trellis.md',
  'knowledge/apis/suite-tendon.md',
  'knowledge/mods/index.md',
  'knowledge/mods/createbetterfps.md',
  'knowledge/mods/curios.md',
  'knowledge/mods/do_a_barrel_roll.md',
  'knowledge/mods/farmersdelight.md',
  'knowledge/mods/icarus.md',
  'knowledge/mods/jade.md',
  'knowledge/mods/waystones.md',
  'knowledge/reference/mod-catalog.md',
  'knowledge/playbooks/index.md',
  'knowledge/playbooks/blockbench.md',
  'knowledge/playbooks/cascadeur.md',
  'knowledge/playbooks/custom-npcs.md',
  'knowledge/playbooks/git-basics.md',
  'knowledge/playbooks/mod-concepts.md',
  'knowledge/playbooks/mod-scout.md',
  'knowledge/playbooks/pack-visualizer.md',
  'knowledge/playbooks/refresh-reference.md',
  'knowledge/playbooks/structure-dev.md',
  'knowledge/playbooks/test-pack.md',
  'knowledge/playbooks/tester-pack.md',
  'knowledge/playbooks/testing-loop.md',
  'knowledge/maintainer/suite-plan-session.md',
  'knowledge/maintainer/task-branches.md',
];

if (require.main === module) {
  const root = path.resolve(__dirname, '..');
  const res = validateV2({ root, targets: DEFAULT_PILOT_TARGETS, legacyForbidden: DEFAULT_LEGACY_FORBIDDEN });
  console.log(`check-knowledge-v2: scanned ${res.stats.files} docs across ${res.stats.dirs} folders (${(res.stats.totalBytes / 1024).toFixed(1)} KB total, ${res.stats.coversMatched} code files bound by covers:)`);
  console.log('  by kind:', JSON.stringify(res.stats.byKind));
  if (res.warnings.length) {
    console.log(`  warnings (${res.warnings.length}):`);
    for (const w of res.warnings) console.log('    WARN:', w);
  }
  if (res.errors.length) {
    console.error(`  ERRORS (${res.errors.length}):`);
    for (const e of res.errors) console.error('    FAIL:', e);
    process.exit(1);
  }
  console.log('check-knowledge-v2: PASS (0 errors, 0 grandfathered)');
}

module.exports = {
  validateV2,
  parseFrontmatter,
  globToRegex,
  collectScopeFiles,
  listRepoFiles,
  DEFAULT_PILOT_TARGETS,
  DEFAULT_LEGACY_FORBIDDEN,
};
