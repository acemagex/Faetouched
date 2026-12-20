// The arithmetic of Qualia's proposed tint modes, colourise and hue_shift (suite/qualia/docs/api-sketch-0.6.md, section
// 18, the addendum of 2026-12-03, B-102), run to measure the properties the addendum claims; its [proto] marks cite this
// file. Nothing loads it; the build's Recolour class and RecolourTest replace it once the slice is agreed.
//
//   node prototypes/qualia-tint-modes/recolour.js            every check (the full 16,777,216-colour round trip; a few seconds)
//   SKIP=1 node prototypes/qualia-tint-modes/recolour.js     without the full round trip
'use strict';
const ch = v => Math.min(255, Math.max(0, Math.floor(v * 255 + 0.5)));
function rgbToHsl(R, G, B) {
  const r = R / 255, g = G / 255, b = B / 255;
  const max = Math.max(r, g, b), min = Math.min(r, g, b);
  const L = (max + min) / 2;
  if (max === min) return [0, 0, L];
  const d = max - min;
  const S = L > 0.5 ? d / (2 - max - min) : d / (max + min);
  let H;
  if (max === r) H = (g - b) / d + (g < b ? 6 : 0);
  else if (max === g) H = (b - r) / d + 2;
  else H = (r - g) / d + 4;
  return [H * 60, S, L];
}
function hue2rgb(p, q, t) {
  if (t < 0) t += 1;
  if (t > 1) t -= 1;
  if (t < 1 / 6) return p + (q - p) * 6 * t;
  if (t < 1 / 2) return q;
  if (t < 2 / 3) return p + (q - p) * (2 / 3 - t) * 6;
  return p;
}
function hslToRgb(H, S, L) {
  if (S === 0) return [ch(L), ch(L), ch(L)];
  const q = L < 0.5 ? L * (1 + S) : L + S - L * S;
  const p = 2 * L - q;
  const h = H / 360;
  return [ch(hue2rgb(p, q, h + 1 / 3)), ch(hue2rgb(p, q, h)), ch(hue2rgb(p, q, h - 1 / 3))];
}
const luma = (R, G, B) => (2126 * R + 7152 * G + 722 * B) / 10000 / 255;
function colourise(px, colour) {
  const [Hc, Sc, Lc] = rgbToHsl(colour >> 16 & 255, colour >> 8 & 255, colour & 255);
  const Y = luma(px[0], px[1], px[2]);
  const m = 128 / 255;
  const L = Y <= m ? Y / m * Lc : Lc + (Y - m) / (1 - m) * (1 - Lc);
  return hslToRgb(Hc, Sc, L);
}
// The rule tried first and dropped (GIMP's Colorize lightness, l = 2 Lc - 1): it lifts black.
function colouriseGimp(px, colour) {
  const [Hc, Sc, Lc] = rgbToHsl(colour >> 16 & 255, colour >> 8 & 255, colour & 255);
  const l = 2 * Lc - 1;
  const Y = luma(px[0], px[1], px[2]);
  const L = l < 0 ? Y * (1 + l) : Y + (1 - Y) * l;
  return hslToRgb(Hc, Sc, L);
}
function hueShift(px, deg) {
  const [H, S, L] = rgbToHsl(px[0], px[1], px[2]);
  return hslToRgb(((H + deg) % 360 + 360) % 360, S, L);
}
// 1. round trip over every colour (hue_shift 0 and 360 identity)
let rt = 0, rt360 = 0;
for (let c = 0; c < (process.env.SKIP ? 0 : 1 << 24); c++) {
  const p = [c >> 16 & 255, c >> 8 & 255, c & 255];
  const a = hueShift(p, 0);
  if (a[0] !== p[0] || a[1] !== p[1] || a[2] !== p[2]) rt++;
  if ((c & 15) === 0) { const b = hueShift(p, 360); if (b[0] !== p[0] || b[1] !== p[1] || b[2] !== p[2]) rt360++; }
}
console.log('hue_shift 0, mismatches over all 16,777,216 colours:', rt, '; 360 over every 16th:', rt360);
// 2. greys unchanged by any shift
let greys = 0;
for (let v = 0; v < 256; v++) for (const d of [1, 90, 180, 270, -45]) { const o = hueShift([v, v, v], d); if (o[0] !== v || o[1] !== v || o[2] !== v) greys++; }
console.log('greys changed by hue_shift:', greys);
// 3. pure red + 120 = pure green, +240 = pure blue
console.log('red+120', hueShift([255, 0, 0], 120), 'red+240', hueShift([255, 0, 0], 240), 'red-120', hueShift([255, 0, 0], -120));
// 4. colourise: grey 128 vs the colour, worst channel difference over every 3rd colour
let worst = 0, worstC = 0;
for (let c = 0; c < 1 << 24; c += 3) {
  const o = colourise([128, 128, 128], c);
  const d = Math.max(Math.abs(o[0] - (c >> 16 & 255)), Math.abs(o[1] - (c >> 8 & 255)), Math.abs(o[2] - (c & 255)));
  if (d > worst) { worst = d; worstC = c; }
}
console.log('colourise grey 128 -> colour, worst channel difference:', worst, 'at #' + worstC.toString(16).padStart(6, '0'));
// 4b. the dropped GIMP rule on a black pixel under #3A7BD5, beside the chosen one
console.log('black px under #3A7BD5: GIMP rule', colouriseGimp([0, 0, 0], 0x3A7BD5), 'chosen rule', colourise([0, 0, 0], 0x3A7BD5));
// 5. black and white pixels, black and white colours
console.log('black px', colourise([0, 0, 0], 0x3A7BD5), 'white px', colourise([255, 255, 255], 0x3A7BD5), 'black colour', colourise([200, 100, 50], 0), 'white colour', colourise([200, 100, 50], 0xFFFFFF));
// 6. a grey colour gives a greyscale
const g = colourise([200, 100, 50], 0x808080); console.log('grey colour on (200,100,50):', g);
// 7. the H11 example: cow browns and white with #3A7BD5, three modes; degrees 190
const mul = (p, c) => [((p[0] * (c >> 16 & 255)) + 127) / 255 | 0, ((p[1] * (c >> 8 & 255)) + 127) / 255 | 0, ((p[2] * (c & 255)) + 127) / 255 | 0];
for (const p of [[0x4C, 0x3A, 0x2C], [0x6E, 0x55, 0x3E], [0xE6, 0xE6, 0xE6]]) {
  console.log('pixel', p, 'hue', rgbToHsl(...p)[0].toFixed(1), 'multiply', mul(p, 0x3A7BD5), 'colourise', colourise(p, 0x3A7BD5), 'hue_shift 190', hueShift(p, 190));
}
console.log('colour #3A7BD5 hsl', rgbToHsl(0x3A, 0x7B, 0xD5).map(v => +v.toFixed(3)));
