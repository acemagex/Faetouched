// Tests tools/spark-report.js on synthetic profiles built here with its own
// encoder: no real saved spark profile existed when this was written
// (2026-11-12), so the reader has not yet met a file that spark itself wrote.
// If one is found in minecraft/config/spark/, the last test reads it too.
// Run with: node tools/test-spark-report.js
const assert = require('assert');
const fs = require('fs');
const os = require('os');
const path = require('path');
const { analyse, check, compare, encodeProfile, loadSystems, main, parseProfile, readFields, report } = require('./spark-report');

const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'spark-report-test-'));
const rules = loadSystems();
const near = (a, b, what) => assert.ok(Math.abs(a - b) < 1e-6, what + ': ' + a + ' is not ' + b);

const MC = 'net.minecraft.';
const BOUND = MC + 'world.level.chunk.LevelChunk$BoundTickingBlockEntity.tick';
const REBIND = MC + 'world.level.chunk.LevelChunk$RebindableTickingBlockEntityWrapper.tick';
const be = (frame, ms, children) => [REBIND, ms, [[BOUND, ms, [[frame, ms, children]]]]];

// 1000 ticks; every figure below is total ms, so ms per tick is a thousandth.
function sample(trainMs, comment, idleMs = 0, chunkMs = 0) {
  return {
    comment,
    ticks: 1000,
    mspt: { mean: 12.5, median: 11, p95: 20, max: 80 },
    sources: { create: '6.0.10', createoreexcavation: '1.6.8' },
    classSources: {
      'com.simibubi.create.content.trains.GlobalRailwayManager': 'create',
      'com.simibubi.create.content.trains.entity.Navigation': 'create',
      'com.tom.createores.block.entity.ExcavatingBlockEntity': 'createoreexcavation',
      'com.simibubi.create.content.kinetics.base.KineticBlockEntity': 'create',
      'com.simibubi.create.foundation.blockEntity.SmartBlockEntity': 'create',
      'twilightforest.entity.monster.Redcap': 'twilightforest',
    },
    threads: [
      {
        name: 'Server thread',
        frames: [
          [MC + 'server.MinecraftServer.tickServer', 9000 + trainMs, [
            ['com.simibubi.create.content.trains.GlobalRailwayManager.tick', trainMs, [
              ['com.simibubi.create.content.trains.entity.Navigation.tick', trainMs * 0.6],
            ]],
            [MC + 'server.level.ServerLevel.tick', 8000, [
              [MC + 'world.level.Level.tickBlockEntities', 5000, [
                be('com.tom.createores.block.entity.ExcavatingBlockEntity.tick', 2000, [
                  ['com.simibubi.create.foundation.blockEntity.SmartBlockEntity.tick', 500],
                ]),
                be('com.simibubi.create.content.kinetics.base.KineticBlockEntity.tick', 1500),
                be(MC + 'world.level.block.entity.HopperBlockEntity.pushItemsTick', 1000),
              ]],
              [MC + 'world.level.entity.EntityTickList.forEach', 3000, [
                [MC + 'server.level.ServerLevel.lambda$tick$2', 3000, [
                  [MC + 'world.level.Level.guardEntityTick', 3000, [
                    [MC + 'server.level.ServerLevel.tickNonPassenger', 3000, [
                      ['twilightforest.entity.monster.Redcap.tick', 1200],
                      [MC + 'world.entity.animal.Cow.tick', 1800],
                    ]],
                  ]],
                ]],
              ]],
            ]],
            // Recursion: the same frame twice in one stack must count once.
            ['com.example.Loop.run', 1000, [['com.example.Loop.run', 400]]],
          ]],
          // The sleep between ticks: left out of every total, except the
          // chunk work done while waiting, which its own system claims.
          ...(idleMs ? [[MC + 'server.MinecraftServer.waitUntilNextTick', idleMs, [
            ['java.util.concurrent.locks.LockSupport.parkNanos', idleMs - chunkMs],
            ...(chunkMs ? [[MC + 'server.level.ChunkMap.lambda$scheduleChunkLoad$1', chunkMs]] : []),
          ]]] : []),
        ],
      },
      { name: 'Render thread', frames: [['com.example.Render.draw', 700]] },
    ],
  };
}

const fileA = path.join(dir, 'a.sparkprofile');
const fileB = path.join(dir, 'b.sparkprofile');
fs.writeFileSync(fileA, encodeProfile(sample(1000, 'S1 20 trains')));
fs.writeFileSync(fileB, encodeProfile(sample(3000, 'S1 40 trains')));

// Reading: metadata, threads, the tree.
const profile = parseProfile(fs.readFileSync(fileA));
assert.strictEqual(profile.comment, 'S1 20 trains');
assert.strictEqual(profile.ticks, 1000);
assert.strictEqual(profile.platform.minecraft, '1.21.1');
near(profile.mspt.p95, 20, 'mspt p95');
assert.deepStrictEqual(profile.threads.map((t) => t.name), ['Server thread', 'Render thread']);
assert.strictEqual(profile.sources.get('create').version, '6.0.10');
const server = profile.threads[0];
assert.strictEqual(server.roots.length, 1);
near(server.roots[0].time, 10000, 'root time');
near(server.roots[0].self, 0, 'root self time');

// Attribution.
const result = analyse(profile, rules);
assert.strictEqual(result.thread, 'Server thread');
near(result.total, 10000, 'thread total');
near(result.perTick, 10, 'ms per tick');
// Systems: the most specific wins, and takes its share out of the enclosing one.
near(result.systems.get('Create trains'), 1000, 'trains');
near(result.systems.get('Ore Excavation drills'), 2000, 'drills (SmartBlockEntity.tick inside them stays theirs)');
near(result.systems.get('Create kinetics and other Create block entities'), 1500, 'kinetics');
near(result.systems.get('Block entities (all others)'), 1500, 'other block entities: 5000 less drills and kinetics');
near(result.systems.get('Entities (all others)'), 3000, 'entities');
near(result.systems.get('(other)'), 1000, 'unmatched time');
near([...result.systems.values()].reduce((a, b) => a + b, 0), 10000, 'systems add up to the thread');
// Mods: self time, from spark's class sources first, then the package table.
near(result.mods.get('create'), 1000 + 500 + 1500, 'create self time');
near(result.mods.get('createoreexcavation'), 1500, 'ore excavation self time');
near(result.mods.get('twilightforest'), 1200, 'twilightforest');
near(result.mods.get('minecraft'), 1000 + 1800 + 500, 'minecraft: the hopper, the cow, and tickBlockEntities itself');
near(result.mods.get('(unknown)'), 1000, 'unknown package');
near([...result.mods.values()].reduce((a, b) => a + b, 0), 10000, 'mods add up to the thread');
// Block entities and entities, by the class under the vanilla wrappers.
near(result.blockEntities.get('com.tom.createores.block.entity.ExcavatingBlockEntity'), 2000, 'drill block entity');
near(result.blockEntities.get(MC + 'world.level.block.entity.HopperBlockEntity'), 1000, 'hopper');
near(result.entities.get('twilightforest.entity.monster.Redcap'), 1200, 'redcap');
near(result.entities.get(MC + 'world.entity.animal.Cow'), 1800, 'cow');
// A recursive frame counts once.
near(result.frames.get('com.example.Loop.run'), 1000, 'recursive frame');

// Another thread by name; an unknown thread is an error that lists the names.
near(analyse(profile, rules, 'Render thread').total, 700, 'render thread');
assert.throws(() => analyse(profile, rules, 'Nope'), /Server thread, Render thread/);

// Report text and JSON.
const jsonFile = path.join(dir, 'a.json');
const text = report(fileA, { json: jsonFile });
assert.match(text, /S1 20 trains/);
assert.match(text, /10\.0 ms per tick/);
assert.match(text, /1\.000 ms\/tick\s+10\.0%\s+Create trains/);
assert.match(text, /create 6\.0\.10/);
assert.match(text, /ExcavatingBlockEntity/);
near(JSON.parse(fs.readFileSync(jsonFile, 'utf8')).systems['Create trains'], 1000, 'json');

// Compare: trains go from 1 to 3 ms per tick.
const cmp = compare([fileA, fileB], {});
assert.match(cmp, /ms per tick/);
assert.match(cmp, /1\.000\s+3\.000\s+\+2\.000\s+Create trains/);
assert.match(cmp, /10\.0\s+12\.0\s+\+2\.000\s+whole thread/);

// Budget: within, then over; exit codes 0, 1 and 2.
const budget = path.join(dir, 'budget.json');
fs.writeFileSync(budget, JSON.stringify({
  tick_ms: 50,
  systems: { 'Create trains': 2 },
  mods: { create: 5 },
  block_entities: { ExcavatingBlockEntity: 2.5 },
  entities: { Redcap: 2 },
  frames: { 'Navigation.tick': 1 },
}));
assert.strictEqual(check(fileA, { budget }).over, 0);
const overB = check(fileB, { budget });
assert.strictEqual(overB.over, 2, overB.text); // trains 3 > 2, Navigation.tick 1.8 > 1
assert.match(overB.text, /OVER\s+3\.000 of\s+2 ms\/tick\s+system: Create trains/);
const log = console.log;
const err = console.error;
console.log = console.error = () => {};
try {
  assert.strictEqual(main(['check', fileA, '--budget', budget]), 0);
  assert.strictEqual(main(['check', fileB, '--budget', budget]), 1);
  assert.strictEqual(main(['report']), 2);
  assert.strictEqual(main(['compare', fileA, fileB]), 0);
} finally {
  console.log = log;
  console.error = err;
}

// A profile of slow ticks only divides by the ticks that were sampled.
const slow = sample(1000, 'spikes');
slow.includedTicks = 100;
const slowResult = analyse(parseProfile(encodeProfile(slow)), rules);
near(slowResult.perTick, 100, 'ms per sampled tick');

// Idle time: 40000 ms asleep is left out; 300 ms of chunk work inside the wait is kept.
const idleResult = analyse(parseProfile(encodeProfile(sample(1000, 'idle', 40300, 300))), rules);
near(idleResult.sampled, 50300, 'sampled, sleep included');
near(idleResult.idle, 40000, 'idle');
near(idleResult.total, 10300, 'work');
near(idleResult.perTick, 10.3, 'ms per tick without the sleep');
near(idleResult.systems.get('Chunk loading and generation'), 300, 'chunk work done while waiting');
assert.ok(!idleResult.systems.has('Waiting for the next tick'));
near(idleResult.systems.get('(other)'), 1000, 'other is unchanged by idle time');
near([...idleResult.mods.values()].reduce((a, b) => a + b, 0), 10300, 'mods leave the sleep out');
assert.match(report(fileA, {}), /ms of work sampled, 10\.0 ms per tick/);

// No tick count: totals only, and check refuses.
const noTicks = sample(1000, 'no ticks');
noTicks.ticks = 0;
const fileC = path.join(dir, 'c.sparkprofile');
fs.writeFileSync(fileC, encodeProfile(noTicks));
assert.match(report(fileC, {}), /totals only/);
assert.match(compare([fileA, fileC], {}), /% of the thread/);
assert.throws(() => check(fileC, { budget }), /no tick count/);

// Unpacked repeated fields read the same as packed ones; garbage is refused.
const d = Buffer.alloc(8);
d.writeDoubleLE(2.5);
const unpacked = Buffer.concat([Buffer.from([(8 << 3) | 1]), d, Buffer.from([(8 << 3) | 1]), d]);
assert.strictEqual(readFields(unpacked).filter((f) => f.field === 8).length, 2);
assert.throws(() => parseProfile(Buffer.from('this is not a profile')), /not a spark|truncated|unsupported/);
assert.throws(() => parseProfile(Buffer.alloc(0)), /not a spark sampler profile/);

// The example budget parses and names only systems the rules file has.
const example = JSON.parse(fs.readFileSync(path.join(__dirname, 'spark-budget.example.json'), 'utf8'));
const names = new Set(rules.systems.map((s) => s.name));
for (const name of Object.keys(example.systems)) assert.ok(names.has(name), 'example budget names an unknown system: ' + name);

// A real profile, if the game has saved one.
const real = path.join(__dirname, '..', 'minecraft', 'config', 'spark');
const saved = fs.existsSync(real) ? fs.readdirSync(real).filter((f) => f.endsWith('.sparkprofile')) : [];
if (saved.length) {
  const out = report(path.join(real, saved[0]), {});
  assert.match(out, /ms/);
  console.log('read a real profile: ' + saved[0]);
} else console.log('no real profile in minecraft/config/spark: synthetic tests only');

fs.rmSync(dir, { recursive: true, force: true });
console.log('spark-report tests passed');
