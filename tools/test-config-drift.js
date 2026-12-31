// Tests tools/config-drift.js: the parsers, the comparison, the mod mapping,
// and one whole run on a git repository and a jar built here.
// Run with: node tools/test-config-drift.js
const assert = require('assert');
const fs = require('fs');
const { tempDir } = require('./temp.js');
const path = require('path');
const zlib = require('zlib');
const { spawnSync } = require('child_process');
const { CLOSED } = require('./closed-jars');
const { analyse, classStrings, diffKeys, mapFile, parseConfig, readModlist, report } = require('./config-drift');

let passed = 0;
let failed = 0;
const test = (name, fn) => {
  try {
    fn();
    passed++;
  } catch (err) {
    failed++;
    console.log(`FAILED ${name}: ${err.message}`);
  }
};
const obj = (keys) => Object.fromEntries([...keys].map(([k, v]) => [k, v.value]));

// ------------------------------------------------------------ parsers
test('toml: tables, comments, defaults, quoted keys', () => {
  const keys = parseConfig(
    'a.toml',
    ['#top', '[general]', '\t#How many', '\t# Default: 5', '\t# Range: 0 ~ 10', '\tcount = 7 # trailing', '\tname = "a # b"', '', '["Odd Table".inner]', '\t"Enable Titles" = true'].join('\r\n')
  );
  assert.deepStrictEqual(obj(keys), { 'general.count': '7', 'general.name': '"a # b"', 'Odd Table.inner.Enable Titles': 'true' });
  assert.strictEqual(keys.get('general.count').def, '5');
  assert.strictEqual(keys.get('general.name').def, undefined);
});

test('toml: a list over several lines is one value, and a [ inside it is no table', () => {
  const keys = parseConfig('a.toml', 'list = [\n  "a",\n  ["b"], # why\n  "c]"\n]\nafter = 1\n[t]\nx = """\n[not.a.table]\n"""\ny = 2\n');
  assert.strictEqual(keys.get('list').value, '[ "a", ["b"], "c]" ]');
  assert.deepStrictEqual([...keys.keys()], ['list', 'after', 't.x', 't.y']);
});

test('json: comments, bare keys, single quotes, trailing commas; lists are leaves', () => {
  const keys = parseConfig('a.json5', "// head\n{ a: { b: 1, 'c': [1, 2,], }, /* x */ \"d\": 'e', f: +.5, g: {}, }");
  assert.deepStrictEqual(obj(keys), { 'a.b': '1', 'a.c': '[1,2]', d: '"e"', f: '0.5', g: '{}' });
  assert.deepStrictEqual(obj(parseConfig('a.json', '[1, 2]')), { '(root)': '[1,2]' });
  assert.strictEqual(parseConfig('a.json', '').size, 0);
  assert.throws(() => parseConfig('a.json', '{ "a": '), /unexpected end/);
});

test('properties and ini: sections, escaped separators, default comments', () => {
  assert.deepStrictEqual(obj(parseConfig('a.properties', '# note\nmixin.chunk.no_locking=false\nmod\\:sound: 0.5\nplain\n')), {
    'mixin.chunk.no_locking': 'false',
    'mod:sound': '0.5',
  });
  const ini = parseConfig('a.ini', '[search]\n\t# Default Value: false\n\tlowMemory = true\n');
  assert.strictEqual(ini.get('search.lowMemory').value, 'true');
  assert.strictEqual(ini.get('search.lowMemory').def, 'false');
});

test('a format that is not read gives null', () => {
  assert.strictEqual(parseConfig('notes.txt', 'a=b'), null);
});

// ------------------------------------------------------------ compare
test('diffKeys: appeared, vanished, default changed, value changed', () => {
  const before = parseConfig('a.toml', '# Default: 0.75\nchance = 0.75\nold = 1\nsame = 2\nmine = 9\n');
  const after = parseConfig('a.toml', '# Default: 0.4\nchance = 0.75\nnew = 3\nsame = 2\nmine = 1\n');
  const d = diffKeys(before, after);
  assert.deepStrictEqual(d.appeared.map((k) => k.key), ['new']);
  assert.deepStrictEqual(d.vanished.map((k) => k.key), ['old']);
  assert.deepStrictEqual(d.defaultChanged, [{ key: 'chance', from: '0.75', to: '0.4', value: '0.75', kept: true }]);
  assert.deepStrictEqual(d.valueChanged, [{ key: 'mine', from: '9', to: '1' }]);
});

// ------------------------------------------------------------ mapping
test('mapFile: exact, suffix, folder; never a bare prefix', () => {
  const mods = readModlist('"name","mod_ids","version","enabled","file"\n"Create","create","6.0.10","True","create.jar"\n"Every Compat","everycomp","2.11","True","ec.jar"\n"Antique Atlas","antique_atlas","1","False","aa.jar"\n"What Are They Up To","watut","1","True","w.jar"\n');
  assert.deepStrictEqual(mapFile('create-common.toml', mods), { id: 'create', how: 'suffix' });
  assert.deepStrictEqual(mapFile('create.toml', mods), { id: 'create', how: 'exact' });
  assert.deepStrictEqual(mapFile('everycomp-entries.toml', mods), { id: 'everycomp', how: 'suffix' });
  assert.deepStrictEqual(mapFile('antique-atlas.toml', mods), { id: 'antique_atlas', how: 'exact' });
  assert.deepStrictEqual(mapFile('watut/a/b.json', mods), { id: 'watut', how: 'exact' });
  assert.strictEqual(mapFile('create_central_kitchen-client.toml', mods), null);
  assert.strictEqual(mapFile('createsifter-server.toml', mods), null);
  assert.deepStrictEqual(mapFile('createsifter-server.toml', mods, { createsifter: 'create' }), { id: 'create', how: 'map' });
  assert.strictEqual(mods.get('antique_atlas').enabled, false);
});

test('readModlist: the row that names an ID first owns it', () => {
  const mods = readModlist('"name","mod_ids","version","enabled","file"\n"Add-on","addon jei","0.9","False","addon.jar"\n"JEI","jei","19.70","True","jei.jar"\n');
  assert.strictEqual(mods.get('jei').version, '19.70');
  assert.strictEqual(mods.get('addon').version, '0.9');
});

test('readModlist: an enabled row wins over a disabled one with the same ID', () => {
  const mods = readModlist('"name","mod_ids","version","enabled","file"\n"Compass","compass","3.4","False","old.jar"\n"Compass Enhance","compass","2.0","True","new.jar"\n');
  assert.strictEqual(mods.get('compass').version, '2.0');
  assert.strictEqual(mods.get('compass').enabled, true);
});

// ------------------------------------------------------------ a class file
// The smallest class file that holds the given Utf8 constants, with a long
// constant between them: it takes two slots, which a careless reader miscounts.
function classFile(strings) {
  const parts = [Buffer.from([0xca, 0xfe, 0xba, 0xbe, 0, 0, 0, 65])];
  const count = Buffer.alloc(2);
  count.writeUInt16BE(strings.length + 3);
  parts.push(count, Buffer.from([5, 0, 0, 0, 0, 0, 0, 0, 1]));
  for (const s of strings) {
    const b = Buffer.from(s);
    const head = Buffer.alloc(3);
    head[0] = 1;
    head.writeUInt16BE(b.length, 1);
    parts.push(head, b);
  }
  return Buffer.concat(parts);
}

test('classStrings reads Utf8 constants past a two-slot constant', () => {
  const seen = [];
  classStrings(classFile(['maxCount', 'general.speed']), (s) => seen.push(s));
  assert.deepStrictEqual(seen, ['maxCount', 'general.speed']);
  classStrings(Buffer.from('not a class'), () => assert.fail('read a non-class'));
});

// ------------------------------------------------------------ a whole run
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

test('a whole run: baseline, rewrite by the mod, live drift, dead keys, library keys', () => {
  const repo = tempDir('config-drift-');
  try {
    const git = (...args) => {
      const r = spawnSync('git', ['-C', repo, '-c', 'user.name=t', '-c', 'user.email=t@example.invalid', '-c', 'core.hooksPath=/dev/null', '-c', 'commit.gpgsign=false', ...args], { encoding: 'utf8' });
      if (r.status !== 0) throw new Error(`git ${args.join(' ')}: ${r.stderr}`);
    };
    const write = (rel, text) => {
      fs.mkdirSync(path.dirname(path.join(repo, rel)), { recursive: true });
      fs.writeFileSync(path.join(repo, rel), text);
    };
    const modlist = (version) =>
      `"name","mod_ids","version","enabled","file"\n"Alpha","alpha","${version}","True","alpha.jar"\n"Lib","lib","1","True","lib.jar"\n"Gone","gone","1","False","gone.jar"\n`;
    git('init', '-q');
    // 1: the pack's own choice (speed 9), alpha 1.0.
    write('reference/modlist.csv', modlist('1.0'));
    write('minecraft/config/alpha-common.toml', '[general]\n\t# Default: 5\n\tspeed = 9\n\t# Default: 0.75\n\tchance = 0.75\n\toldName = true\n\tshared = 1\n');
    write('minecraft/config/gone.json', '{ "a": 1 }');
    write('minecraft/config/stranger.toml', 'x = 1\n');
    write('minecraft/config/notes.txt', 'hello');
    git('add', '.');
    git('commit', '-q', '-m', 'one');
    // 2: alpha 2.0 rewrites its file: a default changes, a key is renamed.
    write('reference/modlist.csv', modlist('2.0'));
    write('minecraft/config/alpha-common.toml', '[general]\n\t# Default: 5\n\tspeed = 9\n\t# Default: 0.4\n\tchance = 0.75\n\tnewName = true\n\tshared = 1\n');
    git('add', '.');
    git('commit', '-q', '-m', 'two');
    // Live: one more key, not committed. The jar knows speed, chance, newName;
    // `shared` only the library; `ghost` nobody.
    write('minecraft/config/alpha-common.toml', '[general]\n\t# Default: 5\n\tspeed = 9\n\t# Default: 0.4\n\tchance = 0.75\n\tnewName = true\n\tshared = 1\n\tghost = 2\n');
    fs.mkdirSync(path.join(repo, 'minecraft/mods'), { recursive: true });
    fs.writeFileSync(path.join(repo, 'minecraft/mods/alpha.jar'), zip([['a/Config.class', classFile(['speed', 'general.chance', 'new_name'])], ['data/alpha/alpha-common.toml', 'trap = 1\n']]));
    fs.writeFileSync(path.join(repo, 'minecraft/mods/lib.jar'), zip([['l/Lib.class', classFile(['shared'])]]));
    write('minecraft/config/untracked.toml', 'y = 1\n');
    write('minecraft/config/alpha-common-1.toml.bak', 'y = 1\n');

    const result = analyse({ repo, live: repo });
    const alpha = result.files.find((e) => e.file.endsWith('alpha-common.toml'));
    assert.strictEqual(alpha.mod, 'alpha');
    assert.strictEqual(alpha.baseline.subject, 'one');
    assert.strictEqual(alpha.baseline.version, '1.0');
    assert.strictEqual(alpha.versionNow, '2.0');
    assert.deepStrictEqual(alpha.rewrites.map((c) => c.subject), ['two']);
    assert.strictEqual(alpha.liveState, 'changed since the last commit');
    assert.deepStrictEqual(alpha.diff.appeared.map((k) => k.key), ['general.newName', 'general.ghost']);
    assert.deepStrictEqual(alpha.diff.vanished.map((k) => k.key), ['general.oldName']);
    assert.deepStrictEqual(alpha.diff.defaultChanged.map((k) => [k.key, k.from, k.to, k.kept]), [['general.chance', '0.75', '0.4', true]]);
    assert.deepStrictEqual(alpha.jar.nowhere, ['general.ghost']);
    assert.deepStrictEqual(alpha.jar.elsewhere, [{ key: 'general.shared', jar: 'lib.jar' }]);
    assert.strictEqual(alpha.shipped, undefined, 'a file under data/ is no default config');
    assert.deepStrictEqual(result.orphans, [{ file: 'minecraft/config/gone.json', mod: 'gone', why: 'disabled' }]);
    assert.deepStrictEqual(result.unmapped, ['minecraft/config/notes.txt', 'minecraft/config/stranger.toml']);
    assert.deepStrictEqual(result.unparsed, ['minecraft/config/notes.txt']);
    assert.deepStrictEqual(result.untracked, ['minecraft/config/untracked.toml']);
    assert.deepStrictEqual(result.backups, ['minecraft/config/alpha-common-1.toml.bak']);
    assert.deepStrictEqual(result.jarsMissing, ['gone.jar']);

    // The same mod on the list of closed jars: its code is not read, so none of its keys is called unknown.
    CLOSED.push({ mod: 'alpha', why: 'a test' });
    try {
      fs.writeFileSync(path.join(repo, 'minecraft/mods/alpha.jar'), zip([['a/Config.class', classFile(['speed'])], ['META-INF/neoforge.mods.toml', '[[mods]]\nmodId = "alpha"\n']]));
      const shut = analyse({ repo, live: repo });
      assert.strictEqual(shut.files.find((e) => e.file.endsWith('alpha-common.toml')).jar, undefined);
      assert.deepStrictEqual([shut.jarsRead, shut.jarsSearched], [result.jarsRead - 1, 0]);
      assert.match(report(shut), /left closed, so their unknown keys are not told \(1\): `alpha\.jar` \(a test\)/);
    } finally {
      CLOSED.pop();
    }

    const text = report(result);
    assert.match(text, /Mod `alpha`: 1\.0 to 2\.0\. Baseline: [0-9a-f]{7} \(\d{4}-\d\d-\d\d\), rewritten with the mod in [0-9a-f]{7}/);
    assert.match(text, /`general\.chance`: default `0\.75` to `0\.4`; the file has `0\.75`, the value it had before/);
    assert.match(text, /alpha-common\.toml` \(`alpha`, 1 of 5\): `general\.ghost`/);

    // A file with no version change keeps its last commit as the baseline.
    const stranger = result.files.find((e) => e.file.endsWith('stranger.toml'));
    assert.strictEqual(stranger.baseline.subject, 'one');
    assert.strictEqual(stranger.diff.appeared.length, 0);
  } finally {
    fs.rmSync(repo, { recursive: true, force: true });
  }
});

console.log(`${passed} passed, ${failed} failed`);
process.exitCode = failed ? 1 : 0;
