// Whether JourneyMap has painted the castle into the map of a world. The trial opens copies of one world, so their maps show the same
// land: a square (one chunk) that differs wholly from what most of the others show there is no land of that world.
//
//   node maps.js <journeymap/data>   judge a folder by hand
//   node maps.js --self-test         a planted square must be found, and an unspoiled map must pass
'use strict';
const fs = require('fs'), path = require('path'), zlib = require('zlib');

const SQUARE = 16;
// Two looks at one chunk differ where something grew or ran meanwhile, in single dots. Another land differs in most of them.
const DOT = 60, MOST = 0.5;

/** A picture's dots as red, green, blue and alpha. Only what JourneyMap writes: 8 bits, with alpha, not interlaced. */
function pixels(buf) {
  let w = 0, h = 0;
  const data = [];
  for (let at = 8; at < buf.length;) {
    const n = buf.readUInt32BE(at), kind = buf.toString('latin1', at + 4, at + 8), body = buf.subarray(at + 8, at + 8 + n);
    if (kind === 'IHDR') {
      w = body.readUInt32BE(0); h = body.readUInt32BE(4);
      if (body[8] !== 8 || body[9] !== 6 || body[12]) throw new Error('a kind of picture that this can\'t read');
    } else if (kind === 'IDAT') data.push(body);
    at += n + 12;
  }
  const raw = zlib.inflateSync(Buffer.concat(data)), line = w * 4, out = Buffer.alloc(line * h);
  for (let y = 0; y < h; y++) {
    const filter = raw[y * (line + 1)];
    for (let i = 0; i < line; i++) {
      const a = i < 4 ? 0 : out[y * line + i - 4], b = y ? out[(y - 1) * line + i] : 0, c = i < 4 || !y ? 0 : out[(y - 1) * line + i - 4];
      const p = a + b - c, pa = Math.abs(p - a), pb = Math.abs(p - b), pc = Math.abs(p - c);
      const add = [0, a, b, (a + b) >> 1, pa <= pb && pa <= pc ? a : pb <= pc ? b : c][filter];
      out[y * line + i] = raw[y * (line + 1) + 1 + i] + add;
    }
  }
  return { w, h, out };
}

/** The squares that are painted in both and show another land, and how many could be compared. */
function compare(one, other) {
  const strange = [];
  let both = 0;
  for (let sy = 0; sy < one.h; sy += SQUARE) for (let sx = 0; sx < one.w; sx += SQUARE) {
    let dots = 0, apart = 0;
    for (let y = sy; y < sy + SQUARE; y++) for (let x = sx; x < sx + SQUARE; x++) {
      const i = (y * one.w + x) * 4;
      if (!one.out[i + 3] || !other.out[i + 3]) continue;
      dots++;
      if (Math.abs(one.out[i] - other.out[i]) + Math.abs(one.out[i + 1] - other.out[i + 1]) + Math.abs(one.out[i + 2] - other.out[i + 2]) > DOT) apart++;
    }
    if (dots < SQUARE * SQUARE / 2) continue;
    both++;
    if (apart > dots * MOST) strange.push(`${sx / SQUARE},${sy / SQUARE}`);
  }
  return { both, strange };
}

/** maps: { world: { file: picture } }. The squares of each that most of the others show otherwise. */
function strangeSquares(maps) {
  const out = {};
  let compared = 0;
  for (const [world, files] of Object.entries(maps)) {
    out[world] = [];
    for (const [f, picture] of Object.entries(files)) {
      const others = Object.entries(maps).filter(([w, fs_]) => w !== world && fs_[f]).map(([, fs_]) => compare(picture, fs_[f])), votes = new Map();
      compared += others.reduce((n, o) => n + o.both, 0);
      for (const o of others) for (const s of o.strange) votes.set(s, (votes.get(s) || 0) + 1);
      for (const [s, n] of votes) if (n > others.length / 2) out[world].push(`${f} ${s}`);
    }
  }
  return { squares: out, compared };
}

/** What a run has written into JourneyMap's folder since then. */
function judge(data, since = 0) {
  const sp = path.join(data, 'sp'), maps = {}, castle = [];
  const fresh = (f) => f.endsWith('.png') && fs.statSync(f).mtimeMs >= since;
  for (const world of fs.existsSync(sp) ? fs.readdirSync(sp) : []) {
    const day = path.join(sp, world, 'overworld/day');
    for (const f of fs.existsSync(day) ? fs.readdirSync(day) : []) if (fresh(path.join(day, f))) (maps[world] ??= {})[f] = pixels(fs.readFileSync(path.join(day, f)));
  }
  const mp = path.join(data, 'mp');
  if (fs.existsSync(mp)) for (const f of fs.readdirSync(mp, { recursive: true })) if (fresh(path.join(mp, f))) castle.push(f);
  const { squares, compared } = strangeSquares(maps), spoiled = Object.entries(squares).filter(([, s]) => s.length);
  return [
    { name: "no square of another land in JourneyMap's map of a world", ok: compared > 100 && !spoiled.length, more: spoiled.map(([w, s]) => `${w}: ${s.length}, ${s.slice(0, 4).join('; ')}`).join(' | ') || `${compared} comparisons in ${Object.keys(maps).length} worlds; ${castle.length} pictures of the castle` },
  ];
}

function selfTest() {
  // three maps of a striped land with some dots that changed, and one with a square of something else
  const land = (seed, plant) => {
    const w = 64, h = 64, out = Buffer.alloc(w * h * 4);
    for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) {
      const i = (y * w + x) * 4, there = plant && x >= 32 && x < 48 && y >= 16 && y < 32;
      out[i] = there ? 240 : (x * 3) % 90; out[i + 1] = there ? 240 : (y * 5) % 120; out[i + 2] = (x * 7 + y * 13 + seed) % 11 === 0 ? 250 : 60; out[i + 3] = 255;
    }
    return { w, h, out };
  };
  const clean = strangeSquares({ a: { m: land(1) }, b: { m: land(2) }, c: { m: land(3) } }), planted = strangeSquares({ a: { m: land(1) }, b: { m: land(2, true) }, c: { m: land(3) } });
  const ok = clean.compared > 0 && !Object.values(clean.squares).flat().length && planted.squares.b.join() === 'm 2,1' && !planted.squares.a.length && !planted.squares.c.length;
  console.log(ok ? 'ok: the planted square is found, alone, and a clean map passes' : `FAIL ${JSON.stringify({ clean, planted })}`);
  return ok ? 0 : 1;
}

module.exports = { judge };
if (require.main === module) {
  if (process.argv[2] === '--self-test') process.exitCode = selfTest();
  else if (!process.argv[2]) { console.error('node maps.js <journeymap/data> | --self-test'); process.exitCode = 2; } else for (const f of judge(path.resolve(process.argv[2]))) { console.log(`${f.ok ? 'ok  ' : 'FAIL'} ${f.name}  (${f.more})`); if (!f.ok) process.exitCode = 1; }
}
