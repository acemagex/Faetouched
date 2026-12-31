#!/usr/bin/env node
// Standalone, cross-platform Pack ID Guard.
//
// Every `namespace:path` name in a string of the KubeJS scripts and data packs, and in every .mcfunction, must be known:
//   - its namespace is an enabled mod of reference/modlist.csv (or built in, or our own);
//   - the name is in reference/dumps/ (the game's own export, or an extra-ids*.txt with where it was seen), or a file of
//     the pack or of a suite mod in this repository defines it, or a script gives it to a recipe (.id('...')), or it
//     stands on the pack server's list of names no registry holds (readOverrides in tools/headless-test.js);
//   - a tag (#name) is a tag: in tag-names.txt or an extra-ids*.txt, or defined by such a file.
// What is right all the same (a tag that KubeJS wants without its #) stands in tools/id-check.json, with its files and the
// reason; an entry that nothing needs any more fails too. A name of ours that a pack server would not know, and that is
// missing from its list, fails as well: tools/server-names.js. The check doesn't know what kind of thing a name should
// be: a sound where an item belongs passes. Only what git knows is read, so GitHub and this PC give the same answer.
//
// Our resource files for other mods (minecraft/kubejs/assets/<mod>/) are read whole on every
// run without explicit files: a name must belong to a block, item or entity of the dumps, a
// blockstate to a block, and every model or texture they point at must be a file of ours or
// be listed in reference/dumps/extra-assets.txt, where only what was seen in a jar goes.
// Of our own, the clips are read too: GeckoLib drops one whose times don't rise in the order of the text.
//
// Usage:
//   node tools/id-check.js                  scan all guarded pack files
//   node tools/id-check.js --changed        scan only git-changed guarded files
//   node tools/id-check.js <file|dir>...    scan explicit files or directories
//   node tools/id-check.js --json           JSON output
//
// Silence a literal that is no name on a line with:
//   // id-check-ignore
'use strict';

const fs = require('fs');
const path = require('path');
const { execFileSync } = require('child_process');
const { readOverrides } = require('./headless-test');
const { checkServerNames } = require('./server-names');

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

// Folders under assets/ that are the pack's own, not another mod's.
const OWN_ASSETS = new Set(['faetouched', 'kubejs', 'ponderjs_generated']);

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

// Names seen in the game or in a jar. A dump holds things, never tags; an extra-ids file may hold either.
function loadConfirmedIds(root) {
  return loadNames(root).ids;
}

function loadNames(root) {
  const ids = new Set();
  const tags = new Set();
  const dumpsDir = path.join(root, 'reference', 'dumps');
  if (!fs.existsSync(dumpsDir)) return { ids, tags };
  for (const e of fs.readdirSync(dumpsDir, { withFileTypes: true })) {
    if (!e.isFile() || !e.name.endsWith('.txt') || e.name === LENT_LIST) continue;
    const lines = readLines(path.join(dumpsDir, e.name));
    if (e.name === 'tag-names.txt') {
      for (const l of lines) if (l.startsWith('#')) tags.add(l.slice(1).trim());
      continue;
    }
    for (const raw of lines) {
      const line = raw.replace(/#.*$/, '').trim();
      if (!line) continue;
      const entry = line.split(/\s+/)[0];
      if (!/^[a-z0-9_.-]+:[a-z0-9_./-]+$/.test(entry)) continue;
      ids.add(entry);
      if (e.name.startsWith('extra-ids')) tags.add(entry);
    }
  }
  return { ids, tags };
}

function walkFiles(dir, exts, out = []) {
  if (!fs.existsSync(dir)) return out;
  for (const e of fs.readdirSync(dir, { withFileTypes: true })) {
    const p = path.join(dir, e.name);
    if (e.isDirectory()) walkFiles(p, exts, out);
    else if (e.isFile() && (!exts || exts.has(path.extname(e.name).toLowerCase()))) out.push(p);
  }
  return out;
}

// The files under these folders, as paths from the root: those git knows or would add. What it ignores (a tool's trial
// files) is on one PC only and would change the answer there. Without a repository at the root, all of them.
function listFiles(root, folders) {
  const git = (...args) => execFileSync('git', ['-C', root, ...args], { encoding: 'utf8', maxBuffer: 1 << 28, stdio: ['ignore', 'pipe', 'ignore'] });
  let own = false;
  try { own = fs.realpathSync.native(git('rev-parse', '--show-toplevel').trim()) === fs.realpathSync.native(root); } catch { /* no git */ }
  if (!own) return folders.flatMap((d) => walkFiles(path.join(root, d), null).map((f) => path.relative(root, f).replace(/\\/g, '/')));
  return [...new Set(git('ls-files', '-z', '-co', '--exclude-standard', '--', ...folders).split('\0'))].filter((f) => f && fs.existsSync(path.join(root, f)));
}

// What the pack's own files and the suite's define: { ids, tags }. data/<ns>/worldgen/biome/foo.json gives <ns>:biome/foo and
// <ns>:foo; data/<ns>/tags/block/foo.json the tag <ns>:foo, which is no thing by that name.
function collectDeclared(root) {
  const ids = new Set();
  const tags = new Set();
  const own = [...OWN_ASSETS].map((ns) => `minecraft/kubejs/assets/${ns}`);
  for (const f of listFiles(root, ['minecraft/kubejs/data', 'minecraft/kubejs/server_scripts', ...own, 'suite'])) {
    if (f.endsWith('.js')) {
      if (f.startsWith('minecraft/')) for (const m of fs.readFileSync(path.join(root, f), 'utf8').matchAll(/\.id\(\s*(["'])([a-z0-9_.-]+:[a-z0-9_./-]+)\1\s*\)/g)) ids.add(m[2]);
      continue;
    }
    const m = /^(?:minecraft\/kubejs|suite\/[^/]+\/src\/main\/resources)\/(data|assets)\/([^/]+)\/([^/]+)\/(.+)\.(?:json|nbt|mcfunction|png)$/.exec(f);
    if (!m || (m[1] === 'assets' && f.startsWith('suite/'))) continue;
    const [, , ns, folder, rest] = m;
    const parts = rest.split('/');
    if (m[1] === 'data' && folder === 'tags') {
      for (let i = 1; i < parts.length; i++) tags.add(`${ns}:${parts.slice(i).join('/')}`);
      continue;
    }
    ids.add(`${ns}:${rest}`);
    if (parts.length > 1) ids.add(`${ns}:${parts.slice(1).join('/')}`);
  }
  return { ids, tags };
}

// tools/id-check.json: { optionalNamespaces: [{ namespace, pathPrefix }], harmless: [{ names, in, reason }] }
function loadExceptions(root) {
  const p = path.join(root, 'tools', 'id-check.json');
  const data = fs.existsSync(p) ? JSON.parse(stripBom(fs.readFileSync(p, 'utf8'))) : {};
  const { optionalNamespaces = [], harmless = [] } = data;
  for (const h of harmless) if (!Array.isArray(h.names) || !h.names.length || !Array.isArray(h.in) || !h.in.length || !h.reason) throw new Error(`tools/id-check.json: an entry of harmless needs names, in (files) and a reason: ${JSON.stringify(h)}`);
  return { optionalNamespaces, harmless };
}

// The texts of a line that hold names: { text, joined, asTag }. In a script or JSON its strings, outside comments; in an
// .mcfunction all of it. joined: a + follows, so the text may end in the middle of a name. asTag: a tag is wanted here
// without its #: "tag": '...', hasTag('...'), or the first argument of add, remove and get in a script that changes tags.
const TAG_WANTED = /(?:["']tag["']\s*:\s*|\bhasTag\(\s*)$/;
const TAG_CHANGED = /\be(?:vent)?\.(?:add|remove|removeAll|get)\(\s*$/;

function textsOf(line, ext, changesTags = false) {
  if (ext === '.mcfunction') return line.trim().startsWith('#') ? [] : [{ text: line, joined: false, asTag: false }];
  const out = [];
  for (const m of line.matchAll(/\/\/.*$|(["'`])((?:\\.|(?!\1).)*)\1/g)) {
    if (!m[1]) continue;
    const before = line.slice(0, m.index);
    out.push({ text: m[2], joined: /^\s*\+/.test(line.slice(m.index + m[0].length)), asTag: TAG_WANTED.test(before) || (changesTags && TAG_CHANGED.test(before)) });
  }
  return out;
}

const WHOLE = /^(?:\d+x )?(#?)([a-z][a-z0-9_.-]{0,40}):([a-z0-9_./-]+)$/;
const INSIDE = /(?<![\w.:/#-])(#?)([a-z][a-z0-9_.-]{0,40}):([a-z0-9_][a-z0-9_./-]*)/g;

// known: { allowedNs, ids, tags }. Each hit: { file, line, id, reason, name: false for a namespace }.
function scanText(text, rel, known, exceptions = { optionalNamespaces: [], harmless: [] }, used = new Set()) {
  const hits = [];
  const ext = path.extname(rel).toLowerCase();
  const lines = stripBom(text).replace(/\r\n/g, '\n').split('\n');
  const changesTags = /\bServerEvents\.tags\(/.test(text);
  for (let i = 0; i < lines.length; i++) {
    const line = lines[i];
    if (/id-check-ignore/.test(line)) continue;
    const trimmed = line.trim();
    if (trimmed.startsWith('//') || trimmed.startsWith('*')) continue;
    for (const { text: said, joined, asTag } of textsOf(line, ext, changesTags)) {
      const whole = WHOLE.exec(said);
      for (const m of whole ? [whole] : said.matchAll(INSIDE)) {
        const ns = m[2];
        const name = whole ? m[3] : m[3].replace(/[./-]+$/, '');
        const after = whole ? '' : said.slice(m.index + m[0].length);
        if (IGNORE_NS.has(ns) || !name) continue;
        if (name.includes('..') || name.endsWith('/') || name.startsWith('/')) continue;
        const id = `${ns}:${name}`;
        const shown = m[1] + id;
        if (!known.allowedNs.has(ns)) {
          // In a longer text, word:word is mostly no name, and x:y is none anywhere.
          if (whole && ns.length > 1 && !exceptions.optionalNamespaces.some((r) => r.namespace === ns && (!r.pathPrefix || rel.startsWith(r.pathPrefix)))) hits.push({ file: rel, line: i + 1, id: shown, reason: `unknown or disabled namespace "${ns}"` });
          continue;
        }
        if ((m[1] ? known.tags : known.ids).has(id) || (asTag && whole && known.tags.has(id))) continue;
        if (/^[$*]/.test(after) || (joined && !after)) continue; // a part of a name, or a pattern
        const excuse = exceptions.harmless.find((h) => h.names.includes(shown) && h.in.includes(rel));
        if (excuse) {
          used.add(`${shown} in ${rel}`);
          continue;
        }
        const reason = m[1] ? 'no such tag in reference/dumps/, and no file of ours defines it'
          : known.tags.has(id) ? 'the name of a tag: write # before it, or, where the game or KubeJS wants it without, add it to tools/id-check.json'
            : 'not in reference/dumps/, and no file of ours defines it. If a jar or the source has it, add it to an extra-ids file there, with where you saw it; what no registry holds (a model, a sound, a mod\'s own file) with "# held by nothing: <what it is>" behind it';
        hits.push({ file: rel, line: i + 1, id: shown, reason });
      }
    }
  }
  return hits;
}

// The channels of a clip whose times GeckoLib refuses. JavaScript writes a whole-number key before all others ("2" before "0.0").
function badTimes(json) {
  const bad = [];
  for (const [clip, { bones }] of Object.entries(json.animations || {})) for (const [bone, channels] of Object.entries(bones || {})) for (const [channel, keys] of Object.entries(channels)) {
    const times = keys && typeof keys === 'object' && !Array.isArray(keys) ? Object.keys(keys).filter((t) => !Number.isNaN(Number(t))) : [];
    if (times.some((t, i) => /^\d+$/.test(t) || (i && Number(t) <= Number(times[i - 1])))) bad.push(`${clip}, ${bone}, ${channel}: ${times.join(' ')}`);
  }
  return bad;
}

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
  const spaces = new Map();
  for (const f of listFiles(root, ['minecraft/kubejs/assets'])) {
    const name = f.split('/')[3];
    if (OWN_ASSETS.has(name) && f.endsWith('.animation.json')) {
      for (const id of badTimes(JSON.parse(stripBom(fs.readFileSync(path.join(root, f), 'utf8'))))) hits.push({ file: f, line: 1, id, reason: 'times that GeckoLib refuses: write a whole number with its point (2.0), and let them rise' });
    }
    if (f.endsWith('.json') && f.split('/').length > 4 && !OWN_ASSETS.has(name)) spaces.set(name, [...(spaces.get(name) || []), path.join(root, f)]);
  }
  for (const [name, own] of spaces) {
    const space = { name };
    for (const abs of own) {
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
  const names = loadNames(root);
  const declared = collectDeclared(root);
  const overrides = readOverrides(path.join(root, 'tools'));
  const known = { allowedNs: loadNamespaces(root), ids: new Set([...names.ids, ...declared.ids, ...Object.keys(overrides.ignoreIds || {})]), tags: new Set([...names.tags, ...declared.tags]) };
  const exceptions = loadExceptions(root);
  const all = !opts.changed && !(opts.targets && opts.targets.length);

  let files = [];
  if (opts.targets && opts.targets.length) {
    for (const t of opts.targets) {
      const abs = path.resolve(root, t);
      if (!fs.existsSync(abs)) continue;
      if (fs.statSync(abs).isDirectory()) walkFiles(abs, DEFAULT_EXTS, files);
      else files.push(abs);
    }
  } else {
    files = listFiles(root, DEFAULT_PATHS).filter((f) => DEFAULT_EXTS.has(path.extname(f).toLowerCase())).map((f) => path.join(root, f));
    if (opts.changed) {
      let changed = '';
      try { changed = execFileSync('git', ['-C', root, 'status', '--porcelain', '-uall', '-z'], { encoding: 'utf8', maxBuffer: 1 << 28 }); } catch { /* ignore */ }
      const touched = new Set(changed.split('\0').map((l) => l.slice(3)));
      files = files.filter((f) => touched.has(path.relative(root, f).replace(/\\/g, '/')));
    }
  }

  const errors = [];
  const used = new Set();
  for (const abs of files) {
    const rel = path.relative(root, abs).replace(/\\/g, '/');
    errors.push(...scanText(fs.readFileSync(abs, 'utf8'), rel, known, exceptions, used));
  }
  if (all) {
    for (const h of exceptions.harmless) {
      const idle = [...h.names.filter((n) => !h.in.some((file) => used.has(`${n} in ${file}`))), ...h.in.filter((file) => !h.names.some((n) => used.has(`${n} in ${file}`)))];
      for (const id of idle) errors.push({ file: 'tools/id-check.json', line: 1, id, reason: 'nothing needs this any more: take it out of harmless' });
    }
  }

  let lent = 0;
  if (!(opts.targets && opts.targets.length)) {
    const found = checkLentAssets(root, known.allowedNs);
    lent = found.files;
    const told = new Set(errors.map((e) => e.id)); // a misspelt name once is enough
    errors.push(...found.hits, ...checkServerNames(root, overrides, listFiles(root, ['minecraft/kubejs', 'minecraft/datapacks', 'suite'])).filter((e) => !told.has(e.id)));
  }

  return { ok: errors.length === 0, scanned: files.length, lent, namespaces: known.allowedNs.size, confirmedIds: names.ids.size, errors };
}

const USAGE = 'node tools/id-check.js [--changed] [--json] [<file|dir>...]';

function main() {
  const args = process.argv.slice(2);
  const wrong = args.find((a) => a.startsWith('-') && !['--changed', '--json', '--help'].includes(a));
  if (wrong || args.includes('--help')) {
    (wrong ? console.error : console.log)(`${wrong ? `unknown option ${wrong}\n` : ''}${USAGE}`);
    process.exit(wrong ? 2 : 0);
  }
  const root = path.resolve(__dirname, '..');
  const res = checkIds(root, { changed: args.includes('--changed'), targets: args.filter((a) => !a.startsWith('-')) });
  if (args.includes('--json')) {
    console.log(JSON.stringify(res, null, 2));
  } else {
    for (const e of res.errors) console.error(`ERROR: ${e.file}:${e.line} ${e.id} (${e.reason})`);
    console.log(`id-check: ${res.scanned} pack file(s) and ${res.lent} resource file(s) for other mods scanned against ${res.namespaces} enabled namespaces (${res.confirmedIds} dump IDs), ${res.errors.length} error(s)${res.ok ? ' — OK' : ' — FAILED'}`);
  }
  process.exit(res.ok ? 0 : 1);
}

module.exports = { checkIds, checkLentAssets, scanText, textsOf, loadNamespaces, loadConfirmedIds };
if (require.main === module) main();
