// Placeholder overlay sheets for the test world's H11 (B-102, Qualia 0.6.0's play stop; suite/qualia/docs/api-sketch-0.6.md
// section 15). The author's call, 2026-12-03: "Yes, script them" (for these two test textures; AGENTS.md's rule on
// placeholders is not reworded).
//
// Each sheet is transparent with pale blue diagonal stripes, drawn here from nothing: no pixel is copied from any texture.
// Any UV layout shows stripes, which is all H11 needs (does the overlay follow the model, where and when is it drawn).
// They are placeholders for the author to replace or delete; they go with H11 before a release.
//
// Like tools/placeholder-art.mjs it keeps a lock of the hash of each file it wrote (placeholders.lock.json, beside this
// script) and never overwrites a file whose hash differs from that record or that it did not write, so an author's
// replacement survives (.claude/rules/node-tools.md, tools that write into shared folders).
//
//   node prototypes/test-world/placeholders.js     write missing or unchanged sheets
'use strict';
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');
const crypto = require('crypto');

const root = path.join(__dirname, '..', '..');
const lockPath = path.join(__dirname, 'placeholders.lock.json');
const lock = fs.existsSync(lockPath) ? JSON.parse(fs.readFileSync(lockPath, 'utf8')) : {};

// The sheets: the cow's own texture is 64 x 32, Alex's Mobs' bison.png 128 x 128 (the sketch, section 15).
const SHEETS = [
  { file: 'minecraft/kubejs/assets/faetouched/textures/entity/h11_cow_moonlit.png', width: 64, height: 32 },
  { file: 'minecraft/kubejs/assets/faetouched/textures/entity/h11_bison_moonlit.png', width: 128, height: 128 },
];
const STRIPE = { period: 8, width: 3, rgba: [0xB8, 0xD0, 0xFF, 0xD0] };

function stripes(width, height) {
  const px = Buffer.alloc(width * height * 4); // all transparent
  for (let y = 0; y < height; y++) {
    for (let x = 0; x < width; x++) {
      if ((x + y) % STRIPE.period < STRIPE.width) STRIPE.rgba.forEach((v, i) => { px[(y * width + x) * 4 + i] = v; });
    }
  }
  return px;
}

// A minimal PNG writer: 8-bit RGBA, no filtering.
const CRC_TABLE = Array.from({ length: 256 }, (_, n) => {
  let c = n;
  for (let k = 0; k < 8; k++) c = c & 1 ? 0xEDB88320 ^ (c >>> 1) : c >>> 1;
  return c >>> 0;
});
function crc32(buf) {
  let c = 0xFFFFFFFF;
  for (const b of buf) c = CRC_TABLE[(c ^ b) & 0xFF] ^ (c >>> 8);
  return (c ^ 0xFFFFFFFF) >>> 0;
}
function chunk(type, data) {
  const len = Buffer.alloc(4);
  len.writeUInt32BE(data.length);
  const body = Buffer.concat([Buffer.from(type, 'ascii'), data]);
  const crc = Buffer.alloc(4);
  crc.writeUInt32BE(crc32(body));
  return Buffer.concat([len, body, crc]);
}
function png(width, height, px) {
  const ihdr = Buffer.alloc(13);
  ihdr.writeUInt32BE(width, 0);
  ihdr.writeUInt32BE(height, 4);
  ihdr[8] = 8; ihdr[9] = 6; ihdr[10] = 0; ihdr[11] = 0; ihdr[12] = 0;
  const raw = Buffer.alloc((width * 4 + 1) * height);
  for (let y = 0; y < height; y++) px.copy(raw, y * (width * 4 + 1) + 1, y * width * 4, (y + 1) * width * 4);
  return Buffer.concat([
    Buffer.from([0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A]),
    chunk('IHDR', ihdr), chunk('IDAT', zlib.deflateSync(raw)), chunk('IEND', Buffer.alloc(0)),
  ]);
}

const sha1 = buf => crypto.createHash('sha1').update(buf).digest('hex');

let written = 0, kept = 0, left = 0;
for (const s of SHEETS) {
  const abs = path.join(root, s.file);
  const data = png(s.width, s.height, stripes(s.width, s.height));
  if (fs.existsSync(abs)) {
    const current = sha1(fs.readFileSync(abs));
    if (current === sha1(data)) { lock[s.file] = current; kept++; continue; }
    if (lock[s.file] !== current) { console.log('  left alone (not written by this script, or changed since): ' + s.file); left++; continue; }
  }
  fs.mkdirSync(path.dirname(abs), { recursive: true });
  fs.writeFileSync(abs, data);
  lock[s.file] = sha1(data);
  written++;
  console.log('  wrote ' + s.file + ' (' + s.width + ' x ' + s.height + ')');
}
fs.writeFileSync(lockPath, JSON.stringify(lock, null, 2) + '\n');
console.log('placeholders: ' + written + ' written, ' + kept + ' unchanged, ' + left + ' left alone');
