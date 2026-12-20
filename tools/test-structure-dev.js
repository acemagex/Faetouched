// Tests tools/structure-dev.js on the fae treehouse village spec and on broken copies of it: the NBT round
// trip, a real structure file from an installed jar, the plan's joins and gaps, spec validation, the
// generated functions, and export's comparison. Writes nothing into the pack.
//
//   node tools/test-structure-dev.js
'use strict';
const assert = require('assert');
const fs = require('fs');
const os = require('os');
const path = require('path');

const REPO = path.join(__dirname, '..');
const SPEC = path.join(REPO, 'structures', 'fae_treehouse_village', 'spec.json');
// layout and export write under STRUCTURE_DEV_ROOT: a fresh folder per run, never the pack. Nothing is deleted.
const TMP = path.join(os.tmpdir(), 'faetouched-structure-dev-test', String(Date.now()));
process.env.STRUCTURE_DEV_ROOT = TMP;
const sd = require('./structure-dev');
const TMP_SPEC = path.join(TMP, 'structures', 'fae_treehouse_village', 'spec.json');
fs.mkdirSync(path.dirname(TMP_SPEC), { recursive: true });
fs.copyFileSync(SPEC, TMP_SPEC);
const quiet = fn => { const log = console.log; const out = []; console.log = (...a) => out.push(a.join(' ')); try { return { code: fn(), out: out.join('\n') }; } finally { console.log = log; } };

let pass = 0;
let fail = 0;
function test(name, fn) {
  try {
    const note = fn();
    pass++;
    console.log(`PASS ${name}${note ? ' (' + note + ')' : ''}`);
  } catch (e) {
    fail++;
    console.log(`FAIL ${name}: ${e.message}`);
  }
}
const fresh = () => sd.loadSpec(SPEC);
const clone = o => JSON.parse(JSON.stringify(o));

test('the village spec validates and its plan has no problems', () => {
  const spec = fresh();
  assert.deepStrictEqual(sd.validateSpec(spec), []);
  const plan = sd.computePlan(spec);
  assert.deepStrictEqual(plan.problems, []);
  assert.strictEqual(plan.boxes.length, Object.keys(spec.pieces).length);
  return `${plan.boxes.length} boxes, ${plan.links.length} links`;
});

test('every plan link joins facing jigsaws along one axis, at least gap+1 apart', () => {
  const spec = fresh();
  const plan = sd.computePlan(spec);
  const at = new Map(plan.boxes.map(b => [b.piece, b]));
  let n = 0;
  for (const entry of spec.plan.slice(1)) {
    const [pn, pl] = entry.to.split('.');
    const pj = spec.pieces[pn].jigsaws[pl];
    const cj = spec.pieces[entry.piece].jigsaws[entry.via];
    const pw = at.get(pn).min.map((v, i) => v + pj.at[i]);
    const cw = at.get(entry.piece).min.map((v, i) => v + cj.at[i]);
    const d = sd.DIRS[pj.facing];
    const delta = cw.map((v, i) => v - pw[i]);
    const axis = d.findIndex(v => v !== 0);
    delta.forEach((v, i) => { if (i !== axis) assert.strictEqual(v, 0, `${entry.piece}: off axis`); });
    assert.ok(delta[axis] * d[axis] >= spec.gap + 1, `${entry.piece}: only ${delta[axis]} apart`);
    assert.strictEqual(cj.facing, sd.OPPOSITE[pj.facing]);
    n++;
  }
  return `${n} joins`;
});

test('a join that would need a rotation is refused (control)', () => {
  const spec = fresh();
  spec.plan.find(e => e.piece === 'deck/wide').to = 'trunk/a.mount_n'; // deck/wide's root faces west
  const plan = sd.computePlan(spec);
  assert.ok(plan.problems.some(p => p.includes('never rotates')), plan.problems.join('; '));
});

test('a join whose target doesn\'t name the child is refused (control)', () => {
  const spec = fresh();
  spec.plan.find(e => e.piece === 'house/cottage').via = 'floor';
  spec.connectors.house_pad.target = 'deck_root';
  const plan = sd.computePlan(spec);
  assert.ok(plan.problems.some(p => p.includes('would never join')), plan.problems.join('; '));
});

test('overlapping boxes are refused (control)', () => {
  const spec = fresh();
  spec.gap = 2;
  spec.pieces['bridge/short'].size = [9, 3, 30];
  spec.pieces['bridge/short'].jigsaws.end_w.at = [0, 0, 1];
  spec.pieces['bridge/short'].jigsaws.end_e.at = [8, 0, 1];
  const plan = sd.computePlan(spec);
  assert.ok(plan.problems.some(p => p.includes('overlap')), 'no overlap reported: ' + plan.problems.join('; '));
});

test('validation catches the broken cases', () => {
  const base = fresh();
  const cases = [
    [s => { s.pieces['house/hall'].size = [49, 8, 9]; }, 'over the structure block'],
    [s => { s.pieces['deck/small'].jigsaws.edge_w.at = [1, 0, 3]; }, 'not on that face'],
    [s => { s.pieces['deck/small'].jigsaws.edge_w.at = [0, 0, 99]; }, 'outside the box'],
    [s => { s.pieces['deck/small'].jigsaws.edge_w.facing = 'sideways'; }, 'facing must be'],
    [s => { s.pieces['deck/small'].jigsaws.edge_w.use = 'nope'; }, 'unknown connector'],
    [s => { delete s.pieces['bridge/short'].levels; }, 'has no levels'],
    [s => { s.pieces['trunk/a'].jigsaws.top.pool = { l1: 'trunks_l2' }; }, 'no entry for level l2'],
    [s => { s.connectors.bridge.target = 'bridgee'; }, 'no connector\'s name'],
    [s => { s.pieces['path/cross'].shape.push(['blob', 'minecraft:stone', [0, 0, 0], [1, 1, 1]]); }, 'must be ["fill"'],
    [s => { s.gap = 1; }, 'gap'],
  ];
  for (const [mutate, expect] of cases) {
    const s = clone(base);
    mutate(s);
    const problems = sd.validateSpec(s);
    assert.ok(problems.some(p => p.includes(expect)), `expected "${expect}", got: ${problems.join('; ') || 'none'}`);
  }
  return `${cases.length} cases`;
});

test('placeholders round-trip: size, jigsaws and connector data read back as the spec says', () => {
  const spec = fresh();
  for (const name of Object.keys(spec.pieces)) {
    const piece = sd.readPiece(sd.placeholderNbt(spec, name));
    assert.strictEqual(piece.dataVersion, 3955);
    assert.deepStrictEqual(sd.comparePiece(spec, name, piece), [], name);
    assert.strictEqual(piece.jigsaws.length, Object.keys(spec.pieces[name].jigsaws).length, name);
    assert.ok(piece.blockCount > piece.jigsaws.length, name + ': no shape blocks');
  }
  return `${Object.keys(spec.pieces).length} pieces`;
});

test('comparison notices a changed size, a moved jigsaw and a renamed one (control)', () => {
  const spec = fresh();
  const piece = sd.readPiece(sd.placeholderNbt(spec, 'deck/small'));
  piece.size = [9, 9, 9];
  piece.jigsaws[0].at = [8, 8, 8];
  piece.jigsaws[1].name = 'faetouched:fae_treehouse_village/other';
  const diffs = sd.comparePiece(spec, 'deck/small', piece);
  assert.ok(diffs.some(d => d.startsWith('size')), diffs.join('; '));
  assert.ok(diffs.some(d => d.includes('missing')), diffs.join('; '));
  assert.ok(diffs.some(d => d.includes('extra jigsaw')), diffs.join('; '));
  assert.ok(diffs.some(d => d.includes('name')), diffs.join('; '));
});

test('placeholder jigsaws carry vanilla\'s fields and orientations', () => {
  const spec = fresh();
  const root = sd.readNbt(sd.placeholderNbt(spec, 'trunk/a'));
  assert.deepStrictEqual(Object.keys(root).sort(), ['DataVersion', 'blocks', 'entities', 'palette', 'size']);
  const jig = root.blocks.filter(b => root.palette[b.state].Name === 'minecraft:jigsaw');
  assert.strictEqual(jig.length, 6);
  for (const b of jig) {
    assert.deepStrictEqual(Object.keys(b.nbt).sort(), ['final_state', 'id', 'joint', 'name', 'placement_priority', 'pool', 'selection_priority', 'target']);
    assert.ok(/^(north|south|east|west)_up$|^(up|down)_north$/.test(root.palette[b.state].Properties.orientation));
  }
  const top = jig.find(b => b.pos.join(',') === '6,9,6');
  assert.strictEqual(root.palette[top.state].Properties.orientation, 'up_north');
  assert.strictEqual(top.nbt.pool, 'faetouched:fae_treehouse_village/by_level');
  const mount = jig.find(b => b.pos.join(',') === '6,0,0');
  assert.strictEqual(mount.nbt.pool, 'faetouched:fae_treehouse_village/decks_level');
  assert.strictEqual(mount.nbt.target, 'faetouched:fae_treehouse_village/deck_root');
});

test('reads a real structure file from an installed jar', () => {
  const jarPath = path.join(REPO, 'minecraft', 'mods', 'YungsBetterNetherFortresses-1.21.1-NeoForge-3.1.5.jar');
  if (!fs.existsSync(jarPath)) return 'skipped: jar not present';
  const jar = require('./jar.js');
  const buf = fs.readFileSync(jarPath);
  const e = jar.readEntries(buf).find(x => x.name.endsWith('keep/keep_left_side.nbt'));
  assert.ok(e, 'entry not found');
  const piece = sd.readPiece(jar.readEntry(buf, e));
  assert.deepStrictEqual(piece.size, [10, 32, 9]);
  assert.ok(piece.jigsaws.some(j => j.name === 'betterfortresses:keep_left_side' && j.facing === 'south'));
  return `${piece.blockCount} blocks, ${piece.jigsaws.length} jigsaws`;
});

test('generated functions: a structure block, plate and sign per box, a place per box, chains on links', () => {
  const spec = fresh();
  const plan = sd.computePlan(spec);
  const t = sd.functionTexts(spec, plan);
  const build = t['build.mcfunction'].split('\n');
  const n = Object.keys(spec.pieces).length;
  assert.strictEqual(build.filter(l => l.includes('minecraft:structure_block[mode=save]')).length, n);
  assert.strictEqual(build.filter(l => l.includes('minecraft:glass')).length, n);
  assert.strictEqual(build.filter(l => l.includes('minecraft:oak_sign')).length, n);
  assert.ok(build.some(l => l.includes('name:"faetouched:fae_treehouse_village/trunk/a"') && l.includes('sizeX:13,sizeY:10,sizeZ:13')));
  assert.ok(build.some(l => l.includes('minecraft:chain[axis=y]')), 'no vertical chain');
  const fill = t['fill.mcfunction'].split('\n').filter(l => l.startsWith('place template '));
  assert.strictEqual(fill.length, n);
  assert.ok(t['layout.mcfunction'].includes('schedule function faetouched:dev/fae_treehouse_village/build 2s'));
});

test('a house standing in its deck is pulled clear of the deck box in the plan', () => {
  const spec = fresh();
  const plan = sd.computePlan(spec);
  const deck = plan.boxes.find(b => b.piece === 'deck/small');
  const house = plan.boxes.find(b => b.piece === 'house/cottage');
  assert.ok(house.min[1] >= deck.min[1] + deck.size[1] + spec.gap, `house at y ${house.min[1]}, deck top ${deck.min[1] + deck.size[1]}`);
});

test('layout writes into the test root only, and never overwrites the author\'s piece, even when forced', () => {
  assert.ok(sd.REPO === path.resolve(TMP), 'tool root is not the test folder: ' + sd.REPO);
  const spec = sd.loadSpec(TMP_SPEC);
  assert.strictEqual(quiet(() => sd.cmdLayout(spec, {})).code, 0);
  const names = Object.keys(spec.pieces);
  names.forEach(n => assert.ok(fs.existsSync(sd.piecePath(spec, n)), 'missing ' + n));
  const authorFile = sd.piecePath(spec, 'deck/small');
  fs.writeFileSync(authorFile, Buffer.from('author bytes'));
  const m = JSON.parse(fs.readFileSync(sd.manifestPath(spec), 'utf8'));
  m.pieces['deck/small'].source = 'author';
  fs.writeFileSync(sd.manifestPath(spec), JSON.stringify(m));
  const otherFile = sd.piecePath(spec, 'deck/wide');
  fs.writeFileSync(otherFile, Buffer.from('stale placeholder'));
  quiet(() => sd.cmdLayout(spec, { force: true }));
  assert.strictEqual(fs.readFileSync(authorFile, 'utf8'), 'author bytes', 'author piece overwritten');
  assert.notStrictEqual(fs.readFileSync(otherFile, 'utf8'), 'stale placeholder', 'forced placeholder not rewritten (control)');
  return `${names.length} pieces`;
});

test('a corrupt manifest stops layout instead of being treated as empty', () => {
  const spec = sd.loadSpec(TMP_SPEC);
  const good = fs.readFileSync(sd.manifestPath(spec), 'utf8');
  fs.writeFileSync(sd.manifestPath(spec), '{ not json');
  try {
    assert.throws(() => quiet(() => sd.cmdLayout(spec, { force: true })), /not valid JSON/);
  } finally { fs.writeFileSync(sd.manifestPath(spec), good); }
});

test('export: skips untouched placeholders, copies a matching build, refuses a mismatch unless --accept', () => {
  const spec = sd.loadSpec(TMP_SPEC);
  const saveDir = path.join(TMP, 'minecraft', 'saves', 'Dev', 'generated', 'faetouched', 'structures', 'fae_treehouse_village');
  const save = (name, buf) => { const f = path.join(saveDir, ...name.split('/')) + '.nbt'; fs.mkdirSync(path.dirname(f), { recursive: true }); fs.writeFileSync(f, buf); };
  // Untouched: the placeholder itself.
  save('crown/round', sd.placeholderNbt(spec, 'crown/round'));
  // A build that keeps the connectors: the placeholder with one shape op more.
  const built = JSON.parse(JSON.stringify(spec));
  built.pieces['path/cross'].shape.push(['fill', 'minecraft:moss_block', [0, 1, 0], [0, 1, 0]]);
  save('path/cross', sd.placeholderNbt(built, 'path/cross'));
  // A build that moved a doorway.
  const moved = JSON.parse(JSON.stringify(spec));
  moved.pieces['bridge/short'].jigsaws.end_w.at = [0, 0, 0];
  save('bridge/short', sd.placeholderNbt(moved, 'bridge/short'));
  const before = { crown: fs.readFileSync(sd.piecePath(spec, 'crown/round')), bridge: fs.readFileSync(sd.piecePath(spec, 'bridge/short')) };
  const r = quiet(() => sd.cmdExport(spec, { world: 'Dev' }));
  assert.strictEqual(r.code, 1, r.out);
  assert.ok(/crown\/round: unchanged placeholder, skipped/.test(r.out), r.out);
  assert.ok(/path\/cross: copied, matches the spec/.test(r.out), r.out);
  assert.ok(/bridge\/short: NOT copied/.test(r.out), r.out);
  let m = JSON.parse(fs.readFileSync(sd.manifestPath(spec), 'utf8'));
  assert.strictEqual(m.pieces['crown/round'].source, 'placeholder');
  assert.strictEqual(m.pieces['path/cross'].source, 'author');
  assert.strictEqual(m.pieces['bridge/short'].source, 'placeholder');
  assert.ok(fs.readFileSync(sd.piecePath(spec, 'bridge/short')).equals(before.bridge), 'refused piece was written');
  assert.ok(fs.readFileSync(sd.piecePath(spec, 'crown/round')).equals(before.crown), 'skipped piece was written');
  const r2 = quiet(() => sd.cmdExport(spec, { world: 'Dev', accept: true }));
  assert.strictEqual(r2.code, 0, r2.out);
  m = JSON.parse(fs.readFileSync(sd.manifestPath(spec), 'utf8'));
  assert.strictEqual(m.pieces['bridge/short'].source, 'author');
});

test('an untouched box saved by the game (full block states, air stored) still counts as its placeholder', () => {
  const spec = sd.loadSpec(TMP_SPEC);
  let n = 0;
  for (const name of ['trunk/a', 'deck/small', 'crown/round', 'path/cross', 'ladder/l1']) {
    const root = sd.readNbt(sd.placeholderNbt(spec, name));
    // What the game writes: every property, fences joined to neighbours, leaves with a distance, plus air.
    for (const p of root.palette) {
      if (p.Name === 'minecraft:spruce_log') p.Properties = { axis: 'y' };
      if (p.Name === 'minecraft:spruce_fence') p.Properties = { east: 'true', north: 'false', south: 'false', waterlogged: 'false', west: 'true' };
      if (p.Name === 'minecraft:oak_leaves') p.Properties = { distance: '3', persistent: 'true', waterlogged: 'false' };
      if (p.Name === 'minecraft:lantern') p.Properties = { hanging: 'false', waterlogged: 'false' };
      if (p.Name === 'minecraft:ladder') p.Properties = { facing: 'south', waterlogged: 'false' };
    }
    const airIndex = root.palette.length;
    root.palette.push({ Name: 'minecraft:air' });
    root.blocks.push({ pos: [0, root.size[1] - 1, 0], state: airIndex });
    // A different palette order: reverse it and renumber the blocks to match.
    const last = root.palette.length - 1;
    root.palette.reverse();
    root.blocks.forEach(b => { b.state = last - b.state; });
    const gameBuf = sd.writeNbt(root);
    assert.strictEqual(sd.contentKey(gameBuf), sd.contentKey(sd.placeholderNbt(spec, name)), name);
    n++;
  }
  // Control: one block more is a build.
  const root = sd.readNbt(sd.placeholderNbt(spec, 'path/cross'));
  root.blocks.push({ pos: [0, 1, 0], state: 0 });
  assert.notStrictEqual(sd.contentKey(sd.writeNbt(root)), sd.contentKey(sd.placeholderNbt(spec, 'path/cross')));
  return `${n} pieces`;
});

test('export prefers structures/ when a piece is also in structure/', () => {
  const spec = sd.loadSpec(TMP_SPEC);
  const base = path.join(TMP, 'minecraft', 'saves', 'Both', 'generated', 'faetouched');
  const put = (folder, buf) => { const f = path.join(base, folder, 'fae_treehouse_village', 'path', 'straight.nbt'); fs.mkdirSync(path.dirname(f), { recursive: true }); fs.writeFileSync(f, buf); };
  const old = JSON.parse(JSON.stringify(spec)); old.pieces['path/straight'].size = [3, 3, 9];
  put('structure', sd.placeholderNbt(old, 'path/straight'));
  const good = JSON.parse(JSON.stringify(spec)); good.pieces['path/straight'].shape.push(['fill', 'minecraft:lantern', [0, 1, 0], [0, 1, 0]]);
  put('structures', sd.placeholderNbt(good, 'path/straight'));
  const r = quiet(() => sd.cmdExport(spec, { world: 'Both' }));
  assert.ok(/both structure\/ and structures\//.test(r.out), r.out);
  assert.ok(/path\/straight: copied, matches the spec/.test(r.out), r.out);
});

// ---------- slice 2: wiring ----------

const zlib = require('zlib');
const memRead = spec => name => sd.placeholderNbt(spec, name);
const wiringOf = spec => { const { instances, problems } = sd.instancesOf(spec, memRead(spec)); return { instances, problems: problems.concat(sd.checkWiring(spec, instances).problems), check: sd.checkWiring(spec, instances) }; };

test('lossless NBT: a real jar piece, a placeholder and a game-saved piece come back byte for byte', () => {
  const bufs = [['placeholder', sd.placeholderNbt(fresh(), 'deck/wide')]];
  const jarPath = path.join(REPO, 'minecraft', 'mods', 'YungsBetterNetherFortresses-1.21.1-NeoForge-3.1.5.jar');
  if (fs.existsSync(jarPath)) {
    const jar = require('./jar.js'); const buf = fs.readFileSync(jarPath);
    bufs.push(['jar', jar.readEntry(buf, jar.readEntries(buf).find(x => x.name.endsWith('keep/keep_left_side.nbt')))]);
  }
  const saves = path.join(REPO, 'minecraft', 'saves');
  for (const w of fs.existsSync(saves) ? fs.readdirSync(saves) : []) {
    const f = path.join(saves, w, 'generated', 'faetouched', 'structures', 'fae_treehouse_village', 'trunk', 'a.nbt');
    if (fs.existsSync(f)) { bufs.push(['game: ' + w, fs.readFileSync(f)]); break; }
  }
  for (const [what, buf] of bufs) assert.ok(sd.writeNbtTyped(sd.readNbtTyped(buf)).equals(sd.rawNbt(buf)), what);
  // Control: changing one value changes the bytes.
  const doc = sd.readNbtTyped(bufs[0][1]);
  sd.cget(doc.root, 'DataVersion').v++;
  assert.ok(!sd.writeNbtTyped(doc).equals(sd.rawNbt(bufs[0][1])));
  return bufs.map(b => b[0]).join(', ');
});

test('a level copy rewrites only its jigsaw pools, by position', () => {
  const spec = fresh();
  const base = sd.placeholderNbt(spec, 'trunk/a');
  const want = { l1: { '6,9,6': 'trunks_l2', mount: 'decks_l1' }, l2: { '6,9,6': 'crowns', mount: 'decks_l2' } };
  for (const lv of ['l1', 'l2']) {
    const r = sd.levelCopy(spec, 'trunk/a', lv, base);
    assert.deepStrictEqual(r.problems, []);
    const got = sd.readPiece(r.buf).jigsaws;
    for (const j of got) {
      const k = j.at.join(',');
      if (k === '6,0,6') assert.strictEqual(j.pool, 'minecraft:empty');
      else assert.strictEqual(j.pool, 'faetouched:fae_treehouse_village/' + (want[lv][k] || want[lv].mount), lv + ' ' + k);
    }
    // Everything but the pools is unchanged.
    const a = sd.readNbt(base); const b = sd.readNbt(zlib.gzipSync(r.buf));
    for (const x of [a, b]) for (const bl of x.blocks) if (bl.nbt) bl.nbt.pool = '-';
    assert.deepStrictEqual(b, a);
  }
});

test('a level copy refuses a jigsaw the spec doesn\'t know (control)', () => {
  const spec = fresh();
  const moved = clone(spec); moved.__path = spec.__path;
  moved.pieces['deck/small'].jigsaws.edge_w.at = [0, 0, 4];
  const r = sd.levelCopy(spec, 'deck/small', 'l1', sd.placeholderNbt(moved, 'deck/small'));
  assert.ok(r.problems.some(p => /0,0,4 is not in the spec/.test(p)), r.problems.join('; '));
});

test('the village wires cleanly: 22 placeable pieces, every pool used, the crowns 3 joins deep', () => {
  const spec = fresh();
  assert.deepStrictEqual(sd.validateWiring(spec), []);
  const w = wiringOf(spec);
  assert.deepStrictEqual(w.problems, []);
  assert.strictEqual(w.instances.length, 22);
  assert.strictEqual(w.check.depth.get('crown/round'), 3);
  assert.strictEqual(w.check.depth.get('levels/l2/deck/wide'), 3);
  assert.strictEqual(w.check.depth.get('landing/l2'), 5);
  return `${w.check.pools.size} pools, deepest ${Math.max(...w.check.depth.values())}`;
});

test('the wiring math catches broken villages (controls)', () => {
  const broken = edit => { const s = clone(fresh()); s.__path = SPEC; edit(s); return wiringOf(s).problems; };
  const has = (ps, re) => assert.ok(ps.some(p => re.test(p)), `expected ${re} in:\n  ${ps.join('\n  ')}`);
  has(broken(s => { s.pieces['house/hall'].jigsaws.floor.use = 'ladder_top'; }), /house\/hall is in pool houses but can never join/);
  has(broken(s => { s.pieces['crown/round'].jigsaws.bottom.facing = 'north'; }), /crown\/round is in pool crowns but can never join .*facing down/);
  has(broken(s => { s.pieces['landing/l2'].pools = ['landings_l1']; }), /pool faetouched:fae_treehouse_village\/landings_l2 has no pieces/);
  has(broken(s => { s.wiring.size = 2; }), /crown\/round needs 3 joins from the start, more than size 2/);
  has(broken(s => { s.pieces['extra/a'] = { size: [3, 3, 3], pools: ['extras'], jigsaws: {} }; }), /pool extras is never used/);
  has(broken(s => { s.pieces['extra/a'] = { size: [3, 3, 3], pools: ['extras'], jigsaws: {} }; }), /extra\/a can't be reached/);
  has(broken(s => { s.pieces['path/cross'].jigsaws.end_n.use = 'ladder_top'; }), /has pool paths but no target/);
});

test('fit inside a parent box: the hall never fits the small deck (a note), and a pad nothing fits is a problem (control)', () => {
  const w = wiringOf(fresh());
  const halls = w.check.notes.filter(n => /^levels\/l[12]\/deck\/small|house\/hall never fits inside levels\/l[12]\/deck\/small/.test(n));
  assert.strictEqual(halls.length, 2, w.check.notes.join('\n'));
  assert.ok(!w.check.notes.some(n => /deck\/wide|cottage/.test(n)), w.check.notes.join('\n'));
  // Control: with only the hall in the houses pool, the small deck's pad can never be filled.
  const s = clone(fresh()); s.__path = SPEC; s.pieces['house/cottage'].pools = [];
  const ps = wiringOf(s).problems;
  assert.ok(ps.some(p => /deck\/small jigsaw at 4,0,3 \(up\): joins inside its own box, and no piece in pool houses fits there/.test(p)), ps.join('\n'));
  // Rotation is tried: a 3-wide, 7-deep piece fits a 7-wide, 3-deep box only when turned.
  assert.ok(sd.fitsInside([7, 4, 3], { at: [3, 0, 1], facing: 'up' }, [3, 3, 7], { at: [1, 0, 3], facing: 'down' }));
  assert.ok(!sd.fitsInside([7, 4, 3], { at: [3, 0, 1], facing: 'up' }, [3, 3, 8], { at: [1, 0, 3], facing: 'down' }));
});

test('wiring settings are validated (controls)', () => {
  const bad = edit => { const s = clone(fresh()); edit(s); return sd.validateWiring(s).join('\n'); };
  assert.ok(/size must be 0-128/.test(bad(s => { s.wiring.size = 200; })));
  assert.ok(/size must be 0-20/.test(bad(s => { s.wiring.engine = 'minecraft:jigsaw'; s.wiring.size = 30; })));
  assert.ok(/1-116 with terrain adaptation/.test(bad(s => { s.wiring.max_distance_from_center = 120; })));
  assert.ok(!/max_distance/.test(bad(s => { s.wiring.max_distance_from_center = 120; s.wiring.terrain_adaptation = 'none'; })));
  assert.ok(/projection must be/.test(bad(s => { s.pieces['path/cross'].projection = 'gravity'; })));
  assert.ok(/in no pool/.test(bad(s => { delete s.pieces['tree_base/a'].pools; })));
  assert.ok(/engine must be/.test(bad(s => { s.wiring.engine = 'lithostitched:jigsaw'; })));
  assert.ok(/step must be/.test(bad(s => { s.wiring.step = 'surface'; })));
  assert.ok(/project_start_to_heightmap must be/.test(bad(s => { s.wiring.project_start_to_heightmap = 'world_surface_wg'; })));
});

test('wire writes nothing when a check fails (control)', () => {
  const s = clone(fresh()); s.structure = 'wire_broken'; s.wiring.size = 2;
  const specPath = path.join(TMP, 'structures', 'wire_broken', 'spec.json');
  fs.mkdirSync(path.dirname(specPath), { recursive: true });
  fs.writeFileSync(specPath, JSON.stringify(s));
  const spec = sd.loadSpec(specPath);
  quiet(() => sd.cmdLayout(spec, {}));
  const r = sd.wire(spec, {});
  assert.ok(r.problems.some(p => /more than size 2/.test(p)), r.problems.join('\n'));
  assert.ok(!fs.existsSync(sd.poolDir(spec)), 'pools written');
  assert.ok(!fs.existsSync(sd.structurePath(spec)), 'structure written');
  assert.ok(!fs.existsSync(sd.piecePath(spec, 'levels/l1/trunk/a')), 'level copy written');
});

test('wire writes pools, structure and level copies in the test root; --check then passes, and catches a tampered or stray file', () => {
  // Its own structure name, so the export tests' pieces in the test root don't affect it.
  const s = clone(fresh()); s.structure = 'wire_test';
  const specPath = path.join(TMP, 'structures', 'wire_test', 'spec.json');
  fs.mkdirSync(path.dirname(specPath), { recursive: true });
  fs.writeFileSync(specPath, JSON.stringify(s));
  const spec = sd.loadSpec(specPath);
  quiet(() => sd.cmdLayout(spec, {}));
  const r = sd.wire(spec, {});
  assert.deepStrictEqual(r.problems, []);
  assert.strictEqual(r.written.length, 10 + 14 + 1);
  assert.ok(r.written.every(f => !path.isAbsolute(f) && !f.startsWith('..')));
  const structure = JSON.parse(fs.readFileSync(sd.structurePath(spec), 'utf8'));
  assert.strictEqual(structure.type, 'yungsapi:yung_jigsaw');
  assert.strictEqual(structure.start_pool, 'faetouched:wire_test/start');
  const deckPool = JSON.parse(fs.readFileSync(path.join(sd.poolDir(spec), 'decks_l2.json'), 'utf8'));
  assert.deepStrictEqual(deckPool.elements.map(e => e.element.location), ['faetouched:wire_test/levels/l2/deck/small', 'faetouched:wire_test/levels/l2/deck/wide']);
  // Every pool element names a piece file that exists.
  for (const f of fs.readdirSync(sd.poolDir(spec))) for (const e of JSON.parse(fs.readFileSync(path.join(sd.poolDir(spec), f), 'utf8')).elements) {
    assert.ok(fs.existsSync(sd.piecePath(spec, e.element.location.split(':')[1].replace(/^wire_test\//, ''))), e.element.location);
  }
  assert.deepStrictEqual(sd.wire(spec, { check: true }).problems, []);
  // Controls: a tampered pool, then a stray file.
  const pf = path.join(sd.poolDir(spec), 'houses.json');
  fs.writeFileSync(pf, fs.readFileSync(pf, 'utf8').replace('"weight": 1', '"weight": 5'));
  assert.ok(sd.wire(spec, { check: true }).problems.some(p => /houses\.json is out of date/.test(p)));
  const lf = sd.piecePath(spec, 'levels/l2/trunk/a');
  const doc = sd.readNbtTyped(fs.readFileSync(lf)); sd.cget(doc.root, 'DataVersion').v++;
  fs.writeFileSync(lf, zlib.gzipSync(sd.writeNbtTyped(doc)));
  assert.ok(sd.wire(spec, { check: true }).problems.some(p => /levels\/l2\/trunk\/a\.nbt is out of date/.test(p)));
  fs.writeFileSync(path.join(sd.poolDir(spec), 'old_pool.json'), '{}');
  assert.ok(sd.wire(spec, { check: true }).problems.some(p => /old_pool\.json is no longer generated/.test(p)));
});

test('export says what changed from the placeholder, such as a lantern the game dropped', () => {
  const spec = sd.loadSpec(TMP_SPEC);
  const saveDir = path.join(TMP, 'minecraft', 'saves', 'Lantern', 'generated', 'faetouched', 'structures', 'fae_treehouse_village', 'path');
  fs.mkdirSync(saveDir, { recursive: true });
  const gameMade = clone(spec);
  gameMade.pieces['path/cross'].shape = gameMade.pieces['path/cross'].shape.filter(op => op[1] !== 'minecraft:lantern').concat([['fill', 'minecraft:dirt', [4, 0, 4], [4, 0, 4]]]);
  fs.writeFileSync(path.join(saveDir, 'cross.nbt'), sd.placeholderNbt(gameMade, 'path/cross'));
  const r = quiet(() => sd.cmdExport(spec, { world: 'Lantern' }));
  assert.ok(/-4,1,4=minecraft:lantern/.test(r.out) && /\+4,0,4=minecraft:dirt/.test(r.out), r.out);
});

console.log(`\n${pass} passed, ${fail} failed`);
process.exitCode = fail ? 1 : 0;
