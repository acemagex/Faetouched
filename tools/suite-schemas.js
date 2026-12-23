#!/usr/bin/env node
// Validates Heddle's, Qualia's, Knack's and Stint's JSON Schemas (B-118, segment 10 part 1; Knack's since B-124, Stint's since B-142):
//   1. Runs upfront self-checks proving the auditor refuses unsupported keywords, "$id",
//      wrong keyword value types, and non-schema pointer targets (such as "#/properties" or
//      "#/$defs"), that the markdown scanner handles variable-length backtick/tilde fences,
//      nested non-json fences, blockquotes, json* info words and duplicate markers, and that
//      fixture checking rejects stray errors at other paths. Then audits every schema (and
//      every $ref target) against the exact Draft 2020-12 keyword set and value-type rules
//      this script implements. Any unsupported keyword, "$id", bad keyword value type, broken
//      $ref or invalid Unicode regex exits 2 immediately.
//   2. Validates every pack data/resource file under minecraft/kubejs/{data,assets}/faetouched/qualia/
//      .../faetouched/knack/ and .../faetouched/stint/ (and Heddle's own effect files) against the schema of
//      its kind. Stint's folders come with phase 2b segment 5: until then they may be absent, and their
//      kinds need no pack file (PACK_LATER). The kinds, their schemas and folders, the rule schemas and the docs
//      folders come from each mod's own suite/<mod>/schemas/kinds.json (B-144, loadModSchemas below), so a new mod
//      edits no table here.
//   3. Scans the mods' documentation pages (suite/{heddle,qualia,knack,stint}/docs/*.md, case-insensitive
//      extension, excluding historical api-sketch*.md design records) for fenced json blocks
//      (3+ backticks or tildes, including inside blockquotes, for any info word starting with
//      "json" such as json, jsonc, json5, or "json title=...", while tracking other languages'
//      fences so markers inside them are ignored). Every block must carry an HTML comment marker
//      on the line directly above it (two marker lines in a row above a fence is an error):
//        <!-- schema: <kind> -->
//            One whole file of that kind (quale, carry, effect, look, breeding, spawn, knack,
//            tool_type, stint_target, stint_sequence, heddle_effect, rule, heddle-rule or knack-rule), or several whole JSON values one after another; each must parse
//            and pass. "rule" uses Qualia's rules.schema.json (which extends Heddle's);
//            "heddle-rule" uses Heddle's rule.schema.json directly and "knack-rule" Knack's rules.schema.json
//            (which also extends Heddle's); both are counted under "rule".
//        <!-- schema: <kind>#<json-pointer> -->
//            A piece of a file validated against the named definition in that kind's schema
//            (for example: <!-- schema: effect#/$defs/attributeEntry -->). The resolved target
//            is audited and must be a schema object with at least one supported keyword.
//        <!-- schema: <kind>[#<json-pointer>] at <instance-pointer> -->
//            Extracts the sub-value at <instance-pointer> from each parsed object in the block
//            and validates it against the schema target (for example, a Heddle outcome embedded
//            inside a vanilla loot entry: <!-- schema: rule#/$defs/outcome at /functions/0/outcome -->).
//        <!-- schema: none: <why> -->
//            Not validated by these schemas (vanilla loot/model, recipe ingredient, VS Code
//            settings, template with placeholders, or keyed fragment without outer braces).
//            The <why> explanation is required.
//      Missing/duplicate markers, unknown kinds, broken or non-schema pointers, or unparseable
//      marked blocks exit 1.
//   4. Runs every negative fixture in tools/suite-schema-fixtures/manifest.json (refusing
//      duplicate fixture file listings) and fails unless each is refused with an error matching
//      both its stated "path" (validator path form, e.g. "$.colour") and "keyword" (e.g.
//      "additionalProperties"), AND every error emitted is at that stated path.
//      Nested error handling:
//        - "$ref", "allOf", and "if"/"then"/"else" propagate inner errors at their own paths
//          and keywords.
//        - "anyOf", "oneOf", and "not" report a single outermost error at the combinator's own
//          path with keyword "anyOf", "oneOf", or "not".
//        - "additionalProperties": false reports at "<objectPath>.<unknownKey>" with keyword
//          "additionalProperties".
//        - A boolean "false" subschema reports at the subschema's path with keyword "false".
//   5. Enforces per-kind and per-mod minimums (exit 1 if unmet):
//        - Per kind: >= 1 pack file ("rule" is exempt, since rules ride inside the other files, and so
//          are Stint's kinds until phase 2b segment 5 writes the pack's vein files; Knack's have pack files since B-127),
//          >= 1 validated page example, and >= 3 distinct negative fixture files.
//        - Per mod docs/ folder (suite/heddle/docs, suite/qualia/docs, suite/knack/docs): >= 1 validated example.
//
// Supported Draft 2020-12 keywords (41; "$id" is explicitly refused so relative $refs always
// resolve by file location):
//   Annotations: $schema, $comment, title, description, default, examples
//   Structure:   $defs, $ref
//   Values:      type, const, enum
//   Numbers:     minimum, maximum, exclusiveMinimum, exclusiveMaximum
//   Strings:     minLength, maxLength, pattern (Unicode "u" flag)
//   Arrays:      minItems, maxItems, uniqueItems, prefixItems, items, contains, minContains, maxContains
//   Objects:     required, minProperties, maxProperties, properties, patternProperties,
//                propertyNames, additionalProperties, dependentRequired
//   Combinators: allOf, anyOf, oneOf, not, if, then, else
//
// Usage:
//   node tools/suite-schemas.js [--verbose] [--help]
//
// Exit 0: every schema, pack file, doc example, negative fixture and minimum passed (or --help).
// Exit 1: a pack file or doc example failed, a doc marker was missing/duplicate/invalid, a
//         negative fixture passed or failed for the wrong path/keyword (or had stray errors at
//         other paths), an unlisted fixture exists, or a minimum was not met.
// Exit 2: bad CLI argument, bad/duplicate manifest entry, missing folder, or schema/validator
//         error ("$id", unsupported keyword, wrong keyword value type, broken $ref, non-schema
//         manifest pointer, bad regex, invalid JSON).
'use strict';

const fs = require('fs');
const path = require('path');

const ROOT = path.resolve(__dirname, '..');
const FIXTURES_DIR = path.join(ROOT, 'tools', 'suite-schema-fixtures');
const EXPECTED_META_SCHEMA = 'https://json-schema.org/draft/2020-12/schema';

// Each mod's schemas, from its own suite/<mod>/schemas/kinds.json (B-144), so a new mod joins this check by its own
// files and edits no table here. The mods are the folders of suite/ holding a gradle.properties (the spike apart),
// Heddle first. kinds.json:
//   kinds:      { "<kind>": { "schema": "<file in schemas/>", "pack": "<folder from the repository root>",
//                             "packLater": true (the folder may not exist yet: no pack file needed),
//                             "match": ".tree.json" (of the folder's files only those whose names end so),
//                             "world": [...] (B-169, rule 8: the keys the world acts on; read by tools/suite-world.js,
//                             not here) } }
//   rules:      the schema a rule block is checked against ("rule" in fixtures, with "schema": "<mod>")
//   ruleMarker: its name in a doc marker ("rule" for the default, Qualia's; "heddle-rule", "knack-rule")
// Every *.schema.json at the top of a mod's schemas/ is audited, named in kinds.json or not. Before B-144 these were
// four tables here (SCHEMA_PATHS, PACK_DIRS, PACK_LATER, DOC_DIRS); the loader gives the same sets.
function loadModSchemas(root = ROOT) {
  const fail = (why) => {
    console.error(`SCHEMA ERROR: ${why}`);
    process.exit(2);
  };
  const suite = path.join(root, 'suite');
  const mods = fs.readdirSync(suite, { withFileTypes: true })
    .filter((d) => d.isDirectory() && d.name !== 'spike' && fs.existsSync(path.join(suite, d.name, 'gradle.properties')))
    .map((d) => d.name)
    .sort();
  const ordered = [...mods.filter((m) => m === 'heddle'), ...mods.filter((m) => m !== 'heddle')];
  const out = { schemaFiles: [], kindSchemas: {}, packDirs: {}, packMatch: {}, packLater: new Set(), docDirs: [], ruleSchemas: {}, ruleMarkers: {}, defaultRuleMod: null };
  for (const mod of ordered) {
    const dir = path.join(suite, mod, 'schemas');
    if (fs.existsSync(path.join(suite, mod, 'docs'))) out.docDirs.push({ mod, dir: path.join(suite, mod, 'docs') });
    if (!fs.existsSync(dir)) continue;
    for (const f of fs.readdirSync(dir).filter((x) => x.endsWith('.schema.json')).sort()) out.schemaFiles.push(path.join(dir, f));
    const kf = path.join(dir, 'kinds.json');
    if (!fs.existsSync(kf)) continue;
    let k;
    try {
      k = JSON.parse(fs.readFileSync(kf, 'utf8'));
    } catch (e) {
      fail(`suite/${mod}/schemas/kinds.json is not JSON (${e.message})`);
    }
    for (const key of Object.keys(k)) if (!['$comment', 'kinds', 'rules', 'ruleMarker'].includes(key)) fail(`suite/${mod}/schemas/kinds.json: unknown key "${key}"`);
    for (const [kind, spec] of Object.entries(k.kinds || {})) {
      if (kind === 'rule' || out.kindSchemas[kind]) fail(`suite/${mod}/schemas/kinds.json: the kind "${kind}" is taken`);
      // world (B-169): the keys the world acts on, read and checked by tools/suite-world.js (rule 8), not here.
      for (const key of Object.keys(spec)) if (!['schema', 'pack', 'packLater', 'match', 'world'].includes(key)) fail(`suite/${mod}/schemas/kinds.json: kind ${kind} has an unknown key "${key}"`);
      if (!spec.schema || !fs.existsSync(path.join(dir, spec.schema))) fail(`suite/${mod}/schemas/kinds.json: kind ${kind}'s schema ${spec.schema} is not in suite/${mod}/schemas/`);
      if (typeof spec.pack !== 'string' || !spec.pack) fail(`suite/${mod}/schemas/kinds.json: kind ${kind} names no pack folder`);
      out.kindSchemas[kind] = path.join(dir, spec.schema);
      out.packDirs[kind] = path.join(root, ...spec.pack.split('/'));
      if (spec.packLater === true) out.packLater.add(kind);
      if (typeof spec.match === 'string') out.packMatch[kind] = spec.match;
    }
    if (k.rules) {
      if (!fs.existsSync(path.join(dir, k.rules))) fail(`suite/${mod}/schemas/kinds.json: rules schema ${k.rules} is not in suite/${mod}/schemas/`);
      const marker = k.ruleMarker || `${mod}-rule`;
      if (out.ruleMarkers[marker]) fail(`suite/${mod}/schemas/kinds.json: the rule marker "${marker}" is taken by ${out.ruleMarkers[marker]}`);
      out.ruleSchemas[mod] = path.join(dir, k.rules);
      out.ruleMarkers[marker] = mod;
      if (marker === 'rule') out.defaultRuleMod = mod;
    }
  }
  if (!out.defaultRuleMod) fail('no mod\'s kinds.json gives the default rule marker "rule"');
  return out;
}
const MOD_SCHEMAS = loadModSchemas();

// Every schema file audited, and each kind's schema (by kind name).
const SCHEMA_PATHS = Object.assign(Object.fromEntries(MOD_SCHEMAS.schemaFiles.map((f) => [`file:${rel(f)}`, f])), MOD_SCHEMAS.kindSchemas);

const PACK_DIRS = MOD_SCHEMAS.packDirs;

// Kinds whose pack folders come later (packLater in kinds.json: Stint's, the vein's files, with
// phase 2b segment 5): an absent folder counts as zero files, and the kind needs no pack file to pass its minimum.
const PACK_LATER = MOD_SCHEMAS.packLater;
const PACK_MATCH = MOD_SCHEMAS.packMatch;

const DOC_DIRS = MOD_SCHEMAS.docDirs;

const KINDS = [...Object.keys(MOD_SCHEMAS.kindSchemas), 'rule'];
// The doc markers for a mod's rule schema other than the default ("heddle-rule", "knack-rule").
const RULE_MARKERS = Object.keys(MOD_SCHEMAS.ruleMarkers).filter((m) => m !== 'rule');

const MIN_PACK_FILES = 1;
const MIN_DOC_EXAMPLES = 1;
const MIN_FIXTURES = 3;
const MIN_MOD_DOC_EXAMPLES = 1;

// Exact set of Draft 2020-12 keywords implemented by this validator (41).
// "$id" is intentionally excluded and explicitly refused by auditSchema().
// Any other keyword in any schema causes an immediate exit 2.
const IMPLEMENTED_KEYWORDS = new Set([
  // Annotations / metadata
  '$schema', '$comment', 'title', 'description', 'default', 'examples',
  // Structure & references
  '$defs', '$ref',
  // Type & value assertions
  'type', 'const', 'enum',
  // Number assertions
  'minimum', 'maximum', 'exclusiveMinimum', 'exclusiveMaximum',
  // String assertions
  'minLength', 'maxLength', 'pattern',
  // Array assertions
  'minItems', 'maxItems', 'uniqueItems', 'prefixItems', 'items', 'contains', 'minContains', 'maxContains',
  // Object assertions
  'required', 'minProperties', 'maxProperties', 'properties',
  'patternProperties', 'propertyNames', 'additionalProperties', 'dependentRequired',
  // Composition & conditionals
  'allOf', 'anyOf', 'oneOf', 'not', 'if', 'then', 'else',
]);

const VALID_TYPES = new Set(['null', 'boolean', 'object', 'array', 'number', 'integer', 'string']);
const MANIFEST_ENTRY_KEYS = new Set(['file', 'kind', 'schema', 'pointer', 'path', 'keyword', 'expect']);

class SchemaError extends Error {
  constructor(message) {
    super(message);
    this.name = 'SchemaError';
  }
}

function hasOwn(obj, key) {
  return Object.prototype.hasOwnProperty.call(obj, key);
}

function isPlainObject(v) {
  return v !== null && typeof v === 'object' && !Array.isArray(v);
}

function isFiniteNumber(v) {
  return typeof v === 'number' && Number.isFinite(v);
}

function isNonNegativeInteger(v) {
  return typeof v === 'number' && Number.isInteger(v) && v >= 0;
}

function rel(p) {
  return path.relative(ROOT, p).split(path.sep).join('/');
}

function stripBom(text) {
  const bom = String.fromCharCode(0xfeff);
  return text.startsWith(bom) ? text.slice(1) : text;
}

function readJson(filePath, isSchema) {
  let raw;
  try {
    raw = stripBom(fs.readFileSync(filePath, 'utf8'));
  } catch (err) {
    throw new SchemaError(`cannot read ${rel(filePath)}: ${err.message}`);
  }
  try {
    return JSON.parse(raw);
  } catch (err) {
    const label = isSchema ? 'schema' : 'JSON file';
    throw new SchemaError(`invalid JSON in ${label} ${rel(filePath)}: ${err.message}`);
  }
}

function deepEqual(a, b) {
  if (a === b) return true;
  if (a === null || b === null || typeof a !== typeof b) return false;
  if (Array.isArray(a) || Array.isArray(b)) {
    if (!Array.isArray(a) || !Array.isArray(b) || a.length !== b.length) return false;
    for (let i = 0; i < a.length; i++) {
      if (!deepEqual(a[i], b[i])) return false;
    }
    return true;
  }
  if (typeof a === 'object') {
    const ka = Object.keys(a);
    const kb = Object.keys(b);
    if (ka.length !== kb.length) return false;
    for (const k of ka) {
      if (!hasOwn(b, k) || !deepEqual(a[k], b[k])) return false;
    }
    return true;
  }
  return false;
}

function matchesType(value, expected) {
  switch (expected) {
    case 'null': return value === null;
    case 'boolean': return typeof value === 'boolean';
    case 'string': return typeof value === 'string';
    case 'number': return typeof value === 'number' && Number.isFinite(value);
    case 'integer': return typeof value === 'number' && Number.isFinite(value) && Number.isInteger(value);
    case 'array': return Array.isArray(value);
    case 'object': return isPlainObject(value);
    default: throw new SchemaError(`unknown JSON Schema type "${expected}"`);
  }
}

function describeType(value) {
  if (value === null) return 'null';
  if (Array.isArray(value)) return 'array';
  return typeof value;
}

function formatError(err) {
  return `${err.path} [${err.keyword}]: ${err.message}`;
}

// ---------- Schema cache, $ref resolution & upfront keyword audit ----------

const schemaCache = new Map();
const regexCache = new Map();

function loadSchema(absPath) {
  const resolved = path.resolve(absPath);
  if (schemaCache.has(resolved)) return schemaCache.get(resolved);
  const parsed = readJson(resolved, true);
  schemaCache.set(resolved, parsed);
  return parsed;
}

function compileRegex(pattern, where) {
  if (regexCache.has(pattern)) return regexCache.get(pattern);
  try {
    const re = new RegExp(pattern, 'u');
    regexCache.set(pattern, re);
    return re;
  } catch (err) {
    throw new SchemaError(`${where}: invalid Unicode regex "${pattern}": ${err.message}`);
  }
}

function resolvePointer(root, pointer, filePath) {
  if (!pointer || pointer === '') return root;
  if (!pointer.startsWith('/')) {
    throw new SchemaError(`${rel(filePath)}: unsupported JSON Pointer "#${pointer}" (must start with "/")`);
  }
  const segments = pointer.slice(1).split('/');
  let cur = root;
  for (const rawSeg of segments) {
    const seg = rawSeg.replace(/~1/g, '/').replace(/~0/g, '~');
    if (Array.isArray(cur)) {
      if (!/^(?:0|[1-9][0-9]*)$/.test(seg)) {
        throw new SchemaError(`${rel(filePath)}: broken JSON Pointer "#${pointer}" at "${seg}"`);
      }
      const idx = Number(seg);
      if (idx < 0 || idx >= cur.length) {
        throw new SchemaError(`${rel(filePath)}: broken JSON Pointer "#${pointer}" at "${seg}"`);
      }
      cur = cur[idx];
    } else if (isPlainObject(cur) && hasOwn(cur, seg)) {
      cur = cur[seg];
    } else {
      throw new SchemaError(`${rel(filePath)}: broken JSON Pointer "#${pointer}" at "${seg}"`);
    }
  }
  return cur;
}

function resolveInstancePointer(root, pointer) {
  if (!pointer) return { value: root };
  if (!pointer.startsWith('/')) {
    return { error: `instance pointer "${pointer}" must start with "/"` };
  }
  const segments = pointer.slice(1).split('/');
  let cur = root;
  for (const rawSeg of segments) {
    const seg = rawSeg.replace(/~1/g, '/').replace(/~0/g, '~');
    if (Array.isArray(cur)) {
      if (!/^(?:0|[1-9][0-9]*)$/.test(seg)) {
        return { error: `instance pointer "${pointer}" has non-index "${seg}" on array` };
      }
      const idx = Number(seg);
      if (idx < 0 || idx >= cur.length) {
        return { error: `instance pointer "${pointer}" index ${idx} out of bounds` };
      }
      cur = cur[idx];
    } else if (isPlainObject(cur) && hasOwn(cur, seg)) {
      cur = cur[seg];
    } else {
      return { error: `instance pointer "${pointer}" could not resolve "${seg}"` };
    }
  }
  return { value: cur };
}

function resolveRef(ref, baseFile) {
  if (typeof ref !== 'string') {
    throw new SchemaError(`${rel(baseFile)}: $ref must be a string`);
  }
  const hash = ref.indexOf('#');
  const filePart = hash >= 0 ? ref.slice(0, hash) : ref;
  const pointer = hash >= 0 ? ref.slice(hash + 1) : '';
  const targetFile = filePart ? path.resolve(path.dirname(baseFile), filePart) : path.resolve(baseFile);
  const targetRoot = loadSchema(targetFile);
  const targetSchema = resolvePointer(targetRoot, pointer, targetFile);
  return { file: targetFile, pointer, schema: targetSchema };
}

function auditSchema(schema, baseFile, schemaPath, auditedFiles) {
  const where = `${baseFile.startsWith('<') ? baseFile : rel(baseFile)}#${schemaPath}`;
  if (typeof schema === 'boolean') return;
  if (!isPlainObject(schema)) {
    throw new SchemaError(`${where}: schema must be an object or boolean, not ${describeType(schema)}`);
  }
  if (hasOwn(schema, '$id')) {
    throw new SchemaError(`${where}: "$id" is forbidden: these schemas resolve relative $ref paths by file location, and "$id" would change the base for tools that honour it`);
  }
  for (const key of Object.keys(schema)) {
    if (!IMPLEMENTED_KEYWORDS.has(key)) {
      throw new SchemaError(`${where}: unsupported JSON Schema keyword "${key}" (validator refuses to skip unknown keywords)`);
    }
  }
  if (hasOwn(schema, '$schema')) {
    if (typeof schema.$schema !== 'string' || schema.$schema !== EXPECTED_META_SCHEMA) {
      throw new SchemaError(`${where}: $schema must be "${EXPECTED_META_SCHEMA}", not ${JSON.stringify(schema.$schema)}`);
    }
  }
  for (const strKey of ['$comment', 'title', 'description']) {
    if (hasOwn(schema, strKey) && typeof schema[strKey] !== 'string') {
      throw new SchemaError(`${where}: "${strKey}" must be a string, not ${describeType(schema[strKey])}`);
    }
  }
  if (hasOwn(schema, 'examples') && !Array.isArray(schema.examples)) {
    throw new SchemaError(`${where}: "examples" must be an array, not ${describeType(schema.examples)}`);
  }
  if (hasOwn(schema, 'type')) {
    if (typeof schema.type === 'string') {
      if (!VALID_TYPES.has(schema.type)) {
        throw new SchemaError(`${where}: invalid "type" "${schema.type}"`);
      }
    } else if (Array.isArray(schema.type)) {
      if (schema.type.length === 0) throw new SchemaError(`${where}: "type" array must not be empty`);
      const seen = new Set();
      for (const t of schema.type) {
        if (typeof t !== 'string' || !VALID_TYPES.has(t)) {
          throw new SchemaError(`${where}: invalid "type" ${JSON.stringify(t)}`);
        }
        if (seen.has(t)) {
          throw new SchemaError(`${where}: duplicate "type" "${t}"`);
        }
        seen.add(t);
      }
    } else {
      throw new SchemaError(`${where}: "type" must be a string or array of strings, not ${describeType(schema.type)}`);
    }
  }
  if (hasOwn(schema, 'enum') && !Array.isArray(schema.enum)) {
    throw new SchemaError(`${where}: "enum" must be an array, not ${describeType(schema.enum)}`);
  }
  for (const numKey of ['minimum', 'maximum', 'exclusiveMinimum', 'exclusiveMaximum']) {
    if (hasOwn(schema, numKey) && !isFiniteNumber(schema[numKey])) {
      throw new SchemaError(`${where}: "${numKey}" must be a finite number, not ${describeType(schema[numKey])}`);
    }
  }
  for (const intKey of ['minLength', 'maxLength', 'minItems', 'maxItems', 'minProperties', 'maxProperties', 'minContains', 'maxContains']) {
    if (hasOwn(schema, intKey) && !isNonNegativeInteger(schema[intKey])) {
      throw new SchemaError(`${where}: "${intKey}" must be a non-negative integer, not ${JSON.stringify(schema[intKey])}`);
    }
  }
  if (hasOwn(schema, 'uniqueItems') && typeof schema.uniqueItems !== 'boolean') {
    throw new SchemaError(`${where}: "uniqueItems" must be a boolean, not ${describeType(schema.uniqueItems)}`);
  }
  if (hasOwn(schema, 'pattern')) {
    if (typeof schema.pattern !== 'string') {
      throw new SchemaError(`${where}: "pattern" must be a string, not ${describeType(schema.pattern)}`);
    }
    compileRegex(schema.pattern, where);
  }
  if (hasOwn(schema, 'required')) {
    if (!Array.isArray(schema.required) || schema.required.some((k) => typeof k !== 'string')) {
      throw new SchemaError(`${where}: "required" must be an array of strings`);
    }
    if (new Set(schema.required).size !== schema.required.length) {
      throw new SchemaError(`${where}: "required" must not contain duplicate keys`);
    }
  }
  if (hasOwn(schema, 'dependentRequired')) {
    if (!isPlainObject(schema.dependentRequired)) {
      throw new SchemaError(`${where}: "dependentRequired" must be an object, not ${describeType(schema.dependentRequired)}`);
    }
    for (const [k, list] of Object.entries(schema.dependentRequired)) {
      if (!Array.isArray(list) || list.some((r) => typeof r !== 'string')) {
        throw new SchemaError(`${where}/dependentRequired/${k}: must be an array of strings`);
      }
      if (new Set(list).size !== list.length) {
        throw new SchemaError(`${where}/dependentRequired/${k}: must not contain duplicate keys`);
      }
    }
  }
  if (hasOwn(schema, '$ref')) {
    const target = resolveRef(schema.$ref, baseFile);
    if (!auditedFiles.has(target.file)) {
      auditedFiles.add(target.file);
      auditSchema(loadSchema(target.file), target.file, '', auditedFiles);
    }
  }
  if (hasOwn(schema, '$defs')) {
    if (!isPlainObject(schema.$defs)) throw new SchemaError(`${where}: "$defs" must be an object`);
    for (const [k, sub] of Object.entries(schema.$defs)) {
      auditSchema(sub, baseFile, `${schemaPath}/$defs/${k}`, auditedFiles);
    }
  }
  if (hasOwn(schema, 'properties')) {
    if (!isPlainObject(schema.properties)) throw new SchemaError(`${where}: "properties" must be an object`);
    for (const [k, sub] of Object.entries(schema.properties)) {
      auditSchema(sub, baseFile, `${schemaPath}/properties/${k}`, auditedFiles);
    }
  }
  if (hasOwn(schema, 'patternProperties')) {
    if (!isPlainObject(schema.patternProperties)) throw new SchemaError(`${where}: "patternProperties" must be an object`);
    for (const [pat, sub] of Object.entries(schema.patternProperties)) {
      compileRegex(pat, `${where}/patternProperties`);
      auditSchema(sub, baseFile, `${schemaPath}/patternProperties/${pat}`, auditedFiles);
    }
  }
  for (const single of ['propertyNames', 'additionalProperties', 'items', 'contains', 'not', 'if', 'then', 'else']) {
    if (hasOwn(schema, single)) {
      auditSchema(schema[single], baseFile, `${schemaPath}/${single}`, auditedFiles);
    }
  }
  for (const listKey of ['prefixItems', 'allOf', 'anyOf', 'oneOf']) {
    if (hasOwn(schema, listKey)) {
      if (!Array.isArray(schema[listKey]) || schema[listKey].length === 0) {
        throw new SchemaError(`${where}: "${listKey}" must be a non-empty array`);
      }
      for (let i = 0; i < schema[listKey].length; i++) {
        auditSchema(schema[listKey][i], baseFile, `${schemaPath}/${listKey}/${i}`, auditedFiles);
      }
    }
  }
}

function assertSchemaTarget(targetSchema, schemaFile, pointer, auditedFiles) {
  const where = `${schemaFile.startsWith('<') ? schemaFile : rel(schemaFile)}#${pointer}`;
  if (!isPlainObject(targetSchema)) {
    throw new SchemaError(`${where}: pointer did not resolve to a schema object (got ${describeType(targetSchema)})`);
  }
  const keys = Object.keys(targetSchema);
  if (keys.length === 0 || !keys.some((k) => IMPLEMENTED_KEYWORDS.has(k))) {
    throw new SchemaError(`${where}: resolved target is not a schema object with any supported keyword`);
  }
  auditSchema(targetSchema, schemaFile, pointer, new Set(auditedFiles));
}

// ---------- Draft 2020-12 Validator ----------

function validate(value, schema, baseFile, instancePath = '$', activeRefs = null) {
  if (schema === true) return [];
  if (schema === false) return [{ path: instancePath, keyword: 'false', message: 'value is not allowed' }];

  const errors = [];

  if (hasOwn(schema, '$ref')) {
    const target = resolveRef(schema.$ref, baseFile);
    const refKey = `${target.file}#${target.pointer}`;
    if (activeRefs && activeRefs.has(refKey)) {
      throw new SchemaError(`circular $ref loop at ${instancePath}: ${refKey}`);
    }
    const nextRefs = new Set(activeRefs || []);
    nextRefs.add(refKey);
    const refErrors = validate(value, target.schema, target.file, instancePath, nextRefs);
    for (const e of refErrors) errors.push(e);
  }

  if (hasOwn(schema, 'type')) {
    const allowed = Array.isArray(schema.type) ? schema.type : [schema.type];
    if (!allowed.some((t) => matchesType(value, t))) {
      errors.push({
        path: instancePath,
        keyword: 'type',
        message: `expected ${allowed.join(' or ')}, got ${describeType(value)}`,
      });
    }
  }

  if (hasOwn(schema, 'const')) {
    if (!deepEqual(value, schema.const)) {
      errors.push({
        path: instancePath,
        keyword: 'const',
        message: `must equal ${JSON.stringify(schema.const)}, got ${JSON.stringify(value)}`,
      });
    }
  }

  if (hasOwn(schema, 'enum')) {
    if (!schema.enum.some((opt) => deepEqual(value, opt))) {
      errors.push({
        path: instancePath,
        keyword: 'enum',
        message: `must be one of ${schema.enum.map((x) => JSON.stringify(x)).join(', ')}, got ${JSON.stringify(value)}`,
      });
    }
  }

  if (typeof value === 'number' && Number.isFinite(value)) {
    if (hasOwn(schema, 'minimum') && value < schema.minimum) {
      errors.push({
        path: instancePath,
        keyword: 'minimum',
        message: `${value} is below minimum ${schema.minimum}`,
      });
    }
    if (hasOwn(schema, 'maximum') && value > schema.maximum) {
      errors.push({
        path: instancePath,
        keyword: 'maximum',
        message: `${value} is above maximum ${schema.maximum}`,
      });
    }
    if (hasOwn(schema, 'exclusiveMinimum') && value <= schema.exclusiveMinimum) {
      errors.push({
        path: instancePath,
        keyword: 'exclusiveMinimum',
        message: `${value} must be greater than ${schema.exclusiveMinimum}`,
      });
    }
    if (hasOwn(schema, 'exclusiveMaximum') && value >= schema.exclusiveMaximum) {
      errors.push({
        path: instancePath,
        keyword: 'exclusiveMaximum',
        message: `${value} must be less than ${schema.exclusiveMaximum}`,
      });
    }
  }

  if (typeof value === 'string') {
    const len = [...value].length;
    if (hasOwn(schema, 'minLength') && len < schema.minLength) {
      errors.push({
        path: instancePath,
        keyword: 'minLength',
        message: `string length ${len} is below minLength ${schema.minLength}`,
      });
    }
    if (hasOwn(schema, 'maxLength') && len > schema.maxLength) {
      errors.push({
        path: instancePath,
        keyword: 'maxLength',
        message: `string length ${len} is above maxLength ${schema.maxLength}`,
      });
    }
    if (hasOwn(schema, 'pattern')) {
      const re = compileRegex(schema.pattern, rel(baseFile));
      if (!re.test(value)) {
        errors.push({
          path: instancePath,
          keyword: 'pattern',
          message: `${JSON.stringify(value)} does not match pattern ${schema.pattern}`,
        });
      }
    }
  }

  if (Array.isArray(value)) {
    if (hasOwn(schema, 'minItems') && value.length < schema.minItems) {
      errors.push({
        path: instancePath,
        keyword: 'minItems',
        message: `array has ${value.length} item(s), needs at least ${schema.minItems}`,
      });
    }
    if (hasOwn(schema, 'maxItems') && value.length > schema.maxItems) {
      errors.push({
        path: instancePath,
        keyword: 'maxItems',
        message: `array has ${value.length} item(s), allows at most ${schema.maxItems}`,
      });
    }
    if (schema.uniqueItems === true) {
      for (let i = 0; i < value.length; i++) {
        for (let j = i + 1; j < value.length; j++) {
          if (deepEqual(value[i], value[j])) {
            errors.push({
              path: instancePath,
              keyword: 'uniqueItems',
              message: `duplicate array item at [${i}] and [${j}]: ${JSON.stringify(value[i])}`,
            });
            break;
          }
        }
      }
    }
    let itemStart = 0;
    if (hasOwn(schema, 'prefixItems')) {
      const limit = Math.min(value.length, schema.prefixItems.length);
      for (let i = 0; i < limit; i++) {
        const subErrors = validate(value[i], schema.prefixItems[i], baseFile, `${instancePath}[${i}]`, null);
        for (const e of subErrors) errors.push(e);
      }
      itemStart = schema.prefixItems.length;
    }
    if (hasOwn(schema, 'items')) {
      for (let i = itemStart; i < value.length; i++) {
        const subErrors = validate(value[i], schema.items, baseFile, `${instancePath}[${i}]`, null);
        for (const e of subErrors) errors.push(e);
      }
    }
    if (hasOwn(schema, 'contains')) {
      // Draft 2020-12: minContains (default 1) and maxContains bound how many items match "contains"; without
      // "contains" both are ignored. minContains 0 makes "contains" itself always pass.
      let matches = 0;
      for (let i = 0; i < value.length; i++) {
        if (validate(value[i], schema.contains, baseFile, `${instancePath}[${i}]`, null).length === 0) matches++;
      }
      const min = hasOwn(schema, 'minContains') ? schema.minContains : 1;
      if (matches < min) {
        errors.push(min === 1 && !hasOwn(schema, 'minContains')
          ? { path: instancePath, keyword: 'contains', message: 'array must contain an item matching "contains"' }
          : { path: instancePath, keyword: 'minContains', message: `array has ${matches} item(s) matching "contains", needs at least ${min}` });
      }
      if (hasOwn(schema, 'maxContains') && matches > schema.maxContains) {
        errors.push({ path: instancePath, keyword: 'maxContains', message: `array has ${matches} item(s) matching "contains", at most ${schema.maxContains} allowed` });
      }
    }
  }

  if (isPlainObject(value)) {
    const keys = Object.keys(value);
    if (hasOwn(schema, 'required')) {
      for (const req of schema.required) {
        if (!hasOwn(value, req)) {
          errors.push({
            path: instancePath,
            keyword: 'required',
            message: `missing required key "${req}"`,
          });
        }
      }
    }
    if (hasOwn(schema, 'minProperties') && keys.length < schema.minProperties) {
      errors.push({
        path: instancePath,
        keyword: 'minProperties',
        message: `object has ${keys.length} key(s), needs at least ${schema.minProperties}`,
      });
    }
    if (hasOwn(schema, 'maxProperties') && keys.length > schema.maxProperties) {
      errors.push({
        path: instancePath,
        keyword: 'maxProperties',
        message: `object has ${keys.length} key(s), allows at most ${schema.maxProperties}`,
      });
    }
    if (hasOwn(schema, 'dependentRequired')) {
      for (const [trigger, deps] of Object.entries(schema.dependentRequired)) {
        if (hasOwn(value, trigger)) {
          for (const req of deps) {
            if (!hasOwn(value, req)) {
              errors.push({
                path: instancePath,
                keyword: 'dependentRequired',
                message: `"${trigger}" requires "${req}"`,
              });
            }
          }
        }
      }
    }
    if (hasOwn(schema, 'propertyNames')) {
      for (const k of keys) {
        const subErrors = validate(k, schema.propertyNames, baseFile, `${instancePath}.<key:${k}>`, null);
        for (const e of subErrors) errors.push(e);
      }
    }
    const matchedKeys = new Set();
    if (hasOwn(schema, 'properties')) {
      for (const [k, sub] of Object.entries(schema.properties)) {
        if (hasOwn(value, k)) {
          matchedKeys.add(k);
          const subErrors = validate(value[k], sub, baseFile, `${instancePath}.${k}`, null);
          for (const e of subErrors) errors.push(e);
        }
      }
    }
    if (hasOwn(schema, 'patternProperties')) {
      for (const [pat, sub] of Object.entries(schema.patternProperties)) {
        const re = compileRegex(pat, rel(baseFile));
        for (const k of keys) {
          if (re.test(k)) {
            matchedKeys.add(k);
            const subErrors = validate(value[k], sub, baseFile, `${instancePath}.${k}`, null);
            for (const e of subErrors) errors.push(e);
          }
        }
      }
    }
    if (hasOwn(schema, 'additionalProperties')) {
      for (const k of keys) {
        if (matchedKeys.has(k)) continue;
        if (schema.additionalProperties === false) {
          errors.push({
            path: `${instancePath}.${k}`,
            keyword: 'additionalProperties',
            message: `unknown key "${k}"`,
          });
        } else if (schema.additionalProperties !== true) {
          const subErrors = validate(value[k], schema.additionalProperties, baseFile, `${instancePath}.${k}`, null);
          for (const e of subErrors) errors.push(e);
        }
      }
    }
  }

  if (hasOwn(schema, 'allOf')) {
    for (const sub of schema.allOf) {
      const subErrors = validate(value, sub, baseFile, instancePath, activeRefs);
      for (const e of subErrors) errors.push(e);
    }
  }

  if (hasOwn(schema, 'anyOf')) {
    let anyPassed = false;
    const branchFirstErrors = [];
    for (const sub of schema.anyOf) {
      const subErrors = validate(value, sub, baseFile, instancePath, activeRefs);
      if (subErrors.length === 0) {
        anyPassed = true;
        break;
      }
      branchFirstErrors.push(formatError(subErrors[0]));
    }
    if (!anyPassed) {
      errors.push({
        path: instancePath,
        keyword: 'anyOf',
        message: `did not match any allowed form (${branchFirstErrors.slice(0, 3).join('; ')})`,
      });
    }
  }

  if (hasOwn(schema, 'oneOf')) {
    let passedCount = 0;
    const branchFirstErrors = [];
    for (const sub of schema.oneOf) {
      const subErrors = validate(value, sub, baseFile, instancePath, activeRefs);
      if (subErrors.length === 0) {
        passedCount++;
      } else {
        branchFirstErrors.push(formatError(subErrors[0]));
      }
    }
    if (passedCount === 0) {
      errors.push({
        path: instancePath,
        keyword: 'oneOf',
        message: `did not match any form in oneOf (${branchFirstErrors.slice(0, 3).join('; ')})`,
      });
    } else if (passedCount > 1) {
      errors.push({
        path: instancePath,
        keyword: 'oneOf',
        message: `matched ${passedCount} mutually exclusive forms in oneOf`,
      });
    }
  }

  if (hasOwn(schema, 'not')) {
    const subErrors = validate(value, schema.not, baseFile, instancePath, activeRefs);
    if (subErrors.length === 0) {
      errors.push({
        path: instancePath,
        keyword: 'not',
        message: 'matched a forbidden form ("not")',
      });
    }
  }

  if (hasOwn(schema, 'if')) {
    const condPassed = validate(value, schema.if, baseFile, instancePath, activeRefs).length === 0;
    if (condPassed && hasOwn(schema, 'then')) {
      const subErrors = validate(value, schema.then, baseFile, instancePath, activeRefs);
      for (const e of subErrors) errors.push(e);
    } else if (!condPassed && hasOwn(schema, 'else')) {
      const subErrors = validate(value, schema.else, baseFile, instancePath, activeRefs);
      for (const e of subErrors) errors.push(e);
    }
  }

  return errors;
}

// ---------- File walking & markdown JSON block extraction ----------

function walkJsonFiles(dir) {
  if (!fs.existsSync(dir)) {
    throw new SchemaError(`folder missing: ${rel(dir)}`);
  }
  const out = [];
  function visit(cur) {
    const entries = fs.readdirSync(cur, { withFileTypes: true }).sort((a, b) => a.name.localeCompare(b.name));
    for (const entry of entries) {
      const full = path.join(cur, entry.name);
      if (entry.isDirectory()) visit(full);
      else if (entry.isFile() && entry.name.endsWith('.json')) out.push(full);
    }
  }
  visit(dir);
  return out;
}

function stripBlockquote(line) {
  let rest = line;
  let depth = 0;
  while (true) {
    const m = /^[ \t]*>[ \t]?(.*)$/.exec(rest);
    if (!m) break;
    depth++;
    rest = m[1];
  }
  return { depth, text: rest };
}

function stripBlockquoteUpTo(line, maxDepth) {
  let rest = line;
  for (let d = 0; d < maxDepth; d++) {
    const m = /^[ \t]*>[ \t]?(.*)$/.exec(rest);
    if (!m) break;
    rest = m[1];
  }
  return rest;
}

function isSchemaMarkerLine(text) {
  return /^<!--\s*schema(?::|\s|$)/i.test((text || '').trim());
}

function extractFencedJsonBlocks(mdText, filePath) {
  const lines = stripBom(mdText).split(/\r?\n/);
  const blocks = [];
  const wasCodeLine = new Array(lines.length).fill(false);
  let inBlock = false;
  let fenceChar = '';
  let fenceLen = 0;
  let blockQuoteDepth = 0;
  let isJson = false;
  let startLine = 0;
  let markerLine = '';
  let duplicateMarker = false;
  let buf = [];

  for (let i = 0; i < lines.length; i++) {
    const rawLine = lines[i];
    if (!inBlock) {
      const bq = stripBlockquote(rawLine);
      const trimmed = bq.text.trimStart();
      const openMatch = /^(`{3,}|~{3,})[ \t]*(.*)$/.exec(trimmed);
      if (openMatch) {
        const ch = openMatch[1][0];
        const info = openMatch[2].trim();
        if (!(ch === '`' && info.includes('`'))) {
          inBlock = true;
          fenceChar = ch;
          fenceLen = openMatch[1].length;
          blockQuoteDepth = bq.depth;
          const firstWord = info ? info.split(/\s+/)[0] : '';
          isJson = /^json/i.test(firstWord);
          startLine = i + 1;
          wasCodeLine[i] = true;
          if (isJson) {
            const prev1 = i >= 1 && !wasCodeLine[i - 1] ? stripBlockquote(lines[i - 1]).text.trim() : '';
            const prev2 = i >= 2 && !wasCodeLine[i - 2] ? stripBlockquote(lines[i - 2]).text.trim() : '';
            markerLine = prev1;
            duplicateMarker = isSchemaMarkerLine(prev1) && isSchemaMarkerLine(prev2);
            buf = [];
          }
          continue;
        }
      }
    } else {
      wasCodeLine[i] = true;
      const unquoted = blockQuoteDepth > 0 ? stripBlockquoteUpTo(rawLine, blockQuoteDepth) : rawLine;
      const trimmed = unquoted.trim();
      const closeMatch = /^(`{3,}|~{3,})$/.exec(trimmed);
      if (closeMatch && closeMatch[1][0] === fenceChar && closeMatch[1].length >= fenceLen) {
        if (isJson) {
          blocks.push({
            file: filePath,
            line: startLine,
            markerLine,
            duplicateMarker,
            text: buf.join('\n'),
            unclosed: false,
          });
        }
        inBlock = false;
        fenceChar = '';
        fenceLen = 0;
        blockQuoteDepth = 0;
        isJson = false;
        duplicateMarker = false;
        continue;
      }
      if (isJson) {
        buf.push(unquoted);
      }
    }
  }
  if (inBlock && isJson) {
    blocks.push({
      file: filePath,
      line: startLine,
      markerLine,
      duplicateMarker,
      text: buf.join('\n'),
      unclosed: true,
    });
  }
  return blocks;
}

function parseDocMarker(markerLine) {
  const m = /^<!--\s*schema:\s*(.+?)\s*-->$/.exec(markerLine || '');
  if (!m) {
    return { error: 'missing <!-- schema: ... --> marker directly above fenced json block' };
  }
  const body = m[1].trim();
  if (body === 'none' || body.startsWith('none:')) {
    const reason = body.startsWith('none:') ? body.slice(5).trim() : '';
    if (!reason) {
      return { error: '"none" marker requires a reason (<!-- schema: none: <why> -->)' };
    }
    return { kind: 'none', reason };
  }

  let targetPart = body;
  let instancePointer = '';
  const atMatch = /^(.+?)\s+at\s+(\/\S*)$/.exec(body);
  if (atMatch) {
    targetPart = atMatch[1].trim();
    instancePointer = atMatch[2];
  } else if (/\s/.test(body)) {
    return { error: `malformed schema marker "${body}" (expected "<kind>[#<pointer>]" or "<kind>[#<pointer>] at /<path>")` };
  }

  const hash = targetPart.indexOf('#');
  const rawKind = hash >= 0 ? targetPart.slice(0, hash) : targetPart;
  const schemaPointer = hash >= 0 ? targetPart.slice(hash + 1) : '';
  if (hash >= 0 && !schemaPointer.startsWith('/')) {
    return { error: `schema pointer "#${schemaPointer}" must start with "/"` };
  }

  let kind = rawKind;
  let schemaOverride = null;
  if (RULE_MARKERS.includes(rawKind)) {
    kind = 'rule';
    schemaOverride = MOD_SCHEMAS.ruleMarkers[rawKind];
  } else if (!KINDS.includes(rawKind)) {
    return { error: `unknown schema kind "${rawKind}" (expected one of: ${[...KINDS, ...RULE_MARKERS].join(', ')}, or none: <why>)` };
  }

  return { kind, schemaOverride, schemaPointer, instancePointer };
}

// Parses a fenced json block that holds either one JSON value or several top-level
// JSON objects/arrays back-to-back (as some doc pages write multiple examples in one block).
// Returns null if the block does not parse as valid JSON value(s).
function parseJsonExamples(blockText) {
  const trimmed = blockText.trim();
  if (!trimmed) return null;
  try {
    return [JSON.parse(trimmed)];
  } catch (_) {
    // Fall through to multi-value split
  }
  const values = [];
  let i = 0;
  const n = trimmed.length;
  while (i < n) {
    while (i < n && /\s/.test(trimmed[i])) i++;
    if (i >= n) break;
    const open = trimmed[i];
    if (open !== '{' && open !== '[') return null;
    const start = i;
    let depth = 0;
    let inString = false;
    let escaped = false;
    for (; i < n; i++) {
      const ch = trimmed[i];
      if (inString) {
        if (escaped) {
          escaped = false;
        } else if (ch === '\\') {
          escaped = true;
        } else if (ch === '"') {
          inString = false;
        }
      } else if (ch === '"') {
        inString = true;
      } else if (ch === '{' || ch === '[') {
        depth++;
      } else if (ch === '}' || ch === ']') {
        depth--;
        if (depth === 0) {
          i++;
          break;
        }
      }
    }
    if (depth !== 0 || inString) return null;
    try {
      values.push(JSON.parse(trimmed.slice(start, i)));
    } catch (_) {
      return null;
    }
  }
  return values.length > 0 ? values : null;
}

function schemaForKind(kind, override) {
  if (kind === 'rule') return MOD_SCHEMAS.ruleSchemas[override || MOD_SCHEMAS.defaultRuleMod];
  return SCHEMA_PATHS[kind];
}

function parseArgs(argv) {
  let verbose = false;
  for (const arg of argv) {
    if (arg === '--verbose') {
      verbose = true;
    } else if (arg === '--help' || arg === '-h') {
      console.log('Usage: node tools/suite-schemas.js [--verbose] [--help]');
      process.exit(0);
    } else {
      throw new SchemaError(`unknown argument "${arg}" (usage: node tools/suite-schemas.js [--verbose] [--help])`);
    }
  }
  return { verbose };
}

function evaluateFixtureErrors(errs, expectedPath, expectedKeyword) {
  if (errs.length === 0) return { ok: false, reason: 'accepted' };
  const hasExpected = errs.some((e) => e.path === expectedPath && e.keyword === expectedKeyword);
  if (!hasExpected) return { ok: false, reason: 'wrong-error', errs };
  const stray = errs.filter((e) => e.path !== expectedPath);
  if (stray.length > 0) return { ok: false, reason: 'stray-errors', stray };
  return { ok: true };
}

function runAuditSelfChecks() {
  const cases = [
    {
      label: 'unsupported keyword',
      schema: { type: 'object', unsupportedKeywordForSelfCheck: true },
      expectText: 'unsupportedKeywordForSelfCheck',
    },
    {
      label: 'forbidden $id',
      schema: { $id: 'https://example.invalid/self-check.json', type: 'object' },
      expectText: '$id',
    },
    {
      label: 'non-numeric exclusiveMinimum',
      schema: { type: 'number', exclusiveMinimum: true },
      expectText: 'exclusiveMinimum',
    },
    {
      label: 'non-boolean uniqueItems',
      schema: { type: 'array', uniqueItems: 'true' },
      expectText: 'uniqueItems',
    },
  ];
  for (const c of cases) {
    let caught = false;
    try {
      auditSchema(c.schema, '<self-check>', '', new Set());
    } catch (err) {
      if (err instanceof SchemaError && err.message.includes(c.expectText)) {
        caught = true;
      }
    }
    if (!caught) {
      throw new SchemaError(`validator self-check failed: ${c.label} was not refused`);
    }
  }

  // Non-schema pointer targets (such as "#/properties", "#/$defs", empty {}, or non-object) must be refused.
  const badTargets = [
    { label: 'properties map', target: { format: { type: 'integer' }, shape: { type: 'string' } }, ptr: '/properties' },
    { label: '$defs map', target: { combine: { type: 'string' } }, ptr: '/$defs' },
    { label: 'empty object', target: {}, ptr: '/empty' },
    { label: 'non-object target', target: ['a'], ptr: '/list' },
  ];
  for (const bt of badTargets) {
    let caught = false;
    try {
      assertSchemaTarget(bt.target, '<self-check>', bt.ptr, new Set());
    } catch (err) {
      if (err instanceof SchemaError) caught = true;
    }
    if (!caught) {
      throw new SchemaError(`validator self-check failed: non-schema pointer target (${bt.label}) was not refused`);
    }
  }

  // Fence scanner self-checks: tildes, 4+ backticks, json* info words, blockquotes, nested fences, duplicate markers.
  const sampleMd = [
    '````markdown',
    '<!-- schema: rule -->',
    '```json',
    '{"ignored": true}',
    '```',
    '````',
    '',
    '<!-- schema: none: tilde json5 -->',
    '~~~json5',
    '{"a": 1}',
    '~~~',
    '',
    '> <!-- schema: none: blockquote fence -->',
    '> ````json title=example',
    '> {"b": 2}',
    '> ````',
    '',
    '<!-- schema: none: first -->',
    '<!-- schema: none: second -->',
    '```jsonc',
    '{"c": 3}',
    '```',
  ].join('\n');
  const extracted = extractFencedJsonBlocks(sampleMd, '<self-check.md>');
  if (extracted.length !== 3) {
    throw new SchemaError(`validator self-check failed: expected 3 extracted JSON blocks, got ${extracted.length}`);
  }
  if (extracted[0].text.trim() !== '{"a": 1}' || extracted[0].duplicateMarker) {
    throw new SchemaError('validator self-check failed: tilde json5 block did not parse cleanly');
  }
  if (extracted[1].text.trim() !== '{"b": 2}' || extracted[1].markerLine !== '<!-- schema: none: blockquote fence -->') {
    throw new SchemaError('validator self-check failed: blockquote 4-backtick json block did not parse cleanly');
  }
  if (!extracted[2].duplicateMarker) {
    throw new SchemaError('validator self-check failed: duplicate marker above jsonc block was not flagged');
  }

  // Fixture error-place self-check: stray error at another path must fail; multiple errors at the same path pass.
  const strayRes = evaluateFixtureErrors(
    [
      { path: '$.format', keyword: 'type', message: 'bad type' },
      { path: '$.other', keyword: 'required', message: 'missing other' },
    ],
    '$.format',
    'type',
  );
  if (strayRes.ok || strayRes.reason !== 'stray-errors') {
    throw new SchemaError('validator self-check failed: stray error at another path was not rejected');
  }
  const samePathRes = evaluateFixtureErrors(
    [
      { path: '$.format', keyword: 'type', message: 'bad type' },
      { path: '$.format', keyword: 'const', message: 'bad const' },
    ],
    '$.format',
    'type',
  );
  if (!samePathRes.ok) {
    throw new SchemaError('validator self-check failed: multiple errors at the same stated path should pass');
  }
}

// ---------- Main ----------

function main() {
  const { verbose } = parseArgs(process.argv.slice(2));

  // 1. Self-check: prove the auditor refuses unsupported keywords, "$id" and wrong keyword value types.
  runAuditSelfChecks();

  // 2. Audit every schema file (and every $ref target) for "$id", unsupported keywords, bad types, broken refs, bad regexes.
  const auditedFiles = new Set();
  for (const schemaFile of Object.values(SCHEMA_PATHS)) {
    const resolved = path.resolve(schemaFile);
    if (!auditedFiles.has(resolved)) {
      auditedFiles.add(resolved);
      auditSchema(loadSchema(resolved), resolved, '', auditedFiles);
    }
  }

  const stats = {};
  for (const k of KINDS) {
    stats[k] = {
      packOk: 0,
      packFail: 0,
      docOk: 0,
      docFail: 0,
      fixtureOk: 0,
      fixtureFail: 0,
      fixtureFiles: new Set(),
    };
  }
  const failures = [];

  // 3. Validate all real pack files.
  for (const [kind, dir] of Object.entries(PACK_DIRS)) {
    const files = PACK_LATER.has(kind) && !fs.existsSync(dir) ? [] : walkJsonFiles(dir).filter((f) => f.endsWith(PACK_MATCH[kind] || ''));
    const schemaFile = schemaForKind(kind);
    const schema = loadSchema(schemaFile);
    for (const file of files) {
      const data = readJson(file, false);
      const errs = validate(data, schema, schemaFile);
      if (errs.length === 0) {
        stats[kind].packOk++;
        if (verbose) console.log(`  ok pack [${kind}] ${rel(file)}`);
      } else {
        stats[kind].packFail++;
        failures.push(`FAIL pack [${kind}] ${rel(file)}: ${formatError(errs[0])}`);
      }
    }
  }

  // 4. Validate marked JSON examples in the mods' documentation pages (excluding historical api-sketch*.md).
  let docBlocksTotal = 0;
  let docExamplesValidated = 0;
  let docMarkedNone = 0;
  const docValidatedByMod = {};
  for (const { mod, dir: docDir } of DOC_DIRS) {
    docValidatedByMod[mod] = 0;
    if (!fs.existsSync(docDir)) {
      throw new SchemaError(`docs folder missing: ${rel(docDir)}`);
    }
    const mdFiles = fs.readdirSync(docDir)
      .filter((name) => name.toLowerCase().endsWith('.md') && !name.toLowerCase().startsWith('api-sketch'))
      .sort();
    for (const name of mdFiles) {
      const mdPath = path.join(docDir, name);
      const relMd = rel(mdPath);
      const blocks = extractFencedJsonBlocks(fs.readFileSync(mdPath, 'utf8'), mdPath);
      for (const block of blocks) {
        docBlocksTotal++;
        if (block.unclosed) {
          failures.push(`FAIL doc ${relMd}:${block.line}: unclosed fenced json block`);
          continue;
        }
        if (block.duplicateMarker) {
          failures.push(`FAIL doc ${relMd}:${block.line}: two <!-- schema: ... --> markers in a row above fenced json block`);
          continue;
        }
        const marker = parseDocMarker(block.markerLine);
        if (marker.error) {
          failures.push(`FAIL doc ${relMd}:${block.line}: ${marker.error}`);
          continue;
        }
        if (marker.kind === 'none') {
          docMarkedNone++;
          if (verbose) console.log(`  skip none ${relMd}:${block.line} (${marker.reason})`);
          continue;
        }
        const schemaFile = schemaForKind(marker.kind, marker.schemaOverride);
        const rootSchema = loadSchema(schemaFile);
        let targetSchema;
        try {
          targetSchema = marker.schemaPointer
            ? resolvePointer(rootSchema, marker.schemaPointer, schemaFile)
            : rootSchema;
          if (marker.schemaPointer) {
            assertSchemaTarget(targetSchema, schemaFile, marker.schemaPointer, auditedFiles);
          }
        } catch (err) {
          stats[marker.kind].docFail++;
          failures.push(`FAIL doc [${marker.kind}] ${relMd}:${block.line}: ${err.message}`);
          continue;
        }
        const values = parseJsonExamples(block.text);
        if (!values) {
          stats[marker.kind].docFail++;
          failures.push(`FAIL doc [${marker.kind}] ${relMd}:${block.line}: marked block does not parse as JSON`);
          continue;
        }
        for (let idx = 0; idx < values.length; idx++) {
          const extracted = resolveInstancePointer(values[idx], marker.instancePointer);
          if (extracted.error) {
            stats[marker.kind].docFail++;
            failures.push(`FAIL doc [${marker.kind}] ${relMd}:${block.line}#${idx + 1}: ${extracted.error}`);
            continue;
          }
          const errs = validate(extracted.value, targetSchema, schemaFile);
          docExamplesValidated++;
          docValidatedByMod[mod]++;
          if (errs.length === 0) {
            stats[marker.kind].docOk++;
            if (verbose) {
              const ptrLabel = marker.schemaPointer ? `#${marker.schemaPointer}` : '';
              const atLabel = marker.instancePointer ? ` at ${marker.instancePointer}` : '';
              console.log(`  ok doc [${marker.kind}${ptrLabel}${atLabel}] ${relMd}:${block.line}#${idx + 1}`);
            }
          } else {
            stats[marker.kind].docFail++;
            failures.push(`FAIL doc [${marker.kind}] ${relMd}:${block.line}#${idx + 1}: ${formatError(errs[0])}`);
          }
        }
      }
    }
  }

  // 5. Validate negative fixtures (each must be refused at its stated path and keyword).
  const manifestPath = path.join(FIXTURES_DIR, 'manifest.json');
  const manifest = readJson(manifestPath, false);
  // manifest-<mod>.json beside it holds a mod's own fixtures, in the same form (INF-3: no shared list to edit).
  const modManifests = fs.readdirSync(FIXTURES_DIR).filter((f) => /^manifest-[a-z0-9]+\.json$/.test(f)).sort().map((f) => path.join(FIXTURES_DIR, f));
  if (!manifest || !Array.isArray(manifest.fixtures) || manifest.fixtures.length === 0) {
    throw new SchemaError(`${rel(manifestPath)}: missing non-empty "fixtures" array`);
  }
  const listedFixtures = new Set();
  const modFixtures = modManifests.flatMap((f) => {
    const m = readJson(f, false);
    if (!m || !Array.isArray(m.fixtures) || m.fixtures.length === 0) throw new SchemaError(`${rel(f)}: missing non-empty "fixtures" array`);
    return m.fixtures;
  });
  for (const entry of [...manifest.fixtures, ...modFixtures]) {
    if (!isPlainObject(entry)) {
      throw new SchemaError(`${rel(manifestPath)}: every fixture entry must be an object`);
    }
    for (const k of Object.keys(entry)) {
      if (!MANIFEST_ENTRY_KEYS.has(k)) {
        throw new SchemaError(`${rel(manifestPath)}: unknown key "${k}" in fixture entry for ${entry.file || '(unnamed)'}`);
      }
    }
    if (typeof entry.file !== 'string' || !entry.file) {
      throw new SchemaError(`${rel(manifestPath)}: fixture entry missing string "file"`);
    }
    if (!KINDS.includes(entry.kind)) {
      throw new SchemaError(`${rel(manifestPath)}: unknown fixture kind "${entry.kind}" for ${entry.file}`);
    }
    if (hasOwn(entry, 'schema')) {
      if (entry.kind !== 'rule') {
        throw new SchemaError(`${rel(manifestPath)}: "schema" is only allowed for kind "rule", not "${entry.kind}" (${entry.file})`);
      }
      if (!MOD_SCHEMAS.ruleSchemas[entry.schema]) {
        throw new SchemaError(`${rel(manifestPath)}: unknown "schema" value "${entry.schema}" for ${entry.file} (expected one of ${Object.keys(MOD_SCHEMAS.ruleSchemas).map((m) => `"${m}"`).join(', ')})`);
      }
    }
    if (hasOwn(entry, 'pointer') && typeof entry.pointer !== 'string') {
      throw new SchemaError(`${rel(manifestPath)}: "pointer" must be a string for ${entry.file}`);
    }
    if (typeof entry.path !== 'string' || !entry.path.startsWith('$')) {
      throw new SchemaError(`${rel(manifestPath)}: fixture ${entry.file} must state expected "path" starting with "$"`);
    }
    if (typeof entry.keyword !== 'string' || !entry.keyword) {
      throw new SchemaError(`${rel(manifestPath)}: fixture ${entry.file} must state expected "keyword"`);
    }
    if (typeof entry.expect !== 'string' || !entry.expect) {
      throw new SchemaError(`${rel(manifestPath)}: fixture ${entry.file} must state human-readable "expect"`);
    }

    const fixturePath = path.join(FIXTURES_DIR, entry.file);
    const resolvedFixture = path.resolve(fixturePath);
    if (listedFixtures.has(resolvedFixture)) {
      throw new SchemaError(`${rel(manifestPath)}: duplicate fixture file "${entry.file}"`);
    }
    listedFixtures.add(resolvedFixture);
    stats[entry.kind].fixtureFiles.add(resolvedFixture);
    const data = readJson(fixturePath, false);
    const schemaFile = schemaForKind(entry.kind, entry.schema);
    const rootSchema = loadSchema(schemaFile);
    const ptr = entry.pointer && entry.pointer.startsWith('#') ? entry.pointer.slice(1) : entry.pointer;
    const targetSchema = ptr ? resolvePointer(rootSchema, ptr, schemaFile) : rootSchema;
    if (ptr) {
      assertSchemaTarget(targetSchema, schemaFile, ptr, auditedFiles);
    }
    const errs = validate(data, targetSchema, schemaFile);
    const evalRes = evaluateFixtureErrors(errs, entry.path, entry.keyword);
    if (evalRes.ok) {
      stats[entry.kind].fixtureOk++;
      if (verbose) console.log(`  ok refused [${entry.kind}] ${entry.file} (${entry.path} [${entry.keyword}])`);
    } else if (evalRes.reason === 'accepted') {
      stats[entry.kind].fixtureFail++;
      failures.push(`FAIL fixture [${entry.kind}] ${entry.file}: expected refusal at ${entry.path} [${entry.keyword}] (${entry.expect}), but schema accepted it`);
    } else if (evalRes.reason === 'stray-errors') {
      stats[entry.kind].fixtureFail++;
      const got = evalRes.stray.map(formatError).join(' | ');
      failures.push(`FAIL fixture [${entry.kind}] ${entry.file}: refused at ${entry.path} [${entry.keyword}], but also had unexpected error(s) elsewhere: ${got}`);
    } else {
      stats[entry.kind].fixtureFail++;
      const got = errs.map(formatError).join(' | ');
      failures.push(`FAIL fixture [${entry.kind}] ${entry.file}: refused, but not at expected ${entry.path} [${entry.keyword}] (${entry.expect}); got: ${got}`);
    }
  }
  // Ensure no orphan fixture JSON file exists without a manifest entry.
  for (const found of walkJsonFiles(FIXTURES_DIR)) {
    const resolved = path.resolve(found);
    if (resolved === path.resolve(manifestPath) || modManifests.some((f) => path.resolve(f) === resolved)) continue;
    if (!listedFixtures.has(resolved)) {
      failures.push(`FAIL fixture: unlisted fixture file ${rel(found)} (add it to manifest.json or manifest-<mod>.json)`);
    }
  }

  // 6. Enforce per-kind and per-mod minimums and report one line per kind.
  for (const kind of KINDS) {
    const s = stats[kind];
    const packTotal = s.packOk + s.packFail;
    const docTotal = s.docOk + s.docFail;
    const fixTotal = s.fixtureOk + s.fixtureFail;
    const fixDistinct = s.fixtureFiles.size;
    const packMinOk = kind === 'rule' || PACK_LATER.has(kind) || packTotal >= MIN_PACK_FILES;
    const docMinOk = docTotal >= MIN_DOC_EXAMPLES;
    const fixMinOk = fixDistinct >= MIN_FIXTURES;
    if (!packMinOk) {
      failures.push(`FAIL minimum [${kind}]: ${packTotal} pack file(s), needs at least ${MIN_PACK_FILES}`);
    }
    if (!docMinOk) {
      failures.push(`FAIL minimum [${kind}]: ${docTotal} validated page example(s), needs at least ${MIN_DOC_EXAMPLES}`);
    }
    if (!fixMinOk) {
      failures.push(`FAIL minimum [${kind}]: ${fixDistinct} distinct negative fixture file(s), needs at least ${MIN_FIXTURES}`);
    }
    const ok = s.packFail === 0 && s.docFail === 0 && s.fixtureFail === 0 && packMinOk && docMinOk && fixMinOk;
    const status = ok ? 'OK  ' : 'FAIL';
    const packPart = kind === 'rule'
      ? 'pack: exempt (via refs)'
      : PACK_LATER.has(kind) && packTotal === 0 ? 'pack: none yet (seg. 5)' : `pack: ${s.packOk}/${packTotal}`;
    const docPart = `docs: ${s.docOk}/${docTotal}`;
    const fixPart = `refused: ${s.fixtureOk}/${fixTotal}`;
    console.log(`${status} ${kind.padEnd(9)} ${packPart.padEnd(24)} ${docPart.padEnd(12)} ${fixPart}`);
  }
  for (const { mod, dir: docDir } of DOC_DIRS) {
    // A mod with no schemas/ yet (an empty shell, tools/suite-new.js) has no format to show an example of.
    if (!fs.existsSync(path.join(path.dirname(docDir), 'schemas'))) continue;
    const count = docValidatedByMod[mod] || 0;
    if (count < MIN_MOD_DOC_EXAMPLES) {
      failures.push(`FAIL minimum [docs:${mod}]: ${rel(docDir)} had ${count} validated example(s), needs at least ${MIN_MOD_DOC_EXAMPLES}`);
    }
  }
  const modSummary = DOC_DIRS.map(({ mod }) => `${mod}: ${docValidatedByMod[mod] || 0}`).join(', ');
  console.log(`Docs scan: ${docBlocksTotal} fenced json block(s), ${docExamplesValidated} example(s) validated (${modSummary}), ${docMarkedNone} marked none.`);
  console.log(`Schemas audited: ${auditedFiles.size} file(s), ${IMPLEMENTED_KEYWORDS.size} Draft 2020-12 keywords supported ("$id" refused).`);

  if (failures.length > 0) {
    console.error('');
    for (const line of failures) console.error(line);
    process.exit(1);
  }
}

try {
  main();
} catch (err) {
  if (err instanceof SchemaError) {
    console.error(`SCHEMA ERROR: ${err.message}`);
    process.exit(2);
  }
  console.error(`ERROR: ${err && err.stack ? err.stack : err}`);
  process.exit(2);
}
