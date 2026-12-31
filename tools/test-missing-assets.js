// Tests tools/missing-assets.js on small packs built here: one planted gap for every
// kind it knows, each with its repair in a pack stacked above it.
// Run with: node tools/test-missing-assets.js
const assert = require('assert');
const zlib = require('zlib');
const { PART, readClass } = require('./class-steps');
const { CLOSED } = require('./closed-jars');
const { KINDS, looseJson, makeWorld, scan, scriptFacts } = require('./missing-assets-rules');
const { compare, logGaps, logState, packOrder, readJar, sortOut, verdictOf } = require('./missing-assets');

const NL = String.fromCharCode(10);

// ---- small files, made by hand ------------------------------------------------------------------------------

function zip(files) {
  const locals = [];
  const central = [];
  let offset = 0;
  for (const [name, content] of files) {
    const raw = Buffer.from(content);
    const data = zlib.deflateRawSync(raw);
    const nameBuf = Buffer.from(name);
    const local = Buffer.alloc(30);
    local.writeUInt32LE(0x04034b50, 0);
    local.writeUInt16LE(8, 8);
    local.writeUInt32LE(data.length, 18);
    local.writeUInt32LE(raw.length, 22);
    local.writeUInt16LE(nameBuf.length, 26);
    const head = Buffer.alloc(46);
    head.writeUInt32LE(0x02014b50, 0);
    head.writeUInt16LE(8, 10);
    head.writeUInt32LE(data.length, 20);
    head.writeUInt32LE(raw.length, 24);
    head.writeUInt16LE(nameBuf.length, 28);
    head.writeUInt32LE(offset, 42);
    locals.push(local, nameBuf, data);
    central.push(head, nameBuf);
    offset += 30 + nameBuf.length + data.length;
  }
  const dir = Buffer.concat(central);
  const end = Buffer.alloc(22);
  end.writeUInt32LE(0x06054b50, 0);
  end.writeUInt16LE(files.length, 8);
  end.writeUInt16LE(files.length, 10);
  end.writeUInt32LE(dir.length, 12);
  end.writeUInt32LE(offset, 16);
  return Buffer.concat([...locals, dir, end]);
}

function png(w = 16, h = 16) {
  const b = Buffer.alloc(24);
  b.writeUInt32BE(0x89504e47, 0);
  b.writeUInt32BE(w, 16);
  b.writeUInt32BE(h, 20);
  return b;
}

// A class with one method that does the given steps:
// More methods, empty ones: more = [[name, desc]].
//   ['text', 'x'], ['built', recipe], ['call', owner, name, desc], ['get'|'put', owner, name], ['new', owner], ['array']
function classFile(name, steps, { parent = 'java/lang/Object', more = [] } = {}) {
  const pool = [];
  const known = new Map();
  const u1 = (...n) => Buffer.from(n);
  const u2 = (n) => Buffer.from([n >> 8, n & 255]);
  const constant = (key, make) => { if (!known.has(key)) { const bytes = make(); pool.push(bytes); known.set(key, pool.length); } return known.get(key); };
  const utf = (s) => constant(`u ${s}`, () => { const b = Buffer.from(s); return Buffer.concat([u1(1), u2(b.length), b]); });
  const cls = (s) => { const n = utf(s); return constant(`c ${s}`, () => Buffer.concat([u1(7), u2(n)])); };
  const str = (s) => { const n = utf(s); return constant(`s ${s}`, () => Buffer.concat([u1(8), u2(n)])); };
  const nat = (n, d) => { const a = utf(n); const b = utf(d); return constant(`n ${n} ${d}`, () => Buffer.concat([u1(12), u2(a), u2(b)])); };
  const ref = (tag, o, n, d) => { const a = cls(o); const b = nat(n, d); return constant(`r ${tag} ${o} ${n} ${d}`, () => Buffer.concat([u1(tag), u2(a), u2(b)])); };
  const recipes = [];
  const code = Buffer.concat(steps.flatMap(([op, a, b, c]) => {
    if (op === 'text') return [u1(0x13), u2(str(a))];
    if (op === 'call') return [u1(0xb8), u2(ref(10, a, b, c))];
    if (op === 'get') return [u1(0xb2), u2(ref(9, a, b, 'Ljava/lang/Object;'))];
    if (op === 'put') return [u1(0xb3), u2(ref(9, a, b, 'Ljava/lang/Object;'))];
    if (op === 'new') return [u1(0xbb), u2(cls(a))];
    if (op === 'array') return [u1(0xbd), u2(cls('java/lang/Object'))];
    if (op !== 'built') throw new Error(`no such step: ${op}`);
    recipes.push(str(a));
    const at = recipes.length - 1;
    const n = nat('makeConcatWithConstants', '(Ljava/lang/String;)Ljava/lang/String;');
    return [u1(0xba), u2(constant(`d ${at}`, () => Buffer.concat([u1(18), u2(at), u2(n)]))), u2(0)];
  }));
  const [me, object, run, desc, codeName] = [cls(name), cls(parent), utf('run'), utf('()V'), utf('Code')];
  const body = Buffer.concat([u2(9), u2(9), u2(0), u2(code.length), code, u2(0), u2(0)]);
  const method = Buffer.concat([[run, desc], ...more.map((m) => m.map(utf))].map(([n, d]) => Buffer.concat([u2(9), u2(n), u2(d), u2(1), u2(codeName), u2(0), u2(body.length), body])));
  const boot = Buffer.concat([u2(recipes.length), ...recipes.map((r) => Buffer.concat([u2(0), u2(1), u2(r)]))]);
  const tail = recipes.length ? Buffer.concat([u2(1), u2(utf('BootstrapMethods')), u2(0), u2(boot.length), boot]) : u2(0);
  return Buffer.concat([u1(0xca, 0xfe, 0xba, 0xbe), u2(0), u2(65), u2(pool.length + 1), ...pool, u2(0x21), u2(me), u2(object), u2(0), u2(0), u2(1 + more.length), method, tail]);
}

const toml = (id, more = '') => `modLoader = "javafml"${NL}[[mods]]${NL}modId = "${id}"${NL}${more}${NL}`;
const J = JSON.stringify;

// One jar from { path: text | object | Buffer }, and the layers it gives.
function jar(id, files, more) {
  return zip([['META-INF/neoforge.mods.toml', toml(id, more)], ...Object.entries(files).map(([p, c]) => [p, Buffer.isBuffer(c) || typeof c === 'string' ? c : J(c)])]);
}
function layersOf(...jars) {
  const layers = [];
  const problems = [];
  jars.forEach((b, i) => readJar(b, `jar${i}.jar`, layers, problems));
  assert.deepStrictEqual(problems, []);
  return layers;
}

// ---- the packs ----------------------------------------------------------------------------------------------

const faces = (texture, ...sides) => Object.fromEntries(sides.map((s) => [s, { texture }]));
const SIDES = ['up', 'down', 'north', 'south', 'east', 'west'];
const GAME = {
  'assets/minecraft/atlases/blocks.json': { sources: [{ type: 'directory', source: 'block', prefix: 'block/' }, { type: 'directory', source: 'item', prefix: 'item/' }] },
  'assets/minecraft/atlases/particles.json': { sources: [{ type: 'directory', source: 'particle', prefix: '' }] },
  'assets/minecraft/models/item/generated.json': { parent: 'builtin/generated' },
  'assets/minecraft/models/block/cube_all.json': { textures: { particle: '#all' }, elements: [{ from: [0, 0, 0], to: [16, 16, 16], faces: faces('#all', ...SIDES) }] },
  'assets/minecraft/textures/block/stone.png': png(),
  'assets/minecraft/lang/en_us.json': { 'block.minecraft.stone': 'Stone' },
};
const STONE = { parent: 'minecraft:block/cube_all', textures: { all: 'minecraft:block/stone' } };
const lang = (words) => ({ 'assets/bad/lang/en_us.json': words });
const CLASS = 'bad/Thing.class';
const RL = ['call', 'net/minecraft/resources/ResourceLocation', 'fromNamespaceAndPath', '(Ljava/lang/String;Ljava/lang/String;)Lnet/minecraft/resources/ResourceLocation;'];
const TEXT = ['call', 'net/minecraft/network/chat/Component', 'translatable', '(Ljava/lang/String;)Lnet/minecraft/network/chat/MutableComponent;'];
const init = (owner, ...texts) => [['new', owner], ...texts.map((t) => ['text', t]), ['call', owner, '<init>', '()V']];
const thing = (...steps) => ({ [CLASS]: classFile('bad/Thing', steps) });
const block = (state, model) => ({ 'assets/bad/blockstates/thing.json': state, ...(model ? { 'assets/bad/models/block/thing.json': model } : {}), ...lang({ 'block.bad.thing': 'Thing' }) });
const BLOCK = { block: ['bad:thing'], pick: ['bad:thing'] };
const PLAIN = { variants: { '': { model: 'bad:block/thing' } } };

// kind -> the files of a mod that has the gap, what the game registers for it, what must be named, and the repair.
const PLANTS = {
  'blockstate': { files: lang({ 'block.bad.thing': 'Thing' }), has: BLOCK, id: 'bad:thing', missing: 'assets/bad/blockstates/thing.json', repair: { 'assets/bad/blockstates/thing.json': PLAIN, 'assets/bad/models/block/thing.json': STONE } },
  'block model': { files: block(PLAIN), has: BLOCK, id: 'bad:thing', missing: 'assets/bad/models/block/thing.json', repair: { 'assets/bad/models/block/thing.json': STONE } },
  'item model': { files: lang({ 'item.bad.rod': 'Rod' }), has: { item: ['bad:rod'] }, id: 'bad:rod', missing: 'assets/bad/models/item/rod.json', repair: { 'assets/bad/models/item/rod.json': STONE } },
  'parent model': { files: block(PLAIN, { parent: 'bad:block/base' }), has: BLOCK, id: 'bad:thing', missing: 'assets/bad/models/block/base.json', repair: { 'assets/bad/models/block/base.json': STONE } },
  'model texture': { files: block(PLAIN, { parent: 'minecraft:block/cube_all', textures: { all: 'bad:block/thing' } }), has: BLOCK, id: 'bad:thing', missing: 'assets/bad/textures/block/thing.png', repair: { 'assets/bad/textures/block/thing.png': png() } },
  'texture slot': { files: block(PLAIN, { parent: 'minecraft:block/cube_all', textures: { particle: 'minecraft:block/stone' } }), has: BLOCK, id: 'bad:thing', missing: '#all', repair: { 'assets/bad/models/block/thing.json': STONE } },
  'empty item': { files: { 'assets/bad/models/item/rod.json': { parent: 'minecraft:item/generated', textures: { particle: 'minecraft:block/stone' } }, ...lang({ 'item.bad.rod': 'Rod' }) }, has: { item: ['bad:rod'] }, id: 'bad:rod', missing: 'textures.layer0', repair: { 'assets/bad/models/item/rod.json': { parent: 'minecraft:item/generated', textures: { layer0: 'minecraft:block/stone' } } } },
  'break particles': { files: block(PLAIN, { textures: { a: 'minecraft:block/stone' }, elements: [{ from: [0, 0, 0], to: [8, 8, 8], faces: faces('#a', 'up') }] }), has: BLOCK, id: 'bad:thing', missing: 'textures.particle', repair: { 'assets/bad/models/block/thing.json': STONE } },
  'atlas sprite': { files: { 'assets/minecraft/atlases/blocks.json': { sources: [{ type: 'single', resource: 'bad:glow/one' }] } }, atlas: true, id: 'bad:glow/one', missing: 'assets/bad/textures/glow/one.png', repair: { 'assets/bad/textures/glow/one.png': png() } },
  'particle sprite': { files: { 'assets/bad/particles/dust.json': { textures: ['bad:dust'] } }, id: 'bad:dust', missing: 'assets/bad/textures/particle/dust.png', repair: { 'assets/bad/textures/particle/dust.png': png() } },
  'sound file': { files: { 'assets/bad/sounds.json': { hum: { sounds: ['bad:hum'] } } }, id: 'bad:hum', missing: 'assets/bad/sounds/hum.ogg', repair: { 'assets/bad/sounds/hum.ogg': 'x' } },
  'sound of an event': { files: { 'assets/bad/sounds.json': { hum: { sounds: [{ name: 'bad:song', type: 'event' }] } } }, id: 'bad:hum', missing: 'bad:song', repair: { 'assets/bad/sounds.json': { song: { sounds: [] } } } },
  'sound event': { files: { 'data/bad/tone/a.json': { strike_sound: 'bad:clang' } }, id: 'bad:a', missing: 'bad:clang', repair: { 'assets/bad/sounds.json': { clang: { sounds: [] } } } },
  'subtitle': { files: { 'assets/bad/sounds.json': { hum: { subtitle: 'subtitles.bad.hum', sounds: [] } } }, id: 'bad:hum', missing: 'subtitles.bad.hum', repair: lang({ 'subtitles.bad.hum': 'It hums' }) },
  'name': { files: { 'assets/bad/models/item/rod.json': STONE }, has: { item: ['bad:rod'] }, id: 'bad:rod', missing: 'item.bad.rod', repair: lang({ 'item.bad.rod': 'Rod' }) },
  'block name': { files: { 'assets/bad/blockstates/thing.json': PLAIN, 'assets/bad/models/block/thing.json': STONE }, has: { block: ['bad:thing'] }, id: 'bad:thing', missing: 'block.bad.thing', repair: lang({ 'block.bad.thing': 'Thing' }) },
  'particle': { files: { 'data/bad/worldgen/biome/moor.json': { effects: { particle: { probability: 0.1, options: { type: 'bad:mist' } } } }, ...lang({ 'biome.bad.moor': 'Moor' }) }, id: 'bad:mist', missing: 'a particle of that name', repair: { 'assets/bad/particles/mist.json': { textures: [] } } },
  'text in data': { files: { 'data/bad/advancement/a.json': { display: { title: { translate: 'advancement.bad.a' } } } }, id: 'bad:a', missing: 'advancement.bad.a', repair: lang({ 'advancement.bad.a': 'A' }) },
  'text in code': { files: thing(['text', 'gui.bad.hello'], TEXT), id: 'bad/Thing', missing: 'gui.bad.hello', repair: lang({ 'gui.bad.hello': 'Hello' }) },
  'key binding': { files: thing(...init('net/minecraft/client/KeyMapping', 'key.bad.leap')), id: 'key.bad.leap', missing: 'key.bad.leap', repair: lang({ 'key.bad.leap': 'Leap' }) },
  'effect icon': { files: lang({ 'effect.bad.haste': 'Haste' }), id: 'bad:haste', missing: 'assets/bad/textures/mob_effect/haste.png', repair: { 'assets/bad/textures/mob_effect/haste.png': png() } },
  'painting': { files: { 'data/bad/painting_variant/cow.json': { asset_id: 'bad:cow' }, ...lang({ 'painting.bad.cow.title': 'Cow', 'painting.bad.cow.author': 'Me' }) }, id: 'bad:cow', missing: 'assets/bad/textures/painting/cow.png', repair: { 'assets/bad/textures/painting/cow.png': png() } },
  'trim': { files: { 'data/bad/trim_material/tin.json': { asset_name: 'tin' } }, id: 'bad:tin', missing: 'the colours "tin" in atlases/armor_trims.json', repair: { 'assets/minecraft/atlases/armor_trims.json': { sources: [{ type: 'paletted_permutations', textures: ['minecraft:block/stone'], palette_key: 'minecraft:block/stone', permutations: { tin: 'minecraft:block/stone' } }] } } },
  'banner pattern': { files: { 'data/bad/banner_pattern/eye.json': { asset_id: 'bad:eye' }, 'assets/minecraft/atlases/shield_patterns.json': { sources: [{ type: 'single', resource: 'minecraft:block/stone', sprite: 'bad:entity/shield/eye' }] } }, atlas: true, id: 'bad:eye', missing: 'assets/bad/textures/entity/banner/eye.png', repair: { 'assets/minecraft/atlases/banner_patterns.json': { sources: [{ type: 'single', resource: 'minecraft:block/stone', sprite: 'bad:entity/banner/eye' }] } } },
  'worn armour': { files: thing(...init('net/minecraft/world/item/ArmorMaterial$Layer', 'bad', 'tin')), id: 'bad:tin', missing: 'assets/bad/textures/models/armor/tin_layer_1.png', repair: { 'assets/bad/textures/models/armor/tin_layer_1.png': png() } },
  'sign or boat': { files: { 'assets/bad/models/item/elm_boat.json': STONE, ...lang({ 'item.bad.elm_boat': 'Elm Boat' }) }, has: { item: ['bad:elm_boat'] }, id: 'bad:elm_boat', missing: 'assets/bad/textures/entity/boat/elm.png', repair: { 'assets/bad/textures/entity/boat/elm.png': png() } },
  'texture in code': { files: thing(['text', 'bad'], ['text', 'textures/gui/book.png'], RL), id: 'bad/Thing', missing: 'assets/bad/textures/gui/book.png', repair: { 'assets/bad/textures/gui/book.png': png() } },
  'model in code': { files: block(PLAIN, { loader: 'neoforge:obj', model: 'bad:models/thing.obj', textures: { particle: 'minecraft:block/stone' } }), has: BLOCK, id: 'bad:thing', missing: 'assets/bad/models/thing.obj', repair: { 'assets/bad/models/thing.obj': 'v 0 0 0' } },
  'animation': { files: { ...thing(['text', 'walk'], ['call', 'software/bernie/geckolib/animation/RawAnimation', 'thenLoop', '()V']), 'assets/bad/animations/crab.animation.json': { animations: { idle: {} } } }, id: 'bad/Thing', missing: 'an animation named "walk"', repair: { 'assets/bad/animations/crab.animation.json': { animations: { walk: {} } } } },
  'texture in data': { files: { 'data/bad/page/a.json': { icon: 'bad:textures/gui/a.png' } }, id: 'bad:a', missing: 'assets/bad/textures/gui/a.png', repair: { 'assets/bad/textures/gui/a.png': png() } },
  'font picture': { files: { 'assets/bad/font/runes.json': { providers: [{ type: 'bitmap', file: 'bad:font/runes.png' }] } }, id: 'bad:runes', missing: 'assets/bad/textures/font/runes.png', repair: { 'assets/bad/textures/font/runes.png': png() } },
  'shader': { files: { 'assets/bad/shaders/core/fog.json': { vertex: 'fog', fragment: 'bad:fog' }, 'assets/bad/shaders/core/fog.vsh': 'x' }, id: 'bad:core/fog', missing: 'assets/bad/shaders/core/fog.fsh', repair: { 'assets/bad/shaders/core/fog.fsh': 'x' } },
  'animated texture': { files: { 'assets/bad/textures/block/lamp.png': png(16, 32), 'assets/bad/textures/block/lamp.png.mcmeta': { animation: { frames: [0, 1, 2] } } }, id: 'assets/bad/textures/block/lamp.png', missing: 'frame 2 of 2 (they are counted from 0)', repair: { 'assets/bad/textures/block/lamp.png': png(16, 48) } },
  'mod logo': { files: {}, more: 'logoFile = "bad.png"', id: 'bad', missing: 'bad.png', repair: null },
  'broken file': { files: { 'assets/bad/sounds.json': '{ "hum": ' }, id: 'assets/bad/sounds.json', missing: /^readable JSON: /, repair: null },
  'file name': { files: { 'assets/bad/textures/block/Big Lamp.png': png() }, id: 'assets/bad/textures/block/Big Lamp.png', missing: 'a name in small letters without spaces', repair: null },
};

function find(plant, ...above) {
  const layers = layersOf(jar('minecraft', GAME), jar('bad', plant.files, plant.more), ...above.map((files, i) => jar(`above${i}`, files)));
  const has = plant.has || {};
  // The blocks of a plant have an item too, unless the plant is about just that.
  const item = [...(has.item || []), ...(has.pick || [])];
  if (has.pick) layers.push({ id: 'items', mods: [], files: new Map(has.pick.map((id) => [`assets/${id.split(':')[0]}/models/item/${id.split(':')[1]}.json`, { text: J(STONE) }])) });
  const world = makeWorld(layers, { block: new Set(has.block), item: new Set(item), entity_type: new Set() });
  return scan(world).findings;
}
const say = (list) => list.map((f) => `${f.kind} | ${f.id} | ${f.missing}`);

// ---- the tests ----------------------------------------------------------------------------------------------

let passed = 0;
const test = (name, fn) => {
  try { fn(); passed++; } catch (err) { console.log(`FAILED ${name}: ${err.message}`); process.exitCode = 1; }
};

test('a whole pack without a gap gives no finding', () => assert.deepStrictEqual(say(find({ files: {} })), []));
test('every kind has a planted gap', () => assert.deepStrictEqual(Object.keys(KINDS).filter((k) => !PLANTS[k]), []));
for (const [kind, plant] of Object.entries(PLANTS)) {
  test(`finds a planted gap: ${kind}`, () => {
    const found = find(plant);
    assert.strictEqual(found.length, 1, `wanted one finding, got: ${say(found).join('; ') || 'none'}`);
    const { missing, ...rest } = plant;
    assert.deepStrictEqual([found[0].kind, found[0].id], [kind, rest.id]);
    if (missing instanceof RegExp) assert.match(found[0].missing, missing); else assert.strictEqual(found[0].missing, missing);
    if (!plant.atlas) assert.strictEqual(found[0].layer, 'bad');
  });
  if (plant.repair) test(`a pack above mends it: ${kind}`, () => assert.deepStrictEqual(say(find(plant, plant.repair)), []));
}

test('the pack above wins, also when it is the broken one', () => {
  const good = { files: block(PLAIN, STONE), has: BLOCK };
  assert.deepStrictEqual(say(find(good)), []);
  assert.deepStrictEqual(say(find(good, { 'assets/bad/models/block/thing.json': { parent: 'bad:block/gone' } })), ['parent model | bad:thing | assets/bad/models/block/gone.json']);
});

test('every way a data file of ours names a sound', () => {
  const ways = [{ sound: 'bad:x' }, { strike_sound: { id: 'bad:x', volume: 1 } }, { symptoms: { rattle: 'bad:x' } }, { sounds: { start: 'bad:x', end: 'minecraft:ok' } }];
  const ok = { 'assets/minecraft/sounds.json': { ok: { sounds: [] } } };
  for (const way of ways) assert.deepStrictEqual(say(find({ files: { 'data/bad/tone/a.json': way } }, ok)), ['sound event | bad:a | bad:x'], JSON.stringify(way));
});

test("Cantrip's word for no sound is no gap in its own files, and anywhere else it is", () => {
  const at = (path, sound) => say(find({ files: { [path]: { look: { cast: { sound } } } } }));
  assert.deepStrictEqual(at('data/bad/cantrip/spell/a.json', 'cantrip:none'), []);
  assert.deepStrictEqual(at('data/bad/cantrip/spell/a.json', 'cantrip:gone'), ['sound event | bad:spell/a | cantrip:gone']);
  assert.deepStrictEqual(at('data/bad/tone/a.json', 'cantrip:none'), ['sound event | bad:a | cantrip:none']);
});

test("an EMI tab that says its own name needs no text for EMI's key", () => {
  const TAB = 'dev/emi/emi/api/recipe/EmiRecipeCategory';
  const tab = (more) => say(find({ files: { 'bad/Tab.class': classFile('bad/Tab', [['text', 'bad'], ['text', 'oven'], RL, ['call', TAB, '<init>', '(Lnet/minecraft/resources/ResourceLocation;)V']], { parent: TAB, more }) } }));
  assert.deepStrictEqual(tab([]), ['text in code | bad:oven | emi.category.bad.oven']);
  assert.deepStrictEqual(tab([['getName', '()Lnet/minecraft/network/chat/Component;']]), []);
  assert.strictEqual(tab([['getName', '(I)Ljava/lang/String;']]).length, 1, 'another method of that name');
});

test('the code of a mod on the closed list is not read, nor that of a jar inside it; its files are', () => {
  const asks = (id) => ({ [`${id}/Thing.class`]: classFile(`${id}/Thing`, [['text', `gui.${id}.lost`], TEXT]) });
  const needs = '[[dependencies.other]]' + NL + 'modId = "shut_mod"';
  const pack = () => layersOf(
    jar('minecraft', GAME),
    jar('shut_mod', { ...asks('shut_mod'), 'data/shut_mod/tone/a.json': { sound: 'shut_mod:gone' }, 'META-INF/jarjar/inside.jar': jar('inside', asks('inside')) }),
    jar('other', asks('other'), needs));
  const told = () => { const l = pack(); return [say(scan(makeWorld(l, {})).findings).sort(), l.filter((x) => x.shut).map((x) => x.id).sort()]; };
  const text = (id) => `text in code | ${id}/Thing | gui.${id}.lost`;
  const sound = 'sound event | shut_mod:a | shut_mod:gone';
  assert.deepStrictEqual(told(), [[sound, text('inside'), text('other'), text('shut_mod')], []], 'open while it is not listed');
  CLOSED.push({ mod: 'shut_mod', why: 'a test' });
  try { assert.deepStrictEqual(told(), [[sound, text('other')], ['inside', 'shut_mod']]); } finally { CLOSED.pop(); }
});

test('a loader named the long way is read too', () => {
  const plant = { files: block(PLAIN, { loader: { id: 'neoforge:obj', optional: true }, model: 'bad:models/thing.obj', textures: { particle: 'minecraft:block/stone' } }), has: BLOCK };
  assert.deepStrictEqual(say(find(plant)), ['model in code | bad:thing | assets/bad/models/thing.obj']);
});

test('language files and sounds.json of all packs count together', () => {
  assert.deepStrictEqual(say(find({ files: thing(['text', 'gui.bad.a'], TEXT, ['text', 'gui.bad.b'], TEXT) }, lang({ 'gui.bad.a': 'A' }), lang({ 'gui.bad.b': 'B' }))), []);
  const two = PLANTS['sound of an event'];
  assert.deepStrictEqual(say(find(two, { 'assets/bad/sounds.json': { hum: { replace: true, sounds: [] } } })), []);
});

test('a face nobody can see needs no texture', () => {
  const cube = (from, to, texture, ...sides) => ({ from, to, faces: faces(texture, ...sides) });
  const bowl = (...elements) => find({ files: block(PLAIN, { textures: { a: 'minecraft:block/stone', particle: '#a' }, elements }), has: BLOCK });
  assert.deepStrictEqual(say(bowl(cube([0, 0, 0], [16, 0, 16], '#a', 'up'), cube([0, 0, 0], [16, 0, 16], '#gone', 'north'))), []);
  // One that another element covers may show through a hole in that one's picture, so it is told.
  assert.strictEqual(bowl(cube([4, 0, 4], [12, 8, 12], '#gone', 'east'), cube([12, 0, 0], [16, 8, 16], '#a', 'up')).length, 1);
});

test('break particles are asked of the first part only', () => {
  const parts = (first, second) => ({ multipart: [{ apply: { model: first } }, { when: { lit: 'true' }, apply: { model: second } }] });
  const bare = { textures: { a: 'minecraft:block/stone' }, elements: [{ from: [0, 0, 0], to: [8, 8, 8], faces: faces('#a', 'up') }] };
  const files = (a, b) => ({ ...block(parts(a, b)), 'assets/bad/models/block/bare.json': bare, 'assets/bad/models/block/full.json': STONE });
  assert.deepStrictEqual(say(find({ files: files('bad:block/full', 'bad:block/bare'), has: BLOCK })), []);
  assert.deepStrictEqual(say(find({ files: files('bad:block/bare', 'bad:block/full'), has: BLOCK })), ['break particles | bad:thing | textures.particle']);
});

test('code: names built from parts, other mods, constants nobody reads', () => {
  const built = `textures/gui/${PART}_tab.png`;
  const own = (...steps) => say(find({ files: { ...thing(...steps), 'assets/bad/textures/gui/red_tab.png': png() } }));
  assert.deepStrictEqual(own(['built', built]), []);
  assert.deepStrictEqual(own(['built', `textures/gui/${PART}_page.png`]), ['texture in code | bad/Thing | assets/bad/textures/gui/*_page.png']);
  assert.deepStrictEqual(own(['text', 'not_here'], ['text', 'textures/gui/book.png'], RL), [], 'a picture of a mod that is not installed');
  const kept = [['text', 'bad'], ['text', 'textures/gui/book.png'], RL, ['put', 'bad/Thing', 'BOOK']];
  assert.deepStrictEqual(own(...kept), [], 'a constant that nobody reads');
  assert.strictEqual(own(...kept, ['get', 'bad/Thing', 'BOOK']).length, 1, 'read by its own class');
  assert.strictEqual(find({ files: { ...thing(...kept), 'bad/Screen.class': classFile('bad/Screen', [['get', 'bad/Thing', 'BOOK']]) } }).length, 1, 'read by another class');
});

test('reads what a class does, in order', () => {
  const c = readClass(classFile('a/B', [['text', 'x'], ['get', 'a/C', 'D'], ['array'], ['call', 'a/E', 'f', '()V']]));
  assert.strictEqual(c.name, 'a/B');
  assert.deepStrictEqual(c.methods()[0].steps.map((s) => s.op + (s.value || s.name || '')), ['textx', 'getD', 'array', 'callf']);
});

test('data that this pack does not load is left alone', () => {
  const page = { icon: 'bad:textures/gui/a.png', 'neoforge:conditions': [{ type: 'neoforge:mod_loaded', modid: 'not_here' }] };
  const layers = layersOf(jar('minecraft', GAME), jar('bad', { 'data/bad/page/a.json': page }));
  const world = makeWorld(layers, {});
  world.mods = new Set(['minecraft', 'bad']);
  assert.deepStrictEqual(say(scan(world).findings), []);
  world.mods.add('not_here');
  assert.strictEqual(scan(makeWorld(layers, {})).findings.length, 1);
});

test('jars inside jars: the newest of two is the one that counts', () => {
  const lib = (v, files) => [`META-INF/jarjar/lib-${v}.jar`, jar('lib', files)];
  const outer = (id, inner) => zip([['META-INF/neoforge.mods.toml', toml(id)], inner]);
  const layers = layersOf(outer('one', lib('1.9.0', { 'assets/lib/old.json': '{}' })), outer('two', lib('1.10.0', { 'assets/lib/new.json': '{}' })));
  assert.deepStrictEqual(layers.map((l) => l.id).sort(), ['lib', 'one', 'two']);
  assert.ok(layers.find((l) => l.id === 'lib').files.has('assets/lib/new.json'));
});

test('JSON as loose as the game reads it', () => {
  const [q, tab] = [String.fromCharCode(34), String.fromCharCode(9)];
  assert.deepStrictEqual(looseJson(`${String.fromCharCode(0xfeff)}{ // note${NL} ${q}a${q}: [1, 2,], /* more */ ${q}b//${q}: ${q}x${NL}${tab}y${q}, } trailing`), { a: [1, 2], 'b//': `x${NL}${tab}y` });
  assert.throws(() => looseJson('{ "a": '));
});

test('our own scripts', () => {
  const facts = scriptFacts(["Text.translate('message.x.y')", "// Text.translate('message.x.old')", "const skin = 'x:textures/entity/a.png'", "{ particle: 'x:mist', sound: 'x:hum' }"].join(NL), 's.js');
  assert.deepStrictEqual(facts.map((f) => `${f.type} ${f.value}`).sort(), ['particle x:mist', 'path x:textures/entity/a.png', 'sound x:hum', 'text message.x.y']);
});

const LOG = [
  "[t] [x/INFO] [y/]: Reloading ResourceManager: vanilla, mod_resources, mod/a, mod/b,c, KubeJS Virtual Resource Pack [Before Mods, x], KubeJS File Resource Pack",
  "[t] Exception loading blockstate definition: 'bad:blockstates/x.json' missing model for variant: 'bad:thing#lit=true'",
  "[t] Unable to load model: 'bad:block/gone' referenced from: bad:thing#: java.io.FileNotFoundException",
  '[t] Missing textures in model bad:lamp#lit=true:',
  '    minecraft:textures/atlas/blocks.png:bad:block/lamp',
  '[t] Missing sound for event: bad:hum',
  '[t] File bad:sounds/hum.ogg does not exist, cannot add it to event bad:hum',
  '[t] Failed to load texture: bad:textures/entity/crab.png',
].join(NL);

test('the log: the order of the packs and what it calls missing', () => {
  assert.deepStrictEqual(packOrder(LOG), ['vanilla', 'mod_resources', 'mod/a', 'mod/b,c', 'KubeJS Virtual Resource Pack [Before Mods,x]', 'KubeJS File Resource Pack']);
  assert.deepStrictEqual(logGaps(LOG + NL + LOG).map((g) => `${g.kind} ${g.id} ${g.missing || ''}`.trim()), [
    'blockstate bad:thing', 'model bad:thing bad:block/gone', 'model texture bad:lamp bad:block/lamp', 'registered sound bad:hum', 'sound file bad:hum bad:sounds/hum.ogg', 'texture when shown bad:textures/entity/crab.png']);
});

test('the log judges what is loaded at the start', () => {
  const findings = [
    { kind: 'block model', id: 'bad:thing', missing: 'assets/bad/models/block/gone.json' },
    { kind: 'model texture', id: 'bad:lamp', missing: 'assets/bad/textures/block/lamp.png' },
    { kind: 'blockstate', id: 'bad:made_at_run_time', missing: 'assets/bad/blockstates/made_at_run_time.json' },
    { kind: 'texture slot', id: 'bad:thing', missing: '#all' },
  ];
  const only = compare(findings, logGaps(LOG));
  assert.deepStrictEqual(findings.map((f) => f.log), [true, true, false, undefined]);
  assert.deepStrictEqual(only.map((g) => g.kind), ['blockstate', 'registered sound', 'sound file', 'texture when shown']);
});

test('a log is good only when the game got through loading its files', () => {
  const whole = ['[23Dec2026 21:41:33.552] [main/INFO] [x/]: args', LOG, '[t] Sound engine started', '[t] Created: 4096x4096x4 minecraft:textures/atlas/blocks.png-atlas'].join(NL);
  assert.deepStrictEqual(logState(whole), { started: new Date(2026, 11, 23, 21, 41, 33).getTime(), loaded: true });
  assert.strictEqual(logState(whole.split(NL).slice(0, -1).join(NL)).loaded, false);
  assert.strictEqual(logState(LOG).loaded, false);
  assert.deepStrictEqual(logState(''), { started: undefined, loaded: false });
});

test('what is new: nothing the log can not judge is set aside, and no explanation hides more than it did', () => {
  const made = (layer) => ({ kind: 'item model', id: `${layer}:x`, layer, missing: 'x.json', log: false });
  const found = () => [made('a'), made('b'), { kind: 'name', id: 'a:one', layer: 'a' }, { kind: 'name', id: 'a:two', layer: 'a' }];
  const shown = { kind: 'texture when shown', id: 'a:textures/entity/crab.png' };
  const known = [{ kind: 'name', id: 'a:*', n: 2 }, { kind: 'subtitle', id: 'a:gone' }, { kind: 'sound when played', id: 'a:fish' }];
  const run = (more) => sortOut({ findings: found(), onlyLog: [shown], known, loaded: true, ...more });
  const ids = (list) => list.map((f) => f.id);
  assert.deepStrictEqual(ids(run().atRun), ['a:x', 'b:x']);
  assert.deepStrictEqual(ids(run().fresh), []);
  assert.deepStrictEqual(ids(run().newInLog), ['a:textures/entity/crab.png']);
  assert.deepStrictEqual(ids(run().idle), ['a:gone']);
  assert.deepStrictEqual(run().more, []);
  assert.deepStrictEqual(ids(run({ newer: new Set(['b']) }).fresh), ['b:x']);
  const by = (from) => ({ ...made('c'), by: from });
  const changed = new Set(['assets/c/models/item/x.json']);
  assert.deepStrictEqual(ids(run({ findings: [by('c:item/x')], changed }).fresh), ['c:x'], 'a file of ours that the game of that log had not read as it is');
  assert.deepStrictEqual(ids(run({ findings: [by('c:item/y')], changed }).fresh), []);
  assert.deepStrictEqual(ids(run({ loaded: false }).fresh), ['a:x', 'b:x']);
  assert.deepStrictEqual(run({ known: [{ kind: 'name', id: 'a:*' }] }).more.map((k) => k.now), [2]);
  assert.deepStrictEqual(run({ known: [{ kind: 'name', id: 'a:*', n: 'any' }] }).more, []);
});

test('an explanation fits by its words and stars, and nothing else', () => {
  const known = [{ kind: 'name', id: 'dt*:*_leaves', what: 'trees' }, { layer: 'bad', missing: 'a.b', what: 'text' }];
  assert.strictEqual(verdictOf({ kind: 'name', id: 'dtbop:fir_leaves' }, known).what, 'trees');
  assert.strictEqual(verdictOf({ kind: 'name', id: 'dtbop:fir_leaves_x' }, known), undefined);
  assert.strictEqual(verdictOf({ kind: 'subtitle', id: 'dtbop:fir_leaves' }, known), undefined);
  assert.strictEqual(verdictOf({ kind: 'text in code', layer: 'bad', missing: 'a.b' }, known).what, 'text');
  assert.strictEqual(verdictOf({ kind: 'text in code', layer: 'bad', missing: 'axb' }, known), undefined);
});

test('every explanation in the list can fit something and says what a player sees', () => {
  const { known } = JSON.parse(require('fs').readFileSync(require('path').join(__dirname, 'missing-assets.json'), 'utf8'));
  const kinds = new Set([...Object.keys(KINDS), 'step sound', 'leaf colour', 'held light', 'texture when shown', 'sound when played']);
  const twice = new Set();
  for (const k of known) {
    const where = JSON.stringify(k);
    assert.ok(kinds.has(k.kind), `no such kind: ${where}`);
    assert.ok(['yes', 'rarely', 'no'].includes(k.seen), `seen is yes, rarely or no: ${where}`);
    assert.ok(k.what, `says nothing: ${where}`);
    assert.ok(k.n === undefined || k.n === 'any' || k.n > 1, `n is a number above 1 or "any": ${where}`);
    assert.ok(k.layer || k.id || k.missing, `would explain a whole kind: ${where}`);
    const key = [k.kind, k.layer, k.id, k.missing, k.by].join('|');
    assert.ok(!twice.has(key), `twice: ${where}`);
    twice.add(key);
  }
});

console.log(`${passed} passed${process.exitCode ? ', some FAILED' : ''}`);
