// The suite's mixin target check (B-114, row B1 of the phase 1 review round; reference/research/
// 2026-12-04-phase1-review-fable.md, finding 9). Qualia's mixins are written to fail silent ("required": false,
// "defaultRequire": 0), so a mistyped or drifted target compiles, builds, passes the other rules and both headless
// runs, and does nothing in game. This reads each mixin class's annotations from the built class file (Mixin's are
// kept in RuntimeInvisibleAnnotations) and requires that what they name exists in NeoForge's patched game classes
// (the merged jar the build already has in suite/heddle/build/moddev/artifacts):
//   - the @Mixin class (value = classes, or targets = names);
//   - each injector's method selectors (method = "name" or "name(desc)ret"), on the target class itself;
//   - each @At(target = "Lowner;name(desc)ret" or "Lowner;name:Ltype;"), on the owner or a class or interface it
//     extends (a method declared on a superclass is found there, as getTextureLocation on EntityRenderer). The game's
//     code also calls NeoForge's event bus, a library in a jar of its own: Heddle's build lays the one it resolved into
//     suite/heddle/build/called-libraries, and only an @At target is looked up there. No mixin can go into a library.
// Used by tools/suite.js check; proved by its mutants (a mistyped @At target and a mistyped method).
'use strict';
const fs = require('fs');
const path = require('path');
const jar = require('./jar.js');

// ---------- class files ----------

/** Parses a class file: its name, super class, interfaces, methods, fields, and the annotations on it and its methods. */
function parseClass(buf) {
  if (buf.length < 10 || buf.readUInt32BE(0) !== 0xcafebabe) throw new Error('not a class file');
  const count = buf.readUInt16BE(8);
  const cp = new Array(count);
  let p = 10;
  for (let i = 1; i < count; i++) {
    const tag = buf[p];
    if (tag === 1) {
      const len = buf.readUInt16BE(p + 1);
      cp[i] = { tag, text: buf.toString('utf8', p + 3, p + 3 + len) };
      p += 3 + len;
    } else if (tag === 7 || tag === 8 || tag === 16 || tag === 19 || tag === 20) {
      cp[i] = { tag, ref: buf.readUInt16BE(p + 1) };
      p += 3;
    } else if (tag === 3 || tag === 4) {
      cp[i] = { tag, value: tag === 3 ? buf.readInt32BE(p + 1) : buf.readFloatBE(p + 1) };
      p += 5;
    } else if (tag === 5 || tag === 6) {
      cp[i] = { tag, value: tag === 5 ? buf.readBigInt64BE(p + 1) : buf.readDoubleBE(p + 1) };
      p += 9;
      i++;
    } else if ([9, 10, 11, 12, 17, 18].includes(tag)) {
      cp[i] = { tag, ref: buf.readUInt16BE(p + 1), second: buf.readUInt16BE(p + 3) };
      p += 5;
    } else if (tag === 15) {
      cp[i] = { tag };
      p += 4;
    } else throw new Error(`unknown constant pool tag ${tag} at entry ${i}`);
  }
  const utf = (i) => (cp[i] && cp[i].tag === 1 ? cp[i].text : null);
  const cls = (i) => (i === 0 ? null : utf(cp[i].ref));
  // a field or method another class's code names: its owner, name and descriptor, and which of the two it is
  const member = (i) => {
    const c = cp[i];
    if (!c || ![9, 10, 11].includes(c.tag)) return null;
    const nat = cp[c.second];
    return { owner: cls(c.ref), name: utf(nat.ref), descriptor: utf(nat.second), kind: c.tag === 9 ? 'field' : 'method' };
  };
  p += 2; // access
  const name = cls(buf.readUInt16BE(p));
  const superName = cls(buf.readUInt16BE(p + 2));
  p += 4;
  const interfaces = [];
  const ni = buf.readUInt16BE(p);
  p += 2;
  for (let i = 0; i < ni; i++, p += 2) interfaces.push(cls(buf.readUInt16BE(p)));

  function elementValue() {
    const tag = String.fromCharCode(buf[p]);
    p += 1;
    if ('BCDFIJSZ'.includes(tag)) {
      const v = cp[buf.readUInt16BE(p)];
      p += 2;
      return v ? v.value : null;
    }
    if (tag === 's') {
      const v = utf(buf.readUInt16BE(p));
      p += 2;
      return v;
    }
    if (tag === 'e') {
      const v = { enum: utf(buf.readUInt16BE(p)), value: utf(buf.readUInt16BE(p + 2)) };
      p += 4;
      return v;
    }
    if (tag === 'c') {
      const v = { classDescriptor: utf(buf.readUInt16BE(p)) };
      p += 2;
      return v;
    }
    if (tag === '@') return annotation();
    if (tag === '[') {
      const n = buf.readUInt16BE(p);
      p += 2;
      const out = [];
      for (let i = 0; i < n; i++) out.push(elementValue());
      return out;
    }
    throw new Error(`unknown annotation element tag ${tag}`);
  }
  function annotation() {
    const type = utf(buf.readUInt16BE(p));
    const n = buf.readUInt16BE(p + 2);
    p += 4;
    const values = {};
    for (let i = 0; i < n; i++) {
      const key = utf(buf.readUInt16BE(p));
      p += 2;
      values[key] = elementValue();
    }
    return { type, values };
  }
  function attributes() {
    const out = { annotations: [] };
    const n = buf.readUInt16BE(p);
    p += 2;
    for (let i = 0; i < n; i++) {
      const attr = utf(buf.readUInt16BE(p));
      const len = buf.readUInt32BE(p + 2);
      const end = p + 6 + len;
      if (attr === 'RuntimeInvisibleAnnotations' || attr === 'RuntimeVisibleAnnotations') {
        p += 6;
        const na = buf.readUInt16BE(p);
        p += 2;
        for (let k = 0; k < na; k++) out.annotations.push(annotation());
      } else if (attr === 'Code') {
        const at = p + 14;
        out.code = [at, at + buf.readUInt32BE(p + 10)];
      }
      p = end;
    }
    return out;
  }
  function members() {
    const out = [];
    const n = buf.readUInt16BE(p);
    p += 2;
    for (let i = 0; i < n; i++) {
      const memberName = utf(buf.readUInt16BE(p + 2));
      const descriptor = utf(buf.readUInt16BE(p + 4));
      p += 6;
      const { annotations: on, code } = attributes();
      // calls(): every method the code calls, in order; read only when asked
      out.push({ name: memberName, descriptor, annotations: on, calls: () => (code ? instructions(buf, code[0], code[1]).filter((q) => buf[q] >= 0xb6 && buf[q] <= 0xb9).map((q) => member(buf.readUInt16BE(q + 1))) : []) });
    }
    return out;
  }
  const fields = members();
  const methods = members();
  const annotations = attributes().annotations;
  // refs: every field and method its code names anywhere; classes: every class; dynamic: whether it makes a lambda or joins strings
  const refs = cp.map((c, i) => member(i)).filter(Boolean);
  return { name, superName, interfaces, fields, methods, annotations, refs, classes: cp.filter((c) => c && c.tag === 7).map((c) => utf(c.ref)), dynamic: cp.some((c) => c && (c.tag === 17 || c.tag === 18)) };
}

/** The offsets of a method's instructions, from its Code attribute's first byte to its last (JVMS chapter 6). */
function instructions(buf, start, end) {
  const out = [];
  let p = start;
  while (p < end) {
    const op = buf[p];
    out.push(p);
    if (op === 0xaa || op === 0xab) { // the two switches: padded to 4 bytes from the method's start
      const q = p + 4 - ((p - start) % 4);
      p = op === 0xaa ? q + 12 + 4 * (buf.readInt32BE(q + 8) - buf.readInt32BE(q + 4) + 1) : q + 8 + 8 * buf.readInt32BE(q + 4);
    } else if (op === 0xc4) p += buf[p + 1] === 0x84 ? 6 : 4; // wide
    else if (op === 0xb9 || op === 0xba || op === 0xc8 || op === 0xc9) p += 5;
    else if (op === 0xc5) p += 4;
    else if (op === 0x11 || op === 0x13 || op === 0x14 || op === 0x84 || (op >= 0x99 && op <= 0xa8) || (op >= 0xb2 && op <= 0xb8) || [0xbb, 0xbd, 0xc0, 0xc1, 0xc6, 0xc7].includes(op)) p += 3;
    else if (op === 0x10 || op === 0x12 || (op >= 0x15 && op <= 0x19) || (op >= 0x36 && op <= 0x3a) || op === 0xa9 || op === 0xbc) p += 2;
    else if (op <= 0xc3) p += 1;
    else throw new Error(`unknown instruction 0x${op.toString(16)}`);
  }
  if (p !== end) throw new Error('the instructions do not end with the method');
  return out;
}

// ---------- the game's classes ----------

/**
 * The jar of NeoForge's patched game classes the build made, or null: the merged one (classes and sources), or,
 * where the environment has CI=true, neoforge-<version>.jar. ModDevGradle doesn't recompile the game there, so it
 * makes no merged jar; the patched classes are in that one.
 */
function findMergedJar(suiteDir) {
  const dir = path.join(suiteDir, 'heddle', 'build', 'moddev', 'artifacts');
  if (!fs.existsSync(dir)) return null;
  const names = fs.readdirSync(dir);
  const f = names.find((n) => /^neoforge-.*-merged\.jar$/.test(n)) || names.find((n) => /^neoforge-[0-9.]+(-beta)?\.jar$/.test(n));
  return f ? path.join(dir, f) : null;
}

/** A lookup of the classes in the libraries that the game's code calls, as the build resolved them. It knows none if the build laid none there. */
function libraryClasses(suiteDir) {
  const dir = path.join(suiteDir, 'heddle', 'build', 'called-libraries');
  const lookups = fs.existsSync(dir) ? fs.readdirSync(dir).filter((n) => n.endsWith('.jar')).map((n) => gameClasses(path.join(dir, n))) : [];
  return (name) => lookups.reduce((found, lookup) => found || lookup(name), null);
}

/** A lookup of a jar's classes, such as the game's, by internal name, parsed on first ask. */
function gameClasses(mergedJar) {
  const buf = fs.readFileSync(mergedJar);
  const byName = new Map();
  for (const e of jar.readEntries(buf)) if (e.name.endsWith('.class')) byName.set(e.name.slice(0, -6), e);
  const parsed = new Map();
  return (name) => {
    if (parsed.has(name)) return parsed.get(name);
    const e = byName.get(name);
    const c = e ? parseClass(jar.readEntry(buf, e)) : null;
    parsed.set(name, c);
    return c;
  };
}

/** Whether a method by this name (and descriptor, when given) is declared on the class, its super classes or interfaces. */
function hasMember(classes, owner, memberName, descriptor, kind, inherited) {
  const seen = new Set();
  const queue = [owner];
  while (queue.length) {
    const n = queue.shift();
    if (!n || seen.has(n)) continue;
    seen.add(n);
    const c = classes(n);
    if (!c) continue;
    const list = kind === 'field' ? c.fields : c.methods;
    if (list.some((m) => m.name === memberName && (!descriptor || m.descriptor === descriptor))) return true;
    if (!inherited) return false;
    queue.push(c.superName, ...c.interfaces);
  }
  return false;
}

// ---------- the check ----------

const MIXIN = 'Lorg/spongepowered/asm/mixin/Mixin;';
const AT = 'Lorg/spongepowered/asm/mixin/injection/At;';
const INJECTOR_PREFIXES = ['Lorg/spongepowered/asm/mixin/injection/', 'Lcom/llamalad7/mixinextras/injector/'];
const asList = (v) => (v === undefined || v === null ? [] : Array.isArray(v) ? v : [v]);

/** Splits a method selector "name" or "name(desc)ret" into its name and descriptor (null when not given). */
function splitMethod(sel) {
  const i = sel.indexOf('(');
  return i < 0 ? { name: sel, descriptor: null } : { name: sel.slice(0, i), descriptor: sel.slice(i) };
}

/** Splits an @At target "Lowner;name(desc)ret" or "Lowner;name:Ltype;" into owner, name, descriptor and kind; null if it is no member reference. */
function splitTarget(t) {
  const m = /^L([^;]+);([^(:]+)(.*)$/.exec(t);
  if (!m) return null;
  if (m[3].startsWith(':')) return { owner: m[1], name: m[2], descriptor: m[3].slice(1), kind: 'field' };
  return { owner: m[1], name: m[2], descriptor: m[3] || null, kind: 'method' };
}

/**
 * The problems of one mixin class file against the game's classes: each named class, method selector and @At target
 * that does not exist. A class with no @Mixin gives none. Only an @At target may also be a library's (libraryClasses).
 */
function mixinTargetProblems(entryName, buf, classes, libraries = () => null) {
  const c = parseClass(buf);
  const mixin = c.annotations.find((a) => a.type === MIXIN);
  if (!mixin) return [];
  const called = (name) => classes(name) || libraries(name);
  const out = [];
  const targets = [];
  for (const v of asList(mixin.values.value)) if (v && v.classDescriptor) targets.push(v.classDescriptor.replace(/^L|;$/g, ''));
  for (const v of asList(mixin.values.targets)) if (typeof v === 'string') targets.push(v.replace(/\./g, '/'));
  for (const t of targets) if (!classes(t)) out.push(`${entryName}: @Mixin names ${t}, which is not a class of the game NeoForge patched`);
  for (const m of c.methods) {
    for (const a of m.annotations) {
      if (!INJECTOR_PREFIXES.some((p) => a.type.startsWith(p)) || a.type === AT) continue;
      for (const sel of asList(a.values.method)) {
        if (typeof sel !== 'string') continue;
        const { name, descriptor } = splitMethod(sel);
        const found = targets.some((t) => classes(t) && hasMember(classes, t, name, descriptor, 'method', false));
        if (!found) out.push(`${entryName}: ${m.name} selects method "${sel}", which ${targets.join(', ')} does not declare`);
      }
      for (const at of asList(a.values.at)) {
        if (!at || at.type !== AT || typeof at.values.target !== 'string') continue;
        const t = splitTarget(at.values.target);
        if (!t) continue;
        if (!called(t.owner)) out.push(`${entryName}: ${m.name}'s @At target names ${t.owner}, which is not a class of the game or of a library its build laid into suite/heddle/build/called-libraries`);
        else if (!hasMember(called, t.owner, t.name, t.descriptor, t.kind, true)) out.push(`${entryName}: ${m.name}'s @At target "${at.values.target}" names a ${t.kind} that ${t.owner} and its super classes do not have`);
      }
    }
  }
  return out;
}

module.exports = { parseClass, findMergedJar, gameClasses, libraryClasses, hasMember, mixinTargetProblems, splitTarget, splitMethod };
