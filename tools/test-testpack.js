// Tests tools/testpack.js's pieces on small inputs. Run with: node tools/test-testpack.js
const assert = require('assert');
const { parseToml, tomlString, parseCsvLine, matches, metafile, indexToml, packToml, zipFiles, instanceCfg, checkRequiredCustomMods } = require('./testpack');
const { readEntries, readEntry } = require('./jar');

let passed = 0;
function test(name, fn) { fn(); passed++; console.log('ok - ' + name); }

// Prism writes single quotes, double quotes when the text holds an apostrophe,
// multi-line arrays and array tables.
const prismUrl = `filename = 'addonslib-neoforge-1.21.1-1.14.jar'
name = 'Addons Lib'
side = ''
x-prismlauncher-loaders = [ 'neoforge' ]
x-prismlauncher-mc-versions = [
    '1.21',
    '1.21.1',
]

[download]
hash = 'abc123'
hash-format = 'sha512'
mode = 'url'
url = 'https://cdn.modrinth.com/data/x/versions/y/addonslib.jar'

[update.modrinth]
mod-id = 'cl5ec0Qm'
version = '7SEGJEQj'
`;

const prismCf = `filename = "Explorer's Compass Enhance-1.21.1-neoforge-2.0.1.jar"
name = "Explorer's Compass Enhance"
side = 'server'

[download]
hash = '77b7'
hash-format = 'sha1'
mode = 'metadata:curseforge'
url = ''

[update.curseforge]
file-id = 9309130
project-id = 1649198

[[x-prismlauncher-dependencies]]
addonId = '404465'
type = 'REQUIRED'

[[x-prismlauncher-dependencies]]
addonId = '419699'
type = 'OPTIONAL'
`;

test('parses Prism url metafiles, multi-line arrays included', () => {
  const t = parseToml(prismUrl);
  assert.strictEqual(t.side, '');
  assert.deepStrictEqual(t['x-prismlauncher-mc-versions'], ['1.21', '1.21.1']);
  assert.strictEqual(t.download.url, 'https://cdn.modrinth.com/data/x/versions/y/addonslib.jar');
  assert.strictEqual(t.update.modrinth['mod-id'], 'cl5ec0Qm');
});

test('parses CurseForge metafiles with array tables and apostrophes', () => {
  const t = parseToml(prismCf);
  assert.strictEqual(t.name, "Explorer's Compass Enhance");
  assert.strictEqual(t.update.curseforge['file-id'], 9309130);
  assert.strictEqual(t['x-prismlauncher-dependencies'].length, 2);
});

test('rejects lines it does not understand', () => {
  assert.throws(() => parseToml('key = 1.5'), /not understood/);
});

test('url metafile: side both, Prism keys dropped, round-trips', () => {
  const out = metafile(parseToml(prismUrl), null);
  assert.ok(!out.includes('x-prismlauncher'));
  const back = parseToml(out);
  assert.strictEqual(back.side, 'both');
  assert.strictEqual(back.download['hash-format'], 'sha512');
  assert.strictEqual(back.update.modrinth.version, '7SEGJEQj');
});

test('CurseForge metafile keeps mode and IDs, no url line', () => {
  const out = metafile(parseToml(prismCf), null);
  const back = parseToml(out);
  assert.strictEqual(back.download.mode, 'metadata:curseforge');
  assert.strictEqual(back.download.url, undefined);
  assert.strictEqual(back.update.curseforge['project-id'], 1649198);
  assert.strictEqual(back.filename, "Explorer's Compass Enhance-1.21.1-neoforge-2.0.1.jar");
});

test('a Modrinth swap replaces the CurseForge download', () => {
  const swap = { url: 'https://cdn.modrinth.com/a.jar', sha512: 'ff', projectId: 'P', versionId: 'V' };
  const back = parseToml(metafile(parseToml(prismCf), swap));
  assert.strictEqual(back.download.url, 'https://cdn.modrinth.com/a.jar');
  assert.strictEqual(back.download.mode, undefined);
  assert.strictEqual(back.update.curseforge, undefined);
  assert.strictEqual(back.update.modrinth['mod-id'], 'P');
});

test('tomlString escapes quotes and backslashes', () => {
  assert.strictEqual(parseToml('a = ' + tomlString('x"y\\z')).a, 'x"y\\z');
});

test('CSV lines with quoted commas', () => {
  assert.deepStrictEqual(parseCsvLine('"a,b","c""d",""'), ['a,b', 'c"d', '']);
});

test('include, exclude and preserve patterns', () => {
  assert.ok(matches('minecraft/config/jade/x.json', ['minecraft/config/jade/**']));
  assert.ok(matches('minecraft/config/a.toml', ['minecraft/config/']));
  assert.ok(!matches('minecraft/config2/a.toml', ['minecraft/config/']));
  assert.ok(matches('minecraft/icon.png', ['minecraft/icon.png']));
  assert.ok(!matches('minecraft/icon.png.bak', ['minecraft/icon.png']));
});

test('index and pack files parse and agree on the index hash', () => {
  const crypto = require('crypto');
  const idx = indexToml([
    { path: 'mods/b.pw.toml', data: Buffer.from('x'), metafile: true },
    { path: 'config/a.toml', data: Buffer.from('y'), preserve: true },
  ]);
  const t = parseToml(idx);
  assert.strictEqual(t['hash-format'], 'sha256');
  assert.deepStrictEqual(t.files.map(f => f.file), ['config/a.toml', 'mods/b.pw.toml']);
  assert.strictEqual(t.files[0].preserve, true);
  assert.strictEqual(t.files[1].metafile, true);
  const pack = parseToml(packToml({ name: 'P', author: 'A', version: '1', indexData: Buffer.from(idx), minecraft: '1.21.1', neoforge: '21.1.265' }));
  assert.strictEqual(pack.index.hash, crypto.createHash('sha256').update(idx).digest('hex'));
  assert.strictEqual(pack.versions.neoforge, '21.1.265');
});

test('the instance zip reads back with forward-slash names', () => {
  const zip = zipFiles([['instance.cfg', Buffer.from('a')], ['minecraft/x.jar', Buffer.from('hello hello hello')]]);
  const entries = readEntries(zip);
  assert.deepStrictEqual(entries.map(e => e.name), ['instance.cfg', 'minecraft/x.jar']);
  assert.strictEqual(readEntry(zip, entries[1]).toString(), 'hello hello hello');
});

test('instance.cfg runs the bootstrap before launch with the pack URL', () => {
  const cfg = instanceCfg({ instanceName: 'T', packUrl: 'https://example.invalid/pack.toml', memoryMb: 8192 });
  assert.ok(cfg.includes('OverrideCommands=true'));
  // Qt INI quoting: the value is quoted and its inner quotes escaped.
  assert.ok(cfg.includes('PreLaunchCommand="\\"$INST_JAVA\\" -jar packwiz-installer-bootstrap.jar https://example.invalid/pack.toml"'));
  assert.ok(cfg.includes('MaxMemAlloc=8192'));
});

test('checkRequiredCustomMods passes when every active suite mod and Faetouched Fixes are bundled', () => {
  const sampleMods = [
    { id: 'heddle', name: 'Heddle' },
    { id: 'qualia', name: 'Qualia' },
    { id: 'effluvia', name: 'Effluvia', notInstalled: 'unbuilt' },
  ];
  checkRequiredCustomMods([
    { path: 'mods/heddle-0.21.0.jar' },
    { path: 'mods/qualia-0.9.2.jar' },
    { path: 'mods/faetouched_fixes-1.17.0.jar' },
  ], sampleMods);
});

test('checkRequiredCustomMods rejects a release missing an active suite mod', () => {
  const sampleMods = [{ id: 'heddle', name: 'Heddle' }, { id: 'lode', name: 'Lode' }];
  assert.throws(
    () => checkRequiredCustomMods([{ path: 'mods/heddle-0.21.0.jar' }, { path: 'mods/faetouched_fixes-1.17.0.jar' }], sampleMods),
    /missing active systems suite mod\(s\): lode/
  );
});

test('checkRequiredCustomMods rejects a release missing Faetouched Fixes', () => {
  const sampleMods = [{ id: 'heddle', name: 'Heddle' }];
  assert.throws(
    () => checkRequiredCustomMods([{ path: 'mods/heddle-0.21.0.jar' }], sampleMods),
    /missing Faetouched Fixes/
  );
});

console.log(`${passed} tests passed`);
