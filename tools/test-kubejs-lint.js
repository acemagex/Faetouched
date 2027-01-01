// Tests tools/kubejs-lint.js: the B-046 smoke-test bugs are the regression set.
// Run with: node tools/test-kubejs-lint.js
'use strict';
const assert = require('assert');
const fs = require('fs');
const path = require('path');
const { parseJavap, stripJs, lintSource, indexTable, loadTable } = require('./kubejs-lint');

let passed = 0;
const test = (name, fn) => { fn(); passed++; console.log(`ok - ${name}`); };

const table = loadTable();
const byName = indexTable(table);
const names = (src) => lintSource(src, byName).map((h) => h.name);

// --- the table, read from the real jar ---
test('table holds the known renames and hides', () => {
  const find = (n, a) => table.entries.find((e) => e.name === n && e.action === a && e.classes.length);
  assert.strictEqual(find('getStringUUID', 'renamed').to, 'getStringUuid');
  assert.strictEqual(find('getUUID', 'renamed').to, 'getUuid');
  assert.strictEqual(find('getYRot', 'renamed').to, 'getYaw');
  assert.strictEqual(find('getType', 'renamed').to, 'getEntityType');
  assert.strictEqual(find('getPersistentData', 'renamed').to, 'getForgePersistentData');
  assert.strictEqual(find('getGameTime', 'renamed').to, 'getTime');
  assert.strictEqual(find('dimension', 'renamed').to, 'getDimensionKey');
  assert.ok(find('level', 'hidden'), 'Entity.level() hidden');
  assert.ok(find('hurt', 'hidden'), 'Entity.hurt hidden');
  assert.ok(find('level', 'hidden').classes.includes('net.minecraft.world.entity.Entity'));
});

// --- B-046 regression: the original calls ---
test('B-046: mob.level().getGameTime()', () => {
  assert.deepStrictEqual(names('function now(mob) { return mob.level().getGameTime() }'), ['level', 'getGameTime']);
});
test('B-046: mob.getStringUUID()', () => {
  assert.deepStrictEqual(names('const id = mob.getStringUUID();'), ['getStringUUID']);
});
test('B-046: entity.getYRot()', () => {
  assert.deepStrictEqual(names('let yaw = entity.getYRot() * Math.PI / 180'), ['getYRot']);
});
test('B-046: entity.getPersistentData()', () => {
  assert.deepStrictEqual(names("entity.getPersistentData().putInt('n', 1)"), ['getPersistentData']);
});
test('B-046: context.entity.getType().create(level)', () => {
  assert.deepStrictEqual(names('const copy = context.entity.getType().create(level)'), ['getType']);
});

// --- B-046 regression: the fixed scripts, kept in prototypes/custom-mobs/smoke-test/, are clean ---
test('B-046: fixed smoke scripts give no warnings', () => {
  const root = path.join(__dirname, '..');
  for (const f of ['prototypes/custom-mobs/smoke-test/server_scripts/smoke_goals.js', 'prototypes/custom-mobs/smoke-test/startup_scripts/smoke_entities.js']) {
    const src = fs.readFileSync(path.join(root, f), 'utf8');
    assert.deepStrictEqual(lintSource(src, byName, f).map((h) => `${h.line}:${h.name}`), [], f);
  }
});

// --- functions declared in a block ---
const refused = (src) => lintSource(src, byName).filter((h) => h.refused).map((h) => `${h.line}:${h.name}`);
test('a function declared in a block is refused', () => {
  assert.deepStrictEqual(refused('if (ON) {\n  var a = 1\n  function kit() { return a }\n  go(kit)\n}'), ['3:kit'], 'after a line without a semicolon');
  for (const open of ['if (a(b)) {', 'if (a) { b() } else {', 'for (var i = 0; i < 3; i++) {', 'while (a) {', 'do {', 'try {', 'try { a() } catch (e) {', 'try { a() } finally {', 'go(); {', 'x.on(function (e) { if (e) {', 'x.on((e) => { if (e) {']) {
    assert.deepStrictEqual(refused(`${open}\n  function f() {}\n}`), ['2:f'], open);
  }
  assert.deepStrictEqual(refused("if (a) {\n  say('x')\n  function f() {}\n  function g() {}\n}"), ['3:f', '4:g']);
});
test('functions that KubeJS does define pass', () => {
  for (const src of [
    'function f() {\n  function g() {}\n}', 'x.on(function (e) {\n  if (!e) return\n  function g() {}\n})', 'x.on((e) => {\n  function g() {}\n})',
    'if (a) {\n  var f = function () {}\n}', 'if (a) {\n  x.each(function () {\n    function g() {}\n  })\n}', 'if (a) {\n  x.on(function named() {})\n}',
    'if (a) {\n  b = {\n    c: function d() {}\n  }\n}', 'if (a) {\n  return function f() {}\n}', 'var o = {\n  m() {\n    function g() {}\n  }\n}',
    '// if (a) { function f() {} }', "var s = 'if (a) { function f() {} }'", 'if (a) b()\nfunction f() {}', 'if (a) { b() }\nfunction f() {}',
  ]) assert.deepStrictEqual(refused(src), [], src);
});

// --- false positives the tool must avoid ---
test('comments and strings are not code', () => {
  assert.deepStrictEqual(names("// mob.getStringUUID()\n/* entity.getYRot() */\nconst s = 'x.getUUID()'; const t = \"y.level()\""), []);
  assert.deepStrictEqual(names('const r = /a.level()/; x.getUUID()'), ['getUUID']);
  assert.deepStrictEqual(names('const u = `${a}.getYRot()`; b.getYRot()'), ['getYRot']);
});
test('argument count must match the vanilla member', () => {
  assert.deepStrictEqual(names('list.push(a); arr.push(x, y)'), []);
  assert.deepStrictEqual(names('e.push(1, 0.5, 0)'), ['push']);
  assert.deepStrictEqual(names('e.level(x)'), []);
  assert.deepStrictEqual(names('e.getUUID(\n)'), ['getUUID']);
  assert.deepStrictEqual(names('e.moveTo(f(a, b), c, [d, e])'), ['moveTo']);
});
test('hidden overloads KubeJS replaces stay quiet unless --all', () => {
  assert.deepStrictEqual(names('stack.set(t, v); map.set(k, v); source.sendSuccess(c, false)'), []);
  assert.ok(lintSource('stack.set(t, v)', byName, 'x', { all: true }).length >= 1);
});
test('LevelData.getGameTime is not Level.getGameTime', () => {
  assert.deepStrictEqual(names('level.getLevelData().getGameTime(); level.levelData.getGameTime()'), []);
  assert.deepStrictEqual(names('level.getGameTime()'), ['getGameTime']);
});
test('getType counts only on an entity-like receiver', () => {
  assert.deepStrictEqual(names('event.getType(); fs.getType(); be.getType(); blockEntity.getType(); holder.value().getType()'), []);
  assert.deepStrictEqual(names('mob.getType(); this.entity.getType(); player.getType()'), ['getType', 'getType', 'getType']);
  assert.strictEqual(lintSource('event.getType()', byName, 'x', { all: true }).length, 1);
});
test('kubejs-lint-ignore silences one line, by name or all', () => {
  assert.deepStrictEqual(names('be.getType() // kubejs-lint-ignore getType: a BlockEntity\nmob.getType()'), ['getType']);
  assert.deepStrictEqual(names('be.getType(); m.getUUID() // kubejs-lint-ignore'), []);
  assert.deepStrictEqual(names('be.getType(); m.getUUID() // kubejs-lint-ignore getType: block entity'), ['getUUID']);
});
test('line and column are reported', () => {
  const [h] = lintSource('a\n  b.getYRot()', byName, 'f.js');
  assert.deepStrictEqual([h.line, h.col], [2, 4]);
});
test('an unterminated literal keeps later lines aligned (comments land on the right line)', () => {
  // A string or a division read as a regex can run to the line end; its newline must still be counted.
  assert.deepStrictEqual(names("let q = 'open\nm.getStringUUID() // kubejs-lint-ignore getStringUUID: test"), []);
  assert.deepStrictEqual(names("let q = 'open\nm.getStringUUID()"), ['getStringUUID']);
});
test('parameter counts: descriptors, and generic commas are not separators', () => {
  const { paramCount } = require('./kubejs-lint');
  assert.strictEqual(paramCount('', '    descriptor: (Ljava/util/Map;[[IJLjava/lang/String;)V'), 4);
  assert.strictEqual(paramCount('java.util.Map<java.lang.String, java.lang.Integer>, int'), 2);
  assert.strictEqual(paramCount(''), 0);
  const tp7 = table.entries.find((e) => e.name === 'teleportTo' && e.params === 7);
  assert.ok(tp7 && !tp7.replaced, 'teleportTo/7 has no 7-argument KubeJS replacement');
});
test('stripJs keeps line count', () => {
  const src = "a /* x\ny */ b 'c'\n`d\ne` f";
  assert.strictEqual(stripJs(src).code.split('\n').length, src.split('\n').length);
});

// --- javap parsing on a fixed sample ---
test('parseJavap reads @Shadow members with @RemapForJS and @HideFromJS', () => {
  const sample = [
    'Classfile jar:file:///x.jar!/dev/latvian/mods/kubejs/core/mixin/FooMixin.class',
    'public abstract class dev.latvian.mods.kubejs.core.mixin.FooMixin implements dev.latvian.mods.kubejs.core.FooKJS',
    '{',
    '  public abstract java.lang.String getName();',
    '    descriptor: ()Ljava/lang/String;',
    '    RuntimeVisibleAnnotations:',
    '      0: #40()',
    '        org.spongepowered.asm.mixin.Shadow',
    '      1: #41(#42=s#88)',
    '        dev.latvian.mods.rhino.util.RemapForJS(',
    '          value="getNameKjs"',
    '        )',
    '',
    '  public abstract boolean hurt(net.minecraft.world.damagesource.DamageSource, float);',
    '    RuntimeVisibleAnnotations:',
    '      0: #40()',
    '        org.spongepowered.asm.mixin.Shadow',
    '      1: #79()',
    '        dev.latvian.mods.rhino.util.HideFromJS',
    '',
    '  public void kjs$own();',
    '    RuntimeVisibleAnnotations:',
    '      0: #79()',
    '        dev.latvian.mods.rhino.util.HideFromJS',
    '',
    '  public int tickCount;',
    '    RuntimeVisibleAnnotations:',
    '      0: #40()',
    '        org.spongepowered.asm.mixin.Shadow',
    '      1: #41(#42=s#38)',
    '        dev.latvian.mods.rhino.util.RemapForJS(',
    '          value="tickCount"',
    '        )',
    '}',
    'RuntimeInvisibleAnnotations:',
    '  0: #182(#42=[c#183])',
    '    org.spongepowered.asm.mixin.Mixin(',
    '      value=[class Lnet/minecraft/world/Foo;]',
    '    )',
  ].join('\n');
  const got = parseJavap(sample).map((e) => [e.name, e.params, e.action, e.to || '', e.classes.join()]);
  assert.deepStrictEqual(got, [
    ['getName', 0, 'renamed', 'getNameKjs', 'net.minecraft.world.Foo'],
    ['hurt', 2, 'hidden', '', 'net.minecraft.world.Foo'],
  ]);
});

console.log(`${passed} tests passed`);
