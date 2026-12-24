// Reads a Java class file: its names, its strings and, for each method, the order
// in which strings are loaded, fields are read and methods are called. That is
// enough to say "this text goes into Component.translatable" without javap, which
// takes a second per class and the pack has 70,000 of them.
//
//   const { readClass } = require('./class-steps');
//   readClass(buffer) -> { name, superName, strings, refs, methods() }
//
// `strings` are the constants the code can load, with a text built from parts
// ("textures/" + name + ".png") as one text holding PART where a part goes.
// `methods()` reads the code itself, so call it only where the strings or the
// names in `refs` say there is something to find.

// What stands where javac leaves room for a part of a built text.
const PART = String.fromCharCode(1);

// How many bytes follow each opcode. -1: worked out by hand (switches and wide).
const OPERANDS = new Int8Array(256);
const set = (from, to, n) => { for (let i = from; i <= to; i++) OPERANDS[i] = n; };
set(0x10, 0x10, 1); set(0x11, 0x11, 2); set(0x12, 0x12, 1); set(0x13, 0x14, 2);
set(0x15, 0x19, 1); set(0x36, 0x3a, 1); set(0x84, 0x84, 2); set(0x99, 0xa8, 2);
set(0xa9, 0xa9, 1); set(0xaa, 0xab, -1); set(0xb2, 0xb8, 2); set(0xb9, 0xba, 4);
set(0xbb, 0xbb, 2); set(0xbc, 0xbc, 1); set(0xbd, 0xbd, 2); set(0xc0, 0xc1, 2);
set(0xc4, 0xc4, -1); set(0xc5, 0xc5, 3); set(0xc6, 0xc7, 2); set(0xc8, 0xc9, 4);

function readClass(buf) {
  if (buf.length < 10 || buf.readUInt32BE(0) !== 0xcafebabe) throw new Error('not a class file');
  const count = buf.readUInt16BE(8);
  const tag = new Uint8Array(count);
  const at = new Int32Array(count);
  let p = 10;
  for (let i = 1; i < count; i++) {
    const t = buf[p];
    tag[i] = t;
    at[i] = p + 1;
    if (t === 1) p += 3 + buf.readUInt16BE(p + 1);
    else if (t === 3 || t === 4 || t === 9 || t === 10 || t === 11 || t === 12 || t === 17 || t === 18) p += 5;
    else if (t === 5 || t === 6) { p += 9; i++; }
    else if (t === 7 || t === 8 || t === 16 || t === 19 || t === 20) p += 3;
    else if (t === 15) p += 4;
    else throw new Error(`unknown constant ${t}`);
  }
  const u16 = (o) => buf.readUInt16BE(o);
  const cache = new Array(count);
  const text = (i) => {
    if (cache[i] === undefined) cache[i] = buf.toString('utf8', at[i] + 2, at[i] + 2 + u16(at[i]));
    return cache[i];
  };
  const className = (i) => (i ? text(u16(at[i])) : '');
  const pair = (i) => { const n = u16(at[i] + 2); return { name: text(u16(at[n])), desc: text(u16(at[n] + 2)) }; };
  const ref = (i) => ({ owner: className(u16(at[i])), ...pair(i) });

  const bodyStart = p;
  const name = className(u16(p + 2));
  const superName = className(u16(p + 4));

  // The end of the file holds the bootstrap methods, where the recipe of a built text is kept.
  const skipMembers = (o, each) => {
    const n = u16(o);
    o += 2;
    for (let i = 0; i < n; i++) {
      const member = { name: u16(o + 2), desc: u16(o + 4), code: 0 };
      let attrs = u16(o + 6);
      o += 8;
      for (; attrs > 0; attrs--) {
        if (each && text(u16(o)) === 'Code') member.code = o + 6;
        o += 6 + buf.readUInt32BE(o + 2);
      }
      if (each) each(member);
    }
    return o;
  };
  let recipes = null;
  const members = [];
  const readTail = () => {
    if (recipes) return;
    recipes = [];
    let o = bodyStart + 6;
    o += 2 + 2 * u16(o);
    o = skipMembers(o, null);
    o = skipMembers(o, (m) => members.push(m));
    let attrs = u16(o);
    o += 2;
    for (; attrs > 0; attrs--) {
      if (text(u16(o)) === 'BootstrapMethods') {
        let q = o + 6;
        const n = u16(q);
        q += 2;
        for (let i = 0; i < n; i++) {
          const args = u16(q + 2);
          let recipe = null;
          for (let a = 0; a < args; a++) {
            const c = u16(q + 4 + 2 * a);
            if (tag[c] === 8 && recipe === null) recipe = text(u16(at[c]));
          }
          recipes.push(recipe);
          q += 4 + 2 * args;
        }
      }
      o += 6 + buf.readUInt32BE(o + 2);
    }
  };

  const strings = [];
  const refs = new Set();
  for (let i = 1; i < count; i++) {
    if (tag[i] === 8) strings.push(text(u16(at[i])));
    else if (tag[i] === 10 || tag[i] === 11 || tag[i] === 9) { const r = ref(i); refs.add(`${r.owner}.${r.name}`); }
  }

  const methods = () => {
    readTail();
    return members.filter((m) => m.code).map((m) => {
      const steps = [];
      const length = buf.readUInt32BE(m.code + 4);
      const start = m.code + 8;
      for (let o = start; o < start + length;) {
        const op = buf[o];
        if (op === 0x12 || op === 0x13) {
          const c = op === 0x12 ? buf[o + 1] : u16(o + 1);
          if (tag[c] === 8) steps.push({ op: 'text', value: text(u16(at[c])) });
          else if (tag[c] === 7) steps.push({ op: 'class', value: text(u16(at[c])) });
        } else if (op >= 0xb2 && op <= 0xb5) {
          steps.push({ op: op === 0xb2 || op === 0xb4 ? 'get' : 'put', ...ref(u16(o + 1)) });
        } else if (op >= 0xb6 && op <= 0xb9) {
          steps.push({ op: 'call', ...ref(u16(o + 1)) });
        } else if (op === 0xbb) {
          steps.push({ op: 'new', owner: className(u16(o + 1)) });
        } else if (op === 0xbd) {
          steps.push({ op: 'array' });
        } else if (op === 0xba) {
          const c = u16(o + 1);
          const recipe = recipes[u16(at[c])];
          if (/^makeConcat/.test(pair(c).name) && recipe) steps.push({ op: 'text', value: recipe, built: true });
          else steps.push({ op: 'lambda' });
        }
        if (op === 0xaa || op === 0xab) {
          let q = o + 1;
          while ((q - start) % 4) q++;
          if (op === 0xaa) q += 12 + 4 * (buf.readInt32BE(q + 8) - buf.readInt32BE(q + 4) + 1);
          else q += 8 + 8 * buf.readInt32BE(q + 4);
          o = q;
        } else if (op === 0xc4) o += buf[o + 1] === 0x84 ? 6 : 4;
        else o += 1 + OPERANDS[op];
      }
      return { name: text(m.name), desc: text(m.desc), steps };
    });
  };

  // The built texts belong to the strings too: javac 9 and later keep them apart.
  if (refs.size && tag.includes(18)) {
    readTail();
    for (const r of recipes) if (r && r.includes(PART)) strings.push(r);
  }
  return { name, superName, strings, refs, methods };
}

module.exports = { PART, readClass };
