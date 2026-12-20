// Lode's placeholder textures (B-173): the dowsing rod's inventory icon and the texture of the rod drawn in each hand.
// Flat colours from character templates, no dependencies. The author replaces them with final art; this script never
// overwrites a file it did not write unchanged (its hash is in placeholders.lock.json), so his files survive a rerun.
//
//   node suite/lode/art/placeholders.mjs

import { readFileSync, writeFileSync, existsSync, mkdirSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';
import { createHash } from 'node:crypto';
import { deflateSync } from 'node:zlib';

const here = dirname(fileURLToPath(import.meta.url));
const out = join(here, '..', 'src', 'main', 'resources', 'assets', 'lode', 'textures', 'item');
const lockPath = join(here, 'placeholders.lock.json');
const lock = existsSync(lockPath) ? JSON.parse(readFileSync(lockPath, 'utf8')) : {};

// '.' transparent; 'a' to 'd' a brass rod, darkest first; 'h' and 'g' the grip's leather.
const colours = { a: '#5a3c14', b: '#9a6e2a', c: '#c99a48', d: '#ecc983', g: '#3b2516', h: '#6b4528' };

const textures = {
  // two L-rods crossed, as the rods are over a vein
  dowsing_rod: [
    '................', '..d..........d..', '...c........c...', '....c......c....',
    '.....b....b.....', '......b..b......', '.......cc.......', '.......bb.......',
    '......b..b......', '.....a....a.....', '....hh....hh....', '....hg....hg....',
    '....hg....hg....', '....gg....gg....', '................', '................',
  ],
  // the held rod's texture: column 0 the grip (handle element, v 0 to 6), columns 2 to 14 the brass arm
  dowsing_rod_held: [
    'h.dddddddddddddd', 'h.cccccccccccccc', 'g.bbbbbbbbbbbbbb', 'h.aaaaaaaaaaaaaa',
    'g...............', 'g...............', '................', '................',
    '................', '................', '................', '................',
    '................', '................', '................', '................',
  ],
};

function crc32(buf) {
  let c, crc = 0xffffffff;
  for (let n = 0; n < buf.length; n++) {
    c = (crc ^ buf[n]) & 0xff;
    for (let k = 0; k < 8; k++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1;
    crc = (crc >>> 8) ^ c;
  }
  return (crc ^ 0xffffffff) >>> 0;
}

function chunk(type, data) {
  const len = Buffer.alloc(4);
  len.writeUInt32BE(data.length);
  const td = Buffer.concat([Buffer.from(type, 'ascii'), data]);
  const crc = Buffer.alloc(4);
  crc.writeUInt32BE(crc32(td));
  return Buffer.concat([len, td, crc]);
}

function png(rows) {
  const h = rows.length, w = rows[0].length;
  const raw = Buffer.alloc(h * (w * 4 + 1));
  rows.forEach((row, y) => {
    if (row.length !== w) throw new Error(`row ${y} is ${row.length} wide, not ${w}`);
    for (let x = 0; x < w; x++) {
      const ch = row[x];
      const o = y * (w * 4 + 1) + 1 + x * 4;
      if (ch === '.') continue;
      const hex = colours[ch];
      if (!hex) throw new Error(`no colour for '${ch}'`);
      raw[o] = parseInt(hex.slice(1, 3), 16);
      raw[o + 1] = parseInt(hex.slice(3, 5), 16);
      raw[o + 2] = parseInt(hex.slice(5, 7), 16);
      raw[o + 3] = 255;
    }
  });
  const ihdr = Buffer.alloc(13);
  ihdr.writeUInt32BE(w, 0);
  ihdr.writeUInt32BE(h, 4);
  ihdr[8] = 8;
  ihdr[9] = 6;
  return Buffer.concat([Buffer.from([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a]), chunk('IHDR', ihdr),
    chunk('IDAT', deflateSync(raw)), chunk('IEND', Buffer.alloc(0))]);
}

const sha = (b) => createHash('sha256').update(b).digest('hex');
mkdirSync(out, { recursive: true });
for (const [name, rows] of Object.entries(textures)) {
  const file = join(out, `${name}.png`);
  const rel = `textures/item/${name}.png`;
  if (existsSync(file) && sha(readFileSync(file)) !== lock[rel]) {
    console.log(`kept ${rel}: not this script's (the author's, or changed since)`);
    continue;
  }
  const bytes = png(rows);
  writeFileSync(file, bytes);
  lock[rel] = sha(bytes);
  console.log(`wrote ${rel}`);
}
writeFileSync(lockPath, JSON.stringify(lock, null, 2) + '\n');
