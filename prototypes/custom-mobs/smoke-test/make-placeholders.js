// Writes the placeholder GeckoLib model, animations and texture for kubejs:smoke_flyer (B-046).
// Placeholders only: a box body, a head, two wings and a tail fin, flat colours. The author replaces them.
// Usage: node prototypes/custom-mobs/smoke-test/make-placeholders.js
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

// Writes into the pack since B-073 (2026-11-26), where the smoke test now lives.
const base = path.join(__dirname, '..', '..', '..', 'minecraft', 'kubejs', 'assets', 'kubejs');
// Never overwrites an existing file (the author's art may have replaced a placeholder) unless --force.
const force = process.argv.includes('--force');
const out = (rel, data) => {
  const p = path.join(base, rel);
  if (fs.existsSync(p) && !force) { console.log('kept', rel, '(exists; --force to overwrite)'); return; }
  fs.mkdirSync(path.dirname(p), { recursive: true });
  fs.writeFileSync(p, data);
  console.log('wrote', path.relative(path.join(__dirname, '..', '..', '..'), p));
};

// ---- model ----
const cube = (origin, size, uv) => ({ origin, size, uv });
const geo = {
  format_version: '1.12.0',
  'minecraft:geometry': [{
    description: {
      identifier: 'geometry.smoke_flyer', texture_width: 64, texture_height: 64,
      visible_bounds_width: 3, visible_bounds_height: 2, visible_bounds_offset: [0, 0.5, 0],
    },
    bones: [
      { name: 'root', pivot: [0, 0, 0] },
      { name: 'body', parent: 'root', pivot: [0, 5, 0], cubes: [cube([-4, 2, -5], [8, 6, 10], [0, 0])] },
      { name: 'head', parent: 'body', pivot: [0, 5, -5], cubes: [cube([-3, 3, -10], [6, 5, 5], [0, 16])] },
      { name: 'left_wing', parent: 'body', pivot: [4, 7, 0], cubes: [cube([4, 7, -4], [10, 1, 8], [0, 32])] },
      { name: 'right_wing', parent: 'body', pivot: [-4, 7, 0], cubes: [cube([-14, 7, -4], [10, 1, 8], [0, 41])] },
      { name: 'tail_fin', parent: 'body', pivot: [0, 5, 5], cubes: [cube([-1, 4, 5], [2, 2, 8], [32, 16])] },
    ],
  }],
};
out('geo/entity/smoke_flyer.geo.json', JSON.stringify(geo, null, 2) + '\n');

// ---- animations ----
const anim = {
  format_version: '1.8.0',
  animations: {
    idle: {
      loop: true, animation_length: 0.8,
      bones: {
        left_wing: { rotation: { '0.0': [0, 0, -25], '0.4': [0, 0, 25], '0.8': [0, 0, -25] } },
        right_wing: { rotation: { '0.0': [0, 0, 25], '0.4': [0, 0, -25], '0.8': [0, 0, 25] } },
        tail_fin: { rotation: { '0.0': [0, -10, 0], '0.4': [0, 10, 0], '0.8': [0, -10, 0] } },
      },
    },
    // 1.5 s wind-up: the body rears back and the head swells, so the attack reads before it lands.
    telegraph: {
      animation_length: 1.5,
      bones: {
        body: { rotation: { '0.0': [0, 0, 0], '0.5': [-30, 0, 0], '1.2': [-30, 0, 0], '1.5': [0, 0, 0] } },
        head: { scale: { '0.0': [1, 1, 1], '0.5': [1.4, 1.4, 1.4], '1.2': [1.4, 1.4, 1.4], '1.5': [1, 1, 1] } },
        left_wing: { rotation: { '0.0': [0, 0, 0], '0.5': [0, 0, 60], '1.5': [0, 0, 0] } },
        right_wing: { rotation: { '0.0': [0, 0, 0], '0.5': [0, 0, -60], '1.5': [0, 0, 0] } },
      },
    },
  },
};
out('animations/entity/smoke_flyer.animation.json', JSON.stringify(anim, null, 2) + '\n');

// ---- texture: 64x64, flat colour bands per UV region ----
const W = 64, H = 64;
const px = Buffer.alloc(W * H * 4);
const fill = (x0, y0, x1, y1, [r, g, b]) => {
  for (let y = y0; y < y1; y++) for (let x = x0; x < x1; x++) {
    const i = (y * W + x) * 4; px[i] = r; px[i + 1] = g; px[i + 2] = b; px[i + 3] = 255;
  }
};
fill(0, 0, 64, 64, [120, 90, 160]);   // base violet
fill(0, 0, 36, 16, [90, 150, 120]);   // body: green
fill(0, 16, 22, 26, [200, 180, 90]);  // head: yellow
fill(32, 16, 52, 26, [170, 80, 80]);  // tail fin: red
fill(0, 32, 36, 50, [180, 210, 230]); // wings: pale blue
const raw = Buffer.alloc((W * 4 + 1) * H);
for (let y = 0; y < H; y++) { raw[y * (W * 4 + 1)] = 0; px.copy(raw, y * (W * 4 + 1) + 1, y * W * 4, (y + 1) * W * 4); }
const crcTable = Array.from({ length: 256 }, (_, n) => { let c = n; for (let k = 0; k < 8; k++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1; return c >>> 0; });
const crc = buf => { let c = 0xffffffff; for (const b of buf) c = crcTable[(c ^ b) & 255] ^ (c >>> 8); return (c ^ 0xffffffff) >>> 0; };
const chunk = (type, data) => {
  const len = Buffer.alloc(4); len.writeUInt32BE(data.length);
  const td = Buffer.concat([Buffer.from(type), data]);
  const c = Buffer.alloc(4); c.writeUInt32BE(crc(td));
  return Buffer.concat([len, td, c]);
};
const ihdr = Buffer.alloc(13); ihdr.writeUInt32BE(W, 0); ihdr.writeUInt32BE(H, 4); ihdr[8] = 8; ihdr[9] = 6;
const png = Buffer.concat([
  Buffer.from([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a]),
  chunk('IHDR', ihdr), chunk('IDAT', zlib.deflateSync(raw)), chunk('IEND', Buffer.alloc(0)),
]);
out('textures/entity/smoke_flyer.png', png);
