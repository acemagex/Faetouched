// Plays the picture: from the sheets of `paint.js`, how far loading is (0 to 1) and the time to one frame. It knows nothing of this
// castle, only of sheets; the game's player is the same thing in Java. Works in Node and in a browser alike.
//
//   sky, stars that twinkle, two strips of clouds, the moon (dark at first, full at the end), the castle, a strip of clouds before it,
//   and the small light that wakes the windows.
'use strict';
(function (root) {
  const clamp = (v, a = 0, b = 1) => Math.min(b, Math.max(a, v));
  const smooth = (k) => { const c = clamp(k); return c * c * (3 - 2 * c); };
  const BAYER = [0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5].map((v) => (v + 0.5) / 16);
  const lean = (x, y) => BAYER[(y & 3) * 4 + (x & 3)];
  const hash = (x, y, seed) => {
    let h = Math.imul(x, 0x27D4EB2D) ^ Math.imul(y, 0x165667B1) ^ Math.imul(seed, 0x9E3779B1);
    h = Math.imul(h ^ h >>> 15, 0x85EBCA6B);
    h = Math.imul(h ^ h >>> 13, 0xC2B2AE35);
    return ((h ^ h >>> 16) >>> 8) / (1 << 24);
  };

  /** The moon's dark seas, in parts of its radius: where, and how wide. */
  const SEAS = [[-0.34, -0.36, 0.4], [-0.1, -0.16, 0.26], [0.3, -0.3, 0.3], [-0.45, 0.12, 0.28], [0.16, 0.34, 0.24], [0.46, 0.1, 0.2], [-0.12, 0.62, 0.16]];

  class Player {
    /** @param sheets { sky, dark, full, gold, when, and the strips' names }: each { px } with four numbers to a pixel; about: picture.json */
    constructor(sheets, about) {
      Object.assign(this, { sheets, about, W: about.wide, H: about.high });
      this.glints = new Set(about.water.map(([x, y]) => y * this.W + x));
      // the small light's way: from window to window, and round the ring before it goes home into the gate
      const m = about.moon, way = about.windows.filter((w) => w.name !== 'rose').map((w) => ({ x: w.x, y: w.y, when: w.when }));
      for (let i = 0; i <= 12; i++) {
        const t = (75 + i * 24) * Math.PI / 180, R = m.r * 3.05;
        way.push({ x: m.x + Math.cos(t) * R, y: m.y - Math.sin(t) * R, when: 0.84 + 0.11 * i / 12 });
      }
      const rose = about.windows.find((w) => w.name === 'rose');
      if (rose) way.push({ x: rose.x, y: rose.y, when: 0.965 }, { x: rose.x, y: rose.y + 38, when: 1.0 });
      this.way = way;
    }

    /** Where the small light is. It eases from one window to the next in a shallow bow. */
    wisp(p, s) {
      const { way } = this;
      let i = 0;
      while (i < way.length - 2 && way[i + 1].when <= p) i++;
      const a = way[i], b = way[i + 1], k = smooth((p - a.when) / Math.max(1e-6, b.when - a.when)), bow = Math.min(9, Math.hypot(b.x - a.x, b.y - a.y) * 0.16) * Math.sin(k * Math.PI);
      return { x: a.x + (b.x - a.x) * k + Math.sin(s * 2.1) * 0.9, y: a.y + (b.y - a.y) * k - bow + Math.cos(s * 2.7) * 0.9 };
    }

    /**
     * @param out a buffer of wide * high * 4; the picture's middle column lies in its middle, the level line `level` rows from its top
     * @param p how far loading is, s the time in seconds
     */
    frame(out, wide, high, p, s, { level = high / 2 } = {}) {
      const { sheets, about, W, H } = this, left = Math.floor((W - wide) / 2), up = Math.round(H / 2 - level), m = about.moon, grown = smooth(p / 0.95);
      const sky = sheets.sky.px, dark = sheets.dark.px, full = sheets.full.px, gold = sheets.gold.px, when = sheets.when.px;
      const strip = about.strips.map((c, n) => ({ px: sheets[c.file].px, shift: Math.floor(s * c.speed), front: n === about.strips.length - 1 }));
      const dip = about.dip || { x: 0, wide: 1, deep: 0 }, sunk = Array.from({ length: W }, (_, X) => Math.round(dip.deep * smooth(1.25 - Math.abs(X - dip.x) / dip.wide)));
      for (let y = 0; y < high; y++) {
        const Y = clamp(y + up, 0, H - 1);
        for (let x = 0; x < wide; x++) {
          const X = clamp(x + left, 0, W - 1), i = (Y * W + X) * 4, o = (y * wide + x) * 4;
          let r = sky[i], g = sky[i + 1], b = sky[i + 2];
          // the moon's shine in the sky, in rings that grow with it
          const dx = X + 0.5 - m.x, dy = Y + 0.5 - m.y, d = Math.hypot(dx, dy) / m.r, shine = clamp(1.35 - d / (2.2 + 4.2 * grown)) * (0.14 + 0.86 * grown), ring = Math.floor(shine * 7 + lean(X, Y)) / 7;
          r += 46 * ring; g += 62 * ring; b += 84 * ring;
          for (const c of strip) {
            if (c.front) continue;
            const j = (Y * W + (X + c.shift) % W) * 4;
            if (!c.px[j + 3]) continue;
            const lit = 0.66 + 0.34 * grown;
            r = c.px[j] * lit; g = c.px[j + 1] * lit; b = c.px[j + 2] * lit;
          }
          if (d < 1) {
            // its dark part keeps a breath of light; the bright one grows from a sickle on the right, as the moon waxes
            const edge = Math.sqrt(1 - (dy / m.r) ** 2), cut = Math.cos(Math.PI * (0.16 + 0.86 * grown)) * edge, bright = dx / m.r > cut;
            let sea = 0;
            for (const [a, e, q] of SEAS) sea = Math.max(sea, 1 - Math.hypot(dx / m.r - a, dy / m.r - e) / q);
            const soft = sea * 2.2 + (lean(X, Y) - 0.5) * 0.9, rim = d > 0.84, c = bright ? soft > 0.95 ? [176, 198, 236] : soft > 0.3 ? [212, 226, 248] : rim ? [224, 234, 252] : [250, 252, 255] : rim ? [46, 62, 120] : soft > 0.5 ? [21, 31, 76] : [27, 39, 90];
            r = c[0]; g = c[1]; b = c[2];
          }
          if (dark[i + 3]) {
            r = dark[i] + (full[i] - dark[i]) * grown;
            g = dark[i + 1] + (full[i + 1] - dark[i + 1]) * grown;
            b = dark[i + 2] + (full[i + 2] - dark[i + 2]) * grown;
            const w = when[i];
            if (w < 255) {
              // it flares up as it wakes, and flickers a little from then on
              const age = (p - w / 250) * 42, k = smooth(age) * (1 + 0.35 * Math.max(0, 1 - Math.abs(age - 1.2)));
              if (k > 0) {
                const q = k * (0.95 + 0.05 * Math.sin(s * 3.1 + w * 1.7));
                r += (gold[i] - r) * q; g += (gold[i + 1] - g) * q; b += (gold[i + 2] - b) * q;
              }
            }
            if (this.glints.has(Y * W + X)) {
              const run = hash(X, Math.floor(Y / 2 - s * 11), 9);
              if (run < 0.3) { r += 60; g += 66; b += 50; } else if (run > 0.8) { r *= 0.78; g *= 0.82; b *= 0.9; }
            }
          }
          for (const c of strip) {
            if (!c.front) continue;
            // the clouds before the island sink where it floats, so that one sees what hangs under it
            const low = Y - sunk[X];
            if (low < 0) continue;
            const j = (low * W + (X + c.shift) % W) * 4;
            if (!c.px[j + 3]) continue;
            const lit = 0.72 + 0.28 * grown;
            r = c.px[j] * lit; g = c.px[j + 1] * lit; b = c.px[j + 2] * lit;
          }
          out[o] = clamp(r, 0, 255); out[o + 1] = clamp(g, 0, 255); out[o + 2] = clamp(b, 0, 255); out[o + 3] = 255;
        }
      }
      const spot = (X, Y, c, k) => {
        const x = Math.round(X) - left, y = Math.round(Y) - up;
        if (x < 0 || y < 0 || x >= wide || y >= high) return;
        const o = (y * wide + x) * 4;
        for (let n = 0; n < 3; n++) out[o + n] = Math.min(255, out[o + n] + (c[n] - out[o + n]) * k);
      };
      const covered = (X, Y) => dark[(Y * W + X) * 4 + 3] > 0 || Math.hypot(X - m.x, Y - m.y) < m.r + 1;
      for (const [x, y, size, phase, warm] of about.stars) {
        if (covered(x, y)) continue;
        const k = 0.35 + 0.65 * Math.abs(Math.sin(s * (0.5 + phase) + phase * 40)), near = clamp(Math.hypot(x - m.x, y - m.y) / m.r / 4.5 - 0.35 * grown), c = warm ? [255, 226, 178] : [214, 228, 255];
        spot(x, y, c, k * near * (size ? 0.95 : 0.55));
        if (size === 2) for (const [a, b] of [[1, 0], [-1, 0], [0, 1], [0, -1]]) if (!covered(x + a, y + b)) spot(x + a, y + b, c, k * near * 0.4);
      }
      if (p < 1) {
        // the small light, with a tail of where it just was
        for (let n = 14; n >= 0; n--) {
          const q = this.wisp(clamp(p - n * 0.0012), s - n * 0.045), k = (1 - n / 15) ** 1.6;
          spot(q.x, q.y, n < 3 ? [255, 252, 224] : [255, 214, 120], n ? k * 0.75 : 1);
          if (n === 0) for (const [a, b] of [[1, 0], [-1, 0], [0, 1], [0, -1]]) spot(q.x + a, q.y + b, [255, 232, 150], 0.8);
          if (n === 0) for (const [a, b] of [[1, 1], [-1, 1], [1, -1], [-1, -1], [2, 0], [-2, 0], [0, 2], [0, -2]]) spot(q.x + a, q.y + b, [255, 196, 96], 0.35);
        }
      }
      return out;
    }
  }

  if (typeof module !== 'undefined') module.exports = { Player };
  else root.Player = Player;
})(typeof window === 'undefined' ? globalThis : window);
