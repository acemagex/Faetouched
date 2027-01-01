// Flags KubeJS script calls to vanilla methods that KubeJS renames or hides, and refuses functions declared in a block.
//
// KubeJS's core mixins put @RemapForJS("newName") or @HideFromJS on @Shadow
// members of vanilla classes, so a script calling the vanilla name fails in game
// ("Cannot find function getGameTime", "not a function, it is object"). This
// tool reads those annotations from the installed KubeJS jar with `javap -v`
// (tools/jar.js's `class` prints no annotations), keeps them as a table in
// reference/kubejs-remaps.json, and scans scripts for calls by the old names.
//
// It can't know a call's receiver type (`getType()` on a block entity is fine),
// so for calls it warns and never blocks. To silence a known false positive, end the line
// with a comment naming the method and why:
//   const t = be.getType(); // kubejs-lint-ignore getType: a BlockEntity
// A bare `// kubejs-lint-ignore` silences every hit on that line.
//
// A function declared in an `if`, a loop, a `try` or a bare block is never defined in KubeJS's Rhino, though Node defines it.
// That is an error, and the scan fails: write `var name = function () {...}` there.
//
// Usage:
//   node tools/kubejs-lint.js                     scan minecraft/kubejs and prototypes/**/kubejs
//   node tools/kubejs-lint.js <file|folder>...    scan these (non-script files are skipped)
//   node tools/kubejs-lint.js --build-table [--jar <path>]
//                                                 rebuild the table from the KubeJS jar
//   --quiet  print nothing when clean;  --json  hits as JSON
//   --hook   PostToolUse hook mode (JSON on stdin; see .claude/settings.json)
//   --all    also report hidden overloads KubeJS replaces under the same name
// A call is matched by name and argument count against the vanilla member.
// Exit code of a scan: 1 if a function is declared in a block, else 0. 2 for a usage or table error.
'use strict';
const fs = require('fs');
const path = require('path');
const { spawnSync } = require('child_process');
const { prismPath } = require('./prism-data.js');

const ROOT = path.join(__dirname, '..');
const TABLE = path.join(ROOT, 'reference', 'kubejs-remaps.json');
const MIXIN_DIR = 'dev/latvian/mods/kubejs/core/mixin/';
const SCRIPT = /\.(js|mjs|cjs|ts)$/i;

// ---------- table ----------

function javapPath() {
  const exe = process.platform === 'win32' ? 'javap.exe' : 'javap';
  return prismPath('java', 'java-runtime-delta', 'bin', exe);
}

function findKubeJar() {
  const mods = path.join(ROOT, 'minecraft', 'mods');
  if (!fs.existsSync(mods)) return null;
  const jars = fs.readdirSync(mods).filter((f) => /^kubejs-neoforge-.*\.jar$/i.test(f));
  return jars.length === 1 ? path.join(mods, jars[0]) : null;
}

// Parses `javap -v -p` output of several classes into table entries.
function parseJavap(text) {
  const entries = [];
  // Each class's dump starts with "Classfile" (javap -v prints one per class).
  const classes = text.split(/^Classfile /m).slice(1);
  for (const block of classes) {
    const mixinName = (/^[ \t]*(?:public |protected |abstract |final |static )*(?:class|interface) ([\w.$]+)/m.exec(block) || [])[1] || '?';
    const target = /org\.spongepowered\.asm\.mixin\.Mixin\(\s*value=\[([^\]]*)\]/.exec(block);
    const targets = target ? (target[1].match(/L([\w/$]+);/g) || []).map((t) => t.slice(1, -1).replace(/\//g, '.')) : [];
    // Member declarations sit at two-space indent inside the class body.
    const members = block.split(/\n(?=  \S)/);
    for (const m of members) {
      const head = /^\s{2}([^\n]*?)\b([\w$]+)\(([^)]*)\)[^\n]*;/.exec(m);
      if (!head || !/org\.spongepowered\.asm\.mixin\.Shadow/.test(m)) continue;
      const name = head[2];
      const remap = /dev\.latvian\.mods\.rhino\.util\.RemapForJS\(\s*value="([^"]+)"/.exec(m);
      const hide = /dev\.latvian\.mods\.rhino\.util\.HideFromJS/.test(m);
      const params = paramCount(head[3], m);
      if (hide) entries.push({ name, params, action: 'hidden', classes: targets, mixin: mixinName });
      else if (remap && remap[1] !== name) entries.push({ name, params, action: 'renamed', to: remap[1], classes: targets, mixin: mixinName });
    }
  }
  return entries;
}

// A member's parameter count: from its JVM descriptor line when javap -v printed
// one (exact), else from the printed declaration, splitting only on commas
// outside generic brackets (`Map<K, V>` is one parameter).
function paramCount(declared, block) {
  const d = /descriptor: \(([^)]*)\)/.exec(block || '');
  if (d) {
    let n = 0;
    for (let i = 0; i < d[1].length; i++) {
      const c = d[1][i];
      if (c === '[') continue;
      if (c === 'L') i = d[1].indexOf(';', i);
      n++;
    }
    return n;
  }
  if (!declared.trim()) return 0;
  let depth = 0;
  let n = 1;
  for (const c of declared) {
    if (c === '<') depth++;
    else if (c === '>') depth--;
    else if (c === ',' && depth === 0) n++;
  }
  return n;
}

// For each class in javap output: its methods as "name/arity" (kjs$ kept), its
// non-shadow ones (ownNames), and the KubeJS interfaces it extends or implements.
function membersByClass(text) {
  const out = new Map();
  for (const block of text.split(/^Classfile /m).slice(1)) {
    const head = /^[ \t]*(?:public |protected |private |abstract |final |static )*(?:class|interface) ([\w.$]+)(?:<[^\n{]*?>)?([^\n{]*)/m.exec(block);
    if (!head) continue;
    const supers = (head[2].match(/dev\.latvian\.[\w.$]+/g) || []);
    const names = new Set();
    const ownNames = new Set();
    for (const m of block.split(/\n(?=  \S)/)) {
      const d = /^\s{2}[^\n(]*?\b([\w$]+)\(([^)]*)\)[^\n]*;/.exec(m);
      if (!d) continue;
      const key = `${d[1]}/${paramCount(d[2], m)}`;
      names.add(key);
      if (!/org\.spongepowered\.asm\.mixin\.Shadow/.test(m)) ownNames.add(key);
    }
    out.set(head[1], { names, ownNames, supers });
  }
  return out;
}

function buildTable(jarArg) {
  const jar = jarArg || findKubeJar();
  if (!jar || !fs.existsSync(jar)) throw new Error('no KubeJS jar found: pass --jar <path>');
  const javap = javapPath();
  if (!fs.existsSync(javap)) throw new Error(`no javap at ${javap}`);
  const { readEntries } = require('./jar');
  const names = readEntries(fs.readFileSync(jar))
    .map((e) => e.name)
    .filter((n) => n.startsWith(MIXIN_DIR) && /Mixin\.class$/.test(n) && !n.slice(MIXIN_DIR.length).includes('/'))
    .map((n) => n.replace(/\.class$/, '').replace(/\//g, '.'));
  if (!names.length) throw new Error(`no ${MIXIN_DIR}*Mixin classes in ${jar}`);
  const r = spawnSync(javap, ['-v', '-p', '-cp', jar, ...names], { encoding: 'utf8', maxBuffer: 1 << 28 });
  if (r.status !== 0) throw new Error(`javap failed (${r.status}): ${(r.stderr || '').slice(0, 300)}`);
  const entries = parseJavap(r.stdout);
  const classesSeen = (r.stdout.match(/^Classfile /gm) || []).length;
  if (classesSeen !== names.length) throw new Error(`javap printed ${classesSeen} of ${names.length} classes`);
  // A hidden overload often has a KubeJS replacement under the same name (in the
  // mixin as kjs$name, or in a KubeJS interface it implements): the name still
  // works from scripts, so such entries are kept but marked `replaced`.
  const own = membersByClass(r.stdout);
  const ifaceCache = new Map();
  const ifaceMembers = (iface) => {
    if (ifaceCache.has(iface)) return ifaceCache.get(iface);
    ifaceCache.set(iface, new Set());
    const q = spawnSync(javap, ['-p', '-cp', jar, iface], { encoding: 'utf8', maxBuffer: 1 << 26 });
    const got = membersByClass('Classfile x\n' + (q.stdout || '')).get(iface) || { names: new Set(), supers: [] };
    const all = new Set(got.names);
    for (const s of got.supers) for (const n of ifaceMembers(s)) all.add(n);
    ifaceCache.set(iface, all);
    return all;
  };
  for (const e of entries) {
    const m = own.get(e.mixin);
    if (!m) continue;
    const sup = new Set();
    for (const s of m.supers) for (const n of ifaceMembers(s)) sup.add(n);
    // A replacement must take the same number of arguments as the vanilla member.
    const k = `${e.name}/${e.params}`;
    if (m.ownNames.has('kjs$' + k) || sup.has('kjs$' + k) || sup.has(k)) e.replaced = true;
  }
  entries.sort((a, b) => a.name.localeCompare(b.name) || a.mixin.localeCompare(b.mixin));
  const table = { jar: path.basename(jar), builtBy: 'node tools/kubejs-lint.js --build-table', mixins: names.length, entries };
  fs.writeFileSync(TABLE, JSON.stringify(table, null, 1) + '\n');
  return table;
}

function loadTable() {
  if (!fs.existsSync(TABLE)) throw new Error(`no table at ${path.relative(ROOT, TABLE)}: run node tools/kubejs-lint.js --build-table`);
  return JSON.parse(fs.readFileSync(TABLE, 'utf8'));
}

// ---------- scanning ----------

// Blanks comments and string contents (keeping line breaks) so only code is
// matched. Returns { code, comments: Map(line -> comment text) }.
function stripJs(src) {
  const out = src.split('');
  const comments = new Map();
  let line = 1;
  let i = 0;
  let prev = ''; // last significant code character, for telling regex from division
  const blank = (from, to) => { for (let k = from; k < to; k++) if (out[k] !== '\n' && out[k] !== '\r') out[k] = ' '; };
  const addComment = (ln, text) => comments.set(ln, (comments.get(ln) || '') + ' ' + text);
  while (i < src.length) {
    const c = src[i];
    const n = src[i + 1];
    if (c === '\n') { line++; i++; continue; }
    if (c === '/' && n === '/') {
      let j = src.indexOf('\n', i);
      if (j < 0) j = src.length;
      addComment(line, src.slice(i + 2, j));
      blank(i, j);
      i = j;
      continue;
    }
    if (c === '/' && n === '*') {
      let j = src.indexOf('*/', i + 2);
      j = j < 0 ? src.length : j + 2;
      const text = src.slice(i, j);
      addComment(line, text);
      blank(i, j);
      line += (text.match(/\n/g) || []).length;
      i = j;
      continue;
    }
    if (c === '"' || c === "'" || c === '`' || (c === '/' && (prev === '' || /[(,=:[!&|?{};+\-*%<>~^]/.test(prev)))) {
      let j = i + 1;
      let inClass = false;
      while (j < src.length) {
        const d = src[j];
        if (d === '\\') { j += 2; continue; }
        if (c === '/' && d === '[') inClass = true;
        else if (c === '/' && d === ']') inClass = false;
        else if (d === c && !inClass) break;
        if (d === '\n') {
          if (c !== '`') break; // unterminated: stop at the line end
          line++;
        }
        j++;
      }
      blank(i + 1, Math.min(j, src.length));
      // An unterminated literal stops at the newline, which the main loop must still count.
      i = src[j] === '\n' && c !== '`' ? j : j + 1;
      prev = 'x';
      continue;
    }
    if (!/\s/.test(c)) prev = c;
    i++;
  }
  return { code: out.join(''), comments };
}

function indexTable(table) {
  const byName = new Map();
  for (const e of table.entries) {
    if (!byName.has(e.name)) byName.set(e.name, []);
    byName.get(e.name).push(e);
  }
  return byName;
}

// Receivers known to be another class with the vanilla method, matched against
// the code just before the dot: `level.getLevelData().getGameTime()` is LevelData's.
const SAFE_RECEIVERS = {
  getGameTime: /(getLevelData\s*\(\s*\)|\blevelData)\s*$/,
};

// Names so common on other classes that a hit counts only when the receiver's
// name looks like an entity (`getType()` is also on events, fluids, block
// entities and recipes: 8 false hits of 8 in the pack on 2026-11-23). --all
// reports them anyway.
const ENTITY_RECEIVER = /(?<!block)(entity|mob|player|target|attacker|victim|creature|passenger|vehicle|owner|living)\s*$/i;
const COMMON_NAMES = { getType: ENTITY_RECEIVER };

function describe(entries) {
  return entries.map((e) => {
    const cls = e.classes.map((c) => c.split('.').pop()).join('/') || e.mixin;
    if (e.action === 'hidden') return `${cls}: hidden from scripts${e.replaced ? ` (KubeJS's own ${e.name}() answers instead)` : ''}`;
    return `${cls}: renamed to ${e.to}()${e.replaced ? ` (the old name calls KubeJS's own ${e.name}(), which differs)` : ''}`;
  }).filter((v, i, a) => a.indexOf(v) === i).join('; ');
}

// Counts the top-level arguments of the call whose '(' is at `open`; null if
// the parenthesis never closes.
function countArgs(code, open) {
  let depth = 0;
  let commas = 0;
  let any = false;
  for (let i = open; i < code.length; i++) {
    const c = code[i];
    if (c === '(' || c === '[' || c === '{') depth++;
    else if (c === ')' || c === ']' || c === '}') {
      depth--;
      if (depth === 0) return any ? commas + 1 : 0;
    } else if (depth === 1) {
      if (c === ',') commas++;
      else if (!/\s/.test(c)) any = true;
    }
  }
  return null;
}

// The functions declared in a block that is no function's body, as [{ index, name }]. `code` comes from stripJs.
function blockFunctions(code) {
  const found = [];
  const open = []; // for each open bracket: for "(" the word before it, for "{" whether it is a block
  let closed = ''; // the word before the pair of parentheses that closed last
  const re = /[A-Za-z_$][\w$]*|=>|[^\s\w$]|\d+/g;
  let last = ''; // the token before this one
  let m;
  while ((m = re.exec(code))) {
    const t = m[0];
    if (t === '(') open.push(last);
    else if (t === '[') open.push('');
    else if (t === ')' || t === ']') closed = open.pop() || '';
    else if (t === '{') open.push(last === ')' ? /^(if|for|while|switch|catch|with)$/.test(closed) : /^(|;|\{|\}|else|try|finally|do|catch)$/.test(last));
    else if (t === '}') open.pop();
    // A declaration begins a statement. Without semicolons that is a new line after something that can end one.
    else if (t === 'function' && open[open.length - 1] === true) {
      const name = /^function\s*\*?\s*([A-Za-z_$][\w$]*)/.exec(code.slice(m.index, m.index + 200));
      const begins = /^[;{}]$/.test(last) || (/^([\w$]+|[)\]'"`/])$/.test(last) && !/^(return|typeof|new|void|in|of|delete|throw|case)$/.test(last)
        && /\n\s*$/.test(code.slice(0, m.index)));
      if (name && begins) found.push({ index: m.index, name: name[1] });
    }
    last = t;
  }
  return found;
}

/** A hit as one line of text. */
const says = (h) => (h.refused ? `error: ${h.message}` : `warning: .${h.name}() - ${h.message}`);

// opts.all also reports entries KubeJS replaces under the same name.
function lintSource(src, byName, file = '<text>', opts = {}) {
  const { code, comments } = stripJs(src);
  const hits = [];
  const lineStarts = [0];
  for (let i = 0; i < code.length; i++) if (code[i] === '\n') lineStarts.push(i + 1);
  const lineOf = (idx) => { let lo = 0, hi = lineStarts.length - 1; while (lo < hi) { const mid = (lo + hi + 1) >> 1; if (lineStarts[mid] <= idx) lo = mid; else hi = mid - 1; } return lo + 1; };
  for (const f of blockFunctions(code)) {
    const ln = lineOf(f.index);
    hits.push({ file, line: ln, col: f.index - lineStarts[ln - 1] + 1, name: f.name, refused: true, message: `function ${f.name} is declared in a block, where KubeJS never defines it: write var ${f.name} = function (...) {...}` });
  }
  const re = /\.\s*([A-Za-z_$][\w$]*)\s*\(/g;
  let m;
  while ((m = re.exec(code))) {
    const name = m[1];
    const all = byName.get(name);
    if (!all) continue;
    const argc = countArgs(code, m.index + m[0].length - 1);
    // A renamed member is always reported: if KubeJS answers the old name with
    // its own method, that one behaves differently (Entity getType() gives a
    // string ID, getPersistentData() KubeJS's compound, not NeoForge's).
    const entries = all.filter((e) => (argc === null || e.params === argc) && (opts.all || e.action === 'renamed' || !e.replaced));
    if (!entries.length) continue;
    const before = code.slice(Math.max(0, m.index - 80), m.index);
    if (SAFE_RECEIVERS[name] && SAFE_RECEIVERS[name].test(before)) continue;
    if (!opts.all && COMMON_NAMES[name] && !COMMON_NAMES[name].test(before)) continue;
    const ln = lineOf(m.index);
    const ignore = /kubejs-lint-ignore\b([^\n]*)/.exec(comments.get(ln) || '');
    if (ignore) {
      const named = (ignore[1].split(':')[0].match(/[A-Za-z_$][\w$]*/g) || []);
      if (!named.length || named.includes(name)) continue;
    }
    hits.push({ file, line: ln, col: m.index - lineStarts[ln - 1] + 1, name, message: describe(entries) });
  }
  return hits;
}

function defaultTargets() {
  const t = [path.join(ROOT, 'minecraft', 'kubejs')];
  const protos = path.join(ROOT, 'prototypes');
  const walk = (dir, depth) => {
    if (depth > 6 || !fs.existsSync(dir)) return;
    for (const e of fs.readdirSync(dir, { withFileTypes: true })) {
      if (!e.isDirectory() || e.name === 'node_modules' || e.name.startsWith('.')) continue;
      const p = path.join(dir, e.name);
      if (e.name === 'kubejs') t.push(p);
      else walk(p, depth + 1);
    }
  };
  walk(protos, 0);
  return t;
}

// Only scripts under a kubejs folder count, whatever path was passed.
// Matched anywhere in the path, so task folders (.tasks/B-NNN/...) count too.
function isKubeScript(p) {
  const abs = '/' + path.resolve(p).replace(/\\/g, '/');
  return SCRIPT.test(p) && (/\/minecraft\/kubejs\//.test(abs) || /\/prototypes\/(.+\/)?kubejs\//.test(abs));
}

// PostToolUse hook for Write and Edit: reads the hook's JSON from stdin and, for
// a KubeJS script with warnings, hands them back to Claude as context. Never blocks.
function runHook() {
  let input = '';
  try { input = fs.readFileSync(0, 'utf8'); } catch { return 0; }
  let file;
  try { file = JSON.parse(input).tool_input.file_path; } catch { return 0; }
  if (!file || !isKubeScript(file) || !fs.existsSync(file)) return 0;
  const hits = lintSource(fs.readFileSync(file, 'utf8'), indexTable(loadTable()), file);
  if (!hits.length) return 0;
  const text = ['kubejs-lint: possible calls to vanilla methods KubeJS renames or hides (warnings; the receiver type is not known), and errors:']
    .concat(hits.map((h) => `  line ${h.line}: ${says(h)}`))
    .concat(['Fix them, or end a false warning\'s line with // kubejs-lint-ignore <name>: <why>.']).join('\n');
  process.stdout.write(JSON.stringify({ hookSpecificOutput: { hookEventName: 'PostToolUse', additionalContext: text } }));
  return 0;
}

function collect(target, files, explicit) {
  if (!fs.existsSync(target)) return;
  const st = fs.statSync(target);
  if (st.isFile()) {
    if (SCRIPT.test(target) && (explicit || isKubeScript(target))) files.push(target);
    return;
  }
  for (const e of fs.readdirSync(target, { withFileTypes: true })) {
    if (e.name === 'node_modules' || e.name.startsWith('.')) continue;
    // Generated and asset folders hold no scripts KubeJS runs.
    if (e.isDirectory() && ['assets', 'data', 'config', 'probe', 'exported'].includes(e.name) && path.basename(target) === 'kubejs') continue;
    collect(path.join(target, e.name), files, false);
  }
}

function main(argv) {
  const args = argv.slice();
  const flag = (f) => { const i = args.indexOf(f); if (i >= 0) { args.splice(i, 1); return true; } return false; };
  const opt = (f) => { const i = args.indexOf(f); if (i >= 0) { const v = args[i + 1]; args.splice(i, 2); return v; } return null; };
  if (flag('--hook')) {
    try { return runHook(); } catch { return 0; }
  }
  if (flag('--build-table')) {
    const t = buildTable(opt('--jar'));
    const hidden = t.entries.filter((e) => e.action === 'hidden').length;
    console.log(`kubejs-lint: table built from ${t.jar}: ${t.mixins} mixins, ${t.entries.length - hidden} renamed and ${hidden} hidden vanilla members -> ${path.relative(ROOT, TABLE)}`);
    return 0;
  }
  const quiet = flag('--quiet');
  const json = flag('--json');
  const all = flag('--all');
  const table = loadTable();
  const installed = findKubeJar();
  const stale = installed && path.basename(installed) !== table.jar;
  const byName = indexTable(table);
  if (flag('--staged')) {
    // Pre-commit mode: lint the staged versions of staged KubeJS scripts.
    const run = (a) => spawnSync('git', a, { encoding: 'utf8', maxBuffer: 1 << 26 });
    const top = run(['rev-parse', '--show-toplevel']).stdout.trim();
    const staged = run(['-c', 'core.quotePath=false', 'diff', '--cached', '--name-only', '--diff-filter=ACMR']).stdout.split('\n').filter((f) => f && isKubeScript(path.join(top, f)));
    const hits = [];
    for (const f of staged) {
      const src = run(['show', `:${f}`]);
      if (src.status === 0) hits.push(...lintSource(src.stdout, byName, f, { all }));
    }
    for (const h of hits) console.log(`kubejs-lint: ${h.file}:${h.line}: ${says(h)}`);
    if (hits.length) console.log(`kubejs-lint: ${hits.length} finding(s) in staged scripts (not blocking here, but verify.js fails on an error; silence a false warning with // kubejs-lint-ignore <name>: <why>).`);
    return 0;
  }
  const files = [];
  if (args.length) args.forEach((a) => collect(path.resolve(a), files, fs.existsSync(a) && fs.statSync(a).isFile() && isKubeScript(a)));
  else defaultTargets().forEach((t) => collect(t, files, false));
  const hits = [];
  for (const f of files) hits.push(...lintSource(fs.readFileSync(f, 'utf8'), byName, path.relative(ROOT, f).replace(/\\/g, '/'), { all }));
  const refused = hits.filter((h) => h.refused).length;
  if (json) { console.log(JSON.stringify({ files: files.length, stale: !!stale, hits }, null, 1)); return refused ? 1 : 0; }
  if (stale) console.log(`kubejs-lint: the table is from ${table.jar} but ${path.basename(installed)} is installed: run node tools/kubejs-lint.js --build-table`);
  for (const h of hits) console.log(`${h.file}:${h.line}:${h.col}: ${says(h)}${h.refused ? '' : ` (silence a false positive with // kubejs-lint-ignore ${h.name}: <why>)`}`);
  if (hits.length || !quiet) console.log(`kubejs-lint: ${refused} error(s) and ${hits.length - refused} warning(s) in ${files.length} script(s).`);
  return refused ? 1 : 0;
}

if (require.main === module) {
  try {
    process.exitCode = main(process.argv.slice(2));
  } catch (err) {
    console.error(`kubejs-lint: ${err.message}`);
    process.exitCode = 2;
  }
}

module.exports = { paramCount, parseJavap, stripJs, lintSource, indexTable, isKubeScript, loadTable };
