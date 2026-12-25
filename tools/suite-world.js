// Behaviours acted on in the world (B-169; suite/README.md, rule 8): a suite mod marks each data key the world acts on
// (a swarm, a burrow, a flight) and each behaviour with no data key behind it (a chip list replayed into the server's
// grid, a carved shape stopping an entity); every mark needs a server row that watches it over ticks and names it. A
// deliberate fault on the world side that the row catches is for rows that guard items and saves, and no longer asked for
// (the author's call, 2026-12-25: knowledge/guides/testing/how-much-is-tested.md). The author's call, 2026-12-13, after five review rounds
// on the garden mod's world side found pest movements read from data and never acted on, which its rule tests (they
// count pests, never watch one move) and server rows (counts and refusals) could not see. B-179 (2026-12-14) widened it
// to what the first version could not mark, after three sessions proved those cases by hand: a setting nested in a
// sequence's step (by a path through the schema), behaviour with no data key (a behaviour mark), test-world tests as
// the rows a fault runs (with the mod's test switch), and a fault the plain tests already catch (built again without
// them, and still run against its row).
//
// Two halves:
//   worldProblems  static, run by `node tools/suite.js check` every time (seconds): the marks name real schema
//                  settings and values, or real behaviours with their code; each mark has a row that watches it; rows and faults name only marks; a fault's row exists and watches its key; a
//                  fault's "from" text is in its file exactly once (a fault gone stale after an edit fails at once).
//   worldFaults    the run, `node tools/suite.js world-faults [--mod <id>] [--only <name prefix>[,<another>]]`: the clean tree's
//                  rows first (all must pass), then each fault alone in one copy of suite/, built and run: a console
//                  row on a bare server through headless-test.js --commands, a test-world row on the pack's server
//                  through headless-test.js --test-world (the suite's installed jars swapped for the copy's). A fault
//                  bites only if its own row catches it: a console run that stops AT its row, a test-world test whose
//                  named row fails while every other row passes.
//
// The files (suite/README.md, rule 8):
//   suite/<mod>/schemas/kinds.json   "kinds": { "<kind>": { "schema": ..., "world": ["<path>", "<path>=<value>", ...] } }
//                                    a path is a field ("speed"), fields joined by dots through objects and arrays
//                                    ("steps.settings.repeats": through a step's "settings", whichever step type
//                                    defines it), or a path from one of the schema's definitions ("$defs.recall.sound")
//                                    when a plain path would name settings of several step types; a key's full name
//                                    is <kind>.<entry>: trellis_pest.pattern=swarm, stint_sequence.steps.settings.wrap
//   suite/<mod>/testing/behaviours.json
//                                    { "behaviours": [ { "name": "<a-z0-9->", "says": "<one line>", "file": "<path
//                                      under suite/, in <mod>/src/main/>" } ] }: a behaviour with no data key; its
//                                    key is <mod>/<name> (heddle/chip-replay; no colon, so it is never read as a registry ID)
//   suite/<mod>/testing/*.json       console command rows (headless-test.js --commands); a watching row carries
//                                    "id" ([a-z0-9-]+, unique in the mod) and "watches": ["<key>", ...]
//   minecraft/kubejs/server_scripts/test_world/tests/*.js
//                                    test-world tests may name keys too (watches: ['<key>', ...] beside their id); each
//                                    test is read from its TEST_WORLD_TESTS['<id>'] = ... to the next, and its rows are
//                                    its t.row('<name>', ...) calls and a row helper's check('<name>', ...) calls
//                                    (Stint's e.check, the local check() of Heddle's, Knack's, Qualia's and Lode's tests)
//   suite/<mod>/testing/world-faults.json
//                                    { "commands": "<file in testing/>", "jvmProps": ["..."], "faults": [
//                                      { "name", "key", "row", "file": "<path under suite/>", "from", "to",
//                                        "commands"?: "<another file in testing/>" },      a console row's fault
//                                      { "name", "key", "test": "<test id>", "row": "<its row's name>",
//                                        "file", "from", "to" } ] }                        a test-world row's fault
//                                    ("commands" is the mod's own rows file: --rows runs it even if "faults" is empty)
//                                    "with"?: { "<commands file>": ["<suite mod>", ...] }: suite mods whose jars join that
//                                    file's bare rounds beside what the mod requires (Cantrip's rows with Instinct there)
// A mod with no marks is read for nothing more and fails nothing.
'use strict';
const fs = require('fs');
const os = require('os');
const path = require('path');
const { spawnSync } = require('child_process');
const { GAVE_UP } = require('./headless-slots.js');
const { ofPart, beginSo } = require('./parts.js');

const SEGMENT = /^[A-Za-z_][A-Za-z0-9_]*$/;
const ROW_ID = /^[a-z0-9][a-z0-9-]*$/;
const FAULTS_FILE = 'world-faults.json';
const BEHAVIOURS_FILE = 'behaviours.json';
// A byte-order mark at a file's start, built so no editor turns it into the raw character (knowledge/lessons/shells-and-git.md).
const BOM = new RegExp('^' + String.fromCharCode(0xfeff));

function readJson(file, problems, where) {
  try {
    return JSON.parse(fs.readFileSync(file, 'utf8').replace(BOM, ''));
  } catch (e) {
    problems.push(`${where}: does not parse (${e.message})`);
    return null;
  }
}

const rel = (suiteDir, f) => `suite/${path.relative(suiteDir, f).split(path.sep).join('/')}`;
// An error's first line, with a Gradle failure named by its task alone: tools/suite.js's "gradle <every -P argument>
// build failed (exit 1)" filled a verdict line with the build's jar paths (the proof run on Heddle, B-179).
const firstLine = (e) => String((e && e.message) || e).split('\n')[0].replace(/^gradle .* (\w+) failed \(/, 'gradle $1 failed (');

// A "world" entry: { pathText, segments, fromDefs, value } or null when it is no path (B-179: paths and $defs).
function parseMark(entry) {
  const eq = entry.indexOf('=');
  const pathText = eq < 0 ? entry : entry.slice(0, eq);
  const value = eq < 0 ? undefined : entry.slice(eq + 1);
  if (value === '') return null;
  const segments = pathText.split('.');
  let fromDefs = null;
  if (segments[0] === '$defs') {
    if (segments.length < 3 || !SEGMENT.test(segments[1])) return null;
    fromDefs = segments[1];
    segments.splice(0, 2);
  }
  if (!segments.length || segments.some((s) => !SEGMENT.test(s))) return null;
  return { pathText, segments, fromDefs, value };
}

// A schema walker over one mod's schema files (B-179): resolves local and relative $refs, and sees through allOf,
// anyOf, oneOf and if/then/else, so a step type's settings (picked by an if on its "type") are reachable by a path.
function schemaWalker(problems, where) {
  const docs = new Map();
  const load = (file) => {
    if (!docs.has(file)) docs.set(file, fs.existsSync(file) ? readJson(file, problems, where(file)) : null);
    return docs.get(file);
  };
  const pointer = (doc, frag) => {
    let n = doc;
    for (const p of frag.split('/').filter(Boolean).map((s) => s.replace(/~1/g, '/').replace(/~0/g, '~'))) {
      if (!n || typeof n !== 'object' || !Object.prototype.hasOwnProperty.call(n, p)) return null;
      n = n[p];
    }
    return n && typeof n === 'object' ? n : null;
  };
  const deref = (ref, file) => {
    const hash = ref.indexOf('#');
    const f = hash < 0 ? ref : ref.slice(0, hash);
    const frag = hash < 0 ? '' : ref.slice(hash + 1);
    const target = f ? path.resolve(path.dirname(file), f) : file;
    const doc = load(target);
    const node = doc && pointer(doc, frag);
    const def = /^\/(?:\$defs|definitions)\/([^/]+)$/.exec(frag);
    return node ? { node, file: target, def: def ? def[1] : null } : null;
  };
  // Every node this one stands for: itself, what it refers to, and the branches it combines. Each carries the
  // conditional branch it was reached under (branch: the then, else, anyOf or oneOf member, or null when the way there
  // was only $refs and allOf), so a setting defined unconditionally is told from one that only some step types have.
  // A branch's condition, for messages: the first property an if (or a oneOf/anyOf member) pins to a const or an enum
  // ("kind=burst", "kind=heddle:zone|zone"), or null.
  const condOf = (n) => {
    const props = n && typeof n === 'object' && n.properties && typeof n.properties === 'object' ? n.properties : {};
    for (const [k, v] of Object.entries(props)) {
      if (v && typeof v === 'object' && v.const !== undefined) return `${k}=${v.const}`;
      // an enum names its values (Stint pins a kind with its alias: kind=heddle:zone|zone)
      if (v && typeof v === 'object' && Array.isArray(v.enum) && v.enum.length) return `${k}=${v.enum.join('|')}`;
    }
    return null;
  };
  // Every way a node is reached counts, keyed by (node, branch): a node reached in two branches is an entry in each,
  // and one reached on an unconditional way (branch null) an entry of its own, whatever order the walk takes (reviews
  // of eb6f204e and e5828646: keeping the first way a node was reached made the verdict depend on the order of allOf
  // members). The pairs are finite (a branch is the innermost then, else or member node), so recursive schemas end.
  const pairOf = (seen, node, branch) => {
    let s = seen.get(node);
    if (!s) seen.set(node, (s = new Set()));
    if (s.has(branch)) return false;
    s.add(branch);
    return true;
  };
  const expand = (start) => {
    const out = [];
    const seen = new Map();
    const go = (x) => {
      if (!x || !x.node || typeof x.node !== 'object') return;
      x = { node: x.node, file: x.file, def: x.def || null, branch: x.branch || null, cond: x.cond || null };
      if (!pairOf(seen, x.node, x.branch)) return;
      out.push(x);
      const keep = { file: x.file, def: x.def, branch: x.branch, cond: x.cond };
      if (typeof x.node.$ref === 'string') {
        const d = deref(x.node.$ref, x.file);
        if (d) go({ ...d, branch: x.branch, cond: x.cond });
      }
      if (Array.isArray(x.node.allOf)) for (const n of x.node.allOf) go({ ...keep, node: n });
      for (const k of ['anyOf', 'oneOf']) if (Array.isArray(x.node[k])) for (const n of x.node[k]) go({ ...keep, node: n, branch: n, cond: condOf(n) });
      const ifCond = x.node.if ? condOf(x.node.if) : null;
      if (x.node.then) go({ ...keep, node: x.node.then, branch: x.node.then, cond: ifCond });
      if (x.node.else) go({ ...keep, node: x.node.else, branch: x.node.else, cond: ifCond ? `not ${ifCond}` : null });
    };
    go(start);
    return out;
  };
  // The fields a name reaches from these: a property of any expansion, through arrays' items too, one entry for each
  // (field node, branch) pair, as in expand.
  const child = (list, seg) => {
    const out = [];
    const found = new Map();
    const visited = new Map();
    const visit = (x) => {
      for (const e of expand(x)) {
        // (an expansion starts from x's own branch, so e carries it, or a branch nested inside it)
        if (!pairOf(visited, e.node, e.branch)) continue;
        const props = e.node.properties;
        if (props && typeof props === 'object' && Object.prototype.hasOwnProperty.call(props, seg) && props[seg] && typeof props[seg] === 'object' && pairOf(found, props[seg], e.branch)) {
          out.push({ node: props[seg], file: e.file, def: e.def, branch: e.branch, cond: e.cond });
        }
        if (e.node.items && typeof e.node.items === 'object' && !Array.isArray(e.node.items)) visit({ node: e.node.items, file: e.file, def: e.def, branch: e.branch, cond: e.cond });
      }
    };
    for (const x of list) visit(x);
    return out;
  };
  // The values one setting allows: the enum and const values of its nodes, through their expansions.
  const values = (list) => {
    const out = [];
    let any = false;
    for (const e of list.flatMap((x) => expand(x))) {
      if (Array.isArray(e.node.enum)) {
        any = true;
        out.push(...e.node.enum);
      }
      if (e.node.const !== undefined) {
        any = true;
        out.push(e.node.const);
      }
    }
    return any ? [...new Set(out.map(String))] : null;
  };
  return { load, expand, child, values };
}

// One mod's data marks: [{ key, kind }], with a problem for each entry that names no setting or value of its kind's
// schema (such a mark is left out, so it is reported once, not again as unwatched and unbroken).
function modMarks(suiteDir, mod, problems) {
  const kindsFile = path.join(suiteDir, mod, 'schemas', 'kinds.json');
  const out = [];
  if (!fs.existsSync(kindsFile)) return out;
  const say = (what) => problems.push(`${mod}: world: ${what}`);
  const j = readJson(kindsFile, problems, `${mod}: world: ${rel(suiteDir, kindsFile)}`);
  if (!j || !j.kinds || typeof j.kinds !== 'object') return out;
  const walker = schemaWalker(problems, (f) => `${mod}: world: ${rel(suiteDir, f)}`);
  for (const [kind, def] of Object.entries(j.kinds)) {
    if (!def || def.world === undefined) continue;
    if (!Array.isArray(def.world) || def.world.some((w) => typeof w !== 'string')) {
      say(`${kind}: "world" must be a list of paths, each with or without "=value"`);
      continue;
    }
    const schemaFile = path.join(suiteDir, mod, 'schemas', String(def.schema || ''));
    const schema = def.schema && fs.existsSync(schemaFile) ? walker.load(schemaFile) : null;
    if (!schema) {
      say(`${kind}: its schema ${def.schema || '(none named)'} can't be read, so its marks can't be checked`);
      continue;
    }
    const seen = new Set();
    for (const entry of def.world) {
      const m = parseMark(entry);
      const key = `${kind}.${entry}`;
      if (!m) {
        say(`${key}: not a field or field=value (or a path of fields, a.b.c or $defs.<name>.<field>, with or without =value)`);
        continue;
      }
      if (seen.has(entry)) {
        say(`${key}: marked twice`);
        continue;
      }
      seen.add(entry);
      let here;
      if (m.fromDefs) {
        const defs = (schema.$defs && schema.$defs[m.fromDefs]) || null;
        if (!defs || typeof defs !== 'object') {
          say(`${key}: ${def.schema} has no definition "$defs.${m.fromDefs}"`);
          continue;
        }
        here = [{ node: defs, file: schemaFile, def: m.fromDefs }];
      } else here = [{ node: schema, file: schemaFile, def: null }];
      let missing = null;
      m.segments.forEach((seg, i) => {
        if (missing !== null) return;
        here = walker.child(here, seg);
        if (!here.length) missing = i;
      });
      if (missing !== null) {
        if (m.segments.length === 1 && !m.fromDefs) say(`${key}: ${def.schema} has no property "${m.segments[0]}"`);
        else {
          const under = [m.fromDefs ? `$defs.${m.fromDefs}` : null, ...m.segments.slice(0, missing)].filter(Boolean).join('.');
          say(`${key}: ${def.schema} has no property path "${m.pathText}" (nothing named "${m.segments[missing]}"${under ? ` under "${under}"` : ' at its top'})`);
        }
        continue;
      }
      // One setting, or several. Never counted by what a node holds (a review of 751f4211: a keys-only rule refused
      // Stint's floor=ore and passed a boolean and an enum of one name), nor by definition alone (a review of
      // a18cd938: Cantrip's bonuses.scope, an enum beside a $ref in an allOf, counted twice). A field reached on an
      // unconditional path ($refs and allOf) is one setting, and the same field in a conditional branch only narrows
      // it ("optional": { "const": false } in a step type's "then", Stint's "floor" narrowed to "none"). A field
      // reached only in conditional branches is one setting per definition there (each distinct field node, however
      // many branches reach it: a review of e5828646 found one definition reached in two branches kept only the first,
      // and the answer turned on the order of allOf members): a step type's settings, picked by an if on its "type",
      // are each their own, and so are those of the members of a oneOf or anyOf. This fails closed: the field that
      // picks a oneOf shape (Qualia's shape.type) counts once per shape and cannot be marked by a path. Telling such a
      // field from two real settings of one name (an enum "mode" in each of two members) is not possible from the
      // schema's shape alone: a rule that left members' pins out of the count passed the second (a review of
      // 3c4a1099), so none is tried.
      if (!here.some((x) => !x.branch)) {
        // each definition's label is the first of its labels in sorted order, and the labels are listed sorted, so
        // the message does not depend on the walk's order either
        const defs = new Map();
        const labelOf = (x) => (x.def ? `$defs.${x.def}` : [x.cond || 'a branch', x.file === schemaFile ? null : `of ${path.basename(x.file)}`].filter(Boolean).join(' '));
        for (const x of here) {
          const l = labelOf(x);
          if (!defs.has(x.node) || l < defs.get(x.node)) defs.set(x.node, l);
        }
        if (defs.size > 1) {
          const labels = [...defs.values()].sort();
          const last = m.segments[m.segments.length - 1];
          const ownDefs = here.every((x) => x.def && x.file === schemaFile);
          say(`${key}: "${m.pathText}" in ${def.schema} names ${defs.size} different settings (in ${labels.join(', ')}): ${ownDefs ? `start the path at the one meant ($defs.<name>.${last})` : 'no path from this schema tells them apart, so a path cannot mark one of them yet (an unmarked setting stays a reviewer\'s question)'}`);
          continue;
        }
      }
      if (m.value !== undefined) {
        const field = m.segments.length === 1 && !m.fromDefs ? m.segments[0] : m.pathText;
        const allowed = walker.values(here);
        if (!allowed) {
          say(`${key}: "${field}" in ${def.schema} has no enum or const, so a value can't be marked (mark the field alone)`);
          continue;
        }
        if (!allowed.includes(m.value)) {
          say(`${key}: "${m.value}" is not one of ${def.schema}'s values for "${field}" (${allowed.join(', ')})`);
          continue;
        }
      }
      out.push({ key, kind });
    }
  }
  return out;
}

// One mod's behaviour marks (B-179): [{ key }] from testing/behaviours.json, each a behaviour acted on in the world with
// no data key behind it, named with the code it lives in (the file must exist, so a mark whose code moved fails).
function modBehaviours(suiteDir, mod, problems) {
  const file = path.join(suiteDir, mod, 'testing', BEHAVIOURS_FILE);
  const out = [];
  if (!fs.existsSync(file)) return out;
  const where = rel(suiteDir, file);
  const say = (what) => problems.push(`${mod}: world: ${where}: ${what}`);
  const j = readJson(file, problems, `${mod}: world: ${where}`);
  if (!j) return out;
  if (!Array.isArray(j.behaviours)) {
    say('must be { "behaviours": [{ "name", "says", "file" }] }');
    return out;
  }
  const names = new Set();
  j.behaviours.forEach((b, i) => {
    const at = b && typeof b.name === 'string' ? `behaviour "${b.name}"` : `behaviour ${i + 1}`;
    if (!b || typeof b.name !== 'string' || !ROW_ID.test(b.name)) {
      say(`${at}: needs a "name" of lower-case letters, digits and hyphens`);
      return;
    }
    if (names.has(b.name)) {
      say(`${at}: the name is used twice`);
      return;
    }
    names.add(b.name);
    let ok = true;
    if (typeof b.says !== 'string' || !b.says.trim()) {
      say(`${at}: needs "says", one line on what the world does`);
      ok = false;
    }
    const target = typeof b.file === 'string' && b.file ? path.resolve(suiteDir, b.file) : null;
    const own = path.resolve(suiteDir, mod, 'src', 'main') + path.sep;
    if (!target) {
      say(`${at}: needs "file", the code it lives in (a path under suite/)`);
      ok = false;
    } else if (!target.startsWith(own)) {
      say(`${at}: its file suite/${b.file} is outside suite/${mod}/src/main/ (a behaviour lives in the mod's own code)`);
      ok = false;
    } else if (!fs.existsSync(target)) {
      say(`${at}: its file suite/${b.file} is missing (moved or renamed?)`);
      ok = false;
    }
    if (ok) out.push({ key: `${mod}/${b.name}` });
  });
  return out;
}

// One mod's command rows that carry an id or watches: [{ id, watches, file, index }] (index: the row's place in its
// file, from 1, as headless-test.js counts commands).
function modRows(suiteDir, mod, problems) {
  const dir = path.join(suiteDir, mod, 'testing');
  const out = [];
  if (!fs.existsSync(dir)) return out;
  const say = (what) => problems.push(`${mod}: world: ${what}`);
  const ids = new Map();
  for (const name of fs.readdirSync(dir).filter((f) => f.endsWith('.json') && f !== FAULTS_FILE && f !== BEHAVIOURS_FILE).sort()) {
    const file = path.join(dir, name);
    const list = readJson(file, problems, `${mod}: world: ${rel(suiteDir, file)}`);
    if (!Array.isArray(list)) continue;
    list.forEach((row, i) => {
      // Only a watching row is the rule's: an id alone on a row is the mod's own business (a review of 1595716e: a
      // mod with nothing marked pays nothing).
      if (!row || row.watches === undefined) return;
      const where = `${rel(suiteDir, file)} command ${i + 1}`;
      if (!Array.isArray(row.watches) || !row.watches.length || row.watches.some((w) => typeof w !== 'string')) say(`${where}: "watches" must be a non-empty list of keys`);
      if (typeof row.id !== 'string' || !ROW_ID.test(row.id)) {
        say(`${where}: a watching row needs an "id" of lower-case letters, digits and hyphens`);
        return;
      }
      if (ids.has(row.id)) say(`${where}: the id "${row.id}" is also ${ids.get(row.id)}`);
      ids.set(row.id, where);
      out.push({ id: row.id, watches: Array.isArray(row.watches) ? row.watches.filter((w) => typeof w === 'string') : [], file: name, index: i + 1, where });
    });
  }
  return out;
}

// The test world's tests that name keys: [{ id, watches, rows, where }]. Read as text, as other tools read those
// scripts, one test at a time (below): its first `id: '...'`, every quoted key in its `watches: [...]`, and the names
// of its t.row('<name>', ...) calls and of a row helper's check('<name>', ...) calls, a method or a plain function,
// each of which records t.row(name, ...): Stint's e.check (a review of a18cd938), and the local check() of 20 test
// files of Heddle, Knack, Qualia and Lode (a review of eb6f204e). B-179: a test-world fault names one of them.
function testWorldRows(testsDir) {
  const out = [];
  if (!testsDir || !fs.existsSync(testsDir)) return out;
  for (const name of fs.readdirSync(testsDir).filter((f) => f.endsWith('.js')).sort()) {
    const text = fs.readFileSync(path.join(testsDir, name), 'utf8');
    // Several tests may share a file (Stint's t1_stint_core.js holds T1 to T8): each is read from its own
    // TEST_WORLD_TESTS['<id>'] = ... up to the next one (a review of 751f4211: one read per file gave a later test's
    // watch and rows to the first). A file with no such line is read whole.
    const starts = [...text.matchAll(/\bTEST_WORLD_TESTS\[\s*['"]([^'"]+)['"]\s*\]\s*=(?!=)/g)];
    const parts = starts.length ? starts.map((s, i) => ({ id: s[1], text: text.slice(s.index, i + 1 < starts.length ? starts[i + 1].index : text.length) })) : [{ id: null, text }];
    for (const part of parts) {
      const w = /\bwatches\s*:\s*\[([^\]]*)\]/.exec(part.text);
      if (!w) continue;
      const id = /\bid\s*:\s*['"]([^'"]+)['"]/.exec(part.text);
      const watches = [...w[1].matchAll(/['"]([^'"]+)['"]/g)].map((m) => m[1]);
      const rows = [...new Set([...part.text.matchAll(/\b(?:t\.row|check)\(\s*(['"])((?:(?!\1)[^\\\n])*)\1/g)].map((m) => m[2]))];
      out.push({ id: id ? id[1] : part.id || name, watches, rows, where: `test world ${name}` });
    }
  }
  return out;
}

// One mod's world-faults.json: { commands, jvmProps, faults: [...] } or null. A fault with "test" is a test-world
// row's (B-179); any other is a console row's.
function modFaults(suiteDir, mod, problems) {
  const file = path.join(suiteDir, mod, 'testing', FAULTS_FILE);
  if (!fs.existsSync(file)) return null;
  const say = (what) => problems.push(`${mod}: world: ${rel(suiteDir, file)}: ${what}`);
  const j = readJson(file, problems, `${mod}: world: ${rel(suiteDir, file)}`);
  if (!j) return null;
  if (!Array.isArray(j.faults) || (j.commands !== undefined && typeof j.commands !== 'string')) {
    say('must be { "commands": "<file in testing/>", "jvmProps": [...], "faults": [...] }');
    return null;
  }
  if (j.jvmProps !== undefined && (!Array.isArray(j.jvmProps) || j.jvmProps.some((p) => typeof p !== 'string' || !/^[\w.-]+=/.test(p)))) say('"jvmProps" must be a list of "name=value"');
  let beside = j.with === undefined ? {} : j.with;
  if (!beside || typeof beside !== 'object' || Array.isArray(beside) || Object.values(beside).some((l) => !Array.isArray(l) || !l.length || l.some((x) => typeof x !== 'string'))) {
    say('"with" must be { "<commands file>": ["<suite mod>", ...] }');
    beside = {};
  }
  const names = new Set();
  const faults = [];
  j.faults.forEach((f, i) => {
    const fields = ['name', 'key', 'row', 'file', 'from', 'to'];
    if (f && f.test !== undefined) fields.push('test');
    const bad = fields.filter((k) => typeof (f && f[k]) !== 'string' || (k !== 'to' && !f[k]));
    if (bad.length) {
      say(`fault ${i + 1}: needs ${bad.map((k) => `"${k}"`).join(', ')} as text`);
      return;
    }
    if (names.has(f.name)) say(`fault "${f.name}": the name is used twice`);
    names.add(f.name);
    if (f.from === f.to) say(`fault "${f.name}": "to" is the same as "from"`);
    if (f.test !== undefined) faults.push({ ...f, commands: undefined });
    else faults.push({ ...f, commands: typeof f.commands === 'string' ? f.commands : j.commands });
  });
  return { commands: j.commands, jvmProps: j.jvmProps || [], beside, faults, file };
}

// Every problem of the rule, each "<mod>: world: <what>". mods: the suite mods' IDs (their folders under suiteDir).
function worldProblems(suiteDir, mods, testsDir) {
  const problems = [];
  const per = mods.map((mod) => ({
    mod,
    marks: [...modMarks(suiteDir, mod, problems), ...modBehaviours(suiteDir, mod, problems)],
    rows: modRows(suiteDir, mod, problems),
    faults: modFaults(suiteDir, mod, problems),
  }));
  const marked = new Map(); // key -> mod
  for (const p of per) for (const m of p.marks) marked.set(m.key, p.mod);
  const twRows = testWorldRows(testsDir);
  const allRows = [...per.flatMap((p) => p.rows.map((r) => ({ ...r, mod: p.mod }))), ...twRows.map((r) => ({ ...r, mod: null }))];
  // A row or a fault naming a key nobody marks.
  for (const r of allRows) {
    for (const key of r.watches) if (!marked.has(key)) problems.push(`${r.mod || 'suite'}: world: ${r.where}: row ${r.id} watches ${key}, which nothing marks (a schemas/kinds.json "world" list or a testing/${BEHAVIOURS_FILE})`);
  }
  for (const p of per) {
    const faults = p.faults ? p.faults.faults : [];
    for (const [file, ids] of Object.entries(p.faults ? p.faults.beside : {})) {
      if (!fs.existsSync(path.join(suiteDir, p.mod, 'testing', file))) problems.push(`${p.mod}: world: "with" names testing/${file}, which is missing`);
      for (const id of ids) if (id === p.mod || !mods.includes(id)) problems.push(`${p.mod}: world: "with" names ${id} for testing/${file}, which is not another suite mod`);
    }
    for (const m of p.marks) {
      if (!allRows.some((r) => r.watches.includes(m.key))) problems.push(`${p.mod}: world: ${m.key} is marked, and no server row watches it (a "watches" entry in suite/${p.mod}/testing/*.json, or a test-world test)`);
    }
    for (const f of faults) {
      const at = `fault "${f.name}"`;
      if (marked.get(f.key) !== p.mod) {
        problems.push(`${p.mod}: world: ${at}: ${f.key} is not a key ${p.mod} marks`);
        continue;
      }
      if (f.test !== undefined) {
        // A test-world row's fault (B-179): the test exists, watches the key, and has a row of that name.
        const tests = twRows.filter((t) => t.id === f.test);
        if (!tests.length) problems.push(`${p.mod}: world: ${at}: no test-world test that names keys has the id "${f.test}"`);
        else if (tests.length > 1) problems.push(`${p.mod}: world: ${at}: ${tests.length} test-world tests have the id "${f.test}" (${tests.map((t) => t.where).join(', ')})`);
        else if (!tests[0].watches.includes(f.key)) problems.push(`${p.mod}: world: ${at}: test ${f.test} does not watch ${f.key}`);
        else if (!tests[0].rows.includes(f.row)) problems.push(`${p.mod}: world: ${at}: "${f.row}" is not a row of test ${f.test} (no t.row('${f.row}', ...) or check('${f.row}', ...) in ${tests[0].where.replace(/^test world /, '')})`);
      } else if (typeof f.commands !== 'string' || !f.commands) {
        problems.push(`${p.mod}: world: ${at}: names no commands file (a "commands" of its own, or the file's)`);
      } else {
        const commandsFile = path.join(suiteDir, p.mod, 'testing', f.commands);
        if (!fs.existsSync(commandsFile)) problems.push(`${p.mod}: world: ${at}: its commands file testing/${f.commands} is missing`);
        const row = p.rows.find((r) => r.id === f.row);
        if (!row) problems.push(`${p.mod}: world: ${at}: no command row of ${p.mod} has the id "${f.row}"`);
        else if (row.file !== f.commands) problems.push(`${p.mod}: world: ${at}: row "${f.row}" is in testing/${row.file}, not in the file it runs (testing/${f.commands})`);
        else if (!row.watches.includes(f.key)) problems.push(`${p.mod}: world: ${at}: row "${f.row}" does not watch ${f.key}`);
      }
      // The fault breaks the mod's own code, never its rows, its schemas or another mod: a fault that rewrote its own
      // row's waitFor would stop the run at that row with nothing in the mod changed (a review of 1595716e).
      const target = path.resolve(suiteDir, f.file);
      const own = path.resolve(suiteDir, p.mod, 'src', 'main') + path.sep;
      if (!target.startsWith(own)) problems.push(`${p.mod}: world: ${at}: its file suite/${f.file} is outside suite/${p.mod}/src/main/ (a fault changes the mod's own code, never its rows, schemas or another mod)`);
      else if (!fs.existsSync(target)) problems.push(`${p.mod}: world: ${at}: its file suite/${f.file} is missing`);
      else {
        const n = fs.readFileSync(target, 'utf8').split(f.from).length - 1;
        if (n !== 1) problems.push(`${p.mod}: world: ${at}: its "from" text is in suite/${f.file} ${n} times, not once (stale after an edit?)`);
      }
    }
  }
  return problems;
}

// ---------- the run ----------

// The verdict on one console run from headless-test.js's "console commands:" line (headless-test.js commandsStopLine)
// and the row the fault names (1-based place in its commands file).
function faultVerdict(stopLine, rowIndex) {
  if (!stopLine) return { bites: false, verdict: 'the run printed no "console commands:" line (it failed before the server came up)' };
  if (/never started/.test(stopLine)) return { bites: false, verdict: 'stopped before the commands started (loading broke): proves nothing about the watch' };
  if (/all \d+ finished/.test(stopLine)) return { bites: false, verdict: 'MISSED: every row passed' };
  // The server went away or the run's limit ran out during a row: a crash, not the row's catch (a review of 1595716e).
  const aborted = /aborted at command (\d+) of \d+: (.*)$/.exec(stopLine);
  if (aborted) return { bites: false, verdict: `ABORTED during command ${aborted[1]} (${aborted[2]}): a crash or the time limit, not its row's catch` };
  const m = /stopped at command (\d+) of (\d+)/.exec(stopLine);
  if (!m) return { bites: false, verdict: `unreadable: ${stopLine}` };
  const at = Number(m[1]);
  if (at === rowIndex) return { bites: true, verdict: `bites at its row (command ${at})` };
  if (at < rowIndex) return { bites: false, verdict: `stopped EARLIER, at command ${at}, before its row (command ${rowIndex}): proves nothing about the watch` };
  return { bites: false, verdict: `MISSED: its row (command ${rowIndex}) passed; the run stopped later, at command ${at}` };
}

// The verdict on one test-world run (B-179) from the runner's results (latest.json: { tests: [{ id, status, note,
// rows: [{ name, status, note }] }] }), the test and the row the fault names. A test-world test runs every row, so the
// fault bites when its row fails and every other row passes; another row failing too means the fault is not narrow
// enough to show which watch caught it (the hand proofs of B-178 and B-183 held each fault to its own row alone).
function testVerdict(report, testId, rowName) {
  if (!report || !Array.isArray(report.tests)) return { bites: false, verdict: 'the run left no test-world results (it stopped before the tests ran)' };
  const t = report.tests.find((x) => x.id === testId);
  if (!t) return { bites: false, verdict: `test ${testId} is not in the run's results: it did not run` };
  const note = t.note ? `: ${t.note}` : '';
  if (t.status === 'skipped') return { bites: false, verdict: `SKIPPED${note}: proves nothing (is the mod's test switch in jvmProps?)` };
  const rows = Array.isArray(t.rows) ? t.rows : [];
  const mine = rows.filter((r) => r.name === rowName);
  if (!mine.length) return { bites: false, verdict: `its row "${rowName}" never ran (the test ended ${t.status}${note}): proves nothing about the watch` };
  if (mine.every((r) => r.status === 'pass')) return { bites: false, verdict: `MISSED: its row "${rowName}" passed` };
  const failed = mine.find((r) => r.status === 'fail');
  if (!failed) {
    const other = mine.find((r) => r.status !== 'pass');
    return { bites: false, verdict: `its row "${rowName}" ended ${other.status}${other.note ? ` (${other.note})` : ''}, not fail: an error or an unsure answer is not its row's catch` };
  }
  const others = rows.filter((r) => r.name !== rowName && r.status !== 'pass' && r.status !== 'skipped');
  if (others.length) return { bites: false, verdict: `its row "${rowName}" failed, and so did ${others.map((r) => `"${r.name}" (${r.status})`).join(', ')}: choose a fault that breaks only what its row watches` };
  // The test itself must end failed: one that errored or ran out of time after its row failed ended on a crash or
  // the limit, as a console run aborted during its row does (a review of 751f4211).
  if (t.status !== 'fail') return { bites: false, verdict: `its row "${rowName}" failed, but the test ended ${t.status}${note}: a crash or the time limit, not its row's catch` };
  return { bites: true, verdict: `bites at its row "${rowName}"${failed.note ? ` (${failed.note})` : ''}` };
}

// The runner's results file in a --collect-dir: <dir>/test-world/<world>/latest.json (headless-test.js collectLocal).
function readTestReport(dir) {
  const base = path.join(dir, 'test-world');
  if (!fs.existsSync(base)) return null;
  for (const world of fs.readdirSync(base).sort()) {
    const f = path.join(base, world, 'latest.json');
    if (fs.existsSync(f)) {
      try {
        return JSON.parse(fs.readFileSync(f, 'utf8').replace(BOM, ''));
      } catch (e) {
        return null;
      }
    }
  }
  return null;
}

// The rows files a run starts with: those its faults use, and with rowsOnly the mod's own too, so that a mod with no
// faults still has its rows run.
function rowFiles(set, faults, rowsOnly) {
  return [...new Set([...(rowsOnly && set.commands ? [set.commands] : []), ...faults.map((f) => f.commands)])];
}

// deps (from tools/suite.js): { ROOT, SUITE_MODS, build(opts, suiteDir, stamp, mods, { tests }) -> { jars },
// copySuite(src, dst), serverArgs(opts, main, jars) -> argv for headless-test.js, mainFolder(),
// withRequirements(mod, mods), installedSuiteIds(main) -> the suite mods whose jars the pack holds }.
function worldFaults(opts, deps) {
  const folders = []; // the copies, one per mod, removed however the run ends
  try {
    return runFaults(opts, deps, folders);
  } finally {
    for (const f of folders) fs.rmSync(f, { recursive: true, force: true });
  }
}

// The console's last lines after a row failed: another machine's log is all that is left of its run.
function showConsole(file, lines = 40) {
  if (!file || !fs.existsSync(file)) return;
  console.log(`world-faults: the last lines of ${path.basename(file)}:`);
  for (const l of fs.readFileSync(file, 'utf8').trimEnd().split(/\r?\n/).slice(-lines)) console.log(`  | ${l.slice(0, 400)}`);
}
function runFaults(opts, deps, folders) {
  const suiteDir = path.join(deps.ROOT, 'suite');
  const ids = deps.SUITE_MODS.map((m) => m.id);
  const testsDir = path.join(deps.ROOT, 'minecraft', 'kubejs', 'server_scripts', 'test_world', 'tests');
  const problems = worldProblems(suiteDir, ids, testsDir);
  if (problems.length) throw Object.assign(new Error(`fix the rule's static problems first (node tools/suite.js check):\n${problems.join('\n')}`), { exit: 1 });
  const mods = ids.filter((id) => (!opts.mod || id === opts.mod) && fs.existsSync(path.join(suiteDir, id, 'testing', FAULTS_FILE)));
  if (opts.mod && !mods.length) throw new Error(`${opts.mod} has no suite/${opts.mod}/testing/${FAULTS_FILE}`);
  const main = deps.mainFolder();
  const installed = deps.installedSuiteIds ? deps.installedSuiteIds(main) : [];
  const results = [];
  // without the faults this run leaves out anyway: a group that holds no others must not go missing in silence
  const here = (f) => !(opts.bareOnly && f.test !== undefined);
  const asked = new Set(beginSo(mods.flatMap((id) => modFaults(suiteDir, id, []).faults.filter(here).map((f) => f.name)), opts.only));
  for (const id of mods) {
    const mod = deps.SUITE_MODS.find((m) => m.id === id);
    const set = modFaults(suiteDir, id, []);
    const all = set.faults.filter((f) => here(f) && asked.has(f.name));
    if (!all.length && !(opts.rowsOnly && set.commands)) continue;
    const faults = ofPart(all, opts.part);
    const need = deps.withRequirements(mod, deps.SUITE_MODS).map((m) => m.id);
    // Every run is from one copy of suite/, the clean one too: building in suite/ itself would leave its jars
    // unstamped, and `server` and `install` would then refuse them until the next check (a review of 1595716e). Each
    // fault is taken out again after its run, so the next build starts from the clean text and builds only what changed.
    // target: { commands } (a console run on a bare server) or { test } (a test-world run on the pack's server, the
    // pack's suite jars swapped for the copy's: every suite mod the pack holds, and this mod with what it requires).
    // change(dir) edits the copy before its build (a fault) and returns what puts it back, or nothing (the clean rows).
    const base = fs.mkdtempSync(path.join(os.tmpdir(), 'suite-world-'));
    folders.push(base);
    const dir = path.join(base, 'suite');
    deps.copySuite(suiteDir, dir);
    const run = (target, label, change) => {
      console.log(`world-faults: ${label}`);
      const collect = target.test ? fs.mkdtempSync(path.join(os.tmpdir(), 'suite-world-results-')) : null;
      let undo = null;
      try {
        if (change) undo = change(dir);
        let jars;
        let plainTests = null;
        try {
          ({ jars } = deps.build(opts, dir, null, deps.SUITE_MODS, { tests: true }));
        } catch (e) {
          if (e.slotBusy) throw e; // no build slot in time says nothing about the tests
          if (!change) return { built: false, why: firstLine(e) };
          // A fault the plain tests already catch (B-179): built again without them, so its row is still run; the
          // clean copy built with them, so this failure is theirs (or another check's), never the compiler's.
          try {
            ({ jars } = deps.build(opts, dir, null, deps.SUITE_MODS, { tests: false }));
            plainTests = firstLine(e);
          } catch (e2) {
            if (e2.slotBusy) throw e2;
            return { built: false, why: firstLine(e2) };
          }
        }
        let args;
        if (target.test) {
          args = deps.serverArgs({ ...opts, bare: false, replaceInstalled: true }, main, jars.filter((j) => need.includes(j.mod.id) || installed.includes(j.mod.id)));
          args.push('--test-world', target.test, '--collect-dir', collect);
        } else {
          const there = (set.beside[target.commands] || []).flatMap((x) => deps.withRequirements(deps.SUITE_MODS.find((m) => m.id === x), deps.SUITE_MODS).map((m) => m.id));
          args = deps.serverArgs({ ...opts, bare: true }, main, jars.filter((j) => need.includes(j.mod.id) || there.includes(j.mod.id)));
          args.push('--commands', path.join(dir, id, 'testing', target.commands));
        }
        for (const p of set.jvmProps) args.push('--jvm-prop', p);
        const r = spawnSync(process.execPath, args, { cwd: deps.ROOT, encoding: 'utf8', maxBuffer: 1 << 28, stdio: ['ignore', 'pipe', 'inherit'] });
        // No slot in time says nothing about the row.
        if (r.status === GAVE_UP) throw Object.assign(new Error(`${label}: its server got no slot in time\nGAVE UP: not finished, the rest never ran (the server's own line is above)`), { exit: GAVE_UP });
        const out = r.stdout || '';
        const line = /^console commands: .+$/m.exec(out);
        const log = /^console output: (.+)$/m.exec(out);
        return { built: true, plainTests, line: line ? line[0] : null, exit: r.status, stdout: out, log: log ? log[1].trim() : null, report: collect ? readTestReport(collect) : null };
      } finally {
        if (undo) undo();
        if (collect) fs.rmSync(collect, { recursive: true, force: true });
      }
    };
    const commandFaults = faults.filter((f) => f.test === undefined);
    const testFaults = faults.filter((f) => f.test !== undefined);
    // The clean tree first, each commands file and each test the faults run: every row must pass.
    for (const name of rowFiles(set, commandFaults, opts.rowsOnly)) {
      const clean = run({ commands: name }, `${id}: the clean tree's rows (testing/${name})`, null);
      if (!clean.built || !clean.line || !/all \d+ finished/.test(clean.line) || clean.exit !== 0) {
        if (clean.stdout) process.stdout.write(clean.stdout);
        showConsole(clean.log);
        throw Object.assign(new Error(`${id}: the clean tree's rows in testing/${name} do not all pass (${clean.built ? `${clean.line || 'no commands line'}, exit ${clean.exit}` : `the build failed: ${clean.why}`}): fix them before proving faults`), { exit: 1 });
      }
      console.log(`world-faults: ${id}: the clean tree's rows pass (testing/${name})`);
    }
    if (opts.rowsOnly) {
      console.log(`world-faults: ${id}: rows only, no fault planted`);
      continue;
    }
    for (const test of [...new Set(testFaults.map((f) => f.test))]) {
      const clean = run({ test }, `${id}: the clean tree's test-world test ${test}`, null);
      const t = clean.report && Array.isArray(clean.report.tests) ? clean.report.tests.find((x) => x.id === test) : null;
      const rows = t && Array.isArray(t.rows) ? t.rows : [];
      const absent = testFaults.filter((f) => f.test === test && !rows.some((r) => r.name === f.row)).map((f) => `"${f.row}"`);
      const bad = rows.filter((r) => r.status !== 'pass').map((r) => `"${r.name}" ${r.status}`);
      if (!clean.built || !t || t.status !== 'pass' || bad.length || absent.length || clean.exit !== 0) {
        if (clean.stdout) process.stdout.write(clean.stdout);
        const why = !clean.built ? `the build failed: ${clean.why}`
          : !t ? 'it is not in the run\'s results'
          : t.status !== 'pass' ? `${t.status}${t.note ? `: ${t.note}` : ''}`
          : bad.length ? `rows not passing: ${bad.join(', ')}`
          : absent.length ? `the faults' rows never ran: ${absent.join(', ')}`
          : `exit ${clean.exit}`;
        throw Object.assign(new Error(`${id}: the clean tree's test-world test ${test} does not pass (${why}): fix it before proving faults`), { exit: 1 });
      }
    }
    const rows = modRows(suiteDir, id, []);
    for (const f of faults) {
      const row = f.test === undefined ? rows.find((r) => r.id === f.row) : null;
      const where = f.test === undefined ? `row ${f.row} (command ${row.index})` : `test ${f.test}'s row "${f.row}"`;
      const r = run(f.test === undefined ? { commands: f.commands } : { test: f.test }, `${id}: fault "${f.name}" (${f.key}), expected to be caught at ${where}`, (dir) => {
        const target = path.join(dir, ...f.file.split('/'));
        const text = fs.readFileSync(target, 'utf8');
        if (text.split(f.from).length !== 2) throw new Error(`fault "${f.name}": its "from" text is not in suite/${f.file} exactly once`);
        fs.writeFileSync(target, text.split(f.from).join(f.to));
        return () => fs.writeFileSync(target, text);
      });
      let v;
      if (!r.built) v = { bites: false, verdict: `CAUGHT BY THE BUILD even without the plain tests (${r.why}): the compiler or another build step, never its row` };
      else v = f.test === undefined ? faultVerdict(r.line, row.index) : testVerdict(r.report, f.test, f.row);
      if (r.plainTests) v = { ...v, plainTests: true, verdict: `${v.verdict}; the plain tests catch it too (${r.plainTests}), so it was built again without them` };
      results.push({ mod: id, name: f.name, key: f.key, ...v });
      console.log(`${v.bites ? 'BITES ' : 'FAILED'} ${id}: ${f.name} (${f.key}): ${v.verdict}${!v.bites && r.log ? `; console: ${r.log}` : ''}`);
    }
  }
  const bad = results.filter((r) => !r.bites);
  if (opts.rowsOnly) return results;
  if (!results.length) console.log('world-faults: no faults to run');
  else if (bad.length) throw Object.assign(new Error(`${bad.length} of ${results.length} world fault(s) did not bite at their row`), { exit: 1, results });
  else console.log(`world-faults: OK, each of the ${results.length} fault(s) was caught by its own row`);
  return results;
}

module.exports = { worldProblems, modMarks, modBehaviours, modRows, testWorldRows, modFaults, rowFiles, faultVerdict, testVerdict, readTestReport, worldFaults, parseMark, firstLine, FAULTS_FILE, BEHAVIOURS_FILE };
