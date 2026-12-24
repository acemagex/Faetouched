// Tests for tools/fixes.js and testpack.js's Faetouched Fixes exception, on small made-up jars and a
// throwaway git repository: no Gradle build is run.  node tools/test-fixes.js
'use strict';
const assert = require('assert');
const fs = require('fs');
const os = require('os');
const path = require('path');
const { spawnSync } = require('child_process');
const fx = require('./fixes.js');
const { zipFiles, fixesJarEntry } = require('./testpack.js');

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

const manifest = (stamp) => Buffer.from(`Manifest-Version: 1.0\r\nImplementation-Title: Faetouched Fixes\r\n${fx.STAMP_KEY}: ${stamp}\r\n\r\n`);
const MIXIN_JSON = JSON.stringify({ required: true, package: 'net.faetouched.fixes.mixin', plugin: 'net.faetouched.fixes.core.FixesMixinPlugin', mixins: [], client: [], server: [], injectors: { defaultRequire: 1 } });
const TOML = 'modId="faetouched_fixes"\n[[mixins]]\nconfig="faetouched_fixes.mixins.json"\n';
function fakeJar({ stamp = 'abc', mixinJson = MIXIN_JSON, toml = TOML, classes = ['net/faetouched/fixes/mixin/caelus/CheckFlightMixin.class'] } = {}) {
  return zipFiles([
    ['META-INF/MANIFEST.MF', manifest(stamp)],
    ['META-INF/neoforge.mods.toml', Buffer.from(toml)],
    ['faetouched_fixes.mixins.json', Buffer.from(mixinJson)],
    ['net/faetouched/fixes/core/FixesMixinPlugin.class', Buffer.from('x')],
    ...classes.map((c) => [c, Buffer.from('x')]),
  ]);
}
const goodCheck = { stamp: 'abc', coordinates: [{ mod: 'caelus', version: 'KsfI4QsR', index: 'KsfI4QsR' }, { mod: 'sodium', version: 'sDssEy9Z', index: 'sDssEy9Z' }], mixinSources: ['caelus/CheckFlightMixin.java'] };

test('parseManifest joins continuation lines', () => {
  const m = fx.parseManifest('Manifest-Version: 1.0\r\nLong-Key: abcdefgh\r\n ijkl\r\nOther: x\r\n');
  assert.deepStrictEqual(m, { 'Manifest-Version': '1.0', 'Long-Key': 'abcdefghijkl', Other: 'x' });
});

test('jarStamp reads the stamp, null without one', () => {
  assert.strictEqual(fx.jarStamp(fakeJar({ stamp: 'f00d' })), 'f00d');
  assert.strictEqual(fx.jarStamp(zipFiles([['META-INF/MANIFEST.MF', Buffer.from('Manifest-Version: 1.0\r\n')]])), null);
});

test('isFixesJar matches only the fix mod', () => {
  assert.ok(fx.isFixesJar('faetouched_fixes-1.0.0.jar'));
  assert.ok(!fx.isFixesJar('faetouched_fixes.jar'));
  assert.ok(!fx.isFixesJar('caelus-neoforge-7.0.1+1.21.1.jar'));
});

test('checkJar passes a good jar and names each problem', () => {
  assert.deepStrictEqual(fx.checkJar(fakeJar(), goodCheck), []);
  const bad = fx.checkJar(fakeJar({
    stamp: 'old',
    mixinJson: JSON.stringify({ required: false, plugin: 'net.faetouched.fixes.core.Missing', client: ['caelus.X'], injectors: {} }),
    toml: 'modId="${mod_id}"\n',
    classes: [],
  }), { ...goodCheck, coordinates: [{ mod: 'caelus', version: 'KsfI4QsR', index: 'other' }, { mod: 'sodium', version: 'sDssEy9Z', index: null }] });
  const text = bad.join('\n');
  for (const want of [/not "required": true/, /defaultRequire 1/, /plugin .*Missing is not in the jar/, /lists client itself/, /missing from the jar/, /source stamp old/, /caelus\.pw\.toml's other/, /sodium\.pw\.toml's \(no Modrinth version id\)/, /unexpanded/, /does not declare modId/]) {
    assert.match(text, want);
  }
});

test('parseArgs takes the four commands and --java', () => {
  assert.deepStrictEqual(fx.parseArgs(['check', '--java', 'C:/jdk']), { command: 'check', java: 'C:/jdk' });
  assert.throws(() => fx.parseArgs(['deploy']), /usage/);
  assert.throws(() => fx.parseArgs(['build', '--fast']), /unknown option/);
});

test('sourceTree equals <commit>:fixes once committed, and ignores git-ignored build output', () => {
  const root = fs.mkdtempSync(path.join(os.tmpdir(), 'fixes-test-'));
  const g = (...args) => {
    const r = spawnSync('git', ['-C', root, '-c', 'user.name=t', '-c', 'user.email=t@t', ...args], { encoding: 'utf8' });
    if (r.status !== 0) throw new Error(`git ${args.join(' ')}: ${r.stderr}`);
    return r.stdout.trim();
  };
  try {
    g('init', '-q');
    fs.mkdirSync(path.join(root, 'fixes', 'src'), { recursive: true });
    fs.mkdirSync(path.join(root, 'fixes', 'build'), { recursive: true });
    fs.writeFileSync(path.join(root, '.gitignore'), 'fixes/build/\n');
    fs.writeFileSync(path.join(root, 'fixes', 'src', 'A.java'), 'class A {}\n');
    fs.writeFileSync(path.join(root, 'fixes', 'build', 'out.jar'), 'jar');
    fs.writeFileSync(path.join(root, 'other.txt'), 'x');
    const before = fx.sourceTree(root);
    assert.strictEqual(g('status', '--porcelain', '--', 'fixes').split('\n').length, 1, 'the real index must stay untouched');
    g('add', '-A');
    g('commit', '-q', '-m', 'one');
    assert.strictEqual(before, g('rev-parse', 'HEAD:fixes'));
    fs.writeFileSync(path.join(root, 'other.txt'), 'changed outside fixes/');
    assert.strictEqual(fx.sourceTree(root), before);
    fs.writeFileSync(path.join(root, 'fixes', 'src', 'A.java'), 'class A { int x; }\n');
    assert.notStrictEqual(fx.sourceTree(root), before);
    // An executable bit set in the index (gradlew) survives in the stamp even where git ignores file modes.
    g('config', 'core.filemode', 'false');
    fs.writeFileSync(path.join(root, 'fixes', 'gradlew'), '#!/bin/sh\n');
    g('add', '-A');
    g('update-index', '--chmod=+x', 'fixes/gradlew');
    g('commit', '-q', '-m', 'two');
    assert.strictEqual(fx.sourceTree(root), g('rev-parse', 'HEAD:fixes'));
  } finally {
    fs.rmSync(root, { recursive: true, force: true });
  }
});

test('every pinned Modrinth version in gradle.properties is read, a hyphen in its name or not', () => {
  const file = path.join(__dirname, '..', 'fixes', 'gradle.properties');
  const pins = fs.readFileSync(file, 'utf8').split(/\r?\n/).filter((l) => /^\S+_modrinth_version=/.test(l)).map((l) => l.split('=')[0]);
  assert.ok(pins.some((p) => p.includes('-')), 'the file still holds a hyphenated pin');
  assert.deepStrictEqual(Object.keys(fx.readProps(file)).filter((k) => k.endsWith('_modrinth_version')), pins);
});

test('testpack fixesJarEntry refuses a missing jar and a ref without fixes/', () => {
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'fixes-pack-'));
  try {
    assert.throws(() => fixesJarEntry('faetouched_fixes-1.0.0.jar', 'HEAD', dir), /not in/);
    fs.writeFileSync(path.join(dir, 'faetouched_fixes-1.0.0.jar'), fakeJar({ stamp: 'abc' }));
    // 9edf2b7 is the B-079 claim on main, from before fixes/ existed.
    assert.throws(() => fixesJarEntry('faetouched_fixes-1.0.0.jar', '9edf2b7', dir), /has no fixes\/ folder/);
    // At a ref that has fixes/, a jar with another stamp is refused.
    const head = spawnSync('git', ['rev-parse', 'HEAD:fixes'], { cwd: path.join(__dirname, '..'), encoding: 'utf8' });
    if (head.status === 0) {
      assert.throws(() => fixesJarEntry('faetouched_fixes-1.0.0.jar', 'HEAD', dir), /was built from fixes\/ tree abc/);
      fs.writeFileSync(path.join(dir, 'faetouched_fixes-1.0.0.jar'), fakeJar({ stamp: head.stdout.trim() }));
      const e = fixesJarEntry('faetouched_fixes-1.0.0.jar', 'HEAD', dir);
      assert.strictEqual(e.path, 'mods/faetouched_fixes-1.0.0.jar');
    }
  } finally {
    fs.rmSync(dir, { recursive: true, force: true });
  }
});

console.log(`${passed} tests passed${process.exitCode ? ', some failed' : ''}`);
