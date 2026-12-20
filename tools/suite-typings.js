#!/usr/bin/env node
// Validates Heddle's, Qualia's and Knack's KubeJS TypeScript declaration files (.d.ts) against the Java
// classes behind them and against the test world's real KubeJS scripts (B-118, segment 10 part 2):
//   1. Reads every suite mod's typings, suite/<mod>/typings/<mod>.d.ts, found by folder (B-144: any suite/<mod>/ with a
//      gradle.properties, the spike apart; Heddle's, Qualia's, Knack's and Stint's today), and its globals, the KubeJS
//      globals the mod binds, from suite/<mod>/typings/globals.json beside it (loadGlobals below), so a new mod
//      edits no table here.
//      Every interface must either carry a "// java: <fully.qualified.ClassName>" comment directly
//      above it (or above its JSDoc block) or be one of the minimal opaque vanilla/Java shapes in
//      OPAQUE_ALLOW_LIST below. Nested Java classes use "$" (e.g. RuleContext$Builder).
//   2. Reads the Java source of each mapped class and lists its script-visible members:
//        - public non-static methods (overloads kept apart by parameter count),
//        - public non-static fields,
//        - Java record component accessors (0-arg public methods),
//        - Rhino JavaBean readonly properties derived from 0-arg non-void get<Upper>...() methods
//          (such as EntityChangedKubeEvent's event.entity / event.getEntity()),
//        - KubeJS EventGroup event handlers (EventHandler X = GROUP.<side>("name", ...)) as 1-arg methods.
//      Honours @HideFromJS (hidden members must not be declared) and @RemapForJS("name") (scripts see
//      the remapped name, not the Java name). Standard java.lang.Object overrides (toString(),
//      equals(Object), hashCode()) are ignored because every JS/Java object inherits them.
//      Refuses loudly (exit 2, naming file and line) on any Java or .d.ts header it cannot parse,
//      rather than skipping a member silently.
//   3. Compares each mapped .d.ts interface against its Java class and fails (exit 1) on:
//        - a Java member with no declaration (missing-member),
//        - a declaration with no matching Java member (extra-declaration),
//        - a declared parameter count / range that fits no Java overload, or a Java overload not
//          covered by any declaration (wrong-arity),
//        - a @HideFromJS member declared in the typings (hidden-member),
//        - an interface with no "// java:" comment that is not in OPAQUE_ALLOW_LIST (unlisted-opaque).
//   4. Scans the test world's scripts for Heddle.<name>(...), HeddleEvents.<name>(...),
//      Qualia.<name>(...), QualiaEvents.<name>(...), Knack.<name>(...) and KnackEvents.<name>(...) calls across:
//        - minecraft/kubejs/server_scripts/test_world/**/*.js (checked against HeddleBinding,
//          HeddleEventsGroup, QualiaServerBinding, QualiaEventsGroup, KnackServerBinding, KnackEventsGroup),
//        - minecraft/kubejs/startup_scripts/**/*.js and minecraft/kubejs/client_scripts/**/*.js
//          (checked against QualiaReadBinding; server-only bindings fail if called there).
//      Verifies each called name is declared and the top-level argument count fits (skipping strings,
//      comments, regex literals and nested brackets), prints how many calls were checked per object,
//      and fails if zero calls were checked for any declared global object. Knack's two globals (Knack, KnackEvents) are
//      server-only: a call to them in a startup or client script is refused (since B-124 step 10, with module K's
//      scripts calling them).
//   5. Runs every negative fixture in tools/suite-typings-fixtures/manifest.json and fails unless
//      each fixture fails with its stated exit code, failure code and message substring (and no
//      unlisted or duplicate fixture file exists).
//   6. Compiles the three .d.ts files with TypeScript (--strict --checkJs, ES2015 library) together with
//      the scripts in tools/suite-typings-tsc/ (B-120): a script whose first line says
//      "// expect none" must type-check, and each "// expect TS<code>" script must be refused with
//      that code and no other. The compiler is the pack visualizer's; --no-tsc skips this step.
//   Step 3 also compares simple types (B-120, failure code wrong-type): for each Java overload, one
//   declaration covering its arity must declare every boolean, number type (primitive or boxed) and
//   String parameter and return as boolean, number or string, and a void return as void (or
//   undefined), all together, after the file's type aliases are expanded; a bean property must be
//   declared as its getter's simple type.
//
// What this tool does NOT check:
//   - Parameter and return types beyond those simple ones (a wrong class, an Optional declared as
//     its value, nullability): the compile step catches only what its fixture scripts exercise.
//   - Inherited members from superclasses or interfaces outside the mapped Java file (for example,
//     default KubeEvent methods or java.lang.Enum methods).
//   - Chained calls on values returned by Heddle.<name>(...) or Qualia.<name>(...) inside scripts
//     (those interfaces are still checked 1-to-1 against their Java classes in step 3), and calls
//     through a binding's field, such as Heddle.actions.breakBlock(...) (since 0.7.0; the compile
//     step's fixtures cover them).
//
// Usage:
//   node tools/suite-typings.js [--verbose] [--no-tsc] [--help]
//
// Exit 0: every mapped class, script call check, negative fixture and (unless --no-tsc) the compile
//         step passed.
// Exit 1: a typing mismatch (wrong-type included), unlisted opaque interface, bad or missing script
//         call, fixture check, or compile check failed (no compiler found counts as a failure).
// Exit 2: bad CLI argument, missing required file/folder, bad fixture manifest, a compile fixture
//         without its "// expect" first line, or an unreadable Java or .d.ts header (refused loudly
//         with file and line).
'use strict';

const fs = require('fs');
const path = require('path');

const ROOT = path.resolve(__dirname, '..');
const FIXTURES_DIR = path.join(ROOT, 'tools', 'suite-typings-fixtures');
const TSC_FIXTURES_DIR = path.join(ROOT, 'tools', 'suite-typings-tsc');

// The suite's mods, found by folder (B-144), so a new mod joins this check by its own files and edits no table here:
// every suite/<mod>/ with a gradle.properties (the spike apart), in name order. Heddle comes first: its typings
// declare what the others' build on, and TypeScript reads them in this order.
function suiteModFolders(root = ROOT) {
  const suite = path.join(root, 'suite');
  const ids = fs.readdirSync(suite, { withFileTypes: true })
    .filter((d) => d.isDirectory() && d.name !== 'spike' && fs.existsSync(path.join(suite, d.name, 'gradle.properties')))
    .map((d) => d.name)
    .sort();
  return [...ids.filter((id) => id === 'heddle'), ...ids.filter((id) => id !== 'heddle')];
}

// Each mod's typings: suite/<mod>/typings/<mod>.d.ts, where it has one.
const TYPING_FILES = suiteModFolders()
  .map((mod) => ({ mod, file: path.join(ROOT, 'suite', mod, 'typings', `${mod}.d.ts`) }))
  .filter((t) => fs.existsSync(t.file));

// Each mod's Java sources, for the classes its typings map to.
const SUITE_JAVA_ROOTS = Object.fromEntries(suiteModFolders().map((mod) => [`dev.acemagex.${mod}.`, path.join(ROOT, 'suite', mod, 'src', 'main', 'java')]));

const SCRIPT_DIRS = {
  server: [path.join(ROOT, 'minecraft', 'kubejs', 'server_scripts', 'test_world')],
  readOnly: [
    path.join(ROOT, 'minecraft', 'kubejs', 'startup_scripts'),
    path.join(ROOT, 'minecraft', 'kubejs', 'client_scripts'),
  ],
};

// Minimal opaque vanilla, NeoForge, Gson, Mojang and Java interfaces declared at the top of the
// standalone .d.ts files (no "// java:" mapping). Any other unmapped interface fails the check.
const OPAQUE_ALLOW_LIST = new Set([
  // JDK / Java standard library
  'JavaOptional',
  'JavaOptionalDouble',
  'JavaOptionalInt',
  'JavaOptionalLong',
  'JavaList',
  'JavaSet',
  'IntPredicate',
  'IntUnaryOperator',
  // Gson & Mojang DataFixerUpper
  'JsonElement',
  'JsonObject',
  'DataResult',
  'DataResultError',
  // Minecraft & NeoForge vanilla shapes
  'Level',
  'ServerLevel',
  'BlockPos',
  'BlockState',
  'Entity',
  'Player',
  'ItemStack',
  'FluidStack',
  'RandomSource',
  'Component',
  'TextColor',
  'ResourceLocation',
  'RecipeInput',
  'Ingredient',
  'FluidIngredient',
  'SizedFluidIngredient',
]);

const JAVA_MODIFIERS = new Set([
  'public', 'protected', 'private', 'static', 'final', 'abstract', 'default',
  'synchronized', 'native', 'strictfp', 'transient', 'volatile', 'sealed',
]);

const JAVA_TYPE_KEYWORDS = new Set(['class', 'interface', 'enum', 'record']);
const EVENT_SIDES = new Set(['server', 'client', 'startup', 'common']);

const MANIFEST_ENTRY_KEYS = new Set([
  'dir', 'java', 'dts', 'expectExit', 'expectCode', 'expectMatch', 'expect',
]);

class ParseError extends Error {
  constructor(filePath, line, message) {
    const loc = line ? `${rel(filePath)}:${line}` : rel(filePath);
    super(`${loc}: ${message}`);
    this.name = 'ParseError';
    this.file = filePath;
    this.line = line || 0;
  }
}

class ToolError extends Error {
  constructor(message) {
    super(message);
    this.name = 'ToolError';
  }
}

function rel(p) {
  if (!p) return '<unknown>';
  if (p.startsWith('<')) return p;
  return path.relative(ROOT, p).split(path.sep).join('/');
}

function stripBom(text) {
  const bom = String.fromCharCode(0xfeff);
  return text.startsWith(bom) ? text.slice(1) : text;
}

function unquoteString(raw) {
  const quote = raw[0];
  const inner = raw.slice(1, -1);
  let out = '';
  for (let i = 0; i < inner.length; i++) {
    const ch = inner[i];
    if (ch === '\\' && i + 1 < inner.length) {
      const next = inner[++i];
      if (next === 'n') out += '\n';
      else if (next === 'r') out += '\r';
      else if (next === 't') out += '\t';
      else if (next === '\\') out += '\\';
      else if (next === quote) out += quote;
      else out += next;
    } else {
      out += ch;
    }
  }
  return out;
}

function decapitalizeBean(name) {
  if (!name) return name;
  if (name.length > 1 && /[A-Z]/.test(name[0]) && /[A-Z]/.test(name[1])) return name;
  return name[0].toLowerCase() + name.slice(1);
}

function isObjectOverride(name, minArgs, maxArgs) {
  if (name === 'toString' && minArgs === 0 && maxArgs === 0) return true;
  if (name === 'hashCode' && minArgs === 0 && maxArgs === 0) return true;
  if (name === 'equals' && minArgs === 1 && maxArgs === 1) return true;
  return false;
}

// ---------- Java tokenizer & purpose-built member reader ----------

function tokenizeJava(source, filePath) {
  const text = stripBom(source);
  const tokens = [];
  let i = 0;
  let line = 1;
  const n = text.length;

  while (i < n) {
    const ch = text[i];
    if (ch === ' ' || ch === '\t' || ch === '\r' || ch === '\f') {
      i++;
      continue;
    }
    if (ch === '\n') {
      line++;
      i++;
      continue;
    }
    if (ch === '/' && text[i + 1] === '/') {
      i += 2;
      while (i < n && text[i] !== '\n') i++;
      continue;
    }
    if (ch === '/' && text[i + 1] === '*') {
      const startLine = line;
      i += 2;
      let closed = false;
      while (i < n) {
        if (text[i] === '\n') line++;
        if (text[i] === '*' && text[i + 1] === '/') {
          i += 2;
          closed = true;
          break;
        }
        i++;
      }
      if (!closed) throw new ParseError(filePath, startLine, 'unclosed Java block comment');
      continue;
    }
    if (ch === '"' && text[i + 1] === '"' && text[i + 2] === '"') {
      const startLine = line;
      const start = i;
      i += 3;
      let closed = false;
      while (i < n) {
        if (text[i] === '\n') line++;
        if (text[i] === '\\') {
          i += 2;
          continue;
        }
        if (text[i] === '"' && text[i + 1] === '"' && text[i + 2] === '"') {
          i += 3;
          closed = true;
          break;
        }
        i++;
      }
      if (!closed) throw new ParseError(filePath, startLine, 'unclosed Java text block');
      tokens.push({ type: 'string', value: text.slice(start, i), line: startLine });
      continue;
    }
    if (ch === '"' || ch === "'") {
      const startLine = line;
      const start = i;
      const quote = ch;
      i++;
      let closed = false;
      while (i < n) {
        if (text[i] === '\n') break;
        if (text[i] === '\\') {
          i += 2;
          continue;
        }
        if (text[i] === quote) {
          i++;
          closed = true;
          break;
        }
        i++;
      }
      if (!closed) throw new ParseError(filePath, startLine, `unclosed Java ${quote === '"' ? 'string' : 'char'} literal`);
      tokens.push({ type: quote === '"' ? 'string' : 'char', value: text.slice(start, i), line: startLine });
      continue;
    }
    if (ch === '.' && text[i + 1] === '.' && text[i + 2] === '.') {
      tokens.push({ type: 'ellipsis', value: '...', line });
      i += 3;
      continue;
    }
    if (/[A-Za-z_$]/.test(ch)) {
      const start = i;
      i++;
      while (i < n && /[A-Za-z0-9_$]/.test(text[i])) i++;
      tokens.push({ type: 'ident', value: text.slice(start, i), line });
      continue;
    }
    if (/[0-9]/.test(ch)) {
      const start = i;
      i++;
      while (i < n && /[0-9A-Za-z_.]/.test(text[i])) i++;
      tokens.push({ type: 'number', value: text.slice(start, i), line });
      continue;
    }
    tokens.push({ type: 'punct', value: ch, line });
    i++;
  }
  return tokens;
}

function skipBalanced(tokens, idx, end, open, close, filePath) {
  if (idx >= end || tokens[idx].value !== open) {
    const line = idx < end ? tokens[idx].line : (tokens.length ? tokens[tokens.length - 1].line : 1);
    throw new ParseError(filePath, line, `expected "${open}"`);
  }
  const startLine = tokens[idx].line;
  let depth = 0;
  for (let i = idx; i < end; i++) {
    const v = tokens[i].value;
    if (tokens[i].type === 'punct' && v === open) depth++;
    else if (tokens[i].type === 'punct' && v === close) {
      depth--;
      if (depth === 0) return i + 1;
    }
  }
  throw new ParseError(filePath, startLine, `unclosed "${open}"`);
}

function skipAngles(tokens, idx, end, filePath) {
  return skipBalanced(tokens, idx, end, '<', '>', filePath);
}

function parseJavaAnnotation(tokens, idx, end, filePath) {
  const startLine = tokens[idx].line;
  let i = idx + 1; // past '@'
  if (i >= end || tokens[i].type !== 'ident') {
    throw new ParseError(filePath, startLine, 'unreadable Java annotation after "@"');
  }
  let name = tokens[i].value;
  i++;
  while (i + 1 < end && tokens[i].value === '.' && tokens[i + 1].type === 'ident') {
    name += '.' + tokens[i + 1].value;
    i += 2;
  }
  const simpleName = name.includes('.') ? name.slice(name.lastIndexOf('.') + 1) : name;
  let argTokens = null;
  if (i < end && tokens[i].value === '(') {
    const after = skipBalanced(tokens, i, end, '(', ')', filePath);
    argTokens = tokens.slice(i + 1, after - 1);
    i = after;
  }
  let remapName = null;
  if (simpleName === 'RemapForJS') {
    if (!argTokens || argTokens.length === 0) {
      throw new ParseError(filePath, startLine, '@RemapForJS requires a string name argument');
    }
    if (argTokens.length === 1 && argTokens[0].type === 'string') {
      remapName = unquoteString(argTokens[0].value);
    } else if (
      argTokens.length === 3 &&
      argTokens[0].type === 'ident' && argTokens[0].value === 'value' &&
      argTokens[1].value === '=' &&
      argTokens[2].type === 'string'
    ) {
      remapName = unquoteString(argTokens[2].value);
    } else {
      throw new ParseError(filePath, startLine, 'unreadable @RemapForJS argument');
    }
  }
  return { name, simpleName, remapName, line: startLine, nextIdx: i };
}

function parseJavaType(tokens, idx, end, filePath, memberLine) {
  let i = idx;
  if (i >= end || tokens[i].type !== 'ident') {
    const found = i < end ? tokens[i].value : 'EOF';
    throw new ParseError(filePath, memberLine, `unreadable Java type (found "${found}")`);
  }
  let text = tokens[i].value;
  i++;
  while (i < end) {
    if (tokens[i].type === 'punct' && tokens[i].value === '<') {
      const after = skipAngles(tokens, i, end, filePath);
      text += '<...>';
      i = after;
      continue;
    }
    if (tokens[i].type === 'punct' && tokens[i].value === '.' && i + 1 < end && tokens[i + 1].type === 'ident') {
      text += '.' + tokens[i + 1].value;
      i += 2;
      continue;
    }
    break;
  }
  while (i + 1 < end && tokens[i].value === '[' && tokens[i + 1].value === ']') {
    text += '[]';
    i += 2;
  }
  return { text, nextIdx: i };
}

function splitTopLevelCommas(tokens, filePath, startLine) {
  if (tokens.length === 0) return [];
  const parts = [];
  let cur = [];
  let paren = 0;
  let brace = 0;
  let bracket = 0;
  let angle = 0;
  for (let i = 0; i < tokens.length; i++) {
    const t = tokens[i];
    if (t.type === 'punct') {
      if (t.value === '(') paren++;
      else if (t.value === ')') paren--;
      else if (t.value === '{') brace++;
      else if (t.value === '}') brace--;
      else if (t.value === '[') bracket++;
      else if (t.value === ']') bracket--;
      else if (t.value === '<') angle++;
      else if (t.value === '>' && angle > 0) angle--;
      else if (t.value === ',' && paren === 0 && brace === 0 && bracket === 0 && angle === 0) {
        parts.push(cur);
        cur = [];
        continue;
      }
    }
    cur.push(t);
  }
  if (paren !== 0 || brace !== 0 || bracket !== 0 || angle !== 0) {
    throw new ParseError(filePath, startLine, 'unbalanced brackets in parameter list');
  }
  parts.push(cur);
  return parts;
}

function parseJavaParams(paramTokens, filePath, memberLine) {
  if (paramTokens.length === 0) return { minArgs: 0, maxArgs: 0, params: [] };
  const segs = splitTopLevelCommas(paramTokens, filePath, memberLine);
  const params = [];
  let hasVarargs = false;
  for (let s = 0; s < segs.length; s++) {
    const seg = segs[s];
    if (seg.length === 0) {
      throw new ParseError(filePath, memberLine, 'empty parameter in Java parameter list');
    }
    let j = 0;
    const annots = [];
    while (j < seg.length) {
      if (seg[j].type === 'punct' && seg[j].value === '@') {
        const a = parseJavaAnnotation(seg, j, seg.length, filePath);
        annots.push(a);
        j = a.nextIdx;
        continue;
      }
      if (seg[j].type === 'ident' && seg[j].value === 'final') {
        j++;
        continue;
      }
      break;
    }
    const typeRes = parseJavaType(seg, j, seg.length, filePath, memberLine);
    j = typeRes.nextIdx;
    // Allow inline type-use annotations or ellipsis after type
    while (j < seg.length && seg[j].type === 'punct' && seg[j].value === '@') {
      const a = parseJavaAnnotation(seg, j, seg.length, filePath);
      annots.push(a);
      j = a.nextIdx;
    }
    let varargs = false;
    if (j < seg.length && seg[j].type === 'ellipsis') {
      if (s !== segs.length - 1) {
        throw new ParseError(filePath, memberLine, 'varargs "..." only allowed on final parameter');
      }
      varargs = true;
      hasVarargs = true;
      j++;
    }
    if (j >= seg.length || seg[j].type !== 'ident') {
      const found = j < seg.length ? seg[j].value : 'EOF';
      throw new ParseError(filePath, memberLine, `unreadable Java parameter (expected name, found "${found}")`);
    }
    const paramName = seg[j].value;
    j++;
    while (j + 1 < seg.length && seg[j].value === '[' && seg[j + 1].value === ']') {
      j += 2;
    }
    if (j !== seg.length) {
      throw new ParseError(filePath, memberLine, `unexpected trailing token "${seg[j].value}" in Java parameter "${paramName}"`);
    }
    params.push({ name: paramName, type: typeRes.text, varargs, annotations: annots });
  }
  const minArgs = hasVarargs ? params.length - 1 : params.length;
  const maxArgs = hasVarargs ? Infinity : params.length;
  return { minArgs, maxArgs, params };
}

function findJavaType(tokens, startIdx, endIdx, targetName, filePath) {
  let i = startIdx;
  while (i < endIdx) {
    const t = tokens[i];
    if (t.type === 'punct' && t.value === '{') {
      i = skipBalanced(tokens, i, endIdx, '{', '}', filePath);
      continue;
    }
    if (t.type === 'punct' && t.value === '(') {
      i = skipBalanced(tokens, i, endIdx, '(', ')', filePath);
      continue;
    }
    if (t.type === 'ident' && JAVA_TYPE_KEYWORDS.has(t.value)) {
      const prev = i > startIdx ? tokens[i - 1] : null;
      // Ignore ".class" and "@interface"
      if (prev && prev.type === 'punct' && (prev.value === '.' || prev.value === '@')) {
        i++;
        continue;
      }
      const kind = t.value;
      const line = t.line;
      if (i + 1 >= endIdx || tokens[i + 1].type !== 'ident') {
        throw new ParseError(filePath, line, `expected type name after "${kind}"`);
      }
      const name = tokens[i + 1].value;
      let j = i + 2;
      if (j < endIdx && tokens[j].value === '<') {
        j = skipAngles(tokens, j, endIdx, filePath);
      }
      let recordHeaderTokens = null;
      if (kind === 'record') {
        if (j >= endIdx || tokens[j].value !== '(') {
          throw new ParseError(filePath, line, `expected record component list "(...)" for record "${name}"`);
        }
        const afterParen = skipBalanced(tokens, j, endIdx, '(', ')', filePath);
        recordHeaderTokens = tokens.slice(j + 1, afterParen - 1);
        j = afterParen;
      }
      while (j < endIdx && tokens[j].value !== '{') {
        if (tokens[j].value === '<') j = skipAngles(tokens, j, endIdx, filePath);
        else if (tokens[j].value === '(') j = skipBalanced(tokens, j, endIdx, '(', ')', filePath);
        else j++;
      }
      if (j >= endIdx || tokens[j].value !== '{') {
        throw new ParseError(filePath, line, `unclosed declaration for ${kind} "${name}"`);
      }
      const afterBody = skipBalanced(tokens, j, endIdx, '{', '}', filePath);
      if (name === targetName) {
        return {
          kind,
          name,
          line,
          recordHeaderTokens,
          bodyStart: j + 1,
          bodyEnd: afterBody - 1,
        };
      }
      i = afterBody;
      continue;
    }
    i++;
  }
  return null;
}

function advanceToTopLevelSemi(tokens, idx, end, filePath, startLine) {
  let i = idx;
  while (i < end) {
    const t = tokens[i];
    if (t.type === 'punct') {
      if (t.value === ';') return i;
      if (t.value === '(') { i = skipBalanced(tokens, i, end, '(', ')', filePath); continue; }
      if (t.value === '{') { i = skipBalanced(tokens, i, end, '{', '}', filePath); continue; }
      if (t.value === '[') { i = skipBalanced(tokens, i, end, '[', ']', filePath); continue; }
    }
    i++;
  }
  throw new ParseError(filePath, startLine, 'missing ";" terminator on declaration');
}

function parseJavaClassMembers(source, filePath, classChain) {
  const tokens = tokenizeJava(source, filePath);
  let searchStart = 0;
  let searchEnd = tokens.length;
  let typeInfo = null;
  for (const part of classChain) {
    typeInfo = findJavaType(tokens, searchStart, searchEnd, part, filePath);
    if (!typeInfo) {
      throw new ParseError(filePath, 1, `could not find Java type "${classChain.join('$')}"`);
    }
    searchStart = typeInfo.bodyStart;
    searchEnd = typeInfo.bodyEnd;
  }

  const methods = new Map(); // name -> Array<{ minArgs, maxArgs, line }>
  const fields = new Set(); // name
  const beanGetters = new Map(); // beanName -> getterName
  const hidden = new Set(); // @HideFromJS member names (and derived bean names)

  // Overloads of one arity share an entry; each keeps its own parameter and return types in `variants` (B-120).
  function addMethod(name, minArgs, maxArgs, line, paramTypes, returnType) {
    if (!methods.has(name)) methods.set(name, []);
    const list = methods.get(name);
    let entry = list.find((m) => m.minArgs === minArgs && m.maxArgs === maxArgs);
    if (!entry) {
      entry = { minArgs, maxArgs, line, variants: [] };
      list.push(entry);
    }
    entry.variants.push({ paramTypes: paramTypes || [], returnType: returnType || null, line });
  }

  // Record components become 0-arg public accessor methods.
  if (typeInfo.kind === 'record' && typeInfo.recordHeaderTokens) {
    const rec = parseJavaParams(typeInfo.recordHeaderTokens, filePath, typeInfo.line);
    for (const comp of rec.params) {
      const isHidden = comp.annotations.some((a) => a.simpleName === 'HideFromJS');
      const remap = comp.annotations.find((a) => a.simpleName === 'RemapForJS');
      const effectiveName = remap ? remap.remapName : comp.name;
      if (isHidden) {
        hidden.add(effectiveName);
      } else {
        addMethod(effectiveName, 0, 0, typeInfo.line, [], comp.type);
      }
    }
  }

  let i = typeInfo.bodyStart;
  const bodyEnd = typeInfo.bodyEnd;

  // Skip enum constants up to the first top-level ";".
  if (typeInfo.kind === 'enum') {
    while (i < bodyEnd) {
      const t = tokens[i];
      if (t.type === 'punct' && t.value === ';') {
        i++;
        break;
      }
      if (t.type === 'punct' && t.value === '(') {
        i = skipBalanced(tokens, i, bodyEnd, '(', ')', filePath);
        continue;
      }
      if (t.type === 'punct' && t.value === '{') {
        i = skipBalanced(tokens, i, bodyEnd, '{', '}', filePath);
        continue;
      }
      i++;
    }
  }

  let eventGroupFieldName = null;
  let eventGroupJsName = null;
  const eventHandlers = [];

  while (i < bodyEnd) {
    if (tokens[i].type === 'punct' && tokens[i].value === ';') {
      i++;
      continue;
    }
    const memberLine = tokens[i].line;
    const annots = [];
    const mods = new Set();

    while (i < bodyEnd) {
      if (tokens[i].type === 'punct' && tokens[i].value === '@') {
        // Distinguish "@interface" nested annotation declaration from annotations on members.
        if (i + 1 < bodyEnd && tokens[i + 1].type === 'ident' && tokens[i + 1].value === 'interface') {
          break;
        }
        const a = parseJavaAnnotation(tokens, i, bodyEnd, filePath);
        annots.push(a);
        i = a.nextIdx;
        continue;
      }
      if (tokens[i].type === 'ident' && JAVA_MODIFIERS.has(tokens[i].value)) {
        mods.add(tokens[i].value);
        i++;
        continue;
      }
      // Handle "non-sealed"
      if (
        tokens[i].type === 'ident' && tokens[i].value === 'non' &&
        i + 2 < bodyEnd && tokens[i + 1].value === '-' &&
        tokens[i + 2].type === 'ident' && tokens[i + 2].value === 'sealed'
      ) {
        mods.add('non-sealed');
        i += 3;
        continue;
      }
      break;
    }

    if (i >= bodyEnd) {
      throw new ParseError(filePath, memberLine, 'dangling modifiers/annotations at end of Java type body');
    }

    // Initializer block: static { ... } or { ... }
    if (tokens[i].type === 'punct' && tokens[i].value === '{') {
      i = skipBalanced(tokens, i, bodyEnd, '{', '}', filePath);
      continue;
    }

    // Nested @interface
    if (tokens[i].type === 'punct' && tokens[i].value === '@' && i + 1 < bodyEnd && tokens[i + 1].value === 'interface') {
      while (i < bodyEnd && tokens[i].value !== '{') i++;
      if (i >= bodyEnd) throw new ParseError(filePath, memberLine, 'unclosed nested @interface');
      i = skipBalanced(tokens, i, bodyEnd, '{', '}', filePath);
      continue;
    }

    // Nested class / interface / enum / record
    if (tokens[i].type === 'ident' && JAVA_TYPE_KEYWORDS.has(tokens[i].value)) {
      while (i < bodyEnd && tokens[i].value !== '{') {
        if (tokens[i].value === '<') i = skipAngles(tokens, i, bodyEnd, filePath);
        else if (tokens[i].value === '(') i = skipBalanced(tokens, i, bodyEnd, '(', ')', filePath);
        else i++;
      }
      if (i >= bodyEnd) throw new ParseError(filePath, memberLine, 'unclosed nested Java type declaration');
      i = skipBalanced(tokens, i, bodyEnd, '{', '}', filePath);
      continue;
    }

    // Compact record constructor: public Foo { ... }
    if (
      typeInfo.kind === 'record' &&
      tokens[i].type === 'ident' && tokens[i].value === typeInfo.name &&
      i + 1 < bodyEnd && tokens[i + 1].type === 'punct' && tokens[i + 1].value === '{'
    ) {
      i = skipBalanced(tokens, i + 1, bodyEnd, '{', '}', filePath);
      continue;
    }

    // Regular constructor: Foo(...) [throws ...] { ... }
    if (
      tokens[i].type === 'ident' && tokens[i].value === typeInfo.name &&
      i + 1 < bodyEnd && tokens[i + 1].type === 'punct' && tokens[i + 1].value === '('
    ) {
      i = skipBalanced(tokens, i + 1, bodyEnd, '(', ')', filePath);
      if (i < bodyEnd && tokens[i].type === 'ident' && tokens[i].value === 'throws') {
        i++;
        while (i < bodyEnd) {
          const ex = parseJavaType(tokens, i, bodyEnd, filePath, memberLine);
          i = ex.nextIdx;
          if (i < bodyEnd && tokens[i].value === ',') { i++; continue; }
          break;
        }
      }
      if (i >= bodyEnd || tokens[i].value !== '{') {
        throw new ParseError(filePath, memberLine, `expected "{" on constructor "${typeInfo.name}"`);
      }
      i = skipBalanced(tokens, i, bodyEnd, '{', '}', filePath);
      continue;
    }

    // Optional method type parameters: <T, U extends Foo>
    let hasMethodTypeParams = false;
    if (tokens[i].type === 'punct' && tokens[i].value === '<') {
      hasMethodTypeParams = true;
      i = skipAngles(tokens, i, bodyEnd, filePath);
    }

    // Return type or field type
    const typeRes = parseJavaType(tokens, i, bodyEnd, filePath, memberLine);
    i = typeRes.nextIdx;

    if (i >= bodyEnd || tokens[i].type !== 'ident') {
      const found = i < bodyEnd ? tokens[i].value : 'EOF';
      throw new ParseError(filePath, memberLine, `unreadable member header: expected member name after type "${typeRes.text}", found "${found}"`);
    }
    const memberName = tokens[i].value;
    i++;

    const isHidden = annots.some((a) => a.simpleName === 'HideFromJS');
    const remapAnnot = annots.find((a) => a.simpleName === 'RemapForJS');
    const effectiveName = remapAnnot ? remapAnnot.remapName : memberName;

    // Method: name(...) [throws ...] ({ ... } | ;)
    if (i < bodyEnd && tokens[i].type === 'punct' && tokens[i].value === '(') {
      const afterParen = skipBalanced(tokens, i, bodyEnd, '(', ')', filePath);
      const paramTokens = tokens.slice(i + 1, afterParen - 1);
      const parsedParams = parseJavaParams(paramTokens, filePath, memberLine);
      i = afterParen;

      if (i < bodyEnd && tokens[i].type === 'ident' && tokens[i].value === 'throws') {
        i++;
        while (i < bodyEnd) {
          const ex = parseJavaType(tokens, i, bodyEnd, filePath, memberLine);
          i = ex.nextIdx;
          if (i < bodyEnd && tokens[i].value === ',') { i++; continue; }
          break;
        }
      }
      if (i < bodyEnd && tokens[i].type === 'punct' && tokens[i].value === '{') {
        i = skipBalanced(tokens, i, bodyEnd, '{', '}', filePath);
      } else if (i < bodyEnd && tokens[i].type === 'punct' && tokens[i].value === ';') {
        i++;
      } else {
        const found = i < bodyEnd ? tokens[i].value : 'EOF';
        throw new ParseError(filePath, memberLine, `unreadable method header "${memberName}": expected "{" or ";", found "${found}"`);
      }

      const isPublic = typeInfo.kind === 'interface' ? !mods.has('private') : mods.has('public');
      const isStatic = mods.has('static');
      if (!isPublic || isStatic) continue;

      if (isHidden) {
        hidden.add(effectiveName);
        if (typeRes.text !== 'void' && parsedParams.minArgs === 0 && parsedParams.maxArgs === 0 && /^get[A-Z]/.test(effectiveName)) {
          hidden.add(decapitalizeBean(effectiveName.slice(3)));
        }
        continue;
      }

      if (isObjectOverride(effectiveName, parsedParams.minArgs, parsedParams.maxArgs)) {
        continue;
      }

      addMethod(effectiveName, parsedParams.minArgs, parsedParams.maxArgs, memberLine,
        parsedParams.params.map((p) => (p.varargs ? p.type + '[]' : p.type)), typeRes.text);
      if (typeRes.text !== 'void' && parsedParams.minArgs === 0 && parsedParams.maxArgs === 0 && /^get[A-Z]/.test(effectiveName)) {
        const beanProp = decapitalizeBean(effectiveName.slice(3));
        beanGetters.set(beanProp, effectiveName);
      }
      continue;
    }

    // Otherwise must be a field: name[] [= expr] (, name2 [= expr])* ;
    if (hasMethodTypeParams) {
      throw new ParseError(filePath, memberLine, `type parameters before field "${memberName}"`);
    }
    while (i + 1 < bodyEnd && tokens[i].value === '[' && tokens[i + 1].value === ']') {
      i += 2;
    }
    if (i >= bodyEnd || tokens[i].type !== 'punct' || (tokens[i].value !== ';' && tokens[i].value !== '=' && tokens[i].value !== ',')) {
      const found = i < bodyEnd ? tokens[i].value : 'EOF';
      throw new ParseError(filePath, memberLine, `unreadable member header for "${memberName}": expected "(", ";", "=" or ",", found "${found}"`);
    }

    const fieldStart = i;
    const semiIdx = advanceToTopLevelSemi(tokens, i, bodyEnd, filePath, memberLine);
    const initTokens = tokens[fieldStart].value === '=' ? tokens.slice(fieldStart + 1, semiIdx) : [];

    // Detect KubeJS EventGroup and EventHandler fields.
    if (
      typeRes.text === 'EventGroup' &&
      initTokens.length >= 6 &&
      initTokens[0].value === 'EventGroup' &&
      initTokens[1].value === '.' &&
      initTokens[2].value === 'of' &&
      initTokens[3].value === '(' &&
      initTokens[4].type === 'string'
    ) {
      eventGroupFieldName = memberName;
      eventGroupJsName = unquoteString(initTokens[4].value);
    } else if (typeRes.text === 'EventHandler' && eventGroupFieldName) {
      if (
        initTokens.length >= 6 &&
        initTokens[0].value === eventGroupFieldName &&
        initTokens[1].value === '.' &&
        EVENT_SIDES.has(initTokens[2].value) &&
        initTokens[3].value === '(' &&
        initTokens[4].type === 'string'
      ) {
        eventHandlers.push({ name: unquoteString(initTokens[4].value), line: memberLine });
      } else {
        throw new ParseError(filePath, memberLine, `unreadable EventHandler declaration "${memberName}"`);
      }
    }

    // Collect any comma-separated field names (only if no EventGroup/EventHandler).
    const fieldNames = [effectiveName];
    if (tokens[fieldStart].value === ',') {
      let k = fieldStart;
      while (k < semiIdx) {
        if (tokens[k].value === '(') { k = skipBalanced(tokens, k, semiIdx, '(', ')', filePath); continue; }
        if (tokens[k].value === '{') { k = skipBalanced(tokens, k, semiIdx, '{', '}', filePath); continue; }
        if (tokens[k].value === '[') { k = skipBalanced(tokens, k, semiIdx, '[', ']', filePath); continue; }
        if (tokens[k].value === ',') {
          k++;
          if (k < semiIdx && tokens[k].type === 'ident') {
            fieldNames.push(tokens[k].value);
            k++;
            continue;
          }
          throw new ParseError(filePath, memberLine, `unreadable multi-field declaration after ","`);
        }
        k++;
      }
    }

    i = semiIdx + 1;

    // Interface fields are always implicitly public static final (not instance members).
    const isInterfaceField = typeInfo.kind === 'interface';
    const isPublic = !isInterfaceField && mods.has('public');
    const isStatic = isInterfaceField || mods.has('static');
    if (!isPublic || isStatic) continue;

    for (const fn of fieldNames) {
      if (isHidden) hidden.add(fn);
      else fields.add(fn);
    }
  }

  if (eventGroupFieldName) {
    for (const ev of eventHandlers) {
      addMethod(ev.name, 1, 1, ev.line);
    }
    return {
      isEventGroup: true,
      eventGroupName: eventGroupJsName,
      methods,
      fields,
      beanGetters,
      hidden,
    };
  }

  return {
    isEventGroup: false,
    eventGroupName: null,
    methods,
    fields,
    beanGetters,
    hidden,
  };
}

// ---------- .d.ts tokenizer & interface reader ----------

function tokenizeDts(source, filePath) {
  const text = stripBom(source);
  const tokens = [];
  let i = 0;
  let line = 1;
  const n = text.length;

  while (i < n) {
    const ch = text[i];
    if (ch === ' ' || ch === '\t' || ch === '\r' || ch === '\f') {
      i++;
      continue;
    }
    if (ch === '\n') {
      line++;
      i++;
      continue;
    }
    if (ch === '/' && text[i + 1] === '/') {
      const start = i;
      i += 2;
      while (i < n && text[i] !== '\n') i++;
      const comment = text.slice(start, i);
      const m = /^\/\/\s*java:\s*(\S+)\s*$/.exec(comment);
      if (m) {
        tokens.push({ type: 'javaTag', value: m[1], line });
      }
      continue;
    }
    if (ch === '/' && text[i + 1] === '*') {
      const startLine = line;
      i += 2;
      let closed = false;
      while (i < n) {
        if (text[i] === '\n') line++;
        if (text[i] === '*' && text[i + 1] === '/') {
          i += 2;
          closed = true;
          break;
        }
        i++;
      }
      if (!closed) throw new ParseError(filePath, startLine, 'unclosed .d.ts block comment');
      continue;
    }
    if (ch === "'" || ch === '"' || ch === '`') {
      const startLine = line;
      const start = i;
      const quote = ch;
      i++;
      let closed = false;
      while (i < n) {
        if (text[i] === '\n') {
          if (quote !== '`') break;
          line++;
        }
        if (text[i] === '\\') {
          i += 2;
          continue;
        }
        if (text[i] === quote) {
          i++;
          closed = true;
          break;
        }
        i++;
      }
      if (!closed) throw new ParseError(filePath, startLine, 'unclosed .d.ts string literal');
      tokens.push({ type: 'string', value: text.slice(start, i), line: startLine });
      continue;
    }
    if (ch === '=' && text[i + 1] === '>') {
      tokens.push({ type: 'arrow', value: '=>', line });
      i += 2;
      continue;
    }
    if (ch === '.' && text[i + 1] === '.' && text[i + 2] === '.') {
      tokens.push({ type: 'ellipsis', value: '...', line });
      i += 3;
      continue;
    }
    if (/[A-Za-z_$]/.test(ch)) {
      const start = i;
      i++;
      while (i < n && /[A-Za-z0-9_$]/.test(text[i])) i++;
      tokens.push({ type: 'ident', value: text.slice(start, i), line });
      continue;
    }
    if (/[0-9]/.test(ch)) {
      const start = i;
      i++;
      while (i < n && /[0-9._]/.test(text[i])) i++;
      tokens.push({ type: 'number', value: text.slice(start, i), line });
      continue;
    }
    tokens.push({ type: 'punct', value: ch, line });
    i++;
  }
  return tokens;
}

function parseDtsParams(paramTokens, filePath, memberLine) {
  if (paramTokens.length === 0) return { minArgs: 0, maxArgs: 0, types: [] };
  const segs = splitTopLevelCommas(paramTokens, filePath, memberLine);
  let minArgs = 0;
  let maxArgs = 0;
  let sawOptional = false;
  const types = []; // each parameter's type, as text (B-120: the simple-type check)
  for (let s = 0; s < segs.length; s++) {
    const seg = segs[s];
    if (seg.length === 0) {
      throw new ParseError(filePath, memberLine, 'empty parameter in .d.ts method signature');
    }
    let j = 0;
    let isRest = false;
    if (seg[j].type === 'ellipsis') {
      if (s !== segs.length - 1) {
        throw new ParseError(filePath, memberLine, 'rest parameter "..." must be last');
      }
      isRest = true;
      j++;
    }
    if (j >= seg.length || seg[j].type !== 'ident') {
      const found = j < seg.length ? seg[j].value : 'EOF';
      throw new ParseError(filePath, memberLine, `unreadable .d.ts parameter (expected name, found "${found}")`);
    }
    j++;
    let isOptional = false;
    if (j < seg.length && seg[j].type === 'punct' && seg[j].value === '?') {
      isOptional = true;
      j++;
    }
    if (j >= seg.length || seg[j].type !== 'punct' || seg[j].value !== ':') {
      const found = j < seg.length ? seg[j].value : 'EOF';
      throw new ParseError(filePath, memberLine, `unreadable .d.ts parameter (expected ":", found "${found}")`);
    }
    types.push(seg.slice(j + 1).map((t) => t.value).join(' '));
    if (isRest) {
      maxArgs = Infinity;
    } else if (isOptional) {
      sawOptional = true;
      if (Number.isFinite(maxArgs)) maxArgs++;
    } else {
      if (sawOptional) {
        throw new ParseError(filePath, memberLine, 'required .d.ts parameter after optional parameter');
      }
      minArgs++;
      if (Number.isFinite(maxArgs)) maxArgs++;
    }
  }
  return { minArgs, maxArgs, types };
}

function parseDtsInterfaceMembers(tokens, bodyStart, bodyEnd, filePath) {
  const methods = new Map(); // name -> Array<{ minArgs, maxArgs, line }>
  const properties = new Map(); // name -> { readonly, line }
  let i = bodyStart;

  while (i < bodyEnd) {
    if (tokens[i].type === 'punct' && tokens[i].value === ';') {
      i++;
      continue;
    }
    if (tokens[i].type === 'javaTag') {
      throw new ParseError(filePath, tokens[i].line, 'misplaced "// java:" comment inside interface body');
    }
    const memberLine = tokens[i].line;
    let isReadonly = false;
    if (tokens[i].type === 'ident' && tokens[i].value === 'readonly') {
      isReadonly = true;
      i++;
    }
    // Index signature: [key: string]: ...;
    if (i < bodyEnd && tokens[i].type === 'punct' && tokens[i].value === '[') {
      const semi = advanceToTopLevelSemi(tokens, i, bodyEnd, filePath, memberLine);
      i = semi + 1;
      continue;
    }
    if (i >= bodyEnd || (tokens[i].type !== 'ident' && tokens[i].type !== 'string')) {
      const found = i < bodyEnd ? tokens[i].value : 'EOF';
      throw new ParseError(filePath, memberLine, `unreadable .d.ts interface member (found "${found}")`);
    }
    const memberName = tokens[i].type === 'string' ? unquoteString(tokens[i].value) : tokens[i].value;
    i++;

    // Optional marker "?"
    if (i < bodyEnd && tokens[i].type === 'punct' && tokens[i].value === '?') {
      i++;
    }

    // Optional method type parameters <T extends ...>
    if (i < bodyEnd && tokens[i].type === 'punct' && tokens[i].value === '<') {
      i = skipAngles(tokens, i, bodyEnd, filePath);
    }

    if (i < bodyEnd && tokens[i].type === 'punct' && tokens[i].value === '(') {
      const afterParen = skipBalanced(tokens, i, bodyEnd, '(', ')', filePath);
      const paramTokens = tokens.slice(i + 1, afterParen - 1);
      const { minArgs, maxArgs, types } = parseDtsParams(paramTokens, filePath, memberLine);
      i = afterParen;
      if (i >= bodyEnd || tokens[i].type !== 'punct' || tokens[i].value !== ':') {
        const found = i < bodyEnd ? tokens[i].value : 'EOF';
        throw new ParseError(filePath, memberLine, `expected return type ":" on .d.ts method "${memberName}", found "${found}"`);
      }
      const semi = advanceToTopLevelSemi(tokens, i + 1, bodyEnd, filePath, memberLine);
      const returnType = tokens.slice(i + 1, semi).map((t) => t.value).join(' ');
      i = semi + 1;

      if (!methods.has(memberName)) methods.set(memberName, []);
      const list = methods.get(memberName);
      let entry = list.find((m) => m.minArgs === minArgs && m.maxArgs === maxArgs);
      if (!entry) {
        entry = { minArgs, maxArgs, line: memberLine, variants: [] };
        list.push(entry);
      }
      entry.variants.push({ types, returnType, line: memberLine });
      continue;
    }

    if (i < bodyEnd && tokens[i].type === 'punct' && tokens[i].value === ':') {
      const semi = advanceToTopLevelSemi(tokens, i + 1, bodyEnd, filePath, memberLine);
      const type = tokens.slice(i + 1, semi).map((t) => t.value).join(' ');
      i = semi + 1;
      properties.set(memberName, { readonly: isReadonly, line: memberLine, type });
      continue;
    }

    const found = i < bodyEnd ? tokens[i].value : 'EOF';
    throw new ParseError(filePath, memberLine, `unreadable .d.ts member "${memberName}": expected "(" or ":", found "${found}"`);
  }

  return { methods, properties };
}

function parseDtsFile(source, filePath) {
  const tokens = tokenizeDts(source, filePath);
  const interfaces = [];
  let i = 0;
  let pendingJavaTag = null;

  while (i < tokens.length) {
    const t = tokens[i];
    if (t.type === 'javaTag') {
      if (pendingJavaTag) {
        throw new ParseError(filePath, t.line, `duplicate "// java:" comment before interface (previous at line ${pendingJavaTag.line})`);
      }
      pendingJavaTag = t;
      i++;
      continue;
    }
    if (t.type === 'ident' && t.value === 'interface') {
      const ifaceLine = t.line;
      if (i + 1 >= tokens.length || tokens[i + 1].type !== 'ident') {
        throw new ParseError(filePath, ifaceLine, 'expected interface name after "interface"');
      }
      const name = tokens[i + 1].value;
      const javaClass = pendingJavaTag ? pendingJavaTag.value : null;
      pendingJavaTag = null;
      i += 2;
      if (i < tokens.length && tokens[i].value === '<') {
        i = skipAngles(tokens, i, tokens.length, filePath);
      }
      while (i < tokens.length && tokens[i].value !== '{') {
        if (tokens[i].value === '<') i = skipAngles(tokens, i, tokens.length, filePath);
        else i++;
      }
      if (i >= tokens.length || tokens[i].value !== '{') {
        throw new ParseError(filePath, ifaceLine, `expected "{" for interface "${name}"`);
      }
      const afterBody = skipBalanced(tokens, i, tokens.length, '{', '}', filePath);
      const members = parseDtsInterfaceMembers(tokens, i + 1, afterBody - 1, filePath);
      interfaces.push({
        name,
        line: ifaceLine,
        javaClass,
        methods: members.methods,
        properties: members.properties,
      });
      i = afterBody;
      continue;
    }
    if (t.type === 'ident' && t.value === 'type') {
      if (pendingJavaTag) {
        throw new ParseError(filePath, pendingJavaTag.line, '"// java:" comment placed above "type" alias instead of "interface"');
      }
      const semi = advanceToTopLevelSemi(tokens, i + 1, tokens.length, filePath, t.line);
      i = semi + 1;
      continue;
    }
    if (t.type === 'ident' && t.value === 'declare') {
      if (pendingJavaTag) {
        throw new ParseError(filePath, pendingJavaTag.line, '"// java:" comment placed above "declare" instead of "interface"');
      }
      const semi = advanceToTopLevelSemi(tokens, i + 1, tokens.length, filePath, t.line);
      i = semi + 1;
      continue;
    }
    throw new ParseError(filePath, t.line, `unexpected top-level token "${t.value}" in .d.ts file`);
  }

  if (pendingJavaTag) {
    throw new ParseError(filePath, pendingJavaTag.line, 'dangling "// java:" comment with no following interface');
  }

  return interfaces;
}

// ---------- Comparing .d.ts interfaces against Java classes ----------

function formatArity(minArgs, maxArgs) {
  if (maxArgs === Infinity) return `${minArgs}+`;
  return minArgs === maxArgs ? String(minArgs) : `${minArgs}..${maxArgs}`;
}

function arityFitsJava(arity, javaSigs) {
  return javaSigs.some((m) => m.minArgs <= arity && arity <= m.maxArgs);
}

function compareInterface(dtsIface, javaInfo, dtsFilePath) {
  const failures = [];
  const label = `${dtsIface.name}`;
  const loc = `${rel(dtsFilePath)}:${dtsIface.line}`;

  // 1. Every Java method overload must be covered by a .d.ts declaration.
  for (const [name, javaSigs] of javaInfo.methods.entries()) {
    const dtsSigs = dtsIface.methods.get(name);
    if (!dtsSigs) {
      const arities = javaSigs.map((m) => formatArity(m.minArgs, m.maxArgs)).join(', ');
      failures.push({
        code: 'missing-member',
        message: `${loc}: ${label}.${name} (${arities} arg(s)) exists in Java but is missing from typings`,
      });
      continue;
    }
    for (const jm of javaSigs) {
      if (jm.maxArgs === Infinity) {
        const covered = dtsSigs.some((dm) => dm.minArgs <= jm.minArgs && dm.maxArgs === Infinity);
        if (!covered) {
          failures.push({
            code: 'wrong-arity',
            message: `${loc}: ${label}.${name} Java varargs (${jm.minArgs}+ args) not covered by typings`,
          });
        }
      } else {
        for (let a = jm.minArgs; a <= jm.maxArgs; a++) {
          const covered = dtsSigs.some((dm) => dm.minArgs <= a && a <= dm.maxArgs);
          if (!covered) {
            failures.push({
              code: 'wrong-arity',
              message: `${loc}: ${label}.${name} Java overload (${a} arg(s)) not covered by typings`,
            });
          }
        }
      }
    }
  }

  // 2. Every Java public non-static field must be declared as a property.
  for (const fieldName of javaInfo.fields) {
    if (!dtsIface.properties.has(fieldName)) {
      failures.push({
        code: 'missing-member',
        message: `${loc}: ${label}.${fieldName} (Java public field) is missing from typings`,
      });
    }
  }

  // 3. Every .d.ts method declaration must match a Java method and valid overload arities.
  for (const [name, dtsSigs] of dtsIface.methods.entries()) {
    if (javaInfo.hidden.has(name)) {
      failures.push({
        code: 'hidden-member',
        message: `${loc}: ${label}.${name} is marked @HideFromJS in Java and must not be declared`,
      });
      continue;
    }
    const javaSigs = javaInfo.methods.get(name);
    if (!javaSigs) {
      failures.push({
        code: 'extra-declaration',
        message: `${loc}: ${label}.${name} is declared in typings but has no matching public Java method`,
      });
      continue;
    }
    for (const dm of dtsSigs) {
      if (dm.maxArgs === Infinity) {
        const hasVarargs = javaSigs.some((jm) => jm.maxArgs === Infinity && jm.minArgs <= dm.minArgs);
        if (!hasVarargs) {
          failures.push({
            code: 'wrong-arity',
            message: `${loc}: ${label}.${name} declares varargs (${dm.minArgs}+), but Java has no matching varargs overload`,
          });
        }
      } else {
        for (let a = dm.minArgs; a <= dm.maxArgs; a++) {
          if (!arityFitsJava(a, javaSigs)) {
            const want = javaSigs.map((jm) => formatArity(jm.minArgs, jm.maxArgs)).join(', ');
            failures.push({
              code: 'wrong-arity',
              message: `${loc}: ${label}.${name} allows ${a} arg(s), which fits no Java overload (Java has: ${want})`,
            });
          }
        }
      }
    }
  }

  // 4. Every .d.ts property declaration must match a Java public field or Rhino JavaBean getter.
  for (const propName of dtsIface.properties.keys()) {
    if (javaInfo.hidden.has(propName)) {
      failures.push({
        code: 'hidden-member',
        message: `${loc}: ${label}.${propName} is marked @HideFromJS in Java and must not be declared`,
      });
      continue;
    }
    if (!javaInfo.fields.has(propName) && !javaInfo.beanGetters.has(propName)) {
      failures.push({
        code: 'extra-declaration',
        message: `${loc}: ${label}.${propName} is declared in typings but has no matching Java public field or bean getter`,
      });
    }
  }

  let matchedOverloads = 0;
  for (const javaSigs of javaInfo.methods.values()) matchedOverloads += javaSigs.length;
  const matchedFields = javaInfo.fields.size;
  const matchedBeans = [...dtsIface.properties.keys()].filter((p) => javaInfo.beanGetters.has(p)).length;

  return {
    failures,
    matchedMethods: javaInfo.methods.size,
    matchedOverloads,
    matchedFields,
    matchedBeans,
  };
}

function resolveSuiteJavaClass(fqcn) {
  for (const [prefix, javaRoot] of Object.entries(SUITE_JAVA_ROOTS)) {
    if (fqcn.startsWith(prefix)) {
      const lastDot = fqcn.lastIndexOf('.');
      const pkgPath = fqcn.slice(0, lastDot).split('.');
      const classPart = fqcn.slice(lastDot + 1);
      const classChain = classPart.split('$');
      const javaFile = path.join(javaRoot, ...pkgPath, `${classChain[0]}.java`);
      return { javaFile, classChain };
    }
  }
  throw new ToolError(`"// java: ${fqcn}" does not belong to Heddle or Qualia`);
}

// ---------- Simple types (B-120) ----------
//
// Java's simple types have one script type each: boolean -> boolean, the number types (primitive or boxed) ->
// number, String -> string, void -> void (or undefined). For each Java overload whose parameters or return include one of them, one
// declaration covering that overload's arity must name each of those script types at its place and the return, all
// together (any / unknown admit anything), after the file's type aliases are expanded: two wrong overloads of one
// arity cannot pass on each other's places. Every other Java type is left to tsc and the reader: the check catches a
// declaration that says text where Java takes a number, not a wrong class.

const JAVA_SIMPLE_TYPES = new Map([
  ['boolean', 'boolean'], ['Boolean', 'boolean'],
  ['byte', 'number'], ['short', 'number'], ['int', 'number'], ['long', 'number'], ['float', 'number'], ['double', 'number'],
  ['Byte', 'number'], ['Short', 'number'], ['Integer', 'number'], ['Long', 'number'], ['Float', 'number'], ['Double', 'number'],
  ['String', 'string'], ['java.lang.String', 'string'],
  ['void', 'void'],
]);

function parseDtsAliases(source, filePath) {
  const tokens = tokenizeDts(source, filePath);
  const aliases = new Map();
  for (let i = 0; i + 1 < tokens.length; i++) {
    if (tokens[i].type !== 'ident' || tokens[i].value !== 'type' || tokens[i + 1].type !== 'ident') continue;
    if (i > 0 && tokens[i - 1].type === 'punct' && tokens[i - 1].value !== ';' && tokens[i - 1].value !== '}') continue;
    let j = i + 2;
    if (j < tokens.length && tokens[j].value === '<') j = skipAngles(tokens, j, tokens.length, filePath);
    if (j >= tokens.length || tokens[j].value !== '=') continue;
    const semi = advanceToTopLevelSemi(tokens, j + 1, tokens.length, filePath, tokens[i].line);
    aliases.set(tokens[i + 1].value, tokens.slice(j + 1, semi).map((t) => t.value));
    i = semi;
  }
  return aliases;
}

// The script types a declared type admits at its top level: aliases expanded, the insides of <...>, (...), {...}
// and [...] left out (a JavaList<number> is not a number), string, number and boolean literal types counted as
// string, number and boolean, and reading stopped at a top-level "=>" (a function type, whose return is not this type).
function topLevelScriptTypes(typeText, aliases, depth) {
  const out = new Set();
  const words = String(typeText).match(/'[^']*'|"[^"]*"|-?\d+(?:\.\d+)?|[A-Za-z_$][\w$]*|=>|[<>(){}[\]]/g) || [];
  let nest = 0;
  for (let k = 0; k < words.length; k++) {
    const w = words[k];
    if (w === '<' || w === '(' || w === '{' || w === '[') { nest++; continue; }
    if (w === '>' || w === ')' || w === '}' || w === ']') { nest = Math.max(0, nest - 1); continue; }
    if (nest > 0) continue;
    // a function type: what follows its arrow is the function's return, not this type (B-120 review)
    if (w === '=>') { out.add('function'); break; }
    // "string[]" is an array, not text
    if (k + 1 < words.length && words[k + 1] === '[') continue;
    if (/^['"]/.test(w)) { out.add('string'); continue; }
    if (/^-?\d/.test(w)) { out.add('number'); continue; }
    if (w === 'true' || w === 'false') { out.add('boolean'); continue; }
    if (['boolean', 'number', 'string', 'void', 'undefined', 'null', 'any', 'unknown'].includes(w)) { out.add(w); continue; }
    if (aliases.has(w) && depth < 8) {
      for (const t of topLevelScriptTypes(aliases.get(w).join(' '), aliases, depth + 1)) out.add(t);
    }
  }
  return out;
}

function admits(typeText, want, aliases) {
  const got = topLevelScriptTypes(typeText, aliases, 0);
  if (got.has('any') || got.has('unknown')) return true;
  if (want === 'void') return got.has('void') || got.has('undefined');
  return got.has(want);
}

function compareSimpleTypes(dtsIface, javaInfo, dtsFilePath, aliases) {
  const failures = [];
  const loc = `${rel(dtsFilePath)}:${dtsIface.line}`;
  for (const [name, javaSigs] of javaInfo.methods.entries()) {
    const dtsSigs = dtsIface.methods.get(name);
    if (!dtsSigs) continue; // missing-member already says so
    for (const js of javaSigs) {
      for (const jv of js.variants || []) {
        const arity = jv.paramTypes.length;
        const covering = [];
        for (const ds of dtsSigs) {
          if (ds.minArgs <= arity && arity <= ds.maxArgs) for (const dv of ds.variants || []) covering.push(dv);
        }
        if (covering.length === 0) continue; // wrong-arity already says so
        // One declaration must fit the whole Java overload: every simple parameter and the return together, so two
        // wrong overloads of one arity cannot pass on each other's places (B-120 review).
        const wants = jv.paramTypes.map((t) => {
          const w = JAVA_SIMPLE_TYPES.get(t);
          return w && w !== 'void' ? w : null;
        });
        const wantRet = jv.returnType ? JAVA_SIMPLE_TYPES.get(jv.returnType) : null;
        if (!wants.some(Boolean) && !wantRet) continue;
        const misfits = (dv) => {
          const bad = [];
          wants.forEach((w, k) => {
            if (w && !(k < dv.types.length && admits(dv.types[k], w, aliases))) bad.push(`parameter ${k + 1} is Java ${jv.paramTypes[k]} (a script ${w}), declared ${k < dv.types.length ? dv.types[k] : '(none)'}`);
          });
          if (wantRet && !admits(dv.returnType, wantRet, aliases)) bad.push(`returns Java ${jv.returnType} (a script ${wantRet}), declared ${dv.returnType}`);
          return bad;
        };
        const fits = covering.map(misfits);
        if (!fits.some((bad) => bad.length === 0)) {
          const closest = fits.reduce((a, b) => (b.length < a.length ? b : a));
          failures.push({
            code: 'wrong-type',
            message: `${loc}: ${dtsIface.name}.${name} no declaration of ${arity} arg(s) fits the Java overload (${jv.paramTypes.join(', ')}) -> ${jv.returnType}: ${closest.join('; ')}`,
          });
        }
      }
    }
  }
  // Bean properties read their getter's return type.
  for (const [prop, info] of dtsIface.properties.entries()) {
    const getter = javaInfo.beanGetters.get(prop);
    if (!getter) continue;
    const sig = (javaInfo.methods.get(getter) || []).find((m) => m.minArgs === 0);
    const jv = sig && sig.variants && sig.variants[0];
    const want = jv && jv.returnType ? JAVA_SIMPLE_TYPES.get(jv.returnType) : null;
    if (want && !admits(info.type, want, aliases)) {
      failures.push({
        code: 'wrong-type',
        message: `${loc}: ${dtsIface.name}.${prop} reads Java ${jv.returnType} from ${getter}() (a script ${want}), but is declared ${info.type}`,
      });
    }
  }
  return failures;
}

function checkDtsAgainstJava(dtsFilePath, resolveJava, allowOpaque, verbose) {
  if (!fs.existsSync(dtsFilePath)) {
    throw new ToolError(`typings file missing: ${rel(dtsFilePath)}`);
  }
  const dtsSource = fs.readFileSync(dtsFilePath, 'utf8');
  const interfaces = parseDtsFile(dtsSource, dtsFilePath);
  const aliases = parseDtsAliases(dtsSource, dtsFilePath);
  const failures = [];
  const reports = [];
  const byName = new Map();

  for (const iface of interfaces) {
    byName.set(iface.name, iface);
    if (!iface.javaClass) {
      if (!allowOpaque.has(iface.name)) {
        failures.push({
          code: 'unlisted-opaque',
          message: `${rel(dtsFilePath)}:${iface.line}: interface "${iface.name}" has no "// java:" comment and is not in OPAQUE_ALLOW_LIST`,
        });
      }
      continue;
    }
    const { javaFile, classChain } = resolveJava(iface.javaClass, iface.line);
    if (!fs.existsSync(javaFile)) {
      throw new ToolError(`${rel(dtsFilePath)}:${iface.line}: Java source missing for ${iface.javaClass} (${rel(javaFile)})`);
    }
    const javaSource = fs.readFileSync(javaFile, 'utf8');
    const javaInfo = parseJavaClassMembers(javaSource, javaFile, classChain);
    const cmp = compareInterface(iface, javaInfo, dtsFilePath);
    for (const f of compareSimpleTypes(iface, javaInfo, dtsFilePath, aliases)) cmp.failures.push(f);
    for (const f of cmp.failures) failures.push(f);
    const ok = cmp.failures.length === 0;
    const parts = [];
    if (javaInfo.isEventGroup) {
      parts.push(`${cmp.matchedMethods} event(s)`);
    } else {
      parts.push(`${cmp.matchedMethods} method(s) (${cmp.matchedOverloads} overload(s))`);
    }
    if (cmp.matchedFields > 0) parts.push(`${cmp.matchedFields} field(s)`);
    if (cmp.matchedBeans > 0) parts.push(`${cmp.matchedBeans} bean prop(s)`);
    reports.push({
      ok,
      ifaceName: iface.name,
      javaClass: iface.javaClass,
      summary: parts.join(', '),
    });
    if (verbose && ok) {
      console.log(`  ok ${iface.name} <-> ${iface.javaClass}: ${parts.join(', ')}`);
    }
  }

  return { interfaces, byName, failures, reports };
}

// ---------- JS script call scanner ----------

const JS_REGEX_PRECEDING_KEYWORDS = new Set([
  'return', 'typeof', 'in', 'instanceof', 'case', 'throw', 'else', 'do', 'void', 'delete', 'new', 'of',
]);

function canStartRegex(prevToken) {
  if (!prevToken) return true;
  if (prevToken.type === 'ident') return JS_REGEX_PRECEDING_KEYWORDS.has(prevToken.value);
  if (prevToken.type === 'number' || prevToken.type === 'string' || prevToken.type === 'regex') return false;
  if (prevToken.type === 'punct' && (prevToken.value === ')' || prevToken.value === ']')) return false;
  return true;
}

function tokenizeJs(source, filePath) {
  const text = stripBom(source);
  const tokens = [];
  let i = 0;
  let line = 1;
  const n = text.length;

  while (i < n) {
    const ch = text[i];
    if (ch === ' ' || ch === '\t' || ch === '\r' || ch === '\f') {
      i++;
      continue;
    }
    if (ch === '\n') {
      line++;
      i++;
      continue;
    }
    if (ch === '/' && text[i + 1] === '/') {
      i += 2;
      while (i < n && text[i] !== '\n') i++;
      continue;
    }
    if (ch === '/' && text[i + 1] === '*') {
      const startLine = line;
      i += 2;
      let closed = false;
      while (i < n) {
        if (text[i] === '\n') line++;
        if (text[i] === '*' && text[i + 1] === '/') {
          i += 2;
          closed = true;
          break;
        }
        i++;
      }
      if (!closed) throw new ParseError(filePath, startLine, 'unclosed JS block comment');
      continue;
    }
    if (ch === '/' && canStartRegex(tokens.length ? tokens[tokens.length - 1] : null)) {
      const startLine = line;
      i++;
      let inClass = false;
      let closed = false;
      while (i < n && text[i] !== '\n') {
        if (text[i] === '\\') {
          i += 2;
          continue;
        }
        if (text[i] === '[') inClass = true;
        else if (text[i] === ']') inClass = false;
        else if (text[i] === '/' && !inClass) {
          i++;
          while (i < n && /[a-z]/i.test(text[i])) i++;
          closed = true;
          break;
        }
        i++;
      }
      if (!closed) throw new ParseError(filePath, startLine, 'unclosed JS regex literal');
      tokens.push({ type: 'regex', value: '/.../', line: startLine });
      continue;
    }
    if (ch === "'" || ch === '"' || ch === '`') {
      const startLine = line;
      const quote = ch;
      i++;
      let closed = false;
      while (i < n) {
        if (text[i] === '\n') {
          if (quote !== '`') break;
          line++;
        }
        if (text[i] === '\\') {
          i += 2;
          continue;
        }
        if (text[i] === quote) {
          i++;
          closed = true;
          break;
        }
        i++;
      }
      if (!closed) throw new ParseError(filePath, startLine, 'unclosed JS string literal');
      tokens.push({ type: 'string', value: quote + quote, line: startLine });
      continue;
    }
    if (/[A-Za-z_$]/.test(ch)) {
      const start = i;
      i++;
      while (i < n && /[A-Za-z0-9_$]/.test(text[i])) i++;
      tokens.push({ type: 'ident', value: text.slice(start, i), line });
      continue;
    }
    if (/[0-9]/.test(ch)) {
      const start = i;
      i++;
      while (i < n && /[0-9A-Za-z_.]/.test(text[i])) i++;
      tokens.push({ type: 'number', value: text.slice(start, i), line });
      continue;
    }
    tokens.push({ type: 'punct', value: ch, line });
    i++;
  }
  return tokens;
}

function countCallArguments(tokens, openParenIdx, filePath) {
  const startLine = tokens[openParenIdx].line;
  let k = openParenIdx + 1;
  if (k < tokens.length && tokens[k].type === 'punct' && tokens[k].value === ')') {
    return 0;
  }
  let depth = 0;
  let count = 1;
  while (k < tokens.length) {
    const t = tokens[k];
    if (t.type === 'punct') {
      if (t.value === '(' || t.value === '[' || t.value === '{') {
        depth++;
      } else if (t.value === ')' || t.value === ']' || t.value === '}') {
        if (depth === 0 && t.value === ')') return count;
        depth--;
      } else if (t.value === ',' && depth === 0) {
        // Allow trailing comma before ")"
        if (k + 1 < tokens.length && tokens[k + 1].type === 'punct' && tokens[k + 1].value === ')') {
          return count;
        }
        count++;
      }
    }
    k++;
  }
  throw new ParseError(filePath, startLine, 'unclosed "(" in script call');
}

function extractGlobalCalls(source, filePath, objectNames) {
  const tokens = tokenizeJs(source, filePath);
  // Skip global names locally shadowed via `Name = Java.loadClass(...)` (e.g. HeddleApi in C2 test).
  const shadowed = new Set();
  for (let i = 0; i + 4 < tokens.length; i++) {
    if (
      tokens[i].type === 'ident' && objectNames.has(tokens[i].value) &&
      tokens[i + 1].type === 'punct' && tokens[i + 1].value === '=' &&
      tokens[i + 2].type === 'ident' && tokens[i + 2].value === 'Java' &&
      tokens[i + 3].type === 'punct' && tokens[i + 3].value === '.' &&
      tokens[i + 4].type === 'ident' && tokens[i + 4].value === 'loadClass'
    ) {
      shadowed.add(tokens[i].value);
    }
  }
  const calls = [];
  for (let i = 0; i + 3 < tokens.length; i++) {
    const obj = tokens[i];
    if (obj.type !== 'ident' || !objectNames.has(obj.value) || shadowed.has(obj.value)) continue;
    // Ignore property access like "foo.Qualia.bar()"
    if (i > 0 && tokens[i - 1].type === 'punct' && tokens[i - 1].value === '.') continue;
    if (tokens[i + 1].type !== 'punct' || tokens[i + 1].value !== '.') continue;
    if (tokens[i + 2].type !== 'ident') continue;
    if (tokens[i + 3].type !== 'punct' || tokens[i + 3].value !== '(') continue;
    const argCount = countCallArguments(tokens, i + 3, filePath);
    calls.push({
      object: obj.value,
      member: tokens[i + 2].value,
      argCount,
      line: obj.line,
    });
  }
  return calls;
}

function walkJsFiles(dir) {
  if (!fs.existsSync(dir)) {
    throw new ToolError(`scripts folder missing: ${rel(dir)}`);
  }
  const out = [];
  function visit(cur) {
    const entries = fs.readdirSync(cur, { withFileTypes: true }).sort((a, b) => a.name.localeCompare(b.name));
    for (const entry of entries) {
      const full = path.join(cur, entry.name);
      if (entry.isDirectory()) visit(full);
      else if (entry.isFile() && entry.name.toLowerCase().endsWith('.js')) out.push(full);
    }
  }
  visit(dir);
  return out;
}

function walkAllFiles(dir) {
  const out = [];
  function visit(cur) {
    const entries = fs.readdirSync(cur, { withFileTypes: true }).sort((a, b) => a.name.localeCompare(b.name));
    for (const entry of entries) {
      const full = path.join(cur, entry.name);
      if (entry.isDirectory()) visit(full);
      else if (entry.isFile()) out.push(full);
    }
  }
  visit(dir);
  return out;
}

// ---------- Negative fixtures ----------

function runFixtures(verbose) {
  if (!fs.existsSync(FIXTURES_DIR)) {
    throw new ToolError(`fixtures folder missing: ${rel(FIXTURES_DIR)}`);
  }
  const manifestPath = path.join(FIXTURES_DIR, 'manifest.json');
  if (!fs.existsSync(manifestPath)) {
    throw new ToolError(`fixture manifest missing: ${rel(manifestPath)}`);
  }
  let manifest;
  try {
    manifest = JSON.parse(stripBom(fs.readFileSync(manifestPath, 'utf8')));
  } catch (err) {
    throw new ToolError(`invalid JSON in ${rel(manifestPath)}: ${err.message}`);
  }
  if (!manifest || !Array.isArray(manifest.fixtures) || manifest.fixtures.length === 0) {
    throw new ToolError(`${rel(manifestPath)}: missing non-empty "fixtures" array`);
  }

  const failures = [];
  const listedFiles = new Set();
  const seenDirs = new Set();
  let okCount = 0;

  for (const entry of manifest.fixtures) {
    if (!entry || typeof entry !== 'object' || Array.isArray(entry)) {
      throw new ToolError(`${rel(manifestPath)}: every fixture entry must be an object`);
    }
    for (const k of Object.keys(entry)) {
      if (!MANIFEST_ENTRY_KEYS.has(k)) {
        throw new ToolError(`${rel(manifestPath)}: unknown key "${k}" in fixture entry "${entry.dir || '(unnamed)'}"`);
      }
    }
    if (typeof entry.dir !== 'string' || !entry.dir) {
      throw new ToolError(`${rel(manifestPath)}: fixture entry missing string "dir"`);
    }
    if (seenDirs.has(entry.dir)) {
      throw new ToolError(`${rel(manifestPath)}: duplicate fixture entry "${entry.dir}"`);
    }
    seenDirs.add(entry.dir);
    if (typeof entry.java !== 'string' || !entry.java || typeof entry.dts !== 'string' || !entry.dts) {
      throw new ToolError(`${rel(manifestPath)}: fixture "${entry.dir}" must specify "java" and "dts"`);
    }
    if (entry.expectExit !== 1 && entry.expectExit !== 2) {
      throw new ToolError(`${rel(manifestPath)}: fixture "${entry.dir}" must set expectExit to 1 or 2`);
    }
    if (typeof entry.expectCode !== 'string' || !entry.expectCode) {
      throw new ToolError(`${rel(manifestPath)}: fixture "${entry.dir}" missing "expectCode"`);
    }
    if (typeof entry.expectMatch !== 'string' || !entry.expectMatch) {
      throw new ToolError(`${rel(manifestPath)}: fixture "${entry.dir}" missing "expectMatch"`);
    }
    if (typeof entry.expect !== 'string' || !entry.expect) {
      throw new ToolError(`${rel(manifestPath)}: fixture "${entry.dir}" missing "expect"`);
    }

    const fixDir = path.join(FIXTURES_DIR, entry.dir);
    const javaPath = path.join(fixDir, entry.java);
    const dtsPath = path.join(fixDir, entry.dts);
    listedFiles.add(path.resolve(javaPath));
    listedFiles.add(path.resolve(dtsPath));

    const resolveFixtureJava = (fqcn) => {
      const lastDot = fqcn.lastIndexOf('.');
      const classPart = lastDot >= 0 ? fqcn.slice(lastDot + 1) : fqcn;
      return { javaFile: javaPath, classChain: classPart.split('$') };
    };

    if (entry.expectExit === 2) {
      let caught = null;
      try {
        checkDtsAgainstJava(dtsPath, resolveFixtureJava, OPAQUE_ALLOW_LIST, false);
      } catch (err) {
        if (err instanceof ParseError) caught = err;
        else throw err;
      }
      if (!caught) {
        failures.push(`FAIL fixture [${entry.dir}]: expected ParseError (exit 2) matching "${entry.expectMatch}", but check did not throw`);
      } else if (!caught.message.includes(entry.expectMatch)) {
        failures.push(`FAIL fixture [${entry.dir}]: threw ParseError, but message did not contain "${entry.expectMatch}"; got: ${caught.message}`);
      } else {
        okCount++;
        if (verbose) console.log(`  ok fixture [${entry.dir}] refused (exit 2: ${caught.message})`);
      }
    } else {
      let res;
      try {
        res = checkDtsAgainstJava(dtsPath, resolveFixtureJava, OPAQUE_ALLOW_LIST, false);
      } catch (err) {
        failures.push(`FAIL fixture [${entry.dir}]: expected exit 1 (${entry.expectCode}), but threw: ${err.message}`);
        continue;
      }
      if (res.failures.length === 0) {
        failures.push(`FAIL fixture [${entry.dir}]: expected failure [${entry.expectCode}] matching "${entry.expectMatch}", but fixture passed`);
      } else {
        const hit = res.failures.some((f) => f.code === entry.expectCode && f.message.includes(entry.expectMatch));
        if (hit) {
          okCount++;
          if (verbose) console.log(`  ok fixture [${entry.dir}] refused (${entry.expectCode})`);
        } else {
          const got = res.failures.map((f) => `[${f.code}] ${f.message}`).join(' | ');
          failures.push(`FAIL fixture [${entry.dir}]: refused, but not with [${entry.expectCode}] matching "${entry.expectMatch}"; got: ${got}`);
        }
      }
    }
  }

  for (const found of walkAllFiles(FIXTURES_DIR)) {
    const resolved = path.resolve(found);
    if (resolved === path.resolve(manifestPath)) continue;
    if (!listedFiles.has(resolved)) {
      failures.push(`FAIL fixture: unlisted fixture file ${rel(found)} (add it to manifest.json)`);
    }
  }

  return { total: manifest.fixtures.length, okCount, failures };
}

// ---------- Compile check (B-120) ----------
//
// tsc reads the three typings files with the fixture scripts in tools/suite-typings-tsc/ as one program (--strict,
// --checkJs, ES2015 library only, so no DOM names hide a missing declaration). Each fixture script's first line says
// what tsc must answer: "// expect none: ..." (no error at all) or "// expect TS<code>: ..." (at least one error, and
// only that code). An error in a .d.ts file fails the check. The compiler is the pack visualizer's
// (visualizer/node_modules/typescript), found in this folder or, in a task worktree, in the main folder.

function findTsc() {
  const rels = ['visualizer', 'node_modules', 'typescript', 'bin', 'tsc'];
  const tried = [path.join(ROOT, ...rels)];
  try {
    const common = require('child_process').execFileSync('git', ['rev-parse', '--path-format=absolute', '--git-common-dir'], { cwd: ROOT, encoding: 'utf8' }).trim();
    tried.push(path.join(path.dirname(common), ...rels));
  } catch (err) {
    // not a git checkout: only this folder's copy counts
  }
  return { found: tried.find((p) => fs.existsSync(p)) || null, tried };
}

function runCompileCheck(verbose) {
  const failures = [];
  if (!fs.existsSync(TSC_FIXTURES_DIR)) throw new ToolError(`compile fixtures folder missing: ${rel(TSC_FIXTURES_DIR)}`);
  const { found, tried } = findTsc();
  if (!found) {
    failures.push(`FAIL compile: no TypeScript compiler found (looked at ${tried.map(rel).join(', ')}); run npm install in visualizer/, or pass --no-tsc to skip this step knowingly`);
    return { failures, scripts: 0 };
  }
  const expects = new Map(); // absolute path -> 'none' | 'TS1234'
  const declarations = [];
  for (const file of walkAllFiles(TSC_FIXTURES_DIR)) {
    if (file.endsWith('.d.ts')) { declarations.push(file); continue; }
    if (!file.endsWith('.js')) { failures.push(`FAIL compile: ${rel(file)} is neither a .js fixture nor a .d.ts`); continue; }
    const first = stripBom(fs.readFileSync(file, 'utf8')).split(/\r?\n/, 1)[0];
    const m = /^\/\/ expect (none|TS\d+):/.exec(first);
    if (!m) throw new ToolError(`${rel(file)}: first line must be "// expect none: ..." or "// expect TS<code>: ..."`);
    expects.set(path.resolve(file), m[1]);
  }
  if (![...expects.values()].includes('none')) failures.push('FAIL compile: no "// expect none" fixture, so nothing shows the typings accept a real script');
  const typings = TYPING_FILES.map((t) => t.file);
  const args = [found, '--noEmit', '--strict', '--allowJs', '--checkJs', '--target', 'es2015', '--lib', 'es2015', '--types', '', '--pretty', 'false',
    ...typings, ...declarations, ...expects.keys()];
  const run = require('child_process').spawnSync(process.execPath, args, { cwd: ROOT, encoding: 'utf8' });
  if (run.error) throw new ToolError(`could not run tsc (${rel(found)}): ${run.error.message}`);
  const errors = new Map(); // absolute path -> [{ code, text }]
  for (const line of String(run.stdout || '').split(/\r?\n/)) {
    const m = /^(.+?)\((\d+),(\d+)\): error (TS\d+): (.*)$/.exec(line.trim());
    if (!m) continue;
    const file = path.resolve(ROOT, m[1]);
    if (!errors.has(file)) errors.set(file, []);
    errors.get(file).push({ code: m[4], text: `${rel(file)}:${m[2]}: ${m[4]} ${m[5]}` });
  }
  const known = new Set([...typings, ...declarations, ...expects.keys()].map((p) => path.resolve(p)));
  if (run.status !== 0 && errors.size === 0) {
    failures.push(`FAIL compile: tsc exited ${run.status} with no error lines read: ${String(run.stdout || run.stderr).trim().slice(0, 400)}`);
  }
  for (const [file, list] of errors) {
    if (!known.has(file)) failures.push(`FAIL compile: error in a file not in the program: ${list[0].text}`);
    else if (!expects.has(file)) for (const e of list) failures.push(`FAIL compile: the typings do not compile: ${e.text}`);
  }
  for (const [file, want] of expects) {
    const list = errors.get(file) || [];
    if (want === 'none') {
      for (const e of list) failures.push(`FAIL compile: ${rel(file)} must type-check, but: ${e.text}`);
    } else if (!list.some((e) => e.code === want)) {
      failures.push(`FAIL compile: ${rel(file)} must be refused with ${want}, but tsc gave ${list.length ? list.map((e) => e.code).join(', ') : 'no error'}`);
    } else {
      for (const e of list) if (e.code !== want) failures.push(`FAIL compile: ${rel(file)} is refused for another reason too: ${e.text}`);
    }
    if (verbose) console.log(`  compile ${rel(file)}: expect ${want}, got ${list.length ? list.map((e) => e.code).join(', ') : 'none'}`);
  }
  return { failures, scripts: expects.size, tsc: found };
}

// ---------- CLI & main ----------

function parseArgs(argv) {
  let verbose = false;
  let tsc = true;
  const usage = 'node tools/suite-typings.js [--verbose] [--no-tsc] [--help]';
  for (const arg of argv) {
    if (arg === '--verbose') {
      verbose = true;
    } else if (arg === '--no-tsc') {
      tsc = false;
    } else if (arg === '--help' || arg === '-h') {
      console.log(`Usage: ${usage}`);
      process.exit(0);
    } else {
      throw new ToolError(`unknown argument "${arg}" (usage: ${usage})`);
    }
  }
  return { verbose, tsc };
}

// Each mod's KubeJS globals (B-144), from suite/<mod>/typings/globals.json beside its .d.ts:
//   server:        { "<Global>": "<interface in that mod's .d.ts>" }, the globals server scripts see (each must exist)
//   startupClient: the same for globals startup and client scripts may call (any other tracked global there fails)
//   callsChecked:  the server globals whose calls in the test world scripts are checked, each counted (none: a fail)
// A mod whose typings have no globals.json binds no global. A global named by two mods, a key not of these, or an
// interface not declared refuses the run (exit 2).
function loadGlobals(allInterfaces, files = TYPING_FILES) {
  const serverTargets = {};
  const readOnlyTargets = {};
  const checked = [];
  for (const { mod, file } of files) {
    const g = path.join(path.dirname(file), 'globals.json');
    if (!fs.existsSync(g)) continue;
    let j;
    try {
      j = JSON.parse(fs.readFileSync(g, 'utf8'));
    } catch (e) {
      throw new ToolError(`${rel(g)}: not JSON (${e.message})`);
    }
    for (const k of Object.keys(j)) if (!['$comment', 'server', 'startupClient', 'callsChecked'].includes(k)) throw new ToolError(`${rel(g)}: unknown key "${k}"`);
    for (const [part, into] of [['server', serverTargets], ['startupClient', readOnlyTargets]]) {
      for (const [global, ifaceName] of Object.entries(j[part] || {})) {
        if (into[global]) throw new ToolError(`${rel(g)}: the ${part} global "${global}" is bound by another mod too`);
        const iface = allInterfaces.get(`${mod}:${ifaceName}`);
        if (!iface) throw new ToolError(`${rel(g)}: missing expected interface ${ifaceName} for ${part === 'server' ? '' : 'startup/client '}global "${global}" in ${rel(file)}`);
        into[global] = iface;
      }
    }
    for (const name of j.callsChecked || []) {
      if (!(j.server || {})[name]) throw new ToolError(`${rel(g)}: callsChecked names "${name}", which is not one of its server globals`);
      checked.push(name);
    }
  }
  return { serverTargets, readOnlyTargets, checked };
}

function main() {
  const { verbose, tsc } = parseArgs(process.argv.slice(2));
  const failures = [];
  const allInterfaces = new Map();

  // 1-3. Check each mod's .d.ts against its mapped Java classes.
  for (const { mod, file } of TYPING_FILES) {
    const res = checkDtsAgainstJava(file, resolveSuiteJavaClass, OPAQUE_ALLOW_LIST, verbose);
    for (const [name, iface] of res.byName.entries()) {
      allInterfaces.set(`${mod}:${name}`, iface);
    }
    for (const r of res.reports) {
      const status = r.ok ? 'OK  ' : 'FAIL';
      console.log(`${status} ${r.ifaceName.padEnd(28)} <-> ${r.javaClass.padEnd(56)} ${r.summary}`);
    }
    for (const f of res.failures) {
      failures.push(`FAIL typing [${f.code}] ${f.message}`);
    }
  }

  // 4. Check real KubeJS test world, startup and client scripts against the declared bindings: each mod's globals
  // from its own suite/<mod>/typings/globals.json (B-144), so a new mod's globals need no table here.
  const { serverTargets, readOnlyTargets, checked } = loadGlobals(allInterfaces);
  // Server scripts: the counted server globals. Startup and client scripts: those and the startup/client ones, so a
  // server-only global called there fails (a review of 7df26d13: one tracked set for both sent a startup/client global
  // into the server check with no server interface).
  const serverTracked = new Set(checked);
  const trackedObjects = new Set([...checked, ...Object.keys(readOnlyTargets)]);
  const callCounts = {};
  for (const name of checked) callCounts[`${name} (server)`] = 0;
  for (const name of Object.keys(readOnlyTargets)) callCounts[`${name} (startup/client)`] = 0;

  function verifyCall(filePath, call, iface, bucketName) {
    callCounts[bucketName]++;
    const sigs = iface.methods.get(call.member);
    if (!sigs) {
      failures.push(`FAIL script ${rel(filePath)}:${call.line}: ${call.object}.${call.member}(...) is not declared on ${iface.name}`);
      return;
    }
    const ok = sigs.some((s) => s.minArgs <= call.argCount && call.argCount <= s.maxArgs);
    if (!ok) {
      const allowed = sigs.map((s) => formatArity(s.minArgs, s.maxArgs)).join(', ');
      failures.push(`FAIL script ${rel(filePath)}:${call.line}: ${call.object}.${call.member}(...) called with ${call.argCount} arg(s), expected ${allowed} on ${iface.name}`);
    } else if (verbose) {
      console.log(`  ok call ${rel(filePath)}:${call.line} ${call.object}.${call.member}(${call.argCount} arg(s))`);
    }
  }

  for (const dir of SCRIPT_DIRS.server) {
    for (const file of walkJsFiles(dir)) {
      const calls = extractGlobalCalls(fs.readFileSync(file, 'utf8'), file, serverTracked);
      for (const call of calls) {
        verifyCall(file, call, serverTargets[call.object], `${call.object} (server)`);
      }
    }
  }

  for (const dir of SCRIPT_DIRS.readOnly) {
    for (const file of walkJsFiles(dir)) {
      const calls = extractGlobalCalls(fs.readFileSync(file, 'utf8'), file, trackedObjects);
      for (const call of calls) {
        if (!readOnlyTargets[call.object]) {
          failures.push(`FAIL script ${rel(file)}:${call.line}: ${call.object}.${call.member}(...) is server-only and not available in startup/client scripts`);
          continue;
        }
        verifyCall(file, call, readOnlyTargets[call.object], `${call.object} (startup/client)`);
      }
    }
  }

  const countParts = [];
  for (const [label, count] of Object.entries(callCounts)) {
    countParts.push(`${label}: ${count}`);
    if (count === 0) {
      failures.push(`FAIL script coverage: checked 0 calls for declared object "${label}"`);
    }
  }
  console.log(`Script calls checked: ${countParts.join(', ')}.`);

  // 5. Run negative fixtures.
  const fix = runFixtures(verbose);
  for (const f of fix.failures) failures.push(f);
  console.log(`Fixtures refused: ${fix.okCount}/${fix.total}.`);

  // 6. Compile the typings with the fixture scripts (B-120).
  if (tsc) {
    const comp = runCompileCheck(verbose);
    for (const f of comp.failures) failures.push(f);
    if (comp.tsc) console.log(`Compile check: ${comp.scripts} fixture script(s) with ${rel(comp.tsc)}, ${comp.failures.length} problem(s).`);
  } else {
    console.log('Compile check: SKIPPED (--no-tsc): the typings were not compiled.');
  }

  if (failures.length > 0) {
    console.error('');
    for (const line of failures) console.error(line);
    process.exit(1);
  }
}

try {
  main();
} catch (err) {
  if (err instanceof ParseError) {
    console.error(`PARSE ERROR: ${err.message}`);
    process.exit(2);
  }
  if (err instanceof ToolError) {
    console.error(`TOOL ERROR: ${err.message}`);
    process.exit(2);
  }
  console.error(`ERROR: ${err && err.stack ? err.stack : err}`);
  process.exit(2);
}
