#!/usr/bin/env node
// Tests for tools/sources.js: version matching on real tag and branch names seen in
// the pack's repositories, and sync/check against a small local repository.
//   node tools/test-sources.js
'use strict';
const assert = require('node:assert/strict');
const { spawnSync } = require('node:child_process');
const fs = require('node:fs');
const { tempDirTillExit, tempRoot } = require('./temp.js');
const path = require('node:path');
const S = require('./sources.js');

const tests = [];
const test = (name, fn) => tests.push([name, fn]);
const tags = (...names) => names.map((name, i) => ({ name, commit: String(i).padStart(40, 'a') }));
const branches = (...names) => names.map((name, i) => ({ name, commit: String(i).padStart(40, 'b') }));

test('versionCore drops Minecraft and loader parts', () => {
  assert.equal(S.versionCore('1.21.1-1.14'), '1.14');
  assert.equal(S.versionCore('6.0.10'), '6.0.10');
  assert.equal(S.versionCore('15.10.6+neoforge'), '15.10.6');
  assert.equal(S.versionCore('2.4.0+1.21.1'), '2.4.0');
  assert.equal(S.versionCore('mc1.21.1-0.5.1'), '0.5.1');
  assert.equal(S.versionCore('2101.7.2-build.381'), '2101.7.2-build.381');
  assert.equal(S.versionCore('1.21.0-1.13.2'), '1.13.2');
  assert.equal(S.versionCore('1.21.1'), '1.21.1', 'a version that is only a Minecraft-like number keeps it');
});

test('matchTag: exact tags (Create, Jade, Better Combat)', () => {
  let m = S.matchTag('6.0.10', tags('mc1.20.1-6.0.10', 'mc1.21.1-6.0.10', 'mc1.21.1-6.0.1', 'v6.0.9'));
  assert.equal(m.level, 'exact'); assert.equal(m.tag, 'mc1.21.1-6.0.10');
  m = S.matchTag('15.10.6+neoforge', tags('fabric-15.10.6', 'neoforge-15.10.6', 'neoforge-15.10.5'));
  assert.equal(m.level, 'exact'); assert.equal(m.tag, 'neoforge-15.10.6');
  m = S.matchTag('2.4.0+1.21.1', tags('2.4.0+1.21.1', '2.4.0+1.20.1'));
  assert.equal(m.level, 'exact'); assert.equal(m.tag, '2.4.0+1.21.1');
});

test('matchTag: tags for other Minecraft versions are excluded (Terrastorage)', () => {
  const m = S.matchTag('1.3.2', tags('1.3.2+1.21-1.21.1', '1.3.2+1.21.11', '1.3.2+1.21.2-1.21.3', '1.3.2+1.21.4'), { loader: 'fabric' });
  assert.equal(m.level, 'exact'); assert.equal(m.tag, '1.3.2+1.21-1.21.1');
});

test('matchTag: tags for the 2026 version scheme are excluded', () => {
  const m = S.matchTag('7.7', tags('7.7+26.3', 'neo26.1-7.7'));
  assert.equal(m.level, 'none');
});

test('matchTag: a version core that looks like a Minecraft version is not mistaken for one', () => {
  const m = S.matchTag('1.21.1-1.14', tags('1.21.1-1.14', '1.20.1-1.14'));
  assert.equal(m.level, 'exact'); assert.equal(m.tag, '1.21.1-1.14');
});

test('matchTag: 6.0.1 never matches 6.0.10, and no tag means none', () => {
  assert.equal(S.matchTag('6.0.1', tags('mc1.21.1-6.0.10')).level, 'none');
  assert.equal(S.matchTag('4.2', tags('0.1', '2.13', '2.18')).level, 'none');
  assert.equal(S.matchTag('', tags('v1.0-beta', 'release-2')).level, 'none', 'an empty version matches nothing');
});

test('matchTag: only another loader names the version -> uncertain', () => {
  const m = S.matchTag('3.0.0', tags('fabric-3.0.0', 'forge-3.0.0'));
  assert.equal(m.level, 'uncertain');
});

test('matchTag: equal tags at different commits -> uncertain, naming them', () => {
  const m = S.matchTag('1.0.0', [{ name: 'v1.0.0', commit: 'a'.repeat(40) }, { name: 'release-1.0.0', commit: 'b'.repeat(40) }]);
  assert.equal(m.level, 'uncertain'); assert.match(m.note, /2 tags match/);
});

test('mcBranchScore: 1.21.1 > 1.21.x > 1.21; 1.21.10 and 1.21.4 are other versions', () => {
  assert.equal(S.mcBranchScore('1.21.1'), 3);
  assert.equal(S.mcBranchScore('mc1.21.1/dev'), 3);
  assert.equal(S.mcBranchScore('release/1.21.1'), 3);
  assert.equal(S.mcBranchScore('1.21.x'), 2);
  assert.equal(S.mcBranchScore('1.21'), 1);
  assert.equal(S.mcBranchScore('1.21.10'), 0);
  assert.equal(S.mcBranchScore('1.21.4'), 0);
  assert.equal(S.mcBranchScore('1.20.1'), 0);
});

test('branchCandidates: Sophisticated Core takes 1.21.x, KubeJS 2101 before its default', () => {
  let c = S.branchCandidates(branches('1.21.10', '1.21.11', '1.21.4', '1.21.x', '26.1'), '1.21.x');
  assert.equal(c[0].branch.name, '1.21.x');
  c = S.branchCandidates(branches('2001', '2101', '2601'), '2601', '2101.7.2-build.381');
  assert.deepEqual(c.map((x) => x.branch.name), ['2101', '2601']);
  c = S.branchCandidates(branches('4.x', '5.x', '6.x'), '6.x', '5.13.0');
  assert.deepEqual(c.map((x) => x.branch.name), ['5.x', '6.x'], 'Kotlin for Forge: the major-number branch first');
  c = S.branchCandidates(branches('1.21-fabric', '1.21-neoforge', 'main'), 'main');
  assert.equal(c[0].branch.name, '1.21-neoforge');
});

test('otherMcName: branches for other Minecraft versions', () => {
  for (const n of ['neo26.3', '1.20', '1.20-alternative', '1.21.10', '26.1', 'mc1.19.2/dev', '1.21.4']) assert.ok(S.otherMcName(n), n);
  for (const n of ['main', 'master', 'neo1.21.1', '1.21.x', '1.21', 'multiloader', '2101']) assert.ok(!S.otherMcName(n), n);
});

test('declares: build-suffix and core forms', () => {
  assert.ok(S.declares('2101.7.2', '2101.7.2-build.381'));
  assert.ok(S.declares('1.7.2', '1.7.2'));
  assert.ok(S.declares('1.14', '1.21.1-1.14'));
  assert.ok(!S.declares('3.10', '4.2'));
  assert.ok(!S.declares('${version}', '4.2'));
  assert.ok(!S.declares('8.0.8', '2101.7.2-build.381'));
});

test('normRepo strips issue paths and .git, rejects non-forge hosts', () => {
  assert.equal(S.normRepo('https://github.com/Creators-of-Create/Create/issues'), 'https://github.com/Creators-of-Create/Create');
  assert.equal(S.normRepo('https://GitHub.com/a/b.git'), 'https://github.com/a/b');
  assert.equal(S.normRepo('https://github.com/a/b/tree/1.21'), 'https://github.com/a/b');
  assert.equal(S.normRepo('https://www.curseforge.com/minecraft/mc-mods/x'), null);
  assert.equal(S.normRepo('https://discord.gg/x'), null);
});

test('inside refuses paths outside the base', () => {
  const base = path.join(tempRoot(), 'x-base');
  assert.ok(S.inside(base, path.join(base, 'a')));
  assert.throws(() => S.inside(base, path.join(base, '..', 'evil')));
  assert.throws(() => S.inside(base, base));
  assert.throws(() => S.dirFor('.git'));
});

// ---------- sync and check against a local repository ----------

const g = (cwd, ...args) => {
  const r = spawnSync('git', args, { cwd, encoding: 'utf8', env: { ...process.env, GIT_AUTHOR_NAME: 't', GIT_AUTHOR_EMAIL: 't@t', GIT_COMMITTER_NAME: 't', GIT_COMMITTER_EMAIL: 't@t' } });
  if (r.status !== 0) throw new Error(`git ${args.join(' ')}: ${r.stderr}`);
  return r.stdout.trim();
};

test('sync clones at the commit, check passes, moves to a new commit, refuses foreign and dirty folders', async () => {
  const tmp = tempDirTillExit('sources-test-');
  const work = path.join(tmp, 'work');
  fs.mkdirSync(work);
  g(work, 'init', '-q', '-b', 'main');
  fs.writeFileSync(path.join(work, 'gradle.properties'), 'mod_version=1.0\n');
  g(work, 'add', '.'); g(work, 'commit', '-q', '-m', 'one');
  const c1 = g(work, 'rev-parse', 'HEAD');
  fs.writeFileSync(path.join(work, 'gradle.properties'), 'mod_version=1.1\n');
  g(work, 'commit', '-q', '-am', 'two'); g(work, 'tag', 'v1.1');
  const c2 = g(work, 'rev-parse', 'HEAD');
  g(work, 'config', 'uploadpack.allowAnySHA1InWant', 'true');
  const repo = work.split(path.sep).join('/');

  const root = path.join(tmp, 'pack');
  const sourceDir = path.join(root, 'reference', 'source');
  fs.mkdirSync(sourceDir, { recursive: true });
  const opts = { root, sourceDir };

  let r = await S.syncOne(opts, { id: 'demo', dir: 'demo', repo, commit: c1, ref: 'main', match: 'uncertain', match_kind: 'date' }, 60000);
  assert.equal(r.status, 'cloned', r.note);
  assert.equal(g(path.join(sourceDir, 'demo'), 'rev-parse', 'HEAD'), c1);
  assert.ok(!fs.existsSync(path.join(sourceDir, '.partial-demo')), 'no partial folder left');
  const hooks = path.join(sourceDir, 'demo', '.git', 'hooks');
  assert.ok(!fs.existsSync(hooks) || fs.readdirSync(hooks).length === 0, 'no hooks copied in');

  r = await S.syncOne(opts, { id: 'demo', dir: 'demo', repo, commit: c1, ref: 'main', match: 'uncertain' }, 60000);
  assert.equal(r.status, 'ok');

  r = await S.syncOne(opts, { id: 'demo', dir: 'demo', repo, commit: c2, ref: 'v1.1', match: 'exact' }, 60000);
  assert.equal(r.status, 'updated', r.note);
  assert.equal(fs.readFileSync(path.join(sourceDir, 'demo', 'gradle.properties'), 'utf8').trim(), 'mod_version=1.1');

  // A commit that doesn't exist fails, and the clone stays where it was.
  r = await S.syncOne(opts, { id: 'demo', dir: 'demo', repo, commit: 'f'.repeat(40), ref: 'main', match: 'uncertain', match_kind: 'date' }, 60000);
  assert.equal(r.status, 'failed');
  assert.equal(g(path.join(sourceDir, 'demo'), 'rev-parse', 'HEAD'), c2);

  // A failed new clone leaves only a .partial- folder, never the real name.
  r = await S.syncOne(opts, { id: 'gone', dir: 'gone', repo, commit: 'e'.repeat(40), ref: 'main', match: 'uncertain', match_kind: 'date' }, 60000);
  assert.equal(r.status, 'failed');
  assert.ok(!fs.existsSync(path.join(sourceDir, 'gone')));
  assert.ok(fs.existsSync(path.join(sourceDir, '.partial-gone')));

  // A folder that isn't a clone, or is a clone of something else, is left alone.
  fs.mkdirSync(path.join(sourceDir, 'handmade'));
  fs.writeFileSync(path.join(sourceDir, 'handmade', 'note.txt'), 'mine');
  r = await S.syncOne(opts, { id: 'handmade', dir: 'handmade', repo, commit: c1, ref: 'main', match: 'uncertain' }, 60000);
  assert.equal(r.status, 'failed'); assert.match(r.note, /not a git clone/);
  r = await S.syncOne(opts, { id: 'other', dir: 'demo', repo: 'https://github.com/someone/else', commit: c1, ref: 'main', match: 'uncertain' }, 60000);
  assert.equal(r.status, 'failed'); assert.match(r.note, /clone of/);

  // Local changes stop an update.
  fs.writeFileSync(path.join(sourceDir, 'demo', 'gradle.properties'), 'edited\n');
  r = await S.syncOne(opts, { id: 'demo', dir: 'demo', repo, commit: c1, ref: 'main', match: 'uncertain' }, 60000);
  assert.equal(r.status, 'failed'); assert.match(r.note, /local changes/);
  g(path.join(sourceDir, 'demo'), 'checkout', '--', 'gradle.properties');

  assert.deepEqual((await S.cloneState(path.join(sourceDir, 'demo'))).head, c2);
  assert.equal((await S.cloneState(path.join(sourceDir, 'nothing'))).state, 'missing');

  // check: a stale manifest entry, a wrong commit, a missing clone and a partial folder are each reported.
  fs.mkdirSync(path.join(root, 'minecraft', 'mods', '.index'), { recursive: true });
  const csv = ['"name","mod_ids","version","enabled","loader","side","source","project_id","file"',
    '"Demo","demo","1.1","True","neoforge","","modrinth","x","demo-1.1.jar"',
    '"Gone","gone","2.0","True","neoforge","","modrinth","y","gone-2.0.jar"',
    '"Newer","newer","3.1","True","neoforge","","modrinth","z","newer-3.1.jar"'].join('\n') + '\n';
  fs.writeFileSync(path.join(root, 'reference', 'modlist.csv'), csv);
  const entry = (id, version, commit) => ({ id, dir: id, name: id, version, file: `${id}-${version}.jar`, repo, commit, ref: 'main', match: 'uncertain', match_kind: 'date', how: 'test' });
  const manifest = path.join(root, 'reference', 'sources.json');
  const write = (entries) => fs.writeFileSync(manifest, JSON.stringify({ entries }));
  const checkOpts = { root, sourceDir, manifest, modlist: path.join(root, 'reference', 'modlist.csv'), meta: path.join(root, 'none.json'), index: path.join(root, 'minecraft', 'mods', '.index') };
  const capture = async (fn) => { const lines = []; const log = console.log; console.log = (s) => lines.push(String(s)); try { return { code: await fn(), lines }; } finally { console.log = log; } };

  write([entry('demo', '1.1', c2), entry('gone', '2.0', c1), entry('newer', '3.0', c1)]);
  let res = await capture(() => S.cmdCheck(checkOpts));
  assert.equal(res.code, 1);
  assert.ok(res.lines.some((l) => /^stale\s+newer: .*3\.0 -> 3\.1/.test(l)), res.lines.join('\n'));
  assert.ok(res.lines.some((l) => /^partial\s+\.partial-gone/.test(l)), 'the partial folder is reported');
  assert.ok(res.lines.some((l) => /^missing\s+gone/.test(l)), 'the missing clone is reported');
  assert.ok(!res.lines.some((l) => /demo/.test(l)), 'a clone at its commit is not reported');

  write([entry('demo', '1.1', c1)]);
  res = await capture(() => S.cmdCheck({ ...checkOpts, only: ['demo'] }));
  assert.equal(res.code, 1);
  assert.ok(res.lines.some((l) => /^wrong\s+demo: at /.test(l)), res.lines.join('\n'));

  write([entry('demo', '1.1', c2)]);
  res = await capture(() => S.cmdCheck({ ...checkOpts, only: ['demo'] }));
  assert.ok(!res.lines.some((l) => /^(wrong|missing|stale)/.test(l)), res.lines.join('\n'));
});

(async () => {
  let failed = 0;
  for (const [name, fn] of tests) {
    try { await fn(); console.log(`ok   ${name}`); } catch (e) { failed++; console.log(`FAIL ${name}\n     ${e.stack.split('\n').slice(0, 3).join('\n     ')}`); }
  }
  console.log(failed ? `${failed} of ${tests.length} failed` : `all ${tests.length} passed`);
  process.exit(failed ? 1 : 0);
})();
