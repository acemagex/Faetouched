// Tests for tools/suite.js and testpack.js's suite exception, on class files and jars made here byte by byte and a
// throwaway git repository: no Gradle build is run (`node tools/suite.js mutants` proves the rules on real builds).
//   node tools/test-suite.js
'use strict';
const assert = require('assert');
const fs = require('fs');
const { tempDir, tempRoot } = require('./temp.js');
const path = require('path');
const { spawnSync } = require('child_process');
const s = require('./suite.js');
const { zipFiles, suiteJarEntry } = require('./testpack.js');

let passed = 0;
function test(name, fn) {
  try {
    fn();
    passed++;
  } catch (e) {
    console.error(`FAIL ${name}\n  ${e.stack}`);
    process.exitCode = 1;
  }
}

// A minimal class file: its name, java/lang/Object as super, a Long constant (two pool slots), then the given
// Class constants and Utf8 strings. No fields or methods; with annotations, a class-level RuntimeVisibleAnnotations
// attribute holding those annotation types (descriptors), each with no values (B-124's rule 4 entry class).
function classFile(name, { classes = [], strings = [], annotations = [] } = {}) {
  const pool = [];
  let slots = 0;
  const utf8s = new Map();
  const add = (buf, width = 1) => { pool.push(buf); slots += width; return slots - width + 1; };
  const utf8 = (text) => {
    if (utf8s.has(text)) return utf8s.get(text);
    const b = Buffer.from(text, 'utf8');
    const h = Buffer.alloc(3);
    h[0] = 1;
    h.writeUInt16BE(b.length, 1);
    const i = add(Buffer.concat([h, b]));
    utf8s.set(text, i);
    return i;
  };
  const cls = (n) => {
    const b = Buffer.alloc(3);
    b[0] = 7;
    b.writeUInt16BE(utf8(n), 1);
    return add(b);
  };
  const self = cls(name);
  const sup = cls('java/lang/Object');
  const long = Buffer.alloc(9);
  long[0] = 5;
  add(long, 2);
  for (const c of classes) cls(c);
  for (const t of strings) utf8(t);
  const annIdx = annotations.length ? utf8('RuntimeVisibleAnnotations') : 0;
  const types = annotations.map((a) => utf8(a));
  const head = Buffer.alloc(10);
  head.writeUInt32BE(0xcafebabe, 0);
  head.writeUInt16BE(65, 6);
  head.writeUInt16BE(slots + 1, 8);
  const tail = Buffer.alloc(14);
  tail.writeUInt16BE(0x21, 0);
  tail.writeUInt16BE(self, 2);
  tail.writeUInt16BE(sup, 4);
  if (!annotations.length) return Buffer.concat([head, ...pool, tail]);
  tail.writeUInt16BE(1, 12); // one class attribute
  const body = Buffer.alloc(2 + 4 * types.length);
  body.writeUInt16BE(types.length, 0);
  types.forEach((ti, k) => { body.writeUInt16BE(ti, 2 + 4 * k); body.writeUInt16BE(0, 4 + 4 * k); });
  const attr = Buffer.alloc(6);
  attr.writeUInt16BE(annIdx, 0);
  attr.writeUInt32BE(body.length, 2);
  return Buffer.concat([head, ...pool, tail, attr, body]);
}

const HEDDLE = s.SUITE_MODS.find((m) => m.id === 'heddle');
const QUALIA = s.SUITE_MODS.find((m) => m.id === 'qualia');
const props = { mod_version: '0.1.0' };
const dep = (id, type = 'required') => `[[dependencies.\${mod}]]\nmodId="${id}"\ntype="${type}"\nversionRange="[0,)"\nordering="NONE"\nside="BOTH"\n`;
function toml(mod, deps = ['neoforge', 'minecraft', ...mod.requires].map((d) => dep(d))) {
  return `modLoader="javafml"\nloaderVersion="[4,)"\nlicense="${mod.license || 'MIT'}"\n\n[[mods]]\nmodId="${mod.id}"\nversion="0.1.0"\ndisplayName="${mod.name}"\n\n${deps.join('\n').replace(/\$\{mod\}/g, mod.id)}`;
}
function modJar(mod, { stamp = 'abc', tomlText = toml(mod), files = [], api = true } = {}) {
  const root = `dev/acemagex/${mod.id}`;
  const cap = mod.name;
  return zipFiles([
    ['META-INF/MANIFEST.MF', Buffer.from(`Manifest-Version: 1.0\r\nImplementation-Title: ${cap}\r\n${s.STAMP_KEY}: ${stamp}\r\n\r\n`)],
    ['META-INF/neoforge.mods.toml', Buffer.from(tomlText)],
    [`${root}/${cap}.class`, classFile(`${root}/${cap}`, { classes: ['org/slf4j/Logger', 'net/neoforged/fml/common/Mod'], strings: ['(Lnet/neoforged/bus/api/IEventBus;Lnet/neoforged/fml/ModContainer;)V', `${cap} {} loaded`] })],
    ...(api ? [[`${root}/api/package-info.class`, classFile(`${root}/api/package-info`)]] : []),
    ...files,
  ]);
}
// The workspace's versions, as checkJars passes them (B-144: a range is checked against them, and none can't pass).
const VERSIONS = { heddle: '0.10.0', qualia: '0.9.0', knack: '0.3.1', stint: '0.1.0' };
const check = (mod, buf) => s.checkModJar(buf, mod, { props, stamp: 'abc', versions: VERSIONS });
const expectOne = (problems, re) => {
  assert.strictEqual(problems.length, 1, `expected one problem, got:\n${problems.join('\n')}`);
  assert.match(problems[0], re);
};

test('readConstantPool reads strings and class names past a two-slot Long', () => {
  const pool = s.readConstantPool(classFile('a/B', { classes: ['[Lc/D;'], strings: ['hello', '(Le/F;)V'] }));
  assert.deepStrictEqual(pool.classes, ['a/B', 'java/lang/Object', '[Lc/D;']);
  assert.ok(pool.strings.includes('hello'));
  assert.deepStrictEqual([...s.namedClasses(pool)].sort(), ['a/B', 'c/D', 'e/F', 'java/lang/Object']);
  assert.throws(() => s.readConstantPool(Buffer.from('not a class')), /not a class file/);
});

test('suiteMentions finds slashed and dotted names; tomlDependencies reads each block', () => {
  assert.deepStrictEqual(s.suiteMentions('Ldev/acemagex/heddle/api/X; dev.acemagex.qualia.Qualia').map((m) => [m.mod, m.next]), [['heddle', 'api'], ['qualia', 'Qualia']]);
  assert.deepStrictEqual(s.tomlDependencies(toml(QUALIA)).map((d) => d.modId), ['neoforge', 'minecraft', 'heddle']);
});

test('suiteModOfJar knows the suite jars only', () => {
  assert.strictEqual(s.suiteModOfJar('heddle-0.1.0.jar').id, 'heddle');
  assert.strictEqual(s.suiteModOfJar('qualia-0.1.0.jar.disabled').id, 'qualia');
  assert.strictEqual(s.suiteModOfJar('heddle.jar'), null);
  assert.strictEqual(s.suiteModOfJar('faetouched_fixes-1.3.0.jar'), null);
});

test('the clean jars pass, Qualia naming Heddle\'s api included', () => {
  assert.deepStrictEqual(check(HEDDLE, modJar(HEDDLE)), []);
  const usesApi = ['dev/acemagex/qualia/Uses.class', classFile('dev/acemagex/qualia/Uses', { classes: ['dev/acemagex/heddle/api/Thing'] })];
  assert.deepStrictEqual(check(QUALIA, modJar(QUALIA, { files: [usesApi] })), []);
});

test('rule 1: own package, an api package, an api that names nothing internal', () => {
  expectOne(check(QUALIA, modJar(QUALIA, { files: [['com/example/Stray.class', classFile('com/example/Stray')]] })), /a class outside dev\/acemagex\/qualia\//);
  expectOne(check(HEDDLE, modJar(HEDDLE, { api: false })), /no api package/);
  const leak = ['dev/acemagex/heddle/api/Leak.class', classFile('dev/acemagex/heddle/api/Leak', { strings: ['()Ldev/acemagex/heddle/internal/Impl;'] })];
  expectOne(check(HEDDLE, modJar(HEDDLE, { files: [leak] })), /the api names the internal class dev\/acemagex\/heddle\/internal\/Impl/);
});

test('rules 2 and 3 hold inside a jar that a mod carries, and its folder names are no names of mods', () => {
  const carried = (options) => ['META-INF/qualia/start.jar', zipFiles([['dev/acemagex/', Buffer.alloc(0)], ['dev/acemagex/qualia/boot/Start.class', classFile('dev/acemagex/qualia/boot/Start', options)]])];
  assert.deepStrictEqual(check(QUALIA, modJar(QUALIA, { files: [carried({})] })), []);
  expectOne(check(QUALIA, modJar(QUALIA, { files: [carried({ classes: ['dev/acemagex/knack/Knack'] })] })), /start\.jar!\/dev\/acemagex\/qualia\/boot\/Start\.class: names dev\/acemagex\/knack\/Knack/);
  expectOne(check(QUALIA, modJar(QUALIA, { files: [carried({ strings: ['faetouched:surge'] })] })), /start\.jar!.*holds the pack's namespace/);
});

test('rule 2: no other suite mod named, by class, descriptor, string or resource; declared dependencies only', () => {
  const internal = ['dev/acemagex/qualia/R.class', classFile('dev/acemagex/qualia/R', { classes: ['dev/acemagex/heddle/Heddle'] })];
  expectOne(check(QUALIA, modJar(QUALIA, { files: [internal] })), /names dev\/acemagex\/heddle\/Heddle, another suite mod outside heddle's api/);
  const apiLookalike = ['dev/acemagex/qualia/R.class', classFile('dev/acemagex/qualia/R', { classes: ['dev/acemagex/heddle/apix/Y'] })];
  expectOne(check(QUALIA, modJar(QUALIA, { files: [apiLookalike] })), /names dev\/acemagex\/heddle\/apix/);
  const back = ['dev/acemagex/heddle/B.class', classFile('dev/acemagex/heddle/B', { strings: ['dev.acemagex.qualia.api.Anything'] })];
  expectOne(check(HEDDLE, modJar(HEDDLE, { files: [back] })), /names dev\.acemagex\.qualia\.api, another suite mod: the library names none/);
  const future = ['dev/acemagex/qualia/K.class', classFile('dev/acemagex/qualia/K', { strings: ['(Ldev/acemagex/knack/api/Knack;)V'] })];
  expectOne(check(QUALIA, modJar(QUALIA, { files: [future] })), /names dev\/acemagex\/knack\/api/);
  const resource = ['qualia/x.json', Buffer.from('{ "class": "dev.acemagex.stint.Stint" }')];
  expectOne(check(QUALIA, modJar(QUALIA, { files: [resource] })), /qualia\/x\.json: names dev\.acemagex\.stint\.Stint/);
  expectOne(check(HEDDLE, modJar(HEDDLE, { tomlText: toml(HEDDLE, [dep('neoforge'), dep('minecraft'), dep('qualia', 'optional')]) })), /declares a dependency on the suite mod qualia/);
  expectOne(check(QUALIA, modJar(QUALIA, { tomlText: toml(QUALIA, [dep('neoforge'), dep('minecraft'), dep('heddle'), dep('stint')]) })), /declares a dependency on the suite mod stint/);
  expectOne(check(QUALIA, modJar(QUALIA, { tomlText: toml(QUALIA, [dep('neoforge'), dep('minecraft'), dep('heddle'), dep('kubejs')]) })), /requires kubejs, which is not one of its declared dependencies/);
  expectOne(check(QUALIA, modJar(QUALIA, { tomlText: toml(QUALIA, [dep('neoforge'), dep('minecraft'), dep('jei', 'optional')]) })).concat([]).filter((p) => /jei/.test(p)), /names jei \(optional\), which is not in its optional list/);
  assert.match(check(QUALIA, modJar(QUALIA, { tomlText: toml(QUALIA, [dep('neoforge'), dep('minecraft')]) })).join('\n'), /does not require heddle/);
});

test('rule 3: the pack\'s namespace and Faetouched Fixes stay out', () => {
  const ns = ['dev/acemagex/heddle/P.class', classFile('dev/acemagex/heddle/P', { strings: ['FAETOUCHED:thing'] })];
  expectOne(check(HEDDLE, modJar(HEDDLE, { files: [ns] })), /holds the pack's namespace "faetouched:"/);
  expectOne(check(QUALIA, modJar(QUALIA, { files: [['data/q/x.json', Buffer.from('"faetouched_fixes"')]] })), /names Faetouched Fixes/);
  expectOne(check(HEDDLE, modJar(HEDDLE, { files: [['data/faetouched/recipe/x.json', Buffer.from('{}')]] })), /a path in the pack's namespace "faetouched"/);
  // The word alone, as in a manifest key, is not the namespace.
  assert.deepStrictEqual(check(HEDDLE, modJar(HEDDLE, { files: [['notes.txt', Buffer.from('Faetouched is the pack these were first built for')]] })), []);
});

test('rule 4: no client class in common code, no class from an undeclared mod', () => {
  const common = ['dev/acemagex/qualia/S.class', classFile('dev/acemagex/qualia/S', { classes: ['net/minecraft/client/Minecraft'] })];
  expectOne(check(QUALIA, modJar(QUALIA, { files: [common] })), /common code names the client-only class net\/minecraft\/client\/Minecraft/);
  const client = ['dev/acemagex/qualia/client/S.class', classFile('dev/acemagex/qualia/client/S', { classes: ['net/minecraft/client/Minecraft', 'com/mojang/blaze3d/vertex/PoseStack'] })];
  assert.deepStrictEqual(check(QUALIA, modJar(QUALIA, { files: [client] })), []);
  const blaze = ['dev/acemagex/heddle/D.class', classFile('dev/acemagex/heddle/D', { strings: ['(Lcom/mojang/blaze3d/vertex/PoseStack;)V'] })];
  expectOne(check(HEDDLE, modJar(HEDDLE, { files: [blaze] })), /client-only class com\/mojang\/blaze3d\/vertex\/PoseStack/);
  const jei = ['dev/acemagex/qualia/K.class', classFile('dev/acemagex/qualia/K', { classes: ['mezz/jei/api/IModPlugin'] })];
  expectOne(check(QUALIA, modJar(QUALIA, { files: [jei] })), /names mezz\/jei\/api\/IModPlugin, which is not from/);
  const shipped = ['dev/acemagex/qualia/Own.class', classFile('dev/acemagex/qualia/Own', { classes: ['dev/acemagex/qualia/Own$Inner', 'com/google/gson/Gson', 'it/unimi/dsi/fastutil/ints/IntList'] })];
  assert.deepStrictEqual(check(QUALIA, modJar(QUALIA, { files: [shipped] })), []);
});

test('rule 4: LWJGL is open to the classes an entry names, for its calls to the system, and to no other', () => {
  const SNAG = s.SUITE_MODS.find((m) => m.id === 'snag');
  const cls = (name, classes) => [`${name}.class`, classFile(name, { classes })];
  const system = ['org/lwjgl/system/JNI', 'org/lwjgl/system/SharedLibrary'];
  const cycles = cls('dev/acemagex/snag/look/Cycles', system);
  assert.deepStrictEqual(check(SNAG, modJar(SNAG, { files: [cycles] })), []);
  // Another class of the same mod, another part of LWJGL, and another mod: all refused.
  expectOne(check(SNAG, modJar(SNAG, { files: [cycles, cls('dev/acemagex/snag/look/Beat', [system[0]])] })), /look.Beat.class: names org.lwjgl.system.JNI, which is not from/);
  expectOne(check(SNAG, modJar(SNAG, { files: [cls('dev/acemagex/snag/look/Cycles', [...system, 'org/lwjgl/opengl/GL11C'])] })), /names org.lwjgl.opengl.GL11C, which is not from/);
  expectOne(check(QUALIA, modJar(QUALIA, { files: [cls('dev/acemagex/qualia/client/S', [system[0]])] })), /names org.lwjgl.system.JNI, which is not from/);
  // An opening that nothing needs any more is reported.
  expectOne(check(SNAG, modJar(SNAG)), /look.Cycles.class: named under lwjgl in tools.suite.js, and not in the jar/);
  expectOne(check(SNAG, modJar(SNAG, { files: [cls('dev/acemagex/snag/look/Cycles', [])] })), /uses none of it/);
  for (const wrong of [[], true, ['dev/acemagex/snag/'], ['dev/acemagex/qualia/Q'], ['org/lwjgl/system/JNI']]) assert.match(s.tableProblems([{ ...SNAG, lwjgl: wrong }]).join(' '), /snag.* lwjgl/);
  assert.doesNotMatch(s.tableProblems([SNAG]).join(' '), /lwjgl/);
});

test('rule 4: JNA is open to the classes an entry names, and neither way opens the other', () => {
  const WICKET = s.SUITE_MODS.find((m) => m.id === 'wicket');
  const cls = (name, classes) => [`${name}.class`, classFile(name, { classes })];
  const rest = cls('dev/acemagex/wicket/room/Rest', ['com/sun/jna/Function']);
  assert.deepStrictEqual(check(WICKET, modJar(WICKET, { files: [rest] })), []);
  expectOne(check(WICKET, modJar(WICKET, { files: [rest, cls('dev/acemagex/wicket/room/Room', ['com/sun/jna/Pointer'])] })), /room.Room.class: names com.sun.jna.Pointer, which is not from/);
  expectOne(check(WICKET, modJar(WICKET, { files: [cls('dev/acemagex/wicket/room/Rest', ['com/sun/jna/Function', 'org/lwjgl/system/JNI'])] })), /names org.lwjgl.system.JNI, which is not from/);
  expectOne(check(WICKET, modJar(WICKET)), /room.Rest.class: named under jna in tools.suite.js, and not in the jar/);
  assert.match(s.tableProblems([{ ...WICKET, jna: ['com/sun/jna/Function'] }]).join(' '), /wicket.* jna/);
});

test('rule 4: common code names nothing in the mod\'s own client packages, except from its @Mod entry class (B-124)', () => {
  const KNACK = s.SUITE_MODS.find((m) => m.id === 'knack');
  const own = ['dev/acemagex/knack/S.class', classFile('dev/acemagex/knack/S', { classes: ['dev/acemagex/knack/client/KnackClient'] })];
  expectOne(check(KNACK, modJar(KNACK, { files: [own] })), /S\.class: common code names dev\/acemagex\/knack\/client\/KnackClient, in the mod's own client package/);
  const apiClient = ['dev/acemagex/knack/api/D.class', classFile('dev/acemagex/knack/api/D', { strings: ['(Ldev/acemagex/knack/api/client/KnackHudFrame;)V'] })];
  expectOne(check(KNACK, modJar(KNACK, { files: [apiClient] })), /api\/D\.class: common code names dev\/acemagex\/knack\/api\/client\/KnackHudFrame, in the mod's own client package/);
  const entry = ['dev/acemagex/heddle/E.class', classFile('dev/acemagex/heddle/E', { classes: ['dev/acemagex/heddle/client/HeddleClient'], annotations: ['Lnet/neoforged/fml/common/Mod;'] })];
  assert.deepStrictEqual(check(HEDDLE, modJar(HEDDLE, { files: [entry] })), []);
  // the annotation's name as a field's type, a local variable's or a string is not the class carrying @Mod
  const named = ['dev/acemagex/knack/data/L.class', classFile('dev/acemagex/knack/data/L', { classes: ['dev/acemagex/knack/client/KnackClient'], strings: ['Lnet/neoforged/fml/common/Mod;'] })];
  expectOne(check(KNACK, modJar(KNACK, { files: [named] })), /data\/L\.class: common code names dev\/acemagex\/knack\/client\/KnackClient, in the mod's own client package/);
  // another annotation on the class is no exception either
  const other = ['dev/acemagex/knack/O.class', classFile('dev/acemagex/knack/O', { classes: ['dev/acemagex/knack/client/KnackClient'], annotations: ['Lnet/neoforged/fml/common/EventBusSubscriber;'] })];
  expectOne(check(KNACK, modJar(KNACK, { files: [other] })), /O\.class: common code names dev\/acemagex\/knack\/client\/KnackClient/);
  // any own package with a client segment counts
  const nested = ['dev/acemagex/knack/N.class', classFile('dev/acemagex/knack/N', { classes: ['dev/acemagex/knack/hud/client/Bar'] })];
  expectOne(check(KNACK, modJar(KNACK, { files: [nested] })), /N\.class: common code names dev\/acemagex\/knack\/hud\/client\/Bar, in the mod's own client package/);
  const fromClient = ['dev/acemagex/knack/client/C.class', classFile('dev/acemagex/knack/client/C', { classes: ['dev/acemagex/knack/api/client/KnackHudFrame'] })];
  assert.deepStrictEqual(check(KNACK, modJar(KNACK, { files: [fromClient] })), []);
});

test('rule 4: an optional mod is named only from its own compat package, which nothing else names', () => {
  const inCompat = ['dev/acemagex/heddle/compat/kubejs/P.class', classFile('dev/acemagex/heddle/compat/kubejs/P', { classes: ['dev/latvian/mods/kubejs/plugin/KubeJSPlugin', 'dev/latvian/mods/rhino/Context', 'dev/acemagex/heddle/script/ScriptHost'] })];
  assert.deepStrictEqual(check(HEDDLE, modJar(HEDDLE, { files: [inCompat] })), []);
  const outside = ['dev/acemagex/heddle/rule/K.class', classFile('dev/acemagex/heddle/rule/K', { strings: ['(Ldev/latvian/mods/rhino/Context;)V'] })];
  expectOne(check(HEDDLE, modJar(HEDDLE, { files: [outside] })), /rule\/K\.class: names dev\/latvian\/mods\/rhino\/Context from kubejs, an optional mod, outside dev\/acemagex\/heddle\/compat\/kubejs\//);
  const wrongCompat = ['dev/acemagex/heddle/compat/jade/J.class', classFile('dev/acemagex/heddle/compat/jade/J', { classes: ['dev/latvian/mods/kubejs/KubeJS'] })];
  expectOne(check(HEDDLE, modJar(HEDDLE, { files: [wrongCompat] })), /compat\/jade\/J\.class: names dev\/latvian\/mods\/kubejs\/KubeJS from kubejs, an optional mod, outside/);
  // a library that two optional mods bring may be named beside either, and nowhere else
  const TWO = { ...HEDDLE, optional: { photon: ['com/lowdragmc/photon/', 'com/lowdragmc/lowdraglib2/'], mbd2: ['com/lowdragmc/mbd2/', 'com/lowdragmc/lowdraglib2/'] } };
  const shared = (at) => [`dev/acemagex/heddle/${at}.class`, classFile(`dev/acemagex/heddle/${at}`, { classes: ['com/lowdragmc/lowdraglib2/Platform'] })];
  for (const at of ['compat/photon/L', 'compat/mbd2/L']) assert.deepStrictEqual(check(TWO, modJar(TWO, { files: [shared(at)] })), []);
  expectOne(check(TWO, modJar(TWO, { files: [shared('rule/L')] })), /rule\/L\.class: names com\/lowdragmc\/lowdraglib2\/Platform from photon and mbd2, an optional mod, outside/);
  // and its client-only packages from client code alone
  const drawn = (at) => [`dev/acemagex/heddle/${at}.class`, classFile(`dev/acemagex/heddle/${at}`, { classes: ['com/lowdragmc/lowdraglib2/gui/ui/rendering/GUIContext'] })];
  expectOne(check(HEDDLE, modJar(HEDDLE, { files: [drawn('compat/mbd2/L')] })), /compat\/mbd2\/L\.class: common code names com\/lowdragmc\/lowdraglib2\/gui\/ui\/rendering\/GUIContext/);
  assert.deepStrictEqual(check(HEDDLE, modJar(HEDDLE, { files: [drawn('compat/mbd2/client/L')] })), []);
  const into = ['dev/acemagex/heddle/Heddle2.class', classFile('dev/acemagex/heddle/Heddle2', { classes: ['dev/acemagex/heddle/compat/kubejs/HeddleKubePlugin'] })];
  expectOne(check(HEDDLE, modJar(HEDDLE, { files: [into] })), /Heddle2\.class: names dev\/acemagex\/heddle\/compat\/kubejs\/HeddleKubePlugin, inside a compat package, from outside it/);
});

// ---- B-144: mods that require Stint, outside allowances, another mod's api.client, version ranges, table, layout
const GARDEN = { id: 'garden', name: 'Garden', requires: ['heddle', 'stint'], optional: {} };
const CANTRIP = { id: 'cantrip', name: 'Cantrip', requires: ['heddle'], optional: {}, requiresOutside: { ldlib2: { prefixes: ['com/lowdragmc/lowdraglib2/'], clientPrefixes: ['com/lowdragmc/lowdraglib2/gui/'] } } };
const KNACK_MOD = s.SUITE_MODS.find((m) => m.id === 'knack');
const cls = (name, opts) => [`${name}.class`, classFile(name, opts)];

test('rule 2 (B-144): a mod that requires Stint may name its api, and nothing else of Stint\'s', () => {
  const ok = cls('dev/acemagex/garden/G', { classes: ['dev/acemagex/stint/api/StintApi', 'dev/acemagex/heddle/api/HeddleApi'] });
  assert.deepStrictEqual(check(GARDEN, modJar(GARDEN, { files: [ok] })), []);
  expectOne(check(GARDEN, modJar(GARDEN, { files: [cls('dev/acemagex/garden/G', { classes: ['dev/acemagex/stint/Stint'] })] })), /names dev\/acemagex\/stint\/Stint, another suite mod outside heddle's api package and stint's api package/);
  // the control: Knack, which does not require Stint, may not name Stint's api
  expectOne(check(KNACK_MOD, modJar(KNACK_MOD, { files: [cls('dev/acemagex/knack/G', { classes: ['dev/acemagex/stint/api/StintApi'] })] })), /names dev\/acemagex\/stint\/api, another suite mod outside heddle's api package$/);
  // Stint in mods.toml: required by a mod that may require it; refused for one that may not, and as optional
  assert.deepStrictEqual(check(GARDEN, modJar(GARDEN)), []);
  const knackWithStint = toml(KNACK_MOD, ['neoforge', 'minecraft', 'heddle', 'stint'].map((d) => dep(d)));
  expectOne(check(KNACK_MOD, modJar(KNACK_MOD, { tomlText: knackWithStint })), /declares a dependency on the suite mod stint: knack may depend only on heddle, as required/);
  const gardenOptional = toml(GARDEN, [...['neoforge', 'minecraft', 'heddle'].map((d) => dep(d)), dep('stint', 'optional')]);
  const p = check(GARDEN, modJar(GARDEN, { tomlText: gardenOptional }));
  assert.ok(p.some((x) => /declares a dependency on the suite mod stint/.test(x)) && p.some((x) => /does not require stint/.test(x)), p.join('\n'));
});

test('rule 2: an optional suite mod\'s api is named from its own compat package alone, by a mod whose entry lists it', () => {
  const GAS = { id: 'effluvia', name: 'Effluvia', requires: ['heddle'], optional: { qualia: ['dev/acemagex/qualia/api/'] } };
  const api = { classes: ['dev/acemagex/qualia/api/QualiaApi'] };
  const inCompat = cls('dev/acemagex/effluvia/compat/qualia/Grades', api);
  const optional = toml(GAS, [...['neoforge', 'minecraft', 'heddle'].map((d) => dep(d)), dep('qualia', 'optional')]);
  assert.deepStrictEqual(check(GAS, modJar(GAS, { tomlText: optional, files: [inCompat] })), []);
  const only = /another suite mod outside heddle's api package and qualia's from compat\/qualia\/$/;
  const refused = (name, opts) => {
    const p = check(GAS, modJar(GAS, { tomlText: optional, files: [inCompat, cls(name, opts)] }));
    expectOne(p, only);
    assert.ok(p[0].startsWith(`effluvia: ${name}.class: names dev`), p[0]);
  };
  // from anywhere else: by class, by name for reflection, from another mod's compat package, from a lookalike folder
  refused('dev/acemagex/effluvia/engine/Cells', api);
  refused('dev/acemagex/effluvia/engine/Cells', { strings: ['dev.acemagex.qualia.api.QualiaApi'] });
  refused('dev/acemagex/effluvia/compat/jade/Cells', api);
  refused('dev/acemagex/effluvia/compat/qualiax/Cells', api);
  refused('dev/acemagex/effluvia/engine/compat/qualia/Cells', api);
  expectOne(check(GAS, modJar(GAS, { files: [['effluvia/x.json', Buffer.from('{ "class": "dev.acemagex.qualia.api.QualiaApi" }')]] })), only);
  // and even from its compat package nothing of Qualia's but the api
  refused('dev/acemagex/effluvia/compat/qualia/Core', { classes: ['dev/acemagex/qualia/QualiaCore'] });
  refused('dev/acemagex/effluvia/compat/qualia/Core', { classes: ['dev/acemagex/qualia/apix/Y'] });
  // no class outside may name the compat class, and Qualia's client api stays client code
  expectOne(check(GAS, modJar(GAS, { tomlText: optional, files: [inCompat, cls('dev/acemagex/effluvia/engine/Cells', { classes: ['dev/acemagex/effluvia/compat/qualia/Grades'] })] })), /inside a compat package, from outside it/);
  expectOne(check(GAS, modJar(GAS, { tomlText: optional, files: [cls('dev/acemagex/effluvia/compat/qualia/Lines', { classes: ['dev/acemagex/qualia/api/client/Lines'] })] })), /common code names dev\/acemagex\/qualia\/api\/client\/Lines, in qualia's api\.client package/);
  assert.deepStrictEqual(check(GAS, modJar(GAS, { tomlText: optional, files: [cls('dev/acemagex/effluvia/compat/qualia/client/Lines', { classes: ['dev/acemagex/qualia/api/client/Lines'] })] })), []);
  // the control: a mod whose entry does not list it may not, from the same folder either
  expectOne(check(KNACK_MOD, modJar(KNACK_MOD, { files: [cls('dev/acemagex/knack/compat/qualia/Grades', api)] })), /names dev\/acemagex\/qualia\/api, another suite mod outside heddle's api package$/);
  // mods.toml: declared by a mod that names it, optional only, and with a range the workspace's Qualia satisfies
  assert.deepStrictEqual(check(GAS, modJar(GAS)), [], 'listed and not used yet');
  expectOne(check(GAS, modJar(GAS, { files: [inCompat, cls('dev/acemagex/effluvia/compat/qualia/More', api)] })), /^effluvia: compat\/qualia\/ names qualia's api, and mods\.toml does not declare qualia as optional$/);
  const required = toml(GAS, ['neoforge', 'minecraft', 'heddle', 'qualia'].map((d) => dep(d)));
  expectOne(check(GAS, modJar(GAS, { tomlText: required })), /declares a dependency on the suite mod qualia: effluvia may depend only on heddle, as required, and on qualia, as optional/);
  const late = toml(GAS, [...['neoforge', 'minecraft', 'heddle'].map((d) => dep(d)), dep('qualia', 'optional').replace('[0,)', '[0.11,)')]);
  expectOne(check(GAS, modJar(GAS, { tomlText: late })), /requires qualia \[0\.11,\), which the workspace's qualia 0\.9\.0 does not satisfy/);
});

test('rule 2 (B-144): an outside mod is required only where the mod\'s entry allows it, and its classes are allowed there', () => {
  const withLd = toml(CANTRIP, ['neoforge', 'minecraft', 'heddle', 'ldlib2'].map((d) => dep(d)));
  const ui = cls('dev/acemagex/cantrip/client/Ui', { classes: ['com/lowdragmc/lowdraglib2/gui/ui/ModularUI'] });
  assert.deepStrictEqual(check(CANTRIP, modJar(CANTRIP, { tomlText: withLd, files: [ui] })), []);
  // the allowance must be used: the entry's outside mod must be required in mods.toml
  expectOne(check(CANTRIP, modJar(CANTRIP, { files: [ui] })), /mods\.toml does not require ldlib2/);
  // the control: Qualia, without the allowance, may neither require LDLib2 nor name its classes
  const qualiaLd = toml(QUALIA, ['neoforge', 'minecraft', 'heddle', 'ldlib2'].map((d) => dep(d)));
  expectOne(check(QUALIA, modJar(QUALIA, { tomlText: qualiaLd })), /requires ldlib2, which is not one of its declared dependencies/);
  expectOne(check(QUALIA, modJar(QUALIA, { files: [cls('dev/acemagex/qualia/client/Ui', { classes: ['com/lowdragmc/lowdraglib2/gui/ui/ModularUI'] })] })), /names com\/lowdragmc\/lowdraglib2\/gui\/ui\/ModularUI, which is not from the JDK/);
  // the review of 7baf507e: an allowance's client prefixes hold its client classes to client code; the rest of the
  // outside mod is allowed in common code
  expectOne(check(CANTRIP, modJar(CANTRIP, { tomlText: withLd, files: [cls('dev/acemagex/cantrip/Screen', { classes: ['com/lowdragmc/lowdraglib2/gui/ui/ModularUI'] })] })), /common code names com\/lowdragmc\/lowdraglib2\/gui\/ui\/ModularUI, in a package of an outside mod its allowance marks client-only/);
  assert.deepStrictEqual(check(CANTRIP, modJar(CANTRIP, { tomlText: withLd, files: [cls('dev/acemagex/cantrip/Sync', { classes: ['com/lowdragmc/lowdraglib2/syncdata/IManaged'] })] })), []);
});

test('rule 2: an outside mod marked `named: false` is required, and nothing in the jar may name it', () => {
  const SPELLS = { ...CANTRIP, requiresOutside: { ...CANTRIP.requiresOutside, photon: { prefixes: ['com/lowdragmc/photon/'], named: false } } };
  const both = toml(SPELLS, ['neoforge', 'minecraft', 'heddle', 'ldlib2', 'photon'].map((d) => dep(d)));
  const jar = (...files) => check(SPELLS, modJar(SPELLS, { tomlText: both, files }));
  assert.deepStrictEqual(jar(cls('dev/acemagex/cantrip/client/Ui', { classes: ['com/lowdragmc/lowdraglib2/gui/ui/ModularUI'] })), []);
  // required all the same
  expectOne(check(SPELLS, modJar(SPELLS, { tomlText: toml(SPELLS, ['neoforge', 'minecraft', 'heddle', 'ldlib2'].map((d) => dep(d))) })), /mods\.toml does not require photon$/);
  // by class, in a signature, by reflection and in a resource; client code is no exception
  const refused = /names com[./]lowdragmc[./]photon[./] from photon, which cantrip requires and may name nothing of$/;
  expectOne(jar(cls('dev/acemagex/cantrip/client/Fx', { classes: ['com/lowdragmc/photon/client/fx/FX'] })), refused);
  expectOne(jar(cls('dev/acemagex/cantrip/Fx', { strings: ['(Lcom/lowdragmc/photon/client/fx/FX;)V'] })), refused);
  expectOne(jar(cls('dev/acemagex/cantrip/Fx', { strings: ['com.lowdragmc.photon.Photon'] })), refused);
  expectOne(jar(['cantrip/x.json', Buffer.from('{ "class": "com.lowdragmc.photon.Photon" }')]), refused);
  // the name of the mod is no class of it: a check that it is loaded may stand
  assert.deepStrictEqual(jar(cls('dev/acemagex/cantrip/Fx', { strings: ['photon'] })), []);
});

test('Cantrip\'s entry requires LDLib2 and Photon, and no suite mod lists Photon as optional but Heddle', () => {
  const own = s.SUITE_MODS.find((m) => m.id === 'cantrip').requiresOutside;
  assert.deepStrictEqual(Object.keys(own), ['ldlib2', 'photon']);
  assert.strictEqual(own.photon.named, false);
  assert.deepStrictEqual(s.SUITE_MODS.filter((m) => m.optional.photon).map((m) => m.id), ['heddle']);
});

test('rule 4 (B-144): common code never names another mod\'s api.client; client code may', () => {
  expectOne(check(GARDEN, modJar(GARDEN, { files: [cls('dev/acemagex/garden/Hud', { classes: ['dev/acemagex/stint/api/client/ClientRecords'] })] })), /common code names dev\/acemagex\/stint\/api\/client\/ClientRecords, in stint's api\.client package/);
  assert.deepStrictEqual(check(GARDEN, modJar(GARDEN, { files: [cls('dev/acemagex/garden/client/Hud', { classes: ['dev/acemagex/stint/api/client/ClientRecords'] })] })), []);
  // Heddle's api.client from Qualia's common code, the gap of 2026-12-11; the entry class is no exception here
  expectOne(check(QUALIA, modJar(QUALIA, { files: [cls('dev/acemagex/qualia/Q', { classes: ['dev/acemagex/heddle/api/client/BlockCues'], annotations: ['Lnet/neoforged/fml/common/Mod;'] })] })), /common code names dev\/acemagex\/heddle\/api\/client\/BlockCues, in heddle's api\.client package/);
  // its own api.client stays under the older rule (only the entry class may name its own client classes)
  assert.deepStrictEqual(check(QUALIA, modJar(QUALIA, { files: [cls('dev/acemagex/qualia/client/C', { classes: ['dev/acemagex/heddle/api/client/BlockCues'] })] })), []);
});

test('the version-range rule (B-144): ranges read, a lower bound, the workspace version inside', () => {
  assert.deepStrictEqual(s.parseVersion('0.10.0'), [0, 10, 0]);
  assert.strictEqual(s.parseVersion('x'), null);
  assert.ok(s.inRange(s.parseRange('[0.9,)'), [0, 10, 0]), '0.10.0 is after 0.9 (numbers, not text)');
  assert.ok(!s.inRange(s.parseRange('[0.11,)'), [0, 10, 0]));
  assert.ok(!s.inRange(s.parseRange('[0.1,0.10)'), [0, 10, 0]), 'an exclusive upper bound');
  assert.ok(s.inRange(s.parseRange('[0.10.0]'), [0, 10, 0]));
  assert.deepStrictEqual(s.rangeProblems('heddle', '[0.9,)', '0.10.0'), []);
  assert.match(s.rangeProblems('heddle', '[0.11,)', '0.10.0')[0], /the workspace's heddle 0\.10\.0 does not satisfy/);
  assert.match(s.rangeProblems('heddle', '(,1.0)', '0.10.0')[0], /no lower bound/);
  assert.match(s.rangeProblems('heddle', '0.9', '0.10.0')[0], /not a version range this check reads/);
  assert.match(s.rangeProblems('heddle', undefined, '0.10.0')[0], /no versionRange/);
  // the review of 7baf507e: a qualified version comes before the plain one (Maven, FML); an unreadable version fails
  assert.ok(!s.inRange(s.parseRange('[0.11,)'), s.parseVersion('0.11.0-pre')), '0.11.0-pre is before 0.11');
  assert.ok(s.inRange(s.parseRange('[0.11,)'), s.parseVersion('0.11.1-pre')));
  assert.match(s.rangeProblems('heddle', '[0.11,)', '0.11.0-pre')[0], /does not satisfy/);
  assert.match(s.rangeProblems('heddle', '[0.9,)', 'abc')[0], /the workspace's version of heddle \(abc\) can't be read/);
  assert.match(s.rangeProblems('heddle', '[0.9,)', undefined)[0], /the workspace's version of heddle \(none found\) can't be read/);
  // in a jar: the workspace's versions come from checkJars; a satisfied range passes, an unsatisfied one fails
  const ranged = (range) => toml(GARDEN, [...['neoforge', 'minecraft', 'heddle'].map((d) => dep(d)), dep('stint').replace('[0,)', range)]);
  const versions = { heddle: '0.10.0', stint: '0.1.0' };
  assert.deepStrictEqual(s.checkModJar(modJar(GARDEN, { tomlText: ranged('[0.1,)') }), GARDEN, { props, stamp: 'abc', versions }), []);
  expectOne(s.checkModJar(modJar(GARDEN, { tomlText: ranged('[0.2,)') }), GARDEN, { props, stamp: 'abc', versions }), /requires stint \[0\.2,\), which the workspace's stint 0\.1\.0 does not satisfy/);
});

test('the table (B-144): libraries only, Heddle always, none of its own, built in order; and today\'s table passes', () => {
  assert.deepStrictEqual(s.tableProblems(s.SUITE_MODS), []);
  const m = (id, requires, extra = {}) => Object.assign({ id, name: id, requires, optional: {} }, extra);
  const heddle = m('heddle', []);
  const stint = m('stint', ['heddle']);
  const cases = [
    [[heddle, m('qualia', ['heddle']), m('x', ['heddle', 'qualia'])], /requires qualia, which is not one of the suite's libraries/],
    [[heddle, m('x', [])], /does not require heddle/],
    [[heddle, m('knack', ['heddle']), m('x', ['heddle'], { optional: { knack: ['dev/acemagex/knack/api/'] } })], /lists the suite mod knack as optional, which is not one another may \(qualia, instinct\)/],
    [[heddle, m('qualia', ['heddle'], { optional: { qualia: ['dev/acemagex/qualia/api/'] } })], /lists itself as optional/],
    // it goes one way, whichever of the two is asked about
    [[heddle, m('qualia', ['heddle'], { optional: { instinct: ['dev/acemagex/instinct/api/'] } }), m('instinct', ['heddle'], { optional: { qualia: ['dev/acemagex/qualia/api/'] } })], /entry for qualia lists the suite mod instinct as optional, which lists qualia in return: it goes one way/],
    [[heddle, m('qualia', ['heddle'], { optional: { instinct: ['dev/acemagex/instinct/api/'] } }), m('instinct', ['heddle'], { optional: { qualia: ['dev/acemagex/qualia/api/'] } })], /entry for instinct lists the suite mod qualia as optional, which lists instinct in return: it goes one way/],
    [[heddle, m('cantrip', ['heddle'], { optional: { instinct: ['dev/acemagex/instinct/api/'] } }), m('instinct', ['heddle'], { optional: { cantrip: ['dev/acemagex/cantrip/api/'] } })], /entry for cantrip lists the suite mod instinct as optional, which lists cantrip in return: it goes one way/],
    [[m('heddle', [], { optional: { qualia: ['dev/acemagex/qualia/api/'] } }), m('qualia', ['heddle'])], /a library or a standalone mod names no such mod/],
    [[heddle, m('qualia', ['heddle']), m('x', [], { standalone: true, optional: { qualia: ['dev/acemagex/qualia/api/'] } })], /a library or a standalone mod names no such mod/],
    [[heddle, m('x', ['heddle'], { optional: { qualia: ['dev/acemagex/qualia/api/'] } })], /lists qualia as optional, which has no entry/],
    [[heddle, m('qualia', ['heddle']), m('x', ['heddle'], { optional: { qualia: ['dev/acemagex/qualia/'] } })], /gives the optional suite mod qualia other class prefixes than dev\/acemagex\/qualia\/api\//],
    [[heddle, m('x', ['heddle'], { standalone: true })], /is marked standalone and requires heddle/],
    [[heddle, m('x', [], { standalone: 'yes' })], /has standalone set to something other than true/],
    [[m('heddle', [], { standalone: true })], /is marked standalone: the library needs no such mark/],
    [[m('heddle', ['stint']), stint], /the library requires no suite mod/],
    [[heddle, stint, m('qualia', ['heddle', 'stint'])], /requires stint, which qualia may never require/],
    [[heddle, m('x', ['heddle', 'y']), m('y', ['heddle', 'x'])], /requires y, which is not one of the suite's libraries/],
    [[heddle, m('x', ['heddle'], { requiresOutside: { qualia: { prefixes: ['dev/acemagex/qualia/'] } } })], /lists the suite mod qualia as an outside mod/],
    [[heddle, m('x', ['heddle'], { requiresOutside: { ldlib2: { prefixes: [] } } })], /gives the outside mod ldlib2 no class prefixes/],
    [[heddle, m('x', ['heddle'], { requiresOutside: { ldlib2: { prefixes: ['com/'] } } })], /the prefix "com\/": a package path of three segments or more/],
    [[heddle, m('x', ['heddle'], { requiresOutside: { ldlib2: { prefixes: [''] } } })], /the prefix "": a package path/],
    [[heddle, m('x', ['heddle'], { requiresOutside: { ldlib2: { prefixes: ['net/minecraft/client/'] } } })], /overlaps the suite's own or an always-allowed library/],
    [[heddle, m('x', ['heddle'], { requiresOutside: { photon: { prefixes: ['com/lowdragmc/photon/'], named: 'no' } } })], /gives the outside mod photon a "named" other than false/],
    [[heddle, m('x', ['heddle'], { requiresOutside: { photon: { prefixes: ['com/lowdragmc/photon/'], clientPrefixes: ['com/lowdragmc/photon/client/'], named: false } } })], /says that nothing names the outside mod photon, and gives it client prefixes/],
    [[heddle, m('x', ['heddle'], { requiresOutside: { photon: { prefixes: [], named: false } } })], /gives the outside mod photon no class prefixes/],
    [[heddle, m('x', ['heddle'], { requiresOutside: { ldlib2: { prefixes: ['com/lowdragmc/lowdraglib2/'], clientPrefixes: ['com/other/thing/'] } } })], /the client prefix com\/other\/thing\/, outside its prefixes/],
  ];
  // Helve is a library like Stint: a mod may require it, it requires libraries alone, and one that is installed needs it installed
  const helve = m('helve', ['heddle']);
  assert.deepStrictEqual(s.tableProblems([heddle, m('x', ['heddle', 'helve']), helve]), []);
  assert.strictEqual(s.SUITE_LIBRARIES.helve, 'dev/acemagex/helve/api/');
  cases.push([[heddle, m('qualia', ['heddle']), m('helve', ['heddle', 'qualia'])], /helve is a library and requires qualia, which is not one/]);
  cases.push([[heddle, m('x', ['heddle', 'helve']), m('helve', ['heddle'], { notInstalled: 'being built' })], /is not installed, and x \(installed\) requires it/]);
  // the review of 7baf507e: Qualia and Knack may never require Stint, wherever Stint's entry stands in the table
  cases.push([[heddle, stint, m('knack', ['heddle', 'stint'])], /requires stint, which knack may never require/]);
  cases.push([[heddle, m('qualia', ['heddle', 'stint']), stint], /requires stint, which qualia may never require/]);
  // Helve is a library too, so only its own list keeps it out of the four below it
  for (const id of ['qualia', 'knack', 'stint']) cases.push([[heddle, helve, m(id, ['heddle', 'helve'])], new RegExp(`requires helve, which ${id} may never require`)]);
  cases.push([[m('heddle', ['helve']), helve], /requires helve, which heddle may never require/]);
  cases.push([[m('heddle', ['stint']), m('stint', ['heddle'])], /require each other in a loop: heddle -> stint -> heddle/]);
  // the mark that lets a mod patch another names one that it requires
  const create = { create: { prefixes: ['com/simibubi/create/'] } };
  for (const patches of [{ mod: 'other' }, {}, 'create', null]) cases.push([[heddle, m('x', ['heddle'], { requiresOutside: create, patches })], /x patches .*, which its requiresOutside does not name/]);
  cases.push([[heddle, m('x', ['heddle'], { patches: { mod: 'create' } })], /x patches "create", which its requiresOutside does not name/]);
  assert.deepStrictEqual(s.tableProblems([heddle, m('x', ['heddle'], { requiresOutside: create, patches: { mod: 'create' } })]), []);
  for (const [mods, re] of cases) {
    const p = s.tableProblems(mods);
    assert.ok(p.some((x) => re.test(x)), `${re}: ${p.join(' | ')}`);
  }
  // an allowance with good prefixes, the client one inside them, passes
  assert.deepStrictEqual(s.tableProblems([heddle, m('cantrip', ['heddle'], { requiresOutside: { ldlib2: { prefixes: ['com/lowdragmc/lowdraglib2/'], clientPrefixes: ['com/lowdragmc/lowdraglib2/gui/'] } } })]), []);
  assert.deepStrictEqual(s.tableProblems([heddle, m('cantrip', ['heddle'], { requiresOutside: { photon: { prefixes: ['com/lowdragmc/photon/'], named: false } } })]), []);
  assert.deepStrictEqual(s.tableProblems([heddle, stint, m('garden', ['heddle', 'stint'])]), []);
  assert.deepStrictEqual(s.tableProblems([heddle, m('qualia', ['heddle']), m('x', ['heddle'], { optional: { qualia: ['dev/acemagex/qualia/api/'] } })]), []);
  assert.deepStrictEqual(s.tableProblems([heddle, m('instinct', ['heddle']), m('cantrip', ['heddle'], { optional: { instinct: ['dev/acemagex/instinct/api/'] } })]), []);
  // a standalone mod (B-214) requires nothing of the suite's
  assert.deepStrictEqual(s.tableProblems([heddle, m('x', [], { standalone: true })]), []);
});

test('the layout (B-144): folders, settings.gradle and the table agree; withRequirements follows requires', () => {
  const root = tempDir('suite-layout-');
  try {
    const mods = [{ id: 'heddle', requires: [] }, { id: 'stint', requires: ['heddle'] }, { id: 'garden', requires: ['heddle', 'stint'] }];
    for (const id of ['heddle', 'stint', 'garden', 'spike']) {
      fs.mkdirSync(path.join(root, id), { recursive: true });
      fs.writeFileSync(path.join(root, id, 'gradle.properties'), `mod_id=${id}\n`);
    }
    fs.writeFileSync(path.join(root, 'settings.gradle'), "include 'heddle', 'stint',\n        'garden'\n");
    assert.deepStrictEqual(s.layoutProblems(root, mods), [], 'the spike is apart; an include may span lines');
    fs.writeFileSync(path.join(root, 'settings.gradle'), "include 'heddle', 'stint'\n");
    assert.match(s.layoutProblems(root, mods).join('\n'), /suite\/garden holds a gradle\.properties but is not included/);
    assert.match(s.layoutProblems(root, mods).join('\n'), /SUITE_MODS names garden, which suite\/settings\.gradle does not include/);
    fs.writeFileSync(path.join(root, 'settings.gradle'), "include 'heddle', 'stint', 'garden'\n");
    assert.match(s.layoutProblems(root, mods.slice(0, 2)).join('\n'), /suite\/garden is a mod's folder with no entry in SUITE_MODS/);
    assert.match(s.layoutProblems(root, [...mods, { id: 'ghost', requires: ['heddle'] }]).join('\n'), /SUITE_MODS names ghost, which has no folder/);
  } finally {
    fs.rmSync(root, { recursive: true, force: true });
  }
  const mods = [{ id: 'heddle', requires: [] }, { id: 'stint', requires: ['heddle'] }, { id: 'qualia', requires: ['heddle'] }, { id: 'garden', requires: ['heddle', 'stint'] }];
  assert.deepStrictEqual(s.withRequirements(mods[3], mods).map((x) => x.id), ['heddle', 'stint', 'garden']);
  assert.deepStrictEqual(s.withRequirements(mods[2], mods).map((x) => x.id), ['heddle', 'qualia']);
});

test('metadata and stamp', () => {
  const bad = check(HEDDLE, modJar(HEDDLE, { stamp: 'old', tomlText: toml(HEDDLE).replace('version="0.1.0"', 'version="${mod_version}"').replace(/^license=.*$/m, '') }));
  const text = bad.join('\n');
  for (const re of [/does not carry version 0\.1\.0/, /no licence/, /unexpanded/, /source stamp old/]) assert.match(text, re);
});

test('the licence: the suite\'s for every mod but one that names its own, and that one brings the text', () => {
  const OWN = { ...QUALIA, license: 'GPL-3.0-only' };
  const text = (n) => ({ files: [['META-INF/LICENSE', Buffer.alloc(n, 'x')]] });
  assert.deepStrictEqual(check(OWN, modJar(OWN, text(5000))), []);
  expectOne(check(OWN, modJar(OWN)), /no META-INF\/LICENSE with the text of its own licence, GPL-3\.0-only/);
  expectOne(check(OWN, modJar(OWN, text(0))), /no META-INF\/LICENSE/);
  expectOne(check(OWN, modJar(OWN, { ...text(5000), tomlText: toml(QUALIA) })), /carries the licence MIT, and its entry in tools\/suite\.js says GPL-3\.0-only/);
  expectOne(check(QUALIA, modJar(QUALIA, { tomlText: toml(OWN) })), /carries the licence GPL-3\.0-only, and the suite is MIT/);
  // who builds on Photon's classes says so, and no other mod is under another licence than the suite's
  assert.deepStrictEqual(s.SUITE_MODS.filter((m) => m.license).map((m) => [m.id, m.license]), [['gobo', 'GPL-3.0-only']]);
  assert.deepStrictEqual(s.SUITE_MODS.filter((m) => (m.requiresOutside || {}).photon && m.requiresOutside.photon.named !== false).map((m) => m.id), ['gobo']);
  const lib = { id: 'heddle', name: 'Heddle', requires: [], optional: {} };
  for (const license of ['', 'MIT', 3]) assert.match(s.tableProblems([lib, { id: 'x', name: 'X', requires: ['heddle'], optional: {}, license }]).join('\n'), /has license .*: name it only where it is another than MIT/);
  assert.match(s.tableProblems([{ ...lib, license: 'GPL-3.0-only' }]).join('\n'), /is a library under GPL-3\.0-only/);
});

test('every mutant names a mod in the build (or the stand-in) and a pattern, and makes a breach or shares one', () => {
  assert.ok(s.MUTANTS.length >= 8);
  const names = s.MUTANTS.map((m) => m.rule);
  assert.strictEqual(new Set(names).size, names.length, 'mutant names are unique');
  for (const m of s.MUTANTS) {
    assert.ok(s.SUITE_MODS.some((x) => x.id === m.mod) || m.mod === s.FIXTURE_MOD.mod.id, m.rule);
    assert.ok(m.expect instanceof RegExp, m.rule);
    // B-144: a mutant with no breach of its own names the one whose file it reads (Heddle 0.10.0's hooks file, one
    // file for three breaches), and that one writes a resource; the test asked every mutant for a breach of its own
    // and failed on those two from B-141 on, while the mutant run itself passed.
    if (m.shares) {
      const owner = s.MUTANTS.find((x) => x.rule === m.shares);
      // (B-169: or a file of the same mod's folder, as rule 8's mutants share the stand-in's kinds.json)
      // (Cotter: or a class or a change of the same mod: one patch breaks six of the patch rules at once)
      assert.ok(owner && (owner.resource || owner.add || owner.replace || (owner.file && owner.file.every(([rel]) => rel.startsWith(`${m.mod}/`)))) && owner.mod === m.mod, `${m.rule} shares "${m.shares}", which must write a resource, a class, a change or a file of the same mod`);
    } else assert.ok(m.add || m.drop || m.resource || m.toml || m.replace || m.file || m.gradle || m.entry, m.rule);
  }
  for (const rule of ['1', '2', '3', '4', '5', '6', 'layout:', 'shipped:', 'world:']) assert.ok(s.MUTANTS.some((m) => m.rule.startsWith(`${rule} `)), `rule ${rule} has a mutant`);
});

// B-169, the plan session's call: a mod built and checked but not yet cleared for the author's game is left out of
// install (Cantrip 0.1.0 reached the game unrun).
test('notInstalled: install leaves the mod out, the table wants a reason, and a held library holds what needs it', () => {
  // Cantrip's own hold was cleared on 2026-12-14, after its full-pack run: the rule is tested on a copy of the table that holds it again.
  const plan = s.installPlan(s.SUITE_MODS.map((m) => (m.id === 'cantrip' ? { ...m, notInstalled: 'not yet run in the full pack' } : m)));
  assert.ok(plan.held.some((h) => h.id === 'cantrip' && /full pack/.test(h.why)), 'a held mod is listed, with its reason');
  assert.ok(!plan.install.some((m) => m.id === 'cantrip'));
  assert.deepStrictEqual(plan.install.map((m) => m.id).sort(), s.SUITE_MODS.filter((m) => m.id !== 'cantrip' && m.notInstalled === undefined).map((m) => m.id).sort());
  assert.deepStrictEqual(s.installPlan().install.map((m) => m.id).sort(), s.SUITE_MODS.filter((m) => m.notInstalled === undefined).map((m) => m.id).sort());
  assert.deepStrictEqual(s.tableProblems(s.SUITE_MODS), [], 'the real table');
  // a fixture table: a library, a mod requiring it, and one requiring only Heddle
  const heddle = s.SUITE_MODS.find((m) => m.id === 'heddle');
  const stint = s.SUITE_MODS.find((m) => m.id === 'stint');
  const user = { id: 'stintuser', name: 'Stint User', requires: ['heddle', 'stint'], optional: {} };
  const base = [heddle, stint, user];
  assert.deepStrictEqual(s.tableProblems(base), []);
  const held = (m, v) => ({ ...m, notInstalled: v });
  assert.deepStrictEqual(s.tableProblems([heddle, stint, held(user, 'not yet run in the full pack')]), [], 'a held mod with a reason');
  assert.deepStrictEqual(s.installPlan([heddle, stint, held(user, 'why')]).install.map((m) => m.id), ['heddle', 'stint']);
  for (const v of ['', '  ', true, 1]) assert.deepStrictEqual(s.tableProblems([heddle, stint, held(user, v)]), ["suite: tools/suite.js's entry for stintuser has notInstalled without a reason: give the reason as text (install leaves the mod out until the plan session removes it)"], `notInstalled ${JSON.stringify(v)}`);
  // a held library while an installed mod requires it; control: hold the mod too
  assert.deepStrictEqual(s.tableProblems([heddle, held(stint, 'not yet run'), user]), ["suite: tools/suite.js's entry for stint is not installed, and stintuser (installed) requires it: hold that too, or install it"]);
  const second = { ...user, id: 'garden' };
  assert.deepStrictEqual(s.tableProblems([heddle, held(stint, 'not yet run'), user, second]), ["suite: tools/suite.js's entry for stint is not installed, and stintuser, garden (installed) require it: hold those too, or install it"]);
  assert.deepStrictEqual(s.tableProblems([heddle, held(stint, 'not yet run'), held(user, 'with it')]), []);
});

// B-169, rule 8: behaviours acted on in the world are marked, watched and broken. The fixture is shaped like the
// garden's agreed marks (pattern=swarm, pattern=flee, movement=burrowing, movement=flying, and speed as a bare field).
const w = require('./suite-world.js');
function worldFixture() {
  const root = tempDir('suite-world-test-');
  const suite = path.join(root, 'suite');
  const tests = path.join(root, 'tests');
  const put = (rel, text) => {
    fs.mkdirSync(path.dirname(path.join(root, rel)), { recursive: true });
    fs.writeFileSync(path.join(root, rel), typeof text === 'string' ? text : `${JSON.stringify(text, null, 2)}\n`);
  };
  const marks = ['pattern=swarm', 'pattern=flee', 'movement=burrowing', 'movement=flying', 'speed'];
  put('suite/garden/schemas/kinds.json', { kinds: { garden_pest: { schema: 'pest.schema.json', world: marks }, garden_tier: { schema: 'tier.schema.json' } } });
  put('suite/garden/schemas/pest.schema.json', { type: 'object', properties: { movement: { enum: ['walking', 'flying', 'burrowing'] }, pattern: { enum: ['plain', 'flee', 'swarm'] }, speed: { type: 'number' }, kind: { const: 'pest' } } });
  put('suite/garden/schemas/tier.schema.json', { type: 'object', properties: {} });
  const rowIds = ['swarm-together', 'flee-player', 'burrow-under', 'fly-over', 'speed-band'];
  put('suite/garden/testing/host-commands.json', [
    { cmd: 'fill 0 0 0 1 1 1 air', waitFor: 'filled' },
    ...rowIds.map((id, i) => ({ id, watches: [`garden_pest.${marks[i]}`], cmd: `garden test ${id}`, waitFor: `${id} ok` })),
  ]);
  put('suite/garden/src/main/java/Pest.java', 'class Pest {\n  boolean together() { return dist < 2; }\n  boolean flees() { return near < 3; }\n  int depth() { return 1; }\n  int height() { return 4; }\n  double speed() { return base; }\n}\n');
  const froms = ['return dist < 2;', 'return near < 3;', 'return 1;', 'return 4;', 'return base;'];
  put('suite/garden/testing/world-faults.json', { commands: 'host-commands.json', jvmProps: ['garden.test=true'], faults: marks.map((m, i) => ({ name: `fault ${i}`, key: `garden_pest.${m}`, row: rowIds[i], file: 'garden/src/main/java/Pest.java', from: froms[i], to: 'return 0;' })) });
  // a mod with nothing marked: no testing folder, a kinds.json with no world list
  put('suite/plain/schemas/kinds.json', { kinds: { plain_thing: { schema: 'thing.schema.json' } } });
  fs.mkdirSync(tests, { recursive: true });
  return { root, suite, tests, put, read: (rel) => JSON.parse(fs.readFileSync(path.join(root, rel), 'utf8')) };
}
const worldOf = (f) => w.worldProblems(f.suite, ['garden', 'plain'], f.tests);

test('rule 8: a commands file may name the suite mods that join its rounds', () => {
  const f = worldFixture();
  try {
    const set = f.read('suite/garden/testing/world-faults.json');
    const said = (beside) => {
      f.put('suite/garden/testing/world-faults.json', { ...set, with: beside });
      return worldOf(f);
    };
    assert.deepStrictEqual(said({ 'host-commands.json': ['plain'] }), []);
    assert.deepStrictEqual(said({ 'none.json': ['plain'] }), ['garden: world: "with" names testing/none.json, which is missing']);
    assert.deepStrictEqual(said({ 'host-commands.json': ['absent', 'garden'] }), ['absent', 'garden'].map((x) => `garden: world: "with" names ${x} for testing/host-commands.json, which is not another suite mod`));
    for (const bad of [null, ['plain'], { 'host-commands.json': 'plain' }, { 'host-commands.json': [] }, { 'host-commands.json': [1] }]) {
      const p = said(bad);
      assert.strictEqual(p.length, 1, p.join(' | '));
      assert.match(p[0], /"with" must be \{ "<commands file>": \["<suite mod>", \.\.\.\] \}$/);
    }
  } finally {
    fs.rmSync(f.root, { recursive: true, force: true });
  }
});

test('rule 8: a clean mod passes, a mod with nothing marked pays nothing, and each mark is checked against its schema', () => {
  const f = worldFixture();
  try {
    assert.deepStrictEqual(worldOf(f), [], 'the five marks, each watched and broken');
    assert.deepStrictEqual(w.worldProblems(f.suite, ['plain'], f.tests), [], 'a mod with no world list');
    assert.deepStrictEqual(w.worldProblems(f.suite, ['plain', 'absent'], path.join(f.root, 'none')), [], 'no kinds.json, no tests folder');
    assert.deepStrictEqual(w.modMarks(f.suite, 'garden', []).map((m) => m.key), ['garden_pest.pattern=swarm', 'garden_pest.pattern=flee', 'garden_pest.movement=burrowing', 'garden_pest.movement=flying', 'garden_pest.speed']);
    // a mark naming no property, no value, a value of a field with no enum, and a const value; each reported once
    const kinds = f.read('suite/garden/schemas/kinds.json');
    kinds.kinds.garden_pest.world = ['pattern=swarm', 'pattern=flee', 'movement=burrowing', 'movement=flying', 'speed', 'colour', 'pattern=hop', 'speed=3', 'kind=pest', 'pattern=swarm', 'not a mark'];
    f.put('suite/garden/schemas/kinds.json', kinds);
    const p = worldOf(f);
    assert.deepStrictEqual(p.filter((x) => !/kind=pest/.test(x)), [
      'garden: world: garden_pest.colour: pest.schema.json has no property "colour"',
      'garden: world: garden_pest.pattern=hop: "hop" is not one of pest.schema.json\'s values for "pattern" (plain, flee, swarm)',
      'garden: world: garden_pest.speed=3: "speed" in pest.schema.json has no enum or const, so a value can\'t be marked (mark the field alone)',
      'garden: world: garden_pest.pattern=swarm: marked twice',
      'garden: world: garden_pest.not a mark: not a field or field=value (or a path of fields, a.b.c or $defs.<name>.<field>, with or without =value)',
    ]);
    // a const value is a valid mark (then reported only as unwatched)
    assert.deepStrictEqual(p.filter((x) => /kind=pest/.test(x)), [
      'garden: world: garden_pest.kind=pest is marked, and no server row watches it (a "watches" entry in suite/garden/testing/*.json, or a test-world test)',
    ]);
  } finally {
    fs.rmSync(f.root, { recursive: true, force: true });
  }
});

test('rule 8: a rows run starts with the mod\'s own rows file, faults or none; a fault run with those its faults use', () => {
  const fault = [{ commands: 'live.json' }, { commands: 'world.json' }, { commands: 'live.json' }];
  assert.deepStrictEqual(w.rowFiles({ commands: 'world.json' }, [], true), ['world.json']);
  assert.deepStrictEqual(w.rowFiles({ commands: 'world.json' }, fault, true), ['world.json', 'live.json']);
  assert.deepStrictEqual(w.rowFiles({ commands: 'world.json' }, fault.slice(0, 1), false), ['live.json']);
  assert.deepStrictEqual(w.rowFiles({}, fault.slice(0, 1), true), ['live.json']);
});

test('rule 8: a mark with no row, and rows or faults naming what is not marked fail; a mark with no fault passes (with controls)', () => {
  const f = worldFixture();
  try {
    const rows = f.read('suite/garden/testing/host-commands.json');
    // no row watches flee
    const noRow = rows.map((r) => (r.id === 'flee-player' ? { ...r, watches: ['garden_pest.pattern=swarm'] } : r));
    f.put('suite/garden/testing/host-commands.json', noRow);
    assert.deepStrictEqual(worldOf(f), [
      'garden: world: garden_pest.pattern=flee is marked, and no server row watches it (a "watches" entry in suite/garden/testing/*.json, or a test-world test)',
      'garden: world: fault "fault 1": row "flee-player" does not watch garden_pest.pattern=flee',
    ]);
    // control: a test-world test that names the key counts as its row (the fault's row is still a command row)
    f.put('tests/t9_flee.js', "TEST_WORLD_TESTS['T9'] = {\n  id: 'T9',\n  watches: ['garden_pest.pattern=flee'],\n  run: function (t) {}\n}\n");
    assert.deepStrictEqual(worldOf(f), ['garden: world: fault "fault 1": row "flee-player" does not watch garden_pest.pattern=flee']);
    f.put('suite/garden/testing/host-commands.json', rows);
    assert.deepStrictEqual(worldOf(f), []);
    // a test-world test naming an unmarked key
    f.put('tests/t9_flee.js', "TEST_WORLD_TESTS['T9'] = {\n  id: 'T9',\n  watches: ['garden_pest.pattern=hop'],\n  run: function (t) {}\n}\n");
    assert.deepStrictEqual(worldOf(f), ['suite: world: test world t9_flee.js: row T9 watches garden_pest.pattern=hop, which nothing marks (a schemas/kinds.json "world" list or a testing/behaviours.json)']);
    fs.rmSync(path.join(f.tests, 't9_flee.js'));
    // no fault breaks speed: asked for no longer (the author, 2026-12-25)
    const set = f.read('suite/garden/testing/world-faults.json');
    f.put('suite/garden/testing/world-faults.json', { ...set, faults: set.faults.filter((x) => x.key !== 'garden_pest.speed') });
    assert.deepStrictEqual(worldOf(f), []);
    // a fault on a key not marked; a row watching a key not marked
    f.put('suite/garden/testing/world-faults.json', { ...set, faults: [...set.faults, { ...set.faults[0], name: 'extra', key: 'garden_pest.pattern=plain' }] });
    assert.deepStrictEqual(worldOf(f), ['garden: world: fault "extra": garden_pest.pattern=plain is not a key garden marks']);
    f.put('suite/garden/testing/world-faults.json', set);
    f.put('suite/garden/testing/host-commands.json', rows.map((r) => (r.id === 'speed-band' ? { ...r, watches: ['garden_pest.speed', 'garden_tier.size'] } : r)));
    assert.deepStrictEqual(worldOf(f), ['garden: world: suite/garden/testing/host-commands.json command 6: row speed-band watches garden_tier.size, which nothing marks (a schemas/kinds.json "world" list or a testing/behaviours.json)']);
  } finally {
    fs.rmSync(f.root, { recursive: true, force: true });
  }
});

test('rule 8: a fault whose row is missing or elsewhere, or whose "from" is stale, fails; rows need ids (with controls)', () => {
  const f = worldFixture();
  try {
    const set = f.read('suite/garden/testing/world-faults.json');
    const withFault = (g) => f.put('suite/garden/testing/world-faults.json', { ...set, faults: set.faults.map((x, i) => (i === 0 ? { ...x, ...g } : x)) });
    withFault({ row: 'no-such-row' });
    assert.deepStrictEqual(worldOf(f), ['garden: world: fault "fault 0": no command row of garden has the id "no-such-row"']);
    // the row is in another commands file than the one the fault runs
    f.put('suite/garden/testing/other.json', [{ id: 'elsewhere', watches: ['garden_pest.pattern=swarm'], cmd: 'x', waitFor: 'x' }]);
    withFault({ row: 'elsewhere' });
    assert.deepStrictEqual(worldOf(f), ['garden: world: fault "fault 0": row "elsewhere" is in testing/other.json, not in the file it runs (testing/host-commands.json)']);
    withFault({ row: 'elsewhere', commands: 'other.json' });
    assert.deepStrictEqual(worldOf(f), [], 'control: the fault names that file');
    fs.rmSync(path.join(f.suite, 'garden', 'testing', 'other.json'));
    // stale "from": gone after an edit, or there twice
    withFault({ from: 'return dist <= 2;' });
    assert.deepStrictEqual(worldOf(f), ['garden: world: fault "fault 0": its "from" text is in suite/garden/src/main/java/Pest.java 0 times, not once (stale after an edit?)']);
    withFault({ from: 'return' });
    assert.deepStrictEqual(worldOf(f), ['garden: world: fault "fault 0": its "from" text is in suite/garden/src/main/java/Pest.java 5 times, not once (stale after an edit?)']);
    withFault({ file: 'garden/src/main/java/Gone.java' });
    assert.deepStrictEqual(worldOf(f), ['garden: world: fault "fault 0": its file suite/garden/src/main/java/Gone.java is missing']);
    // A fault changes the mod's own code only (a review of 1595716e): never its own row's file, its schema, another
    // mod or anything outside suite/, each of which EXISTS and holds the "from" text once, so only the place refuses it.
    const outside = (file) => `garden: world: fault "fault 0": its file suite/${file} is outside suite/garden/src/main/ (a fault changes the mod's own code, never its rows, schemas or another mod)`;
    f.put('suite/garden/testing/host-commands.json', `${JSON.stringify(f.read('suite/garden/testing/host-commands.json'), null, 2)}\n`);
    withFault({ file: 'garden/testing/host-commands.json', from: '"swarm-together ok"' });
    assert.deepStrictEqual(worldOf(f), [outside('garden/testing/host-commands.json')]);
    withFault({ file: 'garden/schemas/pest.schema.json', from: '"swarm"' });
    assert.deepStrictEqual(worldOf(f), [outside('garden/schemas/pest.schema.json')]);
    f.put('suite/other/src/main/java/Other.java', 'class Other { int x() { return dist < 2; } }\n');
    withFault({ file: 'other/src/main/java/Other.java' });
    assert.deepStrictEqual(worldOf(f), [outside('other/src/main/java/Other.java')]);
    f.put('outside.txt', 'return dist < 2;\n');
    withFault({ file: '../outside.txt' });
    assert.deepStrictEqual(worldOf(f), [outside('../outside.txt')]);
    f.put('suite/garden/src/Pest.java', fs.readFileSync(path.join(f.suite, 'garden', 'src', 'main', 'java', 'Pest.java'), 'utf8'));
    withFault({ file: 'garden/src/Pest.java' });
    assert.deepStrictEqual(worldOf(f), [outside('garden/src/Pest.java')], 'src/ but not src/main/');
    withFault({ to: 'return dist < 2;' });
    assert.deepStrictEqual(worldOf(f), ['garden: world: suite/garden/testing/world-faults.json: fault "fault 0": "to" is the same as "from"']);
    f.put('suite/garden/testing/world-faults.json', set);
    assert.deepStrictEqual(worldOf(f), []);
    // a watching row with no id, and two rows with one id
    const rows = f.read('suite/garden/testing/host-commands.json');
    // (an id alone, on a row that watches nothing, is the mod's own business: only the second speed-band, which watches,
    // clashes; the plain "solo" row is not looked at, so a mod with nothing marked pays nothing)
    f.put('suite/garden/testing/host-commands.json', [...rows, { watches: ['garden_pest.speed'], cmd: 'y', waitFor: 'y' }, { id: 'speed-band', watches: ['garden_pest.speed'], cmd: 'z', waitFor: 'z' }, { id: 'Not An Id', cmd: 'solo', waitFor: 'solo' }]);
    assert.deepStrictEqual(worldOf(f), [
      'garden: world: suite/garden/testing/host-commands.json command 7: a watching row needs an "id" of lower-case letters, digits and hyphens',
      'garden: world: suite/garden/testing/host-commands.json command 8: the id "speed-band" is also suite/garden/testing/host-commands.json command 6',
    ]);
  } finally {
    fs.rmSync(f.root, { recursive: true, force: true });
  }
});

test('rule 8: the run\'s verdict reads where the commands stopped against the fault\'s row', () => {
  assert.deepStrictEqual(w.faultVerdict('console commands: stopped at command 4 of 9', 4), { bites: true, verdict: 'bites at its row (command 4)' });
  assert.match(w.faultVerdict('console commands: stopped at command 2 of 9', 4).verdict, /^stopped EARLIER, at command 2, before its row/);
  assert.match(w.faultVerdict('console commands: stopped at command 7 of 9', 4).verdict, /^MISSED: its row \(command 4\) passed; the run stopped later/);
  assert.match(w.faultVerdict('console commands: all 9 finished', 4).verdict, /^MISSED: every row passed/);
  assert.match(w.faultVerdict('console commands: never started', 1).verdict, /stopped before the commands started/);
  assert.strictEqual(w.faultVerdict('console commands: never started', 1).bites, false, 'a run that never reached its commands does not bite on row 1');
  assert.match(w.faultVerdict(null, 1).verdict, /no "console commands:" line/);
  // a crash or the time limit during the row is no catch (a review of 1595716e), on row 1 as on any
  for (const row of [1, 4]) {
    const v = w.faultVerdict(`console commands: aborted at command ${row} of 9: the server exited before the commands finished`, row);
    assert.strictEqual(v.bites, false);
    assert.match(v.verdict, new RegExp(`^ABORTED during command ${row} \\(the server exited`));
  }
  for (const line of ['console commands: stopped at command 2 of 9', 'console commands: all 9 finished', 'console commands: never started', null]) assert.strictEqual(w.faultVerdict(line, 4).bites, false);
});

// The runner itself, with a stand-in build and server (no Gradle, no server; a review of e10c5e9f): every run is from a
// copy, the real suite/ gets no build output, each verdict is reached for its own reason, and the run goes on past a
// fault the build catches. The stand-in server reads the copy's Pest.java and answers as the fault in it would.
test('rule 8: world-faults runs every build in a copy and gives each fault its own verdict (stand-in build and server)', () => {
  const f = worldFixture();
  try {
    const froms = ['return dist < 2;', 'return near < 3;', 'return 1;', 'return 4;', 'return base;'];
    // rows: command 1 lays the ground, then the five watching rows are commands 2 to 6 in mark order
    const server = path.join(f.root, 'fake-server.js');
    fs.writeFileSync(server, [
      "'use strict';",
      "const fs = require('fs');",
      "const path = require('path');",
      // the rows come from the copy being run, with the mod's JVM properties (a review of 86f56547): else a refusal
      "const copy = path.resolve(process.argv[2], '..', '..', '..', '..', '..');",
      "const a = process.argv.slice(3);",
      "const commands = a[a.indexOf('--commands') + 1] || '';",
      "if (!path.resolve(commands).startsWith(copy + path.sep) || !a.includes('--jvm-prop') || a[a.indexOf('--jvm-prop') + 1] !== 'garden.test=true') { console.log('console commands: never started'); process.exit(3); }",
      'const text = fs.readFileSync(process.argv[2], \'utf8\');',
      `const froms = ${JSON.stringify(froms)};`,
      'const gone = froms.findIndex((s) => !text.includes(s));',
      "const line = gone === -1 ? 'console commands: all 6 finished'",
      "  : gone === 0 ? 'console commands: stopped at command 2 of 6'", // its own row: bites
      "  : gone === 1 ? 'console commands: stopped at command 1 of 6'", // earlier than its row (3)
      "  : gone === 2 ? 'console commands: stopped at command 4 of 6'", // its own row, built without the plain tests
      "  : gone === 3 ? 'console commands: aborted at command 5 of 6: the server exited before the commands finished'", // a crash at its row
      "  : 'console commands: all 6 finished';", // 4: missed
      "console.log(line);",
      "console.log('console output: ' + process.argv[2] + '.log');",
      'process.exit(gone === -1 ? 0 : 1);',
    ].join('\n'));
    const copies = [];
    // The stand-in build's own complaints are collected and asserted after the run (a review of 86f56547): thrown
    // inside the runner's build they would read as "caught by the build" and hide the cause.
    const wrong = [];
    const builds = [];
    const deps = {
      ROOT: f.root,
      SUITE_MODS: [{ id: 'garden', requires: [] }, { id: 'plain', requires: [] }],
      copySuite: (src, dst) => {
        if (path.resolve(dst, '..') === path.resolve(tempRoot())) wrong.push('a copy straight in the temp folder');
        copies.push(dst);
        fs.cpSync(src, dst, { recursive: true });
      },
      // fault 2 is one the plain tests catch (B-179): the build with them fails, the build without them passes
      build: (opts, dir, stamp, mods, how) => {
        if (path.resolve(dir) === path.resolve(f.suite)) wrong.push('a build in suite/ itself');
        if (stamp !== null) wrong.push(`a stamp: ${stamp}`);
        const pest = path.join(dir, 'garden', 'src', 'main', 'java', 'Pest.java');
        const fault2 = !fs.readFileSync(pest, 'utf8').includes(froms[2]);
        builds.push({ fault2, tests: how && how.tests, changed: froms.filter((s) => !fs.readFileSync(pest, 'utf8').includes(s)).length });
        if (fault2 && how.tests !== false) throw new Error('gradle build failed (exit 1): a unit test caught it');
        return { jars: [{ mod: { id: 'garden' }, file: pest }] };
      },
      serverArgs: (opts, main, jars) => {
        if (!opts.bare) wrong.push('not a bare server');
        return [server, jars[0].file];
      },
      mainFolder: () => f.root,
      withRequirements: (mod) => [mod],
    };
    let err = null;
    const quiet = console.log;
    console.log = () => {};
    try {
      w.worldFaults({}, deps);
    } catch (e) {
      err = e;
    } finally {
      console.log = quiet;
    }
    assert.deepStrictEqual(wrong, [], 'every build in a copy, unstamped; every server bare');
    assert.ok(err && err.results, `the run fails, with its results (${err && err.message})`);
    assert.match(err.message, /^3 of 5 world fault\(s\) did not bite at their row$/);
    const v = Object.fromEntries(err.results.map((r) => [r.name, r]));
    assert.strictEqual(v['fault 0'].bites, true);
    assert.match(v['fault 0'].verdict, /^bites at its row \(command 2\)/);
    assert.match(v['fault 1'].verdict, /^stopped EARLIER, at command 1, before its row \(command 3\)/);
    // B-179: the fault the plain tests catch is built again without them and still run against its row, which bites
    assert.strictEqual(v['fault 2'].bites, true);
    assert.strictEqual(v['fault 2'].plainTests, true);
    assert.match(v['fault 2'].verdict, /^bites at its row \(command 4\); the plain tests catch it too \(gradle build failed \(exit 1\): a unit test caught it\), so it was built again without them$/);
    assert.deepStrictEqual(builds.filter((b) => b.fault2).map((b) => b.tests), [true, false], 'with the plain tests, then without');
    assert.ok(builds.filter((b) => !b.fault2).every((b) => b.tests === true), 'every other build runs the plain tests');
    assert.strictEqual(v['fault 0'].plainTests, undefined, 'a fault the plain tests miss is not said to be caught by them');
    assert.match(v['fault 3'].verdict, /^ABORTED during command 5 \(the server exited/);
    assert.match(v['fault 4'].verdict, /^MISSED: every row passed/);
    assert.strictEqual(err.results.length, 5, 'the run went on past every fault');
    // every build was in the one copy, removed at the end (suite/ itself: "wrong" above), and each fault was taken out
    // again before the next went in: the clean build has none, every other build exactly its own
    assert.strictEqual(copies.length, 1);
    assert.deepStrictEqual(builds.map((b) => b.changed), [0, 1, 1, 1, 1, 1, 1]);
    assert.ok(copies.every((c) => !fs.existsSync(c)), 'each copy removed');
    // control: with every fault's verdict a bite, the run passes and returns them
    const biting = { ...deps, serverArgs: (opts, main, jars) => [server, jars[0].file] };
    fs.writeFileSync(server, fs.readFileSync(server, 'utf8').replace(/const line = [\s\S]*?;\nconsole/, "const line = gone === -1 ? 'console commands: all 6 finished' : 'console commands: stopped at command ' + (gone + 2) + ' of 6';\nconsole"));
    const ok = { ...biting, build: (opts, dir) => ({ jars: [{ mod: { id: 'garden' }, file: path.join(dir, 'garden', 'src', 'main', 'java', 'Pest.java') }] }) };
    console.log = () => {};
    let results;
    try {
      results = w.worldFaults({}, ok);
    } finally {
      console.log = quiet;
    }
    assert.deepStrictEqual(results.map((r) => r.bites), [true, true, true, true, true]);
    // "with": the jars of the suite mods a commands file names join its rounds, the clean one and the fault's; no other's do
    const set = f.read('suite/garden/testing/world-faults.json');
    const rounds = [];
    const three = { ...ok, build: (...a) => ({ jars: [...ok.build(...a).jars, { mod: { id: 'plain' }, file: 'plain' }, { mod: { id: 'other' }, file: 'other' }] }),
      SUITE_MODS: [{ id: 'garden' }, { id: 'plain' }, { id: 'other' }],
      serverArgs: (opts, main, jars) => { rounds.push(jars.map((j) => j.mod.id).join(' ')); return [server, jars[0].file]; } };
    console.log = () => {};
    try {
      w.worldFaults({ only: 'fault 3' }, three);
      f.put('suite/garden/testing/world-faults.json', { ...set, with: { 'host-commands.json': ['plain'] } });
      w.worldFaults({ only: 'fault 3' }, three);
    } finally {
      console.log = quiet;
      f.put('suite/garden/testing/world-faults.json', set);
    }
    assert.deepStrictEqual(rounds, ['garden', 'garden', 'garden plain', 'garden plain']);
    // --only and --mod narrow the run
    console.log = () => {};
    try {
      assert.strictEqual(w.worldFaults({ only: 'fault 3' }, ok).length, 1);
      // the parts of a split run hold every fault once
      assert.deepStrictEqual(['1/2', '2/2'].map((part) => w.worldFaults({ part }, ok).map((r) => r.name)), [['fault 0', 'fault 2', 'fault 4'], ['fault 1', 'fault 3']]);
      assert.throws(() => w.worldFaults({ part: '6/6' }, ok), /part 6\/6 of 5 is empty/);
      assert.throws(() => w.worldFaults({ mod: 'plain' }, ok), /plain has no suite\/plain\/testing\/world-faults\.json/);
      // a fault that does not build even without the plain tests (the compiler) is the build's catch, never its row's
      const compiler = { ...ok, build: (opts, dir) => {
        const pest = path.join(dir, 'garden', 'src', 'main', 'java', 'Pest.java');
        if (!fs.readFileSync(pest, 'utf8').includes(froms[2])) throw new Error('gradle assemble failed (exit 1): a compile error');
        return { jars: [{ mod: { id: 'garden' }, file: pest }] };
      } };
      let thrown = null;
      try {
        w.worldFaults({ only: 'fault 2' }, compiler);
      } catch (e) {
        thrown = e;
      }
      assert.ok(thrown && thrown.results && thrown.results.length === 1, 'the one fault failed');
      // no build slot in time (INF-4) stops the run: it is neither the tests' catch nor the compiler's
      for (const late of [true, false]) {
        const busy = { ...ok, build: (opts, dir, stamp, mods, how) => {
          const pest = path.join(dir, 'garden', 'src', 'main', 'java', 'Pest.java');
          if (!fs.readFileSync(pest, 'utf8').includes(froms[2])) throw how.tests === late ? Object.assign(new Error('gave up waiting for a build slot'), { slotBusy: true }) : new Error('a unit test caught it');
          return { jars: [{ mod: { id: 'garden' }, file: pest }] };
        } };
        assert.throws(() => w.worldFaults({ only: 'fault 2' }, busy), (e) => e.slotBusy === true, `the build with tests: ${late}`);
      }
      assert.match(thrown.results[0].verdict, /^CAUGHT BY THE BUILD even without the plain tests \(gradle assemble failed \(exit 1\): a compile error\): the compiler or another build step, never its row$/);
    } finally {
      console.log = quiet;
    }
    // A row that fails on the clean tree stops the run before any fault (a review of 86f56547): else that row's
    // failure would read as every fault's bite.
    const cleanFails = fs.readFileSync(server, 'utf8').replace("gone === -1 ? 'console commands: all 6 finished'", "gone === -1 ? 'console commands: stopped at command 2 of 6'");
    assert.notStrictEqual(cleanFails, fs.readFileSync(server, 'utf8'), 'the stand-in server was changed');
    const passing = fs.readFileSync(server, 'utf8');
    fs.writeFileSync(server, cleanFails);
    // the clean run's line passes but its exit does not (another check of the run failed, as headless-test.js's mod
    // list can while every command finished): the gate holds that too (a review of d573c483)
    const exitOnly = passing.replace('process.exit(gone === -1 ? 0 : 1);', 'process.exit(1);');
    assert.notStrictEqual(exitOnly, passing, 'the stand-in server was changed');
    console.log = () => {};
    const quietWrite = process.stdout.write;
    process.stdout.write = () => true;
    try {
      // the gate stops the run before any fault: one copy (the clean run's), no fault built or run
      let made = copies.length;
      assert.throws(() => w.worldFaults({}, ok), /garden: the clean tree's rows in testing\/host-commands\.json do not all pass \(console commands: stopped at command 2 of 6, exit/);
      assert.strictEqual(copies.length - made, 1, 'only the clean run, before any fault');
      fs.writeFileSync(server, exitOnly);
      made = copies.length;
      assert.throws(() => w.worldFaults({}, ok), /do not all pass \(console commands: all 6 finished, exit 1\)/);
      assert.strictEqual(copies.length - made, 1, 'only the clean run, before any fault');
    } finally {
      console.log = quiet;
      process.stdout.write = quietWrite;
    }
  } finally {
    fs.rmSync(f.root, { recursive: true, force: true });
  }
});

// B-179: what no top-level key marks. A setting nested in a step (Stint's layout and wrap, B-172) is marked by a path
// through the schema; behaviour with no data key (Heddle's chips replayed and carved collision, B-178; its plane,
// B-183) by a behaviour mark; and a fault may name a test-world test's row, run on the pack's server.
function stepsFixture() {
  const f = worldFixture();
  // a sequence-like kind: steps whose settings each step type defines (picked by an if on "type", as in Stint), a
  // field narrowed in one type's branch, and a shared definition in another file
  f.put('suite/garden/schemas/common.schema.json', { $defs: { colour: { enum: ['red', 'blue'] } } });
  f.put('suite/garden/schemas/bed.schema.json', {
    type: 'object',
    properties: { steps: { type: 'array', items: { $ref: '#/$defs/step' } }, tint: { $ref: 'common.schema.json#/$defs/colour' } },
    $defs: {
      step: { type: 'object', properties: { type: { enum: ['sow', 'water'] }, optional: { type: 'boolean' }, settings: { type: 'object' } },
        allOf: [
          { if: { properties: { type: { const: 'sow' } } }, then: { properties: { settings: { $ref: '#/$defs/sow' }, optional: { const: false } } } },
          { if: { properties: { type: { const: 'water' } } }, then: { properties: { settings: { $ref: '#/$defs/water' } } } },
        ] },
      sow: { type: 'object', properties: { layout: { enum: ['rows', 'grid', 'scatter'] }, wrap: { type: 'boolean' }, sound: { type: 'string' } } },
      water: { type: 'object', properties: { sound: { type: 'string' }, flow: { type: 'number' } } },
    },
  });
  const kinds = f.read('suite/garden/schemas/kinds.json');
  kinds.kinds.garden_bed = { schema: 'bed.schema.json', world: [] };
  f.put('suite/garden/schemas/kinds.json', kinds);
  const setMarks = (list) => {
    const k = f.read('suite/garden/schemas/kinds.json');
    k.kinds.garden_bed.world = list;
    f.put('suite/garden/schemas/kinds.json', k);
  };
  return { ...f, setMarks, bedMarks: () => w.modMarks(f.suite, 'garden', []).map((m) => m.key).filter((k) => k.startsWith('garden_bed.')) };
}

test('world-faults: a server that got no slot in time ends the run with its code, never as a fault that did not bite (with a control)', () => {
  const f = worldFixture();
  const quiet = console.log;
  try {
    const server = path.join(f.root, 'fake-server.js');
    const run = (code) => {
      fs.writeFileSync(server, `process.exit(${code});`);
      const deps = {
        ROOT: f.root, SUITE_MODS: [{ id: 'garden', requires: [] }, { id: 'plain', requires: [] }], copySuite: (src, dst) => fs.cpSync(src, dst, { recursive: true }),
        build: () => ({ jars: [{ mod: { id: 'garden' }, file: 'x' }] }), serverArgs: () => [server], mainFolder: () => f.root, withRequirements: (mod) => [mod],
      };
      console.log = () => {};
      try {
        w.worldFaults({}, deps);
      } catch (e) {
        return e;
      } finally {
        console.log = quiet;
      }
      return null;
    };
    const e = run(75);
    assert.strictEqual(e.exit, 75);
    assert.match(e.message.split('\n').pop(), /^GAVE UP: not finished/);
    assert.strictEqual(run(1).exit, 1, 'control: a failed server is a failed run');
  } finally {
    fs.rmSync(f.root, { recursive: true, force: true });
  }
});

test('rule 8, B-179: a path reaches a setting nested in a step, through $ref, arrays and a step type\'s branch (with controls)', () => {
  const f = stepsFixture();
  try {
    // paths to settings each defined once: through steps[], the step's $ref, and the "sow" branch's $ref
    f.setMarks(['steps.settings.layout=scatter', 'steps.settings.wrap', 'steps.settings.flow', 'steps.optional', 'steps.type=water', 'tint=red', '$defs.water.sound', '$defs.sow.layout=grid']);
    const problems = [];
    const keys = w.modMarks(f.suite, 'garden', problems).map((m) => m.key).filter((k) => k.startsWith('garden_bed.'));
    assert.deepStrictEqual(problems, []);
    assert.deepStrictEqual(keys, ['garden_bed.steps.settings.layout=scatter', 'garden_bed.steps.settings.wrap', 'garden_bed.steps.settings.flow', 'garden_bed.steps.optional', 'garden_bed.steps.type=water', 'garden_bed.tint=red', 'garden_bed.$defs.water.sound', 'garden_bed.$defs.sow.layout=grid']);
    // what fails: a path that reaches nothing (at its top, part way, under a definition), one that names a field of
    // two step types (the qualified path is the control), a value not in the enum reached through a $ref in another
    // file, a value on a field with no enum, a missing definition, and texts that are no path
    f.setMarks(['steps.settings.depth', 'stepz.settings', 'steps.settings.sound', '$defs.sow.sound', 'tint=green', 'steps.settings.wrap=true', '$defs.harvest.time', '$defs.sow.missing', 'steps..settings', '$defs.sow', 'steps.settings.layout=', 'steps.settings.layout=rows']);
    const bad = [];
    const kept = w.modMarks(f.suite, 'garden', bad).map((m) => m.key).filter((k) => k.startsWith('garden_bed.'));
    assert.deepStrictEqual(kept, ['garden_bed.$defs.sow.sound', 'garden_bed.steps.settings.layout=rows'], 'only the qualified sound and the real value pass');
    assert.deepStrictEqual(bad, [
      'garden: world: garden_bed.steps.settings.depth: bed.schema.json has no property path "steps.settings.depth" (nothing named "depth" under "steps.settings")',
      'garden: world: garden_bed.stepz.settings: bed.schema.json has no property path "stepz.settings" (nothing named "stepz" at its top)',
      'garden: world: garden_bed.steps.settings.sound: "steps.settings.sound" in bed.schema.json names 2 different settings (in $defs.sow, $defs.water): start the path at the one meant ($defs.<name>.sound)',
      'garden: world: garden_bed.tint=green: "green" is not one of bed.schema.json\'s values for "tint" (red, blue)',
      'garden: world: garden_bed.steps.settings.wrap=true: "steps.settings.wrap" in bed.schema.json has no enum or const, so a value can\'t be marked (mark the field alone)',
      'garden: world: garden_bed.$defs.harvest.time: bed.schema.json has no definition "$defs.harvest"',
      'garden: world: garden_bed.$defs.sow.missing: bed.schema.json has no property path "$defs.sow.missing" (nothing named "missing" under "$defs.sow")',
      'garden: world: garden_bed.steps..settings: not a field or field=value (or a path of fields, a.b.c or $defs.<name>.<field>, with or without =value)',
      'garden: world: garden_bed.$defs.sow: not a field or field=value (or a path of fields, a.b.c or $defs.<name>.<field>, with or without =value)',
      'garden: world: garden_bed.steps.settings.layout=: not a field or field=value (or a path of fields, a.b.c or $defs.<name>.<field>, with or without =value)',
    ]);
    // Settings are counted by owner, the definition a node belongs to, never by what a node holds (a review of
    // 751f4211). (a) A top-level field defined as an enum and narrowed to a const in a root branch (Stint's target
    // "floor") is one setting, and its values are the definition's; (b) a field of one name in two step types'
    // definitions is two, whatever each holds (a boolean and an enum); (c) "optional" given a second, real definition
    // in the water branch is still the step's own setting (both nodes are the step definition's).
    const schema = f.read('suite/garden/schemas/bed.schema.json');
    schema.properties.floor = { enum: ['ore', 'none'] };
    schema.allOf = [{ if: { properties: { tint: { const: 'blue' } } }, then: { properties: { floor: { const: 'none' } } } }];
    schema.$defs.water.properties.wrap = { enum: ['a', 'b'] };
    schema.$defs.step.allOf[1].then.properties.optional = { type: 'string' };
    f.put('suite/garden/schemas/bed.schema.json', schema);
    f.setMarks(['floor', 'floor=ore', 'floor=none', 'floor=gravel', 'steps.settings.wrap', 'steps.settings.wrap=a', 'steps.optional', '$defs.water.wrap=a']);
    const owned = [];
    assert.deepStrictEqual(w.modMarks(f.suite, 'garden', owned).map((m) => m.key).filter((k) => k.startsWith('garden_bed.')), ['garden_bed.floor', 'garden_bed.floor=ore', 'garden_bed.floor=none', 'garden_bed.steps.optional', 'garden_bed.$defs.water.wrap=a']);
    assert.deepStrictEqual(owned, [
      'garden: world: garden_bed.floor=gravel: "gravel" is not one of bed.schema.json\'s values for "floor" (ore, none)',
      'garden: world: garden_bed.steps.settings.wrap: "steps.settings.wrap" in bed.schema.json names 2 different settings (in $defs.sow, $defs.water): start the path at the one meant ($defs.<name>.wrap)',
      'garden: world: garden_bed.steps.settings.wrap=a: "steps.settings.wrap" in bed.schema.json names 2 different settings (in $defs.sow, $defs.water): start the path at the one meant ($defs.<name>.wrap)',
    ]);
    // a path mark is a key like any other: unwatched until a row names it
    delete schema.$defs.water.properties.wrap;
    f.put('suite/garden/schemas/bed.schema.json', schema);
    f.setMarks(['steps.settings.wrap']);
    assert.deepStrictEqual(worldOf(f), [
      'garden: world: garden_bed.steps.settings.wrap is marked, and no server row watches it (a "watches" entry in suite/garden/testing/*.json, or a test-world test)',
    ]);
  } finally {
    fs.rmSync(f.root, { recursive: true, force: true });
  }
});

test('rule 8, B-179: a field beside a $ref in an allOf is one setting; one only in other files\' conditional tops is two (a review of a18cd938)', () => {
  const f = stepsFixture();
  try {
    // Cantrip's frame: bonuses' items are allOf [a shared bonus, { scope: enum }], so scope is one setting (the
    // shared bonus may define it too); Knack's settings: one of two whole files, picked by an if, so multiplier
    // defined in both is two, and no path from this schema reaches either file's own definition
    f.put('suite/garden/schemas/bonus.schema.json', { type: 'object', properties: { amount: { type: 'number' }, scope: { type: 'string' } } });
    f.put('suite/garden/schemas/burst.schema.json', { type: 'object', properties: { multiplier: { type: 'number' } } });
    f.put('suite/garden/schemas/flat.schema.json', { type: 'object', properties: { multiplier: { type: 'number' }, flat: { type: 'number' } } });
    f.put('suite/garden/schemas/bed.schema.json', {
      type: 'object',
      properties: {
        bonuses: { type: 'array', items: { allOf: [{ $ref: 'bonus.schema.json' }, { properties: { scope: { enum: ['global', 'tag'] } } }] } },
        kind: { enum: ['burst', 'flat'] },
        settings: { type: 'object' },
      },
      allOf: [
        { if: { properties: { kind: { const: 'burst' } } }, then: { properties: { settings: { $ref: 'burst.schema.json' } } } },
        { if: { properties: { kind: { const: 'flat' } } }, then: { properties: { settings: { $ref: 'flat.schema.json' } } } },
      ],
    });
    f.setMarks(['bonuses.scope', 'bonuses.scope=global', 'bonuses.scope=tags', 'bonuses.amount', 'settings.flat', 'settings.multiplier']);
    const p = [];
    assert.deepStrictEqual(f.bedMarks(), ['garden_bed.bonuses.scope', 'garden_bed.bonuses.scope=global', 'garden_bed.bonuses.amount', 'garden_bed.settings.flat']);
    w.modMarks(f.suite, 'garden', p);
    assert.deepStrictEqual(p, [
      'garden: world: garden_bed.bonuses.scope=tags: "tags" is not one of bed.schema.json\'s values for "bonuses.scope" (global, tag)',
      'garden: world: garden_bed.settings.multiplier: "settings.multiplier" in bed.schema.json names 2 different settings (in kind=burst of burst.schema.json, kind=flat of flat.schema.json): no path from this schema tells them apart, so a path cannot mark one of them yet (an unmarked setting stays a reviewer\'s question)',
    ]);
  } finally {
    fs.rmSync(f.root, { recursive: true, force: true });
  }
});

test('rule 8, B-179: oneOf and anyOf members count as branches (fail closed); each definition counts once, in every order of allOf members; branches are named by their condition (reviews of eb6f204e, 3c4a1099 and e5828646)', () => {
  const f = stepsFixture();
  try {
    // Qualia's shape: a bare enum, or an object whose "type" pins a value, or a mod's own type (a string): the field
    // that picks the shape counts once per member, so it cannot be marked by a path (the schema's shape alone cannot
    // tell it from two real settings of one name, below); a field of one member alone (steps) is one setting
    const shape = { anyOf: [
      { enum: ['pct'] },
      { type: 'object', properties: { type: { enum: ['levels'] }, steps: { type: 'array' } } },
      { type: 'object', properties: { type: { enum: ['labels'] }, labels: { type: 'array' } } },
      { type: 'object', properties: { type: { type: 'string', pattern: ':' } } },
    ] };
    // Stint's target: max_size is a number for one kind and a list for another, each kind pinned with its alias
    const sized = { allOf: [
      { if: { properties: { kind: { enum: ['g:blob', 'blob'] } } }, then: { properties: { size: { type: 'integer' } } } },
      { if: { properties: { kind: { enum: ['g:zone', 'zone'] } } }, then: { properties: { size: { type: 'array' } } } },
    ] };
    f.put('suite/garden/schemas/bed.schema.json', { type: 'object', properties: { shape, kind: { type: 'string' }, size: {} }, ...sized });
    // (size: {} at the top is a real, unconditional definition, so the branches would only narrow it: take it out)
    const s = f.read('suite/garden/schemas/bed.schema.json');
    delete s.properties.size;
    f.put('suite/garden/schemas/bed.schema.json', s);
    f.setMarks(['shape.type', 'shape.type=levels', 'shape.steps', 'size']);
    const p = [];
    assert.deepStrictEqual(w.modMarks(f.suite, 'garden', p).map((m) => m.key).filter((k) => k.startsWith('garden_bed.')), ['garden_bed.shape.steps']);
    const tail = 'no path from this schema tells them apart, so a path cannot mark one of them yet (an unmarked setting stays a reviewer\'s question)';
    assert.deepStrictEqual(p, [
      `garden: world: garden_bed.shape.type: "shape.type" in bed.schema.json names 3 different settings (in a branch, type=labels, type=levels): ${tail}`,
      `garden: world: garden_bed.shape.type=levels: "shape.type" in bed.schema.json names 3 different settings (in a branch, type=labels, type=levels): ${tail}`,
      `garden: world: garden_bed.size: "size" in bed.schema.json names 2 different settings (in kind=g:blob|blob, kind=g:zone|zone): ${tail}`,
    ]);
    // the reviewer's repro of 3c4a1099: two step types as oneOf members, each pinning "type" and with its own "mode"
    // enum; "mode" is two settings, plain or through $defs (where the path can start at the one meant)
    const modes = (members) => f.put('suite/garden/schemas/bed.schema.json', { type: 'object', properties: { steps: { type: 'array', items: { oneOf: members } } }, $defs: {
      sound: { type: 'object', properties: { type: { const: 'sound' }, mode: { enum: ['loud', 'soft'] } } },
      move: { type: 'object', properties: { type: { const: 'move' }, mode: { enum: ['walk', 'run'] } } },
    } });
    modes([{ type: 'object', properties: { type: { const: 'sound' }, mode: { enum: ['loud', 'soft'] } } }, { type: 'object', properties: { type: { const: 'move' }, mode: { enum: ['walk', 'run'] } } }]);
    f.setMarks(['steps.mode', 'steps.mode=run']);
    const inline = [];
    assert.deepStrictEqual(w.modMarks(f.suite, 'garden', inline).filter((m) => m.key.startsWith('garden_bed.')), []);
    assert.deepStrictEqual(inline, [
      `garden: world: garden_bed.steps.mode: "steps.mode" in bed.schema.json names 2 different settings (in type=move, type=sound): ${tail}`,
      `garden: world: garden_bed.steps.mode=run: "steps.mode" in bed.schema.json names 2 different settings (in type=move, type=sound): ${tail}`,
    ]);
    modes([{ $ref: '#/$defs/sound' }, { $ref: '#/$defs/move' }]);
    f.setMarks(['steps.mode', '$defs.move.mode=run']);
    const viaDefs = [];
    assert.deepStrictEqual(w.modMarks(f.suite, 'garden', viaDefs).map((m) => m.key).filter((k) => k.startsWith('garden_bed.')), ['garden_bed.$defs.move.mode=run']);
    assert.deepStrictEqual(viaDefs, ['garden: world: garden_bed.steps.mode: "steps.mode" in bed.schema.json names 2 different settings (in $defs.move, $defs.sound): start the path at the one meant ($defs.<name>.mode)']);
    // and the reviewer's member-order repro: a definition reached through a then and through a oneOf member, beside
    // another then's "f": two settings in either order of the first two allOf members
    const parts = [
      { if: { properties: { kind: { const: 'a' } } }, then: { $ref: '#/$defs/d' } },
      { oneOf: [{ $ref: '#/$defs/d' }, { properties: { g: { type: 'string' } } }] },
      { if: { properties: { kind: { const: 'b' } } }, then: { properties: { f: { type: 'integer' } } } },
    ];
    for (const order of [parts, [parts[1], parts[0], parts[2]]]) {
      f.put('suite/garden/schemas/bed.schema.json', { type: 'object', properties: { kind: { type: 'string' } }, allOf: order, $defs: { d: { properties: { f: { enum: ['x'] } } } } });
      f.setMarks(['f']);
      const r = [];
      w.modMarks(f.suite, 'garden', r);
      assert.strictEqual(r.length, 1, JSON.stringify(r));
      assert.match(r[0], /garden_bed\.f: "f" in bed\.schema\.json names 2 different settings/);
    }
    // the repro of e5828646's review: one definition (d.f) reached in two branches, and a second (e.f) in one of them,
    // with no other "f" to hold the count at two: two settings, refused the same way in both orders, for a oneOf member
    // and for a second then alike
    const twoWays = (second) => [
      { if: { properties: { kind: { const: 'a' } } }, then: { $ref: '#/$defs/d' } },
      second,
    ];
    for (const second of [
      { oneOf: [{ allOf: [{ $ref: '#/$defs/d' }, { $ref: '#/$defs/e' }] }, { properties: { g: { type: 'string' } } }] },
      { if: { properties: { kind: { const: 'b' } } }, then: { allOf: [{ $ref: '#/$defs/d' }, { $ref: '#/$defs/e' }] } },
    ]) {
      const verdicts = [];
      for (const order of [twoWays(second), twoWays(second).reverse()]) {
        f.put('suite/garden/schemas/bed.schema.json', { type: 'object', properties: { kind: { type: 'string' } }, allOf: order, $defs: { d: { properties: { f: { enum: ['x', 'y'] } } }, e: { properties: { f: { enum: ['x'] } } } } });
        f.setMarks(['f', 'f=y']);
        const r = [];
        const kept = w.modMarks(f.suite, 'garden', r).filter((m) => m.key.startsWith('garden_bed.'));
        verdicts.push(JSON.stringify([kept, r]));
        assert.deepStrictEqual(kept, [], JSON.stringify(r));
        assert.deepStrictEqual(r, [
          'garden: world: garden_bed.f: "f" in bed.schema.json names 2 different settings (in $defs.d, $defs.e): start the path at the one meant ($defs.<name>.f)',
          'garden: world: garden_bed.f=y: "f" in bed.schema.json names 2 different settings (in $defs.d, $defs.e): start the path at the one meant ($defs.<name>.f)',
        ]);
      }
      assert.strictEqual(verdicts[0], verdicts[1], 'the same words in both orders');
    }
    // control: a pin in a then branch is a step type's own setting (two definitions, two settings)
    f.put('suite/garden/schemas/bed.schema.json', { type: 'object', properties: { kind: { type: 'string' } }, allOf: [
      { if: { properties: { kind: { const: 'a' } } }, then: { properties: { mode: { enum: ['x'] } } } },
      { if: { properties: { kind: { const: 'b' } } }, then: { properties: { mode: { type: 'boolean' } } } },
    ] });
    f.setMarks(['mode']);
    const q = [];
    w.modMarks(f.suite, 'garden', q);
    assert.match(q.join('\n'), /garden_bed\.mode: "mode" in bed\.schema\.json names 2 different settings \(in kind=a, kind=b\)/);
    // the order of allOf members: a definition reached first inside a then and then by a plain $ref is unconditional
    // either way, so a field it holds that another then narrows is one setting
    const members = [
      { if: { properties: { kind: { const: 'a' } } }, then: { $ref: '#/$defs/base' } },
      { $ref: '#/$defs/base' },
      { if: { properties: { kind: { const: 'b' } } }, then: { properties: { f: { const: 'x' } } } },
    ];
    for (const order of [members, [members[1], members[0], members[2]], [members[2], members[0], members[1]]]) {
      f.put('suite/garden/schemas/bed.schema.json', { type: 'object', properties: { kind: { type: 'string' } }, allOf: order, $defs: { base: { properties: { f: { enum: ['x', 'y'] } } } } });
      f.setMarks(['f', 'f=y']);
      const r = [];
      assert.deepStrictEqual(w.modMarks(f.suite, 'garden', r).map((m) => m.key).filter((k) => k.startsWith('garden_bed.')), ['garden_bed.f', 'garden_bed.f=y'], JSON.stringify(order.map((m) => Object.keys(m))));
      assert.deepStrictEqual(r, []);
    }
  } finally {
    fs.rmSync(f.root, { recursive: true, force: true });
  }
});

test('rule 8, B-179: a test\'s rows are its t.row calls and a row helper\'s check calls (Stint\'s e.check, others\' check(); reviews of a18cd938 and eb6f204e)', () => {
  const dir = tempDir('suite-world-check-rows-');
  try {
    fs.writeFileSync(path.join(dir, 't3.js'), [
      "TEST_WORLD_TESTS['T3'] = {",
      "  id: 'T3',",
      "  watches: ['stint/drawn'],",
      '  run: function (t) {',
      '    var e = stintCommon(t)',
      "    e.check('drawn', function () { return true }, 'a cut drawn')",
      '    e.check("server only", function () { return true }, \'no client\')',
      "    t.row('plain', 'pass')",
      // Heddle's, Knack's, Qualia's and Lode's tests call a local check() (a review of eb6f204e); recheck() is no row
      "    check('lone', function () { return true }, 'a plain helper')",
      "    recheck('not a row')",
      '    t.fromRows()',
      '  }',
      '}',
      // a helper's definition is no row, and neither is a check named by a variable
      "function helper(e) { e.check = function (name, fn) { t.row(name, 'pass') }; e.check(name, fn) }",
      "function check(name, fn, describe) { t.row(name, fn() ? 'pass' : 'fail', describe) }",
    ].join('\n'));
    assert.deepStrictEqual(w.testWorldRows(dir).map((t) => [t.id, t.rows]), [['T3', ['drawn', 'server only', 'plain', 'lone']]]);
  } finally {
    fs.rmSync(dir, { recursive: true, force: true });
  }
});

test('rule 8, B-179: a schema that refers to itself or another file in a loop is walked without hanging', () => {
  const f = stepsFixture();
  try {
    f.put('suite/garden/schemas/bed.schema.json', { type: 'object', properties: { tree: { $ref: '#/$defs/node' } }, $defs: { node: { type: 'object', properties: { leaf: { type: 'number' }, kids: { type: 'array', items: { $ref: '#/$defs/node' } }, loop: { $ref: '#/$defs/node' } } } } });
    f.setMarks(['tree.kids.kids.leaf', 'tree.loop.loop.leaf', 'tree.kids.nothing']);
    const p = [];
    assert.deepStrictEqual(w.modMarks(f.suite, 'garden', p).map((m) => m.key).filter((k) => k.startsWith('garden_bed.')), ['garden_bed.tree.kids.kids.leaf', 'garden_bed.tree.loop.loop.leaf']);
    assert.deepStrictEqual(p, ['garden: world: garden_bed.tree.kids.nothing: bed.schema.json has no property path "tree.kids.nothing" (nothing named "nothing" under "tree.kids")']);
  } finally {
    fs.rmSync(f.root, { recursive: true, force: true });
  }
});

function behavioursFixture() {
  const f = worldFixture();
  f.put('suite/garden/src/main/java/Bed.java', 'class Bed {\n  boolean replay() { return true; }\n  boolean solid() { return half; }\n}\n');
  f.put('suite/garden/testing/behaviours.json', { behaviours: [
    { name: 'chip-replay', says: 'a chip list replayed into the server\'s grid', file: 'garden/src/main/java/Bed.java' },
    { name: 'carved-collision', says: 'a carved shape stops an entity', file: 'garden/src/main/java/Bed.java' },
  ] });
  // chip-replay is watched by a console row; carved-collision by a test-world test's row, with the mod's test switch
  const rows = f.read('suite/garden/testing/host-commands.json');
  f.put('suite/garden/testing/host-commands.json', [...rows, { id: 'chip-replayed', watches: ['garden/chip-replay'], cmd: 'garden test chips', waitFor: 'chips ok' }]);
  f.put('tests/h99_garden_carve.js', "// a carve test\nTEST_WORLD_TESTS['H99'] = {\n  id: 'H99',\n  watches: ['garden/carved-collision'],\n  run: function (t) {\n    t.row('whole then changes', 'pass')\n    t.row(\"collision\", y < 150.5 ? 'pass' : 'fail', 'y ' + y)\n    t.fromRows()\n  }\n}\n");
  const set = f.read('suite/garden/testing/world-faults.json');
  f.put('suite/garden/testing/world-faults.json', { ...set, jvmProps: ['garden.test=true'], faults: [...set.faults,
    { name: 'chips take nothing', key: 'garden/chip-replay', row: 'chip-replayed', file: 'garden/src/main/java/Bed.java', from: 'return true;', to: 'return false;' },
    { name: 'carved blocks stop nothing', key: 'garden/carved-collision', test: 'H99', row: 'collision', file: 'garden/src/main/java/Bed.java', from: 'return half;', to: 'return false;' },
  ] });
  return f;
}

test('rule 8, B-179: a behaviour with no data key is marked in testing/behaviours.json, watched and broken (with controls)', () => {
  const f = behavioursFixture();
  try {
    assert.deepStrictEqual(worldOf(f), [], 'two behaviours, one watched by a console row and one by a test-world row, each broken');
    assert.deepStrictEqual(w.modBehaviours(f.suite, 'garden', []).map((b) => b.key), ['garden/chip-replay', 'garden/carved-collision']);
    // behaviours.json is not a rows file
    assert.ok(!w.modRows(f.suite, 'garden', []).some((r) => r.file === 'behaviours.json'));
    const list = f.read('suite/garden/testing/behaviours.json').behaviours;
    // a behaviour no row watches
    f.put('suite/garden/testing/behaviours.json', { behaviours: [...list, { name: 'plane', says: 'a plane takes a layer', file: 'garden/src/main/java/Bed.java' }] });
    assert.deepStrictEqual(worldOf(f), [
      'garden: world: garden/plane is marked, and no server row watches it (a "watches" entry in suite/garden/testing/*.json, or a test-world test)',
    ]);
    // a bad entry is reported once, and not again as unwatched
    const at = (b) => `garden: world: suite/garden/testing/behaviours.json: ${b}`;
    for (const [entry, why] of [
      [{ name: 'Plane', says: 'x', file: 'garden/src/main/java/Bed.java' }, 'behaviour "Plane": needs a "name" of lower-case letters, digits and hyphens'],
      [{ name: 'plane', file: 'garden/src/main/java/Bed.java' }, 'behaviour "plane": needs "says", one line on what the world does'],
      [{ name: 'plane', says: 'x' }, 'behaviour "plane": needs "file", the code it lives in (a path under suite/)'],
      [{ name: 'plane', says: 'x', file: 'garden/src/main/java/Gone.java' }, 'behaviour "plane": its file suite/garden/src/main/java/Gone.java is missing (moved or renamed?)'],
      [{ name: 'plane', says: 'x', file: 'garden/testing/host-commands.json' }, 'behaviour "plane": its file suite/garden/testing/host-commands.json is outside suite/garden/src/main/ (a behaviour lives in the mod\'s own code)'],
      [{ name: 'chip-replay', says: 'again', file: 'garden/src/main/java/Bed.java' }, 'behaviour "chip-replay": the name is used twice'],
    ]) {
      f.put('suite/garden/testing/behaviours.json', { behaviours: [...list, entry] });
      assert.deepStrictEqual(worldOf(f), [at(why)], JSON.stringify(entry));
    }
    f.put('suite/garden/testing/behaviours.json', { list });
    assert.deepStrictEqual(worldOf(f).slice(0, 1), [at('must be { "behaviours": [{ "name", "says", "file" }] }')]);
    // control: back as it was
    f.put('suite/garden/testing/behaviours.json', { behaviours: list });
    assert.deepStrictEqual(worldOf(f), []);
  } finally {
    fs.rmSync(f.root, { recursive: true, force: true });
  }
});

test('rule 8, B-179: a fault on a test-world row needs the test, its watch and its row (with controls)', () => {
  const f = behavioursFixture();
  try {
    const set = f.read('suite/garden/testing/world-faults.json');
    const last = set.faults.length - 1;
    const withFault = (g) => f.put('suite/garden/testing/world-faults.json', { ...set, faults: set.faults.map((x, i) => (i === last ? { ...x, ...g } : x)) });
    const at = 'garden: world: fault "carved blocks stop nothing"';
    withFault({ test: 'H98' });
    assert.deepStrictEqual(worldOf(f), [`${at}: no test-world test that names keys has the id "H98"`]);
    withFault({ row: 'colision' });
    assert.deepStrictEqual(worldOf(f), [`${at}: "colision" is not a row of test H99 (no t.row('colision', ...) or check('colision', ...) in h99_garden_carve.js)`]);
    withFault({ test: '' });
    assert.deepStrictEqual(worldOf(f), ['garden: world: suite/garden/testing/world-faults.json: fault 7: needs "test" as text']);
    // the test does not watch the key (a second test watching it keeps the mark watched, so only this shows)
    f.put('tests/h97_other.js', "TEST_WORLD_TESTS['H97'] = {\n  id: 'H97',\n  watches: ['garden/chip-replay'],\n  run: function (t) { t.row('collision', 'pass') }\n}\n");
    withFault({ test: 'H97' });
    assert.deepStrictEqual(worldOf(f), [`${at}: test H97 does not watch garden/carved-collision`]);
    // two tests with one id
    f.put('tests/h97_other.js', "TEST_WORLD_TESTS['H99'] = {\n  id: 'H99',\n  watches: ['garden/carved-collision'],\n  run: function (t) { t.row('collision', 'pass') }\n}\n");
    withFault({});
    assert.deepStrictEqual(worldOf(f), [`${at}: 2 test-world tests have the id "H99" (test world h97_other.js, test world h99_garden_carve.js)`]);
    fs.rmSync(path.join(f.tests, 'h97_other.js'));
    // a console fault with no commands file anywhere (the file's "commands" is optional once faults are test-world ones)
    const { commands, ...noCommands } = set;
    f.put('suite/garden/testing/world-faults.json', noCommands);
    const p = worldOf(f);
    assert.strictEqual(p.length, last, 'every console fault, and not the test-world one');
    assert.ok(p.every((x) => / names no commands file \(a "commands" of its own, or the file's\)$/.test(x)), p.join('\n'));
    f.put('suite/garden/testing/world-faults.json', { ...noCommands, faults: set.faults.filter((x) => x.test) });
    assert.ok(worldOf(f).every((x) => / is marked, and no fault /.test(x)), 'a file with only test-world faults needs no "commands"');
    // control
    f.put('suite/garden/testing/world-faults.json', set);
    assert.deepStrictEqual(worldOf(f), []);
    assert.strictEqual(commands, 'host-commands.json');
  } finally {
    fs.rmSync(f.root, { recursive: true, force: true });
  }
});

test('rule 8, B-179: a test-world fault bites only when its row fails and every other row passes', () => {
  const rep = (status, rows, note = '') => ({ tests: [{ id: 'H99', status, note, rows }] });
  const row = (name, status, note = '') => ({ name, status, note });
  const ok = [row('whole then changes', 'pass'), row('a chip replayed', 'pass'), row('collision', 'pass')];
  const caught = ok.map((r) => (r.name === 'collision' ? row('collision', 'fail', 'the stand stood at 151.000') : r));
  assert.deepStrictEqual(w.testVerdict(rep('fail', caught), 'H99', 'collision'), { bites: true, verdict: 'bites at its row "collision" (the stand stood at 151.000)' });
  assert.match(w.testVerdict(rep('pass', ok), 'H99', 'collision').verdict, /^MISSED: its row "collision" passed$/);
  assert.match(w.testVerdict(rep('fail', caught.map((r) => (r.name === 'a chip replayed' ? row(r.name, 'fail') : r))), 'H99', 'collision').verdict, /^its row "collision" failed, and so did "a chip replayed" \(fail\): choose a fault that breaks only what its row watches$/);
  assert.match(w.testVerdict(rep('error', caught.map((r) => (r.name === 'collision' ? row(r.name, 'error', 'NullPointerException') : r))), 'H99', 'collision').verdict, /^its row "collision" ended error \(NullPointerException\), not fail/);
  assert.match(w.testVerdict(rep('skipped', [], 'the test switch is off'), 'H99', 'collision').verdict, /^SKIPPED: the test switch is off: proves nothing/);
  assert.match(w.testVerdict(rep('error', [row('whole then changes', 'pass')], 'threw at setup'), 'H99', 'collision').verdict, /^its row "collision" never ran \(the test ended error: threw at setup\)/);
  assert.match(w.testVerdict({ tests: [] }, 'H99', 'collision').verdict, /^test H99 is not in the run's results/);
  assert.match(w.testVerdict(null, 'H99', 'collision').verdict, /^the run left no test-world results/);
  // a skipped other row is no break; and every verdict but the first is no bite
  assert.strictEqual(w.testVerdict(rep('fail', [...caught, row('later', 'skipped')]), 'H99', 'collision').bites, true);
  for (const r of [rep('pass', ok), rep('skipped', []), null, { tests: [] }]) assert.strictEqual(w.testVerdict(r, 'H99', 'collision').bites, false);
  // the results file a --collect-dir run leaves: <dir>/test-world/<world>/latest.json
  const dir = tempDir('suite-world-report-');
  try {
    assert.strictEqual(w.readTestReport(dir), null);
    fs.mkdirSync(path.join(dir, 'test-world', 'world'), { recursive: true });
    fs.writeFileSync(path.join(dir, 'test-world', 'world', 'latest.json'), String.fromCharCode(0xfeff) + JSON.stringify(rep('pass', ok)));
    assert.deepStrictEqual(w.readTestReport(dir), rep('pass', ok));
  } finally {
    fs.rmSync(dir, { recursive: true, force: true });
  }
});

test('rule 8, B-179: a Gradle failure in a verdict is named by its task, without the build\'s arguments', () => {
  // the line tools/suite.js's gradle() throws, as the proof run on Heddle printed it (shortened arguments)
  const real = new Error('gradle -PsourceTree=unstamped -PkubejsJar=C:/x/kubejs.jar -PemiJar=C:/x/emi-1.1.24+1.21.1+neoforge.jar build failed (exit 1)\nmore');
  assert.strictEqual(w.firstLine(real), 'gradle build failed (exit 1)');
  assert.strictEqual(w.firstLine(new Error('gradle -PsourceTree=unstamped assemble failed (exit 1)')), 'gradle assemble failed (exit 1)');
  // controls: other errors, and the stand-in's shorter line, are kept as they are
  assert.strictEqual(w.firstLine(new Error('gradle build failed (exit 1): a unit test caught it')), 'gradle build failed (exit 1): a unit test caught it');
  assert.strictEqual(w.firstLine(new Error('the build finished but x.jar is missing\nmore')), 'the build finished but x.jar is missing');
  assert.strictEqual(w.firstLine('plain text'), 'plain text');
});

test('rule 8, B-179: a test that errored or ran out of time after its row failed is no bite (a review of 751f4211)', () => {
  const rows = [{ name: 'whole', status: 'pass', note: '' }, { name: 'collision', status: 'fail', note: 'stood' }];
  assert.strictEqual(w.testVerdict({ tests: [{ id: 'H99', status: 'fail', note: '', rows }] }, 'H99', 'collision').bites, true, 'control: ended failed');
  for (const status of ['error', 'running', 'inconclusive']) {
    const v = w.testVerdict({ tests: [{ id: 'H99', status, note: 'timed out', rows }] }, 'H99', 'collision');
    assert.strictEqual(v.bites, false, status);
    assert.strictEqual(v.verdict, `its row "collision" failed, but the test ended ${status}: timed out: a crash or the time limit, not its row's catch`);
  }
});

test('rule 8, B-179: tests sharing a file are read one by one (a review of 751f4211, with controls)', () => {
  const f = behavioursFixture();
  try {
    // H99 moves into a file with two other tests, as Stint's tests share t1_stint_core.js: H98 first (no watches),
    // then H99, then H97 (watching chips, with a row named like H99's)
    const h99 = fs.readFileSync(path.join(f.tests, 'h99_garden_carve.js'), 'utf8');
    fs.rmSync(path.join(f.tests, 'h99_garden_carve.js'));
    f.put('tests/h9_garden.js', [
      "TEST_WORLD_TESTS['H98'] = {\n  id: 'H98',\n  run: function (t) { t.row('first', 'pass') }\n}\n",
      h99,
      "TEST_WORLD_TESTS['H97'] = {\n  id: 'H97',\n  watches: ['garden/chip-replay'],\n  run: function (t) { t.row('chips', 'pass') }\n}\n",
      "if (TEST_WORLD_TESTS['H96'] == null) { }\n",
    ].join('\n'));
    const tests = w.testWorldRows(f.tests).filter((t) => t.where === 'test world h9_garden.js');
    assert.deepStrictEqual(tests.map((t) => [t.id, t.watches, t.rows]), [
      ['H99', ['garden/carved-collision'], ['whole then changes', 'collision']],
      ['H97', ['garden/chip-replay'], ['chips']],
    ]);
    assert.deepStrictEqual(worldOf(f), [], 'the fault on H99\'s row, in a shared file');
    // a fault naming the first test (which watches nothing) with H99's row is refused; one naming H97's row on H99 too
    const set = f.read('suite/garden/testing/world-faults.json');
    const last = set.faults.length - 1;
    const withFault = (g) => f.put('suite/garden/testing/world-faults.json', { ...set, faults: set.faults.map((x, i) => (i === last ? { ...x, ...g } : x)) });
    withFault({ test: 'H98' });
    assert.deepStrictEqual(worldOf(f), ['garden: world: fault "carved blocks stop nothing": no test-world test that names keys has the id "H98"']);
    withFault({ row: 'chips' });
    assert.deepStrictEqual(worldOf(f), ['garden: world: fault "carved blocks stop nothing": "chips" is not a row of test H99 (no t.row(\'chips\', ...) or check(\'chips\', ...) in h9_garden.js)']);
  } finally {
    fs.rmSync(f.root, { recursive: true, force: true });
  }
});

test('rule 8, B-179: serverArgs swaps each installed suite jar by its exact file name, in a test-world fault\'s run', () => {
  const main = tempDir('suite-swap-test-');
  try {
    const mods = path.join(main, 'minecraft', 'mods');
    fs.mkdirSync(mods, { recursive: true });
    for (const f of ['heddle-0.14.0.jar', 'lode-0.2.1.jar', 'lodestone-1.6.jar', 'stint-0.5.0.jar.disabled']) fs.writeFileSync(path.join(mods, f), 'x');
    const mod = (id) => s.SUITE_MODS.find((m) => m.id === id);
    const jars = ['heddle', 'lode', 'stint', 'cantrip'].map((id) => ({ mod: mod(id), file: path.join(main, 'built', `${id}-9.9.9.jar`) }));
    const args = s.serverArgs({ replaceInstalled: true }, main, jars);
    const pairs = (flag) => args.flatMap((a, i) => (a === flag ? [args[i + 1]] : []));
    assert.deepStrictEqual(pairs('--drop-mod'), ['heddle-0.14.0.jar', 'lode-0.2.1.jar'], 'the installed, enabled jars, by file name; never lodestone, never a disabled jar');
    assert.deepStrictEqual(pairs('--extra-mod'), jars.map((j) => j.file), 'every given jar goes in');
    assert.ok(!args.includes('--bare'));
    // control: without the swap a differing installed jar is refused, as before
    assert.throws(() => s.serverArgs({}, main, jars.slice(0, 1)), /the main folder's mods hold another heddle jar/);
  } finally {
    fs.rmSync(main, { recursive: true, force: true });
  }
});

// The runner on a test-world fault (stand-in build and server): its runs are pack runs (no --bare) that swap the
// pack's suite jars for the copy's, run the test with the mod's switch and collect the results; the clean test must
// pass first; and the verdict is read from the collected results.
test('rule 8, B-179: world-faults runs a test-world fault on the pack\'s server, with the clean test first (stand-in build and server)', () => {
  const f = behavioursFixture();
  try {
    // the runner reads the test-world tests from the pack's own folder under ROOT; only the test-world fault is run
    const set = f.read('suite/garden/testing/world-faults.json');
    f.put('minecraft/kubejs/server_scripts/test_world/tests/h99_garden_carve.js', fs.readFileSync(path.join(f.tests, 'h99_garden_carve.js'), 'utf8'));
    const only = { mod: 'garden', only: 'carved' };
    const server = path.join(f.root, 'fake-pack-server.js');
    fs.writeFileSync(server, [
      "'use strict';",
      "const fs = require('fs');",
      "const path = require('path');",
      'const a = process.argv.slice(3);',
      "const bed = fs.readFileSync(process.argv[2], 'utf8');",
      "const val = (k) => a[a.indexOf(k) + 1];",
      // a test-world run needs its test, a collect dir and the switch; else it never runs the test
      "if (a.includes('--bare') || val('--test-world') !== 'H99' || !a.includes('--collect-dir') || val('--jvm-prop') !== 'garden.test=true') { console.log('refused: ' + a.join(' ')); process.exit(2); }",
      "const solid = !bed.includes('return half;');",
      "const dir = path.join(val('--collect-dir'), 'test-world', 'world');",
      'fs.mkdirSync(dir, { recursive: true });',
      "const rows = [{ name: 'whole then changes', status: process.env.CLEAN_FAILS ? 'fail' : 'pass', note: '' }, { name: 'collision', status: solid ? 'fail' : 'pass', note: solid ? 'the stand stood' : '' }];",
      "const status = rows.some((r) => r.status === 'fail') ? 'fail' : 'pass';",
      "fs.writeFileSync(path.join(dir, 'latest.json'), JSON.stringify({ tests: [{ id: 'H99', status, note: '', rows }] }));",
      "console.log('console output: ' + process.argv[2] + '.log');",
      "process.exit(status === 'pass' ? 0 : 1);",
    ].join('\n'));
    const seen = [];
    const deps = {
      ROOT: f.root,
      SUITE_MODS: [{ id: 'heddle', requires: [] }, { id: 'garden', requires: ['heddle'] }, { id: 'other', requires: ['heddle'] }, { id: 'held', requires: ['heddle'] }, { id: 'plain', requires: [] }],
      copySuite: (src, dst) => fs.cpSync(src, dst, { recursive: true }),
      build: (opts, dir) => ({ jars: ['heddle', 'garden', 'other', 'held', 'plain'].map((id) => ({ mod: { id }, file: path.join(dir, 'garden', 'src', 'main', 'java', 'Bed.java') })) }),
      serverArgs: (opts, main, jars) => {
        seen.push({ bare: opts.bare, replace: opts.replaceInstalled, mods: jars.map((j) => j.mod.id) });
        return [server, jars[0].file];
      },
      mainFolder: () => f.root,
      withRequirements: (mod) => [{ id: 'heddle' }, mod],
      // the pack holds heddle, garden and other; held is a suite mod the pack does not hold
      installedSuiteIds: () => ['heddle', 'garden', 'other'],
    };
    const quiet = console.log;
    console.log = () => {};
    let results;
    try {
      results = w.worldFaults(only, deps);
      seen.push('bare only');
      assert.deepStrictEqual(w.worldFaults({ ...only, bareOnly: true }, deps), [], 'a fault of a test-world row needs the pack');
      assert.strictEqual(seen.pop(), 'bare only', 'and starts no server');
    } finally {
      console.log = quiet;
    }
    assert.strictEqual(results.length, 1);
    assert.deepStrictEqual(results[0], { mod: 'garden', name: 'carved blocks stop nothing', key: 'garden/carved-collision', bites: true, verdict: 'bites at its row "collision" (the stand stood)' });
    // two runs (the clean test, then the fault), each a pack run swapping the installed suite mods and the needed ones
    assert.deepStrictEqual(seen, [
      { bare: false, replace: true, mods: ['heddle', 'garden', 'other'] },
      { bare: false, replace: true, mods: ['heddle', 'garden', 'other'] },
    ]);
    // the clean test failing a row stops the run before the fault
    process.env.CLEAN_FAILS = '1';
    const quietWrite = process.stdout.write;
    console.log = () => {};
    process.stdout.write = () => true;
    try {
      seen.length = 0;
      assert.throws(() => w.worldFaults(only, deps), /garden: the clean tree's test-world test H99 does not pass \(fail\): fix it before proving faults/);
      assert.strictEqual(seen.length, 1, 'only the clean run');
    } finally {
      delete process.env.CLEAN_FAILS;
      console.log = quiet;
      process.stdout.write = quietWrite;
    }
    // control: a fault that leaves the copy's code as it is (its "to" changes nothing the test sees) is MISSED
    f.put('suite/garden/testing/world-faults.json', { ...set, faults: set.faults.map((x) => (x.test ? { ...x, from: 'return true;', to: 'return !false;' } : x)) });
    console.log = () => {};
    let err = null;
    try {
      w.worldFaults(only, deps);
    } catch (e) {
      err = e;
    } finally {
      console.log = quiet;
    }
    assert.ok(err && err.results, 'the run fails');
    assert.match(err.results[0].verdict, /^MISSED: its row "collision" passed$/);
  } finally {
    fs.rmSync(f.root, { recursive: true, force: true });
  }
});

// B-161: each jar carries its mod's schemas and typings, byte for byte, under META-INF/<mod>/.
test('shippedFiles lists the schemas (subfolders too) and the typings, not the tools\' own inputs', () => {
  const root = tempDir('suite-shipped-test-');
  try {
    const put = (rel, text) => {
      fs.mkdirSync(path.dirname(path.join(root, rel)), { recursive: true });
      fs.writeFileSync(path.join(root, rel), text);
    };
    put('knack/schemas/knack.schema.json', '{"a":1}\n');
    put('knack/schemas/settings/burst.schema.json', '{"b":2}\n');
    put('knack/schemas/kinds.json', '{"pack":"faetouched"}\n');
    put('knack/typings/knack.d.ts', 'declare const k: number;\n');
    put('knack/typings/globals.json', '{}\n');
    put('knack/typings/other.d.ts', '\n');
    const got = s.shippedFiles(root, 'knack');
    assert.deepStrictEqual([...got.keys()].sort(), ['META-INF/knack/schemas/knack.schema.json', 'META-INF/knack/schemas/settings/burst.schema.json', 'META-INF/knack/typings/knack.d.ts']);
    assert.deepStrictEqual(got.get('META-INF/knack/schemas/settings/burst.schema.json')[0], 'knack/schemas/settings/burst.schema.json');
    assert.strictEqual(s.shippedFiles(root, 'absent').size, 0, 'a mod with neither folder ships nothing');
  } finally {
    fs.rmSync(root, { recursive: true, force: true });
  }
});

test('shippedProblems: missing, stale and sourceless copies fail; a true copy passes (with controls)', () => {
  const mod = { id: 'knack' };
  const entry = (name, text) => ({ name, read: () => Buffer.from(text) });
  const shipped = new Map([
    ['META-INF/knack/schemas/knack.schema.json', ['knack/schemas/knack.schema.json', Buffer.from('{"a":1}\n')]],
    ['META-INF/knack/typings/knack.d.ts', ['knack/typings/knack.d.ts', Buffer.from('declare const k: number;\n')]],
  ]);
  const good = [entry('META-INF/knack/', ''), entry('META-INF/knack/schemas/knack.schema.json', '{"a":1}\n'), entry('META-INF/knack/typings/knack.d.ts', 'declare const k: number;\n'), entry('META-INF/knack/hooks.properties', 'x=y\n')];
  assert.deepStrictEqual(s.shippedProblems(good, mod, shipped), [], 'a true copy, and another file of the mod\'s own META-INF folder, pass');
  const missing = s.shippedProblems(good.filter((e) => !e.name.endsWith('.d.ts')), mod, shipped);
  assert.deepStrictEqual(missing, ['META-INF/knack/typings/knack.d.ts: missing from the jar (its source is suite/knack/typings/knack.d.ts)']);
  const stale = s.shippedProblems(good.map((e) => (e.name.endsWith('.schema.json') ? entry(e.name, '{"a":2}\n') : e)), mod, shipped);
  assert.deepStrictEqual(stale, ['META-INF/knack/schemas/knack.schema.json: differs from its source suite/knack/schemas/knack.schema.json (a stale copy: rebuild)']);
  // one byte: line endings count
  assert.strictEqual(s.shippedProblems(good.map((e) => (e.name.endsWith('.d.ts') ? entry(e.name, 'declare const k: number;\r\n') : e)), mod, shipped).length, 1);
  const extra = s.shippedProblems([...good, entry('META-INF/knack/schemas/gone.schema.json', '{}')], mod, shipped);
  assert.deepStrictEqual(extra, ['META-INF/knack/schemas/gone.schema.json: in the jar with no source under suite/knack/ (a stale copy, or a file put there by hand)']);
  // folder entries over shipped files pass; a mod with no schemas or typings passes with neither folder, and fails
  // with an empty one (the plan session's note 2: a new mod needs nothing to be picked up, and ships nothing it lacks)
  assert.deepStrictEqual(s.shippedProblems([...good, entry('META-INF/knack/schemas/', ''), entry('META-INF/knack/typings/', '')], mod, shipped), []);
  assert.deepStrictEqual(s.shippedProblems([entry('META-INF/knack/', ''), entry('META-INF/knack/hooks.properties', 'x=y\n')], mod, new Map()), []);
  assert.deepStrictEqual(s.shippedProblems([entry('META-INF/knack/schemas/', '')], mod, new Map()), ['META-INF/knack/schemas/: an empty folder in the jar (a mod with no such files ships none)']);
  assert.strictEqual(s.shippedProblems([...good, entry('META-INF/knack/schemas/settings/', '')], mod, shipped).length, 1, 'an empty subfolder too');
  // another mod's folder is not this mod's business
  assert.deepStrictEqual(s.shippedProblems([...good, entry('META-INF/stint/schemas/x.schema.json', '{}')], mod, shipped), []);
  // through checkModJar: no shipped map, no check (the unit tests' jars); with one, the problems carry the mod's name
  const base = s.checkModJar(modJar(KNACK_MOD), KNACK_MOD, { props });
  const viaJar = s.checkModJar(modJar(KNACK_MOD), KNACK_MOD, { props, shipped: new Map([['META-INF/knack/typings/knack.d.ts', ['knack/typings/knack.d.ts', Buffer.from('x')]]]) });
  assert.deepStrictEqual(viaJar.filter((p) => !base.includes(p)), ['knack: META-INF/knack/typings/knack.d.ts: missing from the jar (its source is suite/knack/typings/knack.d.ts)']);
  assert.deepStrictEqual(s.checkModJar(modJar(KNACK_MOD), KNACK_MOD, { props, shipped: new Map() }), base, 'an empty map adds nothing');
});

// B-155: the version-range mutant's [0.2,) stopped biting when Stint reached 0.2.0 (B-149). Its range is now worked
// out from the workspace's Stint, and no range mutant may be one the current versions satisfy.
test('no version-range mutant is satisfied by the workspace\'s versions, now or after a release', () => {
  const ranged = s.MUTANTS.filter((m) => /does not satisfy/.test(m.expect.source));
  assert.ok(ranged.length >= 1, 'there is a version-range mutant to check');
  const versions = s.workspaceVersions(path.join(__dirname, '..', 'suite'));
  for (const id of s.SUITE_MODS.map((m) => m.id)) assert.ok(s.parseVersion(versions[id]), `the workspace's ${id} has a readable version (${versions[id]})`);
  assert.deepStrictEqual(s.staleRangeMutants(s.MUTANTS, versions), []);
  // after any release of Stint, a pre-release included
  for (const stint of ['0.3.0', '0.3.0-pre', '0.10.4', '1.0.0']) assert.deepStrictEqual(s.staleRangeMutants(s.MUTANTS, { ...versions, stint }), [], `Stint ${stint}`);
  assert.strictEqual(s.rangeAbove('0.2.0'), '[0.3,)');
  assert.strictEqual(s.rangeAbove('0.10.0'), '[0.11,)');
  assert.strictEqual(s.rangeAbove('1.0.0-pre'), '[1.1,)');
  assert.throws(() => s.rangeAbove('abc'), /can't be read/);
  assert.throws(() => s.rangeAbove(undefined), /none found/);
});

test('control: the check catches a fixed range the workspace has caught up with', () => {
  // the mutant as it was before B-155, against Stint 0.2.0: the fault itself
  const old = { rule: 'old', expect: /does not satisfy/, replace: ['templates/x', 'a', 'modId="stint"\ntype="required"\nversionRange="[0.2,)"'] };
  const lines = s.staleRangeMutants([old], { stint: '0.2.0' });
  assert.strictEqual(lines.length, 1);
  assert.match(lines[0], /^mutant "old": the workspace's stint 0\.2\.0 satisfies \[0\.2,\), so the mutant can't bite$/);
  assert.deepStrictEqual(s.staleRangeMutants([old], { stint: '0.1.0' }), [], 'while Stint was 0.1.0 it bit');
  // a range mutant that sets no range, or names a mod with no version, is reported, never passed
  assert.match(s.staleRangeMutants([{ rule: 'none', expect: /does not satisfy/, add: [] }], {})[0], /sets no required versionRange/);
  assert.match(s.staleRangeMutants([old], {})[0], /can't be read/);
  // a mutant that is not a range mutant is not looked at
  assert.deepStrictEqual(s.staleRangeMutants([{ ...old, expect: /declares a dependency/ }], { stint: '0.2.0' }), []);
});

test('makeMutantCopy leaves the spike and build output out, and applies each breach', () => {
  const root = tempDir('suite-copy-test-');
  try {
    const src = path.join(root, 'suite');
    fs.mkdirSync(src, { recursive: true });
    fs.writeFileSync(path.join(src, 'settings.gradle'), `include ${s.SUITE_MODS.map((m) => `'${m.id}'`).join(', ')}\n`);
    // Every mod in the build (B-144: the fixture held only the first three, so Stint's api package mutant, B-142,
    // found nothing to drop and the test failed while the mutant run passed).
    for (const id of s.SUITE_MODS.map((m) => m.id)) {
      fs.mkdirSync(path.join(src, id, 'src', 'main', 'java', 'dev', 'acemagex', id, 'api'), { recursive: true });
      fs.writeFileSync(path.join(src, id, 'src', 'main', 'java', 'dev', 'acemagex', id, 'api', 'package-info.java'), `package dev.acemagex.${id}.api;\n`);
      fs.mkdirSync(path.join(src, id, 'src', 'main', 'templates', 'META-INF'), { recursive: true });
      fs.writeFileSync(path.join(src, id, 'src', 'main', 'templates', 'META-INF', 'neoforge.mods.toml'), 'modLoader="javafml"\nlicense="${mod_license}"\n');
      // B-155: each mod's version, which the version-range mutant's range is worked out from (Stint 0.2.0 here).
      fs.writeFileSync(path.join(src, id, 'gradle.properties'), `mod_id=${id}\nmod_version=${id === 'stint' ? '0.2.0' : '0.1.0'}\n`);
      fs.mkdirSync(path.join(src, id, 'build', 'libs'), { recursive: true });
    }
    // the files the rule 5 mutants edit (B-114), each holding its target text once
    const mixins = path.join(src, 'qualia', 'src', 'main', 'java', 'dev', 'acemagex', 'qualia', 'client', 'mixin');
    fs.mkdirSync(mixins, { recursive: true });
    fs.writeFileSync(path.join(mixins, 'LevelRendererMixin.java'), 'class A { String t = "Lnet/minecraft/world/entity/Entity;getTeamColor()I"; }' + String.fromCharCode(10));
    fs.writeFileSync(path.join(mixins, 'MinecraftMixin.java'), 'class B { String m = "shouldEntityAppearGlowing"; }' + String.fromCharCode(10));
    const wicket = path.join(src, 'wicket', 'src', 'main', 'java', 'dev', 'acemagex', 'wicket', 'client', 'door', 'mixin');
    fs.mkdirSync(wicket, { recursive: true });
    fs.writeFileSync(path.join(wicket, 'TagCollectorMixin.java'), 'class C { String t = "Lnet/neoforged/bus/api/IEventBus;post(Lnet/neoforged/bus/api/Event;)Lnet/neoforged/bus/api/Event;"; }' + String.fromCharCode(10));
    const api = path.join(src, 'qualia', 'src', 'main', 'java', 'dev', 'acemagex', 'qualia', 'api');
    fs.mkdirSync(api, { recursive: true });
    fs.writeFileSync(path.join(api, 'Shape.java'), 'interface C { String k = "qualia.shape.range"; }' + String.fromCharCode(10));
    // and those that Cotter's breaches edit (tools/suite-patches.js), each with every text that one of them looks for
    const looked = new Map();
    for (const x of s.MUTANTS.filter((y) => y.mod === 'cotter' && y.replace)) looked.set(x.replace[0], [...(looked.get(x.replace[0]) || []), x.replace[1]]);
    assert.ok(looked.size >= 5);
    for (const [rel, texts] of looked) {
      const f = path.join(src, 'cotter', 'src', 'main', ...(/^(templates|resources)\//.test(rel) ? [] : ['java']), ...rel.split('/'));
      fs.mkdirSync(path.dirname(f), { recursive: true });
      fs.writeFileSync(f, `${texts.join('\n')}\n`);
    }
    // and Cantrip's entry for Photon, which one breach takes out
    fs.appendFileSync(path.join(src, 'cantrip', 'src', 'main', 'templates', 'META-INF', 'neoforge.mods.toml'), 'modId="photon"\n');
    fs.mkdirSync(path.join(src, 'spike', 'src'), { recursive: true });
    fs.mkdirSync(path.join(src, '.gradle'), { recursive: true });
    // a Java package named run (Knack's) is source; a mod's top-level run folder is Gradle's output (B-124)
    const runPkg = path.join(src, 'knack', 'src', 'main', 'java', 'dev', 'acemagex', 'knack', 'run');
    fs.mkdirSync(runPkg, { recursive: true });
    fs.writeFileSync(path.join(runPkg, 'KnackState.java'), 'class S {}' + String.fromCharCode(10));
    fs.mkdirSync(path.join(src, 'knack', 'run'), { recursive: true });
    const dst = path.join(root, 'copy');
    s.makeMutantCopy(src, dst);
    assert.ok(!fs.existsSync(path.join(dst, 'spike')));
    assert.ok(!fs.existsSync(path.join(dst, '.gradle')));
    assert.ok(!fs.existsSync(path.join(dst, 'heddle', 'build')));
    assert.ok(fs.existsSync(path.join(dst, 'knack', 'src', 'main', 'java', 'dev', 'acemagex', 'knack', 'run', 'KnackState.java')), 'a package named run is copied');
    assert.ok(!fs.existsSync(path.join(dst, 'knack', 'run')), 'a mod\'s run folder is not');
    assert.ok(!fs.existsSync(path.join(dst, 'qualia', 'src', 'main', 'java', 'dev', 'acemagex', 'qualia', 'api', 'package-info.java')));
    assert.ok(fs.existsSync(path.join(dst, 'qualia', 'src', 'main', 'java', 'com', 'example', 'stray', 'Stray.java')));
    assert.match(fs.readFileSync(path.join(dst, 'heddle', 'src', 'main', 'templates', 'META-INF', 'neoforge.mods.toml'), 'utf8'), /modId="qualia"/);
    assert.match(fs.readFileSync(path.join(dst, 'qualia', 'src', 'main', 'java', 'dev', 'acemagex', 'qualia', 'client', 'mixin', 'LevelRendererMixin.java'), 'utf8'), /getTeamColour\(\)I/);
    assert.ok(fs.existsSync(path.join(src, 'qualia', 'src', 'main', 'java', 'dev', 'acemagex', 'qualia', 'api', 'package-info.java')), 'the source is untouched');
    // B-144: the stand-in mod is added and included, its version-range breach applied in its template; the stray
    // folder of the layout mutant is there; and the source has neither.
    assert.ok(fs.existsSync(path.join(dst, 'stintuser', 'src', 'main', 'java', 'dev', 'acemagex', 'stintuser', 'StintUser.java')));
    assert.match(fs.readFileSync(path.join(dst, 'settings.gradle'), 'utf8'), /include 'stintuser'/);
    assert.match(fs.readFileSync(path.join(dst, 'stintuser', 'src', 'main', 'templates', 'META-INF', 'neoforge.mods.toml'), 'utf8'), /modId="stint"\ntype="required"\nversionRange="\[0\.3,\)"/, 'the range is the next minor above the copy\'s Stint 0.2.0 (B-155)');
    assert.doesNotMatch(fs.readFileSync(path.join(dst, 'cantrip', 'src', 'main', 'templates', 'META-INF', 'neoforge.mods.toml'), 'utf8'), /photon/);
    assert.ok(fs.existsSync(path.join(dst, 'strayfolder', 'gradle.properties')));
    assert.ok(!fs.existsSync(path.join(src, 'stintuser')) && !fs.existsSync(path.join(src, 'strayfolder')));
    assert.doesNotMatch(fs.readFileSync(path.join(src, 'settings.gradle'), 'utf8'), /stintuser/);
  } finally {
    fs.rmSync(root, { recursive: true, force: true });
  }
});

// A copy of suite/ must build as suite/ does. Effluvia's tests read the recorded gas traces in prototypes/; without them
// in the copy, Gradle refused the task and every mod's world faults stopped before a row ran (2026-12-23). The paths come
// from the build files themselves, so the next mod that reads something outside suite/ is held to it too.
test('copySuite brings along everything the build files read outside suite/', () => {
  const root = path.join(__dirname, '..');
  const suite = path.join(root, 'suite');
  const files = [path.join(suite, 'build.gradle'), path.join(suite, 'settings.gradle'), ...s.SUITE_MODS.map((m) => path.join(suite, m.id, 'build.gradle'))];
  const outside = files.filter((f) => fs.existsSync(f)).flatMap((f) => [...fs.readFileSync(f, 'utf8').matchAll(/['"]\.\.\/([^'"]+)['"]/g)].map((m) => m[1]));
  assert.ok(outside.includes('prototypes/gases/traces/data'), 'the search finds the one path known to be there');
  const base = tempDir('suite-copy-test-');
  try {
    s.copySuite(suite, path.join(base, 'suite'));
    for (const rel of outside) {
      assert.ok(fs.existsSync(path.join(base, rel)), `${rel} is not beside the copy: add it to BESIDE_SUITE in tools/suite.js`);
      assert.deepStrictEqual(fs.readdirSync(path.join(base, rel)).sort(), fs.readdirSync(path.join(root, rel)).sort(), rel);
    }
  } finally {
    fs.rmSync(base, { recursive: true, force: true });
  }
});

test('copySuite refuses a copy straight in the temp folder, and leaves a missing folder to the test that reads it', () => {
  const root = tempDir('suite-copy-test-');
  try {
    const src = path.join(root, 'from', 'suite');
    fs.mkdirSync(src, { recursive: true });
    fs.writeFileSync(path.join(src, 'settings.gradle'), '');
    const loose = path.join(tempRoot(), `${path.basename(root)}-loose`);
    assert.throws(() => s.copySuite(src, loose), /folder of its own/);
    assert.ok(!fs.existsSync(loose), 'nothing is copied');
    s.copySuite(src, path.join(root, 'to', 'suite'));
    assert.deepStrictEqual(fs.readdirSync(path.join(root, 'to')), ['suite']);
  } finally {
    fs.rmSync(root, { recursive: true, force: true });
  }
});

test('parseArgs: the commands, --java, --bare only for server', () => {
  assert.deepStrictEqual(s.parseArgs(['check', '--java', 'C:/jdk']), { command: 'check', java: 'C:/jdk' });
  assert.deepStrictEqual(s.parseArgs(['server', '--bare']), { command: 'server', bare: true });
  assert.throws(() => s.parseArgs(['check', '--bare']), /unknown option/);
  // B-208: the staves' folder and limits, whole numbers from 1, and only for staves
  assert.deepStrictEqual(s.parseArgs(['staves', '--data', 'C:/d', '--count', '50', '--held', '40']), { command: 'staves', data: 'C:/d', count: 50, held: 40 });
  for (const bad of ['0', '-1', '2.5', 'many']) assert.throws(() => s.parseArgs(['staves', '--damage', bad]), /takes a whole number from 1/);
  assert.throws(() => s.parseArgs(['staves', '--speed', '3']), /unknown option/);
  assert.throws(() => s.parseArgs(['build', '--count', '3']), /unknown option/);
  assert.throws(() => s.parseArgs(['deploy']), /usage/);
});

test('sourceTree: suite/ without suite/spike/ and build output, equal once committed', () => {
  const root = tempDir('suite-stamp-test-');
  const g = (...args) => {
    const r = spawnSync('git', ['-C', root, '-c', 'user.name=t', '-c', 'user.email=t@t', ...args], { encoding: 'utf8' });
    if (r.status !== 0) throw new Error(`git ${args.join(' ')}: ${r.stderr}`);
    return r.stdout.trim();
  };
  const put = (rel, text) => {
    fs.mkdirSync(path.dirname(path.join(root, rel)), { recursive: true });
    fs.writeFileSync(path.join(root, rel), text);
  };
  try {
    g('init', '-q');
    put('other.txt', 'x');
    g('add', '-A');
    g('commit', '-q', '-m', 'before the suite');
    assert.strictEqual(s.sourceTree(root, 'HEAD'), null, 'a commit without suite/ has no stamp');
    put('.gitignore', 'suite/*/build/\n');
    put('suite/settings.gradle', "include 'heddle'\n");
    put('suite/heddle/src/A.java', 'class A {}\n');
    put('suite/heddle/build/libs/heddle-0.1.0.jar', 'jar');
    put('suite/spike/B.java', 'class B {}\n');
    const before = s.sourceTree(root);
    assert.strictEqual(g('status', '--porcelain', '--', 'suite').split('\n').length, 1, 'the real index must stay untouched');
    g('add', '-A');
    g('commit', '-q', '-m', 'the suite');
    assert.strictEqual(s.sourceTree(root, 'HEAD'), before);
    assert.notStrictEqual(before, g('rev-parse', 'HEAD:suite'), 'the spike is left out of the stamp');
    put('suite/spike/B.java', 'class B { int y; }\n');
    put('other.txt', 'changed');
    assert.strictEqual(s.sourceTree(root), before, 'the spike and files outside suite/ do not count');
    put('suite/heddle/src/A.java', 'class A { int x; }\n');
    assert.notStrictEqual(s.sourceTree(root), before);
  } finally {
    fs.rmSync(root, { recursive: true, force: true });
  }
});

test('check --no-build takes the jars as built, and refuses missing, stale and unstamped ones', () => {
  assert.strictEqual(s.parseArgs(['check', '--no-build']).noBuild, true);
  assert.strictEqual(s.parseArgs(['check']).noBuild, undefined);
  assert.throws(() => s.parseArgs(['build', '--no-build']), /unknown option --no-build/);
  assert.throws(() => s.parseArgs(['check', '--no-build', '--java', 'x']), /--java/);
  const dir = tempDir('suite-built-');
  try {
    fs.mkdirSync(path.join(dir, 'heddle', 'build', 'libs'), { recursive: true });
    fs.writeFileSync(path.join(dir, 'heddle', 'gradle.properties'), 'mod_version=0.1.0\n');
    const file = path.join(dir, 'heddle', 'build', 'libs', 'heddle-0.1.0.jar');
    assert.throws(() => s.asBuilt(dir, 'abc', [HEDDLE]), /heddle-0\.1\.0\.jar is not built/);
    fs.writeFileSync(file, modJar(HEDDLE, { stamp: 'old' }));
    assert.throws(() => s.asBuilt(dir, 'abc', [HEDDLE]), /heddle-0\.1\.0\.jar was built from suite\/ tree old, and it is abc now/);
    assert.throws(() => s.asBuilt(dir, null, [HEDDLE]), /no source stamp/);
    fs.writeFileSync(file, modJar(HEDDLE, { stamp: 'abc' }));
    assert.deepStrictEqual(s.asBuilt(dir, 'abc', [HEDDLE]).jars.map((j) => [j.mod.id, j.file, j.props.mod_version]), [['heddle', file, '0.1.0']]);
  } finally {
    fs.rmSync(dir, { recursive: true, force: true });
  }
});

test('a patch config: exactly one of the package, with every patch under "mixins", and none may go missing', () => {
  const { configProblems, patchPackage } = require('./suite-patches.js');
  assert.strictEqual(patchPackage('dev/acemagex', { id: 'qualia' }), null, 'no mark, no patches');
  const pkg = patchPackage('dev/acemagex', { id: 'x', patches: { mod: 'create' } });
  assert.strictEqual(pkg, 'dev/acemagex/x/patch/');
  const good = { required: true, package: 'dev.acemagex.x.patch', mixins: ['A', 'B'], injectors: { defaultRequire: 1 } };
  const of = (...configs) => configProblems(configs.map((c, i) => [`${i}.mixins.json`, typeof c === 'string' ? c : JSON.stringify(c)]), pkg, ['A', 'B']);
  assert.deepStrictEqual(of(good), []);
  assert.deepStrictEqual(of(good, { package: 'dev.acemagex.x.client.mixin', client: ['C'] }, '{ no json', 'null'), [], 'another package has the old rules');
  assert.match(of()[0], /^no mixin config: 0 mixin configs with the package dev\.acemagex\.x\.patch/);
  assert.match(of(good, good)[0], /^0\.mixins\.json, 1\.mixins\.json: 2 mixin configs/);
  const bad = (change, re) => { const p = of({ ...good, ...change }); assert.ok(p.length === 1 && re.test(p[0]), `${re}: ${p.join(' | ')}`); };
  bad({ required: undefined }, /"required" is not true/);
  bad({ injectors: undefined }, /"injectors\.defaultRequire" is not 1 or more/);
  bad({ plugin: 'p.P' }, /names a plugin/);
  bad({ server: ['A'] }, /lists A under "server"/);
  bad({ mixins: ['A'] }, /does not list the patch B/);
  bad({ mixins: ['A', 'B', 'C'] }, /lists C, which is no patch/);
});

test('the calls of a method are read from its code, past every kind of instruction', () => {
  const { parseClass } = require('./mixin-targets.js');
  // a class file by hand: void m() { switch (0) { case 0: } switch (0) { case 7: } this.go(); }
  const u1 = (...b) => Buffer.from(b), u2 = (n) => u1(n >> 8, n & 255), u4 = (n) => { const b = Buffer.alloc(4); b.writeInt32BE(n); return b; };
  const utf = (t) => Buffer.concat([u1(1), u2(t.length), Buffer.from(t)]);
  const pool = [utf('a/B'), Buffer.concat([u1(7), u2(1)]), utf('go'), utf('()V'), Buffer.concat([u1(12), u2(3), u2(4)]), Buffer.concat([u1(10), u2(2), u2(5)]), utf('Code'), utf('m')];
  const code = Buffer.concat([
    u1(0x03), u1(0xaa), u1(0, 0), u4(20), u4(0), u4(0), u4(20),           // iconst_0, tableswitch at 1, padded to 4
    u1(0x03), u1(0xab), u1(0, 0), u4(20), u4(1), u4(7), u4(20),           // iconst_0, lookupswitch at 21, padded to 24
    u1(0xc4, 0x84), u2(1), u2(1), u1(0x12, 0x01), u1(0x10, 0xb6),         // wide iinc, ldc, bipush of a number that is also an opcode
    u1(0x2a), u1(0xb6), u2(6), u1(0xb1),                                  // aload_0, invokevirtual, return
  ]);
  const attribute = Buffer.concat([u2(1), u2(1), u4(code.length), code, u2(0), u2(0)]);
  const file = Buffer.concat([u4(0xcafebabe | 0), u2(0), u2(65), u2(pool.length + 1), ...pool, u2(0), u2(2), u2(0), u2(0), u2(0),
    u2(1), u2(0), u2(8), u2(4), u2(1), u2(7), u4(attribute.length), attribute, u2(0)]);
  const c = parseClass(file);
  assert.deepStrictEqual(c.methods[0].calls(), [{ owner: 'a/B', name: 'go', descriptor: '()V', kind: 'method' }]);
  assert.deepStrictEqual([c.refs.length, c.classes, c.dynamic], [1, ['a/B'], false]);
});

test('a mixin may name a call of a library, if that library has it, and never go into one', () => {
  const { mixinTargetProblems, libraryClasses } = require('./mixin-targets.js');
  const u1 = (...b) => Buffer.from(b), u2 = (n) => u1(n >> 8, n & 255), u4 = (n) => { const b = Buffer.alloc(4); b.writeUInt32BE(n); return b; };
  // a mixin into the class `into`, whose one handler redirects the call `target` in its method go
  const mixin = (into, target) => {
    const pool = [], utf = (t) => { pool.push(Buffer.concat([u1(1), u2(t.length), Buffer.from(t)])); return u2(pool.length); };
    const cls = (t) => { const at = utf(t); pool.push(Buffer.concat([u1(7), at])); return u2(pool.length); };
    const text = (t) => Buffer.concat([u1(0x73), utf(t)]);
    const annotation = (type, values) => Buffer.concat([utf(type), u2(Object.keys(values).length), ...Object.entries(values).flatMap(([k, v]) => [utf(k), v])]);
    const attribute = (a) => { const body = Buffer.concat([u2(1), a]); return Buffer.concat([u2(1), utf('RuntimeInvisibleAnnotations'), u4(body.length), body]); };
    const at = Buffer.concat([u1(0x40), annotation('Lorg/spongepowered/asm/mixin/injection/At;', { value: text('INVOKE'), target: text(target) })]);
    const handler = attribute(annotation('Lorg/spongepowered/asm/mixin/injection/Redirect;', { method: text('go'), at }));
    const on = attribute(annotation('Lorg/spongepowered/asm/mixin/Mixin;', { targets: text(into) }));
    const self = cls('a/M'), method = Buffer.concat([u2(0), utf('x$held'), utf('()V'), handler]);
    return Buffer.concat([u4(0xcafebabe), u2(0), u2(65), u2(pool.length + 1), ...pool, u2(0), self, u2(0), u2(0), u2(0), u2(1), method, on]);
  };
  const lookup = (...classes) => (name) => classes.find((c) => c.name === name) || null;
  const has = (name, method, interfaces = []) => ({ name, superName: null, interfaces, fields: [], methods: [{ name: method, descriptor: '()V' }] });
  const game = lookup(has('the/Game', 'go')), bus = lookup(has('lib/Bus', 'own', ['lib/Poster']), has('lib/Poster', 'post'));
  const of = (into, target, libraries) => mixinTargetProblems('a/M.class', mixin(into, target), game, libraries);
  assert.deepStrictEqual(of('the/Game', 'Llib/Bus;own()V', bus), [], 'the library has it');
  assert.deepStrictEqual(of('the/Game', 'Llib/Bus;post()V', bus), [], 'an interface of its class has it');
  assert.match(of('the/Game', 'Llib/Bus;posted()V', bus)[0], /names a method that lib.Bus and its super classes do not have/);
  assert.match(of('the/Game', 'Llib/Buz;post()V', bus)[0], /names lib.Buz, which is not a class of the game or of a library/);
  assert.match(of('the/Game', 'Llib/Bus;post()V')[0], /names lib.Bus, which is not a class of the game or of a library/, 'without the library it is no pass');
  assert.match(of('lib/Bus', 'Lthe/Game;go()V', bus)[0], /@Mixin names lib.Bus, which is not a class of the game/, 'no mixin goes into a library');
  const dir = tempDir('suite-libraries-');
  try {
    assert.strictEqual(libraryClasses(dir)('lib/Bus'), null, 'a build that laid none there');
  } finally {
    fs.rmSync(dir, { recursive: true, force: true });
  }
});

test('the game jar for mixin targets: the merged one, else the one a CI build makes, never sources or resources', () => {
  const { findMergedJar } = require('./mixin-targets.js');
  const dir = tempDir('suite-merged-');
  try {
    assert.strictEqual(findMergedJar(dir), null);
    const at = path.join(dir, 'heddle', 'build', 'moddev', 'artifacts');
    fs.mkdirSync(at, { recursive: true });
    for (const n of ['neoforge-21.1.265-client-extra-aka-minecraft-resources.jar', 'neoforge-21.1.265-sources.jar']) fs.writeFileSync(path.join(at, n), '');
    assert.strictEqual(findMergedJar(dir), null);
    fs.writeFileSync(path.join(at, 'neoforge-21.1.265.jar'), '');
    assert.strictEqual(findMergedJar(dir), path.join(at, 'neoforge-21.1.265.jar'));
    fs.writeFileSync(path.join(at, 'neoforge-21.1.265-merged.jar'), '');
    assert.strictEqual(findMergedJar(dir), path.join(at, 'neoforge-21.1.265-merged.jar'));
  } finally {
    fs.rmSync(dir, { recursive: true, force: true });
  }
});

test('testpack suiteJarEntry refuses a missing jar, a ref without suite/ and a stale stamp', () => {
  const dir = tempDir('suite-pack-');
  try {
    assert.throws(() => suiteJarEntry('heddle-0.1.0.jar', 'HEAD', dir), /not in/);
    fs.writeFileSync(path.join(dir, 'heddle-0.1.0.jar'), modJar(HEDDLE, { stamp: 'abc' }));
    // Git's empty tree, which it knows without storing it: a ref with no suite/, whatever the history holds.
    const EMPTY_TREE = '4b825dc642cb6eb9a060e54bf8d69288fbee4904';
    assert.throws(() => suiteJarEntry('heddle-0.1.0.jar', EMPTY_TREE, dir), /has no suite\/ build/);
    const want = s.sourceTree(path.join(__dirname, '..'), 'HEAD');
    if (want) {
      assert.throws(() => suiteJarEntry('heddle-0.1.0.jar', 'HEAD', dir), /was built from suite\/ tree abc/);
      fs.writeFileSync(path.join(dir, 'heddle-0.1.0.jar'), modJar(HEDDLE, { stamp: want }));
      const e = suiteJarEntry('heddle-0.1.0.jar', 'HEAD', dir);
      assert.deepStrictEqual({ path: e.path, name: e.name }, { path: 'mods/heddle-0.1.0.jar', name: 'Heddle' });
    }
  } finally {
    fs.rmSync(dir, { recursive: true, force: true });
  }
});

console.log(`${passed} tests passed${process.exitCode ? ', some failed' : ''}`);
