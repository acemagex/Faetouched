// Tests tools/jar.js on zips built here, then checks it against a real jar if
// there is one. Run with: node tools/test-jar.js
const assert = require('assert');
const fs = require('fs');
const { tempDir } = require('./temp.js');
const path = require('path');
const zlib = require('zlib');
const { findJar, grepExit, modsFolder, readEntries, readEntry, searchRegex, searchZip } = require('./jar');
const { execFileSync, spawnSync } = require('child_process');

// A minimal zip writer: stored and deflated entries, folders at any depth.
function zip(files) {
  const locals = [];
  const central = [];
  let offset = 0;
  for (const [name, content, method = 8] of files) {
    const raw = Buffer.from(content);
    const data = method === 8 ? zlib.deflateRawSync(raw) : raw;
    const nameBuf = Buffer.from(name);
    const local = Buffer.alloc(30);
    local.writeUInt32LE(0x04034b50, 0);
    local.writeUInt16LE(method, 8);
    local.writeUInt32LE(data.length, 18);
    local.writeUInt32LE(raw.length, 22);
    local.writeUInt16LE(nameBuf.length, 26);
    const head = Buffer.alloc(46);
    head.writeUInt32LE(0x02014b50, 0);
    head.writeUInt16LE(method, 10);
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

const inner = zip([['pkg/Inner.class', 'hidden needle']]);
const sample = zip([
  ['deep/er/still/A.class', 'a needle here'],
  ['root.txt', 'plain text', 0],
  ['folder/', ''],
  ['META-INF/jarjar/inner.jar', inner, 0],
]);

let passed = 0;
const test = (name, fn) => {
  try {
    fn();
    passed++;
  } catch (err) {
    console.log(`FAILED ${name}: ${err.message}`);
    process.exitCode = 1;
  }
};

test('lists every entry, at any depth', () => {
  assert.deepStrictEqual(readEntries(sample).map((e) => e.name), ['deep/er/still/A.class', 'root.txt', 'folder/', 'META-INF/jarjar/inner.jar']);
});

test('reads deflated and stored entries', () => {
  const entries = readEntries(sample);
  assert.strictEqual(readEntry(sample, entries[0]).toString(), 'a needle here');
  assert.strictEqual(readEntry(sample, entries[1]).toString(), 'plain text');
});

test('search reaches deep entries and nested jars, and counts what it read', () => {
  const hits = [];
  const stats = searchZip(sample, 'x.jar', /needle/, hits);
  assert.strictEqual(hits.length, 2);
  assert.ok(hits.some((h) => h.startsWith('x.jar!deep/er/still/A.class')));
  assert.ok(hits.some((h) => h.startsWith('x.jar!META-INF/jarjar/inner.jar!pkg/Inner.class')));
  assert.strictEqual(stats.entries, 4);
  assert.strictEqual(stats.jars, 1);
});

test('a search with no hits still reports the entries it read', () => {
  const hits = [];
  const stats = searchZip(sample, 'x.jar', /absent/, hits);
  assert.strictEqual(hits.length, 0);
  assert.strictEqual(stats.entries, 4);
});

test('the classes of a closed mod are neither searched nor shown, and the jar is named', () => {
  const shut = zip([['a/A.class', 'a needle'], ['a.txt', 'a needle'], ['META-INF/NOTICE-AI.txt', 'no'], ['META-INF/jarjar/in.jar', inner, 0]]);
  const hits = [];
  const stats = searchZip(shut, 'x.jar', /needle/, hits);
  assert.deepStrictEqual([hits, stats.closed.length], [['x.jar!a.txt: needle'], 1]);
  const around = [];
  assert.strictEqual(searchZip(zip([['b/B.class', 'a needle'], ['in.jar', shut, 0]]), 'y.jar', /needle/, around).closed[0].split(':')[0], 'y.jar!in.jar');
  assert.deepStrictEqual(around, ['y.jar!b/B.class: needle', 'y.jar!in.jar!a.txt: needle']);
  const dir = tempDir('jar-');
  try {
    const file = path.join(dir, 'x.jar');
    fs.writeFileSync(file, shut);
    const run = (...args) => spawnSync(process.execPath, [path.join(__dirname, 'jar.js'), ...args], { encoding: 'utf8' });
    for (const args of [['class', file, 'a.A'], ['read', file, 'a/A.class'], ['read', file, 'META-INF/jarjar/in.jar']]) {
      const r = run(...args);
      assert.deepStrictEqual([r.status, r.stdout], [2, ''], args.join(' '));
      assert.match(r.stderr, /x\.jar stays closed: a notice/);
    }
    assert.strictEqual(run('read', file, 'a.txt').stdout, 'a needle');
    assert.strictEqual(run('grep', file, 'not there').status, 2, 'a miss proves nothing');
  } finally {
    fs.rmSync(dir, { recursive: true, force: true });
  }
});

test('entry names are searched too', () => {
  const hits = [];
  searchZip(sample, 'x.jar', /root\.txt/, hits);
  assert.deepStrictEqual(hits, ['x.jar!root.txt: name']);
});

test('an unsupported entry is reported, not silently passed over', () => {
  const buf = zip([['odd.bin', 'x', 12]]);
  const stats = searchZip(buf, 'x.jar', /x/, []);
  assert.strictEqual(stats.skipped.length, 1);
});

test('a gzipped entry is searched inside, as structure files are', () => {
  const hits = [];
  const stats = searchZip(zip([['data/house.nbt', zlib.gzipSync('forge:step_height')]]), 'x.jar', /forge:step_height/, hits);
  assert.strictEqual(hits.length, 1);
  assert.deepStrictEqual(stats.skipped, []);
});

const gzipHeader = Buffer.from([0x1f, 0x8b, 8, 0, 0, 0, 0, 0, 0, 0xff]);

test('gzip stopping on a sync flush is read, as BWG ships it', () => {
  const stream = zlib.deflateRawSync('forge:step_height', { finishFlush: zlib.constants.Z_SYNC_FLUSH });
  assert.strictEqual(stream.readUInt32BE(stream.length - 4), 0xffff);
  const hits = [];
  const stats = searchZip(zip([['a.nbt', Buffer.concat([gzipHeader, stream])]]), 'x.jar', /step_height/, hits);
  assert.strictEqual(hits.length, 1);
  assert.deepStrictEqual(stats.skipped, []);
});

test('gzip cut short is reported, never read as whole', () => {
  let text = '';
  for (let i = 0; i < 4000; i++) text += `entry ${(i * 2654435761) % 99991} `;
  const whole = zlib.gzipSync(text + 'needle at the end');
  // The second has a file-name flag set, so it takes gunzip()'s other path.
  const named = Buffer.concat([whole.subarray(0, 3), Buffer.from([8]), whole.subarray(4, 10), Buffer.from([0]), whole.subarray(10)]);
  for (const stream of [whole, named]) {
    const cut = stream.subarray(0, Math.floor(stream.length / 2));
    const hits = [];
    const stats = searchZip(zip([['a.nbt', cut]]), 'x.jar', /needle/, hits);
    assert.strictEqual(hits.length, 0);
    assert.strictEqual(stats.skipped.length, 1);
  }
});

test('gzip with another method is reported, not misread', () => {
  const stats = searchZip(zip([['a.nbt', Buffer.concat([Buffer.from([0x1f, 0x8b, 7, 0, 0, 0, 0, 0, 0, 0xff]), zlib.deflateRawSync('needle')])]]), 'x.jar', /needle/, []);
  assert.strictEqual(stats.skipped.length, 1);
});

test('gzip with bytes after it is read, as Twilight Forest ships it', () => {
  const hits = [];
  const stats = searchZip(zip([['a.nbt', Buffer.concat([zlib.gzipSync('forge:step_height'), Buffer.from('junk')])]]), 'x.jar', /step_height/, hits);
  assert.strictEqual(hits.length, 1);
  assert.deepStrictEqual(stats.skipped, []);
});

test('a damaged zip-based file is named, counted and searched as plain bytes', () => {
  const hits = [];
  const odd = Buffer.concat([Buffer.from([0x50, 0x4b, 3, 4]), Buffer.from('needle'), Buffer.alloc(30)]);
  const stats = searchZip(zip([['art.kra', odd]]), 'x.jar', /needle/, hits);
  assert.strictEqual(hits.length, 1);
  assert.deepStrictEqual(stats.skipped, []);
  assert.strictEqual(stats.unopened.length, 1);
  assert.ok(stats.unopened[0].startsWith('x.jar!art.kra'));
});

test('one nested inside a jar is still counted', () => {
  const odd = Buffer.concat([Buffer.from([0x50, 0x4b, 3, 4]), Buffer.alloc(30)]);
  const stats = searchZip(zip([['inner.jar', zip([['art.kra', odd]]), 0]]), 'x.jar', /x/, []);
  assert.strictEqual(stats.unopened.length, 1);
});

test('a broken gzip entry is reported as skipped', () => {
  const stats = searchZip(zip([['bad.nbt', Buffer.from([0x1f, 0x8b, 1, 2, 3])]]), 'x.jar', /x/, []);
  assert.strictEqual(stats.skipped.length, 1);
});

test('a nested archive is found by its bytes, whatever its name', () => {
  const hits = [];
  const stats = searchZip(zip([['themes.zip', inner]]), 'x.jar', /needle/, hits);
  assert.deepStrictEqual(hits.map((h) => h.split(':')[0]), ['x.jar!themes.zip!pkg/Inner.class']);
  assert.strictEqual(stats.jars, 1);
});

test('a broken nested archive is reported as skipped', () => {
  const broken = Buffer.concat([Buffer.from([0x50, 0x4b, 3, 4]), Buffer.alloc(30)]);
  const stats = searchZip(zip([['bad.jar', broken]]), 'x.jar', /x/, []);
  assert.strictEqual(stats.skipped.length, 1);
});

test('^ and $ work on each line of a text file', () => {
  const hits = [];
  searchZip(zip([['mods.toml', 'loader="x"\nmodId="tf"\n']]), 'x.jar', searchRegex('^modId'), hits);
  assert.strictEqual(hits.length, 1);
});

test('non-ASCII text is found', () => {
  const hits = [];
  searchZip(zip([['lang/ru_ru.json', '{"a":"Править"}']]), 'x.jar', searchRegex('Править'), hits);
  assert.strictEqual(hits.length, 1);
  assert.ok(hits[0].includes('Править'));
});

test('nothing found with entries skipped proves nothing', () => {
  assert.strictEqual(grepExit(1, 0), 0);
  assert.strictEqual(grepExit(1, 3), 0);
  assert.strictEqual(grepExit(0, 0), 1);
  assert.strictEqual(grepExit(0, 3), 2);
});

test('something that is not a zip is refused', () => {
  assert.throws(() => readEntries(Buffer.alloc(40)), /not a zip/);
});

const folder = tempDir('jar-test-');
for (const f of ['twilightforest-1.0.jar', 'dttwilightforest-2.0.jar', 'c2me-a-1.jar', 'c2me-b-1.jar', 'off-1.0.jar.disabled', 'createaddon-1.jar', 'create-6.jar']) {
  fs.writeFileSync(path.join(folder, f), '');
}
test('a name finds the jar that starts with it, and no other', () => {
  assert.strictEqual(path.basename(findJar('twilightforest', folder)), 'twilightforest-1.0.jar');
  assert.strictEqual(path.basename(findJar('TwilightForest', folder)), 'twilightforest-1.0.jar');
});
test('a longer name is not matched by its start', () => {
  assert.strictEqual(path.basename(findJar('create', folder)), 'create-6.jar');
});
test('disabled jars count', () => {
  assert.strictEqual(path.basename(findJar('off', folder)), 'off-1.0.jar.disabled');
});
test('a name matching two jars is refused', () => {
  assert.throws(() => findJar('c2me', folder), /matches 2 jars/);
  assert.strictEqual(path.basename(findJar('c2me-a-1.jar', folder)), 'c2me-a-1.jar');
});
test('no match is an error', () => {
  assert.throws(() => findJar('absent', folder), /no jar/);
  assert.throws(() => findJar('twi', folder), /whole word; it begins the name of twilightforest-1.0.jar/);
});
fs.rmSync(folder, { recursive: true });

// A task worktree has no jars (they aren't in git): jar.js reads the main
// folder's, found through git's common directory (B-056).
test('a task worktree finds the main folder\'s mods; a checkout with jars keeps its own', () => {
  const base = tempDir('jar-wt-');
  try {
    const main = path.join(base, 'main');
    fs.mkdirSync(path.join(main, 'minecraft', 'mods'), { recursive: true });
    fs.writeFileSync(path.join(main, 'minecraft', 'mods', 'create-6.jar'), zip([['a.txt', 'x']]));
    fs.writeFileSync(path.join(main, 'README.md'), 'x');
    const g = (...a) => execFileSync('git', ['-C', main, '-c', 'user.name=t', '-c', 'user.email=t@t', ...a], { stdio: 'ignore' });
    g('init', '-q'); g('add', 'README.md'); g('commit', '-q', '-m', 'x');
    const tree = path.join(base, 'wt');
    g('worktree', 'add', '-q', '-b', 'task/B-1', tree);
    assert.strictEqual(path.resolve(modsFolder(tree)), path.resolve(main, 'minecraft', 'mods'));
    assert.strictEqual(path.basename(findJar('create', modsFolder(tree))), 'create-6.jar');
    assert.strictEqual(path.resolve(modsFolder(main)), path.resolve(main, 'minecraft', 'mods'));
    fs.mkdirSync(path.join(tree, 'minecraft', 'mods'), { recursive: true });
    fs.writeFileSync(path.join(tree, 'minecraft', 'mods', 'own-1.jar'), zip([['b.txt', 'y']]));
    assert.strictEqual(path.resolve(modsFolder(tree)), path.resolve(tree, 'minecraft', 'mods'));
    const lone = path.join(base, 'lone');
    fs.mkdirSync(lone);
    assert.strictEqual(path.resolve(modsFolder(lone)), path.resolve(lone, 'minecraft', 'mods')); // no git, no jars: its own
  } finally {
    fs.rmSync(base, { recursive: true, force: true });
  }
});

// The real thing: the case that fooled unzip. A pack with no jars skips this.
const mods = modsFolder();
const real = fs.existsSync(mods) ? fs.readdirSync(mods).find((f) => /^twilightforest-.*\.jar/.test(f)) : undefined;
if (real) {
  test('a real jar gives all its classes, not only the top folder', () => {
    const classes = readEntries(fs.readFileSync(path.join(mods, real))).filter((e) => /^twilightforest\/.*\.class$/.test(e.name));
    assert.ok(classes.length > 1000, `${classes.length} classes`);
  });
}

console.log(`${passed} passed${real ? '' : ' (no real jar to check)'}`);
