// Tests tools/mbd2-gen.js: the NBT round trip, the format concept's minimal .cm,
// one failing spec per validation rule, --check and --decode. Specs run in a
// temporary folder with injected ids, tags, namespaces and models, never in
// mbd2/machines/, so the tests don't depend on the live dumps.
//
//   node tools/test-mbd2-gen.js
//
// Temporary files go to $MBD2_GEN_TEST_DIR, or a new folder in local/temp.
// Nothing is deleted: each case overwrites its own fixed folder.
'use strict';
const assert = require('assert');
const fs = require('fs');
const { tempDirTillExit } = require('./temp.js');
const path = require('path');
const zlib = require('zlib');
const g = require('./mbd2-gen');

const { TAG } = g;
const REPO = path.join(__dirname, '..');
const TMP = process.env.MBD2_GEN_TEST_DIR || tempDirTillExit('mbd2-gen-');
const ASSETS = path.join(TMP, 'assets');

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

function write(file, content) {
  fs.mkdirSync(path.dirname(file), { recursive: true });
  fs.writeFileSync(file, content);
}

// Fake models for the temporary roots: create:block/shaft (no textures, so no image
// file is needed) and a model naming a texture that doesn't exist.
write(path.join(ASSETS, 'create', 'models', 'block', 'shaft.json'), JSON.stringify({ elements: [] }));
write(path.join(ASSETS, 'faetouched', 'models', 'block', 'textured.json'), JSON.stringify({ textures: { all: 'faetouched:block/nope' } }));

write(path.join(ASSETS, 'faetouched', 'geo', 'test.geo.json'), JSON.stringify({ 'minecraft:geometry': [] }));
write(path.join(ASSETS, 'faetouched', 'textures', 'block', 'test.png'), 'not a real image: only its presence is checked');
write(path.join(ASSETS, 'faetouched', 'animations', 'test.animation.json'), JSON.stringify({ animations: { idle: {}, work: {} } }));

const BASE_CTX = {
  ids: ['faetouched:test_machine', 'faetouched:test_single', 'faetouched:test_multi', 'minecraft:redstone_blocks', 'create:test_machine', 'minecraft:stick'],
  blocks: ['minecraft:stone', 'minecraft:barrel', 'minecraft:glass'],
  blockTags: ['minecraft:planks'],
  fluids: ['minecraft:water'],
  tags: ['faetouched:gases'],
  namespaces: ['faetouched', 'create', 'mbd2'],
  packNamespaces: ['faetouched', 'kubejs'],
  assetSources: { dirs: [ASSETS], zips: [], vanilla: null },
};

// The format concept's minimal .cm, with faetouched:test_machine and create:block/shaft for both renderers.
function minimalCm() {
  const shaft = { _enable: true, value: { type: 'json_model', data: { modelLocation: 'create:block/shaft' } } };
  return {
    kind: 'create_machine',
    name: 'test_machine',
    definition: {
      id: 'faetouched:test_machine',
      kineticMachineSettings: { isGenerator: false, torque: { f: 4 }, frontRotation: 'FRONT', hasBackRotation: true, maxRPM: 256, connectionType: 'SHAFT' },
      blockProperties: { rotationState: 'NON_Y_AXIS' },
      itemProperties: { creativeTab: { _enable: true, value: 'minecraft:redstone_blocks' } },
      stateMachine: { root: { name: 'base', children: [], renderer: JSON.parse(JSON.stringify(shaft)), rotationRenderer: shaft } },
      machineSettings: {
        hasUI: false,
        traitDefinitions: [
          { type: '!create_rotation' },
          {
            type: 'fluid_tank', name: 'gas', capacity: 4000, recipeHandlerIO: 'NONE',
            capabilityIO: { internal: 'BOTH', frontIO: 'NONE', backIO: 'NONE', leftIO: 'BOTH', rightIO: 'BOTH', topIO: 'BOTH', bottomIO: 'BOTH' },
            fluidFilterSettings: { _enable: true, isWhitelist: true, filterTags: ['faetouched:gases'] },
          },
        ],
      },
      recipeLogicSettings: { _enable: false },
      partSettings: { _enable: false },
    },
  };
}

function minimalSm() {
  return {
    kind: 'machine',
    name: 'test_single',
    definition: {
      id: 'faetouched:test_single',
      stateMachine: { root: { name: 'base', children: [{ name: 'working', children: [] }],
        renderer: { _enable: true, value: { type: 'json_model', data: { modelLocation: 'create:block/shaft' } } } } },
      machineSettings: { hasUI: false, traitDefinitions: [] },
      recipeLogicSettings: { _enable: false },
      partSettings: { _enable: false },
    },
  };
}

const gecko = () => ({
  type: 'geckolib_model',
  data: {
    modelPath: 'faetouched:geo/test.geo.json', texturePath: 'faetouched:textures/block/test.png',
    animationPath: 'faetouched:animations/test.animation.json', scaleWidth: { f: 1.5 }, scheduleStateAnimation: true,
    _additional: [{ name: 'formed', stages: [{ isWait: true, additionalTicks: 5 }, { animationName: 'idle', loopType: 'LOOP' }] }],
  },
});

// A structure 3 wide (x), 2 high (y) and 2 deep (z), no two sides alike, whose upper layer repeats.
function minimalMb() {
  return {
    kind: 'multiblock',
    name: 'test_multi',
    definition: {
      id: 'faetouched:test_multi',
      stateMachine: { root: { name: 'base', children: [{ name: 'formed', children: [], renderer: { _enable: true, value: gecko() } }],
        renderer: { _enable: true, value: { type: 'json_model', data: { modelLocation: 'create:block/shaft' } } } } },
      machineSettings: { hasUI: false, traitDefinitions: [] },
      recipeLogicSettings: { _enable: false },
      partSettings: { _enable: false },
    },
    predicates: {
      casing: { type: 'blocks', blocks: ['minecraft:stone'] },
      port: { type: 'partial_state', block: 'minecraft:barrel', requirements: [{ property: 'facing', value: 'up' }], minCount: 1, maxCount: 2 },
    },
    pattern: {
      layers: [['S@.', 'SSP'], ['S S', 'P.S']],
      repeats: [[1, 1], [1, 4]],
      key: { S: ['casing', 'port'], P: 'port' },
    },
  };
}

// A temporary root holding the given spec files ({file name: object or raw text}).
function caseRoot(label, files) {
  const root = path.join(TMP, 'cases', label);
  const dir = path.join(root, 'mbd2', 'machines');
  fs.mkdirSync(dir, { recursive: true });
  // A spec left by an older version of this test is set aside, not deleted.
  for (const n of fs.readdirSync(dir)) if (n.endsWith('.json') && !(n in files)) fs.renameSync(path.join(dir, n), path.join(dir, n + '.old'));
  for (const [n, content] of Object.entries(files)) write(path.join(dir, n), typeof content === 'string' ? content : JSON.stringify(content, null, 2));
  return root;
}

function run(root, argv, extra) {
  const out = [];
  const code = g.main(argv, Object.assign({}, BASE_CTX, { root, log: s => out.push(s), err: s => out.push(s) }, extra || {}));
  return { code, out };
}

function codesFor(root, extra) {
  const ctx = g.makeContext(Object.assign({}, BASE_CTX, { root }, extra || {}));
  return g.validateAll(ctx).errors.map(e => e.code);
}

// ---------------------------------------------------------------- round trip

test('round trip: every tag type the generator writes', () => {
  const spec = {
    byte: { b: -5 }, yes: true, no: false, int: 123456, neg: -7, float: { f: 0.6 }, double: { d: 0.1 },
    long: { l: '9007199254740993' }, small_long: { l: 42 }, str: 'héllo \u0000 € 😀',
    compounds: [{ a: 1 }, { a: 2, b: 'x' }], empty: [], strings: ['a', 'b'], lists: [[1], [2, 3]],
    nested: { x: { y: { z: 'deep' } } },
  };
  const buf = g.encode(g.toNode(spec), '');
  const d = g.decode(buf);
  assert.strictEqual(d.gzip, false);
  assert.strictEqual(d.trailing, 0);
  const types = Object.fromEntries(d.node.value.map(([k, n]) => [k, n.type]));
  assert.deepStrictEqual(types, {
    byte: TAG.BYTE, yes: TAG.BYTE, no: TAG.BYTE, int: TAG.INT, neg: TAG.INT, float: TAG.FLOAT, double: TAG.DOUBLE,
    long: TAG.LONG, small_long: TAG.LONG, str: TAG.STRING, compounds: TAG.LIST, empty: TAG.LIST, strings: TAG.LIST,
    lists: TAG.LIST, nested: TAG.COMPOUND,
  });
  assert.strictEqual(g.child(d.node, 'compounds').elemType, TAG.COMPOUND);
  assert.strictEqual(g.child(d.node, 'empty').elemType, TAG.END, 'an empty list is a list of TAG_End');
  assert.strictEqual(g.child(d.node, 'lists').elemType, TAG.LIST);
  assert.strictEqual(g.child(d.node, 'long').value, 9007199254740993n);
  const expected = Object.assign({}, spec, { yes: { b: 1 }, no: { b: 0 } });
  assert.deepStrictEqual(g.toPlain(d.node), expected);
  assert.deepStrictEqual(Object.keys(g.toPlain(d.node)), Object.keys(spec), 'compound keys keep the spec\'s order');
  assert.ok(g.encode(d.node, d.name).equals(buf), 're-encoding the decoded tree gives the same bytes');
});

test('decode: gzip is detected and reported', () => {
  const plain = g.encode(g.toNode({ a: 1 }), '');
  const d = g.decode(zlib.gzipSync(plain));
  assert.strictEqual(d.gzip, true);
  assert.deepStrictEqual(g.toPlain(d.node), { a: 1 });
  const file = path.join(TMP, 'gzipped.sm');
  write(file, zlib.gzipSync(plain));
  const out = [];
  assert.strictEqual(g.main(['--decode', file], { log: s => out.push(s), err: s => out.push(s) }), 0);
  assert.match(out[0], /GZIP-compressed/);
});

test('decode: a truncated file is an error, not a partial tree', () => {
  const buf = g.encode(g.toNode({ a: 'text' }), '');
  assert.throws(() => g.decode(buf.subarray(0, buf.length - 3)), /truncated/);
});

// ---------------------------------------------------------------- the minimal .cm

test('output starts with 0a 00 00 (a compound with an empty name, never gzip 1f 8b)', () => {
  const buf = g.buildFile(minimalCm());
  assert.deepStrictEqual([...buf.subarray(0, 3)], [0x0a, 0x00, 0x00]);
});

test('minimal .cm: written where MBD2 loads it, decoded key by key with the concept\'s types', () => {
  const root = caseRoot('minimal', { 'test_machine.json': minimalCm() });
  const r = run(root, []);
  assert.strictEqual(r.code, 0, r.out.join('\n'));
  const file = path.join(root, 'minecraft', 'ldlib2', 'assets', 'mbd2', 'create_machine', 'test_machine.cm');
  assert.ok(fs.existsSync(file), 'the .cm is in create_machine/');
  const d = g.decode(fs.readFileSync(file));
  assert.strictEqual(d.name, '');
  // The concept's minimal .cm, transcribed path by path: [tag type, value] (value undefined for containers).
  const S = TAG.STRING, B = TAG.BYTE, I = TAG.INT, F = TAG.FLOAT, C = TAG.COMPOUND, L = TAG.LIST;
  const expected = {
    '': [C], meta: [C], 'meta.suffix': [S, '.cm'], 'meta.version': [S, '1.0'], 'meta.name': [S, 'create_machine_project'],
    data: [C], 'data.definition': [C],
    'data.definition.id': [S, 'faetouched:test_machine'],
    'data.definition.kineticMachineSettings': [C],
    'data.definition.kineticMachineSettings.isGenerator': [B, 0],
    'data.definition.kineticMachineSettings.torque': [F, 4],
    'data.definition.kineticMachineSettings.frontRotation': [S, 'FRONT'],
    'data.definition.kineticMachineSettings.hasBackRotation': [B, 1],
    'data.definition.kineticMachineSettings.maxRPM': [I, 256],
    'data.definition.kineticMachineSettings.connectionType': [S, 'SHAFT'],
    'data.definition.blockProperties': [C],
    'data.definition.blockProperties.rotationState': [S, 'NON_Y_AXIS'],
    'data.definition.itemProperties': [C],
    'data.definition.itemProperties.creativeTab': [C],
    'data.definition.itemProperties.creativeTab._enable': [B, 1],
    'data.definition.itemProperties.creativeTab.value': [S, 'minecraft:redstone_blocks'],
    'data.definition.stateMachine': [C],
    'data.definition.stateMachine.root': [C],
    'data.definition.stateMachine.root.name': [S, 'base'],
    'data.definition.stateMachine.root.children': [L],
    'data.definition.stateMachine.root.renderer': [C],
    'data.definition.stateMachine.root.renderer._enable': [B, 1],
    'data.definition.stateMachine.root.renderer.value': [C],
    'data.definition.stateMachine.root.renderer.value.type': [S, 'json_model'],
    'data.definition.stateMachine.root.renderer.value.data': [C],
    'data.definition.stateMachine.root.renderer.value.data.modelLocation': [S, 'create:block/shaft'],
    'data.definition.stateMachine.root.rotationRenderer': [C],
    'data.definition.stateMachine.root.rotationRenderer._enable': [B, 1],
    'data.definition.stateMachine.root.rotationRenderer.value': [C],
    'data.definition.stateMachine.root.rotationRenderer.value.type': [S, 'json_model'],
    'data.definition.stateMachine.root.rotationRenderer.value.data': [C],
    'data.definition.stateMachine.root.rotationRenderer.value.data.modelLocation': [S, 'create:block/shaft'],
    'data.definition.machineSettings': [C],
    'data.definition.machineSettings.hasUI': [B, 0],
    'data.definition.machineSettings.traitDefinitions': [L],
    'data.definition.machineSettings.traitDefinitions[0]': [C],
    'data.definition.machineSettings.traitDefinitions[0].type': [S, '!create_rotation'],
    'data.definition.machineSettings.traitDefinitions[1]': [C],
    'data.definition.machineSettings.traitDefinitions[1].type': [S, 'fluid_tank'],
    'data.definition.machineSettings.traitDefinitions[1].name': [S, 'gas'],
    'data.definition.machineSettings.traitDefinitions[1].capacity': [I, 4000],
    'data.definition.machineSettings.traitDefinitions[1].recipeHandlerIO': [S, 'NONE'],
    'data.definition.machineSettings.traitDefinitions[1].capabilityIO': [C],
    'data.definition.machineSettings.traitDefinitions[1].capabilityIO.internal': [S, 'BOTH'],
    'data.definition.machineSettings.traitDefinitions[1].capabilityIO.frontIO': [S, 'NONE'],
    'data.definition.machineSettings.traitDefinitions[1].capabilityIO.backIO': [S, 'NONE'],
    'data.definition.machineSettings.traitDefinitions[1].capabilityIO.leftIO': [S, 'BOTH'],
    'data.definition.machineSettings.traitDefinitions[1].capabilityIO.rightIO': [S, 'BOTH'],
    'data.definition.machineSettings.traitDefinitions[1].capabilityIO.topIO': [S, 'BOTH'],
    'data.definition.machineSettings.traitDefinitions[1].capabilityIO.bottomIO': [S, 'BOTH'],
    'data.definition.machineSettings.traitDefinitions[1].fluidFilterSettings': [C],
    'data.definition.machineSettings.traitDefinitions[1].fluidFilterSettings._enable': [B, 1],
    'data.definition.machineSettings.traitDefinitions[1].fluidFilterSettings.isWhitelist': [B, 1],
    'data.definition.machineSettings.traitDefinitions[1].fluidFilterSettings.filterTags': [L],
    'data.definition.machineSettings.traitDefinitions[1].fluidFilterSettings.filterTags[0]': [S, 'faetouched:gases'],
    'data.definition.recipeLogicSettings': [C],
    'data.definition.recipeLogicSettings._enable': [B, 0],
    'data.definition.partSettings': [C],
    'data.definition.partSettings._enable': [B, 0],
  };
  // Flatten the decoded file the same way, so a missing or extra key fails too.
  const actual = {};
  (function flat(node, at) {
    const scalar = node.type !== TAG.COMPOUND && node.type !== TAG.LIST;
    actual[at] = scalar ? [node.type, node.type === TAG.FLOAT ? Number(g.floatText(node.value)) : node.value] : [node.type];
    if (node.type === TAG.COMPOUND) for (const [k, c] of node.value) flat(c, at ? `${at}.${k}` : k);
    if (node.type === TAG.LIST) node.value.forEach((c, i) => flat(c, `${at}[${i}]`));
  }(d.node, ''));
  for (const k of Object.keys(expected)) {
    assert.ok(k in actual, `missing ${k}`);
    assert.deepStrictEqual(actual[k], expected[k], `${k}: [type, value]`);
  }
  for (const k of Object.keys(actual)) assert.ok(k in expected, `unexpected key ${k}`);
  assert.strictEqual(g.child(g.child(g.child(g.child(d.node, 'data'), 'definition'), 'stateMachine'), 'root').value
    .find(([k]) => k === 'children')[1].elemType, TAG.END, 'children: [] is a list of TAG_End');
  return `${Object.keys(expected).length} keys`;
});

test('minimal .sm: written to machine/ with the single machine envelope', () => {
  const root = caseRoot('minimal-sm', { 'test_single.json': minimalSm() });
  const r = run(root, []);
  assert.strictEqual(r.code, 0, r.out.join('\n'));
  const d = g.decode(fs.readFileSync(path.join(root, 'minecraft', 'ldlib2', 'assets', 'mbd2', 'machine', 'test_single.sm')));
  assert.deepStrictEqual(g.toPlain(g.child(d.node, 'meta')), { suffix: '.sm', version: '1.0', name: 'single_machine_project' });
});

// ---------------------------------------------------------------- one failing case per rule

const cm = mutate => { const s = minimalCm(); mutate(s.definition, s); return s; };
const sm = mutate => { const s = minimalSm(); mutate(s.definition, s); return s; };
const mb = mutate => { const s = minimalMb(); mutate(s, s.definition); return { 'test_multi.json': s }; };
const geo = mutate => mb((s, d) => { mutate(d.stateMachine.root.children[0].renderer.value.data); });
const fluid = d => d.machineSettings.traitDefinitions[1];
const CASES = [
  ['SPEC_JSON', { 'test_machine.json': '{ "kind": "create_machine", ' }],
  ['SPEC_SHAPE', { 'test_machine.json': cm((d, s) => { s.notes = 'x'; }) }],
  ['SPEC_KIND', { 'test_machine.json': cm((d, s) => { s.kind = 'recipe_type'; }) }],
  ['SPEC_NAME', { 'test_machine.json': cm((d, s) => { s.name = 'other'; }) }],
  ['TYPE_NUMBER', { 'test_machine.json': cm(d => { d.itemProperties.customValue = 0.5; }) }],
  ['TYPE_NULL', { 'test_machine.json': cm(d => { d.itemProperties.customValue = null; }) }],
  ['TYPE_LIST_MIXED', { 'test_machine.json': cm(d => { d.itemProperties.itemTooltips = ['a', 1]; }) }],
  ['TYPE_WRAPPER', { 'test_machine.json': cm(d => { d.itemProperties.customValue = { b: 300 }; }) }],
  ['ID_MISSING', { 'test_machine.json': cm(d => { delete d.id; }) }],
  ['ID_FORMAT', { 'test_machine.json': cm(d => { d.id = 'Faetouched:Test_Machine'; }) }],
  ['ID_NAMESPACE', { 'test_machine.json': cm(d => { d.id = 'nomod:test_machine'; }) }, { ids: ['nomod:test_machine', 'minecraft:redstone_blocks'] }],
  ['ID_UNCONFIRMED', { 'test_machine.json': cm(d => { d.id = 'faetouched:unknown_machine'; }) }],
  ['ID_FOREIGN', { 'test_machine.json': cm(d => { d.id = 'create:test_machine'; }) }],
  ['REF_UNCONFIRMED', { 'test_machine.json': cm(d => { d.itemProperties.creativeTab = { _enable: true, value: 'minecraft:no_such_tab' }; }) }],
  ['ID_DUPLICATE', { 'test_machine.json': minimalCm(), 'test_single.json': sm(d => { d.id = 'faetouched:test_machine'; }) }],
  ['ENUM_VALUE', { 'test_machine.json': cm(d => { d.blockProperties.rotationState = 'non_y_axis'; }) }],
  ['KEY_TYPE', { 'test_machine.json': cm(d => { d.kineticMachineSettings.torque = 4; }) }],
  ['TRAIT_TYPE', { 'test_machine.json': cm(d => { fluid(d).type = 'fluid_tanks'; }) }],
  ['TRAIT_NAME_DUPLICATE', { 'test_machine.json': cm(d => { d.machineSettings.traitDefinitions.push({ type: 'fluid_tank', name: 'gas' }); }) }],
  ['LIST_ELEMENT', { 'test_machine.json': cm(d => { d.stateMachine.root.children = ['working']; }) }],
  ['TOGGLE_NO_ENABLE', { 'test_machine.json': cm(d => { d.partSettings = {}; }) }],
  ['RENDERER_TYPE', { 'test_machine.json': cm(d => { d.stateMachine.root.renderer.value.type = 'json_modle'; }) }],
  ['RENDERER_UNSUPPORTED', { 'test_machine.json': cm(d => { d.stateMachine.root.renderer.value = { type: 'ui_resource_renderer', data: { resourcePath: 'built-in(mbd:SHAFT)' } }; }) }],
  ['MODEL_NOT_FOUND', { 'test_machine.json': cm(d => { d.stateMachine.root.renderer.value.data.modelLocation = 'create:block/no_such_model'; }) }],
  ['MODEL_TEXTURE_NOT_FOUND', { 'test_machine.json': cm(d => { d.stateMachine.root.renderer.value.data.modelLocation = 'faetouched:block/textured'; }) }],
  ['TAG_FORMAT', { 'test_machine.json': cm(d => { fluid(d).fluidFilterSettings.filterTags = ['#faetouched:gases']; }) }],
  ['TAG_UNCONFIRMED', { 'test_machine.json': cm(d => { fluid(d).fluidFilterSettings.filterTags = ['faetouched:not_a_tag']; }) }],
  ['FORBIDDEN_KEY', { 'test_machine.json': cm(d => { d.machineSettings.blueprints = { payload: [], uid: 0 }; }) }],
  ['STATE_ROOT_MISSING', { 'test_single.json': sm(d => { delete d.stateMachine; }) }],
  ['STATE_CHILDREN_MISSING', { 'test_machine.json': cm(d => { delete d.stateMachine.root.children; }) }],
  ['STATE_NAME', { 'test_machine.json': cm(d => { d.stateMachine.root.children = [{ children: [] }]; }) }],
  ['HAS_UI_MISSING', { 'test_machine.json': cm(d => { delete d.machineSettings.hasUI; }) }],
  ['RECIPE_LOGIC_MISSING', { 'test_machine.json': cm(d => { delete d.recipeLogicSettings; }) }],
  ['PART_SETTINGS_MISSING', { 'test_machine.json': cm(d => { delete d.partSettings; }) }],
  ['CM_KINETIC_MISSING', { 'test_machine.json': cm(d => { delete d.kineticMachineSettings; }) }],
  ['CM_ROTATION_TRAIT', { 'test_machine.json': cm(d => { d.machineSettings.traitDefinitions.reverse(); }) }],
  ['CM_ROTATION_RENDERER', { 'test_machine.json': cm(d => { delete d.stateMachine.root.rotationRenderer; }) }],
  ['ROTATION_INCONSISTENT', { 'test_machine.json': cm(d => { d.blockProperties.rotationState = 'ALL'; d.kineticMachineSettings.frontRotation = 'UP'; }) }],
  ['KIND_MISMATCH', { 'test_machine.json': cm((d, s) => { s.kind = 'machine'; }) }],
];
CASES.push(
  ['STATE_FORMED_MISSING', mb((s, d) => { d.stateMachine.root.children = []; })],
  ['PATTERN_SHAPE', mb(s => { s.pattern.layers[1][0] = 'S S '; })],
  ['PATTERN_CONTROLLER', mb(s => { s.pattern.layers[0][0] = 'SS.'; })],
  ['PATTERN_SYMBOL', mb(s => { s.pattern.layers[1][0] = 'S?S'; })],
  ['PATTERN_REPEAT', mb(s => { s.pattern.repeats = [[1, 1]]; })],
  ['PREDICATE_NAME', mb(s => { s.predicates['Big Port'] = s.predicates.port; delete s.predicates.port; s.pattern.key = { S: ['casing', 'Big Port'], P: 'Big Port' }; })],
  ['PREDICATE_TYPE', mb(s => { s.predicates.casing.type = 'block'; })],
  ['PREDICATE_KEY', mb(s => { s.predicates.casing.min = 3; })],
  ['PREDICATE_COUNT', mb(s => { s.predicates.port.minCount = 3; })],
  ['BLOCK_UNCONFIRMED', mb(s => { s.predicates.casing.blocks = ['minecraft:stick']; })],
  ['GECKO_KEY', geo(d => { d.animations = []; })],
  ['GECKO_PATH', geo(d => { d.modelPath = 'faetouched:test'; })],
  ['GECKO_NOT_FOUND', geo(d => { d.texturePath = 'faetouched:textures/block/none.png'; })],
  ['GECKO_FILE', geo(d => { d.modelPath = 'faetouched:geo/not_a_model.json'; })],
  ['GECKO_ANIMATION', geo(d => { d._additional[0].stages[1].animationName = 'idel'; })],
);
write(path.join(ASSETS, 'faetouched', 'geo', 'not_a_model.json'), '{}');
// Extra variants of rules that guard more than one place.
const VARIANTS = [
  ['PATTERN_SHAPE', 'no pattern at all', mb(s => { delete s.pattern; })],
  ['PATTERN_SHAPE', 'layers of different depth', mb(s => { s.pattern.layers[1].push('S S'); })],
  ['PATTERN_CONTROLLER', 'two controllers', mb(s => { s.pattern.layers[1][0] = 'S@S'; })],
  ['PATTERN_SYMBOL', 'a key entry no layer uses', mb(s => { s.pattern.key.X = 'casing'; })],
  ['PATTERN_SYMBOL', 'a key entry naming no predicate that exists', mb(s => { s.pattern.key.S = ['casing', 'port', 'prot']; })],
  ['PATTERN_SYMBOL', 'a predicate no symbol uses', mb(s => { s.predicates.spare = { type: 'blocks', blocks: ['minecraft:glass'] }; })],
  ['PATTERN_SYMBOL', 'a reserved symbol redefined', mb(s => { s.pattern.key['.'] = 'casing'; })],
  ['PATTERN_REPEAT', 'the controller\'s own layer repeats', mb(s => { s.pattern.repeats[0] = [1, 2]; })],
  ['PATTERN_REPEAT', 'max below min', mb(s => { s.pattern.repeats[1] = [3, 2]; })],
  ['PATTERN_REPEAT', 'counted along the layer axis', mb(s => { s.pattern.layerAxis = 'X'; })],
  ['ENUM_VALUE', 'a lowercase layer axis', mb(s => { s.pattern.layerAxis = 'y'; })],
  ['ENUM_VALUE', 'a predicate\'s io', mb(s => { s.predicates.port.io = 'input'; })],
  ['ENUM_VALUE', 'an animation stage\'s loop type', geo(d => { d._additional[0].stages[1].loopType = 'loop'; })],
  ['KEY_TYPE', 'a renderer scale written as an integer', geo(d => { d.scaleHeight = 2; })],
  ['PREDICATE_COUNT', 'more must-be cells than maxCount', mb(s => { s.predicates.port.maxCount = 1; })],
  ['PREDICATE_COUNT', 'minCount above maxCount', mb(s => { s.predicates.casing.minCount = 3; s.predicates.casing.maxCount = 2; })],
  ['PREDICATE_COUNT', 'a layer count alone, which MBD2 never reads', mb(s => { s.predicates.casing.maxLayerCount = 2; })],
  ['PREDICATE_KEY', 'an empty block list', mb(s => { s.predicates.casing.blocks = []; })],
  ['PREDICATE_KEY', 'a property value that is no string', mb(s => { s.predicates.port.requirements[0].value = true; })],
  ['BLOCK_UNCONFIRMED', 'a block state', mb(s => { s.predicates.casing = { type: 'blockstates', states: [{ Name: 'minecraft:stnoe' }] }; })],
  ['BLOCK_UNCONFIRMED', 'a fluid', mb(s => { s.predicates.casing = { type: 'fluids', fluids: ['minecraft:stone'] }; })],
  ['TAG_UNCONFIRMED', 'a block\'s id as a predicate\'s tag', mb(s => { s.predicates.casing = { type: 'tags', tags: ['minecraft:stone'] }; })],
  ['TAG_UNCONFIRMED', 'a tag that holds no blocks', mb(s => { s.predicates.casing = { type: 'tags', tags: ['faetouched:gases'] }; })],
  ['TAG_UNCONFIRMED', 'a predicate\'s tag', mb(s => { s.predicates.casing = { type: 'tags', tags: ['minecraft:no_tag'] }; })],
  ['TAG_FORMAT', 'a predicate\'s tag with #', mb(s => { s.predicates.casing = { type: 'tags', tags: ['#faetouched:gases'] }; })],
  ['GECKO_ANIMATION', 'state animations with no animation named like a state', geo(d => { d._additional[0].name = 'frmed'; })],
  ['GECKO_ANIMATION', 'a stage key that is not read', geo(d => { d._additional[0].stages[0] = { isWait: true, ticks: 5 }; })],
  ['GECKO_ANIMATION', 'a state animation named after a state another renderer draws', geo(d => { d._additional[0].name = 'base'; })],
  ['RENDERER_UNSUPPORTED', 'a GeckoLib rotationRenderer, which would be drawn a quarter turn off', { 'test_machine.json': cm(d => { d.stateMachine.root.rotationRenderer.value = gecko(); delete d.stateMachine.root.rotationRenderer.value.data.scheduleStateAnimation; }) }],
  ['ROTATION_INCONSISTENT', 'a multiblock whose controller could face up', mb((s, d) => { d.blockProperties = { rotationState: 'ALL' }; })],
  ['TOGGLE_NO_ENABLE', 'catalyst candidates', mb((s, d) => { d.multiblockSettings = { catalyst: { _enable: true, candidates: { value: ['minecraft:stone'] } } }; })],
  ['BLOCK_UNCONFIRMED', 'a catalyst candidate', mb((s, d) => { d.multiblockSettings = { catalyst: { _enable: true, candidates: { _enable: true, value: ['minecraft:stick'] } } }; })],
  ['PREDICATE_TYPE', 'a name every JavaScript object has', mb(s => { s.predicates.casing.type = 'constructor'; })],
  ['PREDICATE_KEY', 'lowercase properties in a block state', mb(s => { s.predicates.casing = { type: 'blockstates', states: [{ Name: 'minecraft:barrel', properties: { open: 'true' } }] }; })],
  ['PREDICATE_COUNT', 'more in a layer than it has room for', mb(s => { s.predicates.port.minLayerCount = 9; s.pattern.key.S = 'casing'; s.pattern.layers[1][1] = '..S'; })],
  ['PREDICATE_COUNT', 'minLayerCount above maxLayerCount', mb(s => { Object.assign(s.predicates.casing, { maxCount: 90, minLayerCount: 2, maxLayerCount: 1 }); })],
  ['PREDICATE_COUNT', 'fewer in a layer than only it can fill', mb(s => { s.pattern.key.S = 'casing'; Object.assign(s.predicates.casing, { maxCount: 90, maxLayerCount: 1 }); s.pattern.layers = [['S@.', '. P'], ['S S', 'P..']]; })],
  ['PATTERN_GREEDY', 'a hollow drawn with spaces under a roof of the same casing', mb(s => { s.predicates.port.maxCount = 9; s.pattern.layers = [['S@S', 'SSP'], ['S S', 'SPS'], ['SSS', 'SPS']]; s.pattern.repeats = [[1, 1], [1, 4], [1, 1]]; })],
  ['PATTERN_GREEDY', 'two layers whose casings share one block', mb(s => { s.predicates.port.maxCount = 9; s.predicates.roof = { type: 'blocks', blocks: ['minecraft:glass', 'minecraft:stone'] }; s.pattern.key.R = 'roof'; s.pattern.layers = [['S@S', 'SSP'], ['SSS', 'SPS'], ['RRR', 'RPR']]; s.pattern.repeats = [[1, 1], [1, 4], [1, 1]]; })],
  ['GECKO_ANIMATION', 'an animation without stages', geo(d => { d._additional.push({ name: 'x', stages: [] }); })],
  ['SPEC_SHAPE', 'a pattern on a single machine', { 'test_single.json': sm((d, s) => { s.pattern = {}; }) }],
  ['KIND_MISMATCH', 'multiblockSettings on a single machine', { 'test_single.json': sm(d => { d.multiblockSettings = { showUIOnlyFormed: true }; }) }],
  ['TYPE_WRAPPER', 'an int_array holding a fraction', { 'test_single.json': sm(d => { d.itemProperties = { x: { int_array: [1, 1.5] } }; }) }],
  ['ENUM_VALUE', 'an IO name in capabilityIO', { 'test_machine.json': cm(d => { fluid(d).capabilityIO.topIO = 'import'; }) }],
  ['ENUM_VALUE', 'an IO name in autoIO', { 'test_machine.json': cm(d => { fluid(d).autoIO = { _enable: true, frontIO: 'OUTPUT' }; }) }],
  ['ENUM_VALUE', 'rarity', { 'test_machine.json': cm(d => { d.itemProperties.rarity = 'RARE'; }) }],
  ['TOGGLE_NO_ENABLE', 'a filter with fields but no _enable', { 'test_machine.json': cm(d => { delete fluid(d).fluidFilterSettings._enable; }) }],
  ['TRAIT_NAME_DUPLICATE', 'two unnamed traits of one type share the default name', { 'test_single.json': sm(d => { d.machineSettings.traitDefinitions = [{ type: 'fluid_tank' }, { type: 'fluid_tank' }]; }) }],
  ['CM_ROTATION_TRAIT', '!create_rotation twice', { 'test_machine.json': cm(d => { d.machineSettings.traitDefinitions.push({ type: '!create_rotation', name: 'r2' }); }) }],
  ['SPEC_SHAPE', 'a schematic that is no switch', mb(s => { s.schematic = 'yes'; })],
  ['SCHEMATIC_BLOCK', 'a schematic of a fluid', mb(s => { s.schematic = true; s.predicates.casing = { type: 'fluids', fluids: ['minecraft:water'] }; })],
  ['FORBIDDEN_KEY', 'proxyControllerCapabilities', { 'test_machine.json': cm(d => { d.proxyControllerCapabilities = []; }) }],
];

test('the minimal .cm, .sm and .mb pass validation with no errors', () => {
  const root = caseRoot('valid', { 'test_machine.json': minimalCm(), 'test_single.json': minimalSm(), 'test_multi.json': minimalMb() });
  assert.deepStrictEqual(codesFor(root), []);
});

for (const [code, files, extra] of CASES) {
  test(`rule ${code}`, () => {
    const root = caseRoot(code, files);
    assert.deepStrictEqual(codesFor(root, extra), [code]);
  });
}
for (const [code, label, files] of VARIANTS) {
  test(`rule ${code}: ${label}`, () => {
    const root = caseRoot(`${code}-${label.replace(/[^a-z0-9]+/gi, '-')}`, files);
    assert.deepStrictEqual(codesFor(root), [code]);
  });
}

test('rule ID_DUPLICATE: an id already in a machine file no spec writes (the editor\'s)', () => {
  const root = caseRoot('ID_DUPLICATE-on-disk', { 'test_machine.json': minimalCm() });
  const other = { meta: { suffix: '.sm', version: '1.0', name: 'single_machine_project' }, data: { definition: { id: 'faetouched:test_machine' } } };
  write(path.join(root, 'minecraft', 'ldlib2', 'assets', 'mbd2', 'machine', 'editor_made.sm'), g.encode(g.toNode(other), ''));
  assert.deepStrictEqual(codesFor(root), ['ID_DUPLICATE']);
});

test('a failing spec stops the run before anything is written', () => {
  const root = caseRoot('stops', { 'test_machine.json': cm(d => { delete d.partSettings; }), 'test_single.json': minimalSm() });
  const out = path.join(root, 'minecraft', 'ldlib2', 'assets', 'mbd2');
  const before = fs.existsSync(out);
  const r = run(root, []);
  assert.strictEqual(r.code, 1);
  assert.ok(r.out.some(l => /ERROR PART_SETTINGS_MISSING/.test(l)), r.out.join('\n'));
  assert.ok(!before && !fs.existsSync(out), 'no output folder was created, so the valid spec wasn\'t written either');
});

// ---------------------------------------------------------------- --check

test('--check passes on fresh output, fails after one byte changes and when the file is missing', () => {
  const root = caseRoot('check', { 'test_machine.json': minimalCm() });
  assert.strictEqual(run(root, []).code, 0);
  const file = path.join(root, 'minecraft', 'ldlib2', 'assets', 'mbd2', 'create_machine', 'test_machine.cm');
  const good = fs.readFileSync(file);
  let r = run(root, ['--check']);
  assert.strictEqual(r.code, 0, r.out.join('\n'));
  const bad = Buffer.from(good);
  bad[good.length - 5] ^= 1;
  fs.writeFileSync(file, bad);
  r = run(root, ['--check']);
  assert.strictEqual(r.code, 1);
  assert.ok(r.out.some(l => l.startsWith('DIFFERS') && l.includes(`byte ${good.length - 5}`)), r.out.join('\n'));
  assert.ok(fs.readFileSync(file).equals(bad), '--check wrote nothing');
  fs.renameSync(file, file + '.moved');
  r = run(root, ['--check']);
  assert.strictEqual(r.code, 1);
  assert.ok(r.out.some(l => l.startsWith('MISSING')), r.out.join('\n'));
  assert.strictEqual(run(root, []).code, 0);
  assert.ok(fs.readFileSync(file).equals(good), 'a rerun restores the exact bytes (deterministic)');
});

// ---------------------------------------------------------------- gates (B-089)

test('gate: a spec whose gate file is missing, empty or null is neither written nor checked; others are', () => {
  const gated = Object.assign(minimalSm(), { gate: 'local/spike.json' });
  const root = caseRoot('gate-shut', { 'test_machine.json': minimalCm(), 'test_single.json': gated });
  const gateFile = path.join(root, 'minecraft', 'local', 'spike.json');
  const sm = path.join(root, 'minecraft', 'ldlib2', 'assets', 'mbd2', 'machine', 'test_single.sm');
  const cm = path.join(root, 'minecraft', 'ldlib2', 'assets', 'mbd2', 'create_machine', 'test_machine.cm');
  for (const content of [null, '', '  null\n']) {
    if (fs.existsSync(gateFile)) fs.renameSync(gateFile, gateFile + '.old');
    if (fs.existsSync(sm)) fs.renameSync(sm, sm + '.old');
    if (content != null) write(gateFile, content);
    let r = run(root, []);
    assert.strictEqual(r.code, 0, r.out.join('\n'));
    assert.ok(!fs.existsSync(sm), `gate ${JSON.stringify(content)}: the gated spec was written`);
    assert.ok(fs.existsSync(cm), 'the ungated spec is still written');
    assert.ok(r.out.some(l => /^skipped mbd2\/machines\/test_single\.json: its gate minecraft\/local\/spike\.json is shut/.test(l)), r.out.join('\n'));
    r = run(root, ['--check']);
    assert.strictEqual(r.code, 0, `gate ${JSON.stringify(content)}: --check reported the gated file: ` + r.out.join('\n'));
    assert.ok(!r.out.some(l => /MISSING/.test(l)), r.out.join('\n'));
  }
});

test('gate: open, the spec is written and checked; shut again, its leftover file is warned about, not reported missing', () => {
  const gated = Object.assign(minimalSm(), { gate: 'local/spike.json' });
  const root = caseRoot('gate-open', { 'test_single.json': gated });
  const gateFile = path.join(root, 'minecraft', 'local', 'spike.json');
  const sm = path.join(root, 'minecraft', 'ldlib2', 'assets', 'mbd2', 'machine', 'test_single.sm');
  if (fs.existsSync(sm)) fs.renameSync(sm, sm + '.old');
  write(gateFile, '{"on": true}');
  let r = run(root, ['--check']);
  assert.strictEqual(r.code, 1, 'with the gate open a missing file is reported (the control)');
  assert.ok(r.out.some(l => l.startsWith('MISSING') && l.includes('test_single.sm')), r.out.join('\n'));
  assert.strictEqual(run(root, []).code, 0);
  assert.ok(fs.existsSync(sm), 'written with the gate open');
  assert.strictEqual(run(root, ['--check']).code, 0);
  fs.renameSync(gateFile, gateFile + '.old');
  r = run(root, ['--check']);
  assert.strictEqual(r.code, 0, r.out.join('\n'));
  assert.ok(r.out.some(l => /^warning: minecraft\/ldlib2\/assets\/mbd2\/machine\/test_single\.sm is still on disk although its spec's gate/.test(l)), r.out.join('\n'));
});

test('rule SPEC_GATE: a gate outside minecraft/ or not a path is refused', () => {
  for (const gate of ['../spike.json', '', 'local\\spike.json', 5, 'local//spike.json']) {
    const root = caseRoot('SPEC_GATE', { 'test_single.json': Object.assign(minimalSm(), { gate }) });
    assert.deepStrictEqual(codesFor(root), ['SPEC_GATE'], `gate ${JSON.stringify(gate)}`);
  }
});

// ---------------------------------------------------------------- multiblocks

// Reads a written .mb as Multiblocked2's own loader does (MultiblockMachineProject.deserializeBlockPlaceholders, 21.1.3):
// cell i is [i / (y * z)][(i / z) % y][i % z], and each holder's predicate paths are followed to their files.
function loadMb(root, rel) {
  const mc = path.join(root, 'minecraft');
  const data = g.child(g.decode(fs.readFileSync(path.join(mc, ...rel.split('/')))).node, 'data');
  const ph = g.child(data, 'placeholders');
  assert.strictEqual(g.child(ph, 'pattern').type, TAG.INT_ARRAY, 'getIntArray reads nothing from a list');
  assert.strictEqual(g.child(data, 'aisle_repetitions').type, TAG.INT_ARRAY);
  const p = g.toPlain(ph);
  const cells = {};
  p.pattern.int_array.forEach((h, i) => {
    const holder = p.holders[h];
    assert.strictEqual(holder.facing, 'north');
    const tests = holder.predicates.map(s => {
      const m = /^([a-zA-Z0-9-_]+)\((.+)\)$/.exec(s); // LDLib2's IResourcePath.PATH_WITH_TYPE_PATTERN
      assert.ok(m, s);
      if (m[1] === 'built-in') return m[2];
      assert.ok(m[1] === 'file' && m[2].startsWith('./') && m[2].endsWith('.predicate.nbt'), s);
      const file = g.toPlain(g.decode(fs.readFileSync(path.join(mc, ...m[2].slice(2).split('/')))).node);
      assert.strictEqual(file.type, 'predicate');
      return file.data;
    });
    cells[[Math.floor(i / (p.y * p.z)), Math.floor(i / p.z) % p.y, i % p.z]] = holder.isController.b ? '@' : tests;
  });
  return { size: [p.x, p.y, p.z], cells, axis: g.toPlain(g.child(data, 'layer_axis')), repeats: g.toPlain(g.child(data, 'aisle_repetitions')).int_array, meta: g.toPlain(g.child(g.decode(fs.readFileSync(path.join(mc, ...rel.split('/')))).node, 'meta')) };
}

test('minimal .mb: read back the way MBD2 reads it, every cell holds what the drawing shows', () => {
  const spec = minimalMb();
  const root = caseRoot('minimal-mb', { 'test_multi.json': spec });
  const r = run(root, []);
  assert.strictEqual(r.code, 0, r.out.join('\n'));
  const m = loadMb(root, 'ldlib2/assets/mbd2/multiblock/test_multi.mb');
  assert.deepStrictEqual(m.meta, { suffix: '.mb', version: '1.0', name: 'multiblock_machine_project' });
  assert.deepStrictEqual(m.size, [3, 2, 2]);
  assert.strictEqual(m.axis, 'Y');
  assert.deepStrictEqual(m.repeats, [1, 1, 1, 4]);
  const { casing, port } = spec.predicates;
  const S = [casing, port], P = [port], A = ['built-in:air'], O = ['built-in:any'];
  // [x (west to east), y (up), z (north to south)], read off the drawing by hand.
  assert.deepStrictEqual(m.cells, {
    '0,0,0': S, '1,0,0': '@', '2,0,0': A, '0,0,1': S, '1,0,1': S, '2,0,1': P,
    '0,1,0': S, '1,1,0': O, '2,1,0': S, '0,1,1': P, '1,1,1': A, '2,1,1': S,
  });
  assert.strictEqual(run(root, ['--check']).code, 0);
});

test('multiblock: a hollow drawn with air makes the same roof legal, and a counted block in both slices is warned about', () => {
  const spec = minimalMb();
  spec.pattern.layers = [['S@S', 'SSP'], ['S.S', 'SPS'], ['SSS', 'SPS']];
  spec.pattern.repeats = [[1, 1], [1, 4], [1, 1]];
  spec.predicates.port.maxCount = 9;
  const check = s => g.validateAll(g.makeContext(Object.assign({}, BASE_CTX, { root: caseRoot('greedy-ok', { 'test_multi.json': s }) })));
  let r = check(spec);
  assert.deepStrictEqual(r.errors.map(e => e.code), []);
  assert.ok(r.warnings.some(w => w.includes('port is counted')), r.warnings.join('\n'));
  spec.pattern.repeats[1] = [2, 2];
  r = check(spec);
  assert.ok(!r.warnings.some(w => w.includes('is counted')), 'a fixed height tries no extra repeat');
});

test('schematic: the frame as drawn, facing north, without the slots a tag fills, for the player and the server alike', () => {
  const spec = minimalMb();
  spec.schematic = true;
  spec.predicates.slot = { type: 'tags', tags: ['minecraft:planks'] };
  spec.pattern.key.F = 'slot';
  spec.pattern.layers = [['S@.', 'SFP'], ['S S', 'P.S']];
  const root = caseRoot('schematic', { 'test_multi.json': spec });
  const r = run(root, []);
  assert.strictEqual(r.code, 0, r.out.join('\n'));
  const dir = path.join(root, 'minecraft', 'schematics');
  const bytes = fs.readFileSync(path.join(dir, 'test_multi.nbt'));
  assert.ok(bytes.equals(fs.readFileSync(path.join(dir, 'uploaded', 'faetouched', 'test_multi.nbt'))));
  const s = g.toPlain(g.decode(zlib.gunzipSync(bytes)).node);
  assert.deepStrictEqual(s.size, [3, 2, 2]);
  const at = Object.fromEntries(s.blocks.map(b => [b.pos.join(), s.palette[b.state]]));
  const S = { Name: 'minecraft:stone' };
  const P = { Name: 'minecraft:barrel', Properties: { facing: 'up' } };
  assert.deepStrictEqual(at, {
    '0,0,0': S, '1,0,0': { Name: 'faetouched:test_multi', Properties: { facing: 'north' } }, '0,0,1': S, '2,0,1': P,
    '0,1,0': S, '2,1,0': S, '0,1,1': P, '2,1,1': S,
  });
});

test('ids: a block and a block tag listed in an extra-ids file of a system of its own count', () => {
  const root = caseRoot('own-list', {});
  write(path.join(root, 'reference', 'dumps', 'extra-ids-thing.txt'), '# a comment\nfaetouched:thing\n');
  const ids = g.loadIds(root);
  assert.ok(ids.blocks.has('faetouched:thing') && ids.blockTags.has('faetouched:thing'));
});

test('multiblock: --check reports a changed predicate file, which would change the structure unseen', () => {
  const root = caseRoot('check-mb', { 'test_multi.json': minimalMb() });
  assert.strictEqual(run(root, []).code, 0);
  const file = path.join(root, 'minecraft', 'ldlib2', 'assets', 'mbd2', 'predicate', 'test_multi', 'casing.predicate.nbt');
  fs.writeFileSync(file, g.encode(g.toNode({ data: { type: 'blocks', blocks: ['minecraft:glass'] }, type: 'predicate' }), ''));
  const r = run(root, ['--check']);
  assert.strictEqual(r.code, 1);
  assert.ok(r.out.some(l => l.startsWith('DIFFERS') && l.includes('casing.predicate.nbt')), r.out.join('\n'));
  assert.strictEqual(run(root, []).code, 0, 'a rerun restores it');
});

test('geckolib_model: the data is written flat under data with the types LDLib2 reads', () => {
  const root = caseRoot('minimal-mb', { 'test_multi.json': minimalMb() });
  assert.strictEqual(run(root, []).code, 0);
  let n = g.decode(fs.readFileSync(path.join(root, 'minecraft', 'ldlib2', 'assets', 'mbd2', 'multiblock', 'test_multi.mb'))).node;
  for (const k of ['data', 'definition', 'stateMachine', 'root', 'children']) n = g.child(n, k);
  const v = g.child(g.child(n.value[0], 'renderer'), 'value');
  const data = g.child(v, 'data');
  assert.strictEqual(g.child(v, 'type').value, 'geckolib_model');
  assert.strictEqual(g.child(data, 'scaleWidth').type, TAG.FLOAT);
  assert.strictEqual(g.child(data, 'scheduleStateAnimation').type, TAG.BYTE);
  assert.strictEqual(g.child(data, '_additional').elemType, TAG.COMPOUND);
});

// ---------------------------------------------------------------- the editor's file and the real jars

test('decode the editor-saved new.sm: id mbd2:new_machine, and the encoder reproduces it byte for byte', () => {
  const file = path.join(REPO, 'minecraft', 'ldlib2', 'assets', 'mbd2', 'machine', 'new.sm');
  if (!fs.existsSync(file)) return 'skipped: new.sm is absent';
  const buf = fs.readFileSync(file);
  const d = g.decode(buf);
  assert.strictEqual(d.gzip, false);
  const id = g.child(g.child(g.child(d.node, 'data'), 'definition'), 'id');
  assert.strictEqual(id.type, TAG.STRING);
  assert.strictEqual(id.value, 'mbd2:new_machine');
  assert.ok(g.encode(d.node, d.name).equals(buf), 're-encoded bytes differ from the editor\'s');
  const out = [];
  assert.strictEqual(g.main(['--decode', file], { log: s => out.push(s), err: s => out.push(s) }), 0);
  assert.ok(out.some(l => /^\s+id: string = "mbd2:new_machine"$/.test(l)), 'the printed tree shows the id');
});

test('models resolve inside mod jars: create:block/shaft and its textures in the Create jar', () => {
  const mods = path.join(REPO, 'minecraft', 'mods');
  if (!fs.existsSync(mods) || !fs.readdirSync(mods).some(n => /^create-.*\.jar$/.test(n))) return 'skipped: no Create jar';
  const ctx = g.makeContext({ root: REPO, ids: [], tags: [], namespaces: [] });
  const found = g.findAsset(ctx, 'create', 'models/block/shaft.json');
  assert.ok(found, 'create:block/shaft not found');
  const model = JSON.parse(found.read().toString('utf8'));
  for (const t of Object.values(model.textures).filter(t => !t.startsWith('#'))) {
    const [ns, p] = t.includes(':') ? t.split(':') : ['minecraft', t];
    assert.ok(g.findAsset(ctx, ns, `textures/${p}.png`), `texture ${t} not found`);
  }
  return found.where;
});

console.log(`${pass + fail} tests: ${pass} passed, ${fail} failed`);
process.exitCode = fail ? 1 : 0;
