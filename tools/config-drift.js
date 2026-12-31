// Config drift after mod updates: which config keys appeared, vanished or
// changed default since the pack last touched each config file on purpose.
//
//   node tools/config-drift.js [--live <instance>] [--out <report.md>] [--json <file>]
//                              [--file <text>] [--map <json>] [--no-jars]
//
// Three sources, none of them complete on its own:
//   git      every committed version of each file under minecraft/config and
//            defaultconfigs, with the owning mod's version at that commit
//            (reference/modlist.csv as committed).
//   live     the file as it is now in the instance (--live, default: this
//            checkout). The game rewrites most configs on launch, so this is
//            what the installed jar generates, once the game has run with it.
//   the jar  the names in its class files (does it still know a key?) and any
//            default config file it ships.
//
// The baseline of a file is its newest commit in which the owning mod's version
// did not change: a commit that changes a config together with its mod's
// version is read as the game rewriting the file, not as the pack's choice. A
// file whose mod can't be named uses its last commit.
//
// Defaults are only known where the file records them (`# Default: x` comment
// lines, which NeoForge writes for numbers and some mods write themselves) or
// where the jar ships a default file. Defaults set in code are not read.
//
// Exit 0: ran. 2: couldn't run. The report says what was not looked at.
const fs = require('fs');
const path = require('path');
const { spawnSync } = require('child_process');
const { readEntries, readEntry } = require('./jar');
const { closedWhy } = require('./closed-jars');

const CONFIG_ROOTS = ['minecraft/config', 'minecraft/defaultconfigs', 'defaultconfigs'];
const norm = (s) => s.toLowerCase().replace(/[^a-z0-9]/g, '');

// ---------------------------------------------------------------- parsers
// Every parser returns a list of { path: [..], value, def } leaves. Values stay
// text: the question is whether they differ, never what they mean.

// Where a TOML value ends: brackets and strings can run over several lines.
function tomlOpen(text) {
  let depth = 0;
  let quote = null;
  for (let i = 0; i < text.length; i++) {
    const three = text.substr(i, 3);
    if (quote) {
      if (quote.length === 3 ? three === quote : text[i] === quote) {
        i += quote.length - 1;
        quote = null;
      } else if (text[i] === '\\' && quote[0] === '"') i++;
    } else if (three === '"""' || three === "'''") {
      quote = three;
      i += 2;
    } else if (text[i] === '"' || text[i] === "'") quote = text[i];
    else if (text[i] === '[' || text[i] === '{') depth++;
    else if (text[i] === ']' || text[i] === '}') depth--;
    else if (text[i] === '#') {
      // A comment ends the line; the rest of a multi-line value starts after it.
      const nl = text.indexOf('\n', i);
      if (nl < 0) break;
      i = nl;
    }
  }
  return depth > 0 || (quote !== null && quote.length === 3);
}

// Removes comments that sit outside strings, then tidies the spacing.
function tomlValue(text) {
  let out = '';
  let quote = null;
  for (let i = 0; i < text.length; i++) {
    const c = text[i];
    if (quote) {
      if (c === '\\' && quote === '"') out += c + (text[++i] || '');
      else {
        if (c === quote) quote = null;
        out += c;
      }
    } else if (c === '#') {
      const nl = text.indexOf('\n', i);
      if (nl < 0) break;
      i = nl - 1;
    } else {
      if (c === '"' || c === "'") quote = c;
      out += c;
    }
  }
  return out.replace(/\s+/g, ' ').trim();
}

// `a."b.c".d` to ['a', 'b.c', 'd'].
function tomlKey(text) {
  const parts = [];
  let cur = '';
  let quote = null;
  for (const c of text.trim()) {
    if (quote) {
      if (c === quote) quote = null;
      else cur += c;
    } else if (c === '"' || c === "'") quote = c;
    else if (c === '.') {
      parts.push(cur.trim());
      cur = '';
    } else cur += c;
  }
  parts.push(cur.trim());
  return parts;
}

// The first `=` outside quotes.
function assignAt(line) {
  let quote = null;
  for (let i = 0; i < line.length; i++) {
    const c = line[i];
    if (quote) {
      if (c === quote) quote = null;
    } else if (c === '"' || c === "'") quote = c;
    else if (c === '=') return i;
  }
  return -1;
}

const DEFAULT_LINE = /^[#;/!\s]*default(?:\s+value)?\s*[:=]\s*(.*?)\s*$/i;
const defaultIn = (comments) => {
  for (const c of comments) {
    const m = DEFAULT_LINE.exec(c);
    if (m) return m[1];
  }
  return undefined;
};

function parseToml(text) {
  const out = [];
  const lines = text.split('\n');
  let table = [];
  let comments = [];
  for (let i = 0; i < lines.length; i++) {
    const line = lines[i].trim();
    if (!line) {
      comments = [];
      continue;
    }
    if (line[0] === '#') {
      comments.push(line);
      continue;
    }
    const header = /^\[\[?([^\]]+)\]\]?\s*(#.*)?$/.exec(line);
    if (header && assignAt(line) < 0) {
      table = tomlKey(header[1]);
      comments = [];
      continue;
    }
    const eq = assignAt(line);
    if (eq < 0) continue;
    let value = line.slice(eq + 1);
    while (tomlOpen(value) && i + 1 < lines.length) value += '\n' + lines[++i];
    out.push({ path: [...table, ...tomlKey(line.slice(0, eq))], value: tomlValue(value), def: defaultIn(comments) });
    comments = [];
  }
  return out;
}

// .properties, .ini and old Forge .cfg: `key=value` lines, sections in ini.
function parseLines(text, sections) {
  const out = [];
  let section = [];
  let comments = [];
  for (const raw of text.split('\n')) {
    const line = raw.trim();
    if (!line) {
      comments = [];
      continue;
    }
    if (/^[#;!]/.test(line) || line.startsWith('//')) {
      comments.push(line);
      continue;
    }
    const head = sections && /^\[(.+)\]$/.exec(line);
    if (head) {
      section = [head[1].trim()];
      continue;
    }
    // A key may hold an escaped separator: `mod\:sound=1` in a .properties file.
    const m = /^((?:\\.|[^=:\\])+?)\s*[=:]\s*(.*)$/.exec(line);
    if (!m) continue;
    out.push({ path: [...section, m[1].trim().replace(/\\(.)/g, '$1')], value: m[2].trim(), def: defaultIn(comments) });
    comments = [];
  }
  return out;
}

// JSON, JSON with comments and JSON5: comments, single quotes, bare keys and
// trailing commas are all accepted. Arrays are one leaf: an entry added to a
// list is a changed value, not a new key.
function parseJson(text) {
  let i = 0;
  const fail = (what) => {
    throw new Error(`${what} at character ${i}`);
  };
  const skip = () => {
    for (;;) {
      while (i < text.length && /\s/.test(text[i])) i++;
      if (text.startsWith('//', i) || text[i] === '#') {
        const nl = text.indexOf('\n', i);
        i = nl < 0 ? text.length : nl;
      } else if (text.startsWith('/*', i)) {
        const end = text.indexOf('*/', i);
        i = end < 0 ? text.length : end + 2;
      } else return;
    }
  };
  const string = () => {
    const quote = text[i++];
    let s = '';
    while (i < text.length && text[i] !== quote) {
      if (text[i] === '\\') {
        const c = text[++i];
        if (c === 'u') {
          s += String.fromCharCode(parseInt(text.substr(i + 1, 4), 16));
          i += 4;
        } else s += { n: '\n', t: '\t', r: '\r', b: '\b', f: '\f' }[c] ?? c;
        i++;
      } else s += text[i++];
    }
    if (i >= text.length) fail('unfinished string');
    i++;
    return s;
  };
  const bare = (stop) => {
    const start = i;
    while (i < text.length && !stop.test(text[i])) i++;
    if (i === start) fail('unexpected character');
    return text.slice(start, i);
  };
  const value = () => {
    skip();
    const c = text[i];
    if (c === '{') {
      i++;
      const obj = {};
      for (;;) {
        skip();
        if (text[i] === '}') {
          i++;
          return obj;
        }
        const key = text[i] === '"' || text[i] === "'" ? string() : bare(/[\s:]/);
        skip();
        if (text[i++] !== ':') fail('expected ":"');
        obj[key] = value();
        skip();
        if (text[i] === ',') i++;
        else if (text[i] !== '}') fail('expected "," or "}"');
      }
    }
    if (c === '[') {
      i++;
      const arr = [];
      for (;;) {
        skip();
        if (text[i] === ']') {
          i++;
          return arr;
        }
        arr.push(value());
        skip();
        if (text[i] === ',') i++;
        else if (text[i] !== ']') fail('expected "," or "]"');
      }
    }
    if (c === '"' || c === "'") return string();
    if (c === undefined) fail('unexpected end');
    const word = bare(/[\s,}\]]/);
    if (word === 'true') return true;
    if (word === 'false') return false;
    if (word === 'null') return null;
    return /^[-+]?(\d|\.\d)/.test(word) && !Number.isNaN(Number(word)) ? Number(word) : word;
  };
  const root = value();
  skip();
  if (i < text.length) fail('text after the end');
  const out = [];
  const walk = (node, at) => {
    if (node && typeof node === 'object' && !Array.isArray(node)) {
      const keys = Object.keys(node);
      if (!keys.length && at.length) out.push({ path: at, value: '{}' });
      for (const k of keys) walk(node[k], [...at, k]);
    } else out.push({ path: at.length ? at : ['(root)'], value: JSON.stringify(node) });
  };
  walk(root, []);
  return out;
}

const PARSERS = {
  toml: parseToml,
  json: parseJson,
  json5: parseJson,
  jsonc: parseJson,
  properties: (t) => parseLines(t, false),
  ini: (t) => parseLines(t, true),
  cfg: (t) => parseLines(t, true),
};

// A file's leaves by display key, or null when its format isn't read.
function parseConfig(name, text) {
  const parser = PARSERS[path.extname(name).slice(1).toLowerCase()];
  if (!parser) return null;
  const keys = new Map();
  if (!text.trim()) return keys;
  for (const leaf of parser(text.replace(/^﻿/, '').replace(/\r/g, ''))) {
    keys.set(leaf.path.join('.'), leaf);
  }
  return keys;
}

// ---------------------------------------------------------------- compare
function diffKeys(before, after) {
  const d = { appeared: [], vanished: [], defaultChanged: [], valueChanged: [] };
  for (const [key, leaf] of after) {
    const old = before.get(key);
    if (!old) d.appeared.push({ key, value: leaf.value, def: leaf.def });
    else {
      if (old.def !== undefined && leaf.def !== undefined && old.def !== leaf.def) {
        d.defaultChanged.push({ key, from: old.def, to: leaf.def, value: leaf.value, kept: old.value === leaf.value });
      }
      if (old.value !== leaf.value) d.valueChanged.push({ key, from: old.value, to: leaf.value });
    }
  }
  for (const [key, leaf] of before) if (!after.has(key)) d.vanished.push({ key, value: leaf.value });
  return d;
}

// ---------------------------------------------------------------- mod list
function parseCsv(text) {
  const rows = [];
  let row = [];
  let cell = '';
  let quoted = false;
  const src = text.replace(/^﻿/, '');
  for (let i = 0; i < src.length; i++) {
    const c = src[i];
    if (quoted) {
      if (c === '"' && src[i + 1] === '"') {
        cell += '"';
        i++;
      } else if (c === '"') quoted = false;
      else cell += c;
    } else if (c === '"') quoted = true;
    else if (c === ',') {
      row.push(cell);
      cell = '';
    } else if (c === '\n' || c === '\r') {
      if (c === '\r' && src[i + 1] === '\n') i++;
      row.push(cell);
      cell = '';
      if (row.length > 1 || row[0]) rows.push(row);
      row = [];
    } else cell += c;
  }
  if (cell || row.length) rows.push([...row, cell]);
  const head = rows.shift() || [];
  return rows.map((r) => Object.fromEntries(head.map((h, i) => [h, r[i] ?? ''])));
}

// Mod ID to { id, name, version, enabled, file }.
function readModlist(text) {
  // Two rows can claim one mod ID: a jar can list several IDs (an add-on that
  // also lists `jei` must not give JEI its version), and a disabled mod can sit
  // beside the enabled one that replaced it. Enabled rows win, then the row
  // that names the ID first.
  const mods = new Map();
  const rows = parseCsv(text).map((row) => ({ row, enabled: /^true$/i.test(row.enabled), ids: (row.mod_ids || '').split(/[;,|\s]+/).filter(Boolean) }));
  for (const wantEnabled of [true, false]) {
    for (const first of [true, false]) {
      for (const { row, enabled, ids } of rows) {
        if (enabled !== wantEnabled) continue;
        for (const id of first ? ids.slice(0, 1) : ids.slice(1)) {
          if (!mods.has(id)) mods.set(id, { id, name: row.name, version: row.version, enabled, file: row.file });
        }
      }
    }
  }
  return mods;
}

const SUFFIX = /(common|client|server|startup|config|configs|cfg|settings|options|world|main|general|mixin|mixins)$/;

// Names the mod a config file belongs to from its first folder or file name.
// Returns { id, how }: 'exact', 'suffix' (an ending such as -common or -entries
// dropped) or 'map' (from the map file). There is no looser guess: a name that
// merely starts with a mod ID is usually another mod's (create_central_kitchen
// is not create).
function mapFile(rel, mods, overrides = {}) {
  for (const [prefix, id] of Object.entries(overrides)) {
    if (rel.startsWith(prefix)) return id ? { id, how: 'map' } : null;
  }
  const first = rel.split('/')[0];
  const stem = rel.includes('/') ? first : first.split('.')[0];
  const ids = new Map();
  for (const m of mods.values()) ids.set(norm(m.id), m.id);
  for (const m of mods.values()) if (m.name && !ids.has(norm(m.name))) ids.set(norm(m.name), m.id);
  const parts = stem.split('-');
  for (let k = parts.length; k > 0; k--) {
    let name = norm(parts.slice(0, k).join('-'));
    if (ids.has(name)) return { id: ids.get(name), how: k === parts.length ? 'exact' : 'suffix' };
    while (SUFFIX.test(name) && name.replace(SUFFIX, '')) {
      name = name.replace(SUFFIX, '');
      if (ids.has(name)) return { id: ids.get(name), how: 'suffix' };
    }
  }
  return null;
}

// ---------------------------------------------------------------- jars
// The Utf8 constants of a class file: string literals, field and method names.
function classStrings(buf, into) {
  if (buf.length < 10 || buf.readUInt32BE(0) !== 0xcafebabe) return;
  const count = buf.readUInt16BE(8);
  let p = 10;
  for (let i = 1; i < count; i++) {
    const tag = buf[p];
    if (tag === 1) {
      const len = buf.readUInt16BE(p + 1);
      if (len <= 160) into(buf.toString('utf8', p + 3, p + 3 + len));
      p += 3 + len;
    } else if (tag === 5 || tag === 6) {
      p += 9;
      i++;
    } else if (tag === 3 || tag === 4 || (tag >= 9 && tag <= 12) || tag === 17 || tag === 18) p += 5;
    else if (tag === 15) p += 4;
    else if (tag === 7 || tag === 8 || tag === 16 || tag === 19 || tag === 20) p += 3;
    else throw new Error(`unknown constant tag ${tag}`);
  }
}

// What a jar knows: every name in its classes (and those of the jars inside
// it), whole and split at dots and slashes (Lithium's options are the package
// names of its mixins), the keys of the config-like files it ships, and those
// files themselves, which could be defaults. shut: why its classes were not read
// (closed-jars.js), so its names say nothing about a key it doesn't hold.
function readJar(file) {
  const names = new Set();
  const texts = [];
  const stats = { classes: 0, skipped: 0 };
  const add = (s) => {
    names.add(norm(s));
    if (/[./$]/.test(s)) for (const part of s.split(/[./$]/)) names.add(norm(part));
  };
  const shut = closedWhy(fs.readFileSync(file));
  const walk = (buf, label, closed) => {
    for (const entry of readEntries(buf)) {
      if (entry.name.endsWith('/')) continue;
      const ext = path.extname(entry.name).slice(1).toLowerCase();
      const nested = ext === 'jar';
      if ((ext !== 'class' || closed) && !nested && !PARSERS[ext]) continue;
      try {
        const data = readEntry(buf, entry);
        if (nested) walk(data, `${label}!${entry.name}`, closed || closedWhy(data));
        else if (ext === 'class') {
          classStrings(data, add);
          stats.classes++;
        } else if (!/^data\//.test(entry.name) && !/^assets\/[^/]+\/.+\//.test(entry.name) && !/^META-INF\//.test(entry.name)) {
          // Outside data and the asset folders: a default config or a list of options.
          texts.push({ name: entry.name, base: path.basename(entry.name).toLowerCase(), data });
          try {
            for (const leaf of parseConfig(entry.name, data.toString('utf8')).values()) for (const part of leaf.path) add(part);
          } catch (err) {
            stats.skipped++;
          }
        }
      } catch (err) {
        stats.skipped++;
      }
    }
  };
  walk(fs.readFileSync(file), path.basename(file), shut);
  return { names, texts, stats, shut };
}

// Keys that are data, not settings: resource IDs, numbers, list positions.
const isDataKey = (leaf) => leaf === '(root)' || /[:/]/.test(leaf) || /^[\d.\-]+$/.test(leaf) || norm(leaf).length < 3;

// The file's keys whose last segment appears nowhere in the jar's names.
function unknownToJar(keys, jar) {
  const checked = [];
  const missing = [];
  for (const [key, leaf] of keys) {
    const last = leaf.path[leaf.path.length - 1];
    if (isDataKey(last)) continue;
    checked.push(key);
    if (!jar.names.has(norm(last))) missing.push({ key, last });
  }
  return { checked: checked.length, missing };
}

// ---------------------------------------------------------------- git
function git(repo, args, input) {
  const r = spawnSync('git', ['-C', repo, ...args], { input, maxBuffer: 1 << 30 });
  if (r.status !== 0) throw new Error(`git ${args.join(' ')}: ${String(r.stderr).trim() || r.error}`);
  return r.stdout;
}

// Many files at many commits in one process: `spec` is `<commit>:<path>`.
function gitBlobs(repo, specs) {
  const out = git(repo, ['cat-file', '--batch'], specs.join('\n') + '\n');
  const blobs = new Map();
  let p = 0;
  for (const spec of specs) {
    const nl = out.indexOf(10, p);
    const head = out.toString('utf8', p, nl);
    p = nl + 1;
    if (/ missing$/.test(head)) {
      blobs.set(spec, null);
      continue;
    }
    const size = Number(head.split(' ')[2]);
    blobs.set(spec, out.subarray(p, p + size));
    p += size + 1;
  }
  return blobs;
}

// Tracked config files and, for each, its commits oldest first.
function configHistory(repo) {
  const tracked = git(repo, ['ls-files', '-z', '--', ...CONFIG_ROOTS]).toString('utf8').split('\0').filter(Boolean);
  const log = git(repo, ['log', '--format=%x01%H%x02%ad%x02%s', '--date=short', '--name-only', '-z', '--', ...CONFIG_ROOTS]).toString('utf8');
  const history = new Map(tracked.map((f) => [f, []]));
  for (const chunk of log.split('\x01').filter(Boolean)) {
    const [hash, date, rest] = chunk.split('\x02');
    const [subject, ...files] = rest.split('\0').map((s) => s.replace(/^\n+/, '')).filter(Boolean);
    for (const f of files) if (history.has(f)) history.get(f).unshift({ hash, date, subject });
  }
  return history;
}

// ---------------------------------------------------------------- the run
function analyse({ repo, live, onlyFile, overrides = {}, jars = true }) {
  const history = configHistory(repo);
  const liveModlist = path.join(live, 'reference', 'modlist.csv');
  if (!fs.existsSync(liveModlist)) throw new Error(`no mod list at ${liveModlist}`);
  const modsNow = readModlist(fs.readFileSync(liveModlist, 'utf8'));
  const modsDir = path.join(live, 'minecraft', 'mods');

  // The mod list as committed at each commit a config file changed in.
  const commits = new Set();
  for (const list of history.values()) for (const c of list) commits.add(c.hash);
  const listSpecs = [...commits].map((c) => `${c}:reference/modlist.csv`);
  const listBlobs = gitBlobs(repo, listSpecs);
  const modsAt = new Map();
  const parsedLists = new Map();
  for (const c of commits) {
    const blob = listBlobs.get(`${c}:reference/modlist.csv`);
    const text = blob ? blob.toString('utf8') : '';
    if (!parsedLists.has(text)) parsedLists.set(text, readModlist(text));
    modsAt.set(c, parsedLists.get(text));
  }

  const files = [...history.keys()].filter((f) => !onlyFile || f.includes(onlyFile)).sort();
  const specs = [];
  for (const f of files) for (const c of history.get(f)) specs.push(`${c.hash}:${f}`);
  const blobs = gitBlobs(repo, specs);

  const jarCache = new Map();
  const jarOf = (mod) => {
    if (!jars || !mod || !mod.file) return null;
    if (!jarCache.has(mod.file)) {
      const found = [mod.file, `${mod.file}.disabled`].map((n) => path.join(modsDir, n)).find((p) => fs.existsSync(p));
      let jar = null;
      if (found) {
        try {
          jar = readJar(found);
        } catch (err) {
          jar = { error: err.message };
        }
      }
      jarCache.set(mod.file, jar);
    }
    return jarCache.get(mod.file);
  };

  const result = { files: [], unparsed: [], unmapped: [], orphans: [], jarsMissing: new Set(), jarsShut: new Map(), jarsRead: 0, parseErrors: [] };
  for (const f of files) {
    const root = CONFIG_ROOTS.find((r) => f.startsWith(r + '/'));
    const rel = f.slice(root.length + 1);
    const list = history.get(f);
    const allMods = new Map(modsNow);
    for (const c of list) for (const [id, m] of modsAt.get(c.hash)) if (!allMods.has(id)) allMods.set(id, { ...m, gone: true });
    const mapped = mapFile(rel, allMods, overrides);
    const modNow = mapped ? modsNow.get(mapped.id) : null;
    if (!mapped) result.unmapped.push(f);
    else if (!modNow) result.orphans.push({ file: f, mod: mapped.id, why: 'not in the mod list now' });
    else if (!modNow.enabled) result.orphans.push({ file: f, mod: mapped.id, why: 'disabled' });

    if (!PARSERS[path.extname(f).slice(1).toLowerCase()]) {
      result.unparsed.push(f);
      continue;
    }
    const parse = (text, what) => {
      try {
        return parseConfig(f, text);
      } catch (err) {
        result.parseErrors.push(`${f} (${what}): ${err.message}`);
        return null;
      }
    };

    // The baseline: the newest commit whose mod version matches the one before.
    const versions = list.map((c) => (mapped && modsAt.get(c.hash).get(mapped.id) ? modsAt.get(c.hash).get(mapped.id).version : null));
    let base = list.length - 1;
    while (base > 0 && versions[base] && versions[base - 1] && versions[base] !== versions[base - 1]) base--;
    const baseText = blobs.get(`${list[base].hash}:${f}`);
    const headText = blobs.get(`${list[list.length - 1].hash}:${f}`);
    const livePath = path.join(live, f);
    const liveText = fs.existsSync(livePath) ? fs.readFileSync(livePath) : null;
    const entry = {
      file: f,
      mod: mapped ? mapped.id : null,
      mapping: mapped ? mapped.how : null,
      baseline: { ...list[base], version: versions[base] },
      rewrites: list.slice(base + 1).map((c, i) => ({ ...c, version: versions[base + 1 + i] })),
      versionNow: modNow ? modNow.version : null,
      liveState: liveText === null ? 'missing' : headText && liveText.equals(headText) ? 'as committed' : 'changed since the last commit',
    };
    const before = baseText ? parse(baseText.toString('utf8'), `at ${list[base].hash.slice(0, 7)}`) : null;
    const current = liveText ? parse(liveText.toString('utf8'), 'live') : null;
    if (before && current) {
      entry.keys = current.size;
      entry.diff = diffKeys(before, current);
    }
    const jar = jarOf(modNow);
    if (modNow && jars && !jar) result.jarsMissing.add(modNow.file);
    if (jar && jar.shut) result.jarsShut.set(modNow.file, jar.shut);
    if (jar && jar.error) result.parseErrors.push(`${modNow.file}: ${jar.error}`);
    if (jar && !jar.error && (current || before)) {
      const keys = current || before;
      if (!jar.shut) entry.jar = unknownToJar(keys, jar);
      // A default file the jar ships under the same name.
      const base2 = path.basename(f).toLowerCase();
      const shippedFile = jar.texts.find((t) => t.base === base2);
      if (shippedFile) {
        try {
          const shipped = parseConfig(shippedFile.name, shippedFile.data.toString('utf8'));
          const d = diffKeys(keys, shipped);
          entry.shipped = { entry: shippedFile.name, missingFromPack: d.appeared, notInShipped: d.vanished.length, differs: d.valueChanged.length };
        } catch (err) {
          result.parseErrors.push(`${modNow.file}!${shippedFile.name}: ${err.message}`);
        }
      }
    }
    result.files.push(entry);
  }
  // Keys the mod's own jar doesn't know may be read by a library it uses:
  // look for them in every other jar before calling them unknown.
  const wanted = new Map();
  for (const e of result.files) if (e.jar) for (const k of e.jar.missing) wanted.set(norm(k.last), null);
  result.jarsSearched = 0;
  if (jars && wanted.size && fs.existsSync(modsDir)) {
    for (const name of fs.readdirSync(modsDir).filter((n) => /\.jar(\.disabled)?$/i.test(n)).sort()) {
      const key = name.replace(/\.disabled$/i, '');
      let jar = jarCache.get(key);
      if (!jar) {
        try {
          jar = readJar(path.join(modsDir, name));
        } catch (err) {
          result.parseErrors.push(`${name}: ${err.message}`);
          continue;
        }
      }
      if (jar.error) continue;
      if (!jar.shut) result.jarsSearched++;
      for (const [w, where] of wanted) if (!where && jar.names.has(w)) wanted.set(w, key);
    }
  }
  for (const e of result.files) {
    if (!e.jar) continue;
    e.jar.elsewhere = [];
    e.jar.nowhere = [];
    for (const k of e.jar.missing) {
      const where = wanted.get(norm(k.last));
      if (where) e.jar.elsewhere.push({ key: k.key, jar: where });
      else e.jar.nowhere.push(k.key);
    }
    delete e.jar.missing;
  }
  result.jarsRead = [...jarCache.values()].filter((j) => j && !j.error && !j.shut).length;
  result.jarsMissing = [...result.jarsMissing];

  // Config files in the instance that git has never held.
  result.untracked = [];
  result.backups = [];
  for (const root of CONFIG_ROOTS) {
    const dir = path.join(live, root);
    if (!fs.existsSync(dir)) continue;
    for (const name of fs.readdirSync(dir)) {
      const rel = `${root}/${name}`;
      if ([...history.keys()].some((f) => f === rel || f.startsWith(rel + '/'))) continue;
      if (/\.(bak|old)$/i.test(name)) result.backups.push(rel);
      else result.untracked.push(rel);
    }
  }
  return result;
}

// ---------------------------------------------------------------- report
const short = (s, n = 70) => {
  const text = String(s).replace(/\|/g, '\\|').replace(/\s+/g, ' ');
  return text.length > n ? `${text.slice(0, n - 1)}…` : text;
};
const code = (s, n) => '`' + short(s, n).replace(/`/g, "'") + '`';

function hasDrift(e) {
  return e.diff && (e.diff.appeared.length || e.diff.vanished.length || e.diff.defaultChanged.length);
}
const updated = (e) => e.versionNow && e.baseline.version && e.versionNow !== e.baseline.version;

function report(result, { listMax = 40 } = {}) {
  const out = [];
  const drifted = result.files.filter(hasDrift);
  const total = (k) => drifted.reduce((n, e) => n + e.diff[k].length, 0);
  const reset = result.files.filter((e) => e.diff && updated(e) && e.diff.valueChanged.length);
  const dead = result.files.filter((e) => e.jar && e.jar.nowhere.length);
  const shipped = result.files.filter((e) => e.shipped && e.shipped.missingFromPack.length);
  out.push('## Summary', '');
  out.push(`- Config files tracked: ${result.files.length + result.unparsed.length} (${result.files.length} read, ${result.unparsed.length} in a format this tool does not read).`);
  out.push(`- Files whose keys or defaults drifted from their baseline: ${drifted.length} (${total('appeared')} keys appeared, ${total('vanished')} vanished, ${total('defaultChanged')} defaults changed).`);
  out.push(`- Files whose values changed while the mod was updated: ${reset.length}.`);
  out.push(`- Files with keys no installed jar seems to know: ${dead.length}.`);
  out.push(`- Files where the jar ships a default with keys the pack's file lacks: ${shipped.length}.`);
  out.push(`- Configs of mods that are disabled or gone: ${result.orphans.length}. Files with no mod named: ${result.unmapped.length}.`);
  out.push(`- Jars read for their own configs: ${result.jarsRead}; searched for unknown keys: ${result.jarsSearched}. Jars not found: ${result.jarsMissing.length}. Files or jars that failed to parse: ${result.parseErrors.length}.`, '');

  // Eight or more keys under one parent are one line: a mod that keeps a key
  // per block or per biome would otherwise fill the report.
  const list = (items, line) => {
    const parent = (k) => k.key.split('.').slice(0, -1).join('.');
    const groups = new Map();
    for (const item of items) groups.set(parent(item), (groups.get(parent(item)) || 0) + 1);
    const shown = new Set();
    let n = 0;
    for (const item of items) {
      const p = parent(item);
      if (p && groups.get(p) >= 8) {
        if (!shown.has(p)) out.push(`  - ${code(p + '.*')}: ${groups.get(p)} keys, such as ${code(item.key.split('.').pop(), 40)}`);
        shown.add(p);
      } else if (n++ < listMax) out.push(`  - ${line(item)}`);
    }
    if (n > listMax) out.push(`  - ... and ${n - listMax} more`);
  };
  const versions = (e) => (updated(e) ? `${e.baseline.version} to ${e.versionNow}` : e.versionNow ? `${e.versionNow}, unchanged` : 'version unknown');
  const header = (e) =>
    `### ${e.file}\n\n${e.mod ? `Mod \`${e.mod}\`: ${versions(e)}.` : 'No mod named.'} Baseline: ${e.baseline.hash.slice(0, 7)} (${e.baseline.date})${e.rewrites.length ? `, rewritten with the mod in ${e.rewrites.map((c) => c.hash.slice(0, 7)).join(', ')}` : ''}. Live file: ${e.liveState}.\n`;

  out.push('## Keys and defaults that drifted', '');
  if (!drifted.length) out.push('None.', '');
  for (const e of drifted) {
    out.push(header(e));
    if (e.diff.appeared.length) {
      out.push(`- Appeared (${e.diff.appeared.length}):`);
      list(e.diff.appeared, (k) => `${code(k.key)} = ${code(k.value, 50)}${k.def !== undefined ? ` (default ${code(k.def, 30)})` : ''}`);
    }
    if (e.diff.vanished.length) {
      out.push(`- Vanished (${e.diff.vanished.length}):`);
      list(e.diff.vanished, (k) => `${code(k.key)}, was ${code(k.value, 50)}`);
    }
    if (e.diff.defaultChanged.length) {
      out.push(`- Default changed (${e.diff.defaultChanged.length}):`);
      list(e.diff.defaultChanged, (k) => `${code(k.key)}: default ${code(k.from, 30)} to ${code(k.to, 30)}; the file has ${code(k.value, 30)}${k.kept ? ', the value it had before' : ''}`);
    }
    out.push('');
  }

  out.push('## Values that changed while the mod was updated', '');
  out.push('A value that differs from the baseline in a file whose mod has a new version: the mod reset or migrated it, or the pack changed it in the same commit as the update.', '');
  if (!reset.length) out.push('None.', '');
  for (const e of reset) {
    out.push(header(e));
    list(e.diff.valueChanged, (k) => `${code(k.key)}: ${code(k.from, 40)} to ${code(k.to, 40)}`);
    out.push('');
  }

  out.push('## Keys no installed jar seems to know', '');
  out.push('The last part of the key appears in no class of any jar in the mods folder, compared without case or punctuation. Such a setting is probably dead, unless the mod builds its key names in code. Keys that are data (IDs, numbers) are not checked. A file where more than a quarter of the keys are unknown is probably data or built in code: it gets one line.', '');
  if (!dead.length) out.push('None.', '');
  const few = dead.filter((e) => e.jar.nowhere.length <= Math.max(3, e.jar.checked / 4));
  for (const e of few) {
    out.push(`- \`${e.file}\` (\`${e.mod}\`, ${e.jar.nowhere.length} of ${e.jar.checked}): ${e.jar.nowhere.slice(0, 12).map((k) => code(k)).join(', ')}${e.jar.nowhere.length > 12 ? ', ...' : ''}`);
  }
  const many = dead.filter((e) => !few.includes(e));
  if (many.length) {
    out.push('', 'Mostly unknown (not listed key by key):', '');
    for (const e of many) out.push(`- \`${e.file}\` (\`${e.mod}\`): ${e.jar.nowhere.length} of ${e.jar.checked}`);
  }
  out.push('');
  const borrowed = result.files.filter((e) => e.jar && e.jar.elsewhere.length);
  out.push('### Known only to another jar', '');
  out.push("Not in the mod's own jar, but the name occurs in another one: usually a library the mod uses, sometimes a coincidence. Weak evidence either way.", '');
  if (!borrowed.length) out.push('None.', '');
  const byMod = new Map();
  for (const e of borrowed) byMod.set(e.mod, [...(byMod.get(e.mod) || []), e]);
  for (const [mod, entries] of byMod) {
    const keys = entries.flatMap((e) => e.jar.elsewhere);
    const names = [...new Set(keys.map((k) => k.key.split('.').pop()))];
    const by = [...new Set(keys.map((k) => k.jar))];
    const where = entries.length === 1 ? code(entries[0].file, 90) : `${entries.length} files, such as ${code(entries[0].file, 90)}`;
    out.push(`- \`${mod}\` (${where}): ${names.length} key names, such as ${names.slice(0, 3).map((k) => code(k, 40)).join(', ')}; found in ${by.slice(0, 2).map((j) => code(j, 60)).join(', ')}${by.length > 2 ? ` and ${by.length - 2} more` : ''}`);
  }
  out.push('');

  out.push('## Default files shipped in the jar', '');
  if (!shipped.length) out.push('No jar ships a default with keys the pack\'s file lacks.', '');
  for (const e of shipped) {
    out.push(`- \`${e.file}\` against \`${e.shipped.entry}\` in \`${e.mod}\`: ${e.shipped.missingFromPack.length} keys only in the jar's file (${e.shipped.missingFromPack.slice(0, 8).map((k) => code(k.key)).join(', ')}${e.shipped.missingFromPack.length > 8 ? ', ...' : ''}); ${e.shipped.differs} values differ; ${e.shipped.notInShipped} keys only in the pack's file.`);
  }
  out.push('');

  out.push('## Configs of mods that are disabled or gone', '');
  if (!result.orphans.length) out.push('None.', '');
  for (const o of result.orphans) out.push(`- \`${o.file}\`: \`${o.mod}\` is ${o.why}`);
  out.push('');

  out.push('## Not looked at', '');
  out.push(`- No mod named (${result.unmapped.length}), so no version or jar check: ${result.unmapped.map((f) => code(f, 90)).join(', ') || 'none'}`);
  out.push(`- Format not read (${result.unparsed.length}): ${result.unparsed.map((f) => code(f, 90)).join(', ') || 'none'}`);
  out.push(`- Jars whose code is left closed, so their unknown keys are not told (${result.jarsShut.size}): ${[...result.jarsShut].map(([f, why]) => `${code(f, 90)} (${why})`).join(', ') || 'none'}`);
  out.push(`- Jars not found (${result.jarsMissing.length}): ${result.jarsMissing.map((f) => code(f, 90)).join(', ') || 'none'}`);
  out.push(`- Failed to parse (${result.parseErrors.length}): ${result.parseErrors.map((f) => short(f, 160)).join('; ') || 'none'}`);
  out.push(`- In the instance but never committed (${result.untracked.length}): ${result.untracked.map((f) => code(f, 90)).join(', ') || 'none'}`);
  out.push(`- Backup files in the instance (${result.backups.length}): ${[...new Set(result.backups.map((f) => path.basename(f).replace(/-\d+\.toml\.bak$|\.old$/i, '')))].map((f) => code(f, 60)).join(', ') || 'none'}`);
  out.push('');
  return out.join('\n');
}

function main(argv) {
  const opt = { repo: path.join(__dirname, '..') };
  for (let i = 0; i < argv.length; i++) {
    const a = argv[i];
    if (a === '--live') opt.live = argv[++i];
    else if (a === '--out') opt.out = argv[++i];
    else if (a === '--json') opt.json = argv[++i];
    else if (a === '--file') opt.onlyFile = argv[++i];
    else if (a === '--map') opt.map = argv[++i];
    else if (a === '--no-jars') opt.jars = false;
    else throw new Error(`unknown argument ${a}`);
  }
  opt.live = opt.live || opt.repo;
  const mapFilePath = opt.map || path.join(__dirname, 'config-drift-map.json');
  if (opt.map && !fs.existsSync(opt.map)) throw new Error(`no map file at ${opt.map}`);
  opt.overrides = fs.existsSync(mapFilePath) ? JSON.parse(fs.readFileSync(mapFilePath, 'utf8')) : {};
  delete opt.overrides['//'];
  const result = analyse(opt);
  const text = report(result);
  if (opt.json) fs.writeFileSync(opt.json, JSON.stringify(result, null, 1));
  if (opt.out) {
    fs.writeFileSync(opt.out, text);
    console.log(text.split('\n## ')[0]);
    console.log(`Report written to ${opt.out}`);
  } else console.log(text);
  return 0;
}

if (require.main === module) {
  try {
    process.exitCode = main(process.argv.slice(2));
  } catch (err) {
    console.error(`config-drift: ${err.message}`);
    process.exitCode = 2;
  }
}

module.exports = { analyse, classStrings, diffKeys, mapFile, parseConfig, parseCsv, readModlist, report, unknownToJar };
