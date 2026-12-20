#!/usr/bin/env node
// Tests the cell arithmetic of the Blockbench plugin tools/blockbench/stave_cells.js, which Node loads without
// Blockbench: the file hands back its `core` when no Plugin global exists. The last test runs the two tools
// against stand-ins for Blockbench's classes, which checks the plugin's own logic and not Blockbench's.
'use strict';
const assert = require('assert');
const path = require('path');
const core = require(path.join(__dirname, 'blockbench', 'stave_cells.js'));

let passed = 0;
function test(name, fn) {
  try { fn(); passed++; } catch (e) { console.error('FAIL ' + name + ': ' + e.message); process.exitCode = 1; }
}

const cellsOf = (from, to) => {
  const out = [];
  for (let x = from[0]; x < to[0]; x++) for (let y = from[1]; y < to[1]; y++) for (let z = from[2]; z < to[2]; z++) out.push(x + ',' + y + ',' + z);
  return out;
};

test('the plugin hands back its arithmetic outside Blockbench', () => {
  for (const k of ['whole', 'contains', 'cellFromHit', 'splitAround', 'grown']) assert.strictEqual(typeof core[k], 'function', k);
});

test('whole: whole numbers and at least one cell', () => {
  assert.strictEqual(core.whole([7, 0, 7], [9, 32, 9]), true);
  assert.strictEqual(core.whole([7, 0, 7], [9.5, 32, 9]), false);
  assert.strictEqual(core.whole([7, 0, 7], [7, 32, 9]), false);
  assert.strictEqual(core.whole([9, 0, 7], [7, 32, 9]), false);
});

test('contains is half-open', () => {
  assert.strictEqual(core.contains([7, 0, 7], [9, 32, 9], [7, 0, 7]), true);
  assert.strictEqual(core.contains([7, 0, 7], [9, 32, 9], [8, 31, 8]), true);
  assert.strictEqual(core.contains([7, 0, 7], [9, 32, 9], [9, 0, 7]), false);
  assert.strictEqual(core.contains([7, 0, 7], [9, 32, 9], [7, 32, 7]), false);
  assert.strictEqual(core.contains([7, 0, 7], [9, 32, 9], [6, 0, 7]), false);
});

test('cellFromHit: each face gives the surface cell and the one outside it', () => {
  const from = [7, 0, 7], to = [9, 32, 9];
  const cases = {
    east: [[9, 10.4, 8.7], [8, 10, 8], [9, 10, 8]],
    west: [[7, 10.4, 8.7], [7, 10, 8], [6, 10, 8]],
    up: [[7.2, 32, 8.9], [7, 31, 8], [7, 32, 8]],
    down: [[7.2, 0, 8.9], [7, 0, 8], [7, -1, 8]],
    south: [[8.5, 3.1, 9], [8, 3, 8], [8, 3, 9]],
    north: [[8.5, 3.1, 7], [8, 3, 7], [8, 3, 6]]
  };
  for (const face of Object.keys(cases)) {
    const [point, inside, outside] = cases[face];
    assert.deepStrictEqual(core.cellFromHit(from, to, face, point), { inside, outside }, face);
  }
});

test('cellFromHit: a hit a hair off the surface or on an edge still lands in the box', () => {
  const from = [7, 0, 7], to = [9, 32, 9];
  // The point's own coordinate along the face's axis is not trusted: just inside or just outside reads the same.
  assert.deepStrictEqual(core.cellFromHit(from, to, 'east', [8.9999, 5.5, 7.5]).inside, [8, 5, 7]);
  assert.deepStrictEqual(core.cellFromHit(from, to, 'east', [9.0001, 5.5, 7.5]).inside, [8, 5, 7]);
  // On the far edge of the face, the last cell, not one past it.
  assert.deepStrictEqual(core.cellFromHit(from, to, 'east', [9, 32, 9]).inside, [8, 31, 8]);
  assert.deepStrictEqual(core.cellFromHit(from, to, 'east', [9, -0.0001, 6.9999]).inside, [8, 0, 7]);
  assert.strictEqual(core.cellFromHit(from, to, 'sideways', [9, 1, 8]), null);
});

test('splitAround: the pieces and the cell make up the box exactly, for every cell of several boxes', () => {
  const boxes = [[[7, 0, 7], [9, 32, 9]], [[0, 0, 0], [3, 3, 3]], [[2, 5, 1], [3, 9, 6]], [[4, 4, 4], [5, 5, 9]], [[1, 1, 1], [5, 2, 4]]];
  let checked = 0;
  for (const [from, to] of boxes) {
    const all = cellsOf(from, to);
    for (const key of all) {
      const cell = key.split(',').map(Number);
      const pieces = core.splitAround(from, to, cell);
      assert.ok(pieces.length <= 6, 'at most six pieces');
      const seen = new Set();
      for (const p of pieces) {
        assert.ok(core.whole(p.from, p.to), 'a piece holds whole cells');
        for (const c of cellsOf(p.from, p.to)) {
          assert.ok(!seen.has(c), 'no cell in two pieces: ' + c);
          seen.add(c);
        }
      }
      assert.ok(!seen.has(key), 'the cell is gone');
      assert.strictEqual(seen.size, all.length - 1, 'every other cell is kept');
      for (const c of seen) assert.ok(core.contains(from, to, c.split(',').map(Number)), 'nothing outside the box');
      checked++;
    }
  }
  assert.strictEqual(checked, 128 + 27 + 20 + 5 + 12, 'the control: every cell of the five boxes was checked');
});

test('splitAround: a single cell leaves nothing, and a shaft stays in long pieces', () => {
  assert.deepStrictEqual(core.splitAround([3, 3, 3], [4, 4, 4], [3, 3, 3]), []);
  const pieces = core.splitAround([7, 0, 7], [9, 32, 9], [7, 10, 7]);
  assert.deepStrictEqual(pieces[0], { from: [7, 0, 7], to: [9, 10, 9] });
  assert.deepStrictEqual(pieces[1], { from: [7, 11, 7], to: [9, 32, 9] });
  assert.strictEqual(pieces.length, 4);
});

test('grown: only a face of one cell grows, by one cell, out of that face', () => {
  assert.deepStrictEqual(core.grown([3, 0, 3], [4, 5, 4], 'up'), { from: [3, 0, 3], to: [4, 6, 4] });
  assert.deepStrictEqual(core.grown([3, 0, 3], [4, 5, 4], 'down'), { from: [3, -1, 3], to: [4, 5, 4] });
  assert.strictEqual(core.grown([3, 0, 3], [4, 5, 4], 'east'), null);
  assert.deepStrictEqual(core.grown([3, 3, 3], [4, 4, 4], 'north'), { from: [3, 3, 2], to: [4, 4, 4] });
  assert.deepStrictEqual(core.grown([3, 3, 3], [4, 4, 4], 'west'), { from: [2, 3, 3], to: [4, 4, 4] });
  assert.strictEqual(core.grown([7, 0, 7], [9, 32, 9], 'up'), null);
  const from = [3, 0, 3], to = [4, 5, 4];
  core.grown(from, to, 'up');
  assert.deepStrictEqual([from, to], [[3, 0, 3], [4, 5, 4]], 'the box given is left as it was');
});

// The Blockbench side, run against stand-ins that keep only what the plugin touches. This catches a slip in the
// plugin's own logic (which cell, which cubes, undo begun and ended); it cannot show that Blockbench's real
// classes behave as the stand-ins do.
test('the tools, against stand-ins for Blockbench', () => {
  const said = [];
  const undo = { begun: 0, ended: 0, cancelled: 0, log: [] };
  class Group { constructor() { this.rotation = [0, 0, 0]; this.parent = 'root'; } }
  class Cube {
    constructor(data) {
      Object.assign(this, { name: 'cube', from: [0, 0, 0], to: [1, 1, 1], rotation: [0, 0, 0], inflate: 0, color: 0, autouv: 0, parent: 'root', visibility: true, locked: false });
      this.extend(data);
    }
    extend(data) {
      if (Cube.failNextResize && !(data instanceof Cube) && this.resized) { Cube.failNextResize = false; throw new Error('a stand-in failure'); }
      this.resized = true;
      for (const k of ['name', 'from', 'to', 'rotation', 'inflate', 'color', 'autouv']) if (data[k] !== undefined) this[k] = Array.isArray(data[k]) ? data[k].slice() : data[k];
      return this;
    }
    init() { Cube.all.push(this); return this; }
    addTo(group) { this.parent = group || 'root'; return this; }
    remove() { Cube.all.splice(Cube.all.indexOf(this), 1); }
  }
  Cube.all = [];
  const tools = {};
  let plugin = null;
  class Three { constructor() { this.position = { set() {} }; this.parent = null; } }
  Object.assign(global, {
    Plugin: { register(id, def) { plugin = def; } },
    Blockbench: { showQuickMessage(text) { said.push(text); } },
    Group, Cube,
    Tool: class { constructor(id, options) { Object.assign(this, options); this.id = id; tools[id] = this; } delete() { delete tools[this.id]; } },
    Undo: {
      initEdit(aspects) { undo.begun++; this.current_save = { aspects }; undo.log.push({ at: 'init', aspects }); },
      finishEdit(name, aspects) { undo.ended++; delete this.current_save; undo.log.push({ at: 'finish', name, aspects }); },
      cancelEdit() { undo.cancelled++; delete this.current_save; }
    },
    Canvas: { scene: { position: { x: -8, y: 0, z: -8 }, add(o) { o.parent = this; }, remove() {} }, updateView() {} },
    THREE: { EdgesGeometry: Three, BoxGeometry: Three, LineBasicMaterial: Three, LineSegments: Three }
  });
  try {
    const file = path.join(__dirname, 'blockbench', 'stave_cells.js');
    delete require.cache[require.resolve(file)];
    require(file);
    assert.ok(plugin, 'the plugin registered itself');
    plugin.onload();
    const add = tools.stave_add_cell, take = tools.stave_remove_cell;
    assert.ok(add && take, 'both tools exist');

    const group = new Group();
    const shaft = new Cube({ name: 'shaft', from: [7, 0, 7], to: [9, 32, 9] }).init().addTo(group);
    // A click is a point in the world: the model's point less the scene's shift of 8 across and deep.
    const click = (cube, face, model) => ({ type: 'element', element: cube, face, intersects: [{ point: { x: model[0] - 8, y: model[1], z: model[2] - 8 } }] });
    const filled = () => { const s = new Set(); for (const c of Cube.all) for (const k of cellsOf(c.from, c.to)) s.add(k); return s; };

    add.onCanvasClick(click(shaft, 'east', [9, 10.4, 8.7]));
    assert.strictEqual(Cube.all.length, 2, 'a wide face gets a new cube');
    const cell = Cube.all[1];
    assert.deepStrictEqual([cell.from, cell.to, cell.parent], [[9, 10, 8], [10, 11, 9], group]);

    add.onCanvasClick(click(cell, 'east', [10, 10.5, 8.5]));
    assert.strictEqual(Cube.all.length, 2, 'a face of one cell grows its cube');
    assert.deepStrictEqual([cell.from, cell.to], [[9, 10, 8], [11, 11, 9]]);

    const before = filled().size;
    add.onCanvasClick(click(shaft, 'east', [9, 10.5, 8.5]));
    assert.strictEqual(filled().size, before, 'a filled cell is not filled again');
    assert.strictEqual(said.length, 1, 'and the tool says so');

    take.onCanvasClick(click(shaft, 'east', [9, 20.5, 7.2]));
    const now = filled();
    assert.strictEqual(now.size, before - 1, 'one cell is gone');
    assert.ok(!now.has('8,20,7'), 'the cell clicked');
    assert.strictEqual(Cube.all.length, 5, 'the shaft is four boxes now, beside the added one');
    assert.ok(Cube.all.every(c => c.parent === group), 'every piece stays in the group');

    take.onCanvasClick(click(cell, 'up', [9.5, 11, 8.5]));
    take.onCanvasClick(click(cell, 'up', [10.5, 11, 8.5]));
    assert.ok(!Cube.all.includes(cell), 'a cube whose last cell is taken is removed');
    assert.strictEqual(filled().size, 127, 'the shaft less one cell is left');

    const tilted = new Cube({ from: [0, 0, 0], to: [2, 2, 2], rotation: [0, 22.5, 0] }).init();
    const count = Cube.all.length, messages = said.length;
    take.onCanvasClick(click(tilted, 'up', [0.5, 2, 0.5]));
    add.onCanvasClick(click(tilted, 'up', [0.5, 2, 0.5]));
    assert.strictEqual(Cube.all.length, count, 'a rotated cube is left alone');
    assert.strictEqual(said.length, messages + 2, 'and each tool says why');

    // A click on a face that is not the low corner across: the hit's own x must reach the cell.
    const top = Cube.all.find(c => c.to[1] === 32);
    const beforeTop = filled();
    assert.ok(beforeTop.has('8,31,8'), 'the control: the cell is there before the click');
    take.onCanvasClick(click(top, 'up', [8.5, 32, 8.5]));
    assert.ok(!filled().has('8,31,8'), 'the cell under a click on the top face is gone');
    assert.strictEqual(filled().size, beforeTop.size - 1, 'and only that cell');
    const begun = undo.log[undo.log.length - 2], ended = undo.log[undo.log.length - 1];
    assert.deepStrictEqual([begun.at, ended.at, ended.name], ['init', 'finish', 'Remove cell']);
    assert.deepStrictEqual(begun.aspects.elements, [top], 'the edit begins with the cubes that hold the cell');
    assert.strictEqual(begun.aspects.mirror_modeling, false, 'Mirror Modeling is kept out of it');
    assert.strictEqual(ended.aspects.mirror_modeling, false);
    assert.strictEqual(ended.aspects.elements.length, 3, 'and ends with the three boxes the cube became');
    assert.ok(ended.aspects.elements.every(c => Cube.all.includes(c)) && ended.aspects.elements.includes(top));

    // A failure part-way through a cut: the edit is ended with what it reached, so one undo takes it back.
    const block = new Cube({ name: 'block', from: [0, 0, 0], to: [3, 3, 3] }).init();
    const cubesBefore = Cube.all.length, saidBefore = said.length;
    Cube.failNextResize = true;
    const realError = console.error;
    console.error = () => {};
    try { take.onCanvasClick(click(block, 'up', [1.5, 3, 1.5])); } finally { console.error = realError; }
    const failed = undo.log[undo.log.length - 1];
    assert.deepStrictEqual([failed.at, failed.name], ['finish', 'Stave Cells (failed)'], 'a failed edit is ended, not left open');
    assert.strictEqual(Cube.all.length, cubesBefore + 1, 'the control: one copy had been made when it failed');
    assert.ok(failed.aspects.elements.includes(block) && failed.aspects.elements.includes(Cube.all[Cube.all.length - 1]), 'with the cube it began on and the copy it made');
    assert.strictEqual(said.length, saidBefore + 1, 'and the author is told');
    assert.ok(said[said.length - 1].includes('Ctrl+Z'));
    assert.strictEqual(global.Undo.current_save, undefined, 'no edit is left open');
    assert.deepStrictEqual([failed.aspects.mirror_modeling, failed.aspects.outliner, failed.aspects.selection], [false, true, true], 'ended with the aspects it was begun with, Mirror Modeling out');

    // A cube the tool cannot cut still fills the cell: the cell is taken from the cube it can cut, and it says so.
    const lump = new Cube({ name: 'lump', from: [0, 5, 0], to: [1, 6, 1] }).init();
    new Cube({ name: 'skew', from: [0, 5, 0], to: [1, 6, 1], rotation: [45, 0, 0] }).init();
    take.onCanvasClick(click(lump, 'up', [0.5, 6, 0.5]));
    assert.ok(!Cube.all.includes(lump), 'the cube it can cut is cut');
    assert.ok(said[said.length - 1].includes('another cube'), 'and it says another cube still fills the cell');

    add.onCanvasClick({ type: 'none' });
    add.onCanvasMouseMove(click(shaft, 'up', [7.5, 32, 7.5]));
    add.onCanvasMouseMove(false);
    assert.strictEqual(undo.begun, undo.ended, 'every edit begun is ended');
    assert.strictEqual(undo.begun, 8, 'the control: eight edits were made');
    assert.strictEqual(undo.cancelled, 0, 'nothing threw');
    plugin.onunload();
    assert.deepStrictEqual(Object.keys(tools), [], 'unloading takes the tools away');
  } finally {
    for (const k of ['Plugin', 'Blockbench', 'Group', 'Cube', 'Tool', 'Undo', 'Canvas', 'THREE']) delete global[k];
  }
});

if (process.exitCode) console.error('test-stave-cells: FAILED');
else console.log('test-stave-cells: ' + passed + ' tests passed');
