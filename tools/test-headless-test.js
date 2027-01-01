// Tests for tools/headless-test.js, on made-up data: no server is started.
//   node tools/test-headless-test.js
const assert = require('assert');
const path = require('path');
const { tempDir, tempDirTillExit, tempRoot } = require('./temp.js');
const vm = require('vm');
// While standIn is set, a program that the tool starts is this one, and no process.
let standIn = null;
const cp = require('child_process');
const { spawn } = cp;
cp.spawn = (...args) => (standIn ? standIn(...args) : spawn(...args));
const h = require('./headless-test.js');

let passed = 0;
function test(name, fn) {
  try {
    fn();
    passed++;
  } catch (e) {
    console.error(`FAIL ${name}\n  ${e.message}`);
    process.exitCode = 1;
  }
}

const meta = (file, ids, deps = [], clientOnly = null) => ({ file, path: `/mods/${file}`, ids, deps, clientOnly, dataFiles: [] });
const dep = (owner, modId, side = 'BOTH', required = true) => ({ owner, modId, side, required });

test('parseArgs: defaults and values', () => {
  const o = h.parseArgs(['run', '--tier', 'light', '--timeout', '5', '--flat', '--scratch', 'x']);
  assert.strictEqual(o.command, 'run');
  assert.strictEqual(o.tier, 'light');
  assert.strictEqual(o.timeout, 5);
  assert.strictEqual(o.flat, true);
  assert.strictEqual(o.scratch, path.resolve('x'));
  assert.strictEqual(h.parseArgs(['mods']).tier, 'test');
  assert.throws(() => h.parseArgs(['run', '--tier', 'tiny']), /full, test or light/);
  assert.throws(() => h.parseArgs(['run', '--bogus']), /unknown option/);
  assert.throws(() => h.parseArgs(['run', '--timeout']), /needs a value/);
  assert.deepStrictEqual(h.parseArgs(['run', '--drop-mod', 'unium', '--drop-mod', 'c2me']).dropMods, ['unium', 'c2me']);
  assert.deepStrictEqual(h.parseArgs(['run']).dropMods, []);
  assert.throws(() => h.parseArgs(['run', '--drop-mod']), /needs a value/);
  assert.deepStrictEqual(h.parseArgs(['run', '--jvm-prop', 'unium.leadOnServer=false']).jvmProps, ['unium.leadOnServer=false']);
  assert.throws(() => h.parseArgs(['run', '--jvm-prop', 'x=1 -jar evil']), /expected name=value/);
  assert.throws(() => h.parseArgs(['run', '--jvm-prop', '-Xmx1G']), /expected name=value/);
});

test('parseArgs: the slots options (B-143)', () => {
  assert.strictEqual(h.parseArgs(['run', '--wait', '15']).wait, 15);
  assert.strictEqual(h.parseArgs(['run', '--no-wait']).noWait, true);
  assert.strictEqual(h.parseArgs(['run']).wait, undefined);
  assert.throws(() => h.parseArgs(['run', '--wait', '-1']), /--wait is a number of minutes/);
  assert.throws(() => h.parseArgs(['run', '--wait', '5', '--no-wait']), /give one/);
  assert.strictEqual(h.parseArgs(['slots', '--pack-slots', '2']).packSlots, 2);
  assert.throws(() => h.parseArgs(['run', '--pack-slots', '2']), /for the slots command/);
  // A bare run is small unless --memory says otherwise; a pack run keeps 6.
  const jarFile = path.join(tempRoot(), 'b143-parse-test.jar');
  require('fs').writeFileSync(jarFile, '');
  try {
    assert.strictEqual(h.parseArgs(['run', '--bare', '--extra-mod', jarFile]).memory, 1);
    assert.strictEqual(h.parseArgs(['run', '--bare', '--extra-mod', jarFile, '--memory', '3']).memory, 3);
    assert.strictEqual(h.parseArgs(['run']).memory, 6);
  } finally {
    require('fs').rmSync(jarFile, { force: true });
  }
});

test('the server is marked with its slot, so the memory rule tells it from an older copy\'s (B-143)', () => {
  const args = h.serverJavaArgs({ memory: 6, slot: { slot: 'pack-2' }, jvmProps: ['a=b'], scratch: '/s', serverDir: '/s/slots/pack-2/server' }, { neoforge: '21.1.265' }, '/s/slots/pack-2/server');
  assert.deepStrictEqual(args.slice(0, 3), ['-Xmx6G', '-Dfaetouched.slot=pack-2', '-Da=b']);
  assert.match(args[3], /^@libraries\/net\/neoforged\/neoforge\/21\.1\.265\/(win|unix)_args\.txt$/);
});

test('--min-memory sets the starting heap, at most --memory, and nothing without it (B-111)', () => {
  assert.strictEqual(h.parseArgs(['run']).minMemory, undefined);
  assert.strictEqual(h.parseArgs(['run', '--memory', '8', '--min-memory', '8']).minMemory, 8);
  assert.strictEqual(h.parseArgs(['run', '--min-memory', '2']).minMemory, 2);
  // Java refuses fractional sizes (-Xms2.5G: "Invalid initial heap size"), so both heap options take whole GB.
  assert.throws(() => h.parseArgs(['run', '--min-memory', '2.5']), /whole number/);
  assert.throws(() => h.parseArgs(['run', '--memory', '6.5']), /whole number/);
  assert.throws(() => h.parseArgs(['run', '--min-memory', '7']), /above the heap's 6 GB/);
  // A bare run's heap is 1 GB unless --memory says otherwise, and --min-memory is checked against that.
  const fs = require('fs');
  const jar = path.join(tempRoot(), `min-memory-test-${process.pid}.jar`);
  fs.writeFileSync(jar, '');
  try {
    assert.throws(() => h.parseArgs(['run', '--bare', '--extra-mod', jar, '--min-memory', '2']), /above the heap's 1 GB/);
    assert.strictEqual(h.parseArgs(['run', '--bare', '--extra-mod', jar, '--min-memory', '1']).minMemory, 1);
  } finally {
    fs.unlinkSync(jar);
  }
  assert.throws(() => h.parseArgs(['run', '--min-memory', '0']), /above 0/);
  assert.throws(() => h.parseArgs(['run', '--min-memory', 'lots']), /above 0/);
  assert.throws(() => h.parseArgs(['run', '--min-memory']), /needs a value/);
  const server = '/s/slots/pack-1/server';
  const pinned = h.serverJavaArgs({ memory: 8, minMemory: 8, slot: { slot: 'pack-1' }, jvmProps: [], scratch: '/s', serverDir: server }, { neoforge: '21.1.265' }, server);
  assert.deepStrictEqual(pinned.slice(0, 3), ['-Xmx8G', '-Xms8G', '-Dfaetouched.slot=pack-1']);
  const plain = h.serverJavaArgs({ memory: 8, slot: { slot: 'pack-1' }, jvmProps: [], scratch: '/s', serverDir: server }, { neoforge: '21.1.265' }, server);
  assert.ok(!plain.some((a) => a.startsWith('-Xms')), 'no -Xms unless asked for');
});

test('gated recipes are not missing on a run with their gate closed (B-144), and are with it open', () => {
  // B-144, a review of a262b418: only scripts that read the gate are gated (decided per file, not by folder), and the
  // tests' own .id('...') calls are no recipes and are not scanned.
  const files = {
    'kubejs/server_scripts/test_world/h12_recipes.js': "if (JsonIO.readString('local/suite-test.json')) { e.shaped(x, y).id('faetouched:h12_block') }",
    'kubejs/server_scripts/test_world/spike_tier_b.js': "e.shapeless(x, y).id('faetouched:spike_plain')",
    'kubejs/server_scripts/test_world/tests/t1_stint_core.js': "e.id('faetouched:t_zone')",
    'kubejs/server_scripts/zz_recipes.js': "e.shaped(x, y).id('faetouched:real')",
    'kubejs/server_scripts/factories.js': "if (JsonIO.readString('local/first-factory.json')) { e.shaped(x, y).id('faetouched:bone') }",
  };
  const view = { list: () => Object.keys(files), read: (rel) => files[rel] };
  const named = h.scriptRecipeIds(view);
  assert.deepStrictEqual([...named.keys()].sort(), ['faetouched:bone', 'faetouched:h12_block', 'faetouched:real', 'faetouched:spike_plain'], 'the tests folder is not scanned');
  assert.deepStrictEqual([...named.gatedFiles], [['test_world/h12_recipes.js', ['local/suite-test.json']], ['factories.js', ['local/first-factory.json']]]);
  const missing = [...named].map(([id, file]) => ({ id, file }));
  const closed = h.splitNamedMissing(missing, () => false, named.gatedFiles);
  assert.deepStrictEqual(closed.missing.map((m) => m.id).sort(), ['faetouched:real', 'faetouched:spike_plain'], 'a recipe outside a gated script still fails, in the test world too');
  assert.deepStrictEqual(closed.gated.map((m) => m.id), ['faetouched:h12_block', 'faetouched:bone']);
  // each gate stands for its own scripts: the test world's open doesn't excuse a recipe of the test world
  const oneOpen = h.splitNamedMissing(missing, (gate) => gate === 'local/suite-test.json', named.gatedFiles);
  assert.deepStrictEqual(oneOpen.gated.map((m) => m.id), ['faetouched:bone']);
  assert.ok(oneOpen.missing.some((m) => m.id === 'faetouched:h12_block'));
  // the control: with the gate open (an --overlay run that put local/suite-test.json in place), every one counts
  const open = h.splitNamedMissing(missing, () => true, named.gatedFiles);
  assert.strictEqual(open.missing.length, 4);
  assert.deepStrictEqual(open.gated, []);
  // the report's lines (a review of ff3eb55a): a gate-open run counts its IDs and never says none could be read
  const reportOf = (namedMap, split) => h.namedRecipeLines({ named: namedMap, namedMissing: split.missing, namedGated: split.gated }).join('\n');
  const openText = reportOf(named, { missing: [], gated: [] });
  assert.match(openText, /write out in full with `\.id\('\.\.\.'\)`: 4; missing from the server: 0\./);
  assert.doesNotMatch(openText, /none could be read|Behind a closed gate/);
  const closedText = reportOf(named, closed);
  assert.match(closedText, /Behind a closed gate \(not counted\):\n\n- `faetouched:h12_block` \(test_world\/h12_recipes\.js, gate local\/suite-test\.json\)/);
  assert.match(reportOf(new Map(), { missing: [], gated: [] }), /none could be read from the script text/);
  // the game's export, written with a gate open: its recipes are gated here too, a recipe that is really gone still fails,
  // and another mod's is none of the pack's
  const exported = { missing: ['faetouched:bone', 'faetouched:real', 'faetouched:built_from_parts', 'create:milling/bone'] };
  const fromExport = h.splitExportMissing(exported, named, () => false);
  assert.deepStrictEqual(fromExport.gated.map((m) => [m.id, m.gate]), [['faetouched:bone', 'local/first-factory.json']]);
  assert.deepStrictEqual(fromExport.missing.map((m) => m.id), ['faetouched:real', 'faetouched:built_from_parts']);
  assert.deepStrictEqual(h.splitExportMissing(exported, named, () => true).missing.map((m) => m.id), ['faetouched:bone', 'faetouched:real', 'faetouched:built_from_parts']);
  assert.deepStrictEqual(h.splitExportMissing(null, named, () => false), { missing: [], gated: [] });
});

// runPort is async: its cases run at the end, beside the hold's async tests.
const runPortCases = (async () => {
  try {
    const free = async () => 'free';
    const taken = async () => 'something already answers on it';
    assert.strictEqual(await h.runPort({ slot: { slot: 'pack-2' } }, free), 25572, "a run takes its slot's own port");
    assert.strictEqual(await h.runPort({ slot: { slot: 'bare' } }, free), 25574);
    // the fallback, and a run with no slot: a port the system picks (the old way)
    const p = await h.runPort({ slot: { slot: 'pack-1' } }, taken);
    assert.ok(Number.isInteger(p) && p > 0 && p !== 25571, `a taken slot port falls back to a free one, got ${p}`);
    assert.ok(Number.isInteger(await h.runPort({}, free)));
    passed++;
  } catch (e) {
    console.error(`FAIL runPort (async)\n  ${e.stack}`);
    process.exitCode = 1;
  }
})();

test('isInside: a folder, its children, and its neighbours', () => {
  assert.ok(h.isInside(path.resolve('a/b'), path.resolve('a')));
  assert.ok(h.isInside(path.resolve('a'), path.resolve('a')));
  assert.ok(!h.isInside(path.resolve('ab'), path.resolve('a')));
  assert.ok(!h.isInside(path.resolve('a'), path.resolve('a/b')));
});

test('parseModsToml: mod IDs, dependencies, sides, both spellings of "required"', () => {
  const toml = [
    'modLoader = "javafml"',
    '[[mods]]',
    'modId = "alpha"',
    'version = "1.0"',
    '[[mods]]',
    "modId = 'alpha_extra'",
    '[[dependencies.alpha]]',
    'modId = "minecraft"',
    'type = "required"',
    'side = "CLIENT"',
    '[[dependencies.alpha]]',
    '    modId = "beta"',
    '    mandatory = true',
    '[[dependencies.alpha]]',
    'modId = "gamma"',
    'type = "optional"',
    '[mixins]',
    'modId = "not_a_mod"',
  ].join('\r\n');
  const p = h.parseModsToml(toml);
  assert.deepStrictEqual(p.ids, ['alpha', 'alpha_extra']);
  assert.deepStrictEqual(p.deps, [
    { owner: 'alpha', modId: 'minecraft', side: 'CLIENT', required: true },
    { owner: 'alpha', modId: 'beta', side: 'BOTH', required: true },
    { owner: 'alpha', modId: 'gamma', side: 'BOTH', required: false },
  ]);
});

test('readDropLists: only the generated section, by tier (v1 and v2 links)', () => {
  const text = [
    '- [Outside](/mods/outside.md) (full): `outside.jar`',
    '<!-- drop-lists:start -->',
    '## Disable for the test pack (tier full)',
    '- [A Mod](/mods/a.md) (full): `a-1.0.jar`',
    '- [C Mod](/technical/mods/worldgen/c.md) (full): `c-1.0.jar`',
    '- [D Mod](/archive/mods-legacy/d.md) (full): `d-1.0.jar`',
    '## Disable for the light pack (tiers test and full)',
    '- [A Mod](/mods/a.md) (full): `a-1.0.jar`',
    '- [B Mod](/mods/b.md) (test): `b-2.0.jar`',
    '- [Heddle](../../suite/heddle/docs/index.md) (test): `heddle-0.14.0.jar`',
    '- [Faetouched Fixes](../../fixes/docs/index.md) (test): `faetouched_fixes-1.17.0.jar`',
  ].join('\n');
  const lists = h.readDropLists(text);
  assert.deepStrictEqual(lists.test, [
    { slug: 'a', tier: 'full', file: 'a-1.0.jar' },
    { slug: 'c', tier: 'full', file: 'c-1.0.jar' },
    { slug: 'd', tier: 'full', file: 'd-1.0.jar' },
  ]);
  assert.deepStrictEqual(lists.light, [
    { slug: 'a', tier: 'full', file: 'a-1.0.jar' },
    { slug: 'b', tier: 'test', file: 'b-2.0.jar' },
    { slug: 'heddle', tier: 'test', file: 'heddle-0.14.0.jar' },
    { slug: 'faetouched_fixes', tier: 'test', file: 'faetouched_fixes-1.17.0.jar' },
  ]);
  assert.deepStrictEqual(h.readDropLists('no lists here'), { test: [], light: [] });
});

test('selectMods: metadata, the playbook list, and the tier', () => {
  const metas = [meta('a.jar', ['a']), meta('b.jar', ['b']), meta('c.jar', ['c'], [], 'says client'), meta('d-2.jar', ['d']), meta('e.jar', ['e'])];
  const lists = { test: [{ slug: 'd', tier: 'full', file: 'd-1.jar' }], light: [{ slug: 'd', tier: 'full', file: 'd-1.jar' }, { slug: 'e', tier: 'test', file: 'e.jar' }] };
  const kept = (tier) => h.selectMods(metas, { 'b.jar': 'client', 'a.jar': 'both' }, lists, tier, {}).decisions.filter((d) => d.kept).map((d) => d.meta.file);
  assert.deepStrictEqual(kept('full'), ['a.jar', 'd-2.jar', 'e.jar']);
  // d is matched by its mod ID although the list names an older file.
  assert.deepStrictEqual(kept('test'), ['a.jar', 'e.jar']);
  assert.deepStrictEqual(kept('light'), ['a.jar']);
});

test('selectMods: a kept mod pulls back what it needs on the server', () => {
  const metas = [meta('lib.jar', ['lib']), meta('deep.jar', ['deep']), meta('user.jar', ['user'], [dep('user', 'lib'), dep('user', 'clientlib', 'CLIENT'), dep('user', 'opt', 'BOTH', false)]), meta('clientlib.jar', ['clientlib']), meta('opt.jar', ['opt'])];
  metas[0].deps = [dep('lib', 'deep')];
  const lists = { test: ['lib', 'deep', 'clientlib', 'opt'].map((s) => ({ slug: s, tier: 'full', file: `${s}.jar` })), light: [] };
  const s = h.selectMods(metas, {}, lists, 'test', {});
  const kept = s.decisions.filter((d) => d.kept).map((d) => d.meta.file).sort();
  assert.deepStrictEqual(kept, ['deep.jar', 'lib.jar', 'user.jar']);
  assert.deepStrictEqual(s.restored.map((d) => d.meta.file).sort(), ['deep.jar', 'lib.jar']);
});

test('selectMods: a jar given with --extra-mod pulls back what it needs, and stands in for the jar it replaces', () => {
  // the pack's old magic mod needs nothing; the new one, given by hand, needs effects (client-only by its own word) and lib
  const metas = [meta('magic-1.jar', ['magic']), meta('effects.jar', ['effects'], [dep('effects', 'deep')], 'says client'), meta('deep.jar', ['deep'], [], 'says client'), meta('lib-1.jar', ['lib']), meta('other.jar', ['other'], [dep('other', 'lib')])];
  const given = [meta('magic-2.jar', ['magic'], [dep('magic', 'effects'), dep('magic', 'lib')]), meta('lib-2.jar', ['lib'])];
  const run = (jars) => h.selectMods(metas, {}, { test: [], light: [] }, 'full', { drop: { 'magic-1.jar': 'left out by --drop-mod', 'lib-1.jar': 'left out by --drop-mod' }, keep: {} }, jars);
  const s = run(given);
  assert.deepStrictEqual(s.decisions.filter((d) => d.kept).map((d) => d.meta.file).sort(), ['deep.jar', 'effects.jar', 'other.jar']);
  assert.deepStrictEqual(s.restored.map((d) => `${d.meta.file} for ${d.restoredFor}`), ['effects.jar for magic', 'deep.jar for effects']);
  // lib is given, so nothing is missing: neither for the new jar nor for the pack's own
  assert.deepStrictEqual(s.broken, []);
  // the control: nothing given, so effects stays out, and what needs lib is named
  const c = run([]);
  assert.deepStrictEqual(c.decisions.filter((d) => d.kept).map((d) => d.meta.file), ['other.jar']);
  assert.deepStrictEqual(c.broken, [{ mod: 'other.jar', needs: 'lib' }]);
});

test('selectMods: the overrides file wins, and a fixed drop is reported, not undone', () => {
  const metas = [meta('crashy-1.jar', ['crashy']), meta('user.jar', ['user'], [dep('user', 'crashy')]), meta('pinned.jar', ['pinned'], [], 'says client')];
  const s = h.selectMods(metas, {}, { test: [], light: [] }, 'full', { drop: { crashy: 'crashes a server' }, keep: { 'pinned.jar': 'works on a server' } });
  const by = Object.fromEntries(s.decisions.map((d) => [d.meta.file, d]));
  assert.strictEqual(by['crashy-1.jar'].kept, false);
  assert.strictEqual(by['crashy-1.jar'].reason, 'crashes a server');
  assert.strictEqual(by['pinned.jar'].kept, true);
  assert.deepStrictEqual(s.broken, [{ mod: 'user.jar', needs: 'crashy' }]);
  assert.strictEqual(s.restored.length, 0);
});

test('withDropMods: an explicit --drop-mod wins over the overrides file\'s keep (B-164)', () => {
  const metas = [meta('unium-neo-1.1.jar', ['unium']), meta('other.jar', ['other'])];
  const o = h.withDropMods(metas, { drop: {}, keep: { unium: 'kept on every tier', other: 'kept too' } }, ['unium'], 'mods');
  assert.deepStrictEqual(Object.keys(o.keep), ['other']);
  assert.strictEqual(o.drop.unium, 'left out by --drop-mod');
  const s = h.selectMods(metas, {}, { test: [], light: [] }, 'test', o);
  const by = Object.fromEntries(s.decisions.map((d) => [d.meta.file, d]));
  assert.strictEqual(by['unium-neo-1.1.jar'].kept, false);
  assert.strictEqual(by['other.jar'].kept, true);
  // control: without the --drop-mod, keep holds the jar
  const c = h.selectMods(metas, {}, { test: [{ slug: 'unium', tier: 'full', file: 'unium-neo-1.1.jar' }], light: [] }, 'test', { drop: {}, keep: { unium: 'kept' } });
  assert.strictEqual(c.decisions.find((d) => d.meta.file === 'unium-neo-1.1.jar').kept, true);
  assert.throws(() => h.withDropMods(metas, {}, ['missing'], 'mods'), /--drop-mod missing matches no jar in mods/);
});

test('scanLog: counts, loggers and the kinds of data failure', () => {
  const log = [
    '[19:00:00] [main/INFO] [mojang/Thing]: fine',
    '[19:00:01] [main/WARN] [mojang/Thing]: careful',
    "[19:00:02] [main/ERROR] [net.minecraft.world.item.crafting.RecipeManager/]: Parsing error loading recipe somemod:bad_one",
    "[19:00:03] [main/ERROR] [mojang/SimpleJson/]: Couldn't parse data file 'm:x' from 'm:loot_table/x.json'",
    "[19:00:04] [Worker-1/ERROR] [mojang/TagLoader/]: Couldn't load tag c:gems as it is missing following references: m:ruby",
    '[19:00:05] [main/FATAL] [neoforge/Loader/]: Mod loading has failed',
    '   at some.stack.Trace(File.java:1)',
    '[19:00:06] [main/WARN] [mojang/Loot/]: Found loot table element validation problem in {m:y}: bad',
  ].join('\n');
  const s = h.scanLog(log);
  assert.strictEqual(s.errors, 4);
  assert.strictEqual(s.warnings, 2);
  assert.deepStrictEqual(s.recipeErrors.map((e) => e.id), ['somemod:bad_one']);
  assert.deepStrictEqual(s.dataErrors.map((e) => [e.id, e.file]), [['m:x', 'm:loot_table/x.json']]);
  assert.strictEqual(s.tagErrors.length, 1);
  assert.strictEqual(s.modLoading.length, 1);
  assert.strictEqual(s.lootProblems.length, 1);
  assert.strictEqual(s.byLogger['mojang/TagLoader/'].count, 1);
  assert.deepStrictEqual(h.scanLog('').byLogger, {});
});

// A game that runs over midnight packs the day's latest.log and begins a new one; and one that was killed may leave a packed
// file cut short, or both.
const dayLogs = (server, files) => {
  require('fs').mkdirSync(path.join(server, 'logs'), { recursive: true });
  for (const [name, text] of Object.entries(files)) require('fs').writeFileSync(path.join(server, 'logs', name), text);
};
const zipped = (text) => require('zlib').gzipSync(text);

test('readServerLog: a run over midnight is read whole and in order', () => {
  const server = tempDirTillExit('logs-');
  assert.strictEqual(h.readServerLog(server), '', 'no log at all');
  dayLogs(server, { 'latest.log': 'last\n', '2026-12-30-10.log.gz': zipped('c\n'), '2026-12-30-2.log.gz': zipped('b'), '2026-12-29-1.log.gz': zipped('a\n'), 'debug.log': 'no\n', 'debug-1.log.gz': zipped('no\n') });
  assert.strictEqual(h.readServerLog(server), 'a\nb\nc\nlast\n');
  const both = tempDirTillExit('logs-');
  dayLogs(both, { 'latest.log': 'last\n', '2026-12-29-1.log': 'whole\n', '2026-12-29-1.log.gz': zipped('whole\n').subarray(0, 12) });
  assert.strictEqual(h.readServerLog(both), 'whole\nlast\n');
  const cut = tempDirTillExit('logs-');
  dayLogs(cut, { '2026-12-29-1.log.gz': zipped('some text that stands there\n').subarray(0, -9) });
  assert.match(h.readServerLog(cut), /^some/);
});

test('scanLog: a "Couldn\'t parse element" key keeps its whole ResourceKey[...] text', () => {
  const line = (n, file) => `[19:00:0${n}] [main/ERROR] [net.minecraft.core.registries/]: Couldn't parse element ResourceKey[minecraft:root / minecraft:loot_table]:${file} - No key value in MapLike[{"type":"minecraft:loot_table"}]`;
  const s = h.scanLog([line(1, 'beautify:blocks/oak_trellis'), line(2, 'beautify:blocks/birch_trellis'), "[19:00:03] [main/ERROR] [x/]: Couldn't parse element m:plain - bad"].join('\n'));
  assert.deepStrictEqual(s.dataErrors.map((e) => e.id), [
    'ResourceKey[minecraft:root / minecraft:loot_table]:beautify:blocks/oak_trellis',
    'ResourceKey[minecraft:root / minecraft:loot_table]:beautify:blocks/birch_trellis',
    'm:plain',
  ]);
});

test('scanKubeLog: errors and warnings', () => {
  const s = h.scanKubeLog(['[19:00:00] [INFO] hello', '[19:00:01] [ERROR] ! main.js#3: boom', '[19:00:02] [WARN] hmm', '[19:00:03] [ERR  ] older spelling'].join('\n'));
  assert.deepStrictEqual(s.errors, ['! main.js#3: boom', 'older spelling']);
  assert.deepStrictEqual(s.warnings, ['hmm']);
});

test('resolveIds: resolved, unresolved, left out, not an ID, ignored', () => {
  const known = { ids: new Set(['minecraft:stone', 'create:gear']), tags: new Set(['c:ingots']) };
  const packIds = new Map([
    ['minecraft:stone', new Set(['a.js'])],
    ['#c:ingots', new Set(['a.js'])],
    ['c:ingots', new Set(['a.js'])],
    ['#minecraft:stone', new Set(['a.js'])],
    ['create:typo', new Set(['b.js', 'a.js'])],
    ['gone:item', new Set(['a.js'])],
    ['http://example', new Set(['a.js'])],
    ['create:known_false_alarm', new Set(['a.js'])],
  ]);
  const r = h.resolveIds(packIds, known, new Set(['minecraft', 'create', 'c']), new Set(['gone']), ['create:known_false_alarm']);
  assert.strictEqual(r.resolved, 3);
  // An item ID written as a tag is not a tag.
  assert.deepStrictEqual(r.unresolved.map((u) => u.id), ['#minecraft:stone', 'create:typo']);
  assert.deepStrictEqual(r.unresolved[1].files, ['a.js', 'b.js']);
  assert.deepStrictEqual(r.dropped.map((u) => u.id), ['gone:item']);
  assert.strictEqual(r.notIds.length, 1);
  assert.strictEqual(r.ignored.length, 1);
});

test('resolveIds: an ID only a --test-world run defines is counted apart, and must resolve in one (B-094)', () => {
  const packIds = new Map([['faetouched:testlab', new Set(['test_world/runner.js'])], ['faetouched:typo', new Set(['x.js'])]]);
  const known = { ids: new Set(['minecraft:stone']), tags: new Set() };
  const ns = new Set(['minecraft', 'faetouched']);
  // A plain run: the dimension is not in the world, so it is listed apart and fails nothing; a typo still fails.
  const plain = h.resolveIds(packIds, known, ns, new Set(), [], ['faetouched:testlab']);
  assert.deepStrictEqual(plain.testWorldOnly.map((x) => x.id), ['faetouched:testlab']);
  assert.deepStrictEqual(plain.unresolved.map((x) => x.id), ['faetouched:typo']);
  // A --test-world run passes no list: a missing dimension is unresolved, a present one resolves.
  assert.deepStrictEqual(h.resolveIds(packIds, known, ns, new Set(), []).unresolved.map((x) => x.id), ['faetouched:testlab', 'faetouched:typo']);
  const withLab = { ids: new Set(['faetouched:testlab']), tags: new Set() };
  const r = h.resolveIds(packIds, withLab, ns, new Set(), [], ['faetouched:testlab']);
  assert.strictEqual(r.resolved, 1);
  assert.deepStrictEqual(r.testWorldOnly, []);
});

const modNames = () => h.readOverrides().modNames;

test('readOverrides: each file of headless-test.d joins the main one; a doubled entry or a strange key stops it (INF-3)', () => {
  const fsx = require('fs');
  const dir = tempDir('headless-overrides-');
  const write = (rel, o) => { fsx.mkdirSync(path.dirname(path.join(dir, rel)), { recursive: true }); fsx.writeFileSync(path.join(dir, rel), JSON.stringify(o)); };
  try {
    assert.deepStrictEqual(h.readOverrides(dir), {});
    write('headless-test.json', { drop: { a: 'x' }, ignoreIds: { 'faetouched:one': 'why' } });
    write('headless-test.d/effluvia.json', { ignoreIds: { 'faetouched:two': 'why' }, modNames: { effluvia: { folders: ['gas'], names: ['x'] } } });
    write('headless-test.d/instinct.json', { ignoreIds: { 'faetouched:three': 'why' } });
    const o = h.readOverrides(dir);
    assert.deepStrictEqual(Object.keys(o.ignoreIds), ['faetouched:one', 'faetouched:two', 'faetouched:three']);
    assert.deepStrictEqual(Object.keys(o.modNames), ['effluvia']);
    assert.deepStrictEqual(o.drop, { a: 'x' });
    write('headless-test.d/instinct.json', { ignoreIds: { 'faetouched:two': 'again' } });
    assert.throws(() => h.readOverrides(dir), /instinct\.json: ignoreIds "faetouched:two" is already listed/);
    write('headless-test.d/instinct.json', { drop: { lithium: 'no' } });
    assert.throws(() => h.readOverrides(dir), /instinct\.json: unknown key "drop"/);
  } finally {
    fsx.rmSync(dir, { recursive: true, force: true });
  }
});

test('readOverrides: a line "held by nothing" of an extra-ids file is on the list too, with its reason', () => {
  const fsx = require('fs');
  const dir = tempDir('headless-held-');
  const write = (rel, text) => { fsx.mkdirSync(path.dirname(path.join(dir, rel)), { recursive: true }); fsx.writeFileSync(path.join(dir, rel), text); };
  try {
    write('reference/dumps/extra-ids-armour.txt', '# faetouched:not_this  # held by nothing: a comment\nfaetouched:armour.link  # held by nothing: a sound\r\nfaetouched:ring  # held by minecraft:item\nfaetouched:plain\nfaetouched:two # held by nothing: here too\n');
    write('reference/dumps/item.txt', 'faetouched:other  # held by nothing: no list of ours\n');
    write('tools/headless-test.d/armour.json', '{ "ignoreIds": { "faetouched:two": "in both" } }');
    assert.deepStrictEqual(h.readOverrides(path.join(dir, 'tools')).ignoreIds, { 'faetouched:armour.link': 'a sound', 'faetouched:two': 'in both' });
    write('reference/dumps/extra-ids-armour.txt', 'faetouched:armour.link  # held by nothing\n');
    assert.throws(() => h.readOverrides(path.join(dir, 'tools')), /extra-ids-armour\.txt: faetouched:armour\.link is held by nothing: say what it is/);
  } finally {
    fsx.rmSync(dir, { recursive: true, force: true });
  }
});

test('modNames: a name passes only as written, and only in a folder the mod reads (B-212)', () => {
  const spell = 'kubejs/data/faetouched/cantrip/spell/s1.json';
  const cases = {
    'cantrip:bolt': [spell, 'datapacks/x/data/faetouched/cantrip/spell/s2.json'],
    'cantrip:dmage': [spell],                                        // misspelt
    '#cantrip:ice': [spell],                                         // a registry tag, not a name
    'cantrip:damage': [spell, 'kubejs/server_scripts/a.js'],         // named in a script too
    'cantrip:range': ['kubejs/data/faetouched/cantrip/spells/s1.json'], // a folder Cantrip never opens
    'cantrip:line': ['kubejs/data/faetouched/cantrip/s1.json'],      // in no folder
    'cantrip:burst': ['kubejs/data/faetouched/qualia/spell/a.json'], // another mod's
    'faetouched:bolt': [spell],                                      // another namespace
  };
  const packIds = new Map(Object.entries(cases).map(([id, files]) => [id, new Set(files)]));
  packIds.set('cantrip:fire', new Set([spell]));                     // a damage type too: resolves first
  const known = { ids: new Set(['cantrip:fire']), tags: new Set() };
  const run = (dropped) => h.resolveIds(packIds, known, new Set(['cantrip', 'faetouched']), new Set(dropped), [], [], modNames());
  const ids = (l) => l.map((u) => u.id);
  const wrong = Object.keys(cases).slice(1);
  assert.deepStrictEqual(ids(run([]).byMod), ['cantrip:bolt']);
  assert.deepStrictEqual(ids(run([]).unresolved), wrong);
  assert.strictEqual(run([]).resolved, 1);
  // A branch's own jar (the installed one dropped) has its names counted; the rest are left out, as before.
  assert.deepStrictEqual(ids(run(['cantrip']).byMod), ['cantrip:bolt']);
  assert.deepStrictEqual(ids(run(['cantrip']).dropped), wrong.filter((id) => !id.startsWith('faetouched')));
  // With no list at all, every one is unresolved.
  assert.deepStrictEqual(ids(h.resolveIds(packIds, known, new Set(['cantrip', 'faetouched']), new Set(), []).unresolved), Object.keys(cases));
});

test('modNames: a name that is a Heddle rule passes in a creature\'s tree too, and no other name does', () => {
  const tree = 'kubejs/data/faetouched/instinct/leshy.tree.json';
  const cases = {
    'cantrip:broken': [tree],
    'cantrip:give_status': [tree, 'kubejs/data/faetouched/instinct/leshy.declares.json', 'kubejs/data/faetouched/cantrip/spell/s1.json'],
    'cantrip:brokn': [tree],                                                      // misspelt
    'cantrip:bolt': [tree],                                                       // a piece of a spell, no rule
    '#cantrip:cut_gem': [tree],                                                   // a registry tag
    'cantrip:learn_spell': [tree, 'kubejs/server_scripts/a.js'],                  // named in a script too
    'cantrip:make_staff': ['kubejs/data/faetouched/qualia/instinct/a.tree.json'], // another mod's
    'cantrip:cut_gem': ['kubejs/data/faetouched/instinct/leshy.body.json'],       // a file of Instinct's that takes no rule
    'cantrip:carve_glyph': ['kubejs/data/faetouched/recipe/a.tree.json'],         // no file of a mod at all
  };
  const packIds = new Map(Object.entries(cases).map(([id, files]) => [id, new Set(files)]));
  const run = (names) => h.resolveIds(packIds, { ids: new Set(), tags: new Set() }, new Set(['cantrip']), new Set(), [], [], names);
  assert.deepStrictEqual(run(modNames()).byMod.map((u) => u.id), ['cantrip:broken', 'cantrip:give_status']);
  assert.deepStrictEqual(run(modNames()).unresolved.map((u) => u.id), Object.keys(cases).slice(2));
  const left = h.resolveIds(packIds, { ids: new Set(), tags: new Set() }, new Set(['instinct']), new Set(['cantrip']), [], [], modNames());
  assert.deepStrictEqual(left.byMod, [], 'with Cantrip left out nobody knows its rules, though Instinct reads the tree');
  assert.deepStrictEqual(left.dropped.map((u) => u.id), Object.keys(cases));
  const { rules, ...without } = modNames().cantrip;
  assert.deepStrictEqual(run({ cantrip: without }).byMod, [], 'the control: with no rules named none of them passes');
});

test('packParts: what the pack writes for such a mod is known by its file, and only where the mod\'s names may stand', () => {
  const status = 'kubejs/data/faetouched/cantrip/status/gored.json', tree = 'kubejs/data/faetouched/instinct/leshy.tree.json';
  const view = (files) => ({ list: (top) => files.filter((f) => f.startsWith(top + '/')) });
  const files = [status, 'datapacks/x/data/other/cantrip/spell/deep/s9.json', 'kubejs/data/faetouched/cantrip/notes/n.json', 'kubejs/data/faetouched/recipe/gored_soup.json', 'kubejs/server_scripts/a.js'];
  const parts = h.packParts(view(files), modNames());
  assert.deepStrictEqual([...parts.get('cantrip')].sort(), ['faetouched:gored', 'other:deep/s9']);
  const all = (id, where, p, there) => h.resolveIds(new Map([[id, new Set(where)]]), { ids: new Set(), tags: new Set() }, new Set(['faetouched', 'other', ...there]), new Set(), [], [], modNames(), p);
  const run = (id, where, p = parts) => all(id, where, p, ['cantrip']).byMod.length === 1;
  assert.ok(run('faetouched:gored', [tree]));
  assert.ok(run('faetouched:gored', [tree, 'kubejs/data/faetouched/cantrip/spell/s1.json']));
  assert.ok(!run('faetouched:goerd', [tree]), 'misspelt');
  assert.ok(!run('faetouched:gored', [tree], h.packParts(view(files.slice(1)), modNames())), 'with no file of that name');
  assert.ok(!run('faetouched:gored', [tree, 'kubejs/data/faetouched/recipe/gored_soup.json']), 'in a recipe it would be an item');
  assert.ok(!run('faetouched:gored', ['kubejs/server_scripts/a.js']));
  assert.ok(!run('#faetouched:gored', [tree]));
  const left = all('faetouched:gored', [tree], parts, []);
  assert.deepStrictEqual([left.byMod.length, left.dropped.length, left.unresolved.length], [0, 1, 0], 'with Cantrip left out it is not checked, and the run says so');
});

test('modNames: Cantrip\'s lists are the ones its source has (B-212)', () => {
  const fs = require('fs');
  const main = path.join(__dirname, '..', 'suite', 'cantrip', 'src', 'main');
  const src = (f) => fs.readFileSync(path.join(main, 'java', 'dev', 'acemagex', 'cantrip', ...f.split('/')), 'utf8');
  const all = (re, text, what) => {
    const out = [...text.matchAll(re)].map((m) => m[1]);
    assert.ok(out.length, `no ${what} found: the source is written another way now, so this reader must follow it`);
    return out;
  };
  const folders = all(/"([a-z_]+)"/g, /List<String> KINDS = List\.of\(([^;]*)\);/.exec(src('data/DataReader.java'))[1], 'folder');
  const shipped = folders.flatMap((k) => {
    const dir = path.join(main, 'resources', 'data', 'cantrip', 'cantrip', k);
    return fs.existsSync(dir) ? fs.readdirSync(dir).map((f) => path.basename(f, '.json')) : [];
  });
  const rules = [
    ...['world/Worlds.java', 'staff/Making.java'].flatMap((f) => all(/e\.(?:outcome|quantity|condition)\(Cantrip\.id\("([a-z_]+)"\)/g, src(f), 'outcome or quantity')),
    ...all(/static final String [A-Z]+ = "([a-z_]+)";/g, src('staff/AskSettings.java'), 'condition that asks'),
  ];
  const names = new Set([
    ...all(/into\.accept\(id\("([a-z_]+)"\)/g, src('piece/Builtins.java'), 'piece'),
    ...all(/into\.accept\(Builtins\.id\("([a-z_]+)"\)/g, src('piece/Behaviours.java'), 'behaviour'),
    ...all(/ResourceLocation NOTHING = ResourceLocation\.fromNamespaceAndPath\("cantrip", "([a-z_]+)"\)/g, src('data/Look.java'), 'word for no sound and no effect'),
    ...all(/= add\("([a-z_]+)"/g, src('engine/StatDef.java'), 'stat'),
    ...all(/([A-Z_]+)/g, /enum EventKind \{([^}]*)\}/.exec(src('engine/Model.java'))[1], 'event').map((s) => s.toLowerCase()),
    ...rules,
    ...shipped,
  ]);
  const c = modNames().cantrip;
  assert.ok(shipped.length);
  assert.deepStrictEqual(c.folders, folders);
  assert.deepStrictEqual(c.names, [...names].sort());
  assert.deepStrictEqual(c.rules.names, [...new Set(rules)].sort());
});

test('compareData: loaded, missing, conditional, and the pre-1.21 folder', () => {
  const sources = [
    { label: 'a.jar', files: ['data/a/recipe/one.json', 'data/a/recipe/sub/two.json', 'data/a/recipe/cond.json', 'data/a/recipes/old.json', 'data/a/loot_table/blocks/x.json', 'data/a/other/y.json'] },
    { label: 'b.jar', files: ['data/a/recipe/one.json', 'data/b/recipe/three.json'] },
  ];
  const texts = { 'data/a/recipe/cond.json': '{"neoforge:conditions":[{"type":"neoforge:mod_loaded"}]}' };
  const r = h.compareData('recipe', sources, new Set(['a:one', 'x:extra']), (src, name) => texts[name] || '{}');
  assert.strictEqual(r.expected, 4);
  assert.deepStrictEqual(r.missing, [{ id: 'a:sub/two', source: 'a.jar' }, { id: 'b:three', source: 'b.jar' }]);
  assert.deepStrictEqual(r.conditional, [{ id: 'a:cond', source: 'a.jar' }]);
  assert.strictEqual(r.oldFolder, 1);
  assert.deepStrictEqual(r.oldFolderBySource, { 'a.jar': 1 });
  const loot = h.compareData('loot_table', sources, new Set(['a:blocks/x']), () => '{}');
  assert.strictEqual(loot.expected, 1);
  assert.strictEqual(loot.missing.length, 0);
});

test('the probe script is valid JavaScript and registers its two events', () => {
  const calls = [];
  const events = { loaded: (f) => calls.push(['loaded', typeof f]), tick: (f) => calls.push(['tick', typeof f]) };
  vm.runInNewContext(h.PROBE, { ServerEvents: events, console, JsonIO: {}, Java: {} });
  assert.deepStrictEqual(calls, [['loaded', 'function'], ['tick', 'function']]);
});

// ---- run options: seed, overlay, config edits, console commands, collecting, client check

const fs = require('fs');
const tmp = () => tempDir('headless-test-');
const put = (root, rel, text) => {
  const f = path.join(root, ...rel.split('/'));
  fs.mkdirSync(path.dirname(f), { recursive: true });
  fs.writeFileSync(f, text);
};

test('parseArgs: the new run options', () => {
  const o = h.parseArgs(['run', '--seed', '7637826658531608882', '--overlay', 'ov', '--commands', 'c.json', '--collect-dir', 'out', '--allow-client']);
  assert.strictEqual(o.seed, '7637826658531608882');
  assert.strictEqual(o.overlay, path.resolve('ov'));
  assert.strictEqual(o.commands, path.resolve('c.json'));
  assert.strictEqual(o.collectDir, path.resolve('out'));
  assert.strictEqual(o.allowClient, true);
  const d = h.parseArgs(['run']);
  assert.strictEqual(d.seed, undefined);
  assert.strictEqual(d.allowClient, undefined);
  assert.strictEqual(h.parseArgs(['run', '--seed', '-5']).seed, '-5');
  assert.throws(() => h.parseArgs(['run', '--seed', 'abc']), /--seed is an integer/);
  assert.throws(() => h.parseArgs(['run', '--seed', '1\n2']), /--seed is an integer/);
  assert.throws(() => h.parseArgs(['run', '--overlay']), /needs a value/);
  assert.throws(() => h.parseArgs(['run', '--accept-eula-for-me']), /unknown option/);
});

test('serverProperties: the seed is set, the level type stays the default', () => {
  const lines = (opts) => h.serverProperties(opts, 25570);
  assert.ok(lines({}).includes('level-seed=faetouched-headless'));
  assert.ok(lines({ seed: '42' }).includes('level-seed=42'));
  assert.ok(lines({ seed: '42' }).includes('level-type=minecraft\\:normal'));
  assert.ok(lines({ flat: true }).includes('level-type=minecraft\\:flat'));
  assert.ok(lines({}).includes('server-port=25570'));
  assert.strictEqual(lines({ seed: '42' }).filter((l) => l.startsWith('level-seed=')).length, 1);
});

test('editTomlLine: one match, line endings and comments kept, value types', () => {
  const crlf = '[general]\r\n\t#"Size"\r\n\toverworld_region_size = 4 # note\r\n\tother = 4\r\n';
  const edited = h.editTomlLine(crlf, 'overworld_region_size', 6);
  assert.strictEqual(edited, '[general]\r\n\t#"Size"\r\n\toverworld_region_size = 6 # note\r\n\tother = 4\r\n');
  assert.strictEqual(h.editTomlLine('a = 1\nb = 2\n', 'b', 'x'), 'a = 1\nb = "x"\n');
  assert.strictEqual(h.editTomlLine('flag=false', 'flag', true), 'flag=true');
  assert.throws(() => h.editTomlLine('a = 1\na = 2\n', 'a', 3), /exactly one.*found 2/);
  assert.throws(() => h.editTomlLine('a = 1\n', 'b', 3), /exactly one.*found 0/);
  assert.throws(() => h.editTomlLine('a = 1\n', 'a', { x: 1 }), /must be a string/);
  assert.throws(() => h.editTomlLine('a = 1\n', 'a', NaN), /finite number/);
  assert.throws(() => h.editTomlLine('a = 1\n', 'a.*', 3), /odd key/);
  // A key that is a prefix of another is not a match; a commented-out line is not a match.
  assert.strictEqual(h.editTomlLine('region = 1\nregion_size = 2\n# region = 9\n', 'region', 5), 'region = 5\nregion_size = 2\n# region = 9\n');
});

test('applyOverlay: copies the tree over the server, applies config edits, never touches the source', () => {
  const root = tmp();
  try {
    const scratch = path.join(root, 'scratch');
    const server = path.join(scratch, 'server');
    const overlay = path.join(root, 'overlay');
    put(server, 'kubejs/data/keep.json', 'old');
    put(server, 'kubejs/data/replace.json', 'old');
    put(server, 'config/terrablender.toml', '[general]\r\noverworld_region_size = 4\r\n');
    put(overlay, 'kubejs/data/replace.json', 'new');
    put(overlay, 'kubejs/data/faetouched/worldgen/noise/n.json', '{}');
    put(overlay, 'config-edits.json', JSON.stringify([{ file: 'config/terrablender.toml', key: 'overworld_region_size', value: 6 }]));
    const r = h.applyOverlay({ scratch }, server, overlay);
    assert.deepStrictEqual(r, { files: 2, edits: 1 });
    assert.strictEqual(fs.readFileSync(path.join(server, 'kubejs/data/keep.json'), 'utf8'), 'old');
    assert.strictEqual(fs.readFileSync(path.join(server, 'kubejs/data/replace.json'), 'utf8'), 'new');
    assert.ok(fs.existsSync(path.join(server, 'kubejs/data/faetouched/worldgen/noise/n.json')));
    assert.ok(!fs.existsSync(path.join(server, 'config-edits.json')));
    assert.strictEqual(fs.readFileSync(path.join(server, 'config/terrablender.toml'), 'utf8'), '[general]\r\noverworld_region_size = 6\r\n');
    assert.strictEqual(fs.readFileSync(path.join(overlay, 'kubejs/data/replace.json'), 'utf8'), 'new');
  } finally {
    fs.rmSync(root, { recursive: true, force: true });
  }
});

test('applyOverlay: refuses terms, properties and mods, bad edits, and an overlay inside the scratch folder', () => {
  const root = tmp();
  try {
    const scratch = path.join(root, 'scratch');
    const server = path.join(scratch, 'server');
    fs.mkdirSync(server, { recursive: true });
    put(server, 'config/a.toml', 'k = 1\nk = 2\n');
    const mk = (name, files) => {
      const d = path.join(root, name);
      for (const [rel, text] of Object.entries(files)) put(d, rel, text);
      return d;
    };
    assert.throws(() => h.applyOverlay({ scratch }, server, mk('o1', { 'eula.txt': 'eula=true' })), /may not carry eula\.txt/);
    assert.throws(() => h.applyOverlay({ scratch }, server, mk('o2', { 'server.properties': 'x=1' })), /may not carry/);
    assert.throws(() => h.applyOverlay({ scratch }, server, mk('o3', { 'mods/x.jar': 'x' })), /may not carry/);
    assert.throws(() => h.applyOverlay({ scratch }, server, mk('o4', { 'config-edits.json': JSON.stringify([{ file: 'config/a.toml', key: 'k', value: 3 }]) })), /found 2/);
    assert.throws(() => h.applyOverlay({ scratch }, server, mk('o5', { 'config-edits.json': JSON.stringify([{ file: 'config/missing.toml', key: 'k', value: 3 }]) })), /not in the scratch server/);
    assert.throws(() => h.applyOverlay({ scratch }, server, mk('o6', { 'config-edits.json': JSON.stringify([{ file: '../x.toml', key: 'k', value: 3 }]) })), /relative path to a \.toml/);
    assert.throws(() => h.applyOverlay({ scratch }, server, mk('o7', { 'config-edits.json': JSON.stringify([{ file: 'config/a.json', key: 'k', value: 3 }]) })), /\.toml/);
    assert.throws(() => h.applyOverlay({ scratch }, server, mk('o8', { 'config-edits.json': '{not json' })), /does not parse/);
    assert.throws(() => h.applyOverlay({ scratch }, server, mk('o9', { 'config-edits.json': '{}' })), /must be a list/);
    assert.throws(() => h.applyOverlay({ scratch }, server, path.join(root, 'nothing')), /not a folder/);
    assert.throws(() => h.applyOverlay({ scratch }, server, path.join(scratch, 'inside')), /not a folder|overlaps/);
    assert.deepStrictEqual(h.readConfigEdits(mk('o10', { 'x.json': '{}' })), []);
  } finally {
    fs.rmSync(root, { recursive: true, force: true });
  }
});

test('parseCommands: normalised, regexes compiled, bad input refused', () => {
  const list = h.parseCommands(JSON.stringify([{ cmd: '/biomesize', waitFor: '\\[biomesize\\]' }, { cmd: 'execute positioned 1 320 2 run biomepatches', waitFor: 'around 1, 2', timeoutMin: 15, failOn: 'Exception' }]));
  assert.strictEqual(list[0].cmd, 'biomesize');
  assert.strictEqual(list[0].timeoutMin, 20);
  assert.strictEqual(list[0].failOn, null);
  assert.ok(list[0].waitFor.test('[biomesize] 1 samples'));
  assert.strictEqual(list[1].timeoutMin, 15);
  assert.ok(list[1].failOn.test('Exception occurred'));
  assert.throws(() => h.parseCommands('nope'), /does not parse/);
  assert.throws(() => h.parseCommands('[]'), /non-empty list/);
  assert.throws(() => h.parseCommands('{"cmd":"x"}'), /non-empty list/);
  assert.throws(() => h.parseCommands('[{"waitFor":"x"}]'), /cmd must be one line/);
  assert.throws(() => h.parseCommands('[{"cmd":"a\\nstop","waitFor":"x"}]'), /one line/);
  assert.throws(() => h.parseCommands('[{"cmd":"a"}]'), /waitFor must be a regex/);
  assert.throws(() => h.parseCommands('[{"cmd":"a","waitFor":"("}]'), /not a valid regex/);
  assert.throws(() => h.parseCommands('[{"cmd":"a","waitFor":"x","timeoutMin":0}]'), /timeoutMin/);
  assert.throws(() => h.parseCommands('[{"cmd":"a","waitFor":"x","failOn":"["}]'), /failOn is not a valid regex/);
  // B-197: a waitFor that takes a row's FAIL line for a finish is refused; with the FAIL line in failOn it is not
  const row = { cmd: 'stint test row a', waitFor: '\\[stint-test\\] a (ok|FAIL)' };
  assert.throws(() => h.parseCommands(JSON.stringify([{ cmd: 'x', waitFor: 'x' }, row])), /command 2: waitFor names FAIL/);
  assert.throws(() => h.parseCommands(JSON.stringify([{ ...row, failOn: 'Exception' }])), /waitFor names FAIL/);
  assert.strictEqual(h.parseCommands(JSON.stringify([{ ...row, failOn: '\\[stint-test\\] a FAIL' }])).length, 1);
});

test('createCommandRunner: a test row that says FAIL fails the run, whatever the command waits for', () => {
  for (const line of ['[de.ac.st.te.CarveRows/]: [stint-test] a FAIL 0 remains lie', '[lode-test] rod a FAIL: no ores']) {
    const r = fakeRun([{ cmd: 'a', waitFor: '-test\\] (rod )?a ' }, { cmd: 'b', waitFor: 'b' }]);
    r.runner.start();
    r.runner.feed(line);
    assert.strictEqual(r.finished.length, 1, line);
    assert.strictEqual(r.finished[0].ok, false);
    assert.strictEqual(r.finished[0].results[0].status, 'failed');
    assert.deepStrictEqual(r.sent, ['a']);
  }
  // the verdict comes while a later command waits for something else (a list that moves on at a line before the verdict)
  const late = fakeRun([{ cmd: 'row', waitFor: 'left remains' }, { cmd: 'time query gametime', waitFor: 'The time is' }]);
  late.runner.start();
  late.runner.feed('Stint: z left remains: 1 stack(s)');
  assert.strictEqual(late.sent.length, 2);
  late.runner.feed('[stint-test] live-remains FAIL 0 remains lie');
  late.runner.feed('The time is 43');
  assert.strictEqual(late.finished.length, 1);
  assert.strictEqual(late.finished[0].ok, false);
  // an ok line whose text names FAIL later on is no failure
  const r = fakeRun([{ cmd: 'a', waitFor: '\\[stint-test\\] a ' }, { cmd: 'b', waitFor: 'b' }]);
  r.runner.start();
  r.runner.feed('[stint-test] a ok: no FAIL seen');
  assert.strictEqual(r.finished.length, 0);
  assert.deepStrictEqual(r.sent, ['a', 'b']);
});

// A runner with fake timers and a fake clock.
function fakeRun(commands) {
  const sent = [];
  const finished = [];
  const timers = [];
  let t = 0;
  const runner = h.createCommandRunner(
    h.parseCommands(JSON.stringify(commands)),
    (c) => sent.push(c),
    (o) => finished.push(o),
    { setTimeout: (fn, ms) => (timers.push({ fn, ms, live: true }), timers.length - 1), clearTimeout: (id) => { if (timers[id]) timers[id].live = false; } },
    () => t
  );
  return { runner, sent, finished, timers, tick: (s) => (t += s * 1000) };
}

test('createCommandRunner: sends one command at a time and moves on at its waitFor line', () => {
  const r = fakeRun([{ cmd: 'biomesize', waitFor: '\\[biomesize\\]' }, { cmd: 'execute positioned 8000 320 12000 run biomepatches', waitFor: '\\[biomepatches\\] .* around 8[0-9]{3}, 1[0-9]{4}' }]);
  r.runner.feed('a line before the start is ignored [biomesize]');
  r.runner.start();
  assert.deepStrictEqual(r.sent, ['biomesize']);
  r.runner.feed('[12:00:00] [Server thread/INFO]: nothing yet');
  assert.deepStrictEqual(r.sent, ['biomesize']);
  r.tick(30);
  r.runner.feed('[12:00:30] [Server thread/INFO] [KubeJS Server/]: [biomesize] 1002001 samples of S');
  assert.strictEqual(r.sent.length, 2);
  assert.strictEqual(r.sent[1], 'execute positioned 8000 320 12000 run biomepatches');
  assert.strictEqual(r.finished.length, 0);
  r.tick(200);
  r.runner.feed('[biomepatches] 251001 samples around 8000, 12000 in 190 s');
  assert.strictEqual(r.finished.length, 1);
  assert.strictEqual(r.finished[0].ok, true);
  assert.deepStrictEqual(r.finished[0].results.map((c) => [c.cmd.slice(0, 9), c.status, c.seconds]), [['biomesize', 'done', 30], ['execute p', 'done', 200]]);
  r.runner.feed('[biomepatches] again');
  assert.strictEqual(r.finished.length, 1);
  assert.strictEqual(r.timers.filter((x) => x.live).length, 0);
});

test('createCommandRunner: a timeout, a failOn line and an abort end the run once, with the reason', () => {
  const a = fakeRun([{ cmd: 'x', waitFor: 'never', timeoutMin: 2 }, { cmd: 'y', waitFor: 'y' }]);
  a.runner.start();
  assert.strictEqual(a.timers[0].ms, 120000);
  a.tick(120);
  a.timers[0].fn();
  assert.strictEqual(a.finished.length, 1);
  assert.strictEqual(a.finished[0].ok, false);
  assert.match(a.finished[0].reason, /"x" printed nothing matching .*never.* within 2 minutes/);
  assert.strictEqual(a.finished[0].results[0].status, 'timeout');
  assert.deepStrictEqual(a.sent, ['x']);
  const b = fakeRun([{ cmd: 'biomesize', waitFor: 'ok', failOn: 'No size field' }, { cmd: 'y', waitFor: 'y' }]);
  b.runner.start();
  b.runner.feed('[Server thread/INFO]: No size field in this world: install a variant');
  assert.strictEqual(b.finished[0].ok, false);
  assert.strictEqual(b.finished[0].results[0].status, 'failed');
  assert.deepStrictEqual(b.sent, ['biomesize']);
  b.runner.feed('ok');
  assert.strictEqual(b.finished.length, 1);
  const c = fakeRun([{ cmd: 'x', waitFor: 'x' }]);
  c.runner.start();
  c.runner.abort('the server exited');
  c.runner.abort('again');
  assert.strictEqual(c.finished.length, 1);
  assert.strictEqual(c.finished[0].reason, 'the server exited');
});

// B-169: the line tools/suite-world.js reads to tell where a run's commands stopped, from the runner's own outcomes.
test('commandsStopLine: all finished, stopped at the failing command, at the one running when aborted, never started', () => {
  const rows = [{ cmd: 'a', waitFor: 'a' }, { cmd: 'b', waitFor: 'b', failOn: 'bad' }, { cmd: 'c', waitFor: 'never', timeoutMin: 1 }];
  const ok = fakeRun(rows);
  ok.runner.start();
  ok.runner.feed('a');
  ok.runner.feed('b');
  ok.runner.feed('never');
  assert.strictEqual(h.commandsStopLine(ok.finished[0], 3), 'console commands: all 3 finished');
  const failed = fakeRun(rows);
  failed.runner.start();
  failed.runner.feed('a');
  failed.runner.feed('bad');
  assert.strictEqual(h.commandsStopLine(failed.finished[0], 3), 'console commands: stopped at command 2 of 3');
  const timedOut = fakeRun(rows);
  timedOut.runner.start();
  timedOut.runner.feed('a');
  timedOut.runner.feed('b');
  timedOut.timers[2].fn();
  assert.strictEqual(h.commandsStopLine(timedOut.finished[0], 3), 'console commands: stopped at command 3 of 3');
  // an abort adds no result: it names the command running then, as aborted, never as stopped (a crash is no catch)
  const aborted = fakeRun(rows);
  aborted.runner.start();
  aborted.runner.feed('a');
  aborted.runner.abort('the server exited before the commands finished');
  assert.strictEqual(h.commandsStopLine(aborted.finished[0], 3), 'console commands: aborted at command 2 of 3: the server exited before the commands finished');
  // the server went away during the first command
  const first = fakeRun(rows);
  first.runner.start();
  first.runner.abort('the 45 minute limit ran out');
  assert.strictEqual(h.commandsStopLine(first.finished[0], 3), 'console commands: aborted at command 1 of 3: the 45 minute limit ran out');
  assert.strictEqual(h.commandsStopLine(null, 3), 'console commands: never started');
  // a run whose commands never started is never read as stopped at command 1 (a fault on row 1 would look caught)
  assert.strictEqual(h.commandsStopLine({ ok: false, started: false, reason: 'the commands never started (the server never came up)', results: [] }, 3), 'console commands: never started');
});

test('collectLocal: biome-*.json flat, other new or changed files by path, never the probe or old files', () => {
  const root = tmp();
  try {
    const server = path.join(root, 'server');
    const dest = path.join(root, 'dest');
    put(server, 'local/headless/done.json', '{}');
    put(server, 'local/visualizer/recipes/old.json', 'old');
    put(server, 'local/visualizer/biome-old.json', 'old');
    const before = h.snapshotLocal(server);
    assert.ok(!before.has('headless/done.json'));
    assert.ok(before.has('visualizer/recipes/old.json'));
    const past = new Date(Date.now() + 5000);
    put(server, 'local/visualizer/biome-patches-8000_12000.json', 'p');
    put(server, 'local/visualizer/biome-size.json', 's');
    put(server, 'local/size-tests/note.txt', 'n');
    put(server, 'local/visualizer/other.json', 'o');
    fs.writeFileSync(path.join(server, 'local/visualizer/recipes/old.json'), 'changed');
    fs.utimesSync(path.join(server, 'local/visualizer/recipes/old.json'), past, past);
    put(server, 'local/headless/more.json', '{}');
    const copied = h.collectLocal(server, dest, before);
    assert.deepStrictEqual(copied, ['biome-old.json', 'biome-patches-8000_12000.json', 'biome-size.json', 'size-tests/note.txt', 'visualizer/other.json', 'visualizer/recipes/old.json']);
    assert.strictEqual(fs.readFileSync(path.join(dest, 'biome-patches-8000_12000.json'), 'utf8'), 'p');
    assert.strictEqual(fs.readFileSync(path.join(dest, 'visualizer/recipes/old.json'), 'utf8'), 'changed');
    assert.ok(!fs.existsSync(path.join(dest, 'headless')));
    assert.deepStrictEqual(h.collectLocal(path.join(root, 'empty'), path.join(root, 'dest2'), new Map()), []);
  } finally {
    fs.rmSync(root, { recursive: true, force: true });
  }
});

test('findClientProcesses: the pack\'s client by instance path or client markers, not a server', () => {
  const inst = 'C:\\Users\\Ace\\AppData\\Roaming\\PrismLauncher\\instances\\Faetouched';
  const procs = [
    { pid: 1, name: 'javaw.exe', cmd: `"C:\\java\\bin\\javaw.exe" -Xmx12G -Djava.library.path=${inst}\\natives -cp x cpw.mods.bootstraplauncher.BootstrapLauncher --gameDir ${inst}\\minecraft` },
    { pid: 2, name: 'java.exe', cmd: 'java -Xmx6G @libraries/net/neoforged/neoforge/21.1.265/win_args.txt nogui' },
    { pid: 3, name: 'javaw.exe', cmd: 'javaw -jar other.jar --launchTarget neoforgeclient' },
    { pid: 4, name: 'javaw.exe', cmd: 'javaw -jar elsewhere.jar --assetIndex 17' },
    { pid: 5, name: 'java.exe', cmd: 'java -jar gradle.jar' },
    { pid: 6, name: 'javaw.exe', cmd: `javaw -jar x.jar ${inst.replace(/\\/g, '/')}/minecraft/mods` },
  ];
  assert.deepStrictEqual(h.findClientProcesses(procs, [inst]).map((p) => p.pid), [1, 3, 4, 6]);
  assert.deepStrictEqual(h.findClientProcesses(procs.slice(1, 2), [inst]), []);
  assert.deepStrictEqual(h.findClientProcesses([], [inst]), []);
  assert.deepStrictEqual(h.findClientProcesses([procs[4]], [inst, '']), []);
});

test('findClientProcesses: a test program run from a task worktree is not a client; the game beside it is', () => {
  const inst = 'C:\\Prism\\instances\\Faetouched';
  const plain = `java -Xmx512m -Dinstinct.docs=${inst}\\.claude\\worktrees\\x\\suite\\docs -cp "${inst}\\.tasks\\gh-1\\a.jar;C:\\m2\\b.jar" PlainRun a.B`;
  const procs = [{ pid: 1, name: 'java.exe', cmd: plain }, { pid: 2, name: 'javaw.exe', cmd: `javaw -Djava.library.path=${inst}/natives -jar launcher.jar` }, { pid: 3, name: 'java.exe', cmd: `${plain};${inst}\\minecraft\\mods\\a.jar` }];
  assert.deepStrictEqual(h.findClientProcesses(procs, [inst, `${inst}\\.claude\\worktrees\\x`]).map((p) => p.pid), [2]);
});

test('mods: the jars of a pack are read and chosen (loadSelection once named a variable that was gone, and no pack run started)', () => {
  const root = tmp();
  try {
    put(root, 'minecraft/mods/a.jar', emptyZip());
    put(root, 'knowledge/generated/testpack-drop-lists.md', '<!-- drop-lists:start -->\n<!-- drop-lists:end -->\n');
    const r = require('child_process').spawnSync(process.execPath, [path.join(__dirname, 'headless-test.js'), 'mods', '--pack', root], { encoding: 'utf8' });
    assert.strictEqual(r.status, 0, r.stderr);
    assert.match(r.stdout, /^1 jars: 1 kept, 0 left out/m);
  } finally {
    fs.rmSync(root, { recursive: true, force: true });
  }
});
// A zip with no entries: its end record alone.
function emptyZip() {
  const b = Buffer.alloc(22);
  b.writeUInt32LE(0x06054b50, 0);
  return b;
}

test('findClientProcesses: a Gradle build naming the instance folder is not a client (B-095)', () => {
  const inst = 'C:\\Users\\Ace\\AppData\\Roaming\\PrismLauncher\\instances\\Faetouched';
  const java = '"C:\\Users\\Ace\\AppData\\Roaming\\PrismLauncher\\java\\java-runtime-delta/bin/java.exe"';
  const procs = [
    // The two command lines seen on 2026-12-01, shortened: the wrapper and a test worker of a suite build in a worktree.
    { pid: 11, name: 'java.exe', cmd: `${java} "-Xmx64m" "-Dorg.gradle.appname=gradlew" -classpath "" -jar "${inst}\\.claude\\worktrees\\B-095\\suite\\\\gradle\\wrapper\\gradle-wrapper.jar" "--no-daemon" "build"` },
    { pid: 12, name: 'java.exe', cmd: `${java} -Dorg.gradle.internal.worker.tmpdir=${inst}\\.claude\\worktrees\\B-095\\suite\\heddle\\build\\tmp\\test\\work @C:\\Users\\Ace\\.gradle\\.tmp\\gradle-worker-classpath1txt -Xmx512m worker.org.gradle.process.internal.worker.GradleWorkerMain "'Gradle Test Executor 1'"` },
    { pid: 13, name: 'java.exe', cmd: `${java} -cp ${inst}\\x.jar org.gradle.launcher.daemon.bootstrap.GradleDaemon 9.2.1` },
    // Not positively Gradle: treated as before.
    { pid: 14, name: 'java.exe', cmd: `${java} -jar ${inst}\\tools\\something.jar` },
    // Gradle-looking but carrying a client marker: a client.
    { pid: 15, name: 'javaw.exe', cmd: `javaw -cp ${inst}\\gradle-wrapper.jar --launchTarget neoforgeclient` },
  ];
  assert.deepStrictEqual(h.findClientProcesses(procs, [inst]).map((p) => p.pid), [14, 15]);
});

test('parseArgs: --working-tree and --use-working', () => {
  assert.deepStrictEqual(h.parseArgs(['run']).useWorking, []);
  assert.strictEqual(h.parseArgs(['run']).workingTree, undefined);
  assert.strictEqual(h.parseArgs(['run', '--working-tree']).workingTree, true);
  assert.deepStrictEqual(h.parseArgs(['run', '--use-working', 'minecraft/kubejs/a.js, kubejs\\b\\,./config/x/']).useWorking, ['kubejs/a.js', 'kubejs/b', 'config/x']);
  assert.throws(() => h.parseArgs(['run', '--working-tree', '--use-working', 'kubejs']), /drop --use-working/);
});

test('parseNameStatus and choosePins: changed and deleted files pinned, added and secret files not, --use-working exempts', () => {
  const changes = h.parseNameStatus('M\0minecraft/kubejs/startup_scripts/g.js\0D\0minecraft/config/x.toml\0A\0minecraft/kubejs/new.js\0M\0minecraft/kubejs/config/web_server.json\0M\0minecraft/config/sub/y.toml\0T\0minecraft/kubejs/link.js\0');
  assert.strictEqual(changes.length, 6);
  assert.deepStrictEqual(changes[1], { status: 'D', path: 'minecraft/config/x.toml' });
  const r = h.choosePins(changes, ['config/sub', 'kubejs/nothing.js']);
  assert.deepStrictEqual(r.pin.map((p) => p.rel), ['kubejs/startup_scripts/g.js', 'config/x.toml', 'kubejs/link.js']);
  assert.deepStrictEqual(r.kept, [{ rel: 'config/sub/y.toml', status: 'M' }]);
  assert.deepStrictEqual(r.added, ['kubejs/new.js']);
  assert.deepStrictEqual(r.unusedUseWorking, ['kubejs/nothing.js']);
  // A prefix only matches whole path segments.
  assert.deepStrictEqual(h.choosePins(h.parseNameStatus('M\0minecraft/config/subx.toml\0'), ['config/sub']).pin.map((p) => p.rel), ['config/subx.toml']);
});

test('findPins and packView: HEAD versions from a real repository, read by the ID and recipe scans', () => {
  const root = tmp();
  const g = (...args) => {
    const r = require('child_process').spawnSync('git', ['-C', root, '-c', 'user.name=t', '-c', 'user.email=t@t', ...args], { encoding: 'utf8' });
    if (r.status !== 0) throw new Error(`git ${args.join(' ')}: ${r.stderr}`);
  };
  try {
    g('init', '-q');
    put(root, 'minecraft/kubejs/server_scripts/a.js', "e.shaped('minecraft:stone', []).id('faetouched:a')");
    put(root, 'minecraft/kubejs/server_scripts/gone.js', "e.id('faetouched:gone')");
    put(root, 'minecraft/config/c.toml', 'k = 1');
    put(root, 'minecraft/ldlib2/assets/mbd2/create_machine/gas_vent.cm', 'vent 1');
    put(root, 'minecraft/ldlib2/assets/mbd2/predicate/press/frame.predicate.nbt', 'frame 1');
    put(root, 'minecraft/ldlib2/assets/mbd2/machine/editor.sm', 'not a pinned folder 1');
    put(root, 'outside.txt', 'x');
    g('add', '-A');
    g('commit', '-q', '-m', 'one');
    put(root, 'minecraft/kubejs/server_scripts/a.js', "e.shaped('broken:item', []).id('faetouched:b')");
    fs.rmSync(path.join(root, 'minecraft/kubejs/server_scripts/gone.js'));
    put(root, 'minecraft/kubejs/server_scripts/untracked.js', "e.id('faetouched:new')");
    put(root, 'minecraft/config/c.toml', 'k = 2');
    put(root, 'minecraft/ldlib2/assets/mbd2/create_machine/gas_vent.cm', 'vent 2');
    put(root, 'minecraft/ldlib2/assets/mbd2/predicate/press/frame.predicate.nbt', 'frame 2');
    put(root, 'minecraft/ldlib2/assets/mbd2/machine/editor.sm', 'not a pinned folder 2');
    put(root, 'outside.txt', 'y');
    const base = { pack: root, useWorking: [] };
    const pins = h.findPins(base);
    // The machine folders are pinned like the pack folders (B-062); the rest of ldlib2/ is not copied at all.
    assert.deepStrictEqual(pins.list.map((p) => p.rel).sort(), ['config/c.toml', 'kubejs/server_scripts/a.js', 'kubejs/server_scripts/gone.js', 'ldlib2/assets/mbd2/create_machine/gas_vent.cm', 'ldlib2/assets/mbd2/predicate/press/frame.predicate.nbt']);
    assert.strictEqual(pins.files.get('config/c.toml').toString(), 'k = 1');
    assert.strictEqual(pins.files.get('ldlib2/assets/mbd2/create_machine/gas_vent.cm').toString(), 'vent 1');
    const view = h.packView(path.join(root, 'minecraft'), pins.files);
    assert.deepStrictEqual(view.list('kubejs/server_scripts'), ['kubejs/server_scripts/a.js', 'kubejs/server_scripts/gone.js', 'kubejs/server_scripts/untracked.js']);
    assert.deepStrictEqual([...h.scriptRecipeIds(view).keys()].sort(), ['faetouched:a', 'faetouched:gone', 'faetouched:new']);
    const ids = h.collectPackIds(view);
    assert.ok(ids.has('minecraft:stone') && !ids.has('broken:item'));
    // Exempted, and switched off.
    assert.deepStrictEqual(h.findPins({ ...base, useWorking: ['kubejs/server_scripts/a.js'] }).kept.map((k) => k.rel), ['kubejs/server_scripts/a.js']);
    const off = h.findPins({ ...base, workingTree: true });
    assert.ok(off.off && off.files.size === 0);
    assert.ok(h.collectPackIds(h.packView(path.join(root, 'minecraft'))).has('broken:item'));
    assert.throws(() => h.findPins({ pack: path.join(root, 'minecraft', 'config', 'nope'), useWorking: [] }), /--working-tree/);
  } finally {
    fs.rmSync(root, { recursive: true, force: true });
  }
});

test('--extra-mod: checked by parseArgs, copied by syncMods beside the kept jars, never over one', () => {
  const root = tmp();
  try {
    put(root, 'build/faetouched_fixes-1.0.0.jar', 'jar');
    put(root, 'pack/kept.jar', 'kept');
    const jarPath = path.join(root, 'build/faetouched_fixes-1.0.0.jar');
    assert.strictEqual(h.parseArgs(['run', '--extra-mod', jarPath]).extraMod, path.resolve(jarPath));
    assert.throws(() => h.parseArgs(['run', '--extra-mod', path.join(root, 'missing.jar')]), /not found/);
    assert.throws(() => h.parseArgs(['run', '--extra-mod', path.join(root, 'pack')]), /not a \.jar/);
    const scratch = path.join(root, 'scratch');
    const selection = { decisions: [{ kept: true, meta: { file: 'kept.jar', path: path.join(root, 'pack/kept.jar') } }] };
    const r = h.syncMods({ scratch, extraMod: jarPath }, selection);
    assert.deepStrictEqual({ kept: r.kept, copied: r.copied }, { kept: 2, copied: 2 });
    assert.deepStrictEqual(fs.readdirSync(path.join(scratch, 'server', 'mods')).sort(), ['faetouched_fixes-1.0.0.jar', 'kept.jar']);
    const clash = { decisions: [{ kept: true, meta: { file: 'faetouched_fixes-1.0.0.jar', path: jarPath } }] };
    assert.throws(() => h.syncMods({ scratch, extraMod: jarPath }, clash), /already hold a jar of that name/);
  } finally {
    fs.rmSync(root, { recursive: true, force: true });
  }
});

// ---- --test-world (B-092)

test('parseArgs: --test-world', () => {
  assert.strictEqual(h.parseArgs(['run', '--test-world', 'C1']).testWorld, 'C1');
  assert.strictEqual(h.parseArgs(['run', '--test-world', 'C1,B2']).testWorld, 'C1,B2');
  assert.strictEqual(h.parseArgs(['run', '--test-world', 'all']).testWorld, 'all');
  assert.throws(() => h.parseArgs(['run', '--test-world', 'C1', '--commands', 'c.json']), /drop --commands/);
  assert.throws(() => h.parseArgs(['run', '--test-world', 'C1; stop']), /test ids or module letters/);
  assert.throws(() => h.parseArgs(['run', '--test-world', '']), /test ids or module letters/);
});

test('--test-world brings the stand-in player by itself, and whoever says otherwise keeps their word', () => {
  const props = (...more) => h.parseArgs(['run', ...more]).jvmProps;
  assert.deepStrictEqual(props('--test-world', 'C1'), ['cantrip.standin=true']);
  assert.deepStrictEqual(props('--test-world', 'H25', '--jvm-prop', 'heddle.test=true'), ['heddle.test=true', 'cantrip.standin=true']);
  assert.deepStrictEqual(props('--test-world', 'C1', '--jvm-prop', 'cantrip.standin=false'), ['cantrip.standin=false']);
  assert.deepStrictEqual(props('--jvm-prop', 'cantrip.standin=true', '--test-world', 'C1'), ['cantrip.standin=true'], 'given by hand it stands there once');
  assert.deepStrictEqual(props(), [], 'no other run gets it');
});

test('a test that was skipped for want of a player is named, and one that lacks a mod or a gate is not', () => {
  const at = '[16:01:02] [Server thread/INFO] [KubeJS Server/]: [testworld] ';
  const log = [
    'C1: skipped - the server runs without -Dcantrip.standin=true', 'C2: skipped - the server runs without -Dcantrip.standin=true',
    'M4: skipped - no stand-in player: the server runs without Cantrip or -Dcantrip.standin=true',
    'M2: skipped - nobody is near: the server runs without -Dcantrip.standin=true, and no player is within 64 blocks',
    'A3: skipped - Qualia is not installed', 'S1: skipped - gate off: spike-b', 'H10: pass - a stand-in came and went', 'run 2027-01-01T18-00-00 finished: 1 pass, 6 skipped',
  ].map((l) => at + l).join('\r\n');
  const skipped = h.skippedForAPlayer(log);
  assert.deepStrictEqual(skipped.map((s) => s.id), ['C1', 'C2', 'M4', 'M2']);
  assert.match(h.skippedLine(skipped), /^NOT TESTED, no player was there: C1, C2, M4, M2 \(the server runs without -Dcantrip\.standin=true; no stand-in player/);
  assert.strictEqual(h.skippedLine(h.skippedForAPlayer(at + 'A3: skipped - Qualia is not installed')), null);
});

test('testWorldCommands: one testworld start, waiting for the runner\'s finished line', () => {
  const [c] = h.testWorldCommands('C1');
  assert.strictEqual(c.cmd, 'testworld start C1');
  assert.ok(c.waitFor.test('[16:01:02] [Server thread/INFO] [KubeJS Server/]: [testworld] run 2026-12-01T23-00-00 finished: 1 pass'));
  assert.ok(!c.waitFor.test('[testworld] run 2026-12-01T23-00-00 starting (C1)'));
  assert.strictEqual(h.testWorldCommands('all')[0].cmd, 'testworld start');
});

test('addTestWorld: the preset\'s testlab dimension as a world datapack (the machine files are every run\'s now, B-062)', () => {
  const root = tmp();
  try {
    const server = path.join(root, 'server');
    const pack = path.join(root, 'pack');
    const presetFile = path.join(server, 'config/paxi/datapacks/faetouched_test_world/data/faetouched/worldgen/world_preset/test_world.json');
    fs.mkdirSync(path.dirname(presetFile), { recursive: true });
    const dim = { type: 'faetouched:testlab', generator: { type: 'minecraft:flat' } };
    fs.writeFileSync(presetFile, String.fromCharCode(0xFEFF) + JSON.stringify({ dimensions: { 'minecraft:overworld': {}, 'faetouched:testlab': dim } }));
    const cm = path.join(pack, 'minecraft/ldlib2/assets/mbd2/create_machine');
    fs.mkdirSync(cm, { recursive: true });
    fs.writeFileSync(path.join(cm, 'gas_vent.cm'), 'x');
    const r = h.addTestWorld({ pack }, server);
    assert.deepStrictEqual(r, { dimension: 'faetouched:testlab' });
    const written = JSON.parse(fs.readFileSync(path.join(server, 'world/datapacks/testlab/data/faetouched/dimension/testlab.json'), 'utf8'));
    assert.deepStrictEqual(written, dim);
    assert.strictEqual(JSON.parse(fs.readFileSync(path.join(server, 'world/datapacks/testlab/pack.mcmeta'), 'utf8')).pack.pack_format, 48);
    assert.ok(!fs.existsSync(path.join(server, 'ldlib2')), 'addTestWorld no longer copies machine files itself');
    fs.writeFileSync(presetFile, JSON.stringify({ dimensions: {} }));
    assert.throws(() => h.addTestWorld({ pack }, server), /no faetouched:testlab dimension/);
    fs.rmSync(presetFile);
    assert.throws(() => h.addTestWorld({ pack }, server), /not in the pack/);
  } finally {
    fs.rmSync(root, { recursive: true, force: true });
  }
});

// ---- --bare and repeated --extra-mod (B-094)

test('--extra-mod repeats; --bare needs one and refuses pack content', () => {
  const root = tmp();
  try {
    put(root, 'a/heddle-0.1.0.jar', 'a');
    put(root, 'b/qualia-0.1.0.jar', 'b');
    put(root, 'c/heddle-0.1.0.jar', 'c');
    const a = path.join(root, 'a/heddle-0.1.0.jar');
    const b = path.join(root, 'b/qualia-0.1.0.jar');
    const o = h.parseArgs(['run', '--bare', '--extra-mod', a, '--extra-mod', b]);
    assert.deepStrictEqual(o.extraMods, [path.resolve(a), path.resolve(b)]);
    assert.strictEqual(o.extraMod, path.resolve(a));
    assert.ok(o.bare && o.flat);
    assert.throws(() => h.parseArgs(['run', '--bare']), /needs at least one --extra-mod/);
    assert.throws(() => h.parseArgs(['run', '--bare', '--extra-mod', a, '--test-world', 'C1']), /drop --test-world/);
    assert.throws(() => h.parseArgs(['run', '--bare', '--extra-mod', a, '--collect-dir', 'out']), /drop --collect-dir/);
    // an overlay is the run's own, not the pack's: a startup script beside the jars
    assert.strictEqual(h.parseArgs(['run', '--bare', '--extra-mod', a, '--overlay', 'ov']).overlay, path.resolve('ov'));
    // B-169: a commands file is not pack content, so a bare run takes one (the suite's server rows and world faults)
    const withCommands = h.parseArgs(['run', '--bare', '--extra-mod', a, '--commands', 'rows.json', '--jvm-prop', 'x.test=true']);
    assert.ok(withCommands.bare && withCommands.flat);
    assert.strictEqual(path.basename(withCommands.commands), 'rows.json');
    assert.deepStrictEqual(withCommands.jvmProps, ['x.test=true']);
    assert.throws(() => h.parseArgs(['run', '--extra-mod', a, '--extra-mod', path.join(root, 'c/heddle-0.1.0.jar')]), /same file name/);
    const scratch = path.join(root, 'scratch');
    const r = h.syncMods({ scratch, extraMods: o.extraMods }, { decisions: [] });
    assert.deepStrictEqual({ kept: r.kept, copied: r.copied }, { kept: 2, copied: 2 });
    assert.deepStrictEqual(fs.readdirSync(path.join(scratch, 'server', 'mods')).sort(), ['heddle-0.1.0.jar', 'qualia-0.1.0.jar']);
  } finally {
    fs.rmSync(root, { recursive: true, force: true });
  }
});

test('parseModList reads the IDs of FML\'s mod list, null without one', () => {
  const text = '[10:00:00.000] [main/INFO] [loading.moddiscovery.ModDiscoverer/]: \n     Mod List:\n\t\tName Version (Mod Id)\n\n\t\tHeddle 0.1.0 (heddle)\n\t\tMinecraft 1.21.1 (minecraft)\n\t\tNeoForge 21.1.265 (neoforge)\n\t\tQualia 0.1.0 (qualia)\n[10:00:01.000] [main/INFO] [x]: next\n\t\tNot (counted)\n';
  assert.deepStrictEqual(h.parseModList(text), ['heddle', 'minecraft', 'neoforge', 'qualia']);
  assert.strictEqual(h.parseModList('[x] nothing'), null);
});

test('nestedModIds: the mods inside a jar, and inside those, but no library and no jar elsewhere', () => {
  const { zipFiles } = require('./testpack.js');
  const toml = (id) => ['META-INF/neoforge.mods.toml', Buffer.from(`[[mods]]\nmodId="${id}"\n[[dependencies.${id}]]\nmodId="neoforge"\n`)];
  const inside = zipFiles([toml('ponder'), ['META-INF/jarjar/flywheel-1.jar', zipFiles([toml('flywheel')])]]);
  const outer = zipFiles([toml('create'), ['META-INF/jarjar/ponder-1.jar', inside], ['META-INF/jarjar/flywheel-1.jar', zipFiles([toml('flywheel')])], ['META-INF/jarjar/library-1.jar', zipFiles([['a/A.class', Buffer.from('x')]])], ['data/other.jar', zipFiles([toml('other')])]]);
  assert.deepStrictEqual(h.nestedModIds(outer).sort(), ['flywheel', 'ponder']);
  assert.deepStrictEqual(h.nestedModIds(zipFiles([toml('heddle')])), []);
  const broken = ['META-INF/jarjar/broken-1.jar', Buffer.from('not a zip')];
  assert.deepStrictEqual(h.nestedModIds(zipFiles([broken, ['META-INF/jarjar/ponder-1.jar', zipFiles([toml('ponder')])]])), ['ponder'], 'one that cannot be read');
});

// ---- template pools: a piece is a structure file, not a registry ID (B-062)

const POOL = 'kubejs/data/faetouched/worldgen/template_pool/village/houses.json';
const poolJson = (locations) => JSON.stringify({
  elements: [
    ...locations.map((location) => ({ element: { element_type: 'yungsapi:yung_single_element', location, processors: 'minecraft:empty', projection: 'rigid' }, weight: 1 })),
    { element: { element_type: 'minecraft:list_pool_element', elements: [{ element_type: 'minecraft:single_pool_element', location: 'faetouched:village/house/nested', processors: 'faetouched:mossy', projection: 'rigid' }], projection: 'rigid' }, weight: 1 },
    { element: { element_type: 'minecraft:feature_pool_element', feature: 'minecraft:oak', projection: 'rigid' }, weight: 1 },
  ],
  fallback: 'minecraft:empty',
}, null, 2);

test('poolLocations: every element location, nested lists included, never a feature; null for text that is not JSON', () => {
  assert.deepStrictEqual(h.poolLocations(poolJson(['faetouched:village/house/a', 'plain/b'])), ['faetouched:village/house/a', 'minecraft:plain/b', 'faetouched:village/house/nested']);
  assert.deepStrictEqual(h.poolLocations(String.fromCharCode(0xfeff) + '{"elements":[{"element":{"location":"x:y"}}]}'), ['x:y']);
  assert.deepStrictEqual(h.poolLocations('{"fallback":"minecraft:empty","location":"x:not_an_element"}'), []);
  assert.strictEqual(h.poolLocations('{ not json'), null);
  assert.strictEqual(h.templateIdOf('data/ns/structure/a/b.nbt'), 'ns:a/b');
  assert.strictEqual(h.templateIdOf('data/ns/structures/a/b.nbt'), null);
  assert.strictEqual(h.templateIdOf('data/ns/structure/a/b.snbt'), null);
});

test('template pools: a piece resolves against structure files, a missing one fails as a missing structure file (with a control)', () => {
  const root = tmp();
  try {
    const mc = path.join(root, 'minecraft');
    put(mc, POOL, poolJson(['faetouched:village/house/a', 'faetouched:village/house/gone', 'jarmod:ruin/top', 'leftout:hut/x', 'minecraft:village/plains/houses/plains_small_house_1']));
    put(mc, 'kubejs/data/faetouched/structure/village/house/a.nbt', 'nbt');
    put(mc, 'kubejs/data/faetouched/structure/village/house/nested.nbt', 'nbt');
    // An old-folder copy of the missing piece: 1.21.1 never reads structures/, so it must not count.
    put(mc, 'kubejs/data/faetouched/structures/village/house/gone.nbt', 'nbt');
    put(mc, 'datapacks/extra/data/dp/structure/tower.nbt', 'nbt');
    // A script naming a pool piece's ID as a registry ID: that occurrence is still an ID.
    put(mc, 'kubejs/server_scripts/x.js', "Item.of('faetouched:village/house/a')");
    const view = h.packView(mc);

    // The pool's locations leave the ID scan; its other strings stay in it.
    const ids = h.collectPackIds(view);
    for (const id of ['minecraft:empty', 'minecraft:oak', 'faetouched:mossy', 'yungsapi:yung_single_element', 'minecraft:list_pool_element']) assert.ok(ids.has(id), `${id} is still an ID`);
    assert.ok(!ids.has('faetouched:village/house/gone') && !ids.has('jarmod:ruin/top') && !ids.has('faetouched:village/house/nested'));
    assert.deepStrictEqual([...ids.get('faetouched:village/house/a')], ['kubejs/server_scripts/x.js']);

    const refs = h.collectTemplateRefs(view);
    assert.deepStrictEqual([...refs.keys()].sort(), ['faetouched:village/house/a', 'faetouched:village/house/gone', 'faetouched:village/house/nested', 'jarmod:ruin/top', 'leftout:hut/x', 'minecraft:village/plains/houses/plains_small_house_1']);
    assert.deepStrictEqual([...h.packTemplates(view)].sort(), ['dp:tower', 'faetouched:village/house/a', 'faetouched:village/house/nested']);

    const files = new Set([...h.packTemplates(view), h.templateIdOf('data/jarmod/structure/ruin/top.nbt'), h.templateIdOf('data/minecraft/structure/village/plains/houses/plains_small_house_1.nbt')]);
    const r = h.resolveTemplates(refs, (id) => files.has(id), new Set(['leftout']));
    assert.strictEqual(r.resolved, 4);
    assert.deepStrictEqual(r.dropped.map((x) => x.id), ['leftout:hut/x']);
    assert.deepStrictEqual(r.missing, [{ id: 'faetouched:village/house/gone', files: [POOL], file: 'data/faetouched/structure/village/house/gone.nbt' }]);

    // The control: the same pool with every piece present resolves completely, so the failure above is the missing file.
    put(mc, 'kubejs/data/faetouched/structure/village/house/gone.nbt', 'nbt');
    const all = new Set([...files, ...h.packTemplates(h.packView(mc))]);
    const ok = h.resolveTemplates(refs, (id) => all.has(id), new Set(['leftout']));
    assert.deepStrictEqual({ resolved: ok.resolved, missing: ok.missing }, { resolved: 5, missing: [] });

    // A pool that is not JSON gives no pieces, and its strings fall back to the ID scan.
    put(mc, POOL, "{ 'location': 'faetouched:village/house/gone' ");
    const broken = h.packView(mc);
    assert.strictEqual(h.collectTemplateRefs(broken).size, 0);
    assert.ok(h.collectPackIds(broken).has('faetouched:village/house/gone'));
  } finally {
    fs.rmSync(root, { recursive: true, force: true });
  }
});

test('findVanillaDataJar: the extra jar NeoForge unpacks, null without one', () => {
  const root = tmp();
  try {
    assert.strictEqual(h.findVanillaDataJar(root), null);
    put(root, 'libraries/net/minecraft/server/1.21.1/server-1.21.1.jar', 'x');
    put(root, 'libraries/net/minecraft/server/1.21.1-20240808.144430/server-1.21.1-20240808.144430-srg.jar', 'x');
    assert.strictEqual(h.findVanillaDataJar(root), null);
    put(root, 'libraries/net/minecraft/server/1.21.1-20240808.144430/server-1.21.1-20240808.144430-extra.jar', 'x');
    assert.strictEqual(h.findVanillaDataJar(root), path.join(root, 'libraries', 'net', 'minecraft', 'server', '1.21.1-20240808.144430', 'server-1.21.1-20240808.144430-extra.jar'));
  } finally {
    fs.rmSync(root, { recursive: true, force: true });
  }
});

// ---- every run's machine folder: made new, the pack's committed files copied, the overlay on top (B-062)

async function testAsync(name, fn) {
  try {
    await fn();
    passed++;
  } catch (e) {
    console.error(`FAIL ${name}\n  ${e.message}`);
    process.exitCode = 1;
  }
}

const MACHINES = 'ldlib2/assets/mbd2/create_machine';
const leftovers = ['ldlib2/assets/mbd2/machine/h4_machine.sm', 'ldlib2/assets/mbd2/machine/spike_machine.sm', `${MACHINES}/stale_vent.cm`, `${MACHINES}/gas_vent.cm`];
// A scratch server as earlier runs left it, and a pack whose committed machine folder holds only the vent.
function staleScratch() {
  const root = tmp();
  const scratch = path.join(root, 'scratch');
  const server = path.join(scratch, 'server');
  put(scratch, '.faetouched-headless', 'marker');
  for (const rel of leftovers) put(server, rel, 'old');
  const pack = path.join(root, 'pack');
  put(pack, `minecraft/${MACHINES}/gas_vent.cm`, 'committed');
  put(pack, 'minecraft/kubejs/server_scripts/x.js', '');
  return { root, scratch, server, pack, opts: { scratch, pack, pins: { files: new Map() }, extraMods: [] } };
}

const runAsync = (async () => {
  await testAsync('takeSlotNoClient: a client seen once the slot is held sends the run back to its old place; --no-wait stops at once', async () => {
    const queue = (opens) => {
      const c = { at: [], sleeps: 0, sleep: async () => { c.sleeps++; } };
      c.take = async (opts, kind, command, after, port, keep, ticketAt) => {
        c.at.push(ticketAt);
        if (c.at.length <= opens) throw Object.assign(new Error('a Minecraft client seems to be running'), { clientOpen: true, ticketAt: 4000 });
        return 'slot';
      };
      return c;
    };
    const twice = queue(2);
    assert.strictEqual(await h.takeSlotNoClient({}, 'bare', undefined, twice), 'slot');
    assert.deepStrictEqual([twice.at, twice.sleeps], [[undefined, 4000, 4000], 2]);
    const none = queue(1);
    await assert.rejects(h.takeSlotNoClient({ noWait: true }, 'bare', undefined, none), /seems to be running/);
    assert.strictEqual(none.at.length, 1);
    const broken = { take: async () => { throw new Error('could not check'); } };
    await assert.rejects(h.takeSlotNoClient({}, 'bare', undefined, broken), /could not check/);
  });

  await testAsync('prepare: a plain run gets the committed machine files and none of the leftovers (with a control)', async () => {
    const s = staleScratch();
    try {
      put(s.pack, 'minecraft/ldlib2/assets/mbd2/multiblock/press.mb', 'drawing');
      put(s.pack, 'minecraft/ldlib2/assets/mbd2/predicate/press/frame.predicate.nbt', 'frame');
      // a multiblock behind a gate that is open in this checkout: its files stay here
      put(s.pack, 'mbd2/machines/press.json', '{ "kind": "multiblock", "name": "press" }');
      put(s.pack, 'mbd2/machines/shut_press.json', '{ "kind": "multiblock", "name": "shut_press", "gate": "local/shut.json" }');
      put(s.pack, 'minecraft/ldlib2/assets/mbd2/multiblock/shut_press.mb', 'drawing');
      put(s.pack, 'minecraft/ldlib2/assets/mbd2/predicate/shut_press/frame.predicate.nbt', 'frame');
      // The control: the leftovers are there before the run's preparation.
      for (const rel of leftovers) assert.ok(fs.existsSync(path.join(s.server, rel)), `${rel} planted`);
      const prep = await h.prepare(s.opts, { decisions: [] });
      assert.deepStrictEqual(prep.machines, ['gas_vent.cm', 'press.mb']);
      assert.strictEqual(fs.readFileSync(path.join(s.server, 'ldlib2/assets/mbd2/predicate/press/frame.predicate.nbt'), 'utf8'), 'frame');
      assert.ok(!fs.existsSync(path.join(s.server, 'ldlib2/assets/mbd2/predicate/shut_press')));
      assert.strictEqual(fs.readFileSync(path.join(s.server, MACHINES, 'gas_vent.cm'), 'utf8'), 'committed');
      for (const rel of leftovers.filter((r) => !r.endsWith('/gas_vent.cm'))) assert.ok(!fs.existsSync(path.join(s.server, rel)), `${rel} is gone`);
      assert.ok(!fs.existsSync(path.join(s.server, 'ldlib2/assets/mbd2/machine')));
      // A pinned machine file (changed on disk, committed version wanted) is written over the working copy.
      s.opts.pins.files.set(`${MACHINES}/gas_vent.cm`, Buffer.from('head'));
      assert.deepStrictEqual((await h.prepare(s.opts, { decisions: [] })).machines, ['gas_vent.cm', 'press.mb']);
      assert.strictEqual(fs.readFileSync(path.join(s.server, MACHINES, 'gas_vent.cm'), 'utf8'), 'head');
    } finally {
      fs.rmSync(s.root, { recursive: true, force: true });
    }
  });

  await testAsync('prepare: the pack\'s trees folder is copied and an earlier run\'s is not kept (issue 85)', async () => {
    const s = staleScratch();
    try {
      const rel = 'trees/dynamictrees/world_gen/default.json';
      put(s.pack, `minecraft/${rel}`, 'committed');
      put(s.server, 'trees/dynamictrees/world_gen/stale.json', 'old');
      const prep = await h.prepare(s.opts, { decisions: [] });
      assert.ok(prep.copy.folders.includes('trees'));
      assert.strictEqual(fs.readFileSync(path.join(s.server, rel), 'utf8'), 'committed');
      assert.ok(!fs.existsSync(path.join(s.server, 'trees/dynamictrees/world_gen/stale.json')), 'the stale file is gone');
    } finally {
      fs.rmSync(s.root, { recursive: true, force: true });
    }
  });

  await testAsync('prepare: an overlay\'s ldlib2 files arrive after the folder is made new, so they survive', async () => {
    const s = staleScratch();
    try {
      const overlay = path.join(s.root, 'overlay');
      put(overlay, 'ldlib2/assets/mbd2/machine/h4_machine.sm', 'gated test machine');
      put(overlay, `${MACHINES}/h4_kinetic.cm`, 'gated kinetic');
      s.opts.overlay = overlay;
      const prep = await h.prepare(s.opts, { decisions: [] });
      assert.strictEqual(fs.readFileSync(path.join(s.server, 'ldlib2/assets/mbd2/machine/h4_machine.sm'), 'utf8'), 'gated test machine');
      assert.ok(!fs.existsSync(path.join(s.server, 'ldlib2/assets/mbd2/machine/spike_machine.sm')));
      assert.deepStrictEqual(prep.machines, ['gas_vent.cm', 'h4_kinetic.cm']);
    } finally {
      fs.rmSync(s.root, { recursive: true, force: true });
    }
  });
})();

// ---- hold (B-121)

test('hold: parseArgs takes --port and knows whether --timeout and --tier were given', () => {
  const o = h.parseArgs(['hold', '--port', '25570']);
  assert.strictEqual(o.port, '25570');
  assert.strictEqual(o.timeoutGiven, false);
  assert.strictEqual(o.tierGiven, false);
  assert.strictEqual(h.parseArgs(['hold', '--timeout', '30']).timeoutGiven, true);
  assert.strictEqual(h.parseArgs(['hold', '--tier', 'full']).tierGiven, true);
  assert.strictEqual(h.parseArgs(['hold', '--pack', 'x']).packGiven, true);
  assert.throws(() => h.parseArgs(['run', '--port', '25565']), /--port is for hold only/);
});

test('hold: server.properties keeps the local binding and lets the player in', () => {
  const p = h.holdProperties({ seed: undefined }, 25565);
  const get = (k) => p.filter((l) => l.startsWith(`${k}=`));
  assert.deepStrictEqual(get('server-ip'), ['server-ip=127.0.0.1']);
  assert.deepStrictEqual(get('server-port'), ['server-port=25565']);
  assert.deepStrictEqual(get('white-list'), ['white-list=false']);
  assert.deepStrictEqual(get('online-mode'), ['online-mode=true']);
  assert.deepStrictEqual(get('spawn-protection'), ['spawn-protection=0']);
  assert.deepStrictEqual(get('gamemode'), ['gamemode=survival']);
  assert.deepStrictEqual(get('level-type'), ['level-type=minecraft\\:flat']);
  assert.strictEqual(new Set(p.map((l) => l.split('=')[0])).size, p.length, 'no key twice');
  // An ordinary run's properties are unchanged.
  assert.ok(h.serverProperties({}, 1).includes('white-list=true'));
  assert.ok(!h.serverProperties({}, 1).some((l) => l.startsWith('spawn-protection=')), 'protection stays as the game has it: H14 tests it');
  assert.ok(h.FRESH.includes('ops.json'), 'no run inherits the operators of the one before it in its slot');
});

test('hold: console lines', () => {
  const pre = '[08Dec2026 19:34:14.748] [Server thread/INFO] [net.minecraft.server.players.PlayerList/]: ';
  assert.deepStrictEqual(h.holdLine(`${pre}Steve_1[/127.0.0.1:54321] logged in with entity id 12 at (0.5, -60.0, 0.5)`), { kind: 'login', name: 'Steve_1', address: '127.0.0.1' });
  assert.deepStrictEqual(h.holdLine(`${pre}Steve[/[0:0:0:0:0:0:0:1]:5000] logged in with entity id 1 at (0, 0, 0)`).address, '0:0:0:0:0:0:0:1');
  // Only PlayerList's line counts: a chat line or another logger saying the same is not a login.
  assert.strictEqual(h.holdLine('[x] [Server thread/INFO] [minecraft/MinecraftServer]: Steve[/127.0.0.1:1] logged in with entity id 1'), null);
  assert.deepStrictEqual(h.holdLine(`${pre}Steve lost connection: Disconnected`), { kind: 'lost', who: 'Steve', reason: 'Disconnected' });
  assert.strictEqual(h.holdLine(`${pre}Disconnecting Steve (/127.0.0.1:1): Outdated client`).kind, 'lost');
  assert.deepStrictEqual(h.holdLine('[x] [Server thread/INFO] [minecraft/DedicatedServer]: Done (61.204s)! For help, type "help"'), { kind: 'done', seconds: 61.204 });
  assert.strictEqual(h.holdLine('[x] [Netty/WARN] [neoforge/NetworkRegistry]: Received a modded payload with an unknown or unaccepted channel; disconnecting.').kind, 'network');
  assert.strictEqual(h.holdLine('[x] [Netty/INFO] [neoforge/NetworkRegistry]: negotiation done'), null);
  assert.strictEqual(h.holdLine(`${pre}<Steve> hello`), null);
  assert.strictEqual(h.holdLine('no brackets at all'), null);
  // A name that is not a plain account name is never matched as a login (it would be sent to the console as op <name>).
  assert.strictEqual(h.holdLine(`${pre}a b[/127.0.0.1:1] logged in with entity id 1`), null);
  assert.ok(h.isLocalAddress('127.0.0.1') && !h.isLocalAddress('192.168.1.5'));
  assert.strictEqual(h.lostName('com.mojang.authlib.GameProfile@1[id=x,name=Steve,properties={}]'), 'Steve');
  assert.strictEqual(h.lostName('Steve (/127.0.0.1:50123)'), 'Steve');
  assert.strictEqual(h.lostName('/127.0.0.1:50123'), '/127.0.0.1:50123');
});

test('hold: the report redacts names', () => {
  const r = h.makeRedactor();
  r.add('Steve');
  r.add('Steve');
  r.add('not a name!');
  assert.strictEqual(r.redact('Steve lost connection; Steve again'), 'player 1 lost connection; player 1 again');
  assert.strictEqual(r.names.size, 1);
  assert.strictEqual(r.redact('GameProfile[id=069a79f4-44e9-4726-a5be-fca90e38aaf5,name=Steve]'), 'GameProfile[id=(account id),name=player 1]');
  assert.strictEqual(r.redact('id 069a79f444e94726a5befca90e38aaf5'), 'id (account id)');
});

test('hold: VarInts and the status packets', () => {
  for (const n of [0, 1, 127, 128, 255, 25565, 767, 2097151, 2147483647]) assert.strictEqual(h.readVarInt(h.varInt(n), 0).value, n);
  assert.deepStrictEqual([...h.varInt(300)], [0xac, 0x02]);
  assert.strictEqual(h.readVarInt(Buffer.from([0x80]), 0), null);
  const req = h.statusRequest('127.0.0.1', 25565);
  const len = h.readVarInt(req, 0);
  assert.strictEqual(req[len.pos], 0x00); // handshake id
  assert.deepStrictEqual([...req.slice(-2)], [0x01, 0x00]); // the status request
  const json = Buffer.from(JSON.stringify({ version: { name: '1.21.1', protocol: 767 } }));
  const body = Buffer.concat([h.varInt(0), h.varInt(json.length), json]);
  const whole = Buffer.concat([h.varInt(body.length), body]);
  assert.strictEqual(h.parseStatusResponse(whole.slice(0, whole.length - 3)), null);
  assert.strictEqual(h.parseStatusResponse(whole).version.protocol, 767);
});

test('hold: server processes are told from clients and Gradle', () => {
  const ps = [
    { pid: 1, name: 'java.exe', cmd: 'java -Xmx6G @libraries/net/neoforged/neoforge/21.1.265/win_args.txt nogui' },
    { pid: 2, name: 'javaw.exe', cmd: 'javaw -Xmx12000m -cp ... --assetIndex 17 --launchTarget neoforgeclient' },
    { pid: 3, name: 'java.exe', cmd: 'java -cp gradle-wrapper.jar org.gradle.wrapper.GradleWrapperMain' },
  ];
  assert.deepStrictEqual(h.findServerProcesses(ps).map((p) => p.pid), [1]);
});

const runHoldAsync = runAsync.then(async () => {
  const fs = require('fs');
  const os = require('os');
  const net = require('net');
  const root = tempDir('hold-test-');
  try {
    // The game's log is read from where it stood, and from the start once the game starts a new one.
    const log = path.join(root, 'latest.log');
    fs.writeFileSync(log, '[1] Connecting to 127.0.0.1, 25565\n');
    const tail = h.makeLogTail(log);
    assert.deepStrictEqual(tail(), []);
    fs.appendFileSync(log, '[2] nothing\n[3] Client disconnected with reason: x\n[4] part');
    assert.deepStrictEqual(tail(), ['[3] Client disconnected with reason: x']);
    fs.writeFileSync(log, '[5] Connecting to 127.0.0.1, 25565\n');
    assert.deepStrictEqual(tail(), ['[5] Connecting to 127.0.0.1, 25565']);
    passed++;

    // A lock with a live process refuses; one whose processes are gone is removed.
    fs.writeFileSync(path.join(root, '.faetouched-headless'), '');
    const opts = { scratch: root };
    // A live pid counts only while its command line is the tool's (or a server's): Windows reuses pids.
    const asTool = () => '"C:/Program Files/nodejs/node.exe" tools/headless-test.js hold --port 25565';
    const asOther = () => 'C:/Windows/notepad.exe';
    const unreadable = () => null;
    fs.writeFileSync(path.join(root, 'hold.json'), JSON.stringify({ toolPid: process.pid, serverPid: null, port: 25565, started: 'now' }));
    assert.throws(() => h.checkNoHold(opts, asTool), /a held server is up .*headless-test\.js stop/);
    assert.throws(() => h.checkNoHold(opts, unreadable), /a held server is up/); // can't tell: the safe side
    assert.deepStrictEqual(h.holdAlive({ toolPid: process.pid, serverPid: process.pid }, () => 'java -Xmx6G @libraries/net/neoforged/neoforge/21.1.265/win_args.txt nogui'), { tool: false, server: true });
    h.checkNoHold(opts, asOther);
    assert.strictEqual(fs.existsSync(path.join(root, 'hold.json')), false, 'a lock whose pid now belongs to another program is a leftover');
    fs.writeFileSync(path.join(root, 'hold.json'), JSON.stringify({ toolPid: 999999991, serverPid: 999999992, port: 25565, started: 'then' }));
    h.checkNoHold(opts);
    assert.strictEqual(fs.existsSync(path.join(root, 'hold.json')), false);
    passed++;

    // A port something listens on is taken; a free one is free; the ping fails cleanly on a non-Minecraft listener.
    const srv = net.createServer((s) => s.end());
    await new Promise((r) => srv.listen(0, '127.0.0.1', r));
    const port = srv.address().port;
    assert.match(await h.portState(port), /already answers/);
    const ping = await h.statusPing('127.0.0.1', port, 3000);
    assert.strictEqual(ping.ok, false);
    // srv.close's callback never came here (Node exited with nothing left to wait on, 2026-12-08): close, then wait a moment.
    srv.close();
    await new Promise((r) => setTimeout(r, 300));
    assert.strictEqual(await h.portState(port), 'free');
    passed++;
  } catch (e) {
    console.error(`FAIL hold (async)\n  ${e.stack}`);
    process.exitCode = 1;
  } finally {
    fs.rmSync(root, { recursive: true, force: true });
  }
});

// Bare runs whose game goes over midnight, with a stand-in for the server that keeps its logs as log4j does: what lies there
// when it starts, and what it has when the day ends, is packed under the date.
const runMidnight = Promise.all([runHoldAsync, runPortCases]).then(async () => {
  const { EventEmitter } = require('events');
  const server = (before) => (exe, args, { cwd }) => {
    const dir = path.join(cwd, 'logs');
    const latest = path.join(dir, 'latest.log');
    fs.mkdirSync(dir, { recursive: true });
    const pack = () => {
      const n = fs.readdirSync(dir).filter((x) => x.startsWith('2026-12-29-')).length + 1;
      fs.writeFileSync(path.join(dir, `2026-12-29-${n}.log.gz`), zipped(fs.readFileSync(latest)));
    };
    if (fs.existsSync(latest)) pack();
    fs.writeFileSync(latest, `[23:59] [main/INFO] [x/]: Mod List:\n\t\tMinecraft 1.21.1 (minecraft)\n\t\tNeoForge 21.1.268 (neoforge)\n${before}`);
    pack();
    fs.writeFileSync(latest, '[00:00] [Server thread/INFO] [x/]: another day\n');
    const child = Object.assign(new EventEmitter(), { stdout: new EventEmitter(), stderr: new EventEmitter(), stdin: new EventEmitter() });
    for (const s of [child.stdout, child.stderr]) s.setEncoding = () => s;
    child.stdin.write = (text) => setImmediate(() => (text === 'stop\n' ? child.emit('close', 0) : child.stdout.emit('data', 'row ok\n')));
    setImmediate(() => child.stdout.emit('data', 'Done (1.0s)! For help\n'));
    return child;
  };
  const say = console.log;
  try {
    for (const [name, before, then, failed] of [
      ['one start', '', false, []],
      ['an error before midnight', '[23:59] [main/FATAL] [x/]: Mod loading has failed\n', false, ['Mods load on a bare server']],
      ['two starts', '', true, []],
    ]) {
      const scratch = tempDirTillExit('midnight-');
      fs.writeFileSync(path.join(scratch, '.faetouched-headless'), '');
      const serverDir = path.join(scratch, 'server');
      fs.mkdirSync(serverDir);
      const row = h.parseCommands('[{ "cmd": "row", "waitFor": "row ok" }]');
      const opts = { scratch, serverDir, slot: { slot: 'none', update() {} }, memory: 1, timeout: 1, bare: true, extraMods: [], allowClient: true, pack: scratch };
      const said = [];
      console.log = (x) => said.push(x);
      standIn = server(before);
      const code = await h.bareInSlot(opts, { minecraft: '1.21.1', neoforge: '21.1.268' }, { exe: 'java', args: [], major: 21 }, [], row, then ? row : null);
      console.log = say;
      standIn = null;
      assert.deepStrictEqual(said.join('\n').split('\n').filter((l) => /^FAIL/.test(l)).map((l) => l.replace(/^FAIL +([^:]+):.*$/, '$1')), failed, `${name}:\n${said.join('\n')}`);
      assert.strictEqual(code, failed.length ? 1 : 0, name);
      // The second start's log is its own: nothing of the first is read for it, and the first's is kept.
      assert.strictEqual(h.readServerLog(serverDir).match(/Mod List:/g).length, 1, name);
      assert.strictEqual(fs.existsSync(path.join(serverDir, 'logs-first', 'latest.log')), then, name);
    }
    passed++;
  } catch (e) {
    console.log = say;
    console.error(`FAIL a run over midnight\n  ${e.stack}`);
    process.exitCode = 1;
  } finally {
    standIn = null;
  }
});

Promise.all([runHoldAsync, runPortCases, runMidnight]).then(() => console.log(`${passed} tests passed${process.exitCode ? ', some failed' : ''}`));
