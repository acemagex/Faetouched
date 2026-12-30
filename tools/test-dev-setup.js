// Unit tests for tools/dev-setup.js. Run with: node tools/test-dev-setup.js
'use strict';

const assert = require('assert');
const crypto = require('crypto');
const fs = require('fs');
const { tempDir, tempRoot } = require('./temp.js');
const path = require('path');
const { spawnSync } = require('child_process');

const devSetup = require('./dev-setup.js');
const testpack = require('./testpack.js');

const ROOT = path.resolve(__dirname, '..');

let passed = 0;
function test(name, fn) {
  fn();
  passed++;
  console.log('ok - ' + name);
}

test('parseArgs defaults and flags', () => {
  const def = devSetup.parseArgs([]);
  assert.strictEqual(def.skipMods, false);
  assert.strictEqual(def.skipBuild, false);
  assert.strictEqual(def.offline, false);
  assert.strictEqual(def.gui, false);
  assert.strictEqual(def.dryRun, false);
  assert.strictEqual(def.name, 'Faetouched (dev)');

  const full = devSetup.parseArgs(['--java', '/jdk21', '--skip-mods', '--offline', '--gui', '--dry-run', '--allow-worktree', '--name', 'My Dev']);
  assert.strictEqual(full.java, '/jdk21');
  assert.strictEqual(full.skipMods, true);
  assert.strictEqual(full.offline, true);
  assert.strictEqual(full.gui, true);
  assert.strictEqual(full.dryRun, true);
  assert.strictEqual(full.allowWorktree, true);
  assert.strictEqual(full.name, 'My Dev');

  assert.throws(() => devSetup.parseArgs(['--bogus']), /unknown option/);
});

test('readEnabledMods partitions third-party, Fixes, suite, and disabled mods cleanly', () => {
  const m = devSetup.readEnabledMods(ROOT);
  assert.strictEqual(m.fixesJars.length, 1, 'exactly one enabled Faetouched Fixes jar');
  assert.ok(m.suiteJars.length >= 8, 'all active suite jars enabled');
  assert.strictEqual(m.thirdParty.length + m.fixesJars.length + m.suiteJars.length, m.enabled.size);
  assert.ok(m.thirdParty.length > 200, 'third-party mod count looks realistic');
});

test('collectThirdPartyMetafiles matches every enabled third-party jar in the repo', () => {
  const m = devSetup.readEnabledMods(ROOT);
  const metas = devSetup.collectThirdPartyMetafiles(ROOT, m.thirdParty, m.disabled);
  assert.strictEqual(metas.length, m.thirdParty.length);
});

test('buildModsOnlyPack includes ONLY mods/*.pw.toml (no config/ or kubejs/) and hashes match', () => {
  const sampleMeta = testpack.parseToml([
    "filename = 'example-1.0.jar'",
    "name = 'Example'",
    "side = ''",
    '[download]',
    "hash = 'deadbeef'",
    "hash-format = 'sha512'",
    "mode = 'url'",
    "url = 'https://cdn.modrinth.com/data/x/versions/y/example-1.0.jar'",
    '[update.modrinth]',
    "mod-id = 'x'",
    "version = 'y'",
  ].join('\n'));
  const bundle = devSetup.buildModsOnlyPack({
    minecraft: '1.21.1',
    neoforge: '21.1.265',
    metas: [{ file: 'example.pw.toml', meta: sampleMeta }],
  });
  assert.strictEqual(bundle.files.length, 1);
  assert.strictEqual(bundle.files[0].path, 'mods/example.pw.toml');
  assert.strictEqual(bundle.files[0].metafile, true);

  const pack = testpack.parseToml(bundle.packData.toString('utf8'));
  const idx = testpack.parseToml(bundle.indexData.toString('utf8'));
  const expectedHash = crypto.createHash('sha256').update(bundle.indexData).digest('hex');
  assert.strictEqual(pack.index.hash, expectedHash);
  assert.strictEqual(pack.versions.minecraft, '1.21.1');
  assert.strictEqual(pack.versions.neoforge, '21.1.265');
  assert.strictEqual(idx.files.length, 1);
  assert.strictEqual(idx.files[0].file, 'mods/example.pw.toml');
  assert.strictEqual(idx.files[0].metafile, true);
  assert.ok(idx.files.every((f) => f.file.startsWith('mods/') && f.file.endsWith('.pw.toml')));
});

test('devInstanceCfg sets memory and AutomaticJava with NO PreLaunchCommand', () => {
  const cfg = devSetup.devInstanceCfg({ instanceName: 'Faetouched (dev)', memoryMb: 8192 });
  assert.ok(cfg.includes('name=Faetouched (dev)'));
  assert.ok(cfg.includes('MaxMemAlloc=8192'));
  assert.ok(cfg.includes('AutomaticJava=true'));
  assert.ok(!cfg.includes('PreLaunchCommand'), 'dev instance must never auto-overwrite local edits');
  assert.ok(!cfg.includes('OverrideCommands'), 'dev instance must not override commands');
});

test('expectedCustomJars covers Faetouched Fixes and all active suite mods', () => {
  const jars = devSetup.expectedCustomJars(ROOT);
  const ids = new Set(jars.map((j) => j.id));
  assert.ok(ids.has('faetouched_fixes'));
  for (const id of ['heddle', 'qualia', 'knack', 'stint', 'cantrip', 'trellis', 'lode', 'tendon']) {
    assert.ok(ids.has(id), `expected custom jar for ${id}`);
  }
});

test('verifyInstalledMods reports missing and present jars accurately', () => {
  const tmp = tempDir('dev-setup-test-');
  try {
    fs.mkdirSync(path.join(tmp, 'reference'), { recursive: true });
    fs.mkdirSync(path.join(tmp, 'minecraft', 'mods'), { recursive: true });
    fs.writeFileSync(path.join(tmp, 'reference', 'modlist.csv'), [
      '"name","id","version","enabled","loader","side","source","project_id","file"',
      '"Mod A","mod_a","1.0","True","neoforge","","modrinth","a","mod_a-1.0.jar"',
      '"Mod B","mod_b","1.0","True","neoforge","","modrinth","b","mod_b-1.0.jar"',
      '"Mod C","mod_c","1.0","False","neoforge","","modrinth","c","mod_c-1.0.jar.disabled"',
    ].join('\r\n'));
    fs.writeFileSync(path.join(tmp, 'minecraft', 'mods', 'mod_a-1.0.jar'), 'jar');
    const r1 = devSetup.verifyInstalledMods(tmp);
    assert.strictEqual(r1.expected, 2);
    assert.strictEqual(r1.present, 1);
    assert.deepStrictEqual(r1.missing, ['mod_b-1.0.jar']);

    fs.writeFileSync(path.join(tmp, 'minecraft', 'mods', 'mod_b-1.0.jar'), 'jar');
    const r2 = devSetup.verifyInstalledMods(tmp);
    assert.strictEqual(r2.expected, 2);
    assert.strictEqual(r2.present, 2);
    assert.deepStrictEqual(r2.missing, []);
  } finally {
    fs.rmSync(tmp, { recursive: true, force: true });
  }
});

test('discoverJavaCandidates honors explicit --java and normalizes bin/java paths', () => {
  const given = devSetup.discoverJavaCandidates({
    given: path.join(tempRoot(), 'jdk21', 'bin', 'java.exe'),
    pathJavaHome: null,
  });
  assert.deepStrictEqual(given, [path.resolve(tempRoot(), 'jdk21')]);
});

test('turnOnHooks sets .githooks on a fresh clone, once, and leaves other hooks alone', () => {
  const tmp = tempDir('dev-setup-hooks-');
  // Without the settings of the person who runs the tests.
  const env = { ...process.env, GIT_CONFIG_GLOBAL: path.join(tmp, 'none'), GIT_CONFIG_NOSYSTEM: '1' };
  for (const k of ['GIT_DIR', 'GIT_WORK_TREE', 'GIT_INDEX_FILE']) delete env[k];
  const git = (...a) => spawnSync('git', ['-C', tmp, ...a], { encoding: 'utf8', env });
  const set = () => git('config', '--get', 'core.hooksPath').stdout.trim();
  try {
    assert.strictEqual(git('init', '-q').status, 0);
    assert.strictEqual(devSetup.turnOnHooks(tmp, false, env), 'will turn on (.githooks)');
    assert.strictEqual(set(), '', 'a dry run writes nothing');
    assert.strictEqual(devSetup.turnOnHooks(tmp, true, env), 'turned on (.githooks)');
    assert.strictEqual(set(), '.githooks');
    assert.strictEqual(devSetup.turnOnHooks(tmp, true, env), 'on');
    git('config', 'core.hooksPath', path.join(tmp, '.githooks')); // as the maintainer's clone has it
    assert.strictEqual(devSetup.turnOnHooks(tmp, true, env), 'on');
    git('config', 'core.hooksPath', '/my/hooks');
    assert.match(devSetup.turnOnHooks(tmp, true, env), /^OFF: git uses the hooks in .*my\/hooks; .*git config core\.hooksPath \.githooks$/);
    assert.match(set(), /my\/hooks$/, 'left alone');
    assert.match(devSetup.turnOnHooks(path.join(tmp, 'nowhere'), true, env), /^could not be read/);
  } finally {
    fs.rmSync(tmp, { recursive: true, force: true });
  }
});

test('looksInsidePrismInstances detects standard Prism Launcher folders', () => {
  assert.strictEqual(devSetup.looksInsidePrismInstances('/home/user/.local/share/PrismLauncher/instances/Faetouched'), true);
  assert.strictEqual(devSetup.looksInsidePrismInstances('/home/user/projects/Faetouched'), false);
});

test('a data folder named by PRISMLAUNCHER_DATA_DIR counts as Prism\'s, whatever it is called', () => {
  const data = path.resolve('/nowhere', 'my-launcher'); // not in local/temp: a checkout in Prism's own folder would count as well
  const env = { PRISMLAUNCHER_DATA_DIR: data };
  assert.strictEqual(devSetup.looksInsidePrismInstances(path.join(data, 'instances', 'Faetouched'), env), true);
  assert.strictEqual(devSetup.looksInsidePrismInstances(path.join(data, 'instances', 'Faetouched'), {}), false);
  assert.strictEqual(devSetup.looksInsidePrismInstances(path.join(data, 'elsewhere', 'Faetouched'), env), false);
  assert.strictEqual(devSetup.prismInstancesHint(process.platform, env), path.join(data, 'instances') + path.sep);
  assert.match(devSetup.prismInstancesHint('win32', {}), /^%APPDATA%.PrismLauncher.instances.$/);
});

console.log(`${passed} tests passed`);
