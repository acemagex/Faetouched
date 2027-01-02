// The castle as an ordinary world of one player, for the scene `castle-look` of tools/play-scenes.json: no lobby, no server beside the
// game and nothing timed, so one game with little memory on any PC can show how the castle looks. What is looked at says `look.json`.
//   node prototypes/wicket-island-castle/plain.js make --work <folder>    builds the castle out of this checkout's own mods folder, and
//                                                                         writes the world and its scene for prototypes/performance/run.js
//   node prototypes/wicket-island-castle/plain.js judge --work <folder>   is all of it right? Then the pictures are made small
// What is wrong begins with FAIL, and then it ends with 1. What is only worth knowing begins with TOLD.
// knowledge/guides/testing/scenes-on-another-pc.md
'use strict';
const fs = require('fs');
const path = require('path');
const { spawnSync } = require('child_process');
const { readEntries, readEntry } = require('../../tools/jar.js');
const { readPng } = require('./models.js');
const { small } = require('./small.js');

const NAME = 'castle-look', WORLD = 'castle', HERE = __dirname, ROOT = path.join(HERE, '../..');
/** In chunks: as far as Wicket lets its guests see the castle (`Air.RANGE`). */
const RANGE = 25;
/** And in its rooms, whose windows look no farther than the garden: with all of the land a PC with 16 GB has hardly any memory left. */
const NEAR = 14;
/** How wide the pictures are that are sent: the whole set is some 45 MB, and 55 come back (`LIMIT_MB` of tools/play-scene.js). */
const WIDE = { outside: 1280, sky: 960, room: 900, 'room plain': 720 };

const LOOK = JSON.parse(fs.readFileSync(path.join(HERE, 'look.json'), 'utf8'));

/** What this world shows otherwise than Wicket's lobby, for whoever judges the pictures. */
const OTHERWISE = [
  'the castle is an ordinary world here: no lobby, no castle\'s server, no flight into it, no loading picture, no door to a world, nobody to lead back who falls',
  'the camera is a spectator\'s: no hand, no crosshair, and nothing is judged of how it feels to walk there',
  'sky, moon, light and haze are Wicket\'s own all the same (-Dwicket.sky=true), and the time stands at midnight under a full moon as in the lobby',
  'the pictures by day show the building under the game\'s own sky: in the lobby it is never day',
  'the gate is shut, as in the castle\'s file: in the lobby it opens before whoever comes in, and stays open',
  'no time was taken: how smooth it is must be measured elsewhere',
];

const slug = (name) => name.replace(/[^A-Za-z0-9]+/g, '-').toLowerCase();

const isOutside = (v) => /^(outside|trial) /.test(v.name);

/** So many pictures of one view follow each other. */
const ROW = 6;
/** What a picture can show of things that stand before the open sky: sparks, smoke and leaves in the air, a name over a head, and glass. */
const eyes = (c) => `execute at @s anchored eyes run ${c}`;
const PUT = [
  'particle minecraft:end_rod ^-5 ^1 ^12 1.5 1.5 1.5 0 60 force', 'particle minecraft:glow ^-2 ^3 ^12 1 1 1 0 40 force', 'particle minecraft:campfire_signal_smoke ^2 ^ ^14 0.6 1 0.6 0 30 force',
  'particle minecraft:cherry_leaves ^6 ^2 ^12 1.5 2 1.5 0 60 force', 'summon minecraft:armor_stand ^4 ^-3 ^9 {NoGravity:1b,CustomNameVisible:1b,CustomName:\'"Somebody"\'}', 'setblock ^-4 ^-3 ^10 minecraft:light_blue_stained_glass',
  // a name has the light of whoever bears it: one more that stands in light
  'setblock ^-9 ^-2 ^11 minecraft:light[level=15]', 'summon minecraft:armor_stand ^-9 ^-3 ^11 {NoGravity:1b,CustomNameVisible:1b,CustomName:\'"Somebody lit"\'}',
].map(eyes);
const TAKEN = ['kill @e[type=minecraft:armor_stand,name=Somebody]', eyes('setblock ^-4 ^-3 ^10 minecraft:air'), eyes('setblock ^-9 ^-2 ^11 minecraft:air'), 'kill @e[type=minecraft:armor_stand,name="Somebody lit"]'];

/**
 * Every picture in its order: [{ shot, view, sky, pass, theirs, stays, before }]. By day stand only those that `day` names, under the
 * game's own sky. `theirs`: the shader pack's own sky. `stays`: the camera does, so nothing is waited for. A room is shown with shaders
 * alone, unless `twice` names it; on a PC that has no shader pack all are shown without.
 */
function shots(tour, passes, look = LOOK) {
  const out = [], wanted = (v) => !look.only.length || look.only.some((o) => v.name.toLowerCase().includes(o.toLowerCase())), named = (names) => tour.views.filter((v) => (names || []).includes(v.name) && wanted(v));
  for (const pass of passes) {
    if (pass === 'day') {
      for (const v of named(look.day)) out.push({ shot: `day-${slug(v.name)}`, view: v, sky: 'none', pass });
      continue;
    }
    const plain = (v) => out.push({ shot: `${pass}-${slug(v.name)}`, view: v, sky: null, pass });
    tour.views.filter((v) => wanted(v) && isOutside(v)).forEach(plain);
    if (look.before && wanted(look.before)) out.push({ shot: `${pass}-${slug(look.before.name)}`, view: look.before, sky: null, pass, before: true });
    if (pass === 'shaders') {
      for (const v of named(look.row)) for (let n = 1; n <= ROW; n++) out.push({ shot: `${pass}-row-${n}-${slug(v.name)}`, view: v, sky: null, pass, stays: n > 1 });
      for (const v of named(look.theirs)) out.push({ shot: `${pass}-theirs-${slug(v.name)}`, view: v, sky: null, pass, theirs: true });
      if (look.before && wanted(look.before)) out.push({ shot: `${pass}-theirs-${slug(look.before.name)}`, view: look.before, sky: null, pass, theirs: true, before: true });
    }
    for (const s of (tour.skies || []).filter((x) => !x.only || x.only === pass)) for (const v of named(tour.under)) out.push({ shot: `${pass}-sky-${s.name}-${slug(v.name)}`, view: v, sky: s, pass });
    tour.views.filter((v) => wanted(v) && !isOutside(v) && (pass === 'shaders' || !passes.includes('shaders') || !look.twice || look.twice.includes(v.name))).forEach(plain);
  }
  return out;
}

/** The lines that prototypes/performance's driver plays. */
function scene(tour, passes, own, look = LOOK) {
  const lines = ['# Written by prototypes/wicket-island-castle/plain.js. No times are taken.', 'window active', 'opt hideGui on', 'opt maxFps 60', `opt renderDistance ${RANGE}`, 'opt simulationDistance 5', `void ${WORLD}`, 'waitworld',
    'run rules.txt', 'shaders off', 'settle 240', 'run blocks.txt', 'sleep 2'];
  let pass = null, sky = null, theirs = false, range = RANGE;
  for (const s of shots(tour, passes, look)) {
    if (s.stays) {
      lines.push('wait 2', `shot ${s.shot}`);
      continue;
    }
    if (s.pass !== pass) {
      lines.push(`cmd time set ${s.pass === 'day' ? 6000 : 18000}`);
      if (s.pass === 'shaders') lines.push('shaders on', 'sleep 6');
    }
    const far = isOutside(s.view) ? RANGE : NEAR;
    if (far !== range) lines.push(`opt renderDistance ${far}`);
    // the next places are held against how much land was there when this one stood still
    if (far !== range || s.pass !== pass) lines.push('settle 120');
    range = far;
    if (s.pass !== pass) lines.push(`phase ${s.pass}`);
    pass = s.pass;
    if (s.sky !== sky) {
      const to = s.sky || own;
      lines.push(to === 'none' ? 'sky none' : `sky ${to.clouds} ${to.colour} ${to.light} ${to.mist}`);
      sky = s.sky;
    }
    if (!!s.theirs !== theirs) {
      theirs = !theirs;
      lines.push(`skyover ${theirs ? 'off' : 'on'}`);
    }
    const v = s.view;
    // two places behind the point: the game puts a whole number into the middle of its block
    lines.push(`cmd tp @s ${v.x.toFixed(2)} ${(v.y - 1.62).toFixed(2)} ${v.z.toFixed(2)} ${v.yaw.toFixed(2)} ${v.pitch.toFixed(2)}`, `fov ${v.fov.toFixed(2)}`, 'ready 20', ...(s.before ? [...PUT.map((c) => `cmd ${c}`), 'wait 12'] : []), `shot ${s.shot}`, ...(s.before ? TAKEN.map((c) => `cmd ${c}`) : []));
  }
  return [...lines, 'sleep 1', 'quit', ''].join('\n');
}

const RULES = ['gamemode spectator @s', 'time set 18000', 'weather clear', 'tp @s 0.50 130.00 20.00 180.00 0.00', ''].join('\n');
/** Asks the world for every kind of block at one of its places. Only what stands there answers. */
const asks = (states) => states.map(([state, x, y, z], i) => `execute if block ${x} ${y} ${z} ${state} run say RIGHT ${i}`).join('\n') + '\n';

function node(env, script, ...args) {
  const r = spawnSync(process.execPath, [path.join(HERE, script), ...args], { cwd: ROOT, stdio: 'inherit', env: { ...process.env, ...env }, windowsHide: true });
  if (r.status !== 0) throw new Error(`${script} ended with ${r.status}`);
}

/** The shader pack that the settings choose, if this PC has it: the published pack brings none. */
function shaderPack(main) {
  const name = (/^shaderPack=(.+)$/m.exec(fs.readFileSync(path.join(main, 'minecraft/config/iris.properties'), 'utf8')) || [])[1];
  return !!name && fs.existsSync(path.join(main, 'minecraft/shaderpacks', name.trim()));
}

function make(work) {
  const env = require('../performance/env.js'), at = path.join(work, 'look'), assets = path.join(work, 'assets'), picture = path.join(work, 'picture'), zip = path.join(at, 'castle.zip');
  for (const d of [at, assets, picture]) fs.rmSync(d, { recursive: true, force: true });
  fs.mkdirSync(at, { recursive: true });
  // only the looks that this castle needs: all of the pack's would be many thousand files
  const { grid } = require('./see.js').make({ gate: 'shut', boat: false });
  const mods = Object.keys(require('./ids.js').check(grid).mods);
  const place = { CASTLE_ASSETS: assets };
  node(place, 'unpack.js', '--mods', path.join(env.main, 'minecraft/mods'), '--game', path.join(env.libraries, 'com/mojang/minecraft/1.21.1/minecraft-1.21.1-client.jar'), '--to', assets, '--of', mods.join(','));
  node(place, 'paint.js', '--to', picture);
  node(place, 'build.js', '--zip', zip, '--picture', picture, ...(LOOK.trial ? ['--trial'] : []));
  const world = path.join(work, 'worlds', WORLD), data = fs.readFileSync(zip);
  fs.rmSync(world, { recursive: true, force: true });
  for (const e of readEntries(data)) {
    if (e.name.endsWith('/')) continue;
    fs.mkdirSync(path.dirname(path.join(world, e.name)), { recursive: true });
    fs.writeFileSync(path.join(world, e.name), readEntry(data, e));
  }
  const tour = JSON.parse(fs.readFileSync(path.join(at, 'castle.tour.json'), 'utf8')), passes = [...(LOOK.day.length ? ['day'] : []), 'plain', ...(LOOK.shaders && shaderPack(env.main) ? ['shaders'] : [])];
  fs.writeFileSync(path.join(at, 'scene.txt'), scene(tour, passes, require('./flight.js').PLAN.sky));
  fs.writeFileSync(path.join(at, 'rules.txt'), RULES);
  fs.writeFileSync(path.join(at, 'blocks.txt'), asks(tour.states));
  fs.writeFileSync(path.join(at, 'asked.json'), JSON.stringify({ states: tour.states.map((s) => s[0]), passes, shots: shots(tour, passes).map((s) => s.shot), stays: shots(tour, passes).filter((s) => s.stays).map((s) => s.shot) }));
  console.log(`${tour.states.length} states of blocks and ${shots(tour, passes).length} pictures, ${passes.join(' and ')}`);
  if (LOOK.shaders && !passes.includes('shaders')) console.log('TOLD this PC has no shader pack, so the pictures with one are missing');
}

/** How bright a picture is, 0 to 255, and how blue its upper edge. */
function light({ w, h, px }) {
  let all = 0, n = 0, blue = 0, m = 0;
  for (let y = 0; y < h; y += 4) for (let x = 0; x < w; x += 4) {
    const i = (y * w + x) * 4;
    all += 0.3 * px[i] + 0.59 * px[i + 1] + 0.11 * px[i + 2];
    n++;
    if (y < 24) { blue += px[i + 2]; m++; }
  }
  return { mean: all / n, blue: blue / m };
}

const some = (names) => names.slice(0, 12).join(', ') + (names.length > 12 ? ` and ${names.length - 12} more` : '');

/** @returns what doesn't hold, and what is worth knowing */
function judge(work) {
  const run = path.join(work, 'runs', NAME), wrong = [], told = [...OTHERWISE], asked = JSON.parse(fs.readFileSync(path.join(work, 'look/asked.json'), 'utf8'));
  const log = fs.readFileSync(path.join(run, 'latest.log'), 'utf8').split(/\r?\n/), has = (t) => log.some((l) => l.includes(t));
  if (!has('IN WORLD')) wrong.push('the world was never opened');
  const right = new Set(log.map((l) => /RIGHT (\d+)\s*$/.exec(l)).filter(Boolean).map((m) => Number(m[1]))), not = asked.states.filter((s, i) => !right.has(i));
  if (not.length) wrong.push(`${not.length} of ${asked.states.length} states of blocks are not there, the first: ${not.slice(0, 5).join(', ')}`);
  // the driver goes from place to place in the order that was asked for, and a place where land was missing is photographed all the same
  const ready = log.filter((l) => l.includes('READY after')), places = asked.shots.filter((s) => !asked.stays.includes(s)), bare = places.filter((s, i) => !ready[i] || ready[i].includes('NOT ALL land'));
  if (bare.length) wrong.push(`all land was there at ${places.length - bare.length} of ${places.length} places, not at ${some(bare)}`);
  const spoilt = log.filter((l) => /Recoverable errors when loading section|Failed to read chunk/.test(l));
  if (spoilt.length) wrong.push(`the game could not read the castle's file as it is: ${spoilt[0].slice(0, 200)}`);
  const sky = log.find((l) => /Wicket: (the castle's sky can't|the picture of this castle can't|the castle doesn't say|a hook found no place)/.test(l));
  if (sky) wrong.push(`the castle has not its own sky: ${sky.slice(sky.indexOf('Wicket:'), 200 + sky.indexOf('Wicket:'))}`);
  if (asked.passes.includes('shaders') && !has('SHADERS in use: true')) wrong.push('the shader pack was not in use in its pictures');

  const dir = path.join(run, 'shots'), dark = [], none = [];
  let bytes = 0;
  for (const s of asked.shots) {
    const file = path.join(dir, s + '.png');
    if (!fs.existsSync(file)) { none.push(s); continue; }
    const p = readPng(file), l = light(p), outside = /^(day|plain|shaders)-(row-\d+-|theirs-)?(outside|trial)/.test(s);
    if (s === 'plain-outside-front' && l.blue < 25) wrong.push(`the sky over the front is not the painted one: its blue is ${l.blue.toFixed(0)} of 255`);
    if (!outside && !s.includes('-sky-')) dark.push([l.mean, s]);
    const data = small(p, outside ? WIDE.outside : s.includes('-sky-') ? WIDE.sky : s.startsWith('plain') ? WIDE['room plain'] : WIDE.room);
    fs.writeFileSync(file, data);
    bytes += data.length;
  }
  const taken = asked.shots.length - none.length;
  if (none.length) wrong.push(`${taken} of ${asked.shots.length} pictures were taken, not ${some(none)}`);
  told.push(`${taken} pictures, ${(bytes / 2 ** 20).toFixed(1)} MB`);
  for (const pass of asked.passes.filter((p) => p !== 'day')) told.push(`the darkest rooms, ${pass}: ${dark.filter(([, s]) => s.startsWith(pass)).sort((a, b) => a[0] - b[0]).slice(0, 12).map(([v, s]) => `${s.slice(pass.length + 1)} ${v.toFixed(1)}`).join(', ')}`);
  // nothing here is timed, and the pictures need the room
  for (const f of ['debug.log', 'frames.bin', 'ticks.bin', 'perf-gc.log', 'programs.csv', 'machine.csv']) fs.rmSync(path.join(run, f), { force: true });
  return { wrong, told };
}

function main() {
  const [what, ...args] = process.argv.slice(2);
  if (!['make', 'judge'].includes(what) || args.length !== 2 || args[0] !== '--work') throw new Error('plain.js make|judge --work <folder>');
  const work = path.resolve(args[1]);
  if (what === 'make') return make(work);
  const { wrong, told } = judge(work);
  for (const t of told) console.log('TOLD ' + t);
  for (const w of wrong) console.log('FAIL ' + w);
  console.log(wrong.length ? `${wrong.length} things are wrong` : 'all is right');
  process.exitCode = wrong.length ? 1 : 0;
}

if (require.main === module) main();
module.exports = { scene, shots, asks, judge, light };
