// Placeholder textures for the pack's own items and blocks (B-017).
//
// Grayscale 16x16 templates, recoloured per material from tools/placeholder-art.json,
// written as PNGs into minecraft/kubejs/assets/<namespace>/textures/. No dependencies.
//
// The author replaces placeholders with final art over time. The script records the hash
// of every file it writes in tools/placeholder-art.lock.json and never overwrites a file
// whose hash differs from that record (or that it didn't write), so replacements survive.
// It also writes minecraft/kubejs/placeholders-<namespace>.md (outside assets/, where KubeJS rejects
// uppercase and stray names), listing what is still a placeholder.
//
//   node tools/placeholder-art.mjs                 write missing or unchanged placeholders
//   node tools/placeholder-art.mjs --preview out.png   also write an enlarged contact sheet

import { readFileSync, writeFileSync, existsSync, mkdirSync } from 'node:fs';
import { dirname, join, relative } from 'node:path';
import { fileURLToPath } from 'node:url';
import { createHash } from 'node:crypto';
import { deflateSync } from 'node:zlib';

const root = join(dirname(fileURLToPath(import.meta.url)), '..');
const config = JSON.parse(readFileSync(join(root, 'tools/placeholder-art.json'), 'utf8'));
const lockPath = join(root, 'tools/placeholder-art.lock.json');
const lock = existsSync(lockPath) ? JSON.parse(readFileSync(lockPath, 'utf8')) : {};

// Templates: '.' is transparent, '1' to '4' are the palette's shades, darkest first.
const templates = {
  ingot: [
    '................', '................', '................', '................',
    '................', '.....111111111..', '....14444444431.', '...1444444444331',
    '..13333333333221', '..1333333333221.', '..122222222221..', '..11111111111...',
    '................', '................', '................', '................',
  ],
  nugget: [
    '................', '................', '................', '................',
    '................', '......1111......', '.....144431.....', '....14443321....',
    '....13333221....', '....12222221....', '.....122221.....', '......1111......',
    '................', '................', '................', '................',
  ],
  raw: [
    '................', '................', '................', '.....1111.......',
    '....144431......', '...14443321.....', '..1444333211....', '..14333322211...',
    '..133333222221..', '..132222222221..', '...12222222211..', '....112222211...',
    '......111111....', '................', '................', '................',
  ],
  gem: [
    '................', '................', '................', '......1111......',
    '.....144431.....', '....14444331....', '...1444433321...', '..144433332221..',
    '..133333222221..', '...1333222221...', '....13322221....', '.....132221.....',
    '......1221......', '.......11.......', '................', '................',
  ],
  sheet: [
    '................', '................', '................', '...11111111111..',
    '..1444444444431.', '..1433333333321.', '..1433333333321.', '..1433333333321.',
    '..1433333333321.', '..1433333333321.', '..1432222222221.', '..1322222222221.',
    '..1222222222221.', '...11111111111..', '................', '................',
  ],
  rod: [
    '................', '...........11...', '..........1441..', '.........14431..',
    '........14431...', '.......14431....', '......14431.....', '.....14431......',
    '....14431.......', '...14431........', '..14431.........', '..1431..........',
    '...11...........', '................', '................', '................',
  ],
  crushed: [
    '................', '................', '................', '....11....11....',
    '...1441..1431...', '...1321..1221...', '....11.11.11....', '......1441......',
    '..11..1321..11..', '.1431..11..1441.', '.1221.11...1321.', '..11.1431...11..',
    '.....1221.......', '......11........', '................', '................',
  ],
  block: [
    '1111111111111111', '1444444444444441', '1433333333333321', '1433333333333321',
    '1433333333333321', '1433333333333321', '1433333333333321', '1433333333333321',
    '1433333333333321', '1433333333333321', '1433333333333321', '1433333333333321',
    '1433333333333321', '1433333333333321', '1422222222222221', '1111111111111111',
  ],
  ore_overlay: [
    '................', '..11.......11...', '.1441.....1431..', '.1321......11...',
    '..11....11......', '.......1441.....', '......14321.....', '.......121......',
    '..11.....11.....', '.1431...1441..1.', '.1221...1321.141', '..11.....11...11',
    '.....11.........', '....1431....11..', '....1221...1431.', '.....11.....11..',
  ],
  // Gas cloud (B-034): no transparent pixels, since it covers every face of a cloud block; give its palette
  // alpha (#rrggbbaa) and light greys, as the game tints it per gas.
  wisp: [
    '2233332222333322', '2333443223344332', '3344444333444433', '3344443333344332',
    '2333332222233322', '2223322112222222', '1222222111122221', '1122223322221111',
    '2222334433222222', '2233444443322333', '3334444433333443', '3333443322334443',
    '2233332222233332', '2222221112222222', '1122211111222111', '2222222112222222',
  ],
  // Gas vent (B-034): a framed grate.
  vent: [
    '1111111111111111', '1444444444444441', '1432222222222231', '1421414141414121',
    '1421414141414121', '1421414141414121', '1421414141414121', '1421414141414121',
    '1421414141414121', '1421414141414121', '1421414141414121', '1421414141414121',
    '1421414141414121', '1432222222222231', '1322222222222221', '1111111111111111',
  ],
  // Gas collector (B-034): a framed funnel.
  collector: [
    '1111111111111111', '1444444444444441', '1433333333333321', '1433111111113321',
    '1431222222221321', '1431244444421321', '1431243333421321', '1431243113421321',
    '1431243113421321', '1431243333421321', '1431244444421321', '1431222222221321',
    '1433111111113321', '1433333333333321', '1422222222222221', '1111111111111111',
  ],
  // Beaked Mask (B-034 quest gases, slice 5): a leather hood with a beak, seen from the side.
  mask: [
    '................', '.....111111.....', '....14444431....', '...1444444431...',
    '...1433333321...', '...1431133321...', '...1431133321...', '..1.1433333321..',
    '.141.14333221...', '14421.1432221...', '1442..1422221...', '.122..1.12221...',
    '..11.....1221...', '..........11....', '................', '................',
  ],
  // Sapper's Safety Lamp (slice 5): a ring, brass cap and base, gauze between them, the flame (shade 4) in the middle: the
  // blue lamp is the same template with a blue fourth shade.
  lamp: [
    '................', '......1111......', '.....1....1.....', '.....1....1.....',
    '....11111111....', '...1333333331...', '...1232442321...', '...1234444321...',
    '...1234444321...', '...1232442321...', '...1222222221...', '....11111111....',
    '...1333333331...', '...1222222221...', '....11111111....', '................',
  ],
  // Haft and Helm: laid over the game's own iron tools, or a part lying alone
  haft_pickaxe_dull: [
    '................', '................', '................', '......1.2.1.....',
    '.......2........', '................', '.............2..', '................',
    '.............1..', '................', '.............2..', '................',
    '................', '................', '................', '................',
  ],
  haft_axe_dull: [
    '................', '................', '.........2......', '........1.......',
    '.......2........', '.......1........', '.........2......', '................',
    '................', '................', '................', '................',
    '................', '................', '................', '................',
  ],
  haft_sword_dull: [
    '................', '................', '.............1..', '...........2....',
    '..........1.....', '..........2.....', '................', '......2.1.......',
    '................', '................', '................', '................',
    '................', '................', '................', '................',
  ],
  haft_seam: [
    '................', '................', '................', '................',
    '................', '................', '................', '................',
    '................', '.......4........', '.....343........', '.....4..........',
    '................', '................', '................', '................',
  ],
  haft_pickaxe_head: [
    '................', '................', '................', '................',
    '.....111111.....', '...1144444411...', '..144333333441..', '.14333111133341.',
    '.1331.1331.1331.', '.121..1221..121.', '.11....11....11.', '................',
    '................', '................', '................', '................',
  ],
  haft_axe_head: [
    '................', '................', '................', '....1111........',
    '...1444411......', '..144333341111..', '..143333334441..', '..143333333331..',
    '..143333332221..', '..132333221111..', '...1322211......', '....1111........',
    '................', '................', '................', '................',
  ],
  haft_sword_blade: [
    '................', '.............111', '............1441', '...........14431',
    '..........14431.', '.........14431..', '........14431...', '.......14431....',
    '......14431.....', '.....14431......', '.....1331.......', '......11........',
    '................', '................', '................', '................',
  ],
  haft_sword_hilt: [
    '................', '................', '................', '................',
    '.....11.........', '.....141........', '.....1431.......', '......1431......',
    '.......1431.....', '......113431....', '.....143.1331...', '....143...111...',
    '..1143..........', '..1331..........', '..111...........', '................',
  ],
  haft_wedge: [
    '................', '................', '................', '................',
    '....11111111....', '....14444431....', '....14333321....', '.....133321.....',
    '.....133321.....', '......1321......', '......1321......', '.......11.......',
    '................', '................', '................', '................',
  ],
  haft_handle: [
    '................', '................', '................', '..........11....',
    '.........1441...', '........14431...', '.......14431....', '......14431.....',
    '.....14431......', '....14431.......', '...14431........', '...1331.........',
    '....11..........', '................', '................', '................',
  ],
  haft_whetstone: [
    '................', '................', '................', '................',
    '..........111...', '........114431..', '......11443321..', '....1144333211..',
    '..114433321.....', '..14333211......', '..132211........', '...111..........',
    '................', '................', '................', '................',
  ],
  // Haft and Helm: each piece where it sits on a tool, all on one grid
  haft_on_pickaxe_head: [
    '................', '................', '.....111111.....', '....14444441....',
    '.....11333331...', '.......1112221..', '..........12231.', '...........1231.',
    '...........1231.', '...........1231.', '............131.', '............131.',
    '.............1..', '................', '................', '................',
  ],
  haft_on_axe_head: [
    '................', '.........11.....', '........1441....', '.......144331...',
    '......14433331..', '......1442221...', '.......13331....', '........121.....',
    '.........1......', '................', '................', '................',
    '................', '................', '................', '................',
  ],
  haft_on_handle: [
    '................', '................', '................', '................',
    '...........1....', '..........131...', '.........131....', '........141.....',
    '.......131......', '......131.......', '.....141........', '....131.........',
    '...131..........', '..141...........', '...1............', '................',
  ],
  haft_on_long_handle: [
    '................', '................', '................', '................',
    '...........1....', '..........131...', '.........131....', '........141.....',
    '.......131......', '......131.......', '.....141........', '....131.........',
    '...131..........', '..141...........', '.131............', '131.............',
  ],
  haft_on_wedge: [
    '................', '................', '................', '................',
    '...........34...', '...........42...', '................', '................',
    '................', '................', '................', '................',
    '................', '................', '................', '................',
  ],
  haft_on_glue: [
    '................', '................', '................', '................',
    '................', '................', '.........34.....', '........243.....',
    '.........2......', '................', '................', '................',
    '................', '................', '................', '................',
  ],
  haft_on_wrap: [
    '................', '................', '................', '................',
    '................', '................', '................', '................',
    '................', '................', '................', '....43..........',
    '...432..........', '...32...........', '................', '................',
  ],
  haft_on_sword_blade: [
    '.............11.', '............1431', '...........14321', '..........14321.',
    '.........14321..', '........14321...', '.......14321....', '......14321.....',
    '.....14321......', '.....1321.......', '......11........', '................',
    '................', '................', '................', '................',
  ],
  haft_on_sword_hilt: [
    '................', '................', '................', '................',
    '................', '................', '................', '...1............',
    '..131...........', '...141..........', '....141.........', '...13131........',
    '..141.121.......', '.131...1........', '141.............', '.1..............',
  ],
};

// Ore vein (B-146): the ore's own flecks plus the same flecks mirrored, so a vein reads denser than loose ore.
templates.vein_overlay = templates.ore_overlay.map((row, y) =>
  [...row].map((c, x) => (c !== '.' ? c : templates.ore_overlay[15 - y][15 - x])).join(''));

// Vein spike (B-146): a driving spike, head at the top, point at the bottom.
templates.spike = [
  '................', '....11111111....', '....14444431....', '....11111111....',
  '......1431......', '......1431......', '......1431......', '......1431......',
  '......1331......', '......1331......', '......1321......', '......1221......',
  '.......11.......', '.......11.......', '................', '................',
];

for (const [name, rows] of Object.entries(templates)) {
  if (rows.length !== 16 || rows.some(r => r.length !== 16 || /[^.1-4]/.test(r))) {
    throw new Error(`template ${name} is not 16x16 of . and 1-4`);
  }
}

// '#rrggbb', or '#rrggbbaa' for a translucent shade.
function hex(c) {
  const s = c.replace('#', '');
  const n = parseInt(s.slice(0, 6), 16);
  const a = s.length === 8 ? parseInt(s.slice(6, 8), 16) : 255;
  return [(n >> 16) & 255, (n >> 8) & 255, n & 255, a];
}

function render(template, palette) {
  const px = Buffer.alloc(16 * 16 * 4);
  const colours = palette.map(hex);
  templates[template].forEach((row, y) => {
    [...row].forEach((ch, x) => {
      if (ch !== '.') colours[ch - 1].forEach((v, i) => { px[(y * 16 + x) * 4 + i] = v; });
    });
  });
  return { w: 16, h: 16, px };
}

// Minimal PNG writer: 8-bit RGBA, filter 0 on every row.
const crcTable = Array.from({ length: 256 }, (_, n) => {
  let c = n;
  for (let k = 0; k < 8; k++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1;
  return c >>> 0;
});
function crc32(buf) {
  let c = 0xffffffff;
  for (const b of buf) c = crcTable[(c ^ b) & 255] ^ (c >>> 8);
  return (c ^ 0xffffffff) >>> 0;
}
function chunk(type, data) {
  const len = Buffer.alloc(4); len.writeUInt32BE(data.length);
  const td = Buffer.concat([Buffer.from(type, 'ascii'), data]);
  const crc = Buffer.alloc(4); crc.writeUInt32BE(crc32(td));
  return Buffer.concat([len, td, crc]);
}
function png({ w, h, px }) {
  const ihdr = Buffer.alloc(13);
  ihdr.writeUInt32BE(w, 0); ihdr.writeUInt32BE(h, 4);
  ihdr[8] = 8; ihdr[9] = 6; // bit depth 8, colour type RGBA
  const raw = Buffer.alloc((w * 4 + 1) * h);
  for (let y = 0; y < h; y++) px.copy(raw, y * (w * 4 + 1) + 1, y * w * 4, (y + 1) * w * 4);
  return Buffer.concat([
    Buffer.from([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a]),
    chunk('IHDR', ihdr), chunk('IDAT', deflateSync(raw)), chunk('IEND', Buffer.alloc(0)),
  ]);
}

const sha1 = buf => createHash('sha1').update(buf).digest('hex');

// Expand the config into one entry per texture file.
const entries = [];
for (const t of config.textures) {
  const palette = config.palettes[t.palette];
  if (!palette || palette.length !== 4) throw new Error(`palette ${t.palette} missing or not 4 colours`);
  if (!templates[t.template]) throw new Error(`template ${t.template} unknown`);
  const [ns, path] = t.id.split(':');
  entries.push({ ...t, file: `minecraft/kubejs/assets/${ns}/textures/${path}.png` });
}

const written = [], kept = [], replaced = [];
for (const e of entries) {
  const abs = join(root, e.file);
  const data = png(render(e.template, config.palettes[e.palette]));
  if (existsSync(abs)) {
    const current = sha1(readFileSync(abs));
    // Identical to what the script would write: still a placeholder, even if the lock was lost.
    if (current === sha1(data)) { lock[e.file] = current; kept.push(e); continue; }
    if (lock[e.file] !== current) { replaced.push(e); continue; } // the author's file: leave it
  }
  mkdirSync(dirname(abs), { recursive: true });
  writeFileSync(abs, data);
  lock[e.file] = sha1(data);
  written.push(e);
}
// Files the script once wrote that are no longer in the config: still on disk, listed so they aren't forgotten.
const configured = new Set(entries.map(e => e.file));
const orphans = Object.keys(lock).filter(f => !configured.has(f) && existsSync(join(root, f)));
writeFileSync(lockPath, JSON.stringify(lock, null, 2) + '\n');

// The list the author works from, one per namespace (rewritten even when it has become empty).
const byNs = {};
for (const e of entries) byNs[e.id.split(':')[0]] ??= [];
for (const e of [...written, ...kept]) byNs[e.id.split(':')[0]].push(e);
for (const [ns, list] of Object.entries(byNs)) {
  const nsOrphans = orphans.filter(f => f.startsWith(`minecraft/kubejs/assets/${ns}/`));
  const lines = [
    '# Placeholder textures',
    '',
    `Generated by \`tools/placeholder-art.mjs\` from \`tools/placeholder-art.json\`; do not edit by hand.`,
    'Each file below is a scripted placeholder for the author to replace with final art (16x16 PNG).',
    'Replacing a file is safe: the script leaves any file it did not write untouched, and drops it from this list.',
    '',
    '| Texture | Template | Palette |',
    '|---|---|---|',
    ...list.map(e => `| \`textures/${e.id.split(':')[1]}.png\` | ${e.template} | ${e.palette} |`),
    '',
    ...(nsOrphans.length ? ['Placeholders no longer in the config (unused; delete with `tools/recycle.ps1` if nothing needs them):', '',
      ...nsOrphans.map(f => `- \`${f.replace(`minecraft/kubejs/assets/${ns}/`, '')}\``), ''] : []),
  ];
  writeFileSync(join(root, `minecraft/kubejs/placeholders-${ns}.md`), lines.join('\n'));
}

console.log(`placeholders: ${written.length} written, ${kept.length} unchanged, ${replaced.length} left alone (not written by this script)`);
for (const e of replaced) console.log(`  left alone: ${e.file}`);
for (const f of orphans) console.log(`  no longer in the config: ${f}`);

// Optional contact sheet, 8x scale, 8 per row, for checking the look.
const pi = process.argv.indexOf('--preview');
if (pi > 0) {
  const scale = 8, cols = 8, cell = 16 * scale + 8;
  const rows = Math.ceil(entries.length / cols);
  const w = cols * cell, h = rows * cell;
  const px = Buffer.alloc(w * h * 4);
  for (let i = 0; i < w * h; i++) px.set([60, 60, 66, 255], i * 4);
  entries.forEach((e, i) => {
    const img = render(e.template, config.palettes[e.palette]);
    const ox = (i % cols) * cell + 4, oy = Math.floor(i / cols) * cell + 4;
    for (let y = 0; y < 16 * scale; y++) for (let x = 0; x < 16 * scale; x++) {
      const s = ((y / scale | 0) * 16 + (x / scale | 0)) * 4;
      if (img.px[s + 3]) img.px.copy(px, ((oy + y) * w + ox + x) * 4, s, s + 4);
    }
  });
  const out = process.argv[pi + 1];
  writeFileSync(out, png({ w, h, px }));
  console.log(`preview: ${relative(process.cwd(), out)}`);
}
