// Checks the pack's Easy NPC presets (text files) before the game sees them.
//
//   node tools/npc-check.js              check every preset under minecraft/kubejs/data/*/easy_npc/preset/
//   node tools/npc-check.js <file>...    check only these files
//   node tools/npc-check.js --selftest   run the checker on built-in broken presets; each must be caught
//   node tools/npc-check.js --ids        print each preset's import ID (for /easy_npc preset import_new data <id>)
//
// What it checks (playbook: knowledge/guides/custom-npcs/index.md, "Writing NPCs as text"):
//   - the file parses as SNBT, is named lower_case.npc.snbt and has PresetMetadata and data
//   - data.id is an entity type in reference/dumps/entity_type.txt, and PresetMetadata.entityTypeId matches it
//   - PresetUUID, when present (it's optional), is four ints and no two presets share one
//   - every dialog has a Label, labels are unique, one is "default", and every OPEN_NAMED_DIALOG names a label
//   - every item stack's id is in reference/dumps/item.txt: a compound with id and count, or with an id
//     under its own item key (*Item, *Items, buy*, sell, result; 1.21.1 defaults a missing count to 1)
//   - every translation key in the pack's own namespaces (a string "text.<ns>.<key>", or "translate" in a
//     JSON text component) is in minecraft/kubejs/assets/<ns>/lang/en_us.json; a namespace one or two
//     letters off faetouched is flagged as a typo
//   - strings use only the escapes Minecraft takes (\\ and the quote), and no list mixes value types
//     (numbers count by NBT type, by TagParser's own patterns: 1b and 2.0d don't mix, true is a byte, a
//     bare 1e5 is a string), and a typed array [B;/[I;/[L; holds only its own number type
// Exit code 0 when every file passes, 1 when any fails, 2 on a usage error.

const fs = require('fs');
const path = require('path');

const ROOT = path.resolve(__dirname, '..');
const DATA = path.join(ROOT, 'minecraft', 'kubejs', 'data');
const ASSETS = path.join(ROOT, 'minecraft', 'kubejs', 'assets');
const DUMPS = path.join(ROOT, 'reference', 'dumps');

// ---------- SNBT parser ----------
const FLOATISH = '[-+]?(?:[0-9]+[.]?|[0-9]*[.][0-9]+)(?:e[-+]?[0-9]+)?';
const INTISH = '[-+]?(?:0|[1-9][0-9]*)';
const NUMBER_PATTERNS = [
  ['f', new RegExp(`^(${FLOATISH})f$`, 'i')],
  ['b', new RegExp(`^(${INTISH})b$`, 'i')],
  ['l', new RegExp(`^(${INTISH})l$`, 'i')],
  ['s', new RegExp(`^(${INTISH})s$`, 'i')],
  ['i', new RegExp(`^(${INTISH})$`, 'i')],
  ['d', new RegExp(`^(${FLOATISH})d$`, 'i')],
  ['d', new RegExp('^([-+]?(?:[0-9]+[.]|[0-9]*[.][0-9]+)(?:e[-+]?[0-9]+)?)$', 'i')],
];
const RANGES = { b: [-128, 127], s: [-32768, 32767], i: [-2147483648, 2147483647] };
// Returns plain JS values: compounds as objects, lists and typed arrays as arrays (typed arrays get .arrayType),
// strings as strings, numbers as numbers. Throws with a line and column on bad input.
function parseSnbt(text) {
  let i = 0;
  let lastNumKind = null; // NBT type of the last number read: b s i l f d
  const fail = (msg) => {
    const before = text.slice(0, i);
    const line = before.split('\n').length;
    const col = i - before.lastIndexOf('\n');
    throw new Error(`SNBT line ${line}, column ${col}: ${msg}`);
  };
  const ws = () => { while (i < text.length && /\s/.test(text[i])) i++; };
  const quoted = () => {
    const q = text[i++];
    let out = '';
    while (i < text.length && text[i] !== q) {
      if (text[i] === '\\') {
        // 1.21.1's TagParser (Brigadier's StringReader) takes only \\ and the string's own quote
        i++;
        if (i >= text.length) break;
        if (text[i] !== '\\' && text[i] !== q) fail(`escape \\${text[i]} won't load in game: only \\\\ and \\${q} are allowed`);
      }
      out += text[i++];
    }
    if (text[i] !== q) fail('unterminated string');
    i++;
    return out;
  };
  const bare = () => {
    const m = /^[A-Za-z0-9._+\-]+/.exec(text.slice(i));
    if (!m) fail(`unexpected character ${JSON.stringify(text[i] || 'end of file')}`);
    i += m[0].length;
    return m[0];
  };
  const value = () => {
    ws();
    const c = text[i];
    if (c === '{') {
      i++; const obj = {}; ws();
      if (text[i] === '}') { i++; return obj; }
      for (;;) {
        ws();
        if (text[i] === '}') { i++; return obj; } // a trailing comma, which Minecraft accepts
        const key = (text[i] === '"' || text[i] === "'") ? quoted() : bare();
        ws(); if (text[i] !== ':') fail(`expected ':' after key ${key}`); i++;
        if (Object.prototype.hasOwnProperty.call(obj, key)) fail(`duplicate key ${key}`);
        obj[key] = value(); ws();
        if (text[i] === ',') { i++; continue; }
        if (text[i] === '}') { i++; return obj; }
        fail("expected ',' or '}'");
      }
    }
    if (c === '[') {
      i++;
      const arr = [];
      const typed = /^([BIL]);/.exec(text.slice(i)); // no space allowed after '[', as in Minecraft
      if (typed) { arr.arrayType = typed[1]; i += 2; }
      ws();
      if (text[i] === ']') { i++; return arr; }
      let kind = null;
      for (;;) {
        ws();
        if (text[i] === ']') { i++; return arr; } // a trailing comma
        const v = value();
        const k = Array.isArray(v) ? (v.arrayType ? `${v.arrayType} array` : 'list')
          : typeof v === 'number' ? `number (${lastNumKind})` : typeof v;
        if (arr.arrayType) {
          const want = arr.arrayType.toLowerCase();
          if (k !== `number (${want})`) fail(`a [${arr.arrayType}; ...] array holds ${k}, which Minecraft rejects (want ${want === 'i' ? 'plain ints, no suffix' : want + '-suffixed numbers'})`);
        } else if (kind && k !== kind) fail(`a list mixes ${kind} and ${k} values, which Minecraft rejects`);
        kind = k;
        arr.push(v); ws();
        if (text[i] === ',') { i++; continue; }
        if (text[i] === ']') { i++; return arr; }
        fail("expected ',' or ']'");
      }
    }
    if (c === '"' || c === "'") return quoted();
    const word = bare();
    // 1.21.1's TagParser tries these in order (read from the client jar, 2026-11-21); anything else, or a
    // number out of its type's range, is a string
    for (const [kind, re] of NUMBER_PATTERNS) {
      const m = re.exec(word);
      if (!m) continue;
      const v = Number(m[1]);
      const range = RANGES[kind];
      if (range && !(Number.isInteger(v) && v >= range[0] && v <= range[1])) break;
      if (kind === 'l') { try { const b = BigInt(m[1].replace(/^\+/, '')); if (b < -(2n ** 63n) || b >= 2n ** 63n) break; } catch { break; } }
      lastNumKind = kind;
      return v;
    }
    if (/^(true|false)$/i.test(word)) { lastNumKind = 'b'; return /^true$/i.test(word) ? 1 : 0; }
    return word;
  };
  const result = value();
  ws();
  if (i < text.length) fail('text after the end of the preset');
  return result;
}

// ---------- reference data ----------
function readLines(file) {
  if (!fs.existsSync(file)) return null;
  return new Set(fs.readFileSync(file, 'utf8').split(/\r?\n/).map((l) => l.trim()).filter((l) => l && !l.startsWith('#')));
}
function loadRefs() {
  // extra-ids.txt and each mod's or system's own extra-ids-<name>.txt
  const extra = new Set(fs.existsSync(DUMPS) ? fs.readdirSync(DUMPS).filter((f) => /^extra-ids(-[a-z0-9_-]+)?\.txt$/.test(f)).flatMap((f) => [...readLines(path.join(DUMPS, f))]) : []);
  const strip = (s) => new Set([...s].map((l) => l.split(/\s/)[0]));
  const ex = strip(extra);
  const entities = readLines(path.join(DUMPS, 'entity_type.txt'));
  const items = readLines(path.join(DUMPS, 'item.txt'));
  if (!entities || !items) throw new Error('reference/dumps/entity_type.txt or item.txt is missing');
  return { entities: new Set([...entities, ...ex]), items: new Set([...items, ...ex]), lang: {} };
}
function editDistance(a, b) {
  const d = Array.from({ length: a.length + 1 }, (_, i) => [i, ...Array(b.length).fill(0)]);
  for (let j = 1; j <= b.length; j++) d[0][j] = j;
  for (let i = 1; i <= a.length; i++) for (let j = 1; j <= b.length; j++) {
    d[i][j] = Math.min(d[i - 1][j] + 1, d[i][j - 1] + 1, d[i - 1][j - 1] + (a[i - 1] === b[j - 1] ? 0 : 1));
  }
  return d[a.length][b.length];
}
function langFor(refs, ns) {
  if (!refs.lang[ns]) {
    const f = path.join(ASSETS, ns, 'lang', 'en_us.json');
    refs.lang[ns] = fs.existsSync(f) ? JSON.parse(fs.readFileSync(f, 'utf8')) : {};
  }
  return refs.lang[ns];
}

// ---------- checks ----------
function walk(node, visit, trail = '') {
  visit(node, trail);
  if (Array.isArray(node)) node.forEach((v, k) => walk(v, visit, `${trail}[${k}]`));
  else if (node && typeof node === 'object') for (const [k, v] of Object.entries(node)) walk(v, visit, trail ? `${trail}.${k}` : k);
}

function checkPreset(name, text, refs, uuids) {
  const errors = [];
  const err = (m) => errors.push(m);
  const base = path.basename(name);
  if (!/^[a-z0-9_]+\.npc\.snbt$/.test(base)) err(`file name must be lower_case.npc.snbt (got ${base})`);
  let p;
  try { p = parseSnbt(text); } catch (e) { err(e.message); return errors; }
  const meta = p.PresetMetadata, data = p.data;
  if (!meta || typeof meta !== 'object') err('no PresetMetadata compound');
  if (!data || typeof data !== 'object') { err('no data compound'); return errors; }

  if (!refs.entities.has(data.id)) err(`data.id ${JSON.stringify(data.id)} is not an entity type in the dumps`);
  else if (!String(data.id).startsWith('easy_npc:')) err(`data.id ${data.id} is not an Easy NPC entity type`);
  if (meta && meta.entityTypeId !== data.id) err(`PresetMetadata.entityTypeId (${meta.entityTypeId}) differs from data.id (${data.id})`);
  if (meta && !meta.name) err('PresetMetadata has no name');
  if (meta && meta.access && !['PUBLIC', 'RESTRICTED', 'INTERNAL'].includes(meta.access)) err(`unknown PresetMetadata.access ${meta.access}`);

  const u = data.PresetUUID; // optional: 45 of Easy NPC's 67 bundled presets have none
  if (u === undefined) { /* import_new gives the NPC a fresh UUID anyway */ }
  else if (!Array.isArray(u) || u.arrayType !== 'I' || u.length !== 4) err('PresetUUID must be [I; a, b, c, d]');
  else {
    const key = u.join(',');
    if (uuids.has(key)) err(`PresetUUID is the same as in ${uuids.get(key)}`);
    else uuids.set(key, name);
  }

  // dialogs
  const dialogs = (data.DialogData && data.DialogData.DialogDataSet) || [];
  const labels = new Set();
  dialogs.forEach((d, k) => {
    if (!d.Label) err(`dialog ${k} (${d.Name || 'unnamed'}) has no Label`);
    else if (labels.has(d.Label)) err(`dialog label ${d.Label} is used twice`);
    else labels.add(d.Label);
  });
  if (dialogs.length && !labels.has('default')) err('no dialog is labelled "default"');
  walk(data, (n, trail) => {
    if (n && typeof n === 'object' && !Array.isArray(n) && n.Type === 'OPEN_NAMED_DIALOG' && !labels.has(n.Cmd)) {
      err(`${trail}: OPEN_NAMED_DIALOG opens "${n.Cmd}", which no dialog has as its Label`);
    }
  });

  // items and translation keys
  walk(data, (n, trail) => {
    // an item stack is a compound with an id and a count, or any id-bearing compound under an item-ish key
    // (1.21.1 defaults a missing count to 1); attributes also carry ids, and aren't items
    // Only the compound's own key counts, so enchantments, attribute modifiers and potion effects inside a
    // stack (which carry ids too) aren't taken for items.
    const isStack = n && typeof n === 'object' && !Array.isArray(n) && typeof n.id === 'string' && trail !== ''
      && !/attributes/i.test(trail)
      && ('count' in n || 'Count' in n || /(?:^|\.)(?:\w*Items?|buy\w*|sell|result)(?:\[\d+\])?$/i.test(trail));
    if (isStack && !refs.items.has(n.id)) {
      err(`${trail}.id: item ${n.id} is not in the dumps`);
    }
    if (typeof n !== 'string') return;
    const keys = [];
    if (/^text\.[a-z0-9_]+\.[a-z0-9_.]+$/.test(n)) keys.push(n);
    if (n.startsWith('{')) {
      try { walk(JSON.parse(n), (j) => { if (j && typeof j === 'object' && typeof j.translate === 'string') keys.push(j.translate); }); } catch { /* plain text that starts with { */ }
    }
    for (const k of keys) {
      const ns = k.startsWith('text.') ? k.split('.')[1] : null;
      if (!ns) continue;
      // only the pack's own namespaces are checked against a lang file: other mods' keys live in their jars
      // (under any namespace: Easy NPC's own example keys use easy_npc_example); a near miss of ours is a typo
      if (!(ns === 'faetouched' || fs.existsSync(path.join(ASSETS, ns)))) {
        if (editDistance(ns, 'faetouched') <= 2) err(`${trail}: translation key ${k} names ${ns}: a typo for faetouched?`);
        continue;
      }
      if (!(k in langFor(refs, ns))) err(`${trail}: translation key ${k} is not in minecraft/kubejs/assets/${ns}/lang/en_us.json`);
    }
  });
  return errors;
}

function importId(file) {
  const rel = path.relative(DATA, file).split(path.sep);
  return `${rel[0]}:${rel.slice(1).join('/')}`;
}

function findPresets() {
  const out = [];
  if (!fs.existsSync(DATA)) return out;
  for (const ns of fs.readdirSync(DATA)) {
    const dir = path.join(DATA, ns, 'easy_npc', 'preset');
    if (!fs.existsSync(dir)) continue;
    const stack = [dir];
    while (stack.length) {
      const d = stack.pop();
      for (const e of fs.readdirSync(d, { withFileTypes: true })) {
        const f = path.join(d, e.name);
        if (e.isDirectory()) stack.push(f);
        else if (e.name.endsWith('.snbt') || e.name.endsWith('.nbt')) out.push(f);
      }
    }
  }
  return out.sort();
}

// ---------- self-test: each broken preset must be caught ----------
function selftest(refs) {
  const good = `{PresetMetadata:{name:"T",entityTypeId:"easy_npc:humanoid",access:"RESTRICTED"},data:{id:"easy_npc:humanoid",
    PresetUUID:[I;1,2,3,4],HandItems:[{count:1,id:"minecraft:stick"},{}],
    DialogData:{DialogDataSet:[{Label:"default",Name:"Hi",Texts:[{Text:"Hello"}],Buttons:[{Label:"b",Name:"Go",Actions:[{Type:"OPEN_NAMED_DIALOG",Cmd:"next"}]}]},
    {Label:"next",Name:"Next",Priority:-1,Texts:[{Text:"Bye"}]}],Type:"CUSTOM"}}}`;
  const cases = [
    ['a good preset passes', good, null],
    ['an unparseable file', good.replace('Label:"next"', 'Label:"next'), /SNBT/],
    ['an unknown entity type', good.split('easy_npc:humanoid').join('easy_npc:no_such_type'), /not an entity type/],
    ['entityTypeId differs from data.id', good.replace('entityTypeId:"easy_npc:humanoid"', 'entityTypeId:"easy_npc:villager"'), /differs/],
    ['a dialog link to a missing label', good.replace('Cmd:"next"', 'Cmd:"nowhere"'), /OPEN_NAMED_DIALOG/],
    ['no default dialog', good.replace('Label:"default"', 'Label:"start"'), /default/],
    ['a dialog with no Label', good.replace('Label:"next",', ''), /no Label|OPEN_NAMED_DIALOG/],
    ['an unknown item', good.replace('minecraft:stick', 'minecraft:no_such_item'), /not in the dumps/],
    ['a missing translation key', good.replace('Text:"Hello"', 'Text:"text.faetouched.selftest.no_such_key"'), /translation key/],
    ['a missing key in a JSON name', good.replace('id:"easy_npc:humanoid",\n', `id:"easy_npc:humanoid",CustomName:'{"translate":"text.faetouched.selftest.no_such_name"}',\n`), /translation key/],
    ['a bad PresetUUID', good.replace('[I;1,2,3,4]', '[I;1,2,3]'), /PresetUUID/],
    ['no PresetUUID is fine', good.replace('PresetUUID:[I;1,2,3,4],', ''), null],
    ['an attribute id is not an item', good.replace('HandItems:', 'attributes:[{base:2.0d,id:"minecraft:generic.max_health"}],HandItems:'), null],
    ['another mod\'s key is not checked', good.replace('Text:"Hello"', 'Text:"text.easy_npc.hello"'), null],
    ['a mistyped key namespace', good.replace('Text:"Hello"', 'Text:"text.faetuoched.hello"'), /a typo for faetouched/],
    ['Easy NPC\'s example namespace is fine', good.replace('Text:"Hello"', 'Text:"text.easy_npc_example.hello"'), null],
    ['an escape that won\'t load', good.replace('Text:"Hello"', 'Text:"Hello\\nthere"'), /escape/],
    ['a list of mixed types', good.replace('[{count:1,id:"minecraft:stick"},{}]', '[{count:1,id:"minecraft:stick"},"x"]'), /mixes/],
    ['an unknown item with no count', good.replace('{count:1,id:"minecraft:stick"}', '{id:"minecraft:no_such_item"}'), /not in the dumps/],
    ['an enchanted stack (ids inside are not items)', good.replace('{count:1,id:"minecraft:stick"}', '{Count:1b,id:"minecraft:stick",tag:{Enchantments:[{id:"minecraft:sharpness",lvl:1s}]}}'), null],
    ['attribute modifiers and potion effects in components', good.replace('{count:1,id:"minecraft:stick"}', '{count:1,id:"minecraft:stick",components:{"minecraft:attribute_modifiers":{modifiers:[{id:"minecraft:base_attack_damage",amount:1.0d}]},"minecraft:potion_contents":{custom_effects:[{id:"minecraft:speed"}]}}}'), null],
    ['an unknown item in a chest inside a stack', good.replace('{count:1,id:"minecraft:stick"}', '{count:1,id:"minecraft:chest",tag:{BlockEntityTag:{Items:[{id:"minecraft:no_such_item"}]}}}'), /not in the dumps/],
    ['a list mixing number types', good.replace('PresetUUID:[I;1,2,3,4],', 'PresetUUID:[I;1,2,3,4],Y:[1b,2.0d],'), /mixes/],
    ['a list of one number type', good.replace('PresetUUID:[I;1,2,3,4],', 'PresetUUID:[I;1,2,3,4],Y:[1.0d,2.5d],'), null],
    ['true is a byte', good.replace('PresetUUID:[I;1,2,3,4],', 'PresetUUID:[I;1,2,3,4],Y:[TRUE,1b],'), null],
    ['true does not mix with ints', good.replace('PresetUUID:[I;1,2,3,4],', 'PresetUUID:[I;1,2,3,4],Y:[1,true],'), /mixes/],
    ['a bare 1e5 is a string', good.replace('PresetUUID:[I;1,2,3,4],', 'PresetUUID:[I;1,2,3,4],Y:[1e5,"x"],'), null],
    ['+1 is an int', good.replace('PresetUUID:[I;1,2,3,4],', 'PresetUUID:[I;1,2,3,4],Y:[+1,2],'), null],
    ['128b is out of range, so a string', good.replace('PresetUUID:[I;1,2,3,4],', 'PresetUUID:[I;1,2,3,4],Y:[128b,1b],'), /mixes/],
    ['a long array of ints', good.replace('[I;1,2,3,4]', '[L;1,2,3,4]'), /array holds/],
    ['a long array of longs', good.replace('PresetUUID:[I;1,2,3,4],', 'PresetUUID:[I;1,2,3,4],Y:[L;1L,2l],'), null],
    ['an int array beside a list', good.replace('PresetUUID:[I;1,2,3,4],', 'PresetUUID:[I;1,2,3,4],Y:[[I;1],[1]],'), /mixes/],
    ['trailing commas are fine', good.replace('Type:"CUSTOM"}', 'Type:"CUSTOM",}').replace('Text:"Bye"}]', 'Text:"Bye"},]'), null],
    ['a bad file name', good, /file name/, 'Bad Name.npc.snbt'],
  ];
  let bad = 0;
  for (const [label, text, expect, fname] of cases) {
    const errors = checkPreset(fname || 'selftest.npc.snbt', text, refs, new Map());
    const ok = expect ? errors.some((e) => expect.test(e)) : errors.length === 0;
    console.log(`${ok ? 'ok  ' : 'MISS'} ${label}${ok ? '' : `: got ${JSON.stringify(errors)}`}`);
    if (!ok) bad++;
  }
  console.log(bad ? `selftest FAILED: ${bad} of ${cases.length} cases` : `selftest OK: ${cases.length} cases`);
  return bad ? 1 : 0;
}

function main() {
  const args = process.argv.slice(2);
  let refs;
  try { refs = loadRefs(); } catch (e) { console.error(`npc-check: ${e.message}`); return 2; }
  const unknown = args.filter((a) => a.startsWith('--') && !['--selftest', '--ids'].includes(a));
  if (unknown.length) { console.error(`npc-check: unknown option ${unknown.join(', ')} (see the header of tools/npc-check.js)`); return 2; }
  if (args[0] === '--selftest') return selftest(refs);
  const files = args.filter((a) => !a.startsWith('--')).map((f) => path.resolve(f));
  const list = files.length ? files : findPresets();
  if (args.includes('--ids')) { for (const f of list) console.log(importId(f)); return 0; }
  if (!list.length) { console.log('npc-check: no presets found under minecraft/kubejs/data/*/easy_npc/preset/'); return 0; }
  const uuids = new Map();
  let failed = 0;
  for (const f of list) {
    if (!fs.existsSync(f)) { console.log(`FAIL ${f}: no such file`); failed++; continue; }
    const errors = checkPreset(path.relative(ROOT, f), fs.readFileSync(f, 'utf8'), refs, uuids);
    if (errors.length) { failed++; console.log(`FAIL ${path.relative(ROOT, f)}`); for (const e of errors) console.log(`  - ${e}`); }
    else console.log(`ok   ${path.relative(ROOT, f)}  (import ID ${importId(f)})`);
  }
  console.log(failed ? `npc-check: ${failed} of ${list.length} presets failed` : `npc-check: ${list.length} presets OK`);
  return failed ? 1 : 0;
}

process.exitCode = main();
