#!/usr/bin/env node
// Sign outlines for Highlight, drawn where Amendments draws the sign (B-128).
//
// Highlight (through Resourceful Lib) replaces the block outline of vanilla-wood
// signs with line boxes from `assets/minecraft/resourcefullib/highlights/`,
// traced where vanilla's renderer draws the board. Amendments' `pixel_consistent`
// signs (on in this pack) are block models whose board sits 1 1/3 px lower, so
// the outline floated above the sign. This writes the five shape files Highlight's
// sign entries point at, from Amendments' models as read from the installed jar,
// into KubeJS's assets, which load above the mods' resources.
//
// Usage (from the main folder or a task folder):
//   node tools/sign-outlines.js           write the five files, then run the checks
//   node tools/sign-outlines.js --check   compare the files on disk with what it would write
//
// Both modes run three checks and stop on any failure:
//   1. control: Highlight's own files equal vanilla's renderer, for every rotation
//      of every wood Highlight lists (this pins the rotation conventions below);
//   2. orientation: Amendments' board faces the way vanilla's does, all 16 rotations
//      (this pins the model element rotation's sign);
//   3. the new outlines, turned as Highlight turns them for each wood and rotation,
//      equal Amendments' drawn boxes turned by its blockstate, every case.
// It refuses to run when Amendments' models or blockstates are not the shape it
// was written for, so an Amendments update is noticed, not silently mis-drawn.
//
// The files are tied to `[sign] pixel_consistent = true` and an empty
// `sign_blacklist` in amendments-client.toml: if either changes, vanilla draws
// those signs again and these outlines are 1 1/3 px too low. It warns if so.
//
// Rotation conventions, from the 1.21.1 bytecode (B-128 report):
//   - blockstate `y` and Highlight's `rotation.y`: BlockModelRotation,
//     rotateYXZ(-y deg, ...): a right-hand turn by -y about the block's centre;
//   - model element `rotation.angle` about y: FaceBakery, rotationAxis(+angle):
//     a right-hand turn by +angle about the element's origin;
//   - vanilla's SignRenderer: translate(0.5, 0.5, 0.5), turn by -getYRotationDegrees
//     (rotation x 22.5, or the wall facing's toYRot), wall signs then translate
//     (0, -0.3125, -0.4375), then scale (2/3, -2/3, -2/3); board
//     addBox(-12, -14, -1, 24, 12, 2), stick addBox(-1, -2, -1, 2, 14, 2).

const fs = require('fs');
const path = require('path');
const jar = require('./jar.js');

const ROOT = path.join(__dirname, '..');
const OUT = path.join(ROOT, 'minecraft', 'kubejs', 'assets', 'minecraft', 'resourcefullib', 'highlights');
const CONFIG = path.join(ROOT, 'minecraft', 'config', 'amendments-client.toml');
const BOM = new RegExp('^' + String.fromCharCode(0xfeff)); // built, not typed: the editing tools turned the escape into a raw byte
const TOL = 1e-3; // blocks: 1/62 px; Highlight's own numbers are off by up to 2e-5

function fail(msg) {
  console.error(`sign-outlines: ${msg}`);
  process.exit(1);
}

// ---- jars ----

function openJar(prefix) {
  const file = jar.findJar(prefix);
  const buf = fs.readFileSync(file);
  const entries = new Map(jar.readEntries(buf).map((e) => [e.name, e]));
  return {
    file: path.basename(file),
    names: [...entries.keys()],
    json(name) {
      const e = entries.get(name);
      if (!e) fail(`${path.basename(file)} has no ${name}`);
      return JSON.parse(jar.readEntry(buf, e).toString('utf8').replace(BOM, ''));
    },
  };
}

// ---- geometry ----

function turn([x, y, z], deg, ox = 0.5, oz = 0.5) {
  // right-hand turn about +Y: +x goes to -z
  const t = (deg * Math.PI) / 180;
  const c = Math.cos(t);
  const s = Math.sin(t);
  const dx = x - ox;
  const dz = z - oz;
  return [ox + dx * c + dz * s, y, oz - dx * s + dz * c];
}

function corners(from, to) {
  const out = [];
  for (const y of [from[1], to[1]]) for (const z of [from[2], to[2]]) for (const x of [from[0], to[0]]) out.push([x, y, z]);
  return out; // index bits: x=1, z=2, y=4
}

// The 12 edges of a box from its 8 corners (in the order corners() gives),
// bottom four, top four, then the uprights, as Highlight's own files list them.
function edges(c) {
  const pairs = [[0, 2], [0, 1], [1, 3], [2, 3], [4, 6], [4, 5], [5, 7], [6, 7], [6, 2], [4, 0], [5, 1], [7, 3]];
  return pairs.map(([a, b]) => [...c[a], ...c[b]]);
}

function near(a, b) {
  return Math.abs(a[0] - b[0]) < TOL && Math.abs(a[1] - b[1]) < TOL && Math.abs(a[2] - b[2]) < TOL;
}

function sameEdge(e, f) {
  const a = e.slice(0, 3), b = e.slice(3), c = f.slice(0, 3), d = f.slice(3);
  return (near(a, c) && near(b, d)) || (near(a, d) && near(b, c));
}

// Two edge lists describe the same outline: every edge has a partner, one to one.
function sameEdges(A, B) {
  if (A.length !== B.length) return false;
  const used = new Array(B.length).fill(false);
  for (const e of A) {
    const i = B.findIndex((f, j) => !used[j] && sameEdge(e, f));
    if (i < 0) return false;
    used[i] = true;
  }
  return true;
}

const lineAt = (l, f) => [...f(l.slice(0, 3)), ...f(l.slice(3))];

// ---- Amendments ----

// What this script was written for (Amendments 1.21-2.3.1). A change here means
// Amendments redrew its signs: recheck B-128's numbers before updating these.
const EXPECTED = {
  post: { from: [7, 0, 7], to: [9, 7, 9] },
  board: { from: [0, 7, 7], to: [16, 16, 9] },
  angles: [0, -22.5, -45, 22.5], // sign_0 .. sign_3
  wall: { from: [0, 4, 14], to: [16, 13, 16] },
};

function readAmendments() {
  const a = openJar('amendments');
  const eq = (x, y) => JSON.stringify(x) === JSON.stringify(y);
  const shapes = [];
  for (let k = 0; k < 4; k++) {
    const leaf = a.json(`assets/amendments/models/block/signs/sign_oak_${k}.json`);
    if (leaf.parent !== `amendments:block/signs/sign_${k}` || leaf.elements) fail(`Amendments' sign_oak_${k} no longer just re-textures sign_${k}`);
    const m = a.json(`assets/amendments/models/block/signs/sign_${k}.json`);
    const els = m.elements || [];
    if (els.length !== 2) fail(`Amendments' sign_${k} has ${els.length} elements, expected 2 (post, board)`);
    const boxes = els.map((el, i) => {
      const want = i === 0 ? EXPECTED.post : EXPECTED.board;
      if (!eq(el.from, want.from) || !eq(el.to, want.to)) fail(`Amendments' sign_${k} element ${i} is ${JSON.stringify([el.from, el.to])}, expected ${JSON.stringify([want.from, want.to])}`);
      const r = el.rotation || { angle: 0, axis: 'y', origin: [8, 8, 8] };
      if (r.rescale) fail(`Amendments' sign_${k} element ${i} rescales`);
      if (r.angle !== 0 && r.axis !== 'y') fail(`Amendments' sign_${k} element ${i} turns about ${r.axis}`);
      if (r.angle !== EXPECTED.angles[k]) fail(`Amendments' sign_${k} element ${i} turns ${r.angle} deg, expected ${EXPECTED.angles[k]}`);
      if (r.angle !== 0 && (r.origin[0] !== 8 || r.origin[2] !== 8)) fail(`Amendments' sign_${k} element ${i} turns about ${r.origin}, expected the block's centre`);
      return { from: el.from.map((v) => v / 16), to: el.to.map((v) => v / 16), angle: r.angle };
    });
    shapes.push(boxes);
  }
  const wleaf = a.json('assets/amendments/models/block/signs/sign_oak_wall.json');
  if (wleaf.parent !== 'amendments:block/signs/sign_wall' || wleaf.elements) fail(`Amendments' sign_oak_wall no longer just re-textures sign_wall`);
  const wm = a.json('assets/amendments/models/block/signs/sign_wall.json');
  if ((wm.elements || []).length !== 1) fail(`Amendments' sign_wall has ${(wm.elements || []).length} elements, expected 1`);
  const we = wm.elements[0];
  if (!eq(we.from, EXPECTED.wall.from) || !eq(we.to, EXPECTED.wall.to)) fail(`Amendments' sign_wall is ${JSON.stringify([we.from, we.to])}, expected ${JSON.stringify([EXPECTED.wall.from, EXPECTED.wall.to])}`);
  if (we.rotation && we.rotation.angle !== 0) fail(`Amendments' sign_wall element turns ${we.rotation.angle} deg`);
  const wall = { from: we.from.map((v) => v / 16), to: we.to.map((v) => v / 16), angle: 0 };

  // Every wood's blockstate is these two templates with "sign_oak" replaced
  // (ClientResourceGenerator), so one mapping covers them all.
  const bs = a.json('assets/amendments/blockstates/sign_oak.json').variants || {};
  const standing = [];
  for (let r = 0; r < 16; r++) {
    const v = bs[`rotation=${r}`];
    const m = v && /^amendments:block\/signs\/sign_oak_([0-3])$/.exec(v.model);
    if (!m || v.x || ![0, 90, 180, 270].includes(v.y || 0)) fail(`Amendments' sign_oak blockstate, rotation=${r}: ${JSON.stringify(v)} is not a sign_oak_N model with a y turn`);
    standing.push({ k: Number(m[1]), y: v.y || 0 });
  }
  if (Object.keys(bs).length !== 16) fail(`Amendments' sign_oak blockstate has ${Object.keys(bs).length} variants, expected 16`);
  const wbs = a.json('assets/amendments/blockstates/sign_oak_wall.json').variants || {};
  const walls = {};
  for (const f of ['north', 'east', 'south', 'west']) {
    const v = wbs[`facing=${f}`];
    if (!v || v.model !== 'amendments:block/signs/sign_oak_wall' || v.x || ![0, 90, 180, 270].includes(v.y || 0)) fail(`Amendments' sign_oak_wall blockstate, facing=${f}: ${JSON.stringify(v)}`);
    walls[f] = v.y || 0;
  }
  if (Object.keys(wbs).length !== 4) fail(`Amendments' sign_oak_wall blockstate has ${Object.keys(wbs).length} variants, expected 4`);
  return { file: a.file, shapes, wall, standing, walls };
}

// Edges of a model box: element turn about its origin (the centre here), then the blockstate's.
function modelEdges(box, blockY) {
  return edges(corners(box.from, box.to)).map((l) => lineAt(l, (p) => turn(turn(p, box.angle), -blockY)));
}

function amendmentsStanding(am, r) {
  const { k, y } = am.standing[r];
  return am.shapes[k].flatMap((b) => modelEdges(b, y));
}
const amendmentsWall = (am, f) => modelEdges(am.wall, am.walls[f]);

// ---- vanilla's renderer ----

const S = 2 / 3;
const TO_Y_ROT = { south: 0, west: 90, north: 180, east: 270 };

function vanillaEdges(deg, wall) {
  const boxes = [[-12, -14, -1, 24, 12, 2]];
  if (!wall) boxes.push([-1, -2, -1, 2, 14, 2]);
  return boxes.flatMap(([x, y, z, w, h, d]) => edges(corners([x, y, z], [x + w, y + h, z + d])).map((l) => lineAt(l, (p) => {
    let q = [(p[0] / 16) * S, (-p[1] / 16) * S, (-p[2] / 16) * S];
    if (wall) q = [q[0], q[1] - 0.3125, q[2] - 0.4375];
    q = turn(q, -deg, 0, 0);
    return [q[0] + 0.5, q[1] + 0.5, q[2] + 0.5];
  })));
}

// The direction of the board's long side, in degrees mod 180.
function axisAngle(v) {
  return ((Math.atan2(-v[2], v[0]) * 180) / Math.PI + 360) % 180;
}

// ---- Highlight ----

function readHighlight() {
  const h = openJar('highlight');
  const dir = 'assets/minecraft/resourcefullib/highlights/';
  const shapes = {};
  const woods = {};
  for (const name of h.names) {
    if (!name.startsWith(dir) || !name.endsWith('.json')) continue;
    const base = name.slice(dir.length, -5);
    const m = /^(.+?)_(wall_)?sign$/.exec(base);
    if (/^(sign_shape_\d|wall_sign_shape)$/.test(base)) shapes[base] = h.json(name).lines;
    if (!m || /^sign_shape|wall_sign_shape/.test(base)) continue;
    const variants = h.json(name).variants || {};
    const map = {};
    for (const [key, v] of Object.entries(variants)) {
      const sm = /^minecraft:(sign_shape_[0-3]|wall_sign_shape)$/.exec(v.highlight || '');
      if (!sm) fail(`Highlight's ${base} points at ${v.highlight}, not one of the five sign shapes`);
      if (v.translation && v.translation.some((t) => t !== 0)) fail(`Highlight's ${base} ${key} has a translation`);
      if (v.rotation && v.rotation.x) fail(`Highlight's ${base} ${key} has an x turn`);
      map[key] = { shape: sm[1], y: (v.rotation && v.rotation.y) || 0 };
    }
    (woods[m[1]] = woods[m[1]] || {})[m[2] ? 'wall' : 'standing'] = map;
  }
  for (const [w, m] of Object.entries(woods)) {
    if (!m.standing || Object.keys(m.standing).length !== 16) fail(`Highlight's ${w}_sign does not cover the 16 rotations`);
    if (!m.wall || Object.keys(m.wall).length !== 4) fail(`Highlight's ${w}_wall_sign does not cover the 4 facings`);
  }
  for (const s of ['sign_shape_0', 'sign_shape_1', 'sign_shape_2', 'sign_shape_3', 'wall_sign_shape']) if (!shapes[s]) fail(`Highlight has no ${s}`);
  return { file: h.file, shapes, woods };
}

// Lines as Highlight draws them: turned like BlockModelRotation about (0.5, 0, 0.5).
const highlightAt = (lines, y) => lines.map((l) => lineAt(l, (p) => turn(p, -y)));

// ---- the five files ----

function round(v) {
  const r = Math.round(v * 1e7) / 1e7;
  return Object.is(r, -0) ? 0 : r;
}

function render(lines) {
  const body = lines.map((l) => `    [${l.map(round).join(', ')}]`).join(',\n');
  return `{\n  "lines": [\n${body}\n  ]\n}\n`;
}

// Highlight draws rotation k (0-3) with sign_shape_k unturned, and the wall facing
// north with wall_sign_shape unturned (checked below), so each file is Amendments'
// drawn boxes for that case.
function build(am, hl) {
  const oak = hl.woods.oak;
  const out = {};
  for (let k = 0; k < 4; k++) {
    const v = oak.standing[`rotation=${k}`];
    if (v.shape !== `sign_shape_${k}`) fail(`Highlight's oak_sign rotation=${k} uses ${v.shape}`);
    out[`sign_shape_${k}`] = highlightAt(amendmentsStanding(am, k), -v.y);
  }
  const w = oak.wall['facing=north'];
  out.wall_sign_shape = highlightAt(amendmentsWall(am, 'north'), -w.y);
  return out;
}

// ---- checks ----

function checks(am, hl, lines) {
  const problems = [];
  let control = 0, cases = 0;
  for (const [wood, m] of Object.entries(hl.woods)) {
    for (let r = 0; r < 16; r++) {
      const v = m.standing[`rotation=${r}`];
      if (!sameEdges(highlightAt(hl.shapes[v.shape], v.y), vanillaEdges(r * 22.5, false))) problems.push(`control: Highlight's ${wood}_sign rotation=${r} is not vanilla's board`);
      else control++;
      if (!sameEdges(highlightAt(lines[v.shape], v.y), amendmentsStanding(am, r))) problems.push(`${wood}_sign rotation=${r}: the outline is not Amendments' sign`);
      else cases++;
    }
    for (const f of ['north', 'east', 'south', 'west']) {
      const v = m.wall[`facing=${f}`];
      if (!sameEdges(highlightAt(hl.shapes[v.shape], v.y), vanillaEdges(TO_Y_ROT[f], true))) problems.push(`control: Highlight's ${wood}_wall_sign facing=${f} is not vanilla's board`);
      else control++;
      if (!sameEdges(highlightAt(lines[v.shape], v.y), amendmentsWall(am, f))) problems.push(`${wood}_wall_sign facing=${f}: the outline is not Amendments' sign`);
      else cases++;
    }
  }
  let facing = 0;
  for (let r = 0; r < 16; r++) {
    // The board's bottom x-edge, through the same code that builds the outlines.
    const { k, y } = am.standing[r];
    const e = modelEdges(am.shapes[k][1], y)[1];
    const a = [e[3] - e[0], 0, e[5] - e[2]];
    const v = turn([1, 0, 0], -r * 22.5, 0, 0);
    const d = Math.abs(axisAngle(a) - axisAngle(v));
    if (Math.min(d, 180 - d) > 0.01) problems.push(`orientation: Amendments' rotation=${r} board lies at ${axisAngle(a).toFixed(1)} deg, vanilla's at ${axisAngle(v).toFixed(1)}`);
    else facing++;
  }
  const n = Object.keys(hl.woods).length;
  return { problems, summary: `${n} woods (${Object.keys(hl.woods).sort().join(', ')}): control ${control}/${n * 20} (Highlight's own files = vanilla's renderer), orientation ${facing}/16, new outlines ${cases}/${n * 20} (16 rotations + 4 facings each) = Amendments' drawn sign` };
}

function configWarnings() {
  let text;
  try { text = fs.readFileSync(CONFIG, 'utf8'); } catch { return [`can't read ${path.relative(ROOT, CONFIG)}: the outlines assume pixel_consistent = true and an empty sign_blacklist`]; }
  const sign = (/^\[sign\]([\s\S]*?)(^\[|$(?![\s\S]))/m.exec(text) || [])[1] || '';
  const out = [];
  if (!/^\s*pixel_consistent\s*=\s*true\s*$/m.test(sign)) out.push('amendments-client.toml: [sign] pixel_consistent is not true, so vanilla draws signs and these outlines sit 1 1/3 px too low');
  if (!/^\s*sign_blacklist\s*=\s*\[\s*\]\s*$/m.test(sign)) out.push('amendments-client.toml: [sign] sign_blacklist is not empty, so the listed signs are drawn by vanilla and their outlines sit 1 1/3 px too low');
  return out;
}

function main() {
  const check = process.argv.includes('--check');
  const am = readAmendments();
  const hl = readHighlight();
  const lines = build(am, hl);
  const { problems, summary } = checks(am, hl, lines);
  console.log(`sign-outlines: ${am.file}, ${hl.file}`);
  console.log(`  ${summary}`);
  for (const w of configWarnings()) console.log(`  WARNING: ${w}`);
  if (problems.length) {
    for (const p of problems) console.error(`  ${p}`);
    fail(`${problems.length} check(s) failed; nothing written`);
  }
  const files = Object.entries(lines).map(([name, l]) => [path.join(OUT, `${name}.json`), render(l)]);
  if (check) {
    const stale = files.filter(([f, text]) => !fs.existsSync(f) || fs.readFileSync(f, 'utf8') !== text);
    for (const [f] of stale) console.error(`  differs or missing: ${path.relative(ROOT, f)}`);
    if (stale.length) fail(`${stale.length} of ${files.length} files out of date; run node tools/sign-outlines.js`);
    console.log(`  all ${files.length} files match`);
    return;
  }
  fs.mkdirSync(OUT, { recursive: true });
  for (const [f, text] of files) fs.writeFileSync(f, text);
  console.log(`  wrote ${files.length} files to ${path.relative(ROOT, OUT)}`);
}

main();
