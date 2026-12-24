// Reads a Java class file down to what each method calls, for tools/hot-paths.js. tools/mixin-targets.js reads names and
// annotations only; this one also reads the instructions: calls, fields, new objects, locks, lambdas and loops.
//
//   parse(buf) -> { name, superName, interfaces, access, annotations, methods }
//   method     -> { name, desc, access, annotations, ins, loops, throttle }
//   ins        -> [{ op, pc, depth, ... }] in order, only the kinds below; depth = how many loops the instruction is in
//     call     { owner, name, desc, virtual }     invokevirtual/special/static/interface
//     lambda   { iface, name, desc, handle }      invokedynamic with a method handle (a lambda or method reference)
//     concat   {}                                 invokedynamic that joins strings
//     get, put { owner, name, desc, static }      a field
//     new      { type }                           an object or array
//     class    { type }                           a class constant (X.class)
//     string   { text }
//     lock     {}                                 a synchronized block
// Instructions in a catch block, and those that build an exception to throw, are left out: they run when something fails.
'use strict';

// Instruction lengths by opcode; 0 = tableswitch, lookupswitch and wide, worked out where they stand.
const LEN = new Uint8Array(256).fill(1);
for (const o of [0x10, 0x12, 0x15, 0x16, 0x17, 0x18, 0x19, 0x36, 0x37, 0x38, 0x39, 0x3a, 0xa9, 0xbc]) LEN[o] = 2;
for (const o of [0x11, 0x13, 0x14, 0x84, 0xb2, 0xb3, 0xb4, 0xb5, 0xb6, 0xb7, 0xb8, 0xbb, 0xbd, 0xc0, 0xc1, 0xc6, 0xc7]) LEN[o] = 3;
for (let o = 0x99; o <= 0xa8; o++) LEN[o] = 3;
for (const o of [0xb9, 0xba, 0xc8, 0xc9]) LEN[o] = 5;
LEN[0xc5] = 4;
for (const o of [0xaa, 0xab, 0xc4]) LEN[o] = 0;

const isBranch = (o) => (o >= 0x99 && o <= 0xa7) || o === 0xc6 || o === 0xc7;

function parse(buf) {
  if (buf.length < 10 || buf.readUInt32BE(0) !== 0xcafebabe) throw new Error('not a class file');
  const count = buf.readUInt16BE(8);
  const at = new Int32Array(count);
  let p = 10;
  for (let i = 1; i < count; i++) {
    at[i] = p;
    const tag = buf[p];
    if (tag === 1) p += 3 + buf.readUInt16BE(p + 1);
    else if (tag === 7 || tag === 8 || tag === 16 || tag === 19 || tag === 20) p += 3;
    else if (tag === 5 || tag === 6) { p += 9; i++; }
    else if (tag === 15) p += 4;
    else if ([3, 4, 9, 10, 11, 12, 17, 18].includes(tag)) p += 5;
    else throw new Error(`unknown constant pool tag ${tag} at entry ${i}`);
  }
  const texts = new Array(count);
  const utf = (i) => (texts[i] !== undefined ? texts[i] : (texts[i] = buf.toString('utf8', at[i] + 3, at[i] + 3 + buf.readUInt16BE(at[i] + 1))));
  const u2 = (o) => buf.readUInt16BE(o);
  const cls = (i) => (i === 0 ? null : utf(u2(at[i] + 1)));
  const nameType = (i) => ({ name: utf(u2(at[i] + 1)), desc: utf(u2(at[i] + 3)) });
  const member = (i) => ({ owner: cls(u2(at[i] + 1)), ...nameType(u2(at[i] + 3)) });
  let bootstraps = [];

  function elementValue() {
    const tag = String.fromCharCode(buf[p]);
    p += 1;
    if (tag === 'e') { p += 4; return utf(u2(p - 2)); }
    if (tag === '@') return annotation();
    if (tag === '[') { const n = u2(p); p += 2; const out = []; for (let i = 0; i < n; i++) out.push(elementValue()); return out; }
    p += 2;
    if (tag === 's') return utf(u2(p - 2));
    if (tag === 'c') return { type: utf(u2(p - 2)).replace(/^L|;$/g, '') };
    const c = at[u2(p - 2)];
    return tag === 'I' || tag === 'Z' ? buf.readInt32BE(c + 1) : null;
  }
  function annotation() {
    const type = utf(u2(p)), n = u2(p + 2), values = {};
    p += 4;
    for (let i = 0; i < n; i++) { const key = utf(u2(p)); p += 2; values[key] = elementValue(); }
    return { type: type.replace(/^L|;$/g, ''), values };
  }
  function attributes(onOther) {
    const annotations = [], n = u2(p);
    p += 2;
    for (let i = 0; i < n; i++) {
      const name = utf(u2(p)), end = p + 6 + buf.readUInt32BE(p + 2);
      p += 6;
      if (name === 'RuntimeInvisibleAnnotations' || name === 'RuntimeVisibleAnnotations') {
        const na = u2(p);
        p += 2;
        for (let k = 0; k < na; k++) annotations.push(annotation());
      } else if (onOther) onOther(name, p);
      p = end;
    }
    return annotations;
  }

  const access = u2(p), name = cls(u2(p + 2)), superName = cls(u2(p + 4)), interfaces = [];
  p += 6;
  for (let n = u2(p), i = 0; i < n; i++) interfaces.push(cls(u2(p + 2 + 2 * i)));
  p += 2 + 2 * interfaces.length;
  const members = (withCode) => {
    const out = [], n = u2(p);
    p += 2;
    for (let i = 0; i < n; i++) {
      const m = { access: u2(p), name: utf(u2(p + 2)), desc: utf(u2(p + 4)), code: 0 };
      p += 6;
      m.annotations = attributes((attr, start) => { if (withCode && attr === 'Code') m.code = start; });
      out.push(m);
    }
    return out;
  };
  members(false);
  const methods = members(true);
  const annotations = attributes((attr, start) => {
    if (attr !== 'BootstrapMethods') return;
    let q = start + 2;
    for (let n = u2(start), i = 0; i < n; i++) {
      const args = [];
      for (let k = 0, na = u2(q + 2); k < na; k++) args.push(u2(q + 4 + 2 * k));
      bootstraps.push({ handle: u2(q), args });
      q += 4 + 2 * args.length;
    }
  });
  for (const m of methods) { Object.assign(m, m.code ? code(m.code) : { ins: [], loops: 0, throttle: false }); delete m.code; }
  return { name, superName, interfaces, access, annotations, methods };

  function code(start) {
    const base = start + 8, end = base + buf.readUInt32BE(start + 4), back = [], ends = [];
    let ins = [];
    let throttle = false, rem = -9, k = 0;
    for (let o = base; o < end; k++) {
      const op = buf[o], pc = o - base;
      let len = LEN[op];
      if (op === 0xaa) { const a = o + 4 - (pc & 3); len = a + 12 + 4 * (buf.readInt32BE(a + 8) - buf.readInt32BE(a + 4) + 1) - o; }
      else if (op === 0xab) { const a = o + 4 - (pc & 3); len = a + 8 + 8 * buf.readInt32BE(a + 4) - o; }
      else if (op === 0xc4) len = buf[o + 1] === 0x84 ? 6 : 4;
      if (isBranch(op)) { const to = pc + buf.readInt16BE(o + 1); if (to <= pc) back.push([to, pc]); }
      else if (op === 0xc8) { const to = pc + buf.readInt32BE(o + 1); if (to <= pc) back.push([to, pc]); }
      // "every n ticks": a remainder (or a bit mask) tested against zero, or compared, within the next few instructions
      if (op === 0x70 || op === 0x71) rem = k;
      if (k - rem <= 3 && ((op >= 0x99 && op <= 0xa4))) throttle = true;
      if (op === 0x12 || op === 0x13) {
        const c = op === 0x12 ? buf[o + 1] : u2(o + 1), tag = buf[at[c]];
        if (tag === 7) ins.push({ op: 'class', pc, type: cls(c) });
        else if (tag === 8) ins.push({ op: 'string', pc, text: utf(u2(at[c] + 1)) });
      } else if (op >= 0xb2 && op <= 0xb5) ins.push({ op: op & 1 ? 'put' : 'get', pc, static: op < 0xb4, ...member(u2(o + 1)) });
      else if (op >= 0xb6 && op <= 0xb9) ins.push({ op: 'call', pc, virtual: op === 0xb6 || op === 0xb9, ...member(u2(o + 1)) });
      else if (op === 0xba) {
        const c = at[u2(o + 1)], nt = nameType(u2(c + 3)), bs = bootstraps[u2(c + 1)];
        const h = bs && bs.args.find((a) => buf[at[a]] === 15);
        if (h) ins.push({ op: 'lambda', pc, name: nt.name, desc: nt.desc, iface: nt.desc.replace(/^.*\)L?|;$/g, ''), handle: member(u2(at[h] + 2)) });
        else if (/^makeConcat/.test(nt.name)) ins.push({ op: 'concat', pc });
      } else if (op === 0xbb || op === 0xbd || op === 0xc5) ins.push({ op: 'new', pc, type: cls(u2(o + 1)), array: op !== 0xbb });
      else if (op === 0xbc) ins.push({ op: 'new', pc, type: '[primitive', array: true });
      else if (op === 0xc2) ins.push({ op: 'lock', pc });
      if (op === 0xa7 || op === 0xc8 || (op >= 0xac && op <= 0xb1) || op === 0xbf) ends.push([pc, op]);
      o += len;
    }
    // Left out: from each catch (not a finally) to the next jump or return, and from `new SomeException` to its throw.
    const failed = [];
    for (let i = 0, n = u2(end); i < n; i++) { const h = u2(end + 6 + 8 * i); if (u2(end + 8 + 8 * i)) { const e = ends.find(([q]) => q >= h); if (e) failed.push([h, e[0]]); } }
    for (const i of ins) if (i.op === 'new' && !i.array && /(Exception|Error|Throwable|CrashReport)$/.test(i.type)) { const e = ends.find(([q]) => q >= i.pc); if (e && e[1] === 0xbf) failed.push([i.pc, e[0]]); }
    if (failed.length) ins = ins.filter((i) => !failed.some(([a, b]) => i.pc >= a && i.pc <= b));
    // One loop per jump target: a loop with several `continue`s jumps back to the same place more than once.
    const loops = new Map();
    for (const [to, from] of back) loops.set(to, Math.max(from, loops.get(to) || 0));
    for (const i of ins) { i.depth = 0; for (const [to, from] of loops) if (i.pc >= to && i.pc <= from) i.depth++; }
    return { ins, loops: loops.size, throttle };
  }
}

/** Only the name, super class and interfaces: enough to know what a class is, and about five times as quick. */
function parseHead(buf) {
  if (buf.length < 10 || buf.readUInt32BE(0) !== 0xcafebabe) throw new Error('not a class file');
  const count = buf.readUInt16BE(8), at = new Int32Array(count);
  let p = 10;
  for (let i = 1; i < count; i++) {
    at[i] = p;
    const tag = buf[p];
    if (tag === 1) p += 3 + buf.readUInt16BE(p + 1);
    else if (tag === 7 || tag === 8 || tag === 16 || tag === 19 || tag === 20) p += 3;
    else if (tag === 5 || tag === 6) { p += 9; i++; } else if (tag === 15) p += 4; else p += 5;
  }
  const cls = (i) => { if (!i) return null; const a = at[buf.readUInt16BE(at[i] + 1)]; return buf.toString('utf8', a + 3, a + 3 + buf.readUInt16BE(a + 1)); };
  const interfaces = [];
  for (let n = buf.readUInt16BE(p + 6), i = 0; i < n; i++) interfaces.push(cls(buf.readUInt16BE(p + 8 + 2 * i)));
  return { name: cls(buf.readUInt16BE(p + 2)), superName: cls(buf.readUInt16BE(p + 4)), interfaces };
}

module.exports = { parse, parseHead };
