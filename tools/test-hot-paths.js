// Tests tools/hot-paths.js and tools/class-code.js on small classes written here byte by byte, so it needs no JDK and no
// mod. Each thing the tool must find has a neighbour it must not find. Run with: node tools/test-hot-paths.js
'use strict';
const assert = require('assert');
const fs = require('fs');
const { tempDirTillExit } = require('./temp.js');
const path = require('path');
const { spawnSync } = require('child_process');
const { parse, parseHead } = require('./class-code.js');
const { analyse, functionEntries, openJar, addHeads, run, targetFreq, callbackFreq } = require('./hot-paths.js');

// ---- a class file writer, just enough for these tests
const u1 = (n) => Buffer.from([n & 255]), u2 = (n) => Buffer.from([(n >> 8) & 255, n & 255]), u4 = (n) => { const b = Buffer.alloc(4); b.writeUInt32BE(n >>> 0); return b; };
/** def: { name, extends, implements, annotations: [[type, {key: value}]], methods: [{ name, desc, annotations, code: (c) => [...bytes], catches: [[from, to, handler]] }] } */
function classFile(def) {
  const pool = [], index = new Map(), bootstraps = [];
  const put = (k, buf, wide) => { if (index.has(k)) return index.get(k); pool.push(buf); const i = pool.length; index.set(k, i); if (wide) pool.push(null); return i; };
  const utf = (s) => put(`u${s}`, Buffer.concat([u1(1), u2(Buffer.byteLength(s)), Buffer.from(s)]));
  const cls = (s) => { const n = utf(s); return put(`c${s}`, Buffer.concat([u1(7), u2(n)])); };
  const nt = (n, d) => { const a = utf(n), b = utf(d); return put(`n${n}|${d}`, Buffer.concat([u1(12), u2(a), u2(b)])); };
  const ref = (tag, o, n, d) => { const a = cls(o), b = nt(n, d); return put(`${tag}${o}|${n}|${d}`, Buffer.concat([u1(tag), u2(a), u2(b)])); };
  const c = {
    call: (o, n, d, op = 0xb8) => [op, ...u2(ref(op === 0xb9 ? 11 : 10, o, n, d)), ...(op === 0xb9 ? [1, 0] : [])],
    get: (o, n, d) => [0xb2, ...u2(ref(9, o, n, d))],
    make: (t) => [0xbb, ...u2(cls(t))],
    classOf: (t) => [0x13, ...u2(cls(t))],
    lambda: (iface, name, o, n, d) => {
      const h = ref(10, o, n, d), handle = put(`h${h}`, Buffer.concat([u1(15), u1(6), u2(h)]));
      const meta = ref(10, 'java/lang/invoke/LambdaMetafactory', 'metafactory', '()V'), mh = put(`h${meta}`, Buffer.concat([u1(15), u1(6), u2(meta)]));
      bootstraps.push([mh, [handle]]);
      const k = nt(name, `()L${iface};`);
      return [0xba, ...u2(put(`i${bootstraps.length}`, Buffer.concat([u1(18), u2(bootstraps.length - 1), u2(k)]))), 0, 0];
    },
    back: (n) => [0xa7, ...u2(-n)], // goto, n bytes back
  };
  const value = (v) => {
    if (Array.isArray(v)) return Buffer.concat([Buffer.from('['), u2(v.length), ...v.map(value)]);
    if (v && v.type) return Buffer.concat([Buffer.from('c'), u2(utf(`L${v.type};`))]);
    return Buffer.concat([Buffer.from('s'), u2(utf(v))]);
  };
  const notes = (list = []) => {
    if (!list.length) return [];
    const body = Buffer.concat([u2(list.length), ...list.map(([t, vals]) => Buffer.concat([u2(utf(`L${t};`)), u2(Object.keys(vals).length), ...Object.entries(vals).map(([k, v]) => Buffer.concat([u2(utf(k)), value(v)]))]))]);
    return [Buffer.concat([u2(utf('RuntimeVisibleAnnotations')), u4(body.length), body])];
  };
  const methods = def.methods.map((m) => {
    const attrs = notes(m.annotations);
    if (m.code) {
      const code = Buffer.from(m.code(c).flat()), catches = m.catches || [];
      const body = Buffer.concat([u2(9), u2(9), u4(code.length), code, u2(catches.length), ...catches.map(([a, b, h]) => Buffer.concat([u2(a), u2(b), u2(h), u2(cls('java/lang/Exception'))])), u2(0)]);
      attrs.push(Buffer.concat([u2(utf('Code')), u4(body.length), body]));
    }
    return Buffer.concat([u2(9), u2(utf(m.name)), u2(utf(m.desc)), u2(attrs.length), ...attrs]);
  });
  const attrs = notes(def.annotations);
  if (bootstraps.length) { const body = Buffer.concat([u2(bootstraps.length), ...bootstraps.map(([h, a]) => Buffer.concat([u2(h), u2(a.length), ...a.map(u2)]))]); attrs.push(Buffer.concat([u2(utf('BootstrapMethods')), u4(body.length), body])); }
  const self = cls(def.name), sup = cls(def.extends || 'java/lang/Object'), faces = (def.implements || []).map(cls);
  return Buffer.concat([u4(0xcafebabe), u2(0), u2(65), u2(pool.length + 1), ...pool.filter(Boolean), u2(1), u2(self), u2(sup), u2(faces.length), ...faces.map(u2), u2(0), u2(methods.length), ...methods, u2(attrs.length), ...attrs]);
}
/** A zip with stored entries. */
function zip(files) {
  const locals = [], central = [];
  let offset = 0;
  for (const [name, data] of files) {
    const n = Buffer.from(name), l = Buffer.alloc(30), h = Buffer.alloc(46);
    l.writeUInt32LE(0x04034b50, 0); l.writeUInt32LE(data.length, 18); l.writeUInt32LE(data.length, 22); l.writeUInt16LE(n.length, 26);
    h.writeUInt32LE(0x02014b50, 0); h.writeUInt32LE(data.length, 20); h.writeUInt32LE(data.length, 24); h.writeUInt16LE(n.length, 28); h.writeUInt32LE(offset, 42);
    locals.push(l, n, data); central.push(h, n);
    offset += 30 + n.length + data.length;
  }
  const dir = Buffer.concat(central), end = Buffer.alloc(22);
  end.writeUInt32LE(0x06054b50, 0); end.writeUInt16LE(files.length, 8); end.writeUInt16LE(files.length, 10); end.writeUInt32LE(dir.length, 12); end.writeUInt32LE(offset, 16);
  return Buffer.concat([...locals, dir, end]);
}

const RET = [0xb1], LEVEL = 'net/minecraft/world/level/Level', SUB = 'net/neoforged/bus/api/SubscribeEvent', MIXIN = 'org/spongepowered/asm/mixin/Mixin', INJECT = 'org/spongepowered/asm/mixin/injection/Inject';
const TICK = '(Lnet/neoforged/neoforge/event/tick/ServerTickEvent$Post;)V', LOGIN = '(Lnet/neoforged/neoforge/event/entity/player/PlayerEvent$PlayerLoggedInEvent;)V';
const scan = (c) => c.call(LEVEL, 'getEntitiesOfClass', '()V');
const look = (c) => c.call(LEVEL, 'getBlockState', '()V');
const heads = (...defs) => { const h = new Map(); const p = []; addHeads(h, defs.map(classFile), p, 'test'); assert.deepStrictEqual(p, []); return h; };
const search = (defs, { mixins = [], game = [] } = {}) => analyse([{ label: '', classes: defs.map(classFile), mixins: new Set(mixins) }], heads(...defs, ...game), new Map());
const kinds = (e) => e.hits.map((h) => h.kind);

let done = 0;
const test = (name, fn) => { try { fn(); done++; } catch (err) { console.error(`FAIL ${name}\n${err.stack}`); process.exitCode = 1; } };

test('a listener on a tick event is found, one on a login event is not', () => {
  const r = search([{ name: 'm/A', methods: [
    { name: 'onTick', desc: TICK, annotations: [[SUB, {}]], code: (c) => [scan(c), RET] },
    { name: 'onLogin', desc: LOGIN, annotations: [[SUB, {}]], code: (c) => [scan(c), RET] },
    { name: 'unused', desc: TICK, code: (c) => [scan(c), RET] }] }]);
  assert.deepStrictEqual(r.entries.map((e) => [e.at, e.what, e.freq]), [['m.A.onTick', 'event/tick/ServerTickEvent'.replace(/^.*\//, ''), 'tick']]);
  assert.deepStrictEqual(kinds(r.entries[0]), ['scan for creatures']);
});

test('a listener handed over as a method reference is found', () => {
  const r = search([{ name: 'm/A', methods: [
    { name: 'setup', desc: '()V', code: (c) => [c.lambda('java/util/function/Consumer', 'accept', 'm/A', 'onTick', TICK), c.call('net/neoforged/bus/api/IEventBus', 'addListener', '()V'), RET] },
    { name: 'onTick', desc: TICK, code: (c) => [scan(c), RET] }] }]);
  assert.deepStrictEqual(r.entries.map((e) => e.at), ['m.A.onTick']);
});

test('a callback of another library is found by its event, and a reload callback is not', () => {
  const def = (field) => [{ name: 'm/A', methods: [
    { name: 'setup', desc: '()V', code: (c) => [c.get('api/ServerTickEvents', field, 'Lapi/Event;'), c.lambda('api/Tick', 'run', 'm/A', 'go', '()V'), c.call('api/Event', 'register', '()V'), RET] },
    { name: 'go', desc: '()V', code: (c) => [scan(c), RET] }] }];
  assert.deepStrictEqual(search(def('END_SERVER_TICK')).entries.map((e) => [e.kind, e.what]), [['callback', 'ServerTickEvents.END_SERVER_TICK']]);
  const other = def('X');
  other[0].methods[0].code = (c) => [c.get('api/CommonLifecycleEvents', 'TAGS_LOADED', 'Lapi/Event;'), c.lambda('api/T', 'run', 'm/A', 'go', '()V'), c.call('api/Event', 'register', '()V'), RET];
  assert.strictEqual(search(other).entries.length, 0);
});

test('a mixin counts by where it sits, and says when no list names it', () => {
  const def = (method) => ({ name: 'm/mixin/M', annotations: [[MIXIN, { value: [{ type: 'net/minecraft/world/entity/Entity' }] }]], methods: [{ name: 'x', desc: '()V', annotations: [[INJECT, { method: [method] }]], code: (c) => [scan(c), RET] }] });
  const tick = search([def('baseTick()V')], { mixins: ['m/mixin/M'] });
  assert.deepStrictEqual(tick.entries.map((e) => [e.what, e.freq, e.listed]), [['Entity.baseTick', 'tickEach', true]]);
  assert.strictEqual(search([def('baseTick()V')]).entries[0].listed, false);
  const save = search([def('load')], { mixins: ['m/mixin/M'] });
  assert.deepStrictEqual([save.entries.length, save.aside], [0, ['Entity.load']]);
});

test('what the game calls by itself is found through several ancestors, and only on such classes', () => {
  const game = [{ name: 'net/minecraft/world/entity/Entity', methods: [] }, { name: 'net/minecraft/world/entity/Mob', extends: 'net/minecraft/world/entity/Entity', methods: [] }];
  const beast = (sup) => [{ name: 'm/Beast', extends: sup, methods: [{ name: 'tick', desc: '()V', code: (c) => [scan(c), RET] }] }];
  assert.deepStrictEqual(search(beast('net/minecraft/world/entity/Mob'), { game }).entries.map((e) => [e.what, e.freq]), [['Entity.tick', 'tickEach']]);
  assert.strictEqual(search(beast('java/lang/Object'), { game }).entries.length, 0);
});

test('a block entity ticker given as a lambda is found', () => {
  const r = search([{ name: 'm/B', methods: [
    { name: 'getTicker', desc: '()V', code: (c) => [c.lambda('net/minecraft/world/level/block/entity/BlockEntityTicker', 'tick', 'm/B', 'lambda$0', '()V'), RET] },
    { name: 'lambda$0', desc: '()V', code: (c) => [scan(c), RET] }] }]);
  assert.deepStrictEqual(r.entries.map((e) => [e.what, e.at]), [['BlockEntityTicker', 'm.B.lambda$0']]);
});

test('calls are followed, with the way, and loops passed on the way are counted', () => {
  const r = search([{ name: 'm/A', methods: [
    { name: 'onTick', desc: TICK, annotations: [[SUB, {}]], code: (c) => [c.call('m/A', 'inner', '()V'), c.back(3), RET] },
    { name: 'inner', desc: '()V', code: (c) => [look(c), c.back(3), look(c), RET] }] }]);
  const [h] = r.entries[0].hits;
  assert.deepStrictEqual([h.kind, h.loops, h.way, h.times], ['block looked up', 2, ['A.onTick', 'A.inner'], 2]);
});

test('an overriding class of the same jar is followed too', () => {
  const r = search([
    { name: 'm/Base', methods: [{ name: 'go', desc: '()V', code: () => [RET] }] },
    { name: 'm/Sub', extends: 'm/Base', methods: [{ name: 'go', desc: '()V', code: (c) => [scan(c), RET] }] },
    { name: 'm/A', methods: [{ name: 'onTick', desc: TICK, annotations: [[SUB, {}]], code: (c) => [c.call('m/Base', 'go', '()V', 0xb6), RET] }] }]);
  assert.deepStrictEqual(kinds(r.entries[0]), ['scan for creatures']);
});

test('work done every n ticks counts for less', () => {
  const def = (guard) => [{ name: 'm/A', methods: [{ name: 'onTick', desc: TICK, annotations: [[SUB, {}]], code: (c) => [guard ? [0x03, 0x04, 0x70, 0x9a, 0, 6] : [], scan(c), RET] }] }];
  const [a, b] = [search(def(false)).entries[0], search(def(true)).entries[0]];
  assert.deepStrictEqual([a.everyN, b.everyN], [false, true]);
  assert.ok(b.score < a.score / 4, `${b.score} against ${a.score}`);
});

test('what runs only when something fails is left out', () => {
  const file = (c) => c.call('java/nio/file/Files', 'exists', '()Z');
  const r = search([{ name: 'm/A', methods: [
    { name: 'onTick', desc: TICK, annotations: [[SUB, {}]], code: (c) => [look(c), RET, file(c), RET], catches: [[0, 3, 4]] },
    { name: 'onTick2', desc: TICK, annotations: [[SUB, {}]], code: (c) => [c.make('java/lang/IllegalStateException'), c.call('java/lang/String', 'format', '()V'), [0xbf]] }] }]);
  assert.deepStrictEqual(r.entries.find((e) => e.at === 'm.A.onTick').hits.map((h) => h.kind), ['block looked up']);
  assert.deepStrictEqual(r.entries.find((e) => e.at === 'm.A.onTick2').hits, []);
  // and the same call outside the catch is found
  const plain = search([{ name: 'm/A', methods: [{ name: 'onTick', desc: TICK, annotations: [[SUB, {}]], code: (c) => [file(c), RET] }] }]);
  assert.deepStrictEqual(kinds(plain.entries[0]), ['file']);
});

test('threads and timers are listed', () => {
  const r = search([{ name: 'm/T', extends: 'java/lang/Thread', methods: [] }, { name: 'm/A', methods: [{ name: 'x', desc: '()V', code: (c) => [c.make('java/util/Timer'), c.call('java/util/Timer', '<init>', '()V', 0xb7), RET] }] }], { game: [{ name: 'java/lang/Thread', methods: [] }] });
  assert.deepStrictEqual(r.threads.map((t) => [t.kind, t.at]), [['thread', 'm.T'], ['timer', 'm.A.x']]);
});

test('switches and wide instructions do not throw the reader off', () => {
  const code = (c) => [[0x03, 0xaa, 0, 0, ...u4(20), ...u4(0), ...u4(0), ...u4(0xb8)], [0x00, 0xc4, 0x15, 0, 0xb8, 0x57], look(c), RET];
  const m = parse(classFile({ name: 'm/S', methods: [{ name: 'x', desc: '()V', code }] })).methods[0];
  assert.deepStrictEqual(m.ins.map((i) => i.name), ['getBlockState']);
  assert.strictEqual(parseHead(classFile({ name: 'm/S', extends: 'm/P', implements: ['m/I'], methods: [] })).interfaces[0], 'm/I');
});

test('the lists of how often: neighbours fall on the right side', () => {
  assert.deepStrictEqual([targetFreq('net/minecraft/world/level/Level', 'getBlockState'), targetFreq('net/minecraft/client/renderer/LevelRenderer', 'renderLevel'), targetFreq('net/minecraft/client/renderer/LevelRenderer', 'close'), targetFreq('com/x/Machine', 'tickOnce'), targetFreq('com/x/Machine', 'open')], ['often', 'frame', null, 'tickEach', null]);
  assert.deepStrictEqual([callbackFreq('PlayerTickEvents.START'), callbackFreq('HudRenderCallback.EVENT'), callbackFreq('EntityRendererRegistry.INSTANCE'), callbackFreq('CommandRegistrationCallback.EVENT')], ['tickEach', 'frame', null, null]);
});

test('a folder of jars: nested jars are searched, counted once, and a broken class is reported', () => {
  const dir = tempDirTillExit('hot-paths-');
  const lib = zip([['l/L.class', classFile({ name: 'l/L', methods: [{ name: 'onTick', desc: TICK, annotations: [[SUB, {}]], code: (c) => [scan(c), RET] }] })]]);
  fs.writeFileSync(path.join(dir, 'a.jar'), zip([['META-INF/jarjar/lib.jar', lib], ['a.mixins.json', Buffer.from('{"package":"m.mixin","mixins":["M"]}')]]));
  fs.writeFileSync(path.join(dir, 'b.jar'), zip([['META-INF/jarjar/lib.jar', lib], ['b/Bad.class', Buffer.from('not a class file')]]));
  fs.writeFileSync(path.join(dir, 'c.jar.disabled'), zip([['x', Buffer.from('x')]]));
  const game = path.join(dir, 'game.zip');
  fs.writeFileSync(game, zip([['g/G.class', classFile({ name: 'g/G', methods: [] })]]));
  const r = run({ mods: dir, game });
  assert.deepStrictEqual(r.mods.map((m) => [m.file, m.entries.length, m.countedElsewhere]), [['a.jar', 1, []], ['b.jar', 0, ['lib.jar']]]);
  assert.strictEqual(r.problems.length, 1);
  assert.match(r.problems[0], /^b\.jar: the jar: not a class file/);
  assert.deepStrictEqual([...openJar(fs.readFileSync(path.join(dir, 'a.jar'))).units[0].mixins], ['m/mixin/M']);
  const cli = spawnSync(process.execPath, [path.join(__dirname, 'hot-paths.js'), '--mods', dir], { encoding: 'utf8' });
  assert.strictEqual(cli.status, 2, cli.stdout + cli.stderr);
  assert.match(cli.stdout, /NOT READ b\.jar/);
  assert.throws(() => run({ mods: tempDirTillExit('hot-paths-'), game }), /no jar in/);
});

test('a data pack: functions on the tick list and those put on the clock are found, others are not', () => {
  const f = (name, ...lines) => [name, Buffer.from(lines.join('\n'))];
  const { units } = openJar(zip([
    f('data/minecraft/tags/function/tick.json', '{"values":["a:every",{"id":"a:quiet","required":false}]}'),
    f('data/minecraft/tags/function/load.json', '{"values":["a:start"]}'),
    f('data/a/tags/function/tick.json', '{"values":["a:start"]}'),
    f('data/a/function/every.mcfunction', 'execute as @e[type=cow] run say hi'),
    f('data/a/function/quiet.mcfunction', '# kill @e'),
    f('data/a/function/start.mcfunction', 'function a:deep/slow', '# schedule function a:never 1t'),
    f('data/a/functions/deep/slow.mcfunction', 'execute as @e[nbt={A:{}}] run say x', 'schedule function a:deep/slow 2s'),
  ]));
  const got = functionEntries(units).map((e) => [e.at, e.what, e.hits.map((h) => h.kind).join(), e.everyN]);
  assert.deepStrictEqual(got, [['a:every', 'every tick', 'scan for creatures', false], ['a:quiet', 'every tick', '', false], ['a:deep/slow', 'every 40 ticks', 'every creature saved to be compared', true]]);
  const dir = tempDirTillExit('hot-paths-');
  fs.writeFileSync(path.join(dir, 'd.jar'), zip([f('data/a/function/x.mcfunction', 'kill @e', 'schedule function a:x 1t')]));
  assert.deepStrictEqual(run({ mods: dir, game: null }).mods[0].entries.map((e) => [e.at, e.score]), [['a:x', 65]]);
});

test('a jar with a notice against reading its code stays closed, and is named', () => {
  const dir = tempDirTillExit('hot-paths-');
  const code = ['l/L.class', classFile({ name: 'l/L', methods: [{ name: 'onTick', desc: TICK, annotations: [[SUB, {}]], code: (c) => [scan(c), RET] }] })];
  fs.writeFileSync(path.join(dir, 'shut.jar'), zip([code, ['META-INF/NOTICE-AI.txt', Buffer.from('no')]]));
  fs.writeFileSync(path.join(dir, 'open.jar'), zip([code, ['META-INF/NOTICE.txt', Buffer.from('thanks')]]));
  fs.writeFileSync(path.join(dir, 'licence.jar'), zip([code, ['license.txt', Buffer.from('This mod may not be altered, re-packaged, reverse-engineered, or sold.')]]));
  // the library licences speak of it too, to allow it; and a ban on something else is no ban on reading
  fs.writeFileSync(path.join(dir, 'lgpl.jar'), zip([code, ['LICENSE', Buffer.from('You may not sell it. You may modify it for yourself and do reverse engineering for debugging.')]]));
  // a mod of the list in closed-jars.js, one that only needs it, and a closed jar inside an open one
  const { CLOSED } = require('./closed-jars.js');
  const toml = (id, more = '') => ['META-INF/neoforge.mods.toml', Buffer.from(`[[mods]]\nmodId = "${id}"\n${more}`)];
  fs.writeFileSync(path.join(dir, 'listed.jar'), zip([code, toml(CLOSED[0].mod)]));
  fs.writeFileSync(path.join(dir, 'needs.jar'), zip([code, toml('needs', `[[dependencies.needs]]\nmodId = "${CLOSED[0].mod}"\n`), ['META-INF/jarjar/in.jar', zip([code, ['META-INF/NOTICE-AI.txt', Buffer.from('no')]])]]));
  const r = run({ mods: dir, game: null });
  assert.deepStrictEqual([r.files, r.notRead, r.mods.map((m) => m.file).sort(), r.mods.find((m) => m.file === 'needs.jar').classes], [6, ['licence.jar', 'listed.jar', 'shut.jar', 'needs.jar!in.jar'], ['lgpl.jar', 'needs.jar', 'open.jar'], 1]);
});

if (!process.exitCode) console.log(`test-hot-paths: ${done} tests passed`);
