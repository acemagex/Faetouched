#!/usr/bin/env node
// Unit tests for the verification & knowledge-management tool suite:
//   check-docs.js, gen-docs-index.js, id-check.js, check-repo-hygiene.js
'use strict';

const assert = require('assert');
const fs = require('fs');
const { tempDir } = require('./temp.js');
const path = require('path');
const { execFileSync, spawnSync } = require('child_process');

const { checkDocs } = require('./check-docs');
const { generateAll, run: runGen, shortSummary } = require('./gen-docs-index');
const { checkIds, scanText } = require('./id-check');
const { checkHygiene } = require('./check-repo-hygiene');
const { checkMods } = require('./check-mods');
const { exportRef } = require('./prepare-public');
const { covered, changedFiles, findTests } = require('./test-editors');

function mkTmp() {
  return tempDir('ft-verify-test-');
}

function write(dir, rel, text) {
  const abs = path.join(dir, rel);
  fs.mkdirSync(path.dirname(abs), { recursive: true });
  fs.writeFileSync(abs, text, 'utf8');
}

async function runTests() {
  let passed = 0;
  const test = async (name, fn) => {
    await fn();
    passed++;
    console.log(`  ok - ${name}`);
  };

  console.log('Running verification suite unit tests...');

  await test('check-docs catches oversized doc, long description, long single line, and broken links', () => {
    const d = mkTmp();
    try {
      write(d, 'knowledge/systems/good.md', [
        '---',
        'type: Pack System',
        'title: Good System',
        'summary: Short clear one-sentence description.',
        'status: active',
        '---',
        '',
        '# Overview',
        '',
        'Links to [self](good.md) cleanly.',
      ].join('\n'));
      write(d, 'knowledge/decisions/0001-huge.md', [
        '---',
        'type: Decision',
        'title: Huge Decision',
        'description: ' + 'x'.repeat(280),
        'status: stable',
        '---',
        '',
        'y'.repeat(11000),
        '',
        'Broken [link](missing.md).',
      ].join('\n'));
      const res = checkDocs(d, { strict: true, ci: true });
      assert.strictEqual(res.ok, false);
      assert(res.errors.some((e) => e.includes('summary/description is 280 chars')), 'should fail long description');
      assert(res.errors.some((e) => e.includes('exceeds 10 KB budget')), 'should fail oversized ADR');
      assert(res.errors.some((e) => e.includes('11000 chars')), 'should fail long line');
      assert(res.errors.some((e) => e.includes('broken link -> missing.md')), 'should fail broken link');
    } finally {
      fs.rmSync(d, { recursive: true, force: true });
    }
  });

  await test('check-docs exempts archive/ from active size budgets and ignores runtime links in CI', () => {
    const d = mkTmp();
    try {
      write(d, 'knowledge/archive/old-monolith.md', 'z'.repeat(50000));
      write(d, 'knowledge/systems/runtime.md', [
        '---',
        'type: Pack System',
        'title: Runtime Link Test',
        'summary: Valid doc referencing git-ignored local output.',
        'status: active',
        '---',
        '',
        'See [export](../../minecraft/local/visualizer/mobs.json).',
      ].join('\n'));
      const res = checkDocs(d, { strict: true, ci: true });
      assert.strictEqual(res.ok, true, `unexpected errors: ${res.errors.join('; ')}`);
    } finally {
      fs.rmSync(d, { recursive: true, force: true });
    }
  });

  await test('gen-docs-index writes deterministic llms.txt, mod-catalog.md, and timeline.json', () => {
    const d = mkTmp();
    try {
      write(d, 'AGENTS.md', '# Agents\n');
      write(d, 'reference/modlist.csv', '"name","mod_ids","version","source","enabled"\n"Create","create","6.0.10","Modrinth","True"\n"OldMod","oldmod","1.0","CurseForge","False"\n');
      write(d, 'knowledge/technical/mods/core-and-tooling/create.md', '---\ntitle: Create\nsummary: Kinetic machinery.\nkind: reference\nstatus: active\nupdated: 2026-12-20\n---\n# Create\n');
      write(d, 'knowledge/decisions/0001-test.md', '---\ntype: Decision\ntitle: 0001 Test\nsummary: We picked X.\nstatus: stable\ndate: 2026-12-01\n---\n# Decision\n');
      const w = runGen(d, 'write');
      assert.strictEqual(w.written.length, 3);
      const c = runGen(d, 'check');
      assert.strictEqual(c.ok, true);
      const tl = JSON.parse(fs.readFileSync(path.join(d, 'knowledge/timeline.json'), 'utf8'));
      assert.strictEqual(tl.entries.length, 1);
      assert.strictEqual(tl.entries[0].date, '2026-12-01');
      const cat = fs.readFileSync(path.join(d, 'knowledge/generated/mod-catalog.md'), 'utf8');
      assert(cat.includes('[Create](../technical/mods/core-and-tooling/create.md)'));
      assert(cat.includes('OldMod'));
    } finally {
      fs.rmSync(d, { recursive: true, force: true });
    }
  });

  await test('llms.txt and timeline.json: branches that change different pages merge by themselves, to what the generator writes', () => {
    const page = (d, rel, summary) => write(d, rel, `---\ntitle: ${rel}\nsummary: ${summary}\nkind: spec\nstatus: active\nupdated: 2026-12-20\n---\n# Page\n`);
    // The two mods' lines stand next to each other, and so do the two old pages'; each side also adds a page of its own.
    const one = (d) => { page(d, 'suite/loom/docs/index.md', 'Loom (0.2.0).'); page(d, 'knowledge/world/bogs.md', 'Wet bogs.'); page(d, 'knowledge/world/ants.md', 'New: ants.'); };
    const two = (d) => { page(d, 'suite/mill/docs/index.md', 'Mill (0.3.0).'); page(d, 'knowledge/world/caves.md', 'Deep caves.'); page(d, 'knowledge/world/moss.md', 'New: moss.'); };
    const made = (...changes) => {
      const d = mkTmp();
      try {
        write(d, 'AGENTS.md', '# Agents\n');
        write(d, 'reference/modlist.csv', '"name","mod_ids","version","source","enabled"\n');
        for (const m of ['loom', 'mill']) page(d, `suite/${m}/docs/index.md`, `${m} (0.1.0).`);
        for (const p of ['bogs', 'caves']) page(d, `knowledge/world/${p}.md`, `${p}.`);
        changes.forEach((c) => c(d));
        runGen(d, 'write');
        return ['llms.txt', 'knowledge/timeline.json'].map((f) => fs.readFileSync(path.join(d, f), 'utf8'));
      } finally {
        fs.rmSync(d, { recursive: true, force: true });
      }
    };
    const d = mkTmp();
    try {
      const sides = [made(one), made(), made(two)];
      made(one, two).forEach((want, k) => {
        const files = sides.map((lists, i) => { write(d, `${i}.txt`, lists[k]); return path.join(d, `${i}.txt`); });
        const r = spawnSync('git', ['merge-file', '-p', ...files], { encoding: 'utf8' });
        assert.strictEqual(r.status, 0, `conflicts:\n${r.stdout || r.error}`);
        assert.strictEqual(r.stdout, want);
      });
    } finally {
      fs.rmSync(d, { recursive: true, force: true });
    }
  });

  await test('id-check catches unknown/disabled namespace and respects id-check-ignore', () => {
    const known = { allowedNs: new Set(['minecraft', 'create', 'faetouched']), ids: new Set(['minecraft:stone', 'create:andesite_alloy']), tags: new Set() };
    const code = [
      'const a = "create:andesite_alloy";',
      'const b = "feywild:fake_item";',
      'const c = "feywild:ignored_item"; // id-check-ignore',
      'const d = "https://example.com";',
    ].join('\n');
    const hits = scanText(code, 'test.js', known);
    assert.strictEqual(hits.length, 1);
    assert.strictEqual(hits[0].id, 'feywild:fake_item');
  });

  await test('id-check knows a wrong name within a known mod, wherever in a line it stands, and a tag from a thing', () => {
    const known = { allowedNs: new Set(['minecraft', 'create', 'c']), ids: new Set(['minecraft:stone', 'minecraft:pig', 'create:cogwheel']), tags: new Set(['minecraft:logs', 'c:ores']) };
    const told = (code, file = 'a.js', exceptions, used) => scanText(code, file, known, exceptions, used).map((h) => h.id);
    const right = [
      "e.shaped('2x create:cogwheel', ['minecraft:stone[custom_name=x]', '#minecraft:logs'])",
      "run('execute as @e[type=minecraft:pig] run setblock ~ ~ ~ minecraft:stone') // not minecraft:stoone",
      "if (b.hasTag('minecraft:logs')) x = { \"tag\": \"c:ores\" }",
      "var id = 'minecraft:st' + kind, all = 'minecraft:*', t = `minecraft:${wood}_log and minecraft:oak_${what}`, at = 'x:y'",
      '// see "minecraft:nothing"',
    ];
    for (const line of right) assert.deepStrictEqual(told(line), [], line);
    assert.deepStrictEqual(told("ServerEvents.tags('block', e => { e.add('c:ores', 'minecraft:stone') })"), []);
    assert.deepStrictEqual(told('give @s minecraft:stone 1', 'a.mcfunction'), []);
    for (const [line, id, file] of [
      ["x = 'minecraft:not_a_real_item_xyz'", 'minecraft:not_a_real_item_xyz'],
      ['x = "3x create:cogwhel"', 'create:cogwhel'],
      ["x = 'minecraft:stoone[custom_name=x]'", 'minecraft:stoone'],
      ["run('setblock ~ ~ ~ minecraft:stoone')", 'minecraft:stoone'],
      ['give @s minecraft:stoone 1', 'minecraft:stoone', 'a.mcfunction'],
      ['x = "#minecraft:log"', '#minecraft:log'],
      ["x = '#c:ore'", '#c:ore'],
      ["x = '#minecraft:stone'", '#minecraft:stone'],
      ["e.shapeless('minecraft:stone', ['minecraft:logs'])", 'minecraft:logs'],
      ["if (b.hasTag('minecraft:logz')) x()", 'minecraft:logz'],
      ["e.add('c:ores', 'minecraft:stone')", 'c:ores'], // no tag event in this file
    ]) assert.deepStrictEqual(told(line, file), [id], line);
    const excuse = { optionalNamespaces: [], harmless: [{ names: ['minecraft:made_up'], in: ['a.js'], reason: 'a test makes it' }] };
    const used = new Set();
    assert.deepStrictEqual(told("x = 'minecraft:made_up'", 'a.js', excuse, used), []);
    assert.deepStrictEqual([...used], ['minecraft:made_up in a.js']);
    assert.deepStrictEqual(told("x = 'minecraft:made_up'", 'b.js', excuse), ['minecraft:made_up'], 'an excuse holds in its own files only');
  });

  await test("id-check: the pack's and the suite's own files define names, what git ignores counts for nothing, and an idle excuse is told", () => {
    const d = mkTmp();
    const git = (...a) => execFileSync('git', ['-C', d, ...a], { stdio: 'ignore' });
    const told = () => checkIds(d).errors.map((e) => `${e.file.split('/').pop()} ${e.id}`).sort();
    try {
      write(d, 'reference/modlist.csv', '"name","mod_ids","version","enabled"\n');
      write(d, 'reference/dumps/item.txt', 'minecraft:stone\n');
      write(d, 'reference/dumps/tag-names.txt', '#minecraft:logs\n');
      write(d, 'reference/dumps/extra-ids-x.txt', '# seen in a jar\nminecraft:block.wood.hit\n');
      write(d, '.gitignore', 'trial*.json\n');
      write(d, 'suite/cantrip/src/main/resources/data/cantrip/cantrip/element/ice.json', '{}');
      write(d, 'suite/cantrip/src/test/resources/data/cantrip/cantrip/element/mud.json', '{}');
      write(d, 'minecraft/kubejs/data/faetouched/tags/block/veins/tin.json', '{}');
      write(d, 'minecraft/kubejs/data/faetouched/loot_table/chest/old.json', '{}');
      write(d, 'minecraft/kubejs/data/faetouched/loot_table/trial_loot.json', '{ "x": "minecraft:not_there" }');
      write(d, 'minecraft/kubejs/assets/faetouched/heddle_effects/puff.json', '{}');
      write(d, 'tools/headless-test.d/x.json', '{ "ignoreIds": { "cantrip:ice": "an element", "faetouched:puff": "an effect" } }');
      write(d, 'minecraft/kubejs/server_scripts/a.js', [
        "e.shapeless('minecraft:stone', '#faetouched:veins/tin').id('faetouched:gases/stone')",
        "x = ['cantrip:ice', 'faetouched:chest/old', 'faetouched:puff', 'faetouched:gases/stone', 'minecraft:block.wood.hit', '#minecraft:logs']",
      ].join('\n'));
      git('init', '-q');
      assert.deepStrictEqual(told(), []);
      write(d, 'minecraft/kubejs/server_scripts/b.js', "x = ['cantrip:mud', 'faetouched:trial_loot', 'faetouched:veins/tin', 'faetouched:gases/stoone', 'minecraft:gone']");
      assert.deepStrictEqual(told(), ['b.js cantrip:mud', 'b.js faetouched:gases/stoone', 'b.js faetouched:trial_loot', 'b.js faetouched:veins/tin', 'b.js minecraft:gone']);
      fs.rmSync(path.join(d, 'minecraft/kubejs/server_scripts/b.js'));
      write(d, 'reference/dumps/item.txt', 'minecraft:dirt\n');
      assert.deepStrictEqual(told(), ['a.js minecraft:stone'], 'a name that leaves the lists');
      const harmless = (names) => write(d, 'tools/id-check.json', JSON.stringify({ harmless: [{ names, in: ['minecraft/kubejs/server_scripts/a.js'], reason: 'r' }] }));
      harmless(['minecraft:stone']);
      assert.deepStrictEqual(told(), []);
      harmless(['minecraft:stone', 'minecraft:gravel']);
      assert.deepStrictEqual(told(), ['id-check.json minecraft:gravel']);
      write(d, 'tools/id-check.json', '{ "harmless": [{ "names": ["minecraft:stone"], "in": ["a.js"] }] }');
      assert.throws(() => checkIds(d), /needs names, in \(files\) and a reason/);
    } finally {
      fs.rmSync(d, { recursive: true, force: true });
    }
  });

  await test('id-check: a name of ours that a pack server will not know is told, and one list is enough', () => {
    const d = mkTmp();
    const told = () => checkIds(d).errors.map((e) => `${e.id} ${(/reference\/dumps\/[^:]+/.exec(e.reason) || ['?'])[0]}`).sort();
    const listed = (...ids) => write(d, 'tools/headless-test.d/armour.json', JSON.stringify({ ignoreIds: Object.fromEntries(ids.map((id) => [id, 'why'])) }));
    const data = 'minecraft/kubejs/data/faetouched';
    try {
      write(d, 'reference/modlist.csv', '"name","mod_ids","version","enabled"\n');
      write(d, 'reference/dumps/item.txt', 'minecraft:stone\n');
      write(d, 'reference/dumps/extra-ids-stint.txt', '# Step types, and what a script makes\nstint:link\nstint:tap  # held by no registry\nstint:hollow  # held by minecraft:sound_event\nfaetouched:by_a_loop\nminecraft:block.wood.hit\nstint:board\nfaetouched:ring\nfaetouched:ward\nfaetouched:filler\nfaetouched:by_a_list\nfaetouched:flowing_mist\nfaetouched:heddle_prop/moth\n');
      // what a registry, a recipe, a loot table or a tag of ours holds
      write(d, 'suite/stint/src/main/java/a/Things.java', 'private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, "stint");\nstatic final X BOARD = BLOCKS.register("board", () -> new Board());\nstatic final Y LINK = Steps.type("link");');
      write(d, 'minecraft/kubejs/startup_scripts/a.js', "var WARD = 'faetouched:ward'\ne.create(WARD)\ne.create('faetouched:ring').displayName('Ring')");
      write(d, 'minecraft/kubejs/server_scripts/a.js', "ServerEvents.tags('block', e => { e.add('faetouched:filler', 'minecraft:stone') })\nweave('faetouched:weave_linen')\ne.shapeless('faetouched:ring', ['minecraft:stone']).id('faetouched:make_ring')");
      write(d, 'minecraft/kubejs/assets/faetouched/lang/en_us.json', '{ "item.faetouched.by_a_list": "By a list" }');
      write(d, `${data}/qualia/carry/weave_linen.json`, '{ "target": "faetouched:weave_linen" }');
      write(d, `${data}/effluvia/gas/mist.json`, '{}');
      write(d, `${data}/loot_table/chest.json`, '{ "a": "faetouched:chest", "b": "#faetouched:filler", "c": ["faetouched:ward", "faetouched:by_a_list", "faetouched:make_ring", "faetouched:flowing_mist"], "d": ["stint:board", "stint:hollow", "minecraft:block.wood.hit"] }');
      assert.deepStrictEqual(told(), []);
      // The planted faults, as armour's names of 2026-12-31: a file, a model, a sound, a step type. Two stand in an extra-ids list.
      write(d, `${data}/stint/sequence/armour/sheet.json`, '{ "type": "stint:link", "model": "faetouched:heddle_prop/ring", "sound": "faetouched:armour.link", "x": "stint:tap" }');
      write(d, `${data}/stint/target/armour/board.json`, '{ "sequence": "faetouched:armour/sheet", "gives": "faetouched:by_a_loop" }');
      write(d, 'minecraft/kubejs/assets/faetouched/models/heddle_prop/ring.json', '{}');
      write(d, 'minecraft/kubejs/assets/faetouched/sounds.json', '{ "armour.link": {} }');
      write(d, 'reference/dumps/extra-ids-armour.txt', 'faetouched:armour.link\n');
      const all = checkIds(d).errors;
      assert.deepStrictEqual(all.map((e) => e.id).sort(), ['faetouched:armour.link', 'faetouched:armour/sheet', 'faetouched:by_a_loop', 'faetouched:heddle_prop/ring', 'stint:link', 'stint:tap']);
      const of = (id) => all.find((e) => e.id === id);
      assert.deepStrictEqual([of('stint:link').file, of('stint:link').line], [`${data}/stint/sequence/armour/sheet.json`, 1]);
      assert.match(of('stint:link').reason, /its line in reference\/dumps\/extra-ids-stint\.txt: "stint:link  # held by nothing: /);
      assert.match(of('faetouched:armour.link').reason, /extra-ids-armour\.txt/);
      assert.ok(of('faetouched:armour/sheet').reason.includes('extra-ids-<mod or system>.txt'));
      // On the server's own list they are right without an extra-ids file, and with a word in one without that list.
      listed('faetouched:armour.link', 'faetouched:armour/sheet', 'faetouched:heddle_prop/ring', 'stint:link', 'stint:tap');
      assert.deepStrictEqual(checkIds(d).errors.map((e) => e.id), ['faetouched:by_a_loop']);
      write(d, 'reference/dumps/extra-ids-armour.txt', 'faetouched:by_a_loop  # held by minecraft:item\n');
      assert.deepStrictEqual(told(), []);
      listed('faetouched:armour/sheet', 'faetouched:heddle_prop/ring');
      write(d, 'reference/dumps/extra-ids-armour.txt', 'faetouched:by_a_loop  # held by minecraft:item\nfaetouched:armour.link  # held by nothing: a sound\r\nstint:link  # held by nothing: a step type\nstint:tap # held by nothing: another\n');
      assert.deepStrictEqual(told(), []);
      // A recipe that only a test or a script behind a gate makes is not on a plain server.
      write(d, 'minecraft/kubejs/server_scripts/test_world/tests/t.js', "a.id('faetouched:in_a_test')");
      write(d, 'minecraft/kubejs/server_scripts/gated.js', "if (JsonIO.read('local/suite-test.json')) e.shapeless('minecraft:stone', []).id('faetouched:behind_a_gate')");
      assert.deepStrictEqual(checkIds(d).errors.map((e) => e.id).sort(), ['faetouched:behind_a_gate', 'faetouched:in_a_test']);
    } finally {
      fs.rmSync(d, { recursive: true, force: true });
    }
  });

  await test('id-check: a made-up name fails against the real lists, and an option it does not know is refused', () => {
    const d = mkTmp();
    const run = (...a) => spawnSync(process.execPath, [path.join(__dirname, 'id-check.js'), ...a], { encoding: 'utf8' });
    try {
      write(d, 'planted.js', "e.shapeless('minecraft:stone', ['minecraft:not_a_real_item_xyz'])\n");
      const r = run(path.join(d, 'planted.js'));
      assert.strictEqual(r.status, 1, r.stdout + r.stderr);
      assert.match(r.stderr, /planted\.js:1 minecraft:not_a_real_item_xyz \(/);
      assert.match(r.stdout, / 1 error\(s\)/);
      write(d, 'planted.js', "e.shapeless('minecraft:stone', ['minecraft:dirt'])\n");
      assert.strictEqual(run(path.join(d, 'planted.js')).status, 0);
      assert.strictEqual(run('--full-ids').status, 2);
    } finally {
      fs.rmSync(d, { recursive: true, force: true });
    }
  });

  await test('id-check tells what our resource files for other mods name and nothing has', () => {
    const d = mkTmp();
    const file = (rel, o) => write(d, `minecraft/kubejs/assets/${rel}`, JSON.stringify(o, null, 2));
    const told = () => checkIds(d).errors.map((e) => `${path.basename(e.file)}:${e.line} ${e.id}`).sort();
    try {
      write(d, 'reference/modlist.csv', '"name","mod_ids","version","enabled"\n"Trees","trees","1","True"\n"Gone","gone","1","False"\n');
      write(d, 'reference/dumps/block.txt', 'trees:fir_leaves\r\ntrees:pot/fir\r\n');
      write(d, 'reference/dumps/item.txt', 'trees:fir_seed\n');
      write(d, 'reference/dumps/entity_type.txt', 'trees:falling_tree\n');
      write(d, 'reference/dumps/extra-assets.txt', '# trees-1.jar\ntrees:models/block/fir.json\ntrees:textures/block/fir.png\n');
      file('trees/lang/en_us.json', { 'block.trees.fir_leaves': 'Fir Leaves', 'block.trees.pot.fir': 'Potted Fir', 'item.trees.fir_seed.tooltip': 'Plant it', 'entity.trees.falling_tree': 'Falling Tree', 'key.trees.fell': 'Fell' });
      file('trees/models/block/fir_crumbs.json', { parent: 'trees:block/fir', textures: { particle: 'trees:block/fir', side: '#particle' } });
      file('trees/blockstates/fir_leaves.json', { variants: { '': [{ model: 'trees:block/fir_crumbs', y: 90 }] } });
      file('faetouched/lang/en_us.json', { 'block.faetouched.made_by_a_script': 'Ours' });
      assert.deepStrictEqual(told(), []);
      // a clip of our own, its times as text: JavaScript would sort a whole number to the front
      const clip = (...times) => write(d, 'minecraft/kubejs/assets/faetouched/animations/entity/a.animation.json', `{ "animations": { "rest": { "bones": { "left": { "rotation": { ${times.map((x) => `"${x}": [0, 0, 0]`).join(', ')} } } } } } }`);
      clip('0.0', '4.0', '2.0');
      assert.deepStrictEqual(told(), ['a.animation.json:1 rest, left, rotation: 0.0 4.0 2.0']);
      clip('0.0', '2', '4.0');
      assert.deepStrictEqual(told(), ['a.animation.json:1 rest, left, rotation: 2 0.0 4.0']);
      clip('0.0', '2.0', '4.0');
      assert.deepStrictEqual(told(), []);
      file('trees/lang/en_us.json', { 'block.trees.fir_leaves': 'Fir Leaves', 'block.trees.fir_leafs': 'Fir Leaves' });
      file('trees/models/block/fir_crumbs.json', { parent: 'trees:block/fur', textures: { particle: 'trees:block/furs' } });
      file('trees/blockstates/fir_leaf.json', { multipart: [{ apply: { model: 'trees:block/fir_crumb' } }] });
      file('gone/lang/en_us.json', {});
      assert.deepStrictEqual(told(), [
        'en_us.json:1 gone',
        'en_us.json:3 block.trees.fir_leafs',
        'fir_crumbs.json:2 trees:models/block/fur.json',
        'fir_crumbs.json:4 trees:textures/block/furs.png',
        'fir_leaf.json:1 trees:fir_leaf',
        'fir_leaf.json:5 trees:models/block/fir_crumb.json',
      ]);
    } finally {
      fs.rmSync(d, { recursive: true, force: true });
    }
  });

  await test('check-repo-hygiene catches hardcoded machine path, secret token, and oversized AGENTS.md', async () => {
    const d = mkTmp();
    try {
      execFileSync('git', ['init', '-q'], { cwd: d });
      write(d, 'AGENTS.md', 'a'.repeat(9000));
      write(d, 'README.md', 'Open C:\\Users\\Ace\\secret\\dir\n');
      write(d, 'suite/gradle.properties', 'mod_license=All Rights Reserved\n');
      write(d, 'leak.txt', 'const k = "ghp_' + 'A1b2C3d4E5f6'.repeat(3) + '";\n');
      execFileSync('git', ['add', '--', '.'], { cwd: d });
      const res = await checkHygiene(d, { publicAudit: true });
      assert.strictEqual(res.ok, false);
      assert(res.errors.some((e) => e.includes('known token format')), 'should catch GitHub token');
      assert(res.errors.some((e) => e.includes('AGENTS.md') && e.includes('exceeds')), 'should catch oversized AGENTS.md');
      assert(res.errors.some((e) => e.includes('hardcoded local machine path')), 'should catch local path');
      assert(res.errors.some((e) => e.includes('All Rights Reserved')), 'should catch ARR placeholder');
    } finally {
      fs.rmSync(d, { recursive: true, force: true });
    }
  });

  await test('shortSummary trims cleanly at sentence boundaries', () => {
    const s = shortSummary('First clean sentence here is just over thirty characters. Second sentence makes it way too long ' + 'x'.repeat(200), 150);
    assert.strictEqual(s, 'First clean sentence here is just over thirty characters.');
  });

  await test('prepare-public exports strictly from HEAD, ignoring dirty working-tree edits and excluded paths', () => {
    const d = mkTmp();
    const out = mkTmp();
    try {
      execFileSync('git', ['init', '-q', '-b', 'main'], { cwd: d });
      execFileSync('git', ['config', 'user.name', 'Test'], { cwd: d });
      execFileSync('git', ['config', 'user.email', 'test@example.invalid'], { cwd: d });
      write(d, 'tools/public-exclude.json', JSON.stringify({ excludePaths: ['.claude/routing-log.md'] }));
      write(d, 'README.md', 'committed version\n');
      write(d, '.claude/routing-log.md', 'private log\n');
      execFileSync('git', ['add', '--', '.'], { cwd: d });
      execFileSync('git', ['commit', '-q', '-m', 'init'], { cwd: d });
      // Dirty working-tree modification + untracked file must NOT leak into export.
      write(d, 'README.md', 'dirty uncommitted edit\n');
      write(d, 'untracked.txt', 'should not export\n');

      const res = exportRef(d, out, { ref: 'HEAD' });
      assert.strictEqual(res.copied, 2);
      assert.strictEqual(res.excluded, 1);
      assert.strictEqual(fs.readFileSync(path.join(out, 'README.md'), 'utf8'), 'committed version\n');
      assert.strictEqual(fs.existsSync(path.join(out, 'untracked.txt')), false);
      assert.strictEqual(fs.existsSync(path.join(out, '.claude/routing-log.md')), false);
    } finally {
      fs.rmSync(d, { recursive: true, force: true });
      fs.rmSync(out, { recursive: true, force: true });
    }
  });

  await test('check-mods catches missing/disabled dependencies, missing tier entries, and untracked .pw.toml', () => {
    const d = mkTmp();
    try {
      execFileSync('git', ['init', '-q', '-b', 'main'], { cwd: d });
      write(d, 'reference/modlist.csv', [
        '"name","mod_ids","version","enabled","file"',
        '"Alpha","alpha","1.0","True","alpha-1.0.jar"',
        '"Beta","beta","1.0","False","beta-1.0.jar"',
      ].join('\n'));
      write(d, 'reference/mod-meta.json', JSON.stringify([
        { name: 'Alpha', mod_ids: ['alpha'], enabled: true, file: 'alpha-1.0.jar', requires: ['beta', 'gamma'], bundled_ids: [] },
        { name: 'Beta', mod_ids: ['beta'], enabled: false, file: 'beta-1.0.jar', requires: [], bundled_ids: [] },
      ]));
      write(d, 'reference/testpack-tiers.json', JSON.stringify({ schemaVersion: 1, mods: {} }));
      write(d, 'minecraft/mods/.index/new-mod.pw.toml', 'name = "New"\n');
      const res = checkMods(d, { ci: false });
      assert.strictEqual(res.ok, false);
      assert(res.errors.some((e) => e.includes("requires 'beta', which is disabled")), 'should catch disabled dep');
      assert(res.errors.some((e) => e.includes("requires 'gamma', which is missing")), 'should catch missing dep');
      assert(res.errors.some((e) => e.includes('missing entry in reference/testpack-tiers.json')), 'should catch missing tier');
      assert(res.warnings.some((w) => w.includes('untracked .pw.toml')), 'should warn on untracked .pw.toml');
    } finally {
      fs.rmSync(d, { recursive: true, force: true });
    }
  });

  await test('check-mods asks why a mod is off, and the catalog shows it', () => {
    const d = mkTmp();
    try {
      const list = (enabled) => write(d, 'reference/modlist.csv', ['"name","mod_ids","version","enabled","file"', `"Beta","beta beta_api","1.0","${enabled}","beta.jar"`, '"No Id","","","False","noid.jar"'].join('\n'));
      const off = (mods) => { write(d, 'reference/mods-off.json', JSON.stringify({ mods })); return checkMods(d, { ci: true }).errors.filter((e) => /mods-off/.test(e)); };
      const noid = { since: '2026-12-30', reason: 'It hangs a world' };
      list('False');
      assert.strictEqual(checkMods(d, { ci: true }).errors.filter((e) => /nothing says why/.test(e)).length, 2, 'no file at all');
      assert.deepStrictEqual(off({ beta: { since: '2026-12-30', reason: 'Too loud | at night' }, 'No Id': noid }), []);
      const { buildModCatalog } = require('./gen-docs-index.js');
      assert.match(buildModCatalog(d), /\| Beta \| .*\| Too loud \\\| at night \(since 2026-12-30\) \|/);
      // the planted faults
      assert.match(off({ 'No Id': noid }).join(), /Beta is switched off, and nothing says why: add "beta"/);
      for (const beta of [{ reason: 'Too loud at night' }, { since: 'today', reason: 'Too loud at night' }, { since: '2026-12-30', reason: '' }, { since: '2026-12-30', reason: 'x' }]) assert.match(off({ beta, 'No Id': noid }).join(), /'beta' needs the day/, JSON.stringify(beta));
      assert.match(off({ beta: { since: '2026-12-30', reason: 'not recorded' }, 'No Id': noid }).join(), /ask whoever switched it off/);
      list('True');
      assert.match(off({ beta: noid, 'No Id': noid }).join(), /'beta' is not switched off in modlist\.csv/);
    } finally {
      fs.rmSync(d, { recursive: true, force: true });
    }
  });

  await test('check-mods says when our own mods are built against another version than the pack has', () => {
    const d = mkTmp();
    try {
      write(d, 'reference/modlist.csv', ['"name","mod_ids","version","enabled","file"', '"Alpha","alpha","1.0","True","alpha-1.0.jar"'].join('\n'));
      write(d, 'reference/mod-meta.json', JSON.stringify([{ name: 'Alpha', mod_ids: ['alpha'], enabled: true, file: 'alpha-1.0.jar', requires: [], bundled_ids: [] }]));
      write(d, 'reference/testpack-tiers.json', JSON.stringify({ schemaVersion: 1, mods: { alpha: { tier: 'light' } } }));
      write(d, 'mmc-pack.json', JSON.stringify({ components: [{ uid: 'net.minecraft', version: '1.21.1' }, { uid: 'net.neoforged', version: '21.1.2' }] }));
      write(d, 'minecraft/mods/.index/alpha.pw.toml', "filename = 'alpha-1.0.jar'\r\n[update.modrinth]\r\nmod-id = 'PROJ'\r\nversion = 'NEW'\r\n");
      const said = (suite) => {
        write(d, 'suite/gradle.properties', suite);
        return checkMods(d, { ci: true }).warnings.filter((w) => w.startsWith('gradle.properties'));
      };
      assert.deepStrictEqual(said('neo_version=21.1.2\nalpha_modrinth_coord=maven.modrinth:PROJ:NEW\nother_modrinth_coord=maven.modrinth:NOTHERE:X\n'), []);
      const [both] = said('neo_version=21.1.1\r\nalpha_modrinth_coord=maven.modrinth:PROJ:OLD\r\n');
      assert(both.includes('suite: neo_version 21.1.1, the pack has 21.1.2') && both.includes('suite: alpha OLD, the pack has NEW'), both);
    } finally {
      fs.rmSync(d, { recursive: true, force: true });
    }
  });

  await test('test-editors: which paths call for the editor tests, and which files a branch changed', () => {
    for (const p of ['visualizer/src/shared/magic.ts', 'suite/trellis/schemas/species.schema.json', 'suite/newmod/schemas/a/b.schema.json', 'suite/cantrip/gradle.properties', 'minecraft/kubejs/data', 'tools/test-editors.js', 'tools/editor-tests-trace.mjs']) assert(covered(p), `${p} should call for them`);
    for (const p of ['suite/', 'suite/trellis/build.gradle', 'suite/trellis/docs/schemas/x.md', 'suite/cantrip/gradle.properties.bak', 'knowledge/index.md', 'tools/verify.js', 'minecraft/kubejs/database.txt']) assert(!covered(p), `${p} should not`);
    const d = mkTmp();
    try {
      const git = (...args) => execFileSync('git', ['-c', 'user.name=Test', '-c', 'user.email=test@example.invalid', '-c', 'core.autocrlf=false', ...args], { cwd: d, encoding: 'utf8' });
      git('init', '-q', '-b', 'main');
      for (const f of ['same', 'edited', 'gone', 'moved', 'committed']) write(d, `${f}.txt`, `${f}\n`);
      write(d, '.gitignore', 'ignored.txt\n');
      git('add', '--', '.');
      git('commit', '-q', '-m', 'one');
      assert.strictEqual(changedFiles(d), null, 'without origin/main it can\'t say, so the tests run');
      git('update-ref', 'refs/remotes/origin/main', 'HEAD');
      assert.deepStrictEqual(changedFiles(d), []);
      write(d, 'committed.txt', 'other\n');
      git('commit', '-q', '-a', '-m', 'two');
      write(d, 'edited.txt', 'other\n');
      fs.rmSync(path.join(d, 'gone.txt'));
      git('mv', 'moved.txt', 'here.txt');
      write(d, 'new.txt', 'new\n');
      write(d, 'ignored.txt', 'x\n');
      assert.deepStrictEqual(changedFiles(d).sort(), ['committed.txt', 'edited.txt', 'gone.txt', 'here.txt', 'moved.txt', 'new.txt']);
    } finally {
      fs.rmSync(d, { recursive: true, force: true });
    }
  });

  await test('test-editors runs every *.test.ts, wherever it is, and names a test by another ending', () => {
    const d = mkTmp();
    try {
      for (const f of ['a.test.ts', 'shared/deep/b.test.ts', 'c.test.tsx', 'shared/d.spec.ts', 'e.test.mjs', 'latest.ts', 'contest.ts', 'test.ts']) write(d, f, '');
      const names = (list) => list.map((f) => path.relative(d, f).replace(/\\/g, '/'));
      const { tests, unrun } = findTests(d);
      assert.deepStrictEqual(names(tests), ['a.test.ts', 'shared/deep/b.test.ts']);
      assert.deepStrictEqual(names(unrun), ['c.test.tsx', 'e.test.mjs', 'shared/d.spec.ts']);
    } finally {
      fs.rmSync(d, { recursive: true, force: true });
    }
    const magic = findTests(path.join(__dirname, '..', 'visualizer', 'src')).tests.filter((f) => /[\\/]shared[\\/]magic\.test\.ts$/.test(f));
    assert.strictEqual(magic.length, 1, 'visualizer/src/shared/magic.test.ts was run by no check until 2026-12-24');
  });

  console.log(`\nAll ${passed} tests passed.`);
}

runTests().catch((e) => {
  console.error(e);
  process.exit(1);
});
