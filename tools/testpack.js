#!/usr/bin/env node
// Builds the friends' self-updating test pack (B-050) as a packwiz release.
//
// The release is built from a commit (HEAD by default), never from the working
// copy, so every release matches one commit of the pack (tools/testpack.json is read
// from that commit too, falling back to the working copy only before it is first
// committed). Mods come from Prism's
// own packwiz-format metadata in minecraft/mods/.index/ (decision 0004), only the
// enabled ones (reference/modlist.csv); pack files are the tracked folders listed
// in tools/testpack.json. Friends' Prism runs packwiz-installer-bootstrap before
// each launch, which downloads only what changed.
//
//   node tools/testpack.js build [--ref <commit>] [--out <dir>] [--dry-run] [--offline]
//   node tools/testpack.js instance [--out <dir>]
//
// build     writes pack.toml, index.toml, mods/*.pw.toml and the pack files into the
//           release folder (testpack.json "releaseDir", a clone of the release repo)
//           and prints what changed since the release already there. Files the last
//           release listed and this one doesn't are moved to the Recycle Bin.
//           --dry-run prints the changes and writes nothing. --offline skips the
//           Modrinth lookups (CurseForge mods then stay on CurseForge).
// instance  writes the Prism instance zip friends import once: instance.cfg with the
//           pre-launch command, mmc-pack.json and the bootstrap jar (which must be in
//           <releaseDir>/bootstrap/packwiz-installer-bootstrap.jar).
//
// Publishing (commit and push in the release folder) stays a separate, explicit step:
// see knowledge/guides/tester-pack.md.

const fs = require('fs');
const os = require('os');
const path = require('path');
const zlib = require('zlib');
const crypto = require('crypto');
const { spawnSync } = require('child_process');
const { jarStamp, isFixesJar } = require('./fixes.js');
const suite = require('./suite.js');

const ROOT = path.resolve(__dirname, '..');
const BOOTSTRAP = 'packwiz-installer-bootstrap.jar';

// ---------- small helpers (exported for tools/test-testpack.js) ----------

// A minimal TOML reader for packwiz metafiles as Prism writes them: tables,
// array tables, and key = value with strings, integers, booleans and one-line arrays.
function parseToml(text) {
  const root = {};
  let cur = root;
  const lines = text.replace(/^﻿/, '').split(/\r?\n/);
  for (let n = 0; n < lines.length; n++) {
    const line = lines[n].trim();
    if (!line || line.startsWith('#')) continue;
    let m;
    if ((m = line.match(/^\[\[\s*([^\]]+?)\s*\]\]$/))) {
      const keys = m[1].split('.');
      let t = root;
      for (const k of keys.slice(0, -1)) t = t[k] = t[k] || {};
      const last = keys[keys.length - 1];
      t[last] = Array.isArray(t[last]) ? t[last] : [];
      cur = {};
      t[last].push(cur);
      continue;
    }
    if ((m = line.match(/^\[\s*([^\]]+?)\s*\]$/))) {
      cur = root;
      for (const k of m[1].split('.')) cur = cur[k] = cur[k] || {};
      continue;
    }
    if ((m = line.match(/^([A-Za-z0-9_-]+|"[^"]*"|'[^']*')\s*=\s*(.+)$/))) {
      const key = m[1].replace(/^["']|["']$/g, '');
      let v = m[2].trim();
      const startLine = n + 1;
      // A multi-line array: join lines until its brackets close.
      while (v.startsWith('[') && !arrayClosed(v)) {
        if (++n >= lines.length) throw new Error(`TOML line ${startLine}: unterminated array`);
        v += ' ' + lines[n].trim();
      }
      cur[key] = parseValue(v.replace(/,\s*\]$/, ']'), startLine);
      continue;
    }
    throw new Error(`TOML line ${n + 1} not understood: ${line}`);
  }
  return root;
}

function parseValue(v, lineNo) {
  if (v.startsWith("'")) {
    const end = v.indexOf("'", 1);
    if (end < 0) throw new Error(`TOML line ${lineNo}: unterminated string`);
    return v.slice(1, end);
  }
  if (v.startsWith('"')) {
    let out = '';
    for (let i = 1; i < v.length; i++) {
      const c = v[i];
      if (c === '\\') {
        const e = v[++i];
        const map = { n: '\n', t: '\t', r: '\r', '"': '"', '\\': '\\' };
        if (e === 'u') { out += String.fromCharCode(parseInt(v.slice(i + 1, i + 5), 16)); i += 4; }
        else if (e in map) out += map[e];
        else throw new Error(`TOML line ${lineNo}: unknown escape \\${e}`);
      } else if (c === '"') return out;
      else out += c;
    }
    throw new Error(`TOML line ${lineNo}: unterminated string`);
  }
  if (v.startsWith('[')) {
    const inner = v.replace(/^\[|\]\s*(#.*)?$/g, '').trim();
    if (!inner) return [];
    return splitTopLevel(inner).map(s => parseValue(s.trim(), lineNo));
  }
  if (/^(true|false)$/.test(v)) return v === 'true';
  if (/^-?\d+$/.test(v)) return Number(v);
  throw new Error(`TOML line ${lineNo}: value not understood: ${v}`);
}

function arrayClosed(s) {
  let depth = 0, q = null;
  for (let i = 0; i < s.length; i++) {
    const c = s[i];
    if (q) { if (c === q && s[i - 1] !== '\\') q = null; }
    else if (c === '"' || c === "'") q = c;
    else if (c === '[') depth++;
    else if (c === ']' && --depth === 0) return true;
  }
  return false;
}

function splitTopLevel(s) {
  const parts = [];
  let q = null, start = 0;
  for (let i = 0; i < s.length; i++) {
    const c = s[i];
    if (q) { if (c === q && s[i - 1] !== '\\') q = null; }
    else if (c === '"' || c === "'") q = c;
    else if (c === ',') { parts.push(s.slice(start, i)); start = i + 1; }
  }
  if (s.slice(start).trim()) parts.push(s.slice(start));
  return parts;
}

function tomlString(s) {
  return '"' + String(s).replace(/\\/g, '\\\\').replace(/"/g, '\\"') + '"';
}

// One CSV line with quoted fields (reference/modlist.csv quotes every field).
function parseCsvLine(line) {
  const out = [];
  let i = 0;
  while (i < line.length) {
    if (line[i] === '"') {
      let v = '';
      i++;
      while (i < line.length) {
        if (line[i] === '"' && line[i + 1] === '"') { v += '"'; i += 2; }
        else if (line[i] === '"') { i++; break; }
        else v += line[i++];
      }
      out.push(v);
      if (line[i] === ',') i++;
    } else {
      const end = line.indexOf(',', i);
      out.push(end < 0 ? line.slice(i) : line.slice(i, end));
      i = end < 0 ? line.length : end + 1;
    }
  }
  return out;
}

// Patterns: "dir/" and "dir/**" match everything under dir; anything else matches exactly.
function matches(p, patterns) {
  return patterns.some(pat => {
    if (pat.endsWith('/**')) return p.startsWith(pat.slice(0, -2));
    if (pat.endsWith('/')) return p.startsWith(pat);
    return p === pat;
  });
}

// A clean packwiz metafile from Prism's parsed one. Every mod is side "both": the
// friends play single-player now, where the client runs the server too, and Prism's
// CurseForge sides are wrong (FTB Quests and Twilight Forest say "server").
// `swap` replaces a CurseForge download with an identical file on Modrinth.
function metafile(meta, swap) {
  const d = meta.download || {};
  const lines = [`name = ${tomlString(meta.name)}`, `filename = ${tomlString(meta.filename)}`, 'side = "both"', '', '[download]'];
  const upd = meta.update || {};
  if (swap) {
    lines.push(`url = ${tomlString(swap.url)}`, 'hash-format = "sha512"', `hash = ${tomlString(swap.sha512)}`,
      '', '[update]', '[update.modrinth]', `mod-id = ${tomlString(swap.projectId)}`, `version = ${tomlString(swap.versionId)}`);
  } else if (d.mode === 'metadata:curseforge') {
    const cf = upd.curseforge;
    if (!cf || !cf['file-id'] || !cf['project-id']) throw new Error(`${meta.filename}: CurseForge metadata without file and project IDs`);
    lines.push(`hash-format = ${tomlString(d['hash-format'])}`, `hash = ${tomlString(d.hash)}`, 'mode = "metadata:curseforge"',
      '', '[update]', '[update.curseforge]', `file-id = ${cf['file-id']}`, `project-id = ${cf['project-id']}`);
  } else {
    if (!d.url || !d.hash) throw new Error(`${meta.filename}: no download URL or hash`);
    lines.push(`url = ${tomlString(d.url)}`, `hash-format = ${tomlString(d['hash-format'])}`, `hash = ${tomlString(d.hash)}`);
    if (upd.modrinth) lines.push('', '[update]', '[update.modrinth]', `mod-id = ${tomlString(upd.modrinth['mod-id'])}`, `version = ${tomlString(upd.modrinth.version)}`);
  }
  return lines.join('\n') + '\n';
}

function sha256(buf) { return crypto.createHash('sha256').update(buf).digest('hex'); }

function indexToml(entries) {
  const out = ['hash-format = "sha256"', ''];
  for (const e of [...entries].sort((a, b) => (a.path < b.path ? -1 : 1))) {
    out.push('[[files]]', `file = ${tomlString(e.path)}`, `hash = ${tomlString(sha256(e.data))}`);
    if (e.metafile) out.push('metafile = true');
    if (e.preserve) out.push('preserve = true');
    out.push('');
  }
  return out.join('\n');
}

function packToml({ name, author, version, indexData, minecraft, neoforge }) {
  return [
    `name = ${tomlString(name)}`, `author = ${tomlString(author)}`, `version = ${tomlString(version)}`, 'pack-format = "packwiz:1.1.0"', '',
    '[index]', 'file = "index.toml"', 'hash-format = "sha256"', `hash = ${tomlString(sha256(indexData))}`, '',
    '[versions]', `minecraft = ${tomlString(minecraft)}`, `neoforge = ${tomlString(neoforge)}`, '',
  ].join('\n');
}

// A zip writer (deflate) with forward-slash entry names, which every launcher reads.
function zipFiles(files) {
  const locals = [], central = [];
  let offset = 0;
  for (const [name, raw] of files) {
    const data = zlib.deflateRawSync(raw);
    const nameBuf = Buffer.from(name, 'utf8');
    const crc = zlib.crc32(raw);
    const local = Buffer.alloc(30);
    // DOS date 0x0021 is 1980-01-01, the earliest valid date (0 is not a date at all).
    local.writeUInt32LE(0x04034b50, 0); local.writeUInt16LE(20, 4); local.writeUInt16LE(0x0800, 6); local.writeUInt16LE(8, 8);
    local.writeUInt16LE(0x0021, 12);
    local.writeUInt32LE(crc, 14); local.writeUInt32LE(data.length, 18); local.writeUInt32LE(raw.length, 22); local.writeUInt16LE(nameBuf.length, 26);
    const head = Buffer.alloc(46);
    head.writeUInt32LE(0x02014b50, 0); head.writeUInt16LE(20, 4); head.writeUInt16LE(20, 6); head.writeUInt16LE(0x0800, 8); head.writeUInt16LE(8, 10);
    head.writeUInt16LE(0x0021, 14);
    head.writeUInt32LE(crc, 16); head.writeUInt32LE(data.length, 20); head.writeUInt32LE(raw.length, 24); head.writeUInt16LE(nameBuf.length, 28);
    head.writeUInt32LE(offset, 42);
    locals.push(local, nameBuf, data);
    central.push(head, nameBuf);
    offset += 30 + nameBuf.length + data.length;
  }
  const dir = Buffer.concat(central);
  const end = Buffer.alloc(22);
  end.writeUInt32LE(0x06054b50, 0); end.writeUInt16LE(files.length, 8); end.writeUInt16LE(files.length, 10);
  end.writeUInt32LE(dir.length, 12); end.writeUInt32LE(offset, 16);
  return Buffer.concat([...locals, dir, end]);
}

function instanceCfg({ instanceName, packUrl, memoryMb }) {
  // Prism runs the pre-launch command in the instance's game folder and waits for it;
  // a non-zero exit stops the launch. No -g: the installer's window shows progress, asks
  // for a manual download if a CurseForge author blocks third-party downloads, and on an
  // error lets the friend quit or continue without updating (with -g every error quits).
  // The working folder is the game folder, so the jar needs no path. Prism stores
  // settings in Qt's INI format, which drops bare quotes: wrap the value in quotes and
  // escape the inner ones (Qt reads that back as the plain command), so a Java path
  // with spaces survives.
  const cmd = `"$INST_JAVA" -jar ${BOOTSTRAP} ${packUrl}`;
  const iniValue = '"' + cmd.replace(/\\/g, '\\\\').replace(/"/g, '\\"') + '"';
  return [
    '[General]',
    'ConfigVersion=1.3',
    'InstanceType=OneSix',
    `name=${instanceName}`,
    'iconKey=default',
    'OverrideCommands=true',
    `PreLaunchCommand=${iniValue}`,
    'OverrideMemory=true',
    `MaxMemAlloc=${memoryMb}`,
    'MinMemAlloc=512',
    'AutomaticJava=true',
    '',
  ].join('\r\n');
}

// ---------- git access ----------

function git(args, opts = {}) {
  const r = spawnSync('git', args, { cwd: ROOT, maxBuffer: 1 << 30, ...opts });
  if (r.status !== 0) throw new Error(`git ${args.join(' ')} failed: ${String(r.stderr).trim()}`);
  return r.stdout;
}

function lsTree(ref) {
  const out = git(['ls-tree', '-r', '-z', '--full-tree', ref, '--', 'minecraft/', 'reference/modlist.csv', 'mmc-pack.json']).toString('utf8');
  return out.split('\0').filter(Boolean).map(l => {
    const [meta, p] = l.split('\t');
    const [, type, sha] = meta.split(' ');
    return { path: p, type, sha };
  }).filter(e => e.type === 'blob');
}

function readBlobs(shas) {
  const input = shas.join('\n') + '\n';
  const out = git(['cat-file', '--batch'], { input });
  const blobs = new Map();
  let pos = 0;
  for (const sha of shas) {
    const nl = out.indexOf(10, pos);
    const header = out.slice(pos, nl).toString('utf8').split(' ');
    if (header[0] !== sha || header[1] !== 'blob') throw new Error(`git cat-file: unexpected header ${header.join(' ')}`);
    const size = Number(header[2]);
    blobs.set(sha, out.slice(nl + 1, nl + 1 + size));
    pos = nl + 1 + size + 1;
  }
  return blobs;
}

// ---------- Modrinth ----------

async function modrinthBySha1(sha1) {
  const r = await fetch(`https://api.modrinth.com/v2/version_file/${sha1}?algorithm=sha1`, { headers: { 'User-Agent': 'packwiz-release-builder/1.0' } });
  if (r.status === 404) return null;
  if (!r.ok) throw new Error(`Modrinth lookup failed: HTTP ${r.status}`);
  const v = await r.json();
  const f = v.files.find(x => x.hashes && x.hashes.sha1 === sha1);
  if (!f) return null;
  return { url: f.url, sha512: f.hashes.sha512, projectId: v.project_id, versionId: v.id };
}

// ---------- build ----------

// Settings from the commit being built, so a release never mixes a commit's pack files
// with uncommitted include, exclude or preserve lists.
function loadConfig(ref = 'HEAD') {
  const r = spawnSync('git', ['show', `${ref}:tools/testpack.json`], { cwd: ROOT, maxBuffer: 1 << 24 });
  if (r.status === 0) return JSON.parse(r.stdout.toString('utf8'));
  console.log(`Note: tools/testpack.json is not in ${ref}; using the working copy.`);
  return JSON.parse(fs.readFileSync(path.join(__dirname, 'testpack.json'), 'utf8'));
}

function readOldIndex(outDir) {
  const p = path.join(outDir, 'index.toml');
  if (!fs.existsSync(p)) return new Map();
  const t = parseToml(fs.readFileSync(p, 'utf8'));
  return new Map((t.files || []).map(f => [f.file, f.hash]));
}

// The Faetouched Fixes jar as a release entry: refused unless its source stamp equals <ref>:fixes.
function fixesJarEntry(file, ref, modsDir) {
  const p = path.join(modsDir, file);
  if (!fs.existsSync(p)) throw new Error(`${file} is enabled in reference/modlist.csv but not in ${modsDir}`);
  const buf = fs.readFileSync(p);
  const stamp = jarStamp(buf);
  const r = spawnSync('git', ['rev-parse', `${ref}:fixes`], { cwd: ROOT, encoding: 'utf8' });
  const want = r.status === 0 ? r.stdout.trim() : null;
  if (!want) throw new Error(`${file} is enabled but ${ref} has no fixes/ folder`);
  if (stamp !== want) throw new Error(`${file} was built from fixes/ tree ${stamp || '(no stamp)'}, not ${ref}'s ${want}: run node tools/fixes.js build and install at that commit`);
  return { path: 'mods/' + file, data: buf, name: 'Faetouched Fixes' };
}

// Completeness guard: ensures a pack release can never silently drop an active suite mod or Faetouched Fixes.
function checkRequiredCustomMods(entries, suiteMods = suite.SUITE_MODS) {
  const bundledFiles = entries.map((e) => path.posix.basename(e.path));
  const missingSuite = suiteMods
    .filter((m) => !m.notInstalled)
    .filter((m) => !bundledFiles.some((f) => { const mod = suite.suiteModOfJar(f); return mod && mod.id === m.id; }))
    .map((m) => m.id);
  if (missingSuite.length) {
    throw new Error(`release is missing active systems suite mod(s): ${missingSuite.join(', ')} (run node tools/suite.js check, install, and commit reference/modlist.csv)`);
  }
  if (!bundledFiles.some(isFixesJar)) {
    throw new Error('release is missing Faetouched Fixes (run node tools/fixes.js check, install, and commit reference/modlist.csv)');
  }
}

// The systems suite's mods (B-094) likewise: plain files, only when built from this release's suite/.
// without suite/spike/ (tools/suite.js sourceTree), the same rule as Faetouched Fixes'.
function suiteJarEntry(file, ref, modsDir) {
  const mod = suite.suiteModOfJar(file);
  const p = path.join(modsDir, file);
  if (!fs.existsSync(p)) throw new Error(`${file} is enabled in reference/modlist.csv but not in ${modsDir}`);
  const buf = fs.readFileSync(p);
  const stamp = suite.jarStamp(buf);
  const want = suite.sourceTree(ROOT, ref);
  if (!want) throw new Error(`${file} is enabled but ${ref} has no suite/ build`);
  if (stamp !== want) throw new Error(`${file} was built from suite/ tree ${stamp || '(no stamp)'}, not ${ref}'s ${want}: run node tools/suite.js check and install at that commit`);
  return { path: 'mods/' + file, data: buf, name: mod ? mod.name : file };
}

async function build({ ref, outDir, dryRun, offline }) {
  const cfg = loadConfig(ref);
  const sha = git(['rev-parse', '--short', ref]).toString().trim();
  const date = git(['log', '-1', '--format=%cs', ref]).toString().trim();
  const tree = lsTree(ref);
  const byPath = new Map(tree.map(e => [e.path, e]));
  const blobs = readBlobs([...new Set(tree.map(e => e.sha))]);
  const read = p => { const e = byPath.get(p); if (!e) throw new Error(`${p} is not in ${ref}`); return blobs.get(e.sha); };

  // Versions from mmc-pack.json.
  const mmc = JSON.parse(read('mmc-pack.json').toString('utf8'));
  const comp = uid => (mmc.components.find(c => c.uid === uid) || {}).version;
  const minecraft = comp('net.minecraft'), neoforge = comp('net.neoforged');
  if (!minecraft || !neoforge) throw new Error('mmc-pack.json has no Minecraft or NeoForge version');

  // Enabled jars from reference/modlist.csv.
  const csv = read('reference/modlist.csv').toString('utf8').split(/\r?\n/).filter(Boolean);
  const head = parseCsvLine(csv[0]);
  const col = k => { const i = head.indexOf(k); if (i < 0) throw new Error(`modlist.csv has no ${k} column`); return i; };
  const fileCol = col('file'), enCol = col('enabled');
  const enabled = new Set(), disabled = new Set();
  for (const l of csv.slice(1)) {
    const r = parseCsvLine(l);
    (r[enCol] === 'True' ? enabled : disabled).add(r[fileCol].replace(/\.disabled$/, ''));
  }

  const entries = [];
  const notes = [];
  // Mods.
  const swaps = [];
  for (const e of tree.filter(e => e.path.startsWith('minecraft/mods/.index/') && e.path.endsWith('.pw.toml'))) {
    const meta = parseToml(blobs.get(e.sha).toString('utf8'));
    if (disabled.has(meta.filename)) continue;
    if (!enabled.has(meta.filename)) throw new Error(`${e.path}: ${meta.filename} is not in reference/modlist.csv (rerun tools/modlist.ps1 and commit)`);
    let swap = null;
    if (meta.download && meta.download.mode === 'metadata:curseforge') {
      if (!offline && meta.download['hash-format'] === 'sha1') swap = await modrinthBySha1(meta.download.hash);
      if (swap) swaps.push(meta.name); else notes.push(`stays on CurseForge: ${meta.name} (${meta.filename})`);
    }
    entries.push({ path: 'mods/' + path.posix.basename(e.path), data: Buffer.from(metafile(meta, swap), 'utf8'), metafile: true, name: meta.name });
  }
  // The pack's own fix mod (B-079, decision 0017) has no download source: its jar ships as a plain
  // file, and only when it was built from this release's fixes/ (its source stamp).
  for (const f of [...enabled].filter(isFixesJar)) {
    entries.push(fixesJarEntry(f, ref, path.join(ROOT, 'minecraft', 'mods')));
  }
  // The systems suite's mods (B-094) likewise: plain files, only when built from this release's suite/.
  for (const f of [...enabled].filter(f => suite.suiteModOfJar(f))) {
    entries.push(suiteJarEntry(f, ref, path.join(ROOT, 'minecraft', 'mods')));
  }
  checkRequiredCustomMods(entries);
  const modCount = entries.length;
  const missing = [...enabled].filter(f => !isFixesJar(f) && !suite.suiteModOfJar(f) && !entries.some(x => x.data.toString().includes(tomlString(f))));
  if (missing.length) throw new Error(`enabled jars with no metadata in mods/.index (no download source): ${missing.join(', ')}`);

  // Pack files.
  for (const e of tree) {
    if (!matches(e.path, cfg.include) || matches(e.path, cfg.exclude)) continue;
    entries.push({ path: e.path.replace(/^minecraft\//, ''), data: blobs.get(e.sha), preserve: matches(e.path, cfg.preserve) });
  }

  const indexData = Buffer.from(indexToml(entries), 'utf8');
  const version = `${date}-${sha}`;
  const pack = Buffer.from(packToml({ name: cfg.name, author: cfg.author, version, indexData, minecraft, neoforge }), 'utf8');

  // What changed since the release already in outDir.
  const old = readOldIndex(outDir);
  const now = new Map(entries.map(e => [e.path, sha256(e.data)]));
  const added = [...now.keys()].filter(p => !old.has(p));
  const removed = [...old.keys()].filter(p => !now.has(p));
  const changed = [...now.keys()].filter(p => old.has(p) && old.get(p) !== now.get(p));
  const label = p => { const x = entries.find(e => e.path === p); return x && x.name ? `${x.name} (${p})` : p; };

  console.log(`Release ${version}: ${modCount} mods, ${entries.length - modCount} pack files, Minecraft ${minecraft}, NeoForge ${neoforge}`);
  if (swaps.length) console.log(`From Modrinth instead of CurseForge (identical files): ${swaps.join(', ')}`);
  for (const n of notes) console.log(n);
  if (!old.size) console.log(`No release in ${outDir} yet: everything is new.`);
  else {
    console.log(`Changes since the release in ${outDir}: ${added.length} added, ${changed.length} changed, ${removed.length} removed`);
    for (const p of added) console.log(`  + ${label(p)}`);
    for (const p of changed) console.log(`  ~ ${label(p)}`);
    for (const p of removed) console.log(`  - ${p}`);
  }
  // --no-optional-locks: never take .git/index.lock, which parallel sessions' commits need.
  const dirty = git(['--no-optional-locks', 'status', '--porcelain', '--', ...cfg.include, 'minecraft/mods/.index/', 'reference/modlist.csv', 'fixes/', 'suite/']).toString().trim();
  if (dirty) console.log(`Note: ${dirty.split('\n').length} pack files have uncommitted changes in the working copy; the release uses ${ref}'s versions.`);
  if (dryRun) { console.log('Dry run: nothing written.'); return; }

  if (!fs.existsSync(outDir)) throw new Error(`release folder ${outDir} does not exist (clone the release repository there first)`);
  for (const e of entries) {
    const p = path.join(outDir, ...e.path.split('/'));
    fs.mkdirSync(path.dirname(p), { recursive: true });
    fs.writeFileSync(p, e.data);
  }
  fs.writeFileSync(path.join(outDir, 'index.toml'), indexData);
  fs.writeFileSync(path.join(outDir, 'pack.toml'), pack);
  // Only files the last release listed, inside the release folder, and never one whose
  // name differs from a new file's only in case: on Windows that is the new file itself.
  const nowLower = new Set([...now.keys()].map(p => p.toLowerCase()));
  // The file on disk keeps its old case, and the release clone's git ignores case, so
  // GitHub would keep serving the old name while index.toml asks for the new one.
  for (const p of removed.filter(p => nowLower.has(p.toLowerCase()))) {
    const to = [...now.keys()].find(n => n.toLowerCase() === p.toLowerCase());
    console.log(`WARNING: ${p} was renamed to ${to} (case only): before committing, run  git -C "${outDir}" mv -f "${p}" "${to}"`);
  }
  const root = path.resolve(outDir) + path.sep;
  const gone = removed.filter(p => !nowLower.has(p.toLowerCase())).map(p => path.resolve(outDir, ...p.split('/'))).filter(p => {
    if (!p.startsWith(root)) throw new Error(`the old index lists ${p}, outside the release folder`);
    return fs.existsSync(p);
  });
  if (gone.length) {
    const r = spawnSync('powershell', ['-NoProfile', '-ExecutionPolicy', 'Bypass', '-File', path.join(__dirname, 'recycle.ps1'), ...gone], { stdio: 'inherit' });
    if (r.status !== 0) throw new Error('recycling removed files failed');
  }
  console.log(`Written to ${outDir}.`);
}

function instance({ outDir }) {
  const cfg = loadConfig('HEAD');
  const jar = path.join(outDir, 'bootstrap', BOOTSTRAP);
  if (!fs.existsSync(jar)) throw new Error(`${jar} is missing: put the packwiz-installer-bootstrap release jar there`);
  const mmc = git(['show', 'HEAD:mmc-pack.json']);
  const zip = zipFiles([
    ['instance.cfg', Buffer.from(instanceCfg(cfg), 'utf8')],
    ['mmc-pack.json', mmc],
    [`minecraft/${BOOTSTRAP}`, fs.readFileSync(jar)],
  ]);
  const out = path.join(outDir, cfg.instanceZip);
  fs.writeFileSync(out, zip);
  console.log(`Wrote ${out} (${zip.length} bytes).`);
}

async function main() {
  const [cmd, ...rest] = process.argv.slice(2);
  const arg = k => { const i = rest.indexOf(k); return i >= 0 ? rest[i + 1] : undefined; };
  const outDir = path.resolve(arg('--out') || loadConfig(arg('--ref') || 'HEAD').releaseDir);
  if (cmd === 'build') await build({ ref: arg('--ref') || 'HEAD', outDir, dryRun: rest.includes('--dry-run'), offline: rest.includes('--offline') });
  else if (cmd === 'instance') instance({ outDir });
  else { console.log('Usage: node tools/testpack.js build [--ref <commit>] [--out <dir>] [--dry-run] [--offline] | instance [--out <dir>]'); process.exit(2); }
}

if (require.main === module) main().catch(e => { console.error('testpack: ' + e.message); process.exit(1); });

module.exports = { parseToml, tomlString, parseCsvLine, matches, metafile, indexToml, packToml, zipFiles, instanceCfg, fixesJarEntry, suiteJarEntry, checkRequiredCustomMods, modrinthBySha1 };
