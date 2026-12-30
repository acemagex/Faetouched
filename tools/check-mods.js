#!/usr/bin/env node
// Cross-platform mod manifest, dependency, testpack-tier, and Prism index verifier.
// Ports the remaining local checks from legacy tools/check-knowledge.ps1 and
// retired tools/check-mod-coverage.ps1 into Node.js for Windows, macOS, and Linux CI.
//
// Usage:
//   node tools/check-mods.js            standard check (errors on missing deps/tiers and on a mod that is off without a reason; warns on untracked .pw.toml, sources lag & what our own mods are built against)
//   node tools/check-mods.js --ci       CI mode (skips local untracked-file check)
//   node tools/check-mods.js --strict   promote warnings to errors
//   node tools/check-mods.js --json     structured JSON output
//
// Exit code: 0 on pass, 1 on any error.
'use strict';

const fs = require('node:fs');
const path = require('node:path');
const { execFileSync } = require('node:child_process');

const stripBom = (s) => (s.charCodeAt(0) === 0xfeff ? s.slice(1) : s);

const PLATFORM_IDS = new Set([
  'minecraft', 'neoforge', 'forge', 'fml', 'javafml',
  'lowcodefml', 'java', 'fabricloader', 'fabric-loader',
]);
const VALID_TIERS = new Set(['light', 'test', 'full']);

function parseCsvLine(line) {
  const out = [];
  let cur = '';
  let q = false;
  for (let i = 0; i < line.length; i++) {
    const ch = line[i];
    if (q) {
      if (ch === '"' && line[i + 1] === '"') { cur += '"'; i++; }
      else if (ch === '"') q = false;
      else cur += ch;
    } else if (ch === '"') q = true;
    else if (ch === ',') { out.push(cur); cur = ''; }
    else cur += ch;
  }
  out.push(cur);
  return out;
}

function parseModlist(csvText) {
  const lines = stripBom(csvText).split(/\r?\n/).filter((l) => l.trim());
  if (lines.length < 2) return [];
  const header = parseCsvLine(lines[0]);
  return lines.slice(1).map((line) => {
    const cols = parseCsvLine(line);
    const row = {};
    header.forEach((h, idx) => { row[h] = cols[idx] || ''; });
    return row;
  });
}

// Why each mod that is off is off, by its first ID (by its name when it has none): { since: 'YYYY-MM-DD', reason }.
// Written by hand: modlist.csv is made from the jars, which can't know. The catalog of mods shows it.
const OFF_FILE = 'reference/mods-off.json';
const NOT_RECORDED_UNTIL = '2026-12-29'; // whoever switches a mod off later still knows why
const offKey = (row) => (row.mod_ids || '').split(/\s+/).filter(Boolean)[0] || row.name;
function readOff(root) {
  const p = path.join(root, ...OFF_FILE.split('/'));
  return (fs.existsSync(p) && JSON.parse(stripBom(fs.readFileSync(p, 'utf8'))).mods) || {};
}
function offProblems(rows, off) {
  const out = [];
  const keys = new Set();
  for (const r of rows.filter((x) => x.enabled !== 'True')) {
    const key = offKey(r);
    keys.add(key);
    const e = off[key];
    if (!e) out.push(`${r.name} is switched off, and nothing says why: add "${key}": { "since": "<YYYY-MM-DD>", "reason": "<why>" } to ${OFF_FILE}`);
    else if (!/^\d{4}-\d{2}-\d{2}$/.test(e.since || '') || ((e.reason || '').match(/[\p{L}\p{N}]{2,}/gu) || []).length < 2) out.push(`${OFF_FILE}: '${key}' needs the day ("since") and a reason in words`);
    else if (/^not recorded/i.test(e.reason) && e.since > NOT_RECORDED_UNTIL) out.push(`${OFF_FILE}: '${key}' went off on ${e.since} with no reason: ask whoever switched it off`);
  }
  for (const key of Object.keys(off)) if (!keys.has(key)) out.push(`${OFF_FILE}: '${key}' is not switched off in modlist.csv (any more): take its entry out`);
  return out;
}

function checkMods(root, opts = {}) {
  const errors = [];
  const warnings = [];

  const modlistPath = path.join(root, 'reference', 'modlist.csv');
  if (!fs.existsSync(modlistPath)) {
    errors.push('reference/modlist.csv not found');
    return { ok: false, enabledCount: 0, errors, warnings };
  }

  const rows = parseModlist(fs.readFileSync(modlistPath, 'utf8'));
  if (rows.length === 0) {
    errors.push('reference/modlist.csv has 0 mod rows (run tools/modlist.ps1)');
    return { ok: false, enabledCount: 0, errors, warnings };
  }

  const enabledRows = rows.filter((r) => r.enabled === 'True');

  // 1. Required dependency verification via reference/mod-meta.json
  const metaPath = path.join(root, 'reference', 'mod-meta.json');
  const metaByFile = new Map();
  if (!fs.existsSync(metaPath)) {
    warnings.push('reference/mod-meta.json not found — required dependencies not checked (run tools/mod-meta.ps1)');
  } else {
    const meta = JSON.parse(stripBom(fs.readFileSync(metaPath, 'utf8')));
    for (const m of meta) metaByFile.set(m.file, m);

    const provided = new Set();
    const disabledBy = new Map();
    for (const r of rows) {
      const ids = (r.mod_ids || '').split(/\s+/).filter(Boolean);
      const m = metaByFile.get(r.file);
      if (m && Array.isArray(m.bundled_ids)) ids.push(...m.bundled_ids.filter(Boolean));
      for (const id of ids) {
        if (r.enabled === 'True') provided.add(id);
        else if (!disabledBy.has(id)) disabledBy.set(id, r.file);
      }
    }

    for (const r of enabledRows) {
      const m = metaByFile.get(r.file);
      if (!m) {
        warnings.push(`${r.name} (${r.file}): not in reference/mod-meta.json — dependencies unchecked (run tools/mod-meta.ps1)`);
        continue;
      }
      for (const dep of (m.requires || []).filter(Boolean)) {
        if (PLATFORM_IDS.has(dep) || provided.has(dep)) continue;
        const why = disabledBy.has(dep) ? `disabled (${disabledBy.get(dep)})` : 'missing';
        errors.push(`${r.name} (${r.file}) requires '${dep}', which is ${why}`);
      }
    }
  }

  // 2. Test-pack tier coverage via reference/testpack-tiers.json
  const tiersPath = path.join(root, 'reference', 'testpack-tiers.json');
  if (fs.existsSync(tiersPath)) {
    const tiersData = JSON.parse(stripBom(fs.readFileSync(tiersPath, 'utf8')));
    const modsMap = tiersData.mods || {};
    for (const [k, v] of Object.entries(modsMap)) {
      if (!v || !VALID_TIERS.has(v.tier)) {
        errors.push(`reference/testpack-tiers.json: '${k}' has invalid tier '${v && v.tier}'`);
      }
    }
    for (const r of enabledRows) {
      const ids = (r.mod_ids || '').split(/\s+/).filter(Boolean);
      const m = metaByFile.get(r.file);
      const slug = m && m.modrinth && m.modrinth.slug;
      const covered = ids.some((id) => Boolean(modsMap[id])) || Boolean(slug && modsMap[slug]);
      if (!covered) {
        errors.push(`${r.name} (${r.file}): missing entry in reference/testpack-tiers.json`);
      }
    }
  }

  // A mod that is off says why.
  errors.push(...offProblems(rows, readOff(root)));

  // 3. Untracked Prism .pw.toml mod index files (local working copy check)
  if (!opts.ci) {
    try {
      const out = execFileSync(
        'git',
        ['-C', root, 'ls-files', '--others', '--exclude-standard', '--', 'minecraft/mods/.index/*.pw.toml'],
        { encoding: 'utf8', stdio: ['ignore', 'pipe', 'ignore'] }
      ).trim();
      if (out) {
        const files = out.split(/\r?\n/).filter(Boolean);
        const sample = files.slice(0, 5).map((f) => path.posix.basename(f)).join(', ');
        const more = files.length > 5 ? ` and ${files.length - 5} more` : '';
        warnings.push(`minecraft/mods/.index: ${files.length} untracked .pw.toml file(s) (${sample}${more}) — commit with modlist.csv`);
      }
    } catch {
      // Not a git checkout; skip untracked check cleanly.
    }
  }

  // 4. Source manifest lag check (reference/sources.json vs reference/modlist.csv)
  const sourcesPath = path.join(root, 'reference', 'sources.json');
  if (fs.existsSync(sourcesPath)) {
    try {
      const srcData = JSON.parse(stripBom(fs.readFileSync(sourcesPath, 'utf8')));
      const srcVersions = new Map();
      for (const e of srcData.entries || []) srcVersions.set(String(e.id), String(e.version));
      const behind = [];
      for (const r of enabledRows) {
        const firstId = (r.mod_ids || '').split(/[ ;,]+/).filter(Boolean)[0];
        if (!firstId) continue;
        if (!srcVersions.has(firstId) || srcVersions.get(firstId) !== r.version) behind.push(firstId);
      }
      if (behind.length) {
        const sample = behind.slice(0, 5).join(', ');
        const more = behind.length > 5 ? ` and ${behind.length - 5} more` : '';
        warnings.push(`reference/sources.json: ${behind.length} enabled mod(s) behind modlist.csv (${sample}${more}) — run node tools/sources.js update`);
      }
    } catch (err) {
      warnings.push(`reference/sources.json: could not compare with modlist.csv (${err.message})`);
    }
  }

  // 5. Our own mods are built against what the pack has: NeoForge by mmc-pack.json, other mods by Prism's index
  const pinned = [];
  const text = (...p) => (fs.existsSync(path.join(root, ...p)) ? stripBom(fs.readFileSync(path.join(root, ...p), 'utf8')) : '');
  const indexDir = path.join(root, 'minecraft', 'mods', '.index');
  const installed = new Map(); // Modrinth's project -> the version that is installed
  for (const f of fs.existsSync(indexDir) ? fs.readdirSync(indexDir).filter((x) => x.endsWith('.pw.toml')) : []) {
    const update = text('minecraft', 'mods', '.index', f).split('[update.modrinth]')[1] || '';
    const value = (key) => (new RegExp(`^${key} *= *['"]([^'"]+)`, 'm').exec(update) || [])[1];
    if (value('mod-id')) installed.set(value('mod-id'), value('version'));
  }
  const pack = text('mmc-pack.json');
  const neoforge = pack && ((JSON.parse(pack).components || []).find((c) => c.uid === 'net.neoforged') || {}).version;
  for (const dir of ['suite', 'fixes']) {
    const properties = text(dir, 'gradle.properties');
    const neo = /^neo_version=(\S+)/m.exec(properties);
    if (neo && neoforge && neo[1] !== neoforge) pinned.push(`${dir}: neo_version ${neo[1]}, the pack has ${neoforge}`);
    for (const m of properties.matchAll(/^(\w+)_modrinth_coord=maven\.modrinth:([^:\s]+):(\S+)/gm)) {
      const has = installed.get(m[2]);
      if (has && has !== m[3]) pinned.push(`${dir}: ${m[1]} ${m[3]}, the pack has ${has}`);
    }
  }
  if (pinned.length) warnings.push(`gradle.properties: built against another version than the pack has (${pinned.join('; ')}) — follow it, then build and test`);

  if (opts.strict && warnings.length) {
    for (const w of warnings) errors.push(`[strict] ${w}`);
  }

  return {
    ok: errors.length === 0,
    enabledCount: enabledRows.length,
    errors,
    warnings,
  };
}

function main() {
  const args = process.argv.slice(2);
  const root = path.resolve(__dirname, '..');
  const ci = args.includes('--ci') || process.env.CI === 'true';
  const strict = args.includes('--strict');
  const json = args.includes('--json');

  const res = checkMods(root, { ci, strict });
  if (json) {
    console.log(JSON.stringify(res, null, 2));
  } else {
    for (const w of res.warnings) console.log(`warning: ${w}`);
    for (const e of res.errors) console.error(`ERROR: ${e}`);
    console.log(`check-mods: ${res.enabledCount} enabled mods checked, ${res.errors.length} error(s), ${res.warnings.length} warning(s) — ${res.ok ? 'OK' : 'FAILED'}`);
  }
  process.exit(res.ok ? 0 : 1);
}

module.exports = { checkMods, parseModlist, readOff, offKey };
if (require.main === module) main();
