#!/usr/bin/env node
// Prepares one benchmark run folder's inputs (B-054); called by setup.ps1:
//   node prep-run.js <run folder> <repo root>
// - reference/smith.bbmodel: the Smith with its texture link pointed at a copy in
//   reference/smith_texture.png (the original links into the repo, which a run must
//   never load: a texture save would write back there).
// - out/tailor.png: a blank 128x64 PNG, which a run loads with create_texture and
//   saves with save_textures (runs have no shell, and no MCP tool makes a new PNG
//   file without a native Save dialog). Written only if missing.
'use strict';
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

// B-072 adds [subject] (default tailor), which names the blank out/<subject>.png, and
// --no-cast, which leaves the Smith out (the NPC candidates get no cast model, the
// author's call, 2026-11-25): node prep-run.js <run folder> <repo root> [subject] [--no-cast]
const args = process.argv.slice(2);
const noCast = args.includes('--no-cast');
const [runDir, repo, subject = 'tailor'] = args.filter((a) => a !== '--no-cast');
if (!runDir || !repo) { console.error('usage: node prep-run.js <run folder> <repo root> [subject] [--no-cast]'); process.exit(2); }
if (!/^[a-z_]+$/.test(subject)) { console.error(`bad subject: ${subject}`); process.exit(2); }

// --- the Smith reference ---
if (!noCast) {
const npcs = path.join(repo, 'art', 'blockbench', 'npcs');
const smith = JSON.parse(fs.readFileSync(path.join(npcs, 'smith.bbmodel'), 'utf8'));
const texSrc = path.join(repo, 'minecraft', 'kubejs', 'assets', 'faetouched', 'textures', 'entity', 'smith.png');
const texDst = path.join(runDir, 'reference', 'smith_texture.png');
fs.mkdirSync(path.dirname(texDst), { recursive: true });
fs.copyFileSync(texSrc, texDst);
for (const t of smith.textures || []) {
  t.path = texDst;
  delete t.relative_path;
}
const linked = (smith.textures || []).map((t) => t.path);
if (!linked.length || linked.some((p) => p !== texDst)) { console.error(`smith.bbmodel textures not repointed: ${linked}`); process.exit(1); }
fs.writeFileSync(path.join(runDir, 'reference', 'smith.bbmodel'), JSON.stringify(smith));
}

// --- a blank 128x64 PNG (RGBA, fully transparent) ---
const out = path.join(runDir, 'out', `${subject}.png`);
if (!fs.existsSync(out)) {
  const w = 128, h = 64;
  const crcTable = Array.from({ length: 256 }, (_, n) => { let c = n; for (let k = 0; k < 8; k++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1; return c >>> 0; });
  const crc = (buf) => { let c = 0xffffffff; for (const b of buf) c = crcTable[(c ^ b) & 0xff] ^ (c >>> 8); return (c ^ 0xffffffff) >>> 0; };
  const chunk = (type, data) => {
    const len = Buffer.alloc(4); len.writeUInt32BE(data.length);
    const td = Buffer.concat([Buffer.from(type, 'ascii'), data]);
    const c = Buffer.alloc(4); c.writeUInt32BE(crc(td));
    return Buffer.concat([len, td, c]);
  };
  const ihdr = Buffer.alloc(13);
  ihdr.writeUInt32BE(w, 0); ihdr.writeUInt32BE(h, 4); ihdr[8] = 8; ihdr[9] = 6; // 8-bit RGBA
  const raw = Buffer.alloc((w * 4 + 1) * h); // filter byte 0 per row, all pixels transparent
  const png = Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), chunk('IHDR', ihdr), chunk('IDAT', zlib.deflateSync(raw)), chunk('IEND', Buffer.alloc(0))]);
  fs.mkdirSync(path.dirname(out), { recursive: true });
  fs.writeFileSync(out, png);
}
console.log(`prepared ${runDir}`);
