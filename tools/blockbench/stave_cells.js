// Stave Cells: a Blockbench plugin for modelling stave patterns one cell at a time.
//
// Two tools in Edit mode:
//   Add Cell     click a cube's face, and one cell is added outward from the cell under the cursor
//   Remove Cell  click a cube's face, and the cell under the cursor is taken away
// A white box shows the cell a click would add or take.
//
// A stave pattern is whole cells (one Blockbench unit each), unrotated: art/blockbench/staves/README.md.
// Blockbench works in boxes, not cells, so removing a cell cuts the cubes that hold it into smaller boxes, and
// adding one grows the clicked cube when its face is a single cell and otherwise makes a 1 x 1 x 1 cube.
//
// Load it in Blockbench with File > Plugins > Load Plugin from File. The file's name must stay stave_cells.js.
// The cell arithmetic (`core`) has no Blockbench in it and is tested by `node tools/test-stave-cells.js`.
// Written against Blockbench 5.2.4's own code (how a tool is handed a click, how add_cube makes a cube).
(function () {
  'use strict';

  const NORMALS = { north: [0, 0, -1], south: [0, 0, 1], east: [1, 0, 0], west: [-1, 0, 0], up: [0, 1, 0], down: [0, -1, 0] };
  const AXES = [0, 1, 2];

  const core = {
    NORMALS,

    /** A box on whole numbers that holds at least one cell. */
    whole(from, to) {
      return from.concat(to).every(Number.isInteger) && AXES.every(i => to[i] > from[i]);
    },

    /** Whether the cell (its lowest corner) lies in the half-open box. */
    contains(from, to, cell) {
      return AXES.every(i => cell[i] >= from[i] && cell[i] < to[i]);
    },

    /**
     * The cell of a box under a point on one of its faces, and the cell just outside that face.
     * Along the face's own axis the cell is read from the box, never from the point, so a hit lying exactly on
     * the surface cannot round to the wrong side.
     */
    cellFromHit(from, to, face, point) {
      const n = NORMALS[face];
      if (!n) return null;
      const inside = AXES.map(i => {
        if (n[i] > 0) return to[i] - 1;
        if (n[i] < 0) return from[i];
        return Math.min(to[i] - 1, Math.max(from[i], Math.floor(point[i])));
      });
      return { inside, outside: inside.map((v, i) => v + n[i]) };
    },

    /**
     * The box with one cell cut out of it, as at most six boxes: all below the cell's layer, all above it, then
     * within the layer north and south of the cell's row, then within the row west and east of the cell.
     * Height first, so a standing shaft stays in long pieces.
     */
    splitAround(from, to, cell) {
      const [x0, y0, z0] = from, [x1, y1, z1] = to, [cx, cy, cz] = cell;
      const pieces = [
        [[x0, y0, z0], [x1, cy, z1]],
        [[x0, cy + 1, z0], [x1, y1, z1]],
        [[x0, cy, z0], [x1, cy + 1, cz]],
        [[x0, cy, cz + 1], [x1, cy + 1, z1]],
        [[x0, cy, cz], [cx, cy + 1, cz + 1]],
        [[cx + 1, cy, cz], [x1, cy + 1, cz + 1]]
      ];
      return pieces.filter(p => AXES.every(i => p[1][i] > p[0][i])).map(p => ({ from: p[0], to: p[1] }));
    },

    /** The box one cell longer out of a face, when that face is a single cell; otherwise null. */
    grown(from, to, face) {
      const n = NORMALS[face];
      if (!n || AXES.some(i => n[i] === 0 && to[i] - from[i] !== 1)) return null;
      const f = from.slice(), t = to.slice();
      for (const i of AXES) {
        if (n[i] > 0) t[i] += 1;
        if (n[i] < 0) f[i] -= 1;
      }
      return { from: f, to: t };
    }
  };

  // Outside Blockbench (the test), hand back the arithmetic and stop.
  if (typeof Plugin === 'undefined' || typeof Blockbench === 'undefined') {
    if (typeof module !== 'undefined') module.exports = core;
    return;
  }

  let addTool = null;
  let removeTool = null;
  let marker = null;

  function say(text) {
    Blockbench.showQuickMessage(text, 1800);
  }

  function turned(node) {
    return (node.rotation || []).some(r => r !== 0);
  }

  /** Why a cube cannot be worked cell by cell, or null when it can. */
  function refusal(cube) {
    if (turned(cube)) return 'Stave Cells: that cube is rotated';
    for (let g = cube.parent; g instanceof Group; g = g.parent) {
      if (turned(g)) return 'Stave Cells: that cube is in a rotated group';
    }
    if (cube.inflate) return 'Stave Cells: that cube is inflated';
    if (!core.whole(cube.from, cube.to)) return 'Stave Cells: that cube is not on whole cells';
    return null;
  }

  /** The cells a click or hover on the model is about: { cube, face, inside, outside }, { error }, or null. */
  function target(data) {
    if (!data || data.type !== 'element' || !(data.element instanceof Cube)) return null;
    const hit = data.intersects && data.intersects[0];
    if (!hit || !hit.point || !NORMALS[data.face]) return null;
    const cube = data.element;
    const error = refusal(cube);
    if (error) return { error };
    // The scene is shifted so the model's corner is not the world's; a point in the model is the hit less that shift.
    const shift = Canvas.scene.position;
    const point = [hit.point.x - shift.x, hit.point.y - shift.y, hit.point.z - shift.z];
    const cells = core.cellFromHit(cube.from, cube.to, data.face, point);
    return { cube, face: data.face, inside: cells.inside, outside: cells.outside };
  }

  function refresh(cubes) {
    Canvas.updateView({ elements: cubes, element_aspects: { transform: true, geometry: true, faces: true, uv: true }, selection: true });
  }

  function groupOf(cube) {
    return cube.parent instanceof Group ? cube.parent : undefined;
  }

  // The edit in hand: every cube it has changed or made so far. If a click fails part-way, `guarded` ends the
  // edit with these, so what was done is one undo step and not a change the author cannot take back.
  let touched = null;

  // Mirror Modeling would copy each cell to the model's other side on finishEdit; a cell tool means the one cell.
  function begin(aspects, cubes) {
    touched = cubes.slice();
    Undo.initEdit(Object.assign({ mirror_modeling: false }, aspects));
  }

  function finish(name, aspects) {
    if (aspects) Undo.finishEdit(name, Object.assign({ mirror_modeling: false }, aspects));
    else Undo.finishEdit(name);
    touched = null;
  }

  function remap(cube, always) {
    if ((always || cube.autouv) && !cube.box_uv && typeof cube.mapAutoUV === 'function') cube.mapAutoUV();
  }

  function addCell(data) {
    const t = target(data);
    if (!t) return;
    if (t.error) return say(t.error);
    const cell = t.outside;
    if (Cube.all.some(c => !c.locked && c.visibility !== false && core.contains(c.from, c.to, cell))) return say('Stave Cells: that cell is already filled');
    const grown = core.grown(t.cube.from, t.cube.to, t.face);
    if (grown) {
      begin({ elements: [t.cube] }, [t.cube]);
      t.cube.extend(grown);
      remap(t.cube, false);
      refresh([t.cube]);
      finish('Add cell');
      return;
    }
    begin({ outliner: true, elements: [], selection: true }, []);
    const made = new Cube({ name: 'cell', from: cell, to: cell.map(v => v + 1), color: t.cube.color, autouv: t.cube.autouv, box_uv: false }).init();
    touched.push(made);
    made.addTo(groupOf(t.cube));
    remap(made, true);
    refresh([made]);
    finish('Add cell', { outliner: true, elements: [made], selection: true });
  }

  function removeCell(data) {
    const t = target(data);
    if (!t) return;
    if (t.error) return say(t.error);
    const cell = t.inside;
    // Cubes may overlap, so the cell is taken out of every cube that holds it.
    const over = Cube.all.filter(c => !c.locked && c.visibility !== false && core.contains(c.from, c.to, cell));
    const holders = over.filter(c => !refusal(c));
    if (!holders.length) return;
    begin({ outliner: true, elements: holders.slice(), selection: true }, holders);
    const after = [];
    for (const cube of holders) {
      const pieces = core.splitAround(cube.from, cube.to, cell);
      if (!pieces.length) {
        cube.remove();
        continue;
      }
      for (const piece of pieces.slice(1)) {
        const copy = new Cube(cube).init();
        touched.push(copy);
        copy.extend(piece);
        copy.addTo(groupOf(cube));
        remap(copy, false);
        after.push(copy);
      }
      cube.extend(pieces[0]);
      remap(cube, false);
      after.push(cube);
    }
    refresh(after);
    finish('Remove cell', { outliner: true, elements: after, selection: true });
    hideMarker();
    if (over.length > holders.length) say('Stave Cells: another cube still fills that cell (rotated, inflated or off the whole cells)');
  }

  function showMarker(cell) {
    if (!marker) {
      const edges = new THREE.EdgesGeometry(new THREE.BoxGeometry(1.03, 1.03, 1.03));
      marker = new THREE.LineSegments(edges, new THREE.LineBasicMaterial({ color: 0xffffff, depthTest: false, transparent: true }));
      marker.renderOrder = 999;
      marker.no_export = true;
    }
    marker.position.set(cell[0] + 0.5, cell[1] + 0.5, cell[2] + 0.5);
    if (marker.parent !== Canvas.scene) Canvas.scene.add(marker);
    marker.visible = true;
  }

  function hideMarker() {
    if (marker) marker.visible = false;
  }

  /** The marker is a help only: nothing it does may stop a click. */
  function hover(data, which) {
    try {
      const t = target(data);
      if (t && !t.error) showMarker(t[which]);
      else hideMarker();
    } catch (e) {
      hideMarker();
    }
  }

  function guarded(fn) {
    return function (data) {
      try {
        fn(data);
      } catch (e) {
        console.error('Stave Cells', e);
        // An edit begun and not ended: end it with what it reached, so Ctrl+Z takes all of it back. Cancelling
        // would leave the model half changed with no undo step (cancelEdit does not revert unless asked, and
        // reverting would miss the cubes made since).
        // Only an edit this plugin began (`touched` is set) is ended here, with the aspects it was begun with.
        let ended = false;
        try {
          if (touched && typeof Undo !== 'undefined' && Undo && Undo.current_save) {
            const was = Undo.current_save.aspects || {};
            const reached = touched.filter(c => Cube.all.includes(c));
            Undo.finishEdit('Stave Cells (failed)', { outliner: !!was.outliner, elements: reached, selection: !!was.selection, mirror_modeling: false });
            ended = true;
          }
        } catch (e2) {
          console.error('Stave Cells: could not end the failed edit', e2);
          try { Undo.cancelEdit(true); } catch (e3) { console.error('Stave Cells: could not cancel it either', e3); }
        }
        touched = null;
        say(ended ? 'Stave Cells: that failed part-way. Press Ctrl+Z to take it back (details in the console, Ctrl+Shift+I)'
          : 'Stave Cells: that did not work (see the console, Ctrl+Shift+I)');
      }
    };
  }

  function makeTool(id, name, description, icon, which, act) {
    const tool = new Tool(id, {
      name,
      description,
      icon,
      category: 'tools',
      cursor: 'crosshair',
      selectElements: false,
      transformerMode: 'hidden',
      modes: ['edit'],
      onCanvasClick: guarded(act),
      onCanvasMouseMove(data) { hover(data, which); },
      onUnselect() { hideMarker(); }
    });
    try {
      if (typeof Toolbox !== 'undefined' && typeof Toolbox.add === 'function') Toolbox.add(tool);
      if (typeof MenuBar !== 'undefined' && typeof MenuBar.addAction === 'function') MenuBar.addAction(tool, 'tools');
    } catch (e) {
      console.warn('Stave Cells: could not place ' + id + ' on the toolbar; find it with the action search (F)', e);
    }
    return tool;
  }

  Plugin.register('stave_cells', {
    title: 'Stave Cells',
    author: 'Faetouched',
    description: 'Add or remove one cell at a time on unrotated, whole-number cubes, for modelling stave patterns.',
    icon: 'view_in_ar',
    version: '0.1.2',
    variant: 'both',
    min_version: '5.0.0',
    onload() {
      addTool = makeTool('stave_add_cell', 'Add Cell', 'Click a face to add one cell outward from the cell under the cursor', 'add_box', 'outside', addCell);
      removeTool = makeTool('stave_remove_cell', 'Remove Cell', 'Click a face to take away the cell under the cursor', 'indeterminate_check_box', 'inside', removeCell);
    },
    onunload() {
      // A tool deleted while selected stays selected, with its handlers still running: step off it first.
      try {
        if (typeof Toolbox !== 'undefined' && (Toolbox.selected === addTool || Toolbox.selected === removeTool) && BarItems.move_tool) BarItems.move_tool.select();
      } catch (e) {
        console.warn('Stave Cells: could not switch tools on unload', e);
      }
      if (addTool) addTool.delete();
      if (removeTool) removeTool.delete();
      if (marker && marker.parent) marker.parent.remove(marker);
      addTool = removeTool = marker = null;
    }
  });
})();
