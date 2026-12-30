#!/usr/bin/env node
// test-knowledge-v2: Unit tests for check-knowledge-v2 + gen-knowledge-v2-map,
// live pilot verification, covers-drift simulation, and v1-vs-v2 token efficiency benchmark.
'use strict';
const assert = require('node:assert/strict');
const fs = require('node:fs');
const { tempDir } = require('./temp.js');
const path = require('node:path');
const { spawnSync } = require('node:child_process');
const { validateV2, DEFAULT_PILOT_TARGETS, DEFAULT_LEGACY_FORBIDDEN } = require('./check-knowledge-v2.js');
const { buildMap, renderMap, renderLlmsPilot, detectDrift } = require('./gen-knowledge-v2-map.js');

const ROOT = path.resolve(__dirname, '..');
const tests = [];
const test = (name, fn) => tests.push([name, fn]);

// Helper to build a minimal valid v2 fixture repo in temp dir
function makeFixture() {
  const dir = tempDir('kv2-');
  const put = (rel, txt) => {
    const p = path.join(dir, rel);
    fs.mkdirSync(path.dirname(p), { recursive: true });
    fs.writeFileSync(p, txt, 'utf8');
  };
  put('src/demo.js', 'console.log(1)\n');
  put('knowledge/demo/index.md', [
    '---',
    'title: Demo',
    'summary: Demo router.',
    'kind: router',
    'status: active',
    'updated: 2026-12-20',
    '---',
    '',
    '# Demo',
    '',
    '- [Leaf](leaf.md)',
  ].join('\n'));
  put('knowledge/demo/leaf.md', [
    '---',
    'title: Leaf',
    'summary: Concise leaf spec.',
    'kind: spec',
    'status: active',
    'updated: 2026-12-20',
    'covers:',
    '  - src/*.js',
    '---',
    '',
    '# Leaf',
    '',
    'Present-tense spec.',
  ].join('\n'));
  return { dir, put, cleanup: () => fs.rmSync(dir, { recursive: true, force: true }) };
}

test('unit: the lessons that every session loads share one cap: a warning while they were over it already, else an error', () => {
  const fx = makeFixture();
  const git = (...a) => assert.equal(spawnSync('git', ['-C', fx.dir, '-c', 'user.name=t', '-c', 'user.email=t@example.invalid', '-c', 'core.hooksPath=none', ...a]).status, 0, a.join(' '));
  const github = process.env.GITHUB_ACTIONS;
  try {
    const look = () => {
      const r = validateV2({ root: fx.dir, targets: ['knowledge/demo'] });
      const about = (list) => list.filter((x) => /every session loads/.test(x)).length;
      return [about(r.errors), about(r.warnings)];
    };
    const put = (a, b) => { fx.put('knowledge/lessons/a.md', 'x'.repeat(a * 1024)); fx.put('knowledge/lessons/b.md', 'x'.repeat(b * 1024)); };
    fx.put('CLAUDE.md', '@AGENTS.md\n@knowledge/lessons/a.md\n@knowledge/lessons/b.md\n');
    fx.put('knowledge/lessons/other.md', 'x'.repeat(90 * 1024)); // loads only when needed
    delete process.env.GITHUB_ACTIONS;
    put(14, 14);
    assert.deepEqual(look(), [0, 0], 'just as much as they may');
    put(15, 14);
    assert.deepEqual(look(), [1, 0], 'no history to look at');
    git('init', '-q', '-b', 'main');
    const commit = () => { git('add', '-A'); git('commit', '-q', '-m', 'x'); };
    commit();
    git('update-ref', 'refs/remotes/origin/main', 'HEAD');
    put(15, 15);
    assert.deepEqual(look(), [0, 1], 'over it on main already');
    put(10, 10);
    commit();
    git('update-ref', 'refs/remotes/origin/main', 'HEAD');
    put(15, 14);
    assert.deepEqual(look(), [1, 0], 'the planted fault: they were under it, and are over it now');
    commit();
    process.env.GITHUB_ACTIONS = 'true';
    assert.deepEqual(look(), [1, 0], 'on GitHub the parent is the base');
    put(16, 14);
    commit();
    assert.deepEqual(look(), [0, 1]);
  } finally {
    if (github === undefined) delete process.env.GITHUB_ACTIONS; else process.env.GITHUB_ACTIONS = github;
    fx.cleanup();
  }
});

test('unit: clean fixture passes with 0 errors', () => {
  const fx = makeFixture();
  try {
    const r = validateV2({ root: fx.dir, targets: ['knowledge/demo'] });
    assert.equal(r.ok, true, r.errors.join('\n'));
  } finally { fx.cleanup(); }
});

test('unit: catches YAML sources wall, deprecated status, oversized leaf, missing router link, deep nesting, dead covers, and suite lore leak', () => {
  const fx = makeFixture();
  try {
    // 1. YAML sources wall + deprecated status
    fx.put('knowledge/demo/bad.md', '---\ntitle: Bad\nsummary: Bad\nkind: spec\nstatus: deprecated\nupdated: 2026-12-20\nsources:\n  - a\n---\n\n' + 'x'.repeat(17000));
    // 2. Depth 4 nesting (knowledge/a/b/c/d/too-deep.md)
    fx.put('knowledge/a/b/c/d/too-deep.md', '---\ntitle: Deep\nsummary: Deep\nkind: spec\nstatus: active\nupdated: 2026-12-20\ncovers:\n  - does/not/exist/**\n---\n\nhi');
    // 3. Suite lore leak
    fx.put('suite/sample/docs/index.md', '---\ntitle: Sample\nsummary: Standalone\nkind: router\nstatus: active\nupdated: 2026-12-20\n---\n\nMentions Faetouched lore.');
    const r = validateV2({ root: fx.dir, targets: ['knowledge/demo', 'knowledge/a', 'suite/sample/docs'] });
    assert.equal(r.ok, false);
    const joined = r.errors.join('\n');
    assert.match(joined, /forbidden YAML 'sources:' wall/);
    assert.match(joined, /invalid live status 'deprecated'/);
    assert.match(joined, /exceeds spec hard cap/);
    assert.match(joined, /router omits child file 'bad.md'/);
    assert.match(joined, /directory depth 4 exceeds max 3/);
    assert.match(joined, /covers glob matches 0 files/);
    assert.match(joined, /leaks pack-specific term/);
  } finally { fx.cleanup(); }
});

test('integration: live world + suite/tendon + ADRs 0011/0012/0016 pass v2 validation with 0 errors and 0 grandfathered', () => {
  const r = validateV2({ root: ROOT, targets: DEFAULT_PILOT_TARGETS, legacyForbidden: DEFAULT_LEGACY_FORBIDDEN });
  assert.equal(r.ok, true, 'Validation errors:\n' + r.errors.join('\n'));
  assert.ok(r.stats.files >= 25, 'expected >=25 canonical v2 pilot docs, got ' + r.stats.files);
  assert.ok(r.stats.coversMatched >= 300, 'expected >=300 real repo files bound by covers:, got ' + r.stats.coversMatched);
});

test('map.json and llms-pilot.txt: branches that change different pages merge by themselves, to what the generator writes', () => {
  const dir = tempDir('kv2-merge-');
  const TARGETS = ['knowledge/world', 'suite/loom/docs', 'suite/mill/docs'];
  const put = (rel, summary, more = [], size = 100) => {
    fs.mkdirSync(path.dirname(path.join(dir, rel)), { recursive: true });
    fs.writeFileSync(path.join(dir, rel), ['---', `title: ${rel}`, `summary: ${summary}`, `kind: ${rel.endsWith('index.md') ? 'router' : 'spec'}`, ...more, '---', 'x'.repeat(size)].join('\n'));
  };
  const base = () => {
    fs.rmSync(dir, { recursive: true, force: true });
    for (const d of ['knowledge/world', 'knowledge/world/bogs', 'knowledge/world/caves', 'suite/loom/docs', 'suite/mill/docs']) put(`${d}/index.md`, `Router of ${d} (0.1.0).`);
    put('knowledge/world/bogs/old.md', 'An old page.');
  };
  // Each adds a page that depends on the same router, changes a mod whose line stands next to the other's, and edits one more
  // page that the other edits too (its size alone tells the two apart here).
  const shared = (size) => put('knowledge/world/bogs/old.md', 'An old page.', [], size);
  const depends = ['depends_on:', '  - knowledge/world/index.md'];
  const one = () => { put('knowledge/world/bogs/peat.md', 'What peat is.', depends, 5000); put('suite/loom/docs/index.md', 'Router of suite/loom/docs (0.2.0).', [], 3000); shared(180); };
  const two = () => { put('knowledge/world/caves/moss.md', 'What moss is.', depends, 9000); put('suite/mill/docs/index.md', 'Router of suite/mill/docs (0.3.0).', [], 7000); shared(260); };
  const made = (...changes) => { base(); changes.forEach((c) => c()); const map = buildMap(dir, TARGETS); return { 'map.json': renderMap(map), 'llms-pilot.txt': renderLlmsPilot(map) }; };
  try {
    const before = made(), ours = made(one), theirs = made(two), both = made(one, two);
    for (const list of Object.keys(both)) {
      const files = [ours, before, theirs].map((m, i) => { const f = path.join(dir, `${i}-${list}`); fs.writeFileSync(f, m[list]); return f; });
      const r = spawnSync('git', ['merge-file', '-p', ...files], { encoding: 'utf8' });
      assert.equal(r.status, 0, `${list} conflicts:\n${r.stdout || r.error}`);
      assert.equal(r.stdout, both[list], `${list} merges to something the generator does not write`);
    }
  } finally { fs.rmSync(dir, { recursive: true, force: true }); }
});

test('integration: covers-drift pinpoints exact affected docs + transitive used_by backlinks', () => {
  const map = buildMap(ROOT);
  // Scenario A: Editing a Tendon Java solver file
  const dTendon = detectDrift(map, ['suite/tendon/src/main/java/dev/acemagex/tendon/core/Walker.java']);
  const directTendon = dTendon.direct.map((x) => x.doc);
  assert.ok(directTendon.includes('suite/tendon/docs/index.md'));
  assert.ok(directTendon.includes('suite/tendon/docs/architecture.md'));
  assert.ok(dTendon.transitive.includes('knowledge/world/creatures/leshy-design.md'), 'expected Leshy doc in transitive used_by');

  // Scenario B: Editing a biome injector file
  const dBiome = detectDrift(map, ['minecraft/kubejs/data/faetouched/lithostitched/biome_injector/retarget_forest.json']);
  const directBiome = dBiome.direct.map((x) => x.doc);
  assert.ok(directBiome.includes('knowledge/world/worldgen/biomes-and-injectors.md'));
  assert.ok(directBiome.includes('knowledge/decisions/0012-disabling-biomes.md'));

  // Scenario C: Editing Leshy leap script triggers BOTH the Leshy spec and KubeJS lessons!
  const dLeshy = detectDrift(map, ['minecraft/kubejs/server_scripts/faetouched_leshy_leap.js']);
  assert.deepEqual(dLeshy.direct.map((x) => x.doc), [
    'knowledge/lessons/kubejs.md',
    'knowledge/world/creatures/leshy-design.md',
  ]);

  // Scenario D (Wave 2): Editing a Faetouched Fixes worldgen class triggers fixes/docs/worldgen-and-c2me.md
  const dFixes = detectDrift(map, ['fixes/src/main/java/net/faetouched/fixes/fix/lithostitched/ParameterOrder.java']);
  assert.ok(dFixes.direct.map((x) => x.doc).includes('fixes/docs/worldgen-and-c2me.md'));

  // Scenario E (Wave 2): Editing a Knack schema triggers suite/knack/docs/knack-files.md
  const dKnack = detectDrift(map, ['suite/knack/schemas/knack.schema.json']);
  assert.ok(dKnack.direct.map((x) => x.doc).includes('suite/knack/docs/knack-files.md'));

  // Scenario F (Wave 3): Editing live gases & metals scripts triggers gameplay/gases/* and gameplay/materials/metals-and-ores.md
  const dGas = detectDrift(map, ['minecraft/kubejs/server_scripts/faetouched_gases.js']);
  assert.ok(dGas.direct.map((x) => x.doc).includes('knowledge/gameplay/gases/reactions.md'));
  assert.ok(dGas.direct.map((x) => x.doc).includes('knowledge/gameplay/gases/catalog-and-simulation.md'));
  const dMetals = detectDrift(map, ['minecraft/kubejs/server_scripts/faetouched_metals.js']);
  assert.ok(dMetals.direct.map((x) => x.doc).includes('knowledge/gameplay/materials/metals-and-ores.md'));
  const dTendonAsset = detectDrift(map, ['minecraft/kubejs/assets/faetouched/tendon/leshy.json']);
  assert.ok(dTendonAsset.direct.map((x) => x.doc).includes('knowledge/technical/suite-bridges/suite-tendon.md'));

  // Scenario G (Wave 4): Editing tools/mbd2-gen.js & BetterEnd config triggers technical/mbd2 & technical/mods docs
  const dMbd2 = detectDrift(map, ['tools/mbd2-gen.js']);
  assert.ok(dMbd2.direct.map((x) => x.doc).includes('knowledge/technical/mbd2/mbd2-file-format.md'));
  const dBetterEnd = detectDrift(map, ['minecraft/config/betterend/structures_toggle.json']);
  assert.ok(dBetterEnd.direct.map((x) => x.doc).includes('knowledge/technical/mods/worldgen/betterend.md'));

  // Scenario H (Wave 5): Editing headless-test.js & board-lib.js triggers guides/testing, lessons/suite-and-testing & maintainer/job-board
  const dHeadless = detectDrift(map, ['tools/headless-test.js']);
  assert.ok(dHeadless.direct.map((x) => x.doc).includes('knowledge/guides/testing/headless-server.md'));
  assert.ok(dHeadless.direct.map((x) => x.doc).includes('knowledge/lessons/suite-and-testing.md'));
  const dBoard = detectDrift(map, ['tools/board-lib.js']);
  assert.ok(dBoard.direct.map((x) => x.doc).includes('knowledge/maintainer/job-board.md'));
});

test('benchmark: v2 fractal retrieval reads far fewer bytes than v1 monoliths for 6 real tasks', () => {
  const arch = (f) => fs.statSync(path.join(ROOT, 'knowledge/archive/pilot-v1-world', f)).size;
  const v2 = (rel) => fs.statSync(path.join(ROOT, rel)).size;
  const llmsBytes = fs.existsSync(path.join(ROOT, 'knowledge/world/llms-pilot.txt'))
    ? fs.statSync(path.join(ROOT, 'knowledge/world/llms-pilot.txt')).size
    : 4500;

  const scenarios = [
    {
      task: 'Find Boss Area Guardian rules (radius, depth cap, tree felling)',
      v1Files: ['mobs.md', 'leshy.md'],
      v2Files: ['knowledge/world/creatures/guardians.md'],
    },
    {
      task: 'Check Lithostitched injector priority stack & pool caveat',
      v1Files: ['0012-disabling-biomes.md', 'worldgen.md', 'fae-glades.md'],
      v2Files: ['knowledge/world/worldgen/biomes-and-injectors.md'],
    },
    {
      task: 'Learn how to add a Tendon IK creature file + render traps',
      v1Files: ['tendon.md', 'leshy.md'],
      v2Files: ['suite/tendon/docs/index.md', 'suite/tendon/docs/data-formats.md'],
    },
    {
      task: 'Check Dynamic Trees structure avoidance + 10 pack structure rules',
      v1Files: ['structure-placement.md', '0016-structure-keep-list.md'],
      v2Files: ['knowledge/world/structures/tools-and-rules.md'],
    },
    {
      task: 'Check Leshy skeleton pivots & palm windows for IK debugging',
      v1Files: ['leshy.md', 'tendon.md'],
      v2Files: ['knowledge/world/creatures/leshy-rig-and-ik.md'],
    },
    {
      task: 'Look up folklore models for the 7 plotline cast members',
      v1Files: ['fae-creatures.md'],
      v2Files: ['knowledge/world/creatures/candidates.md'],
    },
  ];

  console.log('\n=== ACCESS & TOKEN EFFICIENCY BENCHMARK (v1 vs v2) ===');
  for (const s of scenarios) {
    const before = s.v1Files.reduce((sum, f) => sum + arch(f), 0);
    const after = llmsBytes + s.v2Files.reduce((sum, f) => sum + v2(f), 0);
    const pct = (((before - after) / before) * 100).toFixed(0);
    console.log(`  ${s.task}`);
    console.log(`    v1: ${(before / 1024).toFixed(1)} KB (${s.v1Files.length} files) -> v2 (incl. map): ${(after / 1024).toFixed(1)} KB (${s.v2Files.length} leaf)  [${pct}% smaller]`);
    assert.ok(after < before, `expected v2 smaller for "${s.task}"`);
  }
});

let failed = 0;
for (const [name, fn] of tests) {
  try {
    fn();
    console.log('ok   ' + name);
  } catch (e) {
    failed++;
    console.error('FAIL ' + name + '\n     ' + e.message);
  }
}
if (failed) process.exit(1);
console.log(`\nall ${tests.length} knowledge-v2 tests passed`);
