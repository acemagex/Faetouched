// Judges a run of run.js: the small one, or the pack's (which has a third way through the door, with shaders, and no control for the pause).
//   node check.js <run folder>
//   node check.js --self-test      each kind of fault planted in good results must be found, alone
'use strict';
const fs = require('fs');
const path = require('path');
const { readPng } = require('../../tools/png-rgba.js');

const SAVES = ['normal1', 'still', 'walk', 'normal2'];
// What two openings of the same save differ in by themselves: clocks, the land made meanwhile, where the player ended up.
const CLOCKS = [
  /^level\/Data\/(LastPlayed|Time|DayTime|DataPacks|WanderingTrader|ServerBrands|rainTime|thunderTime|clearWeatherTime)/,
  /^(level\/Data\/Player|player)\/(Pos|Motion|Rotation|foodExhaustionLevel|foodTickTimer|OnGround|FallDistance|HurtTime|HurtByTimestamp|Fire|SleepTimer|TimeSinceRest|XpSeed|LastDeathLocation|active_effects\/\d+\/duration)/,
  /^file (region|entities|poi|DIM|stats|advancements|data\/)/,
];
const FOR_CLOCKS = (l) => CLOCKS.some((r) => r.test(l));
// The player's own clock: it may be off by the ticks an opening takes, but not by the time someone waited in the lobby.
const OWN_CLOCK = /^((?:level\/Data\/Player|player)\/warden_spawn_tracker\/ticks_since_last_warning) = (\d+)$/;
const closeTo = (l, others) => { const m = OWN_CLOCK.exec(l); return !!m && others.some((o) => { const n = OWN_CLOCK.exec(o); return n && n[1] === m[1] && Math.abs(n[2] - m[2]) <= 10; }); };

/** What a line is about, without its value. */
const about = (l) => l.slice(2).split(' = ')[0];

function differences(a, b, ignore = () => false) {
  const A = new Set(a), B = new Set(b);
  return [...a.filter((l) => !B.has(l) && !ignore(l) && !closeTo(l, b)).map((l) => '- ' + l), ...b.filter((l) => !A.has(l) && !ignore(l) && !closeTo(l, a)).map((l) => '+ ' + l)];
}

/** r: { lines: [row], texts: { name: [line] }, log: text } */
function judge(r) {
  const out = [], scene = (r.lines.find((l) => l.kind === 'scene') || {}).name, pack = scene === 'pack', doors = 3;
  const saves = pack ? [...SAVES, 'shade'] : SAVES;
  const say = (ok, name, more) => out.push({ ok: !!ok, name, more: more === undefined ? 'missing' : typeof more === 'string' ? more : JSON.stringify(more) });
  const all = (kind) => r.lines.filter((l) => l.kind === kind);
  const one = (kind, key, value) => all(kind).find((l) => l[key] === value) || {};

  const bad = [...all('failed'), ...all('lost')];
  say(!bad.length && all('end').length === 1 && !r.crashed, 'the scene was played to its end', bad.length ? bad : r.crashed ? 'a crash report' : 'no last line');
  const land = all('land');
  say(land.length === doors && land.every((l) => l.gaveUp === false), 'the door opens because the land is there, not because time ran out', land);
  const wrong = r.log.match(/.*(moved wrongly|moved too quickly|Reference map|LEAK CAUGHT|A mod failed on what had waited).*/g) || [];
  say(wrong.filter((l) => /LEAK CAUGHT/.test(l)).length === 2 && wrong.length === 2, 'the log holds no other complaint than the two planted leaks', wrong.slice(0, 6));

  const g = one('guard', 'label', 'waiting');
  say(g.leaks === 0 && g.actionsAtTheSave === 0 && g.arrived && Object.keys(g.arrived).length, 'nothing the player does in the lobby reaches the save', g);
  const gOn = one('guard', 'label', 'planted, guard on'), gOff = one('guard', 'label', 'planted, guard off');
  say(gOn.leaks === 1 && gOn.actionsAtTheSave === 0, 'a planted leak is stopped', gOn);
  say(gOff.actionsAtTheSave === 1, "control: without the guard the count at the save's server sees it", gOff);

  const w = all('waiting')[0] || {};
  const steady = (v) => v > 19 && v < 21;
  say(['lobbyTicksPerSecond', 'saveTicksPerSecond', 'saveTimeOnClientPerSecond', 'saveClientTicksPerSecond'].every((k) => steady(w[k])), 'both sessions live, 20 ticks a second each', w);
  say(w.sameLevel === false && w.health === w.healthBefore && w.luck === w.luckBefore && w.mobs >= 1 && w.hunting === 0 && w.clientApart < 0.01, 'the one who waits is not hunted, hurt or aged', w);
  const t = all('thawed')[0] || {};
  if (!pack) say(t.luckBefore - t.luck > 100, 'control: without the pause their effect runs out', t);

  for (const n of ['door-far', 'door-from-the-right', 'door-near', 'door-slanting']) {
    const p = one('picture', 'name', n);
    say(p.wall === 0, `${n}: nothing before the door is seen in it`, p);
  }
  say(one('picture', 'name', 'door-far').gold > 20, 'door-far: the landmark behind the door is seen', one('picture', 'name', 'door-far'));
  say(one('picture', 'name', 'planted-unclipped').wall > 500, 'control: without the near plane the wall before the door is seen', one('picture', 'name', 'planted-unclipped'));

  const s = all('still')[0] || {};
  say(s.crossed === 1 && s.over <= s.before + 1, 'the last picture in the lobby and the first in the save are the same', s);
  const c = all('crossing');
  say(c.length === (pack ? 3 : 2) && c.every((x) => x.missing < 0.05), 'every crossing puts the player where the door leads', c);
  // mods of the pack may give a new player something, so what a normal opening shows is the measure
  const items = pack ? one('standing', 'save', 'normal1').items : 3;
  if (pack) say(items >= 3, 'the save holds what the trial put into it', one('standing', 'save', 'normal1'));
  for (const n of saves) {
    const p = one('standing', 'save', n);
    say(p.apart < 0.05 && p.health === p.serverHealth && p.sessionsOpen === 0 && p.items === items && p.level === 7, `${n}: client and server agree about the player, and one session is left`, p);
  }

  const T = (n) => r.texts['tables-' + n] || [], S = (n) => r.texts['saved-' + n] || [];
  const planted = differences(T('normal1'), T('planted-setting'));
  say(T('normal1').length > 1000 && planted.length === 2, 'control: one setting changed on purpose is found, and nothing else while the lobby lives', planted.slice(0, 8));
  // with the pack, what two normal openings differ in by themselves belongs to its mods' own clocks: it is shown, and not held against the others
  const own = new Set(pack ? [...differences(T('normal1'), T('normal2')), ...differences(S('normal1'), S('normal2'), FOR_CLOCKS)].map(about) : []);
  if (pack) say(own.size < 60, 'two normal openings of the pack are nearly alike', `${own.size}: ${[...own].slice(0, 60).join('; ')}`);
  r.own = [...own];
  for (const n of saves.filter((x) => x !== 'normal1')) {
    const a = differences(T('normal1'), T(n)).filter((l) => !own.has(about(l))), b = differences(S('normal1'), S(n), FOR_CLOCKS).filter((l) => !own.has(about(l)));
    say(T(n).length > 1000 && !a.length, `${n}: ids, tags, recipes and settings as in a normal opening`, a.slice(0, 8));
    say(S(n).length > 100 && !b.length, `${n}: the save on the disk as after a normal opening`, b.slice(0, 12));
  }
  return out;
}

/** How much of a picture is the marker wall's magenta (never the bluer amethyst of the doorway) and how much the post's gold. */
function colours(file) {
  const { px } = readPng(file);
  let wall = 0, gold = 0;
  for (let i = 0; i < px.length; i += 4) {
    const r = px[i], g = px[i + 1], b = px[i + 2];
    if (r > 60 && g < 0.45 * r && b < 1.1 * r && b > 0.75 * r) wall++;
    if (r > 120 && r > g && g > 0.75 * r && b < 0.45 * r) gold++;
  }
  return { wall, gold };
}

function read(dir) {
  const d = path.join(dir, 'lobbydoor'), f = path.join(d, 'results.jsonl');
  const lines = fs.existsSync(f) ? fs.readFileSync(f, 'utf8').split('\n').filter(Boolean).map((l) => JSON.parse(l)).filter((l) => l.kind !== 'picture') : [];
  const shots = path.join(d, 'shots');
  for (const n of fs.existsSync(shots) ? fs.readdirSync(shots) : []) lines.push({ kind: 'picture', name: path.parse(n).name, ...colours(path.join(shots, n)) });
  const texts = {};
  for (const n of fs.existsSync(d) ? fs.readdirSync(d) : []) if (n.endsWith('.txt')) texts[n.slice(0, -4)] = fs.readFileSync(path.join(d, n), 'utf8').split(/\r?\n/).filter(Boolean);
  const log = path.join(dir, 'latest.log');
  return { lines, texts, log: fs.existsSync(log) ? fs.readFileSync(log, 'utf8') : '', crashed: fs.existsSync(path.join(dir, 'crash-reports')) };
}

/** Times and memory: shown, not judged, since they belong to the computer. */
function figures(dir, r) {
  const of = (k) => r.lines.filter((l) => l.kind === k), n = (x) => (typeof x === 'number' ? Math.round(x * 100) / 100 : x);
  console.log('\nTimes');
  const first = r.lines[0] || {}, since = (l, from) => n((l.clock - from.clock) / 1000), numbers = of('numbers')[0], stands = of('lobbyStands')[0];
  if (numbers && stands) console.log(`  the lobby stood ${since(stands, numbers)} s after the title gave its numbers, the title came ${since(numbers, first)} s after the mods were made`);
  for (const l of of('normalOpening')) console.log(`  normal opening of ${l.save}: ${l.ms} ms`);
  for (const l of of('stage')) console.log(`  ${l.stage}: ${l.ms} ms after the choice`);
  for (const l of of('crossing')) console.log(`  crossing: ${l.ms} ms (farewell ${l.goodbyeMs}, change of places ${l.swapAndPlaceMs}, welcome ${l.helloMs})`);
  for (const l of of('closed')) console.log(`  ${l.session} closed in ${l.ms} ms, ${l.cleanUpMs} of them in one tick`);
  for (const k of new Set(of('gap').map((l) => l.in))) console.log(`  pictures late by more than 50 ms, ${k}: ${of('gap').filter((l) => l.in === k).map((l) => `${l.ms} (${l.stage})`).join(', ')}`);
  console.log('Pictures a second');
  for (const l of of('frames')) console.log(`  ${l.name}: ${n(l.fps)} fps, half under ${n(l.p50)} ms, 99 of 100 under ${n(l.p99)} ms${l.doorDrawn ? `, the save's picture took the processor ${n(l.doorCpuMs)} ms` : ''}`);
  const m = path.join(dir, 'memory.txt'), pids = path.join(dir, 'pids.json');
  for (const l of of('heap')) console.log(`  ${l.at}: ${n(l.neededMb / 1024)} GB needed of a heap of ${n(l.mostMb / 1024)} (${n(l.beforeMb / 1024)} before the clean-up, ${n(l.takenMb / 1024)} taken), ${n(l.besideMb / 1024)} beside it, ${n(l.buffersMb / 1024)} in buffers`);
  if (r.own && r.own.length) console.log('Two normal openings differ in: ' + r.own.join('; '));
  if (!fs.existsSync(m) || !fs.existsSync(pids)) return;
  console.log('Memory');
  const rows = fs.readFileSync(m, 'utf8').replace(/[^\d\s]/g, '').split(/\r?\n/).map((l) => l.trim().split(' ').map(Number)).filter((x) => x.length === 4);
  for (const [who, pid] of Object.entries(JSON.parse(fs.readFileSync(pids, 'utf8')))) {
    const own = rows.filter((x) => x[1] === pid);
    if (who === 'free') {
      if (own.length) console.log(`  free on the computer: at least ${n(Math.min(...own.map((x) => x[2])) / 2 ** 30)} GB, ${n(Math.min(...own.map((x) => x[3])) / 2 ** 30)} GB that Windows could still promise`);
      continue;
    }
    if (own.length) console.log(`  ${who}: at most ${n(Math.max(...own.map((x) => x[2])) / 2 ** 30)} GB in use, ${n(Math.max(...own.map((x) => x[3])) / 2 ** 30)} GB asked for`);
  }
}

function good() {
  const lines = [
    { kind: 'end' }, ...[1, 2, 3].map(() => ({ kind: 'land', gaveUp: false })),
    { kind: 'guard', label: 'waiting', leaks: 0, actionsAtTheSave: 0, sent: {}, arrived: { 'technical ServerboundKeepAlivePacket': 1 } },
    { kind: 'guard', label: 'planted, guard on', leaks: 1, actionsAtTheSave: 0 }, { kind: 'guard', label: 'planted, guard off', leaks: 1, actionsAtTheSave: 1 },
    { kind: 'waiting', lobbyTicksPerSecond: 20, saveTicksPerSecond: 20, saveTimeOnClientPerSecond: 20, saveClientTicksPerSecond: 20, sameLevel: false, health: 13, healthBefore: 13, luck: 900, luckBefore: 900, mobs: 1, hunting: 0, clientApart: 0 },
    { kind: 'thawed', luckBefore: 900, luck: 700 },
    ...['door-far', 'door-from-the-right', 'door-near', 'door-slanting'].map((name) => ({ kind: 'picture', name, wall: 0, gold: 400 })), { kind: 'picture', name: 'planted-unclipped', wall: 9000, gold: 0 },
    { kind: 'still', crossed: 1, before: 0.1, over: 0.2 }, { kind: 'crossing', missing: 0 }, { kind: 'crossing', missing: 0 },
    ...SAVES.map((save) => ({ kind: 'standing', save, apart: 0, health: 13, serverHealth: 13, sessionsOpen: 0, items: 3, level: 7 })),
  ];
  const table = Array.from({ length: 1200 }, (_, i) => `id block a:${i} ${i}`).concat('config x y = true');
  const saved = Array.from({ length: 120 }, (_, i) => `player/Inventory/${i} = ${i}`).concat('level/Data/Time = 5', 'player/warden_spawn_tracker/ticks_since_last_warning = 463');
  const texts = { 'tables-planted-setting': table.map((l) => l.replace('y = true', 'y = false')) };
  for (const s of [...SAVES, 'shade']) { texts['tables-' + s] = [...table]; texts['saved-' + s] = [...saved]; }
  return { lines, texts, log: 'LEAK CAUGHT\nLEAK CAUGHT\n' };
}

/** The same with the pack: one more save, one more item from a mod, and a mod's clock that no two openings agree on. */
function goodPack() {
  const r = good();
  r.lines.unshift({ kind: 'scene', name: 'pack' });
  r.lines.push({ kind: 'crossing', missing: 0 }, { ...r.lines.find((l) => l.kind === 'standing'), save: 'shade' });
  r.lines.forEach((l) => { if (l.kind === 'standing') l.items = 4; });
  r.lines = r.lines.filter((l) => l.kind !== 'thawed');
  Object.keys(r.texts).filter((k) => k.startsWith('saved-')).forEach((k, i) => r.texts[k].push('player/somemod/clock = ' + i));
  return r;
}

function selfTest() {
  const row = (r, kind, key, value) => r.lines.find((l) => l.kind === kind && (!key || l[key] === value));
  const faults = {
    'a crash halfway': (r) => { r.crashed = true; },
    'no last line': (r) => { r.lines = r.lines.filter((l) => l.kind !== 'end'); },
    'the land never came': (r) => { row(r, 'land').gaveUp = true; },
    'aged on the disk': (r) => { r.texts['saved-still'] = r.texts['saved-still'].map((l) => l.replace('= 463', '= 700')); },
    'the save was lost': (r) => r.lines.push({ kind: 'lost', why: 'x' }),
    'moved wrongly': (r) => { r.log += 'LobbyTest moved wrongly!\n'; },
    'an act reached the save': (r) => { row(r, 'guard', 'label', 'waiting').actionsAtTheSave = 1; },
    'a leak while waiting': (r) => { row(r, 'guard', 'label', 'waiting').leaks = 1; },
    'the guard let the planted leak through': (r) => { row(r, 'guard', 'label', 'planted, guard on').actionsAtTheSave = 1; },
    'the count sees nothing': (r) => { row(r, 'guard', 'label', 'planted, guard off').actionsAtTheSave = 0; },
    'the save stands still': (r) => { row(r, 'waiting').saveTicksPerSecond = 0; },
    'the lobby is slow': (r) => { row(r, 'waiting').lobbyTicksPerSecond = 12; },
    'hurt while waiting': (r) => { row(r, 'waiting').health = 9; },
    'aged while waiting': (r) => { row(r, 'waiting').luck = 700; },
    'hunted while waiting': (r) => { row(r, 'waiting').hunting = 1; },
    'the pause pauses nothing': (r) => { row(r, 'thawed').luck = 900; },
    'the wall before the door is seen': (r) => { row(r, 'picture', 'name', 'door-near').wall = 50; },
    'an empty door': (r) => { row(r, 'picture', 'name', 'door-far').gold = 0; },
    'the control picture is empty': (r) => { row(r, 'picture', 'name', 'planted-unclipped').wall = 0; },
    'the picture jumps': (r) => { row(r, 'still').over = 9; },
    'put beside the door': (r) => { row(r, 'crossing').missing = 1; },
    'two sessions left': (r) => { row(r, 'standing', 'save', 'walk').sessionsOpen = 1; },
    'the server has the player elsewhere': (r) => { row(r, 'standing', 'save', 'still').apart = 3; },
    'a changed id': (r) => { r.texts['tables-still'][3] = 'id block a:3 77'; },
    'a changed setting': (r) => { r.texts['tables-walk'][1200] = 'config x y = false'; },
    'a lost item': (r) => { r.texts['saved-walk'].splice(4, 1); },
    'a record that was not written': (r) => { delete r.texts['saved-still']; },
    'the planted setting is not found': (r) => { r.texts['tables-planted-setting'] = r.texts['tables-normal1']; },
  };
  const inThePack = {
    'a third crossing that never came': (r) => { r.lines.splice(r.lines.findIndex((l) => l.kind === 'crossing'), 1); },
    'a changed id behind the shaders': (r) => { r.texts['tables-shade'][3] = 'id block a:3 77'; },
    "a lost item beside a mod's clock": (r) => { r.texts['saved-shade'].splice(4, 1); },
    'a gift that came twice': (r) => { row(r, 'standing', 'save', 'walk').items = 5; },
  };
  let failed = 0;
  for (const g of [good, goodPack]) {
    const bad = judge(g()).filter((x) => !x.ok);
    failed += bad.length;
    if (bad.length) console.log('FAILED: good results are refused\n' + bad.map((x) => `  ${x.name}: ${x.more}`).join('\n'));
  }
  for (const [name, plant] of [...Object.entries(faults), ...Object.entries(inThePack)]) {
    const r = name in inThePack ? goodPack() : good();
    plant(r);
    const found = judge(r).filter((x) => !x.ok);
    if (found.length !== 1) { failed++; console.log(`FAILED: "${name}" was found ${found.length} times: ${found.map((x) => x.name).join('; ')}`); }
  }
  console.log(failed ? `${failed} failed` : `ok: good results pass, and each of ${Object.keys(faults).length + Object.keys(inThePack).length} planted faults is found, alone`);
  return failed ? 1 : 0;
}

if (process.argv[2] === '--self-test') process.exitCode = selfTest();
else if (!process.argv[2]) { console.error('node check.js <run folder> | --self-test'); process.exitCode = 2; } else {
  const r = read(path.resolve(process.argv[2])), rows = r.lines.some((l) => l.kind === 'scene' && l.name === 'cold') ? [] : judge(r);
  for (const x of rows) console.log(`${x.ok ? 'ok    ' : 'FAILED'} ${x.name}${x.ok ? '' : ': ' + x.more}`);
  figures(path.resolve(process.argv[2]), r);
  const bad = rows.filter((x) => !x.ok).length;
  console.log(bad ? `\n${bad} of ${rows.length} failed` : `\nall ${rows.length} passed`);
  process.exitCode = bad ? 1 : 0;
}
