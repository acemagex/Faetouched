// Makes an ordinary world of a castle's file, and the scene that looks at it: for pictures of a castle on a computer that cannot hold
// the castle's own server beside the game. What a plain world lacks says README.md.
//   node prototypes/castle-look/as-world.js --work <folder>     writes <folder>/worlds/castle and <folder>/castle-look.txt
//   node prototypes/castle-look/as-world.js --test              checks the file, the list and what would be written, and writes nothing
'use strict';
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');
const { nbt } = require('../wicket-castle/anvil.js');

const CASTLE = path.join(__dirname, 'castle.zip'), VIEWS = path.join(__dirname, 'views.json');
const EYE = 1.62, FAR = 24, WIDE = 1200, HIGH = 676;
/** Seen by day too, since a wall at midnight hides its faults; and at night without a shader pack. */
const BY_DAY = ['outside front', 'outside back', 'outside east', 'outside mill'], PLAIN = ['outside front', 'outside gate', 'outside lake', 'outside below', 'Great hall', 'Library'];

/** The files of a zip, by their names. */
function unzip(b) {
  let p = b.length - 22;
  while (p >= 0 && b.readUInt32LE(p) !== 0x06054b50) p--;
  if (p < 0) throw new Error('no zip');
  const out = {};
  for (let i = 0, n = b.readUInt16LE(p + 10), o = b.readUInt32LE(p + 16); i < n; i++) {
    const name = b.toString('utf8', o + 46, o + 46 + b.readUInt16LE(o + 28)), at = b.readUInt32LE(o + 42), size = b.readUInt32LE(o + 20);
    const from = at + 30 + b.readUInt16LE(at + 26) + b.readUInt16LE(at + 28), data = b.subarray(from, from + size);
    out[name] = b.readUInt16LE(o + 10) ? zlib.inflateRawSync(data) : data;
    o += 46 + b.readUInt16LE(o + 28) + b.readUInt16LE(o + 30) + b.readUInt16LE(o + 32);
  }
  return out;
}

const byte = (v) => ({ t: 1, v }), int = (v) => ({ t: 3, v }), long = (v) => ({ t: 4, v: BigInt(v) }), float = (v) => ({ t: 5, v }), text = (v) => ({ t: 8, v }), list = (v) => ({ t: 9, v }), tree = (v) => ({ t: 10, v });

/** The same empty world as Wicket makes for a castle that is built on (`Works`), at midnight, where nothing grows, burns or spawns. */
function level() {
  const noise = (settings, source) => tree({ type: text('minecraft:noise'), settings: text(settings), biome_source: tree(source) });
  const nothing = tree({
    type: text('minecraft:flat'),
    settings: tree({ features: byte(0), lakes: byte(0), biome: text('minecraft:the_void'), layers: list([tree({ block: text('minecraft:air'), height: int(1) })]), structure_overrides: list([]) }),
  });
  const rules = { doDaylightCycle: false, doWeatherCycle: false, doMobSpawning: false, doFireTick: false, mobGriefing: false, doTraderSpawning: false, doPatrolSpawning: false, doInsomnia: false, randomTickSpeed: 0, spawnRadius: 0 };
  return nbt(tree({
    Data: tree({
      DataVersion: int(3955), version: int(19133), Version: tree({ Id: int(3955), Name: text('1.21.1'), Series: text('main'), Snapshot: byte(0) }),
      LevelName: text('The castle'), GameType: int(3), Difficulty: byte(0), allowCommands: byte(1), hardcore: byte(0), initialized: byte(1), confirmedExperimentalSettings: byte(1),
      SpawnX: int(0), SpawnY: int(101), SpawnZ: int(6), SpawnAngle: float(180), Time: long(0), DayTime: long(18000), LastPlayed: long(0),
      GameRules: tree(Object.fromEntries(Object.entries(rules).map(([k, v]) => [k, text(String(v))]))),
      WorldGenSettings: tree({
        seed: long(0), bonus_chest: byte(0), generate_features: byte(0),
        dimensions: tree({
          'minecraft:overworld': tree({ type: text('minecraft:overworld'), generator: nothing }),
          'minecraft:the_nether': tree({ type: text('minecraft:the_nether'), generator: noise('minecraft:nether', { type: text('minecraft:multi_noise'), preset: text('minecraft:nether') }) }),
          'minecraft:the_end': tree({ type: text('minecraft:the_end'), generator: noise('minecraft:end', { type: text('minecraft:the_end') }) }),
        }),
      }),
    }),
  }));
}

const file = (kind, name) => `${kind}-${name.toLowerCase().replace(/[^a-z0-9]+/g, '-')}`;

/** What the client does, step by step (prototypes/performance/probe). First the quick pictures, so that something is there if the shaders fail. */
function scene(views) {
  const named = (n) => {
    const v = views.find((w) => w.name === n);
    if (!v) throw new Error('no such view: ' + n);
    return v;
  };
  const look = (kind) => (v) => [
    `cmd tp @s ${v.x} ${(v.y - EYE).toFixed(3)} ${v.z} ${v.yaw} ${v.pitch}`,
    v.name.startsWith('outside ') ? 'settle 45' : 'sleep 3',
    `shot ${file(kind, v.name)}`,
    `state ${file(kind, v.name)}`,
  ];
  return [
    '# Written by prototypes/castle-look/as-world.js', 'phase menu', 'open castle', 'waitworld', 'phase in',
    `window size ${WIDE} ${HIGH}`, `opt renderDistance ${FAR}`, 'opt simulationDistance 5', 'opt hideGui on', 'cmd gamemode spectator', 'shaders off', 'sleep 5',
    'phase day', 'cmd time set 6000', ...BY_DAY.map(named).flatMap(look('day')),
    'phase night', 'cmd time set 18000', ...PLAIN.map(named).flatMap(look('plain')),
    'phase shaders', 'shaders on', 'sleep 20', ...views.flatMap(look('night')),
    'phase done', 'quit', '',
  ].join('\n');
}

function read() {
  const all = unzip(fs.readFileSync(CASTLE)), views = JSON.parse(fs.readFileSync(VIEWS, 'utf8'));
  const land = Object.entries(all).filter(([n]) => /^(region|entities)\/r\.-?\d+\.-?\d+\.mca$/.test(n));
  if (!land.some(([n]) => n.startsWith('region/'))) throw new Error('the castle\'s file holds no land');
  for (const [n, d] of land) if (d.length % 4096 || !d.length) throw new Error(`${n} is no region file`);
  const names = views.map((v) => file('night', v.name));
  if (new Set(names).size !== names.length) throw new Error('two views would write one picture');
  for (const v of views) if (!['x', 'y', 'z', 'yaw', 'pitch'].every((k) => Number.isFinite(v[k]))) throw new Error('not a place: ' + v.name);
  return { land, views };
}

function main(args) {
  const { land, views } = read(), data = level(), text = scene(views), shots = text.split('\n').filter((l) => l.startsWith('shot ')).length;
  const said = `${land.length} files of land, ${views.length} views, ${shots} pictures`;
  if (args[0] === '--test') return console.log(`ok: ${said}, level.dat ${data.length} bytes`);
  if (args[0] !== '--work' || !args[1]) throw new Error('--work <folder> or --test');
  const world = path.join(args[1], 'worlds/castle');
  if (fs.existsSync(path.join(world, 'level.dat'))) fs.rmSync(world, { recursive: true });
  for (const [n, d] of land) {
    fs.mkdirSync(path.dirname(path.join(world, n)), { recursive: true });
    fs.writeFileSync(path.join(world, n), d);
  }
  fs.writeFileSync(path.join(world, 'level.dat'), zlib.gzipSync(data));
  fs.writeFileSync(path.join(args[1], 'castle-look.txt'), text);
  console.log(`written: ${said}`);
}

module.exports = { unzip, level, scene, read };
if (require.main === module) main(process.argv.slice(2));
