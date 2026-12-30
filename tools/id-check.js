#!/usr/bin/env node
// Standalone, cross-platform Pack ID Guard.
//
// Validates every quoted `namespace:path` registry ID inside KubeJS scripts,
// datapacks, and configs against:
//   - enabled mod IDs in reference/modlist.csv (plus built-in & suite namespaces)
//   - confirmed registry dumps in reference/dumps/*.txt and reference/dumps/extra-ids.txt
//
// Our resource files for other mods (minecraft/kubejs/assets/<mod>/) are read whole on every
// run without explicit files: a name must belong to a block, item or entity of the dumps, a
// blockstate to a block, and every model or texture they point at must be a file of ours or
// be listed in reference/dumps/extra-assets.txt, where only what was seen in a jar goes.
//
// Usage:
//   node tools/id-check.js                  scan all guarded pack files
//   node tools/id-check.js --changed        scan only git-changed guarded files
//   node tools/id-check.js <file|dir>...    scan explicit files or directories
//   node tools/id-check.js --json           JSON output
//
// Silence an intentional non-registry literal on a line with:
//   // id-check-ignore
'use strict';

const fs = require('fs');
const path = require('path');
const { execFileSync } = require('child_process');

// File paths, not registry IDs.
const LENT_LIST = 'extra-assets.txt';

const stripBom = (s) => (s.charCodeAt(0) === 0xfeff ? s.slice(1) : s);

const DEFAULT_PATHS = ['minecraft/kubejs/startup_scripts', 'minecraft/kubejs/server_scripts', 'minecraft/kubejs/client_scripts', 'minecraft/kubejs/data', 'minecraft/datapacks'];
const DEFAULT_EXTS = new Set(['.js', '.json', '.mcfunction', '.snbt']);
const ALWAYS_ALLOWED_NS = new Set([
  'minecraft', 'c', 'neoforge', 'forge', 'kubejs', 'faetouched',
  'heddle', 'qualia', 'knack', 'stint', 'cantrip', 'lode', 'trellis', 'tendon', 'haftandhelm', 'faetouched_fixes',
  'mbd2', 'ldlib2',
]);

// Non-registry colon prefixes commonly appearing in JS/JSON strings (URLs, data URIs, selectors, JS event types).
const IGNORE_NS = new Set([
  'http', 'https', 'file', 'data', 'mailto', 'ws', 'wss', 'ftp',
  'utf', 'iso', 'rgb', 'rgba', 'hsl', 'urn', 'javascript', 'node',
]);

function readLines(p) {
  if (!fs.existsSync(p)) return [];
  return stripBom(fs.readFileSync(p, 'utf8')).replace(/\r\n/g, '\n').split('\n');
}

function loadNamespaces(root) {
  const ns = new Set(ALWAYS_ALLOWED_NS);
  const cfgPath = path.join(root, '.claude', 'knowledge.json');
  if (fs.existsSync(cfgPath)) {
    try {
      const cfg = JSON.parse(stripBom(fs.readFileSync(cfgPath, 'utf8')));
      for (const n of (cfg.guard && cfg.guard.namespaces) || []) ns.add(n);
    } catch { /* ignore */ }
  }
  const csvPath = path.join(root, 'reference', 'modlist.csv');
  if (fs.existsSync(csvPath)) {
    const lines = readLines(csvPath).slice(1);
    for (const line of lines) {
      // Quoted CSV: mod_ids is 2nd field, enabled is a field containing "True"/"False".
      const cols = line.match(/"(?:[^"]|"")*"/g);
      if (!cols || cols.length < 2) continue;
      const unq = cols.map((c) => c.slice(1, -1));
      const enabled = unq.some((v) => v === 'True');
      if (!enabled) continue;
      for (const id of unq[1].split(/\s+/).filter(Boolean)) ns.add(id);
    }
  }
  return ns;
}

function loadConfirmedIds(root) {
  const ids = new Set();
  const dumpsDir = path.join(root, 'reference', 'dumps');
  if (!fs.existsSync(dumpsDir)) return ids;
  for (const e of fs.readdirSync(dumpsDir, { withFileTypes: true })) {
    if (!e.isFile() || !e.name.endsWith('.txt') || e.name === LENT_LIST) continue;
    for (const raw of readLines(path.join(dumpsDir, e.name))) {
      const line = raw.replace(/#.*$/, '').trim();
      if (!line) continue;
      const entry = line.split(/\s+/)[0];
      if (/^[a-z0-9_.-]+:[a-z0-9_./-]+$/.test(entry)) {
        ids.add(entry);
      }
    }
  }
  return ids;
}

function walkFiles(dir, exts, out = []) {
  if (!fs.existsSync(dir)) return out;
  for (const e of fs.readdirSync(dir, { withFileTypes: true })) {
    const p = path.join(dir, e.name);
    if (e.isDirectory()) walkFiles(p, exts, out);
    else if (e.isFile() && exts.has(path.extname(e.name).toLowerCase())) out.push(p);
  }
  return out;
}

function collectPackDeclaredIds(root) {
  // IDs declared by pack datapacks/kubejs files themselves (recipes, tags, density functions, biomes, structures, etc.)
  const declared = new Set();
  const dataRoot = path.join(root, 'minecraft', 'kubejs', 'data');
  if (!fs.existsSync(dataRoot)) return declared;
  for (const nsEntry of fs.readdirSync(dataRoot, { withFileTypes: true })) {
    if (!nsEntry.isDirectory()) continue;
    const ns = nsEntry.name;
    const nsDir = path.join(dataRoot, ns);
    for (const cat of fs.readdirSync(nsDir, { withFileTypes: true })) {
      if (!cat.isDirectory()) continue;
      const catDir = path.join(nsDir, cat.name);
      const walkDecl = (d, prefix) => {
        for (const e of fs.readdirSync(d, { withFileTypes: true })) {
          const full = path.join(d, e.name);
          const rel = prefix ? `${prefix}/${e.name}` : e.name;
          if (e.isDirectory()) walkDecl(full, rel);
          else if (e.isFile()) {
            const stem = rel.replace(/\.(json|nbt|mcfunction)$/i, '');
            declared.add(`${ns}:${stem}`);
            // Also register subpath without leading registry segment (e.g. worldgen/biome/foo -> foo)
            const parts = stem.split('/');
            if (parts.length > 1) declared.add(`${ns}:${parts.slice(1).join('/')}`);
          }
        }
      };
      walkDecl(catDir, '');
    }
  }
  return declared;
}

function loadExceptions(root) {
  const p = path.join(root, 'tools', 'id-check.json');
  if (!fs.existsSync(p)) return [];
  try {
    const data = JSON.parse(stripBom(fs.readFileSync(p, 'utf8')));
    return Array.isArray(data.optionalNamespaces) ? data.optionalNamespaces : [];
  } catch {
    return [];
  }
}

function scanText(text, rel, allowedNs, confirmedIds, declaredIds, checkFullId, optionalRules = []) {
  const hits = [];
  const lines = stripBom(text).replace(/\r\n/g, '\n').split('\n');
  // Match quoted strings containing `ns:path` (optionally prefixed with `#` for tags).
  const re = /(["'])(#?)([a-z][a-z0-9_.-]{1,40}):([a-z0-9_./-]+)\1/g;

  for (let i = 0; i < lines.length; i++) {
    const line = lines[i];
    if (/id-check-ignore/.test(line)) continue;
    const trimmed = line.trim();
    if (trimmed.startsWith('//') || trimmed.startsWith('*')) continue;

    let m;
    while ((m = re.exec(line)) !== null) {
      const isTag = m[2] === '#';
      const ns = m[3];
      const idPath = m[4];
      const full = `${ns}:${idPath}`;
      if (IGNORE_NS.has(ns)) continue;
      // Skip JS object keys or regexes / template fragments / placeholders.
      if (idPath.includes('..') || idPath.endsWith('/') || idPath.startsWith('/')) continue;

      if (!allowedNs.has(ns)) {
        const exempted = optionalRules.some((r) => r.namespace === ns && (!r.pathPrefix || rel.startsWith(r.pathPrefix)));
        if (exempted) continue;
        hits.push({ file: rel, line: i + 1, id: (isTag ? '#' : '') + full, reason: `unknown or disabled namespace "${ns}"` });
        continue;
      }
      if (checkFullId && !isTag && ns !== 'faetouched' && ns !== 'kubejs' && !confirmedIds.has(full) && !declaredIds.has(full)) {
        // Only flag missing full IDs on known item/block/fluid/entity namespaces when dumps are loaded.
        hits.push({ file: rel, line: i + 1, id: full, reason: 'ID not found in reference/dumps/ or extra-ids.txt', severity: 'warn' });
      }
    }
  }
  return hits;
}

// Folders under assets/ that are the pack's own, not another mod's.
const OWN_ASSETS = new Set(['faetouched', 'kubejs', 'ponderjs_generated']);
const NAMED = { block: 'block', item: 'item', entity: 'entity_type' };

// What our resource files for other mods name and nothing has: a mod, a block, a model, a texture.
function checkLentAssets(root, allowedNs) {
  const base = path.join(root, 'minecraft', 'kubejs', 'assets');
  if (!fs.existsSync(base)) return { files: 0, hits: [] };
  const dump = (file) => new Set(readLines(path.join(root, 'reference', 'dumps', file)).map((l) => l.replace(/#.*$/, '').trim()).filter(Boolean));
  const dumps = Object.fromEntries(Object.values(NAMED).map((name) => [name, dump(`${name}.txt`)]));
  // The key of a name as the game builds it: block.<mod>.<path>, with a dot for each slash.
  const keys = Object.fromEntries(Object.entries(NAMED).map(([kind, name]) => [kind, new Set([...dumps[name]].map((id) => `${kind}.${id.replace(/[:/]/g, '.')}`))]));
  // A longer key (item.<mod>.<path>.tooltip) belongs to the same thing.
  const names = (kind, key) => { for (let k = key; k.split('.').length > 2; k = k.slice(0, k.lastIndexOf('.'))) if (keys[kind].has(k)) return true; return false; };
  const seen = dump(LENT_LIST);
  const hits = [];
  let files = 0;
  for (const space of fs.readdirSync(base, { withFileTypes: true })) {
    if (!space.isDirectory() || OWN_ASSETS.has(space.name)) continue;
    for (const abs of walkFiles(path.join(base, space.name), new Set(['.json']))) {
      files++;
      const file = path.relative(root, abs).replace(/\\/g, '/');
      const text = stripBom(fs.readFileSync(abs, 'utf8'));
      const hit = (word, id, reason) => hits.push({ file, line: text.slice(0, Math.max(0, text.indexOf(`"${word}"`))).split('\n').length, id, reason });
      if (!allowedNs.has(space.name)) { hit('', space.name, 'resource files for a mod that is unknown or disabled'); continue; }
      let json;
      try { json = JSON.parse(text); } catch (e) { hit('', file, `not readable as JSON: ${e.message}`); continue; }
      const [folder, ...rest] = path.relative(path.join(base, space.name), abs).replace(/\\/g, '/').replace(/\.json$/, '').split('/');
      if (folder === 'lang') {
        for (const key of Object.keys(json)) {
          const kind = key.split('.')[0];
          if (kind in keys && !names(kind, key)) hit(key, key, `a name for nothing: no such ${kind} in reference/dumps/${NAMED[kind]}.txt`);
        }
      }
      if (folder === 'blockstates' && !dumps.block.has(`${space.name}:${rest.join('/')}`)) hit('', `${space.name}:${rest.join('/')}`, 'a blockstate for nothing: no such block in reference/dumps/block.txt');
      if (folder !== 'blockstates' && folder !== 'models') continue;
      const points = (id, kind, end) => {
        const [ns, name] = id.includes(':') ? id.split(':') : ['minecraft', id];
        if (name.startsWith('builtin/')) return;
        const at = `${kind}/${name}${end}`;
        if (!fs.existsSync(path.join(base, ns, at)) && !seen.has(`${ns}:${at}`)) hit(id, `${ns}:${at}`, "no such file of ours, and not in reference/dumps/extra-assets.txt: look in the mod's jar (node tools/jar.js list <mod> <name>) and add it there if it exists");
      };
      const walk = (o) => {
        for (const [key, v] of Object.entries(o)) {
          if ((key === 'model' || key === 'parent') && typeof v === 'string') points(v, 'models', '.json');
          else if (key === 'textures' && v && typeof v === 'object') for (const x of Object.values(v)) { if (typeof x === 'string' && !x.startsWith('#')) points(x, 'textures', '.png'); }
          else if (v && typeof v === 'object') walk(v);
        }
      };
      walk(json);
    }
  }
  return { files, hits };
}

function checkIds(root, opts = {}) {
  const allowedNs = loadNamespaces(root);
  const confirmedIds = loadConfirmedIds(root);
  const declaredIds = collectPackDeclaredIds(root);
  const optionalRules = loadExceptions(root);
  const checkFullId = confirmedIds.size > 0 && Boolean(opts.fullIds);

  let files = [];
  if (opts.targets && opts.targets.length) {
    for (const t of opts.targets) {
      const abs = path.resolve(root, t);
      if (!fs.existsSync(abs)) continue;
      if (fs.statSync(abs).isDirectory()) walkFiles(abs, DEFAULT_EXTS, files);
      else files.push(abs);
    }
  } else if (opts.changed) {
    try {
      const out = execFileSync('git', ['-C', root, 'status', '--porcelain'], { encoding: 'utf8' });
      for (const line of out.split(/\r?\n/)) {
        if (!line.trim()) continue;
        const p = line.slice(3).trim().replace(/^"|"$/g, '');
        const rel = (p.includes(' -> ') ? p.split(' -> ').pop() : p).replace(/\\/g, '/');
        if (DEFAULT_PATHS.some((dp) => rel.startsWith(dp + '/')) && DEFAULT_EXTS.has(path.extname(rel).toLowerCase())) {
          const abs = path.join(root, rel);
          if (fs.existsSync(abs)) files.push(abs);
        }
      }
    } catch { /* ignore */ }
  } else {
    for (const dp of DEFAULT_PATHS) walkFiles(path.join(root, dp), DEFAULT_EXTS, files);
  }

  const errors = [];
  const warnings = [];
  for (const abs of files) {
    const rel = path.relative(root, abs).replace(/\\/g, '/');
    const hits = scanText(fs.readFileSync(abs, 'utf8'), rel, allowedNs, confirmedIds, declaredIds, checkFullId, optionalRules);
    for (const h of hits) {
      if (h.severity === 'warn') warnings.push(h);
      else errors.push(h);
    }
  }

  let lent = 0;
  if (!(opts.targets && opts.targets.length)) {
    const found = checkLentAssets(root, allowedNs);
    lent = found.files;
    errors.push(...found.hits);
  }

  return { ok: errors.length === 0, scanned: files.length, lent, namespaces: allowedNs.size, confirmedIds: confirmedIds.size, errors, warnings };
}

function main() {
  const args = process.argv.slice(2);
  const root = path.resolve(__dirname, '..');
  const opts = {
    changed: args.includes('--changed'),
    fullIds: args.includes('--full-ids'),
    json: args.includes('--json'),
    targets: args.filter((a) => !a.startsWith('-')),
  };
  const res = checkIds(root, opts);
  if (opts.json) {
    console.log(JSON.stringify(res, null, 2));
  } else {
    for (const w of res.warnings) console.log(`warning: ${w.file}:${w.line} ${w.id} (${w.reason})`);
    for (const e of res.errors) console.error(`ERROR: ${e.file}:${e.line} ${e.id} (${e.reason})`);
    console.log(`id-check: ${res.scanned} pack file(s) and ${res.lent} resource file(s) for other mods scanned against ${res.namespaces} enabled namespaces (${res.confirmedIds} dump IDs), ${res.errors.length} error(s), ${res.warnings.length} warning(s)${res.ok ? ' — OK' : ' — FAILED'}`);
  }
  process.exit(res.ok ? 0 : 1);
}

module.exports = { checkIds, checkLentAssets, scanText, loadNamespaces, loadConfirmedIds };
if (require.main === module) main();
